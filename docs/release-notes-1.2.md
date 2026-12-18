Organiza 1.2 makes cross-device sync automatic, expands AI to nine BYOK providers, adds daily short-video limits and an hourly usage trend graph, upgrades habits & widgets, and makes Linux tracking Wayland-first across desktop environments.

## New

- **Automatic end-to-end encrypted sync.** Signing into the same account on your phone and computer now links your devices automatically with an account-derived E2EE key — no more copying and pasting a device code between devices ([ADR-0044](https://github.com/organiza-project/organiza/blob/main/ADR.md)).
- **Edit & remove habits, dailies and to-dos.** Adjust titles, schedules, reminders, or delete any habit, daily, or to-do directly from Home or Habits.
- **Daily reminders.** Dailies now support scheduled coaching reminders alongside habits.
- **Full interactive Android home widget.** Check off habits, dailies, and to-dos right from your Android home screen, with your level and HP summary at the top.
- **Facebook Reels blocking & daily short-video limits.** Block Facebook Reels in addition to Instagram Reels and YouTube Shorts, or set a daily minute budget for each feed instead of a hard full block ([ADR-0045](https://github.com/organiza-project/organiza/blob/main/ADR.md)).
- **Intra-day usage trend graph.** Screen time metrics now show a `00:00`–`24:00` cumulative trend graph so you can see when your screen time climbed during the day.
- **Nine free & paid BYOK AI providers.** Choose from Groq, Google Gemini, OpenRouter, Cerebras, Mistral, OpenAI, Anthropic Claude, DeepSeek, or Together AI under **Profile** > **AI configuration** ([ADR-0046](https://github.com/organiza-project/organiza/blob/main/ADR.md)).
- **Wayland-first Linux multi-DE tracking.** Auto-detects GNOME 45–50 (Ubuntu 26.04 ready), KDE Plasma Wayland, Hyprland, Sway, Niri, and X11, and adds a side roadmap for cross-distro AppImage, `.deb`, and `.rpm` packages (`docs/LINUX_PACKAGING_PLAN.md`).

## Changed & Fixed

- **No more random Linux sign-outs.** Transient keyring hiccups or network blips no longer discard your session; only permanent token rejections sign you out.
- **RPG sync & fainting rules.** Cross-device RPG sync now keeps the higher device's HP and XP (never overwriting down to the lower device), and reaching `0` HP resets your hero back to Level 1.
- **Focused Lockout.** Lockout now guards only rule-weakening settings (unblocking an app/site or loosening/removing a usage limit), instead of blocking calendar changes, session stops, or unlinking.
- **Clearer sign-in feedback & Enter-to-submit.** Full-screen loading and error screens clearly explain wrong email/password or network failures, and pressing Enter after typing your password submits sign-in.
- **AI configuration placement.** Renamed **API configuration** to **AI configuration** and moved provider & key controls directly underneath the toggle.
- **Dark/light switch contrast.** Toggle switches now clearly turn white when enabled in dark mode instead of looking white in both states.
- **Balanced desktop layouts.** Fixed empty whitespace on Desktop Home, Habits, and Copilot screens.
- **Bigger Android notification bar icon.** Replaced the scaled adaptive icon with a dedicated full-bleed monochrome `24dp` status bar vector.

## Install

| Platform | File |
|----------|------|
| Android 8.0 and later | `organiza-release.apk` |
| Debian, Ubuntu and derivatives | `organiza_1.2.0-1_amd64.deb` |
| Windows 10 and 11 | `Organiza-1.2.0.msi` *(built by Windows CI)* |

**Android: turn off Play Protect before you install.** Organiza uses accessibility to see which app is open, and Play Protect blocks that for apps installed from a file.

1. In the Play Store, tap your picture, then **Play Protect**, the gear, and turn off **Scan apps with Play Protect**.
2. Open the downloaded `organiza-release.apk` and tap **Install**. It updates 1.1 in place and keeps your data.
3. Open Organiza. It walks you through the permissions. Then you can turn Play Protect back on.

Other ways, and why, are in [TROUBLESHOOTING.md](https://github.com/organiza-project/organiza/blob/main/TROUBLESHOOTING.md#android). With [Obtainium](https://github.com/ImranR98/Obtainium), updates arrive on their own.

**Windows:** the installer is not code-signed yet. If SmartScreen warns, choose **More info**, then **Run anyway**.

APK signing certificate SHA-256: `0643f62e997da16253d011ea9766ae87577f2c579c878b2ee9c43177f3c7b9f7`

Checksums are in `SHA256SUMS`.
