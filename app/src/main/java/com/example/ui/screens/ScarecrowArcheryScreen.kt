package com.example.ui.screens

import android.content.Context
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.audio.SoundEffectPlayer
import com.example.data.GameRepository
import com.example.screens.Archery.*
import com.example.shared.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.*
import kotlin.random.Random

// Физика в dp: на любой плотности экрана стрела летит одинаково (раньше был подогнанный множитель 2.2).
private const val GRAVITY_DP = 1120f   // dp/с²
/**
 * Скорость стрелы по силе натяжения (0..1). Максимум подобран так, чтобы полная сила поднимала стрелу
 * почти до верха экрана (reachPx — высота от лука до верха), а не за его пределы: раньше стрела улетала
 * вверх за экран и падала только на ногу чучела.
 */
private fun launchSpeed(power: Float, g: Float, reachPx: Float): Float {
    // Даже короткое натяжение должно долетать до чучела (оно в верхней трети экрана), иначе стрела
    // падает обратно на лук и кажется, что лук «стреляет вниз». Сила лишь добавляет скорости.
    val vMax = sqrt(2f * g * reachPx * 0.98f)
    return vMax * (0.86f + 0.14f * power.coerceIn(0f, 1f))
}
/** Направление натяжения (единичный вектор): стрела летит против него и никогда ниже ~12° над горизонтом. */
private fun upwardPull(dir: Offset): Offset {
    val minY = sin(12f * PI.toFloat() / 180f)   // тянем вниз => dir.y > 0 => стрела летит вверх
    if (dir.y >= minY) return dir
    val x = if (dir.x >= 0f) sqrt(1f - minY * minY) else -sqrt(1f - minY * minY)
    return Offset(x, minY)
}
/**
 * Натяжение «как ребёнок потянул»: тянуть тетиву можно вниз (рогатка) или просто махнуть пальцем вверх к чучелу.
 * Взмах вверх зеркалится в натяжение вниз, поэтому стрела всегда летит туда, куда указывает палец.
 */
private fun aimPull(off: Offset): Offset = if (off.y < 0f) Offset(-off.x, -off.y) else off
private const val MAX_PULL_DP = 150f
private const val MIN_PULL_DP = 28f
private const val ARROW_LEN_DP = 64f
private const val MAX_TRAIL = 12
private const val MAX_FLYING = 4
private const val RELOAD_SEC = 0.32f

