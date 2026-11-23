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
}
