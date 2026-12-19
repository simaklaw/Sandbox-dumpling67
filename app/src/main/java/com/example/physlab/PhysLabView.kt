package com.example.physlab

import android.content.Context
import android.opengl.GLSurfaceView
import android.view.MotionEvent
import android.view.ViewConfiguration
import com.example.physlab.gl.SandboxRenderer
import kotlin.math.hypot

/** Resolve the gesture against the renderer state in GL queue order, never on the UI thread. */
class PhysLabView(ctx: Context, private val r: SandboxRenderer) : GLSurfaceView(ctx) {
    private var lastX = 0f
    private var lastY = 0f
    private var downX = 0f
    private var downY = 0f
    private var moved = false
    private var active = false
    private val slop = ViewConfiguration.get(ctx).scaledTouchSlop.toFloat()
    private var pinchDist = 0f
    private var midX = 0f
    private var midY = 0f
    // GL thread only
    private var gestureTool = -1

    init {
        setEGLContextClientVersion(3)
        setEGLConfigChooser(8, 8, 8, 8, 16, 0)
        preserveEGLContextOnPause = true
        setRenderer(r)
        renderMode = RENDERMODE_CONTINUOUSLY
        isClickable = true
    }

    private fun finish(tap: Boolean, x: Float = 0f, y: Float = 0f) {
        if (!active) return
        active = false
        queueEvent {
            val fire = tap && !r.holding && gestureTool == Sim.tool && gestureTool != Sim.T_GRAB && gestureTool != Sim.T_MAGNET
            if (!fire) r.cancelPreview()
            if (gestureTool == Sim.T_MAGNET) r.magnetEnd() else r.touchUp()
            if (fire) r.tap(x, y)
            gestureTool = -1
        }
    }

    override fun onPause() {
        finish(false)
        super.onPause()
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        val x = e.x; val y = e.y
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                finish(false)
                active = true; moved = false
                downX = x; downY = y; lastX = x; lastY = y
                queueEvent {
                    gestureTool = Sim.tool
                    if (gestureTool == Sim.T_MAGNET) r.magnetStart(x, y) else r.touchDown(x, y)
                }
            }
            MotionEvent.ACTION_POINTER_DOWN, MotionEvent.ACTION_POINTER_UP -> {
                moved = true
                queueEvent { r.cancelPreview() }
                pinchDist = 0f
                if (e.pointerCount == 2 && e.actionMasked == MotionEvent.ACTION_POINTER_UP) {
                    val idx = 1 - e.actionIndex
                    lastX = e.getX(idx); lastY = e.getY(idx)
                }
            }
            MotionEvent.ACTION_MOVE -> if (active) {
                if (e.pointerCount >= 2) {
                    val d = hypot(x - e.getX(1), y - e.getY(1))
                    val mx = (x + e.getX(1)) / 2f; val my = (y + e.getY(1)) / 2f
                    if (pinchDist > 1f) {
                        val dx = mx - midX; val dy = my - midY
                        val scale = (pinchDist / d.coerceAtLeast(1f)).coerceIn(0.85f, 1.18f)
                        queueEvent {
                            if (r.holding || gestureTool == Sim.T_MAGNET) r.grabDepth(dy * 0.03f)
                            else { r.zoom(scale); r.pan(dx, dy) }
                        }
                    }
                    pinchDist = d; midX = mx; midY = my
                } else {
                    val dx = x - lastX; val dy = y - lastY
                    if (!moved && hypot(x - downX, y - downY) > slop) {
                        moved = true
                        queueEvent { r.cancelPreview() }
                    }
                    val orbit = moved
                    queueEvent {
                        when {
                            gestureTool == Sim.T_MAGNET -> r.magnetMove(x, y)
                            r.holding -> r.touchMove(x, y)
                            orbit -> r.orbit(dx, dy)
                        }
                    }
                    lastX = x; lastY = y
                }
            }
            MotionEvent.ACTION_UP -> finish(!moved && hypot(x - downX, y - downY) <= slop, x, y)
            MotionEvent.ACTION_CANCEL -> finish(false)
        }
        return true
    }
}
