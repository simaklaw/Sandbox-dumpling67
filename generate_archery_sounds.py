#!/usr/bin/env python3
"""Звуки комнаты «Лук» без шума и скрипа: arch_draw, arch_release, arch_hit_straw, arch_hit_head, arch_wobble,
arch_giggle, arch_thud. Все короткие (0,13–0,45 с), тональные.
  * arch_draw — тетива натягивается: тихий упругий «вииу» вверх;
  * arch_release — спуск: «твэнг» тетивы с быстрым падением тона;
  * arch_hit_straw — стрела в чучело: глухой «тук»;
  * arch_hit_head — попали в голову: «бонк» и колокольчик;
  * arch_wobble — чучело качается: пружинное «бо-инг»;
  * arch_giggle — чучело хихикает: три быстрые нотки вверх (вместо синтеза в AudioTrack);
  * arch_thud — стрела в землю: короткий «пуф».
Запуск: python3 generate_archery_sounds.py (numpy, scipy, ffmpeg).
"""
import sys

import numpy as np

import generate_busyboard_sounds as g
from generate_busyboard_sounds import SR, glass, mallet, mtof, place
from generate_polish_sounds import drop, pluck


def finish(x, peak=0.64, fade_ms=10.0):
    return g.finish(x, peak, fade_ms, 2.0)


def s_draw():
    buf = np.zeros(int(0.2 * SR))
    place(buf, drop(260, 420, 0.19, 0.17, 9.0, harm2=0.2), 0.0, 0.8)
    return finish(buf, peak=0.5, fade_ms=40.0)


def s_release():
    buf = np.zeros(int(0.34 * SR))
    place(buf, drop(520, 150, 0.3, 0.07, 11.0, harm2=0.35), 0.0, 1.0)
    place(buf, pluck(52, 0.3, 14.0, 1.0, 0.05), 0.0, 0.7)
    return finish(buf, fade_ms=18.0)


def s_hit_straw():
    f = mtof(48)
    buf = np.zeros(int(0.24 * SR))
    place(buf, mallet(f * 2, 0.2, 26.0, ((1.0, 1.0, 1.0), (2.4, 0.3, 2.4))), 0.0, 1.0)
    place(buf, drop(f * 1.3, f * 0.7, 0.2, 0.05, 24.0, harm2=0.3), 0.0, 0.8)
    return finish(buf, fade_ms=16.0)


def s_hit_head():
    buf = np.zeros(int(0.45 * SR))
    place(buf, mallet(mtof(55), 0.2, 24.0, ((1.0, 1.0, 1.0), (2.4, 0.3, 2.4))), 0.0, 0.9)
    place(buf, glass(mtof(84), 0.4, 8.0), 0.03, 0.45)
    place(buf, glass(mtof(88), 0.35, 9.0), 0.09, 0.3)
    return finish(buf, fade_ms=24.0)


def s_wobble():
    buf = np.zeros(int(0.42 * SR))
    place(buf, drop(300, 520, 0.2, 0.08, 7.0, harm2=0.25), 0.0, 0.8)
    place(buf, drop(520, 280, 0.25, 0.16, 8.0, harm2=0.25), 0.1, 0.8)
    return finish(buf, peak=0.55, fade_ms=26.0)


def s_giggle():
    buf = np.zeros(int(0.42 * SR))
    for k, m in enumerate((79, 83, 81, 86)):
        place(buf, pluck(m, 0.14, 22.0, 1.0, 0.1), k * 0.085, 0.8)
    return finish(buf, peak=0.56, fade_ms=26.0)


def s_thud():
    buf = np.zeros(int(0.16 * SR))
    place(buf, drop(170, 80, 0.15, 0.05, 30.0, harm2=0.2), 0.0, 1.0)
    return finish(buf, peak=0.55, fade_ms=14.0)


SOUNDS = {"arch_draw": s_draw, "arch_release": s_release, "arch_hit_straw": s_hit_straw, "arch_hit_head": s_hit_head,
          "arch_wobble": s_wobble, "arch_giggle": s_giggle, "arch_thud": s_thud}


def main():
    for name, fn in SOUNDS.items():
        print(g.encode(fn(), name))


if __name__ == "__main__":
    sys.exit(main())
