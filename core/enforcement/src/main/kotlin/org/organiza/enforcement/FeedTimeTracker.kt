package org.organiza.enforcement

import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * Tracks daily foreground time spent inside individual short-form video feeds (Instagram Reels,
 * YouTube Shorts, Facebook Reels) so feeds can be daily-limited instead of only fully blocked.
 */
public class FeedTimeTracker {
    private var day: LocalDate? = null
    private val used = mutableMapOf<ShortFormFeed, Long>()
    private var active: ShortFormFeed? = null
    private var activeSince: Instant? = null

    /** Restores persisted usage for [today]; stale days are discarded automatically. */
    @Synchronized
    public fun restore(raw: String?, today: LocalDate) {
        day = today
        used.clear()
        val parsed = decodeUsage(raw)
        if (parsed != null && parsed.first == today) {
            used.putAll(parsed.second)
        }
    }

    /** Records that [feed] (or null when leaving any feed) is currently on screen at [now]. Returns true if totals changed. */
    @Synchronized
    public fun onSeen(feed: ShortFormFeed?, now: Instant, zone: ZoneId): Boolean {
        val today = now.atZone(zone).toLocalDate()
        var changed = false
        if (day != null && day != today) {
            used.clear()
            active = null
            activeSince = null
            changed = true
        }
        day = today
        val prev = active
        val since = activeSince
        if (prev != null && since != null) {
            val elapsed = Duration.between(since, now).seconds.coerceIn(0, MAX_TICK_SECONDS)
            if (elapsed > 0) {
                used[prev] = (used[prev] ?: 0L) + elapsed
                changed = true
            }
        }
        active = feed
        activeSince = if (feed != null) now else null
        return changed
    }

    /** Seconds spent in [feed] today up to [now], including an in-progress stretch. */
    @Synchronized
    public fun usedSeconds(feed: ShortFormFeed, now: Instant, zone: ZoneId): Long {
        val today = now.atZone(zone).toLocalDate()
        if (day != today) return 0L
        val base = used[feed] ?: 0L
        val extra = if (active == feed && activeSince != null) {
            Duration.between(activeSince, now).seconds.coerceIn(0, MAX_TICK_SECONDS)
        } else {
            0L
        }
        return base + extra
    }

    @Synchronized
    public fun usedMinutesSnapshot(now: Instant, zone: ZoneId): Map<ShortFormFeed, Int> =
        ShortFormFeed.entries.associateWith { (usedSeconds(it, now, zone) / 60L).toInt() }.filterValues { it > 0 }

    /** True if [feed] should be blocked right now: either fully blocked or its daily minute budget is spent. */
    @Synchronized
    public fun isBlocked(
        feed: ShortFormFeed,
        fullBlocked: Set<ShortFormFeed>,
        limits: Map<ShortFormFeed, Int>,
        now: Instant,
        zone: ZoneId,
    ): Boolean {
        if (feed in fullBlocked) return true
        val limitMinutes = limits[feed] ?: return false
        return usedSeconds(feed, now, zone) >= limitMinutes * 60L
    }

    /** Milliseconds remaining in [feed]'s daily limit, or null when no daily limit is set. */
    @Synchronized
    public fun remainingMillis(feed: ShortFormFeed, limits: Map<ShortFormFeed, Int>, now: Instant, zone: ZoneId): Long? {
        val limitMinutes = limits[feed] ?: return null
        val leftSeconds = (limitMinutes * 60L - usedSeconds(feed, now, zone)).coerceAtLeast(0L)
        return leftSeconds * 1000L
    }

    @Synchronized
    public fun encodeCurrent(today: LocalDate): String = encodeUsage(today, used)

    public companion object {
        /** Allowed daily limit range for a short-form feed, in minutes. */
        public val LIMIT_MINUTES: IntRange = 5..180

        // Cap a single un-flushed stretch to 10 minutes so a missed screen-off event never eats a whole day.
        private const val MAX_TICK_SECONDS = 600L

        public fun encodeLimits(limits: Map<ShortFormFeed, Int>): String =
            limits.entries.sortedBy { it.key.name }.joinToString(",") { "${it.key.name}=${it.value}" }

        public fun decodeLimits(raw: String?): Map<ShortFormFeed, Int> {
            if (raw.isNullOrBlank()) return emptyMap()
            return raw.split(',').mapNotNull { entry ->
                val parts = entry.split('=')
                if (parts.size != 2) return@mapNotNull null
                val feed = runCatching { ShortFormFeed.valueOf(parts[0].trim()) }.getOrNull() ?: return@mapNotNull null
                val mins = parts[1].trim().toIntOrNull()?.takeIf { it in LIMIT_MINUTES } ?: return@mapNotNull null
                feed to mins
            }.toMap()
        }

        public fun encodeUsage(day: LocalDate, seconds: Map<ShortFormFeed, Long>): String =
            "$day|" + seconds.entries.sortedBy { it.key.name }.joinToString(",") { "${it.key.name}=${it.value}" }

        public fun decodeUsage(raw: String?): Pair<LocalDate, Map<ShortFormFeed, Long>>? {
            if (raw.isNullOrBlank() || '|' !in raw) return null
            val day = runCatching { LocalDate.parse(raw.substringBefore('|')) }.getOrNull() ?: return null
            val body = raw.substringAfter('|')
            if (body.isBlank()) return day to emptyMap()
            val map = body.split(',').mapNotNull { entry ->
                val parts = entry.split('=')
                if (parts.size != 2) return@mapNotNull null
                val feed = runCatching { ShortFormFeed.valueOf(parts[0].trim()) }.getOrNull() ?: return@mapNotNull null
                val secs = parts[1].trim().toLongOrNull()?.coerceAtLeast(0L) ?: return@mapNotNull null
                feed to secs
            }.toMap()
            return day to map
        }
    }
}
