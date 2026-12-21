package com.hisabbook.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MoneyTest {
    @Test fun parsesWholeAndDecimalAmounts() {
        assertEquals(50000L, Money.parseToMinor("500"))
        assertEquals(12750L, Money.parseToMinor("127.50"))
        assertEquals(12750L, Money.parseToMinor("127.5"))
        assertEquals(125000L, Money.parseToMinor("1,250"))
    }

    @Test fun rejectsInvalidAmounts() {
        assertNull(Money.parseToMinor(""))
        assertNull(Money.parseToMinor("abc"))
        assertNull(Money.parseToMinor("-5"))
        assertNull(Money.parseToMinor("1.234"))
        assertNull(Money.parseToMinor("1.2.3"))
    }

    @Test fun parsesUrduDigits() {
        assertEquals(50000L, Money.parseToMinor("٥٠٠"))
    }

    @Test fun formatsWithoutTrailingZeros() {
        assertEquals("Rs. 1,250", Money.format(125000L, Currency.PKR))
        assertEquals("Rs. 127.50", Money.format(12750L, Currency.PKR))
        assertEquals("Rs. 0", Money.format(0L, Currency.PKR))
        assertEquals("Rs. 0.05", Money.format(5L, Currency.PKR))
    }

    @Test fun formatsNegativeAndOtherCurrencies() {
        assertEquals("-Rs. 100", Money.format(-10000L, Currency.PKR))
        assertEquals("$ 20", Money.format(2000L, Currency.USD))
    }

    @Test fun hugeAmountDoesNotCrash() {
        assertNull(Money.parseToMinor("99999999999999999999"))
    }
}
