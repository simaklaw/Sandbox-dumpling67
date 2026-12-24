package com.example.ui.screens

import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Surface
import com.example.shared.i18n.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.audio.SoundEffectPlayer
import com.example.data.GameRepository
import com.example.shared.*
import com.example.shared.scene.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.random.Random

fun getFeedingPlateColor(type: String): Color = when (type) {
    "bone" -> Color(0xFF8FD8FF)
    "meat" -> Color(0xFFFF9EBB)
    "fish" -> Color(0xFF6EC6FF)
    "milk" -> Color(0xFFFFFFFF)
    "carrot" -> Color(0xFFFFB347)
    "apple" -> Color(0xFF9EE7A5)
    "icecream" -> Color(0xFFFFC1DC)
    "banana" -> Color(0xFFFFF59D)
    "cookie" -> Color(0xFFFFCC80)
    "cheese" -> Color(0xFFFFF176)
    else -> Color(0xFFFFE082)
}

/** Тип еды по стабильному id: drawable-картинка рисуется одинаково на всех устройствах. */
private fun feedingFoodRes(type: String): Int = when (type) {
    "bone" -> com.example.R.drawable.food_bone
    "meat" -> com.example.R.drawable.food_meat
    "fish" -> com.example.R.drawable.food_fish
    "milk" -> com.example.R.drawable.food_milk
    "carrot" -> com.example.R.drawable.food_carrot
    "apple" -> com.example.R.drawable.food_apple
    "icecream" -> com.example.R.drawable.food_icecream
    "banana" -> com.example.R.drawable.food_banana
    "cookie" -> com.example.R.drawable.food_cookie
    else -> com.example.R.drawable.food_cheese
}

@Composable
private fun FoodIcon(type: String, size: androidx.compose.ui.unit.Dp) {
    androidx.compose.foundation.Image(
        painter = androidx.compose.ui.res.painterResource(feedingFoodRes(type)),
        contentDescription = null,
        modifier = Modifier.size(size)
    )
}

/** Частица-награда после удачного кормления: рисованное сердечко или звезда. */
enum class FeedRewardSymbol { HEART, STAR }

@Composable
private fun FeedRewardIcon(kind: FeedRewardSymbol, size: androidx.compose.ui.unit.Dp) {
    if (kind == FeedRewardSymbol.HEART) {
        FeedHeart(filled = true, modifier = Modifier.size(size))
    } else {
        androidx.compose.material3.Icon(
            imageVector = com.example.shared.TablerIcons.Star,
            contentDescription = null,
            tint = Color(0xFFFFB300),
            modifier = Modifier.size(size)
        )
    }
}

val FEEDING_FOODS = listOf("bone", "meat", "fish", "milk", "carrot", "apple", "icecream", "banana", "cookie", "cheese")

// Active states of pet
enum class PetState {
    IDLE, WAITING, MOUTH_OPEN, CHEWING, HAPPY, REFUSE, FULL
}

// Particle model for success burst
data class RewardParticle(
    val id: Long,
    val kind: FeedRewardSymbol,
    val startX: Float,
    val startY: Float,
    val velocityX: Float,
    val velocityY: Float
)

