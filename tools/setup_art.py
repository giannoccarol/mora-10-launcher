#!/usr/bin/env python3
# Copyright 2026 Lorenzo Giannoccaro
# SPDX-License-Identifier: Apache-2.0
"""Draws the launcher's pictures and writes them as Android vector drawables: those of the
first-launch guide (`setup_*`) and the spot pictures of empty pages (`spot_*`).

Usage: python3 tools/setup_art.py [preview-dir]   (from the repository root)

Original artwork for this project: flat colours, one thick ink outline, hard shadows and dot
screens, in the palette of the launcher's icon. Every picture is 240x240 and comes in three
layers that the guide animates apart: `back` (dot screens and the pale disc), `main` (the
subject) and `float` (small things that bob around it). The same shapes are written as SVG to
the preview directory when one is given, to look at them without building the app.
"""
import base64
import math
import os
import sys

INK = "#15171E"
WHITE = "#FFFFFF"
CREAM = "#FFF8EA"
SAND = "#EADFC9"
BLUE = "#19B8F0"
DEEP = "#0C8FCB"
SKY = "#BFEAFF"
YELLOW = "#FFD23F"
PINK = "#FF6FA5"
RED = "#FF4D6D"
MINT = "#4FD1A1"
LEAF = "#2FBF8A"
LILAC = "#9B8CFF"
INDIGO = "#4F5BD5"
ORANGE = "#FF8A3D"
KEY = "#2A2F3D"
SCREEN = "#1B2130"
WOOD = "#F2A65A"
WOOD_DARK = "#D9853B"
SW = 3.2

# The colour of each step's card (the same values are in SetupActivity).
# "peek", "search" and "widgets" have no picture drawn here: their step shows a small screen to try
# (setup/PeekDemo, setup/HomeDemo).
CARDS = {"welcome": "#A9D4FF", "home": "#FFD95A", "hub": "#F79AC0", "peek": "#B3C1FF", "more": "#8FE3C0",
         "search": "#FFB98A", "widgets": "#CDEB8B", "done": "#C9BBFF"}


def f(v):
    return ("%.2f" % v).rstrip("0").rstrip(".")


def rrect(x, y, w, h, r):
    r = min(r, w / 2, h / 2)
    return ("M%s %s H%s A%s %s 0 0 1 %s %s V%s A%s %s 0 0 1 %s %s H%s A%s %s 0 0 1 %s %s V%s A%s %s 0 0 1 %s %s Z" % (
        f(x + r), f(y), f(x + w - r), f(r), f(r), f(x + w), f(y + r), f(y + h - r), f(r), f(r), f(x + w - r),
        f(y + h), f(x + r), f(r), f(r), f(x), f(y + h - r), f(y + r), f(r), f(r), f(x + r), f(y)))


def circle(cx, cy, r):
    return "M%s %s A%s %s 0 1 0 %s %s A%s %s 0 1 0 %s %s Z" % (
        f(cx - r), f(cy), f(r), f(r), f(cx + r), f(cy), f(r), f(r), f(cx - r), f(cy))


def poly(points, close=True):
    d = "M" + " L".join("%s %s" % (f(x), f(y)) for x, y in points)
    return d + (" Z" if close else "")


def dots(x, y, cols, rows, gap, r, skip=None):
    out = []
    for j in range(rows):
        for i in range(cols):
            if skip and skip(i, j):
                continue
            out.append(circle(x + i * gap, y + j * gap, r))
    return " ".join(out)


def star5(cx, cy, r, inner=0.46):
    """A five-point star, one point up."""
    pts = []
    for i in range(10):
        ang = math.radians(-90 + i * 36)
        rad = r if i % 2 == 0 else r * inner
        pts.append((cx + rad * math.cos(ang), cy + rad * math.sin(ang)))
    return poly(pts)


def star(cx, cy, r):
    """A four-point sparkle with hollow sides."""
    k = r * 0.22
    return ("M%s %s Q%s %s %s %s Q%s %s %s %s Q%s %s %s %s Q%s %s %s %s Z" % (
        f(cx), f(cy - r), f(cx + k), f(cy - k), f(cx + r), f(cy), f(cx + k), f(cy + k), f(cx), f(cy + r),
        f(cx - k), f(cy + k), f(cx - r), f(cy), f(cx - k), f(cy - k), f(cx), f(cy - r)))


