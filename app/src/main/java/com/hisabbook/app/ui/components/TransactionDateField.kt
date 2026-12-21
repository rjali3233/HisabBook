package com.hisabbook.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
<<<<<<< HEAD
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.hisabbook.app.R
import com.hisabbook.app.domain.Backdating
import com.hisabbook.app.domain.LedgerProblem
import com.hisabbook.app.ui.i18n.formatLocalDate
import com.hisabbook.app.ui.i18n.formatLocalTime
import com.hisabbook.app.ui.i18n.isolateLtr
import com.hisabbook.app.ui.theme.HisabRadius
import com.hisabbook.app.ui.theme.HisabText
import com.hisabbook.app.ui.theme.HisabTheme
import java.time.LocalDate
import java.time.LocalTime
import com.hisabbook.app.ui.icons.HisabIcons

/**
 * Transaction date for every entry form. The default is today; the user can pick any past day with the calendar
 * (future days and days before [Backdating.EARLIEST] cannot be selected), or use the Today / Yesterday shortcuts.
 * When [allowTime] is true the user may also add an optional clock time; without one a past day is stored as a
 * date only.
 *
 * Layout follows the app language: in Urdu the whole field mirrors to right-to-left through Compose's layout
 * direction. Dates are formatted for the language by java.time, so no text is reversed by hand.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionDateField(
    date: LocalDate,
    time: LocalTime?,
    onDateChange: (LocalDate) -> Unit,
    onTimeChange: (LocalTime?) -> Unit,
    modifier: Modifier = Modifier,
    label: String = stringResource(R.string.backdate_field_label),
    allowTime: Boolean = true,
    errorText: String? = null
) {
    val c = HisabTheme.colors
    val locale = LocalConfiguration.current.locales[0]
    val today = LocalDate.now()
    var pickingDate by rememberSaveable { mutableStateOf(false) }
    var pickingTime by rememberSaveable { mutableStateOf(false) }
    val isHistorical = date.isBefore(today)
    val shape = RoundedCornerShape(HisabRadius.input)

    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(label, style = HisabText.supporting, color = c.textSecondary)

        Row(
            Modifier
                .fillMaxWidth()
                .heightMin48()
                .background(c.surface, shape)
                .border(1.dp, if (errorText != null) c.danger else if (isHistorical) c.accent else c.border, shape)
                .clickableCard { pickingDate = true }
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(HisabIcons.Calendar, contentDescription = null, tint = c.accent, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    formatLocalDate(date, locale),
                    style = HisabText.body.copy(fontWeight = FontWeight.SemiBold),
                    color = c.textPrimary
                )
                val sub = when {
                    date == today -> stringResource(R.string.backdate_today)
                    date == today.minusDays(1) -> stringResource(R.string.backdate_yesterday)
                    else -> stringResource(R.string.backdate_days_ago, java.time.temporal.ChronoUnit.DAYS.between(date, today).toInt())
                }
                Text(
                    if (time != null) sub + " · " + formatLocalTime(time, locale) else sub,
                    style = HisabText.metadata, color = c.textSecondary
                )
            }
            Text(stringResource(R.string.backdate_change), style = HisabText.supporting, color = c.accent)
        }

        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            HisabChip(stringResource(R.string.backdate_today), date == today, { onDateChange(today) })
            HisabChip(stringResource(R.string.backdate_yesterday), date == today.minusDays(1), { onDateChange(today.minusDays(1)) })
            if (allowTime) {
                if (time == null) {
                    HisabChip(stringResource(R.string.backdate_add_time), false, { pickingTime = true })
                } else {
                    HisabChip(formatLocalTime(time, locale), true, { pickingTime = true })
                    HisabChip(stringResource(R.string.backdate_remove_time), false, { onTimeChange(null) })
                }
            }
        }

        if (isHistorical) {
            Text(
                stringResource(R.string.backdate_historical_hint, formatLocalDate(today, locale)),
                style = HisabText.metadata, color = c.highlight
            )
        }
        if (errorText != null) {
            Text(errorText, style = HisabText.supporting, color = c.danger)
        }
    }

    if (pickingDate) {
        val range = Backdating.EARLIEST.year..today.year
        val state = rememberDatePickerState(
            initialSelectedDateMillis = Backdating.toPickerMillis(date),
            initialDisplayedMonthMillis = Backdating.toPickerMillis(date),
            yearRange = range,
            selectableDates = remember(today) {
                object : SelectableDates {
                    override fun isSelectableDate(utcTimeMillis: Long): Boolean =
                        Backdating.isSelectable(Backdating.fromPickerMillis(utcTimeMillis), today)

                    override fun isSelectableYear(year: Int): Boolean = year in range
                }
            }
        )
        val colors = hisabDatePickerColors()
        DatePickerDialog(
            onDismissRequest = { pickingDate = false },
            colors = colors,
            shape = RoundedCornerShape(HisabRadius.card),
            tonalElevation = 0.dp,
            confirmButton = {
                DialogTextButton(
                    text = stringResource(R.string.range_apply),
                    enabled = state.selectedDateMillis != null,
                    onClick = {
                        state.selectedDateMillis?.let { onDateChange(Backdating.fromPickerMillis(it)) }
                        pickingDate = false
                    }
                )
            },
            dismissButton = {
                DialogTextButton(
                    text = stringResource(R.string.cancel),
                    color = c.textSecondary,
                    onClick = { pickingDate = false }
                )
            }
        ) { DatePicker(state = state, colors = colors) }
    }

    if (pickingTime) {
        val initial = time ?: LocalTime.now().withSecond(0).withNano(0)
        val state = rememberTimePickerState(initialHour = initial.hour, initialMinute = initial.minute, is24Hour = false)
        HisabDialog(
            title = stringResource(R.string.backdate_time_title),
            onDismissRequest = { pickingTime = false },
            confirmText = stringResource(R.string.range_apply),
            onConfirm = {
                onTimeChange(LocalTime.of(state.hour, state.minute))
                pickingTime = false
            },
            dismissText = stringResource(R.string.cancel),
            icon = HisabIcons.Calendar
        ) {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                TimePicker(
                    state = state,
                    colors = TimePickerDefaults.colors(
                        clockDialColor = c.surface,
                        selectorColor = c.accent,
                        containerColor = c.elevated,
                        clockDialSelectedContentColor = c.onAccent,
                        clockDialUnselectedContentColor = c.textPrimary,
                        timeSelectorSelectedContainerColor = c.accent.copy(alpha = 0.22f),
                        timeSelectorUnselectedContainerColor = c.surface,
                        timeSelectorSelectedContentColor = c.textPrimary,
                        timeSelectorUnselectedContentColor = c.textPrimary
                    )
                )
            }
        }
    }
}

/** One fact in a confirmation dialog: a label and its value. [value] is already formatted (and LTR-isolated if numeric). */
data class ConfirmFact(val label: String, val value: String)

