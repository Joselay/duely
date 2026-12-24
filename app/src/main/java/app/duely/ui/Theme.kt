package app.duely.ui

import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.tween
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.em
import app.duely.R

object Palette {
    val Ink = Color(0xFF141414)
    val Muted = Color(0xFF8A8A8E)
    val Faint = Color(0xFFC9C9CD)
    val Fill = Color(0xFFF2F2F4)
    val Paid = Color(0xFF2FAE7A)
    val Danger = Color(0xFFE5342B)
}

@OptIn(ExperimentalTextApi::class)
private fun interFont(weight: FontWeight, opticalSize: Float) = Font(
    resId = R.font.inter,
    weight = weight,
    variationSettings = FontVariation.Settings(
        FontVariation.weight(weight.weight),
        FontVariation.Setting("opsz", opticalSize),
    ),
)

private val Weights = listOf(FontWeight.Normal, FontWeight.Medium, FontWeight.SemiBold)

val Inter = FontFamily(Weights.map { interFont(it, 14f) })
val InterDisplay = FontFamily(Weights.map { interFont(it, 32f) })

fun textStyle(
    size: TextUnit,
    weight: FontWeight = FontWeight.Normal,
    color: Color = Palette.Ink,
    family: FontFamily = Inter,
) = TextStyle(
    fontFamily = family,
    fontSize = size,
    fontWeight = weight,
    color = color,
    letterSpacing = (-0.015).em,
)

private object SheetMotion : MotionScheme {
    override fun <T> defaultSpatialSpec(): FiniteAnimationSpec<T> = Motion.settle(0.3f)
    override fun <T> fastSpatialSpec(): FiniteAnimationSpec<T> = Motion.settle(0.25f)
    override fun <T> slowSpatialSpec(): FiniteAnimationSpec<T> = Motion.settle(0.4f)
    override fun <T> defaultEffectsSpec(): FiniteAnimationSpec<T> = tween(Motion.MoveMillis, easing = Motion.EaseOut)
    override fun <T> fastEffectsSpec(): FiniteAnimationSpec<T> = tween(Motion.ColorMillis, easing = Motion.EaseOut)
    override fun <T> slowEffectsSpec(): FiniteAnimationSpec<T> = tween(300, easing = Motion.EaseOut)
}

@Composable
fun DuelyTheme(content: @Composable () -> Unit) {
    val colors = lightColorScheme(
        primary = Palette.Ink,
        onPrimary = Color.White,
        secondaryContainer = Palette.Fill,
        onSecondaryContainer = Palette.Ink,
        surface = Color.White,
        onSurface = Palette.Ink,
        onSurfaceVariant = Palette.Muted,
        surfaceContainer = Color.White,
        surfaceContainerLow = Color.White,
        surfaceContainerHigh = Color.White,
        surfaceContainerHighest = Palette.Fill,
        outlineVariant = Palette.Fill,
    )
    MaterialTheme(colorScheme = colors, motionScheme = SheetMotion, content = content)
}
