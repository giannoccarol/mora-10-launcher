#!/usr/bin/env python3
# Copyright 2026 Lorenzo Giannoccaro
# SPDX-License-Identifier: Apache-2.0
"""Google Play screenshots with a caption: 1080x1920 (9:16), the launcher's near-black, the caption
in Source Sans 3 Semibold (the launcher's own typeface) and the screen below it with round corners.

    python3 tools/store/frame.py shot.png out.png "Active Frames: every open app at a glance"
    python3 tools/store/frame.py square.png out.png "Square screens too" --square

A tall screen loses its status bar and runs off the bottom edge, like a phone resting on the
table. A square one (--square) is shown whole.
"""
import argparse
import os

from PIL import Image, ImageDraw, ImageFont

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
FONT = os.path.join(ROOT, "app", "src", "main", "res", "font", "source_sans_3_semibold.ttf")
BACKGROUND = "#090B10"
TEXT = "#F4F6FA"
ACCENT = "#0C9FE0"
BORDER = "#252B38"
W, H = 1080, 1920


def wrap(draw, text, f, width):
    """One line if it fits, otherwise two lines as even as possible."""
    words = text.split()
    if draw.textlength(text, font=f) <= width or len(words) < 2:
        return [text]
    splits = [(" ".join(words[:i]), " ".join(words[i:])) for i in range(1, len(words))]
    return list(min(splits, key=lambda s: (len(s[0].split()[-1]) <= 2,
                                          max(draw.textlength(s[0], font=f), draw.textlength(s[1], font=f)))))


def rounded(img, radius):
    mask = Image.new("L", img.size, 0)
    ImageDraw.Draw(mask).rounded_rectangle((0, 0, img.width - 1, img.height - 1), radius, fill=255)
    out = Image.new("RGBA", img.size)
    out.paste(img.convert("RGBA"), (0, 0), mask)
    return out


def main():
    p = argparse.ArgumentParser()
    p.add_argument("screen")
    p.add_argument("out")
    p.add_argument("caption")
    p.add_argument("--square", action="store_true", help="a square screen, shown whole")
    p.add_argument("--status-bar", type=int, default=63, help="px of status bar cut from a tall screen")
    a = p.parse_args()

    canvas = Image.new("RGB", (W, H), BACKGROUND)
    draw = ImageDraw.Draw(canvas)
    f = ImageFont.truetype(FONT, 82)
    lines = wrap(draw, a.caption, f, W - 150)
    y = 140
    for line in lines:
        draw.text(((W - draw.textlength(line, font=f)) / 2, y), line, font=f, fill=TEXT)
        y += 100
    # A short accent rule under the caption, the blue of the icon's leaves.
    draw.rounded_rectangle((W / 2 - 36, y + 22, W / 2 + 36, y + 30), 4, fill=ACCENT)
    top = y + 80

    shot = Image.open(a.screen).convert("RGB")
    if a.square:
        side = 940
        screen = rounded(shot.resize((side, side), Image.LANCZOS), 48)
        x = (W - side) // 2
        sy = top + (H - top - side) // 2 - 40
        canvas.paste(screen, (x, sy), screen)
        ImageDraw.Draw(canvas).rounded_rectangle((x - 1, sy - 1, x + side, sy + side), 49, outline=BORDER, width=3)
    else:
        screen = shot.crop((0, a.status_bar, shot.width, shot.height))
        scale = 860 / screen.width
        screen = rounded(screen.resize((860, round(screen.height * scale)), Image.LANCZOS), 54)
        x = (W - screen.width) // 2
        canvas.paste(screen, (x, top), screen)
        ImageDraw.Draw(canvas).rounded_rectangle((x - 1, top - 1, x + screen.width, top + screen.height), 55,
                                                 outline=BORDER, width=3)
    canvas.save(a.out, optimize=True)


if __name__ == "__main__":
    main()
