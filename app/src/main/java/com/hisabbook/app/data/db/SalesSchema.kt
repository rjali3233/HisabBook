package com.hisabbook.app.data.db

/**
 * Schema v4 (Stage 6). Kept in its own Android-free file so the DDL can be checked outside the app.
 *
 * Bills are immutable snapshots: sale_items copies the product name, rate, quantity and unit names at the moment
 * of sale and never joins back to the catalog for money. Corrections are new rows (Stage 7), never edits.
 *
 * customer_ledger.amount_minor for a SALE row is the CREDIT part of the bill (remaining amount). The part paid at
 * the counter is stored on the sale itself (paid_minor), never as a customer payment.
 */
object SalesSchema {
    val statements: List<String> = listOf(
        """CREATE TABLE sales (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            request_id TEXT NOT NULL,
            bill_number INTEGER NOT NULL,
            customer_id INTEGER,
            currency_code TEXT NOT NULL,
            sale_time INTEGER NOT NULL,
            subtotal_minor INTEGER NOT NULL,
            item_discount_minor INTEGER NOT NULL,
            bill_discount_minor INTEGER NOT NULL,
            total_minor INTEGER NOT NULL,
            paid_minor INTEGER NOT NULL,
            remaining_minor INTEGER NOT NULL,
            status TEXT NOT NULL,
            note TEXT,
            created_at INTEGER NOT NULL,
            CHECK (total_minor > 0),
            CHECK (paid_minor >= 0 AND paid_minor <= total_minor),
            CHECK (remaining_minor = total_minor - paid_minor),
            CHECK (status IN ('PAID', 'PARTIAL', 'UNPAID', 'REVERSED')),
            FOREIGN KEY(customer_id) REFERENCES customers(id) ON DELETE RESTRICT
        )""",
        "CREATE UNIQUE INDEX index_sales_request ON sales(request_id)",
        "CREATE UNIQUE INDEX index_sales_bill_number ON sales(bill_number)",
        "CREATE INDEX index_sales_time ON sales(sale_time)",
        "CREATE INDEX index_sales_customer ON sales(customer_id, sale_time)",
        """CREATE TABLE sale_items (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            sale_id INTEGER NOT NULL,
            line_no INTEGER NOT NULL,
            product_id INTEGER NOT NULL,
            product_name TEXT NOT NULL,
            rate_minor INTEGER NOT NULL,
            catalog_rate_minor INTEGER NOT NULL,
            rate_unit_id INTEGER NOT NULL,
            rate_unit_code TEXT,
            rate_unit_name TEXT NOT NULL,
            rate_unit_symbol TEXT NOT NULL,
            qty_milli INTEGER NOT NULL,
            qty_unit_id INTEGER NOT NULL,
            qty_unit_code TEXT,
            qty_unit_name TEXT NOT NULL,
            qty_unit_symbol TEXT NOT NULL,
            gross_minor INTEGER NOT NULL,
            discount_minor INTEGER NOT NULL,
            net_minor INTEGER NOT NULL,
            purchase_price_minor INTEGER,
            cost_minor INTEGER,
            CHECK (qty_milli > 0),
            CHECK (rate_minor >= 0),
            CHECK (discount_minor >= 0 AND discount_minor <= gross_minor),
            CHECK (net_minor = gross_minor - discount_minor),
            FOREIGN KEY(sale_id) REFERENCES sales(id) ON DELETE RESTRICT,
            FOREIGN KEY(product_id) REFERENCES products(id) ON DELETE RESTRICT,
            FOREIGN KEY(rate_unit_id) REFERENCES units(id) ON DELETE RESTRICT,
            FOREIGN KEY(qty_unit_id) REFERENCES units(id) ON DELETE RESTRICT
        )""",
        "CREATE INDEX index_sale_items_sale ON sale_items(sale_id)",
        "CREATE INDEX index_sale_items_product ON sale_items(product_id)",
        // Append-only stock history. quantity_milli is signed (negative = stock leaves) in thousandths of unit_id.
        // Stage 6 writes SALE rows for tracked products; Stage 8 adds stock-in, stock-out and adjustments.
        """CREATE TABLE stock_movements (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            product_id INTEGER NOT NULL,
            type TEXT NOT NULL,
            quantity_milli INTEGER NOT NULL,
            unit_id INTEGER NOT NULL,
            movement_time INTEGER NOT NULL,
            sale_id INTEGER,
            note TEXT,
            created_at INTEGER NOT NULL,
            FOREIGN KEY(product_id) REFERENCES products(id) ON DELETE RESTRICT,
            FOREIGN KEY(unit_id) REFERENCES units(id) ON DELETE RESTRICT,
            FOREIGN KEY(sale_id) REFERENCES sales(id) ON DELETE RESTRICT
        )""",
        "CREATE INDEX index_stock_movements_product ON stock_movements(product_id, movement_time)",
        "ALTER TABLE customer_ledger ADD COLUMN sale_id INTEGER REFERENCES sales(id) ON DELETE RESTRICT"
    )
}
