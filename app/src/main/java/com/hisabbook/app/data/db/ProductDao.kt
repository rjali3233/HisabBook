package com.hisabbook.app.data.db

import android.content.ContentValues
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.mapLatest

private const val PRODUCT_SELECT = """
    SELECT p.*, c.name AS category_name,
           u.id AS u_id, u.code AS u_code, u.name AS u_name, u.symbol AS u_symbol,
           u.dimension AS u_dimension, u.to_base AS u_to_base, u.builtin AS u_builtin,
           u.sort_order AS u_sort_order, u.created_at AS u_created_at
    FROM products p
    JOIN units u ON u.id = p.unit_id
    LEFT JOIN categories c ON c.id = p.category_id
"""

/** Tables that will reference products in later stages. A product mentioned in any of them can never be deleted. */
private val REFERENCING_TABLES = listOf("sale_items", "stock_movements")

@Singleton
class ProductDao @Inject constructor(private val db: HisabDatabase) {

    @OptIn(ExperimentalCoroutinesApi::class)
    fun observeList(query: String, categoryId: Long?, archived: Boolean): Flow<List<ProductSummary>> =
        db.changes.mapLatest { list(query, categoryId, archived) }

    @OptIn(ExperimentalCoroutinesApi::class)
    fun observeProduct(id: Long): Flow<ProductSummary?> = db.changes.mapLatest { get(id) }

    @OptIn(ExperimentalCoroutinesApi::class)
    fun observePriceHistory(id: Long): Flow<List<PriceHistoryRow>> = db.changes.mapLatest { priceHistory(id) }

    suspend fun list(query: String, categoryId: Long?, archived: Boolean): List<ProductSummary> =
        db.read { sql ->
            val args = mutableListOf<String>(if (archived) "1" else "0")
            val where = StringBuilder("p.archived = ?")
            if (categoryId != null) {
                where.append(" AND p.category_id = ?")
                args += categoryId.toString()
            }
            val q = query.trim()
            if (q.isNotEmpty()) {
                val like = "%" + escapeLike(q) + "%"
                where.append(" AND (p.name LIKE ? ESCAPE '\\' OR p.barcode LIKE ? ESCAPE '\\' OR c.name LIKE ? ESCAPE '\\')")
                args += like
                args += like
                args += like
            }
            sql.rawQuery(
                "$PRODUCT_SELECT WHERE $where ORDER BY p.name COLLATE NOCASE ASC",
                args.toTypedArray()
            ).use { c ->
                val out = ArrayList<ProductSummary>(c.count)
                while (c.moveToNext()) out += c.toSummary()
                out
            }
        }

    suspend fun get(id: Long): ProductSummary? = db.read { sql -> getInternal(sql, id) }

    suspend fun barcodeExists(barcode: String, excludeId: Long): Boolean = db.read { sql ->
        sql.rawQuery(
            "SELECT 1 FROM products WHERE barcode = ? AND id != ? LIMIT 1",
            arrayOf(barcode, excludeId.toString())
        ).use { it.moveToFirst() }
    }

    /** Newest first. */
    suspend fun priceHistory(productId: Long): List<PriceHistoryRow> = db.read { sql ->
        sql.rawQuery(
            """SELECT h.id AS h_id, h.product_id AS h_product_id, h.purchase_price_minor AS h_purchase,
                      h.selling_price_minor AS h_selling, h.currency_code AS h_currency, h.changed_at AS h_changed_at,
                      u.id AS u_id, u.code AS u_code, u.name AS u_name, u.symbol AS u_symbol,
                      u.dimension AS u_dimension, u.to_base AS u_to_base, u.builtin AS u_builtin,
                      u.sort_order AS u_sort_order, u.created_at AS u_created_at
               FROM product_price_history h
               JOIN units u ON u.id = h.unit_id
               WHERE h.product_id = ?
               ORDER BY h.changed_at DESC, h.id DESC""",
            arrayOf(productId.toString())
        ).use { c ->
            val out = ArrayList<PriceHistoryRow>(c.count)
            while (c.moveToNext()) {
                out += PriceHistoryRow(
                    id = c.cLong("h_id"),
                    productId = c.cLong("h_product_id"),
                    unit = c.toUnit("u_"),
                    purchasePriceMinor = c.cLongOrNull("h_purchase"),
                    sellingPriceMinor = c.cLong("h_selling"),
                    currencyCode = c.cStr("h_currency"),
                    changedAt = c.cLong("h_changed_at")
                )
            }
            out
        }
    }

    /** The product row and its first price-history row are written in ONE transaction. */
    suspend fun insert(product: ProductEntity): Long = db.transaction { sql ->
        val id = sql.insertOrThrow("products", null, product.toValues())
        insertHistory(sql, id, product, product.createdAt)
        id
    }