/**
 * Asked before a HISTORICAL entry is saved (a business date earlier than today). It states plainly what will be
 * recorded, under which date, and that the record is stamped with today as the day it was typed in. [warning] shows
 * a soft hint such as "a similar entry already exists". The confirm button is disabled while [busy] so a second tap
 * cannot submit twice.
 */
@Composable
fun HistoricalConfirmDialog(
    title: String,
    facts: List<ConfirmFact>,
    note: String,
    confirmText: String,
    busy: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    warning: String? = null
) {
    val c = HisabTheme.colors
    HisabDialog(
        title = title,
        onDismissRequest = { if (!busy) onDismiss() },
        confirmText = confirmText,
        onConfirm = onConfirm,
        confirmEnabled = !busy,
        dismissText = stringResource(R.string.cancel),
        onDismiss = onDismiss,
        dismissEnabled = !busy,
        icon = HisabIcons.Calendar
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            facts.forEach { f ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(f.label, style = HisabText.supporting, color = c.textSecondary, modifier = Modifier.weight(1f))
                    Spacer(Modifier.width(12.dp))
                    Text(f.value, style = HisabText.body.copy(fontWeight = FontWeight.SemiBold), color = c.textPrimary)
                }
            }
            Spacer(Modifier.height(2.dp))
            Text(note, style = HisabText.metadata, color = c.textSecondary)
            if (warning != null) Text(warning, style = HisabText.supporting, color = c.warning)
        }
    }
=======
<<<<<<< HEAD
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.hisabbook.app.R
import com.hisabbook.app.domain.Backdating
import com.hisabbook.app.domain.LedgerProblem
import com.hisabbook.app.ui.i18n.formatLocalDate
import com.hisabbook.app.ui.i18n.formatLocalTime
import com.hisabbook.app.ui.i18n.isolateLtr
import com.hisabbook.app.ui.theme.HisabRadius
import com.hisabbook.app.ui.theme.HisabText
import com.hisabbook.app.ui.theme.HisabTheme
import java.time.LocalDate
import java.time.LocalTime
import com.hisabbook.app.ui.icons.HisabIcons

