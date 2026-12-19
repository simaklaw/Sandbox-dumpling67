package com.example.screens.Archery

import android.content.Context
import android.os.SystemClock
import com.example.audio.CueGate
import com.example.audio.SoundEffectPlayer
import com.example.shared.SoundManager

class ArcherySoundHelper(
    @Suppress("UNUSED_PARAMETER") context: Context,
    @Suppress("UNUSED_PARAMETER") soundEffectPlayer: SoundEffectPlayer,
    private val soundManager: SoundManager
) {
    private val gate = CueGate()
    init {
        soundManager.preloadRaw(listOf("arch_draw", "arch_release", "arch_hit_straw", "arch_thud", "arch_giggle", "whoosh_soft"))
    }

    private fun cue(name: String, level: Float, gap: Long, rate: Float = 1f, group: String = name) {
        if (soundManager.isSoundEnabled && gate.accept(group, SystemClock.elapsedRealtime(), gap, level)) {
            soundManager.play(name, volume = level, rate = rate)
        }
    }

    fun playBowPull() = cue("arch_draw", 0.26f, 240)
    fun playShoot(power: Float = 1f) {
        val p = power.coerceIn(0f, 1f)
        cue("arch_release", 0.36f + 0.16f * p, 100, 0.90f + 0.1f * p)
    }
    // The original head hit layers two high glass bells on top of the impact.
    fun playHit(head: Boolean) = cue("arch_hit_straw", 0.44f, 140, if (head) 1.06f else 0.96f, "impact")
    fun playScarecrowGiggle() = cue("arch_giggle", 0.28f, 1500, 0.84f, "reward")
    fun playWobble() = cue("arch_draw", 0.18f, 420, 0.76f, "impact")
    fun playThud() = cue("arch_thud", 0.29f, 180, group = "impact")
    fun playWhoosh() = cue("whoosh_soft", 0.21f, 240)
    fun playFanfare() = cue("arch_giggle", 0.34f, 1200, 0.92f, "reward")
}
