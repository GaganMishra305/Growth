package com.gagan.growth.ui.common

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.gagan.growth.ui.theme.AccentPrimary
import com.gagan.growth.ui.theme.DarkSurfaceVariant
import com.gagan.growth.ui.theme.DarkTextSecondary

/**
 * Cumulative running total line chart with subtle gradient fill (matching v1.0.0 "Growth curve").
 */
@Composable
fun GrowthCurveChart(
    points: List<Float>,
    accentColor: Color = AccentPrimary,
    startLabel: String = "",
    endLabel: String = "",
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(120.dp)
        ) {
            if (points.size < 2) return@Canvas
            val maxVal = points.maxOrNull()?.coerceAtLeast(1f) ?: 1f
            val padY = 8.dp.toPx()
            val usableH = size.height - padY * 2f
            val stepX = size.width / (points.size - 1).toFloat()

            // Subtle baseline grid lines
            for (i in 0..2) {
                val y = padY + usableH * (i / 2f)
                drawLine(
                    color = DarkSurfaceVariant,
                    start = Offset(0f, y),
                    end = Offset(size.width, y),
                    strokeWidth = 1.dp.toPx()
                )
            }

            val linePath = Path()
            val fillPath = Path()
            points.forEachIndexed { idx, value ->
                val x = idx * stepX
                val y = padY + usableH * (1f - (value / maxVal).coerceIn(0f, 1f))
                if (idx == 0) {
                    linePath.moveTo(x, y)
                    fillPath.moveTo(x, size.height - padY)
                    fillPath.lineTo(x, y)
                } else {
                    linePath.lineTo(x, y)
                    fillPath.lineTo(x, y)
                }
            }
            fillPath.lineTo(size.width, size.height - padY)
            fillPath.close()

            drawPath(
                path = fillPath,
                brush = Brush.verticalGradient(
                    colors = listOf(accentColor.copy(alpha = 0.28f), accentColor.copy(alpha = 0.0f)),
                    startY = padY,
                    endY = size.height - padY
                )
            )
            drawPath(
                path = linePath,
                color = accentColor,
                style = Stroke(
                    width = 2.2.dp.toPx(),
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round
                )
            )
        }
        if (startLabel.isNotEmpty() || endLabel.isNotEmpty()) {
            Spacer(Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(startLabel, style = MaterialTheme.typography.bodySmall, color = DarkTextSecondary)
                Text(endLabel, style = MaterialTheme.typography.bodySmall, color = DarkTextSecondary)
            }
        }
    }
}

/**
 * Bucketed bar chart for "Activity over time" and "Weekly rhythm" (Mon-Sun).
 */
@Composable
fun ActivityBarChart(
    labels: List<String>,
    values: List<Float>,
    accentColor: Color = AccentPrimary,
    highlightIndex: Int? = null,
    showAllLabels: Boolean = true,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(104.dp)
        ) {
            if (values.isEmpty()) return@Canvas
            val maxVal = values.maxOrNull()?.coerceAtLeast(1f) ?: 1f
            val n = values.size
            val slotW = size.width / n.toFloat()
            val gap = (slotW * 0.26f).coerceIn(2.dp.toPx(), 10.dp.toPx())
            val barW = (slotW - gap).coerceAtLeast(2.dp.toPx())
            val radius = CornerRadius((barW / 2f).coerceAtMost(4.dp.toPx()))
            val minBarH = 3.dp.toPx()

            values.forEachIndexed { i, v ->
                val ratio = (v / maxVal).coerceIn(0f, 1f)
                val barH = if (v > 0f) (size.height * ratio).coerceAtLeast(minBarH) else minBarH
                val x = i * slotW + (slotW - barW) / 2f
                val y = size.height - barH
                val color = when {
                    v <= 0f -> DarkSurfaceVariant
                    highlightIndex == i -> accentColor
                    highlightIndex != null -> accentColor.copy(alpha = 0.52f)
                    else -> accentColor.copy(alpha = 0.85f)
                }
                drawRoundRect(
                    color = color,
                    topLeft = Offset(x, y),
                    size = Size(barW, barH),
                    cornerRadius = radius
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        if (showAllLabels) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                labels.forEach { label ->
                    Text(
                        text = label,
                        style = MaterialTheme.typography.bodySmall,
                        color = DarkTextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Clip,
                        modifier = Modifier.padding(horizontal = 1.dp)
                    )
                }
            }
        } else if (labels.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(labels.first(), style = MaterialTheme.typography.bodySmall, color = DarkTextSecondary)
                if (labels.size > 2) {
                    Text(labels[labels.size / 2], style = MaterialTheme.typography.bodySmall, color = DarkTextSecondary)
                }
                Text(labels.last(), style = MaterialTheme.typography.bodySmall, color = DarkTextSecondary)
            }
        }
    }
}
