package com.example.physlab

import android.content.Context
import android.opengl.GLSurfaceView
import android.view.MotionEvent
import com.example.physlab.gl.SandboxRenderer
import kotlin.math.abs
import kotlin.math.hypot

/** GL-поверхность с жестами исходного ФизЛаба: один палец — камера/схватить, два — зум и глубина. */
class PhysLabView(ctx: Context, private val r: SandboxRenderer) : GLSurfaceView(ctx) {

    private var lastX = 0f; private var lastY = 0f
    private var moved = 0f
    private var mode = 0
    private var pinchDist = 0f
    private var pinchMidX = 0f; private var pinchMidY = 0f
    private var previewCancelled = false

    init {
        setEGLContextClientVersion(3)
        setEGLConfigChooser(8, 8, 8, 8, 16, 0)
        preserveEGLContextOnPause = true
        setRenderer(r)
        renderMode = RENDERMODE_CONTINUOUSLY
        isClickable = true
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                lastX = e.x; lastY = e.y
                moved = 0f; previewCancelled = false
                val x = e.x; val y = e.y
                mode = if (Sim.tool == Sim.T_MAGNET) { queueEvent { r.magnetStart(x, y) }; 3 }
                       else { queueEvent { r.touchDown(x, y) }; if (Sim.tool == Sim.T_GRAB) 1 else 0 }
            }
            MotionEvent.ACTION_POINTER_DOWN -> {
                if (e.pointerCount == 2) {
                    pinchDist = hypot(e.getX(0) - e.getX(1), e.getY(0) - e.getY(1))
                    pinchMidX = (e.getX(0) + e.getX(1)) / 2f
                    pinchMidY = (e.getY(0) + e.getY(1)) / 2f
                    if (mode != 1 && mode != 3) mode = 2
                    if (!previewCancelled) { previewCancelled = true; queueEvent { r.cancelPreview() } }
                }
            }
            MotionEvent.ACTION_MOVE -> {
                if (e.pointerCount >= 2) {
                    val d = hypot(e.getX(0) - e.getX(1), e.getY(0) - e.getY(1))
                    val mx = (e.getX(0) + e.getX(1)) / 2f
                    val my = (e.getY(0) + e.getY(1)) / 2f
                    if (pinchDist > 1f) {
                        if (r.holding || mode == 3) {
                            val dd = (my - pinchMidY) * 0.03f
                            queueEvent { r.grabDepth(dd) }
                        } else {
                            val f = (pinchDist / d.coerceAtLeast(1f)).coerceIn(0.85f, 1.18f)
                            val dx = mx - pinchMidX; val dy = my - pinchMidY
                            queueEvent { r.zoom(f) }
                            queueEvent { r.pan(dx, dy) }
                        }
                    }
                    pinchDist = d; pinchMidX = mx; pinchMidY = my
                    moved += 20f
                } else if (e.pointerCount == 1) {
                    val dx = e.x - lastX; val dy = e.y - lastY
                    moved += abs(dx) + abs(dy)
                    val x = e.x; val y = e.y
                    when {
                        mode == 3 -> queueEvent { r.magnetMove(x, y) }
                        r.holding -> queueEvent { r.touchMove(x, y) }
                        else -> {
                            queueEvent { r.orbit(dx, dy) }
                            if (moved > 14f && !previewCancelled) {
                                previewCancelled = true; queueEvent { r.cancelPreview() }
                            }
                        }
                    }
                    lastX = x; lastY = y
                }
            }
            MotionEvent.ACTION_POINTER_UP -> {
                if (e.pointerCount - 1 == 1) {
                    val idx = if (e.actionIndex == 0) 1 else 0
                    lastX = e.getX(idx); lastY = e.getY(idx)
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                val wasHolding = r.holding
                val wasMagnet = mode == 3
                if (wasMagnet) queueEvent { r.magnetEnd() } else queueEvent { r.touchUp() }
                if (!wasHolding && !wasMagnet && moved < 22f &&
                    e.actionMasked == MotionEvent.ACTION_UP) {
                    val x = e.x; val y = e.y
                    queueEvent { r.tap(x, y) }
                }
                mode = 0
            }
        }
        return true
    }
}
