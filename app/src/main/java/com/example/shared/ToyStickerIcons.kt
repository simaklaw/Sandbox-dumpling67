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
 * Рисованные наклейки Дамплинг-раннера вместо системных эмодзи.
 *
 * Поле `emoji` в Room-сущности StickerEntity сохраняется ради совместимости
 * сейвов, а отображение выбирается по стабильному id наклейки
 * ("stk_first_step", ...). Ключи "ice", "pan", "cloud", "rocket" — для
 * биомных чипов HUD и кнопок альбома. Неизвестный ключ — звёздочка.
 *
 * Системные эмодзи по-разному рендерятся на Samsung/Xiaomi/Huawei/AOSP,
 * рисованные значки одинаковы на всех устройствах и масштабируются без потерь.
 */
@Composable
fun ToyStickerIcon(kind: String, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        when (kind) {
            "stk_rainbow_garden" -> drawStickerRainbowGarden()
            "stk_surprise_collection" -> drawStickerGiftBox()
            "stk_shape_master" -> drawStickerShapeMaster()
            "stk_first_step" -> drawStickerDumpling()
            "stk_crispy_toast" -> drawStickerToast()
            "stk_ice_crystal" -> drawStickerSnowflake()
            "stk_polar_bear" -> drawStickerPenguin()
            "stk_glacier_slide" -> drawStickerSkate()
            "stk_ice_cream" -> drawStickerIceCream()
            "stk_cloud_walker", "cloud" -> drawStickerCloud()
            "stk_steamy_kettle" -> drawStickerKettle()
            "stk_rainbow_jelly" -> drawStickerJelly()
            "stk_golden_six" -> drawStickerTrophy()
            "stk_shield_master" -> drawStickerShield()
            "stk_cosmic_pelmen", "rocket" -> drawStickerRocket()
            "ice" -> drawStickerIceCube()
            "pan" -> drawStickerPan()
            else -> drawStickerStar()
        }
    }
}

private val StickerInk = Color(0xFF31343D)

private fun DrawScope.stickerStroke(): Stroke = Stroke(
    width = size.minDimension * 0.05f,
    cap = StrokeCap.Round,
    join = StrokeJoin.Round
)

private fun DrawScope.stickerEye(cx: Float, cy: Float, r: Float) {
    drawCircle(Color.White, r, Offset(cx, cy))
    drawCircle(StickerInk, r * 0.62f, Offset(cx, cy))
    drawCircle(Color.White, r * 0.26f, Offset(cx - r * 0.28f, cy - r * 0.28f))
}

private fun DrawScope.stickerBlush(cx: Float, cy: Float, r: Float) {
    drawCircle(Color(0xFFF58FA0).copy(alpha = 0.42f), r, Offset(cx, cy))
}

/** Радуга над цветком: награда «Дождика» за первый полный цикл роста. */
private fun DrawScope.drawStickerRainbowGarden() {
    val w = size.width
    val h = size.height
    val u = size.minDimension
    val stroke = stickerStroke()
    val bands = listOf(
        Color(0xFFFF5252), Color(0xFFFFA53F), Color(0xFFFFE23F),
        Color(0xFF5BDB82), Color(0xFF4FC3F7), Color(0xFF5C6BFF)
    )

    bands.forEachIndexed { i, color ->
        val inset = i * u * 0.075f
        drawArc(
            color = color,
            startAngle = 180f,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = Offset(w * 0.08f + inset, h * 0.10f + inset),
            size = Size(w * 0.84f - inset * 2f, h * 0.74f - inset * 2f),
            style = Stroke(width = u * 0.078f, cap = StrokeCap.Round)
        )
    }
    drawLine(Color(0xFF4FA043), Offset(w * 0.50f, h * 0.86f), Offset(w * 0.50f, h * 0.64f), u * 0.055f, cap = StrokeCap.Round)
    drawOval(Color(0xFF6BCB5A), Offset(w * 0.365f, h * 0.71f), Size(w * 0.13f, h * 0.075f))
    drawOval(Color(0xFF4FA043), Offset(w * 0.505f, h * 0.745f), Size(w * 0.13f, h * 0.075f))

    for (k in 0 until 5) {
        val angle = kotlin.math.PI * 2.0 * k / 5.0 - kotlin.math.PI / 2.0
        val px = w * 0.50f + kotlin.math.cos(angle).toFloat() * u * 0.105f
        val py = h * 0.58f + kotlin.math.sin(angle).toFloat() * u * 0.105f
        drawCircle(Color(0xFFFF7AB6), u * 0.075f, Offset(px, py))
        drawCircle(StickerInk, u * 0.075f, Offset(px, py), style = stroke)
    }
    drawCircle(Color(0xFFFFD84D), u * 0.085f, Offset(w * 0.50f, h * 0.58f))
    drawCircle(StickerInk, u * 0.085f, Offset(w * 0.50f, h * 0.58f), style = stroke)
    stickerEye(w * 0.455f, h * 0.57f, u * 0.032f)
    stickerEye(w * 0.545f, h * 0.57f, u * 0.032f)
}

