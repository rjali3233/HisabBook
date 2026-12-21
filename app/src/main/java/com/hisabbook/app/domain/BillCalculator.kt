package com.hisabbook.app.domain

import com.hisabbook.app.data.db.UnitEntity

enum class SaleStatus { PAID, PARTIAL, UNPAID, REVERSED }

/**
 * One line of a bill. Everything needed to price it and to store an immutable snapshot is carried here, so a later
 * product price change can never reach a saved bill.
 *
 * @property unit the unit [rateMinor] refers to (the product's pricing unit)
 * @property catalogRateMinor the product's price when the line was added; a different [rateMinor] means the
 * shopkeeper overrode the price on this bill only
 * @property purchasePriceMinor cost per [unit] at the time of sale, null when unknown
 */
data class BillLine(
    val key: Long,
    val productId: Long,
    val productName: String,
    val unit: UnitEntity,
    val rateMinor: Long,
    val catalogRateMinor: Long,
    val qtyMilli: Long,
    val qtyUnit: UnitEntity,
    val discountMinor: Long = 0,
    val purchasePriceMinor: Long? = null,
    val trackStock: Boolean = false
) {
    val priceOverridden: Boolean get() = rateMinor != catalogRateMinor
}

enum class BillIssueCode {
    NoItems, InvalidQuantity, UnitMismatch, ItemDiscountTooHigh, BillDiscountTooHigh,
    PaidExceedsTotal, CustomerRequired, CustomerUnavailable, TotalNotPositive, AmountTooLarge,
    /** Raised by the save step (not by [BillCalculator]) when stock would go below zero and that is switched off. */
    InsufficientStock,
    /** Raised by the save step when the bill's business date is in the future or unusable. */
    InvalidDate
}

data class BillIssue(val code: BillIssueCode, val lineKey: Long? = null)

data class BillLineTotals(
    val key: Long,
    /** quantity x rate, before the item discount */
    val grossMinor: Long,
    val discountMinor: Long,
    val netMinor: Long,
    /** quantity x purchase price, null when the cost is unknown */
    val costMinor: Long?
)

data class BillTotals(
    val lines: List<BillLineTotals>,
    /** Sum of the item totals before any discount. */
    val subtotalMinor: Long,
    val itemDiscountsMinor: Long,
    val billDiscountMinor: Long,
    val grandTotalMinor: Long,
    val paidMinor: Long,
    val remainingMinor: Long,
    val status: SaleStatus,
    val issues: List<BillIssue>
) {
    val discountsMinor: Long get() = itemDiscountsMinor + billDiscountMinor
    val isValid: Boolean get() = issues.isEmpty()
    /** Total cost of the bill, or null when any line has no known purchase price. */
    val costMinor: Long? get() {
        if (lines.isEmpty() || lines.any { it.costMinor == null }) return null
        return try {
            lines.fold(0L) { acc, l -> Math.addExact(acc, l.costMinor!!) }
        } catch (e: ArithmeticException) {
            null
        }
    }
}

/**
 * The only place bill arithmetic happens. The billing screen uses it for the live total and the database layer
 * recomputes with it before saving, so what is shown and what is stored cannot disagree.
 *
 *   Subtotal         = sum of item totals (quantity x rate)
 *   Grand total      = Subtotal - item discounts - bill discount
 *   Remaining        = Grand total - amount paid
 */
object BillCalculator {

    fun compute(
        lines: List<BillLine>,
        billDiscountMinor: Long,
        paidMinor: Long,
        hasCustomer: Boolean
    ): BillTotals {
        val issues = mutableListOf<BillIssue>()
        if (lines.isEmpty()) issues += BillIssue(BillIssueCode.NoItems)

        var overflow = false
        val lineTotals = lines.map { line ->
            var gross = 0L
            if (line.qtyMilli <= 0) {
                issues += BillIssue(BillIssueCode.InvalidQuantity, line.key)
            } else when (val r = PriceCalculator.lineTotal(line.rateMinor, line.unit, line.qtyMilli, line.qtyUnit)) {
                is LineTotal.Ok -> gross = r.minor
                LineTotal.IncompatibleUnits -> issues += BillIssue(BillIssueCode.UnitMismatch, line.key)
                LineTotal.InvalidInput -> issues += BillIssue(BillIssueCode.InvalidQuantity, line.key)
                LineTotal.Overflow -> overflow = true
            }
            if (line.discountMinor < 0 || line.discountMinor > gross) {
                issues += BillIssue(BillIssueCode.ItemDiscountTooHigh, line.key)
            }
            val discount = line.discountMinor.coerceIn(0, gross)
            val cost = line.purchasePriceMinor?.let {
                (PriceCalculator.lineTotal(it, line.unit, line.qtyMilli, line.qtyUnit) as? LineTotal.Ok)?.minor
            }
            BillLineTotals(line.key, gross, discount, gross - discount, cost)
        }

        var subtotal = 0L
        var itemDiscounts = 0L
        var net = 0L
        try {
            lineTotals.forEach {
                subtotal = Math.addExact(subtotal, it.grossMinor)
                itemDiscounts = Math.addExact(itemDiscounts, it.discountMinor)
                net = Math.addExact(net, it.netMinor)
            }
        } catch (e: ArithmeticException) {
            overflow = true
        }
        if (overflow) {
            issues += BillIssue(BillIssueCode.AmountTooLarge)
            return BillTotals(lineTotals, 0, 0, 0, 0, 0, 0, SaleStatus.UNPAID, issues)
        }

        if (billDiscountMinor < 0 || billDiscountMinor > net) issues += BillIssue(BillIssueCode.BillDiscountTooHigh)
        val billDiscount = billDiscountMinor.coerceIn(0, net)
        val grand = net - billDiscount

        if (lines.isNotEmpty() && grand <= 0 && issues.none { it.code == BillIssueCode.BillDiscountTooHigh }) {
            issues += BillIssue(BillIssueCode.TotalNotPositive)
        }
        if (paidMinor < 0 || paidMinor > grand) issues += BillIssue(BillIssueCode.PaidExceedsTotal)
        val paid = paidMinor.coerceIn(0, grand)
        val remaining = grand - paid
        if (remaining > 0 && !hasCustomer) issues += BillIssue(BillIssueCode.CustomerRequired)

        return BillTotals(
            lines = lineTotals,
            subtotalMinor = subtotal,
            itemDiscountsMinor = itemDiscounts,
            billDiscountMinor = billDiscount,
            grandTotalMinor = grand,
            paidMinor = paid,
            remainingMinor = remaining,
            status = statusFor(grand, paid),
            issues = issues
        )
    }

    fun statusFor(totalMinor: Long, paidMinor: Long): SaleStatus = when {
        paidMinor >= totalMinor -> SaleStatus.PAID
        paidMinor <= 0 -> SaleStatus.UNPAID
        else -> SaleStatus.PARTIAL
    }
}

object BillNumber {
    /** 12 -> "HB-00012". The number itself is stored as an integer; this is only for display and receipts. */
    fun format(number: Long): String = "HB-" + number.toString().padStart(5, '0')
}

/** Later payments against an outstanding amount (used by Stage 9). */
object PaymentMath {
    /** Remaining amount after a payment, or null when the payment is not positive or larger than what is owed. */
    fun remainingAfter(remainingMinor: Long, paymentMinor: Long): Long? =
        if (paymentMinor <= 0 || paymentMinor > remainingMinor) null else remainingMinor - paymentMinor
}
