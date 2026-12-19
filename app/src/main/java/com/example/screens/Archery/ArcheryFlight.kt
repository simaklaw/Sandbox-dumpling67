package com.example.screens.Archery

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.lerp
import kotlin.math.*

internal object ArcheryFlight {

    const val GRAVITY_DP = 1120f
    const val MAX_PULL_DP = 280f
    const val MIN_PULL_DP = 20f

    fun aimPull(off: Offset): Offset =
        if (off.y < 0f) Offset(-off.x, -off.y) else off

    fun upwardPull(dir: Offset): Offset {
        val minY = sin(12f * PI.toFloat() / 180f)
        return if (dir.y >= minY) dir else Offset(dir.x, minY)
    }

    fun hitZoneAt(lx: Float, ly: Float, u: Float): HitZone? {
        if (ly < -4f * u) return null

        val dx = abs(lx)
        val dy = ly

        if (dx <= 50f * u && dy in -4f * u..118f * u) return HitZone.BODY

        if (dx <= 14f * u && dy in 118f * u..200f * u) return HitZone.BODY

        return null
    }

    data class Shot(
        val start: Offset,
        val velocity: Offset,
        val gravity: Float,
        val pull: Offset,
        val power: Float
    )

    fun targetScale(
        width: Float,
        height: Float,
        density: Float
    ): Float {
        if (width <= 0f || height <= 0f || density <= 0f) return 0f

        return minOf(
            1.25f,
            width / (320f * density),
            height / (720f * density)
        )
    }

    fun positionAt(
        start: Offset,
        velocity: Offset,
        gravity: Float,
        time: Float
    ): Offset = Offset(
        start.x + velocity.x * time,
        start.y + velocity.y * time +
            0.5f * gravity * time * time
    )

    fun closestApproach(
        start: Offset,
        velocity: Offset,
        g: Float,
        target: Offset,
        targetVx: Float,
        radius: Float
    ): Float {
        val best = Float.MAX_VALUE
        var bestPos = target

        for (i in 1..216) {
            val t = i / 90f
            val p = positionAt(start, velocity, g, t)
            val dx = p.x - target.x - targetVx * t
            val dy = p.y - target.y
            val d = hypot(dx, dy)

            if (d < best) best = d
            bestPos = p

            if (dy >= 0f && velocity.y + g * t >= 0f &&
                dx * (velocity.x - targetVx) >= 0f) break
        }

        return best
    }

    fun assistLaunch(
        start: Offset,
        initialV: Offset,
        g: Float,
        target: Offset,
        targetVx: Float,
        radius: Float
    ): Offset {
        val best = closestApproach(start, initialV, g, target, targetVx, radius)
        val t = best / (1f / 90f)

        val p = positionAt(start, initialV, g, t)

        val dx = p.x - target.x - targetVx * t
        val dy = p.y - target.y
        val d = hypot(dx, dy)

        val factor = if (d < radius) (radius - d) / radius else 0f

        return Offset(
            initialV.x * (1f - factor * 0.65f),
            initialV.y * (1f - factor * 0.65f)
        )
    }

    fun prepare(
        bow: Offset,
        drag: Offset,
        density: Float,
        target: Offset,
        targetVx: Float,
        targetScale: Float
    ): Shot? {
        if (density <= 0f || bow == Offset.Zero) return null

        val length = drag.getDistance()

        if (!length.isFinite() ||
            length < MIN_PULL_DP * density
        ) return null

        val pull = upwardPull(aimPull(drag) / length)

        val power = (
            length / (MAX_PULL_DP * density)
        ).coerceIn(0f, 1f)

        val g = GRAVITY_DP * density
        val start = bow - pull * (20f * density / 2.75f)
        val initial = -pull * launchSpeed(power, g, bow.y)

        val velocity = if (
            target != Offset.Zero && targetScale > 0f
        ) {
            assistLaunch(
                start,
                initial,
                g,
                target + Offset(0f, -10f * density * targetScale),
                targetVx,
                110f * density
            )
        } else initial

        return Shot(start, velocity, g, pull, power)
    }

    private fun launchSpeed(
        power: Float,
        g: Float,
        bowY: Float
    ): Float = 380f * density + 180f * power - 0.8f * bowY
}