/**
 * Transaction date for every entry form. The default is today; the user can pick any past day with the calendar
 * (future days and days before [Backdating.EARLIEST] cannot be selected), or use the Today / Yesterday shortcuts.
 * When [allowTime] is true the user may also add an optional clock time; without one a past day is stored as a
 * date only.
 *
 * Layout follows the app language: in Urdu the whole field mirrors to right-to-left through Compose's layout
 * direction. Dates are formatted for the language by java.time, so no text is reversed by hand.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionDateField(
    date: LocalDate,
    time: LocalTime?,
    onDateChange: (LocalDate) -> Unit,
    onTimeChange: (LocalTime?) -> Unit,
    modifier: Modifier = Modifier,
    label: String = stringResource(R.string.backdate_field_label),
    allowTime: Boolean = true,
    errorText: String? = null
) {
    val c = HisabTheme.colors
    val locale = LocalConfiguration.current.locales[0]
    val today = LocalDate.now()
    var pickingDate by rememberSaveable { mutableStateOf(false) }
    var pickingTime by rememberSaveable { mutableStateOf(false) }
    val isHistorical = date.isBefore(today)
    val shape = RoundedCornerShape(HisabRadius.input)

    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(label, style = HisabText.supporting, color = c.textSecondary)

        Row(
            Modifier
                .fillMaxWidth()
                .heightMin48()
                .background(c.surface, shape)
                .border(1.dp, if (errorText != null) c.danger else if (isHistorical) c.accent else c.border, shape)
                .clickableCard { pickingDate = true }
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(HisabIcons.Calendar, contentDescription = null, tint = c.accent, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    formatLocalDate(date, locale),
                    style = HisabText.body.copy(fontWeight = FontWeight.SemiBold),
                    color = c.textPrimary
                )
                val sub = when {
                    date == today -> stringResource(R.string.backdate_today)
                    date == today.minusDays(1) -> stringResource(R.string.backdate_yesterday)
                    else -> stringResource(R.string.backdate_days_ago, java.time.temporal.ChronoUnit.DAYS.between(date, today).toInt())
                }
                Text(
                    if (time != null) sub + " · " + formatLocalTime(time, locale) else sub,
                    style = HisabText.metadata, color = c.textSecondary
                )
            }
            Text(stringResource(R.string.backdate_change), style = HisabText.supporting, color = c.accent)
        }

        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            HisabChip(stringResource(R.string.backdate_today), date == today, { onDateChange(today) })
            HisabChip(stringResource(R.string.backdate_yesterday), date == today.minusDays(1), { onDateChange(today.minusDays(1)) })
            if (allowTime) {
                if (time == null) {
                    HisabChip(stringResource(R.string.backdate_add_time), false, { pickingTime = true })
                } else {
                    HisabChip(formatLocalTime(time, locale), true, { pickingTime = true })
                    HisabChip(stringResource(R.string.backdate_remove_time), false, { onTimeChange(null) })
                }
            }
        }

        if (isHistorical) {
            Text(
                stringResource(R.string.backdate_historical_hint, formatLocalDate(today, locale)),
                style = HisabText.metadata, color = c.highlight
            )
        }
        if (errorText != null) {
            Text(errorText, style = HisabText.supporting, color = c.danger)
        }
    }

    if (pickingDate) {
        val range = Backdating.EARLIEST.year..today.year
        val state = rememberDatePickerState(
            initialSelectedDateMillis = Backdating.toPickerMillis(date),
            initialDisplayedMonthMillis = Backdating.toPickerMillis(date),
            yearRange = range,
            selectableDates = remember(today) {
                object : SelectableDates {
                    override fun isSelectableDate(utcTimeMillis: Long): Boolean =
                        Backdating.isSelectable(Backdating.fromPickerMillis(utcTimeMillis), today)

                    override fun isSelectableYear(year: Int): Boolean = year in range
                }
            }
        )
        val colors = hisabDatePickerColors()
        DatePickerDialog(
            onDismissRequest = { pickingDate = false },
            colors = colors,
            shape = RoundedCornerShape(HisabRadius.card),
            tonalElevation = 0.dp,
            confirmButton = {
                DialogTextButton(
                    text = stringResource(R.string.range_apply),
                    enabled = state.selectedDateMillis != null,
                    onClick = {
                        state.selectedDateMillis?.let { onDateChange(Backdating.fromPickerMillis(it)) }
                        pickingDate = false
                    }
                )
            },
            dismissButton = {
                DialogTextButton(
                    text = stringResource(R.string.cancel),
                    color = c.textSecondary,
                    onClick = { pickingDate = false }
                )
            }
        ) { DatePicker(state = state, colors = colors) }
    }

    if (pickingTime) {
        val initial = time ?: LocalTime.now().withSecond(0).withNano(0)
        val state = rememberTimePickerState(initialHour = initial.hour, initialMinute = initial.minute, is24Hour = false)
        HisabDialog(
            title = stringResource(R.string.backdate_time_title),
            onDismissRequest = { pickingTime = false },
            confirmText = stringResource(R.string.range_apply),
            onConfirm = {
                onTimeChange(LocalTime.of(state.hour, state.minute))
                pickingTime = false
            },
            dismissText = stringResource(R.string.cancel),
            icon = HisabIcons.Calendar
        ) {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                TimePicker(
                    state = state,
                    colors = TimePickerDefaults.colors(
                        clockDialColor = c.surface,
                        selectorColor = c.accent,
                        containerColor = c.elevated,
                        clockDialSelectedContentColor = c.onAccent,
                        clockDialUnselectedContentColor = c.textPrimary,
                        timeSelectorSelectedContainerColor = c.accent.copy(alpha = 0.22f),
                        timeSelectorUnselectedContainerColor = c.surface,
                        timeSelectorSelectedContentColor = c.textPrimary,
                        timeSelectorUnselectedContentColor = c.textPrimary
                    )
                )
            }
        }
    }
}

/** One fact in a confirmation dialog: a label and its value. [value] is already formatted (and LTR-isolated if numeric). */
data class ConfirmFact(val label: String, val value: String)

