package org.organiza.enforcement

import org.organiza.domain.DomainName
import org.organiza.domain.PackageName
import org.organiza.domain.Parsed
import org.organiza.domain.port.BlockTarget

/**
 * What the accessibility layer read from the current screen. [guardedText] must stay
 * empty unless [ContentPolicy.isGuarded] is true for the app, so that visible text from
 * other apps is never collected.
 */
public data class ScreenSnapshot(
    val app: PackageName,
    val urlBarText: String? = null,
    val viewIds: Set<String> = emptySet(),
    val guardedText: Set<String> = emptySet(),
    val windowClass: String? = null,
    val feedHints: Set<ShortFormFeed> = emptySet(),
)

public enum class ContentDecision { ALLOW, BLOCK_DOMAIN, BLOCK_SHORT_FORM, BLOCK_TAMPER }

/** A short video feed that can be blocked on its own, inside the app or in a browser (ADR-0018). */
public enum class ShortFormFeed { YOUTUBE_SHORTS, INSTAGRAM_REELS, FACEBOOK_REELS, TIKTOK }

public class ContentPolicy(private val appLabel: String) {
    public fun decide(
        snapshot: ScreenSnapshot,
        blockList: BlockList,
        blockShortForm: Boolean,
        strict: Boolean,
    ): ContentDecision = when (target(snapshot, blockList, blockShortForm, strict)) {
        is BlockTarget.Guard -> ContentDecision.BLOCK_TAMPER
        is BlockTarget.Site -> ContentDecision.BLOCK_DOMAIN
        is BlockTarget.ShortForm -> ContentDecision.BLOCK_SHORT_FORM
        is BlockTarget.App, is BlockTarget.Limit, null -> ContentDecision.ALLOW
    }

    /** What to intervene on for this screen, or null to allow it. [blockShortForm] means every feed. */
    public fun target(
        snapshot: ScreenSnapshot,
        blockList: BlockList,
        blockShortForm: Boolean,
        strict: Boolean,
    ): BlockTarget? = target(snapshot, blockList, if (blockShortForm) ShortFormFeed.entries.toSet() else emptySet(), strict)

    public fun target(
        snapshot: ScreenSnapshot,
        blockList: BlockList,
        feeds: Set<ShortFormFeed>,
        strict: Boolean,
    ): BlockTarget? {
        if (strict && namesThisApp(snapshot)) return BlockTarget.Guard(snapshot.app)
        val url = urlBarId(snapshot.app)?.let { snapshot.urlBarText }?.let(::parseUrl)
        url?.let { blockList.entryFor(it.host) }?.let { return BlockTarget.Site(snapshot.app, it) }
        val active = activeFeed(snapshot, url)
        if (active != null && active in feeds) {
            return BlockTarget.ShortForm(snapshot.app)
        }
        return null
    }

    /** Identifies which short-form video feed is currently open on screen (native app or browser), or null. */
    public fun activeFeed(snapshot: ScreenSnapshot): ShortFormFeed? {
        val url = urlBarId(snapshot.app)?.let { snapshot.urlBarText }?.let(::parseUrl)
        return activeFeed(snapshot, url)
    }

    private fun activeFeed(snapshot: ScreenSnapshot, url: ParsedUrl?): ShortFormFeed? {
        url?.let { parsed ->
            SHORT_FORM_PATHS.firstOrNull { (_, site, prefix) ->
                site.covers(parsed.host) && (prefix.isEmpty() || parsed.path == prefix || parsed.path.startsWith("$prefix/"))
            }?.let { return it.first }
        }
        snapshot.viewIds.firstNotNullOfOrNull { feedForViewId(snapshot.app, it) }?.let { return it }
        feedForWindowClass(snapshot.app, snapshot.windowClass)?.let { return it }
        return snapshot.feedHints.firstOrNull()
    }

