package com.hisabbook.app.domain.docs

/*
 * Stage 11 layout engine. Renderer-agnostic: a document is laid out into pages of simple draw operations
 * (text, rules, rectangles) in PDF points (1/72 inch, origin top-left). The Android renderer draws the operations
 * onto a PdfDocument / Bitmap canvas; the same operations drive printing and the image export, and the JVM tests
 * check the pagination without a device.
 *
 * Right-to-left documents are mirrored HERE (column order, alignment); the renderer only has to shape the text
 * with the platform text engine. Urdu strings are never reversed by hand.
 */

object DocColors {
    val INK = 0xFF1A1411.toInt()
    val MUTED = 0xFF6B5E55.toInt()
    /** Darker burnt orange for small text (the brand F07832 is too light for text on white paper). */
    val ACCENT_TEXT = 0xFFC4501A.toInt()
    /** The approved Burnt Orange, used only for thin rules and bars. */
    val BRAND = 0xFFF07832.toInt()
    val RULE = 0xFFD9CFC6.toInt()
    /** Warm White from the brand palette: a very light header fill that costs almost no ink. */
    val FILL = 0xFFF5EEE8.toInt()
    val SUCCESS = 0xFF2F7F58.toInt()
    val DANGER = 0xFFB3261E.toInt()
}

enum class FontWeight { Regular, Medium, Bold }

data class TextStyle(val sizePt: Float, val weight: FontWeight = FontWeight.Regular, val color: Int = DocColors.INK)

/** Physical alignment inside a text box (already mirrored for RTL by the layout). */
enum class HAlign { Left, Right, Center }

/** Logical alignment: Start is the left edge in English and the right edge in Urdu. */
enum class Side { Start, End, Center }

sealed interface DrawOp
data class TextOp(
    val text: String,
    val x: Float,
    /** Top of the line box. */
    val y: Float,
    val width: Float,
    val align: HAlign,
    val style: TextStyle,
    /** Base paragraph direction for the shaping engine. */
    val rtl: Boolean
) : DrawOp

data class LineOp(val x1: Float, val y1: Float, val x2: Float, val y2: Float, val widthPt: Float, val color: Int) : DrawOp
data class RectOp(val x: Float, val y: Float, val w: Float, val h: Float, val fill: Int?, val stroke: Int?, val strokeWidth: Float) : DrawOp

data class LaidOutPage(val widthPt: Float, val heightPt: Float, val ops: List<DrawOp>) {
    val texts: List<String> get() = ops.filterIsInstance<TextOp>().map { it.text }
}

data class LaidOutDocument(val title: String, val lang: DocLanguage, val pages: List<LaidOutPage>) {
    val pageCount: Int get() = pages.size
}

/** Text metrics come from the platform (Android Paint with the real fonts) or from a fake in tests. */
interface TextMeasurer {
    fun width(text: String, style: TextStyle): Float
    fun lineHeight(style: TextStyle): Float
}

data class PageSpec(
    val widthPt: Float,
    val heightPt: Float,
    val marginLeft: Float,
    val marginTop: Float,
    val marginRight: Float,
    val marginBottom: Float
) {
    val contentWidth: Float get() = widthPt - marginLeft - marginRight

    companion object {
        val A4 = PageSpec(595.28f, 841.89f, 40f, 40f, 40f, 40f)

        /**
         * Page spec for the print framework: media size and the printer's minimum margins are in thousandths of an
         * inch. Our own margins are kept unless the printer needs more.
         */
        fun fromMils(
            widthMils: Int, heightMils: Int,
            minLeftMils: Int = 0, minTopMils: Int = 0, minRightMils: Int = 0, minBottomMils: Int = 0
        ): PageSpec {
            fun pt(mils: Int) = mils * 72f / 1000f
            return PageSpec(
                pt(widthMils), pt(heightMils),
                maxOf(40f, pt(minLeftMils)), maxOf(40f, pt(minTopMils)),
                maxOf(40f, pt(minRightMils)), maxOf(40f, pt(minBottomMils))
            )
        }
    }
}

/** A table column with a fixed width, or the flexible one ([width] < 0 takes the remaining width). */
class Col(val width: Float, val side: Side)

class ResolvedCol(val left: Float, val width: Float, val side: Side)

class Cell(
    val text: String,
    val style: TextStyle,
    /** Smaller lines printed under [text] in the same cell. */
    val extra: List<Pair<String, TextStyle>> = emptyList()
)

class DocBuilder(val spec: PageSpec, private val m: TextMeasurer, val rtl: Boolean) {

    private val pageOps = ArrayList<ArrayList<DrawOp>>()
    private var ops: ArrayList<DrawOp> = ArrayList()
    var y: Float = 0f

