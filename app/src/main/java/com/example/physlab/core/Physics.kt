package com.example.physlab.core

import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

class Body(val id: Int) {
    var type = ShapeKit.SPHERE
    var hull: Hull? = null
    var radius = 0.5f
    var size = 1f
    var color = 0x22D3EE
    var material = Materials.NORMAL
    var frozen = false

    val pos = V3(); val quat = Quat(); val vel = V3(); val ang = V3()
    val pv = V3(); val pa = V3()
    val scale = V3(1f, 1f, 1f)
    var mass = 1f; var invMass = 1f
    val invLocalI = V3()
    val iWorld = FloatArray(9)
    private val rot = FloatArray(9)

    var lx = 1f; var ly = 1f; var lz = 1f
    var ax = 1f; var ay = 1f; var az = 1f

    var sleeping = false; var sleepTimer = 0f
    var friction = 0.4f; var rest = 0.35f
    var grabbed = false
    var lastSound = 0L
    var idx = -1; var island = -1; var contactN = 0

    lateinit var wv: Array<V3>
    lateinit var wn: Array<V3>
    lateinit var we: Array<V3>
    val amin = V3(); val amax = V3()
    var sx = 1f; var sy = 1f; var sz = 1f

    fun initShape(t: Int, s: Float) {
        type = t; size = s
        hull = ShapeKit.hullFor(t, s)
        radius = 0.5f * s
        ShapeKit.scale(t, s, scale); sx = scale.x; sy = scale.y; sz = scale.z
        val h = hull
        wv = if (h != null) Array(h.v.size) { V3() } else emptyArray()
        wn = if (h != null) Array(h.faces.size) { V3() } else emptyArray()
        we = if (h != null) Array(h.edgeDirs.size) { V3() } else emptyArray()
        setMass(mass)
        updateWorld()
    }

    @JvmName("applyMass")
    fun setMass(m: Float) {
        mass = m
        invMass = if (frozen || m <= 0f) 0f else 1f / m
        val h = hull
        if (h != null) invLocalI.set(hullInertia(h, m))
        else {
            val i = 0.4f * m * radius * radius + 1e-6f
            invLocalI.set(1f / i, 1f / i, 1f / i)
        }
        if (frozen) invLocalI.zero()
    }

    private fun hullInertia(h: Hull, m: Float): V3 {
        var vol = 0f; var ixx = 0f; var iyy = 0f; var izz = 0f
        for (f in h.faces) {
            val idx = f.idx
            if (idx.size < 3) continue
            val a = h.v[idx[0]]
            for (i in 1 until idx.size - 1) {
                val b = h.v[idx[i]]; val c = h.v[idx[i + 1]]
                val v6 = a.x * (b.y * c.z - b.z * c.y) +
                         a.y * (b.z * c.x - b.x * c.z) +
                         a.z * (b.x * c.y - b.y * c.x)
                val v = abs(v6) / 6f
                if (v < 1e-10f) continue
                vol += v
                val k = v * 0.1f
                val sx2 = a.x * a.x + b.x * b.x + c.x * c.x + a.x * b.x + a.x * c.x + b.x * c.x
                val sy2 = a.y * a.y + b.y * b.y + c.y * c.y + a.y * b.y + a.y * c.y + b.y * c.y
                val sz2 = a.z * a.z + b.z * b.z + c.z * c.z + a.z * b.z + a.z * c.z + b.z * c.z
                ixx += k * (sy2 + sz2); iyy += k * (sx2 + sz2); izz += k * (sx2 + sy2)
            }
        }
        if (vol <= 1e-9f) {
            val hx = h.half.x; val hy = h.half.y; val hz = h.half.z
            return V3(3f / (m * (hy * hy + hz * hz) + 1e-6f),
                      3f / (m * (hx * hx + hz * hz) + 1e-6f),
                      3f / (m * (hx * hx + hy * hy) + 1e-6f))
        }
        val s = m / vol
        return V3(1f / max(ixx * s, 1e-6f), 1f / max(iyy * s, 1e-6f), 1f / max(izz * s, 1e-6f))
    }

    fun wake() { sleeping = false; sleepTimer = 0f }

    fun linAlong(dx: Float, dy: Float, dz: Float): Float =
        invMass * (lx * dx * dx + ly * dy * dy + lz * dz * dz)

    fun addVelScaled(dx: Float, dy: Float, dz: Float, s: Float) {
        vel.x += dx * s * lx; vel.y += dy * s * ly; vel.z += dz * s * lz
    }

    fun updateWorld() {
        quat.matrix3(rot)
        val ix = if (frozen) 0f else invLocalI.x
        val iy = if (frozen) 0f else invLocalI.y
        val iz = if (frozen) 0f else invLocalI.z
        for (i in 0..2) for (j in 0..2) {
            iWorld[i * 3 + j] = rot[i * 3] * ix * rot[j * 3] +
                    rot[i * 3 + 1] * iy * rot[j * 3 + 1] +
                    rot[i * 3 + 2] * iz * rot[j * 3 + 2]
        }
        if (ax == 0f) { iWorld[0] = 0f; iWorld[3] = 0f; iWorld[6] = 0f; iWorld[1] = 0f; iWorld[2] = 0f }
        if (ay == 0f) { iWorld[1] = 0f; iWorld[4] = 0f; iWorld[7] = 0f; iWorld[0] = 0f; iWorld[2] = 0f }
        if (az == 0f) { iWorld[2] = 0f; iWorld[5] = 0f; iWorld[8] = 0f; iWorld[0] = 0f; iWorld[1] = 0f }

        val h = hull
        if (h != null) {
            for (i in h.v.indices) { quat.rotate(h.v[i], wv[i]); wv[i].add(pos) }
            for (i in h.faces.indices) quat.rotate(h.faces[i].n, wn[i])
            for (i in h.edgeDirs.indices) quat.rotate(h.edgeDirs[i], we[i])
            var mnx = 1e9f; var mny = 1e9f; var mnz = 1e9f
            var mxx = -1e9f; var mxy = -1e9f; var mxz = -1e9f
            for (v in wv) {
                if (v.x < mnx) mnx = v.x; if (v.y < mny) mny = v.y; if (v.z < mnz) mnz = v.z
                if (v.x > mxx) mxx = v.x; if (v.y > mxy) mxy = v.y; if (v.z > mxz) mxz = v.z
            }
            amin.set(mnx, mny, mnz); amax.set(mxx, mxy, mxz)
        } else {
            amin.set(pos.x - radius, pos.y - radius, pos.z - radius)
            amax.set(pos.x + radius, pos.y + radius, pos.z + radius)
        }
    }

    fun applyImpulse(jx: Float, jy: Float, jz: Float, r: V3) {
        if (invMass == 0f) return
        vel.x += jx * invMass * lx; vel.y += jy * invMass * ly; vel.z += jz * invMass * lz
        val cx = r.y * jz - r.z * jy; val cy = r.z * jx - r.x * jz; val cz = r.x * jy - r.y * jx
        ang.x += iWorld[0] * cx + iWorld[3] * cy + iWorld[6] * cz
        ang.y += iWorld[1] * cx + iWorld[4] * cy + iWorld[7] * cz
        ang.z += iWorld[2] * cx + iWorld[5] * cy + iWorld[8] * cz
    }

