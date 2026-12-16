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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import com.example.audio.SoundEffectPlayer
import com.example.data.GameRepository
import com.example.shared.SoundManager
import com.example.shared.withFrameNanosEco
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sin
import kotlin.random.Random

private val SKY_COLORS = listOf(
    Color(0xFFE76F6F), Color(0xFFEE9A5A), Color(0xFFF7CD67), Color(0xFF8AC68A),
    Color(0xFF82D5BB), Color(0xFF889DF0), Color(0xFFB77DEE), Color(0xFFFFF8EC)
)
private const val STARS = 14

private class Edge(val a: Int, val b: Int, val color: Int)

/**
 * «Созвездия»: ночное небо со звёздами. Проведи пальцем от звезды к звезде (или тапай по очереди) —
 * между ними зажигается линия выбранного цвета и звучит нота. Замкнул фигуру — звёзды вспыхивают.
 * Внизу восемь цветов и круглая кнопка «заново». Без очков, таймеров и текста.
 */
private class SkyWorld {
    var w = 0f; var h = 0f; var u = 1f
    var t = 0f
    val sx = FloatArray(STARS); val sy = FloatArray(STARS)
    val glow = FloatArray(STARS)
    val edges = ArrayList<Edge>()
    val parent = IntArray(STARS) { it }
    var current = -1
    var color = 2
    var fx = 0f; var fy = 0f; var dragging = false
    var chain = 0
    var placed = false
    var sound: (String, Float) -> Unit = { _, _ -> }
    private val rnd = Random(21)

    fun init(width: Float, height: Float, density: Float) {
        if (placed && w == width && h == height) return
        w = width; h = height; u = density
        if (!placed) {
            // сетка 5×3 с дрожью
            var n = 0
            for (r in 0 until 3) for (c in 0 until 5) {
                if (n >= STARS) break
                val jx = (rnd.nextFloat() - 0.5f) * 0.10f; val jy = (rnd.nextFloat() - 0.5f) * 0.07f
                sx[n] = 0f + (0.12f + 0.19f * c + jx); sy[n] = 0.18f + 0.22f * r + jy; n++
            }
            placed = true
        }
    }
    fun px(i: Int) = sx[i] * w
    fun py(i: Int) = sy[i] * h
    fun hit(x: Float, y: Float): Int {
        var best = -1; var bd = 38f * u
        for (i in 0 until STARS) { val d = hypot(px(i) - x, py(i) - y); if (d < bd) { bd = d; best = i } }
        return best
    }
    fun find(a: Int): Int { var x = a; while (parent[x] != x) x = parent[x]; return x }

    // кнопки внизу: 8 цветов + «заново»
    fun btnX(i: Int) = w * (0.08f + 0.84f * i / 8f)
    fun btnY() = h * 0.90f
    fun btnR() = 22f * u

    fun connect(a: Int, b: Int) {
        if (edges.any { (it.a == a && it.b == b) || (it.a == b && it.b == a) }) return
        val closes = find(a) == find(b)
        edges.add(Edge(a, b, color))
        parent[find(a)] = find(b)
        glow[a] = 1f; glow[b] = 1f
        chain++
        sound("bead_${chain % 5 + 1}", 0.8f)
        if (closes) {
            val root = find(a)
            for (i in 0 until STARS) if (find(i) == root) glow[i] = 1.6f
            sound("xyl_1", 0.7f); sound("xyl_5", 0.7f); sound("xyl_8", 0.7f)
        }
    }

    fun down(x: Float, y: Float) {
        fx = x; fy = y; dragging = true
        for (i in 0..8) if (hypot(btnX(i) - x, btnY() - y) < 30f * u) {
            if (i < 8) { color = i; sound("bead_2", 0.6f) } else { edges.clear(); for (k in 0 until STARS) parent[k] = k; current = -1; sound("bead_1", 0.6f) }
            dragging = false; return
        }
        val s = hit(x, y)
        if (s < 0) { current = -1; return }
        if (current >= 0 && s != current) connect(current, s)
        current = s; glow[s] = 1f
    }
    fun move(x: Float, y: Float) {
        fx = x; fy = y
        if (!dragging || current < 0) return
        val s = hit(x, y)
        if (s >= 0 && s != current) { connect(current, s); current = s }
    }
    fun up() { dragging = false }

    fun step(dt: Float) {
        t += dt
        for (i in 0 until STARS) glow[i] = max(0f, glow[i] - dt * 1.2f)
    }
}

