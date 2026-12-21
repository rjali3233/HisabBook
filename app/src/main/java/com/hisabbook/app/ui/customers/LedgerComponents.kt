package com.hisabbook.app.ui.customers

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.hisabbook.app.R
import com.hisabbook.app.data.db.LedgerRow
import com.hisabbook.app.data.db.LedgerType
import com.hisabbook.app.data.repo.LedgerActionResult
import com.hisabbook.app.domain.AdjustmentDirection
import com.hisabbook.app.domain.BillNumber
import com.hisabbook.app.domain.Currency
import com.hisabbook.app.domain.LedgerMath
import com.hisabbook.app.domain.LedgerProblem
import com.hisabbook.app.domain.Money
import com.hisabbook.app.ui.components.HisabChip
<<<<<<< HEAD
import com.hisabbook.app.ui.components.HisabDialog
import com.hisabbook.app.ui.components.SegmentedControl
import com.hisabbook.app.ui.components.MoneyInput
import com.hisabbook.app.ui.components.PremiumCard
import com.hisabbook.app.ui.components.PremiumTextField
import com.hisabbook.app.ui.i18n.formatDate
import com.hisabbook.app.ui.i18n.formatDateTime
import com.hisabbook.app.ui.i18n.formatLongDate
import com.hisabbook.app.domain.isKnownTime
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale
import com.hisabbook.app.ui.components.HistoricalBadge
import com.hisabbook.app.ui.i18n.isolateLtr
import com.hisabbook.app.ui.theme.HisabRadius
import com.hisabbook.app.ui.theme.HisabText
import com.hisabbook.app.ui.theme.HisabTheme
import java.util.UUID
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.material3.Icon
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.hisabbook.app.ui.components.StatusChip
import com.hisabbook.app.ui.components.CardActionButton
import com.hisabbook.app.ui.icons.HisabIcons

@StringRes
fun ledgerTypeTitle(type: LedgerType): Int = when (type) {
    LedgerType.OPENING -> R.string.ledger_opening
    LedgerType.SALE -> R.string.ledger_sale
    LedgerType.PAYMENT -> R.string.ledger_payment
    LedgerType.ADJUSTMENT -> R.string.ledger_adjustment
    LedgerType.REVERSAL -> R.string.ledger_reversal
    LedgerType.PREVIOUS -> R.string.ledger_previous
}

/**
 * One ledger entry with the balance after it. [onReverse] is shown only for entries that can be reversed
 * (credit sales and payments, once); [onOpenBill] makes a credit sale open its bill.
 */