    private fun feedForViewId(app: PackageName, id: String): ShortFormFeed? {
        SHORT_FORM_VIEW_IDS[id]?.let { return it }
        val lower = id.lowercase()
        return when (app.value) {
            "com.facebook.katana", "com.facebook.lite" ->
                if ("fb_shorts" in lower || "reels_viewer" in lower || "reel_viewer" in lower) ShortFormFeed.FACEBOOK_REELS else null
            "com.instagram.android" ->
                if ("clips_viewer" in lower || "clips_video_container" in lower) ShortFormFeed.INSTAGRAM_REELS else null
            "com.google.android.youtube" ->
                if ("reel_recycler" in lower || "reel_player" in lower || "reel_watch" in lower || "shorts_player" in lower) ShortFormFeed.YOUTUBE_SHORTS else null
            else -> null
        }
    }

    private fun feedForWindowClass(app: PackageName, windowClass: String?): ShortFormFeed? {
        val cls = windowClass?.lowercase() ?: return null
        return when (app.value) {
            "com.facebook.katana", "com.facebook.lite" ->
                if ("fbshorts" in cls || "reels" in cls) ShortFormFeed.FACEBOOK_REELS else null
            else -> null
        }
    }

    private fun namesThisApp(snapshot: ScreenSnapshot): Boolean =
        isGuarded(snapshot.app) && snapshot.guardedText.any { it.contains(appLabel, ignoreCase = true) }

    private data class ParsedUrl(val host: DomainName, val path: String)

    private fun parseUrl(raw: String): ParsedUrl? {
        // Chrome appends labels such as "Connection is not secure" to the bar's text. A search
        // starts with an ordinary word, so its first token does not parse as a host below.
        val text = raw.trim().substringBefore(' ')
        val rest = text.substringAfter("://", text)
        val authority = rest.substringBefore('/').substringBefore('?').substringBefore('#')
        val host = DomainName.parse(authority.substringAfterLast('@').substringBefore(':'))
        if (host !is Parsed.Valid) return null
        val path = rest.drop(authority.length).substringBefore('?').substringBefore('#')
        return ParsedUrl(host.value, path)
    }

