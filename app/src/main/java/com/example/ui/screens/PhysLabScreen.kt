package com.example.ui.screens

import android.os.SystemClock
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.*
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
import com.example.shared.SoundManager
import com.example.shared.rememberHaptics

private val SOUND_NAMES = listOf("pl_thump", "pl_pluck", "pl_whoosh", "pl_boom", "pl_tick")
private class PhysAudioAdapter(private val sm: SoundManager) : PhysAudio {
    private val gate = ToySoundGate()
    override fun play(kind: Int, vol: Float, pan: Float, rateMul: Float) {
        val level = gate.volume(kind, vol, SystemClock.elapsedRealtime())
        if (level > 0f) sm.playFxRaw(SOUND_NAMES[kind], level, rateMul.coerceIn(0.8f, 1.2f))
    }
}

private class Choice(val id: Int, val icon: PhysIcon, val label: String, val color: Color = Color(0xFF247D86))
private val tools = listOf(
    Choice(Sim.T_SPAWN, PhysIcon.SPAWN, "Поставить", Color(0xFFBD5D16)),
    Choice(Sim.T_GRAB, PhysIcon.GRAB, "Взять", Color(0xFF3265AD)),
    Choice(Sim.T_THROW, PhysIcon.THROW, "Бросить", Color(0xFFAD4470))
)
private val shapes = listOf(
    Choice(ShapeKit.SPHERE, PhysIcon.SPHERE, "Шар"), Choice(ShapeKit.BOX, PhysIcon.BOX, "Куб"),
    Choice(ShapeKit.CYLINDER, PhysIcon.CYLINDER, "Цилиндр"), Choice(ShapeKit.CONE, PhysIcon.CONE, "Конус"),
    Choice(ShapeKit.PYRAMID, PhysIcon.PYRAMID, "Пирамида")
)

@Composable
fun PhysLabScreen(repository: GameRepository, soundPlayer: SoundEffectPlayer) {
    val context = LocalContext.current
    val soundManager = remember(soundPlayer) { SoundManager.getInstance(context, soundPlayer) }
    val haptics = rememberHaptics()
    val lifecycleOwner = LocalLifecycleOwner.current
    val renderer = remember {
        Sim.tool = Sim.T_SPAWN; Sim.shape = ShapeKit.BOX; Sim.size = 1.15f; Sim.density = 1f
        Sim.material = 2; Sim.colorIndex = -1; Sim.gravity = 9.8f; Sim.restitution = 0.4f; Sim.friction = 0.5f
        Sim.speed = 13f; Sim.timeScale = 1f; Sim.paused = false; Sim.muted = false; Sim.flat = false
        Sim.grid = false; Sim.theme = 3; Sim.quality = 1; Sim.autoQ = true; Sim.trails = false; Sim.spin = true
        Sim.cmds.clear(); Sim.events.clear()
        SandboxRenderer(PhysAudioAdapter(soundManager)) { ms ->
            try { haptics.vibrate(ms.toLong()) } catch (_: Exception) { /* optional */ }
        }
    }
    val view = remember { PhysLabView(context, renderer) }
    var tool by remember { mutableIntStateOf(Sim.T_SPAWN) }
    var shape by remember { mutableIntStateOf(ShapeKit.BOX) }
    var expanded by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        soundManager.preloadRaw(SOUND_NAMES)
        view.queueEvent { renderer.scene("tower") }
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
    fun scene(key: String) {
        expanded = false
        view.queueEvent { renderer.scene(key) }
    }
    Box(Modifier.fillMaxSize().background(Color(0xFFE8F3FF)).testTag("physlab_root")) {
        AndroidView(factory = { view }, modifier = Modifier.fillMaxSize())
        Column(
            Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 8.dp)
                .clip(RoundedCornerShape(24.dp)).background(Color(0xEAF1FAFF)).padding(vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (expanded) ToyRow {
                ToyButton(PhysIcon.TOWER, "Башня") { scene("tower") }
                ToyButton(PhysIcon.BOWLING, "Боулинг") { scene("bowling") }
                ToyButton(PhysIcon.STAIRS, "Постройка-пирамида") { scene("pyramid") }
                ToyButton(PhysIcon.RAIN, "Дождь из игрушек") { expanded = false; view.queueEvent { renderer.rain() } }
                ToyButton(PhysIcon.CLEAR, "Убрать все игрушки", Color(0xFFAD4470)) {
                    expanded = false; view.queueEvent { renderer.clearWorld() }
                }
            } else if (tool != Sim.T_GRAB) ToyRow {
                for (s in shapes) ToyButton(s.icon, s.label, s.color, shape == s.id) {
                    shape = s.id
                    view.queueEvent { Sim.shape = s.id }
                }
            }
            ToyRow {
                for (t in tools) ToyButton(t.icon, t.label, t.color, tool == t.id) {
                    expanded = false; tool = t.id
                    view.queueEvent { Sim.tool = t.id }
                }
                ToyButton(PhysIcon.DOMINO, if (expanded) "Закрыть сцены" else "Сцены и уборка", Color(0xFF7250A3), expanded) {
                    expanded = !expanded
                }
            }
        }
    }
}

@Composable
private fun ToyRow(content: @Composable RowScope.() -> Unit) {
    Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp), content = content)
}

@Composable
private fun ToyButton(icon: PhysIcon, label: String, color: Color = Color(0xFF3265AD), active: Boolean = false, onClick: () -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    Box(Modifier.size(52.dp).shadow(2.dp, shape).clip(shape)
        .background(if (active) color else Color.White)
        .border(if (active) 3.dp else 1.dp, if (active) Color(0xFF203F5B) else color, shape)
        .semantics { contentDescription = label; selected = active }
        .clickable(role = Role.Button, onClick = onClick), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(30.dp)) { drawPhysIcon(icon, if (active) Color.White else color, size.minDimension) }
    }
}
