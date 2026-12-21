package com.hisabbook.app.domain.docs

/** Every word printed on the report PDF, in both languages. The Urdu wording needs review by a native speaker. */
data class ReportStrings(
    val title: String,
    val period: String,
    val secSummary: String,
    val totalSales: String,
    val bills: String,
    val cashSales: String,
    val creditSales: String,
    val discounts: String,
    val reversedBills: String,
    val paymentsReceived: String,
    val payments: String,
    val reversedPayments: String,
    val paymentsNotSales: String,
    val outstanding: String,
    val customers: String,
    val outstandingAsOf: String,
    val expenses: String,
    val expensesCount: String,
    val notRecorded: String,
    val costOfGoods: String,
    val grossProfit: String,
    val notAvailable: String,
    val noSales: String,
    val secWarnings: String,
    val warnCost: String,
    val warnNoExpenses: String,
    val warnStockNoPrice: String,
    val warnStockPartial: String,
    val warnUntracked: String,
    val secProducts: String,
    val colSales: String,
    val colCost: String,
    val colProfit: String,
    val productNote: String,
    val costMissingLegend: String,
    val noProducts: String,
    val secExpenses: String,
    val colCategory: String,
    val colCount: String,
    val voidedNote: String,
    val secOutstanding: String,
    val colCustomer: String,
    val colLastUdhaar: String,
    val colBalance: String,
    val total: String,
    val noOutstanding: String,
    val secInventory: String,
    val activeProducts: String,
    val trackedProducts: String,
    val lowStock: String,
    val outOfStock: String,
    val stockValue: String,
    val colOnHand: String,
    val colMin: String,
    val colStatus: String,
    val statusOk: String,
    val statusLow: String,
    val statusOut: String,
    val lowOutHeading: String,
    val noLowOut: String,
    val fullListInCsv: String,
    val continued: String
) {
    fun n(template: String, n: Int, m: Int = 0): String =
        template.replace("{n}", n.toString()).replace("{m}", m.toString())

    companion object {
        fun of(lang: DocLanguage): ReportStrings = if (lang == DocLanguage.URDU) Urdu else English

        val English = ReportStrings(
            title = "BUSINESS REPORT",
            period = "Period",
            secSummary = "Summary",
            totalSales = "Total sales",
            bills = "{n} bills",
            cashSales = "Cash sales (paid at the counter)",
            creditSales = "Credit sales (left on customer accounts)",
            discounts = "Discounts given",
            reversedBills = "Reversed bills, not counted: {n} ({amount})",
            paymentsReceived = "Payments received",
            payments = "{n} payments",
            reversedPayments = "Reversed payments, not counted: {n} ({amount})",
            paymentsNotSales = "Payments are money collected from customers. They are not sales and are never added to sales.",
            outstanding = "Outstanding balances",
            customers = "{n} customers",
            outstandingAsOf = "Current balances as of {date}. Not limited to the period.",
            expenses = "Expenses",
            expensesCount = "{n} expenses",
            notRecorded = "Not recorded",
            costOfGoods = "Purchase cost of goods sold",
            grossProfit = "Gross profit",
            notAvailable = "Not available",
            noSales = "No sales in this period",
            secWarnings = "Data warnings",
            warnCost = "Purchase cost is missing for {m} of {n} sold lines. Purchase cost and gross profit are not calculated.",
            warnNoExpenses = "No expense has been recorded in the app. Expenses are unknown, not zero.",
            warnStockNoPrice = "No stock-tracked product has a purchase price, so the stock value is not available.",
            warnStockPartial = "{n} stock-tracked products have no purchase price and are not in the stock value.",
            warnUntracked = "{n} active products do not track stock, so no quantity is shown for them.",
            secProducts = "Product-wise sales",
            colSales = "Sales",
            colCost = "Cost",
            colProfit = "Gross profit",
            productNote = "Product sales are after item discounts. Whole-bill discounts are not spread over products, so this total can be higher than Total sales.",
            costMissingLegend = "- means the purchase cost is missing for some sold lines of that product.",
            noProducts = "No products were sold in this period.",
            secExpenses = "Expenses by category",
            colCategory = "Category",
            colCount = "Count",
            voidedNote = "Voided expenses ({n}, {amount}) are excluded.",
            secOutstanding = "Outstanding balances by customer",
            colCustomer = "Customer",
            colLastUdhaar = "Last udhaar",
            colBalance = "Balance",
            total = "Total",
            noOutstanding = "No customer owes money.",
            secInventory = "Inventory summary",
            activeProducts = "Active products",
            trackedProducts = "Stock-tracked products",
            lowStock = "Low stock",
            outOfStock = "Out of stock",
            stockValue = "Stock value at purchase price",
            colOnHand = "On hand",
            colMin = "Minimum",
            colStatus = "Status",
            statusOk = "OK",
            statusLow = "Low",
            statusOut = "Out",
            lowOutHeading = "Low and out-of-stock products",
            noLowOut = "No tracked product is low or out of stock.",
            fullListInCsv = "The complete stock list is in the CSV export.",
            continued = "continued"
        )

        val Urdu = ReportStrings(
            title = "کاروباری رپورٹ",
            period = "مدت",
            secSummary = "خلاصہ",
            totalSales = "کل فروخت",
            bills = "{n} بل",
            cashSales = "نقد فروخت (کاؤنٹر پر ادا)",
            creditSales = "ادھار فروخت (کسٹمر کھاتے میں باقی)",
            discounts = "دی گئی رعایت",
            reversedBills = "منسوخ بل، شمار نہیں: {n} ({amount})",
            paymentsReceived = "وصول شدہ ادائیگیاں",
            payments = "{n} ادائیگیاں",
            reversedPayments = "منسوخ ادائیگیاں، شمار نہیں: {n} ({amount})",
            paymentsNotSales = "ادائیگیاں کسٹمرز سے وصول کی گئی رقم ہیں۔ یہ فروخت نہیں ہیں اور فروخت میں شامل نہیں کی جاتیں۔",
            outstanding = "واجب الادا بقایا",
            customers = "{n} کسٹمر",
            outstandingAsOf = "{date} تک کے موجودہ بقایا۔ مدت تک محدود نہیں۔",
            expenses = "اخراجات",
            expensesCount = "{n} اخراجات",
            notRecorded = "درج نہیں",
            costOfGoods = "فروخت شدہ مال کی خریدی لاگت",
            grossProfit = "مجموعی منافع",
            notAvailable = "دستیاب نہیں",
            noSales = "اس مدت میں کوئی فروخت نہیں",
            secWarnings = "ڈیٹا کے انتباہات",
            warnCost = "{n} میں سے {m} فروخت شدہ آئٹمز کی خریدی لاگت درج نہیں۔ خریدی لاگت اور مجموعی منافع کا حساب نہیں کیا گیا۔",
            warnNoExpenses = "ایپ میں کوئی خرچہ درج نہیں۔ اخراجات معلوم نہیں ہیں، صفر نہیں۔",
            warnStockNoPrice = "اسٹاک ٹریک ہونے والی کسی پروڈکٹ کی خریدی قیمت درج نہیں، اس لیے اسٹاک کی قیمت دستیاب نہیں۔",
            warnStockPartial = "{n} اسٹاک ٹریک پروڈکٹس کی خریدی قیمت درج نہیں اور وہ اسٹاک کی قیمت میں شامل نہیں۔",
            warnUntracked = "{n} فعال پروڈکٹس کا اسٹاک ٹریک نہیں ہوتا، اس لیے ان کی مقدار نہیں دکھائی گئی۔",
            secProducts = "پروڈکٹ کے مطابق فروخت",
            colSales = "فروخت",
            colCost = "لاگت",
            colProfit = "مجموعی منافع",
            productNote = "پروڈکٹ کی فروخت آئٹم رعایت کے بعد ہے۔ پورے بل کی رعایت پروڈکٹس پر تقسیم نہیں ہوتی، اس لیے یہ کل رقم کل فروخت سے زیادہ ہو سکتی ہے۔",
            costMissingLegend = "- کا مطلب ہے اس پروڈکٹ کی کچھ فروخت شدہ آئٹمز کی خریدی لاگت درج نہیں۔",
            noProducts = "اس مدت میں کوئی پروڈکٹ فروخت نہیں ہوئی۔",
            secExpenses = "زمرے کے مطابق اخراجات",
            colCategory = "زمرہ",
            colCount = "تعداد",
            voidedNote = "کالعدم اخراجات ({n}، {amount}) شامل نہیں۔",
            secOutstanding = "کسٹمر کے مطابق بقایا",
            colCustomer = "کسٹمر",
            colLastUdhaar = "آخری ادھار",
            colBalance = "بقایا",
            total = "کل",
            noOutstanding = "کسی کسٹمر کے ذمے رقم نہیں۔",
            secInventory = "اسٹاک کا خلاصہ",
            activeProducts = "فعال پروڈکٹس",
            trackedProducts = "اسٹاک ٹریک ہونے والی پروڈکٹس",
            lowStock = "کم اسٹاک",
            outOfStock = "اسٹاک ختم",
            stockValue = "اسٹاک کی قیمت (خریدی قیمت پر)",
            colOnHand = "موجود",
            colMin = "کم از کم",
            colStatus = "حالت",
            statusOk = "ٹھیک",
            statusLow = "کم",
            statusOut = "ختم",
            lowOutHeading = "کم اور ختم شدہ اسٹاک والی پروڈکٹس",
            noLowOut = "کوئی ٹریک شدہ پروڈکٹ کم یا ختم نہیں۔",
            fullListInCsv = "مکمل اسٹاک فہرست CSV ایکسپورٹ میں ہے۔",
            continued = "جاری"
        )
    }
}

