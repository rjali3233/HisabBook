package com.hisabbook.app.domain

import com.hisabbook.app.data.db.LedgerEntryEntity
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset

/*
 * Backdated transaction entry. Pure Kotlin (no Android) so every rule here is unit tested on the JVM.
 *
 * Two different moments are kept for every entry and never mixed up:
 *  - the BUSINESS date: when the udhaar / payment / opening balance really happened (the user picks it);
 *  - the ENTRY timestamp: when the record was actually typed into the app (always the real clock, never editable).
 * Reports, the ledger order and running balances use the business date. The entry timestamp is the audit trail.
 */

/**
 * When an entry took place and when it was recorded.
 *
 * @property effectiveMillis business moment (UTC epoch millis). Ledger order, statements and reports use this.
 * @property timeKnown false when the user gave only a date: the moment is then the START of that local day and
 *   screens show the date without a clock time.
 * @property historical true when the business day is before the day the entry was recorded.
 * @property businessDate local calendar day (ISO yyyy-MM-dd) in [tzId] at entry time. Kept as text so the day the
 *   user meant can never drift if the phone's time zone changes later.
 * @property tzId time zone the user was in when entering it (IANA id).
 * @property enteredAt real clock at entry time (audit timestamp, never the business date).
 */
data class EntryTiming(
    val effectiveMillis: Long,
    val timeKnown: Boolean,
    val historical: Boolean,
    val businessDate: String,
    val tzId: String,
    val enteredAt: Long
) {
    companion object {
        /** An ordinary entry made right now: business moment = entry moment. */
        fun live(nowMillis: Long, zone: ZoneId = ZoneId.systemDefault()): EntryTiming = EntryTiming(
            effectiveMillis = nowMillis,
            timeKnown = true,
            historical = false,
            businessDate = Instant.ofEpochMilli(nowMillis).atZone(zone).toLocalDate().toString(),
            tzId = zone.id,
            enteredAt = nowMillis
        )
    }
}

sealed interface TimingResult {
    data class Ok(val timing: EntryTiming) : TimingResult
    /** No date chosen. */
    data object Missing : TimingResult
    /** After today, or later today than the current time. */
    data object InFuture : TimingResult
    /** Before [Backdating.EARLIEST]: almost certainly a typing slip. */
    data object TooOld : TimingResult
}

object Backdating {

    /** Oldest accepted business date. Anything earlier is treated as a mistake. */
    val EARLIEST: LocalDate = LocalDate.of(2000, 1, 1)

    /**
     * Turns the user's date (and optional time) into the stored timing.
     *
     *  - today, no time: the entry is a normal live one, the moment is "now";
     *  - a past day, no time: the moment is the start of that local day, [EntryTiming.timeKnown] = false;
     *  - a time: that exact local moment (must not be later than now).
     */
    fun resolve(date: LocalDate?, time: LocalTime?, nowMillis: Long, zone: ZoneId): TimingResult {
        if (date == null) return TimingResult.Missing
        val today = Instant.ofEpochMilli(nowMillis).atZone(zone).toLocalDate()
        if (date.isAfter(today)) return TimingResult.InFuture
        if (date.isBefore(EARLIEST)) return TimingResult.TooOld

        val effective: Long
        val timeKnown: Boolean
        if (time == null) {
            if (date == today) {
                effective = nowMillis
                timeKnown = true
            } else {
                effective = date.atStartOfDay(zone).toInstant().toEpochMilli()
                timeKnown = false
            }
        } else {
            effective = date.atTime(time).atZone(zone).toInstant().toEpochMilli()
            timeKnown = true
            if (effective > nowMillis) return TimingResult.InFuture
        }
        return TimingResult.Ok(
            EntryTiming(
                effectiveMillis = effective,
                timeKnown = timeKnown,
                historical = date.isBefore(today),
                businessDate = date.toString(),
                tzId = zone.id,
                enteredAt = nowMillis
            )
        )
    }

    /** Material's DatePicker reports a day as UTC midnight; this reads the day the user tapped. */
    fun fromPickerMillis(utcMillis: Long): LocalDate =
        Instant.ofEpochMilli(utcMillis).atZone(ZoneOffset.UTC).toLocalDate()

    fun toPickerMillis(date: LocalDate): Long = date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

    fun today(nowMillis: Long, zone: ZoneId): LocalDate = Instant.ofEpochMilli(nowMillis).atZone(zone).toLocalDate()

    /** True for a day the picker may offer: not in the future and not before [EARLIEST]. */
    fun isSelectable(date: LocalDate, today: LocalDate): Boolean = !date.isAfter(today) && !date.isBefore(EARLIEST)

    fun problemOf(result: TimingResult): LedgerProblem? = when (result) {
        is TimingResult.Ok -> null
        TimingResult.Missing -> LedgerProblem.DateMissing
        TimingResult.InFuture -> LedgerProblem.DateInFuture
        TimingResult.TooOld -> LedgerProblem.DateTooOld
    }
}

// ---------------------------------------------------------------------------------------------------------------
// Validation of the two dedicated historical forms
// ---------------------------------------------------------------------------------------------------------------

