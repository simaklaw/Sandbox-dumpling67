package com.example.shared

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke

/**
 * Рисованные зверушки лужайки для комнаты «Дождик».
 *
 * Заменяют системные эмодзи «🐸» и «🦆»: одинаковый вид на любом устройстве,
 * не зависят от emoji-шрифта производителя и рисуются в палитре проекта.
 *
 * Размер задаётся вызывающим через Modifier; рисунок всегда вписан в квадрат
 * со стороной min(width, height), поэтому искажений при любом размере нет.
 */
@Composable
fun ToyMeadowAnimal(
    kind: String,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val side = minOf(size.width, size.height)
        if (side <= 0f) return@Canvas
        when (kind) {
            "duck" -> drawDuckBody(side)
            else -> drawFrogBody(side)
        }
    }
}

// ───────────────────────── лягушка ─────────────────────────

private fun DrawScope.drawFrogBody(s: Float) {
    val green = Color(0xFF74C25C)
    val greenDark = Color(0xFF3F8B45)
    val belly = Color(0xFFD3F0AB)
    val ink = Color(0xFF3A3A3A)

    // задние лапки
    drawOval(greenDark, Offset(s * 0.05f, s * 0.78f), Size(s * 0.26f, s * 0.16f))
    drawOval(greenDark, Offset(s * 0.69f, s * 0.78f), Size(s * 0.26f, s * 0.16f))

    // туловище
    drawOval(green, Offset(s * 0.10f, s * 0.34f), Size(s * 0.80f, s * 0.56f))
    drawOval(
        greenDark.copy(alpha = 0.55f),
        Offset(s * 0.10f, s * 0.34f),
        Size(s * 0.80f, s * 0.56f),
        style = Stroke(width = s * 0.035f)
    )

    // животик
    drawOval(belly.copy(alpha = 0.85f), Offset(s * 0.27f, s * 0.58f), Size(s * 0.46f, s * 0.28f))

    // выступы для глаз
    drawCircle(green, radius = s * 0.175f, center = Offset(s * 0.34f, s * 0.31f))
    drawCircle(green, radius = s * 0.175f, center = Offset(s * 0.66f, s * 0.31f))

    // глаза
    drawCircle(Color.White, radius = s * 0.125f, center = Offset(s * 0.34f, s * 0.31f))
    drawCircle(Color.White, radius = s * 0.125f, center = Offset(s * 0.66f, s * 0.31f))
    drawCircle(ink, radius = s * 0.062f, center = Offset(s * 0.36f, s * 0.325f))
    drawCircle(ink, radius = s * 0.062f, center = Offset(s * 0.64f, s * 0.325f))
    drawCircle(Color.White.copy(alpha = 0.9f), radius = s * 0.022f, center = Offset(s * 0.345f, s * 0.30f))
    drawCircle(Color.White.copy(alpha = 0.9f), radius = s * 0.022f, center = Offset(s * 0.625f, s * 0.30f))

    // улыбка
    val smile = Path().apply {
        moveTo(s * 0.36f, s * 0.60f)
        quadraticTo(s * 0.50f, s * 0.72f, s * 0.64f, s * 0.60f)
    }
    drawPath(smile, ink.copy(alpha = 0.75f), style = Stroke(width = s * 0.035f))

    // румянец
    drawCircle(Color(0xFFFF8FA3).copy(alpha = 0.45f), radius = s * 0.055f, center = Offset(s * 0.24f, s * 0.66f))
    drawCircle(Color(0xFFFF8FA3).copy(alpha = 0.45f), radius = s * 0.055f, center = Offset(s * 0.76f, s * 0.66f))
}

// ───────────────────────── утёнок ─────────────────────────

private fun DrawScope.drawDuckBody(s: Float) {
    val yellow = Color(0xFFFFD54A)
    val yellowDark = Color(0xFFE9A92B)
    val beak = Color(0xFFFF8A3D)
    val ink = Color(0xFF3A3A3A)

    // лапки
    drawOval(beak, Offset(s * 0.28f, s * 0.86f), Size(s * 0.20f, s * 0.08f))
    drawOval(beak, Offset(s * 0.52f, s * 0.86f), Size(s * 0.20f, s * 0.08f))

    // хвостик
    val tail = Path().apply {
        moveTo(s * 0.10f, s * 0.54f)
        lineTo(s * 0.02f, s * 0.38f)
        lineTo(s * 0.18f, s * 0.44f)
        close()
    }
    drawPath(tail, yellow)

    // туловище
    drawOval(yellow, Offset(s * 0.10f, s * 0.40f), Size(s * 0.62f, s * 0.48f))
    drawOval(
        yellowDark.copy(alpha = 0.65f),
        Offset(s * 0.10f, s * 0.40f),
        Size(s * 0.62f, s * 0.48f),
        style = Stroke(width = s * 0.032f)
    )

    // крылышко
    drawOval(yellowDark, Offset(s * 0.20f, s * 0.50f), Size(s * 0.34f, s * 0.22f))

    // голова
    drawCircle(yellow, radius = s * 0.21f, center = Offset(s * 0.63f, s * 0.34f))
    drawCircle(
        yellowDark.copy(alpha = 0.65f),
        radius = s * 0.21f,
        center = Offset(s * 0.63f, s * 0.34f),
        style = Stroke(width = s * 0.032f)
    )

    // клюв
    val bill = Path().apply {
        moveTo(s * 0.80f, s * 0.29f)
        lineTo(s * 0.97f, s * 0.36f)
        lineTo(s * 0.80f, s * 0.43f)
        close()
    }
    drawPath(bill, beak)

    // глаз
    drawCircle(Color.White, radius = s * 0.075f, center = Offset(s * 0.68f, s * 0.28f))
    drawCircle(ink, radius = s * 0.038f, center = Offset(s * 0.69f, s * 0.285f))
    drawCircle(Color.White.copy(alpha = 0.9f), radius = s * 0.015f, center = Offset(s * 0.678f, s * 0.272f))

    // румянец
    drawCircle(Color(0xFFFF8FA3).copy(alpha = 0.4f), radius = s * 0.05f, center = Offset(s * 0.56f, s * 0.40f))
}
