package app.duely.ui

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.FrameRateCategory
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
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
import app.duely.Brand
import app.duely.Charge
import app.duely.gridFor
import java.time.LocalDate
import java.time.YearMonth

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
    today: LocalDate,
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
                            val center = Offset(geometry.columnX(cell % 7), geometry.rowY(cell / 7))
                            drawText(
                                text,
                                color = if (inMonth) Palette.Ink else Palette.Faint,
                                topLeft = text.centeredAt(center.x, center.y),
                            )
                            if (inMonth && date == today) {
                                val other = openDay() != 0 && openDay() != date.dayOfMonth
                                val shown = if (other) 1f - smoothstep(0f, 0.5f, openAmount()) else 1f
                                if (shown > 0f) {
                                    drawCircle(Palette.Ink, 15.5.dp.toPx(), center, alpha = shown)
                                    drawText(text, Color.White, text.centeredAt(center.x, center.y), alpha = shown)
                                }
                            }
                        }
                        order.forEachIndexed { index, day ->
                            val cell = firstCell + day - 1
                            val press = if (pressedDay() == day) pressAmount() else 0f
                            val hidden = if (openDay() == day) smoothstep(0f, 0.3f, openAmount()) else 0f
                            if (hidden >= 1f) return@forEachIndexed
                            drawSticker(
                                charges = byDay.getValue(day),
                                day = day,
                                center = Offset(geometry.columnX(cell % 7), geometry.rowY(cell / 7)),
                                side = geometry.stickerSide,
                                tilt = Tilts[(index + day) % Tilts.size],
                                paid = month.atDay(day) < today,
                                isToday = month.atDay(day) == today,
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
    paid: Boolean,
    isToday: Boolean,
    press: Float,
    hidden: Float,
    ink: CalendarInk,
) {
    val text = ink.day(day)
    val visible = charges.take(MaxStacked)
    val slots = StackSlots[visible.lastIndex]
    val stacked = visible.size > 1
    val unit = density

    if (hidden < 1f) {
        val zoom = (1f + 0.16f * press) * (1f - hidden)
        for (depth in visible.indices.reversed()) {
            val sub = visible[depth].subscription
            val slot = slots[depth]
            val tile = side * slot.scale
            val angle = if (stacked) slot.angle else tilt
            withTransform({
                translate(center.x + slot.x * unit, center.y + slot.y * unit)
                scale(zoom, zoom, Offset.Zero)
                rotate(angle - 8f * press, Offset.Zero)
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

    val solid = 1f - hidden
    val shrink = 0.72f
    val badge = Offset(center.x + (if (paid) 16f else 13.5f) * unit, center.y + 12.5f * unit)
    val halfWidth = text.size.width * shrink / 2f + 3.2f * unit
    val halfHeight = 6.8f * unit
    val checkSpace = if (paid) 9.5f * unit else 0f
    val pillTopLeft = Offset(badge.x - halfWidth - checkSpace, badge.y - halfHeight)
    val pillSize = Size(halfWidth * 2f + checkSpace, halfHeight * 2f)
    val rim = 0.7f * unit
    drawRoundRect(
        Color.Black.copy(alpha = 0.05f * solid),
        Offset(pillTopLeft.x - rim, pillTopLeft.y - rim / 2f),
        Size(pillSize.width + rim * 2f, pillSize.height + rim * 2f),
        CornerRadius(6.4f * unit),
    )
    drawRoundRect(
        (if (isToday) Palette.Ink else Color.White).copy(alpha = solid),
        pillTopLeft,
        pillSize,
        CornerRadius(5.8f * unit),
    )
    if (paid) {
        val x = badge.x - halfWidth - 3.6f * unit
        val stroke = 1.3f * unit
        val color = Palette.Paid.copy(alpha = solid)
        val corner = Offset(x - 0.9f * unit, badge.y + 2.1f * unit)
        drawLine(color, Offset(x - 3.2f * unit, badge.y - 0.1f * unit), corner, stroke, StrokeCap.Round)
        drawLine(color, corner, Offset(x + 3.4f * unit, badge.y - 2.6f * unit), stroke, StrokeCap.Round)
    }
    withTransform({
        translate(badge.x, badge.y)
        scale(shrink, shrink, Offset.Zero)
    }) {
        drawText(text, if (isToday) Color.White else Palette.Ink, text.centeredAt(0f, 0f), alpha = solid)
    }
}
