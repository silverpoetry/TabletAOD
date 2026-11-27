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

1. 准备 HyperOS 4、支持系统挂载的 KernelSU 和 LSPosed。使用手机版「息屏与锁屏编辑」时，把它的 APK 放进平板的 **Download**。当前组件已有息屏渲染服务，可以直接沿用。
2. 在 KernelSU 安装通用 ZIP。第一步选是否装载锁屏编辑，第二步选是否安装 TabletAOD 插件。**音量加选择，音量减跳过当前项。** [下载通用版](https://github.com/silverpoetry/TabletAOD/releases/latest)
3. 重启，在 LSPosed 启用 **TabletAOD**，勾选 **系统界面**（`com.android.systemui`）和 **息屏与锁屏编辑**（`com.miui.aod`），再重启一次。在模块 WebUI 点「打开系统设置」选择息屏样式和显示模式。

WebUI 显示当前锁屏编辑版本、渲染服务和两个作用域的加载结果。可以更换 APK、开关强制装载、卸载或重新安装插件。选中的文件由模块保存，导入后可以删除 Download 中的原件。旧版冲突只在安装时检测到才提示。[升级和卸载](docs/installation.md)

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
