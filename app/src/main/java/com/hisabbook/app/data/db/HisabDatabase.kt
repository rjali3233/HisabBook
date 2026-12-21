package com.hisabbook.app.data.db

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.withContext

/** One schema change step. Add a new entry to [MIGRATIONS] and bump [VERSION] for every schema change. */
class Migration(val from: Int, val to: Int, val statements: List<String>)

/**
 * Plain Android SQLite database (Room could not be resolved by the Code on the Go build).
 * Same rules as planned for Room: foreign keys on, explicit migrations, all multi-table writes in [transaction].
 * A fresh install creates version 1 and then runs every migration, so fresh and upgraded databases are identical.
 */
class HisabDatabase(context: Context) : SQLiteOpenHelper(context, NAME, null, VERSION) {

    /** Incremented after every committed write; DAOs use it to re-emit Flows. */
    val changes = MutableStateFlow(0L)

    override fun onConfigure(db: SQLiteDatabase) {
        super.onConfigure(db)
        db.setForeignKeyConstraintsEnabled(true)
    }

    override fun onCreate(db: SQLiteDatabase) {
        SCHEMA_V1.forEach(db::execSQL)
        applyMigrations(db, 1, VERSION)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        applyMigrations(db, oldVersion, newVersion)
    }

    override fun onDowngrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        throw IllegalStateException("Database is newer ($oldVersion) than this app ($newVersion). Refusing to open.")
    }

    private fun applyMigrations(db: SQLiteDatabase, from: Int, to: Int) {
        MIGRATIONS
            .filter { it.from >= from && it.to <= to }
            .sortedBy { it.from }
            .forEach { m -> m.statements.forEach(db::execSQL) }
    }

    /** Runs [block] atomically on the IO dispatcher; rolls back if it throws. */
    suspend fun <T> transaction(block: (SQLiteDatabase) -> T): T {
        val result = withContext(Dispatchers.IO) {
            val db = writableDatabase
            db.beginTransaction()
            try {
                val r = block(db)
                db.setTransactionSuccessful()
                r
            } finally {
                db.endTransaction()
            }
        }
        changes.value = changes.value + 1
        return result
    }

    suspend fun <T> read(block: (SQLiteDatabase) -> T): T =
        withContext(Dispatchers.IO) { block(readableDatabase) }

    companion object {
        const val NAME = "hisabbook.db"
        const val VERSION = 8

        private val SCHEMA_V1 = listOf(
            """CREATE TABLE shop (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                name TEXT NOT NULL,
                phone TEXT,
                currency_code TEXT NOT NULL DEFAULT 'PKR',
                created_at INTEGER NOT NULL,
                updated_at INTEGER NOT NULL
            )""",
            """CREATE TABLE app_settings (
                key TEXT PRIMARY KEY NOT NULL,
                value TEXT NOT NULL
            )"""
        )

        val MIGRATIONS: List<Migration> = listOf(
            // v2 (Stage 3): customers and their append-only ledger.
            // amount_minor is signed: positive = customer owes more, negative = customer paid/credited.
            Migration(
                1, 2, listOf(
                    """CREATE TABLE customers (
                        id INTEGER PRIMARY KEY AUTOINCREMENT,
                        name TEXT NOT NULL,
                        phone TEXT,
                        address TEXT,
                        notes TEXT,
                        opening_balance_minor INTEGER NOT NULL DEFAULT 0,
                        archived INTEGER NOT NULL DEFAULT 0,
                        created_at INTEGER NOT NULL,
                        updated_at INTEGER NOT NULL
                    )""",
                    "CREATE INDEX index_customers_name ON customers(name COLLATE NOCASE)",
                    "CREATE INDEX index_customers_phone ON customers(phone)",
                    """CREATE TABLE customer_ledger (
                        id INTEGER PRIMARY KEY AUTOINCREMENT,
                        customer_id INTEGER NOT NULL,
                        type TEXT NOT NULL,
                        amount_minor INTEGER NOT NULL,
                        entry_time INTEGER NOT NULL,
                        note TEXT,
                        FOREIGN KEY(customer_id) REFERENCES customers(id) ON DELETE RESTRICT
                    )""",
                    "CREATE INDEX index_customer_ledger_customer ON customer_ledger(customer_id, entry_time)"
                )
            ),
            // v3 (Stage 4): units, categories, products and the append-only price history.
            // Built-in units are generated from BuiltInUnits so the code and the database cannot drift apart.
            Migration(
                2, 3, listOf(
                    """CREATE TABLE units (
                        id INTEGER PRIMARY KEY AUTOINCREMENT,
                        code TEXT,
                        name TEXT NOT NULL,
                        symbol TEXT NOT NULL,
                        dimension TEXT NOT NULL,
                        to_base INTEGER NOT NULL,
                        builtin INTEGER NOT NULL DEFAULT 0,
                        sort_order INTEGER NOT NULL DEFAULT 0,
                        created_at INTEGER NOT NULL
                    )""",
                    "CREATE UNIQUE INDEX index_units_name ON units(name COLLATE NOCASE)",
                    "CREATE UNIQUE INDEX index_units_code ON units(code) WHERE code IS NOT NULL"
                ) + BuiltInUnits.insertStatements() + listOf(
                    """CREATE TABLE categories (
                        id INTEGER PRIMARY KEY AUTOINCREMENT,
                        name TEXT NOT NULL,
                        created_at INTEGER NOT NULL
                    )""",
                    "CREATE UNIQUE INDEX index_categories_name ON categories(name COLLATE NOCASE)",
                    """CREATE TABLE products (
                        id INTEGER PRIMARY KEY AUTOINCREMENT,
                        name TEXT NOT NULL,
                        category_id INTEGER,
                        unit_id INTEGER NOT NULL,
                        purchase_price_minor INTEGER,
                        selling_price_minor INTEGER NOT NULL,
                        track_stock INTEGER NOT NULL DEFAULT 0,
                        min_stock_milli INTEGER NOT NULL DEFAULT 0,
                        barcode TEXT,
                        image_name TEXT,
                        archived INTEGER NOT NULL DEFAULT 0,
                        created_at INTEGER NOT NULL,
                        updated_at INTEGER NOT NULL,
                        FOREIGN KEY(category_id) REFERENCES categories(id) ON DELETE RESTRICT,
                        FOREIGN KEY(unit_id) REFERENCES units(id) ON DELETE RESTRICT
                    )""",
                    "CREATE INDEX index_products_name ON products(name COLLATE NOCASE)",
                    "CREATE INDEX index_products_category ON products(category_id)",
                    "CREATE UNIQUE INDEX index_products_barcode ON products(barcode) WHERE barcode IS NOT NULL",
                    """CREATE TABLE product_price_history (
                        id INTEGER PRIMARY KEY AUTOINCREMENT,
                        product_id INTEGER NOT NULL,
                        unit_id INTEGER NOT NULL,
                        purchase_price_minor INTEGER,
                        selling_price_minor INTEGER NOT NULL,
                        currency_code TEXT NOT NULL,
                        changed_at INTEGER NOT NULL,
                        FOREIGN KEY(product_id) REFERENCES products(id) ON DELETE RESTRICT,
                        FOREIGN KEY(unit_id) REFERENCES units(id) ON DELETE RESTRICT
                    )""",
                    "CREATE INDEX index_price_history_product ON product_price_history(product_id, changed_at)"
                )
            ),
            // v4 (Stage 6): bills, bill items, stock movements; customer_ledger gets a link to its bill.
            Migration(3, 4, SalesSchema.statements),
            // v5 (Stage 7): reversal links, adjustment idempotency, and append-only / immutable guards.
            Migration(4, 5, LedgerSchema.statements),
            // v6 (Stage 10): date-correction audit log, effective-date views, report indexes. No existing row changes.
            Migration(5, 6, ReportsSchema.statements),
            // v7 (backdated entry): additive columns for business date vs entry timestamp, recreated effective views,
            // insert-time integrity triggers. No existing row is changed.
            Migration(6, 7, BackdatedSchema.statements),
            // v8 (audit fix): expenses (void-only) and the reversal link for manual stock movements. Additive only.
            Migration(7, 8, ExpensesSchema.statements)
        )
    }
}
