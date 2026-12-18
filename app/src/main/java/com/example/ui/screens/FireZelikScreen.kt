package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.example.R
import com.example.audio.SoundEffectPlayer
import com.example.data.GameRepository
import com.example.shared.SoundManager
import com.example.shared.withFrameNanosEco
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

private const val COLS = 3
private const val ROWS = 4
private const val GOAL = 8

internal class Drop(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    var life: Float,
    val splash: Boolean = false
)

internal class Flame(val cell: Int, var hp: Float = 1f, var age: Float = 0f, var smokeTimer: Float = 0f)

internal class Smoke(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    var life: Float,
    val maxLife: Float = life
)

internal class Rescue(val cell: Int, var age: Float = 0f)

/**
 * Детская мини-игра: Зелик направляет струю воды в окна и тушит добрые огоньки.
 * Нет таймера, проигрыша или наказания за промахи.
 */
internal class FireWorld {
    var w = 0f
    var h = 0f
    var u = 1f
    var t = 0f
    val drops = ArrayList<Drop>()
    val flames = ArrayList<Flame>()
    val smoke = ArrayList<Smoke>()
    val rescues = ArrayList<Rescue>()
    var aiming = false
    var aimX = 0f
    var aimY = 0f
    var spray = 0f
    var nextFire = 0.8f
    var out = 0
    var joy = 0f
    var hoseSoundAt = 0f
    var dropSoundAt = 0f
    private val rnd = Random(11)
    var sound: (String, Float) -> Unit = { _, _ -> }

    fun init(width: Float, height: Float, density: Float) {
        w = width
        h = height
        u = density
    }

    // Геометрия рассчитана от доступной области комнаты, а не от физических пикселей.
    fun houseX() = w * 0.325f
    fun houseW() = w * 0.655f
    fun houseTop() = h * 0.075f
    fun houseH() = h * 0.805f

    fun winRect(cell: Int): FloatArray {
        val cw = houseW() / COLS
        val ch = houseH() / ROWS
        val c = cell % COLS
        val r = cell / COLS
        val ww = cw * 0.62f
        val wh = ch * 0.61f
        return floatArrayOf(
            houseX() + c * cw + (cw - ww) / 2f,
            houseTop() + r * ch + (ch - wh) / 2f,
            ww,
            wh
        )
    }

    fun zelikSize() = min(h * 0.32f, w * 0.35f)
    fun zelikX() = w * 0.012f
    fun zelikY() = h * 0.89f - zelikSize()
    // Рука Зелика держит сопло; сопло поворачивается к пальцу.
    var dirX = 0.8f
    var dirY = -0.6f
    fun handX() = zelikX() + zelikSize() * 0.70f
    fun handY() = zelikY() + zelikSize() * 0.64f
    fun muzzleX() = handX() + dirX * zelikSize() * 0.17f
    fun muzzleY() = handY() + dirY * zelikSize() * 0.17f
    private fun updateDir() {
        if (!aiming) return
        val dx = aimX - handX()
        val dy = aimY - handY()
        val len = kotlin.math.sqrt(dx * dx + dy * dy)
        if (len > 1f) { dirX = dx / len; dirY = dy / len }
    }