@Composable
fun AnimalFeedingScreen(
    repository: GameRepository,
    soundPlayer: SoundEffectPlayer
) {
    val context = LocalContext.current
    val soundManager = remember(soundPlayer) { SoundManager.getInstance(context, soundPlayer) }
    val haptics = rememberHaptics()
    val coroutineScope = rememberCoroutineScope()
    val ageProfile = LocalAgeProfile.current

    // 1. App State for Pets & Satiety
    val pets = remember { listOf("dog", "cat", "mouse") }
    var selectedPetId by remember { mutableStateOf("dog") }

    // Satiety map for puppy, kitty, piglet (0 to 3)
    val satietyMap = remember { mutableStateMapOf("dog" to 0, "cat" to 0, "mouse" to 0) }

    // Active state machine for the selected pet
    var petState by remember { mutableStateOf(PetState.IDLE) }

    // 2. Active "Want" cloud food target state
    val wantFoodMap = remember { mutableStateMapOf<String, String>() }

    // Choose favorite food for pet
    fun getFavoriteFoodForPet(petId: String): String {
        val favorites = when (petId) {
            "dog" -> listOf(FEEDING_FOODS[0], FEEDING_FOODS[1], FEEDING_FOODS[8]) // bone, meat, cookie
            "cat" -> listOf(FEEDING_FOODS[2], FEEDING_FOODS[3], FEEDING_FOODS[6]) // fish, milk, ice cream
            else -> listOf(FEEDING_FOODS[9], FEEDING_FOODS[4], FEEDING_FOODS[5])  // cheese, carrot, apple
        }
        return favorites.random()
    }

    LaunchedEffect(soundManager) {
        soundManager.preloadRaw(listOf("fd_lap", "fd_crunch_1", "fd_crunch_2", "fd_crunch_3", "fd_munch_1",
            "fd_munch_2", "fd_gulp", "fd_win", "fd_no", "fd_pop", "fd_tap", "fd_pick"))
    }

    LaunchedEffect(selectedPetId) {
        if (!wantFoodMap.containsKey(selectedPetId)) {
            wantFoodMap[selectedPetId] = getFavoriteFoodForPet(selectedPetId)
        }
    }

    val currentWantFood = wantFoodMap[selectedPetId] ?: FEEDING_FOODS[0]

    // 3. Drag and Drop Tracking States
    var draggedFoodIndex by remember { mutableStateOf(-1) }
    var draggedFoodType by remember { mutableStateOf("") }
    var dragOffset by remember { mutableStateOf(Offset.Zero) }
    var isDragging by remember { mutableStateOf(false) }

    // Auto-flight animation offset for quick taps
    val autoFlightOffset = remember { Animatable(Offset.Zero, Offset.VectorConverter) }
    var isAutoFlying by remember { mutableStateOf(false) }

    // Coordinates of mouth & food items for collision and flying
    var mouthCenterScreen by remember { mutableStateOf(Offset.Zero) }
    // позиции измеряются в координатах окна, а рисуем внутри экрана, который ниже полоски «домика»
    var rootPos by remember { mutableStateOf(Offset.Zero) }
    // пока зверь ест, новое угощение не берётся (иначе корутины и звуки накладывались)
    var busy by remember { mutableStateOf(false) }
    val foodSlotPositions = remember { mutableStateMapOf<Int, Offset>() }
    val foodSlotTypes = remember { mutableStateMapOf<String, Int>() }

    // Consecutive declines tracker for tutorial pointer
    var consecutiveDeclines by remember { mutableIntStateOf(0) }
    var lastDeclineTime by remember { mutableStateOf(0L) }
    var showTutorialHint by remember { mutableStateOf(false) }

    // Particles list
    val particles = remember { mutableStateListOf<RewardParticle>() }
    var isConfettiActive by remember { mutableStateOf(false) }

    // Idle timer to show HintHand after 6 seconds of inactivity
    var lastUserActionTime by remember { mutableStateOf(System.currentTimeMillis()) }
    var showIdleHint by remember { mutableStateOf(false) }

    LaunchedEffect(lastUserActionTime) {
        showIdleHint = false
        delay(6000)
        showIdleHint = true
    }

    // Reset progress callback
    val onReset = {
        satietyMap["dog"] = 0
        satietyMap["cat"] = 0
        satietyMap["mouse"] = 0
        wantFoodMap["dog"] = getFavoriteFoodForPet("dog")
        wantFoodMap["cat"] = getFavoriteFoodForPet("cat")
        wantFoodMap["mouse"] = getFavoriteFoodForPet("mouse")
        petState = PetState.IDLE
        consecutiveDeclines = 0
        showTutorialHint = false
    }

    // Particles animation loop
    if (particles.isNotEmpty()) {
        LaunchedEffect(particles.size) {
            val stepTime = 16L
            while (particles.isNotEmpty()) {
                delay(stepTime)
                for (i in particles.indices.reversed()) {
                    val p = particles.getOrNull(i) ?: continue
                    val newY = p.startY + p.velocityY
                    val newX = p.startX + p.velocityX
                    // Apply drag and gravity
                    if (newY > 1500f || newX < -500f || newX > 1500f) {
                        particles.removeAt(i)
                    } else {
                        particles[i] = p.copy(
                            startX = newX,
                            startY = newY,
                            velocityY = p.velocityY + 0.6f // Gravity effect
                        )
                    }
                }
            }
        }
    }

    // Check if food type matches pet's favorite
    fun isFavoriteFood(petId: String, foodType: String): Boolean {
        return when (petId) {
            "dog" -> foodType == "bone" || foodType == "meat" || foodType == "cookie"
            "cat" -> foodType == "fish" || foodType == "milk" || foodType == "icecream"
            else -> foodType == "cheese" || foodType == "carrot" || foodType == "apple"
        }
    }

    // Perform actual feeding logic
    fun executeFeeding(foodType: String) {
        if (busy) return
        lastUserActionTime = System.currentTimeMillis()
        val petId = selectedPetId
        val isFavorite = if (!ageProfile.allowRefusal) true else isFavoriteFood(selectedPetId, foodType)

        if (isFavorite) {
            consecutiveDeclines = 0
            showTutorialHint = false
            busy = true
            coroutineScope.launch {
                // Фаза 1: рот открывается
                petState = PetState.MOUTH_OPEN
                delay(260)

                // Фаза 2: жуём — звук зависит от еды
                petState = PetState.CHEWING
                val chewMs: Long
                when (foodType) {
                    "milk", "icecream" -> { soundManager.playFxRaw("fd_lap", volume = 0.9f); chewMs = 880 }
                    "bone", "carrot", "apple", "cookie" -> { soundManager.playFxRaw("fd_crunch_${Random.nextInt(1, 4)}", volume = 1f); chewMs = 620 }
                    else -> { soundManager.playFxRaw("fd_munch_${Random.nextInt(1, 3)}", volume = 1f); chewMs = 640 }
                }
                delay(chewMs)
                soundManager.playFxRaw("fd_gulp", volume = 0.8f)
                delay(180)

                // Фаза 3: довольное животное отвечает голосом
                petState = PetState.HAPPY
                val currentSatiety = satietyMap[petId] ?: 0
                val nextSatiety = (currentSatiety + 1).coerceAtMost(3)
                satietyMap[petId] = nextSatiety
                playPetVoice(soundManager, petId)
                haptics.vibrate(30)

                repeat(15) {
                    particles.add(
                        RewardParticle(
                            id = Random.nextLong(),
                            kind = if (Random.nextBoolean()) FeedRewardSymbol.HEART else FeedRewardSymbol.STAR,
                            startX = mouthCenterScreen.x - rootPos.x,
                            startY = mouthCenterScreen.y - rootPos.y,
                            velocityX = Random.nextFloat() * 14f - 7f,
                            velocityY = Random.nextFloat() * -16f - 5f
                        )
                    )
                }

                delay(400)
                // Update favorite cloud
                wantFoodMap[petId] = getFavoriteFoodForPet(petId)

                // Check Satiety limit of 3
                if (nextSatiety >= 3) {
                    petState = PetState.FULL
                    isConfettiActive = true
                    soundManager.playFxRaw("fd_win")
                    delay(2000)
                    // Reset satiety and start over!
                    satietyMap[petId] = 0
                    isConfettiActive = false
                }

                delay(400)
                petState = PetState.IDLE
                busy = false
            }
        } else {
            // Unfavorite food: Soft refusal and bounce back
            val currentTime = System.currentTimeMillis()
            if (currentTime - lastDeclineTime < 15000L) {
                consecutiveDeclines++
            } else {
                consecutiveDeclines = 1
            }
            lastDeclineTime = currentTime

            if (consecutiveDeclines >= 2) {
                showTutorialHint = true
            }

            coroutineScope.launch {
                petState = PetState.REFUSE
                soundManager.playFxRaw("fd_no")
                delay(700)
                petState = PetState.IDLE
            }
        }
    }

    // Automatic flight helper for Tap gesture
    fun startAutoFlight(foodIndex: Int, foodType: String) {
        if (busy || isAutoFlying) return
        lastUserActionTime = System.currentTimeMillis()
        val startOffset = foodSlotPositions[foodIndex] ?: Offset.Zero
        val targetOffset = mouthCenterScreen

        coroutineScope.launch {
            isAutoFlying = true
            draggedFoodType = foodType
            autoFlightOffset.snapTo(startOffset)
            autoFlightOffset.animateTo(
                targetOffset,
                tween(400, easing = FastOutSlowInEasing)
            )
            isAutoFlying = false
            executeFeeding(foodType)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .onGloballyPositioned { rootPos = it.localToWindow(Offset.Zero) }
    ) {
        // Спокойный фон двора: одно небо, холмы и забор. Без разбросанных декораций:
        // раньше солнце рисовалось дважды, а вверху всё громоздилось друг на друга.
        FeedingBackdrop()

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Header Row: Pet selectors
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Invisible placeholder to align correctly
                Spacer(modifier = Modifier.width(72.dp))

                // Круглые переключатели питомцев (72dp) с обводкой
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    pets.forEach { id ->
                        val isSelected = selectedPetId == id
                        val scale by animateFloatAsState(
                            targetValue = if (isSelected) 1.15f else 1.0f,
                            animationSpec = spring(Spring.DampingRatioMediumBouncy),
                            label = "petScale"
                        )

                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(72.dp)
                                .scale(scale)
                                .border(
                                    border = BorderStroke(
                                        width = if (isSelected) 4.dp else 2.dp,
                                        color = if (isSelected) ColorPink else ColorInk.copy(alpha = 0.4f)
                                    ),
                                    shape = CircleShape
                                )
                                .background(
                                    color = if (isSelected) ColorWhite else ColorBgSoft,
                                    shape = CircleShape
                                )
                                .clip(CircleShape)
                                .plasticineClickable(haptics = haptics) {
                                    if (selectedPetId != id && !busy) {
                                        selectedPetId = id
                                        soundManager.playFxRaw("fd_pop")
                                        playPetVoice(soundManager, id)
                                        petState = PetState.IDLE
                                        consecutiveDeclines = 0
                                        showTutorialHint = false
                                    }
                                }
                        ) {
                            androidx.compose.foundation.Image(
                                painter = androidx.compose.ui.res.painterResource(petRes(id)),
                                contentDescription = null,
                                contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                                alignment = Alignment.TopCenter,
                                modifier = Modifier.fillMaxSize().padding(6.dp).clip(CircleShape)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.width(72.dp))
            }

            // Want cloud bubble (shows loved emoji) - Hidden for 2yo
            Box(
                modifier = Modifier
                    .height(60.dp)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                val currentSatiety = satietyMap[selectedPetId] ?: 0
                if (currentSatiety < 3 && petState != PetState.HAPPY && petState != PetState.FULL) {
                    Row(
                        modifier = Modifier
                            .background(ColorWhite, CircleShape)
                            .border(BorderStroke(2.5.dp, ColorInk), CircleShape)
                            .padding(horizontal = 14.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "хочу:",
                            style = PlayTypography.labelMedium,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Black,
                            color = ColorInk
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        FoodIcon(currentWantFood, 30.dp)
                    }
                }
            }

            // Питомец (картинка) на коврике; рот и анимации рисуются поверх
            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.BottomCenter
            ) {
                Canvas(
                    modifier = Modifier
                        .size(width = 300.dp, height = 110.dp)
                        .align(Alignment.BottomCenter)
                ) {
                    val rugW = size.width
                    val rugH = size.height
                    drawOval(color = Color(0x33000000), topLeft = Offset(8.dp.toPx(), 12.dp.toPx()), size = Size(rugW - 16.dp.toPx(), rugH - 14.dp.toPx()))
                    drawOval(color = Color(0xFFFFB6C9), topLeft = Offset(0f, 0f), size = Size(rugW, rugH - 8.dp.toPx()))
                    drawOval(color = ColorInk, topLeft = Offset(0f, 0f), size = Size(rugW, rugH - 8.dp.toPx()), style = Stroke(width = 3.dp.toPx()))
                    listOf(0.18f to 0.35f, 0.82f to 0.35f, 0.15f to 0.65f, 0.85f to 0.65f, 0.32f to 0.82f, 0.68f to 0.82f)
                        .forEach { (fx, fy) -> drawCircle(Color.White, 6.dp.toPx(), Offset(rugW * fx, rugH * fy)) }
                }
                PetPortrait(
                    petId = selectedPetId,
                    state = petState,
                    modifier = Modifier
                        .padding(bottom = 26.dp)
                        .height(minOf(maxHeight - 30.dp, 400.dp)),
                    onMouthPos = { mouthCenterScreen = it }
                )
            }

            // Heart satiety index (3 hearts, 48dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val currentSatiety = satietyMap[selectedPetId] ?: 0
                for (i in 1..3) {
                    val isFilled = i <= currentSatiety
                    val heartScale by animateFloatAsState(
                        targetValue = if (isFilled) 1.25f else 1.0f,
                        animationSpec = spring(Spring.DampingRatioHighBouncy),
                        label = "heartScale"
                    )

                    FeedHeart(
                        filled = isFilled,
                        modifier = Modifier
                            .scale(heartScale)
                            .padding(horizontal = 6.dp)
                    )
                }
            }

            // Food tray panel (static, 120dp, bgSoft, always in place)
            Surface(
                shape = ShapeCard,
                color = Color(0xFFFFEBCB),
                shadowElevation = 6.dp,
                border = BorderStroke(3.dp, ColorInk),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(115.dp)
                    .padding(bottom = 4.dp)
            ) {
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    val foodCount = 4
                    val calculatedSizeDp = ((maxWidth.value - 24 - (foodCount - 1) * 10) / foodCount).coerceIn(72f, 96f).dp
                    val emojiFontSize = (calculatedSizeDp.value * 0.52f).sp

                    // Determine 4 products (2 favorite + 2 other) or 3 products for 2yo
                    val favs = when (selectedPetId) {
                        "dog" -> listOf(FEEDING_FOODS[0], FEEDING_FOODS[1], FEEDING_FOODS[8]) // bone, meat, cookie
                        "cat" -> listOf(FEEDING_FOODS[2], FEEDING_FOODS[3], FEEDING_FOODS[6]) // fish, milk, ice cream
                        else -> listOf(FEEDING_FOODS[9], FEEDING_FOODS[4], FEEDING_FOODS[5])  // cheese, carrot, apple
                    }
                    val others = FEEDING_FOODS.filter { it !in favs }
                    val displayedFoods = remember(selectedPetId) {
                        (favs + others.shuffled().take(1)).take(4)
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        displayedFoods.forEachIndexed { index, food ->
                            val isBeingDragged = isDragging && draggedFoodIndex == index
                            val opacity = if (isBeingDragged) 0.35f else 1.0f

                            // key: при смене питомца слоты не должны наследовать жесты прежнего лакомства
                            key(selectedPetId, food) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(calculatedSizeDp)
                                    .onGloballyPositioned { coords ->
                                        foodSlotTypes[food] = index
                                        val positionInWindow = coords.localToWindow(Offset.Zero)
                                        foodSlotPositions[index] = Offset(
                                            positionInWindow.x + coords.size.width / 2f,
                                            positionInWindow.y + coords.size.height / 2f
                                        )
                                    }
                                    .graphicsLayer { alpha = opacity }
                                    .border(BorderStroke(2.8.dp, ColorInk), CircleShape)
                                    .clip(CircleShape)
                                    .background(getFeedingPlateColor(food), CircleShape)
                                    .pointerInput(selectedPetId, food, index) {
                                        detectTapGestures(
                                            onTap = {
                                                soundManager.playFxRaw("fd_tap")
                                                haptics.vibrateShort()
                                                startAutoFlight(index, food)
                                            }
                                        )
                                    }
                                    .pointerInput(selectedPetId, food, index) {
                                        detectDragGestures(
                                            onDragStart = { startPos ->
                                                draggedFoodIndex = index
                                                draggedFoodType = food
                                                isDragging = true
                                                soundManager.playFxRaw("fd_pick")
                                                haptics.vibrateShort()
                                                
                                                val startWindowOffset = foodSlotPositions[index] ?: Offset.Zero
                                                dragOffset = startWindowOffset
                                            },
                                            onDrag = { change, dragAmount ->
                                                dragOffset += Offset(dragAmount.x, dragAmount.y)
                                            },
                                            onDragEnd = {
                                                isDragging = false
                                                val distanceToMouth = hypot(
                                                    dragOffset.x - mouthCenterScreen.x,
                                                    dragOffset.y - mouthCenterScreen.y
                                                )
                                                // Soft tolerance area: 120% of zone
                                                if (distanceToMouth < 96.dp.toPx()) {
                                                    executeFeeding(draggedFoodType)
                                                } else {
                                                    draggedFoodIndex = -1
                                                }
                                            },
                                            onDragCancel = {
                                                isDragging = false
                                                draggedFoodIndex = -1
                                            }
                                        )
                                    }
                            ) {
                                FoodIcon(food, (calculatedSizeDp.value * 0.78f).dp)
                            }
                            }
                        }
                    }
                }
            }
        }

        // Лакомство-призрак за пальцем или в полёте
        if (isDragging) {
            val tiltAngle = if (dragOffset.x > mouthCenterScreen.x) 3f else -3f
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .offset {
                        IntOffset(
                            x = (dragOffset.x - rootPos.x - 44.dp.toPx()).roundToInt(),
                            y = (dragOffset.y - rootPos.y - 44.dp.toPx() - 24.dp.toPx()).roundToInt() // Offset 24dp above finger
                        )
                    }
                    .size(88.dp)
                    .scale(1.25f)
                    .rotate(tiltAngle)
                    .background(ColorWhite.copy(alpha = 0.9f), CircleShape)
                    .border(BorderStroke(2.5.dp, ColorInk), CircleShape)
            ) {
                FoodIcon(draggedFoodType, 60.dp)
            }
        }

        // Ghost during Auto-Flight
        if (isAutoFlying) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .offset {
                        IntOffset(
                            x = (autoFlightOffset.value.x - rootPos.x - 44.dp.toPx()).roundToInt(),
                            y = (autoFlightOffset.value.y - rootPos.y - 44.dp.toPx()).roundToInt()
                        )
                    }
                    .size(88.dp)
                    .scale(1.25f)
                    .background(ColorWhite.copy(alpha = 0.9f), CircleShape)
                    .border(BorderStroke(2.5.dp, ColorInk), CircleShape)
            ) {
                FoodIcon(draggedFoodType, 60.dp)
            }
        }

        // Confetti Canvas for 3-heart satiety celebration!
        ConfettiSplashLayer(active = isConfettiActive)

        // Пузик радуется вместе с малышом, когда зверёк сыт
        androidx.compose.animation.AnimatedVisibility(
            visible = isConfettiActive,
            enter = androidx.compose.animation.scaleIn(transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 1f)),
            exit = androidx.compose.animation.scaleOut(transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 1f)),
            modifier = Modifier.align(Alignment.BottomEnd).padding(end = 8.dp, bottom = 96.dp)
        ) {
            PuzikSprite(PuzikPose.JOY, Modifier.size(120.dp), PuzikCostumes.load(LocalContext.current))
        }

        // Particle Burst Canvas
        particles.forEach { p ->
            Box(
                modifier = Modifier.offset {
                    IntOffset(p.startX.roundToInt(), p.startY.roundToInt())
                }
            ) {
                FeedRewardIcon(p.kind, 24.dp)
            }
        }

        // Рука-подсказка после простоя или серии ошибок
        if (showIdleHint || showTutorialHint) {
            val targetIndex = foodSlotTypes[currentWantFood] ?: 0
            val startOffset = foodSlotPositions[targetIndex] ?: Offset(150f, 650f)

            val hintDensity = androidx.compose.ui.platform.LocalDensity.current.density
            HintHand(
                from = (startOffset - rootPos) / hintDensity,
                to = (mouthCenterScreen - rootPos) / hintDensity,
                mode = "drag",
                delayMs = 100
            )
        }
    }
}

