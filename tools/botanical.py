#!/usr/bin/env python3
"""Gera as ilustrações botânicas do Solomus como VectorDrawables Android.

Traço de gravura naturalista: contornos finos, preenchimento muito leve (fillAlpha),
nervuras. As cores são pretas e recebem tinta (tint/colorFilter) no app e no widget.

Uso: python3 tools/botanical.py app/src/main/res/drawable
"""
import math
import os
import sys

INK = "#FF000000"


def fmt(v):
    return f"{v:.2f}".rstrip("0").rstrip(".")


def rot(x, y, a):
    c, s = math.cos(a), math.sin(a)
    return x * c - y * s, x * s + y * c


class Shape:
    def __init__(self):
        self.outlines = []  # (pathData, fillAlpha)
        self.lines = []  # pathData (stroke only)

    def leaf(self, x, y, angle, length, width, veins=3, fill=0.16, curl=0.0):
        """Folha em amêndoa com nervura central e nervuras laterais."""
        def T(px, py):
            # curvatura opcional da folha
            py += curl * (px / length) ** 2 * length * 0.25
            rx, ry = rot(px, py, angle)
            return x + rx, y + ry

        L, W = length, width
        pts = [
            T(0, 0),
            T(L * 0.28, -W), T(L * 0.72, -W * 0.85), T(L, 0),
            T(L * 0.72, W * 0.85), T(L * 0.28, W), T(0, 0),
        ]
        d = f"M{fmt(pts[0][0])},{fmt(pts[0][1])} "
        d += "C" + " ".join(f"{fmt(px)},{fmt(py)}" for px, py in pts[1:4]) + " "
        d += "C" + " ".join(f"{fmt(px)},{fmt(py)}" for px, py in pts[4:7]) + "Z"
        self.outlines.append((d, fill))
        a, b = T(L * 0.04, 0), T(L * 0.9, 0)
        rib = f"M{fmt(a[0])},{fmt(a[1])} L{fmt(b[0])},{fmt(b[1])}"
        for i in range(veins):
            t = 0.22 + 0.42 * i / max(1, veins - 1)
            for side in (-1, 1):
                s = T(L * t, 0)
                e = T(L * (t + 0.12), side * W * 0.5 * (1 - t * 0.6))
                rib += f" M{fmt(s[0])},{fmt(s[1])} L{fmt(e[0])},{fmt(e[1])}"
        self.lines.append(rib)

    def curve(self, p0, p1, p2, p3):
        self.lines.append(
            f"M{fmt(p0[0])},{fmt(p0[1])} C{fmt(p1[0])},{fmt(p1[1])} {fmt(p2[0])},{fmt(p2[1])} {fmt(p3[0])},{fmt(p3[1])}"
        )

    def circle(self, cx, cy, r, fill=0.0):
        d = (f"M{fmt(cx - r)},{fmt(cy)} a{fmt(r)},{fmt(r)} 0 1,0 {fmt(2 * r)},0 "
             f"a{fmt(r)},{fmt(r)} 0 1,0 {fmt(-2 * r)},0Z")
        self.outlines.append((d, fill))

    def ellipse(self, cx, cy, rx, ry, angle, fill=0.2):
        pts = []
        for i in range(24):
            t = 2 * math.pi * i / 24
            px, py = rot(rx * math.cos(t), ry * math.sin(t), angle)
            pts.append((cx + px, cy + py))
        d = "M" + " L".join(f"{fmt(px)},{fmt(py)}" for px, py in pts) + "Z"
        self.outlines.append((d, fill))

    def line(self, a, b):
        self.lines.append(f"M{fmt(a[0])},{fmt(a[1])} L{fmt(b[0])},{fmt(b[1])}")

    def xml(self, size_dp, viewport, stroke):
        out = [
            '<?xml version="1.0" encoding="utf-8"?>',
            '<!-- Gerado por tools/botanical.py — não editar à mão. -->',
            '<vector xmlns:android="http://schemas.android.com/apk/res/android"',
            f'    android:width="{size_dp[0]}dp" android:height="{size_dp[1]}dp"',
            f'    android:viewportWidth="{viewport[0]}" android:viewportHeight="{viewport[1]}">',
        ]
        for d, fill in self.outlines:
            fill_attr = f' android:fillColor="{INK}" android:fillAlpha="{fill}"' if fill > 0 else ""
            out.append(
                f'    <path android:pathData="{d}"{fill_attr} android:strokeColor="{INK}" '
                f'android:strokeWidth="{stroke}" android:strokeLineJoin="round"/>'
            )
        for d in self.lines:
            out.append(
                f'    <path android:pathData="{d}" android:strokeColor="{INK}" android:strokeWidth="{stroke * 0.8:.2f}" '
                f'android:strokeLineCap="round" android:strokeLineJoin="round"/>'
            )
        out.append("</vector>")
        return "\n".join(out) + "\n"


