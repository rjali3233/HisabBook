package com.hisabbook.app.domain.docs

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PrintSpecTest {
    @Test fun a4AndLetterMediaSizesConvertFromMilsToPoints() {
        val a4 = PageSpec.fromMils(8268, 11692)
        assertEquals(595.3f, a4.widthPt, 0.2f); assertEquals(841.8f, a4.heightPt, 0.2f)
        val letter = PageSpec.fromMils(8500, 11000)
        assertEquals(612f, letter.widthPt, 0.01f); assertEquals(792f, letter.heightPt, 0.01f)
    }

    @Test fun printerMinimumMarginsWinOverOurDefaultWhenLarger() {
        val s = PageSpec.fromMils(8500, 11000, minLeftMils = 800, minTopMils = 100, minRightMils = 100, minBottomMils = 100)
        assertEquals(57.6f, s.marginLeft, 0.01f)
        assertEquals(40f, s.marginTop, 0.01f)
    }

    @Test fun statementOnLetterPaperRepaginatesAndStaysInsideTheMargins() {
        val letter = PageSpec.fromMils(8500, 11000)
        val entries = (1..200).map { ledger(com.hisabbook.app.data.db.LedgerType.SALE, 1000L + it, millis(2026, 1, 1) + it * 60000L, bill = it.toLong(), sale = it.toLong(), id = 1000L + it) }
        val doc = DocLayouts.statement(statementData(entries), DocLanguage.ENGLISH, letter, FakeMeasurer)
        assertTrue(doc.pageCount > 2)
        for (p in doc.pages) {
            assertEquals(612f, p.widthPt, 0.01f)
            for (op in p.ops.filterIsInstance<TextOp>()) {
                assertTrue(op.x >= letter.marginLeft - 0.01f)
                assertTrue(op.x + op.width <= letter.widthPt - letter.marginRight + 0.01f)
            }
        }
    }
}
