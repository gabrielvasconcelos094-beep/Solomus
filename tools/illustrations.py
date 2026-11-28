#!/usr/bin/env python3
"""Ilustrações do Solomus — linguagem de caderno de campo: tinta de pena + aguada.

Cada ilustração é gerada em duas camadas de VectorDrawable:
  <nome>_ink.xml   traço de pena (formas preenchidas com espessura variável, hachuras)
  <nome>_wash.xml  aguada: manchas de aquarela levemente desalinhadas do contorno
O app tinge as camadas com cores diferentes do tema (tinta e aguada).

Princípios:
- O traço nasce fino, engrossa no meio e afina na ponta (pressão da pena).
- Sombra por hachura curta e paralela, nunca por preenchimento chapado.
- A aguada vaza e se desloca do contorno, como no papel real; nunca é um preenchimento exato.
- Tudo é determinístico (sementes fixas), para builds reproduzíveis.

Uso: python3 tools/illustrations.py app/src/main/res/drawable
"""
import math
import os
import random
import sys

INK = "#FF000000"


def f(v):
    s = f"{v:.2f}".rstrip("0").rstrip(".")
    return "0" if s in ("-0", "") else s


# ------------------------------------------------------------------ geometria

def bezier(p0, p1, p2, p3, t):
    u = 1 - t
    return (
        u**3 * p0[0] + 3 * u * u * t * p1[0] + 3 * u * t * t * p2[0] + t**3 * p3[0],
        u**3 * p0[1] + 3 * u * u * t * p1[1] + 3 * u * t * t * p2[1] + t**3 * p3[1],
    )


def bez_pts(p0, p1, p2, p3, n=18):
    return [bezier(p0, p1, p2, p3, i / (n - 1)) for i in range(n)]


def angle_at(pts, i):
    a = pts[max(0, i - 1)]
    b = pts[min(len(pts) - 1, i + 1)]
    return math.atan2(b[1] - a[1], b[0] - a[0])


def pressure(t, w_start, w_mid, w_end):
    """Perfil de pressão: sobe do início ao meio e cai até a ponta."""
    if t < 0.4:
        k = t / 0.4
        return w_start + (w_mid - w_start) * math.sin(k * math.pi / 2)
    k = (t - 0.4) / 0.6
    return w_mid + (w_end - w_mid) * (1 - math.cos(k * math.pi / 2))


def ribbon(pts, w_start, w_mid, w_end):
    """Traço de pena: polígono com largura variável ao longo de uma polilinha."""
    left, right = [], []
    n = len(pts)
    for i, (x, y) in enumerate(pts):
        a = angle_at(pts, i)
        w = pressure(i / (n - 1), w_start, w_mid, w_end) / 2
        nx, ny = -math.sin(a), math.cos(a)
        left.append((x + nx * w, y + ny * w))
        right.append((x - nx * w, y - ny * w))
    return left + right[::-1]


def poly_d(pts):
    return "M" + " L".join(f"{f(x)},{f(y)}" for x, y in pts) + "Z"


def smooth_d(pts):
    """Polígono suavizado (Catmull-Rom → Bézier), para manchas de aguada orgânicas."""
    n = len(pts)
    d = f"M{f(pts[0][0])},{f(pts[0][1])}"
    for i in range(n):
        p0, p1, p2, p3 = pts[i - 1], pts[i], pts[(i + 1) % n], pts[(i + 2) % n]
        c1 = (p1[0] + (p2[0] - p0[0]) / 6, p1[1] + (p2[1] - p0[1]) / 6)
        c2 = (p2[0] - (p3[0] - p1[0]) / 6, p2[1] - (p3[1] - p1[1]) / 6)
        d += f" C{f(c1[0])},{f(c1[1])} {f(c2[0])},{f(c2[1])} {f(p2[0])},{f(p2[1])}"
    return d + "Z"


class Transform:
    def __init__(self, x, y, angle, scale=1.0, bend=0.0, length=1.0):
        self.x, self.y, self.a, self.s, self.bend, self.L = x, y, angle, scale, bend, length

    def __call__(self, px, py):
        # Curvatura opcional ao longo do eixo local x (folha que se dobra).
        if self.bend:
            py += self.bend * (px / self.L) ** 2 * self.L * 0.22
        px, py = px * self.s, py * self.s
        c, s = math.cos(self.a), math.sin(self.a)
        return self.x + px * c - py * s, self.y + px * s + py * c


# ------------------------------------------------------------------ desenho

