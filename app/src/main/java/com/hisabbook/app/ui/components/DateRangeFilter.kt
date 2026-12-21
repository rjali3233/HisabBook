package com.hisabbook.app.ui.components

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
<<<<<<< HEAD
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerColors
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.hisabbook.app.R
import com.hisabbook.app.domain.DatePreset
import com.hisabbook.app.domain.DateRange
import com.hisabbook.app.domain.DateRanges
import com.hisabbook.app.domain.RangeSelection
import com.hisabbook.app.ui.theme.HisabRadius
import com.hisabbook.app.ui.theme.HisabTheme
import java.time.ZoneId

/** Date picker colours in the Warm Obsidian palette (burnt-orange selection on the elevated surface). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun hisabDatePickerColors(): DatePickerColors {
    val c = HisabTheme.colors
    return DatePickerDefaults.colors(
        containerColor = c.elevated,
        titleContentColor = c.textSecondary,
        headlineContentColor = c.textPrimary,
        weekdayContentColor = c.textSecondary,
        subheadContentColor = c.textSecondary,
        navigationContentColor = c.textPrimary,
        yearContentColor = c.textPrimary,
        currentYearContentColor = c.highlight,
        selectedYearContentColor = c.onAccent,
        selectedYearContainerColor = c.accent,
        dayContentColor = c.textPrimary,
        disabledDayContentColor = c.textSecondary.copy(alpha = 0.45f),
        selectedDayContentColor = c.onAccent,
        selectedDayContainerColor = c.accent,
        todayContentColor = c.highlight,
        todayDateBorderColor = c.highlight,
        dayInSelectionRangeContentColor = c.textPrimary,
        dayInSelectionRangeContainerColor = c.accent.copy(alpha = 0.22f),
        dividerColor = c.border
    )
}

/** Presets of the customer ledger and statement (Stage 7, extended in Stage 10). */
val LedgerPresets: List<Pair<DatePreset, Int>> = listOf(
    DatePreset.AllTime to R.string.range_all_time,
    DatePreset.Today to R.string.range_today,
    DatePreset.Yesterday to R.string.range_yesterday,
    DatePreset.ThisWeek to R.string.range_this_week,
    DatePreset.ThisMonth to R.string.range_this_month,
    DatePreset.LastMonth to R.string.range_last_month,
    DatePreset.ThisYear to R.string.range_this_year,
    DatePreset.Custom to R.string.range_custom
)

/** Presets of the Reports screen. There is no "all time": every report needs a bounded period. */
val ReportPresets: List<Pair<DatePreset, Int>> = listOf(
    DatePreset.Today to R.string.range_today,
    DatePreset.Yesterday to R.string.range_yesterday,
    DatePreset.ThisWeek to R.string.range_this_week,
    DatePreset.LastWeek to R.string.range_last_week,
    DatePreset.ThisMonth to R.string.range_this_month,
    DatePreset.LastMonth to R.string.range_last_month,
    DatePreset.ThisYear to R.string.range_this_year,
    DatePreset.Custom to R.string.range_custom
)

