package com.hisabbook.app.domain

import com.hisabbook.app.data.db.ProductEntity
import com.hisabbook.app.data.db.StockItem
import com.hisabbook.app.data.db.UnitDimension
import com.hisabbook.app.data.db.UnitEntity
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Audit fix rules: expenses, net profit, product display units, inventory honesty. Pure JVM tests. */
class ExpensesAndAuditReportsTest {

    private val zone = ZoneId.of("Asia/Karachi")
    private fun ms(y: Int, m: Int, d: Int, h: Int = 12) = ZonedDateTime.of(y, m, d, h, 0, 0, 0, zone).toInstant().toEpochMilli()
    private fun unit(id: Long, name: String, dim: UnitDimension, toBase: Long) = UnitEntity(
        id = id, code = name.lowercase(), name = name, symbol = name.lowercase(), dimension = dim,
        toBase = toBase, builtIn = true, sortOrder = id.toInt(), createdAt = 0
    )
    private val gram = unit(1, "Gram", UnitDimension.WEIGHT, 1_000)
    private val kilo = unit(2, "Kilogram", UnitDimension.WEIGHT, 1_000_000)
    private val packet = unit(4, "Packet", UnitDimension.OTHER, 1)
    private val units = listOf(gram, kilo, packet)

    // ---- expenses ---------------------------------------------------------------------------------------------------
    private val now = ms(2026, 12, 20)

    @Test fun validExpenseKeepsBusinessDateSeparateFromEntryTime() {
        val c = ExpenseRules.check("1200.50", "  Rent ", "shop", LocalDate.of(2026, 12, 1), null, now, zone)
        assertTrue(c.isValid)
        assertEquals(120_050L, c.amountMinor)
        assertEquals("Rent", c.category)
        assertEquals("2026-12-01", c.timing!!.businessDate)
        assertTrue(c.timing!!.historical)
        assertEquals(now, c.timing!!.enteredAt)
        assertTrue(c.timing!!.effectiveMillis < now)
    }

    @Test fun invalidExpensesAreRejected() {
        assertTrue(ExpenseProblem.AmountInvalid in ExpenseRules.check("0", "Rent", "", LocalDate.of(2026, 12, 1), null, now, zone).problems)
        assertTrue(ExpenseProblem.CategoryMissing in ExpenseRules.check("5", "  ", "", LocalDate.of(2026, 12, 1), null, now, zone).problems)
        assertTrue(ExpenseProblem.DateInFuture in ExpenseRules.check("5", "Rent", "", LocalDate.of(2026, 12, 21), null, now, zone).problems)
        assertTrue(ExpenseProblem.DateMissing in ExpenseRules.check("5", "Rent", "", null, null, now, zone).problems)
    }

    @Test fun voidNeedsAReason() {
        assertNull(ExpenseRules.voidReason("  "))
        assertNull(ExpenseRules.voidReason("ab"))
        assertEquals("entered twice", ExpenseRules.voidReason(" entered twice "))
    }

    // ---- net profit -------------------------------------------------------------------------------------------------
    private val completeProfit = ProfitSummary(netRevenueMinor = 100_000, recordedCostMinor = 60_000, lineCount = 3, costedLines = 3)
    private val incompleteProfit = ProfitSummary(netRevenueMinor = 100_000, recordedCostMinor = 20_000, lineCount = 3, costedLines = 1)

    @Test fun netProfitIsUnavailableWithoutTrackedExpenses() {
        val r = NetProfitMath.of(completeProfit, ExpenseSummary.Empty) as NetProfit.Unavailable
        assertTrue(r.expensesNotTracked)
        assertFalse(r.costIncomplete)
    }

    @Test fun netProfitIsUnavailableWithIncompleteCost() {
        val tracked = ExpenseSummary(1, 10_000, 0, 0, 1)
        val r = NetProfitMath.of(incompleteProfit, tracked) as NetProfit.Unavailable
        assertTrue(r.costIncomplete)
        assertNull(incompleteProfit.grossProfitMinor)   // gross profit with incomplete cost data is never a number
    }

    @Test fun netProfitIsGrossMinusRecordedExpenses() {
        val r = NetProfitMath.of(completeProfit, ExpenseSummary(2, 15_000, 1, 500, 3)) as NetProfit.Available
        assertEquals(40_000L, r.grossMinor)
        assertEquals(25_000L, r.netMinor)
    }

