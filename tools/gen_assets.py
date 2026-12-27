#!/usr/bin/env python3
"""초간단생리달력 런처 아이콘·스토어 에셋 생성 (PIL).

아이콘 원본: downloads/my-cycle-store-v1.0.0/icon-candidates/04-modern-graphic.png
(로즈 그라디언트 배경 위 '모던 그래픽 프로필' — 얼굴·달 문양, 1024x1024 RGB)
"""
import os
import numpy as np
from PIL import Image, ImageDraw

ROOT = "/workspace/tmp/my-cycle"
RES = os.path.join(ROOT, "app/src/main/res")
OUT_STORE = "/workspace/downloads/my-cycle-store-v1.0.0"
SRC = os.path.join(OUT_STORE, "icon-candidates/04-modern-graphic.png")
PREVIEW_DIR = "/workspace/work/my-cycle-icon-v2"

# 적응형 아이콘(108dp 캔버스)에서 원본 정사각 이미지를 88dp로 축소해 가운데 배치.
# → 문양(반지름 0.618×반폭)이 가시 영역 72dp·안전 영역 66dp 안에 여유 있게 들어온다.
ADAPTIVE_ART_DP = 88.0
ADAPTIVE_CANVAS_DP = 108.0

# 원본 배경과 같은 대각선 그라디언트 (ic_launcher_background.xml 과 동일 값)
BG_START = "#D87270"
BG_MID = "#C35A63"
BG_END = "#B04458"


def load_src():
    return Image.open(SRC).convert("RGB")


def make_full_icon(src, size, rounded=None):
    """rounded: None(정사각), 'rounded', 'circle'."""
    img = src.resize((size, size), Image.LANCZOS).convert("RGBA")
    mask = Image.new("L", (size * 4, size * 4), 0)
    md = ImageDraw.Draw(mask)
    s4 = size * 4
    if rounded == "circle":
        md.ellipse([0, 0, s4 - 1, s4 - 1], fill=255)
    elif rounded == "rounded":
        md.rounded_rectangle([0, 0, s4 - 1, s4 - 1], radius=int(s4 * 0.22), fill=255)
    else:
        md.rectangle([0, 0, s4, s4], fill=255)
    mask = mask.resize((size, size), Image.LANCZOS)
    img.putalpha(mask)
    return img


def make_foreground(src, canvas_px):
    """108dp 캔버스에 원본 이미지를 88dp 크기로 가운데 배치(바깥은 투명)."""
    art_px = int(round(canvas_px * ADAPTIVE_ART_DP / ADAPTIVE_CANVAS_DP))
    art = src.resize((art_px, art_px), Image.LANCZOS).convert("RGBA")
    out = Image.new("RGBA", (canvas_px, canvas_px), (0, 0, 0, 0))
    off = (canvas_px - art_px) // 2
    out.alpha_composite(art, (off, off))
    return out


def make_monochrome(src, canvas_px):
    """밝은 부분(얼굴·머리카락·달)만 흰색 글리프로 추출한 모노크롬 레이어."""
    a = np.asarray(src).astype(np.float32)
    lum = a @ np.array([0.299, 0.587, 0.114], dtype=np.float32)
    alpha = np.clip((lum - 145.0) / (195.0 - 145.0), 0.0, 1.0)
    glyph = np.zeros((*alpha.shape, 4), dtype=np.uint8)
    glyph[..., 0:3] = 255
    glyph[..., 3] = (alpha * 255.0 + 0.5).astype(np.uint8)
    g = Image.fromarray(glyph, "RGBA")
    art_px = int(round(canvas_px * ADAPTIVE_ART_DP / ADAPTIVE_CANVAS_DP))
    g = g.resize((art_px, art_px), Image.LANCZOS)
    out = Image.new("RGBA", (canvas_px, canvas_px), (0, 0, 0, 0))
    off = (canvas_px - art_px) // 2
    out.alpha_composite(g, (off, off))
    return out


def bg_gradient(size):
    """ic_launcher_background.xml 과 같은 대각선 그라디언트(W=size)."""
    c0 = np.array([0xD8, 0x72, 0x70], dtype=np.float32)
    c1 = np.array([0xC3, 0x5A, 0x63], dtype=np.float32)
    c2 = np.array([0xB0, 0x44, 0x58], dtype=np.float32)
    yy, xx = np.mgrid[0:size, 0:size].astype(np.float32)
    t = (xx + yy) / (2.0 * (size - 1))
    arr = np.where((t < 0.5)[..., None], c0 + (c1 - c0) * (t / 0.5)[..., None],
                   c1 + (c2 - c1) * ((t - 0.5) / 0.5)[..., None])
    return Image.fromarray(arr.clip(0, 255).astype(np.uint8), "RGB").convert("RGBA")


