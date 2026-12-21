package com.hisabbook.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.hisabbook.app.ui.theme.HisabRadius
import com.hisabbook.app.ui.theme.HisabSizes
import com.hisabbook.app.ui.theme.HisabText
import com.hisabbook.app.ui.theme.HisabTheme

/**
 * The one dialog of the app: a rounded elevated card with an optional tinted icon badge, a bold title, a body that
 * scrolls when the screen is small or the font is large, and 48dp+ pill buttons (Cancel on one side, the action on
 * the other). With a [neutralText] the three buttons are stacked, action first, so none of them is squeezed.
 *
 * Set [destructive] for delete / reverse / void: the action becomes a red-tinted outline button.
 * [dismissText] null means a single-action dialog (for example "Close").
 */
@Composable
fun HisabDialog(
    title: String,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    confirmText: String? = null,
    onConfirm: () -> Unit = {},
    dismissText: String? = null,
    onDismiss: (() -> Unit)? = null,
    neutralText: String? = null,
    onNeutral: (() -> Unit)? = null,
    icon: ImageVector? = null,
    iconTint: Color = Color.Unspecified,
    confirmEnabled: Boolean = true,
    dismissEnabled: Boolean = true,
    destructive: Boolean = false,
    cancellable: Boolean = true,
    content: @Composable ColumnScope.() -> Unit = {}
) {
    val c = HisabTheme.colors
    val shape = RoundedCornerShape(HisabRadius.card)
    val maxHeight = (LocalConfiguration.current.screenHeightDp * 0.88f).dp
    val badgeTint = if (iconTint == Color.Unspecified) (if (destructive) c.danger else c.accent) else iconTint

    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(
            dismissOnBackPress = cancellable,
            dismissOnClickOutside = cancellable,
            usePlatformDefaultWidth = false
        )
    ) {
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Column(
                modifier
                    .padding(horizontal = 24.dp)
                    .widthIn(max = 440.dp)
                    .fillMaxWidth()
                    .heightIn(max = maxHeight)
                    .clip(shape)
                    .background(c.elevated)
                    .border(1.dp, c.border, shape)
                    .padding(20.dp)
            ) {
                if (icon != null) {
                    Box(
                        Modifier.size(44.dp).clip(CircleShape).background(badgeTint.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) { Icon(icon, contentDescription = null, tint = badgeTint, modifier = Modifier.size(22.dp)) }
                    Spacer(Modifier.height(12.dp))
                }
                Text(
                    title,
                    style = HisabText.sectionHeading.copy(fontWeight = FontWeight.Bold),
                    color = c.textPrimary
                )
                Column(
                    Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(top = 12.dp),
                    content = content
                )
                Spacer(Modifier.height(20.dp))

                val dismissAction = onDismiss ?: onDismissRequest
                @Composable
                fun confirmButton(m: Modifier) {
                    if (confirmText == null) return
                    if (destructive) DestructiveActionButton(confirmText, onConfirm, m, enabled = confirmEnabled)
                    else PrimaryActionButton(confirmText, onConfirm, m, enabled = confirmEnabled)
                }
                if (neutralText != null && onNeutral != null) {
                    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        confirmButton(Modifier.fillMaxWidth())
                        SecondaryActionButton(neutralText, onNeutral, Modifier.fillMaxWidth())
                        if (dismissText != null) {
                            SecondaryActionButton(dismissText, dismissAction, Modifier.fillMaxWidth(), enabled = dismissEnabled)
                        }
                    }
                } else if (dismissText != null && confirmText != null) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        SecondaryActionButton(dismissText, dismissAction, Modifier.weight(1f), enabled = dismissEnabled)
                        confirmButton(Modifier.weight(1f))
                    }
                } else if (dismissText != null) {
                    SecondaryActionButton(dismissText, dismissAction, Modifier.fillMaxWidth(), enabled = dismissEnabled)
                } else {
                    confirmButton(Modifier.fillMaxWidth())
                }
            }
        }
    }
}

/** Body text of a dialog: secondary colour, normal reading size. */
@Composable
fun DialogBody(text: String, modifier: Modifier = Modifier) {
    Text(text, style = HisabText.body, color = HisabTheme.colors.textSecondary, modifier = modifier)
}

/**
 * Text button for the confirm / dismiss slots of the Material date picker dialogs (which own their layout).
 * Bold, 48dp tall, brand colour unless [color] says otherwise.
 */
@Composable
fun DialogTextButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    color: Color = Color.Unspecified
) {
    val c = HisabTheme.colors
    val tint = when {
        !enabled -> c.textSecondary.copy(alpha = 0.5f)
        color == Color.Unspecified -> c.accent
        else -> color
    }
    Box(
        modifier
            .heightIn(min = HisabSizes.minTouchTarget)
            .clip(RoundedCornerShape(50))
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text, style = HisabText.supporting.copy(fontWeight = FontWeight.SemiBold), color = tint, maxLines = 1)
    }
}
