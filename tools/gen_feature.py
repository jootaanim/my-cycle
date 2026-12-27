#!/usr/bin/env python3
from PIL import Image, ImageDraw, ImageFont
import math, os

OUT = "/workspace/downloads/my-cycle-store-v1.0.2/feature-graphic-1024x500.png"
FONT = "/usr/share/fonts/pickle-hwp/NotoSansCJKkr-Regular.ttf"
W, H = 1024, 500

def font(sz):
    return ImageFont.truetype(FONT, sz)

def text(draw, xy, s, size, fill, bold=0, anchor="la", spacing=8):
    f = font(size)
    if "\n" in s:
        lines = s.split("\n")
        y = xy[1]
        for line in lines:
            draw.text((xy[0], y), line, font=f, fill=fill, anchor=anchor, stroke_width=bold, stroke_fill=fill)
            y += size + spacing
    else:
        draw.text(xy, s, font=f, fill=fill, anchor=anchor, stroke_width=bold, stroke_fill=fill)

def rounded(draw, box, r, fill, outline=None, width=1):
    draw.rounded_rectangle(box, radius=r, fill=fill, outline=outline, width=width)

img = Image.new("RGB", (W, H), (255, 247, 249))
# soft diagonal gradient background
px = img.load()
for y in range(H):
    for x in range(W):
        t = (x / W) * 0.7 + (y / H) * 0.3
        # #FFF7F9 -> #F2F4F6
        r = int(255 + (242 - 255) * t)
        g = int(247 + (244 - 247) * t)
        b = int(249 + (246 - 249) * t)
        px[x, y] = (r, g, b)

d = ImageDraw.Draw(img)
# decorative translucent rose circles (composited)
overlay = Image.new("RGBA", (W, H), (0, 0, 0, 0))
od = ImageDraw.Draw(overlay)
od.ellipse([640, -140, 1140, 360], fill=(232, 93, 117, 34))
od.ellipse([-120, 330, 260, 710], fill=(0, 184, 148, 22))
img = Image.alpha_composite(img.convert("RGBA"), overlay).convert("RGB")
d = ImageDraw.Draw(img)

# app icon on the left
icon = Image.open("/workspace/downloads/my-cycle-store-v1.0.2/icon-512.png").resize((116, 116), Image.LANCZOS)
mask = Image.new("L", (116, 116), 0)
ImageDraw.Draw(mask).rounded_rectangle([0, 0, 115, 115], radius=28, fill=255)
img.paste(icon, (64, 62), mask)
d = ImageDraw.Draw(img)

text(d, (64, 212), "초간단생리달력", 72, (25, 31, 40), bold=2)
text(d, (68, 314), "생리 주기 기록부터 다음 예정일·가임기까지\n가장 간단하게 챙기세요", 28, (78, 89, 104), bold=1, spacing=10)

# feature tag
rounded(d, [66, 414, 314, 458], 22, (253, 233, 237), outline=(242, 184, 196), width=2)
text(d, (190, 436), "생리 주기 · 가임기 예측", 18, (240, 68, 82), bold=1, anchor="mm")
rounded(d, [326, 414, 530, 458], 22, (255, 255, 255), outline=(225, 229, 234), width=2)
text(d, (428, 436), "토스처럼 깔끔하게", 18, (78, 89, 104), bold=1, anchor="mm")

# ───────── phone mockup on the right ─────────
px0, py0, px1, py1 = 704, 42, 972, 500
# shadow
shadow = Image.new("RGBA", (W, H), (0, 0, 0, 0))
sd = ImageDraw.Draw(shadow)
sd.rounded_rectangle([px0 - 4, py0 + 10, px1 + 4, py1 + 10], radius=40, fill=(25, 31, 40, 36))
from PIL import ImageFilter
shadow = shadow.filter(ImageFilter.GaussianBlur(18))
img = Image.alpha_composite(img.convert("RGBA"), shadow).convert("RGB")
d = ImageDraw.Draw(img)
rounded(d, [px0, py0, px1, py1], 38, (242, 244, 246), outline=(225, 229, 234), width=2)
# inner screen
rounded(d, [px0 + 10, py0 + 10, px1 - 10, py1 - 10], 30, (242, 244, 246))

# header
text(d, (px0 + 28, py0 + 31), "초간단생리달력", 19, (25, 31, 40), bold=1)
text(d, (px1 - 28, py0 + 35), "12월 27일 일", 12, (107, 118, 132), anchor="ra")

