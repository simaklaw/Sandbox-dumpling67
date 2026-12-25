#!/usr/bin/env python3
"""Весь звук «Автомойки игрушек» (cw4_*).

Музыка и мелодичные сигналы — записанные инструменты FluidR3_GM (MIT, Frank Wen) через fluidsynth,
вода, щётка, фен и пузыри — собственный синтез (фильтрованный шум и капли), петли без шва.

Запуск: apt-get install fluidsynth fluid-soundfont-gm && python3 generate_carwash_sounds.py
"""
import sys

import numpy as np

from generate_sf2_sounds import (
    BELLS, CELESTA, CLARINET, DRUMS, GLOCK, KALIMBA, MARIMBA, PIZZ, SR, TUBA, VIBES, WHISTLE, XYLO,
    encode, finish, render, seq,
)

BASS, BANJO, UKULELE, BRASS = 32, 105, 24, 61
KICK, SNARE, HAT, TAMB, COWBELL, WOODHI, CRASH = 36, 38, 42, 54, 56, 76, 49
rng = np.random.default_rng(26)


def level(x, rms_db, peak=0.68):
    return x * min(peak / np.abs(x).max(), 10 ** (rms_db / 20) / np.sqrt(np.mean(x ** 2)))


def band_noise(n, center, width_oct):
    """Периодичный (для петли) шум в полосе вокруг center."""
    spec = np.fft.rfft(rng.standard_normal(n))
    f = np.maximum(np.fft.rfftfreq(n, 1 / SR), 1)
    x = np.fft.irfft(spec * np.exp(-0.5 * (np.log2(f / center) / width_oct) ** 2), n)
    return x / np.abs(x).max()


def bubble(f0, dur, up=1.6):
    n = int(dur * SR)
    t = np.arange(n) / SR
    phase = 2 * np.pi * f0 * (t + (up - 1) * t ** 2 / (2 * dur))
    return np.sin(phase) * np.sin(np.pi * np.arange(n) / n) ** 2


def sprinkle(x, count, lo, hi, amp, dur=(0.02, 0.05), wrap=True):
    n = len(x)
    for _ in range(count):
        b = bubble(rng.uniform(lo, hi), rng.uniform(*dur)) * rng.uniform(*amp)
        start = rng.integers(0, n if wrap else n - len(b))
        np.add.at(x, (start + np.arange(len(b))) % n, b)
    return x


# ---------------- инструменты мойки ----------------
def brush_loop():
    """Щётка: четыре мягких мазка «шух-шух» в секунду и лопающаяся пена."""
    n = int(1.5 * SR)
    t = np.arange(n) / SR
    strokes = np.abs(np.sin(np.pi * t * 4)) ** 1.5  # 6 мазков на петлю
    back = 0.75 + 0.25 * np.sign(np.sin(np.pi * t * 4))
    x = band_noise(n, 1500, 0.8) * strokes * back + 0.35 * band_noise(n, 420, 0.7) * strokes
    return level(sprinkle(x, 22, 700, 1700, (0.08, 0.22)), -21)


def shower_loop():
    """Душ: ровный дождик струек и капли по кузову."""
    n = 2 * SR
    t = np.arange(n) / SR
    x = 0.55 * band_noise(n, 3000, 0.9) + 0.3 * band_noise(n, 900, 0.8)
    x *= 1 + 0.08 * np.sin(2 * np.pi * 4 * t) + 0.05 * np.sin(2 * np.pi * 11 * t)
    return level(sprinkle(x, 90, 900, 2400, (0.1, 0.35), (0.012, 0.03)), -22)


def dryer_loop():
    """Фен: тёплый гул моторчика и поток воздуха."""
    n = 2 * SR
    t = np.arange(n) / SR
    hum = sum(a * np.sin(2 * np.pi * f * t) for f, a in ((110, 0.3), (220, 0.22), (330, 0.1), (440, 0.05)))
    x = hum + 0.8 * band_noise(n, 700, 1.0) + 0.25 * band_noise(n, 2200, 0.7)
    return level(x * (1 + 0.04 * np.sin(2 * np.pi * 6 * t)), -22)


