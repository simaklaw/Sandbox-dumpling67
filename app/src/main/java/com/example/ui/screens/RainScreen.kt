package com.example.ui.screens

import com.example.shared.FrameDt
import com.example.shared.withFrameDtEco
import com.example.shared.ToyMeadowAnimal
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import com.example.shared.i18n.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.offset
import com.example.audio.SoundEffectPlayer
import com.example.data.GameRepository
import com.example.data.StickerCatalog
import com.example.screens.Rain.GrowingFlower
import com.example.screens.Rain.MeadowAnimal
import com.example.screens.Rain.RainDrop
import com.example.screens.Rain.RainPuddle
import com.example.screens.Rain.RainSoundHelper
import com.example.screens.Rain.RainSplashParticle
import com.example.shared.HintHand
import com.example.shared.Haptics
import com.example.shared.LocalAgeProfile
import com.example.shared.SoundManager
import com.example.shared.rememberHaptics
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

// ============================================================================
// 🌧️ ДОЖДИК (Шаг 14): тапай / води пальцем по небу — тучка поливает лужайку.
// Лужицы наполняются → появляются лягушка и утёнок, на траве вырастают цветы,
// а когда расцветёт достаточно цветов — выходит радуга.
// Нет проигрыша, нет таймеров — подходит для возраста 2+.
// ============================================================================

private val FLOWER_COLORS = listOf(
    Color(0xFFFF6F61), Color(0xFFFFD23F), Color(0xFFFF7AB6), Color(0xFFA66BFF), Color(0xFF4F7BFF)
)
private val RAINBOW_COLORS = listOf(
    Color(0xFFFF5252), Color(0xFFFFA53F), Color(0xFFFFE23F), Color(0xFF5BDB82),
    Color(0xFF4FC3F7), Color(0xFF5C6BFF), Color(0xFFB36BFF)
)

/** Цветовые пары градиентов вынесены, чтобы кисти не собирали списки каждый кадр. */
private val PUDDLE_COLORS = listOf(Color(0xFF8AD0F7), Color(0xFF3F93DB))
private val DROP_BODY_COLORS = listOf(Color(0xFF8CCBFF), Color(0xFF2F8BE6))
private val DROP_TAIL_COLORS = listOf(Color(0x005AB4FF), Color(0xAA5AB4FF))
private val RAIN_BAND_COLORS = listOf(Color(0x405AB4FF), Color(0x005AB4FF))
private val HAZE_COLORS = listOf(Color.Transparent, Color(0x38FFFFFF), Color.Transparent)

private const val RAINBOW_SECONDS = 6f
private const val NIGHT_SECONDS = 9f
private const val MAX_FLOWERS = 14

/** Круги на земле/в луже от упавшей капли (life 1 → 0). */
private class RainRipple(val x: Float, val y: Float, val big: Boolean, var life: Float = 1f)

/** Весь изменяемый мир игры. Живёт только в главном потоке (кадровый цикл + жесты). */
private class RainWorld {
    val drops = ArrayList<RainDrop>()
    val puddles = ArrayList<RainPuddle>()
    val flowers = ArrayList<GrowingFlower>()
    val animals = ArrayList<MeadowAnimal>()
    val splashes = ArrayList<RainSplashParticle>()
    val ripples = ArrayList<RainRipple>()

    /** Время сцены и «мокрость» (0 — ясно, 1 — идёт дождь): от неё темнеют небо и тучка. */
    var t = 0f
    var wet = 0f

    var cloudX = 0f
    var cloudY = 90f
    var targetX = 0f
    var touching = false
    var spawnTimer = 0f
    var nextId = 1L
    var rainbowTimer = 0f
    var nightTimer = 0f
    var idleSec = 0f      // сколько секунд никто не трогал экран
    var demoTimer = 0f    // авто-демо: тучка сама поливает
    var bloomedSinceRainbow = 0
    var rainbowAwardPending = false
    var ready = false

    fun spawnDrop() {
        drops.add(
            RainDrop(
                id = nextId++,
                x = cloudX + Random.nextFloat() * 70f - 35f,
                y = cloudY + 34f,
                vy = 650f + Random.nextFloat() * 120f
            )
        )
    }

    fun spawnSplash(x: Float, y: Float, color: Color, count: Int, cap: Int) {
        repeat(count) {
            if (splashes.size >= cap) return
            splashes.add(
                RainSplashParticle(
                    id = nextId++,
                    x = x,
                    y = y,
                    vx = Random.nextFloat() * 120f - 60f,
                    vy = -(Random.nextFloat() * 160f + 60f),
                    color = color,
                    size = 5f + Random.nextFloat() * 4f
                )
            )
        }
    }

