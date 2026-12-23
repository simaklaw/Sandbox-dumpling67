package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.imageResource
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.audio.SoundEffectPlayer
import com.example.data.GameRepository
import com.example.shared.LoopHandle
import com.example.shared.SoundManager
import com.example.shared.FrameDt
import com.example.shared.withFrameDtEco
import kotlin.math.min
import kotlin.math.sin

private const val WATER_LOOP = "fz_water_loop"

private class HoseSound(private val manager: SoundManager) {
    private var handle: LoopHandle? = null
    private var level = 0f
    private var retry = 0f

    fun update(active: Boolean, dt: Float) {
        if (!active && handle == null) {
            retry = 0f
            return
        }
        retry -= dt
        if (active && handle == null && retry <= 0f) {
            retry = 0.25f
            handle = manager.startLoop(WATER_LOOP)
        }
        val loop = handle ?: return
        level = (level + dt * (if (active) 2.2f else -1.6f)).coerceIn(0f, 0.3f)
        if (!active && level == 0f) stop() else manager.setLoopVolume(loop, level)
    }

    fun stop() {
        handle?.let { manager.stopLoop(it, 0) }
        handle = null
        level = 0f
        retry = 0f
    }
}

@Composable
fun FireZelikScreen(repository: GameRepository, soundPlayer: SoundEffectPlayer) {
    val context = LocalContext.current
    val manager = remember(soundPlayer) { SoundManager.getInstance(context, soundPlayer) }
    val hose = remember(manager) { HoseSound(manager) }
    val owner = LocalLifecycleOwner.current
    val density = LocalDensity.current.density
    val world = remember(density) { FireWorld() }
    val zelik = ImageBitmap.imageResource(R.drawable.fz_zelik)
    var tick by remember { mutableIntStateOf(0) }

    DisposableEffect(owner, world, hose) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE) {
                world.cancelAim()
                hose.stop()
            }
        }
        owner.lifecycle.addObserver(observer)
        onDispose {
            owner.lifecycle.removeObserver(observer)
            world.cancelAim()
            hose.stop()
        }
    }
    LaunchedEffect(world, manager, hose) {
        manager.preloadRaw(listOf("fz_spawn", "fz_out", "fz_cheer", "fz_siren", WATER_LOOP,
            "rain_drop1", "rain_drop2", "rain_drop3", "rain_drop4"))
        world.sound = { name, volume -> manager.playFxRaw(name, volume) }
        var siren = false // мягкая «уи-уа» один раз при входе, когда звук уже загрузился
        var sirenWait = 0f
        val frameDt = FrameDt(firstDt = 0f, minDt = 0f, maxDt = 0.05f)
        while (true) {
            withFrameDtEco(frameDt) { dt ->
                world.step(dt)
                if (!siren) {
                    sirenWait += dt
                    siren = manager.playFxRaw("fz_siren", 0.5f) || sirenWait > 2f
                }
                hose.update(world.jet != null, dt)
                tick++
            }
        }
    }
    Canvas(
        Modifier.fillMaxSize().background(Color(0xFFBFE3F2)).testTag("fire_root")
            .onSizeChanged { world.init(it.width.toFloat(), it.height.toFloat(), density) }
            .pointerInput(world) {
                try {
                    awaitPointerEventScope {
                        while (true) {
                            val pressed = awaitPointerEvent().changes.firstOrNull { it.pressed }
                            if (pressed == null) world.cancelAim() else {
                                world.aiming = true
                                world.aimX = pressed.position.x
                                world.aimY = pressed.position.y
                                pressed.consume()
                            }
                        }
                    }
                } finally {
                    world.cancelAim()
                }
            }
    ) {
        @Suppress("UNUSED_VARIABLE") val redraw = tick
        if (world.w > 0f && world.h > 0f) drawFireWorld(world, zelik)
    }
}