@Composable
fun LedgerItem(
    row: LedgerRow,
    currency: Currency,
    locale: Locale,
    modifier: Modifier = Modifier,
    onOpenBill: ((Long) -> Unit)? = null,
    onReverse: ((LedgerRow) -> Unit)? = null,
    onCorrectDate: ((LedgerRow) -> Unit)? = null,
    onReceipt: ((LedgerRow) -> Unit)? = null
) {
    val c = HisabTheme.colors
    val e = row.entry
    val saleId = e.saleId
    val open = if (onOpenBill != null && saleId != null) ({ onOpenBill(saleId) }) else null
    // Debit (the customer owes more) is warm orange, credit (the customer owes less) is green; reversed rows go grey.
    val isDebit = e.amountMinor > 0
    val tone = when {
        e.reversed -> c.textSecondary
        isDebit -> c.highlight
        else -> c.success
    }
    val typeIcon = when (e.type) {
        LedgerType.SALE -> HisabIcons.Billing
        LedgerType.PAYMENT -> HisabIcons.Payment
        LedgerType.OPENING, LedgerType.PREVIOUS -> HisabIcons.Udhaar
        LedgerType.ADJUSTMENT -> HisabIcons.Edit
        LedgerType.REVERSAL -> HisabIcons.Undo
    }
    PremiumCard(modifier = modifier, onClick = open) {
        Row(verticalAlignment = Alignment.Top) {
            Box(
                Modifier.padding(end = 12.dp).size(40.dp).clip(CircleShape).background(tone.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) { Icon(typeIcon, contentDescription = null, tint = tone, modifier = Modifier.size(20.dp)) }
            Column(Modifier.weight(1f)) {
                Text(stringResource(ledgerTypeTitle(e.type)), style = HisabText.body.copy(fontWeight = FontWeight.SemiBold), color = c.textPrimary)
                // A date-only entry (no time given) shows the day alone; a time is never invented.
                Text(
                    when {
                        !isKnownTime(e.entryTime) -> stringResource(R.string.date_unavailable)
                        e.timeKnown -> formatDateTime(e.entryTime, locale)
                        else -> formatDate(e.entryTime, locale)
                    },
                    style = HisabText.metadata, color = c.textSecondary
                )
                // Business date and entry timestamp are different things: show both when they differ.
                val entered = e.createdAt
                if (e.historical && entered != null) {
                    HistoricalBadge(stringResource(R.string.ledger_entered_on, formatDate(entered, locale)))
                }
                val updated = e.lastUpdatedAt
                if (entered != null && updated != null && updated - entered > 60_000L) {
                    Text(
                        stringResource(R.string.ledger_updated_on, formatDateTime(updated, locale)),
                        style = HisabText.metadata, color = c.textSecondary
                    )
                }
                if (e.billNumber != null) {
                    Text(
                        stringResource(R.string.ledger_bill_ref, BillNumber.format(e.billNumber)),
                        style = HisabText.metadata,
                        color = c.textSecondary
                    )
                }
                if (e.reversed) {
                    Text(stringResource(R.string.ledger_reversed_badge), style = HisabText.metadata, color = c.danger)
                }
                if (e.type == LedgerType.REVERSAL) {
                    Text(stringResource(R.string.ledger_reverses_note), style = HisabText.metadata, color = c.textSecondary)
                }
                if (!e.note.isNullOrBlank()) {
                    Text(e.note, style = HisabText.metadata, color = c.textSecondary)
                }
                if (!e.memo.isNullOrBlank()) {
                    Text(e.memo, style = HisabText.metadata, color = c.textSecondary)
                }
            }
            Column(horizontalAlignment = Alignment.End, modifier = Modifier.padding(start = 8.dp)) {
                val sign = if (isDebit) "+" else ""
                Text(
                    (sign + Money.format(e.amountMinor, currency)).isolateLtr(),
                    style = HisabText.money.copy(fontSize = 16.sp, fontWeight = FontWeight.Bold),
                    color = tone,
                    maxLines = 1
                )
                StatusChip(
                    stringResource(if (isDebit) R.string.ledger_debit else R.string.ledger_credit),
                    tone,
                    Modifier.padding(top = 4.dp)
                )
            }
        }
        // Running balance sits on its own line so the figure that matters most for reconciling is easy to find.
        Row(
            Modifier.fillMaxWidth().padding(top = 10.dp).clip(RoundedCornerShape(10.dp)).background(c.elevated)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(stringResource(R.string.running_balance), style = HisabText.metadata, color = c.textSecondary, modifier = Modifier.weight(1f))
            Text(Money.format(row.runningBalanceMinor, currency).isolateLtr(), style = HisabText.money, color = c.textPrimary)
        }
        val canFixDate = onCorrectDate != null && !e.reversed &&
            (e.type == LedgerType.PAYMENT || e.type == LedgerType.ADJUSTMENT || e.type == LedgerType.PREVIOUS || (e.type == LedgerType.SALE && e.saleId != null))
        val canReceipt = onReceipt != null && e.type == LedgerType.PAYMENT
        if ((onReverse != null && LedgerMath.canReverse(e)) || canFixDate || canReceipt) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (canReceipt && onReceipt != null) {
                    CardActionButton(HisabIcons.Pdf, stringResource(R.string.doc_receipt_action), { onReceipt(row) }, tint = c.accent)
                }
                if (canFixDate && onCorrectDate != null) {
                    CardActionButton(HisabIcons.Calendar, stringResource(R.string.date_fix_action), { onCorrectDate(row) }, tint = c.accent)
                }
                if (onReverse != null && LedgerMath.canReverse(e)) {
                    CardActionButton(HisabIcons.Undo, stringResource(R.string.reverse), { onReverse(row) }, tint = c.danger)
                }
            }
        }
    }
}

/** Error text for a failed reversal, or null when there is nothing to show. */
@Composable
fun reversalErrorText(result: LedgerActionResult?): String? = when (result) {
    null, LedgerActionResult.Success -> null
    is LedgerActionResult.Invalid -> when {
        LedgerProblem.NoteTooLong in result.problems -> stringResource(R.string.reason_too_long)
        else -> stringResource(R.string.reason_too_short)
    }
    LedgerActionResult.AlreadyDone -> stringResource(R.string.reverse_already)
    LedgerActionResult.Unavailable -> stringResource(R.string.reverse_unavailable)
    LedgerActionResult.Failed -> stringResource(R.string.reverse_failed)
}

/**
 * Manual correction of a customer's balance. The form creates one request id when it opens, so a double tap or a
 * retry after an error can never store the adjustment twice.
 */
