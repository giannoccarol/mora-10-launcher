#!/usr/bin/env python3
# Copyright 2026 Lorenzo Giannoccaro
# SPDX-License-Identifier: Apache-2.0
"""Draws the launcher's icons (Glyph.java) on one sheet, to look at them without building.

Usage: python3 tools/glyph_preview.py out.png [NAME ...]   (from the repository root; needs rsvg-convert)

Reads the path descriptions straight from Glyph.java, so what is shown is what the app draws.
Lines are drawn as the app draws them at their usual weight; shapes that begin with "F:" are
filled with the even-odd rule, as in Glyph.parse.
"""
import math
import re
import subprocess
import sys

SRC = "app/src/main/java/io/github/giannoccarol/mora10/Glyph.java"


def specs():
    text = open(SRC, encoding="utf-8").read()
    out = {}
    for name, body in re.findall(r"public static final String (\w+) =(.*?);", text, re.S):
        value = ""
        for part in body.split("+"):
            part = part.strip()
            m = re.fullmatch(r'"(.*)"', part, re.S)
            value += m.group(1) if m else out.get(part, "")
        out[name] = value
    return out


def to_svg_path(spec):
    s = spec[2:] if spec.startswith("F:") else spec
    toks = re.findall(r"[A-Za-z]|-?\d*\.?\d+", s)
    d = []
    i = 0
    need = {"M": 2, "L": 2, "H": 1, "V": 1, "C": 6, "Z": 0, "O": 3, "E": 4, "R": 5}
    while i < len(toks):
        c = toks[i]
        a = [float(v) for v in toks[i + 1:i + 1 + need[c]]]
        i += 1 + need[c]
        if c in "MLHVC":
            d.append(c + " " + " ".join("%g" % v for v in a))
        elif c == "Z":
            d.append("Z")
        elif c in "OE":
            cx, cy = a[0], a[1]
            rx, ry = (a[2], a[2]) if c == "O" else (a[2], a[3])
            d.append("M %g %g A %g %g 0 1 0 %g %g A %g %g 0 1 0 %g %g Z" % (cx - rx, cy, rx, ry, cx + rx, cy, rx, ry, cx - rx, cy))
        elif c == "R":
            l, t, r, b, q = a
            q = min(q, (r - l) / 2, (b - t) / 2)
            d.append("M %g %g H %g A %g %g 0 0 1 %g %g V %g A %g %g 0 0 1 %g %g H %g A %g %g 0 0 1 %g %g V %g A %g %g 0 0 1 %g %g Z" % (
                l + q, t, r - q, q, q, r, t + q, b - q, q, q, r - q, b, l + q, q, q, l, b - q, t + q, q, q, l + q, t))
    return " ".join(d)


def main():
    out = sys.argv[1]
    all_specs = specs()
    names = sys.argv[2:] or list(all_specs)
    cols = min(8, max(1, len(names)))
    rows = math.ceil(len(names) / cols)
    cell = 120
    svg = ['<svg xmlns="http://www.w3.org/2000/svg" width="%d" height="%d">' % (cols * cell, rows * (cell + 22)),
           '<rect width="100%" height="100%" fill="#101622"/>']
    for n, name in enumerate(names):
        spec = all_specs[name]
        x = (n % cols) * cell + 24
        y = (n // cols) * (cell + 22) + 16
        style = ('fill="#fff" fill-rule="evenodd"' if spec.startswith("F:")
                 else 'fill="none" stroke="#fff" stroke-width="1.9" stroke-linecap="round" stroke-linejoin="round"')
        svg.append('<g transform="translate(%d %d) scale(3)"><path d="%s" %s/></g>' % (x, y, to_svg_path(spec), style))
        svg.append('<text x="%d" y="%d" fill="#8fa0bd" font-family="sans-serif" font-size="11" text-anchor="middle">%s</text>'
                   % (x + 36, y + 92, name))
    svg.append("</svg>")
    subprocess.run(["rsvg-convert", "-o", out], input="\n".join(svg).encode(), check=True)


if __name__ == "__main__":
    main()
