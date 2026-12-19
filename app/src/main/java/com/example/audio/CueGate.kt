package com.example.audio

/** One gate per room. Different samples of one action share the same cooldown. */
internal class CueGate {
    private val next = mutableMapOf<String, Long>()
    private var nextAny = 0L

    @Synchronized
    fun accept(group: String, now: Long, gap: Long, level: Float): Boolean {
        if (!level.isFinite() || level <= 0f || now < nextAny || now < (next[group] ?: 0L)) return false
        next[group] = now + gap.coerceAtLeast(0L)
        nextAny = now + 45L
        return true
    }

    @Synchronized
    fun reset() { next.clear(); nextAny = 0L }
}