class Drawing:
    def __init__(self, size, seed=1):
        self.size = size
        self.ink = []    # (d, alpha)
        self.wash = []   # (d, alpha)
        self.rng = random.Random(seed)

    # --- primitivas de tinta
    def stroke(self, pts, w0=0.5, w1=1.4, w2=0.3, alpha=1.0):
        self.ink.append((poly_d(ribbon(pts, w0, w1, w2)), alpha))

    def curve(self, p0, p1, p2, p3, w0=0.6, w1=1.6, w2=0.4, n=22, alpha=1.0):
        self.stroke(bez_pts(p0, p1, p2, p3, n), w0, w1, w2, alpha)

    def dot(self, x, y, r, alpha=1.0):
        pts = [(x + r * math.cos(2 * math.pi * i / 10), y + r * math.sin(2 * math.pi * i / 10)) for i in range(10)]
        self.ink.append((smooth_d(pts), alpha))

    def ring(self, x, y, r, w=0.8, alpha=1.0, n=40):
        pts = [(x + r * math.cos(2 * math.pi * i / (n - 1)), y + r * math.sin(2 * math.pi * i / (n - 1))) for i in range(n)]
        self.stroke(pts, w * 0.7, w, w * 0.7, alpha)

    # --- aguada
    def blob(self, pts, alpha=0.55, offset=(1.6, 1.2), grow=1.06, wobble=0.05):
        cx = sum(p[0] for p in pts) / len(pts)
        cy = sum(p[1] for p in pts) / len(pts)
        out = []
        for (x, y) in pts:
            k = grow * (1 + self.rng.uniform(-wobble, wobble))
            out.append((cx + (x - cx) * k + offset[0], cy + (y - cy) * k + offset[1]))
        self.wash.append((smooth_d(out), alpha))

    def wash_circle(self, x, y, r, alpha=0.5, offset=(1.2, 1.0)):
        pts = [(x + r * math.cos(2 * math.pi * i / 14), y + r * math.sin(2 * math.pi * i / 14)) for i in range(14)]
        self.blob(pts, alpha, offset, grow=1.0, wobble=0.08)

    # --- folha com tinta, nervuras, hachura e aguada
    def leaf(self, x, y, angle, L, W, veins=4, hatch=True, wash=0.55, bend=0.0, weight=1.0, asym=0.92, tip=0.72):
        T = Transform(x, y, angle, bend=bend, length=L)
        upper = [T(*p) for p in bez_pts((0, 0), (L * 0.22, -W * 1.05), (L * tip, -W * 0.95), (L, 0), 20)]
        lower = [T(*p) for p in bez_pts((0, 0), (L * 0.26, W * asym), (L * tip, W * 0.85 * asym), (L, 0), 20)]
        sw = weight
        self.stroke(upper, 0.35 * sw, 1.25 * sw, 0.25 * sw)
        self.stroke(lower, 0.35 * sw, 1.05 * sw, 0.25 * sw)
        self.stroke([T(L * t / 20, 0) for t in range(0, 19)], 0.9 * sw, 0.75 * sw, 0.15 * sw)  # nervura central
        for i in range(veins):
            t = 0.18 + 0.58 * i / max(1, veins - 1)
            for side in (-1, 1):
                reach = (W * 0.62 if side < 0 else W * 0.55 * asym) * (1 - 0.55 * t)
                pts = bez_pts((L * t, 0), (L * (t + 0.05), side * reach * 0.45), (L * (t + 0.11), side * reach * 0.8),
                              (L * (t + 0.15), side * reach), 8)
                self.stroke([T(*p) for p in pts], 0.45 * sw, 0.4 * sw, 0.1 * sw, alpha=0.85)
        if hatch:
            # hachura curta no lado sombreado (inferior), paralela e diagonal
            for i in range(7):
                t = 0.2 + 0.08 * i
                bx, by = L * t, W * 0.5 * asym * math.sin(math.pi * min(1, t * 1.1))
                pts = [T(bx, by * 0.55), T(bx + L * 0.03, by * 0.95)]
                self.stroke(pts, 0.3 * sw, 0.35 * sw, 0.15 * sw, alpha=0.6)
        if wash:
            outline = upper + lower[::-1]
            self.blob(outline[::2], alpha=wash, offset=(1.8, 1.4))

    def to_xml(self, layer):
        paths = self.ink if layer == "ink" else self.wash
        w, h = self.size
        out = [
            '<?xml version="1.0" encoding="utf-8"?>',
            "<!-- Gerado por tools/illustrations.py — não editar à mão. -->",
            '<vector xmlns:android="http://schemas.android.com/apk/res/android"',
            f'    android:width="{w}dp" android:height="{h}dp"',
            f'    android:viewportWidth="{w}" android:viewportHeight="{h}">',
        ]
        for d, a in paths:
            alpha = f' android:fillAlpha="{f(a)}"' if a < 1 else ""
            out.append(f'    <path android:fillColor="{INK}"{alpha} android:pathData="{d}"/>')
        out.append("</vector>")
        return "\n".join(out) + "\n"


# ------------------------------------------------------------------ motivos

def sprig():
    """Ramo de folhas alternadas, à maneira de uma prancha de herbário."""
    d = Drawing((200, 200), seed=3)
    p = [(26, 192), (58, 146), (108, 84), (174, 20)]
    d.curve(*p, w0=2.2, w1=1.8, w2=0.5, n=40)
    pts = bez_pts(*p, n=60)
    for i in range(8):
        t = 0.1 + 0.8 * i / 7
        idx = int(t * 59)
        x, y = pts[idx]
        a = angle_at(pts, idx)
        side = 1 if i % 2 == 0 else -1
        L = 58 - 26 * t
        # pecíolo curto
        px, py = x + math.cos(a + side * 0.9) * 4, y + math.sin(a + side * 0.9) * 4
        d.stroke([(x, y), (px, py)], 0.8, 0.8, 0.6)
        d.leaf(px, py, a + side * 0.78, L, L * 0.3, veins=4 if L > 34 else 3, bend=side * 0.3, wash=0.5)
    x, y = pts[-1]
    d.leaf(x, y, angle_at(pts, 59) - 0.05, 24, 7, veins=2, hatch=False, wash=0.45)
    # botão terminal e pequenos frutos
    for (t, side) in ((0.34, 1), (0.56, -1)):
        idx = int(t * 59)
        x, y = pts[idx]
        a = angle_at(pts, idx) - side * 1.4
        ex, ey = x + math.cos(a) * 12, y + math.sin(a) * 12
        d.stroke([(x, y), ((x + ex) / 2 + 1, (y + ey) / 2), (ex, ey)], 0.6, 0.7, 0.5)
        d.ring(ex, ey, 3.2, 0.8)
        d.wash_circle(ex, ey, 3.4, alpha=0.75)
    return d


def fern():
    d = Drawing((200, 200), seed=5)
    p = [(104, 198), (98, 140), (114, 72), (96, 6)]
    d.curve(*p, w0=2.4, w1=1.6, w2=0.4, n=40)
    pts = bez_pts(*p, n=80)
    for i in range(13):
        t = 0.06 + 0.88 * i / 12
        idx = int(t * 79)
        x, y = pts[idx]
        a = angle_at(pts, idx)
        L = 50 * (1 - t) ** 0.9 + 7
        for side in (-1, 1):
            pa = a + side * 1.12
            d.leaf(x, y, pa, L, L * 0.2, veins=0, hatch=L > 30, wash=0.45, weight=0.75, bend=-side * 0.35, tip=0.55)
            # recortes da pina: pequenos traços que sugerem os lóbulos
            for k in range(2, int(L / 6)):
                bx = x + math.cos(pa) * k * 5.5
                by = y + math.sin(pa) * k * 5.5
                w = L * 0.2 * math.sin(math.pi * min(1, k * 5.5 / L)) * 0.8
                for s2 in (-1, 1):
                    d.stroke([(bx + math.cos(pa + s2 * math.pi / 2) * w * 0.55, by + math.sin(pa + s2 * math.pi / 2) * w * 0.55),
                              (bx + math.cos(pa + s2 * math.pi / 2) * w, by + math.sin(pa + s2 * math.pi / 2) * w)],
                             0.2, 0.3, 0.1, alpha=0.7)
    return d


