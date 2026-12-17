package com.example.ui.screens

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Regression tests for water collisions, level geometry and the child's progress feedback. */
class FireWorldTest {

    @Test
    fun waterHitAddsSplashParticlesAfterTheActiveDropIsRemoved() {
        val world = FireWorld()
        world.init(width = 400f, height = 800f, density = 1f)
        world.flames += Flame(cell = 0, hp = 0.055f)

        val window = world.winRect(0)
        world.drops += Drop(
            x = window[0] + window[2] * 0.5f,
            y = window[1] + window[3] * 0.5f,
            vx = 0f,
            vy = 0f,
            life = 1f
        )

        // This was the old crash path: adding particles to drops while iterating drops.
        world.step(0.016f)

        assertTrue(world.flames.isEmpty())
        assertEquals(1, world.out)
        assertEquals(15, world.drops.size) // 3 hit splashes + 12 extinguish particles
        assertTrue(world.drops.all { it.splash })
    }

    @Test
    fun houseAndEveryWindowStayInsidePortraitAndLandscapeCanvas() {
        val sizes = listOf(
            360f to 800f,
            432f to 960f,
            800f to 360f
        )

        sizes.forEach { (width, height) ->
            val world = FireWorld()
            world.init(width = width, height = height, density = 1f)

            assertTrue(world.houseX() >= 0f)
            assertTrue(world.houseTop() >= 0f)
            assertTrue(world.houseX() + world.houseW() <= width)
            assertTrue(world.houseTop() + world.houseH() <= height)

            repeat(12) { cell ->
                val window = world.winRect(cell)
                assertTrue(window[0] >= world.houseX())
                assertTrue(window[1] >= world.houseTop())
                assertTrue(window[0] + window[2] <= world.houseX() + world.houseW())
                assertTrue(window[1] + window[3] <= world.houseTop() + world.houseH())
            }
        }
    }

    @Test
    fun allEightProgressMarksRemainVisibleDuringCelebrationThenReset() {
        val world = FireWorld()
        world.init(width = 400f, height = 800f, density = 1f)
        world.out = 7
        world.flames += Flame(cell = 0, hp = 0.055f)

        val window = world.winRect(0)
        world.drops += Drop(
            x = window[0] + window[2] * 0.5f,
            y = window[1] + window[3] * 0.5f,
            vx = 0f,
            vy = 0f,
            life = 1f
        )

        world.step(0.016f)
        assertEquals(8, world.out)
        assertTrue(world.joy > 0f)

        world.step(2f)
        assertEquals(0, world.out)
        assertEquals(0f, world.joy, 0f)
    }

    @Test
    fun extinguishingFlameStartsARescueAndAnimationExpires() {
        val world = FireWorld()
        world.init(width = 400f, height = 800f, density = 1f)
        world.flames += Flame(cell = 4, hp = 0.055f)

        val window = world.winRect(4)
        world.drops += Drop(
            x = window[0] + window[2] * 0.5f,
            y = window[1] + window[3] * 0.5f,
            vx = 0f,
            vy = 0f,
            life = 1f
        )

        world.step(0.016f)
        assertEquals(1, world.rescues.size)
        assertEquals(4, world.rescues.single().cell)

        world.step(1.21f)
        assertTrue(world.rescues.isEmpty())
    }

    @Test
    fun smokeParticlesAreBoundedAndExpire() {
        val world = FireWorld()
        world.init(width = 400f, height = 800f, density = 1f)
        world.flames += Flame(cell = 2)

        repeat(30) { world.step(0.05f) }
        assertTrue(world.smoke.size <= 64)
        world.flames.clear()
        world.nextFire = 100f
        world.step(2f)
        assertTrue(world.smoke.isEmpty())
    }

}
