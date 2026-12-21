package com.hisabbook.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hisabbook.app.ui.i18n.isolateLtr
import com.hisabbook.app.ui.theme.HisabText
import com.hisabbook.app.ui.theme.HisabTheme
<<<<<<< HEAD
import androidx.compose.ui.graphics.PathEffect

/** One bar. [value] is a non-negative amount in minor units (or any consistent unit). */
data class BarDatum(val label: String, val value: Long)

/**
 * Vertical bar chart drawn on a Canvas in the app palette. Only real values are drawn; a zero value is a short
 * baseline tick, never an invented bar. The first, middle and last labels sit under the chart so they stay
 * readable on small screens; [maxLabel] names the top of the scale. The whole chart has one text description for
 * screen readers.
 */
@Composable
fun TrendBarChart(
    data: List<BarDatum>,
    barColor: Color,
    maxLabel: String,
    description: String,
    modifier: Modifier = Modifier
) {
    val c = HisabTheme.colors
    val max = (data.maxOfOrNull { it.value } ?: 0L).coerceAtLeast(1L)
    Column(modifier.fillMaxWidth().semantics { contentDescription = description }) {
        Text(maxLabel.isolateLtr(), style = HisabText.metadata, color = c.textSecondary, maxLines = 1)
        Canvas(Modifier.fillMaxWidth().height(140.dp).padding(top = 6.dp)) {
            val n = data.size.coerceAtLeast(1)
            val gap = if (n > 40) 1.dp.toPx() else 3.dp.toPx()
            val barWidth = ((size.width - gap * (n - 1)) / n).coerceAtLeast(1f)
            val corner = CornerRadius(minOf(barWidth / 2f, 6.dp.toPx()))
            // Solid baseline; dashed guides at the top of the scale (the value named by [maxLabel]) and halfway.
            val dash = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 6.dp.toPx()))
            drawLine(c.border, Offset(0f, size.height), Offset(size.width, size.height), strokeWidth = 1.dp.toPx())
            drawLine(
                c.border.copy(alpha = 0.7f), Offset(0f, 0f), Offset(size.width, 0f),
                strokeWidth = 1.dp.toPx(), pathEffect = dash
            )
            drawLine(
                c.border.copy(alpha = 0.5f), Offset(0f, size.height / 2f), Offset(size.width, size.height / 2f),
                strokeWidth = 1.dp.toPx(), pathEffect = dash
=======
<<<<<<< HEAD
import androidx.compose.ui.graphics.PathEffect

/** One bar. [value] is a non-negative amount in minor units (or any consistent unit). */
data class BarDatum(val label: String, val value: Long)

/**
 * Vertical bar chart drawn on a Canvas in the app palette. Only real values are drawn; a zero value is a short
 * baseline tick, never an invented bar. The first, middle and last labels sit under the chart so they stay
 * readable on small screens; [maxLabel] names the top of the scale. The whole chart has one text description for
 * screen readers.
 */
@Composable
fun TrendBarChart(
    data: List<BarDatum>,
    barColor: Color,
    maxLabel: String,
    description: String,
    modifier: Modifier = Modifier
) {
    val c = HisabTheme.colors
    val max = (data.maxOfOrNull { it.value } ?: 0L).coerceAtLeast(1L)
    Column(modifier.fillMaxWidth().semantics { contentDescription = description }) {
        Text(maxLabel.isolateLtr(), style = HisabText.metadata, color = c.textSecondary, maxLines = 1)
        Canvas(Modifier.fillMaxWidth().height(140.dp).padding(top = 6.dp)) {
            val n = data.size.coerceAtLeast(1)
            val gap = if (n > 40) 1.dp.toPx() else 3.dp.toPx()
            val barWidth = ((size.width - gap * (n - 1)) / n).coerceAtLeast(1f)
            val corner = CornerRadius(minOf(barWidth / 2f, 6.dp.toPx()))
            // Solid baseline; dashed guides at the top of the scale (the value named by [maxLabel]) and halfway.
            val dash = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 6.dp.toPx()))
            drawLine(c.border, Offset(0f, size.height), Offset(size.width, size.height), strokeWidth = 1.dp.toPx())
            drawLine(
                c.border.copy(alpha = 0.7f), Offset(0f, 0f), Offset(size.width, 0f),
                strokeWidth = 1.dp.toPx(), pathEffect = dash
            )
            drawLine(
                c.border.copy(alpha = 0.5f), Offset(0f, size.height / 2f), Offset(size.width, size.height / 2f),
                strokeWidth = 1.dp.toPx(), pathEffect = dash
=======

/** One bar. [value] is a non-negative amount in minor units (or any consistent unit). */
data class BarDatum(val label: String, val value: Long)

/**
 * Vertical bar chart drawn on a Canvas in the app palette. Only real values are drawn; a zero value is a short
 * baseline tick, never an invented bar. The first, middle and last labels sit under the chart so they stay
 * readable on small screens; [maxLabel] names the top of the scale. The whole chart has one text description for
 * screen readers.
 */
@Composable
fun TrendBarChart(
    data: List<BarDatum>,
    barColor: Color,
    maxLabel: String,
    description: String,
    modifier: Modifier = Modifier
) {
    val c = HisabTheme.colors
    val max = (data.maxOfOrNull { it.value } ?: 0L).coerceAtLeast(1L)
    Column(modifier.fillMaxWidth().semantics { contentDescription = description }) {
        Text(maxLabel.isolateLtr(), style = HisabText.metadata, color = c.textSecondary, maxLines = 1)
        Canvas(Modifier.fillMaxWidth().height(140.dp).padding(top = 6.dp)) {
            val n = data.size.coerceAtLeast(1)
            val gap = if (n > 40) 1.dp.toPx() else 3.dp.toPx()
            val barWidth = ((size.width - gap * (n - 1)) / n).coerceAtLeast(1f)
            val corner = CornerRadius(minOf(barWidth / 2f, 6.dp.toPx()))
            // Baseline and a faint mid guide.
            drawLine(c.border, Offset(0f, size.height), Offset(size.width, size.height), strokeWidth = 1.dp.toPx())
            drawLine(
                c.border.copy(alpha = 0.5f), Offset(0f, size.height / 2f), Offset(size.width, size.height / 2f),
                strokeWidth = 0.5.dp.toPx()
>>>>>>> branch 'main' of https://github.com/rjali3233/HisabBook.git
>>>>>>> branch 'main' of https://github.com/rjali3233/HisabBook.git
            )
            data.forEachIndexed { i, d ->
                val x = i * (barWidth + gap)
                val h = if (d.value <= 0L) 2.dp.toPx() else (size.height * d.value / max).coerceAtLeast(3.dp.toPx())
                val brush = if (d.value <= 0L) Brush.verticalGradient(listOf(c.border, c.border))
                else Brush.verticalGradient(listOf(barColor, barColor.copy(alpha = 0.55f)), startY = size.height - h, endY = size.height)
                drawRoundRect(brush, Offset(x, size.height - h), Size(barWidth, h), corner)
            }
        }
        if (data.isNotEmpty()) {
            Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(data.first().label, style = HisabText.metadata, color = c.textSecondary, maxLines = 1)
                if (data.size > 2) {
                    Text(data[data.size / 2].label, style = HisabText.metadata, color = c.textSecondary, maxLines = 1)
                }
                if (data.size > 1) {
                    Text(data.last().label, style = HisabText.metadata, color = c.textSecondary, maxLines = 1)
                }
            }
        }
    }
}

/** A two-part horizontal bar (for example cash vs credit) with a legend. Both parts must be real amounts. */
@Composable
fun SplitBar(
    firstLabel: String,
    firstValue: Long,
    firstText: String,
    firstColor: Color,
    secondLabel: String,
    secondValue: Long,
    secondText: String,
    secondColor: Color,
    description: String,
    modifier: Modifier = Modifier
) {
    val c = HisabTheme.colors
    val total = firstValue + secondValue
    Column(modifier.fillMaxWidth().semantics { contentDescription = description }) {
        Row(
            Modifier.fillMaxWidth().height(16.dp).clip(RoundedCornerShape(50)).background(c.elevated)
        ) {
            if (total > 0) {
                if (firstValue > 0) Box(Modifier.weight(firstValue.toFloat()).fillMaxHeight().background(firstColor))
                if (secondValue > 0) Box(Modifier.weight(secondValue.toFloat()).fillMaxHeight().background(secondColor))
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            LegendItem(firstLabel, firstText, firstColor, Modifier.weight(1f))
            LegendItem(secondLabel, secondText, secondColor, Modifier.weight(1f))
        }
    }
}

@Composable
private fun LegendItem(label: String, value: String, color: Color, modifier: Modifier) {
    val c = HisabTheme.colors
    Row(modifier, verticalAlignment = Alignment.Top) {
        Box(Modifier.padding(top = 5.dp).size(10.dp).clip(CircleShape).background(color))
        Column(Modifier.padding(start = 8.dp)) {
            Text(label, style = HisabText.metadata, color = c.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(value.isolateLtr(), style = HisabText.money, color = c.textPrimary, maxLines = 1)
        }
    }
}

/** One ranked row: a label, a value text and a bar whose length is [value] relative to the largest. */
data class RankedBar(val label: String, val value: Long, val valueText: String, val caption: String? = null)

@Composable
fun RankedBars(
    items: List<RankedBar>,
    barColor: Color,
    description: String,
    modifier: Modifier = Modifier
) {
    val c = HisabTheme.colors
    val max = (items.maxOfOrNull { it.value } ?: 0L).coerceAtLeast(1L)
    Column(
        modifier.fillMaxWidth().semantics { contentDescription = description },
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        items.forEach { item ->
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        item.label, style = HisabText.body, color = c.textPrimary,
                        maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f)
                    )
                    Text(item.valueText.isolateLtr(), style = HisabText.money, color = c.textPrimary, modifier = Modifier.padding(start = 8.dp))
                }
                Box(
                    Modifier.fillMaxWidth().padding(top = 6.dp).height(8.dp).clip(RoundedCornerShape(50)).background(c.elevated)
                ) {
                    val fraction = (item.value.toFloat() / max.toFloat()).coerceIn(0f, 1f)
                    if (fraction > 0f) {
                        Box(
                            Modifier.fillMaxWidth(fraction).fillMaxHeight().clip(RoundedCornerShape(50))
                                .background(Brush.horizontalGradient(listOf(barColor.copy(alpha = 0.7f), barColor)))
                        )
                    }
                }
                if (item.caption != null) {
                    Text(item.caption, style = HisabText.metadata, color = c.textSecondary, modifier = Modifier.padding(top = 4.dp))
                }
            }
        }
    }
}
