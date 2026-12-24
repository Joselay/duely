package app.duely.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import app.duely.Subscription
import app.duely.chargesIn
import app.duely.formatCents
import app.duely.gridFor
import app.duely.totalCents
import java.time.LocalDate
import java.time.YearMonth
import kotlin.math.abs
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch

@Composable
fun SpiralCalendar(
    startMonth: YearMonth,
    today: LocalDate,
    subscriptions: List<Subscription>,
    flip: FlipState,
    popover: DayPopoverState,
    ink: CalendarInk,
    cardTop: Dp,
    onDayClick: (LocalDate) -> Unit,
    onDayLongClick: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalHapticFeedback.current
    var pressedDay by remember { mutableIntStateOf(0) }
    val press = remember { Animatable(0f) }

    LaunchedEffect(flip) {
        snapshotFlow { flip.currentPage }.drop(1).collect {
            haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
        }
    }

    BoxWithConstraints(modifier) {
        CardStack(cardTop)
        for (page in flip.bottomPage + 2 downTo flip.bottomPage - 1) {
            key(page) {
                val month = startMonth.plusMonths(page.toLong())
                val charges = remember(subscriptions, month) { subscriptions.chargesIn(month) }
                MonthPage(
                    page = page,
                    month = month,
                    today = today,
                    charges = charges,
                    flip = flip,
                    ink = ink,
                    cardTop = cardTop,
                    pressedDay = { if (page == flip.currentPage) pressedDay else 0 },
                    pressAmount = { press.value },
                    openDay = { popover.date?.takeIf { page == flip.currentPage }?.dayOfMonth ?: 0 },
                    openAmount = { popover.progress },
                )
            }
        }
        SpiralRings(flip, cardTop)
        CardGestures(
            startMonth = startMonth,
            subscriptions = subscriptions,
            flip = flip,
            cardTop = cardTop,
            onPressDay = { day, scope ->
                pressedDay = day
                scope.launch {
                    press.snapTo(1f)
                    press.animateTo(0f, spring(0.4f, 500f))
                }
            },
            onDayClick = onDayClick,
            onDayLongClick = {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                onDayLongClick(it)
            },
        )
    }
}

@Composable
private fun CardStack(cardTop: Dp) {
    val shape = RoundedCornerShape(CardCorner)
    Box(
        Modifier
            .offset(y = cardTop)
            .padding(horizontal = CardMargin)
            .fillMaxWidth()
            .height(CardHeight)
            .dropShadow(shape, Shadow(radius = 18.dp, color = Color(0x14000000), offset = DpOffset(0.dp, 8.dp)))
            .drawBehind {
                val corner = CornerRadius(CardCorner.toPx())
                drawRoundRect(Color(0xFFD9D9DB), Offset(1.dp.toPx(), 7.dp.toPx()), Size(size.width - 2.dp.toPx(), size.height), corner)
                drawRoundRect(Color(0xFFEDEDEE), Offset(0.5.dp.toPx(), 3.5.dp.toPx()), Size(size.width - 1.dp.toPx(), size.height), corner)
            },
    )
}

@Composable
private fun SpiralRings(flip: FlipState, cardTop: Dp) {
    val curl = remember { PageCurl() }
    Spacer(
        Modifier.fillMaxSize().drawWithCache {
            val top = cardTop.toPx()
            val first = CardMargin.toPx() + 37.dp.toPx()
            val pitch = (size.width - first * 2f) / 11f
            val wire = 6.5.dp.toPx()
            val hole = 10.dp.toPx()
            val metal = Brush.horizontalGradient(
                0f to Color(0xFF8B8B8E),
                0.35f to Color(0xFFF6F6F7),
                0.6f to Color(0xFFC4C4C7),
                1f to Color(0xFF77777A),
                startX = -wire / 2f,
                endX = wire / 2f,
            )
            val covered = Path()
            onDrawBehind {
                val progress = flip.position - flip.bottomPage
                val height = CardHeight.toPx()
                if (progress > 0f && progress < PageCurl.RingsReturn) {
                    val outline = curl.outline(progress, height)
                    covered.rewind()
                    covered.moveTo(0f, top + outline.topLeft)
                    covered.lineTo(size.width, top + outline.topRight)
                    covered.lineTo(size.width, top + outline.foldRight)
                    covered.lineTo(0f, top + outline.foldLeft)
                    covered.close()
                    clipPath(covered, ClipOp.Difference) { drawRings(first, pitch, top, wire, hole, metal) }
                } else {
                    drawRings(first, pitch, top, wire, hole, metal)
                }
            }
        },
    )
}

