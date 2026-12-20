#!/usr/bin/env python3
# Copyright 2026 Lorenzo Giannoccaro
# SPDX-License-Identifier: Apache-2.0
"""Writes the launcher's icon everywhere it is used, from its drawings in docs/icon-source/.

    python3 tools/icon.py [preview-dir]   (from the repository root)

mora-10.svg is the berry alone on a transparent ground: a blackberry whose drupelets are keyboard
keys, two blue leaves, a stem and the number ten. mora-10-monocromo-semplice.svg is the same berry
in one flat colour, on the same canvas, for themed icons; mora-10-monocromo.svg (drawn in lines)
and mora-10-sfondo-grigio.svg (on grey, with a shadow) are kept with them and not used. It is drawn with many soft gradients that
Android's vector drawables cannot draw, so the front layer of the adaptive icon is a bitmap made
from it for each screen density. The berry is fitted in a circle SAFE units wide, centred, on the
108-unit grid of the layer: inside the 66-unit safe zone, so no launcher's mask cuts it.

Writes:
  app/src/main/res/mipmap-*/ic_launcher_foreground.png   adaptive icon, front layer
  app/src/main/res/drawable/ic_launcher_background.xml   adaptive icon, back layer (white)
  app/src/main/res/drawable/ic_launcher_monochrome.xml   themed icon layer (a vector drawable)
  app/src/main/res/mipmap-anydpi-v26/ic_launcher.xml     the adaptive icon
  app/src/main/res/mipmap-anydpi-v33/ic_launcher.xml     the same with its monochrome layer
  docs/icon.svg, docs/icon.png                           the icon for the README and the web
  app/src/main/res/drawable-nodpi/setup_welcome_main.png the berry in the guide's welcome picture

tools/store/make_graphics.py makes the Google Play icon and feature graphic with `icon_svg`. The
first-launch guide's welcome picture (tools/setup_art.py) has the same berry as its subject, with
the hard shadow of the guide's pictures: that layer is a bitmap written here, not a vector.
With a preview directory, the icon is also drawn there under the usual masks and at small sizes.
Needs rsvg-convert (librsvg) and Pillow.
"""
import functools
import math
import os
import re
import subprocess
import sys
import tempfile

from PIL import Image

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
RES = os.path.join(ROOT, "app", "src", "main", "res")
SOURCE = os.path.join(ROOT, "docs", "icon-source", "mora-10.svg")
MONO = os.path.join(ROOT, "docs", "icon-source", "mora-10-monocromo-semplice.svg")

BACKGROUND = "#FFFFFF"
SAFE = 61.0          # the berry fits a circle this wide on the 108-unit grid (the safe zone is 66)
CORNER = 118 / 512   # rounding of the tile in docs/icon.svg, as a share of its side
DENSITIES = {"mdpi": 1.0, "hdpi": 1.5, "xhdpi": 2.0, "xxhdpi": 3.0, "xxxhdpi": 4.0}


def rsvg(svg_text, out_png, width, height=None):
    with tempfile.TemporaryDirectory() as d:
        src = os.path.join(d, "icon.svg")
        with open(src, "w", encoding="utf-8") as fh:
            fh.write(svg_text)
        subprocess.run(["rsvg-convert", "-w", str(width), "-h", str(height or width), src, "-o", out_png],
                       check=True)


def source():
    """The drawing's root element (for its namespaces), its inner markup and its side."""
    text = open(SOURCE, encoding="utf-8").read()
    root = re.search(r"<svg\b[^>]*>", text)
    inner = text[root.end():text.rindex("</svg>")]
    side = float(re.search(r'viewBox="0 0 ([\d.]+) ', root.group(0)).group(1))
    namespaces = " ".join(re.findall(r'xmlns(?::\w+)?="[^"]*"', root.group(0)))
    return namespaces, inner, side


@functools.lru_cache(maxsize=None)
def fit():
    """The centre of the smallest circle around the berry (on its upright axis through the middle
    of its ink) and that circle's radius, in the drawing's units."""
    _, _, side = source()
    with tempfile.TemporaryDirectory() as d:
        png = os.path.join(d, "fit.png")
        rsvg(open(SOURCE, encoding="utf-8").read(), png, 1024)
        alpha = Image.open(png).convert("RGBA").getchannel("A")
    px = alpha.load()
    ink = [(x, y) for y in range(0, 1024, 2) for x in range(0, 1024, 2) if px[x, y] > 24]
    cx = sum(p[0] for p in ink) / len(ink)
    # Only the edge decides the circle: keep the outermost ink of each row and each column.
    rows, cols = {}, {}
    for x, y in ink:
        lo, hi = rows.get(y, (x, x))
        rows[y] = (min(lo, x), max(hi, x))
        lo, hi = cols.get(x, (y, y))
        cols[x] = (min(lo, y), max(hi, y))
    pts = [(x, y) for y, xs in rows.items() for x in xs] + [(x, y) for x, ys in cols.items() for y in ys]
    best = None
    for cy in range(256, 768):
        r = max((x - cx) ** 2 + (y - cy) ** 2 for x, y in pts)
        if best is None or r < best[1]:
            best = (cy, r)
    unit = side / 1024
    return cx * unit, best[0] * unit, math.sqrt(best[1]) * unit


