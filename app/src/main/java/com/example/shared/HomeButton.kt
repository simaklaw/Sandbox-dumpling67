package com.example.shared

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import com.example.shared.i18n.Text
import kotlinx.coroutines.delay

@Composable
fun HomeButton(
    modifier: Modifier = Modifier,
    haptics: Haptics = rememberHaptics(),
    size: Dp = 80.dp,
    onClick: () -> Unit
) {
    var locked by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(34)
    val glaze = remember { Brush.verticalGradient(listOf(Color(0xFFFFEB9F), Color(0xFFFFBB48))) }
    Box(modifier.size(size).shadow(3.dp, shape).clip(shape).background(glaze)
        .border(1.5.dp, Color(0xFFFFF3CD), shape)
        .semantics { contentDescription = "Домой"; role = Role.Button }
        .plasticineClickable(enabled = !locked, haptics = haptics, onClick = {
            if (!locked) { locked = true; onClick() }
        }), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize(0.72f)) {
            val u = this.size.minDimension / 32f
            drawRoundRect(ColorInk, Offset(5*u, 12*u), Size(22*u, 18*u), CornerRadius(4*u))
            drawRoundRect(Color.White, Offset(7*u, 12*u), Size(18*u, 16*u), CornerRadius(2*u))
            drawRoundRect(ColorInk, Offset(12*u, 18*u), Size(8*u, 12*u), CornerRadius(3*u))
            val roof = Path().apply {
                moveTo(2*u, 15*u); lineTo(16*u, 3*u); lineTo(30*u, 15*u); close()
            }
            drawPath(roof, Color(0xFFED7861))
            drawPath(roof, ColorInk, style = androidx.compose.ui.graphics.drawscope.Stroke(2*u, join = StrokeJoin.Round))
        }
    }
    if (locked) LaunchedEffect(Unit) { delay(400); locked = false }
}

val GameTopBarHeight = 56.dp

@Composable
fun GameTopBar(title: String, haptics: Haptics, onHome: () -> Unit, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(GameTopBarHeight).background(ColorBgSoft).padding(horizontal = 8.dp),
        contentAlignment = Alignment.CenterStart) {
        HomeButton(haptics = haptics, size = 48.dp, onClick = onHome)
        Text(text = title, fontSize = 18.sp, fontWeight = FontWeight.Black, color = ColorInk,
            maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.align(Alignment.Center).padding(horizontal = 60.dp))
    }
}
