package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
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
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.audio.SoundEffectPlayer
import com.example.data.GameRepository
import com.example.shared.SoundManager
import com.example.shared.withFrameNanosEco
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

// числа на пузырях: слева и справа вперемешку
private val NUMS = intArrayOf(4, 9, 3, 5, 8, 10, 1, 2, 6, 7)
private val BUBBLE_COLORS = listOf(
    Color(0xFFF8A6B2), Color(0xFFF7CD67), Color(0xFF82D5BB), Color(0xFFB77DEE), Color(0xFF889DF0),
    Color(0xFFE59266), Color(0xFF8AC68A), Color(0xFFF8A6B2), Color(0xFFF7CD67), Color(0xFF82D5BB)
)

private class Bub(var x: Float, var y: Float, var life: Float)

/**
 * «Лодка Пузика»: десять пузырей с числами. Тап по пузырю — лодка плывёт к нему, пузырь лопается нотой
 * (чем больше число, тем выше нота), на нём столько же точек, сколько само число. Тап по лодке — пузырьки из хвоста.
 * Лопнувшие пузыри не возвращаются (на их месте бледное колечко); когда лопнули все десять, Пузик радуется и начинается новый раунд. Без таймеров, очков и ошибок.
 */
private class SubWorld {
    var w = 0f; var h = 0f; var u = 1f
    var t = 0f
    var sx = 0f; var sy = 0f; var ready = false
    var tx = 0f; var ty = 0f; var target = -1
    var dir = 1f
    val popped = BooleanArray(10)
    var round = 0
    var resetIn = -1f
    val bubs = ArrayList<Bub>()
    var joy = 0f
    var sound: (String, Float) -> Unit = { _, _ -> }
    private val rnd = Random(5)

    fun init(width: Float, height: Float, density: Float) {
        w = width; h = height; u = density
        if (!ready) { sx = w * 0.5f; sy = h * 0.82f; tx = sx; ty = sy; ready = true }
    }
    fun bx(i: Int) = if (i < 5) w * 0.13f else w * 0.87f
    fun by(i: Int) = h * (0.16f + 0.16f * (i % 5))
    fun br() = min(w * 0.085f, h * 0.075f)

    fun tap(x: Float, y: Float) {
        for (i in 0 until 10) {
            if (popped[i] || joy > 0f) continue
            if (hypot(bx(i) - x, by(i) - y) < br() * 1.3f) { target = i; tx = bx(i); ty = by(i); return }
        }
        if (hypot(sx - x, sy - y) < br() * 2f) {
            repeat(6) { bubs.add(Bub(sx - dir * br() * 1.6f, sy, 1.4f + rnd.nextFloat())) }
            sound("bead_3", 0.7f)
        } else { target = -1; tx = x; ty = y }   // тап по воде: лодка просто плывёт туда
    }

    fun step(dt: Float) {
        t += dt
        joy = (joy - dt).coerceAtLeast(0f)
        val k = (dt * 2.6f).coerceAtMost(1f)
        if (tx > sx + 2f) dir = 1f else if (tx < sx - 2f) dir = -1f
        sx += (tx - sx) * k; sy += (ty - sy) * k
        if (hypot(tx - sx, ty - sy) > 6f * u && rnd.nextFloat() < 0.4f) bubs.add(Bub(sx - dir * br() * 1.5f, sy + br() * 0.2f, 1.2f))
        if (target >= 0 && hypot(bx(target) - sx, by(target) - sy) < br() * 1.4f) {
            val i = target; target = -1
            popped[i] = true
            sound("num_%02d".format(NUMS[i]), 0.95f)
            repeat(8) { bubs.add(Bub(bx(i) + (rnd.nextFloat() - 0.5f) * br(), by(i) + (rnd.nextFloat() - 0.5f) * br(), 0.8f)) }
            if (popped.all { it }) { joy = 2.6f; resetIn = 2.6f; sound("fanfare_short", 0.8f) }
        }
        if (resetIn >= 0f) {
            resetIn -= dt
            if (resetIn < 0f) { popped.fill(false); round++ }   // новый раунд: все десять снова на месте
        }
        val it = bubs.iterator()
        while (it.hasNext()) { val b = it.next(); b.life -= dt; b.y -= 60f * u * dt; if (b.life <= 0f) it.remove() }
    }
}

