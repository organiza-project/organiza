Organiza 1.2.1 fixes Facebook Reels detection, redesigns Distraction Blocker & daily limit controls into clean expandable rows, fixes Weekly Review and Copilot reliability, adds voice dictation progress feedback, switches all time pickers to AM/PM, smooths Android scrolling, and adds native Linux `.rpm` and portable `.AppImage` builds alongside `.deb`.

## Fixed & Improved

- **Reliable Facebook Reels blocking & daily limits.** Detects Facebook Reels across `com.facebook.katana` and `com.facebook.lite` using activity class names, view IDs, and privacy-safe on-device visible-node markers (BFS walk) without false-triggering on the normal Feed. Ignores transient SystemUI/keyboard events during active feed timing and keeps all-day short-video blocks active outside focus sessions.
- **Expandable Distraction Blocker & daily limit UX.** Tap **Instagram Reels**, **YouTube Shorts**, **Facebook Reels**, or any app in **Your apps** to expand its controls. Turning on **Daily usage limit** opens presets (`15m`, `30m`, `1h`, `2h`) plus a custom minutes input, then collapses cleanly back into an active toggle once set. Turning the toggle off clears the limit and re-prompts when turned back on. When **Lockout** is enabled, removing or changing any active limit requires the essay.
- **Clearer daily reminders (Habits only).** Removed the confusing daily reminder switch from the **Home** tab and clarified its wording on **Habits** (`Remind me for this daily` / `Sends a notification at the chosen time if you haven't checked it off yet`).
- **AM/PM time pickers everywhere.** Habit, daily, note, and calendar time pickers now always show 12-hour `hh:mm` with an **AM / PM** toggle next to them instead of 24-hour military time.
- **Cleaner Calendar reminder options.** Replaced the cramped 4-button row in **Add to this day** with a spacious 2×2 grid (`No reminder`, `At start`, `10 min before`, `1 hour before`).
- **Copilot fixes, Organiza-aware coaching & voice dictation loading UI.**
  - Fixed a SQLite cross-thread read in Copilot chat and added resilient JSON extraction across all 9 BYOK AI vendors (including OpenRouter free models).
  - Enriched Copilot's privacy-safe Organiza context (categories, peak hour, active limits, short-video rules, overrides, dailies, to-dos, Level/HP) and instructed it to always guide you using Organiza's own built-in tools rather than OS or third-party screen timers.
  - Added explicit listening + transcribing loading UI in **Copilot** and **Habits** voice commands so you can clearly see when dictation is in progress and wait for it to finish.
- **Working inline Weekly Review.** Weekly Review now shows a loading indicator and renders your summary, numbered suggestions, or errors directly inside the **Weekly review** card on **Habits** instead of disappearing after 6 seconds at the top of the screen.
- **Smoother Android scrolling.** Isolated the floating Copilot button's scroll observer so crossing the bottom threshold no longer recomposes the entire page mid-fling, cleaned up the scroll modifier hierarchy, and skipped no-op background snapshot refreshes.

## New Linux Packages

- **Fedora / RHEL / openSUSE (`.rpm`):** `organiza-1.2.1-1.x86_64.rpm`
- **Portable Linux (`.AppImage`):** `Organiza-1.2.1-x86_64.AppImage` (with AppImage-safe `ORGANIZA_LAUNCHER` autostart & shortcut support)
- **Debian / Ubuntu (`.deb`):** `organiza_1.2.1-1_amd64.deb` (updated recommended/suggested keyring & DE packages)

## Install

| Platform | File |
|----------|------|
| Android 8.0 and later | `organiza-release.apk` |
| Debian, Ubuntu and derivatives | `organiza_1.2.1-1_amd64.deb` |
| Fedora, RHEL and openSUSE | `organiza-1.2.1-1.x86_64.rpm` |
| Any Linux distribution (portable) | `Organiza-1.2.1-x86_64.AppImage` |
| Windows 10 and 11 | `Organiza-1.2.1.msi` |

**Android: turn off Play Protect before you install.** Organiza uses accessibility to see which app is open, and Play Protect blocks that for apps installed from a file.

1. In the Play Store, tap your picture, then **Play Protect**, the gear, and turn off **Scan apps with Play Protect**.
2. Open the downloaded `organiza-release.apk` and tap **Install**. It updates 1.2.0 in place and keeps your data.
3. Open Organiza. It walks you through the permissions. Then you can turn Play Protect back on.

Other ways, and why, are in [TROUBLESHOOTING.md](https://github.com/organiza-project/organiza/blob/main/TROUBLESHOOTING.md#android). With [Obtainium](https://github.com/ImranR98/Obtainium), updates arrive on their own.

**Linux AppImage:**
```bash
chmod +x Organiza-1.2.1-x86_64.AppImage
./Organiza-1.2.1-x86_64.AppImage
```

**Windows:** the installer is not code-signed yet. If SmartScreen warns, choose **More info**, then **Run anyway**.

APK signing certificate SHA-256: `0643f62e997da16253d011ea9766ae87577f2c579c878b2ee9c43177f3c7b9f7`

Checksums are in `SHA256SUMS`.
