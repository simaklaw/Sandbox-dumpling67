package com.example.physlab

import com.example.physlab.core.Materials
import com.example.physlab.core.Scenes
import com.example.physlab.core.ShapeKit
import com.example.physlab.core.World
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PhysicsTest {

    private fun run(w: World, seconds: Float) {
        val steps = (seconds * 60).toInt()
        repeat(steps) { w.step(1f / 60f) }
    }

    @Test fun boxRestsOnGround() {
        val w = World()
        val b = w.add(ShapeKit.BOX, 1f, 0x22D3EE, Materials.WOOD, 0f, 3f, 0f)
        run(w, 4f)
        assertTrue("куб должен лечь на пол: y=${b.pos.y}", b.pos.y in 0.42f..0.60f)
        assertTrue("куб должен уснуть", b.sleeping)
    }

    @Test fun stackDoesNotCollapse() {
        val w = World()
        val boxes = (0 until 5).map {
            w.add(ShapeKit.BOX, 1f, 0x22D3EE, Materials.WOOD, 0f, 0.5f + it * 1.02f, 0f)
        }
        run(w, 6f)
        for (b in boxes) assertTrue("NaN в позиции", b.pos.y.isFinite())
        assertTrue("верхний куб не должен провалиться: y=${boxes.last().pos.y}", boxes.last().pos.y > 3.5f)
    }

    @Test fun fastSphereDoesNotTunnel() {
        val w = World()
        val b = w.add(ShapeKit.SPHERE, 1f, 0x22D3EE, Materials.RUBBER, 0f, 9f, 0f, vy = -55f)
        run(w, 2.5f)
        assertTrue("сфера не должна уйти сквозь пол: y=${b.pos.y}", b.pos.y > 0f)
    }

    @Test fun rubberBounces() {
        val w = World()
        val b = w.add(ShapeKit.SPHERE, 1f, 0x22D3EE, Materials.RUBBER, 0f, 6f, 0f)
        var maxYAfterHit = 0f
        var hit = false
        repeat(240) {
            w.step(1f / 60f)
            if (b.pos.y < 0.6f) hit = true
            if (hit) maxYAfterHit = maxOf(maxYAfterHit, b.pos.y)
        }
        assertTrue("резина должна отскочить, maxY=$maxYAfterHit", maxYAfterHit > 0.9f)
    }

    @Test fun raycastHitsBody() {
        val w = World()
        w.add(ShapeKit.SPHERE, 1f, 0x22D3EE, Materials.NORMAL, 0f, 2f, 0f)
        val hit = w.raycast(0f, 2f, -6f, 0f, 0f, 1f)
        assertNotNull(hit)
        assertEquals(-0.5f, hit!!.second.z, 0.05f)
    }

    @Test fun flatModeKeepsPlane() {
        val w = World()
        w.setFlat(true)
        val b = w.add(ShapeKit.BOX, 1f, 0x22D3EE, Materials.WOOD, 2f, 5f, 3f, vz = 8f)
        run(w, 2f)
        assertEquals(0f, b.pos.z, 1e-4f)
        assertEquals(0f, b.vel.z, 1e-4f)
        assertEquals(0f, b.ang.x, 1e-4f)
        assertEquals(0f, b.ang.y, 1e-4f)
    }

    @Test fun evictFiresCallback() {
        val w = World()
        var evicted = 0
        w.onEvict = { evicted++ }
        repeat(World.MAX_BODIES + 5) { i ->
            w.add(ShapeKit.SPHERE, 0.5f, 0x22D3EE, Materials.NORMAL,
                (i % 10) * 0.6f - 3f, 3f + i * 0.05f, 0f)
        }
        assertEquals(5, evicted)
        assertEquals(World.MAX_BODIES, w.bodies.size)
    }

    @Test fun allScenesAreStable() {
        for (key in Scenes.KEYS) {
            val w = World()
            Scenes.build(w, key)
            assertTrue("сцена $key пуста", w.bodies.isNotEmpty())
            run(w, 2f)
            for (b in w.bodies) {
                assertTrue("NaN в сцене $key", b.pos.x.isFinite() && b.pos.y.isFinite() && b.pos.z.isFinite())
                assertTrue("тело провалилось в сцене $key: y=${b.pos.y}", b.pos.y > -5f)
            }
        }
    }

    @Test fun removeKeepsWorldConsistent() {
        val w = World()
        val a = w.add(ShapeKit.BOX, 1f, 0x22D3EE, Materials.WOOD, 0f, 0.5f, 0f)
        w.add(ShapeKit.BOX, 1f, 0xFF3DCF, Materials.WOOD, 0f, 1.6f, 0f)
        run(w, 1f)
        w.remove(a)
        run(w, 2f)
        assertEquals(1, w.bodies.size)
        assertTrue(w.bodies[0].pos.y.isFinite())
    }

    @Test fun bowlingBallKnocksPins() {
        val w = World(); Scenes.build(w, "bowling")
        val start = w.bodies.map { floatArrayOf(it.pos.x, it.pos.z) }
        run(w, 6f)
        var knocked = 0
        for (i in 0 until 10) {
            val b = w.bodies[i]
            if (Math.hypot((b.pos.x - start[i][0]).toDouble(), (b.pos.z - start[i][1]).toDouble()) > 0.3) knocked++
        }
        assertTrue("шар должен сбить кегли: $knocked", knocked >= 6)
    }

    @Test fun towerStaysStanding() {
        val w = World(); Scenes.build(w, "tower")
        run(w, 6f)
        for (b in w.bodies) assertTrue("NaN в позиции", b.pos.y.isFinite())
        assertTrue("башня должна остаться стоять: top=${w.bodies.maxOf { it.pos.y }}", w.bodies.maxOf { it.pos.y } > 2f)
    }

    @Test fun everySceneRunsWithoutNaN() {
        for (k in Scenes.KEYS) {
            val w = World(); Scenes.build(w, k)
            run(w, 4f)
            assertTrue("NaN в сцене $k", w.bodies.all { it.pos.y.isFinite() && it.pos.x.isFinite() && it.pos.z.isFinite() })
        }
    }
}