/** Минимальное расстояние от траектории до цели (цель может ехать со скоростью targetVx). */
private fun closestApproach(start: Offset, v0: Offset, g: Float, target: Offset, targetVx: Float): Float {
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
 * Мягкая помощь прицела: если выстрел прошёл рядом с чучелом, чуть довернуть вектор в сторону попадания.
 * Далёкие промахи не трогаем — стрела честно улетает мимо.
 */
private fun assistLaunch(start: Offset, v: Offset, g: Float, target: Offset, targetVx: Float, radius: Float): Offset {
    val base = closestApproach(start, v, g, target, targetVx)
    if (base > radius || base < radius * 0.12f) return v
    var bestV = v
    var bestD = base
    for (k in -10..10) {
        val a = k * PI.toFloat() / 180f
        val rv = Offset(v.x * cos(a) - v.y * sin(a), v.x * sin(a) + v.y * cos(a))
        val d = closestApproach(start, rv, g, target, targetVx)
        if (d < bestD) { bestD = d; bestV = rv }
    }
    return lerp(v, bestV, 0.65f)
}

/** Зона попадания в системе чучела (u — пикселей на «dp чучела»). null — мимо. */
private fun hitZoneAt(lx: Float, ly: Float, u: Float): HitZone? {
    // голова и шляпа
    if (hypot(lx, ly + 40f * u) <= 48f * u) return HitZone.HEAD
    if (abs(lx) <= 58f * u && ly in (-108f * u)..(-62f * u)) return HitZone.HEAD
    // руки
    if (lx in (-139f * u)..(-40f * u) && abs(ly - 23f * u) <= 26f * u) return HitZone.LEFT_ARM
    if (lx in (40f * u)..(139f * u) && abs(ly - 23f * u) <= 26f * u) return HitZone.RIGHT_ARM
    // туловище и шест
    if (abs(lx) <= 50f * u && ly in (-4f * u)..(118f * u)) return HitZone.BODY
    if (abs(lx) <= 14f * u && ly in (118f * u)..(200f * u)) return HitZone.BODY
    return null
}

@Composable
fun ScarecrowArcheryScreen(
    repository: GameRepository,
    soundPlayer: SoundEffectPlayer
) {
    val context = LocalContext.current
    val soundManager = remember(soundPlayer) { SoundManager.getInstance(context, soundPlayer) }
    val soundHelper = remember(context, soundPlayer, soundManager) {
        ArcherySoundHelper(context, soundPlayer, soundManager)
    }
    val haptics = rememberHaptics()
    val coroutineScope = rememberCoroutineScope()

    val prefs = remember { context.getSharedPreferences("playground_prefs", Context.MODE_PRIVATE) }
    var isFirstLaunch by remember { mutableStateOf(prefs.getBoolean("first_launch_archery", true)) }
    var lastInteractionTime by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var showIdleHint by remember { mutableStateOf(false) }

    // Счётчик попаданий (0..7)
    var hitDotsCount by remember { mutableIntStateOf(0) }

    // Анимации чучела
    val scarecrowIdleTransition = rememberInfiniteTransition(label = "scarecrowIdle")
    val idleSwayDeg by scarecrowIdleTransition.animateFloat(
        initialValue = -2.2f,
        targetValue = 2.2f,
        animationSpec = infiniteRepeatable(
            animation = tween(2400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "idleSway"
    )
    val skyShift by scarecrowIdleTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(animation = tween(120_000, easing = LinearEasing)),
        label = "skyShift"
    )

    val scarecrowWobbleAngle = remember { Animatable(0f) }
    val scarecrowHatOffsetY = remember { Animatable(0f) }
    val scarecrowEyesScale = remember { Animatable(1.0f) }
    val scarecrowLeftArmWave = remember { Animatable(0f) }
    val scarecrowRightArmWave = remember { Animatable(0f) }
    val scarecrowSpinAngle = remember { Animatable(0f) }

    // Лук: натяжение тетивы
    var bowCenterPx by remember { mutableStateOf(Offset.Zero) }
    var isDraggingBow by remember { mutableStateOf(false) }
    var bowDragOffsetPx by remember { mutableStateOf(Offset.Zero) } // относительно центра лука

    // Дрожание тетивы после выстрела и перезарядка
    var vibDir by remember { mutableStateOf(Offset(0f, 1f)) }
    var vibAmpPx by remember { mutableFloatStateOf(0f) }
    var vibT by remember { mutableFloatStateOf(0f) }
    var stringVibPx by remember { mutableFloatStateOf(0f) }
    var reloadSec by remember { mutableFloatStateOf(0f) }

    // Стрелы
    val flyingArrows = remember { mutableStateListOf<FlyingArrow>() }
    val stuckArrows = remember { mutableStateListOf<StuckArrow>() }
    val groundArrows = remember { mutableStateListOf<StuckArrow>() }
    var frameTick by remember { mutableIntStateOf(0) }

    // Частицы
    val particles = remember { mutableStateListOf<ArcheryParticle>() }
    val confetti = remember { com.example.shared.ConfettiSystem() }

    // Режим мишени: стоит на месте или проезжает справа налево
    var movingMode by remember { mutableStateOf(false) }
    var scarecrowXFrac by remember { mutableFloatStateOf(0.5f) }
    var scarecrowVxPx by remember { mutableFloatStateOf(0f) }
    var canvasWidthPx by remember { mutableFloatStateOf(0f) }
    var canvasHeightPx by remember { mutableFloatStateOf(0f) }
    val dens = LocalDensity.current.density

    var scarecrowCenterPx by remember { mutableStateOf(Offset.Zero) }
    var scarecrowScale by remember { mutableFloatStateOf(1f) }

    LaunchedEffect(lastInteractionTime) {
        showIdleHint = false
        delay(6000)
        showIdleHint = true
    }

    fun spawnPuff(at: Offset, head: Boolean) {
        repeat(if (head) 9 else 7) {
            val a = Random.nextFloat() * 2f * PI.toFloat()
            val sp = (Random.nextFloat() * 220f + 70f) * dens / 2.75f
            particles.add(
                ArcheryParticle(
                    x = at.x, y = at.y, vx = cos(a) * sp, vy = sin(a) * sp - 60f,
                    color = if (it % 2 == 0) Color(0xFFFFE082) else Color(0xFFD7CCC8),
                    radius = (Random.nextFloat() * 4f + 4f) * dens
                )
            )
        }
        particles.add(ArcheryParticle(x = at.x, y = at.y, vx = 0f, vy = 0f, color = ColorWhite, radius = 8f * dens, lifeSec = 0.35f, ring = true))
        while (particles.size > 40) particles.removeAt(0)
    }

    fun shoot(from: Offset, velocity: Offset, power: Float) {
        if (flyingArrows.size >= MAX_FLYING) flyingArrows.removeAt(0)
        flyingArrows.add(
            FlyingArrow(
                id = System.nanoTime(),
                position = from,
                velocity = velocity,
                angleDeg = atan2(velocity.y, velocity.x) * 180f / PI.toFloat()
            )
        )
        reloadSec = RELOAD_SEC
        soundHelper.playShoot(power)
        haptics.vibrate(20)
    }

    // Цикл физики
    LaunchedEffect(Unit) {
        var lastTimeNanos = 0L
        while (isActive) {
            withFrameNanosEco { nowNanos ->
                if (lastTimeNanos == 0L) {
                    lastTimeNanos = nowNanos
                    return@withFrameNanosEco
                }
                val dt = ((nowNanos - lastTimeNanos) / 1_000_000_000f).coerceIn(0.001f, 0.033f)
                lastTimeNanos = nowNanos
                frameTick++

                // Движение чучела (режим «мишень едет»)
                if (movingMode) {
                    scarecrowXFrac -= dt * 0.13f
                    scarecrowVxPx = -0.13f * canvasWidthPx
                    if (scarecrowXFrac < -0.3f) {
                        scarecrowXFrac = 1.3f
                        stuckArrows.clear()
                        soundHelper.playScarecrowGiggle()
                    }
                } else {
                    scarecrowVxPx = 0f
                    if (abs(scarecrowXFrac - 0.5f) > 0.003f) {
                        scarecrowXFrac += (0.5f - scarecrowXFrac) * min(1f, dt * 4f)
                    } else scarecrowXFrac = 0.5f
                }

                // Дрожание тетивы и перезарядка
                if (reloadSec > 0f) reloadSec = max(0f, reloadSec - dt)
                if (vibAmpPx > 0f) {
                    vibT += dt
                    val decay = exp(-8f * vibT)
                    stringVibPx = vibAmpPx * decay * cos(52f * vibT)
                    if (decay < 0.03f) { vibAmpPx = 0f; stringVibPx = 0f }
                }

                // Стрелы: подшаги, чтобы быстрая стрела не пролетала сквозь чучело
                val g = GRAVITY_DP * dens
                val u = dens * scarecrowScale
                val groundY = canvasHeightPx * 0.84f
                val iter = flyingArrows.iterator()
                while (iter.hasNext()) {
                    val arrow = iter.next()
                    arrow.ageSec += dt
                    val speed = arrow.velocity.getDistance()
                    val steps = ceil(speed * dt / (9f * dens)).toInt().coerceIn(1, 14)
                    val sdt = dt / steps
                    var finished = false
                    for (s in 0 until steps) {
                        arrow.velocity = Offset(arrow.velocity.x, arrow.velocity.y + g * sdt)
                        arrow.position = Offset(arrow.position.x + arrow.velocity.x * sdt, arrow.position.y + arrow.velocity.y * sdt)

                        if (scarecrowCenterPx != Offset.Zero) {
                            val dx = arrow.position.x - scarecrowCenterPx.x
                            val dy = arrow.position.y - scarecrowCenterPx.y
                            val ang = (scarecrowWobbleAngle.value + idleSwayDeg + scarecrowSpinAngle.value) * PI.toFloat() / 180f
                            val lx = dx * cos(ang) + dy * sin(ang)
                            val ly = -dx * sin(ang) + dy * cos(ang)
                            val zone = hitZoneAt(lx, ly, u)
                            if (zone != null) {
                                arrow.angleDeg = atan2(arrow.velocity.y, arrow.velocity.x) * 180f / PI.toFloat()
                                val head = zone == HitZone.HEAD
                                soundHelper.playHit(head)
                                haptics.vibrate(25)
                                spawnPuff(arrow.position, head)

                                coroutineScope.launch {
                                    when (zone) {
                                        HitZone.HEAD -> {
                                            soundHelper.playScarecrowGiggle()
                                            launch {
                                                scarecrowHatOffsetY.animateTo(-45f * dens / 2.75f, tween(150, easing = FastOutSlowInEasing))
                                                scarecrowHatOffsetY.animateTo(0f, spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessMedium))
                                            }
                                            launch {
                                                scarecrowEyesScale.animateTo(1.4f, tween(150))
                                                scarecrowEyesScale.animateTo(1.0f, tween(250))
                                            }
                                            confetti.stars(arrow.position.x, arrow.position.y, 8)
                                        }
                                        HitZone.BODY -> {
                                            soundHelper.playWobble()
                                            scarecrowWobbleAngle.animateTo(7f, tween(120))
                                            scarecrowWobbleAngle.animateTo(-7f, tween(150))
                                            scarecrowWobbleAngle.animateTo(4f, tween(150))
                                            scarecrowWobbleAngle.animateTo(0f, tween(180))
                                        }
                                        HitZone.LEFT_ARM -> {
                                            soundHelper.playWobble()
                                            scarecrowLeftArmWave.animateTo(18f, tween(120))
                                            scarecrowLeftArmWave.animateTo(-12f, tween(150))
                                            scarecrowLeftArmWave.animateTo(0f, tween(180))
                                        }
                                        HitZone.RIGHT_ARM -> {
                                            soundHelper.playWobble()
                                            scarecrowRightArmWave.animateTo(-18f, tween(120))
                                            scarecrowRightArmWave.animateTo(12f, tween(150))
                                            scarecrowRightArmWave.animateTo(0f, tween(180))
                                        }
                                    }
                                }

                                // Стрела втыкается чуть глубже точки касания, в системе координат чучела
                                val dirX = cos(arrow.angleDeg * PI.toFloat() / 180f)
                                val dirY = sin(arrow.angleDeg * PI.toFloat() / 180f)
                                val ex = dx + dirX * 6f * dens
                                val ey = dy + dirY * 6f * dens
                                if (stuckArrows.size >= 10) stuckArrows.removeAt(0)
                                stuckArrows.add(
                                    StuckArrow(
                                        id = arrow.id,
                                        localOffset = Offset(ex * cos(ang) + ey * sin(ang), -ex * sin(ang) + ey * cos(ang)),
                                        angleDeg = arrow.angleDeg - ang * 180f / PI.toFloat(),
                                        hitZone = zone
                                    )
                                )

                                val nextHits = hitDotsCount + 1
                                if (nextHits >= 7) {
                                    hitDotsCount = 0
                                    soundHelper.playFanfare()
                                    coroutineScope.launch {
                                        scarecrowSpinAngle.animateTo(360f, tween(800, easing = FastOutSlowInEasing))
                                        scarecrowSpinAngle.snapTo(0f)
                                    }
                                    stuckArrows.forEach { stuck ->
                                        stuck.isBlowingAway = true
                                        stuck.blowAwayVx = (Random.nextFloat() - 0.5f) * 600f * dens / 2.75f
                                        stuck.blowAwayVy = (-Random.nextFloat() * 400f - 150f) * dens / 2.75f
                                    }
                                    confetti.burst(scarecrowCenterPx.x, scarecrowCenterPx.y, 40)
                                    confetti.stars(scarecrowCenterPx.x, scarecrowCenterPx.y, 10)
                                } else {
                                    hitDotsCount = nextHits
                                }
                                finished = true
                                break
                            }
                        }

                        if (arrow.velocity.y > 0f && arrow.position.y >= groundY) {
                            soundHelper.playThud()
                            spawnPuff(Offset(arrow.position.x, groundY), false)
                            groundArrows.add(
                                StuckArrow(
                                    id = arrow.id,
                                    localOffset = Offset(arrow.position.x, groundY),
                                    angleDeg = run {
                                        // воткнулась в траву наклонно: сохраняем сторону, откуда прилетела (раньше всегда «вправо»)
                                        val a = atan2(arrow.velocity.y, arrow.velocity.x) * 180f / PI.toFloat()
                                        if (arrow.velocity.x >= 0f) a.coerceIn(45f, 85f) else a.coerceIn(95f, 135f)
                                    },
                                    hitZone = null
                                )
                            )
                            finished = true
                            break
                        }
                    }
                    if (!finished) {
                        arrow.angleDeg = atan2(arrow.velocity.y, arrow.velocity.x) * 180f / PI.toFloat()
                        arrow.trail.addLast(arrow.position)
                        while (arrow.trail.size > MAX_TRAIL) arrow.trail.removeFirst()
                        if (arrow.position.x < -150f * dens || arrow.position.x > canvasWidthPx + 150f * dens || arrow.position.y > canvasHeightPx + 200f * dens) {
                            finished = true
                        }
                    }
                    if (finished) iter.remove()
                }

                // Частицы
                for (i in particles.indices.reversed()) {
                    val p = particles[i]
                    p.ageSec += dt
                    if (p.ring) {
                        p.radius += 380f * dens / 2.75f * dt
                    } else {
                        p.vy += 800f * dens / 2.75f * dt
                        p.x += p.vx * dt
                        p.y += p.vy * dt
                    }
                    p.alpha = (1.0f - p.ageSec / p.lifeSec).coerceIn(0f, 1f)
                    if (p.ageSec >= p.lifeSec) particles.removeAt(i)
                }

                // Улетающие стрелы
                for (i in stuckArrows.indices.reversed()) {
                    val st = stuckArrows[i]
                    if (st.isBlowingAway) {
                        st.localOffset = Offset(st.localOffset.x + st.blowAwayVx * dt, st.localOffset.y + st.blowAwayVy * dt)
                        st.blowAwayVy += 600f * dens / 2.75f * dt
                        st.alpha -= dt * 1.8f
                        if (st.alpha <= 0f) stuckArrows.removeAt(i)
                    }
                }

                // Стрелы в траве гаснут через 3 с
                val nowMs = System.currentTimeMillis()
                for (i in groundArrows.indices.reversed()) {
                    val ga = groundArrows[i]
                    if (nowMs - ga.timestamp > 3000L) {
                        ga.alpha -= dt * 2f
                        if (ga.alpha <= 0f) groundArrows.removeAt(i)
                    }
                }
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = {
                        // Лёгкий режим: тап по экрану — стрела сама летит в чучело
                        if (reloadSec <= 0f && bowCenterPx != Offset.Zero && scarecrowCenterPx != Offset.Zero) {
                            val tf = 0.55f
                            val gp = GRAVITY_DP * dens
                            val tx = scarecrowCenterPx.x + scarecrowVxPx * tf + (Random.nextFloat() - 0.5f) * 50f * dens / 2.75f
                            val ty = scarecrowCenterPx.y + (Random.nextFloat() - 0.5f) * 40f * dens / 2.75f
                            val p0 = bowCenterPx
                            shoot(p0, Offset((tx - p0.x) / tf, (ty - p0.y) / tf - 0.5f * gp * tf), 0.8f)
                        }
                    },
                    onPress = {
                        lastInteractionTime = System.currentTimeMillis()
                        showIdleHint = false
                        if (isFirstLaunch) {
                            isFirstLaunch = false
                            prefs.edit().putBoolean("first_launch_archery", false).apply()
                        }
                    }
                )
            }
    ) {
        // Главный холст: фон, чучело, лук, стрелы, частицы
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    val maxPullDistPx = MAX_PULL_DP.dp.toPx()
                    val minPullDistPx = MIN_PULL_DP.dp.toPx()

                    detectDragGestures(
                        onDragStart = {
                            lastInteractionTime = System.currentTimeMillis()
                            showIdleHint = false
                            if (isFirstLaunch) {
                                isFirstLaunch = false
                                prefs.edit().putBoolean("first_launch_archery", false).apply()
                            }
                            isDraggingBow = true
                            bowDragOffsetPx = Offset.Zero
                            vibAmpPx = 0f
                            stringVibPx = 0f
                            soundHelper.playBowPull()
                            haptics.vibrate(15)
                        },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            if (isDraggingBow) {
                                lastInteractionTime = System.currentTimeMillis()
                                // тянуть можно в любую сторону; стрела полетит противоположно, но всегда немного вверх
                                val next = bowDragOffsetPx + dragAmount
                                val dist = next.getDistance()
                                bowDragOffsetPx = if (dist > maxPullDistPx) next * (maxPullDistPx / dist) else next
                            }
                        },
                        onDragEnd = {
                            if (isDraggingBow) {
                                val pullDistance = bowDragOffsetPx.getDistance()
                                val aimed = aimPull(bowDragOffsetPx)
                                val pullDirection = if (pullDistance > 0f) upwardPull(aimed / pullDistance) else Offset(0f, 1f)
                                val power = (pullDistance / maxPullDistPx).coerceIn(0f, 1f)

                                if (pullDistance >= minPullDistPx && reloadSec <= 0f) {
                                    val start = bowCenterPx - pullDirection * 20f * dens / 2.75f
                                    var v = -pullDirection * launchSpeed(power, GRAVITY_DP * dens, bowCenterPx.y)
                                    if (scarecrowCenterPx != Offset.Zero) {
                                        v = assistLaunch(
                                            start, v, GRAVITY_DP * dens,
                                            scarecrowCenterPx + Offset(0f, -10f * dens * scarecrowScale), scarecrowVxPx,
                                            110f * dens
                                        )
                                    }
                                    shoot(start, v, power)
                                    vibDir = pullDirection
                                    vibAmpPx = pullDistance * 0.55f
                                    vibT = 0f
                                } else if (pullDistance >= 1f) {
                                    soundManager.play("soft_no")
                                }

                                isDraggingBow = false
                                bowDragOffsetPx = Offset.Zero
                            }
                        },
                        onDragCancel = {
                            isDraggingBow = false
                            bowDragOffsetPx = Offset.Zero
                        }
                    )
                }
        ) {
            @Suppress("UNUSED_VARIABLE")
            val tick = frameTick // перерисовка каждый кадр, пока что-то летит
            val width = size.width
            val height = size.height

            canvasWidthPx = width
            canvasHeightPx = height
            val sCenter = Offset(width * scarecrowXFrac, height * 0.30f)
            scarecrowCenterPx = sCenter
            scarecrowScale = (width / (320f * density)).coerceIn(0.85f, 1.25f)

            val bWidth = width * 0.36f
            val bCenter = Offset(width / 2f, height * 0.68f)
            bowCenterPx = bCenter

            drawGardenBackground(width, height, skyShift)

            // Тень чучела на траве
            val poleBottom = sCenter.y + 200.dp.toPx() * scarecrowScale
            drawOval(
                color = Color(0x33000000).copy(alpha = 0.16f),
                topLeft = Offset(sCenter.x - 60.dp.toPx() * scarecrowScale, poleBottom - 8.dp.toPx()),
                size = Size(120.dp.toPx() * scarecrowScale, 18.dp.toPx())
            )

            val totalScarecrowAngle = scarecrowWobbleAngle.value + idleSwayDeg + scarecrowSpinAngle.value
            rotate(degrees = totalScarecrowAngle, pivot = sCenter) {
                drawPlasticineScarecrow(
                    center = sCenter,
                    scale = scarecrowScale,
                    hatOffsetY = scarecrowHatOffsetY.value,
                    eyesScale = scarecrowEyesScale.value,
                    leftArmAngle = scarecrowLeftArmWave.value,
                    rightArmAngle = scarecrowRightArmWave.value,
                    stuckArrows = stuckArrows
                )
            }

            groundArrows.forEach { ga ->
                drawStuckArrowItem(pos = ga.localOffset, angleDeg = ga.angleDeg, alpha = ga.alpha)
            }

            flyingArrows.forEach { fa ->
                drawArrowTrail(fa.trail)
                drawFlyingArrowItem(pos = fa.position, angleDeg = fa.angleDeg)
            }

            // Пунктир прицела и шкала силы
            val pullDist = bowDragOffsetPx.getDistance()
            val power = (pullDist / MAX_PULL_DP.dp.toPx()).coerceIn(0f, 1f)
            if (isDraggingBow && pullDist >= 20.dp.toPx()) {
                val pullDirection = upwardPull(aimPull(bowDragOffsetPx) / pullDist)
                drawDottedTrajectory(
                    startPos = bCenter - pullDirection * 20f * density / 2.75f,
                    initialVelocity = -pullDirection * launchSpeed(power, GRAVITY_DP * density, bCenter.y),
                    gravity = GRAVITY_DP * density,
                    power = power
                )
            }

            drawPlasticineBow(
                center = bCenter,
                width = bWidth,
                dragOffset = aimPull(bowDragOffsetPx),
                stringVib = vibDir * stringVibPx,
                power = power,
                isDragging = isDraggingBow,
                showArrow = isDraggingBow || (reloadSec <= 0f && flyingArrows.isEmpty())
            )

            // Частицы и кольца удара
            particles.forEach { p ->
                if (p.ring) {
                    drawCircle(
                        color = ColorWhite.copy(alpha = p.alpha * 0.9f),
                        radius = p.radius,
                        center = Offset(p.x, p.y),
                        style = Stroke(width = 3.dp.toPx() * p.alpha + 1f)
                    )
                } else {
                    drawCircle(color = p.color.copy(alpha = p.alpha), radius = p.radius, center = Offset(p.x, p.y))
                    drawCircle(
                        color = ColorInk.copy(alpha = p.alpha * 0.7f),
                        radius = p.radius,
                        center = Offset(p.x, p.y),
                        style = Stroke(width = 1.5.dp.toPx())
                    )
                }
            }
        }

        com.example.shared.ConfettiOverlay(confetti)

        // Верхняя панель: 7 звёздочек и кнопки
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Место под «домик» (его ставит MainActivity)
            Spacer(modifier = Modifier.size(76.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .background(ColorWhite.copy(alpha = 0.88f), ShapeCard)
                    .border(BorderStroke(2.5.dp, ColorInk), ShapeCard)
                    .padding(horizontal = 12.dp, vertical = 7.dp)
            ) {
                for (i in 0 until 7) {
                    val filled = i < hitDotsCount
                    val pop by animateFloatAsState(
                        targetValue = if (filled) 1f else 0.82f,
                        animationSpec = spring(dampingRatio = 0.4f, stiffness = Spring.StiffnessMedium),
                        label = "starPop"
                    )
                    Canvas(modifier = Modifier.size(24.dp)) {
                        drawStarSticker(
                            center = Offset(size.width / 2f, size.height / 2f),
                            radius = size.minDimension / 2f * 0.9f * pop,
                            alpha = 1f,
                            fill = if (filled) ColorYellow else ColorBgSoft
                        )
                    }
                }
            }

            // Метла: стряхнуть все стрелы одним нажатием
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(72.dp)
                    .border(BorderStroke(3.dp, ColorInk), ShapeButton)
                    .background(ColorYellow, ShapeButton)
                    .clip(ShapeButton)
                    .plasticineClickable(haptics = haptics) {
                        soundHelper.playWhoosh()
                        haptics.vibrateShort()
                        stuckArrows.forEach { stuck ->
                            stuck.isBlowingAway = true
                            stuck.blowAwayVx = (Random.nextFloat() * 450f + 350f) * dens / 2.75f
                            stuck.blowAwayVy = (-Random.nextFloat() * 150f - 50f) * dens / 2.75f
                        }
                        groundArrows.clear()
                        hitDotsCount = 0
                        coroutineScope.launch {
                            scarecrowWobbleAngle.animateTo(10f, tween(150))
                            scarecrowWobbleAngle.animateTo(-10f, tween(180))
                            scarecrowWobbleAngle.animateTo(0f, tween(200))
                        }
                    }
                    .testTag("archery_clean_broom_btn")
            ) {
                Canvas(modifier = Modifier.size(40.dp)) { drawBroomIcon() }
            }
        }

        // Режим мишени: стоит / проезжает справа налево
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 92.dp, end = 16.dp)
                .size(72.dp)
                .border(BorderStroke(3.dp, ColorInk), ShapeButton)
                .background(if (movingMode) ColorOrange else ColorWhite, ShapeButton)
                .clip(ShapeButton)
                .plasticineClickable(haptics = haptics) {
                    movingMode = !movingMode
                    stuckArrows.clear()
                    groundArrows.clear()
                    hitDotsCount = 0
                    soundHelper.playWhoosh()
                    haptics.vibrateShort()
                    coroutineScope.launch {
                        scarecrowWobbleAngle.animateTo(8f, tween(120))
                        scarecrowWobbleAngle.animateTo(-8f, tween(150))
                        scarecrowWobbleAngle.animateTo(0f, tween(150))
                    }
                    if (movingMode) scarecrowXFrac = 1.1f
                }
                .testTag("archery_mode_btn")
        ) {
            Canvas(modifier = Modifier.size(44.dp)) { drawTargetModeIcon(moving = movingMode) }
        }

        // Подсказка-рука: потяни тетиву вниз и отпусти
        if (isFirstLaunch || showIdleHint) {
            HintHand(
                from = Offset(bowCenterPx.x / dens, bowCenterPx.y / dens),
                to = Offset(bowCenterPx.x / dens, bowCenterPx.y / dens + 90f),
                mode = "drag",
                delayMs = if (isFirstLaunch) 1200L else 200L
            )
        }
    }
}

