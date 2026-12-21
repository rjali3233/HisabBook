package com.hisabbook.app.ui.billing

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
import com.hisabbook.app.data.db.SaleItemRow
import com.hisabbook.app.data.repo.LedgerActionResult
import com.hisabbook.app.domain.BillNumber
import com.hisabbook.app.domain.Currency
import com.hisabbook.app.domain.Money
import com.hisabbook.app.domain.Quantity
import com.hisabbook.app.domain.SaleStatus
import com.hisabbook.app.ui.components.EmptyState
import com.hisabbook.app.ui.components.DateCorrectionDialog
import com.hisabbook.app.ui.components.dateCorrectionError
import com.hisabbook.app.data.db.DateCorrectionResult
import com.hisabbook.app.domain.isKnownTime
import com.hisabbook.app.ui.components.LoadingState
import com.hisabbook.app.ui.components.PremiumCard
import com.hisabbook.app.ui.components.ReasonDialog
import com.hisabbook.app.ui.components.ScreenTopBar
import com.hisabbook.app.ui.components.SecondaryActionButton
import com.hisabbook.app.ui.components.unitSnapshotName
import com.hisabbook.app.ui.customers.LabeledAmountRow
import com.hisabbook.app.ui.customers.reversalErrorText
import com.hisabbook.app.ui.i18n.formatDateTime
import com.hisabbook.app.ui.i18n.isolateLtr
import com.hisabbook.app.ui.theme.HisabText
import com.hisabbook.app.ui.theme.HisabTheme
import com.hisabbook.app.ui.icons.HisabIcons

@Composable
fun saleStatusLabel(status: SaleStatus): String = stringResource(
    when (status) {
        SaleStatus.PAID -> R.string.sale_status_paid
        SaleStatus.PARTIAL -> R.string.sale_status_partial
        SaleStatus.UNPAID -> R.string.sale_status_unpaid
        SaleStatus.REVERSED -> R.string.sale_status_reversed
    }
)

@Composable
fun saleStatusColor(status: SaleStatus): androidx.compose.ui.graphics.Color = when (status) {
    SaleStatus.PAID -> HisabTheme.colors.success
    SaleStatus.PARTIAL, SaleStatus.UNPAID -> HisabTheme.colors.warning
    SaleStatus.REVERSED -> HisabTheme.colors.danger
}

