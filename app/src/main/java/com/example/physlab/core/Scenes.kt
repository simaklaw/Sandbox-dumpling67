package com.example.physlab.core

import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

object Scenes {
    val PAL = intArrayOf(0x22D3EE, 0xFF3DCF, 0xFFB020, 0xA3E635, 0x7C5CFF, 0xFF6A5C)
    val NAMES = arrayOf("Башня", "Пирамида", "Домино", "Колыбель", "Невесомость", "Ассорти", "Боулинг")
    val KEYS = arrayOf("tower", "pyramid", "domino", "cradle", "zero", "mix", "bowling")

    fun build(w: World, key: String) {
        w.reset()
        when (key) {
            "tower" -> { tower(w, 9, 0f, 0f); w.gravity = 9.8f }
            "pyramid" -> { pyramid(w); w.gravity = 9.8f }
            "domino" -> { domino(w); w.gravity = 9.8f }
            "cradle" -> { cradle(w); w.gravity = 9.8f }
            "zero" -> { zero(w); w.gravity = 0f }
            "bowling" -> { bowling(w); w.gravity = 9.8f }
            else -> { mix(w); w.gravity = 9.8f }
        }
        w.refreshMaterials()
    }

    private fun tower(w: World, levels: Int, cx: Float, cz: Float) {
        val s = 0.8f
        for (l in 0 until levels) for (i in 0..2) {
            val off = (i - 1) * 0.76f
            val y = 0.18f + l * 0.372f
            val q = Quat()
            if (l % 2 == 1) q.axisAngle(0f, 1f, 0f, (Math.PI / 2).toFloat())
            w.add(ShapeKit.PLANK, s, PAL[(l + i) % 6], Materials.WOOD,
                if (l % 2 == 1) cx + off else cx, y, if (l % 2 == 1) cz else cz + off, q = q)
        }
    }

    private fun pyramid(w: World) {
        val s = 0.95f; var ci = 0
        for (row in 0..4) {
            val n = 5 - row
            for (i in 0 until n)
                w.add(ShapeKit.BOX, s, PAL[ci++ % 6], Materials.WOOD,
                    -2.4f + row * s * 0.5f + i * (s + 0.02f), s / 2 + row * (s + 0.02f) + 0.02f, -1.4f)
        }
        w.add(ShapeKit.SPHERE, 1.3f, 0xFF3DCF, Materials.METAL, -2.4f, 8f, 7f, vz = -11f)
    }

    private fun domino(w: World) {
        val s = 0.55f
        for (i in 0 until 18) {
            val t = i / 17f
            val x = -7f + i * 0.82f
            val z = sin(t * Math.PI.toFloat() * 1.6f) * 3.2f
            val yaw = Quat().axisAngle(0f, 1f, 0f, cos(t * Math.PI.toFloat() * 1.6f) * 0.5f)
            val tilt = Quat().axisAngle(0f, 0f, 1f, (Math.PI / 2).toFloat())
            val q = Quat(); yaw.mul(tilt, q)
            w.add(ShapeKit.PLANK, s, PAL[i % 6], Materials.WOOD, x, 0.67f, z, q = q)
        }
        w.add(ShapeKit.SPHERE, 0.9f, 0x22D3EE, Materials.METAL, -9.5f, 1.3f, 0f, vx = 12f)
    }

    private fun cradle(w: World) {
        val s = 0.9f; val len = 4.2f; val ay = 6.8f; val n = 5
        for (i in 0 until n) {
            val ax = (i - (n - 1) / 2f) * (s + 0.01f)
            val anchors = ArrayList<Body>(2)
            for (zz in floatArrayOf(-1f, 1f))
                anchors.add(w.add(ShapeKit.BOX, 0.3f, 0x93A0C9, Materials.METAL, ax, ay, zz, frozen = true))
            val th = if (i == 0) 0.72f else 0f
            val ball = w.add(ShapeKit.SPHERE, s, PAL[i % 6], Materials.METAL,
                ax - len * sin(th), ay - len * cos(th), 0f)
            for (a in anchors) w.links.add(Link(a, ball, 0, sqrt(len * len + 1f)))
        }
    }

    /** Десять кеглей треугольником и тяжёлый шар, который катится на них сразу. */
    private fun bowling(w: World) {
        val sc = 0.8f
        var ci = 0
        for (row in 0..3) for (i in 0..row) {
            w.add(ShapeKit.CYLINDER, sc, PAL[ci++ % 6], Materials.WOOD,
                (i - row / 2f) * 1.0f, 0.56f * sc, -5f - row * 0.95f)
        }
        w.add(ShapeKit.SPHERE, 1.3f, 0xFF3DCF, Materials.METAL, 0f, 0.7f, 7f, vz = -13f)
    }

    private fun zero(w: World) {
        for (i in 0 until 14) {
            val a = i * 2.399f
            val r = 2f + (i % 5) * 1.8f
            w.add(ShapeKit.SPHERE, 0.7f + (i % 4) * 0.15f, PAL[i % 6], Materials.RUBBER,
                cos(a) * r, 2.5f + (i % 6) * 1.4f, sin(a) * r,
                vx = cos(a * 1.7f) * 7f, vy = sin(a * 2.1f) * 4f, vz = sin(a * 1.3f) * 7f)
        }
    }

    private fun mix(w: World) {
        tower(w, 6, -4.2f, -1.6f)
        var ci = 0
        for (row in 0..2) {
            val n = 3 - row
            for (i in 0 until n)
                w.add(ShapeKit.BOX, 0.9f, PAL[ci++ % 6], Materials.WOOD,
                    3.2f + row * 0.46f + i * 0.92f, 0.45f + row * 0.92f + 0.02f, -2.4f)
        }
        w.add(ShapeKit.CYLINDER, 1f, 0xFFB020, Materials.METAL, 4.7f, 0.56f, 1.6f)
        w.add(ShapeKit.CONE, 1.1f, 0xA3E635, Materials.RUBBER, 2.3f, 0.6f, 2.7f)
        w.add(ShapeKit.PYRAMID, 1.1f, 0xFF6A5C, Materials.WOOD, 0.2f, 0.6f, 4.4f)
        w.add(ShapeKit.SPHERE, 1.15f, 0x22D3EE, Materials.RUBBER, 1.6f, 6.4f, 3.2f, vy = -1f)
        w.add(ShapeKit.SPHERE, 0.9f, 0xFF3DCF, Materials.ICE, -1.4f, 8f, 4.6f)
        val a = w.add(ShapeKit.SPHERE, 0.8f, 0x7C5CFF, Materials.RUBBER, 6.4f, 1.4f, 4.6f)
        val b = w.add(ShapeKit.SPHERE, 0.8f, 0x22D3EE, Materials.RUBBER, 8.4f, 3.6f, 4.6f)
        w.links.add(Link(a, b, 1, 2.4f))
    }
}
