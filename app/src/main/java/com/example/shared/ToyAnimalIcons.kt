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
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke

/**
 * Цветные иллюстрации зверят и служебные значки для «Коробок с сюрпризами».
 *
 * Раньше в интерфейсе стояли системные эмодзи (утёнок, щенок, книга, крестик).
 * Они рисуются разными шрифтами на Samsung, Xiaomi, Huawei и AOSP, поэтому
 * выглядят по-разному и «дешево». Здесь всё рисуется кодом: вид одинаков на
 * любом телефоне и масштабируется без потери качества.
 *
 * Идентификаторы совпадают с id из BoxSurpriseCatalog.
 */
@Composable
fun ToySurpriseIcon(id: String, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        when (id) {
            "duck" -> drawDuck()
            "dog" -> drawDog()
            "cat" -> drawCat()
            "bear" -> drawBear()
            "piglet" -> drawPiglet()
            "frog" -> drawFrog()
            "chick" -> drawChick()
            "elephant" -> drawElephant()
            "robot" -> drawRobot()
            "dino" -> drawDino()
            else -> drawMystery()
        }
    }
}

/** Заглушка для ещё не открытого сюрприза. */
@Composable
fun ToyMysteryIcon(modifier: Modifier = Modifier, tint: Color = Color(0xFFB9C2CC)) {
    Canvas(modifier) { drawMystery(tint) }
}

/** Значок «Альбом». */
@Composable
fun ToyBookIcon(modifier: Modifier = Modifier, color: Color = Color(0xFF4C8FD1)) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val u = size.minDimension
        val stroke = Stroke(width = u * 0.06f, cap = StrokeCap.Round, join = StrokeJoin.Round)

        drawRoundRect(
            color,
            Offset(w * 0.16f, h * 0.10f),
            Size(w * 0.70f, h * 0.80f),
            CornerRadius(u * 0.10f, u * 0.10f)
        )
        drawRoundRect(
            ToyInk,
            Offset(w * 0.16f, h * 0.10f),
            Size(w * 0.70f, h * 0.80f),
            CornerRadius(u * 0.10f, u * 0.10f),
            style = stroke
        )

        // Корешок
        drawRoundRect(
            ColorWhite,
            Offset(w * 0.24f, h * 0.18f),
            Size(w * 0.09f, h * 0.64f),
            CornerRadius(u * 0.045f, u * 0.045f)
        )

        // Строки на обложке
        drawRoundRect(
            ColorWhite,
            Offset(w * 0.42f, h * 0.26f),
            Size(w * 0.32f, h * 0.09f),
            CornerRadius(u * 0.045f, u * 0.045f)
        )
        drawRoundRect(
            ColorWhite,
            Offset(w * 0.42f, h * 0.42f),
            Size(w * 0.26f, h * 0.09f),
            CornerRadius(u * 0.045f, u * 0.045f)
        )
    }
}

/** Крестик закрытия. */
@Composable
fun ToyCloseIcon(modifier: Modifier = Modifier, color: Color = Color(0xFF31343D)) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val strokeWidth = size.minDimension * 0.17f
        val pad = size.minDimension * 0.24f
        drawLine(color, Offset(pad, pad), Offset(w - pad, h - pad), strokeWidth, cap = StrokeCap.Round)
        drawLine(color, Offset(w - pad, pad), Offset(pad, h - pad), strokeWidth, cap = StrokeCap.Round)
    }
}

// ---------------------------------------------------------------------------
// Общие элементы рисования
// ---------------------------------------------------------------------------

private val ToyInk = Color(0xFF31343D)

private fun DrawScope.toyStroke(): Stroke = Stroke(
    width = size.minDimension * 0.05f,
    cap = StrokeCap.Round,
    join = StrokeJoin.Round
)

private fun DrawScope.toyEye(cx: Float, cy: Float, r: Float) {
    drawCircle(Color.White, r, Offset(cx, cy))
    drawCircle(ToyInk, r * 0.62f, Offset(cx, cy))
    drawCircle(Color.White, r * 0.26f, Offset(cx - r * 0.28f, cy - r * 0.28f))
}

private fun DrawScope.toyBlush(cx: Float, cy: Float, r: Float) {
    drawCircle(Color(0xFFF58FA0).copy(alpha = 0.42f), r, Offset(cx, cy))
}

