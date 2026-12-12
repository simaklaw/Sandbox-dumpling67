package com.example.screens

import android.content.Context
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import com.example.shared.i18n.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.shared.*
import kotlin.math.PI
import kotlin.math.sin
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun HomeScreen(
    modifier: Modifier = Modifier,
    onNavigateToGame: (Int, String) -> Unit,
    onNavigateToFolder: (String, FolderType) -> Unit,
    onOpenSettings: () -> Unit,
    musicOn: Boolean = true,
    onToggleMusic: () -> Unit = {},
    soundManager: SoundManager,
    haptics: Haptics = rememberHaptics(),
    canPlay: (Int) -> Boolean = { true },
    onOpenMine: () -> Unit = {}
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val ageProfile = LocalAgeProfile.current

    // Preferences for first launch hint
    val prefs = remember { context.getSharedPreferences("playground_prefs", Context.MODE_PRIVATE) }
    var isFirstLaunch by remember { mutableStateOf(prefs.getBoolean("first_launch_step1", true)) }

    // Пузик-гид: при первом запуске зовёт к первому миру, потом появляется, если ребёнок долго ничего не трогает
    var touchStamp by remember { mutableIntStateOf(0) }
    var guideOn by remember { mutableStateOf(false) }
    var guideTarget by remember { mutableStateOf<Rect?>(null) }
    var rootOrigin by remember { mutableStateOf(Offset.Zero) }
    LaunchedEffect(if (isFirstLaunch) 0 else touchStamp, isFirstLaunch) {
        guideOn = false
        if (isFirstLaunch) {
            delay(1500L)
            guideOn = true
        } else {
            while (true) {
                delay(14000L)
                guideOn = true
                delay(9000L)
                guideOn = false
            }
        }
    }

    // Touch target audit trigger state (5s hold on logo)
    var showTouchAuditDialog by remember { mutableStateOf(false) }
    var isLogoPressed by remember { mutableStateOf(false) }

    LaunchedEffect(isLogoPressed) {
        if (isLogoPressed) {
            delay(5000L)
            if (isLogoPressed) {
                soundManager.play("chime")
                showTouchAuditDialog = true
                isLogoPressed = false
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .onGloballyPositioned { rootOrigin = it.positionInWindow() }
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val e = awaitPointerEvent(PointerEventPass.Initial)
                        if (e.changes.any { it.pressed }) touchStamp++
                    }
                }
            }
    ) {
        HomeBackdrop(Modifier.matchParentSize())
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Header Row: App logo/title & settings gear
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Large child-friendly app logo / text (5s hold opens touch target audit)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f).then(
                        if (com.example.BuildConfig.DEBUG) Modifier.pointerInput(Unit) {
                            detectTapGestures(
                                onPress = {
                                    isLogoPressed = true
                                    tryAwaitRelease()
                                    isLogoPressed = false
                                }
                            )
                        } else Modifier
                    )
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .padding(end = 8.dp)
                            .size(50.dp)
                            .background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Color(0xFFFFF1C8), ColorYellow)), CircleShape)
                            .border(BorderStroke(2.5.dp, ColorInk), CircleShape)
                            .clip(CircleShape)
                    ) { ZelikBadge(Modifier.fillMaxSize()) }
                    Text(
                        text = "Детская площадка",
                        fontSize = 22.sp,
                        lineHeight = 24.sp,
                        maxLines = 2,
                        modifier = Modifier.weight(1f, fill = false).padding(end = 8.dp),
                        color = Color(0xFFFFF4DC),
                        fontWeight = FontWeight.Black,
                        style = PlayTypography.titleLarge.copy(shadow = androidx.compose.ui.graphics.Shadow(IslandShadow.copy(alpha = 0.55f), Offset(0f, 4f), 8f))
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.wrapContentWidth()) {
                    // 🎵 Фоновая музыка вкл/выкл
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .border(BorderStroke(2.5.dp, ColorInk), CircleShape)
                            .clip(CircleShape)
                            .background(if (musicOn) Color(0xFFFFF8E1) else Color(0xFFE0E0E0))
                            .clickable { onToggleMusic() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (musicOn) TablerIcons.Music else TablerIcons.MusicOff,
                            contentDescription = com.example.shared.i18n.tr("Музыка"),
                            tint = ColorInk,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                    // 🌐 Язык RU / EN
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .border(BorderStroke(2.5.dp, ColorInk), CircleShape)
                            .clip(CircleShape)
                            .background(Color(0xFFE3F2FD))
                            .clickable {
                                com.example.shared.i18n.I18n.setLang(context, if (com.example.shared.i18n.I18n.isEnglish) "ru" else "en")
                                soundManager.preloadSpeech()
                                soundManager.play("pop")
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        androidx.compose.material3.Text(text = if (com.example.shared.i18n.I18n.isEnglish) "EN" else "RU", fontSize = 16.sp, fontWeight = FontWeight.Black, color = ColorInk)
                    }
                }
            }

            val canPlayNow = canPlay
            val worlds = remember(canPlayNow) { visibleWorlds(canPlayNow) }

            // Праздничная гирлянда вместо полоски «Продолжить»
            Bunting(Modifier.fillMaxWidth().height(34.dp).padding(bottom = 8.dp))

            // Шесть миров 2×3: большие тайлы, внутри видно, какие игры там живут
            BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
                val rows = (worlds.size + 1) / 2
                val gap = 14.dp
                val tileH = (maxHeight - gap * (rows - 1)) / rows.coerceAtLeast(1)
                val showPeek = tileH >= 150.dp
                Column(verticalArrangement = Arrangement.spacedBy(gap), modifier = Modifier.fillMaxSize()) {
                    worlds.chunked(2).forEachIndexed { ri, pair ->
                        Row(modifier = Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(gap)) {
                            pair.forEachIndexed { ci, type ->
                                val info = FOLDER_INFO.getValue(type)
                                val games = visibleSections(type, canPlayNow).flatMap { it.items }
                                CandyCard(
                                    modifier = Modifier.weight(1f).fillMaxHeight().testTag("world_${type.name.lowercase()}")
                                        .then(if (ri == 0 && ci == 0) Modifier.onGloballyPositioned { guideTarget = it.boundsInWindow() } else Modifier),
                                    title = info.title,
                                    icon = info.icon,
                                    cardColor = info.color,
                                    phaseOffset = (ri * 2 + ci) * 220,
                                    collage = games.mapNotNull { it.iconRes }.take(3),
                                    iconSize = if (showPeek) 64.dp else 50.dp,
                                    titleSize = if (com.example.shared.i18n.tr(info.title).length > 12) 16 else 19,
                                    badge = games.size.toString(),
                                    soundManager = soundManager,
                                    haptics = haptics,
                                    onClick = {
                                        if (isFirstLaunch) {
                                            prefs.edit().putBoolean("first_launch_step1", false).apply()
                                            isFirstLaunch = false
                                        }
                                        onNavigateToFolder(info.title, type)
                                    }
                                )
                            }
                            if (pair.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }

            // Нижняя полоса: «Моё» (коллекции и награды) и вход для родителей
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MineButton(
                    modifier = Modifier.weight(1f),
                    soundManager = soundManager,
                    haptics = haptics,
                    onClick = onOpenMine
                )
                ParentGearButton(
                    showLabel = true,
                    onTrigger = onOpenSettings,
                    soundManager = soundManager,
                    haptics = haptics
                )
            }
        }

        // Пузик-гид (вместо руки-подсказки): стоит у угла первого мира, машет и показывает на него
        val gt = guideTarget
        if (guideOn && gt != null) {
            PuzikGuide(
                target = gt.translate(-rootOrigin.x, -rootOrigin.y),
                onTap = { soundManager.play("chime") }
            )
        }

        if (showTouchAuditDialog) {
            com.example.ui.components.TouchTargetAuditDialog(
                ageProfile = ageProfile,
                onDismiss = { showTouchAuditDialog = false }
            )
        }
    }
}

