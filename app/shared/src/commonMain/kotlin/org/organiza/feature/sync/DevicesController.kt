package org.organiza.feature.sync

import java.io.IOException
import java.time.Duration
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import org.organiza.app.OrganizaCore
import org.organiza.storage.DeviceAppMinutes
import org.organiza.domain.PackageName
import org.organiza.sync.AuthState
import org.organiza.sync.DeviceLink
import org.organiza.sync.DeviceUsage
import org.organiza.sync.HeroSnapshot
import org.organiza.sync.SharedChange
import org.organiza.storage.SyncChange

/**
 * Today's minutes from this person's other devices, so a daily limit counts every device (ADR-0028).
 * Reports are sealed end to end and go through the backend's relay; local only shares nothing.
 */
class DevicesController(private val app: OrganizaCore) {
    private val prefs = app.platform.prefs(PREFERENCES)
    private val secrets = app.platform.secrets
    private val network = Executors.newSingleThreadScheduledExecutor { Thread(it, "organiza-devices").apply { isDaemon = true } }

    /**
     * This device's name inside the sealed reports; it never leaves them. Taken from the machine, hashed, so a
     * reinstall keeps it and the old reports are not counted as another device; random where there is none.
     */
    val deviceId: String = app.platform.machineId?.let(::hashed)
        ?: prefs.string(DEVICE) ?: UUID.randomUUID().toString().also { prefs.put(mapOf(DEVICE to it)) }

    // Read from the keyring once: on Linux each read starts a helper process, and screens ask often.
    @Volatile private var current: DeviceLink? = null
    @Volatile private var loaded = false

    /** The exchange for the current relay and link, under a key naming both. */
    @Volatile private var exchange: Pair<String, DeviceUsage>? = null

    // Reading the relay costs no messages, so it happens every two minutes; usage goes out every 20, which keeps
    // a device inside the relay's 500 messages a day. Habit changes go out a few seconds after they are made.
    fun start() {
        network.scheduleWithFixedDelay(::run, FIRST_S, INTERVAL_S, TimeUnit.SECONDS)
    }

    @Volatile private var pending: java.util.concurrent.ScheduledFuture<*>? = null

    /** Shares a habit or task change in a few seconds; several in a row go out together. */
    fun soon() {
        if (!linked || pending?.isDone == false) return
        pending = network.schedule(::run, SOON_S, TimeUnit.SECONDS)
    }

    val linked: Boolean get() = link() != null

    fun code(): String? = link()?.code

    /**
     * Automatically derives and activates an E2EE link from account credentials on sign-in (ADR-0044),
     * so devices signed into the same account sync immediately without copying a code.
     */
    fun autoLink(email: String, password: String, backendUrl: String) {
        if (linked) {
            network.execute(::run)
            return
        }
        val link = DeviceLink.fromAccount(email, password, backendUrl)
        secrets.put(SECRET, link.code.toByteArray())
        current = link
        loaded = true
        prefs.put(mapOf(CURSOR to null, POSTED to null, USAGE_AT to null, RESENT to null))
        exchange = null
        network.execute(::run)
    }

    /** Joins the devices behind [code], or starts a new set when it is blank. */
    fun link(code: String) {
        val link = if (code.isBlank()) DeviceLink.create() else DeviceLink.fromCode(code) ?: return app.showMessage("That is not a device code from Organiza")
        secrets.put(SECRET, link.code.toByteArray())
        current = link
        loaded = true
        // Everything goes out once to the devices behind this code.
        prefs.put(mapOf(CURSOR to null, POSTED to null, USAGE_AT to null, RESENT to null))
        exchange = null
        app.showMessage(if (code.isBlank()) "Sharing is on. Copy the code to your other devices" else "This device now shares habits and usage with your others")
        network.execute(::run)
    }

    fun unlink() {
        secrets.remove(SECRET)
        current = null
        loaded = true
        prefs.put(mapOf(CURSOR to null))
        exchange = null
        app.showMessage("This device no longer shares habits and usage")
    }

