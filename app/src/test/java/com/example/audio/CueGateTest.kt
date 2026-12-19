package com.example.audio

import org.junit.Assert.*
import org.junit.Test

class CueGateTest {
    @Test fun variantsShareAnIntervalAndBlockedEventsDoNotExtendIt() {
        val g = CueGate()
        assertTrue(g.accept("impact", 0, 150, 1f))
        assertFalse(g.accept("reward", 44, 500, 1f))
        assertTrue(g.accept("reward", 45, 500, 1f))
        assertFalse(g.accept("impact", 149, 150, 1f))
        assertTrue(g.accept("impact", 150, 150, 1f))
    }
    @Test fun muteAndResetDoNotBlockFirstNote() {
        val g = CueGate()
        for (level in listOf(0f, -1f, Float.NaN, Float.POSITIVE_INFINITY)) assertFalse(g.accept("a", 0, 500, level))
        assertTrue(g.accept("a", 0, 500, 1f))
        g.reset()
        assertTrue(g.accept("a", 1, 500, 1f))
    }
}
