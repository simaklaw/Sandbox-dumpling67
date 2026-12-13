"""Печёт спрайт-листы боссов «Зелика» из GLB (Meshy): boss_<имя>.webp — 6 поз (3×2) по 480 px в высоту, прозрачный фон.
Позы: 0 стоит, 1/2 шаг, 3 замах (руки вверх), 4 удар, 5 рывок; одинаковая рамка у всех, ступни на нижней кромке.

Исходные модели (десятки МБ) в репозиторий не кладём: путь к ним передаётся аргументом.
Запуск: python3 tools/boss_models/bake.py <папка_с_glb> <папка_node_modules_с_three@0.160>
Нужны playwright (chromium) и Pillow. Результат: app/src/main/res/drawable-nodpi/boss_golem.webp, boss_knight.webp.
"""
import http.server, os, socketserver, sys, threading, io, base64
from pathlib import Path
from PIL import Image
from playwright.sync_api import sync_playwright

HERE = Path(__file__).parent
OUT = HERE.parent.parent / "app/src/main/res/drawable-nodpi"
# (файл GLB, поворот вокруг вертикали (°), имя результата)
MODELS = [
    ("meshy-model-2026-11-26T02-57-50-761Z.glb", 28, "boss_golem", "golem"),
    ("meshy-model-2026-11-26T02-59-37-155Z.glb", 40, "boss_knight", "knight"),
]
CELL_H = 480

def main():
    glb_dir = Path(sys.argv[1]).resolve()
    nm = Path(sys.argv[2]).resolve()
    root = HERE
    class H(http.server.SimpleHTTPRequestHandler):
        def translate_path(self, p):
            p = p.split("?")[0]
            if p.startswith("/glb/"): return str(glb_dir / p[5:])
            if p.startswith("/node_modules/"): return str(nm / p[len("/node_modules/"):])
            return str(root / p.lstrip("/"))
        def log_message(self, *a): pass
    socketserver.TCPServer.allow_reuse_address = True
    srv = socketserver.TCPServer(("127.0.0.1", 0), H)
    threading.Thread(target=srv.serve_forever, daemon=True).start()
    with sync_playwright() as pw:
        b = pw.chromium.launch(args=["--use-gl=swiftshader", "--enable-unsafe-swiftshader", "--ignore-gpu-blocklist"])
        for f, yaw, name, kind in MODELS:
            pg = b.new_page(viewport={"width": 1024, "height": 1024})
            pg.goto(f"http://127.0.0.1:{srv.server_address[1]}/bake.html?f={f}&yaw={yaw}&kind={kind}")
            pg.wait_for_function("window.DONE", timeout=180000)
            err = pg.evaluate("window.ERR || ''")
            if err: raise SystemExit(err)
            frames = [Image.open(io.BytesIO(base64.b64decode(u.split(",")[1]))).convert("RGBA") for u in pg.evaluate("window.FRAMES")]
            # общая рамка по всем позам: масштаб и положение ступней у кадров одинаковы
            bb = [im.getbbox() for im in frames]
            box = (min(x[0] for x in bb), min(x[1] for x in bb), max(x[2] for x in bb), max(x[3] for x in bb))
            k = CELL_H / (box[3] - box[1])
            cw = round((box[2] - box[0]) * k)
            sheet = Image.new("RGBA", (cw * 3, CELL_H * 2), (0, 0, 0, 0))
            for i, im in enumerate(frames):
                cell = im.crop(box).resize((cw, CELL_H), Image.LANCZOS)
                sheet.alpha_composite(cell, ((i % 3) * cw, (i // 3) * CELL_H))
            sheet.save(OUT / f"{name}.webp", "WEBP", quality=86, method=6)
            print(name, "cell", cw, "x", CELL_H, (OUT / f"{name}.webp").stat().st_size)
            pg.close()
        b.close()

main()
