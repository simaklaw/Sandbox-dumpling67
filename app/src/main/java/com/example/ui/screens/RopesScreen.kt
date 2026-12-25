package com.example.ui.screens

import androidx.compose.foundation.Canvas
import com.example.shared.PuzikSprite
import com.example.shared.PuzikPose
import com.example.shared.PuzikCostumes
import androidx.compose.runtime.mutableStateOf
import androidx.compose.foundation.layout.size
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.Alignment
import androidx.compose.animation.scaleOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import com.example.audio.SoundEffectPlayer
import com.example.data.GameRepository
import com.example.shared.SoundManager
import com.example.shared.FrameDt
import com.example.shared.withFrameDtEco
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

private val ROPE_COLORS = listOf(
    Color(0xFF4455D6), Color(0xFFE04545), Color(0xFF3DBF4F), Color(0xFFE8C530), Color(0xFFB070D8), Color(0xFF4CC9E8)
)
private const val MAX_ROPES = 6
private const val SLOTS = 7

private class Spark(var x: Float, var y: Float, var vx: Float, var vy: Float, var life: Float, val color: Color)

/**
 * «Верёвочки»: цветные верёвки привязаны к верхней доске, а свободные концы лежат не в своих дырочках внизу —
 * всё перепутано. Перетащи конец-пробку в дырочку с цветным ободком: верёвка распутывается и встаёт ровно.
 * Занятая дырочка меняется местами. Без очков, таймеров и текста; ошибка ничем не наказывается.
 */
private class RopeWorld {
    var w = 0f; var h = 0f; var u = 1f; var t = 0f
    var n = 3
    val slot = IntArray(MAX_ROPES)
    val px = FloatArray(MAX_ROPES); val py = FloatArray(MAX_ROPES)
    var drag = -1
    var dragFrom = 0
    var fx = 0f; var fy = 0f
    var celebrate = 0f
    var finale = false        // все шесть верёвок распутаны
    var onFinale: (Boolean) -> Unit = {}
    var onLevel: (Int) -> Unit = {}
    var ready = false
    val sparks = ArrayList<Spark>()
    var sound: (String, Float) -> Unit = { _, _ -> }
    private val rnd = Random(7)

    val holes get() = min(SLOTS, n + 1)
    val sp get() = w * 0.9f / SLOTS
    val holeR get() = min(sp * 0.38f, h * 0.055f)
    fun holeX(j: Int) = w * 0.05f + (j + 0.5f) * sp
    fun topY() = h * 0.31f
    fun botY() = h * 0.67f
    fun solved(i: Int) = slot[i] == i

    fun init(width: Float, height: Float, density: Float) {
        u = density
        if (ready && w == width && h == height) return
        w = width; h = height
        if (!ready) { newRound(); ready = true }
        for (i in 0 until n) { px[i] = holeX(slot[i]); py[i] = botY() }
    }

    fun newRound() {
        val m = holes
        do {
            val free = (0 until m).shuffled(rnd)
            for (i in 0 until n) slot[i] = free[i]
        } while ((0 until n).any { slot[it] == it })
        for (i in 0 until n) { px[i] = holeX(slot[i]); py[i] = botY() }
        celebrate = 0f; drag = -1
    }

    fun burst(x: Float, y: Float, c: Color, k: Int) {
        for (q in 0 until k) {
            val a = rnd.nextFloat() * 6.283f; val s = (60f + rnd.nextFloat() * 160f) * u
            sparks.add(Spark(x, y, kotlin.math.cos(a) * s, kotlin.math.sin(a) * s - 40f * u, 0.7f + rnd.nextFloat() * 0.5f, c))
        }
    }

    fun down(x: Float, y: Float) {
        if (celebrate > 0f) return
        var best = -1; var bd = holeR * 1.7f
        for (i in 0 until n) {
            val d = hypot(px[i] - x, py[i] - y)
            if (d < bd) { bd = d; best = i }
        }
        if (best >= 0) {
            drag = best; dragFrom = slot[best]; fx = x; fy = y
            sound("bead_1", 0.5f)
        }
    }

    fun move(x: Float, y: Float) { if (drag >= 0) { fx = x; fy = y } }