    fun applyPseudo(jx: Float, jy: Float, jz: Float, r: V3) {
        if (invMass == 0f) return
        pv.x += jx * invMass * lx; pv.y += jy * invMass * ly; pv.z += jz * invMass * lz
        val cx = r.y * jz - r.z * jy; val cy = r.z * jx - r.x * jz; val cz = r.x * jy - r.y * jx
        pa.x += iWorld[0] * cx + iWorld[3] * cy + iWorld[6] * cz
        pa.y += iWorld[1] * cx + iWorld[4] * cy + iWorld[7] * cz
        pa.z += iWorld[2] * cx + iWorld[5] * cy + iWorld[8] * cz
    }

    fun velAt(r: V3, out: V3): V3 = out.set(
        vel.x + ang.y * r.z - ang.z * r.y,
        vel.y + ang.z * r.x - ang.x * r.z,
        vel.z + ang.x * r.y - ang.y * r.x
    )

    fun pseudoAt(r: V3, out: V3): V3 = out.set(
        pv.x + pa.y * r.z - pa.z * r.y,
        pv.y + pa.z * r.x - pa.x * r.z,
        pv.z + pa.x * r.y - pa.y * r.x
    )

    fun boundR() = ShapeKit.boundRadius(type, size)
}

class Contact {
    var a: Body? = null; var b: Body? = null
    val p = V3(); val n = V3(); val r1 = V3(); val r2 = V3()
    val t1 = V3(); val t2 = V3()
    var depth = 0f; var sep = 0f
    var pn = 0f; var pt = 0f; var pb = 0f; var pp = 0f
    var mn = 0f; var mt = 0f; var mb = 0f
    var bias = 0f; var target = 0f; var mu = 0.4f
    var spec = false

    fun copyFrom(o: Contact) {
        a = o.a; b = o.b; p.set(o.p); n.set(o.n)
        depth = o.depth; sep = o.sep; mu = o.mu; spec = o.spec
    }
}

class Link(val a: Body, val b: Body, val kind: Int, val rest: Float) {
    var stiffness = 60f; var damping = 1.5f
    var pn = 0f; var pp = 0f
    val n = V3(); var k = 0f; var bias = 0f
}

class Plane(val n: V3, val off: Float, val wall: Boolean = false)

private class Cache {
    val pts = ArrayList<Contact>(8)
    var n = 0
    var touched = false
    fun ensure(k: Int) { while (pts.size < k) pts.add(Contact()) }
}

private class LongMap(initial: Int = 512) {
    private var cap = initial
    private var keys = LongArray(cap) { EMPTY }
    private var vals = arrayOfNulls<Cache>(cap)
    private var used = 0

    private fun hash(k: Long): Int {
        var h = k * -0x61c8864680b583ebL
        h = h xor (h ushr 32)
        return h.toInt()
    }

    fun capacity() = cap
    fun valueAt(i: Int): Cache? = vals[i]

    fun get(key: Long): Cache? {
        var i = hash(key) and (cap - 1)
        while (true) {
            val k = keys[i]
            if (k == EMPTY) return null
            if (k == key) return vals[i]
            i = (i + 1) and (cap - 1)
        }
    }

    fun put(key: Long, v: Cache) {
        if ((used + 1) * 2 > cap) grow()
        var i = hash(key) and (cap - 1)
        var firstDel = -1
        while (true) {
            val k = keys[i]
            if (k == EMPTY) {
                val slot = if (firstDel >= 0) firstDel else i
                if (keys[slot] == EMPTY) used++
                keys[slot] = key; vals[slot] = v
                return
            }
            if (k == key) { vals[i] = v; return }
            if (k == DELETED && firstDel < 0) firstDel = i
            i = (i + 1) and (cap - 1)
        }
    }

    fun removeAt(i: Int) {
        val k = keys[i]
        if (k != EMPTY && k != DELETED) { keys[i] = DELETED; vals[i] = null }
    }

    fun clear() { keys.fill(EMPTY); vals.fill(null); used = 0 }

    private fun grow() {
        val ok = keys; val ov = vals; val oc = cap
        cap = oc * 2
        keys = LongArray(cap) { EMPTY }; vals = arrayOfNulls(cap); used = 0
        for (i in 0 until oc) {
            val k = ok[i]
            if (k != EMPTY && k != DELETED) put(k, ov[i]!!)
        }
    }

    companion object { const val EMPTY = Long.MIN_VALUE; const val DELETED = Long.MIN_VALUE + 1 }
}

class World {
    val bodies = ArrayList<Body>(160)
    val links = ArrayList<Link>(64)
    // Пол, круглая стенка (24 плоскости по окружности — раньше была квадратная, и фигуры «висели»
    // в углах за краем круглого пола) и потолок.
    val planes: Array<Plane> = buildList {
        add(Plane(V3(0f, 1f, 0f), 0f))
        for (k in 0 until 24) {
            val a = (k * 2.0 * Math.PI / 24.0).toFloat()
            add(Plane(V3(-kotlin.math.cos(a), 0f, -kotlin.math.sin(a)), -WALL_R, wall = true))
        }
        add(Plane(V3(0f, -1f, 0f), -25.5f))
    }.toTypedArray()

    var gravity = 9.8f
    var globalFriction = 0.4f
    var globalRest = 0.35f
    var density = 1f
    var iterations = 8
    var positionIterations = 3
    var nextId = 1
    var contactCount = 0
    var flat = false
    var onImpact: ((Body, Float, Float, Float, Float) -> Unit)? = null
    var onEvict: ((Body) -> Unit)? = null

    private val rollRes = floatArrayOf(0.016f, 0.030f, 0.020f, 0.008f, 0.002f)
    private val pool = ArrayList<Contact>(256)
    private var poolUsed = 0
    private val scratch = ArrayList<Contact>(16)
    private val caches = LongMap()
    private var order = IntArray(MAX_BODIES + 8)
    private var parent = IntArray(MAX_BODIES + 8)
    private var rootAwake = BooleanArray(MAX_BODIES + 8)
    private var acc = 0f
    private val snapM = FloatArray(9)

    private val oldP = Array(8) { V3() }
    private val oldPn = FloatArray(8); private val oldPt = FloatArray(8); private val oldPb = FloatArray(8)
    private val keepIdx = IntArray(4)
    private val keepRef = arrayOfNulls<Contact>(4)

    private val tA = V3(); private val tB = V3(); private val tC = V3(); private val tD = V3()
    private val tE = V3(); private val tF = V3(); private val tG = V3(); private val tH = V3()
    private val rv = V3(); private val pvel = V3()
    private val polyA = Array(20) { V3() }
    private val polyB = Array(20) { V3() }
    private val eA0 = V3(); private val eA1 = V3(); private val eB0 = V3(); private val eB1 = V3()
    private val cpA = V3(); private val cpB = V3()
    private val sepTmp = FloatArray(1)