private fun DrawScope.drawRings(first: Float, pitch: Float, top: Float, wire: Float, hole: Float, metal: Brush) {
    for (ring in 0..11) {
        translate(first + pitch * ring, top) {
            drawRoundRect(
                Color(0xFFB9B9BC),
                Offset(-hole / 2f, 2.dp.toPx()),
                Size(hole, hole),
                CornerRadius(hole / 2f),
            )
            drawRoundRect(
                Color(0xFF5C5C5F),
                Offset(-hole / 2f + 1.dp.toPx(), 3.5.dp.toPx()),
                Size(hole - 2.dp.toPx(), hole - 2.5.dp.toPx()),
                CornerRadius(hole / 2f),
            )
            drawRoundRect(
                metal,
                Offset(-wire / 2f, -10.5.dp.toPx()),
                Size(wire, 19.dp.toPx()),
                CornerRadius(wire / 2f),
            )
        }
    }
}

@Composable
private fun CardGestures(
    startMonth: YearMonth,
    subscriptions: List<Subscription>,
    flip: FlipState,
    cardTop: Dp,
    onPressDay: (Int, kotlinx.coroutines.CoroutineScope) -> Unit,
    onDayClick: (LocalDate) -> Unit,
    onDayLongClick: (LocalDate) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val month = startMonth.plusMonths(flip.currentPage.toLong())
    val currentMonth by rememberUpdatedState(month)
    val dayClick by rememberUpdatedState(onDayClick)
    val dayLongClick by rememberUpdatedState(onDayLongClick)
    val pressDay by rememberUpdatedState(onPressDay)
    val charges = remember(subscriptions, month) { subscriptions.chargesIn(month) }

    Box(
        Modifier
            .offset(y = cardTop)
            .padding(horizontal = CardMargin)
            .fillMaxWidth()
            .height(CardHeight)
            .semantics {
                contentDescription =
                    "${month.month.label} ${month.year}, ${charges.size} charges, ${formatCents(charges.totalCents())}"
            }
            .pointerInput(flip) {
                val tracker = VelocityTracker()
                val travel = size.height * 0.8f
                var vertical: Boolean? = null
                detectDragGestures(
                    onDragStart = {
                        tracker.resetTracking()
                        vertical = null
                        flip.startDrag()
                    },
                    onDragEnd = {
                        val velocity = tracker.calculateVelocity()
                        flip.endDrag(-(if (vertical == false) velocity.x else velocity.y) / travel)
                    },
                    onDragCancel = { flip.endDrag(0f) },
                ) { change, amount ->
                    val upward = vertical ?: (abs(amount.y) >= abs(amount.x)).also { vertical = it }
                    tracker.addPosition(change.uptimeMillis, change.position)
                    change.consume()
                    flip.dragBy(-(if (upward) amount.y else amount.x) / travel)
                }
            }
            .pointerInput(flip) {
                fun dateAt(point: Offset): LocalDate? {
                    val grid = gridFor(currentMonth)
                    val cell = CalendarGeometry(this, size.width.toFloat(), grid.rows).cellAt(point)
                    return cell?.let { grid.firstDay.plusDays(it.toLong()) }
                }
                detectTapGestures(
                    onLongPress = { point ->
                        dateAt(point)?.takeIf { YearMonth.from(it) == currentMonth }?.let(dayLongClick)
                    },
                    onTap = { point ->
                        val date = dateAt(point) ?: return@detectTapGestures
                        val target = YearMonth.from(date)
                        if (target == currentMonth) {
                            pressDay(date.dayOfMonth, scope)
                            dayClick(date)
                        } else {
                            flip.flipBy(if (target > currentMonth) 1 else -1)
                        }
                    },
                )
            },
    ) {
        ArrowTarget("Previous month", Modifier.align(Alignment.TopEnd).offset(x = (-49).dp)) { flip.flipBy(-1) }
        ArrowTarget("Next month", Modifier.align(Alignment.TopEnd).offset(x = (-6).dp)) { flip.flipBy(1) }
    }
}

@Composable
private fun ArrowTarget(label: String, modifier: Modifier, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val glow = animateFloatAsState(if (pressed) 1f else 0f, tween(if (pressed) 60 else 260), label = "arrow")
    Box(
        modifier
            .offset(y = 12.dp)
            .size(44.dp)
            .drawBehind { drawCircle(Color.Black, 15.5.dp.toPx(), alpha = 0.09f * glow.value) }
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            )
            .semantics { contentDescription = label },
    )
}
