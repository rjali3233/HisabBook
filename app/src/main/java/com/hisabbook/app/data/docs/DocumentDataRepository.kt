package com.hisabbook.app.data.docs

import com.hisabbook.app.data.db.AppSettingsDao
import com.hisabbook.app.data.db.AppSettingsEntity
import com.hisabbook.app.data.db.BillDao
import com.hisabbook.app.data.db.CustomerDao
import com.hisabbook.app.data.db.LedgerDao
import com.hisabbook.app.data.db.ShopDao
import com.hisabbook.app.domain.Currency
import com.hisabbook.app.domain.RangeSelection
import com.hisabbook.app.domain.StatementBuilder
import com.hisabbook.app.domain.docs.PaymentBalances
import com.hisabbook.app.domain.docs.PaymentReceiptData
import com.hisabbook.app.domain.docs.ReceiptLine
import com.hisabbook.app.domain.docs.SaleReceiptData
import com.hisabbook.app.domain.docs.ShopInfo
import com.hisabbook.app.domain.docs.StatementBill
import com.hisabbook.app.domain.docs.StatementData
import com.hisabbook.app.domain.docs.DocNumbers
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

/** Why a document could not be prepared. The UI maps each to an understandable message. */
sealed interface DocDataResult<out T> {
    data class Ready<T>(val data: T) : DocDataResult<T>
    data object NotFound : DocDataResult<Nothing>
    data object MissingCustomer : DocDataResult<Nothing>
    data object NotAPayment : DocDataResult<Nothing>
}

const val SETTING_RECEIPT_FOOTER = "receipt_footer"
const val MAX_FOOTER_LENGTH = 160

/**
 * Reads what the three documents need from the EXISTING repositories/DAOs (bills, ledger, customers, shop,
 * app_settings). It never writes financial data and never creates sales, payments or ledger rows.
 */
@Singleton
class DocumentDataRepository @Inject constructor(
    private val billDao: BillDao,
    private val ledgerDao: LedgerDao,
    private val customerDao: CustomerDao,
    private val shopDao: ShopDao,
    private val settings: AppSettingsDao
) {
    suspend fun footerText(): String? = settings.get(SETTING_RECEIPT_FOOTER)?.trim()?.takeIf { it.isNotEmpty() }

    /** Owner-editable footer line (the existing key/value settings table; no schema change). */
    suspend fun setFooterText(text: String) {
        settings.put(AppSettingsEntity(SETTING_RECEIPT_FOOTER, text.trim().take(MAX_FOOTER_LENGTH)))
    }

    private suspend fun shopInfo(): ShopInfo? =
        shopDao.getShop()?.let { ShopInfo(it.name, it.phone, null) }

    suspend fun saleReceipt(saleId: Long, now: Long, zone: ZoneId): DocDataResult<SaleReceiptData> {
        val shop = shopInfo() ?: return DocDataResult.NotFound
        val d = billDao.getDetail(saleId) ?: return DocDataResult.NotFound
        val s = d.summary
        val customer = s.customerId?.let { customerDao.getCustomer(it) }
        // A bill that names a customer must still find them; a cash walk-in has no customer id at all.
        if (s.customerId != null && customer == null) return DocDataResult.MissingCustomer
        val lines = d.items.map {
            ReceiptLine(
                productName = it.productName,
                qtyMilli = it.qtyMilli,
                qtyUnit = it.qtyUnitSymbol.ifBlank { it.qtyUnitName },
                rateMinor = it.rateMinor,
                rateUnit = it.rateUnitSymbol.ifBlank { it.rateUnitName },
                grossMinor = it.grossMinor,
                discountMinor = it.discountMinor,
                netMinor = it.netMinor
            )
        }
        return DocDataResult.Ready(
            SaleReceiptData(
                shop = shop, footerText = footerText(), currency = Currency.fromCode(s.currencyCode),
                billNumber = s.billNumber, status = s.status, saleTimeMillis = s.saleTime,
                customerName = customer?.name, customerPhone = customer?.phone, lines = lines,
                subtotalMinor = d.subtotalMinor, itemDiscountMinor = d.itemDiscountMinor,
                billDiscountMinor = d.billDiscountMinor, totalMinor = s.totalMinor, paidMinor = s.paidMinor,
                remainingMinor = s.remainingMinor, note = d.note, generatedAtMillis = now, zone = zone
            )
        )
    }

    suspend fun paymentReceipt(entryId: Long, now: Long, zone: ZoneId): DocDataResult<PaymentReceiptData> {
        val shop = shopInfo() ?: return DocDataResult.NotFound
        val customerId = ledgerDao.paymentCustomerId(entryId) ?: return DocDataResult.NotAPayment
        val customer = customerDao.getCustomer(customerId) ?: return DocDataResult.MissingCustomer
        val ledger = ledgerDao.getLedger(customerId)
        val pos = PaymentBalances.positionOf(ledger, entryId) ?: return DocDataResult.NotAPayment
        val currency = shopDao.getShop()?.let { Currency.fromCode(it.currencyCode) } ?: Currency.Default
        return DocDataResult.Ready(
            PaymentReceiptData(
                shop = shop, footerText = footerText(), currency = currency,
                receiptSequence = ledgerDao.paymentSequence(entryId),
                customerName = customer.name, customerPhone = customer.phone,
                paymentTimeMillis = pos.entry.entryTime,
                previousBalanceMinor = pos.previousBalanceMinor, amountMinor = pos.amountMinor,
                remainingBalanceMinor = pos.remainingBalanceMinor, note = pos.entry.note,
                reversed = pos.reversed, generatedAtMillis = now, zone = zone
            )
        )
    }

    suspend fun statement(
        customerId: Long, selection: RangeSelection, now: Long, zone: ZoneId
    ): DocDataResult<StatementData> {
        val shopEntity = shopDao.getShop() ?: return DocDataResult.NotFound
        val customer = customerDao.getCustomer(customerId) ?: return DocDataResult.MissingCustomer
        val range = selection.resolve(now, zone)
        // One ledger read and one bill read; the Stage 7 StatementBuilder does the balance maths.
        val statement = StatementBuilder.build(ledgerDao.getLedger(customerId), range)
        val bills = billDao.listForCustomer(customerId).map {
            StatementBill(it.id, it.billNumber, it.saleTime, it.totalMinor, it.paidMinor, it.remainingMinor, it.status)
        }
        return DocDataResult.Ready(
            StatementData(
                shop = ShopInfo(shopEntity.name, shopEntity.phone, null), footerText = footerText(),
                currency = Currency.fromCode(shopEntity.currencyCode),
                statementNumber = DocNumbers.statement(customerId, range, now, zone),
                customerName = customer.name, customerPhone = customer.phone, customerAddress = customer.address,
                statement = statement, bills = bills, generatedAtMillis = now, zone = zone
            )
        )
    }
}
