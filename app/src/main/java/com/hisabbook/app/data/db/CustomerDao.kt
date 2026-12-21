package com.hisabbook.app.data.db

import android.content.ContentValues
import android.database.Cursor
import com.hisabbook.app.domain.EntryTiming
import com.hisabbook.app.ui.onboarding.OnboardingValidation
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.mapLatest

/** Outcome of asking to permanently delete a customer. Only a customer without any financial history can go. */
sealed interface CustomerDeleteResult {
    data object Deleted : CustomerDeleteResult
    data object NotFound : CustomerDeleteResult
    /** The database refused or failed; the transaction rolled back and nothing changed. */
    data object Failed : CustomerDeleteResult
    /** Ledger rows or bills exist: deleting would erase financial history. Archive instead. */
    data class Restricted(val ledgerEntries: Int, val bills: Int, val balanceMinor: Long) : CustomerDeleteResult
}

@Singleton
class CustomerDao @Inject constructor(private val db: HisabDatabase) {

    @OptIn(ExperimentalCoroutinesApi::class)
    fun observeList(query: String, filter: CustomerFilter, sort: CustomerSort): Flow<List<CustomerSummary>> =
        db.changes.mapLatest { list(query, filter, sort) }

    @OptIn(ExperimentalCoroutinesApi::class)
    fun observeProfile(id: Long): Flow<CustomerProfile?> = db.changes.mapLatest { getProfile(id) }

    suspend fun list(query: String, filter: CustomerFilter, sort: CustomerSort): List<CustomerSummary> =
        db.read { sql ->
            val args = mutableListOf<String>()
            val where = StringBuilder(if (filter == CustomerFilter.Archived) "c.archived = 1" else "c.archived = 0")
            val q = query.trim()
            if (q.isNotEmpty()) {
                where.append(" AND (c.name LIKE ? ESCAPE '\\'")
                args += "%" + escapeLike(q) + "%"
                val phoneDigits = OnboardingValidation.normalizePhone(q).removePrefix("+")
                if (phoneDigits.isNotEmpty()) {
                    where.append(" OR c.phone LIKE ? ESCAPE '\\'")
                    args += "%" + escapeLike(phoneDigits) + "%"
                }
                where.append(")")
            }
            val having = when (filter) {
                CustomerFilter.Outstanding -> "HAVING balance > 0"
                CustomerFilter.Zero -> "HAVING balance = 0"
                else -> ""
            }
            val order = when (sort) {
                CustomerSort.Name -> "c.name COLLATE NOCASE ASC"
                CustomerSort.Balance -> "balance DESC, c.name COLLATE NOCASE ASC"
            }
            val sqlText = """
                SELECT c.id, c.name, c.phone, c.address, c.notes, c.opening_balance_minor,
                       c.archived, c.created_at, c.updated_at,
                       COALESCE(SUM(l.amount_minor), 0) AS balance,
                       COUNT(l.id) AS entry_count,
                       MAX(CASE WHEN l.type IN ('SALE', 'PREVIOUS') AND l.reversed = 0 THEN l.effective_time END) AS last_udhaar
                FROM customers c
                LEFT JOIN v_ledger_effective l ON l.customer_id = c.id
                WHERE $where
                GROUP BY c.id
                $having
                ORDER BY $order
            """.trimIndent()
            sql.rawQuery(sqlText, args.toTypedArray()).use { c ->
                val out = ArrayList<CustomerSummary>(c.count)
                while (c.moveToNext()) out += CustomerSummary(c.toCustomer(), c.lng("balance"), c.cLongOrNull("last_udhaar"), c.lng("entry_count").toInt())
                out
            }
        }

    suspend fun getCustomer(id: Long): CustomerEntity? = db.read { sql ->
        sql.query("customers", null, "id = ?", arrayOf(id.toString()), null, null, null).use { c ->
            if (c.moveToFirst()) c.toCustomer() else null
        }
    }

    suspend fun getProfile(id: Long): CustomerProfile? {
        val customer = getCustomer(id) ?: return null
        return db.read { sql ->
            val (lastUdhaar, lastPayment) = sql.rawQuery(ReportsSql.CUSTOMER_LAST_DATES, arrayOf(id.toString())).use { d ->
                d.moveToFirst()
                (if (d.isNull(0)) null else d.getLong(0)) to (if (d.isNull(1)) null else d.getLong(1))
            }
            sql.rawQuery(
                LedgerSql.SELECT_PROFILE_TOTALS,
                arrayOf(id.toString())
            ).use { c ->
                c.moveToFirst()
                CustomerProfile(
                    customer = customer,
                    balanceMinor = c.getLong(0),
                    totalCreditSalesMinor = c.getLong(1),
                    totalPaymentsMinor = c.getLong(2),
                    transactionCount = c.getInt(3),
                    lastTransactionTime = if (c.isNull(4)) null else c.getLong(4),
                    lastUdhaarTime = lastUdhaar,
                    lastPaymentTime = lastPayment,
                    ledgerEntryCount = c.getInt(5)
                )
            }
        }
    }

