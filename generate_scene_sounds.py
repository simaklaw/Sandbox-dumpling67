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
  * kc_* — вся «Кастрюля чудес» заново: ингредиенты, пузырьки, помешивание, оценка блюда, «ням-ням».
  * sm3_pel_hello/joy/wow/laugh/sleep — смешинка «Пельмень»: мягкие «голоски» без слов под настроения.
  * kc_munch1, kc_munch2 — жевание мишки: было шумовое «чавканье»; теперь тёплые «ням» из двух мягких маримбовых
                       капелек (без шума).
  * grain_pour_sand/rice/buck/peas/lent — у каждой крупы свой звук пересыпания: песок — шёпот, рис — частые лёгкие зёрна, гречка — глуше, горох — редкие крупные «тук», чечевица — средние.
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


def s_intro_logo_in():
    """Логотип начинает падать: мягкий взлётный «вж-ж» и бегущая вверх россыпь колокольчиков."""
    buf = np.zeros(int(1.0 * SR))
    place(buf, drop(260, 640, 0.5, 0.16, 5, 0.3), 0.0, 0.45)
    for k, m in enumerate((72, 76, 79, 84, 88)):
        place(buf, glass(mtof(m + 12), 0.5, 6.0), 0.05 + k * 0.07, 0.30)
    return finish(reverb(buf, 0.16), 0.5, 80.0, 6.0)


def s_intro_chime():
    """Логотип встал на место: светлый аккорд до-мажор шкатулкой, хвост 1,3 с."""
    buf = np.zeros(int(1.4 * SR))
    for k, m in enumerate((72, 76, 79, 84)):
        place(buf, pluck(m, 1.0, 3.2, 0.9, 0.06), 0.0 + k * 0.035, 1.0)
    place(buf, glass(mtof(96), 1.1, 2.6), 0.10, 0.34)
    place(buf, glass(mtof(103), 0.9, 3.2), 0.18, 0.2)
    return finish(reverb(buf, 0.22), 0.58, 120.0, 3.0)


def _hero_land(thump_f, note, bright):
    buf = np.zeros(int(0.6 * SR))
    place(buf, drop(thump_f * 1.5, thump_f, 0.2, 0.08, 14, 0.3), 0.0, 0.8)
    place(buf, pluck(note, 0.5, 6.0, 0.85, 0.1), 0.02, 1.0)
    if bright:
        place(buf, glass(mtof(note + 24), 0.4, 6.0), 0.05, 0.25)
    return finish(reverb(buf, 0.12), 0.58, 60.0, 2.0)


def s_intro_hero1():  # мишка: низкий тёплый «бух»
    return _hero_land(95, 55, False)


def s_intro_hero2():  # пельмень: круглый «плюх»
    return _hero_land(150, 67, False)


def s_intro_hero3():  # золотой пельмень: «плюх» с блеском
    return _hero_land(160, 72, True)


def s_intro_hero4():  # пришелец: игривый «вью» вверх и блеск
    buf = np.zeros(int(0.6 * SR))
    place(buf, drop(300, 720, 0.3, 0.14, 7, 0.3), 0.0, 0.5)
    place(buf, pluck(79, 0.5, 6.0, 0.8, 0.1), 0.12, 1.0)
    place(buf, glass(mtof(103), 0.35, 8.0), 0.17, 0.25)
    return finish(reverb(buf, 0.12), 0.56, 60.0, 4.0)


def s_intro_play():
    """Кнопка «играть»: светлая восходящая арпеджио-фраза."""
    buf = np.zeros(int(1.0 * SR))
    for k, m in enumerate((72, 76, 79, 84, 88)):
        place(buf, pluck(m, 0.6, 5.0, 0.85, 0.08), k * 0.07, 1.0)
    place(buf, glass(mtof(100), 0.7, 3.2), 0.3, 0.3)
    return finish(reverb(buf, 0.16), 0.6, 120.0, 2.0)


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


# ───────────────────────── Смешинка «Пельмень»: голос из мягких «ля» ─────────────────────────

