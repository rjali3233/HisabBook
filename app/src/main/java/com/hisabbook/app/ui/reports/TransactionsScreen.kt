package com.hisabbook.app.ui.reports

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hisabbook.app.R
import com.hisabbook.app.domain.TransactionKind
import com.hisabbook.app.ui.components.EmptyState
import com.hisabbook.app.ui.components.LoadingState
import com.hisabbook.app.ui.components.ScreenTopBar
import com.hisabbook.app.ui.components.SecondaryActionButton
import com.hisabbook.app.ui.components.TransactionItem
import com.hisabbook.app.ui.theme.HisabTheme

/** "View all" from the dashboard: every bill, payment and adjustment, newest first, paginated. */
@Composable
fun TransactionsScreen(
    onBack: () -> Unit,
    onOpenSale: (Long) -> Unit,
    onOpenCustomer: (Long) -> Unit,
    viewModel: TransactionsViewModel = hiltViewModel()
) {
    val ui by viewModel.ui.collectAsStateWithLifecycle()
    val currency by viewModel.currency.collectAsStateWithLifecycle()
    val locale = LocalConfiguration.current.locales[0]
    Column(Modifier.fillMaxSize().background(HisabTheme.colors.background)) {
        ScreenTopBar(title = stringResource(R.string.transactions_title), onBack = onBack)
        when {
            !ui.loaded -> LoadingState()
            ui.rows.isEmpty() -> EmptyState(
                title = stringResource(R.string.home_no_sales_title),
                body = stringResource(R.string.home_no_sales_body)
            )
            else -> LazyColumn(
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(ui.rows, key = { it.kind.name + it.refId }) { row ->
                    TransactionItem(row, currency, locale, onClick = {
                        if (row.kind == TransactionKind.Sale) onOpenSale(row.refId) else row.customerId?.let(onOpenCustomer)
                    })
                }
                if (ui.hasMore) {
                    item {
                        SecondaryActionButton(stringResource(R.string.load_more), viewModel::loadMore, Modifier.fillMaxWidth())
                    }
                }
            }
        }
    }
}
