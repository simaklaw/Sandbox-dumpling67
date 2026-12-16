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
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.example.R
import com.example.audio.SoundEffectPlayer
import com.example.data.GameRepository
import com.example.shared.SoundManager
import com.example.shared.withFrameNanosEco
import kotlin.math.abs
import kotlin.math.sin
import kotlin.random.Random

private const val COLS = 3
private const val ROWS = 4
private const val GOAL = 8

private class Drop(var x: Float, var y: Float, var vx: Float, var vy: Float, var life: Float, val splash: Boolean = false)
private class Flame(val cell: Int, var hp: Float = 1f, var age: Float = 0f)

/**
 * «Зелик-пожарный»: в окнах дома загораются весёлые огоньки, мини-Зелик тушит их из шланга.
 * Палец тянет струю: вода летит туда, куда показывает палец. Потушил восемь — Зелик прыгает от радости.
 * Огонь никому не вредит, дом не сгорает, времени и проигрыша нет.
 */
private class FireWorld {
    var w = 0f; var h = 0f; var u = 1f
    var t = 0f
    val drops = ArrayList<Drop>()
    val flames = ArrayList<Flame>()
    var aiming = false
    var aimX = 0f; var aimY = 0f
    var spray = 0f
    var nextFire = 1.0f
    var out = 0
    var joy = 0f
    var hoseSoundAt = 0f
    var dropSoundAt = 0f
    private val rnd = Random(11)
    var sound: (String, Float) -> Unit = { _, _ -> }

    fun init(width: Float, height: Float, density: Float) { w = width; h = height; u = density }

    // дом справа, окна сеткой 3×4
    fun houseX() = w * 0.40f
    fun houseW() = w * 0.56f
    fun houseTop() = h * 0.10f
    fun houseH() = h * 0.82f
    fun winRect(cell: Int): FloatArray {
        val cw = houseW() / COLS; val ch = houseH() / ROWS
        val c = cell % COLS; val r = cell / COLS
        val ww = cw * 0.56f; val wh = ch * 0.60f
        return floatArrayOf(houseX() + c * cw + (cw - ww) / 2f, houseTop() + r * ch + (ch - wh) / 2f, ww, wh)
    }
    fun muzzleX() = w * 0.17f
    fun muzzleY() = h * 0.70f

    fun step(dt: Float) {
        t += dt
        joy = (joy - dt).coerceAtLeast(0f)
        if (flames.size < 3) {
            nextFire -= dt
            if (nextFire <= 0f) {
                nextFire = 1.5f + rnd.nextFloat() * 1.5f
                val free = (0 until COLS * ROWS).filter { c -> flames.none { it.cell == c } }
                if (free.isNotEmpty()) { flames.add(Flame(free[rnd.nextInt(free.size)])); sound("fire_spawn", 0.7f) }
            }
        }
        for (f in flames) f.age += dt
        if (aiming) {
            spray += dt
            while (spray > 0.03f) {
                spray -= 0.03f
                val tf = 0.6f
                val g = 1200f * u
                val dx = aimX - muzzleX(); val dy = aimY - muzzleY()
                val jitter = (rnd.nextFloat() - 0.5f) * 30f * u
                drops.add(Drop(muzzleX(), muzzleY(), dx / tf + jitter, dy / tf - 0.5f * g * tf + jitter, 1.1f))
            }
            if (t - hoseSoundAt > 0.4f) { hoseSoundAt = t; sound("kc_whoosh", 0.35f) }
        }
        val g = 1200f * u
        val it = drops.iterator()
        while (it.hasNext()) {
            val d = it.next()
            d.life -= dt
            d.vy += g * dt
            d.x += d.vx * dt; d.y += d.vy * dt
            var dead = d.life <= 0f || d.y > h
            if (!dead && !d.splash) {
                val hit = flames.firstOrNull { f ->
                    val r = winRect(f.cell)
                    d.x >= r[0] && d.x <= r[0] + r[2] && d.y >= r[1] && d.y <= r[1] + r[3]
                }
                if (hit != null) {
                    hit.hp -= 0.05f
                    dead = true
                    if (t - dropSoundAt > 0.18f) { dropSoundAt = t; sound("rain_drop${1 + rnd.nextInt(4)}", 0.5f) }
                    repeat(2) { drops.add(Drop(d.x, d.y, (rnd.nextFloat() - 0.5f) * 300f * u, -rnd.nextFloat() * 250f * u, 0.35f, true)) }
                }
            }
            if (dead) it.remove()
        }
        val fi = flames.iterator()
        while (fi.hasNext()) {
            val f = fi.next()
            if (f.hp <= 0f) {
                fi.remove()
                val r = winRect(f.cell)
                repeat(10) { drops.add(Drop(r[0] + r[2] / 2f, r[1] + r[3] / 2f, (rnd.nextFloat() - 0.5f) * 500f * u, -rnd.nextFloat() * 400f * u, 0.5f, true)) }
                sound("fire_out", 0.9f)
                out++
                if (out >= GOAL) { out = 0; joy = 1.6f }
            }
        }
    }
}