@Composable
fun PuzikSubmarineScreen(repository: GameRepository, soundPlayer: SoundEffectPlayer) {
    val context = LocalContext.current
    val soundManager = remember(soundPlayer) { SoundManager.getInstance(context, soundPlayer) }
    val world = remember { SubWorld() }
    val puzik: ImageBitmap = ImageBitmap.imageResource(R.drawable.puzik_poses)
    val measurer = rememberTextMeasurer()
    var tick by remember { mutableIntStateOf(0) }

    LaunchedEffect(Unit) {
        soundManager.preloadRaw((1..10).map { "num_%02d".format(it) } + listOf("bead_3", "fanfare_short"))
        world.sound = { n, v -> soundManager.playFxRaw(n, v) }
    }
    LaunchedEffect(Unit) {
        var last = 0L
        while (true) {
            withFrameNanosEco { now ->
                val dt = if (last == 0L) 0f else ((now - last) / 1_000_000_000f).coerceAtMost(0.05f)
                last = now
                world.step(dt)
                tick++
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF3F9E94))
            .testTag("sub_root")
            .pointerInput(Unit) {
                awaitEachGesture {
                    val d = awaitFirstDown(requireUnconsumed = false)
                    world.tap(d.position.x, d.position.y)
                    d.consume()
                }
            }
    ) {
        Canvas(Modifier.fillMaxSize()) {
            @Suppress("UNUSED_VARIABLE") val redraw = tick
            world.init(size.width, size.height, density)
            drawSubWorld(world, puzik, measurer)
        }
    }
}

private fun st(width: Float, cap: StrokeCap = StrokeCap.Butt) =
    androidx.compose.ui.graphics.drawscope.Stroke(width = width, cap = cap)

private val SEAWEED = intArrayOf(0xFF2F9E6B.toInt(), 0xFF3DB57A.toInt(), 0xFF27875C.toInt())

