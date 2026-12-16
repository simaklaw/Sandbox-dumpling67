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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.audio.SoundEffectPlayer
import com.example.data.GameRepository
import com.example.shared.SoundManager
import com.example.shared.withFrameNanosEco
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

// числа на пузырях: слева и справа вперемешку
private val NUMS = intArrayOf(4, 9, 3, 5, 8, 10, 1, 2, 6, 7)
private val BUBBLE_COLORS = listOf(
    Color(0xFFF8A6B2), Color(0xFFF7CD67), Color(0xFF82D5BB), Color(0xFFB77DEE), Color(0xFF889DF0),
    Color(0xFFE59266), Color(0xFF8AC68A), Color(0xFFF8A6B2), Color(0xFFF7CD67), Color(0xFF82D5BB)
)

private class Bub(var x: Float, var y: Float, var life: Float)

/**
 * «Лодка Пузика»: десять пузырей с числами. Тап по пузырю — лодка плывёт к нему, пузырь лопается нотой
 * (чем больше число, тем выше нота), на нём столько же точек, сколько само число. Тап по лодке — пузырьки из хвоста.
 * Когда лопнули все десять, Пузик радуется. Без таймеров, очков и ошибок.
 */
private class SubWorld {
    var w = 0f; var h = 0f; var u = 1f
    var t = 0f
    var sx = 0f; var sy = 0f; var ready = false
    var tx = 0f; var ty = 0f; var target = -1
    var dir = 1f
    val respawn = FloatArray(10)
    val seen = BooleanArray(10)
    val bubs = ArrayList<Bub>()
    var joy = 0f
    var sound: (String, Float) -> Unit = { _, _ -> }
    private val rnd = Random(5)

    fun init(width: Float, height: Float, density: Float) {
        w = width; h = height; u = density
        if (!ready) { sx = w * 0.5f; sy = h * 0.82f; tx = sx; ty = sy; ready = true }
    }
    fun bx(i: Int) = if (i < 5) w * 0.13f else w * 0.87f
    fun by(i: Int) = h * (0.16f + 0.16f * (i % 5))
    fun br() = min(w * 0.085f, h * 0.075f)

    fun tap(x: Float, y: Float) {
        for (i in 0 until 10) {
            if (respawn[i] > 0f) continue
            if (hypot(bx(i) - x, by(i) - y) < br() * 1.3f) { target = i; tx = bx(i); ty = by(i); return }
        }
        if (hypot(sx - x, sy - y) < br() * 2f) {
            repeat(6) { bubs.add(Bub(sx - dir * br() * 1.6f, sy, 1.4f + rnd.nextFloat())) }
            sound("bead_3", 0.7f)
        } else { target = -1; tx = x; ty = y }   // тап по воде: лодка просто плывёт туда
    }

    fun step(dt: Float) {
        t += dt
        joy = (joy - dt).coerceAtLeast(0f)
        val k = (dt * 2.6f).coerceAtMost(1f)
        if (tx > sx + 2f) dir = 1f else if (tx < sx - 2f) dir = -1f
        sx += (tx - sx) * k; sy += (ty - sy) * k
        if (hypot(tx - sx, ty - sy) > 6f * u && rnd.nextFloat() < 0.4f) bubs.add(Bub(sx - dir * br() * 1.5f, sy + br() * 0.2f, 1.2f))
        if (target >= 0 && hypot(bx(target) - sx, by(target) - sy) < br() * 1.4f) {
            val i = target; target = -1
            respawn[i] = 1.8f
            seen[i] = true
            sound("num_%02d".format(NUMS[i]), 0.95f)
            repeat(8) { bubs.add(Bub(bx(i) + (rnd.nextFloat() - 0.5f) * br(), by(i) + (rnd.nextFloat() - 0.5f) * br(), 0.8f)) }
            if (seen.all { it }) { seen.fill(false); joy = 2f; sound("fanfare_short", 0.8f) }
        }
        for (i in 0 until 10) if (respawn[i] > 0f) respawn[i] -= dt
        val it = bubs.iterator()
        while (it.hasNext()) { val b = it.next(); b.life -= dt; b.y -= 60f * u * dt; if (b.life <= 0f) it.remove() }
    }
}

@Composable
fun PuzikSubmarineScreen(repository: GameRepository, soundPlayer: SoundEffectPlayer) {
    val context = LocalContext.current
    val soundManager = remember(soundPlayer) { SoundManager.getInstance(context, soundPlayer) }
    val world = remember { SubWorld() }
    val puzik: ImageBitmap = ImageBitmap.imageResource(R.drawable.puzik_poses)
    val measurer = rememberTextMeasurer()
    var tick by remember { mutableIntStateOf(0) }

    LaunchedEffect(Unit) {
        soundManager.preloadRaw((1..10).map { "num_%02d".format(it) } + listOf("bead_3", "fanfare_short"))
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
            .background(Color(0xFF3F9E94))
            .testTag("sub_root")
            .pointerInput(Unit) {
                awaitEachGesture {
                    val d = awaitFirstDown(requireUnconsumed = false)
                    world.tap(d.position.x, d.position.y)
                    d.consume()
                }
            }
    ) {
        Canvas(Modifier.fillMaxSize()) {
            @Suppress("UNUSED_VARIABLE") val redraw = tick
            world.init(size.width, size.height, density)
            drawSubWorld(world, puzik, measurer)
        }
    }
}

