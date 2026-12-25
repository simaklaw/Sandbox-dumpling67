package com.example.ui.screens

import com.example.shared.TablerIcons
import com.example.shared.IconText
import com.example.shared.withFrameNanosEco
import androidx.compose.foundation.Canvas
import androidx.compose.material3.Icon
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import com.example.shared.i18n.Text
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.drawscope.withTransform
import kotlinx.coroutines.delay
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.example.R
import com.example.audio.SoundEffectPlayer
import com.example.data.GameRepository
import com.example.shared.SoundManager
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

/**
 * «Тир» — весёлый тир из набора Kenney Shooting Gallery (CC0).
 *
 * Три ряда плывут навстречу друг другу: утята и мишени на палочках. Тап — «выстрел»: попал — игрушка
 * переворачивается, утёнок крякает, идут очки. Каждые 10 попаданий — праздник и ряды едут быстрее.
 * Без проигрыша и патронов: стреляй сколько хочешь.
 */

private class GalKind(val front: Int, val back: Int, val isDuck: Boolean)

private class GalObj(var kind: Int, var x: Float) {
    var hitT = -1f   // <0 — не сбита
    val phase = Random.nextFloat() * 6.28f
    var sp = 0.85f + Random.nextFloat() * 0.3f   // у каждой игрушки своя скорость
}
private class GalTracer(val x0: Float, val y0: Float, val x1: Float, val y1: Float) { var t = 0f }

private class GalGolden(var x: Float, val lane: Int, val dir: Float) { var hitT = -1f; val phase = Random.nextFloat() * 6.28f }
private class GalBurst(var delay: Float, val x: Float, val y: Float)
private class GalShot(val x: Float, val y: Float, val hit: Boolean) { var t = 0f }
private class GalPlus(val x: Float, val y: Float) { var t = 0f }
private class GalSpark(var x: Float, var y: Float, var vx: Float, var vy: Float, val color: Color, val r: Float) { var life = 1f }

private class GalleryWorld(val density: Float) {
    var w = 0f
    var h = 0f
    var time = 0f
    var score = 0
    var level = 0
    /** -1 — выбор режима, 0 — свободный, 1 — разгон, 2 — выживание (промах = −жизнь), 3 — охотник (упущенная мишень = −жизнь). */
    var mode = 0
    var lives = 3
    var over = false
    var lifeFlash = 0f
    var banner = 0f      // сколько секунд ещё показывать «GO!»
    var bannerReady = 1.1f
    val lanes = Array(3) { ArrayList<GalObj>() }
    val shots = ArrayList<GalShot>()
    val holes = ArrayList<GalShot>()
    val pluses = ArrayList<GalPlus>()
    val sparks = ArrayList<GalSpark>()
    var golden: GalGolden? = null
    var goldenTimer = 9f
    val bursts = ArrayList<GalBurst>()
    var big5 = 0f
    // пистолет
    var aim = 0f            // угол ствола, рад (0 — вверх)
    var aimIdle = 0f
    var recoil = 0f         // 1 — только что выстрелил
    var recoilV = 0f
    var flash = 0f
    var shake = 0f
    val tracers = ArrayList<GalTracer>()
    fun pivot() = Offset(w / 2f, h + 6f * density)
    fun gunUnit() = h * 0.0021f
    fun gunScale() = h * 0.44f / 319f
    fun muzzle(): Offset {
        val len = hypot(64f, 313f) * gunScale() - 16f * density * recoil.coerceAtMost(1f)
        val p = pivot()
        return Offset(p.x + sin(aim) * len, p.y - cos(aim) * len)
    }
    fun aimAt(x: Float, y: Float) {
        val p = pivot()
        aim = atan2(x - p.x, max(40f * density, p.y - y)).coerceIn(-1.2f, 1.2f)
        aimIdle = 2.5f
    }
    var onEvent: (String, Int) -> Unit = { _, _ -> }
    val kinds = listOf(
        GalKind(0, 0, true), GalKind(1, 0, true), GalKind(2, 0, true), GalKind(3, 0, true), GalKind(4, 0, true),
        GalKind(5, 1, false), GalKind(6, 1, false), GalKind(7, 1, false), GalKind(8, 1, false)
    )
    private val laneKinds = arrayOf(intArrayOf(0, 1, 2, 3), intArrayOf(3, 4, 5, 6, 0), intArrayOf(5, 6, 7, 8, 4))
    private val laneSpeed = floatArrayOf(36f, 48f, 62f)
    private val laneDir = floatArrayOf(1f, -1f, 1f)

    val objW get() = 80f * density
    fun laneTop(i: Int) = h * (0.36f + 0.145f * i)
    private val perLane get() = if (mode == 3) 3 else 2
    private fun speedMul(): Float {
        val base = 1f
        if (mode == 3) return base * min(3.4f, 1.25f + 0.04f * score)
        return if (mode <= 0) base * (1f + 0.08f * min(level, 5)) else base * min(3.2f, 1f + 0.045f * score)
    }

