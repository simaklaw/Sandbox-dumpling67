package com.example.physlab.core

import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

class V3(@JvmField var x: Float = 0f, @JvmField var y: Float = 0f, @JvmField var z: Float = 0f) {
    fun set(a: Float, b: Float, c: Float): V3 { x = a; y = b; z = c; return this }
    fun set(o: V3): V3 = set(o.x, o.y, o.z)
    fun zero(): V3 = set(0f, 0f, 0f)
    fun add(o: V3): V3 { x += o.x; y += o.y; z += o.z; return this }
    fun sub(o: V3): V3 { x -= o.x; y -= o.y; z -= o.z; return this }
    fun scl(s: Float): V3 { x *= s; y *= s; z *= s; return this }
    fun mad(o: V3, s: Float): V3 { x += o.x * s; y += o.y * s; z += o.z * s; return this }
    fun dot(o: V3): Float = x * o.x + y * o.y + z * o.z
    fun len2(): Float = x * x + y * y + z * z
    fun len(): Float = sqrt(len2())
    fun norm(): V3 { val l = len(); if (l > 1e-9f) scl(1f / l); return this }
    fun neg(): V3 { x = -x; y = -y; z = -z; return this }
    fun cross(o: V3, out: V3): V3 = out.set(y * o.z - z * o.y, z * o.x - x * o.z, x * o.y - y * o.x)
    fun dist2(o: V3): Float { val a = x - o.x; val b = y - o.y; val c = z - o.z; return a * a + b * b + c * c }
    fun dist(o: V3): Float = sqrt(dist2(o))
    fun lerp(o: V3, t: Float): V3 { x += (o.x - x) * t; y += (o.y - y) * t; z += (o.z - z) * t; return this }
}

class Quat(@JvmField var x: Float = 0f, @JvmField var y: Float = 0f,
           @JvmField var z: Float = 0f, @JvmField var w: Float = 1f) {
    fun set(o: Quat): Quat { x = o.x; y = o.y; z = o.z; w = o.w; return this }
    fun set(a: Float, b: Float, c: Float, d: Float): Quat { x = a; y = b; z = c; w = d; return this }
    fun identity(): Quat = set(0f, 0f, 0f, 1f)

    fun axisAngle(ax: Float, ay: Float, az: Float, ang: Float): Quat {
        val h = ang * 0.5f; val s = sin(h)
        return set(ax * s, ay * s, az * s, cos(h))
    }

    fun norm(): Quat {
        val l = sqrt(x * x + y * y + z * z + w * w)
        if (l > 1e-9f) { val i = 1f / l; x *= i; y *= i; z *= i; w *= i } else identity()
        return this
    }

    fun rotate(v: V3, out: V3): V3 {
        val tx = 2f * (y * v.z - z * v.y)
        val ty = 2f * (z * v.x - x * v.z)
        val tz = 2f * (x * v.y - y * v.x)
        return out.set(
            v.x + w * tx + (y * tz - z * ty),
            v.y + w * ty + (z * tx - x * tz),
            v.z + w * tz + (x * ty - y * tx)
        )
    }

    fun invRotate(v: V3, out: V3): V3 {
        val ix = -x; val iy = -y; val iz = -z
        val tx = 2f * (iy * v.z - iz * v.y)
        val ty = 2f * (iz * v.x - ix * v.z)
        val tz = 2f * (ix * v.y - iy * v.x)
        return out.set(
            v.x + w * tx + (iy * tz - iz * ty),
            v.y + w * ty + (iz * tx - ix * tz),
            v.z + w * tz + (ix * ty - iy * tx)
        )
    }

    fun mul(o: Quat, out: Quat): Quat = out.set(
        w * o.x + x * o.w + y * o.z - z * o.y,
        w * o.y - x * o.z + y * o.w + z * o.x,
        w * o.z + x * o.y - y * o.x + z * o.w,
        w * o.w - x * o.x - y * o.y - z * o.z
    )

    fun integrate(wx: Float, wy: Float, wz: Float, dt: Float) {
        val h = 0.5f * dt
        val dx = h * (wx * w + wy * z - wz * y)
        val dy = h * (-wx * z + wy * w + wz * x)
        val dz = h * (wx * y - wy * x + wz * w)
        val dw = h * (-wx * x - wy * y - wz * z)
        x += dx; y += dy; z += dz; w += dw
        norm()
    }

    fun matrix3(o: FloatArray) {
        val xx = x * x; val yy = y * y; val zz = z * z
        val xy = x * y; val xz = x * z; val yz = y * z
        val wx = w * x; val wy = w * y; val wz = w * z
        o[0] = 1f - 2f * (yy + zz); o[1] = 2f * (xy + wz); o[2] = 2f * (xz - wy)
        o[3] = 2f * (xy - wz); o[4] = 1f - 2f * (xx + zz); o[5] = 2f * (yz + wx)
        o[6] = 2f * (xz + wy); o[7] = 2f * (yz - wx); o[8] = 1f - 2f * (xx + yy)
    }
}

