package org.organiza.presentation

import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class HabitNudgesTest {
    private val day = LocalDate.parse("2026-11-30")

    @Test
    fun `a pause comes at each reminder and twice more at random, the same minutes all day`() {
        val minutes = HabitNudges.minutes(day, listOf(8 * 60, 18 * 60), seed = 7)
        assertTrue(8 * 60 in minutes && 18 * 60 in minutes)
        assertEquals(4, minutes.size)
        val random = minutes - setOf(8 * 60, 18 * 60)
        assertTrue(random.all { it in 9 * 60 until 21 * 60 })
        // Never right on top of a reminder or of each other.
        assertTrue(random.all { r -> (minutes - r).all { kotlin.math.abs(it - r) >= 60 } })
        assertEquals(minutes, HabitNudges.minutes(day, listOf(8 * 60, 18 * 60), seed = 7))
        assertNotEquals(minutes, HabitNudges.minutes(day.plusDays(1), listOf(8 * 60, 18 * 60), seed = 7))
        assertEquals(minutes.sorted(), minutes)
    }

    @Test
    fun `a planned minute is due once, up to ten minutes late, so a phone asleep for a moment still shows it`() {
        val planned = listOf(600, 900)
        assertNull(HabitNudges.due(599, planned, emptySet()))
        assertEquals(600, HabitNudges.due(600, planned, emptySet()))
        assertEquals(600, HabitNudges.due(609, planned, emptySet()))
        assertNull(HabitNudges.due(610, planned, emptySet()))
        assertNull(HabitNudges.due(605, planned, setOf(600)))
    }

    @Test
    fun `the pause lists the open habits, allows two snoozes a day, and lets you skip after ten seconds`() {
        val open = listOf(WidgetHabit("a", "Read", doneToday = false), WidgetHabit("b", "Run", doneToday = true, open = false))
        val view = HabitNudges.view(open, streak = 4, snoozesUsed = 1, shownSecondsAgo = 3)
        assertEquals(listOf("Read"), view.habits.map { it.name })
        assertEquals("Your 4-day streak is waiting", view.title)
        assertTrue(view.canSnooze)
        assertEquals(7, view.skipInSeconds)
        val later = HabitNudges.view(open, streak = 0, snoozesUsed = 2, shownSecondsAgo = 12)
        assertEquals(false, later.canSnooze)
        assertEquals(0, later.skipInSeconds)
        assertEquals("A minute for your habits", later.title)
    }
}
