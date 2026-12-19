package org.organiza.feature.ai

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import java.time.format.TextStyle
import java.util.Locale
import org.organiza.ai.AiVendor
import org.organiza.presentation.TimeInput
import org.organiza.ui.Action
import org.organiza.ui.Actions
import org.organiza.ui.ButtonKind
import org.organiza.ui.ChoiceRow
import org.organiza.ui.Field
import org.organiza.ui.Panel
import org.organiza.ui.PanelHeader
import org.organiza.ui.Pill
import org.organiza.ui.Rule
import org.organiza.ui.Theme
import org.organiza.ui.Txt
import org.organiza.ui.Type
import org.organiza.ui.UiSnapshot

/** The copilot's proposals (ADR-0017). Nothing here changes the schedule by itself. */
@Composable
fun CopilotPanel(ui: UiSnapshot, actions: Actions) {
    val colors = Theme.colors
    val copilot = ui.copilot
    Panel {
        PanelHeader("Copilot") { copilot.ranOn?.let { Txt(it, Type.small, colors.muted) } }
        if (!ui.hasApiKey) {
            Txt(
                "Add your AI key in Profile under AI configuration for weekly focus blocks and habit tips. Your hardest hours are worked out on this device without one.",
                Type.small,
                colors.muted,
            )
            return@Panel
        }
        val advice = copilot.advice
        if (advice == null) {
            Txt("Proposes focus blocks around your calendar from when you get distracted, never from which apps.", Type.small, colors.muted)
        } else {
            advice.focusBlocks.forEachIndexed { index, block ->
                if (index > 0) Rule()
                val day = block.day.getDisplayName(TextStyle.SHORT, Locale.getDefault())
                val start = TimeInput.label(block.startMinute, twelveHour = true)
                Txt(block.label, Type.bodyStrong)
                Txt("$day $start · ${block.minutes} min", Type.small, colors.muted)
            }
            (advice.warnings + advice.habitTips).forEach { line ->
                Rule()
                Txt(line, Type.body)
            }
            Spacer(Modifier.height(8.dp))
            Txt("Suggestions only. Add the ones you want to your calendar with a #focus tag.", Type.small, colors.muted)
        }
        Spacer(Modifier.height(8.dp))
        Action(if (copilot.busy) "Thinking" else if (advice == null) "Ask the copilot" else "Ask again", ButtonKind.SECONDARY, enabled = !copilot.busy) {
            actions.runCopilot()
        }
    }
}

/** The BYOK key form, shared by onboarding and Profile (ADR-0009). */
@Composable
fun AiKeyPanel(ui: UiSnapshot, actions: Actions, title: String = "AI configuration") {
    Panel {
        AiKeyFields(ui, actions, title = title)
    }
}

/** Inline BYOK provider + key controls, rendered directly under the AI configuration switch or inside [AiKeyPanel]. */
@Composable
fun AiKeyFields(ui: UiSnapshot, actions: Actions, title: String? = null) {
    val colors = Theme.colors
    val vendor = ui.aiVendor
    // Never rememberSaveable: a key must not reach saved instance state.
    var key by remember { mutableStateOf("") }
    var choosingVendor by remember { mutableStateOf(false) }
    if (title != null) {
        PanelHeader(title) { Pill(if (ui.hasApiKey) "Key saved" else "No key", colors.raised, colors.text) }
    } else {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Pill(vendor.displayName, colors.raised, colors.text)
            Pill(if (ui.hasApiKey) "Key saved" else "No key", colors.raised, colors.text)
        }
        Spacer(Modifier.height(6.dp))
    }
    Txt(
        "Optional BYOK AI (${vendor.displayName}, ${vendor.tierLabel}), stored in the system keystore. " +
            "Names, links and numbers are stripped before prompts leave this device; app and website names are never sent.",
        Type.small,
        colors.muted,
    )
    Spacer(Modifier.height(8.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Action(if (choosingVendor) "Hide providers" else "Provider: ${vendor.displayName}", ButtonKind.SECONDARY) {
            choosingVendor = !choosingVendor
        }
    }
    if (choosingVendor) {
        Spacer(Modifier.height(8.dp))
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            AiVendor.entries.forEach { option ->
                ChoiceRow(
                    title = "${option.displayName} · ${option.tierLabel}",
                    detail = "${option.consoleUrl} (${option.defaultModel})",
                    chosen = option == vendor,
                ) {
                    actions.setAiVendor(option)
                    choosingVendor = false
                }
            }
        }
    }
    Spacer(Modifier.height(8.dp))
    Field(key, { key = it }, "${vendor.displayName} API key (${vendor.consoleUrl})", secret = true)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Action("Save key", ButtonKind.SECONDARY, enabled = key.isNotBlank()) { actions.saveKey(key); key = "" }
        if (ui.hasApiKey) Action("Remove key", ButtonKind.DANGER) { actions.removeKey() }
    }
}
