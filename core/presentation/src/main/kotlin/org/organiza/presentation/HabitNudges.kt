package org.organiza.presentation

import java.time.LocalDate
import java.util.Random
import kotlin.math.abs

/** The habit pause as it shows: the habits still open, whether a snooze is left, and how long until Skip. */
public data class HabitNudgeView(
    val title: String,
    val habits: List<WidgetHabit>,
    val canSnooze: Boolean,
    val skipInSeconds: Long,
)

/**
 * The optional habit pause (ADR-0043): while a habit is open, the phone pauses at each habit's reminder and
 * twice more at random between 9:00 and 21:00. It shows the open habits to tick off; it can be put off
 * [SNOOZE_MINUTES] at a time, [SNOOZES] times a day, and skipped after [SKIP_AFTER_SECONDS].
 */
public object HabitNudges {
    public const val SNOOZE_MINUTES: Long = 15
    public const val SNOOZES: Int = 2
    public const val SKIP_AFTER_SECONDS: Long = 10
    private const val RANDOM = 2
    private const val FROM = 9 * 60
    private const val UNTIL = 21 * 60
    private const val GAP = 60
    private const val LATE = 10

    /** Minutes of [day] when the pause may show; [seed] is this device's, so the random ones stay put all day. */
    public fun minutes(day: LocalDate, reminders: List<Int>, seed: Long): List<Int> {
        val random = Random(seed xor day.toEpochDay() * 31)
        val picks = mutableListOf<Int>()
        repeat(50) {
            if (picks.size == RANDOM) return@repeat
            val minute = FROM + random.nextInt(UNTIL - FROM)
            if ((reminders + picks).all { abs(it - minute) >= GAP }) picks += minute
        }
        return (reminders + picks).distinct().sorted()
    }

    /** The planned minute due at [minute] that has not shown yet, up to ten minutes late. */
    public fun due(minute: Int, planned: List<Int>, shown: Set<Int>): Int? =
        planned.lastOrNull { it <= minute && minute - it < LATE && it !in shown }

    public fun view(habits: List<WidgetHabit>, streak: Int, snoozesUsed: Int, shownSecondsAgo: Long): HabitNudgeView = HabitNudgeView(
        if (streak > 0) "Your $streak-day streak is waiting" else "A minute for your habits",
        habits.filter { it.open },
        snoozesUsed < SNOOZES,
        (SKIP_AFTER_SECONDS - shownSecondsAgo).coerceAtLeast(0),
    )
}
