import com.hisabbook.app.data.db.LedgerEntryEntity
import com.hisabbook.app.data.db.LedgerType
import com.hisabbook.app.domain.Currency
import com.hisabbook.app.domain.DateRange
import com.hisabbook.app.domain.SaleStatus
import com.hisabbook.app.domain.StatementBuilder
import com.hisabbook.app.domain.docs.*
import java.awt.Font
import java.awt.font.FontRenderContext
import java.awt.font.TextLayout
import java.io.File
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * JVM REFERENCE harness for Stage 11 (not part of the app). It lays real sample documents out with the same
 * DocLayouts the app uses, measuring text with real fonts (Inter, and FreeSerif for Urdu because no Urdu font
 * exists on this machine), and dumps the draw operations as JSON. tools/render_ops_to_pdf.js then prints them to
 * PDF with Chromium so the layout, pagination, RTL mirroring and numbers can be inspected in a real PDF viewer.
 * The Android PdfDocument renderer is NOT exercised by this.
 */
private val PKT: ZoneId = ZoneId.of("Asia/Karachi")
private fun ms(y: Int, mo: Int, d: Int, h: Int = 12, mi: Int = 0) =
    LocalDateTime.of(y, mo, d, h, mi).atZone(PKT).toInstant().toEpochMilli()

class AwtMeasurer(private val urdu: Boolean) : TextMeasurer {
    private val frc = FontRenderContext(null, true, true)
    private val cache = HashMap<Triple<FontWeight, Float, Boolean>, Font>()
    private fun font(style: TextStyle, arabic: Boolean): Font = cache.getOrPut(Triple(style.weight, style.sizePt, arabic)) {
        val file = if (arabic) "/usr/share/fonts/truetype/freefont/" + (if (style.weight == FontWeight.Bold) "FreeSerifBold.ttf" else "FreeSerif.ttf")
        else "/usr/share/fonts/opentype/inter/Inter-" + when (style.weight) { FontWeight.Bold -> "Bold"; FontWeight.Medium -> "Medium"; else -> "Regular" } + ".otf"
        Font.createFont(Font.TRUETYPE_FONT, File(file)).deriveFont(style.sizePt)
    }
    override fun width(text: String, style: TextStyle): Float {
        val clean = text.replace("\u2066", "").replace("\u2069", "")
        if (clean.isEmpty()) return 0f
        val arabic = clean.any { it.code in 0x0600..0x06FF }
        return TextLayout(clean, font(style, arabic), frc).advance
    }
    override fun lineHeight(style: TextStyle): Float = style.sizePt * (if (urdu) 1.7f else 1.38f)
}

private fun esc(s: String) = buildString {
    for (c in s) when {
        c == '"' -> append("\\\""); c == '\\' -> append("\\\\"); c == '\n' -> append("\\n")
        c.code < 32 || c.code in 0x2066..0x2069 -> append(String.format("\\u%04x", c.code))
        else -> append(c)
    }
}

private fun toJson(doc: LaidOutDocument): String = buildString {
    append("{\"title\":\"").append(esc(doc.title)).append("\",\"rtl\":").append(doc.lang.isRtl).append(",\"pages\":[")
    doc.pages.forEachIndexed { pi, p ->
        if (pi > 0) append(',')
        append("{\"w\":${p.widthPt},\"h\":${p.heightPt},\"ops\":[")
        p.ops.forEachIndexed { oi, op ->
            if (oi > 0) append(',')
            when (op) {
                is TextOp -> append("{\"t\":\"text\",\"s\":\"${esc(op.text)}\",\"x\":${op.x},\"y\":${op.y},\"w\":${op.width},\"a\":\"${op.align}\",\"size\":${op.style.sizePt},\"wt\":\"${op.style.weight}\",\"c\":${op.style.color.toLong() and 0xFFFFFFFFL},\"rtl\":${op.rtl}}")
                is LineOp -> append("{\"t\":\"line\",\"x1\":${op.x1},\"y1\":${op.y1},\"x2\":${op.x2},\"y2\":${op.y2},\"w\":${op.widthPt},\"c\":${op.color.toLong() and 0xFFFFFFFFL}}")
                is RectOp -> append("{\"t\":\"rect\",\"x\":${op.x},\"y\":${op.y},\"w\":${op.w},\"h\":${op.h},\"fill\":${op.fill?.toLong()?.and(0xFFFFFFFFL) ?: "null"},\"stroke\":${op.stroke?.toLong()?.and(0xFFFFFFFFL) ?: "null"},\"sw\":${op.strokeWidth}}")
            }
        }
        append("]}")
    }
    append("]}")
}