    /** Тап по лягушке/утёнку: прыжок + звук. true — если попали. */
    fun tapAnimal(x: Float, y: Float, sounds: RainSoundHelper, haptics: Haptics): Boolean {
        val hit = animals.firstOrNull { hypot(x - it.xDp, y - (it.yDp - 20f)) < 60f } ?: return false
        if (!hit.isJumping) {
            hit.isJumping = true
            hit.jumpProgress = 0f
        }
        if (hit.soundKey == "frog") sounds.playFrog() else sounds.playDuck()
        haptics.vibrateShort()
        return true
    }

    fun step(
        dt: Float,
        w: Float,
        h: Float,
        speedMul: Float,
        maxParticles: Int,
        sounds: RainSoundHelper,
        demoDelaySec: Int = 0
    ) {
        val groundY = h * 0.84f
        cloudY = h * 0.13f
        cloudX += (targetX - cloudX) * min(1f, dt * 7f)
        t += dt
        val rainingNow = touching || demoTimer > 0f || drops.isNotEmpty()
        val wetTarget = if (rainingNow) 1f else 0f
        wet += (wetTarget - wet) * min(1f, dt * (if (wetTarget > wet) 2.2f else 0.7f))
        val rpIt = ripples.iterator()
        while (rpIt.hasNext()) {
            val r = rpIt.next()
            r.life -= dt * 1.6f
            if (r.life <= 0f) rpIt.remove()
        }

        // Авто-демо (2 года): если 10 с ничего не трогали — тучка сама покачивается и поливает 3 с
        if (demoDelaySec > 0 && !touching) {
            if (demoTimer > 0f) {
                demoTimer -= dt
                targetX = w * (0.5f + 0.3f * sin(demoTimer * 2.2f))
            } else {
                idleSec += dt
                if (idleSec >= demoDelaySec) {
                    idleSec = 0f
                    demoTimer = 3f
                }
            }
        }

        // Непрерывный дождь, пока палец на экране (или идёт демо)
        if (touching || demoTimer > 0f) {
            spawnTimer -= dt
            if (spawnTimer <= 0f) {
                spawnTimer = 0.08f
                spawnDrop()
                sounds.playDropPlip()
            }
        }

        // Капли
        val dropIt = drops.iterator()
        while (dropIt.hasNext()) {
            val d = dropIt.next()
            d.y += d.vy * speedMul * dt
            if (d.y >= groundY) {
                land(d, groundY, h, maxParticles, sounds)
                dropIt.remove()
            }
        }

        // Лужи: затухание ряби
        for (p in puddles) {
            if (p.ripplePhase > 0f) p.ripplePhase = (p.ripplePhase - dt * 2.2f).coerceAtLeast(0f)
        }

        // Цветы растут
        for (f in flowers) {
            if (!f.isFullyGrown) {
                f.progress = (f.progress + dt / 1.6f).coerceAtMost(1f)
                if (f.progress >= 1f) {
                    f.isFullyGrown = true
                    bloomedSinceRainbow++
                    sounds.playButterfly()
                    val need = 5
                    if (bloomedSinceRainbow >= need && rainbowTimer <= 0f) {
                        rainbowTimer = RAINBOW_SECONDS
                        rainbowAwardPending = true
                        bloomedSinceRainbow = 0
                        sounds.playRainbowChime()
                        sounds.playSun()
                    }
                }
            }
        }

        // Радуга: по окончании цветы «уносятся» — лужайка готова к новому циклу
        if (rainbowTimer > 0f) {
            rainbowTimer -= dt
            if (rainbowTimer <= 0f) {
                rainbowTimer = 0f
                flowers.removeAll { it.isFullyGrown }
                // После радуги наступает тихая ночь: звёзды и светлячки
                nightTimer = NIGHT_SECONDS
                sounds.playNight()
            }
        }

        if (nightTimer > 0f) nightTimer = (nightTimer - dt).coerceAtLeast(0f)

        // Прыжки зверушек
        for (a in animals) {
            if (a.isJumping) {
                a.jumpProgress += dt * 2.2f
                if (a.jumpProgress >= 1f) {
                    a.jumpProgress = 0f
                    a.isJumping = false
                    a.rotation = 0f
                } else {
                    a.rotation = sin(a.jumpProgress * 2f * PI.toFloat()) * 14f
                }
            }
        }

        // Брызги
        val sp = splashes.iterator()
        while (sp.hasNext()) {
            val s = sp.next()
            s.ageSec += dt
            s.vy += 900f * dt
            s.x += s.vx * dt
            s.y += s.vy * dt
            s.alpha = (1f - s.ageSec / s.lifeSec).coerceIn(0f, 1f)
            if (s.ageSec >= s.lifeSec) sp.remove()
        }
    }

