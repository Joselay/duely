package app.duely.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sign
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

@Stable
class FlipState(private val scope: CoroutineScope) {
    private val animatable = Animatable(0f, visibilityThreshold = 0.0005f)
    private var target = 0
    private var dragOrigin = 0
    private var dragPosition = 0f

    var reducedMotion by mutableStateOf(false)

    val position: Float get() = animatable.value
    val bottomPage by derivedStateOf { floor(animatable.value).toInt() }
    val currentPage by derivedStateOf { animatable.value.roundToInt() }

    var settledPage by mutableIntStateOf(0)
        private set

    fun flipOf(page: Int): Float = (animatable.value - page).coerceIn(0f, 1f)

    fun flipBy(pages: Int) = flipTo(target + pages)

    fun flipTo(page: Int) = animateTo(page) { remaining ->
        if (reducedMotion) {
            tween(Motion.ReducedMillis, easing = Motion.EaseOut)
        } else {
            val speed = 1f + 0.6f * max(0f, remaining - 1f)
            tween((PageMillis * remaining / speed).roundToInt(), easing = LinearEasing)
        }
    }

    fun startDrag() {
        dragPosition = animatable.value
        dragOrigin = dragPosition.roundToInt()
    }

    fun dragBy(pages: Float) {
        dragPosition += pages
        val moved = dragPosition - dragOrigin
        val next = dragOrigin + sign(moved) * (abs(moved).coerceAtMost(1f) + rubberBand(abs(moved) - 1f))
        scope.launch { animatable.snapTo(next) }
    }

    fun endDrag(velocity: Float) {
        val projected = (dragPosition + velocity * MomentumSeconds).roundToInt()
        val page = projected.coerceIn(dragOrigin - 1, dragOrigin + 1)
        animateTo(page, velocity) { Motion.settle(ReleaseResponse) }
    }

    private fun animateTo(page: Int, velocity: Float = 0f, spec: (Float) -> AnimationSpec<Float>) {
        target = page
        scope.launch(if (reducedMotion) FullMotion else EmptyCoroutineContext) {
            val reach = if (reducedMotion) 1 else MaxAnimatedPages
            val distance = page - animatable.value
            if (abs(distance) > reach) animatable.snapTo(page - sign(distance) * reach)
            val remaining = page - animatable.value
            val limit = abs(remaining) * ReleaseSpeed
            animatable.animateTo(page.toFloat(), spec(abs(remaining)), velocity.coerceIn(-limit, limit)) {
                if (abs(value - page) < 0.02f) settledPage = page
            }
            settledPage = page
        }
    }

    private fun rubberBand(overshoot: Float): Float =
        if (overshoot <= 0f) 0f else overshoot * EdgeGive * 0.55f / (EdgeGive + 0.55f * overshoot)

    private companion object {
        const val MaxAnimatedPages = 3
        const val PageMillis = 733f
        const val MomentumSeconds = 0.499f
        const val ReleaseResponse = 0.5f
        const val ReleaseSpeed = 12.5f
        const val EdgeGive = 0.2f
    }
}

@Composable
fun rememberFlipState(reducedMotion: Boolean): FlipState {
    val scope = rememberCoroutineScope()
    return remember { FlipState(scope) }.also { it.reducedMotion = reducedMotion }
}
