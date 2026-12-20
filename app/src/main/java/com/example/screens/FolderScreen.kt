package com.example.screens

import com.example.R
import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.shared.*
import com.example.shared.i18n.Text

/** Шесть «миров» главного экрана: игры сгруппированы по тому, что делает ребёнок. */
enum class FolderType {
    ADVENTURE, SHOOTING, CREATIVE, HOME, NATURE, CALM
}

/** Рисованные значки миров и разделов: одинаковы на всех телефонах, в отличие от эмодзи. */
enum class WorldGlyph { MAP, TARGET, PALETTE, PAN, BASKET, PAW, BUBBLES, STAR }

/** Как мир выглядит на главном экране и в шапке папки. */
data class FolderInfo(val title: String, val icon: WorldGlyph, val color: Color)

val FOLDER_INFO: Map<FolderType, FolderInfo> = mapOf(
    FolderType.ADVENTURE to FolderInfo("Приключения", WorldGlyph.MAP, IslandGreen),
    FolderType.SHOOTING to FolderInfo("Меткость", WorldGlyph.TARGET, IslandOrange),
    FolderType.CREATIVE to FolderInfo("Творчество", WorldGlyph.PALETTE, IslandPink),
    FolderType.HOME to FolderInfo("Дом и кухня", WorldGlyph.PAN, IslandYellow),
    FolderType.NATURE to FolderInfo("Зверята", WorldGlyph.PAW, IslandTeal),
    FolderType.CALM to FolderInfo("Антистресс", WorldGlyph.BUBBLES, IslandPurple)
)

data class FolderItem(
    val title: String,
    val pageIndex: Int,
    val color: Color,
    /** Картинка комнаты; null не должно быть — за этим следит RoomCardImagesTest. */
    val iconRes: Int? = null
)

/** Раздел внутри мира: игры одного жанра лежат рядом под общим заголовком. */
data class FolderSection(
    val title: String,
    val icon: WorldGlyph,
    val color: Color,
    val items: List<FolderItem>
)


/**
 * Единый источник правды: какие игры лежат в каких мирах и разделах.
 * Индексы 25 («Кто в коробке?») и 45 («Гардероб героев») выведены из использования: их здесь нет и быть не должно.
 */