    fun up() {
        val i = drag
        if (i < 0) return
        drag = -1
        var bj = -1; var bd = sp * 0.62f
        for (j in 0 until holes) {
            val d = hypot(holeX(j) - fx, botY() - fy)
            if (d < bd) { bd = d; bj = j }
        }
        if (bj < 0 || bj == dragFrom) { sound("bead_2", 0.35f); return }
        val other = (0 until n).firstOrNull { it != i && slot[it] == bj }
        val wasSolvedI = solved(i)
        slot[i] = bj
        if (other != null) slot[other] = dragFrom
        for (r in intArrayOf(i, other ?: -1)) {
            if (r >= 0 && solved(r)) {
                sound("xyl_${r + 1}", 0.8f)
                burst(holeX(slot[r]), botY(), ROPE_COLORS[r], 12)
            }
        }
        if (!solved(i) && !wasSolvedI) sound("bead_3", 0.4f)
        if ((0 until n).all { solved(it) }) {
            finale = n >= MAX_ROPES
            celebrate = if (finale) 7f else 2.4f
            if (finale) onFinale(true)
            sound("fanfare_short", 0.8f)
            for (r in 0 until n) burst(holeX(r), (topY() + botY()) / 2f, ROPE_COLORS[r], 18)
        }
    }

    fun step(dt: Float) {
        t += dt
        for (i in 0 until n) {
            if (i == drag) { px[i] += (fx - px[i]) * min(1f, dt * 30f); py[i] += (fy - py[i]) * min(1f, dt * 30f) }
            else { px[i] += (holeX(slot[i]) - px[i]) * min(1f, dt * 16f); py[i] += (botY() - py[i]) * min(1f, dt * 16f) }
        }
        val it = sparks.iterator()
        while (it.hasNext()) {
            val s = it.next()
            s.life -= dt; s.x += s.vx * dt; s.y += s.vy * dt; s.vy += 500f * u * dt
            if (s.life <= 0f) it.remove()
        }
        if (celebrate > 0f) {
            celebrate -= dt
            if (celebrate <= 0f) {
                // после большого финала игра начинается заново с трёх верёвок
                n = if (finale) 3 else min(MAX_ROPES, n + 1)
                if (finale) { finale = false; onFinale(false) }
                onLevel(n)
                newRound()
            } else if (finale && rnd.nextFloat() < dt * 5f) {
                val j = rnd.nextInt(n)
                burst(w * (0.1f + 0.8f * rnd.nextFloat()), h * (0.1f + 0.35f * rnd.nextFloat()), ROPE_COLORS[j], 14)
                sound("xyl_${j + 1}", 0.35f)
            }
        }
    }
}

@Composable
fun RopesScreen(repository: GameRepository, soundPlayer: SoundEffectPlayer) {
    val context = LocalContext.current
    val soundManager = remember(soundPlayer) { SoundManager.getInstance(context, soundPlayer) }
    val prefs = remember { context.getSharedPreferences("ropes_save", android.content.Context.MODE_PRIVATE) }
    var finale by remember { mutableStateOf(false) }
    val costume = remember { PuzikCostumes.load(context) }
    val world = remember {
        RopeWorld().apply {
            n = prefs.getInt("ropes", 3).coerceIn(3, MAX_ROPES)
            onLevel = { prefs.edit().putInt("ropes", it).apply() }
            onFinale = { finale = it }
        }
    }
    var tick by remember { mutableIntStateOf(0) }

    LaunchedEffect(Unit) {
        soundManager.preloadRaw((1..6).map { "xyl_$it" } + listOf("bead_1", "bead_2", "bead_3", "fanfare_short"))
        world.sound = { nme, v -> soundManager.playFxRaw(nme, v) }
    }
    LaunchedEffect(Unit) {
        val frameDt = FrameDt(firstDt = 0f, minDt = 0f, maxDt = 0.05f)
        while (true) {
            withFrameDtEco(frameDt) { dt ->
                world.step(dt)
                tick++
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFFD9B58A))
            .testTag("ropes_root")
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val ev = awaitPointerEvent()
                        val c = ev.changes.firstOrNull() ?: continue
                        if (c.pressed && !c.previousPressed) world.down(c.position.x, c.position.y)
                        else if (c.pressed) world.move(c.position.x, c.position.y)
                        else if (c.previousPressed) world.up()
                        c.consume()
                    }
                }
            }
    ) {
        Canvas(Modifier.fillMaxSize()) {
            @Suppress("UNUSED_VARIABLE") val redraw = tick
            world.init(size.width, size.height, density)
            drawRopes(world)
            if (world.finale) drawGarland(world.t)
        }
        AnimatedVisibility(
            visible = finale,
            enter = scaleIn(transformOrigin = TransformOrigin(0.5f, 1f)),
            exit = scaleOut(transformOrigin = TransformOrigin(0.5f, 1f)),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            PuzikSprite(PuzikPose.JOY, Modifier.size(180.dp), costume)
        }
    }
}

