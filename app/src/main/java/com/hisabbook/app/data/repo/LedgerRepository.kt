package com.hisabbook.app.data.repo

import com.hisabbook.app.data.db.AdjustmentResult
import com.hisabbook.app.data.db.HistoricalEntryResult
import com.hisabbook.app.data.db.LedgerType
import com.hisabbook.app.data.db.LedgerDao
import com.hisabbook.app.data.db.PaymentResult
import com.hisabbook.app.data.db.ReversalResult
import com.hisabbook.app.domain.AdjustmentDirection
import com.hisabbook.app.domain.EntryTiming
import com.hisabbook.app.domain.HistoricalCheck
import com.hisabbook.app.domain.HistoricalRules
import com.hisabbook.app.domain.LedgerProblem
import com.hisabbook.app.domain.LedgerValidation
import com.hisabbook.app.domain.PaymentRules
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException

/** What a ledger action (adjustment, reversal) came to, in terms the UI can show. */
sealed interface LedgerActionResult {
    data object Success : LedgerActionResult
    data class Invalid(val problems: Set<LedgerProblem>) : LedgerActionResult
    /** Reversed by an earlier tap. Shown as a note, nothing was written this time. */
    data object AlreadyDone : LedgerActionResult
    /** Customer archived/missing, or the entry cannot be reversed. */
    data object Unavailable : LedgerActionResult
    /** Unexpected storage error; the transaction rolled back, nothing changed. */
    data object Failed : LedgerActionResult
}

/** What receiving a payment came to. */
sealed interface PaymentOutcome {
    data class Saved(val balanceAfterMinor: Long?) : PaymentOutcome
    data class Invalid(val problems: Set<LedgerProblem>) : PaymentOutcome
    data object Unavailable : PaymentOutcome
    data object Failed : PaymentOutcome
}

/** What saving a previous udhaar or an opening balance came to. */
sealed interface HistoricalOutcome {
    data class Saved(val balanceAfterMinor: Long?) : HistoricalOutcome
    data class Invalid(val problems: Set<LedgerProblem>) : HistoricalOutcome
    data object Unavailable : HistoricalOutcome
    data object Failed : HistoricalOutcome
}

/** Validates input with the domain rules, then calls [LedgerDao]. The UI never validates money or reasons itself. */
@Singleton
class LedgerRepository @Inject constructor(private val dao: LedgerDao) {

    suspend fun adjust(
        customerId: Long,
        amountText: String,
        direction: AdjustmentDirection,
        note: String,
        requestId: String
    ): LedgerActionResult {
        val check = LedgerValidation.adjustment(amountText, direction, note)
        val signed = check.signedAmountMinor ?: return LedgerActionResult.Invalid(check.problems)
        return guarded {
            when (dao.addAdjustment(customerId, signed, check.note, requestId)) {
                is AdjustmentResult.Saved, is AdjustmentResult.AlreadySaved -> LedgerActionResult.Success
                AdjustmentResult.CustomerUnavailable -> LedgerActionResult.Unavailable
                AdjustmentResult.InvalidAmount -> LedgerActionResult.Invalid(setOf(LedgerProblem.AmountInvalid))
            }
        }
    }

