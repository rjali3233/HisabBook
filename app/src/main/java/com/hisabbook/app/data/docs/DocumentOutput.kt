package com.hisabbook.app.data.docs

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import android.print.pdf.PrintedPdfDocument
import androidx.core.content.FileProvider
import com.hisabbook.app.domain.docs.DocLanguage
import com.hisabbook.app.domain.docs.LaidOutDocument
import com.hisabbook.app.domain.docs.PageSpec
import java.io.File
import java.io.FileOutputStream
import java.io.IOException

/** Share / save / print entry points. Nothing here claims success: it only starts the system flow. */
object DocumentOutput {

    fun authority(context: Context) = context.packageName + ".fileprovider"

    /** content:// URI for a cache file. The raw file path is never exposed to the receiving app. */
    fun uriFor(context: Context, file: File): Uri = FileProvider.getUriForFile(context, authority(context), file)

    /**
     * Opens the Android share sheet (WhatsApp, Gmail, Bluetooth, Nearby Share and every other installed target).
     * Returns false when no app can receive the file. True only means the sheet was opened.
     */
    fun share(context: Context, files: List<File>, mime: String, subject: String, chooserTitle: String): Boolean {
        if (files.isEmpty()) return false
        val uris = ArrayList(files.map { uriFor(context, it) })
        val send = if (uris.size == 1) Intent(Intent.ACTION_SEND).apply { putExtra(Intent.EXTRA_STREAM, uris[0]) }
        else Intent(Intent.ACTION_SEND_MULTIPLE).apply { putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris) }
        send.type = mime
        send.putExtra(Intent.EXTRA_SUBJECT, subject)
        send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        send.clipData = ClipData.newRawUri(subject, uris[0]).also { cd -> uris.drop(1).forEach { cd.addItem(ClipData.Item(it)) } }
        return try {
            val chooser = Intent.createChooser(send, chooserTitle).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            if (context !is android.app.Activity) chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(chooser)
            true
        } catch (e: ActivityNotFoundException) {
            false
        }
    }

    sealed interface SaveResult {
        data object Saved : SaveResult
        data object OutOfSpace : SaveResult
        data object Failed : SaveResult
    }

    /** Copies [source] into the location the user chose with the system file picker (Storage Access Framework). */
    fun copyTo(context: Context, source: File, destination: Uri): SaveResult = try {
        val out = context.contentResolver.openOutputStream(destination, "w") ?: return SaveResult.Failed
        out.use { o -> source.inputStream().use { it.copyTo(o) } }
        SaveResult.Saved
    } catch (e: IOException) {
        if (e.message?.contains("ENOSPC", true) == true || e.message?.contains("No space", true) == true) SaveResult.OutOfSpace
        else SaveResult.Failed
    } catch (e: SecurityException) {
        SaveResult.Failed
    }

    /** Starts the Android print framework. The document is re-paginated for the paper the user picks. */
    fun print(context: Context, jobName: String, adapter: PrintDocumentAdapter) {
        val pm = context.getSystemService(Context.PRINT_SERVICE) as PrintManager
        pm.print(jobName, adapter, PrintAttributes.Builder().setMediaSize(PrintAttributes.MediaSize.ISO_A4).build())
    }
}

/**
 * Print adapter: lays the document out again for the selected media size and margins (so tables never clip and
 * headers repeat on every page), then draws it into a PrintedPdfDocument.
 */
class DocumentPrintAdapter(
    private val context: Context,
    private val service: DocumentService,
    private val doc: GeneratedDoc,
    private val jobName: String
) : PrintDocumentAdapter() {

    private var laid: LaidOutDocument? = null
    private var attrs: PrintAttributes? = null

    override fun onLayout(
        old: PrintAttributes?, new: PrintAttributes, cancel: CancellationSignal?,
        callback: LayoutResultCallback, extras: android.os.Bundle?
    ) {
        if (cancel?.isCanceled == true) { callback.onLayoutCancelled(); return }
        try {
            val media = new.mediaSize ?: PrintAttributes.MediaSize.ISO_A4
            val m = new.minMargins ?: PrintAttributes.Margins(0, 0, 0, 0)
            val spec = PageSpec.fromMils(media.widthMils, media.heightMils, m.leftMils, m.topMils, m.rightMils, m.bottomMils)
            // getMediaSize() is already oriented (landscape gives width > height), so it is used as given.
            val finalSpec = spec
            laid = service.layout(doc.source, doc.language, finalSpec)
            attrs = new
            val info = PrintDocumentInfo.Builder(jobName)
                .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                .setPageCount(laid!!.pageCount)
                .build()
            callback.onLayoutFinished(info, old != new)
        } catch (e: Exception) {
            callback.onLayoutFailed(null)
        }
    }

    override fun onWrite(
        pages: Array<out PageRange>, destination: ParcelFileDescriptor, cancel: CancellationSignal?,
        callback: WriteResultCallback
    ) {
        val doc2 = laid
        val a = attrs
        if (doc2 == null || a == null) { callback.onWriteFailed(null); return }
        val pdf = PrintedPdfDocument(context, a)
        try {
            val renderer = service.renderer(doc.language)
            doc2.pages.forEachIndexed { i, p ->
                if (cancel?.isCanceled == true) { callback.onWriteCancelled(); return }
                if (inRanges(pages, i)) {
                    val page = pdf.startPage(i)
                    // PrintedPdfDocument pages are in 1/72 inch already; our layout is in points too.
                    renderer.draw(p, page.canvas)
                    pdf.finishPage(page)
                }
            }
            FileOutputStream(destination.fileDescriptor).use { pdf.writeTo(it) }
            callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
        } catch (e: Exception) {
            callback.onWriteFailed(null)
        } finally {
            pdf.close()
        }
    }

    private fun inRanges(ranges: Array<out PageRange>, index: Int) =
        ranges.any { it == PageRange.ALL_PAGES || (index >= it.start && index <= it.end) }
}
