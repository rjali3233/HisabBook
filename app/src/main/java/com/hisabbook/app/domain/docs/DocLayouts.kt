package com.hisabbook.app.domain.docs

import com.hisabbook.app.domain.BillNumber
import com.hisabbook.app.domain.SaleStatus

/** Thrown instead of producing a document whose numbers do not add up (spec: no misleading financial documents). */
class DocumentIntegrityException(message: String) : IllegalStateException(message)

/**
 * The three document templates. Printable layout: white page, dark text, thin burnt-orange rules, a very light
 * warm header fill. No large dark areas, so nothing wastes ink.
 */
object DocLayouts {

    private val SHOP = TextStyle(16f, FontWeight.Bold)
    private val TITLE = TextStyle(12.5f, FontWeight.Bold, DocColors.ACCENT_TEXT)
    private val BODY = TextStyle(9.5f)
    private val BODY_BOLD = TextStyle(9.5f, FontWeight.Bold)
    private val SMALL = TextStyle(8.5f)
    private val SMALL_MUTED = TextStyle(8.5f, FontWeight.Regular, DocColors.MUTED)
    private val LABEL = TextStyle(8.5f, FontWeight.Medium, DocColors.MUTED)
    private val TH = TextStyle(8.5f, FontWeight.Bold)
    private val BIG = TextStyle(12f, FontWeight.Bold)

    // ===================================================================================================
    // Sales receipt
    // ===================================================================================================