    private fun land(
        d: RainDrop,
        groundY: Float,
        h: Float,
        maxParticles: Int,
        sounds: RainSoundHelper
    ) {
        val puddle = puddles.firstOrNull { abs(it.centerXDp - d.x) < it.widthDp / 2f }
        val cap = maxParticles * 2
        if (puddle == null && ripples.size < 24) ripples.add(RainRipple(d.x, groundY + Random.nextFloat() * 14f, false))
        if (puddle != null) {
            puddle.dropCount++
            if (puddle.ripplePhase < 0.4f) sounds.playSplashSoft() // не заваливаем звуком
            puddle.ripplePhase = 1f
            spawnSplash(d.x, groundY, Color(0xFF90CAF9), 5, cap)

            if (puddle.dropCount >= 6 && !puddle.hasFrog) {
                puddle.hasFrog = true
                animals.add(
                    MeadowAnimal(
                        id = nextId++, soundKey = "frog",
                        xDp = puddle.centerXDp - puddle.widthDp * 0.25f, yDp = groundY
                    )
                )
                sounds.playFrog()
            } else if (puddle.dropCount >= 14 && !puddle.hasDuck) {
                puddle.hasDuck = true
                animals.add(
                    MeadowAnimal(
                        id = nextId++, soundKey = "duck",
                        xDp = puddle.centerXDp + puddle.widthDp * 0.25f, yDp = groundY
                    )
                )
                sounds.playDuck()
            }
        } else {
            sounds.playGrassPat()
            spawnSplash(d.x, groundY, Color(0xFF7BD88F), 2, cap)
            // На траве вырастает цветок
            if (Random.nextFloat() < 0.35f) {
                if (flowers.size >= MAX_FLOWERS) {
                    flowers.firstOrNull { it.isFullyGrown }?.let { flowers.remove(it) }
                }
                if (flowers.size < MAX_FLOWERS) {
                    flowers.add(
                        GrowingFlower(
                            id = nextId++,
                            xDp = d.x,
                            yDp = h * 0.80f + Random.nextFloat() * h * 0.10f,
                            color = FLOWER_COLORS.random()
                        )
                    )
                }
            }
        }
    }
}

