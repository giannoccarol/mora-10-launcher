#!/usr/bin/env python3
# Copyright 2026 Lorenzo Giannoccaro
# SPDX-License-Identifier: Apache-2.0
"""The launcher's berry as flat vector shapes, for the pictures of the first-launch guide.

The icon itself is drawn in docs/icon-source.svg and written out by tools/icon.py; this is the
same berry redrawn with few shapes so the guide's welcome picture can show it in the guide's own
style (tools/setup_art.py, `berry`): eighteen keycaps with their faces set a little high and turned
out towards the side they sit on, an ink outline around the whole fruit, two blue leaves, a stem
and "10" on the middle key of the last row, in Source Sans 3 Semibold.

Shapes are given in the frame they were sketched in (ART units, about 2000 across); `berry_items`
maps them with any point function.
"""
import math
import os

from fontTools.pens.svgPathPen import SVGPathPen
from fontTools.pens.transformPen import TransformPen
from fontTools.ttLib import TTFont

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
RES = os.path.join(ROOT, "app", "src", "main", "res")
FONT = os.path.join(RES, "font", "source_sans_3_semibold.ttf")

INK = "#16121F"
BODY = "#1E192B"
FACE_HI = "#4E4868"
FACE_MID = "#363049"
FACE_LO = "#262131"
RIM = "#9088B4"
SHINE = "#FFFFFF"
LEAF = "#2BC2F5"
LEAF_DARK = "#1593D2"
TEN = "#EEECF4"

OUTLINE = 22.0      # the ink around the whole fruit, in ART units
GAP = 13.0          # the ink between two keys
STEM_W = 48.0
PAD = 10.0          # keys overlap their neighbours by this much, so only the gap line shows

# The keys, back to front: (left, top, right, bottom). Rows of 5, 5, 4 and 3, and the bottom one,
# which shows only below the last row. Symmetric about x = 965.
CX = 965.0
NUB = (830, 1478, 1100, 1596)
ROWS = [
    [(548, 612, 700, 812), (1230, 612, 1382, 812), (650, 618, 858, 832), (1072, 618, 1280, 832),
     (855, 628, 1075, 842)],
    [(470, 800, 636, 1045), (1294, 800, 1460, 1045), (640, 838, 850, 1062), (1080, 838, 1290, 1062),
     (855, 852, 1075, 1070)],
    [(512, 1052, 716, 1290), (1214, 1052, 1418, 1290), (728, 1082, 955, 1300), (975, 1082, 1202, 1300)],
    [(640, 1290, 848, 1500), (1082, 1290, 1290, 1500), (855, 1300, 1075, 1510)],
]
ROWS = [[(x0 - PAD, y0 - PAD, x1 + PAD, y1 + PAD) for x0, y0, x1, y1 in row] for row in ROWS]
TEN_KEY = ROWS[3][2]

LEAF_L = ((618, 418), [((760, 392), (885, 425), (948, 560)), "L", (952, 660), "L", (780, 660),
                       ((700, 612), (640, 530), (618, 418))])
LEAF_L_SHADE = ((618, 418), [((720, 470), (850, 540), (948, 625)), "L", (952, 660), "L", (780, 660),
                             ((700, 612), (640, 530), (618, 418))])
LEAF_L_RIB = ((618, 418), [((720, 470), (850, 540), (948, 625)), ((835, 568), (705, 492), (618, 418))])
LEAF_R = ((985, 600), [((1000, 420), (1165, 340), (1328, 338)), ((1340, 470), (1290, 582), (1180, 646)),
                       "L", (1000, 660)])
LEAF_R_SHADE = ((1328, 338), [((1250, 398), (1110, 470), (1010, 652)), "L", (1180, 646),
                              ((1290, 582), (1340, 470), (1328, 338))])
LEAF_R_RIB = ((1328, 338), [((1250, 398), (1110, 470), (1010, 652)), ((1120, 496), (1256, 414), (1328, 338))])
STEM = ((940, 660), (945, 525), (925, 432), (882, 350))


def f(v):
    s = "%.2f" % v
    s = s.rstrip("0").rstrip(".")
    return "0" if s in ("-0", "") else s


def mix(a, b, t):
    a = [int(a[i:i + 2], 16) for i in (1, 3, 5)]
    b = [int(b[i:i + 2], 16) for i in (1, 3, 5)]
    return "#%02X%02X%02X" % tuple(round(x + (y - x) * t) for x, y in zip(a, b))


def bezier(p0, p1, p2, p3, t):
    u = 1 - t
    return (u ** 3 * p0[0] + 3 * u * u * t * p1[0] + 3 * u * t * t * p2[0] + t ** 3 * p3[0],
            u ** 3 * p0[1] + 3 * u * u * t * p1[1] + 3 * u * t * t * p2[1] + t ** 3 * p3[1])


