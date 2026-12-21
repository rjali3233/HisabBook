package com.hisabbook.app.data.db

/**
 * Schema v5 (Stage 7). Android-free so the DDL and the SQL below can be exercised outside the app.
 *
 * Adds the links that make corrections traceable and enforces, inside SQLite itself, that history is never edited:
 *  - customer_ledger.reverses_id: a REVERSAL entry points at the entry it cancels; unique, so an entry can be
 *    reversed only once even if two taps race.
 *  - customer_ledger.request_id: random id created when an adjustment form opens; unique, so a double tap or retry
 *    stores one adjustment.
 *  - Triggers: ledger rows, bill items and stock movements can be neither updated nor deleted; a bill can only be
 *    changed by moving its status to REVERSED (once), and bills cannot be deleted.
 */
object LedgerSchema {

    private val SALE_FIELDS_UNCHANGED = listOf(
        "request_id", "bill_number", "currency_code", "sale_time", "subtotal_minor", "item_discount_minor",
        "bill_discount_minor", "total_minor", "paid_minor", "remaining_minor", "note", "created_at"
    ).joinToString(" OR ") { "NEW.$it IS NOT OLD.$it" }

    val statements: List<String> = listOf(
        "ALTER TABLE customer_ledger ADD COLUMN reverses_id INTEGER REFERENCES customer_ledger(id) ON DELETE RESTRICT",
        "ALTER TABLE customer_ledger ADD COLUMN request_id TEXT",
        "CREATE UNIQUE INDEX index_customer_ledger_reverses ON customer_ledger(reverses_id) WHERE reverses_id IS NOT NULL",
        "CREATE UNIQUE INDEX index_customer_ledger_request ON customer_ledger(request_id) WHERE request_id IS NOT NULL",
        "CREATE INDEX index_customer_ledger_sale ON customer_ledger(sale_id)",

        """CREATE TRIGGER customer_ledger_no_update BEFORE UPDATE ON customer_ledger
           BEGIN SELECT RAISE(ABORT, 'ledger entries are append-only'); END""",
        """CREATE TRIGGER customer_ledger_no_delete BEFORE DELETE ON customer_ledger
           BEGIN SELECT RAISE(ABORT, 'ledger entries are append-only'); END""",

        """CREATE TRIGGER sale_items_no_update BEFORE UPDATE ON sale_items
           BEGIN SELECT RAISE(ABORT, 'bill items are immutable'); END""",
        """CREATE TRIGGER sale_items_no_delete BEFORE DELETE ON sale_items
           BEGIN SELECT RAISE(ABORT, 'bill items are immutable'); END""",

        """CREATE TRIGGER stock_movements_no_update BEFORE UPDATE ON stock_movements
           BEGIN SELECT RAISE(ABORT, 'stock movements are append-only'); END""",
        """CREATE TRIGGER stock_movements_no_delete BEFORE DELETE ON stock_movements
           BEGIN SELECT RAISE(ABORT, 'stock movements are append-only'); END""",

        """CREATE TRIGGER sales_no_delete BEFORE DELETE ON sales
           BEGIN SELECT RAISE(ABORT, 'bills cannot be deleted, reverse them instead'); END""",
        """CREATE TRIGGER sales_guard_update BEFORE UPDATE ON sales
           WHEN OLD.status = 'REVERSED' OR NEW.status != 'REVERSED' OR NEW.id != OLD.id
                OR NEW.customer_id IS NOT OLD.customer_id OR $SALE_FIELDS_UNCHANGED
           BEGIN SELECT RAISE(ABORT, 'bills are immutable; only a one-time reversal is allowed'); END"""
    )
}

/** SQL used by [LedgerDao]; constants so the exact same text can be run against a real SQLite in tests. */
object LedgerSql {

    const val SELECT_SALE_FOR_REVERSAL =
        "SELECT id, status, customer_id FROM sales WHERE id = ?"

