package com.example.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.foundation.gestures.detectTapGestures
import com.example.R
import com.example.shared.SoundManager
import com.example.shared.withFrameNanosEco
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

/**
 * Заставка при запуске — маленькая интерактивная сцена из 3D-ассетов: логотип падает и отскакивает,
 * герои (мишка, пельмешки, пришелец) по очереди запрыгивают на поляну. Любого героя и сам логотип
 * можно тронуть: он подпрыгнет, сыграет ноту и рассыплет звёзды; по небу — конфетти.
 * Выход — большая кнопка «играть» (значок, без слов) или сама заставка гаснет после паузы без касаний.
 * Показывается один раз за запуск.
 */
internal const val INTRO_ENTER_LOGO = 0.35f // с этой секунды логотип падает сверху
internal const val INTRO_BUTTON_AT = 2.5f // с этой секунды появляется кнопка «играть»
internal const val INTRO_IDLE_END = 10f // без касаний столько секунд после появления кнопки — заставка сама гаснет
internal const val INTRO_FADE = 0.5f

private val ENTER_AT = floatArrayOf(1.0f, 1.35f, 1.7f, 2.05f) // мишка, пельмень, золотой пельмень, пришелец
private val ACTOR_X = floatArrayOf(0.11f, 0.30f, 0.70f, 0.89f)
private val ACTOR_H = floatArrayOf(1.0f, 0.78f, 0.78f, 1.0f) // относительная высота
private val ACTOR_NOTE = listOf("rb_red", "rb_yellow", "rb_blue", "rb_purple")

private val CONFETTI = listOf(
    Color(0xFFFF4D5E), Color(0xFFFF9F1C), Color(0xFFFFD23F), Color(0xFF5BD75B), Color(0xFF3FA9F5), Color(0xFFFF5FA2)
)
private val GOLD = Color(0xFFFFD86B)
private val GOLD_LIGHT = Color(0xFFFFF3C4)
private val SKY_TOP = Color(0xFF6DB8EF)
private val SKY_BOTTOM = Color(0xFFD8EEFB)
private val BTN_FILL = Color(0xFFFFB531)
private val BTN_EDGE = Color(0xFFC97A12)

internal fun introFade(sinceEnd: Float): Float = (1f - sinceEnd / INTRO_FADE).coerceIn(0f, 1f)

private fun clamp01(v: Float) = if (v < 0f) 0f else if (v > 1f) 1f else v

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

