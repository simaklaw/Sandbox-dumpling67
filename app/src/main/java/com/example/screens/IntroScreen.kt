package com.example.screens

import android.os.SystemClock
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.example.R
import com.example.shared.SoundManager
import com.example.shared.FrameDt
import com.example.shared.withFrameDtEco
import kotlin.math.*
import kotlin.random.Random

internal const val INTRO_ENTER_LOGO = 0.35f
internal const val INTRO_BUTTON_AT = 1.25f
internal const val INTRO_IDLE_END = 10f
internal const val INTRO_FADE = 0.5f
internal fun introFade(sinceEnd: Float): Float = (1f - sinceEnd / INTRO_FADE).coerceIn(0f, 1f)

private val ENTER_AT = floatArrayOf(1f, 1.35f, 1.7f, 2.05f)
// Время (с от начала падения героя) первого и второго касания земли у easeOutBounce на отрезке 0,8 с.
private const val LAND_HIT1 = 0.8f * (1f / 2.75f)
private const val LAND_HIT2 = 0.8f * (2f / 2.75f)
private val LAND_RATE = floatArrayOf(1.0f, 1.12f, 1.26f, 1.41f)
private val ACTOR_X = floatArrayOf(0.11f, 0.30f, 0.70f, 0.89f)
private val ACTOR_H = floatArrayOf(1f, 0.78f, 0.78f, 1f)
private val CONFETTI = listOf(Color(0xFFFF6678), Color(0xFFFFAA54), Color(0xFFFFD746), Color(0xFF61D599), Color(0xFF519DEB), Color(0xFFFF79B2))
private val GOLD = Color(0xFFFFD86B)
private val GOLD_LIGHT = Color(0xFFFFF3C4)
private val SKY_TOP = Color(0xFF74BEF2)
private val SKY_BOTTOM = Color(0xFFE4F6FF)
private val BTN_FILL = Color(0xFFFFA326)
private val BTN_EDGE = Color(0xFFB96319)
private fun clamp01(v: Float) = v.coerceIn(0f, 1f)

private fun easeOutBounce(x: Float): Float {
    val n1 = 7.5625f
    val d1 = 2.75f
    return when {
        x < 1f / d1 -> n1 * x * x
        x < 2f / d1 -> { val q = x - 1.5f / d1; n1 * q * q + 0.75f }
        x < 2.5f / d1 -> { val q = x - 2.25f / d1; n1 * q * q + 0.9375f }
        else -> { val q = x - 2.625f / d1; n1 * q * q + 0.984375f }
    }
}

private class Sparks {
    private val r = Random(67)
    val n = 160
    val x = FloatArray(n); val y = FloatArray(n); val vx = FloatArray(n); val vy = FloatArray(n)
    val life = FloatArray(n); val max = FloatArray(n); val rot = FloatArray(n); val vr = FloatArray(n)
    val size = FloatArray(n); val kind = IntArray(n); val color = IntArray(n)
    private var head = 0

    fun burst(cx: Float, cy: Float, count: Int, u: Float, stars: Boolean) {
        repeat(count) {
            val i = head; head = (head + 1) % n
            val a = r.nextFloat() * 6.283f
            val s = (120f + r.nextFloat() * 380f) * u
            x[i] = cx; y[i] = cy
            vx[i] = cos(a) * s; vy[i] = sin(a) * s - 180f * u
            max[i] = 1.4f + r.nextFloat() * 1.2f; life[i] = max[i]
            rot[i] = r.nextFloat() * 6.283f; vr[i] = (r.nextFloat() - 0.5f) * 10f
            size[i] = (7f + r.nextFloat() * 8f) * u
            kind[i] = if (stars && it % 2 == 0) 1 else 0
            color[i] = r.nextInt(CONFETTI.size)
        }
    }

    fun update(dt: Float, u: Float) {
        for (i in 0 until n) {
            if (life[i] <= 0f) continue
            life[i] -= dt
            vy[i] += 760f * u * dt
            vx[i] *= (1f - 0.8f * dt)
            x[i] += vx[i] * dt; y[i] += vy[i] * dt
            rot[i] += vr[i] * dt
        }
    }
}

private class Cloud(val x: Float, val y: Float, val s: Float, val v: Float)

