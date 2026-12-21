package com.hisabbook.app.ui.inventory

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hisabbook.app.R
import com.hisabbook.app.domain.Quantity
import com.hisabbook.app.domain.StockMath
import com.hisabbook.app.domain.StockMovementType
import com.hisabbook.app.domain.StockPlan
import com.hisabbook.app.ui.components.HisabChip
import com.hisabbook.app.ui.components.LoadingState
import com.hisabbook.app.ui.components.PickerDialog
import com.hisabbook.app.ui.components.PickerRow
import com.hisabbook.app.ui.components.PremiumTextField
import com.hisabbook.app.ui.components.PrimaryActionButton
import com.hisabbook.app.ui.components.ScreenTopBar
import com.hisabbook.app.ui.components.SecondaryActionButton
import com.hisabbook.app.ui.components.SelectorField
import com.hisabbook.app.ui.components.unitDisplayName
import com.hisabbook.app.ui.theme.HisabText
import com.hisabbook.app.ui.theme.HisabTheme

@Composable
fun StockFormScreen(
    onDone: () -> Unit,
    viewModel: StockFormViewModel = hiltViewModel()
) {
    val s by viewModel.state.collectAsStateWithLifecycle()
    val units by viewModel.units.collectAsStateWithLifecycle()
    val allowNegative by viewModel.allowNegative.collectAsStateWithLifecycle()
    val c = HisabTheme.colors
    val type = viewModel.type
    var pickingUnit by remember { mutableStateOf(false) }

    LaunchedEffect(s.saved) { if (s.saved) onDone() }

    val title = stringResource(
        when (type) {
            StockMovementType.STOCK_OUT -> R.string.stock_out
            StockMovementType.ADJUSTMENT -> R.string.stock_adjust
            else -> R.string.stock_in
        }
    )

    Column(Modifier.fillMaxSize().background(c.background).imePadding()) {
        ScreenTopBar(title = title, subtitle = s.item?.product?.name, onBack = onDone)
        val item = s.item
        if (s.loading) {
            LoadingState()
            return@Column
        }
        if (item == null) {
            Text(
                stringResource(R.string.stock_not_tracked_body),
                style = HisabText.body, color = c.textSecondary, modifier = Modifier.padding(20.dp)
            )
            return@Column
        }
        val unit = s.unit ?: item.unit

        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp)
        ) {
            Text(
                stringResource(R.string.stock_current, qtyText(item.levelMilli, item.unit.symbol)),
                style = HisabText.body, color = c.textSecondary
            )
            Spacer(Modifier.height(16.dp))

            if (type == StockMovementType.ADJUSTMENT) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    HisabChip(stringResource(R.string.stock_adjust_increase), s.increase, { viewModel.onIncrease(true) })
                    HisabChip(stringResource(R.string.stock_adjust_decrease), !s.increase, { viewModel.onIncrease(false) })
                }
                Spacer(Modifier.height(12.dp))
            }

            PremiumTextField(
                value = s.quantity,
                onValueChange = viewModel::onQuantity,
                label = stringResource(R.string.label_required, stringResource(R.string.stock_quantity)),
                keyboardType = KeyboardType.Decimal,
                forceLtr = true,
                errorText = when {
                    s.quantityError || s.error == StockFormError.Quantity -> stringResource(R.string.stock_error_quantity)
                    s.error == StockFormError.Overflow -> stringResource(R.string.amount_too_large)
                    else -> null
                }
            )
            if (units.size > 1) {
                Spacer(Modifier.height(12.dp))
                SelectorField(
                    label = stringResource(R.string.stock_unit),
                    value = "${unitDisplayName(unit)} (${unit.symbol})",
                    onClick = { pickingUnit = true },
                    errorText = if (s.error == StockFormError.Unit) stringResource(R.string.stock_error_unit) else null
                )
            }
            Spacer(Modifier.height(12.dp))
            PremiumTextField(
                value = s.note,
                onValueChange = viewModel::onNote,
                label = stringResource(
                    if (type == StockMovementType.ADJUSTMENT) R.string.label_required else R.string.label_optional,
                    stringResource(if (type == StockMovementType.ADJUSTMENT) R.string.stock_reason else R.string.stock_note)
                ),
                singleLine = false,
                minLines = 2,
                errorText = if (s.noteError || s.error == StockFormError.Note) stringResource(R.string.stock_error_reason) else null
            )

            // Live result, computed with the same rules the save step applies.
            val qty = Quantity.parseMilli(s.quantity)
            if (qty != null && qty > 0) {
                val plan = StockMath.plan(
                    type, s.increase, qty, unit, item.unit, item.levelMilli, allowNegative,
                    s.note.ifBlank { "-" }
                )
                when (plan) {
                    is StockPlan.Ok -> Text(
                        stringResource(R.string.stock_after, qtyText(plan.levelAfterMilli, item.unit.symbol)),
                        style = HisabText.supporting,
                        color = if (plan.levelAfterMilli < 0) c.warning else c.highlight,
                        modifier = Modifier.padding(top = 10.dp, start = 4.dp)
                    )
                    is StockPlan.InsufficientStock -> Text(
                        stringResource(R.string.stock_error_insufficient, qtyText(plan.availableMilli, item.unit.symbol)),
                        style = HisabText.supporting, color = c.danger,
                        modifier = Modifier.padding(top = 10.dp, start = 4.dp)
                    )
                    else -> Unit
                }
            }
            if (s.error == StockFormError.Insufficient) {
                Text(
                    stringResource(R.string.stock_error_insufficient, qtyText(item.levelMilli, item.unit.symbol)),
                    style = HisabText.supporting, color = c.danger, modifier = Modifier.padding(top = 10.dp, start = 4.dp)
                )
            }
            if (s.error == StockFormError.Unavailable || s.error == StockFormError.Generic) {
                Text(
                    stringResource(R.string.stock_error_save),
                    style = HisabText.supporting, color = c.danger, modifier = Modifier.padding(top = 10.dp, start = 4.dp)
                )
            }
            Spacer(Modifier.height(16.dp))
        }

        Box(Modifier.fillMaxWidth().height(1.dp).background(c.border))
        Row(
            Modifier.fillMaxWidth().background(c.background).padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SecondaryActionButton(stringResource(R.string.cancel), onDone, Modifier.weight(1f), enabled = !s.saving)
            PrimaryActionButton(
                text = stringResource(if (s.saving) R.string.bill_saving else R.string.save),
                onClick = viewModel::save,
                modifier = Modifier.weight(1.4f),
                enabled = !s.saving
            )
        }
    }

    if (pickingUnit) {
        PickerDialog(title = stringResource(R.string.stock_unit), onDismiss = { pickingUnit = false }) {
            items(units.size) { i ->
                val u = units[i]
                PickerRow(
                    text = unitDisplayName(u), trailing = u.symbol, selected = u.id == (s.unit ?: s.item?.unit)?.id,
                    onClick = { viewModel.onUnit(u); pickingUnit = false }
                )
            }
        }
    }
}
