#!/usr/bin/env python3
"""Create several tiny 7x7 custom levels through the actual UI, solve them, and test scrolling."""
import os
import re
import subprocess
import time
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parent.parent
ADB = Path(os.environ.get("ANDROID_HOME", r"C:\Users\Leo\AppData\Local\Android\Sdk")) / "platform-tools" / "adb.exe"
OUT = ROOT / "custom_test"
OUT.mkdir(exist_ok=True)


def adb(*args):
    return subprocess.run([str(ADB), *map(str, args)], check=True, capture_output=True)


def tap(x, y, wait=0.35):
    adb("shell", "input", "tap", x, y)
    time.sleep(wait)


def swipe(x1, y1, x2, y2, ms=300, wait=0.5):
    adb("shell", "input", "swipe", x1, y1, x2, y2, ms)
    time.sleep(wait)


def screenshot(name):
    raw = adb("exec-out", "screencap", "-p").stdout
    path = OUT / f"{name}.png"
    path.write_bytes(raw)
    return Image.open(path).convert("RGB"), path


def ui_nodes():
    adb("shell", "uiautomator", "dump", "/sdcard/ui_auto.xml")
    xml = adb("exec-out", "cat", "/sdcard/ui_auto.xml").stdout.decode("utf-8", "replace")
    nodes = []
    for m in re.finditer(r'<node[^>]*text="([^"]*)"[^>]*bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', xml):
        text = m.group(1)
        if text.strip():
            x1, y1, x2, y2 = map(int, m.groups()[1:])
            nodes.append((text, (x1 + x2) // 2, (y1 + y2) // 2, (x1, y1, x2, y2)))
    return nodes


def tap_ui_text(needle, wait=0.7, exact=False):
    for _ in range(5):
        for text, cx, cy, _b in ui_nodes():
            if (text == needle) if exact else (needle in text):
                tap(cx, cy, wait)
                return True
        time.sleep(0.35)
    raise RuntimeError("UI text not found: " + needle)


def is_win(im):
    w, h = im.size
    pts = [(int(w * 0.02), int(h * 0.35)), (int(w * 0.98), int(h * 0.35)),
           (int(w * 0.02), int(h * 0.75)), (int(w * 0.98), int(h * 0.75))]
    lum = sum(sum(im.getpixel(p)) / 3 for p in pts) / len(pts)
    return lum < 120


def main():
    # The app has just been launched at its home screen.
    tap(771, 2177, 0.8)  # home -> custom library
    for i in range(8):
        print(f"creating custom #{i + 1}", flush=True)
        tap(540, 362, 0.6)          # new-level button
        tap_ui_text("7 × 7")          # size dialog, small 7x7
        time.sleep(0.8)
        # target at (3,1), box at (3,2), default player at (3,3)
        tap(540, 2064)               # target brush
        tap(262, 1172)
        tap(741, 2064)               # box brush
        tap(401, 1172)
        tap(771, 2242, 0.9)          # try it -> name dialog
        tap_ui_text("保存", exact=True)
        time.sleep(1.2)
        # one left push solves the tiny board
        swipe(650, 1256, 450, 1256, 260, 0.25)
        time.sleep(1.35)
        im, path = screenshot(f"result_{i + 1}")
        if not is_win(im):
            print("not a win after swipe:", path, flush=True)
            return 1
        tap(540, 1495, 0.85)          # return to custom library
    im, path = screenshot("list_many")
    print("list_many", path, im.size, flush=True)
    swipe(540, 1600, 540, 560, 420, 0.8)
    im, path = screenshot("list_scrolled")
    print("list_scrolled", path, im.size, flush=True)

    # Persistence: force-stop, cold start, custom library again.
    adb("shell", "am", "force-stop", "com.woodbox.tuixiangzi")
    time.sleep(0.5)
    adb("shell", "am", "start", "-n", "com.woodbox.tuixiangzi/.MainActivity")
    time.sleep(1.8)
    tap(771, 2177, 0.8)
    im, path = screenshot("list_after_restart")
    print("list_after_restart", path, im.size, flush=True)

    # Open the first card, confirm the saved board loads and the custom header appears.
    tap(500, 620, 0.9)
    im, path = screenshot("custom_replay")
    print("custom_replay", path, im.size, flush=True)
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
