package org.organiza.feature.blocker

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import java.time.Duration
import org.organiza.enforcement.ShortFormFeed
import org.organiza.enforcement.UsageLimits
import org.organiza.presentation.Format
import org.organiza.ui.*

// A bar turns red once 80% of the day's limit is used.
private const val WARN_AT = 0.8

/** One-tap daily limit presets (15m, 30m, 1h, 2h) under the custom minutes box. */
internal val DAILY_LIMIT_PRESETS = listOf(15, 30, 60, 120)

/** Feeds that can be paused inside an app while the app itself stays open (ADR-0018). */
private val FEEDS = mapOf(
    "com.instagram.android" to (ShortFormFeed.INSTAGRAM_REELS to "Block Reels"),
    "com.google.android.youtube" to (ShortFormFeed.YOUTUBE_SHORTS to "Block Shorts"),
    "com.facebook.katana" to (ShortFormFeed.FACEBOOK_REELS to "Block Facebook Reels"),
)

/**
 * Reusable daily usage-limit toggle:
 * - Off -> toggling on opens an inline preset/custom minutes prompt.
 * - Saved -> collapses back into a clean toggle showing the active limit (with a Change link).
 * - Turned off -> clears the limit; turning back on prompts to configure the limit again.
 */
@Composable
internal fun DailyLimitToggleControl(
    stateKey: String,
    limitMinutes: Int?,
    usedMinutes: Int,
    range: IntRange,
    offDescription: String,
    onSet: (Int?) -> Unit,
) {
    var picking by rememberSaveable(stateKey) { mutableStateOf(false) }
    var draft by rememberSaveable(stateKey) { mutableStateOf(limitMinutes ?: 30) }
    val active = limitMinutes != null
    val subtitle = when {
        limitMinutes != null -> "${Format.duration(Duration.ofMinutes(limitMinutes.toLong()))} / day · ${usedMinutes}m used today"
        picking -> "Pick a preset or type custom minutes below"
        else -> offDescription
    }
    Column(Modifier.fillMaxWidth()) {
        SwitchRow("Daily usage limit", subtitle, active || picking) { turnOn ->
            if (turnOn) {
                draft = limitMinutes ?: 30
                picking = true
            } else {
                picking = false
                if (active) onSet(null)
            }
        }
        if (limitMinutes != null && !picking) {
            Action("Change limit", ButtonKind.TEXT) {
                draft = limitMinutes
                picking = true
            }
        }
        if (picking) {
            MinutesField("Daily limit", draft, range, DAILY_LIMIT_PRESETS) { draft = it }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Action("Set limit", ButtonKind.PRIMARY) {
                    onSet(draft.coerceIn(range))
                    picking = false
                }
                Action("Cancel", ButtonKind.TEXT) { picking = false }
            }
        }
    }
}

/**
 * An app on one line: `LibreWolf  1h 46m / 2h  ▬▬▬`. Tapped, it expands in place to the focus list,
 * the daily usage limit toggle/setup, and folds back on Done or a second tap.
 */
@Composable
internal fun AppLimitCard(app: HubApp, hub: HubView, most: Long, open: Boolean, actions: Actions, onToggle: () -> Unit) {
    val colors = Theme.colors
    val limit = app.limitMinutes
    val share = app.usedMinutes.toDouble() / (limit ?: most.coerceAtLeast(1))
    val warn = app.locked || (limit != null && share >= WARN_AT)
    val ink = if (warn) colors.negative else if (limit != null) colors.text else colors.muted
    val turn by animateFloatAsState(if (open) 90f else 0f)
    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = Space.target)
                .clickable(role = Role.Button, onClick = onToggle)
                .semantics {
                    contentDescription = "${app.label}, ${Format.duration(Duration.ofMinutes(app.usedMinutes))} today" +
                        (limit?.let { ", limit $it minutes" } ?: "") + (if (app.locked) ", locked until tomorrow" else "")
                    stateDescription = if (open) "Open" else "Closed"
                }
                .padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AppIcon(app.pkg, 32.dp)
            Txt(app.label, Type.bodyStrong, modifier = Modifier.weight(1f).padding(horizontal = 12.dp), maxLines = 1)
            if (app.locked) Icon(Glyph.LOCK, colors.negative, 16.dp, Modifier.padding(end = 6.dp))
            Txt(Format.usage(app.usedMinutes, limit), Type.bodyStrong, if (warn) colors.negative else colors.text, maxLines = 1)
            ProgressPill(share, Modifier.weight(0.7f).padding(start = 12.dp), ink)
            Icon(Glyph.NEXT, colors.muted, modifier = Modifier.padding(start = 8.dp).rotate(turn))
        }
        AnimatedVisibility(open, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
            LimitControls(app, hub, actions, onToggle)
        }
    }
}

@Composable
private fun LimitControls(app: HubApp, hub: HubView, actions: Actions, done: () -> Unit) {
    val colors = Theme.colors
    Column(Modifier.fillMaxWidth().padding(start = 44.dp, bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Txt(app.category, Type.small, colors.muted)
        SwitchRow("Block in focus sessions", "Adds it to your focus list", app.onList) { actions.setFocusApp(app.pkg, it) }
        DailyLimitToggleControl(
            stateKey = "app-limit-${app.pkg}",
            limitMinutes = app.limitMinutes?.toInt(),
            usedMinutes = app.usedMinutes.toInt(),
            range = UsageLimits.MINUTES,
            offDescription = "Off. Turn on to set a daily limit for this app",
            onSet = { minutes -> actions.setLimit(app.pkg, minutes?.toLong()) },
        )
        FEEDS[app.pkg]?.let { (feed, title) ->
            val on = when (feed) {
                ShortFormFeed.INSTAGRAM_REELS -> hub.blockReels
                ShortFormFeed.YOUTUBE_SHORTS -> hub.blockShorts
                ShortFormFeed.FACEBOOK_REELS -> hub.blockFacebookReels
                else -> false
            }
            SwitchRow(title, "The app stays open; only its short video feed is paused, all day", on) { actions.setFeed(feed, it) }
        }
        Action("Done", ButtonKind.SECONDARY, modifier = Modifier.align(Alignment.End), onClick = done)
    }
}