/** Пузик у правого нижнего угла [target]: машет, потом показывает на плитку; нажатие — радуется. Рамка вокруг плитки мягко пульсирует. */
@Composable
private fun PuzikGuide(target: Rect, onTap: () -> Unit) {
    val density = LocalDensity.current
    val size = 124.dp
    val sizePx = with(density) { size.toPx() }
    var joy by remember { mutableStateOf(false) }
    var pointing by remember { mutableStateOf(false) }
    LaunchedEffect(joy) {
        if (joy) { delay(1400L); joy = false }
    }
    LaunchedEffect(Unit) {
        while (true) {
            pointing = false
            delay(3200L)
            pointing = true
            delay(2200L)
        }
    }
    val pulse by rememberInfiniteTransition(label = "guidePulse").animateFloat(
        0f, 1f, infiniteRepeatable(tween(1100, easing = LinearEasing), RepeatMode.Reverse), label = "pulse"
    )
    Box(Modifier.fillMaxSize()) {
        Canvas(Modifier.fillMaxSize()) {
            val grow = 4f + 6f * pulse
            drawRoundRect(
                Color(0xFFFFE066).copy(alpha = 0.35f + 0.4f * pulse),
                topLeft = Offset(target.left - grow, target.top - grow),
                size = androidx.compose.ui.geometry.Size(target.width + 2 * grow, target.height + 2 * grow),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(34f),
                style = Stroke(5f * density.density)
            )
        }
        Box(
            Modifier
                .offset { androidx.compose.ui.unit.IntOffset((target.right - sizePx * 0.95f).toInt(), (target.bottom - sizePx * 0.9f).toInt()) }
                .size(size)
                .clickable(indication = null, interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }) {
                    joy = true
                    onTap()
                }
                .testTag("puzik_guide")
        ) {
            PuzikSprite(
                pose = when {
                    joy -> PuzikPose.JOY
                    pointing -> PuzikPose.POINT_LEFT
                    else -> PuzikPose.WAVE
                },
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

/**
 * Кнопка «Для родителей»: открывает родительский замок (задача в `ParentLockDialog`, её показывает `MainActivity`).
 * Сама кнопка ничего не защищает: малыш может её нажать, но задачу не решит.
 */
@Composable
fun ParentGearButton(
    modifier: Modifier = Modifier,
    showLabel: Boolean = false,
    onTrigger: () -> Unit,
    soundManager: SoundManager,
    haptics: Haptics
) {
    val shape = if (showLabel) androidx.compose.foundation.shape.RoundedCornerShape(24.dp) else CircleShape
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .then(if (showLabel) Modifier.height(48.dp).widthIn(min = 56.dp) else Modifier.size(56.dp))
            .border(BorderStroke(3.dp, ColorInk), shape)
            .background(if (showLabel) ColorYellow else ColorBgSoft, shape)
            .clip(shape)
            .clickable {
                haptics.vibrateShort()
                soundManager.play("tap")
                onTrigger()
            }
            .testTag("parent_settings_gear_btn")
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = if (showLabel) 16.dp else 0.dp)) {
            Icon(
                imageVector = TablerIcons.Settings,
                contentDescription = com.example.shared.i18n.tr("Родителям"),
                tint = ColorInk,
                modifier = Modifier.size(if (showLabel) 26.dp else 32.dp)
            )
            if (showLabel) {
                Text(
                    text = "Для родителей",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Black,
                    color = ColorInk,
                    modifier = Modifier.padding(start = 8.dp)
                )
            }
        }
    }
}

