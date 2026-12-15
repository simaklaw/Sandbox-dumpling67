package com.example.ui.screens

import androidx.compose.runtime.Composable
import com.example.audio.SoundEffectPlayer
import com.example.data.GameRepository

/**
 * «Бешеный Дамплинг 67» (комната 5). Раньше сверху лежала плашка выбора режима (бегун / катапульта) поверх HUD;
 * катапульту убрали по просьбе — осталась одна игра, плашки больше нет.
 */
@Composable
fun FunnyRunningBoobaScreen(
    repository: GameRepository,
    soundPlayer: SoundEffectPlayer
) {
    PelmenRunnerScreen(repository = repository, soundPlayer = soundPlayer)
}
