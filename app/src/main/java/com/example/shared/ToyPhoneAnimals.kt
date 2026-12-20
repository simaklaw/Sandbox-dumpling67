package com.example.shared

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke

/**
 * Рисованные друзья «Детского телефончика» вместо системных эмодзи.
 *
 * Виды с существующими портретами в [ToySurpriseIcon] (щенок, котёнок, утёнок,
 * лягушка, поросёнок, цыплёнок) переиспользуются. Для коровки, лошадки, барашка,
 * петушка и зайки — мордочки в том же стиле: простые формы, обводка [PhoneInk],
 * вид одинаков на любом устройстве и не зависит от emoji-шрифта производителя.
 *
 * Ключи совпадают со soundKey из BabyPhoneScreen ("dog", "cat", ...).
 * Неизвестный ключ (и "party" для кнопки «#») — праздничная звезда с конфетти.
 */
@Composable
fun ToyPhoneAnimal(kind: String, modifier: Modifier = Modifier) {
    when (kind) {
        "dog", "cat", "duck", "frog", "chick" -> ToySurpriseIcon(kind, modifier)
        "pig" -> ToySurpriseIcon("piglet", modifier)
        else -> Canvas(modifier) {
            when (kind) {
                "cow" -> drawPhoneCow()
                "horse" -> drawPhoneHorse()
                "sheep" -> drawPhoneSheep()
                "rooster" -> drawPhoneRooster()
                "bunny" -> drawPhoneBunny()
                else -> drawPhoneParty()
            }
        }
    }
}

private val PhoneInk = Color(0xFF31343D)

private fun DrawScope.phoneStroke(): Stroke = Stroke(
    width = size.minDimension * 0.05f,
    cap = StrokeCap.Round,
    join = StrokeJoin.Round
)

private fun DrawScope.phoneEye(cx: Float, cy: Float, r: Float) {
    drawCircle(Color.White, r, Offset(cx, cy))
    drawCircle(PhoneInk, r * 0.62f, Offset(cx, cy))
    drawCircle(Color.White, r * 0.26f, Offset(cx - r * 0.28f, cy - r * 0.28f))
}

private fun DrawScope.phoneBlush(cx: Float, cy: Float, r: Float) {
    drawCircle(Color(0xFFF58FA0).copy(alpha = 0.42f), r, Offset(cx, cy))
}

private fun DrawScope.drawPhoneCow() {
    val w = size.width
    val h = size.height
    val u = size.minDimension
    val stroke = phoneStroke()
    val fur = Color.White

    // Уши
    drawOval(Color(0xFFF3D9E4), Offset(w * 0.02f, h * 0.30f), Size(w * 0.24f, h * 0.16f))
    drawOval(Color(0xFFF3D9E4), Offset(w * 0.74f, h * 0.30f), Size(w * 0.24f, h * 0.16f))
    drawOval(PhoneInk, Offset(w * 0.02f, h * 0.30f), Size(w * 0.24f, h * 0.16f), style = stroke)
    drawOval(PhoneInk, Offset(w * 0.74f, h * 0.30f), Size(w * 0.24f, h * 0.16f), style = stroke)

    // Голова
    drawCircle(fur, u * 0.32f, Offset(w * 0.5f, h * 0.52f))
    drawCircle(PhoneInk, u * 0.32f, Offset(w * 0.5f, h * 0.52f), style = stroke)

    // Пятнышки
    drawCircle(Color(0xFF3A3A3A), u * 0.075f, Offset(w * 0.68f, h * 0.36f))
    drawCircle(Color(0xFF3A3A3A), u * 0.05f, Offset(w * 0.30f, h * 0.50f))

    // Чёлка
    drawOval(Color(0xFF3A3A3A), Offset(w * 0.36f, h * 0.20f), Size(w * 0.28f, h * 0.12f))

    // Морда
    drawOval(Color(0xFFF6CBD8), Offset(w * 0.31f, h * 0.54f), Size(w * 0.38f, h * 0.30f))
    drawOval(PhoneInk, Offset(w * 0.31f, h * 0.54f), Size(w * 0.38f, h * 0.30f), style = Stroke(u * 0.035f))
    drawCircle(PhoneInk, u * 0.028f, Offset(w * 0.42f, h * 0.68f))
    drawCircle(PhoneInk, u * 0.028f, Offset(w * 0.58f, h * 0.68f))

    phoneEye(w * 0.40f, h * 0.44f, u * 0.055f)
    phoneEye(w * 0.60f, h * 0.44f, u * 0.055f)
}