    val left: Float get() = spec.marginLeft
    val right: Float get() = spec.widthPt - spec.marginRight
    val width: Float get() = spec.contentWidth
    /** Lowest y a body element may reach; the footer lives below it. */
    val bottom: Float get() = spec.heightPt - spec.marginBottom - FOOTER_H
    val pageCount: Int get() = pageOps.size

    fun newPage() {
        ops = ArrayList()
        pageOps += ops
        y = spec.marginTop
    }

    fun lineHeight(style: TextStyle): Float = m.lineHeight(style)

    fun align(side: Side): HAlign = when (side) {
        Side.Center -> HAlign.Center
        Side.Start -> if (rtl) HAlign.Right else HAlign.Left
        Side.End -> if (rtl) HAlign.Left else HAlign.Right
    }

    // ---- text ---------------------------------------------------------------------------------------------

    /** Greedy word wrap. An isolate pair (amount, phone number) is one unbreakable token. */
    fun wrap(text: String, style: TextStyle, maxWidth: Float): List<String> {
        val out = ArrayList<String>()
        for (paragraph in text.split('\n')) {
            val tokens = tokens(paragraph)
            if (tokens.isEmpty()) { out += ""; continue }
            var line = StringBuilder()
            for (tok in tokens) {
                val candidate = if (line.isEmpty()) tok else "$line $tok"
                if (line.isEmpty() || m.width(candidate, style) <= maxWidth) {
                    if (line.isEmpty() && m.width(tok, style) > maxWidth && canBreak(tok)) {
                        val pieces = breakLong(tok, style, maxWidth)
                        pieces.dropLast(1).forEach { out += it }
                        line = StringBuilder(pieces.last())
                    } else line = StringBuilder(candidate)
                } else {
                    out += line.toString()
                    if (m.width(tok, style) > maxWidth && canBreak(tok)) {
                        val pieces = breakLong(tok, style, maxWidth)
                        pieces.dropLast(1).forEach { out += it }
                        line = StringBuilder(pieces.last())
                    } else line = StringBuilder(tok)
                }
            }
            out += line.toString()
        }
        return out
    }

    private fun tokens(paragraph: String): List<String> {
        val out = ArrayList<String>()
        val cur = StringBuilder()
        var depth = 0
        for (ch in paragraph) {
            when {
                ch == DocFormat.LRI.single() -> { depth++; cur.append(ch) }
                ch == DocFormat.PDI.single() -> { if (depth > 0) depth--; cur.append(ch) }
                ch == ' ' && depth == 0 -> if (cur.isNotEmpty()) { out += cur.toString(); cur.clear() }
                else -> cur.append(ch)
            }
        }
        if (cur.isNotEmpty()) out += cur.toString()
        return out
    }

    /**
     * A word that is wider than its box is split only when that is safe: never an Arabic-script (Urdu) word, whose
     * letters join and would be torn apart, and never an amount or phone number (isolated). Such a token stays whole
     * and the renderer shrinks it to fit its column instead of clipping or splitting it.
     */
    private fun canBreak(token: String): Boolean =
        token.none { it == DocFormat.LRI.single() || isArabicScript(it.code) }

    private fun isArabicScript(cp: Int): Boolean =
        cp in 0x0600..0x06FF || cp in 0x0750..0x077F || cp in 0x08A0..0x08FF || cp in 0xFB50..0xFDFF || cp in 0xFE70..0xFEFF

    /** Only reached for a single word wider than the box. Splits at code points, never inside a combining sequence. */
    private fun breakLong(token: String, style: TextStyle, maxWidth: Float): List<String> {
        val out = ArrayList<String>()
        var cur = StringBuilder()
        var i = 0
        while (i < token.length) {
            val cp = token.codePointAt(i)
            var end = i + Character.charCount(cp)
            while (end < token.length && isCombining(token.codePointAt(end))) end += Character.charCount(token.codePointAt(end))
            val piece = token.substring(i, end)
            if (cur.isNotEmpty() && m.width(cur.toString() + piece, style) > maxWidth) {
                out += cur.toString(); cur = StringBuilder()
            }
            cur.append(piece)
            i = end
        }
        if (cur.isNotEmpty()) out += cur.toString()
        return if (out.isEmpty()) listOf("") else out
    }

    private fun isCombining(cp: Int): Boolean {
        val t = Character.getType(cp)
        return t == Character.NON_SPACING_MARK.toInt() || t == Character.ENCLOSING_MARK.toInt() ||
            t == Character.COMBINING_SPACING_MARK.toInt() || cp == 0x200D || cp == 0x200C
    }

    /** Draws [text] (wrapped) in the box starting at physical [boxLeft]; returns the height used. Does not move [y]. */
    fun textBox(text: String, style: TextStyle, boxLeft: Float, boxWidth: Float, side: Side, atY: Float = y): Float {
        if (text.isEmpty()) return 0f
        val lh = m.lineHeight(style)
        var yy = atY
        for (line in wrap(text, style, boxWidth)) {
            if (line.isNotEmpty()) ops += TextOp(line, boxLeft, yy, boxWidth, align(side), style, rtl)
            yy += lh
        }
        return yy - atY
    }

