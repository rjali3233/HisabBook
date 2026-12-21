package com.hisabbook.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material3.AlertDialog
import com.hisabbook.app.R
import com.hisabbook.app.data.db.DateCorrectionResult
import com.hisabbook.app.domain.Currency
import com.hisabbook.app.domain.DateCorrectionMath
import com.hisabbook.app.domain.DateCorrectionPlan
import com.hisabbook.app.domain.Money
import com.hisabbook.app.domain.TransactionDisplayType
import com.hisabbook.app.domain.TransactionRow
import com.hisabbook.app.domain.isKnownTime
import com.hisabbook.app.ui.i18n.formatDate
import com.hisabbook.app.ui.i18n.formatTime
import com.hisabbook.app.ui.i18n.isolateLtr
import com.hisabbook.app.ui.theme.HisabRadius
import com.hisabbook.app.ui.theme.HisabText
import com.hisabbook.app.ui.theme.HisabTheme
import java.time.Instant
import java.time.ZoneId
import java.util.Locale
import com.hisabbook.app.ui.icons.HisabIcons

/** Section title with an optional text action ("View all") that is at least 48dp tall. */
@Composable
fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    actionText: String? = null,
    onAction: (() -> Unit)? = null
) {
    val c = HisabTheme.colors
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
<<<<<<< HEAD
        Box(Modifier.size(width = 4.dp, height = 18.dp).clip(RoundedCornerShape(50)).background(c.accent))
        Spacer(Modifier.width(10.dp))
        Text(
            title, style = HisabText.sectionHeading.copy(fontWeight = FontWeight.Bold), color = c.textPrimary,
            modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis
        )
        if (actionText != null && onAction != null) {
            TextButton(onClick = onAction, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(actionText, color = c.accent, style = HisabText.supporting.copy(fontWeight = FontWeight.SemiBold))
            }
        }
    }
}

/** Screen title for the tab screens (Home, Reports): bold title, optional highlighted subtitle, trailing action. */
@Composable
fun ScreenHeader(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    subtitleIcon: ImageVector? = null,
    trailing: (@Composable () -> Unit)? = null
) {
    val c = HisabTheme.colors
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = HisabText.screenTitle, color = c.textPrimary, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (!subtitle.isNullOrBlank()) {
                Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (subtitleIcon != null) {
                        Icon(subtitleIcon, contentDescription = null, tint = c.highlight, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                    }
                    Text(subtitle, style = HisabText.supporting, color = c.highlight)
                }
            }
        }
        trailing?.invoke()
    }
}

/** Title row of a chart or report card: tinted icon badge, semi-bold title, optional trailing content. */
@Composable
fun CardTitle(
    title: String,
    icon: ImageVector,
    tint: Color,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null
) {
    val c = HisabTheme.colors
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(32.dp).clip(CircleShape).background(tint.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center
        ) { Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp)) }
        Spacer(Modifier.width(10.dp))
        Text(
            title,
            style = HisabText.body.copy(fontWeight = FontWeight.SemiBold),
            color = c.textPrimary,
            modifier = Modifier.weight(1f),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        trailing?.invoke()
    }
}

/** Small figure tile (label above, value below) used in 2-3 column stat grids inside a card. */
@Composable
fun StatTile(label: String, value: String, modifier: Modifier = Modifier, valueColor: Color = Color.Unspecified) {
    val c = HisabTheme.colors
    Column(
        modifier
            .clip(RoundedCornerShape(HisabRadius.input))
            .background(c.elevated.copy(alpha = if (c.isDark) 0.75f else 1f))
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Text(label, style = HisabText.metadata, color = c.textSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Text(
            value.isolateLtr(),
            style = HisabText.money.copy(fontWeight = FontWeight.Bold),
            color = if (valueColor == Color.Unspecified) c.textPrimary else valueColor,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 2.dp)
        )
    }
}

/** Financial card with a tinted icon badge, a large figure, and optional detail / comparison lines. */
@Composable
fun MetricCard(
    label: String,
    value: String,
    icon: ImageVector,
    tint: Color,
    modifier: Modifier = Modifier,
    detail: String? = null,
    comparison: String? = null,
    comparisonColor: Color = Color.Unspecified,
    /** True when [value] is words ("Profit unavailable") rather than an amount, so it is set smaller. */
    valueIsText: Boolean = false
) {
    val c = HisabTheme.colors
    PremiumCard(modifier = modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(32.dp).clip(CircleShape).background(tint.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) { Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp)) }
            Spacer(Modifier.width(8.dp))
            Text(label, style = HisabText.supporting, color = c.textSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        Text(
            value.isolateLtr(),
            style = if (valueIsText) HisabText.body.copy(fontWeight = FontWeight.SemiBold)
            else HisabText.money.copy(fontSize = 20.sp, fontWeight = FontWeight.Bold),
            color = c.textPrimary,
            maxLines = 2,
            modifier = Modifier.padding(top = 10.dp)
        )
        if (detail != null) Text(detail, style = HisabText.metadata, color = c.textSecondary, modifier = Modifier.padding(top = 2.dp))
        if (comparison != null) {
            Text(
                comparison, style = HisabText.metadata,
                color = if (comparisonColor == Color.Unspecified) c.textSecondary else comparisonColor,
                modifier = Modifier.padding(top = 2.dp)
            )
        }
    }
}

