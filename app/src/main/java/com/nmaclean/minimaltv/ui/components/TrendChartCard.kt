package com.nmaclean.minimaltv.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Text
import com.nmaclean.minimaltv.HistorySeries
import com.nmaclean.minimaltv.ui.theme.MidnightCyanTokens
import com.nmaclean.minimaltv.ui.theme.TvTheme
import com.nmaclean.minimaltv.ui.theme.focusCyanBorder
import java.util.Locale

/**
 * 10-foot Compose Canvas line-graph card for Smart Home time-series trends.
 */
@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun TrendChartCard(
    series: HistorySeries,
    hours: Int,
    modifier: Modifier = Modifier,
    lineColor: Color = TvTheme.colors.accent
) {
    val colors = TvTheme.colors
    var focused by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .focusCyanBorder(isFocused = focused)
            .clip(RoundedCornerShape(MidnightCyanTokens.CardCornerRadius))
            .background(if (focused) colors.surfaceElevated else colors.surface)
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = series.label,
                color = colors.textPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = formatMetric(series.latestValue, series.unit),
                color = lineColor,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )
        }

        Spacer(modifier = Modifier.height(6.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            StatPill("Min", formatMetric(series.minValue, series.unit), colors.textSecondary)
            StatPill("Avg", formatMetric(series.avgValue, series.unit), colors.textSecondary)
            StatPill("Max", formatMetric(series.maxValue, series.unit), colors.textSecondary)
        }

        Spacer(modifier = Modifier.height(12.dp))

        val points = series.points
        if (points.size < 2) {
            Text(
                text = "Not enough data points yet",
                color = colors.textMuted,
                fontSize = 12.sp,
                modifier = Modifier.padding(vertical = 28.dp)
            )
        } else {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(92.dp)
            ) {
                val w = size.width
                val h = size.height
                val minV = series.minValue
                val maxV = series.maxValue
                val range = (maxV - minV).let { if (it < 0.0001) 1.0 else it }

                // Subtle horizontal gridlines (top, mid, bottom)
                val gridColor = colors.divider.copy(alpha = 0.6f)
                listOf(0f, 0.5f, 1f).forEach { frac ->
                    val y = h * frac
                    drawLine(
                        color = gridColor,
                        start = Offset(0f, y),
                        end = Offset(w, y),
                        strokeWidth = 1.dp.toPx()
                    )
                }

                val linePath = Path()
                val fillPath = Path()
                val stepX = w / (points.size - 1).coerceAtLeast(1)

                points.forEachIndexed { idx, pt ->
                    val x = idx * stepX
                    val normY = ((pt.v - minV) / range).toFloat().coerceIn(0f, 1f)
                    val y = h - (normY * (h - 6.dp.toPx()) + 3.dp.toPx())
                    if (idx == 0) {
                        linePath.moveTo(x, y)
                        fillPath.moveTo(x, h)
                        fillPath.lineTo(x, y)
                    } else {
                        linePath.lineTo(x, y)
                        fillPath.lineTo(x, y)
                    }
                }
                fillPath.lineTo(w, h)
                fillPath.close()

                drawPath(
                    path = fillPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(lineColor.copy(alpha = 0.28f), Color.Transparent)
                    )
                )
                drawPath(
                    path = linePath,
                    color = lineColor,
                    style = Stroke(
                        width = 2.5.dp.toPx(),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round
                    )
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = if (hours >= 24 && hours % 24 == 0) "-${hours / 24}d" else "-${hours}h",
                    color = colors.textMuted,
                    fontSize = 11.sp
                )
                Text(
                    text = "${points.size} samples",
                    color = colors.textMuted,
                    fontSize = 11.sp
                )
                Text(
                    text = "Now",
                    color = colors.textMuted,
                    fontSize = 11.sp
                )
            }
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun StatPill(label: String, value: String, color: Color) {
    Text(
        text = "$label: $value",
        color = color,
        fontSize = 12.sp
    )
}

private fun formatMetric(value: Double, unit: String): String {
    val num = if (unit == "%" || unit == "W") {
        value.toInt().toString()
    } else {
        val s = String.format(Locale.US, "%.1f", value)
        if (s.endsWith(".0")) s.substringBefore(".0") else s
    }
    return when (unit) {
        "%", "°C" -> "$num$unit"
        "" -> num
        else -> "$num $unit"
    }
}