    /** True when another customer already uses this (normalized) phone number. */
    suspend fun phoneExists(phone: String, excludeId: Long): Boolean = db.read { sql ->
        sql.rawQuery(
            "SELECT 1 FROM customers WHERE phone = ? AND id != ? LIMIT 1",
            arrayOf(phone, excludeId.toString())
        ).use { it.moveToFirst() }
    }

    /**
     * Customer row and its opening-balance ledger entry are written in ONE transaction.
     * [openingTiming] is the effective date of an existing balance the customer brings along (it can be in the
     * past); null = effective now. The customer's own `created_at` stays the real moment the customer was added.
     */
    suspend fun insert(customer: CustomerEntity, openingTiming: EntryTiming? = null): Long = db.transaction { sql ->
        val id = sql.insertOrThrow("customers", null, customer.toValues())
        if (customer.openingBalanceMinor > 0) {
            val t = openingTiming ?: EntryTiming.live(customer.createdAt)
            require(t.effectiveMillis <= t.enteredAt) { "opening balance cannot be dated in the future" }
            val entry = ContentValues().apply {
                put("customer_id", id)
                put("type", LedgerType.OPENING.name)
                put("amount_minor", customer.openingBalanceMinor)
                put("entry_time", t.effectiveMillis)
                put("created_at", t.enteredAt)
                put("is_historical", if (t.historical) 1 else 0)
                put("time_known", if (t.timeKnown) 1 else 0)
                put("tz_id", t.tzId)
                put("business_date", t.businessDate)
            }
            sql.insertOrThrow("customer_ledger", null, entry)
        }
        id
    }

    /** Opening balance is intentionally not editable: it would rewrite history. */
    suspend fun updateDetails(id: Long, name: String, phone: String?, address: String?, notes: String?, now: Long) {
        db.transaction { sql ->
            val v = ContentValues().apply {
                put("name", name)
                put("phone", phone)
                put("address", address)
                put("notes", notes)
                put("updated_at", now)
            }
            sql.update("customers", v, "id = ?", arrayOf(id.toString()))
        }
    }

    suspend fun setArchived(id: Long, archived: Boolean, now: Long) {
        db.transaction { sql ->
            val v = ContentValues().apply {
                put("archived", if (archived) 1 else 0)
                put("updated_at", now)
            }
            sql.update("customers", v, "id = ?", arrayOf(id.toString()))
        }
    }

    /**
     * Permanent delete, allowed ONLY when nothing financial depends on the customer: no ledger row (opening balance
     * included) and no bill. Checked and deleted in ONE transaction; SQLite's own FOREIGN KEY ... RESTRICT and the
     * append-only ledger triggers would refuse it anyway, this just reports WHY instead of failing with an exception.
     */
    suspend fun deleteIfUnused(id: Long): CustomerDeleteResult = db.transaction { sql ->
        val exists = sql.rawQuery("SELECT 1 FROM customers WHERE id = ?", arrayOf(id.toString())).use { it.moveToFirst() }
        if (!exists) return@transaction CustomerDeleteResult.NotFound
        val (entries, balance) = sql.rawQuery(
            "SELECT COUNT(*), COALESCE(SUM(amount_minor), 0) FROM customer_ledger WHERE customer_id = ?", arrayOf(id.toString())
        ).use { c -> c.moveToFirst(); c.getInt(0) to c.getLong(1) }
        val bills = sql.rawQuery("SELECT COUNT(*) FROM sales WHERE customer_id = ?", arrayOf(id.toString()))
            .use { c -> c.moveToFirst(); c.getInt(0) }
        if (entries > 0 || bills > 0) return@transaction CustomerDeleteResult.Restricted(entries, bills, balance)
        sql.delete("customers", "id = ?", arrayOf(id.toString()))
        CustomerDeleteResult.Deleted
    }

    private fun escapeLike(s: String) = s.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_")

    private fun CustomerEntity.toValues() = ContentValues().apply {
        put("name", name)
        put("phone", phone)
        put("address", address)
        put("notes", notes)
        put("opening_balance_minor", openingBalanceMinor)
        put("archived", if (archived) 1 else 0)
        put("created_at", createdAt)
        put("updated_at", updatedAt)
    }

    private fun Cursor.toCustomer() = CustomerEntity(
        id = lng("id"),
        name = str("name"),
        phone = strOrNull("phone"),
        address = strOrNull("address"),
        notes = strOrNull("notes"),
        openingBalanceMinor = lng("opening_balance_minor"),
        archived = lng("archived") == 1L,
        createdAt = lng("created_at"),
        updatedAt = lng("updated_at")
    )

    private fun Cursor.str(name: String): String = getString(getColumnIndexOrThrow(name))
    private fun Cursor.strOrNull(name: String): String? =
        getColumnIndexOrThrow(name).let { if (isNull(it)) null else getString(it) }
    private fun Cursor.lng(name: String): Long = getLong(getColumnIndexOrThrow(name))
}
