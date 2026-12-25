package com.example.ui.screens

import android.os.SystemClock
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.audio.SoundEffectPlayer
import com.example.data.GameRepository
import com.example.screens.Busyboard.BB_ROOMS
import com.example.screens.Busyboard.BbAbacus
import com.example.screens.Busyboard.BbAudio
import com.example.screens.Busyboard.BbCard
import com.example.screens.Busyboard.BbCtx
import com.example.screens.Busyboard.BbElement
import com.example.screens.Busyboard.BbGears
import com.example.screens.Busyboard.BbKeyLock
import com.example.screens.Busyboard.BbLatch
import com.example.screens.Busyboard.BbPanelBoard
import com.example.screens.Busyboard.BbSound
import com.example.screens.Busyboard.BbSwitch
import com.example.screens.Busyboard.BbWheel
import com.example.screens.Busyboard.BbXylophone
import com.example.screens.Busyboard.BbZipper
import com.example.screens.Busyboard.bbNextHint
import com.example.shared.ColorBgSoft
import com.example.shared.ColorInk
import com.example.shared.ColorOrange
import com.example.shared.ColorWhite
import com.example.shared.ColorYellow
import com.example.shared.Haptics
import com.example.shared.LocalAgeProfile
import com.example.shared.ShapeButton
import com.example.shared.ShapeCard
import com.example.shared.SoundManager
import com.example.shared.ToyIconBack
import com.example.shared.ToyIconBolt
import com.example.shared.ToyIconLock
import com.example.shared.ToyIconNote
import com.example.shared.i18n.Text
import com.example.shared.plasticineClickable
import com.example.shared.rememberHaptics
import com.example.shared.scene.SceneBackground
import com.example.shared.scene.SceneTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

/*
 * «Бизиборд» (комната 10) — лучшее из трёх присланных вариантов (View-версия, HTML «Ultimate», Unity):
 *  • 3 комнаты, 9 деталей; бесконечный антистресс: без звёзд, счётчиков и «конца игры»;
 *  • комната 1 «Замочки»: задвижка, выключатель с лампой, молния с сюрпризом, замок и ключ;
 *  • комната 2 «Звуки»: шестерёнки с храповиком и кольцом прогресса, счёты, ксилофон, колесо с инерцией;
 *  • комната 3 «Щиток»: электрощиток — рубильник, автоматы, лампы-мордочки, перегрузка и «Фух!».
 * Логика деталей — в screens/Busyboard (BusyboardRules.kt покрыт юнит-тестами), звук — BusyboardAudio.kt.
 */

private class BbRoomInfo(val label: String)

private val BB_ROOM_INFO = listOf(
    BbRoomInfo("Замочки"),
    BbRoomInfo("Звуки"),
    BbRoomInfo("Щиток")
)

/** Значок комнаты вместо системных эмодзи — рисуется кодом, одинаков на всех устройствах. */
@Composable
private fun BbRoomIcon(index: Int, size: Dp) {
    when (index) {
        0 -> ToyIconLock(Modifier.size(size))
        1 -> ToyIconNote(Modifier.size(size))
        else -> ToyIconBolt(Modifier.size(size))
    }
}