private fun DrawScope.drawPhoneHorse() {
    val w = size.width
    val h = size.height
    val u = size.minDimension
    val stroke = phoneStroke()
    val coat = Color(0xFFB9835A)
    val mane = Color(0xFF7A4A2B)

    // Уши
    val earLeft = Path().apply {
        moveTo(w * 0.30f, h * 0.26f)
        lineTo(w * 0.34f, h * 0.06f)
        lineTo(w * 0.44f, h * 0.22f)
        close()
    }
    val earRight = Path().apply {
        moveTo(w * 0.70f, h * 0.26f)
        lineTo(w * 0.66f, h * 0.06f)
        lineTo(w * 0.56f, h * 0.22f)
        close()
    }
    drawPath(earLeft, coat)
    drawPath(earRight, coat)
    drawPath(earLeft, PhoneInk, style = stroke)
    drawPath(earRight, PhoneInk, style = stroke)

    // Голова с вытянутой мордой
    drawOval(coat, Offset(w * 0.28f, h * 0.18f), Size(w * 0.44f, h * 0.66f))
    drawOval(PhoneInk, Offset(w * 0.28f, h * 0.18f), Size(w * 0.44f, h * 0.66f), style = stroke)

    // Грива-гребень
    drawOval(mane, Offset(w * 0.38f, h * 0.08f), Size(w * 0.24f, h * 0.22f))
    drawCircle(mane, u * 0.055f, Offset(w * 0.34f, h * 0.24f))
    drawCircle(mane, u * 0.055f, Offset(w * 0.66f, h * 0.24f))

    // Нос
    drawCircle(PhoneInk, u * 0.028f, Offset(w * 0.43f, h * 0.74f))
    drawCircle(PhoneInk, u * 0.028f, Offset(w * 0.57f, h * 0.74f))

    phoneEye(w * 0.415f, h * 0.40f, u * 0.05f)
    phoneEye(w * 0.585f, h * 0.40f, u * 0.05f)
    phoneBlush(w * 0.34f, h * 0.56f, u * 0.05f)
    phoneBlush(w * 0.66f, h * 0.56f, u * 0.05f)
}

private fun DrawScope.drawPhoneSheep() {
    val w = size.width
    val h = size.height
    val u = size.minDimension
    val stroke = phoneStroke()
    val wool = Color.White
    val face = Color(0xFF8A7B72)

    // Уши
    drawOval(face, Offset(w * 0.06f, h * 0.40f), Size(w * 0.22f, h * 0.14f))
    drawOval(face, Offset(w * 0.72f, h * 0.40f), Size(w * 0.22f, h * 0.14f))

    // Облачко шерсти
    val puffs = listOf(
        0.5f to 0.40f, 0.30f to 0.44f, 0.70f to 0.44f,
        0.38f to 0.28f, 0.62f to 0.28f, 0.5f to 0.22f
    )
    for ((fx, fy) in puffs) {
        drawCircle(wool, u * 0.22f, Offset(w * fx, h * fy))
        drawCircle(PhoneInk, u * 0.22f, Offset(w * fx, h * fy), style = stroke)
    }

    // Личико
    drawOval(face, Offset(w * 0.30f, h * 0.34f), Size(w * 0.40f, h * 0.46f))
    drawOval(PhoneInk, Offset(w * 0.30f, h * 0.34f), Size(w * 0.40f, h * 0.46f), style = Stroke(u * 0.04f))

    phoneEye(w * 0.42f, h * 0.52f, u * 0.05f)
    phoneEye(w * 0.58f, h * 0.52f, u * 0.05f)
    drawCircle(PhoneInk, u * 0.024f, Offset(w * 0.465f, h * 0.66f))
    drawCircle(PhoneInk, u * 0.024f, Offset(w * 0.535f, h * 0.66f))
    phoneBlush(w * 0.36f, h * 0.62f, u * 0.045f)
    phoneBlush(w * 0.64f, h * 0.62f, u * 0.045f)
}

private fun DrawScope.drawPhoneRooster() {
    val w = size.width
    val h = size.height
    val u = size.minDimension
    val stroke = phoneStroke()
    val body = Color.White

    // Гребень
    val comb = Color(0xFFFF6F61)
    drawCircle(comb, u * 0.10f, Offset(w * 0.38f, h * 0.16f))
    drawCircle(comb, u * 0.12f, Offset(w * 0.50f, h * 0.12f))
    drawCircle(comb, u * 0.10f, Offset(w * 0.62f, h * 0.16f))

    // Голова
    drawCircle(body, u * 0.30f, Offset(w * 0.5f, h * 0.52f))
    drawCircle(PhoneInk, u * 0.30f, Offset(w * 0.5f, h * 0.52f), style = stroke)

    // Клюв
    val beak = Path().apply {
        moveTo(w * 0.455f, h * 0.52f)
        lineTo(w * 0.545f, h * 0.52f)
        lineTo(w * 0.50f, h * 0.64f)
        close()
    }
    drawPath(beak, Color(0xFFFF9F43))
    drawPath(beak, PhoneInk, style = Stroke(u * 0.035f))

    // Бородка
    drawOval(comb, Offset(w * 0.42f, h * 0.62f), Size(w * 0.16f, h * 0.20f))
    drawOval(PhoneInk, Offset(w * 0.42f, h * 0.62f), Size(w * 0.16f, h * 0.20f), style = Stroke(u * 0.03f))

    phoneEye(w * 0.405f, h * 0.44f, u * 0.055f)
    phoneEye(w * 0.595f, h * 0.44f, u * 0.055f)
}

