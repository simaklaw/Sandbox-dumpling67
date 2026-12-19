package com.example.audio

import android.content.Context
import android.os.SystemClock
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import com.example.physics.runner.RunnerEntityType
import com.example.shared.SoundManager
import kotlin.random.Random

class RunnerSoundEffectsManager(
    context: Context,
    private val soundPlayer: SoundEffectPlayer? = null,
    soundManager: SoundManager? = null
) {
    companion object {
        val RUNNER_AUDIO_ASSETS = listOf("toy_hop", "toy_puff", "toy_pad", "toy_wood", "toy_coin", "toy_prize")
        private val notes = floatArrayOf(1f, 1.12246f, 1.25992f, 1.12246f)
    }

    private val manager = soundManager ?: SoundManager.getInstance(context.applicationContext, soundPlayer)
    private val gate = CueGate()
    private val streams = IntArray(10)
    private var cursor = 0
    private var released = false
    private var localEnabled = true
    init { manager.preloadRaw(RUNNER_AUDIO_ASSETS) }

    var isEnabled: Boolean
        get() = localEnabled && manager.isSoundEnabled && !manager.isMuted && (soundPlayer?.soundEnabled ?: true)
        set(value) {
            localEnabled = value
            manager.isSoundEnabled = value
            soundPlayer?.soundEnabled = value
            if (!value) stopCues()
        }
    val isSoundCurrentlyEnabled get() = isEnabled
    var isHapticsEnabled = true
        get() = field && (soundPlayer?.hapticsEnabled ?: true)
    var volume = 1f

    fun toggleSound(): Boolean {
        isEnabled = !isEnabled
        if (isEnabled) playUiTap()
        return isEnabled
    }

    // Raw playback intentionally skips the generic synthesized fallback during decoding.
    @Synchronized
    private fun cue(name: String, gain: Float, rate: Float, group: String, gap: Long): Boolean {
        if (released || !isEnabled || !rate.isFinite()) return false
        val level = gain * volume
        if (!gate.accept(group, SystemClock.elapsedRealtime(), gap, level)) return false
        val id = manager.playFxRawStream(name, level.coerceAtMost(0.62f), rate.coerceIn(0.7f, 1.3f))
        if (id <= 0) return false
        streams[cursor] = id
        cursor = (cursor + 1) % streams.size
        return true
    }

    fun playRaw(fileName: String, baseVolume: Float = 1f, rate: Float = 1f,
                pitchJitterAmount: Float = 0f, minIntervalMs: Long = 100L): Boolean {
        val jitter = pitchJitterAmount.coerceIn(0f, 0.03f) * (2f * Random.nextFloat() - 1f)
        return cue(fileName, baseVolume, rate * (1f + jitter), fileName, minIntervalMs)
    }
    fun playRandom(options: List<String>, baseVolume: Float = 1f, rate: Float = 1f, pitchJitterAmount: Float = 0f) {
        options.randomOrNull()?.let { playRaw(it, baseVolume, rate, pitchJitterAmount) }
    }

    fun playJump(isDoubleJump: Boolean = false) {
        if (isDoubleJump) playDoubleJumpSpin() else cue("toy_hop", 0.45f, 1f, "jump", 105L)
    }
    fun playDoubleJumpSpin() { air(1.1f) }
    private fun air(rate: Float) { cue("toy_puff", 0.6f, rate, "air", 180L) }
    fun playLand(impactSpeed: Float = 1f) {
        if (impactSpeed > 0f) cue("toy_pad", (impactSpeed * 0.34f).coerceIn(0.14f, 0.42f), 1f, "contact", 145L)
    }
    fun playBounce(type: RunnerEntityType, impactSpeed: Float = 1f) {
        val rate = when (type) {
            RunnerEntityType.TRAMPOLINE -> 1.16f
            RunnerEntityType.BUMPER -> 0.85f
            else -> 1f
        }
        cue("toy_hop", (impactSpeed * 0.4f).coerceIn(0.2f, 0.46f), rate, "contact", 155L)
    }
    fun playObstacleHit(type: RunnerEntityType = RunnerEntityType.OBSTACLE_BUTTER, intensity: Float = 1f) {
        val sample = if (type == RunnerEntityType.OBSTACLE_HAZARD) "toy_wood" else "toy_pad"
        cue(sample, (intensity * 0.45f).coerceAtMost(0.48f), 0.83f, "contact", 180L)
    }
    fun playObstacleSmash() { cue("toy_wood", 0.44f, 0.74f, "contact", 180L) }
    fun playBubblyItemCollect(comboStreak: Int = 0) { playCollectCoin(comboStreak) }
    fun playCollectCoin(comboStreak: Int = 0) {
        cue("toy_coin", 0.32f, notes[comboStreak.coerceAtLeast(0) % notes.size], "coin", 115L)
    }
    private fun reward(rate: Float) { cue("toy_prize", 0.38f, rate, "reward", 320L) }
    fun playCollectDumpling(comboStreak: Int = 0) { reward(if (comboStreak > 3) 1.12f else 1f) }
    fun playCollectItem(type: RunnerEntityType, comboStreak: Int = 0) {
        when (type) {
            RunnerEntityType.COLLECTIBLE_DUMPLING -> playCollectDumpling(comboStreak)
            RunnerEntityType.POWERUP_SHIELD -> playPowerUpShield()
            RunnerEntityType.POWERUP_MAGNET -> playPowerUpMagnet()
            else -> playCollectCoin(comboStreak)
        }
    }
    fun playCollect(type: RunnerEntityType = RunnerEntityType.COLLECTIBLE_COIN, comboStreak: Int = 0) = playCollectItem(type, comboStreak)
    fun playPowerUpShield() = reward(0.84f)
    fun playShieldBreak() { cue("toy_pad", 0.38f, 1.2f, "contact", 180L) }
    fun playPowerUpMagnet() = reward(0.94f)
    fun playSpeedBoost() = air(1f)
    fun playDive() = air(0.84f)
    @Suppress("UNUSED_PARAMETER")
    fun playFootstep(isLeftFoot: Boolean) = Unit
    fun playUiTap() {
        cue("toy_wood", 0.29f, 1f, "ui", 140L)
        if (isHapticsEnabled && !released) soundPlayer?.triggerLightTapPulse()
    }
    fun playPauseToggle(isPaused: Boolean) { cue("toy_wood", 0.26f, if (isPaused) 0.85f else 1.1f, "ui", 140L) }
    fun playReset() { cue("toy_hop", 0.32f, 0.84f, "ui", 220L) }
    fun playMilestone(distanceMeters: Int) = reward(if (distanceMeters >= 1000) 1.12f else 1f)
    fun playIceSlide() = air(1.18f)
    fun playJellyBounce() { cue("toy_hop", 0.4f, 0.84f, "contact", 155L) }
    fun playSteamWhoosh() = air(0.74f)
    fun playStickerUnlockCelebration() = reward(1.12f)

    @Synchronized private fun stopCues() {
        streams.forEach { if (it > 0) manager.stopStream(it) }
        streams.fill(0)
        gate.reset()
    }
    fun pause() = stopCues()
    fun resume() = Unit
    @Synchronized fun release() {
        released = true
        stopCues()
    }
}

@Composable
fun rememberRunnerSoundEffectsManager(
    context: Context = LocalContext.current,
    soundPlayer: SoundEffectPlayer? = null,
    soundManager: SoundManager? = null
): RunnerSoundEffectsManager {
    val manager = remember(context, soundPlayer, soundManager) {
        RunnerSoundEffectsManager(context, soundPlayer, soundManager)
    }
    DisposableEffect(manager) { onDispose { manager.release() } }
    return manager
}
