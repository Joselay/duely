package app.duely.ui

import android.animation.ValueAnimator
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.util.lerp
import kotlin.math.PI
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

object Motion {
    val EaseOut = CubicBezierEasing(0.23f, 1f, 0.32f, 1f)
    val EaseInOut = CubicBezierEasing(0.77f, 0f, 0.175f, 1f)
    val Ease = CubicBezierEasing(0.25f, 0.1f, 0.25f, 1f)

    const val PressScale = 0.97f
    const val EnterScale = 0.95f
    const val PressMillis = 120
    const val ReleaseMillis = 160
    const val ColorMillis = 150
    const val MoveMillis = 200
    const val EnterMillis = 180
    const val ExitMillis = 130
    const val ReducedMillis = 200

    fun stiffness(response: Float): Float = (2.0 * PI / response).let { (it * it).toFloat() }

    fun <T> settle(response: Float, damping: Float = 1f, threshold: T? = null): SpringSpec<T> =
        spring(damping, stiffness(response), threshold)
}

object FullMotion : MotionDurationScale {
    override val scaleFactor: Float get() = 1f
}

@Composable
fun rememberReducedMotion(): Boolean {
    var reduced by remember { mutableStateOf(!ValueAnimator.areAnimatorsEnabled()) }
    DisposableEffect(Unit) {
        val listener = ValueAnimator.DurationScaleChangeListener { reduced = it == 0f }
        ValueAnimator.registerDurationScaleChangeListener(listener)
        onDispose { ValueAnimator.unregisterDurationScaleChangeListener(listener) }
    }
    return reduced
}

@Composable
fun Modifier.softFade(key: Any?, active: Boolean, from: Float = 0.4f, onEnter: Boolean = false): Modifier {
    val seen = remember { booleanArrayOf(onEnter) }
    val fade = remember(key) { Animatable(if (active && seen[0]) from else 1f).also { seen[0] = true } }
    LaunchedEffect(fade) {
        withContext(FullMotion) { fade.animateTo(1f, tween(Motion.ReducedMillis, easing = Motion.EaseOut)) }
    }
    return graphicsLayer {
        alpha = fade.value
        compositingStrategy = CompositingStrategy.ModulateAlpha
    }
}

@Stable
class PressState(private val scope: CoroutineScope) {
    private val animatable = Animatable(0f)
    private var job: Job? = null

    val amount: Float get() = animatable.value

    fun down() {
        job?.cancel()
        job = scope.launch { animatable.animateTo(1f, tween(Motion.PressMillis, easing = Motion.EaseOut)) }
    }

    fun up(cancelled: Boolean = false) {
        val pressing = job
        job = scope.launch {
            if (!cancelled) pressing?.join()
            animatable.animateTo(0f, tween(Motion.ReleaseMillis, easing = Motion.EaseOut))
        }
    }
}

@Composable
fun rememberPressState(source: InteractionSource? = null): PressState {
    val scope = rememberCoroutineScope()
    val press = remember { PressState(scope) }
    if (source != null) {
        LaunchedEffect(source) {
            source.interactions.collect {
                when (it) {
                    is PressInteraction.Press -> press.down()
                    is PressInteraction.Release -> press.up()
                    is PressInteraction.Cancel -> press.up(cancelled = true)
                }
            }
        }
    }
    return press
}

@Composable
fun Modifier.pressable(
    role: Role? = Role.Button,
    enabled: Boolean = true,
    scale: Float = Motion.PressScale,
    onClick: () -> Unit,
): Modifier {
    val source = remember { MutableInteractionSource() }
    val press = rememberPressState(source)
    return this
        .graphicsLayer {
            val zoom = lerp(1f, scale, press.amount)
            scaleX = zoom
            scaleY = zoom
        }
        .clickable(source, null, enabled, role = role, onClick = onClick)
}