    fun step(dt: Float) {
        t += dt
        joy = (joy - dt).coerceAtLeast(0f)
        // Оставляем все восемь отметок на экране во время празднования,
        // затем начинаем следующий круг прогресса.
        if (joy == 0f && out >= GOAL) out = 0

        val smokeIterator = smoke.iterator()
        while (smokeIterator.hasNext()) {
            val puff = smokeIterator.next()
            puff.life -= dt
            puff.x += puff.vx * dt
            puff.y += puff.vy * dt
            puff.vy -= 16f * u * dt
            if (puff.life <= 0f) smokeIterator.remove()
        }
        rescues.forEach { it.age += dt }
        rescues.removeAll { it.age >= 1.2f }

        if (flames.size < 3) {
            nextFire -= dt
            if (nextFire <= 0f) {
                nextFire = 1.35f + rnd.nextFloat() * 1.45f
                val free = (0 until COLS * ROWS).filter { cell ->
                    flames.none { it.cell == cell }
                }
                if (free.isNotEmpty()) {
                    flames.add(Flame(free[rnd.nextInt(free.size)]))
                    sound("fire_spawn", 0.7f)
                }
            }
        }

        for (flame in flames) {
            flame.age += dt
            flame.smokeTimer += dt
            while (flame.smokeTimer >= 0.19f) {
                flame.smokeTimer -= 0.19f
                if (smoke.size < 64) {
                    val window = winRect(flame.cell)
                    smoke.add(
                        Smoke(
                            x = window[0] + window[2] * (0.36f + rnd.nextFloat() * 0.28f),
                            y = window[1] + window[3] * 0.30f,
                            vx = (rnd.nextFloat() - 0.5f) * 28f * u,
                            vy = -(24f + rnd.nextFloat() * 36f) * u,
                            life = 0.9f + rnd.nextFloat() * 0.45f
                        )
                    )
                }
            }
        }

        updateDir()
        if (aiming) {
            spray += dt
            while (spray >= 0.035f) {
                spray -= 0.035f
                val flight = 0.58f
                val gravity = 1150f * u
                val dx = aimX - muzzleX()
                val dy = aimY - muzzleY()
                val jitter = (rnd.nextFloat() - 0.5f) * 8f * u
                drops.add(
                    Drop(
                        muzzleX(),
                        muzzleY(),
                        dx / flight + jitter,
                        dy / flight - 0.5f * gravity * flight + jitter,
                        1.15f
                    )
                )
            }
            if (t - hoseSoundAt > 0.42f) {
                hoseSoundAt = t
                sound("kc_whoosh", 0.32f)
            }
        } else {
            spray = 0f
        }

        val gravity = 1150f * u
        val spawned = ArrayList<Drop>()
        val iterator = drops.iterator()
        while (iterator.hasNext()) {
            val drop = iterator.next()
            drop.life -= dt
            drop.vy += gravity * dt
            drop.x += drop.vx * dt
            drop.y += drop.vy * dt

            var dead = drop.life <= 0f || drop.y > h || drop.x < -40f * u || drop.x > w + 40f * u
            if (!dead && !drop.splash) {
                val hit = flames.firstOrNull { flame ->
                    val rect = winRect(flame.cell)
                    drop.x >= rect[0] && drop.x <= rect[0] + rect[2] &&
                        drop.y >= rect[1] && drop.y <= rect[1] + rect[3]
                }
                if (hit != null) {
                    hit.hp -= 0.055f
                    dead = true
                    if (t - dropSoundAt > 0.18f) {
                        dropSoundAt = t
                        sound("rain_drop${1 + rnd.nextInt(4)}", 0.45f)
                    }
                    // Важно: новые частицы добавляются после обхода iterator.
                    // Изменение drops внутри iterator приводило к ConcurrentModificationException.
                    repeat(3) {
                        spawned.add(
                            Drop(
                                drop.x,
                                drop.y,
                                (rnd.nextFloat() - 0.5f) * 260f * u,
                                -rnd.nextFloat() * 210f * u,
                                0.34f,
                                true
                            )
                        )
                    }
                }
            }
            if (dead) iterator.remove()
        }
        drops.addAll(spawned)

        val flameIterator = flames.iterator()
        while (flameIterator.hasNext()) {
            val flame = flameIterator.next()
            if (flame.hp <= 0f) {
                flameIterator.remove()
                val rect = winRect(flame.cell)
                repeat(12) {
                    drops.add(
                        Drop(
                            rect[0] + rect[2] / 2f,
                            rect[1] + rect[3] / 2f,
                            (rnd.nextFloat() - 0.5f) * 430f * u,
                            -rnd.nextFloat() * 330f * u,
                            0.55f,
                            true
                        )
                    )
                }
                sound("fire_out", 0.9f)
                rescues.add(Rescue(flame.cell))
                val alreadyCompleted = out >= GOAL
                out = (out + 1).coerceAtMost(GOAL)
                if (!alreadyCompleted && out == GOAL) joy = 1.8f
            }
        }
    }
}

