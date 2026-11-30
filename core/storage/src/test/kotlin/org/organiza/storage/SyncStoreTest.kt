package org.organiza.storage

import java.time.Instant
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.organiza.testing.JdbcDatabase

class SyncStoreTest {
    private val day = LocalDate.of(2026, 11, 30)
    private val at = Instant.parse("2026-11-30T09:00:00Z")

    private class Device {
        val db = JdbcDatabase().also { Migrations.migrate(it) }
        val habits = HabitStore(db)
        val rpg = RpgStore(db)
        val sync = SyncStore(db)
    }

    private val phone = Device()
    private val laptop = Device()

    /** What one exchange does: post this device's changes, then apply the other's. */
    private fun send(from: Device, to: Device, now: Long): List<SyncChange> =
        from.sync.changes(now).also { from.sync.sent(it); to.sync.apply(it) }

    @Test
    fun `habits, check-ins, minutes, tasks and XP reach the other device the same`() {
        phone.habits.add("h", "Read", HabitPlan(HabitFrequency.DAILY, 1, 540, goalMinutes = 20), at)
        phone.habits.mark("h", day, true)
        phone.habits.logMinutes("h", day, 25)
        phone.rpg.addTask("t", RpgKind.DAILY, "Stretch", at)
        phone.rpg.log(RpgReason.DAILY, "t", day, 10, 0, at, uid = "daily:t:$day")
        phone.rpg.log(RpgReason.HABIT_UP, null, day, 5, 0, at.plusSeconds(1))

        send(phone, laptop, 1_000)

        assertEquals(listOf(StoredHabit("h", "Read")), laptop.habits.active())
        assertEquals(phone.habits.plan("h"), laptop.habits.plan("h"))
        assertEquals(mapOf(day to true), laptop.habits.results("h", day, day.plusDays(1)))
        assertEquals(25, laptop.habits.loggedMinutes("h", day))
        assertEquals(phone.rpg.tasks(), laptop.rpg.tasks())
        assertEquals(phone.rpg.entries(), laptop.rpg.entries())
        assertEquals(mapOf("t" to setOf(day)), laptop.rpg.dailyChecks())
    }

    @Test
    fun `what arrived is never sent back, and nothing unchanged is sent twice`() {
        phone.habits.add("h", "Read", at)
        send(phone, laptop, 1_000)
        assertEquals(emptyList(), laptop.sync.changes(2_000))
        assertEquals(emptyList(), phone.sync.changes(2_000))
    }

    @Test
    fun `the later change to a record wins on both devices`() {
        phone.habits.add("h", "Read", at)
        send(phone, laptop, 1_000)
        phone.habits.setPlan("h", HabitPlan(HabitFrequency.DAILY, 1, 9 * 60))
        laptop.habits.setPlan("h", HabitPlan(HabitFrequency.DAILY, 1, 10 * 60))

        val early = phone.sync.changes(2_000).also { phone.sync.sent(it) }
        val late = laptop.sync.changes(3_000).also { laptop.sync.sent(it) }
        laptop.sync.apply(early)
        phone.sync.apply(late)

        assertEquals(10 * 60, phone.habits.plan("h")?.reminderMinute)
        assertEquals(10 * 60, laptop.habits.plan("h")?.reminderMinute)
    }

    @Test
    fun `a deleted to-do and an unchecked daily are gone on the other device too`() {
        phone.rpg.addTask("todo", RpgKind.TODO, "Taxes", at)
        phone.rpg.addTask("d", RpgKind.DAILY, "Walk", at)
        phone.rpg.log(RpgReason.DAILY, "d", day, 10, 0, at, uid = "daily:d:$day")
        send(phone, laptop, 1_000)

        phone.rpg.delete("todo")
        phone.rpg.uncheck("d", day)
        send(phone, laptop, 2_000)

        assertEquals(listOf("d"), laptop.rpg.tasks().map { it.id })
        assertEquals(emptyMap(), laptop.rpg.dailyChecks())
        assertEquals(phone.rpg.entries(), laptop.rpg.entries())
    }

    @Test
    fun `a daily checked on both devices before they meet earns its XP once`() {
        listOf(phone, laptop).forEach {
            it.rpg.addTask("d", RpgKind.DAILY, "Walk", at)
            it.rpg.log(RpgReason.DAILY, "d", day, 10, 0, at, uid = "daily:d:$day")
        }
        send(phone, laptop, 1_000)
        send(laptop, phone, 2_000)
        assertEquals(listOf(10 to 0), phone.rpg.entries())
        assertEquals(listOf(10 to 0), laptop.rpg.entries())
    }

    @Test
    fun `a full resend brings a new device everything, and never undoes a newer change`() {
        phone.habits.add("h", "Read", at)
        phone.rpg.addTask("gone", RpgKind.TODO, "Old", at)
        send(phone, laptop, 1_000)
        phone.rpg.delete("gone")
        send(phone, laptop, 2_000)
        laptop.habits.setPlan("h", HabitPlan(HabitFrequency.DAILY, 1, 600))
        laptop.sync.sent(laptop.sync.changes(3_000))

        val everything = phone.sync.changes(4_000, everything = true)
        val tablet = Device()
        tablet.sync.apply(everything)
        laptop.sync.apply(everything)

        assertEquals(listOf(StoredHabit("h", "Read")), tablet.habits.active())
        assertEquals(emptyList(), tablet.rpg.tasks())
        assertTrue(everything.any { it.key == "rpg_task/gone" && it.fields == null && it.at == 2_000L })
        assertEquals(600, laptop.habits.plan("h")?.reminderMinute)
    }

    @Test
    fun `a check-in for a habit that never arrived is kept for later, not lost`() {
        phone.habits.add("h", "Read", at)
        phone.habits.mark("h", day, true)
        val changes = phone.sync.changes(1_000)
        // The check-in on its own: its habit is not on the laptop yet.
        laptop.sync.apply(changes.filter { it.key.startsWith("habit_log/") })
        assertTrue(laptop.sync.changes(1_500).none { it.fields == null })
        laptop.sync.apply(changes)
        assertEquals(mapOf(day to true), laptop.habits.results("h", day, day.plusDays(1)))
    }
}
