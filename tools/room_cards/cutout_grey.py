#!/usr/bin/env python3
"""cutout_grey.py <in> <out.png> [white]: вырезает ровный серый/белый фон у картинок карточек (ИИ-генерация
с пятнистым серым фоном и виньеткой). Фон = низконасыщенные пиксели среднего тона, связанные с рамкой кадра;
цветные предметы и свечения остаются. Края — мягкая альфа, свечение вокруг не срезается резко."""
import sys
import numpy as np
from PIL import Image
from scipy import ndimage as ndi

src, dst = sys.argv[1], sys.argv[2]
white = len(sys.argv) > 3
im = Image.open(src).convert("RGB")
a = np.asarray(im).astype(np.float32) / 255
mx, mn = a.max(2), a.min(2)
sat = (mx - mn) / np.maximum(mx, 1e-3)
lum = a.mean(2)
if white:
    cand = (lum > 0.93) & (sat < 0.07)
else:
    cand = (sat < 0.24) & (lum > 0.28) & (lum < 0.9)
cand = ndi.binary_opening(cand, iterations=1)
lab, n = ndi.label(cand)
edge = np.unique(np.concatenate([lab[0], lab[-1], lab[:, 0], lab[:, -1]]))
bg = np.isin(lab, edge[edge > 0])
# закрыть мелкие дырки внутри предметов, не связанные с рамкой (они остаются предметом)
fg = ~bg
fg = ndi.binary_opening(fg, iterations=4)
lab2, n2 = ndi.label(fg)
if n2:
    sizes = ndi.sum(fg, lab2, range(1, n2 + 1))
    keep = np.isin(lab2, 1 + np.where(sizes > 0.02 * fg.size)[0])
    fg = keep
fg = ndi.binary_fill_holes(fg)
alpha = ndi.gaussian_filter(fg.astype(np.float32), 1.3)
alpha = np.clip((alpha - 0.35) / 0.4, 0, 1)
out = np.dstack([np.asarray(im), (alpha * 255).astype(np.uint8)])
Image.fromarray(out, "RGBA").save(dst)
