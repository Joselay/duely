package app.duely.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.sp
import app.duely.formatCents

private val AmountStyle = textStyle(48.sp, FontWeight.SemiBold, family = InterDisplay)

private class AmountTrend(var cents: Long, var direction: Int)

@Composable
fun RollingAmount(cents: Long, modifier: Modifier = Modifier) {
    val trend = remember { AmountTrend(cents, 1) }
    if (trend.cents != cents) {
        trend.direction = if (cents > trend.cents) 1 else -1
        trend.cents = cents
    }
    val text = formatCents(cents)
    Row(modifier.clearAndSetSemantics { contentDescription = text }) {
        text.forEachIndexed { index, char ->
            val slot = text.length - index
            key(slot) {
                AnimatedContent(
                    targetState = char,
                    transitionSpec = {
                        val direction = trend.direction
                        val stiffness = 320f - 28f * (slot % 6)
                        val motion = spring<IntOffset>(0.78f, stiffness)
                        (slideInVertically(motion) { it * direction * 3 / 4 } + fadeIn(spring(stiffness = stiffness)))
                            .togetherWith(
                                slideOutVertically(motion) { -it * direction * 3 / 4 } +
                                    fadeOut(spring(stiffness = Spring.StiffnessMedium)),
                            )
                            .using(SizeTransform(clip = false))
                    },
                    label = "digit",
                ) { value ->
                    BasicText(value.toString(), style = AmountStyle)
                }
            }
        }
    }
}