@functools.lru_cache(maxsize=None)
def bounds():
    """The box around the berry's ink, in the drawing's units."""
    _, _, side = source()
    with tempfile.TemporaryDirectory() as d:
        png = os.path.join(d, "bounds.png")
        rsvg(open(SOURCE, encoding="utf-8").read(), png, 1024)
        box = Image.open(png).convert("RGBA").getchannel("A").point(lambda v: 255 if v > 24 else 0).getbbox()
    unit = side / 1024
    return tuple(v * unit for v in box)


GUIDE_INK = (0x15, 0x17, 0x1E)  # tools/setup_art.py INK
GUIDE_SCALE = 4                  # pixels per unit of the guide's 240-unit frame


def guide_berry():
    """The subject of the guide's welcome picture: the berry 140 units tall, centred on (120, 126)
    of the 240-unit frame, with a hard shadow 2 units right and 3 down (a little closer than on
    the other pictures of the guide: the berry has its own outline)."""
    namespaces, inner, _ = source()
    x0, y0, x1, y1 = bounds()
    k = 140.0 / (y1 - y0)
    size = 240 * GUIDE_SCALE
    svg = ('<svg %s width="%d" height="%d" viewBox="0 0 240 240"><g transform="translate(120 126) scale(%.6f) '
           'translate(%.3f %.3f)">%s</g></svg>' % (namespaces, size, size, k, -(x0 + x1) / 2, -(y0 + y1) / 2, inner))
    with tempfile.TemporaryDirectory() as d:
        png = os.path.join(d, "berry.png")
        rsvg(svg, png, size)
        berry = Image.open(png).convert("RGBA")
    shadow = Image.new("RGBA", berry.size, GUIDE_INK + (0,))
    shadow.putalpha(berry.getchannel("A"))
    out = Image.new("RGBA", berry.size, (0, 0, 0, 0))
    out.alpha_composite(shadow, (2 * GUIDE_SCALE, 3 * GUIDE_SCALE))
    out.alpha_composite(berry)
    return out


def icon_svg(size, corner=CORNER, background=BACKGROUND, view=(18, 18, 72, 72), clip=None):
    """The icon as one SVG: by default the visible middle of the adaptive icon (18 to 90 on its
    grid) on a rounded tile, `size` pixels wide. corner=0 gives a full square (Google Play rounds
    it itself), background=None leaves the ground clear, and view=(0, 0, 108, 108) gives the
    whole front layer. `clip` is SVG path data in grid units that the icon is cut to."""
    namespaces, inner, _ = source()
    cx, cy, r = fit()
    k = SAFE / 2 / r
    vx, vy, vw, vh = view
    out = ['<?xml version="1.0" encoding="UTF-8"?>',
           "<!-- Mora 10 Launcher icon, written by tools/icon.py from docs/icon-source.svg. -->",
           '<svg %s width="%d" height="%d" viewBox="%g %g %g %g">' % (namespaces, size, size, vx, vy, vw, vh)]
    if clip:
        out.append('<clipPath id="tile-clip"><path d="%s"/></clipPath><g clip-path="url(#tile-clip)">' % clip)
    if background:
        out.append('<rect x="%g" y="%g" width="%g" height="%g" rx="%.3f" fill="%s"/>'
                   % (vx, vy, vw, vh, vw * corner, background))
    out.append('<g transform="translate(54 54) scale(%.6f) translate(%.3f %.3f)">' % (k, -cx, -cy))
    out.append(inner.strip())
    out.append("</g>")
    if clip:
        out.append("</g>")
    out.append("</svg>")
    return "\n".join(out) + "\n"


def icon_png(size, square=False):
    """The icon as a Pillow image, `size` pixels wide."""
    with tempfile.TemporaryDirectory() as d:
        png = os.path.join(d, "icon.png")
        rsvg(icon_svg(size, 0 if square else CORNER), png, size)
        return Image.open(png).convert("RGBA")


def mono_xml():
    """The flat berry as a vector drawable on the front layer's grid, placed as the colour one."""
    text = open(MONO, encoding="utf-8").read()
    paths = re.findall(r'<path\b[^>]*\bd="([^"]+)"', text)
    if "transform=" in text or not paths:
        raise SystemExit("the monochrome drawing must be plain paths without transforms")
    cx, cy, r = fit()
    k = SAFE / 2 / r
    out = ['<?xml version="1.0" encoding="utf-8"?>',
           "<!-- Mora 10 Launcher icon, monochrome layer for themed icons (Android 13 and later): the",
           "     system tints it. Written by tools/icon.py from docs/icon-source/%s. -->" % os.path.basename(MONO),
           '<vector xmlns:android="http://schemas.android.com/apk/res/android"',
           '    android:width="108dp"',
           '    android:height="108dp"',
           '    android:viewportWidth="108"',
           '    android:viewportHeight="108">',
           '    <group android:scaleX="%.6f" android:scaleY="%.6f" android:translateX="%.4f" android:translateY="%.4f">'
           % (k, k, 54 - cx * k, 54 - cy * k)]
    for d in paths:
        out.append('        <path android:fillColor="#FFFFFFFF" android:fillType="evenOdd" android:pathData="%s" />'
                   % " ".join(d.split()))
    out.append("    </group>")
    out.append("</vector>")
    return "\n".join(out) + "\n"