@Composable
fun RainScreen(
    repository: GameRepository,
    soundPlayer: SoundEffectPlayer
) {
    val context = LocalContext.current
    val dens = LocalDensity.current.density
    val age = LocalAgeProfile.current
    val haptics = rememberHaptics()
    val soundManager = remember(soundPlayer) { SoundManager.getInstance(context, soundPlayer) }
    val sounds = remember(soundPlayer) { RainSoundHelper(context, soundPlayer, soundManager) }
    val scope = rememberCoroutineScope()
    var unlockedRainbowEmitted by remember { mutableStateOf(false) }
    val world = remember { RainWorld() }
    // Тихий фон дождя: громкость следует за «мокростью» (тучка включилась — шум плавно нарастает, ушла — стихает)
    val rainBed = remember { arrayOfNulls<com.example.shared.LoopHandle>(1) }
    DisposableEffect(soundManager) {
        onDispose { rainBed[0]?.let { soundManager.stopLoop(it, 60) }; rainBed[0] = null }
    }

    var sizeDp by remember { mutableStateOf(Size.Zero) }
    var frame by remember { mutableLongStateOf(0L) }
    // Переиспользуемые геометрии кадра: перестраиваются только при смене размера (см. drawWithCache).
    val meadowFar = remember { Path() }
    val meadowNear = remember { Path() }
    val dropPath = remember { Path() }
    val flowerStem = remember { Path() }
    var interacted by remember { mutableStateOf(false) }

    // Кадровый цикл симуляции (в dp-координатах)
    LaunchedEffect(sizeDp, age.id) {
        val w = sizeDp.width
        val h = sizeDp.height
        if (w <= 0f || h <= 0f) return@LaunchedEffect

        if (!world.ready) {
            world.ready = true
            world.cloudX = w / 2f
            world.targetX = w / 2f
            listOf(0.2f, 0.5f, 0.8f).forEachIndexed { i, fx ->
                world.puddles.add(RainPuddle(id = i, centerXDp = w * fx, widthDp = w * 0.24f))
            }
        }

        val frameDt = FrameDt(firstDt = 0.016f, minDt = 0f, maxDt = 0.05f)
        while (isActive) {
            withFrameDtEco(frameDt) { dt ->
                world.step(
                    dt = dt, w = w, h = h,
                    speedMul = age.movingSpeedMultiplier.coerceAtLeast(0.6f),
                    maxParticles = age.maxParticles,
                    sounds = sounds,
                    demoDelaySec = age.autoDemoIdleDelaySeconds
                )
                if (world.rainbowAwardPending && !unlockedRainbowEmitted) {
                    unlockedRainbowEmitted = true
                    world.rainbowAwardPending = false
                    scope.launch { repository.unlockSticker(StickerCatalog.RAINBOW_ID) }
                }
                if (frame % 6L == 0L) {
                    if (rainBed[0]?.let { !soundManager.isLoopActive(it) } == true) rainBed[0] = null
                    val bed = rainBed[0]
                    if (world.wet > 0.05f) {
                        if (bed == null) rainBed[0] = soundManager.startLoop("rain_loop")
                        else soundManager.setLoopVolume(bed, (world.wet * 0.26f).coerceIn(0f, 0.26f))
                    } else if (bed != null) {
                        soundManager.stopLoop(bed, 500); rainBed[0] = null
                    }
                }
                frame++
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onSizeChanged { sizeDp = Size(it.width / dens, it.height / dens) }
    ) {
        // Слой рисования: радуга, лужи, капли, брызги, тучка.
        // Box + drawWithCache вместо Canvas: кадр читается только в фазе draw (подписка на frame
        // внутри onDrawWithContent), поэтому каждый кадр — только redraw слоя, без перекомпозиции
        // всего Box (ROADMAP D2/R4). Геометрия холмов и статичные кисти кэшируются при ресайзе.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(dens) {
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        val x = down.position.x / dens
                        val y = down.position.y / dens
                        interacted = true
                        world.idleSec = 0f
                        world.demoTimer = 0f
                        if (!world.tapAnimal(x, y, sounds, haptics)) {
                            world.targetX = x
                            world.touching = true
                            world.spawnTimer = 0.12f
                            // сразу капельки — даже при очень быстром тапе
                            repeat(3) { world.spawnDrop() }
                            sounds.playDropPlip()
                            haptics.vibrateWater()
                        }
                        do {
                            val event = awaitPointerEvent()
                            val c = event.changes.firstOrNull()
                            if (c != null && c.pressed && world.touching) {
                                world.targetX = c.position.x / dens
                            }
                        } while (event.changes.any { it.pressed })
                        world.touching = false
                    }
                }
                .drawWithCache {
                    val wpx = size.width
                    val hpx = size.height
                    meadowFar.apply {
                        reset()
                        moveTo(0f, hpx)
                        lineTo(0f, hpx * 0.70f)
                        cubicTo(wpx * 0.22f, hpx * 0.62f, wpx * 0.5f, hpx * 0.76f, wpx * 0.78f, hpx * 0.66f)
                        cubicTo(wpx * 0.9f, hpx * 0.62f, wpx * 0.97f, hpx * 0.67f, wpx, hpx * 0.65f)
                        lineTo(wpx, hpx)
                        close()
                    }
                    meadowNear.apply {
                        reset()
                        moveTo(0f, hpx)
                        lineTo(0f, hpx * 0.79f)
                        cubicTo(wpx * 0.28f, hpx * 0.72f, wpx * 0.6f, hpx * 0.84f, wpx, hpx * 0.76f)
                        lineTo(wpx, hpx)
                        close()
                    }
                    val meadowFarCached = meadowFar
                    val meadowNearCached = meadowNear
                    val dropPathCached = dropPath
                    val flowerStemCached = flowerStem
                    onDrawWithContent {
                        // Подписка на кадр в фазе draw: frame++ даёт redraw без перекомпозиции.
                        val tickFrame = frame
                        drawContent()
                        with(RainFrameDrawer) {
                            drawRainScene(
                                world = world,
                                frameTick = tickFrame,
                                meadowFar = meadowFarCached,
                                meadowNear = meadowNearCached,
                                dropPath = dropPathCached,
                                flowerStem = flowerStemCached
                            )
                        }
                    }
                }
        )

        // 🐸🦆 Зверушки. Список читаем в композиции, а кадр `frame`
        // перекомпонует блок каждый кадр — значения прогресса всегда свежие.
        @Suppress("UNUSED_VARIABLE")
        val composeTick = frame
        for (a in world.animals) {
            val jump = if (a.isJumping) sin(a.jumpProgress * PI.toFloat()) * 50f else 0f
            val tilt = a.rotation
            ToyMeadowAnimal(
                kind = a.soundKey,
                modifier = Modifier
                    .offset { IntOffset(((a.xDp - 26f) * dens).toInt(), ((a.yDp - 52f - jump) * dens).toInt()) }
                    .size(52.dp)
                    .graphicsLayer { rotationZ = tilt }
            )
        }

        // 👆 Подсказка до первого касания
        if (!interacted && sizeDp.width > 0f) {
            HintHand(
                from = Offset(sizeDp.width / 2f - 40f, sizeDp.height * 0.25f),
                mode = "tap",
                delayMs = age.hintIdleDelaySeconds * 1000L
            )
        }
    }
}

// ───────────────────────── рисование сцены ─────────────────────────

// ───────────────────────── кадр «Дождика» (вызывается из drawWithCache) ─────────────────────────
private object RainFrameDrawer {

