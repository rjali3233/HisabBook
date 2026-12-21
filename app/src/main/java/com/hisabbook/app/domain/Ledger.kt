package com.hisabbook.app.domain

import com.hisabbook.app.data.db.LedgerEntryEntity
import com.hisabbook.app.data.db.LedgerRow
import com.hisabbook.app.data.db.LedgerType
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.temporal.TemporalAdjusters

/*
 * Stage 7: customer ledger rules. Pure Kotlin (no Android) so everything here is unit tested on the JVM.
 *
 * Sign convention (unchanged since Stage 3): amount > 0 means the customer owes more, amount < 0 means the
 * customer owes less. Balance = sum of all amounts. The ledger is append-only: a mistake is fixed with a new
 * ADJUSTMENT or REVERSAL entry, never by editing or deleting an old one.
 */

enum class LedgerFilter { All, Sales, Payments, Corrections, Previous }

object LedgerMath {

    fun balance(entries: List<LedgerEntryEntity>): Long =
        entries.fold(0L) { acc, e -> Math.addExact(acc, e.amountMinor) }

    /** [entries] must be oldest first. Every row carries the balance after that entry, starting from [startMinor]. */
    fun withRunningBalance(entries: List<LedgerEntryEntity>, startMinor: Long = 0): List<LedgerRow> {
        var running = startMinor
        return entries.map { e ->
            running = Math.addExact(running, e.amountMinor)
            LedgerRow(e, running)
        }
    }

    fun matches(filter: LedgerFilter, type: LedgerType): Boolean = when (filter) {
        LedgerFilter.All -> true
        LedgerFilter.Sales -> type == LedgerType.SALE
        LedgerFilter.Payments -> type == LedgerType.PAYMENT
        LedgerFilter.Corrections -> type == LedgerType.ADJUSTMENT || type == LedgerType.REVERSAL
        LedgerFilter.Previous -> type == LedgerType.PREVIOUS || type == LedgerType.OPENING
    }

    /** Only credit sales, payments and previous udhaar can be reversed, and only once. */
    fun canReverse(entry: LedgerEntryEntity): Boolean =
        !entry.reversed && (entry.type == LedgerType.SALE || entry.type == LedgerType.PAYMENT ||
            entry.type == LedgerType.PREVIOUS)

    /** The correcting entry is the exact opposite of the original. */
    fun reversalAmount(originalMinor: Long): Long = Math.negateExact(originalMinor)

    /**
     * Running balance over the FULL history (so a row's balance is always the true balance), then the rows that
     * match [filter] and [range], newest first for display.
     */
    fun view(allOldestFirst: List<LedgerEntryEntity>, filter: LedgerFilter, range: DateRange): List<LedgerRow> =
        withRunningBalance(LedgerOrder.sorted(allOldestFirst))
            .filter { matches(filter, it.entry.type) && range.contains(it.entry.entryTime) }
            .reversed()
}

// ---------------------------------------------------------------------------------------------------------------
// Date ranges
// ---------------------------------------------------------------------------------------------------------------

/**
 * Weeks run Monday to Sunday. [AllTime], [Last30Days] and [ThisYear] keep their Stage 7 meaning; the others were
 * added in Stage 10 for the reports and the customer ledger.
 */
enum class DatePreset {
    AllTime, Today, Yesterday, ThisWeek, LastWeek, ThisMonth, LastMonth, Last30Days, ThisYear, Custom
}

/** Half-open range [fromMillis, toExclusiveMillis). A null side is unbounded. */
data class DateRange(val fromMillis: Long?, val toExclusiveMillis: Long?) {
    fun contains(millis: Long): Boolean =
        (fromMillis == null || millis >= fromMillis) && (toExclusiveMillis == null || millis < toExclusiveMillis)

    companion object {
        val All = DateRange(null, null)
    }
}

object DateRanges {