    private fun acquire(): Contact {
        if (poolUsed == pool.size) pool.add(Contact())
        val c = pool[poolUsed++]
        c.a = null; c.b = null
        c.pn = 0f; c.pt = 0f; c.pb = 0f; c.pp = 0f
        c.depth = 0f; c.sep = 0f; c.spec = false
        return c
    }

    fun reset() {
        bodies.clear(); links.clear(); caches.clear()
        poolUsed = 0; nextId = 1; acc = 0f; contactCount = 0
    }

    private fun applyFlat(b: Body) {
        if (flat) {
            b.lx = 1f; b.ly = 1f; b.lz = 0f
            b.ax = 0f; b.ay = 0f; b.az = 1f
            b.pos.z = 0f; b.vel.z = 0f; b.pv.z = 0f
            b.ang.x = 0f; b.ang.y = 0f; b.pa.x = 0f; b.pa.y = 0f
            b.quat.matrix3(snapM)
            b.quat.axisAngle(0f, 0f, 1f, atan2(snapM[1], snapM[0]))
        } else {
            b.lx = 1f; b.ly = 1f; b.lz = 1f
            b.ax = 1f; b.ay = 1f; b.az = 1f
        }
        b.updateWorld()
    }

    @JvmName("applyFlat")
    fun setFlat(on: Boolean) {
        if (flat == on) return
        flat = on
        for (b in bodies) { applyFlat(b); b.wake() }
    }

    fun add(
        type: Int, size: Float, color: Int, mat: Int,
        x: Float, y: Float, z: Float,
        vx: Float = 0f, vy: Float = 0f, vz: Float = 0f,
        q: Quat? = null, frozen: Boolean = false, id: Int = -1
    ): Body {
        if (bodies.size >= MAX_BODIES) {
            val victim = bodies.firstOrNull { !it.grabbed && !it.frozen } ?: bodies.firstOrNull()
            if (victim != null) { onEvict?.invoke(victim); remove(victim) }
        }
        val b = Body(if (id > 0) id else nextId++)
        if (id >= nextId) nextId = id + 1
        b.color = color; b.material = mat; b.frozen = frozen
        b.friction = Materials.friction(mat, globalFriction)
        b.rest = Materials.rest(mat, globalRest)
        b.mass = max(0.05f, density * size * size * size * ShapeKit.VOL[type] * Materials.DENSITY[mat])
        b.initShape(type, size)
        b.pos.set(x, y, z)
        if (q != null) b.quat.set(q)
        b.vel.set(vx, vy, vz)
        if (frozen) { b.invMass = 0f; b.invLocalI.zero() }
        if (flat) applyFlat(b) else b.updateWorld()
        bodies.add(b)
        return b
    }

    fun remove(b: Body) {
        for (i in links.indices.reversed()) if (links[i].a === b || links[i].b === b) links.removeAt(i)
        bodies.remove(b)
        for (i in 0 until caches.capacity()) {
            val c = caches.valueAt(i) ?: continue
            var hit = false
            for (k in 0 until c.n) if (c.pts[k].a === b || c.pts[k].b === b) { hit = true; break }
            if (hit) c.n = 0
        }
    }

    fun wakeAll() { for (b in bodies) b.wake() }

    private fun wakeIsland(b: Body) {
        val id = b.island
        b.wake()
        if (id < 0) return
        for (o in bodies) if (o.island == id) o.wake()
    }

    fun refreshMaterials() {
        for (b in bodies) {
            b.friction = Materials.friction(b.material, globalFriction)
            b.rest = Materials.rest(b.material, globalRest)
        }
        wakeAll()
    }

    fun step(dt: Float) {
        acc += dt
        var n = 0
        while (acc >= FIXED && n < 3) { substep(FIXED); acc -= FIXED; n++ }
        if (acc > FIXED * 4) acc = 0f
    }

    private fun substep(dt: Float) {
        val n = bodies.size
        if (parent.size < n) { parent = IntArray(n + 8); rootAwake = BooleanArray(n + 8) }
        for (i in 0 until n) {
            val b = bodies[i]; b.idx = i; b.contactN = 0; b.pv.zero(); b.pa.zero()
        }
        val g = -gravity
        for (b in bodies) {
            if (b.invMass == 0f || b.sleeping) continue
            if (!b.grabbed) b.vel.y += g * dt * b.ly
            b.vel.scl(0.9996f); b.ang.scl(0.9994f)
        }
        for (l in links) {
            l.pn = 0f; l.pp = 0f
            if (l.kind != 1) continue
            val a = l.a; val b = l.b
            tA.set(b.pos).sub(a.pos)
            val len = tA.len(); if (len < 1e-5f) continue
            tA.scl(1f / len)
            val vn = tB.set(b.vel).sub(a.vel).dot(tA)
            val f = clampF(-(l.stiffness * (len - l.rest) + l.damping * vn), -4000f, 4000f)
            a.wake(); b.wake()
            a.addVelScaled(tA.x, tA.y, tA.z, -f * a.invMass * dt)
            b.addVelScaled(tA.x, tA.y, tA.z, f * b.invMass * dt)
        }
        for (b in bodies) if (!b.sleeping) b.updateWorld()

        for (i in 0 until caches.capacity()) caches.valueAt(i)?.touched = false
        poolUsed = 0
        broadphase(dt)

        contactCount = 0
        for (i in 0 until caches.capacity()) {
            val c = caches.valueAt(i) ?: continue
            if (!c.touched) continue
            for (k in 0 until c.n) {
                val p = c.pts[k]
                if (p.a != null) { precompute(p, dt); contactCount++ }
            }
        }
        for (l in links) if (l.kind == 0) precomputeRod(l, dt)
        for (i in 0 until caches.capacity()) {
            val c = caches.valueAt(i) ?: continue
            if (!c.touched) continue
            for (k in 0 until c.n) warm(c.pts[k])
        }
        for (l in links) if (l.kind == 0) warmRod(l)

        val vi = if (n < 70) iterations + 2 else if (n < 110) iterations else max(5, iterations - 2)
        repeat(vi) {
            for (l in links) if (l.kind == 0) solveRodVelocity(l)
            for (i in 0 until caches.capacity()) {
                val c = caches.valueAt(i) ?: continue
                if (!c.touched) continue
                for (k in 0 until c.n) { val p = c.pts[k]; if (p.a != null) solveVelocity(p) }
            }
        }
        repeat(positionIterations) {
            for (l in links) if (l.kind == 0) solveRodPosition(l)
            for (i in 0 until caches.capacity()) {
                val c = caches.valueAt(i) ?: continue
                if (!c.touched) continue
                for (k in 0 until c.n) { val p = c.pts[k]; if (p.a != null && !p.spec) solvePosition(p) }
            }
        }

        for (b in bodies) {
            if (b.invMass == 0f || b.sleeping) continue
            if (b.lx == 0f) { b.vel.x = 0f; b.pv.x = 0f }
            if (b.ly == 0f) { b.vel.y = 0f; b.pv.y = 0f }
            if (b.lz == 0f) { b.vel.z = 0f; b.pv.z = 0f; b.pos.z = 0f }
            if (b.ax == 0f) { b.ang.x = 0f; b.pa.x = 0f }
            if (b.ay == 0f) { b.ang.y = 0f; b.pa.y = 0f }
            if (b.az == 0f) { b.ang.z = 0f; b.pa.z = 0f }
            val sp = b.vel.len(); if (sp > 32f) b.vel.scl(32f / sp)
            val ap = b.ang.len(); if (ap > 40f) b.ang.scl(40f / ap)
            val ps = b.pv.len(); if (ps > 4f) b.pv.scl(4f / ps)
            val pa = b.pa.len(); if (pa > 6f) b.pa.scl(6f / pa)
            b.pos.x += (b.vel.x + b.pv.x) * dt
            b.pos.y += (b.vel.y + b.pv.y) * dt
            b.pos.z += (b.vel.z + b.pv.z) * dt
            b.quat.integrate(b.ang.x + b.pa.x, b.ang.y + b.pa.y, b.ang.z + b.pa.z, dt)
            b.pv.zero(); b.pa.zero()
            if (b.contactN > 0 && (b.type == ShapeKit.SPHERE || b.type == ShapeKit.CYLINDER || b.type == ShapeKit.CONE))
                b.ang.scl(1f - rollRes[b.material.coerceIn(0, 4)])
            if (b.pos.y < -40f || b.pos.y > 90f) { b.pos.set(0f, 12f, b.pos.z); b.vel.zero(); b.ang.zero() }
        }
        updateIslands(dt)
        for (i in 0 until caches.capacity()) {
            val c = caches.valueAt(i) ?: continue
            if (!c.touched) caches.removeAt(i)
        }
    }

