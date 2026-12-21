package com.hisabbook.app.domain

/*
 * The one-line status shown under a customer ("Outstanding Rs. 440", "Settled", "No udhaar yet").
 *
 * It is derived ONLY from the ledger: the balance is the sum of every ledger row and [ledgerEntryCount] is how many
 * rows exist. The date of the last credit sale is extra information and never decides the status: a balance that
 * comes from an opening balance, a previous udhaar or an adjustment has no credit-sale date, but it is still money
 * the customer owes. (The old subtitle keyed on the sale date alone, so Rs. 440 of opening balance read "No udhaar
 * yet".)
 */
enum class CustomerStatusKind {
    /** Balance > 0: the customer owes money. */
    Outstanding,

    /** Balance < 0: the customer paid more than they owed. */
    PaidInAdvance,

    /** Balance = 0 but the ledger has history (something was owed and is now settled, or fully reversed). */
    Settled,

    /** Balance = 0 and no ledger row exists: the customer genuinely has no credit history. */
    NoHistory
}

data class CustomerStatus(val kind: CustomerStatusKind, /** Absolute amount for Outstanding / PaidInAdvance, else 0. */ val amountMinor: Long)

object CustomerStatusMath {

    fun of(balanceMinor: Long, ledgerEntryCount: Int): CustomerStatus = when {
        balanceMinor > 0L -> CustomerStatus(CustomerStatusKind.Outstanding, balanceMinor)
        balanceMinor < 0L -> CustomerStatus(CustomerStatusKind.PaidInAdvance, if (balanceMinor == Long.MIN_VALUE) Long.MAX_VALUE else -balanceMinor)
        ledgerEntryCount > 0 -> CustomerStatus(CustomerStatusKind.Settled, 0L)
        else -> CustomerStatus(CustomerStatusKind.NoHistory, 0L)
    }

    /**
     * "Last udhaar" is a credit-sale / previous-udhaar date. When there is none but the customer still owes money, the
     * debt came from an opening balance or an adjustment; the screens say that instead of "No udhaar yet".
     */
    fun debtWithoutSaleDate(status: CustomerStatus, lastUdhaarTime: Long?): Boolean =
        status.kind == CustomerStatusKind.Outstanding && lastUdhaarTime == null
}