    /** [DatePreset.Custom] has no automatic range; use [custom]. Returns [DateRange.All] for it. */
    fun preset(preset: DatePreset, nowMillis: Long, zone: ZoneId): DateRange {
        val today = Instant.ofEpochMilli(nowMillis).atZone(zone).toLocalDate()
        return when (preset) {
            DatePreset.AllTime, DatePreset.Custom -> DateRange.All
            DatePreset.Today -> DateRange(startOf(today, zone), startOf(today.plusDays(1), zone))
            DatePreset.Yesterday -> DateRange(startOf(today.minusDays(1), zone), startOf(today, zone))
            DatePreset.ThisWeek -> {
                val monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                DateRange(startOf(monday, zone), startOf(monday.plusDays(7), zone))
            }
            DatePreset.LastWeek -> {
                val monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                DateRange(startOf(monday.minusDays(7), zone), startOf(monday, zone))
            }
            DatePreset.LastMonth -> {
                val first = today.withDayOfMonth(1)
                DateRange(startOf(first.minusMonths(1), zone), startOf(first, zone))
            }
            DatePreset.ThisMonth -> {
                val first = today.withDayOfMonth(1)
                DateRange(startOf(first, zone), startOf(first.plusMonths(1), zone))
            }
            DatePreset.Last30Days -> DateRange(startOf(today.minusDays(29), zone), startOf(today.plusDays(1), zone))
            DatePreset.ThisYear -> {
                val first = today.withDayOfYear(1)
                DateRange(startOf(first, zone), startOf(first.plusYears(1), zone))
            }
        }
    }

    /**
     * The Material date picker reports the chosen days as UTC midnights. Both days are included: the range runs
     * from the start of the first day to the start of the day after the last one, in the shop's time zone.
     * Returns null when the end is before the start.
     */
    fun custom(startUtcMillis: Long, endUtcMillis: Long, zone: ZoneId): DateRange? {
        val start = Instant.ofEpochMilli(startUtcMillis).atZone(ZoneOffset.UTC).toLocalDate()
        val end = Instant.ofEpochMilli(endUtcMillis).atZone(ZoneOffset.UTC).toLocalDate()
        if (end.isBefore(start)) return null
        return DateRange(startOf(start, zone), startOf(end.plusDays(1), zone))
    }

    fun startOf(day: LocalDate, zone: ZoneId): Long = day.atStartOfDay(zone).toInstant().toEpochMilli()

    /** The local calendar days a range covers, start inclusive, end inclusive (null when unbounded). */
    fun days(range: DateRange, zone: ZoneId): Pair<LocalDate, LocalDate>? {
        val from = range.fromMillis ?: return null
        val to = range.toExclusiveMillis ?: return null
        val first = Instant.ofEpochMilli(from).atZone(zone).toLocalDate()
        val last = Instant.ofEpochMilli(to - 1).atZone(zone).toLocalDate()
        return first to last
    }
}

/** What the user picked in the date filter; [custom] is only used when [preset] is [DatePreset.Custom]. */
data class RangeSelection(val preset: DatePreset = DatePreset.AllTime, val custom: DateRange? = null) {
    fun resolve(nowMillis: Long, zone: ZoneId): DateRange =
        if (preset == DatePreset.Custom) custom ?: DateRange.All else DateRanges.preset(preset, nowMillis, zone)
}

// ---------------------------------------------------------------------------------------------------------------
// Statement
// ---------------------------------------------------------------------------------------------------------------

data class StatementTotals(
    /** Credit sales in the period (positive). */
    val creditSalesMinor: Long,
    /** Payments received in the period, as a positive amount. */
    val paymentsMinor: Long,
    /** Adjustments that increased what the customer owes. */
    val adjustmentsUpMinor: Long,
    /** Adjustments that decreased what the customer owes, as a positive amount. */
    val adjustmentsDownMinor: Long,
    /** Net effect of reversals (negative = a reversed bill, positive = a reversed payment). */
    val reversalsNetMinor: Long,
    /** Previous udhaar (old debts entered later) dated inside the period. */
    val previousUdhaarMinor: Long = 0,
    /** Opening-balance entries dated inside the period that could not be folded into the opening figure. */
    val openingRowsMinor: Long = 0
)

