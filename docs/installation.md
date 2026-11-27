# 安装、升级与卸载

## 安装

1. 在 HyperOS 4 平板上准备 KernelSU、系统挂载实现和 LSPosed。需要手机版「息屏与锁屏编辑」时，将自己取得的 `com.miui.aod` APK 放入平板的 **Download**。有多个版本时，将要用的文件命名为 `MIUIAod.apk`，或在安装后去 WebUI 选择。
2. 刷入通用 ZIP。第一步按音量加，模块会保存并挂载所选组件。音量减沿用当前系统组件。自行构建的内置版在这一步询问是否装载随包 APK。
3. 第二步按音量加安装 TabletAOD 的 LSPosed 插件，按音量减跳过。重启后到 LSPosed 打开插件总开关，勾选「系统界面」和「息屏与锁屏编辑」，再重启。[通用版下载](https://github.com/silverpoetry/TabletAOD/releases/latest)

## WebUI

在 KernelSU 的 TabletAOD 卡片打开 WebUI。「息屏与锁屏编辑」显示 Android 当前加载的版本，以及它是否提供息屏渲染服务。

- **选择 APK** 可以浏览内部共享存储和已挂载的外置存储。选择后模块保存一份副本，可以删除 Download 中的原件。强制装载开启时，更换 APK 会在下次重启时生效。
- **强制装载** 将保存的组件放在 ROM 的系统 APK 路径。关闭并重启后恢复系统组件。若 Android 仍优先使用单独安装的应用更新，面板会标明「Android 应用更新」。需要切换到挂载版本时，可在应用信息中卸载更新后重启。
- **LSPosed 插件** 可以单独卸载或重新安装，重启后生效。重新安装后请在 LSPosed 核对作用域。
- **息屏功能** 分别列出 ROM 配置和当前进程匹配到的方法。打开息屏设置后刷新，可以看到锁屏编辑进程的回报；双击锁屏过渡后刷新，可以查看壁纸缩放是否执行。注视感知配置表示 ROM 开放了该入口，镜头和传感器是否实际识别到人需要实机测试。

## 升级与卸载

从 0.9 或更早的测试版升级，先卸载旧 KernelSU 模块及单独安装的旧 AOD 插件并重启。1.0 起可从同一模块直接更新。模块开启时选择了系统原有的息屏模式、全屏或锁屏样式，这些偏好由 HyperOS 保存。

卸载 TabletAOD 并重启后，系统分区挂载和随模块安装的 LSPosed 插件一并移除。其他来源安装的小米锁屏编辑更新仍由 Android 管理。

## 核对下载

同一条 Release 附有 SHA-256 文件。在下载目录运行以下命令。

~~~sh
sha256sum -c TabletAOD-v1.0.1.zip.sha256
~~~

Windows 可使用 `Get-FileHash .\TabletAOD-v1.0.1.zip -Algorithm SHA256`，与同名校验文件比对。
