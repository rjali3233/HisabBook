package com.hisabbook.app.domain.docs

import com.hisabbook.app.domain.Currency
import com.hisabbook.app.domain.DateRange
import com.hisabbook.app.domain.Quantity
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/*
 * Report export (PDF and CSV). Pure Kotlin, no Android, so totals, filters and file contents are unit tested on the JVM.
 *
 * Everything here is a flat snapshot of what the Reports queries returned for ONE date range. The export never
 * recalculates a figure with different rules than the Reports screen: it receives the same summaries and only adds
 * the record-level rows (bills, payments, expenses, stock lines) the CSV needs.
 *
 * Accounting rules kept in the model:
 *  - Sales and payments are separate lists and separate totals; a payment is never a sale.
 *  - Reversed bills / payments are listed (status REVERSED) so the audit trail is visible, but every total excludes them.
 *  - Cost, gross profit and stock value are nullable: null = not available, never 0.
 *  - Outstanding balances and inventory are "as of the moment of export", not limited to the date range; both
 *    outputs say so.
 */

/** One bill of the range (reversed ones included, marked). Customer null = walk-in cash sale. */
data class ExportSaleRow(
    val billNumber: Long,
    val timeMillis: Long,
    val customerName: String?,
    val totalMinor: Long,
    val paidMinor: Long,
    val remainingMinor: Long,
    val discountMinor: Long,
    /** PAID, PARTIAL, UNPAID or REVERSED (the stored sale status). */
    val status: String,
    val note: String?
) {
    val reversed: Boolean get() = status == "REVERSED"
}

/** One payment received in the range (positive amount). A reversed payment is listed but never counted. */
data class ExportPaymentRow(
    val timeMillis: Long,
    val customerName: String,
    val amountMinor: Long,
    val reversed: Boolean,
    val note: String?
)

data class ExportOutstandingRow(
    val customerName: String,
    val phone: String?,
    val balanceMinor: Long,
    /** Latest credit sale or previous-udhaar date; null when unknown. */
    val lastUdhaarMillis: Long?
)

/** Product-wise sales, already merged and normalised by the report (1500 g shows as 1.5 kg). */
data class ExportProductRow(
    val name: String,
    val qtyMilli: Long,
    val unit: String,
    /** Sales after item discounts (whole-bill discounts are not allocated to products). */
    val netMinor: Long,
    /** Null unless EVERY line of this product has a recorded purchase cost. */
    val costMinor: Long?,
    val grossProfitMinor: Long?,
    val lines: Int,
    val costedLines: Int
) {
    val costComplete: Boolean get() = costMinor != null
}

data class ExportExpenseRow(
    val timeMillis: Long,
    val category: String,
    val description: String?,
    val amountMinor: Long,
    val voided: Boolean,
    val voidReason: String?
)

data class ExportExpenseCategory(val category: String, val count: Int, val totalMinor: Long)

/** One stock-tracked product at the moment of export. Value is null when no purchase price is recorded. */
data class ExportStockRow(
    val name: String,
    val category: String?,
    val levelMilli: Long,
    val unit: String,
    val minStockMilli: Long,
    val purchasePriceMinor: Long?,
    val valueMinor: Long?,
    /** OK, LOW or OUT. */
    val status: String
)

enum class ExportProfitStatus { NoSales, Complete, IncompleteCost }

data class ExportProfit(
    val status: ExportProfitStatus,
    val netRevenueMinor: Long,
    val recordedCostMinor: Long,
    /** Null unless the status is Complete (or NoSales, where it is a true zero). */
    val grossProfitMinor: Long?,
    val lineCount: Int,
    val linesWithoutCost: Int
)

data class ExportExpenses(
    /** False until the first expense has ever been recorded: then "Expenses" is "not recorded", not Rs. 0. */
    val tracked: Boolean,
    val activeCount: Int,
    val totalMinor: Long,
    val voidedCount: Int,
    val voidedMinor: Long,
    val categories: List<ExportExpenseCategory>,
    val rows: List<ExportExpenseRow>
)

data class ExportInventory(
    val activeProducts: Int,
    val trackedProducts: Int,
    val untrackedProducts: Int,
    val lowCount: Int,
    val outCount: Int,
    /** Null when no tracked product has a purchase price. */
    val valuationMinor: Long?,
    val unpricedProducts: Int,
    val rows: List<ExportStockRow>
)

