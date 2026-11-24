package com.example.screens.Archery

import android.content.Context
import com.example.audio.SoundEffectPlayer
import com.example.shared.SoundManager
import kotlin.random.Random

/**
 * Звуки комнаты «Лук». Все — короткие готовые ogg (их делает `generate_archery_sounds.py`) через SoundPool:
 * стартуют мгновенно и не копятся в очереди. Никакого синтеза на лету.
 */
class ArcherySoundHelper(
    @Suppress("unused") private val context: Context,
    private val soundEffectPlayer: SoundEffectPlayer,
    private val soundManager: SoundManager
) {
    private var lastDraw = 0L
    private var lastShot = 0L
    private var lastHit = 0L
    private var lastWobble = 0L
    private var lastGiggle = 0L

    init {
        try {
            soundManager.preloadRaw(
                listOf("arch_draw", "arch_release", "arch_hit_straw", "arch_hit_head", "arch_wobble", "arch_giggle", "arch_thud")
            )
        } catch (_: Exception) {
            // best-effort: без предзагрузки звук просто подгрузится при первом проигрывании
        }
    }

    fun playBowPull() {
        val now = System.currentTimeMillis()
        if (now - lastDraw < 150) return
        lastDraw = now
        soundManager.play("arch_draw", volume = 0.6f)
    }

    fun playShoot(power: Float = 1f) {
        val now = System.currentTimeMillis()
        if (now - lastShot < 90) return
        lastShot = now
        // Чем сильнее натяжение, тем звонче спуск
        soundManager.play("arch_release", volume = 0.7f + 0.3f * power, rate = 0.9f + 0.2f * power + Random.nextFloat() * 0.04f)
    }

    fun playHit(head: Boolean) {
        val now = System.currentTimeMillis()
        if (now - lastHit < 60) return
        lastHit = now
        val rate = 0.95f + Random.nextFloat() * 0.1f
        soundManager.play(if (head) "arch_hit_head" else "arch_hit_straw", volume = 1f, rate = rate)
    }

    fun playScarecrowGiggle() {
        val now = System.currentTimeMillis()
        if (now - lastGiggle < 700) return
        lastGiggle = now
        soundManager.play("arch_giggle", volume = 0.8f, rate = 0.97f + Random.nextFloat() * 0.06f)
    }

    fun playWobble() {
        val now = System.currentTimeMillis()
        if (now - lastWobble < 200) return
        lastWobble = now
        soundManager.play("arch_wobble", volume = 0.7f)
    }

    fun playThud() {
        soundManager.play("arch_thud", volume = 0.8f, rate = 0.95f + Random.nextFloat() * 0.1f)
    }

    fun playWhoosh() {
        soundManager.play("whoosh_soft")
    }

    fun playFanfare() {
        try {
            soundEffectPlayer.playChime(1.2f)
            soundManager.play("success")
        } catch (_: Exception) {
            soundManager.play("success")
        }
    }
}
