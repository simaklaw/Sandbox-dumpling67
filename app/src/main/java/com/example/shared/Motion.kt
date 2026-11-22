package com.example.shared

import android.content.Context
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.sin

/** Ключ настройки родителей «Спокойные анимации» (в `playground_prefs`). */
const val PREF_CALM_MOTION = "pref_calm_motion"

/** Спокойные анимации включены: меньше вспышек, амплитуда «привлекающих» движений и конфетти режутся. */
@Composable
fun rememberCalmMotion(): Boolean {
    val context = LocalContext.current
    return remember { isCalmMotion(context) }
}

fun isCalmMotion(context: Context): Boolean = try {
    context.getSharedPreferences("playground_prefs", Context.MODE_PRIVATE).getBoolean(PREF_CALM_MOTION, false)
} catch (_: Exception) {
    false // настройки best-effort: сбой не должен ронять игру
}

/** Доля частиц конфетти и амплитуды движений в спокойном режиме. */
const val CALM_FACTOR = 0.4f

/** «Привлечь внимание» (по мотивам animate.css): подпрыгнуть, покачаться, пульсировать, «тада». */
enum class Attention { BOUNCE, WOBBLE, PULSE, TADA }

data class AttentionFrame(val scale: Float = 1f, val rotation: Float = 0f, val translateY: Float = 0f)

/**
 * Кадр движения в момент [p] (0..1 одного цикла): сначала короткое движение (первые 45%), потом пауза —
 * ребёнка не «трясёт» без перерыва. [amp] — множитель амплитуды (1 обычный, [CALM_FACTOR] спокойный);
 * translateY в долях высоты элемента.
 */
fun attentionFrame(kind: Attention, p: Float, amp: Float = 1f): AttentionFrame {
    val active = 0.45f
    if (p >= active) return AttentionFrame()
    val q = p / active            // 0..1 внутри движения
    val fade = 1f - q             // затухание
    return when (kind) {
        Attention.BOUNCE -> AttentionFrame(translateY = -abs(sin(PI.toFloat() * 2f * q)) * 0.18f * fade * amp)
        Attention.WOBBLE -> AttentionFrame(rotation = sin(4f * PI.toFloat() * q) * 6f * fade * amp)
        Attention.PULSE -> AttentionFrame(scale = 1f + max(0f, sin(4f * PI.toFloat() * q)) * 0.12f * (1f - 0.5f * q) * amp)
        Attention.TADA -> AttentionFrame(
            scale = 1f + sin(PI.toFloat() * q) * 0.1f * amp,
            rotation = sin(10f * PI.toFloat() * q) * 3f * sin(PI.toFloat() * q) * amp,
        )
    }
}

/** Периодически привлекает внимание к элементу (подсказка «нажми сюда»). В спокойном режиме амплитуда меньше. */
@Composable
fun Modifier.attention(kind: Attention, periodMs: Int = 2200): Modifier {
    val calm = rememberCalmMotion()
    val amp = if (calm) CALM_FACTOR else 1f
    val t = rememberInfiniteTransition(label = "attention")
    val p by t.animateFloat(0f, 1f, infiniteRepeatable(tween(periodMs, easing = LinearEasing), RepeatMode.Restart), label = "p")
    return this.graphicsLayer {
        val f = attentionFrame(kind, p, amp)
        scaleX = f.scale; scaleY = f.scale; rotationZ = f.rotation; translationY = f.translateY * size.height
    }
}