    fun DrawScope.drawRainScene(
        world: RainWorld,
        frameTick: Long,
        meadowFar: Path,
        meadowNear: Path,
        dropPath: Path,
        flowerStem: Path
    ) {
        val tick = frameTick
        val d = density
        val w = size.width
        val h = size.height

        val t = world.t
        val wet = world.wet
        drawRainSky(w, h, d, t, wet)

        // 🌈 Радуга (за холмами)
        if (world.rainbowTimer > 0f) {
            val a = (min(world.rainbowTimer, RAINBOW_SECONDS - world.rainbowTimer) * 2f).coerceIn(0f, 1f) * 0.85f
            val cx = w / 2f
            val cy = h * 0.62f
            RAINBOW_COLORS.forEachIndexed { i, col ->
                val r = w * 0.46f - i * 13f * d
                drawArc(
                    color = col.copy(alpha = a),
                    startAngle = 180f,
                    sweepAngle = 180f,
                    useCenter = false,
                    topLeft = Offset(cx - r, cy - r),
                    size = Size(r * 2f, r * 2f),
                    style = Stroke(width = 13f * d, cap = StrokeCap.Butt)
                )
            }
        }

        drawRainMeadow(w, h, d, t, wet, meadowFar, meadowNear)

        // Дымка над лужайкой в дождь + мягкая тень от тучки на траве
        if (wet > 0.02f) {
            drawRect(
                Brush.verticalGradient(HAZE_COLORS, startY = h * 0.55f, endY = h * 0.84f),
                alpha = wet,
                topLeft = Offset(0f, h * 0.55f), size = Size(w, h * 0.29f)
            )
            val shw = 150f * d
            drawOval(Color.Black.copy(alpha = 0.10f * wet), Offset(world.cloudX * d - shw / 2f, h * 0.835f), Size(shw, 22f * d))
        }
        // Полоса дождя прямо под тучкой, пока идёт полив
        if (wet > 0.3f) {
            val bx = world.cloudX * d
            drawRect(
                Brush.verticalGradient(
                    RAIN_BAND_COLORS,
                    startY = world.cloudY * d + 30f * d, endY = h * 0.84f
                ),
                topLeft = Offset(bx - 55f * d, world.cloudY * d + 30f * d),
                size = Size(110f * d, h * 0.84f - world.cloudY * d - 30f * d),
                alpha = (wet - 0.3f) / 0.7f
            )
        }

        // 🌙 Ночь: плавно темнеет небо, мерцают звёзды, летают светлячки
        if (world.nightTimer > 0f) {
            val fade = min(1f, min(world.nightTimer, NIGHT_SECONDS - world.nightTimer)).coerceIn(0f, 1f)
            val maxDark = 0.5f // для малышей — мягче
            drawRect(Color(0xFF1E2A6B).copy(alpha = fade * maxDark), size = Size(w, h))
            for (i in 0 until 16) {
                val sx = ((i * 7919) % 1000) / 1000f * w
                val sy = ((i * 3571) % 1000) / 1000f * h * 0.5f
                val tw = 0.5f + 0.5f * sin(t * 3.6f + i)
                drawCircle(Color.White.copy(alpha = fade * tw), radius = (2f + (i % 3)) * d, center = Offset(sx, sy))
            }
            for (i in 0 until 8) {
                val fx = w * (0.1f + 0.1f * i) + sin(t * 1.2f + i * 1.7f) * 30f * d
                val fy = h * (0.62f + 0.04f * (i % 4)) + sin(t * 1.8f + i) * 20f * d
                drawCircle(Color(0xFFFFF176).copy(alpha = fade * 0.25f), radius = 14f * d, center = Offset(fx, fy))
                drawCircle(Color(0xFFFFF176).copy(alpha = fade), radius = 4f * d, center = Offset(fx, fy))
            }
        }

        // Далёкий дождь: косые штрихи по всему небу, пока идёт полив
        if (wet > 0.02f) {
            val fall = h * 0.84f
            for (i in 0 until 36) {
                val sx = ((i * 97) % 100) / 100f * w
                val sy = (t * (520f + (i % 5) * 60f) * d + i * 173f) % fall
                drawLine(
                    Color.White.copy(alpha = 0.22f * wet), Offset(sx, sy), Offset(sx - 5f * d, sy + 20f * d),
                    strokeWidth = 1.6f * d, cap = StrokeCap.Round
                )
            }
        }

        // 💧 Лужи
        for (p in world.puddles) {
            val cx = p.centerXDp * d
            val cy = h * 0.865f
            val pw = p.widthDp * d
            val ph = p.heightDp * d * (1f + 0.25f * (p.dropCount.coerceAtMost(14) / 14f))
            drawOval(Color(0x33264D2B), Offset(cx - pw / 2f - 3f * d, cy - ph / 2f + 3f * d), Size(pw + 6f * d, ph + 3f * d))
            drawOval(
                Brush.verticalGradient(
                    PUDDLE_COLORS,
                    startY = cy - ph / 2f, endY = cy + ph / 2f
                ),
                Offset(cx - pw / 2f, cy - ph / 2f), Size(pw, ph)
            )
            drawOval(
                Color(0xFF2F7EC4).copy(alpha = 0.55f), Offset(cx - pw / 2f, cy - ph / 2f), Size(pw, ph),
                style = Stroke(width = 2f * d)
            )
            drawOval(
                Color.White.copy(alpha = 0.55f), Offset(cx - pw * 0.34f, cy - ph * 0.30f),
                Size(pw * 0.34f, ph * 0.18f)
            )
            if (p.ripplePhase > 0f) {
                for (k in 0..1) {
                    val rp = (p.ripplePhase - k * 0.25f).coerceIn(0f, 1f)
                    if (rp <= 0f) continue
                    val rr = (1f - rp) * pw * 0.48f
                    drawOval(
                        Color.White.copy(alpha = rp * 0.8f),
                        Offset(cx - rr, cy - rr * 0.32f), Size(rr * 2f, rr * 0.64f),
                        style = Stroke(width = 2.2f * d)
                    )
                }
            }
        }

        // Круги на траве
        for (r in world.ripples) {
            val rr = (1f - r.life) * 26f * d
            drawOval(
                Color.White.copy(alpha = 0.5f * r.life),
                Offset(r.x * d - rr, r.y * d - rr * 0.3f), Size(rr * 2f, rr * 0.6f),
                style = Stroke(width = 1.8f * d)
            )
        }

        // 🌸 Цветы (нарисованы, а не эмодзи: стебель, листья, лепестки покачиваются)
        for (f in world.flowers) {
            drawFlower(f.xDp * d, f.yDp * d, d, f.progress, f.color, (f.id % 97L).toInt(), t, flowerStem)
        }
        // 🦋 Бабочки порхают над расцветшими цветами
        for (f in world.flowers) {
            if (f.isFullyGrown && f.id % 2L == 0L) drawButterfly(f.xDp * d, (f.yDp - 70f) * d, d, t, (f.id % 31L).toInt(), f.color)
        }
        // Тени зверушек
        for (a in world.animals) {
            drawOval(Color(0x33000000), Offset((a.xDp - 20f) * d, (a.yDp - 5f) * d), Size(40f * d, 10f * d))
        }

        // 💦 Капли: капелька с блеском и хвостом
        for (dr in world.drops) {
            val cx = dr.x * d
            val cy = dr.y * d
            drawLine(
                Brush.verticalGradient(
                    DROP_TAIL_COLORS, startY = cy - 22f * d, endY = cy
                ),
                Offset(cx, cy - 22f * d), Offset(cx, cy), strokeWidth = 4f * d, cap = StrokeCap.Round
            )
            val drop = dropPath.apply {
                reset()
                moveTo(cx, cy - 9f * d)
                cubicTo(cx + 2f * d, cy - 4f * d, cx + 6f * d, cy - 1f * d, cx + 6f * d, cy + 3f * d)
                cubicTo(cx + 6f * d, cy + 8f * d, cx - 6f * d, cy + 8f * d, cx - 6f * d, cy + 3f * d)
                cubicTo(cx - 6f * d, cy - 1f * d, cx - 2f * d, cy - 4f * d, cx, cy - 9f * d)
                close()
            }
            drawPath(drop, Brush.verticalGradient(DROP_BODY_COLORS, startY = cy - 9f * d, endY = cy + 8f * d))
            drawCircle(Color.White.copy(alpha = 0.8f), 1.6f * d, Offset(cx - 2.2f * d, cy + 1f * d))
        }

        // ✨ Брызги
        for (s in world.splashes) {
            drawCircle(
                s.color.copy(alpha = s.alpha), radius = s.size * d * 0.5f,
                center = Offset(s.x * d, s.y * d)
            )
        }

        // ☁️ Тучка: объёмная, темнеет и «сердится» под дождём
        drawStormCloud(world.cloudX * d, world.cloudY * d, d, t, wet)
    }
}

