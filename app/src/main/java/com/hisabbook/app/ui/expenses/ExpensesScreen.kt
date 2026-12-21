package com.hisabbook.app.ui.expenses

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hisabbook.app.R
import com.hisabbook.app.domain.ExpenseProblem
import com.hisabbook.app.domain.ExpenseRecord
import com.hisabbook.app.domain.ExpenseStatus
import com.hisabbook.app.domain.Money
import com.hisabbook.app.domain.isKnownTime
import com.hisabbook.app.ui.components.DateRangeFilter
import com.hisabbook.app.ui.components.EmptyState
import com.hisabbook.app.ui.components.LoadingState
import com.hisabbook.app.ui.components.PremiumCard
import com.hisabbook.app.ui.components.PremiumTextField
import com.hisabbook.app.ui.components.PrimaryActionButton
import com.hisabbook.app.ui.components.ReasonDialog
import com.hisabbook.app.ui.components.ReportPresets
import com.hisabbook.app.ui.components.ScreenTopBar
import com.hisabbook.app.ui.components.SecondaryActionButton
import com.hisabbook.app.ui.components.TransactionDateField
import com.hisabbook.app.ui.i18n.formatDate
import com.hisabbook.app.ui.i18n.isolateLtr
import com.hisabbook.app.ui.theme.HisabText
import com.hisabbook.app.ui.theme.HisabTheme
<<<<<<< HEAD
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import com.hisabbook.app.ui.components.CardActionButton
import com.hisabbook.app.ui.components.CardTitle
import com.hisabbook.app.ui.components.FormSectionLabel
import com.hisabbook.app.ui.components.HisabChip
import com.hisabbook.app.ui.components.StatusChip
import com.hisabbook.app.ui.icons.HisabIcons
import com.hisabbook.app.ui.theme.HisabRadius

/**
 * Expenses: add (with a business date, backdating allowed), list by date range, void with a reason.
 * A posted expense is never hard-deleted; a void keeps the row and removes it from every total.
 */
