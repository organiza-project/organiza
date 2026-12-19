package org.organiza.feature.habits

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import org.organiza.presentation.Cell
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.organiza.feature.rpg.QuestsPanel
import org.organiza.ui.*

@Composable
fun HabitsScreen(ui: UiSnapshot, actions: Actions, open: (Route) -> Unit, editHabit: (String) -> Unit = {}) {
    val matrix = ui.habits ?: return
    val colors = Theme.colors
    TitleBlock("Habits", matrix.finding)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Action("New habit", ButtonKind.PRIMARY) { open(Route.NEW_HABIT) }
        Action("Calendar", ButtonKind.SECONDARY) { open(Route.AGENDA) }
        Action("Import", ButtonKind.SECONDARY) { open(Route.IMPORT) }
    }
    MessagePanel(ui.message)
    Balanced {
        QuestsPanel(ui.rpg, actions, open)
        Panel {
            PanelHeader("Last 30 days") { Txt("Today", Type.small, colors.data) }
            if (matrix.rows.isEmpty()) {
                Txt("Add a habit below, or hold the talk button and say \"add habit read\".", Type.body, colors.muted)
            }
            matrix.rows.forEachIndexed { index, row ->
                if (index > 0) Rule()
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Txt(row.name, Type.bodyStrong, maxLines = 1)
                        Txt("${row.met} of ${row.days} days · streak ${row.streak}", Type.small, colors.muted)
                    }
                    val today = row.cells.last()
                    val done = today == Cell.MET
                    if (done) {
                        Txt("Done today", Type.small, colors.muted, Modifier.padding(end = 8.dp))
                        Action("Undo", ButtonKind.TEXT) { actions.markToday(row.id, row.name, false) }
                    } else {
                        Action("Mark done", ButtonKind.SECONDARY) { actions.markToday(row.id, row.name, true) }
                    }
                    Action("Edit", ButtonKind.TEXT) { editHabit(row.id) }
                    Action("Remove", ButtonKind.TEXT) { actions.removeHabit(row.id) }
                }
                ui.habitProgress[row.id]?.let { progress -> MinutesRow(row.id, progress, actions) }
                HabitCells(row.cells, "${row.name}: ${row.met} of ${row.days} days met")
            }
            if (matrix.rows.isNotEmpty()) MatrixLegend()
        }
        Panel {
            SwitchRow(
                "Habit pauses",
                "While a habit is open, the phone pauses at its reminder and twice a day at random until you tick it off",
                ui.habitNudges,
            ) { actions.setHabitNudges(it) }
        }
        Panel {
            PanelHeader("Speak a command")
            Txt("Say \"log 30 minutes of reading\" or \"schedule focus tomorrow at 9\". Nothing changes until you confirm.", Type.small, colors.muted)
            Spacer(Modifier.height(8.dp))
            TalkButton(actions, enabled = ui.commandVoice != VoicePhase.TRANSCRIBING)
            DictationStatus(
                listening = ui.commandVoice == VoicePhase.LISTENING,
                transcribing = ui.commandVoice == VoicePhase.TRANSCRIBING,
                level = actions::dictationLevel,
            )
            if (ui.pendingCommand != null) {
                Spacer(Modifier.height(8.dp))
                Txt(ui.pendingCommand, Type.bodyStrong)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Action("Confirm", ButtonKind.PRIMARY) { actions.confirmCommand() }
                    Action("Discard", ButtonKind.TEXT) { actions.discardCommand() }
                }
            }
        }
        Panel {
            PanelHeader("Coming up") { Action("Import .ics", ButtonKind.TEXT) { actions.importCalendar() } }
            if (ui.upcoming.isEmpty()) Txt("No sessions in the next 7 days. Tag calendar events #focus to schedule them.", Type.body, colors.muted)
            ui.upcoming.forEachIndexed { index, item ->
                if (index > 0) Rule()
                Row(Modifier.fillMaxWidth()) {
                    Txt(item.label, Type.body, modifier = Modifier.weight(1f), maxLines = 1)
                    Txt("${item.time} · ${item.length}", Type.body, colors.muted)
                }
            }
        }
        Panel {
            PanelHeader("Weekly review")
            val review = ui.weeklyReview
            when {
                review.busy -> {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Spinner()
                        Txt("Writing your weekly review…", Type.bodyStrong)
                    }
                }
                review.review != null -> {
                    Txt(review.review.summary, Type.body)
                    if (review.review.suggestions.isNotEmpty()) {
                        Rule()
                        review.review.suggestions.forEachIndexed { index, tip ->
                            Txt("${index + 1}. $tip", Type.body, modifier = Modifier.padding(top = if (index == 0) 0.dp else 6.dp))
                        }
                    }
                }
                review.error != null -> {
                    Txt(review.error, Type.body, colors.negative)
                }
                else -> {
                    Txt("A short, honest summary of your week from your AI coach, tailored to your Organiza data.", Type.small, colors.muted)
                }
            }
            Spacer(Modifier.height(10.dp))
            Action(
                label = when {
                    review.busy -> "Writing review…"
                    review.review != null -> "Refresh review"
                    else -> "Ask for a review"
                },
                kind = ButtonKind.SECONDARY,
                enabled = !review.busy,
            ) { actions.weeklyReview() }
        }
    }
}

