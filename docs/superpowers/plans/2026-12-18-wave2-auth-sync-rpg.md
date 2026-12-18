# Wave 2: Auth Stability, Automatic E2EE Sync & RPG Rules Implementation Plan

**Goal:** Eliminate unexpected Linux desktop sign-outs, make cross-device E2EE sync start automatically on sign-in without manual code copy/paste, ensure RPG sync converges to the higher device's HP & XP, and restart at Level 1 when HP hits 0.

**Architecture:** Fix `Keyring` error propagation + `SupabaseAuth` lazy reload / dirty-persist / targeted token rejection; add PBKDF2-based `DeviceLink.fromAccount()` auto-linking on sign-in (preserving ADR-0028 E2EE wire format); add sealed `Sealed.Hero` state exchange with non-echoing `local_sync:` catch-up events in `SyncStore`/`RpgController`; reset XP to 0 in `Rpg.faint()`.

**Tech Stack:** Kotlin/JVM (`core/sync`, `core/storage`, `core/presentation`), Compose Multiplatform (`app/shared`), Linux desktop (`app/desktop`).

---

### Task 1: Fix Linux random sign-outs
- **Files:** Modify `app/desktop/src/main/kotlin/org/organiza/desktop/DesktopStorage.kt`, `core/sync/src/main/kotlin/org/organiza/sync/Auth.kt`, `core/sync/src/test/kotlin/org/organiza/sync/SupabaseAuthTest.kt`
- **Steps:**
  - [ ] Add failing tests in `SupabaseAuthTest` for: locked vault retrying on later calls, transient `vault.put` failure preserving rotated refresh token, and generic 401/403 without invalid-grant code keeping session.
  - [ ] Make `Keyring.get()` throw `StorageUnavailable` on helper failure/timeout instead of returning `null`.
  - [ ] Update `SupabaseAuth` with `ensureLoaded()`, `dirty` persist retry, and `isPermanentTokenRejection()`.
  - [ ] Run `:core:sync:test :app:desktop:test`.

### Task 2: Automatic E2EE sync on sign-in (no code paste required)
- **Files:** Modify `core/sync/src/main/kotlin/org/organiza/sync/DeviceUsage.kt`, `app/shared/src/commonMain/kotlin/org/organiza/feature/sync/DevicesController.kt`, `SyncController.kt`, `AccountPanel.kt`, `core/sync/src/test/kotlin/org/organiza/sync/DeviceUsageTest.kt`, `app/desktop/src/test/kotlin/org/organiza/desktop/DeviceSyncTest.kt`
- **Steps:**
  - [ ] Add tests for `DeviceLink.fromAccount()` determinism/isolation and two-device auto-link sync without copying a code.
  - [ ] Implement `DeviceLink.fromAccount(email, password, backendUrl)` using PBKDF2-HMAC-SHA256.
  - [ ] Wire `DevicesController.autoLink()` from `SyncController.signIn`/`signUp` on `SIGNED_IN`, and update `DevicesBlock` copy with manual code tucked under an optional toggle.
  - [ ] Run `:core:sync:test :app:desktop:test`.

### Task 3: RPG Level-1 faint restart & higher-device HP/XP sync
- **Files:** Modify `core/presentation/src/main/kotlin/org/organiza/presentation/Rpg.kt`, `core/presentation/src/test/kotlin/org/organiza/presentation/RpgTest.kt`, `core/storage/src/main/kotlin/org/organiza/storage/SyncStore.kt`, `core/sync/src/main/kotlin/org/organiza/sync/DeviceUsage.kt`, `app/shared/src/commonMain/kotlin/org/organiza/feature/rpg/RpgController.kt`, `app/shared/src/commonMain/kotlin/org/organiza/feature/sync/DevicesController.kt`, `app/shared/src/commonMain/kotlin/org/organiza/app/OrganizaCore.kt`, `app/desktop/src/test/kotlin/org/organiza/desktop/DeviceSyncTest.kt`
- **Steps:**
  - [ ] Update `RpgTest` and add two-device RPG higher-HP/XP merge test in `DeviceSyncTest`.
  - [ ] Change `Rpg.faint()` to reset to Level 1 (`0 XP`) and update faint message.
  - [ ] Add `Sealed.Hero` in `DeviceUsage`, skip `local_sync:` UIDs in `SyncStore`, and merge higher peer XP/HP in `RpgController` & `DevicesController`.
  - [ ] Log `ADR-0044` in `ADR.md` and run `./gradlew test`.