    fun textHeight(text: String, style: TextStyle, boxWidth: Float): Float =
        if (text.isEmpty()) 0f else wrap(text, style, boxWidth).size * m.lineHeight(style)

    // ---- shapes -------------------------------------------------------------------------------------------

    fun rule(atY: Float, color: Int = DocColors.RULE, widthPt: Float = 0.6f, x1: Float = left, x2: Float = right) {
        ops += LineOp(x1, atY, x2, atY, widthPt, color)
    }

    fun rect(x: Float, atY: Float, w: Float, h: Float, fill: Int?, stroke: Int? = null, strokeWidth: Float = 0.6f) {
        ops += RectOp(x, atY, w, h, fill, stroke, strokeWidth)
    }

    // ---- tables -------------------------------------------------------------------------------------------

    /** Columns are listed in READING order (first = Start side); mirrored automatically for RTL. */
    fun resolve(cols: List<Col>, boxLeft: Float = left, boxWidth: Float = width): List<ResolvedCol> {
        val fixed = cols.filter { it.width >= 0f }.sumOf { it.width.toDouble() }.toFloat()
        val flex = (boxWidth - fixed).coerceAtLeast(20f)
        var offset = 0f
        return cols.map { c ->
            val w = if (c.width >= 0f) c.width else flex
            val x = if (rtl) boxLeft + boxWidth - offset - w else boxLeft + offset
            offset += w
            ResolvedCol(x, w, c.side)
        }
    }

    fun rowHeight(cols: List<ResolvedCol>, cells: List<Cell>, minHeight: Float = 0f): Float {
        var h = 0f
        for (i in cols.indices) {
            val cell = cells.getOrNull(i) ?: continue
            val w = cols[i].width - 2 * PAD_X
            var ch = textHeight(cell.text, cell.style, w)
            for ((t, st) in cell.extra) ch += textHeight(t, st, w)
            h = maxOf(h, ch)
        }
        return maxOf(minHeight, h + 2 * PAD_Y)
    }

    /** Draws one row at [y] and advances [y]. [fill] shades the row, [bottomRule] draws a thin rule under it. */
    fun drawRow(
        cols: List<ResolvedCol>, cells: List<Cell>, fill: Int? = null, bottomRule: Int? = DocColors.RULE,
        minHeight: Float = 0f
    ): Float {
        val h = rowHeight(cols, cells, minHeight)
        if (fill != null) {
            val x1 = cols.minOf { it.left }
            val x2 = cols.maxOf { it.left + it.width }
            rect(x1, y, x2 - x1, h, fill)
        }
        for (i in cols.indices) {
            val cell = cells.getOrNull(i) ?: continue
            val col = cols[i]
            val boxLeft = col.left + PAD_X
            val boxW = col.width - 2 * PAD_X
            var yy = y + PAD_Y
            yy += textBox(cell.text, cell.style, boxLeft, boxW, col.side, yy)
            for ((t, st) in cell.extra) yy += textBox(t, st, boxLeft, boxW, col.side, yy)
        }
        if (bottomRule != null) {
            val x1 = cols.minOf { it.left }
            val x2 = cols.maxOf { it.left + it.width }
            rule(y + h, bottomRule, 0.5f, x1, x2)
        }
        y += h
        return h
    }

    // ---- finishing ----------------------------------------------------------------------------------------

    /** Adds the footer (generated time, page x of y) to every page and freezes the result. */
    fun finish(title: String, lang: DocLanguage, generatedText: String, pageOf: (Int, Int) -> String): LaidOutDocument {
        val total = pageOps.size
        val style = TextStyle(8f, FontWeight.Regular, DocColors.MUTED)
        val lh = m.lineHeight(style)
        val footerY = spec.heightPt - spec.marginBottom - lh
        pageOps.forEachIndexed { index, list ->
            list += LineOp(left, footerY - 5f, right, footerY - 5f, 0.5f, DocColors.RULE)
            val half = width * 0.62f
            val startLeft = if (rtl) right - half else left
            val endLeft = if (rtl) left else right - (width - half)
            list += TextOp(generatedText, startLeft, footerY, half, align(Side.Start), style, rtl)
            list += TextOp(pageOf(index + 1, total), endLeft, footerY, width - half, align(Side.End), style, rtl)
        }
        return LaidOutDocument(
            title, lang,
            pageOps.map { LaidOutPage(spec.widthPt, spec.heightPt, it.toList()) }
        )
    }

    companion object {
        const val PAD_X = 4f
        const val PAD_Y = 2.5f
        const val FOOTER_H = 22f
    }
}