@Composable
fun AdjustmentDialog(
    currency: Currency,
    busy: Boolean,
    result: LedgerActionResult?,
    onSubmit: (direction: AdjustmentDirection, amountText: String, note: String, requestId: String) -> Unit,
    onDismiss: () -> Unit
) {
    val c = HisabTheme.colors
    val requestId = rememberSaveable { UUID.randomUUID().toString() }
    var increase by rememberSaveable { mutableStateOf(true) }
    var amount by rememberSaveable { mutableStateOf("") }
    var note by rememberSaveable { mutableStateOf("") }

    val problems = (result as? LedgerActionResult.Invalid)?.problems.orEmpty()
    val amountError = when {
        LedgerProblem.AmountTooLarge in problems -> stringResource(R.string.adjust_amount_too_large)
        LedgerProblem.AmountInvalid in problems -> stringResource(R.string.adjust_amount_error)
        else -> null
    }
    val noteError = when {
        LedgerProblem.NoteTooLong in problems -> stringResource(R.string.reason_too_long)
        LedgerProblem.NoteTooShort in problems -> stringResource(R.string.reason_too_short)
        else -> null
    }
    val generalError = when (result) {
        LedgerActionResult.Unavailable -> stringResource(R.string.customer_archived_restore_first)
        LedgerActionResult.Failed -> stringResource(R.string.adjust_failed)
        else -> null
    }

    HisabDialog(
        title = stringResource(R.string.adjust_balance),
        onDismissRequest = { if (!busy) onDismiss() },
        confirmText = stringResource(R.string.save),
        onConfirm = {
            onSubmit(
                if (increase) AdjustmentDirection.Increase else AdjustmentDirection.Decrease,
                amount, note, requestId
            )
        },
        confirmEnabled = !busy,
        dismissText = stringResource(R.string.cancel),
        onDismiss = onDismiss,
        dismissEnabled = !busy,
        icon = HisabIcons.Edit
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(stringResource(R.string.adjust_help), style = HisabText.supporting, color = c.textSecondary)
            SegmentedControl(
                options = listOf(stringResource(R.string.adjust_increase), stringResource(R.string.adjust_decrease)),
                selectedIndex = if (increase) 0 else 1,
                onSelect = { increase = it == 0 }
            )
            MoneyInput(
                value = amount,
                onValueChange = { amount = it },
                label = stringResource(R.string.adjust_amount),
                currencySymbol = currency.symbol,
                errorText = amountError,
                enabled = !busy
            )
            PremiumTextField(
                value = note,
                onValueChange = { note = it.take(200) },
                label = stringResource(R.string.adjust_reason),
                errorText = noteError,
                enabled = !busy
            )
            if (generalError != null) {
                Text(generalError, style = HisabText.supporting, color = c.danger, modifier = Modifier.fillMaxWidth())
            }
        }
    }
=======
<<<<<<< HEAD
import com.hisabbook.app.ui.components.HisabDialog
import com.hisabbook.app.ui.components.SegmentedControl
import com.hisabbook.app.ui.components.MoneyInput
import com.hisabbook.app.ui.components.PremiumCard
import com.hisabbook.app.ui.components.PremiumTextField
import com.hisabbook.app.ui.i18n.formatDate
import com.hisabbook.app.ui.i18n.formatDateTime
import com.hisabbook.app.ui.i18n.formatLongDate
import com.hisabbook.app.domain.isKnownTime
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale
import com.hisabbook.app.ui.components.HistoricalBadge
import com.hisabbook.app.ui.i18n.isolateLtr
import com.hisabbook.app.ui.theme.HisabRadius
import com.hisabbook.app.ui.theme.HisabText
import com.hisabbook.app.ui.theme.HisabTheme
import java.util.UUID
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.material3.Icon
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.hisabbook.app.ui.components.StatusChip
import com.hisabbook.app.ui.components.CardActionButton
import com.hisabbook.app.ui.icons.HisabIcons

@StringRes
fun ledgerTypeTitle(type: LedgerType): Int = when (type) {
    LedgerType.OPENING -> R.string.ledger_opening
    LedgerType.SALE -> R.string.ledger_sale
    LedgerType.PAYMENT -> R.string.ledger_payment
    LedgerType.ADJUSTMENT -> R.string.ledger_adjustment
    LedgerType.REVERSAL -> R.string.ledger_reversal
    LedgerType.PREVIOUS -> R.string.ledger_previous
}

/**
 * One ledger entry with the balance after it. [onReverse] is shown only for entries that can be reversed
 * (credit sales and payments, once); [onOpenBill] makes a credit sale open its bill.
 */
