package com.hisabbook.app.domain

import com.hisabbook.app.data.db.LedgerEntryEntity
import com.hisabbook.app.data.db.LedgerType
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Backdated entry rules. Pure JVM. Mirrors tools/backdated_sql_check.py, which proves the same behaviour against the
 * real SQL; this file proves the Kotlin side (date resolution, validation, ordering, statements).
 * NOTE: written in an environment without a Kotlin compiler - not yet executed.
 */
class BackdatingTest {

    private val karachi = ZoneId.of("Asia/Karachi")
    private val now = ZonedDateTime.of(2026, 12, 20, 15, 30, 0, 0, karachi).toInstant().toEpochMilli()

    private fun ms(date: LocalDate, time: LocalTime = LocalTime.MIDNIGHT, zone: ZoneId = karachi) =
        date.atTime(time).atZone(zone).toInstant().toEpochMilli()

    private fun ok(date: LocalDate?, time: LocalTime? = null): EntryTiming =
        (Backdating.resolve(date, time, now, karachi) as TimingResult.Ok).timing

    // ---- date resolution -------------------------------------------------------------------------------------

    @Test fun pastDayWithoutTimeIsStartOfLocalDay() {
        val t = ok(LocalDate.of(2026, 3, 5))
        assertEquals(ms(LocalDate.of(2026, 3, 5)), t.effectiveMillis)
        assertFalse(t.timeKnown)
        assertTrue(t.historical)
        assertEquals("2026-03-05", t.businessDate)
        assertEquals("Asia/Karachi", t.tzId)
        assertEquals(now, t.enteredAt)
    }

    @Test fun karachiMidnightIsNineteenHundredUtcTheDayBefore() {
        val t = ok(LocalDate.of(2026, 1, 5))
        assertEquals(java.time.Instant.parse("2026-01-04T19:00:00Z").toEpochMilli(), t.effectiveMillis)
    }

    @Test fun todayWithoutTimeIsALiveEntry() {
        val t = ok(LocalDate.of(2026, 12, 20))
        assertEquals(now, t.effectiveMillis)
        assertTrue(t.timeKnown)
        assertFalse(t.historical)
    }

    @Test fun pastTimeIsKeptExactly() {
        val t = ok(LocalDate.of(2026, 3, 6), LocalTime.of(10, 30))
        assertEquals(ms(LocalDate.of(2026, 3, 6), LocalTime.of(10, 30)), t.effectiveMillis)
        assertTrue(t.timeKnown)
    }

    @Test fun todayWithEarlierTimeIsNotHistorical() {
        val t = ok(LocalDate.of(2026, 12, 20), LocalTime.of(9, 0))
        assertFalse(t.historical)
    }

    @Test fun futureDayAndFutureTimeAreRejected() {
        assertEquals(TimingResult.InFuture, Backdating.resolve(LocalDate.of(2026, 12, 21), null, now, karachi))
        assertEquals(TimingResult.InFuture, Backdating.resolve(LocalDate.of(2026, 12, 20), LocalTime.of(18, 0), now, karachi))
    }

    @Test fun missingAndTooOldDatesAreRejected() {
        assertEquals(TimingResult.Missing, Backdating.resolve(null, null, now, karachi))
        assertEquals(TimingResult.TooOld, Backdating.resolve(LocalDate.of(1999, 12, 31), null, now, karachi))
        assertEquals(LedgerProblem.DateMissing, Backdating.problemOf(TimingResult.Missing))
        assertEquals(LedgerProblem.DateInFuture, Backdating.problemOf(TimingResult.InFuture))
        assertEquals(LedgerProblem.DateTooOld, Backdating.problemOf(TimingResult.TooOld))
    }

    @Test fun dstDayStartsAtRealLocalMidnight() {
        val ny = ZoneId.of("America/New_York")
        val nowNy = ZonedDateTime.of(2026, 3, 9, 8, 0, 0, 0, ny).toInstant().toEpochMilli()
        val t = (Backdating.resolve(LocalDate.of(2026, 3, 8), null, nowNy, ny) as TimingResult.Ok).timing
        assertEquals(LocalTime.MIDNIGHT, java.time.Instant.ofEpochMilli(t.effectiveMillis).atZone(ny).toLocalTime())
        assertEquals("2026-03-08", t.businessDate)
    }