@Composable
fun FireZelikScreen(repository: GameRepository, soundPlayer: SoundEffectPlayer) {
    val context = LocalContext.current
    val soundManager = remember(soundPlayer) { SoundManager.getInstance(context, soundPlayer) }
    val world = remember { FireWorld() }
    val zelik: ImageBitmap = ImageBitmap.imageResource(R.drawable.wl_zelik)
    var tick by remember { mutableIntStateOf(0) }

    LaunchedEffect(Unit) {
        soundManager.preloadRaw(
            listOf(
                "fire_spawn", "fire_out", "kc_whoosh",
                "rain_drop1", "rain_drop2", "rain_drop3", "rain_drop4"
            )
        )
        world.sound = { name, volume -> soundManager.playFxRaw(name, volume) }
    }

    LaunchedEffect(Unit) {
        var last = 0L
        while (true) {
            withFrameNanosEco { now ->
                val dt = if (last == 0L) 0f
                else ((now - last) / 1_000_000_000f).coerceAtMost(0.05f)
                last = now
                world.step(dt)
                tick++
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFFBFE3F2))
            .testTag("fire_root")
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent()
                        val pressed = event.changes.firstOrNull { it.pressed }
                        if (pressed != null) {
                            world.aiming = true
                            world.aimX = pressed.position.x
                            world.aimY = pressed.position.y
                            pressed.consume()
                        } else {
                            world.aiming = false
                        }
                    }
                }
            }
    ) {
        Canvas(Modifier.fillMaxSize()) {
            @Suppress("UNUSED_VARIABLE") val redraw = tick
            world.init(size.width, size.height, density)
            drawFireWorld(world, zelik)
        }
    }
}

