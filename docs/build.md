# 从源码构建 / Build from source

需要 Python 3.10+、JDK 17+、Android SDK Platform 36、Build Tools 36.0.0 和只用于编译的 Xposed API 82。命令可在仓库根目录执行。Windows 可将示例路径换成绝对路径。

## Build the universal ZIP

1. Install JDK 17 or later, Python 3.10 or later and the two Android SDK packages listed above. Set `ANDROID_HOME` or pass `--sdk`.
2. Download `api-82.jar` from the upstream Xposed Maven repository. SHA-256 is `f48c635f1c7469fdec0e00ad2ea0b7a6b2f5b55065784a35b7ca3a84615e8e25`. [Xposed API 82](https://api.xposed.info/de/robv/android/xposed/api/82/api-82.jar)
3. Use an existing Android debug keystore at `~/.android/debug.keystore` or supply your own keystore. To make a new local signing identity, run the first command once and follow the password prompt.

~~~sh
keytool -genkeypair -keystore tabletaod-local.p12 -storetype PKCS12 -alias tabletaod -keyalg RSA -keysize 3072 -validity 10000 -dname "CN=TabletAOD Local"
python build.py --sdk /path/to/android-sdk --xposed-api /path/to/api-82.jar --keystore /path/to/tabletaod-local.p12
python tools/verify_release.py dist/TabletAOD-v0.9.0.zip --sdk /path/to/android-sdk --write-checksum
~~~

Without `--keystore`, the builder uses the standard Android debug keystore and password. With a private keystore, the signer prompts for the password. For noninteractive builds, `TABLETAOD_STORE_PASSWORD` supplies the store password to the signing tool through the environment.

## Local bundle / 私用挂载版

The default build produces the public universal ZIP. If you are entitled to use a compatible OEM component on your device, you can also produce a private mountable ZIP. Supply the APK from a path outside the repository.

~~~sh
python build.py --sdk /path/to/android-sdk --xposed-api /path/to/api-82.jar --keystore /path/to/tabletaod-local.p12 --aod-apk /path/to/your/component.apk
~~~

额外生成的 `TabletAOD-v0.9.0-local-bundled.zip` 含构建者提供的 APK。公开 Release 只选择通用 ZIP 与同名校验文件。发布校验器会检查 ZIP 清单、内层 APK、DEX 定义、包名、版本、对齐及签名。构建脚本和校验器适用于 Windows、Linux 和 macOS。

## Release identity

| Item | Value |
| --- | --- |
| Android package | `com.silverpoetry.tabletAOD` |
| KernelSU ID | `hyperos_lcd_aod` |
| Author | `silverpoetry` |
| APK signing certificate SHA-256 | `c1f5c039db44b4ff9b39e13252ebfa5b233f30602909965f1f6d60efb4c97bb4` |

The checksum beside each Release identifies that ZIP. The certificate fingerprint identifies the signer of the LSPosed APK inside it. To verify both locally, compare the ZIP checksum with its sidecar and pass the published fingerprint to the verifier.

~~~sh
python tools/verify_release.py dist/TabletAOD-v0.9.0.zip --sdk /path/to/android-sdk --cert-sha256 c1f5c039db44b4ff9b39e13252ebfa5b233f30602909965f1f6d60efb4c97bb4
~~~

CI builds with a temporary debug key. The release APK is signed separately with the project's dedicated private key. [Releases](https://github.com/silverpoetry/TabletAOD/releases)
