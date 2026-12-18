# Wave 1: UI/UX Polish & Quick Fixes Implementation Plan

> **For agentic workers:** Implementing sequentially with TDD (`/ponytail` minimal diffs).

**Goal:** Fix dark/light switch track contrast, eliminate desktop empty layout space on Home/Habits/Copilot, rename and inline AI Configuration under its switch, add Enter-to-sign-in and full-screen sign-in loading/error overlay, and enlarge the Android notification icon.

**Architecture:** Minimal targeted edits inside `app/shared` (`Theme`/`Components`/`Root`/`HomeScreen`/`HabitsScreen`/`CopilotScreen`/`ProfileScreen`/`AccountPanel`/`SyncController`) and `app/android` (`ic_notification.xml`/`Reminders.kt`). Zero new dependencies or schema changes.

**Tech Stack:** Kotlin Multiplatform, Compose Multiplatform, JUnit/Kotlin Test, Compose Desktop UI Test.

---

### Task 1: Fix `SwitchRow` track & thumb contrast in dark and light modes
- **Files:** Modify `app/shared/src/commonMain/kotlin/org/organiza/ui/Components.kt`, Create `app/desktop/src/test/kotlin/org/organiza/desktop/Wave1UiTest.kt`
- **Steps:**
  - [ ] Write failing test asserting `switchTrackColor(false, DarkPalette) != switchTrackColor(true, DarkPalette)` and `switchTrackColor(true, DarkPalette) == DarkPalette.primary` (and same for `LightPalette`).
  - [ ] Add `internal fun switchTrackColor` / `switchThumbColor` and update `SwitchRow` in `Components.kt` (`OFF`: `colors.raised` + `1.5.dp` `colors.muted` border + `colors.muted` thumb; `ON`: `colors.primary` + `colors.onPrimary` thumb). Leave `Palette.control` unchanged.
  - [ ] Run `:app:desktop:test --tests '*Wave1UiTest*'`.

### Task 2: Remove desktop empty UI space on Home, Habits, and Copilot
- **Files:** Modify `app/shared/src/commonMain/kotlin/org/organiza/ui/Root.kt`, `HomeScreen.kt`, `HabitsScreen.kt`, `CopilotScreen.kt`, Test `Wave1UiTest.kt`
- **Steps:**
  - [ ] Write failing desktop UI tests (`1440x900`) asserting Copilot puts `About me` beside the chat column, and Home & Habits balance their columns.
  - [ ] Switch `HomeScreen` and `HabitsScreen` from static `Columns` to `Balanced`.
  - [ ] Add `Route.COPILOT` to `fullWidth` in `Root.kt` and give `CopilotScreen` a balanced two-column desktop layout (chat + composer left `weight(1.4f)`, `About me` + `Try` right `weight(1f)`) while keeping mobile single-column intact.
  - [ ] Run `:app:desktop:test`.

### Task 3: Rename "API configuration" -> "AI configuration" & show key settings directly under toggle
- **Files:** Modify `app/shared/src/commonMain/kotlin/org/organiza/feature/profile/ProfileScreen.kt`, `app/shared/src/commonMain/kotlin/org/organiza/feature/ai/CopilotPanel.kt`, Test `Wave1UiTest.kt`
- **Steps:**
  - [ ] Write failing UI test asserting `"AI configuration"` exists and toggling it renders key fields directly above `"Account"`, not below it.
  - [ ] Extract `AiKeyFields` from `AiKeyPanel` and render it inline inside the settings panel immediately below the `"AI configuration"` switch when expanded.
  - [ ] Run `:app:desktop:test`.

### Task 4: Enter key submits password + full-screen sign-in loading & error overlay
- **Files:** Modify `Components.kt`, `UiSnapshot.kt`, `Actions.kt`, `CoreActions.kt`, `SyncController.kt`, `AccountPanel.kt`, `Root.kt`, Test `Wave1UiTest.kt`
- **Steps:**
  - [ ] Write failing tests for: Enter in password field triggers `signIn`, `AccountView.authOverlay` Loading renders full-screen overlay, Error renders full-screen overlay with `"Try again"` calling `dismissAuthOverlay()`.
  - [ ] Add optional `keyboardType`, `imeAction`, `onSubmit` to `Field` (supporting IME + Desktop `Key.Enter`/`Key.NumPadEnter`).
  - [ ] Add `AuthOverlay` to `UiSnapshot.kt`, `dismissAuthOverlay()` to `Actions`/`CoreActions`, wire `SyncController` to populate Loading/Error overlay, and render `AuthStatusScreen` full-screen in `OrganizaRoot`.
  - [ ] Run `:app:desktop:test`.

### Task 5: Bigger Android notification bar icon
- **Files:** Create `app/android/src/main/res/drawable/ic_notification.xml`, Modify `app/android/src/main/kotlin/org/organiza/android/feature/habits/Reminders.kt`, `app/android/src/androidTest/kotlin/org/organiza/android/RemindersTest.kt`
- **Steps:**
  - [ ] Create `ic_notification.xml` (`24dp` viewport, open-circle + dot filling `2..22` without adaptive safe-zone shrink).
  - [ ] Switch `Reminders.notification()` from `R.drawable.ic_launcher_monochrome` to `R.drawable.ic_notification`.
  - [ ] Add assertion in `RemindersTest` verifying small icon resource is `R.drawable.ic_notification`.
  - [ ] Run `./gradlew test` and `:app:android:compileDebugKotlin :app:android:compileDebugAndroidTestKotlin`.
