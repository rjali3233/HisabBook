package com.hisabbook.app.data.repo

import com.hisabbook.app.data.db.DateCorrectionResult
import com.hisabbook.app.data.db.ExpenseDao
import com.hisabbook.app.data.db.UnitDao
import com.hisabbook.app.data.db.LedgerType
import com.hisabbook.app.data.db.ReportsDao
import com.hisabbook.app.data.db.ShopDao
import com.hisabbook.app.data.db.StockDao
import com.hisabbook.app.data.db.StockItem
import com.hisabbook.app.domain.CustomerReportRow
import com.hisabbook.app.domain.DashboardPeriodMath
import com.hisabbook.app.domain.DateRange
import com.hisabbook.app.domain.ExpenseCategoryTotal
import com.hisabbook.app.domain.ExpenseSummary
import com.hisabbook.app.domain.NetProfit
import com.hisabbook.app.domain.NetProfitMath
import com.hisabbook.app.domain.InventoryMath
import com.hisabbook.app.domain.InventoryReport
import com.hisabbook.app.domain.OutstandingCustomer
import com.hisabbook.app.domain.OutstandingSummary
import com.hisabbook.app.domain.PaymentsSummary
import com.hisabbook.app.domain.ProductReport
import com.hisabbook.app.domain.ProductSalesRow
import com.hisabbook.app.domain.ProfitSummary
import com.hisabbook.app.domain.ReversedSummary
import com.hisabbook.app.domain.SalesSummary
import com.hisabbook.app.domain.TransactionRow
import com.hisabbook.app.domain.TrendPoint
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.mapLatest

/** Everything the Home dashboard shows, computed from the same queries the reports use. */
data class DashboardData(
    val shopName: String?,
    val outstanding: OutstandingSummary,
    val todaySales: SalesSummary,
    val yesterdaySales: SalesSummary,
    val todayPayments: PaymentsSummary,
    val yesterdayPayments: PaymentsSummary,
    val todayProfit: ProfitSummary,
    val todayExpenses: ExpenseSummary,
    val topOutstanding: List<OutstandingCustomer>,
    val recent: List<TransactionRow>,
    val stockAlerts: List<StockItem>,
    val stockAlertCount: Int,
    val trackedProducts: Int,
    val customerCount: Int,
    val hasAnyBill: Boolean
)

/**
 * Full report for one date range. Plain data (no Android, no UI) so Stage 11 can render the same object as PDF or
 * CSV without recalculating anything.
 */
data class BusinessReport(
    val range: DateRange,
    val sales: SalesSummary,
    val reversed: ReversedSummary,
    val payments: PaymentsSummary,
    val outstanding: OutstandingSummary,
    val topOutstanding: List<OutstandingCustomer>,
    val customers: List<CustomerReportRow>,
    val products: List<ProductSalesRow>,
    val profit: ProfitSummary,
    val inventory: InventoryReport,
    val salesPoints: List<TrendPoint>,
    val paymentPoints: List<TrendPoint>,
    /** Payments of the range that a reversal cancelled: listed, never counted in [payments]. */
    val reversedPayments: ReversedSummary = ReversedSummary(0, 0),
    val expenses: ExpenseSummary = ExpenseSummary.Empty,
    val expenseCategories: List<ExpenseCategoryTotal> = emptyList()
) {
    /** Net profit only when cost data is complete AND expenses are tracked; otherwise unavailable with reasons. */
    val netProfit: NetProfit get() = NetProfitMath.of(profit, expenses)
}