@Composable
fun IntroScreen(soundManager: SoundManager, onFinished: () -> Unit) {
    val logo = ImageBitmap.imageResource(R.drawable.game_logo)
    val grass = ImageBitmap.imageResource(R.drawable.sc_grass)
    val island = ImageBitmap.imageResource(R.drawable.sc_island)
    val actors = listOf(
        ImageBitmap.imageResource(R.drawable.sc_teddy),
        ImageBitmap.imageResource(R.drawable.sc_dumpling_pelmen),
        ImageBitmap.imageResource(R.drawable.sc_dumpling_gold),
        ImageBitmap.imageResource(R.drawable.sc_alien_funny)
    )
    val sparks = remember { Sparks() }
    val star = remember { starPath() }
    val clouds = remember {
        listOf(Cloud(0.1f, 0.16f, 1f, 0.010f), Cloud(0.55f, 0.30f, 0.7f, 0.016f), Cloud(0.85f, 0.10f, 0.8f, 0.012f), Cloud(0.35f, 0.50f, 0.6f, 0.02f))
    }
    val jump = remember { FloatArray(4) { -1f } }
    val notes = remember { IntroNotes() }
    val finish by rememberUpdatedState(onFinished)
    var t by remember { mutableFloatStateOf(0f) }
    var logoWobble by remember { mutableFloatStateOf(-1f) }
    var idle by remember { mutableFloatStateOf(0f) }
    var endAt by remember { mutableFloatStateOf(-1f) }
    var viewSize by remember { mutableStateOf(IntSize.Zero) }

    // Заставка со звуком: появление логотипа, «приземление» и звон кнопки.
    LaunchedEffect(Unit) {
        soundManager.preloadRaw(listOf("intro_logo_in", "intro_land", "intro_chime", "intro_fall", "intro_go"))
        var logoSnd = false
        var chime = false
        val frameDt = FrameDt(firstDt = 0.016f, minDt = 0.001f, maxDt = 0.05f)
        var landed = false
        val hit1 = BooleanArray(4)
        val hit2 = BooleanArray(4)
        val fell = BooleanArray(4)
        while (endAt < 0f || t - endAt < INTRO_FADE) {
            withFrameDtEco(frameDt) { dt ->
                t += dt
                if (!logoSnd && t >= INTRO_ENTER_LOGO) { logoSnd = soundManager.playFxRaw("intro_logo_in", 0.8f) }
                if (!chime && t >= INTRO_BUTTON_AT) { chime = soundManager.playFxRaw("intro_chime", 0.7f) }
                val u = min(viewSize.width, viewSize.height).coerceAtLeast(1) / 760f
                sparks.update(dt, u)
                for (i in jump.indices) {
                    if (jump[i] >= 0f) { jump[i] += dt; if (jump[i] > 0.7f) jump[i] = -1f }
                }
                if (logoWobble >= 0f) { logoWobble += dt; if (logoWobble > 1.2f) logoWobble = -1f }
                if (!landed && t >= INTRO_ENTER_LOGO + 0.36f) {
                    landed = true
                    sparks.burst(viewSize.width / 2f, viewSize.height * 0.25f, 12, u, true)
                }
                // «Пиль-пиль-пиль-пиль»: каждый герой при ударе о землю — нота выше предыдущей (в момент
                // касания земли и слабее на втором отскоке). Если звук ещё не загрузился — пробуем на след. кадре.
                for (i in 0 until 4) {
                    val tt = t - ENTER_AT[i]
                    // Тихий «свист» в начале падения; не догружен вовремя — пропускаем, чтобы не опаздывал.
                    if (!fell[i] && tt >= 0f) fell[i] = soundManager.playFxRaw("intro_fall", 0.5f, LAND_RATE[i]) || tt > 0.12f
                    if (!hit1[i] && tt >= LAND_HIT1) hit1[i] = soundManager.playFxRaw("intro_land", 0.85f, LAND_RATE[i]) || tt > LAND_HIT1 + 0.4f
                    if (!hit2[i] && tt >= LAND_HIT2) hit2[i] = soundManager.playFxRaw("intro_land", 0.35f, LAND_RATE[i] * 1.5f) || tt > LAND_HIT2 + 0.3f
                }
                if (t >= INTRO_BUTTON_AT && endAt < 0f) {
                    idle += dt
                    if (idle >= INTRO_IDLE_END) endAt = t
                }
            }
        }
        finish()
    }

    Canvas(Modifier.fillMaxSize()
        .graphicsLayer { alpha = if (endAt >= 0f) introFade(t - endAt) else 1f }
        .onIntroSize { viewSize = it }
        .pointerInput(soundManager) {
            detectTapGestures { p ->
                if (endAt >= 0f || size.width == 0 || size.height == 0) return@detectTapGestures
                val w = size.width.toFloat(); val h = size.height.toFloat()
                val u = min(w, h) / 760f
                val g = introGeom(w, h, actors, logo, grass)
                idle = 0f
                if (t >= INTRO_BUTTON_AT && (p - g.btnC).getDistance() <= g.btnR * 1.25f) {
                    sparks.burst(g.btnC.x, g.btnC.y, 24, u, true)
                    soundManager.playFxRaw("intro_go", 0.85f)
                    endAt = t
                    return@detectTapGestures
                }
                for (i in 3 downTo 0) {
                    if (t < ENTER_AT[i] + 0.7f) continue
                    val foot = g.feet[i]
                    if (abs(p.x - foot.x) <= g.actorW[i] / 2f && p.y in (foot.y - g.actorH[i])..foot.y) {
                        jump[i] = 0f
                        notes.tap(i, SystemClock.uptimeMillis())?.let { soundManager.play(it, 0.36f) }
                        sparks.burst(foot.x, foot.y - g.actorH[i] * 0.5f, 12, u, true)
                        return@detectTapGestures
                    }
                }
                if (p.x in g.logoLeft..(g.logoLeft + g.logoW) && p.y in g.logoTop..(g.logoTop + g.logoH) && t > INTRO_ENTER_LOGO + 1.2f) {
                    logoWobble = 0f
                    notes.tap(null, SystemClock.uptimeMillis())?.let { soundManager.play(it, 0.28f) }
                    sparks.burst(p.x, p.y, 14, u, true)
                } else sparks.burst(p.x, p.y, 16, u, false)
            }
        }) {
        if (size.minDimension > 0f) drawScene(t, logo, grass, island, actors, sparks, star, clouds, jump, logoWobble)
    }
}

