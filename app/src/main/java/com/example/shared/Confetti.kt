package com.example.shared

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Общая система конфетти и салюта (идеи canvas-confetti: пушка, «реалистичный» залп, фейерверк, звёзды).
 * Физика отдельно от Compose и проверяется тестами; рисует и крутит кадры [ConfettiOverlay].
 * Цвета — палитра «Острова» + белый; частиц не больше [MAX_PARTICLES], чтобы не просадить слабый телефон.
 */
class ConfettiSystem(private val rnd: Random = Random.Default) {
    class Particle(
        var x: Float, var y: Float, var vx: Float, var vy: Float,
        val color: Color, var life: Float, val size: Float, val shape: Shape, val gravity: Float,
    )

    enum class Shape { DOT, STRIP, STAR }

    private class Rocket(var x: Float, var y: Float, val topY: Float, val vy: Float)

    val particles = ArrayList<Particle>()
    private val rockets = ArrayList<Rocket>()

    /** Меняется при каждом новом залпе: по нему [ConfettiOverlay] перезапускает цикл кадров. */
    var revision by mutableIntStateOf(0)
        private set

    fun alive() = particles.isNotEmpty() || rockets.isNotEmpty()

    /** Доля частиц, которые реально добавляются (1 — все; в спокойном режиме [CALM_FACTOR]). */
    var density = 1f

    private fun add(p: Particle) {
        if (particles.size < MAX_PARTICLES && (density >= 1f || rnd.nextFloat() < density)) particles.add(p)
    }

    private fun f() = rnd.nextFloat()

    /** Хлопушка из нижнего угла: полоски и точки веером вверх-внутрь. */
    fun cannon(w: Float, h: Float, left: Boolean, count: Int = 70) {
        val ox = if (left) w * 0.04f else w * 0.96f
        val oy = h * 0.96f
        val dir = if (left) 1f else -1f
        repeat(count) {
            val a = (-60f + f() * 45f) * PI.toFloat() / 180f
            val sp = 500f + f() * 900f
            add(Particle(ox, oy, dir * cos(a) * sp * 0.8f, sin(a) * sp * 1.25f, COLORS.random(rnd),
                1.9f + f(), 8f + f() * 10f, if (rnd.nextBoolean()) Shape.STRIP else Shape.DOT, 700f))
        }
        revision++
    }

    /** Две хлопушки с обеих сторон — большой праздник. */
    fun cannons(w: Float, h: Float, count: Int = 70) { cannon(w, h, true, count); cannon(w, h, false, count) }

    /** Круглый взрыв (салют) в точке. */
    fun burst(x: Float, y: Float, count: Int = 80) {
        val c1 = COLORS.random(rnd); val c2 = COLORS.random(rnd)
        repeat(count) {
            val a = it / count.toFloat() * 2f * PI.toFloat()
            val sp = 220f + f() * 360f
            add(Particle(x, y, cos(a) * sp, sin(a) * sp, if (it % 2 == 0) c1 else c2, 1.3f + f() * 0.5f, 7f, Shape.DOT, 260f))
        }
        repeat(count / 3) {
            val a = f() * 2f * PI.toFloat()
            val sp = f() * 140f
            add(Particle(x, y, cos(a) * sp, sin(a) * sp, Color.White, 1f, 5f, Shape.DOT, 200f))
        }
        revision++
    }

    /** Звёздочки, медленно падающие после выстрела: награда поменьше, чем салют. */
    fun stars(x: Float, y: Float, count: Int = 14) {
        repeat(count) {
            val a = f() * 2f * PI.toFloat()
            val sp = 120f + f() * 260f
            add(Particle(x, y, cos(a) * sp, sin(a) * sp - 120f, COLORS.random(rnd), 1.2f + f() * 0.6f, 14f + f() * 8f, Shape.STAR, 380f))
        }
        revision++
    }

    /** Размер залпа по уровню отклика: малый — несколько звёзд, средний — взрыв, большой — две хлопушки. */
    fun celebrate(tier: FeedbackTier, w: Float, h: Float, x: Float = w / 2f, y: Float = h * 0.4f) {
        when (tier) {
            FeedbackTier.SMALL -> stars(x, y, tier.particles)
            FeedbackTier.MEDIUM -> burst(x, y, tier.particles * 5)
            FeedbackTier.BIG -> cannons(w, h, tier.particles * 2)
        }
    }

    fun rocket(x: Float, fromY: Float, topY: Float) {
        rockets.add(Rocket(x, fromY, topY, -(fromY - topY) / 0.52f))
        revision++
    }

    fun step(dt: Float) {
        val ri = rockets.iterator()
        while (ri.hasNext()) {
            val r = ri.next(); r.y += r.vy * dt
            add(Particle(r.x, r.y, (f() - 0.5f) * 40f, 60f, Color(0xFFFFE082), 0.35f, 5f, Shape.DOT, 0f))
            if (r.y <= r.topY) ri.remove()
        }
        val it = particles.iterator()
        while (it.hasNext()) {
            val p = it.next()
            p.vy += p.gravity * dt; p.vx *= (1f - 0.9f * dt); p.x += p.vx * dt; p.y += p.vy * dt
            p.life -= dt
            if (p.life <= 0f) it.remove()
        }
    }

    fun draw(d: DrawScope) {
        for (p in particles) {
            val a = p.life.coerceIn(0f, 1f)
            when (p.shape) {
                Shape.STRIP -> d.drawLine(p.color.copy(alpha = a), Offset(p.x, p.y), Offset(p.x - p.vx * 0.03f, p.y - p.vy * 0.03f), p.size * 0.5f)
                Shape.DOT -> d.drawCircle(p.color.copy(alpha = a), p.size * (0.5f + 0.5f * a), Offset(p.x, p.y))
                Shape.STAR -> drawStar(d, p, a)
            }
        }
    }

    private fun drawStar(d: DrawScope, p: Particle, a: Float) {
        val path = androidx.compose.ui.graphics.Path()
        val s = p.size * (0.5f + 0.5f * a) * 0.5f
        for (i in 0 until 10) {
            val r = if (i % 2 == 0) s else s * 0.45f
            val ang = (-PI / 2.0 + i * PI / 5.0).toFloat()
            val px = p.x + r * cos(ang); val py = p.y + r * sin(ang)
            if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
        }
        path.close()
        d.drawPath(path, p.color.copy(alpha = a))
    }

    companion object {
        const val MAX_PARTICLES = 400
        val COLORS = listOf(IslandPink, IslandPurple, IslandBlue, IslandYellow, IslandOrange, IslandTeal, IslandGreen, Color.White)
    }
}

/** Слой поверх игры: сам крутит кадры, пока есть частицы, и ничего не делает в покое. Тапы не перехватывает. */
@Composable
fun ConfettiOverlay(system: ConfettiSystem, modifier: Modifier = Modifier.fillMaxSize()) {
    var tick by mutableIntStateOf(0)
    system.density = if (rememberCalmMotion()) CALM_FACTOR else 1f
    LaunchedEffect(system.revision) {
        var last = 0L
        while (system.alive()) {
            withFrameNanosEco { now ->
                val dt = if (last == 0L) 0.016f else ((now - last) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
                last = now
                system.step(dt)
                tick++
            }
        }
    }
    Canvas(modifier = modifier) {
        @Suppress("UNUSED_VARIABLE") val t = tick
        system.draw(this)
    }
}