private fun DrawScope.toySpike(
    w: Float,
    h: Float,
    cx: Float,
    top: Float,
    half: Float,
    color: Color
) {
    val p = Path().apply {
        moveTo(w * (cx - half), h * (top + 0.10f))
        lineTo(w * cx, h * top)
        lineTo(w * (cx + half), h * (top + 0.10f))
        close()
    }
    drawPath(p, color)
}

// ---------------------------------------------------------------------------
// Зверята
// ---------------------------------------------------------------------------

private fun DrawScope.drawDuck() {
    val w = size.width
    val h = size.height
    val u = size.minDimension
    val stroke = toyStroke()
    val body = Color(0xFFFFD34E)

    drawOval(body, Offset(w * 0.15f, h * 0.50f), Size(w * 0.70f, h * 0.36f))
    drawOval(
        ToyInk,
        Offset(w * 0.15f, h * 0.50f),
        Size(w * 0.70f, h * 0.36f),
        style = stroke
    )

    // Крылышко
    drawOval(Color(0xFFFFBF2E), Offset(w * 0.44f, h * 0.58f), Size(w * 0.28f, h * 0.16f))

    // Голова
    drawCircle(body, u * 0.21f, Offset(w * 0.44f, h * 0.33f))
    drawCircle(ToyInk, u * 0.21f, Offset(w * 0.44f, h * 0.33f), style = stroke)

    // Клюв
    val beak = Path().apply {
        moveTo(w * 0.25f, h * 0.30f)
        lineTo(w * 0.06f, h * 0.36f)
        lineTo(w * 0.26f, h * 0.42f)
        close()
    }
    drawPath(beak, Color(0xFFFF9F43))
    drawPath(beak, ToyInk, style = stroke)

    toyEye(w * 0.47f, h * 0.29f, u * 0.05f)
    toyBlush(w * 0.55f, h * 0.42f, u * 0.05f)
}

private fun DrawScope.drawDog() {
    val w = size.width
    val h = size.height
    val u = size.minDimension
    val stroke = toyStroke()
    val fur = Color(0xFFCB9566)
    val ear = Color(0xFFA2703F)

    // Уши
    drawOval(ear, Offset(w * 0.04f, h * 0.18f), Size(w * 0.24f, h * 0.46f))
    drawOval(ear, Offset(w * 0.72f, h * 0.18f), Size(w * 0.24f, h * 0.46f))

    // Голова
    drawCircle(fur, u * 0.32f, Offset(w * 0.5f, h * 0.50f))
    drawCircle(ToyInk, u * 0.32f, Offset(w * 0.5f, h * 0.50f), style = stroke)

    // Морда и нос
    drawOval(Color(0xFFF6E3CF), Offset(w * 0.33f, h * 0.55f), Size(w * 0.34f, h * 0.26f))
    drawOval(ToyInk, Offset(w * 0.43f, h * 0.58f), Size(w * 0.14f, h * 0.10f))

    toyEye(w * 0.40f, h * 0.43f, u * 0.055f)
    toyEye(w * 0.60f, h * 0.43f, u * 0.055f)
}

private fun DrawScope.drawCat() {
    val w = size.width
    val h = size.height
    val u = size.minDimension
    val stroke = toyStroke()
    val fur = Color(0xFFF2A85C)

    val earLeft = Path().apply {
        moveTo(w * 0.20f, h * 0.36f)
        lineTo(w * 0.28f, h * 0.08f)
        lineTo(w * 0.44f, h * 0.26f)
        close()
    }
    val earRight = Path().apply {
        moveTo(w * 0.80f, h * 0.36f)
        lineTo(w * 0.72f, h * 0.08f)
        lineTo(w * 0.56f, h * 0.26f)
        close()
    }
    drawPath(earLeft, fur)
    drawPath(earRight, fur)
    drawPath(earLeft, ToyInk, style = stroke)
    drawPath(earRight, ToyInk, style = stroke)

    drawCircle(fur, u * 0.31f, Offset(w * 0.5f, h * 0.54f))
    drawCircle(ToyInk, u * 0.31f, Offset(w * 0.5f, h * 0.54f), style = stroke)

    toyEye(w * 0.40f, h * 0.50f, u * 0.06f)
    toyEye(w * 0.60f, h * 0.50f, u * 0.06f)

    // Нос
    val nose = Path().apply {
        moveTo(w * 0.455f, h * 0.60f)
        lineTo(w * 0.545f, h * 0.60f)
        lineTo(w * 0.50f, h * 0.665f)
        close()
    }
    drawPath(nose, Color(0xFFE4798C))

    // Усы
    val whisker = Stroke(width = u * 0.028f, cap = StrokeCap.Round)
    drawLine(ToyInk, Offset(w * 0.33f, h * 0.58f), Offset(w * 0.12f, h * 0.54f), u * 0.028f, cap = StrokeCap.Round)
    drawLine(ToyInk, Offset(w * 0.33f, h * 0.64f), Offset(w * 0.12f, h * 0.66f), u * 0.028f, cap = StrokeCap.Round)
    drawLine(ToyInk, Offset(w * 0.67f, h * 0.58f), Offset(w * 0.88f, h * 0.54f), u * 0.028f, cap = StrokeCap.Round)
    drawLine(ToyInk, Offset(w * 0.67f, h * 0.64f), Offset(w * 0.88f, h * 0.66f), u * 0.028f, cap = StrokeCap.Round)

    // Улыбка
    drawArc(
        color = ToyInk,
        startAngle = 25f,
        sweepAngle = 130f,
        useCenter = false,
        topLeft = Offset(w * 0.36f, h * 0.60f),
        size = Size(w * 0.28f, h * 0.16f),
        style = whisker
    )
}

