package com.example.ui.screens

import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.material3.Icon
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Surface
import com.example.shared.i18n.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.audio.SoundEffectPlayer
import com.example.data.GameRepository
import com.example.shared.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.random.Random

data class AnimalSoundCardItem(
    val soundKey: String,
    val name: String,
    val voiceNameKey: String,
    val imageRes: Int,
    /** Записи голоса (res/raw): при каждом нажатии берётся другая, подряд не повторяется. */
    val voices: List<String>,
    val bgColor: Color,
    val badgeColor: Color
)

private val AR_COW = AnimalSoundCardItem("animal_cow", "Коровка", "voice_name_cow", R.drawable.ra_cow, listOf("ar_moo", "ar_moo2"), Color(0xFFE8F5E9), Color(0xFF81C784))
private val AR_DOG = AnimalSoundCardItem("animal_dog", "Собачка", "voice_name_dog", R.drawable.ra_dog, listOf("ar_bark"), Color(0xFFFFF8E1), Color(0xFFFFB300))
private val AR_CAT = AnimalSoundCardItem("animal_cat", "Кошечка", "voice_name_cat", R.drawable.ra_cat, listOf("ar_meow", "ar_mwa"), Color(0xFFFBE9E7), Color(0xFFFF8A65))
private val AR_PIG = AnimalSoundCardItem("animal_pig", "Свинка", "voice_name_pig", R.drawable.ra_pig, listOf("ar_oink1", "ar_oink2", "ar_oink3", "ar_squeal"), Color(0xFFFCE4EC), Color(0xFFF48FB1))
private val AR_SHEEP = AnimalSoundCardItem("animal_sheep", "Барашек", "voice_name_sheep", R.drawable.ra_sheep, listOf("ar_baa", "ar_baa2", "ar_lamb"), Color(0xFFE0F2F1), Color(0xFF80CBC4))
private val AR_GOAT = AnimalSoundCardItem("animal_goat", "Козочка", "voice_name_sheep", R.drawable.ra_goat, listOf("ar_bleat"), Color(0xFFECEFF1), Color(0xFF90A4AE))
private val AR_CHICK = AnimalSoundCardItem("animal_chick", "Цыплёнок", "voice_name_chick", R.drawable.ra_chicken, listOf("ar_peeps"), Color(0xFFFFFDE7), Color(0xFFFFCA28))
private val AR_ZEBRA = AnimalSoundCardItem("animal_horse", "Зебра", "voice_name_cow", R.drawable.ra_zebra, listOf("ar_whinny"), Color(0xFFEFEBE9), Color(0xFFA1887F))

val FULL_ANIMAL_SOUND_LIST = listOf(AR_COW, AR_DOG, AR_CAT, AR_PIG, AR_SHEEP, AR_CHICK, AR_GOAT, AR_ZEBRA)


private val AR_ALL_SOUNDS = listOf(
    "ar_moo", "ar_moo2", "ar_bark", "ar_meow", "ar_mwa", "ar_oink1", "ar_oink2", "ar_oink3", "ar_squeal",
    "ar_baa", "ar_baa2", "ar_lamb", "ar_bleat", "ar_peeps", "ar_whinny"
)

/**
 * Прямой проигрыватель голосов зверей (SoundPool): не зависит от каталога звуков, лимитов и «процедурных»
 * замен — нажатие всегда даёт настоящую запись без задержки.
 */
class AnimalVoices(ctx: Context) {
    private val pool: SoundPool = SoundPool.Builder()
        .setMaxStreams(4)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
        ).build()
    private val ids = HashMap<String, Int>()
    private val ready = java.util.concurrent.ConcurrentHashMap.newKeySet<Int>()
    private val last = HashMap<String, Int>()
    private var stream = 0

    init {
        pool.setOnLoadCompleteListener { _, id, status -> if (status == 0) ready.add(id) }
        for (n in AR_ALL_SOUNDS) {
            val res = ctx.resources.getIdentifier(n, "raw", ctx.packageName)
            if (res != 0) ids[n] = pool.load(ctx, res, 1)
        }
    }

    fun play(names: List<String>, volume: Float) {
        val loaded = names.filter { ids[it]?.let { id -> id in ready } == true }
        if (loaded.isEmpty()) return
        val key = names.first()
        val prev = last[key] ?: -1
        val pick = (loaded.indices).filter { it != prev }.ifEmpty { loaded.indices.toList() }.random()
        last[key] = pick
        if (stream != 0) pool.stop(stream)
        stream = pool.play(ids[loaded[pick]]!!, volume, volume, 1, 0, 1f)
    }

    fun release() { try { pool.release() } catch (e: Exception) { } }
}