def pvoice(f0, f1, sec, vib=0.0, vib_hz=6.0, gain=1.0, bright=0.35):
    """Мягкий «голосок» без слов: плавный глиссандо тона с лёгким вибрато, тёплые гармоники, круглая огибающая."""
    t = tt_(sec)
    f = f0 + (f1 - f0) * (t / sec) ** 0.8
    ph = 2 * np.pi * np.cumsum(f * (1 + vib * np.sin(2 * np.pi * vib_hz * t))) / SR
    x = np.sin(ph) + 0.35 * np.sin(2 * ph) * bright / 0.35 * 0.5 + 0.12 * np.sin(3 * ph) * bright
    env = np.sin(np.pi * np.clip(t / sec, 0, 1)) ** 0.7
    return x * env * gain


def tt_(sec):
    return np.arange(int(sec * SR)) / SR


def s_pel_hello():
    buf = np.zeros(int(0.7 * SR))
    place(buf, pvoice(420, 560, 0.18, 0.01), 0.0, 0.8)
    place(buf, pvoice(560, 760, 0.24, 0.015), 0.16, 0.8)
    place(buf, glass(mtof(88), 0.4, 7.0), 0.3, 0.15)
    return finish(reverb(g.lowpass(buf, 3600), 0.10), 0.56, 50.0, 6.0)


def s_pel_joy():
    buf = np.zeros(int(0.6 * SR))
    for k, (a, b) in enumerate(((520, 660), (600, 760), (680, 860))):
        place(buf, pvoice(a, b, 0.13, 0.02, 9.0), 0.0 + k * 0.15, 0.75)
    return finish(reverb(g.lowpass(buf, 3600), 0.08), 0.52, 40.0, 5.0)


def s_pel_wow():
    buf = np.zeros(int(0.55 * SR))
    place(buf, pvoice(330, 720, 0.20, 0.0), 0.0, 0.85)
    place(buf, pvoice(720, 520, 0.22, 0.03, 8.0), 0.18, 0.6)
    place(buf, pluck(84, 0.3, 9.0, 0.6, 0.0), 0.02, 0.3)
    return finish(reverb(g.lowpass(buf, 3600), 0.10), 0.56, 45.0, 4.0)


def s_pel_laugh():
    buf = np.zeros(int(1.3 * SR))
    for k in range(7):
        f = 640 - k * 22
        place(buf, pvoice(f, f * 1.12, 0.10, 0.03, 10.0), 0.0 + k * 0.145, 0.8 * (1 - k * 0.06))
    place(buf, glass(mtof(91), 0.8, 5.0), 0.05, 0.10)
    return finish(reverb(g.lowpass(buf, 3600), 0.10), 0.56, 60.0, 5.0)


def s_pel_sleep():
    buf = np.zeros(int(1.4 * SR))
    place(buf, pvoice(540, 250, 1.0, 0.03, 4.0), 0.0, 0.7)
    place(buf, pluck(67, 0.9, 4.0, 0.7, 0.1), 0.55, 0.4)
    return finish(reverb(g.lowpass(buf, 3000), 0.16), 0.5, 120.0, 8.0)


def s_pel_wink():
    buf = np.zeros(int(0.5 * SR))
    place(buf, pluck(84, 0.25, 9.0, 0.8, 0.05), 0.0, 1.0)
    place(buf, pluck(91, 0.3, 8.0, 0.8, 0.05), 0.09, 1.0)
    place(buf, glass(mtof(103), 0.3, 9.0), 0.14, 0.2)
    return _soft(buf, 0.52, 40.0, 3.0, 4200, 0.08)


def s_pel_love():
    buf = np.zeros(int(0.9 * SR))
    place(buf, pvoice(500, 600, 0.22, 0.02, 6.0), 0.0, 0.8)
    place(buf, pvoice(630, 760, 0.30, 0.02, 6.0), 0.2, 0.8)
    for k, m in enumerate((84, 88, 91)):
        place(buf, glass(mtof(m + 12), 0.6, 5.0), 0.25 + k * 0.1, 0.16)
    return _soft(buf, 0.52, 80.0, 5.0, 3800, 0.12)


