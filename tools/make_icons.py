#!/usr/bin/env python3
"""Generate a warm, distinctive wooden-crate launcher icon in every density."""
import math
from pathlib import Path
from PIL import Image, ImageDraw, ImageFilter

ROOT = Path(__file__).resolve().parent.parent
RES = ROOT / "app" / "src" / "main" / "res"
S = 1024


def rr(draw, box, radius, fill, outline=None, width=1):
    draw.rounded_rectangle(box, radius=radius, fill=fill, outline=outline, width=width)


def leaf(draw, cx, cy, size, angle_deg, color):
    pts = []
    rot = math.radians(angle_deg)
    # A slender almond leaf: two pointed tips, widest in the middle.
    length = 0.62 * size
    half_width = 0.34 * size
    for i in range(60):
        t = i / 59
        side = half_width * math.sin(math.pi * t) ** 0.86
        y = -length + 2 * length * t
        pts.append((cx + side * math.cos(rot) - y * math.sin(rot),
                    cy + side * math.sin(rot) + y * math.cos(rot)))
    for i in range(60):
        t = 1 - i / 59
        side = -half_width * math.sin(math.pi * t) ** 0.86
        y = -length + 2 * length * t
        x = side
        pts.append((cx + x * math.cos(rot) - y * math.sin(rot),
                    cy + x * math.sin(rot) + y * math.cos(rot)))
    draw.polygon(pts, fill=color)


def crate_layer(size=430, rotation=-4.0):
    """Return a transparent RGBA layer, 1024x1024, with the crate at its centre."""
    layer = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    # draw on a larger temp layer then rotate around the centre
    tmp = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    d = ImageDraw.Draw(tmp)
    cx = cy = S // 2
    half = size // 2
    r = int(size * 0.15)
    # long soft shadow
    shadow = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    sd = ImageDraw.Draw(shadow)
    rr(sd, [cx - half + 10, cy - half + 58, cx + half + 20, cy + half + 70], r * 1.2, (10, 25, 19, 125))
    shadow = shadow.filter(ImageFilter.GaussianBlur(18))
    layer.alpha_composite(shadow)
    # dark outer frame
    rr(d, [cx - half, cy - half, cx + half, cy + half], r, (106, 65, 36, 255))
    rr(d, [cx - half + 6, cy - half + 6, cx + half - 6, cy + half - 6], r - 4, (128, 82, 45, 255))
    # warm inner panel
    inset = int(size * 0.075)
    rr(d, [cx - half + inset, cy - half + inset, cx + half - inset, cy + half - inset],
       int(r * 0.55), (213, 163, 92, 255))
    rr(d, [cx - half + inset + 8, cy - half + inset + 8, cx + half - inset - 8, cy + half - inset - 8],
       int(r * 0.48), None, (255, 222, 165, 120), 6)
    # planks shading
    il, ir = cx - half + inset + 55, cx + half - inset - 55
    it, ib = cy - half + inset + 55, cy + half - inset - 55
    # diagonal brace
    d.line([(il, ib), (ir, it)], fill=(143, 88, 46, 255), width=56)
    d.line([(il + 12, ib - 18), (ir - 12, it + 18)], fill=(227, 176, 112, 230), width=18)
    # plank gaps
    for k, col in [(-0.265, (118, 72, 39, 220)), (0.265, (118, 72, 39, 220))]:
        y = cy + int(k * size)
        d.line([(il - 32, y), (ir + 32, y)], fill=col, width=18)
        d.line([(il - 32, y - 14), (ir + 32, y - 14)], fill=(255, 225, 174, 125), width=7)
        d.line([(il - 32, y + 18), (ir + 32, y + 18)], fill=(248, 208, 148, 76), width=7)
    # outer highlight and rounded nails
    rr(d, [cx - half + 10, cy - half + 10, cx + half - 10, cy + half - 10], r - 8,
       None, (247, 204, 146, 110), 5)
    n = half - 44
    for sx in (-1, 1):
        for sy in (-1, 1):
            nx, ny = cx + sx * n, cy + sy * n
            d.ellipse([nx - 17, ny - 17, nx + 17, ny + 17], fill=(73, 43, 25, 255))
            d.ellipse([nx - 10, ny - 12, nx + 2, ny], fill=(248, 204, 141, 150))
    # green seal with cream leaf
    seal_r = int(size * 0.168)
    d.ellipse([cx - seal_r, cy - seal_r, cx + seal_r, cy + seal_r], fill=(40, 82, 67, 255))
    d.ellipse([cx - seal_r, cy - seal_r, cx + seal_r, cy + seal_r], outline=(242, 198, 117, 255), width=12)
    leaf(d, cx - 2, cy + 3, seal_r * 1.05, 36.0, (255, 242, 211, 255))
    # centre vein / little highlight
    tmp = tmp.rotate(rotation, resample=Image.Resampling.BICUBIC, center=(cx, cy))
    layer.alpha_composite(tmp)
    return layer