/**
 * Preset chips plus a custom range picker. Used by the customer ledger, the statement and the reports.
 * Both dates of a custom range are included. [onClear], when given, shows a "Clear" chip while a custom range
 * is active and returns the caller to its default filter.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateRangeFilter(
    selection: RangeSelection,
    onSelect: (RangeSelection) -> Unit,
    modifier: Modifier = Modifier,
    presets: List<Pair<DatePreset, Int>> = LedgerPresets,
    onClear: (() -> Unit)? = null
) {
    var picking by remember { mutableStateOf(false) }
    Row(
        modifier = modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        presets.forEach { (preset, label) ->
            HisabChip(
                label = stringResource(label),
                selected = selection.preset == preset,
                onClick = {
                    if (preset == DatePreset.Custom) picking = true else onSelect(RangeSelection(preset))
                }
            )
        }
        if (onClear != null && selection.preset == DatePreset.Custom) {
            HisabChip(label = stringResource(R.string.range_clear), selected = false, onClick = onClear)
        }
    }

    if (picking) {
        val state = rememberDateRangePickerState()
        val c = HisabTheme.colors
        val colors = hisabDatePickerColors()
        DatePickerDialog(
            onDismissRequest = { picking = false },
            colors = colors,
            shape = RoundedCornerShape(HisabRadius.card),
            tonalElevation = 0.dp,
            confirmButton = {
                DialogTextButton(
                    text = stringResource(R.string.range_apply),
                    enabled = state.selectedStartDateMillis != null && state.selectedEndDateMillis != null,
                    onClick = {
                        val start = state.selectedStartDateMillis
                        val end = state.selectedEndDateMillis
                        val range: DateRange? =
                            if (start != null && end != null) DateRanges.custom(start, end, ZoneId.systemDefault()) else null
                        if (range != null) {
                            onSelect(RangeSelection(DatePreset.Custom, range))
                            picking = false
                        }
                    }
                )
            },
            dismissButton = {
                Row {
                    if (onClear != null) {
                        DialogTextButton(
                            text = stringResource(R.string.range_clear),
                            color = c.textSecondary,
                            onClick = { picking = false; onClear() }
                        )
                    }
                    DialogTextButton(
                        text = stringResource(R.string.cancel),
                        color = c.textSecondary,
                        onClick = { picking = false }
                    )
=======
<<<<<<< HEAD
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerColors
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.hisabbook.app.R
import com.hisabbook.app.domain.DatePreset
import com.hisabbook.app.domain.DateRange
import com.hisabbook.app.domain.DateRanges
import com.hisabbook.app.domain.RangeSelection
import com.hisabbook.app.ui.theme.HisabRadius
import com.hisabbook.app.ui.theme.HisabTheme
import java.time.ZoneId

/** Date picker colours in the Warm Obsidian palette (burnt-orange selection on the elevated surface). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun hisabDatePickerColors(): DatePickerColors {
    val c = HisabTheme.colors
    return DatePickerDefaults.colors(
        containerColor = c.elevated,
        titleContentColor = c.textSecondary,
        headlineContentColor = c.textPrimary,
        weekdayContentColor = c.textSecondary,
        subheadContentColor = c.textSecondary,
        navigationContentColor = c.textPrimary,
        yearContentColor = c.textPrimary,
        currentYearContentColor = c.highlight,
        selectedYearContentColor = c.onAccent,
        selectedYearContainerColor = c.accent,
        dayContentColor = c.textPrimary,
        disabledDayContentColor = c.textSecondary.copy(alpha = 0.45f),
        selectedDayContentColor = c.onAccent,
        selectedDayContainerColor = c.accent,
        todayContentColor = c.highlight,
        todayDateBorderColor = c.highlight,
        dayInSelectionRangeContentColor = c.textPrimary,
        dayInSelectionRangeContainerColor = c.accent.copy(alpha = 0.22f),
        dividerColor = c.border
    )
}

/** Presets of the customer ledger and statement (Stage 7, extended in Stage 10). */
val LedgerPresets: List<Pair<DatePreset, Int>> = listOf(
    DatePreset.AllTime to R.string.range_all_time,
    DatePreset.Today to R.string.range_today,
    DatePreset.Yesterday to R.string.range_yesterday,
    DatePreset.ThisWeek to R.string.range_this_week,
    DatePreset.ThisMonth to R.string.range_this_month,
    DatePreset.LastMonth to R.string.range_last_month,
    DatePreset.ThisYear to R.string.range_this_year,
    DatePreset.Custom to R.string.range_custom
)