/** Праздник при трёх сердечках: два залпа конфетти с краёв через общую систему (с уровнем BIG). */
@Composable
fun ConfettiSplashLayer(active: Boolean) {
    val system = remember { com.example.shared.ConfettiSystem() }
    var size by remember { mutableStateOf(androidx.compose.ui.unit.IntSize.Zero) }
    LaunchedEffect(active) {
        if (active && size.width > 0) system.celebrate(com.example.shared.FeedbackTier.BIG, size.width.toFloat(), size.height.toFloat())
    }
    Box(modifier = Modifier.fillMaxSize().onSizeChanged { size = it }) {
        com.example.shared.ConfettiOverlay(system)
    }
}

// ---------------------------------------------------------------------------------------------
// Питомцы-картинки: анимация дыхания, жевания, прыжков и открывающийся рот поверх рисунка.
// ---------------------------------------------------------------------------------------------
private fun petRes(id: String): Int = when (id) {
    "cat" -> com.example.R.drawable.feed_cat
    "dog" -> com.example.R.drawable.feed_dog
    else -> com.example.R.drawable.feed_mouse
}

/** Голос животного: кошка мяукает, собака лает, мышь пищит. */
private fun playPetVoice(sm: SoundManager, id: String) {
    when (id) {
        "mouse" -> sm.play("pet_mouse_${Random.nextInt(1, 4)}", volume = 1f)
        else -> {
            val ok = sm.play("animal_${id}_happy")
            if (!ok) sm.play("animal_$id")
        }
    }
}

