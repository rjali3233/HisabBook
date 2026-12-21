package com.hisabbook.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
<<<<<<< HEAD
import com.hisabbook.app.ui.icons.HisabIcons
import com.hisabbook.app.ui.theme.HisabRadius
import com.hisabbook.app.ui.theme.HisabText
import com.hisabbook.app.ui.theme.HisabTheme
import androidx.compose.foundation.shape.RoundedCornerShape

@Composable
fun EmptyState(
    title: String,
    body: String,
    modifier: Modifier = Modifier,
    actionText: String? = null,
    onAction: (() -> Unit)? = null,
    icon: ImageVector? = null
) {
    val c = HisabTheme.colors
    Column(
        modifier = modifier.fillMaxSize().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        if (icon != null) {
            Box(
                Modifier
                    .padding(bottom = 20.dp)
                    .size(84.dp)
                    .clip(CircleShape)
                    .background(Brush.linearGradient(listOf(c.accent.copy(alpha = 0.28f), c.accent.copy(alpha = 0.08f))))
                    .border(1.dp, c.accent.copy(alpha = 0.30f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = c.highlight, modifier = Modifier.size(36.dp))
            }
        }
        Text(title, style = HisabText.sectionHeading, color = c.textPrimary, textAlign = TextAlign.Center)
        Text(
            body,
            style = HisabText.body,
            color = c.textSecondary,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 8.dp)
        )
        if (actionText != null && onAction != null) {
            PrimaryActionButton(
                text = actionText,
                onClick = onAction,
                modifier = Modifier.padding(top = 24.dp)
            )
        }
    }
}

@Composable
fun LoadingState(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(color = HisabTheme.colors.accent)
    }
}

/**
 * Yes / no confirmation. [destructive] (delete) turns the action red and shows a warning badge; everything else
 * (archive, restore) keeps the brand colour.
 */
@Composable
fun ConfirmationDialog(
    title: String,
    body: String,
    confirmText: String,
    dismissText: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    destructive: Boolean = false
) {
    HisabDialog(
        title = title,
        onDismissRequest = onDismiss,
        confirmText = confirmText,
        onConfirm = onConfirm,
        dismissText = dismissText,
        onDismiss = onDismiss,
        icon = if (destructive) HisabIcons.Warning else null,
        destructive = destructive
    ) { DialogBody(body) }
=======
<<<<<<< HEAD
import com.hisabbook.app.ui.icons.HisabIcons
import com.hisabbook.app.ui.theme.HisabRadius
import com.hisabbook.app.ui.theme.HisabText
import com.hisabbook.app.ui.theme.HisabTheme
import androidx.compose.foundation.shape.RoundedCornerShape

@Composable
fun EmptyState(
    title: String,
    body: String,
    modifier: Modifier = Modifier,
    actionText: String? = null,
    onAction: (() -> Unit)? = null,
    icon: ImageVector? = null
) {
    val c = HisabTheme.colors
    Column(
        modifier = modifier.fillMaxSize().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        if (icon != null) {
            Box(
                Modifier
                    .padding(bottom = 20.dp)
                    .size(84.dp)
                    .clip(CircleShape)
                    .background(Brush.linearGradient(listOf(c.accent.copy(alpha = 0.28f), c.accent.copy(alpha = 0.08f))))
                    .border(1.dp, c.accent.copy(alpha = 0.30f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = c.highlight, modifier = Modifier.size(36.dp))
            }
        }
        Text(title, style = HisabText.sectionHeading, color = c.textPrimary, textAlign = TextAlign.Center)
        Text(
            body,
            style = HisabText.body,
            color = c.textSecondary,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 8.dp)
        )
        if (actionText != null && onAction != null) {
            PrimaryActionButton(
                text = actionText,
                onClick = onAction,
                modifier = Modifier.padding(top = 24.dp)
            )
        }
    }
}

@Composable
fun LoadingState(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(color = HisabTheme.colors.accent)
    }
}

/**
 * Yes / no confirmation. [destructive] (delete) turns the action red and shows a warning badge; everything else
 * (archive, restore) keeps the brand colour.
 */
@Composable
fun ConfirmationDialog(
    title: String,
    body: String,
    confirmText: String,
    dismissText: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    destructive: Boolean = false
) {
    HisabDialog(
        title = title,
        onDismissRequest = onDismiss,
        confirmText = confirmText,
        onConfirm = onConfirm,
        dismissText = dismissText,
        onDismiss = onDismiss,
        icon = if (destructive) HisabIcons.Warning else null,
        destructive = destructive
    ) { DialogBody(body) }
=======
import com.hisabbook.app.ui.theme.HisabRadius
import com.hisabbook.app.ui.theme.HisabText
import com.hisabbook.app.ui.theme.HisabTheme
import androidx.compose.foundation.shape.RoundedCornerShape

@Composable
fun EmptyState(
    title: String,
    body: String,
    modifier: Modifier = Modifier,
    actionText: String? = null,
    onAction: (() -> Unit)? = null,
    icon: ImageVector? = null
) {
    val c = HisabTheme.colors
    Column(
        modifier = modifier.fillMaxSize().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        if (icon != null) {
            Box(
                Modifier
                    .padding(bottom = 20.dp)
                    .size(84.dp)
                    .clip(CircleShape)
                    .background(Brush.linearGradient(listOf(c.accent.copy(alpha = 0.28f), c.accent.copy(alpha = 0.08f))))
                    .border(1.dp, c.accent.copy(alpha = 0.30f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = c.highlight, modifier = Modifier.size(36.dp))
            }
        }
        Text(title, style = HisabText.sectionHeading, color = c.textPrimary, textAlign = TextAlign.Center)
        Text(
            body,
            style = HisabText.body,
            color = c.textSecondary,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 8.dp)
        )
        if (actionText != null && onAction != null) {
            PrimaryActionButton(
                text = actionText,
                onClick = onAction,
                modifier = Modifier.padding(top = 24.dp)
            )
        }
    }
}

@Composable
fun LoadingState(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(color = HisabTheme.colors.accent)
    }
}

@Composable
fun ConfirmationDialog(
    title: String,
    body: String,
    confirmText: String,
    dismissText: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val c = HisabTheme.colors
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.elevated,
        shape = RoundedCornerShape(HisabRadius.card),
        title = { Text(title, style = HisabText.sectionHeading, color = c.textPrimary) },
        text = { Text(body, style = HisabText.body, color = c.textSecondary) },
        confirmButton = { TextButton(onClick = onConfirm) { Text(confirmText, color = c.accent) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(dismissText, color = c.textSecondary) } }
    )
>>>>>>> branch 'main' of https://github.com/rjali3233/HisabBook.git
>>>>>>> branch 'main' of https://github.com/rjali3233/HisabBook.git
}
