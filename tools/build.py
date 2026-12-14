#!/usr/bin/env python3
"""Build, align, sign and verify the self-contained release APK using the local SDK."""
import os
import shutil
import subprocess
import sys
import zipfile
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
APP = ROOT / "app" / "src" / "main"
BUILD = ROOT / "build"
GEN = BUILD / "gen"
CLASSES = BUILD / "classes"
DEX = BUILD / "dex"
DIST = ROOT.parent / "dist"

SDK = Path(os.environ.get("ANDROID_HOME") or os.environ.get("ANDROID_SDK_ROOT")
           or Path.home() / "AppData" / "Local" / "Android" / "Sdk")
JAVA_HOME = Path(os.environ.get("JAVA_HOME") or r"C:\Users\Leo\.jdks\ms-17.0.15")
JAVA = JAVA_HOME / "bin" / "java.exe"
JAVAC = JAVA_HOME / "bin" / "javac.exe"
JAR = JAVA_HOME / "bin" / "jar.exe"
KEYTOOL = JAVA_HOME / "bin" / "keytool.exe"

BUILD_TOOLS = SDK / "build-tools"
bt_candidates = sorted([p for p in BUILD_TOOLS.iterdir() if p.is_dir()],
                       key=lambda p: [int(x) for x in p.name.split(".") if x.isdigit()], reverse=True)
BT = next((p for p in bt_candidates if (p / "aapt2.exe").exists() and (p / "lib" / "d8.jar").exists()),
          bt_candidates[0])
ANDROID_JAR = SDK / "platforms" / "android-35" / "android.jar"
AAPT2 = BT / "aapt2.exe"
ZIPALIGN = BT / "zipalign.exe"
D8_JAR = BT / "lib" / "d8.jar"
APKSIGNER_JAR = BT / "lib" / "apksigner.jar"

KS = ROOT / "signing" / "woodbox-release.jks"
KS_PASS = "woodbox-release-2026"
KS_ALIAS = "woodbox"
FINAL_APK = DIST / "推箱子.apk"


def run(cmd, cwd=None):
    print(">", " ".join(str(x) for x in cmd))
    subprocess.run([str(x) for x in cmd], cwd=cwd, check=True)


def fresh(path):
    if path.exists():
        shutil.rmtree(path)
    path.mkdir(parents=True, exist_ok=True)


def main():
    for p in (ANDROID_JAR, AAPT2, ZIPALIGN, D8_JAR, APKSIGNER_JAR, JAVA, JAVAC, JAR, KEYTOOL):
        if not p.exists():
            raise SystemExit(f"Missing build dependency: {p}")
    print(f"SDK: {SDK}\nBuild tools: {BT}\nJava: {JAVA_HOME}")
    fresh(BUILD)
    GEN.mkdir(parents=True, exist_ok=True)
    CLASSES.mkdir(parents=True, exist_ok=True)
    DEX.mkdir(parents=True, exist_ok=True)
    DIST.mkdir(parents=True, exist_ok=True)

    res_zip = BUILD / "resources.zip"
    run([AAPT2, "compile", "--dir", APP / "res", "-o", res_zip])

    unsigned = BUILD / "app-unsigned.apk"
    run([AAPT2, "link", "-o", unsigned, "-I", ANDROID_JAR,
         "--manifest", APP / "AndroidManifest.xml", "--java", GEN,
         "--auto-add-overlay", "-A", APP / "assets", res_zip])

    sources = sorted((APP / "java").rglob("*.java"))
    r_java = sorted(GEN.rglob("R.java"))
    classpath = os.pathsep.join([str(ANDROID_JAR)])
    run([JAVAC, "-encoding", "UTF-8", "-source", "8", "-target", "8",
         "-bootclasspath", ANDROID_JAR, "-classpath", classpath,
         "-d", CLASSES, *sources, *r_java])

    classes_jar = BUILD / "classes.jar"
    run([JAR, "cf", classes_jar, "-C", CLASSES, "."])
    run([JAVA, "-cp", D8_JAR, "com.android.tools.r8.D8", "--release",
         "--min-api", "23", "--lib", ANDROID_JAR, "--output", DEX, classes_jar])
    dex_file = DEX / "classes.dex"
    if not dex_file.exists():
        raise SystemExit("D8 did not produce classes.dex")

    # Add the dex without rewriting aapt2's carefully stored resource table.
    with zipfile.ZipFile(unsigned, "a", compression=zipfile.ZIP_DEFLATED) as z:
        z.write(dex_file, "classes.dex")

    aligned = BUILD / "app-aligned.apk"
    run([ZIPALIGN, "-p", "-f", "4", unsigned, aligned])

    if not KS.exists():
        run([KEYTOOL, "-genkeypair", "-v", "-keystore", KS, "-alias", KS_ALIAS,
             "-keyalg", "RSA", "-keysize", "2048", "-validity", "10000",
             "-storepass", KS_PASS, "-keypass", KS_PASS,
             "-dname", "CN=Woodbox Studio, OU=Games, O=Woodbox, L=Chengdu, ST=Sichuan, C=CN"])

    tmp_signed = BUILD / "app-signed.apk"
    run([JAVA, "-cp", APKSIGNER_JAR, "com.android.apksigner.ApkSignerTool", "sign",
         "--ks", KS, "--ks-key-alias", KS_ALIAS,
         "--ks-pass", "pass:" + KS_PASS, "--key-pass", "pass:" + KS_PASS,
         "--out", tmp_signed, aligned])

    for old in DIST.glob("*.apk"):
        old.unlink()
    shutil.copy2(tmp_signed, FINAL_APK)

    run([JAVA, "-cp", APKSIGNER_JAR, "com.android.apksigner.ApkSignerTool", "verify",
         "--verbose", "--print-certs", FINAL_APK])
    run([AAPT2, "dump", "badging", FINAL_APK])
    size_mb = FINAL_APK.stat().st_size / (1024 * 1024)
    print(f"\nAPK ready: {FINAL_APK}  ({size_mb:.2f} MB)")
    return 0


if __name__ == "__main__":
    sys.exit(main())
