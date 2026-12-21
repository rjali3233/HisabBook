package com.hisabbook.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hisabbook.app.ui.navigation.MainDestination
import com.hisabbook.app.ui.theme.HisabSizes
import com.hisabbook.app.ui.theme.HisabText
import com.hisabbook.app.ui.theme.HisabTheme

/**
 * Floating pill navigation. It sits inside the system navigation-bar inset with a margin on every side, so it never
 * touches the screen edge or the gesture area. Every slot gets an equal share of the width and labels are single
 * line, so nothing wraps or clips on narrow phones. The centre "New Bill" action is a raised orange disc.
 */
@Composable
fun CustomBottomNavigation(
    selectedRoute: String?,
    onSelect: (MainDestination) -> Unit,
    modifier: Modifier = Modifier
) {
    val c = HisabTheme.colors
    val shape = RoundedCornerShape(30.dp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 10.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .shadow(
                    elevation = 14.dp,
                    shape = shape,
                    ambientColor = Color.Black.copy(alpha = if (c.isDark) 0.55f else 0.12f),
                    spotColor = Color.Black.copy(alpha = if (c.isDark) 0.65f else 0.20f)
                )
                .clip(shape)
                .background(Brush.verticalGradient(listOf(lerp(c.surface, c.elevated, 0.55f), c.surface)))
                .border(1.dp, c.border, shape)
                .padding(horizontal = 6.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            MainDestination.entries.forEach { dest ->
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    if (dest == MainDestination.NewBill) {
                        Box(
                            modifier = Modifier
                                .size(54.dp)
                                .shadow(
                                    8.dp, CircleShape,
                                    ambientColor = c.accent.copy(alpha = 0.30f),
                                    spotColor = c.accent.copy(alpha = 0.45f)
                                )
                                .clip(CircleShape)
                                .background(Brush.linearGradient(listOf(c.accent, c.highlight)))
                                .clickable(role = Role.Button) { onSelect(dest) },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(dest.icon, contentDescription = stringResource(dest.labelRes), tint = c.onAccent)
                        }
                    } else {
                        NavItem(dest, selected = dest.route == selectedRoute, onClick = { onSelect(dest) })
                    }
                }
            }
        }
    }
}

@Composable
private fun NavItem(dest: MainDestination, selected: Boolean, onClick: () -> Unit) {
    val c = HisabTheme.colors
    val tint = if (selected) c.accent else c.textSecondary
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = HisabSizes.minTouchTarget + 4.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(if (selected) c.accent.copy(alpha = 0.14f) else Color.Transparent)
            .clickable(role = Role.Tab, onClick = onClick)
            .semantics { this.selected = selected }
            .padding(horizontal = 2.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center
    ) {
        Icon(
            if (selected) dest.iconFilled else dest.icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(24.dp)
        )
        Text(
            stringResource(dest.labelRes),
            style = HisabText.metadata.copy(
                fontSize = 11.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
            ),
            color = tint,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 2.dp)
        )
    }
}
