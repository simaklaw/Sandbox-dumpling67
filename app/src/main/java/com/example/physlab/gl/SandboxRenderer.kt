package com.example.physlab.gl

import android.opengl.GLES30 as GL
import android.opengl.GLSurfaceView
import android.os.SystemClock
import com.example.physlab.Sim
import com.example.physlab.Stats
import com.example.physlab.PhysAudio
import com.example.physlab.core.*
import org.json.JSONArray
import org.json.JSONObject
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.*

class Palette(
    val skyA: FloatArray, val skyB: FloatArray, val skyC: FloatArray, val glow: FloatArray,
    val a1: FloatArray, val a2: FloatArray, val a3: FloatArray, val fog: FloatArray,
    val floorA: FloatArray, val floorB: FloatArray, val grid: FloatArray, val key: FloatArray
)

object Palettes {
    private fun c(hex: Int) = floatArrayOf(
        (((hex shr 16) and 255) / 255f).pow(2.2f),
        (((hex shr 8) and 255) / 255f).pow(2.2f),
        ((hex and 255) / 255f).pow(2.2f)
    )
    val ALL = arrayOf(
        Palette(c(0x04060D), c(0x0B1130), c(0x1B1440), c(0x3A1050),
            c(0x7C5CFF), c(0x22D3EE), c(0xFF3DCF), c(0x070B18),
            c(0x1D2752), c(0x0A0F22), c(0x4A5FA8), c(0xFFF2DC)),
        Palette(c(0x0A0413), c(0x22083A), c(0x4A1152), c(0x7A1450),
            c(0x9D4BFF), c(0x26E0FF), c(0xFF2FB9), c(0x160826),
            c(0x3A2352), c(0x140A22), c(0x7A45B8), c(0xFFD9F2)),
        Palette(c(0x02090F), c(0x062231), c(0x0B3F4E), c(0x0A4A52),
            c(0x2F7DFF), c(0x22D3EE), c(0xA3E635), c(0x05161F),
            c(0x1E3D4E), c(0x08161E), c(0x2F7F9E), c(0xDFF4FF)),
        // 3 — «Дневная» (для детей): светлое небо и зелёная лужайка
        Palette(c(0xE4F4FF), c(0xA9DAF7), c(0x6BB6EE), c(0xFFF3C9),
            c(0xFF8A4F), c(0x3DB8FF), c(0xFF6FA8), c(0xC9E8F8),
            c(0xA9DB8E), c(0x86C474), c(0xD6F2C4), c(0xFFF8E6))
    )
}

object SimQuality {
    fun pr(q: Int): Float {
        val d = android.content.res.Resources.getSystem().displayMetrics.density
        val base = max(1f, d * 0.6f)
        return when (q) { 2 -> min(1.8f, base); 1 -> min(1.35f, base); else -> 1f }
    }
}

class SandboxRenderer(private val sfx: PhysAudio, private val vibrate: (Int) -> Unit) : GLSurfaceView.Renderer {

    val world = World()
    @Volatile var holding = false
    @Volatile var lastSnapshot: String = ""

    private var w = 1; private var h = 1
    private var lastQuality = -1
    private var lastFlat = false
    private var autoCap = 2

    private lateinit var bodyProg: Prog
    private lateinit var depthProg: Prog
    private lateinit var skyProg: Prog
    private lateinit var brightProg: Prog
    private lateinit var blurProg: Prog
    private lateinit var compProg: Prog
    private lateinit var pointProg: Prog
    private lateinit var lineProg: Prog
    private lateinit var meshes: Array<Mesh>
    private lateinit var haloMeshes: Array<Mesh>
    private lateinit var floorMesh: Mesh
    private lateinit var ringMesh: Mesh
    private lateinit var ring2Mesh: Mesh
    private lateinit var previewRing: Mesh
    private var emptyVao = 0

    private var sceneFbo: Fbo? = null
    private var bloomA: Fbo? = null
    private var bloomB: Fbo? = null
    private var shadowFbo: Fbo? = null
    private var postOk = true

    private val proj = FloatArray(16); private val view = FloatArray(16); private val vp = FloatArray(16)
    private val lightView = FloatArray(16); private val lightProj = FloatArray(16); private val lightVP = FloatArray(16)
    private val model = FloatArray(16)

    private var yaw = 0.85f; private var pitch = 0.60f; private var dist = 25f
    private var yawT = 0.85f; private var pitchT = 0.60f; private var distT = 25f
    private val target = V3(0f, 1.6f, 0f); private val targetT = V3(0f, 1.6f, 0f)
    private val eye = V3(); private val fwd = V3(); private val right = V3(); private val up = V3()
    private val aimD = V3()
    private val worldUp = V3(0f, 1f, 0f)
    private var idleTime = 0f

    private var grabbed: Body? = null
    private val grabLocal = V3(); private val grabTarget = V3(); private val grabSmooth = V3()
    private var grabDepth = 0f
    private val grabPlaneN = V3(); private val grabPlaneP = V3()
    private var linkSel: Body? = null

    private var magnetActive = false
    private val magnetPoint = V3()
    private var previewMode = 0
    private val previewPos = V3()
    private var previewPulse = 0f

    private val PCAP = 420
    private val pData = FloatArray(PCAP * 8)
    private val pVel = FloatArray(PCAP * 3)
    private val pLife = FloatArray(PCAP); private val pTtl = FloatArray(PCAP)
    private var pCur = 0; private var pBuf = 0; private var pVao = 0
    private val pFloat = java.nio.ByteBuffer.allocateDirect(PCAP * 32)
        .order(java.nio.ByteOrder.nativeOrder()).asFloatBuffer()

    private val aimData = FloatArray(64 * 8)
    private var aimCount = 0; private var aimBuf = 0; private var aimVao = 0
    private val aimFloat = java.nio.ByteBuffer.allocateDirect(64 * 32)
        .order(java.nio.ByteOrder.nativeOrder()).asFloatBuffer()

    private val lineData = FloatArray(64 * 12)
    private var lineCount = 0; private var lineBuf = 0; private var lineVao = 0
    private val lineFloat = java.nio.ByteBuffer.allocateDirect(64 * 48)
        .order(java.nio.ByteOrder.nativeOrder()).asFloatBuffer()

    private var frames = 0; private var acc = 0f; private var last = 0L
    private var physMs = 0f; private var fpsNow = 60
    private var lowRun = 0; private var hiRun = 0
    private var interacting = false
    private var shake = 0f; private var ringPulse = 0f; private var frameNo = 0
    private var lastSound = 0L; private var lastHap = 0L
    private var saveTimer = 0f; private var dirty = false
    private val undoStack = ArrayDeque<String>()
    private val redoStack = ArrayDeque<String>()
    private var colorCycle = 0; private var lastSpawnUndo = 0L
    private val tmpV = V3(); private val tmpV2 = V3(); private val tmpQ = Quat()
    private val zeroR = V3()
    private var rayDx = 0f; private var rayDy = 0f; private var rayDz = 0f

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GL.glClearColor(0.02f, 0.03f, 0.07f, 1f)
        GL.glEnable(GL.GL_DEPTH_TEST)
        GL.glEnable(GL.GL_CULL_FACE)
        GL.glCullFace(GL.GL_BACK)

