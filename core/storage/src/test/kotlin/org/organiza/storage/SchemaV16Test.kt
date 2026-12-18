package org.organiza.storage

import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import org.organiza.testing.JdbcDatabase

class SchemaV16Test {
    private val db = JdbcDatabase()

    @Test
    fun `upgrading from v15 keeps tasks and adds optional daily reminders and habit rename`() {
        Migrations.migrate(db, 15)
        val now = Instant.parse("2026-12-18T10:00:00Z")
        db.execute("INSERT INTO rpg_task (id, kind, title, created_at_ms) VALUES ('d1', 'daily', 'Stretch', ?)", listOf(now.toEpochMilli()))
        Migrations.migrate(db)

        val rpg = RpgStore(db)
        assertEquals(null, rpg.tasks().single().reminderMinute)
        rpg.updateTask("d1", "Morning stretch", 9 * 60 + 30)
        val updated = rpg.tasks().single()
        assertEquals("Morning stretch", updated.title)
        assertEquals(9 * 60 + 30, updated.reminderMinute)
        assertEquals(listOf(Reminder("daily-d1", "Morning stretch", 9 * 60 + 30)), rpg.dailyReminders("daily-"))

        val habits = HabitStore(db)
        habits.add("h1", "Read", HabitPlan.DAILY, now)
        habits.rename("h1", "Read 20 pages")
        assertEquals("Read 20 pages", habits.active().single().name)
    }
}
