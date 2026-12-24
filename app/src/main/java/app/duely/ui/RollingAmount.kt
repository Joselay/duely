package app.duely.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.sp
import app.duely.formatCents

private val AmountStyle = textStyle(48.sp, FontWeight.SemiBold, family = InterDisplay)
private val RollEasing = CubicBezierEasing(0.45f, 0f, 0.2f, 1f)
private const val RollMillis = 300
private val RollDelays = intArrayOf(0, 50, 90, 120, 140)

private class AmountRoll(var cents: Long) {
    var direction = 1
    var delays = emptyMap<Int, Int>()
}

@Composable
fun RollingAmount(cents: Long, modifier: Modifier = Modifier) {
    val roll = remember { AmountRoll(cents) }
    val text = formatCents(cents)
    if (roll.cents != cents) {
        val old = formatCents(roll.cents)
        roll.direction = if (cents > roll.cents) 1 else -1
        roll.delays = text.indices
            .map { text.length - it }
            .filter { slot -> old.getOrNull(old.length - slot) != text[text.length - slot] }
            .withIndex()
            .associate { (order, slot) -> slot to RollDelays[order.coerceAtMost(RollDelays.lastIndex)] }
        roll.cents = cents
    }
    Row(modifier.clearAndSetSemantics { contentDescription = text }) {
        text.forEachIndexed { index, char ->
            val slot = text.length - index
            key(slot) {
                AnimatedContent(
                    targetState = char,
                    modifier = if (char.isDigit()) Modifier.rollingWindow() else Modifier,
                    transitionSpec = {
                        val direction = roll.direction
                        val delay = roll.delays[slot] ?: 0
                        val motion = tween<IntOffset>(RollMillis, delay, RollEasing)
                        ContentTransform(
                            slideInVertically(motion) { it * direction },
                            slideOutVertically(motion) { -it * direction },
                            sizeTransform = SizeTransform(clip = false) { _, _ ->
                                tween<IntSize>(RollMillis, delay, RollEasing)
                            },
                        )
                    },
                    label = "digit",
                ) { value ->
                    BasicText(value.toString(), style = AmountStyle)
                }
            }
        }
    }
}

private fun Modifier.rollingWindow() = this
    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    .drawWithCache {
        val mask = Brush.verticalGradient(
            0f to Color.Transparent,
            0.18f to Color.Black,
            0.82f to Color.Black,
            1f to Color.Transparent,
        )
        onDrawWithContent {
            drawContent()
            drawRect(mask, blendMode = BlendMode.DstIn)
        }
    }
