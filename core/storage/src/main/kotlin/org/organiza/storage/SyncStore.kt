package org.organiza.storage

import java.security.MessageDigest

/**
 * One synced row as of [at] (epoch ms): its column values in a fixed order, or null when it was deleted.
 * [key] names the table and the row, such as `habit_log/<habit>/<day>`.
 */
public data class SyncChange(val key: String, val at: Long, val fields: List<String?>?)

/**
 * Habits, their check-ins and minutes, dailies, to-dos and the XP log, as rows that sync between a
 * person's own devices (ADR-0042). [changes] finds what changed since the last [sent] or [apply], and
 * [apply] takes another device's changes, the later change to a row winning. The sealing is core/sync's.
 */
public class SyncStore(private val db: Database) {
    // When each unsent change was first found, so a retry after a failed send keeps that time and never beats
    // a change another device made meanwhile. In memory: a restart while offline stamps them again.
    private var firstSeen = mapOf<String, Pair<String?, Long>>()

    // The scan is skipped while nothing was written since the last one; total_changes() counts this
    // connection's writes, so another device's changes, applied here, count too.
    private var scannedAt = -1L
    private var found = emptyList<SyncChange>()

    /**
     * Rows added, edited or deleted since they were last sent or received, each stamped with when it was
     * first found here, [at] at the latest. With [everything], the rest too, each with the time it last
     * changed, so a device that joined late or was away for longer than the relay keeps messages catches
     * up without undoing anything newer.
     */
    public fun changes(at: Long, everything: Boolean = false): List<SyncChange> {
        val writes = db.query("SELECT total_changes()") { it.long(0) ?: 0 }.single()
        if (!everything && writes == scannedAt) return found
        val current = records()
        val known = db.query("SELECT key, hash, at_ms FROM sync_record") { Triple(it.string(0).orEmpty(), it.string(1), it.long(2) ?: 0) }
            .associate { (key, hash, time) -> key to (hash to time) }
        val seen = mutableMapOf<String, Pair<String?, Long>>()
        fun stamp(key: String, hash: String?): Long =
            (firstSeen[key]?.takeIf { it.first == hash }?.second ?: at).also { seen[key] = hash to it }
        val changed = current.mapNotNull { (key, fields) ->
            val (hash, time) = known[key] ?: (null to 0L)
            val now = hash(fields)
            when {
                hash != now -> SyncChange(key, stamp(key, now), fields)
                everything -> SyncChange(key, time, fields)
                else -> null
            }
        }
        val deleted = known.filter { (key, record) -> key !in current && (record.first != null || everything) }
            .map { (key, record) -> SyncChange(key, if (record.first != null) stamp(key, null) else record.second, null) }
        firstSeen = seen
        return (changed + deleted).also {
            if (!everything) {
                scannedAt = writes
                found = it
            }
        }
    }

    /** Remembers [changes] as sent, so they go out once. */
    public fun sent(changes: List<SyncChange>): Unit = db.transaction { changes.forEach(::remember) }

    /** Applies another device's [changes] where they are newer than what this device knows. */
    public fun apply(changes: List<SyncChange>): Unit = db.transaction {
        val known = db.query("SELECT key, hash, at_ms FROM sync_record") { Triple(it.string(0).orEmpty(), it.string(1), it.long(2) ?: 0) }
            .associate { (key, hash, at) -> key to (at to hash) }
        // Parents first, so a check-in finds its habit and an event its task.
        changes.sortedBy { change -> tables.indexOfFirst { change.key.startsWith(it.prefix) } }.forEach { change ->
            val table = tables.firstOrNull { change.key.startsWith(it.prefix) } ?: return@forEach
            val keys = change.key.removePrefix(table.prefix).split('/')
            if (keys.size != table.keys.size) return@forEach
            val mine = known[change.key]
            val theirs = change.fields?.let(::hash)
            // The later change wins; on a tie, the larger hash, so both devices pick the same one.
            if (mine != null && (change.at < mine.first || (change.at == mine.first && (theirs ?: "") <= (mine.second ?: "")))) return@forEach
            if (change.fields == null) {
                db.execute("DELETE FROM ${table.name} WHERE ${table.where()}", keys)
                remember(change)
            } else if (change.fields.size == table.columns.size && table.write(keys, change.fields)) {
                remember(change)
            }
            // A row whose parent has not arrived stays unremembered, so it is never sent back as deleted.
        }
    }