private fun DrawScope.drawFireWorld(wd: FireWorld, zelik: ImageBitmap) {
    val w = size.width
    val h = size.height
    val u = wd.u

    // Небо, мягкий солнечный свет и дальний силуэт города.
    drawRect(
        Brush.verticalGradient(
            listOf(Color(0xFF9ED9F1), Color(0xFFD8F0F0), Color(0xFFFFEBCB)),
            endY = h * 0.91f
        ),
        Offset.Zero,
        Size(w, h)
    )
    drawCircle(Color(0xFFFFF1C4).copy(alpha = 0.72f), h * 0.075f, Offset(w * 0.12f, h * 0.13f))
    for (i in 0..5) {
        val bx = w * (0.03f + i * 0.105f)
        val bh = h * (0.07f + (i % 3) * 0.025f)
        drawRoundRect(
            Color(0xFFB4D9D5).copy(alpha = 0.48f),
            Offset(bx, h * 0.87f - bh),
            Size(w * 0.075f, bh),
            CornerRadius(8f * u)
        )
    }
    drawRect(Color(0xFF83C58A), Offset(0f, h * 0.89f), Size(w, h * 0.11f))
    drawRect(Color(0xFF6FAF79), Offset(0f, h * 0.89f), Size(w, 4f * u))

    // Дом с отдельными боковой гранью, крышей и основанием.
    val hx = wd.houseX()
    val hw = wd.houseW()
    val ht = wd.houseTop()
    val hh = wd.houseH()
    drawRoundRect(
        Color(0xFF648A83).copy(alpha = 0.24f),
        Offset(hx + 9f * u, ht + 12f * u),
        Size(hw, hh),
        CornerRadius(20f * u)
    )
    drawRoundRect(
        Color(0xFFB96849),
        Offset(hx - 5f * u, ht - 5f * u),
        Size(hw + 10f * u, hh + 10f * u),
        CornerRadius(21f * u)
    )
    drawRoundRect(
        Brush.horizontalGradient(listOf(Color(0xFFF2A174), Color(0xFFE58B61), Color(0xFFD97955))),
        Offset(hx, ht),
        Size(hw, hh),
        CornerRadius(18f * u)
    )
    drawRoundRect(
        Color(0xFFFFC095).copy(alpha = 0.72f),
        Offset(hx + 5f * u, ht + 5f * u),
        Size(hw - 10f * u, 7f * u),
        CornerRadius(4f * u)
    )
    // Тонкие межэтажные пояса помогают считывать этажи.
    for (floor in 1 until ROWS) {
        val y = ht + hh * floor / ROWS
        drawLine(
            Color(0xFFB96D51).copy(alpha = 0.28f),
            Offset(hx + 13f * u, y),
            Offset(hx + hw - 13f * u, y),
            2f * u
        )
    }

    for (cell in 0 until COLS * ROWS) {
        val rect = wd.winRect(cell)
        val x = rect[0]
        val y = rect[1]
        val ww = rect[2]
        val wh = rect[3]

        // Тень окна, светлая рама, стекло и блик.
        drawRoundRect(
            Color(0xFF9A5947).copy(alpha = 0.36f),
            Offset(x - 5f * u, y - 3f * u),
            Size(ww + 10f * u, wh + 11f * u),
            CornerRadius(13f * u)
        )
        drawRoundRect(
            Color(0xFFFFEED0),
            Offset(x - 5f * u, y - 5f * u),
            Size(ww + 10f * u, wh + 10f * u),
            CornerRadius(13f * u)
        )
        drawRoundRect(
            Brush.verticalGradient(
                listOf(Color(0xFF8DC9E5), Color(0xFF68A9D0)),
                startY = y,
                endY = y + wh
            ),
            Offset(x, y),
            Size(ww, wh),
            CornerRadius(9f * u)
        )
        drawLine(
            Color.White.copy(alpha = 0.34f),
            Offset(x + ww * 0.16f, y + wh * 0.12f),
            Offset(x + ww * 0.16f, y + wh * 0.72f),
            3f * u,
            cap = StrokeCap.Round
        )
        drawRoundRect(
            Color.White.copy(alpha = 0.12f),
            Offset(x + ww * 0.25f, y + wh * 0.08f),
            Size(ww * 0.18f, wh * 0.22f),
            CornerRadius(5f * u)
        )

        val flame = wd.flames.firstOrNull { it.cell == cell }
        val rescue = wd.rescues.firstOrNull { it.cell == cell }
        val glass = Path().apply { addRoundRect(androidx.compose.ui.geometry.RoundRect(x, y, x + ww, y + wh, CornerRadius(9f * u))) }
        clipPath(glass) {
            if (flame != null) {
                // тёплый отсвет огня на стекле и копоть по верху
                drawRect(Brush.verticalGradient(listOf(Color(0x66FF8A2B), Color(0x00FF8A2B), Color(0x55FF6A2B)), startY = y, endY = y + wh), Offset(x, y), Size(ww, wh))
                drawRect(Brush.verticalGradient(listOf(Color(0x66302A2A), Color.Transparent), startY = y, endY = y + wh * 0.45f), Offset(x, y), Size(ww, wh * 0.45f))
            }
            if (flame != null || rescue != null) {
                // житель в окне: сначала зовёт на помощь, после тушения радуется и машет
                val happy = flame == null
                val rise = if (rescue != null) (1f - ((rescue.age - 0.8f) / 0.4f).coerceIn(0f, 1f)) else 1f
                drawResident(
                    cx = x + ww * 0.30f, sill = y + wh * (1.02f + (1f - rise) * 0.5f), height = wh * 0.62f,
                    cell = cell, happy = happy, t = wd.t + cell, u = u
                )
            }
            if (flame != null) drawFlame(x + ww * 0.66f, y + wh * 0.97f, ww * 0.62f, wh * 0.78f * flame.hp.coerceIn(0.35f, 1f), flame.age, cell, u)
        }
    }

    // Дым медленно поднимается из активных окон и быстро растворяется.
    for (puff in wd.smoke) {
        val fade = (puff.life / puff.maxLife).coerceIn(0f, 1f)
        val radius = (5f + (1f - fade) * 17f) * u
        val center = Offset(puff.x, puff.y)
        drawCircle(Color(0xFF687C85).copy(alpha = 0.10f * fade), radius * 1.55f, center)
        drawCircle(Color(0xFF71828A).copy(alpha = 0.22f * fade), radius, center)
        drawCircle(Color(0xFFB8C6C8).copy(alpha = 0.20f * fade), radius * 0.48f, Offset(puff.x - radius * 0.22f, puff.y - radius * 0.18f))
    }

    // Шланг тянется по земле к руке Зелика.
    val hand = Offset(wd.handX(), wd.handY())
    val hoseStart = Offset(wd.zelikX() + wd.zelikSize() * 0.12f, h * 0.93f)
    val hosePath = Path().apply {
        moveTo(hoseStart.x, hoseStart.y)
        cubicTo(
            wd.zelikX() + wd.zelikSize() * 0.58f, h * 0.99f,
            wd.zelikX() + wd.zelikSize() * 1.02f, h * 0.90f,
            hand.x, hand.y
        )
    }
    drawPath(hosePath, Color(0xFF684B83), style = androidx.compose.ui.graphics.drawscope.Stroke(width = 11f * u, cap = StrokeCap.Round))
    drawPath(hosePath, Color(0xFFB58BEA), style = androidx.compose.ui.graphics.drawscope.Stroke(width = 7f * u, cap = StrokeCap.Round))
    val nozzle = Offset(wd.muzzleX(), wd.muzzleY())

    val size = wd.zelikSize().toInt().coerceAtLeast(1)
    val hop = if (wd.joy > 0f) abs(sin(wd.joy * 8f)) * size * 0.13f else 0f
    drawImage(
        image = zelik,
        srcOffset = IntOffset(0, 0),
        srcSize = IntSize(256, 256),
        dstOffset = IntOffset(wd.zelikX().toInt(), (wd.zelikY() - hop).toInt()),
        dstSize = IntSize(size, size)
    )
    // Пожарное снаряжение рисуем поверх спрайта: лицо и силуэт Зелика остаются узнаваемыми.
    drawFirefighterGear(
        left = wd.zelikX(),
        top = wd.zelikY() - hop,
        characterSize = size.toFloat(),
        density = u
    )
    // Рука Зелика обхватывает сопло: плечо -> кисть в перчатке, сопло смотрит на цель.
    val zs = size.toFloat()
    val shoulder = Offset(wd.zelikX() + zs * 0.605f, wd.zelikY() - hop + zs * 0.595f)
    val handH = Offset(hand.x, hand.y - hop)
    val nz = Offset(nozzle.x, nozzle.y - hop)
    drawLine(Color(0xFF3F8F2E), shoulder, handH, zs * 0.082f, cap = StrokeCap.Round)
    drawLine(Color(0xFF6FD04A), shoulder, handH, zs * 0.064f, cap = StrokeCap.Round)
    drawLine(Color(0xFFE85B35), shoulder, Offset(shoulder.x + (handH.x - shoulder.x) * 0.45f, shoulder.y + (handH.y - shoulder.y) * 0.45f), zs * 0.088f, cap = StrokeCap.Round)
    drawLine(Color(0xFF394B5C), Offset(handH.x - wd.dirX * zs * 0.03f, handH.y - wd.dirY * zs * 0.03f), nz, 9f * u, cap = StrokeCap.Round)
    drawLine(Color(0xFFB9C4CE), Offset(handH.x - wd.dirX * zs * 0.03f, handH.y - wd.dirY * zs * 0.03f), nz, 5f * u, cap = StrokeCap.Round)
    drawCircle(Color(0xFF78C9F0), 3.2f * u, nz)
    drawCircle(Color(0xFFFFC94F), zs * 0.042f, handH)
    drawCircle(Color(0xFFE59A22), zs * 0.042f, handH, style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.5f * u))

    // Одна струя воды: плавная дуга от сопла к пальцу + брызги только там, где вода попала.
    if (wd.aiming) {
        val flight = 0.58f
        val g = 1150f * u
        val dx = wd.aimX - nozzle.x
        val dy = wd.aimY - nozzle.y
        val v0x = dx / flight
        val v0y = dy / flight - 0.5f * g * flight
        val jet = Path().apply {
            moveTo(nozzle.x, nozzle.y)
            for (k in 1..24) {
                val tt = flight * k / 24f
                lineTo(nozzle.x + v0x * tt, nozzle.y + v0y * tt + 0.5f * g * tt * tt)
            }
        }
        val pulse = 0.85f + 0.15f * sin(wd.t * 20f)
        drawPath(jet, Color(0xFF6CC3F2).copy(alpha = 0.55f * pulse), style = androidx.compose.ui.graphics.drawscope.Stroke(width = 9f * u, cap = StrokeCap.Round))
        drawPath(
            jet, Color.White.copy(alpha = 0.75f),
            style = androidx.compose.ui.graphics.drawscope.Stroke(
                width = 3.2f * u, cap = StrokeCap.Round,
                pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(14f * u, 9f * u), -wd.t * 260f * u)
            )
        )
    }

    // Брызги от попаданий.
    for (drop in wd.drops) {
        if (!drop.splash) continue
        val alpha = (drop.life * 2.2f).coerceIn(0.18f, 0.9f)
        val radius = 3.2f * u
        drawCircle(Color(0xFF4DAFE8).copy(alpha = alpha), radius, Offset(drop.x, drop.y))
    }

    // Восемь отметок прогресса.
    for (i in 0 until GOAL) {
        val x = w * 0.12f + i * 15f * u
        val y = h * 0.045f
        drawCircle(
            if (i < wd.out) Color(0xFFFFC94F) else Color.White.copy(alpha = 0.65f),
            5.5f * u,
            Offset(x, y)
        )
        if (i < wd.out) {
            drawCircle(Color.White.copy(alpha = 0.75f), 1.6f * u, Offset(x - 1.4f * u, y - 1.7f * u))
        }
    }
}

