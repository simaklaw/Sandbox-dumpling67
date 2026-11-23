package com.example.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Фон главного экрана: «сумеречный» градиент от индиго к закатному персику, мягкое свечение у горизонта,
 * мерцающие золотые звёзды, подсвеченные снизу облака и слои холмов. Карточки миров яркие и стоят на тёмном —
 * поэтому выглядят объёмнее. Один Canvas, медленная анимация (цикл 90 с), цвета тёплые, без чистого чёрного.
 */
@Composable
fun HomeBackdrop(modifier: Modifier = Modifier) {
    val t by rememberInfiniteTransition(label = "homeBackdrop").animateFloat(
        0f, 1f, infiniteRepeatable(tween(90000, easing = LinearEasing), RepeatMode.Restart), label = "t"
    )
    Box(modifier.fillMaxSize()) {
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width; val h = size.height; val d = density
            val two = 2f * PI.toFloat()
            drawRect(
                Brush.verticalGradient(
                    0f to Color(0xFF2E2A6E), 0.38f to Color(0xFF5B3F94), 0.72f to Color(0xFFC46A9A), 1f to Color(0xFFFFB487)
                )
            )
            // свечение у горизонта
            drawCircle(
                Brush.radialGradient(listOf(Color(0xFFFFD9A0).copy(alpha = 0.55f), Color.Transparent), Offset(w * 0.5f, h * 1.02f), w * 1.0f),
                w * 1.0f, Offset(w * 0.5f, h * 1.02f)
            )
            // мягкая луна в верхнем правом углу
            drawCircle(Brush.radialGradient(listOf(Color(0xFFFFF1C8).copy(alpha = 0.35f), Color.Transparent), Offset(w * 0.86f, h * 0.07f), w * 0.3f), w * 0.3f, Offset(w * 0.86f, h * 0.07f))
            // золотые звёзды
            for (i in 0 until 26) {
                val x = ((i * 0.6180339f + 0.13f) % 1f) * w
                val y = ((i * 0.3819660f + 0.04f) % 0.62f) * h
                val tw = 0.5f + 0.5f * sin(t * two * (3f + i % 4) + i * 1.9f)
                val r = (2.2f + 3.2f * tw * (1f + (i % 3) * 0.35f)) * d
                star(x, y, r, Color(0xFFFFE9A8).copy(alpha = 0.25f + 0.6f * tw))
            }
            // облака, подсвеченные закатом снизу: плывут вправо с разной скоростью
            for (i in 0 until 4) {
                val sp = 1f + i * 0.4f
                val cx = (((t * 2f * sp + i * 0.31f) % 1.4f) - 0.2f) * w
                val cy = h * (0.12f + i * 0.17f)
                cloud(cx, cy, (34f + i * 8f) * d, Color(0xFFEAD7FF).copy(alpha = 0.16f + 0.03f * i), Color(0xFFFFC9A8).copy(alpha = 0.22f))
            }
            // холмы: три слоя, дальние светлее (воздушная перспектива)
            hill(w, h, 0.90f, 0.035f, 1.3f, 0.0f, Color(0xFF8B5AA6).copy(alpha = 0.75f))
            hill(w, h, 0.94f, 0.03f, 1.7f, 1.7f, Color(0xFF5E3F8A))
            hill(w, h, 0.985f, 0.02f, 2.3f, 3.1f, Color(0xFF3E2D70))
        }
    }
}

private fun DrawScope.star(x: Float, y: Float, r: Float, c: Color) {
    val p = Path().apply {
        for (k in 0 until 8) {
            val a = k / 8f * 2f * PI.toFloat() - PI.toFloat() / 2f
            val rr = if (k % 2 == 0) r else r * 0.36f
            val px = x + cos(a) * rr; val py = y + sin(a) * rr
            if (k == 0) moveTo(px, py) else lineTo(px, py)
        }
        close()
    }
    drawPath(p, c)
}

private fun DrawScope.cloud(cx: Float, cy: Float, r: Float, body: Color, rim: Color) {
    val parts = listOf(Offset(-1.3f, 0.35f) to 0.75f, Offset(-0.5f, -0.2f) to 1f, Offset(0.5f, -0.05f) to 0.9f, Offset(1.3f, 0.35f) to 0.7f)
    for ((o, k) in parts) drawCircle(body, r * k, Offset(cx + o.x * r, cy + o.y * r))
    drawRoundRect(body, Offset(cx - 1.9f * r, cy + 0.2f * r), androidx.compose.ui.geometry.Size(3.8f * r, 0.7f * r), androidx.compose.ui.geometry.CornerRadius(0.35f * r))
    // тёплая кромка снизу — отсвет заката
    drawRoundRect(rim, Offset(cx - 1.7f * r, cy + 0.72f * r), androidx.compose.ui.geometry.Size(3.4f * r, 0.16f * r), androidx.compose.ui.geometry.CornerRadius(0.08f * r))
}

private fun DrawScope.hill(w: Float, h: Float, baseY: Float, amp: Float, freq: Float, phase: Float, c: Color) {
    val path = Path().apply {
        moveTo(0f, h)
        val steps = 24
        for (i in 0..steps) {
            val x = w * i / steps
            val y = h * (baseY + amp * sin(i / steps.toFloat() * 2f * PI.toFloat() * freq + phase))
            lineTo(x, y)
        }
        lineTo(w, h)
        close()
    }
    drawPath(path, c)
}