    fun saleReceipt(d: SaleReceiptData, lang: DocLanguage, spec: PageSpec, m: TextMeasurer): LaidOutDocument {
        val f = DocFormat(lang, d.currency, d.zone)
        val s = DocStrings.of(lang)
        val b = DocBuilder(spec, m, lang.isRtl)

        // Never print a receipt whose lines do not add up to the saved totals.
        val gross = d.lines.sumOf { it.grossMinor }
        val disc = d.lines.sumOf { it.discountMinor }
        if (gross != d.subtotalMinor || disc != d.itemDiscountMinor ||
            d.subtotalMinor - d.itemDiscountMinor - d.billDiscountMinor != d.totalMinor ||
            d.totalMinor - d.paidMinor != d.remainingMinor
        ) throw DocumentIntegrityException("Saved bill ${d.billNumber} totals do not match its lines")

        b.newPage()
        val refs = listOf(
            s.billNo + ": " + f.ltr(BillNumber.format(d.billNumber)),
            s.receiptNo + ": " + f.ltr(DocNumbers.saleReceipt(d.billNumber))
        )
        header(b, f, d.shop, s.salesReceiptTitle, refs, s)
        if (d.status == SaleStatus.REVERSED) voidBanner(b, s)

        val pairs = ArrayList<Pair<String, String>>()
        pairs += s.customer to (d.customerName?.trim()?.takeIf { it.isNotEmpty() } ?: s.walkIn)
        f.phone(d.customerPhone)?.let { pairs += s.phone to it }
        pairs += s.paymentStatus to s.status(d.status)
        pairs += s.date to f.date(d.saleTimeMillis)
        pairs += s.time to f.time(d.saleTimeMillis)
        infoGrid(b, pairs)

        // ---- product table ----
        val cols = b.resolve(
            listOf(
                Col(22f, Side.Center), Col(-1f, Side.Start), Col(52f, Side.End),
                Col(40f, Side.Start), Col(86f, Side.End), Col(80f, Side.End)
            )
        )
        fun tableHeader() {
            b.drawRow(
                cols,
                listOf(
                    Cell(s.colNo, TH), Cell(s.colProduct, TH), Cell(s.colQty, TH),
                    Cell(s.colUnit, TH), Cell(s.colRate, TH), Cell(s.colAmount, TH)
                ),
                fill = DocColors.FILL, bottomRule = DocColors.BRAND
            )
        }
        tableHeader()
        d.lines.forEachIndexed { i, line ->
            val extra = ArrayList<Pair<String, TextStyle>>()
            if (line.discountMinor > 0) {
                extra += (s.itemDiscount + ": -" + f.money(line.discountMinor)) to SMALL_MUTED
            }
            val cells = listOf(
                Cell((i + 1).toString(), BODY),
                Cell(line.productName.ifBlank { "-" }, BODY, extra),
                Cell(f.qty(line.qtyMilli), BODY),
                Cell(line.qtyUnit, BODY),
                Cell(f.rate(line.rateMinor, line.rateUnit), BODY),
                Cell(f.money(line.grossMinor), BODY)
            )
            val h = b.rowHeight(cols, cells)
            if (b.y + h > b.bottom) {
                b.newPage()
                compactHeader(b, f, d.shop, s.salesReceiptTitle + "  " + f.ltr(BillNumber.format(d.billNumber)))
                tableHeader()
            }
            b.drawRow(cols, cells)
        }

        // ---- financial summary ----
        b.y += 8f
        val sumRows = ArrayList<Triple<String, String, TextStyle>>()
        sumRows += Triple(s.subtotal, f.money(d.subtotalMinor), BODY)
        if (d.itemDiscountMinor > 0) sumRows += Triple(s.itemDiscounts, "-" + f.money(d.itemDiscountMinor), BODY)
        if (d.billDiscountMinor > 0) sumRows += Triple(s.overallDiscount, "-" + f.money(d.billDiscountMinor), BODY)
        sumRows += Triple(s.grandTotal, f.money(d.totalMinor), BIG)
        sumRows += Triple(s.amountPaid, f.money(d.paidMinor), BODY)
        sumRows += Triple(s.remaining, f.money(d.remainingMinor), if (d.remainingMinor > 0) BODY_BOLD else BODY)
        val boxW = 250f
        val boxLeft = if (b.rtl) b.left else b.right - boxW
        val sumCols = b.resolve(listOf(Col(-1f, Side.Start), Col(105f, Side.End)), boxLeft, boxW)
        val needed = sumRows.sumOf { b.rowHeight(sumCols, listOf(Cell(it.first, it.third), Cell(it.second, it.third))).toDouble() }.toFloat() + 70f
        if (b.y + needed > b.bottom) {
            b.newPage()
            compactHeader(b, f, d.shop, s.salesReceiptTitle + "  " + f.ltr(BillNumber.format(d.billNumber)))
        }
        sumRows.forEach { (label, value, style) ->
            val grand = label == s.grandTotal
            if (grand) b.rule(b.y, DocColors.BRAND, 1.2f, boxLeft, boxLeft + boxW)
            b.drawRow(sumCols, listOf(Cell(label, style), Cell(value, style)), bottomRule = null, minHeight = if (grand) 20f else 0f)
        }

        d.note?.trim()?.takeIf { it.isNotEmpty() }?.let {
            b.y += 8f
            b.y += b.textBox(s.note + ": " + it, SMALL, b.left, b.width, Side.Start)
        }
        receiptFooter(b, f, s, d.shop, d.footerText)
        return b.finish(s.salesReceiptTitle, lang, s.generatedOn + ": " + f.dateTime(d.generatedAtMillis)) { n, t -> s.pageOf(n, t).let { p -> if (lang.isRtl) p.replace(Regex("\\d+"), { r -> f.ltr(r.value) }) else p } }
    }

    // ===================================================================================================
    // Payment receipt
    // ===================================================================================================