        bodyProg = Prog(Shaders.BODY_VS, Shaders.BODY_FS, "body")
        depthProg = Prog(Shaders.DEPTH_VS, Shaders.DEPTH_FS, "depth")
        skyProg = Prog(Shaders.FULL_VS, Shaders.SKY_FS, "sky")
        brightProg = Prog(Shaders.FULL_VS, Shaders.BRIGHT_FS, "bright")
        blurProg = Prog(Shaders.FULL_VS, Shaders.BLUR_FS, "blur")
        compProg = Prog(Shaders.FULL_VS, Shaders.COMP_FS, "comp")
        pointProg = Prog(Shaders.POINT_VS, Shaders.POINT_FS, "point")
        lineProg = Prog(Shaders.LINE_VS, Shaders.LINE_FS, "line")

        meshes = arrayOf(
            MeshFactory.sphere(0.5f, 18, 26),
            MeshFactory.box(),
            MeshFactory.prism(0.42f, 0.42f, 1.1f, 20, 160),
            MeshFactory.prism(0f, 0.5f, 1.1f, 20, 160),
            MeshFactory.pyramid(0.5f, 1.0f)
        )
        haloMeshes = arrayOf(
            MeshFactory.sphere(0.5f, 12, 18, 2),
            MeshFactory.box(2),
            MeshFactory.prism(0.42f, 0.42f, 1.1f, 14, 2),
            MeshFactory.prism(0f, 0.5f, 1.1f, 14, 2),
            MeshFactory.pyramid(0.5f, 1.0f, 2)
        )
        floorMesh = MeshFactory.disc(17f, 72)
        ringMesh = MeshFactory.torus(15.1f, 0.075f, 96, 8)
        ring2Mesh = MeshFactory.torus(16.3f, 0.03f, 96, 6)
        previewRing = MeshFactory.torus(1f, 0.014f, 80, 6)

        val ids = IntArray(1)
        GL.glGenVertexArrays(1, ids, 0); emptyVao = ids[0]
        pVao = newVao(); pBuf = dynBuffer(PCAP * 32)
        aimVao = newVao(); aimBuf = dynBuffer(64 * 32)
        lineVao = newVao(); lineBuf = dynBuffer(lineData.size * 4)

        shadowFbo = Fbo(1024, 1024, false, true).apply { build() }
        M4.ortho(lightProj, -20f, 20f, -20f, 20f, 1f, 70f)
        M4.lookAt(lightView, 16f, 27f, 12f, 0f, 0f, 0f)
        M4.mul(lightVP, lightProj, lightView)