/** Бабочка: два крыла хлопают, летит по «восьмёрке» над цветком. */
private fun DrawScope.drawButterfly(x: Float, y: Float, d: Float, t: Float, seed: Int, color: Color) {
    val bx = x + sin(t * 1.3f + seed) * 26f * d
    val by = y + sin(t * 2.6f + seed * 1.7f) * 12f * d
    val flap = 0.25f + 0.75f * abs(sin(t * 11f + seed))
    val wing = lerp(color, Color.White, 0.35f)
    val ww = 9f * d * flap
    drawOval(wing, Offset(bx - ww - 1.5f * d, by - 7f * d), Size(ww, 8f * d))
    drawOval(wing, Offset(bx + 1.5f * d, by - 7f * d), Size(ww, 8f * d))
    drawOval(wing.copy(alpha = 0.8f), Offset(bx - ww * 0.8f - 1.5f * d, by), Size(ww * 0.8f, 6f * d))
    drawOval(wing.copy(alpha = 0.8f), Offset(bx + 1.5f * d, by), Size(ww * 0.8f, 6f * d))
    drawLine(Color(0xFF4A3B32), Offset(bx, by - 6f * d), Offset(bx, by + 6f * d), strokeWidth = 2.2f * d, cap = StrokeCap.Round)
}