class Pen:
    """Writes path data in the output frame: T maps an ART point there, k scales lengths."""

    def __init__(self, T, k):
        self.T, self.k = T, k

    def p(self, x, y):
        X, Y = self.T(x, y)
        return "%s %s" % (f(X), f(Y))

    def rrect(self, x0, y0, x1, y1, r):
        r = min(r, (x1 - x0) / 2, (y1 - y0) / 2)
        R = f(r * self.k)
        arc = " A%s %s 0 0 1 " % (R, R)
        return ("M" + self.p(x0 + r, y0) + " L" + self.p(x1 - r, y0) + arc + self.p(x1, y0 + r) +
                " L" + self.p(x1, y1 - r) + arc + self.p(x1 - r, y1) + " L" + self.p(x0 + r, y1) + arc +
                self.p(x0, y1 - r) + " L" + self.p(x0, y0 + r) + arc + self.p(x0 + r, y0) + " Z")

    def curve(self, shape, close=True):
        start, parts = shape
        out = ["M" + self.p(*start)]
        it = iter(parts)
        for part in it:
            if part == "L":
                out.append("L" + self.p(*next(it)))
            else:
                out.append("C" + " ".join(self.p(*q) for q in part))
        return " ".join(out) + (" Z" if close else "")

    def arc(self, cx, cy, r, a0, a1):
        x0, y0 = cx + r * math.cos(math.radians(a0)), cy + r * math.sin(math.radians(a0))
        x1, y1 = cx + r * math.cos(math.radians(a1)), cy + r * math.sin(math.radians(a1))
        R = f(r * self.k)
        return "M%s A%s %s 0 0 1 %s" % (self.p(x0, y0), R, R, self.p(x1, y1))

    def polyline(self, pts):
        return "M" + " L".join(self.p(*q) for q in pts)


# ---- the drawing -----------------------------------------------------------------------------
# An item is a dict: d (path data), and fill (a colour), grad ((x0, y0, x1, y1, c0, c1) in the
# output frame) or stroke (colour, width in the output frame, round ends); alpha; even_odd; and
# silhouette=True on the ink shapes that together make the outline of the whole icon.


def radius(x0, y0, x1, y1):
    w, h = x1 - x0, y1 - y0
    return 0.5 * h if w > 1.6 * h else 0.40 * min(w, h)


def hull(pts):
    """The convex hull of some points, in order around."""
    pts = sorted(set(pts))

    def cross(o, a, b):
        return (a[0] - o[0]) * (b[1] - o[1]) - (a[1] - o[1]) * (b[0] - o[0])
    lower, upper = [], []
    for p in pts:
        while len(lower) >= 2 and cross(lower[-2], lower[-1], p) <= 0:
            lower.pop()
        lower.append(p)
    for p in reversed(pts):
        while len(upper) >= 2 and cross(upper[-2], upper[-1], p) <= 0:
            upper.pop()
        upper.append(p)
    return lower[:-1] + upper[:-1]


def key_items(pen, box, ten_paths=None):
    x0, y0, x1, y1 = box
    w, h = x1 - x0, y1 - y0
    r = radius(*box)
    k = pen.k
    out = [dict(d=pen.rrect(x0 - GAP, y0 - GAP, x1 + GAP, y1 + GAP, r + GAP), fill=INK),
           dict(d=pen.rrect(x0, y0, x1, y1, r), fill=BODY)]
    # The face is turned out towards the side the key sits on, as on a round fruit.
    o = max(-1.0, min(1.0, ((x0 + x1) / 2 - CX) / 480))
    left, right = w * (0.12 + 0.10 * o), w * (0.12 - 0.10 * o)
    fx0, fx1 = x0 + max(w * 0.045, left), x1 - max(w * 0.045, right)
    fy0, fy1 = y0 + h * 0.06, y0 + h * 0.76
    fr = min(r * 0.86, 0.30 * min(fx1 - fx0, fy1 - fy0))  # squarer than the cap: a key, not a bead
    # The light comes from the top left of the fruit.
    light = max(0.0, min(1.0, 0.5 + ((x0 + x1) / 2 - CX) / 1100 + ((y0 + y1) / 2 - 1060) / 1100))
    c0 = mix(FACE_HI, FACE_MID, light)
    c1 = mix(FACE_MID, FACE_LO, light)
    # Lit from above and a little from the left: the face darkens towards its lower edge.
    gx0, gy0 = pen.T(fx0 + (fx1 - fx0) * 0.25, fy0)
    gx1, gy1 = pen.T(fx0 + (fx1 - fx0) * 0.6, fy1)
    face = pen.rrect(fx0, fy0, fx1, fy1, fr)
    if ten_paths:
        out.append(dict(d=face + " " + ten_paths, grad=(gx0, gy0, gx1, gy1, c0, c1), even_odd=True))
    else:
        out.append(dict(d=face, grad=(gx0, gy0, gx1, gy1, c0, c1)))
    inset = (fx1 - fx0) * 0.075
    out.append(dict(d=pen.rrect(fx0 + inset, fy0 + inset, fx1 - inset, fy1 - inset, fr - inset),
                    stroke=RIM, width=4 * k, alpha=0.20 - 0.10 * light))
    cr = fr - inset
    out.append(dict(d=pen.arc(fx0 + inset + cr, fy0 + inset + cr, cr * 0.62, 196, 252),
                    stroke=SHINE, width=max(9.0, w * 0.05) * k, alpha=0.92 - 0.42 * light))
    if ten_paths:
        out.append(dict(d=ten_paths, fill=TEN))
    return out


