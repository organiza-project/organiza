package org.organiza.feature.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import org.organiza.feature.ai.AiKeyFields
import org.organiza.feature.sync.AccountPanel
import org.organiza.feature.sync.BackendPanel
import org.organiza.ui.*
import org.organiza.sync.BackendKind

/** Profile (wireframe screen 9): level, XP and badges from this phone, then the settings. */
@Composable
fun ProfileScreen(ui: UiSnapshot, actions: Actions) {
    val colors = Theme.colors
    val progression = ui.progression
    var showBackend by rememberSaveable { mutableStateOf(false) }
    var showKey by rememberSaveable { mutableStateOf(false) }
    // The same header as every tab, led by the level ring, so both columns below start level.
    TitleBlock("Profile", progression?.title) {
        Box(contentAlignment = Alignment.Center) {
            Dial(progression?.fraction ?: 0.0, "", "", 72.dp)
            LogoMark(36.dp)
        }
    }
    MessagePanel(ui.message)
    // Each panel goes to the shorter column, so both columns end together however long each one is.
    Balanced {
        if (progression != null) {
            Panel {
                Row(Modifier.fillMaxWidth()) {
                    Txt("Level ${progression.level} of 100", Type.bodyStrong, modifier = Modifier.weight(1f))
                    Txt("${"%,d".format(java.util.Locale.UK, progression.xp)} XP in total", Type.small, colors.muted)
                }
                Spacer(Modifier.height(8.dp))
                ProgressPill(progression.fraction, ink = colors.data)
                Txt(
                    if (progression.level == 100) "The top level. Every good day still counts toward your badges."
                    else "${"%,d".format(java.util.Locale.UK, progression.toNext)} XP more to reach level ${progression.level + 1}.",
                    Type.body,
                    modifier = Modifier.padding(top = 8.dp),
                )
                Txt(progression.rankLine, Type.small, colors.muted)
                val rpg = ui.rpg
                Row(Modifier.fillMaxWidth().padding(top = 16.dp)) {
                    Txt("Health", Type.bodyStrong, modifier = Modifier.weight(1f))
                    Txt("${rpg.hp} / ${rpg.maxHp}", Type.small, colors.muted)
                }
                Spacer(Modifier.height(8.dp))
                ProgressPill(rpg.hp.toDouble() / rpg.maxHp, ink = colors.negative)
                Txt(
                    "You earn 10 XP for each day you meet a habit, 1 XP for every 5 minutes of focus, and 5 XP each time you " +
                        "stay focused at a pause. Quests add their own. A daily left undone, a slip on a habit or a broken " +
                        "focus block costs health; dailies, good habits and to-dos heal it, and health grows as you level up. " +
                        "At zero you faint: health refills, but you drop a level. All of it stays on this device.",
                    Type.small,
                    colors.muted,
                    Modifier.padding(top = 8.dp),
                )
            }
            Panel {
                PanelHeader("Badges") { Txt("${progression.badges.count { it.earned }} of ${progression.badges.size}", Type.small, colors.muted) }
                // Rows of three at every width, so the grid stays even.
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    progression.badges.chunked(3).forEach { row ->
                        Row(Modifier.fillMaxWidth()) {
                            row.forEach { badge ->
                                val glyph = when (badge.id) {
                                    "first-session", "ten-hours" -> Glyph.CLOCK
                                    "week-streak", "month-streak" -> Glyph.FLAME
                                    "held-the-line" -> Glyph.SHIELD
                                    "journal-keeper" -> Glyph.NOTES
                                    else -> Glyph.CROWN
                                }
                                Box(Modifier.weight(1f), contentAlignment = Alignment.TopCenter) { Medallion(glyph, badge.title, badge.earned) }
                            }
                        }
                    }
                }
            }
        }
        // First in the settings: people looked for how to link devices and did not find it.
        org.organiza.feature.sync.DeviceGuide(ui.account)
        LockoutPanel(ui, actions)
        Panel {
            val account = ui.account
            SwitchRow(
                "Supabase cloud sync",
                when {
                    account.signedInAs != null -> "Signed in as ${account.signedInAs}"
                    account.kind != null -> "On. Sign in below to share habits and usage across your devices"
                    else -> "Off. Everything stays on this device"
                },
                account.kind != null,
            ) { on ->
                if (on && account.hostedAvailable) actions.chooseBackend(BackendKind.HOSTED, "", "") else if (!on) actions.chooseBackend(null, "", "")
                // Without a hosted project in this build, turning sync on means choosing a backend first.
                showBackend = on && !account.hostedAvailable
            }
            Action(if (showBackend) "Hide backend settings" else "Backend settings", ButtonKind.TEXT) { showBackend = !showBackend }
            Rule()
            SwitchRow(
                "AI configuration",
                if (ui.hasApiKey) "${ui.aiVendor.displayName} key saved in the system keystore" else "Off. Choose a free or paid AI provider and add your own key",
                ui.hasApiKey || showKey,
            ) { on ->
                if (!on) {
                    showKey = false
                    if (ui.hasApiKey) actions.removeKey()
                } else {
                    showKey = true
                }
            }
            if (showKey) {
                Spacer(Modifier.height(8.dp))
                AiKeyFields(ui, actions)
            } else if (ui.hasApiKey) {
                Action("Key settings", ButtonKind.TEXT) { showKey = true }
            }
        }
        if (showBackend) BackendPanel(ui.account, actions, withAccount = false)
        if (ui.account.kind != null) AccountPanel(ui.account, actions)
        VaultPanels(ui, actions)
    }
}

@Composable
private fun VaultPanels(ui: UiSnapshot, actions: Actions) {
    val colors = Theme.colors
    Panel {
        PanelHeader("On this device")
        ui.stored.forEach { (label, value) -> KeyValue(label, value) }
        Rule()
        Txt("Encrypted with a key held by the system keystore. Websites and calendar titles never leave this device; app time goes only to your own devices, sealed, if you turn that on.", Type.small, colors.muted)
    }
    Panel {
        PanelHeader("Voice")
        SwitchRow("Send recordings to Groq", "Recordings cannot have names removed first. Organiza keeps no audio or transcripts", ui.voiceConsent) {
            actions.setVoiceConsent(it)
        }
    }
    Panel {
        PanelHeader("Calendar")
        Txt("Events tagged #focus or #deepwork become sessions. Only times are stored, never titles.", Type.small, colors.muted)
        Spacer(Modifier.height(8.dp))
        Action("Import an .ics file", ButtonKind.SECONDARY) { actions.importCalendar() }
    }
    Panel {
        PanelHeader("Setup")
        Txt("Walk through permissions, the backend and the AI key again.", Type.small, colors.muted)
        Spacer(Modifier.height(8.dp))
        Action("Run setup again", ButtonKind.SECONDARY) { actions.restartOnboarding() }
    }
}

/** The lockout switch (ADR-0032), here and in onboarding. Off unless the person turns it on. */
@Composable
fun LockoutPanel(ui: UiSnapshot, actions: Actions) {
    Panel {
        SwitchRow(
            "Lockout",
            "Unblocking an app or site, turning off a short-video blocker, or removing/raising a daily limit asks you to type a short essay " +
                "first, letter by letter, with no pasting. Turning lockout off asks for it too.",
            ui.lockout,
        ) { actions.setLockout(it) }
    }
}