    fun paymentReceipt(d: PaymentReceiptData, lang: DocLanguage, spec: PageSpec, m: TextMeasurer): LaidOutDocument {
        val f = DocFormat(lang, d.currency, d.zone)
        val s = DocStrings.of(lang)
        val b = DocBuilder(spec, m, lang.isRtl)

        if (d.amountMinor <= 0 || d.previousBalanceMinor - d.amountMinor != d.remainingBalanceMinor)
            throw DocumentIntegrityException("Payment ${d.receiptSequence} balances do not add up")

        b.newPage()
        header(b, f, d.shop, s.paymentReceiptTitle, listOf(s.receiptNo + ": " + f.ltr(DocNumbers.paymentReceipt(d.receiptSequence))), s)
        if (d.reversed) voidBanner(b, s)

        val pairs = ArrayList<Pair<String, String>>()
        pairs += s.customer to d.customerName
        f.phone(d.customerPhone)?.let { pairs += s.phone to it }
        pairs += s.date to f.date(d.paymentTimeMillis)
        pairs += s.time to f.time(d.paymentTimeMillis)
        infoGrid(b, pairs)

        b.y += 6f
        fun balanceLabel(label: String, v: Long) = if (v < 0) "$label (${s.advanceBalance})" else label
        val rows = listOf(
            Triple(balanceLabel(s.previousBalance, d.previousBalanceMinor), f.money(Math.abs(d.previousBalanceMinor)), BODY),
            Triple(s.paymentReceived, f.money(d.amountMinor), BIG),
            Triple(balanceLabel(s.remainingBalance, d.remainingBalanceMinor), f.money(Math.abs(d.remainingBalanceMinor)), BODY_BOLD)
        )
        val cols = b.resolve(listOf(Col(-1f, Side.Start), Col(150f, Side.End)))
        b.rule(b.y, DocColors.BRAND, 1.2f)
        rows.forEachIndexed { i, (label, value, style) ->
            if (i == 1) {
                // The received amount is the one figure the page is about: a light band behind it.
                val h = b.rowHeight(cols, listOf(Cell(label, style), Cell(value, style)), 26f)
                b.rect(b.left, b.y, b.width, h, DocColors.FILL)
            }
            b.drawRow(cols, listOf(Cell(label, style), Cell(value, style)), bottomRule = DocColors.RULE, minHeight = if (i == 1) 26f else 20f)
        }
        b.rule(b.y, DocColors.BRAND, 1.2f)

        d.note?.trim()?.takeIf { it.isNotEmpty() }?.let {
            b.y += 8f
            b.y += b.textBox(s.note + ": " + it, SMALL, b.left, b.width, Side.Start)
        }
        b.y += 8f
        b.y += b.textBox(s.notASale, SMALL_MUTED, b.left, b.width, Side.Start)

        receiptFooter(b, f, s, d.shop, d.footerText)
        return b.finish(s.paymentReceiptTitle, lang, s.generatedOn + ": " + f.dateTime(d.generatedAtMillis)) { n, t -> s.pageOf(n, t).let { p -> if (lang.isRtl) p.replace(Regex("\\d+"), { r -> f.ltr(r.value) }) else p } }
    }

    // ===================================================================================================
    // Customer statement
    // ===================================================================================================

