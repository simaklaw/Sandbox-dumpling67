package com.example.shared

import androidx.compose.runtime.staticCompositionLocalOf

/** Что предложить после гибели: ничего, ролик за продолжение или бесплатное продолжение. */
enum class ReviveOffer { NONE, AD, FREE }

/** Продолжение после гибели. Игры знают только этот интерфейс, реклама остаётся снаружи них. */
interface ReviveGate {
    fun prepare() {}
    fun offer(): ReviveOffer = ReviveOffer.NONE
    fun run(onGranted: () -> Unit) {}

    companion object {
        const val PER_RUN = 3 // продолжений в одном забеге
    }
}

val LocalReviveGate = staticCompositionLocalOf<ReviveGate> { object : ReviveGate {} }
