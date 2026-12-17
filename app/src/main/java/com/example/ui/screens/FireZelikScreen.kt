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
    fun muzzleX() = zelikX() + zelikSize() * 0.77f
    fun muzzleY() = zelikY() + zelikSize() * 0.52f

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

        if (aiming) {
            spray += dt
            while (spray >= 0.035f) {
                spray -= 0.035f
                val flight = 0.58f
                val gravity = 1150f * u
                val dx = aimX - muzzleX()
                val dy = aimY - muzzleY()
                val jitter = (rnd.nextFloat() - 0.5f) * 22f * u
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
        if (flame != null) {
            val pulse = 0.94f + 0.06f * sin(flame.age * 8f)
            val scale = flame.hp.coerceIn(0.32f, 1f) * pulse
            val cx = x + ww / 2f
            val base = y + wh * 0.88f
            val fw = ww * 0.31f * scale
            val fh = wh * 0.68f * scale
            val flamePath = Path().apply {
                moveTo(cx, base)
                cubicTo(cx - fw * 1.45f, base - fh * 0.38f, cx - fw * 0.55f, base - fh * 0.92f, cx, base - fh)
                cubicTo(cx + fw * 0.18f, base - fh * 0.78f, cx + fw * 1.35f, base - fh * 0.60f, cx, base)
                close()
            }
            drawPath(flamePath, Color(0xFFE95F45))
            drawOval(
                Brush.verticalGradient(listOf(Color(0xFFFFE28A), Color(0xFFFFB94F))),
                Offset(cx - fw * 0.47f, base - fh * 0.62f),
                Size(fw * 0.94f, fh * 0.58f)
            )
            drawCircle(Color(0xFF75412F), 2.2f * u, Offset(cx - fw * 0.17f, base - fh * 0.36f))
            drawCircle(Color(0xFF75412F), 2.2f * u, Offset(cx + fw * 0.17f, base - fh * 0.36f))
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

    // Спасённые жители мягко вылетают из окна к безопасной площадке у дома.
    for (rescue in wd.rescues) {
        drawRescuedResident(wd, rescue)
    }

    // Шланг проходит к руке Зелика, а не пересекает сцену отдельной диагональной палкой.
    val hoseStart = Offset(wd.zelikX() + wd.zelikSize() * 0.12f, h * 0.93f)
    val nozzle = Offset(wd.muzzleX(), wd.muzzleY())
    val hosePath = Path().apply {
        moveTo(hoseStart.x, hoseStart.y)
        cubicTo(
            wd.zelikX() + wd.zelikSize() * 0.58f, h * 0.97f,
            wd.zelikX() + wd.zelikSize() * 0.93f, h * 0.91f,
            nozzle.x, nozzle.y
        )
    }
    drawPath(hosePath, Color(0xFF684B83), style = androidx.compose.ui.graphics.drawscope.Stroke(width = 11f * u, cap = StrokeCap.Round))
    drawPath(hosePath, Color(0xFFB58BEA), style = androidx.compose.ui.graphics.drawscope.Stroke(width = 7f * u, cap = StrokeCap.Round))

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
    // Наконечник шланга поверх спрайта — струя всегда начинается из видимой точки.
    drawCircle(Color(0xFF4F5966), 8f * u, nozzle)
    drawCircle(Color(0xFFE0E7EC), 5f * u, nozzle)
    drawCircle(Color(0xFF78C9F0), 2.5f * u, nozzle)

    if (wd.aiming) {
        val target = Offset(wd.aimX, wd.aimY)
        val pulse = 0.78f + 0.22f * sin(wd.t * 18f)
        drawLine(Color(0xFF8BD8FF).copy(alpha = 0.22f * pulse), nozzle, target, 12f * u, cap = StrokeCap.Round)
        drawLine(Color(0xFFD8F5FF).copy(alpha = 0.70f * pulse), nozzle, target, 5f * u, cap = StrokeCap.Round)
        drawLine(Color.White.copy(alpha = 0.72f * pulse), nozzle, target, 1.5f * u, cap = StrokeCap.Round)
        drawCircle(Color(0xFFBCEEFF).copy(alpha = 0.8f), 5f * u, target)
    }

    // Капли и брызги.
    for (drop in wd.drops) {
        val alpha = (drop.life * 2.2f).coerceIn(0.18f, 0.9f)
        val radius = (if (drop.splash) 3.2f else 5.2f) * u
        drawCircle(Color(0xFF4DAFE8).copy(alpha = alpha), radius, Offset(drop.x, drop.y))
        if (!drop.splash) {
            drawCircle(Color.White.copy(alpha = alpha * 0.65f), radius * 0.35f, Offset(drop.x - radius * 0.25f, drop.y - radius * 0.25f))
        }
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

private fun DrawScope.drawRescuedResident(world: FireWorld, rescue: Rescue) {
    val rect = world.winRect(rescue.cell)
    val progress = (rescue.age / 1.2f).coerceIn(0f, 1f)
    val eased = progress * progress * (3f - 2f * progress)
    val startX = rect[0] + rect[2] * 0.5f
    val startY = rect[1] + rect[3] * 0.58f
    val endX = world.houseX() + world.houseW() * 0.12f
    val endY = world.houseTop() + world.houseH() * 0.91f
    val arc = sin(progress * Math.PI).toFloat()
    val x = startX + (endX - startX) * eased - arc * 24f * world.u
    val y = startY + (endY - startY) * eased - arc * 82f * world.u
    val scale = (1f - progress * 0.28f).coerceAtLeast(0.65f)
    val unit = (min(rect[2], rect[3]) * 0.25f * scale).coerceAtLeast(9f * world.u)
    val suit = when (rescue.cell % 4) {
        0 -> Color(0xFF4FAD91)
        1 -> Color(0xFF6D9FE0)
        2 -> Color(0xFFE7A45C)
        else -> Color(0xFFB18BD9)
    }
    val head = Offset(x, y - unit * 0.28f)
    drawCircle(Color(0xFFFFDFAE).copy(alpha = 0.18f * (1f - progress)), unit * 1.8f, Offset(x, y))
    drawRoundRect(suit, Offset(x - unit * 0.48f, y + unit * 0.18f), Size(unit * 0.96f, unit * 0.95f), CornerRadius(unit * 0.36f))
    drawLine(suit, Offset(x - unit * 0.35f, y + unit * 0.42f), Offset(x - unit * 0.78f, y + unit * 0.05f), unit * 0.20f, cap = StrokeCap.Round)
    drawLine(suit, Offset(x + unit * 0.35f, y + unit * 0.42f), Offset(x + unit * 0.78f, y + unit * 0.05f), unit * 0.20f, cap = StrokeCap.Round)
    drawCircle(Color(0xFFFFD7A5), unit * 0.48f, head)
    drawCircle(Color(0xFF543E35), unit * 0.055f, Offset(x - unit * 0.16f, head.y - unit * 0.02f))
    drawCircle(Color(0xFF543E35), unit * 0.055f, Offset(x + unit * 0.16f, head.y - unit * 0.02f))
    drawArc(Color(0xFF9A5A4A), 12f, 156f, false, Offset(x - unit * 0.16f, head.y + unit * 0.05f), Size(unit * 0.32f, unit * 0.22f), style = androidx.compose.ui.graphics.drawscope.Stroke(width = unit * 0.045f))
    if (progress < 0.82f) {
        val sparkle = 1f - progress
        drawCircle(Color(0xFFFFD66E).copy(alpha = sparkle), 2.8f * world.u, Offset(x - unit * 0.9f, y - unit * 0.8f))
        drawCircle(Color.White.copy(alpha = sparkle), 2f * world.u, Offset(x + unit * 0.95f, y - unit * 0.55f))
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

    // Каска расположена над глазами: антенны и выражение мордочки остаются открытыми.
    val helmetPath = Path().apply {
        moveTo(left + s * 0.355f, top + s * 0.315f)
        quadraticTo(left + s * 0.37f, top + s * 0.205f, left + s * 0.50f, top + s * 0.205f)
        quadraticTo(left + s * 0.635f, top + s * 0.205f, left + s * 0.65f, top + s * 0.315f)
        close()
    }
    drawPath(helmetPath, helmet)
    drawArc(
        helmetShade, 180f, 180f, false,
        Offset(left + s * 0.355f, top + s * 0.285f),
        Size(s * 0.295f, s * 0.095f),
        style = androidx.compose.ui.graphics.drawscope.Stroke(width = s * 0.018f)
    )
    drawRoundRect(
        helmetShade,
        Offset(left + s * 0.325f, top + s * 0.302f),
        Size(s * 0.35f, s * 0.035f),
        CornerRadius(s * 0.018f)
    )
    drawRoundRect(
        reflective,
        Offset(left + s * 0.475f, top + s * 0.238f),
        Size(s * 0.05f, s * 0.012f),
        CornerRadius(s * 0.006f)
    )
    // Маленькая эмблема щита на каске.
    drawCircle(Color(0xFFFFF3D0), s * 0.027f, Offset(left + s * 0.50f, top + s * 0.285f))
    drawCircle(Color(0xFFE85B35), s * 0.014f, Offset(left + s * 0.50f, top + s * 0.285f))

    // Куртка повторяет форму туловища и не закрывает лицо.
    val coat = Path().apply {
        moveTo(left + s * 0.405f, top + s * 0.505f)
        quadraticTo(left + s * 0.50f, top + s * 0.465f, left + s * 0.595f, top + s * 0.505f)
        lineTo(left + s * 0.635f, top + s * 0.735f)
        quadraticTo(left + s * 0.50f, top + s * 0.785f, left + s * 0.365f, top + s * 0.735f)
        close()
    }
    drawPath(coat, jacket)
    // Рукава поверх зелёных рук — короткие, с округлыми манжетами.
    drawLine(jacket, Offset(left + s * 0.405f, top + s * 0.545f), Offset(left + s * 0.335f, top + s * 0.655f), s * 0.075f, cap = StrokeCap.Round)
    drawLine(jacket, Offset(left + s * 0.595f, top + s * 0.545f), Offset(left + s * 0.665f, top + s * 0.655f), s * 0.075f, cap = StrokeCap.Round)
    drawLine(reflective, Offset(left + s * 0.37f, top + s * 0.635f), Offset(left + s * 0.34f, top + s * 0.674f), s * 0.022f, cap = StrokeCap.Round)
    drawLine(reflective, Offset(left + s * 0.63f, top + s * 0.635f), Offset(left + s * 0.66f, top + s * 0.674f), s * 0.022f, cap = StrokeCap.Round)

    // Две широкие светоотражающие полосы и центральная застёжка.
    drawLine(reflective, Offset(left + s * 0.385f, top + s * 0.625f), Offset(left + s * 0.615f, top + s * 0.625f), s * 0.026f, cap = StrokeCap.Round)
    drawLine(reflective, Offset(left + s * 0.375f, top + s * 0.695f), Offset(left + s * 0.625f, top + s * 0.695f), s * 0.026f, cap = StrokeCap.Round)
    drawLine(jacketShade, Offset(left + s * 0.50f, top + s * 0.525f), Offset(left + s * 0.50f, top + s * 0.735f), s * 0.012f)
    drawCircle(Color(0xFFFFD6A0), s * 0.012f, Offset(left + s * 0.515f, top + s * 0.565f))

    // Сапоги — отдельные тёмные накладки у ступней.
    drawRoundRect(boot, Offset(left + s * 0.385f, top + s * 0.785f), Size(s * 0.105f, s * 0.065f), CornerRadius(s * 0.025f))
    drawRoundRect(boot, Offset(left + s * 0.515f, top + s * 0.785f), Size(s * 0.105f, s * 0.065f), CornerRadius(s * 0.025f))
    drawLine(reflective, Offset(left + s * 0.395f, top + s * 0.825f), Offset(left + s * 0.48f, top + s * 0.825f), s * 0.012f, cap = StrokeCap.Round)
    drawLine(reflective, Offset(left + s * 0.525f, top + s * 0.825f), Offset(left + s * 0.61f, top + s * 0.825f), s * 0.012f, cap = StrokeCap.Round)
}
