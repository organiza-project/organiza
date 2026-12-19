# Linux Packaging Plan: Global AppImage, `.deb`, and `.rpm`

> **Status:** Implemented in Organiza `1.2.1` — `.deb`, `.rpm`, and portable `.AppImage` are now built and shipped with releases (`:app:desktop:packageDeb`, `:app:desktop:packageRpm`, and `scripts/package-appimage.sh`).

## 1. Goals & Target Matrix

Deliver Organiza Desktop cleanly across all major Linux distributions (Wayland-first, including Ubuntu 26.04+ GNOME 50 Wayland-only, Fedora Workstation/KDE, Debian, Arch, Linux Mint, Pop!_OS, openSUSE) using three distribution formats:

| Format | Target Distros | Primary Benefit |
|---|---|---|
| **Global `.AppImage`** (`x86_64`, later `aarch64`) | Any Linux distro (Arch, NixOS, Void, Gentoo, Ubuntu, Fedora, etc.) | Zero-install portable single executable; works across libc/distro versions |
| **Debian `.deb`** (`amd64`) | Ubuntu 24.04/26.04+, Debian 12/13+, Linux Mint, Pop!_OS | Native `apt` integration, dependency recommendations, automatic desktop/icon registration |
| **RPM `.rpm`** (`x86_64`) | Fedora 41+, RHEL/Rocky/Alma 9+, openSUSE Tumbleweed/Leap | Native `dnf`/`zypper` integration, Fedora Workstation GNOME & KDE Plasma support |

---

## 2. Shared Runtime Requirements Across All Packages

1. **Bundled JRE (`jlink` / `jpackage`):**
   - Continue bundling a minimal JDK 17+ runtime with modules `java.sql`, `jdk.unsupported`, `jdk.crypto.ec` so users never need a system Java install.
   - **Wayland / XWayland compatibility:** Keep `--add-opens java.desktop/sun.awt.X11=ALL-UNNAMED` guarded in `Main.kt` (fails silently if running under future JDK native `WLToolkit` without XWayland). Plan JDK 21/25 migration once JetBrains Compose Desktop stabilizes native Wayland (`-Dawt.toolkit.name=WLToolkit`).
2. **System Integrations (Soft Dependencies — app degrades gracefully if absent):**
   - **Keyring (`libsecret`):** `python3` + `gi.repository.Secret` (`python3-gi` + `gir1.2-secret-1` on Debian; `python3-gobject` + `libsecret` on Fedora).
   - **StatusNotifier / Top-bar Tray (`IndicatorTray`):** `AyatanaAppIndicator3` (`gir1.2-ayatanaappindicator3-0.1` on Debian; `libayatana-appindicator-gtk3` on Fedora).
   - **Per-DE Focus Tracking:**
     - **GNOME 45–50 (Wayland & X11):** Bundled `organiza-focus@organiza.org` extension installed automatically into `~/.local/share/gnome-shell/extensions/`.
     - **KDE Plasma 6 Wayland:** `kdotool` (recommended in package metadata / setup prompt).
     - **Hyprland / Sway / Niri (Wayland):** Built-in compositor IPC (`hyprctl`, `swaymsg`, `niri`).
     - **X11 (XFCE, Cinnamon, MATE, i3, KDE X11):** `xprop` (`x11-utils` / `xorg-x11-utils`).
3. **Desktop Integration Files (shared from `app/desktop/packaging/`):**
   - `organiza.desktop` with `StartupWMClass=organiza-Organiza`, `Icon=organiza`, `Categories=Utility;`.
   - `org.organiza.Organiza.metainfo.xml` (AppStream metadata for GNOME Software / KDE Discover).
   - Hicolor icons: `512x512` PNG + scalable SVG (`docs/brand/icon.svg`).

---

## 3. Package-Specific Build Plans

### A. Global AppImage (`Organiza-<version>-x86_64.AppImage`)
1. **Gradle task (`packageAppImage` or shell script `scripts/package-appimage.sh`):**
   - Run `./gradlew :app:desktop:createDistributable` (produces a self-contained `app-image` directory with bundled JRE and native Compose Skiko libs).