/** Небо: ясное голубое ↔ пасмурное серо-синее (wet), одно солнце, которое прячется под дождём. */
private fun DrawScope.drawRainSky(w: Float, h: Float, d: Float, t: Float, wet: Float) {
    val top = lerp(Color(0xFF6FC3F5), Color(0xFF7E92AB), wet)
    val bottom = lerp(Color(0xFFDDF3FF), Color(0xFFB7C6D6), wet)
    drawRect(Brush.verticalGradient(listOf(top, bottom), startY = 0f, endY = h * 0.8f), size = Size(w, h))

    val sunA = (1f - wet * 1.25f).coerceIn(0f, 1f)
    if (sunA > 0.01f) {
        val c = Offset(w * 0.84f, h * 0.15f)
        drawCircle(Color(0xFFFFF3B0).copy(alpha = 0.35f * sunA), 74f * d, c)
        drawCircle(Color(0xFFFFE680).copy(alpha = 0.45f * sunA), 54f * d, c)
        drawCircle(Color(0xFFFFD23F).copy(alpha = sunA), 38f * d, c)
        for (i in 0 until 10) {
            rotate(degrees = i * 36f + t * 6f, pivot = c) {
                drawLine(
                    Color(0xFFFFD23F).copy(alpha = 0.8f * sunA),
                    Offset(c.x, c.y - 47f * d), Offset(c.x, c.y - 60f * d),
                    strokeWidth = 4f * d, cap = StrokeCap.Round
                )
            }
        }
    }

    // Дальние облачка
    for (i in 0 until 3) {
        val cx = ((i * 0.37f + 0.1f + t * 0.006f * (i + 1)) % 1.3f - 0.15f) * w
        val cy = h * (0.08f + i * 0.1f)
        val col = lerp(Color.White, Color(0xFFC3CFDC), wet).copy(alpha = 0.7f)
        drawCircle(col, 20f * d, Offset(cx - 28f * d, cy + 6f * d))
        drawCircle(col, 28f * d, Offset(cx, cy - 4f * d))
        drawCircle(col, 22f * d, Offset(cx + 28f * d, cy + 4f * d))
        drawRoundRect(col, Offset(cx - 50f * d, cy + 2f * d), Size(100f * d, 22f * d), CornerRadius(11f * d))
    }
}

/** Холмы, земля и травинки; зелень сочнее, когда земля мокрая. */
private fun DrawScope.drawRainMeadow(w: Float, h: Float, d: Float, t: Float, wet: Float, far: Path, near: Path) {
    drawPath(far, lerp(Color(0xFFA5D86E), Color(0xFF7FB06A), wet))

    drawPath(
        near,
        Brush.verticalGradient(
            listOf(lerp(Color(0xFF8CCB52), Color(0xFF5E9E4C), wet), lerp(Color(0xFF5FA23A), Color(0xFF3F7F3A), wet)),
            startY = h * 0.72f, endY = h
        )
    )

    // Травинки покачиваются
    val blade = lerp(Color(0xFF4F9A34), Color(0xFF356F34), wet)
    for (i in 0 until 46) {
        val bx = (i + ((i * 37) % 10) / 10f) * (w / 46f)
        val by = h * (0.80f + ((i * 53) % 17) / 17f * 0.19f)
        val sway = sin(t * 1.8f + i * 0.9f) * 3f * d
        val bh = (10f + (i % 4) * 3f) * d
        drawLine(blade, Offset(bx, by), Offset(bx + sway, by - bh), strokeWidth = 2.4f * d, cap = StrokeCap.Round)
        drawLine(blade, Offset(bx + 4f * d, by), Offset(bx + 4f * d + sway * 0.8f, by - bh * 0.7f), strokeWidth = 2f * d, cap = StrokeCap.Round)
    }
}