@Composable
fun LedgerItem(
    row: LedgerRow,
    currency: Currency,
    locale: Locale,
    modifier: Modifier = Modifier,
    onOpenBill: ((Long) -> Unit)? = null,
    onReverse: ((LedgerRow) -> Unit)? = null,
    onCorrectDate: ((LedgerRow) -> Unit)? = null,
    onReceipt: ((LedgerRow) -> Unit)? = null
) {
    val c = HisabTheme.colors
    val e = row.entry
    val saleId = e.saleId
    val open = if (onOpenBill != null && saleId != null) ({ onOpenBill(saleId) }) else null
    // Debit (the customer owes more) is warm orange, credit (the customer owes less) is green; reversed rows go grey.
    val isDebit = e.amountMinor > 0
    val tone = when {
        e.reversed -> c.textSecondary
        isDebit -> c.highlight
        else -> c.success
    }
    val typeIcon = when (e.type) {
        LedgerType.SALE -> HisabIcons.Billing
        LedgerType.PAYMENT -> HisabIcons.Payment
        LedgerType.OPENING, LedgerType.PREVIOUS -> HisabIcons.Udhaar
        LedgerType.ADJUSTMENT -> HisabIcons.Edit
        LedgerType.REVERSAL -> HisabIcons.Undo
    }
    PremiumCard(modifier = modifier, onClick = open) {
        Row(verticalAlignment = Alignment.Top) {
            Box(
                Modifier.padding(end = 12.dp).size(40.dp).clip(CircleShape).background(tone.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) { Icon(typeIcon, contentDescription = null, tint = tone, modifier = Modifier.size(20.dp)) }
            Column(Modifier.weight(1f)) {
                Text(stringResource(ledgerTypeTitle(e.type)), style = HisabText.body.copy(fontWeight = FontWeight.SemiBold), color = c.textPrimary)
                // A date-only entry (no time given) shows the day alone; a time is never invented.
                Text(
                    when {
                        !isKnownTime(e.entryTime) -> stringResource(R.string.date_unavailable)
                        e.timeKnown -> formatDateTime(e.entryTime, locale)
                        else -> formatDate(e.entryTime, locale)
                    },
                    style = HisabText.metadata, color = c.textSecondary
                )
                // Business date and entry timestamp are different things: show both when they differ.
                val entered = e.createdAt
                if (e.historical && entered != null) {
                    HistoricalBadge(stringResource(R.string.ledger_entered_on, formatDate(entered, locale)))
                }
                val updated = e.lastUpdatedAt
                if (entered != null && updated != null && updated - entered > 60_000L) {
                    Text(
                        stringResource(R.string.ledger_updated_on, formatDateTime(updated, locale)),
                        style = HisabText.metadata, color = c.textSecondary
                    )
                }
                if (e.billNumber != null) {
                    Text(
                        stringResource(R.string.ledger_bill_ref, BillNumber.format(e.billNumber)),
                        style = HisabText.metadata,
                        color = c.textSecondary
                    )
                }
                if (e.reversed) {
                    Text(stringResource(R.string.ledger_reversed_badge), style = HisabText.metadata, color = c.danger)
                }
                if (e.type == LedgerType.REVERSAL) {
                    Text(stringResource(R.string.ledger_reverses_note), style = HisabText.metadata, color = c.textSecondary)
                }
                if (!e.note.isNullOrBlank()) {
                    Text(e.note, style = HisabText.metadata, color = c.textSecondary)
                }
                if (!e.memo.isNullOrBlank()) {
                    Text(e.memo, style = HisabText.metadata, color = c.textSecondary)
                }
            }
            Column(horizontalAlignment = Alignment.End, modifier = Modifier.padding(start = 8.dp)) {
                val sign = if (isDebit) "+" else ""
                Text(
                    (sign + Money.format(e.amountMinor, currency)).isolateLtr(),
                    style = HisabText.money.copy(fontSize = 16.sp, fontWeight = FontWeight.Bold),
                    color = tone,
                    maxLines = 1
                )
                StatusChip(
                    stringResource(if (isDebit) R.string.ledger_debit else R.string.ledger_credit),
                    tone,
                    Modifier.padding(top = 4.dp)
                )
            }
        }
        // Running balance sits on its own line so the figure that matters most for reconciling is easy to find.
        Row(
            Modifier.fillMaxWidth().padding(top = 10.dp).clip(RoundedCornerShape(10.dp)).background(c.elevated)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(stringResource(R.string.running_balance), style = HisabText.metadata, color = c.textSecondary, modifier = Modifier.weight(1f))
            Text(Money.format(row.runningBalanceMinor, currency).isolateLtr(), style = HisabText.money, color = c.textPrimary)
        }
        val canFixDate = onCorrectDate != null && !e.reversed &&
            (e.type == LedgerType.PAYMENT || e.type == LedgerType.ADJUSTMENT || e.type == LedgerType.PREVIOUS || (e.type == LedgerType.SALE && e.saleId != null))
        val canReceipt = onReceipt != null && e.type == LedgerType.PAYMENT
        if ((onReverse != null && LedgerMath.canReverse(e)) || canFixDate || canReceipt) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (canReceipt && onReceipt != null) {
                    CardActionButton(HisabIcons.Pdf, stringResource(R.string.doc_receipt_action), { onReceipt(row) }, tint = c.accent)
                }
                if (canFixDate && onCorrectDate != null) {
                    CardActionButton(HisabIcons.Calendar, stringResource(R.string.date_fix_action), { onCorrectDate(row) }, tint = c.accent)
                }
                if (onReverse != null && LedgerMath.canReverse(e)) {
                    CardActionButton(HisabIcons.Undo, stringResource(R.string.reverse), { onReverse(row) }, tint = c.danger)
                }
            }
        }
    }
}

