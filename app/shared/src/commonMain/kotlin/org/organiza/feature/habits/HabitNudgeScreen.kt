package org.organiza.feature.habits

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import org.organiza.presentation.HabitNudgeView
import org.organiza.presentation.HabitNudges
import org.organiza.presentation.WidgetHabit
import org.organiza.ui.Action
import org.organiza.ui.Actions
import org.organiza.ui.ButtonKind
import org.organiza.ui.LogoMark
import org.organiza.ui.Rule
import org.organiza.ui.Theme
import org.organiza.ui.Txt
import org.organiza.ui.Type

/** The habit pause (ADR-0043), over the whole screen: tick a habit off, put it off a little, or skip after a breath. */
@Composable
fun HabitNudgeScreen(nudge: HabitNudgeView, actions: Actions) =
    HabitNudgeScreen(nudge, { actions.markToday(it.id, it.name, true) }, actions::snoozeNudge, actions::skipNudge)

/** The same, for a window outside the app's own, such as the accessibility overlay. */
@Composable
fun HabitNudgeScreen(nudge: HabitNudgeView, done: (WidgetHabit) -> Unit, snooze: () -> Unit, skip: () -> Unit) {
    val colors = Theme.colors
    var skipIn by remember(nudge.title) { mutableLongStateOf(nudge.skipInSeconds) }
    LaunchedEffect(nudge.title) {
        while (skipIn > 0) {
            delay(1_000)
            skipIn--
        }
    }
    Box(Modifier.fillMaxSize().background(colors.ground), contentAlignment = Alignment.Center) {
        Column(
            Modifier.widthIn(max = 480.dp).fillMaxWidth().verticalScroll(rememberScrollState()).padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            LogoMark()
            Txt(nudge.title, Type.title)
            Txt("Do one now, and the rest of your day can wait. Each one done earns XP.", Type.body, colors.muted)
            Spacer(Modifier.height(4.dp))
            nudge.habits.forEachIndexed { index, habit ->
                if (index > 0) Rule()
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Txt(habit.name, Type.bodyStrong, modifier = Modifier.weight(1f), maxLines = 2)
                    Action("Done", ButtonKind.PRIMARY) { done(habit) }
                }
            }
            Spacer(Modifier.height(8.dp))
            if (nudge.canSnooze) {
                Action("In ${HabitNudges.SNOOZE_MINUTES} minutes", ButtonKind.SECONDARY) { snooze() }
            }
            Action(if (skipIn > 0) "Skip in $skipIn s" else "Skip this time", ButtonKind.TEXT, enabled = skipIn == 0L) { skip() }
        }
    }
}
