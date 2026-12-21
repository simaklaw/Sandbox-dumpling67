package com.example.shared

/**
 * Общий счётчик dt для игровых циклов кадров (ROADMAP C3).
 *
 * Раньше каждый экран сам держал `var last = 0L` и считал
 * `if (last == 0L) first else ((now - last) / 1e9f).coerceIn(min, max)`; границы у экранов разные,
 * поэтому они вынесены в параметры. Первый кадр после создания (или [reset]) отдаёт [firstDt] без зажима.
 *
 * Создавать внутри `LaunchedEffect`, чтобы перезапуск эффекта начинал отсчёт заново.
 */
class FrameDt(
    private val firstDt: Float = 0.016f,
    private val minDt: Float = 0f,
    private val maxDt: Float = 0.05f,
) {
    private var last = 0L

    /** dt в секундах для кадра с меткой [nowNs] (наносекунды). */
    fun next(nowNs: Long): Float {
        val dt = if (last == 0L) firstDt else ((nowNs - last) / 1_000_000_000f).coerceIn(minDt, maxDt)
        last = nowNs
        return dt
    }

    fun reset() {
        last = 0L
    }
}

/**
 * Один кадр цикла: как [withFrameNanosEco], но лямбда получает уже готовый dt из [clock].
 * Те же правила: весь шаг симуляции внутри лямбды, снаружи только счётчик перерисовки.
 */
suspend fun withFrameDtEco(clock: FrameDt, onFrame: (Float) -> Unit) {
    withFrameNanosEco { now -> onFrame(clock.next(now)) }
}
