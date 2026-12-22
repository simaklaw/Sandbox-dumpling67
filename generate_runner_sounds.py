#!/usr/bin/env python3
"""Звуки «Бешеного Дамплинга» (RunnerSoundEffectsManager): toy_hop, toy_puff, toy_pad, toy_wood, toy_coin, toy_prize.

Раньше этих файлов в res/raw не было, а менеджер играет только готовые OGG без процедурного запасного звука,
поэтому забег шёл почти в тишине. Все шесть — короткие тональные звуки без шума (пик 0,64):
  * toy_hop   — упругий «буп» вверх (прыжок, отскок);
  * toy_puff  — мягкий воздушный «пуф» вниз без шума (воздух, вращение);
  * toy_pad   — глухой мягкий «пад» (приземление, касание);
  * toy_wood  — деревянный «ток» (препятствие, кнопки);
  * toy_coin  — «тинь» на пентатонике (монетка; высота меняется через rate);
  * toy_prize — три ноты вверх (награда, веха).
Запуск: python3 generate_runner_sounds.py (numpy, scipy, ffmpeg).
"""
import sys

import numpy as np

import generate_busyboard_sounds as g
from generate_busyboard_sounds import SR, glass, mallet, mtof, place
from generate_polish_sounds import drop, pluck


def fin(x, peak=0.64, fade_ms=12.0):
    return g.finish(x, peak, fade_ms, 2.0)


def hop():
    buf = np.zeros(int(0.2 * SR))
    place(buf, drop(260.0, 520.0, 0.16, 0.07, 20.0, harm2=0.25), 0.0, 1.0)
    return fin(buf)


def puff():
    buf = np.zeros(int(0.22 * SR))
    place(buf, drop(700.0, 330.0, 0.18, 0.1, 18.0, harm2=0.1), 0.0, 0.8)
    return fin(buf, peak=0.5, fade_ms=40.0)


def pad():
    buf = np.zeros(int(0.22 * SR))
    place(buf, drop(190.0, 105.0, 0.18, 0.06, 24.0, harm2=0.3), 0.0, 1.0)
    return fin(buf, fade_ms=18.0)


def wood():
    buf = np.zeros(int(0.22 * SR))
    place(buf, mallet(mtof(55), 0.2, 28.0, ((1.0, 1.0, 1.0), (2.4, 0.35, 2.4), (5.1, 0.12, 4.0))), 0.0, 1.0)
    return fin(buf, fade_ms=16.0)


def coin():
    buf = np.zeros(int(0.35 * SR))
    place(buf, pluck(84, 0.3, 11.0, 1.0, 0.12), 0.0, 1.0)
    place(buf, glass(mtof(91), 0.2, 12.0), 0.0, 0.2)
    return fin(buf)


def prize():
    buf = np.zeros(int(0.6 * SR))
    for k, n in enumerate((72, 76, 79)):
        place(buf, pluck(n, 0.4, 7.0, 1.0, 0.15), 0.09 * k, 1.0)
    return fin(buf, fade_ms=40.0)


def main():
    for name, fn in (("toy_hop", hop), ("toy_puff", puff), ("toy_pad", pad),
                     ("toy_wood", wood), ("toy_coin", coin), ("toy_prize", prize)):
        print(g.encode(fn(), name))


if __name__ == "__main__":
    sys.exit(main())
