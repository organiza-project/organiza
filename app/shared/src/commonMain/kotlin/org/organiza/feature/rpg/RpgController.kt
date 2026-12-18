package org.organiza.feature.rpg

import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID
import org.organiza.app.OrganizaCore
import org.organiza.ui.RpgTaskView
import org.organiza.ui.RpgView
import org.organiza.presentation.Badge
import org.organiza.presentation.DailyInput
import org.organiza.presentation.HeroModel
import org.organiza.presentation.Rpg
import org.organiza.presentation.RpgEntry
import org.organiza.storage.InterventionChoice
import org.organiza.storage.RpgKind
import org.organiza.storage.RpgReason
import org.organiza.storage.Setting

/** Habits, dailies and to-dos with health and XP (ADR-0019). The rules live in core's [Rpg]. */
class RpgController(private val app: OrganizaCore) {
    fun add(kind: RpgKind, title: String, reminderMinute: Int? = null) = edit { stores, _ ->
        val clean = title.trim().take(MAX_TITLE)
        if (clean.isNotEmpty()) {
            stores.rpg.addTask(UUID.randomUUID().toString(), kind, clean, app.clock.now(), reminderMinute.takeIf { kind == RpgKind.DAILY })
            if (kind == RpgKind.DAILY && reminderMinute != null) app.rescheduleReminders()
        }
    }

    fun update(id: String, title: String, reminderMinute: Int?) = edit { stores, _ ->
        val clean = title.trim().take(MAX_TITLE)
        val existing = stores.rpg.tasks().firstOrNull { it.id == id } ?: return@edit
        if (clean.isNotEmpty()) {
            stores.rpg.updateTask(id, clean, reminderMinute.takeIf { existing.kind == RpgKind.DAILY })
            if (existing.kind == RpgKind.DAILY) app.rescheduleReminders()
        }
    }

    fun habit(id: String, up: Boolean) = edit { stores, today ->
        if (up) log(stores, RpgReason.HABIT_UP, id, today, Rpg.HABIT_UP) else log(stores, RpgReason.HABIT_DOWN, id, today, Rpg.HABIT_DOWN)
    }

    fun daily(id: String, done: Boolean) = edit { stores, today ->
        val checked = today in stores.rpg.dailyChecks()[id].orEmpty()
        if (done && !checked) log(stores, RpgReason.DAILY, id, today, Rpg.DAILY, "daily:$id:$today")
        if (!done && checked) stores.rpg.uncheck(id, today)
    }

    fun complete(id: String) = edit { stores, today ->
        if (stores.rpg.tasks().any { it.id == id && it.kind == RpgKind.TODO && it.doneAt == null }) {
            stores.rpg.complete(id, app.clock.now())
            log(stores, RpgReason.TODO, id, today, Rpg.TODO, "todo:$id")
        }
    }

    fun delete(id: String) = edit { stores, _ ->
        stores.rpg.delete(id)
        app.rescheduleReminders()
    }

