#!/usr/bin/env python3
"""Мягкие звуки «предметов» вместо записанных «на диктофон»: fx_it_pck/inv/drp/dst/eqp/drg (118 файлов).

Раньше это были двухсекундные записи инвентаря с шумом комнаты: брали деталь пазла, а звук ещё две секунды
шипел и стучал. Теперь у каждого файла короткий тональный звук без шума, 0,1–0,35 с:
  * fx_it_pck_* — взять предмет: упругий «плюп» вверх + едва слышный деревянный «тик» (дальше звук не тянется);
  * fx_it_inv_* — получить предмет: две ноты пентатоники вверх, «тинь-линь»;
  * fx_it_drp_* — положить/уронить: глухой деревянный «ток» с «буп» корпуса;
  * fx_it_dst_* — лопнуть/разбить: пузырьковый «пуф» вниз и колокольчик;
  * fx_it_eqp_* — надеть/достать: «тик-тинь» из двух нот;
  * fx_it_drg_* — тянуть: тихий мягкий «пип».
Имена и количество файлов прежние, код менять не нужно. Тембры в каждой семье чуть разные, высоты — в одной
пентатонике, чтобы подряд идущие звуки не спорили. Запуск: python3 generate_item_sounds.py (numpy, scipy, ffmpeg).
"""
import os
import sys

import numpy as np

import generate_busyboard_sounds as g
from generate_busyboard_sounds import SR, glass, mallet, mtof, place, tt
from generate_polish_sounds import drop, pluck

PENTA = [60, 62, 64, 67, 69, 72, 74, 76]  # до-мажорная пентатоника, два регистра


def finish(x, peak=0.64, fade_ms=10.0, fade_in_ms=2.0):
    return g.finish(x, peak, fade_ms, fade_in_ms)


def s_pick(i):
    f0 = mtof(PENTA[i % 8]) * 0.5
    glide = 0.045 + 0.01 * (i % 3)
    buf = np.zeros(int(0.17 * SR))
    place(buf, drop(f0, f0 * 1.6, 0.14, glide, 22.0 + 2 * (i % 4), harm2=0.25), 0.0, 1.0)
    place(buf, mallet(mtof(PENTA[i % 8] + 12), 0.06, 40.0), 0.0, 0.18)
    return finish(buf)


def s_inv(i):
    a = PENTA[i % 6]
    b = PENTA[(i % 6) + 2]
    buf = np.zeros(int(0.42 * SR))
    place(buf, pluck(a, 0.25, 12.0, 1.0, 0.1), 0.0, 0.85)
    place(buf, pluck(b, 0.3, 10.0, 1.0, 0.18), 0.075 + 0.01 * (i % 3), 1.0)
    return finish(buf)


def s_drop(i):
    base = mtof(52 + (i % 6) * 2)  # низкий «ток»
    buf = np.zeros(int(0.24 * SR))
    place(buf, mallet(base * 2.0, 0.2, 26.0 + (i % 4) * 4, ((1.0, 1.0, 1.0), (2.4, 0.35, 2.4), (5.1, 0.12, 4.0))), 0.0, 1.0)
    place(buf, drop(base * 1.1, base * 0.6, 0.18, 0.06, 28.0, harm2=0.3), 0.0, 0.8)
    return finish(buf, fade_ms=14.0)


def s_destroy(i):
    f0 = 820 + (i % 6) * 70
    buf = np.zeros(int(0.4 * SR))
    place(buf, drop(f0, f0 * 0.38, 0.12, 0.09, 24.0, harm2=0.2), 0.0, 1.0)
    place(buf, glass(mtof(PENTA[(i + 3) % 8] + 12), 0.28, 9.0), 0.035, 0.28)
    return finish(buf, fade_ms=18.0)


def s_equip(i):
    a = PENTA[i % 7]
    buf = np.zeros(int(0.36 * SR))
    place(buf, mallet(mtof(a - 12), 0.08, 40.0), 0.0, 0.55)
    place(buf, pluck(a + 7 if a + 7 <= 84 else a, 0.28, 11.0, 1.0, 0.14), 0.05, 1.0)
    return finish(buf)


def s_drag(i):
    f = mtof(PENTA[i % 8] + 12)
    buf = np.zeros(int(0.13 * SR))
    place(buf, drop(f * 0.9, f, 0.11, 0.05, 30.0, harm2=0.15), 0.0, 1.0)
    return finish(buf, peak=0.5, fade_ms=14.0)


FAMILIES = {"pck": (25, s_pick), "inv": (16, s_inv), "drp": (32, s_drop), "dst": (24, s_destroy),
            "eqp": (21, s_equip), "drg": (21, s_drag)}


def main():
    total = n = 0
    for fam, (count, fn) in FAMILIES.items():
        for k in range(1, count + 1):
            out = g.encode(fn(k - 1), f"fx_it_{fam}_{k}")
            total += os.path.getsize(out)
            n += 1
    print(f"{n} файлов, {total / 1024:.0f} КБ -> {g.OUT_DIR}")


if __name__ == "__main__":
    sys.exit(main())