/**
 * Asked before a HISTORICAL entry is saved (a business date earlier than today). It states plainly what will be
 * recorded, under which date, and that the record is stamped with today as the day it was typed in. [warning] shows
 * a soft hint such as "a similar entry already exists". The confirm button is disabled while [busy] so a second tap
 * cannot submit twice.
 */
@Composable
fun HistoricalConfirmDialog(
    title: String,
    facts: List<ConfirmFact>,
    note: String,
    confirmText: String,
    busy: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    warning: String? = null
) {
    val c = HisabTheme.colors
    HisabDialog(
        title = title,
        onDismissRequest = { if (!busy) onDismiss() },
        confirmText = confirmText,
        onConfirm = onConfirm,
        confirmEnabled = !busy,
        dismissText = stringResource(R.string.cancel),
        onDismiss = onDismiss,
        dismissEnabled = !busy,
        icon = HisabIcons.Calendar
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            facts.forEach { f ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(f.label, style = HisabText.supporting, color = c.textSecondary, modifier = Modifier.weight(1f))
                    Spacer(Modifier.width(12.dp))
                    Text(f.value, style = HisabText.body.copy(fontWeight = FontWeight.SemiBold), color = c.textPrimary)
                }
            }
            Spacer(Modifier.height(2.dp))
            Text(note, style = HisabText.metadata, color = c.textSecondary)
            if (warning != null) Text(warning, style = HisabText.supporting, color = c.warning)
        }
    }
=======
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.hisabbook.app.R
import com.hisabbook.app.domain.Backdating
import com.hisabbook.app.domain.LedgerProblem
import com.hisabbook.app.ui.i18n.formatLocalDate
import com.hisabbook.app.ui.i18n.formatLocalTime
import com.hisabbook.app.ui.i18n.isolateLtr
import com.hisabbook.app.ui.theme.HisabRadius
import com.hisabbook.app.ui.theme.HisabText
import com.hisabbook.app.ui.theme.HisabTheme
import java.time.LocalDate
import java.time.LocalTime
import com.hisabbook.app.ui.icons.HisabIcons

