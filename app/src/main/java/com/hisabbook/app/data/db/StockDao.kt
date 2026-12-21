package com.hisabbook.app.data.db

import android.content.ContentValues
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import com.hisabbook.app.domain.StockMath
import com.hisabbook.app.domain.StockMovementType
import com.hisabbook.app.domain.StockPlan
import com.hisabbook.app.domain.StockStatus
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.mapLatest

/** A stock-tracked product with its current level, always expressed in the product's own unit. */
data class StockItem(
    val product: ProductEntity,
    val unit: UnitEntity,
    val categoryName: String?,
    val levelMilli: Long,
    /** Some movements are in a unit that no longer converts to the product's unit; they are not counted. */
    val hasUnconvertible: Boolean
) {
    val status: StockStatus get() = StockMath.status(levelMilli, product.minStockMilli)
    val valueMinor: Long? get() = StockMath.valueMinor(levelMilli, product.purchasePriceMinor)
}

data class StockMovementRow(
    val id: Long,
    /** Null when the stored type is unknown (a newer app wrote it). It is still listed. */
    val type: StockMovementType?,
    val quantityMilli: Long,
    val unit: UnitEntity,
    val movementTime: Long,
    val note: String?,
    val saleId: Long?,
    val billNumber: Long?,
    /** For a MOVEMENT_REVERSAL: the movement it cancels. */
    val reversesId: Long? = null,
    /** True when a reversal movement already cancels this one. */
    val reversed: Boolean = false
)

sealed interface ReverseStockResult {
    data object Done : ReverseStockResult
    data object AlreadyReversed : ReverseStockResult
    data object ReasonRequired : ReverseStockResult
    /** Sales and reversals are corrected through the bill, not here. */
    data object NotReversible : ReverseStockResult
    data object NotFound : ReverseStockResult
    /** Undoing a stock-in would take stock below zero while negative stock is switched off. */
    data class InsufficientStock(val availableMilli: Long) : ReverseStockResult
}

sealed interface AddStockResult {
    data class Saved(val levelAfterMilli: Long) : AddStockResult
    data class Refused(val plan: StockPlan) : AddStockResult
    /** Product missing, archived, or not stock-tracked. */
    data object ProductUnavailable : AddStockResult
}

const val SETTING_ALLOW_NEGATIVE_STOCK = "allow_negative_stock"

/** Stock reads shared by [StockDao] and [SaleDao] so both apply the same rules inside their own transaction. */
internal object StockQueries {

    /** Selling below zero is allowed unless the owner switched it off (keeps the behaviour of earlier stages). */
    fun allowNegative(sql: SQLiteDatabase): Boolean =
        sql.rawQuery("SELECT value FROM app_settings WHERE key = ?", arrayOf(SETTING_ALLOW_NEGATIVE_STOCK)).use { c ->
            if (c.moveToFirst()) c.getString(0) != "0" else true
        }

    fun level(sql: SQLiteDatabase, productId: Long, productUnit: UnitEntity): StockMath.Level {
        val sums = sql.rawQuery(
            """SELECT SUM(m.quantity_milli) AS total,
                      u.id AS mu_id, u.code AS mu_code, u.name AS mu_name, u.symbol AS mu_symbol,
                      u.dimension AS mu_dimension, u.to_base AS mu_to_base, u.builtin AS mu_builtin,
                      u.sort_order AS mu_sort_order, u.created_at AS mu_created_at
               FROM stock_movements m JOIN units u ON u.id = m.unit_id
               WHERE m.product_id = ?
               GROUP BY m.unit_id""",
            arrayOf(productId.toString())
        ).use { c ->
            val out = ArrayList<Pair<Long, UnitEntity>>()
            while (c.moveToNext()) out += c.cLong("total") to c.toUnit("mu_")
            out
        }
        return StockMath.level(sums, productUnit)
    }
}

private const val TRACKED_SELECT = """
    SELECT p.*, c.name AS category_name,
           u.id AS u_id, u.code AS u_code, u.name AS u_name, u.symbol AS u_symbol,
           u.dimension AS u_dimension, u.to_base AS u_to_base, u.builtin AS u_builtin,
           u.sort_order AS u_sort_order, u.created_at AS u_created_at
    FROM products p
    JOIN units u ON u.id = p.unit_id
    LEFT JOIN categories c ON c.id = p.category_id
"""

