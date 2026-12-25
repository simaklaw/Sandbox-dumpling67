#!/usr/bin/env python3
"""Звуки из записанных инструментов (банк FluidR3_GM, лицензия MIT, Frank Wen) вместо синтетических.

Что делает: пельмень в «Смешинках» (sm3_*), конфетти в «Фигурки-окошки» (ss_*), кормление (fd_*),
вход и выход из комнаты (room_enter, room_exit), мелодия меню (menu_music), добавки заставки
(intro_fall, intro_go), пожарный (fz_*). Голоса животных не трогает.

Запуск: apt-get install fluidsynth fluid-soundfont-gm && python3 generate_sf2_sounds.py
Стандарт: моно 44,1 кГц OGG, пик не выше 0,72, без тишины в начале.
"""
import os
import struct
import subprocess
import sys
import tempfile

import numpy as np

SR = 44100
ROOT = os.path.dirname(os.path.abspath(__file__))
RAW = os.path.join(ROOT, "app/src/main/res/raw")
SF2 = os.environ.get("SF2", "/usr/share/sounds/sf2/FluidR3_GM.sf2")

# программы General MIDI
CELESTA, GLOCK, MUSICBOX, VIBES, MARIMBA, XYLO, BELLS = 8, 9, 10, 11, 12, 13, 14
PIZZ, HARP, TIMPANI, TUBA, CLARINET, FLUTE, PANFLUTE, WHISTLE, KALIMBA = 45, 46, 47, 58, 71, 73, 75, 78, 108
WOOD, MELTOM = 115, 117
DRUMS = -1  # канал ударных


def _varlen(n):
    out = [n & 0x7F]
    n >>= 7
    while n:
        out.append((n & 0x7F) | 0x80)
        n >>= 7
    return bytes(reversed(out))


def render(notes, tail=1.0, bend=()):
    """notes: (начало_с, длительность_с, программа, нота, громкость 1..127). bend: (время, программа, -8192..8191)."""
    progs = sorted({p for _, _, p, _, _ in notes})
    chan = {}
    free = [c for c in range(16) if c != 9]
    for p in progs:
        chan[p] = 9 if p == DRUMS else free.pop(0)
    tpq = 960  # при 120 уд/мин: 1920 тиков в секунду
    ev = []
    for p, c in chan.items():
        ev.append((0, 0, bytes([0xB0 | c, 91, 30])))  # немного реверберации
        if p != DRUMS:
            ev.append((0, 0, bytes([0xC0 | c, p])))
    for t, d, p, n, v in notes:
        c = chan[p]
        ev.append((int(t * 1920), 2, bytes([0x90 | c, n, v])))
        ev.append((int((t + d) * 1920), 1, bytes([0x80 | c, n, 0])))
    for t, p, b in bend:
        b += 8192
        ev.append((int(t * 1920), 1, bytes([0xE0 | chan[p], b & 0x7F, b >> 7])))
    ev.sort(key=lambda e: (e[0], e[1]))
    end = max(e[0] for e in ev) + int(tail * 1920)
    data, last = b"", 0
    for tick, _, msg in ev:
        data += _varlen(tick - last) + msg
        last = tick
    data += _varlen(end - last) + b"\xff\x2f\x00"
    mid = b"MThd" + struct.pack(">IHHH", 6, 0, 1, tpq) + b"MTrk" + struct.pack(">I", len(data)) + data
    with tempfile.TemporaryDirectory() as tmp:
        m, w = os.path.join(tmp, "a.mid"), os.path.join(tmp, "a.f32")
        open(m, "wb").write(mid)
        subprocess.run(["fluidsynth", "-ni", "-q", "-g", "0.6", "-C", "0", "-r", str(SR), "-O", "float",
                        "-T", "raw", "-F", w, SF2, m], check=True, stdout=subprocess.DEVNULL)
        x = np.fromfile(w, np.float32).reshape(-1, 2).mean(axis=1)
    return x.astype(np.float64)