/** Коробочка с бантами: награда за полную коллекцию героев «Сюрпризов». */
private fun DrawScope.drawStickerGiftBox() {
    val w = size.width
    val h = size.height
    val u = size.minDimension
    val stroke = stickerStroke()
    val box = Color(0xFFFF8FC7)
    val ribbon = Color(0xFFFFD84D)

    drawOval(ribbon, Offset(w * 0.18f, h * 0.10f), Size(w * 0.29f, h * 0.18f))
    drawOval(StickerInk, Offset(w * 0.18f, h * 0.10f), Size(w * 0.29f, h * 0.18f), style = stroke)
    drawOval(ribbon, Offset(w * 0.53f, h * 0.10f), Size(w * 0.29f, h * 0.18f))
    drawOval(StickerInk, Offset(w * 0.53f, h * 0.10f), Size(w * 0.29f, h * 0.18f), style = stroke)

    drawRoundRect(Color(0xFFFF6CAD), Offset(w * 0.13f, h * 0.31f), Size(w * 0.74f, h * 0.16f), CornerRadius(u * 0.06f, u * 0.06f))
    drawRoundRect(StickerInk, Offset(w * 0.13f, h * 0.31f), Size(w * 0.74f, h * 0.16f), CornerRadius(u * 0.06f, u * 0.06f), style = stroke)
    drawRoundRect(box, Offset(w * 0.19f, h * 0.47f), Size(w * 0.62f, h * 0.41f), CornerRadius(u * 0.06f, u * 0.06f))
    drawRoundRect(StickerInk, Offset(w * 0.19f, h * 0.47f), Size(w * 0.62f, h * 0.41f), CornerRadius(u * 0.06f, u * 0.06f), style = stroke)
    drawRoundRect(ribbon, Offset(w * 0.455f, h * 0.31f), Size(w * 0.09f, h * 0.57f), CornerRadius(u * 0.03f, u * 0.03f))
    drawCircle(ribbon, u * 0.065f, Offset(w * 0.50f, h * 0.24f))
    drawCircle(StickerInk, u * 0.065f, Offset(w * 0.50f, h * 0.24f), style = stroke)

    stickerEye(w * 0.39f, h * 0.62f, u * 0.045f)
    stickerEye(w * 0.61f, h * 0.62f, u * 0.045f)
    stickerBlush(w * 0.285f, h * 0.70f, u * 0.05f)
    stickerBlush(w * 0.715f, h * 0.70f, u * 0.05f)
    drawStarAt(w * 0.50f, h * 0.74f, u * 0.055f, Color.White)
}

/** Три фигуры сортировщика: награда высшего уровня, где цвет больше не подсказывает. */
private fun DrawScope.drawStickerShapeMaster() {
    val w = size.width
    val h = size.height
    val u = size.minDimension
    val stroke = stickerStroke()

    val heart = Path().apply {
        moveTo(w * 0.695f, h * 0.33f)
        cubicTo(w * 0.655f, h * 0.23f, w * 0.545f, h * 0.23f, w * 0.525f, h * 0.34f)
        cubicTo(w * 0.505f, h * 0.45f, w * 0.58f, h * 0.525f, w * 0.695f, h * 0.63f)
        cubicTo(w * 0.81f, h * 0.525f, w * 0.885f, h * 0.45f, w * 0.865f, h * 0.34f)
        cubicTo(w * 0.845f, h * 0.23f, w * 0.735f, h * 0.23f, w * 0.695f, h * 0.33f)
        close()
    }
    drawPath(heart, Color(0xFFFF7AB6))
    drawPath(heart, StickerInk, style = stroke)

    drawCircle(Color(0xFF56B9F5), u * 0.20f, Offset(w * 0.29f, h * 0.31f))
    drawCircle(StickerInk, u * 0.20f, Offset(w * 0.29f, h * 0.31f), style = stroke)
    stickerEye(w * 0.255f, h * 0.30f, u * 0.035f)
    stickerEye(w * 0.325f, h * 0.30f, u * 0.035f)

    drawRoundRect(Color(0xFFFFD84D), Offset(w * 0.13f, h * 0.55f), Size(w * 0.34f, h * 0.32f), CornerRadius(u * 0.07f, u * 0.07f))
    drawRoundRect(StickerInk, Offset(w * 0.13f, h * 0.55f), Size(w * 0.34f, h * 0.32f), CornerRadius(u * 0.07f, u * 0.07f), style = stroke)
    stickerEye(w * 0.265f, h * 0.69f, u * 0.035f)
    stickerEye(w * 0.335f, h * 0.69f, u * 0.035f)

    drawStarAt(w * 0.695f, h * 0.76f, u * 0.155f, Color(0xFFF2C14E))
    drawStarAt(w * 0.695f, h * 0.76f, u * 0.155f, StickerInk, strokeOnly = true)
}

