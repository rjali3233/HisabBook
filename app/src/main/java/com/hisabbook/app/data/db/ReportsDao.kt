package com.hisabbook.app.data.db

import android.content.ContentValues
import android.database.Cursor
import com.hisabbook.app.domain.CustomerReportRow
import com.hisabbook.app.domain.DateCorrectionMath
import com.hisabbook.app.domain.DateCorrectionPlan
import com.hisabbook.app.domain.DateRange
import com.hisabbook.app.domain.OutstandingCustomer
import com.hisabbook.app.domain.OutstandingSummary
import com.hisabbook.app.domain.PaymentsSummary
import com.hisabbook.app.domain.ProductSalesRow
import com.hisabbook.app.domain.ProfitSummary
import com.hisabbook.app.domain.ReversedSummary
import com.hisabbook.app.domain.SalesSummary
import com.hisabbook.app.domain.TransactionKind
import com.hisabbook.app.domain.TransactionRow
import com.hisabbook.app.domain.TrendPoint
import com.hisabbook.app.domain.docs.ExportPaymentRow
import com.hisabbook.app.domain.docs.ExportSaleRow
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.StateFlow

sealed interface DateCorrectionResult {
    data class Saved(val oldTime: Long, val newTime: Long) : DateCorrectionResult
    data object Unchanged : DateCorrectionResult
    data object InFuture : DateCorrectionResult
    data object NotFound : DateCorrectionResult
    /** Reversed bills/payments, opening balances and reversal entries cannot be re-dated. */
    data object NotAllowed : DateCorrectionResult
}

/**
 * Read side of the dashboard and reports plus the audited date correction. Every query is the text in
 * [ReportsSql], which tools/reports_sql_check.py runs against a real SQLite. Aggregation happens inside SQLite;
 * only the small result rows reach Kotlin. Trend queries stream one narrow row per bill and are folded into
 * buckets by [com.hisabbook.app.domain.Trends] so the shop's local days (not UTC days) decide the buckets.
 */
@Singleton
class ReportsDao @Inject constructor(private val db: HisabDatabase) {

    /** Incremented after every committed write anywhere in the app; collectors re-query on each change. */
    val changes: StateFlow<Long> get() = db.changes

    suspend fun salesSummary(range: DateRange): SalesSummary = db.read { sql ->
        sql.rawQuery(ReportsSql.bound(ReportsSql.SALES_SUMMARY, range), null).use { c ->
            c.moveToFirst()
            SalesSummary(
                billCount = c.getInt(0), totalMinor = c.getLong(1), cashMinor = c.getLong(2),
                creditMinor = c.getLong(3), discountsMinor = c.getLong(4), grossMinor = c.getLong(5)
            )
        }
    }

    suspend fun reversedSales(range: DateRange): ReversedSummary = db.read { sql ->
        sql.rawQuery(ReportsSql.bound(ReportsSql.REVERSED_SALES, range), null).use { c ->
            c.moveToFirst()
            ReversedSummary(c.getInt(0), c.getLong(1))
        }
    }

    suspend fun paymentsSummary(range: DateRange): PaymentsSummary = db.read { sql ->
        sql.rawQuery(ReportsSql.bound(ReportsSql.PAYMENTS_SUMMARY, range), null).use { c ->
            c.moveToFirst()
            PaymentsSummary(c.getInt(0), c.getLong(1))
        }
    }

    /** Payments of the range that were reversed: reported next to the total, never inside it. */
    suspend fun reversedPayments(range: DateRange): ReversedSummary = db.read { sql ->
        sql.rawQuery(ReportsSql.bound(ReportsSql.PAYMENTS_REVERSED, range), null).use { c ->
            c.moveToFirst()
            ReversedSummary(c.getInt(0), c.getLong(1))
        }
    }

    /** Export: every bill of the range (reversed ones marked), oldest first. `LIMIT -1` is SQLite for "no limit". */
    suspend fun saleRecords(range: DateRange): List<ExportSaleRow> = db.read { sql ->
        sql.rawQuery(ReportsSql.bound(ReportsSql.SALES_DETAIL, range, -1, 0), null).use { c ->
            val out = ArrayList<ExportSaleRow>(c.count)
            while (c.moveToNext()) {
                out += ExportSaleRow(
                    billNumber = c.cLong("bill_number"), timeMillis = c.cLong("event_time"),
                    customerName = c.cStrOrNull("customer_name"), totalMinor = c.cLong("total_minor"),
                    paidMinor = c.cLong("paid_minor"), remainingMinor = c.cLong("remaining_minor"),
                    discountMinor = c.cLong("discount_minor"), status = c.cStr("status"), note = c.cStrOrNull("note")
                )
            }
            out
        }
    }

    /** Export: every payment of the range (reversed ones marked), oldest first. */
    suspend fun paymentRecords(range: DateRange): List<ExportPaymentRow> = db.read { sql ->
        sql.rawQuery(ReportsSql.bound(ReportsSql.PAYMENTS_DETAIL, range, -1, 0), null).use { c ->
            val out = ArrayList<ExportPaymentRow>(c.count)
            while (c.moveToNext()) {
                out += ExportPaymentRow(
                    timeMillis = c.cLong("event_time"), customerName = c.cStr("customer_name"),
                    amountMinor = c.cLong("amount_minor"), reversed = c.cInt("reversed") == 1, note = c.cStrOrNull("note")
                )
            }
            out
        }
    }

