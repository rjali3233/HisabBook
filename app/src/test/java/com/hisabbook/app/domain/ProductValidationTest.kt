package com.hisabbook.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProductValidationTest {
    @Test fun productNameRules() {
        assertTrue(ProductValidation.isValidProductName("  Basmati   Rice "))
        assertEquals("Basmati Rice", ProductValidation.cleanName("  Basmati   Rice "))
        assertFalse(ProductValidation.isValidProductName("   "))
        assertFalse(ProductValidation.isValidProductName("x".repeat(81)))
        assertTrue(ProductValidation.isValidProductName("x".repeat(80)))
    }

    @Test fun categoryAndUnitNameRules() {
        assertTrue(ProductValidation.isValidCategoryName("Pulses"))
        assertFalse(ProductValidation.isValidCategoryName("c".repeat(41)))
        assertTrue(ProductValidation.isValidUnitName("Sack"))
        assertFalse(ProductValidation.isValidUnitName(""))
        assertTrue(ProductValidation.isValidUnitSymbol("sack"))
        assertFalse(ProductValidation.isValidUnitSymbol("two words"))
        assertFalse(ProductValidation.isValidUnitSymbol("12345678901"))
    }

    @Test fun sellingPriceMustBeAboveZero() {
        assertEquals(17000L, ProductValidation.parseSellingPrice("170"))
        assertEquals(17050L, ProductValidation.parseSellingPrice("170.50"))
        assertNull(ProductValidation.parseSellingPrice("0"))
        assertNull(ProductValidation.parseSellingPrice("0.00"))
        assertNull(ProductValidation.parseSellingPrice("-5"))
        assertNull(ProductValidation.parseSellingPrice("abc"))
        assertNull(ProductValidation.parseSellingPrice(""))
    }

    @Test fun purchasePriceIsOptional() {
        assertEquals(OptionalAmount.Missing, ProductValidation.parseOptionalAmount(""))
        assertEquals(OptionalAmount.Missing, ProductValidation.parseOptionalAmount("   "))
        assertEquals(OptionalAmount.Value(0L), ProductValidation.parseOptionalAmount("0"))
        assertEquals(OptionalAmount.Value(14000L), ProductValidation.parseOptionalAmount("140"))
        assertEquals(OptionalAmount.Invalid, ProductValidation.parseOptionalAmount("1.234"))
        assertEquals(OptionalAmount.Invalid, ProductValidation.parseOptionalAmount("-1"))
    }

    @Test fun barcodeNormalization() {
        assertNull(ProductValidation.normalizeBarcode(""))
        assertNull(ProductValidation.normalizeBarcode("   "))
        assertEquals("8961001234567", ProductValidation.normalizeBarcode(" 8961 0012 34567 "))
        assertEquals("8961001234567", ProductValidation.normalizeBarcode("٨٩٦١٠٠١٢٣٤٥٦٧"))
        assertEquals("AB-12", ProductValidation.normalizeBarcode("AB-12!"))
        assertEquals(ProductValidation.MAX_BARCODE, ProductValidation.normalizeBarcode("1".repeat(100))!!.length)
    }
}
