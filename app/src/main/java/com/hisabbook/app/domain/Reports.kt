package com.hisabbook.app.domain

import com.hisabbook.app.data.db.StockItem
import com.hisabbook.app.data.db.UnitEntity
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.temporal.TemporalAdjusters

/*
 * Stage 10: report models and rules. No Android and no UI, so it is unit tested on the JVM and Stage 11 (PDF/CSV
 * export) can reuse the same models. All money is Long minor units; nothing here uses Float or Double.
 *
 * Accounting vocabulary (kept strictly apart):
 *  - Sales            bills that are not reversed, after discounts (sales.total_minor)
 *  - Cash sales       the part of a bill paid at the counter (sales.paid_minor)
 *  - Credit sales     the part left unpaid on a bill of a named customer (sales.remaining_minor)
 *  - Payments         money received later from a customer; NEVER sales
 *  - Outstanding      what customers owe, from the ledger
 *  - Gross profit     net sales revenue - cost of goods sold, only when every sold line has a recorded cost
 */

object ReportMath {

    fun divideHalfUp(numerator: Long, denominator: Long): Long =
        if (denominator == 0L) 0L
        else BigDecimal.valueOf(numerator).divide(BigDecimal.valueOf(denominator), 0, RoundingMode.HALF_UP).toLong()

    /**
     * Whole-percent change from [previous] to [current]. Null when a comparison is not meaningful, which is
     * whenever there was nothing in the previous period to compare with.
     */
    fun percentChange(current: Long, previous: Long): Int? {
        if (previous <= 0L || current < 0L) return null
        val change = BigDecimal.valueOf(current - previous).multiply(BigDecimal(100))
            .divide(BigDecimal.valueOf(previous), 0, RoundingMode.HALF_UP)
        return change.toInt()
    }
}

// ---------------------------------------------------------------------------------------------------------------
// Summaries
// ---------------------------------------------------------------------------------------------------------------

data class SalesSummary(
    val billCount: Int,
    /** Net sales after all discounts. */
    val totalMinor: Long,
    /** Paid at the counter. */
    val cashMinor: Long,
    /** Left on the customer's account. */
    val creditMinor: Long,
    val discountsMinor: Long,
    /** Before discounts. */
    val grossMinor: Long
) {
    val averageBillMinor: Long get() = ReportMath.divideHalfUp(totalMinor, billCount.toLong())

    companion object {
        val Empty = SalesSummary(0, 0, 0, 0, 0, 0)
    }
}

data class PaymentsSummary(val count: Int, val totalMinor: Long) {
    companion object {
        val Empty = PaymentsSummary(0, 0)
    }
}

data class ReversedSummary(val count: Int, val totalMinor: Long)

data class OutstandingSummary(
    val customersWithBalance: Int,
    val totalMinor: Long,
    val zeroBalanceCustomers: Int
) {
    companion object {
        val Empty = OutstandingSummary(0, 0, 0)
    }
}

data class OutstandingCustomer(
    val customerId: Long,
    val name: String,
    val phone: String?,
    val balanceMinor: Long,
    /** Latest credit sale date, null when the customer has no udhaar (an opening balance is not a sale). */
    val lastUdhaarTime: Long?
)

data class CustomerReportRow(
    val customerId: Long,
    val name: String,
    val phone: String?,
    val archived: Boolean,
    val outstandingMinor: Long,
    /** Within the selected range. */
    val creditSalesMinor: Long,
    val paymentsMinor: Long,
    val transactionCount: Int,
    /** All time. */
    val lastUdhaarTime: Long?,
    val lastPaymentTime: Long?
)

enum class ProfitStatus { NoSales, Complete, IncompleteCost }

/**
 * Gross profit = net sales revenue - cost of goods sold. It is only a number when every sold line carries a
 * recorded purchase cost; otherwise it is reported as incomplete rather than guessed. Net profit is never
 * calculated: expenses and other business costs are not recorded in the app.
 */
