package com.hisabbook.app.domain.docs

import com.hisabbook.app.data.db.LedgerType
import com.hisabbook.app.domain.Currency
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class PaymentReceiptTest {

    private fun receiptFor(entries: List<com.hisabbook.app.data.db.LedgerEntryEntity>, id: Long, seq: Long = 1,
                           lang: DocLanguage = DocLanguage.ENGLISH, note: String? = null): LaidOutDocument {
        val pos = PaymentBalances.positionOf(entries, id)!!
        val d = PaymentReceiptData(
            SHOP, null, Currency.PKR, seq, "Ahmed", "0301-5550101", pos.entry.entryTime,
            pos.previousBalanceMinor, pos.amountMinor, pos.remainingBalanceMinor, note ?: pos.entry.note, pos.reversed, NOW, PKT
        )
        return DocLayouts.paymentReceipt(d, lang, PageSpec.A4, FakeMeasurer)
    }

    private val t0 = millis(2026, 11, 1)
    private val t1 = millis(2026, 11, 10, 15, 30)
    private val t2 = millis(2026, 11, 20, 9, 0)

    @Test fun partialPaymentUsesLedgerBalances() {
        // spec example: previous Rs. 2,500, received Rs. 1,000, remaining Rs. 1,500
        val entries = listOf(
            ledger(LedgerType.OPENING, 250000, t0, id = 1),
            ledger(LedgerType.PAYMENT, -100000, t1, id = 2)
        )
        val p = PaymentBalances.positionOf(entries, 2)!!
        assertEquals(250000L, p.previousBalanceMinor)
        assertEquals(100000L, p.amountMinor)
        assertEquals(150000L, p.remainingBalanceMinor)
        val t = receiptFor(entries, 2).pages.flatMap { it.texts }
        assertTrue("Rs. 2,500" in t && "Rs. 1,000" in t && "Rs. 1,500" in t)
        assertTrue("Payment Received" in t && "Previous Balance" in t && "Remaining Balance" in t)
    }

    @Test fun fullPaymentLeavesZero() {
        val entries = listOf(ledger(LedgerType.OPENING, 80000, t0, id = 1), ledger(LedgerType.PAYMENT, -80000, t1, id = 2))
        val p = PaymentBalances.positionOf(entries, 2)!!
        assertEquals(0L, p.remainingBalanceMinor)
        assertTrue("Rs. 0" in receiptFor(entries, 2).pages.flatMap { it.texts })
    }

    @Test fun multiplePaymentsEachShowTheirOwnBalances() {
        val entries = listOf(
            ledger(LedgerType.OPENING, 300000, t0, id = 1),
            ledger(LedgerType.PAYMENT, -100000, t1, id = 2),
            ledger(LedgerType.SALE, 50000, millis(2026, 11, 15), bill = 7, sale = 7, id = 3),
            ledger(LedgerType.PAYMENT, -200000, t2, id = 4)
        )
        val a = PaymentBalances.positionOf(entries, 2)!!
        val b = PaymentBalances.positionOf(entries, 4)!!
        assertEquals(300000L to 200000L, a.previousBalanceMinor to a.remainingBalanceMinor)
        // the later bill is part of the ledger before payment 2: 300000-100000+50000 = 250000
        assertEquals(250000L to 50000L, b.previousBalanceMinor to b.remainingBalanceMinor)
    }

    @Test fun historicalReceiptIgnoresLaterActivityAndCurrentBalance() {
        val entries = listOf(
            ledger(LedgerType.OPENING, 100000, t0, id = 1),
            ledger(LedgerType.PAYMENT, -40000, t1, id = 2),
            ledger(LedgerType.SALE, 999900, t2, bill = 9, sale = 9, id = 3)   // much later: must not leak in
        )
        val p = PaymentBalances.positionOf(entries, 2)!!
        assertEquals(100000L, p.previousBalanceMinor)
        assertEquals(60000L, p.remainingBalanceMinor)
    }

    @Test fun historicalPaymentDateIsTheEffectiveDate() {
        val entries = listOf(ledger(LedgerType.OPENING, 100000, t0, id = 1), ledger(LedgerType.PAYMENT, -40000, t1, id = 2))
        val t = receiptFor(entries, 2).pages.flatMap { it.texts }
        assertTrue("10 Nov 2026" in t && "03:30 PM" in t)
    }

    @Test fun reversedPaymentReceiptIsMarkedVoidAndKeepsItsOwnBalances() {
        val entries = listOf(
            ledger(LedgerType.OPENING, 100000, t0, id = 1),
            ledger(LedgerType.PAYMENT, -40000, t1, reversed = true, id = 2),
            ledger(LedgerType.REVERSAL, 40000, t2, reverses = 2, id = 3)
        )
        val p = PaymentBalances.positionOf(entries, 2)!!
        assertTrue(p.reversed)
        assertEquals(60000L, p.remainingBalanceMinor)
        assertTrue("REVERSED - NOT VALID" in receiptFor(entries, 2).pages.flatMap { it.texts })
    }

    @Test fun overpaymentShowsAdvance() {
        val entries = listOf(ledger(LedgerType.OPENING, 10000, t0, id = 1), ledger(LedgerType.PAYMENT, -25000, t1, id = 2))
        val t = receiptFor(entries, 2).pages.flatMap { it.texts }
        assertTrue("Remaining Balance (Paid in advance)" in t)
        assertTrue("Rs. 150" in t)
    }

    @Test fun onlyPaymentsGetPaymentReceiptsAndAReceiptIsNeverASale() {
        val entries = listOf(ledger(LedgerType.OPENING, 10000, t0, id = 1), ledger(LedgerType.SALE, 5000, t1, bill = 1, sale = 1, id = 2))
        assertNull(PaymentBalances.positionOf(entries, 1))
        assertNull(PaymentBalances.positionOf(entries, 2))
        assertNull(PaymentBalances.positionOf(entries, 99))
        val pay = listOf(ledger(LedgerType.OPENING, 10000, t0, id = 1), ledger(LedgerType.PAYMENT, -5000, t1, id = 2))
        val t = receiptFor(pay, 2).pages.flatMap { it.texts }
        assertTrue("This is a payment receipt. It is not a sale." in t)
        assertFalse(t.any { it.startsWith("Bill No.") || it == "Grand Total" })
    }

    @Test fun noPaymentMethodOrReferenceIsInvented() {
        val entries = listOf(ledger(LedgerType.OPENING, 10000, t0, id = 1), ledger(LedgerType.PAYMENT, -5000, t1, id = 2))
        val t = receiptFor(entries, 2).pages.flatMap { it.texts }
        assertFalse(t.any { it.contains("method", true) || it.contains("reference", true) || it.contains("Cash") })
    }

    @Test fun noteIsPrintedWhenPresent() {
        val entries = listOf(ledger(LedgerType.OPENING, 10000, t0, id = 1), ledger(LedgerType.PAYMENT, -5000, t1, note = "Easypaisa transfer", id = 2))
        assertTrue("Note: Easypaisa transfer" in receiptFor(entries, 2).pages.flatMap { it.texts })
    }

    @Test fun inconsistentBalancesAreRefused() {
        val d = PaymentReceiptData(SHOP, null, Currency.PKR, 1, "A", null, t1, 100000, 40000, 50000, null, false, NOW, PKT)
        try { DocLayouts.paymentReceipt(d, DocLanguage.ENGLISH, PageSpec.A4, FakeMeasurer); fail() } catch (e: DocumentIntegrityException) { }
    }

    @Test fun receiptNumbersAndFileNames() {
        assertEquals("PR-00001", DocNumbers.paymentReceipt(1))
        assertEquals("RC-00012", DocNumbers.saleReceipt(12))
        assertEquals("HisabBook_Sale_Receipt_001.pdf", DocNumbers.saleFileName(1))
        assertEquals("HisabBook_Payment_Receipt_001.pdf", DocNumbers.paymentFileName(1))
        assertEquals("HisabBook_Sale_Receipt_1234.pdf", DocNumbers.saleFileName(1234))
        assertEquals("HisabBook_Customer_Statement_Ahmed.pdf", DocNumbers.statementFileName("Ahmed"))
        assertEquals("HisabBook_Customer_Statement_Ahmed_Raza.pdf", DocNumbers.statementFileName("  Ahmed   Raza "))
        assertEquals("HisabBook_Customer_Statement_Customer.pdf", DocNumbers.statementFileName("///"))
        assertNotNull(DocNumbers.statementFileName("احمد رضا"))
        assertTrue(DocNumbers.statementFileName("احمد رضا").contains("احمد_رضا"))
    }

    @Test fun typedFileNamesAreCleaned() {
        assertEquals("My_receipt.pdf", DocNumbers.cleanFileName("My receipt", "x.pdf"))
        assertEquals("My_receipt.pdf", DocNumbers.cleanFileName("My receipt.pdf", "x.pdf"))
        assertEquals("fallback.pdf", DocNumbers.cleanFileName("  ", "fallback.pdf"))
        assertEquals("abc.pdf", DocNumbers.cleanFileName("a/b\\c:*?", "x.pdf"))
    }
}