def s_pel_yawn():
    buf = np.zeros(int(1.3 * SR))
    place(buf, pvoice(380, 520, 0.4, 0.04, 3.0), 0.0, 0.7)
    place(buf, pvoice(520, 230, 0.7, 0.05, 3.5), 0.4, 0.7)
    return _soft(buf, 0.5, 120.0, 10.0, 3000, 0.12)


def s_pel_sad():
    buf = np.zeros(int(0.8 * SR))
    place(buf, pvoice(560, 480, 0.28, 0.03, 5.0), 0.0, 0.8)
    place(buf, pvoice(480, 360, 0.4, 0.04, 5.0), 0.3, 0.8)
    place(buf, pluck(55, 0.5, 5.0, 0.4, 0.1), 0.3, 0.5)
    return _soft(buf, 0.5, 80.0, 6.0, 3000, 0.12)


# ───────────────────────── «Кастрюля чудес»: вся кухня заново ─────────────────────────
# Тёплая маримба, мягкое стекло и «капельки». Без белого шума и острых щелчков, все короче 1,2 с, пик ≤0,62.

def _soft(x, peak=0.58, fade=40.0, fin=4.0, lp=3600, wet=0.08):
    return finish(reverb(g.lowpass(x, lp), wet), peak, fade, fin)


def k_flour():      # лёгкое «пых»: мягкая нота с тёплым выдохом из двух капелек
    buf = np.zeros(int(0.45 * SR))
    place(buf, drop(300, 150, 0.30, 0.10, 9, 0.4), 0.0, 0.7)
    place(buf, pluck(64, 0.35, 8.0, 0.7, 0.0), 0.0, 0.8)
    place(buf, glass(mtof(91), 0.3, 9.0), 0.05, 0.10)
    return _soft(buf, 0.52)


def k_meat():       # тёплый деревянный «ток-ток»
    buf = np.zeros(int(0.4 * SR))
    place(buf, pluck(52, 0.3, 9.0, 1.0, 0.0), 0.0, 1.0)
    place(buf, pluck(59, 0.25, 11.0, 0.7, 0.0), 0.10, 0.7)
    return _soft(buf, 0.58, lp=3000)


def k_egg():        # «тик-плюх»: звонкое постукивание и мягкая капелька
    buf = np.zeros(int(0.45 * SR))
    place(buf, pluck(88, 0.15, 18.0, 0.9, 0.0), 0.0, 0.8)
    place(buf, drop(520, 260, 0.22, 0.08, 12, 0.3), 0.07, 0.8)
    place(buf, glass(mtof(95), 0.3, 10.0), 0.09, 0.12)
    return _soft(buf, 0.54)


def k_greens():     # зелень: две лёгкие ноты вверх, как шуршание листочков
    buf = np.zeros(int(0.5 * SR))
    place(buf, pluck(79, 0.3, 11.0, 0.8, 0.1), 0.0, 0.8)
    place(buf, pluck(84, 0.3, 11.0, 0.8, 0.1), 0.08, 0.8)
    place(buf, pluck(88, 0.3, 11.0, 0.7, 0.1), 0.16, 0.7)
    return _soft(buf, 0.52)


def k_cheese():     # сыр: круглая «плюх» и весёлое «динь»
    buf = np.zeros(int(0.5 * SR))
    place(buf, drop(480, 300, 0.25, 0.07, 10, 0.4), 0.0, 0.8)
    place(buf, pluck(72, 0.35, 8.0, 0.8, 0.1), 0.02, 0.8)
    place(buf, glass(mtof(96), 0.4, 8.0), 0.09, 0.18)
    return _soft(buf, 0.54)


def k_splash():     # «плюх» воды: капелька вниз и всплеск тонов
    buf = np.zeros(int(0.5 * SR))
    place(buf, drop(720, 260, 0.28, 0.12, 10, 0.3), 0.0, 0.8)
    place(buf, drop(980, 420, 0.2, 0.09, 14, 0.2), 0.05, 0.5)
    place(buf, drop(640, 300, 0.2, 0.09, 16, 0.2), 0.11, 0.4)
    return _soft(buf, 0.52)


