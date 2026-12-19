package com.example.shared

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import kotlin.math.min

/**
 * Значки переключателя комнат «Бизиборда».
 *
 * Заменяют системные эмодзи 🔐 / 🎵 / ⚡, которые на каждом устройстве рисуются
 * своим шрифтом и разного размера. Здесь значки рисуются кодом, поэтому выглядят
 * одинаково на Samsung, Xiaomi, Huawei и AOSP и масштабируются без потери качества.
 */

/** Замок — комната «Замочки». */
@Composable
fun ToyIconLock(modifier: Modifier = Modifier, color: Color = Color(0xFFE0A23F)) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val stroke = min(w, h) * 0.14f
        // Дужка замка: дуга над корпусом.
        drawArc(
            color = color,
            startAngle = 180f,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = Offset(w * 0.28f, h * 0.16f),
            size = Size(w * 0.44f, h * 0.44f),
            style = Stroke(width = stroke)
        )
        // Корпус.
        val body = Path().apply {
            moveTo(w * 0.20f, h * 0.50f)
            lineTo(w * 0.80f, h * 0.50f)
            lineTo(w * 0.80f, h * 0.88f)
            lineTo(w * 0.20f, h * 0.88f)
            close()
        }
        drawPath(body, color)
        // Замочная скважина — вырез цветом фона, чтобы силуэт читался.
        drawCircle(
            color = Color.White,
            radius = min(w, h) * 0.07f,
            center = Offset(w * 0.5f, h * 0.68f)
        )
    }
}

/** Нота — комната «Звуки». */
@Composable
fun ToyIconNote(modifier: Modifier = Modifier, color: Color = Color(0xFF7A5AC8)) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val stroke = min(w, h) * 0.10f
        // Ножка.
        drawLine(
            color = color,
            start = Offset(w * 0.62f, h * 0.16f),
            end = Offset(w * 0.62f, h * 0.70f),
            strokeWidth = stroke
        )
        // Головка.
        drawOval(
            color = color,
            topLeft = Offset(w * 0.34f, h * 0.64f),
            size = Size(w * 0.36f, h * 0.26f)
        )
        // Флажок.
        val flag = Path().apply {
            moveTo(w * 0.62f, h * 0.16f)
            lineTo(w * 0.88f, h * 0.30f)
            lineTo(w * 0.88f, h * 0.46f)
            lineTo(w * 0.62f, h * 0.34f)
            close()
        }
        drawPath(flag, color)
    }
}

/** Молния — комната «Щиток». */
@Composable
fun ToyIconBolt(modifier: Modifier = Modifier, color: Color = Color(0xFFF0A93B)) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val bolt = Path().apply {
            moveTo(w * 0.58f, h * 0.08f)
            lineTo(w * 0.24f, h * 0.56f)
            lineTo(w * 0.46f, h * 0.56f)
            lineTo(w * 0.38f, h * 0.92f)
            lineTo(w * 0.76f, h * 0.42f)
            lineTo(w * 0.54f, h * 0.42f)
            close()
        }
        drawPath(bolt, color)
    }
}
