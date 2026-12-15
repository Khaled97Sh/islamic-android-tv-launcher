#!/usr/bin/env python3
"""Builds the launcher icon and the TV banner from docs/branding/gemini-icon/source.jpeg (a rounded-square icon on white).

  python3 -I tools/build_icon.py
Writes app/src/main/res/mipmap-*/ic_launcher_foreground.png (adaptive-icon foreground, 108 dp canvas, the artwork filling the
72 dp visible area), values/ic_launcher_background.xml (the matching colour) and drawable-xhdpi/banner.png (640x360).
"""
from pathlib import Path
from PIL import Image, ImageChops, ImageDraw, ImageFont, ImageFilter

ROOT = Path(__file__).resolve().parent.parent
RES = ROOT / "app/src/main/res"
src = Image.open(ROOT / "docs/branding/gemini-icon/source.jpeg").convert("RGB")

# The rounded tile without the white page around it.
mask = ImageChops.difference(src, Image.new("RGB", src.size, "white")).convert("L").point(lambda v: 255 if v > 40 else 0)
tile = src.crop(mask.getbbox())
tw, th = tile.size
radius = next(i for i in range(tw // 2) if sum(tile.getpixel((i, 2))) < 600)
# Full-bleed square: just inside the gold border, so the launcher's own mask shapes it.
inset = int(radius * 0.32)
full = tile.crop((inset, inset, tw - inset, th - inset))
edge = full.getpixel((6, full.size[1] // 2))
bg_hex = "#%02X%02X%02X" % edge

# Adaptive icon: 108 dp canvas, visible 72 dp; the artwork fills the visible part, the margin is the edge colour.
for name, px in {"mdpi": 108, "hdpi": 162, "xhdpi": 216, "xxhdpi": 324, "xxxhdpi": 432}.items():
    canvas = Image.new("RGB", (px, px), edge)
    a = round(px * 72 / 108)
    canvas.paste(full.resize((a, a), Image.LANCZOS), ((px - a) // 2, (px - a) // 2))
    d = RES / f"mipmap-{name}"; d.mkdir(exist_ok=True)
    canvas.save(d / "ic_launcher_foreground.png", optimize=True)
(RES / "values/ic_launcher_background.xml").write_text(
    f'<?xml version="1.0" encoding="utf-8"?>\n<resources>\n    <color name="ic_launcher_background">{bg_hex}</color>\n</resources>\n')

# TV banner 640x360: the rounded icon on the left, the Arabic and English names on the right.
W, H = 640, 360
banner = Image.new("RGB", (W, H), edge)
glow = Image.new("RGB", (W, H), (0, 0, 0)); ImageDraw.Draw(glow).ellipse((-120, -80, 380, 440), fill=(18, 70, 52))
banner = ImageChops.add(banner, glow.filter(ImageFilter.GaussianBlur(90)))
s = 270
r_mask = Image.new("L", (s, s), 0); ImageDraw.Draw(r_mask).rounded_rectangle((0, 0, s - 1, s - 1), radius=int(radius * s / tw * 1.05), fill=255)
banner.paste(tile.resize((s, s), Image.LANCZOS), (40, (H - s) // 2), r_mask)
gold, cream = (232, 199, 122), (240, 230, 205)
draw = ImageDraw.Draw(banner)
fonts = RES / "font"
ar = ImageFont.truetype(str(fonts / "plex_arabic_medium.ttf"), 50, layout_engine=ImageFont.Layout.RAQM)
en = ImageFont.truetype(str(fonts / "plex_arabic_regular.ttf"), 26)
right = W - 34
draw.text((right, 120), "التلفاز الإسلامي", font=ar, fill=gold, anchor="rs", direction="rtl", language="ar")
draw.line((right - 64, 168, right, 168), fill=gold, width=4)
draw.text((right, 228), "Islamic Tv Launcher", font=en, fill=cream, anchor="rs")
banner.save(RES / "drawable-xhdpi/banner.png", optimize=True)
print("icon background", bg_hex, "radius", radius)