/** Error text for a failed reversal, or null when there is nothing to show. */
@Composable
fun reversalErrorText(result: LedgerActionResult?): String? = when (result) {
    null, LedgerActionResult.Success -> null
    is LedgerActionResult.Invalid -> when {
        LedgerProblem.NoteTooLong in result.problems -> stringResource(R.string.reason_too_long)
        else -> stringResource(R.string.reason_too_short)
    }
    LedgerActionResult.AlreadyDone -> stringResource(R.string.reverse_already)
    LedgerActionResult.Unavailable -> stringResource(R.string.reverse_unavailable)
    LedgerActionResult.Failed -> stringResource(R.string.reverse_failed)
}

/**
 * Manual correction of a customer's balance. The form creates one request id when it opens, so a double tap or a
 * retry after an error can never store the adjustment twice.
 */
@Composable
fun AdjustmentDialog(
    currency: Currency,
    busy: Boolean,
    result: LedgerActionResult?,
    onSubmit: (direction: AdjustmentDirection, amountText: String, note: String, requestId: String) -> Unit,
    onDismiss: () -> Unit
) {
    val c = HisabTheme.colors
    val requestId = rememberSaveable { UUID.randomUUID().toString() }
    var increase by rememberSaveable { mutableStateOf(true) }
    var amount by rememberSaveable { mutableStateOf("") }
    var note by rememberSaveable { mutableStateOf("") }

    val problems = (result as? LedgerActionResult.Invalid)?.problems.orEmpty()
    val amountError = when {
        LedgerProblem.AmountTooLarge in problems -> stringResource(R.string.adjust_amount_too_large)
        LedgerProblem.AmountInvalid in problems -> stringResource(R.string.adjust_amount_error)
        else -> null
    }
    val noteError = when {
        LedgerProblem.NoteTooLong in problems -> stringResource(R.string.reason_too_long)
        LedgerProblem.NoteTooShort in problems -> stringResource(R.string.reason_too_short)
        else -> null
    }
    val generalError = when (result) {
        LedgerActionResult.Unavailable -> stringResource(R.string.customer_archived_restore_first)
        LedgerActionResult.Failed -> stringResource(R.string.adjust_failed)
        else -> null
    }

    HisabDialog(
        title = stringResource(R.string.adjust_balance),
        onDismissRequest = { if (!busy) onDismiss() },
        confirmText = stringResource(R.string.save),
        onConfirm = {
            onSubmit(
                if (increase) AdjustmentDirection.Increase else AdjustmentDirection.Decrease,
                amount, note, requestId
            )
        },
        confirmEnabled = !busy,
        dismissText = stringResource(R.string.cancel),
        onDismiss = onDismiss,
        dismissEnabled = !busy,
        icon = HisabIcons.Edit
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(stringResource(R.string.adjust_help), style = HisabText.supporting, color = c.textSecondary)
            SegmentedControl(
                options = listOf(stringResource(R.string.adjust_increase), stringResource(R.string.adjust_decrease)),
                selectedIndex = if (increase) 0 else 1,
                onSelect = { increase = it == 0 }
            )
            MoneyInput(
                value = amount,
                onValueChange = { amount = it },
                label = stringResource(R.string.adjust_amount),
                currencySymbol = currency.symbol,
                errorText = amountError,
                enabled = !busy
            )
            PremiumTextField(
                value = note,
                onValueChange = { note = it.take(200) },
                label = stringResource(R.string.adjust_reason),
                errorText = noteError,
                enabled = !busy
            )
            if (generalError != null) {
                Text(generalError, style = HisabText.supporting, color = c.danger, modifier = Modifier.fillMaxWidth())
            }
        }
    }
