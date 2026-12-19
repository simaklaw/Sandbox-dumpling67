package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import com.example.audio.SoundEffectPlayer
import com.example.data.GameRepository
import com.example.shared.SoundManager
import com.example.shared.rememberHaptics
import com.example.shared.withFrameNanosEco
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

private class Mosq(var cx: Float, var cy: Float, var ax: Float, var ay: Float,
                   var fx: Float, var fy: Float, var ph: Float, var respawn: Float = 0f)

/**
 * «Лягушка и комарики»: тап по комарику — лягушка выстреливает язычком и съедает его.
 * Тап мимо — язычок просто мелькает, без наказаний. Пять комариков — лягушка радостно подпрыгивает.
 * Без таймеров, проигрыша и текста.
 */
private class FrogWorld {
    var w = 0f; var h = 0f; var u = 1f
    var t = 0f
    private var lastBuzz = -10f
    val mosq = ArrayList<Mosq>()
    // язычок: 0 — спрятан; фаза «наружу» 0..OUT, потом «назад» 0..BACK
    var tongueOn = false
    var tongueT = 0f
    var tx = 0f; var ty = 0f
    var caught: Mosq? = null
    var eatenRow = 0
    var happy = 0f
    var gulp = 0f
    var onSound: (String, Float) -> Unit = { _, _ -> }
    var onHaptic: () -> Unit = {}
    private val rnd = Random(7)

    fun init(width: Float, height: Float, density: Float) {
        if (w == width && h == height) return
        w = width; h = height; u = density
        if (mosq.isEmpty()) repeat(5) { mosq.add(newMosq()) }
        else for (m in mosq) place(m)
    }

    private fun newMosq() = Mosq(0f, 0f, 0f, 0f, 0f, 0f, 0f).also { place(it) }

    private fun place(m: Mosq) {
        m.cx = w * (0.18f + 0.64f * rnd.nextFloat())
        m.cy = h * (0.14f + 0.40f * rnd.nextFloat())
        m.ax = w * (0.05f + 0.09f * rnd.nextFloat())
        m.ay = h * (0.03f + 0.05f * rnd.nextFloat())
        m.fx = 0.5f + rnd.nextFloat() * 0.7f
        m.fy = 0.7f + rnd.nextFloat() * 0.8f
        m.ph = rnd.nextFloat() * 6.28f
        m.respawn = 0f
    }

    fun px(m: Mosq) = m.cx + m.ax * sin(t * m.fx + m.ph)
    fun py(m: Mosq) = m.cy + m.ay * sin(t * m.fy + m.ph * 1.7f)
    val mouthX get() = w * 0.5f
    val mouthY get() = h * 0.80f

    fun tap(x: Float, y: Float) {
        if (tongueOn) return
        var best: Mosq? = null
        var bd = 64f * u
        for (m in mosq) {
            if (m.respawn > 0f || m === caught) continue
            val d = hypot(px(m) - x, py(m) - y)
            if (d < bd) { bd = d; best = m }
        }
        caught = best
        if (best != null) { tx = px(best); ty = py(best) } else {
            // мимо: язычок мелькает в сторону тапа, но не дальше трети пути
            val dx = x - mouthX; val dy = y - mouthY
            val d = hypot(dx, dy).coerceAtLeast(1f)
            val reach = min(d, h * 0.28f)
            tx = mouthX + dx / d * reach; ty = mouthY + dy / d * reach
        }
        tongueOn = true; tongueT = 0f
        val onFrog = best == null && hypot(x - mouthX, y - mouthY) < 70f * u
        onSound(if (best != null) "frog_tongue" else if (onFrog) "frog_ribbit" else "frog_miss", if (best != null) 0.45f else 0.35f)
    }

    fun step(dt: Float) {
        t += dt
        happy = (happy - dt).coerceAtLeast(0f)
        gulp = (gulp - dt * 4f).coerceAtLeast(0f)
        for (m in mosq) if (m.respawn > 0f) {
            m.respawn -= dt
            if (m.respawn <= 0f) {
                place(m)
                if (t - lastBuzz > 2.5f) { lastBuzz = t; onSound("frog_buzz", 0.28f) }
            }
        }
        if (tongueOn) {
            val before = tongueT
            tongueT += dt
            if (before < OUT && tongueT >= OUT && caught != null) {
                caught!!.respawn = 1.2f
                gulp = 1f
                onSound("frog_gulp", 0.5f); onHaptic()
                eatenRow++
                if (eatenRow >= 5) { eatenRow = 0; happy = 1.2f; onSound("frog_happy", 0.5f) }
            }
            if (tongueT >= OUT + BACK) { tongueOn = false; caught = null }
        }
    }

