package com.hisabbook.app.data.db

import android.content.ContentValues
import android.database.sqlite.SQLiteDatabase
import com.hisabbook.app.domain.EntryTiming
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.mapLatest

sealed interface AdjustmentResult {
    data class Saved(val entryId: Long) : AdjustmentResult
    /** The same form submission was already stored (double tap, retry). Nothing was written again. */
    data class AlreadySaved(val entryId: Long) : AdjustmentResult
    /** Missing or archived customer. */
    data object CustomerUnavailable : AdjustmentResult
    data object InvalidAmount : AdjustmentResult
}

sealed interface PaymentResult {
    /** [balanceAfterMinor] is the customer's balance right after this payment (negative = paid in advance). */
    data class Saved(val entryId: Long, val balanceAfterMinor: Long) : PaymentResult
    /** The same form submission was already stored (double tap, retry). Nothing was written again. */
    data class AlreadySaved(val entryId: Long) : PaymentResult
    /** Missing or archived customer. */
    data object CustomerUnavailable : PaymentResult
    data object InvalidAmount : PaymentResult
    /** The business date is in the future (or unusable). Nothing was written. */
    data object InvalidDate : PaymentResult
}

sealed interface HistoricalEntryResult {
    /** [balanceAfterMinor] is the customer's total balance after the entry; a backdated entry changes the total by exactly its amount. */
    data class Saved(val entryId: Long, val balanceAfterMinor: Long) : HistoricalEntryResult
    /** The same form submission was already stored (double tap, retry). Nothing was written again. */
    data class AlreadySaved(val entryId: Long) : HistoricalEntryResult
    data object CustomerUnavailable : HistoricalEntryResult
    data object InvalidAmount : HistoricalEntryResult
    /** The business date is later than the moment of entry; refused here as well as in the form. */
    data object InvalidDate : HistoricalEntryResult
}

sealed interface ReversalResult {
    data object Reversed : ReversalResult
    data object AlreadyReversed : ReversalResult
    data object NotFound : ReversalResult
    /** Only credit sales and payments can be reversed. */
    data object NotReversible : ReversalResult
}

/**
 * Stage 7 writes and reads for the customer ledger. History is never edited: an adjustment adds an ADJUSTMENT
 * entry, a reversal adds a REVERSAL entry that points at the entry it cancels. SQLite triggers (see
 * [LedgerSchema]) enforce this even if a bug tried to update or delete a row.
 */
@Singleton
class LedgerDao @Inject constructor(private val db: HisabDatabase) {

    @OptIn(ExperimentalCoroutinesApi::class)
    fun observeLedger(customerId: Long): Flow<List<LedgerEntryEntity>> =
        db.changes.mapLatest { getLedger(customerId) }

    /** Oldest first. Running balances are computed in [com.hisabbook.app.domain.LedgerMath]. */
    suspend fun getLedger(customerId: Long): List<LedgerEntryEntity> = db.read { sql ->
        sql.rawQuery(LedgerSql.SELECT_LEDGER, arrayOf(customerId.toString())).use { c ->
            val out = ArrayList<LedgerEntryEntity>(c.count)
            while (c.moveToNext()) {
                out += LedgerEntryEntity(
                    id = c.cLong("id"),
                    customerId = c.cLong("customer_id"),
                    type = runCatching { LedgerType.valueOf(c.cStr("type")) }.getOrDefault(LedgerType.ADJUSTMENT),
                    amountMinor = c.cLong("amount_minor"),
                    entryTime = c.cLong("entry_time"),
                    note = c.cStrOrNull("note"),
                    billNumber = c.cLongOrNull("bill_number"),
                    saleId = c.cLongOrNull("sale_id"),
                    reversesId = c.cLongOrNull("reverses_id"),
                    reversed = c.cInt("reversed") == 1,
                    createdAt = c.cLongOrNull("created_at"),
                    historical = c.cInt("is_historical") == 1,
                    timeKnown = c.cInt("time_known") == 1,
                    businessDate = c.cStrOrNull("business_date"),
                    memo = c.cStrOrNull("memo"),
                    lastUpdatedAt = c.cLongOrNull("last_updated_at")
                )
            }
            out
        }
    }