@Singleton
class StockDao @Inject constructor(private val db: HisabDatabase) {

    @OptIn(ExperimentalCoroutinesApi::class)
    fun observeItems(): Flow<List<StockItem>> = db.changes.mapLatest { items() }

    @OptIn(ExperimentalCoroutinesApi::class)
    fun observeItem(productId: Long): Flow<StockItem?> = db.changes.mapLatest { item(productId) }

    @OptIn(ExperimentalCoroutinesApi::class)
    fun observeMovements(productId: Long): Flow<List<StockMovementRow>> =
        db.changes.mapLatest { movements(productId) }

    @OptIn(ExperimentalCoroutinesApi::class)
    fun observeAllowNegative(): Flow<Boolean> = db.changes.mapLatest { db.read { StockQueries.allowNegative(it) } }

    /** Active, stock-tracked products. Archived products drop out of the inventory list (their history stays). */
    suspend fun items(): List<StockItem> = db.read { sql ->
        sql.rawQuery(
            "$TRACKED_SELECT WHERE p.track_stock = 1 AND p.archived = 0 ORDER BY p.name COLLATE NOCASE ASC", null
        ).use { c ->
            val out = ArrayList<StockItem>(c.count)
            while (c.moveToNext()) out += c.toStockItem(sql)
            out
        }
    }

    /** One tracked product, archived or not (its history must stay reachable). Null when absent or not tracked. */
    suspend fun item(productId: Long): StockItem? = db.read { sql ->
        sql.rawQuery("$TRACKED_SELECT WHERE p.id = ? AND p.track_stock = 1", arrayOf(productId.toString())).use { c ->
            if (c.moveToFirst()) c.toStockItem(sql) else null
        }
    }

    suspend fun movements(productId: Long): List<StockMovementRow> = db.read { sql ->
        sql.rawQuery(
            """SELECT m.id, m.type, m.quantity_milli, m.movement_time, m.note, m.sale_id, s.bill_number, m.reverses_id,
                      EXISTS(SELECT 1 FROM stock_movements r WHERE r.reverses_id = m.id) AS reversed,
                      u.id AS mu_id, u.code AS mu_code, u.name AS mu_name, u.symbol AS mu_symbol,
                      u.dimension AS mu_dimension, u.to_base AS mu_to_base, u.builtin AS mu_builtin,
                      u.sort_order AS mu_sort_order, u.created_at AS mu_created_at
               FROM stock_movements m
               JOIN units u ON u.id = m.unit_id
               LEFT JOIN sales s ON s.id = m.sale_id
               WHERE m.product_id = ?
               ORDER BY m.movement_time DESC, m.id DESC""",
            arrayOf(productId.toString())
        ).use { c ->
            val out = ArrayList<StockMovementRow>(c.count)
            while (c.moveToNext()) {
                out += StockMovementRow(
                    id = c.cLong("id"),
                    type = StockMovementType.fromDb(c.cStr("type")),
                    quantityMilli = c.cLong("quantity_milli"),
                    unit = c.toUnit("mu_"),
                    movementTime = c.cLong("movement_time"),
                    note = c.cStrOrNull("note"),
                    saleId = c.cLongOrNull("sale_id"),
                    billNumber = c.cLongOrNull("bill_number"),
                    reversesId = c.cLongOrNull("reverses_id"),
                    reversed = c.cInt("reversed") == 1
                )
            }
            out
        }
    }

    suspend fun setAllowNegative(allow: Boolean) {
        db.transaction { sql ->
            val v = ContentValues().apply {
                put("key", SETTING_ALLOW_NEGATIVE_STOCK)
                put("value", if (allow) "1" else "0")
            }
            sql.insertWithOnConflict("app_settings", null, v, SQLiteDatabase.CONFLICT_REPLACE)
        }
    }