    fun statement(d: StatementData, lang: DocLanguage, spec: PageSpec, m: TextMeasurer): LaidOutDocument {
        val f = DocFormat(lang, d.currency, d.zone)
        val s = DocStrings.of(lang)
        val table = StatementTables.build(d, lang)
        if (!table.reconciles || !d.statement.isConsistent)
            throw DocumentIntegrityException("Statement ${d.statementNumber} does not reconcile")

        val b = DocBuilder(spec, m, lang.isRtl)
        b.newPage()
        header(
            b, f, d.shop, s.statementTitle,
            listOf(s.statementNo + ": " + f.ltr(d.statementNumber)), s
        )

        val pairs = ArrayList<Pair<String, String>>()
        pairs += s.customer to d.customerName
        f.phone(d.customerPhone)?.let { pairs += s.phone to it }
        d.customerAddress?.trim()?.takeIf { it.isNotEmpty() }?.let { pairs += s.address to it }
        pairs += s.statementPeriod to f.period(d.range)
        pairs += s.generatedOn to f.dateTime(d.generatedAtMillis)
        pairs += s.currencyLabel to d.currency.code
        infoGrid(b, pairs)

        // Four summary tiles: label above value.
        b.y += 4f
        val tileCols = b.resolve(List(4) { Col(-1f, Side.Start) }.let { _ ->
            val w = b.width / 4f
            List(4) { Col(w, Side.Start) }
        })
        val tiles = listOf(
            s.openingBalance to table.openingMinor,
            s.totalDebits to table.totalDebitsMinor,
            s.totalCredits to table.totalCreditsMinor,
            s.closingBalance to table.closingMinor
        )
        val tileTop = b.y
        tiles.forEachIndexed { i, (label, value) ->
            val c = tileCols[i]
            val strong = i == 3
            var yy = tileTop + 3f
            yy += b.textBox(label, LABEL, c.left + 4f, c.width - 8f, Side.Start, yy)
            b.textBox(f.money(value), if (strong) BIG else BODY_BOLD, c.left + 4f, c.width - 8f, Side.Start, yy + 1f)
        }
        val tileH = 3f + b.lineHeight(LABEL) + 1f + b.lineHeight(BIG) + 4f
        b.rect(b.left, tileTop, b.width, tileH, null, DocColors.RULE, 0.6f)
        b.rule(tileTop + tileH, DocColors.BRAND, 1.2f)
        b.y = tileTop + tileH + 10f

        // ---- transaction table ----
        val tw = b.width
        val cols = b.resolve(
            listOf(
                Col(70f, Side.Start), Col(-1f, Side.Start), Col(68f, Side.End),
                Col(68f, Side.End), Col(82f, Side.End)
            ).let { base ->
                // Date and time share one column ("19 Dec 2026" over "06:16 PM"): narrower, no truncation.
                base
            }, b.left, tw
        )
        val th = TextStyle(8f, FontWeight.Bold)
        val tb = TextStyle(8.5f)
        val tbMuted = TextStyle(7.5f, FontWeight.Regular, DocColors.MUTED)
        val tbBold = TextStyle(8.5f, FontWeight.Bold)
        fun tableHeader() = b.drawRow(
            cols,
            listOf(
                Cell(s.colDate + " / " + s.time, th), Cell(s.colDescription, th),
                Cell(s.colDebit, th), Cell(s.colCredit, th), Cell(s.colBalance, th)
            ),
            fill = DocColors.FILL, bottomRule = DocColors.BRAND
        )
        fun amountCell(v: Long) = Cell(if (v == 0L) "" else f.money(v), tb)
        fun lineCells(l: StatementLine): List<Cell> {
            val dateCell = if (l.timeMillis == null || l.kind == LineKind.Opening && l.timeMillis <= 0L) Cell("", tb)
            else Cell(f.date(l.timeMillis), tb, if (DocFormat.isKnown(l.timeMillis) && l.kind != LineKind.Opening)
                listOf(f.time(l.timeMillis) to tbMuted) else emptyList())
            val strong = l.kind == LineKind.Opening
            val extra = l.detail?.let { listOf(it to tbMuted) } ?: emptyList()
            return listOf(
                dateCell,
                Cell(l.description, if (strong) tbBold else tb, extra),
                amountCell(l.debitMinor), amountCell(l.creditMinor),
                Cell(f.money(l.balanceMinor), if (strong) tbBold else tb)
            )
        }
        fun carryRow(label: String, balance: Long) = b.drawRow(
            cols, listOf(Cell("", tb), Cell(label, tbBold), Cell("", tb), Cell("", tb), Cell(f.money(balance), tbBold)),
            fill = DocColors.FILL
        )
        val carryH = b.rowHeight(cols, listOf(Cell("", tb), Cell(s.carriedForward, tbBold), Cell("", tb), Cell("", tb), Cell(f.money(0), tbBold)))
        fun continuation(balance: Long) {
            b.newPage()
            compactHeader(
                b, f, d.shop,
                s.statementTitle,
                s.customer + ": " + d.customerName + "   " + s.statementNo + ": " + f.ltr(d.statementNumber) +
                    "   " + s.statementPeriod + ": " + f.period(d.range)
            )
            tableHeader()
            carryRow(s.broughtForward, balance)
        }

        tableHeader()
        var lastBalance = table.openingMinor
        table.lines.forEachIndexed { i, l ->
            val cells = lineCells(l)
            val h = b.rowHeight(cols, cells)
            // Always keep room for the "carried forward" row so a page never ends without its running total.
            if (i > 0 && b.y + h + carryH > b.bottom) {
                carryRow(s.carriedForward, lastBalance)
                continuation(lastBalance)
            }
            b.drawRow(cols, cells, fill = if (l.kind == LineKind.Opening) DocColors.FILL else null)
            lastBalance = l.balanceMinor
        }
        if (table.lines.size == 1) {
            b.y += 6f
            b.y += b.textBox(s.noTransactions, SMALL_MUTED, b.left, b.width, Side.Start)
        }

        // ---- totals + closing balance (always on the final page) ----
        val totalsCells = listOf(
            Cell("", tb), Cell(s.totalDebits + " / " + s.totalCredits, tbBold),
            Cell(f.money(table.totalDebitsMinor), tbBold), Cell(f.money(table.totalCreditsMinor), tbBold), Cell("", tb)
        )
        val closingCells = listOf(
            Cell("", tb), Cell(s.closingBalance, BIG), Cell("", tb), Cell("", tb), Cell(f.money(table.closingMinor), TextStyle(10.5f, FontWeight.Bold))
        )
        val finalH = b.rowHeight(cols, totalsCells) + b.rowHeight(cols, closingCells, 24f) + 14f +
            b.textHeight(s.reconcile, SMALL_MUTED, b.width) + b.textHeight(s.legend, SMALL_MUTED, b.width) + 10f
        if (b.y + finalH > b.bottom) {
            carryRow(s.carriedForward, lastBalance)
            continuation(lastBalance)
        }
        b.rule(b.y, DocColors.BRAND, 1.2f)
        b.drawRow(cols, totalsCells, bottomRule = DocColors.RULE)
        b.drawRow(cols, closingCells, fill = DocColors.FILL, bottomRule = DocColors.BRAND, minHeight = 24f)
        b.y += 8f
        b.y += b.textBox(s.reconcile, SMALL_MUTED, b.left, b.width, Side.Start)
        b.y += 2f
        b.y += b.textBox(s.legend, SMALL_MUTED, b.left, b.width, Side.Start)
        d.footerText?.trim()?.takeIf { it.isNotEmpty() }?.let {
            b.y += 6f
            b.y += b.textBox(it, SMALL_MUTED, b.left, b.width, Side.Start)
        }
        return b.finish(s.statementTitle, lang, s.generatedOn + ": " + f.dateTime(d.generatedAtMillis)) { n, t -> s.pageOf(n, t).let { p -> if (lang.isRtl) p.replace(Regex("\\d+"), { r -> f.ltr(r.value) }) else p } }
    }

