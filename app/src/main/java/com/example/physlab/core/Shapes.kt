package com.example.physlab.core

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

class Face(val idx: IntArray, val n: V3)

class Hull(val v: Array<V3>, val faces: Array<Face>, val edgeDirs: Array<V3>, val radius: Float, val half: V3)

object ShapeKit {
    const val SPHERE = 0; const val BOX = 1; const val CYLINDER = 2
    const val CONE = 3; const val PLANK = 4; const val PYRAMID = 5
    const val COUNT = 6

    val NAMES = arrayOf("Сфера", "Куб", "Цилиндр", "Конус", "Балка", "Пирамида")
    val MESH = intArrayOf(0, 1, 2, 3, 1, 4)
    val VOL = floatArrayOf(0.52f, 1f, 0.61f, 0.30f, 0.38f, 0.34f)

    fun scale(type: Int, s: Float, out: V3): V3 =
        if (type == PLANK) out.set(2.4f * s, 0.36f * s, 0.9f * s) else out.set(s, s, s)

    fun boundRadius(type: Int, s: Float): Float = when (type) {
        SPHERE -> 0.5f * s
        BOX -> 0.87f * s
        CYLINDER -> 0.70f * s
        CONE -> 0.76f * s
        PLANK -> 1.30f * s
        else -> 0.80f * s
    }

    private fun newell(vs: Array<V3>, idx: IntArray, out: V3) {
        out.zero()
        for (i in idx.indices) {
            val a = vs[idx[i]]; val b = vs[idx[(i + 1) % idx.size]]
            out.x += (a.y - b.y) * (a.z + b.z)
            out.y += (a.z - b.z) * (a.x + b.x)
            out.z += (a.x - b.x) * (a.y + b.y)
        }
        out.norm()
        var cx = 0f; var cy = 0f; var cz = 0f
        for (i in idx) { cx += vs[i].x; cy += vs[i].y; cz += vs[i].z }
        val k = 1f / idx.size
        if (out.x * cx * k + out.y * cy * k + out.z * cz * k < 0f) {
            // Нормаль разворачиваем вместе с порядком обхода:
            // sphereHull() проверяет сторону грани через cross(n, edge),
            // поэтому направление обхода и нормаль обязаны быть согласованы.
            out.neg()
            idx.reverse()
        }
    }

    private fun build(vs: Array<V3>, faceIdx: Array<IntArray>): Hull {
        val faces = Array(faceIdx.size) { i ->
            val n = V3(); newell(vs, faceIdx[i], n); Face(faceIdx[i], n)
        }
        val dirs = ArrayList<V3>(24)
        for (f in faceIdx) for (i in f.indices) {
            val a = vs[f[i]]; val b = vs[f[(i + 1) % f.size]]
            val d = V3(b.x - a.x, b.y - a.y, b.z - a.z)
            if (d.len2() < 1e-8f) continue
            d.norm()
            var dup = false
            for (s in dirs) if (abs(s.dot(d)) > 0.999f) { dup = true; break }
            if (!dup) dirs.add(d)
        }
        var mx = 0f; var my = 0f; var mz = 0f; var r = 0f
        for (v in vs) {
            mx = maxOf(mx, abs(v.x)); my = maxOf(my, abs(v.y)); mz = maxOf(mz, abs(v.z))
            r = maxOf(r, v.len())
        }
        return Hull(vs, faces, dirs.toTypedArray(), r, V3(mx, my, mz))
    }

    fun box(hx: Float, hy: Float, hz: Float): Hull {
        val v = arrayOf(
            V3(-hx, -hy, -hz), V3(hx, -hy, -hz), V3(hx, hy, -hz), V3(-hx, hy, -hz),
            V3(-hx, -hy, hz), V3(hx, -hy, hz), V3(hx, hy, hz), V3(-hx, hy, hz)
        )
        return build(v, arrayOf(
            intArrayOf(4, 5, 6, 7), intArrayOf(1, 0, 3, 2),
            intArrayOf(5, 1, 2, 6), intArrayOf(0, 4, 7, 3),
            intArrayOf(3, 7, 6, 2), intArrayOf(0, 1, 5, 4)
        ))
    }

    fun prism(rTop: Float, rBot: Float, h: Float, n: Int): Hull {
        val hh = h * 0.5f
        val vs = ArrayList<V3>(n * 2 + 1)
        for (i in 0 until n) {
            val a = i * 2f * Math.PI.toFloat() / n
            vs.add(V3(cos(a) * rBot, -hh, sin(a) * rBot))
        }
        val apex = rTop < 1e-4f
        if (apex) vs.add(V3(0f, hh, 0f))
        else for (i in 0 until n) {
            val a = i * 2f * Math.PI.toFloat() / n
            vs.add(V3(cos(a) * rTop, hh, sin(a) * rTop))
        }
        val faces = ArrayList<IntArray>(n + 2)
        faces.add(IntArray(n) { it })
        if (!apex) faces.add(IntArray(n) { n + (n - 1 - it) })
        for (i in 0 until n) {
            val j = (i + 1) % n
            faces.add(if (apex) intArrayOf(i, j, n) else intArrayOf(i, j, n + j, n + i))
        }
        return build(vs.toTypedArray(), faces.toTypedArray())
    }

    fun pyramid(hb: Float, h: Float): Hull {
        val hh = h * 0.5f
        val v = arrayOf(
            V3(-hb, -hh, -hb), V3(hb, -hh, -hb), V3(hb, -hh, hb), V3(-hb, -hh, hb), V3(0f, hh, 0f)
        )
        return build(v, arrayOf(
            intArrayOf(0, 1, 2, 3), intArrayOf(0, 1, 4), intArrayOf(1, 2, 4),
            intArrayOf(2, 3, 4), intArrayOf(3, 0, 4)
        ))
    }

    fun hullFor(type: Int, s: Float): Hull? = when (type) {
        SPHERE -> null
        BOX -> box(0.5f * s, 0.5f * s, 0.5f * s)
        CYLINDER -> prism(0.42f * s, 0.42f * s, 1.1f * s, 12)
        CONE -> prism(0f, 0.5f * s, 1.1f * s, 12)
        PLANK -> box(1.2f * s, 0.18f * s, 0.45f * s)
        else -> pyramid(0.5f * s, 1.0f * s)
    }
}

object Materials {
    const val NORMAL = 0; const val RUBBER = 1; const val WOOD = 2; const val METAL = 3; const val ICE = 4
    val NAMES = arrayOf("Обычный", "Резина", "Дерево", "Металл", "Лёд")
    val FRICTION = floatArrayOf(-1f, 0.85f, 0.55f, 0.28f, 0.03f)
    val REST = floatArrayOf(-1f, 0.90f, 0.28f, 0.62f, 0.18f)
    val DENSITY = floatArrayOf(1f, 1.1f, 0.7f, 3f, 0.9f)
    val ROUGH = floatArrayOf(0.32f, 0.72f, 0.62f, 0.18f, 0.08f)
    val METALNESS = floatArrayOf(0.12f, 0.0f, 0.0f, 0.85f, 0.25f)

    fun friction(k: Int, global: Float) = if (FRICTION[k] < 0f) global else FRICTION[k]
    fun rest(k: Int, global: Float) = if (REST[k] < 0f) global else REST[k]
}
