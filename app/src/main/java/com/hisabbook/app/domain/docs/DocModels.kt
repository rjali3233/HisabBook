package com.hisabbook.app.domain.docs

import com.hisabbook.app.domain.AppLanguage
import com.hisabbook.app.domain.Currency
import com.hisabbook.app.domain.DateRange
import com.hisabbook.app.domain.SaleStatus
import com.hisabbook.app.domain.Statement
import java.time.ZoneId

/*
 * Stage 11: plain data the document templates are built from. Pure Kotlin (no Android) so that the numbers,
 * ordering and pagination of every document are unit tested on the JVM.
 *
 * Nothing here is computed from live catalogue data: sale lines are the saved snapshots (name, rate, quantity and
 * unit as sold), amounts are the saved bill totals, and ledger figures come from the existing append-only ledger.
 */

/** Language a document is written in. It can differ from the app language (an Urdu receipt for an English user). */
enum class DocLanguage(val tag: String, val isRtl: Boolean) {
    ENGLISH("en", false),
    URDU("ur", true);

    companion object {
        fun fromApp(language: AppLanguage): DocLanguage = if (language == AppLanguage.URDU) URDU else ENGLISH
        fun fromTag(tag: String?): DocLanguage = entries.firstOrNull { it.tag == tag } ?: ENGLISH
    }
}

/**
 * The shop printed in the header. The app stores only a name and an optional phone number, so [address] is null
 * today and the layout simply leaves the line out. There is no logo in the database either; nothing is invented.
 */
data class ShopInfo(
    val name: String,
    val phone: String?,
    val address: String? = null
)

/** One bill line exactly as sold. [qtyUnit] and [rateUnit] are the saved unit symbols (or names when no symbol). */
data class ReceiptLine(
    val productName: String,
    val qtyMilli: Long,
    val qtyUnit: String,
    val rateMinor: Long,
    val rateUnit: String,
    val grossMinor: Long,
    val discountMinor: Long,
    val netMinor: Long
)

data class SaleReceiptData(
    val shop: ShopInfo,
    /** Optional owner text printed under the thank-you line. */
    val footerText: String?,
    val currency: Currency,
    val billNumber: Long,
    val status: SaleStatus,
    /** Effective business date of the sale (a corrected date wins). 0 or less = unknown. */
    val saleTimeMillis: Long,
    val customerName: String?,
    val customerPhone: String?,
    val lines: List<ReceiptLine>,
    val subtotalMinor: Long,
    val itemDiscountMinor: Long,
    val billDiscountMinor: Long,
    val totalMinor: Long,
    val paidMinor: Long,
    val remainingMinor: Long,
    val note: String?,
    val generatedAtMillis: Long,
    val zone: ZoneId
)

data class PaymentReceiptData(
    val shop: ShopInfo,
    val footerText: String?,
    val currency: Currency,
    /** Running number of payments, oldest first (1 = the first payment ever recorded). */
    val receiptSequence: Long,
    val customerName: String,
    val customerPhone: String?,
    /** Effective date of the payment; 0 or less = unknown. */
    val paymentTimeMillis: Long,
    /** Ledger balance immediately before this payment, in ledger order. Negative = customer was in advance. */
    val previousBalanceMinor: Long,
    /** Positive amount received. */
    val amountMinor: Long,
    /** Ledger balance immediately after this payment. */
    val remainingBalanceMinor: Long,
    val note: String?,
    /** True when a reversal cancels this payment: the receipt is then marked void. */
    val reversed: Boolean,
    val generatedAtMillis: Long,
    val zone: ZoneId
)

/** The bill facts a statement needs: partial-payment detail and cash sales that have no ledger row. */
data class StatementBill(
    val saleId: Long,
    val billNumber: Long,
    /** Effective business date. */
    val timeMillis: Long,
    val totalMinor: Long,
    val paidMinor: Long,
    val remainingMinor: Long,
    val status: SaleStatus
)

data class StatementData(
    val shop: ShopInfo,
    val footerText: String?,
    val currency: Currency,
    val statementNumber: String,
    val customerName: String,
    val customerPhone: String?,
    val customerAddress: String?,
    val statement: Statement,
    /** Every bill of the customer (any date); filtered by the statement builder. */
    val bills: List<StatementBill>,
    val generatedAtMillis: Long,
    val zone: ZoneId
) {
    val range: DateRange get() = statement.range
}

/** Statement and receipt numbers are derived from stored ids, never from a second counter that could drift. */
object DocNumbers {
    fun saleReceipt(billNumber: Long): String = "RC-" + billNumber.toString().padStart(5, '0')
    fun paymentReceipt(sequence: Long): String = "PR-" + sequence.toString().padStart(5, '0')

    /**
     * "ST-0004-20261201-20261219" (customer id, first day, last day); "ST-0004-ALL-20261219" for all time, where
     * the last day is the generation day. The same customer and period always give the same number.
     */
    fun statement(customerId: Long, range: DateRange, generatedAtMillis: Long, zone: ZoneId): String {
        fun day(millis: Long) = java.time.Instant.ofEpochMilli(millis).atZone(zone).toLocalDate()
            .format(java.time.format.DateTimeFormatter.BASIC_ISO_DATE)
        val from = range.fromMillis?.let(::day) ?: "ALL"
        val to = day((range.toExclusiveMillis?.minus(1)) ?: generatedAtMillis)
        return "ST-" + customerId.toString().padStart(4, '0') + "-$from-$to"
    }

    /** Sale 12 -> "HisabBook_Sale_Receipt_012.pdf". */
    fun saleFileName(billNumber: Long): String = "HisabBook_Sale_Receipt_" + billNumber.toString().padStart(3, '0') + ".pdf"

    fun paymentFileName(sequence: Long): String =
        "HisabBook_Payment_Receipt_" + sequence.toString().padStart(3, '0') + ".pdf"

    fun statementFileName(customerName: String): String =
        "HisabBook_Customer_Statement_" + safeNamePart(customerName).ifEmpty { "Customer" } + ".pdf"

    /** Letters (any language), digits, '.', '_' and '-' only; spaces become '_'. Keeps a name safe on every file system. */
    fun safeNamePart(raw: String): String {
        val sb = StringBuilder()
        var lastUnderscore = false
        for (ch in raw.trim()) {
            when {
                Character.isLetterOrDigit(ch) || ch == '-' || ch == '.' -> { sb.append(ch); lastUnderscore = false }
                (ch == ' ' || ch == '_') && !lastUnderscore -> { sb.append('_'); lastUnderscore = true }
                else -> Unit
            }
        }
        return sb.toString().trim('_', '.').take(60)
    }

    /** Makes a user-typed name end in ".pdf" and stay file-system safe. Blank input falls back to [fallback]. */
    fun cleanFileName(typed: String, fallback: String): String {
        val base = typed.trim().removeSuffix(".pdf").removeSuffix(".PDF")
        val safe = safeNamePart(base)
        return (if (safe.isEmpty()) fallback.removeSuffix(".pdf") else safe) + ".pdf"
    }
}
