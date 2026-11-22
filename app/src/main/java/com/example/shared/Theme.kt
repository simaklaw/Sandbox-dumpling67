package com.example.shared

import androidx.compose.animation.core.*
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Typography
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// ==========================================================
// 🎨 "SOFT PLASTICINE" COLORS
// ==========================================================
val ColorBg = Color(0xFFFBF4EA)
val ColorBgSoft = Color(0xFFF1E3D8)
val ColorInk = Color(0xFF52372F)
val ColorPink = Color(0xFFFF8FB1)
val ColorYellow = Color(0xFFF8C95C)
val ColorBlue = Color(0xFF7FC8FF)
val ColorGreen = Color(0xFF8EDC9D)
val ColorOrange = Color(0xFFFFB36B)
val ColorPurple = Color(0xFFB79CFF)
val ColorWhite = Color(0xFFFFFFFF)

// ==========================================================
// 🏝️ ПАЛИТРА «ОСТРОВА» (по мотивам animal-island-ui, MIT, github.com/guokaigdg/animal-island-ui)
// Тёплые пастельные «плитки приложений», тёплая тень вместо чёрной, мягкий easing.
// ==========================================================
val IslandPink = Color(0xFFF8A6B2)
val IslandPurple = Color(0xFFB77DEE)
val IslandBlue = Color(0xFF889DF0)
val IslandYellow = Color(0xFFF7CD67)
val IslandOrange = Color(0xFFE59266)
val IslandTeal = Color(0xFF82D5BB)
val IslandGreen = Color(0xFF8AC68A)
val IslandBrown = Color(0xFF794F27)
/** Тёплая коричневая тень (никогда не чёрная): 0xFF3D3428 с нужной прозрачностью. */
val IslandShadow = Color(0xFF3D3428)
/** Единая кривая движения: плавно, без рывков (0,15–0,35 с). */
val IslandEasing = androidx.compose.animation.core.CubicBezierEasing(0.4f, 0f, 0.2f, 1f)

// ==========================================================
// 📐 CORNER SHAPES
// ==========================================================
val ShapeCard = RoundedCornerShape(32.dp)
val ShapeButton = RoundedCornerShape(28.dp)
val ShapeSmall = RoundedCornerShape(20.dp)

/**
 * «Ласточкин хвост»: плашка-лента с V-вырезами на обоих концах (заголовок Title в animal-island-ui).
 * [notch] — глубина выреза в долях высоты.
 */
class SwallowtailShape(private val notch: Float = 0.32f) : androidx.compose.ui.graphics.Shape {
    override fun createOutline(
        size: androidx.compose.ui.geometry.Size,
        layoutDirection: androidx.compose.ui.unit.LayoutDirection,
        density: androidx.compose.ui.unit.Density
    ): androidx.compose.ui.graphics.Outline {
        val n = size.height * notch
        val path = androidx.compose.ui.graphics.Path().apply {
            moveTo(0f, 0f)
            lineTo(size.width, 0f)
            lineTo(size.width - n, size.height / 2f)
            lineTo(size.width, size.height)
            lineTo(0f, size.height)
            lineTo(n, size.height / 2f)
            close()
        }
        return androidx.compose.ui.graphics.Outline.Generic(path)
    }
}

// ==========================================================
// ✍️ TYPOGRAPHY
// ==========================================================
val PlayTypography = Typography(
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        color = ColorInk
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 20.sp,
        color = ColorInk
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 16.sp,
        color = ColorInk
    )
)

// ==========================================================
// ✨ PLASTICINE PRESS ANIMATION MODIFIER
// ==========================================================
fun Modifier.plasticineClickable(
    enabled: Boolean = true,
    haptics: Haptics = Haptics(),
    onClick: () -> Unit
): Modifier = composed {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    // Haptics and sound play on press
    LaunchedEffect(isPressed) {
        if (isPressed) {
            haptics.vibrateShort()
        }
    }

    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.92f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "scale"
    )

    val translationY by animateFloatAsState(
        targetValue = if (isPressed) 6f else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "translationY"
    )

    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
            this.translationY = translationY
        }
        .clickable(
            interactionSource = interactionSource,
            indication = null,
            enabled = enabled,
            onClick = onClick
        )
}
