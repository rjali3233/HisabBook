package com.hisabbook.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.hisabbook.app.ui.theme.HisabRadius
import com.hisabbook.app.ui.theme.HisabSizes
import com.hisabbook.app.ui.theme.HisabText
import com.hisabbook.app.ui.theme.HisabTheme

/** The brand call-to-action: burnt-orange to warm-orange gradient with a soft orange glow. */
@Composable
fun PrimaryActionButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    /** Optional leading icon. Decorative (the text already names the action), so it has no description. */
    icon: ImageVector? = null
) {
    val c = HisabTheme.colors
    val shape = RoundedCornerShape(HisabRadius.input)
    val brush = if (enabled) Brush.horizontalGradient(listOf(c.accent, c.highlight)) else SolidColor(c.elevated)
    Box(
        modifier = modifier
            .heightIn(min = HisabSizes.minTouchTarget + 4.dp)
            .then(
                if (enabled) Modifier.shadow(
                    elevation = 6.dp,
                    shape = shape,
                    ambientColor = c.accent.copy(alpha = 0.25f),
                    spotColor = c.accent.copy(alpha = 0.35f)
                ) else Modifier
            )
            .clip(shape)
            .background(brush)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        val color = if (enabled) c.onAccent else c.textSecondary
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (icon != null) Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(20.dp))
            Text(
                text,
                style = HisabText.body.copy(fontWeight = FontWeight.SemiBold),
                color = color,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
fun SecondaryActionButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null
) {
    val c = HisabTheme.colors
    val shape = RoundedCornerShape(HisabRadius.input)
    Box(
        modifier = modifier
            .heightIn(min = HisabSizes.minTouchTarget + 4.dp)
            .clip(shape)
            .background(c.surface)
            .border(1.dp, if (enabled) c.border else c.border.copy(alpha = 0.5f), shape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        val color = if (enabled) c.textPrimary else c.textSecondary
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (icon != null) Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(20.dp))
            Text(
                text,
                style = HisabText.body.copy(fontWeight = FontWeight.Medium),
                color = color,
                textAlign = TextAlign.Center
            )
        }
    }
}
<<<<<<< HEAD

/** Destructive action (delete, reverse, void): red-tinted outline so it is never mistaken for the brand call-to-action. */
@Composable
fun DestructiveActionButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null
) {
    val c = HisabTheme.colors
    val shape = RoundedCornerShape(HisabRadius.input)
    val tint = if (enabled) c.danger else c.textSecondary
    Box(
        modifier = modifier
            .heightIn(min = HisabSizes.minTouchTarget + 4.dp)
            .clip(shape)
            .background(tint.copy(alpha = 0.14f))
            .border(1.dp, tint.copy(alpha = 0.55f), shape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (icon != null) Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
            Text(
                text,
                style = HisabText.body.copy(fontWeight = FontWeight.SemiBold),
                color = tint,
                textAlign = TextAlign.Center
            )
        }
    }
}
=======
<<<<<<< HEAD

/** Destructive action (delete, reverse, void): red-tinted outline so it is never mistaken for the brand call-to-action. */
@Composable
fun DestructiveActionButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null
) {
    val c = HisabTheme.colors
    val shape = RoundedCornerShape(HisabRadius.input)
    val tint = if (enabled) c.danger else c.textSecondary
    Box(
        modifier = modifier
            .heightIn(min = HisabSizes.minTouchTarget + 4.dp)
            .clip(shape)
            .background(tint.copy(alpha = 0.14f))
            .border(1.dp, tint.copy(alpha = 0.55f), shape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (icon != null) Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
            Text(
                text,
                style = HisabText.body.copy(fontWeight = FontWeight.SemiBold),
                color = tint,
                textAlign = TextAlign.Center
            )
        }
    }
}
=======
>>>>>>> branch 'main' of https://github.com/rjali3233/HisabBook.git
>>>>>>> branch 'main' of https://github.com/rjali3233/HisabBook.git