private fun DrawScope.drawStickerDumpling() {
    val w = size.width
    val h = size.height
    val u = size.minDimension
    val stroke = stickerStroke()
    val dough = Color(0xFFFBEED8)

    // Тело пельменя: «лавровый лист» с гребешком
    val body = Path().apply {
        moveTo(w * 0.12f, h * 0.52f)
        quadraticTo(w * 0.18f, h * 0.22f, w * 0.42f, h * 0.18f)
        quadraticTo(w * 0.50f, h * 0.05f, w * 0.58f, h * 0.18f)
        quadraticTo(w * 0.82f, h * 0.22f, w * 0.88f, h * 0.52f)
        quadraticTo(w * 0.80f, h * 0.84f, w * 0.50f, h * 0.86f)
        quadraticTo(w * 0.20f, h * 0.84f, w * 0.12f, h * 0.52f)
        close()
    }
    drawPath(body, dough)
    drawPath(body, StickerInk, style = stroke)

    // Складочки защипа
    drawCircle(Color(0xFFF2DDB6), u * 0.055f, Offset(w * 0.34f, h * 0.24f))
    drawCircle(Color(0xFFF2DDB6), u * 0.055f, Offset(w * 0.50f, h * 0.20f))
    drawCircle(Color(0xFFF2DDB6), u * 0.055f, Offset(w * 0.66f, h * 0.24f))

    stickerEye(w * 0.405f, h * 0.52f, u * 0.055f)
    stickerEye(w * 0.595f, h * 0.52f, u * 0.055f)
    stickerBlush(w * 0.30f, h * 0.62f, u * 0.055f)
    stickerBlush(w * 0.70f, h * 0.62f, u * 0.055f)

    drawArc(
        color = StickerInk,
        startAngle = 20f,
        sweepAngle = 140f,
        useCenter = false,
        topLeft = Offset(w * 0.425f, h * 0.575f),
        size = Size(w * 0.15f, h * 0.10f),
        style = Stroke(width = u * 0.035f, cap = StrokeCap.Round)
    )
}

private fun DrawScope.drawStickerToast() {
    val w = size.width
    val h = size.height
    val u = size.minDimension
    val stroke = stickerStroke()
    val crust = Color(0xFFFFB74D)

    // Ломтик тоста
    val slice = Path().apply {
        moveTo(w * 0.24f, h * 0.30f)
        quadraticTo(w * 0.10f, h * 0.12f, w * 0.32f, h * 0.09f)
        quadraticTo(w * 0.50f, h * 0.03f, w * 0.68f, h * 0.09f)
        quadraticTo(w * 0.90f, h * 0.12f, w * 0.76f, h * 0.30f)
        lineTo(w * 0.76f, h * 0.88f)
        lineTo(w * 0.24f, h * 0.88f)
        close()
    }
    drawPath(slice, crust)
    drawPath(slice, StickerInk, style = stroke)

    // Мякиш
    val crumb = Path().apply {
        moveTo(w * 0.33f, h * 0.32f)
        quadraticTo(w * 0.24f, h * 0.19f, w * 0.39f, h * 0.17f)
        quadraticTo(w * 0.50f, h * 0.12f, w * 0.61f, h * 0.17f)
        quadraticTo(w * 0.76f, h * 0.19f, w * 0.67f, h * 0.32f)
        lineTo(w * 0.67f, h * 0.79f)
        lineTo(w * 0.33f, h * 0.79f)
        close()
    }
    drawPath(crumb, Color(0xFFFFF3D6))

    // Кунжутики
    drawCircle(Color(0xFFEF9E45), u * 0.022f, Offset(w * 0.42f, h * 0.30f))
    drawCircle(Color(0xFFEF9E45), u * 0.022f, Offset(w * 0.59f, h * 0.42f))
    drawCircle(Color(0xFFEF9E45), u * 0.022f, Offset(w * 0.50f, h * 0.66f))

    stickerEye(w * 0.425f, h * 0.50f, u * 0.048f)
    stickerEye(w * 0.575f, h * 0.50f, u * 0.048f)
    stickerBlush(w * 0.345f, h * 0.60f, u * 0.045f)
    stickerBlush(w * 0.655f, h * 0.60f, u * 0.045f)
}

