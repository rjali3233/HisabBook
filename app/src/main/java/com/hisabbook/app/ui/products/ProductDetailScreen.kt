package com.hisabbook.app.ui.products

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hisabbook.app.R
import com.hisabbook.app.domain.Money
import com.hisabbook.app.domain.Quantity
import com.hisabbook.app.ui.components.BalanceCard
import com.hisabbook.app.ui.components.ConfirmationDialog
import com.hisabbook.app.ui.components.LoadingState
import com.hisabbook.app.ui.components.PremiumCard
import com.hisabbook.app.ui.components.ProductImage
import com.hisabbook.app.ui.components.ScreenTopBar
import com.hisabbook.app.ui.components.SecondaryActionButton
import com.hisabbook.app.ui.components.unitDisplayName
import com.hisabbook.app.ui.i18n.formatDateTime
import com.hisabbook.app.ui.i18n.isolateLtr
import com.hisabbook.app.ui.theme.HisabText
import com.hisabbook.app.ui.theme.HisabTheme
import com.hisabbook.app.ui.icons.HisabIcons

@Composable
fun ProductDetailScreen(
    onBack: () -> Unit,
    onEdit: (Long) -> Unit,
    onStock: (Long) -> Unit,
    viewModel: ProductDetailViewModel = hiltViewModel()
) {
    val product by viewModel.product.collectAsStateWithLifecycle()
    val history by viewModel.history.collectAsStateWithLifecycle()
    val currency by viewModel.currency.collectAsStateWithLifecycle()
    val deleted by viewModel.deleted.collectAsStateWithLifecycle()
    val blocked by viewModel.deleteBlocked.collectAsStateWithLifecycle()
    val locale = LocalConfiguration.current.locales[0]
    val c = HisabTheme.colors
    var confirmArchive by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }

    val deletedMsg = stringResource(R.string.product_deleted)
    val archivedMsg = stringResource(R.string.product_archived_msg)
    val context = androidx.compose.ui.platform.LocalContext.current
    LaunchedEffect(deleted) {
        if (deleted) {
            android.widget.Toast.makeText(context, deletedMsg, android.widget.Toast.LENGTH_SHORT).show()
            onBack()
        }
    }

    Column(Modifier.fillMaxSize().background(c.background)) {
        val p = product
        ScreenTopBar(title = p?.product?.name.orEmpty(), onBack = onBack)
        if (p == null) {
            LoadingState()
        } else {
            val item = p.product
            val unit = p.unit
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                        ProductImage(imageName = item.imageName, fallbackText = item.name, size = 96.dp)
                    }
                }
                item {
                    val purchase = item.purchasePriceMinor
                    val status = when {
                        purchase == null -> stringResource(R.string.purchase_not_set)
                        else -> stringResource(
                            R.string.purchase_and_margin,
                            Money.format(purchase, currency),
                            Money.format(item.sellingPriceMinor - purchase, currency)
                        )
                    }
                    val statusColor = if (purchase != null && item.sellingPriceMinor > purchase) c.success else c.warning
                    BalanceCard(
                        label = stringResource(R.string.selling_price),
                        amount = priceText(item.sellingPriceMinor, currency, unit),
                        status = (if (item.archived) stringResource(R.string.archived_badge) + " · " else "") + status,
                        statusColor = if (purchase == null) c.textSecondary else statusColor
                    )
                }
                item {
                    PremiumCard {
                        Text(stringResource(R.string.product_unit), style = HisabText.metadata, color = c.textSecondary)
                        Text("${unitDisplayName(unit)} (${unit.symbol})", style = HisabText.body, color = c.textPrimary)
                        Text(
                            stringResource(R.string.product_category),
                            style = HisabText.metadata, color = c.textSecondary,
                            modifier = Modifier.padding(top = 12.dp)
                        )
                        Text(
                            p.categoryName ?: stringResource(R.string.category_none),
                            style = HisabText.body, color = c.textPrimary
                        )
                        if (!item.barcode.isNullOrBlank()) {
                            Text(
                                stringResource(R.string.barcode),
                                style = HisabText.metadata, color = c.textSecondary,
                                modifier = Modifier.padding(top = 12.dp)
                            )
                            Text(item.barcode.isolateLtr(), style = HisabText.body, color = c.textPrimary)
                        }
                        Text(
                            stringResource(R.string.stock_tracking),
                            style = HisabText.metadata, color = c.textSecondary,
                            modifier = Modifier.padding(top = 12.dp)
                        )
                        Text(
                            if (item.trackStock) {
                                stringResource(
                                    R.string.stock_tracking_on,
                                    Quantity.formatMilli(item.minStockMilli) + " " + unit.symbol
                                )
                            } else {
                                stringResource(R.string.stock_tracking_off)
                            },
                            style = HisabText.body, color = c.textPrimary
                        )
                    }
                }
                item {
                    Text(stringResource(R.string.price_history_title), style = HisabText.sectionHeading, color = c.textPrimary)
                }
                items(history, key = { it.id }) { row ->
                    val rowCurrency = com.hisabbook.app.domain.Currency.fromCode(row.currencyCode)
                    PremiumCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(formatDateTime(row.changedAt, locale), style = HisabText.supporting, color = c.textSecondary)
                                Text(
                                    row.purchasePriceMinor?.let {
                                        stringResource(R.string.purchase_value, Money.format(it, rowCurrency)).isolateLtr()
                                    } ?: stringResource(R.string.purchase_not_set),
                                    style = HisabText.metadata, color = c.textSecondary
                                )
                            }
                            Text(
                                priceText(row.sellingPriceMinor, rowCurrency, row.unit).isolateLtr(),
                                style = HisabText.money, color = c.textPrimary
                            )
                        }
                    }
                }
                if (blocked) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(stringResource(R.string.delete_product_blocked), style = HisabText.supporting, color = c.danger)
                            if (!item.archived) {
                                SecondaryActionButton(
                                    stringResource(R.string.product_archive_instead),
                                    {
                                        viewModel.dismissDeleteBlocked()
                                        viewModel.setArchived(true)
                                        android.widget.Toast.makeText(context, archivedMsg, android.widget.Toast.LENGTH_SHORT).show()
                                    },
                                    Modifier.fillMaxWidth(),
                                    icon = HisabIcons.Archive
                                )
                            }
                        }
                    }
                }
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(bottom = 16.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            SecondaryActionButton(stringResource(R.string.edit_product), { onEdit(item.id) }, Modifier.weight(1f), icon = HisabIcons.Edit)
                            SecondaryActionButton(
                                stringResource(if (item.archived) R.string.unarchive_customer else R.string.archive_customer),
                                { if (item.archived) viewModel.setArchived(false) else confirmArchive = true },
                                Modifier.weight(1f),
                                icon = HisabIcons.Archive
                            )
                        }
                        if (item.trackStock) {
                            SecondaryActionButton(
                                stringResource(R.string.stock_open_history), { onStock(item.id) }, Modifier.fillMaxWidth(),
                                icon = HisabIcons.Stock
                            )
                        }
                        SecondaryActionButton(
                            stringResource(R.string.delete_product),
                            { viewModel.dismissDeleteBlocked(); confirmDelete = true },
                            Modifier.fillMaxWidth(),
                            icon = HisabIcons.Delete
                        )
                    }
                }
            }
        }
    }

    if (confirmArchive) {
        ConfirmationDialog(
            title = stringResource(R.string.archive_product_title),
            body = stringResource(R.string.archive_product_body),
            confirmText = stringResource(R.string.archive_customer),
            dismissText = stringResource(R.string.cancel),
            onConfirm = { confirmArchive = false; viewModel.setArchived(true) },
            onDismiss = { confirmArchive = false }
        )
    }
    if (confirmDelete) {
        ConfirmationDialog(
            title = stringResource(R.string.delete_product_title),
            body = stringResource(R.string.delete_product_body),
            confirmText = stringResource(R.string.delete_product),
            dismissText = stringResource(R.string.cancel),
            onConfirm = { confirmDelete = false; viewModel.delete() },
            onDismiss = { confirmDelete = false }
        )
    }
}
