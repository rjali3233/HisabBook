package com.hisabbook.app.data.db

/**
 * Schema v6 (Stage 10). Android-free so the DDL can be exercised in SQLite outside the app.
 *
 * Date corrections never edit history. `sales` and `customer_ledger` are protected by triggers (v5), so a
 * corrected business date is a NEW row in `date_corrections`; the original `sale_time` / `entry_time` /
 * `created_at` values stay exactly as they were written.
 *
 *  - date_corrections: append-only audit log (old date, new date, reason, when the correction was made).
 *  - v_sales_effective: every sale with `effective_time` = latest correction, else the original sale_time.
 *  - v_ledger_effective: every ledger row with `effective_time` and `reversed`. A credit-sale ledger row takes
 *    the effective time of its bill (so correcting the bill moves the ledger row too); payments and
 *    adjustments carry their own corrections.
 *
 * All reports, the dashboard and the customer date features read these views, never the raw time columns.
 *
 * Performance note: because a bill's date can be corrected, "in range" is decided on `effective_time`, which is
 * computed per row (an indexed lookup into date_corrections). An index on the raw time columns therefore cannot
 * serve the range filter, so none is added. Range queries scan `sales` / `customer_ledger` and aggregate inside
 * SQLite without loading rows into memory; tools/reports_sql_check.py measures this on 20,000 bills.
 */
object ReportsSchema {
    val statements: List<String> = listOf(
        """CREATE TABLE date_corrections (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            target_type TEXT NOT NULL,
            target_id INTEGER NOT NULL,
            old_time INTEGER NOT NULL,
            new_time INTEGER NOT NULL,
            reason TEXT,
            corrected_at INTEGER NOT NULL,
            CHECK (target_type IN ('SALE', 'LEDGER')),
            CHECK (new_time > 0),
            CHECK (new_time != old_time)
        )""",
        "CREATE INDEX index_date_corrections_target ON date_corrections(target_type, target_id, id)",
        """CREATE TRIGGER date_corrections_no_update BEFORE UPDATE ON date_corrections
           BEGIN SELECT RAISE(ABORT, 'date corrections are append-only'); END""",
        """CREATE TRIGGER date_corrections_no_delete BEFORE DELETE ON date_corrections
           BEGIN SELECT RAISE(ABORT, 'date corrections are append-only'); END""",

        """CREATE VIEW v_sales_effective AS
           SELECT s.*,
                  COALESCE((SELECT c.new_time FROM date_corrections c
                            WHERE c.target_type = 'SALE' AND c.target_id = s.id
                            ORDER BY c.id DESC LIMIT 1), s.sale_time) AS effective_time
           FROM sales s""",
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
                  EXISTS(SELECT 1 FROM customer_ledger r WHERE r.reverses_id = l.id) AS reversed
           FROM customer_ledger l"""
    )
}
