#!/usr/bin/env python3
"""Иконка приложения: голова пришельца из логотипа (logo_source.png, прозрачный фон) на небе.

Запуск: python3 tools/app_icon/build.py   (нужны Pillow, numpy)
Пишет ic_launcher_bg/fg/mono в drawable-nodpi и ic_launcher*.png в mipmap-*.
Старый tools/intro_logo/build.py иконку больше не делает.
"""
import os
import numpy as np
from PIL import Image, ImageFilter, ImageDraw

HERE = os.path.dirname(os.path.abspath(__file__))
RES = os.path.join(HERE, "../../app/src/main/res")
NODPI = os.path.join(RES, "drawable-nodpi")
C = 432

src = Image.open(os.path.join(HERE, "logo_source.png")).convert("RGBA")
head = src.crop((640, 60, 1300, 700))
a = np.asarray(head).copy()
a[200 - 60:340 - 60, 1262 - 640:, 3] = 0  # звёздочка справа от головы не нужна
# нижний край головы растворяем, чтобы не торчала шея
fade = np.clip((700 - 60 - np.arange(head.height)) / 40.0, 0, 1)[:, None]
a[..., 3] = (a[..., 3] * fade).astype(np.uint8)
head = Image.fromarray(a, "RGBA")
bb = head.getchannel("A").point(lambda v: 255 if v > 20 else 0).getbbox()
head = head.crop(bb)

tw = int(C * 0.64)
th = int(head.height * tw / head.width)
if th > int(C * 0.66):
    th = int(C * 0.66); tw = int(head.width * th / head.height)
head_s = head.resize((tw, th), Image.LANCZOS)
pos = ((C - tw) // 2, (C - th) // 2 + 4)

bg = Image.new("RGB", (C, C))
px = bg.load()
for y in range(C):
    t = y / (C - 1)
    c = (int(0x6D + (0xD8 - 0x6D) * t), int(0xB8 + (0xEE - 0xB8) * t), int(0xEF + (0xFB - 0xEF) * t))
    for x in range(C):
        px[x, y] = c
cl = Image.new("L", (C, C), 0)
dl = ImageDraw.Draw(cl)
for cx, cy, rr in ((80, 330, 40), (320, 90, 34)):
    for dx, dy, k in ((0, 0, 1.0), (rr * .8, -rr * .2, .8), (rr * 1.5, 0, .9)):
        dl.ellipse((cx + dx - rr * k, cy + dy - rr * k, cx + dx + rr * k, cy + dy + rr * k), fill=255)
cl = cl.filter(ImageFilter.GaussianBlur(2)).point(lambda v: int(v * 0.6))
bg.paste(Image.new("RGB", (C, C), (255, 255, 255)), (0, 0), cl)
bg.save(os.path.join(NODPI, "ic_launcher_bg.png"))

fg = Image.new("RGBA", (C, C), (0, 0, 0, 0))
fg.alpha_composite(head_s, pos)
fg.save(os.path.join(NODPI, "ic_launcher_fg.png"))

# монохром (Android 13): зелёная часть без глаз и щёк
m = np.asarray(head_s).astype(np.int16)
green = (m[..., 1] > m[..., 0] + 15) & (m[..., 1] > m[..., 2] + 40)
alpha = np.where(green, m[..., 3], 0).astype(np.uint8)
ms = Image.fromarray(np.dstack([np.full(alpha.shape, 255, np.uint8)] * 3 + [alpha]), "RGBA")
mono = Image.new("RGBA", (C, C), (0, 0, 0, 0))
mono.alpha_composite(ms, pos)
mono.save(os.path.join(NODPI, "ic_launcher_mono.png"))

# старые лаунчеры
full = bg.convert("RGBA")
full.alpha_composite(fg)
for dens, px_ in (("mdpi", 48), ("hdpi", 72), ("xhdpi", 96), ("xxhdpi", 144), ("xxxhdpi", 192)):
    big = full.crop((int(C * .1), int(C * .1), int(C * .9), int(C * .9))).resize((px_ * 4, px_ * 4), Image.LANCZOS)
    for fn, shape in (("ic_launcher.png", "round_rect"), ("ic_launcher_round.png", "circle")):
        mk = Image.new("L", big.size, 0)
        dd = ImageDraw.Draw(mk)
        if shape == "circle":
            dd.ellipse((0, 0, big.width - 1, big.height - 1), fill=255)
        else:
            dd.rounded_rectangle((0, 0, big.width - 1, big.height - 1), radius=int(big.width * 0.18), fill=255)
        o = big.copy(); o.putalpha(mk)
        o.resize((px_, px_), Image.LANCZOS).save(os.path.join(RES, f"mipmap-{dens}", fn))
# превью для проверки
prev = Image.new("RGB", (C * 2 + 30, C + 20), (40, 40, 50))
prev.paste(full.convert("RGB"), (10, 10))
m2 = Image.new("RGB", (C, C), (230, 230, 230)); m2.paste(Image.new("RGB", (C, C), (30, 30, 30)), (0, 0), mono.getchannel("A"))
prev.paste(m2, (C + 20, 10))
prev.save("/tmp/icon_prev.png")
print("иконка готова", tw, th)
