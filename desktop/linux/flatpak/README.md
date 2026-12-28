# Prism 1.9.2 – Unofficial Flatpak Preview 2

Independent packaging of Yigder's native Linux x86_64 preview; no Prism app code modified.
Upstream: https://github.com/Yigder/Prism
Exact upstream revision: 371bc08f19d8ff7f49f59ea670b06e5e38838579
Workflow: https://github.com/Yigder/Prism/actions/runs/51945337253
App archive SHA-256: c1f816f53bc391be7ce966f96484c796884ee126a8b1ef5c70325d22c4659d07
Prism is GPL-3.0-or-later. This is not an official upstream or Flathub release.

## What changed
* Bundle the upstream Debian libsecret-tools 0.21.7-1 x86_64 secret-tool helper used in the successful Bazzite test.
* Export the original Prism icon in ten standard sizes (16 to 512 px) to improve menu integration. KDE rendering still needs confirmation.
* Keep the existing application ID and private app data so an existing preview can be upgraded.
* Retain the upstream app's keyring encryption and current sandbox permissions.

Bazzite KDE testing of Preview 1 with the standalone keyring fix: app opens, music plays, phone sign-in works and account/library are displayed. Sign-in persistence after restarts was not separately confirmed; Preview 2 is a new package that still needs actual desktop testing.

## Install or upgrade
Download the .flatpak from the release assets. From the Downloads folder:
```bash
flatpak remote-add --user --if-not-exists flathub https://dl.flathub.org/repo/flathub.flatpakrepo
flatpak install --user --reinstall ./Prism-1.9.2-Flatpak-Preview2-x86_64.flatpak
```
If you never installed the earlier preview, omit --reinstall. No sudo required.
Launch Prism Music (Flatpak preview) from the application menu or run:
```bash
flatpak run io.github.chewygander.Prism
```
If you used the earlier keyring test patch, the packaged helper takes priority because the launcher prepends /app/bin. The old helper and PATH override do not need to be removed for this test.
If the icon does not appear, try logging out and in again; report the menu and taskbar separately.
Do not uninstall with --delete-data if you want to keep your app settings.

## Permissions and limitations
X11/XWayland desktop UI, audio socket, GPU DRI, network and IPC, read-only Music folder, access to org.freedesktop.secrets. The helper requires the runtime libsecret and a functioning host Secret Service. Freedesktop 25.08 runtime is downloaded on first install if necessary. Package is unsigned and direct-install; not auto-updated from Flathub. Upstream Linux limitations (including media keys, Discord presence, and device selection) remain.

## Reproducible packaging
Requires a standard x86_64 Linux machine with bash, coreutils, tar, Flatpak CLI, dpkg-deb and ImageMagick (convert). Obtain the upstream artifact from the linked run and unzip it. Run:
```bash
bash build-flatpak.sh /path/to/Prism-Linux-x86_64.tar.gz .
```
The exact binary Debian package is included in the source/recipe archive and verified by SHA-256. If building from the GitHub branch, the script downloads the pinned official Debian package with curl if absent.
Matching helper source: https://deb.debian.org/debian/pool/main/libs/libsecret/ (libsecret 0.21.7-1).
The release's source-and-recipe archive includes corresponding upstream Prism source and libsecret source, Debian packaging, and copyright notice. Original Prism license and source revision as well as the helper copyright are included in the Flatpak.
