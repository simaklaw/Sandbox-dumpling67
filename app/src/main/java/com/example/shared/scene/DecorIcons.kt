package com.example.shared.scene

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
import androidx.compose.ui.graphics.drawscope.rotate
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Рисованные фоновые декорации комнат вместо системных эмодзи.
 *
 * Эмодзи на Samsung/Xiaomi/Huawei/AOSP рисуются разными шрифтами (размер, цвет, толщина),
 * поэтому одни и те же «солнышко» и «шарик» выглядели по-разному. Здесь каждая декорация
 * нарисована Canvas-примитивами в палитре проекта: вид одинаков на любом устройстве и
 * масштабируется без потерь, а размер задаётся вызывающим через Modifier.
 */
@Composable
fun DecorIcon(kind: DecorKind, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val side = minOf(size.width, size.height)
        if (side <= 0f) return@Canvas
        drawDecor(kind, side)
    }
}

private fun DrawScope.drawDecor(kind: DecorKind, s: Float) = when (kind) {
    DecorKind.SUN -> sun(s)
    DecorKind.CLOUD -> cloud(s)
    DecorKind.BUTTERFLY -> butterfly(s)
    DecorKind.BIRD -> bird(s)
    DecorKind.BEE -> bee(s)
    DecorKind.FLOWER -> flower(s)
    DecorKind.TREE -> tree(s)
    DecorKind.MUSHROOM -> mushroom(s)
    DecorKind.SNAIL -> snail(s)
    DecorKind.STAR -> star(s)
    DecorKind.FISH -> fish(s)
    DecorKind.BALLOON, DecorKind.HOT_AIR_BALLOON -> balloon(s)
    DecorKind.BALL -> ball(s)
    DecorKind.YARN -> yarn(s)
    DecorKind.KITE -> kite(s)
    DecorKind.RAINBOW -> rainbow(s)
    DecorKind.PLANT -> plant(s)
    DecorKind.PUMPKIN -> pumpkin(s)
    DecorKind.SUNFLOWER -> sunflower(s)
    DecorKind.GEAR -> gear(s)
    DecorKind.GUEST -> guest(s)
    DecorKind.TEAPOT -> teapot(s)
    DecorKind.CAKE -> cake(s)
    DecorKind.MOUSE -> mouse(s)
    DecorKind.BULB -> bulb(s)
    DecorKind.UFO -> ufo(s)
    DecorKind.MOON_FACE -> moonFace(s)
    DecorKind.PLANET -> planet(s)
}

private fun DrawScope.sun(s: Float) {
    val c = Offset(s * 0.5f, s * 0.5f)
    for (i in 0 until 10) {
        val a = i * (PI / 5.0)
        val r0 = s * 0.30f
        val r1 = s * (if (i % 2 == 0) 0.48f else 0.42f)
        drawLine(Color(0xFFFFC107), Offset(c.x + (r0 * cos(a)).toFloat(), c.y + (r0 * sin(a)).toFloat()),
            Offset(c.x + (r1 * cos(a)).toFloat(), c.y + (r1 * sin(a)).toFloat()), s * 0.07f, StrokeCap.Round)
    }
    drawCircle(Color(0xFFFFD54F), s * 0.26f, c)
    drawCircle(Color(0xFFFFB300), s * 0.26f, c, style = Stroke(s * 0.035f))
    drawCircle(Color(0xFF3E2723), s * 0.028f, Offset(c.x - s * 0.08f, c.y - s * 0.03f))
    drawCircle(Color(0xFF3E2723), s * 0.028f, Offset(c.x + s * 0.08f, c.y - s * 0.03f))
    drawArc(Color(0xFF3E2723), 20f, 140f, false, Offset(c.x - s * 0.09f, c.y - s * 0.02f), Size(s * 0.18f, s * 0.11f), style = Stroke(s * 0.03f, cap = StrokeCap.Round))
}

private fun DrawScope.cloud(s: Float) {
    val c = Color(0xFFF5F7FA)
    val edge = Color(0xFFB0BEC5)
    drawCircle(c, s * 0.17f, Offset(s * 0.34f, s * 0.55f))
    drawCircle(c, s * 0.20f, Offset(s * 0.52f, s * 0.44f))
    drawCircle(c, s * 0.16f, Offset(s * 0.68f, s * 0.56f))
    drawRoundRect(c, Offset(s * 0.22f, s * 0.56f), Size(s * 0.30f, s * 0.16f), CornerRadius(s * 0.08f))
    drawRoundRect(c, Offset(s * 0.54f, s * 0.56f), Size(s * 0.24f, s * 0.16f), CornerRadius(s * 0.08f))
    drawArc(edge, 185f, 130f, false, Offset(s * 0.20f, s * 0.42f), Size(s * 0.36f, s * 0.36f), style = Stroke(s * 0.035f, cap = StrokeCap.Round))
    drawArc(edge, 200f, 130f, false, Offset(s * 0.36f, s * 0.32f), Size(s * 0.40f, s * 0.40f), style = Stroke(s * 0.035f, cap = StrokeCap.Round))
    drawArc(edge, 10f, 100f, false, Offset(s * 0.55f, s * 0.44f), Size(s * 0.30f, s * 0.30f), style = Stroke(s * 0.035f, cap = StrokeCap.Round))
    drawLine(edge, Offset(s * 0.22f, s * 0.72f), Offset(s * 0.78f, s * 0.72f), s * 0.035f, StrokeCap.Round)
}

