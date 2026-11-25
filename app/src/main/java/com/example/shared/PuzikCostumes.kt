package com.example.shared

import android.content.Context
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate

/**
 * Костюмы Пузика («Моё»). Открываются прогрессом, который уже считается в игре, поэтому схема Room не нужна;
 * выбранный костюм лежит в SharedPreferences (best-effort).
 */
enum class PuzikCostume(val title: String, val icon: String, val hint: String) {
    SCARF("Шарфик", "🧣", "Есть сразу"),
    GOGGLES("Очки гонщика", "🥽", "Пробеги 50 м в забеге"),
    CROWN("Корона", "👑", "Собери 3 стикера"),
    WIZARD("Колпак мага", "🪄", "Выиграй игрушку в Хваталке"),
    ASTRO("Шлем космонавта", "🚀", "Собери двух монстриков")
}

object PuzikCostumes {
    private const val KEY = "puzik_costume"

    /** Какие костюмы открыты при таком прогрессе (чистая функция, тест в PuzikCostumesTest). */
    fun unlocked(bestRun: Int, stickers: Int, plushes: Int, monsters: Int): Set<PuzikCostume> = buildSet {
        add(PuzikCostume.SCARF)
        if (bestRun >= 50) add(PuzikCostume.GOGGLES)
        if (stickers >= 3) add(PuzikCostume.CROWN)
        if (plushes >= 1) add(PuzikCostume.WIZARD)
        if (monsters >= 2) add(PuzikCostume.ASTRO)
    }

    fun load(ctx: Context): PuzikCostume? = try {
        ctx.getSharedPreferences("playground_prefs", Context.MODE_PRIVATE).getString(KEY, null)
            ?.let { n -> PuzikCostume.values().firstOrNull { it.name == n } }
    } catch (e: Exception) { null }

    fun save(ctx: Context, c: PuzikCostume?) {
        try {
            ctx.getSharedPreferences("playground_prefs", Context.MODE_PRIVATE).edit().apply {
                if (c == null) remove(KEY) else putString(KEY, c.name)
            }.apply()
        } catch (e: Exception) { /* не критично */ }
    }
}

/** Рисует костюм поверх кадра позы «стоит» в квадрате [s]×[s] (координаты кадра 256×256). */
internal fun DrawScope.drawPuzikCostume(c: PuzikCostume, s: Float, dy: Float = 0f) {
    val k = s / 256f
    fun p(x: Float, y: Float) = Offset(x * k, (y + dy) * k)
    when (c) {
        PuzikCostume.SCARF -> {
            drawRoundRect(Color(0xFFE53935), p(88f, 134f), Size(80f * k, 14f * k), androidx.compose.ui.geometry.CornerRadius(7f * k))
            drawRoundRect(Color(0xFFFFFFFF).copy(alpha = 0.55f), p(100f, 138f), Size(12f * k, 6f * k), androidx.compose.ui.geometry.CornerRadius(3f * k))
            drawRoundRect(Color(0xFFE53935), p(146f, 140f), Size(16f * k, 34f * k), androidx.compose.ui.geometry.CornerRadius(6f * k))
        }
        PuzikCostume.GOGGLES -> {
            drawLine(Color(0xFF5D4037), p(78f, 100f), p(178f, 100f), 7f * k)
            for (x in listOf(104f, 152f)) {
                drawCircle(Color(0xFF6EC6FF).copy(alpha = 0.28f), 19f * k, p(x, 100f))
                drawCircle(Color(0xFFFF8F00), 19f * k, p(x, 100f), style = Stroke(5f * k))
            }
            drawLine(Color(0xFFFF8F00), p(121f, 100f), p(135f, 100f), 5f * k)
        }
        PuzikCostume.CROWN -> {
            val path = Path().apply {
                moveTo(100f * k, 70f * k); lineTo(100f * k, 44f * k); lineTo(114f * k, 58f * k)
                lineTo(128f * k, 36f * k); lineTo(142f * k, 58f * k); lineTo(156f * k, 44f * k); lineTo(156f * k, 70f * k); close()
            }
            drawPath(path, Color(0xFFFFC107))
            drawPath(path, Color(0xFFB8860B), style = Stroke(3f * k))
            drawCircle(Color(0xFFE53935), 4f * k, p(128f, 58f))
        }
        PuzikCostume.WIZARD -> {
            rotate(8f, p(128f, 70f)) {
                val hat = Path().apply {
                    moveTo(96f * k, 74f * k); lineTo(150f * k, 74f * k); lineTo(130f * k, 6f * k); close()
                }
                drawPath(hat, Color(0xFF6A3FC4))
                drawOval(Color(0xFF4F2D9B), p(80f, 68f), Size(96f * k, 14f * k))
                drawCircle(Color(0xFFFFE066), 6f * k, p(126f, 44f))
                drawCircle(Color(0xFFFFE066), 3.5f * k, p(138f, 62f))
            }
        }
        PuzikCostume.ASTRO -> {
            drawCircle(Color.White.copy(alpha = 0.16f), 64f * k, p(128f, 102f))
            drawCircle(Color.White.copy(alpha = 0.85f), 64f * k, p(128f, 102f), style = Stroke(5f * k))
            drawArc(
                Color.White.copy(alpha = 0.8f), 200f, 40f, false,
                p(84f, 58f), Size(88f * k, 88f * k), style = Stroke(6f * k, cap = androidx.compose.ui.graphics.StrokeCap.Round)
            )
            drawRoundRect(Color(0xFFECEFF1), p(82f, 140f), Size(92f * k, 14f * k), androidx.compose.ui.geometry.CornerRadius(7f * k))
        }
    }
}
