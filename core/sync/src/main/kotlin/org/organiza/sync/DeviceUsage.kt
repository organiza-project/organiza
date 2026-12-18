package org.organiza.sync

import java.time.LocalDate
import java.time.format.DateTimeParseException
import java.util.Base64
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.int
import kotlinx.serialization.json.long
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import org.organiza.relay.RelayCrypto
import org.organiza.relay.Relay

/**
 * A secret this person's devices share, and what it derives (ADR-0028). The relay learns only
 * [mailboxId]; the secret moves between devices as [code], copied by the person like an invite.
 */
public class DeviceLink private constructor(private val secret: ByteArray) {
    private val salt = "organiza-devices-v1".toByteArray()
    public val mailboxId: String = RelayCrypto.hkdf(secret, salt, "mailbox".toByteArray(), KEY_BYTES).joinToString("") { "%02x".format(it) }
    private val key = RelayCrypto.hkdf(secret, salt, "envelope".toByteArray(), KEY_BYTES)
    private val associated = salt + mailboxId.toByteArray()

    public val code: String get() = PREFIX + Base64.getUrlEncoder().withoutPadding().encodeToString(secret)

    /** Today's minutes, padded to whole kilobytes so the relay cannot tell how many apps there are. */
    internal fun seal(report: DeviceReport): ByteArray {
        val entries = report.minutes.entries.sortedByDescending { it.value }.toMutableList()
        var json = encode(report, entries)
        // The relay takes at most 8 KB; the least used apps are left out first.
        while (json.size > MAX_PLAIN && entries.isNotEmpty()) json = encode(report, entries.also { it.removeAt(it.lastIndex) })
        return sealPadded(json)
    }

    private fun sealPadded(json: ByteArray): ByteArray =
        RelayCrypto.seal(key, json + ByteArray((BLOCK - json.size % BLOCK) % BLOCK) { ' '.code.toByte() }, associated)

    private fun encode(device: String, changes: List<SharedChange>, hero: HeroSnapshot? = null): ByteArray = buildJsonObject {
        put("type", CHANGES)
        put("device", device)
        hero?.let { h ->
            putJsonObject("hero") {
                put("xp", h.xp)
                put("hp", h.hp)
                put("at", h.at)
            }
        }
        put(
            "changes",
            JsonArray(
                changes.map { change ->
                    JsonArray(listOf(JsonPrimitive(change.key), JsonPrimitive(change.at), change.fields?.let { fields -> JsonArray(fields.map(::JsonPrimitive)) } ?: JsonNull))
                },
            ),
        )
    }.toString().toByteArray()

    /** Changes to habits and tasks (ADR-0042), in as many sealed messages as they need, each padded like a report. */
    internal fun seal(device: String, changes: List<SharedChange>, hero: HeroSnapshot? = null): List<ByteArray> {
        val messages = mutableListOf<ByteArray>()
        var batch = mutableListOf<SharedChange>()
        for (change in changes) {
            val h = if (messages.isEmpty()) hero else null
            if (batch.isNotEmpty() && encode(device, batch + change, h).size > MAX_PLAIN) {
                messages += sealPadded(encode(device, batch, h))
                batch = mutableListOf()
            }
            batch += change
        }
        if (batch.isNotEmpty() || (messages.isEmpty() && hero != null)) {
            messages += sealPadded(encode(device, batch, if (messages.isEmpty()) hero else null))
        }
        return messages
    }

    /** Null for anything damaged, from another link, or of a kind this version does not know. */
    internal fun openAny(data: ByteArray): Sealed? {
        val plain = RelayCrypto.open(key, data, associated) ?: return null
        return try {
            val root = Json.parseToJsonElement(plain.decodeToString()) as JsonObject
            when ((root["type"] as? JsonPrimitive)?.content) {
                CHANGES -> {
                    val heroObj = root["hero"] as? JsonObject
                    val hero = heroObj?.let { h ->
                        HeroSnapshot(
                            (h["xp"] as JsonPrimitive).int,
                            (h["hp"] as JsonPrimitive).int,
                            (h["at"] as JsonPrimitive).long,
                        )
                    }
                    Sealed.Changes(
                        (root["device"] as JsonPrimitive).content,
                        (root["changes"] as JsonArray).map { item ->
                            val (key, at, fields) = item as JsonArray
                            SharedChange(
                                (key as JsonPrimitive).content,
                                (at as JsonPrimitive).long,
                                (fields as? JsonArray)?.map { (it as JsonPrimitive).contentOrNull },
                            )
                        },
                        hero,
                    )
                }
                else -> open(root)
            }
        } catch (_: IllegalArgumentException) {
            null
        } catch (_: ClassCastException) {
            null
        } catch (_: NullPointerException) {
            null
        } catch (_: IndexOutOfBoundsException) {
            null
        }
    }