data class Statement(
    val range: DateRange,
    val openingBalanceMinor: Long,
    /** Oldest first; the running balance starts from [openingBalanceMinor]. */
    val rows: List<LedgerRow>,
    val totals: StatementTotals,
    val closingBalanceMinor: Long
) {
    /** True when opening + every movement equals the closing balance. Always true for built statements. */
    val isConsistent: Boolean
        get() = openingBalanceMinor + totals.creditSalesMinor - totals.paymentsMinor + totals.adjustmentsUpMinor -
            totals.adjustmentsDownMinor + totals.reversalsNetMinor + totals.previousUdhaarMinor +
            totals.openingRowsMinor == closingBalanceMinor
}

object StatementBuilder {

    /**
     * [allOldestFirst] is the customer's whole ledger. Opening balance = everything before the range plus the
     * customer's opening-balance entry (it is shown as the opening figure, not as a row). Closing balance is the
     * balance at the end of the range.
     */
    fun build(allOldestFirst: List<LedgerEntryEntity>, range: DateRange): Statement {
        val ordered = LedgerOrder.sorted(allOldestFirst)
        // An opening balance is folded into the opening figure only when nothing else in the period happened
        // before it. A backdated opening balance dated AFTER an existing entry stays a visible row, so every
        // running balance still follows the true chronological order.
        val firstOtherInRange = ordered.firstOrNull { e ->
            e.type != LedgerType.OPENING &&
                !(range.fromMillis != null && e.entryTime < range.fromMillis) &&
                !(range.toExclusiveMillis != null && e.entryTime >= range.toExclusiveMillis)
        }?.entryTime

        var opening = 0L
        val inRange = ArrayList<LedgerEntryEntity>()
        var openingRows = 0L
        for (e in ordered) {
            val before = range.fromMillis != null && e.entryTime < range.fromMillis
            val after = range.toExclusiveMillis != null && e.entryTime >= range.toExclusiveMillis
            val foldedOpening = e.type == LedgerType.OPENING && (firstOtherInRange == null || e.entryTime <= firstOtherInRange)
            when {
                after -> Unit
                before || foldedOpening -> opening = Math.addExact(opening, e.amountMinor)
                else -> {
                    inRange += e
                    if (e.type == LedgerType.OPENING) openingRows = Math.addExact(openingRows, e.amountMinor)
                }
            }
        }
        val rows = LedgerMath.withRunningBalance(inRange, opening)

        var sales = 0L; var payments = 0L; var up = 0L; var down = 0L; var reversals = 0L; var previous = 0L
        for (e in inRange) {
            when (e.type) {
                LedgerType.SALE -> sales = Math.addExact(sales, e.amountMinor)
                LedgerType.PAYMENT -> payments = Math.addExact(payments, Math.negateExact(e.amountMinor))
                LedgerType.ADJUSTMENT ->
                    if (e.amountMinor >= 0) up = Math.addExact(up, e.amountMinor)
                    else down = Math.addExact(down, Math.negateExact(e.amountMinor))
                LedgerType.REVERSAL -> reversals = Math.addExact(reversals, e.amountMinor)
                LedgerType.PREVIOUS -> previous = Math.addExact(previous, e.amountMinor)
                LedgerType.OPENING -> Unit
            }
        }
        val closing = rows.lastOrNull()?.runningBalanceMinor ?: opening
        return Statement(
            range, opening, rows,
            StatementTotals(sales, payments, up, down, reversals, previous, openingRows), closing
        )
    }
}

/** Texts for the plain-text statement. Supplied by the UI from string resources so Urdu works. */
data class StatementLabels(
    val title: String,
    val customer: String,
    val phone: String,
    val period: String,
    val allTime: String,
    val opening: String,
    val creditSales: String,
    val payments: String,
    val adjustments: String,
    val reversals: String,
    val closing: String,
    val balanceAbbrev: String
)

object StatementText {

