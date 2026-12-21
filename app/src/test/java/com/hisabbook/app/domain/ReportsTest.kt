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

/** Stage 10 report rules. Pure JVM tests: no Android, no database. */
class ReportsTest {

    private val zone = ZoneId.of("Asia/Karachi")
    private fun ms(y: Int, m: Int, d: Int, h: Int = 0, mi: Int = 0, s: Int = 0, milli: Int = 0): Long =
        ZonedDateTime.of(y, m, d, h, mi, s, milli * 1_000_000, zone).toInstant().toEpochMilli()

    private fun unit(id: Long, name: String, dim: UnitDimension, toBase: Long) = UnitEntity(
        id = id, code = name.lowercase(), name = name, symbol = name.lowercase(), dimension = dim,
        toBase = toBase, builtIn = true, sortOrder = id.toInt(), createdAt = 0
    )
    private val gram = unit(1, "g", UnitDimension.WEIGHT, 1_000)
    private val kilo = unit(2, "kg", UnitDimension.WEIGHT, 1_000_000)
    private val litre = unit(3, "L", UnitDimension.VOLUME, 1_000_000)
    private val packet = unit(4, "packet", UnitDimension.OTHER, 1)

    // ---- currency (PKR) ----------------------------------------------------------------------------------------

    @Test fun pkrFormatting() {
        assertEquals("Rs. 500", Money.format(50_000, Currency.PKR))
        assertEquals("Rs. 1,250", Money.format(125_000, Currency.PKR))
        assertEquals("Rs. 25,450.50", Money.format(2_545_050, Currency.PKR))
        assertEquals("Rs. 125,000", Money.format(12_500_000, Currency.PKR))
    }

    // ---- sales summary / comparison --------------------------------------------------------------------------

    @Test fun noBillsMeansAverageZero() {
        assertEquals(0L, SalesSummary.Empty.averageBillMinor)
    }

    @Test fun averageBillIsRoundedToTheNearestPaisa() {
        assertEquals(333L, SalesSummary(3, 1_000, 0, 0, 0, 0).averageBillMinor)
        assertEquals(500L, SalesSummary(3, 1_500, 0, 0, 0, 0).averageBillMinor)
        assertEquals(167L, SalesSummary(6, 1_000, 0, 0, 0, 0).averageBillMinor) // 166.67
    }

    @Test fun percentChangeOnlyWhenThereIsSomethingToCompareWith() {
        assertEquals(50, ReportMath.percentChange(150, 100))
        assertEquals(-50, ReportMath.percentChange(50, 100))
        assertEquals(0, ReportMath.percentChange(100, 100))
        assertNull(ReportMath.percentChange(100, 0))
        assertNull(ReportMath.percentChange(0, 0))
    }

    // ---- profit ----------------------------------------------------------------------------------------------------

    @Test fun grossProfitIsRevenueMinusCostWhenEveryLineHasACost() {
        val p = ProfitSummary(netRevenueMinor = 10_000, recordedCostMinor = 7_000, lineCount = 4, costedLines = 4)
        assertEquals(ProfitStatus.Complete, p.status)
        assertEquals(3_000L, p.grossProfitMinor)
    }

    @Test fun missingCostMeansNoProfitNumberAtAll() {
        val p = ProfitSummary(10_000, 7_000, lineCount = 4, costedLines = 3)
        assertEquals(ProfitStatus.IncompleteCost, p.status)
        assertNull(p.grossProfitMinor)
        assertEquals(1, p.linesWithoutCost)
    }

    @Test fun noSalesIsZeroProfitNotUnavailable() {
        val p = ProfitSummary(0, 0, 0, 0)
        assertEquals(ProfitStatus.NoSales, p.status)
        assertEquals(0L, p.grossProfitMinor)
    }

    @Test fun lossIsNegativeGrossProfit() {
        val p = ProfitSummary(5_000, 6_000, 1, 1)
        assertEquals(-1_000L, p.grossProfitMinor)
    }

    // ---- date ranges, inclusive and exclusive ends -----------------------------------------------------------------

    private val now = ms(2026, 12, 19, 10, 0) // Saturday

