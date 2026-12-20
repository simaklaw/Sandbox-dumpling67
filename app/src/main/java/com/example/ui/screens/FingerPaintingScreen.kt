package com.example.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.material3.Icon
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import com.example.shared.i18n.Text
import androidx.compose.runtime.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.audio.SoundEffectPlayer
import com.example.data.GameRepository
import com.example.shared.*
import com.example.shared.scene.*
import com.example.ui.components.CanvasBrushMode
import com.example.ui.components.StampKind
import com.example.ui.components.MultitouchRainbowCanvas
import com.example.ui.components.MultitouchStroke
import com.example.ui.components.StampElement
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.random.Random

val PAPER_COLORS = listOf(
    Color(0xFFFFFFFF), // White
    Color(0xFFFFF3B0), // Yellow
    Color(0xFFD6F0FF), // Light Blue
    Color(0xFFFFE0EE)  // Pink
)

val PALETTE_COLORS_8 = listOf(
    Color(0xFFFF1744), // Red
    Color(0xFFFF9100), // Orange
    Color(0xFFFFD600), // Yellow
    Color(0xFF00E676), // Green
    Color(0xFF00E5FF), // Cyan
    Color(0xFF2979FF), // Blue
    Color(0xFFD500F9), // Purple
    Color(0xFFFF4081)  // Pink
)

val FUN_STAMPS = listOf(StampKind.PAW, StampKind.STAR, StampKind.FLOWER, StampKind.DUCK, StampKind.DUMPLING, StampKind.CAT)

private val StampInk = Color(0xFF31343D)

