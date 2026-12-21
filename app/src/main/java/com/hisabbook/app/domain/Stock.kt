package com.hisabbook.app.domain

import com.hisabbook.app.data.db.UnitEntity
import java.math.BigInteger

/** Values match the `type` column of `stock_movements` exactly. SALE and SALE_REVERSAL are written by billing only, MOVEMENT_REVERSAL by the stock history's Reverse action. */
enum class StockMovementType {
    STOCK_IN, STOCK_OUT, ADJUSTMENT, SALE, SALE_REVERSAL,

    /** Written only when a manual movement is cancelled (audit fix). Never entered on the stock form. */
    MOVEMENT_REVERSAL;

    /** True for the three types a shopkeeper can enter by hand on the stock form. */
    val isManual: Boolean get() = this == STOCK_IN || this == STOCK_OUT || this == ADJUSTMENT

    companion object {
        fun fromDb(raw: String): StockMovementType? = entries.firstOrNull { it.name == raw }
    }
}

enum class StockStatus { Ok, Low, Out }

/** Outcome of checking a manual stock entry. [Ok.deltaMilli] is signed and already in the product's own unit. */
sealed interface StockPlan {
    data class Ok(val deltaMilli: Long, val levelAfterMilli: Long) : StockPlan
    data object InvalidQuantity : StockPlan
    data object IncompatibleUnits : StockPlan
    data object NoteRequired : StockPlan
    data object NotManualType : StockPlan
    data class InsufficientStock(val availableMilli: Long) : StockPlan
    data object Overflow : StockPlan
}

data class Valuation(val totalMinor: Long, val unpricedProducts: Int)

object StockMath {

    /** Out = nothing (or less than nothing) left. Low = at or under the alert level. A level of 0 alerts nobody. */
    fun status(levelMilli: Long, minMilli: Long): StockStatus = when {
        levelMilli <= 0 -> StockStatus.Out
        minMilli > 0 && levelMilli <= minMilli -> StockStatus.Low
        else -> StockStatus.Ok
    }

    /** Signed version of [UnitMath.convertMilli] (which refuses negatives). Null when incompatible or too large. */
    fun convertSigned(qtyMilli: Long, from: UnitEntity, to: UnitEntity): Long? {
        if (qtyMilli == Long.MIN_VALUE) return null
        val converted = UnitMath.convertMilli(Math.abs(qtyMilli), from, to) ?: return null
        return if (qtyMilli < 0) -converted else converted
    }

    /**
     * Adds up movement sums that were stored in possibly different units, expressed in [productUnit].
     * [unconvertible] is true when some movements are in a unit that no longer converts (the product's unit was
     * changed to another family); those are left out and the screen must say so.
     */
    data class Level(val milli: Long, val unconvertible: Boolean)

    fun level(sums: List<Pair<Long, UnitEntity>>, productUnit: UnitEntity): Level {
        var total = BigInteger.ZERO
        var bad = false
        for ((qty, unit) in sums) {
            val c = convertSigned(qty, unit, productUnit)
            if (c == null) bad = true else total += BigInteger.valueOf(c)
        }
        val clamped = when {
            total.bitLength() >= 64 -> if (total.signum() < 0) Long.MIN_VALUE else Long.MAX_VALUE
            else -> total.toLong()
        }
        return Level(clamped, bad)
    }

    /**
     * Checks a manual entry. [increase] only matters for ADJUSTMENT (stock-in always adds, stock-out always removes).
     * Adjustments need a [note] so a changed count never goes unexplained. When [allowNegative] is false a removal
     * may not take the level below zero.
     */
    fun plan(
        type: StockMovementType,
        increase: Boolean,
        qtyMilli: Long,
        qtyUnit: UnitEntity,
        productUnit: UnitEntity,
        currentMilli: Long,
        allowNegative: Boolean,
        note: String?
    ): StockPlan {
        if (!type.isManual) return StockPlan.NotManualType
        if (qtyMilli <= 0) return StockPlan.InvalidQuantity
        if (!UnitMath.compatible(qtyUnit, productUnit)) return StockPlan.IncompatibleUnits
        val converted = UnitMath.convertMilli(qtyMilli, qtyUnit, productUnit) ?: return StockPlan.Overflow
        if (converted <= 0) return StockPlan.InvalidQuantity // rounds to nothing in the product's unit
        if (type == StockMovementType.ADJUSTMENT && note.isNullOrBlank()) return StockPlan.NoteRequired
        val adds = when (type) {
            StockMovementType.STOCK_IN -> true
            StockMovementType.STOCK_OUT -> false
            else -> increase
        }
        val delta = if (adds) converted else -converted
        val after = try {
            Math.addExact(currentMilli, delta)
        } catch (e: ArithmeticException) {
            return StockPlan.Overflow
        }
        if (!adds && after < 0 && !allowNegative) return StockPlan.InsufficientStock(currentMilli)
        return StockPlan.Ok(delta, after)
    }

    /**
     * Cost value of [levelMilli] at [purchasePriceMinor] per one product unit, rounded half up.
     * Null when no purchase price is known. Negative or zero stock is worth nothing.
     */
    fun valueMinor(levelMilli: Long, purchasePriceMinor: Long?): Long? {
        if (purchasePriceMinor == null) return null
        if (levelMilli <= 0) return 0
        val num = BigInteger.valueOf(levelMilli).multiply(BigInteger.valueOf(purchasePriceMinor))
        val value = UnitMath.divideHalfUp(num, BigInteger.valueOf(1000))
        return value.takeIf { it.bitLength() < 64 }?.toLong()
    }

    /** Total of the known values; products without a purchase price are counted, not guessed. */
    fun valuation(entries: List<Pair<Long, Long?>>): Valuation {
        var total = BigInteger.ZERO
        var unpriced = 0
        for ((level, price) in entries) {
            val v = valueMinor(level, price)
            if (v == null) unpriced++ else total += BigInteger.valueOf(v)
        }
        val clamped = if (total.bitLength() >= 64) Long.MAX_VALUE else total.toLong()
        return Valuation(clamped, unpriced)
    }
}
