package app.duely.ui

import android.graphics.Paint
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.FrameRateCategory
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.preferredFrameRate
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import app.duely.Charge
import app.duely.Subscription
import app.duely.formatCents
import app.duely.gridFor
import app.duely.totalCents
import java.time.LocalDate
import java.time.YearMonth
import kotlin.math.max
import kotlin.math.min
import kotlin.coroutines.EmptyCoroutineContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

private val HeaderSpace = 52.dp
private val RowSpace = 45.dp
private val EdgeSpace = 8.dp
private const val MaxVisibleRows = 5.5f

private val DateTitle = textStyle(17.sp, FontWeight.SemiBold)
private val DateFit = TextAutoSize.StepBased(11.sp, 17.sp, 0.5.sp)
private val TotalTitle = textStyle(19.sp, FontWeight.SemiBold)
private val ItemName = textStyle(16.sp, FontWeight.Medium)
private val ItemPrice = textStyle(16.sp, color = Color(0xFF5C5C60))

@Stable
class DayPopoverState(private val scope: CoroutineScope) {
    private var animatable by mutableStateOf(Animatable(0f))
    private var job: Job? = null

    var date by mutableStateOf<LocalDate?>(null)
        private set

    var isOpen by mutableStateOf(false)
        private set

    var reducedMotion by mutableStateOf(false)

    val progress: Float get() = if (reducedMotion) 1f else animatable.value
    val opacity: Float get() = if (reducedMotion) animatable.value else 1f

    fun open(day: LocalDate) {
        if (date != day) animatable = Animatable(0f)
        date = day
        isOpen = true
        animate(1f, spring(0.88f, 330f, 0.001f))
    }

    fun close() {
        if (!isOpen) return
        isOpen = false
        animate(0f, spring(1f, 520f, 0.004f))
    }

    private fun animate(target: Float, motion: AnimationSpec<Float>) {
        job?.cancel()
        job = scope.launch(if (reducedMotion) FullMotion else EmptyCoroutineContext) {
            animatable.animateTo(target, if (reducedMotion) tween(Motion.ReducedMillis, easing = Motion.EaseOut) else motion)
            if (!isOpen) date = null
        }
    }
}

@Stable
class DayPopovers(scope: CoroutineScope) {
    val slots = List(2) { DayPopoverState(scope) }

    fun open(day: LocalDate) {
        val slot = slots.firstOrNull { it.date == day }
            ?: slots.firstOrNull { it.date == null }
            ?: slots.firstOrNull { !it.isOpen }
            ?: slots.first()
        slots.forEach { if (it !== slot) it.close() }
        slot.open(day)
    }

    fun close() = slots.forEach { it.close() }

    fun amountOn(day: LocalDate): Float = largest { it == day }

    fun amountBeside(day: LocalDate): Float = largest { it != day }

    private inline fun largest(match: (LocalDate) -> Boolean): Float {
        var amount = 0f
        for (slot in slots) {
            val date = slot.date ?: continue
            if (match(date)) amount = maxOf(amount, slot.progress * slot.opacity)
        }
        return amount
    }
}

@Composable
fun rememberDayPopovers(reducedMotion: Boolean): DayPopovers {
    val scope = rememberCoroutineScope()
    return remember { DayPopovers(scope) }.also { popovers ->
        popovers.slots.forEach { it.reducedMotion = reducedMotion }
    }
}

