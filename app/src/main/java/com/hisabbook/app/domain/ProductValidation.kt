package com.hisabbook.app.domain

/** Result of reading an optional money field. */
sealed interface OptionalAmount {
    data object Missing : OptionalAmount
    data object Invalid : OptionalAmount
    data class Value(val minor: Long) : OptionalAmount
}

/** Pure functions (no Android) so they can be unit tested on the JVM. */
object ProductValidation {
    const val MAX_PRODUCT_NAME = 80
    const val MAX_CATEGORY_NAME = 40
    const val MAX_UNIT_NAME = 30
    const val MAX_UNIT_SYMBOL = 10
    const val MAX_BARCODE = 48

    fun cleanName(raw: String): String = raw.trim().replace(Regex("\\s+"), " ")

    fun isValidProductName(raw: String): Boolean = cleanName(raw).let { it.isNotEmpty() && it.length <= MAX_PRODUCT_NAME }

    fun isValidCategoryName(raw: String): Boolean = cleanName(raw).let { it.isNotEmpty() && it.length <= MAX_CATEGORY_NAME }

    fun isValidUnitName(raw: String): Boolean = cleanName(raw).let { it.isNotEmpty() && it.length <= MAX_UNIT_NAME }

    /** A symbol is short and has no spaces, for example "sack" or "ctn". */
    fun cleanUnitSymbol(raw: String): String = raw.trim()

    fun isValidUnitSymbol(raw: String): Boolean =
        cleanUnitSymbol(raw).let { it.isNotEmpty() && it.length <= MAX_UNIT_SYMBOL && it.none(Char::isWhitespace) }

    /**
     * Barcodes keep letters, digits and dashes; Urdu/Arabic-Indic digits become ASCII so a barcode typed on an
     * Urdu keyboard matches the one a scanner produces. Blank means "no barcode".
     */
    fun normalizeBarcode(raw: String): String? =
        Money.normalizeDigits(raw)
            .filter { it.isLetterOrDigit() || it == '-' }
            .take(MAX_BARCODE)
            .ifEmpty { null }

    /** A selling price must be greater than zero. */
    fun parseSellingPrice(raw: String): Long? = Money.parseToMinor(raw)?.takeIf { it > 0 }

    /** Purchase price is optional; zero is allowed (free stock), negative is impossible to type. */
    fun parseOptionalAmount(raw: String): OptionalAmount =
        if (raw.isBlank()) OptionalAmount.Missing
        else Money.parseToMinor(raw)?.let { OptionalAmount.Value(it) } ?: OptionalAmount.Invalid
}
