<p align="center">
  <img src="docs/brand/icon.svg" width="96" alt="Organiza">
</p>

<h1 align="center">Organiza</h1>

<p align="center">
  <strong>Focus that stays on your devices.</strong><br>
  Open-source app blocking with a mindful pause, on Android, Linux and Windows, with your own database and your own AI key.
</p>

<p align="center">
  <a href="https://github.com/organiza-project/organiza/actions/workflows/ci.yml"><img src="https://github.com/organiza-project/organiza/actions/workflows/ci.yml/badge.svg" alt="CI"></a>
  <a href="LICENSE"><img src="https://img.shields.io/badge/license-MIT-0a0a0a" alt="MIT licence"></a>
  <a href="https://github.com/organiza-project/organiza/releases"><img src="https://img.shields.io/badge/version-1.2.1-1d5fbf" alt="Version 1.2.1"></a>
  <img src="https://img.shields.io/badge/platforms-Android%20%C2%B7%20Linux%20%C2%B7%20Windows-5f6368" alt="Android, Linux and Windows">
</p>

---

## The problem

Screen-time apps like StayFree or Freedom are built around their own cloud. To count and block
what you do, they collect it: which apps you open, which sites you visit, for how long, and they
keep it in an account on their servers, under terms you do not control. The blocking itself is a
wall: a screen that says no until you find the toggle that says yes.

## What Organiza does instead

| | A typical screen-time app | Organiza |
|---|---|---|
| **Where your usage lives** | Their servers, under their account | An encrypted database on your device (SQLCipher, AES-256), keyed by the system keystore |
| **What leaves the device** | Usage, sites, habits, for their analytics | Nothing by default. Opt-in: sealed minutes per app and habits, readable only by your own devices |
| **How a block feels** | A wall, or a button that skips it | The Stoic Pause: a breath, a reason, a phrase typed word by word, then a time limit you choose |
| **Enforcement** | Often an overlay that is easy to dismiss | OS-level: the Android accessibility service and a local DNS filter; on the desktop the blocked app is frozen behind a full-screen pause |
| **AI** | Their model, your data | Bring your own key (Groq, Gemini, OpenRouter, Cerebras, Mistral, OpenAI, Claude, DeepSeek, Together); prompts are scrubbed on the device first |
| **Backend** | Theirs, required | None, the hosted one, or your own in five minutes with Docker |
| **Source** | Closed | MIT, every line |

### Why local-first matters

What you open, when, and for how long is one of the most revealing records a person makes: it
shows your sleep, your worries, your work and who you talk to. A focus app needs that record to do
its job, which is exactly why it should never leave your hands. If the data is never collected
anywhere, it cannot be sold, leaked, subpoenaed from a vendor or used to train someone's model.

### How telemetry is kept out

- **No collector to switch off.** No analytics, crash-reporting or ad SDK is in any module or
  build type; the dependency list is in [`gradle/libs.versions.toml`](gradle/libs.versions.toml).
- **Logs stay on the device** and never contain URLs, window titles or which apps you use.
- **Only sealed reports sync.** Usage and habits leave a device only as sealed, padded messages that
  your own linked devices can open, and tests check the backend sees no app names or habit titles
  ([ADR-0028](ADR.md), [ADR-0042](ADR.md)).
- **AI sees no names.** Prompts pass an on-device sanitizer, use your own key, and describe the
  hours you get distracted rather than the apps.
- **No account by default.** Every feature but sharing usage between devices and the AI copilot works
  offline, with no sign-up.

Organiza never claims to be unbypassable: safe mode, revoking a permission or uninstalling all
work, and losing a permission during a session is recorded. The point is friction you chose, set
when your mind was clear ([ADR-0005](ADR.md), [ADR-0016](ADR.md)).

## Features

<p align="center">
  <img src="docs/screenshots/06-pause-breathing.png" width="180" alt="The pause: a breathing circle">
  <img src="docs/screenshots/08-pause-typing.png" width="180" alt="The pause: typing a phrase word by word">
  <img src="docs/screenshots/10-home.png" width="180" alt="Home: the daily goal and today's session">
  <img src="docs/screenshots/12-habits.png" width="180" alt="Habits with thirty day streaks">
