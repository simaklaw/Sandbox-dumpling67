package com.example.ui.screens

import android.content.Context
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Взрыв для раннеров: рисуется кодом (раньше был набор растровых кадров, на экране они выглядели шумными квадратами). */
internal const val BOOM_TIME = 0.5f

/** Оставлено ради совместимости вызовов: кадров больше нет, взрыв рисуется кодом. */
@Suppress("UNUSED_PARAMETER")
internal fun loadBoomFrames(context: Context): List<ImageBitmap> = emptyList()

/** [age] — секунды с момента взрыва, [size] — диаметр в текущих единицах канваса. */
@Suppress("UNUSED_PARAMETER")
internal fun DrawScope.drawBoom(frames: List<ImageBitmap>, cx: Float, cy: Float, size: Float, age: Float) {
    if (age < 0f || age >= BOOM_TIME) return
    val t = age / BOOM_TIME
    val c = Offset(cx, cy)
    val r = size * 0.5f
    val grow = 1f - (1f - t) * (1f - t) // быстрое начало, плавное затухание
    val fade = (1f - t).coerceIn(0f, 1f)

    // огненный шар: тёплый градиент без чёрного
    val rr = r * (0.25f + 0.75f * grow)
    drawCircle(
        Brush.radialGradient(
            listOf(Color(0xFFFFF8E1).copy(alpha = fade), Color(0xFFFFCA28).copy(alpha = 0.9f * fade), Color(0xFFFF7043).copy(alpha = 0.55f * fade), Color(0x00FF7043)),
            center = c, radius = rr
        ),
        rr, c
    )
    // ударное кольцо
    drawCircle(Color(0xFFFFE082).copy(alpha = 0.8f * fade), r * (0.35f + 0.9f * grow), c, style = Stroke(width = r * 0.09f * fade + 1f))
    // искры-лучи
    val n = 10
    for (i in 0 until n) {
        val a = i * 2f * PI.toFloat() / n + 0.3f
        val d0 = r * (0.3f + 0.7f * grow)
        val d1 = d0 + r * 0.28f * fade
        drawLine(
            if (i % 2 == 0) Color(0xFFFFF176).copy(alpha = fade) else Color(0xFFFF8A65).copy(alpha = fade),
            Offset(cx + cos(a) * d0, cy + sin(a) * d0), Offset(cx + cos(a) * d1, cy + sin(a) * d1),
            strokeWidth = r * 0.07f, cap = StrokeCap.Round
        )
    }
}
