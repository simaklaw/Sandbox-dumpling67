package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import com.example.audio.SoundEffectPlayer
import com.example.data.GameRepository
import com.example.shared.SoundManager
import com.example.shared.rememberHaptics
import com.example.shared.withFrameNanosEco
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.sin

private const val XYL_COUNT = 8
private const val HARP_COUNT = 12

private val XYL_COLORS = listOf(
    Color(0xFFE76F6F), Color(0xFFEE9A5A), Color(0xFFF4C95D), Color(0xFF8AC68A),
    Color(0xFF6CC3B0), Color(0xFF6E94E8), Color(0xFFA27FE0), Color(0xFFE88FB3)
)

/**
 * «Ксилофон и арфа»: сверху разноцветные пластины (короткая — выше звук), снизу струны.
 * Тап — нота, проведение пальцем — переливы. До пяти пальцев одновременно.
 * Нет очков, текста и ошибок: любая нота звучит красиво (пентатоника у арфы).
 */
@Composable
fun XylophoneHarpScreen(repository: GameRepository, soundPlayer: SoundEffectPlayer) {
    val context = LocalContext.current
    val soundManager = remember(soundPlayer) { SoundManager.getInstance(context, soundPlayer) }
    val haptics = rememberHaptics()
    val plateSquash = remember { FloatArray(XYL_COUNT) }
    val stringShake = remember { FloatArray(HARP_COUNT) }
    var tick by remember { mutableIntStateOf(0) }

    LaunchedEffect(Unit) {
        soundManager.preloadRaw(
            (1..XYL_COUNT).map { "xyl_$it" } + (1..HARP_COUNT).map { "harp_%02d".format(it) }
        )
    }
    LaunchedEffect(Unit) {
        var last = 0L
        while (true) {
            withFrameNanosEco { now ->
                val dt = if (last == 0L) 0f else ((now - last) / 1_000_000_000f).coerceAtMost(0.05f)
                last = now
                for (i in plateSquash.indices) plateSquash[i] = max(0f, plateSquash[i] - dt * 6f)
                for (i in stringShake.indices) stringShake[i] = max(0f, stringShake[i] - dt * 0.9f)
                tick++
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFFFFF1D6), Color(0xFFFBD9C4))))
            .testTag("xylophone_root")
            .pointerInput(Unit) {
                // ключ, на котором стоит каждый палец: пока он не сменился, нота не повторяется
                val lastKey = HashMap<Long, Int>()
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Main)
                        val w = size.width.toFloat()
                        val h = size.height.toFloat()
                        for (c in event.changes) {
                            val id = c.id.value
                            if (c.changedToUp() || !c.pressed) { lastKey.remove(id); continue }
                            val key = hitKey(c.position.x, c.position.y, w, h)
                            if (key < 0) { lastKey.remove(id); c.consume(); continue }
                            if (lastKey[id] != key) {
                                lastKey[id] = key
                                if (key < XYL_COUNT) {
                                    plateSquash[key] = 1f
                                    soundManager.playFxRaw("xyl_${key + 1}", 0.95f)
                                } else {
                                    val s = key - XYL_COUNT
                                    stringShake[s] = 1f
                                    soundManager.playFxRaw("harp_%02d".format(s + 1), 0.9f)
                                }
                                haptics.vibrateShort()
                            }
                            c.consume()
                        }
                    }
                }
            }
    ) {
        Canvas(Modifier.fillMaxSize()) {
            @Suppress("UNUSED_VARIABLE") val redraw = tick
            drawInstrument(plateSquash, stringShake, tick)
        }
    }
}

// ───────── геометрия: одна и та же для рисования и для попаданий ─────────

private fun plateRect(i: Int, w: Float, h: Float): FloatArray {
    val gap = w * 0.012f
    val pw = (w * 0.92f - gap * (XYL_COUNT - 1)) / XYL_COUNT
    val x = w * 0.04f + i * (pw + gap)
    val ph = h * (0.40f - 0.17f * i / (XYL_COUNT - 1))
    val cy = h * 0.31f
    return floatArrayOf(x, cy - ph / 2f, pw, ph)
}

