package org.organiza.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.organiza.feature.ai.CopilotScreen
import org.organiza.feature.habits.HabitsScreen
import org.organiza.feature.habits.NewHabitScreen
import org.organiza.feature.home.HomeScreen
import org.organiza.feature.metrics.MetricsScreen
import org.organiza.feature.notes.NotesScreen
import org.organiza.feature.onboarding.OnboardingScreen
import org.organiza.feature.profile.ProfileScreen
import org.organiza.feature.schedule.CalendarScreen
import org.organiza.feature.schedule.DictationScreen
import org.organiza.feature.schedule.ImportScreen

/**
 * Every tab and screen, the same on each platform. The platform supplies the snapshot and the actions,
 * and can open a screen from outside, such as the copilot from a keyboard shortcut: each new [request]
 * opens its route once.
 */
@Composable
fun OrganizaRoot(ui: UiSnapshot, actions: Actions, request: Pair<Route, Long>? = null) {
    var tab by rememberSaveable { mutableStateOf(Tab.HOME) }
    var editingHabitId by rememberSaveable { mutableStateOf<String?>(null) }
    // Screens opened on top of a tab (ADR-0018). Back closes the top one.
    val stack = remember { mutableStateListOf<Route>() }
    ui.unlockReason?.let { UnlockDialog(it, actions) }
    // The habit pause covers the app too (ADR-0043).
    ui.nudge?.let { return org.organiza.feature.habits.HabitNudgeScreen(it, actions) }
    // Full-screen sign-in loading and error overlay so auth status is never missed.
    ui.account.authOverlay?.let { return org.organiza.feature.sync.AuthStatusScreen(it, actions) }
    val open: (Route) -> Unit = {
        if (it == Route.NEW_HABIT) editingHabitId = null
        stack.add(it)
    }
    val editHabit: (String) -> Unit = { id ->
        editingHabitId = id
        stack.add(Route.NEW_HABIT)
    }
    val back: () -> Unit = {
        if (stack.isNotEmpty()) {
            if (stack.last() == Route.NEW_HABIT) editingHabitId = null
            stack.removeAt(stack.lastIndex)
        }
    }
    BackHandler(enabled = stack.isNotEmpty() && !ui.onboarding) { back() }
    LaunchedEffect(request) {
        val route = request?.first ?: return@LaunchedEffect
        stack.clear()
        stack.add(route)
    }
    val colors = Theme.colors
    BoxWithConstraints(Modifier.fillMaxSize().background(colors.ground).windowInsetsPadding(WindowInsets.safeDrawing)) {
        val wide = maxWidth >= WIDE
        val route = stack.lastOrNull()
        // Each tab and screen keeps its own scroll position, so switching never opens one halfway down.
        val scroll = rememberSaveable(tab, route, saver = ScrollState.Saver) {
            ScrollState(0)
        }
        val onTab = !ui.onboarding && route == null
        // A desktop window takes two columns of panels on the tabs; forms opened on top keep a reading width.
        // The calendar and copilot use the frame's full width on desktop so no dead right-hand space remains.
        val fullWidth = onTab || ((route == Route.AGENDA || route == Route.COPILOT) && !ui.onboarding)
        val twoColumns = wide && fullWidth && maxWidth >= TWO_COLUMNS
        val page: @Composable (Modifier) -> Unit = { modifier ->
            // One frame for every page on a desktop: 1200dp, centred, so tabs and opened screens share a left edge.
            // Opened screens keep a 720dp reading width from that edge; a phone, and onboarding, are one 720dp column.
            Box(modifier) {
                Column(
                    Modifier
                        .fillMaxSize()
                        .verticalScroll(scroll)
                        .wrapContentWidth(Alignment.CenterHorizontally)
                        .widthIn(max = if (wide && !ui.onboarding) 1200.dp else 720.dp)
                        // Always the frame's full width, so a narrow screen starts at the same edge, not centred.
                        .fillMaxWidth()
                        .padding(start = Space.margin, end = Space.margin, top = if (wide) 12.dp else 0.dp, bottom = Space.margin),
                    verticalArrangement = Arrangement.spacedBy(Space.gap),
                ) {
                    CompositionLocalProvider(LocalTwoColumns provides twoColumns) {
                        Column(if (fullWidth) Modifier.fillMaxWidth() else Modifier.widthIn(max = 720.dp), verticalArrangement = Arrangement.spacedBy(Space.gap)) {
                            when {
                                ui.onboarding -> OnboardingScreen(ui, actions)
                                route == Route.NEW_HABIT -> NewHabitScreen(ui, actions, editingHabitId, back)
                                route == Route.AGENDA -> CalendarScreen(ui, actions, back, open)
                                route == Route.IMPORT -> ImportScreen(ui, actions, back, open)
                                route == Route.DICTATION -> DictationScreen(ui, actions, back)
                                route == Route.COPILOT -> CopilotScreen(ui, actions, back)
                                tab == Tab.HOME -> HomeScreen(ui, actions, open, editHabit) { tab = it }
                                tab == Tab.HABITS -> HabitsScreen(ui, actions, open, editHabit)
                                tab == Tab.NOTES -> NotesScreen(ui, actions)
                                tab == Tab.METRICS -> MetricsScreen(ui, actions)
                                else -> ProfileScreen(ui, actions)
                            }
                        }
                    }
                }
                // The page ends at its last panel. The copilot button steps aside there instead of
                // padding every page with empty space for it. A wide window has it in the sidebar.
                // Derived, so the page recomposes when the answer flips, not on every frame of a scroll.
                val atEnd by remember(scroll) { derivedStateOf { scroll.maxValue > 0 && scroll.value >= scroll.maxValue - END_SLACK } }
                FadingFab(onTab && !wide && !atEnd, Modifier.align(Alignment.BottomEnd).padding(16.dp)) { open(Route.COPILOT) }
            }
        }
        if (wide && !ui.onboarding) {
            Row(Modifier.fillMaxSize()) {
                // Picking a tab from the sidebar also closes any screen opened on top.
                SideBar(tab.takeIf { route == null }, { stack.clear(); tab = it }) { if (route != Route.COPILOT) open(Route.COPILOT) }
                Box(Modifier.fillMaxHeight().width(Space.stroke).background(colors.border))
                page(Modifier.weight(1f).fillMaxHeight())
            }
        } else {
            Column(Modifier.fillMaxSize()) {
                page(Modifier.weight(1f).fillMaxWidth())
                if (onTab) BottomBar(tab) { tab = it }
            }
        }
    }
}

/** The copilot button, faded out at the end of a page so it never covers the last panel. */
@Composable
private fun FadingFab(visible: Boolean, modifier: Modifier, onClick: () -> Unit) {
    AnimatedVisibility(visible, modifier, enter = fadeIn() + scaleIn(), exit = fadeOut() + scaleOut()) { CopilotFab(onClick = onClick) }
}

// Wide enough, sidebar included, for two columns of panels of a readable width.
private val TWO_COLUMNS = 1100.dp

// Within this many pixels of the end counts as the end, so a fling that stops just short still clears the button.
private const val END_SLACK = 24

/** The system back gesture or button, where the platform has one. */
@Composable
internal expect fun BackHandler(enabled: Boolean, onBack: () -> Unit)
