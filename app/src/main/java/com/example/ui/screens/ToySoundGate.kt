package com.example.ui.screens

/** Called on the renderer thread. A muted impact must not consume the next audible slot. */
internal class ToySoundGate {
    private val gaps = longArrayOf(145, 110, 150, 240, 150)
    private val next = LongArray(gaps.size)
    private var nextImpact = 0L

    fun volume(kind: Int, input: Float, now: Long): Float {
        if (kind !in gaps.indices || !input.isFinite() || input <= 0f || now < next[kind]) return 0f
        if (kind == 0 || kind == 4) {
            if (input < 0.08f || now < nextImpact) return 0f
            nextImpact = now + 140
        }
        next[kind] = now + gaps[kind]
        return (input * 0.68f).coerceAtMost(0.55f)
    }
}