/**
 * 🌾 Пластилиновое чучело с четырьмя зонами попадания (зоны — в hitZoneAt).
 */
private fun DrawScope.drawPlasticineScarecrow(
    center: Offset,
    scale: Float,
    hatOffsetY: Float,
    eyesScale: Float,
    leftArmAngle: Float,
    rightArmAngle: Float,
    stuckArrows: List<StuckArrow>
) {
    val inkStroke = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)

    // 1. Wooden Cross Pole (Support Post)
    val poleW = 18.dp.toPx() * scale
    val poleH = 240.dp.toPx() * scale
    drawRoundRect(
        color = Color(0xFF8D6E63),
        topLeft = Offset(center.x - poleW / 2, center.y - 40.dp.toPx() * scale),
        size = Size(poleW, poleH),
        cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx())
    )
    drawRoundRect(
        color = ColorInk,
        topLeft = Offset(center.x - poleW / 2, center.y - 40.dp.toPx() * scale),
        size = Size(poleW, poleH),
        cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx()),
        style = inkStroke
    )

    // 2. Arms (Left & Right with wave angles)
    val armBarW = 85.dp.toPx() * scale
    val armBarH = 26.dp.toPx() * scale

    // Left Arm (Shirt sleeve + Straw tuft)
    rotate(degrees = leftArmAngle, pivot = Offset(center.x - 40.dp.toPx() * scale, center.y + 10.dp.toPx() * scale)) {
        val leftX = center.x - 40.dp.toPx() * scale - armBarW
        val leftY = center.y + 10.dp.toPx() * scale
        // Sleeve
        drawRoundRect(
            color = Color(0xFFFFD54F),
            topLeft = Offset(leftX, leftY),
            size = Size(armBarW, armBarH),
            cornerRadius = CornerRadius(12.dp.toPx(), 12.dp.toPx())
        )
        drawRoundRect(
            color = ColorInk,
            topLeft = Offset(leftX, leftY),
            size = Size(armBarW, armBarH),
            cornerRadius = CornerRadius(12.dp.toPx(), 12.dp.toPx()),
            style = inkStroke
        )
        // Straw hand tuft
        drawCircle(
            color = Color(0xFFFFE082),
            radius = 14.dp.toPx() * scale,
            center = Offset(leftX, leftY + armBarH / 2)
        )
        drawCircle(
            color = ColorInk,
            radius = 14.dp.toPx() * scale,
            center = Offset(leftX, leftY + armBarH / 2),
            style = inkStroke
        )
    }

    // Right Arm (Shirt sleeve + Straw tuft)
    rotate(degrees = rightArmAngle, pivot = Offset(center.x + 40.dp.toPx() * scale, center.y + 10.dp.toPx() * scale)) {
        val rightX = center.x + 40.dp.toPx() * scale
        val rightY = center.y + 10.dp.toPx() * scale
        // Sleeve
        drawRoundRect(
            color = Color(0xFFFFD54F),
            topLeft = Offset(rightX, rightY),
            size = Size(armBarW, armBarH),
            cornerRadius = CornerRadius(12.dp.toPx(), 12.dp.toPx())
        )
        drawRoundRect(
            color = ColorInk,
            topLeft = Offset(rightX, rightY),
            size = Size(armBarW, armBarH),
            cornerRadius = CornerRadius(12.dp.toPx(), 12.dp.toPx()),
            style = inkStroke
        )
        // Straw hand tuft
        drawCircle(
            color = Color(0xFFFFE082),
            radius = 14.dp.toPx() * scale,
            center = Offset(rightX + armBarW, rightY + armBarH / 2)
        )
        drawCircle(
            color = ColorInk,
            radius = 14.dp.toPx() * scale,
            center = Offset(rightX + armBarW, rightY + armBarH / 2),
            style = inkStroke
        )
    }

    // Соломенные пучки из рукавов и из-под шляпы
    for (k in -1..1) {
        val sx = center.x - 40.dp.toPx() * scale - armBarW - 8.dp.toPx() * scale
        val sy = center.y + 10.dp.toPx() * scale + armBarH / 2
        drawLine(Color(0xFFFFCA28), Offset(sx, sy), Offset(sx - 14.dp.toPx() * scale, sy + k * 8.dp.toPx() * scale), strokeWidth = 2.5.dp.toPx(), cap = StrokeCap.Round)
        val rx = center.x + 40.dp.toPx() * scale + armBarW + 8.dp.toPx() * scale
        drawLine(Color(0xFFFFCA28), Offset(rx, sy), Offset(rx + 14.dp.toPx() * scale, sy + k * 8.dp.toPx() * scale), strokeWidth = 2.5.dp.toPx(), cap = StrokeCap.Round)
    }

    // 3. Body (Straw Burlap Shirt with cute patches)
    val bodyW = 90.dp.toPx() * scale
    val bodyH = 110.dp.toPx() * scale
    val bodyTopLeft = Offset(center.x - bodyW / 2, center.y)

    drawRoundRect(
        color = Color(0xFFFFCA28),
        topLeft = bodyTopLeft,
        size = Size(bodyW, bodyH),
        cornerRadius = CornerRadius(20.dp.toPx(), 20.dp.toPx())
    )
    drawRoundRect(
        color = ColorInk,
        topLeft = bodyTopLeft,
        size = Size(bodyW, bodyH),
        cornerRadius = CornerRadius(20.dp.toPx(), 20.dp.toPx()),
        style = inkStroke
    )

    // Cute pink plasticine patch with stitches
    val patchW = 24.dp.toPx() * scale
    val patchTopLeft = Offset(center.x - 26.dp.toPx() * scale, center.y + 36.dp.toPx() * scale)
    drawRoundRect(
        color = ColorPink,
        topLeft = patchTopLeft,
        size = Size(patchW, patchW),
        cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
    )
    drawRoundRect(
        color = ColorInk,
        topLeft = patchTopLeft,
        size = Size(patchW, patchW),
        cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
        style = Stroke(width = 2.dp.toPx())
    )

    // Rope Belt
    drawLine(
        color = Color(0xFF6D4C41),
        start = Offset(bodyTopLeft.x, bodyTopLeft.y + bodyH * 0.72f),
        end = Offset(bodyTopLeft.x + bodyW, bodyTopLeft.y + bodyH * 0.72f),
        strokeWidth = 6.dp.toPx() * scale,
        cap = StrokeCap.Round
    )

    // 4. Head (Burlap sphere, button eyes, embroidered smile, rosy cheeks)
    val headRadius = 40.dp.toPx() * scale
    val headCenter = Offset(center.x, center.y - 40.dp.toPx() * scale)

    drawCircle(
        color = Color(0xFFFFF9C4),
        radius = headRadius,
        center = headCenter
    )
    drawCircle(
        color = ColorInk,
        radius = headRadius,
        center = headCenter,
        style = inkStroke
    )

    // Rosy pink cheeks
    drawCircle(
        color = ColorPink.copy(alpha = 0.5f),
        radius = 8.dp.toPx() * scale,
        center = Offset(headCenter.x - 22.dp.toPx() * scale, headCenter.y + 8.dp.toPx() * scale)
    )
    drawCircle(
        color = ColorPink.copy(alpha = 0.5f),
        radius = 8.dp.toPx() * scale,
        center = Offset(headCenter.x + 22.dp.toPx() * scale, headCenter.y + 8.dp.toPx() * scale)
    )

    // Button Eyes (Brown with stitched cross)
    val eyeR = 7.dp.toPx() * scale * eyesScale
    val leftEyeCenter = Offset(headCenter.x - 14.dp.toPx() * scale, headCenter.y - 6.dp.toPx() * scale)
    val rightEyeCenter = Offset(headCenter.x + 14.dp.toPx() * scale, headCenter.y - 6.dp.toPx() * scale)

    // Left Eye
    drawCircle(color = Color(0xFF4E342E), radius = eyeR, center = leftEyeCenter)
    drawCircle(color = ColorInk, radius = eyeR, center = leftEyeCenter, style = Stroke(width = 1.5.dp.toPx()))
    drawLine(color = ColorWhite, start = Offset(leftEyeCenter.x - eyeR * 0.5f, leftEyeCenter.y), end = Offset(leftEyeCenter.x + eyeR * 0.5f, leftEyeCenter.y), strokeWidth = 1.5.dp.toPx())

    // Right Eye
    drawCircle(color = Color(0xFF4E342E), radius = eyeR, center = rightEyeCenter)
    drawCircle(color = ColorInk, radius = eyeR, center = rightEyeCenter, style = Stroke(width = 1.5.dp.toPx()))
    drawLine(color = ColorWhite, start = Offset(rightEyeCenter.x - eyeR * 0.5f, rightEyeCenter.y), end = Offset(rightEyeCenter.x + eyeR * 0.5f, rightEyeCenter.y), strokeWidth = 1.5.dp.toPx())

    // Happy embroidered smile
    val smilePath = Path().apply {
        moveTo(headCenter.x - 14.dp.toPx() * scale, headCenter.y + 14.dp.toPx() * scale)
        quadraticBezierTo(headCenter.x, headCenter.y + 26.dp.toPx() * scale, headCenter.x + 14.dp.toPx() * scale, headCenter.y + 14.dp.toPx() * scale)
    }
    drawPath(smilePath, color = ColorInk, style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round))

    // 5. Straw Hat (Bounces on head hit)
    val hatCenter = Offset(headCenter.x, headCenter.y - 32.dp.toPx() * scale + hatOffsetY)
    val brimW = 110.dp.toPx() * scale
    val brimH = 22.dp.toPx() * scale
    val crownW = 55.dp.toPx() * scale
    val crownH = 35.dp.toPx() * scale

    // Hat Crown
    drawRoundRect(
        color = Color(0xFFFFB74D),
        topLeft = Offset(hatCenter.x - crownW / 2, hatCenter.y - crownH),
        size = Size(crownW, crownH),
        cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx())
    )
    drawRoundRect(
        color = ColorInk,
        topLeft = Offset(hatCenter.x - crownW / 2, hatCenter.y - crownH),
        size = Size(crownW, crownH),
        cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx()),
        style = inkStroke
    )

    // Colored Ribbon Band
    drawRoundRect(
        color = ColorPink,
        topLeft = Offset(hatCenter.x - crownW / 2, hatCenter.y - 12.dp.toPx() * scale),
        size = Size(crownW, 10.dp.toPx() * scale),
        cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
    )
    drawRoundRect(
        color = ColorInk,
        topLeft = Offset(hatCenter.x - crownW / 2, hatCenter.y - 12.dp.toPx() * scale),
        size = Size(crownW, 10.dp.toPx() * scale),
        cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
        style = Stroke(width = 2.dp.toPx())
    )

    // Hat Brim
    drawOval(
        color = Color(0xFFFFCC80),
        topLeft = Offset(hatCenter.x - brimW / 2, hatCenter.y - brimH / 2),
        size = Size(brimW, brimH)
    )
    drawOval(
        color = ColorInk,
        topLeft = Offset(hatCenter.x - brimW / 2, hatCenter.y - brimH / 2),
        size = Size(brimW, brimH),
        style = inkStroke
    )

    // 6. Stuck Arrows & Star Stickers (Rendered in Scarecrow's local frame)
    stuckArrows.forEach { stuck ->
        drawStuckArrowItem(
            pos = center + stuck.localOffset,
            angleDeg = stuck.angleDeg,
            alpha = stuck.alpha
        )
    }
}

