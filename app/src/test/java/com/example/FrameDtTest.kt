package com.example

import com.example.shared.FrameDt
import org.junit.Assert.assertEquals
import org.junit.Test

class FrameDtTest {
    @Test fun firstFrameReturnsFirstDtWithoutClamp() {
        val c = FrameDt(firstDt = 0.016f, minDt = 0.001f, maxDt = 0.05f)
        assertEquals(0.016f, c.next(5_000_000_000L), 1e-6f)
    }

    @Test fun nextFramesUseElapsedTime() {
        val c = FrameDt(minDt = 0.001f, maxDt = 0.05f)
        c.next(1_000_000_000L)
        assertEquals(0.02f, c.next(1_020_000_000L), 1e-6f)
    }

    @Test fun longPauseIsClampedToMax() {
        val c = FrameDt(maxDt = 0.05f)
        c.next(1_000_000_000L)
        assertEquals(0.05f, c.next(9_000_000_000L), 1e-6f)
    }

    @Test fun tinyStepIsRaisedToMin() {
        val c = FrameDt(minDt = 0.001f, maxDt = 0.05f)
        c.next(1_000_000_000L)
        assertEquals(0.001f, c.next(1_000_000_100L), 1e-6f)
    }

    @Test fun resetStartsOver() {
        val c = FrameDt(firstDt = 0f, maxDt = 0.05f)
        c.next(1_000_000_000L)
        c.reset()
        assertEquals(0f, c.next(2_000_000_000L), 0f)
    }
}
