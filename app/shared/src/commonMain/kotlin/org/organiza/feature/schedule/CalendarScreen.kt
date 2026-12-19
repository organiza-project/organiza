package org.organiza.feature.schedule

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale
import org.organiza.ui.*
import org.organiza.presentation.AgendaModel
import org.organiza.presentation.BarKind
import org.organiza.presentation.CalendarDay
import org.organiza.presentation.CalendarMonth
import org.organiza.presentation.Format

/** The calendar (ADR-0019): month, week or day, then the chosen day's blocks to add, move or remove. */
@Composable
fun CalendarScreen(ui: UiSnapshot, actions: Actions, back: () -> Unit, open: (Route) -> Unit) {
    val calendar = ui.calendar
    TopBar("Calendar", back)
    MessagePanel(ui.message)
    // On a wide window the month and the chosen day sit side by side, so neither needs a scroll.
    Columns(
        first = {
            CalendarPanel(calendar, actions)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Action("Import schedule", ButtonKind.SECONDARY) { open(Route.IMPORT) }
                Action("Import .ics", ButtonKind.SECONDARY) { actions.importCalendar() }
            }
        },
        second = { DayPanel(calendar.selected, calendar.blocks, actions) },
    )
}

/**
 * Home's calendar (ADR-0022): the chosen day's week as one row of days, and today's blocks still to
 * come. A tapped day opens the full calendar on it.
 */
@Composable
fun WeekPanel(calendar: CalendarView, today: AgendaModel?, actions: Actions, openDay: () -> Unit) {
    val colors = Theme.colors
    val week = calendar.month?.weeks?.firstOrNull { days -> days.any { it.date == calendar.selected } }
    Panel {
        PanelHeader("This week") { Action("Open calendar", ButtonKind.TEXT, onClick = openDay) }
        week?.let { days ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                days.forEach { day ->
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        Txt(day.date.dayOfWeek.getDisplayName(TextStyle.NARROW, Locale.UK), Type.small, colors.muted)
                        // A fixed height, or the cells grow with the width on a tablet.
                        DayCell(day, Modifier.fillMaxWidth().height(56.dp), shaped = false) { actions.selectDay(day.date, null); openDay() }
                    }
                }
            }
        }
        val coming = today?.blocks.orEmpty().filter { it.kind != BarKind.PAST }
        Spacer(Modifier.height(12.dp))
        if (coming.isEmpty()) Txt("Nothing else planned today", Type.small, colors.muted)
        coming.take(3).forEach { block ->
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(8.dp).background(if (block.kind == BarKind.NOW) colors.data else colors.text, CircleShape))
                Txt(block.time, Type.body, modifier = Modifier.padding(horizontal = 10.dp))
                Txt(block.label, Type.body, colors.muted, Modifier.weight(1f), maxLines = 1)
            }
        }
        if (coming.size > 3) Txt("${coming.size - 3} more in the calendar", Type.small, colors.muted)
    }
}

/** Month, week or day at a glance, above the chosen day's blocks on the full calendar. */
@Composable
fun CalendarPanel(calendar: CalendarView, actions: Actions) {
    val day = calendar.selected
    val pick: (LocalDate, CalendarMode?) -> Unit = { date, then -> actions.selectDay(date, then) }
    Panel {
        PanelHeader("Calendar")
        Segmented(CalendarMode.entries, calendar.mode, { it.name.lowercase().replaceFirstChar(Char::uppercase) }, actions::showCalendar)
        Spacer(Modifier.height(12.dp))
        when (calendar.mode) {
            CalendarMode.MONTH -> {
                Stepped(calendar.month?.title.orEmpty(), { actions.selectDay(day.minusMonths(1), null) }, { actions.selectDay(day.plusMonths(1), null) })
                calendar.month?.let { MonthGrid(it) { date -> pick(date, null) } }
            }
            CalendarMode.WEEK -> {
                Stepped("Week of ${Format.dayMonth(CalendarMonth.weekOf(day).first())}", { actions.selectDay(day.minusWeeks(1), null) }, { actions.selectDay(day.plusWeeks(1), null) })
                WeekColumns(calendar.week, CalendarMonth.weekOf(day), day) { date -> pick(date, CalendarMode.DAY) }
            }
            CalendarMode.DAY -> {
                Stepped(dayTitle(day), { actions.selectDay(day.minusDays(1), null) }, { actions.selectDay(day.plusDays(1), null) })
                Spacer(Modifier.height(8.dp))
                calendar.day?.let { AgendaGrid(it) }
            }
        }
    }
}