/** Огонь: несколько языков разной высоты, колышутся, внутри жёлтое ядро, вверх летят искры. */
private fun DrawScope.drawFlame(cx: Float, base: Float, width: Float, height: Float, age: Float, seed: Int, u: Float) {
    fun tongue(ox: Float, wf: Float, hf: Float, ph: Float, c: Color) {
        val w = width * wf
        val hh = height * hf * (0.92f + 0.08f * sin(age * 9f + ph))
        val sway = sin(age * 5.5f + ph) * w * 0.28f
        val tipX = cx + ox + sway
        val tipY = base - hh
        val bl = Offset(cx + ox - w * 0.5f, base)
        val br = Offset(cx + ox + w * 0.5f, base)
        val path = Path().apply {
            moveTo(bl.x, bl.y)
            cubicTo(bl.x - w * 0.22f, base - hh * 0.40f, tipX - w * 0.30f, tipY + hh * 0.34f, tipX, tipY)
            cubicTo(tipX + w * 0.30f, tipY + hh * 0.34f, br.x + w * 0.22f, base - hh * 0.40f, br.x, br.y)
            close()
        }
        drawPath(path, c)
    }
    val ph = seed * 1.7f
    drawCircle(Color(0x44FFB24A), width * 0.75f, Offset(cx, base - height * 0.35f))
    tongue(-width * 0.26f, 0.42f, 0.62f, ph, Color(0xFFD9381E))
    tongue(width * 0.27f, 0.40f, 0.55f, ph + 2f, Color(0xFFD9381E))
    tongue(0f, 0.62f, 1.0f, ph + 4f, Color(0xFFEE5A24))
    tongue(0f, 0.44f, 0.74f, ph + 1f, Color(0xFFFF9A2E))
    tongue(0f, 0.26f, 0.46f, ph + 3f, Color(0xFFFFD955))
    tongue(0f, 0.12f, 0.24f, ph + 5f, Color(0xFFFFF4C0))
    // искры
    for (k in 0 until 3) {
        val f = ((age * 0.9f + k * 0.33f + seed * 0.07f) % 1f)
        val sx = cx + sin(age * 3f + k * 2.1f + seed) * width * 0.35f
        val sy = base - height * (0.5f + f * 0.9f)
        drawCircle(Color(0xFFFFC14A).copy(alpha = (1f - f) * 0.9f), (1.6f - f) * u * 1.4f, Offset(sx, sy))
    }
}