/** Кольцевой буфер частиц: конфетти (kind 0) и звёздочки (kind 1). */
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
        listOf(Cloud(0.1f, 0.16f, 1.0f, 0.010f), Cloud(0.55f, 0.30f, 0.7f, 0.016f), Cloud(0.85f, 0.10f, 0.8f, 0.012f), Cloud(0.35f, 0.50f, 0.6f, 0.02f))
    }
    val jump = remember { FloatArray(4) { -1f } } // секунды с начала прыжка, <0 — стоит
    val entered = remember { BooleanArray(4) }

    var t by remember { mutableFloatStateOf(0f) }
    var viewSize by remember { mutableStateOf(IntSize.Zero) }
    var logoWobble by remember { mutableFloatStateOf(-1f) }
    var idle by remember { mutableFloatStateOf(0f) } // секунд без касаний после появления кнопки
    var endAt by remember { mutableFloatStateOf(-1f) } // t, когда начали гаснуть
    var finished by remember { mutableStateOf(false) }
    var logoLanded by remember { mutableStateOf(false) }
    var logoStarted by remember { mutableStateOf(false) }

    // Музыка заставки: колыбельная петлёй без пауз, пока заставка на экране
    DisposableEffect(Unit) {
        soundManager.preloadRaw(
            listOf("intro_logo_in", "intro_chime", "intro_land", "intro_hero1", "intro_hero2", "intro_hero3", "intro_hero4", "intro_play", "intro_spark")
        )
        val music = soundManager.startLoop("intro_music")
        onDispose { music?.let { soundManager.stopLoop(it, 400) } }
    }

    LaunchedEffect(Unit) {
        var last = 0L
        while (true) {
            withFrameNanosEco { now ->
                val dt = if (last == 0L) 0.016f else ((now - last) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
                last = now
                t += dt
                val u = min(viewSize.width, viewSize.height).coerceAtLeast(1) / 760f
                sparks.update(dt, u)
                for (i in 0 until 4) {
                    if (jump[i] >= 0f) { jump[i] += dt; if (jump[i] > 0.7f) jump[i] = -1f }
                    if (!entered[i] && t >= ENTER_AT[i]) {
                        entered[i] = true
                        soundManager.playFxRaw("intro_hero${i + 1}", 0.75f)
                    }
                }
                if (!logoStarted && t >= INTRO_ENTER_LOGO) {
                    logoStarted = true
                    soundManager.playFxRaw("intro_logo_in", 0.7f)
                }
                if (logoWobble >= 0f) { logoWobble += dt; if (logoWobble > 1.2f) logoWobble = -1f }
                if (!logoLanded && t >= INTRO_ENTER_LOGO + 0.36f) {
                    logoLanded = true
                    soundManager.playFxRaw("intro_land", 0.8f)
                    soundManager.playFxRaw("intro_chime", 0.7f)
                    sparks.burst(viewSize.width / 2f, viewSize.height * 0.25f, 18, u, true)
                }
                if (t >= INTRO_BUTTON_AT && endAt < 0f) {
                    idle += dt
                    if (idle >= INTRO_IDLE_END) endAt = t
                }
                if (endAt >= 0f && t - endAt >= INTRO_FADE && !finished) {
                    finished = true
                    onFinished()
                }
            }
        }
    }

    val fade = if (endAt >= 0f) introFade(t - endAt) else 1f
    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = fade }
            .onSizeChanged { viewSize = it }
            .pointerInput(Unit) {
                detectTapGestures { p ->
                    if (endAt >= 0f) return@detectTapGestures
                    val w = viewSize.width.toFloat(); val h = viewSize.height.toFloat()
                    val u = min(w, h) / 760f
                    val g = introGeom(w, h, actors, logo, grass)
                    idle = 0f
                    // кнопка «играть»
                    if (t >= INTRO_BUTTON_AT && hypot(p.x - g.btnC.x, p.y - g.btnC.y) <= g.btnR * 1.35f) {
                        soundManager.playFxRaw("intro_play", 0.75f)
                        sparks.burst(g.btnC.x, g.btnC.y, 40, u, true)
                        endAt = t
                        return@detectTapGestures
                    }
                    // герои
                    for (i in 3 downTo 0) {
                        if (!entered[i] || t < ENTER_AT[i] + 0.7f) continue
                        val box = g.actorBox(i)
                        if (p.x in box.first.x..box.second.x && p.y in box.first.y..box.second.y) {
                            jump[i] = 0f
                            soundManager.play(ACTOR_NOTE[i], 0.7f)
                            sparks.burst(g.feet[i].x, g.feet[i].y - g.actorH[i] * 0.5f, 14, u, true)
                            return@detectTapGestures
                        }
                    }
                    // логотип
                    if (p.x in g.logoLeft..(g.logoLeft + g.logoW) && p.y in g.logoTop..(g.logoTop + g.logoH) && t > INTRO_ENTER_LOGO + 1.2f) {
                        logoWobble = 0f
                        soundManager.play("pop", 0.7f)
                        sparks.burst(p.x, p.y, 16, u, true)
                        return@detectTapGestures
                    }
                    // небо
                    soundManager.playFxRaw("intro_spark", 0.7f)
                    sparks.burst(p.x, p.y, 28, u, false)
                }
            }
    ) {
        Canvas(Modifier.fillMaxSize()) {
            drawScene(t, logo, grass, island, actors, sparks, star, clouds, jump, logoWobble)
        }
    }
}

/** Раскладка сцены: считается одинаково и для рисования, и для попаданий пальцем. */
private class IntroGeom(
    val w: Float, val h: Float,
    val logoW: Float, val logoH: Float, val logoLeft: Float, val logoTop: Float,
    val grassH: Float, val groundY: Float,
    val feet: Array<Offset>, val actorW: FloatArray, val actorH: FloatArray,
    val btnC: Offset, val btnR: Float
) {
    fun actorBox(i: Int): Pair<Offset, Offset> =
        Pair(Offset(feet[i].x - actorW[i] / 2f, feet[i].y - actorH[i]), Offset(feet[i].x + actorW[i] / 2f, feet[i].y))
}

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
    val btnR = (min(w, h) * 0.085f).coerceAtLeast(34f)
    val between = (logoTop + logoH + groundY - base) / 2f
    return IntroGeom(w, h, logoW, logoH, (w - logoW) / 2f, logoTop, grassH, groundY, feet, actorW, actorH, Offset(w / 2f, between.coerceAtLeast(logoTop + logoH + btnR)), btnR)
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