// доля положения рта и ширины рта (в долях ширины картинки) для каждой картинки
private fun mouthSpec(id: String): FloatArray = when (id) {
    "cat" -> floatArrayOf(0.457f, 0.468f, 0.085f)
    "dog" -> floatArrayOf(0.420f, 0.478f, 0.115f)
    else -> floatArrayOf(0.461f, 0.546f, 0.062f)
}

@Composable
fun PetPortrait(
    petId: String,
    state: PetState,
    modifier: Modifier = Modifier,
    onMouthPos: (Offset) -> Unit = {}
) {
    val inf = rememberInfiniteTransition(label = "pet")
    val phase by inf.animateFloat(0f, 1f, infiniteRepeatable(tween(2400, easing = LinearEasing)), label = "phase")
    val chew by inf.animateFloat(0f, 1f, infiniteRepeatable(tween(310, easing = LinearEasing)), label = "chew")
    val hop by animateFloatAsState(
        if (state == PetState.HAPPY || state == PetState.FULL) 1f else 0f,
        spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMediumLow), label = "hop"
    )
    val lean by animateFloatAsState(if (state == PetState.MOUTH_OPEN) 1f else 0f, spring(Spring.DampingRatioMediumBouncy), label = "lean")
    val openBase by animateFloatAsState(
        when (state) { PetState.MOUTH_OPEN -> 1f; PetState.HAPPY, PetState.FULL -> 0.55f; else -> 0f },
        tween(140), label = "open"
    )
    val spec = mouthSpec(petId)
    val twoPi = (2.0 * Math.PI).toFloat()
    val open = if (state == PetState.CHEWING) 0.22f + 0.6f * kotlin.math.abs(kotlin.math.sin(chew * Math.PI.toFloat())) else openBase
    val chewing = state == PetState.CHEWING

    Box(
        modifier = modifier
            .aspectRatio(0.87f)
            .onGloballyPositioned { c ->
                val p = c.localToWindow(Offset.Zero)
                onMouthPos(Offset(p.x + c.size.width * spec[0], p.y + c.size.height * spec[1]))
            }
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 0.96f)
                    val breath = kotlin.math.sin(phase * twoPi)
                    var sy = 1f + 0.014f * breath
                    var sx = 1f - 0.008f * breath
                    if (chewing) {
                        val c = kotlin.math.sin(chew * twoPi)
                        sy = 1f - 0.035f * c; sx = 1f + 0.025f * c
                    }
                    sx += 0.04f * lean; sy += 0.04f * lean
                    scaleX = sx; scaleY = sy
                    translationY = -hop * size.height * 0.07f * kotlin.math.abs(kotlin.math.sin(phase * twoPi * 2f))
                    rotationZ = when {
                        state == PetState.REFUSE -> 7f * kotlin.math.sin(phase * twoPi * 5f)
                        hop > 0f -> hop * 4f * kotlin.math.sin(phase * twoPi * 2f)
                        else -> 0.8f * kotlin.math.sin(phase * twoPi)
                    }
                }
        ) {
            androidx.compose.foundation.Image(
                painter = androidx.compose.ui.res.painterResource(petRes(petId)),
                contentDescription = null,
                contentScale = androidx.compose.ui.layout.ContentScale.Fit,
                modifier = Modifier.fillMaxSize()
            )
            Canvas(Modifier.fillMaxSize()) {
                if (open > 0.03f) {
                    val cx = size.width * spec[0]
                    val cy = size.height * spec[1]
                    val mw = size.width * spec[2]
                    val w = mw * (0.55f + 0.45f * open)
                    val h = mw * 0.95f * open
                    val top = cy - h * 0.25f
                    drawOval(Color(0xFF5A0F1E), Offset(cx - w / 2f, top), Size(w, h))
                    // язычок
                    drawOval(Color(0xFFFF8A80), Offset(cx - w * 0.3f, top + h * 0.5f), Size(w * 0.6f, h * 0.5f))
                    drawOval(Color.Black, Offset(cx - w / 2f, top), Size(w, h), style = Stroke(width = size.width * 0.007f))
                }
            }
        }
    }
}