def bezier(p0, p1, p2, p3, t):
    u = 1 - t
    x = u**3 * p0[0] + 3 * u * u * t * p1[0] + 3 * u * t * t * p2[0] + t**3 * p3[0]
    y = u**3 * p0[1] + 3 * u * u * t * p1[1] + 3 * u * t * t * p2[1] + t**3 * p3[1]
    dx = 3 * u * u * (p1[0] - p0[0]) + 6 * u * t * (p2[0] - p1[0]) + 3 * t * t * (p3[0] - p2[0])
    dy = 3 * u * u * (p1[1] - p0[1]) + 6 * u * t * (p2[1] - p1[1]) + 3 * t * t * (p3[1] - p2[1])
    return (x, y), math.atan2(dy, dx)


def sprig():
    s = Shape()
    p = [(30, 190), (60, 140), (110, 80), (172, 22)]
    s.curve(*p)
    n = 9
    for i in range(n):
        t = 0.08 + 0.84 * i / (n - 1)
        (x, y), a = bezier(*p, t)
        side = 1 if i % 2 == 0 else -1
        size = 50 - 24 * t
        s.leaf(x, y, a + side * 0.72, size, size * 0.3, veins=3, curl=side * 0.25)
    (x, y), a = bezier(*p, 1.0)
    s.leaf(x, y, a, 26, 8, veins=2)
    return s


def fern():
    s = Shape()
    p = [(100, 196), (96, 140), (112, 70), (92, 8)]
    s.curve(*p)
    n = 11
    for i in range(n):
        t = 0.08 + 0.86 * i / (n - 1)
        (x, y), a = bezier(*p, t)
        size = 46 * (1 - t) + 8
        for side in (-1, 1):
            s.leaf(x, y, a + side * 1.25, size, size * 0.22, veins=2, fill=0.12, curl=-side * 0.35)
    return s


def single_leaf():
    s = Shape()
    s.leaf(28, 172, -0.9, 190, 62, veins=5, fill=0.14, curl=0.15)
    s.curve((28, 172), (20, 182), (14, 190), (8, 196))
    return s


def flower():
    s = Shape()
    cx, cy = 100, 62
    for i in range(5):
        a = -math.pi / 2 + i * 2 * math.pi / 5
        s.leaf(cx + 4 * math.cos(a), cy + 4 * math.sin(a), a, 42, 22, veins=0, fill=0.12)
    s.circle(cx, cy, 8, fill=0.35)
    for i in range(8):
        a = i * math.pi / 4
        s.line((cx + 9 * math.cos(a), cy + 9 * math.sin(a)), (cx + 13 * math.cos(a), cy + 13 * math.sin(a)))
    p = [(100, 72), (104, 120), (94, 160), (100, 198)]
    s.curve(*p)
    s.leaf(100, 140, -0.55, 44, 13, veins=2)
    s.leaf(99, 168, math.pi + 0.6, 38, 11, veins=2)
    return s


def seed_head():
    s = Shape()
    cx, cy = 100, 70
    s.circle(cx, cy, 5, fill=0.4)
    for i in range(28):
        a = i * 2 * math.pi / 28
        r = 46 + (i % 3) * 4
        ex, ey = cx + r * math.cos(a), cy + r * math.sin(a)
        s.line((cx + 6 * math.cos(a), cy + 6 * math.sin(a)), (ex, ey))
        for f in (-0.32, 0.32):
            s.line((ex, ey), (ex + 7 * math.cos(a + f), ey + 7 * math.sin(a + f)))
    s.curve((100, 76), (96, 120), (108, 160), (100, 198))
    return s


def olive():
    s = Shape()
    p = [(18, 120), (60, 104), (120, 82), (186, 70)]
    s.curve(*p)
    for i in range(9):
        t = 0.08 + 0.86 * i / 8
        (x, y), a = bezier(*p, t)
        side = 1 if i % 2 == 0 else -1
        s.leaf(x, y, a + side * 0.6, 38 - 10 * t, 7, veins=0, fill=0.14, curl=side * 0.1)
    s.ellipse(78, 112, 8, 11, 0.3, fill=0.3)
    s.ellipse(132, 98, 7, 10, -0.2, fill=0.3)
    return s


def corner():
    """Pequeno ornamento de canto para cartões e widgets."""
    s = Shape()
    p = [(4, 96), (20, 70), (40, 40), (78, 8)]
    s.curve(*p)
    for i in range(4):
        t = 0.2 + 0.6 * i / 3
        (x, y), a = bezier(*p, t)
        side = 1 if i % 2 == 0 else -1
        s.leaf(x, y, a + side * 0.9, 20 - 6 * t, 6, veins=1, curl=side * 0.2)
    return s


def divider():
    """Divisória: filete com pequeno ramo central."""
    s = Shape()
    s.line((2, 12), (100, 12))
    s.line((140, 12), (238, 12))
    s.leaf(120, 12, math.pi + 0.35, 18, 5, veins=0, fill=0.2)
    s.leaf(120, 12, -0.35, 18, 5, veins=0, fill=0.2)
    s.circle(120, 12, 1.6, fill=1)
    return s