/**
 * 🏹 Лук: изогнутые плечи, рукоять, тетива с дрожанием, шкала силы и стрела на тетиве.
 */
private fun DrawScope.drawPlasticineBow(
    center: Offset,
    width: Float,
    dragOffset: Offset,
    stringVib: Offset,
    power: Float,
    isDragging: Boolean,
    showArrow: Boolean
) {
    val u = density
    val inkStroke = Stroke(width = 3.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
    val halfW = width / 2f
    val archH = 58f * u

    // Плечи сгибаются: концы тянутся к тетиве, середина проседает
    val tipPull = Offset(dragOffset.x * 0.06f, dragOffset.y * 0.16f)
    val leftTip = Offset(center.x - halfW, center.y - 10f * u) + tipPull
    val rightTip = Offset(center.x + halfW, center.y - 10f * u) + tipPull
    val sag = dragOffset.y * 0.10f
    val c1 = Offset(center.x - halfW * 0.55f, center.y - archH * 1.28f + sag)
    val c2 = Offset(center.x + halfW * 0.55f, center.y - archH * 1.28f + sag)

    val bowArch = Path().apply {
        moveTo(leftTip.x, leftTip.y)
        cubicTo(c1.x, c1.y, c2.x, c2.y, rightTip.x, rightTip.y)
    }
    drawPath(bowArch, color = ColorInk, style = Stroke(width = 16.dp.toPx(), cap = StrokeCap.Round))
    drawPath(bowArch, color = Color(0xFFA1887F), style = Stroke(width = 11.dp.toPx(), cap = StrokeCap.Round))
    drawPath(bowArch, color = Color(0xFFD7B8A0), style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round))

    // Рукоять посередине дуги (точка кривой Безье при t = 0,5)
    val midX = (leftTip.x + 3f * c1.x + 3f * c2.x + rightTip.x) / 8f
    val midY = (leftTip.y + 3f * c1.y + 3f * c2.y + rightTip.y) / 8f
    val gripW = 18f * u
    val gripH = 34f * u
    drawRoundRect(
        color = Color(0xFF6D4C41),
        topLeft = Offset(midX - gripW / 2f, midY - gripH / 2f),
        size = Size(gripW, gripH),
        cornerRadius = CornerRadius(7f * u, 7f * u)
    )
    drawRoundRect(
        color = ColorInk,
        topLeft = Offset(midX - gripW / 2f, midY - gripH / 2f),
        size = Size(gripW, gripH),
        cornerRadius = CornerRadius(7f * u, 7f * u),
        style = Stroke(width = 2.5.dp.toPx())
    )
    for (k in -1..1) {
        drawLine(
            color = ColorInk.copy(alpha = 0.6f),
            start = Offset(midX - gripW / 2f + 2f * u, midY + k * 8f * u),
            end = Offset(midX + gripW / 2f - 2f * u, midY + k * 8f * u),
            strokeWidth = 1.5.dp.toPx()
        )
    }

    // Наконечники плеч
    for (tip in listOf(leftTip, rightTip)) {
        drawCircle(color = Color(0xFF5D4037), radius = 7f * u, center = tip)
        drawCircle(color = ColorInk, radius = 7f * u, center = tip, style = Stroke(width = 2.dp.toPx()))
    }

    // Тетива: V-образная, когда натянута, дрожит после выстрела
    val stringCenter = center + dragOffset + stringVib
    drawLine(color = ColorInk, start = leftTip, end = stringCenter, strokeWidth = 4.dp.toPx(), cap = StrokeCap.Round)
    drawLine(color = ColorInk, start = stringCenter, end = rightTip, strokeWidth = 4.dp.toPx(), cap = StrokeCap.Round)
    drawLine(color = Color(0xFFF5F5F5), start = leftTip, end = stringCenter, strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
    drawLine(color = Color(0xFFF5F5F5), start = stringCenter, end = rightTip, strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)

    // Стрела на тетиве
    if (showArrow) {
        val pullDist = dragOffset.getDistance()
        val dir = if (pullDist > 10f) -dragOffset / pullDist else Offset(0f, -1f)
        val tip = stringCenter + dir * (ARROW_LEN_DP * u)
        drawArrowGraphic(nock = stringCenter, tip = tip, alpha = 1f)
    }

    // Шкала силы: дуга вокруг пальца
    if (isDragging && power > 0.02f) {
        val r = 34f * u
        val topLeft = Offset(stringCenter.x - r, stringCenter.y - r)
        val sz = Size(r * 2f, r * 2f)
        drawArc(
            color = ColorWhite.copy(alpha = 0.55f), startAngle = -90f, sweepAngle = 330f, useCenter = false,
            topLeft = topLeft, size = sz, style = Stroke(width = 9.dp.toPx(), cap = StrokeCap.Round)
        )
        drawArc(
            color = androidx.compose.ui.graphics.lerp(ColorGreen, Color(0xFFFF7043), power), startAngle = -90f, sweepAngle = 330f * power, useCenter = false,
            topLeft = topLeft, size = sz, style = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round)
        )
    }
}

