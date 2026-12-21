package com.hisabbook.app

import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.hisabbook.app.data.db.LedgerEntryEntity
import com.hisabbook.app.data.db.LedgerType
import com.hisabbook.app.data.docs.AndroidTextMeasurer
import com.hisabbook.app.data.docs.DocCanvasRenderer
import com.hisabbook.app.data.docs.DocFonts
import com.hisabbook.app.data.docs.DocumentOutput
import com.hisabbook.app.data.docs.ImageWriter
import com.hisabbook.app.data.docs.PdfWriter
import com.hisabbook.app.domain.Currency
import com.hisabbook.app.domain.DateRange
import com.hisabbook.app.domain.StatementBuilder
import com.hisabbook.app.domain.docs.DocLanguage
import com.hisabbook.app.domain.docs.DocLayouts
import com.hisabbook.app.domain.docs.PageSpec
import com.hisabbook.app.domain.docs.ShopInfo
import com.hisabbook.app.domain.docs.StatementData
import java.io.File
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Device/emulator test of the Android-only half of Stage 11 (PdfDocument, PdfRenderer, bitmaps, FileProvider).
 * WRITTEN BUT NOT EXECUTED: no Android SDK or emulator exists where Stage 11 was developed.
 * Run with: ./gradlew connectedDebugAndroidTest
 */
@RunWith(AndroidJUnit4::class)
class DocumentPipelineInstrumentedTest {

    private val ctx = InstrumentationRegistry.getInstrumentation().targetContext

    private fun data(n: Int): StatementData {
        val e = ArrayList<LedgerEntryEntity>()
        e += LedgerEntryEntity(1, 1, LedgerType.OPENING, 150000, 1_700_000_000_000)
        for (i in 1..n) e += LedgerEntryEntity(1L + i, 1, LedgerType.SALE, 1000L + i, 1_700_000_000_000 + i * 60_000L, billNumber = i.toLong(), saleId = i.toLong())
        return StatementData(ShopInfo("Test Shop", "0300-0000000"), null, Currency.PKR, "ST-0001-ALL-20261219", "احمد Raza",
            "0301-5550101", null, StatementBuilder.build(e, DateRange.All), emptyList(), 1_800_000_000_000, ZoneId.of("Asia/Karachi"))
    }

    private fun pdfFor(lang: DocLanguage, n: Int): Pair<File, Int> {
        val fonts = DocFonts(ctx)
        val laid = DocLayouts.statement(data(n), lang, PageSpec.A4, AndroidTextMeasurer(fonts, lang))
        val f = File(ctx.cacheDir, "documents").apply { mkdirs() }.resolve("it_${lang.tag}_$n.pdf")
        f.outputStream().use { PdfWriter.write(laid, DocCanvasRenderer(fonts, lang), it) }
        return f to laid.pageCount
    }

    @Test fun englishAndUrduStatementsBecomeReadablePdfsWithTheLaidOutPageCount() {
        for (lang in DocLanguage.entries) {
            val (file, pages) = pdfFor(lang, 300)
            assertTrue(pages > 3)
            ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { fd ->
                PdfRenderer(fd).use { r -> assertEquals(pages, r.pageCount) }
            }
        }
    }

    @Test fun imageExportHasA4ProportionsAtHighResolution() {
        val fonts = DocFonts(ctx)
        val laid = DocLayouts.statement(data(5), DocLanguage.URDU, PageSpec.A4, AndroidTextMeasurer(fonts, DocLanguage.URDU))
        val bmp = ImageWriter.render(laid.pages[0], DocCanvasRenderer(fonts, DocLanguage.URDU))
        assertEquals(1785, bmp.width, 2)
        assertTrue(bmp.height > 2400)
        bmp.recycle()
    }

    @Test fun fileProviderGivesAContentUriNotARawPath() {
        val (file, _) = pdfFor(DocLanguage.ENGLISH, 3)
        val uri = DocumentOutput.uriFor(ctx, file)
        assertEquals("content", uri.scheme)
        assertTrue(!uri.toString().contains(ctx.cacheDir.absolutePath))
    }
}
