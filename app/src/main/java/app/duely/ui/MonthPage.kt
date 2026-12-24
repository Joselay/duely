package app.duely.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.FrameRateCategory
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.preferredFrameRate
import androidx.compose.ui.text.drawText
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import app.duely.Brand
import app.duely.Charge
import app.duely.gridFor
import java.time.YearMonth
import kotlin.math.PI
import kotlin.math.sin
import kotlinx.coroutines.flow.first

private const val RevealMillis = 1000
private const val PopMillis = 460f
private const val StaggerMillis = 55f

private const val MaxStacked = 3

private class StackSlot(val x: Float, val y: Float, val angle: Float, val scale: Float)

private val StackSlots = listOf(
    listOf(StackSlot(-2f, -2.5f, 0f, 1f)),
    listOf(StackSlot(-5f, -2f, -10f, 0.88f), StackSlot(4.5f, -3f, 9f, 0.84f)),
    listOf(
        StackSlot(-6.5f, -2f, -12f, 0.88f),
        StackSlot(0.5f, -3f, 2f, 0.86f),
        StackSlot(6.5f, -2.5f, 12f, 0.8f),
    ),
)

private val Tilts = floatArrayOf(-8f, -5f, -6f, 6f, -5f, 4f)

@Composable
fun MonthPage(
    page: Int,
    month: YearMonth,
    charges: List<Charge>,
    flip: FlipState,
    ink: CalendarInk,
    cardTop: Dp,
    pressedDay: () -> Int,
    pressAmount: () -> Float,
    openDay: () -> Int,
    openAmount: () -> Float,
    modifier: Modifier = Modifier,
) {
    val curl = remember { PageCurl() }
    val reveal = remember { Animatable(0f) }
    val isCurrent = flip.currentPage == page

    LaunchedEffect(isCurrent) {
        if (isCurrent) {
            reveal.animateTo(1f, tween(RevealMillis, easing = LinearEasing))
        } else {
            snapshotFlow { flip.isMoving }.first { !it }
            reveal.snapTo(0f)
        }
    }

    Shade(page, flip, cardTop, modifier)

    val grid = remember(month) { gridFor(month) }
    val byDay = remember(charges) { charges.groupBy { it.date.dayOfMonth } }

    Spacer(
        modifier
            .fillMaxSize()
            .preferredFrameRate(FrameRateCategory.High)
            .graphicsLayer {
                val progress = flip.flipOf(page)
                alpha = if (progress >= 1f) 0f else 1f
                compositingStrategy = CompositingStrategy.Offscreen
                renderEffect = if (progress > 0f && progress < 1f) {
                    val margin = CardMargin.toPx()
                    curl.effect(progress, margin, cardTop.toPx(), size.width - margin * 2f, CardHeight.toPx())
                } else {
                    null
                }
            }
            .drawWithCache {
                val margin = CardMargin.toPx()
                val top = cardTop.toPx()
                val cardSize = Size(size.width - margin * 2f, CardHeight.toPx())
                val geometry = CalendarGeometry(this, cardSize.width, grid.rows)
                val monthText = ink.month(month.month)
                val yearText = ink.year(month.year)
                val arrows = arrowPath(cardSize.width, geometry.titleY)
                val order = byDay.keys.sorted()
                val firstCell = month.atDay(1).dayOfWeek.value - 1

                onDrawBehind {
                    translate(margin, top) {
                        drawPaper(cardSize)
                        drawText(
                            monthText,
                            topLeft = Offset(geometry.titleX, geometry.titleY - monthText.size.height / 2f),
                        )
                        drawText(
                            yearText,
                            topLeft = Offset(
                                geometry.titleX + monthText.size.width + 5.dp.toPx(),
                                geometry.titleY - yearText.size.height / 2f,
                            ),
                        )
                        drawPath(
                            arrows,
                            Palette.Muted,
                            style = Stroke(1.8.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
                        )
                        ink.weekdays.forEachIndexed { column, label ->
                            drawText(label, topLeft = label.centeredAt(geometry.columnX(column), geometry.weekdayY))
                        }
                        for (cell in 0 until grid.rows * 7) {
                            val date = grid.firstDay.plusDays(cell.toLong())
                            val inMonth = date.monthValue == month.monthValue
                            if (inMonth && byDay.containsKey(date.dayOfMonth)) continue
                            val text = ink.day(date.dayOfMonth)
                            drawText(
                                text,
                                color = if (inMonth) Palette.Ink else Palette.Faint,
                                topLeft = text.centeredAt(geometry.columnX(cell % 7), geometry.rowY(cell / 7)),
                            )
                        }
                        val elapsed = reveal.value * RevealMillis
                        order.forEachIndexed { index, day ->
                            val cell = firstCell + day - 1
                            val local = ((elapsed - index * StaggerMillis) / PopMillis).coerceIn(0f, 1f)
                            val press = if (pressedDay() == day) pressAmount() else 0f
                            val hidden = if (openDay() == day) smoothstep(0f, 0.3f, openAmount()) else 0f
                            if (hidden >= 1f) return@forEachIndexed
                            drawSticker(
                                charges = byDay.getValue(day),
                                day = day,
                                center = Offset(geometry.columnX(cell % 7), geometry.rowY(cell / 7)),
                                side = geometry.stickerSide,
                                tilt = Tilts[(index + day) % Tilts.size],
                                progress = local,
                                press = press,
                                hidden = hidden,
                                ink = ink,
                            )
                        }
                    }
                }
            },
    )
}

@Composable
private fun Shade(page: Int, flip: FlipState, cardTop: Dp, modifier: Modifier) {
    Spacer(
        modifier.fillMaxSize().drawBehind {
            val progress = flip.flipOf(page)
            if (progress <= 0f || progress >= 1f) return@drawBehind
            val margin = CardMargin.toPx()
            val top = cardTop.toPx()
            val strength = 0.22f * (1f - smoothstep(0.1f, 0.8f, progress))
            drawRoundRect(
                brush = Brush.verticalGradient(
                    0f to Color.Black.copy(alpha = strength),
                    1f to Color.Black.copy(alpha = strength * 0.25f),
                    startY = top,
                    endY = top + CardHeight.toPx(),
                ),
                topLeft = Offset(margin, top),
                size = Size(size.width - margin * 2f, CardHeight.toPx()),
                cornerRadius = CornerRadius(CardCorner.toPx()),
            )
        },
    )
}

private fun Density.arrowPath(width: Float, y: Float) = Path().apply {
    val reach = 5.5.dp.toPx()
    val depth = 5.dp.toPx()
    val previous = width - 71.dp.toPx()
    val next = width - 28.dp.toPx()
    moveTo(previous + depth / 2f, y - reach)
    lineTo(previous - depth / 2f, y)
    lineTo(previous + depth / 2f, y + reach)
    moveTo(next - depth / 2f, y - reach)
    lineTo(next + depth / 2f, y)
    lineTo(next - depth / 2f, y + reach)
}

private fun DrawScope.drawPaper(cardSize: Size) {
    val corner = CornerRadius(CardCorner.toPx())
    drawRoundRect(Color.White, size = cardSize, cornerRadius = corner)
    drawRoundRect(Color(0x0B000000), size = cardSize, cornerRadius = corner, style = Stroke(1.dp.toPx()))
}

private fun DrawScope.drawSticker(
    charges: List<Charge>,
    day: Int,
    center: Offset,
    side: Float,
    tilt: Float,
    progress: Float,
    press: Float,
    hidden: Float,
    ink: CalendarInk,
) {
    val text = ink.day(day)
    val pop = springOut(progress)
    val slide = smoothstep(0f, 0.55f, progress)
    val visible = charges.take(MaxStacked)
    val slots = StackSlots[visible.lastIndex]
    val stacked = visible.size > 1
    val unit = density

    if (pop > 0f) {
        val zoom = pop * (1f + 0.16f * press) * (1f - hidden)
        for (depth in visible.indices.reversed()) {
            val sub = visible[depth].subscription
            val slot = slots[depth]
            val tile = side * slot.scale
            val angle = if (stacked) slot.angle else tilt
            withTransform({
                translate(center.x + slot.x * unit * pop, center.y + slot.y * unit)
                scale(zoom, zoom, Offset.Zero)
                rotate(angle - (1f - progress) * 40f - 8f * press, Offset.Zero)
            }) {
                val half = tile / 2f
                for (layer in 1..3) {
                    val grow = layer * 0.8f.dp.toPx()
                    drawRoundRect(
                        Color.Black.copy(alpha = 0.045f),
                        Offset(-half - grow, -half - grow + 1.5.dp.toPx()),
                        Size(tile + grow * 2f, tile + grow * 2f),
                        CornerRadius(tile * 0.27f + grow),
                    )
                }
                if (stacked) {
                    val rim = 1.1f * unit
                    drawRoundRect(
                        Color.White,
                        Offset(-half - rim, -half - rim),
                        Size(tile + rim * 2f, tile + rim * 2f),
                        CornerRadius(tile * 0.27f + rim),
                    )
                }
                drawBrand(
                    sub.brand,
                    sub.name,
                    if (sub.brand == Brand.CUSTOM) ink.initial(sub.name) else null,
                    Offset(-half, -half),
                    tile,
                )
            }
        }
    }

    val shrink = lerp(1f, 0.72f, slide)
    val x = center.x + 13.dp.toPx() * slide
    val y = center.y + 12.5.dp.toPx() * slide
    val halfWidth = text.size.width * shrink / 2f + 3.dp.toPx()
    val halfHeight = 7.dp.toPx()
    if (slide > 0f) {
        drawRoundRect(
            Color.White.copy(alpha = slide * (1f - hidden)),
            Offset(x - halfWidth, y - halfHeight),
            Size(halfWidth * 2f, halfHeight * 2f),
            CornerRadius(6.dp.toPx()),
        )
    }
    withTransform({
        translate(x, y)
        scale(shrink, shrink, Offset.Zero)
    }) {
        drawText(text, topLeft = text.centeredAt(0f, 0f), alpha = (1f - sin(slide * PI.toFloat())) * (1f - hidden))
    }
}

private fun springOut(progress: Float): Float {
    if (progress <= 0f) return 0f
    if (progress >= 1f) return 1f
    val decay = Math.pow(2.0, -9.0 * progress).toFloat()
    return 1f - decay * sin((progress * 10f + 2.5f) * (2f * PI.toFloat()) / 10f)
}
