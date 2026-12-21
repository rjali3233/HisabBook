package com.hisabbook.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PaymentTest {
    @Test fun validAmountAndOptionalNote() {
        val a = PaymentRules.check("1,250.50", "  cash  ")
        assertTrue(a.isValid)
        assertEquals(125_050L, a.amountMinor)
        assertEquals("cash", a.note)
        val b = PaymentRules.check("500", "")
        assertTrue(b.isValid)
        assertNull(b.note)
    }

    @Test fun urduDigitsAccepted() {
        assertEquals(75_000L, PaymentRules.check("750", "").amountMinor)
        assertEquals(75_000L, PaymentRules.check("\u0667\u0665\u0660", "").amountMinor) // Arabic-Indic 750
    }

    @Test fun badAmountsRefused() {
        for (t in listOf("", "0", "0.00", "-5", "abc", "1.234", "1e3")) {
            val r = PaymentRules.check(t, "")
            assertFalse(t, r.isValid)
            assertTrue(t, LedgerProblem.AmountInvalid in r.problems)
            assertNull(r.amountMinor)
        }
    }

    @Test fun tooLargeAndLongNote() {
        val huge = PaymentRules.check("999999999999999", "")
        assertTrue(LedgerProblem.AmountTooLarge in huge.problems)
        val longNote = PaymentRules.check("10", "x".repeat(LedgerValidation.NOTE_MAX + 1))
        assertTrue(LedgerProblem.NoteTooLong in longNote.problems)
        assertTrue(PaymentRules.check("10", "x".repeat(LedgerValidation.NOTE_MAX)).isValid)
    }

    @Test fun signAndBalance() {
        assertEquals(-125_050L, PaymentRules.ledgerAmount(125_050))
        assertEquals(30_000L, PaymentRules.balanceAfter(80_000, 50_000))
        assertEquals(-20_000L, PaymentRules.balanceAfter(30_000, 50_000))
        assertNull(PaymentRules.balanceAfter(Long.MIN_VALUE, 1))
    }

    @Test fun advanceDetection() {
        assertFalse(PaymentRules.isAdvance(80_000, 80_000)) // exactly settles
        assertFalse(PaymentRules.isAdvance(80_000, 1))
        assertTrue(PaymentRules.isAdvance(80_000, 80_001))
        assertTrue(PaymentRules.isAdvance(0, 1))
        assertTrue(PaymentRules.isAdvance(-500, 1)) // already ahead
    }

    @Test fun amountInputRoundTrips() {
        assertEquals("1250", PaymentRules.amountInput(125_000))
        assertEquals("1250.50", PaymentRules.amountInput(125_050))
        assertEquals("0.05", PaymentRules.amountInput(5))
        assertEquals(125_050L, Money.parseToMinor(PaymentRules.amountInput(125_050)))
    }
}