private fun DrawScope.drawBear() {
    val w = size.width
    val h = size.height
    val u = size.minDimension
    val fur = Color(0xFFC08A5E)

    // Уши
    drawCircle(fur, u * 0.13f, Offset(w * 0.24f, h * 0.26f))
    drawCircle(fur, u * 0.13f, Offset(w * 0.76f, h * 0.26f))
    drawCircle(ToyInk, u * 0.13f, Offset(w * 0.24f, h * 0.26f), style = Stroke(u * 0.045f))
    drawCircle(ToyInk, u * 0.13f, Offset(w * 0.76f, h * 0.26f), style = Stroke(u * 0.045f))

    drawCircle(fur, u * 0.32f, Offset(w * 0.5f, h * 0.54f))
    drawCircle(ToyInk, u * 0.32f, Offset(w * 0.5f, h * 0.54f), style = toyStroke())

    drawOval(Color(0xFFF3DFC8), Offset(w * 0.34f, h * 0.58f), Size(w * 0.32f, h * 0.24f))
    drawOval(ToyInk, Offset(w * 0.435f, h * 0.60f), Size(w * 0.13f, h * 0.09f))

    toyEye(w * 0.40f, h * 0.47f, u * 0.055f)
    toyEye(w * 0.60f, h * 0.47f, u * 0.055f)
}

private fun DrawScope.drawPiglet() {
    val w = size.width
    val h = size.height
    val u = size.minDimension
    val stroke = toyStroke()
    val skin = Color(0xFFF7A6B8)

    val earLeft = Path().apply {
        moveTo(w * 0.18f, h * 0.34f)
        lineTo(w * 0.26f, h * 0.08f)
        lineTo(w * 0.42f, h * 0.26f)
        close()
    }
    val earRight = Path().apply {
        moveTo(w * 0.82f, h * 0.34f)
        lineTo(w * 0.74f, h * 0.08f)
        lineTo(w * 0.58f, h * 0.26f)
        close()
    }
    drawPath(earLeft, skin)
    drawPath(earRight, skin)
    drawPath(earLeft, ToyInk, style = stroke)
    drawPath(earRight, ToyInk, style = stroke)

    drawCircle(skin, u * 0.31f, Offset(w * 0.5f, h * 0.54f))
    drawCircle(ToyInk, u * 0.31f, Offset(w * 0.5f, h * 0.54f), style = stroke)

    // Пятачок
    drawOval(Color(0xFFF58FA0), Offset(w * 0.38f, h * 0.56f), Size(w * 0.24f, h * 0.18f))
    drawOval(ToyInk, Offset(w * 0.38f, h * 0.56f), Size(w * 0.24f, h * 0.18f), style = Stroke(u * 0.035f))
    drawCircle(ToyInk, u * 0.025f, Offset(w * 0.45f, h * 0.65f))
    drawCircle(ToyInk, u * 0.025f, Offset(w * 0.55f, h * 0.65f))

    toyEye(w * 0.39f, h * 0.46f, u * 0.055f)
    toyEye(w * 0.61f, h * 0.46f, u * 0.055f)
}

