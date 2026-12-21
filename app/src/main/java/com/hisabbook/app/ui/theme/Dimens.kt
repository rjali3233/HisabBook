package com.hisabbook.app.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** 4dp-based spacing scale. */
@Immutable
data class HisabSpacing(
    val xxs: Dp = 4.dp,
    val xs: Dp = 8.dp,
    val sm: Dp = 12.dp,
    val md: Dp = 16.dp,
    val lg: Dp = 20.dp,
    val xl: Dp = 24.dp,
    val xxl: Dp = 32.dp,
    val xxxl: Dp = 40.dp
)

object HisabRadius {
    val input = 16.dp
    val card = 22.dp
    val balanceCard = 28.dp
    val bottomSheetTop = 28.dp
}

object HisabSizes {
    val minTouchTarget = 48.dp
}

object HisabMotion {
    const val Short = 150
    const val Medium = 200
    const val Long = 250
}