    fun init(width: Float, height: Float) {
        if (w == width && h == height) return
        w = width; h = height
        if (lanes[0].isEmpty()) populate()
    }

    private fun populate() {
        for (i in 0 until 3) {
            val n = perLane
            val span = w + 2f * objW
            for (j in 0 until n) {
                val k = laneKinds[i][Random.nextInt(laneKinds[i].size)]
                val x = if (laneDir[i] > 0f) -objW + span / n * j else w + objW - span / n * j
                lanes[i].add(GalObj(k, x))
            }
        }
    }

    fun reset(m: Int) {
        mode = m; score = 0; level = 0; lives = 3; over = false; lifeFlash = 0f
        banner = 0f; bannerReady = 1.1f
        lanes.forEach { it.clear() }
        shots.clear(); holes.clear(); pluses.clear(); sparks.clear(); tracers.clear(); bursts.clear()
        golden = null; goldenTimer = 9f; big5 = 0f
        if (w > 0f) populate()
    }

    /** Продолжить испытание: здоровье полное, мишени расставлены заново, счёт прежний. */
    fun revive() {
        if (!over) return
        over = false; lives = 3; lifeFlash = 0f; bannerReady = 1.1f
        lanes.forEach { it.clear() }
        shots.clear(); tracers.clear(); golden = null; goldenTimer = 9f
        if (w > 0f) populate()
    }

    private fun respawn(o: GalObj, lane: Int) {
        o.kind = laneKinds[lane][Random.nextInt(laneKinds[lane].size)]
        o.hitT = -1f
        o.sp = 0.85f + Random.nextFloat() * 0.3f
        val gap = Random.nextFloat() * objW * 2f
        o.x = if (laneDir[lane] > 0f) -objW - gap else w + objW + gap
    }

    fun goldenCenter(g: GalGolden): Offset {
        val bob = sin(time * 4f + g.phase) * 4f * density
        var y = laneTop(g.lane) - objW * 0.7f - 16f * density + bob
        if (g.hitT > 0.9f) y += (g.hitT - 0.9f) * 520f * density
        return Offset(g.x, y)
    }

    fun bodyCenter(o: GalObj, lane: Int): Offset {
        val bob = sin(time * 3f + o.phase) * 3f * density
        var y = laneTop(lane) - objW * 0.62f - 14f * density + bob
        if (o.hitT > 0.9f) y += (o.hitT - 0.9f) * 520f * density
        return Offset(o.x, y)
    }

    private fun confetti(x: Float, y: Float, n: Int) {
        val cols = listOf(Color(0xFFFFD54F), Color(0xFFFF8A65), Color(0xFF4FC3F7), Color(0xFFAED581), Color(0xFFF06292))
        repeat(n) {
            val a = Random.nextFloat() * 6.28f
            val s = (80f + Random.nextFloat() * 260f) * density
            sparks.add(GalSpark(x, y, cos(a) * s, sin(a) * s - 120f * density, cols.random(), (3f + Random.nextFloat() * 4f) * density))
        }
    }

    fun tap(x: Float, y: Float) {
        if (mode < 0 || over) return
        aimAt(x, y)
        recoil = 1f; recoilV = 0f; flash = 1f; shake = 1f
        val m = muzzle()
        tracers.add(GalTracer(m.x, m.y, x, y))
        run {
            val u = gunUnit()
            val ang = aim
            repeat(5) {
                sparks.add(GalSpark(m.x, m.y, sin(ang) * 120f * density + (Random.nextFloat() - 0.5f) * 90f * density,
                    -cos(ang) * 120f * density - Random.nextFloat() * 60f * density, Color(0xFFB0BEC5), (5f + Random.nextFloat() * 6f) * density))
            }
            val p = pivot()
            sparks.add(GalSpark(p.x + sin(ang) * 80f * u + cos(ang) * 14f * u, p.y - cos(ang) * 80f * u + sin(ang) * 14f * u,
                cos(ang) * 260f * density, -300f * density, Color(0xFFFFC107), 4.5f * density))
        }
        onEvent("shot", score)
        val rad = objW * 0.66f
        val gd = golden
        if (gd != null && gd.hitT < 0f) {
            val c = goldenCenter(gd)
            if (hypot(c.x - x, c.y - y) < rad * 1.35f) {
                gd.hitT = 0f
                val before = score / 10
                score += 5
                shots.add(GalShot(x, y, true))
                big5 = 1.3f
                if (mode == 2 && lives < 3) { lives++; onEvent("lifeUp", lives) }
                repeat(6) { bursts.add(GalBurst(it * 0.22f, w * (0.12f + Random.nextFloat() * 0.76f), h * (0.12f + Random.nextFloat() * 0.38f))) }
                confetti(c.x, c.y, 26)
                onEvent("golden", score)
                if (score / 10 > before) { level++; banner = 1.3f; onEvent("level", score) }
                return
            }
        }
        var best: GalObj? = null
        var bestLane = 0
        var bestD = Float.MAX_VALUE
        for (li in 2 downTo 0) {
            for (o in lanes[li]) {
                if (o.hitT >= 0f) continue
                val c = bodyCenter(o, li)
                val d = hypot(c.x - x, c.y - y)
                if (d < rad && d < bestD) { bestD = d; best = o; bestLane = li }
            }
        }
        if (best != null) {
            best.hitT = 0f
            score++
            shots.add(GalShot(x, y, true))
            pluses.add(GalPlus(x, y))
            val k = kinds[best.kind]
            confetti(x, y, 8)
            onEvent(if (k.isDuck) "hitDuck" else "hitTarget", score)
            if (score % 10 == 0) {
                level++
                banner = 1.3f
                val c = bodyCenter(best, bestLane)
                confetti(w / 2f, h * 0.3f, 36)
                onEvent("level", score)
                @Suppress("UNUSED_VARIABLE") val unused = c
            }
        } else {
            shots.add(GalShot(x, y, false))
            if (y < laneTop(0) - 20f * density) holes.add(GalShot(x, y, false))
            if (holes.size > 14) holes.removeAt(0)
            onEvent("miss", score)
            if (mode == 2) { // в режиме 3 промах ничего не стоит
                lives--; lifeFlash = 1f
                if (lives <= 0) { over = true; onEvent("gameOver", score) } else onEvent("lifeLost", lives)
            }
        }
    }

