package com.hisabbook.app.domain

import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/*
 * Expenses (schema v8). Pure Kotlin, no Android, so every rule is unit tested on the JVM.
 *
 * An expense is dated by its BUSINESS date (expense_time, chosen by the user, backdating allowed) and recorded with
 * its real entry time (created_at). Reports use the business date only. A posted expense is never deleted: it is
 * VOIDED with a reason, stays in the audit trail and is excluded from every total.
 */

enum class ExpenseProblem {
    AmountInvalid, AmountTooLarge, CategoryMissing, CategoryTooLong, DescriptionTooLong,
    DateMissing, DateInFuture, DateTooOld
}

data class ExpenseCheck(
    val amountMinor: Long?,
    val category: String,
    val description: String?,
    val timing: EntryTiming?,
    val problems: Set<ExpenseProblem>
) {
    val isValid: Boolean get() = problems.isEmpty() && amountMinor != null && timing != null
}

object ExpenseRules {
    const val CATEGORY_MAX = 40
    const val DESCRIPTION_MAX = 200
    const val REASON_MIN = 3
    const val REASON_MAX = 200

    fun check(
        amountText: String, category: String, description: String,
        date: LocalDate?, time: LocalTime?, nowMillis: Long, zone: ZoneId
    ): ExpenseCheck {
        val problems = linkedSetOf<ExpenseProblem>()
        val minor = Money.parseToMinor(amountText)
        when {
            minor == null || minor <= 0 -> problems += ExpenseProblem.AmountInvalid
            minor > LedgerValidation.MAX_ADJUSTMENT_MINOR -> problems += ExpenseProblem.AmountTooLarge
        }
        val cat = category.trim().replace(Regex("\\s+"), " ")
        if (cat.isEmpty()) problems += ExpenseProblem.CategoryMissing
        if (cat.length > CATEGORY_MAX) problems += ExpenseProblem.CategoryTooLong
        val desc = description.trim()
        if (desc.length > DESCRIPTION_MAX) problems += ExpenseProblem.DescriptionTooLong

        var timing: EntryTiming? = null
        when (val r = Backdating.resolve(date, time, nowMillis, zone)) {
            is TimingResult.Ok -> timing = r.timing
            TimingResult.Missing -> problems += ExpenseProblem.DateMissing
            TimingResult.InFuture -> problems += ExpenseProblem.DateInFuture
            TimingResult.TooOld -> problems += ExpenseProblem.DateTooOld
        }
        return ExpenseCheck(
            amountMinor = if (minor != null && minor > 0 && minor <= LedgerValidation.MAX_ADJUSTMENT_MINOR) minor else null,
            category = cat, description = desc.ifEmpty { null }, timing = timing, problems = problems
        )
    }

    /** A void always needs a reason (3 to 200 characters, like every other reversal). Returns it trimmed, or null. */
    fun voidReason(reason: String): String? = reason.trim().takeIf { it.length in REASON_MIN..REASON_MAX }
}

/**
 * Expenses of a date range. [recordCountAllTime] counts every expense ever recorded (active or voided): while it is 0
 * the app shows "Not tracked yet" instead of a made-up zero; once any record exists a period without expenses is a
 * real Rs. 0.
 */
data class ExpenseSummary(
    val activeCount: Int,
    val totalMinor: Long,
    val voidedCount: Int,
    val voidedMinor: Long,
    val recordCountAllTime: Int
) {
    val tracked: Boolean get() = recordCountAllTime > 0

    companion object {
        val Empty = ExpenseSummary(0, 0, 0, 0, 0)
    }
}

data class ExpenseCategoryTotal(val category: String, val count: Int, val totalMinor: Long)

enum class ExpenseStatus { Active, Voided }

data class ExpenseRecord(
    val id: Long,
    val category: String,
    val description: String?,
    val amountMinor: Long,
    val time: Long,
    val status: ExpenseStatus,
    val voidReason: String?,
    val voidedAt: Long?,
    val createdAt: Long
)

/**
 * Net profit = gross profit - expenses. It is a number only when BOTH inputs are trustworthy: every sold line has a
 * recorded purchase cost (so gross profit exists) and at least one expense has been recorded (so expenses are being
 * tracked). Otherwise it is reported as unavailable with the reasons, never as a profit that merely ignores them.
 */
sealed interface NetProfit {
    data class Unavailable(val costIncomplete: Boolean, val expensesNotTracked: Boolean) : NetProfit
    data class Available(val netMinor: Long, val grossMinor: Long, val expensesMinor: Long) : NetProfit
}

object NetProfitMath {
    fun of(profit: ProfitSummary, expenses: ExpenseSummary): NetProfit {
        val costIncomplete = profit.status == ProfitStatus.IncompleteCost
        val notTracked = !expenses.tracked
        if (costIncomplete || notTracked) return NetProfit.Unavailable(costIncomplete, notTracked)
        val gross = profit.grossProfitMinor ?: return NetProfit.Unavailable(true, notTracked)
        return NetProfit.Available(Math.subtractExact(gross, expenses.totalMinor), gross, expenses.totalMinor)
    }
}