private fun DrawScope.drawFireWorld(wd: FireWorld, zelik: ImageBitmap) {
    val w = size.width
    val h = size.height
    val u = wd.u
    drawRect(Brush.verticalGradient(listOf(Color(0xFF9ED9F1), Color(0xFFD8F0F0), Color(0xFFFFEBCB)), endY = h * 0.91f))
    val sunR = min(w, h) * 0.075f
    val sunC = Offset(w * 0.82f, h * 0.12f)
    drawCircle(Color(0x33FFF1C4), sunR * 1.7f, sunC)
    drawCircle(Color(0xFFFFE9A8), sunR, sunC)
    for (i in 0..5) {
        val bx = w * (0.03f + i * 0.105f)
        val bh = h * (0.07f + (i % 3) * 0.025f)
        drawRoundRect(Color(0x7AB4D9D5), Offset(bx, h * 0.89f - bh), Size(w * 0.075f, bh), CornerRadius(8f * u))
    }
    drawRect(Color(0xFF83C58A), Offset(0f, h * 0.89f), Size(w, h * 0.11f))
    drawRect(Color(0xFF6FAF79), Offset(0f, h * 0.89f), Size(w, 4f * u))
    drawHouse(wd)
    for (puff in wd.smoke) {
        val fade = (puff.life / puff.maxLife).coerceIn(0f, 1f)
        val radius = (5f + (1f - fade) * 14f) * u
        val center = Offset(puff.x, puff.y)
        drawCircle(Color(0xFF687C85).copy(alpha = 0.08f * fade), radius * 1.55f, center)
        drawCircle(Color(0xFF71828A).copy(alpha = 0.16f * fade), radius, center)
        drawCircle(Color(0xFFB8C6C8).copy(alpha = 0.2f * fade), radius * 0.48f, center - Offset(radius * 0.22f, radius * 0.18f))
    }
    for (puff in wd.steam) {
        val fade = (puff.life / puff.maxLife).coerceIn(0f, 1f)
        val radius = (4f + (1f - fade) * 12f) * u
        val center = Offset(puff.x, puff.y)
        drawCircle(Color(0xFFE8F6FF).copy(alpha = 0.26f * fade), radius, center)
        drawCircle(Color.White.copy(alpha = 0.22f * fade), radius * 0.55f, center - Offset(radius * 0.2f, radius * 0.2f))
    }
    for (rescue in wd.rescues) {
        val progress = rescue.age / 0.72f
        if (progress >= 1f) continue
        val rect = wd.winRect(rescue.cell)
        val r = min(rect[2], rect[3]) * (0.09f + 0.11f * progress)
        for (i in -1..1) {
            val x = rect[0] + rect[2] * (0.64f + i * (0.12f + progress * 0.12f))
            val y = rect[1] + rect[3] * (0.52f - progress * 0.68f) + i * i * r * 0.45f
            drawCircle(Color.White.copy(alpha = 0.64f * (1f - progress)), r, Offset(x, y))
        }
    }
    drawFireCrew(wd, zelik)
    wd.jet?.let { drawWater(it, wd.t, wd.u) }
    for (drop in wd.drops) {
        if (drop.splash) {
            // брызги вытянуты по направлению полёта — это капли, а не горошины
            val alpha = (drop.life * 2.6f).coerceIn(0f, 0.9f)
            val head = Offset(drop.x, drop.y)
            drawLine(Color(0xFF6CC3F2).copy(alpha = alpha), head - Offset(drop.vx, drop.vy) * 0.028f, head, 3.6f * u, StrokeCap.Round)
            drawCircle(Color.White.copy(alpha = alpha * 0.8f), 1.2f * u, head)
        }
    }
    for (i in 0 until FIRE_GOAL) {
        val x = w * 0.12f + i * 15f * u
        val y = h * 0.045f
        drawCircle(if (i < wd.out) Color(0xFFFFC94F) else Color(0xA6FFFFFF), 5.5f * u, Offset(x, y))
        if (i < wd.out) drawCircle(Color(0xBFFFFFFF), 1.6f * u, Offset(x - 1.4f * u, y - 1.7f * u))
    }
}

/**
 * Струя воды: сужающаяся у ствола и расширяющаяся к концу лента по баллистической дуге, с рябью по краям,
 * бегущими бликами, отрывающимися каплями и пеной там, куда бьёт.
 */