=======
import com.hisabbook.app.ui.components.MoneyInput
import com.hisabbook.app.ui.components.PremiumCard
import com.hisabbook.app.ui.components.PremiumTextField
import com.hisabbook.app.ui.i18n.formatDate
import com.hisabbook.app.ui.i18n.formatDateTime
import com.hisabbook.app.ui.i18n.formatLongDate
import com.hisabbook.app.domain.isKnownTime
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale
import com.hisabbook.app.ui.components.HistoricalBadge
import com.hisabbook.app.ui.i18n.isolateLtr
import com.hisabbook.app.ui.theme.HisabRadius
import com.hisabbook.app.ui.theme.HisabText
import com.hisabbook.app.ui.theme.HisabTheme
import java.util.UUID
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.material3.Icon
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.hisabbook.app.ui.components.StatusChip
import com.hisabbook.app.ui.components.CardActionButton
import com.hisabbook.app.ui.icons.HisabIcons

@StringRes
fun ledgerTypeTitle(type: LedgerType): Int = when (type) {
    LedgerType.OPENING -> R.string.ledger_opening
    LedgerType.SALE -> R.string.ledger_sale
    LedgerType.PAYMENT -> R.string.ledger_payment
    LedgerType.ADJUSTMENT -> R.string.ledger_adjustment
    LedgerType.REVERSAL -> R.string.ledger_reversal
    LedgerType.PREVIOUS -> R.string.ledger_previous
}

/**
 * One ledger entry with the balance after it. [onReverse] is shown only for entries that can be reversed
 * (credit sales and payments, once); [onOpenBill] makes a credit sale open its bill.
 */
@Composable
fun LedgerItem(
    row: LedgerRow,
    currency: Currency,
    locale: Locale,
    modifier: Modifier = Modifier,
    onOpenBill: ((Long) -> Unit)? = null,
    onReverse: ((LedgerRow) -> Unit)? = null,
    onCorrectDate: ((LedgerRow) -> Unit)? = null,
    onReceipt: ((LedgerRow) -> Unit)? = null
) {
    val c = HisabTheme.colors
    val e = row.entry
    val saleId = e.saleId
    val open = if (onOpenBill != null && saleId != null) ({ onOpenBill(saleId) }) else null
    // Debit (the customer owes more) is warm orange, credit (the customer owes less) is green; reversed rows go grey.
    val isDebit = e.amountMinor > 0
    val tone = when {
        e.reversed -> c.textSecondary
        isDebit -> c.highlight
        else -> c.success
    }
    val typeIcon = when (e.type) {
        LedgerType.SALE -> HisabIcons.Billing
        LedgerType.PAYMENT -> HisabIcons.Payment
        LedgerType.OPENING, LedgerType.PREVIOUS -> HisabIcons.Udhaar
        LedgerType.ADJUSTMENT -> HisabIcons.Edit
        LedgerType.REVERSAL -> HisabIcons.Undo
    }
    PremiumCard(modifier = modifier, onClick = open) {
        Row(verticalAlignment = Alignment.Top) {
            Box(
                Modifier.padding(end = 12.dp).size(40.dp).clip(CircleShape).background(tone.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) { Icon(typeIcon, contentDescription = null, tint = tone, modifier = Modifier.size(20.dp)) }
            Column(Modifier.weight(1f)) {
                Text(stringResource(ledgerTypeTitle(e.type)), style = HisabText.body.copy(fontWeight = FontWeight.SemiBold), color = c.textPrimary)
                // A date-only entry (no time given) shows the day alone; a time is never invented.
                Text(
                    when {
                        !isKnownTime(e.entryTime) -> stringResource(R.string.date_unavailable)
                        e.timeKnown -> formatDateTime(e.entryTime, locale)
                        else -> formatDate(e.entryTime, locale)
                    },
                    style = HisabText.metadata, color = c.textSecondary
                )
                // Business date and entry timestamp are different things: show both when they differ.
                val entered = e.createdAt
                if (e.historical && entered != null) {
                    HistoricalBadge(stringResource(R.string.ledger_entered_on, formatDate(entered, locale)))
                }
                val updated = e.lastUpdatedAt
                if (entered != null && updated != null && updated - entered > 60_000L) {
                    Text(
                        stringResource(R.string.ledger_updated_on, formatDateTime(updated, locale)),
                        style = HisabText.metadata, color = c.textSecondary
                    )
                }
                if (e.billNumber != null) {
                    Text(
                        stringResource(R.string.ledger_bill_ref, BillNumber.format(e.billNumber)),
                        style = HisabText.metadata,
                        color = c.textSecondary
                    )
                }
                if (e.reversed) {
                    Text(stringResource(R.string.ledger_reversed_badge), style = HisabText.metadata, color = c.danger)
                }
                if (e.type == LedgerType.REVERSAL) {
                    Text(stringResource(R.string.ledger_reverses_note), style = HisabText.metadata, color = c.textSecondary)
                }
                if (!e.note.isNullOrBlank()) {
                    Text(e.note, style = HisabText.metadata, color = c.textSecondary)
                }
                if (!e.memo.isNullOrBlank()) {
                    Text(e.memo, style = HisabText.metadata, color = c.textSecondary)
                }
            }
            Column(horizontalAlignment = Alignment.End, modifier = Modifier.padding(start = 8.dp)) {
                val sign = if (isDebit) "+" else ""
                Text(
                    (sign + Money.format(e.amountMinor, currency)).isolateLtr(),
                    style = HisabText.money.copy(fontSize = 16.sp, fontWeight = FontWeight.Bold),
                    color = tone,
                    maxLines = 1
                )
                StatusChip(
                    stringResource(if (isDebit) R.string.ledger_debit else R.string.ledger_credit),
                    tone,
                    Modifier.padding(top = 4.dp)
                )
            }
        }
        // Running balance sits on its own line so the figure that matters most for reconciling is easy to find.
        Row(
            Modifier.fillMaxWidth().padding(top = 10.dp).clip(RoundedCornerShape(10.dp)).background(c.elevated)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(stringResource(R.string.running_balance), style = HisabText.metadata, color = c.textSecondary, modifier = Modifier.weight(1f))
            Text(Money.format(row.runningBalanceMinor, currency).isolateLtr(), style = HisabText.money, color = c.textPrimary)
        }
        val canFixDate = onCorrectDate != null && !e.reversed &&
            (e.type == LedgerType.PAYMENT || e.type == LedgerType.ADJUSTMENT || e.type == LedgerType.PREVIOUS || (e.type == LedgerType.SALE && e.saleId != null))
        val canReceipt = onReceipt != null && e.type == LedgerType.PAYMENT
        if ((onReverse != null && LedgerMath.canReverse(e)) || canFixDate || canReceipt) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (canReceipt && onReceipt != null) {
                    CardActionButton(HisabIcons.Pdf, stringResource(R.string.doc_receipt_action), { onReceipt(row) }, tint = c.accent)
                }
                if (canFixDate && onCorrectDate != null) {
                    CardActionButton(HisabIcons.Calendar, stringResource(R.string.date_fix_action), { onCorrectDate(row) }, tint = c.accent)
                }
                if (onReverse != null && LedgerMath.canReverse(e)) {
                    CardActionButton(HisabIcons.Undo, stringResource(R.string.reverse), { onReverse(row) }, tint = c.danger)
                }
            }
        }
    }
}

