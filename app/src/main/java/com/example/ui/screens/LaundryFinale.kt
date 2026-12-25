package com.example.ui.screens

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.sp
import com.example.shared.i18n.Text
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/*
 * Финал «Стиралки»: чистое бельё висит на верёвке → по одной вещи слетает в корзину → корзину завязывают бантом,
 * и трое друзей пляшут под пузыри и конфетти. Без проигрыша; тапы пускают пузыри. Кадр целиком зависит от
 * времени t (секунды), поэтому сцену можно снять в тесте в любой момент.
 */

private const val HANG_FROM = 0.4f
private const val HANG_STEP = 0.25f
private const val FLY_FROM = 2.6f
private const val FLY_STEP = 0.36f
private const val FLY_DUR = 0.7f
internal const val PARTY_AT = 5.6f
private const val BUTTON_AT = 8.0f
private const val AUTO_END = 24f

private class Tap(val x: Float, val y: Float, val t0: Float)

private fun ease(t: Float): Float { val k = t.coerceIn(0f, 1f); return k * k * (3f - 2f * k) }

/** «Выпрыгивание» с перелётом: 0 → 1.15 → 1. */
private fun popIn(t: Float): Float {
    val k = t.coerceIn(0f, 1f)
    return if (k <= 0f) 0f else 1f + 2.4f * (k - 1f) * (k - 1f) * (k - 1f) + 1.4f * (k - 1f) * (k - 1f)
}

/** Псевдослучайное 0..1 по номеру: частицы не хранят состояния. */
private fun rnd(i: Int, salt: Int): Float {
    val v = sin(i * 127.1f + salt * 311.7f) * 43758.547f
    return v - kotlin.math.floor(v)
}