    // ===================================================================================================
    // Shared pieces
    // ===================================================================================================

    internal fun header(b: DocBuilder, f: DocFormat, shop: ShopInfo, title: String, refs: List<String>, s: DocStrings) {
        val gap = 16f
        val startW = b.width * 0.56f
        val endW = b.width - startW - gap
        val startLeft = if (b.rtl) b.right - startW else b.left
        val endLeft = if (b.rtl) b.left else b.right - endW
        val top = b.y

        var h1 = 0f
        h1 += b.textBox(shop.name.ifBlank { "-" }, SHOP, startLeft, startW, Side.Start, top + h1)
        shop.address?.trim()?.takeIf { it.isNotEmpty() }?.let { h1 += b.textBox(it, SMALL_MUTED, startLeft, startW, Side.Start, top + h1) }
        f.phone(shop.phone)?.let { h1 += b.textBox(s.tel + ": " + it, SMALL_MUTED, startLeft, startW, Side.Start, top + h1) }

        var h2 = 0f
        h2 += b.textBox(title, TITLE, endLeft, endW, Side.End, top + h2)
        h2 += 2f
        refs.forEach { h2 += b.textBox(it, BODY, endLeft, endW, Side.End, top + h2) }

        b.y = top + maxOf(h1, h2) + 6f
        b.rule(b.y, DocColors.BRAND, 1.8f)
        b.y += 10f
    }