private fun DrawScope.drawFrog() {
    val w = size.width
    val h = size.height
    val u = size.minDimension
    val stroke = toyStroke()
    val skin = Color(0xFF6FC46A)

    // Глаза-бугорки
    drawCircle(skin, u * 0.15f, Offset(w * 0.34f, h * 0.30f))
    drawCircle(skin, u * 0.15f, Offset(w * 0.66f, h * 0.30f))

    // Голова
    drawOval(skin, Offset(w * 0.14f, h * 0.36f), Size(w * 0.72f, h * 0.44f))
    drawOval(
        ToyInk,
        Offset(w * 0.14f, h * 0.36f),
        Size(w * 0.72f, h * 0.44f),
        style = stroke
    )

    drawCircle(skin, u * 0.13f, Offset(w * 0.34f, h * 0.30f))
    drawCircle(skin, u * 0.13f, Offset(w * 0.66f, h * 0.30f))
    drawCircle(ToyInk, u * 0.13f, Offset(w * 0.34f, h * 0.30f), style = Stroke(u * 0.04f))
    drawCircle(ToyInk, u * 0.13f, Offset(w * 0.66f, h * 0.30f), style = Stroke(u * 0.04f))

    toyEye(w * 0.34f, h * 0.30f, u * 0.075f)
    toyEye(w * 0.66f, h * 0.30f, u * 0.075f)

    // Улыбка
    drawArc(
        color = ToyInk,
        startAngle = 20f,
        sweepAngle = 140f,
        useCenter = false,
        topLeft = Offset(w * 0.31f, h * 0.50f),
        size = Size(w * 0.38f, h * 0.22f),
        style = Stroke(width = u * 0.045f, cap = StrokeCap.Round)
    )

    toyBlush(w * 0.24f, h * 0.60f, u * 0.06f)
    toyBlush(w * 0.76f, h * 0.60f, u * 0.06f)
}

private fun DrawScope.drawChick() {
    val w = size.width
    val h = size.height
    val u = size.minDimension
    val stroke = toyStroke()
    val down = Color(0xFFFFE066)

    // Хохолок
    drawCircle(down, u * 0.07f, Offset(w * 0.50f, h * 0.14f))
    drawCircle(down, u * 0.06f, Offset(w * 0.42f, h * 0.18f))

    drawCircle(down, u * 0.32f, Offset(w * 0.5f, h * 0.54f))
    drawCircle(ToyInk, u * 0.32f, Offset(w * 0.5f, h * 0.54f), style = stroke)

    val beak = Path().apply {
        moveTo(w * 0.455f, h * 0.54f)
        lineTo(w * 0.545f, h * 0.54f)
        lineTo(w * 0.50f, h * 0.67f)
        close()
    }
    drawPath(beak, Color(0xFFFF9F43))
    drawPath(beak, ToyInk, style = Stroke(u * 0.035f))

    toyEye(w * 0.40f, h * 0.46f, u * 0.055f)
    toyEye(w * 0.60f, h * 0.46f, u * 0.055f)
    toyBlush(w * 0.30f, h * 0.60f, u * 0.055f)
    toyBlush(w * 0.70f, h * 0.60f, u * 0.055f)
}

private fun DrawScope.drawElephant() {
    val w = size.width
    val h = size.height
    val u = size.minDimension
    val stroke = toyStroke()
    val skin = Color(0xFFA9B7C9)

    // Уши
    drawOval(Color(0xFFBCC8D8), Offset(w * 0.02f, h * 0.30f), Size(w * 0.32f, h * 0.46f))
    drawOval(Color(0xFFBCC8D8), Offset(w * 0.66f, h * 0.30f), Size(w * 0.32f, h * 0.46f))

    // Голова
    drawCircle(skin, u * 0.29f, Offset(w * 0.5f, h * 0.48f))
    drawCircle(ToyInk, u * 0.29f, Offset(w * 0.5f, h * 0.48f), style = stroke)

    // Хобот
    val trunk = Path().apply {
        moveTo(w * 0.44f, h * 0.58f)
        lineTo(w * 0.44f, h * 0.90f)
        lineTo(w * 0.58f, h * 0.90f)
        lineTo(w * 0.58f, h * 0.58f)
        close()
    }
    drawPath(trunk, skin)
    drawPath(trunk, ToyInk, style = stroke)

    toyEye(w * 0.40f, h * 0.42f, u * 0.055f)
    toyEye(w * 0.60f, h * 0.42f, u * 0.055f)
    toyBlush(w * 0.31f, h * 0.56f, u * 0.055f)
    toyBlush(w * 0.69f, h * 0.56f, u * 0.055f)
}

