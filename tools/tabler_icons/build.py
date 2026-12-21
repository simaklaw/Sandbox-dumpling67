#!/usr/bin/env python3
"""Собирает app/src/main/java/com/example/shared/TablerIcons.kt из SVG в tools/tabler_icons/svg/.

Иконки — Tabler Icons (MIT, https://github.com/tabler/tabler-icons), стиль outline, сетка 24×24, обводка 2 px.
Чтобы добавить иконку: положить `<имя>.svg` из `icons/outline/` в svg/, дописать имя в ICONS и запустить скрипт.
Используются только элементы <path>.
"""
import re, pathlib, sys
ROOT = pathlib.Path(__file__).parent
ICONS = {  # имя файла -> имя свойства Kotlin
    "settings": "Settings", "lock": "Lock", "music": "Music", "music-off": "MusicOff",
    "volume": "Volume", "volume-off": "VolumeOff", "shopping-cart": "Cart",
    "device-mobile-vibration": "Vibration", "microphone": "Microphone", "refresh": "Refresh",
    "info-circle": "Info", "bulb": "Bulb", "leaf": "Leaf", "trash": "Trash", "shield-lock": "ShieldLock", "star": "Star",
    "heart": "Heart", "coin": "Coin", "flower": "Flower", "alien": "Alien", "flame": "Flame", "ghost-2": "Ghost",
    "gift": "Gift", "trophy": "Trophy", "run": "Run", "bomb": "Bomb", "flip-vertical": "FlipVertical",
    "ruler": "Ruler", "shield": "Shield", "bolt": "Bolt", "home": "Home", "book": "Book", "magnet": "Magnet",
    "rocket": "Rocket", "fish": "Fish", "rainbow": "Rainbow", "x": "Close", "sparkles": "Sparkles", "confetti": "Confetti", "arrow-down": "ArrowDown",
    "phone": "Phone", "phone-end": "PhoneEnd", "palette": "Palette", "player-pause": "PlayerPause", "player-play": "PlayerPlay",
}
# иконки с собственными цветами (рисуются с tint = Color.Unspecified): имя файла -> (заливка, контур)
COLORED = {"star": ("0xFFFFC83D", "0xFF5A3A26")}
# залитые иконки (контурная версия у Tabler нечитаема в маленьком размере): чёрная заливка + чёрный контур, Icon(tint) красит целиком
FILLED = {"player-pause", "player-play"}
out = ['''package com.example.shared

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

// ФАЙЛ СГЕНЕРИРОВАН tools/tabler_icons/build.py — руками не править.
// Tabler Icons, лицензия MIT (https://github.com/tabler/tabler-icons). Цвет задаётся через Icon(tint = ...).

private fun tabler(name: String, vararg paths: String, fill: Color? = null, stroke: Color = Color.Black): ImageVector =
    ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply {
        for (d in paths) {
            addPath(
                pathData = PathParser().parsePathString(d).toNodes(),
                fill = fill?.let { SolidColor(it) },
                stroke = SolidColor(stroke),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            )
        }
    }.build()

object TablerIcons {''']
for f, prop in ICONS.items():
    svg = (ROOT / "svg" / f"{f}.svg").read_text(encoding="utf-8")
    ds = re.findall(r'<path\s+d="([^"]+)"', svg)
    if not ds or re.search(r'<(circle|rect|line|polyline|polygon|ellipse)\b', svg):
        sys.exit(f"{f}: неподдерживаемые элементы или нет path")
    # служебный «пустой» путь Tabler (M0 0h24v24H0z, stroke none) пропускаем
    ds = [d for d in ds if d.strip() != "M0 0h24v24H0z"]
    args = ",\n            ".join('"%s"' % d for d in ds)
    extra = ""
    if f in COLORED:
        extra = f",\n            fill = Color({COLORED[f][0]}),\n            stroke = Color({COLORED[f][1]})"
    elif f in FILLED:
        extra = ",\n            fill = Color.Black"
    out.append(f'    val {prop}: ImageVector by lazy {{\n        tabler(\n            "{prop}",\n            {args}{extra}\n        )\n    }}')
out.append("}\n")
dest = ROOT.parents[1] / "app/src/main/java/com/example/shared/TablerIcons.kt"
dest.write_text("\n".join(out), encoding="utf-8")
print("ok", len(ICONS), dest)
