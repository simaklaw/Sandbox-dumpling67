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
# Серо-бежевая дымка у границы (запечённое свечение) похожа на фон: срезаем пиксели, близкие к
# локальному цвету фона, если они не глубоко внутри предмета.
w0 = ndi.gaussian_filter(bg.astype(np.float32), 10)
B0 = np.dstack([ndi.gaussian_filter(a[..., c] * bg, 10) / np.maximum(w0, 1e-4) for c in range(3)])
near = np.linalg.norm(a - B0, axis=2) < 0.12
core = ndi.binary_erosion(fg, iterations=14)
fg = fg & ~(near & ~core)
fg = ndi.binary_opening(fg, iterations=2)
lab3, n3 = ndi.label(fg)
if n3:
    sz = ndi.sum(fg, lab3, range(1, n3 + 1))
    fg = np.isin(lab3, 1 + np.where(sz > 0.02 * fg.size)[0])
fg = ndi.binary_fill_holes(fg)

# Мягкая альфа, затем «деконтаминация» края: цвет у границы содержит примесь серого фона
# (отсюда ореол). Оцениваем цвет фона B вокруг (нормированная свёртка по пикселям фона)
# и вычитаем его: F = (C - (1-a) B) / a. Альфу слегка поджимаем, чтобы не оставалось кромки.
soft = ndi.gaussian_filter(fg.astype(np.float32), 1.2)
w = ndi.gaussian_filter(bg.astype(np.float32), 10)
B = np.dstack([ndi.gaussian_filter(a[..., c] * bg, 10) / np.maximum(w, 1e-4) for c in range(3)])
al = np.clip(soft, 0.02, 1)[..., None]
F = np.clip((a - (1 - al) * B) / al, 0, 1)
edge_band = (soft < 0.98)[..., None]
rgb = np.where(edge_band, F, a)
# пиксели с малой альфой берут цвет ближайшего «твёрдого» пикселя (без серых примесей)
solid = soft > 0.97
idx = ndi.distance_transform_edt(~solid, return_distances=False, return_indices=True)
nearest = rgb[idx[0], idx[1]]
rgb = np.where((soft < 0.6)[..., None], nearest, rgb)
alpha = np.clip((soft - 0.45) / 0.4, 0, 1)
out = np.dstack([(rgb * 255).astype(np.uint8), (alpha * 255).astype(np.uint8)])
Image.fromarray(out, "RGBA").save(dst)
