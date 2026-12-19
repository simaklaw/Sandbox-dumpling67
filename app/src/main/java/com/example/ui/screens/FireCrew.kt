package com.example.ui.screens

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize

private val ink = Color(0xFF354861)
private val steel = Color(0xFFB4CED5)
private val stripe = Color(0xFFFFF1B6)
private val coat = Color(0xFFE85B35)
private val hoseDark = Color(0xFF52467C)
private val hoseLight = Color(0xFFAC90E7)

internal fun DrawScope.drawFireCrew(world: FireWorld, zelik: ImageBitmap) {
    val s = world.zelikSize()
    val origin = Offset(world.zelikX(), world.zelikY())
    val hand = Offset(world.handX(), world.handY())
    val direction = Offset(world.dirX, world.dirY)
    val nozzle = Offset(world.muzzleX(), world.muzzleY())
    val coupling = drawEngine(world)
    val ground = world.h * 0.895f
    drawOval(Color(0x36314C54), Offset(origin.x + 0.29f * s, ground - 0.025f * s), Size(0.42f * s, 0.055f * s))
    val hose = Path().apply {
        moveTo(coupling.x, coupling.y)
        cubicTo(coupling.x + s * 0.045f, world.truckBase(), hand.x + s * 0.06f, world.truckBase(), hand.x + s * 0.065f, ground)
        cubicTo(hand.x + s * 0.09f, hand.y + s * 0.11f, hand.x - direction.x * s * 0.09f, hand.y - direction.y * s * 0.09f, hand.x, hand.y)
    }
    for (layer in 0..2) {
        val color = when (layer) { 0 -> hoseDark; 1 -> hoseLight; else -> Color(0x66FFFFFF) }
        val width = when (layer) { 0 -> 0.079f; 1 -> 0.055f; else -> 0.014f }
        drawPath(hose, color, style = Stroke(width * s, cap = StrokeCap.Round))
    }
    drawCircle(ink, s * 0.054f, coupling)
    drawCircle(steel, s * 0.041f, coupling)
    drawCircle(hoseDark, s * 0.028f, coupling)
    val side = s.toInt().coerceAtLeast(1)
    drawImage(zelik, srcOffset = IntOffset(256, 256), srcSize = IntSize(256, 256),
        dstOffset = IntOffset(origin.x.toInt(), origin.y.toInt()), dstSize = IntSize(side, side))
    drawUniform(origin, s)
    val support = hand + direction * (s * 0.085f)
    drawSleeve(origin + Offset(0.59f, 0.58f) * s, support, s, Color(0xFFB94A36))
    drawSleeve(origin + Offset(0.40f, 0.62f) * s, hand, s, coat)
    val back = hand - direction * (s * 0.036f)
    drawLine(ink, back, nozzle, s * 0.079f, cap = StrokeCap.Round)
    drawLine(steel, back, nozzle, s * 0.049f, cap = StrokeCap.Round)
    drawLine(ink, nozzle - direction * (s * 0.017f), nozzle, s * 0.062f)
    drawCircle(Color(0xFF9EEDFF), s * 0.017f, nozzle)
    drawGlove(support, direction, s * 0.041f)
    drawGlove(hand, direction, s * 0.047f)
}

private fun DrawScope.drawSleeve(start: Offset, end: Offset, s: Float, color: Color) {
    val elbow = start + (end - start) * 0.42f + Offset(0f, s * 0.083f)
    val cloth = Path().apply { moveTo(start.x, start.y); quadraticTo(elbow.x, elbow.y, end.x, end.y) }
    drawPath(cloth, ink, style = Stroke(s * 0.087f, cap = StrokeCap.Round))
    drawPath(cloth, color, style = Stroke(s * 0.068f, cap = StrokeCap.Round))
    val cuff = end + (elbow - end) * 0.47f
    val forearm = end - elbow
    val normal = Offset(-forearm.y, forearm.x) * (s * 0.03f / forearm.getDistance().coerceAtLeast(1f))
    drawLine(stripe, cuff - normal, cuff + normal, s * 0.019f, cap = StrokeCap.Round)
}

private fun DrawScope.drawGlove(center: Offset, forward: Offset, radius: Float) {
    val thumb = center - Offset(-forward.y, forward.x) * (radius * 0.67f)
    drawCircle(Color(0xFF9B5426), radius * 1.12f, center)
    drawCircle(Color(0xFFFFBF42), radius, center)
    drawCircle(Color(0xFFFFD170), radius * 0.5f, thumb)
    drawCircle(stripe, radius * 0.21f, thumb - Offset(radius * 0.1f, radius * 0.09f))
}

