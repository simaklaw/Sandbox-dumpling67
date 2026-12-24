#!/usr/bin/env python3
"""Звуки «Дождика» (rain_*) и «Сыпучестей» (grain_*).

Вода и крупа — модель из множества маленьких событий (капля = пузырёк с растущей высотой, зерно = короткий
резонансный удар), без сплошного белого шума; мелодичные награды — инструменты FluidR3_GM
(см. generate_sf2_sounds.py). Запуск: python3 generate_rain_grain_sounds.py [каталог_вывода]
"""
import os
import subprocess
import sys
import tempfile

import numpy as np
from scipy.signal import butter, sosfilt

from generate_sf2_sounds import BELLS, CELESTA, GLOCK, HARP, KALIMBA, MARIMBA, MUSICBOX, VIBES, render

SR = 44100
ROOT = os.path.dirname(os.path.abspath(__file__))
RAW = sys.argv[1] if len(sys.argv) > 1 else os.path.join(ROOT, "app/src/main/res/raw")


def band(x, lo, hi, order=2):
    return sosfilt(butter(order, [lo, hi], "bandpass", fs=SR, output="sos"), x)


def low(x, hz, order=2):
    return sosfilt(butter(order, hz, "lowpass", fs=SR, output="sos"), x)


def t_(sec):
    return np.arange(int(sec * SR)) / SR


def bubble(f0, dur, rise=0.6, attack=0.002):
    """Голос капли: синус, высота растёт, быстрое затухание."""
    t = t_(dur)
    f = f0 * (1.0 + rise * t / dur)
    env = np.minimum(t / attack, 1.0) * np.exp(-t / (dur * 0.28))
    return np.sin(2 * np.pi * np.cumsum(f) / SR) * env


def grain(rng, f, decay, noise=0.5):
    """Одно зерно: удар — резонанс на частоте f плюс щепотка отфильтрованного шума."""
    t = t_(decay * 5)
    env = np.exp(-t / decay) * np.minimum(t / 0.0006, 1.0)
    tone = np.sin(2 * np.pi * f * t + rng.uniform(0, 6.3))
    nz = band(rng.standard_normal(len(t) + 64), f * 0.6, min(f * 1.7, 18000))[:len(t)]
    return (tone * (1 - noise) + nz * noise * 1.6) * env


def put(buf, x, at, gain=1.0, wrap=False):
    i = int(at * SR)
    if wrap:
        idx = (i + np.arange(len(x))) % len(buf)
        np.add.at(buf, idx, x * gain)
    else:
        n = min(len(x), len(buf) - i)
        if n > 0:
            buf[i:i + n] += x[:n] * gain


def save(name, x, rms_db=-20.0, peak=0.62, loop=False):
    x = x - x.mean()
    if not loop:
        n = min(int(0.012 * SR), len(x))
        x[-n:] *= np.linspace(1, 0, n)
    # уровень: громкость по активной части, потом ограничение пиков мягким насыщением
    a = x[np.abs(x) > np.abs(x).max() * 0.02]
    x = x * (10 ** (rms_db / 20) / (np.sqrt(np.mean(a ** 2)) + 1e-12))
    knee = peak * 0.7
    over = np.abs(x) > knee
    x[over] = np.sign(x[over]) * (knee + (peak - knee) * np.tanh((np.abs(x[over]) - knee) / (peak - knee)))
    with tempfile.TemporaryDirectory() as tmp:
        f = os.path.join(tmp, "a.f32")
        x.astype(np.float32).tofile(f)
        subprocess.run(["ffmpeg", "-v", "error", "-y", "-f", "f32le", "-ar", str(SR), "-ac", "1", "-i", f,
                        "-c:a", "libvorbis", "-q:a", "5", os.path.join(RAW, name + ".ogg")], check=True)


def music(name, notes, tail=0.5, max_len=None, rms_db=-19.0):
    x = render(notes, tail=tail)
    idx = np.flatnonzero(np.abs(x) > np.abs(x).max() * 0.01)
    x = x[max(0, idx[0] - 90):]
    if max_len:
        x = x[:int(max_len * SR)]
        n = int(0.15 * SR)
        x[-n:] *= np.linspace(1, 0, n)
    save(name, x, rms_db=rms_db)


# ───────────── дождь ─────────────

