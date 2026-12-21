package com.hisabbook.app.domain.docs

import com.hisabbook.app.domain.Currency
import com.hisabbook.app.domain.DateRange
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/** Report export: CSV content, reconciliation guard and PDF pagination. Written for the JVM; see DEVELOPMENT_STATUS (not yet run). */
class ReportExportTest {

    private val range = DateRange(millis(2026, 12, 1, 0), millis(2026, 12, 20, 0))

    private fun sale(no: Long, total: Long, paid: Long, customer: String? = "Ali", status: String = "PAID", day: Int = 5) =
        ExportSaleRow(no, millis(2026, 12, day), customer, total, paid, total - paid, 0, status, null)

    private fun data(
        sales: List<ExportSaleRow> = listOf(sale(1, 10000, 10000), sale(2, 5000, 0, "علی خان", "UNPAID")),
        payments: List<ExportPaymentRow> = listOf(ExportPaymentRow(millis(2026, 12, 6), "علی خان", 3000, false, null)),
        outstanding: List<ExportOutstandingRow> = listOf(ExportOutstandingRow("علی خان", "0300-1", 2000, null)),
        products: List<ExportProductRow> = listOf(ExportProductRow("Rice", 2500, "kg", 15000, null, null, 2, 1)),
        profit: ExportProfit = ExportProfit(ExportProfitStatus.IncompleteCost, 15000, 6000, null, 2, 1),
        expenses: ExportExpenses = ExportExpenses(false, 0, 0, 0, 0, emptyList(), emptyList())
    ): ReportExportData {
        val live = sales.filter { !it.reversed }
        val pays = payments.filter { !it.reversed }
        return ReportExportData(
            SHOP, Currency.PKR, range, PKT, NOW,
            live.size, live.sumOf { it.totalMinor }, live.sumOf { it.paidMinor }, live.sumOf { it.remainingMinor }, 0,
            sales.count { it.reversed }, sales.filter { it.reversed }.sumOf { it.totalMinor },
            pays.size, pays.sumOf { it.amountMinor }, payments.count { it.reversed }, payments.filter { it.reversed }.sumOf { it.amountMinor },
            outstanding.size, outstanding.sumOf { it.balanceMinor },
            profit, expenses, ExportInventory(3, 1, 2, 0, 0, null, 1, emptyList()),
            sales, payments, outstanding, products
        )
    }

    @Test fun csvStartsWithBomAndUsesCrLf() {
        val csv = ReportCsv.build(data())
        assertTrue(csv.startsWith("\uFEFF"))
        assertTrue(csv.lines().first().contains("Section"))
        assertTrue(csv.contains("\r\n"))
    }

    @Test fun csvQuotesCommasAndQuotes() {
        assertEquals("\"a,b\"", CsvWriter.field("a,b"))
        assertEquals("\"say \"\"hi\"\"\"", CsvWriter.field("say \"hi\""))
        assertEquals("plain", CsvWriter.field("plain"))
        assertEquals("علی خان", CsvWriter.field("علی خان"))
    }

    @Test fun csvAmountsArePlainDecimals() {
        assertEquals("1250.50", CsvWriter.amount(125050))
        assertEquals("0.05", CsvWriter.amount(5))
        assertEquals("", CsvWriter.amount(null))
        assertEquals("1.5", CsvWriter.qty(1500))
    }

    @Test fun csvNeutralisesFormulaText() {
        assertEquals("'=1+1", CsvWriter.safeText("=1+1"))
        assertEquals("'@x", CsvWriter.safeText("@x"))
        assertEquals("Ali", CsvWriter.safeText("Ali"))
        assertEquals("+92 300 1", CsvWriter.safePhone("+92 300 1"))
    }

    @Test fun missingCostNeverBecomesProfit() {
        val csv = ReportCsv.build(data())
        assertTrue(csv.contains("NOT AVAILABLE"))
        assertTrue(csv.contains("COST MISSING"))
        assertFalse(csv.contains("COST COMPLETE"))
    }

    @Test fun noExpensesIsNotZero() {
        val csv = ReportCsv.build(data())
        assertTrue(csv.contains("Not recorded"))
    }

    @Test fun reversedBillsListedButNotCounted() {
        val d = data(sales = listOf(sale(1, 10000, 10000), sale(2, 5000, 0, status = "REVERSED")))
        assertEquals(10000, d.salesTotalMinor)
        assertEquals(1, d.billCount)
        assertTrue(ReportCsv.build(d).contains("REVERSED"))
    }

    @Test fun inconsistentTotalsAreRefused() {
        val good = data()
        val bad = good.copy(salesTotalMinor = good.salesTotalMinor + 1)
        try { ReportCsv.build(bad); fail() } catch (e: DocumentIntegrityException) { }
        try { ReportLayout.report(bad, DocLanguage.ENGLISH, PageSpec.A4, FakeMeasurer); fail() } catch (e: DocumentIntegrityException) { }
    }

    @Test fun fileNameFollowsThePeriod() {
        assertEquals("HisabBook_Report_2026-12-01_to_2026-12-19.csv", ReportCsv.fileName(range, PKT, "csv"))
        assertEquals("HisabBook_Report_All_Time.pdf", ReportCsv.fileName(DateRange.All, PKT, "pdf"))
    }

    @Test fun pdfShowsWarningsAndPeriod() {
        val doc = ReportLayout.report(data(), DocLanguage.ENGLISH, PageSpec.A4, FakeMeasurer)
        val text = doc.pages.flatMap { it.texts }.joinToString("\n")
        assertTrue(text.contains("Data warnings"))
        assertTrue(text.contains("Not available"))
        assertTrue(text.contains("Not recorded"))
        assertTrue(text.contains("01 Dec 2026 - 19 Dec 2026"))
        assertTrue(text.contains("Rs. 15,000"))
    }

    @Test fun manyRowsPaginateAndKeepEveryRow() {
        val outs = (1..400).map { ExportOutstandingRow("Customer $it", null, 100L * it, null) }
        val prods = (1..300).map { ExportProductRow("Product $it", 1000, "kg", 1000L * it, 500L * it, 500L * it, 1, 1) }
        val d = data(outstanding = outs, products = prods, profit = ExportProfit(ExportProfitStatus.Complete, 15000, 6000, 9000, 2, 0))
        val doc = ReportLayout.report(d, DocLanguage.ENGLISH, PageSpec.A4, FakeMeasurer)
        assertTrue(doc.pageCount > 5)
        val all = doc.pages.flatMap { it.texts }
        assertEquals(400, all.count { it.startsWith("Customer ") })
        assertEquals(300, all.count { it.startsWith("Product ") })
        assertTrue(doc.pages.all { p -> p.texts.any { it.startsWith("Page ") } })
        // continuation pages repeat the table header
        assertTrue(doc.pages.drop(1).count { p -> p.texts.contains("Customer") } >= 2)
    }

    @Test fun urduReportLaysOut() {
        val doc = ReportLayout.report(data(), DocLanguage.URDU, PageSpec.A4, FakeMeasurer)
        assertTrue(doc.pages.flatMap { it.texts }.any { it.contains("کاروباری رپورٹ") })
        assertTrue(doc.pages.flatMap { it.texts }.any { it.contains("علی خان") })
    }
}
