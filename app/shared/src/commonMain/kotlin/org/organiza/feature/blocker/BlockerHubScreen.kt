package org.organiza.feature.blocker

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import java.time.Duration
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.organiza.enforcement.FeedTimeTracker
import org.organiza.enforcement.ShortFormFeed
import org.organiza.presentation.Device
import org.organiza.presentation.Format
import org.organiza.ui.*

/** The distraction blocker hub, inside Metrics (ADR-0021): short video feeds, daily limits, focus list and sites. */
@Composable
fun BlockerHub(ui: UiSnapshot, actions: Actions, openApp: MutableState<String?> = rememberSaveable { mutableStateOf(null) }) {
    val colors = Theme.colors
    val hub = ui.hub
    var showAll by rememberSaveable { mutableStateOf(false) }
    var site by rememberSaveable { mutableStateOf("") }
    var search by rememberSaveable { mutableStateOf("") }
    var openFeed by rememberSaveable { mutableStateOf<ShortFormFeed?>(null) }
    Txt("Distraction blocker", Type.section, modifier = Modifier.padding(top = 8.dp).semantics { heading() })
    // Reels and Shorts are paused inside the phone apps; a computer has no such apps to reach into.
    if (ui.device == Device.PHONE) Panel {
        PanelHeader("Inside apps")
        FeedAppCard(
            pkg = "com.instagram.android",
            fallback = Glyph.CAMERA,
            appTitle = "Instagram Reels",
            blockTitle = "Block Reels",
            feed = ShortFormFeed.INSTAGRAM_REELS,
            blocked = hub.blockReels,
            limitMinutes = hub.feedLimits[ShortFormFeed.INSTAGRAM_REELS],
            usedMinutes = hub.feedUsedMinutes[ShortFormFeed.INSTAGRAM_REELS] ?: 0,
            open = openFeed == ShortFormFeed.INSTAGRAM_REELS,
            onToggle = { openFeed = if (openFeed == ShortFormFeed.INSTAGRAM_REELS) null else ShortFormFeed.INSTAGRAM_REELS },
            actions = actions,
        )
        Rule()
        FeedAppCard(
            pkg = "com.google.android.youtube",
            fallback = Glyph.PLAY,
            appTitle = "YouTube Shorts",
            blockTitle = "Block Shorts",
            feed = ShortFormFeed.YOUTUBE_SHORTS,
            blocked = hub.blockShorts,
            limitMinutes = hub.feedLimits[ShortFormFeed.YOUTUBE_SHORTS],
            usedMinutes = hub.feedUsedMinutes[ShortFormFeed.YOUTUBE_SHORTS] ?: 0,
            open = openFeed == ShortFormFeed.YOUTUBE_SHORTS,
            onToggle = { openFeed = if (openFeed == ShortFormFeed.YOUTUBE_SHORTS) null else ShortFormFeed.YOUTUBE_SHORTS },
            actions = actions,
        )
        Rule()
        FeedAppCard(
            pkg = "com.facebook.katana",
            fallback = Glyph.PLAY,
            appTitle = "Facebook Reels",
            blockTitle = "Block Facebook Reels",
            feed = ShortFormFeed.FACEBOOK_REELS,
            blocked = hub.blockFacebookReels,
            limitMinutes = hub.feedLimits[ShortFormFeed.FACEBOOK_REELS],
            usedMinutes = hub.feedUsedMinutes[ShortFormFeed.FACEBOOK_REELS] ?: 0,
            open = openFeed == ShortFormFeed.FACEBOOK_REELS,
            onToggle = { openFeed = if (openFeed == ShortFormFeed.FACEBOOK_REELS) null else ShortFormFeed.FACEBOOK_REELS },
            actions = actions,
        )
    }
    val mine = hub.apps.filter { it.onList || it.limitMinutes != null }
    var open by openApp
    Panel {
        PanelHeader("Your apps") { Action(if (showAll) "Done" else "Add apps", ButtonKind.TEXT) { showAll = !showAll } }
        if (mine.isEmpty()) Txt("No apps yet. Choose Add apps to pick some.", Type.body, colors.muted)
        mine.forEachIndexed { index, app ->
            if (index > 0) Rule()
            key(app.pkg) {
                AppLimitCard(app, hub, mine.maxOf { it.usedMinutes }, open == app.pkg, actions) { open = if (open == app.pkg) null else app.pkg }
            }
        }
    }
    if (showAll) {
        // The picker: every launchable app, searchable, grouped by the category it declares.
        val query = search.trim().lowercase()
        val found = hub.apps.filter { it !in mine && (query.isEmpty() || query in it.label.lowercase() || query in it.pkg) }
        Panel {
            PanelHeader("Add apps")
            Field(search, { search = it }, "Search apps")
            if (found.isEmpty()) Txt("No app matches.", Type.body, colors.muted)
            found.groupBy { it.category }.toSortedMap().forEach { (category, apps) ->
                Txt(category, Type.small, colors.muted, Modifier.padding(top = 12.dp, bottom = 4.dp))
                apps.forEach { app -> PickRow(app, actions) { open = app.pkg } }
            }
        }
    }
    Panel {
        PanelHeader("Websites")
        hub.sites.forEach { domain ->
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Txt(domain, Type.body, modifier = Modifier.weight(1f))
                Action("Remove", ButtonKind.TEXT) { actions.removeFocusSite(domain) }
            }
        }
        Field(site, { site = it }, "Add a site, like reddit.com")
        Action("Add site", ButtonKind.SECONDARY, enabled = site.isNotBlank()) { actions.addFocusSite(site); site = "" }
        Txt("Sites are blocked with their subdomains during sessions.", Type.small, colors.muted)
    }
}

