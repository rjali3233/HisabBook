package com.hisabbook.app.data.db

/**
 * Schema v7: backdated transaction entry. Android-free so the DDL can be exercised in SQLite outside the app.
 *
 * Nothing existing is rewritten or deleted. Every change is additive:
 *  - customer_ledger and sales get columns that record the BUSINESS date details next to the existing time column
 *    (`entry_time` / `sale_time` keep meaning "the business moment") and the real ENTRY timestamp (`created_at`).
 *    Rows written before v7 keep NULL / defaults; readers fall back to the old time column, so no old row is touched.
 *  - Ledger rows stay append-only (v5 triggers). "Last updated" is therefore derived, not stored: the latest of
 *    entry, date correction (v6 audit log) and reversal. See v_ledger_effective.
 *  - New type PREVIOUS (an old udhaar entered later) needs no schema change: `type` is free text.
 *  - Views are recreated because SQLite expands `SELECT l.*` when a view is created; without that the new columns
 *    would not appear in them.
 *  - Two BEFORE INSERT triggers refuse impossible rows inside SQLite itself (zero/negative amounts of the wrong sign,
 *    a business date that is later than the moment the row is written), so a UI bug cannot store them.
 *  - The `sales_guard_update` trigger is recreated so the new sale columns are immutable as well.
 */
object BackdatedSchema {

    private val SALE_FIELDS_UNCHANGED = listOf(
        "request_id", "bill_number", "currency_code", "sale_time", "subtotal_minor", "item_discount_minor",
        "bill_discount_minor", "total_minor", "paid_minor", "remaining_minor", "note", "created_at",
        "is_historical", "time_known", "tz_id", "business_date"
    ).joinToString(" OR ") { "NEW.$it IS NOT OLD.$it" }

