package com.example.ui.screens

import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

internal const val FIRE_COLS = 3
internal const val FIRE_ROWS = 4
internal const val FIRE_GOAL = 8
private const val CELEBRATION = 1.8f
private const val DROP_PERIOD = 0.035f

internal class Drop(
    var x: Float, var y: Float, var vx: Float, var vy: Float, var life: Float,
    val splash: Boolean = false,
    val targetCell: Int? = null
) {
    fun advance(seconds: Float, gravity: Float) {
        val dt = min(seconds, life.coerceAtLeast(0f))
        x += vx * dt
        y += (vy + 0.5f * gravity * dt) * dt
        vy += gravity * dt
        life -= dt
    }
}

internal class Flame(val cell: Int, var hp: Float = 1f, var age: Float = 0f, var smokeTimer: Float = 0f)
internal class Smoke(
    var x: Float, var y: Float, val vx: Float, var vy: Float, var life: Float,
    val maxLife: Float = life, val cell: Int = -1
)
internal class Rescue(val cell: Int, var age: Float = 0f)

/** One ballistic solution for the barrel, the visible curve and newly emitted water. */
internal class FireJet(
    val x: Float, val y: Float, val vx: Float, val vy: Float,
    val gravity: Float, val flight: Float, val targetCell: Int?
) {
    fun xAt(time: Float) = x + vx * time
    fun yAt(time: Float) = y + (vy + 0.5f * gravity * time) * time
    fun drop() = Drop(x, y, vx, vy, flight, targetCell = targetCell)
}

internal class FireWorld {
    var w = 0f
    var h = 0f
    var u = 1f
    var t = 0f
    val drops = ArrayList<Drop>()
    val flames = ArrayList<Flame>()
    val smoke = ArrayList<Smoke>()
    val steam = ArrayList<Smoke>()
    val rescues = ArrayList<Rescue>()
    var aiming = false
    var aimX = 0f
    var aimY = 0f
    private var spray = 0f
    var nextFire = 0.8f
    var out = 0
    var joy = 0f
    private var dropSoundAt = -1f
    private val rnd = Random(11)
    var sound: (String, Float) -> Unit = { _, _ -> }
    private val windows = Array(FIRE_COLS * FIRE_ROWS) { FloatArray(4) }
    private val splashes = ArrayList<Drop>()

    fun init(width: Float, height: Float, density: Float) {
        if (w == width && h == height && u == density) return
        if (w > 0f && h > 0f) {
            // Old particles are in the previous viewport's pixel coordinates.
            drops.clear()
            smoke.clear()
            steam.clear()
            cancelAim()
        }
        w = width
        h = height
        u = density
        val cw = houseW() / FIRE_COLS
        val ch = houseH() / FIRE_ROWS
        for ((cell, rect) in windows.withIndex()) {
            rect[2] = cw * 0.62f
            rect[3] = ch * 0.61f
            rect[0] = houseX() + (cell % FIRE_COLS) * cw + (cw - rect[2]) / 2f
            rect[1] = houseTop() + (cell / FIRE_COLS) * ch + (ch - rect[3]) / 2f
        }
    }

    fun houseX() = w * 0.325f
    fun houseW() = w * 0.655f
    fun houseTop() = h * 0.075f
    fun houseH() = h * 0.805f
    fun winRect(cell: Int) = windows[cell]
    private fun inside(cell: Int, x: Float, y: Float): Boolean {
        val r = windows[cell]
        return x >= r[0] && x <= r[0] + r[2] && y >= r[1] && y <= r[1] + r[3]
    }