/** 🎯 Пунктир траектории: цвет зависит от силы, точки гаснут к концу. */
private fun DrawScope.drawDottedTrajectory(
    startPos: Offset,
    initialVelocity: Offset,
    gravity: Float,
    power: Float
) {
    val totalPoints = 22
    val dtStep = 0.07f
    val groundLimit = size.height * 0.84f
    val col = androidx.compose.ui.graphics.lerp(ColorYellow, Color(0xFFFF7043), power)
    for (i in 1..totalPoints) {
        val t = i * dtStep
        val px = startPos.x + initialVelocity.x * t
        val py = startPos.y + initialVelocity.y * t + 0.5f * gravity * t * t
        if (py > groundLimit && initialVelocity.y + gravity * t > 0f) break   // пунктир кончается у травы
        val alpha = (1.0f - i.toFloat() / (totalPoints + 1)).coerceIn(0.12f, 0.95f)
        val r = (5.5.dp.toPx() * (1f - i * 0.025f)).coerceAtLeast(2.2.dp.toPx())
        drawCircle(color = col.copy(alpha = alpha), radius = r, center = Offset(px, py))
        drawCircle(color = ColorInk.copy(alpha = alpha), radius = r, center = Offset(px, py), style = Stroke(width = 1.5.dp.toPx()))
    }
}

