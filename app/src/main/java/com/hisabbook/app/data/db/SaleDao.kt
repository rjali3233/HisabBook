package com.hisabbook.app.data.db

import android.content.ContentValues
import com.hisabbook.app.domain.BillCalculator
import com.hisabbook.app.domain.BillIssue
import com.hisabbook.app.domain.BillIssueCode
import com.hisabbook.app.domain.BillLine
import com.hisabbook.app.domain.BillTotals
import com.hisabbook.app.domain.EntryTiming
import com.hisabbook.app.domain.UnitMath
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Everything the billing screen hands over. Totals are NOT part of it: [SaleDao.save] recomputes them with
 * [BillCalculator] so a bug or stale value in the UI can never be stored.
 *
 * @property requestId random id created when the bill is started; saving the same id twice stores one bill
 */
data class SaleDraft(
    val requestId: String,
    val customerId: Long?,
    val saleTime: Long,
    val lines: List<BillLine>,
    val billDiscountMinor: Long,
    val paidMinor: Long,
    val currencyCode: String,
    val note: String? = null,
    /**
     * Business date details of the bill. Null = an ordinary bill made now ([saleTime] is then the business moment).
     * When given, [EntryTiming.effectiveMillis] is the sale time (it may be in the past), [EntryTiming.enteredAt] is
     * the real moment the bill is typed in, and [saleTime] is ignored.
     */
    val timing: EntryTiming? = null
)

sealed interface SaveSaleResult {
    data class Saved(val saleId: Long, val billNumber: Long, val totals: BillTotals) : SaveSaleResult
    /** The same request was already stored (double tap, retry after a crash). Nothing was written again. */
    data class AlreadySaved(val saleId: Long, val billNumber: Long) : SaveSaleResult
    data class Invalid(val issues: List<BillIssue>) : SaveSaleResult
}

@Singleton
class SaleDao @Inject constructor(private val db: HisabDatabase) {