SYMBOLS = {
    # símbolos de coleção (24dp)
    "symbol_leaf": lambda: _icon_leaf(),
    "symbol_fern": lambda: _icon_fern(),
    "symbol_flower": lambda: _icon_flower(),
    "symbol_sprig": lambda: _icon_sprig(),
    "symbol_seed": lambda: _icon_seed(),
    "symbol_moon": lambda: _icon_moon(),
    "symbol_feather": lambda: _icon_feather(),
    "symbol_wave": lambda: _icon_wave(),
    "symbol_sun": lambda: _icon_sun(),
    "symbol_book": lambda: _icon_book(),
}


def _icon_leaf():
    s = Shape(); s.leaf(4, 20, -0.78, 22, 7.5, veins=0, fill=0.2); s.line((5, 19), (17, 7)); return s


def _icon_fern():
    s = Shape(); p = [(12, 23), (11, 16), (13, 9), (11, 1)]; s.curve(*p)
    for i in range(5):
        t = 0.12 + 0.75 * i / 4
        (x, y), a = bezier(*p, t)
        for side in (-1, 1):
            s.leaf(x, y, a + side * 1.2, 7 * (1 - t) + 2.5, 1.4, veins=0, fill=0.2)
    return s


def _icon_flower():
    s = Shape()
    for i in range(5):
        a = -math.pi / 2 + i * 2 * math.pi / 5
        s.leaf(12 + math.cos(a), 9 + math.sin(a), a, 6.5, 3.6, veins=0, fill=0.18)
    s.circle(12, 9, 1.6, fill=0.6); s.curve((12, 11), (12.5, 15), (11.5, 19), (12, 23)); return s


def _icon_sprig():
    s = Shape(); p = [(4, 22), (8, 16), (13, 9), (20, 2)]; s.curve(*p)
    for i in range(4):
        t = 0.2 + 0.6 * i / 3
        (x, y), a = bezier(*p, t)
        side = 1 if i % 2 == 0 else -1
        s.leaf(x, y, a + side * 0.9, 6, 2.2, veins=0, fill=0.2)
    return s


def _icon_seed():
    s = Shape(); s.circle(12, 9, 1.2, fill=0.6)
    for i in range(12):
        a = i * math.pi / 6
        s.line((12 + 1.6 * math.cos(a), 9 + 1.6 * math.sin(a)), (12 + 7 * math.cos(a), 9 + 7 * math.sin(a)))
    s.curve((12, 10), (11.5, 15), (12.5, 19), (12, 23)); return s


def _icon_moon():
    s = Shape()
    s.outlines.append(("M15,3 A9,9 0 1,0 21,15 A7,7 0 1,1 15,3Z", 0.18)); return s


def _icon_feather():
    s = Shape()
    s.outlines.append(("M5,21 C8,12 12,6 20,3 C19,10 14,16 7,19Z", 0.16))
    s.line((4, 22), (16, 8)); return s


def _icon_wave():
    s = Shape()
    for dy in (8, 13, 18):
        s.lines.append(f"M2,{dy} C6,{dy - 3} 8,{dy - 3} 12,{dy} C16,{dy + 3} 18,{dy + 3} 22,{dy}")
    return s


def _icon_sun():
    s = Shape(); s.circle(12, 12, 4, fill=0.2)
    for i in range(8):
        a = i * math.pi / 4
        s.line((12 + 6.5 * math.cos(a), 12 + 6.5 * math.sin(a)), (12 + 9.5 * math.cos(a), 12 + 9.5 * math.sin(a)))
    return s


def _icon_book():
    s = Shape()
    s.outlines.append(("M3,5 C6,4 9,4 12,6 L12,20 C9,18 6,18 3,19Z", 0.12))
    s.outlines.append(("M21,5 C18,4 15,4 12,6 L12,20 C15,18 18,18 21,19Z", 0.12))
    return s


def main(out_dir):
    os.makedirs(out_dir, exist_ok=True)
    big = {
        "botanical_sprig": sprig,
        "botanical_fern": fern,
        "botanical_leaf": single_leaf,
        "botanical_flower": flower,
        "botanical_seedhead": seed_head,
        "botanical_olive": olive,
    }
    for name, fn in big.items():
        with open(os.path.join(out_dir, f"{name}.xml"), "w") as f:
            f.write(fn().xml((200, 200), (200, 200), 1.6))
    with open(os.path.join(out_dir, "botanical_corner.xml"), "w") as f:
        f.write(corner().xml((100, 100), (100, 100), 1.4))
    with open(os.path.join(out_dir, "botanical_divider.xml"), "w") as f:
        f.write(divider().xml((240, 24), (240, 24), 1.2))
    for name, fn in SYMBOLS.items():
        with open(os.path.join(out_dir, f"{name}.xml"), "w") as f:
            f.write(fn().xml((24, 24), (24, 24), 1.3))


if __name__ == "__main__":
    main(sys.argv[1] if len(sys.argv) > 1 else "app/src/main/res/drawable")