@Composable
fun HomeScreenCard(
    modifier: Modifier = Modifier,
    title: String,
    icon: String,
    cardColor: Color,
    phaseOffset: Int,
    soundManager: SoundManager,
    haptics: Haptics,
    onClick: () -> Unit
) {
    CandyCard(
        modifier = modifier.fillMaxSize(),
        title = title,
        icon = icon,
        cardColor = cardColor,
        phaseOffset = phaseOffset,
        iconSize = 58.dp,
        titleSize = 20,
        soundManager = soundManager,
        haptics = haptics,
        onClick = onClick
    )
}


/** Большая кнопка «Моё»: коллекция монстриков, стикеры, монетки. */
@Composable
private fun MineButton(modifier: Modifier, soundManager: SoundManager, haptics: Haptics, onClick: () -> Unit) {
    val shape = androidx.compose.foundation.shape.RoundedCornerShape(24.dp)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
        modifier = modifier
            .height(48.dp)
            .background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Color(0xFFFFE9A6), ColorYellow)), shape)
            .border(BorderStroke(3.dp, ColorInk), shape)
            .plasticineClickable(haptics = haptics) {
                soundManager.play("chime")
                onClick()
            }
            .testTag("mine_button")
    ) {
        Icon(TablerIcons.Star, contentDescription = null, tint = Color.Unspecified, modifier = Modifier.size(28.dp))
        Spacer(Modifier.width(8.dp))
        Text("Моё", fontSize = 20.sp, fontWeight = FontWeight.Black, color = ColorInk)
    }
}

