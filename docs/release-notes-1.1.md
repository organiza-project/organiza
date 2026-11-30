Organiza 1.1 keeps your habits in step on every device and gives them a firmer push, if you want one.

## New

- **Habits sync between your devices.** Habits, check-ins, dailies, to-dos and your level and health
  now match on your linked phone and computers. Like usage, they travel sealed: only your own devices
  can read them, and the backend sees padded ciphertext ([ADR-0042](https://github.com/organiza-project/organiza/blob/main/ADR.md)).
- **Faster sync.** Devices check for changes every two minutes instead of twenty, and a habit you tick
  goes out a few seconds later.
- **Habit pauses (optional).** Turn them on in Habits: while a habit is still open, the phone pauses at
  its reminder and twice a day at random, showing your open habits with Done. You can put it off 15
  minutes twice a day, or skip it after ten seconds ([ADR-0043](https://github.com/organiza-project/organiza/blob/main/ADR.md)).
- **Reminders that coach.** Habit reminders change their words each day, watch your streak, and come
  back two hours later while the habit is still open. They now pop up at the top of the screen.

## Fixed

- App icons in Metrics no longer swap between rows when another device's minutes arrive.
- A change made offline no longer overwrites a newer change made on another device meanwhile.
- Linking a device no longer sends everything twice.

## Install

| Platform | File |
|----------|------|
| Android 8.0 and later | `organiza-release.apk` |
| Debian, Ubuntu and derivatives | `organiza_1.1.0-1_amd64.deb` |
| Windows 10 and 11 | `Organiza-1.1.0.msi` |

**Android: turn off Play Protect before you install.** Organiza uses accessibility to see which app
is open, and Play Protect blocks that for apps installed from a file.

1. In the Play Store, tap your picture, then **Play Protect**, the gear, and turn off
   **Scan apps with Play Protect**.
2. Open the downloaded `organiza-release.apk` and tap **Install**. It updates 1.0 in place and keeps
   your data.
3. Open Organiza. It walks you through the permissions. Then you can turn Play Protect back on.

Other ways, and why, are in
[TROUBLESHOOTING.md](https://github.com/organiza-project/organiza/blob/main/TROUBLESHOOTING.md#android).
With [Obtainium](https://github.com/ImranR98/Obtainium), updates arrive on their own.

**Windows:** the installer is not code-signed yet. If SmartScreen warns, choose **More info**, then
**Run anyway**.

**Syncing habits needs 1.1 on every linked device.** A device still on 1.0 keeps sharing usage but
ignores habits until it is updated.

APK signing certificate SHA-256: `0643f62e997da16253d011ea9766ae87577f2c579c878b2ee9c43177f3c7b9f7`

Checksums are in `SHA256SUMS`.
