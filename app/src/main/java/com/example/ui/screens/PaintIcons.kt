package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser

/**
 * Иконки «Рисования»: крупные цветные картинки на сетке 48×48. Слои заданы путями SVG —
 * `tools/paint_icons/preview.py` рисует их же в PNG, чтобы смотреть без телефона.
 * Цвет [TINT] подменяется переданным (цвет кисти или бумаги).
 */
internal class IconLayer(val d: String, val fill: Long = 0L, val stroke: Long = 0L, val width: Float = 2.5f)

private const val TINT = 0x01000000L
private const val INK = 0xFF354861L

internal object PaintIcons {
    val undo = listOf(
        IconLayer("M19 7 L5 19 L19 31 L19 24 C30 23 36 29 36 41 C47 27 40 13 19 14 Z", 0xFF42A5F5L, INK, 3f)
    )
    val clear = listOf(
        IconLayer("M18 12 L18 6 L30 6 L30 12", 0L, INK, 3f),
        IconLayer("M11 16 L37 16 L34.5 43 L13.5 43 Z", 0xFFFF7043L, INK, 3f),
        IconLayer("M8 11 L40 11 L40 17 L8 17 Z", 0xFFFFAB91L, INK, 3f),
        IconLayer("M19 23 L19.8 37 M24 23 L24 37 M29 23 L28.2 37", 0L, 0xFFFFFFFFL, 3f)
    )
    val expand = listOf(
        IconLayer("M8 18 L8 8 L18 8 M8 8 L19 19 M30 8 L40 8 L40 18 M40 8 L29 19 M8 30 L8 40 L18 40 M8 40 L19 29 M40 30 L40 40 L30 40 M40 40 L29 29", 0L, INK, 4.5f)
    )
    val collapse = listOf(
        IconLayer("M10 19 L19 19 L19 10 M19 19 L7 7 M38 19 L29 19 L29 10 M29 19 L41 7 M10 29 L19 29 L19 38 M19 29 L7 41 M38 29 L29 29 L29 38 M29 29 L41 41", 0L, INK, 4.5f)
    )
    val paper = listOf(
        IconLayer("M9 4 L30 4 L40 14 L40 44 L9 44 Z", TINT, INK, 3f),
        IconLayer("M30 4 L30 14 L40 14 Z", 0xFFCFD8DCL, INK, 2.5f),
        IconLayer("M12 31 a5 5 0 1 0 10 0 a5 5 0 1 0 -10 0 Z", 0xFFEF5350L, INK, 1.8f),
        IconLayer("M27 31 a5 5 0 1 0 10 0 a5 5 0 1 0 -10 0 Z", 0xFF42A5F5L, INK, 1.8f),
        IconLayer("M19.5 23 a5 5 0 1 0 10 0 a5 5 0 1 0 -10 0 Z", 0xFFFFCA28L, INK, 1.8f)
    )
    val brush = listOf(
        IconLayer("M37 4 C42 1 47 6 44 11 L29 28 L20 19 Z", 0xFFFFB74DL, INK, 2.5f),
        IconLayer("M20 19 L29 28 L24 33 L15 24 Z", 0xFFCFD8DCL, INK, 2.5f),
        IconLayer("M15 24 L24 33 C23 43 13 46 3 44 C10 39 5 29 15 24 Z", TINT, INK, 2.5f)
    )
    val neon = listOf(
        IconLayer("M12 3 L36 3 C42 3 45 6 45 12 L45 36 C45 42 42 45 36 45 L12 45 C6 45 3 42 3 36 L3 12 C3 6 6 3 12 3 Z", 0xFF283057L, INK, 2f),
        IconLayer("M9 34 C13 8 22 8 24 24 C26 40 35 40 39 14", 0L, 0x66FF4DFFL, 11f),
        IconLayer("M9 34 C13 8 22 8 24 24 C26 40 35 40 39 14", 0L, 0xFFFF6BFFL, 5.5f),
        IconLayer("M9 34 C13 8 22 8 24 24 C26 40 35 40 39 14", 0L, 0xFFFFFFFFL, 2f)
    )
    val bubbles = listOf(
        IconLayer("M4 30 a13 13 0 1 0 26 0 a13 13 0 1 0 -26 0 Z", 0xFFB3E5FCL, 0xFF0288D1L, 2.5f),
        IconLayer("M26 14 a9 9 0 1 0 18 0 a9 9 0 1 0 -18 0 Z", 0xFFE1BEE7L, 0xFF8E24AAL, 2.5f),
        IconLayer("M30 37 a6.5 6.5 0 1 0 13 0 a6.5 6.5 0 1 0 -13 0 Z", 0xFFFFF59DL, 0xFFF9A825L, 2.5f),
        IconLayer("M9 27 C10 23 13 21 16 21 M30 12 C31 10 32 9 34 9", 0L, 0xFFFFFFFFL, 3f)
    )
    val stamp = listOf(
        IconLayer("M16.5 10 a7.5 7.5 0 1 0 15 0 a7.5 7.5 0 1 0 -15 0 Z", 0xFFEF5350L, INK, 2.5f),
        IconLayer("M20.5 16 L27.5 16 L30 27 L18 27 Z", 0xFFEF5350L, INK, 2.5f),
        IconLayer("M9 27 L39 27 L39 36 L9 36 Z", 0xFFFFB74DL, INK, 2.5f),
        IconLayer("M12 42 L14 42 M20 44 L23 44 M29 42 L31 42 M36 44 L37 44", 0L, 0xFF8E24AAL, 4f)
    )
    val rainbow = listOf(
        IconLayer("M5 36 C5 2 43 2 43 36", 0L, 0xFFEF5350L, 4.6f),
        IconLayer("M9.5 36 C9.5 8 38.5 8 38.5 36", 0L, 0xFFFFA726L, 4.6f),
        IconLayer("M14 36 C14 14 34 14 34 36", 0L, 0xFFFFEE58L, 4.6f),
        IconLayer("M18.5 36 C18.5 20 29.5 20 29.5 36", 0L, 0xFF66BB6AL, 4.6f),
        IconLayer("M23 36 C23 29 25 29 25 36", 0L, 0xFF42A5F5L, 4.6f),
        IconLayer("M2 39 C2 33 9 33 10 36 C14 35 16 42 10 43 L5 43 C2 43 2 41 2 39 Z M46 39 C46 33 39 33 38 36 C34 35 32 42 38 43 L43 43 C46 43 46 41 46 39 Z", 0xFFFFFFFFL, INK, 2f)
    )

    private const val WAVE = "M7 29 C13 13 20 17 24 24 C28 31 35 35 41 19"
    val thin = listOf(IconLayer(WAVE, 0L, TINT, 3.5f))
    val medium = listOf(IconLayer(WAVE, 0L, TINT, 7.5f))
    val thick = listOf(IconLayer(WAVE, 0L, TINT, 13f))
}

@Composable
internal fun PaintIcon(layers: List<IconLayer>, modifier: Modifier, tint: Color = Color(INK)) {
    val paths = remember(layers) { layers.map { PathParser().parsePathString(it.d).toPath() } }
    Canvas(modifier) {
        val k = size.minDimension / 48f
        scale(k, k, pivot = androidx.compose.ui.geometry.Offset.Zero) {
            layers.forEachIndexed { i, layer ->
                if (layer.fill != 0L) drawPath(paths[i], if (layer.fill == TINT) tint else Color(layer.fill))
                if (layer.stroke != 0L) drawPath(
                    paths[i], if (layer.stroke == TINT) tint else Color(layer.stroke),
                    style = Stroke(layer.width, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }
        }
    }
}