data class HistoricalCheck(
    /** Positive amount, null when invalid. */
    val amountMinor: Long?,
    /** Trimmed description; null when left empty (allowed for an opening balance only). */
    val description: String?,
    /** Trimmed optional note; null when empty. */
    val memo: String?,
    val timing: EntryTiming?,
    val problems: Set<LedgerProblem>
) {
    val isValid: Boolean get() = problems.isEmpty() && amountMinor != null && timing != null
}

object HistoricalRules {
    const val DESCRIPTION_MIN = 2
    const val DESCRIPTION_MAX = 120
    const val MEMO_MAX = 200

    /**
     * "Add Previous Udhaar": an old debt, not a new sale. Amount > 0, a real past (or today's) date, a required
     * description, an optional time and an optional note.
     */
    fun previousUdhaar(
        amountText: String, description: String, memo: String,
        date: LocalDate?, time: LocalTime?, nowMillis: Long, zone: ZoneId
    ): HistoricalCheck {
        val problems = linkedSetOf<LedgerProblem>()
        val amount = amount(amountText, problems)
        val desc = description.trim()
        when {
            desc.length < DESCRIPTION_MIN -> problems += LedgerProblem.DescriptionMissing
            desc.length > DESCRIPTION_MAX -> problems += LedgerProblem.DescriptionTooLong
        }
        val cleanMemo = memo.trim()
        if (cleanMemo.length > MEMO_MAX) problems += LedgerProblem.MemoTooLong
        val timing = timing(date, time, nowMillis, zone, problems)
        return HistoricalCheck(
            amountMinor = if (problems.isEmpty()) amount else null,
            description = desc.ifEmpty { null },
            memo = cleanMemo.ifEmpty { null },
            timing = timing,
            problems = problems
        )
    }

    /** "Add opening balance": amount, effective date (a date only, no time) and an optional description. */
    fun opening(
        amountText: String, description: String, date: LocalDate?, nowMillis: Long, zone: ZoneId
    ): HistoricalCheck {
        val problems = linkedSetOf<LedgerProblem>()
        val amount = amount(amountText, problems)
        val desc = description.trim()
        if (desc.length > DESCRIPTION_MAX) problems += LedgerProblem.DescriptionTooLong
        val timing = timing(date, null, nowMillis, zone, problems)
        return HistoricalCheck(
            amountMinor = if (problems.isEmpty()) amount else null,
            description = desc.ifEmpty { null },
            memo = null,
            timing = timing,
            problems = problems
        )
    }

    /** Payment form with a date: the existing [PaymentRules] plus the date rules. */
    fun payment(
        amountText: String, note: String, date: LocalDate?, time: LocalTime?, nowMillis: Long, zone: ZoneId
    ): HistoricalCheck {
        val base = PaymentRules.check(amountText, note)
        val problems = LinkedHashSet(base.problems)
        val timing = timing(date, time, nowMillis, zone, problems)
        return HistoricalCheck(
            amountMinor = if (problems.isEmpty()) base.amountMinor else null,
            description = base.note,
            memo = null,
            timing = timing,
            problems = problems
        )
    }

    private fun amount(text: String, problems: MutableSet<LedgerProblem>): Long? {
        val minor = Money.parseToMinor(text)
        when {
            minor == null || minor <= 0 -> problems += LedgerProblem.AmountInvalid
            minor > LedgerValidation.MAX_ADJUSTMENT_MINOR -> problems += LedgerProblem.AmountTooLarge
        }
        return minor
    }

    private fun timing(
        date: LocalDate?, time: LocalTime?, nowMillis: Long, zone: ZoneId, problems: MutableSet<LedgerProblem>
    ): EntryTiming? {
        val r = Backdating.resolve(date, time, nowMillis, zone)
        Backdating.problemOf(r)?.let { problems += it }
        return (r as? TimingResult.Ok)?.timing
    }

    /** A confirmation is required whenever the business day is before the day of entry. */
    fun needsConfirmation(timing: EntryTiming?): Boolean = timing?.historical == true

    /**
     * Soft duplicate hint: another entry of the same customer already has this amount, this business day and
     * this description. The user may still save it (two identical udhaars on one day are possible).
     */
    fun looksLikeDuplicate(
        existing: List<LedgerEntryEntity>, amountMinor: Long, businessDate: String, description: String?
    ): Boolean = existing.any {
        !it.reversed && it.amountMinor == amountMinor && it.businessDate == businessDate &&
            it.note.orEmpty().trim().equals(description.orEmpty().trim(), ignoreCase = true)
    }
}

// ---------------------------------------------------------------------------------------------------------------
// Ledger order
// ---------------------------------------------------------------------------------------------------------------

/**
 * The established order of a customer's ledger: business moment, then (for the same moment) an opening balance
 * before anything else, then the order the records were saved in (id). The same rule is in LedgerSql.SELECT_LEDGER;
 * running balances are computed over this order so a backdated entry changes the running balance of every row
 * after it, but never the total.
 */
object LedgerOrder {
    val comparator: Comparator<LedgerEntryEntity> =
        compareBy<LedgerEntryEntity> { it.entryTime }
            .thenBy { if (it.type == com.hisabbook.app.data.db.LedgerType.OPENING) 0 else 1 }
            .thenBy { it.id }

    fun sorted(entries: List<LedgerEntryEntity>): List<LedgerEntryEntity> = entries.sortedWith(comparator)
}