</p>

- **The Stoic Pause.** A blocked app gets a breathing pause, a question about what you need it
  for, and one of the app's own phrases to type. Each override on the same day makes the next
  pause longer. Every choice is logged on the device, so you can see when and why focus broke.
- **Focus sessions** block apps, websites and short video feeds (Instagram Reels, YouTube Shorts,
  Facebook Reels — full block or daily minute budget), started by hand or from calendar
  events tagged `#focus` or `#deepwork`. Strict sessions ask for longer phrases.
- **Daily limits** lock an app for the rest of the day once its time is used, with or without a
  session. Limits can count all your devices: a two hour limit on Discord is two hours across your
  phone, laptop and PC ([ADR-0028](ADR.md)).
- **Habits as a role-playing game.** Habits, dailies and to-dos can be edited or removed any time,
  earn experience, keep streaks, and send coaching reminders for both habits and dailies. An
  interactive Android home widget lets you check off habits, dailies and to-dos straight from your
  home screen ([ADR-0043](ADR.md)).
- **Habit pauses.** Optional, and off unless you choose it: while a habit is still open, the phone
  pauses at its reminder and twice a day at random until you tick one off, put it off, or skip it
  after ten seconds ([ADR-0043](ADR.md)).
- **Every device in step.** Signing in with the same account automatically links your devices with
  end-to-end encryption — no manual code copy/paste needed. Habits, dailies, to-dos, usage and the
  higher device's level/HP stay in sync ([ADR-0042](ADR.md), [ADR-0044](ADR.md)).
- **Notes.** A journal and reminders, typed or dictated, by day and subject. The AI reads a note
  only when you ask it to organize that one note ([ADR-0030](ADR.md)).
- **Screen time report.** Where your time went over a day, a week, a month or any range — including
  an intra-day `00:00`–`24:00` usage trend graph — by category and app, from all your devices on any
  one of them ([ADR-0031](ADR.md), [ADR-0045](ADR.md)).
- **Lockout.** Optional, and off unless you choose it: guards weakening your rules (unblocking an
  app/site or loosening/removing a usage limit) by asking you to type a short essay letter by
  letter, no pasting ([ADR-0032](ADR.md), [ADR-0045](ADR.md)).
- **AI copilot on your key.** A guide to organizing your life and reaching your goals, tailored by an
  About me you write. Works with nine free and paid BYOK providers (Groq, Google Gemini, OpenRouter,
  Cerebras, Mistral, OpenAI, Anthropic Claude, DeepSeek, Together AI) to suggest weekly focus blocks
  and habit tips, and turns a timetable photo or spoken command into sessions. Your hardest hours
  are worked out on the device, with or without it ([ADR-0017](ADR.md), [ADR-0046](ADR.md)).

## Platform support

| | Android | Linux | Windows |
|---|:---:|:---:|:---:|
| App blocking with the Stoic Pause | ✓ | ✓ | ✓ |
| Usage tracking and daily limits | ✓ | ✓ <sup>1</sup> | ✓ |
| Limits across devices, end-to-end encrypted | ✓ | ✓ | ✓ |
| Focus sessions, calendar import | ✓ | ✓ | ✓ |
| Habits, quests and RPG progress | ✓ | ✓ | ✓ |
| Habits synced between devices, end-to-end encrypted | ✓ | ✓ | ✓ |
| Habit pauses | ✓ | ✓ | ✓ |
| Notes with reminders | ✓ | ✓ | ✓ |
| Screen time by range and category, all devices | ✓ | ✓ | ✓ |
| Lockout for loosening rules | ✓ | ✓ | ✓ |
| AI copilot (9 BYOK providers) | ✓ | ✓ | ✓ |
| Voice commands | ✓ | ✓ | ✓ |
| Website blocking | ✓ <sup>2</sup> | | |
| Reels & Shorts blocking and daily limits | ✓ | | |
| Uninstall protection | ✓ | | |
| Tray, start at login | | ✓ | ✓ |

