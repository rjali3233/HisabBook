package com.hisabbook.app.data.db

import com.hisabbook.app.domain.DateRange

/**
 * SQL for the dashboard and reports (Stage 10). Android-free constants so the exact same text is run against a
 * real SQLite in tools/reports_sql_check.py.
 *
 * Accounting rules every query follows:
 *  - Sales = bills that are not REVERSED, dated by their EFFECTIVE time (v_sales_effective).
 *  - Cash sale = sales.paid_minor (taken at the counter). Credit sale = sales.remaining_minor.
 *  - Payment received = a PAYMENT ledger row that no REVERSAL cancels. Payments are never sales revenue.
 *  - Outstanding = sum of the customer ledger per customer, positive balances only.
 *  - Last udhaar = latest effective time of a SALE ledger row that is not reversed. A payment never moves it.
 *
 * Ranges are half-open [from, to) in epoch millis. They are inserted as Long literals through [bound]; a Long
 * can only contain digits, so this is not an injection risk.
 */
object ReportsSql {

    const val FROM = "{FROM}"
    const val TO = "{TO}"

    fun bound(sql: String, range: DateRange, limit: Int = 0, offset: Int = 0): String =
        sql.replace(FROM, (range.fromMillis ?: 0L).toString())
            .replace(TO, (range.toExclusiveMillis ?: Long.MAX_VALUE).toString())
            .replace("{LIMIT}", limit.toString())
            .replace("{OFFSET}", offset.toString())

    /** count, total, cash(paid at sale), credit(remaining), discounts, gross(before discounts). */
    const val SALES_SUMMARY =
        """SELECT COUNT(*), COALESCE(SUM(total_minor), 0), COALESCE(SUM(paid_minor), 0),
                  COALESCE(SUM(remaining_minor), 0), COALESCE(SUM(item_discount_minor + bill_discount_minor), 0),
                  COALESCE(SUM(subtotal_minor), 0)
           FROM v_sales_effective
           WHERE status != 'REVERSED' AND effective_time >= {FROM} AND effective_time < {TO}"""

    /** Reversed bills of the period; they are excluded from every sales figure and shown separately. */
    const val REVERSED_SALES =
        """SELECT COUNT(*), COALESCE(SUM(total_minor), 0)
           FROM v_sales_effective
           WHERE status = 'REVERSED' AND effective_time >= {FROM} AND effective_time < {TO}"""

    /** count, total of payments received (positive). */
    const val PAYMENTS_SUMMARY =
        """SELECT COUNT(*), COALESCE(SUM(-amount_minor), 0)
           FROM v_ledger_effective
           WHERE type = 'PAYMENT' AND reversed = 0 AND effective_time >= {FROM} AND effective_time < {TO}"""


    /** Payments of the range that a reversal cancelled: shown next to the total, never counted in it. */
    const val PAYMENTS_REVERSED =
        """SELECT COUNT(*), COALESCE(SUM(-amount_minor), 0)
           FROM v_ledger_effective
           WHERE type = 'PAYMENT' AND reversed = 1 AND effective_time >= {FROM} AND effective_time < {TO}"""

    // ---- Expenses (schema v8). Dated by expense_time = the business moment of the expense, never created_at. ----
    /** count and total of ACTIVE expenses of the range; voided ones are excluded. */
    const val EXPENSE_SUMMARY =
        """SELECT COUNT(*), COALESCE(SUM(amount_minor), 0)
           FROM expenses
           WHERE status = 'ACTIVE' AND expense_time >= {FROM} AND expense_time < {TO}"""

    const val EXPENSE_VOIDED =
        """SELECT COUNT(*), COALESCE(SUM(amount_minor), 0)
           FROM expenses
           WHERE status = 'VOIDED' AND expense_time >= {FROM} AND expense_time < {TO}"""

    /** Any expense record at all (active or voided): "Not tracked yet" is shown only while this is 0. */
    const val EXPENSE_RECORD_COUNT = "SELECT COUNT(*) FROM expenses"

