package com.hisabbook.app.ui.reports

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hisabbook.app.R
import com.hisabbook.app.data.repo.BusinessReport
import com.hisabbook.app.domain.Currency
import com.hisabbook.app.domain.CustomerReportRow
import com.hisabbook.app.domain.DateRange
import com.hisabbook.app.data.docs.CsvFailure
import com.hisabbook.app.data.docs.DocumentOutput
import com.hisabbook.app.domain.Money
import com.hisabbook.app.domain.NetProfit
import com.hisabbook.app.domain.ProductSalesRow
import com.hisabbook.app.domain.ProfitStatus
import com.hisabbook.app.domain.Quantity
import com.hisabbook.app.domain.RangeSelection
import com.hisabbook.app.domain.Trends
import com.hisabbook.app.domain.TrendGranularity
import com.hisabbook.app.ui.components.BarDatum
import com.hisabbook.app.ui.components.InitialsAvatar
import com.hisabbook.app.ui.components.LoadingState
import com.hisabbook.app.ui.components.MetricCard
import com.hisabbook.app.ui.components.NoteCard
import com.hisabbook.app.ui.components.PrimaryActionButton
import com.hisabbook.app.ui.components.PremiumCard
import com.hisabbook.app.ui.components.RankedBar
import com.hisabbook.app.ui.components.RankedBars
import com.hisabbook.app.ui.components.ReportPresets
import com.hisabbook.app.ui.components.SectionHeader
import com.hisabbook.app.ui.components.SegmentedControl
import com.hisabbook.app.ui.components.SecondaryActionButton
import com.hisabbook.app.ui.components.SplitBar
import com.hisabbook.app.ui.components.lastUdhaarValue
import com.hisabbook.app.ui.components.TrendBarChart
import com.hisabbook.app.ui.components.DateRangeFilter
import com.hisabbook.app.ui.components.dateOrUnavailable
import com.hisabbook.app.ui.components.unitDisplayName
import com.hisabbook.app.ui.home.InlineEmpty
import com.hisabbook.app.ui.i18n.formatChartDate
import com.hisabbook.app.ui.i18n.formatDate
import com.hisabbook.app.ui.i18n.isolateLtr
import com.hisabbook.app.ui.theme.HisabText
<<<<<<< HEAD
import com.hisabbook.app.ui.components.HisabDialog
import com.hisabbook.app.ui.components.DialogBody
import com.hisabbook.app.ui.theme.HisabTheme
import java.util.Locale
import com.hisabbook.app.ui.icons.HisabIcons
import androidx.compose.ui.draw.clip
import com.hisabbook.app.ui.components.CardTitle
import com.hisabbook.app.ui.components.ScreenHeader
import com.hisabbook.app.ui.components.StatTile

data class ReportsActions(
    val onOpenCustomer: (Long) -> Unit,
    val onOpenStatement: (Long) -> Unit,
    val onOpenStock: (Long) -> Unit,
    val onOpenExpenses: () -> Unit,
    /** Opens the PDF preview (save / share / print) for the period currently selected. */
    val onExportPdf: (RangeSelection) -> Unit
)

@Composable
fun ReportsScreen(actions: ReportsActions, viewModel: ReportsViewModel = hiltViewModel()) {
    val ui by viewModel.ui.collectAsStateWithLifecycle()
    val selection by viewModel.selection.collectAsStateWithLifecycle()
    val range by viewModel.range.collectAsStateWithLifecycle()
    val choice by viewModel.granularity.collectAsStateWithLifecycle()
    val currency by viewModel.currency.collectAsStateWithLifecycle()
    val csv by viewModel.csv.collectAsStateWithLifecycle()
    val locale = LocalConfiguration.current.locales[0]
    val c = HisabTheme.colors
    val context = LocalContext.current

    // Storage Access Framework: the system file picker lets the user choose the folder; no storage permission needed.
    val csvSaveLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        viewModel.saveCsvTo(context, uri)
    }
    val msgs = mapOf(
        ExportMessage.SaveCancelled to stringResource(R.string.doc_save_cancelled),
        ExportMessage.Saved to stringResource(R.string.rep_csv_saved),
        ExportMessage.SaveNoSpace to stringResource(R.string.doc_save_no_space),
        ExportMessage.SaveFailed to stringResource(R.string.doc_save_failed),
        ExportMessage.NoShareApp to stringResource(R.string.doc_share_no_app)
    )
    LaunchedEffect(Unit) {
        viewModel.messages.collect { Toast.makeText(context, msgs.getValue(it), Toast.LENGTH_LONG).show() }
    }

    LazyColumn(
        Modifier.fillMaxSize().background(c.background),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // ---- 4.1 header + 4.2 filters -----------------------------------------------------------------------
        item {
            ScreenHeader(
                title = stringResource(R.string.reports_title),
                subtitle = rangeText(range, viewModel.zone, locale).ifEmpty { null },
                subtitleIcon = HisabIcons.Calendar
            )
        }
        item {
            DateRangeFilter(
                selection = selection, onSelect = viewModel::select,
                presets = ReportPresets, onClear = viewModel::clearFilter
            )
        }

        val report = ui.report
        if (!ui.loaded || report == null) {
            item { Box(Modifier.fillMaxWidth().height(200.dp)) { LoadingState() } }
        } else {
            reportSections(report, currency, locale, viewModel, choice, actions)
        }

        // ---- Export: same period and filters as the figures above ---------------------------------------------
        item {
            ExportSection(
                periodText = rangeText(range, viewModel.zone, locale),
                enabled = ui.loaded && ui.report != null && csv !is CsvExportState.Generating,
                generating = csv is CsvExportState.Generating,
                onPdf = { actions.onExportPdf(selection) },
                onCsv = viewModel::exportCsv
            )
        }
    }

    CsvExportDialog(
        state = csv,
        onSave = { name -> csvSaveLauncher.launch(name) },
        onShare = { ready ->
            val ok = DocumentOutput.share(
                context, listOf(ready.file), "text/csv", ready.fileName, context.getString(R.string.doc_share_title)
            )
            if (!ok) viewModel.noShareApp()
        },
        onClose = viewModel::dismissCsv
    )
}

private fun rangeText(range: DateRange, zone: java.time.ZoneId, locale: Locale): String {
    val from = range.fromMillis ?: return ""
    val to = (range.toExclusiveMillis ?: return "") - 1 // inclusive last day
    val a = formatDate(from, locale)
    val b = formatDate(to, locale)
    return if (a == b) a else "$a – $b"
}

private fun androidx.compose.foundation.lazy.LazyListScope.reportSections(
    r: BusinessReport,
    currency: Currency,
    locale: Locale,
    vm: ReportsViewModel,
    choice: TrendGranularity?,
    a: ReportsActions
) {
    fun money(v: Long) = Money.format(v, currency)

    // ---- 4.3 sales summary ----------------------------------------------------------------------------------
    item { SectionHeader(stringResource(R.string.rep_sales_summary)) }
    item { SalesSummaryCard(r, currency) }

    // ---- 5. charts ------------------------------------------------------------------------------------------
    item { SectionHeader(stringResource(R.string.rep_charts)) }
    item { SalesTrendCard(r, currency, locale, vm, choice) }
    item { PaymentsTrendCard(r, currency, locale, vm, choice) }
    item { ExpenseBreakdownCard(r, currency) }
    item { TopProductsCard(r, currency) }

    // ---- 4.4 payment recovery -------------------------------------------------------------------------------
    item { SectionHeader(stringResource(R.string.rep_payments_summary)) }
    item {
        val c = HisabTheme.colors
        PremiumCard {
            Text(stringResource(R.string.rep_payments_total), style = HisabText.supporting, color = c.textSecondary)
            Text(money(r.payments.totalMinor).isolateLtr(), style = HisabText.dashboardBalance, color = c.success, maxLines = 1)
            Text(
                stringResource(R.string.count_payments, r.payments.count),
                style = HisabText.supporting, color = c.textSecondary, modifier = Modifier.padding(top = 2.dp)
            )
            if (r.payments.count == 0) {
                Text(stringResource(R.string.rep_no_payments_in_period), style = HisabText.metadata, color = c.textSecondary, modifier = Modifier.padding(top = 6.dp))
            }
            if (r.reversedPayments.count > 0) {
                Text(
                    stringResource(R.string.rep_payments_reversed_excluded, r.reversedPayments.count, money(r.reversedPayments.totalMinor)),
                    style = HisabText.metadata, color = c.danger, modifier = Modifier.padding(top = 6.dp)
                )
            }
            NoteCard(stringResource(R.string.rep_payment_method_note), Modifier.padding(top = 12.dp))
            Text(
                stringResource(R.string.rep_payments_not_sales), style = HisabText.metadata, color = c.textSecondary,
                modifier = Modifier.padding(top = 8.dp)
            )
        }
    }

    // ---- 4.5 outstanding ------------------------------------------------------------------------------------
    item { SectionHeader(stringResource(R.string.rep_outstanding)) }
    item { OutstandingReportCard(r, currency, locale, a) }

    // ---- 4.6 expenses ---------------------------------------------------------------------------------------
    item { SectionHeader(stringResource(R.string.rep_expenses)) }
    item { ExpenseCard(r, currency, a) }

    // ---- 4.7 products ---------------------------------------------------------------------------------------
    item { SectionHeader(stringResource(R.string.rep_products)) }
    productSection(r, currency)

    // ---- 4.8 customers --------------------------------------------------------------------------------------
    item { SectionHeader(stringResource(R.string.rep_customers)) }
    customerSection(r, currency, locale, a)

    // ---- 4.9 inventory --------------------------------------------------------------------------------------
    item { SectionHeader(stringResource(R.string.rep_inventory)) }
    item { InventoryCard(r, currency, a) }

    // ---- 4.10 profit ----------------------------------------------------------------------------------------
    item { SectionHeader(stringResource(R.string.rep_profit)) }
    item { ProfitCard(r, currency) }

}

@Composable
private fun StatRow(label: String, value: String, valueColor: androidx.compose.ui.graphics.Color = HisabTheme.colors.textPrimary) {
    val c = HisabTheme.colors
    Row(Modifier.fillMaxWidth().heightIn(min = 36.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = HisabText.body, color = c.textSecondary, modifier = Modifier.weight(1f))
        Text(value.isolateLtr(), style = HisabText.money.copy(fontWeight = FontWeight.SemiBold), color = valueColor, maxLines = 1)
    }
}

@Composable
private fun SalesSummaryCard(r: BusinessReport, currency: Currency) {
    val c = HisabTheme.colors
    val s = r.sales
    val shape = androidx.compose.foundation.shape.RoundedCornerShape(com.hisabbook.app.ui.theme.HisabRadius.balanceCard)
    val brush = androidx.compose.ui.graphics.Brush.linearGradient(
        listOf(c.accent.copy(alpha = if (c.isDark) 0.30f else 0.16f), c.surface, c.elevated.copy(alpha = 0.6f))
    )
    Column(Modifier.fillMaxWidth().clip(shape).background(brush).padding(20.dp)) {
        Text(stringResource(R.string.rep_total_sales), style = HisabText.supporting, color = c.textSecondary)
        Text(
            Money.format(s.totalMinor, currency).isolateLtr(),
            style = HisabText.dashboardBalance, color = c.textPrimary, maxLines = 1,
            modifier = Modifier.padding(top = 4.dp)
        )
        if (s.totalMinor > 0L) {
            SplitBar(
                stringResource(R.string.card_cash_sales), s.cashMinor, Money.format(s.cashMinor, currency), c.success,
                stringResource(R.string.card_credit_sales), s.creditMinor, Money.format(s.creditMinor, currency), c.accent,
                description = stringResource(R.string.chart_cash_credit_desc, Money.format(s.cashMinor, currency), Money.format(s.creditMinor, currency)),
                modifier = Modifier.padding(top = 16.dp)
            )
        }
        Row(Modifier.fillMaxWidth().padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatTile(stringResource(R.string.rep_bill_count), s.billCount.toString(), Modifier.weight(1f))
            StatTile(stringResource(R.string.rep_average_bill), Money.format(s.averageBillMinor, currency), Modifier.weight(1f))
            StatTile(stringResource(R.string.rep_total_discounts), Money.format(s.discountsMinor, currency), Modifier.weight(1f))
        }
        if (r.reversed.count > 0) {
            Text(
                stringResource(R.string.rep_reversed_excluded, r.reversed.count, Money.format(r.reversed.totalMinor, currency)),
                style = HisabText.metadata, color = c.danger, modifier = Modifier.padding(top = 10.dp)
            )
        }
    }
}

// ---- charts ----------------------------------------------------------------------------------------------------