    /**
     * Records a manual stock-in, stock-out or adjustment in ONE transaction. The level is re-read inside the
     * transaction and the rules of [StockMath.plan] are applied to it, so a stale screen can never push stock below
     * zero when that is switched off. The movement is stored in the product's own unit.
     */
    suspend fun addManual(
        productId: Long,
        type: StockMovementType,
        increase: Boolean,
        qtyMilli: Long,
        qtyUnit: UnitEntity,
        note: String?,
        movementTime: Long,
        now: Long = System.currentTimeMillis()
    ): AddStockResult = db.transaction { sql ->
        val item = sql.rawQuery(
            "$TRACKED_SELECT WHERE p.id = ? AND p.track_stock = 1 AND p.archived = 0", arrayOf(productId.toString())
        ).use { c -> if (c.moveToFirst()) c.toStockItem(sql) else null }
            ?: return@transaction AddStockResult.ProductUnavailable

        val plan = StockMath.plan(
            type, increase, qtyMilli, qtyUnit, item.unit, item.levelMilli, StockQueries.allowNegative(sql), note
        )
        if (plan !is StockPlan.Ok) return@transaction AddStockResult.Refused(plan)

        val v = ContentValues().apply {
            put("product_id", productId)
            put("type", type.name)
            put("quantity_milli", plan.deltaMilli)
            put("unit_id", item.unit.id)
            put("movement_time", movementTime)
            if (note.isNullOrBlank()) putNull("note") else put("note", note.trim())
            put("created_at", now)
        }
        sql.insertOrThrow("stock_movements", null, v)
        AddStockResult.Saved(plan.levelAfterMilli)
    }

    /**
     * Cancels a MANUAL stock movement (stock in, stock out, adjustment) with a new opposite MOVEMENT_REVERSAL row.
     * The original row is never edited or deleted. A reason is required, a movement can be reversed once, and undoing a
     * stock-in is refused when it would push the level below zero while negative stock is off.
     */
    suspend fun reverseMovement(
        movementId: Long, reason: String, now: Long = System.currentTimeMillis()
    ): ReverseStockResult = db.transaction { sql ->
        if (reason.isBlank()) return@transaction ReverseStockResult.ReasonRequired
        data class Row(val productId: Long, val type: String, val qty: Long, val unitId: Long)
        val row = sql.rawQuery(
            "SELECT product_id, type, quantity_milli, unit_id FROM stock_movements WHERE id = ?", arrayOf(movementId.toString())
        ).use { c -> if (c.moveToFirst()) Row(c.getLong(0), c.getString(1), c.getLong(2), c.getLong(3)) else null }
            ?: return@transaction ReverseStockResult.NotFound
        val type = StockMovementType.fromDb(row.type)
        if (type == null || !type.isManual) return@transaction ReverseStockResult.NotReversible
        val already = sql.rawQuery("SELECT 1 FROM stock_movements WHERE reverses_id = ? LIMIT 1", arrayOf(movementId.toString()))
            .use { it.moveToFirst() }
        if (already) return@transaction ReverseStockResult.AlreadyReversed

        val delta = Math.negateExact(row.qty)
        if (delta < 0) {
            val item = sql.rawQuery("$TRACKED_SELECT WHERE p.id = ?", arrayOf(row.productId.toString())).use { c ->
                if (c.moveToFirst()) c.toStockItem(sql) else null
            }
            if (item != null && !StockQueries.allowNegative(sql)) {
                val movementUnit = sql.rawQuery(
                    "SELECT id, code, name, symbol, dimension, to_base, builtin, sort_order, created_at FROM units WHERE id = ?",
                    arrayOf(row.unitId.toString())
                ).use { c -> if (c.moveToFirst()) c.toUnit("") else null }
                val converted = movementUnit?.let { com.hisabbook.app.domain.UnitMath.convertMilli(row.qty, it, item.unit) }
                // delta < 0 means the movement added stock (row.qty > 0); undoing it removes `converted`.
                if (converted != null && item.levelMilli - converted < 0) {
                    return@transaction ReverseStockResult.InsufficientStock(item.levelMilli)
                }
            }
        }
        val v = ContentValues().apply {
            put("product_id", row.productId)
            put("type", StockMovementType.MOVEMENT_REVERSAL.name)
            put("quantity_milli", delta)
            put("unit_id", row.unitId)
            put("movement_time", now)
            put("note", reason.trim())
            put("created_at", now)
            put("reverses_id", movementId)
        }
        sql.insertOrThrow("stock_movements", null, v)
        ReverseStockResult.Done
    }

    private fun Cursor.toStockItem(sql: SQLiteDatabase): StockItem {
        val unit = toUnit("u_")
        val id = cLong("id")
        val level = StockQueries.level(sql, id, unit)
        return StockItem(
            product = ProductEntity(
                id = id,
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
            unit = unit,
            categoryName = cStrOrNull("category_name"),
            levelMilli = level.milli,
            hasUnconvertible = level.unconvertible
        )
    }
}
