#!/usr/bin/env bash
set -euo pipefail
archive="${1:?Usage: build-flatpak.sh Prism-Linux-x86_64.tar.gz [output directory] <app archive SHA-256>}"
archive="$(realpath "$archive")"
out="$(realpath -m "${2:-.}")"
mkdir -p "$out"
expected="${3:?Pass the expected SHA-256 of the newly built app archive}"
[[ "$expected" =~ ^[a-f0-9]{64}$ ]] || { echo "Invalid SHA-256" >&2; exit 1; }
echo "$expected  $archive" | sha256sum -c -
here="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)"
id=io.github.chewygander.Prism
ref=25.08
temp="$(mktemp -d)"
trap 'rm -rf "$temp"' EXIT
tar -xzf "$archive" -C "$temp"
b="$temp/build"
mkdir -p "$b/files/opt/prism" "$b/files/bin" "$b/files/share/applications" "$b/files/share/icons/hicolor/512x512/apps" "$b/files/share/metainfo" "$b/files/share/licenses/$id"
cp -a "$temp/Prism-Linux/Prism/." "$b/files/opt/prism/"
cp "$temp/Prism-Linux/LICENSE" "$temp/Prism-Linux/SOURCE.txt" "$b/files/share/licenses/$id/"
# Ship the exact helper successfully tested by the user; the runtime provides libsecret.
deb="$here/dependencies/libsecret-tools_0.21.7-1_amd64.deb"
if [[ ! -f "$deb" ]]; then
  deb="$temp/libsecret-tools_0.21.7-1_amd64.deb"
  curl --fail --location --silent --show-error https://deb.debian.org/debian/pool/main/libs/libsecret/libsecret-tools_0.21.7-1_amd64.deb -o "$deb"
fi
echo "1b9a6f4c53cedaa796e9090f1e8d1916031d60262515c8c1a4eeb5245fc8233e  $deb" | sha256sum -c -
dpkg-deb -x "$deb" "$temp/libsecret-tools"
install -m755 "$temp/libsecret-tools/usr/bin/secret-tool" "$b/files/bin/secret-tool"
install -Dm644 "$temp/libsecret-tools/usr/share/doc/libsecret-tools/copyright" "$b/files/share/licenses/$id/libsecret-copyright"
# KDE and other desktop environments can pick the closest native icon size.
cp "$temp/Prism-Linux/prism.png" "$b/files/share/icons/hicolor/512x512/apps/$id.png"
for size in 16 22 24 32 48 64 96 128 256; do
  dir="$b/files/share/icons/hicolor/${size}x${size}/apps"
  mkdir -p "$dir"
  convert "$temp/Prism-Linux/prism.png" -resize "${size}x${size}" "$dir/$id.png"
done
cat > "$b/files/bin/prism" <<'LAUNCH'
#!/bin/sh
export PATH="/app/bin:$PATH"
export PRISM_DECKY_BRIDGE=1
exec /app/opt/prism/bin/Prism "$@"
LAUNCH
chmod +x "$b/files/bin/prism"
printf '1\n' > "$b/files/share/prism-decky-background"
cat > "$b/files/share/applications/$id.desktop" <<DESKTOP
[Desktop Entry]
Type=Application
Name=Prism Music (Flatpak preview)
GenericName=Music Player
Comment=Unofficial Flatpak packaging of Yigder's native Linux preview
Exec=prism
Icon=$id
Terminal=false
Categories=AudioVideo;Audio;Player;
StartupNotify=true
DESKTOP
cat > "$b/files/share/metainfo/$id.metainfo.xml" <<META
<?xml version="1.0" encoding="UTF-8"?>
<component type="desktop-application">
  <id>$id</id>
  <name>Prism Music (Flatpak preview)</name>
  <summary>Unofficial Flatpak packaging of the Prism desktop music player</summary>
  <metadata_license>CC0-1.0</metadata_license>
  <project_license>GPL-3.0-or-later</project_license>
  <developer id="io.github.Yigder"><name>Yigder (Prism upstream)</name></developer>
  <description><p>Prism's native Linux 1.9.2 test image with a Gamescope system tray guard. This independent Flatpak preview is not an official upstream or Flathub release.</p></description>
  <launchable type="desktop-id">$id.desktop</launchable>
  <url type="homepage">https://github.com/Yigder/Prism</url>
  <url type="bugtracker">https://github.com/chewygander/Prism/issues</url>
  <releases><release version="1.9.2-background-preview.1" date="2026-12-29"/></releases>
  <content_rating type="oars-1.1"/>
</component>
META
cat > "$b/metadata" <<METADATA
[Application]
name=$id
runtime=org.freedesktop.Platform/x86_64/$ref
sdk=org.freedesktop.Sdk/x86_64/$ref
command=prism

[Context]
shared=network;ipc;
sockets=x11;pulseaudio;
devices=dri;
filesystems=xdg-music:ro;

[Session Bus Policy]
org.freedesktop.secrets=talk
METADATA
# Export the desktop entry, icon and metainfo using Flatpak's normal finalizer.
flatpak build-finish "$b"
flatpak build-export ${FLATPAK_EXPORT_FLAGS:-} --arch=x86_64 "$temp/repo" "$b" stable
flatpak build-bundle --arch=x86_64 --runtime-repo=https://dl.flathub.org/repo/flathub.flatpakrepo "$temp/repo" "$out/Prism-1.9.2-Flatpak-BackgroundPreview1-x86_64.flatpak" "$id" stable
# Read back the actual bundle via a fresh repository.
mkdir -p "$temp/verify-build/files/bin"
printf '#!/bin/sh\nexit 0\n' > "$temp/verify-build/files/bin/verify"
chmod +x "$temp/verify-build/files/bin/verify"
printf '[Application]\nname=io.github.chewygander.Verification\nruntime=org.freedesktop.Platform/x86_64/25.08\nsdk=org.freedesktop.Sdk/x86_64/25.08\ncommand=verify\n' > "$temp/verify-build/metadata"
flatpak build-finish "$temp/verify-build"
flatpak build-export --no-update-summary "$temp/verify-repo" "$temp/verify-build" stable
flatpak build-import-bundle "$temp/verify-repo" "$out/Prism-1.9.2-Flatpak-BackgroundPreview1-x86_64.flatpak"
flatpak repo --info "$temp/verify-repo"
flatpak repo --branches "$temp/verify-repo"
sha256sum "$out/Prism-1.9.2-Flatpak-BackgroundPreview1-x86_64.flatpak"

