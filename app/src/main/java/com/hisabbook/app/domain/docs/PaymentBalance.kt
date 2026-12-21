package com.hisabbook.app.domain.docs

import com.hisabbook.app.data.db.LedgerEntryEntity
import com.hisabbook.app.data.db.LedgerType

/** Where a payment sits in the customer's ledger. */
data class PaymentPosition(
    val entry: LedgerEntryEntity,
    /** Positive amount received. */
    val amountMinor: Long,
    /** Balance of the ledger immediately before this payment, in ledger order. */
    val previousBalanceMinor: Long,
    /** Balance immediately after it. */
    val remainingBalanceMinor: Long,
    /** A reversal entry cancels this payment. */
    val reversed: Boolean
)

object PaymentBalances {

    /**
     * Rebuilds the balances around one payment from the customer's whole ledger ([ledgerOldestFirst], the order the
     * ledger screen and the statement use: effective business date, then entry id). Nothing is taken from the
     * customer's current balance, so a receipt for an old payment shows the balance as it stood at that point of
     * the ledger even after later bills and payments.
     *
     * Returns null when [entryId] is not a payment of this ledger.
     */
    fun positionOf(ledgerOldestFirst: List<LedgerEntryEntity>, entryId: Long): PaymentPosition? {
        var running = 0L
        for (e in ledgerOldestFirst) {
            val before = running
            running = Math.addExact(running, e.amountMinor)
            if (e.id == entryId) {
                if (e.type != LedgerType.PAYMENT || e.amountMinor >= 0) return null
                return PaymentPosition(e, Math.negateExact(e.amountMinor), before, running, e.reversed)
            }
        }
        return null
    }
}
