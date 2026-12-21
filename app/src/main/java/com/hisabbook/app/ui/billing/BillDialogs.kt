package com.hisabbook.app.ui.billing

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.hisabbook.app.R
import com.hisabbook.app.data.db.CategoryWithCount
import com.hisabbook.app.data.db.CustomerEntity
import com.hisabbook.app.data.db.CustomerSummary
import com.hisabbook.app.data.db.ProductSummary
import com.hisabbook.app.data.db.UnitEntity
import com.hisabbook.app.domain.BillCalculator
import com.hisabbook.app.domain.BillLine
import com.hisabbook.app.domain.Currency
import com.hisabbook.app.domain.Money
import com.hisabbook.app.domain.Quantity
import com.hisabbook.app.domain.UnitMath
import com.hisabbook.app.ui.components.HisabChip
import com.hisabbook.app.ui.components.MoneyInput
import com.hisabbook.app.ui.components.PickerDialog
import com.hisabbook.app.ui.components.PickerRow
import com.hisabbook.app.ui.components.PremiumTextField
import com.hisabbook.app.ui.components.PrimaryActionButton
import com.hisabbook.app.ui.components.SearchField
import com.hisabbook.app.ui.components.SecondaryActionButton
import com.hisabbook.app.ui.i18n.isolateLtr
import com.hisabbook.app.ui.theme.HisabRadius
import com.hisabbook.app.ui.theme.HisabText
import com.hisabbook.app.ui.theme.HisabTheme

@Composable
fun CustomerPickerDialog(
    query: String,
    onQuery: (String) -> Unit,
    customers: List<CustomerSummary>,
    selectedId: Long?,
    currency: Currency,
    onPick: (CustomerEntity?) -> Unit,
    onDismiss: () -> Unit
) {
    PickerDialog(title = stringResource(R.string.bill_pick_customer), onDismiss = onDismiss) {
        item(key = "search") {
            SearchField(
                value = query,
                onValueChange = onQuery,
                placeholder = stringResource(R.string.search_customers),
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
            )
        }
        item(key = "none") {
            PickerRow(
                text = stringResource(R.string.bill_no_customer),
                trailing = null,
                selected = selectedId == null,
                onClick = { onPick(null) }
            )
        }
        items(customers, key = { it.customer.id }) { row ->
            PickerRow(
                text = row.customer.name,
                trailing = Money.format(row.balanceMinor, currency),
                selected = row.customer.id == selectedId,
                onClick = { onPick(row.customer) }
            )
        }
    }
}

@Composable
fun ProductPickerDialog(
    query: String,
    onQuery: (String) -> Unit,
    categoryId: Long?,
    onCategory: (Long?) -> Unit,
    categories: List<CategoryWithCount>,
    products: List<ProductSummary>,
    currency: Currency,
    onPick: (ProductSummary) -> Unit,
    onDismiss: () -> Unit
) {
    val c = HisabTheme.colors
    PickerDialog(title = stringResource(R.string.bill_pick_product), onDismiss = onDismiss) {
        item(key = "search") {
            SearchField(
                value = query,
                onValueChange = onQuery,
                placeholder = stringResource(R.string.search_products),
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
            )
        }
        item(key = "chips") {
            Row(
                Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                HisabChip(stringResource(R.string.filter_all), categoryId == null, { onCategory(null) })
                categories.forEach { entry ->
                    HisabChip(entry.category.name, categoryId == entry.category.id, { onCategory(entry.category.id) })
                }
            }
        }
        if (products.isEmpty()) {
            item(key = "empty") {
                Text(
                    stringResource(R.string.bill_no_products),
                    style = HisabText.body,
                    color = c.textSecondary,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp)
                )
            }
        }
        items(products, key = { it.product.id }) { item ->
            PickerRow(
                text = item.product.name,
                trailing = Money.format(item.product.sellingPriceMinor, currency) + " / " + item.unit.symbol,
                selected = false,
                onClick = { onPick(item) }
            )
        }
    }
}

/**
 * Adds a product to the bill or edits an existing line. The shopkeeper picks the quantity and the unit it is sold
 * in (any unit that converts to the product's pricing unit), can discount the item, and can change the price for
 * this bill only. The item total shown is computed by the same calculator the database layer uses.
 */
