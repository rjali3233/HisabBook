package com.hisabbook.app.ui.inventory

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.hisabbook.app.R
import com.hisabbook.app.domain.Quantity
import com.hisabbook.app.domain.StockMovementType
import com.hisabbook.app.domain.StockStatus
import com.hisabbook.app.ui.i18n.isolateLtr
import com.hisabbook.app.ui.theme.HisabText
import com.hisabbook.app.ui.theme.HisabTheme
import com.hisabbook.app.ui.components.StatusChip
import com.hisabbook.app.ui.icons.HisabIcons

/** "12.5 kg", wrapped so digits keep their direction inside Urdu text. */
internal fun qtyText(milli: Long, symbol: String): String = (Quantity.formatMilli(milli) + " " + symbol).isolateLtr()

@Composable
internal fun statusColor(status: StockStatus): Color {
    val c = HisabTheme.colors
    return when (status) {
        StockStatus.Ok -> c.success
        StockStatus.Low -> c.warning
        StockStatus.Out -> c.danger
    }
}

@StringRes
internal fun statusLabelRes(status: StockStatus): Int = when (status) {
    StockStatus.Ok -> R.string.stock_status_ok
    StockStatus.Low -> R.string.stock_status_low
    StockStatus.Out -> R.string.stock_status_out
}

@StringRes
internal fun movementLabelRes(type: StockMovementType?): Int = when (type) {
    StockMovementType.STOCK_IN -> R.string.stock_type_in
    StockMovementType.STOCK_OUT -> R.string.stock_type_out
    StockMovementType.ADJUSTMENT -> R.string.stock_type_adjustment
    StockMovementType.SALE -> R.string.stock_type_sale
    StockMovementType.SALE_REVERSAL -> R.string.stock_type_sale_reversal
    StockMovementType.MOVEMENT_REVERSAL -> R.string.stock_type_movement_reversal
    null -> R.string.stock_type_unknown
}

/** Status pill (In stock / Low / Out of stock): the shared [StatusChip] with an icon, so state is never colour-only. */
@Composable
internal fun StatusBadge(status: StockStatus, modifier: Modifier = Modifier) {
    StatusChip(
        text = stringResource(statusLabelRes(status)),
        color = statusColor(status),
        modifier = modifier,
        icon = when (status) {
            StockStatus.Ok -> HisabIcons.Success
            StockStatus.Low -> HisabIcons.Warning
            StockStatus.Out -> HisabIcons.Error
        }
    )
}