    private fun updateIslands(dt: Float) {
        val n = bodies.size
        for (i in 0 until n) { parent[i] = i; rootAwake[i] = false }
        for (ci in 0 until caches.capacity()) {
            val c = caches.valueAt(ci) ?: continue
            if (!c.touched) continue
            for (k in 0 until c.n) {
                val a = c.pts[k].a ?: continue
                val b = c.pts[k].b ?: continue
                if (a.invMass == 0f || b.invMass == 0f) continue
                if (a.idx >= 0 && b.idx >= 0) union(a.idx, b.idx)
            }
        }
        for (l in links) {
            if (l.a.invMass == 0f || l.b.invMass == 0f) continue
            if (l.a.idx >= 0 && l.b.idx >= 0) union(l.a.idx, l.b.idx)
        }
        for (i in 0 until n) {
            val b = bodies[i]
            if (b.invMass == 0f) continue
            if (b.vel.len2() > 0.032f || b.ang.len2() > 0.062f || b.grabbed) rootAwake[find(i)] = true
        }
        for (i in 0 until n) {
            val b = bodies[i]
            if (b.invMass == 0f) { b.island = -1; continue }
            val r = find(i)
            b.island = bodies[r].id
            if (rootAwake[r] || b.grabbed) b.sleepTimer = 0f
            else {
                b.sleepTimer += dt
                if (b.sleepTimer > 0.5f) { b.sleeping = true; b.vel.zero(); b.ang.zero() }
            }
        }
    }

    private fun find(i: Int): Int {
        var x = i
        while (parent[x] != x) { parent[x] = parent[parent[x]]; x = parent[x] }
        return x
    }

    private fun union(i: Int, j: Int) {
        val a = find(i); val b = find(j)
        if (a != b) parent[b] = a
    }

    private fun broadphase(dt: Float) {
        val n = bodies.size
        if (order.size < n) order = IntArray(n + 8)
        for (i in 0 until n) order[i] = i
        for (i in 1 until n) {
            val v = order[i]; val key = bodies[v].amin.x
            var j = i - 1
            while (j >= 0 && bodies[order[j]].amin.x > key) { order[j + 1] = order[j]; j-- }
            order[j + 1] = v
        }
        for (ii in 0 until n) {
            val a = bodies[order[ii]]
            for (jj in ii + 1 until n) {
                val b = bodies[order[jj]]
                if (b.amin.x > a.amax.x + 0.08f) break
                if (a.amin.y > b.amax.y + 0.08f || b.amin.y > a.amax.y + 0.08f) continue
                if (a.amin.z > b.amax.z + 0.08f || b.amin.z > a.amax.z + 0.08f) continue
                if (a.invMass == 0f && b.invMass == 0f) continue
                if (a.sleeping && b.sleeping) continue
                if (a.sleeping && b.vel.len2() > 0.02f) wakeIsland(a)
                if (b.sleeping && a.vel.len2() > 0.02f) wakeIsland(b)
                scratch.clear(); poolUsed = 0
                narrow(a, b, scratch, dt)
                if (scratch.isNotEmpty()) commit(a, b, scratch)
            }
            if (a.invMass == 0f || a.sleeping) continue
            scratch.clear(); poolUsed = 0
            val far = a.pos.x * a.pos.x + a.pos.z * a.pos.z > 100f
            for (pl in planes) if (!pl.wall || far) planesContact(a, pl, scratch, dt)
            if (scratch.isNotEmpty()) commit(a, null, scratch)
        }
    }

    private fun commit(a: Body, b: Body?, list: ArrayList<Contact>) {
        val count = list.size
        if (count == 0) return
        val key = if (b == null) a.id.toLong() * 100000L
                  else min(a.id, b.id).toLong() * 100000L + max(a.id, b.id)
        var c = caches.get(key)
        if (c == null) { c = Cache(); caches.put(key, c) }
        c.touched = true
        a.contactN += count
        b?.let { it.contactN += count }
        val oldN = min(c.n, 8)
        for (i in 0 until oldN) {
            val o = c.pts[i]
            oldP[i].set(o.p); oldPn[i] = o.pn; oldPt[i] = o.pt; oldPb[i] = o.pb
        }
        c.ensure(count); c.n = count
        for (i in 0 until count) {
            val s = list[i]; val d = c.pts[i]
            var pn = 0f; var pt = 0f; var pb = 0f
            if (!s.spec) for (j in 0 until oldN) {
                if (oldP[j].dist2(s.p) < 0.0144f) { pn = oldPn[j]; pt = oldPt[j]; pb = oldPb[j]; break }
            }
            d.copyFrom(s); d.pn = pn; d.pt = pt; d.pb = pb; d.pp = 0f
        }
    }

    private fun newContact(a: Body, b: Body?, px: Float, py: Float, pz: Float,
                           nx: Float, ny: Float, nz: Float, depth: Float,
                           sep: Float = 0f, spec: Boolean = false): Contact {
        val c = acquire()
        c.a = a; c.b = b
        c.p.set(px, py, pz); c.n.set(nx, ny, nz)
        c.depth = depth; c.sep = sep; c.spec = spec
        val fa = Materials.friction(a.material, globalFriction)
        val fb = if (b == null) globalFriction else Materials.friction(b.material, globalFriction)
        c.mu = sqrt(max(0f, fa * fb))
        return c
    }