    @Test fun lateEveningStaysOnItsOwnDay() {
        val t = ok(LocalDate.of(2026, 12, 19), LocalTime.of(23, 30))
        assertEquals(LocalDate.of(2026, 12, 19), java.time.Instant.ofEpochMilli(t.effectiveMillis).atZone(karachi).toLocalDate())
    }

    @Test fun pickerMillisRoundTripAndSelectableDays() {
        val d = LocalDate.of(2026, 5, 9)
        assertEquals(d, Backdating.fromPickerMillis(Backdating.toPickerMillis(d)))
        val today = LocalDate.of(2026, 12, 20)
        assertTrue(Backdating.isSelectable(today, today))
        assertFalse(Backdating.isSelectable(today.plusDays(1), today))
        assertFalse(Backdating.isSelectable(LocalDate.of(1999, 1, 1), today))
    }

    // ---- validation ------------------------------------------------------------------------------------------

    private fun prev(amount: String = "2500", desc: String = "Groceries", memo: String = "", date: LocalDate? = LocalDate.of(2026, 3, 5), time: LocalTime? = null) =
        HistoricalRules.previousUdhaar(amount, desc, memo, date, time, now, karachi)

    @Test fun validPreviousUdhaar() {
        val c = prev(memo = "  Eid  ")
        assertTrue(c.isValid)
        assertEquals(250000L, c.amountMinor)
        assertEquals("Groceries", c.description)
        assertEquals("Eid", c.memo)
        assertTrue(HistoricalRules.needsConfirmation(c.timing))
    }

    @Test fun amountMustBeGreaterThanZero() {
        for (bad in listOf("0", "0.00", "", "-5", "abc", "1.234")) {
            val c = prev(amount = bad)
            assertFalse(bad, c.isValid)
            assertTrue(bad, LedgerProblem.AmountInvalid in c.problems)
            assertNull(c.amountMinor)
        }
        assertTrue(LedgerProblem.AmountTooLarge in prev(amount = "999999999999999").problems)
    }

    @Test fun previousUdhaarNeedsADescription() {
        assertTrue(LedgerProblem.DescriptionMissing in prev(desc = " ").problems)
        assertTrue(LedgerProblem.DescriptionTooLong in prev(desc = "x".repeat(121)).problems)
        assertTrue(LedgerProblem.MemoTooLong in prev(memo = "x".repeat(201)).problems)
    }

    @Test fun invalidDatesAreReportedByTheForms() {
        assertTrue(LedgerProblem.DateInFuture in prev(date = LocalDate.of(2027, 1, 1)).problems)
        assertTrue(LedgerProblem.DateMissing in prev(date = null).problems)
        assertNull(prev(date = null).timing)
    }

    @Test fun todayDoesNotNeedConfirmation() {
        assertFalse(HistoricalRules.needsConfirmation(prev(date = LocalDate.of(2026, 12, 20)).timing))
    }

    @Test fun openingBalanceDescriptionIsOptionalAndHasNoTime() {
        val c = HistoricalRules.opening("1200", "", LocalDate.of(2026, 1, 1), now, karachi)
        assertTrue(c.isValid)
        assertNull(c.description)
        assertFalse(c.timing!!.timeKnown)
        assertFalse(HistoricalRules.opening("0", "", LocalDate.of(2026, 1, 1), now, karachi).isValid)
    }

    @Test fun historicalPaymentUsesPaymentRulesPlusDate() {
        val c = HistoricalRules.payment("400", "cash", LocalDate.of(2026, 11, 20), LocalTime.of(16, 45), now, karachi)
        assertTrue(c.isValid)
        assertEquals(40000L, c.amountMinor)
        assertEquals("cash", c.description)
        assertFalse(HistoricalRules.payment("0", "", LocalDate.of(2026, 11, 20), null, now, karachi).isValid)
        assertTrue(LedgerProblem.DateInFuture in HistoricalRules.payment("10", "", LocalDate.of(2027, 1, 1), null, now, karachi).problems)
    }

    // ---- ledger order, running balances, totals --------------------------------------------------------------

    private var nextId = 0L
    private fun e(type: LedgerType, amount: Long, time: Long, businessDate: String? = null, note: String? = null) =
        LedgerEntryEntity(id = ++nextId, customerId = 1, type = type, amountMinor = amount, entryTime = time, note = note, businessDate = businessDate)