def finish(x, max_len=None, peak=0.68, rms_db=-18.0, fade=0.05):
    idx = np.flatnonzero(np.abs(x) > max(np.abs(x).max() * 0.01, 1e-4))
    if len(idx):
        x = x[max(0, idx[0] - 90):idx[-1] + 1]
    if max_len:
        x = x[: int(max_len * SR)]
    x = x.copy()
    a, f = min(64, len(x)), min(int(fade * SR), len(x))
    x[:a] *= np.linspace(0, 1, a)
    x[-f:] *= np.linspace(1, 0, f) ** 2
    pk = np.abs(x).max() or 1.0
    active = x[np.abs(x) > pk * 0.08]
    rms = np.sqrt(np.mean(active ** 2)) if len(active) else pk
    return x * min(peak / pk, 10 ** (rms_db / 20) / rms)


def encode(x, name):
    subprocess.run(["ffmpeg", "-v", "error", "-y", "-f", "f32le", "-ar", str(SR), "-ac", "1", "-i", "-",
                    "-c:a", "libvorbis", "-q:a", "5", os.path.join(RAW, name + ".ogg")],
                   input=x.astype(np.float32).tobytes(), check=True)
    print(f"{name:16s} {len(x) / SR:5.2f}s peak {np.abs(x).max():.2f}")


def seq(prog, notes, step, dur=0.3, vel=92, start=0.0):
    return [(start + i * step, dur, prog, n, vel) for i, n in enumerate(notes) if n]


# ---------------- пельмень («Смешинки») ----------------
def pelmen():
    K, M, C = KALIMBA, MARIMBA, CELESTA
    return {
        "sm3_boop": (seq(M, [67], 0, 0.2, 88), 0.4),
        "sm3_pet1": (seq(K, [72, 76], 0.07, 0.3, 80), 0.5),
        "sm3_pet2": (seq(K, [74, 79], 0.07, 0.3, 80), 0.5),
        "sm3_pet3": (seq(K, [76, 81], 0.07, 0.3, 80), 0.5),
        "sm3_skin": (seq(C, [72, 76, 79, 84], 0.07, 0.4, 84), 0.8),
        "sm3_pel_hello": (seq(K, [67, 72, 76], 0.13, 0.4), 0.8),
        "sm3_pel_joy": (seq(M, [72, 76, 79, 84], 0.09, 0.3) + seq(GLOCK, [96], 0, 0.4, 50, 0.3), 0.8),
        "sm3_pel_wow": (seq(HARP, [60, 64, 67, 72, 76, 79], 0.045, 0.5, 86), 0.9),
        "sm3_pel_laugh": (seq(M, [79, 76, 79, 76, 81], 0.1, 0.12, 90), 0.75),
        "sm3_pel_sleep": (seq(VIBES, [72, 67, 64], 0.36, 0.6, 62), 1.4),
        "sm3_pel_wink": (seq(C, [84, 91], 0.1, 0.3, 84), 0.55),
        "sm3_pel_love": (seq(MUSICBOX, [72, 76, 79, 83, 84], 0.13, 0.5, 80), 1.2),
        "sm3_pel_yawn": (seq(FLUTE, [69, 67, 64, 60], 0.22, 0.3, 58), 1.1),
        "sm3_pel_sad": (seq(VIBES, [67, 63, 60], 0.24, 0.5, 68), 1.1),
    }


# ---------------- конфетти в «Фигурки-окошки» ----------------
def sorter():
    harp = seq(HARP, [60, 64, 67, 72, 76, 79, 84], 0.04, 0.7, 84)
    sparkle = seq(GLOCK, [91, 96, 100, 103], 0.09, 0.35, 56, 0.28)
    return {
        "ss_confetti": (harp + sparkle + seq(DRUMS, [81], 0, 0.8, 46, 0.3), 1.3),
        "ss_pop": (seq(MARIMBA, [72, 79, 84], 0.05, 0.25, 96), 0.5),
        "ss_tada": (seq(CELESTA, [72, 76, 79], 0.11, 0.25, 90) + seq(CELESTA, [72, 76, 79, 84], 0, 0.8, 84, 0.34)
                    + seq(MARIMBA, [48], 0, 0.6, 70, 0.34), 1.3),
    }