    const val EXPENSE_BY_CATEGORY =
        """SELECT category, COUNT(*), SUM(amount_minor)
           FROM expenses
           WHERE status = 'ACTIVE' AND expense_time >= {FROM} AND expense_time < {TO}
           GROUP BY category COLLATE NOCASE
           ORDER BY SUM(amount_minor) DESC, category COLLATE NOCASE ASC"""

    /** Expense list of the range, newest first, voided ones included (marked) so the audit trail stays visible. */
    const val EXPENSE_LIST =
        """SELECT id, category, description, amount_minor, expense_time, status, void_reason, voided_at, created_at
           FROM expenses
           WHERE expense_time >= {FROM} AND expense_time < {TO}
           ORDER BY expense_time DESC, id DESC
           LIMIT {LIMIT} OFFSET {OFFSET}"""

    /** Rows for the sales trends: time, total, cash, credit. Folded into day/week/month buckets in Kotlin. */
    const val SALES_POINTS =
        """SELECT effective_time, total_minor, paid_minor, remaining_minor
           FROM v_sales_effective
           WHERE status != 'REVERSED' AND effective_time >= {FROM} AND effective_time < {TO}
           ORDER BY effective_time ASC"""

    const val PAYMENT_POINTS =
        """SELECT effective_time, -amount_minor
           FROM v_ledger_effective
           WHERE type = 'PAYMENT' AND reversed = 0 AND effective_time >= {FROM} AND effective_time < {TO}
           ORDER BY effective_time ASC"""

    /** customers with a positive balance, their total. Archived customers still owe money, so they count. */
    const val OUTSTANDING_TOTALS =
        """SELECT COUNT(*), COALESCE(SUM(balance), 0)
           FROM (SELECT SUM(amount_minor) AS balance FROM customer_ledger
                 GROUP BY customer_id HAVING SUM(amount_minor) > 0)"""

    /** Active customers whose balance is exactly zero (no ledger rows counts as zero). */
    const val ZERO_BALANCE_CUSTOMERS =
        """SELECT COUNT(*) FROM customers c
           WHERE c.archived = 0
             AND COALESCE((SELECT SUM(l.amount_minor) FROM customer_ledger l WHERE l.customer_id = c.id), 0) = 0"""

    const val ACTIVE_CUSTOMER_COUNT = "SELECT COUNT(*) FROM customers WHERE archived = 0"

    /** Highest outstanding first; only positive balances. */
    const val TOP_OUTSTANDING =
        """SELECT c.id, c.name, c.phone, b.balance,
                  (SELECT MAX(e.effective_time) FROM v_ledger_effective e
                   WHERE e.customer_id = c.id AND e.type IN ('SALE', 'PREVIOUS') AND e.reversed = 0) AS last_udhaar
           FROM customers c
           JOIN (SELECT customer_id, SUM(amount_minor) AS balance FROM customer_ledger
                 GROUP BY customer_id HAVING SUM(amount_minor) > 0) b ON b.customer_id = c.id
           ORDER BY b.balance DESC, c.name COLLATE NOCASE ASC
           LIMIT {LIMIT} OFFSET {OFFSET}"""

