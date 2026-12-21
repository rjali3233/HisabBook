package com.hisabbook.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import com.hisabbook.app.domain.CustomerInput
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hisabbook.app.ui.i18n.isolateLtr
import com.hisabbook.app.ui.theme.HisabRadius
import com.hisabbook.app.ui.theme.HisabText
import com.hisabbook.app.ui.theme.HisabTheme

@Composable
fun PremiumCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    shape: Shape = RoundedCornerShape(HisabRadius.card),
    content: @Composable ColumnScope.() -> Unit
) {
    val c = HisabTheme.colors
    // A faint lighter top edge gives depth without a heavy gradient; shadows are only used on the light theme,
    // where they are needed to separate white cards from the cream background.
    val brush = Brush.verticalGradient(listOf(lerp(c.surface, c.elevated, 0.30f), c.surface))
    var m = modifier.fillMaxWidth()
    if (!c.isDark) {
        m = m.shadow(2.dp, shape, ambientColor = Color(0x1A5A3A1E), spotColor = Color(0x265A3A1E))
    }
    m = m.clip(shape).background(brush).border(1.dp, c.border, shape)
    if (onClick != null) m = m.clickable(role = Role.Button, onClick = onClick)
    Column(m.padding(16.dp), content = content)
}

/** Large balance panel (28dp radius) used on the customer profile and later on the dashboard. */
@Composable
fun BalanceCard(
    label: String,
    amount: String,
    status: String,
    statusColor: Color,
    modifier: Modifier = Modifier
) {
    val c = HisabTheme.colors
    PremiumCard(modifier = modifier, shape = RoundedCornerShape(HisabRadius.balanceCard)) {
        Text(label, style = HisabText.supporting, color = c.textSecondary)
        Text(
            amount.isolateLtr(),
            style = HisabText.dashboardBalance,
            color = c.textPrimary,
            modifier = Modifier.padding(top = 4.dp)
        )
        Text(status, style = HisabText.supporting, color = statusColor, modifier = Modifier.padding(top = 4.dp))
    }
}

@Composable
fun FinancialSummaryCard(label: String, value: String, modifier: Modifier = Modifier) {
    val c = HisabTheme.colors
    PremiumCard(modifier = modifier) {
        Text(label, style = HisabText.supporting, color = c.textSecondary)
        Text(
            value,
            style = HisabText.money,
            color = c.textPrimary,
            modifier = Modifier.padding(top = 4.dp)
        )
    }
}

/** Round initials badge with a soft orange tint. */
@Composable
fun InitialsAvatar(name: String, modifier: Modifier = Modifier, size: Dp = 48.dp) {
    val c = HisabTheme.colors
    Box(
        modifier
            .size(size)
            .clip(CircleShape)
            .background(Brush.linearGradient(listOf(c.accent.copy(alpha = 0.32f), c.accent.copy(alpha = 0.10f))))
            .border(1.dp, c.accent.copy(alpha = 0.35f), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Text(
            CustomerInput.initials(name),
            style = (if (size >= 64.dp) HisabText.screenTitle else HisabText.body).copy(fontWeight = FontWeight.SemiBold),
            color = c.highlight,
            maxLines = 1
        )
    }
}

/**
 * Customer row: avatar, name and phone on the left, the balance as the dominant figure on the right with a short
 * caption (owes you / settled / paid in advance) underneath.
 */
@Composable
fun CustomerListItem(
    name: String,
    phone: String?,
    balanceText: String,
    balanceColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    caption: String? = null,
    captionColor: Color = Color.Unspecified,
    archivedLabel: String? = null,
    /** "Last udhaar: 12 Dec 2026" or "No udhaar yet". */
    lastUdhaar: String? = null,
    /** Visible actions (Edit, Archive ...) shown under a divider at the bottom of the card. */
    actions: (@Composable RowScope.() -> Unit)? = null
) {
    val c = HisabTheme.colors
    PremiumCard(modifier = modifier, onClick = onClick) {
        Row(
            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            InitialsAvatar(name)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    name,
                    style = HisabText.body.copy(fontWeight = FontWeight.SemiBold),
                    color = c.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!phone.isNullOrBlank()) {
                    Text(phone.isolateLtr(), style = HisabText.supporting, color = c.textSecondary, maxLines = 1)
                }
                if (lastUdhaar != null) {
                    Text(lastUdhaar, style = HisabText.metadata, color = c.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (archivedLabel != null) {
                    Text(archivedLabel, style = HisabText.metadata, color = c.textSecondary)
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    balanceText.isolateLtr(),
                    style = HisabText.money.copy(fontSize = 17.sp, fontWeight = FontWeight.Bold),
                    color = balanceColor,
                    maxLines = 1
                )
                if (caption != null) {
                    StatusChip(
                        caption,
                        if (captionColor == Color.Unspecified) c.textSecondary else captionColor,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
            }
        }
        if (actions != null) {
            Spacer(Modifier.height(4.dp))
            Box(Modifier.fillMaxWidth().height(1.dp).background(c.border))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp), content = actions)
        }
    }
}