/** Today's minutes against the goal, from the linked app and from logging by hand (ADR-0020). */
@Composable
private fun MinutesRow(habitId: String, progress: HabitProgressView, actions: Actions) {
    val colors = Theme.colors
    var adding by rememberSaveable(habitId) { mutableStateOf(15) }
    var open by rememberSaveable(habitId) { mutableStateOf(false) }
    val goal = progress.goalMinutes
    Column(Modifier.fillMaxWidth().padding(top = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            val figure = if (goal != null) "${progress.minutes} of $goal min today" else "${progress.minutes} min today"
            Txt(figure, Type.small, colors.muted, Modifier.weight(1f))
            Action(if (open) "Close" else "Log time", ButtonKind.TEXT) { open = !open }
        }
        if (goal != null) ProgressPill(progress.minutes.toDouble() / goal, ink = if (progress.minutes >= goal) colors.data else colors.text)
        progress.linkedLabel?.let { Txt("Counting time in $it automatically", Type.small, colors.muted, Modifier.padding(top = 4.dp)) }
        if (open) {
            Column(Modifier.fillMaxWidth().padding(top = 8.dp)) {
                MinutesField("Time to add", adding, 1..MAX_LOG, listOf(5, 15, 30, 60)) { adding = it }
                Spacer(Modifier.height(8.dp))
                Action("Add $adding min", ButtonKind.PRIMARY, modifier = Modifier.fillMaxWidth()) {
                    actions.logMinutes(habitId, adding)
                    open = false
                }
            }
        }
    }
}

private const val MAX_LOG = 240

@Composable
private fun HabitCells(cells: List<Cell>, description: String) {
    val colors = Theme.colors
    Canvas(Modifier.fillMaxWidth().height(22.dp).padding(top = 6.dp).semantics { contentDescription = description }) {
        val gap = 2.dp.toPx()
        val cell = (size.width - gap * (cells.size - 1)) / cells.size
        val h = size.height
        cells.forEachIndexed { index, state ->
            val x = index * (cell + gap)
            val radius = CornerRadius(2.dp.toPx())
            when (state) {
                Cell.MET -> drawRoundRect(if (index == cells.lastIndex) colors.data else colors.text, Offset(x, 0f), Size(cell, h), radius)
                Cell.MISSED -> drawRoundRect(colors.control, Offset(x + 0.75f, 0.75f), Size(cell - 1.5f, h - 1.5f), radius, style = Stroke(1.5.dp.toPx()))
                Cell.UNMARKED_PAST -> drawRect(colors.control, Offset(x, h / 2 - 1), Size(cell, 2f))
                Cell.TODAY_OPEN -> drawRoundRect(colors.data, Offset(x + 0.75f, 0.75f), Size(cell - 1.5f, h - 1.5f), radius, style = Stroke(1.5.dp.toPx()))
                Cell.NOT_STARTED -> Unit
            }
        }
    }
}

@Composable
private fun MatrixLegend() {
    val colors = Theme.colors
    Row(Modifier.padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        LegendMark { drawRoundRect(colors.text, cornerRadius = CornerRadius(2.dp.toPx())) }
        Txt("Done", Type.small, colors.muted, Modifier.padding(start = 6.dp, end = 14.dp))
        LegendMark { drawRoundRect(colors.control, style = Stroke(1.5.dp.toPx()), cornerRadius = CornerRadius(2.dp.toPx())) }
        Txt("Missed", Type.small, colors.muted, Modifier.padding(start = 6.dp, end = 14.dp))
        LegendMark { drawRect(colors.control, Offset(0f, size.height / 2 - 1), Size(size.width, 2f)) }
        Txt("Not marked", Type.small, colors.muted, Modifier.padding(start = 6.dp))
    }
}

@Composable
private fun LegendMark(draw: androidx.compose.ui.graphics.drawscope.DrawScope.() -> Unit) {
    Canvas(Modifier.width(9.dp).height(12.dp), onDraw = draw)
}

@Composable
private fun TalkButton(actions: Actions, enabled: Boolean = true) {
    val colors = Theme.colors
    var held by remember { mutableStateOf(false) }
    Box(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .background(if (held) colors.primary else colors.secondary, RoundedCornerShape(Space.radiusControl))
            .semantics { contentDescription = "Hold to speak a command" }
            .then(
                if (enabled) {
                    Modifier.pointerInput(Unit) {
                        detectTapGestures(onPress = {
                            held = true
                            actions.startTalking()
                            tryAwaitRelease()
                            held = false
                            actions.stopTalking()
                        })
                    }
                } else {
                    Modifier
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        Txt(
            when {
                held -> "Listening. Release to send"
                !enabled -> "Dictating…"
                else -> "Hold to speak a command"
            },
            Type.bodyStrong,
            if (held) colors.onPrimary else if (enabled) colors.text else colors.muted,
        )
    }
}

