package com.example.screens.Rain

import android.content.Context
import com.example.audio.SoundEffectPlayer
import com.example.shared.SoundManager
import kotlin.random.Random

/**
 * 🎵 Audio helper for Step 14: Rain Game ("Дождик").
 */
class RainSoundHelper(
    private val context: Context,
    private val soundEffectPlayer: SoundEffectPlayer,
    private val soundManager: SoundManager
) {
    private var lastDropTimestamp: Long = 0L
    private var lastSplashTimestamp: Long = 0L
    private var dropNote = 0

    init {
        // Грузим заранее: первый тап не должен упасть в запасной «поп».
        soundManager.preloadRaw(
            (1..4).map { "rain_drop$it" } +
                listOf("rain_splash", "rain_pat", "rain_loop", "rain_rainbow", "rain_butterfly", "rain_sun", "rain_night")
        )
    }

    /**
     * Капелька при поливе: редкая (≈3 в секунду) и тихая, ноты идут по кругу вверх-вниз
     * в одной тональности — дождь звучит как тихая музыкальная шкатулка, а не как пулемёт.
     */
    fun playDropPlip() {
        val now = System.currentTimeMillis()
        if (now - lastDropTimestamp < 300L) return
        lastDropTimestamp = now
        dropNote = (dropNote + 1 + Random.nextInt(2)) % 4
        soundManager.playFxRaw("rain_drop${dropNote + 1}", volume = 0.45f, rate = 0.98f + Random.nextFloat() * 0.04f)
    }

    fun playSplashSoft() {
        val now = System.currentTimeMillis()
        if (now - lastSplashTimestamp < 420L) return
        lastSplashTimestamp = now
        soundManager.playFxRaw("rain_splash", volume = 0.55f, rate = 0.96f + Random.nextFloat() * 0.08f)
    }

    private var lastGrassTimestamp = 0L

    /** Капля шлёпнулась на траву: совсем тихий, высокий «пат», не чаще 4 раз в секунду. */
    fun playGrassPat() {
        val now = System.currentTimeMillis()
        if (now - lastGrassTimestamp < 260L) return
        lastGrassTimestamp = now
        soundManager.playFxRaw("rain_pat", volume = 0.3f, rate = 0.9f + Random.nextFloat() * 0.3f)
    }

    fun playRainbowChime() {
        soundManager.playFxRaw("rain_rainbow", volume = 0.75f)
    }

    fun playFrog() {
        val played = soundManager.play("animal_frog")
        if (!played) soundEffectPlayer.playAnimalSound("frog")
    }

    fun playDuck() {
        val played = soundManager.play("animal_duck")
        if (!played) soundEffectPlayer.playAnimalSound("duck")
    }

    fun playButterfly() {
        soundManager.playFxRaw("rain_butterfly", volume = 0.6f)
    }

    fun playSun() {
        soundManager.playFxRaw("rain_sun", volume = 0.6f)
    }

    fun playNight() {
        soundManager.playFxRaw("rain_night", volume = 0.7f)
    }
}