# ---------------- кормление ----------------
def feeding():
    def nom(a, b, vel=96):
        return seq(MARIMBA, [a, b, a, b], 0.15, 0.09, vel) + seq(DRUMS, [76, 77, 76, 77], 0.15, 0.08, 34)

    return {
        "fd_munch_1": (nom(55, 60), 0.62),
        "fd_munch_2": (nom(57, 62), 0.62),
        "fd_crunch_1": (seq(DRUMS, [76, 77, 76, 77], 0.14, 0.08, 92) + seq(XYLO, [72, 67, 74, 69], 0.14, 0.08, 62), 0.6),
        "fd_crunch_2": (seq(DRUMS, [77, 76, 77, 76], 0.14, 0.08, 88) + seq(XYLO, [69, 76, 71, 74], 0.14, 0.08, 62), 0.6),
        "fd_crunch_3": (seq(DRUMS, [76, 76, 77, 76], 0.14, 0.08, 90) + seq(XYLO, [74, 74, 67, 72], 0.14, 0.08, 62), 0.6),
        "fd_lap": (seq(KALIMBA, [60, 67, 60, 67, 60, 67], 0.13, 0.08, 70), 0.85),
        "fd_gulp": (seq(MARIMBA, [64, 57, 52], 0.07, 0.14, 100), 0.45),
        "fd_win": (seq(CELESTA, [72, 76, 79, 84], 0.11, 0.35, 90) + seq(HARP, [48, 55, 60], 0.02, 0.9, 76, 0.4), 1.5),
        "fd_no": (seq(VIBES, [64, 60], 0.14, 0.25, 70), 0.55),
        "fd_pop": (seq(MARIMBA, [76, 84], 0.04, 0.18, 92), 0.32),
        "fd_tap": (seq(KALIMBA, [72], 0, 0.15, 84), 0.3),
        "fd_pick": (seq(PIZZ, [67, 74], 0.06, 0.2, 90), 0.4),
    }


# ---------------- комната, заставка, пожарный ----------------
def ui():
    return {
        "room_enter": (seq(HARP, [60, 67, 72, 76], 0.075, 0.7, 72) + seq(VIBES, [79], 0, 0.6, 56, 0.3), 1.1),
        "room_exit": (seq(HARP, [76, 72, 67, 60], 0.075, 0.5, 66), 0.85),
        "intro_fall": (seq(FLUTE, [88, 86, 84, 81, 79], 0.045, 0.06, 46), 0.34),
        "intro_go": (seq(HARP, [60, 64, 67, 72, 76, 79], 0.04, 0.6, 86) + seq(GLOCK, [96, 103], 0.1, 0.4, 58, 0.25), 1.1),
        "fz_spawn": (seq(TIMPANI, [43], 0, 0.3, 62) + seq(MARIMBA, [55, 62], 0.08, 0.2, 76), 0.55),
        "fz_out": (seq(CELESTA, [76, 81, 88], 0.08, 0.35, 86), 0.7),
        "fz_siren": (seq(PANFLUTE, [76, 71, 76, 71], 0.28, 0.27, 62), 1.2),
        "fz_cheer": (seq(MARIMBA, [72, 76, 79, 76, 79, 84], 0.09, 0.14, 90) + seq(GLOCK, [96], 0, 0.5, 52, 0.55), 1.1),
    }