def k_whoosh():     # мягкий «вжух» тоном: плавный подъём, как взмах поварёшки
    buf = np.zeros(int(0.45 * SR))
    place(buf, pvoice(220, 520, 0.4, 0.0, bright=0.2), 0.0, 0.7)
    return _soft(buf, 0.42, 120.0, 40.0, 2600)


def k_bub(midi):    # пузырёк: «блюп» вверх
    buf = np.zeros(int(0.28 * SR))
    place(buf, drop(midi * 0.7, midi * 1.5, 0.22, 0.07, 13, 0.3), 0.0, 0.9)
    return _soft(buf, 0.46, 40.0, 4.0, 3200, 0.05)


def k_boil():       # кипение: два тёплых «бл-бульк»
    buf = np.zeros(int(0.55 * SR))
    place(buf, drop(180, 330, 0.18, 0.06, 12, 0.5), 0.0, 0.8)
    place(buf, drop(230, 420, 0.18, 0.06, 12, 0.5), 0.2, 0.7)
    place(buf, drop(200, 360, 0.16, 0.06, 14, 0.5), 0.36, 0.5)
    return _soft(buf, 0.46, 40.0, 4.0, 2800, 0.05)


def k_stir():       # помешивание: деревянный круглый «ту-ду»
    buf = np.zeros(int(0.32 * SR))
    place(buf, pluck(55, 0.22, 12.0, 0.9, 0.0), 0.0, 1.0)
    place(buf, drop(260, 190, 0.2, 0.1, 12, 0.3), 0.02, 0.5)
    return _soft(buf, 0.46, 30.0, 4.0, 2600, 0.04)


def k_bell():       # блюдо идеально: тёплый мажорный аккорд-колокольчик
    buf = np.zeros(int(1.2 * SR))
    for at, m in ((0.0, 79), (0.08, 83), (0.16, 86), (0.26, 91)):
        place(buf, glass(mtof(m), 0.9, 4.2), at, 0.55)
        place(buf, pluck(m - 12, 0.5, 6.0, 0.6, 0.0), at, 0.45)
    return _soft(buf, 0.6, 120.0, 4.0, 5200, 0.16)


def k_sparkle():    # искорки вверх
    buf = np.zeros(int(0.9 * SR))
    for k, m in enumerate((84, 88, 91, 95, 98)):
        place(buf, glass(mtof(m), 0.5, 7.0), k * 0.075, 0.38)
    return _soft(buf, 0.5, 80.0, 4.0, 6500, 0.14)


def k_sad():        # недоварено: тихое «ой» вниз, без драмы
    buf = np.zeros(int(0.8 * SR))
    place(buf, pvoice(430, 300, 0.55, 0.02, 5.0), 0.0, 0.7)
    place(buf, pluck(55, 0.5, 6.0, 0.5, 0.0), 0.25, 0.5)
    return _soft(buf, 0.46, 100.0, 8.0, 2800, 0.1)


def k_sigh():       # переварено: мягкий выдох-«уфф»
    buf = np.zeros(int(0.8 * SR))
    place(buf, pvoice(520, 280, 0.65, 0.03, 4.0, bright=0.2), 0.0, 0.7)
    return _soft(buf, 0.44, 120.0, 10.0, 2600, 0.1)


def k_yum():        # «м-м-м, вкусно!»: довольный подъём и тёплая нота
    buf = np.zeros(int(0.8 * SR))
    place(buf, pvoice(330, 460, 0.28, 0.025, 6.0), 0.0, 0.7)
    place(buf, pvoice(460, 410, 0.3, 0.03, 6.0), 0.26, 0.6)
    place(buf, pluck(72, 0.5, 6.0, 0.6, 0.1), 0.34, 0.6)
    place(buf, glass(mtof(88), 0.5, 7.0), 0.4, 0.14)
    return _soft(buf, 0.54, 80.0, 6.0, 3600, 0.12)


