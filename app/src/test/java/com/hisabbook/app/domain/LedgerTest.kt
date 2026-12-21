package com.hisabbook.app.domain

import com.hisabbook.app.data.db.LedgerEntryEntity
import com.hisabbook.app.data.db.LedgerType
import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LedgerTest {
    private val karachi = ZoneId.of("Asia/Karachi")
    private var nextId = 1L

    private fun at(y: Int, m: Int, d: Int, h: Int = 12): Long =
        ZonedDateTime.of(y, m, d, h, 0, 0, 0, karachi).toInstant().toEpochMilli()

    private fun entry(
        type: LedgerType, amount: Long, time: Long,
        billNumber: Long? = null, reversed: Boolean = false, reversesId: Long? = null
    ) = LedgerEntryEntity(
        id = nextId++, customerId = 1, type = type, amountMinor = amount, entryTime = time,
        billNumber = billNumber, reversed = reversed, reversesId = reversesId
    )

    // ---- running balance ----------------------------------------------------------------------------------

    @Test fun runningBalanceAccumulatesInOrder() {
        // Spec cases 6 and 7: Rs. 500 bill, Rs. 200 paid -> Rs. 300 credit, then Rs. 100 payment -> Rs. 200.
        val list = listOf(
            entry(LedgerType.SALE, 30000, at(2026, 12, 1)),
            entry(LedgerType.PAYMENT, -10000, at(2026, 12, 2))
        )
        val rows = LedgerMath.withRunningBalance(list)
        assertEquals(listOf(30000L, 20000L), rows.map { it.runningBalanceMinor })
        assertEquals(20000L, LedgerMath.balance(list))
    }

    @Test fun advancePaymentGivesNegativeBalance() {
        val rows = LedgerMath.withRunningBalance(
            listOf(entry(LedgerType.SALE, 10000, 1), entry(LedgerType.PAYMENT, -15000, 2))
        )
        assertEquals(-5000L, rows.last().runningBalanceMinor)
    }

    @Test fun viewKeepsTheTrueRunningBalanceWhenFiltering() {
        val all = listOf(
            entry(LedgerType.OPENING, 100000, at(2026, 11, 1)),
            entry(LedgerType.SALE, 20000, at(2026, 12, 1)),
            entry(LedgerType.PAYMENT, -5000, at(2026, 12, 2)),
            entry(LedgerType.ADJUSTMENT, 1000, at(2026, 12, 3))
        )
        val payments = LedgerMath.view(all, LedgerFilter.Payments, DateRange.All)
        assertEquals(1, payments.size)
        assertEquals(115000L, payments[0].runningBalanceMinor) // balance after the payment, not 0 - 5000

        val newestFirst = LedgerMath.view(all, LedgerFilter.All, DateRange.All)
        assertEquals(LedgerType.ADJUSTMENT, newestFirst.first().entry.type)
        assertEquals(116000L, newestFirst.first().runningBalanceMinor)

        val corrections = LedgerMath.view(all, LedgerFilter.Corrections, DateRange.All)
        assertEquals(listOf(LedgerType.ADJUSTMENT), corrections.map { it.entry.type })
    }

    @Test fun viewAppliesDateRange() {
        val all = listOf(
            entry(LedgerType.SALE, 100, at(2026, 11, 30, 23)),
            entry(LedgerType.SALE, 200, at(2026, 12, 1, 0)),
            entry(LedgerType.SALE, 400, at(2026, 12, 31, 23))
        )
        val december = DateRanges.preset(DatePreset.ThisMonth, at(2026, 12, 18), karachi)
        val rows = LedgerMath.view(all, LedgerFilter.All, december)
        assertEquals(listOf(400L, 200L), rows.map { it.entry.amountMinor })
        assertEquals(700L, rows.first().runningBalanceMinor)
    }

    // ---- reversal -----------------------------------------------------------------------------------------

    @Test fun reversalCancelsTheOriginalExactly() {
        // Spec case 9: reversing a transaction restores the balance.
        val sale = entry(LedgerType.SALE, 30000, 1, billNumber = 7)
        val reversal = entry(LedgerType.REVERSAL, LedgerMath.reversalAmount(sale.amountMinor), 2, reversesId = sale.id)
        assertEquals(-30000L, reversal.amountMinor)
        assertEquals(0L, LedgerMath.balance(listOf(sale, reversal)))

        val payment = entry(LedgerType.PAYMENT, -10000, 3)
        val payReversal = entry(LedgerType.REVERSAL, LedgerMath.reversalAmount(payment.amountMinor), 4)
        assertEquals(10000L, payReversal.amountMinor)
        assertEquals(0L, LedgerMath.balance(listOf(payment, payReversal)))
    }

    @Test fun onlySalesAndPaymentsCanBeReversedAndOnlyOnce() {
        assertTrue(LedgerMath.canReverse(entry(LedgerType.SALE, 1, 1)))
        assertTrue(LedgerMath.canReverse(entry(LedgerType.PAYMENT, -1, 1)))
        assertFalse(LedgerMath.canReverse(entry(LedgerType.SALE, 1, 1, reversed = true)))
        assertFalse(LedgerMath.canReverse(entry(LedgerType.OPENING, 1, 1)))
        assertFalse(LedgerMath.canReverse(entry(LedgerType.ADJUSTMENT, 1, 1)))
        assertFalse(LedgerMath.canReverse(entry(LedgerType.REVERSAL, -1, 1)))
    }

    // ---- statements ---------------------------------------------------------------------------------------

    private fun history() = listOf(
        entry(LedgerType.OPENING, 50000, at(2026, 10, 1)),
        entry(LedgerType.SALE, 30000, at(2026, 11, 10), billNumber = 1),         // before December
        entry(LedgerType.SALE, 20000, at(2026, 12, 5), billNumber = 2),
        entry(LedgerType.PAYMENT, -10000, at(2026, 12, 6)),
        entry(LedgerType.ADJUSTMENT, 500, at(2026, 12, 7)),
        entry(LedgerType.ADJUSTMENT, -200, at(2026, 12, 8)),
        entry(LedgerType.REVERSAL, -20000, at(2026, 12, 9), reversesId = 99),
        entry(LedgerType.SALE, 7000, at(2027, 1, 3), billNumber = 3)             // after December
    )

    @Test fun statementForDecember() {
        val december = DateRanges.preset(DatePreset.ThisMonth, at(2026, 12, 18), karachi)
        val s = StatementBuilder.build(history(), december)
        assertEquals(80000L, s.openingBalanceMinor)                   // 500 opening + 300 November sale
        assertEquals(5, s.rows.size)
        assertEquals(20000L, s.totals.creditSalesMinor)
        assertEquals(10000L, s.totals.paymentsMinor)
        assertEquals(500L, s.totals.adjustmentsUpMinor)
        assertEquals(200L, s.totals.adjustmentsDownMinor)
        assertEquals(-20000L, s.totals.reversalsNetMinor)
        assertEquals(70300L, s.closingBalanceMinor)
        assertTrue(s.isConsistent)
        assertEquals(80000L + 20000L, s.rows.first().runningBalanceMinor)
        assertEquals(s.closingBalanceMinor, s.rows.last().runningBalanceMinor)
    }

    @Test fun allTimeStatementShowsOpeningBalanceAsTheOpeningFigure() {
        val s = StatementBuilder.build(history(), DateRange.All)
        assertEquals(50000L, s.openingBalanceMinor)
        assertTrue(s.rows.none { it.entry.type == LedgerType.OPENING })
        assertEquals(LedgerMath.balance(history()), s.closingBalanceMinor)
        assertTrue(s.isConsistent)
    }

    @Test fun statementWithNoMovementKeepsOpeningAsClosing() {
        val quiet = DateRange(at(2026, 12, 20), at(2026, 12, 25))
        val s = StatementBuilder.build(history(), quiet)
        assertTrue(s.rows.isEmpty())
        assertEquals(s.openingBalanceMinor, s.closingBalanceMinor)
        assertEquals(70300L, s.closingBalanceMinor)
        assertTrue(s.isConsistent)
    }

    @Test fun statementEndingBeforeTheCustomerExistedIsZero() {
        val s = StatementBuilder.build(history(), DateRange(at(2026, 1, 1), at(2026, 2, 1)))
        assertEquals(0L, s.openingBalanceMinor)
        assertEquals(0L, s.closingBalanceMinor)
        assertTrue(s.isConsistent)
    }

    @Test fun plainTextStatementContainsTheKeyFigures() {
        val s = StatementBuilder.build(history(), DateRange.All)
        val labels = StatementLabels(
            "Statement", "Customer", "Phone", "Period", "All time", "Opening balance", "Credit sales",
            "Payments", "Adjustments", "Reversals", "Closing balance", "Bal"
        )
        val text = StatementText.build(
            "Ali Store", "Bilal", "+923001234567", s, Currency.PKR, labels,
            formatDate = { "d$it" }, typeLabel = { it.name }, billLabel = { BillNumber.format(it) }
        )
        assertTrue(text.startsWith("Ali Store\nStatement\nCustomer: Bilal\nPhone: +923001234567\nPeriod: All time"))
        assertTrue(text.contains("Opening balance: Rs. 500"))
        assertTrue(text.contains("SALE (HB-00001) | +Rs. 300"))
        assertTrue(text.endsWith("Closing balance: Rs. 773"))
    }

    // ---- date ranges --------------------------------------------------------------------------------------

    @Test fun presetRangesUseTheShopTimeZone() {
        val now = at(2026, 12, 18)
        val month = DateRanges.preset(DatePreset.ThisMonth, now, karachi)
        assertEquals(at(2026, 12, 1, 0), month.fromMillis)
        assertEquals(at(2027, 1, 1, 0), month.toExclusiveMillis)

        val last30 = DateRanges.preset(DatePreset.Last30Days, now, karachi)
        assertEquals(at(2026, 11, 19, 0), last30.fromMillis)          // today + 29 days back = 30 calendar days
        assertEquals(at(2026, 12, 19, 0), last30.toExclusiveMillis)

        val year = DateRanges.preset(DatePreset.ThisYear, now, karachi)
        assertEquals(at(2026, 1, 1, 0), year.fromMillis)
        assertEquals(at(2027, 1, 1, 0), year.toExclusiveMillis)

        assertEquals(DateRange.All, DateRanges.preset(DatePreset.AllTime, now, karachi))
    }

    @Test fun lateEveningStaysInTheSameLocalDay() {
        // 23:30 in Karachi is still the 31st locally even though it is already past 18:30 UTC.
        val late = at(2026, 12, 31, 23)
        assertTrue(DateRanges.preset(DatePreset.ThisMonth, late, karachi).contains(late))
        assertFalse(DateRanges.preset(DatePreset.ThisMonth, at(2027, 1, 1, 0) + 1, karachi).contains(late))
    }

    @Test fun customRangeIncludesBothPickedDays() {
        val utcMidnight = { y: Int, m: Int, d: Int -> ZonedDateTime.of(y, m, d, 0, 0, 0, 0, ZoneId.of("UTC")).toInstant().toEpochMilli() }
        val r = DateRanges.custom(utcMidnight(2026, 12, 5), utcMidnight(2026, 12, 7), karachi)
        assertNotNull(r)
        assertEquals(at(2026, 12, 5, 0), r!!.fromMillis)
        assertEquals(at(2026, 12, 8, 0), r.toExclusiveMillis)
        assertTrue(r.contains(at(2026, 12, 7, 23)))
        assertFalse(r.contains(at(2026, 12, 8, 0)))
        // single day
        val one = DateRanges.custom(utcMidnight(2026, 12, 5), utcMidnight(2026, 12, 5), karachi)!!
        assertTrue(one.contains(at(2026, 12, 5, 9)))
        assertFalse(one.contains(at(2026, 12, 6, 0)))
        assertNull(DateRanges.custom(utcMidnight(2026, 12, 7), utcMidnight(2026, 12, 5), karachi))
    }

    // ---- validation ---------------------------------------------------------------------------------------

    @Test fun adjustmentNeedsAnAmountAndAReason() {
        val ok = LedgerValidation.adjustment("250.50", AdjustmentDirection.Increase, "  Bill mistake  ")
        assertTrue(ok.isValid)
        assertEquals(25050L, ok.signedAmountMinor)
        assertEquals("Bill mistake", ok.note)

        val down = LedgerValidation.adjustment("100", AdjustmentDirection.Decrease, "Discount given")
        assertEquals(-10000L, down.signedAmountMinor)

        assertEquals(setOf(LedgerProblem.AmountInvalid), LedgerValidation.adjustment("0", AdjustmentDirection.Increase, "abc").problems)
        assertEquals(setOf(LedgerProblem.AmountInvalid), LedgerValidation.adjustment("-5", AdjustmentDirection.Increase, "abc").problems)
        assertEquals(setOf(LedgerProblem.AmountInvalid), LedgerValidation.adjustment("", AdjustmentDirection.Increase, "abc").problems)
        assertEquals(setOf(LedgerProblem.NoteTooShort), LedgerValidation.adjustment("5", AdjustmentDirection.Increase, " a ").problems)
        assertEquals(setOf(LedgerProblem.NoteTooLong), LedgerValidation.adjustment("5", AdjustmentDirection.Increase, "x".repeat(201)).problems)
        assertEquals(
            setOf(LedgerProblem.AmountTooLarge),
            LedgerValidation.adjustment("100000000000.01", AdjustmentDirection.Increase, "abc").problems
        )
        assertNull(LedgerValidation.adjustment("0", AdjustmentDirection.Increase, "abc").signedAmountMinor)
    }

    @Test fun adjustmentAcceptsUrduDigits() {
        assertEquals(50000L, LedgerValidation.adjustment("٥٠٠", AdjustmentDirection.Increase, "abc").signedAmountMinor)
    }

    @Test fun reversalNeedsAReason() {
        assertTrue(LedgerValidation.reason("Wrong customer").isValid)
        assertEquals(setOf(LedgerProblem.NoteTooShort), LedgerValidation.reason("  ").problems)
    }

    @Test fun rangeSelectionResolvesPresetsAndCustom() {
        val now = at(2026, 12, 18)
        assertEquals(DateRange.All, RangeSelection().resolve(now, karachi))
        assertEquals(
            DateRanges.preset(DatePreset.ThisMonth, now, karachi),
            RangeSelection(DatePreset.ThisMonth).resolve(now, karachi)
        )
        val custom = DateRange(1, 2)
        assertEquals(custom, RangeSelection(DatePreset.Custom, custom).resolve(now, karachi))
        // A custom selection without a chosen range falls back to everything instead of hiding all rows.
        assertEquals(DateRange.All, RangeSelection(DatePreset.Custom, null).resolve(now, karachi))
    }

    @Test fun balanceMatchesStatementClosingForAnyRange() {
        val h = history()
        val ranges = listOf(
            DateRange.All,
            DateRange(at(2026, 11, 1), at(2026, 12, 1)),
            DateRange(at(2026, 12, 6), at(2026, 12, 9)),
            DateRange(at(2027, 1, 1), null),
            DateRange(null, at(2026, 11, 11))
        )
        ranges.forEach { r ->
            val s = StatementBuilder.build(h, r)
            val end = r.toExclusiveMillis
            val expected = LedgerMath.balance(h.filter { end == null || it.entryTime < end })
            assertEquals("closing balance for $r", expected, s.closingBalanceMinor)
            assertTrue("consistent for $r", s.isConsistent)
        }
    }
}