@Composable
fun FireZelikScreen(repository: GameRepository, soundPlayer: SoundEffectPlayer) {
    val context = LocalContext.current
    val soundManager = remember(soundPlayer) { SoundManager.getInstance(context, soundPlayer) }
    val world = remember { FireWorld() }
    val zelik: ImageBitmap = ImageBitmap.imageResource(R.drawable.wl_zelik)
    var tick by remember { mutableIntStateOf(0) }

    LaunchedEffect(Unit) {
        soundManager.preloadRaw(listOf("fire_spawn", "fire_out", "kc_whoosh", "rain_drop1", "rain_drop2", "rain_drop3", "rain_drop4"))
        world.sound = { n, v -> soundManager.playFxRaw(n, v) }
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
            .background(Color(0xFFBFE3F2))
            .testTag("fire_root")
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val ev = awaitPointerEvent()
                        val c = ev.changes.firstOrNull { it.pressed }
                        if (c != null) { world.aiming = true; world.aimX = c.position.x; world.aimY = c.position.y; c.consume() }
                        else world.aiming = false
                    }
                }
            }
    ) {
        Canvas(Modifier.fillMaxSize()) {
            @Suppress("UNUSED_VARIABLE") val redraw = tick
            world.init(size.width, size.height, density)
            drawFireWorld(world, zelik)
        }
    }
}

private fun DrawScope.drawFireWorld(wd: FireWorld, zelik: ImageBitmap) {
    val w = size.width; val h = size.height; val u = wd.u
    drawRect(Brush.verticalGradient(listOf(Color(0xFFBFE3F2), Color(0xFFFFF1D6))), Offset.Zero, Size(w, h * 0.9f))
    drawRect(Color(0xFF8AC68A), Offset(0f, h * 0.88f), Size(w, h * 0.12f))
    // дом
    val hx = wd.houseX(); val hw = wd.houseW(); val ht = wd.houseTop(); val hh = wd.houseH()
    drawRoundRect(Color(0x33794F27), Offset(hx + 6f * u, ht + 8f * u), Size(hw, hh), CornerRadius(14f * u))
    drawRoundRect(Color(0xFFE59266), Offset(hx, ht), Size(hw, hh), CornerRadius(14f * u))
    for (cell in 0 until COLS * ROWS) {
        val r = wd.winRect(cell)
        drawRoundRect(Color(0xFFFFF1D6), Offset(r[0] - 4f * u, r[1] - 4f * u), Size(r[2] + 8f * u, r[3] + 8f * u), CornerRadius(8f * u))
        drawRoundRect(Color(0xFF7FB8D8), Offset(r[0], r[1]), Size(r[2], r[3]), CornerRadius(6f * u))
        val f = wd.flames.firstOrNull { it.cell == cell }
        if (f != null) {
            val k = f.hp.coerceIn(0.2f, 1f) * (0.9f + 0.1f * sin(f.age * 14f))
            val cx = r[0] + r[2] / 2f; val by = r[1] + r[3] * 0.95f
            val fw = r[2] * 0.5f * k; val fh = r[3] * 0.85f * k
            drawOval(Color(0xFFE76F4F), Offset(cx - fw, by - fh), Size(fw * 2f, fh))
            drawOval(Color(0xFFF7CD67), Offset(cx - fw * 0.6f, by - fh * 0.7f), Size(fw * 1.2f, fh * 0.7f))
            // весёлые глазки: огонёк добрый
            drawCircle(Color(0xFF52372F), 2.5f * u, Offset(cx - fw * 0.28f, by - fh * 0.45f))
            drawCircle(Color(0xFF52372F), 2.5f * u, Offset(cx + fw * 0.28f, by - fh * 0.45f))
        }
    }
    // Зелик (клетка 0 листа 3×2) с лёгким покачиванием; в радости подпрыгивает
    val zs = (h * 0.36f).toInt().coerceAtMost((w * 0.34f).toInt())
    val hop = if (wd.joy > 0f) abs(sin(wd.joy * 8f)) * zs * 0.25f else 0f
    drawImage(
        image = zelik,
        srcOffset = IntOffset(0, 0), srcSize = IntSize(256, 256),
        dstOffset = IntOffset((w * 0.02f).toInt(), (h * 0.88f - zs - hop).toInt()),
        dstSize = IntSize(zs, zs)
    )
    // шланг: от Зелика к рукаву
    drawLine(Color(0xFFB77DEE), Offset(w * 0.06f, h * 0.88f), Offset(wd.muzzleX(), wd.muzzleY()), 7f * u)
    drawCircle(Color(0xFFF7CD67), 8f * u, Offset(wd.muzzleX(), wd.muzzleY()))
    // вода
    for (d in wd.drops) {
        val a = (d.life * 2f).coerceIn(0.3f, 1f)
        drawCircle(Color(0xFF5FB3E8).copy(alpha = a), (if (d.splash) 3.5f else 5.5f) * u, Offset(d.x, d.y))
    }
    // прогресс: восемь звёздочек-кружков
    for (i in 0 until GOAL) {
        val x = w * 0.18f + i * 15f * u
        drawCircle(if (i < wd.out) Color(0xFFF7CD67) else Color(0x66FFFFFF), 5f * u, Offset(x, h * 0.05f))
    }
}
