package com.example.screens.Archery

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.lerp
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.PI
import kotlin.math.hypot
import kotlin.math.abs
import kotlin.math.sqrt

/** Физика в dp: на любой плотности экрана стрела летит одинаково. */
const val GRAVITY_DP = 1120f // dp/с²
const val MAX_PULL_DP = 120f
const val MIN_PULL_DP = 28f

/**
 * Скорость стрелы по силе натяжения (0..1). Максимум подобран так, чтобы полная сила поднимала
 * стрелу почти до верха экрана (reachPx — высота от лука до верха), а не за его пределы.
 */
fun launchSpeed(power: Float, g: Float, reachPx: Float): Float {
    val vMax = sqrt(2f * g * reachPx * 0.98f)
    // сила тянет заметно: слабый натяг — стрела падает ниже чучела, средний — в чучело, полный — выше
    return vMax * (0.55f + 0.45f * power.coerceIn(0f, 1f))
}

/**
 * Натяжение «как ребёнок потянул»: тянуть тетиву можно вниз (рогатка) или просто махнуть
 * пальцем вверх к чучелу. Взмах вверх зеркалится в натяжение вниз, поэтому стрела всегда
 * летит туда, куда указывает палец.
 */
fun aimPull(off: Offset): Offset = if (off.y < 0f) Offset(-off.x, -off.y) else off

/** Направление натяжения: стрела летит против него и никогда ниже ~12° над горизонтом. */
fun upwardPull(dir: Offset): Offset {
    val minY = sin(12f * PI.toFloat() / 180f) // тянем вниз => dir.y > 0 => стрела летит вверх
    if (dir.y >= minY) return dir
    val x = if (dir.x >= 0f) sqrt(1f - minY * minY) else -sqrt(1f - minY * minY)
    return Offset(x, minY)
}

/**
 * Направление выстрела по натяжению: небольшой боковой сдвиг пальца заметно поворачивает стрелу
 * (раньше малыши тянули почти строго вниз, и все стрелы летели в одну точку).
 */
fun aimDirection(pull: Offset, dist: Float): Offset {
    if (dist <= 0f) return Offset(0f, 1f)
    val d = Offset(pull.x / dist * AIM_SIDE_GAIN, pull.y / dist)
    return upwardPull(d / d.getDistance())
}

const val AIM_SIDE_GAIN = 2.2f

/** Минимальное расстояние от траектории до цели (цель может ехать со скоростью targetVx). */
fun closestApproach(start: Offset, v0: Offset, g: Float, target: Offset, targetVx: Float): Float {
    var best = Float.MAX_VALUE
    var p = start
    var v = v0
    var t = 0f
    val dt = 1f / 90f
    while (t < 2.4f) {
        v = Offset(v.x, v.y + g * dt)
        p = Offset(p.x + v.x * dt, p.y + v.y * dt)
        t += dt
        val d = (p - Offset(target.x + targetVx * t, target.y)).getDistance()
        if (d < best) best = d
        if (v.y > 0f && p.y > target.y + 500f) break
    }
    return best
}

/**
 * Мягкая помощь прицела: если выстрел прошёл рядом с чучелом, чуть довернуть вектор в сторону
 * попадания. Далёкие промахи не трогаем — стрела честно улетает мимо.
 */
fun assistLaunch(start: Offset, v: Offset, g: Float, target: Offset, targetVx: Float, radius: Float): Offset {
    val base = closestApproach(start, v, g, target, targetVx)
    if (base > radius || base < radius * 0.12f) return v
    var bestV = v
    var bestD = base
    for (k in -5..5) {
        val a = k * PI.toFloat() / 180f
        val rv = Offset(v.x * cos(a) - v.y * sin(a), v.x * sin(a) + v.y * cos(a))
        val d = closestApproach(start, rv, g, target, targetVx)
        if (d < bestD) { bestD = d; bestV = rv }
    }
    return lerp(v, bestV, 0.4f)
}

/**
 * Зона попадания в системе чучела (u — пикселей на «dp чучела»). null — мимо.
 * Шест — декоративный, мишенью не является: попадание в него считается промахом.
 */
fun hitZoneAt(lx: Float, ly: Float, u: Float): HitZone? {
    // голова и шляпа
    if (hypot(lx, ly + 40f * u) <= 48f * u) return HitZone.HEAD
    if (abs(lx) <= 58f * u && ly in (-108f * u)..(-62f * u)) return HitZone.HEAD
    // руки
    if (lx in (-139f * u)..(-40f * u) && abs(ly - 23f * u) <= 26f * u) return HitZone.LEFT_ARM
    if (lx in (40f * u)..(139f * u) && abs(ly - 23f * u) <= 26f * u) return HitZone.RIGHT_ARM
    // туловище (шест 118..200 — декор, не мишень)
    if (abs(lx) <= 50f * u && ly in (-4f * u)..(118f * u)) return HitZone.BODY
    return null
}

/**
 * Масштаб чучела с учётом ширины и высоты: на коротких экранах чучело уменьшается,
 * чтобы шест не наползал на лук.
 */
fun scarecrowScaleForSize(widthPx: Float, heightPx: Float, density: Float): Float =
    minOf(
        widthPx / (320f * density),
        heightPx / (900f * density)
    ).coerceIn(0.72f, 1.25f)

/**
 * Единый расчёт выстрела: пунктир прицела и настоящая стрела используют одну модель.
 * Возвращает скорость с учётом мягкой помощи прицела.
 */
fun computeLaunchVelocity(
    start: Offset,
    pullDirection: Offset,
    power: Float,
    gravityPx: Float,
    reachPx: Float,
    scarecrowCenter: Offset?,
    scarecrowVelXPx: Float,
    scarecrowScale: Float,
    density: Float
): Offset {
    var v = -pullDirection * launchSpeed(power, gravityPx, reachPx)
    if (scarecrowCenter != null && scarecrowCenter != Offset.Zero) {
        v = assistLaunch(
            start, v, gravityPx,
            scarecrowCenter + Offset(0f, -10f * density * scarecrowScale), scarecrowVelXPx,
            60f * density
        )
    }
    return v
}