/** Everything a report export is made from. */
data class ReportExportData(
    val shop: ShopInfo,
    val currency: Currency,
    val range: DateRange,
    val zone: ZoneId,
    val generatedAtMillis: Long,

    val billCount: Int,
    val salesTotalMinor: Long,
    val cashSalesMinor: Long,
    val creditSalesMinor: Long,
    val discountsMinor: Long,
    val reversedBillCount: Int,
    val reversedBillMinor: Long,

    val paymentCount: Int,
    val paymentsTotalMinor: Long,
    val reversedPaymentCount: Int,
    val reversedPaymentMinor: Long,

    val outstandingCustomers: Int,
    val outstandingTotalMinor: Long,

    val profit: ExportProfit,
    val expenses: ExportExpenses,
    val inventory: ExportInventory,

    val sales: List<ExportSaleRow>,
    val payments: List<ExportPaymentRow>,
    val outstanding: List<ExportOutstandingRow>,
    val products: List<ExportProductRow>
) {
    /** Totals recomputed from the listed rows; must equal the summary figures (checked by [verify]). */
    private val listedSalesTotal: Long get() = sales.filter { !it.reversed }.sumOf { it.totalMinor }
    private val listedCash: Long get() = sales.filter { !it.reversed }.sumOf { it.paidMinor }
    private val listedCredit: Long get() = sales.filter { !it.reversed }.sumOf { it.remainingMinor }
    private val listedPayments: Long get() = payments.filter { !it.reversed }.sumOf { it.amountMinor }

    /**
     * Refuses to produce a document whose detail rows disagree with its totals (same policy as receipts and
     * statements). Returns normally when every figure reconciles.
     */
    fun verify() {
        fun bad(what: String): Nothing = throw DocumentIntegrityException("Report export: $what does not reconcile")
        if (listedSalesTotal != salesTotalMinor || sales.count { !it.reversed } != billCount) bad("sales")
        if (listedCash != cashSalesMinor || listedCredit != creditSalesMinor) bad("cash/credit split")
        if (cashSalesMinor + creditSalesMinor != salesTotalMinor) bad("cash + credit")
        if (listedPayments != paymentsTotalMinor || payments.count { !it.reversed } != paymentCount) bad("payments")
        if (outstanding.sumOf { it.balanceMinor } != outstandingTotalMinor || outstanding.size != outstandingCustomers) bad("outstanding")
        if (expenses.rows.filter { !it.voided }.sumOf { it.amountMinor } != expenses.totalMinor) bad("expenses")
        if (profit.status == ExportProfitStatus.Complete &&
            profit.grossProfitMinor != profit.netRevenueMinor - profit.recordedCostMinor
        ) bad("gross profit")
        if (profit.status == ExportProfitStatus.IncompleteCost && profit.grossProfitMinor != null) bad("gross profit (incomplete cost)")
    }
}

// ---------------------------------------------------------------------------------------------------------------
// CSV
// ---------------------------------------------------------------------------------------------------------------

/**
 * RFC 4180 writer. Fields containing a comma, a double quote, CR or LF are quoted and inner quotes doubled. Lines end
 * in CRLF (what Excel writes). Text is UTF-8 with a byte-order mark so Excel opens Urdu correctly instead of
 * guessing a legacy code page.
 */
object CsvWriter {
    const val BOM = "\uFEFF"
    private const val EOL = "\r\n"

    /**
     * Spreadsheet formula protection for TEXT fields typed by users (names, descriptions, notes). A cell that starts
     * with = + - @ (or a tab / CR) would be run as a formula by Excel and Sheets, so one apostrophe is put in front. Numeric
     * columns never go through this: they are written by [amount] / [qty] from Long values.
     */
    fun safeText(s: String?): String {
        if (s.isNullOrEmpty()) return ""
        val first = s[0]
        return if (first == '=' || first == '+' || first == '-' || first == '@' || first == '\t' || first == '\r') "'$s" else s
    }

    /** A phone number made only of digits, spaces and + - ( ) is plain data, not a formula: kept exactly as stored. */
    fun safePhone(s: String?): String =
        if (s.isNullOrEmpty()) "" else if (Regex("^[+0-9][0-9 +()-]*$").matches(s)) s else safeText(s)

