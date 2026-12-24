package app.duely.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sign
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

@Stable
class FlipState(private val scope: CoroutineScope) {
    private val animatable = Animatable(0f)
    private var target = 0
    private var dragOrigin = 0
    private var dragPosition = 0f

    val position: Float get() = animatable.value
    val bottomPage by derivedStateOf { floor(animatable.value).toInt() }
    val currentPage by derivedStateOf { animatable.value.roundToInt() }
    val isMoving: Boolean get() = animatable.isRunning

    fun flipOf(page: Int): Float = (animatable.value - page).coerceIn(0f, 1f)

    fun flipBy(pages: Int) = flipTo(target + pages)

    fun flipTo(page: Int, velocity: Float = animatable.velocity) {
        target = page
        scope.launch {
            val distance = page - animatable.value
            if (abs(distance) > MaxAnimatedPages) {
                animatable.snapTo(page - sign(distance) * MaxAnimatedPages)
            }
            animatable.animateTo(page.toFloat(), FlipSpring, velocity)
        }
    }

    fun startDrag() {
        dragOrigin = target
        dragPosition = animatable.value
    }

    fun dragBy(pages: Float) {
        dragPosition = (dragPosition + pages).coerceIn(dragOrigin - 1f, dragOrigin + 1f)
        val next = dragPosition
        scope.launch { animatable.snapTo(next) }
    }

    fun endDrag(velocity: Float) {
        val moved = dragPosition - dragOrigin
        val page = when {
            abs(velocity) > FlingPagesPerSecond -> if (velocity > 0) floor(dragPosition).toInt() + 1 else floor(dragPosition).toInt()
            abs(moved) > 0.3f -> dragOrigin + sign(moved).toInt()
            else -> dragOrigin
        }
        flipTo(page.coerceIn(dragOrigin - 1, dragOrigin + 1), velocity.coerceIn(-6f, 6f))
    }

    private companion object {
        const val MaxAnimatedPages = 3
        const val FlingPagesPerSecond = 0.8f
        val FlipSpring = spring(Spring.DampingRatioNoBouncy, 85f, 0.0005f)
    }
}

@Composable
fun rememberFlipState(): FlipState {
    val scope = rememberCoroutineScope()
    return remember { FlipState(scope) }
}
