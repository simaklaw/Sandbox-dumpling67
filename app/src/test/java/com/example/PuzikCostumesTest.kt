package com.example

import com.example.shared.PuzikCostume
import com.example.shared.PuzikCostumes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PuzikCostumesTest {
    @Test fun freshPlayerHasOnlyScarf() {
        assertEquals(setOf(PuzikCostume.SCARF), PuzikCostumes.unlocked(0, 0, 0, 0))
    }

    @Test fun progressOpensCostumes() {
        val all = PuzikCostumes.unlocked(bestRun = 50, stickers = 3, plushes = 1, monsters = 2)
        assertEquals(PuzikCostume.values().toSet(), all)
        assertTrue(PuzikCostume.CROWN !in PuzikCostumes.unlocked(500, 2, 5, 5))
    }
}