    private fun planesContact(a: Body, pl: Plane, out: ArrayList<Contact>, dt: Float) {
        val vn = pl.n.dot(a.vel)
        val margin = if (vn < 0f) -vn * dt + 0.01f else 0.01f
        if (a.hull == null) {
            val gap = pl.n.dot(a.pos) - pl.off - a.radius
            if (gap > margin) return
            val px = a.pos.x - pl.n.x * a.radius
            val py = a.pos.y - pl.n.y * a.radius
            val pz = a.pos.z - pl.n.z * a.radius
            if (gap <= 0f) {
                out.add(newContact(a, null, px, py, pz, pl.n.x, pl.n.y, pl.n.z, -gap))
                impact(a, -vn, px, py, pz)   // vn < 0 — шар движется к плоскости
            } else {
                out.add(newContact(a, null, px, py, pz, pl.n.x, pl.n.y, pl.n.z, 0f, gap, true))
                if (vn < 0f && -vn * dt >= gap) impact(a, -vn, px, py, pz)
            }
            return
        }
        val start = out.size
        for (v in a.wv) {
            val d = pl.n.dot(v) - pl.off
            if (d <= 0f) out.add(newContact(a, null, v.x, v.y, v.z, pl.n.x, pl.n.y, pl.n.z, -d))
            else if (d < margin) out.add(newContact(a, null, v.x, v.y, v.z, pl.n.x, pl.n.y, pl.n.z, 0f, d, true))
        }
        if (out.size > start) {
            var deepest = start
            for (i in start until out.size) if (out[i].depth > out[deepest].depth) deepest = i
            if (out[deepest].depth > 0f) {
                // Скорость сближения вдоль нормали в точке контакта, а не полная
                // скорость тела: иначе кубик, который просто скользит или катится
                // по полу, звучит как удар на каждом кадре.
                val p = out[deepest].p
                val rx = p.x - a.pos.x; val ry = p.y - a.pos.y; val rz = p.z - a.pos.z
                val cvx = a.vel.x + a.ang.y * rz - a.ang.z * ry
                val cvy = a.vel.y + a.ang.z * rx - a.ang.x * rz
                val cvz = a.vel.z + a.ang.x * ry - a.ang.y * rx
                impact(a, -(cvx * pl.n.x + cvy * pl.n.y + cvz * pl.n.z), p.x, p.y, p.z)
            }
            reduce(out, start, 4)
        }
    }

    private fun reduce(out: ArrayList<Contact>, from: Int, maxN: Int) {
        if (out.size - from <= maxN) return
        var k = 0
        var deepest = from
        for (i in from until out.size) if (out[i].depth > out[deepest].depth) deepest = i
        keepIdx[k++] = deepest
        while (k < maxN) {
            var best = -1; var bestD = -1f
            for (i in from until out.size) {
                var used = false
                for (j in 0 until k) if (keepIdx[j] == i) { used = true; break }
                if (used) continue
                var mind = Float.MAX_VALUE
                for (j in 0 until k) mind = min(mind, out[i].p.dist2(out[keepIdx[j]].p))
                if (mind > bestD) { bestD = mind; best = i }
            }
            if (best < 0) break
            keepIdx[k++] = best
        }
        for (j in 0 until k) keepRef[j] = out[keepIdx[j]]
        for (j in 0 until k) out[from + j] = keepRef[j]!!
        while (out.size > from + k) out.removeAt(out.size - 1)
    }

    private fun impact(b: Body, speed: Float, x: Float, y: Float, z: Float) {
        if (speed > 1.7f) onImpact?.invoke(b, speed, x, y, z)
    }

    private fun narrow(a: Body, b: Body, out: ArrayList<Contact>, dt: Float) {
        if (a.hull == null && b.hull == null) {
            tA.set(b.pos).sub(a.pos)
            val d = tA.len(); val r = a.radius + b.radius
            if (d < 1e-6f) {
                // Совпавшие центры: детерминированное направление по id, иначе
                // пара сфер остаётся «склеенной» навсегда.
                tA.set(if (a.id < b.id) 1f else -1f, 0f, 0f)
            } else tA.scl(1f / d)
            val rel = tB.set(a.vel).sub(b.vel).dot(tA)
            val margin = if (rel > 0f) rel * dt + 0.01f else 0.01f   // rel > 0 — тела сближаются
            val gap = d - r
            if (gap > margin) return
            val px = a.pos.x + tA.x * a.radius
            val py = a.pos.y + tA.y * a.radius
            val pz = a.pos.z + tA.z * a.radius
            if (gap <= 0f) {
                out.add(newContact(a, b, px, py, pz, -tA.x, -tA.y, -tA.z, -gap))
                impact(a, rel, px, py, pz)   // rel > 0 — шары сближаются
            } else {
                out.add(newContact(a, b, px, py, pz, -tA.x, -tA.y, -tA.z, 0f, gap, true))
                if (rel > 0f && rel * dt >= gap) impact(a, rel, px, py, pz)
            }
            return
        }
        if (a.hull == null) { sphereHull(a, b, out, false); return }
        if (b.hull == null) { sphereHull(b, a, out, true); return }
        hullHull(a, b, out)
    }

    private fun sphereHull(s: Body, h: Body, out: ArrayList<Contact>, flip: Boolean) {
        val hull = h.hull!!
        var bestSep = -Float.MAX_VALUE; var bestFace = 0
        for (i in hull.faces.indices) {
            val n = h.wn[i]; val v0 = h.wv[hull.faces[i].idx[0]]
            val sep = n.dot(s.pos) - n.dot(v0)
            if (sep > s.radius) return
            if (sep > bestSep) { bestSep = sep; bestFace = i }
        }
        val n = h.wn[bestFace]; val face = hull.faces[bestFace]
        if (bestSep < 1e-5f) {
            addSphereContact(s, h, out, flip,
                s.pos.x - n.x * s.radius, s.pos.y - n.y * s.radius, s.pos.z - n.z * s.radius,
                n.x, n.y, n.z, s.radius - bestSep)
            return
        }
        tA.set(s.pos).mad(n, -bestSep)
        var inside = true
        for (i in face.idx.indices) {
            val p0 = h.wv[face.idx[i]]; val p1 = h.wv[face.idx[(i + 1) % face.idx.size]]
            tB.set(p1).sub(p0); tC.set(tA).sub(p0); tB.cross(n, tD)
            if (tD.dot(tC) > 0f) { inside = false; break }
        }
        if (inside) {
            addSphereContact(s, h, out, flip, tA.x, tA.y, tA.z, n.x, n.y, n.z, s.radius - bestSep)
            return
        }
        var bestD = Float.MAX_VALUE; var bx = 0f; var by = 0f; var bz = 0f
        for (i in face.idx.indices) {
            closestOnSegment(s.pos, h.wv[face.idx[i]], h.wv[face.idx[(i + 1) % face.idx.size]], tE)
            val d = tE.dist2(s.pos)
            if (d < bestD) { bestD = d; bx = tE.x; by = tE.y; bz = tE.z }
        }
        val dist = sqrt(bestD)
        if (dist >= s.radius || dist < 1e-6f) return
        addSphereContact(s, h, out, flip, bx, by, bz,
            (s.pos.x - bx) / dist, (s.pos.y - by) / dist, (s.pos.z - bz) / dist, s.radius - dist)
    }