def ginkgo():
    """Folha de ginkgo: leque com nervuras radiais e chanfro central."""
    d = Drawing((200, 200), seed=7)
    cx, cy = 100, 148
    d.curve((cx, cy), (cx + 2, cy + 14), (cx - 4, cy + 28), (cx - 10, cy + 42), 1.8, 1.4, 0.5)
    span = math.radians(48)
    n = 48
    outer = []
    for i in range(n):
        u = i / (n - 1)
        ang = -math.pi / 2 - span + 2 * span * u
        r = 92 + 4 * math.sin(u * math.pi * 7) * (1 - abs(u - 0.5) * 2)  # borda levemente ondulada
        notch = max(0.0, 1 - abs(u - 0.5) / 0.07)
        r -= 16 * notch ** 1.4
        r *= 0.74 + 0.26 * math.sin(math.pi * u) ** 0.45  # ombros arredondados
        outer.append((cx + r * math.cos(ang), cy + r * math.sin(ang)))
    # lados do leque: curvas côncavas da base às pontas
    for end_pt, sgn in ((outer[0], -1), (outer[-1], 1)):
        mx, my = (cx + end_pt[0]) / 2 + sgn * 6, (cy + end_pt[1]) / 2 + 10
        d.curve((cx, cy), (mx, my), (mx + (end_pt[0] - mx) * 0.4, my + (end_pt[1] - my) * 0.6), end_pt, 0.5, 1.2, 0.6)
    d.stroke(outer, 0.6, 1.4, 0.6)
    for i in range(30):
        u = (i + 0.5) / 30
        ang = -math.pi / 2 - span * 0.95 + 2 * span * 0.95 * u
        notch = max(0.0, 1 - abs(u - 0.5) / 0.07)
        r = (86 - 16 * notch ** 1.4 - 3) * (0.74 + 0.26 * math.sin(math.pi * u) ** 0.45)
        # nervuras dicotômicas: bifurcam na metade
        mid = (cx + r * 0.5 * math.cos(ang), cy + r * 0.5 * math.sin(ang))
        d.stroke(bez_pts((cx, cy - 3), (cx + 12 * math.cos(ang), cy - 3 + 12 * math.sin(ang)), mid, mid, 8), 0.15, 0.4, 0.2, alpha=0.8)
        if i % 2 == 0:
            for k in (-0.035, 0.035):
                end = (cx + r * math.cos(ang + k), cy + r * math.sin(ang + k))
                d.stroke([mid, end], 0.2, 0.3, 0.1, alpha=0.75)
    d.blob([(cx, cy)] + outer[::3] + [outer[-1], (cx, cy)], alpha=0.5, offset=(2.5, 2.0), grow=0.98, wobble=0.02)
    return d


def flower():
    """Flor do campo com caule, botão e folhas lanceoladas."""
    d = Drawing((200, 200), seed=9)
    cx, cy = 96, 62
    for i in range(8):
        a = -math.pi / 2 + i * 2 * math.pi / 8 + 0.15
        d.leaf(cx + 6 * math.cos(a), cy + 6 * math.sin(a), a, 40, 13, veins=0, hatch=False, wash=0.5, weight=0.85,
               bend=0.25 * (1 if i % 2 else -1), tip=0.62)
        # estrias da pétala
        for k in (-1, 1):
            pts = [(cx + (12 + s) * math.cos(a) + k * 2.5 * math.cos(a + math.pi / 2),
                    cy + (12 + s) * math.sin(a) + k * 2.5 * math.sin(a + math.pi / 2)) for s in range(0, 14, 2)]
            d.stroke(pts, 0.2, 0.35, 0.1, alpha=0.7)
    d.ring(cx, cy, 7, 1.1)
    for i in range(14):
        a = i * 2 * math.pi / 14
        d.dot(cx + 3.6 * math.cos(a), cy + 3.6 * math.sin(a), 0.9)
    d.wash_circle(cx, cy, 7, alpha=0.8)
    stem = [(cx, cy + 8), (cx + 6, cy + 60), (cx - 8, cy + 100), (cx - 2, cy + 136)]
    d.curve(*stem, 1.8, 1.4, 0.6, n=30)
    sp = bez_pts(*stem, n=30)
    d.leaf(*sp[14], 0.35, 44, 9, veins=3, bend=0.4, wash=0.45)
    d.leaf(*sp[21], math.pi - 0.45, 40, 8, veins=3, bend=-0.4, wash=0.45)
    return d