@Composable
private fun granularityFor(r: BusinessReport, vm: ReportsViewModel, choice: TrendGranularity?): Pair<List<TrendGranularity>, TrendGranularity> {
    val allowed = Trends.allowed(r.range, vm.zone)
    val g = choice?.takeIf { it in allowed } ?: Trends.default(r.range, vm.zone).takeIf { it in allowed } ?: allowed.first()
    return allowed to g
}

@Composable
private fun trendBars(
    points: List<com.hisabbook.app.domain.TrendPoint>,
    r: BusinessReport,
    g: TrendGranularity,
    vm: ReportsViewModel,
    locale: Locale,
    pick: (com.hisabbook.app.domain.TrendBucket) -> Long
): List<BarDatum> = remember(points, r.range, g) {
    Trends.build(points, r.range, g, vm.zone).map {
        BarDatum(formatChartDate(it.start, g == TrendGranularity.Month, locale), pick(it))
    }
}

@Composable
private fun granularityLabel(g: TrendGranularity) = stringResource(
    when (g) {
        TrendGranularity.Day -> R.string.trend_daily
        TrendGranularity.Week -> R.string.trend_weekly
        TrendGranularity.Month -> R.string.trend_monthly
    }
)

@Composable
private fun SalesTrendCard(r: BusinessReport, currency: Currency, locale: Locale, vm: ReportsViewModel, choice: TrendGranularity?) {
    val c = HisabTheme.colors
    val (allowed, g) = granularityFor(r, vm, choice)
    PremiumCard {
        CardTitle(stringResource(R.string.chart_sales_trend), HisabIcons.Analytics, c.highlight)
        if (allowed.size > 1) {
            SegmentedControl(
                options = allowed.map { granularityLabel(it) }, selectedIndex = allowed.indexOf(g),
                onSelect = { vm.granularity.value = allowed[it] }, modifier = Modifier.padding(top = 12.dp)
            )
        }
        Spacer(Modifier.height(12.dp))
        if (r.sales.billCount == 0) {
            ChartEmpty()
        } else {
            val bars = trendBars(r.salesPoints, r, g, vm, locale) { it.a }
            val max = bars.maxOf { it.value }
            TrendBarChart(
                data = bars, barColor = c.accent, maxLabel = Money.format(max, currency),
                description = stringResource(R.string.chart_sales_trend_desc, granularityLabel(g), Money.format(max, currency), Money.format(r.sales.totalMinor, currency))
            )
        }
    }
}

@Composable
private fun CashCreditCard(r: BusinessReport, currency: Currency) {
    val c = HisabTheme.colors
    PremiumCard {
        Text(stringResource(R.string.chart_cash_vs_credit), style = HisabText.body.copy(fontWeight = FontWeight.SemiBold), color = c.textPrimary)
        Spacer(Modifier.height(12.dp))
        if (r.sales.totalMinor == 0L) ChartEmpty() else SplitBar(
            stringResource(R.string.card_cash_sales), r.sales.cashMinor, Money.format(r.sales.cashMinor, currency), c.success,
            stringResource(R.string.card_credit_sales), r.sales.creditMinor, Money.format(r.sales.creditMinor, currency), c.accent,
            description = stringResource(R.string.chart_cash_credit_desc, Money.format(r.sales.cashMinor, currency), Money.format(r.sales.creditMinor, currency))
        )
    }
}

@Composable
private fun PaymentsTrendCard(r: BusinessReport, currency: Currency, locale: Locale, vm: ReportsViewModel, choice: TrendGranularity?) {
    val c = HisabTheme.colors
    val (_, g) = granularityFor(r, vm, choice)
    PremiumCard {
        CardTitle(stringResource(R.string.chart_payments_trend), HisabIcons.Payment, c.success)
        Spacer(Modifier.height(12.dp))
        if (r.payments.count == 0) {
            ChartEmpty()
        } else {
            val bars = trendBars(r.paymentPoints, r, g, vm, locale) { it.a }
            val max = bars.maxOf { it.value }
            TrendBarChart(
                data = bars, barColor = c.success, maxLabel = Money.format(max, currency),
                description = stringResource(R.string.chart_payments_trend_desc, granularityLabel(g), Money.format(max, currency), Money.format(r.payments.totalMinor, currency))
            )
        }
    }
}

@Composable
private fun ExpenseBreakdownCard(r: BusinessReport, currency: Currency) {
    val c = HisabTheme.colors
    PremiumCard {
        CardTitle(stringResource(R.string.chart_expense_breakdown), HisabIcons.Expense, c.textSecondary)
        when {
            !r.expenses.tracked ->
                Text(stringResource(R.string.expenses_not_recorded_short), style = HisabText.supporting, color = c.textSecondary, modifier = Modifier.padding(top = 8.dp))
            r.expenseCategories.isEmpty() ->
                Text(stringResource(R.string.expenses_none_in_period), style = HisabText.supporting, color = c.textSecondary, modifier = Modifier.padding(top = 8.dp))
            else -> {
                Spacer(Modifier.height(8.dp))
                r.expenseCategories.take(6).forEach { cat ->
                    StatRow(cat.category, Money.format(cat.totalMinor, currency))
                }
            }
        }
    }
}


@Composable
private fun TopProductsCard(r: BusinessReport, currency: Currency) {
    val c = HisabTheme.colors
    PremiumCard {
        CardTitle(stringResource(R.string.chart_top_products), HisabIcons.Product, c.accent)
        Spacer(Modifier.height(12.dp))
        val top = r.products.take(5)
        if (top.isEmpty()) ChartEmpty() else RankedBars(
            items = top.map { RankedBar(it.name, it.netMinor, Money.format(it.netMinor, currency), quantityText(it)) },
            barColor = c.accent,
            description = stringResource(R.string.chart_top_products_desc, top.size, top.first().name)
        )
    }
}

@Composable
private fun ChartEmpty() {
    Text(stringResource(R.string.chart_empty), style = HisabText.supporting, color = HisabTheme.colors.textSecondary)
}

@Composable
private fun quantityText(p: ProductSalesRow): String =
    Quantity.formatMilli(p.qtyMilli) + " " + unitDisplayName(p.unit)

// ---- outstanding ----------------------------------------------------------------------------------------------