private fun DrawScope.drawWater(jet: FireJet, t: Float, u: Float) {
    val n = 28
    val points = Array(n + 1) { i -> val s = jet.flight * i / n; Offset(jet.xAt(s), jet.yAt(s)) }
    val normals = Array(n + 1) { i ->
        val d = points[minOf(i + 1, n)] - points[maxOf(i - 1, 0)]
        val len = d.getDistance().coerceAtLeast(0.001f)
        Offset(-d.y / len, d.x / len)
    }
    fun ribbon(scale: Float, wobble: Float): Path {
        fun half(i: Int, side: Float): Float {
            val k = i / n.toFloat()
            val ripple = sin(k * 23f - t * 26f + side * 1.9f) * 0.22f + sin(k * 51f - t * 41f + side) * 0.12f
            return (3.6f + 7.4f * k) * u * scale * (1f + ripple * wobble * k)
        }
        return Path().apply {
            moveTo(points[0].x, points[0].y)
            for (i in 0..n) { val p = points[i] + normals[i] * half(i, 1f); lineTo(p.x, p.y) }
            for (i in n downTo 0) { val p = points[i] - normals[i] * half(i, -1f); lineTo(p.x, p.y) }
            close()
        }
    }
    val from = points[0]
    val to = points[n]
    drawPath(ribbon(1.45f, 1.4f), Brush.linearGradient(listOf(Color(0x558FD3F7), Color(0x338FD3F7)), from, to))
    drawPath(ribbon(1f, 1f), Brush.linearGradient(listOf(Color(0xF23FA6E8), Color(0xD96CC3F2), Color(0x9EA9DCF7)), from, to))
    drawPath(ribbon(0.42f, 1.2f), Brush.linearGradient(listOf(Color(0xF2E8F8FF), Color(0x99E8F8FF)), from, to))
    // блики бегут от ствола к цели
    for (k in 0 until 14) {
        val a = ((k * 0.0714f + t * 1.9f) % 1f)
        val i = (a * (n - 2)).toInt()
        val shift = sin(k * 2.7f) * (2f + 6f * a) * u
        drawLine(Color.White.copy(alpha = 0.75f), points[i] + normals[i] * shift, points[i + 2] + normals[i + 2] * shift,
            (1.3f + (k % 3) * 0.5f) * u, StrokeCap.Round)
    }
    // отрывающиеся капли у конца струи
    for (k in 0 until 16) {
        val a = 0.45f + 0.55f * ((k * 0.618f + t * 1.7f) % 1f)
        val i = (a * n).toInt().coerceAtMost(n)
        val spread = sin(k * 4.1f + t * 3f) * 22f * u * a * a
        drawCircle(Color(0xFF8FD3F7).copy(alpha = 0.85f - a * 0.4f), (1.6f + (k % 4) * 0.6f) * u,
            points[i] + normals[i] * spread + Offset(0f, 6f * u * a * a))
    }
    // пена в точке удара
    for (k in 0 until 7) {
        val phase = (t * 2.6f + k / 7f) % 1f
        val angle = k * 0.9f + t * 0.7f
        val c = to + Offset(kotlin.math.cos(angle), sin(angle)) * ((5f + 17f * phase) * u)
        drawCircle(Color(0xFFD6F4FF).copy(alpha = 0.75f * (1f - phase)), (3f + 6f * phase) * u, c)
    }
    drawCircle(Color.White.copy(alpha = 0.6f), (7f + sin(t * 30f) * 1.5f) * u, to)
}