<sup>1</sup> Auto-detects Wayland and X11 sessions across GNOME 45–50 (Ubuntu 26.04 ready), KDE Plasma
Wayland, Hyprland, Sway, Niri and X11.
<sup>2</sup> A local DNS filter on the phone; no traffic leaves through it. The desktop needs a
privileged helper for this, which is not built yet.

Windows support is new in 1.0 ([ADR-0027](ADR.md)). Its Windows-only code runs in a Windows CI job;
reports from real machines are welcome.

## Install

Every installer is on the [releases page](https://github.com/organiza-project/organiza/releases).
No account is needed; everything works offline.

### Android (`.apk`)

Android 8.0 or later. Download `organiza-release.apk` on the phone and open it, or install over USB:

```bash
adb install -r organiza-release.apk
```

Android 13 and later restrict accessibility for apps from outside a store. If **App blocking**
cannot be turned on: **Settings** > **Apps** > **Organiza** > the menu in the corner > **Allow
restricted settings**. Onboarding walks you through the rest. Install errors and what they mean
are in [`TROUBLESHOOTING.md`](TROUBLESHOOTING.md), with what to do when Play Protect blocks the
install.

### Linux (`.deb`, `.rpm`, or portable `.AppImage`)

GNOME (45–50, Wayland or X11), KDE Plasma Wayland, Hyprland, Sway, Niri, or X11.

```bash
# Ubuntu, Debian, Linux Mint, Pop!_OS
sudo apt install ./organiza_1.2.1-1_amd64.deb

# Fedora, RHEL, openSUSE
sudo dnf install ./organiza-1.2.1-1.x86_64.rpm

# Any Linux distribution (portable AppImage)
chmod +x Organiza-1.2.1-x86_64.AppImage && ./Organiza-1.2.1-x86_64.AppImage
```

Open Organiza from the app grid and allow usage tracking. On GNOME this installs a small shell
extension, which starts after you log out and back in once. The tray icon on GNOME needs the
AppIndicator extension, which Ubuntu includes. See [`docs/LINUX_PACKAGING_PLAN.md`](docs/LINUX_PACKAGING_PLAN.md)
for packaging details.

### Windows (`.msi`)

Windows 11. Run `Organiza-1.2.1.msi`; it installs for your user only, so no administrator is
needed. The installer is not code-signed yet, so SmartScreen may ask: choose **More info** >
**Run anyway**. Allow usage tracking and, if you like, starting at sign-in.

### From source

```bash
git clone https://github.com/organiza-project/organiza.git
cd organiza
./gradlew :app:desktop:run                 # the desktop app on Linux or Windows
./gradlew :app:android:assembleDebug       # an Android debug APK
```

## Bring your own key, bring your own database

**AI (BYOK).** Choose from nine free and paid providers under **Profile** > **AI configuration**
(Groq, Google Gemini, OpenRouter, Cerebras, Mistral, OpenAI, Anthropic Claude, DeepSeek, or Together
AI). Your key is stored in the platform keystore (Android Keystore, the Linux login keyring, or DPAPI
on Windows), never in plain text or a log. Every prompt passes an on-device sanitizer that replaces
links, email addresses, phone numbers and any names you mark as private before it is sent, and the
copilot works from the hours you get distracted, never from which apps ([ADR-0009](ADR.md),
[ADR-0017](ADR.md), [ADR-0046](ADR.md)).

**Database (BYODB).** A backend is optional. It adds an account so your devices can share usage
and limits, and it only ever holds accounts and padded ciphertext. Choose under **Profile** >
**Account and sync**:

- **This device only.** Nothing leaves the device.
- **Organiza hosted.** Builds made with a hosted project baked in offer it.
- **My own Supabase.** Enter a project URL and its anon key. Run one on supabase.com with
  [`docs/supabase-setup.md`](docs/supabase-setup.md), or on your own machine in about five minutes
  with Docker or Portainer: [`docs/SELF_HOSTING.md`](docs/SELF_HOSTING.md).

Hosted and self-hosted are the same Supabase API at a different address; the app does not treat
them differently ([ADR-0015](ADR.md)).

## How it works

Organiza is Kotlin Multiplatform with Compose Multiplatform: every screen and the whole app core
are shared, and each platform adds a thin layer that talks to its OS ([ADR-0023](ADR.md),
[ADR-0025](ADR.md)).

```
core/        Plain Kotlin, tested on the JVM: block engine, friction, scheduler, storage,
             calendar, AI sanitizer and client, voice, relay crypto, sync, screen models
app/shared   Compose UI and the app core (OrganizaCore), shared by every platform
app/android  Accessibility service, local DNS filter, device admin, Keystore, SQLCipher
app/desktop  Focus sources (GNOME, Hyprland, Sway, X11, Windows), the process freezer,
             tray, autostart, keyring or DPAPI, encrypted SQLite
supabase/    The backend schema, and a Docker stack to self-host it
site/        The landing page
```

| On Android | On the desktop |
|---|---|
| The accessibility service sees which app is open, reads browser address bars and draws the pause | A focus source reports the app in front: a GNOME Shell extension, Hyprland or Sway IPC, X11 properties, or `User32` on Windows |
| A local VPN answers no DNS for blocked sites | The pause is a full-screen window; the blocked app is stopped (SIGSTOP, or `NtSuspendProcess` on Windows) and continued when you choose, with its work kept |
| SQLCipher, keyed by Android Keystore | Encrypted SQLite, keyed by the login keyring or DPAPI |

Every decision and its reasons are in [`ADR.md`](ADR.md).

## Contributing

Contributions are welcome. Read [`CONTRIBUTING.md`](CONTRIBUTING.md) for the layout and the
ground rules; in short:

1. **Set up.** JDK 17 (a full JDK, not a JRE) and the Android SDK, platform 36.
2. **Build and test.**
   ```bash
   ./gradlew test                                     # every JVM test; CI runs this with assembleDebug
   ./gradlew :core:enforcement:test --tests '*BlockEngineTest*'
   ./gradlew :app:android:connectedDebugAndroidTest   # Compose UI tests, on an emulator
   scripts/verify-android.sh                          # end-to-end enforcement checks, on an emulator
   ```
3. **Write the test first.** Watch it fail, then make it pass. Core tests use the hand-written fakes
   in `core/testing`, never mocks.
4. **Record decisions.** A new module, dependency, data model, crypto primitive or sync protocol
   gets an ADR in `ADR.md` in the same pull request.
5. **Keep privacy intact.** No analytics, crash reporting or ad SDKs; logs never contain URLs,
   window titles or app usage; keys stay in the platform keystore ([`.claude/rules`](.claude/rules)).
6. **Open a pull request** against `main` with Conventional Commit messages
   (`feat(enforcement): ...`, `fix(sync): ...`). CI must be green.

## Documentation

- [`ADR.md`](ADR.md): every architectural decision and its reasons
- [`CONTRIBUTING.md`](CONTRIBUTING.md): building, testing and proposing changes
- [`docs/SELF_HOSTING.md`](docs/SELF_HOSTING.md): your own backend with Docker or Portainer
- [`docs/supabase-setup.md`](docs/supabase-setup.md): the backend schema, authentication settings and keys
- [`docs/schema.md`](docs/schema.md): the local database
- [`docs/LINUX_PACKAGING_PLAN.md`](docs/LINUX_PACKAGING_PLAN.md): roadmap for AppImage, `.deb` and `.rpm` packaging
- [`TROUBLESHOOTING.md`](TROUBLESHOOTING.md): Play Protect, restricted settings, install errors, tracking and self-hosting problems
- [`docs/install.md`](docs/install.md): installing an APK over USB
- [`docs/screenshots`](docs/screenshots): every screen

## License

[MIT](LICENSE). Geist is bundled under the SIL Open Font License ([`docs/licenses`](docs/licenses)).
