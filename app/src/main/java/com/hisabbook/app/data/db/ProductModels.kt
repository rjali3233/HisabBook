package com.hisabbook.app.data.db

/**
 * Measurement families. Only units of the same convertible dimension can be converted into each other
 * (Stage 5 builds the conversion engine on top of [UnitEntity.toBase]). OTHER units (packet, box, bottle,
 * custom units) are only ever compared with themselves.
 */
enum class UnitDimension {
    WEIGHT, VOLUME, LENGTH, COUNT, OTHER;

    val convertible: Boolean get() = this != OTHER
}

/**
 * @property toBase how many base units one of this unit is. Base units are milligram (weight),
 * milliliter (volume), millimeter (length) and piece (count). Stored as an integer so no floating point is involved.
 * @property code stable key for built-in units (used to look up translated names); null for custom units.
 */
data class UnitEntity(
    val id: Long = 0,
    val code: String?,
    val name: String,
    val symbol: String,
    val dimension: UnitDimension,
    val toBase: Long,
    val builtIn: Boolean,
    val sortOrder: Int,
    val createdAt: Long
)

data class BuiltInUnit(
    val code: String,
    val name: String,
    val symbol: String,
    val dimension: UnitDimension,
    val toBase: Long,
    val sortOrder: Int
)

/** Single source of truth for the units shipped with the app. The v3 migration is generated from this list. */
object BuiltInUnits {
    const val DEFAULT_CODE = "piece"

    val all: List<BuiltInUnit> = listOf(
        BuiltInUnit("mg", "Milligram", "mg", UnitDimension.WEIGHT, 1L, 10),
        BuiltInUnit("g", "Gram", "g", UnitDimension.WEIGHT, 1_000L, 11),
        BuiltInUnit("kg", "Kilogram", "kg", UnitDimension.WEIGHT, 1_000_000L, 12),
        BuiltInUnit("ton", "Metric ton", "t", UnitDimension.WEIGHT, 1_000_000_000L, 13),
        BuiltInUnit("ml", "Milliliter", "ml", UnitDimension.VOLUME, 1L, 20),
        BuiltInUnit("l", "Liter", "L", UnitDimension.VOLUME, 1_000L, 21),
        BuiltInUnit("piece", "Piece", "pc", UnitDimension.COUNT, 1L, 30),
        BuiltInUnit("dozen", "Dozen", "dz", UnitDimension.COUNT, 12L, 31),
        BuiltInUnit("packet", "Packet", "pkt", UnitDimension.OTHER, 1L, 40),
        BuiltInUnit("box", "Box", "box", UnitDimension.OTHER, 1L, 41),
        BuiltInUnit("bottle", "Bottle", "btl", UnitDimension.OTHER, 1L, 42),
        BuiltInUnit("mm", "Millimeter", "mm", UnitDimension.LENGTH, 1L, 50),
        BuiltInUnit("cm", "Centimeter", "cm", UnitDimension.LENGTH, 10L, 51),
        BuiltInUnit("m", "Meter", "m", UnitDimension.LENGTH, 1_000L, 52)
    )

    fun insertStatements(): List<String> = all.map { u ->
        "INSERT INTO units (code, name, symbol, dimension, to_base, builtin, sort_order, created_at) " +
            "VALUES ('${u.code}', '${u.name}', '${u.symbol}', '${u.dimension.name}', ${u.toBase}, 1, ${u.sortOrder}, 0)"
    }
}

data class CategoryEntity(val id: Long = 0, val name: String, val createdAt: Long)

data class CategoryWithCount(val category: CategoryEntity, val productCount: Int)

/**
 * Prices are per one [unitId] (for example Rs. 170 per kilogram). Money is Long minor units.
 * [purchasePriceMinor] is null when the shopkeeper has not entered a cost, so profit reports can tell
 * "unknown" apart from "zero".
 * [minStockMilli] is the low-stock threshold in thousandths of [unitId]; actual stock levels come from
 * stock movements in Stage 8.
 * [imageName] is a file name inside the app's private product_images folder, never an absolute path.
 */
data class ProductEntity(
    val id: Long = 0,
    val name: String,
    val categoryId: Long?,
    val unitId: Long,
    val purchasePriceMinor: Long?,
    val sellingPriceMinor: Long,
    val trackStock: Boolean = false,
    val minStockMilli: Long = 0,
    val barcode: String? = null,
    val imageName: String? = null,
    val archived: Boolean = false,
    val createdAt: Long,
    val updatedAt: Long
) {
    /** True when a price-history row must be written: either price or the unit the price refers to changed. */
    fun priceTermsDiffer(other: ProductEntity): Boolean =
        sellingPriceMinor != other.sellingPriceMinor ||
            purchasePriceMinor != other.purchasePriceMinor ||
            unitId != other.unitId
}

data class ProductSummary(val product: ProductEntity, val categoryName: String?, val unit: UnitEntity)

/** One entry of the append-only price history. Currency is the shop currency at the time of the change. */
data class PriceHistoryRow(
    val id: Long,
    val productId: Long,
    val unit: UnitEntity,
    val purchasePriceMinor: Long?,
    val sellingPriceMinor: Long,
    val currencyCode: String,
    val changedAt: Long
)

sealed interface ProductDeleteResult {
    /** [imageName] is the photo file the caller should now remove from disk. */
    data class Deleted(val imageName: String?) : ProductDeleteResult
    data object InUse : ProductDeleteResult
    data object NotFound : ProductDeleteResult
}

enum class CategoryResult { Ok, Invalid, Duplicate, InUse }

enum class CustomUnitResult { Created, Invalid, InvalidConversion, Duplicate }