private fun DrawScope.drawStickerSnowflake() {
    val w = size.width
    val h = size.height
    val u = size.minDimension
    val cx = w * 0.5f
    val cy = h * 0.5f
    val r = u * 0.40f
    val ice = Color(0xFF4FC3E8)
    val sw = u * 0.075f

    for (i in 0 until 6) {
        val a = (i * 60f - 90f) * (Math.PI / 180.0).toFloat()
        val ex = cx + r * kotlin.math.cos(a)
        val ey = cy + r * kotlin.math.sin(a)
        drawLine(ice, Offset(cx, cy), Offset(ex, ey), sw, cap = StrokeCap.Round)
        // Боковые лучики
        val m = r * 0.55f
        val mx = cx + m * kotlin.math.cos(a)
        val my = cy + m * kotlin.math.sin(a)
        for (d in listOf(-0.7f, 0.7f)) {
            val ba = a + d
            drawLine(
                ice,
                Offset(mx, my),
                Offset(mx + r * 0.30f * kotlin.math.cos(ba), my + r * 0.30f * kotlin.math.sin(ba)),
                sw * 0.8f,
                cap = StrokeCap.Round
            )
        }
    }
    drawCircle(ice, u * 0.10f, Offset(cx, cy))
    drawCircle(Color.White, u * 0.055f, Offset(cx, cy))
}

private fun DrawScope.drawStickerPenguin() {
    val w = size.width
    val h = size.height
    val u = size.minDimension
    val stroke = stickerStroke()
    val top = Color(0xFF3E4C5E)

    // Лапки
    drawOval(Color(0xFFFF9F43), Offset(w * 0.28f, h * 0.87f), Size(w * 0.20f, h * 0.07f))
    drawOval(Color(0xFFFF9F43), Offset(w * 0.52f, h * 0.87f), Size(w * 0.20f, h * 0.07f))

    // Тело
    drawOval(top, Offset(w * 0.18f, h * 0.10f), Size(w * 0.64f, h * 0.80f))
    drawOval(StickerInk, Offset(w * 0.18f, h * 0.10f), Size(w * 0.64f, h * 0.80f), style = stroke)

    // Животик
    drawOval(Color.White, Offset(w * 0.295f, h * 0.34f), Size(w * 0.41f, h * 0.50f))

    // Крылышки
    drawOval(top, Offset(w * 0.07f, h * 0.40f), Size(w * 0.16f, h * 0.34f))
    drawOval(top, Offset(w * 0.77f, h * 0.40f), Size(w * 0.16f, h * 0.34f))

    // Клюв
    val beak = Path().apply {
        moveTo(w * 0.455f, h * 0.27f)
        lineTo(w * 0.545f, h * 0.27f)
        lineTo(w * 0.50f, h * 0.36f)
        close()
    }
    drawPath(beak, Color(0xFFFF9F43))

    stickerEye(w * 0.41f, h * 0.215f, u * 0.05f)
    stickerEye(w * 0.59f, h * 0.215f, u * 0.05f)
    stickerBlush(w * 0.31f, h * 0.30f, u * 0.048f)
    stickerBlush(w * 0.69f, h * 0.30f, u * 0.048f)
}

