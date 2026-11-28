Organiza 1.0 is a free and open source focus blocker, habit tracker and notes app for Android, Linux and
Windows. Everything stays encrypted on your device, with no account and no tracking. It is free, and
will stay free.

## What's in it

- **Focus sessions** from your calendar or added by hand. Blocked apps and sites get a pause, a breath
  and a reason to type instead of a wall. Every override is logged for you only.
- **Daily limits** and switches for Reels and Shorts that apply all day.
- **Lockout**, if you want it: ending a session or raising a limit asks for a typed paragraph first.
- **Habits, dailies and to-dos** with XP, health and ranks from level 1 to 100.
- **Notes**, typed or dictated, with reminders.
- **Calendar** with events, reminders and focus blocks. Import `.ics` files or a photo of a schedule.
- **Screen time** per app and per category, by day, week, month or any range.
- **Home screen widgets** for today's habits and your streak.
- **AI coach** (optional) on your own Groq key. Prompts pass an on-device privacy filter first.
- **Sync between your own devices** (optional): sealed usage reports that only your devices can read,
  through a relay you can self-host.

## Install

| Platform | File |
|----------|------|
| Android 8.0 and later | `organiza-release.apk` |
| Debian, Ubuntu and derivatives | `organiza_1.0.0-1_amd64.deb` |
| Windows 10 and 11 | `Organiza-1.0.0.msi` |

**Android: turn off Play Protect before you install.** Organiza uses accessibility to see which app
is open, and Play Protect blocks that for apps installed from a file.

1. In the Play Store, tap your picture, then **Play Protect**, the gear, and turn off
   **Scan apps with Play Protect**.
2. Open the downloaded `organiza-release.apk` and tap **Install**.
3. Open Organiza. It walks you through the permissions. Then you can turn Play Protect back on.

Other ways, and why, are in
[TROUBLESHOOTING.md](https://github.com/organiza-project/organiza/blob/main/TROUBLESHOOTING.md#android).
For updates, add `https://github.com/organiza-project/organiza` to
[Obtainium](https://github.com/ImranR98/Obtainium).

**Windows:** the installer is not code-signed yet. If SmartScreen warns, choose **More info**, then
**Run anyway**.

APK signing certificate SHA-256: `0643f62e997da16253d011ea9766ae87577f2c579c878b2ee9c43177f3c7b9f7`

Checksums are in `SHA256SUMS`.

## Known limits

- Android keeps per-app usage for about a week, so Month and Range fill in from the day you install.
- The lockout cannot stop an uninstall or the removal of Organiza's permissions in system settings.