/** Житель по пояс в окне: волосы, лицо, шея, плечи, руки; зовёт на помощь или радуется. */
private fun DrawScope.drawResident(cx: Float, sill: Float, height: Float, cell: Int, happy: Boolean, t: Float, u: Float) {
    val skins = intArrayOf(0xFFF2C6A0.toInt(), 0xFFD9A074.toInt(), 0xFFB57A52.toInt(), 0xFFF6D3B3.toInt())
    val hairs = intArrayOf(0xFF4A3426.toInt(), 0xFF1F1A1A.toInt(), 0xFFB8742E.toInt(), 0xFF8C8C92.toInt())
    val shirts = intArrayOf(0xFF4F8FD6.toInt(), 0xFF5DB08A.toInt(), 0xFFD6728A.toInt(), 0xFF8E78C9.toInt())
    val skin = Color(skins[cell % 4]); val hair = Color(hairs[(cell / 2) % 4]); val shirt = Color(shirts[(cell + 1) % 4])
    val hh = height
    val headR = hh * 0.2f
    val shoulderY = sill - hh * 0.38f
    val headC = Offset(cx, shoulderY - headR * 1.25f)
    // руки
    val wave = sin(t * (if (happy) 7f else 11f))
    for (side in intArrayOf(-1, 1)) {
        val sh = Offset(cx + side * hh * 0.2f, shoulderY + hh * 0.05f)
        val hand = Offset(
            cx + side * hh * (0.38f + 0.04f * wave),
            shoulderY - hh * (if (happy && side < 0) 0.02f else 0.30f) - hh * 0.06f * wave * (if (side > 0) 1f else 0.4f)
        )
        drawLine(shirt, sh, hand, hh * 0.1f, cap = StrokeCap.Round)
        drawCircle(skin, hh * 0.06f, hand)
    }
    // торс и шея
    drawRoundRect(shirt, Offset(cx - hh * 0.24f, shoulderY), Size(hh * 0.48f, hh * 0.6f), CornerRadius(hh * 0.14f))
    drawRect(skin, Offset(cx - headR * 0.32f, shoulderY - headR * 0.5f), Size(headR * 0.64f, headR * 0.7f))
    // голова и причёска
    drawOval(skin, Offset(headC.x - headR * 0.92f, headC.y - headR), Size(headR * 1.84f, headR * 2.1f))
    drawArc(hair, 180f, 180f, true, Offset(headC.x - headR, headC.y - headR * 1.08f), Size(headR * 2f, headR * 1.7f))
    drawCircle(Color(0xFF3B2F2A), headR * 0.09f, Offset(headC.x - headR * 0.38f, headC.y + headR * 0.05f))
    drawCircle(Color(0xFF3B2F2A), headR * 0.09f, Offset(headC.x + headR * 0.38f, headC.y + headR * 0.05f))
    val mouthTop = headC.y + headR * 0.45f
    if (happy) {
        drawArc(Color(0xFF8C3F3A), 10f, 160f, false, Offset(headC.x - headR * 0.35f, mouthTop - headR * 0.2f), Size(headR * 0.7f, headR * 0.45f), style = androidx.compose.ui.graphics.drawscope.Stroke(width = headR * 0.12f, cap = StrokeCap.Round))
    } else {
        drawOval(Color(0xFF8C3F3A), Offset(headC.x - headR * 0.16f, mouthTop), Size(headR * 0.32f, headR * 0.3f))
        drawLine(Color(0xFF3B2F2A), Offset(headC.x - headR * 0.6f, headC.y - headR * 0.28f), Offset(headC.x - headR * 0.2f, headC.y - headR * 0.4f), headR * 0.08f, cap = StrokeCap.Round)
        drawLine(Color(0xFF3B2F2A), Offset(headC.x + headR * 0.6f, headC.y - headR * 0.28f), Offset(headC.x + headR * 0.2f, headC.y - headR * 0.4f), headR * 0.08f, cap = StrokeCap.Round)
    }
}