@Composable
fun transactionTypeLabel(t: TransactionDisplayType): String = stringResource(
    when (t) {
        TransactionDisplayType.CashSale -> R.string.tx_cash_sale
        TransactionDisplayType.CreditSale -> R.string.tx_credit_sale
        TransactionDisplayType.PaymentReceived -> R.string.tx_payment_received
        TransactionDisplayType.Adjustment -> R.string.tx_adjustment
        TransactionDisplayType.PreviousUdhaar -> R.string.tx_previous_udhaar
    }
)

/** "18 Dec 2026" or "Date unavailable" when no real date was ever stored (never invented). */
@Composable
fun dateOrUnavailable(millis: Long?, locale: Locale): String =
    if (isKnownTime(millis)) formatDate(millis!!, locale) else stringResource(R.string.date_unavailable)

/**
 * One transaction row: orange for credit, emerald for payments received, neutral for cash sales and manual
 * adjustments, red when reversed. Tapping opens the existing detail screen (decided by the caller).
 */
@Composable
fun TransactionItem(
    row: TransactionRow,
    currency: Currency,
    locale: Locale,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = HisabTheme.colors
    val type = row.displayType
    val tint = when {
        row.reversed -> c.danger
        type == TransactionDisplayType.CreditSale || type == TransactionDisplayType.PreviousUdhaar -> c.accent
        type == TransactionDisplayType.PaymentReceived -> c.success
        else -> c.textSecondary
    }
    val icon = when (type) {
        TransactionDisplayType.CreditSale -> HisabIcons.Udhaar
        TransactionDisplayType.CashSale -> HisabIcons.Cash
        TransactionDisplayType.PaymentReceived -> HisabIcons.Payment
        TransactionDisplayType.Adjustment -> HisabIcons.Edit
        TransactionDisplayType.PreviousUdhaar -> HisabIcons.Calendar
    }
    val statusText = when {
        row.reversed -> stringResource(R.string.sale_status_reversed)
        type == TransactionDisplayType.PaymentReceived -> stringResource(R.string.tx_status_received)
        type == TransactionDisplayType.Adjustment || type == TransactionDisplayType.PreviousUdhaar ->
            stringResource(R.string.tx_status_recorded)
        row.remainingMinor > 0 && row.paidMinor > 0 -> stringResource(R.string.sale_status_partial)
        row.remainingMinor > 0 -> stringResource(R.string.sale_status_unpaid)
        else -> stringResource(R.string.sale_status_paid)
    }
    val title = row.customerName ?: stringResource(R.string.tx_walk_in)
    val sign = when (type) {
        TransactionDisplayType.PaymentReceived -> "+"
        TransactionDisplayType.Adjustment -> if (row.amountMinor > 0) "+" else ""
        else -> ""
    }
    PremiumCard(modifier = modifier, onClick = onClick) {
        Row(Modifier.fillMaxWidth().heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(40.dp).clip(CircleShape).background(tint.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) { Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp)) }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    title, style = HisabText.body.copy(fontWeight = FontWeight.SemiBold), color = c.textPrimary,
                    maxLines = 1, overflow = TextOverflow.Ellipsis
                )
                Text(transactionTypeLabel(type), style = HisabText.supporting, color = tint, maxLines = 1)
                val whenText = if (isKnownTime(row.time)) {
                    formatDate(row.time, locale) + " · " + formatTime(row.time, locale)
                } else stringResource(R.string.date_unavailable)
                Text(whenText, style = HisabText.metadata, color = c.textSecondary, maxLines = 1)
            }
            Spacer(Modifier.width(8.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    (sign + Money.format(row.amountMinor, currency)).isolateLtr(),
                    style = HisabText.money.copy(fontWeight = FontWeight.Bold),
                    color = if (row.reversed) c.danger else c.textPrimary, maxLines = 1
                )
                Text(statusText, style = HisabText.metadata, color = tint, maxLines = 1)
            }
        }
    }
}