def k_clink():      # фарфоровый «динь»
    buf = np.zeros(int(0.45 * SR))
    place(buf, glass(mtof(96), 0.4, 10.0), 0.0, 0.7)
    place(buf, pluck(84, 0.2, 18.0, 0.5, 0.0), 0.0, 0.4)
    return _soft(buf, 0.48, 50.0, 3.0, 6500, 0.08)


def k_pop():        # лопнул пузырь: круглый «поп»
    buf = np.zeros(int(0.25 * SR))
    place(buf, drop(520, 180, 0.2, 0.05, 18, 0.2), 0.0, 0.9)
    return _soft(buf, 0.46, 30.0, 3.0, 3000, 0.04)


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


def grain_pour(sec, lo, hi, hiss, rate, fc, tau_ms, gain, seed, flutter=(3, 5, 9)):
    """Сыплется крупа: тихое «шшш» + отдельные зёрнышки. Зёрна — крошечные округлые «тик» (fc Гц, затухание tau_ms),
    их частота (rate/с) и высота у каждой крупы свои: песок — почти шёпот, горох — редкие крупные «тук»."""
    rng = np.random.default_rng(seed)
    n = int(sec * SR)
    base = grain_loop(sec, lo, hi, 1.0, seed, flutter) * hiss
    ticks = np.zeros(n)
    k = int(tau_ms / 1000 * SR * 6)
    tk = np.arange(k) / SR
    for _ in range(int(rate * sec)):
        pos = int(rng.integers(0, n))
        f = fc * rng.uniform(0.75, 1.3)
        amp = rng.uniform(0.35, 1.0)
        grain = np.sin(2 * np.pi * f * tk) * np.exp(-tk / (tau_ms / 1000)) * np.minimum(1.0, tk / 0.0012) * amp
        idx = (pos + np.arange(k)) % n                   # по кругу: петля бесшовная
        ticks[idx] += grain
    x = base + ticks * 0.9
    x = g.lowpass(x, hi * 1.2)
    x -= np.mean(x)
    return x / np.max(np.abs(x)) * gain


# ───────────────────── ксилофон, арфа, бусинки, лягушка ─────────────────────

XYL_MIDI = (72, 74, 76, 77, 79, 81, 83, 84)           # до-ре-ми-фа-соль-ля-си-до
HARP_MIDI = (60, 62, 64, 67, 69, 72, 74, 76, 79, 81, 84, 86)   # пентатоника, 12 струн
BEAD_MIDI = (79, 81, 84, 86, 88)


def s_xyl(midi):
    buf = np.zeros(int(0.9 * SR))
    place(buf, mallet(mtof(midi), 0.8, 5.5), 0.0, 1.0)
    place(buf, drop(mtof(midi) * 0.5, mtof(midi) * 0.45, 0.05, 0.1, 40, 0.3), 0.0, 0.25)
    return finish(g.lowpass(reverb(buf, 0.08), 5200), 0.6, 60.0, 2.0)


def s_harp(midi):
    buf = np.zeros(int(1.2 * SR))
    place(buf, pluck(midi, 1.1, 3.2, 0.9, 0.1), 0.0, 1.0)
    place(buf, glass(mtof(midi + 12), 0.5, 7.0), 0.0, 0.12)
    return finish(g.lowpass(reverb(buf, 0.10), 4800), 0.58, 90.0, 2.0)


def s_bead(midi):
    buf = np.zeros(int(0.32 * SR))
    place(buf, glass(mtof(midi), 0.3, 11.0), 0.0, 0.8)
    return finish(g.lowpass(buf, 4200), 0.4, 40.0, 2.0)


