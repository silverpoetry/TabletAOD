# Changelog

## [1.0.1] - 2026-11-27

- 修复 WebUI 查询息屏开关和 LSPosed 进程状态时的命令失败。「始终显示」和「与锁屏一致」从 SystemUI 确认息屏适配，打开锁屏编辑后可同时看到设置页的匹配状态。
- 选择 APK 时可浏览内部共享存储和已挂载的外置存储。

## [1.0.0] - 2026-11-27

- 通用版从 Download 导入手机版锁屏编辑，私用版可装载随包 APK。两版共用后续安装步骤和 WebUI。
- 新增 KernelSU WebUI，显示锁屏编辑版本、渲染服务、SystemUI 和锁屏编辑的插件回报，可更换组件、切换挂载及卸载插件。
- 安装器只在发现旧模块或旧插件时报告冲突。支持系统设置直接进入平板息屏页的入口，壁纸逐帧适配可识别兼容的方法重载。

## [0.9.0] - 2026-11-27

### Added

- 首个公开通用版，提供 HyperOS 4 平板的原生息屏设置、始终显示、全屏壁纸和「与锁屏一致」。
- 普通时钟和全屏息屏接入系统环境光控制器，沿用设备本身的息屏亮度曲线。
- 提供 KernelSU 通用 ZIP、SHA-256 校验文件、中英文说明和本地构建方法。

### Changed

- LSPosed 插件使用正式包名 `com.silverpoetry.tabletAOD` 和专用发布签名。KernelSU 模块 ID 继续使用 `hyperos_lcd_aod`，测试版用户需手动切换 LSPosed 插件。
- 公开分发采用用户自备息屏组件的方式。设备上的原厂文件只在安装时读取和处理。

[0.9.0]: https://github.com/silverpoetry/TabletAOD/releases/tag/v0.9.0

[1.0.0]: https://github.com/silverpoetry/TabletAOD/releases/tag/v1.0.0

[1.0.1]: https://github.com/silverpoetry/TabletAOD/releases/tag/v1.0.1
