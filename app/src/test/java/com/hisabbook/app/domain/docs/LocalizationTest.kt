package com.hisabbook.app.domain.docs

import com.hisabbook.app.data.db.LedgerType
import com.hisabbook.app.domain.Currency
import com.hisabbook.app.domain.DateRange
import com.hisabbook.app.domain.SaleStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalizationTest {

    private val LRI = "\u2066"
    private val PDI = "\u2069"

    private fun sale(lang: DocLanguage) = DocLayouts.saleReceipt(
        sale(
            listOf(line("چینی", 750000, "g", 17000, "kg", 12750), line("Milk", 500000, "ml", 22000, "L", 11000)),
            status = SaleStatus.PARTIAL, customer = "احمد Raza", phone = "0301-5550101", paid = 10000
        ),
        lang, PageSpec.A4, FakeMeasurer
    )

    @Test fun everyStringExistsInBothLanguagesAndNoneAreBlank() {
        val fields = DocStrings::class.java.declaredFields.filter { it.type == String::class.java }
        assertTrue(fields.size > 60)
        for (f in fields) {
            f.isAccessible = true
            val en = f.get(DocStrings.English) as String
            val ur = f.get(DocStrings.Urdu) as String
            assertTrue("${f.name} blank (en)", en.isNotBlank())
            assertTrue("${f.name} blank (ur)", ur.isNotBlank())
        }
    }

    @Test fun urduStringsAreRealUrduNotTransliteratedEnglish() {
        val ur = DocStrings.Urdu
        for (s in listOf(ur.salesReceiptTitle, ur.paymentReceiptTitle, ur.statementTitle, ur.grandTotal, ur.colProduct, ur.openingBalance)) {
            assertTrue(s, s.any { it in '\u0600'..'\u06FF' })
        }
        assertEquals("صفحہ 2 از 5", ur.pageOf(2, 5))
        assertEquals("#", ur.colNo)
    }

    @Test fun englishDocumentIsLeftToRightWithoutIsolates() {
        val doc = sale(DocLanguage.ENGLISH)
        val ops = doc.pages.flatMap { it.ops }.filterIsInstance<TextOp>()
        assertTrue(ops.none { it.rtl })
        assertTrue(ops.none { it.text.contains(LRI) })
        assertEquals(DocLanguage.ENGLISH, doc.lang)
    }

    @Test fun urduDocumentIsRightToLeftAndAmountsAndPhonesAreIsolatedLtr() {
        val doc = sale(DocLanguage.URDU)
        val ops = doc.pages.flatMap { it.ops }.filterIsInstance<TextOp>()
        assertTrue(ops.all { it.rtl })
        val texts = ops.map { it.text }
        assertTrue(texts.contains(LRI + "0301-5550101" + PDI))
        assertTrue(texts.contains(LRI + "Rs. 127.50" + PDI))
        assertTrue(texts.contains(LRI + "Rs. 170/kg" + PDI))
        assertTrue(texts.contains(LRI + "750" + PDI))
        // Urdu words are untouched: not reversed, not transliterated
        assertTrue(texts.contains("چینی"))
        assertTrue(texts.contains("فروخت کی رسید"))
        assertTrue(texts.contains("احمد Raza"))
    }

    @Test fun urduHeaderLabelsStartOnTheRightAndAmountsEndOnTheLeft() {
        val ops = sale(DocLanguage.URDU).pages[0].ops.filterIsInstance<TextOp>()
        val shop = ops.first { it.text == SHOP.name }
        assertEquals(HAlign.Right, shop.align)                      // shop name starts at the right edge
        assertTrue(shop.x + shop.width > PageSpec.A4.widthPt / 2)
        val title = ops.first { it.text == "فروخت کی رسید" }
        assertEquals(HAlign.Left, title.align)                      // title sits at the left (End) side
        assertTrue(title.x < PageSpec.A4.widthPt / 2)
    }

    @Test fun urduTableColumnsAreMirrored() {
        val en = sale(DocLanguage.ENGLISH).pages[0].ops.filterIsInstance<TextOp>()
        val ur = sale(DocLanguage.URDU).pages[0].ops.filterIsInstance<TextOp>()
        // English: "#" first column at the left, "Amount" last column at the right.
        val enNo = en.first { it.text == "#" }; val enAmt = en.first { it.text == "Amount" }
        assertTrue(enNo.x < enAmt.x)
        // Urdu: the first column ("نمبر") is at the right, the amount column at the left.
        val urNo = ur.first { it.text == "#" }; val urAmt = ur.first { it.text == "رقم" }
        assertTrue(urNo.x > urAmt.x)
        // amount figures are End-aligned = left edge of their column in Urdu
        val figure = ur.first { it.text == LRI + "Rs. 127.50" + PDI }
        assertEquals(HAlign.Left, figure.align)
        val enFigure = en.first { it.text == "Rs. 127.50" }
        assertEquals(HAlign.Right, enFigure.align)
    }

    @Test fun urduStatementKeepsDebitCreditBalanceOrderMirrored() {
        val entries = listOf(ledger(LedgerType.OPENING, 10000, millis(2026, 9, 1), id = 1), ledger(LedgerType.SALE, 5000, millis(2026, 11, 1), bill = 1, sale = 1, id = 2))
        val doc = DocLayouts.statement(statementData(entries), DocLanguage.URDU, PageSpec.A4, FakeMeasurer)
        val ops = doc.pages[0].ops.filterIsInstance<TextOp>()
        val date = ops.first { it.text.startsWith("تاریخ") && it.text.contains("/") }
        val debit = ops.first { it.text == "ڈیبٹ" }
        val balance = ops.first { it.text == "بیلنس" && it.y == debit.y }
        assertTrue("date column must be right of debit", date.x > debit.x)
        assertTrue("debit must be right of balance", debit.x > balance.x)
        assertTrue(ops.any { it.text == LRI + "01/11/2026" + PDI })
        assertTrue(ops.any { it.text == LRI + "Rs. 150" + PDI })
    }

    @Test fun pkrFormattingIsIdenticalInBothLanguagesExceptForIsolates() {
        val en = DocFormat(DocLanguage.ENGLISH, Currency.PKR, PKT)
        val ur = DocFormat(DocLanguage.URDU, Currency.PKR, PKT)
        for (v in listOf(50000L, 125000L, 2545050L, 12500000L)) {
            assertEquals(en.money(v), ur.money(v).removePrefix(LRI).removeSuffix(PDI))
        }
        assertEquals("Rs. 25,450.50", en.money(2545050))
        assertEquals("Rs. 125,000", en.money(12500000))
    }

    @Test fun urduDatesAndTimesUseLatinDigitsAnd24HourClock() {
        val ur = DocFormat(DocLanguage.URDU, Currency.PKR, PKT)
        assertEquals(LRI + "18/12/2026" + PDI, ur.date(millis(2026, 12, 18, 21, 5)))
        assertEquals(LRI + "21:05" + PDI, ur.time(millis(2026, 12, 18, 21, 5)))
        val en = DocFormat(DocLanguage.ENGLISH, Currency.PKR, PKT)
        assertEquals("09:05 PM", en.time(millis(2026, 12, 18, 21, 5)))
        assertEquals("Date unavailable", en.date(0))
        assertEquals("تاریخ دستیاب نہیں", ur.date(0))
    }

    @Test fun wrappingNeverSplitsAnIsolatedAmountAndNeverReversesUrdu() {
        val b = DocBuilder(PageSpec.A4, FakeMeasurer, true)
        val text = "کاؤنٹر پر ادا " + LRI + "Rs. 1,250.50" + PDI + " بل کی کل رقم " + LRI + "Rs. 9,999" + PDI
        val lines = b.wrap(text, TextStyle(8.5f), 70f)
        assertTrue(lines.size > 1)
        for (l in lines) assertEquals(l.count { it == '\u2066' }, l.count { it == '\u2069' })
        assertEquals(text.replace(" ", ""), lines.joinToString("").replace(" ", ""))
    }

    @Test fun urduStatementAndPaymentReceiptLayOutWithoutErrors() {
        val entries = listOf(ledger(LedgerType.OPENING, 250000, millis(2026, 9, 1), id = 1), ledger(LedgerType.PAYMENT, -100000, millis(2026, 11, 1), id = 2))
        val pos = PaymentBalances.positionOf(entries, 2)!!
        val d = PaymentReceiptData(SHOP, "شکریہ", Currency.PKR, 1, "احمد", "0301-5550101", pos.entry.entryTime,
            pos.previousBalanceMinor, pos.amountMinor, pos.remainingBalanceMinor, null, false, NOW, PKT)
        val doc = DocLayouts.paymentReceipt(d, DocLanguage.URDU, PageSpec.A4, FakeMeasurer)
        val t = doc.pages.flatMap { it.texts }
        assertTrue("ادائیگی کی رسید" in t && "سابقہ بیلنس" in t && "وصول شدہ ادائیگی" in t && "باقی بیلنس" in t)
        assertTrue(LRI + "Rs. 2,500" + PDI in t && LRI + "Rs. 1,500" + PDI in t)
        assertFalse(t.any { it.contains("\uFFFD") })
    }

    @Test fun anUrduWordOrAmountTooWideForItsColumnIsNeverSplit() {
        val b = DocBuilder(PageSpec.A4, FakeMeasurer, true)
        assertEquals(listOf("اختتامی"), b.wrap("اختتامی", TextStyle(8.5f), 10f))
        val amount = LRI + "Rs. 12,345,678,901.50" + PDI
        assertEquals(listOf(amount), b.wrap(amount, TextStyle(8.5f), 20f))
        // a plain over-long Latin word is still split so it cannot run off the page
        assertTrue(b.wrap("Supercalifragilisticexpialidocious", TextStyle(8.5f), 40f).size > 1)
    }
}
