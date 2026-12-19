package com.example.shared

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Значки интерфейса, нарисованные кодом.
 *
 * Зачем это нужно: системные эмодзи выглядят по-разному на каждом устройстве
 * (Samsung, Xiaomi, Huawei, AOSP рисуют их своим шрифтом), из-за чего одна и та же
 * кнопка в разных телефонах имеет разный размер, цвет и вес. Для детской игры это
 * выглядит небрежно. Здесь значки рисуются сами, поэтому выглядят одинаково везде
 * и масштабируются без потери качества.
 *
 * Значки не зависят от темы и не требуют ресурсов: цвет передаётся параметром.
 * Использование:
 *
 *     ToyIconHome(Modifier.size(22.dp))
 *     ToyIconPlay(Modifier.size(24.dp), color = Color.White)
 */
@Composable
fun ToyIconHome(modifier: Modifier = Modifier, color: Color = Color(0xFFE0603F)) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val roof = Path().apply {
            moveTo(w * 0.50f, h * 0.10f)
            lineTo(w * 0.94f, h * 0.46f)
            lineTo(w * 0.06f, h * 0.46f)
            close()
        }
        drawPath(roof, color)
        val body = Path().apply {
            moveTo(w * 0.19f, h * 0.44f)
            lineTo(w * 0.81f, h * 0.44f)
            lineTo(w * 0.81f, h * 0.90f)
            lineTo(w * 0.19f, h * 0.90f)
            close()
        }
        drawPath(body, color)
        // Дверь вырезается цветом фона кнопки, чтобы домик читался силуэтом.
        drawRect(
            color = Color.White,
            topLeft = Offset(w * 0.41f, h * 0.60f),
            size = Size(w * 0.18f, h * 0.30f)
        )
    }
}

@Composable
fun ToyIconPlay(modifier: Modifier = Modifier, color: Color = Color.White) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val triangle = Path().apply {
            moveTo(w * 0.33f, h * 0.18f)
            lineTo(w * 0.33f, h * 0.82f)
            lineTo(w * 0.82f, h * 0.50f)
            close()
        }
        drawPath(triangle, color)
    }
}

@Composable
fun ToyIconBack(modifier: Modifier = Modifier, color: Color = Color(0xFF2F6BA8)) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val stroke = min(w, h) * 0.16f
        val edge = Path().apply {
            moveTo(w * 0.58f, h * 0.18f)
            lineTo(w * 0.30f, h * 0.50f)
            lineTo(w * 0.58f, h * 0.82f)
        }
        drawPath(edge, color, style = Stroke(width = stroke))
    }
}

@Composable
fun ToyIconSound(modifier: Modifier = Modifier, color: Color = Color(0xFF2F6BA8)) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val body = Path().apply {
            moveTo(w * 0.10f, h * 0.38f)
            lineTo(w * 0.30f, h * 0.38f)
            lineTo(w * 0.52f, h * 0.18f)
            lineTo(w * 0.52f, h * 0.82f)
            lineTo(w * 0.30f, h * 0.62f)
            lineTo(w * 0.10f, h * 0.62f)
            close()
        }
        drawPath(body, color)
        val stroke = min(w, h) * 0.09f
        drawArc(
            color = color,
            startAngle = -55f,
            sweepAngle = 110f,
            useCenter = false,
            topLeft = Offset(w * 0.48f, h * 0.28f),
            size = Size(w * 0.26f, h * 0.44f),
            style = Stroke(width = stroke)
        )
        drawArc(
            color = color,
            startAngle = -55f,
            sweepAngle = 110f,
            useCenter = false,
            topLeft = Offset(w * 0.46f, h * 0.14f),
            size = Size(w * 0.46f, h * 0.72f),
            style = Stroke(width = stroke)
        )
    }
}

@Composable
fun ToyIconStar(modifier: Modifier = Modifier, color: Color = Color(0xFFF2B64A)) {
    Canvas(modifier) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val outer = min(size.width, size.height) * 0.48f
        val inner = outer * 0.44f
        val star = Path()
        for (i in 0 until 10) {
            val radius = if (i % 2 == 0) outer else inner
            val angle = -PI / 2 + i * PI / 5
            val x = cx + (radius * cos(angle)).toFloat()
            val y = cy + (radius * sin(angle)).toFloat()
            if (i == 0) star.moveTo(x, y) else star.lineTo(x, y)
        }
        star.close()
        drawPath(star, color)
    }
}

@Composable
fun ToyIconReward(modifier: Modifier = Modifier, color: Color = Color(0xFFF2B64A)) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val ribbonLeft = Path().apply {
            moveTo(w * 0.24f, h * 0.06f)
            lineTo(w * 0.46f, h * 0.52f)
            lineTo(w * 0.30f, h * 0.52f)
            close()
        }
        val ribbonRight = Path().apply {
            moveTo(w * 0.76f, h * 0.06f)
            lineTo(w * 0.54f, h * 0.52f)
            lineTo(w * 0.70f, h * 0.52f)
            close()
        }
        drawPath(ribbonLeft, color.copy(alpha = 0.65f))
        drawPath(ribbonRight, color.copy(alpha = 0.65f))
        drawCircle(color = color, radius = min(w, h) * 0.28f, center = Offset(w * 0.5f, h * 0.66f))
    }
}

