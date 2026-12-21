package com.hisabbook.app.data.db

import android.content.ContentValues
import com.hisabbook.app.domain.DateRange
import com.hisabbook.app.domain.EntryTiming
import com.hisabbook.app.domain.ExpenseCategoryTotal
import com.hisabbook.app.domain.ExpenseRecord
import com.hisabbook.app.domain.ExpenseStatus
import com.hisabbook.app.domain.ExpenseSummary
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.mapLatest

sealed interface AddExpenseResult {
    data class Saved(val id: Long) : AddExpenseResult
    /** The same form was submitted twice (same request id): exactly one expense exists. */
    data class AlreadySaved(val id: Long) : AddExpenseResult
}

sealed interface VoidExpenseResult {
    data object Voided : VoidExpenseResult
    data object AlreadyVoided : VoidExpenseResult
    data object NotFound : VoidExpenseResult
    data object ReasonRequired : VoidExpenseResult
}

/** Expenses: write side (add, void) and the lists the Expenses screen shows. SQL is [ReportsSql] text, checked in SQLite. */
@Singleton
class ExpenseDao @Inject constructor(private val db: HisabDatabase) {

    @OptIn(ExperimentalCoroutinesApi::class)
    fun observeList(range: DateRange, limit: Int = 500): Flow<List<ExpenseRecord>> =
        db.changes.mapLatest { list(range, limit) }

    @OptIn(ExperimentalCoroutinesApi::class)
    fun observeSummary(range: DateRange): Flow<ExpenseSummary> = db.changes.mapLatest { summary(range) }

    @OptIn(ExperimentalCoroutinesApi::class)
    fun observeCategories(range: DateRange): Flow<List<ExpenseCategoryTotal>> =
        db.changes.mapLatest { categories(range) }

    suspend fun list(range: DateRange, limit: Int = 500, offset: Int = 0): List<ExpenseRecord> = db.read { sql ->
        sql.rawQuery(ReportsSql.bound(ReportsSql.EXPENSE_LIST, range, limit, offset), null).use { c ->
            val out = ArrayList<ExpenseRecord>(c.count)
            while (c.moveToNext()) {
                out += ExpenseRecord(
                    id = c.cLong("id"), category = c.cStr("category"), description = c.cStrOrNull("description"),
                    amountMinor = c.cLong("amount_minor"), time = c.cLong("expense_time"),
                    status = if (c.cStr("status") == "VOIDED") ExpenseStatus.Voided else ExpenseStatus.Active,
                    voidReason = c.cStrOrNull("void_reason"), voidedAt = c.cLongOrNull("voided_at"),
                    createdAt = c.cLong("created_at")
                )
            }
            out
        }
    }

    suspend fun summary(range: DateRange): ExpenseSummary = db.read { sql ->
        val (count, total) = sql.rawQuery(ReportsSql.bound(ReportsSql.EXPENSE_SUMMARY, range), null).use { c ->
            c.moveToFirst(); c.getInt(0) to c.getLong(1)
        }
        val (vCount, vTotal) = sql.rawQuery(ReportsSql.bound(ReportsSql.EXPENSE_VOIDED, range), null).use { c ->
            c.moveToFirst(); c.getInt(0) to c.getLong(1)
        }
        val all = sql.rawQuery(ReportsSql.EXPENSE_RECORD_COUNT, null).use { c -> c.moveToFirst(); c.getInt(0) }
        ExpenseSummary(count, total, vCount, vTotal, all)
    }

    suspend fun categories(range: DateRange): List<ExpenseCategoryTotal> = db.read { sql ->
        sql.rawQuery(ReportsSql.bound(ReportsSql.EXPENSE_BY_CATEGORY, range), null).use { c ->
            val out = ArrayList<ExpenseCategoryTotal>(c.count)
            while (c.moveToNext()) out += ExpenseCategoryTotal(c.getString(0), c.getInt(1), c.getLong(2))
            out
        }
    }

    /** Categories used before, most recent first: offered as quick choices on the form (never invented). */
    suspend fun recentCategories(limit: Int = 8): List<String> = db.read { sql ->
        sql.rawQuery(
            "SELECT category FROM expenses GROUP BY category COLLATE NOCASE ORDER BY MAX(id) DESC LIMIT $limit", null
        ).use { c ->
            val out = ArrayList<String>(c.count)
            while (c.moveToNext()) out += c.getString(0)
            out
        }
    }

    /** One transaction; idempotent through the unique [requestId], so a double tap or a retry stores one expense. */
    suspend fun add(
        requestId: String, category: String, description: String?, amountMinor: Long, timing: EntryTiming
    ): AddExpenseResult = db.transaction { sql ->
        sql.rawQuery("SELECT id FROM expenses WHERE request_id = ?", arrayOf(requestId)).use { c ->
            if (c.moveToFirst()) return@transaction AddExpenseResult.AlreadySaved(c.getLong(0))
        }
        val currency = sql.rawQuery("SELECT currency_code FROM shop ORDER BY id ASC LIMIT 1", null).use {
            if (it.moveToFirst()) it.getString(0) else "PKR"
        }
        val v = ContentValues().apply {
            put("request_id", requestId)
            put("category", category)
            if (description.isNullOrBlank()) putNull("description") else put("description", description)
            put("amount_minor", amountMinor)
            put("currency_code", currency)
            put("expense_time", timing.effectiveMillis)
            put("business_date", timing.businessDate)
            put("tz_id", timing.tzId)
            put("time_known", if (timing.timeKnown) 1 else 0)
            put("is_historical", if (timing.historical) 1 else 0)
            put("status", "ACTIVE")
            put("created_at", timing.enteredAt)
        }
        AddExpenseResult.Saved(sql.insertOrThrow("expenses", null, v))
    }

    /** Voids a posted expense (never deletes it): reason required, original row kept, totals exclude it from now on. */
    suspend fun void(id: Long, reason: String, now: Long = System.currentTimeMillis()): VoidExpenseResult =
        db.transaction { sql ->
            if (reason.isBlank()) return@transaction VoidExpenseResult.ReasonRequired
            val status = sql.rawQuery("SELECT status FROM expenses WHERE id = ?", arrayOf(id.toString())).use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            } ?: return@transaction VoidExpenseResult.NotFound
            if (status == "VOIDED") return@transaction VoidExpenseResult.AlreadyVoided
            val v = ContentValues().apply {
                put("status", "VOIDED")
                put("void_reason", reason.trim())
                put("voided_at", now)
            }
            sql.update("expenses", v, "id = ? AND status = 'ACTIVE'", arrayOf(id.toString()))
            VoidExpenseResult.Voided
        }
}