/** Логотип-значок: мордочка Зелика из спрайта заставки (кадр после приземления). */
@Composable
private fun ZelikBadge(modifier: Modifier) {
    val sheet = ImageBitmap.imageResource(com.example.R.drawable.intro_alien_sheet)
    Canvas(modifier) {
        val cell = 320
        val frame = 14
        val s = size.minDimension * 1.35f // обрезаем по кругу: лицо крупнее
        drawImage(
            image = sheet,
            srcOffset = androidx.compose.ui.unit.IntOffset((frame % 6) * cell + 40, (frame / 6) * cell + 8),
            srcSize = androidx.compose.ui.unit.IntSize(cell - 80, cell - 80),
            dstOffset = androidx.compose.ui.unit.IntOffset(((size.width - s) / 2f).toInt(), ((size.height - s) / 2f + size.height * 0.12f).toInt()),
            dstSize = androidx.compose.ui.unit.IntSize(s.toInt(), s.toInt()),
            filterQuality = androidx.compose.ui.graphics.FilterQuality.High
        )
    }
}

/** Гирлянда флажков под заголовком: провисает дугой и слегка покачивается. */
@Composable
private fun Bunting(modifier: Modifier) {
    val t by rememberInfiniteTransition(label = "bunting").animateFloat(
        0f, 1f, infiniteRepeatable(tween(5200, easing = LinearEasing), RepeatMode.Restart), label = "swing"
    )
    val colors = listOf(IslandPink, IslandYellow, IslandTeal, IslandPurple, IslandOrange, IslandBlue, IslandGreen)
    Canvas(modifier) {
        val w = size.width; val sag = size.height * 0.34f
        val flags = 15
        val rope = androidx.compose.ui.graphics.Path()
        fun ropeY(x: Float): Float { val u = x / w; return 3f + 4f * sag * u * (1f - u) }
        rope.moveTo(0f, ropeY(0f))
        for (i in 1..40) rope.lineTo(w * i / 40f, ropeY(w * i / 40f))
        drawPath(rope, IslandShadow.copy(alpha = 0.55f), style = Stroke(2f * density))
        for (i in 0 until flags) {
            val x = w * (i + 0.5f) / flags
            val fw = w / flags * 0.62f
            val fh = size.height * 0.52f
            val y = ropeY(x)
            val swing = sin((t * 2f * PI.toFloat()) + i * 0.7f) * 0.12f
            val tip = Offset(x + swing * fh, y + fh)
            val flag = androidx.compose.ui.graphics.Path().apply {
                moveTo(x - fw / 2f, y); lineTo(x + fw / 2f, y); lineTo(tip.x, tip.y); close()
            }
            drawPath(flag, colors[i % colors.size])
            drawPath(flag, Color.White.copy(alpha = 0.35f), style = Stroke(1.2f * density))
        }
    }
}