@Composable
fun ToyIconTrash(modifier: Modifier = Modifier, color: Color = Color(0xFFDF7890)) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val stroke = min(w, h) * 0.08f
        drawLine(color, Offset(w * 0.16f, h * 0.24f), Offset(w * 0.84f, h * 0.24f), stroke)
        drawLine(color, Offset(w * 0.40f, h * 0.24f), Offset(w * 0.43f, h * 0.12f), stroke)
        drawLine(color, Offset(w * 0.60f, h * 0.24f), Offset(w * 0.57f, h * 0.12f), stroke)
        drawLine(color, Offset(w * 0.43f, h * 0.12f), Offset(w * 0.57f, h * 0.12f), stroke)
        val can = Path().apply {
            moveTo(w * 0.24f, h * 0.28f)
            lineTo(w * 0.76f, h * 0.28f)
            lineTo(w * 0.70f, h * 0.90f)
            lineTo(w * 0.30f, h * 0.90f)
            close()
        }
        drawPath(can, color.copy(alpha = 0.85f))
    }
}

/** Стрелка «назад/налево» для постраничной навигации — заменяет символ «◀». */
@Composable
fun ToyIconChevronLeft(modifier: Modifier = Modifier, color: Color = Color(0xFF2F6BA8)) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val stroke = min(w, h) * 0.18f
        val edge = Path().apply {
            moveTo(w * 0.64f, h * 0.16f)
            lineTo(w * 0.32f, h * 0.50f)
            lineTo(w * 0.64f, h * 0.84f)
        }
        drawPath(
            edge,
            color,
            style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}

/** Стрелка «вперёд/направо» — заменяет символ «▶». */
@Composable
fun ToyIconChevronRight(modifier: Modifier = Modifier, color: Color = Color(0xFF2F6BA8)) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val stroke = min(w, h) * 0.18f
        val edge = Path().apply {
            moveTo(w * 0.36f, h * 0.16f)
            lineTo(w * 0.68f, h * 0.50f)
            lineTo(w * 0.36f, h * 0.84f)
        }
        drawPath(
            edge,
            color,
            style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}

/** Замок — значок комнаты «Замочки» в бизиборде. */
@Composable
fun ToyIconLock(modifier: Modifier = Modifier, color: Color = Color(0xFF2F6BA8)) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val shackle = min(w, h) * 0.12f
        // Дужка: полуокружность сверху и две прямые вниз до корпуса.
        drawArc(
            color = color,
            startAngle = 180f,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = Offset(w * 0.28f, h * 0.10f),
            size = Size(w * 0.44f, h * 0.46f),
            style = Stroke(width = shackle, cap = StrokeCap.Round)
        )
        drawLine(color, Offset(w * 0.28f, h * 0.33f), Offset(w * 0.28f, h * 0.50f), shackle, StrokeCap.Round)
        drawLine(color, Offset(w * 0.72f, h * 0.33f), Offset(w * 0.72f, h * 0.50f), shackle, StrokeCap.Round)
        // Корпус замка.
        drawRoundRect(
            color = color,
            topLeft = Offset(w * 0.18f, h * 0.46f),
            size = Size(w * 0.64f, h * 0.44f),
            cornerRadius = CornerRadius(w * 0.12f, h * 0.12f)
        )
        // Замочная скважина вырезается белым, чтобы читалась на цветном корпусе.
        drawCircle(color = Color.White, radius = min(w, h) * 0.055f, center = Offset(w * 0.5f, h * 0.64f))
        drawRect(
            color = Color.White,
            topLeft = Offset(w * 0.47f, h * 0.64f),
            size = Size(w * 0.06f, h * 0.14f)
        )
    }
}

/** Нота — значок комнаты «Звуки» в бизиборде. */
@Composable
fun ToyIconMusic(modifier: Modifier = Modifier, color: Color = Color(0xFF2F6BA8)) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val stem = min(w, h) * 0.10f
        drawOval(
            color = color,
            topLeft = Offset(w * 0.14f, h * 0.62f),
            size = Size(w * 0.36f, h * 0.26f)
        )
        drawLine(color, Offset(w * 0.46f, h * 0.26f), Offset(w * 0.46f, h * 0.72f), stem, StrokeCap.Round)
        val flag = Path().apply {
            moveTo(w * 0.46f, h * 0.22f)
            lineTo(w * 0.82f, h * 0.34f)
            lineTo(w * 0.82f, h * 0.52f)
            lineTo(w * 0.46f, h * 0.40f)
            close()
        }
        drawPath(flag, color)
    }
}

/** Молния — значок комнаты «Щиток» в бизиборде. */
@Composable
fun ToyIconBolt(modifier: Modifier = Modifier, color: Color = Color(0xFFF2B64A)) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val bolt = Path().apply {
            moveTo(w * 0.58f, h * 0.06f)
            lineTo(w * 0.24f, h * 0.54f)
            lineTo(w * 0.46f, h * 0.54f)
            lineTo(w * 0.40f, h * 0.94f)
            lineTo(w * 0.78f, h * 0.44f)
            lineTo(w * 0.54f, h * 0.44f)
            close()
        }
        drawPath(bolt, color)
    }
}