/** Детская пожарная форма: каска, куртка со светоотражателями и сапоги. */
private fun DrawScope.drawFirefighterGear(
    left: Float,
    top: Float,
    characterSize: Float,
    density: Float
) {
    val s = characterSize
    val u = density
    val helmet = Color(0xFFFFB52E)
    val helmetShade = Color(0xFFE58A22)
    val jacket = Color(0xFFE85B35)
    val jacketShade = Color(0xFFB94432)
    val reflective = Color(0xFFFFE99A)
    val boot = Color(0xFF394B5C)

    // Координаты сверены с кадром 0 wl_zelik: голова .25–.55, глаза .34–.46, туловище .55–.76, ступни до .81.
    // Каска сидит на макушке над глазами, антенны торчат по бокам.
    val helmetPath = Path().apply {
        moveTo(left + s * 0.350f, top + s * 0.325f)
        quadraticTo(left + s * 0.360f, top + s * 0.225f, left + s * 0.50f, top + s * 0.225f)
        quadraticTo(left + s * 0.640f, top + s * 0.225f, left + s * 0.650f, top + s * 0.325f)
        close()
    }
    drawPath(helmetPath, helmet)
    drawRoundRect(
        helmetShade,
        Offset(left + s * 0.335f, top + s * 0.312f),
        Size(s * 0.33f, s * 0.032f),
        CornerRadius(s * 0.016f)
    )
    drawRoundRect(
        reflective,
        Offset(left + s * 0.475f, top + s * 0.245f),
        Size(s * 0.05f, s * 0.012f),
        CornerRadius(s * 0.006f)
    )
    // Эмблема щита на каске.
    drawCircle(Color(0xFFFFF3D0), s * 0.025f, Offset(left + s * 0.50f, top + s * 0.282f))
    drawCircle(Color(0xFFE85B35), s * 0.013f, Offset(left + s * 0.50f, top + s * 0.282f))

    // Куртка только на туловище (ниже подбородка), лицо не закрывает.
    val coat = Path().apply {
        moveTo(left + s * 0.395f, top + s * 0.585f)
        quadraticTo(left + s * 0.50f, top + s * 0.565f, left + s * 0.605f, top + s * 0.585f)
        lineTo(left + s * 0.625f, top + s * 0.725f)
        quadraticTo(left + s * 0.50f, top + s * 0.765f, left + s * 0.375f, top + s * 0.725f)
        close()
    }
    drawPath(coat, jacket)
    // Короткие рукава на руках.
    drawLine(jacket, Offset(left + s * 0.385f, top + s * 0.60f), Offset(left + s * 0.350f, top + s * 0.665f), s * 0.07f, cap = StrokeCap.Round)
    drawLine(jacket, Offset(left + s * 0.615f, top + s * 0.60f), Offset(left + s * 0.650f, top + s * 0.665f), s * 0.07f, cap = StrokeCap.Round)
    drawLine(reflective, Offset(left + s * 0.335f, top + s * 0.652f), Offset(left + s * 0.368f, top + s * 0.672f), s * 0.016f, cap = StrokeCap.Round)
    drawLine(reflective, Offset(left + s * 0.665f, top + s * 0.652f), Offset(left + s * 0.632f, top + s * 0.672f), s * 0.016f, cap = StrokeCap.Round)

    // Две светоотражающие полосы и центральная застёжка.
    drawLine(reflective, Offset(left + s * 0.395f, top + s * 0.635f), Offset(left + s * 0.605f, top + s * 0.635f), s * 0.024f, cap = StrokeCap.Round)
    drawLine(reflective, Offset(left + s * 0.395f, top + s * 0.690f), Offset(left + s * 0.605f, top + s * 0.690f), s * 0.024f, cap = StrokeCap.Round)
    drawLine(jacketShade, Offset(left + s * 0.50f, top + s * 0.575f), Offset(left + s * 0.50f, top + s * 0.74f), s * 0.010f)

    // Сапоги — накладки на нижней части ног, ступни до 0.81.
    drawRoundRect(boot, Offset(left + s * 0.395f, top + s * 0.765f), Size(s * 0.095f, s * 0.062f), CornerRadius(s * 0.022f))
    drawRoundRect(boot, Offset(left + s * 0.510f, top + s * 0.765f), Size(s * 0.095f, s * 0.062f), CornerRadius(s * 0.022f))
    drawLine(reflective, Offset(left + s * 0.405f, top + s * 0.795f), Offset(left + s * 0.48f, top + s * 0.795f), s * 0.010f, cap = StrokeCap.Round)
    drawLine(reflective, Offset(left + s * 0.52f, top + s * 0.795f), Offset(left + s * 0.595f, top + s * 0.795f), s * 0.010f, cap = StrokeCap.Round)
}
