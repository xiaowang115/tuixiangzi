#!/usr/bin/env python3
"""Synthesize the short, gentle wooden foley used by the game (no samples required)."""
import math
import random
import wave
from pathlib import Path

SR = 22050
OUT = Path(__file__).resolve().parent.parent / "app" / "src" / "main" / "res" / "raw"
OUT.mkdir(parents=True, exist_ok=True)
rng = random.Random(20261214)


def render(duration, voices, noise=0.0, noise_decay=0.025, noise_highpass=True, gain=1.0):
    n = int(SR * duration)
    buf = [0.0] * n
    for v in voices:
        start, length, f0, f1, amp, decay, kind, start_amp = v
        start_i = int(start * SR)
        count = min(int(length * SR), n - start_i)
        phase = 0.0
        for i in range(max(0, count)):
            t = i / SR
            p = t / length
            freq = f0 + (f1 - f0) * p
            phase += 2 * math.pi * freq / SR
            if kind == "bell":
                sig = math.sin(phase) + 0.32 * math.sin(2.01 * phase) + 0.12 * math.sin(3.98 * phase)
            elif kind == "wood":
                sig = math.sin(phase) + 0.28 * math.sin(2.4 * phase) + 0.10 * math.sin(4.2 * phase)
            else:
                sig = math.sin(phase)
            attack = min(1.0, t / 0.003)
            env = attack * math.exp(-t / decay) * (1.0 - p) ** 0.35
            buf[start_i + i] += sig * env * amp * start_amp
    if noise > 0:
        prev = 0.0
        for i in range(n):
            t = i / SR
            w = rng.uniform(-1.0, 1.0)
            hp = w - prev if noise_highpass else w
            prev = w
            buf[i] += hp * noise * min(1.0, t / 0.002) * math.exp(-t / noise_decay)
    peak = max(1e-9, max(abs(x) for x in buf))
    scaled = [x / peak * 0.82 * gain for x in buf]
    # tiny fade-out guard against clicks
    tail = min(n, int(0.008 * SR))
    for i in range(tail):
        scaled[n - 1 - i] *= i / tail
    return scaled


def save(name, samples):
    path = OUT / f"{name}.wav"
    with wave.open(str(path), "wb") as w:
        w.setnchannels(1)
        w.setsampwidth(2)
        w.setframerate(SR)
        w.writeframes(b"".join(int(max(-1, min(1, s)) * 32767).to_bytes(2, "little", signed=True) for s in samples))
    print(f"{name}.wav  {len(samples)/SR*1000:.0f} ms  {path.stat().st_size} bytes")


# All voices: (start, length, freqFrom, freqTo, amplitude, decayTau, waveform, mix)
save("step", render(0.075, [
    (0.0, 0.065, 560, 330, 0.44, 0.022, "wood", 1.0),
    (0.0, 0.045, 190, 150, 0.22, 0.035, "sine", 1.0),
], noise=0.22, noise_decay=0.011, gain=0.58))

save("push", render(0.145, [
    (0.0, 0.13, 185, 108, 0.52, 0.055, "wood", 1.0),
    (0.0, 0.09, 690, 420, 0.22, 0.03, "wood", 1.0),
], noise=0.20, noise_decay=0.028, noise_highpass=False, gain=0.68))

save("blocked", render(0.105, [
    (0.0, 0.095, 135, 78, 0.65, 0.036, "sine", 1.0),
    (0.0, 0.05, 260, 170, 0.25, 0.02, "wood", 1.0),
], noise=0.08, noise_decay=0.018, noise_highpass=False, gain=0.56))

save("place", render(0.34, [
    (0.0, 0.26, 880.0, 880.0, 0.42, 0.095, "bell", 1.0),
    (0.055, 0.27, 1174.66, 1174.66, 0.34, 0.11, "bell", 1.0),
    (0.0, 0.045, 330, 250, 0.22, 0.022, "wood", 1.0),
], gain=0.62))

save("undo", render(0.155, [
    (0.0, 0.07, 760, 540, 0.38, 0.04, "sine", 1.0),
    (0.055, 0.09, 560, 400, 0.34, 0.045, "sine", 1.0),
], gain=0.58))

save("click", render(0.055, [
    (0.0, 0.05, 980, 720, 0.5, 0.014, "wood", 1.0),
], noise=0.12, noise_decay=0.007, gain=0.46))

save("reset", render(0.24, [
    (0.0, 0.17, 440, 190, 0.4, 0.07, "sine", 1.0),
    (0.03, 0.14, 330, 155, 0.25, 0.06, "wood", 1.0),
], noise=0.14, noise_decay=0.06, gain=0.56))

win_voices = [
    (0.0, 0.48, 523.25, 523.25, 0.40, 0.20, "bell", 1.0),
    (0.105, 0.48, 659.25, 659.25, 0.38, 0.21, "bell", 1.0),
    (0.21, 0.52, 783.99, 783.99, 0.38, 0.22, "bell", 1.0),
    (0.32, 0.85, 1046.50, 1046.50, 0.44, 0.30, "bell", 1.0),
    (0.32, 0.85, 783.99, 783.99, 0.23, 0.30, "bell", 1.0),
    (0.32, 0.85, 1318.51, 1318.51, 0.20, 0.28, "bell", 1.0),
    (0.59, 0.72, 1567.98, 1567.98, 0.16, 0.25, "bell", 1.0),
]
save("win", render(1.36, win_voices, gain=0.66))