def seedhead():
    d = Drawing((200, 200), seed=11)
    cx, cy = 100, 68
    d.wash_circle(cx, cy, 52, alpha=0.18, offset=(3, 2))
    d.ring(cx, cy, 4.5, 1.0)
    d.wash_circle(cx, cy, 5, alpha=0.8)
    rng = random.Random(4)
    for i in range(44):
        a = i * 2 * math.pi / 44 + rng.uniform(-0.04, 0.04)
        r = 46 + rng.uniform(-5, 4)
        ex, ey = cx + r * math.cos(a), cy + r * math.sin(a)
        d.stroke([(cx + 5 * math.cos(a), cy + 5 * math.sin(a)), (ex, ey)], 0.35, 0.3, 0.12, alpha=0.9)
        for k in range(5):
            fa = a + (k - 2) * 0.22
            d.stroke([(ex, ey), (ex + 6 * math.cos(fa), ey + 6 * math.sin(fa))], 0.18, 0.2, 0.05, alpha=0.75)
    # sementes que partem
    for (sx, sy, a) in ((166, 40, -0.6), (178, 70, -0.2), (156, 18, -1.0)):
        d.stroke([(sx, sy), (sx + 9 * math.cos(a), sy + 9 * math.sin(a))], 0.4, 0.35, 0.1)
        ex, ey = sx + 9 * math.cos(a), sy + 9 * math.sin(a)
        for k in range(5):
            fa = a + (k - 2) * 0.28
            d.stroke([(ex, ey), (ex + 5 * math.cos(fa), ey + 5 * math.sin(fa))], 0.15, 0.18, 0.05)
    d.curve((cx, cy + 5), (cx - 4, cy + 50), (cx + 8, cy + 90), (cx + 2, 198), 1.6, 1.3, 0.6)
    d.leaf(cx + 4, 170, -2.4, 40, 6, veins=0, hatch=False, wash=0.4, bend=0.4)
    return d


def olive():
    d = Drawing((200, 200), seed=13)
    p = [(14, 126), (60, 108), (122, 84), (188, 70)]
    d.curve(*p, 2.0, 1.6, 0.5, n=36)
    pts = bez_pts(*p, n=60)
    for i in range(10):
        t = 0.06 + 0.86 * i / 9
        idx = int(t * 59)
        x, y = pts[idx]
        a = angle_at(pts, idx)
        side = 1 if i % 2 == 0 else -1
        d.leaf(x, y, a + side * 0.55, 42 - 12 * t, 6.5, veins=0, hatch=i % 3 == 0, wash=0.5, bend=side * 0.2, tip=0.65)
    for (t, dx, dy) in ((0.32, 4, 16), (0.38, -6, 22), (0.62, 2, 18)):
        x, y = pts[int(t * 59)]
        ox, oy = x + dx, y + dy
        d.stroke([(x, y), (ox, oy - 8)], 0.6, 0.6, 0.5)
        oval = [(ox + 6.5 * math.cos(u) * math.cos(0.3) - 9 * math.sin(u) * math.sin(0.3),
                 oy + 6.5 * math.cos(u) * math.sin(0.3) + 9 * math.sin(u) * math.cos(0.3)) for u in
                [2 * math.pi * k / 30 for k in range(31)]]
        d.stroke(oval, 0.8, 1.1, 0.8)
        d.blob(oval[::2], alpha=0.85, offset=(1.2, 1.0))
        d.dot(ox + 2.2, oy - 3.5, 1.1, alpha=0.6)  # brilho
    return d


def moth():
    """Mariposa de caderno naturalista, asas com padrão em aguada."""
    d = Drawing((200, 200), seed=17)
    cx, cy = 100, 100
    for side in (-1, 1):
        fw = [(cx, cy - 6), (cx + side * 30, cy - 52), (cx + side * 84, cy - 46), (cx + side * 88, cy - 18)]
        fw2 = [(cx + side * 88, cy - 18), (cx + side * 70, cy + 4), (cx + side * 24, cy + 2), (cx, cy - 2)]
        hw = [(cx, cy + 2), (cx + side * 48, cy + 6), (cx + side * 68, cy + 40), (cx + side * 40, cy + 58)]
        hw2 = [(cx + side * 40, cy + 58), (cx + side * 20, cy + 64), (cx + side * 6, cy + 30), (cx, cy + 6)]
        for seg in (fw, fw2, hw, hw2):
            d.curve(*seg, 0.5, 1.4, 0.5)
        fpts = bez_pts(*fw, n=12) + bez_pts(*fw2, n=12)
        hpts = bez_pts(*hw, n=12) + bez_pts(*hw2, n=12)
        d.blob(fpts[::2], alpha=0.45, offset=(1.5, 1.5))
        d.blob(hpts[::2], alpha=0.35, offset=(1.5, 1.5))
        # ocelo
        ox, oy = cx + side * 56, cy - 24
        d.ring(ox, oy, 8, 0.9)
        d.ring(ox, oy, 3.6, 0.7)
        d.wash_circle(ox, oy, 8, alpha=0.6)
        # nervuras
        for k in range(4):
            a = -0.35 - 0.22 * k
            d.curve((cx + side * 8, cy - 4), (cx + side * 30, cy - 10 - 6 * k), (cx + side * 60, cy - 20 - 6 * k),
                    (cx + side * (82 - 6 * k), cy - 22 - 5 * k), 0.15, 0.35, 0.1, n=12, alpha=0.75)
        for k in range(3):
            d.curve((cx + side * 6, cy + 6), (cx + side * 24, cy + 14 + 6 * k), (cx + side * 40, cy + 26 + 8 * k),
                    (cx + side * (50 - 4 * k), cy + 36 + 7 * k), 0.15, 0.3, 0.1, n=12, alpha=0.75)
        # franja: hachura curta na borda
        for p in bez_pts(*fw2, n=10)[1:-2]:
            d.stroke([p, (p[0] + side * 1.5, p[1] + 3.5)], 0.2, 0.3, 0.1, alpha=0.7)
        # antenas plumosas
        ant = bez_pts((cx + side * 2, cy - 22), (cx + side * 6, cy - 40), (cx + side * 16, cy - 52), (cx + side * 26, cy - 58), 14)
        d.stroke(ant, 0.4, 0.6, 0.2)
        for i, (x, y) in enumerate(ant[2:-1]):
            d.stroke([(x, y), (x - side * 2.5, y - 3)], 0.15, 0.25, 0.05)
            d.stroke([(x, y), (x + side * 2.5, y - 1)], 0.15, 0.25, 0.05)
    body = [(cx + 4.5 * math.cos(u), cy + 26 * math.sin(u) + 6) for u in [2 * math.pi * k / 30 for k in range(31)]]
    d.stroke(body, 0.8, 1.2, 0.8)
    for k in range(6):
        y = cy - 10 + k * 7
        d.stroke([(cx - 4, y), (cx + 4, y + 1)], 0.3, 0.4, 0.2, alpha=0.8)
    d.blob(body[::2], alpha=0.7, offset=(1, 1))
    d.ring(cx, cy - 24, 4.5, 0.9)
    return d


