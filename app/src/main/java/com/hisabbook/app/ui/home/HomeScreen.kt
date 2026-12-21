package com.hisabbook.app.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hisabbook.app.R
import com.hisabbook.app.data.db.StockItem
import com.hisabbook.app.data.repo.DashboardData
import com.hisabbook.app.domain.Currency
import com.hisabbook.app.domain.Greeting
import com.hisabbook.app.domain.GreetingMath
import com.hisabbook.app.domain.Money
import com.hisabbook.app.domain.ProfitStatus
import com.hisabbook.app.domain.Quantity
import com.hisabbook.app.domain.ReportMath
import com.hisabbook.app.domain.StockStatus
import com.hisabbook.app.domain.TransactionKind
import com.hisabbook.app.domain.TransactionRow
import com.hisabbook.app.ui.components.InitialsAvatar
import com.hisabbook.app.ui.components.LoadingState
import com.hisabbook.app.ui.components.MetricCard
import com.hisabbook.app.ui.components.NoteCard
import com.hisabbook.app.ui.components.PremiumCard
import com.hisabbook.app.ui.components.PrimaryActionButton
import com.hisabbook.app.ui.components.SearchField
import com.hisabbook.app.ui.components.SectionHeader
import com.hisabbook.app.ui.components.SecondaryActionButton
import com.hisabbook.app.ui.components.TransactionItem
import com.hisabbook.app.ui.components.dateOrUnavailable
import com.hisabbook.app.ui.components.unitDisplayName
import com.hisabbook.app.ui.i18n.formatLongDate
import com.hisabbook.app.ui.i18n.isolateLtr
import com.hisabbook.app.ui.theme.HisabRadius
import com.hisabbook.app.ui.theme.HisabText
import com.hisabbook.app.ui.theme.HisabTheme
import com.hisabbook.app.ui.components.IconCircleButton
import com.hisabbook.app.ui.icons.HisabIcons
<<<<<<< HEAD
import androidx.compose.ui.text.style.TextAlign
import com.hisabbook.app.ui.components.StatusChip
import com.hisabbook.app.ui.components.HisabDialog

/** Where every dashboard control goes. All of them are existing, working destinations. */
data class HomeActions(
    val onNewUdhaar: () -> Unit,
    val onNewCashSale: () -> Unit,
    val onReceivePayment: (customerId: Long) -> Unit,
    val onAddCustomer: () -> Unit,
    val onAddProduct: () -> Unit,
    val onOpenCustomers: () -> Unit,
    val onOpenCustomer: (Long) -> Unit,
    val onOpenTransactions: () -> Unit,
    val onOpenSale: (Long) -> Unit,
    val onOpenStock: (Long) -> Unit,
    val onOpenInventory: () -> Unit,
    val onOpenExpenses: () -> Unit,
    val onOpenSettings: () -> Unit
)

@Composable
fun HomeScreen(actions: HomeActions, viewModel: HomeViewModel = hiltViewModel()) {
    val ui by viewModel.ui.collectAsStateWithLifecycle()
    val currency by viewModel.currency.collectAsStateWithLifecycle()
    val c = HisabTheme.colors
    var pickingCustomer by remember { mutableStateOf(false) }

    Box(Modifier.fillMaxSize().background(c.background)) {
        val data = ui.data
        if (!ui.loaded || data == null) {
            LoadingState()
        } else {
            DashboardContent(data, currency, actions, onReceivePayment = { pickingCustomer = true })
        }
    }

    if (pickingCustomer) {
        OwingCustomerPicker(
            viewModel = viewModel,
            currency = currency,
            onPick = { pickingCustomer = false; actions.onReceivePayment(it) },
            onDismiss = { pickingCustomer = false }
        )
    }
}

@Composable
private fun DashboardContent(
    d: DashboardData,
    currency: Currency,
    a: HomeActions,
    onReceivePayment: () -> Unit
) {
    val locale = LocalConfiguration.current.locales[0]
    val c = HisabTheme.colors
    val now = System.currentTimeMillis()
    LazyColumn(
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // ---- 3.1 Header -----------------------------------------------------------------------------------
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f).padding(end = 12.dp)) {
                    Text(
                        formatLongDate(now, locale),
                        style = HisabText.supporting, color = c.highlight, maxLines = 1
                    )
                    Text(
                        stringResource(
                            when (GreetingMath.at(now, java.time.ZoneId.systemDefault())) {
                                Greeting.Morning -> R.string.greeting_morning
                                Greeting.Afternoon -> R.string.greeting_afternoon
                                Greeting.Evening -> R.string.greeting_evening
                                Greeting.Late -> R.string.greeting_late
                            }
                        ),
                        style = HisabText.screenTitle, color = c.textPrimary, modifier = Modifier.padding(top = 2.dp)
                    )
                    Text(
                        stringResource(R.string.home_welcome, d.shopName ?: stringResource(R.string.app_name)),
                        style = HisabText.body, color = c.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                }
                IconCircleButton(
                    icon = HisabIcons.Settings,
                    contentDescription = stringResource(R.string.settings_title),
                    onClick = a.onOpenSettings
                )
            }
        }

        // ---- 3.2 Outstanding ------------------------------------------------------------------------------
        item { OutstandingCard(d, currency, a) }

        // ---- 3.3 Quick actions ----------------------------------------------------------------------------
        item { SectionHeader(stringResource(R.string.home_quick_actions)) }
        item { QuickActions(a, onReceivePayment) }

        // ---- 3.4 Today ------------------------------------------------------------------------------------
        item { SectionHeader(stringResource(R.string.home_today_title)) }
        item { TodayCards(d, currency, a.onOpenExpenses) }

        // ---- 3.5 Recent transactions ----------------------------------------------------------------------
        item {
            SectionHeader(
                stringResource(R.string.home_recent_title),
                actionText = if (d.recent.isNotEmpty()) stringResource(R.string.view_all) else null,
                onAction = a.onOpenTransactions
            )
        }
        if (d.recent.isEmpty()) {
            item {
                InlineEmpty(
                    title = stringResource(R.string.home_no_sales_title),
                    body = stringResource(R.string.home_no_sales_body),
                    actionText = stringResource(R.string.home_new_sale),
                    onAction = a.onNewCashSale
                )
            }
        } else {
            items(d.recent, key = { it.kind.name + it.refId }) { row ->
                TransactionItem(row, currency, locale, onClick = { openTransaction(row, a) })
            }
        }

        // ---- 3.6 Highest outstanding ----------------------------------------------------------------------
        item {
            SectionHeader(
                stringResource(R.string.home_top_outstanding),
                actionText = if (d.topOutstanding.isNotEmpty()) stringResource(R.string.view_all) else null,
                onAction = a.onOpenCustomers
            )
        }
        when {
            d.customerCount == 0 -> item {
                InlineEmpty(
                    title = stringResource(R.string.home_no_customers_title),
                    body = stringResource(R.string.home_no_customers_body),
                    actionText = stringResource(R.string.qa_add_customer),
                    onAction = a.onAddCustomer
                )
            }
            d.topOutstanding.isEmpty() -> item {
                PremiumCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(HisabIcons.Success, null, tint = c.success, modifier = Modifier.size(24.dp))
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(stringResource(R.string.home_zero_outstanding_title), style = HisabText.body.copy(fontWeight = FontWeight.SemiBold), color = c.success)
                            Text(stringResource(R.string.home_zero_outstanding_body), style = HisabText.supporting, color = c.textSecondary)
                        }
                    }
                }
            }
            else -> items(d.topOutstanding, key = { "o" + it.customerId }) { cust ->
                PremiumCard(onClick = { a.onOpenCustomer(cust.customerId) }) {
                    Row(Modifier.fillMaxWidth().heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
                        InitialsAvatar(cust.name, size = 44.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(cust.name, style = HisabText.body.copy(fontWeight = FontWeight.SemiBold), color = c.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            if (!cust.phone.isNullOrBlank()) {
                                Text(cust.phone.isolateLtr(), style = HisabText.supporting, color = c.textSecondary, maxLines = 1)
                            }
                            Text(
                                lastUdhaarText(cust.lastUdhaarTime, cust.balanceMinor, locale),
                                style = HisabText.metadata, color = c.textSecondary, maxLines = 1
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(
                            Money.format(cust.balanceMinor, currency).isolateLtr(),
                            style = HisabText.money.copy(fontWeight = FontWeight.Bold), color = c.accent, maxLines = 1
                        )
                    }
                }
            }
        }

        // ---- 3.7 Low stock --------------------------------------------------------------------------------
        item {
            SectionHeader(
                stringResource(R.string.home_low_stock_title),
                actionText = if (d.trackedProducts > 0) stringResource(R.string.view_all) else null,
                onAction = a.onOpenInventory
            )
        }
        when {
            d.trackedProducts == 0 -> item {
                InlineEmpty(
                    title = stringResource(R.string.home_no_tracking_title),
                    body = stringResource(R.string.home_no_tracking_body),
                    actionText = stringResource(R.string.qa_add_product),
                    onAction = a.onAddProduct
                )
            }
            d.stockAlerts.isEmpty() -> item {
                PremiumCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(HisabIcons.Success, null, tint = c.success, modifier = Modifier.size(24.dp))
                        Spacer(Modifier.width(10.dp))
                        Text(stringResource(R.string.home_stock_ok), style = HisabText.body, color = c.textPrimary)
                    }
                }
            }
            else -> {
                items(d.stockAlerts, key = { "s" + it.product.id }) { item -> StockAlertRow(item) { a.onOpenStock(item.product.id) } }
                if (d.stockAlertCount > d.stockAlerts.size) {
                    item {
                        Text(
                            stringResource(R.string.home_more_alerts, d.stockAlertCount - d.stockAlerts.size),
                            style = HisabText.supporting, color = c.textSecondary
                        )
                    }
                }
            }
        }
    }
}