def rain_loop(rng, sec=7.0):
    n = int(sec * SR)
    buf = np.zeros(n)
    # дальний шелест листвы: тихий тёмный шум (петля сшита кольцевой сверткой)
    bed = np.fft.irfft(np.fft.rfft(rng.standard_normal(n)) *
                       np.exp(-((np.log2(np.fft.rfftfreq(n, 1 / SR) + 1) - np.log2(900)) ** 2) / 2.2), n)
    buf += bed / np.abs(bed).std() * 0.035
    # частые мелкие капли по листьям
    for _ in range(int(230 * sec)):
        put(buf, grain(rng, rng.uniform(1400, 5200), rng.uniform(0.002, 0.006), 0.75),
            rng.uniform(0, sec), rng.uniform(0.02, 0.09) ** 1.0, wrap=True)
    # отдельные звонкие капли в лужи
    for _ in range(int(11 * sec)):
        put(buf, bubble(rng.uniform(550, 1500), rng.uniform(0.04, 0.09), rng.uniform(0.3, 0.9)),
            rng.uniform(0, sec), rng.uniform(0.05, 0.16), wrap=True)
    return buf


def drop(rng, f):
    buf = np.zeros(int(0.22 * SR))
    put(buf, grain(rng, 3200, 0.003, 0.8), 0.0, 0.25)
    put(buf, bubble(f, 0.14, 0.9), 0.006, 0.9)
    put(buf, bubble(f * 2.01, 0.07, 0.7), 0.012, 0.18)
    return buf


def splash(rng):
    buf = np.zeros(int(0.45 * SR))
    t = t_(0.22)
    nz = band(rng.standard_normal(len(t)), 600, 4200) * np.minimum(t / 0.012, 1) * np.exp(-t / 0.05)
    put(buf, nz, 0.0, 0.5)
    for k in range(9):
        put(buf, bubble(rng.uniform(500, 1600), rng.uniform(0.04, 0.09), 0.8), 0.02 + k * 0.022 + rng.uniform(0, 0.01),
            0.35 * (1 - k / 12))
    return buf


def pat(rng):
    buf = np.zeros(int(0.12 * SR))
    put(buf, low(grain(rng, 700, 0.012, 0.8), 1800), 0.0, 1.0)
    put(buf, bubble(900, 0.05, 0.4), 0.004, 0.25)
    return buf


# ───────────── крупа ─────────────

#            частоты удара      затухание          шум  зёрен/с  басовый стук
MATERIALS = {
    "sand": ((2500, 6500), (0.0015, 0.004), 0.95, 1500, 0.0),
    "rice": ((2200, 4800), (0.002, 0.006), 0.6, 420, 0.0),
    "buck": ((1300, 3000), (0.003, 0.008), 0.55, 330, 0.02),
    "peas": ((500, 1100), (0.008, 0.022), 0.25, 80, 0.12),
    "lent": ((1500, 2700), (0.003, 0.009), 0.4, 260, 0.03),
}


def pour_loop(rng, key, sec=3.0):
    (flo, fhi), (dlo, dhi), noise, rate, thump = MATERIALS[key]
    buf = np.zeros(int(sec * SR))
    for _ in range(int(rate * sec)):
        put(buf, grain(rng, rng.uniform(flo, fhi), rng.uniform(dlo, dhi), noise),
            rng.uniform(0, sec), rng.uniform(0.25, 1.0) ** 2, wrap=True)
    for _ in range(int(sec * 14 * (thump > 0))):
        put(buf, grain(rng, rng.uniform(180, 320), 0.012, 0.3), rng.uniform(0, sec), thump * 6, wrap=True)
    return buf


def rustle(rng, key, dur, count, hump=True):
    """Горсть крупы: пересыпали, ткнули в горку, перевернули банку."""
    (flo, fhi), (dlo, dhi), noise, _, _ = MATERIALS[key]
    buf = np.zeros(int((dur + 0.1) * SR))
    for _ in range(count):
        at = rng.beta(2, 3) * dur if hump else rng.uniform(0, dur)
        put(buf, grain(rng, rng.uniform(flo, fhi), rng.uniform(dlo, dhi), noise), at, rng.uniform(0.2, 1.0) ** 2)
    return buf