    @Test fun trackedButEmptyPeriodIsARealZero() {
        val r = NetProfitMath.of(completeProfit, ExpenseSummary(0, 0, 0, 0, 5)) as NetProfit.Available
        assertEquals(40_000L, r.netMinor)
    }

    // ---- product display units --------------------------------------------------------------------------------------
    private fun row(name: String, u: UnitEntity, qty: Long, net: Long) = ProductSalesRow(1, name, u, qty, net, 0, 1, 0)

    @Test fun fifteenHundredGramsDisplayAsOnePointFiveKilogram() {
        val shown = ProductReport.normalizeForDisplay(listOf(row("Mix Dhood", gram, 1_500_000, 30_000)), units).single()
        assertEquals(kilo, shown.unit)
        assertEquals(1_500L, shown.qtyMilli)                 // 1.5 kg
        assertEquals(20_000L, shown.averageRateMinor)        // Rs. 200 per Kilogram
    }

    @Test fun gramRowKeepsRatePerGramWhenNotNormalised() {
        val g = row("Mix Dhood", gram, 1_500_000, 30_000)
        assertEquals(20L, g.averageRateMinor)                // Rs. 0.20 per Gram
    }

    @Test fun smallGramQuantityStaysInGramsAndKilogramsStay() {
        val out = ProductReport.normalizeForDisplay(listOf(row("A", gram, 800_000, 100), row("Dhood", kilo, 4_000, 88_000)), units)
        assertEquals(gram, out[0].unit)
        assertEquals(kilo, out[1].unit)
        assertEquals(4_000L, out[1].qtyMilli)
        assertEquals(22_000L, out[1].averageRateMinor)       // Rs. 220 per Kilogram
    }

    @Test fun inexactConversionIsNotNormalised() {
        // 1234.5 g would need rounding in kg, so it stays in grams
        val out = ProductReport.normalizeForDisplay(listOf(row("A", gram, 1_234_500, 100)), units).single()
        assertEquals(gram, out.unit)
    }

    @Test fun packetsAreNeverConverted() {
        val out = ProductReport.normalizeForDisplay(listOf(row("Tea", packet, 3_000, 270_000)), units).single()
        assertEquals(packet, out.unit)
    }

    @Test fun mergeKeepsNewestSaleTimeName() {
        val a = row("Dhood", kilo, 1_000, 1).copy(lastSoldTime = 10)
        val b = row("Dhood Special", gram, 500_000, 1).copy(lastSoldTime = 20)
        assertEquals("Dhood Special", ProductReport.merge(listOf(a, b)).single().name)
    }

    // ---- inventory honesty ------------------------------------------------------------------------------------------
    private fun stock(id: Long, level: Long, min: Long, buy: Long?) = StockItem(
        ProductEntity(id = id, name = "P$id", categoryId = null, unitId = kilo.id, purchasePriceMinor = buy, sellingPriceMinor = 100,
            trackStock = true, minStockMilli = min, createdAt = 0, updatedAt = 0), kilo, null, level, false
    )

    @Test fun threeProductsNoneTrackedIsNotZeroStock() {
        val r = InventoryMath.build(activeProducts = 3, items = emptyList())
        assertEquals(3, r.activeProducts)
        assertEquals(0, r.trackedProducts)
        assertEquals(3, r.untrackedProducts)
        assertTrue(r.lowStock.isEmpty() && r.outOfStock.isEmpty())
        assertFalse(r.valuationAvailable)                    // "Not available", not Rs. 0
    }

    @Test fun valuationNeedsAtLeastOnePricedTrackedProduct() {
        assertFalse(InventoryMath.build(2, listOf(stock(1, 5_000, 1_000, null))).valuationAvailable)
        val r = InventoryMath.build(3, listOf(stock(1, 5_000, 1_000, 10_000), stock(2, 2_000, 1_000, null)))
        assertTrue(r.valuationAvailable)
        assertEquals(1, r.unpricedProducts)
        assertEquals(1, r.untrackedProducts)
        assertEquals(50_000L, r.valuationMinor)              // 5 kg x Rs. 100 only; the unpriced product adds nothing
    }
}
