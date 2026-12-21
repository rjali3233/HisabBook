package com.hisabbook.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.hisabbook.app.R
import com.hisabbook.app.data.db.CategoryEntity
import com.hisabbook.app.data.db.CategoryResult
import com.hisabbook.app.data.db.CustomUnitResult
import com.hisabbook.app.data.db.UnitDimension
import com.hisabbook.app.data.db.UnitEntity
import com.hisabbook.app.ui.i18n.isolateLtr
import com.hisabbook.app.ui.theme.HisabRadius
import com.hisabbook.app.ui.theme.HisabSizes
import com.hisabbook.app.ui.theme.HisabText
import com.hisabbook.app.ui.theme.HisabTheme
import kotlinx.coroutines.launch
import com.hisabbook.app.ui.icons.HisabIcons

/** Read-only field that looks like [PremiumTextField] and opens a picker when tapped. */
@Composable
fun SelectorField(
    label: String,
    value: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    errorText: String? = null
) {
    val c = HisabTheme.colors
    val shape = RoundedCornerShape(HisabRadius.input)
    Column(modifier.fillMaxWidth()) {
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 60.dp)
                .clip(shape)
                .background(c.surface)
                .border(1.dp, if (errorText != null) c.danger else c.border, shape)
                .clickable(role = Role.Button, onClick = onClick)
                .padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(label, style = HisabText.metadata, color = c.textSecondary)
                Text(
                    value.ifEmpty { " " },
                    style = HisabText.body,
                    color = c.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(HisabIcons.ChevronDown, contentDescription = null, tint = c.textSecondary)
        }
        if (errorText != null) {
            Text(
                errorText,
                style = HisabText.metadata,
                color = c.danger,
                modifier = Modifier.padding(start = 16.dp, top = 4.dp)
            )
        }
    }
}

@Composable
internal fun PickerDialog(title: String, onDismiss: () -> Unit, content: LazyListScope.() -> Unit) {
    val c = HisabTheme.colors
    val shape = RoundedCornerShape(HisabRadius.card)
    Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .fillMaxWidth()
                .heightIn(max = 560.dp)
                .clip(shape)
                .background(c.elevated)
                .border(1.dp, c.border, shape)
                .padding(vertical = 16.dp)
        ) {
            Text(
                title,
                style = HisabText.sectionHeading,
                color = c.textPrimary,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)
            )
            LazyColumn(Modifier.weight(1f, fill = false), content = content)
        }
    }
}

@Composable
internal fun PickerRow(text: String, trailing: String?, selected: Boolean, onClick: () -> Unit) {
    val c = HisabTheme.colors
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = HisabSizes.minTouchTarget)
            .selectable(selected = selected, onClick = onClick, role = Role.RadioButton)
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text,
            style = HisabText.body,
            color = if (selected) c.accent else c.textPrimary,
            modifier = Modifier.weight(1f)
        )
        if (trailing != null) {
            Text(trailing.isolateLtr(), style = HisabText.supporting, color = c.textSecondary)
            Spacer(Modifier.width(8.dp))
        }
        if (selected) Icon(HisabIcons.Check, contentDescription = null, tint = c.accent)
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text,
        style = HisabText.metadata,
        color = HisabTheme.colors.textSecondary,
        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 2.dp)
    )
}

private val DimensionOrder = listOf(
    UnitDimension.WEIGHT, UnitDimension.VOLUME, UnitDimension.COUNT, UnitDimension.LENGTH, UnitDimension.OTHER
)

