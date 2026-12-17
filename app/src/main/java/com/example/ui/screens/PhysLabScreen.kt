package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.ui.draw.shadow
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.border
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.audio.SoundEffectPlayer
import com.example.data.GameRepository
import com.example.physlab.PhysAudio
import com.example.physlab.PhysLabView
import com.example.physlab.Sim
import com.example.physlab.core.ShapeKit
import com.example.physlab.gl.SandboxRenderer
import com.example.shared.IslandBlue
import com.example.shared.IslandOrange
import com.example.shared.IslandPink
import com.example.shared.IslandPurple
import com.example.shared.IslandTeal
import com.example.shared.IslandYellow
import com.example.shared.SoundManager
import com.example.shared.rememberHaptics

private val SOUND_NAMES = arrayOf("pl_thump", "pl_pluck", "pl_whoosh", "pl_boom", "pl_tick", "pl_zap")
private val SOUND_GAP_MS = longArrayOf(45, 60, 80, 150, 40, 80)

/** Звук комнаты через общий SoundManager: готовые ogg, частые удары прореживаются. */
private class PhysAudioAdapter(private val sm: SoundManager) : PhysAudio {
    private val last = LongArray(SOUND_NAMES.size)
    override fun play(kind: Int, vol: Float, pan: Float, rateMul: Float) {
        val k = kind.coerceIn(0, SOUND_NAMES.size - 1)
        val now = System.currentTimeMillis()
        if (now - last[k] < SOUND_GAP_MS[k]) return
        last[k] = now
        sm.playFxRaw(SOUND_NAMES[k], (vol * 1.2f).coerceIn(0.05f, 0.9f), rateMul.coerceIn(0.6f, 1.8f))
    }
}

private class Tool(val id: Int, val icon: PhysIcon, val color: Color)
private class SceneBtn(val key: String, val icon: PhysIcon)

// Магнит убран: детям непонятен, а «притягивание» выглядело как баг.
private val TOOLS = listOf(
    Tool(Sim.T_SPAWN, PhysIcon.SPAWN, IslandOrange),
    Tool(Sim.T_GRAB, PhysIcon.GRAB, IslandTeal),
    Tool(Sim.T_THROW, PhysIcon.THROW, IslandPink),
    Tool(Sim.T_BLAST, PhysIcon.BLAST, IslandPurple)
)
private val SHAPES = listOf(
    ShapeKit.SPHERE to PhysIcon.SPHERE, ShapeKit.BOX to PhysIcon.BOX, ShapeKit.CYLINDER to PhysIcon.CYLINDER,
    ShapeKit.CONE to PhysIcon.CONE, ShapeKit.PYRAMID to PhysIcon.PYRAMID
)
private val SCENES = listOf(
    SceneBtn("tower", PhysIcon.TOWER), SceneBtn("bowling", PhysIcon.BOWLING), SceneBtn("pyramid", PhysIcon.STAIRS),
    SceneBtn("domino", PhysIcon.DOMINO), SceneBtn("zero", PhysIcon.BUBBLES)
)

/**
 * «Кубики-физика»: 3D-песочница на собственном физическом движке (из ФизЛаба) и OpenGL ES 3.0.
 * Для малышей — пять крупных кнопок: ставить фигуры, хватать и бросать, прицельно бросать, «бум».
 * Слева-справа — готовые сцены (башня, боулинг, пирамида, домино, невесомость) и «дождь» из фигур.
 * Ни очков, ни текста; всё, что упало, можно собрать заново.
 */
@Composable
fun PhysLabScreen(repository: GameRepository, soundPlayer: SoundEffectPlayer) {
    val context = LocalContext.current
    val soundManager = remember(soundPlayer) { SoundManager.getInstance(context, soundPlayer) }
    val haptics = rememberHaptics()
    val lifecycleOwner = LocalLifecycleOwner.current

    val renderer = remember {
        // состояние исходного ФизЛаба глобальное: перед входом ставим детские значения
        Sim.tool = Sim.T_SPAWN; Sim.shape = ShapeKit.BOX; Sim.size = 1.15f; Sim.density = 1f
        Sim.material = 2; Sim.colorIndex = -1; Sim.gravity = 9.8f; Sim.restitution = 0.4f; Sim.friction = 0.5f
        Sim.speed = 20f; Sim.timeScale = 1f; Sim.paused = false; Sim.muted = false; Sim.flat = false
        Sim.theme = 3; Sim.quality = 1; Sim.autoQ = true; Sim.trails = false; Sim.spin = true
        Sim.cmds.clear(); Sim.events.clear()
        SandboxRenderer(PhysAudioAdapter(soundManager)) { ms ->
            try { haptics.vibrate(ms.toLong()) } catch (_: Exception) { /* вибро — best-effort */ }
        }
    }
    val view = remember { PhysLabView(context, renderer) }
    var tool by remember { mutableIntStateOf(Sim.T_SPAWN) }
    var shape by remember { mutableIntStateOf(ShapeKit.BOX) }

    LaunchedEffect(Unit) {
        soundManager.preloadRaw(SOUND_NAMES.toList())
        view.queueEvent { renderer.scene("tower") }
        // сообщения-«тосты» исходного приложения ребёнку не нужны; очередь только разгребаем
        while (true) {
            Sim.events.clear()
            kotlinx.coroutines.delay(500)
        }
    }
    DisposableEffect(lifecycleOwner) {
        val obs = LifecycleEventObserver { _, e ->
            if (e == Lifecycle.Event.ON_RESUME) view.onResume()
            if (e == Lifecycle.Event.ON_PAUSE) view.onPause()
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(obs)
            view.onPause()
        }
    }

    Box(Modifier.fillMaxSize().background(Color(0xFF8CCBF5)).testTag("physlab_root")) {
        AndroidView(factory = { view }, modifier = Modifier.fillMaxSize())

        // правая колонка: сцены, дождь, «заново»
        Column(
            Modifier.align(Alignment.CenterEnd).padding(end = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            for (s in SCENES) RoundBtn(s.icon, IslandBlue, false) { view.queueEvent { renderer.scene(s.key) } }
            RoundBtn(PhysIcon.RAIN, IslandTeal, false) { view.queueEvent { renderer.rain() } }
            RoundBtn(PhysIcon.CLEAR, IslandOrange, false) { view.queueEvent { renderer.clearWorld() } }
        }

        Column(
            Modifier.align(Alignment.BottomCenter).padding(bottom = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (tool == Sim.T_SPAWN || tool == Sim.T_THROW) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    for ((id, ic) in SHAPES) RoundBtn(ic, IslandYellow, shape == id) { shape = id; Sim.shape = id }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                for (t in TOOLS) RoundBtn(t.icon, t.color, tool == t.id) { tool = t.id; Sim.tool = t.id }
            }
        }
    }
}

@Composable
private fun RoundBtn(icon: PhysIcon, color: Color, selected: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(18.dp)
    Box(
        Modifier
            .size(if (selected) 62.dp else 56.dp)
            .shadow(if (selected) 6.dp else 3.dp, shape, ambientColor = Color(0xFF794F27), spotColor = Color(0xFF794F27))
            .clip(shape)
            .background(if (selected) color else Color.White.copy(alpha = 0.92f))
            .border(2.dp, color, shape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.size(32.dp)) { drawPhysIcon(icon, if (selected) Color.White else color, size.minDimension) }
    }
}