def quill():
    """Pena de escrever: o caderno do escritor."""
    d = Drawing((200, 200), seed=19)
    p = [(30, 186), (70, 130), (122, 72), (182, 14)]
    shaft = bez_pts(*p, n=70)
    d.stroke(shaft, 0.8, 2.2, 0.4)
    vane_l, vane_r = [], []
    for i in range(12, 68, 2):
        t = i / 69
        x, y = shaft[i]
        a = angle_at(shaft, i)
        width = 30 * math.sin(math.pi * min(1, (t - 0.15) / 0.85)) ** 0.7 + 2
        for side, store in ((-1, vane_l), (1, vane_r)):
            w = width * (1.0 if side < 0 else 0.62)
            ba = a + side * 1.05 - 0.25 * side * t
            ex, ey = x + w * math.cos(ba), y + w * math.sin(ba)
            mid = (x + w * 0.5 * math.cos(ba + side * 0.12), y + w * 0.5 * math.sin(ba + side * 0.12))
            d.stroke([(x, y), mid, (ex, ey)], 0.25, 0.32, 0.08, alpha=0.85)
            store.append((ex, ey))
    # pequenas separações nas barbas, como na pena real
    d.blob([shaft[12]] + vane_l + [shaft[68]], alpha=0.45, offset=(2, 1.5), wobble=0.03)
    d.blob([shaft[12]] + vane_r + [shaft[68]], alpha=0.3, offset=(2, 1.5), wobble=0.03)
    # ponta (bico) e gota de tinta
    tip = shaft[0]
    d.stroke([shaft[6], tip], 1.6, 1.2, 0.2)
    d.dot(tip[0] - 4, tip[1] + 6, 2.2)
    d.wash_circle(tip[0] - 6, tip[1] + 9, 6, alpha=0.5)
    return d


def compass():
    """Rosa dos ventos de diário de viagem."""
    d = Drawing((200, 200), seed=23)
    cx, cy = 100, 100
    d.ring(cx, cy, 70, 0.9)
    d.ring(cx, cy, 64, 0.5)
    for i in range(64):
        a = i * 2 * math.pi / 64
        r1 = 64 if i % 4 else 58
        d.stroke([(cx + r1 * math.cos(a), cy + r1 * math.sin(a)), (cx + 70 * math.cos(a), cy + 70 * math.sin(a))], 0.3, 0.35, 0.3)
    for i in range(8):
        a = -math.pi / 2 + i * math.pi / 4
        length = 86 if i % 2 == 0 else 50
        w = 11 if i % 2 == 0 else 7
        tipx, tipy = cx + length * math.cos(a), cy + length * math.sin(a)
        l = (cx + w * math.cos(a - math.pi / 2), cy + w * math.sin(a - math.pi / 2))
        r = (cx + w * math.cos(a + math.pi / 2), cy + w * math.sin(a + math.pi / 2))
        d.stroke([l, (tipx, tipy)], 0.6, 1.0, 0.3)
        d.stroke([r, (tipx, tipy)], 0.6, 1.0, 0.3)
        d.stroke([(cx, cy), (tipx, tipy)], 0.5, 0.4, 0.1, alpha=0.7)
        d.blob([(cx, cy), l, (tipx, tipy)], alpha=0.6 if i % 2 == 0 else 0.35, offset=(0.8, 0.8), grow=1.0, wobble=0.0)
    d.ring(cx, cy, 5, 1.0)
    # N
    nx, ny = cx, cy - 92
    d.stroke([(nx - 4, ny + 5), (nx - 4, ny - 5)], 0.8, 0.9, 0.8)
    d.stroke([(nx - 4, ny - 5), (nx + 4, ny + 5)], 0.6, 0.7, 0.6)
    d.stroke([(nx + 4, ny + 5), (nx + 4, ny - 5)], 0.8, 0.9, 0.8)
    return d


def corner():
    """Pequeno ramo de canto (marcador de página)."""
    d = Drawing((100, 100), seed=29)
    p = [(4, 96), (22, 68), (44, 38), (80, 8)]
    d.curve(*p, 1.4, 1.1, 0.3)
    pts = bez_pts(*p, n=40)
    for i in range(5):
        t = 0.14 + 0.7 * i / 4
        idx = int(t * 39)
        side = 1 if i % 2 == 0 else -1
        d.leaf(*pts[idx], angle_at(pts, idx) + side * 0.8, 22 - 8 * t, 6.5 - 2 * t, veins=2, hatch=False, wash=0.5,
               bend=side * 0.3, weight=0.8)
    return d


def divider():
    """Divisória de caderno: filete com um pequeno ramo e três pontos."""
    d = Drawing((240, 24), seed=31)
    d.stroke([(4, 12), (96, 12)], 0.1, 0.7, 0.4, alpha=0.9)
    d.stroke([(144, 12), (236, 12)], 0.4, 0.7, 0.1, alpha=0.9)
    d.leaf(120, 13, math.pi + 0.45, 17, 5, veins=0, hatch=False, wash=0.6, weight=0.75)
    d.leaf(120, 13, -0.45, 17, 5, veins=0, hatch=False, wash=0.6, weight=0.75)
    d.curve((120, 13), (119, 16), (121, 19), (120, 22), 0.6, 0.6, 0.3)
    for x in (108, 132):
        d.dot(x, 12, 0.9)
    return d


MOTIFS = {
    "art_sprig": sprig,
    "art_fern": fern,
    "art_ginkgo": ginkgo,
    "art_flower": flower,
    "art_seedhead": seedhead,
    "art_olive": olive,
    "art_moth": moth,
    "art_quill": quill,
    "art_compass": compass,
    "art_corner": corner,
    "art_divider": divider,
}


# ------------------------------------------------------------------ símbolos (24dp, uma camada)

class Icon(Drawing):
    def __init__(self):
        super().__init__((24, 24))


