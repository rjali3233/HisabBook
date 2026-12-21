package com.hisabbook.app.ui.inventory

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hisabbook.app.R
import com.hisabbook.app.ui.components.ReasonDialog
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.TextButton
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.hisabbook.app.data.db.StockItem
import com.hisabbook.app.data.db.StockMovementRow
import com.hisabbook.app.domain.Currency
import com.hisabbook.app.domain.Money
import com.hisabbook.app.domain.StockMovementType
import com.hisabbook.app.ui.components.EmptyState
import com.hisabbook.app.ui.components.PremiumCard
import com.hisabbook.app.ui.components.PrimaryActionButton
import com.hisabbook.app.ui.components.ScreenTopBar
import com.hisabbook.app.ui.components.SecondaryActionButton
import com.hisabbook.app.ui.i18n.formatDateTime
import com.hisabbook.app.ui.i18n.isolateLtr
import com.hisabbook.app.ui.theme.HisabText
import com.hisabbook.app.ui.theme.HisabTheme
import com.hisabbook.app.ui.icons.HisabIcons

@Composable
fun StockMovementsScreen(
    onBack: () -> Unit,
    onStockForm: (productId: Long, type: StockMovementType) -> Unit,
    onOpenBill: (Long) -> Unit,
    viewModel: StockMovementsViewModel = hiltViewModel()
) {
    val item by viewModel.item.collectAsStateWithLifecycle()
    val movements by viewModel.movements.collectAsStateWithLifecycle()
    val currency by viewModel.currency.collectAsStateWithLifecycle()
    val locale = LocalConfiguration.current.locales[0]
    val c = HisabTheme.colors
    val current = item
    var reverseTarget by remember { mutableStateOf<StockMovementRow?>(null) }
    var reverseError by remember { mutableStateOf<Int?>(null) }
    var reverseBusy by remember { mutableStateOf(false) }
    val context = androidx.compose.ui.platform.LocalContext.current
    val doneMsg = stringResource(R.string.stock_reversed_msg)

    Column(Modifier.fillMaxSize().background(c.background)) {
        ScreenTopBar(
            title = current?.product?.name ?: stringResource(R.string.stock_history_title),
            subtitle = stringResource(R.string.stock_history_title).takeIf { current != null },
            onBack = onBack
        )
        if (current == null) {
            EmptyState(
                title = stringResource(R.string.stock_not_tracked_title),
                body = stringResource(R.string.stock_not_tracked_body),
                icon = HisabIcons.Stock
            )
            return@Column
        }
        LazyColumn(
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item { LevelCard(current, currency, onStockForm) }
            item {
                Text(
                    stringResource(R.string.stock_movements_heading),
                    style = HisabText.sectionHeading.copy(fontWeight = FontWeight.Bold),
                    color = c.textPrimary,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }
            if (movements.isEmpty()) {
                item {
                    Text(
                        stringResource(R.string.stock_movements_empty),
                        style = HisabText.body, color = c.textSecondary,
                        modifier = Modifier.padding(vertical = 16.dp)
                    )
                }
            } else {
                items(movements, key = { it.id }) { m ->
                    MovementRow(m, locale, onOpenBill, onReverse = { reverseTarget = m })
                }
            }
        }
    }

    reverseTarget?.let { target ->
        ReasonDialog(
            title = stringResource(R.string.stock_reverse_title),
            body = stringResource(R.string.stock_reverse_body),
            confirmText = stringResource(R.string.reverse),
            errorText = reverseError?.let { stringResource(it) },
            busy = reverseBusy,
            onConfirm = { reason ->
                if (reason.trim().length < 3) {
                    reverseError = R.string.reason_too_short
                } else {
                    reverseBusy = true
                    reverseError = null
                    viewModel.reverse(target.id, reason) { r ->
                        reverseBusy = false
                        when (r) {
                            com.hisabbook.app.data.db.ReverseStockResult.Done -> {
                                android.widget.Toast.makeText(context, doneMsg, android.widget.Toast.LENGTH_SHORT).show()
                                reverseTarget = null
                            }
                            com.hisabbook.app.data.db.ReverseStockResult.AlreadyReversed -> reverseTarget = null
                            is com.hisabbook.app.data.db.ReverseStockResult.InsufficientStock -> reverseError = R.string.stock_reverse_insufficient
                            com.hisabbook.app.data.db.ReverseStockResult.ReasonRequired -> reverseError = R.string.reason_too_short
                            else -> reverseError = R.string.stock_reverse_failed
                        }
                    }
                }
            },
            onDismiss = { if (!reverseBusy) reverseTarget = null }
        )
    }
}

@Composable
private fun LevelCard(item: StockItem, currency: Currency, onStockForm: (Long, StockMovementType) -> Unit) {
    val c = HisabTheme.colors
    PremiumCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.stock_on_hand), style = HisabText.supporting, color = c.textSecondary)
                Text(
                    qtyText(item.levelMilli, item.unit.symbol),
                    style = HisabText.dashboardBalance,
                    color = statusColor(item.status).takeIf { item.status != com.hisabbook.app.domain.StockStatus.Ok }
                        ?: c.textPrimary
                )
            }
            StatusBadge(item.status)
        }
        if (item.product.minStockMilli > 0) {
            Text(
                stringResource(R.string.stock_alert_level, qtyText(item.product.minStockMilli, item.unit.symbol)),
                style = HisabText.metadata, color = c.textSecondary, modifier = Modifier.padding(top = 6.dp)
            )
        }
        item.valueMinor?.let {
            Text(
                stringResource(R.string.stock_value_line, Money.format(it, currency).isolateLtr()),
                style = HisabText.metadata, color = c.textSecondary, modifier = Modifier.padding(top = 2.dp)
            )
        }
        if (item.hasUnconvertible) {
            Text(
                stringResource(R.string.stock_unconvertible_warning),
                style = HisabText.metadata, color = c.warning, modifier = Modifier.padding(top = 6.dp)
            )
        }
        if (!item.product.archived) {
            Row(Modifier.fillMaxWidth().padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PrimaryActionButton(
                    stringResource(R.string.stock_in), { onStockForm(item.product.id, StockMovementType.STOCK_IN) },
                    Modifier.weight(1f)
                )
                SecondaryActionButton(
                    stringResource(R.string.stock_out), { onStockForm(item.product.id, StockMovementType.STOCK_OUT) },
                    Modifier.weight(1f)
                )
            }
            SecondaryActionButton(
                stringResource(R.string.stock_adjust), { onStockForm(item.product.id, StockMovementType.ADJUSTMENT) },
                Modifier.fillMaxWidth().padding(top = 10.dp)
            )
        } else {
            Text(
                stringResource(R.string.stock_archived_note),
                style = HisabText.metadata, color = c.textSecondary, modifier = Modifier.padding(top = 12.dp)
            )
        }
    }
}