private fun DrawScope.sprite(img: ImageBitmap, cx: Float, bottom: Float, wPx: Float, hPx: Float, sx: Float, sy: Float, rotDeg: Float, alpha: Float = 1f) {
    withTransform({
        translate(cx, bottom)
        rotate(rotDeg, pivot = Offset.Zero)
        scale(sx, sy, pivot = Offset.Zero)
    }) {
        drawImage(
            image = img,
            srcOffset = IntOffset.Zero,
            srcSize = IntSize(img.width, img.height),
            dstOffset = IntOffset((-wPx / 2f).roundToInt(), (-hPx).roundToInt()),
            dstSize = IntSize(wPx.roundToInt(), hPx.roundToInt()),
            alpha = alpha,
            filterQuality = FilterQuality.High
        )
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

    // небо
    drawRect(Brush.verticalGradient(listOf(SKY_TOP, SKY_BOTTOM), startY = 0f, endY = h))

    // мягкое солнце за логотипом
    val sunC = Offset(w * 0.5f, h * 0.22f)
    drawCircle(
        Brush.radialGradient(listOf(GOLD_LIGHT.copy(alpha = 0.75f), Color.Transparent), center = sunC, radius = min(w, h) * 0.55f),
        radius = min(w, h) * 0.55f, center = sunC
    )

    // облака плывут
    for (c in clouds) {
        val cx = ((c.x + t * c.v) % 1.3f - 0.15f) * w
        val cy = c.y * h
        val r = 46f * u * c.s
        for ((dx, dy, k) in listOf(Triple(-1.1f, 0.2f, 0.75f), Triple(0f, 0f, 1f), Triple(1.1f, 0.2f, 0.8f), Triple(0.3f, 0.45f, 0.9f))) {
            drawCircle(Color.White.copy(alpha = 0.88f), r * k, Offset(cx + dx * r, cy + dy * r))
        }
    }

    // остров с воздушными шарами — задний план по центру
    val isH = h * 0.30f
    val isW = isH * island.width / island.height
    sprite(island, w / 2f, g.groundY + g.grassH * 0.10f + sin(t * 1.1f) * 5f * u, isW, isH, 1f, 1f, 0f)

    // поляна
    val gx = 0f
    drawImage(
        image = grass,
        srcOffset = IntOffset.Zero, srcSize = IntSize(grass.width, grass.height),
        dstOffset = IntOffset(gx.roundToInt(), (h - g.grassH).roundToInt()),
        dstSize = IntSize(w.roundToInt(), g.grassH.roundToInt()),
        filterQuality = FilterQuality.High
    )

    // герои
    for (i in 0 until 4) {
        val tt = t - ENTER_AT[i]
        if (tt < 0f) continue
        val dropH = h * 0.8f
        val q = clamp01(tt / 0.8f)
        val fallY = -(1f - easeOutBounce(q)) * dropH
        // приседание в момент приземления и дыхание в покое
        var sx = 1f
        var sy = 1f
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
        // тень: сжимается, когда герой в воздухе
        val air = clamp01(-yOff / (g.actorH[i] * 0.9f))
        drawOval(
            Color(0xFF3F6B2A).copy(alpha = 0.28f * (1f - air * 0.6f) * clamp01(q * 2f)),
            topLeft = Offset(fx - g.actorW[i] * 0.38f * (1f - air * 0.3f), g.feet[i].y - g.actorH[i] * 0.05f),
            size = Size(g.actorW[i] * 0.76f * (1f - air * 0.3f), g.actorH[i] * 0.10f)
        )
        val sway = if (q >= 1f) sin(t * 2f + i) * 1.8f else 0f
        sprite(actors[i], fx, g.feet[i].y + yOff, g.actorW[i], g.actorH[i], sx, sy, sway)
    }

    // логотип: падает сверху с отскоком, потом чуть покачивается; касание — «вихляние»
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
            drawImage(
                image = logo,
                srcOffset = IntOffset.Zero, srcSize = IntSize(logo.width, logo.height),
                dstOffset = IntOffset(g.logoLeft.roundToInt(), g.logoTop.roundToInt()),
                dstSize = IntSize(g.logoW.roundToInt(), g.logoH.roundToInt()),
                filterQuality = FilterQuality.High
            )
        }
        // мерцающие искры вокруг логотипа
        if (lq >= 1f) {
            for (k in 0 until 7) {
                val a = 0.5f + 0.5f * sin(t * 3f + k * 1.9f)
                val sxk = g.logoLeft + g.logoW * (0.08f + 0.84f * ((k * 37 % 100) / 100f))
                val syk = g.logoTop + g.logoH * (0.05f + 0.55f * ((k * 53 % 100) / 100f))
                drawStar(star, Offset(sxk, syk), (3f + 6f * a) * u, t * 1.5f + k, GOLD_LIGHT, 0.85f * a)
            }
        }
    }

    // кнопка «играть»: выпрыгивает и пульсирует
    if (t >= INTRO_BUTTON_AT) {
        val bq = clamp01((t - INTRO_BUTTON_AT) / 0.5f)
        val pop = easeOutBounce(bq)
        val pulse = 1f + 0.06f * sin(t * 4f)
        val r = g.btnR * pop * pulse
        val c = g.btnC
        drawCircle(Color(0xFFC97A12).copy(alpha = 0.25f), r * 1.05f, Offset(c.x, c.y + r * 0.12f))
        drawCircle(BTN_EDGE, r, c)
        drawCircle(Brush.verticalGradient(listOf(Color(0xFFFFD25E), BTN_FILL), startY = c.y - r, endY = c.y + r), r * 0.9f, c)
        val tri = Path().apply {
            moveTo(c.x - r * 0.24f, c.y - r * 0.38f)
            lineTo(c.x + r * 0.44f, c.y)
            lineTo(c.x - r * 0.24f, c.y + r * 0.38f)
            close()
        }
        drawPath(tri, Color.White)
    }

    // частицы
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
                drawRect(
                    CONFETTI[sparks.color[i]].copy(alpha = a),
                    topLeft = Offset(-sparks.size[i] / 2f, -sparks.size[i] * 0.7f),
                    size = Size(sparks.size[i], sparks.size[i] * 1.4f)
                )
            }
        }
    }
}
