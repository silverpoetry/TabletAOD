# TabletAOD

![TabletAOD](docs/assets/tabletaod.svg)

[简体中文](README.md) · [Releases](https://github.com/silverpoetry/TabletAOD/releases) · [Build from source](docs/build.md) · [Changelog](CHANGELOG.md)

[![CI](https://github.com/silverpoetry/TabletAOD/actions/workflows/ci.yml/badge.svg)](https://github.com/silverpoetry/TabletAOD/actions/workflows/ci.yml)
[![Release](https://img.shields.io/github/v/release/silverpoetry/TabletAOD)](https://github.com/silverpoetry/TabletAOD/releases)
[![License](https://img.shields.io/badge/license-Apache--2.0-blue)](LICENSE)

TabletAOD brings the native HyperOS 4 always-on display (AOD) to tablets. The installed Xiaomi lock screen and AOD component draws the clock and wallpaper. On LCD panels the module keeps the screen drawable during doze and lets the system choose the backlight level.

## Features

- Use the system's timed and always-on display modes, full-screen wallpaper and lock screen style matching.
- Run the plain clock and full-screen AOD through the native ambient light controller. Each device uses its own lux curve and panel calibration.
- Keep wallpaper scaling aligned during a double-tap transition. Smart display can turn the LCD backlight off after its timeout. Gaze detection depends on the ROM and hardware.

## Install

1. Use HyperOS 4 with KernelSU, working systemless mounts and LSPosed. Obtain a compatible `com.miui.aod` with the rendering plugin from a source you are entitled to use. Install it on the device first.
2. Download the module ZIP and its `.sha256` sidecar from Releases. Compare the SHA-256 checksum, then install the ZIP in KernelSU. Use **Volume Up** to confirm each of the two prompts about the AOD component and manual LSPosed activation. **Volume Down** cancels the installation. [Latest release](https://github.com/silverpoetry/TabletAOD/releases/latest)
3. Reboot, enable **TabletAOD** in LSPosed, and select **System UI** (`com.android.systemui`) and **AOD / lock screen editor** (`com.miui.aod`). Reboot again and search for always-on display in Settings.
4. When upgrading from a development build, disable the old HyperOS LCD AOD, Sheng LCD AOD or Turner LCD AOD hook. The KernelSU module ID remains `hyperos_lcd_aod`. Uninstall the module through KernelSU and reboot to restore the ROM files. A separately installed AOD application update can be managed through Android app settings.

If Android rejects a compatible component as a downgrade, the build script supports a local bundle made with a lawfully obtained APK. Redistribution of that bundle requires rights to distribute the included component. [Build options](docs/build.md)

## Compatibility

The installer reads the ROM's device codename. Feature availability depends on SystemUI, the AOD component and the ambient light or attention sensors. LCD pixels share a backlight, so a clock on a dark background still lights the panel.

Development builds were exercised on the Xiaomi Pad 6S Pro 12.4 and REDMI K Pad. Both ROMs resolved the localized AOD brightness feature and their native curves. Full-screen AOD responded to real ambient light on the REDMI K Pad. An end-to-end plain-clock test with the public signing identity is still pending. [Display behavior and measurements](docs/display.md)

## License

TabletAOD is an independent project maintained by silverpoetry. The original source and diagram are licensed under Apache License 2.0. Vendor components, artwork and trademarks remain subject to their respective owners' terms. [License](LICENSE) · [Third-party notices](THIRD_PARTY_NOTICES.md)
