#!/usr/bin/env python3
"""Сборка заставки, логотипа и иконки приложения «Детская площадка».

Полная сборка:
    python3 tools/intro_logo/build.py <папка с исходниками>
    Кадры заставки: cradle.jpg, assembly.jpg, final.jpg.

Только логотип и launcher icons:
    python3 tools/intro_logo/build.py <папка с исходниками> --brand-only
    Новые исходники: detskaya_ploshchadka_logo.png (RGBA) и puzik_app_icon.png.

Старый logo_cutout.jpg поддерживается как fallback, чтобы не ломать прежний процесс.
"""
import os
import sys
from PIL import Image, ImageFilter, ImageDraw

ARGS = [arg for arg in sys.argv[1:] if arg != "--brand-only"]
BRAND_ONLY = "--brand-only" in sys.argv[1:]
if not ARGS:
    raise SystemExit("Укажите папку с исходными изображениями")
SRC = ARGS[0]
RES = os.path.join(os.path.dirname(os.path.abspath(__file__)), "../../app/src/main/res")
NODPI = os.path.join(RES, "drawable-nodpi")
os.makedirs(NODPI, exist_ok=True)


def load_rgb(name):
    return Image.open(os.path.join(SRC, name)).convert("RGB")


def save_webp(image, output, quality=88):
    image.save(os.path.join(NODPI, output + ".webp"), "WEBP", quality=quality, method=6)
    print(output, image.size)


# --- кадры заставки; частицы, переходы и тайминг анимирует IntroScreen.kt ---
if not BRAND_ONLY:
    for name, out, width in (("cradle.jpg", "intro_cradle", 1024), ("assembly.jpg", "intro_assembly", 1024), ("final.jpg", "intro_final", 1024)):
        im = load_rgb(name)
        if im.width != width:
            im = im.resize((width, round(im.height * width / im.width)), Image.Resampling.LANCZOS)
        save_webp(im, out, quality=82)

# --- самостоятельный брендовый логотип с настоящей альфа-прозрачностью ---
logo_path = os.path.join(SRC, "detskaya_ploshchadka_logo.png")
if os.path.exists(logo_path):
    logo = Image.open(logo_path).convert("RGBA")
    alpha = logo.getchannel("A")
    bounds = alpha.point(lambda value: 255 if value > 8 else 0).getbbox()
    if bounds:
        # Keep breathing room around the tree and character feet; a tight alpha
        # crop made Teddy look clipped against the bottom edge in the app.
        pad = round(max(logo.size) * 0.04)
        bounds = (max(0, bounds[0] - pad), max(0, bounds[1] - pad),
                  min(logo.width, bounds[2] + pad), min(logo.height, bounds[3] + pad))
        logo = logo.crop(bounds)
    alpha = logo.getchannel("A").point(lambda value: 0 if value <= 8 else value)
    logo.putalpha(alpha)
    logo.thumbnail((1536, 1536), Image.Resampling.LANCZOS)
    save_webp(logo, "brand_logo", quality=92)
elif BRAND_ONLY:
    raise SystemExit("В папке нет detskaya_ploshchadka_logo.png")

C = 432
SAFE = 0.72  # 3D-персонаж остаётся в центральной safe area adaptive icon

# Облачное голубое небо для прозрачного adaptive foreground и старых лаунчеров.
bg = Image.new("RGB", (C, C))
px = bg.load()
for y in range(C):
    t = y / (C - 1)
    r = int(0x7E + (0xCF - 0x7E) * t)
    g = int(0xC4 + (0xEC - 0xC4) * t)
    b = int(0xF5 + (0xFF - 0xF5) * t)
    for x in range(C):
        px[x, y] = (r, g, b)
cloud = Image.new("L", (C, C), 0)
draw = ImageDraw.Draw(cloud)
for cx, cy, radius in ((90, 120, 46), (340, 90, 38), (110, 360, 30)):
    for dx, dy, k in ((0, 0, 1.0), (radius * .8, -radius * .2, .8), (radius * 1.5, 0, .9)):
        draw.ellipse((cx + dx - radius * k, cy + dy - radius * k,
                      cx + dx + radius * k, cy + dy + radius * k), fill=255)
cloud = cloud.filter(ImageFilter.GaussianBlur(2)).point(lambda value: int(value * 0.55))
bg.paste(Image.new("RGB", (C, C), (255, 255, 255)), (0, 0), cloud)
bg.save(os.path.join(NODPI, "ic_launcher_bg.png"))