    suspend fun salesPoints(range: DateRange): List<TrendPoint> = db.read { sql ->
        sql.rawQuery(ReportsSql.bound(ReportsSql.SALES_POINTS, range), null).use { c ->
            val out = ArrayList<TrendPoint>(c.count)
            while (c.moveToNext()) out += TrendPoint(c.getLong(0), a = c.getLong(1), b = c.getLong(2), c = c.getLong(3))
            out
        }
    }

    suspend fun paymentPoints(range: DateRange): List<TrendPoint> = db.read { sql ->
        sql.rawQuery(ReportsSql.bound(ReportsSql.PAYMENT_POINTS, range), null).use { c ->
            val out = ArrayList<TrendPoint>(c.count)
            while (c.moveToNext()) out += TrendPoint(c.getLong(0), a = c.getLong(1))
            out
        }
    }

    suspend fun outstandingSummary(): OutstandingSummary = db.read { sql ->
        val (count, total) = sql.rawQuery(ReportsSql.OUTSTANDING_TOTALS, null).use { c ->
            c.moveToFirst(); c.getInt(0) to c.getLong(1)
        }
        val zero = sql.rawQuery(ReportsSql.ZERO_BALANCE_CUSTOMERS, null).use { c -> c.moveToFirst(); c.getInt(0) }
        OutstandingSummary(count, total, zero)
    }

    suspend fun activeCustomerCount(): Int = db.read { sql ->
        sql.rawQuery(ReportsSql.ACTIVE_CUSTOMER_COUNT, null).use { c -> c.moveToFirst(); c.getInt(0) }
    }

    suspend fun topOutstanding(limit: Int, offset: Int = 0): List<OutstandingCustomer> = db.read { sql ->
        sql.rawQuery(ReportsSql.bound(ReportsSql.TOP_OUTSTANDING, DateRange.All, limit, offset), null).use { c ->
            val out = ArrayList<OutstandingCustomer>(c.count)
            while (c.moveToNext()) {
                out += OutstandingCustomer(
                    customerId = c.cLong("id"), name = c.cStr("name"), phone = c.cStrOrNull("phone"),
                    balanceMinor = c.cLong("balance"), lastUdhaarTime = c.cLongOrNull("last_udhaar")
                )
            }
            out
        }
    }

    suspend fun customerReport(range: DateRange, limit: Int, offset: Int = 0): List<CustomerReportRow> = db.read { sql ->
        sql.rawQuery(ReportsSql.bound(ReportsSql.CUSTOMER_REPORT, range, limit, offset), null).use { c ->
            val out = ArrayList<CustomerReportRow>(c.count)
            while (c.moveToNext()) {
                out += CustomerReportRow(
                    customerId = c.cLong("id"), name = c.cStr("name"), phone = c.cStrOrNull("phone"),
                    archived = c.cInt("archived") == 1, outstandingMinor = c.cLong("balance"),
                    creditSalesMinor = c.cLong("credit_sales"), paymentsMinor = c.cLong("payments"),
                    transactionCount = c.cInt("tx_count"), lastUdhaarTime = c.cLongOrNull("last_udhaar"),
                    lastPaymentTime = c.cLongOrNull("last_payment")
                )
            }
            out
        }
    }

    /** One row per product and unit; [com.hisabbook.app.domain.ProductReport.merge] combines compatible units. */
    suspend fun productSales(range: DateRange): List<ProductSalesRow> = db.read { sql ->
        sql.rawQuery(ReportsSql.bound(ReportsSql.PRODUCT_SALES, range), null).use { c ->
            val out = ArrayList<ProductSalesRow>(c.count)
            while (c.moveToNext()) {
                out += ProductSalesRow(
                    productId = c.cLong("product_id"), name = c.cStr("product_name"), unit = c.toUnit("u_"),
                    qtyMilli = c.cLong("qty_milli"), netMinor = c.cLong("net_minor"),
                    recordedCostMinor = c.cLong("cost_minor"), lines = c.cInt("lines"),
                    costedLines = c.cInt("costed_lines"), lastSoldTime = c.cLong("last_sold")
                )
            }
            out
        }
    }

    suspend fun profit(range: DateRange, netRevenueMinor: Long): ProfitSummary = db.read { sql ->
        sql.rawQuery(ReportsSql.bound(ReportsSql.COST_COVERAGE, range), null).use { c ->
            c.moveToFirst()
            ProfitSummary(netRevenueMinor, recordedCostMinor = c.getLong(2), lineCount = c.getInt(0), costedLines = c.getInt(1))
        }
    }

    suspend fun activeProductCount(): Int = db.read { sql ->
        sql.rawQuery(ReportsSql.ACTIVE_PRODUCT_COUNT, null).use { c -> c.moveToFirst(); c.getInt(0) }
    }

