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
}