private fun DrawScope.butterfly(s: Float) {
    val wing = Color(0xFFFF8FB3)
    val dot = Color(0xFF7B4B94)
    val ink = Color(0xFF5B3A6B)
    drawOval(wing, Offset(s * 0.10f, s * 0.16f), Size(s * 0.36f, s * 0.34f))
    drawOval(wing, Offset(s * 0.54f, s * 0.16f), Size(s * 0.36f, s * 0.34f))
    drawOval(Color(0xFFFFC2D9), Offset(s * 0.16f, s * 0.50f), Size(s * 0.30f, s * 0.26f))
    drawOval(Color(0xFFFFC2D9), Offset(s * 0.54f, s * 0.50f), Size(s * 0.30f, s * 0.26f))
    drawOval(ink, Offset(s * 0.10f, s * 0.16f), Size(s * 0.36f, s * 0.34f), style = Stroke(s * 0.03f))
    drawOval(ink, Offset(s * 0.54f, s * 0.16f), Size(s * 0.36f, s * 0.34f), style = Stroke(s * 0.03f))
    drawOval(ink, Offset(s * 0.16f, s * 0.50f), Size(s * 0.30f, s * 0.26f), style = Stroke(s * 0.03f))
    drawOval(ink, Offset(s * 0.54f, s * 0.50f), Size(s * 0.30f, s * 0.26f), style = Stroke(s * 0.03f))
    drawCircle(dot, s * 0.07f, Offset(s * 0.28f, s * 0.33f))
    drawCircle(dot, s * 0.07f, Offset(s * 0.72f, s * 0.33f))
    drawOval(Color(0xFF4A3352), Offset(s * 0.455f, s * 0.32f), Size(s * 0.09f, s * 0.40f))
    drawLine(ink, Offset(s * 0.49f, s * 0.34f), Offset(s * 0.40f, s * 0.16f), s * 0.025f, StrokeCap.Round)
    drawLine(ink, Offset(s * 0.51f, s * 0.34f), Offset(s * 0.60f, s * 0.16f), s * 0.025f, StrokeCap.Round)
}

private fun DrawScope.bird(s: Float) {
    val body = Color(0xFF4FC3F7)
    val belly = Color(0xFFE1F5FE)
    val ink = Color(0xFF1C3A4A)
    drawOval(body, Offset(s * 0.16f, s * 0.34f), Size(s * 0.60f, s * 0.42f))
    drawOval(belly, Offset(s * 0.26f, s * 0.50f), Size(s * 0.40f, s * 0.24f))
    drawCircle(body, s * 0.17f, Offset(s * 0.70f, s * 0.36f))
    drawPath(Path().apply { moveTo(s * 0.84f, s * 0.34f); lineTo(s * 0.97f, s * 0.40f); lineTo(s * 0.84f, s * 0.44f); close() }, Color(0xFFFFA726))
    drawCircle(ink, s * 0.03f, Offset(s * 0.74f, s * 0.32f))
    drawCircle(Color.White, s * 0.012f, Offset(s * 0.75f, s * 0.31f))
    drawOval(Color(0xFF29B6F6), Offset(s * 0.28f, s * 0.36f), Size(s * 0.32f, s * 0.22f))
    drawPath(Path().apply { moveTo(s * 0.16f, s * 0.48f); lineTo(s * 0.02f, s * 0.40f); lineTo(s * 0.12f, s * 0.58f); close() }, Color(0xFF0288D1))
    drawLine(ink, Offset(s * 0.46f, s * 0.74f), Offset(s * 0.44f, s * 0.90f), s * 0.035f, StrokeCap.Round)
    drawLine(ink, Offset(s * 0.58f, s * 0.74f), Offset(s * 0.60f, s * 0.90f), s * 0.035f, StrokeCap.Round)
}

private fun DrawScope.bee(s: Float) {
    val yellow = Color(0xFFFFD54F)
    val ink = Color(0xFF3E2723)
    drawOval(yellow, Offset(s * 0.20f, s * 0.36f), Size(s * 0.58f, s * 0.40f))
    drawRect(ink, Offset(s * 0.36f, s * 0.38f), Size(s * 0.07f, s * 0.36f))
    drawRect(ink, Offset(s * 0.52f, s * 0.38f), Size(s * 0.07f, s * 0.36f))
    drawOval(ink, Offset(s * 0.20f, s * 0.36f), Size(s * 0.58f, s * 0.40f), style = Stroke(s * 0.03f))
    drawCircle(yellow, s * 0.15f, Offset(s * 0.78f, s * 0.44f))
    drawCircle(ink, s * 0.028f, Offset(s * 0.82f, s * 0.42f))
    drawOval(Color.White.copy(alpha = 0.85f), Offset(s * 0.34f, s * 0.14f), Size(s * 0.22f, s * 0.24f))
    drawOval(Color.White.copy(alpha = 0.85f), Offset(s * 0.44f, s * 0.12f), Size(s * 0.22f, s * 0.26f))
    drawOval(Color(0xFF90CAF9), Offset(s * 0.34f, s * 0.14f), Size(s * 0.22f, s * 0.24f), style = Stroke(s * 0.025f))
    drawOval(Color(0xFF90CAF9), Offset(s * 0.44f, s * 0.12f), Size(s * 0.22f, s * 0.26f), style = Stroke(s * 0.025f))
    drawArc(ink, -150f, 120f, false, Offset(s * 0.10f, s * 0.5f), Size(s * 0.16f, s * 0.20f), style = Stroke(s * 0.025f, cap = StrokeCap.Round))
}

