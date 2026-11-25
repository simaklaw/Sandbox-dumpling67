#!/usr/bin/env python3
"""bake_sheets.py: рендерит позы Зелика (3D-модель из app/src/main/assets/claw/alien3d.*) в спрайт-листы.

Выход:
  app/src/main/res/drawable-nodpi/intro_alien_sheet.webp — 6×6 кадров по 320 px, 15 кадров/с (заставка, значок главного экрана);
  app/src/main/res/drawable-nodpi/wl_zelik.webp — 6 поз по 256 px, сетка 3×2 (пузырьковая стиралка);
  cw3_puzik_{sad,calm,happy,sing}.webp — голова Пузика 384 px для кабин автомойки;
  puzik_poses.webp — 12 поз Пузика по 256 px, сетка 4×3 (общий компонент PuzikSprite, порядок в PuzikPoses.kt).
Нужны playwright (Chromium) и Pillow; рендер программный (swiftshader), без GPU. Запуск: python3 tools/alien_model/bake_sheets.py
"""
import base64
import functools
import http.server
import math
import os
import shutil
import socketserver
import tempfile
import threading

from PIL import Image
from playwright.sync_api import sync_playwright

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), '..', '..'))
CLAW = os.path.join(ROOT, 'app/src/main/assets/claw')
RES = os.path.join(ROOT, 'app/src/main/res/drawable-nodpi')


def intro_jobs():
    jobs = []
    for f in range(36):
        if f < 5:      # падает: руки вверх, чуть болтается
            pose = {'arm': [2.0 + 0.2 * math.sin(f * 1.7), 2.0 + 0.2 * math.sin(f * 1.7 + 2)], 'sy': 1.05, 'tilt': 0.12 * math.sin(f), 'antR': 0.1, 'antL': 0.1}
        elif f == 5:   # касается земли
            pose = {'arm': [1.5, 1.5], 'sy': 0.95}
        elif f == 6:
            pose = {'arm': [1.2, 1.2], 'sy': 0.78, 'antR': -0.08, 'antL': -0.08}
        elif f == 7:
            pose = {'arm': [1.0, 1.0], 'sy': 0.70}
        elif f == 8:   # отскок вверх
            pose = {'arm': [0.6, 0.6], 'sy': 1.08, 'antR': 0.1, 'antL': 0.1}
        elif f in (9, 10):
            pose = {'arm': [0.3, 0.3], 'sy': 1.0 if f == 9 else 0.98}
        else:          # машет правой рукой (слева на экране), смотрит в камеру
            k = (f - 11) / 12.0
            pose = {'arm': [2.5 + 0.35 * math.sin(k * 2 * math.pi * 2), 0.12], 'sy': 1.0 + 0.012 * math.sin(k * 2 * math.pi),
                    'tilt': 0.08, 'antR': 0.12 * math.sin(k * 6.3), 'antL': 0.12 * math.sin(k * 6.3 + 1.2)}
        jobs.append((pose, {'size': 320, 'zoom': 1.26, 'cy': -0.068}))
    return jobs


def wl_jobs():
    poses = [
        {},
        {'arm': [1.35, 1.35]},
        {'arm': [2.2, 0.12], 'tilt': 0.1},
        {'arm': [0.12, 2.2], 'tilt': -0.1},
        {'arm': [1.2, 1.2], 'sy': 0.78},
        {'arm': [1.6, 1.6], 'sy': 1.12},
    ]
    return [(p, {'size': 256, 'zoom': 1.5, 'cy': -0.01}) for p in poses]


BUSTS = ['sad', 'calm', 'happy', 'sing']


def bust_jobs():
    """Голова Пузика для кабин автомойки (cw3_puzik_<mood>.webp, 384 px): грустит, едет, радуется, поёт."""
    poses = [
        {'tilt': 0.2, 'yaw': 0.2, 'sy': 0.96},
        {'yaw': 0.42},
        {'yaw': 0.15, 'sy': 1.03},
        {'tilt': -0.2, 'yaw': 0.1},
    ]
    return [(p, {'size': 384, 'zoom': 0.9, 'cy': 0.3}) for p in poses]


