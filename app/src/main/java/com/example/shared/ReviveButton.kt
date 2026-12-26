package com.example.shared

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.BuildConfig
import com.example.shared.i18n.Text
import kotlinx.coroutines.delay

/**
 * Кнопка «Продолжить» на экране гибели. Одна на забег ([ReviveGate.PER_RUN]): [used] — сколько уже потрачено.
 * Пока ролик грузится, кнопка видна, но неактивна; без сети её нет.
 */
@Composable
fun ReviveButton(used: Int, modifier: Modifier = Modifier, onRevive: () -> Unit) {
    if (used >= ReviveGate.PER_RUN) return
    val gate = LocalReviveGate.current
    var offer by remember { mutableStateOf(gate.offer()) }
    var error by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) {
        var seconds = 0
        while (true) {
            offer = gate.offer()
            // неудачная загрузка повторяется, пока открыт экран
            if (offer == ReviveOffer.LOADING && seconds % 3 == 0) gate.prepare()
            error = gate.lastError()
            seconds++
            delay(1000)
        }
    }
    if (offer == ReviveOffer.NONE) return
    val ready = offer != ReviveOffer.LOADING
    val shape = RoundedCornerShape(24.dp)
    Column(
        modifier
            .padding(vertical = 6.dp)
            .defaultMinSize(minWidth = 210.dp, minHeight = 56.dp)
            .clip(shape)
            .background(if (ready) Color(0xFF2E9E4F) else Color(0xFF8D8D8D))
            .border(3.dp, Color.White, shape)
            .clickable(enabled = ready) { gate.run(onRevive) }
            .padding(horizontal = 22.dp, vertical = 8.dp)
            .testTag("revive_button"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            if (ready) "Продолжить ▶" else "Реклама загружается…",
            fontSize = if (ready) 18.sp else 14.sp, fontWeight = FontWeight.Black, color = Color.White
        )
        if (offer == ReviveOffer.AD) Text("смотреть рекламу", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White)
        val e = error
        if (BuildConfig.DEBUG && !ready && e != null) {
            Text(e, fontSize = 9.sp, color = Color.White, textAlign = TextAlign.Center, modifier = Modifier.widthIn(max = 230.dp))
        }
    }
}