def icon_leaf():
    d = Icon(); d.leaf(4, 20, -0.78, 21, 7, veins=3, hatch=False, wash=0, weight=0.75); d.curve((4, 20), (3, 21), (2.5, 22), (2, 23), 0.6, 0.6, 0.4); return d
def icon_fern():
    d = Icon(); p = [(12, 23), (11, 16), (13, 9), (11, 1)]; d.curve(*p, 1.0, 0.8, 0.3)
    pts = bez_pts(*p, n=20)
    for i in range(6):
        idx = 2 + i * 3
        for s in (-1, 1):
            d.leaf(*pts[idx], angle_at(pts, idx) + s * 1.15, 7 - i * 0.9, 2.2 - i * 0.25, veins=0, hatch=False, wash=0, weight=0.55)
    return d
def icon_flower():
    d = Icon()
    for i in range(6):
        a = -math.pi / 2 + i * math.pi / 3
        d.leaf(12 + math.cos(a), 9 + math.sin(a), a, 6.5, 2.8, veins=0, hatch=False, wash=0, weight=0.6)
    d.dot(12, 9, 1.3); d.curve((12, 11), (12.6, 15), (11.4, 19), (12, 23), 0.8, 0.8, 0.4); return d
def icon_sprig():
    d = Icon(); p = [(4, 22), (8, 16), (13, 9), (20, 2)]; d.curve(*p, 0.9, 0.8, 0.3)
    pts = bez_pts(*p, n=20)
    for i in range(4):
        idx = 4 + i * 4; s = 1 if i % 2 == 0 else -1
        d.leaf(*pts[idx], angle_at(pts, idx) + s * 0.85, 6, 2, veins=0, hatch=False, wash=0, weight=0.6)
    return d
def icon_seed():
    d = Icon(); d.ring(12, 9, 1.2, 0.7)
    for i in range(14):
        a = i * 2 * math.pi / 14
        d.stroke([(12 + 1.6 * math.cos(a), 9 + 1.6 * math.sin(a)), (12 + 7 * math.cos(a), 9 + 7 * math.sin(a))], 0.3, 0.35, 0.15)
    d.curve((12, 10.5), (11.5, 15), (12.5, 19), (12, 23), 0.8, 0.8, 0.4); return d
def icon_moon():
    d = Icon()
    c1, r1 = (12.0, 12.0), 9.0
    c2, r2 = (16.0, 9.0), 7.5
    # pontos de interseção dos dois círculos
    dx, dy = c2[0] - c1[0], c2[1] - c1[1]
    dist = math.hypot(dx, dy)
    a = (r1 * r1 - r2 * r2 + dist * dist) / (2 * dist)
    h = math.sqrt(r1 * r1 - a * a)
    px, py = c1[0] + a * dx / dist, c1[1] + a * dy / dist
    i1 = (px + h * dy / dist, py - h * dx / dist)
    i2 = (px - h * dy / dist, py + h * dx / dist)
    def arc(c, r, p_from, p_to, long_way):
        a0 = math.atan2(p_from[1] - c[1], p_from[0] - c[0])
        a1 = math.atan2(p_to[1] - c[1], p_to[0] - c[0])
        sweep = (a1 - a0) % (2 * math.pi)
        if long_way and sweep < math.pi: sweep -= 2 * math.pi
        if not long_way and sweep > math.pi: sweep -= 2 * math.pi
        return [(c[0] + r * math.cos(a0 + sweep * k / 24), c[1] + r * math.sin(a0 + sweep * k / 24)) for k in range(25)]
    outer = arc(c1, r1, i1, i2, True)
    inner = arc(c2, r2, i2, i1, False)
    d.ink.append((poly_d(outer + inner), 0.22))
    d.stroke(outer, 0.4, 1.2, 0.4)
    d.stroke(inner, 0.3, 0.8, 0.3)
    return d


def icon_feather():
    d = Icon(); p = [(4, 21), (9, 14), (14, 8), (20, 3)]; shaft = bez_pts(*p, n=20); d.stroke(shaft, 0.6, 1.0, 0.3)
    for i in range(4, 19):
        x, y = shaft[i]; a = angle_at(shaft, i); w = 5 * math.sin(math.pi * (i - 3) / 16) + 0.5
        for s in (-1, 1):
            d.stroke([(x, y), (x + w * math.cos(a + s * 1.0), y + w * math.sin(a + s * 1.0))], 0.15, 0.25, 0.1)
    return d
def icon_wave():
    d = Icon()
    for dy in (8, 13, 18):
        d.curve((2, dy), (6, dy - 3.5), (8, dy - 3.5), (12, dy), 0.4, 0.9, 0.6)
        d.curve((12, dy), (16, dy + 3.5), (18, dy + 3.5), (22, dy), 0.6, 0.9, 0.4)
    return d
def icon_sun():
    d = Icon(); d.ring(12, 12, 4, 1.0)
    for i in range(12):
        a = i * math.pi / 6; r2 = 10 if i % 2 == 0 else 8
        d.stroke([(12 + 6.2 * math.cos(a), 12 + 6.2 * math.sin(a)), (12 + r2 * math.cos(a), 12 + r2 * math.sin(a))], 0.7, 0.6, 0.2)
    return d
def icon_book():
    d = Icon()
    d.curve((12, 6), (9, 4), (5, 4), (3, 5), 0.6, 1.0, 0.6); d.stroke([(3, 5), (3, 19)], 0.8, 0.9, 0.8)
    d.curve((3, 19), (6, 18), (9, 18.5), (12, 20), 0.6, 1.0, 0.6)
    d.curve((12, 6), (15, 4), (19, 4), (21, 5), 0.6, 1.0, 0.6); d.stroke([(21, 5), (21, 19)], 0.8, 0.9, 0.8)
    d.curve((21, 19), (18, 18), (15, 18.5), (12, 20), 0.6, 1.0, 0.6); d.stroke([(12, 6), (12, 20)], 0.6, 0.7, 0.6)
    return d