/** Local coordinates in units of truck width. The pump outlet is the hose's first point. */
private fun DrawScope.drawEngine(world: FireWorld): Offset {
    val s = world.truckWidth()
    val left = world.truckX()
    val top = world.truckBase() - 0.55f * s
    fun p(x: Float, y: Float) = Offset(left + s * x, top + s * y)
    fun panel(x: Float, y: Float, width: Float, height: Float, r: Float, color: Color) {
        drawRoundRect(color, p(x, y), Size(s * width, s * height), CornerRadius(s * r))
    }
    drawOval(Color(0x40314C54), p(0.02f, 0.48f), Size(s * 0.96f, s * 0.105f))
    panel(0.01f, 0.24f, 0.97f, 0.21f, 0.055f, ink)
    panel(0.025f, 0.14f, 0.36f, 0.265f, 0.065f, Color(0xFFDB443F))
    panel(0.065f, 0.17f, 0.255f, 0.145f, 0.026f, ink)
    panel(0.08f, 0.18f, 0.225f, 0.116f, 0.02f, Color(0xFF9DE1F1))
    drawLine(Color.White, p(0.16f, 0.2f), p(0.13f, 0.25f), s * 0.024f, cap = StrokeCap.Round)
    panel(0.15f, 0.08f, 0.11f, 0.06f, 0.02f, Color(0xFF3989C9))
    panel(0.166f, 0.09f, 0.034f, 0.029f, 0.01f, Color(0xFFC5F4FF))
    panel(0f, 0.34f, 0.07f, 0.05f, 0.018f, stripe)
    panel(0.36f, 0.105f, 0.61f, 0.30f, 0.045f, Color(0xFFC73D35))
    panel(0.375f, 0.12f, 0.58f, 0.24f, 0.032f, Color(0xFFFA6351))
    panel(0.38f, 0.315f, 0.57f, 0.037f, 0.008f, stripe)
    panel(0.405f, 0.149f, 0.165f, 0.159f, 0.016f, steel)
    for (i in 0..2) panel(0.42f, 0.18f + i * 0.04f, 0.135f, 0.012f, 0.005f, ink)
    val reel = p(0.706f, 0.23f)
    drawCircle(hoseDark, 0.112f * s, reel)
    drawCircle(hoseLight, 0.082f * s, reel, style = Stroke(0.024f * s))
    drawCircle(stripe, 0.036f * s, reel)
    for (i in 0..6) {
        val x = 0.36f + 0.09f * i
        drawLine(steel, p(x, 0.015f), p(x, 0.089f), s * 0.023f)
    }
    for (i in 0..1) {
        val y = 0.015f + i * 0.075f
        drawLine(ink, p(0.31f, y), p(0.977f, y), s * 0.021f, cap = StrokeCap.Round)
        val wheel = p(0.2f + i * 0.52f, 0.443f)
        drawCircle(ink, 0.107f * s, wheel)
        drawCircle(steel, 0.061f * s, wheel)
        drawCircle(Color.White, 0.027f * s, wheel)
    }
    return p(0.91f, 0.26f)
}

private fun DrawScope.drawUniform(origin: Offset, s: Float) {
    fun p(x: Float, y: Float) = origin + Offset(x * s, y * s)
    val helmet = Color(0xFFFFB52E)
    val helmetPath = Path().apply {
        moveTo(p(0.35f, 0.325f).x, p(0f, 0.325f).y)
        quadraticTo(p(0.36f, 0.225f).x, p(0f, 0.225f).y, p(0.5f, 0f).x, p(0f, 0.225f).y)
        quadraticTo(p(0.64f, 0f).x, p(0f, 0.225f).y, p(0.65f, 0f).x, p(0f, 0.325f).y)
        close()
    }
    drawPath(helmetPath, helmet)
    drawRoundRect(Color(0xFFE58A22), p(0.335f, 0.312f), Size(s * 0.33f, s * 0.032f), CornerRadius(s * 0.016f))
    drawCircle(stripe, s * 0.025f, p(0.5f, 0.282f))
    drawCircle(coat, s * 0.013f, p(0.5f, 0.282f))
    drawRoundRect(coat, p(0.38f, 0.572f), Size(s * 0.24f, s * 0.17f), CornerRadius(s * 0.026f))
    for (i in 0..1) {
        val y = 0.635f + 0.055f * i
        drawLine(stripe, p(0.395f, y), p(0.605f, y), s * 0.023f, cap = StrokeCap.Round)
        val x = 0.395f + i * 0.115f
        drawRoundRect(ink, p(x, 0.765f), Size(s * 0.095f, s * 0.062f), CornerRadius(s * 0.022f))
        drawLine(stripe, p(x + 0.01f, 0.795f), p(x + 0.085f, 0.795f), s * 0.01f, cap = StrokeCap.Round)
    }
    drawLine(Color(0xFFB94432), p(0.5f, 0.575f), p(0.5f, 0.74f), s * 0.01f)
}
