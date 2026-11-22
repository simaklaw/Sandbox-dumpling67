#!/usr/bin/env python3
"""fix_rocket.py <cut/31.png> <out.png>: доводка «Ракетного робота» (комната 50) после cutout.py.

В исходном JPG задняя стенка диорамы полупрозрачная, и сквозь неё видна тёмная шахматка, а рваный край
вывески «съеден» вырезкой. Здесь: (1) в области стенки тёмные пиксели заменяются гладким полем цвета
(маскированное гауссово размытие: яркие детали — звёзды, робот, неон — остаются как были);
(2) контур вывески восстанавливается замыканием маски и закраской цвета (Telea), мелкий мусор убирается.
После этого export.py как обычно. Нужны numpy, scipy, opencv-python, Pillow.
"""
import sys

import cv2
import numpy as np
from PIL import Image
from scipy import ndimage as ndi

im = Image.open(sys.argv[1]).convert("RGBA")
a = np.asarray(im).astype(np.float64)
rgb, al = a[..., :3], a[..., 3]
H, W = al.shape
sx, sy = W / 600, H / 600

# 1. стенка: убрать шахматку
box = (int(125 * sx), int(225 * sy), int(460 * sx), int(430 * sy))
lum = rgb @ np.array([0.299, 0.587, 0.114])
reg = np.zeros((H, W), bool)
reg[box[1]:box[3], box[0]:box[2]] = True
reg &= al > 200
w = ((lum < 92) & reg).astype(float)
sig = 22 * sx
num = np.stack([ndi.gaussian_filter(rgb[..., c] * w, sig) for c in range(3)], -1)
den = ndi.gaussian_filter(w, sig)[..., None]
field = num / np.maximum(den, 1e-3)
s = ndi.gaussian_filter(np.clip((118 - lum) / 26, 0, 1) * reg, 1.0)[..., None]
a[..., :3] = rgb * (1 - s) + field * s
im = np.clip(a, 0, 255).astype(np.uint8)

# 2. вывеска: ровный контур
y0, y1 = int(25 * H / 1024), int(207 * H / 1024)
sub = im[y0:y1].copy()
b = sub[..., 3] > 128
lab, n = ndi.label(b)
sizes = ndi.sum(b, lab, range(1, n + 1))
keep = np.isin(lab, [i + 1 for i, v in enumerate(sizes) if v > 4000])
closed = cv2.morphologyEx(keep.astype(np.uint8), cv2.MORPH_CLOSE, cv2.getStructuringElement(cv2.MORPH_ELLIPSE, (25, 25)))
closed = ndi.binary_fill_holes(closed).astype(np.uint8)
closed = cv2.morphologyEx(closed, cv2.MORPH_OPEN, cv2.getStructuringElement(cv2.MORPH_ELLIPSE, (9, 9)))
mask = ((closed > 0) & ~keep).astype(np.uint8) * 255
sub[..., :3] = cv2.inpaint(np.ascontiguousarray(sub[..., :3]), mask, 7, cv2.INPAINT_TELEA)
alpha = np.clip((ndi.gaussian_filter(closed.astype(float), 1.4) - 0.35) / 0.4, 0, 1)
sub[..., 3] = (alpha * 255).astype(np.uint8)
im[y0:y1] = sub
Image.fromarray(im).save(sys.argv[2])
