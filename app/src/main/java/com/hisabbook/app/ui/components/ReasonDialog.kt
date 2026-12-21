package com.hisabbook.app.ui.components

import androidx.compose.foundation.layout.Column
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.hisabbook.app.R
<<<<<<< HEAD
import com.hisabbook.app.ui.icons.HisabIcons
import com.hisabbook.app.ui.theme.HisabRadius
import com.hisabbook.app.ui.theme.HisabText
import com.hisabbook.app.ui.theme.HisabTheme

/** Confirmation that also asks WHY. Used for reversals, which must always carry a reason. */
@Composable
fun ReasonDialog(
    title: String,
    body: String,
    confirmText: String,
    errorText: String?,
    busy: Boolean,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var reason by rememberSaveable { mutableStateOf("") }
    HisabDialog(
        title = title,
        onDismissRequest = { if (!busy) onDismiss() },
        confirmText = confirmText,
        onConfirm = { onConfirm(reason) },
        confirmEnabled = !busy,
        dismissText = stringResource(R.string.cancel),
        onDismiss = onDismiss,
        dismissEnabled = !busy,
        icon = HisabIcons.Warning,
        destructive = true
    ) {
        DialogBody(body)
        PremiumTextField(
            value = reason,
            onValueChange = { reason = it.take(200) },
            label = stringResource(R.string.adjust_reason),
            errorText = errorText,
            enabled = !busy,
            modifier = Modifier.padding(top = 16.dp)
        )
    }
=======
<<<<<<< HEAD
import com.hisabbook.app.ui.icons.HisabIcons
import com.hisabbook.app.ui.theme.HisabRadius
import com.hisabbook.app.ui.theme.HisabText
import com.hisabbook.app.ui.theme.HisabTheme

/** Confirmation that also asks WHY. Used for reversals, which must always carry a reason. */
@Composable
fun ReasonDialog(
    title: String,
    body: String,
    confirmText: String,
    errorText: String?,
    busy: Boolean,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var reason by rememberSaveable { mutableStateOf("") }
    HisabDialog(
        title = title,
        onDismissRequest = { if (!busy) onDismiss() },
        confirmText = confirmText,
        onConfirm = { onConfirm(reason) },
        confirmEnabled = !busy,
        dismissText = stringResource(R.string.cancel),
        onDismiss = onDismiss,
        dismissEnabled = !busy,
        icon = HisabIcons.Warning,
        destructive = true
    ) {
        DialogBody(body)
        PremiumTextField(
            value = reason,
            onValueChange = { reason = it.take(200) },
            label = stringResource(R.string.adjust_reason),
            errorText = errorText,
            enabled = !busy,
            modifier = Modifier.padding(top = 16.dp)
        )
    }
=======
import com.hisabbook.app.ui.theme.HisabRadius
import com.hisabbook.app.ui.theme.HisabText
import com.hisabbook.app.ui.theme.HisabTheme

/** Confirmation that also asks WHY. Used for reversals, which must always carry a reason. */
@Composable
fun ReasonDialog(
    title: String,
    body: String,
    confirmText: String,
    errorText: String?,
    busy: Boolean,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val c = HisabTheme.colors
    var reason by rememberSaveable { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        containerColor = c.elevated,
        shape = RoundedCornerShape(HisabRadius.card),
        title = { Text(title, style = HisabText.sectionHeading, color = c.textPrimary) },
        text = {
            Column {
                Text(body, style = HisabText.body, color = c.textSecondary)
                PremiumTextField(
                    value = reason,
                    onValueChange = { reason = it.take(200) },
                    label = stringResource(R.string.adjust_reason),
                    errorText = errorText,
                    enabled = !busy,
                    modifier = Modifier.padding(top = 16.dp)
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(reason) }, enabled = !busy) {
                Text(confirmText, color = c.danger)
            }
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