    private fun addSphereContact(s: Body, h: Body, out: ArrayList<Contact>, flip: Boolean,
                                 px: Float, py: Float, pz: Float,
                                 nx: Float, ny: Float, nz: Float, depth: Float) {
        val a = if (flip) h else s
        val b = if (flip) s else h
        // Решатель (solveVelocity) применяет +c.n к телу a и -c.n к телу b,
        // поэтому нормаль контакта обязана быть направлена от b к a.
        // Входная нормаль поверхности (nx, ny, nz) направлена от hull к sphere:
        //   flip = false -> a = sphere, b = hull  -> нужна +n
        //   flip = true  -> a = hull,   b = sphere -> нужна -n
        val sg = if (flip) -1f else 1f
        out.add(newContact(a, b, px, py, pz, nx * sg, ny * sg, nz * sg, depth))
        // Относительная скорость сближения вдоль нормали (hull -> sphere):
        // abs(vel.len()) давала бы звук даже от спокойного качения.
        val rsx = px - s.pos.x; val rsy = py - s.pos.y; val rsz = pz - s.pos.z
        val rhx = px - h.pos.x; val rhy = py - h.pos.y; val rhz = pz - h.pos.z
        val vsx = s.vel.x + s.ang.y * rsz - s.ang.z * rsy
        val vsy = s.vel.y + s.ang.z * rsx - s.ang.x * rsz
        val vsz = s.vel.z + s.ang.x * rsy - s.ang.y * rsx
        val vhx = h.vel.x + h.ang.y * rhz - h.ang.z * rhy
        val vhy = h.vel.y + h.ang.z * rhx - h.ang.x * rhz
        val vhz = h.vel.z + h.ang.x * rhy - h.ang.y * rhx
        val approach =
            -((vsx - vhx) * nx + (vsy - vhy) * ny + (vsz - vhz) * nz)
        impact(s, approach, px, py, pz)
    }

    private fun closestOnSegment(p: V3, a: V3, b: V3, out: V3) {
        tF.set(b).sub(a)
        val l2 = tF.len2()
        if (l2 < 1e-9f) { out.set(a); return }
        val t = clampF(((p.x - a.x) * tF.x + (p.y - a.y) * tF.y + (p.z - a.z) * tF.z) / l2, 0f, 1f)
        out.set(a).mad(tF, t)
    }

    private fun bestFace(a: Body, b: Body, sepOut: FloatArray): Int {
        val ha = a.hull!!
        var best = -Float.MAX_VALUE; var idx = 0
        for (i in ha.faces.indices) {
            val n = a.wn[i]; val v0 = a.wv[ha.faces[i].idx[0]]
            var minD = Float.MAX_VALUE
            for (v in b.wv) { val d = n.dot(v); if (d < minD) minD = d }
            val sep = minD - n.dot(v0)
            if (sep > best) { best = sep; idx = i }
        }
        sepOut[0] = best
        return idx
    }

    private fun supportEdge(b: Body, dir: V3, axis: V3, o0: V3, o1: V3) {
        var best = -Float.MAX_VALUE; var vi = 0
        for (i in b.wv.indices) { val d = b.wv[i].dot(dir); if (d > best) { best = d; vi = i } }
        val h = b.hull!!
        var bestPerp = Float.MAX_VALUE; var e0 = vi; var e1 = vi
        for (f in h.faces) for (k in f.idx.indices) {
            val i0 = f.idx[k]; val i1 = f.idx[(k + 1) % f.idx.size]
            if (i0 != vi && i1 != vi) continue
            tG.set(b.wv[i1]).sub(b.wv[i0])
            if (tG.len2() < 1e-9f) continue
            tG.norm()
            val dp = abs(tG.dot(axis))
            if (dp < bestPerp) { bestPerp = dp; e0 = i0; e1 = i1 }
        }
        o0.set(b.wv[e0]); o1.set(b.wv[e1])
    }

    private fun closestSegments(a0: V3, a1: V3, b0: V3, b1: V3, p0: V3, p1: V3) {
        val d1x = a1.x - a0.x; val d1y = a1.y - a0.y; val d1z = a1.z - a0.z
        val d2x = b1.x - b0.x; val d2y = b1.y - b0.y; val d2z = b1.z - b0.z
        val rx = a0.x - b0.x; val ry = a0.y - b0.y; val rz = a0.z - b0.z
        val a = d1x * d1x + d1y * d1y + d1z * d1z
        val e = d2x * d2x + d2y * d2y + d2z * d2z
        val f = d2x * rx + d2y * ry + d2z * rz
        var s = 0f; var t = 0f
        if (a <= 1e-8f && e <= 1e-8f) { p0.set(a0); p1.set(b0); return }
        if (a <= 1e-8f) t = clampF(f / e, 0f, 1f)
        else {
            val c = d1x * rx + d1y * ry + d1z * rz
            if (e <= 1e-8f) s = clampF(-c / a, 0f, 1f)
            else {
                val b = d1x * d2x + d1y * d2y + d1z * d2z
                val denom = a * e - b * b
                s = if (denom > 1e-8f) clampF((b * f - c * e) / denom, 0f, 1f) else 0f
                t = (b * s + f) / e
                if (t < 0f) { t = 0f; s = clampF(-c / a, 0f, 1f) }
                else if (t > 1f) { t = 1f; s = clampF((b - c) / a, 0f, 1f) }
            }
        }
        p0.set(a0.x + d1x * s, a0.y + d1y * s, a0.z + d1z * s)
        p1.set(b0.x + d2x * t, b0.y + d2y * t, b0.z + d2z * t)
    }

