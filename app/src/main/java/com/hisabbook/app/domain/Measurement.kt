package com.hisabbook.app.domain

import com.hisabbook.app.data.db.UnitDimension
import com.hisabbook.app.data.db.UnitEntity
import java.math.BigDecimal
import java.math.BigInteger
import java.math.RoundingMode

/**
 * Unit conversion and line pricing. Pure Kotlin, no Android, no Float/Double anywhere.
 *
 * Representation (set in Stage 4/5):
 *  - quantity: Long thousandths of a unit ("milli"), e.g. 1.5 kg = 1500
 *  - money: Long minor units, e.g. Rs. 170 = 17000
 *  - every unit has an integer [UnitEntity.toBase] (how many base units one of it is)
 *
 * Rounding rule used everywhere: HALF_UP, applied exactly once, at the very end of a calculation.
 */
object UnitMath {

    private val THOUSAND = BigInteger.valueOf(1000)

    /**
     * Two units can be converted into each other when they are the same unit, or when both are convertible
     * and belong to the same dimension. Packaging units (packet, box, bottle) and custom units without a
     * conversion are only compatible with themselves. Weight never converts to volume, and so on.
     */
    fun compatible(a: UnitEntity, b: UnitEntity): Boolean =
        a.id == b.id || (a.dimension.convertible && a.dimension == b.dimension)

    /** Units a quantity of [unit] can be entered in: the same dimension (or only itself for packaging units). */
    fun compatibleUnits(unit: UnitEntity, all: List<UnitEntity>): List<UnitEntity> =
        all.filter { compatible(unit, it) }.sortedWith(compareBy({ it.toBase }, { it.name.lowercase() }))

    /**
     * Converts [qtyMilli] (thousandths of [from]) into thousandths of [to], rounded HALF_UP to a thousandth.
     * Null when the units are incompatible, the quantity is negative, or the result does not fit in a Long.
     *
     * Examples: 1500 g -> 1.5 kg (1500 -> 1500 when expressed in milli of kg); 2.25 kg -> 2250 g.
     */
    fun convertMilli(qtyMilli: Long, from: UnitEntity, to: UnitEntity): Long? {
        if (qtyMilli < 0 || !compatible(from, to)) return null
        val numerator = BigInteger.valueOf(qtyMilli).multiply(BigInteger.valueOf(from.toBase))
        val result = divideHalfUp(numerator, BigInteger.valueOf(to.toBase))
        return result.takeIf { it.bitLength() < 64 }?.toLong()
    }

    /** True when converting [qtyMilli] from one unit to another loses nothing (no rounding needed). */
    fun isExactConversion(qtyMilli: Long, from: UnitEntity, to: UnitEntity): Boolean {
        if (qtyMilli < 0 || !compatible(from, to)) return false
        val numerator = BigInteger.valueOf(qtyMilli).multiply(BigInteger.valueOf(from.toBase))
        return numerator.mod(BigInteger.valueOf(to.toBase)).signum() == 0
    }

    internal fun divideHalfUp(numerator: BigInteger, denominator: BigInteger): BigInteger =
        BigDecimal(numerator).divide(BigDecimal(denominator), 0, RoundingMode.HALF_UP).toBigIntegerExact()

    internal val thousand: BigInteger get() = THOUSAND
}

/** Outcome of pricing one bill line. Never throws; the caller shows the matching message. */
sealed interface LineTotal {
    data class Ok(val minor: Long) : LineTotal
    /** The sold unit cannot be converted to the unit the rate refers to (for example grams sold at a per-liter rate). */
    data object IncompatibleUnits : LineTotal
    /** Negative rate or quantity. */
    data object InvalidInput : LineTotal
    /** The result does not fit in a Long. */
    data object Overflow : LineTotal
}

object PriceCalculator {

    /**
     * Item total = quantity x rate, with the quantity converted into the unit of the rate.
     *
     *   total = rate x (qtyMilli / 1000) x (qtyUnit.toBase / rateUnit.toBase)
     *
     * Everything is integer arithmetic on BigInteger; the single rounding step is HALF_UP to a minor unit.
     * For kilogram pricing this is "grams x rate per kg / 1000", for liters "milliliters x rate per liter / 1000".
     *
     * @param rateMinor price of ONE [rateUnit] in minor units (Rs. 170/kg = 17000 with rateUnit = kg)
     * @param qtyMilli quantity in thousandths of [qtyUnit] (250 g = 250000 with qtyUnit = g)
     */
    fun lineTotal(rateMinor: Long, rateUnit: UnitEntity, qtyMilli: Long, qtyUnit: UnitEntity): LineTotal {
        if (rateMinor < 0 || qtyMilli < 0) return LineTotal.InvalidInput
        if (!UnitMath.compatible(rateUnit, qtyUnit)) return LineTotal.IncompatibleUnits
        val numerator = BigInteger.valueOf(rateMinor)
            .multiply(BigInteger.valueOf(qtyMilli))
            .multiply(BigInteger.valueOf(qtyUnit.toBase))
        val denominator = UnitMath.thousand.multiply(BigInteger.valueOf(rateUnit.toBase))
        val total = UnitMath.divideHalfUp(numerator, denominator)
        return if (total.bitLength() < 64) LineTotal.Ok(total.toLong()) else LineTotal.Overflow
    }
}

/** What a custom unit turns into when the shopkeeper says "1 sack = 50 kg". */
data class DerivedUnit(val dimension: UnitDimension, val toBase: Long)

object CustomUnitDefinition {
    /** Upper bound that keeps later multiplications comfortably inside BigInteger-checked ranges. */
    private const val MAX_TO_BASE = 1_000_000_000_000_000L

    /**
     * "1 custom unit = [amountMilli]/1000 of [reference]". Only convertible reference units are allowed
     * (weight, volume, length, count). The result must be a whole number of base units, otherwise the
     * definition is rejected instead of being silently rounded: 1 sack = 0.5 piece has no exact meaning.
     */
    fun derive(reference: UnitEntity, amountMilli: Long): DerivedUnit? {
        if (!reference.dimension.convertible || amountMilli <= 0) return null
        val scaled = BigInteger.valueOf(amountMilli).multiply(BigInteger.valueOf(reference.toBase))
        val (quotient, remainder) = scaled.divideAndRemainder(UnitMath.thousand)
        if (remainder.signum() != 0 || quotient.signum() <= 0) return null
        if (quotient > BigInteger.valueOf(MAX_TO_BASE)) return null
        return DerivedUnit(reference.dimension, quotient.toLong())
    }
}