def foam():
    x = np.zeros(int(0.55 * SR))
    for i, f in enumerate((420, 520, 640, 780, 930)):
        b = bubble(f, 0.075) * (0.9 - 0.08 * i)
        a = int((0.03 + 0.085 * i) * SR)
        x[a:a + len(b)] += b
    return finish(x, rms_db=-19.0)


def scrub():
    """«Скрип-скрип» чистого бока."""
    x = np.zeros(int(0.42 * SR))
    for a, f in ((0.0, 880), (0.2, 1040)):
        n = int(0.15 * SR)
        t = np.arange(n) / SR
        inst = f * (1 + 0.35 * t / 0.15 + 0.03 * np.sin(2 * np.pi * 38 * t))
        ph = 2 * np.pi * np.cumsum(inst) / SR
        s = (np.sin(ph) + 0.25 * np.sin(2 * ph)) * np.sin(np.pi * np.arange(n) / n) ** 1.5
        x[int(a * SR):int(a * SR) + n] += s
    return finish(x, rms_db=-21.0)


def horn():
    """Добрый игрушечный клаксон «би-бип»: два тона в терцию."""
    x = np.zeros(int(0.52 * SR))
    for a, d in ((0.0, 0.14), (0.2, 0.28)):
        n = int(d * SR)
        t = np.arange(n) / SR
        s = sum(np.sin(2 * np.pi * f * k * t) / k ** 1.7 for f in (392.0, 494.0) for k in range(1, 6))
        env = np.minimum(1, np.minimum(t / 0.015, (d - t) / 0.04))
        x[int(a * SR):int(a * SR) + n] += s * env
    return finish(x, rms_db=-18.0)


def tunes():
    """Короткие сигналы инструментами: имя -> (ноты, длина с)."""
    return {
        # игрушка подъезжает: весёлое «тук-тук-тук» мотора и звоночек
        "cw4_arrive": (seq(TUBA, [43, 47, 50, 55], 0.11, 0.09, 96) + seq(XYLO, [67, 71, 74], 0.11, 0.1, 70)
                       + [(0.48, 0.45, GLOCK, 91, 80)], 1.0),
        # «ой, я грязная»: два грустных, но милых звука
        "cw4_sad": ([(0.0, 0.28, CLARINET, 67, 78), (0.3, 0.55, CLARINET, 63, 70)], 0.9),
        "cw4_pick": (seq(MARIMBA, [72, 79], 0.06, 0.15, 88), 0.3),
        "cw4_sparkle": (seq(CELESTA, [84, 88, 91, 96], 0.07, 0.35, 76) + [(0.21, 0.4, GLOCK, 96, 48)], 0.8),
        "cw4_reward": (seq(MARIMBA, [72, 76, 79], 0.13, 0.2, 96) + seq(GLOCK, [84, 88, 91], 0.13, 0.3, 62)
                       + [(0.42, 0.8, p, n, v) for p, n, v in ((BRASS, 72, 66), (BRASS, 76, 62), (BRASS, 79, 62),
                                                               (GLOCK, 96, 70), (TUBA, 48, 80))]
                       + [(0.42, 0.5, DRUMS, CRASH, 50)], 1.7),
    }


