"""Build the public TabletAOD ZIP and an optional local bundle."""

import argparse
import os
from pathlib import Path
import shutil
import subprocess
import tempfile
import zipfile


ROOT = Path(__file__).resolve().parent
MODULE = ROOT / "module"
INSTALLER = ROOT / "installer/src/main/java"
HOOK = ROOT / "hook/src/main"
HOOK_APK_PATH = "plugin.apk"
MODULE_FILES = (
    "module.prop",
    "customize.sh",
    "cache-transition.sh",
    "control.sh",
    "boot-completed.sh",
    "uninstall.sh",
    "webroot/index.html",
    "webroot/style.css",
    "webroot/app.js",
    "system/product/etc/permissions/hyperos-lcd-aod.xml",
)


def run(*command):
    subprocess.run([str(arg) for arg in command], check=True)


def binary(build_tools, name):
    return build_tools / (name + (".exe" if os.name == "nt" else ""))


def script(build_tools, name):
    return build_tools / (name + (".bat" if os.name == "nt" else ""))


def compile_dex(work, sources, dependency, output, build_tools, android, bundle=False):
    classes = work / "classes"
    classes.mkdir(parents=True)
    classpath = os.pathsep.join(map(str, (android, dependency)))
    run("javac", "--release", 11, "-encoding", "UTF-8", "-classpath", classpath,
        "-d", classes, *sorted(sources.rglob("*.java")))
    dependencies = [dependency] if bundle else ["--classpath", dependency]
    run(script(build_tools, "d8"), "--min-api", 28, "--lib", android,
        "--output", output, *dependencies, *sorted(classes.rglob("*.class")))


def build_prepare(work, output, build_tools, android):
    work.mkdir()
    apksig = work / "apksig.jar"
    with zipfile.ZipFile(build_tools / "lib/apksigner.jar") as sdk_jar:
        with zipfile.ZipFile(apksig, "w") as library:
            for name in sdk_jar.namelist():
                if name.startswith("com/android/apksig/") and name.endswith(".class"):
                    library.writestr(name, sdk_jar.read(name))
    compile_dex(work, INSTALLER, apksig, output, build_tools, android, bundle=True)


def build_hook(work, output, build_tools, android, metadata, xposed_api, keystore):
    dex = work / "dex"
    dex.mkdir(parents=True)
    compile_dex(work, HOOK / "java", xposed_api, dex, build_tools, android)
    aapt = binary(build_tools, "aapt2")
    # Windows aapt2 may fail to open resource directories under a Unicode project path.
    shutil.copytree(HOOK / "res", work / "res")
    shutil.copyfile(HOOK / "AndroidManifest.xml", work / "AndroidManifest.xml")
    resources = work / "resources.zip"
    run(aapt, "compile", "--dir", work / "res", "-o", resources)
    unsigned = work / "unsigned.apk"
    run(aapt, "link", "-I", android, "--manifest", work / "AndroidManifest.xml",
        "--version-code", metadata["versionCode"], "--version-name", metadata["version"],
        "-o", unsigned, resources)
    with zipfile.ZipFile(unsigned, "a") as apk:
        apk.write(dex / "classes.dex", "classes.dex")
        apk.write(HOOK / "assets/xposed_init", "assets/xposed_init")

    aligned = work / "aligned.apk"
    run(binary(build_tools, "zipalign"), "-f", 4, unsigned, aligned)
    signing = ["--ks", keystore] if keystore else [
        "--ks", Path.home() / ".android/debug.keystore", "--ks-pass", "pass:android"
    ]
    if keystore and os.environ.get("TABLETAOD_STORE_PASSWORD"):
        signing.extend(["--ks-pass", "env:TABLETAOD_STORE_PASSWORD"])
    run(script(build_tools, "apksigner"), "sign", *signing,
        "--v4-signing-enabled", "false", "--out", output, aligned)


def write_module(target, prepare, hook, aod=None):
    with tempfile.TemporaryDirectory(dir=target.parent) as temp:
        output = Path(temp) / target.name
        with zipfile.ZipFile(output, "w", zipfile.ZIP_DEFLATED, compresslevel=5) as package:
            for name in MODULE_FILES:
                package.write(MODULE / name, name)
            package.write(prepare, "prepare.jar")
            package.write(hook, HOOK_APK_PATH)
            for name in ("LICENSE", "NOTICE", "THIRD_PARTY_NOTICES.md"):
                package.write(ROOT / name, name)
            if aod is not None:
                package.write(aod, "aod.apk")
        output.replace(target)
    print(target)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--sdk", type=Path,
                        default=os.environ.get("ANDROID_HOME") or os.environ.get("ANDROID_SDK_ROOT"))
    parser.add_argument("--xposed-api", type=Path, required=True, help="Path to Xposed api-82.jar")
    parser.add_argument("--aod-apk", type=Path, help="Also build a local bundle with a user-supplied AOD APK")
    parser.add_argument("--keystore", type=Path, help="Signing key for the LSPosed APK")
    parser.add_argument("--out", type=Path, default=ROOT / "dist")
    args = parser.parse_args()
    if args.sdk is None:
        parser.error("set ANDROID_HOME or pass --sdk")

    metadata = dict(line.split("=", 1) for line in (MODULE / "module.prop").read_text(
        encoding="utf-8").splitlines())
    build_tools = args.sdk / "build-tools/36.0.0"
    android = args.sdk / "platforms/android-36/android.jar"
    name = f"TabletAOD-v{metadata['version']}"
    args.out.mkdir(parents=True, exist_ok=True)

    with tempfile.TemporaryDirectory(prefix="hyperos-lcd-aod-") as temp:
        work = Path(temp)
        prepare = work / "prepare.jar"
        hook = work / "hook.apk"
        build_prepare(work / "installer", prepare, build_tools, android)
        build_hook(work / "hook", hook, build_tools, android, metadata, args.xposed_api, args.keystore)
        write_module(args.out / f"{name}.zip", prepare, hook)
        if args.aod_apk:
            write_module(args.out / f"{name}-local-bundled.zip", prepare, hook, args.aod_apk)


if __name__ == "__main__":
    main()
