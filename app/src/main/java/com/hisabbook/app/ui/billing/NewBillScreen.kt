package com.hisabbook.app.ui.billing

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hisabbook.app.R
import com.hisabbook.app.data.db.ProductSummary
import com.hisabbook.app.domain.BillIssue
import com.hisabbook.app.domain.BillIssueCode
import com.hisabbook.app.domain.BillLine
import com.hisabbook.app.domain.BillNumber
import com.hisabbook.app.domain.Currency
import com.hisabbook.app.domain.Money
import com.hisabbook.app.domain.Quantity
import com.hisabbook.app.ui.components.HisabChip
import com.hisabbook.app.ui.components.MoneyInput
import com.hisabbook.app.ui.components.PremiumCard
import com.hisabbook.app.ui.components.ConfirmFact
import com.hisabbook.app.ui.components.HistoricalConfirmDialog
import com.hisabbook.app.ui.components.PrimaryActionButton
import com.hisabbook.app.ui.components.TransactionDateField
import com.hisabbook.app.ui.components.backdateErrorText
import com.hisabbook.app.ui.components.SecondaryActionButton
import com.hisabbook.app.ui.components.SelectorField
import com.hisabbook.app.ui.i18n.isolateLtr
import com.hisabbook.app.ui.theme.HisabSizes
import com.hisabbook.app.ui.theme.HisabText
import com.hisabbook.app.ui.theme.HisabTheme
import com.hisabbook.app.ui.icons.HisabIcons
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.hisabbook.app.ui.components.ChoiceTile
import com.hisabbook.app.ui.components.StepButton
import com.hisabbook.app.ui.components.StatusChip

private sealed interface BillDialog {
    data object Customer : BillDialog
    data object Product : BillDialog
    data class Line(val line: BillLine, val isNew: Boolean) : BillDialog
}

