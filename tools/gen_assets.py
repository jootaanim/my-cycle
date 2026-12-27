#!/usr/bin/env python3
"""나의 주기 런처 아이콘·스토어 에셋 생성 (PIL)."""
import math
import os
from PIL import Image, ImageDraw, ImageFont

ROOT = "/workspace/tmp/my-cycle"
RES = os.path.join(ROOT, "app/src/main/res")
OUT_STORE = "/workspace/downloads/my-cycle-store-v1.0.0"
FONT = "/usr/share/fonts/pickle-hwp/NotoSansCJKkr-Regular.ttf"

SS = 4  # supersampling


def lerp(a, b, t):
    return tuple(int(round(a[i] + (b[i] - a[i]) * t)) for i in range(3))


def gradient_bg(size):
    w = h = size
    img = Image.new("RGB", (w, h))
    px = img.load()
    c0 = (0xFF, 0x93, 0xA6)
    c1 = (0xEE, 0x6A, 0x81)
    c2 = (0xE9, 0x48, 0x60)
    for y in range(h):
        for x in range(w):
            t = (x + y) / (2.0 * (w - 1))
            if t < 0.5:
                px[x, y] = lerp(c0, c1, t / 0.5)
            else:
                px[x, y] = lerp(c1, c2, (t - 0.5) / 0.5)
    # soft highlight top-right
    overlay = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    d = ImageDraw.Draw(overlay)
    d.ellipse([w * 0.52, -h * 0.28, w * 1.32, h * 0.52], fill=(255, 255, 255, 26))
    overlay = overlay.resize((w, h), Image.LANCZOS)
    out = img.convert("RGBA")
    out.alpha_composite(overlay)
    return out


def draw_mark(draw, unit, ox=0.0, oy=0.0, color=(255, 255, 255, 255), with_center=True, center_color=(0xEE, 0x6A, 0x81, 255)):
    """108 viewport 기준 좌표 * unit(+offset)."""
    s = 1.3

    def P(x, y):
        return ((54 + (x - 54) * s) * unit + ox, (54 + (y - 54) * s) * unit + oy)

    cx, cy = P(54, 54)
    r = 19 * s * unit
    stroke = max(1, int(round(4.8 * s * unit)))
    # arc 30deg -> 350deg clockwise (PIL uses 3 o'clock = 0, clockwise)
    bbox = [cx - r, cy - r, cx + r, cy + r]
    draw.arc(bbox, start=30, end=350, fill=color, width=stroke)
    # round caps
    cap_r = stroke / 2.0
    for ang in (30, 350):
        a = math.radians(ang)
        ex, ey = cx + r * math.cos(a), cy + r * math.sin(a)
        draw.ellipse([ex - cap_r, ey - cap_r, ex + cap_r, ey + cap_r], fill=color)
    # gap dot at 10deg
    a = math.radians(10)
    gx, gy = cx + r * math.cos(a), cy + r * math.sin(a)
    gr = 2.7 * s * unit
    draw.ellipse([gx - gr, gy - gr, gx + gr, gy + gr], fill=color)
    # petals
    pr = 5.8 * s * unit
    for dx, dy in ((0, -10.4), (0, 10.4), (-10.4, 0), (10.4, 0)):
        px, py = P(54 + dx, 54 + dy)
        draw.ellipse([px - pr, py - pr, px + pr, py + pr], fill=color)
    if with_center:
        cr = 4.2 * s * unit
        draw.ellipse([cx - cr, cy - cr, cx + cr, cy + cr], fill=center_color)


def make_full_icon(size, rounded=None):
    """rounded: None(정사각), 'rounded', 'circle'."""
    W = size * SS
    bg = gradient_bg(W)
    layer = Image.new("RGBA", (W, W), (0, 0, 0, 0))
    d = ImageDraw.Draw(layer)
    # viewport 108 -> full canvas
    unit = W / 108.0
    draw_mark(d, unit)
    img = Image.alpha_composite(bg, layer)
    mask = Image.new("L", (W, W), 0)
    md = ImageDraw.Draw(mask)
    if rounded == "circle":
        md.ellipse([0, 0, W - 1, W - 1], fill=255)
    elif rounded == "rounded":
        md.rounded_rectangle([0, 0, W - 1, W - 1], radius=int(W * 0.22), fill=255)
    else:
        md.rectangle([0, 0, W, W], fill=255)
    img.putalpha(mask)
    return img.resize((size, size), Image.LANCZOS)


def make_foreground(size, mono=False):
    W = size * SS
    layer = Image.new("RGBA", (W, W), (0, 0, 0, 0))
    d = ImageDraw.Draw(layer)
    unit = W / 108.0
    if mono:
        draw_mark(d, unit, color=(255, 255, 255, 255), with_center=False)
    else:
        draw_mark(d, unit)
    return layer.resize((size, size), Image.LANCZOS)


def main():
    densities = {"mdpi": 1, "hdpi": 1.5, "xhdpi": 2, "xxhdpi": 3, "xxxhdpi": 4}
    for name, scale in densities.items():
        folder = os.path.join(RES, f"mipmap-{name}")
        os.makedirs(folder, exist_ok=True)
        legacy_size = int(48 * scale)
        fg_size = int(108 * scale)
        make_full_icon(legacy_size, rounded="rounded").save(os.path.join(folder, "ic_launcher.png"))
        make_full_icon(legacy_size, rounded="circle").save(os.path.join(folder, "ic_launcher_round.png"))
        make_foreground(fg_size, mono=False).save(os.path.join(folder, "ic_launcher_foreground.png"))
        make_foreground(fg_size, mono=True).save(os.path.join(folder, "ic_launcher_monochrome.png"))
    os.makedirs(OUT_STORE, exist_ok=True)
    make_full_icon(512, rounded=None).convert("RGB").save(os.path.join(OUT_STORE, "icon-512.png"))
    # 미리보기(둥근 마스크·모노크롬)
    make_full_icon(512, rounded="rounded").save(os.path.join(ROOT, "icon-preview-rounded.png"))
    make_foreground(432, mono=True).save(os.path.join(ROOT, "icon-mono-preview.png"))
    print("icons done")


if __name__ == "__main__":
    main()
