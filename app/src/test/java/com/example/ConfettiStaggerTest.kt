package com.example

import com.example.shared.ConfettiSystem
import com.example.shared.FeedbackTier
import com.example.shared.StaggerFrom
import com.example.shared.staggerDelays
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class ConfettiStaggerTest {
    @Test
    fun staggerFirstLastCenter() {
        assertEquals(listOf(0L, 60L, 120L), staggerDelays(3, 60))
        assertEquals(listOf(120L, 60L, 0L), staggerDelays(3, 60, StaggerFrom.LAST))
        assertEquals(listOf(60L, 0L, 60L), staggerDelays(3, 60, StaggerFrom.CENTER))
        assertTrue(staggerDelays(0, 60).isEmpty())
    }

    @Test
    fun confettiDiesOutAndIsCapped() {
        val c = ConfettiSystem(Random(1))
        assertFalse(c.alive())
        repeat(20) { c.cannons(1000f, 2000f, 70) }
        assertTrue(c.particles.size <= ConfettiSystem.MAX_PARTICLES)
        repeat(400) { c.step(0.05f) }
        assertFalse(c.alive())
    }

    @Test
    fun celebrateGrowsWithTier() {
        val sizes = FeedbackTier.values().map { t ->
            ConfettiSystem(Random(2)).also { it.celebrate(t, 1000f, 2000f) }.particles.size
        }
        assertTrue(sizes[0] < sizes[1] && sizes[1] < sizes[2])
    }
}

class AttentionFrameTest {
    @Test
    fun restsAfterMotionAndCalmIsSmaller() {
        for (k in com.example.shared.Attention.values()) {
            val rest = com.example.shared.attentionFrame(k, 0.8f)
            assertEquals(1f, rest.scale, 0f); assertEquals(0f, rest.rotation, 0f); assertEquals(0f, rest.translateY, 0f)
            var loud = 0f; var calm = 0f
            for (i in 0..44) {
                val p = i / 100f
                val a = com.example.shared.attentionFrame(k, p); val c = com.example.shared.attentionFrame(k, p, com.example.shared.CALM_FACTOR)
                loud = maxOf(loud, kotlin.math.abs(a.scale - 1f) + kotlin.math.abs(a.rotation) + kotlin.math.abs(a.translateY))
                calm = maxOf(calm, kotlin.math.abs(c.scale - 1f) + kotlin.math.abs(c.rotation) + kotlin.math.abs(c.translateY))
            }
            assertTrue("$k", loud > 0f && calm < loud)
        }
    }
}