@Composable
fun ExpensesScreen(onBack: () -> Unit, viewModel: ExpensesViewModel = hiltViewModel()) {
    val c = HisabTheme.colors
    val locale = LocalConfiguration.current.locales[0]
    val context = LocalContext.current
    val list by viewModel.list.collectAsStateWithLifecycle()
    val summary by viewModel.summary.collectAsStateWithLifecycle()
    val form by viewModel.form.collectAsStateWithLifecycle()
    val currency by viewModel.currency.collectAsStateWithLifecycle()
    val selection by viewModel.selection.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val recent by viewModel.recentCategories.collectAsStateWithLifecycle()
    var voidTarget by remember { mutableStateOf<ExpenseRecord?>(null) }
    var voidBusy by remember { mutableStateOf(false) }
    var voidMissing by remember { mutableStateOf(false) }

    val msg = message
    val msgText = msg?.let { stringResource(it.textRes) }
    LaunchedEffect(msg) {
        if (msgText != null) {
            Toast.makeText(context, msgText, Toast.LENGTH_SHORT).show()
            viewModel.messageShown()
        }
    }

    Column(Modifier.fillMaxSize().background(c.background)) {
        ScreenTopBar(title = stringResource(R.string.expenses_title), onBack = onBack)
        LazyColumn(
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                DateRangeFilter(
                    selection = selection, onSelect = viewModel::select,
                    presets = ReportPresets, onClear = viewModel::clearFilter
                )
            }
            item {
                PremiumCard(shape = RoundedCornerShape(HisabRadius.balanceCard)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier.size(36.dp).clip(CircleShape).background(c.accent.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) { Icon(HisabIcons.Expense, null, tint = c.accent, modifier = Modifier.size(20.dp)) }
                        Spacer(Modifier.width(10.dp))
                        Text(
                            stringResource(R.string.expense_total_period),
                            style = HisabText.supporting, color = c.textSecondary, modifier = Modifier.weight(1f)
                        )
                        if (summary.tracked) {
                            StatusChip(stringResource(R.string.expense_count_line, summary.activeCount), c.textSecondary)
                        }
                    }
                    if (!summary.tracked) {
                        Text(
                            stringResource(R.string.not_tracked_yet), style = HisabText.sectionHeading, color = c.textSecondary,
                            modifier = Modifier.padding(top = 10.dp)
                        )
                        Text(stringResource(R.string.expenses_empty_body), style = HisabText.metadata, color = c.textSecondary, modifier = Modifier.padding(top = 6.dp))
                    } else {
                        Text(
                            Money.format(summary.totalMinor, currency).isolateLtr(),
                            style = HisabText.dashboardBalance, color = c.textPrimary, maxLines = 1,
                            modifier = Modifier.padding(top = 10.dp)
                        )
                        if (summary.voidedCount > 0) {
                            Text(
                                stringResource(R.string.expense_voided_note, summary.voidedCount, Money.format(summary.voidedMinor, currency)),
                                style = HisabText.metadata, color = c.danger, modifier = Modifier.padding(top = 6.dp)
                            )
                        }
                    }
                }
            }
            if (form.open) {
                item {
                    PremiumCard {
                        CardTitle(stringResource(R.string.expenses_add), HisabIcons.Add, c.accent)
                        Spacer(Modifier.height(16.dp))
                        FormSectionLabel(stringResource(R.string.form_required_section))
                        Spacer(Modifier.height(10.dp))
                        PremiumTextField(
                            value = form.amount, onValueChange = viewModel::onAmount,
                            label = stringResource(R.string.expense_amount), prefix = currency.symbol,
                            keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal, forceLtr = true,
                            enabled = !form.saving,
                            errorText = when {
                                ExpenseProblem.AmountInvalid in form.problems -> stringResource(R.string.expense_err_amount)
                                ExpenseProblem.AmountTooLarge in form.problems -> stringResource(R.string.expense_err_amount_large)
                                else -> null
                            }
                        )
                        Spacer(Modifier.height(12.dp))
                        PremiumTextField(
                            value = form.category, onValueChange = viewModel::onCategory,
                            label = stringResource(R.string.expense_category), enabled = !form.saving,
                            errorText = when {
                                ExpenseProblem.CategoryMissing in form.problems -> stringResource(R.string.expense_err_category)
                                ExpenseProblem.CategoryTooLong in form.problems -> stringResource(R.string.expense_err_category_long)
                                else -> null
                            }
                        )
                        if (recent.isNotEmpty()) {
                            Row(
                                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(top = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                recent.take(5).forEach { cat ->
                                    HisabChip(cat, selected = form.category == cat, onClick = { if (!form.saving) viewModel.onCategory(cat) })
                                }
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        TransactionDateField(
                            date = form.date, time = form.time,
                            onDateChange = viewModel::onDate, onTimeChange = viewModel::onTime,
                            label = stringResource(R.string.expense_date_label),
                            errorText = when {
                                ExpenseProblem.DateInFuture in form.problems -> stringResource(R.string.backdate_error_future)
                                ExpenseProblem.DateTooOld in form.problems -> stringResource(R.string.backdate_error_too_old)
                                ExpenseProblem.DateMissing in form.problems -> stringResource(R.string.backdate_error_missing)
                                else -> null
                            }
                        )
                        Spacer(Modifier.height(20.dp))
                        FormSectionLabel(stringResource(R.string.form_optional_section))
                        Spacer(Modifier.height(10.dp))
                        PremiumTextField(
                            value = form.description, onValueChange = viewModel::onDescription,
                            label = stringResource(R.string.label_optional, stringResource(R.string.expense_description)),
                            singleLine = false, minLines = 2, enabled = !form.saving,
                            errorText = if (ExpenseProblem.DescriptionTooLong in form.problems) stringResource(R.string.expense_err_description) else null
                        )
                        Spacer(Modifier.height(16.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            SecondaryActionButton(stringResource(R.string.cancel), viewModel::closeForm, Modifier.weight(1f), enabled = !form.saving)
                            PrimaryActionButton(stringResource(R.string.expense_save), viewModel::save, Modifier.weight(1f), enabled = !form.saving, icon = HisabIcons.Check)
                        }
                    }
                }
            } else {
                item { PrimaryActionButton(stringResource(R.string.expenses_add), viewModel::openForm, Modifier.fillMaxWidth(), icon = HisabIcons.Add) }
            }
            val rows = list
            when {
                rows == null -> item { LoadingState() }
                rows.isEmpty() -> item {
                    com.hisabbook.app.ui.home.InlineEmpty(
                        title = stringResource(if (summary.tracked) R.string.expenses_none_in_period else R.string.expenses_empty_title),
                        body = stringResource(R.string.expenses_empty_body),
                        actionText = null,
                        onAction = null
                    )
                }
                else -> items(rows, key = { it.id }) { e ->
                    ExpenseCard(e, currency, locale) { voidTarget = e; voidMissing = false }
                }
            }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }

    voidTarget?.let { target ->
        ReasonDialog(
            title = stringResource(R.string.expense_void_title),
            body = stringResource(R.string.expense_void_body),
            confirmText = stringResource(R.string.expense_void_confirm),
            errorText = if (voidMissing) stringResource(R.string.reason_too_short) else null,
            busy = voidBusy,
            onConfirm = { reason ->
                voidBusy = true
                voidMissing = false
                viewModel.void(target.id, reason) { missing ->
                    voidBusy = false
                    if (missing) voidMissing = true else voidTarget = null
                }
            },
            onDismiss = { voidTarget = null }
        )
    }
}

@Composable
private fun ExpenseCard(e: ExpenseRecord, currency: com.hisabbook.app.domain.Currency, locale: java.util.Locale, onVoid: () -> Unit) {
    val c = HisabTheme.colors
    val voided = e.status == ExpenseStatus.Voided
    val tint = if (voided) c.danger else c.accent
    PremiumCard {
        Row(verticalAlignment = Alignment.Top) {
            Box(
                Modifier.size(40.dp).clip(CircleShape).background(tint.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) { Icon(HisabIcons.Expense, null, tint = tint, modifier = Modifier.size(20.dp)) }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f).padding(end = 12.dp)) {
                Text(e.category, style = HisabText.body.copy(fontWeight = FontWeight.SemiBold), color = if (voided) c.textSecondary else c.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    if (isKnownTime(e.time)) formatDate(e.time, locale) else stringResource(R.string.date_unavailable),
                    style = HisabText.metadata, color = c.textSecondary
                )
                if (!e.description.isNullOrBlank()) {
                    Text(e.description, style = HisabText.supporting, color = c.textSecondary, maxLines = 3, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp))
                }
                if (voided) {
                    StatusChip(stringResource(R.string.expense_voided_badge), c.danger, Modifier.padding(top = 6.dp), icon = HisabIcons.Error)
                    if (!e.voidReason.isNullOrBlank()) {
                        Text(stringResource(R.string.expense_void_reason_line, e.voidReason), style = HisabText.metadata, color = c.textSecondary, modifier = Modifier.padding(top = 4.dp))
                    }
                }
            }
            Text(
                Money.format(e.amountMinor, currency).isolateLtr(),
                style = HisabText.money.copy(fontWeight = FontWeight.Bold),
                color = if (voided) c.textSecondary else c.textPrimary, maxLines = 1
            )
        }
        if (!voided) {
            Spacer(Modifier.height(4.dp))
            Box(Modifier.fillMaxWidth().height(1.dp).background(c.border))
            CardActionButton(HisabIcons.Undo, stringResource(R.string.expense_void), onVoid, tint = c.danger)
=======
<<<<<<< HEAD
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import com.hisabbook.app.ui.components.CardActionButton
import com.hisabbook.app.ui.components.CardTitle
import com.hisabbook.app.ui.components.FormSectionLabel
import com.hisabbook.app.ui.components.HisabChip
import com.hisabbook.app.ui.components.StatusChip
import com.hisabbook.app.ui.icons.HisabIcons
import com.hisabbook.app.ui.theme.HisabRadius

/**
 * Expenses: add (with a business date, backdating allowed), list by date range, void with a reason.
 * A posted expense is never hard-deleted; a void keeps the row and removes it from every total.
 */
@Composable
fun ExpensesScreen(onBack: () -> Unit, viewModel: ExpensesViewModel = hiltViewModel()) {
    val c = HisabTheme.colors
    val locale = LocalConfiguration.current.locales[0]
    val context = LocalContext.current
    val list by viewModel.list.collectAsStateWithLifecycle()
    val summary by viewModel.summary.collectAsStateWithLifecycle()
    val form by viewModel.form.collectAsStateWithLifecycle()
    val currency by viewModel.currency.collectAsStateWithLifecycle()
    val selection by viewModel.selection.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val recent by viewModel.recentCategories.collectAsStateWithLifecycle()
    var voidTarget by remember { mutableStateOf<ExpenseRecord?>(null) }
    var voidBusy by remember { mutableStateOf(false) }
    var voidMissing by remember { mutableStateOf(false) }

    val msg = message
    val msgText = msg?.let { stringResource(it.textRes) }
    LaunchedEffect(msg) {
        if (msgText != null) {
            Toast.makeText(context, msgText, Toast.LENGTH_SHORT).show()
            viewModel.messageShown()
        }
    }

    Column(Modifier.fillMaxSize().background(c.background)) {
        ScreenTopBar(title = stringResource(R.string.expenses_title), onBack = onBack)
        LazyColumn(
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                DateRangeFilter(
                    selection = selection, onSelect = viewModel::select,
                    presets = ReportPresets, onClear = viewModel::clearFilter
                )
            }
            item {
                PremiumCard(shape = RoundedCornerShape(HisabRadius.balanceCard)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier.size(36.dp).clip(CircleShape).background(c.accent.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) { Icon(HisabIcons.Expense, null, tint = c.accent, modifier = Modifier.size(20.dp)) }
                        Spacer(Modifier.width(10.dp))
                        Text(
                            stringResource(R.string.expense_total_period),
                            style = HisabText.supporting, color = c.textSecondary, modifier = Modifier.weight(1f)
                        )
                        if (summary.tracked) {
                            StatusChip(stringResource(R.string.expense_count_line, summary.activeCount), c.textSecondary)
                        }
                    }
                    if (!summary.tracked) {
                        Text(
                            stringResource(R.string.not_tracked_yet), style = HisabText.sectionHeading, color = c.textSecondary,
                            modifier = Modifier.padding(top = 10.dp)
                        )
                        Text(stringResource(R.string.expenses_empty_body), style = HisabText.metadata, color = c.textSecondary, modifier = Modifier.padding(top = 6.dp))
                    } else {
                        Text(
                            Money.format(summary.totalMinor, currency).isolateLtr(),
                            style = HisabText.dashboardBalance, color = c.textPrimary, maxLines = 1,
                            modifier = Modifier.padding(top = 10.dp)
                        )
                        if (summary.voidedCount > 0) {
                            Text(
                                stringResource(R.string.expense_voided_note, summary.voidedCount, Money.format(summary.voidedMinor, currency)),
                                style = HisabText.metadata, color = c.danger, modifier = Modifier.padding(top = 6.dp)
                            )
                        }
                    }
                }
            }
            if (form.open) {
                item {
                    PremiumCard {
                        CardTitle(stringResource(R.string.expenses_add), HisabIcons.Add, c.accent)
                        Spacer(Modifier.height(16.dp))
                        FormSectionLabel(stringResource(R.string.form_required_section))
                        Spacer(Modifier.height(10.dp))
                        PremiumTextField(
                            value = form.amount, onValueChange = viewModel::onAmount,
                            label = stringResource(R.string.expense_amount), prefix = currency.symbol,
                            keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal, forceLtr = true,
                            enabled = !form.saving,
                            errorText = when {
                                ExpenseProblem.AmountInvalid in form.problems -> stringResource(R.string.expense_err_amount)
                                ExpenseProblem.AmountTooLarge in form.problems -> stringResource(R.string.expense_err_amount_large)
                                else -> null
                            }
                        )
                        Spacer(Modifier.height(12.dp))
                        PremiumTextField(
                            value = form.category, onValueChange = viewModel::onCategory,
                            label = stringResource(R.string.expense_category), enabled = !form.saving,
                            errorText = when {
                                ExpenseProblem.CategoryMissing in form.problems -> stringResource(R.string.expense_err_category)
                                ExpenseProblem.CategoryTooLong in form.problems -> stringResource(R.string.expense_err_category_long)
                                else -> null
                            }
                        )
                        if (recent.isNotEmpty()) {
                            Row(
                                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(top = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                recent.take(5).forEach { cat ->
                                    HisabChip(cat, selected = form.category == cat, onClick = { if (!form.saving) viewModel.onCategory(cat) })
                                }
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        TransactionDateField(
                            date = form.date, time = form.time,
                            onDateChange = viewModel::onDate, onTimeChange = viewModel::onTime,
                            label = stringResource(R.string.expense_date_label),
                            errorText = when {
                                ExpenseProblem.DateInFuture in form.problems -> stringResource(R.string.backdate_error_future)
                                ExpenseProblem.DateTooOld in form.problems -> stringResource(R.string.backdate_error_too_old)
                                ExpenseProblem.DateMissing in form.problems -> stringResource(R.string.backdate_error_missing)
                                else -> null
                            }
                        )
                        Spacer(Modifier.height(20.dp))
                        FormSectionLabel(stringResource(R.string.form_optional_section))
                        Spacer(Modifier.height(10.dp))
                        PremiumTextField(
                            value = form.description, onValueChange = viewModel::onDescription,
                            label = stringResource(R.string.label_optional, stringResource(R.string.expense_description)),
                            singleLine = false, minLines = 2, enabled = !form.saving,
                            errorText = if (ExpenseProblem.DescriptionTooLong in form.problems) stringResource(R.string.expense_err_description) else null
                        )
                        Spacer(Modifier.height(16.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            SecondaryActionButton(stringResource(R.string.cancel), viewModel::closeForm, Modifier.weight(1f), enabled = !form.saving)
                            PrimaryActionButton(stringResource(R.string.expense_save), viewModel::save, Modifier.weight(1f), enabled = !form.saving, icon = HisabIcons.Check)
                        }
                    }
                }
            } else {
                item { PrimaryActionButton(stringResource(R.string.expenses_add), viewModel::openForm, Modifier.fillMaxWidth(), icon = HisabIcons.Add) }
            }
            val rows = list
            when {
                rows == null -> item { LoadingState() }
                rows.isEmpty() -> item {
                    com.hisabbook.app.ui.home.InlineEmpty(
                        title = stringResource(if (summary.tracked) R.string.expenses_none_in_period else R.string.expenses_empty_title),
                        body = stringResource(R.string.expenses_empty_body),
                        actionText = null,
                        onAction = null
                    )
                }
                else -> items(rows, key = { it.id }) { e ->
                    ExpenseCard(e, currency, locale) { voidTarget = e; voidMissing = false }
                }
            }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }

    voidTarget?.let { target ->
        ReasonDialog(
            title = stringResource(R.string.expense_void_title),
            body = stringResource(R.string.expense_void_body),
            confirmText = stringResource(R.string.expense_void_confirm),
            errorText = if (voidMissing) stringResource(R.string.reason_too_short) else null,
            busy = voidBusy,
            onConfirm = { reason ->
                voidBusy = true
                voidMissing = false
                viewModel.void(target.id, reason) { missing ->
                    voidBusy = false
                    if (missing) voidMissing = true else voidTarget = null
                }
            },
            onDismiss = { voidTarget = null }
        )
    }
}

@Composable
private fun ExpenseCard(e: ExpenseRecord, currency: com.hisabbook.app.domain.Currency, locale: java.util.Locale, onVoid: () -> Unit) {
    val c = HisabTheme.colors
    val voided = e.status == ExpenseStatus.Voided
    val tint = if (voided) c.danger else c.accent
    PremiumCard {
        Row(verticalAlignment = Alignment.Top) {
            Box(
                Modifier.size(40.dp).clip(CircleShape).background(tint.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) { Icon(HisabIcons.Expense, null, tint = tint, modifier = Modifier.size(20.dp)) }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f).padding(end = 12.dp)) {
                Text(e.category, style = HisabText.body.copy(fontWeight = FontWeight.SemiBold), color = if (voided) c.textSecondary else c.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    if (isKnownTime(e.time)) formatDate(e.time, locale) else stringResource(R.string.date_unavailable),
                    style = HisabText.metadata, color = c.textSecondary
                )
                if (!e.description.isNullOrBlank()) {
                    Text(e.description, style = HisabText.supporting, color = c.textSecondary, maxLines = 3, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp))
                }
                if (voided) {
                    StatusChip(stringResource(R.string.expense_voided_badge), c.danger, Modifier.padding(top = 6.dp), icon = HisabIcons.Error)
                    if (!e.voidReason.isNullOrBlank()) {
                        Text(stringResource(R.string.expense_void_reason_line, e.voidReason), style = HisabText.metadata, color = c.textSecondary, modifier = Modifier.padding(top = 4.dp))
                    }
                }
            }
            Text(
                Money.format(e.amountMinor, currency).isolateLtr(),
                style = HisabText.money.copy(fontWeight = FontWeight.Bold),
                color = if (voided) c.textSecondary else c.textPrimary, maxLines = 1
            )
        }
        if (!voided) {
            Spacer(Modifier.height(4.dp))
            Box(Modifier.fillMaxWidth().height(1.dp).background(c.border))
            CardActionButton(HisabIcons.Undo, stringResource(R.string.expense_void), onVoid, tint = c.danger)
=======

/**
 * Expenses: add (with a business date, backdating allowed), list by date range, void with a reason.
 * A posted expense is never hard-deleted; a void keeps the row and removes it from every total.
 */
@Composable
fun ExpensesScreen(onBack: () -> Unit, viewModel: ExpensesViewModel = hiltViewModel()) {
    val c = HisabTheme.colors
    val locale = LocalConfiguration.current.locales[0]
    val context = LocalContext.current
    val list by viewModel.list.collectAsStateWithLifecycle()
    val summary by viewModel.summary.collectAsStateWithLifecycle()
    val form by viewModel.form.collectAsStateWithLifecycle()
    val currency by viewModel.currency.collectAsStateWithLifecycle()
    val selection by viewModel.selection.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val recent by viewModel.recentCategories.collectAsStateWithLifecycle()
    var voidTarget by remember { mutableStateOf<ExpenseRecord?>(null) }
    var voidBusy by remember { mutableStateOf(false) }
    var voidMissing by remember { mutableStateOf(false) }

    val msg = message
    val msgText = msg?.let { stringResource(it.textRes) }
    LaunchedEffect(msg) {
        if (msgText != null) {
            Toast.makeText(context, msgText, Toast.LENGTH_SHORT).show()
            viewModel.messageShown()
        }
    }

    Column(Modifier.fillMaxSize().background(c.background)) {
        ScreenTopBar(title = stringResource(R.string.expenses_title), onBack = onBack)
        LazyColumn(
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                DateRangeFilter(
                    selection = selection, onSelect = viewModel::select,
                    presets = ReportPresets, onClear = viewModel::clearFilter
                )
            }
            item {
                PremiumCard {
                    Text(stringResource(R.string.expense_total_period), style = HisabText.supporting, color = c.textSecondary)
                    if (!summary.tracked) {
                        Text(stringResource(R.string.not_tracked_yet), style = HisabText.sectionHeading, color = c.textSecondary)
                        Text(stringResource(R.string.expenses_empty_body), style = HisabText.metadata, color = c.textSecondary, modifier = Modifier.padding(top = 6.dp))
                    } else {
                        Text(Money.format(summary.totalMinor, currency).isolateLtr(), style = HisabText.dashboardBalance, color = c.textPrimary, maxLines = 1)
                        Text(stringResource(R.string.expense_count_line, summary.activeCount), style = HisabText.supporting, color = c.textSecondary)
                        if (summary.voidedCount > 0) {
                            Text(
                                stringResource(R.string.expense_voided_note, summary.voidedCount, Money.format(summary.voidedMinor, currency)),
                                style = HisabText.metadata, color = c.danger, modifier = Modifier.padding(top = 6.dp)
                            )
                        }
                    }
                }
            }
            if (form.open) {
                item {
                    PremiumCard {
                        Text(stringResource(R.string.expenses_add), style = HisabText.sectionHeading, color = c.textPrimary)
                        Spacer(Modifier.height(12.dp))
                        PremiumTextField(
                            value = form.amount, onValueChange = viewModel::onAmount,
                            label = stringResource(R.string.expense_amount), prefix = currency.symbol,
                            keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal, forceLtr = true,
                            enabled = !form.saving,
                            errorText = when {
                                ExpenseProblem.AmountInvalid in form.problems -> stringResource(R.string.expense_err_amount)
                                ExpenseProblem.AmountTooLarge in form.problems -> stringResource(R.string.expense_err_amount_large)
                                else -> null
                            }
                        )
                        Spacer(Modifier.height(12.dp))
                        PremiumTextField(
                            value = form.category, onValueChange = viewModel::onCategory,
                            label = stringResource(R.string.expense_category), enabled = !form.saving,
                            errorText = when {
                                ExpenseProblem.CategoryMissing in form.problems -> stringResource(R.string.expense_err_category)
                                ExpenseProblem.CategoryTooLong in form.problems -> stringResource(R.string.expense_err_category_long)
                                else -> null
                            }
                        )
                        if (recent.isNotEmpty()) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                recent.take(3).forEach { cat ->
                                    TextButton(onClick = { viewModel.onCategory(cat) }, enabled = !form.saving) {
                                        Text(cat, color = c.accent, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        PremiumTextField(
                            value = form.description, onValueChange = viewModel::onDescription,
                            label = stringResource(R.string.label_optional, stringResource(R.string.expense_description)),
                            singleLine = false, minLines = 2, enabled = !form.saving,
                            errorText = if (ExpenseProblem.DescriptionTooLong in form.problems) stringResource(R.string.expense_err_description) else null
                        )
                        Spacer(Modifier.height(12.dp))
                        TransactionDateField(
                            date = form.date, time = form.time,
                            onDateChange = viewModel::onDate, onTimeChange = viewModel::onTime,
                            label = stringResource(R.string.expense_date_label),
                            errorText = when {
                                ExpenseProblem.DateInFuture in form.problems -> stringResource(R.string.backdate_error_future)
                                ExpenseProblem.DateTooOld in form.problems -> stringResource(R.string.backdate_error_too_old)
                                ExpenseProblem.DateMissing in form.problems -> stringResource(R.string.backdate_error_missing)
                                else -> null
                            }
                        )
                        Spacer(Modifier.height(16.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            SecondaryActionButton(stringResource(R.string.cancel), viewModel::closeForm, Modifier.weight(1f), enabled = !form.saving)
                            PrimaryActionButton(stringResource(R.string.expense_save), viewModel::save, Modifier.weight(1f), enabled = !form.saving)
                        }
                    }
                }
            } else {
                item { PrimaryActionButton(stringResource(R.string.expenses_add), viewModel::openForm, Modifier.fillMaxWidth()) }
            }
            val rows = list
            when {
                rows == null -> item { LoadingState() }
                rows.isEmpty() -> item {
                    EmptyState(
                        title = stringResource(if (summary.tracked) R.string.expenses_none_in_period else R.string.expenses_empty_title),
                        body = stringResource(R.string.expenses_empty_body)
                    )
                }
                else -> items(rows, key = { it.id }) { e ->
                    ExpenseCard(e, currency, locale) { voidTarget = e; voidMissing = false }
                }
            }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }

    voidTarget?.let { target ->
        ReasonDialog(
            title = stringResource(R.string.expense_void_title),
            body = stringResource(R.string.expense_void_body),
            confirmText = stringResource(R.string.expense_void_confirm),
            errorText = if (voidMissing) stringResource(R.string.reason_too_short) else null,
            busy = voidBusy,
            onConfirm = { reason ->
                voidBusy = true
                voidMissing = false
                viewModel.void(target.id, reason) { missing ->
                    voidBusy = false
                    if (missing) voidMissing = true else voidTarget = null
                }
            },
            onDismiss = { voidTarget = null }
        )
    }
}

@Composable
private fun ExpenseCard(e: ExpenseRecord, currency: com.hisabbook.app.domain.Currency, locale: java.util.Locale, onVoid: () -> Unit) {
    val c = HisabTheme.colors
    val voided = e.status == ExpenseStatus.Voided
    PremiumCard {
        Row(verticalAlignment = androidx.compose.ui.Alignment.Top) {
            Column(Modifier.weight(1f).padding(end = 12.dp)) {
                Text(e.category, style = HisabText.body.copy(fontWeight = FontWeight.SemiBold), color = if (voided) c.textSecondary else c.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    if (isKnownTime(e.time)) formatDate(e.time, locale) else stringResource(R.string.date_unavailable),
                    style = HisabText.metadata, color = c.textSecondary
                )
                if (!e.description.isNullOrBlank()) {
                    Text(e.description, style = HisabText.supporting, color = c.textSecondary, maxLines = 3, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp))
                }
                if (voided) {
                    Text(stringResource(R.string.expense_voided_badge), style = HisabText.metadata, color = c.danger, modifier = Modifier.padding(top = 4.dp))
                    if (!e.voidReason.isNullOrBlank()) {
                        Text(stringResource(R.string.expense_void_reason_line, e.voidReason), style = HisabText.metadata, color = c.textSecondary)
                    }
                }
            }
            Text(
                Money.format(e.amountMinor, currency).isolateLtr(),
                style = HisabText.money.copy(fontWeight = FontWeight.Bold),
                color = if (voided) c.textSecondary else c.textPrimary, maxLines = 1
            )
        }
        if (!voided) {
            TextButton(onClick = onVoid, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(R.string.expense_void), color = c.danger)
            }
>>>>>>> branch 'main' of https://github.com/rjali3233/HisabBook.git
>>>>>>> branch 'main' of https://github.com/rjali3233/HisabBook.git
        }
    }
}