        world.onImpact = { b, sp, x, y, z -> onImpact(b, sp, x, y, z) }
        world.onEvict = { b ->
            burst(b.pos, b.color, 12, 3f)
            sfx.play(5, 0.16f, panOf(b.pos.x, b.pos.z), 0.7f)
        }
        Scenes.build(world, "mix")
        world.setFlat(Sim.flat)
        lastFlat = Sim.flat
        Sim.gravity = world.gravity
        lastSnapshot = serialize()
        last = SystemClock.elapsedRealtimeNanos()
    }

    private fun newVao(): Int { val i = IntArray(1); GL.glGenVertexArrays(1, i, 0); return i[0] }

    private fun dynBuffer(bytes: Int): Int {
        val b = IntArray(1); GL.glGenBuffers(1, b, 0)
        GL.glBindBuffer(GL.GL_ARRAY_BUFFER, b[0])
        GL.glBufferData(GL.GL_ARRAY_BUFFER, bytes, null, GL.GL_DYNAMIC_DRAW)
        return b[0]
    }

    private fun bindPointAttribs(buf: Int) {
        GL.glBindBuffer(GL.GL_ARRAY_BUFFER, buf)
        GL.glEnableVertexAttribArray(0); GL.glVertexAttribPointer(0, 3, GL.GL_FLOAT, false, 32, 0)
        GL.glEnableVertexAttribArray(1); GL.glVertexAttribPointer(1, 3, GL.GL_FLOAT, false, 32, 12)
        GL.glEnableVertexAttribArray(2); GL.glVertexAttribPointer(2, 1, GL.GL_FLOAT, false, 32, 24)
        GL.glEnableVertexAttribArray(3); GL.glVertexAttribPointer(3, 1, GL.GL_FLOAT, false, 32, 28)
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        w = width; h = height; rebuild()
    }

    private fun rebuild() {
        lastQuality = Sim.quality
        val pr = SimQuality.pr(Sim.quality)
        val rw = max(2, (w * pr).toInt()); val rh = max(2, (h * pr).toInt())
        sceneFbo?.destroy(); bloomA?.destroy(); bloomB?.destroy()
        sceneFbo = Fbo(rw, rh, true, false).apply { build() }
        bloomA = Fbo(max(2, rw / 4), max(2, rh / 4), false, false).apply { build() }
        bloomB = Fbo(max(2, rw / 4), max(2, rh / 4), false, false).apply { build() }
        postOk = sceneFbo!!.ok && bloomA!!.ok && bloomB!!.ok
        val sh = if (Sim.quality == 2) 1024 else 512
        if (shadowFbo?.w != sh) shadowFbo = Fbo(sh, sh, false, true).apply { build() }
        M4.perspective(proj, 55f * Math.PI.toFloat() / 180f, w.toFloat() / h, 0.1f, 220f)
    }

    fun orbit(dx: Float, dy: Float) {
        yawT -= dx * 0.006f
        pitchT = clampF(pitchT + dy * 0.005f, 0.08f, 1.45f)
        idleTime = 0f
    }

    fun zoom(f: Float) { distT = clampF(distT * f, 7f, 52f); idleTime = 0f }

    fun pan(dx: Float, dy: Float) {
        val s = dist * 0.0016f
        targetT.x = clampF(targetT.x - (right.x * dx - fwd.x * dy) * s, -8f, 8f)
        targetT.z = clampF(targetT.z - (right.z * dx - fwd.z * dy) * s, -8f, 8f)
        idleTime = 0f
    }

    private fun ray(x: Float, y: Float, origin: V3) {
        val nx = (x / w) * 2f - 1f
        val ny = 1f - (y / h) * 2f
        val tf = tan(55f * Math.PI.toFloat() / 360f)
        val aspect = w.toFloat() / h
        var dx = fwd.x + right.x * nx * tf * aspect + up.x * ny * tf
        var dy = fwd.y + right.y * nx * tf * aspect + up.y * ny * tf
        var dz = fwd.z + right.z * nx * tf * aspect + up.z * ny * tf
        val l = sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(1e-6f)
        dx /= l; dy /= l; dz /= l
        origin.set(eye); rayDx = dx; rayDy = dy; rayDz = dz
    }

    private fun pick(x: Float, y: Float): Pair<Body, V3>? {
        ray(x, y, tmpV2)
        return world.raycast(tmpV2.x, tmpV2.y, tmpV2.z, rayDx, rayDy, rayDz)
    }

    private fun floorHit(x: Float, y: Float): V3 {
        ray(x, y, tmpV2)
        if (rayDy < -1e-4f) {
            val t = -tmpV2.y / rayDy
            if (t in 0f..200f) return V3(tmpV2.x + rayDx * t, 0f, tmpV2.z + rayDz * t)
        }
        return V3(tmpV2.x + rayDx * 16f, 0f, tmpV2.z + rayDz * 16f)
    }

    private fun surfacePoint(x: Float, y: Float): V3 = pick(x, y)?.second ?: floorHit(x, y)

    fun touchDown(x: Float, y: Float) {
        interacting = true; idleTime = 0f
        if (Sim.tool == Sim.T_GRAB) {
            val hit = pick(x, y)
            if (hit != null) {
                pushUndo(true)
                val b = hit.first
                grabbed = b; holding = true
                b.wake(); b.grabbed = true
                b.vel.zero(); b.ang.zero()
                grabPlaneN.set(fwd); grabPlaneP.set(hit.second); grabDepth = 0f
                tmpV.set(hit.second).sub(b.pos)
                b.quat.invRotate(tmpV, grabLocal)
                grabTarget.set(hit.second)
                grabSmooth.set(hit.second)
                if (Sim.flat) { grabTarget.z = 0f; grabSmooth.z = 0f }
                sfx.play(4, 0.18f, 0f, 1.6f)
                previewMode = 0
                return
            }
        }
        when (Sim.tool) {
            Sim.T_BLAST -> { previewMode = 1; previewPos.set(surfacePoint(x, y)) }
            Sim.T_SPAWN -> { previewMode = 3; previewPos.set(floorHit(x, y)) }
            else -> previewMode = 0
        }
        previewPulse = 0f
    }

    fun touchMove(x: Float, y: Float) {
        val g = grabbed ?: return
        ray(x, y, tmpV)
        val nx = grabPlaneN.x; val ny = grabPlaneN.y; val nz = grabPlaneN.z
        val px = grabPlaneP.x + nx * grabDepth
        val py = grabPlaneP.y + ny * grabDepth
        val pz = grabPlaneP.z + nz * grabDepth
        val denom = nx * rayDx + ny * rayDy + nz * rayDz
        if (abs(denom) < 1e-5f) return
        val t = (nx * (px - tmpV.x) + ny * (py - tmpV.y) + nz * (pz - tmpV.z)) / denom
        if (t < 0f) return
        var tx = tmpV.x + rayDx * t; var ty = tmpV.y + rayDy * t; var tz = tmpV.z + rayDz * t
        val r = sqrt(tx * tx + tz * tz); val maxR = 14f - g.boundR() * 0.5f
        if (r > maxR) { tx *= maxR / r; tz *= maxR / r }
        ty = clampF(ty, g.boundR() * 0.5f, 24f)
        if (Sim.flat) tz = 0f
        grabTarget.set(tx, ty, tz); g.wake()
    }

    fun grabDepth(d: Float) { grabDepth = clampF(grabDepth + d, -12f, 12f) }

    fun rotateHeld(dir: Float) {
        val g = grabbed ?: return
        if (Sim.flat) tmpQ.axisAngle(0f, 0f, 1f, dir * 0.22f)
        else tmpQ.axisAngle(0f, 1f, 0f, dir * 0.22f)
        tmpQ.mul(g.quat, g.quat)
        g.quat.norm(); g.wake()
        sfx.play(4, 0.14f, 0f, 1.2f)
    }

    fun touchUp() {
        interacting = false
        grabbed?.let { b ->
            b.grabbed = false
            val v = b.vel.len()
            if (v > RELEASE_MAX) b.vel.scl(RELEASE_MAX / v)
            val a = b.ang.len()
            if (a > RELEASE_ANG) b.ang.scl(RELEASE_ANG / a)
            b.wake(); dirty = true
            sfx.play(2, 0.18f, 0f, 1.5f)
        }
        grabbed = null; holding = false; previewMode = 0
    }

    fun cancelPreview() { previewMode = 0 }

    fun magnetStart(x: Float, y: Float) {
        magnetActive = true; interacting = true; idleTime = 0f
        magnetPoint.set(surfacePoint(x, y))
        magnetPoint.y = max(magnetPoint.y, 1.2f)
        if (Sim.flat) magnetPoint.z = 0f
        previewMode = 2; previewPos.set(magnetPoint)
        sfx.play(5, 0.28f, 0f, 0.7f); vibrate(10)
    }

    fun magnetMove(x: Float, y: Float) {
        if (!magnetActive) return
        magnetPoint.set(surfacePoint(x, y))
        magnetPoint.y = max(magnetPoint.y, 1.2f)
        if (Sim.flat) magnetPoint.z = 0f
        previewPos.set(magnetPoint)
    }

    fun magnetEnd() { magnetActive = false; interacting = false; previewMode = 0; dirty = true }

    fun tap(x: Float, y: Float) {
        idleTime = 0f
        when (Sim.tool) {
            Sim.T_SPAWN -> { val p = floorHit(x, y); spawnAt(p.x, p.z) }
            Sim.T_THROW -> fireAt(floorHit(x, y))
            Sim.T_BLAST -> blast(surfacePoint(x, y))
            Sim.T_MAGNET -> {}
            else -> {
                val hit = pick(x, y) ?: return
                when (Sim.tool) {
                    Sim.T_PAINT -> paint(hit.first)
                    Sim.T_FREEZE -> freeze(hit.first)
                    Sim.T_DELETE -> {
                        pushUndo(false)
                        burst(hit.first.pos, hit.first.color, 8, 2.5f)
                        world.remove(hit.first)
                        sfx.play(5, 0.3f, 0f, 0.8f)
                        Sim.toast("Тело удалено", true); dirty = true
                    }
                    Sim.T_LINK -> linkClick(hit.first)
                    Sim.T_GRAB -> poke(hit.first, hit.second, x, y)
                }
            }
        }
    }

    private fun nextColor(): Int =
        if (Sim.colorIndex < 0) Scenes.PAL[colorCycle++ % 6]
        else Scenes.PAL[Sim.colorIndex.coerceIn(0, 5)]

    private fun pulse(v: Float) { ringPulse = min(1f, ringPulse + v) }

    private fun spawnAt(x: Float, z: Float) {
        val r = sqrt(x * x + z * z); val m = 13.2f
        val px = if (r > m) x * m / r else x
        val pz = if (r > m) z * m / r else z
        val s = Sim.size; val col = nextColor()
        pushUndo(true)
        world.density = Sim.density
        val y = 5.5f + s * 1.2f
        world.add(Sim.shape, s, col, Sim.material, px, y, pz,
            vx = (Math.random().toFloat() - 0.5f) * 2f, vy = -2.5f,
            vz = (Math.random().toFloat() - 0.5f) * 2f)
        pulse(0.1f)
        sfx.play(1, 0.35f, panOf(px, pz), 1.3f - s * 0.3f)
        dirty = true
    }

    private fun throwOrigin(out: V3) {
        out.set(eye).mad(fwd, 2.4f)
        val r = sqrt(out.x * out.x + out.z * out.z); val m = 13.4f
        if (r > m) { out.x *= m / r; out.z *= m / r }
        out.y = clampF(out.y, 1.2f, 24f)
        if (Sim.flat) out.z = 0f
    }

    private fun computeAim() {
        aimD.set(fwd)
        if (Sim.flat) {
            aimD.z = 0f
            if (aimD.len2() < 1e-6f) aimD.set(1f, 0f, 0f) else aimD.norm()
        }
    }

    private fun fireAt(p: V3) {
        throwOrigin(tmpV)
        var dx = p.x - tmpV.x; var dy = p.y + 0.6f - tmpV.y; var dz = p.z - tmpV.z
        if (Sim.flat) dz = 0f
        val l = sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(0.01f)
        dx /= l; dy /= l; dz /= l
        pushUndo(true)
        world.density = Sim.density
        val col = nextColor()
        world.add(Sim.shape, Sim.size, col, Sim.material, tmpV.x, tmpV.y, tmpV.z,
            dx * Sim.speed, dy * Sim.speed, dz * Sim.speed)
        pulse(0.2f)
        sfx.play(2, 0.4f, 0f); dirty = true
    }

    fun throwCenter() {
        throwOrigin(tmpV)
        computeAim()
        pushUndo(true)
        world.density = Sim.density
        val col = nextColor()
        world.add(Sim.shape, Sim.size, col, Sim.material, tmpV.x, tmpV.y, tmpV.z,
            aimD.x * Sim.speed, aimD.y * Sim.speed, aimD.z * Sim.speed)
        pulse(0.2f)
        sfx.play(2, 0.4f, 0f); dirty = true
    }

    fun rain() {
        pushUndo(false)
        world.density = Sim.density
        for (i in 0 until 14) {
            val a = Math.random().toFloat() * 6.283f
            val r = Math.random().toFloat() * 8f
            world.add((Math.random() * 6).toInt(), 0.6f + Math.random().toFloat() * 0.7f,
                Scenes.PAL[(Math.random() * 6).toInt()], (Math.random() * 5).toInt(),
                cos(a) * r, 10f + i * 0.55f, sin(a) * r,
                vx = (Math.random().toFloat() - 0.5f) * 3f, vz = (Math.random().toFloat() - 0.5f) * 3f)
        }
        sfx.play(1, 0.4f, 0f, 0.8f); dirty = true
    }

    private fun blast(p: V3) {
        pushUndo(false)
        var hit = 0
        val R = Sim.blastR; val P = Sim.blastP
        for (b in world.bodies) {
            if (b.invMass == 0f) continue
            val dx = b.pos.x - p.x; val dy = b.pos.y - p.y; val dz = b.pos.z - p.z
            val d = sqrt(dx * dx + dy * dy + dz * dz)
            if (d > R) continue
            val f = 1f - d / R
            val k = P * f * b.mass / max(d, 0.4f)
            b.wake()
            b.applyImpulse(dx * k, dy * k + P * f * b.mass * 0.35f, dz * k, zeroR)
            hit++
        }
        burst(p, 0xFFB020, 26, 8f)
        ringPulse = 1f; shake = 0.28f
        sfx.play(3, 0.7f, panOf(p.x, p.z)); vibrate(28)
        Sim.toast("Взрыв: задето $hit тел"); dirty = true
    }

    private fun paint(b: Body) {
        pushUndo(false)
        b.color = nextColor(); b.material = Sim.material
        b.friction = Materials.friction(b.material, Sim.friction)
        b.rest = Materials.rest(b.material, Sim.restitution)
        if (!b.frozen) b.setMass(max(0.05f, Sim.density * b.size * b.size * b.size *
                ShapeKit.VOL[b.type] * Materials.DENSITY[b.material]))
        b.wake()
        burst(b.pos, b.color, 8, 2.4f)
        sfx.play(1, 0.3f, panOf(b.pos.x, b.pos.z)); dirty = true
    }

    private fun freeze(b: Body) {
        pushUndo(false)
        b.frozen = !b.frozen
        if (b.frozen) { b.invMass = 0f; b.vel.zero(); b.ang.zero(); b.invLocalI.zero() }
        else { b.setMass(b.mass); b.wake() }
        b.updateWorld()
        sfx.play(5, 0.3f, 0f, if (b.frozen) 0.8f else 1.4f)
        Sim.toast(if (b.frozen) "Тело закреплено" else "Тело освобождено"); dirty = true
    }

    private fun linkClick(b: Body) {
        val s = linkSel
        if (s == null) { linkSel = b; sfx.play(4, 0.25f, 0f); Sim.toast("Выбери второе тело"); return }
        if (s === b) { linkSel = null; return }
        pushUndo(false)
        if (world.links.size < 64) {
            world.links.add(Link(s, b, Sim.linkKind, s.pos.dist(b.pos)))
            s.wake(); b.wake()
            sfx.play(5, 0.35f, 0f, 1.2f)
            Sim.toast(if (Sim.linkKind == 0) "Стержень создан" else "Пружина создана")
        } else Sim.toast("Лимит связей")
        linkSel = null; dirty = true
    }

    private fun poke(b: Body, p: V3, x: Float, y: Float) {
        ray(x, y, tmpV2)
        pushUndo(true)
        val m = b.mass
        b.wake()
        tmpV.set(p).sub(b.pos)
        b.applyImpulse(rayDx * m * 7f, rayDy * m * 7f + m * 1.6f, rayDz * m * 7f, tmpV)
        burst(p, b.color, 8, 3.2f)
        sfx.play(0, 0.5f, panOf(p.x, p.z), 1.2f); vibrate(12); dirty = true
    }

    fun clearWorld() {
        if (world.bodies.isEmpty()) { Sim.toast("Мир уже пуст"); return }
        pushUndo(false)
        val n = world.bodies.size
        grabbed = null; holding = false; linkSel = null
        world.reset()
        world.setFlat(Sim.flat)
        ringPulse = 1f
        sfx.play(3, 0.35f, 0f, 1.8f)
        Sim.toast("Мир очищен · $n тел", true); dirty = true
    }

    fun scene(key: String) {
        pushUndo(false)
        grabbed = null; holding = false; linkSel = null
        Scenes.build(world, key)
        world.setFlat(Sim.flat)
        Sim.gravity = world.gravity
        Sim.toast("Сцена: " + Scenes.NAMES[Scenes.KEYS.indexOf(key).coerceAtLeast(0)])
        dirty = true
    }

    fun undo() {
        if (undoStack.isEmpty()) { Sim.toast("Нечего отменять"); return }
        redoStack.addLast(serialize())
        deserialize(undoStack.removeLast())
        sfx.play(5, 0.3f, 0f, 0.7f); Sim.toast("Отменено"); dirty = true
    }

    fun redo() {
        if (redoStack.isEmpty()) { Sim.toast("Нечего возвращать"); return }
        undoStack.addLast(serialize())
        deserialize(redoStack.removeLast())
        sfx.play(5, 0.3f, 0f, 1.3f); Sim.toast("Возвращено"); dirty = true
    }

    private fun pushUndo(coalesce: Boolean) {
        val now = SystemClock.elapsedRealtime()
        if (coalesce && now - lastSpawnUndo < 300) { lastSpawnUndo = now; return }
        lastSpawnUndo = now
        undoStack.addLast(serialize())
        if (undoStack.size > 24) undoStack.removeFirst()
        redoStack.clear()
    }

    fun serialize(): String {
        val arr = JSONArray()
        for (b in world.bodies) {
            val o = JSONObject()
            o.put("i", b.id); o.put("t", b.type); o.put("s", b.size.toDouble())
            o.put("c", b.color); o.put("m", b.material); o.put("f", b.frozen)
            o.put("p", JSONArray(listOf(b.pos.x.toDouble(), b.pos.y.toDouble(), b.pos.z.toDouble())))
            o.put("q", JSONArray(listOf(b.quat.x.toDouble(), b.quat.y.toDouble(), b.quat.z.toDouble(), b.quat.w.toDouble())))
            o.put("v", JSONArray(listOf(b.vel.x.toDouble(), b.vel.y.toDouble(), b.vel.z.toDouble())))
            arr.put(o)
        }
        val ls = JSONArray()
        for (l in world.links) {
            val o = JSONObject()
            o.put("a", l.a.id); o.put("b", l.b.id); o.put("k", l.kind); o.put("r", l.rest.toDouble())
            ls.put(o)
        }
        val root = JSONObject()
        root.put("v", 2); root.put("b", arr); root.put("l", ls); root.put("g", world.gravity.toDouble())
        return root.toString()
    }

    fun deserialize(json: String): Boolean = try {
        val root = JSONObject(json)
        if (root.optInt("v") != 2) false
        else {
            grabbed = null; holding = false; linkSel = null
            world.reset()
            val arr = root.getJSONArray("b")
            val map = HashMap<Int, Body>()
            for (i in 0 until minOf(arr.length(), World.MAX_BODIES)) {
                val o = arr.getJSONObject(i)
                val p = o.getJSONArray("p"); val q = o.getJSONArray("q"); val v = o.getJSONArray("v")
                val qq = Quat(q.getDouble(0).toFloat(), q.getDouble(1).toFloat(),
                    q.getDouble(2).toFloat(), q.getDouble(3).toFloat())
                val b = world.add(o.getInt("t"), o.getDouble("s").toFloat(), o.getInt("c"), o.getInt("m"),
                    p.getDouble(0).toFloat(), p.getDouble(1).toFloat(), p.getDouble(2).toFloat(),
                    v.getDouble(0).toFloat(), v.getDouble(1).toFloat(), v.getDouble(2).toFloat(),
                    qq, o.optBoolean("f"), o.optInt("i", -1))
                map[b.id] = b
            }
            val ls = root.optJSONArray("l")
            if (ls != null) for (i in 0 until minOf(ls.length(), 64)) {
                val o = ls.getJSONObject(i)
                val a = map[o.getInt("a")]; val b = map[o.getInt("b")]
                if (a != null && b != null) world.links.add(Link(a, b, o.getInt("k"), o.getDouble("r").toFloat()))
            }
            world.gravity = root.optDouble("g", 9.8).toFloat()
            Sim.gravity = world.gravity
            world.refreshMaterials()
            true
        }
    } catch (e: Exception) { false }

    private fun panOf(x: Float, z: Float): Float =
        clampF(((x - eye.x) * right.x + (z - eye.z) * right.z) / 18f, -1f, 1f)

    private fun onImpact(b: Body, speed: Float, x: Float, y: Float, z: Float) {
        val now = SystemClock.elapsedRealtime()
        if (speed > 2.4f) {
            tmpV.set(x, y, z)
            burst(tmpV, b.color, min(9, 3 + speed.toInt()), 1.5f + speed * 0.22f)
        }
        if (now - lastSound > 45 && now - b.lastSound > 110) {
            lastSound = now; b.lastSound = now
            sfx.play(0, clampF((speed - 1.6f) / 12f, 0.06f, 1f), panOf(x, z), 1.25f - b.size * 0.25f)
            if (speed > 7f && now - lastHap > 140) { lastHap = now; vibrate(min(30, (speed * 2f).toInt())) }
        }
    }

    private fun burst(p: V3, col: Int, n: Int, pw: Float) {
        val r = (((col shr 16) and 255) / 255f).pow(2.2f)
        val g = (((col shr 8) and 255) / 255f).pow(2.2f)
        val b = ((col and 255) / 255f).pow(2.2f)
        for (k in 0 until n) {
            val i = pCur++ % PCAP
            pData[i * 8] = p.x; pData[i * 8 + 1] = p.y; pData[i * 8 + 2] = p.z
            pData[i * 8 + 3] = r; pData[i * 8 + 4] = g; pData[i * 8 + 5] = b
            pData[i * 8 + 6] = 0.16f + Math.random().toFloat() * 0.1f
            val th = Math.random().toFloat() * 6.283f
            val ph = 0.15f + Math.random().toFloat() * 1.2f
            val sp = 0.8f + Math.random().toFloat() * pw
            pVel[i * 3] = cos(th) * sin(ph) * sp
            pVel[i * 3 + 1] = cos(ph) * sp + 1f
            pVel[i * 3 + 2] = sin(th) * sin(ph) * sp
            pTtl[i] = 0.28f + Math.random().toFloat() * 0.32f
            pLife[i] = pTtl[i]
        }
    }

    private fun trail(p: V3, col: Int, size: Float = 0.13f) {
        val i = pCur++ % PCAP
        pData[i * 8] = p.x; pData[i * 8 + 1] = p.y; pData[i * 8 + 2] = p.z
        pData[i * 8 + 3] = (((col shr 16) and 255) / 255f).pow(2.2f) * 0.7f
        pData[i * 8 + 4] = (((col shr 8) and 255) / 255f).pow(2.2f) * 0.7f
        pData[i * 8 + 5] = ((col and 255) / 255f).pow(2.2f) * 0.7f
        pData[i * 8 + 6] = size
        pVel[i * 3] = 0f; pVel[i * 3 + 1] = 0f; pVel[i * 3 + 2] = 0f
        pTtl[i] = 0.3f; pLife[i] = 0.3f
    }

    private fun updateParticles(dt: Float) {
        for (i in 0 until PCAP) {
            if (pLife[i] <= 0f) { pData[i * 8 + 7] = 0f; continue }
            pLife[i] -= dt
            if (pLife[i] <= 0f) { pData[i * 8 + 7] = 0f; continue }
            pVel[i * 3 + 1] -= 9f * dt
            pData[i * 8] += pVel[i * 3] * dt
            pData[i * 8 + 1] += pVel[i * 3 + 1] * dt
            pData[i * 8 + 2] += pVel[i * 3 + 2] * dt
            if (pData[i * 8 + 1] < 0.03f) {
                pData[i * 8 + 1] = 0.03f
                pVel[i * 3 + 1] *= -0.4f
                pVel[i * 3] *= 0.7f
                pVel[i * 3 + 2] *= 0.7f
            }
            pData[i * 8 + 7] = pLife[i] / pTtl[i]
        }
    }

    override fun onDrawFrame(gl: GL10?) {
        val now = SystemClock.elapsedRealtimeNanos()
        val dt = min((now - last) / 1e9f, 0.05f)
        last = now; frameNo++
        frames++; acc += dt
        if (acc >= 0.5f) { fpsNow = (frames / acc).toInt(); frames = 0; acc = 0f; publishStats(); autoQuality() }
        if (Sim.quality != lastQuality) rebuild()

        var n = 0
        while (n < 24) { val c = Sim.cmds.poll() ?: break; c(); n++ }

        if (Sim.flat != lastFlat) {
            lastFlat = Sim.flat
            world.setFlat(Sim.flat)
            if (Sim.flat) {
                yawT = (Math.PI / 2).toFloat(); pitchT = 0.10f; distT = 30f; targetT.set(0f, 5f, 0f)
                Sim.toast("Плоский режим: тела выровнены по одной плоскости")
            } else {
                pitchT = 0.60f; distT = 25f; targetT.set(0f, 1.6f, 0f)
                Sim.toast("Объёмный режим")
            }
            dirty = true
        }

        world.gravity = Sim.gravity
        world.globalFriction = Sim.friction
        world.globalRest = Sim.restitution
        world.density = Sim.density

        grabbed?.let { g ->
            val dx = grabTarget.x - grabSmooth.x
            val dy = grabTarget.y - grabSmooth.y
            val dz = grabTarget.z - grabSmooth.z
            val d = sqrt(dx * dx + dy * dy + dz * dz)
            val step = GRAB_SLEW * dt
            if (d > step && d > 1e-5f) {
                val s = step / d
                grabSmooth.x += dx * s; grabSmooth.y += dy * s; grabSmooth.z += dz * s
            } else grabSmooth.set(grabTarget)

            g.quat.rotate(grabLocal, tmpV)
            tmpV2.set(grabSmooth).sub(tmpV)
            tmpV.set(tmpV2).sub(g.pos).scl(14f)
            val sp = tmpV.len(); if (sp > GRAB_VEL_MAX) tmpV.scl(GRAB_VEL_MAX / sp)
            g.vel.set(tmpV)
            val aw = g.ang.len(); if (aw > DRAG_ANG_MAX) g.ang.scl(DRAG_ANG_MAX / aw)
            g.wake()
        }

        if (magnetActive && !Sim.paused) {
            val R = Sim.magnetR; val P = Sim.magnetP
            var pulled = 0
            for (b in world.bodies) {
                if (b.invMass == 0f) continue
                val dx = magnetPoint.x - b.pos.x
                val dy = magnetPoint.y - b.pos.y
                val dz = magnetPoint.z - b.pos.z
                val d = sqrt(dx * dx + dy * dy + dz * dz)
                if (d > R || d < 0.08f) continue
                val f = P * (1f - d / R) * dt
                b.wake()
                b.vel.x += dx / d * f; b.vel.y += dy / d * f + f * 0.22f; b.vel.z += dz / d * f
                b.vel.scl(0.985f); b.ang.scl(0.97f)
                pulled++
                if (frameNo % 3 == 0) trail(b.pos, b.color, 0.1f)
            }
            previewPulse += dt * 3f
            if (frameNo % 6 == 0 && pulled > 0) sfx.play(4, 0.06f, panOf(magnetPoint.x, magnetPoint.z), 0.6f)
            ringPulse = max(ringPulse, 0.25f)
        }

        if (!Sim.paused) {
            val t0 = SystemClock.elapsedRealtimeNanos()
            world.step(dt * Sim.timeScale)
            physMs = physMs * 0.85f + (SystemClock.elapsedRealtimeNanos() - t0) / 1e6f * 0.15f
        }

        idleTime += dt
        if (Sim.spin && idleTime > 3f && !interacting && !Sim.flat) yawT += dt * 0.06f
        val k = 1f - exp(-dt * 12f)
        yaw += (yawT - yaw) * k; pitch += (pitchT - pitch) * k; dist += (distT - dist) * k
        target.lerp(targetT, k)
        val cp = cos(pitch); val sp2 = sin(pitch)
        eye.set(target.x + cos(yaw) * cp * dist, target.y + sp2 * dist, target.z + sin(yaw) * cp * dist)
        fwd.set(target).sub(eye).norm()
        fwd.cross(worldUp, right); right.norm()
        right.cross(fwd, up); up.norm()
        computeAim()
        var ex = eye.x; var ey = eye.y
        if (shake > 0.001f) {
            shake *= exp(-dt * 7f)
            ex += (Math.random().toFloat() - 0.5f) * shake
            ey += (Math.random().toFloat() - 0.5f) * shake
        }
        M4.lookAt(view, ex, ey, eye.z, target.x, target.y, target.z)
        M4.mul(vp, proj, view)

        updateParticles(dt)
        ringPulse *= exp(-dt * 4f)
        buildInstances()
        buildLines()
        buildAim()
        render()

        saveTimer += dt
        if (dirty && saveTimer > 1.2f) {
            saveTimer = 0f; dirty = false
            lastSnapshot = serialize()
            Sim.pendingSave = lastSnapshot
        }
    }

    private fun publishStats() {
        var awake = 0
        for (b in world.bodies) if (!b.sleeping && b.invMass > 0f) awake++
        Sim.stats = Stats(fpsNow, world.bodies.size, awake, world.links.size, physMs, Sim.quality, holding)
    }

    private fun autoQuality() {
        if (!Sim.autoQ || interacting || holding || magnetActive) return
        if (fpsNow < 42) { lowRun++; hiRun = 0 } else if (fpsNow > 57) { hiRun++; lowRun = 0 }
        else { lowRun = 0; hiRun = 0 }
        if (lowRun >= 5 && Sim.quality > 0) {
            Sim.quality--; autoCap = Sim.quality; lowRun = 0; rebuild()
            Sim.toast("Качество снижено ради плавности")
        } else if (hiRun >= 14 && Sim.quality < autoCap) { Sim.quality++; hiRun = 0; rebuild() }
    }

    private fun lin(hex: Int, out: FloatArray, o: Int) {
        out[o] = (((hex shr 16) and 255) / 255f).pow(2.2f)
        out[o + 1] = (((hex shr 8) and 255) / 255f).pow(2.2f)
        out[o + 2] = ((hex and 255) / 255f).pow(2.2f)
    }

    private fun buildInstances() {
        for (m in meshes) m.instances = 0
        for (b in world.bodies) {
            val m = meshes[ShapeKit.MESH[b.type]]
            if (m.instances >= m.capacity) continue
            val o = m.instances * 22
            M4.compose(model, b.pos, b.quat, b.sx, b.sy, b.sz)
            System.arraycopy(model, 0, m.data, o, 16)
            var col = b.color
            if (b.frozen) {
                val r = (((col shr 16) and 255) * 0.5f + 0x8E * 0.5f).toInt()
                val g = (((col shr 8) and 255) * 0.5f + 0xA3 * 0.5f).toInt()
                val bl = ((col and 255) * 0.5f + 0xC8 * 0.5f).toInt()
                col = (r shl 16) or (g shl 8) or bl
            }
            lin(col, m.data, o + 16)
            m.data[o + 19] = Materials.ROUGH[b.material]
            m.data[o + 20] = Materials.METALNESS[b.material]
            m.data[o + 21] = if (b.frozen) 0.02f else 0.05f
            m.instances++
            if (Sim.trails && !Sim.paused && b.vel.len2() > 90f && frameNo % 2 == 0) trail(b.pos, b.color)
        }
        for (m in meshes) m.upload()

        floorMesh.instances = 1
        M4.compose(model, zeroR, IDENT, 1f, 1f, 1f)
        System.arraycopy(model, 0, floorMesh.data, 0, 16)
        floorMesh.data[16] = 1f; floorMesh.data[17] = 1f; floorMesh.data[18] = 1f
        floorMesh.data[19] = 0.55f; floorMesh.data[20] = 0.3f; floorMesh.data[21] = 0f
        floorMesh.upload()

        val pal = Palettes.ALL[Sim.theme.coerceIn(0, Palettes.ALL.size - 1)]
        ringMesh.instances = 1
        M4.compose(model, RING_POS, IDENT, 1f, 1f, 1f)
        System.arraycopy(model, 0, ringMesh.data, 0, 16)
        System.arraycopy(pal.a2, 0, ringMesh.data, 16, 3)
        ringMesh.data[19] = 0.4f; ringMesh.data[20] = 0f; ringMesh.data[21] = 1.6f + ringPulse * 3.5f
        ringMesh.upload()

        ring2Mesh.instances = 1
        M4.compose(model, RING2_POS, IDENT, 1f, 1f, 1f)
        System.arraycopy(model, 0, ring2Mesh.data, 0, 16)
        System.arraycopy(pal.a1, 0, ring2Mesh.data, 16, 3)
        ring2Mesh.data[19] = 0.4f; ring2Mesh.data[20] = 0f; ring2Mesh.data[21] = 1.1f
        ring2Mesh.upload()
    }

    private fun buildLines() {
        lineCount = 0
        for (l in world.links) {
            if (lineCount >= 64) break
            val o = lineCount * 12
            lineData[o] = l.a.pos.x; lineData[o + 1] = l.a.pos.y; lineData[o + 2] = l.a.pos.z
            lineData[o + 6] = l.b.pos.x; lineData[o + 7] = l.b.pos.y; lineData[o + 8] = l.b.pos.z
            val col = if (l.kind == 0) 0x22D3EE else 0xA3E635
            for (k in 0..1) {
                lineData[o + 3 + k * 6] = (((col shr 16) and 255) / 255f)
                lineData[o + 4 + k * 6] = (((col shr 8) and 255) / 255f)
                lineData[o + 5 + k * 6] = ((col and 255) / 255f)
            }
            lineCount++
        }
    }

    private fun buildAim() {
        aimCount = 0
        if (Sim.tool != Sim.T_THROW || holding) return
        throwOrigin(tmpV)
        var px = tmpV.x; var py = tmpV.y; var pz = tmpV.z
        var vx = aimD.x * Sim.speed; var vy = aimD.y * Sim.speed; var vz = aimD.z * Sim.speed
        val sdt = 0.035f
        for (i in 0 until 64) {
            val o = i * 8
            aimData[o] = px; aimData[o + 1] = py; aimData[o + 2] = pz
            aimData[o + 3] = 0.35f; aimData[o + 4] = 0.85f; aimData[o + 5] = 1f
            aimData[o + 6] = 0.1f; aimData[o + 7] = 0.8f - i * 0.008f
            aimCount++
            px += vx * sdt; py += vy * sdt; pz += vz * sdt; vy -= Sim.gravity * sdt
            if (py < 0.05f || sqrt(px * px + pz * pz) > 15f || py > 25f) break
        }
    }

    private fun setCommon(p: Prog, pal: Palette, mode: Float) {
        p.m4("uVP", vp); p.m4("uLightVP", lightVP)
        p.v3("uCam", eye.x, eye.y, eye.z)
        val kl = 1f / sqrt(16f * 16f + 27f * 27f + 12f * 12f)
        p.v3("uKeyDir", 16f * kl, 27f * kl, 12f * kl)
        p.v3("uKeyCol", pal.key[0], pal.key[1], pal.key[2])
        p.v3("uRimACol", pal.a3[0], pal.a3[1], pal.a3[2])
        p.v3("uRimBCol", pal.a2[0], pal.a2[1], pal.a2[2])
        p.v3("uRimAPos", -17f, 9f, -14f)
        p.v3("uRimBPos", 15f, 7f, -12f)
        p.v3("uFogCol", pal.fog[0], pal.fog[1], pal.fog[2])
        p.v3("uSkyA", pal.skyA[0], pal.skyA[1], pal.skyA[2])
        p.v3("uSkyB", pal.skyB[0], pal.skyB[1], pal.skyB[2])
        p.v3("uSkyC", pal.skyC[0], pal.skyC[1], pal.skyC[2])
        p.v3("uGridCol", pal.grid[0], pal.grid[1], pal.grid[2])
        p.v3("uFloorA", pal.floorA[0], pal.floorA[1], pal.floorA[2])
        p.v3("uFloorB", pal.floorB[0], pal.floorB[1], pal.floorB[2])
        p.f("uFog", 0.016f); p.f("uMode", mode)
        p.f("uGridOn", if (Sim.grid) 1f else 0f)
        p.f("uShadowOn", if (Sim.quality > 0) 1f else 0f)
        p.v2("uTexel", 1f / (shadowFbo?.w ?: 1024), 1f / (shadowFbo?.h ?: 1024))
        p.i("uShadow", 0)
    }

    private fun drawHalo(b: Body, scale: Float, color: Int, intensity: Float) {
        val m = haloMeshes[ShapeKit.MESH[b.type]]
        m.instances = 1
        M4.compose(model, b.pos, b.quat, b.sx * scale, b.sy * scale, b.sz * scale)
        System.arraycopy(model, 0, m.data, 0, 16)
        lin(color, m.data, 16)
        m.data[19] = 0.3f; m.data[20] = 0f; m.data[21] = intensity
        m.upload(); m.draw()
    }

    private fun drawRingAt(x: Float, y: Float, z: Float, radius: Float, color: Int, intensity: Float) {
        previewRing.instances = 1
        tmpV.set(x, y, z)
        M4.compose(model, tmpV, IDENT, radius, radius, radius)
        System.arraycopy(model, 0, previewRing.data, 0, 16)
        lin(color, previewRing.data, 16)
        previewRing.data[19] = 0.4f; previewRing.data[20] = 0f; previewRing.data[21] = intensity
        previewRing.upload(); previewRing.draw()
    }

    private fun render() {
        val pal = Palettes.ALL[Sim.theme.coerceIn(0, Palettes.ALL.size - 1)]
        GL.glActiveTexture(GL.GL_TEXTURE0)
        GL.glBindTexture(GL.GL_TEXTURE_2D, shadowFbo?.depthId ?: 0)

        if (Sim.quality > 0) shadowFbo?.let { sf ->
            sf.bind()
            GL.glClear(GL.GL_DEPTH_BUFFER_BIT)
            GL.glEnable(GL.GL_DEPTH_TEST); GL.glDepthMask(true); GL.glDisable(GL.GL_CULL_FACE)
            depthProg.use(); depthProg.m4("uLightVP", lightVP)
            for (m in meshes) m.draw()
            GL.glEnable(GL.GL_CULL_FACE)
        }

        val tf = if (postOk) sceneFbo else null
        if (tf != null) tf.bind() else { GL.glBindFramebuffer(GL.GL_FRAMEBUFFER, 0); GL.glViewport(0, 0, w, h) }
        GL.glClearColor(pal.fog[0], pal.fog[1], pal.fog[2], 1f)
        GL.glClear(GL.GL_COLOR_BUFFER_BIT or GL.GL_DEPTH_BUFFER_BIT)

        GL.glDisable(GL.GL_DEPTH_TEST); GL.glDepthMask(false)
        GL.glBindVertexArray(emptyVao)
        skyProg.use()
        skyProg.v3("uSkyA", pal.skyA[0], pal.skyA[1], pal.skyA[2])
        skyProg.v3("uSkyB", pal.skyB[0], pal.skyB[1], pal.skyB[2])
        skyProg.v3("uSkyC", pal.skyC[0], pal.skyC[1], pal.skyC[2])
        skyProg.v3("uGlow", pal.glow[0], pal.glow[1], pal.glow[2])
        skyProg.v3("uAccent", pal.a1[0], pal.a1[1], pal.a1[2])
        skyProg.f("uTime", SystemClock.elapsedRealtime() / 1000f)
        skyProg.f("uAspect", w.toFloat() / h)
        GL.glDrawArrays(GL.GL_TRIANGLES, 0, 3)
        GL.glEnable(GL.GL_DEPTH_TEST); GL.glDepthMask(true)

        bodyProg.use()
        setCommon(bodyProg, pal, 2f)
        floorMesh.draw()
        setCommon(bodyProg, pal, 0f)
        for (m in meshes) m.draw()
        ringMesh.draw(); ring2Mesh.draw()

        GL.glEnable(GL.GL_BLEND); GL.glBlendFunc(GL.GL_ONE, GL.GL_ONE); GL.glDepthMask(false)
        bodyProg.f("uMode", 1f)
        GL.glCullFace(GL.GL_FRONT)
        grabbed?.let { if (world.bodies.contains(it)) drawHalo(it, 1.1f, it.color, 0.5f) }
        linkSel?.let { if (world.bodies.contains(it)) drawHalo(it, 1.2f, 0xA3E635, 0.6f) }
        GL.glCullFace(GL.GL_BACK); GL.glDisable(GL.GL_CULL_FACE)
        when (previewMode) {
            1 -> drawRingAt(previewPos.x, max(previewPos.y, 0.07f), previewPos.z, Sim.blastR, 0xFFB020, 0.9f)
            2 -> drawRingAt(previewPos.x, max(previewPos.y, 0.07f), previewPos.z,
                Sim.magnetR * (0.94f + 0.06f * sin(previewPulse)), 0xA3E635, 1.1f)
            3 -> drawRingAt(previewPos.x, 0.07f, previewPos.z, 0.9f, 0x22D3EE, 0.8f)
        }
        if (Sim.gravity < -0.05f) {
            val cp = 0.7f + 0.3f * sin(frameNo * 0.05f)
            drawRingAt(0f, 25.5f, 0f, 14.6f, 0xFFB020, cp)
            drawRingAt(0f, 25.5f, 0f, 9f, 0xFFB020, cp * 0.45f)
        }
        GL.glEnable(GL.GL_CULL_FACE)

        if (lineCount > 0) {
            lineProg.use(); lineProg.m4("uVP", vp)
            GL.glBindVertexArray(lineVao)
            GL.glBindBuffer(GL.GL_ARRAY_BUFFER, lineBuf)
            lineFloat.clear(); lineFloat.put(lineData, 0, lineCount * 12); lineFloat.position(0)
            GL.glBufferSubData(GL.GL_ARRAY_BUFFER, 0, lineCount * 48, lineFloat)
            GL.glEnableVertexAttribArray(0); GL.glVertexAttribPointer(0, 3, GL.GL_FLOAT, false, 24, 0)
            GL.glEnableVertexAttribArray(1); GL.glVertexAttribPointer(1, 3, GL.GL_FLOAT, false, 24, 12)
            GL.glDrawArrays(GL.GL_LINES, 0, lineCount * 2)
        }
        pointProg.use(); pointProg.m4("uVP", vp); pointProg.f("uScale", h * 0.55f)
        GL.glBindVertexArray(pVao); bindPointAttribs(pBuf)
        pFloat.clear(); pFloat.put(pData); pFloat.position(0)
        GL.glBufferSubData(GL.GL_ARRAY_BUFFER, 0, PCAP * 32, pFloat)
        GL.glDrawArrays(GL.GL_POINTS, 0, PCAP)
        if (aimCount > 0) {
            GL.glBindVertexArray(aimVao); bindPointAttribs(aimBuf)
            aimFloat.clear(); aimFloat.put(aimData, 0, aimCount * 8); aimFloat.position(0)
            GL.glBufferSubData(GL.GL_ARRAY_BUFFER, 0, aimCount * 32, aimFloat)
            GL.glDrawArrays(GL.GL_POINTS, 0, aimCount)
        }
        GL.glDisable(GL.GL_BLEND); GL.glDepthMask(true)

        if (!postOk) return
        val sf = sceneFbo!!; val ba = bloomA!!; val bb = bloomB!!
        GL.glDisable(GL.GL_DEPTH_TEST)
        GL.glBindVertexArray(emptyVao)
        val bloomOn = Sim.quality == 2
        if (bloomOn) {
            ba.bind()
            brightProg.use(); brightProg.i("uTex", 0); brightProg.f("uThresh", 0.72f)
            GL.glActiveTexture(GL.GL_TEXTURE0); GL.glBindTexture(GL.GL_TEXTURE_2D, sf.color)
            GL.glDrawArrays(GL.GL_TRIANGLES, 0, 3)
            blurProg.use(); blurProg.i("uTex", 0)
            bb.bind(); GL.glBindTexture(GL.GL_TEXTURE_2D, ba.color)
            blurProg.v2("uDir", 1f / ba.w, 0f); GL.glDrawArrays(GL.GL_TRIANGLES, 0, 3)
            ba.bind(); GL.glBindTexture(GL.GL_TEXTURE_2D, bb.color)
            blurProg.v2("uDir", 0f, 1f / ba.h); GL.glDrawArrays(GL.GL_TRIANGLES, 0, 3)
        }
        GL.glBindFramebuffer(GL.GL_FRAMEBUFFER, 0)
        GL.glViewport(0, 0, w, h)
        compProg.use()
        compProg.i("uScene", 0); compProg.i("uBloom", 1)
        compProg.f("uStrength", 0.62f); compProg.f("uBloomOn", if (bloomOn) 1f else 0f)
        compProg.f("uTime", SystemClock.elapsedRealtime() / 1000f)
        compProg.v2("uRes", w.toFloat(), h.toFloat())
        GL.glActiveTexture(GL.GL_TEXTURE0); GL.glBindTexture(GL.GL_TEXTURE_2D, sf.color)
        GL.glActiveTexture(GL.GL_TEXTURE1); GL.glBindTexture(GL.GL_TEXTURE_2D, ba.color)
        GL.glDrawArrays(GL.GL_TRIANGLES, 0, 3)
        GL.glActiveTexture(GL.GL_TEXTURE0)
        GL.glEnable(GL.GL_DEPTH_TEST)
    }

    companion object {
        private val IDENT = Quat()
        private val RING_POS = V3(0f, 0.06f, 0f)
        private val RING2_POS = V3(0f, 0.04f, 0f)
        private const val GRAB_SLEW = 30f
        private const val GRAB_VEL_MAX = 18f
        private const val RELEASE_MAX = 12f
        private const val RELEASE_ANG = 5f
        private const val DRAG_ANG_MAX = 4f
    }
}