    @Test fun todayAndYesterday() {
        val today = DateRanges.preset(DatePreset.Today, now, zone)
        assertEquals(DateRange(ms(2026, 12, 19), ms(2026, 12, 20)), today)
        assertEquals(DateRange(ms(2026, 12, 18), ms(2026, 12, 19)), DateRanges.preset(DatePreset.Yesterday, now, zone))
    }

    @Test fun weeksRunMondayToSunday() {
        assertEquals(DateRange(ms(2026, 12, 14), ms(2026, 12, 21)), DateRanges.preset(DatePreset.ThisWeek, now, zone))
        assertEquals(DateRange(ms(2026, 12, 7), ms(2026, 12, 14)), DateRanges.preset(DatePreset.LastWeek, now, zone))
    }

    @Test fun monthsAndYear() {
        assertEquals(DateRange(ms(2026, 12, 1), ms(2027, 1, 1)), DateRanges.preset(DatePreset.ThisMonth, now, zone))
        assertEquals(DateRange(ms(2026, 11, 1), ms(2026, 12, 1)), DateRanges.preset(DatePreset.LastMonth, now, zone))
        assertEquals(DateRange(ms(2026, 1, 1), ms(2027, 1, 1)), DateRanges.preset(DatePreset.ThisYear, now, zone))
    }

    @Test fun lastMonthAcrossNewYear() {
        val jan = ms(2027, 1, 15, 9, 0)
        assertEquals(DateRange(ms(2026, 12, 1), ms(2027, 1, 1)), DateRanges.preset(DatePreset.LastMonth, jan, zone))
    }

    @Test fun midnightBelongsToTheNewDay() {
        val today = DateRanges.preset(DatePreset.Today, now, zone)
        assertTrue(today.contains(ms(2026, 12, 19, 0, 0, 0, 0)))
        assertFalse(today.contains(ms(2026, 12, 18, 23, 59, 59, 999)))
        assertTrue(today.contains(ms(2026, 12, 19, 23, 59, 59, 999)))
        assertFalse(today.contains(ms(2026, 12, 20, 0, 0, 0, 0)))
    }

    @Test fun customRangeIncludesBothEndDays() {
        val utc = { y: Int, m: Int, d: Int -> LocalDate.of(y, m, d).atStartOfDay(java.time.ZoneOffset.UTC).toInstant().toEpochMilli() }
        val r = DateRanges.custom(utc(2026, 12, 10), utc(2026, 12, 12), zone)!!
        assertEquals(ms(2026, 12, 10), r.fromMillis)
        assertEquals(ms(2026, 12, 13), r.toExclusiveMillis)
        assertNull(DateRanges.custom(utc(2026, 12, 12), utc(2026, 12, 10), zone))
    }

    @Test fun dashboardComparesWithTheSameStretchOfYesterday() {
        val p = DashboardPeriodMath.at(now, zone)
        assertEquals(ms(2026, 12, 19), p.today.fromMillis)
        assertEquals(ms(2026, 12, 18), p.yesterdaySoFar.fromMillis)
        // 10:00 today is compared with 10:00 yesterday (+1 ms), not with the whole of yesterday.
        assertEquals(ms(2026, 12, 18, 10, 0) + 1, p.yesterdaySoFar.toExclusiveMillis)
    }

    // ---- trends ----------------------------------------------------------------------------------------------------

    @Test fun dailyBucketsCoverTheWholeRangeAndZeroFill() {
        val range = DateRange(ms(2026, 12, 1), ms(2026, 12, 8))
        val points = listOf(TrendPoint(ms(2026, 12, 2, 10), 500), TrendPoint(ms(2026, 12, 2, 15), 300))
        val b = Trends.build(points, range, TrendGranularity.Day, zone)
        assertEquals(7, b.size)
        assertEquals(800L, b[1].a)
        assertEquals(0L, b[0].a)
        assertEquals(800L, b.sumOf { it.a })
    }

    @Test fun billsNearMidnightLandOnTheRightLocalDay() {
        val range = DateRange(ms(2026, 12, 18), ms(2026, 12, 20))
        val points = listOf(
            TrendPoint(ms(2026, 12, 18, 23, 59, 59, 999), 100),
            TrendPoint(ms(2026, 12, 19, 0, 0, 0, 0), 200)
        )
        val b = Trends.build(points, range, TrendGranularity.Day, zone)
        assertEquals(listOf(100L, 200L), b.map { it.a })
    }