    private fun hullHull(a: Body, b: Body, out: ArrayList<Contact>) {
        val ha = a.hull!!; val hb = b.hull!!
        val fa = bestFace(a, b, sepTmp); val sepA = sepTmp[0]
        if (sepA > 0f) return
        val fb = bestFace(b, a, sepTmp); val sepB = sepTmp[0]
        if (sepB > 0f) return
        var bestSep = max(sepA, sepB)
        var edgeAxis = false

        if (ha.faces.size <= 6 && hb.faces.size <= 6) {
            for (i in a.we.indices) for (j in b.we.indices) {
                a.we[i].cross(b.we[j], tH)
                if (tH.len2() < 1e-6f) continue
                tH.norm()
                var minA = Float.MAX_VALUE; var maxA = -Float.MAX_VALUE
                for (v in a.wv) { val d = tH.dot(v); if (d < minA) minA = d; if (d > maxA) maxA = d }
                var minB = Float.MAX_VALUE; var maxB = -Float.MAX_VALUE
                for (v in b.wv) { val d = tH.dot(v); if (d < minB) minB = d; if (d > maxB) maxB = d }
                val overlap = min(maxA, maxB) - max(minA, minB)
                if (overlap < 0f) return
                val sep = -overlap
                if (sep > bestSep + 0.006f) { bestSep = sep; edgeAxis = true; tE.set(tH) }
            }
        }

        if (edgeAxis) {
            tA.set(tE)
            if (tA.dot(tB.set(a.pos).sub(b.pos)) < 0f) tA.neg()
            tC.set(tA).neg()
            supportEdge(a, tA, tA, eA0, eA1)
            supportEdge(b, tC, tA, eB0, eB1)
            closestSegments(eA0, eA1, eB0, eB1, cpA, cpB)
            val px = (cpA.x + cpB.x) * 0.5f
            val py = (cpA.y + cpB.y) * 0.5f
            val pz = (cpA.z + cpB.z) * 0.5f
            out.add(newContact(a, b, px, py, pz, tA.x, tA.y, tA.z, -bestSep))
            impact(a, tD.set(a.vel).sub(b.vel).len(), px, py, pz)
            return
        }

        val refIsA = sepA >= sepB - 0.004f
        val ref = if (refIsA) a else b
        val inc = if (refIsA) b else a
        val rh = ref.hull!!; val ih = inc.hull!!
        val fi = if (refIsA) fa else fb
        val rn = ref.wn[fi]; val rFace = rh.faces[fi]

        var incFace = 0; var minDot = Float.MAX_VALUE
        for (i in ih.faces.indices) {
            val d = inc.wn[i].dot(rn)
            if (d < minDot) { minDot = d; incFace = i }
        }
        val iIdx = ih.faces[incFace].idx
        var n = iIdx.size
        for (i in 0 until n) polyA[i].set(inc.wv[iIdx[i]])

        val rv0 = ref.wv[rFace.idx[0]]
        // центр опорной грани: боковые плоскости отсечения должны смотреть наружу от него
        var fcx = 0f; var fcy = 0f; var fcz = 0f
        for (k in rFace.idx) { val q = ref.wv[k]; fcx += q.x; fcy += q.y; fcz += q.z }
        val fcn = rFace.idx.size.toFloat()
        fcx /= fcn; fcy /= fcn; fcz /= fcn
        for (e in rFace.idx.indices) {
            if (n < 2) break
            val p0 = ref.wv[rFace.idx[e]]
            val p1 = ref.wv[rFace.idx[(e + 1) % rFace.idx.size]]
            tB.set(p1).sub(p0)
            rn.cross(tB, tC)
            if (tC.len2() < 1e-9f) continue
            tC.norm()
            tD.set(p0).add(p1).scl(0.5f); tD.x -= fcx; tD.y -= fcy; tD.z -= fcz
            if (tC.dot(tD) < 0f) tC.neg()
            n = clip(polyA, n, polyB, tC, tC.dot(p0))
            for (i in 0 until n) polyA[i].set(polyB[i])
        }
        val base = rn.dot(rv0)
        val sgn = if (refIsA) -1f else 1f
        val start = out.size
        for (i in 0 until n) {
            val p = polyA[i]
            val sep = rn.dot(p) - base
            if (sep <= 0.002f)
                out.add(newContact(a, b, p.x, p.y, p.z, rn.x * sgn, rn.y * sgn, rn.z * sgn, -sep))
        }
        if (out.size == start) {
            var deepest = -Float.MAX_VALUE; var vx = 0f; var vy = 0f; var vz = 0f
            var nx = rn.x * sgn; var ny = rn.y * sgn; var nz = rn.z * sgn
            for (v in inc.wv) {
                var maxD = -Float.MAX_VALUE; var fn = 0
                for (i in rh.faces.indices) {
                    val d = ref.wn[i].dot(v) - ref.wn[i].dot(ref.wv[rh.faces[i].idx[0]])
                    if (d > maxD) { maxD = d; fn = i }
                }
                if (maxD < 0f && -maxD > deepest) {
                    deepest = -maxD; vx = v.x; vy = v.y; vz = v.z
                    nx = -ref.wn[fn].x * sgn; ny = -ref.wn[fn].y * sgn; nz = -ref.wn[fn].z * sgn
                }
            }
            if (deepest > 0f) out.add(newContact(a, b, vx, vy, vz, nx, ny, nz, deepest))
        }
        if (out.size > start) {
            impact(a, tA.set(a.vel).sub(b.vel).len(), out[start].p.x, out[start].p.y, out[start].p.z)
            reduce(out, start, 4)
        }
    }

    private fun clip(src: Array<V3>, n: Int, dst: Array<V3>, nor: V3, off: Float): Int {
        if (n == 0) return 0
        var m = 0
        for (i in 0 until n) {
            val cur = src[i]; val nxt = src[(i + 1) % n]
            val dc = nor.dot(cur) - off
            val dn = nor.dot(nxt) - off
            if (dc <= 0f && m < dst.size) dst[m++].set(cur)
            if (dc * dn < 0f && m < dst.size) {
                val t = dc / (dc - dn)
                dst[m].set(cur.x + (nxt.x - cur.x) * t,
                           cur.y + (nxt.y - cur.y) * t,
                           cur.z + (nxt.z - cur.z) * t)
                m++
            }
        }
        return m
    }

    private fun effMass(b: Body?, r: V3, d: V3): Float {
        if (b == null || b.invMass == 0f) return 0f
        val cx = r.y * d.z - r.z * d.y; val cy = r.z * d.x - r.x * d.z; val cz = r.x * d.y - r.y * d.x
        val ix = b.iWorld[0] * cx + b.iWorld[3] * cy + b.iWorld[6] * cz
        val iy = b.iWorld[1] * cx + b.iWorld[4] * cy + b.iWorld[7] * cz
        val iz = b.iWorld[2] * cx + b.iWorld[5] * cy + b.iWorld[8] * cz
        return b.linAlong(d.x, d.y, d.z) +
                d.x * (iy * r.z - iz * r.y) + d.y * (iz * r.x - ix * r.z) + d.z * (ix * r.y - iy * r.x)
    }

    private fun precompute(c: Contact, dt: Float) {
        val a = c.a!!; val b = c.b
        c.r1.set(c.p).sub(a.pos)
        if (b != null) c.r2.set(c.p).sub(b.pos) else c.r2.zero()
        val kn = effMass(a, c.r1, c.n) + effMass(b, c.r2, c.n)
        c.mn = if (kn > 1e-8f) 1f / kn else 0f
        if (abs(c.n.x) > 0.57f) tA.set(0f, 1f, 0f) else tA.set(1f, 0f, 0f)
        c.n.cross(tA, c.t1); c.t1.norm()
        c.n.cross(c.t1, c.t2)
        val kt1 = effMass(a, c.r1, c.t1) + effMass(b, c.r2, c.t1)
        val kt2 = effMass(a, c.r1, c.t2) + effMass(b, c.r2, c.t2)
        c.mt = if (kt1 > 1e-8f) 1f / kt1 else 0f
        c.mb = if (kt2 > 1e-8f) 1f / kt2 else 0f
        c.pp = 0f
        a.velAt(c.r1, tA)
        if (b != null) { b.velAt(c.r2, tB); tA.sub(tB) }
        val vn = tA.dot(c.n)
        val e = if (b == null) sqrt(max(0f, a.rest * globalRest)) else sqrt(max(0f, a.rest * b.rest))
        if (c.spec) {
            // спекулятивный контакт: если тело долетит до поверхности за этот шаг, отскок считаем сразу,
            // иначе скорость гасится «до касания» и резина не прыгает
            c.target = if (vn < -1.0f && -vn * dt >= c.sep) e * -vn else -c.sep / dt
            c.bias = 0f
            c.pn = 0f; c.pt = 0f; c.pb = 0f
            return
        }
        c.target = if (vn < -1.0f) -e * vn else 0f
        c.bias = min(3f, 0.2f / dt * max(0f, c.depth - 0.005f))
    }