# week strip
labels = ["일", "월", "화", "수", "목", "금", "토"]
nums = ["27", "28", "29", "30", "31", "1", "2"]
ws = px0 + 26
for i in range(7):
    cx = ws + 15 + i * 32
    cy = py0 + 86
    if i == 0:
        rounded(d, [cx - 14, cy - 14, cx + 14, cy + 28], 10, (232, 93, 117))
        text(d, (cx, cy - 4), labels[i], 9, (255, 255, 255), anchor="mm")
        text(d, (cx, cy + 11), nums[i], 14, (255, 255, 255), bold=1, anchor="mm")
        d.ellipse([cx - 2, cy + 22, cx + 2, cy + 26], fill=(0, 184, 148))
    else:
        col = (232, 93, 117) if i == 0 else ((49, 130, 246) if i == 6 else (107, 118, 132))
        text(d, (cx, cy - 4), labels[i], 9, col, anchor="mm")
        text(d, (cx, cy + 11), nums[i], 14, (25, 31, 40), bold=1, anchor="mm")
        d.ellipse([cx - 2, cy + 22, cx + 2, cy + 26], fill=(0, 184, 148))

# buttons
rounded(d, [px0 + 26, py0 + 136, px0 + 126, py0 + 162], 13, (255, 255, 255), outline=(242, 184, 196), width=1)
text(d, (px0 + 76, py0 + 149), "생리 시작", 12, (240, 68, 82), bold=1, anchor="mm")
rounded(d, [px0 + 136, py0 + 136, px0 + 236, py0 + 162], 13, (255, 255, 255), outline=(233, 236, 240), width=1)
text(d, (px0 + 186, py0 + 149), "생리 종료", 12, (191, 198, 206), anchor="mm")

# gauge card
rounded(d, [px0 + 20, py0 + 176, px1 - 20, py0 + 352], 20, (255, 255, 255), outline=(233, 236, 240), width=1)
gx, gy, gr = px0 + 134, py0 + 262, 62
d.arc([gx - gr, gy - gr, gx + gr, gy + gr], 0, 360, fill=(244, 220, 225), width=11)
# period arc from top clockwise 5/28*360 = 64deg
d.arc([gx - gr, gy - gr, gx + gr, gy + gr], -90, -90 + 64, fill=(232, 93, 117), width=11)
# fertile arc 9..15 => start -90+115.7=-90+... compute: 360*9/28=115.7, sweep 90
d.arc([gx - gr, gy - gr, gx + gr, gy + gr], -90 + 115.7, -90 + 115.7 + 90, fill=(0, 184, 148), width=11)
# today marker at 9.5/28
ang = math.radians(-90 + 360 * 9.5 / 28)
mx, my = gx + gr * math.cos(ang), gy + gr * math.sin(ang)
d.ellipse([mx - 8, my - 8, mx + 8, my + 8], fill=(255, 255, 255), outline=(240, 68, 82), width=3)
text(d, (gx, gy - 32), "다음 생리까지", 12, (107, 118, 132), anchor="mm")
text(d, (gx, gy - 4), "D-19", 32, (25, 31, 40), bold=2, anchor="mm")
text(d, (gx, gy + 24), "예정일 1월 15일 (금)", 11, (107, 118, 132), anchor="mm")
rounded(d, [gx - 52, gy + 38, gx + 52, gy + 60], 11, (253, 233, 237))
text(d, (gx, gy + 49), "임신 가능성 높음", 11, (240, 68, 82), bold=1, anchor="mm")

# recent records mini cards
text(d, (px0 + 28, py0 + 370), "최근 주기 기록", 14, (25, 31, 40), bold=1)
for i in range(2):
    x0 = px0 + 28 + i * 112
    rounded(d, [x0, py0 + 394, x0 + 102, py0 + 444], 12, (255, 255, 255), outline=(233, 236, 240), width=1)
    text(d, (x0 + 10, py0 + 402), "12월", 10, (232, 93, 117), bold=1)
    text(d, (x0 + 10, py0 + 416), "6일간", 14, (25, 31, 40), bold=1)
    text(d, (x0 + 10, py0 + 433), "12.18–12.23", 9, (107, 118, 132))

img.save(OUT)
print("saved", OUT, img.size)
