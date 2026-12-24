package app.duely.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.duely.ChargeGroup
import app.duely.SortOrder
import app.duely.Subscription
import app.duely.SubscriptionsViewModel
import app.duely.chargesIn
import app.duely.dueFrom
import app.duely.formatCents
import app.duely.groupedBy
import app.duely.totalCents
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

private val BarHeight = 56.dp
private val HeaderHeight = 211.dp
private val RowDate = DateTimeFormatter.ofPattern("EEEE, MMM d", Locale.US)
private val ShortDate = DateTimeFormatter.ofPattern("MMM d", Locale.US)

private val TitleStyle = textStyle(17.sp, FontWeight.SemiBold)
private val DueStyle = textStyle(14.sp, color = Palette.Muted)
private val SectionStyle = textStyle(20.sp, FontWeight.SemiBold)
private val PillStyle = textStyle(13.sp, FontWeight.Medium, Color(0xFF6A6A6E))
private val NameStyle = textStyle(15.sp, FontWeight.SemiBold)
private val DateStyle = textStyle(13.sp, color = Palette.Muted)
private val PriceStyle = textStyle(16.sp, FontWeight.SemiBold)

private fun rowDate(date: LocalDate, today: LocalDate): String = when (date) {
    today -> "Today, ${ShortDate.format(date)}"
    today.plusDays(1) -> "Tomorrow, ${ShortDate.format(date)}"
    else -> RowDate.format(date)
}

private sealed interface Sheet {
    data class Edit(val subscription: Subscription) : Sheet
    data class Add(val date: LocalDate) : Sheet
    data object Info : Sheet
}

@Composable
fun SubscriptionsScreen(viewModel: SubscriptionsViewModel, onExit: () -> Unit) {
    val today = remember { LocalDate.now() }
    val startMonth = remember { YearMonth.from(today) }
    val flip = rememberFlipState()
    val popover = rememberDayPopoverState()
    val ink = rememberCalendarInk()
    val subscriptions = viewModel.subscriptions
    var sheet by remember { mutableStateOf<Sheet?>(null) }

    val month = startMonth.plusMonths(flip.settledPage.toLong())
    val charges = remember(subscriptions, month) { subscriptions.chargesIn(month) }
    val relevant = remember(charges) { if (month == startMonth) charges.dueFrom(today) else charges }
    val listed = remember(relevant, viewModel.sortOrder) {
        relevant.groupedBy(viewModel.sortOrder)
    }

    val statusBar = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val cardTop = statusBar + HeaderHeight

    fun openDay(date: LocalDate) {
        val due = subscriptions.chargesIn(YearMonth.from(date)).filter { it.date == date }
        when (due.size) {
            0 -> sheet = Sheet.Add(date)
            1 -> sheet = Sheet.Edit(due.first().subscription)
            else -> popover.open(date)
        }
    }

    Column(Modifier.fillMaxSize().background(Color.White)) {
        Box(Modifier.fillMaxWidth().height(cardTop + CardHeight + 24.dp)) {
            Header(
                caption = when {
                    month == startMonth -> "Remaining this month"
                    month < startMonth -> "Paid in ${month.month.label}"
                    else -> "Due in ${month.month.label}"
                },
                cents = relevant.totalCents(),
                onBack = { if (flip.currentPage != 0) flip.flipTo(0) else onExit() },
                onInfo = { sheet = Sheet.Info },
                modifier = Modifier.padding(top = statusBar),
            )
            SpiralCalendar(
                startMonth = startMonth,
                today = today,
                subscriptions = subscriptions,
                flip = flip,
                popover = popover,
                ink = ink,
                cardTop = cardTop,
                onDayClick = ::openDay,
                onDayLongClick = { sheet = Sheet.Add(it) },
                modifier = Modifier.matchParentSize(),
            )
        }
        Spacer(Modifier.height(20.dp))
        Row(
            Modifier.fillMaxWidth().padding(horizontal = CardMargin),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BasicText(if (month < startMonth) "Paid" else "Upcoming", Modifier.weight(1f), SectionStyle)
            SortPill(viewModel.sortOrder) { viewModel.sortOrder = it }
        }
        Spacer(Modifier.height(10.dp))
        ChargeList(
            groups = listed,
            today = today,
            resetKey = month to viewModel.sortOrder,
            onClick = { group ->
                if (group.charges.size > 1) popover.open(group.date) else sheet = Sheet.Edit(group.charges.first().subscription)
            },
            modifier = Modifier.weight(1f),
        )
    }

    DayPopover(
        state = popover,
        charges = remember(subscriptions, popover.date) {
            popover.date?.let { date -> subscriptions.chargesIn(YearMonth.from(date)).filter { it.date == date } }.orEmpty()
        },
        ink = ink,
        cardTop = cardTop,
        onSelect = {
            popover.close()
            sheet = Sheet.Edit(it)
        },
    )

    when (val open = sheet) {
        is Sheet.Edit -> EditSheet(
            existing = open.subscription,
            initialDate = open.subscription.start,
            onSave = viewModel::save,
            onDelete = viewModel::delete,
            onDismiss = { sheet = null },
        )
        is Sheet.Add -> EditSheet(
            existing = null,
            initialDate = open.date,
            onSave = viewModel::save,
            onDelete = viewModel::delete,
            onDismiss = { sheet = null },
        )
        Sheet.Info -> InfoSheet(
            subscriptions = subscriptions,
            onAdd = { sheet = Sheet.Add(today) },
            onDismiss = { sheet = null },
        )
        null -> Unit
    }
}