    fun step(dtRaw: Float) {
        val dt = dtRaw.coerceIn(0f, 0.05f)
        time += dt
        if (bannerReady > 0f) {
            bannerReady -= dt
            if (bannerReady <= 0f) banner = 1.0f
        }
        if (banner > 0f && bannerReady <= 0f) banner -= dt
        // золотой утёнок
        val gd = golden
        if (gd == null) {
            if (!over) goldenTimer -= dt
            if (goldenTimer <= 0f) {
                val ln = Random.nextInt(3)
                val dir = if (Random.nextBoolean()) 1f else -1f
                golden = GalGolden(if (dir > 0f) -objW * 1.3f else w + objW * 1.3f, ln, dir)
                onEvent("goldenSpawn", score)
            }
        } else {
            if (gd.hitT >= 0f) {
                gd.hitT += dt
                gd.x += gd.dir * 40f * density * dt
                if (gd.hitT > 1.4f) { golden = null; goldenTimer = 10f + Random.nextFloat() * 8f }
            } else {
                gd.x += gd.dir * 140f * density * dt
                if (gd.x < -objW * 1.6f || gd.x > w + objW * 1.6f) { golden = null; goldenTimer = 8f + Random.nextFloat() * 8f }
            }
        }
        if (big5 > 0f) big5 -= dt
        lifeFlash = max(0f, lifeFlash - dt * 3f)
        // пружина отдачи
        recoilV += (-recoil * 260f - recoilV * 16f) * dt
        recoil += recoilV * dt
        if (recoil < 0f) { recoil = 0f; recoilV = 0f }
        flash = max(0f, flash - dt * 12f)
        shake = max(0f, shake - dt * 9f)
        if (aimIdle > 0f) aimIdle -= dt else aim *= (1f - min(1f, dt * 2.5f))
        val tri = tracers.iterator()
        while (tri.hasNext()) { val tr = tri.next(); tr.t += dt; if (tr.t > 0.12f) tri.remove() }
        val bi = bursts.iterator()
        while (bi.hasNext()) {
            val b = bi.next()
            b.delay -= dt
            if (b.delay <= 0f) {
                val cols = listOf(Color(0xFFFFD54F), Color(0xFFFF5252), Color(0xFF40C4FF), Color(0xFF69F0AE), Color(0xFFE040FB), Color.White)
                val c1 = cols.random(); val c2 = cols.random()
                repeat(34) { k ->
                    val a = k / 34f * 6.2832f
                    val sp = (120f + Random.nextFloat() * 160f) * density
                    sparks.add(GalSpark(b.x, b.y, cos(a) * sp, sin(a) * sp, if (k % 2 == 0) c1 else c2, (2.5f + Random.nextFloat() * 3f) * density))
                }
                onEvent("firework", score)
                bi.remove()
            }
        }
        for (li in 0 until 3) {
            for (o in lanes[li]) {
                if (o.hitT >= 0f) {
                    o.hitT += dt
                    o.x += laneDir[li] * laneSpeed[li] * speedMul() * density * dt * 0.3f
                    if (o.hitT > 1.4f) respawn(o, li)
                } else {
                    o.x += laneDir[li] * laneSpeed[li] * o.sp * speedMul() * density * dt
                    val gone = (laneDir[li] > 0f && o.x > w + objW) || (laneDir[li] < 0f && o.x < -objW)
                    if (gone) {
                        // «Охотник»: не отстрелил мишень — сгорает жизнь
                        if (mode == 3 && !over) {
                            lives--; lifeFlash = 1f
                            if (lives <= 0) { over = true; onEvent("gameOver", score) } else onEvent("lifeLost", lives)
                        }
                        respawn(o, li)
                    }
                }
            }
        }
        val si = shots.iterator()
        while (si.hasNext()) { val s = si.next(); s.t += dt; if (s.t > 0.45f) si.remove() }
        val hi = holes.iterator()
        while (hi.hasNext()) { val s = hi.next(); s.t += dt; if (s.t > 5f) hi.remove() }
        val pi = pluses.iterator()
        while (pi.hasNext()) { val s = pi.next(); s.t += dt; if (s.t > 0.9f) pi.remove() }
        val ki = sparks.iterator()
        while (ki.hasNext()) {
            val p = ki.next()
            p.x += p.vx * dt; p.y += p.vy * dt
            p.vy += 700f * density * dt
            p.life -= dt * 1.1f
            if (p.life <= 0f) ki.remove()
        }
    }
}