    /**
     * Stores a bill in ONE transaction: the sale, its item snapshots, the customer's ledger entry for the credit
     * part, and the stock movements of tracked products. If any statement fails nothing is kept.
     */
    suspend fun save(draft: SaleDraft, now: Long = System.currentTimeMillis()): SaveSaleResult {
        val totals = BillCalculator.compute(
            draft.lines, draft.billDiscountMinor, draft.paidMinor, hasCustomer = draft.customerId != null
        )
        if (!totals.isValid) return SaveSaleResult.Invalid(totals.issues)

        val moment = draft.timing ?: EntryTiming.live(draft.saleTime)
        val saleTime = moment.effectiveMillis
        if (saleTime <= 0L || saleTime > maxOf(now, moment.enteredAt)) {
            return SaveSaleResult.Invalid(listOf(BillIssue(BillIssueCode.InvalidDate)))
        }
        return db.transaction { sql ->
            sql.rawQuery(
                "SELECT id, bill_number FROM sales WHERE request_id = ?", arrayOf(draft.requestId)
            ).use { c ->
                if (c.moveToFirst()) return@transaction SaveSaleResult.AlreadySaved(c.getLong(0), c.getLong(1))
            }

            if (draft.customerId != null) {
                val usable = sql.rawQuery(
                    "SELECT 1 FROM customers WHERE id = ? AND archived = 0", arrayOf(draft.customerId.toString())
                ).use { it.moveToFirst() }
                if (!usable) {
                    return@transaction SaveSaleResult.Invalid(listOf(BillIssue(BillIssueCode.CustomerUnavailable)))
                }
            }

            // Stock guard (Stage 8): unless the owner allows selling below zero, a bill may not take any tracked
            // product under zero. Lines of the same product are added up first, and the level is read inside this
            // transaction so a stale screen cannot get past it.
            if (!StockQueries.allowNegative(sql)) {
                val tracked = draft.lines.filter { it.trackStock }
                for ((productId, lines) in tracked.groupBy { it.productId }) {
                    val unit = lines.first().unit
                    var need = 0L
                    for (line in lines) {
                        need += UnitMath.convertMilli(line.qtyMilli, line.qtyUnit, unit)
                            ?: throw IllegalStateException("Units of line ${line.key} are not convertible")
                    }
                    if (StockQueries.level(sql, productId, unit).milli - need < 0) {
                        return@transaction SaveSaleResult.Invalid(
                            listOf(BillIssue(BillIssueCode.InsufficientStock, lines.first().key))
                        )
                    }
                }
            }

            val billNumber = sql.rawQuery("SELECT COALESCE(MAX(bill_number), 0) + 1 FROM sales", null)
                .use { it.moveToFirst(); it.getLong(0) }

            val saleValues = ContentValues().apply {
                put("request_id", draft.requestId)
                put("bill_number", billNumber)
                if (draft.customerId == null) putNull("customer_id") else put("customer_id", draft.customerId)
                put("currency_code", draft.currencyCode)
                put("sale_time", saleTime)
                put("is_historical", if (moment.historical) 1 else 0)
                put("time_known", if (moment.timeKnown) 1 else 0)
                put("tz_id", moment.tzId)
                put("business_date", moment.businessDate)
                put("subtotal_minor", totals.subtotalMinor)
                put("item_discount_minor", totals.itemDiscountsMinor)
                put("bill_discount_minor", totals.billDiscountMinor)
                put("total_minor", totals.grandTotalMinor)
                put("paid_minor", totals.paidMinor)
                put("remaining_minor", totals.remainingMinor)
                put("status", totals.status.name)
                put("note", draft.note)
                put("created_at", now)
            }
            val saleId = sql.insertOrThrow("sales", null, saleValues)

            draft.lines.forEachIndexed { index, line ->
                val t = totals.lines[index]
                val v = ContentValues().apply {
                    put("sale_id", saleId)
                    put("line_no", index + 1)
                    put("product_id", line.productId)
                    put("product_name", line.productName)
                    put("rate_minor", line.rateMinor)
                    put("catalog_rate_minor", line.catalogRateMinor)
                    put("rate_unit_id", line.unit.id)
                    put("rate_unit_code", line.unit.code)
                    put("rate_unit_name", line.unit.name)
                    put("rate_unit_symbol", line.unit.symbol)
                    put("qty_milli", line.qtyMilli)
                    put("qty_unit_id", line.qtyUnit.id)
                    put("qty_unit_code", line.qtyUnit.code)
                    put("qty_unit_name", line.qtyUnit.name)
                    put("qty_unit_symbol", line.qtyUnit.symbol)
                    put("gross_minor", t.grossMinor)
                    put("discount_minor", t.discountMinor)
                    put("net_minor", t.netMinor)
                    if (line.purchasePriceMinor == null) putNull("purchase_price_minor")
                    else put("purchase_price_minor", line.purchasePriceMinor)
                    if (t.costMinor == null) putNull("cost_minor") else put("cost_minor", t.costMinor)
                }
                sql.insertOrThrow("sale_items", null, v)

                if (line.trackStock) {
                    // Stock is kept in the product's own unit, so a 250 g sale of a kg-tracked product is 0.25 kg.
                    val inProductUnit = UnitMath.convertMilli(line.qtyMilli, line.qtyUnit, line.unit)
                        ?: throw IllegalStateException("Units of line ${line.key} are not convertible")
                    val m = ContentValues().apply {
                        put("product_id", line.productId)
                        put("type", "SALE")
                        put("quantity_milli", -inProductUnit)
                        put("unit_id", line.unit.id)
                        put("movement_time", saleTime)
                        put("sale_id", saleId)
                        put("created_at", now)
                    }
                    sql.insertOrThrow("stock_movements", null, m)
                }
            }

            if (draft.customerId != null && totals.remainingMinor > 0) {
                val ledger = ContentValues().apply {
                    put("customer_id", draft.customerId)
                    put("type", LedgerType.SALE.name)
                    put("amount_minor", totals.remainingMinor)
                    put("entry_time", saleTime)
                    put("created_at", now)
                    put("is_historical", if (moment.historical) 1 else 0)
                    put("time_known", if (moment.timeKnown) 1 else 0)
                    put("tz_id", moment.tzId)
                    put("business_date", moment.businessDate)
                    put("sale_id", saleId)
                }
                sql.insertOrThrow("customer_ledger", null, ledger)
            }

            SaveSaleResult.Saved(saleId, billNumber, totals)
        }
    }
}
