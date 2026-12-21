package com.hisabbook.app.domain

import java.math.BigDecimal
import java.text.NumberFormat
import java.util.Locale

/** All money is stored as Long minor units (paisa/cents). Never Float/Double. */
object Money {
    private val HUNDRED = BigDecimal(100)
    private val amountRegex = Regex("^\\d+(\\.\\d{1,2})?$")

    /** Converts Urdu/Arabic-Indic digits to ASCII and Arabic decimal separator to '.'. */
    fun normalizeDigits(raw: String): String = buildString {
        raw.forEach { ch ->
            when {
                ch == '\u066B' -> append('.')
                Character.isDigit(ch) -> append(Character.forDigit(Character.digit(ch, 10), 10))
                else -> append(ch)
            }
        }
    }

    /** "1,250.5" -> 125050. Returns null for anything that is not a plain amount with at most 2 decimals. */
    fun parseToMinor(raw: String): Long? {
        val t = normalizeDigits(raw.trim().replace(",", ""))
        if (!amountRegex.matches(t)) return null
        return runCatching { BigDecimal(t).multiply(HUNDRED).longValueExact() }.getOrNull()
    }

    /**
     * "Rs. 1,250" for whole amounts and "Rs. 1,250.50" otherwise, always with Latin digits so
     * figures look the same in English and Urdu.
     */
    fun format(minor: Long, currency: Currency): String {
        val negative = minor < 0
        val abs = if (minor == Long.MIN_VALUE) Long.MAX_VALUE else Math.abs(minor)
        val whole = abs / 100
        val frac = abs % 100
        val wholeText = NumberFormat.getIntegerInstance(Locale.US).format(whole)
        val body = if (frac == 0L) wholeText else "$wholeText.${frac.toString().padStart(2, '0')}"
        return (if (negative) "-" else "") + currency.symbol + " " + body
    }
}