/**
 * Transaction date for every entry form. The default is today; the user can pick any past day with the calendar
 * (future days and days before [Backdating.EARLIEST] cannot be selected), or use the Today / Yesterday shortcuts.
 * When [allowTime] is true the user may also add an optional clock time; without one a past day is stored as a
 * date only.
 *
 * Layout follows the app language: in Urdu the whole field mirrors to right-to-left through Compose's layout
 * direction. Dates are formatted for the language by java.time, so no text is reversed by hand.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionDateField(
    date: LocalDate,
    time: LocalTime?,
    onDateChange: (LocalDate) -> Unit,
    onTimeChange: (LocalTime?) -> Unit,
    modifier: Modifier = Modifier,
    label: String = stringResource(R.string.backdate_field_label),
    allowTime: Boolean = true,
    errorText: String? = null
) {
    val c = HisabTheme.colors
    val locale = LocalConfiguration.current.locales[0]
    val today = LocalDate.now()
    var pickingDate by rememberSaveable { mutableStateOf(false) }
    var pickingTime by rememberSaveable { mutableStateOf(false) }
    val isHistorical = date.isBefore(today)
    val shape = RoundedCornerShape(HisabRadius.input)

    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(label, style = HisabText.supporting, color = c.textSecondary)

        Row(
            Modifier
                .fillMaxWidth()
                .heightMin48()
                .background(c.surface, shape)
                .border(1.dp, if (errorText != null) c.danger else if (isHistorical) c.accent else c.border, shape)
                .clickableCard { pickingDate = true }
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(HisabIcons.Calendar, contentDescription = null, tint = c.accent, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    formatLocalDate(date, locale),
                    style = HisabText.body.copy(fontWeight = FontWeight.SemiBold),
                    color = c.textPrimary
                )
                val sub = when {
                    date == today -> stringResource(R.string.backdate_today)
                    date == today.minusDays(1) -> stringResource(R.string.backdate_yesterday)
                    else -> stringResource(R.string.backdate_days_ago, java.time.temporal.ChronoUnit.DAYS.between(date, today).toInt())
                }
                Text(
                    if (time != null) sub + " · " + formatLocalTime(time, locale) else sub,
                    style = HisabText.metadata, color = c.textSecondary
                )
            }
            Text(stringResource(R.string.backdate_change), style = HisabText.supporting, color = c.accent)
        }

        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            HisabChip(stringResource(R.string.backdate_today), date == today, { onDateChange(today) })
            HisabChip(stringResource(R.string.backdate_yesterday), date == today.minusDays(1), { onDateChange(today.minusDays(1)) })
            if (allowTime) {
                if (time == null) {
                    HisabChip(stringResource(R.string.backdate_add_time), false, { pickingTime = true })
                } else {
                    HisabChip(formatLocalTime(time, locale), true, { pickingTime = true })
                    HisabChip(stringResource(R.string.backdate_remove_time), false, { onTimeChange(null) })
                }
            }
        }

        if (isHistorical) {
            Text(
                stringResource(R.string.backdate_historical_hint, formatLocalDate(today, locale)),
                style = HisabText.metadata, color = c.highlight
            )
        }
        if (errorText != null) {
            Text(errorText, style = HisabText.supporting, color = c.danger)
        }
    }

    if (pickingDate) {
        val range = Backdating.EARLIEST.year..today.year
        val state = rememberDatePickerState(
            initialSelectedDateMillis = Backdating.toPickerMillis(date),
            initialDisplayedMonthMillis = Backdating.toPickerMillis(date),
            yearRange = range,
            selectableDates = remember(today) {
                object : SelectableDates {
                    override fun isSelectableDate(utcTimeMillis: Long): Boolean =
                        Backdating.isSelectable(Backdating.fromPickerMillis(utcTimeMillis), today)

                    override fun isSelectableYear(year: Int): Boolean = year in range
                }
            }
        )
        val colors = hisabDatePickerColors()
        DatePickerDialog(
            onDismissRequest = { pickingDate = false },
            colors = colors,
            confirmButton = {
                TextButton(
                    enabled = state.selectedDateMillis != null,
                    onClick = {
                        state.selectedDateMillis?.let { onDateChange(Backdating.fromPickerMillis(it)) }
                        pickingDate = false
                    }
                ) { Text(stringResource(R.string.range_apply), color = c.accent) }
            },
            dismissButton = {
                TextButton(onClick = { pickingDate = false }) { Text(stringResource(R.string.cancel), color = c.textSecondary) }
            }
        ) { DatePicker(state = state, colors = colors) }
    }

    if (pickingTime) {
        val initial = time ?: LocalTime.now().withSecond(0).withNano(0)
        val state = rememberTimePickerState(initialHour = initial.hour, initialMinute = initial.minute, is24Hour = false)
        AlertDialog(
            onDismissRequest = { pickingTime = false },
            containerColor = c.elevated,
            shape = RoundedCornerShape(HisabRadius.card),
            title = { Text(stringResource(R.string.backdate_time_title), style = HisabText.sectionHeading, color = c.textPrimary) },
            text = {
                TimePicker(
                    state = state,
                    colors = TimePickerDefaults.colors(
                        clockDialColor = c.surface,
                        selectorColor = c.accent,
                        containerColor = c.elevated,
                        clockDialSelectedContentColor = c.onAccent,
                        clockDialUnselectedContentColor = c.textPrimary,
                        timeSelectorSelectedContainerColor = c.accent.copy(alpha = 0.22f),
                        timeSelectorUnselectedContainerColor = c.surface,
                        timeSelectorSelectedContentColor = c.textPrimary,
                        timeSelectorUnselectedContentColor = c.textPrimary
                    )
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    onTimeChange(LocalTime.of(state.hour, state.minute))
                    pickingTime = false
                }) { Text(stringResource(R.string.range_apply), color = c.accent) }
            },
            dismissButton = {
                TextButton(onClick = { pickingTime = false }) { Text(stringResource(R.string.cancel), color = c.textSecondary) }
            }
        )
    }
}

/** One fact in a confirmation dialog: a label and its value. [value] is already formatted (and LTR-isolated if numeric). */
data class ConfirmFact(val label: String, val value: String)