def _croak(f0, sec, bend=0.3, rate=30.0):
    """Один мягкий «кве»: низкий тон с лёгкой пульсацией, как у настоящей лягушки, без шума."""
    t = tt(sec)
    f = f0 * (1.0 + bend * np.minimum(1.0, t / (sec * 0.6)))
    ph = 2 * np.pi * np.cumsum(f) / SR
    body = np.sin(ph) + 0.55 * np.sin(2 * ph) + 0.30 * np.sin(3 * ph)
    pulse = 0.65 + 0.35 * np.sin(2 * np.pi * rate * t)
    env = np.minimum(1.0, t / 0.012) * np.minimum(1.0, (sec - t) / 0.05)
    return body * pulse * env


def s_frog_tongue():   # мягкий «плюп»: быстрый подъём тона + крохотный влажный «чмок»
    buf = np.zeros(int(0.3 * SR))
    place(buf, drop(260, 700, 0.18, 0.09, 16, 0.2), 0.0, 0.85)
    place(buf, drop(900, 1300, 0.05, 0.03, 60, 0.1), 0.0, 0.25)
    return finish(g.lowpass(buf, 3400), 0.5, 40.0, 3.0)


def s_frog_gulp():     # «ам!» + добродушное «ква»: глоток вниз и два мягких кве
    buf = np.zeros(int(0.7 * SR))
    place(buf, drop(520, 190, 0.22, 0.12, 10, 0.3), 0.0, 0.8)
    place(buf, _croak(170, 0.12, 0.35), 0.14, 0.75)
    place(buf, _croak(205, 0.16, 0.30), 0.29, 0.8)
    return finish(g.lowpass(reverb(buf, 0.06), 2600), 0.56, 50.0, 3.0)


def s_frog_miss():     # тап мимо: тихий «бульк» по воде, без огорчения
    buf = np.zeros(int(0.3 * SR))
    place(buf, drop(640, 330, 0.14, 0.07, 22, 0.15), 0.0, 0.65)
    place(buf, drop(430, 250, 0.12, 0.06, 26, 0.12), 0.07, 0.35)
    return finish(g.lowpass(buf, 2400), 0.34, 40.0, 3.0)


def s_frog_ribbit():   # «ква-ква» просто так: можно нажать на лягушку
    buf = np.zeros(int(0.55 * SR))
    place(buf, _croak(165, 0.13, 0.35), 0.0, 0.8)
    place(buf, _croak(200, 0.17, 0.32), 0.17, 0.85)
    return finish(g.lowpass(reverb(buf, 0.05), 2600), 0.5, 50.0, 3.0)


def s_frog_happy():    # пять комариков подряд: весёлое «ква-ква-ква» и звёздочки
    buf = np.zeros(int(1.0 * SR))
    for at, f in ((0.0, 170), (0.18, 200), (0.36, 235)):
        place(buf, _croak(f, 0.13, 0.30), at, 0.75)
    for at, m in ((0.52, 79), (0.60, 83), (0.68, 86), (0.76, 91)):
        place(buf, pluck(m, 0.3, 7.0, 0.8, 0.1), at, 0.6)
    return finish(g.lowpass(reverb(buf, 0.1), 4200), 0.58, 70.0, 3.0)


def s_frog_buzz():     # комарик пролетел: тихое жужжание (тон с дрожью, без шума)
    t = tt(0.45)
    f = 330 * (1.0 + 0.05 * np.sin(2 * np.pi * 7 * t))
    ph = 2 * np.pi * np.cumsum(f) / SR
    s = (np.sin(ph) + 0.4 * np.sin(2 * ph)) * (0.55 + 0.45 * np.sin(2 * np.pi * 42 * t))
    env = np.minimum(1.0, t / 0.08) * np.minimum(1.0, (0.45 - t) / 0.12)
    return finish(g.lowpass(s * env, 1800), 0.22, 60.0, 30.0)


NUM_MIDI = (72, 74, 76, 79, 81, 84, 86, 88, 91, 93)


def s_num(midi):      # лопнул пузырь с цифрой: тёплая нота + капелька
    buf = np.zeros(int(0.7 * SR))
    place(buf, drop(mtof(midi) * 0.8, mtof(midi) * 1.6, 0.12, 0.1, 18, 0.2), 0.0, 0.5)
    place(buf, glass(mtof(midi), 0.6, 5.5), 0.02, 0.9)
    return finish(g.lowpass(reverb(buf, 0.08), 4600), 0.56, 60.0, 2.0)