private fun DrawScope.flower(s: Float) {
    val petal = Color(0xFFFF8FB3)
    val ink = Color(0xFFAD1457)
    val center = Offset(s * 0.5f, s * 0.46f)
    for (i in 0 until 6) {
        val a = i * (PI / 3.0)
        val c = Offset(center.x + (s * 0.20f * cos(a)).toFloat(), center.y + (s * 0.20f * sin(a)).toFloat())
        drawCircle(petal, s * 0.14f, c)
        drawCircle(ink.copy(alpha = 0.55f), s * 0.14f, c, style = Stroke(s * 0.022f))
    }
    drawCircle(Color(0xFFFFD54F), s * 0.13f, center)
    drawCircle(ink.copy(alpha = 0.7f), s * 0.13f, center, style = Stroke(s * 0.022f))
    drawLine(Color(0xFF43A047), Offset(s * 0.5f, s * 0.58f), Offset(s * 0.5f, s * 0.92f), s * 0.045f, StrokeCap.Round)
    drawOval(Color(0xFF66BB6A), Offset(s * 0.52f, s * 0.70f), Size(s * 0.20f, s * 0.12f))
}

private fun DrawScope.tree(s: Float) {
    val leaf = Color(0xFF66BB6A)
    val leafDark = Color(0xFF2E7D32)
    val trunk = Color(0xFF8D6E63)
    drawRoundRect(trunk, Offset(s * 0.43f, s * 0.58f), Size(s * 0.14f, s * 0.36f), CornerRadius(s * 0.05f))
    drawCircle(leaf, s * 0.24f, Offset(s * 0.34f, s * 0.44f))
    drawCircle(leaf, s * 0.26f, Offset(s * 0.62f, s * 0.38f))
    drawCircle(leaf, s * 0.24f, Offset(s * 0.50f, s * 0.24f))
    drawCircle(leafDark.copy(alpha = 0.4f), s * 0.24f, Offset(s * 0.34f, s * 0.44f), style = Stroke(s * 0.03f))
    drawCircle(leafDark.copy(alpha = 0.4f), s * 0.26f, Offset(s * 0.62f, s * 0.38f), style = Stroke(s * 0.03f))
    drawCircle(leafDark.copy(alpha = 0.4f), s * 0.24f, Offset(s * 0.50f, s * 0.24f), style = Stroke(s * 0.03f))
}

private fun DrawScope.mushroom(s: Float) {
    val cap = Color(0xFFE53935)
    val ink = Color(0xFF5D4037)
    val stem = Color(0xFFF3E2C7)
    drawRoundRect(stem, Offset(s * 0.36f, s * 0.52f), Size(s * 0.28f, s * 0.38f), CornerRadius(s * 0.12f))
    drawArc(cap, 180f, 180f, true, Offset(s * 0.10f, s * 0.16f), Size(s * 0.80f, s * 0.72f))
    drawArc(ink, 180f, 180f, true, Offset(s * 0.10f, s * 0.16f), Size(s * 0.80f, s * 0.72f), style = Stroke(s * 0.045f))
    drawCircle(Color.White, s * 0.075f, Offset(s * 0.32f, s * 0.42f))
    drawCircle(Color.White, s * 0.06f, Offset(s * 0.60f, s * 0.34f))
    drawCircle(Color.White, s * 0.045f, Offset(s * 0.72f, s * 0.48f))
    drawRoundRect(ink, Offset(s * 0.36f, s * 0.52f), Size(s * 0.28f, s * 0.38f), CornerRadius(s * 0.12f), style = Stroke(s * 0.04f))
}

private fun DrawScope.snail(s: Float) {
    val shell = Color(0xFFFFB74D)
    val ink = Color(0xFF5D4037)
    val body = Color(0xFFA5D6A7)
    drawPath(Path().apply { moveTo(s * 0.14f, s * 0.80f); lineTo(s * 0.56f, s * 0.80f); lineTo(s * 0.56f, s * 0.64f); close() }, body)
    drawCircle(shell, s * 0.26f, Offset(s * 0.46f, s * 0.50f))
    drawCircle(ink.copy(alpha = 0.5f), s * 0.26f, Offset(s * 0.46f, s * 0.50f), style = Stroke(s * 0.035f))
    drawSpiral(Offset(s * 0.46f, s * 0.50f), s * 0.22f, 2.2f, ink.copy(alpha = 0.7f), s * 0.03f)
    drawPath(Path().apply { moveTo(s * 0.14f, s * 0.80f); lineTo(s * 0.10f, s * 0.60f); lineTo(s * 0.22f, s * 0.62f); close() }, body)
    drawLine(ink, Offset(s * 0.14f, s * 0.60f), Offset(s * 0.08f, s * 0.42f), s * 0.03f, StrokeCap.Round)
    drawLine(ink, Offset(s * 0.18f, s * 0.60f), Offset(s * 0.22f, s * 0.40f), s * 0.03f, StrokeCap.Round)
    drawCircle(ink, s * 0.03f, Offset(s * 0.08f, s * 0.42f))
    drawCircle(ink, s * 0.03f, Offset(s * 0.22f, s * 0.40f))
}

