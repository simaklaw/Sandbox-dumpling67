package com.example.physlab.core

import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Регрессии по «Кубикам-физике».
 *
 * Что проверяем:
 *  1. Нормаль контакта «шар — многогранник» была инвертирована: решатель
 *     применяет +c.n к телу a и -c.n к телу b, то есть ждёт нормаль от b к a.
 *     При неверном знаке шар не выталкивается из куба, а как бы притягивается —
 *     это и выглядело как «магнитизм».
 *  2. Звук столкновения считался по полной скорости тела (vel.len()), поэтому
 *     шар, который спокойно катится по полу, «стучал» на каждом кадре.
 *  3. newell() разворачивал нормаль грани, но не разворачивал порядок обхода
 *     вершин — а sphereHull() проверяет сторону грани через cross(n, edge).
 */
class CubesContactTest {

    private fun emptyWorld() = World().apply {
        gravity = 0f
        iterations = 8
        positionIterations = 3
    }

    @Test
    fun sphereIsPushedOutOfBoxFromBothSides() {
        for (side in floatArrayOf(-1f, 1f)) {
            val w = emptyWorld()
            w.add(
                ShapeKit.BOX, 1f, 0xFFFFFF, Materials.WOOD,
                0f, 5f, 0f, frozen = true
            )
            val ball = w.add(
                ShapeKit.SPHERE, 0.6f, 0xFFFFFF, Materials.WOOD,
                side * 0.76f, 5f, 0f, vx = -2f * side
            )

            repeat(20) { w.step(1f / 60f) }

            // Куб 1.0 даёт полугрань 0.5, шар 0.6 — радиус 0.3.
            // Касание на |x| = 0.8, значит шар обязан остаться снаружи.
            assertTrue(
                "side=$side x=${ball.pos.x}",
                ball.pos.x * side > 0.78f
            )
        }
    }

    @Test
    fun rollingSphereDoesNotEmitImpactSounds() {
        val w = World().apply { gravity = 9.8f }
        var impacts = 0
        w.onImpact = { _, _, _, _, _ -> impacts++ }

        w.add(
            ShapeKit.SPHERE, 0.6f, 0xFFFFFF, Materials.WOOD,
            0f, 0.31f, 0f, vx = 6f
        )

        repeat(24) { w.step(1f / 60f) }

        assertTrue("impacts=$impacts", impacts == 0)
    }

    @Test
    fun headOnSpheresStillProduceImpact() {
        val w = emptyWorld()
        var impacts = 0
        w.onImpact = { _, _, _, _, _ -> impacts++ }

        w.add(ShapeKit.SPHERE, 0.6f, 0xFFFFFF, Materials.WOOD, -0.7f, 5f, 0f, vx = 8f)
        w.add(ShapeKit.SPHERE, 0.6f, 0xFFFFFF, Materials.WOOD, 0.7f, 5f, 0f, vx = -8f)

        repeat(24) { w.step(1f / 60f) }

        assertTrue("impacts=$impacts", impacts > 0)
    }

    @Test
    fun hullFaceWindingAgreesWithNormals() {
        val types = intArrayOf(
            ShapeKit.BOX, ShapeKit.CYLINDER, ShapeKit.CONE,
            ShapeKit.PLANK, ShapeKit.PYRAMID
        )
        for (type in types) {
            val hull = ShapeKit.hullFor(type, 1f) ?: continue
            for (face in hull.faces) {
                val a = hull.v[face.idx[0]]
                val b = hull.v[face.idx[1]]
                val c = hull.v[face.idx[2]]
                val ux = b.x - a.x; val uy = b.y - a.y; val uz = b.z - a.z
                val vx = c.x - a.x; val vy = c.y - a.y; val vz = c.z - a.z
                val nx = uy * vz - uz * vy
                val ny = uz * vx - ux * vz
                val nz = ux * vy - uy * vx
                val dot = nx * face.n.x + ny * face.n.y + nz * face.n.z
                assertTrue("type=$type dot=$dot", dot > 0f)
            }
        }
    }
}