private fun DrawScope.drawHouse(wd: FireWorld) {
    val u = wd.u
    val hx = wd.houseX()
    val hw = wd.houseW()
    val ht = wd.houseTop()
    val hh = wd.houseH()
    drawRoundRect(Color(0x3D648A83), Offset(hx + 9f * u, ht + 12f * u), Size(hw, hh), CornerRadius(20f * u))
    drawRoundRect(Color(0xFFB96849), Offset(hx - 5f * u, ht - 5f * u), Size(hw + 10f * u, hh + 10f * u), CornerRadius(21f * u))
    drawRoundRect(Brush.horizontalGradient(listOf(Color(0xFFF2A174), Color(0xFFE58B61), Color(0xFFD97955))),
        Offset(hx, ht), Size(hw, hh), CornerRadius(18f * u))
    drawRoundRect(Color(0xB8FFC095), Offset(hx + 5f * u, ht + 5f * u), Size(hw - 10f * u, 7f * u), CornerRadius(4f * u))
    for (floor in 1 until FIRE_ROWS) {
        val y = ht + hh * floor / FIRE_ROWS
        drawLine(Color(0x47B96D51), Offset(hx + 13f * u, y), Offset(hx + hw - 13f * u, y), 2f * u)
    }
    for (cell in 0 until FIRE_COLS * FIRE_ROWS) {
        val rect = wd.winRect(cell)
        val x = rect[0]
        val y = rect[1]
        val ww = rect[2]
        val wh = rect[3]
        drawRoundRect(Color(0x5C9A5947), Offset(x - 5f * u, y - 3f * u), Size(ww + 10f * u, wh + 11f * u), CornerRadius(13f * u))
        drawRoundRect(Color(0xFFFFEED0), Offset(x - 5f * u, y - 5f * u), Size(ww + 10f * u, wh + 10f * u), CornerRadius(13f * u))
        drawRoundRect(Brush.verticalGradient(listOf(Color(0xFF8DC9E5), Color(0xFF68A9D0)), startY = y, endY = y + wh),
            Offset(x, y), Size(ww, wh), CornerRadius(9f * u))
        drawLine(Color(0x57FFFFFF), Offset(x + ww * 0.16f, y + wh * 0.12f), Offset(x + ww * 0.16f, y + wh * 0.72f), 3f * u, cap = StrokeCap.Round)
        drawRoundRect(Color(0x1FFFFFFF), Offset(x + ww * 0.25f, y + wh * 0.08f), Size(ww * 0.18f, wh * 0.22f), CornerRadius(5f * u))
        val flame = wd.flames.firstOrNull { it.cell == cell }
        val rescue = wd.rescues.firstOrNull { it.cell == cell }
        val glass = Path().apply { addRoundRect(RoundRect(x, y, x + ww, y + wh, CornerRadius(9f * u))) }
        clipPath(glass) {
            if (flame != null) {
                drawRect(Brush.verticalGradient(listOf(Color(0x44FF8A2B), Color(0x00FF8A2B), Color(0x55FF6A2B)),
                    startY = y, endY = y + wh), Offset(x, y), Size(ww, wh))
            }
            if (flame != null || rescue != null) {
                val retreat = if (rescue != null) ((rescue.age - 0.8f) / 0.4f).coerceIn(0f, 1f) else 0f
                drawResident(x + ww * 0.3f, y + wh * (1.02f + retreat * 0.5f), min(wh * 0.62f, ww * 0.86f),
                    cell, flame == null, wd.t + cell)
            }
            if (flame != null) drawFlame(x + ww * 0.68f, y + wh * 0.97f, ww * 0.54f,
                wh * 0.71f * flame.hp.coerceIn(0.24f, 1f), flame.age, cell)
        }
    }
}

private fun DrawScope.drawFlame(cx: Float, base: Float, width: Float, height: Float, age: Float, seed: Int) {
    fun tongue(ox: Float, wf: Float, hf: Float, ph: Float, color: Color) {
        val w = width * wf
        val hh = height * hf * (0.92f + 0.08f * sin(age * 9f + ph))
        val tipX = cx + ox + sin(age * 5.5f + ph) * w * 0.28f
        val tipY = base - hh
        val left = cx + ox - w * 0.5f
        val right = cx + ox + w * 0.5f
        val path = Path().apply {
            moveTo(left, base)
            cubicTo(left - w * 0.22f, base - hh * 0.40f, tipX - w * 0.30f, tipY + hh * 0.34f, tipX, tipY)
            cubicTo(tipX + w * 0.30f, tipY + hh * 0.34f, right + w * 0.22f, base - hh * 0.40f, right, base)
            close()
        }
        drawPath(path, color)
    }
    val ph = seed * 1.7f
    drawCircle(Color(0x33FFB24A), min(width * 0.75f, height), Offset(cx, base - height * 0.35f))
    tongue(-width * 0.26f, 0.42f, 0.62f, ph, Color(0xFFE5582F))
    tongue(width * 0.27f, 0.40f, 0.55f, ph + 2f, Color(0xFFE5582F))
    tongue(0f, 0.62f, 1.0f, ph + 4f, Color(0xFFF4762D))
    tongue(0f, 0.44f, 0.74f, ph + 1f, Color(0xFFFFAE38))
    tongue(0f, 0.26f, 0.46f, ph + 3f, Color(0xFFFFD955))
    tongue(0f, 0.12f, 0.24f, ph + 5f, Color(0xFFFFF4C0))
}

