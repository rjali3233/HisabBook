package com.hisabbook.app.domain

/** Result of checking the "Receive payment" form. [amountMinor] is positive (money coming in) or null if invalid. */
data class PaymentCheck(
    val amountMinor: Long?,
    /** Trimmed, null when left empty. */
    val note: String?,
    val problems: Set<LedgerProblem>
) {
    val isValid: Boolean get() = problems.isEmpty() && amountMinor != null
}

/**
 * Stage 9: receiving money from a customer. Same sign convention as the ledger: a payment is stored as a NEGATIVE
 * amount (the customer owes less). The note is optional here (unlike adjustments, a payment explains itself).
 */
object PaymentRules {

    fun check(amountText: String, note: String): PaymentCheck {
        val problems = linkedSetOf<LedgerProblem>()
        val minor = Money.parseToMinor(amountText)
        when {
            minor == null || minor <= 0 -> problems += LedgerProblem.AmountInvalid
            minor > LedgerValidation.MAX_ADJUSTMENT_MINOR -> problems += LedgerProblem.AmountTooLarge
        }
        val clean = note.trim()
        if (clean.length > LedgerValidation.NOTE_MAX) problems += LedgerProblem.NoteTooLong
        return PaymentCheck(
            amountMinor = if (problems.isEmpty()) minor else null,
            note = clean.ifEmpty { null },
            problems = problems
        )
    }

    /** The ledger amount stored for a payment of [paymentMinor]. */
    fun ledgerAmount(paymentMinor: Long): Long = Math.negateExact(paymentMinor)

    /** Customer balance after the payment, or null if the arithmetic would overflow. */
    fun balanceAfter(balanceMinor: Long, paymentMinor: Long): Long? =
        try { Math.subtractExact(balanceMinor, paymentMinor) } catch (e: ArithmeticException) { null }

    /** True when the customer pays more than they owe, so the shop now owes them (paid in advance). */
    fun isAdvance(balanceMinor: Long, paymentMinor: Long): Boolean = paymentMinor > maxOf(balanceMinor, 0)

    /** Plain editable text for an amount ("1250" or "1250.50") used by the "Full balance" shortcut. */
    fun amountInput(minor: Long): String {
        val whole = minor / 100
        val frac = minor % 100
        return if (frac == 0L) whole.toString() else "$whole.${frac.toString().padStart(2, '0')}"
    }
}
