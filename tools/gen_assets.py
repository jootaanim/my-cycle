#!/usr/bin/env python3
"""초간단생리달력 런처 아이콘·스토어 에셋 생성 (PIL).

v1.0.3 아이콘 원본: downloads/my-cycle-toss-icons/01-toss-rose-calendar-drop.png
(사용자가 고른 1번 토스 스타일 아이콘 — 연한 블러시 배경 위 로즈 달력 + 3D 물방울, 1024x1024 RGB)

- 레거시 아이콘(ic_launcher.png = 둥근 사각, ic_launcher_round.png = 원): 원본 전체를 48dp 크기로 축소해 마스크 적용
- 적응형 아이콘(108dp 캔버스): 원본을 88dp로 축소해 가운데 배치하고, 가장자리 5dp를 부드럽게 페이드시켜
  배경 벡터 그라디언트(#FEF5F5 → #FAE9EA → #FBDDE1 — 원본 스튜디오 배경 가장자리 실측값)와 자연스럽게 이어지게 한다.
  ※ 88dp에서 달력+물방울 최대 반지름은 32.3dp(안전 영역 33dp) 안에 들어온다.
- 모노크롬(테마 아이콘): 달력 몸체·상단 헤더·물방울을 흰색 글리프로 추출하고, 몸체 안의 점·체크 표시는 펀치 홀(투명)로 남긴다.
- 스토어 아이콘 icon-512.png(원본 512 정사각, 둥글기 없음 → Play가 마스크 적용)와 docs/icon-512.png 갱신.
"""
import os
import numpy as np
from PIL import Image, ImageDraw, ImageFilter

ROOT = "/workspace/tmp/my-cycle"
RES = os.path.join(ROOT, "app/src/main/res")
OUT_STORE = "/workspace/downloads/my-cycle-store-v1.0.3"
SRC = "/workspace/downloads/my-cycle-toss-icons/01-toss-rose-calendar-drop.png"
PREVIEW_DIR = "/workspace/work/my-cycle-icon-v103"

# 적응형 아이콘(108dp 캔버스)에서 원본 정사각 이미지를 88dp로 축소해 가운데 배치.
# → 달력+물방울 최대 반지름 376.4/1024*88 = 32.3dp (안전 영역 지름 66dp 안)
ADAPTIVE_ART_DP = 88.0
ADAPTIVE_CANVAS_DP = 108.0
# 원본 정사각 가장자리에서 배경으로 녹아드는 페이드 폭 (dp)
FEATHER_DP = 5.0

# 원본 스튜디오 배경 가장자리 실측 대각선 그라디언트 (ic_launcher_background.xml 과 동일 값)
BG_START = "#FEF5F5"   # (254, 245, 245) 좌상단
BG_MID = "#FAE9EA"     # (250, 233, 234) 중앙
BG_END = "#FBDDE1"     # (251, 221, 225) 우하단
BG_START_RGB = (0xFE, 0xF5, 0xF5)
BG_MID_RGB = (0xFA, 0xE9, 0xEA)
BG_END_RGB = (0xFB, 0xDD, 0xE1)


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


def feathered_alpha(art_size):
    """정사각 가장자리에서 FEATHER_DP 폭으로 0→1 로 차오르는 알파 마스크 (art_size px 정사각)."""
    feather_px = art_size * FEATHER_DP / ADAPTIVE_ART_DP
    yy, xx = np.mgrid[0:art_size, 0:art_size].astype(np.float32)
    d = np.minimum(np.minimum(xx, art_size - 1 - xx), np.minimum(yy, art_size - 1 - yy))
    t = np.clip(d / feather_px, 0.0, 1.0)
    # smoothstep
    alpha = t * t * (3.0 - 2.0 * t)
    return Image.fromarray((alpha * 255.0 + 0.5).astype(np.uint8), "L")


