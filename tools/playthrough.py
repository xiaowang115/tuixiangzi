#!/usr/bin/env python3
"""Play the curated solutions against the emulator to smoke-test every board and unlock all."""
import json
import os
import subprocess
import time
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parent.parent
ADB = Path(os.environ["ANDROID_HOME"] if "ANDROID_HOME" in os.environ else
           r"C:\Users\Leo\AppData\Local\Android\Sdk") / "platform-tools" / "adb.exe"
CAPTURE_DIR = ROOT / "shots"
CAPTURE_DIR.mkdir(exist_ok=True)
KEY = {"U": 19, "D": 20, "L": 21, "R": 22}
vectors = json.loads((ROOT / "tools" / "test_vectors.json").read_text(encoding="utf-8"))


def adb(*args, **kwargs):
    return subprocess.run([str(ADB), *map(str, args)], check=True,
                          capture_output=True, **kwargs)


def shell(*args):
    return adb("shell", *args)


def screenshot(name):
    raw = adb("exec-out", "screencap", "-p").stdout
    path = CAPTURE_DIR / f"{name}.png"
    path.write_bytes(raw)
    im = Image.open(path).convert("RGB")
    return im, path


def is_win(im):
    # The dimmed scrim covers the corners; a live board stays much brighter.
    w, h = im.size
    pts = [(int(w * 0.02), int(h * 0.35)), (int(w * 0.98), int(h * 0.35)),
           (int(w * 0.02), int(h * 0.75)), (int(w * 0.98), int(h * 0.75))]
    lum = sum(sum(im.getpixel(p)) / 3 for p in pts) / len(pts)
    return lum < 120


def press_enter():
    shell("input", "keyevent", "66")
    time.sleep(0.9)


def main():
    # The last tested state is the L02 result overlay, so step into L03.
    press_enter()
    for idx in range(3, 25):
        vec = vectors[idx - 1]
        time.sleep(0.5)
        im, path = screenshot(f"board_{idx:02d}")
        if idx in (3, 9, 16, 17, 24):
            print(f"L{idx:02d} {vec['name']}: captured {path.name}, {im.size}")
        moves = [KEY[ch] for ch in vec["solution"]]
        print(f"L{idx:02d} {vec['name']}: {len(moves)} moves", flush=True)
        shell("input", "keyevent", "--delay", "240", *moves)
        time.sleep(1.4)
        check, path2 = screenshot(f"result_{idx:02d}")
        if not is_win(check):
            print(f"NOT A WIN at L{idx:02d}; screenshot {path2}", flush=True)
            return 1
        print("  solved ✓", flush=True)
        if idx == 24:
            (CAPTURE_DIR / "final_win.png").write_bytes(path2.read_bytes())
        press_enter()
    time.sleep(0.7)
    im, path = screenshot("all_levels_unlocked")
    print("Final screen:", path, im.size)
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
