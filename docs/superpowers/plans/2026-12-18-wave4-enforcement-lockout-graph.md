# Wave 4: Facebook Reels & Short-Form Daily Limits, Narrowed Lockout & Usage Trend Graph

**Goal:** Add Facebook Reels blocking and per-feed daily time limits for Instagram Reels, YouTube Shorts, and Facebook Reels; narrow Lockout so it only guards rule/limit-loosening settings; and display a start-of-day to end-of-day usage trend graph in Metrics.

**Architecture:** `ContentPolicy` adds Facebook Reels native view IDs + `activeFeed(snapshot)`. A pure `FeedTimeTracker` tracks per-feed daily usage/limits stored in `Setting.FEED_LIMITS` and `Setting.FEED_USAGE` (no schema bump needed) and drives `OrganizaAccessibilityService` feed-limit enforcement. `CoreActions` narrows `guard()` to blocker/limit settings. `UsageController` computes 24 hourly cumulative buckets using existing `AppUsage.perApp(from, to)`, rendered as a line+area trend chart in `ScreenTimePanel`.

**Tech Stack:** Kotlin/JVM (`core/enforcement`, `core/storage`, `core/presentation`), Compose Multiplatform (`app/shared`), Android AccessibilityService (`app/android`).

---

### Task 1: Facebook Reels detection + `FeedTimeTracker` in `core/enforcement`
- **Files:** Modify `core/enforcement/src/main/kotlin/org/organiza/enforcement/ContentPolicy.kt`, Create `core/enforcement/src/main/kotlin/org/organiza/enforcement/FeedTimeTracker.kt`, `core/enforcement/src/test/kotlin/org/organiza/enforcement/FeedTimeTrackerTest.kt`
- **Steps:**
  - [ ] Write unit tests in `FeedTimeTrackerTest` covering Facebook Reels detection (native + browser), per-feed time accumulation, day rollover, limit enforcement, and codec serialization.
  - [ ] Add Facebook Reels native view IDs + `/reels` path + `activeFeed()` in `ContentPolicy`.
  - [ ] Implement `FeedTimeTracker`.
  - [ ] Run `:core:enforcement:test`.

### Task 2: Wire Facebook Reels & per-feed daily limits in Storage, Hub, Android Service & UI
- **Files:** Modify `core/storage/src/main/kotlin/org/organiza/storage/LimitStores.kt`, `app/shared/src/commonMain/kotlin/org/organiza/ui/UiSnapshot.kt`, `Actions.kt`, `CoreActions.kt`, `Hub.kt`, `HubController.kt`, `BlockerHubScreen.kt`, `app/android/src/main/kotlin/org/organiza/android/feature/blocker/OrganizaAccessibilityService.kt`
- **Steps:**
  - [ ] Add `Setting.BLOCK_FACEBOOK_REELS`, `Setting.FEED_LIMITS`, `Setting.FEED_USAGE`.
  - [ ] Wire `HubController` (`feedLimits`, `setFeed`, `setFeedLimit`, `onFeedSeen`, `isFeedBlockedNow`, `feedRemainingMillis`).
  - [ ] Update `OrganizaAccessibilityService` to track active feed time and enforce daily feed limits + full blocks.
  - [ ] Update `BlockerHubScreen` `"Inside apps"` panel with Instagram Reels, YouTube Shorts, and Facebook Reels full-block toggles + daily time-limit pills (`Off`, `10m`, `15m`, `30m`, `60m`).

### Task 3: Narrow Lockout to blocker/limit settings
- **Files:** Modify `app/shared/src/commonMain/kotlin/org/organiza/app/CoreActions.kt`, `app/shared/src/commonMain/kotlin/org/organiza/feature/profile/ProfileScreen.kt`, `app/desktop/src/test/kotlin/org/organiza/desktop/DesktopAppTest.kt`
- **Steps:**
  - [ ] Keep Lockout guarding: removing app/site from focus list, removing/raising daily app limit, turning off or loosening short-form feed block/limit, and turning off Lockout itself.
  - [ ] Remove Lockout guard from ending sessions, editing/deleting calendar blocks, voice session cancel, and unlinking devices.
  - [ ] Update `LockoutPanel` description and `DesktopAppTest`.

### Task 4: Start-of-day to end-of-day usage trend graph
- **Files:** Modify `core/presentation/src/main/kotlin/org/organiza/presentation/UsageReport.kt`, `app/shared/src/commonMain/kotlin/org/organiza/feature/metrics/UsageController.kt`, `app/shared/src/commonMain/kotlin/org/organiza/feature/metrics/ScreenTimePanel.kt`, Create `core/presentation/src/test/kotlin/org/organiza/presentation/UsageTrendTest.kt`
- **Steps:**
  - [ ] Add `HourlyPoint(hour, minutes, cumulative)` + `UsageReport.hourly` + `UsageReport.peakHour()` + unit tests in `UsageTrendTest`.
  - [ ] Compute 24 hourly cumulative points for the day in `UsageController`.
  - [ ] Render `DayTrendGraph` (smooth cumulative line + area fill from `00:00` to `24:00` with gridlines, y-ticks, current-hour dot, and peak hour callout) in `ScreenTimePanel`.
  - [ ] Run `./gradlew test :app:android:compileDebugKotlin :app:android:compileDebugAndroidTestKotlin`.