@Composable
fun NewBillScreen(viewModel: NewBillViewModel = hiltViewModel()) {
    val s by viewModel.state.collectAsStateWithLifecycle()
    val currency by viewModel.currency.collectAsStateWithLifecycle()
    val units by viewModel.units.collectAsStateWithLifecycle()
    val customers by viewModel.customers.collectAsStateWithLifecycle()
    val balance by viewModel.selectedBalance.collectAsStateWithLifecycle()
    val products by viewModel.products.collectAsStateWithLifecycle()
    val categories by viewModel.categories.collectAsStateWithLifecycle()
    val customerQuery by viewModel.customerQuery.collectAsStateWithLifecycle()
    val productQuery by viewModel.productQuery.collectAsStateWithLifecycle()
    val productCategory by viewModel.productCategory.collectAsStateWithLifecycle()
    val c = HisabTheme.colors
    var dialog by remember { mutableStateOf<BillDialog?>(null) }
    val totals = s.totals()

    Column(Modifier.fillMaxSize().background(c.background).imePadding()) {
        Row(
            modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(HisabIcons.BillingFilled, contentDescription = null, tint = c.accent, modifier = Modifier.size(26.dp))
            Text(
                stringResource(R.string.new_bill_title),
                style = HisabText.screenTitle,
                color = c.textPrimary,
                modifier = Modifier.padding(start = 10.dp)
            )
        }

        val saved = s.saved
        if (saved != null) {
            SavedBillCard(saved, currency, onNewBill = viewModel::startNewBill)
            return@Column
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "customer") {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    SelectorField(
                        label = stringResource(R.string.bill_customer),
                        value = s.customer?.name ?: stringResource(R.string.bill_no_customer),
                        onClick = { dialog = BillDialog.Customer }
                    )
                    val owed = balance
                    if (s.customer != null && owed != null) {
                        Text(
                            stringResource(R.string.current_balance) + ": " + Money.format(owed, currency).isolateLtr(),
                            style = HisabText.supporting,
                            color = c.textSecondary,
                            modifier = Modifier.padding(start = 4.dp)
                        )
                    }
                }
            }

            item(key = "items_header") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        stringResource(R.string.bill_items),
                        style = HisabText.sectionHeading,
                        color = c.textPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    PrimaryActionButton(stringResource(R.string.bill_add_item), { dialog = BillDialog.Product }, icon = HisabIcons.Add)
                }
            }

            if (s.lines.isEmpty()) {
                item(key = "empty") {
                    Text(stringResource(R.string.bill_no_items), style = HisabText.body, color = c.textSecondary)
                }
            }
            items(s.lines, key = { it.key }) { line ->
                val lineNet = totals.lines.firstOrNull { it.key == line.key }?.netMinor ?: 0L
                BillLineCard(
                    line = line,
                    netMinor = lineNet,
                    currency = currency,
                    onEdit = { dialog = BillDialog.Line(line, isNew = false) },
                    onRemove = { viewModel.removeLine(line.key) },
                    onStep = { delta -> viewModel.upsertLine(line.copy(qtyMilli = (line.qtyMilli + delta).coerceAtLeast(STEP_MILLI))) }
                )
            }

            item(key = "discount") {
                MoneyInput(
                    value = s.billDiscountText,
                    onValueChange = viewModel::onBillDiscountText,
                    label = stringResource(R.string.bill_discount),
                    currencySymbol = currency.symbol,
                    errorText = when {
                        s.discountInvalid -> stringResource(R.string.bill_invalid_amount)
                        s.showErrors && totals.issues.any { it.code == BillIssueCode.BillDiscountTooHigh } ->
                            stringResource(R.string.bill_issue_bill_discount)
                        else -> null
                    }
                )
            }

            item(key = "payment") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.bill_payment), style = HisabText.sectionHeading, color = c.textPrimary)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ChoiceTile(HisabIcons.Cash, stringResource(R.string.bill_mode_full), s.mode == PaymentMode.Full,
                            { viewModel.setMode(PaymentMode.Full) }, Modifier.weight(1f))
                        ChoiceTile(HisabIcons.Udhaar, stringResource(R.string.bill_mode_credit), s.mode == PaymentMode.Credit,
                            { viewModel.setMode(PaymentMode.Credit) }, Modifier.weight(1f))
                        ChoiceTile(HisabIcons.Payment, stringResource(R.string.bill_mode_partial), s.mode == PaymentMode.Partial,
                            { viewModel.setMode(PaymentMode.Partial) }, Modifier.weight(1f))
                    }
                    if (s.mode == PaymentMode.Partial) {
                        MoneyInput(
                            value = s.paidText,
                            onValueChange = viewModel::onPaidText,
                            label = stringResource(R.string.bill_amount_received),
                            currencySymbol = currency.symbol,
                            errorText = when {
                                s.paidInvalid -> stringResource(R.string.bill_invalid_amount)
                                totals.issues.any { it.code == BillIssueCode.PaidExceedsTotal } ->
                                    stringResource(R.string.bill_issue_paid_exceeds)
                                else -> null
                            }
                        )
                    }
                    if (s.mode != PaymentMode.Full && s.customer == null) {
                        Text(
                            stringResource(R.string.bill_issue_customer_required),
                            style = HisabText.supporting,
                            color = c.warning
                        )
                    }
                }
            }

            item(key = "date") {
                TransactionDateField(
                    date = s.date,
                    time = s.time,
                    onDateChange = viewModel::onDate,
                    onTimeChange = viewModel::onTime,
                    label = stringResource(R.string.bill_date_label),
                    errorText = backdateErrorText(s.dateProblem)
                )
            }

            item(key = "summary") {
                SummaryCard(s, totals.subtotalMinor, totals.discountsMinor, totals.grandTotalMinor, totals.paidMinor, totals.remainingMinor, currency,
                    balanceBefore = balance)
            }

            if (s.showErrors) {
                val issues = (totals.issues + s.serverIssues).distinctBy { it.code to it.lineKey }
                    .filterNot { it.code == BillIssueCode.BillDiscountTooHigh || it.code == BillIssueCode.PaidExceedsTotal }
                if (issues.isNotEmpty()) {
                    item(key = "errors") {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            issues.forEach { Text(issueText(it), style = HisabText.supporting, color = c.danger) }
                        }
                    }
                }
            }
            if (s.saveFailed) {
                item(key = "failed") {
                    Text(stringResource(R.string.bill_save_failed), style = HisabText.supporting, color = c.danger)
                }
            }
        }

        // Checkout bar: the live total stays visible while the list scrolls, next to the Save button.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(c.surface)
                .border(1.dp, c.border)
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f).padding(end = 12.dp)) {
                Text(stringResource(R.string.bill_bar_total), style = HisabText.metadata, color = c.textSecondary)
                Text(
                    Money.format(totals.grandTotalMinor, currency).isolateLtr(),
                    style = HisabText.money.copy(fontSize = 20.sp, fontWeight = FontWeight.Bold),
                    color = c.highlight,
                    maxLines = 1
                )
            }
            PrimaryActionButton(
                text = stringResource(if (s.saving) R.string.bill_saving else R.string.bill_save),
                onClick = viewModel::save,
                modifier = Modifier.weight(1.2f),
                enabled = !s.saving,
                icon = HisabIcons.Check
            )
        }
    }

    if (s.confirming) {
        val locale = androidx.compose.ui.platform.LocalConfiguration.current.locales[0]
        val facts = listOfNotNull(
            ConfirmFact(
                stringResource(R.string.confirm_customer),
                s.customer?.name ?: stringResource(R.string.tx_walk_in)
            ),
            ConfirmFact(stringResource(R.string.confirm_bill_total), Money.format(totals.grandTotalMinor, currency).isolateLtr()),
            if (totals.remainingMinor > 0) ConfirmFact(
                stringResource(R.string.confirm_bill_credit), Money.format(totals.remainingMinor, currency).isolateLtr()
            ) else null,
            ConfirmFact(stringResource(R.string.confirm_sale_date), com.hisabbook.app.ui.i18n.formatLocalDate(s.date, locale))
        )
        HistoricalConfirmDialog(
            title = stringResource(R.string.confirm_bill_title),
            facts = facts,
            note = stringResource(R.string.confirm_bill_note, com.hisabbook.app.ui.i18n.formatLocalDate(java.time.LocalDate.now(), locale)),
            confirmText = stringResource(R.string.confirm_save),
            busy = s.saving,
            onConfirm = viewModel::confirmHistorical,
            onDismiss = viewModel::dismissConfirm
        )
    }

    when (val d = dialog) {
        null -> Unit
        BillDialog.Customer -> CustomerPickerDialog(
            query = customerQuery,
            onQuery = { viewModel.customerQuery.value = it },
            customers = customers,
            selectedId = s.customer?.id,
            currency = currency,
            onPick = { viewModel.selectCustomer(it); dialog = null },
            onDismiss = { dialog = null }
        )
        BillDialog.Product -> ProductPickerDialog(
            query = productQuery,
            onQuery = { viewModel.productQuery.value = it },
            categoryId = productCategory,
            onCategory = { viewModel.productCategory.value = it },
            categories = categories,
            products = products,
            currency = currency,
            onPick = { dialog = BillDialog.Line(newLineFor(it), isNew = true) },
            onDismiss = { dialog = null }
        )
        is BillDialog.Line -> LineEditorDialog(
            initial = d.line,
            isNew = d.isNew,
            units = units,
            currency = currency,
            onConfirm = { viewModel.upsertLine(it); dialog = null },
            onDismiss = { dialog = null }
        )
    }
}