def tap(freqs, decays, gains, dur=0.35):
    t = t_(dur)
    x = sum(g * np.sin(2 * np.pi * f * t) * np.exp(-t / d) for f, d, g in zip(freqs, decays, gains))
    return x * np.minimum(t / 0.001, 1.0)


def notes(prog, seq, step=0.09, dur=0.3, vel=88, start=0.0):
    return [(start + i * step, dur, prog, n, vel) for i, n in enumerate(seq)]


def main():
    rng = np.random.default_rng(1224)
    save("rain_loop", rain_loop(rng), rms_db=-22.0, loop=True)
    for i, f in enumerate((784, 880, 1047, 1175)):
        save(f"rain_drop{i + 1}", drop(rng, f), rms_db=-19.0)
    save("rain_splash", splash(rng), rms_db=-21.0)
    save("rain_pat", pat(rng), rms_db=-22.0)
    music("rain_rainbow", notes(CELESTA, (72, 76, 79, 84, 88), 0.11, 0.6) + notes(HARP, (60, 67, 72), 0.11, 1.0, 66),
          tail=0.8, max_len=1.6)
    music("rain_butterfly", notes(HARP, (79, 83, 86, 91), 0.06, 0.25, 72), tail=0.3, max_len=0.6)
    music("rain_sun", notes(VIBES, (64, 71, 76), 0.12, 0.6, 78), tail=0.4, max_len=1.0)
    music("rain_night", notes(MUSICBOX, (79, 76, 72, 67), 0.18, 0.5, 80), tail=0.6, max_len=1.4)

    for key in MATERIALS:
        save(f"grain_pour_{key}", pour_loop(rng, key), rms_db=-21.0, loop=True)
        save(f"grain_poke_{key}", rustle(rng, key, 0.2, 14 if key == "peas" else 90), rms_db=-20.0)
    save("grain_spill", rustle(rng, "rice", 0.7, 260), rms_db=-21.0)
    lift = tap((1180, 2710, 4300), (0.11, 0.05, 0.02), (1, 0.35, 0.12))
    save("grain_lift", lift, rms_db=-20.0)
    lower = tap((190, 420, 980), (0.05, 0.03, 0.015), (1, 0.5, 0.2), 0.2)
    save("grain_lower", lower, rms_db=-19.0)
    music("grain_done", notes(MARIMBA, (72, 76, 79, 84), 0.1, 0.35, 96), tail=0.5, max_len=1.0)
    music("grain_gold", notes(GLOCK, (79, 84, 88, 91, 96), 0.08, 0.3, 82) + notes(MARIMBA, (67, 72), 0.16, 0.5, 80),
          tail=0.6, max_len=1.3)
    music("grain_star", notes(KALIMBA, (76, 83), 0.09, 0.3, 90), tail=0.3, max_len=0.6)
    music("grain_treasure", notes(BELLS, (84, 88, 91), 0.09, 0.4, 62) + notes(CELESTA, (96,), 0.1, 0.4, 70, 0.28),
          tail=0.5, max_len=1.1)
    music("grain_rainbow", notes(CELESTA, (72, 74, 76, 79, 81, 84), 0.07, 0.3, 84), tail=0.4, max_len=0.9)
    music("grain_night", notes(MUSICBOX, (76, 72, 67), 0.14, 0.4, 80), tail=0.4, max_len=0.9)
    music("grain_day", notes(MUSICBOX, (67, 72, 76), 0.11, 0.4, 80), tail=0.4, max_len=0.8)
    music("grain_flutter", notes(HARP, (88, 91, 93, 96), 0.045, 0.15, 64), tail=0.2, max_len=0.45)
    music("grain_firefly", notes(GLOCK, (96,), 0.1, 0.2, 55), tail=0.3, max_len=0.4)
    music("grain_sun", notes(KALIMBA, (79,), 0.1, 0.3, 92), tail=0.2, max_len=0.4)
    music("grain_moon", notes(KALIMBA, (67,), 0.1, 0.4, 92), tail=0.2, max_len=0.5)
    music("grain_cloud", notes(VIBES, (60, 64), 0.07, 0.3, 70), tail=0.2, max_len=0.5)
    music("grain_switch", notes(MARIMBA, (72, 79), 0.06, 0.2, 90), tail=0.2, max_len=0.35)


if __name__ == "__main__":
    main()
