package com.hisabbook.app.data.db

import android.database.Cursor
import com.hisabbook.app.domain.SaleStatus
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.mapLatest

data class SaleSummary(
    val id: Long,
    val billNumber: Long,
    val customerId: Long?,
    val customerName: String?,
    /** Effective business date: the latest correction, else the original sale time. */
    val saleTime: Long,
    /** The sale time exactly as first saved (never changes). */
    val originalTime: Long,
    /** When the bill record was created (never changes). */
    val createdAt: Long,
    val totalMinor: Long,
    val paidMinor: Long,
    val remainingMinor: Long,
    val status: SaleStatus,
    val currencyCode: String
)

/** One bill line exactly as it was sold (the snapshot), never joined to the live product. */
data class SaleItemRow(
    val lineNo: Int,
    val productName: String,
    val rateMinor: Long,
    val catalogRateMinor: Long,
    val rateUnitCode: String?,
    val rateUnitName: String,
    val rateUnitSymbol: String,
    val qtyMilli: Long,
    val qtyUnitCode: String?,
    val qtyUnitName: String,
    val qtyUnitSymbol: String,
    val grossMinor: Long,
    val discountMinor: Long,
    val netMinor: Long
) {
    val priceOverridden: Boolean get() = rateMinor != catalogRateMinor
}

data class SaleDetail(
    val summary: SaleSummary,
    val subtotalMinor: Long,
    val itemDiscountMinor: Long,
    val billDiscountMinor: Long,
    val note: String?,
    val items: List<SaleItemRow>
)

/** Read-only access to saved bills (Stage 7: bill detail and a customer's bill list). Writes stay in [SaleDao]. */
@Singleton
class BillDao @Inject constructor(private val db: HisabDatabase) {

    @OptIn(ExperimentalCoroutinesApi::class)
    fun observeDetail(saleId: Long): Flow<SaleDetail?> = db.changes.mapLatest { getDetail(saleId) }

    @OptIn(ExperimentalCoroutinesApi::class)
    fun observeForCustomer(customerId: Long): Flow<List<SaleSummary>> =
        db.changes.mapLatest { listForCustomer(customerId) }

    suspend fun listForCustomer(customerId: Long): List<SaleSummary> = db.read { sql ->
        sql.rawQuery(
            "$SELECT_SUMMARY WHERE s.customer_id = ? ORDER BY s.effective_time DESC, s.id DESC",
            arrayOf(customerId.toString())
        ).use { c ->
            val out = ArrayList<SaleSummary>(c.count)
            while (c.moveToNext()) out += c.toSummary()
            out
        }
    }

    suspend fun getDetail(saleId: Long): SaleDetail? = db.read { sql ->
        val sale = sql.rawQuery(
            "$SELECT_SUMMARY WHERE s.id = ?", arrayOf(saleId.toString())
        ).use { c ->
            if (!c.moveToFirst()) return@read null
            Triple(
                c.toSummary(),
                Triple(c.cLong("subtotal_minor"), c.cLong("item_discount_minor"), c.cLong("bill_discount_minor")),
                c.cStrOrNull("note")
            )
        }
        val items = sql.rawQuery(
            """SELECT line_no, product_name, rate_minor, catalog_rate_minor, rate_unit_code, rate_unit_name,
                      rate_unit_symbol, qty_milli, qty_unit_code, qty_unit_name, qty_unit_symbol,
                      gross_minor, discount_minor, net_minor
               FROM sale_items WHERE sale_id = ? ORDER BY line_no ASC""",
            arrayOf(saleId.toString())
        ).use { c ->
            val out = ArrayList<SaleItemRow>(c.count)
            while (c.moveToNext()) {
                out += SaleItemRow(
                    lineNo = c.cInt("line_no"),
                    productName = c.cStr("product_name"),
                    rateMinor = c.cLong("rate_minor"),
                    catalogRateMinor = c.cLong("catalog_rate_minor"),
                    rateUnitCode = c.cStrOrNull("rate_unit_code"),
                    rateUnitName = c.cStr("rate_unit_name"),
                    rateUnitSymbol = c.cStr("rate_unit_symbol"),
                    qtyMilli = c.cLong("qty_milli"),
                    qtyUnitCode = c.cStrOrNull("qty_unit_code"),
                    qtyUnitName = c.cStr("qty_unit_name"),
                    qtyUnitSymbol = c.cStr("qty_unit_symbol"),
                    grossMinor = c.cLong("gross_minor"),
                    discountMinor = c.cLong("discount_minor"),
                    netMinor = c.cLong("net_minor")
                )
            }
            out
        }
        SaleDetail(sale.first, sale.second.first, sale.second.second, sale.second.third, sale.third, items)
    }

    private fun Cursor.toSummary() = SaleSummary(
        id = cLong("id"),
        billNumber = cLong("bill_number"),
        customerId = cLongOrNull("customer_id"),
        customerName = cStrOrNull("customer_name"),
        saleTime = cLong("effective_time"),
        originalTime = cLong("original_time"),
        createdAt = cLong("created_at"),
        totalMinor = cLong("total_minor"),
        paidMinor = cLong("paid_minor"),
        remainingMinor = cLong("remaining_minor"),
        status = runCatching { SaleStatus.valueOf(cStr("status")) }.getOrDefault(SaleStatus.UNPAID),
        currencyCode = cStr("currency_code")
    )

    private companion object {
        const val SELECT_SUMMARY =
            """SELECT s.id, s.bill_number, s.customer_id, c.name AS customer_name, s.effective_time, s.sale_time AS original_time, s.created_at,
                      s.subtotal_minor,
                      s.item_discount_minor, s.bill_discount_minor, s.total_minor, s.paid_minor, s.remaining_minor,
                      s.status, s.currency_code, s.note
               FROM v_sales_effective s LEFT JOIN customers c ON c.id = s.customer_id"""
    }
}