    /**
     * Updates every editable field. When a price or the pricing unit changed, a new price-history row is
     * appended in the same transaction. Existing bills are unaffected because they keep their own snapshots.
     */
    suspend fun update(product: ProductEntity) {
        db.transaction { sql ->
            val old = getInternal(sql, product.id)?.product
                ?: throw IllegalStateException("Product ${product.id} no longer exists")
            val values = product.toValues().apply {
                remove("created_at")
                remove("archived")
            }
            sql.update("products", values, "id = ?", arrayOf(product.id.toString()))
            if (product.priceTermsDiffer(old)) insertHistory(sql, product.id, product, product.updatedAt)
        }
    }

    suspend fun setArchived(id: Long, archived: Boolean, now: Long) {
        db.transaction { sql ->
            val v = ContentValues().apply {
                put("archived", if (archived) 1 else 0)
                put("updated_at", now)
            }
            sql.update("products", v, "id = ?", arrayOf(id.toString()))
        }
    }

    /**
     * Deletes a product that has never been used. Products referenced by sales or stock movements are refused
     * (archive them instead). Its price-history rows go with it, in the same transaction.
     */
    suspend fun delete(id: Long): ProductDeleteResult = db.transaction { sql ->
        val existing = getInternal(sql, id) ?: return@transaction ProductDeleteResult.NotFound
        if (isReferenced(sql, id)) return@transaction ProductDeleteResult.InUse
        sql.delete("product_price_history", "product_id = ?", arrayOf(id.toString()))
        sql.delete("products", "id = ?", arrayOf(id.toString()))
        ProductDeleteResult.Deleted(existing.product.imageName)
    }

    private fun getInternal(sql: SQLiteDatabase, id: Long): ProductSummary? =
        sql.rawQuery("$PRODUCT_SELECT WHERE p.id = ?", arrayOf(id.toString())).use { c ->
            if (c.moveToFirst()) c.toSummary() else null
        }

    private fun insertHistory(sql: SQLiteDatabase, productId: Long, product: ProductEntity, at: Long) {
        val currency = sql.rawQuery("SELECT currency_code FROM shop ORDER BY id ASC LIMIT 1", null).use {
            if (it.moveToFirst()) it.getString(0) else "PKR"
        }
        val v = ContentValues().apply {
            put("product_id", productId)
            put("unit_id", product.unitId)
            put("purchase_price_minor", product.purchasePriceMinor)
            put("selling_price_minor", product.sellingPriceMinor)
            put("currency_code", currency)
            put("changed_at", at)
        }
        sql.insertOrThrow("product_price_history", null, v)
    }

    private fun isReferenced(sql: SQLiteDatabase, productId: Long): Boolean {
        for (table in REFERENCING_TABLES) {
            val exists = sql.rawQuery(
                "SELECT 1 FROM sqlite_master WHERE type = 'table' AND name = ?", arrayOf(table)
            ).use { it.moveToFirst() }
            if (!exists) continue
            val used = sql.rawQuery(
                "SELECT 1 FROM $table WHERE product_id = ? LIMIT 1", arrayOf(productId.toString())
            ).use { it.moveToFirst() }
            if (used) return true
        }
        return false
    }

    private fun escapeLike(s: String) = s.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_")

    private fun ProductEntity.toValues() = ContentValues().apply {
        put("name", name)
        put("category_id", categoryId)
        put("unit_id", unitId)
        put("purchase_price_minor", purchasePriceMinor)
        put("selling_price_minor", sellingPriceMinor)
        put("track_stock", if (trackStock) 1 else 0)
        put("min_stock_milli", minStockMilli)
        put("barcode", barcode)
        put("image_name", imageName)
        put("archived", if (archived) 1 else 0)
        put("created_at", createdAt)
        put("updated_at", updatedAt)
    }

    private fun Cursor.toSummary() = ProductSummary(
        product = ProductEntity(
            id = cLong("id"),
            name = cStr("name"),
            categoryId = cLongOrNull("category_id"),
            unitId = cLong("unit_id"),
            purchasePriceMinor = cLongOrNull("purchase_price_minor"),
            sellingPriceMinor = cLong("selling_price_minor"),
            trackStock = cInt("track_stock") == 1,
            minStockMilli = cLong("min_stock_milli"),
            barcode = cStrOrNull("barcode"),
            imageName = cStrOrNull("image_name"),
            archived = cInt("archived") == 1,
            createdAt = cLong("created_at"),
            updatedAt = cLong("updated_at")
        ),
        categoryName = cStrOrNull("category_name"),
        unit = toUnit("u_")
    )
}

