package com.hisabbook.app.data.db

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BuiltInUnitsTest {
    private fun unit(code: String) = BuiltInUnits.all.first { it.code == code }

    @Test fun weightFactorsAreExactIntegers() {
        assertEquals(1_000L, unit("g").toBase / unit("mg").toBase)
        assertEquals(1_000L, unit("kg").toBase / unit("g").toBase)
        assertEquals(1_000L, unit("ton").toBase / unit("kg").toBase)
    }

    @Test fun volumeLengthAndCountFactors() {
        assertEquals(1_000L, unit("l").toBase / unit("ml").toBase)
        assertEquals(10L, unit("cm").toBase / unit("mm").toBase)
        assertEquals(1_000L, unit("m").toBase / unit("mm").toBase)
        assertEquals(12L, unit("dozen").toBase / unit("piece").toBase)
    }

    @Test fun everySpecifiedUnitExists() {
        val required = listOf(
            "mg", "g", "kg", "ton", "ml", "l", "piece", "dozen", "packet", "box", "bottle", "mm", "cm", "m"
        )
        required.forEach { code -> assertTrue("missing $code", BuiltInUnits.all.any { it.code == code }) }
    }

    @Test fun codesNamesAndSymbolsAreUnique() {
        assertEquals(BuiltInUnits.all.size, BuiltInUnits.all.map { it.code }.toSet().size)
        assertEquals(BuiltInUnits.all.size, BuiltInUnits.all.map { it.name.lowercase() }.toSet().size)
        assertEquals(BuiltInUnits.all.size, BuiltInUnits.all.map { it.symbol.lowercase() }.toSet().size)
    }

    @Test fun packagingUnitsAreNotConvertible() {
        listOf("packet", "box", "bottle").forEach { assertFalse(unit(it).dimension.convertible) }
        assertTrue(unit("kg").dimension.convertible)
    }

    @Test fun defaultUnitExists() {
        assertTrue(BuiltInUnits.all.any { it.code == BuiltInUnits.DEFAULT_CODE })
    }

    @Test fun generatedSqlHasOneStatementPerUnitAndNoQuoteBreakers() {
        val statements = BuiltInUnits.insertStatements()
        assertEquals(BuiltInUnits.all.size, statements.size)
        BuiltInUnits.all.forEach {
            assertFalse(it.name.contains('\''))
            assertFalse(it.symbol.contains('\''))
        }
    }
}
