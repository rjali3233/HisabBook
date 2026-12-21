package com.hisabbook.app.domain

import java.util.Locale

/** Pure rules for the customer form, kept out of the UI so they can be unit tested. */
object CustomerInput {

    sealed interface Opening {
        /** Blank or zero: the customer starts at zero and no ledger entry is created. */
        data object None : Opening
        /** An amount owed. Saved together with its OPENING ledger entry in one transaction. */
        data class Amount(val minor: Long) : Opening
        /** Not a plain amount with at most two decimals. */
        data object Invalid : Opening
        data object TooLarge : Opening
    }

    fun parseOpening(text: String): Opening {
        if (text.isBlank()) return Opening.None
        val minor = Money.parseToMinor(text) ?: return Opening.Invalid
        return when {
            minor < 0 -> Opening.Invalid
            minor == 0L -> Opening.None
            minor > LedgerValidation.MAX_ADJUSTMENT_MINOR -> Opening.TooLarge
            else -> Opening.Amount(minor)
        }
    }

    /** First letter of the first two words, e.g. "Ali Raza Khan" -> "AR". "?" for a blank name. */
    fun initials(name: String): String {
        val words = name.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }.take(2)
        if (words.isEmpty()) return "?"
        return words.joinToString("") { w ->
            String(Character.toChars(w.codePointAt(0))).uppercase(Locale.ROOT)
        }
    }
}
