package com.hisabbook.app.domain.docs

import com.hisabbook.app.domain.Currency
import com.hisabbook.app.domain.DateRange
import com.hisabbook.app.domain.Money
import com.hisabbook.app.domain.Quantity
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Formatting shared by every document. Digits are always Latin so a figure looks the same in both languages and
 * on every PDF viewer. In Urdu (right-to-left) text, amounts, phone numbers, dates and times are wrapped in a
 * left-to-right ISOLATE so they keep their own direction; no string is ever reversed by hand.
 */
class DocFormat(val lang: DocLanguage, val currency: Currency, val zone: ZoneId) {

    private val s = DocStrings.of(lang)
    private val dateFmt: DateTimeFormatter = if (lang == DocLanguage.URDU)
        DateTimeFormatter.ofPattern("dd/MM/yyyy", Locale.ENGLISH)
    else DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.ENGLISH)
    private val timeFmt: DateTimeFormatter = if (lang == DocLanguage.URDU)
        DateTimeFormatter.ofPattern("HH:mm", Locale.ENGLISH)
    else DateTimeFormatter.ofPattern("hh:mm a", Locale.ENGLISH)
    private val dateTimeFmt = DateTimeFormatter.ofPattern(
        if (lang == DocLanguage.URDU) "dd/MM/yyyy HH:mm" else "dd MMM yyyy, hh:mm a", Locale.ENGLISH
    )

    /** Keeps [text] left-to-right inside an Urdu paragraph. A no-op for English documents. */
    fun ltr(text: String): String = if (lang.isRtl && text.isNotEmpty()) LRI + text + PDI else text

    fun money(minor: Long): String = ltr(Money.format(minor, currency))

    /** "750" / "0.25": exact thousandths, never rounded. */
    fun qty(milli: Long): String = ltr(Quantity.formatMilli(milli))

    /** "Rs. 170/kg". [unit] is the saved unit symbol of the rate. */
    fun rate(minor: Long, unit: String): String = ltr(Money.format(minor, currency) + (if (unit.isBlank()) "" else "/$unit"))

    fun phone(raw: String?): String? = raw?.trim()?.takeIf { it.isNotEmpty() }?.let { ltr(it) }

    fun date(millis: Long): String =
        if (isKnown(millis)) ltr(dateFmt.format(Instant.ofEpochMilli(millis).atZone(zone))) else s.dateUnavailable

    fun time(millis: Long): String =
        if (isKnown(millis)) ltr(timeFmt.format(Instant.ofEpochMilli(millis).atZone(zone))) else s.dateUnavailable

    fun dateTime(millis: Long): String =
        if (isKnown(millis)) ltr(dateTimeFmt.format(Instant.ofEpochMilli(millis).atZone(zone))) else s.dateUnavailable

    /** "01 Dec 2026 - 19 Dec 2026", or "All time". Both days are included (the range end is exclusive). */
    fun period(range: DateRange): String {
        val from = range.fromMillis
        val to = range.toExclusiveMillis
        return when {
            from == null && to == null -> s.allTime
            from != null && to != null -> ltr(plainDate(from) + " - " + plainDate(to - 1))
            from != null -> ltr(plainDate(from) + " - ...")
            else -> ltr("... - " + plainDate(to!! - 1))
        }
    }

    private fun plainDate(millis: Long): String = dateFmt.format(Instant.ofEpochMilli(millis).atZone(zone))

    companion object {
        /** Same rule as the app's isKnownTime: a missing or zero timestamp is "unavailable", never invented. */
        fun isKnown(millis: Long?): Boolean = millis != null && millis > 0L

        const val LRI = "\u2066"
        const val PDI = "\u2069"
    }
}