    fun zelikSize() = min(h * 0.32f, w * 0.35f)
    /** Машина стоит на траве перед домом, ниже ног Зелика: крупная, ничего не закрывает. */
    fun truckWidth() = min(w * 0.31f, h * 0.19f)
    fun truckX() = w * 0.014f
    fun truckBase() = h * 0.988f
    fun zelikX() = maxOf(truckX(), min(truckX() + truckWidth(), houseX() - zelikSize() * 0.96f))
    fun hop(): Float {
        val phase = ((CELEBRATION - joy) / CELEBRATION).coerceIn(0f, 1f)
        return if (joy <= 0f) 0f else abs(sin(phase * 4f * Math.PI.toFloat())) * zelikSize() * 0.13f * (1f - phase)
    }
    fun zelikY() = h * 0.895f - zelikSize() * FireZelikFrames.GROUND_V - hop()
    fun handX() = zelikX() + zelikSize() * FireZelikFrames.MID_U
    fun handY() = zelikY() + zelikSize() * FireZelikFrames.MID_V
    /** Кадр спрайта (положение ствола); сопло — точка этого кадра, из неё и бьёт вода. */
    var frame = 2
        private set
    var dirX = 0.8f
        private set
    var dirY = -0.6f
        private set
    fun muzzleX() = zelikX() + zelikSize() * FireZelikFrames.tipU[frame]
    fun muzzleY() = zelikY() + zelikSize() * FireZelikFrames.tipV[frame]
    private val gravity get() = 1150f * u
    var jet: FireJet? = null
        private set

    fun cancelAim() {
        aiming = false
        jet = null
        spray = 0f
    }

    private fun makeJet(): FireJet? {
        // За спину и под ноги не поливаем: цель всегда впереди ствола.
        val tx = maxOf(aimX, handX() + zelikSize() * 0.3f)
        val dx = tx - handX()
        val dy = aimY - handY()
        val distance = hypot(dx, dy)
        if (distance <= 0.17f * zelikSize()) return null
        // Raise the barrel by exactly the gravitational drop. Short shots need less arc.
        val flight = min(0.58f, distance / (950f * u))
        val aimAngle = atan2(-(dy - 0.5f * gravity * flight * flight), dx) * 57.29578f
        frame = FireZelikFrames.angle.indices.minBy { abs(FireZelikFrames.angle[it] - aimAngle) }
        val x = muzzleX()
        val y = muzzleY()
        val vx = (tx - x) / flight
        val vy = (aimY - y - 0.5f * gravity * flight * flight) / flight
        val speed = hypot(vx, vy)
        if (speed <= 0f) return null
        dirX = vx / speed
        dirY = vy / speed
        // Windows are side by side on the facade. A jet aimed at the far window
        // must not be intercepted by a nearer window in the 2D projection.
        val target = windows.indices.firstOrNull { inside(it, aimX, aimY) }
        return FireJet(x, y, vx, vy, gravity, flight, target)
    }

    fun step(dt: Float) {
        if (w <= 0f || h <= 0f || dt < 0f) return
        t += dt
        joy = (joy - dt).coerceAtLeast(0f)
        if (joy == 0f && out >= FIRE_GOAL) out = 0
        updateWindows(dt)
        jet = if (aiming) makeJet() else null
        val stream = jet
        updateDrops(dt)
        // New drops start at this frame's nozzle. Advance only the fractional
        // time since emission, including when a slow frame emits two drops.
        if (stream != null) {
            spray += dt
            while (spray >= DROP_PERIOD) {
                spray -= DROP_PERIOD
                val drop = stream.drop()
                if (advanceDrop(drop, spray)) drops.add(drop)
            }
        } else spray = 0f
        drops.addAll(splashes)
        splashes.clear()
        finishRescues()
    }

