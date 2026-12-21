package com.hisabbook.app.data.docs

import android.content.Context
import android.graphics.Bitmap
import com.hisabbook.app.domain.RangeSelection
import com.hisabbook.app.domain.docs.DocLanguage
import com.hisabbook.app.domain.docs.DocLayouts
import com.hisabbook.app.domain.docs.DocNumbers
import com.hisabbook.app.domain.docs.DocumentIntegrityException
import com.hisabbook.app.domain.docs.LaidOutDocument
import com.hisabbook.app.domain.docs.PageSpec
import com.hisabbook.app.domain.docs.PaymentReceiptData
import com.hisabbook.app.domain.docs.ReportExportData
import com.hisabbook.app.domain.docs.ReportLayout
import com.hisabbook.app.domain.docs.ReportCsv
import com.hisabbook.app.domain.docs.DocFormat
import com.hisabbook.app.domain.docs.ReportStrings
import com.hisabbook.app.domain.docs.SaleReceiptData
import com.hisabbook.app.domain.docs.StatementData
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.time.ZoneId
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** What the user asked a document for. */
sealed interface DocRequest {
    data class Sale(val saleId: Long) : DocRequest
    data class Payment(val entryId: Long) : DocRequest
    data class Statement(val customerId: Long, val selection: RangeSelection) : DocRequest
    /** The Reports screen's period (and filters) as a PDF. */
    data class Report(val selection: RangeSelection) : DocRequest
}

/** The loaded facts a document is laid out from. Kept so the print adapter can re-paginate for any paper size. */
sealed interface DocSource {
    data class Sale(val data: SaleReceiptData) : DocSource
    data class Payment(val data: PaymentReceiptData) : DocSource
    data class Statement(val data: StatementData) : DocSource
    data class Report(val data: ReportExportData) : DocSource
}

enum class DocFailure { NotFound, MissingCustomer, NotAPayment, Inconsistent, OutOfSpace, RenderFailed }

class GeneratedDoc(
    val source: DocSource,
    val language: DocLanguage,
    val file: File,
    val pageCount: Int,
    val title: String,
    val customerName: String?,
    /** Bill/receipt/statement number for the preview header. */
    val number: String,
    val suggestedFileName: String,
    val urduFontMissing: Boolean
)

sealed interface DocGenResult {
    data class Ready(val doc: GeneratedDoc) : DocGenResult
    data class Failed(val reason: DocFailure) : DocGenResult
}

/**
 * Builds documents off the main thread. A preview is generated ONCE per (request, language) and kept as a file in
 * the app cache; recomposition never regenerates it. Old cache files are removed on every call.
 */