    /**
     * One row per customer who had a credit sale or a payment in the range. Credit sales, payments and the
     * transaction count follow the range; balance, last udhaar and last payment are always "now".
     */
    const val CUSTOMER_REPORT =
        """SELECT c.id, c.name, c.phone, c.archived,
                  COALESCE(SUM(l.amount_minor), 0) AS balance,
                  COALESCE(SUM(CASE WHEN l.type = 'SALE' AND l.reversed = 0
                                     AND l.effective_time >= {FROM} AND l.effective_time < {TO}
                                    THEN l.amount_minor END), 0) AS credit_sales,
                  COALESCE(SUM(CASE WHEN l.type = 'PAYMENT' AND l.reversed = 0
                                     AND l.effective_time >= {FROM} AND l.effective_time < {TO}
                                    THEN -l.amount_minor END), 0) AS payments,
                  SUM(CASE WHEN l.type IN ('SALE', 'PAYMENT') AND l.reversed = 0
                            AND l.effective_time >= {FROM} AND l.effective_time < {TO} THEN 1 ELSE 0 END) AS tx_count,
                  MAX(CASE WHEN l.type IN ('SALE', 'PREVIOUS') AND l.reversed = 0 THEN l.effective_time END) AS last_udhaar,
                  MAX(CASE WHEN l.type = 'PAYMENT' AND l.reversed = 0 THEN l.effective_time END) AS last_payment
           FROM customers c
           JOIN v_ledger_effective l ON l.customer_id = c.id
           GROUP BY c.id
           HAVING credit_sales > 0 OR payments > 0
           ORDER BY credit_sales DESC, payments DESC, c.name COLLATE NOCASE ASC
           LIMIT {LIMIT} OFFSET {OFFSET}"""

    /**
     * Product sales, one row per product AND quantity unit. The product name is the SALE-TIME snapshot (sale_items.product_name)
     * of the newest sale in the group (SQLite returns the bare column of the row that holds MAX(effective_time)), so a later
     * rename or archive of the product never rewrites history. Units are merged in Kotlin only when they are
     * compatible (kg with g), never in SQL, so incompatible units can never be added together.
     * net_minor is the line amount after item discounts; whole-bill discounts are not allocated to lines.
     */
    const val PRODUCT_SALES =
        """SELECT si.product_id, si.product_name AS product_name,
                  u.id AS u_id, u.code AS u_code, u.name AS u_name, u.symbol AS u_symbol, u.dimension AS u_dimension,
                  u.to_base AS u_to_base, u.builtin AS u_builtin, u.sort_order AS u_sort_order,
                  u.created_at AS u_created_at,
                  SUM(si.qty_milli) AS qty_milli, SUM(si.net_minor) AS net_minor,
                  SUM(si.cost_minor) AS cost_minor, COUNT(*) AS lines,
                  SUM(CASE WHEN si.cost_minor IS NOT NULL THEN 1 ELSE 0 END) AS costed_lines,
                  MAX(s.effective_time) AS last_sold
           FROM sale_items si
           JOIN v_sales_effective s ON s.id = si.sale_id
           JOIN units u ON u.id = si.qty_unit_id
           WHERE s.status != 'REVERSED' AND s.effective_time >= {FROM} AND s.effective_time < {TO}
           GROUP BY si.product_id, si.qty_unit_id
           ORDER BY net_minor DESC, si.product_name COLLATE NOCASE ASC"""

    // ---- Report EXPORT (read-only). Record-level rows behind the report totals; the same effective-date range rule. ----

    /**
     * Every bill of the range, oldest first, reversed ones included (status REVERSED) so the audit trail is visible.
     * The export totals exclude REVERSED rows exactly like [SALES_SUMMARY]. Walk-in cash sales have no customer.
     */
    const val SALES_DETAIL =
        """SELECT s.bill_number AS bill_number, s.effective_time AS event_time, c.name AS customer_name,
                  s.total_minor AS total_minor, s.paid_minor AS paid_minor, s.remaining_minor AS remaining_minor,
                  s.item_discount_minor + s.bill_discount_minor AS discount_minor, s.status AS status, s.note AS note
           FROM v_sales_effective s LEFT JOIN customers c ON c.id = s.customer_id
           WHERE s.effective_time >= {FROM} AND s.effective_time < {TO}
           ORDER BY s.effective_time ASC, s.id ASC
           LIMIT {LIMIT} OFFSET {OFFSET}"""

    /** Every payment of the range, oldest first, reversed ones included (reversed = 1). Amount is positive. */
    const val PAYMENTS_DETAIL =
        """SELECT l.id AS id, l.effective_time AS event_time, c.name AS customer_name,
                  -l.amount_minor AS amount_minor, l.reversed AS reversed, l.note AS note
           FROM v_ledger_effective l JOIN customers c ON c.id = l.customer_id
           WHERE l.type = 'PAYMENT' AND l.effective_time >= {FROM} AND l.effective_time < {TO}
           ORDER BY l.effective_time ASC, l.id ASC
           LIMIT {LIMIT} OFFSET {OFFSET}"""