/**
 * Expandable short-form feed row: tap to expand -> Block Reels/Shorts toggle + Daily usage limit toggle
 * (which prompts for preset/custom minutes and collapses back to a toggle once set).
 */
@Composable
private fun FeedAppCard(
    pkg: String,
    fallback: Glyph,
    appTitle: String,
    blockTitle: String,
    feed: ShortFormFeed,
    blocked: Boolean,
    limitMinutes: Int?,
    usedMinutes: Int,
    open: Boolean,
    onToggle: () -> Unit,
    actions: Actions,
) {
    val colors = Theme.colors
    val turn by animateFloatAsState(if (open) 90f else 0f)
    val summary = when {
        blocked -> "Blocked"
        limitMinutes != null -> "${usedMinutes}m / ${Format.duration(Duration.ofMinutes(limitMinutes.toLong()))}"
        else -> "Off"
    }
    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = Space.target)
                .clickable(role = Role.Button, onClick = onToggle)
                .semantics { stateDescription = if (open) "Open" else "Closed" }
                .padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AppIcon(pkg, 32.dp, fallback)
            Txt(appTitle, Type.bodyStrong, modifier = Modifier.weight(1f).padding(horizontal = 12.dp), maxLines = 1)
            Txt(summary, Type.small, if (blocked || limitMinutes != null) colors.text else colors.muted, maxLines = 1)
            Icon(Glyph.NEXT, colors.muted, modifier = Modifier.padding(start = 8.dp).rotate(turn))
        }
        AnimatedVisibility(open, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
            Column(Modifier.fillMaxWidth().padding(start = 44.dp, bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                SwitchRow(blockTitle, "The app stays open; only this feed is blocked all day", blocked) {
                    actions.setFeed(feed, it)
                }
                if (!blocked) {
                    DailyLimitToggleControl(
                        stateKey = "feed-limit-${feed.name}",
                        limitMinutes = limitMinutes,
                        usedMinutes = usedMinutes,
                        range = FeedTimeTracker.LIMIT_MINUTES,
                        offDescription = "Off. Turn on to set a daily time limit for this feed",
                        onSet = { minutes -> actions.setFeedLimit(feed, minutes) },
                    )
                }
                Action("Done", ButtonKind.SECONDARY, modifier = Modifier.align(Alignment.End), onClick = onToggle)
            }
        }
    }
}

/** One app to pick: its icon, name and today's use, with quick add to the focus list or daily limit. */
@Composable
private fun PickRow(app: HubApp, actions: Actions, onOpen: () -> Unit) {
    val colors = Theme.colors
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        AppIcon(app.pkg)
        Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
            Txt(app.label, Type.bodyStrong, maxLines = 1)
            Txt("${app.usedMinutes} min today", Type.small, colors.muted)
        }
        Action("Limit", ButtonKind.TEXT) { actions.setLimit(app.pkg, 30); onOpen() }
        Spacer(Modifier.width(8.dp))
        Action("Block", ButtonKind.SECONDARY) { actions.setFocusApp(app.pkg, true) }
    }
}

/** The app's launcher icon, loaded off the main thread. */
@Composable
internal fun AppIcon(pkg: String, size: androidx.compose.ui.unit.Dp = 36.dp, fallback: Glyph? = null) {
    val icon = rememberAppIcon(pkg)
    val shape = RoundedCornerShape(10.dp)
    Box(Modifier.size(size).clip(shape).background(Theme.colors.raised, shape), contentAlignment = Alignment.Center) {
        // Where the app is not installed, as on a computer, a plain glyph says what it is.
        if (icon != null) Image(icon, contentDescription = null, modifier = Modifier.size(size)) else fallback?.let { Icon(it, Theme.colors.text, size * 0.6f) }
    }
}

/** The launcher icon of an installed app, or null while it loads or when there is none. Each is drawn once. */
@Composable
fun rememberAppIcon(pkg: String, load: (String) -> ImageBitmap? = appIconLoader()): ImageBitmap? =
    // Keyed by the app: produceState alone keeps the last app's icon when a row moves to an app drawn before.
    key(pkg) {
        val icon by produceState(AppIcons.get(pkg), pkg) {
            if (!AppIcons.has(pkg)) value = withContext(Dispatchers.IO) { load(pkg) }.also { AppIcons.put(pkg, it) }
        }
        icon
    }

/** Draws one app's icon; slow, so it runs off the main thread and only once per app. */
@Composable
internal expect fun appIconLoader(): (String) -> ImageBitmap?

/** Icons already drawn, so a list scrolled fast or opened again never draws them twice. */
private object AppIcons {
    private val drawn = object : LinkedHashMap<String, ImageBitmap?>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, ImageBitmap?>): Boolean = size > MAX
    }

    @Synchronized fun get(pkg: String): ImageBitmap? = drawn[pkg]

    @Synchronized fun has(pkg: String): Boolean = drawn.containsKey(pkg)

    @Synchronized fun put(pkg: String, icon: ImageBitmap?) {
        drawn[pkg] = icon
    }

    // About 36 KB each at 96 pixels.
    private const val MAX = 300
}