    private fun updateWindows(dt: Float) {
        val smokeIterator = smoke.iterator()
        while (smokeIterator.hasNext()) {
            val puff = smokeIterator.next()
            puff.life -= dt
            puff.x += puff.vx * dt
            puff.y += puff.vy * dt
            puff.vy -= 16f * u * dt
            if (puff.life <= 0f) smokeIterator.remove()
        }
        val steamIterator = steam.iterator()
        while (steamIterator.hasNext()) {
            val puff = steamIterator.next()
            puff.life -= dt
            puff.x += puff.vx * dt
            puff.y += puff.vy * dt
            puff.vy -= 22f * u * dt
            if (puff.life <= 0f) steamIterator.remove()
        }
        rescues.forEach { it.age += dt }
        rescues.removeAll { it.age >= 1.2f }
        if (flames.size < 3 && joy <= 0f) {
            nextFire -= dt
            if (nextFire <= 0f) {
                nextFire = 1.35f + rnd.nextFloat() * 1.45f
                val free = windows.indices.filter { cell ->
                    flames.none { it.cell == cell } && rescues.none { it.cell == cell }
                }
                if (free.isNotEmpty()) {
                    flames.add(Flame(free[rnd.nextInt(free.size)]))
                    sound("fz_spawn", 0.55f)
                }
            }
        }
        for (flame in flames) {
            flame.age += dt
            flame.smokeTimer += dt
            val period = 0.26f / flame.hp.coerceIn(0.3f, 1f)
            while (flame.smokeTimer >= period) {
                flame.smokeTimer -= period
                if (smoke.size < 64) {
                    val window = winRect(flame.cell)
                    smoke.add(Smoke(
                        x = window[0] + window[2] * (0.54f + rnd.nextFloat() * 0.2f),
                        y = window[1] + window[3] * 0.32f,
                        vx = (rnd.nextFloat() - 0.5f) * 24f * u,
                        vy = -(24f + rnd.nextFloat() * 30f) * u,
                        life = 0.75f + rnd.nextFloat() * 0.42f,
                        cell = flame.cell
                    ))
                }
            }
        }
    }

    private fun updateDrops(dt: Float) {
        val iterator = drops.iterator()
        while (iterator.hasNext()) {
            if (!advanceDrop(iterator.next(), dt)) iterator.remove()
        }
    }

    private fun advanceDrop(drop: Drop, dt: Float): Boolean {
        drop.advance(dt, gravity)
        // Check the endpoint before expiry, even if dt overshoots the flight time.
        if (!drop.splash) {
            val hit = flames.firstOrNull { flame ->
                flame.hp > 0f && (drop.targetCell == null || flame.cell == drop.targetCell) &&
                    inside(flame.cell, drop.x, drop.y)
            }
            if (hit != null) {
                hit.hp -= 0.055f
                if (t - dropSoundAt > 0.18f) {
                    dropSoundAt = t
                    sound("rain_drop${1 + rnd.nextInt(4)}", 0.27f)
                }
                repeat(3) {
                    splashes.add(Drop(drop.x, drop.y, (rnd.nextFloat() - 0.5f) * 260f * u,
                        -rnd.nextFloat() * 210f * u, 0.34f, true))
                }
                return false
            }
        }
        return drop.life > 0f && drop.y <= h && drop.x >= -40f * u && drop.x <= w + 40f * u
    }

    private fun finishRescues() {
        val iterator = flames.iterator()
        while (iterator.hasNext()) {
            val flame = iterator.next()
            if (flame.hp > 0f) continue
            iterator.remove()
            val rect = winRect(flame.cell)
            smoke.filter { it.cell == flame.cell }.forEach { it.life = min(it.life, 0.16f) }
            // Light, warm steam rises from the extinguished window as a short puff.
            repeat(6) { i ->
                val angle = (i / 6f) * 6.2831855f
                val life = 0.7f + rnd.nextFloat() * 0.35f
                steam.add(Smoke(
                    x = rect[0] + rect[2] * (0.5f + 0.24f * cos(angle)),
                    y = rect[1] + rect[3] * (0.5f + 0.16f * sin(angle)),
                    vx = (rnd.nextFloat() - 0.5f) * 40f * u,
                    vy = -(26f + rnd.nextFloat() * 24f) * u,
                    life = life,
                    cell = flame.cell
                ))
            }
            repeat(12) {
                drops.add(Drop(rect[0] + rect[2] / 2f, rect[1] + rect[3] / 2f,
                    (rnd.nextFloat() - 0.5f) * 430f * u, -rnd.nextFloat() * 330f * u, 0.55f, true))
            }
            sound("fz_out", 0.75f)
            rescues.add(Rescue(flame.cell))
            val previous = out
            out = (out + 1).coerceAtMost(FIRE_GOAL)
            if (previous < FIRE_GOAL && out == FIRE_GOAL) {
                joy = CELEBRATION
                sound("fz_cheer", 0.8f)
            }
        }
    }
}
