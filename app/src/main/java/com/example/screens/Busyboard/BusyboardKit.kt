package com.example.screens.Busyboard

import com.example.shared.withFrameNanosEco
import com.example.shared.ToyIconStar
import android.os.SystemClock
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size

import androidx.compose.ui.geometry.CornerRadius

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap

import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform

import androidx.compose.ui.graphics.drawscope.Stroke

import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.shared.ColorBlue
import com.example.shared.ColorGreen
import com.example.shared.ColorInk
import com.example.shared.ColorOrange
import com.example.shared.ColorPink
import com.example.shared.ColorPurple
import com.example.shared.ColorYellow
import com.example.shared.Haptics
import com.example.shared.i18n.Text
import kotlinx.coroutines.isActive
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import kotlin.random.Random

/** Общие настройки и «руки» для всех деталей доски: звук, вибрация, награда, касание. */
internal class BbCtx(
    val audio: BbAudio,
    private val haptics: Haptics,
    val toddler: Boolean,
    private val onReward: (BbElement) -> Unit,
    private val onTouch: () -> Unit
) {
    private val buzzGate = BbGate(longArrayOf(80L), globalLimit = 3, globalWindowMs = 250L)

    fun touch() = onTouch()

    fun reward(e: BbElement) = onReward(e)

    /** Лёгкий «тык» в пальцы — не чаще раза в 80 мс, чтобы вибрация не жужжала. */
    fun buzz() {
        if (buzzGate.allow(0, SystemClock.uptimeMillis())) haptics.vibrateShort()
    }

    /** Весомый «бум» (рычаг дошёл до упора, замок открылся). */
    fun thump() {
        if (buzzGate.allow(0, SystemClock.uptimeMillis())) haptics.vibrate(28L)
    }

    /** Сколько частиц пускать: малышам вдвое меньше (спокойнее для глаз). */
    fun n(count: Int): Int = if (toddler) max(3, count / 2) else count
}

// ───────────────────────── кадры и перерисовка ─────────────────────────

/** Счётчик перерисовки: Canvas читает [value] первой строкой, а жесты и кадры вызывают [bump]. */
internal class BbTick {
    private val s = mutableIntStateOf(0)
    val value: Int get() = s.intValue

    fun bump() {
        s.intValue = s.intValue + 1
    }
}

/**
 * Кадровый цикл детали. [onFrame] получает dt в секундах и возвращает true, если надо перерисоваться.
 * Пока ничего не движется, возвращайте false — тогда перерисовок нет.
 */
@Composable
internal fun rememberBbTick(onFrame: (dt: Float) -> Boolean): BbTick {
    val tick = remember { BbTick() }
    val frame by rememberUpdatedState(onFrame)
    LaunchedEffect(Unit) {
        var last = 0L
        while (isActive) {
            withFrameNanosEco { now ->
                val dt = if (last == 0L) 0f else ((now - last) / 1_000_000_000f).coerceIn(0f, 0.05f)
                last = now
                if (frame(dt)) tick.bump()
            }
        }
    }
    return tick
}

// ───────────────────────── жесты ─────────────────────────

/**
 * Один палец: касание, перетаскивание, отпускание. [onUp] вызывается ВСЕГДА (даже при отмене жеста),
 * поэтому деталь никогда не «залипает» в состоянии «держат» и не звучит после того, как палец убран.
 * Колбэки захватываются один раз — ссылайтесь только на стабильные объекты (remember { ... }).
 */
internal fun Modifier.bbGesture(
    onDown: (Offset) -> Unit = {},
    onMove: (pos: Offset, delta: Offset) -> Unit = { _, _ -> },
    onUp: (pos: Offset, wasTap: Boolean) -> Unit = { _, _ -> }
): Modifier = pointerInput(Unit) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        down.consume()
        val start = down.position
        var pos = start
        var moved = false
        onDown(pos)
        while (true) {
            val ev = awaitPointerEvent()
            val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
            if (!ch.pressed) {
                ch.consume()
                break
            }
            val d = ch.positionChange()
            if (d != Offset.Zero) {
                pos = ch.position
                if ((pos - start).getDistance() > viewConfiguration.touchSlop) moved = true
                onMove(pos, d)
                ch.consume()
            }
        }
        onUp(pos, !moved)
    }
}

// ───────────────────────── частицы ─────────────────────────

