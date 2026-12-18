package org.organiza.enforcement

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import org.organiza.domain.PackageName
import org.organiza.domain.Parsed

class FeedTimeTrackerTest {
    private val policy = ContentPolicy("Organiza")
    private val zone = ZoneOffset.UTC
    private val fb = (PackageName.parse("com.facebook.katana") as Parsed.Valid).value
    private val chrome = (PackageName.parse("com.android.chrome") as Parsed.Valid).value

    @Test
    fun `facebook reels are detected in native app and browser`() {
        val nativeSnap = ScreenSnapshot(fb, viewIds = setOf("com.facebook.katana:id/reels_viewer_root"))
        assertEquals(ShortFormFeed.FACEBOOK_REELS, policy.activeFeed(nativeSnap))
        assertEquals(
            ContentDecision.BLOCK_SHORT_FORM,
            policy.decide(nativeSnap, BlockList.EMPTY, blockShortForm = true, strict = false),
        )
        val browserSnap = ScreenSnapshot(chrome, urlBarText = "https://m.facebook.com/reels/12345")
        assertEquals(ShortFormFeed.FACEBOOK_REELS, policy.activeFeed(browserSnap))
    }

    @Test
    fun `daily feed time limit allows until budget is spent then blocks and resets next day`() {
        val tracker = FeedTimeTracker()
        val limits = mapOf(ShortFormFeed.INSTAGRAM_REELS to 5)
        val t0 = Instant.parse("2026-12-18T10:00:00Z")

        tracker.onSeen(ShortFormFeed.INSTAGRAM_REELS, t0, zone)
        assertFalse(tracker.isBlocked(ShortFormFeed.INSTAGRAM_REELS, emptySet(), limits, t0.plusSeconds(120), zone))
        assertEquals(180_000L, tracker.remainingMillis(ShortFormFeed.INSTAGRAM_REELS, limits, t0.plusSeconds(120), zone))

        // Reach 5 minutes (300 seconds) -> blocked.
        tracker.onSeen(ShortFormFeed.INSTAGRAM_REELS, t0.plusSeconds(300), zone)
        assertTrue(tracker.isBlocked(ShortFormFeed.INSTAGRAM_REELS, emptySet(), limits, t0.plusSeconds(300), zone))

        // Persistence round-trip.
        val encoded = tracker.encodeCurrent(LocalDate.parse("2026-12-18"))
        val restored = FeedTimeTracker().apply { restore(encoded, LocalDate.parse("2026-12-18")) }
        assertTrue(restored.isBlocked(ShortFormFeed.INSTAGRAM_REELS, emptySet(), limits, t0.plusSeconds(310), zone))

        // Next day resets automatically.
        val nextDay = Instant.parse("2026-12-19T08:00:00Z")
        restored.onSeen(ShortFormFeed.INSTAGRAM_REELS, nextDay, zone)
        assertFalse(restored.isBlocked(ShortFormFeed.INSTAGRAM_REELS, emptySet(), limits, nextDay, zone))
    }

    @Test
    fun `limits codec round-trips valid feed budgets`() {
        val limits = mapOf(
            ShortFormFeed.INSTAGRAM_REELS to 15,
            ShortFormFeed.YOUTUBE_SHORTS to 30,
            ShortFormFeed.FACEBOOK_REELS to 10,
        )
        assertEquals(limits, FeedTimeTracker.decodeLimits(FeedTimeTracker.encodeLimits(limits)))
    }
}