private fun DrawScope.drawSubWorld(wd: SubWorld, puzik: ImageBitmap, tm: TextMeasurer) {
    val w = size.width; val h = size.height; val u = wd.u
    drawRect(Brush.verticalGradient(listOf(Color(0xFF9ADBD0), Color(0xFF3F9E94), Color(0xFF2E7F8A))), Offset.Zero, size)
    // лучи света
    for (i in 0 until 4) {
        val x = w * (0.15f + 0.22f * i)
        drawRect(Color(0x14FFFFFF), Offset(x, 0f), Size(w * 0.07f, h * 0.6f))
    }
    // дно и камни
    drawRect(Color(0xFFE5C99A), Offset(0f, h * 0.94f), Size(w, h * 0.06f))
    drawOval(Color(0xFF9A8F86), Offset(w * 0.30f, h * 0.90f), Size(w * 0.14f, h * 0.08f))
    drawOval(Color(0xFF8C8279), Offset(w * 0.58f, h * 0.92f), Size(w * 0.18f, h * 0.07f))
    // пузыри с числами
    val r = wd.br()
    for (i in 0 until 10) {
        if (wd.respawn[i] > 0f) continue
        val cx = wd.bx(i); val cy = wd.by(i) + sin(wd.t * 1.5f + i) * 5f * u
        drawCircle(Color(0x33794F27), r, Offset(cx + 3f * u, cy + 4f * u))
        drawCircle(BUBBLE_COLORS[i], r, Offset(cx, cy))
        drawCircle(Color(0x66FFFFFF), r * 0.28f, Offset(cx - r * 0.35f, cy - r * 0.4f))
        val n = NUMS[i]
        val layout = tm.measure(n.toString(), TextStyle(fontSize = (r * 0.9f / density).sp, fontWeight = FontWeight.Bold, color = Color(0xFF52372F)))
        drawText(layout, topLeft = Offset(cx - layout.size.width / 2f, cy - layout.size.height / 2f - r * 0.12f))
        // точки по числу: два ряда
        val dr = r * 0.07f
        for (k in 0 until n) {
            val row = if (n <= 5) 0 else k / 5
            val inRow = if (n <= 5) n else if (row == 0) 5 else n - 5
            val col = if (n <= 5) k else k % 5
            val x0 = cx - (inRow - 1) * dr * 1.4f
            drawCircle(Color(0xFF52372F), dr, Offset(x0 + col * dr * 2.8f, cy + r * 0.55f + (if (n > 5) row * dr * 2.6f - dr * 1.3f else 0f)))
        }
    }
    // частицы-пузырьки
    for (b in wd.bubs) drawCircle(Color(0x88FFFFFF), (3f + 4f * b.life.coerceAtMost(1f)) * u, Offset(b.x, b.y))
    // лодка
    val sr = r * 1.5f
    val hop = if (wd.joy > 0f) kotlin.math.abs(sin(wd.joy * 7f)) * r * 0.4f else 0f
    val cx = wd.sx; val cy = wd.sy - hop + sin(wd.t * 2f) * 3f * u
    // Пузик в люке (рисуем до корпуса: нижняя часть скрыта)
    val ps = (sr * 1.5f).toInt()
    val cell = if (wd.joy > 0f) 7 else 0
    drawImage(puzik, IntOffset((cell % 4) * 256, (cell / 4) * 256), IntSize(256, 256),
        IntOffset((cx - ps / 2f).toInt(), (cy - sr * 1.35f).toInt()), IntSize(ps, ps))
    scale(wd.dir, 1f, Offset(cx, cy)) {
        drawRoundRect(Color(0x33794F27), Offset(cx - sr * 1.2f + 3f * u, cy - sr * 0.5f + 5f * u), Size(sr * 2.4f, sr), CornerRadius(sr * 0.5f))
        drawRoundRect(Color(0xFFF7CD67), Offset(cx - sr * 1.2f, cy - sr * 0.5f), Size(sr * 2.4f, sr), CornerRadius(sr * 0.5f))
        drawRect(Color(0xFFE59266), Offset(cx - sr * 1.2f, cy + sr * 0.1f), Size(sr * 2.4f, sr * 0.1f))
        for (k in -1..1) {
            drawCircle(Color(0xFF7FB8D8), sr * 0.17f, Offset(cx + k * sr * 0.6f, cy - sr * 0.05f))
            drawCircle(Color(0xFFFFF1D6), sr * 0.17f, Offset(cx + k * sr * 0.6f, cy - sr * 0.05f), style = androidx.compose.ui.graphics.drawscope.Stroke(sr * 0.05f))
        }
        // винт
        val pr = sr * 0.28f * (0.6f + 0.4f * sin(wd.t * 30f))
        drawOval(Color(0xFFB77DEE), Offset(cx - sr * 1.45f, cy - pr), Size(sr * 0.25f, pr * 2f))
    }
}