private fun dayTitle(day: LocalDate) = "${day.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.UK)} ${Format.dayMonth(day)}"

/** A title between back and forward arrows. */
@Composable
private fun Stepped(title: String, previous: () -> Unit, next: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(Glyph.BACK, "Previous", size = Space.target, onClick = previous)
        Txt(title, Type.section.copy(textAlign = TextAlign.Center), modifier = Modifier.weight(1f).padding(horizontal = 8.dp))
        IconButton(Glyph.NEXT, "Next", size = Space.target, onClick = next)
    }
}

@Composable
private fun MonthGrid(month: CalendarMonth, onPick: (LocalDate) -> Unit) {
    val colors = Theme.colors
    Row(Modifier.fillMaxWidth()) {
        listOf("M", "T", "W", "T", "F", "S", "S").forEach {
            Txt(it, Type.small.copy(textAlign = TextAlign.Center), colors.muted, Modifier.weight(1f))
        }
    }
    Spacer(Modifier.height(4.dp))
    month.weeks.forEach { week ->
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            week.forEach { day -> DayCell(day, Modifier.weight(1f)) { onPick(day.date) } }
        }
        Spacer(Modifier.height(4.dp))
    }
}

/** A day: ink when chosen, a blue ring on today, one dot per block up to three. */
@Composable
private fun DayCell(day: CalendarDay, modifier: Modifier, shaped: Boolean = true, onClick: () -> Unit) {
    val colors = Theme.colors
    val shape = RoundedCornerShape(8.dp)
    val ink = when {
        day.selected -> colors.onPrimary
        !day.inMonth -> colors.muted
        else -> colors.text
    }
    Column(
        modifier
            .heightIn(min = Space.target)
            .then(if (shaped) Modifier.aspectRatio(0.9f) else Modifier)
            .background(if (day.selected) colors.primary else colors.surface, shape)
            .then(if (day.isToday && !day.selected) Modifier.border(2.dp, colors.data, shape) else Modifier)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics {
                selected = day.selected
                contentDescription = "${Format.dayMonth(day.date)}, ${day.blocks} blocks"
            },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Txt(day.date.dayOfMonth.toString(), Type.bodyStrong, ink)
        Row(Modifier.height(8.dp), horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
            repeat(minOf(day.blocks, 3)) { Box(Modifier.size(5.dp).background(if (day.selected) colors.onPrimary else colors.data, CircleShape)) }
        }
    }
}

/** Seven narrow hour columns, 06:00 to midnight, with each day's blocks drawn in place. */
@Composable
private fun WeekColumns(week: List<AgendaModel>, dates: List<LocalDate>, chosen: LocalDate, onPick: (LocalDate) -> Unit) {
    val colors = Theme.colors
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        week.zip(dates).forEach { (agenda, date) ->
            Column(
                Modifier
                    .weight(1f)
                    .clickable(role = Role.Button) { onPick(date) }
                    .semantics { contentDescription = "${dayTitle(date)}, ${agenda.blocks.size} blocks" },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Txt(date.dayOfWeek.getDisplayName(TextStyle.NARROW, Locale.UK), Type.small, colors.muted)
                Txt(date.dayOfMonth.toString(), Type.bodyStrong, if (date == chosen) colors.data else colors.text)
                Spacer(Modifier.height(4.dp))
                BoxWithConstraints(
                    Modifier
                        .fillMaxWidth()
                        .height(320.dp)
                        .border(Space.stroke, if (date == chosen) colors.data else colors.rule, RoundedCornerShape(6.dp)),
                ) {
                    agenda.blocks.forEach { block ->
                        Box(
                            Modifier
                                .offset(y = maxHeight * block.top.toFloat())
                                .padding(horizontal = 2.dp)
                                .fillMaxWidth()
                                .height(maxOf(maxHeight * (block.bottom - block.top).toFloat(), 6.dp))
                                .background(if (block.kind == BarKind.PAST) colors.control.copy(alpha = 0.35f) else colors.data, RoundedCornerShape(3.dp)),
                        )
                    }
                    agenda.now?.let { Box(Modifier.offset(y = maxHeight * it.toFloat()).fillMaxWidth().height(2.dp).background(colors.negative)) }
                }
            }
        }
    }
    Txt("Tap a day to open it. Blue: planned or running. Red line: now.", Type.small, colors.muted, Modifier.padding(top = 8.dp))
}