@Composable
fun LaundryFinale(
    kinds: List<Int>,
    washed: Int,
    onSound: (String, Float) -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
    fixedTime: Float? = null
) {
    val res = LocalContext.current.resources
    val imgs = remember { LwImgs(res) }
    val taps = remember { mutableStateListOf<Tap>() }
    var t by remember { mutableFloatStateOf(fixedTime ?: 0f) }
    val sound by rememberUpdatedState(onSound)
    val done by rememberUpdatedState(onDone)

    if (fixedTime == null) {
        LaunchedEffect(Unit) {
            var start = 0L
            var flown = 0
            var party = false
            while (t < AUTO_END) {
                androidx.compose.runtime.withFrameNanos { now ->
                    if (start == 0L) start = now
                    t = (now - start) / 1_000_000_000f
                }
                // нота за каждую вещь, долетевшую до корзины: гамма вверх
                while (flown < kinds.size && t >= FLY_FROM + flown * FLY_STEP + FLY_DUR) {
                    sound("xyl_${flown % 8 + 1}", 0.75f)
                    flown++
                }
                if (!party && t >= PARTY_AT) {
                    party = true
                    sound("fanfare_short", 0.85f)
                }
            }
            done()
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer { alpha = if (fixedTime != null) 1f else ease(t / 0.5f) }
            .testTag("laundry_finale")
            .pointerInput(Unit) {
                detectTapGestures { p ->
                    val w = size.width.toFloat()
                    val h = size.height.toFloat()
                    if (t >= BUTTON_AT && hypot(p.x - w * 0.5f, p.y - h * 0.9f) < w * 0.13f) {
                        done()
                    } else {
                        taps.add(Tap(p.x, p.y, t))
                        if (taps.size > 12) taps.removeAt(0)
                        sound("bw_pop_${taps.size % 6 + 1}", 0.8f)
                    }
                }
            }
    ) {
        Canvas(Modifier.fillMaxSize()) {
            drawSky(t)
            val w = size.width
            val h = size.height
            val n = max(1, kinds.size)
            val basket = Offset(w * 0.5f, h * 0.535f)
            fun ropeY(x: Float) = h * 0.235f + sin((x / w) * PI.toFloat()) * h * 0.03f
            fun hangX(i: Int) = w * (0.07f + 0.86f * (i + 0.5f) / n)

            // стойки и верёвка
            for (px in floatArrayOf(w * 0.03f, w * 0.97f)) {
                drawLine(Color(0xFF8D5A3B), Offset(px, ropeY(px) - h * 0.012f), Offset(px, h * 0.62f), w * 0.022f, StrokeCap.Round)
                drawCircle(Color(0xFFFFD54F), w * 0.022f, Offset(px, ropeY(px) - h * 0.02f))
            }
            val rope = Path().apply {
                moveTo(w * 0.03f, ropeY(w * 0.03f))
                for (k in 1..20) { val x = w * (0.03f + 0.94f * k / 20f); lineTo(x, ropeY(x)) }
            }
            drawPath(rope, Color(0xFF6D4C41), style = Stroke(w * 0.008f, cap = StrokeCap.Round))

            drawBasketBack(basket, w * 0.54f, t, kinds.size)

            // бельё: висит, потом по дуге падает в корзину
            val itemSz = min(w * 0.19f, w * 0.9f / n)
            kinds.forEachIndexed { i, kind ->
                val appear = popIn((t - HANG_FROM - i * HANG_STEP) / 0.4f)
                if (appear <= 0f) return@forEachIndexed
                val fly = ((t - FLY_FROM - i * FLY_STEP) / FLY_DUR).coerceIn(0f, 1f)
                val from = Offset(hangX(i), ropeY(hangX(i)) + itemSz * 0.5f)
                // в корзине вещи лежат веером в два ряда и видны все
                val to = Offset(basket.x + ((i + 0.5f) / n - 0.5f) * w * 0.4f, basket.y - w * 0.04f - (i % 2) * w * 0.05f)
                val k = ease(fly)
                val pos = Offset(
                    from.x + (to.x - from.x) * k,
                    from.y + (to.y - from.y) * k - sin(fly * PI.toFloat()) * h * 0.09f
                )
                val sway = if (fly <= 0f) sin(t * 3f + i) * 7f else fly * 360f * (if (i % 2 == 0) 1f else -1f) + (rnd(i, 5) - 0.5f) * 30f * fly
                val sz = itemSz * appear * (1f - 0.12f * k)
                spr(imgs.cleanOf(kind), pos, sz, sway)
                if (fly <= 0f) {
                    drawRoundRect(Color(0xFFE57373), Offset(from.x - w * 0.012f, ropeY(from.x) - w * 0.02f), Size(w * 0.024f, w * 0.045f), CornerRadius(w * 0.006f))
                    if (appear < 1.12f) sparkle(Offset(from.x + itemSz * 0.35f, from.y - itemSz * 0.3f), w * 0.022f, t * 5f)
                }
            }

            drawBasketFront(basket, w * 0.54f, t, kinds.size)
            val bow = popIn((t - PARTY_AT) / 0.5f)
            if (bow > 0f) drawBow(Offset(basket.x, basket.y + w * 0.09f), w * 0.085f * bow)

            // друзья
            val party = t - PARTY_AT
            if (party > 0f) {
                val base = h * 0.815f
                val rise = 1f - popIn(party / 0.7f)
                val beat = party * 6.5f
                // мини-Зелик слева
                friend(imgs.zelik, Offset(w * 0.18f, base), w * 0.37f, w * 0.37f, IntSize(imgs.zelik.width / 3, imgs.zelik.width / 3), beat + 1.1f, rise * h * 0.4f)
                // «кузнечик» справа
                val fh = w * 0.34f
                friend(imgs.funny, Offset(w * 0.82f, base), fh * imgs.funny.width / imgs.funny.height, fh, IntSize(imgs.funny.width, imgs.funny.height), beat + 2.4f, rise * h * 0.4f)
                // пельмешек в центре
                val dw = w * 0.42f
                friend(imgs.dumpling, Offset(w * 0.5f, base + h * 0.012f), dw, dw * imgs.dumpling.height / imgs.dumpling.width, IntSize(imgs.dumpling.width, imgs.dumpling.height), beat, rise * h * 0.4f)

                rosette(Offset(w * 0.5f, h * 0.385f), w * 0.085f * popIn((party - 0.6f) / 0.5f), washed, t)
                drawConfetti(party)
            }
            drawBubbles(t)
            for (tap in taps) burst(tap, t - tap.t0)

            val btn = popIn((t - BUTTON_AT) / 0.5f)
            if (btn > 0f) drawReplay(Offset(w * 0.5f, h * 0.9f), w * 0.1f * btn * (1f + 0.04f * sin(t * 5f)))
        }

        if (t >= PARTY_AT) {
            Text(
                "Всё чистое!",
                fontSize = 34.sp, fontWeight = FontWeight.Black, color = Color.White, textAlign = TextAlign.Center,
                style = androidx.compose.ui.text.TextStyle(shadow = androidx.compose.ui.graphics.Shadow(Color(0xFF1565C0), Offset(0f, 6f), 8f)),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .offset(y = maxHeight * 0.09f)
                    .graphicsLayer { val s = popIn((t - PARTY_AT) / 0.6f); scaleX = s; scaleY = s }
            )
        }
    }
}

private fun DrawScope.spr(img: ImageBitmap, c: Offset, maxDim: Float, rot: Float) {
    val k = maxDim / max(img.width, img.height)
    val dw = max(1, (img.width * k).toInt())
    val dh = max(1, (img.height * k).toInt())
    withTransform({ translate(c.x, c.y); rotate(rot, Offset.Zero) }) {
        drawImage(img, dstOffset = IntOffset(-dw / 2, -dh / 2), dstSize = IntSize(dw, dh), filterQuality = FilterQuality.Medium)
    }
}

/** Танцующий друг: стоит ногами на [feet], подпрыгивает и приплющивается в такт. [cell] — кадр из листа (с нуля). */
private fun DrawScope.friend(img: ImageBitmap, feet: Offset, wd: Float, ht: Float, cell: IntSize, beat: Float, drop: Float) {
    val s = abs(sin(beat))
    val hop = s * size.height * 0.035f
    val squash = 1f + (0.5f - s) * 0.14f
    drawOval(Color(0x33000000), Offset(feet.x - wd * 0.3f * (1.2f - s * 0.4f), feet.y - ht * 0.04f + drop), Size(wd * 0.6f * (1.2f - s * 0.4f), ht * 0.08f))
    withTransform({
        translate(feet.x, feet.y - hop + drop)
        rotate(sin(beat * 0.5f) * 8f, Offset.Zero)
        scale(squash, 2f - squash, Offset.Zero)
    }) {
        drawImage(
            img, srcOffset = IntOffset.Zero, srcSize = cell,
            dstOffset = IntOffset((-wd / 2f).toInt(), (-ht * 0.94f).toInt()), dstSize = IntSize(wd.toInt(), ht.toInt()),
            filterQuality = FilterQuality.High
        )
    }
}

private fun DrawScope.drawSky(t: Float) {
    val w = size.width
    val h = size.height
    drawRect(Brush.verticalGradient(listOf(Color(0xFF64C3FF), Color(0xFFBDE8FF), Color(0xFFFFF3D6))))
    val sun = Offset(w * 0.86f, h * 0.075f)
    for (i in 0 until 12) {
        val a = i * PI.toFloat() / 6f + t * 0.25f
        drawLine(Color(0x99FFE082), Offset(sun.x + cos(a) * w * 0.09f, sun.y + sin(a) * w * 0.09f), Offset(sun.x + cos(a) * w * 0.14f, sun.y + sin(a) * w * 0.14f), w * 0.018f, StrokeCap.Round)
    }
    drawCircle(Color(0xFFFFD54F), w * 0.075f, sun)
    for (i in 0 until 3) {
        val x = ((0.2f + i * 0.4f + t * 0.012f) % 1.3f - 0.15f) * w
        val y = h * (0.14f + 0.05f * (i % 2))
        for (d in -1..1) drawCircle(Color.White.copy(alpha = 0.85f), w * (0.045f - abs(d) * 0.012f), Offset(x + d * w * 0.05f, y + abs(d) * w * 0.012f))
    }
    drawOval(Color(0xFF9CD67C), Offset(-w * 0.35f, h * 0.55f), Size(w * 1.1f, h * 0.3f))
    drawOval(Color(0xFF8BCB6B), Offset(w * 0.3f, h * 0.58f), Size(w * 1.1f, h * 0.3f))
    drawRect(Brush.verticalGradient(listOf(Color(0xFF7CC35D), Color(0xFF55A447)), h * 0.66f, h), Offset(0f, h * 0.68f), Size(w, h * 0.32f))
    val petals = listOf(Color(0xFFFFFFFF), Color(0xFFFF8FB1), Color(0xFFFFE066), Color(0xFFC39BFF))
    for (i in 0 until 26) {
        val c = Offset(rnd(i, 1) * w, h * (0.7f + 0.28f * rnd(i, 2)))
        val r = w * (0.008f + 0.008f * rnd(i, 4))
        for (k in 0 until 5) {
            val a = k * 1.2566f + sin(t + i) * 0.15f
            drawCircle(petals[i % 4], r, Offset(c.x + cos(a) * r, c.y + sin(a) * r))
        }
        drawCircle(Color(0xFFFFB300), r * 0.7f, c)
    }
}

private fun DrawScope.basketBounce(n: Int, t: Float): Float {
    var b = 0f
    for (i in 0 until n) {
        val d = t - (FLY_FROM + i * FLY_STEP + FLY_DUR)
        if (d in 0f..0.3f) b = sin(d / 0.3f * PI.toFloat()) * size.width * 0.012f
    }
    return b
}

private fun DrawScope.drawBasketBack(c: Offset, wd: Float, t: Float, n: Int) {
    val y = c.y + basketBounce(n, t)
    drawOval(Color(0xFF9C6433), Offset(c.x - wd / 2f, y - wd * 0.09f), Size(wd, wd * 0.18f))
}

private fun DrawScope.drawBasketFront(c: Offset, wd: Float, t: Float, n: Int) {
    val y = c.y + basketBounce(n, t)
    val body = Path().apply {
        moveTo(c.x - wd / 2f, y)
        quadraticTo(c.x, y + wd * 0.14f, c.x + wd / 2f, y)
        lineTo(c.x + wd * 0.38f, y + wd * 0.3f)
        quadraticTo(c.x, y + wd * 0.39f, c.x - wd * 0.38f, y + wd * 0.3f)
        close()
    }
    drawPath(body, Brush.verticalGradient(listOf(Color(0xFFE3A762), Color(0xFFB9793F)), y, y + wd * 0.34f))
    // плетение
    for (k in -4..4) {
        val x = c.x + k * wd * 0.095f
        drawLine(Color(0x55704214), Offset(x, y + wd * 0.08f), Offset(x * 0.94f + c.x * 0.06f, y + wd * 0.31f), wd * 0.016f, StrokeCap.Round)
    }
    for (row in 1..3) {
        val yy = y + wd * 0.085f * row
        val half = wd * (0.5f - 0.034f * row)
        val line = Path().apply { moveTo(c.x - half, yy); quadraticTo(c.x, yy + wd * 0.11f, c.x + half, yy) }
        drawPath(line, Color(0x66FFE0B2), style = Stroke(wd * 0.018f, cap = StrokeCap.Round))
    }
    val rim = Path().apply { moveTo(c.x - wd / 2f, y); quadraticTo(c.x, y + wd * 0.14f, c.x + wd / 2f, y) }
    drawPath(rim, Color(0xFF8A5528), style = Stroke(wd * 0.055f, cap = StrokeCap.Round))
    drawPath(rim, Color(0xFFD99A57), style = Stroke(wd * 0.03f, cap = StrokeCap.Round))
}

private fun DrawScope.drawBow(c: Offset, r: Float) {
    val pink = Color(0xFFFF5C8A)
    for (s in intArrayOf(-1, 1)) {
        val loop = Path().apply {
            moveTo(c.x, c.y)
            cubicTo(c.x + s * r * 0.6f, c.y - r * 1.1f, c.x + s * r * 1.7f, c.y - r * 0.6f, c.x + s * r * 1.3f, c.y)
            cubicTo(c.x + s * r * 1.7f, c.y + r * 0.6f, c.x + s * r * 0.6f, c.y + r * 0.8f, c.x, c.y)
            close()
        }
        drawLine(Color(0xFFE83E73), c, Offset(c.x + s * r * 0.8f, c.y + r * 1.2f), r * 0.34f, StrokeCap.Round)
        drawPath(loop, pink)
        drawPath(loop, Color(0xFFC92F63), style = Stroke(r * 0.09f))
    }
    drawCircle(Color(0xFFE83E73), r * 0.34f, c)
    drawCircle(Color.White.copy(alpha = 0.55f), r * 0.1f, Offset(c.x - r * 0.1f, c.y - r * 0.1f))
}

/** Медаль-розетка с номером стирки: растёт с каждой игрой, есть к чему возвращаться. */
private fun DrawScope.rosette(c: Offset, r: Float, number: Int, t: Float) {
    if (r <= 1f) return
    for (s in intArrayOf(-1, 1)) drawLine(Color(0xFF3B8EE8), c, Offset(c.x + s * r * 0.7f, c.y + r * 1.5f), r * 0.45f)
    for (i in 0 until 14) {
        val a = i * PI.toFloat() / 7f + t * 0.6f
        drawCircle(Color(0xFFFFB300), r * 0.27f, Offset(c.x + cos(a) * r * 0.88f, c.y + sin(a) * r * 0.88f))
    }
    drawCircle(Color(0xFFFFCA28), r * 0.92f, c)
    drawCircle(Color(0xFFFFF3C4), r * 0.68f, c)
    drawIntoCanvas {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.rgb(230, 126, 0)
            textAlign = Paint.Align.CENTER
            typeface = Typeface.DEFAULT_BOLD
            textSize = r * (if (number < 100) 0.85f else 0.65f)
        }
        it.nativeCanvas.drawText(number.toString(), c.x, c.y + p.textSize * 0.36f, p)
    }
}

