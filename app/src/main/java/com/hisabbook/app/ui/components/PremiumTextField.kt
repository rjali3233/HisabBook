package com.hisabbook.app.ui.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldColors
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDirection
import com.hisabbook.app.ui.theme.HisabRadius
import com.hisabbook.app.ui.theme.HisabSizes
import com.hisabbook.app.ui.theme.HisabText
import com.hisabbook.app.ui.theme.HisabTheme

@Composable
internal fun premiumTextFieldColors(): TextFieldColors {
    val c = HisabTheme.colors
    return OutlinedTextFieldDefaults.colors(
        focusedTextColor = c.textPrimary,
        unfocusedTextColor = c.textPrimary,
        focusedBorderColor = c.accent,
        unfocusedBorderColor = c.border,
        errorBorderColor = c.danger,
        focusedContainerColor = c.surface,
        unfocusedContainerColor = c.surface,
        errorContainerColor = c.surface,
        cursorColor = c.accent,
        errorCursorColor = c.danger,
        focusedLabelColor = c.accent,
        unfocusedLabelColor = c.textSecondary,
        errorLabelColor = c.danger,
        errorSupportingTextColor = c.danger,
        focusedSupportingTextColor = c.textSecondary,
        unfocusedSupportingTextColor = c.textSecondary,
        focusedPrefixColor = c.textSecondary,
        unfocusedPrefixColor = c.textSecondary
    )
}

@Composable
fun PremiumTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    errorText: String? = null,
    hint: String? = null,
    prefix: String? = null,
    keyboardType: KeyboardType = KeyboardType.Text,
    singleLine: Boolean = true,
    minLines: Int = 1,
    enabled: Boolean = true,
    /** Force left-to-right for phone numbers and amounts so they keep their direction in RTL. */
    forceLtr: Boolean = false
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        enabled = enabled,
        isError = errorText != null,
        supportingText = (errorText ?: hint)?.let { { Text(it) } },
        prefix = prefix?.let { { Text(it) } },
        singleLine = singleLine,
        minLines = minLines,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        textStyle = if (forceLtr) HisabText.body.copy(textDirection = TextDirection.Ltr) else HisabText.body,
        shape = RoundedCornerShape(HisabRadius.input),
        modifier = modifier.fillMaxWidth().heightIn(min = HisabSizes.minTouchTarget),
        colors = premiumTextFieldColors()
    )
}
