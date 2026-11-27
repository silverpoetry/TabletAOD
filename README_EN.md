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

1. Use HyperOS 4, KernelSU with systemless mounts, and LSPosed. Put a compatible phone lock screen editor APK in the tablet’s **Download** folder if the stock component lacks an AOD rendering service.
2. Flash the universal ZIP in KernelSU. The first prompt offers to mount the editor. The second offers to install the TabletAOD plugin. **Volume Up** selects the item. **Volume Down** skips it. [Latest release](https://github.com/silverpoetry/TabletAOD/releases/latest)
3. Reboot, enable **TabletAOD** in LSPosed, select **System UI** (`com.android.systemui`) and **AOD / lock screen editor** (`com.miui.aod`), then reboot. Open the system AOD settings from the module WebUI.

The WebUI shows the active component version, rendering service and responses from each running hook scope. It can select a Download APK, switch its mount, and install or remove the plugin. Once imported, the editor is stored in the module. A separately installed Android application update can take priority over the mounted system copy. The dashboard shows which version Android is using.

For a local bundle, supply the editor when building. The first prompt then offers the included APK. Both variants share the dashboard and plugin. Uninstall older development modules and their plugins and reboot before moving to this version. [Build options](docs/build.md)

## Compatibility

The installer reads the ROM's device codename. Feature availability depends on SystemUI, the AOD component and the ambient light or attention sensors. LCD pixels share a backlight, so a clock on a dark background still lights the panel.

Development builds were exercised on the Xiaomi Pad 6S Pro 12.4 and REDMI K Pad. Both ROMs resolved the localized AOD brightness feature and their native curves. Full-screen AOD responded to real ambient light on the REDMI K Pad. An end-to-end plain-clock test with the public signing identity is still pending. [Display behavior and measurements](docs/display.md)

## License

TabletAOD is an independent project maintained by silverpoetry. The original source and diagram are licensed under Apache License 2.0. Vendor components, artwork and trademarks remain subject to their respective owners' terms. [License](LICENSE) · [Third-party notices](THIRD_PARTY_NOTICES.md)
