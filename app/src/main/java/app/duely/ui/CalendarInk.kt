package app.duely.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.sp
import app.duely.initialOf
import java.time.Month

@Stable
class CalendarInk(private val measurer: TextMeasurer) {
    private val days = arrayOfNulls<TextLayoutResult>(32)
    private val months = arrayOfNulls<TextLayoutResult>(13)
    private val years = HashMap<Int, TextLayoutResult>()
    private val initials = HashMap<String, TextLayoutResult>()

    val weekdays: List<TextLayoutResult> =
        listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun").map { measurer.measure(it, WeekdayStyle) }

    fun day(day: Int): TextLayoutResult =
        days[day] ?: measurer.measure(day.toString(), DayStyle).also { days[day] = it }

    fun month(month: Month): TextLayoutResult =
        months[month.value] ?: measurer.measure(month.label, MonthStyle).also { months[month.value] = it }

    fun year(year: Int): TextLayoutResult =
        years.getOrPut(year) { measurer.measure(year.toString(), YearStyle) }

    fun initial(name: String): TextLayoutResult =
        initials.getOrPut(initialOf(name)) { measurer.measure(initialOf(name), InitialStyle) }

    private companion object {
        val WeekdayStyle = textStyle(12.sp, color = Palette.Muted)
        val DayStyle = textStyle(15.sp, FontWeight.Medium)
        val MonthStyle = textStyle(18.sp, FontWeight.SemiBold)
        val YearStyle = textStyle(18.sp, color = Palette.Muted)
    }
}

val Month.label: String get() = name.lowercase().replaceFirstChar(Char::uppercase)

fun TextLayoutResult.centeredAt(x: Float, y: Float) = Offset(x - size.width / 2f, y - size.height / 2f)

@Composable
fun rememberCalendarInk(): CalendarInk {
    val measurer = rememberTextMeasurer(cacheSize = 0)
    return remember(measurer) { CalendarInk(measurer) }
}