private fun openTransaction(row: TransactionRow, a: HomeActions) {
    when (row.kind) {
        TransactionKind.Sale -> a.onOpenSale(row.refId)
        // A payment or adjustment has no detail screen of its own; its customer's ledger is the existing detail.
        else -> row.customerId?.let(a.onOpenCustomer)
    }
}

@Composable
private fun lastUdhaarText(time: Long?, balanceMinor: Long, locale: java.util.Locale): String =
    // Everyone listed here owes money (balance > 0), so a missing sale date means an opening balance or adjustment.
    if (time == null) stringResource(if (balanceMinor > 0L) R.string.last_udhaar_from_balance else R.string.no_udhaar_yet)
    else stringResource(R.string.last_udhaar_on, dateOrUnavailable(time, locale))

@Composable
private fun OutstandingCard(d: DashboardData, currency: Currency, a: HomeActions) {
    val c = HisabTheme.colors
    val shape = RoundedCornerShape(HisabRadius.balanceCard)
    val brush = Brush.linearGradient(
        listOf(c.accent.copy(alpha = if (c.isDark) 0.30f else 0.16f), c.surface, c.elevated.copy(alpha = 0.6f))
    )
    Column(
        Modifier.fillMaxWidth().clip(shape).background(brush).padding(20.dp)
    ) {
        Text(stringResource(R.string.home_outstanding_title), style = HisabText.supporting, color = c.textSecondary)
        Text(
            Money.format(d.outstanding.totalMinor, currency).isolateLtr(),
            style = HisabText.dashboardBalance, color = c.textPrimary, maxLines = 1,
            modifier = Modifier.padding(top = 4.dp)
        )
        if (d.outstanding.totalMinor > 0) {
            Text(
                stringResource(R.string.home_customers_owing, d.outstanding.customersWithBalance),
                style = HisabText.supporting, color = c.highlight, modifier = Modifier.padding(top = 4.dp)
            )
        } else {
            Text(
                stringResource(if (d.customerCount == 0) R.string.home_no_customers_short else R.string.home_zero_outstanding_title),
                style = HisabText.supporting, color = c.success, modifier = Modifier.padding(top = 4.dp)
            )
        }
        SecondaryActionButton(
            stringResource(R.string.home_view_details), a.onOpenCustomers,
            Modifier.fillMaxWidth().padding(top = 14.dp)
        )
    }
}

@Composable
private fun TodayCards(d: DashboardData, currency: Currency, onOpenExpenses: () -> Unit) {
    val c = HisabTheme.colors
    fun money(v: Long) = Money.format(v, currency)

    @Composable
    fun compare(current: Long, previous: Long, positiveIsGood: Boolean = true): Pair<String?, Color> {
        val pct = ReportMath.percentChange(current, previous) ?: return null to Color.Unspecified
        val text = stringResource(R.string.home_vs_yesterday, (if (pct > 0) "+" else "") + pct)
        val color = when {
            pct == 0 || !positiveIsGood -> c.textSecondary
            pct > 0 -> c.success
            else -> c.danger
        }
        return text to color
    }

    val s = d.todaySales
    val y = d.yesterdaySales
    val salesCmp = compare(s.totalMinor, y.totalMinor)
    val cashCmp = compare(s.cashMinor, y.cashMinor)
    val creditCmp = compare(s.creditMinor, y.creditMinor, positiveIsGood = false)
    val payCmp = compare(d.todayPayments.totalMinor, d.yesterdayPayments.totalMinor)
    val profit = d.todayProfit

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Today's sales is the headline figure of the day: full width, with the cash / credit split underneath.
        PremiumCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(36.dp).clip(CircleShape).background(c.highlight.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
                    Icon(HisabIcons.Billing, null, tint = c.highlight, modifier = Modifier.size(20.dp))
                }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.card_todays_sales), style = HisabText.supporting, color = c.textSecondary)
                    Text(stringResource(R.string.count_bills, s.billCount), style = HisabText.metadata, color = c.textSecondary)
                }
                if (salesCmp.first != null) {
                    StatusChip(salesCmp.first!!, if (salesCmp.second == Color.Unspecified) c.textSecondary else salesCmp.second)
                }
            }
            Text(
                money(s.totalMinor).isolateLtr(),
                style = HisabText.dashboardBalance, color = c.textPrimary, maxLines = 1,
                modifier = Modifier.padding(top = 10.dp)
            )
        }
        PairRow(
            {
                MetricCard(
                    stringResource(R.string.card_cash_sales), money(s.cashMinor), HisabIcons.Cash, c.success,
                    Modifier.fillMaxHeight(), detail = stringResource(R.string.card_cash_detail),
                    comparison = cashCmp.first, comparisonColor = cashCmp.second
                )
            },
            {
                MetricCard(
                    stringResource(R.string.card_credit_sales), money(s.creditMinor), HisabIcons.Udhaar, c.accent,
                    Modifier.fillMaxHeight(), detail = stringResource(R.string.card_credit_detail),
                    comparison = creditCmp.first, comparisonColor = creditCmp.second
                )
            }
        )
        PairRow(
            {
                MetricCard(
                    stringResource(R.string.card_payments_received), money(d.todayPayments.totalMinor), HisabIcons.Payment, c.success,
                    Modifier.fillMaxHeight(),
                    detail = stringResource(R.string.count_payments, d.todayPayments.count),
                    comparison = payCmp.first, comparisonColor = payCmp.second
                )
            },
            {
                // Real recorded expenses of today. "Not tracked yet" only while no expense record exists at all;
                // after that a day without expenses is an honest Rs. 0.
                val ex = d.todayExpenses
                MetricCard(
                    stringResource(R.string.card_expenses),
                    if (ex.tracked) money(ex.totalMinor) else stringResource(R.string.not_tracked_yet),
                    HisabIcons.Expense, c.textSecondary,
                    Modifier.fillMaxHeight().clickable(onClick = onOpenExpenses),
                    detail = if (ex.tracked) stringResource(R.string.expense_count_line, ex.activeCount) else stringResource(R.string.card_expenses_detail),
                    valueIsText = !ex.tracked
                )
            }
        )
        run {
            val incomplete = profit.status == ProfitStatus.IncompleteCost
            MetricCard(
                stringResource(R.string.card_gross_profit),
                if (incomplete) stringResource(R.string.incomplete_cost_data) else money(profit.grossProfitMinor ?: 0),
                HisabIcons.Profit, c.highlight, Modifier.fillMaxWidth(),
                detail = if (incomplete) stringResource(R.string.lines_without_cost, profit.linesWithoutCost)
                else stringResource(R.string.card_profit_detail),
                valueIsText = incomplete
            )
        }
        Text(stringResource(R.string.home_today_note), style = HisabText.metadata, color = c.textSecondary)
    }
}

