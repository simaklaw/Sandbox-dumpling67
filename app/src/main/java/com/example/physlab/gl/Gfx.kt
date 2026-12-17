package com.example.physlab.gl

import android.opengl.GLES30 as GL
import android.util.Log
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

class Prog(vs: String, fs: String, val name: String) {
    val id: Int
    private val locs = HashMap<String, Int>()

    init {
        val v = compile(GL.GL_VERTEX_SHADER, vs)
        val f = compile(GL.GL_FRAGMENT_SHADER, fs)
        id = GL.glCreateProgram()
        GL.glAttachShader(id, v); GL.glAttachShader(id, f)
        GL.glLinkProgram(id)
        val st = IntArray(1)
        GL.glGetProgramiv(id, GL.GL_LINK_STATUS, st, 0)
        if (st[0] == 0) Log.e("GL", "link $name: " + GL.glGetProgramInfoLog(id))
        GL.glDeleteShader(v); GL.glDeleteShader(f)
    }

    private fun compile(type: Int, src: String): Int {
        val s = GL.glCreateShader(type)
        GL.glShaderSource(s, src); GL.glCompileShader(s)
        val st = IntArray(1)
        GL.glGetShaderiv(s, GL.GL_COMPILE_STATUS, st, 0)
        if (st[0] == 0) Log.e("GL", "compile $name: " + GL.glGetShaderInfoLog(s))
        return s
    }

    fun use() = GL.glUseProgram(id)
    private fun loc(n: String): Int = locs.getOrPut(n) { GL.glGetUniformLocation(id, n) }
    fun f(n: String, v: Float) { val l = loc(n); if (l >= 0) GL.glUniform1f(l, v) }
    fun i(n: String, v: Int) { val l = loc(n); if (l >= 0) GL.glUniform1i(l, v) }
    fun v2(n: String, a: Float, b: Float) { val l = loc(n); if (l >= 0) GL.glUniform2f(l, a, b) }
    fun v3(n: String, a: Float, b: Float, c: Float) { val l = loc(n); if (l >= 0) GL.glUniform3f(l, a, b, c) }
    fun m4(n: String, m: FloatArray) { val l = loc(n); if (l >= 0) GL.glUniformMatrix4fv(l, 1, false, m, 0) }
}

class Mesh(verts: FloatArray, idx: ShortArray, val capacity: Int) {
    val vao: Int
    private val instanceBuf: Int
    val count = idx.size
    val data = FloatArray(capacity * 22)
    private val buf: FloatBuffer
    var instances = 0