/** A warning-toned note, used for incomplete cost data and other honest limitations. */
@Composable
fun NoteCard(text: String, modifier: Modifier = Modifier) {
    val c = HisabTheme.colors
    Row(
        modifier.fillMaxWidth().clip(RoundedCornerShape(HisabRadius.input))
            .background(c.warning.copy(alpha = 0.12f)).padding(12.dp),
        verticalAlignment = Alignment.Top
    ) {
        Icon(HisabIcons.Warning, null, tint = c.warning, modifier = Modifier.size(18.dp).padding(top = 2.dp))
        Spacer(Modifier.width(8.dp))
        Text(text, style = HisabText.supporting, color = c.textPrimary)
    }
}

/**
 * Two-step date correction. Step 1 picks the new business date; step 2 confirms it, shows old and new date, says
 * that amounts and balances do not change, and takes an optional reason. [onConfirm] gets the chosen day and the
 * reason. The original timestamps are never edited: the caller records an audit row.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateCorrectionDialog(
    currentEffectiveMillis: Long,
    locale: Locale,
    errorText: String?,
    busy: Boolean,
    onConfirm: (java.time.LocalDate, String) -> Unit,
    onDismiss: () -> Unit
) {
    val c = HisabTheme.colors
    val zone = ZoneId.systemDefault()
    val initial = if (isKnownTime(currentEffectiveMillis)) currentEffectiveMillis else System.currentTimeMillis()
    // The Material picker works in UTC midnights; start on the current local day.
    val localDay = Instant.ofEpochMilli(initial).atZone(zone).toLocalDate()
    val pickerState = rememberDatePickerState(
        initialSelectedDateMillis = localDay.atStartOfDay(java.time.ZoneOffset.UTC).toInstant().toEpochMilli()
    )
    var step by remember { mutableStateOf(1) }
    var reason by remember { mutableStateOf("") }
    val chosen: java.time.LocalDate? = pickerState.selectedDateMillis?.let {
        Instant.ofEpochMilli(it).atZone(java.time.ZoneOffset.UTC).toLocalDate()
    }

    if (step == 1) {
        DatePickerDialog(
            onDismissRequest = onDismiss,
            colors = hisabDatePickerColors(),
            shape = RoundedCornerShape(HisabRadius.card),
            tonalElevation = 0.dp,
            confirmButton = {
                DialogTextButton(
                    text = stringResource(R.string.next),
                    enabled = chosen != null,
                    onClick = { step = 2 }
                )
            },
            dismissButton = {
                DialogTextButton(text = stringResource(R.string.cancel), color = c.textSecondary, onClick = onDismiss)
            }
        ) { DatePicker(state = pickerState, colors = hisabDatePickerColors()) }
    } else if (chosen != null) {
        val plan = DateCorrectionMath.plan(currentEffectiveMillis, chosen, System.currentTimeMillis(), zone)
        val newMillis = (plan as? DateCorrectionPlan.Ok)?.newTime
        HisabDialog(
            title = stringResource(R.string.date_fix_confirm_title),
            onDismissRequest = { if (!busy) onDismiss() },
            confirmText = stringResource(R.string.date_fix_save),
            onConfirm = { onConfirm(chosen, reason) },
            confirmEnabled = !busy && plan is DateCorrectionPlan.Ok,
            dismissText = stringResource(R.string.back),
            onDismiss = { step = 1 },
            dismissEnabled = !busy,
            icon = HisabIcons.Calendar
        ) {
            DialogBody(
                stringResource(
                    R.string.date_fix_confirm_body,
                    if (isKnownTime(currentEffectiveMillis)) formatDate(currentEffectiveMillis, locale)
                    else stringResource(R.string.date_unavailable),
                    if (newMillis != null) formatDate(newMillis, locale) else formatDate(
                        chosen.atStartOfDay(zone).toInstant().toEpochMilli(), locale
                    )
                )
            )
            PremiumTextField(
                value = reason,
                onValueChange = { reason = it.take(200) },
                label = stringResource(R.string.date_fix_reason_optional),
                errorText = errorText ?: when (plan) {
                    DateCorrectionPlan.Unchanged -> stringResource(R.string.date_fix_unchanged)
                    DateCorrectionPlan.InFuture -> stringResource(R.string.date_fix_future)
                    else -> null
                },
                enabled = !busy,
                modifier = Modifier.padding(top = 16.dp)
            )
        }
=======
<<<<<<< HEAD
        Box(Modifier.size(width = 4.dp, height = 18.dp).clip(RoundedCornerShape(50)).background(c.accent))
        Spacer(Modifier.width(10.dp))
        Text(
            title, style = HisabText.sectionHeading.copy(fontWeight = FontWeight.Bold), color = c.textPrimary,
            modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis
        )
        if (actionText != null && onAction != null) {
            TextButton(onClick = onAction, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(actionText, color = c.accent, style = HisabText.supporting.copy(fontWeight = FontWeight.SemiBold))
            }
        }
    }
}

/** Screen title for the tab screens (Home, Reports): bold title, optional highlighted subtitle, trailing action. */
@Composable
fun ScreenHeader(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    subtitleIcon: ImageVector? = null,
    trailing: (@Composable () -> Unit)? = null
) {
    val c = HisabTheme.colors
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = HisabText.screenTitle, color = c.textPrimary, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (!subtitle.isNullOrBlank()) {
                Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (subtitleIcon != null) {
                        Icon(subtitleIcon, contentDescription = null, tint = c.highlight, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                    }
                    Text(subtitle, style = HisabText.supporting, color = c.highlight)
                }
            }
        }
        trailing?.invoke()
    }
}