@Composable
fun ShootingGalleryScreen(
    repository: GameRepository,
    soundPlayer: SoundEffectPlayer
) {
    val context = LocalContext.current
    val soundManager = remember(soundPlayer) { SoundManager.getInstance(context, soundPlayer) }
    val density = LocalDensity.current.density

    val front = listOf(
        ImageBitmap.imageResource(R.drawable.sg_duck_yellow),
        ImageBitmap.imageResource(R.drawable.sg_duck_white),
        ImageBitmap.imageResource(R.drawable.sg_duck_brown),
        ImageBitmap.imageResource(R.drawable.sg_duck_target_yellow),
        ImageBitmap.imageResource(R.drawable.sg_duck_target_brown),
        ImageBitmap.imageResource(R.drawable.sg_target_red1),
        ImageBitmap.imageResource(R.drawable.sg_target_red2),
        ImageBitmap.imageResource(R.drawable.sg_target_colored),
        ImageBitmap.imageResource(R.drawable.sg_target_white)
    )
    val backs = listOf(
        ImageBitmap.imageResource(R.drawable.sg_duck_back),
        ImageBitmap.imageResource(R.drawable.sg_target_back)
    )
    val stick = ImageBitmap.imageResource(R.drawable.sg_stick)
    val goldImg = ImageBitmap.imageResource(R.drawable.sg_duck_gold)
    val crossWhite = ImageBitmap.imageResource(R.drawable.sg_cross_white)
    val crossRed = ImageBitmap.imageResource(R.drawable.sg_cross_red)
    val hole = ImageBitmap.imageResource(R.drawable.sg_hole)
    val ready = ImageBitmap.imageResource(R.drawable.sg_ready)
    val go = ImageBitmap.imageResource(R.drawable.sg_go)
    val iconDuck = ImageBitmap.imageResource(R.drawable.sg_icon_duck)
    val plus = ImageBitmap.imageResource(R.drawable.sg_plus)
    val digits = listOf(
        ImageBitmap.imageResource(R.drawable.sg_d0), ImageBitmap.imageResource(R.drawable.sg_d1),
        ImageBitmap.imageResource(R.drawable.sg_d2), ImageBitmap.imageResource(R.drawable.sg_d3),
        ImageBitmap.imageResource(R.drawable.sg_d4), ImageBitmap.imageResource(R.drawable.sg_d5),
        ImageBitmap.imageResource(R.drawable.sg_d6), ImageBitmap.imageResource(R.drawable.sg_d7),
        ImageBitmap.imageResource(R.drawable.sg_d8), ImageBitmap.imageResource(R.drawable.sg_d9)
    )
    val straps = GalleryArt(
        water = listOf(ImageBitmap.imageResource(R.drawable.sg_water1), ImageBitmap.imageResource(R.drawable.sg_water2)),
        grass = listOf(ImageBitmap.imageResource(R.drawable.sg_grass1), ImageBitmap.imageResource(R.drawable.sg_grass2)),
        wood = ImageBitmap.imageResource(R.drawable.sg_bg_wood),
        oak = ImageBitmap.imageResource(R.drawable.sg_tree_oak),
        pine = ImageBitmap.imageResource(R.drawable.sg_tree_pine),
        clouds = listOf(ImageBitmap.imageResource(R.drawable.sg_cloud1), ImageBitmap.imageResource(R.drawable.sg_cloud2)),
        curtain = ImageBitmap.imageResource(R.drawable.sg_curtain),
        valance = ImageBitmap.imageResource(R.drawable.sg_valance),
        rifle = ImageBitmap.imageResource(R.drawable.sg_rifle),
        rifleRed = ImageBitmap.imageResource(R.drawable.sg_rifle_red),
        bulletOn = ImageBitmap.imageResource(R.drawable.sg_bullet_on),
        bulletOff = ImageBitmap.imageResource(R.drawable.sg_bullet_off),
        gameOver = ImageBitmap.imageResource(R.drawable.sg_gameover)
    )

    val world = remember { GalleryWorld(density).also { it.mode = -1 } }
    var tick by remember { mutableIntStateOf(0) }
    var modeUi by remember { mutableIntStateOf(-1) }
    var best by remember { mutableIntStateOf(0) }
    var newRecord by remember { mutableStateOf(false) }
    var overFlag by remember { mutableStateOf(false) }
    var confTick by remember { mutableStateOf(0) }
    var overShown by remember { mutableStateOf(false) }
    val prefs = remember { context.getSharedPreferences("playground_prefs", android.content.Context.MODE_PRIVATE) }
    fun bestOf(m: Int): Int = try { prefs.getInt("sg_best_$m", 0) } catch (e: Exception) { 0 }
    var revives by remember { mutableIntStateOf(0) }
    val reviveGate = com.example.shared.LocalReviveGate.current
    LaunchedEffect(Unit) { reviveGate.prepare() }
    fun choose(m: Int) {
        revives = 0
        world.reset(m); modeUi = m; best = bestOf(m); newRecord = false; overFlag = false; overShown = false
    }
    fun noteScore(sc: Int) {
        if (world.mode > 0 && sc > best) {
            best = sc; newRecord = true
            try { prefs.edit().putInt("sg_best_${world.mode}", sc).apply() } catch (e: Exception) { }
        }
    }
    LaunchedEffect(overFlag) { if (overFlag) { delay(1000); overShown = true } }

    world.onEvent = { ev, score ->
        when (ev) {
            "shot" -> { soundManager.play("sg_shot", volume = 0.9f, rate = 0.95f + Random.nextFloat() * 0.1f); soundPlayer.vibrateSquishDeform() }
            "hitDuck" -> {
                soundManager.play(if (Random.nextBoolean()) "animal_duck_1" else "animal_duck_2")
                soundPlayer.playPop(1.3f)
                soundPlayer.vibrateSquishDeform()
                noteScore(score)
            }
            "hitTarget" -> {
                soundPlayer.playChime(1.0f + (score % 5) * 0.12f)
                soundPlayer.playPop(1.4f)
                soundPlayer.vibrateSquishDeform()
                noteScore(score)
            }
            "miss" -> soundPlayer.playPop(0.55f)
            "level" -> { soundPlayer.playFanfare(); confTick++ }
            "goldenSpawn" -> soundPlayer.playSparkleChime()
            "golden" -> {
                soundPlayer.playLegendaryFanfare()
                soundManager.play("animal_duck_1")
                soundPlayer.vibrateSquishDeform()
                noteScore(score)
            }
            "lifeLost" -> { soundManager.play("boing", volume = 0.7f, rate = 0.6f); soundPlayer.vibrateMedium() }
            "lifeUp" -> soundPlayer.playSparkleChime()
            "gameOver" -> { soundManager.play("boing", volume = 0.9f, rate = 0.45f); soundPlayer.vibrateMedium(); overFlag = true }
            "firework" -> soundPlayer.playMagicSparkle()
        }
    }

    Box(Modifier.fillMaxSize()) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF9B6B43))
            .testTag("shooting_gallery_root")
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    world.tap(down.position.x, down.position.y)
                    do {
                        val e = awaitPointerEvent()
                        e.changes.firstOrNull()?.let { world.aimAt(it.position.x, it.position.y) }
                        e.changes.forEach { it.consume() }
                    } while (e.changes.any { it.pressed })
                }
            }
    ) {
        Canvas(Modifier.fillMaxSize()) {
            @Suppress("UNUSED_VARIABLE") val redraw = tick
            world.init(size.width, size.height)
            drawGallery(world, front, backs, stick, straps, crossWhite, crossRed, hole, ready, go, iconDuck, plus, digits, goldImg, density)
        }
    }

    if (modeUi > 0) {
        Text(
            "Рекорд: $best",
            modifier = Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(top = 96.dp, end = 70.dp),
            fontSize = 16.sp, fontWeight = FontWeight.Black, color = Color.White
        )
    }

    if (modeUi < 0) {
        val modes = listOf(
            Triple(TablerIcons.Run, "Свободный", "Стреляй сколько хочешь — без проигрыша"),
            Triple(TablerIcons.Bolt, "Разгон", "Чем больше попаданий — тем быстрее мишени"),
            Triple(TablerIcons.Heart, "Выживание", "Мишени ускоряются. 3 жизни: промах — минус одна"),
            Triple(TablerIcons.Trophy, "Охотник", "Самый сложный: промахи прощаются, но каждая упущенная мишень — минус жизнь")
        )
        Box(
            Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.55f))
                .pointerInput(Unit) { awaitEachGesture { awaitFirstDown(requireUnconsumed = false).consume() } },
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(horizontal = 16.dp)) {
                Text("Выбери игру", fontSize = 24.sp, fontWeight = FontWeight.Black, color = Color.White)
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    modes.forEachIndexed { i, m ->
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = Color.White.copy(alpha = 0.95f),
                            shadowElevation = 6.dp,
                            modifier = Modifier.weight(1f).clickable { soundManager.play("pop"); choose(i) }
                        ) {
                            Column(Modifier.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(m.first, contentDescription = null, tint = Color(0xFFE65100), modifier = Modifier.size(36.dp))
                                Text(m.second, fontSize = 15.sp, fontWeight = FontWeight.Black, color = Color(0xFF5D3A1A), textAlign = TextAlign.Center)
                                Spacer(Modifier.height(4.dp))
                                Text(m.third, fontSize = 11.sp, color = Color(0xFF6D4C41), textAlign = TextAlign.Center)
                                if (i > 0) {
                                    val b = bestOf(i)
                                    if (b > 0) IconText(TablerIcons.Trophy, "$b", 13.sp, Color(0xFFE65100))
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (overShown) {
        Box(
            Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.5f))
                .pointerInput(Unit) { awaitEachGesture { awaitFirstDown(requireUnconsumed = false).consume() } },
            contentAlignment = Alignment.Center
        ) {
            KitWindow(width = 320.dp, title = "Игра окончена") {
                Text("Счёт: ${world.score}", fontSize = 26.sp, fontWeight = FontWeight.Black, color = Color(0xFF6A1B4D))
                Text("Рекорд: $best", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Color(0xFF6A1B4D))
                if (newRecord && best > 0) IconText(TablerIcons.Trophy, "Новый рекорд!", 16.sp, Color(0xFFE65100), FontWeight.Black)
                Spacer(Modifier.height(4.dp))
                com.example.shared.ReviveButton(revives) {
                    world.revive()
                    revives++
                    overFlag = false; overShown = false
                }
                KitLongButton(R.drawable.ui_btn_long_green, "Ещё раз ↻", 170.dp, 14.sp) { choose(world.mode) }
                KitLongButton(R.drawable.ui_btn_long_blue, "Режимы", 130.dp, 13.sp) { modeUi = -1; world.reset(-1); overFlag = false; overShown = false }
            }
        }
    }
        // конфетти за новый уровень (каждые 10 попаданий)
        LottieConfetti(confTick, Modifier.fillMaxSize())
    }

    LaunchedEffect(Unit) { soundManager.preloadRaw(listOf("sg_shot")) }
    LaunchedEffect(Unit) {
        var last = 0L
        while (true) {
            withFrameNanosEco { now ->
                val dt = if (last == 0L) 0f else (now - last) / 1_000_000_000f
                last = now
                world.step(dt)
                tick++
            }
        }
    }
}

