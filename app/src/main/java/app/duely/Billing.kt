package app.duely

import java.time.LocalDate
import java.time.YearMonth

enum class Cycle { MONTHLY, YEARLY }

enum class SortOrder(val label: String) {
    DATE("By date"),
    PRICE("By price"),
    NAME("By name"),
}

data class Subscription(
    val id: String,
    val name: String,
    val brand: Brand,
    val cents: Long,
    val start: LocalDate,
    val cycle: Cycle,
)

data class Charge(val subscription: Subscription, val date: LocalDate)

data class ChargeGroup(val date: LocalDate, val charges: List<Charge>)

data class Reminder(val charge: Charge, val daysLeft: Int) {
    val title: String
        get() = charge.subscription.name + if (daysLeft == 1) " renews tomorrow" else " renews in $daysLeft days"
}

data class MonthGrid(val firstDay: LocalDate, val rows: Int)

fun Subscription.chargeIn(month: YearMonth): LocalDate? {
    if (month < YearMonth.from(start)) return null
    if (cycle == Cycle.YEARLY && month.month != start.month) return null
    return month.atDay(minOf(start.dayOfMonth, month.lengthOfMonth()))
}

fun List<Subscription>.chargesIn(month: YearMonth): List<Charge> =
    mapNotNull { sub -> sub.chargeIn(month)?.let { Charge(sub, it) } }
        .sortedBy { it.date }

fun List<Subscription>.chargesOn(date: LocalDate): List<Charge> =
    chargesIn(YearMonth.from(date)).filter { it.date == date }

fun List<Subscription>.remindersOn(today: LocalDate): List<Reminder> =
    ReminderDays.flatMap { days -> chargesOn(today.plusDays(days.toLong())).map { Reminder(it, days) } }

fun List<Charge>.sortedBy(order: SortOrder): List<Charge> = when (order) {
    SortOrder.DATE -> sortedBy { it.date }
    SortOrder.PRICE -> sortedWith(compareBy({ -it.subscription.cents }, { it.subscription.name }))
    SortOrder.NAME -> sortedBy { it.subscription.name.lowercase() }
}

fun List<Charge>.groupedBy(order: SortOrder): List<ChargeGroup> {
    val sorted = sortedBy(order)
    return if (order == SortOrder.DATE) {
        sorted.groupBy { it.date }.map { (date, charges) -> ChargeGroup(date, charges) }
    } else {
        sorted.map { ChargeGroup(it.date, listOf(it)) }
    }
}

fun List<Charge>.dueFrom(day: LocalDate): List<Charge> = filter { it.date >= day }

fun List<Charge>.totalCents(): Long = sumOf { it.subscription.cents }

fun List<Subscription>.yearlyCents(): Long =
    sumOf { if (it.cycle == Cycle.MONTHLY) it.cents * 12 else it.cents }

fun gridFor(month: YearMonth): MonthGrid {
    val first = month.atDay(1)
    val lead = first.dayOfWeek.value - 1
    val rows = (lead + month.lengthOfMonth() + 6) / 7
    return MonthGrid(first.minusDays(lead.toLong()), maxOf(5, rows))
}

fun formatCents(cents: Long): String {
    val dollars = (cents / 100).toString().reversed().chunked(3).joinToString(",").reversed()
    return "$" + dollars + "." + (cents % 100).toString().padStart(2, '0')
}

fun parseCents(text: String): Long? {
    val value = text.trim().replace(',', '.').toBigDecimalOrNull() ?: return null
    if (value.signum() < 0 || value > MaxPrice || value.stripTrailingZeros().scale() > 2) return null
    return value.movePointRight(2).toLong()
}

private val MaxPrice = 999_999.toBigDecimal()
private val ReminderDays = listOf(3, 1)
