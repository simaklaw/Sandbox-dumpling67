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
        onSound(if (best != null) "frog_tongue" else "frog_miss", if (best != null) 0.9f else 0.8f)
    }

    fun step(dt: Float) {
        t += dt
        happy = (happy - dt).coerceAtLeast(0f)
        gulp = (gulp - dt * 4f).coerceAtLeast(0f)
        for (m in mosq) if (m.respawn > 0f) { m.respawn -= dt; if (m.respawn <= 0f) place(m) }
        if (tongueOn) {
            val before = tongueT
            tongueT += dt
            if (before < OUT && tongueT >= OUT && caught != null) {
                caught!!.respawn = 1.2f
                gulp = 1f
                onSound("frog_gulp", 0.95f); onHaptic()
                eatenRow++
                if (eatenRow >= 5) { eatenRow = 0; happy = 1.2f }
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
        soundManager.preloadRaw(listOf("frog_tongue", "frog_gulp", "frog_miss"))
        world.onSound = { n, v -> soundManager.playFxRaw(n, v) }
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
    drawOval(Color(0xFF5FA864), Offset(cx - w * 0.30f, baseY - h * 0.04f), Size(w * 0.60f, h * 0.10f))
    val hop = if (wd.happy > 0f) kotlin.math.abs(sin(wd.happy * 9f)) * h * 0.06f else 0f
    val sq = 1f + 0.10f * wd.gulp
    val fy = baseY - hop
    val bw = min(w * 0.32f, h * 0.30f) * sq
    val bh = bw * 0.78f / sq
    val green = Color(0xFF6DBF5E)
    drawOval(green, Offset(cx - bw / 2f, fy - bh), Size(bw, bh))
    drawOval(Color(0xFFD9F0B8), Offset(cx - bw * 0.30f, fy - bh * 0.62f), Size(bw * 0.60f, bh * 0.55f))
    for (s in intArrayOf(-1, 1)) {
        val ex = cx + s * bw * 0.26f
        val ey = fy - bh * 0.92f
        drawCircle(green, bw * 0.15f, Offset(ex, ey))
        drawCircle(Color(0xFFFFF8EC), bw * 0.10f, Offset(ex, ey))
        drawCircle(Color(0xFF52372F), bw * 0.05f, Offset(ex + s * bw * 0.01f, ey + bw * 0.01f))
    }
    // рот
    val mouthY = fy - bh * 0.62f
    drawLine(Color(0xFF52372F), Offset(cx - bw * 0.2f, mouthY), Offset(cx + bw * 0.2f, mouthY), 2.5f * u, StrokeCap.Round)
    // щёчки
    drawCircle(Color(0x66F8A6B2), bw * 0.06f, Offset(cx - bw * 0.36f, mouthY))
    drawCircle(Color(0x66F8A6B2), bw * 0.06f, Offset(cx + bw * 0.36f, mouthY))
    // язычок
    val r = wd.reach()
    if (r > 0f) {
        val ox = cx; val oy = mouthY
        val tipX = ox + (wd.tx - ox) * r
        val tipY = oy + (wd.ty - oy) * r
        drawLine(Color(0xFFE8788E), Offset(ox, oy), Offset(tipX, tipY), 9f * u, StrokeCap.Round)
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