    private fun warm(c: Contact) {
        val a = c.a ?: return; val b = c.b
        if (c.spec || (c.pn == 0f && c.pt == 0f && c.pb == 0f)) return
        val jx = c.n.x * c.pn + c.t1.x * c.pt + c.t2.x * c.pb
        val jy = c.n.y * c.pn + c.t1.y * c.pt + c.t2.y * c.pb
        val jz = c.n.z * c.pn + c.t1.z * c.pt + c.t2.z * c.pb
        a.applyImpulse(jx, jy, jz, c.r1)
        b?.applyImpulse(-jx, -jy, -jz, c.r2)
    }

    private fun solveVelocity(c: Contact) {
        val a = c.a ?: return; val b = c.b
        a.velAt(c.r1, rv)
        if (b != null) { b.velAt(c.r2, tB); rv.sub(tB) }
        var j = (c.target - rv.dot(c.n)) * c.mn
        val old = c.pn
        c.pn = max(0f, old + j); j = c.pn - old
        a.applyImpulse(c.n.x * j, c.n.y * j, c.n.z * j, c.r1)
        b?.applyImpulse(-c.n.x * j, -c.n.y * j, -c.n.z * j, c.r2)
        if (c.spec) return

        a.velAt(c.r1, rv)
        if (b != null) { b.velAt(c.r2, tB); rv.sub(tB) }
        val lim = c.mu * c.pn
        var jt = -rv.dot(c.t1) * c.mt
        val o1 = c.pt
        c.pt = clampF(o1 + jt, -lim, lim); jt = c.pt - o1
        a.applyImpulse(c.t1.x * jt, c.t1.y * jt, c.t1.z * jt, c.r1)
        b?.applyImpulse(-c.t1.x * jt, -c.t1.y * jt, -c.t1.z * jt, c.r2)

        a.velAt(c.r1, rv)
        if (b != null) { b.velAt(c.r2, tB); rv.sub(tB) }
        var jb = -rv.dot(c.t2) * c.mb
        val o2 = c.pb
        c.pb = clampF(o2 + jb, -lim, lim); jb = c.pb - o2
        a.applyImpulse(c.t2.x * jb, c.t2.y * jb, c.t2.z * jb, c.r1)
        b?.applyImpulse(-c.t2.x * jb, -c.t2.y * jb, -c.t2.z * jb, c.r2)
    }

    private fun solvePosition(c: Contact) {
        val a = c.a ?: return; val b = c.b
        if (c.bias <= 0f) return
        a.pseudoAt(c.r1, pvel)
        if (b != null) { b.pseudoAt(c.r2, tB); pvel.sub(tB) }
        var j = (c.bias - pvel.dot(c.n)) * c.mn
        val old = c.pp
        c.pp = max(0f, old + j); j = c.pp - old
        if (j == 0f) return
        a.applyPseudo(c.n.x * j, c.n.y * j, c.n.z * j, c.r1)
        b?.applyPseudo(-c.n.x * j, -c.n.y * j, -c.n.z * j, c.r2)
    }

    private fun precomputeRod(l: Link, dt: Float) {
        l.n.set(l.b.pos).sub(l.a.pos)
        val len = l.n.len()
        if (len < 1e-5f) { l.k = 0f; return }
        l.n.scl(1f / len)
        l.k = l.a.linAlong(l.n.x, l.n.y, l.n.z) + l.b.linAlong(l.n.x, l.n.y, l.n.z)
        l.bias = clampF((len - l.rest) * 0.2f / dt, -4f, 4f)
    }

    private fun warmRod(l: Link) {
        if (l.k <= 1e-8f || l.pn == 0f) return
        l.a.addVelScaled(l.n.x, l.n.y, l.n.z, -l.pn * l.a.invMass)
        l.b.addVelScaled(l.n.x, l.n.y, l.n.z, l.pn * l.b.invMass)
    }

    private fun solveRodVelocity(l: Link) {
        if (l.k <= 1e-8f) return
        val a = l.a; val b = l.b
        val vn = tB.set(b.vel).sub(a.vel).dot(l.n)
        val j = -vn / l.k
        l.pn += j
        a.addVelScaled(l.n.x, l.n.y, l.n.z, -j * a.invMass)
        b.addVelScaled(l.n.x, l.n.y, l.n.z, j * b.invMass)
        a.wake(); b.wake()
    }

    private fun solveRodPosition(l: Link) {
        if (l.k <= 1e-8f || l.bias == 0f) return
        val a = l.a; val b = l.b
        val vn = tB.set(b.pv).sub(a.pv).dot(l.n)
        val j = -(vn + l.bias) / l.k
        l.pp += j
        a.pv.x -= l.n.x * j * a.invMass * a.lx
        a.pv.y -= l.n.y * j * a.invMass * a.ly
        a.pv.z -= l.n.z * j * a.invMass * a.lz
        b.pv.x += l.n.x * j * b.invMass * b.lx
        b.pv.y += l.n.y * j * b.invMass * b.ly
        b.pv.z += l.n.z * j * b.invMass * b.lz
    }

    fun raycast(ox: Float, oy: Float, oz: Float, dx: Float, dy: Float, dz: Float): Pair<Body, V3>? {
        var bestT = Float.MAX_VALUE; var bestB: Body? = null
        val o = V3(ox, oy, oz); val d = V3(dx, dy, dz)
        for (b in bodies) {
            val t = rayBody(b, o, d)
            if (t != null && t < bestT) { bestT = t; bestB = b }
        }
        val bb = bestB ?: return null
        return Pair(bb, V3(ox + dx * bestT, oy + dy * bestT, oz + dz * bestT))
    }

    private val lo = V3(); private val ld = V3(); private val ltmp = V3()
    private fun rayBody(b: Body, o: V3, d: V3): Float? {
        ltmp.set(o).sub(b.pos)
        val br = b.boundR()
        val proj = ltmp.dot(d)
        if (ltmp.len2() - proj * proj > br * br) return null
        b.quat.invRotate(ltmp, lo)
        b.quat.invRotate(d, ld)
        val h = b.hull ?: return raySphereLocal(lo, ld, b.radius)
        var enter = 0f; var exit = Float.MAX_VALUE
        for (i in h.faces.indices) {
            val n = h.faces[i].n; val v0 = h.v[h.faces[i].idx[0]]
            val denom = n.dot(ld)
            val dist = n.dot(v0) - n.dot(lo)
            if (abs(denom) < 1e-7f) { if (dist < 0f) return null; continue }
            val t = dist / denom
            if (denom < 0f) { if (t > enter) enter = t } else { if (t < exit) exit = t }
            if (enter > exit) return null
        }
        return if (enter >= 0f) enter else null
    }

    private fun raySphereLocal(o: V3, d: V3, r: Float): Float? {
        val b = o.dot(d)
        val c = o.len2() - r * r
        val disc = b * b - c
        if (disc < 0f) return null
        val t = -b - sqrt(disc)
        return if (t >= 0f) t else null
    }

    companion object { const val WALL_R = 14.2f; const val MAX_BODIES = 140; const val FIXED = 1f / 60f }
}