/** Picks the unit a price refers to. Built-in units are grouped by measurement family; custom units can be added inline. */
@Composable
fun UnitSelector(
    label: String,
    selected: UnitEntity?,
    units: List<UnitEntity>,
    onSelect: (UnitEntity) -> Unit,
    onCreateCustom: suspend (name: String, symbol: String, reference: UnitEntity?, amount: String) -> CustomUnitResult,
    modifier: Modifier = Modifier,
    errorText: String? = null
) {
    val c = HisabTheme.colors
    var open by remember { mutableStateOf(false) }
    var adding by remember { mutableStateOf(false) }
    var newName by remember { mutableStateOf("") }
    var newSymbol by remember { mutableStateOf("") }
    var reference by remember { mutableStateOf<UnitEntity?>(null) }
    var amount by remember { mutableStateOf("") }
    var addError by remember { mutableStateOf<Int?>(null) }
    val scope = rememberCoroutineScope()

    fun close() {
        open = false
        adding = false
        newName = ""
        newSymbol = ""
        reference = null
        amount = ""
        addError = null
    }

    SelectorField(
        label = label,
        value = selected?.let { "${unitDisplayName(it)} (${it.symbol})" }.orEmpty(),
        onClick = { open = true },
        modifier = modifier,
        errorText = errorText
    )

    if (open) {
        PickerDialog(title = stringResource(R.string.unit_dialog_title), onDismiss = ::close) {
            DimensionOrder.forEach { dimension ->
                val group = units.filter { it.dimension == dimension }
                if (group.isNotEmpty()) {
                    item(key = "h_${dimension.name}") { SectionLabel(dimensionLabel(dimension)) }
                    items(group.size, key = { group[it].id }) { index ->
                        val unit = group[index]
                        PickerRow(
                            text = unitDisplayName(unit),
                            trailing = unit.symbol,
                            selected = unit.id == selected?.id,
                            onClick = {
                                onSelect(unit)
                                close()
                            }
                        )
                    }
                }
            }
            item(key = "add_custom") {
                if (!adding) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = HisabSizes.minTouchTarget)
                            .clickable(role = Role.Button) { adding = true }
                            .padding(horizontal = 20.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(stringResource(R.string.add_custom_unit), style = HisabText.body, color = c.accent)
                    }
                } else {
                    Column(
                        Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PremiumTextField(
                            value = newName,
                            onValueChange = { newName = it.take(30); addError = null },
                            label = stringResource(R.string.custom_unit_name)
                        )
                        PremiumTextField(
                            value = newSymbol,
                            onValueChange = { newSymbol = it.take(10); addError = null },
                            label = stringResource(R.string.custom_unit_symbol)
                        )
                        Text(
                            stringResource(R.string.custom_unit_equals_hint),
                            style = HisabText.metadata,
                            color = c.textSecondary
                        )
                        Row(
                            Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            HisabChip(stringResource(R.string.custom_unit_no_conversion), reference == null, {
                                reference = null
                                addError = null
                            })
                            units.filter { it.dimension.convertible }.forEach { unit ->
                                HisabChip(unit.symbol, reference?.id == unit.id, {
                                    reference = unit
                                    addError = null
                                })
                            }
                        }
                        if (reference != null) {
                            PremiumTextField(
                                value = amount,
                                onValueChange = { amount = it.take(16); addError = null },
                                label = stringResource(R.string.custom_unit_equals_amount, reference?.symbol.orEmpty()),
                                keyboardType = KeyboardType.Decimal
                            )
                        }
                        if (addError != null) {
                            Text(
                                stringResource(addError!!),
                                style = HisabText.metadata,
                                color = c.danger
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            SecondaryActionButton(
                                stringResource(R.string.cancel),
                                { adding = false; addError = null },
                                Modifier.weight(1f)
                            )
                            PrimaryActionButton(
                                stringResource(R.string.add),
                                {
                                    scope.launch {
                                        when (onCreateCustom(newName, newSymbol, reference, amount)) {
                                            CustomUnitResult.Created -> close()
                                            CustomUnitResult.Invalid -> addError = R.string.custom_unit_error
                                            CustomUnitResult.InvalidConversion -> addError = R.string.custom_unit_conversion_error
                                            CustomUnitResult.Duplicate -> addError = R.string.custom_unit_exists
                                        }
                                    }
                                },
                                Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Picks a category (or none); a new category can be created inline. */
@Composable
fun CategorySelector(
    label: String,
    selectedId: Long?,
    categories: List<CategoryEntity>,
    onSelect: (Long?) -> Unit,
    onCreate: suspend (name: String) -> CategoryResult,
    modifier: Modifier = Modifier
) {
    val c = HisabTheme.colors
    var open by remember { mutableStateOf(false) }
    var adding by remember { mutableStateOf(false) }
    var newName by remember { mutableStateOf("") }
    var addError by remember { mutableStateOf<Int?>(null) }
    val scope = rememberCoroutineScope()

    fun close() {
        open = false
        adding = false
        newName = ""
        addError = null
    }

    SelectorField(
        label = label,
        value = categories.firstOrNull { it.id == selectedId }?.name ?: stringResource(R.string.category_none),
        onClick = { open = true },
        modifier = modifier
    )

    if (open) {
        PickerDialog(title = stringResource(R.string.category_dialog_title), onDismiss = ::close) {
            item(key = "none") {
                PickerRow(
                    text = stringResource(R.string.category_none),
                    trailing = null,
                    selected = selectedId == null,
                    onClick = { onSelect(null); close() }
                )
            }
            items(categories.size, key = { categories[it].id }) { index ->
                val category = categories[index]
                PickerRow(
                    text = category.name,
                    trailing = null,
                    selected = category.id == selectedId,
                    onClick = { onSelect(category.id); close() }
                )
            }
            item(key = "add_category") {
                if (!adding) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = HisabSizes.minTouchTarget)
                            .clickable(role = Role.Button) { adding = true }
                            .padding(horizontal = 20.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(stringResource(R.string.add_category), style = HisabText.body, color = c.accent)
                    }
                } else {
                    Column(
                        Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PremiumTextField(
                            value = newName,
                            onValueChange = { newName = it.take(40); addError = null },
                            label = stringResource(R.string.category_name),
                            errorText = addError?.let { stringResource(it) }
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            SecondaryActionButton(
                                stringResource(R.string.cancel),
                                { adding = false; addError = null },
                                Modifier.weight(1f)
                            )
                            PrimaryActionButton(
                                stringResource(R.string.add),
                                {
                                    scope.launch {
                                        when (onCreate(newName)) {
                                            CategoryResult.Ok -> close()
                                            CategoryResult.Invalid -> addError = R.string.category_name_error
                                            CategoryResult.Duplicate, CategoryResult.InUse -> addError = R.string.category_exists
                                        }
                                    }
                                },
                                Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }
    }
}
