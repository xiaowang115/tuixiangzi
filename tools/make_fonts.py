#!/usr/bin/env python3
"""Subset the two OFL fonts to the glyphs this game actually draws, keeping the APK lean."""
import os
import subprocess
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
BUILD_TOOLS = ROOT / ".buildtools"
sys.path.insert(0, str(BUILD_TOOLS))
from fontTools.ttLib import TTFont  # noqa: E402

SRC = ROOT / "fonts"
OUT = ROOT / "app" / "src" / "main" / "assets" / "fonts"
OUT.mkdir(parents=True, exist_ok=True)

chars = set(chr(c) for c in range(32, 127))
chars.update("　、。·ˉˇ¨〃々—～‖…‘’“”〔〕〈〉《》「」『』〖〗【】±×÷∶∧∨∑∏∪∩∈∷√⊥∥∠⌒⊙∫∮≡≌≈∽∝≠≮≯≤≥∞∵∴♂♀°′″℃＄¤￠￡‰§№☆★○●◎◇◆□■△▲※→←↑↓〓！＂＃＄％＆＇（）＊＋，－．／：；＜＝＞？＠［＼］＾＿｀｛｜｝￣")
chars.update("零一二三四五六七八九十百千万廿卅两")
chars.update("ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789")

for path in list((ROOT / "app" / "src" / "main" / "java").rglob("*.java")) + [ROOT / "app" / "src" / "main" / "assets" / "levels.json"]:
    chars.update(path.read_text(encoding="utf-8"))
chars.discard("\r")
chars.discard("\n")
chars.discard("\t")

chars_file = ROOT / "tools" / "font_chars.txt"
chars_file.write_text("".join(sorted(chars)), encoding="utf-8")

jobs = [
    ("NotoSerifSC-Bold.ttf", "display.ttf"),
    ("LXGWWenKai-Regular.ttf", "body.ttf"),
]
for src_name, dst_name in jobs:
    src = SRC / src_name
    dst = OUT / dst_name
    cmd = [
        sys.executable, "-m", "fontTools.subset", str(src),
        f"--text-file={chars_file}", f"--output-file={dst}",
        "--layout-features=*", "--glyph-names", "--symbol-cmap", "--legacy-cmap",
        "--notdef-glyph", "--notdef-outline", "--recommended-glyphs",
        "--name-IDs=*", "--name-legacy", "--name-languages=*",
        "--drop-tables+=DSIG",
    ]
    env = dict(os.environ)
    env["PYTHONPATH"] = str(BUILD_TOOLS)
    subprocess.run(cmd, check=True, env=env)
    f = TTFont(str(dst))
    cmap = f.getBestCmap()
    missing = sorted(ch for ch in chars if ord(ch) not in cmap and ch not in "\r\n\t")
    print(f"{dst_name}: {dst.stat().st_size/1024:.1f} KB, glyphs={len(cmap)}, missing={len(missing)}")
    print("  missing sample:", "".join(missing[:100]))

# Font licenses travel with the fonts inside the APK.
import requests  # noqa: E402
license_dir = ROOT / "app" / "src" / "main" / "assets" / "licenses"
license_dir.mkdir(parents=True, exist_ok=True)
sources = {
    "noto_serif_sc_OFL.txt": "https://raw.githubusercontent.com/google/fonts/main/ofl/notoserifsc/OFL.txt",
    "lxgw_wenkai_OFL.txt": "https://raw.githubusercontent.com/lxgw/LxgwWenKai/main/OFL.txt",
}
old_license = license_dir / "zcool_xiaowei_OFL.txt"
if old_license.exists():
    old_license.unlink()
for name, url in sources.items():
    try:
        r = requests.get(url, timeout=30)
        if r.status_code == 200 and len(rcontent := r.content) > 500:
            (license_dir / name).write_bytes(rcontent)
            print("license", name, len(rcontent))
        else:
            print("license download skipped", name, r.status_code, len(r.content))
    except Exception as e:
        print("license download error", name, e)
