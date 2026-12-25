package com.example.ui.screens

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize

private val ink = Color(0xFF354861)
private val steel = Color(0xFFB4CED5)
private val stripe = Color(0xFFFFF1B6)
// цвета шланга совпадают с запечённым в спрайте (tools/alien_model/render/fire.html)
private val hose = Color(0xFFD9AC5C)
private val hoseShade = Color(0xFF9A6A2A)
private val reelDark = Color(0xFF9A6A2A)
private val reelLight = Color(0xFFE6B866)

/** Зелик — готовый кадр с каской, курткой и стволом в обеих лапках; здесь дорисовывается только шланг по земле. */
internal fun DrawScope.drawFireCrew(world: FireWorld, zelik: ImageBitmap) {
    val s = world.zelikSize()
    val origin = Offset(world.zelikX(), world.zelikY())
    val coupling = drawEngine(world)
    val ground = world.h * 0.895f
    drawOval(Color(0x36314C54), Offset(origin.x + 0.34f * s, ground - 0.028f * s), Size(0.40f * s, 0.06f * s))
    val end = origin + Offset(FireZelikFrames.HOSE_U * s, FireZelikFrames.HOSE_V * s)
    // от катушки влево к краю машины и плавной петлёй вверх, в хвост шланга из спрайта (он входит горизонтально)
    val path = Path().apply {
        moveTo(coupling.x, coupling.y)
        cubicTo(coupling.x - s * 0.24f, coupling.y, end.x - s * 0.11f, end.y, end.x + s * 0.02f, end.y)
    }
    drawPath(path, hoseShade, style = Stroke(0.062f * s, cap = StrokeCap.Round))
    drawPath(path, hose, style = Stroke(0.048f * s, cap = StrokeCap.Round))
    drawCircle(ink, s * 0.045f, coupling)
    drawCircle(steel, s * 0.032f, coupling)
    val cell = FireZelikFrames.SIZE
    val side = s.toInt().coerceAtLeast(1)
    drawImage(zelik, srcOffset = IntOffset(world.frame % 4 * cell, world.frame / 4 * cell), srcSize = IntSize(cell, cell),
        dstOffset = IntOffset(origin.x.toInt(), origin.y.toInt()), dstSize = IntSize(side, side),
        filterQuality = FilterQuality.High)
}

/** Машина кабиной к дому, катушкой к Зелику. Возвращает точку катушки, откуда тянется шланг. */
private fun DrawScope.drawEngine(world: FireWorld): Offset {
    val w = world.truckWidth()
    val left = world.truckX()
    val top = world.truckBase() - 0.55f * w
    // рисунок сделан кабиной влево и отражается целиком
    withTransform({ scale(-1f, 1f, Offset(left + w / 2f, top)) }) { drawEngineBody(world) }
    return Offset(left + w * (1f - 0.706f), top + w * 0.31f)
}

/** Local coordinates in units of truck width, cab to the left. */
private fun DrawScope.drawEngineBody(world: FireWorld) {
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
    drawCircle(reelDark, 0.112f * s, reel)
    drawCircle(reelLight, 0.082f * s, reel, style = Stroke(0.024f * s))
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
}