/** Фон двора: небо, лёгкие облака, дальний и ближний холмы, деревянный забор, трава. */
@Composable
private fun FeedingBackdrop() {
    Canvas(Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val dp1 = 1.dp.toPx()
        drawRect(
            Brush.verticalGradient(listOf(Color(0xFF9ED9FA), Color(0xFFE6F6FF)), startY = 0f, endY = h * 0.55f),
            size = size
        )
        val cloud = Color.White.copy(alpha = 0.55f)
        for ((fx, fy, sc) in listOf(Triple(0.22f, 0.20f, 1.0f), Triple(0.74f, 0.27f, 0.8f))) {
            val cx = w * fx
            val cy = h * fy
            val s = dp1 * sc
            drawCircle(cloud, 20f * s, Offset(cx - 28f * s, cy + 6f * s))
            drawCircle(cloud, 28f * s, Offset(cx, cy - 4f * s))
            drawCircle(cloud, 22f * s, Offset(cx + 28f * s, cy + 4f * s))
            drawRoundRect(cloud, Offset(cx - 50f * s, cy + 2f * s), Size(100f * s, 22f * s), androidx.compose.ui.geometry.CornerRadius(11f * s))
        }
        val far = Path().apply {
            moveTo(0f, h); lineTo(0f, h * 0.50f)
            cubicTo(w * 0.25f, h * 0.43f, w * 0.55f, h * 0.55f, w * 0.8f, h * 0.47f)
            cubicTo(w * 0.9f, h * 0.44f, w * 0.97f, h * 0.48f, w, h * 0.46f)
            lineTo(w, h); close()
        }
        drawPath(far, Color(0xFFBFE48F))
        // Забор вдали
        val fenceY = h * 0.545f
        drawRect(Color(0xFFE7B96A), Offset(0f, fenceY - 22f * dp1), Size(w, 5f * dp1))
        drawRect(Color(0xFFE7B96A), Offset(0f, fenceY - 10f * dp1), Size(w, 5f * dp1))
        val posts = 9
        for (i in 0..posts) {
            val px = i * (w / posts)
            drawRoundRect(
                Color(0xFFD9A24F), Offset(px - 5f * dp1, fenceY - 34f * dp1), Size(10f * dp1, 40f * dp1),
                androidx.compose.ui.geometry.CornerRadius(4f * dp1)
            )
        }
        val near = Path().apply {
            moveTo(0f, h); lineTo(0f, h * 0.58f)
            cubicTo(w * 0.3f, h * 0.54f, w * 0.65f, h * 0.62f, w, h * 0.56f)
            lineTo(w, h); close()
        }
        drawPath(near, Brush.verticalGradient(listOf(Color(0xFF9AD66B), Color(0xFF6DB84A)), startY = h * 0.55f, endY = h))
        val blade = Color(0xFF4E9A35)
        for (i in 0 until 30) {
            val bx = (i + ((i * 37) % 10) / 10f) * (w / 30f)
            val by = h * (0.66f + ((i * 53) % 17) / 17f * 0.3f)
            drawLine(blade, Offset(bx, by), Offset(bx + 2f * dp1, by - 9f * dp1), strokeWidth = 2.2f * dp1, cap = androidx.compose.ui.graphics.StrokeCap.Round)
        }
    }
}

