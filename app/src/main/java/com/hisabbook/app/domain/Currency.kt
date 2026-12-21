package com.hisabbook.app.domain

/** Supported shop base currencies. Code is what gets stored; transactions keep the currency they were made in. */
enum class Currency(val code: String, val symbol: String) {
    PKR("PKR", "Rs."),
    USD("USD", "$"),
    GBP("GBP", "£"),
    SAR("SAR", "﷼"),
    AED("AED", "د.إ"),
    EUR("EUR", "€");

    companion object {
        val Default = PKR
        fun fromCode(code: String?): Currency = entries.firstOrNull { it.code == code } ?: Default
    }
}