/**
 * Asked before a HISTORICAL entry is saved (a business date earlier than today). It states plainly what will be
 * recorded, under which date, and that the record is stamped with today as the day it was typed in. [warning] shows
 * a soft hint such as "a similar entry already exists". The confirm button is disabled while [busy] so a second tap
 * cannot submit twice.
 */
@Composable
fun HistoricalConfirmDialog(
    title: String,
    facts: List<ConfirmFact>,
    note: String,
    confirmText: String,
    busy: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    warning: String? = null
) {
    val c = HisabTheme.colors
    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        containerColor = c.elevated,
        shape = RoundedCornerShape(HisabRadius.card),
        title = { Text(title, style = HisabText.sectionHeading, color = c.textPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                facts.forEach { f ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(f.label, style = HisabText.supporting, color = c.textSecondary, modifier = Modifier.weight(1f))
                        Spacer(Modifier.width(12.dp))
                        Text(f.value, style = HisabText.body.copy(fontWeight = FontWeight.SemiBold), color = c.textPrimary)
                    }
                }
                Spacer(Modifier.height(2.dp))
                Text(note, style = HisabText.metadata, color = c.textSecondary)
                if (warning != null) Text(warning, style = HisabText.supporting, color = c.warning)
            }
        },
        confirmButton = {
            TextButton(onClick = onConfirm, enabled = !busy) { Text(confirmText, color = if (busy) c.textSecondary else c.accent) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !busy) { Text(stringResource(R.string.cancel), color = c.textSecondary) }
        }
    )
>>>>>>> branch 'main' of https://github.com/rjali3233/HisabBook.git
>>>>>>> branch 'main' of https://github.com/rjali3233/HisabBook.git
}

/** A small "Entered later" pill for ledger rows whose business date is earlier than the day they were recorded. */
@Composable
fun HistoricalBadge(text: String, modifier: Modifier = Modifier) {
    val c = HisabTheme.colors
    Text(
        text,
        style = HisabText.metadata,
        color = c.highlight,
        modifier = modifier
            .background(c.accent.copy(alpha = 0.14f), RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 3.dp)
    )
}

private fun Modifier.heightMin48(): Modifier = this.then(Modifier.defaultMinSize(minHeight = 48.dp))

private fun Modifier.clickableCard(onClick: () -> Unit): Modifier =
    this.then(Modifier.clickable(role = androidx.compose.ui.semantics.Role.Button, onClick = onClick))

/** The message for a rejected date, or null when the date is fine. Shared by every form that has a date. */
@Composable
fun backdateErrorText(problem: LedgerProblem?): String? = when (problem) {
    LedgerProblem.DateInFuture -> stringResource(R.string.backdate_error_future)
    LedgerProblem.DateTooOld -> stringResource(R.string.backdate_error_too_old)
    LedgerProblem.DateMissing -> stringResource(R.string.backdate_error_missing)
    else -> null
}
