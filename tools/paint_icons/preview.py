#!/usr/bin/env python3
"""Картинка всех иконок «Рисования» из PaintIcons.kt (нужен cairosvg). Запуск: python3 preview.py out.png"""
import os
import re
import sys

import cairosvg

SRC = os.path.join(os.path.dirname(__file__), "../../app/src/main/java/com/example/ui/screens/PaintIcons.kt")
src = open(SRC, encoding="utf-8").read()
wave = re.search(r'WAVE = "([^"]+)"', src).group(1)
consts = {"TINT": "#FF5B8F", "INK": "#354861", "0L": None}


def color(v):
    if v in consts:
        c = consts[v]
        return (c, 1.0) if c else (None, 1.0)
    a, rgb = int(v[2:4], 16) / 255, v[4:10]
    return "#" + rgb, a


cells = []
for name, body in re.findall(r"val (\w+) = listOf\((.*?)\)\s*(?=\n\s*(?:val |private |\}))", src, re.S):
    layers = []
    for d, rest in re.findall(r'IconLayer\((WAVE|"[^"]*")(.*?)\)(?=,?\s*(?:IconLayer|$))', body, re.S):
        d = wave if d == "WAVE" else d.strip('"')
        args = [a.strip() for a in rest.split(",") if a.strip()]
        fill, fa = color(args[0]) if args else (None, 1)
        stroke, sa = color(args[1]) if len(args) > 1 else (None, 1)
        width = float(args[2].rstrip("f")) if len(args) > 2 else 2.5
        attrs = f'fill="{fill or "none"}" fill-opacity="{fa}"'
        if stroke:
            attrs += (f' stroke="{stroke}" stroke-opacity="{sa}" stroke-width="{width}"'
                      ' stroke-linecap="round" stroke-linejoin="round"')
        layers.append(f'<path d="{d}" {attrs}/>')
    cells.append((name, "".join(layers)))

cols = 5
rows = (len(cells) + cols - 1) // cols
svg = [f'<svg xmlns="http://www.w3.org/2000/svg" width="{cols * 140}" height="{rows * 150}" style="background:#fff">',
       f'<rect width="100%" height="100%" fill="#FFF8EE"/>']
for i, (name, layers) in enumerate(cells):
    x, y = (i % cols) * 140 + 22, (i // cols) * 150 + 12
    svg.append(f'<g transform="translate({x},{y}) scale(2)">{layers}</g>'
               f'<text x="{x + 48}" y="{y + 122}" font-size="16" text-anchor="middle" font-family="sans-serif">{name}</text>')
svg.append("</svg>")
cairosvg.svg2png(bytestring="".join(svg).encode(), write_to=sys.argv[1])
print(len(cells), "icons")