    @Test fun backdatedEntryLandsInItsChronologicalPlaceAndShiftsLaterBalances() {
        val sale = e(LedgerType.SALE, 50000, ms(LocalDate.of(2026, 12, 1), LocalTime.of(9, 0)))
        val pay10 = e(LedgerType.PAYMENT, -20000, ms(LocalDate.of(2026, 12, 10)))
        val before = LedgerMath.balance(listOf(sale, pay10))
        val prevOct = e(LedgerType.PREVIOUS, 80000, ms(LocalDate.of(2026, 10, 15)))          // saved LAST
        val pay5 = e(LedgerType.PAYMENT, -5000, ms(LocalDate.of(2026, 12, 5), LocalTime.NOON))
        val saveOrder = listOf(sale, pay10, prevOct, pay5)

        val ordered = LedgerOrder.sorted(saveOrder)
        assertEquals(listOf(LedgerType.PREVIOUS, LedgerType.SALE, LedgerType.PAYMENT, LedgerType.PAYMENT), ordered.map { it.type })
        val rows = LedgerMath.withRunningBalance(ordered)
        assertEquals(listOf(80000L, 130000L, 125000L, 105000L), rows.map { it.runningBalanceMinor })
        // total moved by exactly the backdated amounts, and equals the last running balance
        assertEquals(before + 80000 - 5000, LedgerMath.balance(saveOrder))
        assertEquals(105000L, rows.last().runningBalanceMinor)
    }

    @Test fun openingBalanceSortsFirstOnTheSameMoment() {
        val t = ms(LocalDate.of(2026, 2, 2))
        val previous = e(LedgerType.PREVIOUS, 5000, t)
        val opening = e(LedgerType.OPENING, 7000, t)
        assertEquals(listOf(LedgerType.OPENING, LedgerType.PREVIOUS), LedgerOrder.sorted(listOf(previous, opening)).map { it.type })
    }

    @Test fun sameEntriesWithDifferentDatesGiveTheSameTotal() {
        val a = listOf(e(LedgerType.PREVIOUS, 80000, ms(LocalDate.of(2026, 12, 19))), e(LedgerType.PREVIOUS, 50000, ms(LocalDate.of(2026, 1, 3))))
        val b = listOf(e(LedgerType.PREVIOUS, 80000, ms(LocalDate.of(2026, 1, 3))), e(LedgerType.PREVIOUS, 50000, ms(LocalDate.of(2026, 12, 19))))
        assertEquals(LedgerMath.balance(a), LedgerMath.balance(b))
    }

    @Test fun viewKeepsTrueRunningBalancesWhenFiltered() {
        val all = LedgerOrder.sorted(listOf(
            e(LedgerType.PREVIOUS, 80000, ms(LocalDate.of(2026, 10, 15))),
            e(LedgerType.PAYMENT, -5000, ms(LocalDate.of(2026, 12, 5)))
        ))
        val view = LedgerMath.view(all, LedgerFilter.Payments, DateRange.All)
        assertEquals(1, view.size)
        assertEquals(75000L, view[0].runningBalanceMinor)
        assertEquals(1, LedgerMath.view(all, LedgerFilter.Previous, DateRange.All).size)
    }

    @Test fun previousAndOpeningFilter() {
        assertTrue(LedgerMath.matches(LedgerFilter.Previous, LedgerType.PREVIOUS))
        assertTrue(LedgerMath.matches(LedgerFilter.Previous, LedgerType.OPENING))
        assertFalse(LedgerMath.matches(LedgerFilter.Sales, LedgerType.PREVIOUS))
        assertFalse(LedgerMath.matches(LedgerFilter.Previous, LedgerType.SALE))
    }

    @Test fun previousUdhaarCanBeReversedButOpeningCannot() {
        assertTrue(LedgerMath.canReverse(e(LedgerType.PREVIOUS, 1, 1)))
        assertFalse(LedgerMath.canReverse(e(LedgerType.OPENING, 1, 1)))
        assertFalse(LedgerMath.canReverse(e(LedgerType.PREVIOUS, 1, 1).copy(reversed = true)))
    }

    // ---- statements ------------------------------------------------------------------------------------------

