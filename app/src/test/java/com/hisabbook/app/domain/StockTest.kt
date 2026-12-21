package com.hisabbook.app.domain

import com.hisabbook.app.data.db.BuiltInUnits
import com.hisabbook.app.data.db.UnitEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StockTest {
    private fun unit(code: String): UnitEntity {
        val b = BuiltInUnits.all.first { it.code == code }
        return UnitEntity(
            id = b.sortOrder.toLong() + 1, code = b.code, name = b.name, symbol = b.symbol,
            dimension = b.dimension, toBase = b.toBase, builtIn = true, sortOrder = b.sortOrder, createdAt = 0
        )
    }

    private val kg = unit("kg")
    private val g = unit("g")

    private fun plan(
        type: StockMovementType, qty: Long, qtyUnit: UnitEntity = kg, current: Long = 10_000,
        increase: Boolean = true, allowNeg: Boolean = false, note: String? = null
    ) = StockMath.plan(type, increase, qty, qtyUnit, kg, current, allowNeg, note)

    @Test fun statusOutLowOk() {
        assertEquals(StockStatus.Out, StockMath.status(0, 5_000))
        assertEquals(StockStatus.Out, StockMath.status(-1, 5_000))
        assertEquals(StockStatus.Low, StockMath.status(5_000, 5_000))
        assertEquals(StockStatus.Ok, StockMath.status(5_001, 5_000))
        assertEquals(StockStatus.Ok, StockMath.status(1, 0)) // no alert level set
    }

    @Test fun stockInAddsAndConvertsUnits() {
        val p = plan(StockMovementType.STOCK_IN, 500, g) as StockPlan.Ok // 0.5 kg in grams-milli? 500 milli g = 0.5 g
        assertEquals(1, p.deltaMilli) // 0.5 g = 0.0005 kg rounds half up to 0.001 kg
        val q = plan(StockMovementType.STOCK_IN, 2_500_000, g) as StockPlan.Ok // 2500 g
        assertEquals(2_500, q.deltaMilli)
        assertEquals(12_500, q.levelAfterMilli)
    }

    @Test fun stockOutRemovesAndGuardsNegative() {
        val ok = plan(StockMovementType.STOCK_OUT, 4_000) as StockPlan.Ok
        assertEquals(-4_000, ok.deltaMilli)
        assertEquals(6_000, ok.levelAfterMilli)
        assertEquals(StockPlan.InsufficientStock(10_000), plan(StockMovementType.STOCK_OUT, 10_001))
        val allowed = plan(StockMovementType.STOCK_OUT, 12_000, allowNeg = true) as StockPlan.Ok
        assertEquals(-2_000, allowed.levelAfterMilli)
    }

    @Test fun removingExactlyEverythingIsAllowed() {
        val p = plan(StockMovementType.STOCK_OUT, 10_000) as StockPlan.Ok
        assertEquals(0, p.levelAfterMilli)
    }

    @Test fun adjustmentNeedsNoteAndDirection() {
        assertEquals(StockPlan.NoteRequired, plan(StockMovementType.ADJUSTMENT, 1_000))
        assertEquals(StockPlan.NoteRequired, plan(StockMovementType.ADJUSTMENT, 1_000, note = "  "))
        val up = plan(StockMovementType.ADJUSTMENT, 1_000, note = "recount") as StockPlan.Ok
        assertEquals(1_000, up.deltaMilli)
        val down = plan(StockMovementType.ADJUSTMENT, 1_000, increase = false, note = "damaged") as StockPlan.Ok
        assertEquals(-1_000, down.deltaMilli)
    }

    @Test fun invalidInputsAreRefused() {
        assertEquals(StockPlan.InvalidQuantity, plan(StockMovementType.STOCK_IN, 0))
        assertEquals(StockPlan.InvalidQuantity, plan(StockMovementType.STOCK_IN, -5))
        assertEquals(StockPlan.NotManualType, plan(StockMovementType.SALE, 1_000))
        assertEquals(StockPlan.NotManualType, plan(StockMovementType.SALE_REVERSAL, 1_000))
        val litre = unit("l")
        assertEquals(StockPlan.IncompatibleUnits, plan(StockMovementType.STOCK_IN, 1_000, litre))
        assertEquals(StockPlan.Overflow, plan(StockMovementType.STOCK_IN, 1_000, current = Long.MAX_VALUE))
    }

    @Test fun quantityThatRoundsToZeroIsRefused() {
        // 0.001 g is 0.000001 kg, which is 0 in thousandths of a kilogram
        assertEquals(StockPlan.InvalidQuantity, plan(StockMovementType.STOCK_IN, 1, g))
    }

    @Test fun levelSumsMixedUnitsAndFlagsUnconvertible() {
        val level = StockMath.level(listOf(5_000L to kg, -500_000L to g), kg)
        assertEquals(4_500, level.milli)
        assertTrue(!level.unconvertible)
        val bad = StockMath.level(listOf(5_000L to kg, 2_000L to unit("l")), kg)
        assertEquals(5_000, bad.milli)
        assertTrue(bad.unconvertible)
    }

    @Test fun convertSignedKeepsSign() {
        assertEquals(-2_500L, StockMath.convertSigned(-2_500_000, g, kg))
        assertNull(StockMath.convertSigned(Long.MIN_VALUE, g, kg))
    }

    @Test fun valuationUsesPurchasePriceAndSkipsUnknown() {
        // 2.5 kg at Rs. 170.00 (17000 minor) per kg = Rs. 425.00
        assertEquals(42_500L, StockMath.valueMinor(2_500, 17_000))
        assertEquals(0L, StockMath.valueMinor(-3_000, 17_000)) // negative stock has no value
        assertNull(StockMath.valueMinor(2_500, null))
        // 0.001 kg at 1 minor unit rounds half up: 0.001 -> 0, but 500 milli at 1 minor = 0.5 -> 1
        assertEquals(1L, StockMath.valueMinor(500, 1))
        val v = StockMath.valuation(listOf(2_500L to 17_000L, 1_000L to null, 1_000L to 5_000L))
        assertEquals(47_500L, v.totalMinor)
        assertEquals(1, v.unpricedProducts)
    }

    @Test fun movementTypeNamesMatchDatabase() {
        assertEquals(StockMovementType.SALE, StockMovementType.fromDb("SALE"))
        assertEquals(StockMovementType.SALE_REVERSAL, StockMovementType.fromDb("SALE_REVERSAL"))
        assertNull(StockMovementType.fromDb("BOGUS"))
        assertTrue(StockMovementType.STOCK_IN.isManual && !StockMovementType.SALE.isManual)
    }
}