    init {
        val vb = ByteBuffer.allocateDirect(verts.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
        vb.put(verts).position(0)
        val ib = ByteBuffer.allocateDirect(idx.size * 2).order(ByteOrder.nativeOrder()).asShortBuffer()
        ib.put(idx).position(0)
        val ids = IntArray(1)
        GL.glGenVertexArrays(1, ids, 0); vao = ids[0]
        GL.glBindVertexArray(vao)
        val bufs = IntArray(2)
        GL.glGenBuffers(2, bufs, 0)
        GL.glBindBuffer(GL.GL_ARRAY_BUFFER, bufs[0])
        GL.glBufferData(GL.GL_ARRAY_BUFFER, verts.size * 4, vb, GL.GL_STATIC_DRAW)
        GL.glEnableVertexAttribArray(0); GL.glVertexAttribPointer(0, 3, GL.GL_FLOAT, false, 24, 0)
        GL.glEnableVertexAttribArray(1); GL.glVertexAttribPointer(1, 3, GL.GL_FLOAT, false, 24, 12)
        GL.glBindBuffer(GL.GL_ELEMENT_ARRAY_BUFFER, bufs[1])
        GL.glBufferData(GL.GL_ELEMENT_ARRAY_BUFFER, idx.size * 2, ib, GL.GL_STATIC_DRAW)
        instanceBuf = IntArray(1).also { GL.glGenBuffers(1, it, 0) }[0]
        GL.glBindBuffer(GL.GL_ARRAY_BUFFER, instanceBuf)
        GL.glBufferData(GL.GL_ARRAY_BUFFER, capacity * 88, null, GL.GL_DYNAMIC_DRAW)
        for (i in 0..3) {
            val l = 2 + i
            GL.glEnableVertexAttribArray(l)
            GL.glVertexAttribPointer(l, 4, GL.GL_FLOAT, false, 88, i * 16)
            GL.glVertexAttribDivisor(l, 1)
        }
        GL.glEnableVertexAttribArray(6); GL.glVertexAttribPointer(6, 3, GL.GL_FLOAT, false, 88, 64)
        GL.glVertexAttribDivisor(6, 1)
        GL.glEnableVertexAttribArray(7); GL.glVertexAttribPointer(7, 3, GL.GL_FLOAT, false, 88, 76)
        GL.glVertexAttribDivisor(7, 1)
        GL.glBindVertexArray(0)
        buf = ByteBuffer.allocateDirect(capacity * 88).order(ByteOrder.nativeOrder()).asFloatBuffer()
    }

    fun upload() {
        if (instances <= 0) return
        buf.clear(); buf.put(data, 0, instances * 22); buf.position(0)
        GL.glBindBuffer(GL.GL_ARRAY_BUFFER, instanceBuf)
        GL.glBufferSubData(GL.GL_ARRAY_BUFFER, 0, instances * 88, buf)
    }

    fun draw() {
        if (instances <= 0) return
        GL.glBindVertexArray(vao)
        GL.glDrawElementsInstanced(GL.GL_TRIANGLES, count, GL.GL_UNSIGNED_SHORT, 0, instances)
    }
}

class Fbo(var w: Int, var h: Int, val depth: Boolean, val depthTex: Boolean) {
    var fbo = 0; var color = 0; var depthId = 0
    var ok = false

    fun build() {
        destroy()
        val ids = IntArray(1)
        GL.glGenFramebuffers(1, ids, 0); fbo = ids[0]
        GL.glBindFramebuffer(GL.GL_FRAMEBUFFER, fbo)
        if (!depthTex) {
            val t = IntArray(1); GL.glGenTextures(1, t, 0); color = t[0]
            GL.glBindTexture(GL.GL_TEXTURE_2D, color)
            GL.glTexImage2D(GL.GL_TEXTURE_2D, 0, GL.GL_RGBA8, w, h, 0, GL.GL_RGBA, GL.GL_UNSIGNED_BYTE, null)
            GL.glTexParameteri(GL.GL_TEXTURE_2D, GL.GL_TEXTURE_MIN_FILTER, GL.GL_LINEAR)
            GL.glTexParameteri(GL.GL_TEXTURE_2D, GL.GL_TEXTURE_MAG_FILTER, GL.GL_LINEAR)
            GL.glTexParameteri(GL.GL_TEXTURE_2D, GL.GL_TEXTURE_WRAP_S, GL.GL_CLAMP_TO_EDGE)
            GL.glTexParameteri(GL.GL_TEXTURE_2D, GL.GL_TEXTURE_WRAP_T, GL.GL_CLAMP_TO_EDGE)
            GL.glFramebufferTexture2D(GL.GL_FRAMEBUFFER, GL.GL_COLOR_ATTACHMENT0, GL.GL_TEXTURE_2D, color, 0)
        }
        if (depth || depthTex) {
            if (depthTex) {
                val t = IntArray(1); GL.glGenTextures(1, t, 0); depthId = t[0]
                GL.glBindTexture(GL.GL_TEXTURE_2D, depthId)
                GL.glTexImage2D(GL.GL_TEXTURE_2D, 0, GL.GL_DEPTH_COMPONENT24, w, h, 0,
                    GL.GL_DEPTH_COMPONENT, GL.GL_UNSIGNED_INT, null)
                GL.glTexParameteri(GL.GL_TEXTURE_2D, GL.GL_TEXTURE_MIN_FILTER, GL.GL_NEAREST)
                GL.glTexParameteri(GL.GL_TEXTURE_2D, GL.GL_TEXTURE_MAG_FILTER, GL.GL_NEAREST)
                GL.glTexParameteri(GL.GL_TEXTURE_2D, GL.GL_TEXTURE_WRAP_S, GL.GL_CLAMP_TO_EDGE)
                GL.glTexParameteri(GL.GL_TEXTURE_2D, GL.GL_TEXTURE_WRAP_T, GL.GL_CLAMP_TO_EDGE)
                GL.glFramebufferTexture2D(GL.GL_FRAMEBUFFER, GL.GL_DEPTH_ATTACHMENT, GL.GL_TEXTURE_2D, depthId, 0)
                GL.glDrawBuffers(1, intArrayOf(GL.GL_NONE), 0)
            } else {
                val r = IntArray(1); GL.glGenRenderbuffers(1, r, 0); depthId = r[0]
                GL.glBindRenderbuffer(GL.GL_RENDERBUFFER, depthId)
                GL.glRenderbufferStorage(GL.GL_RENDERBUFFER, GL.GL_DEPTH_COMPONENT24, w, h)
                GL.glFramebufferRenderbuffer(GL.GL_FRAMEBUFFER, GL.GL_DEPTH_ATTACHMENT, GL.GL_RENDERBUFFER, depthId)
            }
        }
        ok = GL.glCheckFramebufferStatus(GL.GL_FRAMEBUFFER) == GL.GL_FRAMEBUFFER_COMPLETE
        if (!ok) Log.e("GL", "FBO incomplete ${w}x$h")
        GL.glBindFramebuffer(GL.GL_FRAMEBUFFER, 0)
    }