/** A new line starts at one pricing unit (1 kg, 1 piece, ...) at the product's current price. */
private fun newLineFor(p: ProductSummary) = BillLine(
    key = 0,
    productId = p.product.id,
    productName = p.product.name,
    unit = p.unit,
    rateMinor = p.product.sellingPriceMinor,
    catalogRateMinor = p.product.sellingPriceMinor,
    qtyMilli = 1000,
    qtyUnit = p.unit,
    discountMinor = 0,
    purchasePriceMinor = p.product.purchasePriceMinor,
    trackStock = p.product.trackStock
)

/** Quantity step used by the inline - / + buttons: one whole unit of the line's quantity unit. Exact values: open the line. */
private const val STEP_MILLI = 1000L

@Composable
private fun BillLineCard(
    line: BillLine,
    netMinor: Long,
    currency: Currency,
    onEdit: () -> Unit,
    onRemove: () -> Unit,
    onStep: (deltaMilli: Long) -> Unit
) {
    val c = HisabTheme.colors
    PremiumCard(onClick = onEdit) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    line.productName,
                    style = HisabText.body.copy(fontWeight = FontWeight.SemiBold),
                    color = c.textPrimary, maxLines = 2, overflow = TextOverflow.Ellipsis
                )
                Text(
                    (Money.format(line.rateMinor, currency) + " / " + line.unit.symbol).isolateLtr(),
                    style = HisabText.supporting,
                    color = c.textSecondary
                )
                if (line.priceOverridden) {
                    StatusChip(stringResource(R.string.bill_price_changed), c.warning, Modifier.padding(top = 4.dp))
                }
                if (line.discountMinor > 0) {
                    Text(
                        (stringResource(R.string.bill_item_discount) + ": -" + Money.format(line.discountMinor, currency)).isolateLtr(),
                        style = HisabText.metadata,
                        color = c.textSecondary
                    )
                }
            }
            Text(Money.format(netMinor, currency).isolateLtr(), style = HisabText.money.copy(fontWeight = FontWeight.Bold), color = c.textPrimary)
            Box(
                Modifier.size(HisabSizes.minTouchTarget).clickable(role = Role.Button, onClick = onRemove),
                contentAlignment = Alignment.Center
            ) {
                Icon(HisabIcons.Delete, contentDescription = stringResource(R.string.bill_remove_item), tint = c.danger)
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            StepButton(HisabIcons.Minus, stringResource(R.string.bill_qty_decrease), { onStep(-STEP_MILLI) }, enabled = line.qtyMilli > STEP_MILLI)
            Text(
                (Quantity.formatMilli(line.qtyMilli) + " " + line.qtyUnit.symbol).isolateLtr(),
                style = HisabText.money.copy(fontSize = 17.sp, fontWeight = FontWeight.Bold),
                color = c.textPrimary,
                textAlign = TextAlign.Center,
                modifier = Modifier.widthIn(min = 96.dp).padding(horizontal = 12.dp)
            )
            StepButton(HisabIcons.Add, stringResource(R.string.bill_qty_increase), { onStep(STEP_MILLI) })
        }
    }
}

