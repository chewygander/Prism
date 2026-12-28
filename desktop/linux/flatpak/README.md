# Prism 1.9.2 – Unofficial Flatpak Preview 3 (Gamescope test)

This is a targeted experimental follow-up to Flatpak Preview 2, based on Yigder's native Linux 1.9.2 code. Credit to [mat13109](https://github.com/mat13109) for the reproduction and tray-handling proposal in [issue #897](https://github.com/Yigder/Prism/issues/897) and [PR #963](https://github.com/Yigder/Prism/pull/963).

## Changes
- Skip the system tray when Gamescope is detected, before probing AWT or composing DesktopTray.
- Closing the window quits when no usable tray exists, even with the keep-playing-in-tray preference enabled.
- Keep normal desktop behaviour, the existing application ID, keyring encryption, secret-tool helper, icon sizes and sandbox permissions from Preview 2.
- Add regression tests for Gamescope environment markers, normal KDE sessions and close behaviour.

This is a test build, not an official upstream release. Gamescope hardware testing is still required; controller navigation and explicit fullscreen support are outside this targeted fix.

## Install
Download the `.flatpak` from the GitHub Actions artifact (unzip first).
```sh
flatpak install --user --or-update ./Prism-1.9.2-Flatpak-Preview3-x86_64.flatpak
flatpak run io.github.chewygander.Prism
```
The app uses the Freedesktop 25.08 runtime. If already running, close Prism completely before installing. Your Flatpak app ID and private data are unchanged.

For Steam Gaming Mode, add the Flatpak as a non-Steam game from Desktop Mode. If the Gaming Mode environment markers are not propagated by the launcher, set its launch command to `flatpak run --env=XDG_CURRENT_DESKTOP=gamescope io.github.chewygander.Prism`. Only force that marker in Gaming Mode.

Test startup, playback, closing from Steam, and sign-in persistence after reopening; check ordinary KDE Desktop Mode still has its tray option. No Gamescope session or hardware has been tested by this branch's authors yet.

## Build from source

The Prism Flatpak Gamescope preview workflow builds the native Linux app with JDK 21, runs the focused LinuxRowsTest suite, produces a Flatpak and checks import into a clean repository. Matching source and dependency source packages are bundled in the artifact for redistribution.

Manual packaging: use the freshly built native archive and its SHA-256, with Flatpak CLI, ImageMagick, dpkg-deb, curl, and standard shell tools:
```sh
bash desktop/linux/flatpak/build-flatpak.sh /path/to/Prism-Linux-x86_64.tar.gz . "$(sha256sum /path/to/Prism-Linux-x86_64.tar.gz | cut -d' ' -f1)"
```
The helper package is pinned to Debian libsecret-tools 0.21.7-1; the workflow also includes its corresponding source and Debian packaging. Prism's GPL-3.0-or-later license and source revision are in the image. This unsigned, independent Flatpak is not on Flathub.