fun main(args: Array<String>) {
    val out = File(args[0]); out.mkdirs()
    val now = ms(2026, 12, 19, 18, 16)
    val shop = ShopInfo("Madina General Store", "0300-1234567", null)
    val spec = PageSpec.A4

    fun write(name: String, doc: LaidOutDocument) {
        File(out, "$name.json").writeText(toJson(doc))
        println("$name: ${doc.pageCount} page(s)")
    }

    // ---- sales receipt: the spec's own unit examples plus a discount and a partial payment ----
    fun receipt(lang: DocLanguage): LaidOutDocument {
        val lines = listOf(
            ReceiptLine(if (lang.isRtl) "چینی" else "Sugar", 750000, "g", 17000, "kg", 12750, 0, 12750),
            ReceiptLine(if (lang.isRtl) "دودھ" else "Milk", 500000, "ml", 22000, "L", 11000, 0, 11000),
            ReceiptLine(if (lang.isRtl) "انڈے" else "Eggs", 6000, "piece", 3500, "piece", 21000, 0, 21000),
            ReceiptLine(if (lang.isRtl) "کوکنگ آئل" else "Cooking oil", 2500, "L", 52000, "L", 130000, 5000, 125000),
            ReceiptLine(if (lang.isRtl) "چاول بیسمتی" else "Basmati rice", 1250, "kg", 36000, "kg", 45000, 0, 45000)
        )
        val subtotal = lines.sumOf { it.grossMinor }; val itemDisc = lines.sumOf { it.discountMinor }
        val billDisc = 1000L; val total = subtotal - itemDisc - billDisc; val paid = 100000L
        val d = SaleReceiptData(shop, if (lang.isRtl) "خریداری کے 3 دن کے اندر تبدیلی ممکن ہے" else "Goods can be exchanged within 3 days",
            Currency.PKR, 12, SaleStatus.PARTIAL, ms(2026, 12, 18, 10, 5),
            if (lang.isRtl) "احمد رضا" else "Ahmed Raza", "0301-5550101", lines, subtotal, itemDisc, billDisc, total, paid, total - paid,
            null, now, PKT)
        return DocLayouts.saleReceipt(d, lang, spec, AwtMeasurer(lang.isRtl))
    }
    write("sale_receipt_en", receipt(DocLanguage.ENGLISH))
    write("sale_receipt_ur", receipt(DocLanguage.URDU))

    // ---- payment receipt: previous Rs. 2,500, received Rs. 1,000, remaining Rs. 1,500 (spec example) ----
    fun payment(lang: DocLanguage): LaidOutDocument {
        val entries = listOf(
            LedgerEntryEntity(1, 1, LedgerType.OPENING, 250000, ms(2026, 11, 1)),
            LedgerEntryEntity(2, 1, LedgerType.PAYMENT, -100000, ms(2026, 12, 15, 16, 40), note = if (lang.isRtl) "ایزی پیسہ کے ذریعے" else "Easypaisa transfer")
        )
        val pos = PaymentBalances.positionOf(entries, 2)!!
        val d = PaymentReceiptData(shop, null, Currency.PKR, 1, if (lang.isRtl) "احمد رضا" else "Ahmed", "0301-5550101", pos.entry.entryTime,
            pos.previousBalanceMinor, pos.amountMinor, pos.remainingBalanceMinor, pos.entry.note, false, now, PKT)
        return DocLayouts.paymentReceipt(d, lang, spec, AwtMeasurer(lang.isRtl))
    }
    write("payment_receipt_en", payment(DocLanguage.ENGLISH))
    write("payment_receipt_ur", payment(DocLanguage.URDU))

    // ---- statement: Dec 2026 slice of a long history (several pages) ----
    fun statement(lang: DocLanguage, n: Int, range: DateRange): LaidOutDocument {
        val e = ArrayList<LedgerEntryEntity>()
        var id = 1L
        e += LedgerEntryEntity(id++, 1, LedgerType.OPENING, 180000, ms(2026, 1, 1))
        for (i in 1..n) {
            val t = ms(2026, 6, 1) + i * 5_400_000L
            when {
                i % 7 == 0 -> e += LedgerEntryEntity(id++, 1, LedgerType.PAYMENT, -(50000L + i * 100), t, note = if (i % 14 == 0) "Easypaisa" else null)
                i % 31 == 0 -> e += LedgerEntryEntity(id++, 1, LedgerType.ADJUSTMENT, -1500, t, note = if (lang.isRtl) "رعایت" else "Rounding discount")
                else -> e += LedgerEntryEntity(id++, 1, LedgerType.SALE, 12000L + i * 37, t, billNumber = i.toLong(), saleId = i.toLong())
            }
        }
        val bills = listOf(StatementBill(900, 901, ms(2026, 12, 10, 11, 0), 45000, 45000, 0, SaleStatus.PAID))
        val data = StatementData(shop, null, Currency.PKR, DocNumbers.statement(1, range, now, PKT),
            if (lang.isRtl) "احمد رضا" else "Ahmed Raza", "0301-5550101", "Street 5, Model Town, Lahore",
            StatementBuilder.build(e, range), bills, now, PKT)
        return DocLayouts.statement(data, lang, spec, AwtMeasurer(lang.isRtl))
    }
    val december = DateRange(ms(2026, 6, 1, 0), ms(2026, 7, 1, 0))
    write("statement_en", statement(DocLanguage.ENGLISH, 420, december))
    write("statement_ur", statement(DocLanguage.URDU, 420, december))
    write("statement_small_en", statement(DocLanguage.ENGLISH, 12, DateRange(ms(2026, 6, 1, 0), ms(2026, 6, 3, 0))))
}