/**
 * The business report PDF. Same engine, fonts and printable look as receipts and statements: white page, dark text,
 * thin burnt-orange rules. Sections start where they fit: a heading is never left alone at the bottom of a page, a
 * table header repeats on every page, and a row is never split across pages.
 */
object ReportLayout {

    private val BODY = TextStyle(9.5f)
    private val BODY_BOLD = TextStyle(9.5f, FontWeight.Bold)
    private val SMALL_MUTED = TextStyle(8.5f, FontWeight.Regular, DocColors.MUTED)
    private val TH = TextStyle(8.5f, FontWeight.Bold)
    private val TB = TextStyle(8.5f)
    private val TB_BOLD = TextStyle(8.5f, FontWeight.Bold)
    private val TB_MUTED = TextStyle(8.5f, FontWeight.Regular, DocColors.MUTED)
    private val HEADING = TextStyle(11f, FontWeight.Bold, DocColors.ACCENT_TEXT)
    private val WARN = TextStyle(9f, FontWeight.Medium, DocColors.INK)
    private val WARN_TITLE = TextStyle(9.5f, FontWeight.Bold, DocColors.DANGER)
    private val UNAVAILABLE = TextStyle(9.5f, FontWeight.Bold, DocColors.ACCENT_TEXT)

    fun report(d: ReportExportData, lang: DocLanguage, spec: PageSpec, m: TextMeasurer): LaidOutDocument {
        d.verify()
        val f = DocFormat(lang, d.currency, d.zone)
        val ds = DocStrings.of(lang)
        val rs = ReportStrings.of(lang)
        val b = DocBuilder(spec, m, lang.isRtl)

        val periodText = f.period(d.range)
        fun continuation(sectionTitle: String? = null) {
            b.newPage()
            DocLayouts.compactHeader(
                b, f, d.shop, rs.title,
                rs.period + ": " + periodText + (if (sectionTitle != null) "   -   $sectionTitle (${rs.continued})" else "")
            )
        }
        /** Starts a new page when the next block (heading plus its first rows) would not fit. */
        fun ensure(height: Float) { if (b.y + height > b.bottom) continuation() }

        fun heading(text: String, keepWith: Float) {
            ensure(b.lineHeight(HEADING) + 14f + keepWith)
            b.y += 8f
            b.y += b.textBox(text, HEADING, b.left, b.width, Side.Start)
            b.y += 2f
            b.rule(b.y, DocColors.BRAND, 1.0f)
            b.y += 5f
        }

        // ---------------------------------------------------------------------------------------------
        // Page 1 header
        // ---------------------------------------------------------------------------------------------
        b.newPage()
        DocLayouts.header(b, f, d.shop, rs.title, listOf(rs.period + ": " + periodText), ds)
        DocLayouts.infoGrid(
            b, listOf(
                rs.period to periodText,
                ds.generatedOn to f.dateTime(d.generatedAtMillis),
                ds.currencyLabel to d.currency.code
            )
        )

        // ---------------------------------------------------------------------------------------------
        // Summary
        // ---------------------------------------------------------------------------------------------
        val sumCols = b.resolve(listOf(Col(-1f, Side.Start), Col(130f, Side.End)))
        class SumRow(val label: String, val value: String, val notes: List<String> = emptyList(), val strong: Boolean = false, val unavailable: Boolean = false)

        val rows = ArrayList<SumRow>()
        rows += SumRow(rs.totalSales, f.money(d.salesTotalMinor), listOf(rs.n(rs.bills, d.billCount)), strong = true)
        rows += SumRow(rs.cashSales, f.money(d.cashSalesMinor))
        rows += SumRow(rs.creditSales, f.money(d.creditSalesMinor))
        rows += SumRow(rs.discounts, f.money(d.discountsMinor))
        rows += SumRow(
            rs.paymentsReceived, f.money(d.paymentsTotalMinor),
            listOf(rs.n(rs.payments, d.paymentCount), rs.paymentsNotSales), strong = true
        )
        rows += SumRow(
            rs.outstanding, f.money(d.outstandingTotalMinor),
            listOf(rs.n(rs.customers, d.outstandingCustomers), rs.outstandingAsOf.replace("{date}", f.date(d.generatedAtMillis))), strong = true
        )
        if (d.expenses.tracked) {
            val notes = arrayListOf(rs.n(rs.expensesCount, d.expenses.activeCount))
            if (d.expenses.voidedCount > 0) notes += rs.voidedNote.replace("{n}", d.expenses.voidedCount.toString()).replace("{amount}", f.money(d.expenses.voidedMinor))
            rows += SumRow(rs.expenses, f.money(d.expenses.totalMinor), notes)
        } else {
            rows += SumRow(rs.expenses, rs.notRecorded, unavailable = true)
        }
        when (d.profit.status) {
            ExportProfitStatus.NoSales -> {
                rows += SumRow(rs.costOfGoods, rs.noSales, unavailable = true)
                rows += SumRow(rs.grossProfit, rs.noSales, unavailable = true)
            }
            ExportProfitStatus.Complete -> {
                rows += SumRow(rs.costOfGoods, f.money(d.profit.recordedCostMinor))
                rows += SumRow(rs.grossProfit, f.money(d.profit.grossProfitMinor ?: 0L), strong = true)
            }
            ExportProfitStatus.IncompleteCost -> {
                rows += SumRow(rs.costOfGoods, rs.notAvailable, unavailable = true)
                rows += SumRow(rs.grossProfit, rs.notAvailable, unavailable = true)
            }
        }

        heading(rs.secSummary, 60f)
        b.rule(b.y, DocColors.RULE)
        for (r in rows) {
            val labelStyle = if (r.strong) BODY_BOLD else BODY
            val valueStyle = if (r.unavailable) UNAVAILABLE else labelStyle
            val cells = listOf(
                Cell(r.label, labelStyle, r.notes.map { it to SMALL_MUTED }),
                Cell(r.value, valueStyle)
            )
            ensure(b.rowHeight(sumCols, cells))
            b.drawRow(sumCols, cells, minHeight = 18f)
        }
        // Reversed items are listed under the summary, never inside the totals above.
        val extras = ArrayList<String>()
        if (d.reversedBillCount > 0) extras += rs.reversedBills.replace("{n}", d.reversedBillCount.toString()).replace("{amount}", f.money(d.reversedBillMinor))
        if (d.reversedPaymentCount > 0) extras += rs.reversedPayments.replace("{n}", d.reversedPaymentCount.toString()).replace("{amount}", f.money(d.reversedPaymentMinor))
        for (e in extras) {
            ensure(b.textHeight(e, SMALL_MUTED, b.width) + 4f)
            b.y += 3f
            b.y += b.textBox(e, SMALL_MUTED, b.left, b.width, Side.Start)
        }

        // ---------------------------------------------------------------------------------------------
        // Data warnings
        // ---------------------------------------------------------------------------------------------
        val warnings = ArrayList<String>()
        if (d.profit.status == ExportProfitStatus.IncompleteCost)
            warnings += rs.n(rs.warnCost, d.profit.lineCount, d.profit.linesWithoutCost)
        if (!d.expenses.tracked) warnings += rs.warnNoExpenses
        if (d.inventory.trackedProducts > 0 && d.inventory.valuationMinor == null) warnings += rs.warnStockNoPrice
        else if (d.inventory.unpricedProducts > 0) warnings += rs.n(rs.warnStockPartial, d.inventory.unpricedProducts)
        if (d.inventory.untrackedProducts > 0) warnings += rs.n(rs.warnUntracked, d.inventory.untrackedProducts)
        if (warnings.isNotEmpty()) {
            val innerW = b.width - 16f
            val h = 6f + b.lineHeight(WARN_TITLE) + 3f + warnings.sumOf { b.textHeight("- $it", WARN, innerW).toDouble() }.toFloat() + 3f * warnings.size + 4f
            ensure(h + 12f)
            b.y += 12f
            val top = b.y
            b.rect(b.left, top, b.width, h, DocColors.FILL, DocColors.DANGER, 1.0f)
            var yy = top + 6f
            yy += b.textBox(rs.secWarnings, WARN_TITLE, b.left + 8f, innerW, Side.Start, yy) + 3f
            for (w in warnings) yy += b.textBox("- $w", WARN, b.left + 8f, innerW, Side.Start, yy) + 3f
            b.y = top + h
        }

        // ---------------------------------------------------------------------------------------------
        // Product-wise sales
        // ---------------------------------------------------------------------------------------------
        run {
            val cols = b.resolve(
                listOf(
                    Col(22f, Side.Center), Col(-1f, Side.Start), Col(48f, Side.End), Col(36f, Side.Start),
                    Col(74f, Side.End), Col(66f, Side.End), Col(66f, Side.End)
                )
            )
            val head = listOf(
                Cell("#", TH), Cell(ds.colProduct, TH), Cell(ds.colQty, TH), Cell(ds.colUnit, TH),
                Cell(rs.colSales, TH), Cell(rs.colCost, TH), Cell(rs.colProfit, TH)
            )
            fun tableHeader() = b.drawRow(cols, head, fill = DocColors.FILL, bottomRule = DocColors.BRAND)
            if (d.products.isEmpty()) {
                heading(rs.secProducts, 20f)
                b.y += b.textBox(rs.noProducts, SMALL_MUTED, b.left, b.width, Side.Start)
            } else {
                val firstRowH = b.rowHeight(cols, productCells(d.products[0], 1, f, lang))
                heading(rs.secProducts, b.rowHeight(cols, head) + firstRowH)
                tableHeader()
                d.products.forEachIndexed { i, p ->
                    val cells = productCells(p, i + 1, f, lang)
                    val h = b.rowHeight(cols, cells)
                    if (b.y + h > b.bottom) { continuation(rs.secProducts); tableHeader() }
                    b.drawRow(cols, cells)
                }
                val totalNet = d.products.sumOf { it.netMinor }
                val totalCells = listOf(
                    Cell("", TB), Cell(rs.total, TB_BOLD), Cell("", TB), Cell("", TB), Cell(f.money(totalNet), TB_BOLD), Cell("", TB), Cell("", TB)
                )
                ensure(b.rowHeight(cols, totalCells) + b.textHeight(rs.productNote, SMALL_MUTED, b.width) + b.textHeight(rs.costMissingLegend, SMALL_MUTED, b.width) + 8f)
                b.drawRow(cols, totalCells, fill = DocColors.FILL, bottomRule = DocColors.BRAND)
                b.y += 4f
                b.y += b.textBox(rs.productNote, SMALL_MUTED, b.left, b.width, Side.Start)
                if (d.products.any { !it.costComplete }) b.y += b.textBox(rs.costMissingLegend, SMALL_MUTED, b.left, b.width, Side.Start)
            }
        }

        // ---------------------------------------------------------------------------------------------
        // Expenses by category (only when expenses exist)
        // ---------------------------------------------------------------------------------------------
        if (d.expenses.tracked) run {
            val cols = b.resolve(listOf(Col(-1f, Side.Start), Col(50f, Side.End), Col(100f, Side.End)))
            val head = listOf(Cell(rs.colCategory, TH), Cell(rs.colCount, TH), Cell(ds.colAmount, TH))
            if (d.expenses.categories.isEmpty()) {
                heading(rs.secExpenses, 20f)
                b.y += b.textBox(rs.n(rs.expensesCount, 0), SMALL_MUTED, b.left, b.width, Side.Start)
            } else {
                val first = listOf(Cell(d.expenses.categories[0].category, TB), Cell(f.ltr(d.expenses.categories[0].count.toString()), TB), Cell(f.money(d.expenses.categories[0].totalMinor), TB))
                heading(rs.secExpenses, b.rowHeight(cols, head) + b.rowHeight(cols, first))
                fun tableHeader() = b.drawRow(cols, head, fill = DocColors.FILL, bottomRule = DocColors.BRAND)
                tableHeader()
                for (c in d.expenses.categories) {
                    val cells = listOf(Cell(c.category, TB), Cell(f.ltr(c.count.toString()), TB), Cell(f.money(c.totalMinor), TB))
                    if (b.y + b.rowHeight(cols, cells) > b.bottom) { continuation(rs.secExpenses); tableHeader() }
                    b.drawRow(cols, cells)
                }
                val tot = listOf(Cell(rs.total, TB_BOLD), Cell(f.ltr(d.expenses.activeCount.toString()), TB_BOLD), Cell(f.money(d.expenses.totalMinor), TB_BOLD))
                ensure(b.rowHeight(cols, tot))
                b.drawRow(cols, tot, fill = DocColors.FILL, bottomRule = DocColors.BRAND)
            }
        }

        // ---------------------------------------------------------------------------------------------
        // Outstanding balances
        // ---------------------------------------------------------------------------------------------
        run {
            val cols = b.resolve(
                listOf(Col(22f, Side.Center), Col(-1f, Side.Start), Col(96f, Side.Start), Col(70f, Side.Start), Col(84f, Side.End))
            )
            val head = listOf(Cell("#", TH), Cell(rs.colCustomer, TH), Cell(ds.phone, TH), Cell(rs.colLastUdhaar, TH), Cell(rs.colBalance, TH))
            fun tableHeader() = b.drawRow(cols, head, fill = DocColors.FILL, bottomRule = DocColors.BRAND)
            fun rowCells(i: Int, o: ExportOutstandingRow) = listOf(
                Cell(f.ltr((i + 1).toString()), TB), Cell(o.customerName, TB), Cell(f.phone(o.phone) ?: "", TB),
                Cell(if (o.lastUdhaarMillis != null) f.date(o.lastUdhaarMillis) else "", TB), Cell(f.money(o.balanceMinor), TB)
            )
            if (d.outstanding.isEmpty()) {
                heading(rs.secOutstanding, 20f)
                b.y += b.textBox(rs.noOutstanding, SMALL_MUTED, b.left, b.width, Side.Start)
            } else {
                heading(rs.secOutstanding, b.rowHeight(cols, head) + b.rowHeight(cols, rowCells(0, d.outstanding[0])))
                tableHeader()
                d.outstanding.forEachIndexed { i, o ->
                    val cells = rowCells(i, o)
                    if (b.y + b.rowHeight(cols, cells) > b.bottom) { continuation(rs.secOutstanding); tableHeader() }
                    b.drawRow(cols, cells)
                }
                val tot = listOf(Cell("", TB), Cell(rs.total, TB_BOLD), Cell("", TB), Cell("", TB), Cell(f.money(d.outstandingTotalMinor), TB_BOLD))
                ensure(b.rowHeight(cols, tot) + 14f)
                b.drawRow(cols, tot, fill = DocColors.FILL, bottomRule = DocColors.BRAND)
                b.y += 3f
                b.y += b.textBox(rs.outstandingAsOf.replace("{date}", f.date(d.generatedAtMillis)), SMALL_MUTED, b.left, b.width, Side.Start)
            }
        }

        // ---------------------------------------------------------------------------------------------
        // Inventory summary
        // ---------------------------------------------------------------------------------------------
        run {
            val inv = d.inventory
            val cols2 = b.resolve(listOf(Col(-1f, Side.Start), Col(130f, Side.End)))
            val summaryRows = ArrayList<Pair<String, Cell>>()
            summaryRows += rs.activeProducts to Cell(f.ltr(inv.activeProducts.toString()), BODY)
            summaryRows += rs.trackedProducts to Cell(f.ltr(inv.trackedProducts.toString()), BODY)
            summaryRows += rs.lowStock to Cell(f.ltr(inv.lowCount.toString()), BODY)
            summaryRows += rs.outOfStock to Cell(f.ltr(inv.outCount.toString()), BODY)
            summaryRows += rs.stockValue to
                (if (inv.valuationMinor == null) Cell(rs.notAvailable, UNAVAILABLE) else Cell(f.money(inv.valuationMinor), BODY_BOLD))
            heading(rs.secInventory, 4 * b.rowHeight(cols2, listOf(Cell("x", BODY), Cell("1", BODY)), 18f))
            for ((label, value) in summaryRows) {
                val cells = listOf(Cell(label, BODY), value)
                ensure(b.rowHeight(cols2, cells, 18f))
                b.drawRow(cols2, cells, minHeight = 18f)
            }
            // The full stock list is in the CSV; the PDF lists only what needs attention.
            val attention = inv.rows.filter { it.status != "OK" }
            b.y += 8f
            if (attention.isEmpty()) {
                if (inv.trackedProducts > 0) b.y += b.textBox(rs.noLowOut, SMALL_MUTED, b.left, b.width, Side.Start)
            } else {
                val cols = b.resolve(listOf(Col(-1f, Side.Start), Col(70f, Side.End), Col(36f, Side.Start), Col(60f, Side.End), Col(56f, Side.Start)))
                val head = listOf(Cell(ds.colProduct, TH), Cell(rs.colOnHand, TH), Cell(ds.colUnit, TH), Cell(rs.colMin, TH), Cell(rs.colStatus, TH))
                fun cellsOf(r: ExportStockRow) = listOf(
                    Cell(r.name, TB), Cell(f.qty(r.levelMilli), TB), Cell(r.unit, TB),
                    Cell(if (r.minStockMilli > 0) f.qty(r.minStockMilli) else "", TB),
                    Cell(when (r.status) { "OUT" -> rs.statusOut; "LOW" -> rs.statusLow; else -> rs.statusOk }, if (r.status == "OUT") TextStyle(8.5f, FontWeight.Bold, DocColors.DANGER) else TB_BOLD)
                )
                ensure(b.lineHeight(BODY_BOLD) + 6f + b.rowHeight(cols, head) + b.rowHeight(cols, cellsOf(attention[0])))
                b.y += b.textBox(rs.lowOutHeading, BODY_BOLD, b.left, b.width, Side.Start) + 3f
                fun tableHeader() = b.drawRow(cols, head, fill = DocColors.FILL, bottomRule = DocColors.BRAND)
                tableHeader()
                for (r in attention) {
                    val cells = cellsOf(r)
                    if (b.y + b.rowHeight(cols, cells) > b.bottom) { continuation(rs.secInventory); tableHeader() }
                    b.drawRow(cols, cells)
                }
            }
            if (inv.trackedProducts > 0) {
                ensure(b.textHeight(rs.fullListInCsv, SMALL_MUTED, b.width) + 6f)
                b.y += 4f
                b.y += b.textBox(rs.fullListInCsv, SMALL_MUTED, b.left, b.width, Side.Start)
            }
        }

        return b.finish(rs.title, lang, ds.generatedOn + ": " + f.dateTime(d.generatedAtMillis)) { n, t ->
            ds.pageOf(n, t).let { p -> if (lang.isRtl) p.replace(Regex("\\d+")) { r -> f.ltr(r.value) } else p }
        }
    }

    private fun productCells(p: ExportProductRow, number: Int, f: DocFormat, lang: DocLanguage): List<Cell> {
        val na = Cell("-", TB_MUTED)
        return listOf(
            Cell(f.ltr(number.toString()), TB), Cell(p.name.ifBlank { "-" }, TB), Cell(f.qty(p.qtyMilli), TB), Cell(p.unit, TB),
            Cell(f.money(p.netMinor), TB),
            if (p.costMinor != null) Cell(f.money(p.costMinor), TB) else na,
            if (p.grossProfitMinor != null) Cell(f.money(p.grossProfitMinor), TB_BOLD) else na
        )
    }
}