internal fun Cursor.toUnit(prefix: String) = UnitEntity(
    id = cLong("${prefix}id"),
    code = cStrOrNull("${prefix}code"),
    name = cStr("${prefix}name"),
    symbol = cStr("${prefix}symbol"),
    dimension = runCatching { UnitDimension.valueOf(cStr("${prefix}dimension")) }.getOrDefault(UnitDimension.OTHER),
    toBase = cLong("${prefix}to_base"),
    builtIn = cInt("${prefix}builtin") == 1,
    sortOrder = cInt("${prefix}sort_order"),
    createdAt = cLong("${prefix}created_at")
)

@Singleton
class UnitDao @Inject constructor(private val db: HisabDatabase) {

    @OptIn(ExperimentalCoroutinesApi::class)
    fun observeAll(): Flow<List<UnitEntity>> = db.changes.mapLatest { all() }

    /** Built-in units first (by sort order), then custom units by name. */
    suspend fun all(): List<UnitEntity> = db.read { sql ->
        sql.query("units", null, null, null, null, null, "builtin DESC, sort_order ASC, name COLLATE NOCASE ASC")
            .use { c ->
                val out = ArrayList<UnitEntity>(c.count)
                while (c.moveToNext()) out += c.toUnit("")
                out
            }
    }

    /**
     * Creates a custom unit. Without a conversion it is [UnitDimension.OTHER] with factor 1 and only matches
     * itself; with a conversion (for example 1 sack = 50 kg) it takes the dimension and base factor derived by
     * CustomUnitDefinition. Returns null when the name or symbol is already used by any unit; the check and the
     * insert happen in one transaction.
     */
    suspend fun insertCustom(
        name: String,
        symbol: String,
        now: Long,
        dimension: UnitDimension = UnitDimension.OTHER,
        toBase: Long = 1L
    ): Long? = db.transaction { sql ->
        val taken = sql.rawQuery(
            "SELECT 1 FROM units WHERE name = ? COLLATE NOCASE OR symbol = ? COLLATE NOCASE LIMIT 1",
            arrayOf(name, symbol)
        ).use { it.moveToFirst() }
        if (taken) return@transaction null
        val v = ContentValues().apply {
            putNull("code")
            put("name", name)
            put("symbol", symbol)
            put("dimension", dimension.name)
            put("to_base", toBase)
            put("builtin", 0)
            put("sort_order", 100)
            put("created_at", now)
        }
        sql.insertOrThrow("units", null, v)
    }
}

@Singleton
class CategoryDao @Inject constructor(private val db: HisabDatabase) {

    @OptIn(ExperimentalCoroutinesApi::class)
    fun observeAll(): Flow<List<CategoryWithCount>> = db.changes.mapLatest { allWithCounts() }

    suspend fun allWithCounts(): List<CategoryWithCount> = db.read { sql ->
        sql.rawQuery(
            """SELECT c.id, c.name, c.created_at, COUNT(p.id) AS product_count
               FROM categories c
               LEFT JOIN products p ON p.category_id = c.id
               GROUP BY c.id
               ORDER BY c.name COLLATE NOCASE ASC""",
            null
        ).use { c ->
            val out = ArrayList<CategoryWithCount>(c.count)
            while (c.moveToNext()) {
                out += CategoryWithCount(
                    CategoryEntity(c.cLong("id"), c.cStr("name"), c.cLong("created_at")),
                    c.cInt("product_count")
                )
            }
            out
        }
    }

    /** Returns the new id, or null when a category with this name already exists (case-insensitive). */
    suspend fun insert(name: String, now: Long): Long? = db.transaction { sql ->
        if (nameExists(sql, name, -1L)) return@transaction null
        val v = ContentValues().apply {
            put("name", name)
            put("created_at", now)
        }
        sql.insertOrThrow("categories", null, v)
    }

    /** False when another category already uses this name. */
    suspend fun rename(id: Long, name: String): Boolean = db.transaction { sql ->
        if (nameExists(sql, name, id)) return@transaction false
        val v = ContentValues().apply { put("name", name) }
        sql.update("categories", v, "id = ?", arrayOf(id.toString()))
        true
    }

    /** A category that still has products (even archived ones) is never deleted. */
    suspend fun delete(id: Long): CategoryResult = db.transaction { sql ->
        val inUse = sql.rawQuery(
            "SELECT 1 FROM products WHERE category_id = ? LIMIT 1", arrayOf(id.toString())
        ).use { it.moveToFirst() }
        if (inUse) return@transaction CategoryResult.InUse
        sql.delete("categories", "id = ?", arrayOf(id.toString()))
        CategoryResult.Ok
    }

    private fun nameExists(sql: SQLiteDatabase, name: String, excludeId: Long): Boolean =
        sql.rawQuery(
            "SELECT 1 FROM categories WHERE name = ? COLLATE NOCASE AND id != ? LIMIT 1",
            arrayOf(name, excludeId.toString())
        ).use { it.moveToFirst() }
}