private fun DrawScope.drawPhoneBunny() {
    val w = size.width
    val h = size.height
    val u = size.minDimension
    val stroke = phoneStroke()
    val fur = Color(0xFFEFE6DE)
    val inner = Color(0xFFF6B8C6)

    // Длинные уши
    drawOval(fur, Offset(w * 0.24f, h * 0.02f), Size(w * 0.18f, h * 0.42f))
    drawOval(fur, Offset(w * 0.58f, h * 0.02f), Size(w * 0.18f, h * 0.42f))
    drawOval(PhoneInk, Offset(w * 0.24f, h * 0.02f), Size(w * 0.18f, h * 0.42f), style = stroke)
    drawOval(PhoneInk, Offset(w * 0.58f, h * 0.02f), Size(w * 0.18f, h * 0.42f), style = stroke)
    drawOval(inner, Offset(w * 0.28f, h * 0.08f), Size(w * 0.10f, h * 0.30f))
    drawOval(inner, Offset(w * 0.62f, h * 0.08f), Size(w * 0.10f, h * 0.30f))

    // Голова
    drawCircle(fur, u * 0.30f, Offset(w * 0.5f, h * 0.62f))
    drawCircle(PhoneInk, u * 0.30f, Offset(w * 0.5f, h * 0.62f), style = stroke)

    // Носик и зубки
    val nose = Path().apply {
        moveTo(w * 0.465f, h * 0.635f)
        lineTo(w * 0.535f, h * 0.635f)
        lineTo(w * 0.50f, h * 0.685f)
        close()
    }
    drawPath(nose, Color(0xFFE4798C))
    drawRoundRect(
        Color.White,
        Offset(w * 0.455f, h * 0.70f),
        Size(w * 0.09f, h * 0.11f),
        androidx.compose.ui.geometry.CornerRadius(u * 0.03f, u * 0.03f)
    )
    drawRoundRect(
        PhoneInk,
        Offset(w * 0.455f, h * 0.70f),
        Size(w * 0.09f, h * 0.11f),
        androidx.compose.ui.geometry.CornerRadius(u * 0.03f, u * 0.03f),
        style = Stroke(u * 0.028f)
    )

    phoneEye(w * 0.405f, h * 0.555f, u * 0.055f)
    phoneEye(w * 0.595f, h * 0.555f, u * 0.055f)
    phoneBlush(w * 0.31f, h * 0.66f, u * 0.055f)
    phoneBlush(w * 0.69f, h * 0.66f, u * 0.055f)
}

/** Праздничная звезда с конфетти — для кнопки «#» и приветствий. */
private fun DrawScope.drawPhoneParty() {
    val w = size.width
    val h = size.height
    val u = size.minDimension

    // Конфетти
    drawCircle(Color(0xFFFF6F61), u * 0.055f, Offset(w * 0.16f, h * 0.28f))
    drawCircle(Color(0xFF4C8FD1), u * 0.055f, Offset(w * 0.84f, h * 0.30f))
    drawCircle(Color(0xFF6FC46A), u * 0.05f, Offset(w * 0.22f, h * 0.76f))
    drawCircle(Color(0xFFFF80AB), u * 0.05f, Offset(w * 0.78f, h * 0.74f))

    // Звезда
    val cx = w * 0.5f
    val cy = h * 0.52f
    val outer = u * 0.36f
    val inner = outer * 0.44f
    val star = Path()
    for (i in 0 until 10) {
        val radius = if (i % 2 == 0) outer else inner
        val angle = -Math.PI / 2 + i * Math.PI / 5
        val x = cx + (radius * kotlin.math.cos(angle)).toFloat()
        val y = cy + (radius * kotlin.math.sin(angle)).toFloat()
        if (i == 0) star.moveTo(x, y) else star.lineTo(x, y)
    }
    star.close()
    drawPath(star, Color(0xFFF2B64A))
    drawPath(star, PhoneInk, style = phoneStroke())

    // Глазки и улыбка на звезде
    phoneEye(w * 0.44f, h * 0.49f, u * 0.045f)
    phoneEye(w * 0.56f, h * 0.49f, u * 0.045f)
    drawArc(
        color = PhoneInk,
        startAngle = 20f,
        sweepAngle = 140f,
        useCenter = false,
        topLeft = Offset(w * 0.415f, h * 0.505f),
        size = Size(w * 0.17f, h * 0.11f),
        style = Stroke(width = u * 0.035f, cap = StrokeCap.Round)
    )
}