    public companion object {
        private val URL_BAR_IDS = mapOf(
            "com.android.chrome" to "com.android.chrome:id/url_bar",
            "com.brave.browser" to "com.brave.browser:id/url_bar",
            "com.microsoft.emmx" to "com.microsoft.emmx:id/url_bar",
            "org.mozilla.firefox" to "org.mozilla.firefox:id/mozac_browser_toolbar_url_view",
            "com.sec.android.app.sbrowser" to "com.sec.android.app.sbrowser:id/location_bar_edit_text",
        )

        private val GUARDED_PACKAGES = setOf(
            "com.android.settings",
            "com.android.packageinstaller",
            "com.google.android.packageinstaller",
            "com.samsung.android.packageinstaller",
        )

        private val SHORT_FORM_PATHS = listOf(
            Triple(ShortFormFeed.YOUTUBE_SHORTS, site("youtube.com"), "/shorts"),
            Triple(ShortFormFeed.INSTAGRAM_REELS, site("instagram.com"), "/reels"),
            Triple(ShortFormFeed.INSTAGRAM_REELS, site("instagram.com"), "/reel"),
            Triple(ShortFormFeed.FACEBOOK_REELS, site("facebook.com"), "/reels"),
            Triple(ShortFormFeed.FACEBOOK_REELS, site("facebook.com"), "/reel"),
            Triple(ShortFormFeed.FACEBOOK_REELS, site("fb.watch"), ""),
            Triple(ShortFormFeed.TIKTOK, site("tiktok.com"), ""),
        )

        private val SHORT_FORM_APPS = setOf(
            "com.google.android.youtube",
            "com.instagram.android",
            "com.facebook.katana",
            "com.facebook.lite",
        )

        // Reels-player-only accessibility controls for Facebook (which strips viewIds under Litho/R8).
        // None of these appear on the normal Facebook News Feed, preventing false positives.
        private val FACEBOOK_REEL_PLAYER_MARKERS = setOf(
            "create a reel",
            "create reel",
            "search reels",
            "close reels",
            "original audio",
            "remix this reel",
            "watch more reels",
            "see more reels",
            "mute reel",
            "unmute reel",
            "like this reel",
            "comment on reel",
            "share this reel",
            "reels camera",
        )

        // Private view IDs, which apps can rename in any release. A Shorts tab label would
        // be no use here: it is on screen all the time, so matching it blocks the whole app.
        private val SHORT_FORM_VIEW_IDS = mapOf(
            "com.google.android.youtube:id/reel_recycler" to ShortFormFeed.YOUTUBE_SHORTS,
            "com.google.android.youtube:id/reel_player_page_container" to ShortFormFeed.YOUTUBE_SHORTS,
            "com.google.android.youtube:id/reel_watch_fragment_root" to ShortFormFeed.YOUTUBE_SHORTS,
            "com.instagram.android:id/clips_viewer_view_pager" to ShortFormFeed.INSTAGRAM_REELS,
            "com.instagram.android:id/clips_video_container" to ShortFormFeed.INSTAGRAM_REELS,
            "com.facebook.katana:id/reels_viewer_root" to ShortFormFeed.FACEBOOK_REELS,
            "com.facebook.katana:id/reels_viewer_container" to ShortFormFeed.FACEBOOK_REELS,
            "com.facebook.katana:id/fb_shorts_viewer_container" to ShortFormFeed.FACEBOOK_REELS,
            "com.facebook.katana:id/fb_shorts_video_view" to ShortFormFeed.FACEBOOK_REELS,
            "com.facebook.lite:id/reels_viewer_root" to ShortFormFeed.FACEBOOK_REELS,
        )

        private fun site(raw: String): DomainName = (DomainName.parse(raw) as Parsed.Valid).value

        /** The URL bar's view ID, or null when [app] is not a known browser. */
        public fun urlBarId(app: PackageName): String? = URL_BAR_IDS[app.value]

        /** True for system screens that can remove Organiza. Only these expose visible text. */
        public fun isGuarded(app: PackageName): Boolean = app.value in GUARDED_PACKAGES

        /** True for native apps that host a short-form feed we can detect without storing any user text. */
        public fun isShortFormApp(app: PackageName): Boolean = app.value in SHORT_FORM_APPS

        /**
         * Classifies one visible accessibility node inside a short-form app into its [ShortFormFeed],
         * or null. Evaluated strictly on-device; node strings are never stored, returned or logged.
         */
        public fun feedHintForNode(
            app: PackageName,
            text: String?,
            contentDescription: String?,
            selected: Boolean,
        ): ShortFormFeed? {
            val desc = contentDescription?.trim()?.lowercase().orEmpty()
            val label = text?.trim()?.lowercase().orEmpty()
            return when (app.value) {
                "com.facebook.katana", "com.facebook.lite" -> {
                    val isReelsTabSelected = selected && (
                        desc == "reels" || desc.startsWith("reels,") || desc.startsWith("reels ") ||
                            label == "reels"
                        )
                    val isPlayerMarker = desc in FACEBOOK_REEL_PLAYER_MARKERS ||
                        label in FACEBOOK_REEL_PLAYER_MARKERS ||
                        desc.startsWith("original audio") ||
                        desc.startsWith("create a reel")
                    if (isReelsTabSelected || isPlayerMarker) ShortFormFeed.FACEBOOK_REELS else null
                }
                "com.instagram.android" -> {
                    val isReelsTabSelected = selected && (desc == "reels" || desc.startsWith("reels,") || label == "reels")
                    if (isReelsTabSelected) ShortFormFeed.INSTAGRAM_REELS else null
                }
                "com.google.android.youtube" -> {
                    val isShortsTabSelected = selected && (desc == "shorts" || desc.startsWith("shorts,") || label == "shorts")
                    if (isShortsTabSelected) ShortFormFeed.YOUTUBE_SHORTS else null
                }
                else -> null
            }
        }
    }
}