    /**
     * [date] / [time] are the day (and optional time) the money was really received; null date = today. The date
     * rules re-run here, so a past date is stored as a historical payment and a future date is refused.
     */
    suspend fun receivePayment(
        customerId: Long,
        amountText: String,
        note: String,
        requestId: String,
        date: LocalDate? = null,
        time: LocalTime? = null,
        now: Long = System.currentTimeMillis(),
        zone: ZoneId = ZoneId.systemDefault()
    ): PaymentOutcome {
        val check = HistoricalRules.payment(amountText, note, date ?: com.hisabbook.app.domain.Backdating.today(now, zone), time, now, zone)
        val amount = check.amountMinor
        val timing = check.timing
        if (!check.isValid || amount == null || timing == null) return PaymentOutcome.Invalid(check.problems)
        return try {
            when (val r = dao.addPayment(customerId, amount, check.description, requestId, now, timing)) {
                is PaymentResult.Saved -> PaymentOutcome.Saved(r.balanceAfterMinor)
                is PaymentResult.AlreadySaved -> PaymentOutcome.Saved(null)
                PaymentResult.CustomerUnavailable -> PaymentOutcome.Unavailable
                PaymentResult.InvalidAmount -> PaymentOutcome.Invalid(setOf(LedgerProblem.AmountInvalid))
                PaymentResult.InvalidDate -> PaymentOutcome.Invalid(setOf(LedgerProblem.DateInFuture))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            PaymentOutcome.Failed
        }
    }

    /** "Add Previous Udhaar": an old debt at its original date. Not a sale, no bill, no stock. */
    suspend fun addPreviousUdhaar(
        customerId: Long, amountText: String, description: String, memo: String,
        date: LocalDate?, time: LocalTime?, requestId: String,
        now: Long = System.currentTimeMillis(), zone: ZoneId = ZoneId.systemDefault()
    ): HistoricalOutcome {
        val check = HistoricalRules.previousUdhaar(amountText, description, memo, date, time, now, zone)
        return saveHistorical(check) { amount, timing ->
            dao.addPreviousUdhaar(customerId, amount, check.description, check.memo, timing, requestId)
        }
    }

    /** An opening balance (existing outstanding amount) for an existing customer, effective on [date]. */
    suspend fun addOpeningBalance(
        customerId: Long, amountText: String, description: String, date: LocalDate?, requestId: String,
        now: Long = System.currentTimeMillis(), zone: ZoneId = ZoneId.systemDefault()
    ): HistoricalOutcome {
        val check = HistoricalRules.opening(amountText, description, date, now, zone)
        return saveHistorical(check) { amount, timing ->
            dao.addOpeningBalance(customerId, amount, check.description, timing, requestId)
        }
    }

    /** True when the same customer already has an un-reversed entry of this type, amount and business day. */
    suspend fun similarExists(customerId: Long, type: LedgerType, amountMinor: Long, timing: EntryTiming): Boolean =
        try { dao.similarExists(customerId, type, amountMinor, timing.businessDate) }
        catch (e: CancellationException) { throw e }
        catch (e: Exception) { false }

    private suspend fun saveHistorical(
        check: HistoricalCheck, write: suspend (Long, EntryTiming) -> HistoricalEntryResult
    ): HistoricalOutcome {
        val amount = check.amountMinor
        val timing = check.timing
        if (!check.isValid || amount == null || timing == null) return HistoricalOutcome.Invalid(check.problems)
        return try {
            when (val r = write(amount, timing)) {
                is HistoricalEntryResult.Saved -> HistoricalOutcome.Saved(r.balanceAfterMinor)
                is HistoricalEntryResult.AlreadySaved -> HistoricalOutcome.Saved(null)
                HistoricalEntryResult.CustomerUnavailable -> HistoricalOutcome.Unavailable
                HistoricalEntryResult.InvalidAmount -> HistoricalOutcome.Invalid(setOf(LedgerProblem.AmountInvalid))
                HistoricalEntryResult.InvalidDate -> HistoricalOutcome.Invalid(setOf(LedgerProblem.DateInFuture))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            HistoricalOutcome.Failed
        }
    }

    suspend fun reverseSale(saleId: Long, reason: String): LedgerActionResult {
        val check = LedgerValidation.reason(reason)
        if (!check.isValid) return LedgerActionResult.Invalid(check.problems)
        return guarded { dao.reverseSale(saleId, check.reason).toAction() }
    }

    suspend fun reverseEntry(entryId: Long, reason: String): LedgerActionResult {
        val check = LedgerValidation.reason(reason)
        if (!check.isValid) return LedgerActionResult.Invalid(check.problems)
        return guarded { dao.reverseEntry(entryId, check.reason).toAction() }
    }

    private fun ReversalResult.toAction(): LedgerActionResult = when (this) {
        ReversalResult.Reversed -> LedgerActionResult.Success
        ReversalResult.AlreadyReversed -> LedgerActionResult.AlreadyDone
        ReversalResult.NotFound, ReversalResult.NotReversible -> LedgerActionResult.Unavailable
    }

    private suspend fun guarded(block: suspend () -> LedgerActionResult): LedgerActionResult = try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        LedgerActionResult.Failed
    }
}