private fun Modifier.onIntroSize(update: (IntSize) -> Unit): Modifier = this.then(
    Modifier.introLayout(update)
)

private fun Modifier.introLayout(update: (IntSize) -> Unit): Modifier = this.then(
    androidx.compose.ui.Modifier.graphicsLayer { update(IntSize(size.width.roundToInt(), size.height.roundToInt())) }
)

private class IntroGeom(
    val w: Float, val logoW: Float, val logoH: Float, val logoLeft: Float, val logoTop: Float,
    val grassH: Float, val groundY: Float,
    val feet: Array<Offset>, val actorW: FloatArray, val actorH: FloatArray,
    val btnC: Offset, val btnR: Float
)

private fun introGeom(w: Float, h: Float, actors: List<ImageBitmap>, logo: ImageBitmap, grass: ImageBitmap): IntroGeom {
    val logoW = min(w * 0.88f, h * 0.46f * logo.width / logo.height)
    val logoH = logoW * logo.height / logo.width
    val logoTop = h * 0.06f
    val grassH = w * grass.height / grass.width
    val groundY = h - grassH * 0.42f
    val base = min(h * 0.22f, w * 0.30f)
    val actorH = FloatArray(4) { base * ACTOR_H[it] }
    val actorW = FloatArray(4) { actorH[it] * actors[it].width / actors[it].height }
    val feet = Array(4) { Offset(w * ACTOR_X[it], groundY) }
    val btnR = (min(w, h) * 0.09f).coerceAtLeast(34f)
    val between = (logoTop + logoH + groundY - base) / 2f
    return IntroGeom(w, logoW, logoH, (w - logoW) / 2f, logoTop, grassH, groundY, feet, actorW, actorH, Offset(w / 2f, between.coerceAtLeast(logoTop + logoH + btnR)), btnR)
}

private fun starPath(): Path = Path().apply {
    for (i in 0 until 10) {
        val rr = if (i % 2 == 1) 0.45f else 1f
        val a = i * PI.toFloat() / 5f - PI.toFloat() / 2f
        if (i == 0) moveTo(cos(a) * rr, sin(a) * rr) else lineTo(cos(a) * rr, sin(a) * rr)
    }
    close()
}

private fun DrawScope.drawStar(star: Path, c: Offset, r: Float, rot: Float, color: Color, a: Float) {
    if (a <= 0f) return
    withTransform({
        translate(c.x, c.y)
        rotate(rot * 180f / PI.toFloat(), pivot = Offset.Zero)
        scale(r, r, pivot = Offset.Zero)
    }) { drawPath(star, color.copy(alpha = a.coerceIn(0f, 1f))) }
}