    fun field(raw: String): String {
        val needsQuote = raw.any { it == ',' || it == '"' || it == '\r' || it == '\n' }
        return if (needsQuote) "\"" + raw.replace("\"", "\"\"") + "\"" else raw
    }

    fun row(fields: List<String>): String = fields.joinToString(",") { field(it) } + EOL

    /** Minor units as a plain decimal with exactly two places and no currency symbol or thousands separator: "1250.50". */
    fun amount(minor: Long?): String {
        if (minor == null) return ""
        val negative = minor < 0
        val abs = if (minor == Long.MIN_VALUE) Long.MAX_VALUE else Math.abs(minor)
        return (if (negative) "-" else "") + (abs / 100) + "." + (abs % 100).toString().padStart(2, '0')
    }

    /** Thousandths as a plain decimal ("1.5"), never rounded. */
    fun qty(milli: Long?): String = if (milli == null) "" else Quantity.formatMilli(milli)
}

object ReportCsv {

    val HEADER = listOf(
        "Section", "Date", "Time", "Reference", "Customer", "Phone", "Product", "Category", "Description",
        "Quantity", "Unit", "Amount", "Paid", "Balance", "Cost", "Gross Profit", "Status", "Note"
    )

    private val DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd", Locale.ENGLISH)
    private val TIME = DateTimeFormatter.ofPattern("HH:mm", Locale.ENGLISH)

    /** Header with the currency in the money column names, so the file is self-explanatory outside the app. */
    private fun header(code: String): List<String> = HEADER.map {
        when (it) {
            "Amount", "Paid", "Balance", "Cost", "Gross Profit" -> "$it ($code)"
            else -> it
        }
    }

