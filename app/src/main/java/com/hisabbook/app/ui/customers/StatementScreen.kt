package com.hisabbook.app.ui.customers

import android.content.ActivityNotFoundException
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hisabbook.app.R
import com.hisabbook.app.data.db.LedgerType
import com.hisabbook.app.domain.BillNumber
import com.hisabbook.app.domain.Money
import com.hisabbook.app.domain.RangeSelection
import com.hisabbook.app.domain.StatementLabels
import com.hisabbook.app.domain.StatementText
import com.hisabbook.app.ui.components.DateRangeFilter
import com.hisabbook.app.ui.components.LoadingState
import com.hisabbook.app.ui.components.PremiumCard
import com.hisabbook.app.ui.components.ScreenTopBar
import com.hisabbook.app.ui.i18n.formatDate
import com.hisabbook.app.ui.theme.HisabText
import com.hisabbook.app.ui.theme.HisabTheme

@Composable
fun StatementScreen(
    onBack: () -> Unit,
    onOpenBill: (Long) -> Unit,
    onPdf: (RangeSelection) -> Unit,
    viewModel: StatementViewModel = hiltViewModel()
) {
    val statement by viewModel.statement.collectAsStateWithLifecycle()
    val customer by viewModel.customer.collectAsStateWithLifecycle()
    val selection by viewModel.selection.collectAsStateWithLifecycle()
    val currency by viewModel.currency.collectAsStateWithLifecycle()
    val shopName by viewModel.shopName.collectAsStateWithLifecycle()
    val locale = LocalConfiguration.current.locales[0]
    val context = LocalContext.current
    val c = HisabTheme.colors

    // Texts for the shared plain-text statement are resolved here so Urdu users share Urdu labels.
    val labels = StatementLabels(
        title = stringResource(R.string.statement_title),
        customer = stringResource(R.string.statement_customer),
        phone = stringResource(R.string.statement_phone),
        period = stringResource(R.string.statement_period),
        allTime = stringResource(R.string.range_all_time),
        opening = stringResource(R.string.statement_opening),
        creditSales = stringResource(R.string.statement_credit_sales),
        payments = stringResource(R.string.statement_payments),
        adjustments = stringResource(R.string.statement_adjustments),
        reversals = stringResource(R.string.statement_reversals),
        closing = stringResource(R.string.statement_closing),
        balanceAbbrev = stringResource(R.string.statement_balance_abbrev)
    )
    val typeNames = LedgerType.entries.associateWith { stringResource(ledgerTypeTitle(it)) }
    val shareTitle = stringResource(R.string.statement_share_title)
    val shareFailed = stringResource(R.string.statement_share_failed)

    Column(Modifier.fillMaxSize().background(c.background)) {
        val st = statement
        val cust = customer
        ScreenTopBar(
            title = stringResource(R.string.statement_title),
            onBack = onBack,
            trailing = {
              androidx.compose.foundation.layout.Row {
                TextButton(
                    enabled = st != null && cust != null,
                    onClick = { onPdf(selection) },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) { Text(stringResource(R.string.doc_statement_pdf), color = c.accent) }
                TextButton(
                    enabled = st != null && cust != null,
                    onClick = {
                        if (st != null && cust != null) {
                            val text = StatementText.build(
                                shopName = shopName,
                                customerName = cust.name,
                                customerPhone = cust.phone,
                                statement = st,
                                currency = currency,
                                labels = labels,
                                formatDate = { formatDate(it, locale) },
                                typeLabel = { typeNames.getValue(it) },
                                billLabel = { BillNumber.format(it) }
                            )
                            val send = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_SUBJECT, labels.title + " - " + cust.name)
                                putExtra(Intent.EXTRA_TEXT, text)
                            }
                            try {
                                context.startActivity(Intent.createChooser(send, shareTitle))
                            } catch (e: ActivityNotFoundException) {
                                Toast.makeText(context, shareFailed, Toast.LENGTH_LONG).show()
                            }
                        }
                    },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) { Text(stringResource(R.string.statement_share), color = c.accent) }
              }
            }
        )
        if (st == null || cust == null) {
            LoadingState()
        } else {
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Text(cust.name, style = HisabText.sectionHeading, color = c.textPrimary)
                }
                item {
                    DateRangeFilter(selection = selection, onSelect = { viewModel.selection.value = it })
                }
                item {
                    val t = st.totals
                    PremiumCard {
                        LabeledAmountRow(stringResource(R.string.statement_opening), Money.format(st.openingBalanceMinor, currency))
                        LabeledAmountRow(stringResource(R.string.statement_credit_sales), Money.format(t.creditSalesMinor, currency))
                        LabeledAmountRow(stringResource(R.string.statement_payments), Money.format(t.paymentsMinor, currency))
                        LabeledAmountRow(
                            stringResource(R.string.statement_adjustments),
                            Money.format(t.adjustmentsUpMinor - t.adjustmentsDownMinor, currency)
                        )
                        LabeledAmountRow(stringResource(R.string.statement_reversals), Money.format(t.reversalsNetMinor, currency))
                        LabeledAmountRow(
                            stringResource(R.string.statement_closing),
                            Money.format(st.closingBalanceMinor, currency),
                            emphasized = true
                        )
                    }
                }
                if (st.rows.isEmpty()) {
                    item {
                        Text(stringResource(R.string.statement_no_movement), style = HisabText.body, color = c.textSecondary)
                    }
                } else {
                    items(st.rows, key = { it.entry.id }) { row ->
                        LedgerItem(row = row, currency = currency, locale = locale, onOpenBill = onOpenBill)
                    }
                }
            }
        }
    }
}