/** Сердечко сытости, нарисованное: сытое — розовое с бликом, пустое — серое. */
@Composable
private fun FeedHeart(filled: Boolean, modifier: Modifier = Modifier) {
    Canvas(modifier.size(40.dp)) {
        val w = size.width
        val h = size.height
        val heart = Path().apply {
            moveTo(w * 0.5f, h * 0.92f)
            cubicTo(w * 0.05f, h * 0.58f, w * 0.0f, h * 0.22f, w * 0.27f, h * 0.12f)
            cubicTo(w * 0.42f, h * 0.07f, w * 0.5f, h * 0.2f, w * 0.5f, h * 0.28f)
            cubicTo(w * 0.5f, h * 0.2f, w * 0.58f, h * 0.07f, w * 0.73f, h * 0.12f)
            cubicTo(w * 1.0f, h * 0.22f, w * 0.95f, h * 0.58f, w * 0.5f, h * 0.92f)
            close()
        }
        val fill: Brush = if (filled) Brush.verticalGradient(listOf(Color(0xFFFF8FB1), Color(0xFFE5426E))) else SolidColor(Color(0xFFD5DADF))
        drawPath(heart, fill)
        drawPath(heart, ColorInk.copy(alpha = 0.85f), style = Stroke(width = 2.5.dp.toPx(), join = StrokeJoin.Round))
        if (filled) drawOval(Color.White.copy(alpha = 0.65f), Offset(w * 0.17f, h * 0.2f), Size(w * 0.17f, h * 0.1f))
    }
}