@Composable
fun BusyboardScreen(
    @Suppress("UNUSED_PARAMETER") repository: GameRepository,
    soundPlayer: SoundEffectPlayer
) {
    val context = LocalContext.current
    val soundManager = remember(soundPlayer) { SoundManager.getInstance(context, soundPlayer) }
    val haptics = rememberHaptics()
    val ageProfile = LocalAgeProfile.current
    val density = LocalDensity.current.density

    val audio = remember(soundManager) { BbAudio(soundManager) }
    LaunchedEffect(audio) { audio.preload() }
    // Ничто не должно доигрывать после ухода из комнаты или сворачивания приложения.
    DisposableEffect(audio) { onDispose { audio.silence() } }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, audio) {
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_PAUSE) audio.silence() }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    var room by rememberSaveable { mutableIntStateOf(0) }
    var lastTouch by remember { mutableLongStateOf(SystemClock.uptimeMillis()) }
    var hintTarget by remember { mutableStateOf<BbElement?>(null) }

    val ctx = remember(audio, haptics) {
        BbCtx(
            audio = audio,
            haptics = haptics,
            toddler = false,
            onReward = { },
            onTouch = {
                lastTouch = SystemClock.uptimeMillis()
                hintTarget = null
            }
        )
    }

    // Если ребёнок затих, по очереди подсвечиваем детали этой комнаты.
    LaunchedEffect(room) {
        var step = 0
        var shown = false
        while (isActive) {
            delay(500L)
            val idle = SystemClock.uptimeMillis() - lastTouch
            if (idle > ageProfile.hintIdleDelaySeconds * 1000L) {
                hintTarget = bbNextHint(room, step)
                shown = true
            } else if (shown) {
                step++
                shown = false
            }
        }
    }

    fun goTo(target: Int) {
        val t = target.coerceIn(0, BB_ROOMS - 1)
        if (t != room) {
            audio.silence()
            audio.play(BbSound.WHOOSH)
            room = t
            hintTarget = null
            lastTouch = SystemClock.uptimeMillis()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        SceneBackground(theme = SceneTheme.ROOM)
        Column(Modifier.fillMaxSize().padding(12.dp)) {
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(vertical = 6.dp)
                    // «играет» = любое движение пальца по доске (не только касание): подсказка не мигает посреди игры.
                    // Наблюдаем на первом проходе и ничего не потребляем, детали получают события как обычно.
                    .pointerInput(Unit) {
                        awaitPointerEventScope {
                            while (true) {
                                awaitPointerEvent(PointerEventPass.Initial)
                                lastTouch = SystemClock.uptimeMillis()
                                if (hintTarget != null) hintTarget = null
                            }
                        }
                    }
            ) {
                // Без перекрёстного затухания: старая комната сразу уходит из композиции и не доигрывает звуки.
                key(room) {
                    when (room) {
                        0 -> RoomLocks(ctx, hintTarget)
                        1 -> RoomSounds(ctx, hintTarget)
                        else -> RoomPanel(ctx, hintTarget)
                    }
                }
            }

            val arrowSize = 56.dp
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                BbArrow(false, room > 0, arrowSize, "busyboard_prev_btn", haptics) { goTo(room - 1) }
                Row(
                    Modifier
                        .weight(1f)
                        .background(ColorWhite, ShapeCard)
                        .border(BorderStroke(2.5.dp, ColorInk), ShapeCard)
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    for (i in 0 until BB_ROOMS) {
                        val selected = i == room
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(ShapeButton)
                                .background(if (selected) ColorYellow else ColorBgSoft, ShapeButton)
                                .plasticineClickable(haptics = haptics) { goTo(i) }
                                .padding(vertical = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            BbRoomIcon(i, 22.dp)
                            Text(text = BB_ROOM_INFO[i].label, fontSize = 11.sp, color = ColorInk, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                BbArrow(true, room < BB_ROOMS - 1, arrowSize, "busyboard_next_btn", haptics) { goTo(room + 1) }
            }
        }
    }
}

@Composable
private fun BbArrow(
    arrowRight: Boolean,
    enabled: Boolean,
    sizeDp: Dp,
    tag: String,
    haptics: Haptics,
    onClick: () -> Unit
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(sizeDp)
            .border(BorderStroke(3.dp, ColorInk), ShapeButton)
            .background(if (enabled) ColorOrange else ColorBgSoft, ShapeButton)
            .clip(ShapeButton)
            .plasticineClickable(enabled = enabled, haptics = haptics, onClick = onClick)
            .testTag(tag)
    ) {
        // Рисованная стрелка вместо текстовых символов «◀» и «▶»: одинаковый вес и размер на любом шрифте.
        ToyIconBack(
            modifier = Modifier
                .size(sizeDp * 0.52f)
                .graphicsLayer { rotationZ = if (arrowRight) 180f else 0f },
            color = if (enabled) ColorInk else ColorInk.copy(alpha = 0.3f)
        )
    }
}

// ───────────────────────── комнаты ─────────────────────────

@Composable
private fun RoomLocks(ctx: BbCtx, hint: BbElement?) {
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            BbCard("Задвижка", hint == BbElement.LATCH, Color(0xFFFFE0B2), Modifier.weight(1f).fillMaxHeight()) { BbLatch(ctx) }
            BbCard("Выключатель", hint == BbElement.SWITCH, Color(0xFFFFF59D), Modifier.weight(1f).fillMaxHeight()) { BbSwitch(ctx) }
        }
        Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            BbCard("Молния", hint == BbElement.ZIPPER, Color(0xFFBBDEFB), Modifier.weight(1f).fillMaxHeight()) { BbZipper(ctx) }
            BbCard("Замок", hint == BbElement.KEYLOCK, Color(0xFFFFCCBC), Modifier.weight(1f).fillMaxHeight()) { BbKeyLock(ctx) }
        }
    }
}

@Composable
private fun RoomSounds(ctx: BbCtx, hint: BbElement?) {
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            BbCard("Шестерёнки", hint == BbElement.GEARS, Color(0xFFC8E6C9), Modifier.weight(1f).fillMaxHeight()) { BbGears(ctx) }
            BbCard("Счёты", hint == BbElement.ABACUS, Color(0xFFFFE0B2), Modifier.weight(1f).fillMaxHeight()) { BbAbacus(ctx) }
        }
        Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            BbCard("Ксилофон", hint == BbElement.XYLOPHONE, Color(0xFFE1BEE7), Modifier.weight(1f).fillMaxHeight()) { BbXylophone(ctx) }
            BbCard("Колесо", hint == BbElement.WHEEL, Color(0xFFB3E5FC), Modifier.weight(1f).fillMaxHeight()) { BbWheel(ctx) }
        }
    }
}

@Composable
private fun RoomPanel(ctx: BbCtx, hint: BbElement?) {
    BbCard("Электрощиток", hint == BbElement.PANEL, Color(0xFF263238), Modifier.fillMaxSize()) { BbPanelBoard(ctx) }
}