@Composable
fun ConstellationScreen(repository: GameRepository, soundPlayer: SoundEffectPlayer) {
    val context = LocalContext.current
    val soundManager = remember(soundPlayer) { SoundManager.getInstance(context, soundPlayer) }
    val world = remember { SkyWorld() }
    var tick by remember { mutableIntStateOf(0) }

    LaunchedEffect(Unit) {
        soundManager.preloadRaw((1..5).map { "bead_$it" } + listOf("xyl_1", "xyl_5", "xyl_8"))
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
            .background(Color(0xFF1F2B4D))
            .testTag("sky_root")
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
            drawSky(world)
        }
    }
}

private fun DrawScope.drawStar(cx: Float, cy: Float, r: Float, col: Color) {
    val p = Path()
    for (k in 0 until 10) {
        val rr = if (k % 2 == 0) r else r * 0.45f
        val a = -Math.PI.toFloat() / 2f + k * Math.PI.toFloat() / 5f
        val x = cx + cos(a) * rr; val y = cy + sin(a) * rr
        if (k == 0) p.moveTo(x, y) else p.lineTo(x, y)
    }
    p.close()
    drawPath(p, col)
}

private fun DrawScope.drawSky(wd: SkyWorld) {
    val w = size.width; val h = size.height; val u = wd.u
    drawRect(Brush.verticalGradient(listOf(Color(0xFF1F2B4D), Color(0xFF4B4A8A), Color(0xFFB77DAE))), Offset.Zero, size)
    // луна
    drawCircle(Color(0x22FFF8EC), 46f * u, Offset(w * 0.9f, h * 0.12f))
    drawCircle(Color(0xFFFFF1D6), 28f * u, Offset(w * 0.9f, h * 0.12f))
    drawCircle(Color(0xFFF2E2BE), 6f * u, Offset(w * 0.9f - 9f * u, h * 0.12f - 5f * u))
    // россыпь мелких звёздочек
    val rnd = Random(3)
    for (i in 0 until 40) {
        val tw = 0.5f + 0.5f * sin(wd.t * 2f + i)
        drawCircle(Color(0xFFFFF8EC).copy(alpha = 0.25f + 0.35f * tw), 1.6f * u, Offset(rnd.nextFloat() * w, rnd.nextFloat() * h * 0.8f))
    }
    // силуэт города
    val city = Color(0xFF2A2347)
    var x = 0f
    val cr = Random(9)
    while (x < w) {
        val bw = (28f + cr.nextFloat() * 40f) * u; val bh = (30f + cr.nextFloat() * 60f) * u
        drawRect(city, Offset(x, h * 0.80f - bh + 40f * u), Size(bw, bh + h))
        x += bw
    }
    // линии
    for (e in wd.edges) {
        val c = SKY_COLORS[e.color]
        drawLine(c.copy(alpha = 0.35f), Offset(wd.px(e.a), wd.py(e.a)), Offset(wd.px(e.b), wd.py(e.b)), 9f * u, StrokeCap.Round)
        drawLine(c, Offset(wd.px(e.a), wd.py(e.a)), Offset(wd.px(e.b), wd.py(e.b)), 3.5f * u, StrokeCap.Round)
    }
    if (wd.dragging && wd.current >= 0)
        drawLine(SKY_COLORS[wd.color].copy(alpha = 0.7f), Offset(wd.px(wd.current), wd.py(wd.current)), Offset(wd.fx, wd.fy), 3f * u, StrokeCap.Round)
    // звёзды
    for (i in 0 until wd.sx.size) {
        val g = wd.glow[i]
        val tw = 1f + 0.08f * sin(wd.t * 3f + i * 1.7f)
        if (g > 0f) drawCircle(Color(0xFFF7CD67).copy(alpha = (g * 0.4f).coerceAtMost(0.6f)), (22f + 16f * g) * u, Offset(wd.px(i), wd.py(i)))
        drawStar(wd.px(i), wd.py(i), (14f + 5f * g.coerceAtMost(1f)) * u * tw, if (i == wd.current) Color(0xFFFFFFFF) else Color(0xFFFFE9A8))
    }
    // кнопки цветов и «заново»
    for (i in 0..8) {
        val cx = wd.btnX(i); val cy = wd.btnY(); val r = wd.btnR()
        if (i < 8) {
            drawCircle(SKY_COLORS[i], r, Offset(cx, cy))
            if (i == wd.color) drawCircle(Color(0xFFFFF8EC), r + 4f * u, Offset(cx, cy), style = Stroke(3f * u))
        } else {
            drawCircle(Color(0xFFB77DEE), r, Offset(cx, cy))
            drawArc(Color(0xFFFFF8EC), 40f, 280f, false, Offset(cx - r * 0.5f, cy - r * 0.5f), Size(r, r), style = Stroke(3f * u, cap = StrokeCap.Round))
        }
    }
}
