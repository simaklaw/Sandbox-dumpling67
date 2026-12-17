package com.example.ui.screens

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Значки кнопок «Кубики-физика»: рисуются контуром на Canvas, без эмодзи. Область — квадрат со стороной size. */
internal enum class PhysIcon { SPAWN, GRAB, THROW, BLAST, SPHERE, BOX, CYLINDER, CONE, PYRAMID, TOWER, BOWLING, STAIRS, DOMINO, BUBBLES, RAIN, CLEAR }

internal fun DrawScope.drawPhysIcon(icon: PhysIcon, c: Color, size: Float) {
    val s = size
    val sw = s * 0.09f
    val st = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round)
    fun line(x0: Float, y0: Float, x1: Float, y1: Float) = drawLine(c, Offset(x0 * s, y0 * s), Offset(x1 * s, y1 * s), sw, StrokeCap.Round)
    fun box(x: Float, y: Float, w: Float, h: Float, r: Float = 0.06f, fill: Boolean = false) {
        drawRoundRect(c, Offset(x * s, y * s), Size(w * s, h * s), CornerRadius(r * s), style = if (fill) androidx.compose.ui.graphics.drawscope.Fill else st)
    }
    fun poly(vararg p: Float, fill: Boolean = false) {
        val path = Path().apply {
            moveTo(p[0] * s, p[1] * s)
            var i = 2
            while (i < p.size) { lineTo(p[i] * s, p[i + 1] * s); i += 2 }
            close()
        }
        drawPath(path, c, style = if (fill) androidx.compose.ui.graphics.drawscope.Fill else st)
    }
    when (icon) {
        PhysIcon.SPAWN -> {
            box(0.14f, 0.34f, 0.5f, 0.5f)
            line(0.14f, 0.34f, 0.3f, 0.18f); line(0.3f, 0.18f, 0.8f, 0.18f); line(0.8f, 0.18f, 0.64f, 0.34f)
            line(0.8f, 0.18f, 0.8f, 0.6f)
            line(0.78f, 0.7f, 0.78f, 0.92f); line(0.67f, 0.81f, 0.89f, 0.81f)
        }
        PhysIcon.GRAB -> {
            // раскрытая ладонь: четыре пальца и большой
            for (i in 0..3) line(0.30f + i * 0.14f, 0.50f, 0.30f + i * 0.14f, if (i == 0 || i == 3) 0.28f else 0.16f)
            drawRoundRect(c, Offset(0.23f * s, 0.46f * s), Size(0.54f * s, 0.40f * s), CornerRadius(0.16f * s), style = st)
            line(0.23f, 0.62f, 0.10f, 0.50f)
        }
        PhysIcon.THROW -> {
            drawCircle(c, s * 0.36f, Offset(s * 0.46f, s * 0.54f), style = st)
            drawCircle(c, s * 0.18f, Offset(s * 0.46f, s * 0.54f), style = st)
            drawCircle(c, s * 0.05f, Offset(s * 0.46f, s * 0.54f))
            line(0.46f, 0.54f, 0.88f, 0.12f); line(0.88f, 0.12f, 0.88f, 0.30f); line(0.88f, 0.12f, 0.70f, 0.12f)
        }
        PhysIcon.BLAST -> {
            for (k in 0 until 8) {
                val a = k * PI / 4
                val r0 = if (k % 2 == 0) 0.14f else 0.14f
                val r1 = if (k % 2 == 0) 0.42f else 0.30f
                line(0.5f + (cos(a) * r0).toFloat(), 0.5f + (sin(a) * r0).toFloat(), 0.5f + (cos(a) * r1).toFloat(), 0.5f + (sin(a) * r1).toFloat())
            }
            drawCircle(c, s * 0.08f, Offset(s * 0.5f, s * 0.5f))
        }
        PhysIcon.SPHERE -> {
            drawCircle(c, s * 0.36f, Offset(s * 0.5f, s * 0.5f), style = st)
            drawArc(c, 200f, 60f, false, Offset(s * 0.26f, s * 0.26f), Size(s * 0.48f, s * 0.48f), style = st)
        }
        PhysIcon.BOX -> {
            box(0.16f, 0.32f, 0.5f, 0.5f)
            line(0.16f, 0.32f, 0.32f, 0.16f); line(0.32f, 0.16f, 0.82f, 0.16f); line(0.82f, 0.16f, 0.66f, 0.32f)
            line(0.82f, 0.16f, 0.82f, 0.66f); line(0.82f, 0.66f, 0.66f, 0.82f)
        }
        PhysIcon.CYLINDER -> {
            drawOval(c, Offset(s * 0.24f, s * 0.14f), Size(s * 0.52f, s * 0.2f), style = st)
            line(0.24f, 0.24f, 0.24f, 0.76f); line(0.76f, 0.24f, 0.76f, 0.76f)
            drawArc(c, 0f, 180f, false, Offset(s * 0.24f, s * 0.66f), Size(s * 0.52f, s * 0.2f), style = st)
        }
        PhysIcon.CONE -> {
            line(0.5f, 0.12f, 0.24f, 0.76f); line(0.5f, 0.12f, 0.76f, 0.76f)
            drawArc(c, 0f, 180f, false, Offset(s * 0.24f, s * 0.66f), Size(s * 0.52f, s * 0.2f), style = st)
        }
        PhysIcon.PYRAMID -> {
            poly(0.5f, 0.14f, 0.84f, 0.8f, 0.16f, 0.8f)
            line(0.5f, 0.14f, 0.58f, 0.8f)
        }
        PhysIcon.TOWER -> {
            box(0.34f, 0.12f, 0.32f, 0.2f); box(0.34f, 0.32f, 0.32f, 0.2f); box(0.34f, 0.52f, 0.32f, 0.2f)
            line(0.16f, 0.86f, 0.84f, 0.86f)
        }
        PhysIcon.BOWLING -> {
            for (k in 0..2) {
                val x = 0.24f + k * 0.26f
                drawCircle(c, s * 0.07f, Offset(s * x, s * 0.2f), style = st)
                drawOval(c, Offset(s * (x - 0.08f), s * 0.3f), Size(s * 0.16f, s * 0.4f), style = st)
            }
            drawCircle(c, s * 0.08f, Offset(s * 0.5f, s * 0.86f))
        }
        PhysIcon.STAIRS -> {
            box(0.14f, 0.66f, 0.22f, 0.2f); box(0.39f, 0.66f, 0.22f, 0.2f); box(0.64f, 0.66f, 0.22f, 0.2f)
            box(0.26f, 0.44f, 0.22f, 0.2f); box(0.52f, 0.44f, 0.22f, 0.2f)
            box(0.39f, 0.22f, 0.22f, 0.2f)
        }
        PhysIcon.DOMINO -> {
            for (k in 0..2) {
                val cx = s * (0.26f + k * 0.24f)
                rotate(-14f + k * 14f, Offset(cx, s * 0.8f)) {
                    drawRoundRect(c, Offset(cx - s * 0.07f, s * 0.2f), Size(s * 0.14f, s * 0.6f), CornerRadius(s * 0.03f), style = st)
                }
            }
        }
        PhysIcon.BUBBLES -> {
            drawCircle(c, s * 0.2f, Offset(s * 0.36f, s * 0.62f), style = st)
            drawCircle(c, s * 0.14f, Offset(s * 0.68f, s * 0.38f), style = st)
            drawCircle(c, s * 0.08f, Offset(s * 0.3f, s * 0.24f), style = st)
        }
        PhysIcon.RAIN -> {
            val cloud = Path().apply {
                moveTo(0.26f * s, 0.54f * s)
                cubicTo(0.06f * s, 0.54f * s, 0.08f * s, 0.26f * s, 0.30f * s, 0.30f * s)
                cubicTo(0.34f * s, 0.12f * s, 0.66f * s, 0.12f * s, 0.70f * s, 0.32f * s)
                cubicTo(0.94f * s, 0.30f * s, 0.94f * s, 0.54f * s, 0.74f * s, 0.54f * s)
                close()
            }
            drawPath(cloud, c, style = st)
            line(0.32f, 0.66f, 0.26f, 0.84f); line(0.52f, 0.66f, 0.46f, 0.84f); line(0.72f, 0.66f, 0.66f, 0.84f)
        }
        PhysIcon.CLEAR -> {
            drawArc(c, -40f, 280f, false, Offset(s * 0.2f, s * 0.2f), Size(s * 0.6f, s * 0.6f), style = st)
            poly(0.80f, 0.12f, 0.80f, 0.40f, 0.54f, 0.28f, fill = true)
        }
    }
}
