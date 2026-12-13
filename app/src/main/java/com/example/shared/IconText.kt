package com.example.shared

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import com.example.shared.i18n.Text

/** Подпись с иконкой Tabler вместо эмодзи: цвет иконки равен цвету текста, размер идёт от размера шрифта. */
@Composable
fun IconText(
    icon: ImageVector,
    text: String,
    fontSize: TextUnit,
    color: Color,
    fontWeight: FontWeight = FontWeight.Bold,
    modifier: Modifier = Modifier,
) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally)) {
        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size((fontSize.value * 1.2f).dp))
        Text(text, fontSize = fontSize, fontWeight = fontWeight, color = color, maxLines = 1)
    }
}