    val statements: List<String> = listOf(
        """DROP VIEW v_ledger_effective""",
        """DROP VIEW v_sales_effective""",
        """DROP TRIGGER sales_guard_update""",

        // Ledger: when it was really recorded, whether it is a backdated entry, and how to show its time.
        """ALTER TABLE customer_ledger ADD COLUMN created_at INTEGER""",
        """ALTER TABLE customer_ledger ADD COLUMN is_historical INTEGER NOT NULL DEFAULT 0""",
        """ALTER TABLE customer_ledger ADD COLUMN time_known INTEGER NOT NULL DEFAULT 1""",
        """ALTER TABLE customer_ledger ADD COLUMN tz_id TEXT""",
        """ALTER TABLE customer_ledger ADD COLUMN business_date TEXT""",
        """ALTER TABLE customer_ledger ADD COLUMN memo TEXT""",

        // Bills: sale_time is already the business moment and created_at already the entry moment (v4).
        """ALTER TABLE sales ADD COLUMN is_historical INTEGER NOT NULL DEFAULT 0""",
        """ALTER TABLE sales ADD COLUMN time_known INTEGER NOT NULL DEFAULT 1""",
        """ALTER TABLE sales ADD COLUMN tz_id TEXT""",
        """ALTER TABLE sales ADD COLUMN business_date TEXT""",

        """CREATE INDEX index_customer_ledger_business ON customer_ledger(customer_id, business_date)""",

        """CREATE TRIGGER sales_guard_update BEFORE UPDATE ON sales
           WHEN OLD.status = 'REVERSED' OR NEW.status != 'REVERSED' OR NEW.id != OLD.id
                OR NEW.customer_id IS NOT OLD.customer_id OR $SALE_FIELDS_UNCHANGED
           BEGIN SELECT RAISE(ABORT, 'bills are immutable; only a one-time reversal is allowed'); END""",

        // A previous udhaar or opening balance is a positive debt; a payment is negative; times are real moments;
        // a business date can never be later than the moment the row is written.
        """CREATE TRIGGER customer_ledger_check_insert BEFORE INSERT ON customer_ledger
           WHEN (NEW.type IN ('PREVIOUS', 'OPENING') AND NEW.amount_minor <= 0)
                OR (NEW.type = 'PAYMENT' AND NEW.amount_minor >= 0)
                OR NEW.entry_time <= 0
                OR NEW.is_historical NOT IN (0, 1) OR NEW.time_known NOT IN (0, 1)
                OR (NEW.created_at IS NOT NULL AND NEW.entry_time > NEW.created_at)
                OR (NEW.type = 'PREVIOUS' AND (NEW.created_at IS NULL OR NEW.sale_id IS NOT NULL))
           BEGIN SELECT RAISE(ABORT, 'invalid ledger entry'); END""",
        """CREATE TRIGGER sales_check_insert BEFORE INSERT ON sales
           WHEN NEW.sale_time <= 0 OR NEW.sale_time > NEW.created_at
                OR NEW.is_historical NOT IN (0, 1) OR NEW.time_known NOT IN (0, 1)
           BEGIN SELECT RAISE(ABORT, 'invalid bill date'); END""",

        // Effective view of sales: same as v6 plus the new columns (recreated so s.* includes them).
        """CREATE VIEW v_sales_effective AS
           SELECT s.*,
                  COALESCE((SELECT c.new_time FROM date_corrections c
                            WHERE c.target_type = 'SALE' AND c.target_id = s.id
                            ORDER BY c.id DESC LIMIT 1), s.sale_time) AS effective_time
           FROM sales s""",

        // Effective view of the ledger: v6 columns, plus entered_at (real entry moment; the old time for pre-v7
        // rows) and last_updated_at (latest of entry, date correction, reversal).
        """CREATE VIEW v_ledger_effective AS
           SELECT l.*,
                  CASE
                      WHEN l.type = 'SALE' AND l.sale_id IS NOT NULL THEN
                          COALESCE((SELECT c.new_time FROM date_corrections c
                                    WHERE c.target_type = 'SALE' AND c.target_id = l.sale_id
                                    ORDER BY c.id DESC LIMIT 1), l.entry_time)
                      ELSE
                          COALESCE((SELECT c.new_time FROM date_corrections c
                                    WHERE c.target_type = 'LEDGER' AND c.target_id = l.id
                                    ORDER BY c.id DESC LIMIT 1), l.entry_time)
                  END AS effective_time,
                  EXISTS(SELECT 1 FROM customer_ledger r WHERE r.reverses_id = l.id) AS reversed,
                  COALESCE(l.created_at, l.entry_time) AS entered_at,
                  MAX(
                      COALESCE(l.created_at, l.entry_time),
                      COALESCE((SELECT MAX(c.corrected_at) FROM date_corrections c
                                WHERE (l.type = 'SALE' AND l.sale_id IS NOT NULL
                                       AND c.target_type = 'SALE' AND c.target_id = l.sale_id)
                                   OR ((l.type != 'SALE' OR l.sale_id IS NULL)
                                       AND c.target_type = 'LEDGER' AND c.target_id = l.id)), 0),
                      COALESCE((SELECT COALESCE(r.created_at, r.entry_time) FROM customer_ledger r
                                WHERE r.reverses_id = l.id), 0)
                  ) AS last_updated_at
           FROM customer_ledger l"""
    )
}

/** SQL added with backdated entry; constants so the exact text is run against a real SQLite in tests. */
object BackdatedSql {

    /**
     * Soft duplicate check for the confirmation dialog: an un-reversed entry of the same customer and type with the
     * same amount and business day. Args: customer id, type, amount_minor, business_date.
     */
    const val FIND_SIMILAR =
        """SELECT l.id FROM v_ledger_effective l
           WHERE l.customer_id = ? AND l.type = ? AND l.amount_minor = ? AND l.business_date = ? AND l.reversed = 0
           LIMIT 1"""

    /** Entries recorded today for a day in the past, i.e. the backdated ones, newest entry first. Arg: customer id. */
    const val HISTORICAL_ENTRIES =
        """SELECT id, type, amount_minor, effective_time, entered_at, last_updated_at, business_date
           FROM v_ledger_effective
           WHERE customer_id = ? AND is_historical = 1
           ORDER BY entered_at DESC, id DESC"""
}
