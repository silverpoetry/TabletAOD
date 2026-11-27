"""Verify the public KernelSU ZIP and optionally write its SHA-256 sidecar."""

import argparse
import hashlib
import io
import os
from pathlib import Path
import re
import subprocess
import tempfile
from zipfile import ZipFile

PACKAGE = "com.silverpoetry.tabletAOD"
HOOK = "plugin.apk"
PUBLIC_FILES = {
    "module.prop", "customize.sh", "cache-transition.sh", "prepare.jar", HOOK,
    "control.sh", "boot-completed.sh", "uninstall.sh",
    "webroot/index.html", "webroot/style.css", "webroot/app.js",
    "system/product/etc/permissions/hyperos-lcd-aod.xml",
    "LICENSE", "NOTICE", "THIRD_PARTY_NOTICES.md",
}


def require(condition, message):
    if not condition:
        raise SystemExit(message)


def check_dex(path, dexdump, prefixes, entry):
    output = subprocess.check_output([dexdump, str(path)]).decode("utf-8", "replace")
    classes = set(re.findall(r"Class descriptor\s*:\s*'([^']+)'", output))
    require(entry in classes, f"Missing entry class {entry}")
    foreign = sorted(name for name in classes if not name.startswith(prefixes))
    require(not foreign, f"Unexpected DEX definitions in {path.name}: {foreign[:5]}")


def verify(archive, sdk, expected_cert):
    binaries = sdk / "build-tools/36.0.0"
    exe = ".exe" if os.name == "nt" else ""
    apksigner = binaries / ("apksigner.bat" if os.name == "nt" else "apksigner")
    with tempfile.TemporaryDirectory(prefix="tabletaod-check-") as temp, ZipFile(archive) as module:
        names = module.namelist()
        require(len(names) == len(PUBLIC_FILES) and set(names) == PUBLIC_FILES,
                f"Unexpected public ZIP contents: {sorted(set(names) ^ PUBLIC_FILES)}")
        require(module.testzip() is None, "Damaged ZIP entry")
        meta = dict(line.split("=", 1) for line in module.read("module.prop").decode().splitlines())
        require(meta["id"] == "hyperos_lcd_aod" and meta["author"] == "silverpoetry",
                "Unexpected KernelSU identity")
        require(archive.name == f"TabletAOD-v{meta['version']}.zip", "Version and filename differ")
        work = Path(temp)
        apk = work / "TabletAOD.apk"
        apk.write_bytes(module.read(HOOK))
        app_path = PACKAGE.replace(".", "/")
        with ZipFile(apk) as hook:
            require(hook.read("assets/xposed_init").decode().strip() == PACKAGE + ".Hook",
                    "Wrong LSPosed entry")
            payload = {n for n in hook.namelist() if not n.startswith("META-INF/")}
            require(payload == {"AndroidManifest.xml", "resources.arsc", "classes.dex", "assets/xposed_init"},
                    f"Unexpected plugin payload: {sorted(payload)}")
            (work / "hook.dex").write_bytes(hook.read("classes.dex"))
        with ZipFile(io.BytesIO(module.read("prepare.jar"))) as installer:
            require(installer.namelist() == ["classes.dex"], "Unexpected installer payload")
            (work / "installer.dex").write_bytes(installer.read("classes.dex"))
        dexdump = binaries / ("dexdump" + exe)
        check_dex(work / "hook.dex", dexdump, (f"L{app_path}/",), f"L{app_path}/Hook;")
        check_dex(work / "installer.dex", dexdump, (f"L{app_path}/install/", "Lcom/android/apksig/"),
                  f"L{app_path}/install/Prepare;")
        manifest = subprocess.check_output([binaries / ("aapt2" + exe), "dump", "badging", apk])
        identity = (f"package: name='{PACKAGE}' versionCode='{meta['versionCode']}' "
                    f"versionName='{meta['version']}'")
        require(identity.encode() in manifest, "Unexpected Android package or version")
        subprocess.run([binaries / ("zipalign" + exe), "-c", "4", apk], check=True)
        certs = subprocess.check_output([apksigner, "verify", "--print-certs", apk]).decode()
        hashes = re.findall(r"Signer #\d+ certificate SHA-256 digest: ([0-9a-fA-F]{64})", certs)
        require(len(hashes) == 1, "Expected exactly one APK signer")
        if expected_cert:
            require(hashes[0].lower() == expected_cert.lower().replace(":", ""), "Unexpected APK signer")
        print(f"{PACKAGE} {meta['version']} · signer SHA-256 {hashes[0]}")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("archive", type=Path)
    parser.add_argument("--sdk", type=Path, default=os.getenv("ANDROID_HOME") or os.getenv("ANDROID_SDK_ROOT"))
    parser.add_argument("--cert-sha256", help="Expected SHA-256 digest of the signing certificate")
    parser.add_argument("--write-checksum", action="store_true")
    args = parser.parse_args()
    if args.sdk is None:
        parser.error("set ANDROID_HOME or pass --sdk")
    verify(args.archive, args.sdk, args.cert_sha256)
    digest = hashlib.sha256(args.archive.read_bytes()).hexdigest()
    line = f"{digest}  {args.archive.name}"
    print(line)
    if args.write_checksum:
        args.archive.with_suffix(".zip.sha256").write_text(line + "\n", encoding="ascii", newline="\n")


if __name__ == "__main__":
    main()