internal const val BB_DOT = 0
internal const val BB_STAR = 1
internal const val BB_SPARK = 2

internal val BB_CONFETTI: List<Color> = listOf(ColorPink, ColorYellow, ColorGreen, ColorOrange, ColorBlue, ColorPurple)

/** Пул частиц без аллокаций на кадр: точки, звёздочки и искры-чёрточки. */
internal class BbParticles(private val cap: Int) {
    private val x = FloatArray(cap)
    private val y = FloatArray(cap)
    private val vx = FloatArray(cap)
    private val vy = FloatArray(cap)
    private val life = FloatArray(cap)
    private val maxLife = FloatArray(cap)
    private val size = FloatArray(cap)
    private val color = IntArray(cap)
    private val kind = IntArray(cap)
    private val star = Path()

    var count = 0
        private set

    fun emit(px: Float, py: Float, pvx: Float, pvy: Float, ttl: Float, sz: Float, c: Color, k: Int = BB_DOT) {
        if (count >= cap) return
        val i = count++
        x[i] = px; y[i] = py; vx[i] = pvx; vy[i] = pvy
        life[i] = ttl; maxLife[i] = ttl; size[i] = sz; color[i] = c.toArgb(); kind[i] = k
    }

    /** Веер частиц во все стороны из точки. */
    fun burst(cx: Float, cy: Float, n: Int, speed: Float, ttl: Float, sz: Float, colors: List<Color>, k: Int = BB_STAR) {
        repeat(n) {
            val a = Random.nextFloat() * 2f * PI.toFloat()
            val s = speed * (0.35f + Random.nextFloat() * 0.65f)
            emit(cx, cy, cos(a) * s, sin(a) * s, ttl * (0.7f + Random.nextFloat() * 0.5f), sz * (0.7f + Random.nextFloat() * 0.6f), colors.random(), k)
        }
    }

    /** true, если после шага остались живые частицы (нужна ещё перерисовка). */
    fun update(dt: Float, gravity: Float): Boolean {
        var i = 0
        while (i < count) {
            life[i] -= dt
            if (life[i] <= 0f) {
                val last = --count
                x[i] = x[last]; y[i] = y[last]; vx[i] = vx[last]; vy[i] = vy[last]
                life[i] = life[last]; maxLife[i] = maxLife[last]; size[i] = size[last]
                color[i] = color[last]; kind[i] = kind[last]
                continue
            }
            vy[i] += gravity * dt
            x[i] += vx[i] * dt
            y[i] += vy[i] * dt
            i++
        }
        return count > 0
    }

    fun clear() {
        count = 0
    }

    fun draw(scope: DrawScope) {
        for (i in 0 until count) {
            val a = (life[i] / maxLife[i]).coerceIn(0f, 1f)
            val c = Color(color[i]).copy(alpha = a)
            when (kind[i]) {
                BB_STAR -> {
                    star.rewind()
                    val r = size[i] * (0.6f + 0.4f * a)
                    for (k in 0 until 10) {
                        val rr = if (k % 2 == 0) r else r * 0.45f
                        val ang = (-PI / 2 + k * PI / 5).toFloat()
                        val px = x[i] + cos(ang) * rr
                        val py = y[i] + sin(ang) * rr
                        if (k == 0) star.moveTo(px, py) else star.lineTo(px, py)
                    }
                    star.close()
                    scope.drawPath(star, c)
                }
                BB_SPARK -> scope.drawLine(
                    c, Offset(x[i], y[i]), Offset(x[i] - vx[i] * 0.04f, y[i] - vy[i] * 0.04f),
                    strokeWidth = size[i], cap = androidx.compose.ui.graphics.StrokeCap.Round
                )
                else -> scope.drawCircle(c, size[i] * (0.5f + 0.5f * a), Offset(x[i], y[i]))
            }
        }
    }
}

// ───────────────────────── рисованные символы в Canvas ─────────────────────────

/** Символы бизиборда рисуются примитивами: одинаковы на любом телефоне, в отличие от эмодзи-шрифта. */
internal enum class BbSymbol { CHICK, BEAR, DUCK, OCTOPUS, CAR, UNICORN, DOG, CANDY, STAR, GIFT, STRAWBERRY, BALLOON, APPLE, RAINBOW, CAT }