/** Presets of the Reports screen. There is no "all time": every report needs a bounded period. */
val ReportPresets: List<Pair<DatePreset, Int>> = listOf(
    DatePreset.Today to R.string.range_today,
    DatePreset.Yesterday to R.string.range_yesterday,
    DatePreset.ThisWeek to R.string.range_this_week,
    DatePreset.LastWeek to R.string.range_last_week,
    DatePreset.ThisMonth to R.string.range_this_month,
    DatePreset.LastMonth to R.string.range_last_month,
    DatePreset.ThisYear to R.string.range_this_year,
    DatePreset.Custom to R.string.range_custom
)

/**
 * Preset chips plus a custom range picker. Used by the customer ledger, the statement and the reports.
 * Both dates of a custom range are included. [onClear], when given, shows a "Clear" chip while a custom range
 * is active and returns the caller to its default filter.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateRangeFilter(
    selection: RangeSelection,
    onSelect: (RangeSelection) -> Unit,
    modifier: Modifier = Modifier,
    presets: List<Pair<DatePreset, Int>> = LedgerPresets,
    onClear: (() -> Unit)? = null
) {
    var picking by remember { mutableStateOf(false) }
    Row(
        modifier = modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        presets.forEach { (preset, label) ->
            HisabChip(
                label = stringResource(label),
                selected = selection.preset == preset,
                onClick = {
                    if (preset == DatePreset.Custom) picking = true else onSelect(RangeSelection(preset))
                }
            )
        }
        if (onClear != null && selection.preset == DatePreset.Custom) {
            HisabChip(label = stringResource(R.string.range_clear), selected = false, onClick = onClear)
        }
    }

    if (picking) {
        val state = rememberDateRangePickerState()
        val c = HisabTheme.colors
        val colors = hisabDatePickerColors()
        DatePickerDialog(
            onDismissRequest = { picking = false },
            colors = colors,
            shape = RoundedCornerShape(HisabRadius.card),
            tonalElevation = 0.dp,
            confirmButton = {
                DialogTextButton(
                    text = stringResource(R.string.range_apply),
                    enabled = state.selectedStartDateMillis != null && state.selectedEndDateMillis != null,
                    onClick = {
                        val start = state.selectedStartDateMillis
                        val end = state.selectedEndDateMillis
                        val range: DateRange? =
                            if (start != null && end != null) DateRanges.custom(start, end, ZoneId.systemDefault()) else null
                        if (range != null) {
                            onSelect(RangeSelection(DatePreset.Custom, range))
                            picking = false
                        }
                    }
                )
            },
            dismissButton = {
                Row {
                    if (onClear != null) {
                        DialogTextButton(
                            text = stringResource(R.string.range_clear),
                            color = c.textSecondary,
                            onClick = { picking = false; onClear() }
                        )
                    }
                    DialogTextButton(
                        text = stringResource(R.string.cancel),
                        color = c.textSecondary,
                        onClick = { picking = false }
                    )
=======
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerColors
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.hisabbook.app.R
import com.hisabbook.app.domain.DatePreset
import com.hisabbook.app.domain.DateRange
import com.hisabbook.app.domain.DateRanges
import com.hisabbook.app.domain.RangeSelection
import com.hisabbook.app.ui.theme.HisabTheme
import java.time.ZoneId

/** Date picker colours in the Warm Obsidian palette (burnt-orange selection on the elevated surface). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun hisabDatePickerColors(): DatePickerColors {
    val c = HisabTheme.colors
    return DatePickerDefaults.colors(
        containerColor = c.elevated,
        titleContentColor = c.textSecondary,
        headlineContentColor = c.textPrimary,
        weekdayContentColor = c.textSecondary,
        subheadContentColor = c.textSecondary,
        dayContentColor = c.textPrimary,
        selectedDayContentColor = c.onAccent,
        selectedDayContainerColor = c.accent,
        todayContentColor = c.highlight,
        todayDateBorderColor = c.highlight,
        dayInSelectionRangeContentColor = c.textPrimary,
        dayInSelectionRangeContainerColor = c.accent.copy(alpha = 0.22f)
    )
}

/** Presets of the customer ledger and statement (Stage 7, extended in Stage 10). */
val LedgerPresets: List<Pair<DatePreset, Int>> = listOf(
    DatePreset.AllTime to R.string.range_all_time,
    DatePreset.Today to R.string.range_today,
    DatePreset.Yesterday to R.string.range_yesterday,
    DatePreset.ThisWeek to R.string.range_this_week,
    DatePreset.ThisMonth to R.string.range_this_month,
    DatePreset.LastMonth to R.string.range_last_month,
    DatePreset.ThisYear to R.string.range_this_year,
    DatePreset.Custom to R.string.range_custom
)