val FOLDER_SECTIONS: Map<FolderType, List<FolderSection>> = mapOf(
    FolderType.ADVENTURE to listOf(
        FolderSection("Приключения", WorldGlyph.MAP, IslandGreen, listOf(
            FolderItem("Зелик: Приключение", 28, ColorGreen, R.drawable.room_28),
            FolderItem("Комната Зелика", 27, ColorGreen, R.drawable.room_27),
            FolderItem("Монстрики и забег", 32, ColorOrange, R.drawable.room_32),
            FolderItem("Бешеный Дамплинг 67", 5, ColorYellow, R.drawable.room_5),
            FolderItem("Жадная акула", 35, ColorBlue, R.drawable.room_35),
            FolderItem("Птичка-летунья", 44, ColorGreen, R.drawable.room_44),
            FolderItem("Ракетный робот", 50, ColorBlue, R.drawable.room_50),
            FolderItem("Лодка Пузика", 57, ColorBlue, R.drawable.room_57),
            FolderItem("Гипертрасса", 52, ColorPurple, R.drawable.room_52)
        ))
    ),
    FolderType.SHOOTING to listOf(
        FolderSection("Меткость", WorldGlyph.TARGET, IslandOrange, listOf(
            FolderItem("Тир", 31, ColorOrange, R.drawable.room_31),
            FolderItem("Лук", 4, ColorPink, R.drawable.room_4),
            FolderItem("Шарики", 7, ColorBlue, R.drawable.room_7),
            FolderItem("Пинбол", 12, ColorYellow, R.drawable.room_12),
            FolderItem("Пиньята с Конфетами", 17, ColorPink, R.drawable.room_17),
            FolderItem("Блок-пазл", 48, ColorBlue, R.drawable.room_48),
            FolderItem("Хваталка", 49, ColorPurple, R.drawable.room_49),
            FolderItem("Зелик-пожарный", 56, ColorOrange, R.drawable.room_56),
            FolderItem("Кубики-физика", 59, ColorYellow, R.drawable.room_59)
        ))
    ),
    FolderType.CREATIVE to listOf(
        FolderSection("Творчество", WorldGlyph.PALETTE, IslandPink, listOf(
            FolderItem("Рисование", 9, ColorGreen, R.drawable.room_9),
            FolderItem("Кинетический песок", 22, ColorOrange, R.drawable.room_22),
            FolderItem("Песочница с формочками", 40, ColorYellow, R.drawable.room_40),
            FolderItem("Фигурки-окошки", 26, ColorGreen, R.drawable.room_26),
            FolderItem("Сундучки-сюрпризы", 46, ColorOrange, R.drawable.room_46),
            FolderItem("Бусинки-зеркало", 55, ColorPink, R.drawable.room_55)
        ))
    ),
    FolderType.HOME to listOf(
        FolderSection("Кухня", WorldGlyph.PAN, IslandPurple, listOf(
            FolderItem("Кормление", 1, ColorPink, R.drawable.room_1),
            FolderItem("Кастрюля чудес", 37, ColorOrange, R.drawable.room_37),
            FolderItem("Нарезка овощей", 36, ColorGreen, R.drawable.room_36),
            FolderItem("Сыпучести", 6, ColorYellow, R.drawable.room_6),
            FolderItem("Поваренок", 51, ColorPink, R.drawable.room_51)
        )),
        FolderSection("Хозяйство и магазин", WorldGlyph.BASKET, IslandBlue, listOf(
            FolderItem("Пузырьковая стиралка", 38, ColorBlue, R.drawable.room_38),
            FolderItem("Автомойка для игрушек", 41, ColorOrange, R.drawable.room_41),
            FolderItem("Магазин пельменей", 42, ColorPink, R.drawable.room_42)
        ))
    ),
    FolderType.NATURE to listOf(
        FolderSection("Зверята", WorldGlyph.PAW, IslandTeal, listOf(
            FolderItem("Зверята", 0, ColorPurple, R.drawable.room_0),
            FolderItem("Пушистики", 47, ColorPink, R.drawable.room_47),
            FolderItem("Аквариум", 30, ColorBlue, R.drawable.room_30),
            FolderItem("Дождик", 24, ColorBlue, R.drawable.room_24),
            FolderItem("Погодная комната", 43, ColorBlue, R.drawable.room_43),
            FolderItem("Лягушка и комарики", 53, ColorGreen, R.drawable.room_53)
        ))
    ),
    FolderType.CALM to listOf(
        FolderSection("Антистресс", WorldGlyph.BUBBLES, IslandPurple, listOf(
            FolderItem("Смешинки", 21, ColorYellow, R.drawable.room_21),
            FolderItem("Детский телефончик", 23, ColorPink, R.drawable.room_23),
            FolderItem("Кнопочная радость", 34, ColorPink, R.drawable.room_34),
            FolderItem("Поп-ит Антистресс", 16, ColorPurple, R.drawable.room_16),
            FolderItem("Пузырчатая пленка", 20, ColorBlue, R.drawable.room_20),
            FolderItem("Бизиборд", 10, ColorGreen, R.drawable.room_10),
            FolderItem("Музыкальная колыбелька", 39, ColorPurple, R.drawable.room_39),
            FolderItem("Ксилофон и арфа", 54, ColorOrange, R.drawable.room_54),
            FolderItem("Созвездия", 58, ColorPurple, R.drawable.room_58),
            FolderItem("Распутай провода", 60, ColorOrange, R.drawable.room_60)
        ))
    )
)

val FOLDER_ITEMS: Map<FolderType, List<FolderItem>> =
    FOLDER_SECTIONS.mapValues { (_, secs) -> secs.flatMap { it.items } }

/** Секции мира только с теми играми, которые доступны; пустые секции скрыты (ребёнок не видит «закрытого»). */
fun visibleSections(folderType: FolderType, canPlay: (Int) -> Boolean): List<FolderSection> =
    FOLDER_SECTIONS.getValue(folderType)
        .map { sec -> sec.copy(items = sec.items.filter { canPlay(it.pageIndex) }) }
        .filter { it.items.isNotEmpty() }

