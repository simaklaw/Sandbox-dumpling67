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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import com.example.audio.SoundEffectPlayer
import com.example.data.GameRepository
import com.example.shared.SoundManager
import com.example.shared.withFrameNanosEco
import kotlin.math.hypot
import kotlin.math.max

private const val MAX_BEADS = 1400
private val BEAD_STEP_DP = 18f

private class BeadStore {
    val x = FloatArray(MAX_BEADS)
    val y = FloatArray(MAX_BEADS)
    val hue = FloatArray(MAX_BEADS)
    val age = FloatArray(MAX_BEADS)
    var count = 0
    var head = 0
    var counter = 0
    fun add(px: Float, py: Float) {
        val i = (head + count) % MAX_BEADS
        val idx = if (count < MAX_BEADS) { count++; i } else { val o = head; head = (head + 1) % MAX_BEADS; o }
        x[idx] = px; y[idx] = py; hue[idx] = (counter * 30 % 360).toFloat(); age[idx] = 0f
        counter++
    }
    fun clear() { count = 0; head = 0 }
}

/**
 * «Бусинки-зеркало»: проведи пальцем — за ним тянется цепочка радужных бусин,
 * а по ту сторону зеркальной линии рисуется отражение. Круглая кнопка в углу всё стирает.
 * До пяти пальцев; нет очков и текста.
 */
@Composable
fun MirrorBeadsScreen(repository: GameRepository, soundPlayer: SoundEffectPlayer) {
    val context = LocalContext.current
    val soundManager = remember(soundPlayer) { SoundManager.getInstance(context, soundPlayer) }
    val store = remember { BeadStore() }
    var tick by remember { mutableIntStateOf(0) }
    val lastSound = remember { LongArray(1) }

    LaunchedEffect(Unit) { soundManager.preloadRaw((1..5).map { "bead_$it" }) }
    LaunchedEffect(Unit) {
        var last = 0L
        while (true) {
            withFrameNanosEco { now ->
                val dt = if (last == 0L) 0f else ((now - last) / 1_000_000_000f).coerceAtMost(0.05f)
                last = now
                for (k in 0 until store.count) {
                    val i = (store.head + k) % MAX_BEADS
                    if (store.age[i] < 1f) store.age[i] = (store.age[i] + dt * 5f).coerceAtMost(1f)
                }
                tick++
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFFFFF1D6), Color(0xFFF9DDE2), Color(0xFFFFF1D6))))
            .testTag("beads_root")
            .pointerInput(Unit) {
                val last = HashMap<Long, Offset>()
                val step = BEAD_STEP_DP * density
                val btn = 56f * density
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Main)
                        val w = size.width.toFloat()
                        val h = size.height.toFloat()
                        for (c in event.changes) {
                            val id = c.id.value
                            if (c.changedToUp() || !c.pressed) { last.remove(id); continue }
                            val p = c.position
                            val onButton = hypot(p.x - (w - btn), p.y - (h - btn)) < btn * 0.8f
                            if (onButton) {
                                if (c.pressed && !last.containsKey(id)) {
                                    store.clear()
                                    soundManager.playFxRaw("bead_1", 0.8f, 0.7f)
                                }
                                last[id] = p
                                c.consume()
                                continue
                            }
                            val prev = last[id]
                            if (prev == null) {
                                store.add(p.x, p.y)
                                last[id] = p
                            } else {
                                var px = prev.x; var py = prev.y
                                var d = hypot(p.x - px, p.y - py)
                                var guard = 0
                                while (d >= step && guard++ < 12) {
                                    val f = step / d
                                    px += (p.x - px) * f; py += (p.y - py) * f
                                    store.add(px, py)
                                    d = hypot(p.x - px, p.y - py)
                                }
                                last[id] = Offset(px, py)
                            }
                            val now = c.uptimeMillis
                            if (now - lastSound[0] > 90L) {
                                lastSound[0] = now
                                soundManager.playFxRaw("bead_${store.counter % 5 + 1}", 0.7f)
                            }
                            c.consume()
                        }
                    }
                }
            }
    ) {
        Canvas(Modifier.fillMaxSize()) {
            @Suppress("UNUSED_VARIABLE") val redraw = tick
            drawBeads(store)
        }
    }
}

private fun DrawScope.drawBeads(st: BeadStore) {
    val w = size.width; val h = size.height
    val mid = h / 2f
    val r = 8f * density
    // зеркальная линия
    drawLine(Color(0x66B77DEE), Offset(0f, mid), Offset(w, mid), 3f * density, StrokeCap.Round,
        pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(14f * density, 10f * density)))
    for (k in 0 until st.count) {
        val i = (st.head + k) % MAX_BEADS
        val a = st.age[i]
        val rr = r * (0.4f + 0.6f * a) * (1f + 0.25f * (1f - a))
        val col = Color.hsv(st.hue[i], 0.55f, 0.97f)
        for (m in 0..1) {
            val y = if (m == 0) st.y[i] else h - st.y[i]
            drawCircle(Color(0x30794F27), rr, Offset(st.x[i] + 2f * density, y + 3f * density))
            drawCircle(col, rr, Offset(st.x[i], y))
            drawCircle(Color(0xAAFFFFFF), rr * 0.32f, Offset(st.x[i] - rr * 0.3f, y - rr * 0.3f))
        }
    }
    // кнопка «стереть»: круг с круговой стрелкой
    val bc = Offset(w - 56f * density, h - 56f * density)
    drawCircle(Color(0x33794F27), 30f * density, Offset(bc.x + 2f * density, bc.y + 3f * density))
    drawCircle(Color(0xFFB77DEE), 30f * density, bc)
    drawArc(Color(0xFFFFF8EC), 40f, 280f, false, Offset(bc.x - 13f * density, bc.y - 13f * density),
        androidx.compose.ui.geometry.Size(26f * density, 26f * density), style = Stroke(3.5f * density, cap = StrokeCap.Round))
    drawCircle(Color(0xFFFFF8EC), 4.5f * density, Offset(bc.x + 10f * density, bc.y - 8f * density))
}
