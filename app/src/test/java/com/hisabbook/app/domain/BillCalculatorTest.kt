package com.hisabbook.app.domain

import com.hisabbook.app.data.db.BuiltInUnits
import com.hisabbook.app.data.db.UnitEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BillCalculatorTest {
    private val units: Map<String, UnitEntity> = BuiltInUnits.all.mapIndexed { i, u ->
        u.code to UnitEntity(i + 1L, u.code, u.name, u.symbol, u.dimension, u.toBase, true, u.sortOrder, 0)
    }.toMap()

    private fun u(code: String) = units.getValue(code)

    private fun m(rs: String) = Money.parseToMinor(rs)!!

    private fun line(
        key: Long, rateRs: String, rateUnit: String, qty: String, qtyUnit: String,
        discountRs: String = "0", purchaseRs: String? = null
    ) = BillLine(
        key = key, productId = key, productName = "P$key", unit = u(rateUnit), rateMinor = m(rateRs),
        catalogRateMinor = m(rateRs), qtyMilli = Quantity.parseMilli(qty)!!, qtyUnit = u(qtyUnit),
        discountMinor = m(discountRs), purchasePriceMinor = purchaseRs?.let(::m)
    )

    private fun codes(t: BillTotals) = t.issues.map { it.code }

    // ---- Spec case 6 and 7 ----

    @Test fun case6_bill_500_with_payment_200_leaves_300() {
        val t = BillCalculator.compute(listOf(line(1, "500", "piece", "1", "piece")), 0, m("200"), hasCustomer = true)
        assertTrue(t.isValid)
        assertEquals(m("500"), t.grandTotalMinor)
        assertEquals(m("200"), t.paidMinor)
        assertEquals(m("300"), t.remainingMinor)
        assertEquals(SaleStatus.PARTIAL, t.status)
    }

    @Test fun case7_additional_payment_100_leaves_200() {
        assertEquals(m("200"), PaymentMath.remainingAfter(m("300"), m("100")))
    }

    @Test fun laterPaymentRules() {
        assertEquals(0L, PaymentMath.remainingAfter(m("300"), m("300")))
        assertNull(PaymentMath.remainingAfter(m("300"), m("300.01")))
        assertNull(PaymentMath.remainingAfter(m("300"), 0))
        assertNull(PaymentMath.remainingAfter(m("300"), -5))
    }

    // ---- Totals ----

    @Test fun multipleLinesInDifferentUnits() {
        val lines = listOf(
            line(1, "170", "kg", "750", "g"),          // 127.50
            line(2, "220", "l", "500", "ml"),          // 110
            line(3, "30", "piece", "3", "piece")       // 90
        )
        val t = BillCalculator.compute(lines, 0, 0, hasCustomer = true)
        assertEquals(m("327.50"), t.subtotalMinor)
        assertEquals(m("327.50"), t.grandTotalMinor)
        assertEquals(m("327.50"), t.remainingMinor)
        assertEquals(SaleStatus.UNPAID, t.status)
    }

    @Test fun itemAndBillDiscountsReduceTheGrandTotal() {
        val lines = listOf(
            line(1, "170", "kg", "1", "kg", discountRs = "20"),   // net 150
            line(2, "100", "piece", "2", "piece")                 // net 200
        )
        val t = BillCalculator.compute(lines, m("50"), m("300"), hasCustomer = true)
        assertTrue(t.isValid)
        assertEquals(m("370"), t.subtotalMinor)
        assertEquals(m("20"), t.itemDiscountsMinor)
        assertEquals(m("50"), t.billDiscountMinor)
        assertEquals(m("70"), t.discountsMinor)
        assertEquals(m("300"), t.grandTotalMinor)
        assertEquals(SaleStatus.PAID, t.status)
        assertEquals(0L, t.remainingMinor)
    }

    @Test fun fullPaymentIsPaidAndCashSaleNeedsNoCustomer() {
        val t = BillCalculator.compute(listOf(line(1, "85", "piece", "1", "piece")), 0, m("85"), hasCustomer = false)
        assertTrue(t.isValid)
        assertEquals(SaleStatus.PAID, t.status)
    }

    // ---- Validation ----

    @Test fun creditSaleWithoutCustomerIsRejected() {
        val t = BillCalculator.compute(listOf(line(1, "85", "piece", "1", "piece")), 0, 0, hasCustomer = false)
        assertTrue(BillIssueCode.CustomerRequired in codes(t))
        val partial = BillCalculator.compute(listOf(line(1, "85", "piece", "1", "piece")), 0, m("10"), false)
        assertTrue(BillIssueCode.CustomerRequired in codes(partial))
    }

    @Test fun paymentCannotExceedTheTotal() {
        val t = BillCalculator.compute(listOf(line(1, "85", "piece", "1", "piece")), 0, m("85.01"), true)
        assertTrue(BillIssueCode.PaidExceedsTotal in codes(t))
        assertEquals(0L, t.remainingMinor)
    }

    @Test fun discountCannotExceedTheApplicableAmount() {
        val lines = listOf(line(1, "100", "piece", "1", "piece", discountRs = "100.01"))
        val t = BillCalculator.compute(lines, 0, 0, true)
        assertEquals(1L, t.issues.first { it.code == BillIssueCode.ItemDiscountTooHigh }.lineKey)

        val bill = BillCalculator.compute(listOf(line(1, "100", "piece", "1", "piece")), m("100.01"), 0, true)
        assertTrue(BillIssueCode.BillDiscountTooHigh in codes(bill))
    }

    @Test fun billDiscountIsLimitedToTheAmountAfterItemDiscounts() {
        val lines = listOf(line(1, "100", "piece", "1", "piece", discountRs = "40"))
        assertTrue(BillCalculator.compute(lines, m("60"), 0, true).issues.none { it.code == BillIssueCode.BillDiscountTooHigh })
        assertTrue(BillIssueCode.BillDiscountTooHigh in codes(BillCalculator.compute(lines, m("60.01"), 0, true)))
    }

    @Test fun emptyBillZeroQuantityAndZeroTotalAreRejected() {
        assertTrue(BillIssueCode.NoItems in codes(BillCalculator.compute(emptyList(), 0, 0, true)))
        val zeroQty = BillCalculator.compute(listOf(line(1, "100", "piece", "0", "piece")), 0, 0, true)
        assertTrue(BillIssueCode.InvalidQuantity in codes(zeroQty))
        val fullyDiscounted = BillCalculator.compute(listOf(line(1, "100", "piece", "1", "piece")), m("100"), 0, true)
        assertTrue(BillIssueCode.TotalNotPositive in codes(fullyDiscounted))
    }

    @Test fun negativeValuesAreRejected() {
        val l = line(1, "100", "piece", "1", "piece")
        assertTrue(BillIssueCode.InvalidQuantity in codes(BillCalculator.compute(listOf(l.copy(qtyMilli = -1000)), 0, 0, true)))
        assertTrue(BillIssueCode.InvalidQuantity in codes(BillCalculator.compute(listOf(l.copy(rateMinor = -1)), 0, 0, true)))
        assertTrue(BillIssueCode.ItemDiscountTooHigh in codes(BillCalculator.compute(listOf(l.copy(discountMinor = -1)), 0, 0, true)))
        assertTrue(BillIssueCode.BillDiscountTooHigh in codes(BillCalculator.compute(listOf(l), -1, 0, true)))
        assertTrue(BillIssueCode.PaidExceedsTotal in codes(BillCalculator.compute(listOf(l), 0, -1, true)))
    }

    @Test fun incompatibleSoldUnitIsFlaggedOnItsLine() {
        val l = line(7, "100", "kg", "1", "g").copy(qtyUnit = u("l"))
        val t = BillCalculator.compute(listOf(l), 0, 0, true)
        assertEquals(7L, t.issues.first { it.code == BillIssueCode.UnitMismatch }.lineKey)
    }

    @Test fun hugeAmountsAreReportedNotWrapped() {
        val big = line(1, "1", "mg", "1", "mg").copy(rateMinor = Long.MAX_VALUE, qtyMilli = Long.MAX_VALUE, qtyUnit = u("ton"))
        assertTrue(BillIssueCode.AmountTooLarge in codes(BillCalculator.compute(listOf(big), 0, 0, true)))
        val two = line(1, "1", "piece", "1", "piece").copy(rateMinor = Long.MAX_VALUE / 1000 * 1000 / 1000 * 900, qtyMilli = 1000)
        val t = BillCalculator.compute(listOf(two, two.copy(key = 2)), 0, 0, true)
        assertTrue(BillIssueCode.AmountTooLarge in codes(t))
    }

    // ---- Price snapshots, overrides and cost ----

    @Test fun priceOverrideIsDetectedPerLine() {
        val l = line(1, "100", "kg", "1", "kg")
        assertFalse(l.priceOverridden)
        assertTrue(l.copy(rateMinor = m("90")).priceOverridden)
        val t = BillCalculator.compute(listOf(l.copy(rateMinor = m("90"))), 0, 0, true)
        assertEquals(m("90"), t.grandTotalMinor)
    }

    @Test fun changingTheCatalogPriceDoesNotChangeAnAlreadyComputedBill() {
        val priced = line(1, "170", "kg", "500", "g")
        val before = BillCalculator.compute(listOf(priced), 0, 0, true)
        // The bill line carries its own rate snapshot; a new catalog price lives on a different object.
        val afterPriceChange = priced.copy(catalogRateMinor = m("999"))
        assertEquals(before.grandTotalMinor, BillCalculator.compute(listOf(afterPriceChange), 0, 0, true).grandTotalMinor)
    }

    @Test fun costIsKnownOnlyWhenEveryLineHasAPurchasePrice() {
        val withCost = line(1, "170", "kg", "500", "g", purchaseRs = "150")      // cost 75
        val withoutCost = line(2, "100", "piece", "1", "piece")
        assertEquals(m("75"), BillCalculator.compute(listOf(withCost), 0, 0, true).costMinor)
        assertNull(BillCalculator.compute(listOf(withCost, withoutCost), 0, 0, true).costMinor)
        assertEquals(m("75"), BillCalculator.compute(listOf(withCost), 0, 0, true).lines.single().costMinor)
    }

    @Test fun statusAndBillNumber() {
        assertEquals(SaleStatus.PAID, BillCalculator.statusFor(500, 500))
        assertEquals(SaleStatus.PARTIAL, BillCalculator.statusFor(500, 1))
        assertEquals(SaleStatus.UNPAID, BillCalculator.statusFor(500, 0))
        assertEquals("HB-00012", BillNumber.format(12))
        assertEquals("HB-123456", BillNumber.format(123456))
    }
}