private fun DrawScope.drawConfetti(party: Float) {
    val colors = listOf(Color(0xFFFF5C8A), Color(0xFFFFC93C), Color(0xFF4AA8FF), Color(0xFF66BB6A), Color(0xFFB070D8))
    val w = size.width
    val h = size.height
    for (i in 0 until 90) {
        val age = party - rnd(i, 7) * 1.6f
        if (age < 0f) continue
        val y = -h * 0.03f + age * h * (0.13f + 0.12f * rnd(i, 8))
        if (y > h) continue
        val x = rnd(i, 9) * w + sin(age * 3f + i) * w * 0.03f
        withTransform({ translate(x, y); rotate(age * 220f * (rnd(i, 10) - 0.5f), Offset.Zero) }) {
            drawRect(colors[i % colors.size], Offset(-w * 0.011f, -w * 0.006f), Size(w * 0.022f, w * 0.012f))
        }
    }
}

private fun DrawScope.drawBubbles(t: Float) {
    val w = size.width
    val h = size.height
    for (i in 0 until 16) {
        val period = 5f + rnd(i, 11) * 4f
        val k = (t / period + rnd(i, 12)) % 1f
        val r = w * (0.012f + 0.028f * rnd(i, 13))
        val c = Offset(rnd(i, 14) * w + sin(t * 1.4f + i) * w * 0.025f, h * (1.05f - 1.15f * k))
        bubble(c, r, 0.8f)
    }
}