def ten(pen, box):
    """The digits 1 and 0 from Source Sans 3 Semibold, centred on the face of the key."""
    font = TTFont(FONT)
    gs = font.getGlyphSet()
    cmap = font.getBestCmap()
    upm = font["head"].unitsPerEm
    x0, y0, x1, y1 = box
    cap = (y1 - y0) * 0.29
    scale = cap / 650.0  # Source Sans 3 has a cap height and figure height of 650 units.
    names = [cmap[ord(c)] for c in "10"]
    widths = [gs[n].width for n in names]
    total = sum(widths) * scale - 0.04 * upm * scale
    x = (x0 + x1) / 2 - total / 2
    base = y0 + (y1 - y0) * 0.41 + cap / 2
    paths = []
    for n, adv in zip(names, widths):
        def tr(px, py, x=x):
            return pen.T(x + px * scale, base - py * scale)
        svg = SVGPathPen(gs, ntos=f)
        gs[n].draw(TransformPen(svg, _Affine(tr)))
        paths.append(svg.getCommands())
        x += adv * scale - 0.04 * upm * scale
    return " ".join(paths)


class _Affine:
    """A transform for TransformPen built from a point function (it is affine, so this holds)."""

    def __init__(self, tr):
        ox, oy = tr(0, 0)
        ax, ay = tr(1, 0)
        bx, by = tr(0, 1)
        self.m = (ax - ox, ay - oy, bx - ox, by - oy, ox, oy)

    def __iter__(self):
        return iter(self.m)

    def __len__(self):
        return 6

    def __getitem__(self, i):
        return self.m[i]


def stem_shade(pen):
    pts = []
    for i in range(0, 15):
        t = 0.04 + 0.78 * i / 14
        a = bezier(*STEM, t)
        b = bezier(*STEM, t + 0.01)
        dx, dy = b[0] - a[0], b[1] - a[1]
        n = math.hypot(dx, dy)
        nx, ny = -dy / n, dx / n  # to the right of the way up
        if nx < 0:
            nx, ny = -nx, -ny
        pts.append((a[0] + nx * 11, a[1] + ny * 11))
    return pen.polyline(pts)


def berry_items(T, k):
    """The whole icon, back to front, for a pen that maps ART points with T and lengths with k."""
    pen = Pen(T, k)
    items = []
    stem = "M%s C%s" % (pen.p(*STEM[0]), " ".join(pen.p(*q) for q in STEM[1:]))
    # The ink: one outline around leaves, stem and fruit.
    for leaf in (LEAF_L, LEAF_R):
        items.append(dict(d=pen.curve(leaf), stroke=INK, width=2 * OUTLINE * k, silhouette=True))
    items.append(dict(d=stem, stroke=INK, width=(STEM_W + 2 * OUTLINE) * k, silhouette=True))
    keys = [NUB] + [b for row in ROWS for b in row]
    ink = " ".join(pen.rrect(x0 - OUTLINE, y0 - OUTLINE, x1 + OUTLINE, y1 + OUTLINE, radius(x0, y0, x1, y1) + OUTLINE)
                   for x0, y0, x1, y1 in keys)
    # Where four rounded corners meet the outlines leave a hole: fill the inside of the fruit.
    core = hull([((x0 + x1) / 2, (y0 + y1) / 2) for x0, y0, x1, y1 in keys])
    ink += " " + pen.polyline(core) + " Z"
    items.append(dict(d=ink, fill=INK, silhouette=True))
    # Leaves and stem.
    for leaf, shade in ((LEAF_L, LEAF_L_SHADE), (LEAF_R, LEAF_R_SHADE)):
        items.append(dict(d=pen.curve(leaf), fill=LEAF))
        items.append(dict(d=pen.curve(shade), fill=LEAF_DARK))
    items.append(dict(d=stem, stroke=LEAF, width=STEM_W * k))
    items.append(dict(d=stem_shade(pen), stroke=LEAF_DARK, width=12 * k))
    # The keys, back to front.
    for box in keys:
        items.extend(key_items(pen, box, ten(pen, box) if box == TEN_KEY else None))
    return items
