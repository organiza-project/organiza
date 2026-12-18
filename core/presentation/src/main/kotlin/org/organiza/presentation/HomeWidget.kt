package org.organiza.presentation

import java.time.LocalDate
import kotlin.math.roundToInt

/** [open] while the habit's goal for its period is not met; a weekly one met by Wednesday is not open on Thursday. */
public data class WidgetHabit(val id: String, val name: String, val doneToday: Boolean, val open: Boolean = !doneToday)

/** Kind of checkable row shown on the interactive home screen widget. */
public enum class WidgetItemKind { HABIT, DAILY, TODO }

/** A daily or to-do row displayed and checkable directly from the home screen widget. */
public data class WidgetTask(val id: String, val kind: WidgetItemKind, val title: String, val done: Boolean)

/**
 * What the home screen widgets show (ADR-0039): today's progress, open habits/dailies/to-dos, screen
 * time, the next focus block, and a streak with a nudge in the spirit of a language app's reminders.
 */
public data class HomeWidget(
    val percent: String,
    val headline: String,
    val habits: List<WidgetHabit>,
    val screenTime: String,
    val next: String?,
    val streak: Int,
    val nudge: String,
    val dailies: List<WidgetTask> = emptyList(),
    val todos: List<WidgetTask> = emptyList(),
    val heroLine: String? = null,
) {
    /** Unified checkable items mirroring Organiza Home: open habits, dailies and to-dos first, then done ones. */
    public fun allItems(): List<WidgetTask> {
        val habitTasks = habits.map { WidgetTask(it.id, WidgetItemKind.HABIT, it.name, it.doneToday) }
        return (habitTasks + dailies + todos).sortedBy { it.done }
    }

    public companion object {
        /** [streak] is [currentStreak] over every habit's whole history; Home's own window is too short for it. */
        public fun build(
            today: LocalDate,
            home: HomeModel,
            screenTime: String,
            next: String?,
            streak: Int,
            dailies: List<WidgetTask> = emptyList(),
            todos: List<WidgetTask> = emptyList(),
            heroLine: String? = null,
        ): HomeWidget {
            val habits = home.habits.map { WidgetHabit(it.id, it.name, it.progress.doneToday, !it.progress.met) }.sortedBy { !it.open }
            val metToday = home.habits.any { it.progress.doneToday }
            val openHabit = habits.firstOrNull { it.open }
            val openDaily = dailies.firstOrNull { !it.done }
            val openName = openHabit?.name ?: openDaily?.title
            val nudge = when {
                habits.isEmpty() && dailies.isEmpty() -> "Add a habit to start a streak"
                openName == null -> "All done today. $streak-day streak kept"
                streak > 0 && !metToday -> "Keep your $streak-day streak: $openName is still open today"
                streak > 0 -> "$streak-day streak. Still open: $openName"
                else -> "Start a streak today: $openName"
            }
            return HomeWidget(
                "${(home.completion * 100).roundToInt()}%",
                home.headline,
                habits,
                "$screenTime today",
                next,
                streak,
                nudge,
                dailies = dailies.sortedBy { it.done },
                todos = todos.sortedBy { it.done },
                heroLine = heroLine,
            )
        }

        /** Days in a row, up to today, with any habit met. Today still counts until it ends, so an open today starts from yesterday. */
        public fun currentStreak(today: LocalDate, results: List<Map<LocalDate, Boolean>>): Int {
            val metOn = { day: LocalDate -> results.any { it[day] == true } }
            val from = if (metOn(today)) today else today.minusDays(1)
            return generateSequence(from) { it.minusDays(1) }.takeWhile(metOn).count()
        }
    }
}

/**
 * What a reminder says, or null when it should stay quiet (ADR-0039, ADR-0043): never for a habit already done
 * today, words that change daily like a coach's with the streak at stake, a follow-up two hours later while the
 * habit is still open, and an evening check-in only while something is open.
 */
public object ReminderText {
    public const val EVENING: String = "evening"
    public const val NOTE: String = "note-"
    public const val EVENT: String = "event-"
    public const val DAILY: String = "daily-"

    /** The follow-up of the habit whose id follows. */
    public const val AGAIN: String = "again-"

    private val STREAK = listOf(
        "🔥 Your %d-day streak is on the line. Two minutes keeps it alive",
        "Day %d+1 is waiting for you. Tap Done when it's done",
        "%d days in a row. Don't let today be the one that breaks it",
        "Your %d-day streak believes in you. Start small, start now",
    )
    private val KEPT = listOf(
        "%d-day streak, kept today. %s makes it stronger",
        "You're on a roll: %d days. Add %s to today's wins",
    )
    private val FRESH = listOf(
        "Today can be day 1. Start the streak now",
        "Small step, big streak. Two minutes is enough to start",
        "Your future self is counting on this one. Earn your XP",
        "Do it now and watch your level climb",
    )

    public fun of(id: String, name: String, today: HomeWidget?, day: LocalDate): String? = when {
        id.startsWith(NOTE) -> "A reminder from your notes"
        id.startsWith(EVENT) -> "From your calendar"
        id.startsWith(DAILY) -> {
            val taskId = id.removePrefix(DAILY)
            val daily = today?.dailies?.firstOrNull { it.id == taskId }
            if (daily != null && daily.done) null
            else "Daily still open: $name (+10 XP, +2 HP). Left undone at midnight costs 8 HP"
        }
        id == EVENING -> today?.takeIf { widget -> widget.habits.any { it.open } || widget.dailies.any { !it.done } }?.nudge
        today?.habits?.any { it.name == name && !it.open } == true -> null
        id.startsWith(AGAIN) -> today?.takeIf { widget -> widget.habits.any { it.name == name } }?.let {
            if (atRisk(it)) "Still open: $name. Your ${it.streak}-day streak ends at midnight" else "Still open: $name. Five minutes now beats none"
        }
        today != null && atRisk(today) -> pick(STREAK, day).replace("%d+1", "${today.streak + 1}").replace("%d", "${today.streak}")
        today != null && today.streak > 0 -> pick(KEPT, day).replace("%d", "${today.streak}").replace("%s", name)
        else -> pick(FRESH, day)
    }

    // The streak counts any habit met in a day, so it is at risk only while none is met today.
    private fun atRisk(today: HomeWidget) = today.streak > 0 && today.habits.none { it.doneToday }

    // A different line each day, never the same two days running.
    private fun pick(lines: List<String>, day: LocalDate) = lines[Math.floorMod(day.toEpochDay(), lines.size.toLong()).toInt()]
}
