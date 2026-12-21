package com.hisabbook.app.ui.products

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hisabbook.app.R
import com.hisabbook.app.data.db.UnitEntity
import com.hisabbook.app.domain.Currency
import com.hisabbook.app.domain.Money
import com.hisabbook.app.ui.components.EmptyState
import com.hisabbook.app.ui.components.HisabChip
import com.hisabbook.app.ui.components.LoadingState
import com.hisabbook.app.ui.components.ProductListItem
import com.hisabbook.app.ui.components.SearchField
import com.hisabbook.app.ui.theme.HisabSizes
import com.hisabbook.app.ui.theme.HisabText
import com.hisabbook.app.ui.theme.HisabTheme
import com.hisabbook.app.ui.icons.HisabIcons
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import com.hisabbook.app.ui.components.CardActionButton
import com.hisabbook.app.ui.components.ConfirmationDialog

/** "Rs. 170 / kg". The caller wraps it in an LTR isolate where it is shown. */
internal fun priceText(minor: Long, currency: Currency, unit: UnitEntity): String =
    Money.format(minor, currency) + " / " + unit.symbol

@Composable
fun ProductsScreen(
    onAddProduct: () -> Unit,
    onOpenProduct: (Long) -> Unit,
    onOpenCategories: () -> Unit,
    onOpenInventory: () -> Unit,
    onEditProduct: (Long) -> Unit,
    viewModel: ProductsViewModel = hiltViewModel()
) {
    var archiveTarget by remember { mutableStateOf<Long?>(null) }
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val query by viewModel.query.collectAsStateWithLifecycle()
    val categoryId by viewModel.categoryId.collectAsStateWithLifecycle()
    val archived by viewModel.archived.collectAsStateWithLifecycle()
    val categories by viewModel.categories.collectAsStateWithLifecycle()
    val currency by viewModel.currency.collectAsStateWithLifecycle()
    val c = HisabTheme.colors

    archiveTarget?.let { id ->
        ConfirmationDialog(
            title = stringResource(R.string.archive_product_title),
            body = stringResource(R.string.archive_product_body),
            confirmText = stringResource(R.string.archive_customer),
            dismissText = stringResource(R.string.cancel),
            onConfirm = { viewModel.setArchived(id, true); archiveTarget = null },
            onDismiss = { archiveTarget = null }
        )
    }

    Column(Modifier.fillMaxSize().background(c.background)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                stringResource(R.string.products_title),
                style = HisabText.screenTitle,
                color = c.textPrimary,
                modifier = Modifier.weight(1f)
            )
            Box(
                Modifier
                    .padding(start = 8.dp)
                    .size(HisabSizes.minTouchTarget)
                    .clip(CircleShape)
                    .background(c.accent)
                    .clickable(role = Role.Button, onClick = onAddProduct),
                contentAlignment = Alignment.Center
            ) {
                Icon(HisabIcons.Add, contentDescription = stringResource(R.string.add_product), tint = c.onAccent)
            }
        }

        // Shortcuts live in their own scrollable row so the title and the add button never get squeezed.
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            HisabChip(stringResource(R.string.inventory_title), selected = false, onClick = onOpenInventory)
            HisabChip(stringResource(R.string.categories_title), selected = false, onClick = onOpenCategories)
        }

        SearchField(
            value = query,
            onValueChange = { viewModel.query.value = it },
            placeholder = stringResource(R.string.search_products),
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)
        )

        Row(
            Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(HisabIcons.Filter, contentDescription = null, tint = c.textSecondary, modifier = Modifier.align(Alignment.CenterVertically).size(20.dp))
            HisabChip(stringResource(R.string.filter_all), !archived && categoryId == null, { viewModel.showAll() })
            categories.forEach { entry ->
                HisabChip(
                    entry.category.name,
                    !archived && categoryId == entry.category.id,
                    { viewModel.showCategory(entry.category.id) }
                )
            }
            HisabChip(stringResource(R.string.filter_archived), archived, { viewModel.showArchived() })
        }

        when (val s = state) {
            ProductsUiState.Loading -> LoadingState()
            is ProductsUiState.Loaded -> {
                if (s.items.isEmpty()) {
                    when {
                        query.isNotBlank() -> EmptyState(
                            title = stringResource(R.string.empty_search_title),
                            body = stringResource(R.string.empty_products_search_body)
                        )
                        !archived && categoryId == null -> EmptyState(
                            title = stringResource(R.string.empty_products_title),
                            body = stringResource(R.string.empty_products_body),
                            actionText = stringResource(R.string.add_product),
                            onAction = onAddProduct
                        )
                        else -> EmptyState(
                            title = stringResource(R.string.empty_filter_title),
                            body = stringResource(R.string.empty_products_filter_body)
                        )
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(s.items, key = { it.product.id }) { item ->
                            ProductListItem(
                                name = item.product.name,
                                subtitle = item.categoryName,
                                sellingText = priceText(item.product.sellingPriceMinor, currency, item.unit),
                                costText = item.product.purchasePriceMinor?.let { priceText(it, currency, item.unit) },
                                trackStock = item.product.trackStock,
                                imageName = item.product.imageName,
                                archived = item.product.archived,
                                onClick = { onOpenProduct(item.product.id) },
                                actions = {
                                    CardActionButton(
                                        HisabIcons.Edit, stringResource(R.string.edit_product),
                                        { onEditProduct(item.product.id) }
                                    )
                                    if (item.product.archived) {
                                        CardActionButton(
                                            HisabIcons.Archive, stringResource(R.string.unarchive_customer),
                                            { viewModel.setArchived(item.product.id, false) }, tint = c.success
                                        )
                                    } else {
                                        CardActionButton(
                                            HisabIcons.Archive, stringResource(R.string.archive_customer),
                                            { archiveTarget = item.product.id }
                                        )
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}
