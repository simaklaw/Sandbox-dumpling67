package com.example.ui.screens

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FireJetTest {
    private fun FireWorld.aimAt(cell: Int) {
        val r = winRect(cell)
        aimX = r[0] + r[2] * 0.5f
        aimY = r[1] + r[3] * 0.5f
        aiming = true
    }

    @Test
    fun streamStaysOnNozzleAndReachesAllWindowsDuringCelebration() {
        for ((width, height) in listOf(360f to 800f, 800f to 360f, 600f to 600f)) {
            for (density in listOf(1f, 2.75f)) {
                val world = FireWorld()
                world.init(width * density, height * density, density)
                world.nextFire = 100f
                world.joy = 1.8f
                val restingY = world.handY()
                repeat(12) { cell ->
                    world.aimAt(cell)
                    world.step(0.025f)
                    val jet = requireNotNull(world.jet)
                    assertTrue(world.handY() < restingY)
                    assertEquals(world.muzzleX(), jet.x, 0.001f)
                    assertEquals(world.muzzleY(), jet.y, 0.001f)
                    assertEquals(0f, jet.vx * world.dirY - jet.vy * world.dirX, 0.002f)
                    assertEquals(world.aimX, jet.xAt(jet.flight), 0.002f)
                    assertEquals(world.aimY, jet.yAt(jet.flight), 0.002f)
                }
            }
        }
    }

    @Test
    fun simulatedWaterFollowsPreviewAtDifferentFrameRates() {
        val world = FireWorld()
        world.init(1080f, 1920f, 3f)
        world.aimAt(2)
        world.step(0f)
        val jet = requireNotNull(world.jet)
        for (fps in listOf(20, 30, 60, 120)) {
            val drop = jet.drop()
            val dt = 1f / fps
            var elapsed = 0f
            while (elapsed < jet.flight) {
                drop.advance(dt, jet.gravity)
                elapsed = minOf(elapsed + dt, jet.flight)
                assertEquals(jet.xAt(elapsed), drop.x, 0.015f)
                assertEquals(jet.yAt(elapsed), drop.y, 0.015f)
            }
            assertEquals(0f, drop.life, 0.0001f)
        }
    }

    @Test
    fun nearerWindowCannotInterceptWaterAimedAtAnotherWindow() {
        val world = FireWorld()
        world.init(800f, 360f, 1f)
        world.nextFire = 100f
        world.flames.add(Flame(10))
        world.flames.add(Flame(11))
        world.aimAt(11)
        repeat(32) { world.step(0.05f) }
        assertEquals(1, world.out)
        assertEquals(10, world.flames.single().cell)
        assertEquals(1f, world.flames.single().hp, 0f)
        assertEquals(11, world.rescues.single().cell)
    }

    @Test
    fun releasingStopsEmissionAndResizingClearsOldParticlesWithoutLosingProgress() {
        val world = FireWorld()
        world.init(360f, 800f, 1f)
        world.nextFire = 100f
        world.out = 3
        world.aimAt(1)
        world.step(0.05f)
        assertTrue(world.drops.isNotEmpty())
        world.cancelAim()
        assertFalse(world.aiming)
        assertNull(world.jet)
        world.step(0.7f)
        assertTrue(world.drops.isEmpty())
        world.aimAt(1)
        world.step(0.05f)
        world.init(800f, 360f, 1f)
        assertTrue(world.drops.isEmpty())
        assertNull(world.jet)
        assertEquals(3, world.out)
    }

    @Test
    fun truckAndForwardNozzleStayClearOfWindows() {
        for ((w, h) in listOf(320f to 480f, 360f to 800f, 800f to 360f, 600f to 600f)) {
            val world = FireWorld()
            world.init(w, h, 1f)
            assertTrue(world.truckX() + world.truckWidth() < world.houseX())
            assertTrue(world.truckBase() < h)
            assertTrue(world.handX() + world.zelikSize() * 0.17f < world.winRect(0)[0])
        }
    }
}