private fun DrawScope.bubble(c: Offset, r: Float, a: Float) {
    drawCircle(Color.White.copy(alpha = 0.16f * a), r, c)
    drawCircle(Color.White.copy(alpha = 0.75f * a), r, c, style = Stroke(r * 0.1f))
    drawCircle(Color.White.copy(alpha = a), r * 0.2f, Offset(c.x - r * 0.38f, c.y - r * 0.38f))
}

private fun DrawScope.burst(tap: Tap, age: Float) {
    if (age < 0f || age > 1f) return
    val w = size.width
    for (i in 0 until 9) {
        val a = i * 0.698f
        val d = w * (0.02f + 0.13f * ease(age))
        bubble(Offset(tap.x + cos(a) * d, tap.y + sin(a) * d - age * w * 0.05f), w * 0.022f * (1f - age * 0.5f), 1f - age)
    }
}

private fun DrawScope.sparkle(c: Offset, r: Float, rot: Float) {
    for (i in 0 until 4) {
        val a = rot + i * PI.toFloat() / 2f
        drawLine(Color(0xFFFFF59D), c, Offset(c.x + cos(a) * r, c.y + sin(a) * r), r * 0.28f, StrokeCap.Round)
    }
}

private fun DrawScope.drawReplay(c: Offset, r: Float) {
    drawCircle(Color(0x33000000), r, Offset(c.x, c.y + r * 0.12f))
    drawCircle(Color(0xFF43A047), r, c)
    drawCircle(Color.White, r * 0.9f, c, style = Stroke(r * 0.1f))
    drawArc(Color.White, -40f, 280f, false, Offset(c.x - r * 0.45f, c.y - r * 0.45f), Size(r * 0.9f, r * 0.9f), style = Stroke(r * 0.16f, cap = StrokeCap.Round))
    val a = -40f * PI.toFloat() / 180f
    val tip = Offset(c.x + cos(a) * r * 0.45f, c.y + sin(a) * r * 0.45f)
    val head = Path().apply {
        moveTo(tip.x + r * 0.24f, tip.y + r * 0.06f)
        lineTo(tip.x - r * 0.2f, tip.y + r * 0.04f)
        lineTo(tip.x + r * 0.08f, tip.y - r * 0.32f)
        close()
    }
    drawPath(head, Color.White)
}