def s_fire_spawn():   # вспыхнул огонёк: мягкий «пуф» вверх, без шума
    buf = np.zeros(int(0.4 * SR))
    place(buf, drop(180, 330, 0.3, 0.1, 9, 0.3), 0.0, 0.8)
    place(buf, pluck(60, 0.3, 8.0, 0.6, 0.0), 0.0, 0.5)
    return finish(g.lowpass(buf, 2400), 0.45, 50.0, 4.0)


def s_fire_out():     # потушили: быстрый «пшик» вниз и весёлая звёздочка
    buf = np.zeros(int(0.55 * SR))
    place(buf, drop(700, 240, 0.22, 0.1, 12, 0.3), 0.0, 0.7)
    place(buf, glass(mtof(88), 0.4, 8.0), 0.1, 0.4)
    place(buf, glass(mtof(95), 0.4, 8.0), 0.2, 0.3)
    return finish(g.lowpass(reverb(buf, 0.07), 4600), 0.52, 50.0, 3.0)


# ───────────────────── 3D-песочница «Кубики-физика» ─────────────────────

def s_pl_thump():     # мягкий деревянный «туп»: падение кубика
    buf = np.zeros(int(0.3 * SR))
    place(buf, drop(190, 95, 0.22, 0.14, 12, 0.2), 0.0, 1.0)
    place(buf, mallet(mtof(48), 0.2, 14.0), 0.0, 0.35)
    return finish(g.lowpass(buf, 1800), 0.5, 40.0, 2.0)


def s_pl_pluck():     # появление фигуры: круглая нотка вверх
    buf = np.zeros(int(0.4 * SR))
    place(buf, pluck(76, 0.35, 8.0, 0.8, 0.1), 0.0, 1.0)
    place(buf, drop(300, 520, 0.12, 0.08, 20, 0.2), 0.0, 0.3)
    return finish(g.lowpass(reverb(buf, 0.07), 4200), 0.5, 40.0, 2.0)


def s_pl_whoosh():    # бросок: мягкий тональный взмах
    buf = np.zeros(int(0.32 * SR))
    place(buf, drop(260, 700, 0.28, 0.1, 9, 0.3), 0.0, 0.8)
    return finish(g.lowpass(buf, 3000), 0.42, 60.0, 20.0)


def s_pl_boom():      # «бум»: тёплый низкий бархатный удар, без шума
    buf = np.zeros(int(0.58 * SR))
    place(buf, drop(150, 55, 0.5, 0.16, 5, 0.3), 0.0, 1.0)
    place(buf, mallet(mtof(43), 0.5, 6.0), 0.0, 0.5)
    place(buf, glass(mtof(79), 0.4, 9.0), 0.03, 0.15)
    return finish(g.lowpass(reverb(buf, 0.08), 2200), 0.6, 80.0, 3.0)


def s_pl_tick():      # щёлк-клик: крошечный стеклянный «тик»
    buf = np.zeros(int(0.14 * SR))
    place(buf, glass(mtof(91), 0.12, 30.0), 0.0, 1.0)
    return finish(g.lowpass(buf, 4000), 0.36, 20.0, 2.0)


def s_pl_zap():       # магнит/связь: искорка вверх
    buf = np.zeros(int(0.3 * SR))
    place(buf, glass(mtof(84), 0.25, 12.0), 0.0, 0.7)
    place(buf, glass(mtof(91), 0.25, 12.0), 0.06, 0.5)
    return finish(g.lowpass(buf, 4400), 0.4, 40.0, 2.0)