# ---------------- музыка танца ----------------
def song(bpm, chords, melody, lead, comp, extra=(), shuffle=0.5, bars=6):
    """chords: (бас, ноты) на такт; melody: такт из 8 восьмых (0 — пауза). shuffle > 0.5 даёт свинг."""
    beat = 60.0 / bpm
    notes = []
    for i in range(bars):
        t = i * 4 * beat
        bass, triad = chords[i]
        last = i == bars - 1
        for k in range(4):
            notes.append((t + k * beat, beat * 0.55, BASS, bass if k % 2 == 0 else bass + 7, 92))
            notes += [(t + (k + shuffle) * beat, beat * 0.3, comp, n, 56) for n in triad]
            notes.append((t + k * beat, 0.1, DRUMS, KICK if k % 2 == 0 else SNARE, 88 if k % 2 == 0 else 62))
            notes.append((t + (k + shuffle) * beat, 0.05, DRUMS, HAT, 48))
        for j, n in enumerate(melody[i]):
            if not n:
                continue
            at = (j // 2 + (shuffle if j % 2 else 0)) * beat
            notes.append((t + at, beat * (1.6 if last else 0.45), lead, n, 100))
            notes.append((t + at, beat * 0.3, GLOCK, n + 12, 38))
        for at, prog, n, v, d in extra:
            notes.append((t + at * beat, d * beat, prog, n, v))
    notes.append((0.0, 0.6, DRUMS, CRASH, 54))
    notes.append(((bars - 1) * 4 * beat, 0.8, DRUMS, CRASH, 62))
    x = render(notes, tail=0.5)[: int((bars * 4 * beat + 0.5) * SR)]
    fade = int(0.35 * SR)
    x[-fade:] *= np.linspace(1, 0, fade) ** 2
    return level(x, -18)


def dances():
    C, F, G, Am = (48, (60, 64, 67)), (53, (60, 65, 69)), (43, (59, 62, 67)), (45, (60, 64, 69))
    D, A, Bm, Gd = (50, (62, 66, 69)), (45, (61, 64, 69)), (47, (62, 66, 71)), (43, (62, 67, 71))
    G2, C2, D2, Em = (43, (59, 62, 67)), (48, (60, 64, 67)), (50, (62, 66, 69)), (52, (59, 64, 67))
    return {
        "cw4_dance_car": song(130, [C, F, G, C, F, C], [
            [72, 0, 76, 79, 76, 0, 72, 0], [77, 0, 81, 84, 81, 0, 77, 0], [79, 77, 74, 71, 74, 0, 79, 0],
            [76, 79, 84, 0, 79, 0, 76, 0], [77, 81, 84, 81, 86, 0, 84, 81], [84, 0, 79, 0, 84, 0, 0, 0]],
            MARIMBA, PIZZ, extra=[(3.5, DRUMS, TAMB, 60, 0.2)]),
        "cw4_dance_bus": song(120, [G2, C2, G2, D2, C2, G2], [
            [74, 0, 71, 74, 79, 0, 74, 0], [76, 0, 72, 76, 79, 0, 76, 0], [74, 76, 74, 71, 67, 0, 71, 0],
            [74, 0, 78, 0, 81, 79, 78, 0], [76, 79, 84, 79, 76, 0, 72, 0], [79, 0, 74, 0, 79, 0, 0, 0]],
            WHISTLE, UKULELE, extra=[(1.0, DRUMS, TAMB, 56, 0.2), (3.0, DRUMS, TAMB, 56, 0.2)], shuffle=0.64),
        "cw4_dance_train": song(126, [D, Gd, D, A, Bm, D], [
            [74, 74, 78, 0, 81, 0, 78, 0], [79, 79, 83, 0, 86, 0, 83, 0], [81, 78, 74, 78, 81, 0, 86, 0],
            [85, 0, 81, 0, 76, 78, 79, 81], [83, 0, 81, 78, 74, 0, 78, 0], [86, 0, 81, 0, 86, 0, 0, 0]],
            XYLO, BANJO, extra=[(0.0, DRUMS, WOODHI, 58, 0.2), (2.0, DRUMS, COWBELL, 40, 0.2)]),
    }


def main():
    only = sys.argv[1:]
    want = lambda name: not only or name in only
    for name, make in (("cw4_brush_loop", brush_loop), ("cw4_shower_loop", shower_loop),
                       ("cw4_dryer_loop", dryer_loop), ("cw4_foam", foam), ("cw4_scrub", scrub), ("cw4_horn", horn)):
        if want(name):
            encode(make(), name)
    for name, (notes, length) in tunes().items():
        if want(name):
            encode(finish(render(notes), max_len=length, fade=min(0.2, length * 0.3)), name)
    for name, x in dances().items():
        if want(name):
            encode(x, name)


if __name__ == "__main__":
    main()
