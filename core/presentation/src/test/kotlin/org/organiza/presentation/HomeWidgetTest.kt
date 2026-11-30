package org.organiza.presentation

import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue
import org.organiza.storage.HabitFrequency
import org.organiza.storage.HabitPlan

class HomeWidgetTest {
    // A Friday; its week began on Monday the 23rd.
    private val today = LocalDate.parse("2026-11-27")
    private fun days(vararg back: Long) = back.associate { today.minusDays(it) to true }
    private fun widget(vararg habits: HomeHabitInput) = HomeWidget.build(
        today,
        HomeModel.build(today, habits.toList(), 10),
        "1h 05m",
        "Focus at 14:00",
        HomeWidget.currentStreak(today, habits.map { it.results }),
    )
    private val weekly = HabitPlan(HabitFrequency.WEEKLY, 3, null)

    @Test
    fun `open habits come first, with progress, screen time and the next block`() {
        val model = widget(
            HomeHabitInput("a", "Read", HabitPlan.DAILY, days(0)),
            HomeHabitInput("b", "Run", HabitPlan.DAILY, emptyMap()),
            HomeHabitInput("c", "Stretch", HabitPlan.DAILY, emptyMap()),
            HomeHabitInput("d", "Water", HabitPlan.DAILY, emptyMap()),
            HomeHabitInput("e", "Walk", HabitPlan.DAILY, emptyMap()),
        )
        assertEquals(listOf("Run", "Stretch", "Water", "Walk", "Read"), model.habits.map { it.name })
        assertEquals("20%", model.percent)
        assertEquals("1h 05m today", model.screenTime)
        assertEquals("Focus at 14:00", model.next)
    }

    @Test
    fun `the streak counts days in a row with a habit met, and the nudge fits the day`() {
        val keep = widget(HomeHabitInput("a", "Read", HabitPlan.DAILY, days(1, 2, 3)))
        assertEquals(3, keep.streak)
        assertEquals("Keep your 3-day streak: Read is still open today", keep.nudge)
        val kept = widget(HomeHabitInput("a", "Read", HabitPlan.DAILY, days(0, 1, 2, 3)))
        assertEquals(4, kept.streak)
        assertEquals("All done today. 4-day streak kept", kept.nudge)
        val start = widget(HomeHabitInput("a", "Read", HabitPlan.DAILY, days(2)))
        assertEquals(0, start.streak)
        assertEquals("Start a streak today: Read", start.nudge)
        assertEquals("Add a habit to start a streak", widget().nudge)
    }

    @Test
    fun `a streak counts every day of the history it is given, not only the last weeks`() {
        assertEquals(60, HomeWidget.currentStreak(today, listOf((0L until 60L).associate { today.minusDays(it) to true })))
    }

    @Test
    fun `a weekly habit whose goal is met is not open, though it was not done today`() {
        val model = widget(HomeHabitInput("w", "Run", weekly, days(2, 3, 4)), HomeHabitInput("d", "Read", HabitPlan.DAILY, emptyMap()))
        assertEquals(listOf("Read", "Run"), model.habits.map { it.name })
        assertEquals(listOf(true, false), model.habits.map { it.open })
        assertEquals(false, model.habits.last().doneToday)
        assertEquals(null, ReminderText.of("habit-w", "Run", model, today))
        assertEquals("Read", ReminderText.of(ReminderText.EVENING, "Evening check-in", model, today)?.substringAfterLast(": "))
    }

    @Test
    fun `a reminder says nothing for a habit already done, and keeps the streak in mind otherwise`() {
        val day = widget(HomeHabitInput("a", "Read", HabitPlan.DAILY, days(0, 1)), HomeHabitInput("b", "Run", HabitPlan.DAILY, days(1)))
        assertEquals(null, ReminderText.of("habit-a", "Read", day, today))
        assertTrue(ReminderText.of("habit-b", "Run", day, today)!!.contains("2-day streak"))
        assertEquals(ReminderText.of("habit-b", "Run", null, today), ReminderText.of("habit-b", "Run", null, today))
        assertTrue(ReminderText.of("habit-b", "Run", null, today)!!.isNotBlank())
        assertEquals("A reminder from your notes", ReminderText.of("note-1", "Call the bank", day, today))
        assertEquals("From your calendar", ReminderText.of(ReminderText.EVENT + "e1", "Dentist", day, today))
        // The evening check-in speaks only while something is open, in the streak widget's words.
        assertEquals("2-day streak. Still open: Run", ReminderText.of(ReminderText.EVENING, "Evening check-in", day, today))
        val allDone = widget(HomeHabitInput("a", "Read", HabitPlan.DAILY, days(0)))
        assertEquals(null, ReminderText.of(ReminderText.EVENING, "Evening check-in", allDone, today))
    }

    @Test
    fun `reminders change their words from day to day, like a coach, and never repeat two days running`() {
        val day = widget(HomeHabitInput("b", "Run", HabitPlan.DAILY, days(1)))
        val week = (0L..6L).map { ReminderText.of("habit-b", "Run", day, today.plusDays(it)) }
        assertTrue(week.toSet().size >= 3)
        week.zipWithNext().forEach { (a, b) -> assertNotEquals(a, b) }
    }

    @Test
    fun `a follow-up comes back two hours later only while the habit is still open`() {
        val open = widget(HomeHabitInput("b", "Run", HabitPlan.DAILY, days(1, 2)))
        val again = ReminderText.of(ReminderText.AGAIN + "b", "Run", open, today)
        assertTrue(again!!.startsWith("Still open: Run"))
        assertTrue("2-day streak" in again)
        val done = widget(HomeHabitInput("b", "Run", HabitPlan.DAILY, days(0, 1)))
        assertEquals(null, ReminderText.of(ReminderText.AGAIN + "b", "Run", done, today))
    }

    @Test
    fun `once a habit is done today the streak is kept, and reminders stop saying it is at risk`() {
        val kept = widget(HomeHabitInput("a", "Read", HabitPlan.DAILY, days(0, 1, 2)), HomeHabitInput("b", "Run", HabitPlan.DAILY, days(1)))
        val week = (0L..6L).map { ReminderText.of("habit-b", "Run", kept, today.plusDays(it))!! }
        assertTrue(week.none { "on the line" in it || "breaks it" in it })
        val again = ReminderText.of(ReminderText.AGAIN + "b", "Run", kept, today)!!
        assertTrue("midnight" !in again)
        assertTrue(again.startsWith("Still open: Run"))
    }
}
