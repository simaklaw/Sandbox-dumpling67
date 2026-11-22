package com.example.shared

import kotlinx.coroutines.delay
import kotlin.math.abs

/** Откуда идёт волна (как `stagger(..., { from })` в anime.js). */
enum class StaggerFrom { FIRST, LAST, CENTER }

/** Задержки (мс) для [count] элементов: волна с шагом [stepMs] от начала, конца или центра. */
fun staggerDelays(count: Int, stepMs: Long, from: StaggerFrom = StaggerFrom.FIRST): List<Long> {
    if (count <= 0) return emptyList()
    val mid = (count - 1) / 2f
    return List(count) { i ->
        when (from) {
            StaggerFrom.FIRST -> i * stepMs
            StaggerFrom.LAST -> (count - 1 - i) * stepMs
            StaggerFrom.CENTER -> (abs(i - mid) * stepMs).toLong()
        }
    }
}

/**
 * Запускает [block] для каждого элемента по очереди, в порядке волны (например, подсветка букв слова
 * перед начислением очков). Возвращается, когда выполнен последний.
 */
suspend fun staggerWave(count: Int, stepMs: Long, from: StaggerFrom = StaggerFrom.FIRST, block: (Int) -> Unit) {
    val delays = staggerDelays(count, stepMs, from)
    val order = delays.indices.sortedBy { delays[it] }
    var passed = 0L
    for (i in order) {
        val wait = delays[i] - passed
        if (wait > 0) delay(wait)
        passed = delays[i]
        block(i)
    }
}
