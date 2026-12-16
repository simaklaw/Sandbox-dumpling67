#!/usr/bin/env python3
"""Иконка приложения: пришелец из логотипа (logo_source.png — чистый вырез, 1536×1145) выглядывает из-за «вывески» на небе.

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
# голова + ручки, выглядывающие из-за вывески (кроп по чистому вырезу 1536×1145)
head = src.crop((460, 20, 1080, 640))
a = np.asarray(head).copy()
a[140:260, 535:, 3] = 0  # звёздочка справа от головы не нужна
# ниже линии подбородка оставляем только зелёное (ручки и тело): вывеску заменит нарисованная полоса
yy = np.arange(a.shape[0])[:, None]
r, g, b = a[..., 0].astype(int), a[..., 1].astype(int), a[..., 2].astype(int)
green = (g > r + 8) & (g > b + 35)
keep = np.where((yy > 520) & ~green, 0, a[..., 3]).astype(np.uint8)
keep = np.asarray(Image.fromarray(keep).filter(ImageFilter.MedianFilter(5)))   # убрать крошки от вывески
a[..., 3] = keep
head = Image.fromarray(a, "RGBA")
bb = head.getchannel("A").point(lambda v: 255 if v > 20 else 0).getbbox()
head = head.crop(bb)

tw = int(C * 0.68)
th = int(head.height * tw / head.width)
if th > int(C * 0.70):
    th = int(C * 0.70); tw = int(head.width * th / head.height)
head_s = head.resize((tw, th), Image.LANCZOS)
BAND_TOP = int(C * 0.74)                      # верх «вывески»
pos = ((C - tw) // 2, BAND_TOP - th + int(th * 0.09))   # ручки лежат на вывеске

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
db = ImageDraw.Draw(bg)
db.rectangle((0, BAND_TOP, C, C), fill=(0x1C, 0x5B, 0x6B))
db.rectangle((0, BAND_TOP, C, BAND_TOP + 7), fill=(0xC9, 0x9A, 0x4B))
db.rectangle((0, BAND_TOP + 7, C, BAND_TOP + 20), fill=(0xFA, 0xEE, 0xD2))
db.rectangle((0, BAND_TOP + 20, C, BAND_TOP + 27), fill=(0xE2, 0xC2, 0x86))
bg.save(os.path.join(NODPI, "ic_launcher_bg.png"))

fg = Image.new("RGBA", (C, C), (0, 0, 0, 0))
fg.alpha_composite(head_s, pos)
fg.save(os.path.join(NODPI, "ic_launcher_fg.png"))

# монохром (Android 13): зелёная часть без глаз и щёк
m = np.asarray(head_s).astype(np.int16)
alpha = m[..., 3].astype(np.uint8)
green = (m[..., 1] > m[..., 0] + 15) & (m[..., 1] > m[..., 2] + 40)
alpha = np.where(green, alpha, 0).astype(np.uint8)
alpha = np.asarray(Image.fromarray(alpha).filter(ImageFilter.MaxFilter(5)).filter(ImageFilter.MinFilter(5)).filter(ImageFilter.GaussianBlur(1.2)).point(lambda v: 255 if v > 110 else 0))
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
