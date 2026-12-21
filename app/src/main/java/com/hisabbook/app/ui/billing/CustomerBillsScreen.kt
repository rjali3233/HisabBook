package com.hisabbook.app.ui.billing

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hisabbook.app.R
import com.hisabbook.app.domain.BillNumber
import com.hisabbook.app.domain.Currency
import com.hisabbook.app.domain.Money
import com.hisabbook.app.ui.components.EmptyState
import com.hisabbook.app.ui.components.LoadingState
import com.hisabbook.app.ui.components.PremiumCard
import com.hisabbook.app.ui.components.ScreenTopBar
import com.hisabbook.app.ui.i18n.formatDateTime
import com.hisabbook.app.ui.i18n.isolateLtr
import com.hisabbook.app.ui.theme.HisabText
import com.hisabbook.app.ui.theme.HisabTheme

@Composable
fun CustomerBillsScreen(
    onBack: () -> Unit,
    onOpenBill: (Long) -> Unit,
    viewModel: CustomerBillsViewModel = hiltViewModel()
) {
    val bills by viewModel.bills.collectAsStateWithLifecycle()
    val locale = LocalConfiguration.current.locales[0]
    val c = HisabTheme.colors

    Column(Modifier.fillMaxSize().background(c.background)) {
        ScreenTopBar(title = stringResource(R.string.customer_bills_title), onBack = onBack)
        val list = bills
        when {
            list == null -> LoadingState()
            list.isEmpty() -> EmptyState(
                title = stringResource(R.string.customer_bills_title),
                body = stringResource(R.string.customer_bills_empty)
            )
            else -> LazyColumn(
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(list, key = { it.id }) { sale ->
                    val currency = Currency.fromCode(sale.currencyCode)
                    PremiumCard(onClick = { onOpenBill(sale.id) }) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(BillNumber.format(sale.billNumber), style = HisabText.body, color = c.textPrimary)
                                Text(
                                    formatDateTime(sale.saleTime, locale),
                                    style = HisabText.metadata, color = c.textSecondary
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    Money.format(sale.totalMinor, currency).isolateLtr(),
                                    style = HisabText.money, color = c.textPrimary
                                )
                                Text(
                                    saleStatusLabel(sale.status),
                                    style = HisabText.metadata, color = saleStatusColor(sale.status)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