@Composable
private fun PairRow(left: @Composable () -> Unit, right: @Composable () -> Unit) {
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.weight(1f).fillMaxHeight()) { left() }
        Box(Modifier.weight(1f).fillMaxHeight()) { right() }
    }
}

@Composable
private fun QuickActions(a: HomeActions, onReceivePayment: () -> Unit) {
    val c = HisabTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            ActionTile(stringResource(R.string.qa_new_udhaar), HisabIcons.Udhaar, c.accent, a.onNewUdhaar, Modifier.weight(1f).fillMaxHeight())
            ActionTile(stringResource(R.string.qa_new_cash_sale), HisabIcons.Cash, c.highlight, a.onNewCashSale, Modifier.weight(1f).fillMaxHeight())
            ActionTile(stringResource(R.string.qa_receive_payment), HisabIcons.Payment, c.success, onReceivePayment, Modifier.weight(1f).fillMaxHeight())
        }
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            ActionTile(stringResource(R.string.qa_add_customer), HisabIcons.Customers, c.textSecondary, a.onAddCustomer, Modifier.weight(1f).fillMaxHeight())
            ActionTile(stringResource(R.string.qa_add_product), HisabIcons.Product, c.textSecondary, a.onAddProduct, Modifier.weight(1f).fillMaxHeight())
            ActionTile(stringResource(R.string.expenses_title), HisabIcons.Expense, c.textSecondary, a.onOpenExpenses, Modifier.weight(1f).fillMaxHeight())
        }
    }
}