object M4 {
    fun perspective(o: FloatArray, fovY: Float, aspect: Float, n: Float, f: Float) {
        val t = 1f / tan(fovY * 0.5f)
        for (i in 0..15) o[i] = 0f
        o[0] = t / aspect; o[5] = t; o[10] = (f + n) / (n - f)
        o[11] = -1f; o[14] = 2f * f * n / (n - f)
    }

    fun ortho(o: FloatArray, l: Float, r: Float, b: Float, t: Float, n: Float, f: Float) {
        for (i in 0..15) o[i] = 0f
        o[0] = 2f / (r - l); o[5] = 2f / (t - b); o[10] = -2f / (f - n)
        o[12] = -(r + l) / (r - l); o[13] = -(t + b) / (t - b); o[14] = -(f + n) / (f - n); o[15] = 1f
    }

    fun lookAt(o: FloatArray, ex: Float, ey: Float, ez: Float, cx: Float, cy: Float, cz: Float) {
        var zx = ex - cx; var zy = ey - cy; var zz = ez - cz
        var l = sqrt(zx * zx + zy * zy + zz * zz); if (l < 1e-6f) l = 1f
        zx /= l; zy /= l; zz /= l
        var xx = zz; var xy = 0f; var xz = -zx
        l = sqrt(xx * xx + xy * xy + xz * xz)
        if (l < 1e-6f) { xx = 1f; xy = 0f; xz = 0f } else { xx /= l; xy /= l; xz /= l }
        val yx = zy * xz - zz * xy; val yy = zz * xx - zx * xz; val yz = zx * xy - zy * xx
        o[0] = xx; o[1] = yx; o[2] = zx; o[3] = 0f
        o[4] = xy; o[5] = yy; o[6] = zy; o[7] = 0f
        o[8] = xz; o[9] = yz; o[10] = zz; o[11] = 0f
        o[12] = -(xx * ex + xy * ey + xz * ez)
        o[13] = -(yx * ex + yy * ey + yz * ez)
        o[14] = -(zx * ex + zy * ey + zz * ez)
        o[15] = 1f
    }

    fun mul(o: FloatArray, a: FloatArray, b: FloatArray) {
        for (c in 0..3) for (r in 0..3) {
            var s = 0f
            for (k in 0..3) s += a[k * 4 + r] * b[c * 4 + k]
            o[c * 4 + r] = s
        }
    }

    private val tmpR = FloatArray(9)
    fun compose(o: FloatArray, p: V3, q: Quat, sx: Float, sy: Float, sz: Float) {
        q.matrix3(tmpR)
        o[0] = tmpR[0] * sx; o[1] = tmpR[1] * sx; o[2] = tmpR[2] * sx; o[3] = 0f
        o[4] = tmpR[3] * sy; o[5] = tmpR[4] * sy; o[6] = tmpR[5] * sy; o[7] = 0f
        o[8] = tmpR[6] * sz; o[9] = tmpR[7] * sz; o[10] = tmpR[8] * sz; o[11] = 0f
        o[12] = p.x; o[13] = p.y; o[14] = p.z; o[15] = 1f
    }
}

fun clampF(v: Float, a: Float, b: Float) = if (v < a) a else if (v > b) b else v
