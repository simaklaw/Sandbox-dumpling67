package com.example.shared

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

object TablerIcons {
    val Settings: ImageVector by lazy {
        tabler(
            "Settings",
            "M10.325 4.317c.426 -1.756 2.924 -1.756 3.35 0a1.724 1.724 0 0 0 2.573 1.066c1.543 -.94 3.31 .826 2.37 2.37a1.724 1.724 0 0 0 1.065 2.572c1.756 .426 1.756 2.924 0 3.35a1.724 1.724 0 0 0 -1.066 2.573c.94 1.543 -.826 3.31 -2.37 2.37a1.724 1.724 0 0 0 -2.572 1.065c-.426 1.756 -2.924 1.756 -3.35 0a1.724 1.724 0 0 0 -2.573 -1.066c-1.543 .94 -3.31 -.826 -2.37 -2.37a1.724 1.724 0 0 0 -1.065 -2.572c-1.756 -.426 -1.756 -2.924 0 -3.35a1.724 1.724 0 0 0 1.066 -2.573c-.94 -1.543 .826 -3.31 2.37 -2.37c1 .608 2.296 .07 2.572 -1.065",
            "M9 12a3 3 0 1 0 6 0a3 3 0 0 0 -6 0"
        )
    }
    val Lock: ImageVector by lazy {
        tabler(
            "Lock",
            "M5 13a2 2 0 0 1 2 -2h10a2 2 0 0 1 2 2v6a2 2 0 0 1 -2 2h-10a2 2 0 0 1 -2 -2v-6",
            "M11 16a1 1 0 1 0 2 0a1 1 0 0 0 -2 0",
            "M8 11v-4a4 4 0 1 1 8 0v4"
        )
    }
    val Music: ImageVector by lazy {
        tabler(
            "Music",
            "M3 17a3 3 0 1 0 6 0a3 3 0 0 0 -6 0",
            "M13 17a3 3 0 1 0 6 0a3 3 0 0 0 -6 0",
            "M9 17v-13h10v13",
            "M9 8h10"
        )
    }
    val MusicOff: ImageVector by lazy {
        tabler(
            "MusicOff",
            "M3 17a3 3 0 1 0 6 0a3 3 0 1 0 -6 0",
            "M14.42 14.45a3 3 0 1 0 4.138 4.119",
            "M9 17v-8m0 -4v-1h10v11",
            "M12 8h7",
            "M3 3l18 18"
        )
    }
    val Volume: ImageVector by lazy {
        tabler(
            "Volume",
            "M15 8a5 5 0 0 1 0 8",
            "M17.7 5a9 9 0 0 1 0 14",
            "M6 15h-2a1 1 0 0 1 -1 -1v-4a1 1 0 0 1 1 -1h2l3.5 -4.5a.8 .8 0 0 1 1.5 .5v14a.8 .8 0 0 1 -1.5 .5l-3.5 -4.5"
        )
    }
    val VolumeOff: ImageVector by lazy {
        tabler(
            "VolumeOff",
            "M15 8a5 5 0 0 1 1.912 4.934m-1.377 2.602a5 5 0 0 1 -.535 .464",
            "M17.7 5a9 9 0 0 1 2.362 11.086m-1.676 2.299a9 9 0 0 1 -.686 .615",
            "M9.069 5.054l.431 -.554a.8 .8 0 0 1 1.5 .5v2m0 4v8a.8 .8 0 0 1 -1.5 .5l-3.5 -4.5h-2a1 1 0 0 1 -1 -1v-4a1 1 0 0 1 1 -1h2l1.294 -1.664",
            "M3 3l18 18"
        )
    }
    val Cart: ImageVector by lazy {
        tabler(
            "Cart",
            "M4 19a2 2 0 1 0 4 0a2 2 0 1 0 -4 0",
            "M15 19a2 2 0 1 0 4 0a2 2 0 1 0 -4 0",
            "M17 17h-11v-14h-2",
            "M6 5l14 1l-1 7h-13"
        )
    }
    val Vibration: ImageVector by lazy {
        tabler(
            "Vibration",
            "M3 5a2 2 0 0 1 2 -2h8a2 2 0 0 1 2 2v14a2 2 0 0 1 -2 2h-8a2 2 0 0 1 -2 -2l0 -14",
            "M8 4l2 0",
            "M9 17l0 .01",
            "M21 6l-2 3l2 3l-2 3l2 3"
        )
    }
    val Microphone: ImageVector by lazy {
        tabler(
            "Microphone",
            "M9 5a3 3 0 0 1 3 -3a3 3 0 0 1 3 3v5a3 3 0 0 1 -3 3a3 3 0 0 1 -3 -3l0 -5",
            "M5 10a7 7 0 0 0 14 0",
            "M8 21l8 0",
            "M12 17l0 4"
        )
    }
    val Refresh: ImageVector by lazy {
        tabler(
            "Refresh",
            "M20 11a8.1 8.1 0 0 0 -15.5 -2m-.5 -4v4h4",
            "M4 13a8.1 8.1 0 0 0 15.5 2m.5 4v-4h-4"
        )
    }
    val Info: ImageVector by lazy {
        tabler(
            "Info",
            "M3 12a9 9 0 1 0 18 0a9 9 0 0 0 -18 0",
            "M12 9h.01",
            "M11 12h1v4h1"
        )
    }
    val Bulb: ImageVector by lazy {
        tabler(
            "Bulb",
            "M3 12h1m8 -9v1m8 8h1m-15.4 -6.4l.7 .7m12.1 -.7l-.7 .7",
            "M9 16a5 5 0 1 1 6 0a3.5 3.5 0 0 0 -1 3a2 2 0 0 1 -4 0a3.5 3.5 0 0 0 -1 -3",
            "M9.7 17l4.6 0"
        )
    }
    val Leaf: ImageVector by lazy {
        tabler(
            "Leaf",
            "M5 21c.5 -4.5 2.5 -8 7 -10",
            "M9 18c6.218 0 10.5 -3.288 11 -12v-2h-4.014c-9 0 -11.986 4 -12 9c0 1 0 3 2 5h3l.014 0"
        )
    }
    val Trash: ImageVector by lazy {
        tabler(
            "Trash",
            "M4 7l16 0",
            "M10 11l0 6",
            "M14 11l0 6",
            "M5 7l1 12a2 2 0 0 0 2 2h8a2 2 0 0 0 2 -2l1 -12",
            "M9 7v-3a1 1 0 0 1 1 -1h4a1 1 0 0 1 1 1v3"
        )
    }
    val ShieldLock: ImageVector by lazy {
        tabler(
            "ShieldLock",
            "M12 3a12 12 0 0 0 8.5 3a12 12 0 0 1 -8.5 15a12 12 0 0 1 -8.5 -15a12 12 0 0 0 8.5 -3",
            "M11 11a1 1 0 1 0 2 0a1 1 0 1 0 -2 0",
            "M12 12l0 2.5"
        )
    }
    val Star: ImageVector by lazy {
        tabler(
            "Star",
            "M12 17.75l-6.172 3.245l1.179 -6.873l-5 -4.867l6.9 -1l3.086 -6.253l3.086 6.253l6.9 1l-5 4.867l1.179 6.873l-6.158 -3.245",
            fill = Color(0xFFFFC83D),
            stroke = Color(0xFF5A3A26)
        )
    }
    val Heart: ImageVector by lazy {
        tabler(
            "Heart",
            "M19.5 12.572l-7.5 7.428l-7.5 -7.428a5 5 0 1 1 7.5 -6.566a5 5 0 1 1 7.5 6.572"
        )
    }
    val Coin: ImageVector by lazy {
        tabler(
            "Coin",
            "M3 12a9 9 0 1 0 18 0a9 9 0 1 0 -18 0",
            "M14.8 9a2 2 0 0 0 -1.8 -1h-2a2 2 0 1 0 0 4h2a2 2 0 1 1 0 4h-2a2 2 0 0 1 -1.8 -1",
            "M12 7v10"
        )
    }
    val Flower: ImageVector by lazy {
        tabler(
            "Flower",
            "M9 12a3 3 0 1 0 6 0a3 3 0 1 0 -6 0",
            "M12 2a3 3 0 0 1 3 3c0 .562 -.259 1.442 -.776 2.64l-.724 1.36l1.76 -1.893c.499 -.6 .922 -1 1.27 -1.205a2.968 2.968 0 0 1 4.07 1.099a3.011 3.011 0 0 1 -1.09 4.098c-.374 .217 -.99 .396 -1.846 .535l-2.664 .366l2.4 .326c1 .145 1.698 .337 2.11 .576a3.011 3.011 0 0 1 1.09 4.098a2.968 2.968 0 0 1 -4.07 1.098c-.348 -.202 -.771 -.604 -1.27 -1.205l-1.76 -1.893l.724 1.36c.516 1.199 .776 2.079 .776 2.64a3 3 0 0 1 -6 0c0 -.562 .259 -1.442 .776 -2.64l.724 -1.36l-1.76 1.893c-.499 .601 -.922 1 -1.27 1.205a2.968 2.968 0 0 1 -4.07 -1.098a3.011 3.011 0 0 1 1.09 -4.098c.374 -.218 .99 -.396 1.846 -.536l2.664 -.366l-2.4 -.325c-1 -.145 -1.698 -.337 -2.11 -.576a3.011 3.011 0 0 1 -1.09 -4.099a2.968 2.968 0 0 1 4.07 -1.099c.348 .203 .771 .604 1.27 1.205l1.76 1.894c-1 -2.292 -1.5 -3.625 -1.5 -4a3 3 0 0 1 3 -3"
        )
    }
    val Alien: ImageVector by lazy {
        tabler(
            "Alien",
            "M11 17a2.5 2.5 0 0 0 2 0",
            "M12 3c-4.664 0 -7.396 2.331 -7.862 5.595a11.816 11.816 0 0 0 2 8.592a10.777 10.777 0 0 0 3.199 3.064c1.666 1 3.664 1 5.33 0a10.777 10.777 0 0 0 3.199 -3.064a11.89 11.89 0 0 0 2 -8.592c-.466 -3.265 -3.198 -5.595 -7.862 -5.595l-.004 0",
            "M8 11l2 2",
            "M16 11l-2 2"
        )
    }
    val Flame: ImageVector by lazy {
        tabler(
            "Flame",
            "M12 10.941c2.333 -3.308 .167 -7.823 -1 -8.941c0 3.395 -2.235 5.299 -3.667 6.706c-1.43 1.408 -2.333 3.294 -2.333 5.588c0 3.704 3.134 6.706 7 6.706c3.866 0 7 -3.002 7 -6.706c0 -1.712 -1.232 -4.403 -2.333 -5.588c-2.084 3.353 -3.257 3.353 -4.667 2.235"
        )
    }
    val Ghost: ImageVector by lazy {
        tabler(
            "Ghost",
            "M10 9h.01",
            "M14 9h.01",
            "M12 3a7 7 0 0 1 7 7v1l1 0a2 2 0 1 1 0 4l-1 0v3l2 3h-10a6 6 0 0 1 -6 -5.775l0 -.226l-1 0a2 2 0 0 1 0 -4l1 0v-1a7 7 0 0 1 7 -7l0 .001",
            "M11 14h2a1 1 0 0 0 -2 0"
        )
    }
    val Gift: ImageVector by lazy {
        tabler(
            "Gift",
            "M3 9a1 1 0 0 1 1 -1h16a1 1 0 0 1 1 1v2a1 1 0 0 1 -1 1h-16a1 1 0 0 1 -1 -1l0 -2",
            "M12 8l0 13",
            "M19 12v7a2 2 0 0 1 -2 2h-10a2 2 0 0 1 -2 -2v-7",
            "M7.5 8a2.5 2.5 0 0 1 0 -5a4.8 8 0 0 1 4.5 5a4.8 8 0 0 1 4.5 -5a2.5 2.5 0 0 1 0 5"
        )
    }
    val Trophy: ImageVector by lazy {
        tabler(
            "Trophy",
            "M8 21l8 0",
            "M12 17l0 4",
            "M7 4l10 0",
            "M17 4v8a5 5 0 0 1 -10 0v-8",
            "M3 9a2 2 0 1 0 4 0a2 2 0 1 0 -4 0",
            "M17 9a2 2 0 1 0 4 0a2 2 0 1 0 -4 0"
        )
    }
    val Run: ImageVector by lazy {
        tabler(
            "Run",
            "M11.007 5a2 2 0 1 0 4 0a2 2 0 1 0 -4 0",
            "M4 17l5 1l.75 -1.5",
            "M15 21v-4l-4 -3l1 -6",
            "M7 12v-3l5 -1l3 3l3 1"
        )
    }
    val Bomb: ImageVector by lazy {
        tabler(
            "Bomb",
            "M15.349 5.349l3.301 3.301a1.2 1.2 0 0 1 0 1.698l-.972 .972a7.5 7.5 0 1 1 -5 -5l.972 -.972a1.2 1.2 0 0 1 1.698 0l.001 .001",
            "M17 7l1.293 -1.293a2.414 2.414 0 0 0 .707 -1.707a1 1 0 0 1 1 -1h1",
            "M7 13a3 3 0 0 1 3 -3"
        )
    }
    val FlipVertical: ImageVector by lazy {
        tabler(
            "FlipVertical",
            "M3 12l18 0",
            "M7 16l10 0l-10 5l0 -5",
            "M7 8l10 0l-10 -5l0 5"
        )
    }
    val Ruler: ImageVector by lazy {
        tabler(
            "Ruler",
            "M5 4h14a1 1 0 0 1 1 1v5a1 1 0 0 1 -1 1h-7a1 1 0 0 0 -1 1v7a1 1 0 0 1 -1 1h-5a1 1 0 0 1 -1 -1v-14a1 1 0 0 1 1 -1",
            "M4 8l2 0",
            "M4 12l3 0",
            "M4 16l2 0",
            "M8 4l0 2",
            "M12 4l0 3",
            "M16 4l0 2"
        )
    }
    val Shield: ImageVector by lazy {
        tabler(
            "Shield",
            "M12 3a12 12 0 0 0 8.5 3a12 12 0 0 1 -8.5 15a12 12 0 0 1 -8.5 -15a12 12 0 0 0 8.5 -3"
        )
    }
    val Bolt: ImageVector by lazy {
        tabler(
            "Bolt",
            "M13 3l0 7l6 0l-8 11l0 -7l-6 0l8 -11"
        )
    }
    val Home: ImageVector by lazy {
        tabler(
            "Home",
            "M5 12l-2 0l9 -9l9 9l-2 0",
            "M5 12v7a2 2 0 0 0 2 2h10a2 2 0 0 0 2 -2v-7",
            "M9 21v-6a2 2 0 0 1 2 -2h2a2 2 0 0 1 2 2v6"
        )
    }
    val Book: ImageVector by lazy {
        tabler(
            "Book",
            "M3 19a9 9 0 0 1 9 0a9 9 0 0 1 9 0",
            "M3 6a9 9 0 0 1 9 0a9 9 0 0 1 9 0",
            "M3 6l0 13",
            "M12 6l0 13",
            "M21 6l0 13"
        )
    }
    val Magnet: ImageVector by lazy {
        tabler(
            "Magnet",
            "M4 13v-8a2 2 0 0 1 2 -2h1a2 2 0 0 1 2 2v8a2 2 0 0 0 6 0v-8a2 2 0 0 1 2 -2h1a2 2 0 0 1 2 2v8a8 8 0 0 1 -16 0",
            "M4 8l5 0",
            "M15 8l4 0"
        )
    }
    val Rocket: ImageVector by lazy {
        tabler(
            "Rocket",
            "M4 13a8 8 0 0 1 7 7a6 6 0 0 0 3 -5a9 9 0 0 0 6 -8a3 3 0 0 0 -3 -3a9 9 0 0 0 -8 6a6 6 0 0 0 -5 3",
            "M7 14a6 6 0 0 0 -3 6a6 6 0 0 0 6 -3",
            "M14 9a1 1 0 1 0 2 0a1 1 0 1 0 -2 0"
        )
    }
    val Fish: ImageVector by lazy {
        tabler(
            "Fish",
            "M16.69 7.44a6.973 6.973 0 0 0 -1.69 4.56c0 1.747 .64 3.345 1.699 4.571",
            "M2 9.504c7.715 8.647 14.75 10.265 20 2.498c-5.25 -7.761 -12.285 -6.142 -20 2.504",
            "M18 11v.01",
            "M11.5 10.5c-.667 1 -.667 2 0 3"
        )
    }
    val Rainbow: ImageVector by lazy {
        tabler(
            "Rainbow",
            "M22 17c0 -5.523 -4.477 -10 -10 -10c-5.523 0 -10 4.477 -10 10",
            "M18 17a6 6 0 1 0 -12 0",
            "M14 17a2 2 0 1 0 -4 0"
        )
    }
    val Close: ImageVector by lazy {
        tabler(
            "Close",
            "M18 6l-12 12",
            "M6 6l12 12"
        )
    }
    val Sparkles: ImageVector by lazy {
        tabler(
            "Sparkles",
            "M16 18a2 2 0 0 1 2 2a2 2 0 0 1 2 -2a2 2 0 0 1 -2 -2a2 2 0 0 1 -2 2m0 -12a2 2 0 0 1 2 2a2 2 0 0 1 2 -2a2 2 0 0 1 -2 -2a2 2 0 0 1 -2 2m-7 12a6 6 0 0 1 6 -6a6 6 0 0 1 -6 -6a6 6 0 0 1 -6 6a6 6 0 0 1 6 6"
        )
    }
    val Confetti: ImageVector by lazy {
        tabler(
            "Confetti",
            "M4 5h2",
            "M5 4v2",
            "M11.5 4l-.5 2",
            "M18 5h2",
            "M19 4v2",
            "M15 9l-1 1",
            "M18 13l2 -.5",
            "M18 19h2",
            "M19 18v2",
            "M14 16.518l-6.518 -6.518l-4.39 9.58a1 1 0 0 0 1.329 1.329l9.579 -4.39"
        )
    }
    val ArrowDown: ImageVector by lazy {
        tabler(
            "ArrowDown",
            "M12 5l0 14",
            "M18 13l-6 6",
            "M6 13l6 6"
        )
    }
    val Phone: ImageVector by lazy {
        tabler(
            "Phone",
            "M5 4h4l2 5l-2.5 1.5a11 11 0 0 0 5 5l1.5 -2.5l5 2v4a2 2 0 0 1 -2 2a16 16 0 0 1 -15 -15a2 2 0 0 1 2 -2"
        )
    }
    val PhoneEnd: ImageVector by lazy {
        tabler(
            "PhoneEnd",
            "M5 4h4l2 5l-2.5 1.5a11 11 0 0 0 5 5l1.5 -2.5l5 2v4a2 2 0 0 1 -2 2c-8.072 -.49 -14.51 -6.928 -15 -15a2 2 0 0 1 2 -2",
            "M17 3l4 4",
            "M21 3l-4 4"
        )
    }
    val Palette: ImageVector by lazy {
        tabler(
            "Palette",
            "M12 21a9 9 0 0 1 0 -18c4.97 0 9 3.582 9 8c0 1.06 -.474 2.078 -1.318 2.828c-.844 .75 -1.989 1.172 -3.182 1.172h-2.5a2 2 0 0 0 -1 3.75a1.3 1.3 0 0 1 -1 2.25",
            "M7.5 10.5a1 1 0 1 0 2 0a1 1 0 1 0 -2 0",
            "M11.5 7.5a1 1 0 1 0 2 0a1 1 0 1 0 -2 0",
            "M15.5 10.5a1 1 0 1 0 2 0a1 1 0 1 0 -2 0"
        )
    }
    val PlayerPause: ImageVector by lazy {
        tabler(
            "PlayerPause",
            "M6 6a1 1 0 0 1 1 -1h2a1 1 0 0 1 1 1v12a1 1 0 0 1 -1 1h-2a1 1 0 0 1 -1 -1l0 -12",
            "M14 6a1 1 0 0 1 1 -1h2a1 1 0 0 1 1 1v12a1 1 0 0 1 -1 1h-2a1 1 0 0 1 -1 -1l0 -12",
            fill = Color.Black
        )
    }
    val PlayerPlay: ImageVector by lazy {
        tabler(
            "PlayerPlay",
            "M7 4v16l13 -8l-13 -8",
            fill = Color.Black
        )
    }
}