/** Цветок: стебель дугой, два листика, лепестки по кругу и серединка. progress 0..1 — рост и раскрытие. */
private fun DrawScope.drawFlower(x: Float, y: Float, d: Float, progress: Float, color: Color, seed: Int, t: Float, stemPath: Path) {
    val p = progress.coerceIn(0f, 1f)
    val sway = sin(t * 1.6f + seed) * 3.5f * d * p
    val stemH = 50f * d * min(1f, p * 1.5f)
    val tipX = x + sway
    val tipY = y - stemH
    val stem = stemPath.apply {
        reset()
        moveTo(x, y)
        quadraticTo(x + sway * 0.2f, y - stemH * 0.55f, tipX, tipY)
    }
    drawPath(stem, Color(0xFF3F8F3A), style = Stroke(width = 3.2f * d, cap = StrokeCap.Round))
    if (p > 0.3f) {
        val lp = ((p - 0.3f) / 0.4f).coerceIn(0f, 1f)
        val ly = y - stemH * 0.4f
        rotate(degrees = -35f, pivot = Offset(x, ly)) {
            drawOval(Color(0xFF5DB04B), Offset(x - 13f * d * lp, ly - 3.5f * d * lp), Size(13f * d * lp, 7f * d * lp))
        }
        rotate(degrees = 35f, pivot = Offset(x, ly - 8f * d)) {
            drawOval(Color(0xFF4FA043), Offset(x, ly - 11.5f * d * lp), Size(13f * d * lp, 7f * d * lp))
        }
    }
    val bp = ((p - 0.55f) / 0.45f).coerceIn(0f, 1f)
    if (bp <= 0f) {
        if (p > 0.25f) drawCircle(color, 4.5f * d * p, Offset(tipX, tipY))
        return
    }
    val petals = 5 + seed % 3
    val petal = lerp(color, Color.White, 0.18f)
    for (k in 0 until petals) {
        rotate(degrees = k * 360f / petals + sway, pivot = Offset(tipX, tipY)) {
            drawOval(petal, Offset(tipX - 5.5f * d * bp, tipY - 19f * d * bp), Size(11f * d * bp, 15f * d * bp))
            drawOval(color.copy(alpha = 0.35f), Offset(tipX - 5.5f * d * bp, tipY - 19f * d * bp), Size(11f * d * bp, 15f * d * bp), style = Stroke(width = 1f * d))
        }
    }
    drawCircle(Color(0xFFFFD84D), 6.5f * d * bp, Offset(tipX, tipY))
    drawCircle(Color(0xFFFFF2A8), 2.6f * d * bp, Offset(tipX - 1.8f * d, tipY - 1.8f * d))
}

/** Тучка: пухлые круги с градиентом (светлый верх, тёмное брюшко), лицо с бликами и румянцем. */
private fun DrawScope.drawStormCloud(cx: Float, cy: Float, d: Float, t: Float, wet: Float) {
    val bob = sin(t * 3f) * 3f * d
    val top = lerp(Color(0xFFF7FAFD), Color(0xFFC3D0DE), wet)
    val bottom = lerp(Color(0xFFDDE8F2), Color(0xFF7D90A6), wet)
    val y0 = cy + bob
    val brush = Brush.verticalGradient(listOf(top, bottom), startY = y0 - 52f * d, endY = y0 + 40f * d)
    drawCircle(brush, 34f * d, Offset(cx - 44f * d, y0 + 10f * d))
    drawCircle(brush, 46f * d, Offset(cx - 2f * d, y0 - 8f * d))
    drawCircle(brush, 37f * d, Offset(cx + 46f * d, y0 + 8f * d))
    drawRoundRect(brush, Offset(cx - 70f * d, y0 + 6f * d), Size(140f * d, 40f * d), CornerRadius(20f * d))
    // верхний блик
    drawArc(
        Color.White.copy(alpha = 0.5f), 200f, 70f, false,
        Offset(cx - 34f * d, y0 - 44f * d), Size(60f * d, 56f * d),
        style = Stroke(width = 4f * d, cap = StrokeCap.Round)
    )
    // лицо
    val eye = Color(0xFF3F4A5C)
    val ey = y0 + 8f * d
    drawCircle(eye, 5f * d, Offset(cx - 15f * d, ey))
    drawCircle(eye, 5f * d, Offset(cx + 15f * d, ey))
    drawCircle(Color.White, 1.8f * d, Offset(cx - 16.5f * d, ey - 1.8f * d))
    drawCircle(Color.White, 1.8f * d, Offset(cx + 13.5f * d, ey - 1.8f * d))
    drawCircle(Color(0xFFFF9AA2).copy(alpha = 0.55f), 5.5f * d, Offset(cx - 27f * d, ey + 8f * d))
    drawCircle(Color(0xFFFF9AA2).copy(alpha = 0.55f), 5.5f * d, Offset(cx + 27f * d, ey + 8f * d))
    drawArc(
        eye, 15f, 150f, false,
        Offset(cx - 9f * d, ey + 5f * d), Size(18f * d, 12f * d),
        style = Stroke(width = 2.8f * d, cap = StrokeCap.Round)
    )
}
