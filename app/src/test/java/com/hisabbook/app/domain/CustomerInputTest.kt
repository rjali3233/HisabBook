package com.hisabbook.app.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class CustomerInputTest {
    private fun open(t: String) = CustomerInput.parseOpening(t)

    @Test fun blankAndZeroMeanNoOpeningEntry() {
        assertEquals(CustomerInput.Opening.None, open(""))
        assertEquals(CustomerInput.Opening.None, open("   "))
        assertEquals(CustomerInput.Opening.None, open("0"))
        assertEquals(CustomerInput.Opening.None, open("0.00"))
    }

    @Test fun validAmountsBecomeMinorUnits() {
        assertEquals(CustomerInput.Opening.Amount(150000), open("1500"))
        assertEquals(CustomerInput.Opening.Amount(150050), open("1500.50"))
        assertEquals(CustomerInput.Opening.Amount(150000), open("1,500"))
    }

    @Test fun badInputIsInvalid() {
        assertEquals(CustomerInput.Opening.Invalid, open("12.345"))
        assertEquals(CustomerInput.Opening.Invalid, open("-5"))
        assertEquals(CustomerInput.Opening.Invalid, open("abc"))
    }

    @Test fun hugeAmountIsTooLarge() {
        assertEquals(CustomerInput.Opening.TooLarge, open("100000000001"))
        assertEquals(CustomerInput.Opening.Amount(10_000_000_000_000L), open("100000000000"))
    }

    @Test fun initialsUseFirstTwoWords() {
        assertEquals("AR", CustomerInput.initials("Ali Raza Khan"))
        assertEquals("A", CustomerInput.initials("ali"))
        assertEquals("AR", CustomerInput.initials("  ali   raza "))
        assertEquals("?", CustomerInput.initials("   "))
    }
}
