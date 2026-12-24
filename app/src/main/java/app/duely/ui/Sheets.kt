package app.duely.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.maxLengthTrim
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RippleConfiguration
import androidx.compose.material3.SheetState
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.duely.Brand
import app.duely.Cycle
import app.duely.Subscription
import app.duely.formatCents
import app.duely.parseCents
import app.duely.yearlyCents
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

private val SheetTitle = textStyle(20.sp, FontWeight.SemiBold)
private val LabelStyle = textStyle(15.sp, color = Palette.Muted)
private val ValueStyle = textStyle(16.sp, FontWeight.Medium)
private val FieldShape = RoundedCornerShape(14.dp)
private val SheetShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
private val DayPress = RippleConfiguration(Color.Black)
private const val SheetLeaveMillis = 220L
private val ColorSpec = tween<Color>(Motion.ColorMillis, easing = Motion.Ease)
private val FieldDate = DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.US)

@OptIn(ExperimentalMaterial3Api::class)
private suspend fun SheetState.leave(fade: Animatable<Float, AnimationVector1D>?): Boolean = coroutineScope {
    if (fade != null) {
        withContext(FullMotion) { fade.animateTo(0f, tween(Motion.ExitMillis, easing = Motion.EaseOut)) }
    }
    val hiding = launch { hide() }
    withTimeoutOrNull(SheetLeaveMillis) { hiding.join() }
    (targetValue == SheetValue.Hidden).also { if (it) hiding.cancel() }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditSheet(
    existing: Subscription?,
    initialDate: LocalDate,
    onSave: (Subscription) -> Unit,
    onDelete: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val state = rememberBottomSheetState(SheetValue.Hidden, setOf(SheetValue.Hidden, SheetValue.Expanded))
    val scope = rememberCoroutineScope()
    val reducedMotion = rememberReducedMotion()
    val leaving = remember { Animatable(1f) }
    var brand by remember { mutableStateOf(existing?.brand ?: Brand.CUSTOM) }
    val nameState = rememberTextFieldState(existing?.name.orEmpty())
    val priceState = rememberTextFieldState(existing?.let { formatCents(it.cents).drop(1).replace(",", "") }.orEmpty())
    var cycle by remember { mutableStateOf(existing?.cycle ?: Cycle.MONTHLY) }
    var date by remember { mutableStateOf(initialDate) }
    var pickingDate by remember { mutableStateOf(false) }

    val name = nameState.text.toString()
    val cents = parseCents(priceState.text.toString())
    val valid = name.isNotBlank() && cents != null

    val id = remember { existing?.id ?: UUID.randomUUID().toString() }
    val haptics = LocalHapticFeedback.current

    fun close() {
        scope.launch { if (state.leave(leaving.takeIf { reducedMotion })) onDismiss() }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        modifier = Modifier.softFade(state.isVisible, reducedMotion, from = 0f, onEnter = true).graphicsLayer {
            alpha = leaving.value
            compositingStrategy = CompositingStrategy.ModulateAlpha
        },
        sheetState = state,
        shape = SheetShape,
    ) {
        Column(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 24.dp).padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            BasicText(if (existing == null) "New subscription" else "Edit subscription", style = SheetTitle)
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Brand.entries.forEach { option ->
                    val ring by animateColorAsState(if (option == brand) Palette.Ink else Color.Transparent, ColorSpec, label = "ring")
                    Box(
                        Modifier
                            .pressable(Role.RadioButton) {
                                if (option != brand) haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                                if (name.isBlank() || name == brand.title) nameState.setTextAndPlaceCursorAtEnd(option.title)
                                brand = option
                            }
                            .border(2.dp, ring, RoundedCornerShape(16.dp))
                            .padding(5.dp)
                            .semantics { contentDescription = option.title.ifEmpty { "Custom" } },
                    ) {
                        BrandIcon(option, if (option == Brand.CUSTOM) name else option.title, 44.dp)
                    }
                }
            }
            Field("Name") {
                BasicTextField(
                    state = nameState,
                    inputTransformation = InputTransformation.maxLengthTrim(40),
                    modifier = Modifier.fillMaxWidth(),
                    textStyle = ValueStyle,
                    lineLimits = TextFieldLineLimits.SingleLine,
                    cursorBrush = SolidColor(Palette.Ink),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                )
            }
            Field("Price") {
                BasicText("$", style = ValueStyle)
                BasicTextField(
                    state = priceState,
                    inputTransformation = InputTransformation.maxLengthTrim(9),
                    modifier = Modifier.fillMaxWidth(),
                    textStyle = ValueStyle,
                    lineLimits = TextFieldLineLimits.SingleLine,
                    cursorBrush = SolidColor(Palette.Ink),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                )
            }
            Field("Starts", Modifier.pressable { pickingDate = true }) {
                BasicText(FieldDate.format(date), style = ValueStyle)
            }
            CycleToggle(cycle) {
                if (it != cycle) haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                cycle = it
            }
            Spacer(Modifier.height(2.dp))
            ActionButton("Save", enabled = valid) {
                val saved = Subscription(
                    id = id,
                    name = name.trim(),
                    brand = brand,
                    cents = cents ?: return@ActionButton,
                    start = date,
                    cycle = cycle,
                )
                onSave(saved)
                close()
            }
            if (existing != null) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .pressable {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            onDelete(existing.id)
                                        close()
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    BasicText("Delete", style = ValueStyle.copy(color = Palette.Danger))
                }
            }
        }
    }

    if (pickingDate) {
        val picker = rememberDatePickerState(date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli())
        DatePickerDialog(
            onDismissRequest = { pickingDate = false },
            confirmButton = {
                Box(
                    Modifier
                        .pressable {
                            picker.selectedDateMillis?.let {
                                date = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()
                            }
                            pickingDate = false
                        }
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                ) {
                    BasicText("Done", style = ValueStyle)
                }
            },
        ) {
            CompositionLocalProvider(LocalRippleConfiguration provides DayPress) {
                DatePicker(picker, showModeToggle = false)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InfoSheet(subscriptions: List<Subscription>, onAdd: () -> Unit, onDismiss: () -> Unit) {
    val yearly = subscriptions.yearlyCents()
    val state = rememberBottomSheetState(SheetValue.Hidden, setOf(SheetValue.Hidden, SheetValue.Expanded))
    val scope = rememberCoroutineScope()
    val reducedMotion = rememberReducedMotion()
    val leaving = remember { Animatable(1f) }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        modifier = Modifier.softFade(state.isVisible, reducedMotion, from = 0f, onEnter = true).graphicsLayer {
            alpha = leaving.value
            compositingStrategy = CompositingStrategy.ModulateAlpha
        },
        sheetState = state,
        shape = SheetShape,
    ) {
        Column(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 24.dp).padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            BasicText("Summary", style = SheetTitle)
            Field("Subscriptions") { BasicText(subscriptions.size.toString(), style = ValueStyle) }
            Field("Monthly average") { BasicText(formatCents((yearly + 6) / 12), style = ValueStyle) }
            Field("Per year") { BasicText(formatCents(yearly), style = ValueStyle) }
            Spacer(Modifier.height(2.dp))
            ActionButton("Add subscription") {
                scope.launch { if (state.leave(leaving.takeIf { reducedMotion })) onAdd() }
            }
        }
    }
}

@Composable
private fun Field(label: String, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Row(
        modifier
            .fillMaxWidth()
            .height(52.dp)
            .clip(FieldShape)
            .background(Palette.Fill)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BasicText(label, Modifier.weight(0.42f), LabelStyle)
        Row(Modifier.weight(0.58f), verticalAlignment = Alignment.CenterVertically) { content() }
    }
}

@Composable
private fun CycleToggle(selected: Cycle, onSelect: (Cycle) -> Unit) {
    val slide = animateFloatAsState(
        selected.ordinal.toFloat(),
        tween(Motion.MoveMillis, easing = Motion.EaseInOut),
        label = "cycle",
    )
    Row(
        Modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(FieldShape)
            .background(Palette.Fill)
            .padding(4.dp)
            .drawBehind {
                val gap = 4.dp.toPx()
                val width = (size.width - gap) / 2f
                drawRoundRect(
                    Color.White,
                    Offset((width + gap) * slide.value, 0f),
                    Size(width, size.height),
                    CornerRadius(11.dp.toPx()),
                )
            },
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Cycle.entries.forEach { option ->
            Box(
                Modifier
                    .weight(1f)
                    .height(40.dp)
                    .pressable(Role.RadioButton) { onSelect(option) },
                contentAlignment = Alignment.Center,
            ) {
                BasicText(if (option == Cycle.MONTHLY) "Monthly" else "Yearly", style = ValueStyle)
            }
        }
    }
}

@Composable
fun ActionButton(label: String, enabled: Boolean = true, onClick: () -> Unit) {
    val fill by animateColorAsState(if (enabled) Palette.Ink else Palette.Faint, ColorSpec, label = "action")
    Box(
        Modifier
            .fillMaxWidth()
            .height(52.dp)
            .pressable(enabled = enabled, onClick = onClick)
            .clip(FieldShape)
            .background(fill),
        contentAlignment = Alignment.Center,
    ) {
        BasicText(label, style = ValueStyle.copy(color = Color.White))
    }
}