/** Белёсый след за летящей стрелой. */
private fun DrawScope.drawArrowTrail(trail: List<Offset>) {
    if (trail.size < 2) return
    for (i in 1 until trail.size) {
        val f = i.toFloat() / trail.size
        drawLine(
            color = ColorWhite.copy(alpha = f * 0.55f),
            start = trail[i - 1],
            end = trail[i],
            strokeWidth = (1f + 5f * f).dp.toPx(),
            cap = StrokeCap.Round
        )
    }
}

/** 🏹 Летящая стрела: pos — остриё. */
private fun DrawScope.drawFlyingArrowItem(pos: Offset, angleDeg: Float) {
    val dir = Offset(cos(angleDeg * PI.toFloat() / 180f), sin(angleDeg * PI.toFloat() / 180f))
    drawArrowGraphic(nock = pos - dir * (ARROW_LEN_DP * density), tip = pos, alpha = 1f)
}

/** 📍 Стрела, воткнувшаяся в чучело или в траву: pos — остриё. */
private fun DrawScope.drawStuckArrowItem(pos: Offset, angleDeg: Float, alpha: Float) {
    val dir = Offset(cos(angleDeg * PI.toFloat() / 180f), sin(angleDeg * PI.toFloat() / 180f))
    drawArrowGraphic(nock = pos - dir * (52f * density), tip = pos, alpha = alpha)
}

