package com.hisabbook.app.data.docs

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import com.hisabbook.app.domain.docs.DocLanguage
import com.hisabbook.app.domain.docs.FontWeight
import com.hisabbook.app.domain.docs.HAlign
import com.hisabbook.app.domain.docs.LaidOutDocument
import com.hisabbook.app.domain.docs.LaidOutPage
import com.hisabbook.app.domain.docs.LineOp
import com.hisabbook.app.domain.docs.RectOp
import com.hisabbook.app.domain.docs.TextMeasurer
import com.hisabbook.app.domain.docs.TextOp
import com.hisabbook.app.domain.docs.TextStyle
import java.io.OutputStream

/**
 * Typefaces for documents. Inter ships in assets/fonts (converted to TrueType so Skia embeds it in PDFs).
 * The Urdu font is looked up at assets/fonts/urdu_regular.ttf / urdu_bold.ttf (Noto Nastaliq Urdu or Noto Naskh
 * Arabic, both OFL). That file is NOT in the repository yet: when it is missing, [urduFontMissing] is true and
 * the system sans-serif is used, which on current Android devices falls back to a system Arabic-script font.
 */
class DocFonts(context: Context) {
    private val assets = context.applicationContext.assets
    private fun load(path: String): Typeface? = runCatching { Typeface.createFromAsset(assets, path) }.getOrNull()

    private val interRegular = load("fonts/inter_regular.ttf") ?: Typeface.SANS_SERIF
    private val interMedium = load("fonts/inter_medium.ttf") ?: interRegular
    private val interBold = load("fonts/inter_bold.ttf") ?: Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
    private val urduRegular = load("fonts/urdu_regular.ttf")
    private val urduBold = load("fonts/urdu_bold.ttf") ?: urduRegular

    val urduFontMissing: Boolean = urduRegular == null

    fun typeface(weight: FontWeight, lang: DocLanguage): Typeface = when {
        lang == DocLanguage.URDU && urduRegular != null ->
            if (weight == FontWeight.Bold) urduBold ?: urduRegular else urduRegular
        lang == DocLanguage.URDU -> Typeface.create(Typeface.SANS_SERIF, if (weight == FontWeight.Bold) Typeface.BOLD else Typeface.NORMAL)
        weight == FontWeight.Bold -> interBold
        weight == FontWeight.Medium -> interMedium
        else -> interRegular
    }
}

/** Real font metrics for the layout engine (Paint shapes Urdu text, so widths are those of the shaped text). */
class AndroidTextMeasurer(private val fonts: DocFonts, private val lang: DocLanguage) : TextMeasurer {
    private val paint = TextPaint(Paint.ANTI_ALIAS_FLAG)

    private fun prepare(style: TextStyle): TextPaint {
        paint.typeface = fonts.typeface(style.weight, lang)
        paint.textSize = style.sizePt
        return paint
    }

    override fun width(text: String, style: TextStyle): Float =
        prepare(style).measureText(text.replace("\u2066", "").replace("\u2069", ""))

    override fun lineHeight(style: TextStyle): Float {
        val fm = prepare(style).fontMetrics
        // Nastaliq fonts are tall: use the font's own ascent/descent, with a little leading.
        return (fm.descent - fm.ascent) * 1.08f
    }
}

/**
 * Draws laid-out pages. The same code serves the PDF writer, the image export and the print adapter, so what is
 * previewed, shared, exported and printed is one rendering. Text is shaped by the platform text engine
 * (StaticLayout) with the paragraph direction chosen by the layout; strings are never reversed here.
 */
class DocCanvasRenderer(private val fonts: DocFonts, private val lang: DocLanguage) {

    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG)

    fun draw(page: LaidOutPage, canvas: Canvas) {
        for (op in page.ops) when (op) {
            is LineOp -> {
                strokePaint.color = op.color; strokePaint.strokeWidth = op.widthPt
                canvas.drawLine(op.x1, op.y1, op.x2, op.y2, strokePaint)
            }
            is RectOp -> {
                if (op.fill != null) { fillPaint.color = op.fill; canvas.drawRect(op.x, op.y, op.x + op.w, op.y + op.h, fillPaint) }
                if (op.stroke != null) {
                    strokePaint.color = op.stroke; strokePaint.strokeWidth = op.strokeWidth
                    canvas.drawRect(op.x, op.y, op.x + op.w, op.y + op.h, strokePaint)
                }
            }
            is TextOp -> drawText(op, canvas)
        }
    }

    private fun drawText(op: TextOp, canvas: Canvas) {
        textPaint.typeface = fonts.typeface(op.style.weight, lang)
        textPaint.textSize = op.style.sizePt
        textPaint.color = op.style.color
        val heuristic = if (op.rtl) TextDirectionHeuristics.RTL else TextDirectionHeuristics.LTR
        // A single line, as wide as the text needs (never wrapped again here: the layout already wrapped it).
        val natural = Layout.getDesiredWidth(op.text, textPaint).let { kotlin.math.ceil(it.toDouble()).toInt() + 1 }
        val layout = StaticLayout.Builder.obtain(op.text, 0, op.text.length, textPaint, natural)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setTextDirection(heuristic)
            .setIncludePad(false)
            .setMaxLines(1)
            .setEllipsize(null)
            .build()
        val textWidth = natural.toFloat()
        // Safety net: a figure or word wider than its column is scaled down to fit, never clipped or overlapped.
        val scale = if (textWidth > op.width && op.width > 0f) op.width / textWidth else 1f
        val drawnWidth = textWidth * scale
        val x = when (op.align) {
            HAlign.Left -> op.x
            HAlign.Right -> op.x + op.width - drawnWidth
            HAlign.Center -> op.x + (op.width - drawnWidth) / 2f
        }
        canvas.save()
        canvas.translate(x, op.y)
        if (scale != 1f) canvas.scale(scale, 1f)
        layout.draw(canvas)
        canvas.restore()
    }
}

/** Writes pages to a PDF stream (android.graphics.pdf.PdfDocument, vector output, fonts embedded as subsets). */
object PdfWriter {
    fun write(doc: LaidOutDocument, renderer: DocCanvasRenderer, out: OutputStream) {
        val pdf = PdfDocument()
        try {
            doc.pages.forEachIndexed { i, p ->
                val info = PdfDocument.PageInfo.Builder(p.widthPt.toInt(), p.heightPt.toInt(), i + 1).create()
                val page = pdf.startPage(info)
                renderer.draw(p, page.canvas)
                pdf.finishPage(page)
            }
            pdf.writeTo(out)
        } finally {
            pdf.close()
        }
    }
}

/** One page to a bitmap at [scale] x 72 dpi (3 = 216 dpi: sharp, about 1785 x 2526 px for A4). */
object ImageWriter {
    const val DEFAULT_SCALE = 3f

    fun render(page: LaidOutPage, renderer: DocCanvasRenderer, scale: Float = DEFAULT_SCALE): Bitmap {
        val bmp = Bitmap.createBitmap((page.widthPt * scale).toInt(), (page.heightPt * scale).toInt(), Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(android.graphics.Color.WHITE)
        canvas.scale(scale, scale)
        renderer.draw(page, canvas)
        return bmp
    }
}