    /** Stage 11: running number of this payment among all payments (1 = the first ever). */
    suspend fun paymentSequence(entryId: Long): Long = db.read { sql ->
        sql.rawQuery(LedgerSql.COUNT_PAYMENTS_UPTO, arrayOf(entryId.toString())).use { c ->
            if (c.moveToFirst()) c.getLong(0) else 0L
        }
    }

    /** Stage 11: the customer a PAYMENT entry belongs to, null when [entryId] is not a payment. */
    suspend fun paymentCustomerId(entryId: Long): Long? = db.read { sql ->
        sql.rawQuery(LedgerSql.SELECT_ENTRY_CUSTOMER, arrayOf(entryId.toString())).use { c ->
            if (c.moveToFirst()) c.getLong(0) else null
        }
    }

    /**
     * Adds a manual correction to the customer's balance. [signedAmountMinor] > 0 raises what the customer owes,
     * < 0 lowers it. [requestId] makes the call idempotent.
     */
    suspend fun addAdjustment(
        customerId: Long,
        signedAmountMinor: Long,
        note: String,
        requestId: String,
        now: Long = System.currentTimeMillis()
    ): AdjustmentResult {
        if (signedAmountMinor == 0L) return AdjustmentResult.InvalidAmount
        return db.transaction { sql ->
            sql.rawQuery(LedgerSql.SELECT_ADJUSTMENT_BY_REQUEST, arrayOf(requestId)).use { c ->
                if (c.moveToFirst()) return@transaction AdjustmentResult.AlreadySaved(c.getLong(0))
            }
            val active = sql.rawQuery(LedgerSql.SELECT_CUSTOMER_ACTIVE, arrayOf(customerId.toString()))
                .use { it.moveToFirst() }
            if (!active) return@transaction AdjustmentResult.CustomerUnavailable

            val v = ContentValues().apply {
                put("customer_id", customerId)
                put("type", LedgerType.ADJUSTMENT.name)
                put("amount_minor", signedAmountMinor)
                putTiming(EntryTiming.live(now))
                put("note", note)
                put("request_id", requestId)
            }
            AdjustmentResult.Saved(sql.insertOrThrow("customer_ledger", null, v))
        }
    }

    /**
     * Records money received from a customer: a PAYMENT entry with a NEGATIVE amount, so the balance goes down.
     * [paymentMinor] is the positive amount received. [requestId] makes the call idempotent (it shares the unique
     * request index with adjustments, so ids must be random per form, which they are).
     */
    suspend fun addPayment(
        customerId: Long,
        paymentMinor: Long,
        note: String?,
        requestId: String,
        now: Long = System.currentTimeMillis(),
        /** When the payment really happened. Null = right now. A past date records a historical payment. */
        timing: EntryTiming? = null
    ): PaymentResult {
        if (paymentMinor <= 0L) return PaymentResult.InvalidAmount
        val moment = timing ?: EntryTiming.live(now)
        if (moment.effectiveMillis <= 0L || moment.effectiveMillis > now) return PaymentResult.InvalidDate
        return db.transaction { sql ->
            sql.rawQuery(LedgerSql.SELECT_ADJUSTMENT_BY_REQUEST, arrayOf(requestId)).use { c ->
                if (c.moveToFirst()) return@transaction PaymentResult.AlreadySaved(c.getLong(0))
            }
            val active = sql.rawQuery(LedgerSql.SELECT_CUSTOMER_ACTIVE, arrayOf(customerId.toString()))
                .use { it.moveToFirst() }
            if (!active) return@transaction PaymentResult.CustomerUnavailable

            val v = ContentValues().apply {
                put("customer_id", customerId)
                put("type", LedgerType.PAYMENT.name)
                put("amount_minor", Math.negateExact(paymentMinor))
                putTiming(moment)
                if (note.isNullOrBlank()) putNull("note") else put("note", note)
                put("request_id", requestId)
            }
            val id = sql.insertOrThrow("customer_ledger", null, v)
            val balance = sql.rawQuery(LedgerSql.SELECT_CUSTOMER_BALANCE, arrayOf(customerId.toString()))
                .use { it.moveToFirst(); it.getLong(0) }
            PaymentResult.Saved(id, balance)
        }
    }