2. **Assemble `Organiza.AppDir/`:**
   - Copy distributable into `Organiza.AppDir/usr/`.
   - Place `Organiza.desktop`, `organiza.png`, `organiza.svg`, and `usr/share/metainfo/org.organiza.Organiza.metainfo.xml`.
   - Write `Organiza.AppDir/AppRun`:
     - Preserve `XDG_SESSION_TYPE`, `XDG_CURRENT_DESKTOP`, `WAYLAND_DISPLAY`, `DISPLAY`, `DBUS_SESSION_BUS_ADDRESS`, `HYPRLAND_INSTANCE_SIGNATURE`, `SWAYSOCK`, `NIRI_SOCKET`.
     - Export `ORGANIZA_LAUNCHER="${APPIMAGE:-$0}"` so `SystemdAutostart` and GNOME keyboard shortcuts point to the stable `.AppImage` path instead of the ephemeral `/tmp/.mount_OrganiXXXXXX` mountpoint! *(Critical AppImage gotcha — update `Background.kt`'s `launcher()` to prefer `System.getenv("ORGANIZA_LAUNCHER")` first.)*
     - Exec `"$HERE/usr/bin/Organiza" "$@"`.
3. **Pack & verify:**
   - Run `appimagetool --comp zstd Organiza.AppDir Organiza-<version>-x86_64.AppImage`.
   - Optionally embed `-u "gh-releases-zsync|organiza-project|organiza|latest|Organiza-*-x86_64.AppImage.zsync"` for delta updates.
   - Smoke-test inside fresh Ubuntu 26.04 and Fedora containers with `APPIMAGE_EXTRACT_AND_RUN=1` (no FUSE2 required).

### B. Debian / Ubuntu `.deb` (`organiza_<version>_amd64.deb`)
1. Keep existing `./gradlew :app:desktop:packageDeb` + `app/desktop/packaging/finish-deb.sh`.
2. **Planned upgrades to `finish-deb.sh`:**
   - Add `gir1.2-secret-1` alongside `python3-gi, gir1.2-ayatanaappindicator3-0.1` in `Recommends:`.
   - Add `Suggests: kdotool, x11-utils` for KDE Plasma Wayland and X11 users.
   - Verify clean install & uninstall on Ubuntu 24.04 LTS, Ubuntu 26.04 (GNOME 50 Wayland-only), and Debian 13 (Trixie).
   - Optionally publish an APT repository via GitHub Pages (`dpkg-scanpackages` + GPG-signed `Release`) so `apt upgrade` updates Organiza automatically.

### C. Fedora / RHEL / openSUSE `.rpm` (`organiza-<version>-1.x86_64.rpm`)
1. **Enable `TargetFormat.Rpm`** in `app/desktop/build.gradle.kts` (`nativeDistributions.targetFormats(TargetFormat.Deb, TargetFormat.Rpm, TargetFormat.Msi)`), plus `linux { rpmLicenseType = "MIT" }`.
2. **Post-process with `app/desktop/packaging/finish-rpm.sh`** (mirroring `finish-deb.sh` using `rpmrebuild` or custom `.spec` from `jpackage --temp`):
   - Add `URL: https://github.com/organiza-project/organiza`.
   - Add `Recommends: python3-gobject, libsecret, libayatana-appindicator-gtk3`.
   - Add `Suggests: kdotool, xprop`.
   - Install hicolor PNG/SVG icons, `StartupWMClass=organiza-Organiza`, and `/usr/share/metainfo/org.organiza.Organiza.metainfo.xml`.
   - Add `%post` / `%preun` safe process stop (`pkill -TERM -f '^/opt/organiza/bin/Organiza' || true`) matching `.deb` upgrade hygiene.
3. **Build host:** Run `:app:desktop:packageRpm` inside a `fedora:latest` container in CI (`rpm-build` + `java-17-openjdk-devel`) so `.rpm` dependencies match real Fedora library SONAMEs.

---

## 4. Planned CI Release Pipeline (`.github/workflows/release.yml`)

1. **Tag trigger:** `v*.*.*`
2. **Parallel Linux build jobs:**
   - `linux-deb` (`ubuntu-24.04` with JDK 17): `./gradlew :app:desktop:packageDeb` → `organiza_<ver>_amd64.deb`
   - `linux-appimage` (`ubuntu-24.04` with JDK 17 + `appimagetool`): `scripts/package-appimage.sh` → `Organiza-<ver>-x86_64.AppImage`
   - `linux-rpm` (`container: fedora:42` with JDK 17 + `rpm-build`): `./gradlew :app:desktop:packageRpm` → `organiza-<ver>-1.x86_64.rpm`
   - `android` + `windows-msi` (existing release targets).
3. **Verification & Publishing:**
   - Generate `SHA256SUMS.txt` covering all artifacts.
   - Attach `.apk`, `.deb`, `.rpm`, `.AppImage`, `.msi`, and `SHA256SUMS.txt` to the GitHub Release and update `site/` download links.

---

## 5. Prerequisite Code Touchpoints When Executing This Plan

- `app/desktop/src/main/kotlin/org/organiza/desktop/Background.kt`: check `System.getenv("ORGANIZA_LAUNCHER")` before `ProcessHandle.current().info().command()` so AppImage autostart/shortcuts survive mountpoint changes.
- `app/desktop/build.gradle.kts`: add `TargetFormat.Rpm` and wire `packageRpm` post-processing hook.
- `app/desktop/packaging/finish-rpm.sh` and `scripts/package-appimage.sh`: new packaging scripts.