    fun destroy() {
        if (fbo != 0) GL.glDeleteFramebuffers(1, intArrayOf(fbo), 0)
        if (color != 0) GL.glDeleteTextures(1, intArrayOf(color), 0)
        if (depthId != 0) {
            if (depthTex) GL.glDeleteTextures(1, intArrayOf(depthId), 0)
            else GL.glDeleteRenderbuffers(1, intArrayOf(depthId), 0)
        }
        fbo = 0; color = 0; depthId = 0
    }

    fun bind() {
        GL.glBindFramebuffer(GL.GL_FRAMEBUFFER, fbo)
        GL.glViewport(0, 0, w, h)
    }
}

object MeshFactory {

    private fun pack(pos: FloatArray, nor: FloatArray): FloatArray {
        val out = FloatArray(pos.size * 2)
        for (i in pos.indices step 3) {
            val k = i / 3 * 6
            out[k] = pos[i]; out[k + 1] = pos[i + 1]; out[k + 2] = pos[i + 2]
            out[k + 3] = nor[i]; out[k + 4] = nor[i + 1]; out[k + 5] = nor[i + 2]
        }
        return out
    }

    fun sphere(r: Float, lat: Int, lon: Int, cap: Int = 160): Mesh {
        val p = ArrayList<Float>(); val n = ArrayList<Float>(); val ix = ArrayList<Short>()
        for (i in 0..lat) {
            val th = i * Math.PI.toFloat() / lat
            for (j in 0..lon) {
                val ph = j * 2f * Math.PI.toFloat() / lon
                val x = sin(th) * cos(ph); val y = cos(th); val z = sin(th) * sin(ph)
                p.add(x * r); p.add(y * r); p.add(z * r); n.add(x); n.add(y); n.add(z)
            }
        }
        for (i in 0 until lat) for (j in 0 until lon) {
            val a = (i * (lon + 1) + j).toShort(); val b = (a + lon + 1).toShort()
            ix.add(a); ix.add(b); ix.add((a + 1).toShort())
            ix.add((a + 1).toShort()); ix.add(b); ix.add((b + 1).toShort())
        }
        return Mesh(pack(p.toFloatArray(), n.toFloatArray()), ix.toShortArray(), cap)
    }

