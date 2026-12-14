#!/usr/bin/env python3
"""Validation toast, drag painting, discard confirmation and save-without-play."""
import os
import re
import subprocess
import time
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
ADB = Path(os.environ.get("ANDROID_HOME", r"C:\Users\Leo\AppData\Local\Android\Sdk")) / "platform-tools" / "adb.exe"
OUT = ROOT / "custom_test"
OUT.mkdir(exist_ok=True)


def adb(*args):
    return subprocess.run([str(ADB), *map(str, args)], check=True, capture_output=True)


def tap(x, y, wait=0.4):
    adb("shell", "input", "tap", x, y)
    time.sleep(wait)


def swipe(x1, y1, x2, y2, ms=600, wait=0.6):
    adb("shell", "input", "swipe", x1, y1, x2, y2, ms)
    time.sleep(wait)


def screenshot(name):
    raw = adb("exec-out", "screencap", "-p").stdout
    (OUT / f"{name}.png").write_bytes(raw)
    print("shot", name, flush=True)


def ui_nodes():
    adb("shell", "uiautomator", "dump", "/sdcard/ui_auto.xml")
    xml = adb("exec-out", "cat", "/sdcard/ui_auto.xml").stdout.decode("utf-8", "replace")
    out = []
    for m in re.finditer(r'<node[^>]*text="([^"]*)"[^>]*bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', xml):
        text = m.group(1)
        if text.strip():
            x1, y1, x2, y2 = map(int, m.groups()[1:])
            out.append((text, (x1 + x2) // 2, (y1 + y2) // 2))
    return out


def tap_text(needle, wait=0.7, exact=False):
    for _ in range(6):
        for text, x, y in ui_nodes():
            if (text == needle) if exact else (needle in text):
                tap(x, y, wait)
                return
        time.sleep(0.3)
    raise RuntimeError("text not found: " + needle)


def main():
    adb("shell", "input", "keyevent", "4")  # custom replay -> custom library
    time.sleep(0.7)
    tap(540, 362, 0.6)                      # new
    tap_text("7 × 7")
    time.sleep(0.8)

    # Target only: saving/playing must fail with a friendly toast.
    tap(540, 2064)                          # target brush
    tap(262, 1172)                          # (3,1)
    tap(771, 2242, 0.6)                     # try play
    screenshot("validation_toast")
    time.sleep(2.1)                         # let toast fade

    # Drag a run of boxes through row 5 from col 1 to col 5.
    tap(741, 2064)                          # box brush
    swipe(262, 1450, 818, 1450, 900, 0.6)
    screenshot("drag_boxes")

    # Back should ask before discarding dirty work.
    tap(85, 190, 0.7)
    adb("shell", "uiautomator", "dump", "/sdcard/ui_auto.xml")
    xml = adb("exec-out", "cat", "/sdcard/ui_auto.xml").stdout.decode("utf-8", "replace")
    print("discard dialog:", [t for t, x, y in ui_nodes()], flush=True)
    tap_text("放弃", wait=0.8)
    screenshot("after_discard")

    # Build a valid 7x7, then use the top-right 保存 path without playing.
    tap(540, 362, 0.6)
    tap_text("7 × 7")
    time.sleep(0.8)
    tap(540, 2064)
    tap(262, 1172)                          # target at (3,1)
    tap(741, 2064)
    tap(401, 1172)                          # box at (3,2)
    # Toggle a target under the box, then take it away again, checking overlay rendering.
    tap(540, 2064)
    tap(401, 1172)
    screenshot("box_on_target_editor")
    tap(401, 1172)
    tap(964, 207, 0.8)                      # top-right save
    tap_text("保存", wait=0.9, exact=True)
    screenshot("saved_without_play")
    tap(85, 190, 0.9)                       # clean -> custom list
    screenshot("list_after_extra_tests")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