    /** line count, lines with a recorded cost, total recorded cost - for gross profit and its completeness. */
    const val COST_COVERAGE =
        """SELECT COUNT(*), COALESCE(SUM(CASE WHEN si.cost_minor IS NOT NULL THEN 1 ELSE 0 END), 0),
                  COALESCE(SUM(si.cost_minor), 0)
           FROM sale_items si JOIN v_sales_effective s ON s.id = si.sale_id
           WHERE s.status != 'REVERSED' AND s.effective_time >= {FROM} AND s.effective_time < {TO}"""

    const val ACTIVE_PRODUCT_COUNT = "SELECT COUNT(*) FROM products WHERE archived = 0"

    /**
     * Every business event newest first: bills, payments received, manual adjustments, previous udhaar. A reversed bill or
     * payment stays in the list with status REVERSED. Paginated with LIMIT/OFFSET.
     */
    const val TRANSACTIONS =
        """SELECT 'SALE' AS kind, s.id AS ref_id, s.customer_id AS customer_id, c.name AS customer_name,
                  s.effective_time AS event_time, s.total_minor AS amount_minor, s.status AS status,
                  s.bill_number AS bill_number, s.remaining_minor AS remaining_minor, s.paid_minor AS paid_minor
           FROM v_sales_effective s LEFT JOIN customers c ON c.id = s.customer_id
           UNION ALL
           SELECT 'PAYMENT', l.id, l.customer_id, c.name, l.effective_time, -l.amount_minor,
                  CASE WHEN l.reversed = 1 THEN 'REVERSED' ELSE 'OK' END, NULL, 0, 0
           FROM v_ledger_effective l JOIN customers c ON c.id = l.customer_id WHERE l.type = 'PAYMENT'
           UNION ALL
           SELECT 'ADJUSTMENT', l.id, l.customer_id, c.name, l.effective_time, l.amount_minor,
                  CASE WHEN l.reversed = 1 THEN 'REVERSED' ELSE 'OK' END, NULL, 0, 0
           FROM v_ledger_effective l JOIN customers c ON c.id = l.customer_id WHERE l.type = 'ADJUSTMENT'
           UNION ALL
           SELECT 'PREVIOUS', l.id, l.customer_id, c.name, l.effective_time, l.amount_minor,
                  CASE WHEN l.reversed = 1 THEN 'REVERSED' ELSE 'OK' END, NULL, 0, 0
           FROM v_ledger_effective l JOIN customers c ON c.id = l.customer_id WHERE l.type = 'PREVIOUS'
           ORDER BY event_time DESC, kind ASC, ref_id DESC
           LIMIT {LIMIT} OFFSET {OFFSET}"""

    const val TRANSACTION_COUNT =
        """SELECT (SELECT COUNT(*) FROM sales)
                + (SELECT COUNT(*) FROM customer_ledger WHERE type IN ('PAYMENT', 'ADJUSTMENT', 'PREVIOUS'))"""

    /** Last udhaar and last payment of one customer (args: customer id). */
    const val CUSTOMER_LAST_DATES =
        """SELECT MAX(CASE WHEN type IN ('SALE', 'PREVIOUS') AND reversed = 0 THEN effective_time END),
                  MAX(CASE WHEN type = 'PAYMENT' AND reversed = 0 THEN effective_time END)
           FROM v_ledger_effective WHERE customer_id = ?"""

    // ---- Date correction (args in the DAO) ----
    const val SALE_FOR_CORRECTION = "SELECT status, effective_time FROM v_sales_effective WHERE id = ?"
    const val LEDGER_FOR_CORRECTION =
        "SELECT type, effective_time, reversed FROM v_ledger_effective WHERE id = ?"
}
