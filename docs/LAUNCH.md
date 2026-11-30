# Launching Organiza 1.0

How to sign, publish and announce a release. The build and test steps are in
[`RELEASE_CHECKLIST.md`](RELEASE_CHECKLIST.md); this file starts where that one needs your key.

## 1. Make your signing key (once, ever)

Every future update must be signed with this exact key, or phones refuse it. Make it once, then back it up.

```bash
keytool -genkeypair -keystore ~/organiza-release.jks -alias organiza -keyalg RSA -keysize 4096 -validity 10000
```

keytool asks for a password and a name. Use a long password from your password manager. The name
(CN) is public inside every APK, so use your project or handle, not your legal name if you would rather
keep it private. When it asks for a key password, press Enter to reuse the store password.

Tell Gradle where the key is. Open `~/.gradle/gradle.properties` (outside the repository) and add:

```properties
organiza.release.storeFile=/home/YOU/organiza-release.jks
organiza.release.storePassword=the-password
organiza.release.keyAlias=organiza
organiza.release.keyPassword=the-password
```

```bash
chmod 600 ~/.gradle/gradle.properties ~/organiza-release.jks
```

Back up `organiza-release.jks` and the password in two places that are not this laptop, for example an
encrypted USB stick and your password manager's file attachments. If you lose either one, no update
can ever reach the phones that installed Organiza.

## 2. Build and check the APK

```bash
./gradlew :app:android:releaseApk
```

```bash
~/Android/Sdk/build-tools/*/apksigner verify --print-certs dist/organiza-release.apk
```

The signer must show your name, never `Organiza Dogfood`. Publish only this APK. The dogfood APKs are
signed with a key that sits in the repository, so anyone could sign a fake update for them.

Copy the certificate's SHA-256 from that output into `release-notes-1.0.md`, so people and Obtainium
can check that an APK is really yours.

## 3. Publish on GitHub

Put the APK, the `.deb` and the MSI in `dist/release/`, then:

```bash
cd dist/release && sha256sum * > SHA256SUMS && cd ../..
```

For a later release, use its version and its own notes file (`docs/release-notes-1.1.md` for 1.1.0),
and bump `versionCode`, `versionName`, the desktop `packageVersion` and the site's download links first.

```bash
git tag -a v1.0.0 -m "Organiza 1.0.0" && git push origin v1.0.0
```

```bash
gh release create v1.0.0 dist/release/* --title "Organiza 1.0" --notes-file docs/release-notes-1.0.md
```

Before you post anywhere, give the repository a description and topics, so links look right when shared:

```bash
gh repo edit organiza-project/organiza --description "Free, open source focus blocker, habit tracker and notes for Android, Linux and Windows. Local first, encrypted, no account needed." --add-topic android --add-topic linux --add-topic focus --add-topic digital-wellbeing --add-topic habit-tracker --add-topic privacy --add-topic foss --add-topic kotlin-multiplatform
```

Then upload a screenshot or a frame of the reel under **Settings > Social preview** on GitHub.

## 4. Where people install it from

