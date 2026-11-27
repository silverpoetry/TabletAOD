# TabletAOD

![TabletAOD](docs/assets/tabletaod.svg)

[English](README_EN.md) · [安装、升级与卸载](docs/installation.md) · [亮度与兼容性](docs/display.md) · [从源码构建](docs/build.md) · [更新记录](CHANGELOG.md)

[![CI](https://github.com/silverpoetry/TabletAOD/actions/workflows/ci.yml/badge.svg)](https://github.com/silverpoetry/TabletAOD/actions/workflows/ci.yml)
[![Release](https://img.shields.io/github/v/release/silverpoetry/TabletAOD)](https://github.com/silverpoetry/TabletAOD/releases)
[![License](https://img.shields.io/badge/license-Apache--2.0-blue)](LICENSE)

TabletAOD 让 HyperOS 4 平板使用系统的息屏设置、时钟和锁屏样式。使用 LCD 时，模块让面板在息屏期间保持可绘制，再由系统根据环境光调整背光。锁屏样式、时钟内容和全屏壁纸由设备上的「息屏与锁屏编辑」绘制。

## 能做什么

| 功能 | 实际行为 |
| --- | --- |
| 息屏时长 | 使用系统原有的限时、始终显示等模式，保留用户在设置中选定的模式。 |
| 全屏和「与锁屏一致」 | 在支持的样式上沿用锁屏外观，适配双击切换时的壁纸缩放和横屏淡出。 |
| 自动亮度 | 普通时钟与全屏息屏都可使用原厂环境光曲线。系统按各自面板的标定值换算背光。 |
| 智能显示 | 具备注视感知硬件和系统服务的 ROM 可以使用原厂智能显示。智能显示超时后，LCD 可以关闭背光。 |

## 安装

1. 准备 HyperOS 4、具备系统文件挂载能力的 KernelSU，以及能对系统应用生效的 LSPosed。通过有权使用的来源，在设备上准备含息屏渲染插件的 `com.miui.aod`。
2. 从 Release 下载 `TabletAOD-v0.9.0.zip` 和同名 `.sha256`，核对摘要后在 KernelSU 中安装 ZIP。安装器会分别询问是否已装好息屏组件、是否会手动启用 LSPosed 插件。每次按音量加确认，音量减退出。[下载公开版](https://github.com/silverpoetry/TabletAOD/releases/latest)
3. 重启，在 LSPosed 启用 **TabletAOD**，勾选 **系统界面**（`com.android.systemui`）和 **息屏与锁屏编辑**（`com.miui.aod`，部分 ROM 显示为「锁屏编辑」）。再次重启，在系统设置搜索「息屏显示」。
4. 从测试版升级时，在 LSPosed 关闭原来的 HyperOS LCD AOD、Sheng LCD AOD 或 Turner LCD AOD。KernelSU 会沿用同一模块 ID。降级安装受限、沿用已有组件和卸载恢复见[安装指南](docs/installation.md)。

## 兼容性与验证

安装器检查 HyperOS 4，按 ROM 上报的机型代号查找配置。具体选项取决于 ROM 的 SystemUI、息屏组件和传感器。LCD 在黑底上显示时钟时也需要点亮整块背光，暗室黑位和耗电会与 OLED 有差别。

小米平板 6S Pro 12.4 和 REDMI K Pad 的开发版本做过原生息屏联动测试。两台 ROM 均已验证能读取普通时钟自动亮度开关和息屏曲线，REDMI K Pad 也记录到了全屏息屏随真实光照变化。公开包换用了正式包名和签名，普通时钟的明暗切换仍待这份签名包的实机回归。[验证范围与曲线数据](docs/display.md)

## 项目与许可

| 目录 | 内容 |
| --- | --- |
| [module](module) | KernelSU 安装脚本、升级缓存处理和系统权限声明 |
| [installer](installer) | 在设备上读取并更新当前 ROM 的功能配置和资源覆层 |
| [hook](hook) | LSPosed 插件、LCD 显示状态和壁纸过渡适配 |
| [tools](tools) | 公开 ZIP 的清单、插件签名和入口校验 |

**TabletAOD 是 silverpoetry 维护的独立项目。** 项目代码和原创示意图使用 Apache License 2.0。小米系统组件、壁纸、字体和商标由各自权利人管理。公开 ZIP 仅提供适配代码、必要配置及开源依赖，原厂息屏组件由使用者依其适用条款自行取得。[项目许可证](LICENSE) · [第三方声明](THIRD_PARTY_NOTICES.md)