private fun DrawScope.drawStickerSkate() {
    val w = size.width
    val h = size.height
    val u = size.minDimension
    val stroke = stickerStroke()
    val boot = Color(0xFF4C8FD1)

    // Ботинок конька
    val shape = Path().apply {
        moveTo(w * 0.20f, h * 0.14f)
        lineTo(w * 0.44f, h * 0.14f)
        lineTo(w * 0.44f, h * 0.50f)
        lineTo(w * 0.78f, h * 0.50f)
        quadraticTo(w * 0.86f, h * 0.60f, w * 0.76f, h * 0.66f)
        lineTo(w * 0.20f, h * 0.66f)
        close()
    }
    drawPath(shape, boot)
    drawPath(shape, StickerInk, style = stroke)

    // Шнурки
    val lace = Stroke(width = u * 0.035f, cap = StrokeCap.Round)
    drawLine(Color.White, Offset(w * 0.26f, h * 0.24f), Offset(w * 0.38f, h * 0.24f), u * 0.035f, cap = StrokeCap.Round)
    drawLine(Color.White, Offset(w * 0.26f, h * 0.34f), Offset(w * 0.38f, h * 0.34f), u * 0.035f, cap = StrokeCap.Round)
    drawLine(Color.White, Offset(w * 0.26f, h * 0.44f), Offset(w * 0.38f, h * 0.44f), u * 0.035f, cap = StrokeCap.Round)

    // Подошва и лезвие
    drawRoundRect(Color.White, Offset(w * 0.18f, h * 0.66f), Size(w * 0.60f, h * 0.08f), CornerRadius(u * 0.04f, u * 0.04f))
    drawLine(Color(0xFF8FA6B8), Offset(w * 0.14f, h * 0.86f), Offset(w * 0.84f, h * 0.86f), u * 0.06f, cap = StrokeCap.Round)
    drawLine(Color(0xFF8FA6B8), Offset(w * 0.34f, h * 0.74f), Offset(w * 0.34f, h * 0.86f), u * 0.045f, cap = StrokeCap.Round)
    drawLine(Color(0xFF8FA6B8), Offset(w * 0.62f, h * 0.74f), Offset(w * 0.62f, h * 0.86f), u * 0.045f, cap = StrokeCap.Round)
}

private fun DrawScope.drawStickerIceCream() {
    val w = size.width
    val h = size.height
    val u = size.minDimension
    val stroke = stickerStroke()

    // Рожок
    val cone = Path().apply {
        moveTo(w * 0.28f, h * 0.50f)
        lineTo(w * 0.72f, h * 0.50f)
        lineTo(w * 0.50f, h * 0.94f)
        close()
    }
    drawPath(cone, Color(0xFFEFB06A))
    drawPath(cone, StickerInk, style = stroke)
    drawLine(Color(0xFFD68F34), Offset(w * 0.36f, h * 0.62f), Offset(w * 0.56f, h * 0.82f), u * 0.03f)
    drawLine(Color(0xFFD68F34), Offset(w * 0.64f, h * 0.62f), Offset(w * 0.44f, h * 0.82f), u * 0.03f)

    // Шарики пломбира
    drawCircle(Color(0xFFFFF7EE), u * 0.27f, Offset(w * 0.5f, h * 0.36f))
    drawCircle(StickerInk, u * 0.27f, Offset(w * 0.5f, h * 0.36f), style = stroke)
    drawCircle(Color(0xFFFFC9D6), u * 0.13f, Offset(w * 0.5f, h * 0.16f))

    // Вишенка
    drawCircle(Color(0xFFEF5350), u * 0.065f, Offset(w * 0.5f, h * 0.10f))
    drawLine(Color(0xFF7A4A2B), Offset(w * 0.50f, h * 0.08f), Offset(w * 0.57f, h * 0.03f), u * 0.03f, cap = StrokeCap.Round)

    stickerEye(w * 0.425f, h * 0.36f, u * 0.045f)
    stickerEye(w * 0.575f, h * 0.36f, u * 0.045f)
    stickerBlush(w * 0.34f, h * 0.45f, u * 0.045f)
    stickerBlush(w * 0.66f, h * 0.45f, u * 0.045f)
}

private fun DrawScope.drawStickerCloud() {
    val w = size.width
    val h = size.height
    val u = size.minDimension
    val stroke = stickerStroke()
    val puff = Color(0xFFEAF6FE)

    // Пушистое облачко
    drawCircle(puff, u * 0.20f, Offset(w * 0.32f, h * 0.58f))
    drawCircle(puff, u * 0.26f, Offset(w * 0.52f, h * 0.46f))
    drawCircle(puff, u * 0.19f, Offset(w * 0.72f, h * 0.58f))
    drawRoundRect(puff, Offset(w * 0.16f, h * 0.50f), Size(w * 0.68f, h * 0.28f), CornerRadius(u * 0.14f, u * 0.14f))
    drawRoundRect(StickerInk, Offset(w * 0.16f, h * 0.50f), Size(w * 0.68f, h * 0.28f), CornerRadius(u * 0.14f, u * 0.14f), style = stroke)
    drawCircle(StickerInk, u * 0.26f, Offset(w * 0.52f, h * 0.46f), style = stroke)

    stickerEye(w * 0.43f, h * 0.58f, u * 0.045f)
    stickerEye(w * 0.60f, h * 0.58f, u * 0.045f)
    stickerBlush(w * 0.335f, h * 0.66f, u * 0.045f)
    stickerBlush(w * 0.695f, h * 0.66f, u * 0.045f)
}