class Art:
    def __init__(self, name):
        self.name = name
        self.layers = {"back": [], "main": [], "float": []}
        self.stack = None
        self.layer = "main"

    def on(self, layer):
        self.layer = layer
        return self

    def add(self, d, fill=None, stroke=None, sw=SW, alpha=1.0):
        item = ("path", d, fill, stroke, sw, alpha)
        (self.stack if self.stack is not None else self.layers[self.layer]).append(item)

    def shape(self, d, fill, sw=SW, shadow=None):
        """A filled shape with the ink outline, and a hard shadow when asked."""
        if shadow:
            self.group_begin(0, 0, 0, shadow[0], shadow[1])
            self.add(d, INK, INK, sw)
            self.group_end()
        self.add(d, fill, INK, sw)

    def line(self, d, color=INK, sw=SW):
        self.add(d, None, color, sw)

    def group_begin(self, rot=0, px=0, py=0, tx=0, ty=0):
        g = ["group", rot, px, py, tx, ty, [], self.stack]
        (self.stack if self.stack is not None else self.layers[self.layer]).append(g)
        self.stack = g[6]
        self._open = getattr(self, "_open", []) + [g]

    def group_end(self):
        g = self._open.pop()
        self.stack = g[7]

    # ---- output --------------------------------------------------------------------------

    def _svg(self, items, out, ind):
        for it in items:
            if it[0] == "group":
                _, rot, px, py, tx, ty, kids, _ = it
                t = []
                if tx or ty:
                    t.append("translate(%s %s)" % (f(tx), f(ty)))
                if rot:
                    t.append("rotate(%s %s %s)" % (f(rot), f(px), f(py)))
                out.append('%s<g transform="%s">' % (ind, " ".join(t)))
                self._svg(kids, out, ind + "  ")
                out.append("%s</g>" % ind)
            else:
                _, d, fill, stroke, sw, alpha = it
                a = ['d="%s"' % d, 'fill="%s"' % (fill or "none")]
                if stroke:
                    a.append('stroke="%s" stroke-width="%s" stroke-linejoin="round" stroke-linecap="round"' % (stroke, f(sw)))
                if alpha < 1:
                    a.append('opacity="%s"' % f(alpha))
                out.append("%s<path %s/>" % (ind, " ".join(a)))

    def svg(self, layers=("back", "main", "float"), bg=None):
        out = ['<svg xmlns="http://www.w3.org/2000/svg" width="480" height="480" viewBox="0 0 240 240">']
        if bg:
            out.append('  <rect width="240" height="240" rx="28" fill="%s"/>' % bg)
        for layer in layers:
            self._svg(self.layers[layer], out, "  ")
        out.append("</svg>")
        return "\n".join(out) + "\n"

    def _xml(self, items, out, ind):
        for it in items:
            if it[0] == "group":
                _, rot, px, py, tx, ty, kids, _ = it
                a = []
                if rot:
                    a += ['android:rotation="%s"' % f(rot), 'android:pivotX="%s"' % f(px), 'android:pivotY="%s"' % f(py)]
                if tx or ty:
                    a += ['android:translateX="%s"' % f(tx), 'android:translateY="%s"' % f(ty)]
                out.append("%s<group %s>" % (ind, " ".join(a)))
                self._xml(kids, out, ind + "    ")
                out.append("%s</group>" % ind)
            else:
                _, d, fill, stroke, sw, alpha = it
                a = ['android:pathData="%s"' % d]
                if fill:
                    a.append('android:fillColor="%s"' % fill)
                    if alpha < 1:
                        a.append('android:fillAlpha="%s"' % f(alpha))
                if stroke:
                    a.append('android:strokeColor="%s" android:strokeWidth="%s"' % (stroke, f(sw)))
                    a.append('android:strokeLineJoin="round" android:strokeLineCap="round"')
                    if alpha < 1 and not fill:
                        a.append('android:strokeAlpha="%s"' % f(alpha))
                out.append("%s<path %s />" % (ind, " ".join(a)))

    def xml(self, layer):
        out = ['<?xml version="1.0" encoding="utf-8"?>',
               "<!-- Generated by tools/setup_art.py: edit the drawing there, not this file. -->",
               '<vector xmlns:android="http://schemas.android.com/apk/res/android"',
               '    android:width="240dp" android:height="240dp"',
               '    android:viewportWidth="240" android:viewportHeight="240">']
        self._xml(self.layers[layer], out, "    ")
        out.append("</vector>")
        return "\n".join(out) + "\n"


# ---- shared pieces -------------------------------------------------------------------------

def sparkle(a, cx, cy, r, fill=WHITE):
    a.shape(star(cx, cy, r), fill, 2.6)


