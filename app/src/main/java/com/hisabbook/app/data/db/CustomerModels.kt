package com.hisabbook.app.data.db

data class CustomerEntity(
    val id: Long = 0,
    val name: String,
    val phone: String?,
    val address: String?,
    val notes: String?,
    val openingBalanceMinor: Long = 0,
    val archived: Boolean = false,
    val createdAt: Long,
    val updatedAt: Long
)

/**
 * PREVIOUS = an old udhaar entered after the fact ("Add Previous Udhaar"). It is a debt, not a sale: it has no bill,
 * no products and no stock movement, and it never counts as sales revenue in reports.
 */
enum class LedgerType { OPENING, SALE, PAYMENT, ADJUSTMENT, REVERSAL, PREVIOUS }

/** Append-only. Corrections are new entries (ADJUSTMENT/REVERSAL), never edits of old ones. */
data class LedgerEntryEntity(
    val id: Long = 0,
    val customerId: Long,
    val type: LedgerType,
    val amountMinor: Long,
    val entryTime: Long,
    val note: String? = null,
    /** Number of the bill this entry came from, when it is a bill's credit part. */
    val billNumber: Long? = null,
    /** The bill this entry belongs to (credit sale, or the reversal of that bill). */
    val saleId: Long? = null,
    /** For a REVERSAL: the entry it cancels. */
    val reversesId: Long? = null,
    /** True when a REVERSAL entry already cancels this one. */
    val reversed: Boolean = false,
    /** When the record was actually typed in. Null on rows written before v7 (then [entryTime] was that moment). */
    val createdAt: Long? = null,
    /** The business day was before the day of entry. */
    val historical: Boolean = false,
    /** False when only a date was given: [entryTime] is the start of that day and no clock time is shown. */
    val timeKnown: Boolean = true,
    /** Local business day (yyyy-MM-dd) as the user meant it; null on rows written before v7. */
    val businessDate: String? = null,
    /** Optional extra note of a previous udhaar. */
    val memo: String? = null,
    /** Latest of: entered, date-corrected, reversed. History is append-only, so this is derived, never edited. */
    val lastUpdatedAt: Long? = null
) {
    /** The real moment of entry, falling back to the business moment for pre-v7 rows. */
    val enteredAt: Long get() = createdAt ?: entryTime
}

data class CustomerSummary(
    val customer: CustomerEntity,
    val balanceMinor: Long,
    /** Latest credit sale (effective date). Null = no udhaar yet. A payment never changes it. */
    val lastUdhaarTime: Long? = null,
    /** Every ledger row of the customer (opening, sales, payments, adjustments...). 0 = no financial history at all. */
    val ledgerEntryCount: Int = 0
)

data class LedgerRow(val entry: LedgerEntryEntity, val runningBalanceMinor: Long)

data class CustomerProfile(
    val customer: CustomerEntity,
    val balanceMinor: Long,
    val totalCreditSalesMinor: Long,
    val totalPaymentsMinor: Long,
    val transactionCount: Int,
    val lastTransactionTime: Long?,
    /** Latest credit sale date; null = "No udhaar yet". */
    val lastUdhaarTime: Long? = null,
    /** Latest payment date, kept separate from the sale date. */
    val lastPaymentTime: Long? = null,
    /** Every ledger row of the customer, opening balance included. */
    val ledgerEntryCount: Int = 0
)

enum class CustomerFilter { All, Outstanding, Zero, Archived }
enum class CustomerSort { Name, Balance }