    suspend fun transactions(limit: Int, offset: Int = 0): List<TransactionRow> = db.read { sql ->
        sql.rawQuery(ReportsSql.bound(ReportsSql.TRANSACTIONS, DateRange.All, limit, offset), null).use { c ->
            val out = ArrayList<TransactionRow>(c.count)
            while (c.moveToNext()) out += c.toTransaction()
            out
        }
    }

    suspend fun transactionCount(): Int = db.read { sql ->
        sql.rawQuery(ReportsSql.TRANSACTION_COUNT, null).use { c -> c.moveToFirst(); c.getInt(0) }
    }

    /** Latest credit-sale date and latest payment date of one customer (either can be null). */
    suspend fun customerLastDates(customerId: Long): Pair<Long?, Long?> = db.read { sql ->
        sql.rawQuery(ReportsSql.CUSTOMER_LAST_DATES, arrayOf(customerId.toString())).use { c ->
            c.moveToFirst()
            (if (c.isNull(0)) null else c.getLong(0)) to (if (c.isNull(1)) null else c.getLong(1))
        }
    }

    suspend fun saleEffectiveTime(saleId: Long): Long? = db.read { sql ->
        sql.rawQuery(ReportsSql.SALE_FOR_CORRECTION, arrayOf(saleId.toString())).use { c ->
            if (c.moveToFirst()) c.getLong(1) else null
        }
    }

    suspend fun ledgerEffectiveTime(entryId: Long): Long? = db.read { sql ->
        sql.rawQuery(ReportsSql.LEDGER_FOR_CORRECTION, arrayOf(entryId.toString())).use { c ->
            if (c.moveToFirst()) c.getLong(1) else null
        }
    }

    // ---- Date correction: only ever INSERTS an audit row; the bill, ledger row and amounts are not touched ----

    suspend fun correctSaleDate(
        saleId: Long, newDate: LocalDate, reason: String?, now: Long, zone: ZoneId
    ): DateCorrectionResult = db.transaction { sql ->
        val (status, effective) = sql.rawQuery(ReportsSql.SALE_FOR_CORRECTION, arrayOf(saleId.toString())).use { c ->
            if (!c.moveToFirst()) return@transaction DateCorrectionResult.NotFound
            c.getString(0) to c.getLong(1)
        }
        if (status == "REVERSED") return@transaction DateCorrectionResult.NotAllowed
        record(sql, "SALE", saleId, effective, newDate, reason, now, zone)
    }

    /** Payments and manual adjustments can be re-dated here. A credit sale is re-dated through its bill. */
    suspend fun correctLedgerDate(
        entryId: Long, newDate: LocalDate, reason: String?, now: Long, zone: ZoneId
    ): DateCorrectionResult = db.transaction { sql ->
        val (effective, allowed) = sql.rawQuery(ReportsSql.LEDGER_FOR_CORRECTION, arrayOf(entryId.toString())).use { c ->
            if (!c.moveToFirst()) return@transaction DateCorrectionResult.NotFound
            val type = c.getString(0)
            val reversed = c.getInt(2) == 1
            c.getLong(1) to ((type == LedgerType.PAYMENT.name || type == LedgerType.ADJUSTMENT.name ||
                type == LedgerType.PREVIOUS.name) && !reversed)
        }
        if (!allowed) return@transaction DateCorrectionResult.NotAllowed
        record(sql, "LEDGER", entryId, effective, newDate, reason, now, zone)
    }

    private fun record(
        sql: android.database.sqlite.SQLiteDatabase, type: String, targetId: Long, effective: Long,
        newDate: LocalDate, reason: String?, now: Long, zone: ZoneId
    ): DateCorrectionResult = when (val plan = DateCorrectionMath.plan(effective, newDate, now, zone)) {
        DateCorrectionPlan.Unchanged -> DateCorrectionResult.Unchanged
        DateCorrectionPlan.InFuture -> DateCorrectionResult.InFuture
        is DateCorrectionPlan.Ok -> {
            val v = ContentValues().apply {
                put("target_type", type)
                put("target_id", targetId)
                put("old_time", effective)
                put("new_time", plan.newTime)
                if (reason.isNullOrBlank()) putNull("reason") else put("reason", reason.trim())
                put("corrected_at", now)
            }
            sql.insertOrThrow("date_corrections", null, v)
            DateCorrectionResult.Saved(effective, plan.newTime)
        }
    }

    private fun Cursor.toTransaction() = TransactionRow(
        kind = when (cStr("kind")) {
            "SALE" -> TransactionKind.Sale
            "PAYMENT" -> TransactionKind.Payment
            "PREVIOUS" -> TransactionKind.PreviousUdhaar
            else -> TransactionKind.Adjustment
        },
        refId = cLong("ref_id"),
        customerId = cLongOrNull("customer_id"),
        customerName = cStrOrNull("customer_name"),
        time = cLong("event_time"),
        amountMinor = cLong("amount_minor"),
        status = cStr("status"),
        billNumber = cLongOrNull("bill_number"),
        remainingMinor = cLong("remaining_minor"),
        paidMinor = cLong("paid_minor")
    )
}