private fun DrawScope.drawStickerKettle() {
    val w = size.width
    val h = size.height
    val u = size.minDimension
    val stroke = stickerStroke()
    val steel = Color(0xFFB9D2E4)

    // Пар
    drawCircle(Color.White.copy(alpha = 0.9f), u * 0.07f, Offset(w * 0.70f, h * 0.12f))
    drawCircle(Color.White.copy(alpha = 0.9f), u * 0.055f, Offset(w * 0.79f, h * 0.05f))

    // Ручка-дуга
    drawArc(
        color = StickerInk,
        startAngle = 180f,
        sweepAngle = 180f,
        useCenter = false,
        topLeft = Offset(w * 0.30f, h * 0.06f),
        size = Size(w * 0.40f, h * 0.30f),
        style = Stroke(width = u * 0.05f, cap = StrokeCap.Round)
    )

    // Носик справа
    val spout = Path().apply {
        moveTo(w * 0.68f, h * 0.42f)
        lineTo(w * 0.92f, h * 0.26f)
        lineTo(w * 0.86f, h * 0.48f)
        lineTo(w * 0.70f, h * 0.56f)
        close()
    }
    drawPath(spout, steel)
    drawPath(spout, StickerInk, style = stroke)

    // Корпус
    drawOval(steel, Offset(w * 0.16f, h * 0.30f), Size(w * 0.56f, h * 0.60f))
    drawOval(StickerInk, Offset(w * 0.16f, h * 0.30f), Size(w * 0.56f, h * 0.60f), style = stroke)

    // Крышка
    drawOval(Color(0xFF8FB4D2), Offset(w * 0.34f, h * 0.24f), Size(w * 0.20f, h * 0.12f))
    drawCircle(StickerInk, u * 0.045f, Offset(w * 0.44f, h * 0.255f))

    stickerEye(w * 0.375f, h * 0.56f, u * 0.05f)
    stickerEye(w * 0.505f, h * 0.56f, u * 0.05f)
    stickerBlush(w * 0.28f, h * 0.66f, u * 0.05f)
    stickerBlush(w * 0.60f, h * 0.66f, u * 0.05f)
}

private fun DrawScope.drawStickerJelly() {
    val w = size.width
    val h = size.height
    val u = size.minDimension
    val stroke = stickerStroke()

    // Купол желе
    val dome = Path().apply {
        moveTo(w * 0.16f, h * 0.78f)
        lineTo(w * 0.16f, h * 0.58f)
        quadraticTo(w * 0.18f, h * 0.20f, w * 0.50f, h * 0.16f)
        quadraticTo(w * 0.82f, h * 0.20f, w * 0.84f, h * 0.58f)
        lineTo(w * 0.84f, h * 0.78f)
        close()
    }
    drawPath(dome, Color(0xFFFF9EC4))
    drawPath(dome, StickerInk, style = stroke)

    // Радужные слои
    drawLine(Color(0xFFFFD93D), Offset(w * 0.17f, h * 0.56f), Offset(w * 0.83f, h * 0.56f), u * 0.065f)
    drawLine(Color(0xFF6FE3A6), Offset(w * 0.17f, h * 0.66f), Offset(w * 0.83f, h * 0.66f), u * 0.065f)

    // Блюдце
    drawRoundRect(Color.White, Offset(w * 0.08f, h * 0.78f), Size(w * 0.84f, h * 0.12f), CornerRadius(u * 0.06f, u * 0.06f))
    drawRoundRect(StickerInk, Offset(w * 0.08f, h * 0.78f), Size(w * 0.84f, h * 0.12f), CornerRadius(u * 0.06f, u * 0.06f), style = stroke)

    stickerEye(w * 0.415f, h * 0.38f, u * 0.05f)
    stickerEye(w * 0.585f, h * 0.38f, u * 0.05f)
    stickerBlush(w * 0.30f, h * 0.47f, u * 0.05f)
    stickerBlush(w * 0.70f, h * 0.47f, u * 0.05f)
}