data class ProfitSummary(
    val netRevenueMinor: Long,
    val recordedCostMinor: Long,
    val lineCount: Int,
    val costedLines: Int
) {
    val status: ProfitStatus
        get() = when {
            lineCount == 0 -> ProfitStatus.NoSales
            costedLines >= lineCount -> ProfitStatus.Complete
            else -> ProfitStatus.IncompleteCost
        }

    val grossProfitMinor: Long?
        get() = when (status) {
            ProfitStatus.NoSales -> 0L
            ProfitStatus.Complete -> Math.subtractExact(netRevenueMinor, recordedCostMinor)
            ProfitStatus.IncompleteCost -> null
        }

    val linesWithoutCost: Int get() = lineCount - costedLines
}

// ---------------------------------------------------------------------------------------------------------------
// Products
// ---------------------------------------------------------------------------------------------------------------

data class ProductSalesRow(
    val productId: Long,
    val name: String,
    val unit: UnitEntity,
    val qtyMilli: Long,
    /** After item discounts; whole-bill discounts are not allocated to products. */
    val netMinor: Long,
    /** Sum of the costs that ARE recorded. Only a real cost when [costComplete]. */
    val recordedCostMinor: Long,
    val lines: Int,
    val costedLines: Int,
    /** Effective time of the newest sale in this row; decides which sale-time name wins when rows merge. */
    val lastSoldTime: Long = 0L
) {
    val costComplete: Boolean get() = lines > 0 && costedLines == lines
    val costMinor: Long? get() = if (costComplete) recordedCostMinor else null
    val grossProfitMinor: Long? get() = costMinor?.let { Math.subtractExact(netMinor, it) }

    /** Average selling rate per ONE unit, null when the quantity is zero. */
    val averageRateMinor: Long?
        get() = if (qtyMilli <= 0) null
        else BigDecimal.valueOf(netMinor).multiply(BigDecimal(1000))
            .divide(BigDecimal.valueOf(qtyMilli), 0, RoundingMode.HALF_UP).toLong()
}

object ProductReport {

    /**
     * Merges rows of the same product whose units are compatible (kg + g) into the smallest of those units so the
     * conversion is exact. Rows in incompatible units (kg and a packet) stay separate: they are never added.
     */
    fun merge(rows: List<ProductSalesRow>): List<ProductSalesRow> {
        val out = ArrayList<ProductSalesRow>()
        for ((_, group) in rows.groupBy { it.productId }) {
            val pending = group.toMutableList()
            while (pending.isNotEmpty()) {
                val first = pending.removeAt(0)
                val family = mutableListOf(first)
                val it = pending.iterator()
                while (it.hasNext()) {
                    val candidate = it.next()
                    if (UnitMath.compatible(first.unit, candidate.unit)) {
                        family += candidate
                        it.remove()
                    }
                }
                out += mergeFamily(family)
            }
        }
        return out.sortedWith(compareByDescending<ProductSalesRow> { it.netMinor }.thenBy { it.name.lowercase() })
    }

    private fun mergeFamily(family: List<ProductSalesRow>): List<ProductSalesRow> {
        if (family.size == 1) return family
        val target = family.minByOrNull { it.unit.toBase }!!.unit
        var qty = 0L
        for (row in family) {
            val converted = UnitMath.convertMilli(row.qtyMilli, row.unit, target) ?: return family
            qty = Math.addExact(qty, converted)
        }
        return listOf(
            ProductSalesRow(
                productId = family[0].productId,
                // The newest sale-time snapshot name wins; the live catalog name is never used for history.
                name = family.maxByOrNull { it.lastSoldTime }!!.name,
                unit = target,
                qtyMilli = qty,
                netMinor = family.fold(0L) { a, r -> Math.addExact(a, r.netMinor) },
                recordedCostMinor = family.fold(0L) { a, r -> Math.addExact(a, r.recordedCostMinor) },
                lines = family.sumOf { it.lines },
                costedLines = family.sumOf { it.costedLines },
                lastSoldTime = family.maxOf { it.lastSoldTime }
            )
        )
    }