/** Title row of a chart or report card: tinted icon badge, semi-bold title, optional trailing content. */
@Composable
fun CardTitle(
    title: String,
    icon: ImageVector,
    tint: Color,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null
) {
    val c = HisabTheme.colors
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(32.dp).clip(CircleShape).background(tint.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center
        ) { Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp)) }
        Spacer(Modifier.width(10.dp))
        Text(
            title,
            style = HisabText.body.copy(fontWeight = FontWeight.SemiBold),
            color = c.textPrimary,
            modifier = Modifier.weight(1f),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        trailing?.invoke()
    }
}

/** Small figure tile (label above, value below) used in 2-3 column stat grids inside a card. */
@Composable
fun StatTile(label: String, value: String, modifier: Modifier = Modifier, valueColor: Color = Color.Unspecified) {
    val c = HisabTheme.colors
    Column(
        modifier
            .clip(RoundedCornerShape(HisabRadius.input))
            .background(c.elevated.copy(alpha = if (c.isDark) 0.75f else 1f))
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Text(label, style = HisabText.metadata, color = c.textSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Text(
            value.isolateLtr(),
            style = HisabText.money.copy(fontWeight = FontWeight.Bold),
            color = if (valueColor == Color.Unspecified) c.textPrimary else valueColor,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 2.dp)
        )
    }
}

/** Financial card with a tinted icon badge, a large figure, and optional detail / comparison lines. */
@Composable
fun MetricCard(
    label: String,
    value: String,
    icon: ImageVector,
    tint: Color,
    modifier: Modifier = Modifier,
    detail: String? = null,
    comparison: String? = null,
    comparisonColor: Color = Color.Unspecified,
    /** True when [value] is words ("Profit unavailable") rather than an amount, so it is set smaller. */
    valueIsText: Boolean = false
) {
    val c = HisabTheme.colors
    PremiumCard(modifier = modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(32.dp).clip(CircleShape).background(tint.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) { Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp)) }
            Spacer(Modifier.width(8.dp))
            Text(label, style = HisabText.supporting, color = c.textSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        Text(
            value.isolateLtr(),
            style = if (valueIsText) HisabText.body.copy(fontWeight = FontWeight.SemiBold)
            else HisabText.money.copy(fontSize = 20.sp, fontWeight = FontWeight.Bold),
            color = c.textPrimary,
            maxLines = 2,
            modifier = Modifier.padding(top = 10.dp)
        )
        if (detail != null) Text(detail, style = HisabText.metadata, color = c.textSecondary, modifier = Modifier.padding(top = 2.dp))
        if (comparison != null) {
            Text(
                comparison, style = HisabText.metadata,
                color = if (comparisonColor == Color.Unspecified) c.textSecondary else comparisonColor,
                modifier = Modifier.padding(top = 2.dp)
            )
        }
    }
}

@Composable
fun transactionTypeLabel(t: TransactionDisplayType): String = stringResource(
    when (t) {
        TransactionDisplayType.CashSale -> R.string.tx_cash_sale
        TransactionDisplayType.CreditSale -> R.string.tx_credit_sale
        TransactionDisplayType.PaymentReceived -> R.string.tx_payment_received
        TransactionDisplayType.Adjustment -> R.string.tx_adjustment
        TransactionDisplayType.PreviousUdhaar -> R.string.tx_previous_udhaar
    }
)

/** "18 Dec 2026" or "Date unavailable" when no real date was ever stored (never invented). */
@Composable
fun dateOrUnavailable(millis: Long?, locale: Locale): String =
    if (isKnownTime(millis)) formatDate(millis!!, locale) else stringResource(R.string.date_unavailable)

