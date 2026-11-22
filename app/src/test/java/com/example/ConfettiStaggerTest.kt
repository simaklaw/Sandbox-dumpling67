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
