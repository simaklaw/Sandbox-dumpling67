package com.example.shared

import androidx.compose.runtime.staticCompositionLocalOf

/** Что предложить после гибели: ничего (нет сети), «ролик грузится», ролик за продолжение или бесплатное продолжение. */
enum class ReviveOffer { NONE, LOADING, AD, FREE }

/** Продолжение после гибели. Игры знают только этот интерфейс, реклама остаётся снаружи них. */
interface ReviveGate {
    fun prepare() {}
    fun offer(): ReviveOffer = ReviveOffer.NONE
    fun run(onGranted: () -> Unit) {}
    /** Почему ролик не загрузился: показывается только в debug-сборке. */
    fun lastError(): String? = null

    companion object {
        const val PER_RUN = 1 // продолжение за забег (уровень) одно
    }
}

val LocalReviveGate = staticCompositionLocalOf<ReviveGate> { object : ReviveGate {} }