/**
 * One transaction row: orange for credit, emerald for payments received, neutral for cash sales and manual
 * adjustments, red when reversed. Tapping opens the existing detail screen (decided by the caller).
 */
@Composable
fun TransactionItem(
    row: TransactionRow,
    currency: Currency,
    locale: Locale,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = HisabTheme.colors
    val type = row.displayType
    val tint = when {
        row.reversed -> c.danger
        type == TransactionDisplayType.CreditSale || type == TransactionDisplayType.PreviousUdhaar -> c.accent
        type == TransactionDisplayType.PaymentReceived -> c.success
        else -> c.textSecondary
    }
    val icon = when (type) {
        TransactionDisplayType.CreditSale -> HisabIcons.Udhaar
        TransactionDisplayType.CashSale -> HisabIcons.Cash
        TransactionDisplayType.PaymentReceived -> HisabIcons.Payment
        TransactionDisplayType.Adjustment -> HisabIcons.Edit
        TransactionDisplayType.PreviousUdhaar -> HisabIcons.Calendar
    }
    val statusText = when {
        row.reversed -> stringResource(R.string.sale_status_reversed)
        type == TransactionDisplayType.PaymentReceived -> stringResource(R.string.tx_status_received)
        type == TransactionDisplayType.Adjustment || type == TransactionDisplayType.PreviousUdhaar ->
            stringResource(R.string.tx_status_recorded)
        row.remainingMinor > 0 && row.paidMinor > 0 -> stringResource(R.string.sale_status_partial)
        row.remainingMinor > 0 -> stringResource(R.string.sale_status_unpaid)
        else -> stringResource(R.string.sale_status_paid)
    }
    val title = row.customerName ?: stringResource(R.string.tx_walk_in)
    val sign = when (type) {
        TransactionDisplayType.PaymentReceived -> "+"
        TransactionDisplayType.Adjustment -> if (row.amountMinor > 0) "+" else ""
        else -> ""
    }
    PremiumCard(modifier = modifier, onClick = onClick) {
        Row(Modifier.fillMaxWidth().heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(40.dp).clip(CircleShape).background(tint.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) { Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp)) }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    title, style = HisabText.body.copy(fontWeight = FontWeight.SemiBold), color = c.textPrimary,
                    maxLines = 1, overflow = TextOverflow.Ellipsis
                )
                Text(transactionTypeLabel(type), style = HisabText.supporting, color = tint, maxLines = 1)
                val whenText = if (isKnownTime(row.time)) {
                    formatDate(row.time, locale) + " · " + formatTime(row.time, locale)
                } else stringResource(R.string.date_unavailable)
                Text(whenText, style = HisabText.metadata, color = c.textSecondary, maxLines = 1)
            }
            Spacer(Modifier.width(8.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    (sign + Money.format(row.amountMinor, currency)).isolateLtr(),
                    style = HisabText.money.copy(fontWeight = FontWeight.Bold),
                    color = if (row.reversed) c.danger else c.textPrimary, maxLines = 1
                )
                Text(statusText, style = HisabText.metadata, color = tint, maxLines = 1)
            }
        }
    }
}

/** A warning-toned note, used for incomplete cost data and other honest limitations. */
@Composable
fun NoteCard(text: String, modifier: Modifier = Modifier) {
    val c = HisabTheme.colors
    Row(
        modifier.fillMaxWidth().clip(RoundedCornerShape(HisabRadius.input))
            .background(c.warning.copy(alpha = 0.12f)).padding(12.dp),
        verticalAlignment = Alignment.Top
    ) {
        Icon(HisabIcons.Warning, null, tint = c.warning, modifier = Modifier.size(18.dp).padding(top = 2.dp))
        Spacer(Modifier.width(8.dp))
        Text(text, style = HisabText.supporting, color = c.textPrimary)
    }
}