/** Icon above a short label: big enough to hit at the counter, and the three columns stay equal in height. */
@Composable
private fun ActionTile(label: String, icon: ImageVector, tint: Color, onClick: () -> Unit, modifier: Modifier) {
    val c = HisabTheme.colors
    PremiumCard(modifier = modifier, onClick = onClick) {
        Column(
            Modifier.fillMaxWidth().heightIn(min = 76.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(Modifier.size(42.dp).clip(CircleShape).background(tint.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
                Icon(icon, null, tint = tint, modifier = Modifier.size(22.dp))
            }
            Text(
                label,
                style = HisabText.metadata.copy(fontWeight = FontWeight.SemiBold),
                color = c.textPrimary, maxLines = 3, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun StockAlertRow(item: StockItem, onClick: () -> Unit) {
    val c = HisabTheme.colors
    val out = item.status == StockStatus.Out
    val tint = if (out) c.danger else c.warning
    PremiumCard(onClick = onClick) {
        Row(Modifier.fillMaxWidth().heightIn(min = 52.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(36.dp).clip(CircleShape).background(tint.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
                Icon(HisabIcons.Warning, null, tint = tint, modifier = Modifier.size(18.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(item.product.name, style = HisabText.body.copy(fontWeight = FontWeight.SemiBold), color = c.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    stringResource(
                        R.string.home_stock_line,
                        Quantity.formatMilli(item.levelMilli).isolateLtr(), unitDisplayName(item.unit),
                        Quantity.formatMilli(item.product.minStockMilli).isolateLtr()
                    ),
                    style = HisabText.metadata, color = c.textSecondary
                )
            }
            StatusChip(
                stringResource(if (out) R.string.stock_out else R.string.stock_low), tint,
                icon = if (out) HisabIcons.Error else HisabIcons.Warning
            )
        }
    }
}

/** Card-sized empty state for use inside a scrolling list (the full-screen EmptyState cannot sit in a LazyColumn). */
@Composable
fun InlineEmpty(title: String, body: String, actionText: String?, onAction: (() -> Unit)?) {
    val c = HisabTheme.colors
    PremiumCard {
        Text(title, style = HisabText.body.copy(fontWeight = FontWeight.SemiBold), color = c.textPrimary)
        Text(body, style = HisabText.supporting, color = c.textSecondary, modifier = Modifier.padding(top = 4.dp))
        if (actionText != null && onAction != null) {
            PrimaryActionButton(actionText, onAction, Modifier.fillMaxWidth().padding(top = 14.dp))
        }
    }
}

@Composable
private fun OwingCustomerPicker(
    viewModel: HomeViewModel,
    currency: Currency,
    onPick: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    val c = HisabTheme.colors
    var query by remember { mutableStateOf("") }
    val list by remember(query) { viewModel.owingCustomers(query) }.collectAsState(initial = emptyList())
    HisabDialog(
        title = stringResource(R.string.qa_receive_payment),
        onDismissRequest = onDismiss,
        dismissText = stringResource(R.string.cancel),
        onDismiss = onDismiss,
        icon = HisabIcons.Payment
    ) {
        SearchField(query, { query = it }, stringResource(R.string.search_customers_hint))
        if (list.isEmpty()) {
            Text(
                stringResource(R.string.pick_owing_none), style = HisabText.body, color = c.textSecondary,
                modifier = Modifier.padding(top = 16.dp)
            )
        } else {
            LazyColumn(Modifier.heightIn(max = 320.dp).padding(top = 8.dp)) {
                items(list, key = { it.customer.id }) { s ->
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 56.dp).clip(RoundedCornerShape(12.dp))
                            .clickable { onPick(s.customer.id) }.padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        InitialsAvatar(s.customer.name, size = 36.dp)
                        Spacer(Modifier.width(10.dp))
                        Text(s.customer.name, style = HisabText.body, color = c.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                        Text(Money.format(s.balanceMinor, currency).isolateLtr(), style = HisabText.money, color = c.accent)
                    }
                }
            }
        }
    }
=======
<<<<<<< HEAD
import androidx.compose.ui.text.style.TextAlign
import com.hisabbook.app.ui.components.StatusChip
import com.hisabbook.app.ui.components.HisabDialog

/** Where every dashboard control goes. All of them are existing, working destinations. */
data class HomeActions(
    val onNewUdhaar: () -> Unit,
    val onNewCashSale: () -> Unit,
    val onReceivePayment: (customerId: Long) -> Unit,
    val onAddCustomer: () -> Unit,
    val onAddProduct: () -> Unit,
    val onOpenCustomers: () -> Unit,
    val onOpenCustomer: (Long) -> Unit,
    val onOpenTransactions: () -> Unit,
    val onOpenSale: (Long) -> Unit,
    val onOpenStock: (Long) -> Unit,
    val onOpenInventory: () -> Unit,
    val onOpenExpenses: () -> Unit,
    val onOpenSettings: () -> Unit
)

@Composable
fun HomeScreen(actions: HomeActions, viewModel: HomeViewModel = hiltViewModel()) {
    val ui by viewModel.ui.collectAsStateWithLifecycle()
    val currency by viewModel.currency.collectAsStateWithLifecycle()
    val c = HisabTheme.colors
    var pickingCustomer by remember { mutableStateOf(false) }

    Box(Modifier.fillMaxSize().background(c.background)) {
        val data = ui.data
        if (!ui.loaded || data == null) {
            LoadingState()
        } else {
            DashboardContent(data, currency, actions, onReceivePayment = { pickingCustomer = true })
        }
    }

    if (pickingCustomer) {
        OwingCustomerPicker(
            viewModel = viewModel,
            currency = currency,
            onPick = { pickingCustomer = false; actions.onReceivePayment(it) },
            onDismiss = { pickingCustomer = false }
        )
    }
}

@Composable
private fun DashboardContent(
    d: DashboardData,
    currency: Currency,
    a: HomeActions,
    onReceivePayment: () -> Unit
) {
    val locale = LocalConfiguration.current.locales[0]
    val c = HisabTheme.colors
    val now = System.currentTimeMillis()
    LazyColumn(
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // ---- 3.1 Header -----------------------------------------------------------------------------------
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f).padding(end = 12.dp)) {
                    Text(
                        formatLongDate(now, locale),
                        style = HisabText.supporting, color = c.highlight, maxLines = 1
                    )
                    Text(
                        stringResource(
                            when (GreetingMath.at(now, java.time.ZoneId.systemDefault())) {
                                Greeting.Morning -> R.string.greeting_morning
                                Greeting.Afternoon -> R.string.greeting_afternoon
                                Greeting.Evening -> R.string.greeting_evening
                                Greeting.Late -> R.string.greeting_late
                            }
                        ),
                        style = HisabText.screenTitle, color = c.textPrimary, modifier = Modifier.padding(top = 2.dp)
                    )
                    Text(
                        stringResource(R.string.home_welcome, d.shopName ?: stringResource(R.string.app_name)),
                        style = HisabText.body, color = c.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                }
                IconCircleButton(
                    icon = HisabIcons.Settings,
                    contentDescription = stringResource(R.string.settings_title),
                    onClick = a.onOpenSettings
                )
            }
        }

        // ---- 3.2 Outstanding ------------------------------------------------------------------------------
        item { OutstandingCard(d, currency, a) }

        // ---- 3.3 Quick actions ----------------------------------------------------------------------------
        item { SectionHeader(stringResource(R.string.home_quick_actions)) }
        item { QuickActions(a, onReceivePayment) }

        // ---- 3.4 Today ------------------------------------------------------------------------------------
        item { SectionHeader(stringResource(R.string.home_today_title)) }
        item { TodayCards(d, currency, a.onOpenExpenses) }

        // ---- 3.5 Recent transactions ----------------------------------------------------------------------
        item {
            SectionHeader(
                stringResource(R.string.home_recent_title),
                actionText = if (d.recent.isNotEmpty()) stringResource(R.string.view_all) else null,
                onAction = a.onOpenTransactions
            )
        }
        if (d.recent.isEmpty()) {
            item {
                InlineEmpty(
                    title = stringResource(R.string.home_no_sales_title),
                    body = stringResource(R.string.home_no_sales_body),
                    actionText = stringResource(R.string.home_new_sale),
                    onAction = a.onNewCashSale
                )
            }
        } else {
            items(d.recent, key = { it.kind.name + it.refId }) { row ->
                TransactionItem(row, currency, locale, onClick = { openTransaction(row, a) })
            }
        }

        // ---- 3.6 Highest outstanding ----------------------------------------------------------------------
        item {
            SectionHeader(
                stringResource(R.string.home_top_outstanding),
                actionText = if (d.topOutstanding.isNotEmpty()) stringResource(R.string.view_all) else null,
                onAction = a.onOpenCustomers
            )
        }
        when {
            d.customerCount == 0 -> item {
                InlineEmpty(
                    title = stringResource(R.string.home_no_customers_title),
                    body = stringResource(R.string.home_no_customers_body),
                    actionText = stringResource(R.string.qa_add_customer),
                    onAction = a.onAddCustomer
                )
            }
            d.topOutstanding.isEmpty() -> item {
                PremiumCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(HisabIcons.Success, null, tint = c.success, modifier = Modifier.size(24.dp))
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(stringResource(R.string.home_zero_outstanding_title), style = HisabText.body.copy(fontWeight = FontWeight.SemiBold), color = c.success)
                            Text(stringResource(R.string.home_zero_outstanding_body), style = HisabText.supporting, color = c.textSecondary)
                        }
                    }
                }
            }
            else -> items(d.topOutstanding, key = { "o" + it.customerId }) { cust ->
                PremiumCard(onClick = { a.onOpenCustomer(cust.customerId) }) {
                    Row(Modifier.fillMaxWidth().heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
                        InitialsAvatar(cust.name, size = 44.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(cust.name, style = HisabText.body.copy(fontWeight = FontWeight.SemiBold), color = c.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            if (!cust.phone.isNullOrBlank()) {
                                Text(cust.phone.isolateLtr(), style = HisabText.supporting, color = c.textSecondary, maxLines = 1)
                            }
                            Text(
                                lastUdhaarText(cust.lastUdhaarTime, cust.balanceMinor, locale),
                                style = HisabText.metadata, color = c.textSecondary, maxLines = 1
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(
                            Money.format(cust.balanceMinor, currency).isolateLtr(),
                            style = HisabText.money.copy(fontWeight = FontWeight.Bold), color = c.accent, maxLines = 1
                        )
                    }
                }
            }
        }

        // ---- 3.7 Low stock --------------------------------------------------------------------------------
        item {
            SectionHeader(
                stringResource(R.string.home_low_stock_title),
                actionText = if (d.trackedProducts > 0) stringResource(R.string.view_all) else null,
                onAction = a.onOpenInventory
            )
        }
        when {
            d.trackedProducts == 0 -> item {
                InlineEmpty(
                    title = stringResource(R.string.home_no_tracking_title),
                    body = stringResource(R.string.home_no_tracking_body),
                    actionText = stringResource(R.string.qa_add_product),
                    onAction = a.onAddProduct
                )
            }
            d.stockAlerts.isEmpty() -> item {
                PremiumCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(HisabIcons.Success, null, tint = c.success, modifier = Modifier.size(24.dp))
                        Spacer(Modifier.width(10.dp))
                        Text(stringResource(R.string.home_stock_ok), style = HisabText.body, color = c.textPrimary)
                    }
                }
            }
            else -> {
                items(d.stockAlerts, key = { "s" + it.product.id }) { item -> StockAlertRow(item) { a.onOpenStock(item.product.id) } }
                if (d.stockAlertCount > d.stockAlerts.size) {
                    item {
                        Text(
                            stringResource(R.string.home_more_alerts, d.stockAlertCount - d.stockAlerts.size),
                            style = HisabText.supporting, color = c.textSecondary
                        )
                    }
                }
            }
        }
    }
}

private fun openTransaction(row: TransactionRow, a: HomeActions) {
    when (row.kind) {
        TransactionKind.Sale -> a.onOpenSale(row.refId)
        // A payment or adjustment has no detail screen of its own; its customer's ledger is the existing detail.
        else -> row.customerId?.let(a.onOpenCustomer)
    }
}

@Composable
private fun lastUdhaarText(time: Long?, balanceMinor: Long, locale: java.util.Locale): String =
    // Everyone listed here owes money (balance > 0), so a missing sale date means an opening balance or adjustment.
    if (time == null) stringResource(if (balanceMinor > 0L) R.string.last_udhaar_from_balance else R.string.no_udhaar_yet)
    else stringResource(R.string.last_udhaar_on, dateOrUnavailable(time, locale))

@Composable
private fun OutstandingCard(d: DashboardData, currency: Currency, a: HomeActions) {
    val c = HisabTheme.colors
    val shape = RoundedCornerShape(HisabRadius.balanceCard)
    val brush = Brush.linearGradient(
        listOf(c.accent.copy(alpha = if (c.isDark) 0.30f else 0.16f), c.surface, c.elevated.copy(alpha = 0.6f))
    )
    Column(
        Modifier.fillMaxWidth().clip(shape).background(brush).padding(20.dp)
    ) {
        Text(stringResource(R.string.home_outstanding_title), style = HisabText.supporting, color = c.textSecondary)
        Text(
            Money.format(d.outstanding.totalMinor, currency).isolateLtr(),
            style = HisabText.dashboardBalance, color = c.textPrimary, maxLines = 1,
            modifier = Modifier.padding(top = 4.dp)
        )
        if (d.outstanding.totalMinor > 0) {
            Text(
                stringResource(R.string.home_customers_owing, d.outstanding.customersWithBalance),
                style = HisabText.supporting, color = c.highlight, modifier = Modifier.padding(top = 4.dp)
            )
        } else {
            Text(
                stringResource(if (d.customerCount == 0) R.string.home_no_customers_short else R.string.home_zero_outstanding_title),
                style = HisabText.supporting, color = c.success, modifier = Modifier.padding(top = 4.dp)
            )
        }
        SecondaryActionButton(
            stringResource(R.string.home_view_details), a.onOpenCustomers,
            Modifier.fillMaxWidth().padding(top = 14.dp)
        )
    }
}

@Composable
private fun TodayCards(d: DashboardData, currency: Currency, onOpenExpenses: () -> Unit) {
    val c = HisabTheme.colors
    fun money(v: Long) = Money.format(v, currency)

    @Composable
    fun compare(current: Long, previous: Long, positiveIsGood: Boolean = true): Pair<String?, Color> {
        val pct = ReportMath.percentChange(current, previous) ?: return null to Color.Unspecified
        val text = stringResource(R.string.home_vs_yesterday, (if (pct > 0) "+" else "") + pct)
        val color = when {
            pct == 0 || !positiveIsGood -> c.textSecondary
            pct > 0 -> c.success
            else -> c.danger
        }
        return text to color
    }

    val s = d.todaySales
    val y = d.yesterdaySales
    val salesCmp = compare(s.totalMinor, y.totalMinor)
    val cashCmp = compare(s.cashMinor, y.cashMinor)
    val creditCmp = compare(s.creditMinor, y.creditMinor, positiveIsGood = false)
    val payCmp = compare(d.todayPayments.totalMinor, d.yesterdayPayments.totalMinor)
    val profit = d.todayProfit

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Today's sales is the headline figure of the day: full width, with the cash / credit split underneath.
        PremiumCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(36.dp).clip(CircleShape).background(c.highlight.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
                    Icon(HisabIcons.Billing, null, tint = c.highlight, modifier = Modifier.size(20.dp))
                }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.card_todays_sales), style = HisabText.supporting, color = c.textSecondary)
                    Text(stringResource(R.string.count_bills, s.billCount), style = HisabText.metadata, color = c.textSecondary)
                }
                if (salesCmp.first != null) {
                    StatusChip(salesCmp.first!!, if (salesCmp.second == Color.Unspecified) c.textSecondary else salesCmp.second)
                }
            }
            Text(
                money(s.totalMinor).isolateLtr(),
                style = HisabText.dashboardBalance, color = c.textPrimary, maxLines = 1,
                modifier = Modifier.padding(top = 10.dp)
            )
        }
        PairRow(
            {
                MetricCard(
                    stringResource(R.string.card_cash_sales), money(s.cashMinor), HisabIcons.Cash, c.success,
                    Modifier.fillMaxHeight(), detail = stringResource(R.string.card_cash_detail),
                    comparison = cashCmp.first, comparisonColor = cashCmp.second
                )
            },
            {
                MetricCard(
                    stringResource(R.string.card_credit_sales), money(s.creditMinor), HisabIcons.Udhaar, c.accent,
                    Modifier.fillMaxHeight(), detail = stringResource(R.string.card_credit_detail),
                    comparison = creditCmp.first, comparisonColor = creditCmp.second
                )
            }
        )
        PairRow(
            {
                MetricCard(
                    stringResource(R.string.card_payments_received), money(d.todayPayments.totalMinor), HisabIcons.Payment, c.success,
                    Modifier.fillMaxHeight(),
                    detail = stringResource(R.string.count_payments, d.todayPayments.count),
                    comparison = payCmp.first, comparisonColor = payCmp.second
                )
            },
            {
                // Real recorded expenses of today. "Not tracked yet" only while no expense record exists at all;
                // after that a day without expenses is an honest Rs. 0.
                val ex = d.todayExpenses
                MetricCard(
                    stringResource(R.string.card_expenses),
                    if (ex.tracked) money(ex.totalMinor) else stringResource(R.string.not_tracked_yet),
                    HisabIcons.Expense, c.textSecondary,
                    Modifier.fillMaxHeight().clickable(onClick = onOpenExpenses),
                    detail = if (ex.tracked) stringResource(R.string.expense_count_line, ex.activeCount) else stringResource(R.string.card_expenses_detail),
                    valueIsText = !ex.tracked
                )
            }
        )
        run {
            val incomplete = profit.status == ProfitStatus.IncompleteCost
            MetricCard(
                stringResource(R.string.card_gross_profit),
                if (incomplete) stringResource(R.string.incomplete_cost_data) else money(profit.grossProfitMinor ?: 0),
                HisabIcons.Profit, c.highlight, Modifier.fillMaxWidth(),
                detail = if (incomplete) stringResource(R.string.lines_without_cost, profit.linesWithoutCost)
                else stringResource(R.string.card_profit_detail),
                valueIsText = incomplete
            )
        }
        Text(stringResource(R.string.home_today_note), style = HisabText.metadata, color = c.textSecondary)
    }
}

