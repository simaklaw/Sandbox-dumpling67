#!/usr/bin/env python3
"""Звуки декабрьской доработки: вход в комнату, музыка заставки, «Смешинки», кормление мишки в «Кастрюле чудес»,
пересыпание крупы в «Сыпучестях».

  * room_enter       — вход в комнату: тёплый подъём маримбы до-ми-соль-до и колокольчик (0,7 с). Выход из комнаты
                       по-прежнему fx_zone_transition (подъём), поэтому вход и выход различаются на слух.
  * intro_music      — 12,5 с колыбельной мелодии для заставки (до — ля-минор — фа — соль — до): маримба,
                       мягкий «пэд», бас и колокольчик на доли. Замкнута без щелчка (хвост реверберации сложен в начало),
                       играется петлёй, пока заставка не закончится.
  * intro_land, intro_spark — удар логотипа об землю и искорка по касанию неба.
  * sm3_boop, sm3_pet1..3, sm3_skin — «Смешинка»: «буп» по носу, тихие «мур-мур» поглаживания, смена цвета.
  * kc_munch1, kc_munch2 — жевание мишки: было шумовое «чавканье»; теперь тёплые «ням» из двух мягких маримбовых
                       капелек (без шума).
  * grain_pour_loop, grain_scoop_loop — сыплющаяся крупа: мягкое «шшш» (шум в узкой полосе, живая дрожь громкости, бесшовная петля). Ни колокольчика, ни тональных щелчков.

Правила как у generate_polish_sounds.py: мягкая атака, пик ≤0,66, без клиппинга.
Запуск:  python3 generate_scene_sounds.py       (нужны numpy, scipy, ffmpeg)
"""
import os
import sys

import numpy as np

import generate_busyboard_sounds as g
from generate_busyboard_sounds import SR, glass, mallet, mtof, noise, place, reverb, tt
from generate_polish_sounds import drop, pluck


def finish(x, peak=0.62, fade_ms=14.0, fade_in_ms=3.0):
    return g.finish(x, peak, fade_ms, fade_in_ms)


# ───────────────────────── вход в комнату ─────────────────────────

def s_room_enter():
    buf = np.zeros(int(0.8 * SR))
    place(buf, drop(220, 330, 0.25, 0.12, 9, 0.3), 0.0, 0.35)  # тёплый «выдох» снизу
    for at, m, gain in ((0.00, 72, 0.95), (0.08, 76, 0.9), (0.16, 79, 0.9), (0.25, 84, 1.0)):
        place(buf, pluck(m, 0.42, 6.5, gain, 0.08), at, 1.0)
    place(buf, glass(mtof(91), 0.5, 5.0), 0.30, 0.22)
    place(buf, glass(mtof(96), 0.4, 7.0), 0.36, 0.12)
    return finish(reverb(buf, 0.16), 0.62, 60.0, 4.0)


# ───────────────────────── музыка заставки ─────────────────────────

def pad(midis, sec, gain=0.16):
    """Мягкий «пэд»: тёплые тона с медленной атакой и вялым вибрато, без голых синусоид (две гармоники)."""
    t = tt(sec)
    out = np.zeros_like(t)
    for k, m in enumerate(midis):
        f = mtof(m) * (1.0 + 0.0015 * np.sin(2 * np.pi * (0.4 + 0.07 * k) * t))
        ph = 2 * np.pi * np.cumsum(f) / SR
        out += np.sin(ph) + 0.25 * np.sin(2 * ph) + 0.08 * np.sin(3 * ph)
    env = np.minimum(1.0, t / 0.35) * np.minimum(1.0, (sec - t) / 0.45)
    return out * env * gain / len(midis)


def s_intro_music():
    beat = 0.625  # 96 уд/мин
    eighth = beat / 2
    bars = 5
    sec = bars * 4 * beat
    buf = np.zeros(int(sec * SR))
    chords = [(60, 64, 67), (57, 60, 64), (57, 60, 65), (59, 62, 67), (60, 64, 67)]
    bass = [48, 45, 41, 43, 48]
    mel = [
        [76, 79, 84, 79, 76, 79, 72, 76],
        [81, 76, 72, 76, 81, 84, 81, 76],
        [77, 81, 84, 81, 77, 72, 77, 81],
        [79, 83, 86, 83, 79, 74, 79, 83],
        [84, 79, 76, 79, 72, 0, 0, 0],
    ]
    for b in range(bars):
        t0 = b * 4 * beat
        place(buf, pad(chords[b], 4 * beat + 0.2), t0, 1.0)
        place(buf, pluck(bass[b], 0.9, 4.0, 0.85, 0.0), t0, 1.0)
        place(buf, pluck(bass[b] + 7, 0.6, 5.0, 0.5, 0.0), t0 + 2 * beat, 1.0)
        for i, m in enumerate(mel[b]):
            if m:
                place(buf, pluck(m, 0.5 if m < 84 else 0.7, 6.0, 0.8 if i % 2 == 0 else 0.62, 0.10), t0 + i * eighth, 1.0)
        place(buf, glass(mtof(chords[b][2] + 24), 0.9, 3.8), t0 + 3 * beat, 0.16)  # искорка на последней доле
    # последняя нота тянется: тоника с колокольчиком
    place(buf, glass(mtof(96), 1.6, 2.4), (bars - 1) * 4 * beat + 2.5 * beat, 0.22)
    wet = reverb(buf, 0.18)
    # замыкаем петлю: хвост реверберации, вышедший за конец, ложится на начало
    out = wet.copy()
    n = len(buf)
    if len(wet) > n:
        tail = wet[n:]
        out = wet[:n].copy()
        out[: len(tail)] += tail
    x = np.asarray(out, dtype=np.float64)
    x = x - np.mean(x)
    return x / np.max(np.abs(x)) * 0.5  # петля: края не гасим, громкость умеренная (фон)