/**
 * Two-step date correction. Step 1 picks the new business date; step 2 confirms it, shows old and new date, says
 * that amounts and balances do not change, and takes an optional reason. [onConfirm] gets the chosen day and the
 * reason. The original timestamps are never edited: the caller records an audit row.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateCorrectionDialog(
    currentEffectiveMillis: Long,
    locale: Locale,
    errorText: String?,
    busy: Boolean,
    onConfirm: (java.time.LocalDate, String) -> Unit,
    onDismiss: () -> Unit
) {
    val c = HisabTheme.colors
    val zone = ZoneId.systemDefault()
    val initial = if (isKnownTime(currentEffectiveMillis)) currentEffectiveMillis else System.currentTimeMillis()
    // The Material picker works in UTC midnights; start on the current local day.
    val localDay = Instant.ofEpochMilli(initial).atZone(zone).toLocalDate()
    val pickerState = rememberDatePickerState(
        initialSelectedDateMillis = localDay.atStartOfDay(java.time.ZoneOffset.UTC).toInstant().toEpochMilli()
    )
    var step by remember { mutableStateOf(1) }
    var reason by remember { mutableStateOf("") }
    val chosen: java.time.LocalDate? = pickerState.selectedDateMillis?.let {
        Instant.ofEpochMilli(it).atZone(java.time.ZoneOffset.UTC).toLocalDate()
    }

    if (step == 1) {
        DatePickerDialog(
            onDismissRequest = onDismiss,
            colors = hisabDatePickerColors(),
            shape = RoundedCornerShape(HisabRadius.card),
            tonalElevation = 0.dp,
            confirmButton = {
                DialogTextButton(
                    text = stringResource(R.string.next),
                    enabled = chosen != null,
                    onClick = { step = 2 }
                )
            },
            dismissButton = {
                DialogTextButton(text = stringResource(R.string.cancel), color = c.textSecondary, onClick = onDismiss)
            }
        ) { DatePicker(state = pickerState, colors = hisabDatePickerColors()) }
    } else if (chosen != null) {
        val plan = DateCorrectionMath.plan(currentEffectiveMillis, chosen, System.currentTimeMillis(), zone)
        val newMillis = (plan as? DateCorrectionPlan.Ok)?.newTime
        HisabDialog(
            title = stringResource(R.string.date_fix_confirm_title),
            onDismissRequest = { if (!busy) onDismiss() },
            confirmText = stringResource(R.string.date_fix_save),
            onConfirm = { onConfirm(chosen, reason) },
            confirmEnabled = !busy && plan is DateCorrectionPlan.Ok,
            dismissText = stringResource(R.string.back),
            onDismiss = { step = 1 },
            dismissEnabled = !busy,
            icon = HisabIcons.Calendar
        ) {
            DialogBody(
                stringResource(
                    R.string.date_fix_confirm_body,
                    if (isKnownTime(currentEffectiveMillis)) formatDate(currentEffectiveMillis, locale)
                    else stringResource(R.string.date_unavailable),
                    if (newMillis != null) formatDate(newMillis, locale) else formatDate(
                        chosen.atStartOfDay(zone).toInstant().toEpochMilli(), locale
                    )
                )
            )
            PremiumTextField(
                value = reason,
                onValueChange = { reason = it.take(200) },
                label = stringResource(R.string.date_fix_reason_optional),
                errorText = errorText ?: when (plan) {
                    DateCorrectionPlan.Unchanged -> stringResource(R.string.date_fix_unchanged)
                    DateCorrectionPlan.InFuture -> stringResource(R.string.date_fix_future)
                    else -> null
                },
                enabled = !busy,
                modifier = Modifier.padding(top = 16.dp)
            )
        }
=======
        Text(
            title, style = HisabText.sectionHeading, color = c.textPrimary,
            modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis
        )
        if (actionText != null && onAction != null) {
            TextButton(onClick = onAction, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(actionText, color = c.accent, style = HisabText.supporting.copy(fontWeight = FontWeight.SemiBold))
            }
        }
    }
}

/** Financial card with a tinted icon badge, a large figure, and optional detail / comparison lines. */
@Composable
fun MetricCard(
    label: String,
    value: String,
    icon: ImageVector,
    tint: Color,
    modifier: Modifier = Modifier,
    detail: String? = null,
    comparison: String? = null,
    comparisonColor: Color = Color.Unspecified,
    /** True when [value] is words ("Profit unavailable") rather than an amount, so it is set smaller. */
    valueIsText: Boolean = false
) {
    val c = HisabTheme.colors
    PremiumCard(modifier = modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(32.dp).clip(CircleShape).background(tint.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) { Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp)) }
            Spacer(Modifier.width(8.dp))
            Text(label, style = HisabText.supporting, color = c.textSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        Text(
            value.isolateLtr(),
            style = if (valueIsText) HisabText.body.copy(fontWeight = FontWeight.SemiBold)
            else HisabText.money.copy(fontSize = 20.sp, fontWeight = FontWeight.Bold),
            color = c.textPrimary,
            maxLines = 2,
            modifier = Modifier.padding(top = 10.dp)
        )
        if (detail != null) Text(detail, style = HisabText.metadata, color = c.textSecondary, modifier = Modifier.padding(top = 2.dp))
        if (comparison != null) {
            Text(
                comparison, style = HisabText.metadata,
                color = if (comparisonColor == Color.Unspecified) c.textSecondary else comparisonColor,
                modifier = Modifier.padding(top = 2.dp)
            )
        }
    }
}

