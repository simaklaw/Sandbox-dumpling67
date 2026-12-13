"""Печёт статичные спрайты из GLB (Meshy) для заставки и комнат: <имя>.webp высотой 512 px, прозрачный фон.

GLB в репозиторий не кладём. Запуск: python3 tools/scene_models/bake.py <папка_с_glb> <node_modules_с_three@0.160>
Результат: app/src/main/res/drawable-nodpi/sc_*.webp.
"""
import http.server, io, socketserver, sys, threading
from pathlib import Path
from PIL import Image
from playwright.sync_api import sync_playwright

HERE = Path(__file__).parent
OUT = HERE.parent.parent / "app/src/main/res/drawable-nodpi"
# (файл GLB, поворот вокруг вертикали °, наклон камеры °, имя результата)
MODELS = [
    ("meshy-model-2026-11-26T02-44-29-997Z.glb", 0, 0, "sc_teddy"),
    ("meshy-model-2026-11-26T02-45-01-447Z.glb", 0, 0, "sc_dumpling_gold"),
    ("meshy-model-2026-11-26T02-46-25-480Z.glb", 0, 0, "sc_dumpling_pelmen"),
    ("meshy-model-2026-11-26T02-45-35-288Z.glb", 0, 0, "sc_crib"),
    ("meshy-model-2026-11-26T02-46-08-517Z.glb", 0, 0, "sc_island"),
    ("meshy-model-2026-11-26T02-51-31-007Z.glb", 0, 0, "sc_alien_funny"),
    ("meshy-model-2026-11-26T02-52-58-097Z.glb", 0, 0, "sc_grass"),
]

def main():
    glb_dir = Path(sys.argv[1]).resolve(); nm = Path(sys.argv[2]).resolve()
    class H(http.server.SimpleHTTPRequestHandler):
        def translate_path(self, p):
            p = p.split("?")[0]
            if p.startswith("/glb/"): return str(glb_dir / p[5:])
            if p.startswith("/node_modules/"): return str(nm / p[len("/node_modules/"):])
            return str(HERE / p.lstrip("/"))
        def log_message(self, *a): pass
    socketserver.TCPServer.allow_reuse_address = True
    srv = socketserver.TCPServer(("127.0.0.1", 0), H)
    threading.Thread(target=srv.serve_forever, daemon=True).start()
    only = set(sys.argv[3:])
    with sync_playwright() as pw:
        b = pw.chromium.launch(args=["--use-gl=swiftshader", "--enable-unsafe-swiftshader", "--ignore-gpu-blocklist"])
        for f, yaw, pitch, name in MODELS:
            if only and name not in only: continue
            pg = b.new_page(viewport={"width": 1024, "height": 1024})
            pg.goto(f"http://127.0.0.1:{srv.server_address[1]}/bake.html?f={f}&yaw={yaw}&pitch={pitch}")
            pg.wait_for_function("window.DONE", timeout=240000)
            err = pg.evaluate("window.ERR || ''")
            if err: raise SystemExit(err)
            im = Image.open(io.BytesIO(pg.locator("canvas").screenshot(omit_background=True))).convert("RGBA")
            im = im.crop(im.getbbox())
            k = 512 / im.height
            im = im.resize((max(1, round(im.width * k)), 512), Image.LANCZOS)
            im.save(OUT / f"{name}.webp", "WEBP", quality=88, method=6)
            print(name, im.size, (OUT / f"{name}.webp").stat().st_size)
            pg.close()
        b.close()

main()