/** Деревянная стрела: древко, стальной наконечник, двухцветное оперение. */
private fun DrawScope.drawArrowGraphic(nock: Offset, tip: Offset, alpha: Float) {
    val d = tip - nock
    val len = d.getDistance()
    if (len < 1f) return
    val dir = d / len
    val nrm = Offset(-dir.y, dir.x)
    val u = density
    val inkStroke = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)

    // Древко
    val shaftEnd = tip - dir * (8f * u)
    drawLine(ColorInk.copy(alpha = alpha), nock, shaftEnd, strokeWidth = 6.dp.toPx(), cap = StrokeCap.Round)
    drawLine(Color(0xFFA1887F).copy(alpha = alpha), nock, shaftEnd, strokeWidth = 3.5.dp.toPx(), cap = StrokeCap.Round)
    drawLine(Color(0xFFD7B8A0).copy(alpha = alpha), nock + nrm * (-0.9f * u), shaftEnd + nrm * (-0.9f * u), strokeWidth = 1.2.dp.toPx())

    // Оперение: два пера разного цвета у хвоста
    for (side in intArrayOf(-1, 1)) {
        val s = side.toFloat()
        val feather = Path().apply {
            val p0 = nock + dir * (2f * u)
            moveTo(p0.x, p0.y)
            val p1 = nock - dir * (4f * u) + nrm * (s * 9f * u)
            lineTo(p1.x, p1.y)
            val p2 = nock + dir * (15f * u) + nrm * (s * 9f * u)
            lineTo(p2.x, p2.y)
            val p3 = nock + dir * (22f * u)
            lineTo(p3.x, p3.y)
            close()
        }
        drawPath(feather, color = (if (side < 0) ColorPink else Color(0xFFFFE082)).copy(alpha = alpha))
        drawPath(feather, color = ColorInk.copy(alpha = alpha), style = inkStroke)
    }

    // Наконечник
    val hb = tip - dir * (15f * u)
    val head = Path().apply {
        moveTo(tip.x, tip.y)
        val a = hb + nrm * (7f * u)
        lineTo(a.x, a.y)
        val b = hb + dir * (4f * u)
        lineTo(b.x, b.y)
        val c = hb - nrm * (7f * u)
        lineTo(c.x, c.y)
        close()
    }
    drawPath(head, color = Color(0xFFCFD8DC).copy(alpha = alpha))
    drawPath(head, color = ColorInk.copy(alpha = alpha), style = inkStroke)
}

/** 🌟 Звёздочка-стикер с контуром (счётчик попаданий). */
private fun DrawScope.drawStarSticker(
    center: Offset,
    radius: Float,
    alpha: Float,
    fill: Color = ColorYellow
) {
    val inkStroke = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
    val starPath = Path()
    val points = 5
    val innerRadius = radius * 0.48f
    for (i in 0 until points * 2) {
        val r = if (i % 2 == 0) radius else innerRadius
        val angle = i * PI.toFloat() / points - PI.toFloat() / 2f
        val x = center.x + r * cos(angle)
        val y = center.y + r * sin(angle)
        if (i == 0) starPath.moveTo(x, y) else starPath.lineTo(x, y)
    }
    starPath.close()
    drawPath(starPath, color = fill.copy(alpha = alpha))
    drawPath(starPath, color = ColorInk.copy(alpha = alpha), style = inkStroke)
    drawCircle(
        color = ColorWhite.copy(alpha = alpha * 0.8f),
        radius = radius * 0.2f,
        center = Offset(center.x - radius * 0.2f, center.y - radius * 0.2f)
    )
}

/** Иконка метлы (векторная, без эмодзи). */
private fun DrawScope.drawBroomIcon() {
    val w = size.width
    val ink = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
    // Палка
    drawLine(ColorInk, Offset(w * 0.82f, w * 0.06f), Offset(w * 0.5f, w * 0.56f), strokeWidth = 5.dp.toPx(), cap = StrokeCap.Round)
    drawLine(Color(0xFFA1887F), Offset(w * 0.82f, w * 0.06f), Offset(w * 0.5f, w * 0.56f), strokeWidth = 2.5.dp.toPx(), cap = StrokeCap.Round)
    // Щётка
    val brush = Path().apply {
        moveTo(w * 0.40f, w * 0.50f)
        lineTo(w * 0.64f, w * 0.60f)
        lineTo(w * 0.92f, w * 0.94f)
        lineTo(w * 0.10f, w * 0.88f)
        close()
    }
    drawPath(brush, color = Color(0xFFFFE082))
    drawPath(brush, color = ColorInk, style = ink)
    for (k in 0..2) {
        val x = w * (0.32f + k * 0.18f)
        drawLine(ColorInk.copy(alpha = 0.6f), Offset(x + w * 0.04f, w * 0.68f), Offset(x - w * 0.02f, w * 0.9f), strokeWidth = 1.5.dp.toPx())
    }
    drawLine(Color(0xFFE53935), Offset(w * 0.44f, w * 0.57f), Offset(w * 0.62f, w * 0.64f), strokeWidth = 3.5.dp.toPx(), cap = StrokeCap.Round)
}

/** Иконка режима: мишень на месте или мишень с полосками скорости. */
private fun DrawScope.drawTargetModeIcon(moving: Boolean) {
    val w = size.width
    val c = Offset(w * (if (moving) 0.62f else 0.5f), w * 0.5f)
    val r = w * (if (moving) 0.34f else 0.42f)
    val ink = Stroke(width = 2.5.dp.toPx())
    drawCircle(Color(0xFFE53935), r, c)
    drawCircle(ColorWhite, r * 0.68f, c)
    drawCircle(Color(0xFFE53935), r * 0.36f, c)
    drawCircle(ColorWhite, r * 0.12f, c)
    drawCircle(ColorInk, r, c, style = ink)
    if (moving) {
        for (k in 0..2) {
            val y = w * (0.28f + k * 0.22f)
            drawLine(ColorInk, Offset(w * 0.02f, y), Offset(w * (0.2f + 0.04f * k), y), strokeWidth = 3.dp.toPx(), cap = StrokeCap.Round)
        }
    }
}