    /** Plain text suitable for the Android share sheet (WhatsApp, SMS, ...). PDF/image export is Stage 11. */
    fun build(
        shopName: String,
        customerName: String,
        customerPhone: String?,
        statement: Statement,
        currency: Currency,
        labels: StatementLabels,
        formatDate: (Long) -> String,
        typeLabel: (LedgerType) -> String,
        billLabel: (Long) -> String
    ): String = buildString {
        appendLine(shopName)
        appendLine(labels.title)
        appendLine("${labels.customer}: $customerName")
        if (!customerPhone.isNullOrBlank()) appendLine("${labels.phone}: $customerPhone")
        val r = statement.range
        val period = if (r.fromMillis == null && r.toExclusiveMillis == null) labels.allTime else
            listOfNotNull(
                r.fromMillis?.let(formatDate),
                r.toExclusiveMillis?.let { formatDate(it - 1) }
            ).joinToString(" - ")
        appendLine("${labels.period}: $period")
        appendLine()
        appendLine("${labels.opening}: ${Money.format(statement.openingBalanceMinor, currency)}")
        statement.rows.forEach { row ->
            val e = row.entry
            val bill = e.billNumber?.let { " (${billLabel(it)})" }.orEmpty()
            val sign = if (e.amountMinor > 0) "+" else ""
            appendLine(
                "${formatDate(e.entryTime)} | ${typeLabel(e.type)}$bill | $sign${Money.format(e.amountMinor, currency)}" +
                    " | ${labels.balanceAbbrev} ${Money.format(row.runningBalanceMinor, currency)}"
            )
        }
        appendLine()
        val t = statement.totals
        appendLine("${labels.creditSales}: ${Money.format(t.creditSalesMinor, currency)}")
        appendLine("${labels.payments}: ${Money.format(t.paymentsMinor, currency)}")
        appendLine(
            "${labels.adjustments}: ${Money.format(t.adjustmentsUpMinor - t.adjustmentsDownMinor, currency)}"
        )
        appendLine("${labels.reversals}: ${Money.format(t.reversalsNetMinor, currency)}")
        append("${labels.closing}: ${Money.format(statement.closingBalanceMinor, currency)}")
    }
}

// ---------------------------------------------------------------------------------------------------------------
// Input validation for manual adjustments and reversals
// ---------------------------------------------------------------------------------------------------------------

enum class AdjustmentDirection { Increase, Decrease }

enum class LedgerProblem {
    AmountInvalid, AmountTooLarge, NoteTooShort, NoteTooLong,
    /** Backdated entry forms. */
    DescriptionMissing, DescriptionTooLong, MemoTooLong, DateMissing, DateInFuture, DateTooOld
}

data class AdjustmentCheck(
    /** Positive for Increase, negative for Decrease. Null when [problems] is not empty. */
    val signedAmountMinor: Long?,
    val note: String,
    val problems: Set<LedgerProblem>
) {
    val isValid: Boolean get() = problems.isEmpty()
}

data class ReasonCheck(val reason: String, val problems: Set<LedgerProblem>) {
    val isValid: Boolean get() = problems.isEmpty()
}

object LedgerValidation {
    const val NOTE_MIN = 3
    const val NOTE_MAX = 200

    /** One hundred billion in major units; far below Long overflow even when summed over a long history. */
    const val MAX_ADJUSTMENT_MINOR = 10_000_000_000_000L

    /** An adjustment must be explained, so the note is required. */
    fun adjustment(amountText: String, direction: AdjustmentDirection, note: String): AdjustmentCheck {
        val problems = linkedSetOf<LedgerProblem>()
        val minor = Money.parseToMinor(amountText)
        when {
            minor == null || minor <= 0 -> problems += LedgerProblem.AmountInvalid
            minor > MAX_ADJUSTMENT_MINOR -> problems += LedgerProblem.AmountTooLarge
        }
        val cleanNote = note.trim()
        problems += noteProblems(cleanNote)
        val signed = if (problems.isEmpty() && minor != null) {
            if (direction == AdjustmentDirection.Increase) minor else -minor
        } else null
        return AdjustmentCheck(signed, cleanNote, problems)
    }

    /** A reversal must be explained too. */
    fun reason(text: String): ReasonCheck {
        val clean = text.trim()
        return ReasonCheck(clean, noteProblems(clean))
    }

    private fun noteProblems(clean: String): Set<LedgerProblem> = when {
        clean.length < NOTE_MIN -> setOf(LedgerProblem.NoteTooShort)
        clean.length > NOTE_MAX -> setOf(LedgerProblem.NoteTooLong)
        else -> emptySet()
    }
}
