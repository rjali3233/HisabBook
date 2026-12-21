package com.hisabbook.app.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.hisabbook.app.R
import com.hisabbook.app.data.files.ProductImages
import com.hisabbook.app.ui.i18n.isolateLtr
import com.hisabbook.app.ui.theme.HisabText
import com.hisabbook.app.ui.theme.HisabTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.hisabbook.app.ui.icons.HisabIcons

/** Product photo thumbnail, or the product's first letter when there is no photo. */
@Composable
fun ProductImage(
    imageName: String?,
    fallbackText: String,
    size: Dp,
    modifier: Modifier = Modifier
) {
    val c = HisabTheme.colors
    val context = LocalContext.current
    val px = with(LocalDensity.current) { size.roundToPx() }
    val shape = RoundedCornerShape(14.dp)
    val bitmap by produceState<ImageBitmap?>(null, imageName, px) {
        value = if (imageName == null) null else withContext(Dispatchers.IO) {
            ProductImages.decode(ProductImages.file(context.filesDir, imageName), px)?.asImageBitmap()
        }
    }
    Box(
        modifier.size(size).clip(shape).background(c.elevated),
        contentAlignment = Alignment.Center
    ) {
        val img = bitmap
        if (img != null) {
            Image(
                bitmap = img,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(size)
            )
        } else {
            Text(
                fallbackText.trim().firstOrNull()?.uppercase() ?: "?",
                style = HisabText.sectionHeading,
                color = c.accent
            )
        }
    }
}

/**
 * Product row. The SELLING price is the dominant figure (orange); the purchase COST is a separate, smaller, labelled
 * line, so the two can never be mistaken for each other. [costText] is null when no purchase price is stored.
 */
@Composable
fun ProductListItem(
    name: String,
    subtitle: String?,
    sellingText: String,
    costText: String?,
    trackStock: Boolean,
    imageName: String?,
    archived: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    actions: (@Composable RowScope.() -> Unit)? = null
) {
    val c = HisabTheme.colors
    PremiumCard(modifier = modifier, onClick = onClick) {
        Row(
            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ProductImage(imageName = imageName, fallbackText = name, size = 52.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    name,
                    style = HisabText.body.copy(fontWeight = FontWeight.SemiBold),
                    color = c.textPrimary, maxLines = 2, overflow = TextOverflow.Ellipsis
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(subtitle, style = HisabText.supporting, color = c.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (trackStock) StatusChip(stringResource(R.string.stock_tracked_chip), c.success, icon = HisabIcons.Stock)
                    else StatusChip(stringResource(R.string.stock_untracked_chip), c.textSecondary)
                    if (archived) StatusChip(stringResource(R.string.archived_badge), c.warning, icon = HisabIcons.Archive)
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text(stringResource(R.string.product_label_sell), style = HisabText.metadata, color = c.textSecondary)
                Text(
                    sellingText.isolateLtr(),
                    style = HisabText.money.copy(fontSize = 16.sp, fontWeight = FontWeight.Bold),
                    color = c.highlight, maxLines = 1
                )
                Text(
                    stringResource(R.string.product_label_cost) + ": " +
                        (costText?.isolateLtr() ?: stringResource(R.string.purchase_not_set)),
                    style = HisabText.metadata, color = c.textSecondary, maxLines = 1
                )
            }
        }
        if (actions != null) {
            Spacer(Modifier.height(4.dp))
            Box(Modifier.fillMaxWidth().height(1.dp).background(c.border))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp), content = actions)
        }
    }
}