@Singleton
class ReportsRepository @Inject constructor(
    private val dao: ReportsDao,
    private val stockDao: StockDao,
    private val shopDao: ShopDao,
    private val expenseDao: ExpenseDao,
    private val unitDao: UnitDao
) {
    /** Emits the local date now and again whenever midnight passes, so "today" cards roll over by themselves. */
    private fun dayChanges(zone: ZoneId): Flow<LocalDate> = flow {
        var current = LocalDate.now(zone)
        emit(current)
        while (true) {
            delay(30_000)
            val now = LocalDate.now(zone)
            if (now != current) {
                current = now
                emit(now)
            }
        }
    }

    /** Re-emits after every committed write (a saved bill, payment, stock movement, date correction...). */
    @OptIn(ExperimentalCoroutinesApi::class)
    fun observeDashboard(zone: ZoneId = ZoneId.systemDefault()): Flow<DashboardData> =
        combine(dao.changes, dayChanges(zone)) { _, _ -> Unit }
            .mapLatest { dashboard(System.currentTimeMillis(), zone) }
            .distinctUntilChanged()

    @OptIn(ExperimentalCoroutinesApi::class)
    fun observeReport(range: Flow<DateRange>): Flow<BusinessReport> =
        combine(dao.changes, range) { _, r -> r }.mapLatest { report(it) }

    suspend fun dashboard(nowMillis: Long, zone: ZoneId): DashboardData {
        val periods = DashboardPeriodMath.at(nowMillis, zone)
        val today = dao.salesSummary(periods.today)
        val tracked = stockDao.items()
        val alerts = InventoryMath.alerts(tracked)
        return DashboardData(
            shopName = shopDao.getShop()?.name,
            outstanding = dao.outstandingSummary(),
            todaySales = today,
            yesterdaySales = dao.salesSummary(periods.yesterdaySoFar),
            todayPayments = dao.paymentsSummary(periods.today),
            yesterdayPayments = dao.paymentsSummary(periods.yesterdaySoFar),
            todayProfit = dao.profit(periods.today, today.totalMinor),
            todayExpenses = expenseDao.summary(periods.today),
            topOutstanding = dao.topOutstanding(DASHBOARD_CUSTOMERS),
            recent = dao.transactions(DASHBOARD_TRANSACTIONS),
            stockAlerts = alerts.take(DASHBOARD_ALERTS),
            stockAlertCount = alerts.size,
            trackedProducts = tracked.size,
            customerCount = dao.activeCustomerCount(),
            hasAnyBill = dao.transactionCount() > 0
        )
    }

    suspend fun report(range: DateRange): BusinessReport {
        val sales = dao.salesSummary(range)
        val tracked = stockDao.items()
        return BusinessReport(
            range = range,
            sales = sales,
            reversed = dao.reversedSales(range),
            payments = dao.paymentsSummary(range),
            outstanding = dao.outstandingSummary(),
            topOutstanding = dao.topOutstanding(REPORT_TOP_CUSTOMERS),
            customers = dao.customerReport(range, REPORT_CUSTOMER_ROWS),
            products = ProductReport.normalizeForDisplay(ProductReport.merge(dao.productSales(range)), unitDao.all()),
            profit = dao.profit(range, sales.totalMinor),
            inventory = InventoryMath.build(dao.activeProductCount(), tracked),
            salesPoints = dao.salesPoints(range),
            paymentPoints = dao.paymentPoints(range),
            reversedPayments = dao.reversedPayments(range),
            expenses = expenseDao.summary(range),
            expenseCategories = expenseDao.categories(range)
        )
    }

    /**
     * Changes the business date of a bill. Only an audit row is written: the bill, its amounts, its original
     * timestamps and the customer balance stay exactly as they were.
     */
    suspend fun correctBillDate(saleId: Long, newDate: LocalDate, reason: String?): DateCorrectionResult =
        dao.correctSaleDate(saleId, newDate, reason, System.currentTimeMillis(), ZoneId.systemDefault())

    /** A credit-sale ledger row is re-dated through its bill; payments and adjustments carry their own date. */
    suspend fun correctLedgerEntryDate(
        entryId: Long, type: LedgerType, saleId: Long?, newDate: LocalDate, reason: String?
    ): DateCorrectionResult =
        if (type == LedgerType.SALE && saleId != null) correctBillDate(saleId, newDate, reason)
        else dao.correctLedgerDate(entryId, newDate, reason, System.currentTimeMillis(), ZoneId.systemDefault())

    suspend fun transactions(limit: Int, offset: Int) = dao.transactions(limit, offset)
    suspend fun transactionCount() = dao.transactionCount()
    suspend fun topOutstanding(limit: Int, offset: Int) = dao.topOutstanding(limit, offset)

    companion object {
        const val DASHBOARD_CUSTOMERS = 5
        const val DASHBOARD_TRANSACTIONS = 6
        const val DASHBOARD_ALERTS = 5
        const val REPORT_TOP_CUSTOMERS = 5
        const val REPORT_CUSTOMER_ROWS = 100
        const val PAGE_SIZE = 25
    }
}