/** Гирлянда финала: два провисающих шнура с мигающими лампочками цветов верёвок. */
private fun DrawScope.drawGarland(t: Float) {
    val w = size.width; val h = size.height
    for (row in 0..1) {
        val y0 = h * (0.035f + 0.075f * row)
        val sag = h * 0.045f
        val path = Path().apply { moveTo(0f, y0); quadraticTo(w / 2f, y0 + sag * 2f, w, y0) }
        drawPath(path, Color(0xFF4E342E), style = Stroke(h * 0.004f))
        for (k in 1..8) {
            val f = k / 9f
            val c = ROPE_COLORS[(k + row) % ROPE_COLORS.size]
            val p = Offset(w * f, y0 + sag * 4f * f * (1f - f) + h * 0.014f)
            val glow = 0.5f + 0.5f * sin(t * 6f + k * 1.7f + row * 3f)
            drawCircle(c.copy(alpha = 0.35f * glow), h * 0.026f, p)
            drawCircle(c, h * 0.012f, p)
            drawCircle(Color.White.copy(alpha = 0.8f * glow), h * 0.004f, p)
        }
    }
}

private fun DrawScope.drawPlank(cx: Float, cy: Float, wd: Float, ht: Float) {
    val tl = Offset(cx - wd / 2f, cy - ht / 2f)
    drawRoundRect(Color(0x33000000), Offset(tl.x + 3f, tl.y + 8f), Size(wd, ht), CornerRadius(ht * 0.14f))
    drawRoundRect(Brush.verticalGradient(listOf(Color(0xFFF08A5A), Color(0xFFDA6A3C)), tl.y, tl.y + ht), tl, Size(wd, ht), CornerRadius(ht * 0.14f))
    drawRoundRect(Color(0xFF8E3F22), tl, Size(wd, ht), CornerRadius(ht * 0.14f), style = Stroke(3f))
    val r = Random(5)
    for (k in 0 until 7) {
        val y = tl.y + ht * (0.15f + 0.7f * r.nextFloat())
        drawLine(Color(0x22733414), Offset(tl.x + wd * 0.04f, y), Offset(tl.x + wd * (0.3f + 0.6f * r.nextFloat()), y + 2f), 2f, StrokeCap.Round)
    }
}

private fun DrawScope.drawHole(x: Float, y: Float, r: Float, ring: Color?, pulse: Float, anchor: Boolean) {
    drawCircle(Color(0xFFB45428), r * 1.2f, Offset(x, y))
    if (ring != null) {
        drawCircle(ring.copy(alpha = 0.85f), r * (1.18f + 0.12f * pulse), Offset(x, y), style = Stroke(r * 0.22f))
    }
    drawCircle(if (anchor) Color(0xFF3A3A40) else Color(0xFF3B1608), r, Offset(x, y))
    if (anchor) for (k in 0 until 4) {
        val a = k * 1.5708f + 0.4f
        drawCircle(Color(0xFF6C6C76), r * 0.11f, Offset(x + kotlin.math.cos(a) * r * 0.62f, y + kotlin.math.sin(a) * r * 0.62f))
    }
}

