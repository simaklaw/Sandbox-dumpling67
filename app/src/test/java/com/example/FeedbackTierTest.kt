package com.example

import com.example.shared.FeedbackTier
import com.example.shared.HAPTIC_GAP_MS
import com.example.shared.HapticKind
import com.example.shared.HapticThrottle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FeedbackTierTest {
    @Test
    fun tiersGrowInVolumeAndParticles() {
        val t = FeedbackTier.values()
        for (i in 1 until t.size) {
            assertTrue(t[i].soundVolume > t[i - 1].soundVolume)
            assertTrue(t[i].particles > t[i - 1].particles)
        }
        assertEquals(1.0f, FeedbackTier.BIG.soundVolume, 0f)
        assertEquals(HapticKind.TICK, FeedbackTier.SMALL.haptic)
    }

    @Test
    fun throttleSkipsRepeatedHaptics() {
        val th = HapticThrottle()
        assertTrue(th.allow(1000))
        assertFalse(th.allow(1000 + HAPTIC_GAP_MS - 1))
        assertTrue(th.allow(1000 + HAPTIC_GAP_MS))
    }
}