@Singleton
class DocumentService @Inject constructor(
    @ApplicationContext private val context: Context,
    private val data: DocumentDataRepository,
    private val reportExport: ReportExportRepository
) {
    private val fonts by lazy { DocFonts(context) }
    private val dir: File get() = File(context.cacheDir, CACHE_DIR).apply { mkdirs() }

    suspend fun load(request: DocRequest, zone: ZoneId = ZoneId.systemDefault()): DocDataResult<DocSource> {
        val now = System.currentTimeMillis()
        return when (request) {
            is DocRequest.Sale -> data.saleReceipt(request.saleId, now, zone).map { DocSource.Sale(it) }
            is DocRequest.Payment -> data.paymentReceipt(request.entryId, now, zone).map { DocSource.Payment(it) }
            is DocRequest.Statement -> data.statement(request.customerId, request.selection, now, zone).map { DocSource.Statement(it) }
            is DocRequest.Report -> when (val l = reportExport.load(request.selection, now, zone)) {
                is ReportExportLoad.Ready -> DocDataResult.Ready(DocSource.Report(l.data))
                ReportExportLoad.NoShop -> DocDataResult.NotFound
            }
        }
    }

    fun layout(source: DocSource, lang: DocLanguage, spec: PageSpec): LaidOutDocument {
        val m = AndroidTextMeasurer(fonts, lang)
        return when (source) {
            is DocSource.Sale -> DocLayouts.saleReceipt(source.data, lang, spec, m)
            is DocSource.Payment -> DocLayouts.paymentReceipt(source.data, lang, spec, m)
            is DocSource.Statement -> DocLayouts.statement(source.data, lang, spec, m)
            is DocSource.Report -> ReportLayout.report(source.data, lang, spec, m)
        }
    }

    fun renderer(lang: DocLanguage) = DocCanvasRenderer(fonts, lang)

    /** Lays the source out, writes the PDF to the cache and returns it. Never throws for expected failures. */
    suspend fun generate(source: DocSource, lang: DocLanguage): DocGenResult = withContext(Dispatchers.Default) {
        cleanOld()
        try {
            val laid = layout(source, lang, PageSpec.A4)
            val tmp = File(dir, UUID.randomUUID().toString() + ".part")
            try {
                FileOutputStream(tmp).use { PdfWriter.write(laid, renderer(lang), it) }
            } catch (e: IOException) {
                tmp.delete()
                return@withContext DocGenResult.Failed(if (isNoSpace(e)) DocFailure.OutOfSpace else DocFailure.RenderFailed)
            }
            val file = File(dir, UUID.randomUUID().toString() + ".pdf")
            if (!tmp.renameTo(file)) { tmp.delete(); return@withContext DocGenResult.Failed(DocFailure.RenderFailed) }
            DocGenResult.Ready(describe(source, lang, file, laid.pageCount))
        } catch (e: CancellationException) {
            throw e
        } catch (e: DocumentIntegrityException) {
            DocGenResult.Failed(DocFailure.Inconsistent)
        } catch (e: Exception) {
            DocGenResult.Failed(DocFailure.RenderFailed)
        }
    }

    /** PNG per page at 216 dpi, one page in memory at a time. Returns the files in page order. */
    suspend fun exportImages(doc: GeneratedDoc): List<File> = withContext(Dispatchers.Default) {
        val imgDir = File(dir, "images").apply { mkdirs() }
        val laid = layout(doc.source, doc.language, PageSpec.A4)
        val renderer = renderer(doc.language)
        val base = doc.suggestedFileName.removeSuffix(".pdf")
        laid.pages.mapIndexed { i, page ->
            val f = File(imgDir, "${base}_page_${i + 1}_${UUID.randomUUID().toString().take(6)}.png")
            val bmp = ImageWriter.render(page, renderer)
            try {
                FileOutputStream(f).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
            } finally {
                bmp.recycle()
            }
            f
        }
    }

    private fun describe(source: DocSource, lang: DocLanguage, file: File, pages: Int): GeneratedDoc {
        val urduMissing = lang == DocLanguage.URDU && fonts.urduFontMissing
        val s = com.hisabbook.app.domain.docs.DocStrings.of(lang)
        return when (source) {
            is DocSource.Sale -> GeneratedDoc(
                source, lang, file, pages, s.salesReceiptTitle, source.data.customerName,
                DocNumbers.saleReceipt(source.data.billNumber), DocNumbers.saleFileName(source.data.billNumber), urduMissing
            )
            is DocSource.Payment -> GeneratedDoc(
                source, lang, file, pages, s.paymentReceiptTitle, source.data.customerName,
                DocNumbers.paymentReceipt(source.data.receiptSequence), DocNumbers.paymentFileName(source.data.receiptSequence), urduMissing
            )
            is DocSource.Statement -> GeneratedDoc(
                source, lang, file, pages, s.statementTitle, source.data.customerName,
                source.data.statementNumber, DocNumbers.statementFileName(source.data.customerName), urduMissing
            )
            is DocSource.Report -> GeneratedDoc(
                source, lang, file, pages, ReportStrings.of(lang).title, null,
                DocFormat(lang, source.data.currency, source.data.zone).period(source.data.range),
                ReportCsv.fileName(source.data.range, source.data.zone, "pdf"), urduMissing
            )
        }
    }

    /** Removes cached documents older than a day so previews never pile up. */
    fun cleanOld(maxAgeMillis: Long = 24L * 3600_000L) {
        val cutoff = System.currentTimeMillis() - maxAgeMillis
        dir.walkTopDown().filter { it.isFile && it.lastModified() < cutoff }.forEach { it.delete() }
    }

    private fun isNoSpace(e: IOException) = e.message?.contains("ENOSPC", true) == true || e.message?.contains("No space", true) == true

    companion object { const val CACHE_DIR = "documents" }
}

private fun <A, B> DocDataResult<A>.map(f: (A) -> B): DocDataResult<B> = when (this) {
    is DocDataResult.Ready -> DocDataResult.Ready(f(data))
    DocDataResult.NotFound -> DocDataResult.NotFound
    DocDataResult.MissingCustomer -> DocDataResult.MissingCustomer
    DocDataResult.NotAPayment -> DocDataResult.NotAPayment
}
