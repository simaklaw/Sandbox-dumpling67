package com.example.physlab

import java.util.concurrent.ConcurrentLinkedQueue

data class Stats(
    val fps: Int = 60, val bodies: Int = 0, val awake: Int = 0,
    val links: Int = 0, val ms: Float = 0f, val quality: Int = 2, val holding: Boolean = false
)

data class Ev(val msg: String, val undo: Boolean = false)

object Sim {
    const val T_SPAWN = 0; const val T_GRAB = 1; const val T_THROW = 2; const val T_MAGNET = 3
    const val T_BLAST = 4; const val T_PAINT = 5; const val T_FREEZE = 6; const val T_LINK = 7
    const val T_DELETE = 8

    @Volatile var tool = T_SPAWN
    @Volatile var shape = 0
    @Volatile var size = 1f
    @Volatile var density = 1f
    @Volatile var material = 0
    @Volatile var colorIndex = -1
    @Volatile var gravity = 9.8f
    @Volatile var restitution = 0.35f
    @Volatile var friction = 0.4f
    @Volatile var speed = 22f
    @Volatile var timeScale = 1f
    @Volatile var blastR = 6f
    @Volatile var blastP = 35f
    @Volatile var magnetR = 8f
    @Volatile var magnetP = 42f
    @Volatile var linkKind = 0
    @Volatile var paused = false
    @Volatile var muted = false
    @Volatile var haptics = true
    @Volatile var grid = true
    @Volatile var spin = true
    @Volatile var trails = true
    @Volatile var autoQ = true
    @Volatile var quality = 2
    @Volatile var theme = 0
    @Volatile var flat = false

    @Volatile var stats = Stats()
    @Volatile var pendingSave: String? = null
    @Volatile var shareText: String? = null

    val cmds = ConcurrentLinkedQueue<() -> Unit>()
    val events = ConcurrentLinkedQueue<Ev>()

    fun post(f: () -> Unit) { cmds.add(f) }
    fun toast(m: String, undo: Boolean = false) { events.add(Ev(m, undo)) }
}

/** Звук комнаты: виды те же, что в исходном ФизЛабе (0 туп, 1 нотка, 2 взмах, 3 бум, 4 тик, 5 искра). */
interface PhysAudio {
    fun play(kind: Int, vol: Float, pan: Float, rateMul: Float = 1f)
}
