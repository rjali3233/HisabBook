package com.hisabbook.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class QuantityTest {
    @Test fun parsesWholeAndFractionalQuantities() {
        assertEquals(5000L, Quantity.parseMilli("5"))
        assertEquals(2500L, Quantity.parseMilli("2.5"))
        assertEquals(2250L, Quantity.parseMilli("2.25"))
        assertEquals(250L, Quantity.parseMilli("0.25"))
        assertEquals(1L, Quantity.parseMilli("0.001"))
        assertEquals(1_250_000L, Quantity.parseMilli("1,250"))
    }

    @Test fun parsesUrduDigits() {
        assertEquals(2500L, Quantity.parseMilli("٢٫٥"))
    }

    @Test fun rejectsInvalidQuantities() {
        assertNull(Quantity.parseMilli(""))
        assertNull(Quantity.parseMilli("-1"))
        assertNull(Quantity.parseMilli("1.2345"))
        assertNull(Quantity.parseMilli("abc"))
        assertNull(Quantity.parseMilli("1.2.3"))
        assertNull(Quantity.parseMilli("9999999999999"))
    }

    @Test fun formatsWithoutTrailingZeros() {
        assertEquals("5", Quantity.formatMilli(5000L))
        assertEquals("2.5", Quantity.formatMilli(2500L))
        assertEquals("2.25", Quantity.formatMilli(2250L))
        assertEquals("0.001", Quantity.formatMilli(1L))
        assertEquals("0", Quantity.formatMilli(0L))
    }

    @Test fun parseThenFormatRoundTrips() {
        listOf("0", "1", "2.5", "2.25", "0.125", "1000").forEach {
            assertEquals(it, Quantity.formatMilli(Quantity.parseMilli(it)!!))
        }
    }
}
