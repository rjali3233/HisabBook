package com.hisabbook.app.domain.docs

import com.hisabbook.app.data.db.LedgerType
import com.hisabbook.app.domain.DatePreset
import com.hisabbook.app.domain.DateRange
import com.hisabbook.app.domain.DateRanges
import com.hisabbook.app.domain.RangeSelection
import com.hisabbook.app.domain.SaleStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StatementTest {

    private val d1 = millis(2026, 10, 5)
    private val d2 = millis(2026, 11, 3, 11, 20)
    private val d3 = millis(2026, 11, 12, 16, 45)
    private val d4 = millis(2026, 12, 2)

    private val base = listOf(
        ledger(LedgerType.OPENING, 100000, millis(2026, 9, 1), id = 1),
        ledger(LedgerType.SALE, 250000, d1, bill = 3, sale = 3, id = 2),
        ledger(LedgerType.PAYMENT, -100000, d2, id = 3),
        ledger(LedgerType.SALE, 80000, d3, bill = 5, sale = 5, id = 4),
        ledger(LedgerType.ADJUSTMENT, -5000, d4, note = "Discount agreed", id = 5)
    )

    private fun table(range: DateRange, entries: List<com.hisabbook.app.data.db.LedgerEntryEntity> = base,
                      bills: List<StatementBill> = emptyList()) =
        StatementTables.build(statementData(entries, range, bills), DocLanguage.ENGLISH)

    private val november = DateRanges.preset(DatePreset.Custom, 0, PKT).let {
        DateRange(millis(2026, 11, 1, 0), millis(2026, 12, 1, 0))
    }

    @Test fun openingBalanceIncludesEverythingBeforeTheRange() {
        val t = table(november)
        // opening 1000 + credit sale 2500 (Oct 5) = 3500; the current balance (3250) is not used
        assertEquals(350000L, t.openingMinor)
        assertEquals(350000L, t.lines.first().balanceMinor)
    }

    @Test fun creditSalesAndPaymentsLandInTheRightColumns() {
        val t = table(november)
        val rows = t.lines.drop(1)
        assertEquals(2, rows.size)
        assertEquals(LineKind.Payment, rows[0].kind)
        assertEquals(100000L, rows[0].creditMinor); assertEquals(0L, rows[0].debitMinor)
        assertEquals(LineKind.CreditSale, rows[1].kind)
        assertEquals(80000L, rows[1].debitMinor); assertEquals(0L, rows[1].creditMinor)
    }

    @Test fun runningAndClosingBalances() {
        val t = table(november)
        assertEquals(listOf(350000L, 250000L, 330000L), t.lines.map { it.balanceMinor })
        assertEquals(330000L, t.closingMinor)
        assertTrue(t.reconciles)
        assertEquals(350000L + 80000L - 100000L, t.closingMinor)
    }

    @Test fun allTimeStatementStartsFromZeroAndShowsOpeningEntryAsTheOpeningFigure() {
        val t = table(DateRange.All)
        assertEquals(100000L, t.openingMinor)       // the customer's OPENING entry is the opening figure
        assertEquals(325000L, t.closingMinor)
        assertTrue(t.reconciles)
        assertEquals(4, t.lines.size - 1)
    }

    @Test fun customDateRangeUsesBothDaysInclusive() {
        val r = DateRanges.custom(
            java.time.LocalDate.of(2026, 11, 3).atStartOfDay(java.time.ZoneOffset.UTC).toInstant().toEpochMilli(),
            java.time.LocalDate.of(2026, 11, 12).atStartOfDay(java.time.ZoneOffset.UTC).toInstant().toEpochMilli(), PKT
        )!!
        val t = table(r)
        assertEquals(2, t.lines.size - 1)           // Nov 3 payment and Nov 12 sale, both included
    }

    @Test fun emptyStatementStillShowsOpeningEqualsClosing() {
        val r = DateRange(millis(2027, 1, 1, 0), millis(2027, 2, 1, 0))
        val data = statementData(base, r)
        val t = StatementTables.build(data, DocLanguage.ENGLISH)
        assertEquals(1, t.lines.size)
        assertEquals(t.openingMinor, t.closingMinor)
        val doc = DocLayouts.statement(data, DocLanguage.ENGLISH, PageSpec.A4, FakeMeasurer)
        assertTrue("No transactions in this period." in doc.pages.flatMap { it.texts })
        assertEquals(1, doc.pageCount)
    }

    @Test fun reversedBillAndPaymentAreRepresentedAsCancellingEntries() {
        val entries = listOf(
            ledger(LedgerType.OPENING, 0, millis(2026, 9, 1), id = 1),
            ledger(LedgerType.SALE, 60000, d2, bill = 8, sale = 8, reversed = true, id = 2),
            ledger(LedgerType.REVERSAL, -60000, d3, bill = 8, sale = 8, reverses = 2, id = 3, note = "Wrong bill"),
            ledger(LedgerType.PAYMENT, -20000, d3, reversed = true, id = 4),
            ledger(LedgerType.REVERSAL, 20000, d4, reverses = 4, id = 5, note = "Bounced")
        )
        val t = table(DateRange.All, entries)
        val byId = t.lines.drop(1)
        assertEquals("Credit Sale HB-00008 (Reversed)", byId[0].description)
        assertEquals("Reversal of bill HB-00008", byId[1].description)
        assertEquals(60000L, byId[1].creditMinor)               // cancels the sale: credit column
        assertEquals("Payment Received (Reversed)", byId[2].description)
        assertEquals("Reversal of payment", byId[3].description)
        assertEquals(20000L, byId[3].debitMinor)                // cancels the payment: debit column
        assertEquals(0L, t.closingMinor)
        assertTrue(t.reconciles)
    }

    @Test fun adjustmentsUseTheSameSignConvention() {
        val t = table(DateRange.All)
        val adj = t.lines.last()
        assertEquals(LineKind.Adjustment, adj.kind)
        assertEquals(5000L, adj.creditMinor)
        assertEquals("Discount agreed", adj.detail)
    }

    @Test fun historicalDateCorrectionMovesTheRowIntoItsCorrectedPeriod() {
        // The ledger query already supplies the corrected effective time; the statement trusts it.
        val corrected = base.map { if (it.id == 4L) it.copy(entryTime = millis(2026, 10, 20)) else it }
        val nov = table(november, corrected)
        assertEquals(1, nov.lines.size - 1)                     // the bill no longer sits in November
        val oct = table(DateRange(millis(2026, 10, 1, 0), millis(2026, 11, 1, 0)), corrected)
        assertTrue(oct.lines.any { it.description == "Credit Sale HB-00005" })
        assertTrue(oct.reconciles && nov.reconciles)
    }

    @Test fun fullyPaidBillsOfACustomerAreListedAsCashSalesWithoutTouchingTheBalance() {
        val bills = listOf(
            StatementBill(30, 21, millis(2026, 11, 8), 45000, 45000, 0, SaleStatus.PAID),
            StatementBill(31, 22, millis(2026, 11, 9), 70000, 20000, 50000, SaleStatus.PARTIAL),   // has a ledger row, no memo
            StatementBill(32, 23, millis(2026, 11, 10), 12000, 12000, 0, SaleStatus.REVERSED)
        )
        val t = table(november, bills = bills)
        val cash = t.lines.filter { it.kind == LineKind.CashSale }
        assertEquals(1, cash.size)
        assertEquals(45000L, cash[0].debitMinor); assertEquals(45000L, cash[0].creditMinor)
        assertEquals("Cash Sale HB-00021", cash[0].description)
        val void = t.lines.single { it.kind == LineKind.CashSaleVoid }
        assertEquals(0L, void.debitMinor + void.creditMinor)
        assertEquals(330000L, t.closingMinor)                   // unchanged by memo rows
        assertTrue(t.reconciles)
        // order: Nov 3 payment, Nov 8 cash sale, Nov 9? none, Nov 10 void, Nov 12 sale
        assertEquals(listOf(LineKind.Opening, LineKind.Payment, LineKind.CashSale, LineKind.CashSaleVoid, LineKind.CreditSale), t.lines.map { it.kind })
    }

    @Test fun partlyPaidCreditSaleShowsTheCounterPaymentInDetail() {
        val bills = listOf(StatementBill(5, 5, d3, 120000, 40000, 80000, SaleStatus.PARTIAL))
        val t = table(november, bills = bills)
        val sale = t.lines.single { it.kind == LineKind.CreditSale }
        assertEquals("Bill total Rs. 1,200, paid at counter Rs. 400", sale.detail)
        assertEquals(80000L, sale.debitMinor)
    }

    // ---- pagination -------------------------------------------------------------------------------------

    private fun bigLedger(n: Int): List<com.hisabbook.app.data.db.LedgerEntryEntity> {
        val out = ArrayList<com.hisabbook.app.data.db.LedgerEntryEntity>()
        out += ledger(LedgerType.OPENING, 150000, millis(2025, 1, 1), id = 1)
        var id = 2L
        for (i in 1..n) {
            val time = millis(2026, 1, 1) + i * 3_600_000L
            if (i % 3 == 0) out += ledger(LedgerType.PAYMENT, -(1000L + i), time, id = id++)
            else out += ledger(LedgerType.SALE, 2000L + i, time, bill = i.toLong(), sale = i.toLong(), id = id++)
        }
        return out
    }

    @Test fun thousandsOfRowsPaginateWithoutLosingOrReorderingAny() {
        val n = 1500
        val data = statementData(bigLedger(n))
        val doc = DocLayouts.statement(data, DocLanguage.ENGLISH, PageSpec.A4, FakeMeasurer)
        assertTrue("expected many pages, got ${doc.pageCount}", doc.pageCount > 20)
        val table = StatementTables.build(data, DocLanguage.ENGLISH)
        assertEquals(n + 1, table.lines.size)
        assertTrue(table.reconciles)

        // every sale / payment description appears exactly once and in order across pages
        val sales = doc.pages.flatMap { it.texts }.filter { it.startsWith("Credit Sale HB-") }
        val expected = (1..n).filter { it % 3 != 0 }.map { "Credit Sale HB-" + it.toString().padStart(5, '0') }
        assertEquals(expected, sales)
        assertEquals(n / 3, doc.pages.flatMap { it.texts }.count { it == "Payment Received" })
    }

    @Test fun headersRepeatOnEveryPageAndPageNumbersAreCorrect() {
        val doc = DocLayouts.statement(statementData(bigLedger(400)), DocLanguage.ENGLISH, PageSpec.A4, FakeMeasurer)
        assertTrue(doc.pageCount >= 3)
        doc.pages.forEachIndexed { i, p ->
            assertTrue("table header missing on page ${i + 1}", "Description" in p.texts)
            assertTrue("Debit" in p.texts && "Credit" in p.texts)
            assertTrue("Page ${i + 1} of ${doc.pageCount}" in p.texts)
        }
    }

    @Test fun carriedForwardAlwaysEqualsNextPagesBroughtForward() {
        val data = statementData(bigLedger(400))
        val doc = DocLayouts.statement(data, DocLanguage.ENGLISH, PageSpec.A4, FakeMeasurer)
        for (i in 0 until doc.pageCount - 1) {
            val cur = doc.pages[i].texts
            val next = doc.pages[i + 1].texts
            val ci = cur.indexOf("Balance carried forward")
            val bi = next.indexOf("Balance brought forward")
            assertTrue("page ${i + 1} has no carry row", ci >= 0)
            assertTrue("page ${i + 2} has no brought-forward row", bi >= 0)
            // the figure printed after the label in reading order (Start label, then balance)
            assertEquals(cur[ci + 1], next[bi + 1])
        }
    }

    @Test fun closingBalanceAndTotalsAreOnTheFinalPage() {
        val data = statementData(bigLedger(400))
        val table = StatementTables.build(data, DocLanguage.ENGLISH)
        val doc = DocLayouts.statement(data, DocLanguage.ENGLISH, PageSpec.A4, FakeMeasurer)
        val last = doc.pages.last().texts
        assertTrue("Closing Balance" in last)
        val f = DocFormat(DocLanguage.ENGLISH, data.currency, PKT)
        assertTrue(f.money(table.closingMinor) in last)
        assertTrue(f.money(table.totalDebitsMinor) in last && f.money(table.totalCreditsMinor) in last)
        assertEquals(1, doc.pages.count { "Closing Balance" in it.texts && "Opening Balance + Debits - Credits = Closing Balance" in it.texts })
    }

    @Test fun statementNeverEndsAPageWithoutRoomForItsCarryRow() {
        // A very tall final block must move to a new page together with a brought-forward row.
        for (n in 1..120) {
            val doc = DocLayouts.statement(statementData(bigLedger(n)), DocLanguage.ENGLISH, PageSpec.A4, FakeMeasurer)
            for (p in doc.pages.dropLast(1)) assertTrue("n=$n", "Balance carried forward" in p.texts)
            assertTrue("n=$n", "Closing Balance" in doc.pages.last().texts)
        }
    }

    @Test fun statementNumberAndPeriodTexts() {
        val r = DateRange(millis(2026, 12, 1, 0), millis(2026, 12, 20, 0))
        assertEquals("ST-0004-20261201-20261219", DocNumbers.statement(4, r, NOW, PKT))
        assertEquals("ST-0004-ALL-20261219", DocNumbers.statement(4, DateRange.All, NOW, PKT))
        val f = DocFormat(DocLanguage.ENGLISH, com.hisabbook.app.domain.Currency.PKR, PKT)
        assertEquals("01 Dec 2026 - 19 Dec 2026", f.period(r))
        assertEquals("All time", f.period(DateRange.All))
    }

    @Test fun headerShowsCustomerAndGenerationDetails() {
        val data = statementData(base, november, address = "Street 5, Lahore")
        val t = DocLayouts.statement(data, DocLanguage.ENGLISH, PageSpec.A4, FakeMeasurer).pages.flatMap { it.texts }
        assertTrue("Ahmed" in t && "0301-5550101" in t && "Street 5, Lahore" in t)
        assertTrue("01 Nov 2026 - 30 Nov 2026" in t)
        assertTrue("19 Dec 2026, 06:16 PM" in t)
        assertTrue("PKR" in t)
        assertTrue("Statement No.: ST-0001-ALL-20261219" in t)
    }

    @Test fun inconsistentStatementIsRefusedNotPrinted() {
        val data = statementData(base, november)
        val broken = data.copy(statement = data.statement.copy(closingBalanceMinor = data.statement.closingBalanceMinor + 1))
        try {
            DocLayouts.statement(broken, DocLanguage.ENGLISH, PageSpec.A4, FakeMeasurer)
            throw AssertionError("should have refused")
        } catch (e: DocumentIntegrityException) { }
        assertFalse(RangeSelection(DatePreset.AllTime).resolve(NOW, PKT).fromMillis != null)
    }
}
