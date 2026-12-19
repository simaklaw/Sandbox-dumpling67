package com.example.ui.screens

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FireSteamTest {
    private fun scene() = FireWorld().apply {
        init(1080f, 1920f, 3f)
        nextFire = 60f
    }

    @Test
    fun jetCreatesOneSteamBurstOnlyAtTheRescuedWindow() {
        val world = scene()
        val sounds = mutableListOf<String>()
        world.sound = { name, _ -> sounds.add(name) }
        world.flames.add(Flame(2))
        world.flames.add(Flame(1))
        val (x, y, width, height) = world.winRect(2)
        world.aimX = x + width / 2f
        world.aimY = y + height / 2f
        world.aiming = true
        for (frame in 1..120) {
            world.step(1f / 60f)
            if (world.out > 0) break
        }
        assertEquals(1, world.out)
        assertEquals(1, world.flames.single().cell)
        assertEquals(1f, world.flames.single().hp, 0f)
        assertEquals(2, world.rescues.single().cell)
        assertEquals(6, world.steam.size)
        val initialY = world.steam.map { it.y }
        for (puff in world.steam) {
            assertEquals(2, puff.cell)
            assertTrue(puff.x in x..(x + width))
            assertTrue(puff.y in y..(y + height))
        }
        repeat(5) { world.step(0.04f) }
        assertEquals(initialY.size, world.steam.size)
        world.steam.forEachIndexed { index, puff ->
            assertTrue(puff.y < initialY[index])
            assertTrue(puff.life < puff.maxLife)
        }
        assertFalse(world.smoke.any { it.cell == 2 })
        repeat(30) { world.step(0.04f) }
        assertTrue(world.steam.isEmpty())
        assertTrue(world.rescues.isEmpty())
        assertEquals(1, sounds.count { it == "fire_out" })
    }

    @Test
    fun resizeClearsParticlesButKeepsRescueAndScore() {
        val world = scene()
        world.flames.add(Flame(4, hp = 0f))
        world.step(0.016f)
        assertTrue(world.steam.isNotEmpty())
        world.init(1920f, 1080f, 3f)
        assertTrue(world.steam.isEmpty())
        assertTrue(world.drops.isEmpty())
        assertEquals(4, world.rescues.single().cell)
        assertEquals(1, world.out)
    }
}