    /**
     * Display normalisation. [merge] adds compatible units in the SMALLEST unit (exact), which would show 1500 Gram.
     * For display the quantity is moved to the largest compatible unit in which it is still at least 1 and loses
     * nothing: 1500 Gram -> 1.5 Kilogram, 4 Kilogram stays 4 Kilogram, 800 Gram stays 800 Gram. The average rate
     * ([ProductSalesRow.averageRateMinor]) is per one unit of the shown unit: Rs. 300 / 1.5 Kilogram = Rs. 200 per
     * Kilogram. Units that do not convert (packet, box, custom without a factor) are never touched.
     */
    fun normalizeForDisplay(rows: List<ProductSalesRow>, allUnits: List<UnitEntity>): List<ProductSalesRow> =
        rows.map { row ->
            val candidates = UnitMath.compatibleUnits(row.unit, allUnits).filter { it.id != row.unit.id }
                .sortedByDescending { it.toBase }
            val better = candidates.firstOrNull { target ->
                target.toBase > row.unit.toBase &&
                    UnitMath.isExactConversion(row.qtyMilli, row.unit, target) &&
                    (UnitMath.convertMilli(row.qtyMilli, row.unit, target) ?: 0L) >= 1000L
            }
            if (better == null) row
            else row.copy(qtyMilli = UnitMath.convertMilli(row.qtyMilli, row.unit, better)!!, unit = better)
        }
}

// ---------------------------------------------------------------------------------------------------------------
// Inventory
// ---------------------------------------------------------------------------------------------------------------

/** A stock total for one family of compatible units, expressed in the smallest unit that family uses. */
data class StockTotal(val unit: UnitEntity, val qtyMilli: Long, val products: Int)

data class InventoryReport(
    val activeProducts: Int,
    /** Active products with stock tracking switched ON. Only these can be low, out of stock or valued. */
    val trackedProducts: Int,
    val lowStock: List<StockItem>,
    val outOfStock: List<StockItem>,
    val valuationMinor: Long,
    /** Tracked products that have no purchase price, so they are not in the valuation. */
    val unpricedProducts: Int,
    val stockTotals: List<StockTotal>
) {
    /** Active products WITHOUT stock tracking: not "zero stock", simply not counted. */
    val untrackedProducts: Int get() = (activeProducts - trackedProducts).coerceAtLeast(0)

    /** Tracked products whose purchase price is known, i.e. the ones in the valuation. */
    val pricedProducts: Int get() = (trackedProducts - unpricedProducts).coerceAtLeast(0)

    /** A stock value exists only when at least one tracked product has a purchase price; otherwise it is "not available", not Rs. 0. */
    val valuationAvailable: Boolean get() = pricedProducts > 0

    companion object {
        val Empty = InventoryReport(0, 0, emptyList(), emptyList(), 0, 0, emptyList())
    }
}

object InventoryMath {

    /** [items] are the active stock-tracked products (as listed by the inventory screen). */
    fun build(activeProducts: Int, items: List<StockItem>): InventoryReport {
        val valuation = StockMath.valuation(items.map { it.levelMilli to it.product.purchasePriceMinor })
        return InventoryReport(
            activeProducts = activeProducts,
            trackedProducts = items.size,
            lowStock = items.filter { it.status == StockStatus.Low }.sortedBy { it.product.name.lowercase() },
            outOfStock = items.filter { it.status == StockStatus.Out }.sortedBy { it.product.name.lowercase() },
            valuationMinor = valuation.totalMinor,
            unpricedProducts = valuation.unpricedProducts,
            stockTotals = totals(items)
        )
    }

    /** Alerts for the dashboard: out of stock first, then low, then by name. */
    fun alerts(items: List<StockItem>): List<StockItem> =
        items.filter { it.status != StockStatus.Ok }
            .sortedWith(compareBy<StockItem> { it.status != StockStatus.Out }.thenBy { it.product.name.lowercase() })

    /** Positive stock only, grouped by compatible unit; weight never adds to volume or to packets. */
    fun totals(items: List<StockItem>): List<StockTotal> {
        val out = ArrayList<StockTotal>()
        val pending = items.filter { it.levelMilli > 0 }.toMutableList()
        while (pending.isNotEmpty()) {
            val first = pending.removeAt(0)
            val family = mutableListOf(first)
            val it = pending.iterator()
            while (it.hasNext()) {
                val c = it.next()
                if (UnitMath.compatible(first.unit, c.unit)) {
                    family += c
                    it.remove()
                }
            }
            val target = family.minByOrNull { it.unit.toBase }!!.unit
            var sum = 0L
            var exact = true
            for (item in family) {
                val converted = UnitMath.convertMilli(item.levelMilli, item.unit, target)
                if (converted == null) exact = false else sum = Math.addExact(sum, converted)
            }
            if (exact) out += StockTotal(target, sum, family.size)
            else family.forEach { out += StockTotal(it.unit, it.levelMilli, 1) }
        }
        return out.sortedBy { it.unit.name.lowercase() }
    }
}