@Composable
private fun PairRow(left: @Composable () -> Unit, right: @Composable () -> Unit) {
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.weight(1f).fillMaxHeight()) { left() }
        Box(Modifier.weight(1f).fillMaxHeight()) { right() }
    }
}

@Composable
private fun QuickActions(a: HomeActions, onReceivePayment: () -> Unit) {
    val c = HisabTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            ActionTile(stringResource(R.string.qa_new_udhaar), HisabIcons.Udhaar, c.accent, a.onNewUdhaar, Modifier.weight(1f).fillMaxHeight())
            ActionTile(stringResource(R.string.qa_new_cash_sale), HisabIcons.Cash, c.highlight, a.onNewCashSale, Modifier.weight(1f).fillMaxHeight())
            ActionTile(stringResource(R.string.qa_receive_payment), HisabIcons.Payment, c.success, onReceivePayment, Modifier.weight(1f).fillMaxHeight())
        }
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            ActionTile(stringResource(R.string.qa_add_customer), HisabIcons.Customers, c.textSecondary, a.onAddCustomer, Modifier.weight(1f).fillMaxHeight())
            ActionTile(stringResource(R.string.qa_add_product), HisabIcons.Product, c.textSecondary, a.onAddProduct, Modifier.weight(1f).fillMaxHeight())
            ActionTile(stringResource(R.string.expenses_title), HisabIcons.Expense, c.textSecondary, a.onOpenExpenses, Modifier.weight(1f).fillMaxHeight())
        }
    }
}