/** Error text for a failed reversal, or null when there is nothing to show. */
@Composable
fun reversalErrorText(result: LedgerActionResult?): String? = when (result) {
    null, LedgerActionResult.Success -> null
    is LedgerActionResult.Invalid -> when {
        LedgerProblem.NoteTooLong in result.problems -> stringResource(R.string.reason_too_long)
        else -> stringResource(R.string.reason_too_short)
    }
    LedgerActionResult.AlreadyDone -> stringResource(R.string.reverse_already)
    LedgerActionResult.Unavailable -> stringResource(R.string.reverse_unavailable)
    LedgerActionResult.Failed -> stringResource(R.string.reverse_failed)
}

/**
 * Manual correction of a customer's balance. The form creates one request id when it opens, so a double tap or a
 * retry after an error can never store the adjustment twice.
 */
@Composable
fun AdjustmentDialog(
    currency: Currency,
    busy: Boolean,
    result: LedgerActionResult?,
    onSubmit: (direction: AdjustmentDirection, amountText: String, note: String, requestId: String) -> Unit,
    onDismiss: () -> Unit
) {
    val c = HisabTheme.colors
    val requestId = rememberSaveable { UUID.randomUUID().toString() }
    var increase by rememberSaveable { mutableStateOf(true) }
    var amount by rememberSaveable { mutableStateOf("") }
    var note by rememberSaveable { mutableStateOf("") }

    val problems = (result as? LedgerActionResult.Invalid)?.problems.orEmpty()
    val amountError = when {
        LedgerProblem.AmountTooLarge in problems -> stringResource(R.string.adjust_amount_too_large)
        LedgerProblem.AmountInvalid in problems -> stringResource(R.string.adjust_amount_error)
        else -> null
    }
    val noteError = when {
        LedgerProblem.NoteTooLong in problems -> stringResource(R.string.reason_too_long)
        LedgerProblem.NoteTooShort in problems -> stringResource(R.string.reason_too_short)
        else -> null
    }
    val generalError = when (result) {
        LedgerActionResult.Unavailable -> stringResource(R.string.customer_archived_restore_first)
        LedgerActionResult.Failed -> stringResource(R.string.adjust_failed)
        else -> null
    }

    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        containerColor = c.elevated,
        shape = RoundedCornerShape(HisabRadius.card),
        title = { Text(stringResource(R.string.adjust_balance), style = HisabText.sectionHeading, color = c.textPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.adjust_help), style = HisabText.supporting, color = c.textSecondary)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    HisabChip(stringResource(R.string.adjust_increase), increase, { increase = true })
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    HisabChip(stringResource(R.string.adjust_decrease), !increase, { increase = false })
                }
                MoneyInput(
                    value = amount,
                    onValueChange = { amount = it },
                    label = stringResource(R.string.adjust_amount),
                    currencySymbol = currency.symbol,
                    errorText = amountError,
                    enabled = !busy
                )
                PremiumTextField(
                    value = note,
                    onValueChange = { note = it.take(200) },
                    label = stringResource(R.string.adjust_reason),
                    errorText = noteError,
                    enabled = !busy
                )
                if (generalError != null) {
                    Text(generalError, style = HisabText.supporting, color = c.danger, modifier = Modifier.fillMaxWidth())
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !busy,
                onClick = {
                    onSubmit(
                        if (increase) AdjustmentDirection.Increase else AdjustmentDirection.Decrease,
                        amount, note, requestId
                    )
                }
            ) { Text(stringResource(R.string.save), color = c.accent) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !busy) {
                Text(stringResource(R.string.cancel), color = c.textSecondary)
            }
        }
    )