private class GalleryArt(
    val water: List<ImageBitmap>,
    val grass: List<ImageBitmap>,
    val wood: ImageBitmap,
    val oak: ImageBitmap,
    val pine: ImageBitmap,
    val clouds: List<ImageBitmap>,
    val curtain: ImageBitmap,
    val valance: ImageBitmap,
    val rifle: ImageBitmap,
    val rifleRed: ImageBitmap,
    val bulletOn: ImageBitmap,
    val bulletOff: ImageBitmap,
    val gameOver: ImageBitmap
)

private fun DrawScope.img(
    im: ImageBitmap, x: Float, y: Float, wPx: Float, hPx: Float, alpha: Float = 1f
) {
    drawImage(
        im,
        dstOffset = IntOffset(x.roundToInt(), y.roundToInt()),
        dstSize = IntSize(max(1, wPx.roundToInt()), max(1, hPx.roundToInt())),
        alpha = alpha
    )
}

private fun DrawScope.imgC(im: ImageBitmap, cx: Float, cy: Float, wPx: Float, alpha: Float = 1f) {
    val hh = wPx * im.height / im.width
    img(im, cx - wPx / 2f, cy - hh / 2f, wPx, hh, alpha)
}

private fun DrawScope.drawGallery(
    w: GalleryWorld,
    front: List<ImageBitmap>,
    backs: List<ImageBitmap>,
    stick: ImageBitmap,
    art: GalleryArt,
    crossWhite: ImageBitmap,
    crossRed: ImageBitmap,
    hole: ImageBitmap,
    ready: ImageBitmap,
    go: ImageBitmap,
    iconDuck: ImageBitmap,
    plus: ImageBitmap,
    digits: List<ImageBitmap>,
    goldImg: ImageBitmap,
    d: Float
) {
    val sw = size.width
    val sh = size.height
    val t = w.time

    // деревянная стена
    val tile = 128f * d
    var yy = 0f
    while (yy < sh) {
        var xx = 0f
        while (xx < sw) {
            img(art.wood, xx, yy, tile + 1f, tile + 1f)
            xx += tile
        }
        yy += tile
    }
    // облака и деревья на стене
    for ((i, c) in art.clouds.withIndex()) {
        val span = sw + 200f * d
        val cx = ((t * (10f + 6f * i) * d + i * span * 0.55f) % span) - 100f * d
        imgC(c, cx, sh * (0.2f + 0.05f * i), 110f * d)
    }
    imgC(art.oak, sw * 0.14f, w.laneTop(0) - 70f * d, 90f * d)
    imgC(art.pine, sw * 0.88f, w.laneTop(0) - 80f * d, 84f * d)

    // отверстия от «выстрелов» в стене
    for (hs in w.holes) imgC(hole, hs.x, hs.y, 22f * d, (1f - hs.t / 5f).coerceIn(0f, 1f))

    // ряды: сначала игрушки, потом волна поверх них
    for (li in 0 until 3) {
        val top = w.laneTop(li)
        for (o in w.lanes[li]) {
            val c = w.bodyCenter(o, li)
            val k = w.kinds[o.kind]
            val ow = w.objW
            // палочка
            imgC(stick, c.x, c.y + ow * 0.55f, ow * 0.26f)
            // тело
            var sx = 1f
            var im = front[k.front]
            if (o.hitT >= 0f) {
                val f = (o.hitT / 0.3f).coerceIn(0f, 1f)
                sx = cos(f * PI.toFloat())
                if (sx < 0f) im = backs[k.back]
            }
            scale(scaleX = if (abs(sx) < 0.05f) 0.05f else sx, scaleY = 1f, pivot = c) {
                imgC(im, c.x, c.y, ow)
            }
        }
        // золотой утёнок
        val gdk = w.golden
        if (gdk != null && gdk.lane == li) {
            val c = w.goldenCenter(gdk)
            val ow = w.objW * 1.15f
            if (gdk.hitT < 0f) {
                val pulse = 1f + 0.12f * sin(t * 9f)
                drawCircle(Color(0xFFFFE082).copy(alpha = 0.35f), ow * 0.85f * pulse, c)
                drawCircle(Color(0xFFFFF8E1).copy(alpha = 0.35f), ow * 0.55f * pulse, c)
            }
            imgC(stick, c.x, c.y + ow * 0.55f, ow * 0.26f)
            var sx = 1f
            var im = goldImg
            if (gdk.hitT >= 0f) {
                val f = (gdk.hitT / 0.3f).coerceIn(0f, 1f)
                sx = cos(f * PI.toFloat())
                if (sx < 0f) im = backs[0]
            }
            val face = if (gdk.dir > 0f) 1f else -1f
            scale(scaleX = (if (abs(sx) < 0.05f) 0.05f else sx) * face, scaleY = 1f, pivot = c) { imgC(im, c.x, c.y, ow) }
            if (gdk.hitT < 0f && (t * 6f).toInt() % 2 == 0) {
                drawCircle(Color.White, 3f * d, Offset(c.x + sin(t * 5f) * ow * 0.4f, c.y - ow * 0.3f))
            }
        }
        // волна / трава ряда
        val strip = when (li) { 0 -> art.grass[1]; 1 -> art.water[0]; else -> art.water[1] }
        val stripH = sh - top + 10f * d
        val sc = (sh * 0.5f) / strip.height
        val tw = strip.width * sc
        val shift = if (li == 0) 0f else (t * 14f * d * (if (li == 1) -1f else 1f)) % tw
        var x = -tw + shift
        val bob = if (li == 0) 0f else sin(t * 1.6f + li) * 3f * d
        while (x < sw + tw) {
            img(strip, x, top + bob, tw + 1f, stripH)
            x += tw
        }
    }

    // шкурки: «+1» и перекрестия
    for (p in w.pluses) {
        val k = p.t / 0.9f
        val a = (1f - k).coerceIn(0f, 1f)
        val yp = p.y - 30f * d - k * 60f * d
        imgC(plus, p.x - 18f * d, yp, 28f * d, a)
        imgC(digits[1], p.x + 6f * d, yp, 24f * d, a)
    }
    for (s in w.shots) {
        val k = s.t / 0.45f
        val sz = (46f + 30f * (1f - k)) * d
        imgC(if (s.hit) crossRed else crossWhite, s.x, s.y, sz, (1f - k).coerceIn(0f, 1f))
    }
    for (p in w.sparks) {
        drawCircle(p.color.copy(alpha = p.life.coerceIn(0f, 1f)), p.r, Offset(p.x, p.y))
    }

    // трассеры пуль
    for (tr in w.tracers) {
        val k = 1f - tr.t / 0.12f
        drawLine(Color(0xFFFFF59D).copy(alpha = k), Offset(tr.x0, tr.y0), Offset(tr.x1, tr.y1), 5f * d * k + 1f, StrokeCap.Round)
        drawLine(Color.White.copy(alpha = k), Offset(tr.x0, tr.y0), Offset(tr.x1, tr.y1), 2f * d, StrokeCap.Round)
    }

    // стойка и пистолет
    drawCounter(sw, sh, d)
    drawRifle(w, if (w.mode >= 2) art.rifleRed else art.rifle)

    // свет: прожекторы, вспышка выстрела и виньетка
    drawLights(w, sw, sh, d)

    // занавес: сверху и по бокам
    run {
        var x = 0f
        val vh = 56f * d
        val vw = art.valance.width * vh / art.valance.height
        while (x < sw) { img(art.valance, x, -4f * d, vw + 1f, vh); x += vw }
    }
    val cw = 62f * d
    val ch = cw * art.curtain.height / art.curtain.width
    img(art.curtain, 0f, 0f, cw, ch)
    scale(scaleX = -1f, scaleY = 1f, pivot = Offset(sw / 2f, 0f)) { img(art.curtain, 0f, 0f, cw, ch) }

    // счёт: утёнок + цифры по центру сверху
    val digs = w.score.toString().map { it - '0' }
    val dh = 46f * d
    val dw = dh * digits[0].width / digits[0].height
    val totalW = 44f * d + digs.size * dw * 0.9f
    var cx = sw / 2f - totalW / 2f
    imgC(iconDuck, cx + 20f * d, 70f * d, 42f * d)
    cx += 44f * d
    for (dg in digs) {
        img(digits[dg], cx, 70f * d - dh / 2f, dw, dh)
        cx += dw * 0.9f
    }

    if (w.mode >= 2) {
        val bh = 40f * d
        val bw = bh * 21f / 36f
        var bx = sw - 62f * d - 14f * d - 3 * (bw + 6f * d)
        for (i in 0 until 3) {
            img(if (i < w.lives) art.bulletOn else art.bulletOff, bx, 50f * d, bw, bh)
            bx += bw + 6f * d
        }
    }
    if (w.lifeFlash > 0f) drawRect(Color(0xFFFF1744).copy(alpha = 0.3f * w.lifeFlash))
    if (w.over) imgC(art.gameOver, sw / 2f, sh * 0.3f, 300f * d)

    if (w.big5 > 0f) {
        val k = 1f - w.big5 / 1.3f
        val a = (w.big5 / 0.6f).coerceIn(0f, 1f)
        imgC(plus, sw / 2f - 60f * d, sh * 0.28f - k * 30f * d, 70f * d * (1f + 0.1f * sin(t * 12f)), a)
        imgC(digits[5], sw / 2f + 30f * d, sh * 0.28f - k * 30f * d, 80f * d * (1f + 0.1f * sin(t * 12f)), a)
    }

    // «READY?» → «GO!»
    if (w.bannerReady > 0f) {
        val k = 1f + 0.05f * sin(t * 10f)
        imgC(ready, sw / 2f, sh * 0.2f, 220f * d * k)
    } else if (w.banner > 0f) {
        val k = 1f + 0.12f * sin(t * 14f)
        imgC(go, sw / 2f, sh * 0.2f, 170f * d * k, min(1f, w.banner * 2f))
    }
}


