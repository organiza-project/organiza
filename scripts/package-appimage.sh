#!/usr/bin/env bash
# Builds a portable Linux x86_64 Type-2 AppImage from the Compose Desktop distributable.
# Works on any Linux distribution (Arch, Fedora, Ubuntu, Debian, NixOS, openSUSE, Void, etc.).
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
VERSION="${1:-$(grep -oP 'packageVersion\s*=\s*"\K[^"]+' "$ROOT/app/desktop/build.gradle.kts")}"
DIST_DIR="$ROOT/app/desktop/build/compose/binaries/main/app/Organiza"
OUT_DIR="${2:-$ROOT/dist}"
OUT_FILE="$OUT_DIR/Organiza-${VERSION}-x86_64.AppImage"
CACHE_DIR="$ROOT/app/desktop/build/appimage-cache"
RUNTIME="$CACHE_DIR/runtime-x86_64"
RUNTIME_URL="https://github.com/AppImage/type2-runtime/releases/download/continuous/runtime-x86_64"

if [ ! -x "$DIST_DIR/bin/Organiza" ]; then
    echo "Building Compose Desktop distributable..."
    (cd "$ROOT" && ./gradlew :app:desktop:createDistributable)
fi

WORK="$(mktemp -d)"
trap 'rm -rf "$WORK"' EXIT

APPDIR="$WORK/Organiza.AppDir"
mkdir -p "$APPDIR/usr/share/icons/hicolor/512x512/apps" \
         "$APPDIR/usr/share/icons/hicolor/scalable/apps" \
         "$APPDIR/usr/share/metainfo" \
         "$OUT_DIR" \
         "$CACHE_DIR"

cp -a "$DIST_DIR/." "$APPDIR/usr/"

# Desktop integration & icons
cp "$ROOT/app/desktop/packaging/organiza.png" "$APPDIR/organiza.png"
ln -sf organiza.png "$APPDIR/.DirIcon"
cp "$ROOT/app/desktop/packaging/organiza.png" "$APPDIR/usr/share/icons/hicolor/512x512/apps/organiza.png"
cp "$ROOT/docs/brand/icon.svg" "$APPDIR/usr/share/icons/hicolor/scalable/apps/organiza.svg"
cp "$ROOT/app/desktop/packaging/org.organiza.Organiza.metainfo.xml" "$APPDIR/usr/share/metainfo/org.organiza.Organiza.metainfo.xml"

cat > "$APPDIR/Organiza.desktop" <<'EOF'
[Desktop Entry]
Type=Application
Name=Organiza
Comment=Focus sessions, habits and app blocking that stay on your computer
Exec=Organiza
Icon=organiza
Categories=Utility;
Terminal=false
StartupWMClass=organiza-Organiza
EOF

cat > "$APPDIR/AppRun" <<'EOF'
#!/bin/sh
set -eu
HERE="$(dirname "$(readlink -f "$0")")"
# Keep autostart and GNOME shortcuts pointing to the real .AppImage file rather than /tmp/.mount_*.
if [ -n "${APPIMAGE:-}" ]; then
    export ORGANIZA_LAUNCHER="$APPIMAGE"
else
    export ORGANIZA_LAUNCHER="$0"
fi
exec "$HERE/usr/bin/Organiza" "$@"
EOF
chmod +x "$APPDIR/AppRun"

if command -v appimagetool >/dev/null 2>&1; then
    ARCH=x86_64 appimagetool --no-appstream "$APPDIR" "$OUT_FILE"
else
    if ! command -v mksquashfs >/dev/null 2>&1; then
        echo "error: neither appimagetool nor mksquashfs is installed" >&2
        exit 1
    fi
    if [ ! -s "$RUNTIME" ]; then
        echo "Downloading official AppImage Type-2 x86_64 runtime..."
        curl -fSL --retry 3 -o "$RUNTIME.tmp" "$RUNTIME_URL"
        mv "$RUNTIME.tmp" "$RUNTIME"
    fi
    SQUASH="$WORK/organiza.squashfs"
    mksquashfs "$APPDIR" "$SQUASH" -root-owned -noappend -comp zstd -Xcompression-level 15 -b 1M -quiet
    cat "$RUNTIME" "$SQUASH" > "$OUT_FILE"
    chmod +x "$OUT_FILE"
fi

echo "AppImage written to $OUT_FILE ($(du -h "$OUT_FILE" | cut -f1))"