private fun DrawScope.sprite(img: ImageBitmap, cx: Float, bottom: Float, wPx: Float, hPx: Float, sx: Float, sy: Float, rotDeg: Float) {
    withTransform({
        translate(cx, bottom)
        rotate(rotDeg, pivot = Offset.Zero)
        scale(sx, sy, pivot = Offset.Zero)
    }) {
        drawImage(image = img, srcOffset = IntOffset.Zero, srcSize = IntSize(img.width, img.height),
            dstOffset = IntOffset((-wPx / 2f).roundToInt(), (-hPx).roundToInt()),
            dstSize = IntSize(wPx.roundToInt(), hPx.roundToInt()), filterQuality = FilterQuality.High)
    }
}

private fun DrawScope.drawScene(
    t: Float, logo: ImageBitmap, grass: ImageBitmap, island: ImageBitmap, actors: List<ImageBitmap>,
    sparks: Sparks, star: Path, clouds: List<Cloud>, jump: FloatArray, logoWobble: Float
) {
    val w = size.width
    val h = size.height
    val u = min(w, h) / 760f
    val g = introGeom(w, h, actors, logo, grass)
    drawRect(Brush.verticalGradient(listOf(SKY_TOP, SKY_BOTTOM), startY = 0f, endY = h))
    val sunC = Offset(w * 0.5f, h * 0.22f)
    drawCircle(Brush.radialGradient(listOf(GOLD_LIGHT.copy(alpha = 0.75f), Color.Transparent), center = sunC, radius = min(w, h) * 0.55f), radius = min(w, h) * 0.55f, center = sunC)
    for (c in clouds) {
        val cx = ((c.x + t * c.v) % 1.3f - 0.15f) * w
        val cy = c.y * h
        val r = 46f * u * c.s
        val white = Color.White.copy(alpha = 0.88f)
        drawCircle(white, r * 0.75f, Offset(cx - 1.1f*r, cy + 0.2f*r))
        drawCircle(white, r, Offset(cx, cy))
        drawCircle(white, r * 0.8f, Offset(cx + 1.1f*r, cy + 0.2f*r))
        drawCircle(white, r * 0.9f, Offset(cx + 0.3f*r, cy + 0.45f*r))
    }
    val isH = h * 0.30f
    val isW = isH * island.width / island.height
    sprite(island, w / 2f, g.groundY + g.grassH * 0.10f + sin(t * 1.1f) * 5f * u, isW, isH, 1f, 1f, 0f)
    drawImage(image = grass, srcOffset = IntOffset.Zero, srcSize = IntSize(grass.width, grass.height),
        dstOffset = IntOffset(0, (h - g.grassH).roundToInt()), dstSize = IntSize(w.roundToInt(), g.grassH.roundToInt()), filterQuality = FilterQuality.High)

    for (i in 0 until 4) {
        val tt = t - ENTER_AT[i]
        if (tt < 0f) continue
        val q = clamp01(tt / 0.8f)
        val fallY = -(1f - easeOutBounce(q)) * h * 0.8f
        var sx: Float
        var sy: Float
        var yOff = fallY
        if (q < 1f) {
            val squash = clamp01(1f - abs(fallY) / (h * 0.06f))
            sy = 1f - 0.18f * squash; sx = 1f + 0.12f * squash
        } else {
            val br = sin(t * 2.6f + i * 1.7f) * 0.025f
            sy = 1f + br; sx = 1f - br * 0.6f
        }
        val j = jump[i]
        if (j >= 0f) {
            val p = j / 0.7f
            yOff -= 4f * p * (1f - p) * g.actorH[i] * 0.9f
            if (p < 0.45f) { sy *= 1.14f; sx *= 0.9f } else if (p > 0.88f) { sy *= 0.84f; sx *= 1.1f }
        }
        val fx = g.feet[i].x
        val air = clamp01(-yOff / (g.actorH[i] * 0.9f))
        drawOval(Color(0xFF3F6B2A).copy(alpha = 0.28f * (1f - air * 0.6f) * clamp01(q * 2f)),
            topLeft = Offset(fx - g.actorW[i] * 0.38f * (1f - air * 0.3f), g.feet[i].y - g.actorH[i] * 0.05f),
            size = Size(g.actorW[i] * 0.76f * (1f - air * 0.3f), g.actorH[i] * 0.10f))
        val sway = if (q >= 1f) sin(t * 2f + i) * 1.8f else 0f
        sprite(actors[i], fx, g.feet[i].y + yOff, g.actorW[i], g.actorH[i], sx, sy, sway)
    }
    val lq = clamp01((t - INTRO_ENTER_LOGO) / 0.9f)
    if (t >= INTRO_ENTER_LOGO) {
        val drop = -(1f - easeOutBounce(lq)) * (g.logoTop + g.logoH + 20f)
        val settle = if (lq >= 1f) sin(t * 1.5f) * 4f * u else 0f
        val wob = if (logoWobble >= 0f) sin(logoWobble * 22f) * 7f * (1f - logoWobble / 1.2f) else 0f
        val landSquash = if (lq < 1f) clamp01(1f - abs(drop) / (h * 0.05f)) else 0f
        val bottom = g.logoTop + g.logoH
        withTransform({
            translate(0f, drop + settle)
            rotate(wob, pivot = Offset(g.w / 2f, bottom))
            scale(1f + 0.05f * landSquash, 1f - 0.07f * landSquash, pivot = Offset(g.w / 2f, bottom))
        }) {
            drawImage(image = logo, srcOffset = IntOffset.Zero, srcSize = IntSize(logo.width, logo.height),
                dstOffset = IntOffset(g.logoLeft.roundToInt(), g.logoTop.roundToInt()), dstSize = IntSize(g.logoW.roundToInt(), g.logoH.roundToInt()), filterQuality = FilterQuality.High)
        }
        if (lq >= 1f) for (k in 0 until 7) {
            val a = 0.5f + 0.5f * sin(t * 3f + k * 1.9f)
            val sxk = g.logoLeft + g.logoW * (0.08f + 0.84f * ((k * 37 % 100) / 100f))
            val syk = g.logoTop + g.logoH * (0.05f + 0.55f * ((k * 53 % 100) / 100f))
            drawStar(star, Offset(sxk, syk), (3f + 6f * a) * u, t * 1.5f + k, GOLD_LIGHT, 0.85f * a)
        }
    }
    if (t >= INTRO_BUTTON_AT) {
        val q = clamp01((t - INTRO_BUTTON_AT) / 0.4f)
        val r = g.btnR * (0.85f + 0.15f * easeOutBounce(q)) * (1f + 0.035f * sin(t * 4f))
        val c = g.btnC
        drawCircle(Color(0x35365B85), r * 1.12f, c + Offset(0f, r * 0.11f))
        drawCircle(Color.White, r * 1.1f, c)
        drawCircle(BTN_EDGE, r, c)
        val face = c - Offset(0f, r * 0.055f)
        drawCircle(Brush.verticalGradient(listOf(Color(0xFFFFDA69), BTN_FILL), c.y - r, c.y + r), r * 0.94f, face)
        drawArc(Color.White.copy(alpha = 0.55f), 211f, 57f, false, topLeft = face - Offset(r * 0.8f, r * 0.8f), size = Size(r * 1.6f, r * 1.6f), style = androidx.compose.ui.graphics.drawscope.Stroke(width = r * 0.065f, cap = StrokeCap.Round))
        val tri = Path().apply {
            moveTo(face.x - r * 0.24f, face.y - r * 0.38f)
            lineTo(face.x + r * 0.44f, face.y)
            lineTo(face.x - r * 0.24f, face.y + r * 0.38f)
            close()
        }
        drawPath(tri, BTN_EDGE, style = androidx.compose.ui.graphics.drawscope.Stroke(width = r * 0.06f, join = StrokeJoin.Round))
        drawPath(tri, Color.White)
    }
    for (i in 0 until sparks.n) {
        if (sparks.life[i] <= 0f) continue
        val a = clamp01(sparks.life[i] / (sparks.max[i] * 0.5f))
        val c = Offset(sparks.x[i], sparks.y[i])
        if (sparks.kind[i] == 1) {
            drawStar(star, c, sparks.size[i] * 1.3f, sparks.rot[i], if (i % 2 == 0) GOLD else GOLD_LIGHT, a)
        } else {
            withTransform({
                translate(c.x, c.y)
                rotate(sparks.rot[i] * 180f / PI.toFloat(), pivot = Offset.Zero)
            }) {
                drawRect(CONFETTI[sparks.color[i]].copy(alpha = a), topLeft = Offset(-sparks.size[i] / 2f, -sparks.size[i] * 0.7f), size = Size(sparks.size[i], sparks.size[i] * 1.4f))
            }
        }
    }
}