private fun DrawScope.drawCounter(sw: Float, sh: Float, d: Float) {
    val ch = 34f * d
    drawRect(
        Brush.verticalGradient(listOf(Color(0xFF7B4A2A), Color(0xFF4E2C17)), startY = sh - ch, endY = sh),
        Offset(0f, sh - ch), Size(sw, ch)
    )
    drawRect(Color(0xFFD7A36E), Offset(0f, sh - ch), Size(sw, 4f * d))
    drawRect(Color.Black.copy(alpha = 0.25f), Offset(0f, sh - ch + 4f * d), Size(sw, 5f * d))
}

private fun DrawScope.drawLights(w: GalleryWorld, sw: Float, sh: Float, d: Float) {
    for (fx in floatArrayOf(0.28f, 0.72f)) {
        val path = Path().apply {
            moveTo(sw * fx - 20f * d, 50f * d); lineTo(sw * fx + 20f * d, 50f * d)
            lineTo(sw * fx + 150f * d, sh); lineTo(sw * fx - 150f * d, sh); close()
        }
        drawPath(path, Brush.verticalGradient(listOf(Color(0x30FFF3C4), Color(0x00FFF3C4)), startY = 50f * d, endY = sh))
    }
    if (w.flash > 0f) {
        val m = w.muzzle()
        val r = 120f * d * w.flash + 10f
        drawCircle(Brush.radialGradient(listOf(Color(0xCCFFF59D), Color(0x00FFB300)), center = m, radius = r), r, m)
        drawRect(Color.White.copy(alpha = 0.10f * w.flash))
    }
    drawRect(
        Brush.radialGradient(
            listOf(Color.Transparent, Color(0x66000000)),
            center = Offset(sw / 2f, sh * 0.5f), radius = max(sw, sh) * 0.75f
        )
    )
}

/** Винтовка из набора Kenney (вид сзади, ствол вверх). Отдача — откат вдоль оси. */
private fun DrawScope.drawRifle(w: GalleryWorld, img: ImageBitmap) {
    val sc = w.gunScale()
    val p = w.pivot()
    val rc = w.recoil.coerceIn(0f, 1.3f)
    val base = atan2(64f, 313f)
    val deg = (w.aim + base) * 180f / PI.toFloat() + rc * 3f * (if (w.aim >= 0f) -1f else 1f)
    rotate(degrees = deg, pivot = p) {
        val kick = rc * 14f * w.density
        drawImage(
            img,
            dstOffset = IntOffset((p.x - 88f * sc).roundToInt(), (p.y - 319f * sc + kick).roundToInt()),
            dstSize = IntSize((img.width * sc).roundToInt(), (img.height * sc).roundToInt())
        )
    }
}