/**
 * 🎨 Фон: небо с солнцем и плывущими облаками, дальние и ближние холмы, забор, трава с цветами.
 * shift — медленный сдвиг облаков 0..1.
 */
private fun DrawScope.drawGardenBackground(width: Float, height: Float, shift: Float) {
    val u = density
    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(Color(0xFF8FD3F4), Color(0xFFCDEBFA), Color(0xFFFFF3C4)),
            startY = 0f,
            endY = height * 0.55f
        ),
        size = Size(width, height)
    )

    // Солнце с вращающимися лучами
    val sun = Offset(width * 0.22f, height * 0.2f)
    drawCircle(
        brush = Brush.radialGradient(
            listOf(Color(0x66FFE9A0), Color(0x33FFE9A0), Color(0x00FFE9A0)),
            center = sun, radius = 120f * u
        ),
        radius = 120f * u, center = sun
    )
    rotate(degrees = shift * 720f, pivot = sun) {
        for (k in 0 until 10) {
            rotate(degrees = k * 36f, pivot = sun) {
                drawRoundRect(
                    color = Color(0xFFFFE082),
                    topLeft = Offset(sun.x - 4f * u, sun.y - 58f * u),
                    size = Size(8f * u, 18f * u),
                    cornerRadius = CornerRadius(4f * u, 4f * u)
                )
            }
        }
    }
    drawCircle(Color(0xFFFFD54F), 34f * u, sun)
    drawCircle(ColorInk, 34f * u, sun, style = Stroke(width = 3.dp.toPx()))
    // добрая мордочка солнышка
    drawCircle(ColorInk, 3.2f * u, Offset(sun.x - 11f * u, sun.y - 5f * u))
    drawCircle(ColorInk, 3.2f * u, Offset(sun.x + 11f * u, sun.y - 5f * u))
    drawArc(ColorInk, 20f, 140f, false, Offset(sun.x - 13f * u, sun.y - 3f * u), Size(26f * u, 18f * u), style = Stroke(2.4f * u, cap = StrokeCap.Round))
    drawCircle(Color(0x66FF8A65), 5f * u, Offset(sun.x - 20f * u, sun.y + 6f * u))
    drawCircle(Color(0x66FF8A65), 5f * u, Offset(sun.x + 20f * u, sun.y + 6f * u))

    // Облака, плывущие слева направо и по кругу
    val cloudY = floatArrayOf(0.10f, 0.19f, 0.07f)
    val cloudS = floatArrayOf(1.0f, 0.75f, 0.6f)
    for (i in 0 until 3) {
        val span = width + 260f * u
        val x = ((shift * (1f + i * 0.6f) * 6f + i * 0.37f) % 1f) * span - 130f * u
        val y = height * cloudY[i]
        val s = cloudS[i] * u
        for ((dx, dy, r) in listOf(Triple(-26f, 4f, 22f), Triple(0f, -6f, 28f), Triple(28f, 4f, 22f), Triple(8f, 10f, 22f))) {
            drawCircle(ColorInk.copy(alpha = 0.35f), (r + 2f) * s, Offset(x + dx * s, y + dy * s))
        }
        for ((dx, dy, r) in listOf(Triple(-26f, 4f, 22f), Triple(0f, -6f, 28f), Triple(28f, 4f, 22f), Triple(8f, 10f, 22f))) {
            drawCircle(ColorWhite, r * s, Offset(x + dx * s, y + dy * s))
        }
    }

    // Дальние холмы
    val far = Path().apply {
        moveTo(0f, height * 0.50f)
        quadraticBezierTo(width * 0.2f, height * 0.40f, width * 0.45f, height * 0.47f)
        quadraticBezierTo(width * 0.75f, height * 0.54f, width, height * 0.42f)
        lineTo(width, height)
        lineTo(0f, height)
        close()
    }
    drawPath(far, brush = Brush.verticalGradient(listOf(Color(0xFFC9EBC2), Color(0xFFA7D9A0)), startY = height * 0.40f, endY = height * 0.75f))

    // Ближний холм
    val hill = Path().apply {
        moveTo(0f, height * 0.54f)
        quadraticBezierTo(width * 0.3f, height * 0.48f, width * 0.65f, height * 0.52f)
        quadraticBezierTo(width * 0.85f, height * 0.55f, width, height * 0.51f)
        lineTo(width, height)
        lineTo(0f, height)
        close()
    }
    drawPath(hill, brush = Brush.verticalGradient(listOf(Color(0xFFAEDDB0), Color(0xFF8CCB8F)), startY = height * 0.48f, endY = height))
    drawPath(hill, color = ColorInk, style = Stroke(width = 3.dp.toPx()))

    // Забор
    val fenceY = height * 0.555f
    val postW = 16.dp.toPx()
    val postH = 42.dp.toPx()
    val stepX = width / 7f
    drawRoundRect(
        color = Color(0xFFBCAAA4),
        topLeft = Offset(0f, fenceY - postH * 0.6f),
        size = Size(width, 11.dp.toPx()),
        cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
    )
    drawRoundRect(
        color = ColorInk,
        topLeft = Offset(0f, fenceY - postH * 0.6f),
        size = Size(width, 11.dp.toPx()),
        cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
        style = Stroke(width = 2.5.dp.toPx())
    )
    for (i in 0..7) {
        val px = i * stepX + 6.dp.toPx()
        val tl = Offset(px, fenceY - postH)
        val sz = Size(postW, postH)
        drawRoundRect(Color(0xFFD7CCC8), tl, sz, CornerRadius(6.dp.toPx(), 6.dp.toPx()))
        drawRoundRect(ColorInk, tl, sz, CornerRadius(6.dp.toPx(), 6.dp.toPx()), style = Stroke(width = 2.5.dp.toPx()))
        drawLine(Color(0xFFEFEBE9), Offset(px + 4.dp.toPx(), fenceY - postH + 8.dp.toPx()), Offset(px + 4.dp.toPx(), fenceY - 8.dp.toPx()), strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
    }

    // Передний луг
    val grass = Path().apply {
        moveTo(0f, height * 0.64f)
        quadraticBezierTo(width * 0.4f, height * 0.61f, width, height * 0.65f)
        lineTo(width, height)
        lineTo(0f, height)
        close()
    }
    drawPath(grass, color = Color(0xFF81C784))
    drawPath(grass, color = ColorInk, style = Stroke(width = 3.dp.toPx()))

    // Тёмные полосы мягкой стрижки
    for (k in 0 until 5) {
        val y = height * (0.72f + k * 0.055f)
        drawRoundRect(
            color = Color(0xFF66BB6A).copy(alpha = 0.45f),
            topLeft = Offset(-20f * u, y),
            size = Size(width + 40f * u, 14f * u * (1f + k * 0.15f)),
            cornerRadius = CornerRadius(14f * u, 14f * u)
        )
    }

    // Цветочки и кустики травы (фиксированные места)
    val petals = intArrayOf(0xFFFF8FB1.toInt(), 0xFFFFF176.toInt(), 0xFFFFFFFF.toInt(), 0xFFFFB36B.toInt())
    for (k in 0 until 14) {
        val fx = width * (((k * 53) % 97) / 97f)
        val fy = height * (0.68f + ((k * 37) % 29) / 29f * 0.28f)
        if (k % 3 == 0) {
            for (b in -1..1) {
                drawLine(
                    color = Color(0xFF388E3C),
                    start = Offset(fx, fy),
                    end = Offset(fx + b * 6f * u, fy - 14f * u),
                    strokeWidth = 2.5.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
        } else {
            val col = Color(petals[k % 4])
            for (p in 0 until 5) {
                val a = p * 2f * PI.toFloat() / 5f
                drawCircle(col, 4f * u, Offset(fx + cos(a) * 5f * u, fy + sin(a) * 5f * u))
            }
            drawCircle(Color(0xFFFFB300), 3.5f * u, Offset(fx, fy))
        }
    }
}
