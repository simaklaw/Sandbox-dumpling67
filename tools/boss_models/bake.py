"""Печёт спрайты боссов «Зелика» из GLB (Meshy): boss_<имя>.webp высотой 512 px (ширина по пропорциям), прозрачный фон.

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
    ("meshy-model-2026-11-26T02-57-50-761Z.glb", 28, "boss_golem"),
    ("meshy-model-2026-11-26T02-59-37-155Z.glb", 40, "boss_knight"),
]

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
        for f, yaw, name in MODELS:
            pg = b.new_page(viewport={"width": 1024, "height": 1024})
            pg.goto(f"http://127.0.0.1:{srv.server_address[1]}/bake.html?f={f}&yaw={yaw}")
            pg.wait_for_function("window.DONE", timeout=120000)
            png = pg.locator("canvas").screenshot(omit_background=True)
            im = Image.open(io.BytesIO(png)).convert("RGBA")
            bbox = im.getbbox()
            im = im.crop(bbox)
            k = 512 / im.height  # высота всегда 512, ширина по пропорциям модели
            sq = im.resize((max(1, round(im.width * k)), 512), Image.LANCZOS)
            sq.save(OUT / f"{name}.webp", "WEBP", quality=88, method=6)
            print(name, bbox, (OUT / f"{name}.webp").stat().st_size)
            pg.close()
        b.close()

main()