def mask_shape(size, kind):
    m = Image.new("L", (size * 4, size * 4), 0)
    d = ImageDraw.Draw(m)
    s = size * 4
    if kind == "circle":
        d.ellipse([0, 0, s - 1, s - 1], fill=255)
    elif kind == "rounded":
        d.rounded_rectangle([0, 0, s - 1, s - 1], radius=int(s * 0.24), fill=255)
    elif kind == "squircle":
        # 슈퍼타원(|x|^4+|y|^4=1) 근사
        yy, xx = np.mgrid[0:s, 0:s].astype(np.float32)
        x = (xx - (s - 1) / 2) / ((s - 1) / 2)
        y = (yy - (s - 1) / 2) / ((s - 1) / 2)
        inside = (np.abs(x) ** 4 + np.abs(y) ** 4) <= 1.0
        m = Image.fromarray((inside * 255).astype(np.uint8))
    return m.resize((size, size), Image.LANCZOS)


def make_preview(fg, mono, name, mask_kind, mono_mode=False):
    """72dp 가시 영역을 꺼내 마스크 모양으로 잘라 미리보기 PNG 생성."""
    canvas = fg.size[0] * 4  # 고해상도 미리보기
    fg_big = fg.resize((canvas, canvas), Image.LANCZOS)
    bg_big = bg_gradient(canvas)
    comp = Image.alpha_composite(bg_big, fg_big)
    if mono_mode:
        m = make_monochrome_from(mono, canvas)
        comp = Image.new("RGBA", (canvas, canvas), (24, 24, 28, 255))
        tint = Image.new("RGBA", (canvas, canvas), (214, 232, 255, 255))
        tint.putalpha(m.split()[3])
        comp = Image.alpha_composite(comp, tint)
    # 72dp 가시 영역 = 중앙 2/3
    margin = canvas // 6
    comp = comp.crop((margin, margin, canvas - margin, canvas - margin))
    mask = mask_shape(comp.size[0], mask_kind)
    out = Image.new("RGBA", comp.size, (242, 244, 246, 255))
    out.paste(comp, (0, 0), mask)
    out.save(os.path.join(PREVIEW_DIR, name))


def make_monochrome_from(mono, size):
    return mono.resize((size, size), Image.LANCZOS)


def main():
    src = load_src()
    densities = {"mdpi": 1, "hdpi": 1.5, "xhdpi": 2, "xxhdpi": 3, "xxxhdpi": 4}
    for name, scale in densities.items():
        folder = os.path.join(RES, f"mipmap-{name}")
        os.makedirs(folder, exist_ok=True)
        legacy_size = int(round(48 * scale))
        fg_size = int(round(ADAPTIVE_CANVAS_DP * scale))
        make_full_icon(src, legacy_size, rounded="rounded").save(os.path.join(folder, "ic_launcher.png"))
        make_full_icon(src, legacy_size, rounded="circle").save(os.path.join(folder, "ic_launcher_round.png"))
        make_foreground(src, fg_size).save(os.path.join(folder, "ic_launcher_foreground.png"))
        make_monochrome(src, fg_size).save(os.path.join(folder, "ic_launcher_monochrome.png"))

    os.makedirs(OUT_STORE, exist_ok=True)
    icon512 = make_full_icon(src, 512, rounded=None).convert("RGB")
    icon512.save(os.path.join(OUT_STORE, "icon-512.png"), optimize=True)
    docs_icon = os.path.join(ROOT, "docs/icon-512.png")
    if os.path.isdir(os.path.dirname(docs_icon)):
        icon512.save(docs_icon, optimize=True)

    # 검증용 마스크 미리보기 (저장소 밖 work 폴더에만)
    os.makedirs(PREVIEW_DIR, exist_ok=True)
    fg432 = make_foreground(src, 432)
    mono432 = make_monochrome(src, 432)
    fg432.save(os.path.join(PREVIEW_DIR, "adaptive_foreground_432.png"))
    mono432.save(os.path.join(PREVIEW_DIR, "adaptive_monochrome_432.png"))
    for kind in ("circle", "squircle", "rounded"):
        make_preview(fg432, mono432, f"preview_{kind}.png", kind)
    make_preview(fg432, mono432, "preview_monochrome.png", "circle", mono_mode=True)
    print("icons done: adaptive art dp =", ADAPTIVE_ART_DP, "bg =", BG_START, BG_MID, BG_END)


if __name__ == "__main__":
    main()
