#!/usr/bin/env python3
"""Render transparent brand/logo and Puzik icon PNGs from the local intro GLBs.

Requires Playwright Python plus a local Chromium with WebGL/SwiftShader. This serves only
app/src/main/assets from localhost; the page itself has no external network dependencies.
After this script, run: python3 tools/intro_logo/build.py tools/intro_logo/generated --brand-only
"""
from __future__ import annotations

from functools import partial
from http.server import SimpleHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path
import shutil
import threading

import numpy as np
from PIL import Image
from playwright.sync_api import sync_playwright

ROOT = Path(__file__).resolve().parents[2]
ASSETS = ROOT / "app/src/main/assets"
OUTPUT = ROOT / "tools/intro_logo/generated"
MATTE = np.array([255.0, 0.0, 255.0], dtype=np.float32)


def remove_matte(capture: Path, output: Path) -> None:
    """Recover straight-alpha pixels from an opaque magenta-matte render."""
    rgb = np.asarray(Image.open(capture).convert("RGB"), dtype=np.float32)
    corners = np.array([rgb[y, x] for x, y in ((0, 0), (rgb.shape[1] - 1, 0), (0, rgb.shape[0] - 1), (rgb.shape[1] - 1, rgb.shape[0] - 1))])
    if np.max(np.abs(corners - MATTE)) > 4:
        raise RuntimeError(f"Capture is not on the expected opaque matte: {corners.astype(int).tolist()}")
    # A single-channel delta is not an alpha estimate: opaque green or pale
    # pixels can differ from magenta by much less than 255 and get oversaturated.
    # Use magenta distance only to key edge pixels; preserve opaque source RGB.
    delta = rgb - MATTE
    distance = np.max(np.abs(delta), axis=2)
    alpha = np.clip((distance - 4.0) / 76.0, 0.0, 1.0)
    visible = alpha > (8.0 / 255.0)
    straight = np.zeros_like(rgb)
    straight[visible] = (rgb[visible] - MATTE * (1.0 - alpha[visible, None])) / alpha[visible, None]
    straight = np.clip(straight, 0.0, 255.0).astype(np.uint8)
    rgba = np.dstack((straight, np.round(alpha * 255.0).astype(np.uint8)))
    Image.fromarray(rgba, "RGBA").save(output)
    capture.unlink()


def render(browser, base_url: str, mode: str, size: tuple[int, int], out: Path) -> None:
    page = browser.new_page(viewport={"width": size[0], "height": size[1]}, device_scale_factor=1)
    errors: list[str] = []
    page.on("pageerror", lambda error: errors.append(str(error)))
    with page.expect_console_message(predicate=lambda message: message.text == "INTRO_RENDER_READY", timeout=120_000):
        page.goto(f"{base_url}/intro/index.html?render={mode}", wait_until="domcontentloaded")
    capture = out.with_name(f"{out.stem}.capture.png")
    page.screenshot(path=str(capture), omit_background=False, animations="disabled")
    page.close()
    if errors:
        raise RuntimeError(f"{mode} render failed: {'; '.join(errors)}")
    remove_matte(capture, out)
    print(f"Rendered {mode}: {out} ({size[0]}x{size[1]})", flush=True)


def main() -> None:
    chromium = shutil.which("chromium") or shutil.which("chromium-browser") or shutil.which("google-chrome")
    if not chromium:
        raise SystemExit("Chromium is required (install it locally; this script does not download a browser)")
    OUTPUT.mkdir(parents=True, exist_ok=True)
    server = ThreadingHTTPServer(("127.0.0.1", 0), partial(SimpleHTTPRequestHandler, directory=str(ASSETS)))
    thread = threading.Thread(target=server.serve_forever, daemon=True)
    thread.start()
    base_url = f"http://127.0.0.1:{server.server_address[1]}"
    try:
        with sync_playwright() as p:
            browser = p.chromium.launch(
                executable_path=chromium,
                headless=True,
                args=[
                    "--no-sandbox", "--disable-dev-shm-usage", "--enable-webgl",
                    "--ignore-gpu-blocklist", "--use-gl=angle", "--use-angle=swiftshader",
                ],
            )
            try:
                render(browser, base_url, "logo", (1536, 1024), OUTPUT / "detskaya_ploshchadka_logo.png")
                render(browser, base_url, "icon", (1024, 1024), OUTPUT / "puzik_app_icon.png")
            finally:
                browser.close()
    finally:
        server.shutdown()
        server.server_close()


if __name__ == "__main__":
    main()