/** Icon above a short label: big enough to hit at the counter, and the three columns stay equal in height. */
@Composable
private fun ActionTile(label: String, icon: ImageVector, tint: Color, onClick: () -> Unit, modifier: Modifier) {
    val c = HisabTheme.colors
    PremiumCard(modifier = modifier, onClick = onClick) {
        Column(
            Modifier.fillMaxWidth().heightIn(min = 76.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(Modifier.size(42.dp).clip(CircleShape).background(tint.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
                Icon(icon, null, tint = tint, modifier = Modifier.size(22.dp))
            }
            Text(
                label,
                style = HisabText.metadata.copy(fontWeight = FontWeight.SemiBold),
                color = c.textPrimary, maxLines = 3, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun StockAlertRow(item: StockItem, onClick: () -> Unit) {
    val c = HisabTheme.colors
    val out = item.status == StockStatus.Out
    val tint = if (out) c.danger else c.warning
    PremiumCard(onClick = onClick) {
        Row(Modifier.fillMaxWidth().heightIn(min = 52.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(36.dp).clip(CircleShape).background(tint.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
                Icon(HisabIcons.Warning, null, tint = tint, modifier = Modifier.size(18.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(item.product.name, style = HisabText.body.copy(fontWeight = FontWeight.SemiBold), color = c.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    stringResource(
                        R.string.home_stock_line,
                        Quantity.formatMilli(item.levelMilli).isolateLtr(), unitDisplayName(item.unit),
                        Quantity.formatMilli(item.product.minStockMilli).isolateLtr()
                    ),
                    style = HisabText.metadata, color = c.textSecondary
                )
            }
            StatusChip(
                stringResource(if (out) R.string.stock_out else R.string.stock_low), tint,
                icon = if (out) HisabIcons.Error else HisabIcons.Warning
            )
        }
    }
}

/** Card-sized empty state for use inside a scrolling list (the full-screen EmptyState cannot sit in a LazyColumn). */
@Composable
fun InlineEmpty(title: String, body: String, actionText: String?, onAction: (() -> Unit)?) {
    val c = HisabTheme.colors
    PremiumCard {
        Text(title, style = HisabText.body.copy(fontWeight = FontWeight.SemiBold), color = c.textPrimary)
        Text(body, style = HisabText.supporting, color = c.textSecondary, modifier = Modifier.padding(top = 4.dp))
        if (actionText != null && onAction != null) {
            PrimaryActionButton(actionText, onAction, Modifier.fillMaxWidth().padding(top = 14.dp))
        }
    }
}

@Composable
private fun OwingCustomerPicker(
    viewModel: HomeViewModel,
    currency: Currency,
    onPick: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    val c = HisabTheme.colors
    var query by remember { mutableStateOf("") }
    val list by remember(query) { viewModel.owingCustomers(query) }.collectAsState(initial = emptyList())
    HisabDialog(
        title = stringResource(R.string.qa_receive_payment),
        onDismissRequest = onDismiss,
        dismissText = stringResource(R.string.cancel),
        onDismiss = onDismiss,
        icon = HisabIcons.Payment
    ) {
        SearchField(query, { query = it }, stringResource(R.string.search_customers_hint))
        if (list.isEmpty()) {
            Text(
                stringResource(R.string.pick_owing_none), style = HisabText.body, color = c.textSecondary,
                modifier = Modifier.padding(top = 16.dp)
            )
        } else {
            LazyColumn(Modifier.heightIn(max = 320.dp).padding(top = 8.dp)) {
                items(list, key = { it.customer.id }) { s ->
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 56.dp).clip(RoundedCornerShape(12.dp))
                            .clickable { onPick(s.customer.id) }.padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        InitialsAvatar(s.customer.name, size = 36.dp)
                        Spacer(Modifier.width(10.dp))
                        Text(s.customer.name, style = HisabText.body, color = c.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                        Text(Money.format(s.balanceMinor, currency).isolateLtr(), style = HisabText.money, color = c.accent)
                    }
                }
            }
        }
    }
=======

/** Where every dashboard control goes. All of them are existing, working destinations. */
data class HomeActions(
    val onNewUdhaar: () -> Unit,
    val onNewCashSale: () -> Unit,
    val onReceivePayment: (customerId: Long) -> Unit,
    val onAddCustomer: () -> Unit,
    val onAddProduct: () -> Unit,
    val onOpenCustomers: () -> Unit,
    val onOpenCustomer: (Long) -> Unit,
    val onOpenTransactions: () -> Unit,
    val onOpenSale: (Long) -> Unit,
    val onOpenStock: (Long) -> Unit,
    val onOpenInventory: () -> Unit,
    val onOpenExpenses: () -> Unit,
    val onOpenSettings: () -> Unit
)

@Composable
fun HomeScreen(actions: HomeActions, viewModel: HomeViewModel = hiltViewModel()) {
    val ui by viewModel.ui.collectAsStateWithLifecycle()
    val currency by viewModel.currency.collectAsStateWithLifecycle()
    val c = HisabTheme.colors
    var pickingCustomer by remember { mutableStateOf(false) }

    Box(Modifier.fillMaxSize().background(c.background)) {
        val data = ui.data
        if (!ui.loaded || data == null) {
            LoadingState()
        } else {
            DashboardContent(data, currency, actions, onReceivePayment = { pickingCustomer = true })
        }
    }

    if (pickingCustomer) {
        OwingCustomerPicker(
            viewModel = viewModel,
            currency = currency,
            onPick = { pickingCustomer = false; actions.onReceivePayment(it) },
            onDismiss = { pickingCustomer = false }
        )
    }
}

@Composable
private fun DashboardContent(
    d: DashboardData,
    currency: Currency,
    a: HomeActions,
    onReceivePayment: () -> Unit
) {
    val locale = LocalConfiguration.current.locales[0]
    val c = HisabTheme.colors
    val now = System.currentTimeMillis()
    LazyColumn(
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // ---- 3.1 Header -----------------------------------------------------------------------------------
        item {
            Row(verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f).padding(end = 12.dp)) {
                Text(
                    stringResource(
                        when (GreetingMath.at(now, java.time.ZoneId.systemDefault())) {
                            Greeting.Morning -> R.string.greeting_morning
                            Greeting.Afternoon -> R.string.greeting_afternoon
                            Greeting.Evening -> R.string.greeting_evening
                            Greeting.Late -> R.string.greeting_late
                        }
                    ),
                    style = HisabText.screenTitle, color = c.textPrimary
                )
                Text(
                    stringResource(R.string.home_welcome, d.shopName ?: stringResource(R.string.app_name)),
                    style = HisabText.body, color = c.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis
                )
                Text(formatLongDate(now, locale), style = HisabText.supporting, color = c.highlight)
            }
            IconCircleButton(
                icon = HisabIcons.Settings,
                contentDescription = stringResource(R.string.settings_title),
                onClick = a.onOpenSettings
            )
            }
        }

        // ---- 3.2 Outstanding ------------------------------------------------------------------------------
        item { OutstandingCard(d, currency, a) }

        // ---- 3.3 Today ------------------------------------------------------------------------------------
        item { SectionHeader(stringResource(R.string.home_today_title)) }
        item { TodayCards(d, currency, a.onOpenExpenses) }

        // ---- 3.4 Quick actions ----------------------------------------------------------------------------
        item { SectionHeader(stringResource(R.string.home_quick_actions)) }
        item { QuickActions(a, onReceivePayment) }

        // ---- 3.5 Recent transactions ----------------------------------------------------------------------
        item {
            SectionHeader(
                stringResource(R.string.home_recent_title),
                actionText = if (d.recent.isNotEmpty()) stringResource(R.string.view_all) else null,
                onAction = a.onOpenTransactions
            )
        }
        if (d.recent.isEmpty()) {
            item {
                InlineEmpty(
                    title = stringResource(R.string.home_no_sales_title),
                    body = stringResource(R.string.home_no_sales_body),
                    actionText = stringResource(R.string.home_new_sale),
                    onAction = a.onNewCashSale
                )
            }
        } else {
            items(d.recent, key = { it.kind.name + it.refId }) { row ->
                TransactionItem(row, currency, locale, onClick = { openTransaction(row, a) })
            }
        }

        // ---- 3.6 Highest outstanding ----------------------------------------------------------------------
        item {
            SectionHeader(
                stringResource(R.string.home_top_outstanding),
                actionText = if (d.topOutstanding.isNotEmpty()) stringResource(R.string.view_all) else null,
                onAction = a.onOpenCustomers
            )
        }
        when {
            d.customerCount == 0 -> item {
                InlineEmpty(
                    title = stringResource(R.string.home_no_customers_title),
                    body = stringResource(R.string.home_no_customers_body),
                    actionText = stringResource(R.string.qa_add_customer),
                    onAction = a.onAddCustomer
                )
            }
            d.topOutstanding.isEmpty() -> item {
                PremiumCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(HisabIcons.Success, null, tint = c.success, modifier = Modifier.size(24.dp))
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(stringResource(R.string.home_zero_outstanding_title), style = HisabText.body.copy(fontWeight = FontWeight.SemiBold), color = c.success)
                            Text(stringResource(R.string.home_zero_outstanding_body), style = HisabText.supporting, color = c.textSecondary)
                        }
                    }
                }
            }
            else -> items(d.topOutstanding, key = { "o" + it.customerId }) { cust ->
                PremiumCard(onClick = { a.onOpenCustomer(cust.customerId) }) {
                    Row(Modifier.fillMaxWidth().heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
                        InitialsAvatar(cust.name, size = 44.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(cust.name, style = HisabText.body.copy(fontWeight = FontWeight.SemiBold), color = c.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            if (!cust.phone.isNullOrBlank()) {
                                Text(cust.phone.isolateLtr(), style = HisabText.supporting, color = c.textSecondary, maxLines = 1)
                            }
                            Text(
                                lastUdhaarText(cust.lastUdhaarTime, cust.balanceMinor, locale),
                                style = HisabText.metadata, color = c.textSecondary, maxLines = 1
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(
                            Money.format(cust.balanceMinor, currency).isolateLtr(),
                            style = HisabText.money.copy(fontWeight = FontWeight.Bold), color = c.accent, maxLines = 1
                        )
                    }
                }
            }
        }

        // ---- 3.7 Low stock --------------------------------------------------------------------------------
        item {
            SectionHeader(
                stringResource(R.string.home_low_stock_title),
                actionText = if (d.trackedProducts > 0) stringResource(R.string.view_all) else null,
                onAction = a.onOpenInventory
            )
        }
        when {
            d.trackedProducts == 0 -> item {
                InlineEmpty(
                    title = stringResource(R.string.home_no_tracking_title),
                    body = stringResource(R.string.home_no_tracking_body),
                    actionText = stringResource(R.string.qa_add_product),
                    onAction = a.onAddProduct
                )
            }
            d.stockAlerts.isEmpty() -> item {
                PremiumCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(HisabIcons.Success, null, tint = c.success, modifier = Modifier.size(24.dp))
                        Spacer(Modifier.width(10.dp))
                        Text(stringResource(R.string.home_stock_ok), style = HisabText.body, color = c.textPrimary)
                    }
                }
            }
            else -> {
                items(d.stockAlerts, key = { "s" + it.product.id }) { item -> StockAlertRow(item) { a.onOpenStock(item.product.id) } }
                if (d.stockAlertCount > d.stockAlerts.size) {
                    item {
                        Text(
                            stringResource(R.string.home_more_alerts, d.stockAlertCount - d.stockAlerts.size),
                            style = HisabText.supporting, color = c.textSecondary
                        )
                    }
                }
            }
        }
    }
}

private fun openTransaction(row: TransactionRow, a: HomeActions) {
    when (row.kind) {
        TransactionKind.Sale -> a.onOpenSale(row.refId)
        // A payment or adjustment has no detail screen of its own; its customer's ledger is the existing detail.
        else -> row.customerId?.let(a.onOpenCustomer)
    }
}

@Composable
private fun lastUdhaarText(time: Long?, balanceMinor: Long, locale: java.util.Locale): String =
    // Everyone listed here owes money (balance > 0), so a missing sale date means an opening balance or adjustment.
    if (time == null) stringResource(if (balanceMinor > 0L) R.string.last_udhaar_from_balance else R.string.no_udhaar_yet)
    else stringResource(R.string.last_udhaar_on, dateOrUnavailable(time, locale))

@Composable
private fun OutstandingCard(d: DashboardData, currency: Currency, a: HomeActions) {
    val c = HisabTheme.colors
    val shape = RoundedCornerShape(HisabRadius.balanceCard)
    val brush = Brush.linearGradient(
        listOf(c.accent.copy(alpha = if (c.isDark) 0.30f else 0.16f), c.surface, c.elevated.copy(alpha = 0.6f))
    )
    Column(
        Modifier.fillMaxWidth().clip(shape).background(brush).padding(20.dp)
    ) {
        Text(stringResource(R.string.home_outstanding_title), style = HisabText.supporting, color = c.textSecondary)
        Text(
            Money.format(d.outstanding.totalMinor, currency).isolateLtr(),
            style = HisabText.dashboardBalance, color = c.textPrimary, maxLines = 1,
            modifier = Modifier.padding(top = 4.dp)
        )
        if (d.outstanding.totalMinor > 0) {
            Text(
                stringResource(R.string.home_customers_owing, d.outstanding.customersWithBalance),
                style = HisabText.supporting, color = c.highlight, modifier = Modifier.padding(top = 4.dp)
            )
        } else {
            Text(
                stringResource(if (d.customerCount == 0) R.string.home_no_customers_short else R.string.home_zero_outstanding_title),
                style = HisabText.supporting, color = c.success, modifier = Modifier.padding(top = 4.dp)
            )
        }
        SecondaryActionButton(
            stringResource(R.string.home_view_details), a.onOpenCustomers,
            Modifier.fillMaxWidth().padding(top = 14.dp)
        )
    }
}

@Composable
private fun TodayCards(d: DashboardData, currency: Currency, onOpenExpenses: () -> Unit) {
    val c = HisabTheme.colors
    fun money(v: Long) = Money.format(v, currency)

    @Composable
    fun compare(current: Long, previous: Long, positiveIsGood: Boolean = true): Pair<String?, Color> {
        val pct = ReportMath.percentChange(current, previous) ?: return null to Color.Unspecified
        val text = stringResource(R.string.home_vs_yesterday, (if (pct > 0) "+" else "") + pct)
        val color = when {
            pct == 0 || !positiveIsGood -> c.textSecondary
            pct > 0 -> c.success
            else -> c.danger
        }
        return text to color
    }

    val s = d.todaySales
    val y = d.yesterdaySales
    val salesCmp = compare(s.totalMinor, y.totalMinor)
    val cashCmp = compare(s.cashMinor, y.cashMinor)
    val creditCmp = compare(s.creditMinor, y.creditMinor, positiveIsGood = false)
    val payCmp = compare(d.todayPayments.totalMinor, d.yesterdayPayments.totalMinor)
    val profit = d.todayProfit

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        PairRow(
            {
                MetricCard(
                    stringResource(R.string.card_todays_sales), money(s.totalMinor), HisabIcons.Billing, c.highlight,
                    Modifier.fillMaxHeight(),
                    detail = stringResource(R.string.count_bills, s.billCount), comparison = salesCmp.first, comparisonColor = salesCmp.second
                )
            },
            {
                MetricCard(
                    stringResource(R.string.card_cash_sales), money(s.cashMinor), HisabIcons.Cash, c.success,
                    Modifier.fillMaxHeight(), detail = stringResource(R.string.card_cash_detail),
                    comparison = cashCmp.first, comparisonColor = cashCmp.second
                )
            }
        )
        PairRow(
            {
                MetricCard(
                    stringResource(R.string.card_credit_sales), money(s.creditMinor), HisabIcons.Udhaar, c.accent,
                    Modifier.fillMaxHeight(), detail = stringResource(R.string.card_credit_detail),
                    comparison = creditCmp.first, comparisonColor = creditCmp.second
                )
            },
            {
                MetricCard(
                    stringResource(R.string.card_payments_received), money(d.todayPayments.totalMinor), HisabIcons.Payment, c.success,
                    Modifier.fillMaxHeight(),
                    detail = stringResource(R.string.count_payments, d.todayPayments.count),
                    comparison = payCmp.first, comparisonColor = payCmp.second
                )
            }
        )
        PairRow(
            {
                // Real recorded expenses of today. "Not tracked yet" only while no expense record exists at all;
                // after that a day without expenses is an honest Rs. 0.
                val ex = d.todayExpenses
                MetricCard(
                    stringResource(R.string.card_expenses),
                    if (ex.tracked) money(ex.totalMinor) else stringResource(R.string.not_tracked_yet),
                    HisabIcons.Expense, c.textSecondary,
                    Modifier.fillMaxHeight().clickable(onClick = onOpenExpenses),
                    detail = if (ex.tracked) stringResource(R.string.expense_count_line, ex.activeCount) else stringResource(R.string.card_expenses_detail),
                    valueIsText = !ex.tracked
                )
            },
            {
                val incomplete = profit.status == ProfitStatus.IncompleteCost
                MetricCard(
                    stringResource(R.string.card_gross_profit),
                    if (incomplete) stringResource(R.string.incomplete_cost_data) else money(profit.grossProfitMinor ?: 0),
                    HisabIcons.Profit, c.highlight, Modifier.fillMaxHeight(),
                    detail = if (incomplete) stringResource(R.string.lines_without_cost, profit.linesWithoutCost)
                    else stringResource(R.string.card_profit_detail),
                    valueIsText = incomplete
                )
            }
        )
        Text(stringResource(R.string.home_today_note), style = HisabText.metadata, color = c.textSecondary)
    }
}

@Composable
private fun PairRow(left: @Composable () -> Unit, right: @Composable () -> Unit) {
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.weight(1f).fillMaxHeight()) { left() }
        Box(Modifier.weight(1f).fillMaxHeight()) { right() }
    }
}

@Composable
private fun QuickActions(a: HomeActions, onReceivePayment: () -> Unit) {
    val c = HisabTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            ActionTile(stringResource(R.string.qa_new_udhaar), HisabIcons.Udhaar, c.accent, a.onNewUdhaar, Modifier.weight(1f))
            ActionTile(stringResource(R.string.qa_new_cash_sale), HisabIcons.Cash, c.highlight, a.onNewCashSale, Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            ActionTile(stringResource(R.string.qa_receive_payment), HisabIcons.Payment, c.success, onReceivePayment, Modifier.weight(1f))
            ActionTile(stringResource(R.string.qa_add_customer), HisabIcons.Customers, c.textSecondary, a.onAddCustomer, Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            ActionTile(stringResource(R.string.qa_add_product), HisabIcons.Product, c.textSecondary, a.onAddProduct, Modifier.weight(1f))
            Spacer(Modifier.weight(1f))
        }
    }
}

@Composable
private fun ActionTile(label: String, icon: ImageVector, tint: Color, onClick: () -> Unit, modifier: Modifier) {
    val c = HisabTheme.colors
    PremiumCard(modifier = modifier, onClick = onClick) {
        Row(Modifier.heightIn(min = 40.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(34.dp).clip(CircleShape).background(tint.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
                Icon(icon, null, tint = tint, modifier = Modifier.size(18.dp))
            }
            Spacer(Modifier.width(10.dp))
            Text(label, style = HisabText.supporting.copy(fontWeight = FontWeight.SemiBold), color = c.textPrimary, maxLines = 2)
        }
    }
}

@Composable
private fun StockAlertRow(item: StockItem, onClick: () -> Unit) {
    val c = HisabTheme.colors
    val out = item.status == StockStatus.Out
    val tint = if (out) c.danger else c.warning
    PremiumCard(onClick = onClick) {
        Row(Modifier.fillMaxWidth().heightIn(min = 52.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(36.dp).clip(CircleShape).background(tint.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
                Icon(HisabIcons.Warning, null, tint = tint, modifier = Modifier.size(18.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(item.product.name, style = HisabText.body.copy(fontWeight = FontWeight.SemiBold), color = c.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    stringResource(
                        R.string.home_stock_line,
                        Quantity.formatMilli(item.levelMilli).isolateLtr(), unitDisplayName(item.unit),
                        Quantity.formatMilli(item.product.minStockMilli).isolateLtr()
                    ),
                    style = HisabText.metadata, color = c.textSecondary
                )
            }
            Text(
                stringResource(if (out) R.string.stock_out else R.string.stock_low),
                style = HisabText.supporting.copy(fontWeight = FontWeight.SemiBold), color = tint
            )
        }
    }
}

/** Card-sized empty state for use inside a scrolling list (the full-screen EmptyState cannot sit in a LazyColumn). */
@Composable
fun InlineEmpty(title: String, body: String, actionText: String?, onAction: (() -> Unit)?) {
    val c = HisabTheme.colors
    PremiumCard {
        Text(title, style = HisabText.body.copy(fontWeight = FontWeight.SemiBold), color = c.textPrimary)
        Text(body, style = HisabText.supporting, color = c.textSecondary, modifier = Modifier.padding(top = 4.dp))
        if (actionText != null && onAction != null) {
            PrimaryActionButton(actionText, onAction, Modifier.fillMaxWidth().padding(top = 14.dp))
        }
    }
}

@Composable
private fun OwingCustomerPicker(
    viewModel: HomeViewModel,
    currency: Currency,
    onPick: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    val c = HisabTheme.colors
    var query by remember { mutableStateOf("") }
    val list by remember(query) { viewModel.owingCustomers(query) }.collectAsState(initial = emptyList())
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.elevated,
        shape = RoundedCornerShape(HisabRadius.card),
        title = { Text(stringResource(R.string.qa_receive_payment), style = HisabText.sectionHeading, color = c.textPrimary) },
        text = {
            Column {
                SearchField(query, { query = it }, stringResource(R.string.search_customers_hint))
                if (list.isEmpty()) {
                    Text(
                        stringResource(R.string.pick_owing_none), style = HisabText.body, color = c.textSecondary,
                        modifier = Modifier.padding(top = 16.dp)
                    )
                } else {
                    LazyColumn(Modifier.heightIn(max = 320.dp).padding(top = 8.dp)) {
                        items(list, key = { it.customer.id }) { s ->
                            Row(
                                Modifier.fillMaxWidth().heightIn(min = 52.dp).clip(RoundedCornerShape(12.dp))
                                    .clickable { onPick(s.customer.id) }.padding(horizontal = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(s.customer.name, style = HisabText.body, color = c.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                Text(Money.format(s.balanceMinor, currency).isolateLtr(), style = HisabText.money, color = c.accent)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel), color = c.textSecondary) } }
    )
>>>>>>> branch 'main' of https://github.com/rjali3233/HisabBook.git
>>>>>>> branch 'main' of https://github.com/rjali3233/HisabBook.git
}
