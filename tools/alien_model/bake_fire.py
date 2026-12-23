#!/usr/bin/env python3
"""Зелик-пожарный в семи положениях ствола: res/drawable-nodpi/fz_zelik.webp (4×2 по 384 px)
и точки для кода (FireZelikFrames.kt). Нужны playwright и Pillow. Запуск: python3 tools/alien_model/bake_fire.py
"""
import base64
import functools
import http.server
import io
import os
import shutil
import socketserver
import tempfile
import threading

from PIL import Image
from playwright.sync_api import sync_playwright

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.abspath(os.path.join(HERE, '..', '..'))
CLAW = os.path.join(ROOT, 'app/src/main/assets/claw')
OUT = os.path.join(ROOT, 'app/src/main/res/drawable-nodpi/fz_zelik.webp')
KT = os.path.join(ROOT, 'app/src/main/java/com/example/ui/screens/FireZelikFrames.kt')
PITCHES = [-5, 8, 21, 34, 47, 60, 73]
SIZE = 384


def main():
    tmp = tempfile.mkdtemp()
    for f in ('three.module.min.js', 'alien3d.js', 'alien3d.bin', 'alien3d.json', 'alien3d_tex.webp'):
        shutil.copy(os.path.join(CLAW, f), tmp)
    shutil.copy(os.path.join(HERE, 'render', 'fire.html'), tmp)

    class Q(http.server.SimpleHTTPRequestHandler):
        def log_message(self, *a):
            pass

    socketserver.TCPServer.allow_reuse_address = True
    srv = socketserver.TCPServer(('127.0.0.1', 0), functools.partial(Q, directory=tmp))
    threading.Thread(target=srv.serve_forever, daemon=True).start()
    shots = []
    with sync_playwright() as p:
        b = p.chromium.launch(args=['--use-gl=swiftshader', '--enable-unsafe-swiftshader', '--ignore-gpu-blocklist'])
        pg = b.new_page()
        pg.on('pageerror', lambda e: print('ERR', e))
        pg.goto(f'http://127.0.0.1:{srv.server_address[1]}/fire.html')
        pg.wait_for_function('window.ready===true', timeout=120000)
        for pitch in PITCHES:
            shots.append(pg.evaluate('o=>window.shot(o)',
                                     {'pitch': pitch, 'size': SIZE, 'ry': 0.45, 'zoom': 1.2, 'cx': 0.0, 'cy': -0.02}))
        b.close()
    srv.shutdown()
    shutil.rmtree(tmp)
    sheet = Image.new('RGBA', (SIZE * 4, SIZE * 2), (0, 0, 0, 0))
    for i, s in enumerate(shots):
        im = Image.open(io.BytesIO(base64.b64decode(s['png'].split(',')[1]))).convert('RGBA')
        sheet.paste(im, ((i % 4) * SIZE, (i // 4) * SIZE))
    sheet.save(OUT, quality=90, method=6)

    def floats(v):
        return ', '.join(f'{x:.4f}f' for x in v)

    # углы на экране (вверх — плюс), по ним игра выбирает кадр
    import math
    angles = [math.degrees(math.atan2(s['mid'][1] - s['tip'][1], s['tip'][0] - s['mid'][0])) for s in shots]
    with open(KT, 'w') as f:
        f.write('package com.example.ui.screens\n\n'
                '// Файл сделан tools/alien_model/bake_fire.py — руками не править.\n'
                '// Точки даны в долях стороны кадра fz_zelik (4×2 кадра по ' + str(SIZE) + ' px).\n'
                'internal object FireZelikFrames {\n'
                f'    const val SIZE = {SIZE}\n'
                f'    val angle = floatArrayOf({floats(angles)})\n'
                f'    val tipU = floatArrayOf({floats(s["tip"][0] for s in shots)})\n'
                f'    val tipV = floatArrayOf({floats(s["tip"][1] for s in shots)})\n'
                f'    const val MID_U = {shots[3]["mid"][0]:.4f}f\n'
                f'    const val MID_V = {shots[3]["mid"][1]:.4f}f\n'
                f'    const val HOSE_U = {shots[3]["hose"][0]:.4f}f\n'
                f'    const val HOSE_V = {shots[3]["hose"][1]:.4f}f\n'
                f'    const val GROUND_V = {shots[3]["ground"][1]:.4f}f\n'
                '}\n')
    print(open(KT).read())


if __name__ == '__main__':
    main()