    private fun remember(change: SyncChange) = db.execute(
        "INSERT INTO sync_record (key, hash, at_ms) VALUES (?, ?, ?) ON CONFLICT (key) DO UPDATE SET hash = excluded.hash, at_ms = excluded.at_ms",
        listOf(change.key, change.fields?.let(::hash), change.at),
    )

    private fun records(): Map<String, List<String?>> = tables.flatMap { table ->
        val columns = (table.keys + table.columns.map { it.first }).joinToString()
        val extra = if (table.name == "rpg_event") " AND uid NOT LIKE 'local_sync:%'" else ""
        db.query("SELECT $columns FROM ${table.name} WHERE ${table.keys.joinToString(" AND ") { "$it IS NOT NULL" }}$extra") { row ->
            val keys = table.keys.indices.map { row.string(it).orEmpty() }
            val fields = table.columns.mapIndexed { index, (_, integer) ->
                val at = table.keys.size + index
                if (integer) row.long(at)?.toString() else row.string(at)
            }
            table.prefix + keys.joinToString("/") to fields
        }
    }.toMap()

    private fun hash(fields: List<String?>): String =
        MessageDigest.getInstance("SHA-256").digest(fields.joinToString("\u0000") { it ?: "\u0001" }.toByteArray())
            .joinToString("") { "%02x".format(it) }.take(HASH_CHARS)

    /** A synced table: its key columns, then its other columns with whether each holds an integer. */
    private inner class Table(val name: String, val keys: List<String>, val columns: List<Pair<String, Boolean>>, val parent: Pair<String, String>? = null) {
        val prefix = "$name/"

        fun where() = keys.joinToString(" AND ") { "$it = ?" }

        /** Writes the row; false when its parent row is missing. */
        fun write(keys: List<String>, fields: List<String?>): Boolean {
            val values = fields.mapIndexed { index, value -> if (columns[index].second) value?.toLongOrNull() else value }.toMutableList<Any?>()
            parent?.let { (column, parentTable) ->
                val at = columns.indexOfFirst { it.first == column }
                val id = if (at >= 0) values[at] else keys[this.keys.indexOf(column)]
                val present = id != null && db.query("SELECT 1 FROM $parentTable WHERE id = ?", listOf(id)) { 1 }.isNotEmpty()
                // An event outlives its task; a check-in cannot outlive its habit.
                if (!present) if (at >= 0) values[at] = null else return false
            }
            val exists = db.query("SELECT 1 FROM $name WHERE ${where()}", keys) { 1 }.isNotEmpty()
            if (exists) {
                db.execute("UPDATE $name SET ${columns.joinToString { "${it.first} = ?" }} WHERE ${where()}", values + keys)
            } else {
                val all = this.keys + columns.map { it.first }
                db.execute("INSERT OR IGNORE INTO $name (${all.joinToString()}) VALUES (${all.joinToString { "?" }})", keys + values)
            }
            return db.query("SELECT 1 FROM $name WHERE ${where()}", keys) { 1 }.isNotEmpty()
        }
    }

    private val tables = listOf(
        Table(
            "habit", listOf("id"),
            listOf(
                "name" to false, "criterion_kind" to false, "criterion_target" to false, "criterion_limit_ms" to true,
                "created_at_ms" to true, "archived_at_ms" to true, "frequency" to false, "target" to true,
                "reminder_minute" to true, "goal_minutes" to true, "linked_package" to false,
            ),
        ),
        Table("rpg_task", listOf("id"), listOf("kind" to false, "title" to false, "created_at_ms" to true, "done_at_ms" to true, "reminder_minute" to true)),
        Table("habit_log", listOf("habit_id", "local_date"), listOf("success" to true), parent = "habit_id" to "habit"),
        Table("habit_minutes", listOf("habit_id", "local_date"), listOf("minutes" to true), parent = "habit_id" to "habit"),
        Table(
            "rpg_event", listOf("uid"),
            listOf("task_id" to false, "reason" to false, "local_date" to false, "xp" to true, "hp" to true, "at_ms" to true),
            parent = "task_id" to "rpg_task",
        ),
    )

    private companion object {
        const val HASH_CHARS = 32
    }
}