    /** Доля выдвижения язычка 0..1. */
    fun reach(): Float = if (!tongueOn) 0f else if (tongueT < OUT) tongueT / OUT else 1f - (tongueT - OUT) / BACK

    companion object { const val OUT = 0.12f; const val BACK = 0.16f }
}

@Composable
fun FrogMosquitoScreen(repository: GameRepository, soundPlayer: SoundEffectPlayer) {
    val context = LocalContext.current
    val soundManager = remember(soundPlayer) { SoundManager.getInstance(context, soundPlayer) }
    val haptics = rememberHaptics()
    val world = remember { FrogWorld() }
    var tick by remember { mutableIntStateOf(0) }

    LaunchedEffect(Unit) {
        soundManager.preloadRaw(listOf("frog_tongue", "frog_gulp", "frog_miss", "frog_ribbit", "frog_happy", "frog_buzz"))
        // Новое «ква-ква» длится 520 мс. Без окна записи накладываются друг на друга,
        // поэтому звук идёт не чаще раза в 550 мс, а визуальная реакция — на каждое касание.
        var lastRibbitMs = 0L
        world.onSound = { n, v ->
            if (n == "frog_ribbit") {
                val nowMs = System.nanoTime() / 1_000_000L
                if (nowMs - lastRibbitMs >= 550L) {
                    lastRibbitMs = nowMs
                    soundManager.playFxRaw(n, v)
                }
            } else {
                soundManager.playFxRaw(n, v)
            }
        }
        world.onHaptic = { haptics.vibrateShort() }
    }
    LaunchedEffect(Unit) {
        var last = 0L
        while (true) {
            withFrameNanosEco { now ->
                val dt = if (last == 0L) 0f else ((now - last) / 1_000_000_000f).coerceAtMost(0.05f)
                last = now
                world.step(dt)
                tick++
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF9ADBD0))
            .testTag("frog_root")
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    world.tap(down.position.x, down.position.y)
                    down.consume()
                }
            }
    ) {
        Canvas(Modifier.fillMaxSize()) {
            @Suppress("UNUSED_VARIABLE") val redraw = tick
            world.init(size.width, size.height, density)
            drawFrogWorld(world)
        }
    }
}

private fun DrawScope.drawMosq(x: Float, y: Float, u: Float, t: Float) {
    val flap = 0.6f + 0.4f * sin(t * 40f)
    val wing = Color(0xAAFFFFFF)
    drawOval(wing, Offset(x - 16f * u, y - 14f * u), Size(14f * u, 8f * u * flap))
    drawOval(wing, Offset(x + 2f * u, y - 14f * u), Size(14f * u, 8f * u * flap))
    drawOval(Color(0xFF6B5A55), Offset(x - 9f * u, y - 6f * u), Size(18f * u, 12f * u))
    drawCircle(Color(0xFF6B5A55), 5f * u, Offset(x + 10f * u, y - 1f * u))
    drawCircle(Color(0xFFFFF8EC), 1.6f * u, Offset(x + 11f * u, y - 2f * u))
    drawLine(Color(0xFF6B5A55), Offset(x + 14f * u, y), Offset(x + 21f * u, y + 3f * u), 1.4f * u)
}