/** Миры, в которых есть хотя бы одна доступная игра (порядок — как на главном экране). */
fun visibleWorlds(canPlay: (Int) -> Boolean): List<FolderType> =
    FolderType.values().filter { visibleSections(it, canPlay).isNotEmpty() }

/** В каком мире лежит игра с этим индексом (null — игры нет в каталоге). */
fun folderTypeForPage(pageIndex: Int): FolderType? =
    FOLDER_ITEMS.entries.firstOrNull { (_, list) -> list.any { it.pageIndex == pageIndex } }?.key

@Composable
fun FolderScreen(
    modifier: Modifier = Modifier,
    title: String,
    folderType: FolderType,
    onNavigateToGame: (Int, String) -> Unit,
    onGoBack: () -> Unit,
    soundManager: SoundManager,
    haptics: Haptics = rememberHaptics(),
    canPlay: (Int) -> Boolean = { true },
    // Состояние прокрутки приходит снаружи: экран мира пересоздаётся при входе в игру и обратно,
    // а позиция должна остаться (раньше список возвращался в самое начало).
    gridState: LazyGridState = rememberLazyGridState()
) {
    val sections = remember(folderType, canPlay) { visibleSections(folderType, canPlay) }
    val info = FOLDER_INFO.getValue(folderType)
    val count = sections.sumOf { it.items.size }

    Box(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        PlayBackdrop(Modifier.matchParentSize(), tint = info.color)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Шапка: «домой» и баннер мира цвета этого мира
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                HomeButton(
                    modifier = Modifier.size(72.dp),
                    size = 72.dp,
                    haptics = haptics,
                    onClick = {
                        soundManager.play("transition")
                        onGoBack()
                    }
                )
                Spacer(modifier = Modifier.width(14.dp))
                WorldBanner(info, count, Modifier.weight(1f))
            }

            LazyVerticalGrid(
                state = gridState,
                columns = GridCells.Fixed(2),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                sections.forEachIndexed { si, sec ->
                    val base = sections.take(si).sumOf { it.items.size }
                    if (sections.size > 1) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            SectionHeader(sec)
                        }
                    }
                    itemsIndexed(sec.items) { i, item ->
                        val idx = base + i
                        FolderGameCard(
                            item = item,
                            phaseOffset = idx * 200,
                            soundManager = soundManager,
                            haptics = haptics,
                            onClick = { onNavigateToGame(item.pageIndex, item.title) }
                        )
                    }
                }
                item(span = { GridItemSpan(maxLineSpan) }) { Spacer(Modifier.height(12.dp)) }
            }
        }
    }
}

/** Значок мира/раздела в заданном размере. */
@Composable
fun WorldGlyphIcon(kind: WorldGlyph, size: Dp, modifier: Modifier = Modifier) {
    Canvas(modifier.size(size)) { drawWorldGlyph(kind, this.size.width / 2f, this.size.height / 2f, this.size.minDimension) }
}