/** The chosen day's sessions, with edit and remove on focus blocks that have not started, and the editor. */
@Composable
private fun DayPanel(day: LocalDate, blocks: List<CalendarBlock>, actions: Actions) {
    val colors = Theme.colors
    var editing by rememberSaveable(day) { mutableStateOf<String?>(null) }
    var start by rememberSaveable(day) { mutableIntStateOf(9 * 60) }
    var length by rememberSaveable(day) { mutableIntStateOf(60) }
    var kind by rememberSaveable(day) { mutableStateOf(KINDS.first()) }
    var title by rememberSaveable(day) { mutableStateOf("") }
    var remind by rememberSaveable(day) { mutableStateOf(REMINDERS.first().first) }
    Panel {
        PanelHeader(dayTitle(day)) { Txt(Format.count(blocks.size, "item", "items"), Type.small, colors.muted) }
        if (blocks.isEmpty()) Txt("Nothing planned. Add an event or a focus block below.", Type.body, colors.muted)
        blocks.forEachIndexed { index, block ->
            if (index > 0) Rule()
            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Txt(block.label, Type.bodyStrong, maxLines = 1)
                    Txt(block.time + if (block.event) " · event" else if (block.editable) "" else " · locked", Type.small, colors.muted)
                }
                if (block.event) Action("Remove", ButtonKind.DANGER) { actions.deleteEvent(block.id) }
                if (block.editable) {
                    Action("Edit", ButtonKind.TEXT) {
                        kind = KINDS.last()
                        editing = block.id
                        start = block.startMinute
                        length = block.minutes
                    }
                    Spacer(Modifier.size(8.dp))
                    Action("Remove", ButtonKind.DANGER) { actions.deleteFocusBlock(block.id) }
                }
            }
        }
    }
    Panel {
        PanelHeader(if (editing == null) "Add to this day" else "Move this focus block")
        val event = kind == KINDS.first() && editing == null
        if (editing == null) {
            Segmented(KINDS, kind, { it }) { kind = it }
            Spacer(Modifier.height(12.dp))
        }
        if (event) Field(title, { title = it.take(120) }, "Title, like Dentist or Exam")
        // Keyed by the block, so choosing Edit refills the boxes with that block's time.
        key(day, editing) {
            ClockField("Starts at", start) { start = it }
            Spacer(Modifier.height(12.dp))
            MinutesField("Length", length, MIN_LENGTH..MAX_LENGTH, listOf(30, 60, 90, 120)) { length = it }
        }
        Spacer(Modifier.height(12.dp))
        if (event) {
            Txt("Reminder", Type.bodyStrong, modifier = Modifier.padding(bottom = 6.dp))
            ReminderGrid(REMINDERS.map { it.first }, remind) { remind = it }
            Spacer(Modifier.height(8.dp))
            Txt("A reminder rings on this device. The title never leaves it.", Type.small, colors.muted)
        } else {
            Txt("The blocker arms itself at the start with your focus list.", Type.small, colors.muted)
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            when {
                event -> Action("Add event", ButtonKind.PRIMARY, enabled = title.isNotBlank()) {
                    actions.addEvent(day, start, length, title, REMINDERS.first { it.first == remind }.second)
                    title = ""
                }
                else -> Action(if (editing == null) "Add block" else "Save", ButtonKind.PRIMARY) {
                    actions.saveFocusBlock(editing, day, start, length)
                    editing = null
                }
            }
            if (editing != null) Action("Cancel", ButtonKind.SECONDARY) { editing = null }
        }
    }
}

/** Clean 2x2 grid of reminder options so labels never clip or squash on narrow phone screens. */
@Composable
private fun ReminderGrid(options: List<String>, selectedOption: String, onSelect: (String) -> Unit) {
    val colors = Theme.colors
    val shape = RoundedCornerShape(Space.radiusControl)
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        options.chunked(2).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { option ->
                    val chosen = option == selectedOption
                    Box(
                        Modifier
                            .weight(1f)
                            .heightIn(min = Space.target)
                            .background(if (chosen) colors.primary else colors.surface, shape)
                            .border(Space.stroke, if (chosen) colors.primary else colors.border, shape)
                            .clickable(role = Role.RadioButton) { onSelect(option) }
                            .semantics { selected = chosen }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Txt(option, Type.bodyStrong, if (chosen) colors.onPrimary else colors.text, maxLines = 1)
                    }
                }
            }
        }
    }
}

private const val MIN_LENGTH = 15
private const val MAX_LENGTH = 480

private val KINDS = listOf("Event", "Focus block")

/** Each reminder choice, and how many minutes before the start it rings, or null for none. */
private val REMINDERS = listOf("No reminder" to null, "At start" to 0, "10 min before" to 10, "1 hour before" to 60)
