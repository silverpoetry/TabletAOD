# Changelog

## [0.9.0] - 2026-11-27

### Added

- 首个公开通用版，提供 HyperOS 4 平板的原生息屏设置、始终显示、全屏壁纸和「与锁屏一致」。
- 普通时钟和全屏息屏接入系统环境光控制器，沿用设备本身的息屏亮度曲线。
- 提供 KernelSU 通用 ZIP、SHA-256 校验文件、中英文说明和本地构建方法。

### Changed

- LSPosed 插件使用正式包名 `com.silverpoetry.tabletAOD` 和专用发布签名。KernelSU 模块 ID 继续使用 `hyperos_lcd_aod`，测试版用户需手动切换 LSPosed 插件。
- 公开分发采用用户自备息屏组件的方式。设备上的原厂文件只在安装时读取和处理。

[0.9.0]: https://github.com/silverpoetry/TabletAOD/releases/tag/v0.9.0