private fun DrawScope.drawStickerTrophy() {
    val w = size.width
    val h = size.height
    val u = size.minDimension
    val stroke = stickerStroke()
    val gold = Color(0xFFF2C14E)
    val dark = Color(0xFFD99A16)

    // Ручки кубка
    drawArc(gold, 90f, 190f, false, Offset(w * 0.06f, h * 0.20f), Size(w * 0.24f, h * 0.26f), style = Stroke(width = u * 0.06f, cap = StrokeCap.Round))
    drawArc(gold, 260f, 190f, false, Offset(w * 0.70f, h * 0.20f), Size(w * 0.24f, h * 0.26f), style = Stroke(width = u * 0.06f, cap = StrokeCap.Round))

    // Чаша
    val cup = Path().apply {
        moveTo(w * 0.26f, h * 0.12f)
        lineTo(w * 0.74f, h * 0.12f)
        quadraticTo(w * 0.72f, h * 0.48f, w * 0.50f, h * 0.50f)
        quadraticTo(w * 0.28f, h * 0.48f, w * 0.26f, h * 0.12f)
        close()
    }
    drawPath(cup, gold)
    drawPath(cup, StickerInk, style = stroke)

    // Ножка и основание
    drawRect(dark, Offset(w * 0.45f, h * 0.50f), Size(w * 0.10f, h * 0.16f))
    drawRoundRect(dark, Offset(w * 0.28f, h * 0.66f), Size(w * 0.44f, h * 0.14f), CornerRadius(u * 0.05f, u * 0.05f))
    drawRoundRect(StickerInk, Offset(w * 0.28f, h * 0.66f), Size(w * 0.44f, h * 0.14f), CornerRadius(u * 0.05f, u * 0.05f), style = stroke)

    // Звезда на чаше
    drawStarAt(w * 0.5f, h * 0.31f, u * 0.14f, Color.White)
}

private fun DrawScope.drawStickerShield() {
    val w = size.width
    val h = size.height
    val u = size.minDimension
    val stroke = stickerStroke()

    // Пузырь-щит
    drawCircle(Color(0xFFB9E9F7), u * 0.42f, Offset(w * 0.5f, h * 0.5f))
    drawCircle(Color(0xFF4FC3E8), u * 0.42f, Offset(w * 0.5f, h * 0.5f), style = Stroke(width = u * 0.055f))
    drawArc(
        color = Color.White,
        startAngle = 200f,
        sweepAngle = 70f,
        useCenter = false,
        topLeft = Offset(w * 0.20f, h * 0.18f),
        size = Size(w * 0.55f, h * 0.55f),
        style = Stroke(width = u * 0.06f, cap = StrokeCap.Round)
    )

    // Знак молнии внутри
    val bolt = Path().apply {
        moveTo(w * 0.54f, h * 0.24f)
        lineTo(w * 0.40f, h * 0.52f)
        lineTo(w * 0.50f, h * 0.52f)
        lineTo(w * 0.44f, h * 0.78f)
        lineTo(w * 0.64f, h * 0.46f)
        lineTo(w * 0.53f, h * 0.46f)
        close()
    }
    drawPath(bolt, Color(0xFFF2C14E))
    drawPath(bolt, StickerInk, style = Stroke(width = u * 0.03f, join = StrokeJoin.Round))
}

private fun DrawScope.drawStickerRocket() {
    val w = size.width
    val h = size.height
    val u = size.minDimension
    val stroke = stickerStroke()

    // Плавники
    val finL = Path().apply {
        moveTo(w * 0.34f, h * 0.62f)
        lineTo(w * 0.18f, h * 0.84f)
        lineTo(w * 0.34f, h * 0.84f)
        close()
    }
    val finR = Path().apply {
        moveTo(w * 0.66f, h * 0.62f)
        lineTo(w * 0.82f, h * 0.84f)
        lineTo(w * 0.66f, h * 0.84f)
        close()
    }
    drawPath(finL, Color(0xFFFF8A66))
    drawPath(finR, Color(0xFFFF8A66))
    drawPath(finL, StickerInk, style = stroke)
    drawPath(finR, StickerInk, style = stroke)

    // Пламя
    val flame = Path().apply {
        moveTo(w * 0.42f, h * 0.84f)
        quadraticTo(w * 0.50f, h * 1.00f, w * 0.58f, h * 0.84f)
        close()
    }
    drawPath(flame, Color(0xFFF2C14E))

    // Корпус
    val hull = Path().apply {
        moveTo(w * 0.32f, h * 0.84f)
        lineTo(w * 0.32f, h * 0.42f)
        quadraticTo(w * 0.34f, h * 0.08f, w * 0.50f, h * 0.04f)
        quadraticTo(w * 0.66f, h * 0.08f, w * 0.68f, h * 0.42f)
        lineTo(w * 0.68f, h * 0.84f)
        close()
    }
    drawPath(hull, Color.White)
    drawPath(hull, StickerInk, style = stroke)

    // Иллюминатор
    drawCircle(Color(0xFF8FE3FF), u * 0.11f, Offset(w * 0.5f, h * 0.36f))
    drawCircle(StickerInk, u * 0.11f, Offset(w * 0.5f, h * 0.36f), style = Stroke(width = u * 0.04f))

    // Полоска
    drawLine(Color(0xFFFF8A66), Offset(w * 0.33f, h * 0.72f), Offset(w * 0.67f, h * 0.72f), u * 0.055f)
}