@Composable
private fun MovementRow(m: StockMovementRow, locale: java.util.Locale, onOpenBill: (Long) -> Unit, onReverse: () -> Unit) {
    val c = HisabTheme.colors
    val positive = m.quantityMilli > 0
    PremiumCard(onClick = m.saleId?.let { id -> { onOpenBill(id) } }) {
        Row(verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f).padding(end = 12.dp)) {
                Text(
                    stringResource(movementLabelRes(m.type)),
                    style = HisabText.body.copy(fontWeight = FontWeight.SemiBold), color = c.textPrimary
                )
                Text(formatDateTime(m.movementTime, locale), style = HisabText.metadata, color = c.textSecondary)
                m.billNumber?.let {
                    Text(stringResource(R.string.stock_bill_ref, it), style = HisabText.metadata, color = c.textSecondary)
                }
                if (!m.note.isNullOrBlank()) {
                    Text(
                        m.note, style = HisabText.supporting, color = c.textSecondary,
                        maxLines = 3, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp)
                    )
                }
            }
            Text(
                ((if (positive) "+" else "") + qtyText(m.quantityMilli, m.unit.symbol)),
                style = HisabText.money.copy(fontWeight = FontWeight.Bold),
                color = if (positive) c.success else c.danger
            )
        }
        if (m.reversed) {
            Text(stringResource(R.string.stock_reversed_badge), style = HisabText.metadata, color = c.danger)
        } else if (m.type?.isManual == true) {
            TextButton(onClick = onReverse, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(R.string.reverse), color = c.danger)
            }
        }
    }
}