| Channel | Effort | Notes |
|---------|--------|-------|
| GitHub Releases | Done in step 3 | The source of truth |
| [Obtainium](https://github.com/ImranR98/Obtainium) | None | People paste the repo URL and get updates from your releases. Say so in every post |
| [IzzyOnDroid](https://apt.izzysoft.de/fdroid/) | One request | An F-Droid repository that takes the APK from your GitHub releases. Usually days |
| [F-Droid](https://f-droid.org) | A merge request | Builds from source, so it can take weeks. Expect the `NonFreeNet` label for the optional Groq AI |
| [AlternativeTo](https://alternativeto.net) | Ten minutes | List it as an alternative to StayFree, Opal, one sec, Habitica and Forest |
| Flathub | Later | The Linux app as a Flatpak reaches more distros than the `.deb` |

Play Protect warns about sideloaded apps that use accessibility. Installs from IzzyOnDroid and F-Droid
see fewer warnings, and so does a release that has been out for a few weeks without reports.
`TROUBLESHOOTING.md` has the steps for people who see the warning.

## 5. The reel

Two videos, both 1080x1920 with no sound, built from emulator clips by the scripts in
[`scripts/promo/`](../scripts/promo/):

- `dist/organiza-showcase.mp4` walks through every part of the app, one caption at a time. Use it on
  the README, the releases page and YouTube.
- `dist/organiza-reel.mp4` is the reel: it opens on doomscrolling and broken Monday promises, then shows
  the pause, the habits and the streak. Post this one on Instagram, TikTok and Shorts.

```bash
scripts/promo/record.sh /tmp/clips && python3 scripts/promo/showcase.py /tmp/clips dist/organiza-showcase.mp4 && python3 scripts/promo/hook_reel.py /tmp/clips dist/organiza-reel.mp4
```

Add music inside Instagram or TikTok from their licensed library; it is cleared for the platform, and
trending audio is shown to more people.

Caption:

> I built a free, open source app to win my time back. 📵
>
> Organiza pauses the apps you asked it to keep away, with a breath and a reason instead of a wall.
> Habits that level you up, notes you can dictate, a calendar that guards your focus, and screen time
> that never leaves your phone.
>
> No account. No ads. No tracking. Free forever.
> Android, Linux and Windows. Link in bio.
>
> #opensource #digitalminimalism #screentime #productivity #focus #habits #android #linux #privacy #foss

Post it as a Reel, a TikTok and a YouTube Short. Pin a comment with the GitHub link.

## 6. Posts, ready to paste

Read each community's rules first. Several ask that you say you are the developer, and some allow
self-promotion only on set days. Post to one place a day, not all at once, and answer every comment in
the first two hours, when a post is ranked.

### r/fossdroid, r/degoogle, r/opensource

**Title:** I made Organiza, a free and open source focus blocker, habit tracker and notes app (Android, Linux, Windows)

> Hi, I'm the developer. Organiza started because every screen time app I tried either wanted an
> account, sold "insights", or was trivial to switch off at 1 am.
>
> What it does:
> - Pauses the apps and sites you choose during focus sessions or past a daily limit. You get a breathing
>   step and a reason to type, not a wall, and every override is logged for you only.
> - Focus sessions from your calendar (`.ics`), or added by hand.
> - Habits, dailies and to-dos with XP, health and ranks from level 1 to 100.
> - Notes you can type or dictate, with reminders.
> - Screen time per app and per category, worked out on the phone.
> - An optional AI coach on your own Groq key. Prompts pass an on-device sanitizer first.
> - Home screen widgets.
>
> Privacy: everything sits in an encrypted database on the device (SQLCipher). No analytics, no crash
> reporting, no account needed. Sync between your own devices is optional and sends only sealed
> usage reports that only your devices can open, through a relay you can self-host.
>
> MIT licensed, Kotlin and Compose Multiplatform. The APK, `.deb` and MSI are on the releases page, and
> Obtainium works with the repo URL.
>
> https://github.com/organiza-project/organiza
>
> I plan to keep it for life, free for everyone. Bug reports and ideas are very welcome.

### r/digitalminimalism, r/nosurf

Lead with the problem, not the tech.

**Title:** I built a free app that makes you pause and breathe before opening the apps you are avoiding

> Hard blockers never worked for me: I would just switch them off. So I made one that asks for a breath
> and a reason before a blocked app opens, and keeps a private log of each choice so you can see your
> patterns later. It also does habits, notes and screen time, all on your phone with no account.
>
> It is free and open source, with no ads and no plans to charge. I'm the developer and would love to
> hear what would make it work better for you.
>
> https://github.com/organiza-project/organiza

### r/selfhosted

**Title:** Organiza: a local first focus and habits app whose device sync runs on your own Supabase

> Sync between devices goes through a blind relay: each device sends sealed, padded usage reports that
> only your linked devices can decrypt. You can point the app at your own Supabase with the Docker or
> Portainer setup in `supabase/self-host/` (guide in `docs/SELF_HOSTING.md`). Without sync, nothing
> leaves the device. Free, MIT, Android, Linux and Windows.
>
> https://github.com/organiza-project/organiza

### Hacker News

**Title:** Show HN: Organiza – an open source focus blocker that asks you to pause, not stop

> Organiza is a focus blocker, habit tracker and notes app for Android, Linux and Windows. It is local
> first: SQLCipher on the device, no account, no telemetry. On Android the blocker uses the accessibility
> service and a local DNS filter. On Linux it reads the focused window from GNOME, Hyprland, Sway or X11
> and freezes a blocked process behind a pause window.
>
> The idea that shaped it: people switch a wall off, but a pause that asks why is harder to dismiss.
> Overrides are allowed, take a breath and a typed reason, and land in a private log.
>
> Cross-device usage sync goes through a relay that only stores sealed, padded blobs (HKDF and AES-GCM).
> The design decisions are written up in ADR.md.
>
> https://github.com/organiza-project/organiza

Post on a weekday morning, US time, and stay in the thread for the first few hours.

### Mastodon, Lemmy

> Organiza 1.0 is out: a free and #OpenSource focus blocker, habit tracker and notes app for #Android,
> #Linux and Windows. 📵
>
> Blocked apps get a pause and a breath, not a wall. Everything stays encrypted on your device. No
> account, no tracking. Optional sync only between your own devices.
>
> https://github.com/organiza-project/organiza
>
> #FOSS #Privacy #DigitalMinimalism #KotlinMultiplatform

Attach the reel. On Lemmy, post to `!opensource@lemmy.ml`, `!privacy@lemmy.ml` and `!android@lemdro.id`.

## 7. Keeping it going

- Answer issues within a few days, even with "thanks, I see it". A responsive repository gets recommended.
- Ship small releases often. Each one is a reason to post again ("Organiza 1.1: ...").
- If people want to give back, a Liberapay or GitHub Sponsors link keeps it free without ads. Add one
  only when you want to.
- The hosted Supabase backend's free tier pauses a project after a week without requests. Once people
  use sync it stays awake, but check it after quiet weeks.
