#!/usr/bin/env python3
"""Build Font Picker: the signed app, its NEMESIS package and the package for an install USB drive, into dist."""
import argparse
import os
from pathlib import Path
import re
import shutil
import subprocess
import sys
import zipfile

ROOT = Path(__file__).resolve().parent
# Not in git. NEMESIS updates an installed app only with one signed by the same key.
KEYSTORE = ROOT / "keys/fontpicker.keystore"
KEY = "fontpicker"
# NEMESIS refuses a package with a longer text.
LIMITS = {"short-desc": 64, "changelog": 64, "detailed-desc": 256}


def run(*args, **options):
    return subprocess.run([str(arg) for arg in args], check=True, **options)


def package_version():
    """The one place for the version is package/NEMESIS.data; Android's version code follows from it."""
    data = (ROOT / "package/NEMESIS.data").read_text(encoding="utf-8")
    for key, limit in LIMITS.items():
        length = len(re.search(rf'^{key}="(.*)"$', data, re.MULTILINE).group(1))
        if length > limit:
            sys.exit(f"{key} in package/NEMESIS.data has {length} characters, NEMESIS takes {limit}.")
    major, minor, patch = map(int, re.search(r"^package-version=(\d+)\.(\d+)\.(\d+)$", data, re.MULTILINE).groups())
    return f"{major}.{minor}.{patch}", major * 10000 + minor * 100 + patch


def pack(target, files):
    """Scripts can be run and have Unix line ends, wherever this was built."""
    with zipfile.ZipFile(target, "w", zipfile.ZIP_DEFLATED) as archive:
        for name, source in files.items():
            content = source.read_bytes() if isinstance(source, Path) else source.encode()
            script = name.endswith(".sh")
            if script and b"\r" in content:
                sys.exit(f"{name} has Windows line ends.")
            entry = zipfile.ZipInfo(name)
            entry.create_system = 3
            entry.external_attr = (0o100755 if script else 0o100644) << 16
            entry.compress_type = zipfile.ZIP_DEFLATED
            archive.writestr(entry, content)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--sdk", type=Path, default=os.environ.get(
        "ANDROID_HOME", r"C:\Program Files (x86)\Android\android-sdk"))
    parser.add_argument("--jdk", type=Path, default=os.environ.get(
        "JAVA_HOME", r"C:\Program Files\Android\openjdk\jdk-21.0.13.1"))
    parser.add_argument("--platform", default="android-36")
    parser.add_argument("--build-tools", default="36.1.0")
    parser.add_argument("--new-key", action="store_true", help="make a signing key of your own, if there is none")
    args = parser.parse_args()

    version, code = package_version()
    exe = ".exe" if os.name == "nt" else ""
    java, javac, keytool = [args.jdk / "bin" / (name + exe) for name in ("java", "javac", "keytool")]
    tools = args.sdk / "build-tools" / args.build_tools
    aapt, zipalign = [tools / (name + exe) for name in ("aapt", "zipalign")]
    android = args.sdk / "platforms" / args.platform / "android.jar"

    if not KEYSTORE.is_file():
        if not args.new_key:
            sys.exit(f"{KEYSTORE} is missing. Put the key of the earlier releases there, or pass --new-key.")
        KEYSTORE.parent.mkdir(exist_ok=True)
        run(keytool, "-genkeypair", "-keystore", KEYSTORE, "-storepass", KEY, "-keypass", KEY, "-alias", KEY,
            "-keyalg", "RSA", "-keysize", "2048", "-validity", "10000", "-dname", "CN=Font Picker")

    build = ROOT / "build"
    shutil.rmtree(build, ignore_errors=True)
    classes = build / "classes"
    classes.mkdir(parents=True)
    unsigned = build / "unsigned.apk"
    run(aapt, "package", "-f", "-M", ROOT / "app/AndroidManifest.xml", "-S", ROOT / "app/res", "-I", android,
        "-J", build, "-F", unsigned, "--version-code", code, "--version-name", version)
    run(javac, "-encoding", "UTF-8", "-source", "8", "-target", "8", "-Xlint:-options", "-bootclasspath",
        f"{android}{os.pathsep}{tools / 'core-lambda-stubs.jar'}", "-d", classes,
        build / "R.java", *sorted((ROOT / "app/src").rglob("*.java")))
    run(java, "-cp", tools / "lib/d8.jar", "com.android.tools.r8.D8", "--release", "--min-api", "19", "--lib", android,
        "--output", build, *sorted(classes.rglob("*.class")))
    with zipfile.ZipFile(unsigned, "a", zipfile.ZIP_DEFLATED) as archive:
        archive.write(build / "classes.dex", "classes.dex")

    dist = ROOT / "dist"
    dist.mkdir(exist_ok=True)
    aligned, apk = build / "aligned.apk", build / "FontPicker.apk"
    run(zipalign, "-f", "4", unsigned, aligned)
    signer = [java, "-jar", tools / "lib/apksigner.jar"]
    run(*signer, "sign", "--ks", KEYSTORE, "--ks-pass", f"pass:{KEY}", "--ks-key-alias", KEY,
        "--min-sdk-version", "19", "--v4-signing-enabled", "false", "--out", apk, aligned)
    certificate = run(*signer, "verify", "--print-certs", "--min-sdk-version", "19", apk, capture_output=True, text=True)
    print("Signed with", re.search(r"SHA-256 digest: (\w+)", certificate.stdout).group(1))

    files = {path.relative_to(ROOT / "package").as_posix(): path
             for path in sorted((ROOT / "package").rglob("*")) if path.is_file()}
    package = dist / f"font-picker-{version}.zip"
    pack(package, {**files, "app/FontPicker.apk": apk})
    inside = "packages/" + package.name
    pack(dist / f"Font-Picker-{version}-USB.zip",
         {"NEMESIS.data": f"[nemesis]\nversion=1.0\ntype=install\npath={inside}\n", inside: package})
    print(f"Built Font Picker {version} in {dist}")


if __name__ == "__main__":
    main()