@Composable
fun DayPopover(
    state: DayPopoverState,
    charges: List<Charge>,
    ink: CalendarInk,
    cardTop: Dp,
    onSelect: (Subscription) -> Unit,
) {
    val date = state.date ?: return
    BackHandler(state.isOpen) { state.close() }
    val scroll = remember(date) { ScrollState(0) }

    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .preferredFrameRate(FrameRateCategory.High)
            .graphicsLayer { alpha = state.opacity }
            .drawBehind { drawRect(Color.Black, alpha = 0.155f * state.progress.coerceIn(0f, 1f)) }
            .onlyWhen(state.isOpen) { pointerInput(state) { detectTapGestures { state.close() } } },
    ) {
        val density = LocalDensity.current
        val width = constraints.maxWidth.toFloat()
        val frame = remember(date, charges.size, width, cardTop, density) {
            BubbleFrame(density, date, charges.size, width, with(density) { cardTop.toPx() })
        }
        val dayText = ink.day(date.dayOfMonth)

        Spacer(Modifier.fillMaxSize().drawBehind { drawBubble(frame, state.progress) })
        Column(
            Modifier
                .absoluteOffset { IntOffset(frame.left.toInt(), frame.top.toInt()) }
                .size(with(density) { frame.width.toDp() }, with(density) { frame.height.toDp() })
                .graphicsLayer {
                    val progress = state.progress
                    val zoom = (frame.rightAt(progress) - frame.leftAt(progress)) / frame.width
                    transformOrigin = TransformOrigin(0f, if (frame.above) 1f else 0f)
                    scaleX = zoom
                    scaleY = zoom
                    translationX = frame.leftAt(progress) - frame.left
                    translationY = frame.nearAt(progress) - frame.nearAt(1f)
                    val blur = 6.dp.toPx() * (1f - smoothstep(0.62f, 0.96f, progress))
                    renderEffect = if (blur > 0.5f) BlurEffect(blur, blur, TileMode.Decal) else null
                }
                .onlyWhen(state.isOpen) { pointerInput(Unit) { detectTapGestures { } } },
        ) {
            val steps = charges.size + 1
            Row(
                Modifier
                    .fillMaxWidth()
                    .height(HeaderSpace)
                    .graphicsLayer { alpha = contentAlpha(state.progress, if (frame.above) steps - 1 else 0, steps) }
                    .padding(horizontal = 19.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BasicText("${date.month.label} ${date.dayOfMonth}", Modifier.weight(1f), DateTitle, maxLines = 1, autoSize = DateFit)
                Spacer(Modifier.width(12.dp))
                BasicText(formatCents(charges.totalCents()), style = TotalTitle)
            }
            Box(
                Modifier
                    .padding(horizontal = 19.dp)
                    .fillMaxWidth()
                    .height(1.dp)
                    .graphicsLayer { alpha = contentAlpha(state.progress, if (frame.above) steps - 1 else 0, steps) }
                    .background(Color(0xFFE9E9EB)),
            )
            Column(
                Modifier
                    .weight(1f)
                    .fadingEdges(
                        top = { min(scroll.value.toFloat(), 24.dp.toPx()) },
                        bottom = { min((scroll.maxValue - scroll.value).toFloat(), 28.dp.toPx()) },
                    )
                    .then(if (state.isOpen) Modifier.verticalScroll(scroll) else Modifier.frozenAt(scroll.value))
                    .padding(vertical = EdgeSpace - 0.5.dp),
            ) {
                charges.forEachIndexed { index, charge ->
                    val sub = charge.subscription
                    val order = if (frame.above) charges.lastIndex - index else index + 1
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .height(RowSpace)
                            .graphicsLayer { alpha = contentAlpha(state.progress, order, steps) }
                            .onlyWhen(state.isOpen) { pressable { onSelect(sub) } }
                            .padding(horizontal = 19.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        BrandIcon(sub.brand, sub.name, 31.dp)
                        Spacer(Modifier.width(12.5.dp))
                        BasicText(
                            sub.name,
                            Modifier.weight(1f),
                            ItemName,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.width(12.dp))
                        BasicText(formatCents(sub.cents), style = ItemPrice)
                    }
                }
            }
        }
        Spacer(Modifier.fillMaxSize().drawBehind { drawDay(frame, dayText, state.progress) })
    }
}

private inline fun Modifier.onlyWhen(active: Boolean, block: Modifier.() -> Modifier): Modifier =
    if (active) block() else this

private fun Modifier.frozenAt(offset: Int) = clipToBounds().layout { measurable, constraints ->
    val content = measurable.measure(constraints.copy(minHeight = 0, maxHeight = Constraints.Infinity))
    layout(constraints.maxWidth, constraints.maxHeight) { content.place(0, -offset) }
}

private fun contentAlpha(progress: Float, order: Int, steps: Int): Float {
    val start = 0.62f + 0.16f * order / max(1, steps - 1)
    return smoothstep(start, start + 0.2f, progress)
}

private class BubbleFrame(density: Density, date: LocalDate, count: Int, screenWidth: Float, cardTop: Float) {
    private val margin = with(density) { CardMargin.toPx() }
    private val cardHeight = with(density) { CardHeight.toPx() }
    private val gap = with(density) { 26.dp.toPx() }
    private val smallNeck = with(density) { 8.dp.toPx() }
    private val fullNeck = with(density) { 23.7.dp.toPx() }
    private val fullCircle = with(density) { 17.5.dp.toPx() }
    private val fullCorner = with(density) { 20.dp.toPx() }
    private val fullFillet = with(density) { 17.dp.toPx() }
    private val badge = with(density) { Offset(13.dp.toPx(), 12.5.dp.toPx()) }
    private val month = YearMonth.from(date)
    private val geometry = CalendarGeometry(density, screenWidth - margin * 2f, gridFor(month).rows)
    private val cell = month.atDay(1).dayOfWeek.value - 1 + date.dayOfMonth - 1
    private val path = Path()

    private val dayX = margin + geometry.columnX(cell % 7)
    private val dayY = cardTop + geometry.rowY(cell / 7)

    val left = margin + geometry.columnX(0) - fullNeck
    val width = screenWidth - left * 2f
    val height = with(density) { (HeaderSpace + EdgeSpace * 2 + RowSpace * min(count.toFloat(), MaxVisibleRows)).toPx() }