    /** Null for anything damaged, from another link, or not a report. */
    internal fun open(data: ByteArray): DeviceReport? = openAny(data) as? DeviceReport

    private fun open(root: JsonObject): DeviceReport? {
        return try {
            DeviceReport(
                (root["device"] as JsonPrimitive).content,
                LocalDate.parse((root["day"] as JsonPrimitive).content),
                (root["minutes"] as JsonObject).mapValues { (_, value) -> (value as JsonPrimitive).longOrNull ?: 0 },
                // Reports from before categories were sent have none.
                (root["categories"] as? JsonObject)?.mapValues { (_, value) -> (value as JsonPrimitive).content }.orEmpty(),
            )
        } catch (_: IllegalArgumentException) {
            null
        } catch (_: ClassCastException) {
            null
        } catch (_: NullPointerException) {
            null
        } catch (_: DateTimeParseException) {
            null
        }
    }

    private fun encode(report: DeviceReport, entries: List<Map.Entry<String, Long>>): ByteArray = buildJsonObject {
        put("device", report.device)
        put("day", report.day.toString())
        putJsonObject("minutes") { entries.forEach { (app, minutes) -> put(app, minutes) } }
        putJsonObject("categories") { entries.forEach { (app, _) -> report.categories[app]?.let { put(app, it) } } }
    }.toString().toByteArray()

    public companion object {
        private const val PREFIX = "organiza-devices:"
        private const val KEY_BYTES = 32
        private const val BLOCK = 1024
        private const val MAX_PLAIN = 7 * BLOCK
        private const val CHANGES = "changes"
        private const val KDF_ITERATIONS = 100_000

        public fun create(): DeviceLink = DeviceLink(RelayCrypto.randomBytes(KEY_BYTES))

        /**
         * Derives a deterministic E2EE link secret on-device from the account credentials (ADR-0044),
         * so signing in on a second device links automatically without pasting a device code.
         */
        public fun fromAccount(email: String, password: String, backendUrl: String): DeviceLink {
            val salt = "organiza-auto-link-v1:${backendUrl.trim().trimEnd('/').lowercase()}:${email.trim().lowercase()}".toByteArray()
            val spec = PBEKeySpec(password.toCharArray(), salt, KDF_ITERATIONS, KEY_BYTES * 8)
            val secret = try {
                SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
            } finally {
                spec.clearPassword()
            }
            return DeviceLink(secret)
        }

        /** The link a code from another device carries, or null when it is not one. */
        public fun fromCode(code: String): DeviceLink? {
            val text = code.trim().takeIf { it.startsWith(PREFIX) }?.removePrefix(PREFIX) ?: return null
            val secret = try {
                Base64.getUrlDecoder().decode(text)
            } catch (_: IllegalArgumentException) {
                return null
            }
            return secret.takeIf { it.size == KEY_BYTES }?.let(::DeviceLink)
        }
    }
}

/** Hero XP and HP snapshot carried inside a sealed changes envelope (ADR-0044). */
public data class HeroSnapshot(val xp: Int, val hp: Int, val at: Long)

/** What a sealed message holds: a day's usage, or changes to habits and tasks (with optional hero stats). */
public sealed interface Sealed {
    /** A batch of [SharedChange]s from [device], optionally carrying [hero] XP/HP stats. */
    public data class Changes(val device: String, val changes: List<SharedChange>, val hero: HeroSnapshot? = null) : Sealed
}

/** One device's minutes per app for one day, apps named in lower case so every OS agrees. */
public data class DeviceReport(
    val device: String,
    val day: LocalDate,
    val minutes: Map<String, Long>,
    val categories: Map<String, String> = emptyMap(),
) : Sealed

/**
 * One synced row of habits, dailies, to-dos or the XP log, as of [at] in epoch ms (ADR-0042): its
 * values in a fixed order, or null when it was deleted. Storage gives it meaning; here it is sealed.
 */