@Composable
fun BillDetailScreen(
    onBack: () -> Unit,
    onReceipt: (Long) -> Unit,
    viewModel: BillDetailViewModel = hiltViewModel()
) {
    val ui by viewModel.ui.collectAsStateWithLifecycle()
    val locale = LocalConfiguration.current.locales[0]
    val c = HisabTheme.colors
    var reverseOpen by remember { mutableStateOf(false) }
    var reverseResult by remember { mutableStateOf<LedgerActionResult?>(null) }
    var busy by remember { mutableStateOf(false) }
    var dateOpen by remember { mutableStateOf(false) }
    var dateResult by remember { mutableStateOf<DateCorrectionResult?>(null) }
    var dateBusy by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().background(c.background)) {
        val d = ui.detail
        ScreenTopBar(
            title = d?.let { BillNumber.format(it.summary.billNumber) } ?: stringResource(R.string.bill_details_title),
            onBack = onBack
        )
        when {
            !ui.loaded -> LoadingState()
            d == null -> EmptyState(
                title = stringResource(R.string.bill_details_title),
                body = stringResource(R.string.bill_not_found)
            )
            else -> {
                val s = d.summary
                val currency = Currency.fromCode(s.currencyCode)
                LazyColumn(
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        PremiumCard {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    BillNumber.format(s.billNumber),
                                    style = HisabText.sectionHeading,
                                    color = c.textPrimary,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(saleStatusLabel(s.status), style = HisabText.body, color = saleStatusColor(s.status))
                            }
                            Text(
                                stringResource(R.string.bill_date) + ": " +
                                    (if (isKnownTime(s.saleTime)) formatDateTime(s.saleTime, locale) else stringResource(R.string.date_unavailable)),
                                style = HisabText.supporting, color = c.textSecondary,
                                modifier = Modifier.padding(top = 4.dp)
                            )
                            if (s.saleTime != s.originalTime) {
                                // The date was corrected: show where it started and when the record was created.
                                Text(
                                    stringResource(R.string.bill_date_corrected_from, formatDateTime(s.originalTime, locale)),
                                    style = HisabText.metadata, color = c.warning
                                )
                            }
                            Text(
                                stringResource(R.string.bill_created_at, formatDateTime(s.createdAt, locale)),
                                style = HisabText.metadata, color = c.textSecondary
                            )
                            Text(
                                stringResource(R.string.bill_customer) + ": " +
                                    (s.customerName ?: stringResource(R.string.bill_no_customer)),
                                style = HisabText.supporting, color = c.textSecondary
                            )
                            if (!d.note.isNullOrBlank()) {
                                Text(
                                    stringResource(R.string.bill_note) + ": " + d.note,
                                    style = HisabText.supporting, color = c.textSecondary
                                )
                            }
                        }
                    }
                    if (s.status == SaleStatus.REVERSED) {
                        item {
                            Text(stringResource(R.string.bill_reversed_info), style = HisabText.body, color = c.danger)
                        }
                    }
                    item {
                        Text(stringResource(R.string.bill_items), style = HisabText.sectionHeading, color = c.textPrimary)
                    }
                    items(d.items, key = { it.lineNo }) { line -> BillLineCard(line, currency) }
                    item {
                        PremiumCard {
                            LabeledAmountRow(stringResource(R.string.bill_subtotal), Money.format(d.subtotalMinor, currency))
                            LabeledAmountRow(
                                stringResource(R.string.bill_discounts),
                                Money.format(d.itemDiscountMinor + d.billDiscountMinor, currency)
                            )
                            LabeledAmountRow(
                                stringResource(R.string.bill_grand_total), Money.format(s.totalMinor, currency), emphasized = true
                            )
                            LabeledAmountRow(stringResource(R.string.bill_paid), Money.format(s.paidMinor, currency))
                            LabeledAmountRow(stringResource(R.string.bill_remaining), Money.format(s.remainingMinor, currency))
                        }
                    }
                    item {
                        SecondaryActionButton(
                            stringResource(R.string.doc_receipt_action),
                            { onReceipt(s.id) },
                            Modifier.fillMaxWidth(),
                            icon = HisabIcons.Pdf
                        )
                    }
                    if (s.status != SaleStatus.REVERSED) {
                        item {
                            SecondaryActionButton(
                                stringResource(R.string.date_fix_action),
                                { dateResult = null; dateOpen = true },
                                Modifier.fillMaxWidth(),
                                icon = HisabIcons.Calendar
                            )
                        }
                        item {
                            SecondaryActionButton(
                                stringResource(R.string.bill_reverse_action),
                                { reverseResult = null; reverseOpen = true },
                                Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }
        }
    }

    if (dateOpen) {
        val current = ui.detail?.summary?.saleTime ?: 0L
        DateCorrectionDialog(
            currentEffectiveMillis = current,
            locale = locale,
            errorText = dateCorrectionError(dateResult),
            busy = dateBusy,
            onConfirm = { day, reason ->
                dateBusy = true
                viewModel.correctDate(day, reason) { r ->
                    dateBusy = false
                    if (r is DateCorrectionResult.Saved) { dateOpen = false; dateResult = null } else dateResult = r
                }
            },
            onDismiss = { dateOpen = false; dateResult = null }
        )
    }

    if (reverseOpen) {
        ReasonDialog(
            title = stringResource(R.string.reverse_bill_title),
            body = stringResource(R.string.reverse_bill_body),
            confirmText = stringResource(R.string.reverse),
            errorText = reversalErrorText(reverseResult),
            busy = busy,
            onConfirm = { reason ->
                busy = true
                viewModel.reverse(reason) { r ->
                    busy = false
                    if (r is LedgerActionResult.Success || r is LedgerActionResult.AlreadyDone) {
                        reverseOpen = false; reverseResult = null
                    } else reverseResult = r
                }
            },
            onDismiss = { reverseOpen = false; reverseResult = null }
        )
    }
}

@Composable
private fun BillLineCard(line: SaleItemRow, currency: Currency) {
    val c = HisabTheme.colors
    PremiumCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(line.productName, style = HisabText.body, color = c.textPrimary, modifier = Modifier.weight(1f))
            Text(Money.format(line.netMinor, currency).isolateLtr(), style = HisabText.money, color = c.textPrimary)
        }
        Text(
            stringResource(
                R.string.bill_item_line,
                Quantity.formatMilli(line.qtyMilli).isolateLtr(),
                unitSnapshotName(line.qtyUnitCode, line.qtyUnitName),
                Money.format(line.rateMinor, currency).isolateLtr(),
                unitSnapshotName(line.rateUnitCode, line.rateUnitName)
            ),
            style = HisabText.metadata,
            color = c.textSecondary
        )
        if (line.discountMinor > 0) {
            Text(
                stringResource(R.string.bill_item_discount) + ": " + Money.format(line.discountMinor, currency).isolateLtr(),
                style = HisabText.metadata, color = c.textSecondary
            )
        }
        if (line.priceOverridden) {
            Text(stringResource(R.string.bill_price_changed), style = HisabText.metadata, color = c.warning)
        }
    }
}