def icon_ginkgo():
    d = Icon(); cx, cy = 12, 17
    pts = [(cx + 10 * math.cos(u), cy + 10 * math.sin(u)) for u in [math.radians(a) for a in range(-150, -29, 8)]]
    d.stroke([(cx, cy), pts[0]], 0.4, 0.7, 0.4); d.stroke([(cx, cy), pts[-1]], 0.4, 0.7, 0.4)
    d.stroke(pts[:7], 0.5, 0.9, 0.5); d.stroke(pts[8:], 0.5, 0.9, 0.5)
    for i in range(1, 7):
        u = math.radians(-150 + 120 * i / 7)
        d.stroke([(cx, cy), (cx + 8.5 * math.cos(u), cy + 8.5 * math.sin(u))], 0.1, 0.25, 0.1)
    d.curve((cx, cy), (cx + 0.5, cy + 2), (cx - 1, cy + 4), (cx - 1.5, cy + 6), 0.7, 0.7, 0.4); return d
def icon_moth():
    d = Icon(); cx, cy = 12, 12
    for s in (-1, 1):
        d.curve((cx, cy - 1), (cx + s * 4, cy - 8), (cx + s * 10, cy - 7), (cx + s * 10.5, cy - 2), 0.3, 0.8, 0.4)
        d.curve((cx + s * 10.5, cy - 2), (cx + s * 8, cy + 1), (cx + s * 3, cy + 1), (cx, cy), 0.4, 0.7, 0.3)
        d.curve((cx, cy + 1), (cx + s * 6, cy + 2), (cx + s * 8, cy + 6), (cx + s * 4.5, cy + 8), 0.3, 0.7, 0.4)
        d.curve((cx + s * 4.5, cy + 8), (cx + s * 2, cy + 8), (cx + s * 1, cy + 4), (cx, cy + 1.5), 0.4, 0.6, 0.3)
        d.ring(cx + s * 6.5, cy - 3.5, 1.3, 0.5)
        d.curve((cx + s * 0.5, cy - 3), (cx + s * 1, cy - 6), (cx + s * 2.5, cy - 8), (cx + s * 4, cy - 9), 0.3, 0.4, 0.2)
    d.stroke([(cx, cy - 3), (cx, cy + 6)], 1.0, 1.4, 0.6); return d
def icon_compass():
    d = Icon(); d.ring(12, 12, 9.5, 0.6)
    for i in range(4):
        a = -math.pi / 2 + i * math.pi / 2
        tip = (12 + 9 * math.cos(a), 12 + 9 * math.sin(a))
        l = (12 + 2 * math.cos(a - math.pi / 2), 12 + 2 * math.sin(a - math.pi / 2))
        r = (12 + 2 * math.cos(a + math.pi / 2), 12 + 2 * math.sin(a + math.pi / 2))
        d.stroke([l, tip], 0.5, 0.6, 0.2); d.stroke([r, tip], 0.5, 0.6, 0.2)
        if i == 0:
            d.ink.append((poly_d([l, tip, (12, 12)]), 1.0))
    return d


def icon_tree():
    d = Icon(); d.stroke([(12, 23), (12, 13)], 1.2, 1.0, 0.7)
    d.stroke([(12, 17), (9, 14)], 0.6, 0.6, 0.3); d.stroke([(12, 16), (15, 13)], 0.6, 0.6, 0.3)
    crown = [(12 + (7 + 0.8 * abs(math.sin(4 * u))) * math.cos(u), 9.5 + (6.2 + 0.8 * abs(math.sin(4 * u))) * math.sin(u)) for u in [2 * math.pi * k / 64 for k in range(65)]]
    d.stroke(crown, 0.6, 1.0, 0.6); return d
def icon_mountain():
    d = Icon(); d.stroke([(2, 20), (9, 7), (13, 13), (16, 9), (22, 20)], 0.6, 1.1, 0.6)
    d.stroke([(7.3, 10.5), (9, 9.4), (10.6, 10.6)], 0.4, 0.6, 0.4); d.stroke([(2, 20), (22, 20)], 0.4, 0.7, 0.4); return d
def icon_star():
    d = Icon(); pts = []
    for k in range(11):
        a = -math.pi / 2 + k * math.pi / 5; r = 9.5 if k % 2 == 0 else 4
        pts.append((12 + r * math.cos(a), 12.5 + r * math.sin(a)))
    d.stroke(pts, 0.6, 0.9, 0.6); return d
def icon_shell():
    d = Icon(); pts = []
    for k in range(60):
        t = k / 59 * 3.3 * math.pi; r = 0.6 + 0.92 * t
        pts.append((12 + r * math.cos(t), 12 + r * math.sin(t) * 0.9))
    d.stroke(pts, 0.3, 1.0, 0.8); return d
def icon_mushroom():
    d = Icon(); cap = [(12 + 9 * math.cos(u), 12 - 7.5 * math.sin(u)) for u in [math.pi * k / 30 for k in range(31)]]
    d.stroke(cap, 0.7, 1.1, 0.7); d.stroke([(3, 12), (21, 12)], 0.5, 0.7, 0.5)
    d.stroke([(10, 12), (9.5, 21), (14.5, 21), (14, 12)], 0.6, 0.9, 0.6)
    for (x, y) in ((8, 8), (13, 6.5), (16, 9.5)): d.dot(x, y, 0.9)
    return d
def icon_bird():
    d = Icon(); d.curve((3, 14), (7, 9), (12, 9), (15, 12), 0.5, 1.1, 0.6); d.curve((15, 12), (17, 9.5), (19, 9), (21, 10), 0.5, 0.8, 0.4)
    d.curve((3, 14), (8, 17), (13, 17), (15, 12), 0.4, 0.9, 0.5); d.curve((8, 13), (10, 9), (13, 6), (15, 5), 0.3, 0.8, 0.3)
    d.dot(18.3, 10.6, 0.6); d.stroke([(7, 17), (6, 21)], 0.3, 0.5, 0.3); d.stroke([(10, 17), (10, 21)], 0.3, 0.5, 0.3); return d