@Composable
fun transactionTypeLabel(t: TransactionDisplayType): String = stringResource(
    when (t) {
        TransactionDisplayType.CashSale -> R.string.tx_cash_sale
        TransactionDisplayType.CreditSale -> R.string.tx_credit_sale
        TransactionDisplayType.PaymentReceived -> R.string.tx_payment_received
        TransactionDisplayType.Adjustment -> R.string.tx_adjustment
        TransactionDisplayType.PreviousUdhaar -> R.string.tx_previous_udhaar
    }
)

/** "18 Dec 2026" or "Date unavailable" when no real date was ever stored (never invented). */
@Composable
fun dateOrUnavailable(millis: Long?, locale: Locale): String =
    if (isKnownTime(millis)) formatDate(millis!!, locale) else stringResource(R.string.date_unavailable)

/**
 * One transaction row: orange for credit, emerald for payments received, neutral for cash sales and manual
 * adjustments, red when reversed. Tapping opens the existing detail screen (decided by the caller).
 */
@Composable
fun TransactionItem(
    row: TransactionRow,
    currency: Currency,
    locale: Locale,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = HisabTheme.colors
    val type = row.displayType
    val tint = when {
        row.reversed -> c.danger
        type == TransactionDisplayType.CreditSale || type == TransactionDisplayType.PreviousUdhaar -> c.accent
        type == TransactionDisplayType.PaymentReceived -> c.success
        else -> c.textSecondary
    }
    val icon = when (type) {
        TransactionDisplayType.CreditSale -> HisabIcons.Udhaar
        TransactionDisplayType.CashSale -> HisabIcons.Cash
        TransactionDisplayType.PaymentReceived -> HisabIcons.Payment
        TransactionDisplayType.Adjustment -> HisabIcons.Edit
        TransactionDisplayType.PreviousUdhaar -> HisabIcons.Calendar
    }
    val statusText = when {
        row.reversed -> stringResource(R.string.sale_status_reversed)
        type == TransactionDisplayType.PaymentReceived -> stringResource(R.string.tx_status_received)
        type == TransactionDisplayType.Adjustment || type == TransactionDisplayType.PreviousUdhaar ->
            stringResource(R.string.tx_status_recorded)
        row.remainingMinor > 0 && row.paidMinor > 0 -> stringResource(R.string.sale_status_partial)
        row.remainingMinor > 0 -> stringResource(R.string.sale_status_unpaid)
        else -> stringResource(R.string.sale_status_paid)
    }
    val title = row.customerName ?: stringResource(R.string.tx_walk_in)
    val sign = when (type) {
        TransactionDisplayType.PaymentReceived -> "+"
        TransactionDisplayType.Adjustment -> if (row.amountMinor > 0) "+" else ""
        else -> ""
    }
    PremiumCard(modifier = modifier, onClick = onClick) {
        Row(Modifier.fillMaxWidth().heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(40.dp).clip(CircleShape).background(tint.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) { Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp)) }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    title, style = HisabText.body.copy(fontWeight = FontWeight.SemiBold), color = c.textPrimary,
                    maxLines = 1, overflow = TextOverflow.Ellipsis
                )
                Text(transactionTypeLabel(type), style = HisabText.supporting, color = tint, maxLines = 1)
                val whenText = if (isKnownTime(row.time)) {
                    formatDate(row.time, locale) + " · " + formatTime(row.time, locale)
                } else stringResource(R.string.date_unavailable)
                Text(whenText, style = HisabText.metadata, color = c.textSecondary, maxLines = 1)
            }
            Spacer(Modifier.width(8.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    (sign + Money.format(row.amountMinor, currency)).isolateLtr(),
                    style = HisabText.money.copy(fontWeight = FontWeight.Bold),
                    color = if (row.reversed) c.danger else c.textPrimary, maxLines = 1
                )
                Text(statusText, style = HisabText.metadata, color = tint, maxLines = 1)
            }
        }
    }
}

/** A warning-toned note, used for incomplete cost data and other honest limitations. */
@Composable
fun NoteCard(text: String, modifier: Modifier = Modifier) {
    val c = HisabTheme.colors
    Row(
        modifier.fillMaxWidth().clip(RoundedCornerShape(HisabRadius.input))
            .background(c.warning.copy(alpha = 0.12f)).padding(12.dp),
        verticalAlignment = Alignment.Top
    ) {
        Icon(HisabIcons.Warning, null, tint = c.warning, modifier = Modifier.size(18.dp).padding(top = 2.dp))
        Spacer(Modifier.width(8.dp))
        Text(text, style = HisabText.supporting, color = c.textPrimary)
    }
}