private fun DrawScope.drawWorldGlyph(kind: WorldGlyph, cx: Float, cy: Float, sz: Float) {
    val ink = ColorInk
    val sw = sz * 0.055f
    withTransform({ translate(cx, cy); scale(sz / 100f, sz / 100f, Offset.Zero) }) {
        when (kind) {
            WorldGlyph.MAP -> {
                val left = Path().apply { moveTo(-44f, -26f); lineTo(-16f, -34f); lineTo(-16f, 30f); lineTo(-44f, 38f); close() }
                val mid = Path().apply { moveTo(-16f, -34f); lineTo(16f, -26f); lineTo(16f, 38f); lineTo(-16f, 30f); close() }
                val right = Path().apply { moveTo(16f, -26f); lineTo(44f, -34f); lineTo(44f, 30f); lineTo(16f, 38f); close() }
                drawPath(left, Color(0xFFD9F2C4)); drawPath(mid, Color(0xFFBEE7A0)); drawPath(right, Color(0xFFA5DE86))
                for (panel in listOf(left, mid, right)) drawPath(panel, ink, style = Stroke(sw, join = androidx.compose.ui.graphics.StrokeJoin.Round))
                drawCircle(Color(0xFFE5566D), 7f, Offset(4f, 2f))
                drawLine(ink, Offset(-2f, -12f), Offset(10f, 4f), sw * 0.9f, StrokeCap.Round)
            }
            WorldGlyph.TARGET -> {
                drawCircle(Color(0xFFE53935), 42f, Offset.Zero)
                drawCircle(Color(0xFFFFF3E0), 30f, Offset.Zero)
                drawCircle(Color(0xFFE53935), 18f, Offset.Zero)
                drawCircle(Color(0xFFFFF3E0), 7f, Offset.Zero)
                drawCircle(ink, 42f, Offset.Zero, style = Stroke(sw))
                drawLine(ink, Offset(0f, -50f), Offset(0f, -36f), sw * 1.2f, StrokeCap.Round)
                drawLine(ink, Offset(0f, 36f), Offset(0f, 50f), sw * 1.2f, StrokeCap.Round)
                drawLine(ink, Offset(-50f, 0f), Offset(-36f, 0f), sw * 1.2f, StrokeCap.Round)
                drawLine(ink, Offset(36f, 0f), Offset(50f, 0f), sw * 1.2f, StrokeCap.Round)
            }
            WorldGlyph.PALETTE -> {
                val body = Path().apply {
                    moveTo(-40f, 4f)
                    quadraticTo(-40f, -38f, 2f, -40f)
                    quadraticTo(44f, -40f, 42f, -2f)
                    quadraticTo(42f, 18f, 22f, 22f)
                    quadraticTo(8f, 24f, 2f, 34f)
                    quadraticTo(-6f, 46f, -22f, 38f)
                    quadraticTo(-40f, 30f, -40f, 4f)
                    close()
                }
                drawPath(body, Color(0xFFFFF3E0)); drawPath(body, ink, style = Stroke(sw, join = androidx.compose.ui.graphics.StrokeJoin.Round))
                drawCircle(Color(0xFFE53935), 9f, Offset(-16f, -18f))
                drawCircle(Color(0xFF43A047), 9f, Offset(10f, -22f))
                drawCircle(Color(0xFF1E88E5), 9f, Offset(24f, -4f))
                drawCircle(Color(0xFFFFB300), 8f, Offset(-20f, 10f))
                drawCircle(Color.White, 8f, Offset(4f, 8f)); drawCircle(ink, 8f, Offset(4f, 8f), style = Stroke(sw * 0.8f))
            }
            WorldGlyph.PAN -> {
                drawCircle(Color(0xFF546E7A), 32f, Offset(-6f, 4f))
                drawCircle(Color(0xFF90A4AE), 24f, Offset(-6f, 4f))
                drawCircle(ink, 32f, Offset(-6f, 4f), style = Stroke(sw))
                drawLine(ink, Offset(24f, -6f), Offset(48f, -22f), sw * 2.4f, StrokeCap.Round)
                drawCircle(Color(0xFFFFD54F), 9f, Offset(-6f, 2f))
                drawArc(Color.White.copy(alpha = 0.75f), 200f, 90f, false, Offset(-26f, -18f), Size(40f, 40f), style = Stroke(sw * 0.8f, cap = StrokeCap.Round))
            }
            WorldGlyph.BASKET -> {
                val body = Path().apply { moveTo(-40f, -10f); lineTo(40f, -10f); lineTo(28f, 40f); lineTo(-28f, 40f); close() }
                drawPath(body, Color(0xFFD7A86E)); drawPath(body, ink, style = Stroke(sw, join = androidx.compose.ui.graphics.StrokeJoin.Round))
                drawArc(ink, 180f, 180f, false, Offset(-26f, -44f), Size(52f, 44f), style = Stroke(sw, cap = StrokeCap.Round))
                drawLine(Color(0xFFB07B4F), Offset(-30f, 6f), Offset(30f, 6f), sw * 0.8f)
                drawLine(Color(0xFFB07B4F), Offset(-24f, 22f), Offset(24f, 22f), sw * 0.8f)
                drawLine(Color(0xFFB07B4F), Offset(-16f, -10f), Offset(-8f, 40f), sw * 0.6f)
                drawLine(Color(0xFFB07B4F), Offset(16f, -10f), Offset(8f, 40f), sw * 0.6f)
            }
            WorldGlyph.PAW -> {
                drawOval(Color(0xFF8D6E63), Offset(-26f, 2f), Size(52f, 40f))
                for (fx in listOf(-32f, -12f, 12f, 32f)) {
                    drawOval(Color(0xFF8D6E63), Offset(fx - 8f, -38f), Size(16f, 26f))
                }
                drawOval(ink, Offset(-26f, 2f), Size(52f, 40f), style = Stroke(sw))
            }
            WorldGlyph.BUBBLES -> {
                drawCircle(Color(0xFF81D4FA), 26f, Offset(-14f, 8f))
                drawCircle(Color(0xFFCE93D8), 18f, Offset(22f, -14f))
                drawCircle(Color(0xFFFFF176), 12f, Offset(16f, 26f))
                drawCircle(Color.White.copy(alpha = 0.85f), 7f, Offset(-22f, -2f))
                drawCircle(Color.White.copy(alpha = 0.7f), 5f, Offset(26f, -20f))
                drawCircle(ink, 26f, Offset(-14f, 8f), style = Stroke(sw * 0.8f))
                drawCircle(ink, 18f, Offset(22f, -14f), style = Stroke(sw * 0.8f))
            }
            WorldGlyph.STAR -> {
                val star = Path()
                for (i in 0 until 10) {
                    val r = if (i % 2 == 0) 44f else 19f
                    val a = (-90f + i * 36f) * (Math.PI.toFloat() / 180f)
                    val x = kotlin.math.cos(a) * r
                    val y = kotlin.math.sin(a) * r
                    if (i == 0) star.moveTo(x, y) else star.lineTo(x, y)
                }
                star.close()
                drawPath(star, Color(0xFFFFD54F))
                drawPath(star, ink, style = Stroke(sw, cap = StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round))
            }
        }
    }
}