def bubble(a, x, y, w, h, fill, tail="left"):
    r = h * 0.36
    if tail == "left":
        t = "M%s %s L%s %s L%s %s Z" % (f(x + w * 0.2), f(y + h - 1), f(x + w * 0.12), f(y + h + h * 0.3), f(x + w * 0.42), f(y + h - 1))
    else:
        t = "M%s %s L%s %s L%s %s Z" % (f(x + w * 0.8), f(y + h - 1), f(x + w * 0.88), f(y + h + h * 0.3), f(x + w * 0.58), f(y + h - 1))
    a.shape(t, fill, SW, (2.5, 3))
    a.shape(rrect(x, y, w, h, r), fill, SW, (2.5, 3))
    a.add(t, fill)
    for i in range(3):
        a.add(circle(x + w * (0.28 + 0.22 * i), y + h * 0.5, h * 0.085), INK)


# ---- the five pictures ---------------------------------------------------------------------

def welcome():
    a = Art("welcome")
    a.on("back")
    a.add(circle(120, 126, 82), WHITE, alpha=0.55)
    a.add(dots(22, 30, 6, 5, 9.5, 1.7), INK)
    a.add(dots(168, 176, 6, 5, 9.5, 1.7), INK)
    a.line("M36 198 A24 24 0 0 1 60 222", INK, 2.6)
    a.line("M28 206 A32 32 0 0 1 60 230", INK, 2.6)

    # The subject, the launcher's berry, is the icon's own drawing: tools/icon.py writes it as a
    # bitmap (drawable-nodpi/setup_welcome_main.png), so this picture has no "main" layer here.

    a.on("float")
    # A message, a frame and a search: what the launcher is about.
    a.group_begin(9, 190, 62)
    bubble(a, 166, 44, 48, 34, PINK, "left")
    a.group_end()
    a.group_begin(-10, 44, 150)
    a.shape(rrect(22, 132, 44, 38, 6), YELLOW, SW, (2.5, 3))
    a.add("M22 158 H66 V164 A6 6 0 0 1 60 170 H28 A6 6 0 0 1 22 164 Z", WHITE)
    a.line("M22 158 H66", INK, SW)
    a.add(rrect(22, 132, 44, 38, 6), None, INK, SW)
    a.add(rrect(36, 139, 16, 13, 3.5), WHITE, INK, 2.4)
    a.group_end()
    a.group_begin(0, 0, 0)
    a.line("M201 184 L214 197", INK, 9.5)
    a.line("M201 184 L214 197", ORANGE, 4.5)
    a.shape(circle(190, 172, 15), SKY, 4.2, (2.5, 3))
    a.line("M182 168 A9 9 0 0 1 190 163", WHITE, 3)
    a.group_end()
    sparkle(a, 58, 56, 11, YELLOW)
    sparkle(a, 214, 118, 7)
    sparkle(a, 96, 214, 6)
    return a


