package com.example.ui.screens

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ToySoundGateTest {
    @Test fun collisionsShareCooldownButDoNotMuteThrow() {
        val g = ToySoundGate()
        assertEquals(0f, g.volume(0, 0.01f, 0), 0f)
        assertTrue(g.volume(0, 1f, 1) > 0f)
        assertEquals(0f, g.volume(4, 1f, 140), 0f)
        assertTrue(g.volume(2, 1f, 140) > 0f)
        assertTrue(g.volume(4, 1f, 141) > 0f)
    }
    @Test fun noZapOrForcedMinimum() {
        val g = ToySoundGate()
        assertEquals(0f, g.volume(5, 1f, 0), 0f)
        assertEquals(0f, g.volume(1, 0f, 0), 0f)
        assertEquals(0.55f, g.volume(1, 2f, 0), 0f)
    }
}
