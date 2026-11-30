package org.organiza.feature.habits

import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import org.organiza.app.OrganizaCore
import org.organiza.presentation.HabitNudgeView
import org.organiza.presentation.HabitNudges
import org.organiza.presentation.HomeWidget
import org.organiza.storage.Setting

/**
 * The optional habit pause (ADR-0043): when one is due and a habit is still open, the phone shows the open
 * habits over everything until they are done, put off, or skipped after a short wait. Off until turned on.
 */
class NudgeController(private val app: OrganizaCore) {
    @Volatile private var shownAt: Instant? = null

    fun set(on: Boolean) = app.onStores { stores ->
        stores.settings.setFlag(Setting.HABIT_NUDGES, on)
        if (!on) shownAt = null
        app.showMessage(if (on) "Habit pauses are on. The phone pauses at each reminder and twice a day at random" else "Habit pauses are off")
        app.requestUiRefresh()
    }

    fun on(stores: OrganizaCore.Storage): Boolean = stores.settings.flag(Setting.HABIT_NUDGES)

    /** Storage thread, on every refresh: starts a pause that is due, and returns the one showing, if any. */
    fun check(stores: OrganizaCore.Storage, now: Instant, zone: ZoneId, widget: HomeWidget?): HabitNudgeView? {
        val open = widget?.habits?.filter { it.open }.orEmpty()
        if (!on(stores) || widget == null || open.isEmpty()) {
            shownAt = null
            return null
        }
        val local = now.atZone(zone)
        val state = State.read(stores.settings.text(Setting.NUDGE_STATE), local.toLocalDate())
        if (shownAt == null) {
            val minute = local.hour * 60 + local.minute
            val names = open.map { it.name }.toSet()
            val reminders = stores.habits.reminders().filter { it.name in names }.map { it.minute }
            val planned = HabitNudges.minutes(local.toLocalDate(), reminders, app.devices.deviceId.hashCode().toLong())
            val due = HabitNudges.due(minute, planned, state.shown)
            val snoozeOver = state.until != null && !now.isBefore(Instant.ofEpochMilli(state.until))
            if (due != null || snoozeOver) {
                shownAt = now
                stores.settings.setText(Setting.NUDGE_STATE, state.copy(shown = state.shown + listOfNotNull(due), until = null).write())
            }
        }
        val since = shownAt ?: return null
        return HabitNudges.view(widget.habits, widget.streak, state.snoozes, Duration.between(since, now).seconds)
    }

    fun snooze() = app.onStores { stores ->
        val now = app.clock.now()
        val state = State.read(stores.settings.text(Setting.NUDGE_STATE), now.atZone(ZoneId.systemDefault()).toLocalDate())
        if (shownAt == null || state.snoozes >= HabitNudges.SNOOZES) return@onStores
        val until = now.plus(Duration.ofMinutes(HabitNudges.SNOOZE_MINUTES)).toEpochMilli()
        stores.settings.setText(Setting.NUDGE_STATE, state.copy(snoozes = state.snoozes + 1, until = until).write())
        shownAt = null
        app.showMessage("Back in ${HabitNudges.SNOOZE_MINUTES} minutes")
        app.requestUiRefresh()
    }

    fun skip() = app.onStores {
        val since = shownAt ?: return@onStores
        if (Duration.between(since, app.clock.now()).seconds < HabitNudges.SKIP_AFTER_SECONDS) return@onStores
        shownAt = null
        app.requestUiRefresh()
    }

    /** Today's pauses already shown, snoozes used, and when a snoozed one returns, kept across restarts. */
    private data class State(val day: LocalDate, val shown: Set<Int>, val snoozes: Int, val until: Long?) {
        fun write() = "$day;${shown.joinToString(",")};$snoozes;${until ?: ""}"

        companion object {
            fun read(text: String?, today: LocalDate): State {
                val parts = text?.split(';')
                if (parts == null || parts.size != 4 || parts[0] != today.toString()) return State(today, emptySet(), 0, null)
                return State(today, parts[1].split(',').mapNotNull(String::toIntOrNull).toSet(), parts[2].toIntOrNull() ?: 0, parts[3].toLongOrNull())
            }
        }
    }
}
