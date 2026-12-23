package com.example.screens.Archery

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color

enum class HitZone {
    HEAD,
    BODY,
    LEFT_ARM,
    RIGHT_ARM
}

/**
 * Arrow currently in flight along a parabolic trajectory.
 */
data class FlyingArrow(
    val id: Long,
    var position: Offset,
    var velocity: Offset,
    var angleDeg: Float,
    var ageSec: Float = 0f,
    /** След за стрелой: последние позиции (новые в конце). */
    val trail: ArrayDeque<Offset> = ArrayDeque(),
    /** С какой секунды полёта стрела может воткнуться (null — при первом касании). */
    val stickAtSec: Float? = null
)

/**
 * Arrow stuck into the scarecrow or in the ground/fence.
 * Local position is relative to the scarecrow center so it wobbles with it!
 */
data class StuckArrow(
    val id: Long,
    var localOffset: Offset,
    val angleDeg: Float,
    val hitZone: HitZone?,
    val timestamp: Long = System.currentTimeMillis(),
    var alpha: Float = 1.0f,
    var blowAwayVx: Float = 0f,
    var blowAwayVy: Float = 0f,
    var isBlowingAway: Boolean = false
)

/**
 * Soft plasticine particle for impact celebrations.
 */
data class ArcheryParticle(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    val color: Color,
    var radius: Float,
    var alpha: Float = 1.0f,
    var lifeSec: Float = 0.5f,
    var ageSec: Float = 0f,
    /** Кольцо-«ударная волна»: radius растёт, alpha гаснет. */
    val ring: Boolean = false
)
