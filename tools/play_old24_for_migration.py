#!/usr/bin/env python3
"""On the still-installed v1.1.0 build, finish all 24 original levels via keyboard input.
The following upgrade to v1.2.0 is then used to verify the automatic unlock migration."""
import json
import os
import subprocess
import time
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parent.parent
ADB = Path(os.environ.get("ANDROID_HOME", r"C:\Users\Leo\AppData\Local\Android\Sdk")) / "platform-tools" / "adb.exe"
KEY = {"U": 19, "D": 20, "L": 21, "R": 22}
vectors = json.loads((ROOT / "tools" / "test_vectors_v110.json").read_text(encoding="utf-8"))


def adb(*args):
    return subprocess.run([str(ADB), *map(str, args)], check=True, capture_output=True)


def is_win(raw):
    import io
    im = Image.open(io.BytesIO(raw)).convert("RGB")
    w, h = im.size
    pts = [(int(w * 0.02), int(h * 0.35)), (int(w * 0.98), int(h * 0.35)),
           (int(w * 0.02), int(h * 0.75)), (int(w * 0.98), int(h * 0.75))]
    lum = sum(sum(im.getpixel(p)) / 3 for p in pts) / len(pts)
    return lum < 120


def main():
    adb("shell", "input", "tap", "360", "988")  # start / continue
    time.sleep(0.8)
    for idx, vec in enumerate(vectors, start=1):
        moves = [KEY[ch] for ch in vec["solution"]]
        print(f"L{idx:02d} {vec['name']}: {len(moves)} moves", flush=True)
        adb("shell", "input", "keyevent", "--delay", "210", *moves)
        time.sleep(1.4)
        raw = adb("exec-out", "screencap", "-p").stdout
        if not is_win(raw):
            time.sleep(1.6)
            raw = adb("exec-out", "screencap", "-p").stdout
        if not is_win(raw):
            (ROOT / "old24_failed.png").write_bytes(raw)
            print("NOT WON at", idx, "screenshot old24_failed.png", flush=True)
            return 1
        if idx == 24:
            (ROOT / "old24_finished_24.png").write_bytes(raw)
        adb("shell", "input", "keyevent", "66")
        time.sleep(0.9)
    print("All 24 original levels completed on v1.1.0.", flush=True)
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