def make_foreground(src, canvas_px):
    """108dp 캔버스에 원본 이미지를 88dp 크기로 가운데 배치(가장자리는 부드럽게 페이드)."""
    art_px = int(round(canvas_px * ADAPTIVE_ART_DP / ADAPTIVE_CANVAS_DP))
    art = src.resize((art_px, art_px), Image.LANCZOS).convert("RGBA")
    art.putalpha(feathered_alpha(art_px))
    out = Image.new("RGBA", (canvas_px, canvas_px), (0, 0, 0, 0))
    off = (canvas_px - art_px) // 2
    out.alpha_composite(art, (off, off))
    return out


def silhouette_masks(src):
    """원본 1024x1024에서 모노크롬 글리프 마스크(0..1 float)를 만든다.

    - 흰 달력 몸체: R-G <= 3 이고 밝기 > 215 (스튜디오 배경/그림자는 R-G 가 더 큼)
    - 핑크 부분(상단 헤더·점·체크·물방울): R-G > 45
    - 상단(헤더·물방울)과 이어진 핑크 = 글리프(흰색), 몸체 안에 떠 있는 핑크(점·체크) = 펀치 홀(투명)
    """
    a = np.asarray(src.resize((1024, 1024), Image.LANCZOS)).astype(np.float32)
    R, G = a[..., 0], a[..., 1]
    lum = a @ np.array([0.299, 0.587, 0.114], dtype=np.float32)
    whitebody = (R - G <= 3) & (lum > 215)
    pink = (R - G > 45)
    yy = np.mgrid[0:1024, 0:1024][0]
    region = pink & (yy < 390)          # 헤더 밴드 + 물방울 씨앗
    while True:
        grown = region.copy()
        grown[1:, :] |= region[:-1, :]
        grown[:-1, :] |= region[1:, :]
        grown[:, 1:] |= region[:, :-1]
        grown[:, :-1] |= region[:, 1:]
        grown &= pink
        if grown.sum() == region.sum():
            break
        region = grown
    # 물방울(유리 질감 — 투명·하이라이트가 섞여 핑크 검출에 구멍이 생김)은 y<370 구간에서 통째로 채운다
    glyph = whitebody | region | (pink & (yy < 370))
    # 물방울 안팎의 자잘한 빈틈(가로 폭 45px 이하)은 행별로 메워 물방울을 꽉 찬 실루엣으로 만든다
    for y in range(165, 350):
        row = glyph[y, 540:]
        xs = np.where(row)[0]
        if len(xs) < 2:
            continue
        for a, b in zip(xs[:-1], xs[1:]):
            if 1 < b - a <= 45:
                glyph[y, 540 + a: 540 + b] = True
    # 작은 점 노이즈·미세 구멍 정리(클로징+메디안) 후 가장자리 안티에일리어싱(가우시안)
    g = Image.fromarray((glyph * 255).astype(np.uint8), "L")
    g = g.filter(ImageFilter.MaxFilter(5)).filter(ImageFilter.MinFilter(5))
    g = g.filter(ImageFilter.MedianFilter(7)).filter(ImageFilter.GaussianBlur(1.2))
    return g


def make_monochrome(src, canvas_px):
    """테마 아이콘용 모노크롬 글리프(흰색·투명) — 적응형 아이콘과 같은 88dp 배치·페이드."""
    art_px = int(round(canvas_px * ADAPTIVE_ART_DP / ADAPTIVE_CANVAS_DP))
    alpha = silhouette_masks(src).resize((art_px, art_px), Image.LANCZOS)
    feather = feathered_alpha(art_px)
    alpha = Image.fromarray(
        (np.asarray(alpha).astype(np.float32) * np.asarray(feather).astype(np.float32) / 255.0 + 0.5).astype(np.uint8),
        "L",
    )
    glyph = Image.new("RGBA", (art_px, art_px), (255, 255, 255, 255))
    glyph.putalpha(alpha)
    out = Image.new("RGBA", (canvas_px, canvas_px), (0, 0, 0, 0))
    off = (canvas_px - art_px) // 2
    out.alpha_composite(glyph, (off, off))
    return out