/** Баннер мира: крупный значок, название и сколько игр внутри. */
@Composable
fun WorldBanner(info: FolderInfo, count: Int, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(28.dp)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .height(72.dp)
            .background(Brush.verticalGradient(listOf(lerp(info.color, Color.White, 0.45f), info.color)), shape)
            .border(BorderStroke(3.dp, ColorInk), shape)
            .padding(horizontal = 14.dp)
    ) {
        WorldGlyphIcon(info.icon, 40.dp)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(info.title, fontSize = 22.sp, fontWeight = FontWeight.Black, color = ColorInk, maxLines = 1)
            Text("игр: $count", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = ColorInk.copy(alpha = 0.9f))
        }
    }
}

@Composable
private fun SectionHeader(sec: FolderSection) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .background(sec.color, SwallowtailShape())
                .border(BorderStroke(2.5.dp, ColorInk), SwallowtailShape())
                .padding(start = 22.dp, end = 22.dp, top = 6.dp, bottom = 6.dp)
        ) {
            WorldGlyphIcon(sec.icon, 24.dp)
            Spacer(Modifier.width(8.dp))
            Text(sec.title, fontSize = 17.sp, fontWeight = FontWeight.Black, color = ColorInk)
        }
        Spacer(Modifier.width(10.dp))
        Box(
            Modifier
                .weight(1f)
                .height(4.dp)
                .background(sec.color.copy(alpha = 0.55f), RoundedCornerShape(2.dp))
        )
    }
}

@Composable
fun FolderGameCard(
    item: FolderItem,
    phaseOffset: Int,
    soundManager: SoundManager,
    haptics: Haptics,
    onClick: () -> Unit
) {
    CandyCard(
        modifier = Modifier
            .fillMaxWidth()
            .height(206.dp),
        title = item.title,
        iconRes = item.iconRes,
        cardColor = item.color,
        phaseOffset = phaseOffset,
        iconSize = 86.dp,
        titleSize = 16,
        soundManager = soundManager,
        haptics = haptics,
        onClick = onClick
    )
}