    /**
     * Charges the days since the last settlement for undone dailies and broken focus blocks, then
     * faints the hero at zero health. Storage thread, on every refresh; a day is charged once.
     */
    fun settle(stores: OrganizaCore.Storage, today: LocalDate, zone: ZoneId, baseXp: Int) {
        val settled = stores.settings.text(Setting.RPG_SETTLED)?.let(LocalDate::parse)
        if (settled != null && settled < today.minusDays(1)) {
            val from = maxOf(settled.plusDays(1), today.minusDays(MAX_CATCH_UP))
            val checks = stores.rpg.dailyChecks()
            val dailies = stores.rpg.tasks().filter { it.kind == RpgKind.DAILY }.map {
                DailyInput(it.id, it.createdAt.atZone(zone).toLocalDate(), checks[it.id].orEmpty())
            }
            // An override inside a session breaks that focus block; limits outside sessions do not.
            val broken = stores.interventions.between(from.atStartOfDay(zone).toInstant(), today.atStartOfDay(zone).toInstant())
                .filter { it.choice == InterventionChoice.OVERRODE && it.sessionId != null }
                .groupingBy { it.at.atZone(zone).toLocalDate() }
                .eachCount()
            Rpg.missed(from, today, dailies, broken).groupBy { it.first }.forEach { (day, entries) ->
                entries.forEachIndexed { index, (_, entry) ->
                    // Every device charges the same missed dailies, so they share ids and count once after sync;
                    // a broken block is this device's own override, so its id is new.
                    if (entry == Rpg.MISSED_DAILY) log(stores, RpgReason.MISSED_DAILY, null, day, entry, "missed:$day:$index")
                    else log(stores, RpgReason.BROKE_BLOCK, null, day, entry)
                }
            }
        }
        if (settled == null || settled < today.minusDays(1)) stores.settings.setText(Setting.RPG_SETTLED, today.minusDays(1).toString())
        val entries = entries(stores)
        if (Rpg.hero(baseXp, entries).hp == 0) {
            val total = baseXp + entries.sumOf { it.xp }
            log(stores, RpgReason.FAINTED, null, today, Rpg.faint(total), "faint:$today:$total")
            app.showMessage("You fainted. Health is full again, and you restarted at level 1")
        }
    }

    /**
     * Adopts a synced peer device's higher XP and HP so linked devices converge to the bigger device (ADR-0044).
     * Logs a `local_sync:` event skipped by SyncStore so it never echoes into an additive loop.
     */
    fun mergeHigherPeer(stores: OrganizaCore.Storage, baseXp: Int, peerXp: Int, peerHp: Int, peerAt: Long, today: LocalDate) {
        val current = hero(stores, baseXp, emptyList())
        val myXp = current.progression.xp
        val myHp = current.hp
        val xpDelta = (peerXp - myXp).coerceAtLeast(0)
        val hpDelta = if (peerAt >= stores.rpg.latestLossAt()) (peerHp - myHp).coerceAtLeast(0) else 0
        if (xpDelta > 0 || hpDelta > 0) {
            val uid = "local_sync:$peerAt:$xpDelta:$hpDelta"
            log(stores, RpgReason.HABIT_UP, null, today, RpgEntry(xp = xpDelta, hp = hpDelta), uid)
        }
    }

    fun hero(stores: OrganizaCore.Storage, baseXp: Int, badges: List<Badge>): HeroModel = Rpg.hero(baseXp, entries(stores), badges)

    fun view(stores: OrganizaCore.Storage, today: LocalDate, hero: HeroModel): RpgView {
        val checks = stores.rpg.dailyChecks()
        val tasks = stores.rpg.tasks().filter { it.doneAt == null }.map { task ->
            RpgTaskView(task.id, task.kind, task.title, task.kind == RpgKind.DAILY && today in checks[task.id].orEmpty(), task.reminderMinute)
        }
        val progression = hero.progression
        return RpgView(
            hero.hp, hero.maxHp, hero.badge, progression.fraction, "${progression.toNext} XP to level ${progression.level + 1}", tasks,
            progression.level, progression.rank, progression.rankLine,
        )
    }

    private fun entries(stores: OrganizaCore.Storage) = stores.rpg.entries().map { (xp, hp) -> RpgEntry(xp, hp) }

    private fun log(stores: OrganizaCore.Storage, reason: RpgReason, id: String?, day: LocalDate, entry: RpgEntry, uid: String = UUID.randomUUID().toString()) =
        stores.rpg.log(reason, id, day, entry.xp, entry.hp, app.clock.now(), uid)

    private fun edit(work: (OrganizaCore.Storage, LocalDate) -> Unit) = app.onStores { stores ->
        work(stores, app.clock.now().atZone(ZoneId.systemDefault()).toLocalDate())
        app.devices.soon()
        app.requestUiRefresh()
    }

    private companion object {
        const val MAX_TITLE = 80
        // Health bottoms out at zero long before a week of misses, so older days change nothing.
        const val MAX_CATCH_UP = 7L
    }
}