ADAPTIVE = """<?xml version="1.0" encoding="utf-8"?>
<!-- The launcher's icon: the berry of docs/icon-source.svg on white. Written by tools/icon.py. -->
<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">
    <background android:drawable="@drawable/ic_launcher_background" />
    <foreground android:drawable="@mipmap/ic_launcher_foreground" />
</adaptive-icon>
"""

ADAPTIVE_THEMED = """<?xml version="1.0" encoding="utf-8"?>
<!-- The launcher's icon with its monochrome layer for themed icons (Android 13 and later); earlier
     versions read mipmap-anydpi-v26. Written by tools/icon.py. -->
<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">
    <background android:drawable="@drawable/ic_launcher_background" />
    <foreground android:drawable="@mipmap/ic_launcher_foreground" />
    <monochrome android:drawable="@drawable/ic_launcher_monochrome" />
</adaptive-icon>
"""

BACK = """<?xml version="1.0" encoding="utf-8"?>
<!-- Mora 10 Launcher icon, background layer. Written by tools/icon.py. -->
<shape xmlns:android="http://schemas.android.com/apk/res/android" android:shape="rectangle">
    <solid android:color="%s" />
</shape>
""" % BACKGROUND


def write(path, text):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8") as fh:
        fh.write(text)


def previews(out):
    """The icon under a circle, a squircle and a rounded square, and in a circle at small sizes."""
    os.makedirs(out, exist_ok=True)
    circle = "M18 54 A36 36 0 1 0 90 54 A36 36 0 1 0 18 54 Z"
    pts = []
    for i in range(96):
        t = 2 * math.pi * i / 96
        c, s = math.cos(t), math.sin(t)
        pts.append("%.2f %.2f" % (54 + 36 * math.copysign(abs(c) ** 0.4, c), 54 + 36 * math.copysign(abs(s) ** 0.4, s)))
    squircle = "M" + " L".join(pts) + " Z"
    rsvg(icon_svg(512, 0, clip=circle), os.path.join(out, "icon-circle.png"), 512)
    rsvg(icon_svg(512, 0, clip=squircle), os.path.join(out, "icon-squircle.png"), 512)
    rsvg(icon_svg(512, 0.2), os.path.join(out, "icon-rounded.png"), 512)
    rsvg(icon_svg(432, 0, view=(0, 0, 108, 108)), os.path.join(out, "layer-with-safe-zone.png"), 432)
    themed = icon_svg(512, 0, "#1F2A44", clip=circle)
    mono = open(MONO, encoding="utf-8").read()
    mono_inner = mono[re.search(r"<svg\b[^>]*>", mono).end():mono.rindex("</svg>")].replace('fill="#000000"', 'fill="#D3E3FD"')
    themed = re.sub(r'(<g transform="[^"]*">)\n.*\n(</g>\n</g>\n</svg>)', lambda m: m.group(1) + mono_inner + m.group(2),
                    themed, flags=re.S)
    rsvg(themed, os.path.join(out, "icon-themed.png"), 512)
    for px in (48, 72, 96, 144):
        rsvg(icon_svg(px, 0, clip=circle), os.path.join(out, "icon-circle-%d.png" % px), px)
    print("previews in", out)


def main():
    for name, scale in DENSITIES.items():
        size = round(108 * scale)
        path = os.path.join(RES, "mipmap-" + name, "ic_launcher_foreground.png")
        os.makedirs(os.path.dirname(path), exist_ok=True)
        with tempfile.TemporaryDirectory() as d:
            png = os.path.join(d, "layer.png")
            rsvg(icon_svg(size, 0, None, (0, 0, 108, 108)), png, size)
            Image.open(png).save(path, optimize=True)
    write(os.path.join(RES, "drawable", "ic_launcher_background.xml"), BACK)
    write(os.path.join(RES, "mipmap-anydpi-v26", "ic_launcher.xml"), ADAPTIVE)
    write(os.path.join(RES, "mipmap-anydpi-v33", "ic_launcher.xml"), ADAPTIVE_THEMED)
    write(os.path.join(RES, "drawable", "ic_launcher_monochrome.xml"), mono_xml())
    write(os.path.join(ROOT, "docs", "icon.svg"), icon_svg(512))
    icon_png(256).save(os.path.join(ROOT, "docs", "icon.png"), optimize=True)
    guide = os.path.join(RES, "drawable-nodpi", "setup_welcome_main.png")
    os.makedirs(os.path.dirname(guide), exist_ok=True)
    guide_berry().save(guide, optimize=True)
    if len(sys.argv) > 1:
        previews(sys.argv[1])
    print("icon written")


if __name__ == "__main__":
    main()