/** Presets of the Reports screen. There is no "all time": every report needs a bounded period. */
val ReportPresets: List<Pair<DatePreset, Int>> = listOf(
    DatePreset.Today to R.string.range_today,
    DatePreset.Yesterday to R.string.range_yesterday,
    DatePreset.ThisWeek to R.string.range_this_week,
    DatePreset.LastWeek to R.string.range_last_week,
    DatePreset.ThisMonth to R.string.range_this_month,
    DatePreset.LastMonth to R.string.range_last_month,
    DatePreset.ThisYear to R.string.range_this_year,
    DatePreset.Custom to R.string.range_custom
)

/**
 * Preset chips plus a custom range picker. Used by the customer ledger, the statement and the reports.
 * Both dates of a custom range are included. [onClear], when given, shows a "Clear" chip while a custom range
 * is active and returns the caller to its default filter.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateRangeFilter(
    selection: RangeSelection,
    onSelect: (RangeSelection) -> Unit,
    modifier: Modifier = Modifier,
    presets: List<Pair<DatePreset, Int>> = LedgerPresets,
    onClear: (() -> Unit)? = null
) {
    var picking by remember { mutableStateOf(false) }
    Row(
        modifier = modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        presets.forEach { (preset, label) ->
            HisabChip(
                label = stringResource(label),
                selected = selection.preset == preset,
                onClick = {
                    if (preset == DatePreset.Custom) picking = true else onSelect(RangeSelection(preset))
                }
            )
        }
        if (onClear != null && selection.preset == DatePreset.Custom) {
            HisabChip(label = stringResource(R.string.range_clear), selected = false, onClick = onClear)
        }
    }

    if (picking) {
        val state = rememberDateRangePickerState()
        val c = HisabTheme.colors
        val colors = hisabDatePickerColors()
        DatePickerDialog(
            onDismissRequest = { picking = false },
            colors = colors,
            confirmButton = {
                TextButton(
                    enabled = state.selectedStartDateMillis != null && state.selectedEndDateMillis != null,
                    onClick = {
                        val start = state.selectedStartDateMillis
                        val end = state.selectedEndDateMillis
                        val range: DateRange? =
                            if (start != null && end != null) DateRanges.custom(start, end, ZoneId.systemDefault()) else null
                        if (range != null) {
                            onSelect(RangeSelection(DatePreset.Custom, range))
                            picking = false
                        }
                    }
                ) { Text(stringResource(R.string.range_apply), color = c.accent) }
            },
            dismissButton = {
                Row {
                    if (onClear != null) {
                        TextButton(onClick = { picking = false; onClear() }) {
                            Text(stringResource(R.string.range_clear), color = c.textSecondary)
                        }
                    }
                    TextButton(onClick = { picking = false }) {
                        Text(stringResource(R.string.cancel), color = c.textSecondary)
                    }
>>>>>>> branch 'main' of https://github.com/rjali3233/HisabBook.git
>>>>>>> branch 'main' of https://github.com/rjali3233/HisabBook.git
                }
            }
        ) {
            DateRangePicker(state = state, colors = colors, modifier = Modifier.height(500.dp))
        }
    }
}