    /**
     * "Add Previous Udhaar": records an old debt at its original date. It is a ledger entry of type PREVIOUS only:
     * no bill, no products, no stock movement and no sale revenue, because no sale happened today. The business
     * moment is [timing]; the real entry moment is [timing].enteredAt (written to `created_at`).
     */
    suspend fun addPreviousUdhaar(
        customerId: Long,
        amountMinor: Long,
        description: String?,
        memo: String?,
        timing: EntryTiming,
        requestId: String
    ): HistoricalEntryResult =
        addDebtEntry(customerId, LedgerType.PREVIOUS, amountMinor, description, memo, timing, requestId)

    /**
     * Adds an opening balance (an existing outstanding amount) at its effective date, for an existing customer.
     * A new OPENING ledger entry is appended; earlier entries and the customer row are not touched.
     */
    suspend fun addOpeningBalance(
        customerId: Long,
        amountMinor: Long,
        description: String?,
        timing: EntryTiming,
        requestId: String
    ): HistoricalEntryResult =
        addDebtEntry(customerId, LedgerType.OPENING, amountMinor, description, null, timing, requestId)

    private suspend fun addDebtEntry(
        customerId: Long, type: LedgerType, amountMinor: Long, description: String?, memo: String?,
        timing: EntryTiming, requestId: String
    ): HistoricalEntryResult {
        if (amountMinor <= 0L) return HistoricalEntryResult.InvalidAmount
        if (timing.effectiveMillis <= 0L || timing.effectiveMillis > timing.enteredAt) return HistoricalEntryResult.InvalidDate
        return db.transaction { sql ->
            sql.rawQuery(LedgerSql.SELECT_ADJUSTMENT_BY_REQUEST, arrayOf(requestId)).use { c ->
                if (c.moveToFirst()) return@transaction HistoricalEntryResult.AlreadySaved(c.getLong(0))
            }
            val active = sql.rawQuery(LedgerSql.SELECT_CUSTOMER_ACTIVE, arrayOf(customerId.toString()))
                .use { it.moveToFirst() }
            if (!active) return@transaction HistoricalEntryResult.CustomerUnavailable

            val v = ContentValues().apply {
                put("customer_id", customerId)
                put("type", type.name)
                put("amount_minor", amountMinor)
                putTiming(timing)
                if (description.isNullOrBlank()) putNull("note") else put("note", description)
                if (memo.isNullOrBlank()) putNull("memo") else put("memo", memo)
                put("request_id", requestId)
            }
            val id = sql.insertOrThrow("customer_ledger", null, v)
            val balance = sql.rawQuery(LedgerSql.SELECT_CUSTOMER_BALANCE, arrayOf(customerId.toString()))
                .use { it.moveToFirst(); it.getLong(0) }
            HistoricalEntryResult.Saved(id, balance)
        }
    }

    /** True when an un-reversed entry of the same customer, type, amount and business day already exists. */
    suspend fun similarExists(customerId: Long, type: LedgerType, amountMinor: Long, businessDate: String): Boolean =
        db.read { sql ->
            sql.rawQuery(
                BackdatedSql.FIND_SIMILAR,
                arrayOf(customerId.toString(), type.name, amountMinor.toString(), businessDate)
            ).use { it.moveToFirst() }
        }

    /**
     * Reverses a whole bill in ONE transaction: the bill is marked REVERSED, the customer's credit entry is
     * cancelled by a REVERSAL entry, and every stock movement of the sale is returned with a SALE_REVERSAL
     * movement. Repeating the call (double tap) changes nothing and reports [ReversalResult.AlreadyReversed].
     */
    suspend fun reverseSale(saleId: Long, reason: String, now: Long = System.currentTimeMillis()): ReversalResult =
        db.transaction { sql -> reverseSaleIn(sql, saleId, reason, now) }