private fun DrawScope.drawSubWorld(wd: SubWorld, puzik: ImageBitmap, tm: TextMeasurer) {
    val w = size.width; val h = size.height; val u = wd.u
    // вода: от светлой бирюзы к глубокой синеве
    drawRect(Brush.verticalGradient(listOf(Color(0xFFB8EDE4), Color(0xFF52B7B0), Color(0xFF2C7F96), Color(0xFF235C7E))), Offset.Zero, size)
    // лучи света: наклонные полосы, мерцают
    for (i in 0 until 5) {
        val x = w * (0.05f + 0.22f * i)
        val a = 0.07f + 0.04f * sin(wd.t * 0.8f + i * 1.7f)
        val ray = Path().apply {
            moveTo(x, 0f); lineTo(x + w * 0.09f, 0f); lineTo(x + w * 0.09f - h * 0.22f, h * 0.8f); lineTo(x - h * 0.22f, h * 0.8f); close()
        }
        drawPath(ray, Color.White.copy(alpha = a))
    }
    // дальние холмы
    val hills = Path().apply {
        moveTo(0f, h); lineTo(0f, h * 0.80f)
        quadraticTo(w * 0.2f, h * 0.68f, w * 0.4f, h * 0.80f)
        quadraticTo(w * 0.62f, h * 0.70f, w * 0.82f, h * 0.79f)
        quadraticTo(w * 0.93f, h * 0.74f, w, h * 0.78f); lineTo(w, h); close()
    }
    drawPath(hills, Color(0x552C7F96))
    // рыбки вдалеке
    for (k in 0 until 3) {
        val dirF = if (k % 2 == 0) 1f else -1f
        val fx = ((wd.t * (20f + 9f * k) * u * dirF + k * w * 0.37f) % (w + 120f * u) + w + 120f * u) % (w + 120f * u) - 60f * u
        val fy = h * (0.30f + 0.17f * k) + sin(wd.t + k) * 8f * u
        val fs = 11f * u
        val col = listOf(Color(0xFFFFB35C), Color(0xFFFF8FA3), Color(0xFFFFE27A))[k]
        drawOval(col, Offset(fx - fs, fy - fs * 0.6f), Size(fs * 2f, fs * 1.2f))
        val tail = Path().apply { moveTo(fx - dirF * fs * 0.8f, fy); lineTo(fx - dirF * fs * 1.7f, fy - fs * 0.7f); lineTo(fx - dirF * fs * 1.7f, fy + fs * 0.7f); close() }
        drawPath(tail, col)
        drawCircle(Color(0xFF3A2A28), fs * 0.13f, Offset(fx + dirF * fs * 0.5f, fy - fs * 0.15f))
    }
    // дно
    drawRect(Brush.verticalGradient(listOf(Color(0xFFF1D9A8), Color(0xFFD9B97F)), startY = h * 0.92f, endY = h), Offset(0f, h * 0.92f), Size(w, h * 0.08f))
    drawOval(Color(0xFF8E8F9C), Offset(w * 0.30f, h * 0.90f), Size(w * 0.14f, h * 0.07f))
    drawOval(Color(0x55FFFFFF), Offset(w * 0.33f, h * 0.905f), Size(w * 0.05f, h * 0.02f))
    drawOval(Color(0xFF7D7E8C), Offset(w * 0.60f, h * 0.915f), Size(w * 0.18f, h * 0.065f))
    // водоросли, качаются
    for (k in 0 until 7) {
        val bx = w * (0.04f + 0.155f * k)
        val hh = h * (0.12f + 0.05f * ((k * 5) % 3))
        val path = Path().apply {
            moveTo(bx, h * 0.95f)
            val sw = sin(wd.t * 1.2f + k) * 10f * u
            cubicTo(bx + sw, h * 0.95f - hh * 0.4f, bx - sw, h * 0.95f - hh * 0.7f, bx + sw * 1.4f, h * 0.95f - hh)
        }
        drawPath(path, Color(SEAWEED[k % 3]), style = st(width = 7f * u, cap = StrokeCap.Round))
    }
    // кораллы
    for (k in 0 until 3) {
        val cx0 = w * (0.20f + 0.26f * k); val cy0 = h * 0.945f
        val col = listOf(Color(0xFFFF7E8A), Color(0xFFFFA24F), Color(0xFFD27BE0))[k]
        for (b in -1..1) {
            drawLine(col, Offset(cx0, cy0), Offset(cx0 + b * 13f * u, cy0 - 26f * u - (1 - kotlin.math.abs(b)) * 12f * u), 6f * u, cap = StrokeCap.Round)
            drawCircle(col, 5.5f * u, Offset(cx0 + b * 13f * u, cy0 - 26f * u - (1 - kotlin.math.abs(b)) * 12f * u))
        }
    }

    // пузыри с числами
    val r = wd.br()
    for (i in 0 until 10) {
        val cx = wd.bx(i); val cy = wd.by(i) + sin(wd.t * 1.5f + i) * 5f * u
        if (wd.popped[i]) {
            // лопнул: бледное колечко, чтобы было видно прогресс; обратно не вернётся до нового раунда
            drawCircle(Color.White.copy(alpha = 0.22f), r * 0.9f, Offset(cx, cy), style = st(2.5f * u))
            continue
        }
        val c = BUBBLE_COLORS[i]
        drawCircle(Color(0x30000000).copy(alpha = 0.12f), r, Offset(cx + 3f * u, cy + 5f * u))
        drawCircle(
            Brush.radialGradient(listOf(c.copy(alpha = 0.95f), c.copy(alpha = 0.75f), Color.White.copy(alpha = 0.85f)), center = Offset(cx - r * 0.2f, cy - r * 0.2f), radius = r * 1.15f),
            r, Offset(cx, cy)
        )
        drawCircle(Color.White.copy(alpha = 0.85f), r, Offset(cx, cy), style = st(3f * u))
        drawArc(Color.White.copy(alpha = 0.9f), 200f, 60f, false, Offset(cx - r * 0.72f, cy - r * 0.72f), Size(r * 1.44f, r * 1.44f), style = st(r * 0.09f, cap = StrokeCap.Round))
        drawCircle(Color.White.copy(alpha = 0.8f), r * 0.1f, Offset(cx + r * 0.45f, cy + r * 0.5f))
        val n = NUMS[i]
        val fs = (r * 0.95f / density).sp
        val shadow = tm.measure(n.toString(), TextStyle(fontSize = fs, fontWeight = FontWeight.ExtraBold, color = Color(0x66000000)))
        val layout = tm.measure(n.toString(), TextStyle(fontSize = fs, fontWeight = FontWeight.ExtraBold, color = Color.White))
        val tx0 = cx - layout.size.width / 2f; val ty0 = cy - layout.size.height / 2f - r * 0.12f
        drawText(shadow, topLeft = Offset(tx0 + 2f * u, ty0 + 2.5f * u))
        drawText(layout, topLeft = Offset(tx0, ty0))
        // точки по числу
        val dr = r * 0.07f
        for (k in 0 until n) {
            val row = if (n <= 5) 0 else k / 5
            val inRow = if (n <= 5) n else if (row == 0) 5 else n - 5
            val col = if (n <= 5) k else k % 5
            val x0 = cx - (inRow - 1) * dr * 1.4f
            drawCircle(Color.White, dr, Offset(x0 + col * dr * 2.8f, cy + r * 0.55f + (if (n > 5) row * dr * 2.6f - dr * 1.3f else 0f)))
        }
    }
    // частицы-пузырьки
    for (b in wd.bubs) {
        val rr = (3f + 4f * b.life.coerceAtMost(1f)) * u
        drawCircle(Color.White.copy(alpha = 0.55f), rr, Offset(b.x, b.y))
        drawCircle(Color.White.copy(alpha = 0.9f), rr, Offset(b.x, b.y), style = st(1.2f * u))
    }

    // подводная лодка
    val sr = r * 1.5f
    val hop = if (wd.joy > 0f) kotlin.math.abs(sin(wd.joy * 7f)) * r * 0.4f else 0f
    val cx = wd.sx; val cy = wd.sy - hop + sin(wd.t * 2f) * 3f * u
    scale(wd.dir, 1f, Offset(cx, cy)) {
        // тень
        drawOval(Color(0x22000000), Offset(cx - sr * 1.3f, cy + sr * 0.62f), Size(sr * 2.6f, sr * 0.22f))
        // перископ
        drawRoundRect(Color(0xFF8A5BC8), Offset(cx - sr * 0.12f, cy - sr * 1.45f), Size(sr * 0.16f, sr * 0.7f), CornerRadius(sr * 0.05f))
        drawRoundRect(Color(0xFF8A5BC8), Offset(cx - sr * 0.12f, cy - sr * 1.45f), Size(sr * 0.5f, sr * 0.16f), CornerRadius(sr * 0.06f))
        // хвостовой плавник
        val fin = Path().apply {
            moveTo(cx - sr * 1.05f, cy - sr * 0.1f); lineTo(cx - sr * 1.5f, cy - sr * 0.62f); lineTo(cx - sr * 1.5f, cy + sr * 0.5f); lineTo(cx - sr * 1.05f, cy + sr * 0.25f); close()
        }
        drawPath(fin, Color(0xFFE08A4F))
        // винт
        val pr = sr * 0.3f * (0.5f + 0.5f * kotlin.math.abs(sin(wd.t * 26f)))
        drawOval(Color(0xFFB77DEE), Offset(cx - sr * 1.62f, cy + sr * 0.07f - pr), Size(sr * 0.2f, pr * 2f))
        // корпус
        val hull = Offset(cx - sr * 1.2f, cy - sr * 0.45f)
        drawRoundRect(Brush.verticalGradient(listOf(Color(0xFFFFE28A), Color(0xFFF5B83B)), startY = cy - sr * 0.45f, endY = cy + sr * 0.55f), hull, Size(sr * 2.4f, sr), CornerRadius(sr * 0.5f))
        drawRoundRect(Color(0xFFE08A4F), Offset(cx - sr * 1.1f, cy + sr * 0.17f), Size(sr * 2.2f, sr * 0.09f), CornerRadius(sr * 0.04f))
        drawArc(Color.White.copy(alpha = 0.5f), 200f, 70f, false, Offset(cx - sr * 1.05f, cy - sr * 0.4f), Size(sr * 0.9f, sr * 0.7f), style = st(sr * 0.06f, cap = StrokeCap.Round))
        // иллюминаторы
        for (k in 0..1) {
            val px = cx - sr * 0.75f + k * sr * 0.55f
            drawCircle(Color(0xFF7FC4E8), sr * 0.14f, Offset(px, cy + sr * 0.02f))
            drawCircle(Color(0xFFFFF1D6), sr * 0.14f, Offset(px, cy + sr * 0.02f), style = st(sr * 0.045f))
        }
        // носовой фонарь
        drawCircle(Color(0xFFFFF7C2), sr * 0.1f, Offset(cx + sr * 1.12f, cy + sr * 0.02f))
        // большой круглый иллюминатор: Пузик выглядывает наружу (видно голову и плечи)
        val wx = cx + sr * 0.52f; val wy = cy - sr * 0.04f; val wr = sr * 0.33f
        val dome = Path().apply { addOval(androidx.compose.ui.geometry.Rect(Offset(wx, wy), wr)) }
        drawCircle(Brush.verticalGradient(listOf(Color(0xFFBFE8F7), Color(0xFF6FB6D8)), startY = wy - wr, endY = wy + wr), wr, Offset(wx, wy))
        clipPath(dome) {
            val ps = wr * 3.0f   // в окне видны голова и плечи целиком, с запасом воды вокруг
            val cell = if (wd.joy > 0f) 7 else 0
            val bob = sin(wd.t * 1.7f) * wr * 0.05f
            val look = sin(wd.t * 0.8f) * wr * 0.06f
            // голова Пузика в клетке ~ (127, 88) из 256
            drawImage(puzik, IntOffset((cell % 4) * 256, (cell / 4) * 256), IntSize(256, 256),
                IntOffset((wx - ps * 0.496f + look).toInt(), (wy - ps * 0.34f - wr * 0.06f + bob).toInt()), IntSize(ps.toInt(), ps.toInt()))
            // тёмный низ иллюминатора, чтобы тело «уходило» вглубь кабины
            drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color(0x553B6E8A)), startY = wy + wr * 0.35f, endY = wy + wr), Offset(wx - wr, wy + wr * 0.35f), Size(wr * 2f, wr * 0.65f))
        }
        drawArc(Color.White.copy(alpha = 0.6f), 200f, 55f, false, Offset(wx - wr * 0.72f, wy - wr * 0.72f), Size(wr * 1.44f, wr * 1.44f), style = st(wr * 0.1f, cap = StrokeCap.Round))
        drawCircle(Color(0xFFE08A4F), wr, Offset(wx, wy), style = st(sr * 0.1f))
        drawCircle(Color(0xFFFFF1D6), wr + sr * 0.05f, Offset(wx, wy), style = st(sr * 0.03f))
    }
}
