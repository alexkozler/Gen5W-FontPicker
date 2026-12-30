#!/usr/bin/env python3
"""The icon: "Aa" on handwriting-practice paper. icon.py <app/res> <favicon.png>
The letters are pen strokes, so no font is needed; every size is a PNG with a palette."""
import math, os, sys
from PIL import Image, ImageDraw
S = 1024; Z = 2  # drawn at twice the size: PIL's shapes have hard edges
PAPER, EDGE, RULE, BIG, SMALL = (253, 250, 241), (214, 207, 190), (142, 190, 230), (22, 82, 140), (222, 104, 16)
TOP, MID, BASE, PEN = 226, 512, 798, 74
im = Image.new("RGBA", (S * Z, S * Z), (0, 0, 0, 0)); d = ImageDraw.Draw(im)
def box(x0, y0, x1, y1, r, c): d.rounded_rectangle([v * Z for v in (x0, y0, x1, y1)], r * Z, fill=c)
def pen(c, *points):
    for (x0, y0), (x1, y1) in zip(points, points[1:]):
        n = max(1, int(math.hypot(x1 - x0, y1 - y0) / 2))
        for i in range(n + 1):
            x, y = x0 + (x1 - x0) * i / n, y0 + (y1 - y0) * i / n
            d.ellipse([v * Z for v in (x - PEN / 2, y - PEN / 2, x + PEN / 2, y + PEN / 2)], fill=c)
def arc(cx, cy, rx, ry, a, b): return [(cx + rx * math.cos(math.radians(v)), cy + ry * math.sin(math.radians(v))) for v in range(a, b + (1 if b > a else -1), 3 if b > a else -3)]
box(24, 24, S - 24, S - 24, 210, EDGE); box(38, 38, S - 38, S - 38, 197, PAPER)
for y in (TOP, BASE): box(38, y - 12, S - 38, y + 12, 0, RULE)
for x in range(62, S - 90, 92): box(x, MID - 12, x + 56, MID + 12, 12, RULE)
h = PEN / 2; t, m, b = TOP + h, MID + h, BASE - h  # the strokes stay between the lines
pen(BIG, (144, b), (308, t), (472, b)); pen(BIG, (206, 622), (410, 622))
# the bowl from the stem round to the stem, then the stem down into its tail
x, r = 790, 52; y = (m + b) / 2
pen(SMALL, (x, m + 62), *arc(x - 104, y, 96, (b - m) / 2, -38, -322), (x, b - 62))
pen(SMALL, (x, m - 6), (x, b - r), *arc(x + r, b - r, r, r, 180, 84))
def save(px, path):
    os.makedirs(os.path.dirname(path) or ".", exist_ok=True)
    im.resize((px, px), Image.LANCZOS).quantize(64, Image.Quantize.FASTOCTREE, dither=Image.Dither.NONE).save(path, optimize=True)
for name, px in {"mdpi": 48, "hdpi": 72, "xhdpi": 96, "xxhdpi": 144}.items(): save(px, os.path.join(sys.argv[1], "drawable-" + name, "ic_launcher.png"))
save(192, sys.argv[2])