public data class SharedChange(val key: String, val at: Long, val fields: List<String?>?)

/**
 * The exchange through a relay (ADR-0028): this device posts its day, and keeps the latest day of
 * every other device. Reports carry the whole day, so a missed one is mended by the next.
 * [cursor] is where the last pull stopped; the caller keeps it between runs.
 */
public class DeviceUsage(
    private val link: DeviceLink,
    private val self: String,
    private val relay: Relay,
    cursor: Long = 0,
) {
    public var cursor: Long = cursor
        private set

    /** The latest report of each other device for each day, yesterday and later. */
    private val latest = mutableMapOf<Pair<String, LocalDate>, DeviceReport>()

    /** Throws [java.io.IOException] when the relay cannot be reached. */
    @Synchronized
    public fun post(day: LocalDate, minutes: Map<String, Long>, categories: Map<String, String> = emptyMap()) {
        val report = DeviceReport(self, day, minutes, categories)
        relay.append(link.mailboxId, link.seal(report))
    }

    /** Sends [changes] (and optional [hero] XP/HP snapshot) to the other devices. Throws [java.io.IOException] when unreachable. */
    @Synchronized
    public fun share(changes: List<SharedChange>, hero: HeroSnapshot? = null) {
        link.seal(self, changes, hero).forEach { relay.append(link.mailboxId, it) }
    }

    /** Changes from the other devices that arrived since the last call, oldest first. */
    @Synchronized
    public fun takeChanges(): List<SharedChange> = arrived.toList().also { arrived.clear() }

    /** Hero snapshots from other devices that arrived since the last call. */
    @Synchronized
    public fun takeHero(): List<HeroSnapshot> = arrivedHero.toList().also { arrivedHero.clear() }

    private val arrived = mutableListOf<SharedChange>()
    private val arrivedHero = mutableListOf<HeroSnapshot>()

    /** Every other device heard from since this exchange started. */
    public val seen: Set<String> get() = synchronized(this) { heard.toSet() }

    private val heard = mutableSetOf<String>()

    /**
     * Reads every message after [cursor], and returns the other devices' reports that arrived, oldest first;
     * their changes wait in [takeChanges]. Throws [java.io.IOException] when the relay cannot be reached.
     */
    @Synchronized
    public fun pull(): List<DeviceReport> {
        val received = mutableListOf<DeviceReport>()
        while (true) {
            val messages = relay.fetch(link.mailboxId, cursor)
            if (messages.isEmpty()) return received
            for (message in messages) {
                cursor = maxOf(cursor, message.cursor)
                val sealed = link.openAny(message.data) ?: continue
                if (sealed is Sealed.Changes) {
                    if (sealed.device != self) {
                        arrived += sealed.changes
                        sealed.hero?.let { arrivedHero += it }
                        heard += sealed.device
                    }
                    continue
                }
                val report = (sealed as DeviceReport).takeIf { it.device != self } ?: continue
                heard += report.device
                // Messages come in the order they were sent, so each replaces the last of its device and day.
                latest[report.device to report.day] = report
                received += report
            }
            // Devices in other time zones may still be on yesterday; anything older is done with.
            val oldest = latest.keys.maxOfOrNull { it.second }?.minusDays(1)
            if (oldest != null) latest.keys.removeAll { it.second.isBefore(oldest) }
        }
    }

    /** Minutes of [app], by its name, on the other devices on [day]. */
    @Synchronized
    public fun minutes(app: String, day: LocalDate): Long =
        latest.values.filter { it.day == day }.sumOf { report -> report.minutes.entries.filter { key(it.key) == key(app) }.sumOf { it.value } }

    /** How many other devices reported [day]. */
    @Synchronized
    public fun devices(day: LocalDate): Int = latest.values.count { it.day == day }

    private fun key(app: String) = app.trim().lowercase()

    public companion object {
        /** Days of history a device posts right after linking, and at most after a gap. */
        public const val BACKFILL_DAYS: Long = 14

        /** Newest first: every day since [posted], which gets its final count, or two weeks when nothing was posted yet. */
        public fun daysToPost(posted: LocalDate?, today: LocalDate): List<LocalDate> {
            val since = maxOf(posted ?: LocalDate.MIN, today.minusDays(BACKFILL_DAYS - 1))
            return generateSequence(today) { it.minusDays(1) }.takeWhile { !it.isBefore(since) }.toList()
        }
    }
}