def jobs():
    j = {
        "room_enter": s_room_enter,
        "intro_music": s_intro_music,
        "intro_land": s_intro_land,
        "intro_spark": s_intro_spark,
        "intro_logo_in": s_intro_logo_in,
        "intro_chime": s_intro_chime,
        "intro_hero1": s_intro_hero1,
        "intro_hero2": s_intro_hero2,
        "intro_hero3": s_intro_hero3,
        "intro_hero4": s_intro_hero4,
        "intro_play": s_intro_play,
        "sm3_boop": s_boop,
        "sm3_skin": s_skin,
        "sm3_pel_hello": s_pel_hello,
        "sm3_pel_joy": s_pel_joy,
        "sm3_pel_wow": s_pel_wow,
        "sm3_pel_laugh": s_pel_laugh,
        "sm3_pel_sleep": s_pel_sleep,
        "sm3_pel_wink": s_pel_wink,
        "sm3_pel_love": s_pel_love,
        "sm3_pel_yawn": s_pel_yawn,
        "sm3_pel_sad": s_pel_sad,
        "kc_flour": k_flour, "kc_meat": k_meat, "kc_egg": k_egg, "kc_greens": k_greens, "kc_cheese": k_cheese,
        "kc_splash": k_splash, "kc_whoosh": k_whoosh, "kc_boil": k_boil, "kc_stir": k_stir, "kc_bell": k_bell,
        "kc_sparkle": k_sparkle, "kc_sad": k_sad, "kc_sigh": k_sigh, "kc_yum": k_yum, "kc_clink": k_clink, "kc_pop": k_pop,
        "kc_bub1": lambda: k_bub(300), "kc_bub2": lambda: k_bub(360), "kc_bub3": lambda: k_bub(430), "kc_bub4": lambda: k_bub(510),
        "kc_munch1": lambda: s_munch(260, 67),
        "kc_munch2": lambda: s_munch(300, 72),
        # у каждой крупы свой звук: (сек, lo, hi, шшш, зёрен/с, высота зерна, затухание мс, громкость, seed)
        "grain_pour_sand": lambda: grain_pour(2.0, 900, 3000, 1.0, 40, 3200, 1.2, 0.34, 11),
        "grain_pour_rice": lambda: grain_pour(2.0, 1500, 4200, 0.55, 150, 3800, 1.4, 0.34, 12),
        "grain_pour_buck": lambda: grain_pour(2.0, 700, 2800, 0.6, 110, 2200, 2.0, 0.36, 13),
        "grain_pour_peas": lambda: grain_pour(2.0, 500, 2200, 0.25, 26, 1300, 4.5, 0.38, 14, (2, 4, 7)),
        "grain_pour_lent": lambda: grain_pour(2.0, 800, 3200, 0.4, 70, 2000, 2.6, 0.36, 15),
        "grain_pour_loop": lambda: grain_loop(2.0, 700, 2600, 0.34, 21),
        "grain_scoop_loop": lambda: grain_loop(1.6, 350, 1500, 0.34, 33, (2, 4, 7)),
    }
    for i, m in enumerate(XYL_MIDI):
        j[f"xyl_{i + 1}"] = (lambda m=m: s_xyl(m))
    for i, m in enumerate(HARP_MIDI):
        j[f"harp_{i + 1:02d}"] = (lambda m=m: s_harp(m))
    for i, m in enumerate(BEAD_MIDI):
        j[f"bead_{i + 1}"] = (lambda m=m: s_bead(m))
    for i, m in enumerate(NUM_MIDI):
        j[f"num_{i + 1:02d}"] = (lambda m=m: s_num(m))
    j["fire_spawn"] = s_fire_spawn
    j["fire_out"] = s_fire_out
    for n_, f_ in (("thump", s_pl_thump), ("pluck", s_pl_pluck), ("whoosh", s_pl_whoosh),
                   ("boom", s_pl_boom), ("tick", s_pl_tick), ("zap", s_pl_zap)):
        j["pl_" + n_] = f_
    j["frog_tongue"] = s_frog_tongue
    j["frog_gulp"] = s_frog_gulp
    j["frog_miss"] = s_frog_miss
    j["frog_ribbit"] = s_frog_ribbit
    j["frog_happy"] = s_frog_happy
    j["frog_buzz"] = s_frog_buzz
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
