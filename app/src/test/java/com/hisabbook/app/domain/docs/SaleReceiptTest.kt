package com.hisabbook.app.domain.docs

import com.hisabbook.app.domain.SaleStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class SaleReceiptTest {

    private fun render(d: SaleReceiptData, lang: DocLanguage = DocLanguage.ENGLISH) =
        DocLayouts.saleReceipt(d, lang, PageSpec.A4, FakeMeasurer)

    private fun texts(d: SaleReceiptData, lang: DocLanguage = DocLanguage.ENGLISH) =
        render(d, lang).pages.flatMap { it.texts }

    @Test fun cashSaleWithoutCustomerIsWalkIn() {
        val t = texts(sale(listOf(line("Sugar", 2000, "kg", 17000, "kg", 34000))))
        assertTrue("Walk-in Customer" in t)
        assertTrue("Rs. 340" in t)                         // grand total, paid
        assertTrue("Rs. 0" in t)                            // remaining
        assertTrue("Paid" in t)
    }

    @Test fun creditSaleShowsCustomerPhoneAndRemaining() {
        val d = sale(
            listOf(line("Rice", 5000, "kg", 30000, "kg", 150000)),
            status = SaleStatus.UNPAID, customer = "Ahmed Raza", phone = "0301-5550101", paid = 0
        )
        val t = texts(d)
        assertTrue("Ahmed Raza" in t)
        assertTrue("0301-5550101" in t)
        assertTrue("Unpaid (credit)" in t)
        assertEquals(4, t.count { it == "Rs. 1,500" })       // line amount, subtotal, grand total, remaining
    }

    @Test fun partiallyPaidReceiptSplitsPaidAndRemaining() {
        val d = sale(
            listOf(line("Flour", 10000, "kg", 15000, "kg", 150000)),
            status = SaleStatus.PARTIAL, customer = "Bilal", paid = 50000
        )
        val t = texts(d)
        assertTrue("Partly paid" in t)
        assertTrue("Rs. 500" in t)      // paid
        assertTrue("Rs. 1,000" in t)    // remaining
        assertTrue("Rs. 1,500" in t)    // total
    }

    @Test fun fullyPaidReceiptHasZeroRemaining() {
        val t = texts(sale(listOf(line("Tea", 1000, "packet", 45000, "packet", 45000)), customer = "Sana"))
        assertTrue("Paid" in t)
        assertEquals(1, t.count { it == "Rs. 0" })
    }

    @Test fun discountsAreShownOnlyWhenPresentAndReconcile() {
        val d = sale(
            listOf(
                line("Oil", 2000, "L", 60000, "L", 120000, discount = 2000),
                line("Salt", 1000, "kg", 8000, "kg", 8000)
            ),
            billDiscount = 3000
        )
        val t = texts(d)
        assertTrue("Item discounts" in t && "-Rs. 20" in t)
        assertTrue("Overall discount" in t && "-Rs. 30" in t)
        assertTrue("Grand Total" in t)
        // 120000 + 8000 = 128000 subtotal; minus 2000 and 3000 = 123000 total
        assertEquals(123000L, d.totalMinor)
        assertTrue("Rs. 1,230" in t)
        // no discount rows on a bill without discounts
        val plain = texts(sale(listOf(line("Salt", 1000, "kg", 8000, "kg", 8000))))
        assertFalse("Item discounts" in plain)
        assertFalse("Overall discount" in plain)
    }

    @Test fun fractionalQuantityKeepsEveryDigit() {
        val t = texts(sale(listOf(line("Ghee", 125, "kg", 120000, "kg", 15000))))
        assertTrue("0.125" in t)
        val t2 = texts(sale(listOf(line("Ghee", 2375, "kg", 120000, "kg", 285000))))
        assertTrue("2.375" in t2)
    }

    @Test fun gramsSoldAtKilogramRate() {
        // spec example: Sugar | 750 g | Rs. 170/kg | Rs. 127.50
        val t = texts(sale(listOf(line("Sugar", 750000, "g", 17000, "kg", 12750))))
        assertTrue("750" in t)
        assertTrue("g" in t)
        assertTrue("Rs. 170/kg" in t)
        assertTrue("Rs. 127.50" in t)
    }

    @Test fun millilitersSoldAtLiterRate() {
        // spec example: Milk | 500 ml | Rs. 220/L | Rs. 110
        val t = texts(sale(listOf(line("Milk", 500000, "ml", 22000, "L", 11000))))
        assertTrue("500" in t)
        assertTrue("ml" in t)
        assertTrue("Rs. 220/L" in t)
        assertTrue("Rs. 110" in t)
    }

    @Test fun piecesAndCustomUnits() {
        val t = texts(sale(listOf(line("Eggs", 6000, "piece", 3500, "piece", 21000), line("Cement", 2000, "sack", 140000, "sack", 280000))))
        assertTrue("Rs. 35/piece" in t && "Rs. 210" in t)
        assertTrue("sack" in t && "Rs. 1,400/sack" in t)
    }

    @Test fun printedRateIsTheSavedSnapshotNotAnyCurrentPrice() {
        // The receipt model has no product or catalogue input at all: the rate is the one saved on the bill.
        val saved = sale(listOf(line("Sugar", 1000, "kg", 15000, "kg", 15000)))
        val t = texts(saved)
        assertTrue("Rs. 150/kg" in t)
        // Totals that disagree with the saved lines are refused, never silently re-priced.
        val tampered = saved.copy(totalMinor = 99999, remainingMinor = 99999 - saved.paidMinor)
        try { render(tampered); fail("expected integrity failure") } catch (e: DocumentIntegrityException) { }
    }

    @Test fun transactionDateAndTimeAreTheSaleEffectiveTimeNotTheGenerationTime() {
        val d = sale(listOf(line("Tea", 1000, "packet", 45000, "packet", 45000)), time = millis(2026, 3, 5, 9, 7))
        val doc = render(d)
        val t = doc.pages.flatMap { it.texts }
        assertTrue("05 Mar 2026" in t)
        assertTrue("09:07 AM" in t)
        // generation time appears only in the footer text
        assertTrue(t.any { it.startsWith("Generated: ") && it.contains("19 Dec 2026") })
        assertFalse(t.count { it.contains("19 Dec 2026") } > 1)
    }

    @Test fun missingSaleTimeIsShownAsUnavailableNeverInvented() {
        val t = texts(sale(listOf(line("Tea", 1000, "packet", 45000, "packet", 45000)), time = 0L))
        assertEquals(2, t.count { it == "Date unavailable" })   // date and time cells
    }

    @Test fun optionalShopFieldsAreHiddenWhenMissing() {
        val t = texts(sale(listOf(line("Tea", 1000, "packet", 45000, "packet", 45000))))
        assertFalse(t.any { it.startsWith("Address") })
        val noPhone = sale(listOf(line("Tea", 1000, "packet", 45000, "packet", 45000))).copy(shop = ShopInfo("Shop", null))
        assertFalse(texts(noPhone).any { it.startsWith("Tel:") })
    }

    @Test fun reversedBillIsMarkedVoid() {
        val d = sale(listOf(line("Tea", 1000, "packet", 45000, "packet", 45000)), status = SaleStatus.REVERSED, customer = "Sana")
        assertTrue("REVERSED - NOT VALID" in texts(d))
    }

    @Test fun footerShowsThankYouCustomTextAndPageNumber() {
        val d = sale(listOf(line("Tea", 1000, "packet", 45000, "packet", 45000)), footer = "Exchange within 3 days")
        val t = texts(d)
        assertTrue("Thank you for your business!" in t)
        assertTrue("Exchange within 3 days" in t)
        assertTrue("Page 1 of 1" in t)
    }

    @Test fun longBillRepeatsTableHeaderAndNeverDropsALine() {
        val lines = (1..80).map { line("Item number $it", 1000, "piece", 1000, "piece", 1000) }
        val doc = render(sale(lines))
        assertTrue(doc.pageCount >= 2)
        for (p in doc.pages.dropLast(0)) assertTrue("Product" in p.texts)             // header on every page
        val all = doc.pages.flatMap { it.texts }
        for (i in 1..80) assertEquals("item $i missing or duplicated", 1, all.count { it == "Item number $i" })
        assertEquals("Page ${doc.pageCount} of ${doc.pageCount}", doc.pages.last().texts.first { it.startsWith("Page ") })
        assertTrue("Grand Total" in doc.pages.last().texts)
    }

    @Test fun noOperationLeavesThePrintableArea() {
        val lines = (1..40).map { line("A fairly long product name that has to wrap onto several lines number $it", 1250, "kg", 123456, "kg", 154320) }
        val doc = render(sale(lines))
        for (p in doc.pages) for (op in p.ops) when (op) {
            is TextOp -> {
                assertTrue(op.x >= PageSpec.A4.marginLeft - 0.01f)
                assertTrue(op.x + op.width <= PageSpec.A4.widthPt - PageSpec.A4.marginRight + 0.01f)
                assertTrue(op.y + 8f <= PageSpec.A4.heightPt - PageSpec.A4.marginBottom + 0.01f)
            }
            else -> Unit
        }
    }

    @Test fun pkrFormatting() {
        val t = texts(sale(listOf(line("Gold ring", 1000, "piece", 12500000, "piece", 12500000))))
        assertTrue("Rs. 125,000" in t)
        val t2 = texts(sale(listOf(line("Gift", 1000, "piece", 2545050, "piece", 2545050))))
        assertTrue("Rs. 25,450.50" in t2)
        assertTrue("Rs. 500" in texts(sale(listOf(line("X", 1000, "piece", 50000, "piece", 50000)))))
    }
}
