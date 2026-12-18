package org.organiza.feature.blocker

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.key
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.organiza.presentation.Device
import org.organiza.ui.*
import org.organiza.enforcement.ShortFormFeed

/** The distraction blocker hub, inside Metrics (ADR-0021): the focus list, daily limits and short video switches. */
@Composable
fun BlockerHub(ui: UiSnapshot, actions: Actions, openApp: MutableState<String?> = rememberSaveable { mutableStateOf(null) }) {
    val colors = Theme.colors
    val hub = ui.hub
    var showAll by rememberSaveable { mutableStateOf(false) }
    var site by rememberSaveable { mutableStateOf("") }
    var search by rememberSaveable { mutableStateOf("") }
    Txt("Distraction blocker", Type.section, modifier = Modifier.padding(top = 8.dp).semantics { heading() })
    // Reels and Shorts are paused inside the phone apps; a computer has no such apps to reach into.
    if (ui.device == Device.PHONE) Panel {
        PanelHeader("Inside apps")
        FeedControlRow(
            pkg = "com.instagram.android",
            fallback = Glyph.CAMERA,
            title = "Block Reels tab only",
            description = "Instagram stays open; block Reels all day or set a daily time limit",
            feed = ShortFormFeed.INSTAGRAM_REELS,
            blocked = hub.blockReels,
            limitMinutes = hub.feedLimits[ShortFormFeed.INSTAGRAM_REELS],
            usedMinutes = hub.feedUsedMinutes[ShortFormFeed.INSTAGRAM_REELS] ?: 0,
            actions = actions,
        )
        Rule()
        FeedControlRow(
            pkg = "com.google.android.youtube",
            fallback = Glyph.PLAY,
            title = "Block YT Shorts",
            description = "YouTube stays open; block Shorts all day or set a daily time limit",
            feed = ShortFormFeed.YOUTUBE_SHORTS,
            blocked = hub.blockShorts,
            limitMinutes = hub.feedLimits[ShortFormFeed.YOUTUBE_SHORTS],
            usedMinutes = hub.feedUsedMinutes[ShortFormFeed.YOUTUBE_SHORTS] ?: 0,
            actions = actions,
        )
        Rule()
        FeedControlRow(
            pkg = "com.facebook.katana",
            fallback = Glyph.PLAY,
            title = "Block Facebook Reels",
            description = "Facebook stays open; block Reels all day or set a daily time limit",
            feed = ShortFormFeed.FACEBOOK_REELS,
            blocked = hub.blockFacebookReels,
            limitMinutes = hub.feedLimits[ShortFormFeed.FACEBOOK_REELS],
            usedMinutes = hub.feedUsedMinutes[ShortFormFeed.FACEBOOK_REELS] ?: 0,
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
                apps.forEach { app -> PickRow(app, actions) }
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

private val FEED_LIMIT_CHOICES: List<Int?> = listOf(null, 10, 15, 30, 60)

/** Full block switch plus optional daily time-limit selector for a short-form feed. */
@Composable
private fun FeedControlRow(
    pkg: String,
    fallback: Glyph,
    title: String,
    description: String,
    feed: ShortFormFeed,
    blocked: Boolean,
    limitMinutes: Int?,
    usedMinutes: Int,
    actions: Actions,
) {
    val colors = Theme.colors
    Column(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AppIcon(pkg, 36.dp, fallback)
            Box(Modifier.weight(1f).padding(start = 12.dp)) {
                SwitchRow(title, description, blocked) { actions.setFeed(feed, it) }
            }
        }
        if (!blocked) {
            val status = if (limitMinutes != null) "Daily limit: $usedMinutes / $limitMinutes min today" else "Or limit daily usage:"
            Txt(status, Type.small, colors.muted, Modifier.padding(start = 48.dp, top = 4.dp, bottom = 6.dp))
            Box(Modifier.padding(start = 48.dp)) {
                Segmented(FEED_LIMIT_CHOICES, limitMinutes, { m -> if (m == null) "Off" else "${m}m" }) { chosen ->
                    actions.setFeedLimit(feed, chosen)
                }
            }
        }
    }
}

/** One app to pick: its icon, name and today's use, with quick add to the list or a daily limit. */
@Composable
private fun PickRow(app: HubApp, actions: Actions) {
    val colors = Theme.colors
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        AppIcon(app.pkg)
        Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
            Txt(app.label, Type.bodyStrong, maxLines = 1)
            Txt("${app.usedMinutes} min today", Type.small, colors.muted)
        }
        Action("Limit", ButtonKind.TEXT) { actions.setLimit(app.pkg, 60) }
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