@Composable
private fun SummaryRow(label: String, value: String, emphasis: Boolean = false, valueColor: androidx.compose.ui.graphics.Color? = null) {
    val c = HisabTheme.colors
    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            label,
            style = if (emphasis) HisabText.sectionHeading else HisabText.body,
            color = if (emphasis) c.textPrimary else c.textSecondary,
            modifier = Modifier.weight(1f)
        )
        Text(
            value.isolateLtr(),
            style = if (emphasis) HisabText.sectionHeading else HisabText.money,
            color = valueColor ?: c.textPrimary
        )
    }
}

@Composable
private fun SummaryCard(
    s: NewBillState,
    subtotal: Long,
    discounts: Long,
    grand: Long,
    paid: Long,
    remaining: Long,
    currency: Currency,
    balanceBefore: Long?
) {
    val c = HisabTheme.colors
    PremiumCard {
        SummaryRow(stringResource(R.string.bill_subtotal), Money.format(subtotal, currency))
        if (discounts > 0) {
            SummaryRow(stringResource(R.string.bill_discounts), "-" + Money.format(discounts, currency))
        }
        SummaryRow(stringResource(R.string.bill_grand_total), Money.format(grand, currency), emphasis = true)
        Spacer(Modifier.size(4.dp))
        SummaryRow(stringResource(R.string.bill_paid), Money.format(paid, currency), valueColor = c.success)
        SummaryRow(
            stringResource(R.string.bill_remaining),
            Money.format(remaining, currency),
            valueColor = if (remaining > 0) c.warning else c.textPrimary
        )
        if (s.customer != null && balanceBefore != null && remaining > 0) {
            SummaryRow(stringResource(R.string.bill_balance_after), Money.format(balanceBefore + remaining, currency))
        }
    }
}

@Composable
private fun SavedBillCard(saved: SavedBill, currency: Currency, onNewBill: () -> Unit) {
    val c = HisabTheme.colors
    Column(Modifier.padding(horizontal = 20.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        PremiumCard {
            Text(stringResource(R.string.bill_saved_title), style = HisabText.sectionHeading, color = c.success)
            Text(
                BillNumber.format(saved.billNumber),
                style = HisabText.screenTitle,
                color = c.textPrimary,
                modifier = Modifier.padding(top = 4.dp)
            )
            if (saved.customerName != null) {
                Text(saved.customerName, style = HisabText.body, color = c.textSecondary)
            }
            Spacer(Modifier.size(8.dp))
            SummaryRow(stringResource(R.string.bill_grand_total), Money.format(saved.totalMinor, currency), emphasis = true)
            SummaryRow(stringResource(R.string.bill_paid), Money.format(saved.paidMinor, currency), valueColor = c.success)
            SummaryRow(
                stringResource(R.string.bill_remaining),
                Money.format(saved.remainingMinor, currency),
                valueColor = if (saved.remainingMinor > 0) c.warning else c.textPrimary
            )
        }
        PrimaryActionButton(stringResource(R.string.bill_new), onNewBill, Modifier.fillMaxWidth())
    }
}

@Composable
private fun issueText(issue: BillIssue): String = stringResource(
    when (issue.code) {
        BillIssueCode.NoItems -> R.string.bill_issue_no_items
        BillIssueCode.InvalidQuantity -> R.string.bill_issue_invalid_quantity
        BillIssueCode.UnitMismatch -> R.string.bill_issue_unit_mismatch
        BillIssueCode.ItemDiscountTooHigh -> R.string.bill_issue_item_discount
        BillIssueCode.BillDiscountTooHigh -> R.string.bill_issue_bill_discount
        BillIssueCode.PaidExceedsTotal -> R.string.bill_issue_paid_exceeds
        BillIssueCode.CustomerRequired -> R.string.bill_issue_customer_required
        BillIssueCode.CustomerUnavailable -> R.string.bill_issue_customer_unavailable
        BillIssueCode.TotalNotPositive -> R.string.bill_issue_total_not_positive
        BillIssueCode.AmountTooLarge -> R.string.bill_issue_too_large
        BillIssueCode.InsufficientStock -> R.string.bill_issue_insufficient_stock
        BillIssueCode.InvalidDate -> R.string.backdate_error_future
    }
)