def icon_key():
    d = Icon(); d.ring(7, 12, 4, 1.0); d.ring(7, 12, 1.4, 0.5)
    d.stroke([(11, 12), (22, 12)], 0.9, 1.0, 0.8); d.stroke([(18, 12), (18, 16)], 0.8, 0.8, 0.6); d.stroke([(21, 12), (21, 15)], 0.8, 0.8, 0.6); return d
def icon_envelope():
    d = Icon(); d.stroke([(3, 6), (21, 6), (21, 18), (3, 18), (3, 6)], 0.8, 0.9, 0.8)
    d.stroke([(3, 6.5), (12, 13), (21, 6.5)], 0.5, 0.8, 0.5); d.ring(12, 13.5, 1.6, 0.6); return d
def icon_cup():
    d = Icon(); body = [(5, 9), (5.5, 15), (8, 18.5), (12, 19), (16, 18.5), (18.5, 15), (19, 9)]
    d.stroke(body, 0.6, 1.1, 0.6); d.stroke([(5, 9), (19, 9)], 0.6, 0.9, 0.6)
    handle = [(19 + 2.8 * math.cos(u), 12.5 + 2.6 * math.sin(u)) for u in [-math.pi / 2 + math.pi * k / 16 for k in range(17)]]
    d.stroke(handle, 0.5, 0.8, 0.5); d.stroke([(3, 21), (21, 21)], 0.4, 0.7, 0.4)
    for x in (10, 13): d.curve((x, 7), (x - 1, 5.5), (x + 1, 4), (x, 2.5), 0.2, 0.5, 0.2)
    return d
def icon_drop():
    d = Icon(); pts = [(12, 2.5)]
    for k in range(25):
        u = math.pi * k / 24
        pts.append((12 + 6.5 * math.cos(math.pi + u), 15 + 6.5 * math.sin(u)))
    pts.append((12, 2.5)); d.stroke(pts, 0.6, 1.1, 0.6)
    d.curve((9, 15), (9, 17), (10, 18.5), (11.5, 19), 0.3, 0.6, 0.3); return d
def icon_candle():
    d = Icon(); d.stroke([(8.5, 10), (8.5, 21), (15.5, 21), (15.5, 10), (8.5, 10)], 0.7, 0.9, 0.7)
    d.stroke([(12, 10), (12, 8)], 0.4, 0.5, 0.4)
    flame = [(12 + 2 * math.sin(math.pi * k / 20) * (1 - k / 20), 8 - 6 * k / 20) for k in range(21)]
    flame2 = [(12 - 2 * math.sin(math.pi * k / 20) * (1 - k / 20), 8 - 6 * k / 20) for k in range(21)]
    d.ink.append((poly_d(flame + flame2[::-1]), 0.35)); d.stroke(flame, 0.3, 0.6, 0.2); d.stroke(flame2, 0.3, 0.6, 0.2); return d
def icon_lantern():
    d = Icon(); d.ring(12, 3, 1.2, 0.5); d.stroke([(8, 6), (16, 6)], 0.8, 0.9, 0.8)
    d.stroke([(8, 6), (7, 18), (17, 18), (16, 6)], 0.6, 0.9, 0.6); d.stroke([(6, 18), (18, 18), (18, 20), (6, 20), (6, 18)], 0.6, 0.8, 0.6)
    d.stroke([(12, 6), (12, 18)], 0.3, 0.4, 0.3); d.wash_circle(12, 12.5, 2.5); d.ink.append((smooth_d([(12 + 2 * math.cos(u), 12.5 + 3 * math.sin(u)) for u in [2 * math.pi * k / 10 for k in range(10)]]), 0.3)); return d
def icon_hourglass():
    d = Icon(); d.stroke([(5, 3), (19, 3)], 0.8, 1.0, 0.8); d.stroke([(5, 21), (19, 21)], 0.8, 1.0, 0.8)
    d.curve((7, 3), (7, 9), (11, 10.5), (11.6, 12), 0.5, 0.9, 0.4); d.curve((17, 3), (17, 9), (13, 10.5), (12.4, 12), 0.5, 0.9, 0.4)
    d.curve((11.6, 12), (11, 13.5), (7, 15), (7, 21), 0.4, 0.9, 0.5); d.curve((12.4, 12), (13, 13.5), (17, 15), (17, 21), 0.4, 0.9, 0.5)
    d.ink.append((poly_d([(8.5, 21), (12, 16.5), (15.5, 21)]), 0.45)); return d


SYMBOLS = {
    "symbol_leaf": icon_leaf, "symbol_fern": icon_fern, "symbol_flower": icon_flower, "symbol_sprig": icon_sprig,
    "symbol_seed": icon_seed, "symbol_moon": icon_moon, "symbol_feather": icon_feather, "symbol_wave": icon_wave,
    "symbol_sun": icon_sun, "symbol_book": icon_book, "symbol_ginkgo": icon_ginkgo, "symbol_moth": icon_moth,
    "symbol_compass": icon_compass, "symbol_tree": icon_tree, "symbol_mountain": icon_mountain, "symbol_star": icon_star,
    "symbol_shell": icon_shell, "symbol_mushroom": icon_mushroom, "symbol_bird": icon_bird, "symbol_key": icon_key,
    "symbol_envelope": icon_envelope, "symbol_cup": icon_cup, "symbol_drop": icon_drop, "symbol_candle": icon_candle,
    "symbol_lantern": icon_lantern, "symbol_hourglass": icon_hourglass,
}


def main(out_dir):
    os.makedirs(out_dir, exist_ok=True)
    for name, fn in MOTIFS.items():
        d = fn()
        for layer in ("ink", "wash"):
            with open(os.path.join(out_dir, f"{name}_{layer}.xml"), "w") as fh:
                fh.write(d.to_xml(layer))
    for name, fn in SYMBOLS.items():
        with open(os.path.join(out_dir, f"{name}.xml"), "w") as fh:
            fh.write(fn().to_xml("ink"))


if __name__ == "__main__":
    main(sys.argv[1] if len(sys.argv) > 1 else "app/src/main/res/drawable")