@Composable
private fun Header(
    caption: String,
    cents: Long,
    onBack: () -> Unit,
    onInfo: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.fillMaxWidth().height(BarHeight).padding(horizontal = 10.dp)) {
            IconTarget("Back", onBack, Modifier.align(Alignment.CenterStart)) {
                val path = Path().apply {
                    moveTo(center.x + 1.dp.toPx(), center.y - 8.5.dp.toPx())
                    lineTo(center.x - 7.5.dp.toPx(), center.y)
                    lineTo(center.x + 1.dp.toPx(), center.y + 8.5.dp.toPx())
                }
                drawPath(path, Palette.Muted, style = Stroke(1.8.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
            BasicText("Subscriptions", Modifier.align(Alignment.Center), TitleStyle)
            IconTarget("Summary", onInfo, Modifier.align(Alignment.CenterEnd)) {
                val stroke = 1.6.dp.toPx()
                drawCircle(Palette.Muted, 9.5.dp.toPx(), style = Stroke(stroke))
                drawCircle(Palette.Muted, 1.1.dp.toPx(), Offset(center.x, center.y - 4.dp.toPx()))
                drawLine(
                    Palette.Muted,
                    Offset(center.x, center.y - 0.8.dp.toPx()),
                    Offset(center.x, center.y + 4.5.dp.toPx()),
                    stroke,
                    StrokeCap.Round,
                )
            }
        }
        Spacer(Modifier.height(19.dp))
        Box(Modifier.height(58.dp), contentAlignment = Alignment.Center) {
            RollingAmount(cents)
        }
        Spacer(Modifier.height(6.dp))
        AnimatedContent(
            targetState = caption,
            transitionSpec = {
                fadeIn(tween(180, delayMillis = 150))
                    .togetherWith(fadeOut(tween(140)))
                    .using(SizeTransform(clip = false) { _, _ -> snap() })
            },
            contentAlignment = Alignment.Center,
            label = "due",
        ) { value ->
            BasicText(value, style = DueStyle)
        }
    }
}

@Composable
private fun IconTarget(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    draw: DrawScope.() -> Unit,
) {
    Canvas(
        modifier
            .size(44.dp)
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label },
        onDraw = draw,
    )
}