private val residentSkins = intArrayOf(0xFFF2C6A0.toInt(), 0xFFD9A074.toInt(), 0xFFB57A52.toInt(), 0xFFF6D3B3.toInt())
private val residentHair = intArrayOf(0xFF4A3426.toInt(), 0xFF1F1A1A.toInt(), 0xFFB8742E.toInt(), 0xFF8C8C92.toInt())
private val residentShirts = intArrayOf(0xFF4F8FD6.toInt(), 0xFF5DB08A.toInt(), 0xFFD6728A.toInt(), 0xFF8E78C9.toInt())

private fun DrawScope.drawResident(cx: Float, sill: Float, height: Float, cell: Int, happy: Boolean, t: Float) {
    val skin = Color(residentSkins[cell % 4])
    val hair = Color(residentHair[(cell / 2) % 4])
    val shirt = Color(residentShirts[(cell + 1) % 4])
    val r = height * 0.2f
    val shoulder = sill - height * 0.38f
    val head = Offset(cx, shoulder - r * 1.25f)
    val wave = sin(t * (if (happy) 7f else 11f))
    for (side in -1..1 step 2) {
        val start = Offset(cx + side * height * 0.2f, shoulder + height * 0.05f)
        val end = Offset(cx + side * height * (0.38f + 0.04f * wave),
            shoulder - height * (if (happy && side < 0) 0.02f else 0.30f) - height * 0.06f * wave * (if (side > 0) 1f else 0.4f))
        drawLine(shirt, start, end, height * 0.1f, cap = StrokeCap.Round)
        drawCircle(skin, height * 0.06f, end)
    }
    drawRoundRect(shirt, Offset(cx - height * 0.24f, shoulder), Size(height * 0.48f, height * 0.6f), CornerRadius(height * 0.14f))
    drawRect(skin, Offset(cx - r * 0.32f, shoulder - r * 0.5f), Size(r * 0.64f, r * 0.7f))
    drawOval(skin, Offset(head.x - r * 0.92f, head.y - r), Size(r * 1.84f, r * 2.1f))
    drawArc(hair, 180f, 180f, true, Offset(head.x - r, head.y - r * 1.08f), Size(r * 2f, r * 1.7f))
    for (side in -1..1 step 2) {
        drawCircle(Color(0xFF3B2F2A), r * 0.09f, Offset(head.x + side * r * 0.38f, head.y + r * 0.05f))
    }
    if (happy) {
        drawArc(Color(0xFF8C3F3A), 10f, 160f, false, Offset(head.x - r * 0.35f, head.y + r * 0.25f),
            Size(r * 0.7f, r * 0.45f), style = Stroke(r * 0.12f, cap = StrokeCap.Round))
    } else {
        drawOval(Color(0xFF8C3F3A), Offset(head.x - r * 0.16f, head.y + r * 0.45f), Size(r * 0.32f, r * 0.3f))
        for (side in -1..1 step 2) {
            drawLine(Color(0xFF3B2F2A), Offset(head.x + side * r * 0.6f, head.y - r * 0.28f),
                Offset(head.x + side * r * 0.2f, head.y - r * 0.4f), r * 0.08f, cap = StrokeCap.Round)
        }
    }
}