    /**
     * The whole report as one table: every row has the same 18 columns and a "Section" value, so the file can be
     * filtered by section in Excel or Sheets. Sections: REPORT, SUMMARY, WARNING, SALE, PAYMENT, OUTSTANDING,
     * PRODUCT_SALES, EXPENSE_CATEGORY, EXPENSE, INVENTORY_SUMMARY, INVENTORY. Empty cells mean "not applicable" or
     * "not available" - never zero.
     */
    fun build(d: ReportExportData): String {
        d.verify()
        val z = d.zone
        val sb = StringBuilder(CsvWriter.BOM)
        sb.append(CsvWriter.row(header(d.currency.code)))

        fun date(ms: Long?) = if (ms != null && ms > 0L) DATE.format(Instant.ofEpochMilli(ms).atZone(z)) else ""
        fun time(ms: Long?) = if (ms != null && ms > 0L) TIME.format(Instant.ofEpochMilli(ms).atZone(z)) else ""
        fun t(s: String?) = CsvWriter.safeText(s)

        /** A row from named parts; everything not given is an empty cell. */
        fun line(
            section: String, date: String = "", time: String = "", ref: String = "", customer: String = "",
            phone: String = "", product: String = "", category: String = "", description: String = "",
            quantity: String = "", unit: String = "", amount: String = "", paid: String = "", balance: String = "",
            cost: String = "", profit: String = "", status: String = "", note: String = ""
        ) {
            sb.append(CsvWriter.row(listOf(
                section, date, time, ref, customer, phone, product, category, description,
                quantity, unit, amount, paid, balance, cost, profit, status, note
            )))
        }
        fun amt(v: Long?) = CsvWriter.amount(v)

        // ---- REPORT: what this file is ----
        val from = d.range.fromMillis
        val toIncl = d.range.toExclusiveMillis?.minus(1)
        line("REPORT", description = "Shop", note = t(d.shop.name))
        line("REPORT", description = "Report", note = "Business Report")
        line("REPORT", description = "Period start", date = if (from == null) "" else date(from), note = if (from == null) "All time (no start date)" else "")
        line("REPORT", description = "Period end", date = if (toIncl == null) "" else date(toIncl), note = if (toIncl == null) "All time (no end date)" else "")
        line("REPORT", description = "Generated", date = date(d.generatedAtMillis), time = time(d.generatedAtMillis), note = "Time zone ${d.zone.id}")
        line("REPORT", description = "Currency", note = d.currency.code)
        line("REPORT", description = "Scope",
            note = "SALE, PAYMENT, PRODUCT_SALES and EXPENSE rows are limited to the period above. OUTSTANDING and INVENTORY rows are as of the time generated.")

        // ---- SUMMARY ----
        line("SUMMARY", description = "Total sales (after discounts, reversed bills excluded)", amount = amt(d.salesTotalMinor), note = "${d.billCount} bills")
        line("SUMMARY", description = "Cash sales (paid at the counter)", amount = amt(d.cashSalesMinor))
        line("SUMMARY", description = "Credit sales (left on customer accounts)", amount = amt(d.creditSalesMinor))
        line("SUMMARY", description = "Discounts given", amount = amt(d.discountsMinor))
        if (d.reversedBillCount > 0)
            line("SUMMARY", description = "Reversed bills (not counted in sales)", amount = amt(d.reversedBillMinor), note = "${d.reversedBillCount} bills")
        line("SUMMARY", description = "Payments received (separate from sales)", amount = amt(d.paymentsTotalMinor), note = "${d.paymentCount} payments")
        if (d.reversedPaymentCount > 0)
            line("SUMMARY", description = "Reversed payments (not counted in payments)", amount = amt(d.reversedPaymentMinor), note = "${d.reversedPaymentCount} payments")
        line("SUMMARY", description = "Outstanding customer balances (as of generation)", amount = amt(d.outstandingTotalMinor), note = "${d.outstandingCustomers} customers")
        if (d.expenses.tracked) {
            line("SUMMARY", description = "Expenses", amount = amt(d.expenses.totalMinor), note = "${d.expenses.activeCount} expenses")
            if (d.expenses.voidedCount > 0)
                line("SUMMARY", description = "Voided expenses (not counted)", amount = amt(d.expenses.voidedMinor), note = "${d.expenses.voidedCount} expenses")
        } else {
            line("SUMMARY", description = "Expenses", note = "Not recorded: no expense has been entered in the app yet")
        }
        when (d.profit.status) {
            ExportProfitStatus.NoSales ->
                line("SUMMARY", description = "Gross profit", note = "No sales in this period")
            ExportProfitStatus.Complete -> {
                line("SUMMARY", description = "Purchase cost of goods sold", amount = "", cost = amt(d.profit.recordedCostMinor))
                line("SUMMARY", description = "Gross profit (sales - purchase cost)", profit = amt(d.profit.grossProfitMinor), amount = amt(d.profit.netRevenueMinor))
            }
            ExportProfitStatus.IncompleteCost ->
                line("SUMMARY", description = "Gross profit", status = "NOT AVAILABLE",
                    note = "${d.profit.linesWithoutCost} of ${d.profit.lineCount} sold lines have no recorded purchase cost, so profit is not calculated")
        }

        // ---- WARNING rows: the same caveats the PDF prints ----
        if (d.profit.status == ExportProfitStatus.IncompleteCost)
            line("WARNING", description = "Incomplete purchase cost data", note = "Purchase cost and gross profit are not shown as totals because ${d.profit.linesWithoutCost} sold lines have no recorded cost.")
        if (!d.expenses.tracked)
            line("WARNING", description = "No expense data", note = "No expense has ever been recorded, so expenses are not zero, they are unknown.")
        if (d.inventory.valuationMinor == null && d.inventory.trackedProducts > 0)
            line("WARNING", description = "Stock value not available", note = "No stock-tracked product has a purchase price.")
        if (d.inventory.unpricedProducts > 0 && d.inventory.valuationMinor != null)
            line("WARNING", description = "Stock value incomplete", note = "${d.inventory.unpricedProducts} tracked products have no purchase price and are not in the stock value.")
        if (d.inventory.untrackedProducts > 0)
            line("WARNING", description = "Products without stock tracking", note = "${d.inventory.untrackedProducts} active products do not track stock, so no quantity is shown for them.")

        // ---- SALE rows ----
        for (s in d.sales) line(
            "SALE", date = date(s.timeMillis), time = time(s.timeMillis), ref = "HB-" + s.billNumber.toString().padStart(5, '0'),
            customer = t(s.customerName ?: "Walk-in"), description = if (s.discountMinor > 0) "Discount " + amt(s.discountMinor) else "",
            amount = amt(s.totalMinor), paid = amt(s.paidMinor), balance = amt(s.remainingMinor),
            status = s.status, note = t(s.note)
        )

        // ---- PAYMENT rows ----
        for (p in d.payments) line(
            "PAYMENT", date = date(p.timeMillis), time = time(p.timeMillis), customer = t(p.customerName),
            description = "Payment received", amount = amt(p.amountMinor),
            status = if (p.reversed) "REVERSED" else "RECEIVED", note = t(p.note)
        )

        // ---- OUTSTANDING rows ----
        for (o in d.outstanding) line(
            "OUTSTANDING", date = date(o.lastUdhaarMillis), customer = t(o.customerName), phone = CsvWriter.safePhone(o.phone),
            description = "Balance owed (date = last udhaar)", balance = amt(o.balanceMinor), status = "OWES"
        )

        // ---- PRODUCT_SALES rows ----
        for (p in d.products) line(
            "PRODUCT_SALES", product = t(p.name), description = "Sold in period", quantity = CsvWriter.qty(p.qtyMilli), unit = t(p.unit),
            amount = amt(p.netMinor), cost = amt(p.costMinor), profit = amt(p.grossProfitMinor),
            status = if (p.costComplete) "COST COMPLETE" else "COST MISSING",
            note = if (p.costComplete) "" else "${p.lines - p.costedLines} of ${p.lines} sold lines have no purchase cost; cost and profit left blank"
        )

        // ---- EXPENSES ----
        if (d.expenses.tracked) {
            for (c in d.expenses.categories) line(
                "EXPENSE_CATEGORY", category = t(c.category), description = "Total by category", amount = amt(c.totalMinor), note = "${c.count} expenses"
            )
            for (e in d.expenses.rows) line(
                "EXPENSE", date = date(e.timeMillis), time = time(e.timeMillis), category = t(e.category),
                description = t(e.description), amount = amt(e.amountMinor),
                status = if (e.voided) "VOIDED" else "ACTIVE", note = t(e.voidReason)
            )
        }

        // ---- INVENTORY ----
        val inv = d.inventory
        line("INVENTORY_SUMMARY", description = "Active products", quantity = inv.activeProducts.toString())
        line("INVENTORY_SUMMARY", description = "Stock-tracked products", quantity = inv.trackedProducts.toString())
        line("INVENTORY_SUMMARY", description = "Low stock products", quantity = inv.lowCount.toString())
        line("INVENTORY_SUMMARY", description = "Out of stock products", quantity = inv.outCount.toString())
        line("INVENTORY_SUMMARY", description = "Stock value at purchase price", amount = amt(inv.valuationMinor),
            note = when {
                inv.valuationMinor == null -> "Not available: no tracked product has a purchase price"
                inv.unpricedProducts > 0 -> "Incomplete: ${inv.unpricedProducts} tracked products have no purchase price"
                else -> ""
            })
        for (r in inv.rows) line(
            "INVENTORY", product = t(r.name), category = t(r.category), description = "On hand (as of generation)",
            quantity = CsvWriter.qty(r.levelMilli), unit = t(r.unit), amount = amt(r.valueMinor), status = r.status,
            note = buildString {
                if (r.purchasePriceMinor != null) append("Purchase price per unit ").append(amt(r.purchasePriceMinor))
                else append("No purchase price recorded")
                if (r.minStockMilli > 0) append("; minimum stock ").append(CsvWriter.qty(r.minStockMilli))
            }
        )

        return sb.toString()
    }

    /** "HisabBook_Report_2026-12-01_to_2026-12-19.csv" ("..._All_Time.csv" for all time). */
    fun fileName(range: DateRange, zone: ZoneId, extension: String): String {
        fun day(ms: Long) = DATE.format(Instant.ofEpochMilli(ms).atZone(zone))
        val from = range.fromMillis
        val to = range.toExclusiveMillis?.minus(1)
        val part = when {
            from == null && to == null -> "All_Time"
            from != null && to != null -> "${day(from)}_to_${day(to)}"
            from != null -> "from_${day(from)}"
            else -> "until_${day(to!!)}"
        }
        return "HisabBook_Report_$part.$extension"
    }
}