private fun stringX(i: Int, w: Float): Float = w * (0.07f + 0.86f * i / (HARP_COUNT - 1))

private fun stringTop(i: Int, h: Float): Float = h * (0.60f + 0.11f * (HARP_COUNT - 1 - i) / (HARP_COUNT - 1) * -1f + 0.11f)

private fun hitKey(x: Float, y: Float, w: Float, h: Float): Int {
    if (y < h * 0.54f) {
        for (i in 0 until XYL_COUNT) {
            val r = plateRect(i, w, h)
            if (x >= r[0] - w * 0.006f && x <= r[0] + r[2] + w * 0.006f && y >= r[1] && y <= r[1] + r[3]) return i
        }
        return -1
    }
    var best = -1
    var bestD = w * 0.5f / (HARP_COUNT - 1)
    for (i in 0 until HARP_COUNT) {
        val d = abs(stringX(i, w) - x)
        if (d < bestD && y >= stringTop(i, h) - h * 0.04f) { bestD = d; best = XYL_COUNT + i }
    }
    return best
}

private fun DrawScope.drawInstrument(squash: FloatArray, shake: FloatArray, tick: Int) {
    val w = size.width
    val h = size.height
    // рейки под пластинами
    val railColor = Color(0xFFB98B5E)
    drawRoundRect(railColor, Offset(w * 0.06f, h * 0.20f), Size(w * 0.88f, h * 0.018f), CornerRadius(8f))
    drawRoundRect(railColor, Offset(w * 0.06f, h * 0.40f), Size(w * 0.88f, h * 0.018f), CornerRadius(8f))
    for (i in 0 until XYL_COUNT) {
        val r = plateRect(i, w, h)
        val s = 1f - 0.06f * squash[i]
        val cy = r[1] + r[3] / 2f
        val ph = r[3] * s
        val top = cy - ph / 2f
        val col = XYL_COLORS[i]
        // тёплая тень
        drawRoundRect(Color(0x33794F27), Offset(r[0] + 4f, top + 8f), Size(r[2], ph), CornerRadius(r[2] * 0.22f))
        drawRoundRect(col, Offset(r[0], top), Size(r[2], ph), CornerRadius(r[2] * 0.22f))
        drawRoundRect(Color(0x55FFFFFF), Offset(r[0] + r[2] * 0.14f, top + ph * 0.06f), Size(r[2] * 0.26f, ph * 0.88f), CornerRadius(r[2] * 0.1f))
        // винтики
        val screw = Color(0xCCFFF8EC)
        drawCircle(screw, r[2] * 0.09f, Offset(r[0] + r[2] / 2f, top + ph * 0.12f))
        drawCircle(screw, r[2] * 0.09f, Offset(r[0] + r[2] / 2f, top + ph * 0.88f))
    }
    // струны арфы
    val bottom = h * 0.95f
    drawRoundRect(Color(0xFFB98B5E), Offset(w * 0.03f, h * 0.56f), Size(w * 0.94f, h * 0.02f), CornerRadius(10f))
    for (i in 0 until HARP_COUNT) {
        val x = stringX(i, w)
        val top = stringTop(i, h)
        val amp = shake[i] * w * 0.012f
        val col = XYL_COLORS[i % XYL_COLORS.size]
        val steps = 14
        var px = x
        var py = top
        for (k in 1..steps) {
            val f = k / steps.toFloat()
            val y = top + (bottom - top) * f
            val nx = x + sin(f * Math.PI.toFloat()) * amp * sin(tick * 0.9f + i)
            drawLine(col, Offset(px, py), Offset(nx, y), strokeWidth = w * 0.007f + 2f)
            px = nx; py = y
        }
        drawCircle(col, w * 0.011f, Offset(x, top))
    }
}
