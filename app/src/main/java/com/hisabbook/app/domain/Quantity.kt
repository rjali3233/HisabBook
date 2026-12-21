package com.hisabbook.app.domain

import java.math.BigDecimal

/**
 * Quantities are stored as Long thousandths ("milli") of a unit so fractional amounts such as 2.25 kg or
 * 0.5 L need no floating point. Stage 5 builds the conversion and pricing engine on the same representation.
 */
object Quantity {
    private val regex = Regex("^\\d{1,12}(\\.\\d{1,3})?$")

    /** "2.5" -> 2500. Null for negatives, more than 3 decimals, or non-numbers. */
    fun parseMilli(raw: String): Long? {
        val t = Money.normalizeDigits(raw.trim().replace(",", ""))
        if (!regex.matches(t)) return null
        return runCatching { BigDecimal(t).movePointRight(3).longValueExact() }.getOrNull()
    }

    /** 2500 -> "2.5", 3000 -> "3", 250 -> "0.25". Always Latin digits. */
    fun formatMilli(milli: Long): String {
        val negative = milli < 0
        val abs = if (milli == Long.MIN_VALUE) Long.MAX_VALUE else Math.abs(milli)
        val whole = abs / 1000
        val frac = (abs % 1000).toString().padStart(3, '0').trimEnd('0')
        val body = if (frac.isEmpty()) whole.toString() else "$whole.$frac"
        return if (negative) "-$body" else body
    }
}