    fun box(cap: Int = 160): Mesh {
        val faces = arrayOf(
            floatArrayOf(0f, 0f, 1f) to floatArrayOf(-1f,-1f,1f, 1f,-1f,1f, 1f,1f,1f, -1f,1f,1f),
            floatArrayOf(0f, 0f, -1f) to floatArrayOf(1f,-1f,-1f, -1f,-1f,-1f, -1f,1f,-1f, 1f,1f,-1f),
            floatArrayOf(1f, 0f, 0f) to floatArrayOf(1f,-1f,1f, 1f,-1f,-1f, 1f,1f,-1f, 1f,1f,1f),
            floatArrayOf(-1f, 0f, 0f) to floatArrayOf(-1f,-1f,-1f, -1f,-1f,1f, -1f,1f,1f, -1f,1f,-1f),
            floatArrayOf(0f, 1f, 0f) to floatArrayOf(-1f,1f,1f, 1f,1f,1f, 1f,1f,-1f, -1f,1f,-1f),
            floatArrayOf(0f, -1f, 0f) to floatArrayOf(-1f,-1f,-1f, 1f,-1f,-1f, 1f,-1f,1f, -1f,-1f,1f)
        )
        val p = ArrayList<Float>(); val n = ArrayList<Float>(); val ix = ArrayList<Short>()
        var base = 0
        for ((nor, v) in faces) {
            for (i in v.indices step 3) {
                p.add(v[i] * 0.5f); p.add(v[i + 1] * 0.5f); p.add(v[i + 2] * 0.5f)
                n.add(nor[0]); n.add(nor[1]); n.add(nor[2])
            }
            ix.add(base.toShort()); ix.add((base + 1).toShort()); ix.add((base + 2).toShort())
            ix.add(base.toShort()); ix.add((base + 2).toShort()); ix.add((base + 3).toShort())
            base += 4
        }
        return Mesh(pack(p.toFloatArray(), n.toFloatArray()), ix.toShortArray(), cap)
    }

    fun prism(rTop: Float, rBot: Float, h: Float, seg: Int, cap: Int): Mesh {
        val p = ArrayList<Float>(); val n = ArrayList<Float>(); val ix = ArrayList<Short>()
        val hh = h * 0.5f
        fun vert(x: Float, y: Float, z: Float, nx: Float, ny: Float, nz: Float): Short {
            val i = (p.size / 3).toShort()
            p.add(x); p.add(y); p.add(z); n.add(nx); n.add(ny); n.add(nz)
            return i
        }
        val slope = (rBot - rTop) / h
        val l0 = sqrt(1f + slope * slope)
        for (i in 0 until seg) {
            val a0 = i * 2f * Math.PI.toFloat() / seg
            val a1 = (i + 1) * 2f * Math.PI.toFloat() / seg
            val c0 = cos(a0); val s0 = sin(a0); val c1 = cos(a1); val s1 = sin(a1)
            val v0 = vert(c0 * rBot, -hh, s0 * rBot, c0 / l0, slope / l0, s0 / l0)
            val v1 = vert(c1 * rBot, -hh, s1 * rBot, c1 / l0, slope / l0, s1 / l0)
            val v2 = vert(c1 * rTop, hh, s1 * rTop, c1 / l0, slope / l0, s1 / l0)
            val v3 = vert(c0 * rTop, hh, s0 * rTop, c0 / l0, slope / l0, s0 / l0)
            ix.add(v0); ix.add(v1); ix.add(v2)
            if (rTop > 1e-4f) { ix.add(v0); ix.add(v2); ix.add(v3) }
        }
        val cb = vert(0f, -hh, 0f, 0f, -1f, 0f)
        for (i in 0 until seg) {
            val a0 = i * 2f * Math.PI.toFloat() / seg
            val a1 = (i + 1) * 2f * Math.PI.toFloat() / seg
            val v0 = vert(cos(a0) * rBot, -hh, sin(a0) * rBot, 0f, -1f, 0f)
            val v1 = vert(cos(a1) * rBot, -hh, sin(a1) * rBot, 0f, -1f, 0f)
            ix.add(cb); ix.add(v1); ix.add(v0)
        }
        if (rTop > 1e-4f) {
            val ct = vert(0f, hh, 0f, 0f, 1f, 0f)
            for (i in 0 until seg) {
                val a0 = i * 2f * Math.PI.toFloat() / seg
                val a1 = (i + 1) * 2f * Math.PI.toFloat() / seg
                val v0 = vert(cos(a0) * rTop, hh, sin(a0) * rTop, 0f, 1f, 0f)
                val v1 = vert(cos(a1) * rTop, hh, sin(a1) * rTop, 0f, 1f, 0f)
                ix.add(ct); ix.add(v0); ix.add(v1)
            }
        }
        return Mesh(pack(p.toFloatArray(), n.toFloatArray()), ix.toShortArray(), cap)
    }