def bg_gradient(size):
    """ic_launcher_background.xml 과 같은 대각선 그라디언트(W=size)."""
    c0 = np.array(BG_START_RGB, dtype=np.float32)
    c1 = np.array(BG_MID_RGB, dtype=np.float32)
    c2 = np.array(BG_END_RGB, dtype=np.float32)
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
        yy, xx = np.mgrid[0:s, 0:s].astype(np.float32)
        x = (xx - (s - 1) / 2) / ((s - 1) / 2)
        y = (yy - (s - 1) / 2) / ((s - 1) / 2)
        inside = (np.abs(x) ** 4 + np.abs(y) ** 4) <= 1.0
        m = Image.fromarray((inside * 255).astype(np.uint8))
    return m.resize((size, size), Image.LANCZOS)


def make_preview(fg, mono, name, mask_kind, mono_mode=False):
    """72dp 가시 영역을 꺼내 마스크 모양으로 잘라 미리보기 PNG 생성."""
    canvas = fg.size[0] * 4
    fg_big = fg.resize((canvas, canvas), Image.LANCZOS)
    bg_big = bg_gradient(canvas)
    comp = Image.alpha_composite(bg_big, fg_big)
    if mono_mode:
        m = mono.resize((canvas, canvas), Image.LANCZOS)
        comp = Image.new("RGBA", (canvas, canvas), (24, 24, 28, 255))
        tint = Image.new("RGBA", (canvas, canvas), (214, 232, 255, 255))
        tint.putalpha(m.split()[3])
        comp = Image.alpha_composite(comp, tint)
    margin = canvas // 6  # 72dp 가시 영역 = 중앙 2/3
    comp = comp.crop((margin, margin, canvas - margin, canvas - margin))
    mask = mask_shape(comp.size[0], mask_kind)
    out = Image.new("RGBA", comp.size, (242, 244, 246, 255))
    out.paste(comp, (0, 0), mask)
    out.save(os.path.join(PREVIEW_DIR, name))


def main():
    src = load_src()
    densities = {"mdpi": 1, "hdpi": 1.5, "xhdpi": 2, "xxhdpi": 3, "xxxhdpi": 4}
    for name, scale in densities.items():
        folder = os.path.join(RES, f"mipmap-{name}")
        os.makedirs(folder, exist_ok=True)
        legacy_size = int(round(48 * scale))
        fg_size = int(round(ADAPTIVE_CANVAS_DP * scale))
        make_full_icon(src, legacy_size, rounded="rounded").save(os.path.join(folder, "ic_launcher.png"), optimize=True)
        make_full_icon(src, legacy_size, rounded="circle").save(os.path.join(folder, "ic_launcher_round.png"), optimize=True)
        make_foreground(src, fg_size).save(os.path.join(folder, "ic_launcher_foreground.png"), optimize=True)
        make_monochrome(src, fg_size).save(os.path.join(folder, "ic_launcher_monochrome.png"), optimize=True)

    os.makedirs(OUT_STORE, exist_ok=True)
    icon512 = make_full_icon(src, 512, rounded=None).convert("RGB")
    icon512.save(os.path.join(OUT_STORE, "icon-512.png"), optimize=True)
    docs_icon = os.path.join(ROOT, "docs/icon-512.png")
    if os.path.isdir(os.path.dirname(docs_icon)):
        icon512.save(docs_icon, optimize=True)

    os.makedirs(PREVIEW_DIR, exist_ok=True)
    fg432 = make_foreground(src, 432)
    mono432 = make_monochrome(src, 432)
    fg432.save(os.path.join(PREVIEW_DIR, "adaptive_foreground_432.png"))
    mono432.save(os.path.join(PREVIEW_DIR, "adaptive_monochrome_432.png"))
    for kind in ("circle", "squircle", "rounded"):
        make_preview(fg432, mono432, f"preview_{kind}.png", kind)
    make_preview(fg432, mono432, "preview_monochrome.png", "circle", mono_mode=True)
    print("icons done: adaptive art dp =", ADAPTIVE_ART_DP, "feather dp =", FEATHER_DP,
          "bg =", BG_START, BG_MID, BG_END)


if __name__ == "__main__":
    main()
