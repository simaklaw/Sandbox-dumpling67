package com.example.shared

/**
 * Единые «уровни сока»: событие игры — малое, среднее или большое, и у каждого фиксированный набор отклика
 * (громкость звука, вибро, число частиц). Игры вызывают [Feedback.fire], а не решают вибро и громкость сами.
 * Правило: один тик вибро на одно событие и только вместе со звуком/картинкой; частые события (чаще
 * [HAPTIC_GAP_MS]) вибро не повторяют.
 */
enum class FeedbackTier(val soundVolume: Float, val haptic: HapticKind, val particles: Int) {
    SMALL(0.6f, HapticKind.TICK, 4),
    MEDIUM(0.85f, HapticKind.POP, 12),
    BIG(1.0f, HapticKind.POP, 30),
}

enum class HapticKind { TICK, POP }

const val HAPTIC_GAP_MS = 45L

/** Пропускает вибро, если с прошлого прошло меньше [HAPTIC_GAP_MS]; время передаётся снаружи, чтобы проверять без часов. */
internal class HapticThrottle {
    private var lastMs = Long.MIN_VALUE / 2
    fun allow(nowMs: Long): Boolean {
        if (nowMs - lastMs < HAPTIC_GAP_MS) return false
        lastMs = nowMs
        return true
    }
}

class Feedback(private val sound: SoundManager, private val haptics: Haptics) {
    private val throttle = HapticThrottle()

    /** [name] — звук из каталога (или файл вне каталога при [raw] = true); null — только вибро. */
    fun fire(tier: FeedbackTier, name: String? = null, raw: Boolean = false) {
        if (name != null) {
            if (raw) sound.playFxRaw(name, tier.soundVolume) else sound.play(name, tier.soundVolume)
        }
        if (throttle.allow(System.currentTimeMillis())) {
            when (tier.haptic) {
                HapticKind.TICK -> haptics.vibrateShort()
                HapticKind.POP -> haptics.vibratePop()
            }
        }
    }
}