    internal fun compactHeader(b: DocBuilder, f: DocFormat, shop: ShopInfo, title: String, sub: String? = null) {
        val half = b.width * 0.5f
        val startLeft = if (b.rtl) b.right - half else b.left
        val endLeft = if (b.rtl) b.left else b.right - half
        val h1 = b.textBox(shop.name.ifBlank { "-" }, TextStyle(11f, FontWeight.Bold), startLeft, half, Side.Start)
        val h2 = b.textBox(title, TextStyle(9.5f, FontWeight.Bold, DocColors.ACCENT_TEXT), endLeft, half, Side.End)
        b.y += maxOf(h1, h2)
        if (sub != null) b.y += b.textBox(sub, SMALL_MUTED, b.left, b.width, Side.Start)
        b.y += 3f
        b.rule(b.y, DocColors.BRAND, 1.2f)
        b.y += 8f
    }

    private fun voidBanner(b: DocBuilder, s: DocStrings) {
        val h = b.lineHeight(BIG) + 8f
        b.rect(b.left, b.y, b.width, h, null, DocColors.DANGER, 1.2f)
        b.textBox(s.voidBanner, TextStyle(12f, FontWeight.Bold, DocColors.DANGER), b.left, b.width, Side.Center, b.y + 4f)
        b.y += h + 10f
    }

    /** Label/value pairs in two columns, filled top-to-bottom, mirrored for RTL. */
    internal fun infoGrid(b: DocBuilder, pairs: List<Pair<String, String>>) {
        val gap = 20f
        val colW = (b.width - gap) / 2f
        val perCol = (pairs.size + 1) / 2
        val leftColLeft = if (b.rtl) b.right - colW else b.left
        val rightColLeft = if (b.rtl) b.left else b.right - colW
        var hMax = 0f
        for (c in 0 until 2) {
            val boxLeft = if (c == 0) leftColLeft else rightColLeft
            val cols = b.resolve(listOf(Col(78f, Side.Start), Col(-1f, Side.Start)), boxLeft, colW)
            val saveY = b.y
            pairs.drop(c * perCol).take(perCol).forEach { (label, value) ->
                b.drawRow(cols, listOf(Cell(label, LABEL), Cell(value, BODY)), bottomRule = null)
            }
            hMax = maxOf(hMax, b.y - saveY)
            b.y = saveY
        }
        b.y += hMax + 8f
    }

    private fun receiptFooter(b: DocBuilder, f: DocFormat, s: DocStrings, shop: ShopInfo, footerText: String?) {
        val extra = footerText?.trim()?.takeIf { it.isNotEmpty() }
        val need = 24f + b.lineHeight(BIG) + 2 * b.lineHeight(SMALL) +
            (extra?.let { b.textHeight(it, SMALL, b.width) } ?: 0f)
        if (b.y + need > b.bottom) b.newPage()
        b.y += 16f
        b.rule(b.y, DocColors.RULE)
        b.y += 8f
        b.y += b.textBox(s.thankYou, TextStyle(10.5f, FontWeight.Bold), b.left, b.width, Side.Center)
        f.phone(shop.phone)?.let {
            b.y += b.textBox(shop.name + "  -  " + s.tel + ": " + it, SMALL_MUTED, b.left, b.width, Side.Center)
        }
        extra?.let { b.y += b.textBox(it, SMALL, b.left, b.width, Side.Center) }
    }
}
