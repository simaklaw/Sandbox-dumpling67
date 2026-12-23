package com.example.screens.Archery

import androidx.compose.ui.geometry.Offset
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ArcheryTapTest {
    private val g = GRAVITY_DP * 2.75f

    @Test
    fun everyTapTargetIsOnTheScarecrow() {
        for (p in TAP_TARGETS) assertNotNull("$p", hitZoneAt(p.x, p.y, 1f))
    }

    @Test
    fun tapTargetsCoverHeadArmsAndBody() {
        val zones = TAP_TARGETS.map { hitZoneAt(it.x, it.y, 1f) }.toSet()
        assertTrue(zones.size == HitZone.values().size)
    }

    @Test
    fun nextTapTargetIsSomewhereElse() {
        var last = -1
        for (i in 0 until 40) {
            val next = pickTapTarget(last, (i * 0.37f) % 1f)
            assertNotEquals(last, next)
            last = next
        }
    }

    @Test
    fun arrowReachesTargetInTime() {
        val start = Offset(500f, 1300f)
        val target = Offset(300f, 600f)
        val v = velocityToReach(start, target, 0.6f, g)
        val x = start.x + v.x * 0.6f
        val y = start.y + v.y * 0.6f + 0.5f * g * 0.36f
        assertTrue((Offset(x, y) - target).getDistance() < 0.5f)
    }

    @Test
    fun depthChoosesHigherPointForStrongerPull() {
        val center = Offset(500f, 600f)
        val start = Offset(500f, 1500f)
        val v = velocityToReach(start, Offset(500f, 300f), 0.7f, g)
        val low = planStickTime(start, v, g, center, 0f, 2.75f, 0.05f)!!
        val high = planStickTime(start, v, g, center, 0f, 2.75f, 0.95f)!!
        assertTrue(high > low)
        assertNull(planStickTime(start, Offset(3000f, -100f), g, center, 0f, 2.75f, 0.5f))
    }
}