@Composable
private fun SortPill(selected: SortOrder, onSelect: (SortOrder) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    val rotation = animateFloatAsState(if (expanded) 180f else 0f, spring(0.7f, 400f), label = "chevron")
    Box {
        Row(
            Modifier
                .height(32.dp)
                .clip(CircleShape)
                .background(Palette.Fill)
                .clickable(role = Role.DropdownList) { expanded = true }
                .padding(start = 12.dp, end = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BasicText(selected.label, style = PillStyle)
            Spacer(Modifier.width(6.dp))
            Canvas(Modifier.size(10.dp).graphicsLayer { rotationZ = rotation.value }) {
                val path = Path().apply {
                    moveTo(1.dp.toPx(), 3.dp.toPx())
                    lineTo(5.dp.toPx(), 7.dp.toPx())
                    lineTo(9.dp.toPx(), 3.dp.toPx())
                }
                drawPath(path, PillStyle.color, style = Stroke(1.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
        }
        DropdownMenu(expanded, onDismissRequest = { expanded = false }, shape = RoundedCornerShape(16.dp)) {
            SortOrder.entries.forEach { order ->
                DropdownMenuItem(
                    text = {
                        BasicText(
                            order.label,
                            style = if (order == selected) NameStyle else NameStyle.copy(fontWeight = FontWeight.Normal),
                        )
                    },
                    onClick = {
                        onSelect(order)
                        expanded = false
                    },
                )
            }
        }
    }
}

@Composable
private fun ChargeList(
    groups: List<ChargeGroup>,
    today: LocalDate,
    resetKey: Any,
    onClick: (ChargeGroup) -> Unit,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    remember(resetKey) { Snapshot.withoutReadObservation { listState.requestScrollToItem(0) } }
    val bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    LazyColumn(modifier.fillMaxWidth().fadingEdges(listState, bottom + 28.dp), listState, contentPadding = PaddingValues(bottom = bottom + 12.dp)) {
        if (groups.isEmpty()) {
            item(key = "empty") {
                BasicText(
                    "Nothing due",
                    Modifier.animateItem().padding(horizontal = CardMargin, vertical = 14.dp),
                    DateStyle,
                )
            }
        }
        items(groups, key = { group -> group.charges.joinToString("+") { it.subscription.id } }) { group ->
            ChargeRow(
                group,
                today,
                Modifier
                    .animateItem(
                        fadeInSpec = spring(stiffness = 300f),
                        placementSpec = spring(0.82f, 320f),
                        fadeOutSpec = spring(stiffness = 700f),
                    )
                    .clickable { onClick(group) },
            )
        }
    }
}

private fun Modifier.fadingEdges(state: LazyListState, bottomFade: Dp) = this
    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    .drawWithContent {
        drawContent()
        if (state.canScrollBackward) {
            val fade = 26.dp.toPx()
            drawRect(
                Brush.verticalGradient(listOf(Color.Transparent, Color.Black), endY = fade),
                size = Size(size.width, fade),
                blendMode = BlendMode.DstIn,
            )
        }
        if (state.canScrollForward) {
            val start = size.height - bottomFade.toPx()
            drawRect(
                Brush.verticalGradient(listOf(Color.Black, Color.Transparent), startY = start, endY = size.height),
                topLeft = Offset(0f, start),
                size = Size(size.width, size.height - start),
                blendMode = BlendMode.DstIn,
            )
        }
    }

@Composable
private fun ChargeRow(group: ChargeGroup, today: LocalDate, modifier: Modifier = Modifier) {
    val first = group.charges.first().subscription
    val count = group.charges.size
    Row(
        modifier.fillMaxWidth().height(48.dp).padding(horizontal = CardMargin),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (count > 1) {
            StackedIcon(group.charges.map { it.subscription }, 34.dp)
        } else {
            BrandIcon(first.brand, first.name, 34.dp)
        }
        Spacer(Modifier.width(11.dp))
        Column(Modifier.weight(1f)) {
            BasicText(
                if (count > 1) "$count subscriptions" else first.name,
                style = NameStyle,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            AnimatedContent(
                targetState = group.date,
                transitionSpec = { fadeIn(spring(stiffness = 300f)) togetherWith fadeOut(spring(stiffness = 600f)) },
                label = "date",
            ) { date ->
                BasicText(rowDate(date, today), style = DateStyle)
            }
        }
        Spacer(Modifier.width(12.dp))
        BasicText(formatCents(group.charges.totalCents()), style = PriceStyle)
    }
}