private fun DrawScope.drawSpiral(center: Offset, radius: Float, turns: Float, color: Color, stroke: Float) {
    val path = Path()
    val steps = 60
    for (i in 0..steps) {
        val t = i / steps.toFloat()
        val a = t * turns * 2f * PI.toFloat()
        val r = radius * (1f - t * 0.92f)
        val x = center.x + r * cos(a)
        val y = center.y + r * sin(a)
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    drawPath(path, color, style = Stroke(stroke, cap = StrokeCap.Round))
}

private fun DrawScope.star(s: Float) {
    val path = Path()
    val center = Offset(s * 0.5f, s * 0.52f)
    for (i in 0 until 10) {
        val r = if (i % 2 == 0) s * 0.42f else s * 0.18f
        val a = (-90f + i * 36f) * (PI.toFloat() / 180f)
        val x = center.x + r * cos(a)
        val y = center.y + r * sin(a)
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    drawPath(path, Color(0xFFFFD54F))
    drawPath(path, Color(0xFFE65100), style = Stroke(s * 0.04f, join = StrokeJoin.Round))
    drawCircle(Color.White.copy(alpha = 0.55f), s * 0.06f, Offset(s * 0.42f, s * 0.40f))
}

private fun DrawScope.fish(s: Float) {
    val body = Color(0xFF29B6F6)
    val ink = Color(0xFF01579B)
    drawOval(body, Offset(s * 0.16f, s * 0.32f), Size(s * 0.56f, s * 0.38f))
    drawPath(Path().apply { moveTo(s * 0.16f, s * 0.50f); lineTo(s * 0.02f, s * 0.32f); lineTo(s * 0.04f, s * 0.68f); close() }, Color(0xFF0288D1))
    drawOval(ink, Offset(s * 0.16f, s * 0.32f), Size(s * 0.56f, s * 0.38f), style = Stroke(s * 0.035f))
    drawArc(ink, 250f, 120f, false, Offset(s * 0.36f, s * 0.30f), Size(s * 0.28f, s * 0.30f), style = Stroke(s * 0.03f))
    drawCircle(Color.White, s * 0.075f, Offset(s * 0.62f, s * 0.46f))
    drawCircle(ink, s * 0.04f, Offset(s * 0.63f, s * 0.46f))
    drawCircle(Color.White, s * 0.02f, Offset(s * 0.44f, s * 0.42f))
    drawCircle(Color.White, s * 0.02f, Offset(s * 0.36f, s * 0.52f))
}

private fun DrawScope.balloon(s: Float) {
    val body = Color(0xFFFF5B8F)
    val ink = Color(0xFF8E2448)
    drawOval(body, Offset(s * 0.22f, s * 0.06f), Size(s * 0.56f, s * 0.62f))
    drawOval(ink, Offset(s * 0.22f, s * 0.06f), Size(s * 0.56f, s * 0.62f), style = Stroke(s * 0.035f))
    drawOval(Color.White.copy(alpha = 0.5f), Offset(s * 0.30f, s * 0.14f), Size(s * 0.14f, s * 0.18f))
    drawPath(Path().apply { moveTo(s * 0.44f, s * 0.68f); lineTo(s * 0.56f, s * 0.68f); lineTo(s * 0.50f, s * 0.78f); close() }, body)
    drawPath(Path().apply { moveTo(s * 0.44f, s * 0.68f); lineTo(s * 0.56f, s * 0.68f); lineTo(s * 0.50f, s * 0.78f); close() }, ink, style = Stroke(s * 0.028f))
    drawArc(ink.copy(alpha = 0.7f), 100f, 160f, false, Offset(s * 0.38f, s * 0.74f), Size(s * 0.24f, s * 0.24f), style = Stroke(s * 0.025f, cap = StrokeCap.Round))
}

private fun DrawScope.ball(s: Float) {
    val c = Offset(s * 0.5f, s * 0.5f)
    val r = s * 0.40f
    drawCircle(Color.White, r, c)
    drawArc(Color(0xFF1E88E5), 190f, 70f, false, Offset(c.x - r, c.y - r), Size(r * 2f, r * 2f), style = Stroke(r * 0.26f, cap = StrokeCap.Round))
    drawArc(Color(0xFF1E88E5), -30f, 70f, false, Offset(c.x - r, c.y - r), Size(r * 2f, r * 2f), style = Stroke(r * 0.26f, cap = StrokeCap.Round))
    drawCircle(Color(0xFF0D47A1), r * 0.28f, c)
    drawCircle(Color(0xFF0D47A1), r, c, style = Stroke(r * 0.10f))
    drawArc(Color(0xFF4CAF50), 120f, 60f, false, Offset(c.x - r, c.y - r), Size(r * 2f, r * 2f), style = Stroke(r * 0.16f, cap = StrokeCap.Round))
    drawArc(Color(0xFF4CAF50), -70f, 60f, false, Offset(c.x - r, c.y - r), Size(r * 2f, r * 2f), style = Stroke(r * 0.16f, cap = StrokeCap.Round))
}

private fun DrawScope.yarn(s: Float) {
    val c = Offset(s * 0.5f, s * 0.52f)
    val r = s * 0.34f
    drawCircle(Color(0xFFF06292), r, c)
    drawCircle(Color(0xFFAD1457), r, c, style = Stroke(s * 0.035f))
    drawArc(Color(0xFFFFB3D1), 200f, 110f, false, Offset(c.x - r, c.y - r), Size(r * 2f, r * 2f), style = Stroke(s * 0.045f, cap = StrokeCap.Round))
    drawArc(Color(0xFFFFB3D1), 20f, 110f, false, Offset(c.x - r, c.y - r), Size(r * 2f, r * 2f), style = Stroke(s * 0.045f, cap = StrokeCap.Round))
    drawArc(Color(0xFFFF8FB3), 120f, 90f, false, Offset(c.x - r * 0.92f, c.y - r * 0.92f), Size(r * 1.84f, r * 1.84f), style = Stroke(s * 0.045f, cap = StrokeCap.Round))
    drawLine(Color(0xFFAD1457), Offset(c.x + r * 0.70f, c.y + r * 0.55f), Offset(s * 0.92f, s * 0.88f), s * 0.04f, StrokeCap.Round)
    drawLine(Color(0xFFAD1457), Offset(s * 0.92f, s * 0.88f), Offset(s * 0.84f, s * 0.93f), s * 0.04f, StrokeCap.Round)
}

private fun DrawScope.kite(s: Float) {
    val body = Color(0xFFFFD54F)
    val ink = Color(0xFFE65100)
    val top = Offset(s * 0.50f, s * 0.06f)
    val right = Offset(s * 0.80f, s * 0.40f)
    val bottom = Offset(s * 0.50f, s * 0.70f)
    val left = Offset(s * 0.20f, s * 0.40f)
    val p = Path().apply { moveTo(top.x, top.y); lineTo(right.x, right.y); lineTo(bottom.x, bottom.y); lineTo(left.x, left.y); close() }
    drawPath(p, body)
    drawPath(Path().apply { moveTo(top.x, top.y); lineTo(right.x, right.y); lineTo(bottom.x, bottom.y); close() }, Color(0xFFFF8A65).copy(alpha = 0.6f))
    drawPath(p, ink, style = Stroke(s * 0.035f, join = StrokeJoin.Round))
    drawLine(ink, top, bottom, s * 0.025f)
    drawLine(ink, left, right, s * 0.025f)
    drawArc(ink, 100f, 160f, false, Offset(s * 0.44f, s * 0.70f), Size(s * 0.12f, s * 0.20f), style = Stroke(s * 0.03f, cap = StrokeCap.Round))
    for (i in 0..2) drawCircle(Color(0xFFFF5B8F), s * 0.035f, Offset(s * (0.50f + i * 0.04f), s * (0.82f + i * 0.06f)))
}

private fun DrawScope.rainbow(s: Float) {
    val colors = listOf(0xFFFF5252, 0xFFFFB300, 0xFF43A047, 0xFF1E88E5, 0xFF8E24AA)
    colors.forEachIndexed { i, col ->
        val r = s * (0.44f - i * 0.065f)
        drawArc(Color(col), 180f, 180f, false, Offset(s * 0.5f - r, s * 0.74f - r), Size(r * 2f, r * 2f), style = Stroke(s * 0.06f, cap = StrokeCap.Round))
    }
    drawCircle(Color(0xFFFFEB3B), s * 0.05f, Offset(s * 0.10f, s * 0.80f))
    drawCircle(Color(0xFFFFF176), s * 0.06f, Offset(s * 0.50f, s * 0.16f))
}

private fun DrawScope.plant(s: Float) {
    val pot = Color(0xFFD7A86E)
    val potDark = Color(0xFF8D6E63)
    drawPath(Path().apply { moveTo(s * 0.30f, s * 0.62f); lineTo(s * 0.70f, s * 0.62f); lineTo(s * 0.62f, s * 0.92f); lineTo(s * 0.38f, s * 0.92f); close() }, pot)
    drawPath(Path().apply { moveTo(s * 0.30f, s * 0.62f); lineTo(s * 0.70f, s * 0.62f); lineTo(s * 0.62f, s * 0.92f); lineTo(s * 0.38f, s * 0.92f); close() }, potDark, style = Stroke(s * 0.035f, join = StrokeJoin.Round))
    drawRoundRect(potDark, Offset(s * 0.26f, s * 0.56f), Size(s * 0.48f, s * 0.12f), CornerRadius(s * 0.04f))
    drawRoundRect(pot, Offset(s * 0.29f, s * 0.58f), Size(s * 0.42f, s * 0.08f), CornerRadius(s * 0.04f))
    drawLine(Color(0xFF43A047), Offset(s * 0.50f, s * 0.56f), Offset(s * 0.50f, s * 0.20f), s * 0.04f, StrokeCap.Round)
    drawOval(Color(0xFF66BB6A), Offset(s * 0.26f, s * 0.30f), Size(s * 0.22f, s * 0.14f))
    drawOval(Color(0xFF66BB6A), Offset(s * 0.52f, s * 0.24f), Size(s * 0.22f, s * 0.14f))
    drawOval(Color(0xFF81C784), Offset(s * 0.42f, s * 0.12f), Size(s * 0.16f, s * 0.18f))
}

private fun DrawScope.pumpkin(s: Float) {
    val orange = Color(0xFFFF9800)
    val ink = Color(0xFFBF360C)
    drawOval(orange, Offset(s * 0.10f, s * 0.26f), Size(s * 0.80f, s * 0.62f))
    drawOval(Color(0xFFFB8C00), Offset(s * 0.30f, s * 0.24f), Size(s * 0.40f, s * 0.66f))
    drawOval(ink, Offset(s * 0.10f, s * 0.26f), Size(s * 0.80f, s * 0.62f), style = Stroke(s * 0.035f))
    drawRoundRect(Color(0xFF558B2F), Offset(s * 0.44f, s * 0.14f), Size(s * 0.12f, s * 0.14f), CornerRadius(s * 0.04f))
    val face = Color(0xFF3E2723)
    drawPath(Path().apply { moveTo(s * 0.30f, s * 0.52f); lineTo(s * 0.40f, s * 0.42f); lineTo(s * 0.44f, s * 0.54f); close() }, face)
    drawPath(Path().apply { moveTo(s * 0.70f, s * 0.52f); lineTo(s * 0.60f, s * 0.42f); lineTo(s * 0.56f, s * 0.54f); close() }, face)
    drawArc(face, 20f, 140f, false, Offset(s * 0.30f, s * 0.54f), Size(s * 0.40f, s * 0.24f), style = Stroke(s * 0.05f, cap = StrokeCap.Round))
}

private fun DrawScope.sunflower(s: Float) {
    val petal = Color(0xFFFFD54F)
    val center = Color(0xFF6D4C41)
    val c = Offset(s * 0.5f, s * 0.42f)
    for (i in 0 until 14) {
        val a = i * (2.0 * PI / 14).toFloat()
        val pc = Offset(c.x + (s * 0.28f * cos(a)).toFloat(), c.y + (s * 0.28f * sin(a)).toFloat())
        rotate(i * (360f / 14f), pc) {
            drawOval(petal, Offset(pc.x - s * 0.08f, pc.y - s * 0.16f), Size(s * 0.16f, s * 0.32f))
        }
    }
    drawCircle(center, s * 0.16f, c)
    drawCircle(Color(0xFF8D6E63), s * 0.10f, c, style = Stroke(s * 0.03f))
    drawLine(Color(0xFF43A047), Offset(s * 0.5f, s * 0.60f), Offset(s * 0.5f, s * 0.94f), s * 0.05f, StrokeCap.Round)
    drawOval(Color(0xFF66BB6A), Offset(s * 0.54f, s * 0.72f), Size(s * 0.20f, s * 0.12f))
    drawOval(Color(0xFF66BB6A), Offset(s * 0.26f, s * 0.80f), Size(s * 0.20f, s * 0.12f))
}

private fun DrawScope.gear(s: Float) {
    val c = Offset(s * 0.5f, s * 0.5f)
    val metal = Color(0xFF90A4AE)
    val dark = Color(0xFF546E7A)
    for (i in 0 until 8) {
        val a = i * (PI / 4.0)
        rotate((a * 180.0 / PI).toFloat(), c) {
            drawRoundRect(metal, Offset(c.x - s * 0.08f, c.y - s * 0.46f), Size(s * 0.16f, s * 0.24f), CornerRadius(s * 0.04f))
        }
    }
    drawCircle(metal, s * 0.32f, c)
    drawCircle(dark, s * 0.32f, c, style = Stroke(s * 0.04f))
    drawCircle(dark, s * 0.13f, c)
    drawCircle(Color(0xFF37474F), s * 0.13f, c, style = Stroke(s * 0.035f))
    drawCircle(Color.White.copy(alpha = 0.25f), s * 0.24f, c, style = Stroke(s * 0.03f))
}

private fun DrawScope.guest(s: Float) {
    val fur = Color(0xFFA06B3F)
    val belly = Color(0xFFE9CFA4)
    val ink = Color(0xFF3E2723)
    drawCircle(fur, s * 0.13f, Offset(s * 0.26f, s * 0.24f))
    drawCircle(fur, s * 0.13f, Offset(s * 0.74f, s * 0.24f))
    drawCircle(Color(0xFFD9A882), s * 0.07f, Offset(s * 0.26f, s * 0.24f))
    drawCircle(Color(0xFFD9A882), s * 0.07f, Offset(s * 0.74f, s * 0.24f))
    drawCircle(fur, s * 0.32f, Offset(s * 0.5f, s * 0.56f))
    drawCircle(ink.copy(alpha = 0.5f), s * 0.32f, Offset(s * 0.5f, s * 0.56f), style = Stroke(s * 0.035f))
    drawOval(belly, Offset(s * 0.34f, s * 0.58f), Size(s * 0.32f, s * 0.24f))
    drawCircle(Color(0xFF2E1E12), s * 0.04f, Offset(s * 0.40f, s * 0.52f))
    drawCircle(Color(0xFF2E1E12), s * 0.04f, Offset(s * 0.60f, s * 0.52f))
    drawOval(Color(0xFF2E1E12), Offset(s * 0.44f, s * 0.62f), Size(s * 0.12f, s * 0.08f))
    drawArc(ink, 20f, 140f, false, Offset(s * 0.42f, s * 0.68f), Size(s * 0.16f, s * 0.10f), style = Stroke(s * 0.03f, cap = StrokeCap.Round))
}

private fun DrawScope.teapot(s: Float) {
    val steel = Color(0xFF78909C)
    val light = Color(0xFFB0BEC5)
    val ink = Color(0xFF37474F)
    drawOval(steel, Offset(s * 0.20f, s * 0.36f), Size(s * 0.58f, s * 0.46f))
    drawOval(light, Offset(s * 0.28f, s * 0.40f), Size(s * 0.22f, s * 0.14f))
    drawOval(ink, Offset(s * 0.20f, s * 0.36f), Size(s * 0.58f, s * 0.46f), style = Stroke(s * 0.035f))
    drawArc(ink, 180f, 180f, false, Offset(s * 0.34f, s * 0.20f), Size(s * 0.30f, s * 0.30f), style = Stroke(s * 0.045f, cap = StrokeCap.Round))
    drawPath(Path().apply { moveTo(s * 0.78f, s * 0.50f); lineTo(s * 0.94f, s * 0.40f); lineTo(s * 0.88f, s * 0.58f); close() }, steel)
    drawPath(Path().apply { moveTo(s * 0.78f, s * 0.50f); lineTo(s * 0.94f, s * 0.40f); lineTo(s * 0.88f, s * 0.58f); close() }, ink, style = Stroke(s * 0.03f))
    drawRoundRect(light, Offset(s * 0.42f, s * 0.26f), Size(s * 0.14f, s * 0.10f), CornerRadius(s * 0.04f))
    drawCircle(Color(0xFF37474F), s * 0.045f, Offset(s * 0.49f, s * 0.24f))
}

private fun DrawScope.cake(s: Float) {
    val sponge = Color(0xFFF8BBD0)
    val cream = Color(0xFFFFF8E1)
    val berry = Color(0xFFE53935)
    val ink = Color(0xFF6D4C41)
    drawRoundRect(sponge, Offset(s * 0.16f, s * 0.44f), Size(s * 0.68f, s * 0.40f), CornerRadius(s * 0.06f))
    drawRoundRect(sponge, Offset(s * 0.16f, s * 0.44f), Size(s * 0.68f, s * 0.40f), CornerRadius(s * 0.06f), style = Stroke(s * 0.035f))
    drawRoundRect(cream, Offset(s * 0.14f, s * 0.60f), Size(s * 0.72f, s * 0.10f), CornerRadius(s * 0.04f))
    drawRoundRect(cream, Offset(s * 0.14f, s * 0.36f), Size(s * 0.72f, s * 0.12f), CornerRadius(s * 0.06f))
    drawRoundRect(ink.copy(alpha = 0.6f), Offset(s * 0.14f, s * 0.36f), Size(s * 0.72f, s * 0.12f), CornerRadius(s * 0.06f), style = Stroke(s * 0.028f))
    for (fx in listOf(0.28f, 0.44f, 0.60f, 0.76f)) drawCircle(berry, s * 0.055f, Offset(s * fx, s * 0.33f))
    drawRoundRect(Color(0xFFFFD54F), Offset(s * 0.46f, s * 0.16f), Size(s * 0.08f, s * 0.20f), CornerRadius(s * 0.03f))
    drawPath(Path().apply { moveTo(s * 0.50f, s * 0.04f); quadraticTo(s * 0.54f, s * 0.12f, s * 0.50f, s * 0.16f); quadraticTo(s * 0.46f, s * 0.12f, s * 0.50f, s * 0.04f); close() }, Color(0xFFFF8F00))
}

private fun DrawScope.mouse(s: Float) {
    val fur = Color(0xFF9E9E9E)
    val light = Color(0xFFE0E0E0)
    val ink = Color(0xFF424242)
    val pink = Color(0xFFFF8A80)
    drawCircle(fur, s * 0.16f, Offset(s * 0.28f, s * 0.32f))
    drawCircle(fur, s * 0.16f, Offset(s * 0.72f, s * 0.32f))
    drawCircle(pink, s * 0.09f, Offset(s * 0.28f, s * 0.32f))
    drawCircle(pink, s * 0.09f, Offset(s * 0.72f, s * 0.32f))
    drawOval(fur, Offset(s * 0.18f, s * 0.30f), Size(s * 0.64f, s * 0.60f))
    drawOval(light, Offset(s * 0.30f, s * 0.56f), Size(s * 0.40f, s * 0.30f))
    drawOval(ink.copy(alpha = 0.6f), Offset(s * 0.18f, s * 0.30f), Size(s * 0.64f, s * 0.60f), style = Stroke(s * 0.035f))
    drawCircle(ink, s * 0.04f, Offset(s * 0.39f, s * 0.50f))
    drawCircle(ink, s * 0.04f, Offset(s * 0.61f, s * 0.50f))
    drawCircle(pink, s * 0.045f, Offset(s * 0.50f, s * 0.62f))
    drawArc(ink, 30f, 120f, false, Offset(s * 0.22f, s * 0.54f), Size(s * 0.16f, s * 0.14f), style = Stroke(s * 0.025f, cap = StrokeCap.Round))
    drawArc(ink, 30f, 120f, false, Offset(s * 0.62f, s * 0.54f), Size(s * 0.16f, s * 0.14f), style = Stroke(s * 0.025f, cap = StrokeCap.Round))
}

private fun DrawScope.bulb(s: Float) {
    val glass = Color(0xFFFFF59D)
    val base = Color(0xFF9E9E9E)
    val ink = Color(0xFF5D4037)
    drawCircle(glass, s * 0.28f, Offset(s * 0.5f, s * 0.38f))
    drawCircle(Color(0xFFFFB300), s * 0.28f, Offset(s * 0.5f, s * 0.38f), style = Stroke(s * 0.035f))
    drawRoundRect(base, Offset(s * 0.40f, s * 0.62f), Size(s * 0.20f, s * 0.18f), CornerRadius(s * 0.04f))
    for (k in 0..2) drawLine(Color(0xFF616161), Offset(s * 0.40f, s * (0.68f + k * 0.055f)), Offset(s * 0.60f, s * (0.68f + k * 0.055f)), s * 0.03f, StrokeCap.Round)
    drawPath(Path().apply { moveTo(s * 0.46f, s * 0.46f); lineTo(s * 0.42f, s * 0.30f); lineTo(s * 0.50f, s * 0.38f); lineTo(s * 0.58f, s * 0.30f); lineTo(s * 0.54f, s * 0.46f); close() }, ink, style = Stroke(s * 0.028f, join = StrokeJoin.Round))
    for (i in 0 until 6) {
        val a = (-90f + (i - 2) * 40f) * (PI.toFloat() / 180f)
        drawLine(Color(0xFFFFC107), Offset(s * 0.5f + (s * 0.36f * cos(a)), s * 0.38f + (s * 0.36f * sin(a))), Offset(s * 0.5f + (s * 0.46f * cos(a)), s * 0.38f + (s * 0.46f * sin(a))), s * 0.035f, StrokeCap.Round)
    }
}

private fun DrawScope.ufo(s: Float) {
    val steel = Color(0xFF90A4AE)
    val light = Color(0xFFB0BEC5)
    val dome = Color(0xFF80DEEA)
    val ink = Color(0xFF37474F)
    drawOval(steel, Offset(s * 0.06f, s * 0.40f), Size(s * 0.88f, s * 0.26f))
    drawOval(light, Offset(s * 0.06f, s * 0.42f), Size(s * 0.88f, s * 0.14f))
    drawOval(ink, Offset(s * 0.06f, s * 0.40f), Size(s * 0.88f, s * 0.26f), style = Stroke(s * 0.035f))
    drawArc(dome, 180f, 180f, true, Offset(s * 0.28f, s * 0.14f), Size(s * 0.44f, s * 0.48f))
    drawArc(ink, 180f, 180f, true, Offset(s * 0.28f, s * 0.14f), Size(s * 0.44f, s * 0.48f), style = Stroke(s * 0.035f))
    drawCircle(Color.White.copy(alpha = 0.6f), s * 0.05f, Offset(s * 0.38f, s * 0.24f))
    for (fx in listOf(0.24f, 0.42f, 0.58f, 0.76f)) drawCircle(Color(0xFFFFD54F), s * 0.045f, Offset(s * fx, s * 0.55f))
}

private fun DrawScope.moonFace(s: Float) {
    val c = Offset(s * 0.5f, s * 0.5f)
    drawCircle(Color(0xFFFFF176), s * 0.36f, c)
    drawCircle(Color(0xFFFFD54F), s * 0.36f, c, style = Stroke(s * 0.035f))
    drawCircle(Color(0xFFE6C229), s * 0.07f, Offset(s * 0.38f, s * 0.42f))
    drawCircle(Color(0xFFE6C229), s * 0.05f, Offset(s * 0.62f, s * 0.60f))
    drawCircle(Color(0xFF5D4037), s * 0.035f, Offset(s * 0.38f, s * 0.46f))
    drawCircle(Color(0xFF5D4037), s * 0.035f, Offset(s * 0.62f, s * 0.46f))
    drawArc(Color(0xFF5D4037), 20f, 140f, false, Offset(s * 0.38f, s * 0.50f), Size(s * 0.24f, s * 0.16f), style = Stroke(s * 0.035f, cap = StrokeCap.Round))
}

private fun DrawScope.planet(s: Float) {
    val body = Color(0xFF7E57C2)
    val ring = Color(0xFFFFCA28)
    val ink = Color(0xFF4527A0)
    drawCircle(body, s * 0.26f, Offset(s * 0.5f, s * 0.52f))
    drawOval(Color(0xFF9575CD), Offset(s * 0.34f, s * 0.38f), Size(s * 0.18f, s * 0.12f))
    drawCircle(ink.copy(alpha = 0.6f), s * 0.26f, Offset(s * 0.5f, s * 0.52f), style = Stroke(s * 0.03f))
    rotate(-22f, Offset(s * 0.5f, s * 0.52f)) {
        drawOval(ring, Offset(s * 0.06f, s * 0.42f), Size(s * 0.88f, s * 0.22f), style = Stroke(s * 0.07f))
    }
    drawCircle(Color.White, s * 0.04f, Offset(s * 0.80f, s * 0.22f))
    drawCircle(Color.White.copy(alpha = 0.8f), s * 0.025f, Offset(s * 0.18f, s * 0.78f))
}
