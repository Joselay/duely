package app.duely

import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BillingTest {
    private fun sub(start: String, cycle: Cycle = Cycle.MONTHLY) =
        Subscription("id", "Name", Brand.CUSTOM, 1000, LocalDate.parse(start), cycle)

    @Test
    fun januaryMatchesTheReferenceDesign() {
        val charges = sampleSubscriptions().chargesIn(YearMonth.of(2027, 1))
        assertEquals("$73.96", formatCents(charges.totalCents()))
        assertEquals(listOf(2, 6, 18, 21, 24, 28), charges.map { it.date.dayOfMonth })
    }

    @Test
    fun endOfMonthChargesClampToShortMonths() {
        val sub = sub("2026-01-31")
        assertEquals(LocalDate.of(2027, 2, 28), sub.chargeIn(YearMonth.of(2027, 2)))
        assertEquals(LocalDate.of(2028, 2, 29), sub.chargeIn(YearMonth.of(2028, 2)))
        assertEquals(LocalDate.of(2027, 3, 31), sub.chargeIn(YearMonth.of(2027, 3)))
    }

    @Test
    fun nothingIsChargedBeforeTheStartMonth() {
        assertNull(sub("2026-05-10").chargeIn(YearMonth.of(2026, 4)))
    }

    @Test
    fun yearlyChargesOnlyInTheirMonth() {
        val sub = sub("2026-02-12", Cycle.YEARLY)
        assertEquals(LocalDate.of(2027, 2, 12), sub.chargeIn(YearMonth.of(2027, 2)))
        assertNull(sub.chargeIn(YearMonth.of(2027, 3)))
    }

    @Test
    fun gridStartsOnMondayAndHasFiveOrSixRows() {
        assertEquals(MonthGrid(LocalDate.of(2026, 12, 28), 5), gridFor(YearMonth.of(2027, 1)))
        assertEquals(MonthGrid(LocalDate.of(2027, 2, 1), 5), gridFor(YearMonth.of(2027, 2)))
        assertEquals(6, gridFor(YearMonth.of(2027, 5)).rows)
    }

    @Test
    fun pricesParseAndFormat() {
        assertEquals(1299L, parseCents("12.99"))
        assertEquals(1250L, parseCents("12,5"))
        assertEquals(1600L, parseCents("16"))
        assertNull(parseCents("1.999"))
        assertNull(parseCents("-4"))
        assertNull(parseCents("abc"))
        assertEquals("$1,234.05", formatCents(123405))
    }

    @Test
    fun sameDayChargesGroupOnlyWhenSortedByDate() {
        val month = YearMonth.of(2027, 1)
        val subs = listOf("a" to 1299L, "b" to 1600L, "c" to 1799L, "d" to 1199L).map { (id, cents) ->
            Subscription(id, id, Brand.CUSTOM, cents, LocalDate.of(2026, 1, if (id == "d") 28 else 24), Cycle.MONTHLY)
        }
        val charges = subs.chargesIn(month)
        val byDate = charges.groupedBy(SortOrder.DATE)
        assertEquals(listOf(3, 1), byDate.map { it.charges.size })
        assertEquals(listOf("a", "b", "c"), byDate.first().charges.map { it.subscription.id })
        assertEquals(4698L, byDate.first().charges.totalCents())
        assertEquals(listOf("c", "b", "a", "d"), charges.groupedBy(SortOrder.PRICE).map { it.charges.single().subscription.id })
    }

    @Test
    fun chargesOnADayAreOnlyThatDays() {
        val subs = sampleSubscriptions()
        assertEquals(listOf("netflix"), subs.chargesOn(LocalDate.of(2027, 1, 28)).map { it.subscription.id })
        assertEquals(emptyList<Charge>(), subs.chargesOn(LocalDate.of(2027, 1, 29)))
        assertEquals(emptyList<Charge>(), subs.chargesOn(LocalDate.of(2026, 1, 17)))
    }

    @Test
    fun remindersComeThreeDaysAndOneDayBefore() {
        val subs = sampleSubscriptions()
        assertEquals(listOf("Netflix renews in 3 days"), subs.remindersOn(LocalDate.of(2027, 1, 25)).map { it.title })
        assertEquals(listOf("Netflix renews tomorrow"), subs.remindersOn(LocalDate.of(2027, 1, 27)).map { it.title })
        assertEquals(emptyList<Reminder>(), subs.remindersOn(LocalDate.of(2027, 1, 26)))
        assertEquals(emptyList<Reminder>(), subs.remindersOn(LocalDate.of(2027, 1, 28)))
        assertEquals(
            listOf("YouTube Premium renews tomorrow"),
            subs.remindersOn(LocalDate.of(2027, 2, 11)).map { it.title },
        )
    }

    @Test
    fun remainingAmountCountsFromToday() {
        val charges = sampleSubscriptions().chargesIn(YearMonth.of(2026, 12))
        assertEquals("$58.97", formatCents(charges.dueFrom(LocalDate.of(2026, 12, 17)).totalCents()))
        assertEquals("$17.99", formatCents(charges.dueFrom(LocalDate.of(2026, 12, 28)).totalCents()))
        assertEquals("$0.00", formatCents(charges.dueFrom(LocalDate.of(2026, 12, 29)).totalCents()))
    }

    @Test
    fun initialKeepsWholeCharacters() {
        assertEquals("N", initialOf(" netflix"))
        assertEquals("+", initialOf("  "))
        assertEquals("\uD83E\uDD8A", initialOf("\uD83E\uDD8A Fox VPN"))
        assertEquals("\uD83C\uDDEB\uD83C\uDDF7", initialOf("\uD83C\uDDEB\uD83C\uDDF7 Le Monde"))
        assertEquals("\u738B", initialOf("\u738B\u79C0\u82F1"))
    }
}