private fun DrawScope.drawRopes(wd: RopeWorld) {
    val w = size.width; val h = size.height; val u = wd.u
    // деревянный фон: вертикальные волокна
    val gr = Random(11)
    for (k in 0 until 90) {
        val x = gr.nextFloat() * w; val y0 = gr.nextFloat() * h; val l = h * (0.05f + 0.2f * gr.nextFloat())
        drawLine(Color(0x1A6B4423), Offset(x, y0), Offset(x + 3f, y0 + l), 1.6f * u)
    }
    for (k in 1..5) drawLine(Color(0x22FFFFFF), Offset(w * k / 6f, 0f), Offset(w * k / 6f, h), 2f * u)

    val r = wd.holeR
    val plankH = r * 3.0f
    val plankW = w * 0.92f
    // кружки-цвета: загораются, когда верёвка на месте
    for (i in 0 until wd.n) {
        val x = wd.holeX(i); val y = h * 0.15f
        val on = wd.solved(i)
        val rr = r * (if (on) 1.0f + 0.08f * sin(wd.t * 6f + i) else 0.85f)
        drawCircle(Color(0x44000000), rr, Offset(x + 2f, y + 6f))
        drawCircle(ROPE_COLORS[i].copy(alpha = if (on) 1f else 0.55f), rr, Offset(x, y))
        drawCircle(if (on) Color.White else Color(0xFFB9B9C4), rr, Offset(x, y), style = Stroke(r * 0.14f))
    }
    drawPlank(w / 2f, wd.topY(), plankW, plankH)
    drawPlank(w / 2f, wd.botY(), plankW, plankH)
    for (j in 0 until SLOTS) drawHole(wd.holeX(j), wd.topY(), r, null, 0f, anchor = j < wd.n)
    for (j in 0 until wd.holes) {
        val owner = if (j < wd.n) j else -1
        val pulse = if (wd.drag >= 0 && wd.drag == owner) (0.5f + 0.5f * sin(wd.t * 9f)) else 0f
        drawHole(wd.holeX(j), wd.botY(), r, if (owner >= 0) ROPE_COLORS[owner] else null, pulse, false)
    }

    // верёвки: перетащенная рисуется последней
    val order = (0 until wd.n).sortedBy { if (it == wd.drag) 1 else 0 }
    val win = wd.celebrate > 0f
    for (i in order) {
        val ax = wd.holeX(i); val ay = wd.topY()
        val ex = wd.px[i]; val ey = wd.py[i] - if (i == wd.drag) r * 0.3f else 0f
        val dy = ey - ay
        val sway = if (win) sin(wd.t * 7f + i) * r * 0.5f else 0f
        val p = Path().apply {
            moveTo(ax, ay)
            cubicTo(ax + sway, ay + dy * 0.32f, ex - sway, ey - dy * 0.32f, ex, ey)
        }
        val c = ROPE_COLORS[i]
        val dark = Color(c.red * 0.55f, c.green * 0.55f, c.blue * 0.55f, 1f)
        val light = Color(min(1f, c.red + 0.3f), min(1f, c.green + 0.3f), min(1f, c.blue + 0.3f), 1f)
        drawPath(p, Color(0x33000000), style = Stroke(r * 0.62f + 2f, cap = StrokeCap.Round), alpha = 1f)
        drawPath(p, dark, style = Stroke(r * 0.58f, cap = StrokeCap.Round))
        drawPath(p, c, style = Stroke(r * 0.46f, cap = StrokeCap.Round))
        drawPath(p, light.copy(alpha = 0.55f), style = Stroke(r * 0.46f, cap = StrokeCap.Butt, pathEffect = PathEffect.dashPathEffect(floatArrayOf(r * 0.12f, r * 0.34f), 0f)))
        // пробка на конце
        val pr = r * (if (i == wd.drag) 0.95f else 0.82f)
        if (i == wd.drag) drawCircle(Color(0x44000000), pr, Offset(ex + 4f * u, ey + 9f * u))
        drawCircle(c, pr, Offset(ex, ey))
        drawCircle(light.copy(alpha = 0.9f), pr, Offset(ex, ey), style = Stroke(r * 0.1f))
        drawCircle(Color.White.copy(alpha = 0.7f), pr * 0.22f, Offset(ex - pr * 0.3f, ey - pr * 0.32f))
    }
    for (s in wd.sparks) {
        drawCircle(s.color.copy(alpha = max(0f, min(1f, s.life * 2f))), 4f * u, Offset(s.x, s.y))
    }
}
