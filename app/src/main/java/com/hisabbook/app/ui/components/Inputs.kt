package com.hisabbook.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import com.hisabbook.app.R
import com.hisabbook.app.ui.theme.HisabRadius
import com.hisabbook.app.ui.theme.HisabSizes
import com.hisabbook.app.ui.theme.HisabText
import com.hisabbook.app.ui.theme.HisabTheme
import com.hisabbook.app.ui.icons.HisabIcons

/** Search box: rounded pill-like field, orange cursor and focus ring, clear button with a 48dp target. */
@Composable
fun SearchField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier
) {
    val c = HisabTheme.colors
    val shape = RoundedCornerShape(HisabRadius.input)
    var focused by remember { mutableStateOf(false) }
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = true,
        textStyle = HisabText.body.copy(color = c.textPrimary),
        cursorBrush = SolidColor(c.accent),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = HisabSizes.minTouchTarget + 4.dp)
            .clip(shape)
            .background(c.surface)
            .border(1.dp, if (focused) c.accent else c.border, shape)
            .onFocusChanged { focused = it.isFocused },
        decorationBox = { inner ->
            Row(
                modifier = Modifier.padding(start = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    HisabIcons.Search,
                    contentDescription = null,
                    tint = if (focused) c.accent else c.textSecondary,
                    modifier = Modifier.size(20.dp)
                )
                Box(Modifier.weight(1f).padding(horizontal = 12.dp), contentAlignment = Alignment.CenterStart) {
                    if (value.isEmpty()) Text(placeholder, style = HisabText.body, color = c.textSecondary, maxLines = 1)
                    inner()
                }
                if (value.isNotEmpty()) {
                    Box(
                        Modifier
                            .size(HisabSizes.minTouchTarget)
                            .clickable(role = Role.Button) { onValueChange("") },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            HisabIcons.Close,
                            contentDescription = stringResource(R.string.clear),
                            tint = c.textSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                } else {
                    Spacer(Modifier.width(16.dp))
                }
            }
        }
    )
}

/** Amount entry: decimal keyboard, always left-to-right, currency symbol as prefix. */
@Composable
fun MoneyInput(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    currencySymbol: String,
    modifier: Modifier = Modifier,
    errorText: String? = null,
    hint: String? = null,
    enabled: Boolean = true
) {
    PremiumTextField(
        value = value,
        onValueChange = { raw -> onValueChange(raw.filter { it.isDigit() || it == '.' || it == ',' || it == '\u066B' }.take(15)) },
        label = label,
        prefix = currencySymbol,
        keyboardType = KeyboardType.Decimal,
        forceLtr = true,
        errorText = errorText,
        hint = hint,
        enabled = enabled,
        modifier = modifier
    )
}

/**
 * Filter chip. Selected = orange tint with an orange outline; unselected = quiet surface. A 48dp touch target
 * surrounds the compact pill, and the label never wraps so chips scroll sideways instead of being clipped.
 */
@Composable
fun HisabChip(label: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val c = HisabTheme.colors
    val shape = RoundedCornerShape(50)
    Box(
        modifier = modifier
            .heightIn(min = HisabSizes.minTouchTarget)
            .clip(shape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { this.selected = selected },
        contentAlignment = Alignment.Center
    ) {
        Box(
            Modifier
                .clip(shape)
                .background(if (selected) c.accent.copy(alpha = 0.16f) else c.surface)
                .border(1.dp, if (selected) c.accent else c.border, shape)
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            Text(
                label,
                style = HisabText.supporting.copy(fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal),
                color = if (selected) c.highlight else c.textPrimary,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

/** Two-or-three option switch, e.g. sort by Name / Balance. Each segment is at least 48dp tall. */
@Composable
fun SegmentedControl(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val c = HisabTheme.colors
    val shape = RoundedCornerShape(50)
    Row(
        modifier = modifier
            .clip(shape)
            .background(c.surface)
            .border(1.dp, c.border, shape)
            .padding(3.dp)
    ) {
        options.forEachIndexed { index, label ->
            val selected = index == selectedIndex
            Box(
                Modifier
                    .heightIn(min = HisabSizes.minTouchTarget - 6.dp)
                    .clip(shape)
                    .background(if (selected) c.accent.copy(alpha = 0.18f) else androidx.compose.ui.graphics.Color.Transparent)
                    .clickable(role = Role.RadioButton) { onSelect(index) }
                    .semantics { this.selected = selected }
                    .padding(horizontal = 18.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    label,
                    style = HisabText.supporting.copy(fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal),
                    color = if (selected) c.highlight else c.textSecondary,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}
<<<<<<< HEAD

/** Small orange caption above a group of form fields ("Required", "Optional", "Payment details"). */
@Composable
fun FormSectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        style = HisabText.supporting.copy(fontWeight = FontWeight.SemiBold),
        color = HisabTheme.colors.highlight,
        modifier = modifier.padding(start = 4.dp)
    )
}
=======
<<<<<<< HEAD

/** Small orange caption above a group of form fields ("Required", "Optional", "Payment details"). */
@Composable
fun FormSectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        style = HisabText.supporting.copy(fontWeight = FontWeight.SemiBold),
        color = HisabTheme.colors.highlight,
        modifier = modifier.padding(start = 4.dp)
    )
}
=======
>>>>>>> branch 'main' of https://github.com/rjali3233/HisabBook.git
>>>>>>> branch 'main' of https://github.com/rjali3233/HisabBook.git