    @Test fun weeklyBucketsStartOnMonday() {
        val range = DateRange(ms(2026, 12, 1), ms(2026, 12, 29)) // Tue Dec 1 .. Mon Dec 28
        val b = Trends.build(listOf(TrendPoint(ms(2026, 12, 9), 10)), range, TrendGranularity.Week, zone)
        assertEquals(LocalDate.of(2026, 11, 30), b.first().start)
        assertTrue(b.all { it.start.dayOfWeek == java.time.DayOfWeek.MONDAY })
        assertEquals(10L, b.sumOf { it.a })
    }

    @Test fun monthlyBucketsAndCashCreditParts() {
        val range = DateRange(ms(2026, 1, 1), ms(2027, 1, 1))
        val pts = listOf(
            TrendPoint(ms(2026, 3, 5), a = 1_000, b = 400, c = 600),
            TrendPoint(ms(2026, 3, 25), a = 500, b = 500, c = 0)
        )
        val b = Trends.build(pts, range, TrendGranularity.Month, zone)
        assertEquals(12, b.size)
        assertEquals(1_500L, b[2].a); assertEquals(900L, b[2].b); assertEquals(600L, b[2].c)
        assertEquals(b[2].a, b[2].b + b[2].c)
    }

    @Test fun emptyDataGivesZeroBucketsNotInventedBars() {
        val b = Trends.build(emptyList(), DateRange(ms(2026, 12, 1), ms(2026, 12, 4)), TrendGranularity.Day, zone)
        assertEquals(3, b.size)
        assertTrue(b.all { it.a == 0L && it.b == 0L && it.c == 0L })
    }

    @Test fun granularityFollowsTheLengthOfThePeriod() {
        val week = DateRange(ms(2026, 12, 14), ms(2026, 12, 21))
        val year = DateRange(ms(2026, 1, 1), ms(2027, 1, 1))
        assertEquals(TrendGranularity.Day, Trends.default(week, zone))
        assertEquals(TrendGranularity.Month, Trends.default(year, zone))
        assertFalse(TrendGranularity.Day in Trends.allowed(year, zone))
    }

    // ---- products: units are never mixed ----------------------------------------------------------------------------

    private fun row(id: Long, name: String, u: UnitEntity, qty: Long, net: Long, cost: Long, lines: Int = 1, costed: Int = 1) =
        ProductSalesRow(id, name, u, qty, net, cost, lines, costed)

    @Test fun kilogramsAndGramsMergeExactly() {
        val merged = ProductReport.merge(listOf(row(1, "Rice", kilo, 2_000, 4_000, 3_000), row(1, "Rice", gram, 500_000, 1_000, 700)))
        assertEquals(1, merged.size)
        val m = merged.single()
        assertEquals(gram, m.unit)
        assertEquals(2_000_000L + 500_000L, m.qtyMilli) // 2 kg + 500 g = 2,500 g (in thousandths)
        assertEquals(5_000L, m.netMinor)
        assertEquals(3_700L, m.recordedCostMinor)
    }

    @Test fun incompatibleUnitsStaySeparate() {
        val merged = ProductReport.merge(listOf(row(1, "Tea", kilo, 1_000, 100, 50), row(1, "Tea", packet, 3_000, 300, 150)))
        assertEquals(2, merged.size)
        assertEquals(setOf(kilo, packet), merged.map { it.unit }.toSet())
    }

    @Test fun weightNeverMergesWithVolume() {
        val merged = ProductReport.merge(listOf(row(1, "X", kilo, 1_000, 10, 5), row(1, "X", litre, 1_000, 10, 5)))
        assertEquals(2, merged.size)
    }

    @Test fun costIsOnlyReportedWhenEveryLineHasOne() {
        assertEquals(700L, row(1, "A", kilo, 1_000, 1_000, 700, lines = 2, costed = 2).costMinor)
        assertNull(row(1, "A", kilo, 1_000, 1_000, 700, lines = 2, costed = 1).costMinor)
        assertNull(row(1, "A", kilo, 1_000, 1_000, 700, lines = 2, costed = 1).grossProfitMinor)
        assertEquals(300L, row(1, "A", kilo, 1_000, 1_000, 700, lines = 2, costed = 2).grossProfitMinor)
    }

