package com.hisabbook.app.data.docs

import android.content.Context
import com.hisabbook.app.data.db.ExpenseDao
import com.hisabbook.app.data.db.ReportsDao
import com.hisabbook.app.data.db.ShopDao
import com.hisabbook.app.data.db.StockDao
import com.hisabbook.app.data.repo.BusinessReport
import com.hisabbook.app.data.repo.ReportsRepository
import com.hisabbook.app.domain.Currency
import com.hisabbook.app.domain.DateRange
import com.hisabbook.app.domain.ProfitStatus
import com.hisabbook.app.domain.RangeSelection
import com.hisabbook.app.domain.StockStatus
import com.hisabbook.app.domain.docs.DocumentIntegrityException
import com.hisabbook.app.domain.docs.ExportExpenseCategory
import com.hisabbook.app.domain.docs.ExportExpenseRow
import com.hisabbook.app.domain.docs.ExportExpenses
import com.hisabbook.app.domain.docs.ExportInventory
import com.hisabbook.app.domain.docs.ExportOutstandingRow
import com.hisabbook.app.domain.docs.ExportProductRow
import com.hisabbook.app.domain.docs.ExportProfit
import com.hisabbook.app.domain.docs.ExportProfitStatus
import com.hisabbook.app.domain.docs.ExportStockRow
import com.hisabbook.app.domain.docs.ReportCsv
import com.hisabbook.app.domain.docs.ReportExportData
import com.hisabbook.app.domain.docs.ShopInfo
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.IOException
import java.time.ZoneId
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

sealed interface ReportExportLoad {
    data class Ready(val data: ReportExportData) : ReportExportLoad
    /** No shop row exists (onboarding not finished): nothing to put in the header. */
    data object NoShop : ReportExportLoad
}

/**
 * Builds the export from the SAME [ReportsRepository.report] the Reports screen shows (so the exported totals are
 * the on-screen totals) plus the record-level rows. Strictly read-only: it never writes, re-dates, reverses or
 * recalculates anything in the database.
 */
@Singleton
class ReportExportRepository @Inject constructor(
    private val reports: ReportsRepository,
    private val dao: ReportsDao,
    private val stockDao: StockDao,
    private val expenseDao: ExpenseDao,
    private val shopDao: ShopDao
) {
    suspend fun load(selection: RangeSelection, now: Long, zone: ZoneId): ReportExportLoad {
        val shop = shopDao.getShop() ?: return ReportExportLoad.NoShop
        // A write can land between the separate reads below. The data object checks that its rows reconcile with its
        // totals; if they do not (a bill was saved mid-export) it is simply loaded once more.
        var last: ReportExportData? = null
        repeat(2) {
            val range = selection.resolve(now, zone)
            val data = build(shop.name, shop.phone, Currency.fromCode(shop.currencyCode), range, zone, now)
            try {
                data.verify()
                return ReportExportLoad.Ready(data)
            } catch (e: DocumentIntegrityException) {
                last = data
            }
        }
        // Still inconsistent after a retry: hand it on; the PDF/CSV builders verify again and refuse to write it.
        return ReportExportLoad.Ready(last!!)
    }

    private suspend fun build(
        shopName: String, shopPhone: String?, currency: Currency, range: DateRange, zone: ZoneId, now: Long
    ): ReportExportData {
        val r: BusinessReport = reports.report(range)
        val tracked = stockDao.items()
        val outstanding = dao.topOutstanding(-1, 0)
        val expenseRows = expenseDao.list(range, limit = -1, offset = 0)

        val profit = r.profit
        val exportProfit = ExportProfit(
            status = when (profit.status) {
                ProfitStatus.NoSales -> ExportProfitStatus.NoSales
                ProfitStatus.Complete -> ExportProfitStatus.Complete
                ProfitStatus.IncompleteCost -> ExportProfitStatus.IncompleteCost
            },
            netRevenueMinor = profit.netRevenueMinor,
            recordedCostMinor = profit.recordedCostMinor,
            grossProfitMinor = profit.grossProfitMinor,
            lineCount = profit.lineCount,
            linesWithoutCost = profit.linesWithoutCost
        )

        val inv = r.inventory
        val stockRows = tracked.map {
            ExportStockRow(
                name = it.product.name, category = it.categoryName, levelMilli = it.levelMilli,
                unit = it.unit.symbol.ifBlank { it.unit.name }, minStockMilli = it.product.minStockMilli,
                purchasePriceMinor = it.product.purchasePriceMinor, valueMinor = it.valueMinor,
                status = when (it.status) { StockStatus.Ok -> "OK"; StockStatus.Low -> "LOW"; StockStatus.Out -> "OUT" }
            )
        }

        return ReportExportData(
            shop = ShopInfo(shopName, shopPhone, null),
            currency = currency, range = range, zone = zone, generatedAtMillis = now,
            billCount = r.sales.billCount, salesTotalMinor = r.sales.totalMinor, cashSalesMinor = r.sales.cashMinor,
            creditSalesMinor = r.sales.creditMinor, discountsMinor = r.sales.discountsMinor,
            reversedBillCount = r.reversed.count, reversedBillMinor = r.reversed.totalMinor,
            paymentCount = r.payments.count, paymentsTotalMinor = r.payments.totalMinor,
            reversedPaymentCount = r.reversedPayments.count, reversedPaymentMinor = r.reversedPayments.totalMinor,
            outstandingCustomers = r.outstanding.customersWithBalance, outstandingTotalMinor = r.outstanding.totalMinor,
            profit = exportProfit,
            expenses = ExportExpenses(
                tracked = r.expenses.tracked, activeCount = r.expenses.activeCount, totalMinor = r.expenses.totalMinor,
                voidedCount = r.expenses.voidedCount, voidedMinor = r.expenses.voidedMinor,
                categories = r.expenseCategories.map { ExportExpenseCategory(it.category, it.count, it.totalMinor) },
                rows = expenseRows.sortedWith(compareBy({ it.time }, { it.id })).map {
                    ExportExpenseRow(
                        timeMillis = it.time, category = it.category, description = it.description,
                        amountMinor = it.amountMinor,
                        voided = it.status == com.hisabbook.app.domain.ExpenseStatus.Voided, voidReason = it.voidReason
                    )
                }
            ),
            inventory = ExportInventory(
                activeProducts = inv.activeProducts, trackedProducts = inv.trackedProducts,
                untrackedProducts = inv.untrackedProducts, lowCount = inv.lowStock.size, outCount = inv.outOfStock.size,
                valuationMinor = if (inv.valuationAvailable) inv.valuationMinor else null,
                unpricedProducts = inv.unpricedProducts, rows = stockRows
            ),
            sales = dao.saleRecords(range),
            payments = dao.paymentRecords(range),
            outstanding = outstanding.map { ExportOutstandingRow(it.name, it.phone, it.balanceMinor, it.lastUdhaarTime) },
            products = r.products.map {
                ExportProductRow(
                    name = it.name, qtyMilli = it.qtyMilli, unit = it.unit.symbol.ifBlank { it.unit.name },
                    netMinor = it.netMinor, costMinor = it.costMinor, grossProfitMinor = it.grossProfitMinor,
                    lines = it.lines, costedLines = it.costedLines
                )
            }
        )
    }
}