@Composable
private fun FunStampIcon(kind: StampKind, modifier: Modifier = Modifier) {
    Canvas(modifier) { drawFunStamp(kind, size.width / 2f, size.height / 2f, size.minDimension) }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawFunStamp(kind: StampKind, cx: Float, cy: Float, sz: Float) {
    val ink = StampInk
    val sw = sz * 0.05f
    withTransform({ translate(cx, cy); scale(sz / 100f, sz / 100f, Offset.Zero) }) {
        when (kind) {
            StampKind.PAW -> {
                val c = Color(0xFF8D6E63)
                drawOval(c, Offset(-24f, 2f), Size(48f, 36f))
                for (fx in listOf(-32f, -12f, 12f, 32f)) drawOval(c, Offset(fx - 8f, -36f), Size(16f, 24f))
                drawOval(ink, Offset(-24f, 2f), Size(48f, 36f), style = androidx.compose.ui.graphics.drawscope.Stroke(sw))
            }
            StampKind.STAR -> {
                val star = androidx.compose.ui.graphics.Path()
                for (i in 0 until 10) {
                    val r = if (i % 2 == 0) 44f else 19f
                    val a = (-90 + i * 36) * (kotlin.math.PI.toFloat() / 180f)
                    val x = kotlin.math.cos(a) * r; val y = kotlin.math.sin(a) * r
                    if (i == 0) star.moveTo(x, y) else star.lineTo(x, y)
                }
                star.close()
                drawPath(star, Color(0xFFFFD54F)); drawPath(star, ink, style = androidx.compose.ui.graphics.drawscope.Stroke(sw, cap = androidx.compose.ui.graphics.StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round))
            }
            StampKind.FLOWER -> {
                for (i in 0 until 6) {
                    val a = i * 60 * (kotlin.math.PI.toFloat() / 180f)
                    drawCircle(Color(0xFFFF8FB3), 15f, Offset(kotlin.math.cos(a) * 22f, kotlin.math.sin(a) * 22f))
                    drawCircle(ink, 15f, Offset(kotlin.math.cos(a) * 22f, kotlin.math.sin(a) * 22f), style = androidx.compose.ui.graphics.drawscope.Stroke(sw * 0.7f))
                }
                drawCircle(Color(0xFFFFD54F), 13f, Offset(0f, 0f)); drawCircle(ink, 13f, Offset(0f, 0f), style = androidx.compose.ui.graphics.drawscope.Stroke(sw * 0.7f))
            }
            StampKind.DUCK -> {
                drawCircle(Color(0xFFFFD54F), 24f, Offset(-8f, 10f)); drawCircle(Color(0xFFFFD54F), 17f, Offset(18f, -12f))
                drawCircle(ink, 26f, Offset(0f, 2f), style = androidx.compose.ui.graphics.drawscope.Stroke(sw))
                drawOval(Color(0xFFFF8A3D), Offset(28f, -14f), Size(18f, 10f))
                drawCircle(Color.White, 5f, Offset(20f, -16f)); drawCircle(ink, 3.2f, Offset(21f, -16f))
            }
            StampKind.DUMPLING -> {
                val body = androidx.compose.ui.graphics.Path().apply {
                    moveTo(-40f, 20f); quadraticTo(-38f, -16f, -8f, -22f); quadraticTo(0f, -34f, 8f, -22f); quadraticTo(38f, -16f, 40f, 20f); quadraticTo(0f, 34f, -40f, 20f); close()
                }
                drawPath(body, Color(0xFFF3E2C7)); drawPath(body, ink, style = androidx.compose.ui.graphics.drawscope.Stroke(sw, cap = androidx.compose.ui.graphics.StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round))
                for (x in listOf(-22f, -9f, 4f, 18f)) drawLine(ink, Offset(x, -18f), Offset(x + 3f, -6f), sw * 0.6f, androidx.compose.ui.graphics.StrokeCap.Round)
            }
            StampKind.CAT -> {
                for (k in -1..1 step 2) {
                    val ear = androidx.compose.ui.graphics.Path().apply { moveTo(k * 28f - 11f, -14f); lineTo(k * 30f, -42f); lineTo(k * 9f, -26f); close() }
                    drawPath(ear, Color(0xFFFFB74D)); drawPath(ear, ink, style = androidx.compose.ui.graphics.drawscope.Stroke(sw, cap = androidx.compose.ui.graphics.StrokeCap.Round))
                }
                drawCircle(Color(0xFFFFB74D), 33f, Offset(0f, 8f)); drawCircle(ink, 33f, Offset(0f, 8f), style = androidx.compose.ui.graphics.drawscope.Stroke(sw))
                drawCircle(Color.White, 6f, Offset(-12f, 0f)); drawCircle(Color.White, 6f, Offset(12f, 0f))
                drawCircle(ink, 3.6f, Offset(-11f, 0f)); drawCircle(ink, 3.6f, Offset(13f, 0f))
                drawCircle(Color(0xFFFF8FB3), 4f, Offset(0f, 12f))
                drawArc(ink, 20f, 140f, false, Offset(-8f, 12f), Size(16f, 12f), style = androidx.compose.ui.graphics.drawscope.Stroke(sw * 0.7f, cap = androidx.compose.ui.graphics.StrokeCap.Round))
            }
        }
    }
}

data class SpongeBubble(
    val id: Long,
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    var size: Float,
    val color: Color
)

@Composable
fun FingerPaintingScreen(
    repository: GameRepository,
    soundPlayer: SoundEffectPlayer,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val soundManager = remember(soundPlayer) { SoundManager.getInstance(context, soundPlayer) }
    val haptics = rememberHaptics()
    val ageProfile = LocalAgeProfile.current
    val strokes = remember { mutableStateListOf<MultitouchStroke>() }
    val stamps = remember { mutableStateListOf<StampElement>() }
    val bubbles = remember { mutableStateListOf<SpongeBubble>() }
    val gameState by repository.gameState.collectAsStateWithLifecycle()

    val colors = PALETTE_COLORS_8

    var selectedColor by remember { mutableStateOf(colors[0]) }
    // OFF by default: Normal solid color line mode
    var isRainbowActive by remember { mutableStateOf(false) }
    var selectedBrushMode by remember { mutableStateOf(CanvasBrushMode.PASTEL_COLOR) }
    var selectedStamp by remember { mutableStateOf(FUN_STAMPS[0]) }
    var strokeWidth by remember { mutableFloatStateOf(24f) }
    var lastPaintTime by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var showIdleHint by remember { mutableStateOf(false) }
    var expanded by remember { mutableStateOf(false) }
    val dens = LocalDensity.current.density

    val coroutineScope = rememberCoroutineScope()
    val clearBounce = remember { Animatable(1f) }

    // Cleaning bubble particles loop
    LaunchedEffect(Unit) {
        while (isActive) {
            if (bubbles.isNotEmpty()) {
                for (i in bubbles.indices.reversed()) {
                    val b = bubbles[i]
                    b.x += b.vx
                    b.y += b.vy
                    b.size -= 0.6f
                    if (b.size <= 0f) {
                        bubbles.removeAt(i)
                    }
                }
                delay(16)
            } else {
                delay(150)
            }
        }
    }

    fun triggerClearCanvas() {
        soundManager.play("whoosh")
        soundManager.play("chime")
        haptics.vibrate(30)

        strokes.clear()
        stamps.clear()

        repeat(28) {
            bubbles.add(
                SpongeBubble(
                    id = System.nanoTime() + it,
                    x = Random.nextFloat() * 800f + 40f,
                    y = Random.nextFloat() * 1000f + 100f,
                    vx = (Random.nextFloat() - 0.5f) * 14f,
                    vy = -(Random.nextFloat() * 10f + 4f),
                    size = Random.nextFloat() * 24f + 16f,
                    color = PALETTE_COLORS_8.random().copy(alpha = 0.7f)
                )
            )
        }

        coroutineScope.launch {
            clearBounce.snapTo(0.92f)
            clearBounce.animateTo(1f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessLow))
        }
    }

    fun undoLastAction() {
        if (stamps.isNotEmpty() && (strokes.isEmpty() || stamps.last().id > strokes.last().id)) {
            stamps.removeAt(stamps.lastIndex)
        } else if (strokes.isNotEmpty()) {
            strokes.removeAt(strokes.lastIndex)
        }
        soundManager.play("pop")
        haptics.vibrateShort()
    }

    // Determine actual brush mode to pass to canvas
    val activeCanvasBrushMode = if (isRainbowActive) {
        CanvasBrushMode.RAINBOW_TRAIL
    } else {
        selectedBrushMode
    }

    var paperColorIndex by remember { mutableIntStateOf(0) }
    val currentPaperColor = PAPER_COLORS[paperColorIndex]

    val roomDecors = remember {
        listOf(
            DecorSpec(DecorKind.PLANT, 0.08f, 0.45f, 76f),
            DecorSpec(DecorKind.SUN, 0.90f, 0.12f, 72f, reaction = DecorReaction.SMILE),
            DecorSpec(DecorKind.STAR, 0.12f, 0.18f, 56f, reaction = DecorReaction.SPIN),
            DecorSpec(DecorKind.FLOWER, 0.92f, 0.45f, 60f),
            DecorSpec(DecorKind.BIRD, 0.90f, 0.28f, 58f),
            DecorSpec(DecorKind.FISH, 0.08f, 0.30f, 60f)
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("finger_painting_screen")
    ) {
        // 1. Vector 3-Layer Scene Background: ROOM
        SceneBackground(theme = SceneTheme.ROOM)

        // 2. Harmless room decor layer
        DecorLayer(items = roomDecors)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = if (expanded) 2.dp else 6.dp, vertical = if (expanded) 2.dp else 3.dp),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // TOP BAR: Home space, Paper Color Toggle, Clear Sponge & Undo Buttons
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Home button space (80 dp)
                    Spacer(modifier = Modifier.size(80.dp))

                    // Кнопка цвета бумаги
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(50.dp)
                            .border(BorderStroke(3.dp, ColorInk), ShapeButton)
                            .background(currentPaperColor, ShapeButton)
                            .clip(ShapeButton)
                            .plasticineClickable(haptics = haptics) {
                                paperColorIndex = (paperColorIndex + 1) % PAPER_COLORS.size
                                soundManager.play("pop")
                                haptics.vibrateShort()
                            }
                            .testTag("paper_color_button")
                    ) {
                        Canvas(Modifier.size(28.dp)) {
                            val w = size.width; val h = size.height
                            drawRoundRect(ColorInk, Offset(w*0.22f, h*0.12f), Size(w*0.56f, h*0.76f), androidx.compose.ui.geometry.CornerRadius(w*0.10f), style = androidx.compose.ui.graphics.drawscope.Stroke(w*0.09f))
                            drawLine(ColorInk, Offset(w*0.34f, h*0.40f), Offset(w*0.66f, h*0.40f), w*0.07f, androidx.compose.ui.graphics.StrokeCap.Round)
                            drawLine(ColorInk, Offset(w*0.34f, h*0.60f), Offset(w*0.60f, h*0.60f), w*0.07f, androidx.compose.ui.graphics.StrokeCap.Round)
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    // Undo button (72 dp target)
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(50.dp)
                            .border(BorderStroke(3.dp, ColorInk), ShapeButton)
                            .background(ColorWhite, ShapeButton)
                            .clip(ShapeButton)
                            .plasticineClickable(haptics = haptics) {
                                undoLastAction()
                            }
                    ) {
                        Canvas(Modifier.size(28.dp)) {
                            val w = size.width; val h = size.height
                            drawArc(ColorInk, -200f, 220f, false, Offset(w*0.28f, h*0.26f), Size(w*0.48f, h*0.48f), style = androidx.compose.ui.graphics.drawscope.Stroke(w*0.10f, cap = androidx.compose.ui.graphics.StrokeCap.Round))
                            val ah = androidx.compose.ui.graphics.Path().apply { moveTo(w*0.14f, h*0.42f); lineTo(w*0.34f, h*0.48f); lineTo(w*0.22f, h*0.66f); close() }
                            drawPath(ah, ColorInk)
                        }
                    }

                    // Увеличить / уменьшить окно рисования
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(50.dp)
                            .border(BorderStroke(3.dp, ColorInk), ShapeButton)
                            .background(if (expanded) ColorYellow else ColorWhite, ShapeButton)
                            .clip(ShapeButton)
                            .plasticineClickable(haptics = haptics) {
                                expanded = !expanded
                                soundManager.play("pop")
                            }
                            .testTag("expand_canvas_button")
                    ) {
                        Canvas(Modifier.size(28.dp)) {
                            val w = size.width; val h = size.height
                            val sw3 = w * 0.11f
                            if (expanded) {
                                drawLine(ColorInk, Offset(w*0.42f, h*0.42f), Offset(w*0.20f, h*0.20f), sw3, androidx.compose.ui.graphics.StrokeCap.Round)
                                drawLine(ColorInk, Offset(w*0.42f, h*0.42f), Offset(w*0.42f, h*0.20f), sw3, androidx.compose.ui.graphics.StrokeCap.Round)
                                drawLine(ColorInk, Offset(w*0.42f, h*0.42f), Offset(w*0.20f, h*0.42f), sw3, androidx.compose.ui.graphics.StrokeCap.Round)
                                drawLine(ColorInk, Offset(w*0.58f, h*0.58f), Offset(w*0.80f, h*0.80f), sw3, androidx.compose.ui.graphics.StrokeCap.Round)
                                drawLine(ColorInk, Offset(w*0.58f, h*0.58f), Offset(w*0.58f, h*0.80f), sw3, androidx.compose.ui.graphics.StrokeCap.Round)
                                drawLine(ColorInk, Offset(w*0.58f, h*0.58f), Offset(w*0.80f, h*0.58f), sw3, androidx.compose.ui.graphics.StrokeCap.Round)
                            } else {
                                drawRoundRect(ColorInk, Offset(w*0.20f, h*0.20f), Size(w*0.60f, h*0.60f), androidx.compose.ui.geometry.CornerRadius(w*0.12f), style = androidx.compose.ui.graphics.drawscope.Stroke(sw3))
                            }
                        }
                    }

                    // Clear Sponge button (72 dp target)
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(50.dp)
                            .border(BorderStroke(3.dp, ColorInk), ShapeButton)
                            .background(ColorYellow, ShapeButton)
                            .clip(ShapeButton)
                            .plasticineClickable(haptics = haptics) {
                                triggerClearCanvas()
                            }
                            .testTag("clear_canvas_button")
                    ) {
                        Canvas(Modifier.size(30.dp)) {
                            val w = size.width; val h = size.height
                            drawRoundRect(Color(0xFF8FE388), Offset(w*0.08f, h*0.18f), Size(w*0.84f, h*0.64f), androidx.compose.ui.geometry.CornerRadius(w*0.14f))
                            drawRoundRect(ColorInk, Offset(w*0.08f, h*0.18f), Size(w*0.84f, h*0.64f), androidx.compose.ui.geometry.CornerRadius(w*0.14f), style = androidx.compose.ui.graphics.drawscope.Stroke(w*0.08f))
                            drawCircle(Color.White.copy(alpha = 0.6f), w*0.06f, Offset(w*0.32f, h*0.42f)); drawCircle(Color.White.copy(alpha = 0.6f), w*0.05f, Offset(w*0.58f, h*0.58f)); drawCircle(Color.White.copy(alpha = 0.6f), w*0.04f, Offset(w*0.70f, h*0.36f))
                        }
                    }
                }
            }

            // CENTER: Canvas as Sheet of Paper with Yellow Plasticine Frame and 1° lively tilt
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .graphicsLayer { rotationZ = if (expanded) 0f else 1f }
                    .scale(clearBounce.value)
                    .clip(RoundedCornerShape(20.dp))
                    .background(currentPaperColor)
                    .border(4.dp, ColorYellow, RoundedCornerShape(20.dp))
                    .border(2.dp, ColorInk, RoundedCornerShape(20.dp))
            ) {
                MultitouchRainbowCanvas(
                    strokes = strokes,
                    stamps = stamps,
                    activeBrushMode = activeCanvasBrushMode,
                    selectedColor = selectedColor,
                    selectedStamp = selectedStamp,
                    strokeWidth = strokeWidth,
                    soundPlayer = soundPlayer,
                    onStrokeAdded = { repository.addCoins(1) },
                    palmRejectionEnabled = gameState.palmRejectionEnabled,
                    edgeMarginDp = gameState.palmRejectionMarginDp
                )

                // Render Stamps
                stamps.forEach { stamp ->
                    val stampDp = (stamp.size * 1.7f).coerceAtLeast(40f)
                    val halfDp = stampDp * 0.5f
                    FunStampIcon(
                        kind = stamp.kind,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(
                                start = (stamp.x / dens - halfDp).coerceAtLeast(0f).dp,
                                top = (stamp.y / dens - halfDp).coerceAtLeast(0f).dp
                            )
                            .size(stampDp.dp)
                            .graphicsLayer { rotationZ = stamp.rotation }
                    )
                }

                // Render Clear Sponge Bubbles
                Canvas(modifier = Modifier.fillMaxSize()) {
                    bubbles.forEach { b ->
                        drawCircle(
                            color = b.color,
                            radius = b.size,
                            center = Offset(b.x, b.y)
                        )
                        drawCircle(
                            color = Color.White.copy(alpha = 0.85f),
                            radius = b.size * 0.32f,
                            center = Offset(b.x - b.size * 0.3f, b.y - b.size * 0.3f)
                        )
                    }
                }
            }

            // BOTTOM CONTROL PANELS (Effects, Palette with Rainbow, Size Selector)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 2.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (expanded) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        colors.forEach { color ->
                            val isSel = selectedColor == color && !isRainbowActive
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .border(BorderStroke(if (isSel) 4.dp else 2.dp, if (isSel) ColorInk else Color.White), CircleShape)
                                    .background(color, CircleShape)
                                    .clip(CircleShape)
                                    .plasticineClickable(haptics = haptics) {
                                        selectedColor = color
                                        isRainbowActive = false
                                        if (selectedBrushMode == CanvasBrushMode.ANIMAL_STAMP) selectedBrushMode = CanvasBrushMode.PASTEL_COLOR
                                        soundManager.play("pop")
                                    }
                            )
                        }
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(40.dp)
                                .border(BorderStroke(if (isRainbowActive) 4.dp else 2.dp, if (isRainbowActive) ColorPurple else ColorInk), CircleShape)
                                .background(if (isRainbowActive) ColorWhite else ColorBgSoft, CircleShape)
                                .clip(CircleShape)
                                .plasticineClickable(haptics = haptics) {
                                    isRainbowActive = !isRainbowActive
                                    soundManager.play("magic")
                                }
                        ) { androidx.compose.material3.Icon(com.example.shared.TablerIcons.Rainbow, contentDescription = null, tint = androidx.compose.ui.graphics.Color(0xFFE91E63), modifier = Modifier.size(26.dp)) }
                    }
                } else {
                // Компактная панель: ряд 1 — кисти (или штампы) и размеры, ряд 2 — цвета и радуга
                val small = true
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (selectedBrushMode == CanvasBrushMode.ANIMAL_STAMP) {
                        FUN_STAMPS.forEach { stamp ->
                            val isSelected = selectedStamp == stamp
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(48.dp)
                                    .border(BorderStroke(if (isSelected) 3.5.dp else 2.dp, if (isSelected) ColorPink else ColorInk), CircleShape)
                                    .background(if (isSelected) ColorWhite else ColorBgSoft, CircleShape)
                                    .clip(CircleShape)
                                    .plasticineClickable(haptics = haptics) {
                                        selectedStamp = stamp
                                        soundManager.play("pop")
                                    }
                            ) { FunStampIcon(stamp, Modifier.size(30.dp)) }
                        }
                    } else {
                        val availableEffects = listOf(
                            CanvasBrushMode.PASTEL_COLOR,
                            CanvasBrushMode.NEON_GLOW,
                            CanvasBrushMode.MAGIC_BUBBLES,
                            CanvasBrushMode.ANIMAL_STAMP
                        )
                        availableEffects.forEach { mode ->
                            val isSelected = selectedBrushMode == mode && !isRainbowActive
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(if (small) 48.dp else 58.dp)
                                    .border(BorderStroke(if (isSelected) 3.5.dp else 2.dp, if (isSelected) ColorPurple else ColorInk), ShapeButton)
                                    .background(if (isSelected) ColorWhite else ColorBgSoft, ShapeButton)
                                    .clip(ShapeButton)
                                    .plasticineClickable(haptics = haptics) {
                                        selectedBrushMode = mode
                                        isRainbowActive = false
                                        soundManager.play("chime")
                                    }
                            ) {
                                when (mode) {
                                    CanvasBrushMode.ANIMAL_STAMP -> FunStampIcon(StampKind.PAW, Modifier.size(30.dp))
                                    CanvasBrushMode.NEON_GLOW -> Icon(TablerIcons.Sparkles, contentDescription = null, tint = Color(0xFFD500F9), modifier = Modifier.size(28.dp))
                                    CanvasBrushMode.MAGIC_BUBBLES -> Canvas(Modifier.size(28.dp)) {
                                        drawCircle(Color(0xFF81D4FA), size.minDimension * 0.34f, Offset(size.width * 0.38f, size.height * 0.42f))
                                        drawCircle(Color(0xFFFFF59D), size.minDimension * 0.22f, Offset(size.width * 0.68f, size.height * 0.30f))
                                        drawCircle(Color(0xFFCE93D8), size.minDimension * 0.16f, Offset(size.width * 0.62f, size.height * 0.68f))
                                    }
                                    else -> Canvas(Modifier.size(28.dp)) {
                                        val bw = size.width; val bh = size.height
                                        drawLine(Color(0xFF8D6E63), Offset(bw * 0.30f, bh * 0.86f), Offset(bw * 0.62f, bh * 0.30f), bw * 0.16f, androidx.compose.ui.graphics.StrokeCap.Round)
                                        drawCircle(Color(0xFFFF5B8F), bw * 0.18f, Offset(bw * 0.68f, bh * 0.22f))
                                    }
                                }
                            }
                        }
                        if (small) {
                            listOf(14f to 10.dp, 28f to 18.dp, 48f to 28.dp).forEach { (size, dotR) ->
                                val isSelected = strokeWidth == size
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(42.dp)
                                        .border(BorderStroke(if (isSelected) 3.5.dp else 1.5.dp, if (isSelected) ColorInk else ColorInk.copy(alpha = 0.3f)), CircleShape)
                                        .background(if (isSelected) ColorYellow else ColorWhite, CircleShape)
                                        .clip(CircleShape)
                                        .plasticineClickable(haptics = haptics) {
                                            strokeWidth = size
                                            soundManager.play("pop")
                                        }
                                ) { Box(Modifier.size(dotR).clip(CircleShape).background(ColorInk)) }
                            }
                        }
                    }
                }

                val swatch = if (small) 34.dp else 52.dp
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    colors.forEach { color ->
                        val isSelected = selectedColor == color && !isRainbowActive
                        Box(
                            modifier = Modifier
                                .size(swatch)
                                .border(BorderStroke(if (isSelected) 4.dp else 2.dp, if (isSelected) ColorInk else Color.White), CircleShape)
                                .background(color, CircleShape)
                                .clip(CircleShape)
                                .plasticineClickable(haptics = haptics) {
                                    selectedColor = color
                                    isRainbowActive = false
                                    if (selectedBrushMode == CanvasBrushMode.ANIMAL_STAMP) selectedBrushMode = CanvasBrushMode.PASTEL_COLOR
                                    soundManager.play("pop")
                                }
                        )
                    }
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(swatch)
                            .border(BorderStroke(if (isRainbowActive) 4.dp else 2.dp, if (isRainbowActive) ColorPurple else ColorInk), CircleShape)
                            .background(if (isRainbowActive) ColorWhite else ColorBgSoft, CircleShape)
                            .clip(CircleShape)
                            .plasticineClickable(haptics = haptics) {
                                isRainbowActive = !isRainbowActive
                                soundManager.play("magic")
                            }
                    ) { Icon(TablerIcons.Rainbow, contentDescription = null, tint = Color(0xFFE91E63), modifier = Modifier.size(if (small) 24.dp else 30.dp)) }
                }
                }
            }
        }
    }
}