/**
 * Two-step date correction. Step 1 picks the new business date; step 2 confirms it, shows old and new date, says
 * that amounts and balances do not change, and takes an optional reason. [onConfirm] gets the chosen day and the
 * reason. The original timestamps are never edited: the caller records an audit row.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateCorrectionDialog(
    currentEffectiveMillis: Long,
    locale: Locale,
    errorText: String?,
    busy: Boolean,
    onConfirm: (java.time.LocalDate, String) -> Unit,
    onDismiss: () -> Unit
) {
    val c = HisabTheme.colors
    val zone = ZoneId.systemDefault()
    val initial = if (isKnownTime(currentEffectiveMillis)) currentEffectiveMillis else System.currentTimeMillis()
    // The Material picker works in UTC midnights; start on the current local day.
    val localDay = Instant.ofEpochMilli(initial).atZone(zone).toLocalDate()
    val pickerState = rememberDatePickerState(
        initialSelectedDateMillis = localDay.atStartOfDay(java.time.ZoneOffset.UTC).toInstant().toEpochMilli()
    )
    var step by remember { mutableStateOf(1) }
    var reason by remember { mutableStateOf("") }
    val chosen: java.time.LocalDate? = pickerState.selectedDateMillis?.let {
        Instant.ofEpochMilli(it).atZone(java.time.ZoneOffset.UTC).toLocalDate()
    }

    if (step == 1) {
        DatePickerDialog(
            onDismissRequest = onDismiss,
            colors = hisabDatePickerColors(),
            confirmButton = {
                TextButton(enabled = chosen != null, onClick = { step = 2 }) {
                    Text(stringResource(R.string.next), color = c.accent)
                }
            },
            dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel), color = c.textSecondary) } }
        ) { DatePicker(state = pickerState, colors = hisabDatePickerColors()) }
    } else if (chosen != null) {
        val plan = DateCorrectionMath.plan(currentEffectiveMillis, chosen, System.currentTimeMillis(), zone)
        val newMillis = (plan as? DateCorrectionPlan.Ok)?.newTime
        AlertDialog(
            onDismissRequest = { if (!busy) onDismiss() },
            containerColor = c.elevated,
            shape = RoundedCornerShape(HisabRadius.card),
            title = { Text(stringResource(R.string.date_fix_confirm_title), style = HisabText.sectionHeading, color = c.textPrimary) },
            text = {
                Column {
                    Text(
                        stringResource(
                            R.string.date_fix_confirm_body,
                            if (isKnownTime(currentEffectiveMillis)) formatDate(currentEffectiveMillis, locale)
                            else stringResource(R.string.date_unavailable),
                            if (newMillis != null) formatDate(newMillis, locale) else formatDate(
                                chosen.atStartOfDay(zone).toInstant().toEpochMilli(), locale
                            )
                        ),
                        style = HisabText.body, color = c.textSecondary
                    )
                    PremiumTextField(
                        value = reason,
                        onValueChange = { reason = it.take(200) },
                        label = stringResource(R.string.date_fix_reason_optional),
                        errorText = errorText ?: when (plan) {
                            DateCorrectionPlan.Unchanged -> stringResource(R.string.date_fix_unchanged)
                            DateCorrectionPlan.InFuture -> stringResource(R.string.date_fix_future)
                            else -> null
                        },
                        enabled = !busy,
                        modifier = Modifier.padding(top = 16.dp)
                    )
                }
            },
            confirmButton = {
                TextButton(enabled = !busy && plan is DateCorrectionPlan.Ok, onClick = { onConfirm(chosen, reason) }) {
                    Text(stringResource(R.string.date_fix_save), color = c.accent)
                }
            },
            dismissButton = {
                TextButton(enabled = !busy, onClick = { step = 1 }) {
                    Text(stringResource(R.string.back), color = c.textSecondary)
                }
            }
        )
>>>>>>> branch 'main' of https://github.com/rjali3233/HisabBook.git
>>>>>>> branch 'main' of https://github.com/rjali3233/HisabBook.git
    }
}

@Composable
fun dateCorrectionError(result: DateCorrectionResult?): String? = when (result) {
    null, is DateCorrectionResult.Saved -> null
    DateCorrectionResult.Unchanged -> stringResource(R.string.date_fix_unchanged)
    DateCorrectionResult.InFuture -> stringResource(R.string.date_fix_future)
    DateCorrectionResult.NotFound -> stringResource(R.string.date_fix_not_found)
    DateCorrectionResult.NotAllowed -> stringResource(R.string.date_fix_not_allowed)
}