// ---------------------------------------------------------------------------------------------------------------
// Transactions
// ---------------------------------------------------------------------------------------------------------------

enum class TransactionKind { Sale, Payment, Adjustment, PreviousUdhaar }

enum class TransactionDisplayType { CashSale, CreditSale, PaymentReceived, Adjustment, PreviousUdhaar }

data class TransactionRow(
    val kind: TransactionKind,
    /** Bill id for a sale, ledger entry id otherwise. */
    val refId: Long,
    val customerId: Long?,
    val customerName: String?,
    val time: Long,
    /** Sale: bill total. Payment: amount received (positive). Adjustment: signed. */
    val amountMinor: Long,
    val status: String,
    val billNumber: Long?,
    val remainingMinor: Long,
    val paidMinor: Long
) {
    val reversed: Boolean get() = status == "REVERSED"

    val displayType: TransactionDisplayType
        get() = when (kind) {
            TransactionKind.Payment -> TransactionDisplayType.PaymentReceived
            TransactionKind.Adjustment -> TransactionDisplayType.Adjustment
            TransactionKind.PreviousUdhaar -> TransactionDisplayType.PreviousUdhaar
            TransactionKind.Sale ->
                if (remainingMinor > 0) TransactionDisplayType.CreditSale else TransactionDisplayType.CashSale
        }
}

// ---------------------------------------------------------------------------------------------------------------
// Trends
// ---------------------------------------------------------------------------------------------------------------

enum class TrendGranularity { Day, Week, Month }

data class TrendPoint(val timeMillis: Long, val a: Long, val b: Long = 0, val c: Long = 0)

/** [a] is the main figure (sales total, payments); [b] and [c] are the cash and credit parts for sales. */
data class TrendBucket(val start: LocalDate, val a: Long, val b: Long, val c: Long)

object Trends {
    private const val MAX_DAY_BARS = 62

    fun dayCount(range: DateRange, zone: ZoneId): Int? {
        val (first, last) = DateRanges.days(range, zone) ?: return null
        return (last.toEpochDay() - first.toEpochDay() + 1).toInt()
    }

    /** Daily bars only while they stay readable; weekly from a week; monthly from about a month. */
    fun allowed(range: DateRange, zone: ZoneId): List<TrendGranularity> {
        val days = dayCount(range, zone) ?: return listOf(TrendGranularity.Month)
        val list = ArrayList<TrendGranularity>()
        if (days <= MAX_DAY_BARS) list += TrendGranularity.Day
        if (days >= 7) list += TrendGranularity.Week
        if (days >= 28) list += TrendGranularity.Month
        if (list.isEmpty()) list += TrendGranularity.Day
        return list
    }

    fun default(range: DateRange, zone: ZoneId): TrendGranularity {
        val days = dayCount(range, zone) ?: return TrendGranularity.Month
        return when {
            days <= 31 -> TrendGranularity.Day
            days <= 120 -> TrendGranularity.Week
            else -> TrendGranularity.Month
        }
    }

    fun bucketStart(date: LocalDate, g: TrendGranularity): LocalDate = when (g) {
        TrendGranularity.Day -> date
        TrendGranularity.Week -> date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        TrendGranularity.Month -> date.withDayOfMonth(1)
    }

    private fun next(start: LocalDate, g: TrendGranularity): LocalDate = when (g) {
        TrendGranularity.Day -> start.plusDays(1)
        TrendGranularity.Week -> start.plusWeeks(1)
        TrendGranularity.Month -> start.plusMonths(1)
    }