    fun pyramid(hb: Float, h: Float, cap: Int = 160): Mesh {
        val hh = h * 0.5f
        val base = arrayOf(
            floatArrayOf(-hb, -hh, -hb), floatArrayOf(hb, -hh, -hb),
            floatArrayOf(hb, -hh, hb), floatArrayOf(-hb, -hh, hb)
        )
        val apex = floatArrayOf(0f, hh, 0f)
        val p = ArrayList<Float>(); val n = ArrayList<Float>(); val ix = ArrayList<Short>()
        fun tri(a: FloatArray, b: FloatArray, c: FloatArray) {
            val ux = b[0]-a[0]; val uy = b[1]-a[1]; val uz = b[2]-a[2]
            val vx = c[0]-a[0]; val vy = c[1]-a[1]; val vz = c[2]-a[2]
            var nx = uy*vz-uz*vy; var ny = uz*vx-ux*vz; var nz = ux*vy-uy*vx
            val l = sqrt(nx*nx+ny*ny+nz*nz).coerceAtLeast(1e-6f)
            nx /= l; ny /= l; nz /= l
            val cx = (a[0]+b[0]+c[0])/3f; val cy = (a[1]+b[1]+c[1])/3f; val cz = (a[2]+b[2]+c[2])/3f
            val flip = nx*cx + ny*cy + nz*cz < 0f
            val s = (p.size / 3).toShort()
            for (v in arrayOf(a, b, c)) { p.add(v[0]); p.add(v[1]); p.add(v[2]); n.add(nx); n.add(ny); n.add(nz) }
            if (flip) { ix.add(s); ix.add((s+2).toShort()); ix.add((s+1).toShort()) }
            else { ix.add(s); ix.add((s+1).toShort()); ix.add((s+2).toShort()) }
        }
        tri(base[0], base[1], base[2]); tri(base[0], base[2], base[3])
        for (i in 0..3) tri(base[i], base[(i + 1) % 4], apex)
        return Mesh(pack(p.toFloatArray(), n.toFloatArray()), ix.toShortArray(), cap)
    }

    fun disc(r: Float, seg: Int): Mesh {
        val p = ArrayList<Float>(); val n = ArrayList<Float>(); val ix = ArrayList<Short>()
        p.add(0f); p.add(0f); p.add(0f); n.add(0f); n.add(1f); n.add(0f)
        for (i in 0..seg) {
            val a = i * 2f * Math.PI.toFloat() / seg
            p.add(cos(a) * r); p.add(0f); p.add(sin(a) * r); n.add(0f); n.add(1f); n.add(0f)
        }
        for (i in 1..seg) { ix.add(0); ix.add((i + 1).toShort()); ix.add(i.toShort()) }
        return Mesh(pack(p.toFloatArray(), n.toFloatArray()), ix.toShortArray(), 4)
    }

    fun torus(r: Float, tube: Float, seg: Int, sides: Int): Mesh {
        val p = ArrayList<Float>(); val n = ArrayList<Float>(); val ix = ArrayList<Short>()
        for (i in 0..seg) {
            val a = i * 2f * Math.PI.toFloat() / seg
            for (j in 0..sides) {
                val b = j * 2f * Math.PI.toFloat() / sides
                p.add((r + tube * cos(b)) * cos(a)); p.add(tube * sin(b)); p.add((r + tube * cos(b)) * sin(a))
                n.add(cos(b) * cos(a)); n.add(sin(b)); n.add(cos(b) * sin(a))
            }
        }
        for (i in 0 until seg) for (j in 0 until sides) {
            val a = (i * (sides + 1) + j).toShort(); val b = (a + sides + 1).toShort()
            ix.add(a); ix.add(b); ix.add((a + 1).toShort())
            ix.add((a + 1).toShort()); ix.add(b); ix.add((b + 1).toShort())
        }
        return Mesh(pack(p.toFloatArray(), n.toFloatArray()), ix.toShortArray(), 4)
    }
}
