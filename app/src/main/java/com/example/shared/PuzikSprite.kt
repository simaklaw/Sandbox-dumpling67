package com.example.shared

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.example.R
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

/**
 * Позы Пузика (лицо игры, младший брат Зелика) из листа `puzik_poses.webp` (4×3 кадра по 256 px,
 * печёт `tools/alien_model/bake_sheets.py`). Номера кадров в [cells] должны совпадать с `puzik_jobs()`.
 */
enum class PuzikPose(internal val cells: IntArray) {
    STAND(intArrayOf(0)),
    WAVE(intArrayOf(1, 2, 3, 4, 3, 2)),   // цикл приветствия
    POINT_RIGHT(intArrayOf(5)),           // показывает вправо (на экране)
    POINT_LEFT(intArrayOf(6)),            // показывает влево (на экране)
    JOY(intArrayOf(7)),                   // руки вверх, подпрыгивает
    SURPRISE(intArrayOf(8)),
    EAT(intArrayOf(9)),
    SLEEP(intArrayOf(10))
}

private const val PUZIK_CELL = 256
private const val PUZIK_SQUASH = 11

/** Пузик в заданной позе; сам покачивается, машет и прыгает. Рисует квадрат по меньшей стороне [modifier]. */
@Composable
fun PuzikSprite(pose: PuzikPose, modifier: Modifier = Modifier, costume: PuzikCostume? = null) {
    val sheet: ImageBitmap = ImageBitmap.imageResource(R.drawable.puzik_poses)
    val t by rememberInfiniteTransition(label = "puzik").animateFloat(
        0f, 1f, infiniteRepeatable(tween(if (pose == PuzikPose.JOY) 700 else 1600, easing = LinearEasing), RepeatMode.Restart), label = "puzikT"
    )
    val phase = sin(t * 2f * PI.toFloat())
    val cell = when (pose) {
        PuzikPose.WAVE -> pose.cells[((t * 3f) * pose.cells.size).toInt().coerceIn(0, pose.cells.size - 1)]   // три взмаха за цикл
        PuzikPose.JOY -> if (t > 0.88f || t < 0.06f) PUZIK_SQUASH else pose.cells[0]
        else -> pose.cells[0]
    }
    Canvas(
        modifier.graphicsLayer {
            when (pose) {
                PuzikPose.JOY -> translationY = -abs(sin(t * PI.toFloat())) * size.height * 0.16f
                PuzikPose.SLEEP -> { scaleY = 1f + 0.015f * phase; scaleX = 1f - 0.01f * phase }
                else -> translationY = -phase * size.height * 0.012f
            }
        }
    ) {
        val s = size.minDimension.toInt()
        drawImage(
            image = sheet,
            srcOffset = IntOffset((cell % 4) * PUZIK_CELL, (cell / 4) * PUZIK_CELL),
            srcSize = IntSize(PUZIK_CELL, PUZIK_CELL),
            dstOffset = IntOffset(((size.width - s) / 2f).toInt(), ((size.height - s) / 2f).toInt()),
            dstSize = IntSize(s, s),
            filterQuality = FilterQuality.High
        )
        if (costume != null) {
            // костюм рассчитан на позу «стоит»; в прыжке голова чуть выше
            withTransform({ translate((size.width - s) / 2f, (size.height - s) / 2f) }) {
                drawPuzikCostume(costume, s.toFloat(), if (pose == PuzikPose.JOY) -4f else 0f)
            }
        }
    }
}

/** Пузик выпрыгивает и радуется на ~2 с каждый раз, когда [trigger] растёт (праздник в комнате). Положение задаёт [modifier] в Box. */
@Composable
fun PuzikCheer(trigger: Int, modifier: Modifier = Modifier, size: androidx.compose.ui.unit.Dp = 120.dp) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val costume = remember { PuzikCostumes.load(context) }
    var on by remember { mutableStateOf(false) }
    val initial = remember { trigger }   // значение при входе в комнату (например, сохранённый счёт) не празднуем
    LaunchedEffect(trigger) {
        if (trigger > initial) {
            on = true
            delay(2200L)
            on = false
        }
    }
    androidx.compose.animation.AnimatedVisibility(
        visible = on,
        modifier = modifier,
        enter = androidx.compose.animation.scaleIn(transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 1f)),
        exit = androidx.compose.animation.scaleOut(transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 1f))
    ) {
        PuzikSprite(PuzikPose.JOY, Modifier.size(size), costume)
    }
}
