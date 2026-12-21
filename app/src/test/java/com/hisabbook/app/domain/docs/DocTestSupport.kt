package com.hisabbook.app.domain.docs

import com.hisabbook.app.data.db.LedgerEntryEntity
import com.hisabbook.app.data.db.LedgerType
import com.hisabbook.app.domain.Currency
import com.hisabbook.app.domain.DateRange
import com.hisabbook.app.domain.SaleStatus
import com.hisabbook.app.domain.StatementBuilder
import java.time.LocalDateTime
import java.time.ZoneId

/** Deterministic metrics: every character is 0.5 em wide, isolates are zero width. No fonts needed. */
object FakeMeasurer : TextMeasurer {
    override fun width(text: String, style: TextStyle): Float =
        text.count { it != '\u2066' && it != '\u2069' } * style.sizePt * 0.5f

    override fun lineHeight(style: TextStyle): Float = style.sizePt * 1.35f
}

val PKT: ZoneId = ZoneId.of("Asia/Karachi")

fun millis(y: Int, mo: Int, d: Int, h: Int = 12, mi: Int = 0): Long =
    LocalDateTime.of(y, mo, d, h, mi).atZone(PKT).toInstant().toEpochMilli()

val SHOP = ShopInfo("Madina General Store", "0300-1234567", null)
val NOW: Long = millis(2026, 12, 19, 18, 16)

fun line(name: String, qtyMilli: Long, qtyUnit: String, rate: Long, rateUnit: String, gross: Long, discount: Long = 0) =
    ReceiptLine(name, qtyMilli, qtyUnit, rate, rateUnit, gross, discount, gross - discount)

fun sale(
    lines: List<ReceiptLine>,
    billNo: Long = 12,
    status: SaleStatus = SaleStatus.PAID,
    customer: String? = null,
    phone: String? = null,
    time: Long = millis(2026, 12, 18, 10, 5),
    billDiscount: Long = 0,
    paid: Long? = null,
    footer: String? = null,
    note: String? = null
): SaleReceiptData {
    val subtotal = lines.sumOf { it.grossMinor }
    val itemDisc = lines.sumOf { it.discountMinor }
    val total = subtotal - itemDisc - billDiscount
    val p = paid ?: total
    return SaleReceiptData(
        SHOP, footer, Currency.PKR, billNo, status, time, customer, phone, lines, subtotal, itemDisc, billDiscount,
        total, p, total - p, note, NOW, PKT
    )
}

private var nextId = 1L

fun ledger(type: LedgerType, amount: Long, time: Long, bill: Long? = null, sale: Long? = null, reversed: Boolean = false,
           note: String? = null, id: Long = nextId++, reverses: Long? = null) =
    LedgerEntryEntity(id, 1, type, amount, time, note, bill, sale, reverses, reversed)

fun statementData(
    entries: List<LedgerEntryEntity>,
    range: DateRange = DateRange.All,
    bills: List<StatementBill> = emptyList(),
    customer: String = "Ahmed",
    phone: String? = "0301-5550101",
    address: String? = null
): StatementData = StatementData(
    SHOP, null, Currency.PKR, "ST-0001-ALL-20261219", customer, phone, address,
    StatementBuilder.build(entries, range), bills, NOW, PKT
)