    @Test fun averageRatePerOneUnit() {
        // Rs. 170 sold for 2.5 kg -> Rs. 68 per kg
        assertEquals(6_800L, row(1, "Rice", kilo, 2_500, 17_000, 0).averageRateMinor)
        assertNull(row(1, "Rice", kilo, 0, 0, 0).averageRateMinor)
    }

    // ---- inventory --------------------------------------------------------------------------------------------------

    private fun product(id: Long, name: String, unit: UnitEntity, min: Long, buy: Long?) = ProductEntity(
        id = id, name = name, categoryId = null, unitId = unit.id, purchasePriceMinor = buy,
        sellingPriceMinor = 100, trackStock = true, minStockMilli = min, createdAt = 0, updatedAt = 0
    )
    private fun stock(id: Long, name: String, unit: UnitEntity, level: Long, min: Long, buy: Long?) =
        StockItem(product(id, name, unit, min, buy), unit, null, level, false)

    @Test fun inventoryCountsAlertsAndNeverGuessesValue() {
        val items = listOf(
            stock(1, "Rice", kilo, 10_000, 5_000, 10_000),    // ok, worth 10 kg * Rs.100 = Rs.1,000
            stock(2, "Sugar", kilo, 4_000, 5_000, 12_000),    // low
            stock(3, "Salt", kilo, 0, 1_000, null),           // out, no price
            stock(4, "Oil", litre, 2_000, 0, null)            // ok, no price
        )
        val r = InventoryMath.build(activeProducts = 9, items = items)
        assertEquals(9, r.activeProducts)
        assertEquals(4, r.trackedProducts)
        assertEquals(listOf("Sugar"), r.lowStock.map { it.product.name })
        assertEquals(listOf("Salt"), r.outOfStock.map { it.product.name })
        assertEquals(2, r.unpricedProducts)
        assertEquals(10_000L * 10_000 / 1000 + 4_000L * 12_000 / 1000, r.valuationMinor)
    }

    @Test fun stockTotalsNeverAddWeightToVolume() {
        val items = listOf(
            stock(1, "Rice", kilo, 10_000, 0, null),
            stock(2, "Flour", gram, 500_000, 0, null),
            stock(3, "Oil", litre, 2_000, 0, null)
        )
        val totals = InventoryMath.totals(items)
        assertEquals(2, totals.size)
        val weight = totals.first { it.unit.dimension == UnitDimension.WEIGHT }
        assertEquals(gram, weight.unit)
        assertEquals(10_000_000L + 500_000L, weight.qtyMilli)
        assertEquals(2, weight.products)
    }

    @Test fun dashboardAlertsListOutOfStockFirst() {
        val items = listOf(stock(1, "Sugar", kilo, 4_000, 5_000, null), stock(2, "Salt", kilo, 0, 1_000, null), stock(3, "Rice", kilo, 9_000, 1_000, null))
        assertEquals(listOf("Salt", "Sugar"), InventoryMath.alerts(items).map { it.product.name })
    }

    // ---- transactions -----------------------------------------------------------------------------------------------

    private fun tx(kind: TransactionKind, remaining: Long = 0, paid: Long = 0, status: String = "PAID") =
        TransactionRow(kind, 1, null, null, 0, 100, status, 1, remaining, paid)

    @Test fun transactionTypes() {
        assertEquals(TransactionDisplayType.CashSale, tx(TransactionKind.Sale).displayType)
        assertEquals(TransactionDisplayType.CreditSale, tx(TransactionKind.Sale, remaining = 50, paid = 50).displayType)
        assertEquals(TransactionDisplayType.PaymentReceived, tx(TransactionKind.Payment).displayType)
        assertEquals(TransactionDisplayType.Adjustment, tx(TransactionKind.Adjustment).displayType)
        assertTrue(tx(TransactionKind.Sale, status = "REVERSED").reversed)
    }

    @Test fun greetingByHour() {
        assertEquals(Greeting.Morning, GreetingMath.forHour(5))
        assertEquals(Greeting.Morning, GreetingMath.forHour(11))
        assertEquals(Greeting.Afternoon, GreetingMath.forHour(12))
        assertEquals(Greeting.Evening, GreetingMath.forHour(18))
        assertEquals(Greeting.Late, GreetingMath.forHour(3))
    }
}