    /** Today's time in [pkg], by its name, on the other devices; zero when none share. */
    fun elsewhere(pkg: PackageName): Duration {
        val usage = exchange?.second ?: return Duration.ZERO
        return Duration.ofMinutes(usage.minutes(app.platform.appLabel(pkg), today()))
    }

    /** What the last exchange did, in words, for the account panel; null before the first. */
    @Volatile var lastResult: String? = null
        private set

    /** How many other devices have reported today. */
    fun others(): Int = exchange?.second?.devices(today()) ?: 0

    // A repeating task stops for good the first time it throws, so nothing may escape.
    private fun run() = try {
        exchangeNow()
    } catch (failure: RuntimeException) {
        app.platform.log("device usage exchange failed: ${failure.javaClass.simpleName}")
    }

    @Volatile private var lastSharedHero: Pair<Int, Int>? = null

    private fun exchangeNow() {
        val backend = app.sync.backend
        val relay = backend.sync.relay()
        val link = link()
        if (relay == null || link == null || backend.auth.state() !is AuthState.SignedIn) {
            exchange = null
            return
        }
        val key = backend.sync.backend.toString() + link.mailboxId
        val usage = exchange?.takeIf { it.first == key }?.second
            ?: DeviceUsage(link, deviceId, relay, prefs.string(CURSOR)?.toLongOrNull() ?: 0).also { exchange = key to it }
        val now = app.clock.now().toEpochMilli()
        val usageDue = now - (prefs.string(USAGE_AT)?.toLongOrNull() ?: 0) >= USAGE_MS
        // Everything again after linking, when a device appears, and weekly, for a device away longer than the
        // relay keeps messages (ADR-0042). Each row keeps its own time, so a resend never undoes a newer change.
        val resend = now - (prefs.string(RESENT)?.toLongOrNull() ?: 0) >= RESEND_MS
        // Usage and habits are read where storage lives, then sent from here.
        app.onStores { stores ->
            val today = today()
            // Right after linking, two weeks of history go out once; later, every day since the last post,
            // so days spent offline are filled in too, the last one with its final count.
            val reports = if (!usageDue) emptyMap() else {
                val days = DeviceUsage.daysToPost(prefs.string(POSTED)?.let { runCatching { LocalDate.parse(it) }.getOrNull() }, today)
                val saved = stores.deviceUsage.between(days.last(), today, mine = true)
                days.associateWith { app.usageReport.mine(it, today, ZoneId.systemDefault(), saved) }.filterValues { it.isNotEmpty() }
            }
            val changes = stores.sync.changes(now, everything = resend)
            val hero = app.game.hero(stores, app.baseXp(stores, today, app.clock.now()), emptyList())
            val heroState = hero.progression.xp to hero.hp
            network.execute { trade(usage, today, reports.takeIf { usageDue }, changes, heroState, resend, stores) }
        }
    }