@Composable
private fun OutstandingReportCard(r: BusinessReport, currency: Currency, locale: Locale, a: ReportsActions) {
    val c = HisabTheme.colors
    val o = r.outstanding
    PremiumCard {
        Text(stringResource(R.string.rep_total_outstanding), style = HisabText.supporting, color = c.textSecondary)
        Text(Money.format(o.totalMinor, currency).isolateLtr(), style = HisabText.dashboardBalance, color = c.accent, maxLines = 1)
        Spacer(Modifier.height(8.dp))
        StatRow(stringResource(R.string.rep_customers_with_balance), o.customersWithBalance.toString())
        StatRow(stringResource(R.string.rep_customers_zero), o.zeroBalanceCustomers.toString())
        Text(stringResource(R.string.rep_outstanding_now_note), style = HisabText.metadata, color = c.textSecondary, modifier = Modifier.padding(top = 4.dp))
    }
    if (r.topOutstanding.isEmpty()) return
    Spacer(Modifier.height(10.dp))
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        r.topOutstanding.forEach { cust ->
            PremiumCard(onClick = { a.onOpenCustomer(cust.customerId) }) {
                Row(Modifier.fillMaxWidth().heightIn(min = 52.dp), verticalAlignment = Alignment.CenterVertically) {
                    InitialsAvatar(cust.name, size = 40.dp)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(cust.name, style = HisabText.body.copy(fontWeight = FontWeight.SemiBold), color = c.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            if (cust.lastUdhaarTime == null) stringResource(if (cust.balanceMinor > 0L) R.string.last_udhaar_from_balance else R.string.no_udhaar_yet)
                            else stringResource(R.string.last_udhaar_on, dateOrUnavailable(cust.lastUdhaarTime, locale)),
                            style = HisabText.metadata, color = c.textSecondary
                        )
                    }
                    Text(Money.format(cust.balanceMinor, currency).isolateLtr(), style = HisabText.money.copy(fontWeight = FontWeight.Bold), color = c.accent, maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun ExpenseCard(r: BusinessReport, currency: Currency, a: ReportsActions) {
    val c = HisabTheme.colors
    val ex = r.expenses
    if (!ex.tracked) {
        // No expense record exists at all: say so instead of showing a made-up zero.
        MetricCard(
            stringResource(R.string.rep_total_expenses), stringResource(R.string.not_tracked_yet),
            HisabIcons.Info, c.textSecondary, Modifier.fillMaxWidth(),
            detail = stringResource(R.string.expenses_not_recorded_long), valueIsText = true
        )
    } else {
        PremiumCard {
            Text(stringResource(R.string.rep_total_expenses), style = HisabText.supporting, color = c.textSecondary)
            Text(Money.format(ex.totalMinor, currency).isolateLtr(), style = HisabText.dashboardBalance, color = c.textPrimary, maxLines = 1)
            Text(stringResource(R.string.expense_count_line, ex.activeCount), style = HisabText.supporting, color = c.textSecondary)
            if (ex.voidedCount > 0) {
                Text(
                    stringResource(R.string.expense_voided_note, ex.voidedCount, Money.format(ex.voidedMinor, currency)),
                    style = HisabText.metadata, color = c.danger, modifier = Modifier.padding(top = 6.dp)
                )
            }
        }
    }
    SecondaryActionButton(stringResource(R.string.expenses_manage), a.onOpenExpenses, Modifier.fillMaxWidth().padding(top = 10.dp))
}

// ---- products -------------------------------------------------------------------------------------------------

private const val COLLAPSED_ROWS = 10

private fun androidx.compose.foundation.lazy.LazyListScope.productSection(r: BusinessReport, currency: Currency) {
    if (r.products.isEmpty()) {
        item {
            InlineEmpty(stringResource(R.string.rep_no_sales_title), stringResource(R.string.rep_no_sales_body), null, null)
        }
        return
    }
    item { ExpandableList(r.products.size) { shown -> r.products.take(shown).forEach { ProductRow(it, currency) } } }
}

@Composable
private fun ProductRow(p: ProductSalesRow, currency: Currency) {
    val c = HisabTheme.colors
    PremiumCard(Modifier.padding(bottom = 10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(p.name, style = HisabText.body.copy(fontWeight = FontWeight.SemiBold), color = c.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            Text(Money.format(p.netMinor, currency).isolateLtr(), style = HisabText.money.copy(fontWeight = FontWeight.Bold), color = c.textPrimary)
        }
        StatRow(stringResource(R.string.rep_qty_sold), quantityText(p))
        StatRow(
            stringResource(R.string.rep_avg_rate),
            p.averageRateMinor?.let { Money.format(it, currency) + " / " + unitDisplayName(p.unit) } ?: "—"
        )
        StatRow(
            stringResource(R.string.rep_purchase_cost),
            p.costMinor?.let { Money.format(it, currency) } ?: stringResource(R.string.cost_unavailable)
        )
        StatRow(
            stringResource(R.string.rep_est_gross_profit),
            p.grossProfitMinor?.let { Money.format(it, currency) } ?: stringResource(R.string.profit_unavailable),
            if ((p.grossProfitMinor ?: 0L) < 0L) c.danger else c.success
        )
    }
}

// ---- customers ------------------------------------------------------------------------------------------------

private fun androidx.compose.foundation.lazy.LazyListScope.customerSection(
    r: BusinessReport, currency: Currency, locale: Locale, a: ReportsActions
) {
    if (r.customers.isEmpty()) {
        item { InlineEmpty(stringResource(R.string.rep_no_customer_activity), stringResource(R.string.rep_no_customer_activity_body), null, null) }
        return
    }
    item { ExpandableList(r.customers.size) { shown -> r.customers.take(shown).forEach { CustomerReportCard(it, currency, locale, a) } } }
}

@Composable
private fun CustomerReportCard(row: CustomerReportRow, currency: Currency, locale: Locale, a: ReportsActions) {
    val c = HisabTheme.colors
    PremiumCard(Modifier.padding(bottom = 10.dp), onClick = { a.onOpenCustomer(row.customerId) }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            InitialsAvatar(row.name, size = 40.dp)
            Spacer(Modifier.width(12.dp))
            Text(row.name, style = HisabText.body.copy(fontWeight = FontWeight.SemiBold), color = c.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        }
        Spacer(Modifier.height(6.dp))
        StatRow(stringResource(R.string.rep_credit_sales), Money.format(row.creditSalesMinor, currency), c.accent)
        StatRow(stringResource(R.string.rep_payments), Money.format(row.paymentsMinor, currency), c.success)
        StatRow(stringResource(R.string.rep_current_outstanding), Money.format(row.outstandingMinor, currency))
        StatRow(stringResource(R.string.transaction_count), row.transactionCount.toString())
        StatRow(
            stringResource(R.string.last_udhaar),
            // This row exists only because of credit sales or payments in the period, so the customer has history.
            lastUdhaarValue(row.lastUdhaarTime, row.outstandingMinor, true, locale)
        )
        StatRow(
            stringResource(R.string.last_payment),
            if (row.lastPaymentTime == null) stringResource(R.string.no_payment_yet) else dateOrUnavailable(row.lastPaymentTime, locale)
        )
        TextButton(onClick = { a.onOpenStatement(row.customerId) }, modifier = Modifier.heightIn(min = 48.dp)) {
            Text(stringResource(R.string.rep_open_ledger), color = c.accent)
        }
    }
}

@Composable
private fun ExpandableList(total: Int, content: @Composable (shown: Int) -> Unit) {
    val c = HisabTheme.colors
    var expanded by remember { mutableStateOf(false) }
    Column {
        content(if (expanded) total else minOf(total, COLLAPSED_ROWS))
        if (total > COLLAPSED_ROWS) {
            TextButton(onClick = { expanded = !expanded }, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(
                    if (expanded) stringResource(R.string.show_less) else stringResource(R.string.show_all, total),
                    color = c.accent
                )
            }
        }
    }
}

// ---- inventory & profit ---------------------------------------------------------------------------------------

@Composable
private fun InventoryCard(r: BusinessReport, currency: Currency, a: ReportsActions) {
    val c = HisabTheme.colors
    val inv = r.inventory
    PremiumCard {
        StatRow(stringResource(R.string.rep_total_products), inv.activeProducts.toString())
        StatRow(stringResource(R.string.rep_tracked_products), inv.trackedProducts.toString())
        StatRow(stringResource(R.string.rep_untracked_products), inv.untrackedProducts.toString())
        if (inv.trackedProducts == 0) {
            // Untracked products are NOT zero-stock products: nothing below can be low, out or valued.
            NoteCard(
                stringResource(if (inv.activeProducts == 0) R.string.rep_inventory_no_products else R.string.rep_inventory_none_tracked),
                Modifier.padding(top = 8.dp)
            )
        } else {
            StatRow(stringResource(R.string.rep_low_stock), inv.lowStock.size.toString(), if (inv.lowStock.isNotEmpty()) c.warning else c.textPrimary)
            StatRow(stringResource(R.string.rep_out_of_stock), inv.outOfStock.size.toString(), if (inv.outOfStock.isNotEmpty()) c.danger else c.textPrimary)
            if (inv.valuationAvailable) {
                StatRow(stringResource(R.string.rep_stock_value), Money.format(inv.valuationMinor, currency))
            } else {
                StatRow(stringResource(R.string.rep_stock_value), stringResource(R.string.not_available))
                NoteCard(stringResource(R.string.rep_stock_value_no_cost), Modifier.padding(top = 8.dp))
            }
            if (inv.valuationAvailable && inv.unpricedProducts > 0) {
                Text(stringResource(R.string.rep_unpriced_note, inv.unpricedProducts), style = HisabText.metadata, color = c.warning, modifier = Modifier.padding(top = 4.dp))
            }
        }
        if (inv.stockTotals.isNotEmpty()) {
            Text(stringResource(R.string.rep_stock_by_unit), style = HisabText.supporting, color = c.textSecondary, modifier = Modifier.padding(top = 10.dp))
            inv.stockTotals.forEach { t ->
                StatRow(unitDisplayName(t.unit), Quantity.formatMilli(t.qtyMilli))
            }
        }
        val alerts = inv.outOfStock + inv.lowStock
        if (alerts.isNotEmpty()) {
            Text(stringResource(R.string.home_low_stock_title), style = HisabText.supporting, color = c.textSecondary, modifier = Modifier.padding(top = 10.dp))
            alerts.take(8).forEach { item ->
                TextButton(onClick = { a.onOpenStock(item.product.id) }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                    Text(item.product.name, color = c.textPrimary, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text((Quantity.formatMilli(item.levelMilli) + " " + unitDisplayName(item.unit)).isolateLtr(), color = c.textSecondary)
                }
            }
        }
    }
}

@Composable
private fun ProfitCard(r: BusinessReport, currency: Currency) {
    val c = HisabTheme.colors
    val p = r.profit
    PremiumCard {
        StatRow(stringResource(R.string.rep_net_revenue), Money.format(p.netRevenueMinor, currency))
        when (p.status) {
            ProfitStatus.Complete, ProfitStatus.NoSales -> {
                StatRow(stringResource(R.string.rep_cogs), Money.format(p.recordedCostMinor, currency))
                val gp = p.grossProfitMinor ?: 0L
                Text(stringResource(R.string.card_gross_profit), style = HisabText.supporting, color = c.textSecondary, modifier = Modifier.padding(top = 8.dp))
                Text(Money.format(gp, currency).isolateLtr(), style = HisabText.dashboardBalance, color = if (gp < 0) c.danger else c.success, maxLines = 1)
            }
            ProfitStatus.IncompleteCost -> {
                StatRow(stringResource(R.string.rep_cogs_recorded), Money.format(p.recordedCostMinor, currency))
                Text(stringResource(R.string.incomplete_cost_data), style = HisabText.sectionHeading, color = c.warning, modifier = Modifier.padding(top = 8.dp))
                NoteCard(stringResource(R.string.rep_profit_incomplete_note, p.linesWithoutCost, p.lineCount), Modifier.padding(top = 8.dp))
            }
        }
        Text(stringResource(R.string.rep_profit_definition), style = HisabText.metadata, color = c.textSecondary, modifier = Modifier.padding(top = 10.dp))
        // Net profit = gross profit - expenses, shown only when cost data is complete AND expenses are tracked.
        when (val net = r.netProfit) {
            is NetProfit.Available -> {
                StatRow(stringResource(R.string.rep_expenses_deducted), Money.format(net.expensesMinor, currency))
                Text(stringResource(R.string.rep_net_profit), style = HisabText.supporting, color = c.textSecondary, modifier = Modifier.padding(top = 8.dp))
                Text(Money.format(net.netMinor, currency).isolateLtr(), style = HisabText.dashboardBalance, color = if (net.netMinor < 0) c.danger else c.success, maxLines = 1)
                Text(stringResource(R.string.rep_net_profit_based_on), style = HisabText.metadata, color = c.textSecondary, modifier = Modifier.padding(top = 4.dp))
            }
            is NetProfit.Unavailable -> {
                Text(stringResource(R.string.rep_net_profit), style = HisabText.supporting, color = c.textSecondary, modifier = Modifier.padding(top = 8.dp))
                Text(stringResource(R.string.not_available), style = HisabText.sectionHeading, color = c.warning)
                if (net.costIncomplete) Text(stringResource(R.string.rep_net_profit_needs_cost), style = HisabText.metadata, color = c.textSecondary, modifier = Modifier.padding(top = 4.dp))
                if (net.expensesNotTracked) Text(stringResource(R.string.rep_net_profit_needs_expenses), style = HisabText.metadata, color = c.textSecondary, modifier = Modifier.padding(top = 4.dp))
            }
        }
    }
}


// ---- Export ----------------------------------------------------------------------------------------------------

@Composable
private fun ExportSection(
    periodText: String,
    enabled: Boolean,
    generating: Boolean,
    onPdf: () -> Unit,
    onCsv: () -> Unit
) {
    val c = HisabTheme.colors
    PremiumCard {
        Text(stringResource(R.string.rep_export_title), style = HisabText.sectionHeading, color = c.textPrimary)
        if (periodText.isNotEmpty()) {
            Text(
                stringResource(R.string.rep_export_scope, periodText.isolateLtr()),
                style = HisabText.supporting, color = c.highlight, modifier = Modifier.padding(top = 2.dp)
            )
        }
        Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PrimaryActionButton(stringResource(R.string.rep_export_pdf), onPdf, Modifier.weight(1f), enabled = enabled, icon = HisabIcons.Pdf)
            SecondaryActionButton(
                stringResource(if (generating) R.string.rep_csv_generating else R.string.rep_export_csv),
                onCsv, Modifier.weight(1f), enabled = enabled, icon = HisabIcons.Csv
            )
        }
        Text(
            stringResource(R.string.rep_export_hint), style = HisabText.metadata, color = c.textSecondary,
            modifier = Modifier.padding(top = 8.dp)
        )
    }
}

/** Shown when the CSV is ready (Save / Share) or could not be made. Nothing is claimed as "shared": only the system knows. */
@Composable
private fun CsvExportDialog(
    state: CsvExportState,
    onSave: (fileName: String) -> Unit,
    onShare: (CsvExportState.Ready) -> Unit,
    onClose: () -> Unit
) {
    when (state) {
        is CsvExportState.Ready -> HisabDialog(
            title = stringResource(R.string.rep_csv_ready_title),
            onDismissRequest = onClose,
            confirmText = stringResource(R.string.rep_csv_save),
            onConfirm = { onSave(state.fileName) },
            neutralText = stringResource(R.string.rep_csv_share),
            onNeutral = { onShare(state) },
            dismissText = stringResource(R.string.rep_csv_close),
            onDismiss = onClose,
            icon = HisabIcons.Csv
        ) {
            DialogBody(stringResource(R.string.rep_csv_ready_body, state.fileName, state.records))
        }
        is CsvExportState.Failed -> HisabDialog(
            title = stringResource(R.string.rep_csv_err_title),
            onDismissRequest = onClose,
            confirmText = stringResource(R.string.rep_csv_close),
            onConfirm = onClose,
            icon = HisabIcons.Error,
            iconTint = HisabTheme.colors.danger
        ) {
            DialogBody(
                stringResource(
                    when (state.reason) {
                        CsvFailure.NoShop -> R.string.rep_csv_err_noshop
                        CsvFailure.Inconsistent -> R.string.rep_csv_err_inconsistent
                        CsvFailure.OutOfSpace -> R.string.rep_csv_err_space
                        CsvFailure.Failed -> R.string.rep_csv_err_failed
                    }
                )
            )
        }
=======
<<<<<<< HEAD
import com.hisabbook.app.ui.components.HisabDialog
import com.hisabbook.app.ui.components.DialogBody
import com.hisabbook.app.ui.theme.HisabTheme
import java.util.Locale
import com.hisabbook.app.ui.icons.HisabIcons
import androidx.compose.ui.draw.clip
import com.hisabbook.app.ui.components.CardTitle
import com.hisabbook.app.ui.components.ScreenHeader
import com.hisabbook.app.ui.components.StatTile

data class ReportsActions(
    val onOpenCustomer: (Long) -> Unit,
    val onOpenStatement: (Long) -> Unit,
    val onOpenStock: (Long) -> Unit,
    val onOpenExpenses: () -> Unit,
    /** Opens the PDF preview (save / share / print) for the period currently selected. */
    val onExportPdf: (RangeSelection) -> Unit
)

@Composable
fun ReportsScreen(actions: ReportsActions, viewModel: ReportsViewModel = hiltViewModel()) {
    val ui by viewModel.ui.collectAsStateWithLifecycle()
    val selection by viewModel.selection.collectAsStateWithLifecycle()
    val range by viewModel.range.collectAsStateWithLifecycle()
    val choice by viewModel.granularity.collectAsStateWithLifecycle()
    val currency by viewModel.currency.collectAsStateWithLifecycle()
    val csv by viewModel.csv.collectAsStateWithLifecycle()
    val locale = LocalConfiguration.current.locales[0]
    val c = HisabTheme.colors
    val context = LocalContext.current

    // Storage Access Framework: the system file picker lets the user choose the folder; no storage permission needed.
    val csvSaveLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        viewModel.saveCsvTo(context, uri)
    }
    val msgs = mapOf(
        ExportMessage.SaveCancelled to stringResource(R.string.doc_save_cancelled),
        ExportMessage.Saved to stringResource(R.string.rep_csv_saved),
        ExportMessage.SaveNoSpace to stringResource(R.string.doc_save_no_space),
        ExportMessage.SaveFailed to stringResource(R.string.doc_save_failed),
        ExportMessage.NoShareApp to stringResource(R.string.doc_share_no_app)
    )
    LaunchedEffect(Unit) {
        viewModel.messages.collect { Toast.makeText(context, msgs.getValue(it), Toast.LENGTH_LONG).show() }
    }

    LazyColumn(
        Modifier.fillMaxSize().background(c.background),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // ---- 4.1 header + 4.2 filters -----------------------------------------------------------------------
        item {
            ScreenHeader(
                title = stringResource(R.string.reports_title),
                subtitle = rangeText(range, viewModel.zone, locale).ifEmpty { null },
                subtitleIcon = HisabIcons.Calendar
            )
        }
        item {
            DateRangeFilter(
                selection = selection, onSelect = viewModel::select,
                presets = ReportPresets, onClear = viewModel::clearFilter
            )
        }

        val report = ui.report
        if (!ui.loaded || report == null) {
            item { Box(Modifier.fillMaxWidth().height(200.dp)) { LoadingState() } }
        } else {
            reportSections(report, currency, locale, viewModel, choice, actions)
        }

        // ---- Export: same period and filters as the figures above ---------------------------------------------
        item {
            ExportSection(
                periodText = rangeText(range, viewModel.zone, locale),
                enabled = ui.loaded && ui.report != null && csv !is CsvExportState.Generating,
                generating = csv is CsvExportState.Generating,
                onPdf = { actions.onExportPdf(selection) },
                onCsv = viewModel::exportCsv
            )
        }
    }

    CsvExportDialog(
        state = csv,
        onSave = { name -> csvSaveLauncher.launch(name) },
        onShare = { ready ->
            val ok = DocumentOutput.share(
                context, listOf(ready.file), "text/csv", ready.fileName, context.getString(R.string.doc_share_title)
            )
            if (!ok) viewModel.noShareApp()
        },
        onClose = viewModel::dismissCsv
    )
}

private fun rangeText(range: DateRange, zone: java.time.ZoneId, locale: Locale): String {
    val from = range.fromMillis ?: return ""
    val to = (range.toExclusiveMillis ?: return "") - 1 // inclusive last day
    val a = formatDate(from, locale)
    val b = formatDate(to, locale)
    return if (a == b) a else "$a – $b"
}

private fun androidx.compose.foundation.lazy.LazyListScope.reportSections(
    r: BusinessReport,
    currency: Currency,
    locale: Locale,
    vm: ReportsViewModel,
    choice: TrendGranularity?,
    a: ReportsActions
) {
    fun money(v: Long) = Money.format(v, currency)

    // ---- 4.3 sales summary ----------------------------------------------------------------------------------
    item { SectionHeader(stringResource(R.string.rep_sales_summary)) }
    item { SalesSummaryCard(r, currency) }

    // ---- 5. charts ------------------------------------------------------------------------------------------
    item { SectionHeader(stringResource(R.string.rep_charts)) }
    item { SalesTrendCard(r, currency, locale, vm, choice) }
    item { PaymentsTrendCard(r, currency, locale, vm, choice) }
    item { ExpenseBreakdownCard(r, currency) }
    item { TopProductsCard(r, currency) }

    // ---- 4.4 payment recovery -------------------------------------------------------------------------------
    item { SectionHeader(stringResource(R.string.rep_payments_summary)) }
    item {
        val c = HisabTheme.colors
        PremiumCard {
            Text(stringResource(R.string.rep_payments_total), style = HisabText.supporting, color = c.textSecondary)
            Text(money(r.payments.totalMinor).isolateLtr(), style = HisabText.dashboardBalance, color = c.success, maxLines = 1)
            Text(
                stringResource(R.string.count_payments, r.payments.count),
                style = HisabText.supporting, color = c.textSecondary, modifier = Modifier.padding(top = 2.dp)
            )
            if (r.payments.count == 0) {
                Text(stringResource(R.string.rep_no_payments_in_period), style = HisabText.metadata, color = c.textSecondary, modifier = Modifier.padding(top = 6.dp))
            }
            if (r.reversedPayments.count > 0) {
                Text(
                    stringResource(R.string.rep_payments_reversed_excluded, r.reversedPayments.count, money(r.reversedPayments.totalMinor)),
                    style = HisabText.metadata, color = c.danger, modifier = Modifier.padding(top = 6.dp)
                )
            }
            NoteCard(stringResource(R.string.rep_payment_method_note), Modifier.padding(top = 12.dp))
            Text(
                stringResource(R.string.rep_payments_not_sales), style = HisabText.metadata, color = c.textSecondary,
                modifier = Modifier.padding(top = 8.dp)
            )
        }
    }

    // ---- 4.5 outstanding ------------------------------------------------------------------------------------
    item { SectionHeader(stringResource(R.string.rep_outstanding)) }
    item { OutstandingReportCard(r, currency, locale, a) }

    // ---- 4.6 expenses ---------------------------------------------------------------------------------------
    item { SectionHeader(stringResource(R.string.rep_expenses)) }
    item { ExpenseCard(r, currency, a) }

    // ---- 4.7 products ---------------------------------------------------------------------------------------
    item { SectionHeader(stringResource(R.string.rep_products)) }
    productSection(r, currency)

    // ---- 4.8 customers --------------------------------------------------------------------------------------
    item { SectionHeader(stringResource(R.string.rep_customers)) }
    customerSection(r, currency, locale, a)

    // ---- 4.9 inventory --------------------------------------------------------------------------------------
    item { SectionHeader(stringResource(R.string.rep_inventory)) }
    item { InventoryCard(r, currency, a) }

    // ---- 4.10 profit ----------------------------------------------------------------------------------------
    item { SectionHeader(stringResource(R.string.rep_profit)) }
    item { ProfitCard(r, currency) }

}

@Composable
private fun StatRow(label: String, value: String, valueColor: androidx.compose.ui.graphics.Color = HisabTheme.colors.textPrimary) {
    val c = HisabTheme.colors
    Row(Modifier.fillMaxWidth().heightIn(min = 36.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = HisabText.body, color = c.textSecondary, modifier = Modifier.weight(1f))
        Text(value.isolateLtr(), style = HisabText.money.copy(fontWeight = FontWeight.SemiBold), color = valueColor, maxLines = 1)
    }
}

@Composable
private fun SalesSummaryCard(r: BusinessReport, currency: Currency) {
    val c = HisabTheme.colors
    val s = r.sales
    val shape = androidx.compose.foundation.shape.RoundedCornerShape(com.hisabbook.app.ui.theme.HisabRadius.balanceCard)
    val brush = androidx.compose.ui.graphics.Brush.linearGradient(
        listOf(c.accent.copy(alpha = if (c.isDark) 0.30f else 0.16f), c.surface, c.elevated.copy(alpha = 0.6f))
    )
    Column(Modifier.fillMaxWidth().clip(shape).background(brush).padding(20.dp)) {
        Text(stringResource(R.string.rep_total_sales), style = HisabText.supporting, color = c.textSecondary)
        Text(
            Money.format(s.totalMinor, currency).isolateLtr(),
            style = HisabText.dashboardBalance, color = c.textPrimary, maxLines = 1,
            modifier = Modifier.padding(top = 4.dp)
        )
        if (s.totalMinor > 0L) {
            SplitBar(
                stringResource(R.string.card_cash_sales), s.cashMinor, Money.format(s.cashMinor, currency), c.success,
                stringResource(R.string.card_credit_sales), s.creditMinor, Money.format(s.creditMinor, currency), c.accent,
                description = stringResource(R.string.chart_cash_credit_desc, Money.format(s.cashMinor, currency), Money.format(s.creditMinor, currency)),
                modifier = Modifier.padding(top = 16.dp)
            )
        }
        Row(Modifier.fillMaxWidth().padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatTile(stringResource(R.string.rep_bill_count), s.billCount.toString(), Modifier.weight(1f))
            StatTile(stringResource(R.string.rep_average_bill), Money.format(s.averageBillMinor, currency), Modifier.weight(1f))
            StatTile(stringResource(R.string.rep_total_discounts), Money.format(s.discountsMinor, currency), Modifier.weight(1f))
        }
        if (r.reversed.count > 0) {
            Text(
                stringResource(R.string.rep_reversed_excluded, r.reversed.count, Money.format(r.reversed.totalMinor, currency)),
                style = HisabText.metadata, color = c.danger, modifier = Modifier.padding(top = 10.dp)
            )
        }
    }
}

// ---- charts ----------------------------------------------------------------------------------------------------

@Composable
private fun granularityFor(r: BusinessReport, vm: ReportsViewModel, choice: TrendGranularity?): Pair<List<TrendGranularity>, TrendGranularity> {
    val allowed = Trends.allowed(r.range, vm.zone)
    val g = choice?.takeIf { it in allowed } ?: Trends.default(r.range, vm.zone).takeIf { it in allowed } ?: allowed.first()
    return allowed to g
}

@Composable
private fun trendBars(
    points: List<com.hisabbook.app.domain.TrendPoint>,
    r: BusinessReport,
    g: TrendGranularity,
    vm: ReportsViewModel,
    locale: Locale,
    pick: (com.hisabbook.app.domain.TrendBucket) -> Long
): List<BarDatum> = remember(points, r.range, g) {
    Trends.build(points, r.range, g, vm.zone).map {
        BarDatum(formatChartDate(it.start, g == TrendGranularity.Month, locale), pick(it))
    }
}

@Composable
private fun granularityLabel(g: TrendGranularity) = stringResource(
    when (g) {
        TrendGranularity.Day -> R.string.trend_daily
        TrendGranularity.Week -> R.string.trend_weekly
        TrendGranularity.Month -> R.string.trend_monthly
    }
)

@Composable
private fun SalesTrendCard(r: BusinessReport, currency: Currency, locale: Locale, vm: ReportsViewModel, choice: TrendGranularity?) {
    val c = HisabTheme.colors
    val (allowed, g) = granularityFor(r, vm, choice)
    PremiumCard {
        CardTitle(stringResource(R.string.chart_sales_trend), HisabIcons.Analytics, c.highlight)
        if (allowed.size > 1) {
            SegmentedControl(
                options = allowed.map { granularityLabel(it) }, selectedIndex = allowed.indexOf(g),
                onSelect = { vm.granularity.value = allowed[it] }, modifier = Modifier.padding(top = 12.dp)
            )
        }
        Spacer(Modifier.height(12.dp))
        if (r.sales.billCount == 0) {
            ChartEmpty()
        } else {
            val bars = trendBars(r.salesPoints, r, g, vm, locale) { it.a }
            val max = bars.maxOf { it.value }
            TrendBarChart(
                data = bars, barColor = c.accent, maxLabel = Money.format(max, currency),
                description = stringResource(R.string.chart_sales_trend_desc, granularityLabel(g), Money.format(max, currency), Money.format(r.sales.totalMinor, currency))
            )
        }
    }
}

@Composable
private fun CashCreditCard(r: BusinessReport, currency: Currency) {
    val c = HisabTheme.colors
    PremiumCard {
        Text(stringResource(R.string.chart_cash_vs_credit), style = HisabText.body.copy(fontWeight = FontWeight.SemiBold), color = c.textPrimary)
        Spacer(Modifier.height(12.dp))
        if (r.sales.totalMinor == 0L) ChartEmpty() else SplitBar(
            stringResource(R.string.card_cash_sales), r.sales.cashMinor, Money.format(r.sales.cashMinor, currency), c.success,
            stringResource(R.string.card_credit_sales), r.sales.creditMinor, Money.format(r.sales.creditMinor, currency), c.accent,
            description = stringResource(R.string.chart_cash_credit_desc, Money.format(r.sales.cashMinor, currency), Money.format(r.sales.creditMinor, currency))
        )
    }
}

@Composable
private fun PaymentsTrendCard(r: BusinessReport, currency: Currency, locale: Locale, vm: ReportsViewModel, choice: TrendGranularity?) {
    val c = HisabTheme.colors
    val (_, g) = granularityFor(r, vm, choice)
    PremiumCard {
        CardTitle(stringResource(R.string.chart_payments_trend), HisabIcons.Payment, c.success)
        Spacer(Modifier.height(12.dp))
        if (r.payments.count == 0) {
            ChartEmpty()
        } else {
            val bars = trendBars(r.paymentPoints, r, g, vm, locale) { it.a }
            val max = bars.maxOf { it.value }
            TrendBarChart(
                data = bars, barColor = c.success, maxLabel = Money.format(max, currency),
                description = stringResource(R.string.chart_payments_trend_desc, granularityLabel(g), Money.format(max, currency), Money.format(r.payments.totalMinor, currency))
            )
        }
    }
}

@Composable
private fun ExpenseBreakdownCard(r: BusinessReport, currency: Currency) {
    val c = HisabTheme.colors
    PremiumCard {
        CardTitle(stringResource(R.string.chart_expense_breakdown), HisabIcons.Expense, c.textSecondary)
        when {
            !r.expenses.tracked ->
                Text(stringResource(R.string.expenses_not_recorded_short), style = HisabText.supporting, color = c.textSecondary, modifier = Modifier.padding(top = 8.dp))
            r.expenseCategories.isEmpty() ->
                Text(stringResource(R.string.expenses_none_in_period), style = HisabText.supporting, color = c.textSecondary, modifier = Modifier.padding(top = 8.dp))
            else -> {
                Spacer(Modifier.height(8.dp))
                r.expenseCategories.take(6).forEach { cat ->
                    StatRow(cat.category, Money.format(cat.totalMinor, currency))
                }
            }
        }
    }
}


@Composable
private fun TopProductsCard(r: BusinessReport, currency: Currency) {
    val c = HisabTheme.colors
    PremiumCard {
        CardTitle(stringResource(R.string.chart_top_products), HisabIcons.Product, c.accent)
        Spacer(Modifier.height(12.dp))
        val top = r.products.take(5)
        if (top.isEmpty()) ChartEmpty() else RankedBars(
            items = top.map { RankedBar(it.name, it.netMinor, Money.format(it.netMinor, currency), quantityText(it)) },
            barColor = c.accent,
            description = stringResource(R.string.chart_top_products_desc, top.size, top.first().name)
        )
    }
}

@Composable
private fun ChartEmpty() {
    Text(stringResource(R.string.chart_empty), style = HisabText.supporting, color = HisabTheme.colors.textSecondary)
}

@Composable
private fun quantityText(p: ProductSalesRow): String =
    Quantity.formatMilli(p.qtyMilli) + " " + unitDisplayName(p.unit)

// ---- outstanding ----------------------------------------------------------------------------------------------

@Composable
private fun OutstandingReportCard(r: BusinessReport, currency: Currency, locale: Locale, a: ReportsActions) {
    val c = HisabTheme.colors
    val o = r.outstanding
    PremiumCard {
        Text(stringResource(R.string.rep_total_outstanding), style = HisabText.supporting, color = c.textSecondary)
        Text(Money.format(o.totalMinor, currency).isolateLtr(), style = HisabText.dashboardBalance, color = c.accent, maxLines = 1)
        Spacer(Modifier.height(8.dp))
        StatRow(stringResource(R.string.rep_customers_with_balance), o.customersWithBalance.toString())
        StatRow(stringResource(R.string.rep_customers_zero), o.zeroBalanceCustomers.toString())
        Text(stringResource(R.string.rep_outstanding_now_note), style = HisabText.metadata, color = c.textSecondary, modifier = Modifier.padding(top = 4.dp))
    }
    if (r.topOutstanding.isEmpty()) return
    Spacer(Modifier.height(10.dp))
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        r.topOutstanding.forEach { cust ->
            PremiumCard(onClick = { a.onOpenCustomer(cust.customerId) }) {
                Row(Modifier.fillMaxWidth().heightIn(min = 52.dp), verticalAlignment = Alignment.CenterVertically) {
                    InitialsAvatar(cust.name, size = 40.dp)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(cust.name, style = HisabText.body.copy(fontWeight = FontWeight.SemiBold), color = c.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            if (cust.lastUdhaarTime == null) stringResource(if (cust.balanceMinor > 0L) R.string.last_udhaar_from_balance else R.string.no_udhaar_yet)
                            else stringResource(R.string.last_udhaar_on, dateOrUnavailable(cust.lastUdhaarTime, locale)),
                            style = HisabText.metadata, color = c.textSecondary
                        )
                    }
                    Text(Money.format(cust.balanceMinor, currency).isolateLtr(), style = HisabText.money.copy(fontWeight = FontWeight.Bold), color = c.accent, maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun ExpenseCard(r: BusinessReport, currency: Currency, a: ReportsActions) {
    val c = HisabTheme.colors
    val ex = r.expenses
    if (!ex.tracked) {
        // No expense record exists at all: say so instead of showing a made-up zero.
        MetricCard(
            stringResource(R.string.rep_total_expenses), stringResource(R.string.not_tracked_yet),
            HisabIcons.Info, c.textSecondary, Modifier.fillMaxWidth(),
            detail = stringResource(R.string.expenses_not_recorded_long), valueIsText = true
        )
    } else {
        PremiumCard {
            Text(stringResource(R.string.rep_total_expenses), style = HisabText.supporting, color = c.textSecondary)
            Text(Money.format(ex.totalMinor, currency).isolateLtr(), style = HisabText.dashboardBalance, color = c.textPrimary, maxLines = 1)
            Text(stringResource(R.string.expense_count_line, ex.activeCount), style = HisabText.supporting, color = c.textSecondary)
            if (ex.voidedCount > 0) {
                Text(
                    stringResource(R.string.expense_voided_note, ex.voidedCount, Money.format(ex.voidedMinor, currency)),
                    style = HisabText.metadata, color = c.danger, modifier = Modifier.padding(top = 6.dp)
                )
            }
        }
    }
    SecondaryActionButton(stringResource(R.string.expenses_manage), a.onOpenExpenses, Modifier.fillMaxWidth().padding(top = 10.dp))
}

// ---- products -------------------------------------------------------------------------------------------------

private const val COLLAPSED_ROWS = 10

private fun androidx.compose.foundation.lazy.LazyListScope.productSection(r: BusinessReport, currency: Currency) {
    if (r.products.isEmpty()) {
        item {
            InlineEmpty(stringResource(R.string.rep_no_sales_title), stringResource(R.string.rep_no_sales_body), null, null)
        }
        return
    }
    item { ExpandableList(r.products.size) { shown -> r.products.take(shown).forEach { ProductRow(it, currency) } } }
}

@Composable
private fun ProductRow(p: ProductSalesRow, currency: Currency) {
    val c = HisabTheme.colors
    PremiumCard(Modifier.padding(bottom = 10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(p.name, style = HisabText.body.copy(fontWeight = FontWeight.SemiBold), color = c.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            Text(Money.format(p.netMinor, currency).isolateLtr(), style = HisabText.money.copy(fontWeight = FontWeight.Bold), color = c.textPrimary)
        }
        StatRow(stringResource(R.string.rep_qty_sold), quantityText(p))
        StatRow(
            stringResource(R.string.rep_avg_rate),
            p.averageRateMinor?.let { Money.format(it, currency) + " / " + unitDisplayName(p.unit) } ?: "—"
        )
        StatRow(
            stringResource(R.string.rep_purchase_cost),
            p.costMinor?.let { Money.format(it, currency) } ?: stringResource(R.string.cost_unavailable)
        )
        StatRow(
            stringResource(R.string.rep_est_gross_profit),
            p.grossProfitMinor?.let { Money.format(it, currency) } ?: stringResource(R.string.profit_unavailable),
            if ((p.grossProfitMinor ?: 0L) < 0L) c.danger else c.success
        )
    }
}

// ---- customers ------------------------------------------------------------------------------------------------

private fun androidx.compose.foundation.lazy.LazyListScope.customerSection(
    r: BusinessReport, currency: Currency, locale: Locale, a: ReportsActions
) {
    if (r.customers.isEmpty()) {
        item { InlineEmpty(stringResource(R.string.rep_no_customer_activity), stringResource(R.string.rep_no_customer_activity_body), null, null) }
        return
    }
    item { ExpandableList(r.customers.size) { shown -> r.customers.take(shown).forEach { CustomerReportCard(it, currency, locale, a) } } }
}

@Composable
private fun CustomerReportCard(row: CustomerReportRow, currency: Currency, locale: Locale, a: ReportsActions) {
    val c = HisabTheme.colors
    PremiumCard(Modifier.padding(bottom = 10.dp), onClick = { a.onOpenCustomer(row.customerId) }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            InitialsAvatar(row.name, size = 40.dp)
            Spacer(Modifier.width(12.dp))
            Text(row.name, style = HisabText.body.copy(fontWeight = FontWeight.SemiBold), color = c.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        }
        Spacer(Modifier.height(6.dp))
        StatRow(stringResource(R.string.rep_credit_sales), Money.format(row.creditSalesMinor, currency), c.accent)
        StatRow(stringResource(R.string.rep_payments), Money.format(row.paymentsMinor, currency), c.success)
        StatRow(stringResource(R.string.rep_current_outstanding), Money.format(row.outstandingMinor, currency))
        StatRow(stringResource(R.string.transaction_count), row.transactionCount.toString())
        StatRow(
            stringResource(R.string.last_udhaar),
            // This row exists only because of credit sales or payments in the period, so the customer has history.
            lastUdhaarValue(row.lastUdhaarTime, row.outstandingMinor, true, locale)
        )
        StatRow(
            stringResource(R.string.last_payment),
            if (row.lastPaymentTime == null) stringResource(R.string.no_payment_yet) else dateOrUnavailable(row.lastPaymentTime, locale)
        )
        TextButton(onClick = { a.onOpenStatement(row.customerId) }, modifier = Modifier.heightIn(min = 48.dp)) {
            Text(stringResource(R.string.rep_open_ledger), color = c.accent)
        }
    }
}

@Composable
private fun ExpandableList(total: Int, content: @Composable (shown: Int) -> Unit) {
    val c = HisabTheme.colors
    var expanded by remember { mutableStateOf(false) }
    Column {
        content(if (expanded) total else minOf(total, COLLAPSED_ROWS))
        if (total > COLLAPSED_ROWS) {
            TextButton(onClick = { expanded = !expanded }, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(
                    if (expanded) stringResource(R.string.show_less) else stringResource(R.string.show_all, total),
                    color = c.accent
                )
            }
        }
    }
}

// ---- inventory & profit ---------------------------------------------------------------------------------------

@Composable
private fun InventoryCard(r: BusinessReport, currency: Currency, a: ReportsActions) {
    val c = HisabTheme.colors
    val inv = r.inventory
    PremiumCard {
        StatRow(stringResource(R.string.rep_total_products), inv.activeProducts.toString())
        StatRow(stringResource(R.string.rep_tracked_products), inv.trackedProducts.toString())
        StatRow(stringResource(R.string.rep_untracked_products), inv.untrackedProducts.toString())
        if (inv.trackedProducts == 0) {
            // Untracked products are NOT zero-stock products: nothing below can be low, out or valued.
            NoteCard(
                stringResource(if (inv.activeProducts == 0) R.string.rep_inventory_no_products else R.string.rep_inventory_none_tracked),
                Modifier.padding(top = 8.dp)
            )
        } else {
            StatRow(stringResource(R.string.rep_low_stock), inv.lowStock.size.toString(), if (inv.lowStock.isNotEmpty()) c.warning else c.textPrimary)
            StatRow(stringResource(R.string.rep_out_of_stock), inv.outOfStock.size.toString(), if (inv.outOfStock.isNotEmpty()) c.danger else c.textPrimary)
            if (inv.valuationAvailable) {
                StatRow(stringResource(R.string.rep_stock_value), Money.format(inv.valuationMinor, currency))
            } else {
                StatRow(stringResource(R.string.rep_stock_value), stringResource(R.string.not_available))
                NoteCard(stringResource(R.string.rep_stock_value_no_cost), Modifier.padding(top = 8.dp))
            }
            if (inv.valuationAvailable && inv.unpricedProducts > 0) {
                Text(stringResource(R.string.rep_unpriced_note, inv.unpricedProducts), style = HisabText.metadata, color = c.warning, modifier = Modifier.padding(top = 4.dp))
            }
        }
        if (inv.stockTotals.isNotEmpty()) {
            Text(stringResource(R.string.rep_stock_by_unit), style = HisabText.supporting, color = c.textSecondary, modifier = Modifier.padding(top = 10.dp))
            inv.stockTotals.forEach { t ->
                StatRow(unitDisplayName(t.unit), Quantity.formatMilli(t.qtyMilli))
            }
        }
        val alerts = inv.outOfStock + inv.lowStock
        if (alerts.isNotEmpty()) {
            Text(stringResource(R.string.home_low_stock_title), style = HisabText.supporting, color = c.textSecondary, modifier = Modifier.padding(top = 10.dp))
            alerts.take(8).forEach { item ->
                TextButton(onClick = { a.onOpenStock(item.product.id) }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                    Text(item.product.name, color = c.textPrimary, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text((Quantity.formatMilli(item.levelMilli) + " " + unitDisplayName(item.unit)).isolateLtr(), color = c.textSecondary)
                }
            }
        }
    }
}

@Composable
private fun ProfitCard(r: BusinessReport, currency: Currency) {
    val c = HisabTheme.colors
    val p = r.profit
    PremiumCard {
        StatRow(stringResource(R.string.rep_net_revenue), Money.format(p.netRevenueMinor, currency))
        when (p.status) {
            ProfitStatus.Complete, ProfitStatus.NoSales -> {
                StatRow(stringResource(R.string.rep_cogs), Money.format(p.recordedCostMinor, currency))
                val gp = p.grossProfitMinor ?: 0L
                Text(stringResource(R.string.card_gross_profit), style = HisabText.supporting, color = c.textSecondary, modifier = Modifier.padding(top = 8.dp))
                Text(Money.format(gp, currency).isolateLtr(), style = HisabText.dashboardBalance, color = if (gp < 0) c.danger else c.success, maxLines = 1)
            }
            ProfitStatus.IncompleteCost -> {
                StatRow(stringResource(R.string.rep_cogs_recorded), Money.format(p.recordedCostMinor, currency))
                Text(stringResource(R.string.incomplete_cost_data), style = HisabText.sectionHeading, color = c.warning, modifier = Modifier.padding(top = 8.dp))
                NoteCard(stringResource(R.string.rep_profit_incomplete_note, p.linesWithoutCost, p.lineCount), Modifier.padding(top = 8.dp))
            }
        }
        Text(stringResource(R.string.rep_profit_definition), style = HisabText.metadata, color = c.textSecondary, modifier = Modifier.padding(top = 10.dp))
        // Net profit = gross profit - expenses, shown only when cost data is complete AND expenses are tracked.
        when (val net = r.netProfit) {
            is NetProfit.Available -> {
                StatRow(stringResource(R.string.rep_expenses_deducted), Money.format(net.expensesMinor, currency))
                Text(stringResource(R.string.rep_net_profit), style = HisabText.supporting, color = c.textSecondary, modifier = Modifier.padding(top = 8.dp))
                Text(Money.format(net.netMinor, currency).isolateLtr(), style = HisabText.dashboardBalance, color = if (net.netMinor < 0) c.danger else c.success, maxLines = 1)
                Text(stringResource(R.string.rep_net_profit_based_on), style = HisabText.metadata, color = c.textSecondary, modifier = Modifier.padding(top = 4.dp))
            }
            is NetProfit.Unavailable -> {
                Text(stringResource(R.string.rep_net_profit), style = HisabText.supporting, color = c.textSecondary, modifier = Modifier.padding(top = 8.dp))
                Text(stringResource(R.string.not_available), style = HisabText.sectionHeading, color = c.warning)
                if (net.costIncomplete) Text(stringResource(R.string.rep_net_profit_needs_cost), style = HisabText.metadata, color = c.textSecondary, modifier = Modifier.padding(top = 4.dp))
                if (net.expensesNotTracked) Text(stringResource(R.string.rep_net_profit_needs_expenses), style = HisabText.metadata, color = c.textSecondary, modifier = Modifier.padding(top = 4.dp))
            }
        }
    }
}


// ---- Export ----------------------------------------------------------------------------------------------------

@Composable
private fun ExportSection(
    periodText: String,
    enabled: Boolean,
    generating: Boolean,
    onPdf: () -> Unit,
    onCsv: () -> Unit
) {
    val c = HisabTheme.colors
    PremiumCard {
        Text(stringResource(R.string.rep_export_title), style = HisabText.sectionHeading, color = c.textPrimary)
        if (periodText.isNotEmpty()) {
            Text(
                stringResource(R.string.rep_export_scope, periodText.isolateLtr()),
                style = HisabText.supporting, color = c.highlight, modifier = Modifier.padding(top = 2.dp)
            )
        }
        Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PrimaryActionButton(stringResource(R.string.rep_export_pdf), onPdf, Modifier.weight(1f), enabled = enabled, icon = HisabIcons.Pdf)
            SecondaryActionButton(
                stringResource(if (generating) R.string.rep_csv_generating else R.string.rep_export_csv),
                onCsv, Modifier.weight(1f), enabled = enabled, icon = HisabIcons.Csv
            )
        }
        Text(
            stringResource(R.string.rep_export_hint), style = HisabText.metadata, color = c.textSecondary,
            modifier = Modifier.padding(top = 8.dp)
        )
    }
}

/** Shown when the CSV is ready (Save / Share) or could not be made. Nothing is claimed as "shared": only the system knows. */
@Composable
private fun CsvExportDialog(
    state: CsvExportState,
    onSave: (fileName: String) -> Unit,
    onShare: (CsvExportState.Ready) -> Unit,
    onClose: () -> Unit
) {
    when (state) {
        is CsvExportState.Ready -> HisabDialog(
            title = stringResource(R.string.rep_csv_ready_title),
            onDismissRequest = onClose,
            confirmText = stringResource(R.string.rep_csv_save),
            onConfirm = { onSave(state.fileName) },
            neutralText = stringResource(R.string.rep_csv_share),
            onNeutral = { onShare(state) },
            dismissText = stringResource(R.string.rep_csv_close),
            onDismiss = onClose,
            icon = HisabIcons.Csv
        ) {
            DialogBody(stringResource(R.string.rep_csv_ready_body, state.fileName, state.records))
        }
        is CsvExportState.Failed -> HisabDialog(
            title = stringResource(R.string.rep_csv_err_title),
            onDismissRequest = onClose,
            confirmText = stringResource(R.string.rep_csv_close),
            onConfirm = onClose,
            icon = HisabIcons.Error,
            iconTint = HisabTheme.colors.danger
        ) {
            DialogBody(
                stringResource(
                    when (state.reason) {
                        CsvFailure.NoShop -> R.string.rep_csv_err_noshop
                        CsvFailure.Inconsistent -> R.string.rep_csv_err_inconsistent
                        CsvFailure.OutOfSpace -> R.string.rep_csv_err_space
                        CsvFailure.Failed -> R.string.rep_csv_err_failed
                    }
                )
            )
        }
=======
import com.hisabbook.app.ui.theme.HisabTheme
import java.util.Locale
import com.hisabbook.app.ui.icons.HisabIcons

data class ReportsActions(
    val onOpenCustomer: (Long) -> Unit,
    val onOpenStatement: (Long) -> Unit,
    val onOpenStock: (Long) -> Unit,
    val onOpenExpenses: () -> Unit,
    /** Opens the PDF preview (save / share / print) for the period currently selected. */
    val onExportPdf: (RangeSelection) -> Unit
)

@Composable
fun ReportsScreen(actions: ReportsActions, viewModel: ReportsViewModel = hiltViewModel()) {
    val ui by viewModel.ui.collectAsStateWithLifecycle()
    val selection by viewModel.selection.collectAsStateWithLifecycle()
    val range by viewModel.range.collectAsStateWithLifecycle()
    val choice by viewModel.granularity.collectAsStateWithLifecycle()
    val currency by viewModel.currency.collectAsStateWithLifecycle()
    val csv by viewModel.csv.collectAsStateWithLifecycle()
    val locale = LocalConfiguration.current.locales[0]
    val c = HisabTheme.colors
    val context = LocalContext.current

    // Storage Access Framework: the system file picker lets the user choose the folder; no storage permission needed.
    val csvSaveLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        viewModel.saveCsvTo(context, uri)
    }
    val msgs = mapOf(
        ExportMessage.SaveCancelled to stringResource(R.string.doc_save_cancelled),
        ExportMessage.Saved to stringResource(R.string.rep_csv_saved),
        ExportMessage.SaveNoSpace to stringResource(R.string.doc_save_no_space),
        ExportMessage.SaveFailed to stringResource(R.string.doc_save_failed),
        ExportMessage.NoShareApp to stringResource(R.string.doc_share_no_app)
    )
    LaunchedEffect(Unit) {
        viewModel.messages.collect { Toast.makeText(context, msgs.getValue(it), Toast.LENGTH_LONG).show() }
    }

    LazyColumn(
        Modifier.fillMaxSize().background(c.background),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // ---- 4.1 header + 4.2 filters -----------------------------------------------------------------------
        item {
            Column {
                Text(stringResource(R.string.reports_title), style = HisabText.screenTitle, color = c.textPrimary)
                Text(rangeText(range, viewModel.zone, locale), style = HisabText.body, color = c.highlight)
            }
        }
        item {
            DateRangeFilter(
                selection = selection, onSelect = viewModel::select,
                presets = ReportPresets, onClear = viewModel::clearFilter
            )
        }

        // ---- Export: same period and filters as the figures below --------------------------------------------
        item {
            ExportSection(
                periodText = rangeText(range, viewModel.zone, locale),
                enabled = ui.loaded && ui.report != null && csv !is CsvExportState.Generating,
                generating = csv is CsvExportState.Generating,
                onPdf = { actions.onExportPdf(selection) },
                onCsv = viewModel::exportCsv
            )
        }

        val report = ui.report
        if (!ui.loaded || report == null) {
            item { Box(Modifier.fillMaxWidth().height(200.dp)) { LoadingState() } }
        } else {
            reportSections(report, currency, locale, viewModel, choice, actions)
        }
    }

    CsvExportDialog(
        state = csv,
        onSave = { name -> csvSaveLauncher.launch(name) },
        onShare = { ready ->
            val ok = DocumentOutput.share(
                context, listOf(ready.file), "text/csv", ready.fileName, context.getString(R.string.doc_share_title)
            )
            if (!ok) viewModel.noShareApp()
        },
        onClose = viewModel::dismissCsv
    )
}

private fun rangeText(range: DateRange, zone: java.time.ZoneId, locale: Locale): String {
    val from = range.fromMillis ?: return ""
    val to = (range.toExclusiveMillis ?: return "") - 1 // inclusive last day
    val a = formatDate(from, locale)
    val b = formatDate(to, locale)
    return if (a == b) a else "$a – $b"
}

private fun androidx.compose.foundation.lazy.LazyListScope.reportSections(
    r: BusinessReport,
    currency: Currency,
    locale: Locale,
    vm: ReportsViewModel,
    choice: TrendGranularity?,
    a: ReportsActions
) {
    fun money(v: Long) = Money.format(v, currency)

    // ---- 4.3 sales summary ----------------------------------------------------------------------------------
    item { SectionHeader(stringResource(R.string.rep_sales_summary)) }
    item { SalesSummaryCard(r, currency) }

    // ---- 5. charts ------------------------------------------------------------------------------------------
    item { SectionHeader(stringResource(R.string.rep_charts)) }
    item { SalesTrendCard(r, currency, locale, vm, choice) }
    item { CashCreditCard(r, currency) }
    item { PaymentsTrendCard(r, currency, locale, vm, choice) }
    item { ExpenseBreakdownCard(r, currency) }
    item { TopProductsCard(r, currency) }

    // ---- 4.4 payment recovery -------------------------------------------------------------------------------
    item { SectionHeader(stringResource(R.string.rep_payments_summary)) }
    item {
        val c = HisabTheme.colors
        PremiumCard {
            Text(stringResource(R.string.rep_payments_total), style = HisabText.supporting, color = c.textSecondary)
            Text(money(r.payments.totalMinor).isolateLtr(), style = HisabText.dashboardBalance, color = c.success, maxLines = 1)
            Text(
                stringResource(R.string.count_payments, r.payments.count),
                style = HisabText.supporting, color = c.textSecondary, modifier = Modifier.padding(top = 2.dp)
            )
            if (r.payments.count == 0) {
                Text(stringResource(R.string.rep_no_payments_in_period), style = HisabText.metadata, color = c.textSecondary, modifier = Modifier.padding(top = 6.dp))
            }
            if (r.reversedPayments.count > 0) {
                Text(
                    stringResource(R.string.rep_payments_reversed_excluded, r.reversedPayments.count, money(r.reversedPayments.totalMinor)),
                    style = HisabText.metadata, color = c.danger, modifier = Modifier.padding(top = 6.dp)
                )
            }
            NoteCard(stringResource(R.string.rep_payment_method_note), Modifier.padding(top = 12.dp))
            Text(
                stringResource(R.string.rep_payments_not_sales), style = HisabText.metadata, color = c.textSecondary,
                modifier = Modifier.padding(top = 8.dp)
            )
        }
    }

    // ---- 4.5 outstanding ------------------------------------------------------------------------------------
    item { SectionHeader(stringResource(R.string.rep_outstanding)) }
    item { OutstandingReportCard(r, currency, locale, a) }

    // ---- 4.6 expenses ---------------------------------------------------------------------------------------
    item { SectionHeader(stringResource(R.string.rep_expenses)) }
    item { ExpenseCard(r, currency, a) }

    // ---- 4.7 products ---------------------------------------------------------------------------------------
    item { SectionHeader(stringResource(R.string.rep_products)) }
    productSection(r, currency)

    // ---- 4.8 customers --------------------------------------------------------------------------------------
    item { SectionHeader(stringResource(R.string.rep_customers)) }
    customerSection(r, currency, locale, a)

    // ---- 4.9 inventory --------------------------------------------------------------------------------------
    item { SectionHeader(stringResource(R.string.rep_inventory)) }
    item { InventoryCard(r, currency, a) }

    // ---- 4.10 profit ----------------------------------------------------------------------------------------
    item { SectionHeader(stringResource(R.string.rep_profit)) }
    item { ProfitCard(r, currency) }

}

@Composable
private fun StatRow(label: String, value: String, valueColor: androidx.compose.ui.graphics.Color = HisabTheme.colors.textPrimary) {
    val c = HisabTheme.colors
    Row(Modifier.fillMaxWidth().heightIn(min = 36.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = HisabText.body, color = c.textSecondary, modifier = Modifier.weight(1f))
        Text(value.isolateLtr(), style = HisabText.money.copy(fontWeight = FontWeight.SemiBold), color = valueColor, maxLines = 1)
    }
}

@Composable
private fun SalesSummaryCard(r: BusinessReport, currency: Currency) {
    val c = HisabTheme.colors
    val s = r.sales
    PremiumCard {
        Text(stringResource(R.string.rep_total_sales), style = HisabText.supporting, color = c.textSecondary)
        Text(Money.format(s.totalMinor, currency).isolateLtr(), style = HisabText.dashboardBalance, color = c.textPrimary, maxLines = 1)
        Spacer(Modifier.height(8.dp))
        StatRow(stringResource(R.string.card_cash_sales), Money.format(s.cashMinor, currency))
        StatRow(stringResource(R.string.card_credit_sales), Money.format(s.creditMinor, currency), c.accent)
        StatRow(stringResource(R.string.rep_bill_count), s.billCount.toString())
        StatRow(stringResource(R.string.rep_average_bill), Money.format(s.averageBillMinor, currency))
        StatRow(stringResource(R.string.rep_total_discounts), Money.format(s.discountsMinor, currency))
        if (r.reversed.count > 0) {
            Text(
                stringResource(R.string.rep_reversed_excluded, r.reversed.count, Money.format(r.reversed.totalMinor, currency)),
                style = HisabText.metadata, color = c.danger, modifier = Modifier.padding(top = 8.dp)
            )
        }
    }
}

// ---- charts ----------------------------------------------------------------------------------------------------

@Composable
private fun granularityFor(r: BusinessReport, vm: ReportsViewModel, choice: TrendGranularity?): Pair<List<TrendGranularity>, TrendGranularity> {
    val allowed = Trends.allowed(r.range, vm.zone)
    val g = choice?.takeIf { it in allowed } ?: Trends.default(r.range, vm.zone).takeIf { it in allowed } ?: allowed.first()
    return allowed to g
}

@Composable
private fun trendBars(
    points: List<com.hisabbook.app.domain.TrendPoint>,
    r: BusinessReport,
    g: TrendGranularity,
    vm: ReportsViewModel,
    locale: Locale,
    pick: (com.hisabbook.app.domain.TrendBucket) -> Long
): List<BarDatum> = remember(points, r.range, g) {
    Trends.build(points, r.range, g, vm.zone).map {
        BarDatum(formatChartDate(it.start, g == TrendGranularity.Month, locale), pick(it))
    }
}

@Composable
private fun granularityLabel(g: TrendGranularity) = stringResource(
    when (g) {
        TrendGranularity.Day -> R.string.trend_daily
        TrendGranularity.Week -> R.string.trend_weekly
        TrendGranularity.Month -> R.string.trend_monthly
    }
)

@Composable
private fun SalesTrendCard(r: BusinessReport, currency: Currency, locale: Locale, vm: ReportsViewModel, choice: TrendGranularity?) {
    val c = HisabTheme.colors
    val (allowed, g) = granularityFor(r, vm, choice)
    PremiumCard {
        Text(stringResource(R.string.chart_sales_trend), style = HisabText.body.copy(fontWeight = FontWeight.SemiBold), color = c.textPrimary)
        if (allowed.size > 1) {
            SegmentedControl(
                options = allowed.map { granularityLabel(it) }, selectedIndex = allowed.indexOf(g),
                onSelect = { vm.granularity.value = allowed[it] }, modifier = Modifier.padding(top = 10.dp)
            )
        }
        Spacer(Modifier.height(12.dp))
        if (r.sales.billCount == 0) {
            ChartEmpty()
        } else {
            val bars = trendBars(r.salesPoints, r, g, vm, locale) { it.a }
            val max = bars.maxOf { it.value }
            TrendBarChart(
                data = bars, barColor = c.accent, maxLabel = Money.format(max, currency),
                description = stringResource(R.string.chart_sales_trend_desc, granularityLabel(g), Money.format(max, currency), Money.format(r.sales.totalMinor, currency))
            )
        }
    }
}

@Composable
private fun CashCreditCard(r: BusinessReport, currency: Currency) {
    val c = HisabTheme.colors
    PremiumCard {
        Text(stringResource(R.string.chart_cash_vs_credit), style = HisabText.body.copy(fontWeight = FontWeight.SemiBold), color = c.textPrimary)
        Spacer(Modifier.height(12.dp))
        if (r.sales.totalMinor == 0L) ChartEmpty() else SplitBar(
            stringResource(R.string.card_cash_sales), r.sales.cashMinor, Money.format(r.sales.cashMinor, currency), c.success,
            stringResource(R.string.card_credit_sales), r.sales.creditMinor, Money.format(r.sales.creditMinor, currency), c.accent,
            description = stringResource(R.string.chart_cash_credit_desc, Money.format(r.sales.cashMinor, currency), Money.format(r.sales.creditMinor, currency))
        )
    }
}

@Composable
private fun PaymentsTrendCard(r: BusinessReport, currency: Currency, locale: Locale, vm: ReportsViewModel, choice: TrendGranularity?) {
    val c = HisabTheme.colors
    val (_, g) = granularityFor(r, vm, choice)
    PremiumCard {
        Text(stringResource(R.string.chart_payments_trend), style = HisabText.body.copy(fontWeight = FontWeight.SemiBold), color = c.textPrimary)
        Spacer(Modifier.height(12.dp))
        if (r.payments.count == 0) {
            ChartEmpty()
        } else {
            val bars = trendBars(r.paymentPoints, r, g, vm, locale) { it.a }
            val max = bars.maxOf { it.value }
            TrendBarChart(
                data = bars, barColor = c.success, maxLabel = Money.format(max, currency),
                description = stringResource(R.string.chart_payments_trend_desc, granularityLabel(g), Money.format(max, currency), Money.format(r.payments.totalMinor, currency))
            )
        }
    }
}

@Composable
private fun ExpenseBreakdownCard(r: BusinessReport, currency: Currency) {
    val c = HisabTheme.colors
    PremiumCard {
        Text(stringResource(R.string.chart_expense_breakdown), style = HisabText.body.copy(fontWeight = FontWeight.SemiBold), color = c.textPrimary)
        when {
            !r.expenses.tracked ->
                Text(stringResource(R.string.expenses_not_recorded_short), style = HisabText.supporting, color = c.textSecondary, modifier = Modifier.padding(top = 8.dp))
            r.expenseCategories.isEmpty() ->
                Text(stringResource(R.string.expenses_none_in_period), style = HisabText.supporting, color = c.textSecondary, modifier = Modifier.padding(top = 8.dp))
            else -> {
                Spacer(Modifier.height(8.dp))
                r.expenseCategories.take(6).forEach { cat ->
                    StatRow(cat.category, Money.format(cat.totalMinor, currency))
                }
            }
        }
    }
}


@Composable
private fun TopProductsCard(r: BusinessReport, currency: Currency) {
    val c = HisabTheme.colors
    PremiumCard {
        Text(stringResource(R.string.chart_top_products), style = HisabText.body.copy(fontWeight = FontWeight.SemiBold), color = c.textPrimary)
        Spacer(Modifier.height(12.dp))
        val top = r.products.take(5)
        if (top.isEmpty()) ChartEmpty() else RankedBars(
            items = top.map { RankedBar(it.name, it.netMinor, Money.format(it.netMinor, currency), quantityText(it)) },
            barColor = c.accent,
            description = stringResource(R.string.chart_top_products_desc, top.size, top.first().name)
        )
    }
}

@Composable
private fun ChartEmpty() {
    Text(stringResource(R.string.chart_empty), style = HisabText.supporting, color = HisabTheme.colors.textSecondary)
}

@Composable
private fun quantityText(p: ProductSalesRow): String =
    Quantity.formatMilli(p.qtyMilli) + " " + unitDisplayName(p.unit)

// ---- outstanding ----------------------------------------------------------------------------------------------

@Composable
private fun OutstandingReportCard(r: BusinessReport, currency: Currency, locale: Locale, a: ReportsActions) {
    val c = HisabTheme.colors
    val o = r.outstanding
    PremiumCard {
        Text(stringResource(R.string.rep_total_outstanding), style = HisabText.supporting, color = c.textSecondary)
        Text(Money.format(o.totalMinor, currency).isolateLtr(), style = HisabText.dashboardBalance, color = c.accent, maxLines = 1)
        Spacer(Modifier.height(8.dp))
        StatRow(stringResource(R.string.rep_customers_with_balance), o.customersWithBalance.toString())
        StatRow(stringResource(R.string.rep_customers_zero), o.zeroBalanceCustomers.toString())
        Text(stringResource(R.string.rep_outstanding_now_note), style = HisabText.metadata, color = c.textSecondary, modifier = Modifier.padding(top = 4.dp))
    }
    if (r.topOutstanding.isEmpty()) return
    Spacer(Modifier.height(10.dp))
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        r.topOutstanding.forEach { cust ->
            PremiumCard(onClick = { a.onOpenCustomer(cust.customerId) }) {
                Row(Modifier.fillMaxWidth().heightIn(min = 52.dp), verticalAlignment = Alignment.CenterVertically) {
                    InitialsAvatar(cust.name, size = 40.dp)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(cust.name, style = HisabText.body.copy(fontWeight = FontWeight.SemiBold), color = c.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            if (cust.lastUdhaarTime == null) stringResource(if (cust.balanceMinor > 0L) R.string.last_udhaar_from_balance else R.string.no_udhaar_yet)
                            else stringResource(R.string.last_udhaar_on, dateOrUnavailable(cust.lastUdhaarTime, locale)),
                            style = HisabText.metadata, color = c.textSecondary
                        )
                    }
                    Text(Money.format(cust.balanceMinor, currency).isolateLtr(), style = HisabText.money.copy(fontWeight = FontWeight.Bold), color = c.accent, maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun ExpenseCard(r: BusinessReport, currency: Currency, a: ReportsActions) {
    val c = HisabTheme.colors
    val ex = r.expenses
    if (!ex.tracked) {
        // No expense record exists at all: say so instead of showing a made-up zero.
        MetricCard(
            stringResource(R.string.rep_total_expenses), stringResource(R.string.not_tracked_yet),
            HisabIcons.Info, c.textSecondary, Modifier.fillMaxWidth(),
            detail = stringResource(R.string.expenses_not_recorded_long), valueIsText = true
        )
    } else {
        PremiumCard {
            Text(stringResource(R.string.rep_total_expenses), style = HisabText.supporting, color = c.textSecondary)
            Text(Money.format(ex.totalMinor, currency).isolateLtr(), style = HisabText.dashboardBalance, color = c.textPrimary, maxLines = 1)
            Text(stringResource(R.string.expense_count_line, ex.activeCount), style = HisabText.supporting, color = c.textSecondary)
            if (ex.voidedCount > 0) {
                Text(
                    stringResource(R.string.expense_voided_note, ex.voidedCount, Money.format(ex.voidedMinor, currency)),
                    style = HisabText.metadata, color = c.danger, modifier = Modifier.padding(top = 6.dp)
                )
            }
        }
    }
    SecondaryActionButton(stringResource(R.string.expenses_manage), a.onOpenExpenses, Modifier.fillMaxWidth().padding(top = 10.dp))
}

// ---- products -------------------------------------------------------------------------------------------------

private const val COLLAPSED_ROWS = 10

private fun androidx.compose.foundation.lazy.LazyListScope.productSection(r: BusinessReport, currency: Currency) {
    if (r.products.isEmpty()) {
        item {
            InlineEmpty(stringResource(R.string.rep_no_sales_title), stringResource(R.string.rep_no_sales_body), null, null)
        }
        return
    }
    item { ExpandableList(r.products.size) { shown -> r.products.take(shown).forEach { ProductRow(it, currency) } } }
}

@Composable
private fun ProductRow(p: ProductSalesRow, currency: Currency) {
    val c = HisabTheme.colors
    PremiumCard(Modifier.padding(bottom = 10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(p.name, style = HisabText.body.copy(fontWeight = FontWeight.SemiBold), color = c.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            Text(Money.format(p.netMinor, currency).isolateLtr(), style = HisabText.money.copy(fontWeight = FontWeight.Bold), color = c.textPrimary)
        }
        StatRow(stringResource(R.string.rep_qty_sold), quantityText(p))
        StatRow(
            stringResource(R.string.rep_avg_rate),
            p.averageRateMinor?.let { Money.format(it, currency) + " / " + unitDisplayName(p.unit) } ?: "—"
        )
        StatRow(
            stringResource(R.string.rep_purchase_cost),
            p.costMinor?.let { Money.format(it, currency) } ?: stringResource(R.string.cost_unavailable)
        )
        StatRow(
            stringResource(R.string.rep_est_gross_profit),
            p.grossProfitMinor?.let { Money.format(it, currency) } ?: stringResource(R.string.profit_unavailable),
            if ((p.grossProfitMinor ?: 0L) < 0L) c.danger else c.success
        )
    }
}

// ---- customers ------------------------------------------------------------------------------------------------

private fun androidx.compose.foundation.lazy.LazyListScope.customerSection(
    r: BusinessReport, currency: Currency, locale: Locale, a: ReportsActions
) {
    if (r.customers.isEmpty()) {
        item { InlineEmpty(stringResource(R.string.rep_no_customer_activity), stringResource(R.string.rep_no_customer_activity_body), null, null) }
        return
    }
    item { ExpandableList(r.customers.size) { shown -> r.customers.take(shown).forEach { CustomerReportCard(it, currency, locale, a) } } }
}

@Composable
private fun CustomerReportCard(row: CustomerReportRow, currency: Currency, locale: Locale, a: ReportsActions) {
    val c = HisabTheme.colors
    PremiumCard(Modifier.padding(bottom = 10.dp), onClick = { a.onOpenCustomer(row.customerId) }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            InitialsAvatar(row.name, size = 40.dp)
            Spacer(Modifier.width(12.dp))
            Text(row.name, style = HisabText.body.copy(fontWeight = FontWeight.SemiBold), color = c.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        }
        Spacer(Modifier.height(6.dp))
        StatRow(stringResource(R.string.rep_credit_sales), Money.format(row.creditSalesMinor, currency), c.accent)
        StatRow(stringResource(R.string.rep_payments), Money.format(row.paymentsMinor, currency), c.success)
        StatRow(stringResource(R.string.rep_current_outstanding), Money.format(row.outstandingMinor, currency))
        StatRow(stringResource(R.string.transaction_count), row.transactionCount.toString())
        StatRow(
            stringResource(R.string.last_udhaar),
            // This row exists only because of credit sales or payments in the period, so the customer has history.
            lastUdhaarValue(row.lastUdhaarTime, row.outstandingMinor, true, locale)
        )
        StatRow(
            stringResource(R.string.last_payment),
            if (row.lastPaymentTime == null) stringResource(R.string.no_payment_yet) else dateOrUnavailable(row.lastPaymentTime, locale)
        )
        TextButton(onClick = { a.onOpenStatement(row.customerId) }, modifier = Modifier.heightIn(min = 48.dp)) {
            Text(stringResource(R.string.rep_open_ledger), color = c.accent)
        }
    }
}

@Composable
private fun ExpandableList(total: Int, content: @Composable (shown: Int) -> Unit) {
    val c = HisabTheme.colors
    var expanded by remember { mutableStateOf(false) }
    Column {
        content(if (expanded) total else minOf(total, COLLAPSED_ROWS))
        if (total > COLLAPSED_ROWS) {
            TextButton(onClick = { expanded = !expanded }, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(
                    if (expanded) stringResource(R.string.show_less) else stringResource(R.string.show_all, total),
                    color = c.accent
                )
            }
        }
    }
}

// ---- inventory & profit ---------------------------------------------------------------------------------------

@Composable
private fun InventoryCard(r: BusinessReport, currency: Currency, a: ReportsActions) {
    val c = HisabTheme.colors
    val inv = r.inventory
    PremiumCard {
        StatRow(stringResource(R.string.rep_total_products), inv.activeProducts.toString())
        StatRow(stringResource(R.string.rep_tracked_products), inv.trackedProducts.toString())
        StatRow(stringResource(R.string.rep_untracked_products), inv.untrackedProducts.toString())
        if (inv.trackedProducts == 0) {
            // Untracked products are NOT zero-stock products: nothing below can be low, out or valued.
            NoteCard(
                stringResource(if (inv.activeProducts == 0) R.string.rep_inventory_no_products else R.string.rep_inventory_none_tracked),
                Modifier.padding(top = 8.dp)
            )
        } else {
            StatRow(stringResource(R.string.rep_low_stock), inv.lowStock.size.toString(), if (inv.lowStock.isNotEmpty()) c.warning else c.textPrimary)
            StatRow(stringResource(R.string.rep_out_of_stock), inv.outOfStock.size.toString(), if (inv.outOfStock.isNotEmpty()) c.danger else c.textPrimary)
            if (inv.valuationAvailable) {
                StatRow(stringResource(R.string.rep_stock_value), Money.format(inv.valuationMinor, currency))
            } else {
                StatRow(stringResource(R.string.rep_stock_value), stringResource(R.string.not_available))
                NoteCard(stringResource(R.string.rep_stock_value_no_cost), Modifier.padding(top = 8.dp))
            }
            if (inv.valuationAvailable && inv.unpricedProducts > 0) {
                Text(stringResource(R.string.rep_unpriced_note, inv.unpricedProducts), style = HisabText.metadata, color = c.warning, modifier = Modifier.padding(top = 4.dp))
            }
        }
        if (inv.stockTotals.isNotEmpty()) {
            Text(stringResource(R.string.rep_stock_by_unit), style = HisabText.supporting, color = c.textSecondary, modifier = Modifier.padding(top = 10.dp))
            inv.stockTotals.forEach { t ->
                StatRow(unitDisplayName(t.unit), Quantity.formatMilli(t.qtyMilli))
            }
        }
        val alerts = inv.outOfStock + inv.lowStock
        if (alerts.isNotEmpty()) {
            Text(stringResource(R.string.home_low_stock_title), style = HisabText.supporting, color = c.textSecondary, modifier = Modifier.padding(top = 10.dp))
            alerts.take(8).forEach { item ->
                TextButton(onClick = { a.onOpenStock(item.product.id) }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                    Text(item.product.name, color = c.textPrimary, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text((Quantity.formatMilli(item.levelMilli) + " " + unitDisplayName(item.unit)).isolateLtr(), color = c.textSecondary)
                }
            }
        }
    }
}

@Composable
private fun ProfitCard(r: BusinessReport, currency: Currency) {
    val c = HisabTheme.colors
    val p = r.profit
    PremiumCard {
        StatRow(stringResource(R.string.rep_net_revenue), Money.format(p.netRevenueMinor, currency))
        when (p.status) {
            ProfitStatus.Complete, ProfitStatus.NoSales -> {
                StatRow(stringResource(R.string.rep_cogs), Money.format(p.recordedCostMinor, currency))
                val gp = p.grossProfitMinor ?: 0L
                Text(stringResource(R.string.card_gross_profit), style = HisabText.supporting, color = c.textSecondary, modifier = Modifier.padding(top = 8.dp))
                Text(Money.format(gp, currency).isolateLtr(), style = HisabText.dashboardBalance, color = if (gp < 0) c.danger else c.success, maxLines = 1)
            }
            ProfitStatus.IncompleteCost -> {
                StatRow(stringResource(R.string.rep_cogs_recorded), Money.format(p.recordedCostMinor, currency))
                Text(stringResource(R.string.incomplete_cost_data), style = HisabText.sectionHeading, color = c.warning, modifier = Modifier.padding(top = 8.dp))
                NoteCard(stringResource(R.string.rep_profit_incomplete_note, p.linesWithoutCost, p.lineCount), Modifier.padding(top = 8.dp))
            }
        }
        Text(stringResource(R.string.rep_profit_definition), style = HisabText.metadata, color = c.textSecondary, modifier = Modifier.padding(top = 10.dp))
        // Net profit = gross profit - expenses, shown only when cost data is complete AND expenses are tracked.
        when (val net = r.netProfit) {
            is NetProfit.Available -> {
                StatRow(stringResource(R.string.rep_expenses_deducted), Money.format(net.expensesMinor, currency))
                Text(stringResource(R.string.rep_net_profit), style = HisabText.supporting, color = c.textSecondary, modifier = Modifier.padding(top = 8.dp))
                Text(Money.format(net.netMinor, currency).isolateLtr(), style = HisabText.dashboardBalance, color = if (net.netMinor < 0) c.danger else c.success, maxLines = 1)
                Text(stringResource(R.string.rep_net_profit_based_on), style = HisabText.metadata, color = c.textSecondary, modifier = Modifier.padding(top = 4.dp))
            }
            is NetProfit.Unavailable -> {
                Text(stringResource(R.string.rep_net_profit), style = HisabText.supporting, color = c.textSecondary, modifier = Modifier.padding(top = 8.dp))
                Text(stringResource(R.string.not_available), style = HisabText.sectionHeading, color = c.warning)
                if (net.costIncomplete) Text(stringResource(R.string.rep_net_profit_needs_cost), style = HisabText.metadata, color = c.textSecondary, modifier = Modifier.padding(top = 4.dp))
                if (net.expensesNotTracked) Text(stringResource(R.string.rep_net_profit_needs_expenses), style = HisabText.metadata, color = c.textSecondary, modifier = Modifier.padding(top = 4.dp))
            }
        }
    }
}


// ---- Export ----------------------------------------------------------------------------------------------------

@Composable
private fun ExportSection(
    periodText: String,
    enabled: Boolean,
    generating: Boolean,
    onPdf: () -> Unit,
    onCsv: () -> Unit
) {
    val c = HisabTheme.colors
    PremiumCard {
        Text(stringResource(R.string.rep_export_title), style = HisabText.sectionHeading, color = c.textPrimary)
        if (periodText.isNotEmpty()) {
            Text(
                stringResource(R.string.rep_export_scope, periodText.isolateLtr()),
                style = HisabText.supporting, color = c.highlight, modifier = Modifier.padding(top = 2.dp)
            )
        }
        Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PrimaryActionButton(stringResource(R.string.rep_export_pdf), onPdf, Modifier.weight(1f), enabled = enabled, icon = HisabIcons.Pdf)
            SecondaryActionButton(
                stringResource(if (generating) R.string.rep_csv_generating else R.string.rep_export_csv),
                onCsv, Modifier.weight(1f), enabled = enabled, icon = HisabIcons.Csv
            )
        }
        Text(
            stringResource(R.string.rep_export_hint), style = HisabText.metadata, color = c.textSecondary,
            modifier = Modifier.padding(top = 8.dp)
        )
    }
}

/** Shown when the CSV is ready (Save / Share) or could not be made. Nothing is claimed as "shared": only the system knows. */
@Composable
private fun CsvExportDialog(
    state: CsvExportState,
    onSave: (fileName: String) -> Unit,
    onShare: (CsvExportState.Ready) -> Unit,
    onClose: () -> Unit
) {
    val c = HisabTheme.colors
    when (state) {
        is CsvExportState.Ready -> AlertDialog(
            onDismissRequest = onClose,
            containerColor = c.surface,
            title = { Text(stringResource(R.string.rep_csv_ready_title), color = c.textPrimary) },
            text = {
                Text(
                    stringResource(R.string.rep_csv_ready_body, state.fileName, state.records),
                    style = HisabText.body, color = c.textSecondary
                )
            },
            confirmButton = {
                TextButton(onClick = { onSave(state.fileName) }) { Text(stringResource(R.string.rep_csv_save), color = c.accent) }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = { onShare(state) }) { Text(stringResource(R.string.rep_csv_share), color = c.accent) }
                    TextButton(onClick = onClose) { Text(stringResource(R.string.rep_csv_close), color = c.textSecondary) }
                }
            }
        )
        is CsvExportState.Failed -> AlertDialog(
            onDismissRequest = onClose,
            containerColor = c.surface,
            title = { Text(stringResource(R.string.rep_csv_err_title), color = c.textPrimary) },
            text = {
                Text(
                    stringResource(
                        when (state.reason) {
                            CsvFailure.NoShop -> R.string.rep_csv_err_noshop
                            CsvFailure.Inconsistent -> R.string.rep_csv_err_inconsistent
                            CsvFailure.OutOfSpace -> R.string.rep_csv_err_space
                            CsvFailure.Failed -> R.string.rep_csv_err_failed
                        }
                    ),
                    style = HisabText.body, color = c.textSecondary
                )
            },
            confirmButton = { TextButton(onClick = onClose) { Text(stringResource(R.string.rep_csv_close), color = c.accent) } }
        )
>>>>>>> branch 'main' of https://github.com/rjali3233/HisabBook.git
>>>>>>> branch 'main' of https://github.com/rjali3233/HisabBook.git
        else -> Unit
    }
}