enum class CsvFailure { NoShop, Inconsistent, OutOfSpace, Failed }

sealed interface CsvResult {
    /** [records] = bills + payments + customers + products + expenses + stock lines written (summary/warning rows not counted). */
    data class Ready(val file: File, val fileName: String, val records: Int) : CsvResult
    data class Failed(val reason: CsvFailure) : CsvResult
}

/** Writes the report CSV into the app cache (the same shareable folder as the PDFs) for saving or sharing. */
@Singleton
class ReportCsvService @Inject constructor(
    @ApplicationContext private val context: Context,
    private val repository: ReportExportRepository,
    private val documents: DocumentService
) {
    private val dir: File get() = File(context.cacheDir, DocumentService.CACHE_DIR).apply { mkdirs() }

    suspend fun create(selection: RangeSelection, zone: ZoneId = ZoneId.systemDefault()): CsvResult =
        withContext(Dispatchers.IO) {
            documents.cleanOld()
            try {
                val data = when (val l = repository.load(selection, System.currentTimeMillis(), zone)) {
                    is ReportExportLoad.Ready -> l.data
                    ReportExportLoad.NoShop -> return@withContext CsvResult.Failed(CsvFailure.NoShop)
                }
                val text = ReportCsv.build(data)
                val tmp = File(dir, UUID.randomUUID().toString() + ".part")
                try {
                    // UTF-8; the text already starts with a byte-order mark so Excel reads Urdu correctly.
                    tmp.writeText(text, Charsets.UTF_8)
                } catch (e: IOException) {
                    tmp.delete()
                    return@withContext CsvResult.Failed(if (isNoSpace(e)) CsvFailure.OutOfSpace else CsvFailure.Failed)
                }
                val name = ReportCsv.fileName(data.range, zone, "csv")
                // Cache files use a random name so two exports never collide; the user-facing name is the suggestion.
                val file = File(dir, UUID.randomUUID().toString() + ".csv")
                if (!tmp.renameTo(file)) { tmp.delete(); return@withContext CsvResult.Failed(CsvFailure.Failed) }
                CsvResult.Ready(
                    file, name,
                    records = data.sales.size + data.payments.size + data.outstanding.size + data.products.size +
                        data.expenses.rows.size + data.inventory.rows.size
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: DocumentIntegrityException) {
                CsvResult.Failed(CsvFailure.Inconsistent)
            } catch (e: Exception) {
                CsvResult.Failed(CsvFailure.Failed)
            }
        }

    private fun isNoSpace(e: IOException) =
        e.message?.contains("ENOSPC", true) == true || e.message?.contains("No space", true) == true
}
