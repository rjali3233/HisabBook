package com.hisabbook.app.data.db

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProductEntityTest {
    private val base = ProductEntity(
        id = 1, name = "Rice", categoryId = null, unitId = 3,
        purchasePriceMinor = 14000, sellingPriceMinor = 17000,
        createdAt = 1, updatedAt = 1
    )

    @Test fun nonPriceEditsDoNotCreateHistory() {
        assertFalse(base.priceTermsDiffer(base.copy(name = "Basmati Rice", barcode = "123", trackStock = true, updatedAt = 9)))
    }

    @Test fun sellingPriceChangeCreatesHistory() {
        assertTrue(base.priceTermsDiffer(base.copy(sellingPriceMinor = 18000)))
    }

    @Test fun purchasePriceChangeCreatesHistory() {
        assertTrue(base.priceTermsDiffer(base.copy(purchasePriceMinor = 15000)))
        assertTrue(base.priceTermsDiffer(base.copy(purchasePriceMinor = null)))
    }

    @Test fun unitChangeCreatesHistory() {
        assertTrue(base.priceTermsDiffer(base.copy(unitId = 4)))
    }
}