    /**
     * Reverses one ledger entry: a credit sale (the whole bill is reversed) or a payment (a REVERSAL entry
     * restores the debt). Stage 9 payment records must be marked reversed in the same transaction when they
     * add their own table.
     */
    suspend fun reverseEntry(entryId: Long, reason: String, now: Long = System.currentTimeMillis()): ReversalResult =
        db.transaction { sql ->
            val e = sql.rawQuery(LedgerSql.SELECT_ENTRY_FOR_REVERSAL, arrayOf(entryId.toString())).use { c ->
                if (!c.moveToFirst()) return@transaction ReversalResult.NotFound
                EntryRef(c.getLong(0), c.getLong(1), c.getString(2), c.getLong(3), if (c.isNull(4)) null else c.getLong(4))
            }
            when {
                e.type == LedgerType.SALE.name && e.saleId != null -> reverseSaleIn(sql, e.saleId, reason, now)
                e.type == LedgerType.PAYMENT.name -> {
                    val done = sql.rawQuery(LedgerSql.ENTRY_ALREADY_REVERSED, arrayOf(entryId.toString()))
                        .use { it.moveToFirst() }
                    if (done) return@transaction ReversalResult.AlreadyReversed
                    insertReversal(sql, e, reason, now)
                    ReversalResult.Reversed
                }
                else -> ReversalResult.NotReversible
            }
        }

    private class EntryRef(val id: Long, val customerId: Long, val type: String, val amountMinor: Long, val saleId: Long?)

    private fun reverseSaleIn(sql: SQLiteDatabase, saleId: Long, reason: String, now: Long): ReversalResult {
        val status = sql.rawQuery(LedgerSql.SELECT_SALE_FOR_REVERSAL, arrayOf(saleId.toString())).use { c ->
            if (!c.moveToFirst()) return ReversalResult.NotFound
            c.getString(1)
        }
        if (status == "REVERSED") return ReversalResult.AlreadyReversed

        // 1. The credit the bill put on the customer's account (absent for cash bills and fully paid bills).
        val credit = sql.rawQuery(LedgerSql.SELECT_SALE_LEDGER_ENTRY, arrayOf(saleId.toString())).use { c ->
            if (c.moveToFirst()) EntryRef(c.getLong(0), c.getLong(1), LedgerType.SALE.name, c.getLong(2), saleId) else null
        }
        if (credit != null) insertReversal(sql, credit, reason, now)

        // 2. Put tracked stock back.
        sql.rawQuery(LedgerSql.SELECT_SALE_STOCK_MOVEMENTS, arrayOf(saleId.toString())).use { c ->
            while (c.moveToNext()) {
                val v = ContentValues().apply {
                    put("product_id", c.getLong(0))
                    put("type", "SALE_REVERSAL")
                    put("quantity_milli", Math.negateExact(c.getLong(1)))
                    put("unit_id", c.getLong(2))
                    put("movement_time", now)
                    put("sale_id", saleId)
                    put("note", reason)
                    put("created_at", now)
                }
                sql.insertOrThrow("stock_movements", null, v)
            }
        }

        // 3. Mark the bill. The trigger allows exactly this one change, once.
        sql.execSQL(LedgerSql.MARK_SALE_REVERSED, arrayOf<Any>(saleId))
        return ReversalResult.Reversed
    }

    private fun insertReversal(sql: SQLiteDatabase, original: EntryRef, reason: String, now: Long) {
        val v = ContentValues().apply {
            put("customer_id", original.customerId)
            put("type", LedgerType.REVERSAL.name)
            put("amount_minor", Math.negateExact(original.amountMinor))
            putTiming(EntryTiming.live(now))
            put("note", reason)
            if (original.saleId == null) putNull("sale_id") else put("sale_id", original.saleId)
            put("reverses_id", original.id)
        }
        sql.insertOrThrow("customer_ledger", null, v)
    }

    /** Writes the business moment, the real entry moment and the display details of one ledger row. */
    private fun ContentValues.putTiming(t: EntryTiming) {
        put("entry_time", t.effectiveMillis)
        put("created_at", t.enteredAt)
        put("is_historical", if (t.historical) 1 else 0)
        put("time_known", if (t.timeKnown) 1 else 0)
        put("tz_id", t.tzId)
        put("business_date", t.businessDate)
    }
}
