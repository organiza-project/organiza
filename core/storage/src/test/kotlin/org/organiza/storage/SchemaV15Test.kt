package org.organiza.storage

import kotlin.test.Test
import kotlin.test.assertEquals
import org.organiza.testing.JdbcDatabase

class SchemaV15Test {
    private val db = JdbcDatabase()

    @Test
    fun `upgrading gives every XP event its own id and keeps the totals`() {
        Migrations.migrate(db, 14)
        repeat(3) { db.execute("INSERT INTO rpg_event (reason, local_date, xp, hp, at_ms) VALUES ('habit_up', '2026-11-30', 5, 0, $it)") }
        Migrations.migrate(db)
        assertEquals(3, db.query("SELECT DISTINCT uid FROM rpg_event WHERE uid IS NOT NULL") { it.string(0) }.size)
        assertEquals(listOf(5 to 0, 5 to 0, 5 to 0), RpgStore(db).entries())
    }
}