private fun DrawScope.drawStickerIceCube() {
    val w = size.width
    val h = size.height
    val u = size.minDimension
    val stroke = stickerStroke()
    val ice = Color(0xFFCDEFF8)

    // Кубик льда с углами
    drawRoundRect(ice, Offset(w * 0.16f, h * 0.18f), Size(w * 0.68f, h * 0.64f), CornerRadius(u * 0.14f, u * 0.14f))
    drawRoundRect(Color(0xFF4FC3E8), Offset(w * 0.16f, h * 0.18f), Size(w * 0.68f, h * 0.64f), CornerRadius(u * 0.14f, u * 0.14f), style = stroke)

    // Блики
    drawLine(Color.White, Offset(w * 0.30f, h * 0.34f), Offset(w * 0.44f, h * 0.52f), u * 0.06f, cap = StrokeCap.Round)
    drawLine(Color.White, Offset(w * 0.60f, h * 0.30f), Offset(w * 0.68f, h * 0.42f), u * 0.045f, cap = StrokeCap.Round)

    stickerEye(w * 0.42f, h * 0.58f, u * 0.045f)
    stickerEye(w * 0.58f, h * 0.58f, u * 0.045f)
}

private fun DrawScope.drawStickerPan() {
    val w = size.width
    val h = size.height
    val u = size.minDimension
    val stroke = stickerStroke()

    // Ручка
    drawLine(StickerInk, Offset(w * 0.66f, h * 0.36f), Offset(w * 0.94f, h * 0.18f), u * 0.09f, cap = StrokeCap.Round)

    // Сковорода
    drawCircle(Color(0xFF78909C), u * 0.34f, Offset(w * 0.42f, h * 0.56f))
    drawCircle(StickerInk, u * 0.34f, Offset(w * 0.42f, h * 0.56f), style = stroke)
    drawCircle(Color(0xFFB0BEC5), u * 0.27f, Offset(w * 0.42f, h * 0.56f))

    // Яичница
    drawCircle(Color.White, u * 0.17f, Offset(w * 0.42f, h * 0.56f))
    drawCircle(Color(0xFFF2C14E), u * 0.085f, Offset(w * 0.42f, h * 0.56f))
}

private fun DrawScope.drawStickerStar() {
    drawStarAt(size.width * 0.5f, size.height * 0.52f, size.minDimension * 0.38f, Color(0xFFF2C14E))
    drawStarAt(size.width * 0.5f, size.height * 0.52f, size.minDimension * 0.38f, StickerInk, strokeOnly = true)
    stickerEye(size.width * 0.44f, size.height * 0.50f, size.minDimension * 0.045f)
    stickerEye(size.width * 0.56f, size.height * 0.50f, size.minDimension * 0.045f)
}

private fun DrawScope.drawStarAt(cx: Float, cy: Float, r: Float, color: Color, strokeOnly: Boolean = false) {
    val inner = r * 0.48f
    val star = Path()
    for (i in 0 until 10) {
        val radius = if (i % 2 == 0) r else inner
        val angle = (-90f + i * 36f) * (Math.PI / 180.0).toFloat()
        val x = cx + radius * kotlin.math.cos(angle)
        val y = cy + radius * kotlin.math.sin(angle)
        if (i == 0) star.moveTo(x, y) else star.lineTo(x, y)
    }
    star.close()
    if (strokeOnly) drawPath(star, color, style = stickerStroke()) else drawPath(star, color)
}
