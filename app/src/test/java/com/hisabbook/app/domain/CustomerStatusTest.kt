package com.hisabbook.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Audit fix: the customer subtitle follows the ledger balance, never only the last credit-sale date. */
class CustomerStatusTest {

    @Test fun rs440OfOpeningBalanceIsOutstandingNotNoUdhaarYet() {
        val s = CustomerStatusMath.of(balanceMinor = 44_000, ledgerEntryCount = 1)
        assertEquals(CustomerStatusKind.Outstanding, s.kind)
        assertEquals(44_000L, s.amountMinor)
        // no credit sale date exists, so the screens say "Opening balance / adjustment", not "No udhaar yet"
        assertTrue(CustomerStatusMath.debtWithoutSaleDate(s, lastUdhaarTime = null))
    }

    @Test fun noUdhaarYetOnlyWithNoBalanceAndNoHistory() {
        assertEquals(CustomerStatusKind.NoHistory, CustomerStatusMath.of(0, 0).kind)
        assertEquals(CustomerStatusKind.Settled, CustomerStatusMath.of(0, 3).kind)
    }

    @Test fun advancePaymentIsShownAsAdvance() {
        val s = CustomerStatusMath.of(-2_500, 2)
        assertEquals(CustomerStatusKind.PaidInAdvance, s.kind)
        assertEquals(2_500L, s.amountMinor)
    }

    @Test fun saleDateDoesNotChangeStatus() {
        val s = CustomerStatusMath.of(10_000, 4)
        assertFalse(CustomerStatusMath.debtWithoutSaleDate(s, lastUdhaarTime = 1_000L))
        assertEquals(CustomerStatusKind.Outstanding, s.kind)
    }
}