private fun DrawScope.drawFrogWorld(wd: FrogWorld) {
    val w = size.width; val h = size.height; val u = wd.u
    // небо, вода, камыши
    drawRect(Brush.verticalGradient(listOf(Color(0xFFBDEBE3), Color(0xFFFFF1D6)), 0f, h * 0.55f), Offset.Zero, Size(w, h * 0.62f))
    drawRect(Brush.verticalGradient(listOf(Color(0xFF6CC3B0), Color(0xFF3F9E94))), Offset(0f, h * 0.62f), Size(w, h * 0.38f))
    for (i in 0 until 7) {
        val x = w * (0.05f + 0.15f * i)
        val sway = sin(wd.t * 1.2f + i) * 6f * u
        drawLine(Color(0xFF7DB874), Offset(x, h * 0.64f), Offset(x + sway, h * (0.40f + 0.05f * (i % 3))), 5f * u, StrokeCap.Round)
        drawOval(Color(0xFF9A6A45), Offset(x + sway - 5f * u, h * (0.37f + 0.05f * (i % 3))), Size(10f * u, 24f * u))
    }
    // комарики
    for (m in wd.mosq) if (m.respawn <= 0f && m !== wd.caught) drawMosq(wd.px(m), wd.py(m), u, wd.t)
    // кувшинка и лягушка
    val cx = w * 0.5f
    val baseY = h * 0.90f
    val bw = min(w * 0.32f, h * 0.30f) * (1f + 0.10f * wd.gulp)
    val bh = bw * 0.78f / (1f + 0.10f * wd.gulp)
    val hop = if (wd.happy > 0f) kotlin.math.abs(sin(wd.happy * 9f)) * h * 0.06f else 0f
    val fy = baseY - hop
    val green = Color(0xFF6DBF5E); val greenDark = Color(0xFF4A9A48); val greenLight = Color(0xFFA6E07A)
    val ink = Color(0xFF3B2A26)
    // круги на воде и кувшинка
    for (k in 0..1) {
        val ph = (wd.t * 0.6f + k * 0.5f) % 1f
        val rr = 1f + 0.12f * ph
        drawOval(Color.White.copy(alpha = 0.25f * (1f - ph)), Offset(cx - w * 0.33f * rr, baseY - h * 0.045f * rr), Size(w * 0.66f * rr, h * 0.12f * rr), style = Stroke(2f * u))
    }
    val padTop = baseY - h * 0.04f
    drawOval(Color(0x33000000), Offset(cx - w * 0.30f, padTop + h * 0.018f), Size(w * 0.60f, h * 0.11f))
    drawOval(Brush.verticalGradient(listOf(Color(0xFF7FCB6A), Color(0xFF4E9E55)), padTop, padTop + h * 0.10f), Offset(cx - w * 0.30f, padTop), Size(w * 0.60f, h * 0.10f))
    for (k in -2..2) drawLine(Color(0x334A8A4A), Offset(cx, padTop + h * 0.05f), Offset(cx + k * w * 0.11f, padTop + h * (0.03f + 0.02f * kotlin.math.abs(k))), 1.6f * u)
    drawOval(Color(0x33FFFFFF), Offset(cx - w * 0.22f, padTop + h * 0.012f), Size(w * 0.14f, h * 0.02f))
    // задние лапы: согнутые, по бокам тела
    for (sd in intArrayOf(-1, 1)) {
        val lx = cx + sd * bw * 0.46f
        drawOval(greenDark, Offset(lx - bw * 0.20f, fy - bh * 0.50f), Size(bw * 0.40f, bh * 0.52f))
        drawOval(green, Offset(lx - bw * 0.16f + sd * bw * 0.02f, fy - bh * 0.46f), Size(bw * 0.30f, bh * 0.40f))
        val fx = lx + sd * bw * 0.12f
        drawOval(greenDark, Offset(fx - bw * 0.17f, fy - bh * 0.08f), Size(bw * 0.34f, bh * 0.10f))
        for (k in -1..1) drawCircle(greenDark, bw * 0.045f, Offset(fx + k * bw * 0.10f + sd * bw * 0.06f, fy - bh * 0.01f))
    }
    // тело с объёмным градиентом
    drawOval(Brush.radialGradient(listOf(greenLight, green, greenDark), Offset(cx - bw * 0.15f, fy - bh * 0.85f), bw * 0.75f), Offset(cx - bw / 2f, fy - bh), Size(bw, bh))
    for ((dx, dy, r0) in listOf(Triple(-0.30f, 0.52f, 0.05f), Triple(0.32f, 0.46f, 0.04f), Triple(-0.12f, 0.30f, 0.035f), Triple(0.18f, 0.34f, 0.045f))) {
        drawCircle(greenDark.copy(alpha = 0.55f), bw * r0, Offset(cx + bw * dx, fy - bh * dy))
    }
    // светлое брюшко
    drawOval(Brush.verticalGradient(listOf(Color(0xFFF2FBC9), Color(0xFFD7EFA4)), fy - bh * 0.58f, fy - bh * 0.06f), Offset(cx - bw * 0.30f, fy - bh * 0.58f), Size(bw * 0.60f, bh * 0.52f))
    // передние лапки с пальцами
    for (sd in intArrayOf(-1, 1)) {
        val ax = cx + sd * bw * 0.20f
        drawOval(green, Offset(ax - bw * 0.06f, fy - bh * 0.30f), Size(bw * 0.12f, bh * 0.30f))
        for (k in -1..1) drawCircle(green, bw * 0.032f, Offset(ax + k * bw * 0.05f, fy))
    }
    // глаза: выпуклые, моргают; от радости — «^ ^»
    val blink = (wd.t % 3.4f) < 0.14f
    for (sd in intArrayOf(-1, 1)) {
        val ex = cx + sd * bw * 0.27f
        val ey = fy - bh * 0.93f
        val er = bw * 0.16f
        drawCircle(greenDark, er * 1.12f, Offset(ex, ey + er * 0.1f))
        drawCircle(Brush.radialGradient(listOf(greenLight, green), Offset(ex - er * 0.3f, ey - er * 0.3f), er * 1.4f), er, Offset(ex, ey))
        if (wd.happy > 0f) {
            drawArc(ink, 200f, 140f, false, Offset(ex - er * 0.55f, ey - er * 0.2f), Size(er * 1.1f, er * 0.9f), style = Stroke(bw * 0.025f, cap = StrokeCap.Round))
        } else if (blink) {
            drawArc(ink, 10f, 160f, false, Offset(ex - er * 0.6f, ey - er * 0.35f), Size(er * 1.2f, er * 0.8f), style = Stroke(bw * 0.025f, cap = StrokeCap.Round))
        } else {
            drawCircle(Color(0xFFFFFBF0), er * 0.72f, Offset(ex, ey))
            val lookX = if (wd.tongueOn) (wd.tx - ex).coerceIn(-1f, 1f) * er * 0.12f else sin(wd.t * 0.7f) * er * 0.1f
            drawCircle(Color(0xFFE6B43A), er * 0.42f, Offset(ex + lookX, ey + er * 0.03f))
            drawCircle(ink, er * 0.26f, Offset(ex + lookX, ey + er * 0.03f))
            drawCircle(Color.White, er * 0.1f, Offset(ex + lookX - er * 0.12f, ey - er * 0.14f))
        }
    }
    drawCircle(greenDark, bw * 0.012f, Offset(cx - bw * 0.05f, fy - bh * 0.78f))
    drawCircle(greenDark, bw * 0.012f, Offset(cx + bw * 0.05f, fy - bh * 0.78f))
    val mouthY = fy - bh * 0.62f
    drawCircle(Color(0x88F8A6B2), bw * 0.065f, Offset(cx - bw * 0.36f, mouthY))
    drawCircle(Color(0x88F8A6B2), bw * 0.065f, Offset(cx + bw * 0.36f, mouthY))
    if (wd.reach() > 0f) {
        drawOval(Color(0xFF8A2F42), Offset(cx - bw * 0.14f, mouthY - bh * 0.045f), Size(bw * 0.28f, bh * 0.09f))
    } else {
        val smile = if (wd.happy > 0f) 1.6f else 1f
        drawArc(ink, 20f, 140f, false, Offset(cx - bw * 0.22f, mouthY - bh * 0.10f * smile), Size(bw * 0.44f, bh * 0.20f * smile), style = Stroke(2.8f * u, cap = StrokeCap.Round))
    }
    if (wd.gulp > 0f) drawOval(Color(0x55FFFFFF), Offset(cx - bw * 0.12f, mouthY + bh * 0.04f), Size(bw * 0.24f, bh * 0.14f * wd.gulp))
    // язычок
    val r = wd.reach()
    if (r > 0f) {
        val ox = cx; val oy = mouthY
        val tipX = ox + (wd.tx - ox) * r
        val tipY = oy + (wd.ty - oy) * r
        drawLine(Color(0xFFE8788E), Offset(ox, oy), Offset(tipX, tipY), 9f * u, StrokeCap.Round)
        drawLine(Color(0x55FFFFFF), Offset(ox, oy - 2f * u), Offset(tipX, tipY - 2f * u), 2f * u, StrokeCap.Round)
        drawCircle(Color(0xFFEF93A5), 8f * u, Offset(tipX, tipY))
        val c = wd.caught
        if (c != null && wd.tongueT >= FrogWorld.OUT) drawMosq(tipX, tipY, u, wd.t)
        else if (c != null) drawMosq(wd.px(c), wd.py(c), u, wd.t)
    }
    // «призрачный» счётчик: пять кружков, без цифр
    val dotR = 9f * u
    for (i in 0 until 5) {
        val x = w * 0.5f + (i - 2) * dotR * 3f
        val filled = i < wd.eatenRow
        drawCircle(if (filled) Color(0xFFF7CD67) else Color(0x55FFFFFF), dotR, Offset(x, h * 0.07f))
    }
}