def puzik_jobs():
    """12 поз Пузика: 0 стоит, 1-4 машет (цикл), 5 показывает вправо, 6 влево (на экране) (экран), 7 радость, 8 удивление, 9 ест, 10 спит, 11 присел (прыжок)."""
    poses = [
        {},
        {'arm': [2.3, 0.12], 'tilt': 0.06},
        {'arm': [2.7, 0.12], 'tilt': 0.1},
        {'arm': [2.3, 0.12], 'tilt': 0.06},
        {'arm': [2.0, 0.12], 'tilt': 0.02},
        {'arm': [1.6, 0.12], 'tilt': 0.12, 'yaw': 0.2},
        {'arm': [0.12, 1.6], 'tilt': -0.12, 'yaw': -0.2},
        {'arm': [2.0, 2.0], 'sy': 1.06},
        {'arm': [1.4, 1.4], 'sy': 1.1},
        {'arm': [0.75, 0.75], 'tilt': 0.1, 'sy': 0.97},
        {'arm': [0.2, 0.2], 'tilt': 0.35, 'sy': 0.92},
        {'arm': [1.0, 1.0], 'sy': 0.74},
    ]
    return [(p, {'size': 256, 'zoom': 1.5, 'cy': -0.01}) for p in poses]


def main():
    tmp = tempfile.mkdtemp()
    for f in ('three.module.min.js', 'alien3d.js', 'alien3d.bin', 'alien3d.json', 'alien3d_tex.webp'):
        shutil.copy(os.path.join(CLAW, f), tmp)
    shutil.copy(os.path.join(os.path.dirname(__file__), 'render', 'index.html'), tmp)

    class Q(http.server.SimpleHTTPRequestHandler):
        def log_message(self, *a):
            pass

    socketserver.TCPServer.allow_reuse_address = True
    srv = socketserver.TCPServer(('127.0.0.1', 0), functools.partial(Q, directory=tmp))
    threading.Thread(target=srv.serve_forever, daemon=True).start()
    url = f'http://127.0.0.1:{srv.server_address[1]}/index.html'

    def render(jobs):
        out = []
        with sync_playwright() as p:
            b = p.chromium.launch(args=['--use-gl=swiftshader', '--enable-unsafe-swiftshader', '--ignore-gpu-blocklist'])
            pg = b.new_page()
            pg.on('pageerror', lambda e: print('ERR', e))
            pg.goto(url)
            pg.wait_for_function('window.ready===true', timeout=120000)
            for pose, o in jobs:
                d = pg.evaluate('([p,o])=>window.shot(p,o)', [pose, o])
                import io
                out.append(Image.open(io.BytesIO(base64.b64decode(d.split(',')[1]))).convert('RGBA'))
            b.close()
        return out

    ims = render(intro_jobs())
    sheet = Image.new('RGBA', (1920, 1920), (0, 0, 0, 0))
    for i, im in enumerate(ims):
        sheet.paste(im, ((i % 6) * 320, (i // 6) * 320))
    sheet.save(os.path.join(RES, 'intro_alien_sheet.webp'), quality=88, method=6)

    ims = render(wl_jobs())
    sheet = Image.new('RGBA', (768, 512), (0, 0, 0, 0))
    for i, im in enumerate(ims):
        sheet.paste(im, ((i % 3) * 256, (i // 3) * 256))
    sheet.save(os.path.join(RES, 'wl_zelik.webp'), quality=90, method=6)
    ims = render(bust_jobs())
    for name, im in zip(BUSTS, ims):
        im.save(os.path.join(RES, f'cw3_puzik_{name}.webp'), quality=90, method=6)
    ims = render(puzik_jobs())
    sheet = Image.new('RGBA', (1024, 768), (0, 0, 0, 0))
    for i, im in enumerate(ims):
        sheet.paste(im, ((i % 4) * 256, (i // 4) * 256))
    sheet.save(os.path.join(RES, 'puzik_poses.webp'), quality=90, method=6)
    srv.shutdown()
    shutil.rmtree(tmp)


if __name__ == '__main__':
    main()