    @Test fun statementFoldsEarlyOpeningAndStaysConsistent() {
        val opening = e(LedgerType.OPENING, 120000, ms(LocalDate.of(2026, 1, 1)))
        val sale = e(LedgerType.SALE, 30000, ms(LocalDate.of(2026, 6, 10)))
        val st = StatementBuilder.build(listOf(sale, opening), DateRange.All)
        assertEquals(120000L, st.openingBalanceMinor)
        assertEquals(1, st.rows.size)
        assertEquals(150000L, st.closingBalanceMinor)
        assertTrue(st.isConsistent)
    }

    @Test fun backdatedOpeningAfterAnEntryStaysAVisibleRowAndReconciles() {
        val sale = e(LedgerType.SALE, 30000, ms(LocalDate.of(2026, 3, 1)))
        val opening = e(LedgerType.OPENING, 70000, ms(LocalDate.of(2026, 5, 1)))      // dated after the sale
        val st = StatementBuilder.build(listOf(sale, opening), DateRange.All)
        assertEquals(0L, st.openingBalanceMinor)
        assertEquals(listOf(LedgerType.SALE, LedgerType.OPENING), st.rows.map { it.entry.type })
        assertEquals(listOf(30000L, 100000L), st.rows.map { it.runningBalanceMinor })
        assertEquals(70000L, st.totals.openingRowsMinor)
        assertEquals(100000L, st.closingBalanceMinor)
        assertTrue(st.isConsistent)
    }

    @Test fun statementCountsPreviousUdhaarSeparatelyFromSales() {
        val prev = e(LedgerType.PREVIOUS, 60000, ms(LocalDate.of(2026, 1, 20)))
        val pay = e(LedgerType.PAYMENT, -10000, ms(LocalDate.of(2026, 1, 25)))
        val st = StatementBuilder.build(listOf(prev, pay), DateRange.All)
        assertEquals(60000L, st.totals.previousUdhaarMinor)
        assertEquals(0L, st.totals.creditSalesMinor)
        assertEquals(10000L, st.totals.paymentsMinor)
        assertEquals(50000L, st.closingBalanceMinor)
        assertTrue(st.isConsistent)
    }

    @Test fun periodStatementUsesBusinessDatesNotEntryDates() {
        val jan = DateRange(ms(LocalDate.of(2026, 1, 1)), ms(LocalDate.of(2026, 2, 1)))
        val prevJan = e(LedgerType.PREVIOUS, 60000, ms(LocalDate.of(2026, 1, 20)))       // entered today (Dec) but a January debt
        val payDec = e(LedgerType.PAYMENT, -7000, ms(LocalDate.of(2026, 12, 19)))
        val st = StatementBuilder.build(listOf(prevJan, payDec), jan)
        assertEquals(1, st.rows.size)
        assertEquals(60000L, st.closingBalanceMinor)
        val dec = StatementBuilder.build(listOf(prevJan, payDec), DateRange(ms(LocalDate.of(2026, 12, 1)), ms(LocalDate.of(2027, 1, 1))))
        assertEquals(60000L, dec.openingBalanceMinor)
        assertEquals(53000L, dec.closingBalanceMinor)
        assertTrue(dec.isConsistent)
    }

    // ---- duplicates and entry model --------------------------------------------------------------------------

    @Test fun softDuplicateDetection() {
        val existing = listOf(e(LedgerType.PREVIOUS, 9000, ms(LocalDate.of(2026, 4, 4)), businessDate = "2026-04-04", note = "Flour"))
        assertTrue(HistoricalRules.looksLikeDuplicate(existing, 9000, "2026-04-04", " flour "))
        assertFalse(HistoricalRules.looksLikeDuplicate(existing, 9001, "2026-04-04", "Flour"))
        assertFalse(HistoricalRules.looksLikeDuplicate(existing, 9000, "2026-04-05", "Flour"))
        assertFalse(HistoricalRules.looksLikeDuplicate(existing.map { it.copy(reversed = true) }, 9000, "2026-04-04", "Flour"))
    }

    @Test fun enteredAtFallsBackForOldRows() {
        assertEquals(1000L, e(LedgerType.SALE, 1, 1000).enteredAt)
        assertEquals(5000L, e(LedgerType.SALE, 1, 1000).copy(createdAt = 5000).enteredAt)
    }

    @Test fun liveTimingIsNotHistorical() {
        val t = EntryTiming.live(now, karachi)
        assertEquals(now, t.effectiveMillis)
        assertEquals(now, t.enteredAt)
        assertFalse(t.historical)
        assertEquals("2026-12-20", t.businessDate)
    }
}
