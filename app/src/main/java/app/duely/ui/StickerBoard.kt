package app.duely.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import app.duely.Charge
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val SheetClearMillis = 180L
private const val LandResponse = 0.35f
private const val LandDamping = 0.7f

private typealias DayCharges = Map<Int, List<Charge>>

class StickerChange(val before: List<Charge>?, val after: List<Charge>?) {
    val progress = Animatable(0f)
}

class StickerBoard(private var current: DayCharges) {
    var changes: Map<Int, StickerChange> = emptyMap()
        private set

    fun update(next: DayCharges, animate: Boolean): Map<Int, StickerChange> {
        val changed = (current.keys + next.keys).filter { current[it].look() != next[it].look() }
        changes = if (animate) changed.associateWith { StickerChange(current[it], next[it]) } else emptyMap()
        current = next
        return changes
    }

    private fun List<Charge>?.look() = this?.map { Triple(it.subscription.id, it.subscription.brand, it.subscription.name) }
}

@Composable
fun rememberStickerChanges(byDay: DayCharges, visible: () -> Boolean, onLand: () -> Unit): Map<Int, StickerChange> {
    val board = remember { StickerBoard(byDay) }
    val land by rememberUpdatedState(onLand)
    val changes = remember(byDay) { board.update(byDay, visible()) }
    LaunchedEffect(changes) {
        if (changes.isEmpty()) return@LaunchedEffect
        withContext(FullMotion) {
            delay(SheetClearMillis)
            if (changes.values.any { (it.after?.size ?: 0) > (it.before?.size ?: 0) }) land()
            changes.values.forEach { change ->
                launch {
                    if (change.after == null) {
                        change.progress.animateTo(1f, tween(Motion.ExitMillis, easing = Motion.EaseOut))
                    } else {
                        change.progress.animateTo(1f, Motion.settle(LandResponse, LandDamping, 0.001f))
                    }
                }
            }
        }
    }
    return changes
}
