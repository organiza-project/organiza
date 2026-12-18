package org.organiza.storage

import java.time.Instant
import java.time.LocalDate
import java.util.UUID

public enum class RpgKind { HABIT, DAILY, TODO }

public enum class RpgReason { HABIT_UP, HABIT_DOWN, DAILY, TODO, MISSED_DAILY, BROKE_BLOCK, FAINTED }

/** A habit, daily or to-do (ADR-0019). [doneAt] is set only on a finished to-do; [reminderMinute] is optional on dailies. */
public data class RpgTask(
    val id: String,
    val kind: RpgKind,
    val title: String,
    val createdAt: Instant,
    val doneAt: Instant?,
    val reminderMinute: Int? = null,
)

public class RpgStore(private val db: Database) {
    public fun addTask(id: String, kind: RpgKind, title: String, at: Instant, reminderMinute: Int? = null) {
        db.execute(
            "INSERT INTO rpg_task (id, kind, title, created_at_ms, reminder_minute) VALUES (?, ?, ?, ?, ?)",
            listOf(id, kind.name.lowercase(), title, at.toEpochMilli(), reminderMinute?.toLong()),
        )
    }

    public fun updateTask(id: String, title: String, reminderMinute: Int?) {
        db.execute(
            "UPDATE rpg_task SET title = ?, reminder_minute = ? WHERE id = ?",
            listOf(title, reminderMinute?.toLong(), id),
        )
    }

    public fun tasks(): List<RpgTask> =
        db.query("SELECT id, kind, title, created_at_ms, done_at_ms, reminder_minute FROM rpg_task ORDER BY created_at_ms, id") { row ->
            RpgTask(
                row.string(0).orEmpty(),
                RpgKind.valueOf(row.string(1).orEmpty().uppercase()),
                row.string(2).orEmpty(),
                Instant.ofEpochMilli(row.long(3) ?: 0),
                row.long(4)?.let(Instant::ofEpochMilli),
                row.long(5)?.toInt(),
            )
        }

    /** Dailies that have a reminder time set, prefixed with [prefix] so alarm IDs stay distinct from habits. */
    public fun dailyReminders(prefix: String): List<Reminder> = db.query(
        "SELECT id, title, reminder_minute FROM rpg_task WHERE kind = 'daily' AND reminder_minute IS NOT NULL ORDER BY reminder_minute",
    ) { row -> Reminder(prefix + row.string(0).orEmpty(), row.string(1).orEmpty(), row.long(2)?.toInt() ?: 0) }

    public fun complete(id: String, at: Instant) {
        db.execute("UPDATE rpg_task SET done_at_ms = ? WHERE id = ? AND kind = 'todo'", listOf(at.toEpochMilli(), id))
    }

    public fun delete(id: String) {
        db.execute("DELETE FROM rpg_task WHERE id = ?", listOf(id))
    }

    /**
     * [uid] names the event on every device (ADR-0042): one that two devices could both log, such as a
     * daily's check, gets the same uid on both, so it counts once after sync. Otherwise it is random.
     */
    public fun log(reason: RpgReason, taskId: String?, day: LocalDate, xp: Int, hp: Int, at: Instant, uid: String = UUID.randomUUID().toString()) {
        db.execute(
            "INSERT OR IGNORE INTO rpg_event (task_id, reason, local_date, xp, hp, at_ms, uid) VALUES (?, ?, ?, ?, ?, ?, ?)",
            listOf(taskId, reason.name.lowercase(), day.toString(), xp.toLong(), hp.toLong(), at.toEpochMilli(), uid),
        )
    }

    /** Removes a daily's check for [day], and the XP it earned. */
    public fun uncheck(taskId: String, day: LocalDate) {
        db.execute("DELETE FROM rpg_event WHERE task_id = ? AND local_date = ? AND reason = 'daily'", listOf(taskId, day.toString()))
    }

    public fun dailyChecks(): Map<String, Set<LocalDate>> =
        db.query("SELECT task_id, local_date FROM rpg_event WHERE reason = 'daily' AND task_id IS NOT NULL") { row ->
            row.string(0).orEmpty() to LocalDate.parse(row.string(1))
        }.groupBy({ it.first }, { it.second }).mapValues { it.value.toSet() }

    /** Every XP and HP change, oldest first, as (xp, hp). */
    public fun entries(): List<Pair<Int, Int>> =
        // By time, so synced devices apply events in the same order; then in the order they were logged here.
        db.query("SELECT xp, hp FROM rpg_event ORDER BY at_ms, id") { row -> (row.long(0) ?: 0).toInt() to (row.long(1) ?: 0).toInt() }

    /** Timestamp in epoch ms of the latest HP loss event on this device, or 0 if none. */
    public fun latestLossAt(): Long =
        db.query("SELECT MAX(at_ms) FROM rpg_event WHERE hp < 0") { row -> row.long(0) ?: 0L }.singleOrNull() ?: 0L
}
