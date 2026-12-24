package app.duely.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.max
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

    var settledPage by mutableIntStateOf(0)
        private set

    fun flipOf(page: Int): Float = (animatable.value - page).coerceIn(0f, 1f)

    fun flipBy(pages: Int) = flipTo(target + pages)

    fun flipTo(page: Int, pagesPerSecond: Float = 0f) {
        target = page
        scope.launch {
            val distance = page - animatable.value
            if (abs(distance) > MaxAnimatedPages) {
                animatable.snapTo(page - sign(distance) * MaxAnimatedPages)
            }
            val remaining = abs(page - animatable.value)
            val speed = max(1f + 0.6f * max(0f, remaining - 1f), abs(pagesPerSecond) * PageMillis / 1000f)
            animatable.animateTo(page.toFloat(), tween((PageMillis * remaining / speed).roundToInt(), easing = LinearEasing)) {
                if (abs(value - page) < 0.02f) settledPage = page
            }
            settledPage = page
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
            abs(velocity) > FlingPagesPerSecond -> floor(dragPosition).toInt() + if (velocity > 0) 1 else 0
            abs(moved) > 0.3f -> dragOrigin + sign(moved).toInt()
            else -> dragOrigin
        }
        flipTo(page.coerceIn(dragOrigin - 1, dragOrigin + 1), velocity.coerceIn(-3f, 3f))
    }

    private companion object {
        const val MaxAnimatedPages = 3
        const val PageMillis = 733f
        const val FlingPagesPerSecond = 0.8f
    }
}

@Composable
fun rememberFlipState(): FlipState {
    val scope = rememberCoroutineScope()
    return remember { FlipState(scope) }
}
