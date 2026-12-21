package com.hisabbook.app.domain

import com.hisabbook.app.data.db.BuiltInUnits
import com.hisabbook.app.data.db.UnitDimension
import com.hisabbook.app.data.db.UnitEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MeasurementTest {
    private val units: Map<String, UnitEntity> = BuiltInUnits.all.mapIndexed { i, u ->
        u.code to UnitEntity(i + 1L, u.code, u.name, u.symbol, u.dimension, u.toBase, true, u.sortOrder, 0)
    }.toMap()

    private fun u(code: String) = units.getValue(code)

    private fun total(rateRs: String, rateUnit: String, qty: String, qtyUnit: String): LineTotal =
        PriceCalculator.lineTotal(Money.parseToMinor(rateRs)!!, u(rateUnit), Quantity.parseMilli(qty)!!, u(qtyUnit))

    private fun assertTotal(expectedRs: String, actual: LineTotal) =
        assertEquals(LineTotal.Ok(Money.parseToMinor(expectedRs)!!), actual)

    // ---- Required test cases 1-5 from the specification ----

    @Test fun case1_250g_at_200_per_kg_is_50() = assertTotal("50", total("200", "kg", "250", "g"))
    @Test fun case2_500g_at_170_per_kg_is_85() = assertTotal("85", total("170", "kg", "500", "g"))
    @Test fun case3_750g_at_170_per_kg_is_127_50() = assertTotal("127.50", total("170", "kg", "750", "g"))
    @Test fun case4_1_5kg_at_200_per_kg_is_300() = assertTotal("300", total("200", "kg", "1.5", "kg"))
    @Test fun case5_500ml_at_220_per_liter_is_110() = assertTotal("110", total("220", "l", "500", "ml"))

    // ---- Examples listed in section 10 ----

    @Test fun rate170PerKgExamples() {
        assertTotal("42.50", total("170", "kg", "250", "g"))
        assertTotal("85", total("170", "kg", "500", "g"))
        assertTotal("127.50", total("170", "kg", "750", "g"))
        assertTotal("170", total("170", "kg", "1", "kg"))
        assertTotal("255", total("170", "kg", "1.5", "kg"))
        assertTotal("382.50", total("170", "kg", "2.25", "kg"))
    }

    @Test fun pieceAndDozenPricing() {
        assertTotal("30", total("10", "piece", "3", "piece"))
        assertTotal("240", total("20", "piece", "12", "piece"))
        // price per dozen, sold by the piece: 6 pieces = half a dozen
        assertTotal("120", total("240", "dozen", "6", "piece"))
        // price per piece, sold by the dozen
        assertTotal("240", total("20", "piece", "1", "dozen"))
    }

    @Test fun unitFamiliesPriceAcrossTheirScale() {
        assertTotal("1000", total("1000", "ton", "1", "ton"))
        assertTotal("1", total("1000", "ton", "1", "kg")) // 1 kg at Rs. 1000 per metric ton
        assertTotal("0.50", total("100", "kg", "5", "g"))
        assertTotal("15", total("30", "m", "50", "cm"))
        assertTotal("0.30", total("30", "m", "10", "mm"))
        assertTotal("33.30", total("100", "kg", "333", "g"))
    }

    // ---- Rounding and precision ----

    @Test fun roundsHalfUpExactlyOnceToAMinorUnit() {
        // 1 g at Rs. 5/kg = 0.5 paisa -> rounds up to 1 paisa
        assertEquals(LineTotal.Ok(1), PriceCalculator.lineTotal(500, u("kg"), 1000, u("g")))
        // 1 g at Rs. 4.99/kg = 0.499 paisa -> rounds down to 0
        assertEquals(LineTotal.Ok(0), PriceCalculator.lineTotal(499, u("kg"), 1000, u("g")))
        // 3 items of 0.4 paisa each are NOT rounded per piece: 1 g x 3 at 0.4 paisa/g -> 1.2 -> 1
        assertEquals(LineTotal.Ok(1), PriceCalculator.lineTotal(400, u("kg"), 3000, u("g")))
    }

    @Test fun fractionOfAThousandthIsHandled() {
        // 0.001 kg (1 g) at Rs. 170/kg = Rs. 0.17
        assertTotal("0.17", total("170", "kg", "0.001", "kg"))
    }

    @Test fun zeroQuantityAndZeroRateGiveZero() {
        assertEquals(LineTotal.Ok(0), PriceCalculator.lineTotal(17000, u("kg"), 0, u("g")))
        assertEquals(LineTotal.Ok(0), PriceCalculator.lineTotal(0, u("kg"), 500_000, u("g")))
    }

    @Test fun largeAmountsDoNotOverflowIntermediateSteps() {
        // 900 metric tons entered in mg at Rs. 99,999,999.99 per kg: the intermediate product is ~9e27, far beyond Long
        val rate = Money.parseToMinor("99999999.99")!!
        val result = PriceCalculator.lineTotal(rate, u("kg"), 900_000_000_000_000L, u("mg"))
        assertEquals(LineTotal.Ok(8_999_999_999_100_000L), result)
    }

    @Test fun resultThatDoesNotFitALongIsReportedNotWrapped() {
        val result = PriceCalculator.lineTotal(Long.MAX_VALUE, u("mg"), Long.MAX_VALUE, u("ton"))
        assertEquals(LineTotal.Overflow, result)
    }

    // ---- Invalid input and incompatible dimensions ----

    @Test fun negativeInputsAreRejected() {
        assertEquals(LineTotal.InvalidInput, PriceCalculator.lineTotal(-1, u("kg"), 1000, u("kg")))
        assertEquals(LineTotal.InvalidInput, PriceCalculator.lineTotal(100, u("kg"), -1, u("kg")))
        assertNull(UnitMath.convertMilli(-1, u("g"), u("kg")))
    }

    @Test fun weightVolumeLengthAndCountNeverMix() {
        assertEquals(LineTotal.IncompatibleUnits, PriceCalculator.lineTotal(100, u("kg"), 1000, u("l")))
        assertEquals(LineTotal.IncompatibleUnits, PriceCalculator.lineTotal(100, u("l"), 1000, u("kg")))
        assertEquals(LineTotal.IncompatibleUnits, PriceCalculator.lineTotal(100, u("m"), 1000, u("piece")))
        assertEquals(LineTotal.IncompatibleUnits, PriceCalculator.lineTotal(100, u("piece"), 1000, u("g")))
        assertFalse(UnitMath.compatible(u("g"), u("ml")))
        assertNull(UnitMath.convertMilli(1000, u("g"), u("ml")))
    }

    @Test fun packagingUnitsOnlyMatchThemselves() {
        assertTrue(UnitMath.compatible(u("box"), u("box")))
        assertFalse(UnitMath.compatible(u("box"), u("packet")))
        assertFalse(UnitMath.compatible(u("bottle"), u("piece")))
        assertEquals(LineTotal.IncompatibleUnits, PriceCalculator.lineTotal(100, u("packet"), 1000, u("box")))
        assertTotal("300", total("100", "packet", "3", "packet"))
    }

    // ---- Conversion ----

    @Test fun convertsWithinWeight() {
        assertEquals(1500L, UnitMath.convertMilli(1_500_000, u("g"), u("kg")))      // 1500 g = 1.5 kg
        assertEquals(2_250_000L, UnitMath.convertMilli(2250, u("kg"), u("g")))       // 2.25 kg = 2250 g
        assertEquals(1_000_000L, UnitMath.convertMilli(1000, u("ton"), u("kg")))      // 1 t = 1000 kg
        assertEquals(1_000_000L, UnitMath.convertMilli(1000, u("g"), u("mg")))        // 1 g = 1000 mg
    }

    @Test fun convertsWithinVolumeLengthAndCount() {
        assertEquals(1500L, UnitMath.convertMilli(1_500_000, u("ml"), u("l")))
        assertEquals(12_000L, UnitMath.convertMilli(1000, u("dozen"), u("piece")))
        assertEquals(1000L, UnitMath.convertMilli(100_000, u("cm"), u("m")))
        assertEquals(250L, UnitMath.convertMilli(250, u("kg"), u("kg")))
    }

    @Test fun conversionRoundsHalfUpToAThousandthAndReportsInexactness() {
        // 1 mg = 0.000001 kg -> 0.001 kg-milli rounds to 0; 600 mg = 0.0006 kg -> rounds to 0.001
        assertEquals(0L, UnitMath.convertMilli(1, u("mg"), u("kg")))
        assertFalse(UnitMath.isExactConversion(1, u("mg"), u("kg")))
        assertEquals(1L, UnitMath.convertMilli(600_000, u("mg"), u("kg")))
        assertTrue(UnitMath.isExactConversion(1500, u("kg"), u("g")))
    }

    @Test fun convertThereAndBackIsStableWhenExact() {
        listOf(250L, 500L, 1500L, 2250L).forEach { q ->
            val grams = UnitMath.convertMilli(q, u("kg"), u("g"))!!
            assertEquals(q, UnitMath.convertMilli(grams, u("g"), u("kg")))
        }
    }

    @Test fun compatibleUnitListIsOrderedSmallestFirst() {
        val weight = UnitMath.compatibleUnits(u("kg"), units.values.toList()).map { it.code }
        assertEquals(listOf("mg", "g", "kg", "ton"), weight)
        assertEquals(listOf("box"), UnitMath.compatibleUnits(u("box"), units.values.toList()).map { it.code })
    }

    // ---- Custom units ----

    private fun custom(id: Long, d: DerivedUnit?) = UnitEntity(
        id, null, "Sack", "sack", d?.dimension ?: UnitDimension.OTHER, d?.toBase ?: 1L, false, 100, 0
    )

    @Test fun customUnitDefinedInKilograms() {
        val d = CustomUnitDefinition.derive(u("kg"), Quantity.parseMilli("50")!!)
        assertEquals(DerivedUnit(UnitDimension.WEIGHT, 50_000_000L), d)
        val sack = custom(99, d)
        // sold by the sack at Rs. 9,000 per sack, customer buys 10 kg
        assertEquals(LineTotal.Ok(180_000), PriceCalculator.lineTotal(900_000, sack, 10_000, u("kg")))
        // priced per kg, sold 2 sacks
        assertEquals(LineTotal.Ok(2_000_000), PriceCalculator.lineTotal(20_000, u("kg"), 2000, sack))
        assertTrue(UnitMath.compatible(sack, u("g")))
        assertFalse(UnitMath.compatible(sack, u("l")))
    }

    @Test fun customUnitCanBeDefinedInHalfAKilogramOrCountUnits() {
        assertEquals(DerivedUnit(UnitDimension.WEIGHT, 500_000L), CustomUnitDefinition.derive(u("kg"), 500))
        assertEquals(DerivedUnit(UnitDimension.COUNT, 24L), CustomUnitDefinition.derive(u("piece"), 24_000))
        assertEquals(DerivedUnit(UnitDimension.COUNT, 24L), CustomUnitDefinition.derive(u("dozen"), 2000))
        assertEquals(DerivedUnit(UnitDimension.VOLUME, 5_000L), CustomUnitDefinition.derive(u("l"), 5000))
    }

    @Test fun customUnitDefinitionsThatCannotBeExactAreRejected() {
        assertNull(CustomUnitDefinition.derive(u("piece"), 500))      // half a piece
        assertNull(CustomUnitDefinition.derive(u("kg"), 0))
        assertNull(CustomUnitDefinition.derive(u("box"), 1000))        // packaging has no conversion
        assertNull(CustomUnitDefinition.derive(u("kg"), Long.MAX_VALUE))
        assertNotNull(CustomUnitDefinition.derive(u("mg"), 1000))
    }

    @Test fun customUnitWithoutDefinitionBehavesLikePackaging() {
        val bori = custom(77, null)
        assertTrue(UnitMath.compatible(bori, bori))
        assertFalse(UnitMath.compatible(bori, u("piece")))
        assertEquals(LineTotal.Ok(25_000), PriceCalculator.lineTotal(10_000, bori, 2500, bori))
    }
}
