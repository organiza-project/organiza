# Wave 5: Multi-Vendor BYOK AI, Linux Wayland/Multi-DE Compatibility & Packaging Side Plan

**Goal:** Support 9 free & paid BYOK AI vendors (Groq, Google Gemini, OpenRouter, Cerebras, Mistral, OpenAI, Anthropic Claude, DeepSeek, Together AI), upgrade Linux desktop tracking for Ubuntu 26.04 / GNOME 50 + KDE Plasma Wayland + Niri + multi-DE auto-detection, and author the standalone Linux AppImage / `.deb` / `.rpm` packaging plan.

**Architecture:** `AiVendor` enum defines endpoints, auth scheme, models, and voice support; `GroqClient` generalizes cleanly across OpenAI-compatible and Anthropic Messages APIs with zero breaking changes. `FocusSource.forSession` expands multi-DE Wayland detection (`GnomeFocus` with GNOME 50 support, `HyprlandFocus`, `SwayFocus`, `NiriFocus`, `KdeWaylandFocus`, `X11Focus`).

**Tech Stack:** Kotlin/JVM (`core/ai`, `core/storage`), Compose Multiplatform (`app/shared`), Linux desktop (`app/desktop`).

---

### Task 1: Multi-vendor BYOK AI in `core/ai`
- **Files:** Create `core/ai/src/main/kotlin/org/organiza/ai/AiVendor.kt`, `core/ai/src/test/kotlin/org/organiza/ai/AiVendorClientTest.kt`; Modify `core/ai/src/main/kotlin/org/organiza/ai/Groq.kt`
- **Steps:**
  - [ ] Add `AiVendor` enum covering free & paid providers (Groq, Gemini, OpenRouter, Cerebras, Mistral, OpenAI, Anthropic, DeepSeek, Together) with models, endpoints, tier labels, console URLs, and voice capability.
  - [ ] Extend `GroqEndpoint` & `GroqClient` to handle OpenAI-compatible vendors, Anthropic Messages API, optional JSON code-fence stripping, and `AiFailure.VOICE_UNSUPPORTED`.
  - [ ] Add `AiVendorClientTest` verifying all 9 vendors end-to-end and run `:core:ai:test`.

### Task 2: Wire vendor selection in Storage, Core & AI Configuration UI
- **Files:** Modify `core/storage/src/main/kotlin/org/organiza/storage/LimitStores.kt`, `app/shared/src/commonMain/kotlin/org/organiza/ui/UiSnapshot.kt`, `Actions.kt`, `CoreActions.kt`, `OrganizaCore.kt`, `ChatController.kt`, `ScheduleController.kt`, `NotesController.kt`, `CopilotPanel.kt`, `ProfileScreen.kt`
- **Steps:**
  - [ ] Add `Setting.AI_VENDOR`, `UiSnapshot.aiVendor`, `Actions.setAiVendor`, and `OrganizaCore.aiClient(chat)`.
  - [ ] Render vendor picker directly inside `AiKeyFields` (inline under `"AI configuration"` in Profile and in Onboarding).

### Task 3: Linux Ubuntu 26.04 (GNOME 50) + Multi-DE Wayland tracking
- **Files:** Modify `app/desktop/src/main/resources/gnome-extension/metadata.json`, `app/desktop/src/main/kotlin/org/organiza/desktop/FocusSources.kt`, `app/desktop/src/main/kotlin/org/organiza/desktop/Freezer.kt`, `app/desktop/src/test/kotlin/org/organiza/desktop/FocusSourcesTest.kt`
- **Steps:**
  - [ ] Add `"50"` to GNOME extension `metadata.json`.
  - [ ] Add `KdeWaylandFocus` and `NiriFocus`, improve `FocusSource.forSession` DE auto-detection, and protect modern Wayland compositors in `Freezer.SESSION`.
  - [ ] Add tests in `FocusSourcesTest` covering GNOME 50, KDE Wayland, Niri, Ubuntu Wayland, and X11 fallback.

### Task 4: Standalone Linux Packaging Plan (`AppImage`, `.deb`, `.rpm`) + ADR-0046
- **Files:** Create `docs/LINUX_PACKAGING_PLAN.md`; Modify `ADR.md`
- **Steps:**
  - [ ] Document the complete AppImage, `.deb`, and `.rpm` build, runtime dependency, Wayland/XWayland, and CI release plan (plan-only, not built right now).
  - [ ] Run full `./gradlew test :app:android:compileDebugKotlin :app:android:compileDebugAndroidTestKotlin`.