    const val SELECT_SALE_LEDGER_ENTRY =
        "SELECT id, customer_id, amount_minor FROM customer_ledger WHERE sale_id = ? AND type = 'SALE'"

    const val SELECT_SALE_STOCK_MOVEMENTS =
        "SELECT product_id, quantity_milli, unit_id FROM stock_movements WHERE sale_id = ? AND type = 'SALE'"

    const val MARK_SALE_REVERSED =
        "UPDATE sales SET status = 'REVERSED' WHERE id = ? AND status != 'REVERSED'"

    const val SELECT_ENTRY_FOR_REVERSAL =
        "SELECT id, customer_id, type, amount_minor, sale_id FROM customer_ledger WHERE id = ?"

    const val ENTRY_ALREADY_REVERSED =
        "SELECT 1 FROM customer_ledger WHERE reverses_id = ? LIMIT 1"

    const val SELECT_ADJUSTMENT_BY_REQUEST =
        "SELECT id FROM customer_ledger WHERE request_id = ?"

    /** Current balance: every entry of the customer, opening balance included. */
    const val SELECT_CUSTOMER_BALANCE =
        "SELECT COALESCE(SUM(amount_minor), 0) FROM customer_ledger WHERE customer_id = ?"

    /** Stage 11: payment receipt number = how many payments exist up to and including this one (never edited or deleted). */
    const val COUNT_PAYMENTS_UPTO =
        "SELECT COUNT(*) FROM customer_ledger WHERE type = 'PAYMENT' AND id <= ?"

    const val SELECT_ENTRY_CUSTOMER =
        "SELECT customer_id FROM customer_ledger WHERE id = ? AND type = 'PAYMENT'"

    const val SELECT_CUSTOMER_ACTIVE =
        "SELECT 1 FROM customers WHERE id = ? AND archived = 0"

    /**
     * Whole ledger of one customer, oldest first, with the bill number and whether a reversal cancels the entry.
     * Stage 10: dates come from v_ledger_effective, so a corrected business date is what the ledger, the
     * statement and the running balance order use. The column keeps the name entry_time for the mapper.
     */
    const val SELECT_LEDGER =
        """SELECT l.id, l.customer_id, l.type, l.amount_minor, l.effective_time AS entry_time, l.note, l.sale_id,
                  l.reverses_id, s.bill_number, l.reversed AS reversed,
                  l.created_at, l.is_historical, l.time_known, l.business_date, l.memo, l.last_updated_at
           FROM v_ledger_effective l
           LEFT JOIN sales s ON s.id = l.sale_id
           WHERE l.customer_id = ?
           ORDER BY l.effective_time ASC, CASE WHEN l.type = 'OPENING' THEN 0 ELSE 1 END ASC, l.id ASC"""

    /**
     * Profile totals. A reversed credit sale or payment no longer counts as a sale or payment, so the totals shown
     * on the profile always agree with the balance: balance = opening + credit sales - payments + adjustments
     * (+ reversals of those, which cancel exactly the entries excluded here).
     */
    const val SELECT_PROFILE_TOTALS =
        """SELECT COALESCE(SUM(amount_minor), 0),
                  COALESCE(SUM(CASE WHEN type = 'SALE' AND NOT EXISTS
                      (SELECT 1 FROM customer_ledger r WHERE r.reverses_id = customer_ledger.id)
                      THEN amount_minor ELSE 0 END), 0),
                  COALESCE(SUM(CASE WHEN type = 'PAYMENT' AND NOT EXISTS
                      (SELECT 1 FROM customer_ledger r WHERE r.reverses_id = customer_ledger.id)
                      THEN -amount_minor ELSE 0 END), 0),
                  COALESCE(SUM(CASE WHEN type != 'OPENING' THEN 1 ELSE 0 END), 0),
                  (SELECT MAX(e.effective_time) FROM v_ledger_effective e
                   WHERE e.customer_id = customer_ledger.customer_id AND e.type != 'OPENING'),
                  COUNT(*)
           FROM customer_ledger WHERE customer_id = ?"""
}