@Composable
fun AnimalRoomScreen(
    repository: GameRepository,
    soundPlayer: SoundEffectPlayer,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val soundManager = remember(soundPlayer) { SoundManager.getInstance(context, soundPlayer) }
    val haptics = rememberHaptics()
    val scope = rememberCoroutineScope()
    val ageProfile = LocalAgeProfile.current

    val animalList = FULL_ANIMAL_SOUND_LIST

    val voices = remember { AnimalVoices(context.applicationContext) }
    DisposableEffect(voices) { onDispose { voices.release() } }

    // Preload animal sounds group
    DisposableEffect(Unit) {
        soundManager.preload("animals")
        onDispose {
            soundManager.release("animals")
        }
    }

    // Active animation states for each card
    val jumpAnimatables = remember(animalList.size) {
        animalList.map { Animatable(1.0f) }
    }
    val pulseAnimatables = remember(animalList.size) {
        animalList.map { Animatable(1.0f) }
    }

    // Choir state
    var isChoirPlaying by remember { mutableStateOf(false) }
    var highlightedIndex by remember { mutableStateOf<Int?>(null) }
    var lastInteractionTime by remember { mutableLongStateOf(System.currentTimeMillis()) }

    fun triggerAnimal(index: Int, isAutoDemo: Boolean = false) {
        if (index !in animalList.indices) return
        val item = animalList[index]
        if (!isAutoDemo) {
            lastInteractionTime = System.currentTimeMillis()
            haptics.vibrate(20)
        }
        if (!soundManager.isMuted) voices.play(item.voices, (0.55f + 0.45f * soundManager.masterVolume).coerceIn(0.4f, 1f))

        scope.launch {
            // Jump scale & bounce
            launch {
                jumpAnimatables[index].animateTo(
                    targetValue = 1.25f,
                    animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow)
                )
                jumpAnimatables[index].animateTo(1.0f, spring(dampingRatio = Spring.DampingRatioHighBouncy))
            }
            // Card pulse
            launch {
                pulseAnimatables[index].animateTo(1.06f, tween(100))
                pulseAnimatables[index].animateTo(1.0f, spring(dampingRatio = Spring.DampingRatioMediumBouncy))
            }
        }
    }

    fun startChoir() {
        if (isChoirPlaying) return
        isChoirPlaying = true
        haptics.vibrate(40)

        scope.launch {
            val indices = animalList.indices.shuffled().take(4)
            for (idx in indices) {
                highlightedIndex = idx
                triggerAnimal(idx)
                delay(600L)
            }
            highlightedIndex = null
            isChoirPlaying = false
        }
    }

    var currentPage by remember { mutableIntStateOf(0) }
    val pageSize = 6
    val totalPages = (animalList.size + pageSize - 1) / pageSize
    val pageItems = animalList.drop(currentPage * pageSize).take(pageSize)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ColorBg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .pointerInput(Unit) {
                detectTapGestures {
                    lastInteractionTime = System.currentTimeMillis()
                }
            }
            .pointerInput(totalPages) {
                var dragSum = 0f
                detectDragGestures(
                    onDragStart = { dragSum = 0f },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        dragSum += dragAmount.x
                    },
                    onDragEnd = {
                        if (dragSum < -80f && currentPage < totalPages - 1) {
                            currentPage++
                            soundManager.play("transition")
                            haptics.vibrateShort()
                        } else if (dragSum > 80f && currentPage > 0) {
                            currentPage--
                            soundManager.play("transition")
                            haptics.vibrateShort()
                        }
                    }
                )
            }
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Сетка 2×3: три ряда всегда делят высоту поровну, поэтому на неполной странице карточки не растягиваются
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                for (row in 0 until 3) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        for (col in 0 until 2) {
                            val idx = row * 2 + col
                            if (idx < pageItems.size) {
                                val gi = currentPage * pageSize + idx
                                AnimalCard(
                                    modifier = Modifier.weight(1f).fillMaxHeight(),
                                    item = pageItems[idx],
                                    highlighted = highlightedIndex == gi,
                                    pulse = pulseAnimatables[gi].value,
                                    jump = jumpAnimatables[gi].value,
                                    haptics = haptics,
                                    onClick = { triggerAnimal(gi) }
                                )
                            } else {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }

            // Нижняя панель вне сетки: стрелки по краям, «Хор» по центру. Ничего не закрывает карточки.
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                if (currentPage > 0) {
                    PageArrow(left = true, haptics = haptics) {
                        currentPage--
                        soundManager.play("transition")
                    }
                } else Spacer(Modifier.size(72.dp))

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(88.dp)
                        .border(4.dp, ColorInk, CircleShape)
                        .background(ColorPurple, CircleShape)
                        .clip(CircleShape)
                        .plasticineClickable(haptics = haptics) { startChoir() }
                        .testTag("choir_button")
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(TablerIcons.Music, contentDescription = null, tint = ColorInk, modifier = Modifier.size(30.dp))
                        Text(text = "Хор", fontSize = 14.sp, fontWeight = FontWeight.Black, color = ColorInk)
                    }
                }

                if (currentPage < totalPages - 1) {
                    PageArrow(left = false, haptics = haptics) {
                        currentPage++
                        soundManager.play("transition")
                    }
                } else Spacer(Modifier.size(72.dp))
            }
        }
    }
}