def s_intro_land():
    buf = np.zeros(int(0.7 * SR))
    place(buf, drop(190, 70, 0.22, 0.09, 12, 0.35), 0.0, 0.9)
    place(buf, pluck(60, 0.5, 6.0, 0.8, 0.1), 0.03, 1.0)
    place(buf, glass(mtof(84), 0.6, 5.0), 0.06, 0.28)
    return finish(reverb(buf, 0.14), 0.62, 60.0, 1.0)


def s_intro_spark():
    buf = np.zeros(int(0.5 * SR))
    place(buf, glass(mtof(91), 0.4, 8.0), 0.0, 0.7)
    place(buf, glass(mtof(96), 0.35, 9.0), 0.07, 0.5)
    place(buf, glass(mtof(100), 0.3, 10.0), 0.13, 0.35)
    return finish(reverb(buf, 0.12), 0.5, 50.0, 2.0)


# ───────────────────────── Смешинка ─────────────────────────

def s_boop():
    buf = np.zeros(int(0.55 * SR))
    place(buf, drop(420, 210, 0.3, 0.12, 10, 0.4), 0.0, 0.7)
    place(buf, pluck(76, 0.35, 8.0, 0.8, 0.12), 0.015, 1.0)
    place(buf, glass(mtof(88), 0.3, 9.0), 0.04, 0.18)
    return finish(reverb(buf, 0.10), 0.62, 40.0, 2.0)


def s_pet(midi):
    """Тихое «мур» поглаживания: мягкая капелька и тёплая нота, без верхов."""
    buf = np.zeros(int(0.32 * SR))
    place(buf, drop(300 + (midi - 72) * 9, 240, 0.2, 0.08, 14, 0.5), 0.0, 0.6)
    place(buf, pluck(midi, 0.25, 11.0, 0.7, 0.0), 0.0, 1.0)
    return finish(g.lowpass(buf, 3800), 0.42, 30.0, 4.0)


def s_skin():
    buf = np.zeros(int(0.7 * SR))
    for at, m in ((0.0, 79), (0.07, 84), (0.14, 88)):
        place(buf, pluck(m, 0.4, 7.0, 0.85, 0.1), at, 1.0)
    place(buf, glass(mtof(96), 0.5, 6.0), 0.18, 0.2)
    return finish(reverb(buf, 0.14), 0.58, 50.0, 3.0)


# ───────────────────────── кормление мишки ─────────────────────────

def s_munch(root, up):
    """«Ням»: две мягкие капельки вниз и деревянная нота — тёплый довольный звук, без шума."""
    buf = np.zeros(int(0.34 * SR))
    place(buf, drop(root * 1.5, root * 0.9, 0.16, 0.08, 14, 0.45), 0.0, 0.8)
    place(buf, drop(root * 1.7, root * 1.0, 0.14, 0.07, 16, 0.45), 0.09, 0.6)
    place(buf, pluck(up, 0.25, 10.0, 0.55, 0.0), 0.05, 1.0)
    return finish(g.lowpass(buf, 3200), 0.58, 40.0, 4.0)


# ───────────────────────── крупа: бесшовные петли ─────────────────────────

def grain_loop(sec, lo, hi, gain, seed, flutter=(3, 5, 8)):
    """Крупа сыплется: мягкое «шшш» — шум, отфильтрованный в спектре (lo..hi Гц, плавные края), с живой дрожью
    громкости. Шум строится в частотной области, поэтому он периодичен и петля бесшовная. Тональных щелчков нет."""
    rng = np.random.default_rng(seed)
    n = int(sec * SR)
    spec = rng.normal(size=n // 2 + 1) + 1j * rng.normal(size=n // 2 + 1)
    f = np.fft.rfftfreq(n, 1.0 / SR)
    shape = 1.0 / (1.0 + (lo / np.maximum(f, 1.0)) ** 4) / (1.0 + (f / hi) ** 4)
    shape *= 1.0 / np.sqrt(1.0 + f / 900.0)          # чуть теплее: к верху спадает
    x = np.fft.irfft(spec * shape, n)
    t = np.arange(n) / SR
    mod = 1.0
    for k, c in enumerate(flutter):                    # целое число периодов за петлю => шов не слышен
        mod = mod + 0.18 * np.sin(2 * np.pi * c / sec * t + rng.uniform(0, 6.28)) / (1 + 0.4 * k)
    x = x * mod
    x -= np.mean(x)
    return x / np.max(np.abs(x)) * gain


def jobs():
    j = {
        "room_enter": s_room_enter,
        "intro_music": s_intro_music,
        "intro_land": s_intro_land,
        "intro_spark": s_intro_spark,
        "sm3_boop": s_boop,
        "sm3_skin": s_skin,
        "kc_munch1": lambda: s_munch(260, 67),
        "kc_munch2": lambda: s_munch(300, 72),
        "grain_pour_loop": lambda: grain_loop(2.0, 700, 2600, 0.34, 21),
        "grain_scoop_loop": lambda: grain_loop(1.6, 350, 1500, 0.34, 33, (2, 4, 7)),
    }
    for i, m in enumerate((79, 83, 86)):
        j[f"sm3_pet{i + 1}"] = (lambda m=m: s_pet(m))
    return j


def main():
    total = 0
    for name, fn in jobs().items():
        x = fn()
        out = g.encode(x, name)
        total += os.path.getsize(out)
        print(f"{name:18s} {len(x) / SR:5.2f} c  peak {np.max(np.abs(x)):.2f}  {os.path.getsize(out) / 1024:5.1f} КБ")
    print(f"{total / 1024:.0f} КБ -> {g.OUT_DIR}")


if __name__ == "__main__":
    sys.exit(main())