private fun DrawScope.drawRobot() {
    val w = size.width
    val h = size.height
    val u = size.minDimension
    val metal = Color(0xFFB9C6D8)

    // Антенна
    drawLine(ToyInk, Offset(w * 0.5f, h * 0.30f), Offset(w * 0.5f, h * 0.14f), u * 0.05f, cap = StrokeCap.Round)
    drawCircle(Color(0xFFFF7A59), u * 0.06f, Offset(w * 0.5f, h * 0.12f))
    drawCircle(ToyInk, u * 0.06f, Offset(w * 0.5f, h * 0.12f), style = Stroke(u * 0.035f))

    // Голова
    drawRoundRect(
        metal,
        Offset(w * 0.22f, h * 0.28f),
        Size(w * 0.56f, h * 0.50f),
        CornerRadius(u * 0.12f, u * 0.12f)
    )
    drawRoundRect(
        ToyInk,
        Offset(w * 0.22f, h * 0.28f),
        Size(w * 0.56f, h * 0.50f),
        CornerRadius(u * 0.12f, u * 0.12f),
        style = toyStroke()
    )

    // Глаза-экраны
    drawRoundRect(
        Color(0xFF8FE3FF),
        Offset(w * 0.32f, h * 0.40f),
        Size(w * 0.13f, h * 0.13f),
        CornerRadius(u * 0.04f, u * 0.04f)
    )
    drawRoundRect(
        Color(0xFF8FE3FF),
        Offset(w * 0.55f, h * 0.40f),
        Size(w * 0.13f, h * 0.13f),
        CornerRadius(u * 0.04f, u * 0.04f)
    )

    // Рот
    drawLine(ToyInk, Offset(w * 0.38f, h * 0.65f), Offset(w * 0.62f, h * 0.65f), u * 0.05f, cap = StrokeCap.Round)
}

private fun DrawScope.drawDino() {
    val w = size.width
    val h = size.height
    val u = size.minDimension
    val stroke = toyStroke()
    val skin = Color(0xFF6FC58C)
    val spike = Color(0xFF3F9E72)

    // Шипы на спине
    toySpike(w, h, 0.52f, 0.20f, 0.09f, spike)
    toySpike(w, h, 0.68f, 0.26f, 0.09f, spike)
    toySpike(w, h, 0.82f, 0.34f, 0.08f, spike)

    // Хвост
    val tail = Path().apply {
        moveTo(w * 0.80f, h * 0.66f)
        lineTo(w * 0.98f, h * 0.80f)
        lineTo(w * 0.78f, h * 0.86f)
        close()
    }
    drawPath(tail, skin)
    drawPath(tail, ToyInk, style = stroke)

    // Туловище
    drawOval(skin, Offset(w * 0.22f, h * 0.50f), Size(w * 0.60f, h * 0.40f))
    drawOval(
        ToyInk,
        Offset(w * 0.22f, h * 0.50f),
        Size(w * 0.60f, h * 0.40f),
        style = stroke
    )

    // Голова
    drawCircle(skin, u * 0.22f, Offset(w * 0.38f, h * 0.42f))
    drawCircle(ToyInk, u * 0.22f, Offset(w * 0.38f, h * 0.42f), style = stroke)

    toyEye(w * 0.38f, h * 0.38f, u * 0.055f)
    toyBlush(w * 0.26f, h * 0.48f, u * 0.05f)

    // Улыбка
    drawArc(
        color = ToyInk,
        startAngle = 15f,
        sweepAngle = 90f,
        useCenter = false,
        topLeft = Offset(w * 0.24f, h * 0.44f),
        size = Size(w * 0.22f, h * 0.16f),
        style = Stroke(width = u * 0.035f, cap = StrokeCap.Round)
    )
}

private fun DrawScope.drawMystery(tint: Color = Color(0xFFB9C2CC)) {
    val w = size.width
    val h = size.height
    val u = size.minDimension

    drawCircle(tint.copy(alpha = 0.30f), u * 0.42f, Offset(w * 0.5f, h * 0.5f))

    // Силуэт зверька без деталей
    drawCircle(tint, u * 0.08f, Offset(w * 0.36f, h * 0.34f))
    drawCircle(tint, u * 0.08f, Offset(w * 0.64f, h * 0.34f))
    drawCircle(tint, u * 0.21f, Offset(w * 0.5f, h * 0.52f))
    drawOval(tint, Offset(w * 0.32f, h * 0.60f), Size(w * 0.36f, h * 0.24f))
}
