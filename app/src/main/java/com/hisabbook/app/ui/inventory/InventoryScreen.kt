package com.hisabbook.app.ui.inventory

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hisabbook.app.R
import com.hisabbook.app.data.db.StockItem
import com.hisabbook.app.domain.Currency
import com.hisabbook.app.domain.Money
import com.hisabbook.app.ui.components.EmptyState
import com.hisabbook.app.ui.components.HisabChip
import com.hisabbook.app.ui.components.LoadingState
import com.hisabbook.app.ui.components.PremiumCard
import com.hisabbook.app.ui.components.ScreenTopBar
import com.hisabbook.app.ui.components.SearchField
import com.hisabbook.app.ui.i18n.isolateLtr
import com.hisabbook.app.ui.theme.HisabText
import com.hisabbook.app.ui.theme.HisabTheme
import com.hisabbook.app.ui.icons.HisabIcons

@Composable
fun InventoryScreen(
    onBack: () -> Unit,
    onOpenProduct: (Long) -> Unit,
    viewModel: InventoryViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val query by viewModel.query.collectAsStateWithLifecycle()
    val filter by viewModel.filter.collectAsStateWithLifecycle()
    val currency by viewModel.currency.collectAsStateWithLifecycle()
    val allowNegative by viewModel.allowNegative.collectAsStateWithLifecycle()
    val c = HisabTheme.colors

    Column(Modifier.fillMaxSize().background(c.background)) {
        ScreenTopBar(title = stringResource(R.string.inventory_title), onBack = onBack)

        when (val s = state) {
            InventoryUiState.Loading -> LoadingState()
            is InventoryUiState.Loaded -> {
                if (s.totalCount == 0) {
                    EmptyState(
                        title = stringResource(R.string.inventory_empty_title),
                        body = stringResource(R.string.inventory_empty_body),
                        icon = HisabIcons.Inventory
                    )
                    return@Column
                }
                LazyColumn(
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    item { SummaryCard(s, currency) }
                    item { NegativeStockRow(allowNegative, viewModel::setAllowNegative) }
                    item {
                        SearchField(
                            value = query,
                            onValueChange = { viewModel.query.value = it },
                            placeholder = stringResource(R.string.inventory_search)
                        )
                    }
                    item {
                        Row(
                            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            HisabChip(stringResource(R.string.filter_all), filter == StockFilter.All, { viewModel.filter.value = StockFilter.All })
                            HisabChip(
                                stringResource(R.string.stock_filter_low, s.lowCount), filter == StockFilter.Low,
                                { viewModel.filter.value = StockFilter.Low }
                            )
                            HisabChip(
                                stringResource(R.string.stock_filter_out, s.outCount), filter == StockFilter.Out,
                                { viewModel.filter.value = StockFilter.Out }
                            )
                        }
                    }
                    if (s.items.isEmpty()) {
                        item {
                            Text(
                                stringResource(
                                    if (query.isNotBlank()) R.string.empty_products_search_body else R.string.stock_filter_empty
                                ),
                                style = HisabText.body,
                                color = c.textSecondary,
                                modifier = Modifier.padding(vertical = 24.dp)
                            )
                        }
                    } else {
                        items(s.items, key = { it.product.id }) { item ->
                            StockRow(item) { onOpenProduct(item.product.id) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SummaryCard(s: InventoryUiState.Loaded, currency: Currency) {
    val c = HisabTheme.colors
    PremiumCard {
        Text(stringResource(R.string.stock_value_label), style = HisabText.supporting, color = c.textSecondary)
        Text(
            Money.format(s.valuation.totalMinor, currency).isolateLtr(),
            style = HisabText.dashboardBalance,
            color = c.highlight,
            modifier = Modifier.padding(top = 2.dp)
        )
        if (s.valuation.unpricedProducts > 0) {
            Text(
                stringResource(R.string.stock_value_unpriced, s.valuation.unpricedProducts),
                style = HisabText.metadata,
                color = c.textSecondary,
                modifier = Modifier.padding(top = 4.dp)
            )
        }
        Row(Modifier.fillMaxWidth().padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Stat(stringResource(R.string.stock_stat_products), s.totalCount.toString(), c.textPrimary, Modifier.weight(1f))
            Stat(stringResource(R.string.stock_status_low), s.lowCount.toString(), c.warning, Modifier.weight(1f))
            Stat(stringResource(R.string.stock_status_out), s.outCount.toString(), c.danger, Modifier.weight(1f))
        }
    }
}

@Composable
private fun Stat(label: String, value: String, color: androidx.compose.ui.graphics.Color, modifier: Modifier) {
    Column(modifier) {
        Text(value, style = HisabText.sectionHeading.copy(fontWeight = FontWeight.Bold), color = color)
        Text(label, style = HisabText.metadata, color = HisabTheme.colors.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun NegativeStockRow(allow: Boolean, onChange: (Boolean) -> Unit) {
    val c = HisabTheme.colors
    PremiumCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).padding(end = 12.dp)) {
                Text(
                    stringResource(R.string.negative_stock_title),
                    style = HisabText.body.copy(fontWeight = FontWeight.SemiBold),
                    color = c.textPrimary
                )
                Text(
                    stringResource(if (allow) R.string.negative_stock_on else R.string.negative_stock_off),
                    style = HisabText.metadata,
                    color = c.textSecondary
                )
            }
            Switch(
                checked = allow,
                onCheckedChange = onChange,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = c.onAccent, checkedTrackColor = c.accent,
                    uncheckedThumbColor = c.textSecondary, uncheckedTrackColor = c.elevated,
                    uncheckedBorderColor = c.border
                )
            )
        }
    }
}

@Composable
private fun StockRow(item: StockItem, onClick: () -> Unit) {
    val c = HisabTheme.colors
    PremiumCard(onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).padding(end = 12.dp)) {
                Text(
                    item.product.name,
                    style = HisabText.body.copy(fontWeight = FontWeight.SemiBold),
                    color = c.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    qtyText(item.levelMilli, item.unit.symbol),
                    style = HisabText.money.copy(fontWeight = FontWeight.Bold),
                    color = statusColor(item.status).takeIf { item.status != com.hisabbook.app.domain.StockStatus.Ok }
                        ?: c.textPrimary,
                    modifier = Modifier.padding(top = 2.dp)
                )
                if (item.hasUnconvertible) {
                    Text(stringResource(R.string.stock_unconvertible_warning), style = HisabText.metadata, color = c.warning)
                }
            }
            StatusBadge(item.status)
        }
    }
}