>>>>>>> branch 'main' of https://github.com/rjali3233/HisabBook.git
>>>>>>> branch 'main' of https://github.com/rjali3233/HisabBook.git
}

/** "Label ........ amount" line used by statement and bill totals. */
@Composable
fun LabeledAmountRow(label: String, value: String, modifier: Modifier = Modifier, emphasized: Boolean = false) {
    val c = HisabTheme.colors
    Row(modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            label,
            style = if (emphasized) HisabText.body else HisabText.supporting,
            color = if (emphasized) c.textPrimary else c.textSecondary,
            modifier = Modifier.weight(1f)
        )
        Text(value.isolateLtr(), style = HisabText.money, color = c.textPrimary)
    }
}

/** Day heading above the entries of that day: Today, Yesterday, the date, or "Date unavailable". */
@Composable
fun LedgerDayHeader(day: LocalDate?, locale: Locale, modifier: Modifier = Modifier) {
    val zone = ZoneId.systemDefault()
    val today = LocalDate.now(zone)
    val text = when (day) {
        null -> stringResource(R.string.date_unavailable)
        today -> stringResource(R.string.ledger_today)
        today.minusDays(1) -> stringResource(R.string.ledger_yesterday)
        else -> formatLongDate(day.atStartOfDay(zone).toInstant().toEpochMilli(), locale)
    }
    Text(
        text, style = HisabText.supporting.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold),
        color = HisabTheme.colors.highlight, modifier = modifier.padding(top = 6.dp)
    )
}

/**
 * Ledger entries (newest first) grouped by their effective local day. Records without a real date are grouped under
 * "Date unavailable"; no date is ever made up for them.
 */
fun LazyListScope.ledgerGroups(
    rows: List<LedgerRow>,
    currency: Currency,
    locale: Locale,
    onOpenBill: ((Long) -> Unit)?,
    onReverse: ((LedgerRow) -> Unit)?,
    onCorrectDate: ((LedgerRow) -> Unit)?,
    onPaymentReceipt: ((Long) -> Unit)? = null
) {
    val zone = ZoneId.systemDefault()
    val groups = rows.groupBy { r ->
        if (isKnownTime(r.entry.entryTime)) Instant.ofEpochMilli(r.entry.entryTime).atZone(zone).toLocalDate() else null
    }
    groups.forEach { (day, list) ->
        item(key = "day-${day ?: "none"}") { LedgerDayHeader(day, locale) }
        items(list, key = { it.entry.id }) { row ->
            LedgerItem(
                row, currency, locale, onOpenBill = onOpenBill, onReverse = onReverse, onCorrectDate = onCorrectDate,
                onReceipt = onPaymentReceipt?.let { cb -> { r: LedgerRow -> cb(r.entry.id) } }
            )
        }
    }
}