internal fun DrawScope.bbSymbol(kind: BbSymbol, cx: Float, cy: Float, sz: Float, alpha: Float = 1f) {
    if (sz <= 0f) return
    val a = alpha.coerceIn(0f, 1f)
    withTransform({ translate(cx, cy); scale(sz / 100f, sz / 100f, Offset.Zero) }) {
        when (kind) {
            BbSymbol.CHICK -> {
                drawCircle(Color(0xFFFFD54F).copy(alpha = a), 30f, Offset.Zero)
                drawCircle(Color(0xFFFFB300).copy(alpha = a), 12f, Offset(14f, 4f))
                drawPath(Path().apply { moveTo(26f, -6f); lineTo(42f, 0f); lineTo(26f, 8f); close() }, Color(0xFFF57C00).copy(alpha = a))
                drawCircle(Color(0xFF3B2A20).copy(alpha = a), 4f, Offset(-8f, -8f))
                drawLine(Color(0xFFF57C00).copy(alpha = a), Offset(-6f, 28f), Offset(-10f, 40f), 5f, StrokeCap.Round)
                drawLine(Color(0xFFF57C00).copy(alpha = a), Offset(8f, 28f), Offset(12f, 40f), 5f, StrokeCap.Round)
            }
            BbSymbol.BEAR -> {
                drawCircle(Color(0xFF9E6B4A).copy(alpha = a), 13f, Offset(-22f, -24f))
                drawCircle(Color(0xFF9E6B4A).copy(alpha = a), 13f, Offset(22f, -24f))
                drawCircle(Color(0xFF9E6B4A).copy(alpha = a), 32f, Offset.Zero)
                drawOval(Color(0xFFEDD2B8).copy(alpha = a), Offset(-16f, 4f), Size(32f, 24f))
                drawCircle(Color(0xFF3B2A20).copy(alpha = a), 6f, Offset.Zero)
                drawCircle(Color(0xFF3B2A20).copy(alpha = a), 4f, Offset(-13f, -10f))
                drawCircle(Color(0xFF3B2A20).copy(alpha = a), 4f, Offset(13f, -10f))
            }
            BbSymbol.DUCK -> {
                drawOval(Color(0xFFFFD54F).copy(alpha = a), Offset(-32f, -8f), Size(56f, 40f))
                drawCircle(Color(0xFFFFD54F).copy(alpha = a), 18f, Offset(22f, -18f))
                drawPath(Path().apply { moveTo(36f, -20f); lineTo(54f, -14f); lineTo(36f, -8f); close() }, Color(0xFFF57C00).copy(alpha = a))
                drawCircle(Color(0xFF3B2A20).copy(alpha = a), 3.5f, Offset(20f, -22f))
            }
            BbSymbol.OCTOPUS -> {
                drawPath(Path().apply { moveTo(-30f, 6f); quadraticTo(-30f, -32f, 0f, -32f); quadraticTo(30f, -32f, 30f, 6f); close() }, Color(0xFF9C6BD6).copy(alpha = a))
                for (k in -2..2) drawArc(Color(0xFF9C6BD6).copy(alpha = a), 0f, 180f, false, Offset(k * 14f - 8f, 2f), Size(16f, 26f), style = Stroke(7f, cap = StrokeCap.Round))
                drawCircle(Color(0xFF3B2A20).copy(alpha = a), 4f, Offset(-10f, -8f))
                drawCircle(Color(0xFF3B2A20).copy(alpha = a), 4f, Offset(10f, -8f))
            }
            BbSymbol.CAR -> {
                drawRoundRect(Color(0xFFE53935).copy(alpha = a), Offset(-38f, -6f), Size(76f, 28f), CornerRadius(8f))
                drawRoundRect(Color(0xFFEF5350).copy(alpha = a), Offset(-20f, -24f), Size(40f, 20f), CornerRadius(8f))
                drawCircle(Color(0xFF37474F).copy(alpha = a), 10f, Offset(-22f, 24f))
                drawCircle(Color(0xFF37474F).copy(alpha = a), 10f, Offset(22f, 24f))
            }
            BbSymbol.UNICORN -> {
                drawOval(Color(0xFFFDFBF7).copy(alpha = a), Offset(-28f, -22f), Size(56f, 50f))
                drawPath(Path().apply { moveTo(-6f, -20f); lineTo(2f, -46f); lineTo(10f, -20f); close() }, Color(0xFFFFD54F).copy(alpha = a))
                for ((i, col) in listOf(0xFFFF6F61, 0xFFFFB84D, 0xFF6FC46A).withIndex()) {
                    drawCircle(Color(col).copy(alpha = a), 9f, Offset(14f - i * 6f, -18f + i * 6f))
                }
                drawCircle(Color(0xFF3B2A20).copy(alpha = a), 4f, Offset(-10f, -4f))
                drawCircle(Color(0xFF3B2A20).copy(alpha = a), 4f, Offset(10f, -4f))
            }
            BbSymbol.DOG -> {
                drawOval(Color(0xFF8D5A3B).copy(alpha = a), Offset(-34f, -22f), Size(18f, 34f))
                drawOval(Color(0xFF8D5A3B).copy(alpha = a), Offset(16f, -22f), Size(18f, 34f))
                drawCircle(Color(0xFFA9764F).copy(alpha = a), 30f, Offset.Zero)
                drawOval(Color(0xFFEDD2B8).copy(alpha = a), Offset(-14f, 2f), Size(28f, 22f))
                drawCircle(Color(0xFF3B2A20).copy(alpha = a), 6f, Offset.Zero)
                drawCircle(Color(0xFF3B2A20).copy(alpha = a), 4f, Offset(-12f, -10f))
                drawCircle(Color(0xFF3B2A20).copy(alpha = a), 4f, Offset(12f, -10f))
            }
            BbSymbol.CAT -> {
                drawPath(Path().apply { moveTo(-26f, -12f); lineTo(-30f, -42f); lineTo(-6f, -26f); close() }, Color(0xFFFFB74D).copy(alpha = a))
                drawPath(Path().apply { moveTo(26f, -12f); lineTo(30f, -42f); lineTo(6f, -26f); close() }, Color(0xFFFFB74D).copy(alpha = a))
                drawCircle(Color(0xFFFFB74D).copy(alpha = a), 30f, Offset.Zero)
                drawCircle(Color(0xFF3B2A20).copy(alpha = a), 4f, Offset(-11f, -6f))
                drawCircle(Color(0xFF3B2A20).copy(alpha = a), 4f, Offset(11f, -6f))
                drawCircle(Color(0xFFE4798C).copy(alpha = a), 4f, Offset(0f, 8f))
                for (k in -1..1) {
                    drawLine(Color(0xFF7A5540).copy(alpha = a), Offset(-14f, 6f + k * 6f), Offset(-34f, 2f + k * 8f), 2f, StrokeCap.Round)
                    drawLine(Color(0xFF7A5540).copy(alpha = a), Offset(14f, 6f + k * 6f), Offset(34f, 2f + k * 8f), 2f, StrokeCap.Round)
                }
            }
            BbSymbol.CANDY -> {
                drawCircle(Color(0xFFFF5B8F).copy(alpha = a), 24f, Offset.Zero)
                drawCircle(Color.White.copy(alpha = 0.5f * a), 8f, Offset(-8f, -8f))
                drawPath(Path().apply { moveTo(-24f, 0f); lineTo(-46f, -16f); lineTo(-46f, 16f); close() }, Color(0xFFFF8FB3).copy(alpha = a))
                drawPath(Path().apply { moveTo(24f, 0f); lineTo(46f, -16f); lineTo(46f, 16f); close() }, Color(0xFFFF8FB3).copy(alpha = a))
            }
            BbSymbol.STAR -> {
                val star = Path()
                for (i in 0 until 10) {
                    val r = if (i % 2 == 0) 44f else 19f
                    val ang = (-90f + i * 36f) * (Math.PI.toFloat() / 180f)
                    val x = kotlin.math.cos(ang) * r
                    val y = kotlin.math.sin(ang) * r
                    if (i == 0) star.moveTo(x, y) else star.lineTo(x, y)
                }
                star.close()
                drawPath(star, Color(0xFFFFD54F).copy(alpha = a))
            }
            BbSymbol.GIFT -> {
                drawRoundRect(Color(0xFFE53935).copy(alpha = a), Offset(-32f, -18f), Size(64f, 50f), CornerRadius(6f))
                drawRoundRect(Color(0xFFFFD54F).copy(alpha = a), Offset(-6f, -18f), Size(12f, 50f), CornerRadius(3f))
                drawRoundRect(Color(0xFFFFD54F).copy(alpha = a), Offset(-32f, -2f), Size(64f, 10f), CornerRadius(3f))
                drawCircle(Color(0xFFFFD54F).copy(alpha = a), 12f, Offset(-14f, -26f))
                drawCircle(Color(0xFFFFD54F).copy(alpha = a), 12f, Offset(14f, -26f))
            }
            BbSymbol.STRAWBERRY -> {
                drawPath(Path().apply { moveTo(0f, 40f); quadraticTo(-34f, 6f, -26f, -14f); quadraticTo(0f, -28f, 26f, -14f); quadraticTo(34f, 6f, 0f, 40f); close() }, Color(0xFFE53935).copy(alpha = a))
                for ((dx, dy) in listOf(-10f to -2f, 8f to 0f, 0f to 14f, -4f to -14f)) drawCircle(Color(0xFFFFEB3B).copy(alpha = a), 3f, Offset(dx, dy))
                drawPath(Path().apply { moveTo(-20f, -22f); lineTo(0f, -34f); lineTo(20f, -22f); lineTo(0f, -12f); close() }, Color(0xFF43A047).copy(alpha = a))
            }
            BbSymbol.BALLOON -> {
                drawOval(Color(0xFFFF5B8F).copy(alpha = a), Offset(-26f, -40f), Size(52f, 62f))
                drawOval(Color.White.copy(alpha = 0.45f * a), Offset(-16f, -32f), Size(14f, 18f))
                drawPath(Path().apply { moveTo(-6f, 22f); lineTo(6f, 22f); lineTo(0f, 34f); close() }, Color(0xFFFF5B8F).copy(alpha = a))
                drawArc(Color(0xFF7A5540).copy(alpha = 0.8f * a), 100f, 160f, false, Offset(-10f, 30f), Size(20f, 24f), style = Stroke(3f, cap = StrokeCap.Round))
            }
            BbSymbol.APPLE -> {
                drawCircle(Color(0xFFE53935).copy(alpha = a), 30f, Offset(-6f, 4f))
                drawCircle(Color(0xFFE53935).copy(alpha = a), 30f, Offset(20f, 6f))
                drawLine(Color(0xFF6D4C41).copy(alpha = a), Offset(6f, -20f), Offset(6f, -36f), 6f, StrokeCap.Round)
                drawOval(Color(0xFF43A047).copy(alpha = a), Offset(10f, -44f), Size(26f, 14f))
                drawCircle(Color.White.copy(alpha = 0.4f * a), 8f, Offset(-14f, -8f))
            }
            BbSymbol.RAINBOW -> {
                for ((i, col) in listOf(0xFFFF5252, 0xFFFFB300, 0xFF43A047, 0xFF1E88E5).withIndex()) {
                    val r = 40f - i * 8f
                    drawArc(Color(col).copy(alpha = a), 180f, 180f, false, Offset(-r, -r + 20f), Size(r * 2, r * 2), style = Stroke(8f, cap = StrokeCap.Round))
                }
            }
        }
    }
}

