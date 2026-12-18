#!/usr/bin/env python3
# Copyright 2026 Lorenzo Giannoccaro
# SPDX-License-Identifier: Apache-2.0
"""Google Play artwork: the 512x512 icon and the 1024x500 feature graphic in English and Italian.

    python3 tools/store/make_graphics.py docs/release/graphics

Needs rsvg-convert (librsvg) for the icon and Pillow. The feature graphic shows the square home
screen from docs/release/screenshots/raw/square/01-home.png on the launcher's own wallpaper.
"""
import math
import os
import subprocess
import sys
import tempfile

from PIL import Image, ImageDraw, ImageFilter, ImageFont

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
FONTS = os.path.join(ROOT, "app", "src", "main", "res", "font")
ICON_SVG = os.path.join(ROOT, "docs", "icon.svg")
SQUARE_HOME = os.path.join(ROOT, "docs", "release", "screenshots", "raw", "square", "01-home.png")
ACCENT = (12, 159, 224)

TAGLINE = {
    "en": "Active Frames, the Hub and a search that acts",
    "it": "Active Frames, l'Hub e una ricerca che agisce",
}


def icon_png(size, square):
    """The icon as a PNG. Google Play wants a full square: it rounds the corners itself."""
    svg = open(ICON_SVG, encoding="utf-8").read()
    if square:
        svg = svg.replace('rx="118" fill="url(#bg)"', 'fill="url(#bg)"')
    with tempfile.TemporaryDirectory() as d:
        src = os.path.join(d, "icon.svg")
        out = os.path.join(d, "icon.png")
        open(src, "w", encoding="utf-8").write(svg)
        subprocess.run(["rsvg-convert", "-w", str(size), "-h", str(size), src, "-o", out], check=True)
        return Image.open(out).convert("RGBA")


def rings(w, h):
    """The launcher's wallpaper (Wallpapers.rings), drawn the same way."""
    img = Image.new("RGB", (w, h))
    px = img.load()
    for y in range(h):
        for x in range(w):
            t = min(1.0, max(0.0, (x * 0.4 + y) / (w * 0.4 * 0.4 + h)))
            px[x, y] = tuple(round(a + (b - a) * t) for a, b in zip((7, 8, 11), (20, 26, 36)))
    cx, cy, unit = w * 0.86, h * 1.15, max(w, h) * 0.75
    glow = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    gd = ImageDraw.Draw(glow)
    gd.ellipse((cx - unit * 0.9, cy - unit * 0.9, cx + unit * 0.9, cy + unit * 0.9), fill=ACCENT + (60,))
    glow = glow.filter(ImageFilter.GaussianBlur(unit * 0.25))
    img.paste(glow, (0, 0), glow)
    d = ImageDraw.Draw(img, "RGBA")
    r, n = unit * 0.10, 0
    while r < unit * 1.7:
        lit = n % 6 == 2
        fade = max(0.0, 1 - r / (unit * 1.7))
        alpha = round(255 * ((0.20 + 0.45 * fade) if lit else (0.03 + 0.11 * fade)))
        color = ACCENT + (alpha,) if lit else (255, 255, 255, alpha)
        width = max(1, round(unit * (0.0035 if lit else 0.0020)))
        d.ellipse((cx - r, cy - r, cx + r, cy + r), outline=color, width=width)
        r += unit * 0.052
        n += 1
    return img


def rounded(img, radius):
    mask = Image.new("L", img.size, 0)
    ImageDraw.Draw(mask).rounded_rectangle((0, 0, img.width - 1, img.height - 1), radius, fill=255)
    out = Image.new("RGBA", img.size)
    out.paste(img.convert("RGBA"), (0, 0), mask)
    return out


def feature(lang):
    w, h = 1024, 500
    img = rings(w, h).convert("RGBA")
    d = ImageDraw.Draw(img)
    icon = icon_png(132, square=False)
    img.paste(icon, (64, 84), icon)
    title = ImageFont.truetype(os.path.join(FONTS, "source_sans_3_semibold.ttf"), 58)
    tag = ImageFont.truetype(os.path.join(FONTS, "source_sans_3_regular.ttf"), 31)
    d.text((64, 254), "Mora 10 Launcher", font=title, fill=(244, 246, 250))
    # The tagline on two lines when it is long, split at the comma.
    words = TAGLINE[lang]
    lines = [words] if d.textlength(words, font=tag) <= 470 else [s.strip() for s in words.split(",", 1)]
    if len(lines) == 2:
        lines[0] += ","
    y = 336
    for line in lines:
        d.text((66, y), line, font=tag, fill=(174, 182, 198))
        y += 40
    d.rounded_rectangle((66, 232, 126, 238), 3, fill=ACCENT)
    home = Image.open(SQUARE_HOME).convert("RGB").resize((400, 400), Image.LANCZOS)
    home = rounded(home, 26)
    x, y = w - 400 - 56, (h - 400) // 2
    shadow = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    ImageDraw.Draw(shadow).rounded_rectangle((x + 6, y + 14, x + 406, y + 414), 28, fill=(0, 0, 0, 150))
    shadow = shadow.filter(ImageFilter.GaussianBlur(18))
    img.paste(shadow, (0, 0), shadow)
    img.paste(home, (x, y), home)
    d.rounded_rectangle((x - 1, y - 1, x + 400, y + 400), 27, outline=(37, 43, 56), width=2)
    return img.convert("RGB")


def main():
    out = sys.argv[1] if len(sys.argv) > 1 else os.path.join(ROOT, "docs", "release", "graphics")
    os.makedirs(out, exist_ok=True)
    icon_png(512, square=True).save(os.path.join(out, "icon-512.png"), optimize=True)
    for lang in ("en", "it"):
        suffix = "" if lang == "en" else "-it"
        feature(lang).save(os.path.join(out, "feature-graphic-1024x500%s.png" % suffix), optimize=True)
    print("written to", out)


if __name__ == "__main__":
    main()
