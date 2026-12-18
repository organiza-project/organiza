# Wave 3: Edit/Remove Habits, Dailies & To-dos, Daily Reminders & Full Interactive Widget

**Goal:** Let users edit and remove habits, dailies, and to-dos from the UI; add optional reminders for dailies; and expand the Android home screen widget to show and check off habits, dailies, and to-dos like Organiza's Home screen.

**Architecture:** Schema v16 adds `rpg_task.reminder_minute` (synced via `SyncStore`). `HabitStore` gains `rename`; `RpgStore` gains `updateTask` and `dailyReminders`. `NewHabitScreen` supports pre-filled edit + remove; `QuestsPanel` gets inline edit + daily reminder time picker. `HomeWidget` carries habits, dailies, and open to-dos, rendered by an expanded 8-row interactive `TodayWidget`.

**Tech Stack:** SQLite/SQLCipher (`core/storage`), Kotlin/JVM (`core/presentation`), Compose Multiplatform (`app/shared`), Android `RemoteViews` (`app/android`).

---

### Task 1: Schema v16 (`rpg_task.reminder_minute`) + Store methods
- **Files:** Create `core/storage/src/main/resources/org/organiza/storage/schema/v16.sql`, `core/storage/src/test/kotlin/org/organiza/storage/SchemaV16Test.kt`; Modify `Migrations.kt`, `HabitStore.kt`, `RpgStore.kt`, `SyncStore.kt`, `docs/schema.md`
- **Steps:**
  - [ ] Write `SchemaV16Test` verifying upgrade from v15 to v16, `HabitStore.rename`, `RpgStore.updateTask`, and `RpgStore.dailyReminders`.
  - [ ] Add `v16.sql`, bump `Migrations.LATEST = 16`, add `reminder_minute` to `SyncStore`'s `rpg_task` table.
  - [ ] Run `:core:storage:test`.

### Task 2: Daily reminders + Full `HomeWidget` presentation model
- **Files:** Modify `core/presentation/src/main/kotlin/org/organiza/presentation/HomeWidget.kt`, `core/presentation/src/test/kotlin/org/organiza/presentation/HomeWidgetTest.kt` (or existing widget test)
- **Steps:**
  - [ ] Add `WidgetItemKind`, `WidgetTask`, `HomeWidget.dailies`, `HomeWidget.todos`, `HomeWidget.heroLine`, and `ReminderText.DAILY`.
  - [ ] Update `ReminderText.of()` so daily reminders fire when open, stay quiet when done, and evening check-in accounts for open dailies too.
  - [ ] Run `:core:presentation:test`.

### Task 3: Edit/remove habits, dailies & to-dos in Core + UI
- **Files:** Modify `OrganizaCore.kt`, `CoreActions.kt`, `Actions.kt`, `UiSnapshot.kt`, `Root.kt`, `NewHabitScreen.kt`, `HomeScreen.kt`, `HabitsScreen.kt`, `RpgController.kt`, `QuestsPanel.kt`
- **Steps:**
  - [ ] Wire `updateHabit`, `removeHabit`, `updateQuest`, `addQuest(..., reminderMinute)`, and `habitPlans` in snapshot.
  - [ ] Wire `rescheduleReminders()` to include `active.rpg.dailyReminders()` and evening check-in when dailies exist.
  - [ ] Update `NewHabitScreen` to edit/remove existing habits; add `"Edit"` button on `HomeScreen` and `HabitsScreen` habit rows; add inline `"Edit"` + daily reminder picker to `QuestsPanel`.
  - [ ] Write desktop UI tests in `Wave3UiTest.kt` and run `:app:desktop:test`.

### Task 4: Full interactive Android widget (`TodayWidget`) + daily reminder Done action
- **Files:** Modify `app/android/src/main/res/layout/widget_today.xml`, `app/android/src/main/res/xml/widget_today_info.xml`, `app/android/src/main/kotlin/org/organiza/android/feature/widgets/HomeWidgets.kt`, `app/android/src/main/kotlin/org/organiza/android/feature/habits/Reminders.kt`, `app/android/src/androidTest/kotlin/org/organiza/android/HomeWidgetsTest.kt`
- **Steps:**
  - [ ] Expand `widget_today.xml` to 8 interactive checkable rows (`row0..row7`) with kind subtitle + check toggle covering Habits, Dailies, and To-dos, plus Hero summary in header.
  - [ ] Route widget check clicks by `KIND` (`HABIT`/`DAILY`/`TODO`) and daily reminder `"Done"` clicks to `core.game.daily(...)`.
  - [ ] Update `HomeWidgetsTest` and verify `./gradlew test :app:android:compileDebugKotlin :app:android:compileDebugAndroidTestKotlin`.