// ───────────────────────── карточка детали ─────────────────────────

/** Рамка детали: название сверху слева, звёздочка сверху справа, мягкое мигание рамки при подсказке. */
@Composable
internal fun BbCard(
    title: String,
    done: Boolean,
    hint: Boolean,
    tint: Color,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val shape = RoundedCornerShape(22.dp)
    val pulse = if (hint) {
        val t = rememberInfiniteTransition(label = "bbHint")
        val v by t.animateFloat(
            initialValue = 0f, targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(700, easing = LinearEasing), RepeatMode.Reverse),
            label = "bbHintPulse"
        )
        v
    } else 0f
    Box(
        modifier = modifier
            .clip(shape)
            .background(tint)
            .border(
                BorderStroke(if (hint) (3f + 2f * pulse).dp else 3.dp, if (hint) ColorYellow else ColorInk),
                shape
            )
    ) {
        Box(Modifier.fillMaxSize().padding(top = 30.dp), content = content)
        Text(
            text = title,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = ColorInk,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(8.dp)
                .background(Color.White.copy(alpha = 0.85f), RoundedCornerShape(10.dp))
                .padding(horizontal = 8.dp, vertical = 2.dp)
        )
        ToyIconStar(
            color = if (done) Color(0xFFF2B64A) else Color(0xFFBDB8CC),
            modifier = Modifier.align(Alignment.TopEnd).padding(8.dp).size(20.dp)
        )
    }
}