def halo_layer(scale=1.0):
    layer = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    d = ImageDraw.Draw(layer)
    c = S // 2
    for radius, alpha in [(int(356 * scale), 42), (int(332 * scale), 72), (int(302 * scale), 0)]:
        if alpha:
            d.ellipse([c - radius, c - radius, c + radius, c + radius], fill=(242, 190, 102, alpha))
    # a soft ring
    radius = int(330 * scale)
    d.ellipse([c - radius, c - radius, c + radius, c + radius], outline=(255, 217, 143, 165), width=9)
    return layer


def background_legacy():
    img = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    # vertical green gradient inside rounded-square mask
    grad = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    gd = ImageDraw.Draw(grad)
    top, bottom = (53, 92, 75), (21, 48, 39)
    for y in range(S):
        t = y / (S - 1)
        col = tuple(int(top[i] + (bottom[i] - top[i]) * t) for i in range(3)) + (255,)
        gd.line([(0, y), (S, y)], fill=col)
    # warm upper-right sun wash
    glow = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    g2 = ImageDraw.Draw(glow)
    g2.ellipse([620, -180, 1260, 460], fill=(235, 173, 89, 112))
    glow = glow.filter(ImageFilter.GaussianBlur(95))
    grad.alpha_composite(glow)
    mask = Image.new("L", (S, S), 0)
    ImageDraw.Draw(mask).rounded_rectangle([0, 0, S - 1, S - 1], radius=222, fill=255)
    img.paste(grad, (0, 0), mask)
    # quiet concentric arcs
    d = ImageDraw.Draw(img)
    for radius, a in [(380, 26), (446, 20), (520, 15)]:
        d.arc([S + 20 - radius, 20 - radius, S + 20 + radius, 20 + radius], 90, 270,
              fill=(246, 214, 161, a), width=5)
    # gold halo and crate
    img.alpha_composite(halo_layer(1.0))
    img.alpha_composite(crate_layer(438, -4.0))
    # tiny gold sparkles, and modest top-left leaf sprig
    for x, y, r in [(206, 286, 12), (792, 764, 10), (247, 776, 7), (186, 698, 6)]:
        d.ellipse([x - r, y - r, x + r, y + r], fill=(252, 216, 147, 190))
        d.line([(x - r * 2.2, y), (x + r * 2.2, y)], fill=(252, 216, 147, 125), width=4)
        d.line([(x, y - r * 2.2), (x, y + r * 2.2)], fill=(252, 216, 147, 125), width=4)
    return img


def foreground_adaptive():
    img = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    # keep illustration inside the 66/108 safe-zone circle
    img.alpha_composite(halo_layer(0.96))
    img.alpha_composite(crate_layer(426, -4.0))
    return img


def resize_save(img, path, size):
    path.parent.mkdir(parents=True, exist_ok=True)
    img.resize((size, size), Image.Resampling.LANCZOS).save(path, "PNG", optimize=True)


def main():
    legacy = background_legacy()
    fg = foreground_adaptive()
    legacy.resize((256, 256), Image.Resampling.LANCZOS).save(ROOT / "tools" / "icon_preview.png")
    for name, size in [("mdpi", 48), ("hdpi", 72), ("xhdpi", 96), ("xxhdpi", 144), ("xxxhdpi", 192)]:
        resize_save(legacy, RES / f"mipmap-{name}" / "ic_launcher.png", size)
    for name, size in [("mdpi", 108), ("hdpi", 162), ("xhdpi", 216), ("xxhdpi", 324), ("xxxhdpi", 432)]:
        resize_save(fg, RES / f"mipmap-{name}" / "ic_launcher_fg.png", size)
    print("icons written")


if __name__ == "__main__":
    main()