def menu_music():
    """Спокойный вальсок 3/4: калимба ведёт, арфа перебирает, бас маримбы. Петля 16 тактов (30 с) без шва."""
    beat = 60.0 / 96
    bar = 3 * beat
    chords = [(48, 64, 67, 72), (45, 64, 69, 72), (41, 65, 69, 72), (43, 62, 67, 71),
              (48, 64, 67, 72), (40, 64, 67, 71), (41, 65, 69, 72), (43, 62, 65, 71)]
    a = [[76, 0, 79], [81, 79, 76], [77, 0, 81], [79, 0, 0], [76, 74, 72], [71, 0, 76], [77, 76, 74], [74, 0, 0]]
    b = [[84, 0, 83], [81, 0, 76], [77, 81, 84], [83, 79, 74], [79, 0, 76], [76, 79, 83], [81, 0, 77], [74, 71, 72]]
    notes = []
    for i in range(16):
        t = i * bar
        bass, x, y, z = chords[i % 8]
        notes.append((t, bar * 0.9, MARIMBA, bass, 46))
        notes += [(t + beat, beat, HARP, x, 40), (t + beat * 1.5, beat, HARP, y, 36), (t + beat * 2, beat, HARP, z, 40)]
        part = a if (i // 8) % 2 == 0 else b
        lead = KALIMBA if i < 8 else MUSICBOX
        for k, n in enumerate(part[i % 8]):
            if n:
                notes.append((t + k * beat, beat * 1.4, lead, n, 66 if lead == KALIMBA else 54))
    total = int(16 * bar * SR)
    x = render(notes, tail=3.0)
    loop = x[:total].copy()
    rest = x[total:total + total]
    loop[: len(rest)] += rest  # хвост реверберации переносим в начало — петля без щелчка
    pk = np.abs(loop).max()
    rms = np.sqrt(np.mean(loop ** 2))
    return loop * min(0.6 / pk, 10 ** (-20 / 20) / rms)


def party_loop():
    """Весёлая полечка для финала «Стиралки»: 4 такта, 5,5 с (влезает в SoundPool), петля без шва."""
    beat = 60.0 / 176
    bar = 4 * beat
    chords = [(48, 64, 67, 72), (53, 65, 69, 72), (55, 62, 67, 71), (48, 64, 67, 72)]
    tune = [[76, 79, 84, 79], [81, 84, 81, 77], [79, 83, 86, 83], [84, 79, 76, 72]]
    notes = []
    for i, (bass, x, y, z) in enumerate(chords):
        t = i * bar
        for k in range(4):
            if k % 2 == 0:
                notes.append((t + k * beat, beat * 0.8, MARIMBA, bass if k == 0 else bass + 7, 74))
            else:
                notes += [(t + k * beat, beat * 0.5, PIZZ, n, 58) for n in (x, y, z)]
            notes.append((t + k * beat, beat * 0.9, KALIMBA, tune[i][k], 84))
        notes.append((t, beat * 2, GLOCK, tune[i][0] + 12, 40))
    total = int(4 * bar * SR)
    x = render(notes, tail=2.0)
    loop = x[:total].copy()
    rest = x[total:total + total]
    loop[: len(rest)] += rest
    return loop * min(0.62 / np.abs(loop).max(), 10 ** (-19 / 20) / np.sqrt(np.mean(loop ** 2)))


def water_loop():
    """Шум воды из шланга: мягкий поток (фильтрованный шум) и капли-пузырьки; петля без шва."""
    rng = np.random.default_rng(7)
    n = 2 * SR
    spec = np.fft.rfft(rng.standard_normal(n))
    f = np.fft.rfftfreq(n, 1 / SR)
    shape = np.exp(-0.5 * (np.log2(np.maximum(f, 1) / 1100.0) / 1.1) ** 2)
    x = np.fft.irfft(spec * shape, n)  # обратное БПФ периодично — петля ровная
    x /= np.abs(x).max()
    t = np.arange(n) / SR
    x *= 0.55 * (1 + 0.12 * np.sin(2 * np.pi * 3 * t) + 0.08 * np.sin(2 * np.pi * 7 * t))
    for _ in range(46):
        start, d = rng.integers(0, n), int(rng.uniform(0.018, 0.04) * SR)
        tt = np.arange(d) / SR
        f0 = rng.uniform(450, 1100)
        drop = np.sin(2 * np.pi * (f0 * tt + f0 * 9 * tt ** 2)) * np.sin(np.pi * np.arange(d) / d) ** 2
        np.add.at(x, (start + np.arange(d)) % n, drop * rng.uniform(0.12, 0.3))
    return x * min(0.6 / np.abs(x).max(), 10 ** (-21 / 20) / np.sqrt(np.mean(x ** 2)))


def main():
    only = sys.argv[1:]
    for group in (pelmen, sorter, feeding, ui):
        for name, (notes, length) in group().items():
            if not only or name in only:
                encode(finish(render(notes), max_len=length, fade=min(0.2, length * 0.3)), name)
    if not only or "menu_music" in only:
        encode(menu_music(), "menu_music")
    if not only or "lw_party_loop" in only:
        encode(party_loop(), "lw_party_loop")
    if not only or "fz_water_loop" in only:
        encode(water_loop(), "fz_water_loop")


if __name__ == "__main__":
    main()