    private fun trade(
        usage: DeviceUsage,
        today: LocalDate,
        reports: Map<LocalDate, List<DeviceAppMinutes>>?,
        changes: List<SyncChange>,
        heroState: Pair<Int, Int>,
        resent: Boolean,
        stores: OrganizaCore.Storage,
    ) {
        try {
            if (reports != null) {
                reports.forEach { (day, apps) -> usage.post(day, apps.associate { it.app to it.minutes }, apps.associate { it.app to it.category }) }
                prefs.put(mapOf(POSTED to today.toString(), USAGE_AT to app.clock.now().toEpochMilli().toString()))
            }
            val sendHero = if (changes.isNotEmpty() || resent || (lastSharedHero != null && lastSharedHero != heroState)) {
                HeroSnapshot(heroState.first, heroState.second, app.clock.now().toEpochMilli())
            } else {
                null
            }
            if (changes.isNotEmpty() || sendHero != null) {
                usage.share(changes.map { SharedChange(it.key, it.at, it.fields) }, sendHero)
                if (changes.isNotEmpty()) app.onStores { stores.sync.sent(changes) }
                lastSharedHero = heroState
            }
            if (resent) prefs.put(mapOf(RESENT to app.clock.now().toEpochMilli().toString()))
            val received = usage.pull()
            prefs.put(mapOf(CURSOR to usage.cursor.toString()))
            val arrived = usage.takeChanges()
            val arrivedHero = usage.takeHero()
            if (arrived.isNotEmpty() || arrivedHero.isNotEmpty()) {
                app.onStores {
                    val nowInstant = app.clock.now()
                    val before = app.game.hero(stores, app.baseXp(stores, today, nowInstant), emptyList())
                    val peerFainted = arrived.any { it.key.startsWith("rpg_event/") && it.fields?.getOrNull(1) == "fainted" }
                    if (arrived.isNotEmpty()) stores.sync.apply(arrived.map { SyncChange(it.key, it.at, it.fields) })
                    if (!peerFainted && arrivedHero.isNotEmpty()) {
                        val baseXp = app.baseXp(stores, today, nowInstant)
                        val targetXp = (arrivedHero.map { it.xp } + before.progression.xp).max()
                        val targetHp = (arrivedHero.map { it.hp } + before.hp).max()
                        val peerAt = maxOf(arrivedHero.maxOf { it.at }, nowInstant.toEpochMilli())
                        app.game.mergeHigherPeer(stores, baseXp, targetXp, targetHp, peerAt, today)
                    }
                    app.rescheduleReminders()
                    app.requestUiRefresh()
                }
            }
            // A device not heard from before needs everything, so the next exchange resends it, in a moment.
            // Not when this exchange just did: everything was posted before reading, so those devices get it.
            val known = prefs.string(KNOWN)?.split(',')?.filter(String::isNotEmpty)?.toSet().orEmpty()
            if (!known.containsAll(usage.seen)) {
                prefs.put(mapOf(KNOWN to (known + usage.seen).joinToString(",")))
                if (!resent) {
                    prefs.put(mapOf(RESENT to null))
                    network.schedule(::run, SOON_S, TimeUnit.SECONDS)
                }
            }
            lastResult = "Last shared at ${app.clock.now().atZone(ZoneId.systemDefault()).toLocalTime().toString().take(5)}"
            // Kept in the encrypted database, so Metrics can show every device's history (ADR-0031).
            if (received.isNotEmpty()) {
                app.onStores {
                    received.forEach { report ->
                        stores.deviceUsage.put(report.device, report.day, report.minutes.map { (name, minutes) -> DeviceAppMinutes(name, report.categories[name] ?: OTHER, minutes) })
                    }
                    app.requestUiRefresh()
                }
            }
            app.requestUiRefresh()
        } catch (failure: IOException) {
            app.platform.log("device usage exchange failed: ${failure.javaClass.simpleName}")
            fail("The backend could not be reached. Nothing is lost; it is shared on the next try")
        } catch (failure: RuntimeException) {
            app.platform.log("device usage exchange failed: ${failure.javaClass.simpleName}")
            fail("Sharing failed. Nothing is lost; it is shared on the next try")
        }
    }

    private fun fail(text: String) {
        lastResult = text
        app.requestUiRefresh()
    }

    private fun link(): DeviceLink? {
        if (!loaded) {
            // A keyring that cannot be reached means not linked for now; storage reports that problem itself.
            current = runCatching { secrets.get(SECRET) }.getOrElse { return null }?.decodeToString()?.let(DeviceLink::fromCode)
            loaded = true
        }
        return current
    }

    private fun hashed(raw: String): String =
        java.security.MessageDigest.getInstance("SHA-256").digest("organiza-device:$raw".toByteArray()).joinToString("") { "%02x".format(it) }.take(32)

    private fun today(): LocalDate = app.clock.now().atZone(ZoneId.systemDefault()).toLocalDate()

    private companion object {
        const val PREFERENCES = "organiza_devices"
        const val DEVICE = "device"
        const val CURSOR = "cursor"
        const val POSTED = "posted"
        const val OTHER = "Other"
        const val SECRET = "devices-secret"
        const val KNOWN = "known"
        const val USAGE_AT = "usage_at"
        const val RESENT = "resent"
        const val FIRST_S = 30L
        const val SOON_S = 3L
        const val INTERVAL_S = 2 * 60L
        const val USAGE_MS = 20 * 60 * 1000L
        const val RESEND_MS = 7 * 24 * 60 * 60 * 1000L
    }
}
