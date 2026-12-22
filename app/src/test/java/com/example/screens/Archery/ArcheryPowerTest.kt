package com.example.screens.Archery

import androidx.compose.ui.geometry.Offset
import org.junit.Assert.assertTrue
import org.junit.Test

class ArcheryPowerTest {
    private val g = GRAVITY_DP * 2.75f
    private val reach = 1000f

    @Test
    fun speedGrowsWithPower() {
        assertTrue(launchSpeed(0.3f, g, reach) < launchSpeed(0.6f, g, reach))
        assertTrue(launchSpeed(0.6f, g, reach) < launchSpeed(1f, g, reach))
        assertTrue(launchSpeed(1f, g, reach) / launchSpeed(0.2f, g, reach) > 1.3f)
    }

    @Test
    fun differentPullsApexDiffers() {
        fun apex(p: Float): Float {
            val v = launchSpeed(p, g, reach)
            return v * v / (2f * g)
        }
        assertTrue(apex(1f) - apex(0.4f) > 150f)
    }

    @Test
    fun assistDoesNotSnapFarShots() {
        val start = Offset(500f, 1000f)
        val v = Offset(0f, -launchSpeed(1f, g, reach))
        val out = assistLaunch(start, v, g, Offset(500f, 350f), 0f, 60f * 2.75f)
        assertTrue((out - v).getDistance() < 0.1f * v.getDistance())
    }
}

class ArcheryAimTest {
    @Test
    fun smallSideDragTurnsArrowNoticeably() {
        val straight = aimDirection(Offset(0f, 100f), 100f)
        val slight = aimDirection(Offset(15f, 99f), 100.1f)
        val angle = Math.toDegrees(Math.atan2(slight.x.toDouble(), slight.y.toDouble()))
        assertTrue(angle > 15.0)
        assertTrue(straight.x == 0f)
    }
}