icon_path = os.path.join(SRC, "puzik_app_icon.png")
if os.path.exists(icon_path):
    # Прозрачный рендер обновлённого GLB Пузика; слой фона строится отдельно ниже.
    icon = Image.open(icon_path).convert("RGBA").resize((C, C), Image.Resampling.LANCZOS)
    foreground = icon
    foreground.save(os.path.join(NODPI, "ic_launcher_fg.png"))

    # Themed icon: силуэт того же обновлённого 3D-маскота, без текстуры и надписей.
    pose = icon.copy()
    bounds = pose.getchannel("A").getbbox()
    if not bounds:
        raise SystemExit("Idle-кадр Пузика пуст")
    pose = pose.crop(bounds)
    side = int(C * SAFE)
    scale = min(side / pose.width, side / pose.height)
    pose = pose.resize((max(1, round(pose.width * scale)), max(1, round(pose.height * scale))), Image.Resampling.LANCZOS)
    mono = Image.new("RGBA", (C, C), (0, 0, 0, 0))
    silhouette = Image.new("RGBA", pose.size, (255, 255, 255, 0))
    silhouette.putalpha(pose.getchannel("A"))
    mono.alpha_composite(silhouette, ((C - pose.width) // 2, (C - pose.height) // 2))
    mono.save(os.path.join(NODPI, "ic_launcher_mono.png"))
    print("launcher foreground: Puzik", icon.size)
else:
    # Старый процесс: выделение жёлтого пельмешка из logo_cutout.jpg.
    import numpy as np
    from scipy import ndimage as ndi
    im = load_rgb("logo_cutout.jpg")
    crop = im.crop((330, 610, 700, 930))
    hsv = np.asarray(crop.convert("HSV")).astype(np.float32)
    hue, sat, val = hsv[..., 0] * 360 / 255, hsv[..., 1] / 255, hsv[..., 2] / 255
    body = (hue > 28) & (hue < 58) & (sat > 0.3) & (val > 0.72)
    body = ndi.binary_closing(body, iterations=6)
    labels, count = ndi.label(body)
    if count == 0:
        raise SystemExit("Не найден персонаж в logo_cutout.jpg")
    sizes = ndi.sum(body, labels, range(1, count + 1))
    body = ndi.binary_fill_holes(labels == (1 + int(np.argmax(sizes))))
    core = ndi.binary_opening(body, iterations=12)
    body = ndi.binary_dilation(body & ndi.binary_dilation(core, iterations=14), iterations=1)
    body = ndi.binary_fill_holes(ndi.binary_opening(body, iterations=3))
    widths = body.sum(axis=1)
    top = int(np.argmax(widths >= 40))
    body[:top, :] = False
    alpha = Image.fromarray((body * 255).astype(np.uint8)).filter(ImageFilter.GaussianBlur(1.6))
    ys, xs = np.nonzero(body)
    if not len(xs):
        raise SystemExit("Персонаж пуст после выделения")
    bounds = (xs.min(), ys.min(), xs.max() + 1, ys.max() + 1)
    source = crop.convert("RGBA")
    source.putalpha(alpha)
    mascot = source.crop(bounds)
    side = int(C * SAFE)
    scale = min(side / mascot.width, side / mascot.height)
    mascot = mascot.resize((max(1, round(mascot.width * scale)), max(1, round(mascot.height * scale))), Image.Resampling.LANCZOS)
    foreground = Image.new("RGBA", (C, C), (0, 0, 0, 0))
    foreground.alpha_composite(mascot, ((C - mascot.width) // 2, (C - mascot.height) // 2 + 6))
    foreground.save(os.path.join(NODPI, "ic_launcher_fg.png"))
    mono = Image.new("RGBA", (C, C), (0, 0, 0, 0))
    mask = Image.new("RGBA", mascot.size, (255, 255, 255, 0))
    mask.putalpha(mascot.getchannel("A"))
    mono.alpha_composite(mask, ((C - mascot.width) // 2, (C - mascot.height) // 2 + 6))
    mono.save(os.path.join(NODPI, "ic_launcher_mono.png"))
    print("launcher foreground: legacy cutout", bounds)

# Legacy Android launchers: same Puzik illustration in round and rounded-square masks.
full = bg.convert("RGBA")
full.alpha_composite(foreground)
for density, pixels in (("mdpi", 48), ("hdpi", 72), ("xhdpi", 96), ("xxhdpi", 144), ("xxxhdpi", 192)):
    big = full.resize((pixels * 4, pixels * 4), Image.Resampling.LANCZOS)
    for filename, shape in (("ic_launcher.png", "round_rect"), ("ic_launcher_round.png", "circle")):
        mask = Image.new("L", big.size, 0)
        draw = ImageDraw.Draw(mask)
        if shape == "circle":
            draw.ellipse((0, 0, big.width - 1, big.height - 1), fill=255)
        else:
            draw.rounded_rectangle((0, 0, big.width - 1, big.height - 1), radius=int(big.width * 0.18), fill=255)
        output = big.copy()
        output.putalpha(mask)
        output.resize((pixels, pixels), Image.Resampling.LANCZOS).save(os.path.join(RES, f"mipmap-{density}", filename))
print("Логотип и launcher-иконки готовы")