    /**
     * Folds [points] into buckets covering the whole [range], empty buckets included (value 0, which is real: no
     * sales that day). Days are the shop's local calendar days in [zone], so a bill at 00:00:00.000 lands in
     * the new day and one at 23:59:59.999 in the old one.
     */
    fun build(points: List<TrendPoint>, range: DateRange, g: TrendGranularity, zone: ZoneId): List<TrendBucket> {
        val bounds = DateRanges.days(range, zone) ?: run {
            if (points.isEmpty()) return emptyList()
            val min = points.minOf { it.timeMillis }
            val max = points.maxOf { it.timeMillis }
            Instant.ofEpochMilli(min).atZone(zone).toLocalDate() to Instant.ofEpochMilli(max).atZone(zone).toLocalDate()
        }
        val sums = LinkedHashMap<LocalDate, LongArray>()
        var cursor = bucketStart(bounds.first, g)
        while (!cursor.isAfter(bounds.second)) {
            sums[cursor] = LongArray(3)
            cursor = next(cursor, g)
        }
        for (p in points) {
            val day = Instant.ofEpochMilli(p.timeMillis).atZone(zone).toLocalDate()
            val slot = sums[bucketStart(day, g)] ?: continue
            slot[0] = Math.addExact(slot[0], p.a)
            slot[1] = Math.addExact(slot[1], p.b)
            slot[2] = Math.addExact(slot[2], p.c)
        }
        return sums.map { (start, v) -> TrendBucket(start, v[0], v[1], v[2]) }
    }
}

// ---------------------------------------------------------------------------------------------------------------
// Dashboard helpers
// ---------------------------------------------------------------------------------------------------------------

enum class Greeting { Morning, Afternoon, Evening, Late }

object GreetingMath {
    fun forHour(hour: Int): Greeting = when (hour) {
        in 5..11 -> Greeting.Morning
        in 12..16 -> Greeting.Afternoon
        in 17..23 -> Greeting.Evening
        else -> Greeting.Late
    }

    fun at(nowMillis: Long, zone: ZoneId): Greeting =
        forHour(Instant.ofEpochMilli(nowMillis).atZone(zone).hour)
}

/** Today so far, and the same stretch of yesterday, so the comparison is like for like. */
data class DashboardPeriods(val today: DateRange, val yesterdaySoFar: DateRange)

object DashboardPeriodMath {
    fun at(nowMillis: Long, zone: ZoneId): DashboardPeriods {
        val now = Instant.ofEpochMilli(nowMillis).atZone(zone)
        val todayStart = now.toLocalDate()
        val start = DateRanges.startOf(todayStart, zone)
        val end = DateRanges.startOf(todayStart.plusDays(1), zone)
        val yStart = DateRanges.startOf(todayStart.minusDays(1), zone)
        // Same clock time yesterday (+1 ms so a bill saved in the current millisecond still counts).
        val yEnd = minOf(now.minusDays(1).toInstant().toEpochMilli() + 1, start)
        return DashboardPeriods(today = DateRange(start, end), yesterdaySoFar = DateRange(yStart, yEnd))
    }
}

// ---------------------------------------------------------------------------------------------------------------
// Date correction
// ---------------------------------------------------------------------------------------------------------------

sealed interface DateCorrectionPlan {
    /** [newTime] keeps the original time of day on the chosen date. */
    data class Ok(val newTime: Long) : DateCorrectionPlan
    data object Unchanged : DateCorrectionPlan
    data object InFuture : DateCorrectionPlan
}

object DateCorrectionMath {

    /**
     * Moves a transaction to [newDate] while keeping its time of day, so the order within a day stays natural.
     * A record without a usable time (<= 0) is placed at 12:00. A date after today is refused; today is capped at
     * [nowMillis] so a correction can never make a record appear to happen in the future.
     */
    fun plan(oldEffectiveMillis: Long, newDate: LocalDate, nowMillis: Long, zone: ZoneId): DateCorrectionPlan {
        val today = Instant.ofEpochMilli(nowMillis).atZone(zone).toLocalDate()
        if (newDate.isAfter(today)) return DateCorrectionPlan.InFuture
        val timeOfDay = if (oldEffectiveMillis > 0) {
            Instant.ofEpochMilli(oldEffectiveMillis).atZone(zone).toLocalTime()
        } else {
            java.time.LocalTime.NOON
        }
        var moved = ZonedDateTime.of(newDate, timeOfDay, zone).toInstant().toEpochMilli()
        if (moved > nowMillis) moved = nowMillis
        return if (moved == oldEffectiveMillis) DateCorrectionPlan.Unchanged else DateCorrectionPlan.Ok(moved)
    }
}

/** True when a stored time is a real date. Records older than the date columns would show "Date unavailable". */
fun isKnownTime(millis: Long?): Boolean = millis != null && millis > 0L
