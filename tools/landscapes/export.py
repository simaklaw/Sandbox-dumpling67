#!/usr/bin/env python3
"""export.py <pixel_landscape_library.unitypackage> <res/drawable-nodpi>: фоны уровней «Комнаты Зелика».

Берёт из unitypackage (tar.gz) картинки 2000px/P_<n>.png и кладёт 1024×1024 webp под именами zr_bg_<уровень>.webp.
Соответствие уровней и картинок — LEVELS ниже (порядок как в LEVEL_DEFS в AlienRoomScreen.kt). Нужен Pillow.
"""
import io, sys, tarfile
from pathlib import Path
from PIL import Image

LEVELS = [3, 4, 24, 70, 99, 95, 90, 100]  # Лужайка, Кочки, Роща, Плоты, Пещера, Лёд, Звёздный мост, Космопорт

pkg, out = sys.argv[1], Path(sys.argv[2])
want = {f'/2000px_Pixel Landscape Library/P_{n}.png': i for i, n in enumerate(LEVELS)}
with tarfile.open(pkg) as t:
    names, blobs = {}, {}
    for m in t.getmembers():
        parts = m.name.split('/')
        if len(parts) == 2 and parts[1] == 'pathname':
            names[parts[0]] = t.extractfile(m).read().decode().strip()
        elif len(parts) == 2 and parts[1] == 'asset':
            blobs[parts[0]] = m
    for g, p in names.items():
        for suffix, i in want.items():
            if p.endswith(suffix):
                im = Image.open(io.BytesIO(t.extractfile(blobs[g]).read())).convert('RGB').resize((1024, 1024), Image.LANCZOS)
                dst = out / f'zr_bg_{i}.webp'
                im.save(dst, quality=82, method=6)
                print(dst, dst.stat().st_size // 1024, 'КБ')
