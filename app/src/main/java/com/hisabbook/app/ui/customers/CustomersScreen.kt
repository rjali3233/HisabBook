package com.hisabbook.app.ui.customers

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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hisabbook.app.R
import com.hisabbook.app.ui.components.customerStatusLine
import com.hisabbook.app.data.db.CustomerFilter
import com.hisabbook.app.data.db.CustomerSort
import com.hisabbook.app.domain.Currency
import com.hisabbook.app.domain.Money
import com.hisabbook.app.ui.components.CustomerListItem
import com.hisabbook.app.ui.components.dateOrUnavailable
import com.hisabbook.app.ui.components.EmptyState
import com.hisabbook.app.ui.components.HisabChip
import com.hisabbook.app.ui.components.LoadingState
import com.hisabbook.app.ui.components.SearchField
import com.hisabbook.app.ui.components.SegmentedControl
import com.hisabbook.app.ui.theme.HisabSizes
import com.hisabbook.app.ui.theme.HisabText
import com.hisabbook.app.ui.theme.HisabTheme
import com.hisabbook.app.ui.icons.HisabIcons
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import com.hisabbook.app.ui.components.CardActionButton
import com.hisabbook.app.ui.components.ConfirmationDialog

@Composable
fun CustomersScreen(
    onAddCustomer: () -> Unit,
    onOpenCustomer: (Long) -> Unit,
    onEditCustomer: (Long) -> Unit,
    viewModel: CustomersViewModel = hiltViewModel()
) {
    var archiveTarget by remember { mutableStateOf<Long?>(null) }
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val locale = androidx.compose.ui.platform.LocalConfiguration.current.locales[0]
    val query by viewModel.query.collectAsStateWithLifecycle()
    val filter by viewModel.filter.collectAsStateWithLifecycle()
    val sort by viewModel.sort.collectAsStateWithLifecycle()
    val currency by viewModel.currency.collectAsStateWithLifecycle()
    val c = HisabTheme.colors

    ArchiveConfirm(
        target = archiveTarget,
        onConfirm = { id -> viewModel.setArchived(id, true); archiveTarget = null },
        onDismiss = { archiveTarget = null }
    )

    Column(Modifier.fillMaxSize().background(c.background)) {
        // Header: title + live count on the left, orange add action on the right.
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    stringResource(R.string.customers_title),
                    style = HisabText.screenTitle.copy(fontWeight = FontWeight.Bold),
                    color = c.textPrimary
                )
                (state as? CustomersUiState.Loaded)?.let {
                    Text(
                        stringResource(R.string.customers_count_label, it.items.size),
                        style = HisabText.supporting,
                        color = c.textSecondary
                    )
                }
            }
            AddCustomerAction(onAddCustomer)
        }

        SearchField(
            value = query,
            onValueChange = { viewModel.query.value = it },
            placeholder = stringResource(R.string.search_customers),
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)
        )

        // Filters scroll sideways with equal edge padding, so no chip is ever cut off on a narrow screen.
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(HisabIcons.Filter, contentDescription = null, tint = c.textSecondary, modifier = Modifier.align(Alignment.CenterVertically).size(20.dp))
            HisabChip(stringResource(R.string.filter_all), filter == CustomerFilter.All, { viewModel.filter.value = CustomerFilter.All })
            HisabChip(stringResource(R.string.filter_outstanding), filter == CustomerFilter.Outstanding, { viewModel.filter.value = CustomerFilter.Outstanding })
            HisabChip(stringResource(R.string.filter_zero), filter == CustomerFilter.Zero, { viewModel.filter.value = CustomerFilter.Zero })
            HisabChip(stringResource(R.string.filter_archived), filter == CustomerFilter.Archived, { viewModel.filter.value = CustomerFilter.Archived })
        }
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(HisabIcons.Sort, contentDescription = null, tint = c.textSecondary, modifier = Modifier.size(18.dp))
            Text(
                stringResource(R.string.sort_by),
                style = HisabText.supporting,
                color = c.textSecondary,
                modifier = Modifier.weight(1f).padding(start = 8.dp)
            )
            SegmentedControl(
                options = listOf(stringResource(R.string.sort_name), stringResource(R.string.sort_balance)),
                selectedIndex = if (sort == CustomerSort.Name) 0 else 1,
                onSelect = { viewModel.sort.value = if (it == 0) CustomerSort.Name else CustomerSort.Balance }
            )
        }

        when (val s = state) {
            CustomersUiState.Loading -> LoadingState()
            is CustomersUiState.Loaded -> {
                if (s.items.isEmpty()) {
                    CustomersEmptyState(query.isNotBlank(), filter, onAddCustomer)
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(s.items, key = { it.customer.id }) { item ->
                            val parts = balanceParts(item.balanceMinor, currency)
                            CustomerListItem(
                                name = item.customer.name,
                                phone = item.customer.phone,
                                balanceText = parts.amount,
                                balanceColor = parts.amountColor,
                                caption = stringResource(parts.captionRes),
                                captionColor = parts.captionColor,
                                archivedLabel = if (item.customer.archived) stringResource(R.string.archived_badge) else null,
                                lastUdhaar = customerStatusLine(item.balanceMinor, item.ledgerEntryCount, item.lastUdhaarTime, currency, locale),
                                onClick = { onOpenCustomer(item.customer.id) },
                                actions = {
                                    CardActionButton(
                                        HisabIcons.Edit, stringResource(R.string.edit_customer),
                                        { onEditCustomer(item.customer.id) }
                                    )
                                    if (item.customer.archived) {
                                        CardActionButton(
                                            HisabIcons.Archive, stringResource(R.string.unarchive_customer),
                                            { viewModel.setArchived(item.customer.id, false) },
                                            tint = c.success
                                        )
                                    } else {
                                        CardActionButton(
                                            HisabIcons.Archive, stringResource(R.string.archive_customer),
                                            { archiveTarget = item.customer.id }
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

@Composable
private fun ArchiveConfirm(target: Long?, onConfirm: (Long) -> Unit, onDismiss: () -> Unit) {
    if (target == null) return
    ConfirmationDialog(
        title = stringResource(R.string.archive_title),
        body = stringResource(R.string.archive_body),
        confirmText = stringResource(R.string.archive_customer),
        dismissText = stringResource(R.string.cancel),
        onConfirm = { onConfirm(target) },
        onDismiss = onDismiss
    )
}

@Composable
private fun AddCustomerAction(onClick: () -> Unit) {
    val c = HisabTheme.colors
    Box(
        Modifier
            .size(HisabSizes.minTouchTarget + 4.dp)
            .shadow(
                8.dp, CircleShape,
                ambientColor = c.accent.copy(alpha = 0.30f),
                spotColor = c.accent.copy(alpha = 0.45f)
            )
            .clip(CircleShape)
            .background(Brush.linearGradient(listOf(c.accent, c.highlight)))
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(HisabIcons.Add, contentDescription = stringResource(R.string.add_customer), tint = c.onAccent)
    }
}

@Composable
private fun CustomersEmptyState(searching: Boolean, filter: CustomerFilter, onAddCustomer: () -> Unit) {
    when {
        searching -> EmptyState(
            title = stringResource(R.string.empty_search_title),
            body = stringResource(R.string.empty_search_body),
            icon = HisabIcons.Search
        )
        filter == CustomerFilter.All -> EmptyState(
            title = stringResource(R.string.empty_customers_title),
            body = stringResource(R.string.empty_customers_body),
            actionText = stringResource(R.string.add_customer),
            onAction = onAddCustomer,
            icon = HisabIcons.Customer
        )
        filter == CustomerFilter.Outstanding -> EmptyState(
            title = stringResource(R.string.empty_outstanding_title),
            body = stringResource(R.string.empty_outstanding_body),
            icon = HisabIcons.Customer
        )
        filter == CustomerFilter.Zero -> EmptyState(
            title = stringResource(R.string.empty_zero_title),
            body = stringResource(R.string.empty_zero_body),
            icon = HisabIcons.Customer
        )
        else -> EmptyState(
            title = stringResource(R.string.empty_archived_title),
            body = stringResource(R.string.empty_archived_body),
            icon = HisabIcons.Customer
        )
    }
}

internal data class BalanceParts(
    val amount: String,
    val amountColor: Color,
    val captionRes: Int,
    val captionColor: Color
)

/** Positive = customer owes the shop (warm orange); zero = settled; negative = paid in advance (green). */
@Composable
internal fun balanceParts(balanceMinor: Long, currency: Currency): BalanceParts {
    val c = HisabTheme.colors
    return when {
        balanceMinor > 0 -> BalanceParts(Money.format(balanceMinor, currency), c.highlight, R.string.owes_you, c.textSecondary)
        balanceMinor == 0L -> BalanceParts(Money.format(0, currency), c.textSecondary, R.string.settled, c.success)
        else -> BalanceParts(Money.format(-balanceMinor, currency), c.success, R.string.advance_paid, c.success)
    }
}