@Composable
fun LineEditorDialog(
    initial: BillLine,
    isNew: Boolean,
    units: List<UnitEntity>,
    currency: Currency,
    onConfirm: (BillLine) -> Unit,
    onDismiss: () -> Unit
) {
    val c = HisabTheme.colors
    val shape = RoundedCornerShape(HisabRadius.card)
    var qtyText by remember { mutableStateOf(Quantity.formatMilli(initial.qtyMilli)) }
    var qtyUnit by remember { mutableStateOf(initial.qtyUnit) }
    var priceEditable by remember { mutableStateOf(initial.priceOverridden) }
    var rateText by remember { mutableStateOf(plainAmount(initial.rateMinor)) }
    var discountText by remember { mutableStateOf(if (initial.discountMinor == 0L) "" else plainAmount(initial.discountMinor)) }

    val qty = Quantity.parseMilli(qtyText)?.takeIf { it > 0 }
    val rate = if (priceEditable) Money.parseToMinor(rateText) else initial.catalogRateMinor
    val discount = if (discountText.isBlank()) 0L else Money.parseToMinor(discountText)
    val candidate = if (qty != null && rate != null && discount != null) {
        initial.copy(rateMinor = rate, qtyMilli = qty, qtyUnit = qtyUnit, discountMinor = discount)
    } else null
    val totals = candidate?.let { BillCalculator.compute(listOf(it), 0, 0, true) }
    val valid = totals != null && totals.isValid
    val compatible = remember(units, initial.unit) { UnitMath.compatibleUnits(initial.unit, units) }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .fillMaxWidth()
                .heightIn(max = 640.dp)
                .clip(shape)
                .background(c.elevated)
                .border(1.dp, c.border, shape)
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(initial.productName, style = HisabText.sectionHeading, color = c.textPrimary)
            Text(
                (Money.format(initial.catalogRateMinor, currency) + " / " + initial.unit.symbol).isolateLtr(),
                style = HisabText.supporting,
                color = c.textSecondary
            )

            PremiumTextField(
                value = qtyText,
                onValueChange = { qtyText = it.take(16) },
                label = stringResource(R.string.bill_quantity),
                keyboardType = KeyboardType.Decimal,
                forceLtr = true,
                errorText = if (qty == null) stringResource(R.string.bill_qty_error) else null
            )
            if (compatible.size > 1) {
                Text(stringResource(R.string.bill_sold_in), style = HisabText.metadata, color = c.textSecondary)
                Row(
                    Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    compatible.forEach { unit ->
                        HisabChip(unit.symbol, unit.id == qtyUnit.id, { qtyUnit = unit })
                    }
                }
            } else {
                Text(qtyUnit.symbol.isolateLtr(), style = HisabText.supporting, color = c.textSecondary)
            }

            if (!priceEditable) {
                SecondaryActionButton(
                    stringResource(R.string.bill_change_price),
                    { priceEditable = true },
                    Modifier.fillMaxWidth()
                )
            } else {
                MoneyInput(
                    value = rateText,
                    onValueChange = { rateText = it },
                    label = stringResource(R.string.bill_rate, initial.unit.symbol),
                    currencySymbol = currency.symbol,
                    errorText = if (rate == null) stringResource(R.string.bill_invalid_amount) else null
                )
            }

            MoneyInput(
                value = discountText,
                onValueChange = { discountText = it },
                label = stringResource(R.string.bill_item_discount),
                currencySymbol = currency.symbol,
                errorText = when {
                    discount == null -> stringResource(R.string.bill_invalid_amount)
                    totals != null && totals.issues.any { it.code == com.hisabbook.app.domain.BillIssueCode.ItemDiscountTooHigh } ->
                        stringResource(R.string.bill_issue_item_discount)
                    else -> null
                }
            )

            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.bill_item_total),
                    style = HisabText.body,
                    color = c.textSecondary,
                    modifier = Modifier.weight(1f)
                )
                val net = totals?.lines?.firstOrNull()?.netMinor
                Text(
                    (if (valid && net != null) Money.format(net, currency) else "—").isolateLtr(),
                    style = HisabText.sectionHeading,
                    color = c.textPrimary
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                SecondaryActionButton(stringResource(R.string.cancel), onDismiss, Modifier.weight(1f))
                PrimaryActionButton(
                    text = stringResource(if (isNew) R.string.bill_add_to_bill else R.string.bill_update_item),
                    onClick = { candidate?.let(onConfirm) },
                    modifier = Modifier.weight(1f),
                    enabled = valid
                )
            }
        }
    }
}

/** "170" or "42.5" from minor units, without currency symbol, for editing in a text field. */
internal fun plainAmount(minor: Long): String {
    val whole = minor / 100
    val frac = minor % 100
    return if (frac == 0L) whole.toString() else "$whole." + frac.toString().padStart(2, '0').trimEnd('0')
}