@Composable
private fun AnimalCard(
    modifier: Modifier,
    item: AnimalSoundCardItem,
    highlighted: Boolean,
    pulse: Float,
    jump: Float,
    haptics: com.example.shared.Haptics,
    onClick: () -> Unit
) {
    Surface(
        shape = ShapeCard,
        color = item.bgColor,
        border = BorderStroke(
            width = if (highlighted) 5.dp else 3.5.dp,
            color = if (highlighted) ColorPurple else ColorInk
        ),
        modifier = modifier
            .scale(pulse * (if (highlighted) 1.08f else 1.0f))
            .shadow(if (highlighted) 12.dp else 4.dp, ShapeCard)
            .plasticineClickable(haptics = haptics, onClick = onClick)
            .testTag("animal_card_${item.soundKey}")
    ) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Box(
                modifier = Modifier
                    .fillMaxSize(0.78f)
                    .clip(CircleShape)
                    .background(item.badgeColor.copy(alpha = 0.25f))
            )
            Image(
                painter = painterResource(item.imageRes),
                contentDescription = item.name,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize(0.84f)
                    .graphicsLayer { scaleX = jump; scaleY = jump }
            )
        }
    }
}

/** Круглая стрелка перелистывания: треугольник рисуется сам (эмодзи ◀️/▶️ на разных телефонах выглядят по-разному). */
@Composable
private fun PageArrow(left: Boolean, haptics: com.example.shared.Haptics, onClick: () -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(72.dp)
            .border(3.5.dp, ColorInk, CircleShape)
            .background(ColorYellow, CircleShape)
            .clip(CircleShape)
            .plasticineClickable(haptics = haptics, onClick = onClick)
            .testTag(if (left) "animal_page_prev" else "animal_page_next")
    ) {
        Canvas(Modifier.size(30.dp)) {
            val w = size.width
            val h = size.height
            val path = androidx.compose.ui.graphics.Path().apply {
                if (left) {
                    moveTo(w * 0.80f, h * 0.10f); lineTo(w * 0.15f, h * 0.50f); lineTo(w * 0.80f, h * 0.90f)
                } else {
                    moveTo(w * 0.20f, h * 0.10f); lineTo(w * 0.85f, h * 0.50f); lineTo(w * 0.20f, h * 0.90f)
                }
                close()
            }
            drawPath(path, ColorInk)
        }
    }
}