def home():
    a = Art("home")
    a.on("back")
    a.add(circle(124, 112, 84), WHITE, alpha=0.5)
    a.add(dots(172, 26, 6, 5, 9.5, 1.7), INK)
    a.add(dots(16, 70, 4, 6, 9.5, 1.7), INK)

    a.on("main")
    # The desk.
    a.shape(rrect(38, 198, 12, 38, 2.5), WOOD_DARK, SW)
    a.shape(rrect(190, 198, 12, 38, 2.5), WOOD_DARK, SW)
    a.shape(rrect(16, 186, 208, 14, 5), WOOD, SW, (3, 4))
    a.line("M30 193 H74 M92 193 H112", WOOD_DARK, 2.4)
    # A pot plant.
    a.shape("M46 152 C34 144 30 128 36 116 C46 124 50 138 48 152 Z", LEAF, SW)
    a.shape("M50 152 C50 134 56 118 68 110 C72 126 66 142 54 152 Z", MINT, SW)
    a.shape("M48 154 C44 136 46 114 52 100 C60 116 58 138 52 154 Z", LEAF, SW)
    a.shape(poly([(32, 154), (70, 154), (65, 186), (37, 186)]), ORANGE, SW)
    a.add(rrect(29, 150, 44, 9, 3), ORANGE, INK, SW)
    # A mug.
    a.line("M204 160 C218 160 218 178 204 178", INK, 4.2)
    a.shape(rrect(176, 150, 30, 36, 6), WHITE, SW)
    a.add("M176 162 H206 V170 H176 Z", PINK)
    a.line("M176 162 H206 M176 170 H206", INK, 2.4)
    # The phone, leaning on its stand.
    a.shape(poly([(140, 108), (176, 186), (140, 186)]), KEY, SW)
    a.group_begin(-5, 124, 186)
    a.shape(rrect(84, 36, 82, 150, 15), CREAM, SW, (5, 4))
    a.add(rrect(92, 48, 66, 108, 8), SCREEN, INK, SW)
    colours = [INDIGO, ORANGE, BLUE, MINT, RED, YELLOW, LILAC, PINK, WHITE]
    for i in range(9):
        cx = 97.5 + (i % 3) * 20
        cy = 56 + (i // 3) * 20
        a.add(rrect(cx, cy, 15, 15, 4.2), colours[i])
    # The launcher's bottom row: a shortcut in each corner, the page marks between them.
    a.add(circle(102.5, 142, 3.6), WHITE)
    a.add(circle(118, 142, 1.7), "#8E97AC")
    a.add(circle(125, 142, 2.7), WHITE)
    a.add(circle(132, 142, 1.7), "#8E97AC")
    a.add(rrect(143.5, 138.6, 8, 6.8, 2), WHITE)
    # The Home key.
    a.shape(circle(125, 170, 9), BLUE, SW)
    a.add("M119.6 170.6 L125 165.6 L130.4 170.6 V175 H127.2 V171.6 H122.8 V175 H119.6 Z", WHITE)
    a.group_end()

    a.on("float")
    a.line("M184 140 C179 134 189 129 184 122", INK, 2.8)
    a.line("M197 142 C192 136 202 131 197 124", INK, 2.8)
    a.group_begin(14, 202, 78)
    a.shape("M202 92 C190 82 188 72 194 68 C198 66 202 69 202 73 C202 69 206 66 210 68 C216 72 214 82 202 92 Z",
            RED, SW, (2.5, 3))
    a.group_end()
    sparkle(a, 44, 44, 10, WHITE)
    sparkle(a, 216, 122, 6, WHITE)
    sparkle(a, 70, 84, 6, WHITE)
    return a


def hub(spot=False):
    a = Art("hub")
    a.on("back")
    if spot:
        disc(a, "hub", 120, 126)
        a.add(dots(46, 84, 3, 4, 9.5, 1.6), INK)
        a.add(dots(170, 150, 3, 4, 9.5, 1.6), INK)
    else:
        a.add(circle(120, 130, 84), WHITE, alpha=0.5)
        a.add(dots(20, 40, 5, 5, 9.5, 1.7), INK)
        a.add(dots(176, 150, 5, 6, 9.5, 1.7), INK)
        a.line("M34 214 H206", INK, SW)

    a.on("main")
    # The tray, back wall first.
    a.shape(poly([(58, 132), (182, 132), (196, 166), (44, 166)]), SAND, SW)
    # What has arrived, standing in the tray.
    a.group_begin(-13, 90, 112)
    a.shape(rrect(54, 84, 72, 52, 6), WHITE, SW, (3, 3))
    a.line("M56 90 L90 113 L124 90", INK, SW)
    a.line("M56 132 L80 108 M124 132 L100 108", INK, 2.4)
    a.group_end()
    a.group_begin(4, 122, 92)
    a.shape(rrect(96, 54, 54, 84, 7), CREAM, SW, (3, 3))
    a.add(circle(110, 70, 6.5), LILAC, INK, 2.4)
    a.line("M122 67 H140 M122 74 H134", INK, 2.6)
    a.line("M104 88 H142 M104 98 H142 M104 108 H130", INK, 2.6)
    a.group_end()
    a.group_begin(11, 158, 108)
    a.shape("M146 138 L140 154 L166 138 Z", BLUE, SW)
    a.shape(rrect(126, 84, 66, 46, 15), BLUE, SW, (3, 3))
    a.add("M146 128 L141 150 L166 128 Z", BLUE)
    a.line("M146.6 130 L141.6 151 L165 131", INK, SW)
    for i in range(3):
        a.add(circle(145 + i * 14, 107, 3.8), WHITE)
    a.group_end()
    # The front of the tray.
    a.shape(poly([(36, 160), (204, 160), (192, 212), (48, 212)]), CREAM, SW, (5, 5))
    a.add(rrect(96, 178, 48, 13, 6.5), WHITE, INK, 2.8)
    a.line("M108 184.5 H132", INK, 2.6)

    a.on("float")
    # A bell, ringing.
    a.group_begin(14, 186, 50)
    a.shape("M172 62 V50 C172 40 178 34 186 34 C194 34 200 40 200 50 V62 L204 68 H168 Z", YELLOW, SW, (2.5, 3))
    a.shape("M181 68 A5 5 0 0 0 191 68 Z", YELLOW, SW)
    a.line("M186 34 V29", INK, SW)
    a.group_end()
    a.line("M210 34 A20 20 0 0 1 216 52", INK, 2.6)
    a.line("M160 34 A20 20 0 0 0 158 46", INK, 2.6)
    # Unread.
    a.shape(circle(60, 78, 12), RED, SW, (2.5, 3))
    a.line("M56 73.5 H63 L59.4 77.6 C62.4 77.4 64 79 64 81 C64 83.4 61.8 84.6 59.6 84.6 C58 84.6 56.6 84 55.8 82.8", WHITE, 2.6)
    sparkle(a, 36, 128, 8, WHITE)
    sparkle(a, 118, 30, 9, YELLOW)
    return a


def more():
    a = Art("more")
    a.on("back")
    a.add(circle(118, 124, 84), WHITE, alpha=0.5)
    a.add(dots(18, 28, 6, 4, 9.5, 1.7), INK)
    a.add(dots(170, 186, 6, 4, 9.5, 1.7), INK)

    a.on("main")
    # Two Active Frames.
    a.group_begin(-9, 82, 92)
    a.shape(rrect(36, 50, 92, 78, 8), INDIGO, SW, (4, 4))
    a.add("M36 108 H128 V120 A8 8 0 0 1 120 128 H44 A8 8 0 0 1 36 120 Z", WHITE)
    a.line("M36 108 H128", INK, SW)
    a.add(rrect(36, 50, 92, 78, 8), None, INK, SW)
    a.add(rrect(68, 64, 28, 28, 7), WHITE, INK, 2.6)
    a.add(circle(82, 78, 6), INDIGO)
    a.line("M46 118 H82", INK, 2.6)
    a.line("M112 114.6 L118.6 121.2 M118.6 114.6 L112 121.2", INK, 2.4)
    a.group_end()
    a.group_begin(7, 150, 100)
    a.shape(rrect(106, 62, 92, 78, 8), ORANGE, SW, (4, 4))
    a.add("M106 120 H198 V132 A8 8 0 0 1 190 140 H114 A8 8 0 0 1 106 132 Z", WHITE)
    a.line("M106 120 H198", INK, SW)
    a.add(rrect(106, 62, 92, 78, 8), None, INK, SW)
    a.add(rrect(138, 76, 28, 28, 7), WHITE, INK, 2.6)
    a.line("M146 86 L152 92 L146 98 M154 86 H160", ORANGE, 3)
    a.line("M116 130 H150", INK, 2.6)
    a.line("M182 126.6 L188.6 133.2 M188.6 126.6 L182 133.2", INK, 2.4)
    a.group_end()
    # A contact card.
    a.group_begin(-3, 100, 182)
    a.shape(rrect(36, 154, 128, 58, 12), CREAM, SW, (4, 4))
    a.add(circle(66, 183, 17), YELLOW, INK, SW)
    a.add(circle(66, 178, 6), INK)
    a.add("M54.6 194.6 C56 187.6 60.4 185.6 66 185.6 C71.6 185.6 76 187.6 77.4 194.6 C74.4 197.6 70.4 199.4 66 199.4 C61.6 199.4 57.6 197.6 54.6 194.6 Z", INK)
    a.line("M94 174 H148", INK, 3)
    a.line("M94 186 H136 M94 197 H122", "#8B8F9A", 2.8)
    a.group_end()

    a.on("float")
    # The search glass.
    a.line("M186 190 L208 212", INK, 13)
    a.line("M187 191 L207 211", YELLOW, 6.5)
    a.shape(circle(168, 172, 25), SKY, 5.2, (3, 4))
    a.line("M154 165 A16 16 0 0 1 166 155", WHITE, 4)
    a.add(circle(180, 182, 2.6), WHITE)
    sparkle(a, 196, 44, 10, YELLOW)
    sparkle(a, 26, 138, 7, WHITE)
    return a


def done():
    a = Art("done")
    a.on("back")
    a.add(circle(120, 124, 86), WHITE, alpha=0.5)
    a.add(dots(22, 150, 5, 6, 9.5, 1.7), INK)
    a.add(dots(172, 30, 5, 5, 9.5, 1.7), INK)

    a.on("main")
    # One big key, pressed for good.
    a.group_begin(-6, 120, 132)
    a.shape(rrect(54, 78, 132, 112, 30), DEEP, SW, (6, 7))
    a.add(rrect(62, 82, 116, 88, 24), BLUE, INK, SW)
    a.line("M76 96 A16 16 0 0 1 90 90", WHITE, 3.4)
    a.line("M90 128 L112 150 L152 106", INK, 21)
    a.line("M90 128 L112 150 L152 106", WHITE, 12)
    a.group_end()

    a.on("float")
    # Confetti.
    a.group_begin(24, 50, 62)
    a.shape(rrect(40, 56, 20, 11, 3), YELLOW, 2.8, (2, 2.5))
    a.group_end()
    a.group_begin(-28, 196, 96)
    a.shape(rrect(186, 90, 20, 11, 3), PINK, 2.8, (2, 2.5))
    a.group_end()
    a.group_begin(40, 150, 38)
    a.shape(rrect(142, 33, 17, 10, 3), MINT, 2.8, (2, 2.5))
    a.group_end()
    a.group_begin(-16, 40, 118)
    a.shape(rrect(32, 113, 16, 10, 3), WHITE, 2.8, (2, 2.5))
    a.group_end()
    a.shape(circle(92, 40, 6), ORANGE, 2.8, (2, 2.5))
    a.shape(circle(206, 148, 5.5), YELLOW, 2.8, (2, 2.5))
    a.shape(circle(58, 206, 5), MINT, 2.8, (2, 2.5))
    a.line("M176 196 C182 190 186 202 192 196 C198 190 202 202 208 196", INK, 2.8)
    a.line("M100 212 C106 206 110 218 116 212 C122 206 126 218 132 212", PINK, 3.2)
    a.line("M22 84 C28 78 32 90 38 84", INK, 2.8)
    sparkle(a, 118, 30, 9, WHITE)
    sparkle(a, 200, 58, 11, YELLOW)
    sparkle(a, 30, 176, 8, WHITE)
    return a


# ---- spot pictures ---------------------------------------------------------------------------
# For the launcher itself (an empty page, a missing access): the same hand as the guide's
# pictures, on a disc of their own colour instead of a card, so they sit on the light look, the
# dark one and the wallpaper alike. Nothing that matters is drawn in ink outside the disc.

SPOTS = {"hub": "#F79AC0", "frames": "#8FE3C0", "inbox": "#A9D4FF", "search": "#FFD95A", "frequent": "#C9BBFF",
         "widgets": "#CDEB8B"}


def disc(a, name, cx=120, cy=124, r=92):
    a.add(circle(cx, cy, r), SPOTS[name])
    a.add(circle(cx, cy, r - 16), WHITE, alpha=0.28)


def spot_hub():
    a = hub(True)
    return a


def spot_frames():
    """No open apps: an empty frame waiting, two apps on their way to it."""
    a = Art("frames")
    a.on("back")
    disc(a, "frames")
    a.add(dots(50, 74, 3, 4, 9.5, 1.6), INK)
    a.add(dots(166, 160, 3, 3, 9.5, 1.6), INK)

    a.on("main")
    # A frame behind, turned a little.
    a.group_begin(-11, 92, 150)
    a.shape(rrect(44, 80, 96, 104, 11), WHITE, SW, (3, 4))
    a.line("M44 160 H140", INK, 2.6)
    a.group_end()
    # The empty frame: its body, the pale strip with the name and the cross, a place to fill.
    a.shape(rrect(70, 58, 112, 128, 12), CREAM, SW, (5, 5))
    a.add("M70 158 H182 V174 A12 12 0 0 1 170 186 H82 A12 12 0 0 1 70 174 Z", WHITE)
    a.line("M70 158 H182", INK, SW)
    a.add(rrect(70, 58, 112, 128, 12), None, INK, SW)
    a.line("M83 172 H122", INK, 3)
    a.line("M160 167 L169 176 M169 167 L160 176", INK, 2.6)
    a.add(rrect(102, 84, 48, 48, 14), SAND)
    a.line("M126 98 V118 M116 108 H136", INK, SW)

    a.on("float")
    a.group_begin(13, 196, 62)
    a.shape(rrect(180, 46, 32, 32, 9.5), INDIGO, SW, (2.5, 3))
    for i in range(3):
        a.add(circle(188.5 + i * 7.5, 62, 2.3), WHITE)
    a.group_end()
    a.group_begin(-14, 38, 168)
    a.shape(rrect(24, 154, 28, 28, 8.5), ORANGE, SW, (2.5, 3))
    a.add(poly([(33.5, 161.5), (33.5, 174.5), (44.5, 168)]), WHITE)
    a.group_end()
    a.line("M170 40 L162 48 M224 84 L214 88", WHITE, 3)
    sparkle(a, 52, 46, 10, YELLOW)
    sparkle(a, 206, 126, 7)
    sparkle(a, 96, 216, 6)
    return a


def spot_inbox():
    """Nothing in the Hub yet: the tray is empty and the bell is asleep in it."""
    a = Art("inbox")
    a.on("back")
    disc(a, "inbox", 120, 122)
    a.add(dots(48, 70, 3, 4, 9.5, 1.6), INK)
    a.add(dots(170, 150, 3, 3, 9.5, 1.6), INK)

    a.on("main")
    a.shape(poly([(58, 128), (182, 128), (196, 162), (44, 162)]), SAND, SW)
    a.group_begin(-9, 120, 150)
    a.line("M120 84 V76", INK, SW + 0.6)
    a.shape("M99 134 V112 C99 95 108 85 120 85 C132 85 141 95 141 112 V134 C141 140 146 144 151 148 "
            "C153 150 152 152 149 152 H91 C88 152 87 150 89 148 C94 144 99 140 99 134 Z", YELLOW, SW, (3, 3))
    a.line("M107 112 C107 102 112 96 119 94", WHITE, 3.4)
    a.group_end()
    a.shape(poly([(36, 156), (204, 156), (192, 208), (48, 208)]), CREAM, SW, (5, 5))
    a.add(rrect(96, 174, 48, 13, 6.5), WHITE, INK, 2.8)
    a.line("M108 180.5 H132", INK, 2.6)

    a.on("float")
    a.line("M148 74 H162 L148 90 H162", INK, 3.4)
    a.line("M160 50 H170 L160 62 H170", INK, 2.8)
    sparkle(a, 60, 104, 9)
    sparkle(a, 196, 104, 7, YELLOW)
    sparkle(a, 98, 44, 6)
    return a


def spot_search():
    """Nothing found: a magnifying glass over a question mark."""
    a = Art("search")
    a.on("back")
    disc(a, "search")
    a.add(dots(150, 62, 3, 3, 9.5, 1.6), INK)
    a.add(dots(56, 158, 3, 3, 9.5, 1.6), INK)

    a.on("main")
    a.line("M142 146 L184 188", INK, 15)
    a.line("M146 150 L184 188", ORANGE, 7.5)
    a.shape(circle(110, 112, 42), SKY, 4.6, (4, 5))
    a.add(circle(110, 112, 31), WHITE, alpha=0.55)
    a.line("M98 100 C98 91 104 86 111 86 C119 86 124 91 124 98 C124 107 111 107 111 119", INK, 4.6)
    a.add(circle(111, 131, 3.4), INK)
    a.line("M80 104 A31 31 0 0 1 96 84", WHITE, 3.6)

    a.on("float")
    a.group_begin(12, 190, 78)
    a.shape(rrect(176, 64, 28, 28, 8.5), WHITE, SW, (2.5, 3))
    a.group_end()
    a.group_begin(-14, 44, 96)
    a.shape(rrect(32, 84, 24, 24, 7.5), PINK, SW, (2.5, 3))
    a.group_end()
    sparkle(a, 62, 52, 9)
    sparkle(a, 204, 134, 7)
    sparkle(a, 86, 204, 6, WHITE)
    return a


def spot_frequent():
    """No most used apps yet: a page of empty places with its star, three apps on their way to it."""
    a = Art("frequent")
    a.on("back")
    disc(a, "frequent")
    a.add(dots(42, 80, 3, 4, 9.5, 1.6), INK)
    a.add(dots(176, 156, 3, 3, 9.5, 1.6), INK)

    a.on("main")
    # The page: nine places, none taken yet, and the marks of the pages under them.
    a.shape(rrect(66, 52, 108, 140, 14), CREAM, SW, (5, 5))
    for j in range(3):
        for i in range(3):
            a.add(rrect(78 + i * 30, 66 + j * 30, 24, 24, 7), SAND)
    a.add(circle(103, 174, 2.8), INK)
    a.add(star5(120, 174, 7), INK)
    a.add(circle(137, 174, 2.8), INK)
    # Its star, over the places the first apps will take.
    a.shape(star5(120, 109, 31), YELLOW, SW, (3, 4))
    a.line("M108 104 C110 98 114 94 119 92", WHITE, 3.2)

    a.on("float")
    a.group_begin(13, 198, 62)
    a.shape(rrect(182, 46, 32, 32, 9.5), INDIGO, SW, (2.5, 3))
    for i in range(3):
        a.add(circle(190.5 + i * 7.5, 62, 2.3), WHITE)
    a.group_end()
    a.group_begin(-14, 36, 166)
    a.shape(rrect(22, 152, 28, 28, 8.5), ORANGE, SW, (2.5, 3))
    a.add(poly([(31.5, 159.5), (31.5, 172.5), (42.5, 166)]), WHITE)
    a.group_end()
    a.group_begin(9, 204, 126)
    a.shape(rrect(191, 113, 26, 26, 8), MINT, SW, (2.5, 3))
    a.add(circle(204, 126, 5.6), None, WHITE, 3)
    a.group_end()
    a.line("M178 70 L168 76 M56 150 L64 142 M186 122 L178 120", WHITE, 3)
    sparkle(a, 54, 50, 10, YELLOW)
    sparkle(a, 200, 190, 7)
    sparkle(a, 92, 216, 6)
    return a


def spot_widgets():
    """No widgets yet: a clock and a ring already on the page, a place still to fill, two more on their way."""
    a = Art("widgets")
    a.on("back")
    disc(a, "widgets")
    a.add(dots(40, 82, 3, 4, 9.5, 1.6), INK)
    a.add(dots(178, 160, 3, 3, 9.5, 1.6), INK)

    a.on("main")
    # A wide card: a clock face and the two lines of the day.
    a.shape(rrect(60, 54, 120, 54, 13), CREAM, SW, (5, 5))
    a.add(circle(88, 81, 16), WHITE, INK, SW)
    a.line("M88 81 V71 M88 81 L96 86", INK, 3)
    a.line("M116 74 H164", INK, 3.4)
    a.line("M116 89 H148", INK, 2.6)
    # Half a row: a ring that is nearly full.
    a.shape(rrect(60, 118, 56, 66, 13), WHITE, SW, (4, 4))
    a.add(circle(88, 151, 15.5), None, SAND, 6.5)
    a.add("M88 135.5 A15.5 15.5 0 1 1 74.6 158.8", None, DEEP, 6.5)
    # The other half: a place still to fill.
    a.shape(rrect(124, 118, 56, 66, 13), SAND, SW, (4, 4))
    a.line("M152 141 V161 M142 151 H162", INK, SW)

    a.on("float")
    a.group_begin(12, 204, 70)
    a.shape(rrect(186, 54, 36, 32, 9.5), YELLOW, SW, (2.5, 3))
    a.line("M194 65 H214 M194 74 H207", INK, 2.6)
    a.group_end()
    a.group_begin(-13, 36, 168)
    a.shape(rrect(20, 152, 32, 32, 9.5), PINK, SW, (2.5, 3))
    a.add(poly([(31, 160.5), (31, 175.5), (43.5, 168)]), WHITE)
    a.group_end()
    a.line("M182 58 L172 64 M58 152 L66 144", WHITE, 3)
    sparkle(a, 52, 48, 10, YELLOW)
    sparkle(a, 204, 128, 7)
    sparkle(a, 98, 218, 6)
    return a


SPOT_ALL = [spot_hub, spot_frames, spot_inbox, spot_search, spot_frequent, spot_widgets]


ALL = [welcome, home, hub, more, done]


# Layers that are bitmaps written by another tool: this one leaves them alone.
BITMAP_LAYERS = {("setup", "welcome", "main"): "app/src/main/res/drawable-nodpi/setup_welcome_main.png"}


def main():
    root = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..")
    res = os.path.join(root, "app", "src", "main", "res", "drawable")
    preview = sys.argv[1] if len(sys.argv) > 1 else None
    os.makedirs(res, exist_ok=True)
    for prefix, makers in (("setup", ALL), ("spot", SPOT_ALL)):
        for make in makers:
            a = make()
            for layer in ("back", "main", "float"):
                if (prefix, a.name, layer) in BITMAP_LAYERS:
                    continue
                with open(os.path.join(res, "%s_%s_%s.xml" % (prefix, a.name, layer)), "w", encoding="utf-8") as out:
                    out.write(a.xml(layer))
            if preview:
                os.makedirs(preview, exist_ok=True)
                svg = a.svg(bg=CARDS[a.name] if prefix == "setup" else None)
                bitmap = BITMAP_LAYERS.get((prefix, a.name, "main"))
                if bitmap:
                    with open(os.path.join(root, bitmap), "rb") as fh:
                        data = base64.b64encode(fh.read()).decode("ascii")
                    # The bitmap subject goes between the back and the float layers, as on screen.
                    back = a.svg(layers=("back",), bg=CARDS[a.name]).rsplit("</svg>", 1)[0]
                    front = a.svg(layers=("float",)).split(">", 1)[1]
                    svg = (back + '  <image width="240" height="240" href="data:image/png;base64,%s"/>\n' % data
                           + front)
                with open(os.path.join(preview, "%s_%s.svg" % (prefix, a.name)), "w", encoding="utf-8") as out:
                    out.write(svg)
    print("%d pictures written" % (len(ALL) + len(SPOT_ALL)))


if __name__ == "__main__":
    main()
