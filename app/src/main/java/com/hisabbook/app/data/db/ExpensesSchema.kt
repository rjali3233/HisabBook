package com.hisabbook.app.data.db

/**
 * Schema v8: expenses, and a reversal link for manual stock movements. Android-free so the DDL can be run in SQLite
 * outside the app (tools/audit_fix_sql_check.py). Purely additive: no existing row is changed, nothing is dropped.
 *
 *  - expenses: one row per posted expense. `expense_time` is the BUSINESS moment (what reports filter on),
 *    `created_at` the real moment it was typed in. A posted expense is never deleted or edited: SQLite itself refuses
 *    both, and the only allowed change is ACTIVE -> VOIDED once, with a reason and the time of the void.
 *  - stock_movements.reverses_id: a MOVEMENT_REVERSAL row points at the manual movement it cancels; unique, so a
 *    movement can be reversed only once even if two taps race. Movements themselves stay append-only.
 */
object ExpensesSchema {

    private val EXPENSE_FIELDS_UNCHANGED = listOf(
        "request_id", "category", "description", "amount_minor", "currency_code", "expense_time", "business_date",
        "tz_id", "time_known", "is_historical", "created_at"
    ).joinToString(" OR ") { "NEW.$it IS NOT OLD.$it" }

    val statements: List<String> = listOf(
        """CREATE TABLE expenses (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            request_id TEXT NOT NULL,
            category TEXT NOT NULL,
            description TEXT,
            amount_minor INTEGER NOT NULL,
            currency_code TEXT NOT NULL,
            expense_time INTEGER NOT NULL,
            business_date TEXT NOT NULL,
            tz_id TEXT NOT NULL,
            time_known INTEGER NOT NULL DEFAULT 1,
            is_historical INTEGER NOT NULL DEFAULT 0,
            status TEXT NOT NULL DEFAULT 'ACTIVE',
            void_reason TEXT,
            voided_at INTEGER,
            created_at INTEGER NOT NULL,
            CHECK (amount_minor > 0),
            CHECK (expense_time > 0),
            CHECK (length(trim(category)) > 0),
            CHECK (status IN ('ACTIVE', 'VOIDED')),
            CHECK ((status = 'VOIDED') = (void_reason IS NOT NULL AND voided_at IS NOT NULL)),
            CHECK (void_reason IS NULL OR length(trim(void_reason)) > 0)
        )""",
        "CREATE UNIQUE INDEX index_expenses_request ON expenses(request_id)",
        "CREATE INDEX index_expenses_time ON expenses(expense_time)",
        """CREATE TRIGGER expenses_no_delete BEFORE DELETE ON expenses
           BEGIN SELECT RAISE(ABORT, 'expenses cannot be deleted, void them instead'); END""",
        """CREATE TRIGGER expenses_guard_update BEFORE UPDATE ON expenses
           WHEN OLD.status = 'VOIDED' OR NEW.status != 'VOIDED' OR NEW.id != OLD.id OR $EXPENSE_FIELDS_UNCHANGED
           BEGIN SELECT RAISE(ABORT, 'expenses are immutable; only a one-time void is allowed'); END""",
        """CREATE TRIGGER expenses_no_future BEFORE INSERT ON expenses
           WHEN NEW.expense_time > NEW.created_at
           BEGIN SELECT RAISE(ABORT, 'an expense cannot be dated in the future'); END""",

        "ALTER TABLE stock_movements ADD COLUMN reverses_id INTEGER REFERENCES stock_movements(id) ON DELETE RESTRICT",
        "CREATE UNIQUE INDEX index_stock_movements_reverses ON stock_movements(reverses_id) WHERE reverses_id IS NOT NULL"
    )
}