    val above: Boolean = run {
        val overflowAbove = cardTop - (dayY - gap - height)
        val overflowBelow = dayY + gap + height - (cardTop + cardHeight)
        max(0f, overflowAbove) <= max(0f, overflowBelow)
    }
    private val direction = if (above) 1f else -1f
    val top = if (above) dayY - gap - height else dayY + gap

    fun leftAt(progress: Float) = lerp(dayX - fullNeck, left, progress)

    fun rightAt(progress: Float) = lerp(dayX + fullNeck, left + width, progress)

    fun nearAt(progress: Float) = lerp(dayY, dayY - direction * gap, progress)

    private fun farAt(progress: Float) = lerp(dayY - direction * fullNeck, dayY - direction * (gap + height), progress)

    fun dayCenter(progress: Float) = Offset(dayX, dayY) + badge * (1f - settle(progress))

    fun circleRadius(progress: Float) = lerp(smallNeck, fullCircle, settle(progress))

    fun settle(progress: Float) = smoothstep(0f, 0.34f, progress)

    fun outline(progress: Float): Path {
        val near = nearAt(progress)
        val far = farAt(progress)
        val l = leftAt(progress)
        val r = rightAt(progress)
        val neck = lerp(smallNeck, fullNeck, settle(progress))
        val neckLeft = dayX - neck
        val neckRight = dayX + neck
        val corner = min(fullCorner, min(r - l, (near - far) * direction) / 2f)
        val drop = (dayY - near) * direction
        val filletRight = min(min(fullFillet, drop), (r - neckRight) / 2f).coerceAtLeast(0f)
        val filletLeft = min(min(fullFillet, drop), (neckLeft - l) / 2f).coerceAtLeast(0f)
        val nearRight = min(corner, r - neckRight - filletRight).coerceAtLeast(0f)
        val nearLeft = min(corner, neckLeft - l - filletLeft).coerceAtLeast(0f)
        val tip = dayY + direction * neck

        path.rewind()
        path.moveTo(l + corner, far)
        path.lineTo(r - corner, far)
        path.round(r - corner, far, r, far, r, far + direction * corner)
        path.lineTo(r, near - direction * nearRight)
        path.round(r, near - direction * nearRight, r, near, r - nearRight, near)
        path.lineTo(neckRight + filletRight, near)
        path.round(neckRight + filletRight, near, neckRight, near, neckRight, near + direction * filletRight)
        path.lineTo(neckRight, dayY)
        path.round(neckRight, dayY, neckRight, tip, dayX, tip)
        path.round(dayX, tip, neckLeft, tip, neckLeft, dayY)
        path.lineTo(neckLeft, near + direction * filletLeft)
        path.round(neckLeft, near + direction * filletLeft, neckLeft, near, neckLeft - filletLeft, near)
        path.lineTo(l + nearLeft, near)
        path.round(l + nearLeft, near, l, near, l, near - direction * nearLeft)
        path.lineTo(l, far + direction * corner)
        path.round(l, far + direction * corner, l, far, l + corner, far)
        path.close()
        return path
    }

    private fun Path.round(fromX: Float, fromY: Float, cornerX: Float, cornerY: Float, toX: Float, toY: Float) {
        cubicTo(
            lerp(fromX, cornerX, ArcFactor),
            lerp(fromY, cornerY, ArcFactor),
            lerp(toX, cornerX, ArcFactor),
            lerp(toY, cornerY, ArcFactor),
            toX,
            toY,
        )
    }

    private companion object {
        const val ArcFactor = 0.5523f
    }
}

private val BubblePaint = Paint(Paint.ANTI_ALIAS_FLAG)

private fun DrawScope.drawBubble(frame: BubbleFrame, progress: Float) {
    if (progress <= 0f) return
    val opacity = smoothstep(0f, 0.12f, progress)
    BubblePaint.color = Color.White.copy(alpha = opacity).toArgb()
    BubblePaint.setShadowLayer(
        22.dp.toPx(),
        0f,
        8.dp.toPx(),
        Color.Black.copy(alpha = 0.2f * opacity).toArgb(),
    )
    drawContext.canvas.nativeCanvas.drawPath(frame.outline(progress).asAndroidPath(), BubblePaint)
}

private fun DrawScope.drawDay(frame: BubbleFrame, text: TextLayoutResult, progress: Float) {
    if (progress <= 0f) return
    val opacity = smoothstep(0f, 0.1f, progress)
    val center = frame.dayCenter(progress)
    val zoom = lerp(0.72f, 1f, frame.settle(progress))
    drawCircle(Palette.Ink, frame.circleRadius(progress), center, alpha = opacity)
    withTransform({
        translate(center.x, center.y)
        scale(zoom, zoom, Offset.Zero)
    }) {
        drawText(text, Color.White, text.centeredAt(0f, 0f), alpha = opacity)
    }
}
