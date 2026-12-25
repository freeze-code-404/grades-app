package com.valutami.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.valutami.app.domain.calculator.TrendPoint
import java.util.Locale

@Composable
fun TrendLineChart(
    points: List<TrendPoint>,
    minY: Double,
    maxY: Double,
    targetLine: Double? = null,
    lineColor: Color = MaterialTheme.colorScheme.primary,
    modifier: Modifier = Modifier
) {
    if (points.isEmpty()) {
        Text(
            "Aggiungi almeno un voto o esame per visualizzare il grafico dell'andamento.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = modifier.padding(vertical = 12.dp)
        )
        return
    }
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val targetColor = MaterialTheme.colorScheme.secondary
    val surfaceColor = MaterialTheme.colorScheme.surface

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Max ${String.format(Locale.ITALY, "%.1f", maxY)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            targetLine?.let {
                Text("Obiettivo ${String.format(Locale.ITALY, "%.1f", it)}", style = MaterialTheme.typography.labelSmall, color = targetColor, fontWeight = FontWeight.Medium)
            }
        }
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(170.dp)
                .padding(vertical = 8.dp)
        ) {
            val range = (maxY - minY).coerceAtLeast(0.5)
            val padX = 16f
            val padY = 12f
            val w = size.width - padX * 2
            val h = size.height - padY * 2

            fun yFor(v: Double): Float {
                val frac = ((v - minY) / range).coerceIn(0.0, 1.0)
                return (size.height - padY - frac * h).toFloat()
            }

            // Horizontal guide lines
            for (i in 0..3) {
                val y = padY + (h / 3f) * i
                drawLine(gridColor, Offset(padX, y), Offset(size.width - padX, y), strokeWidth = 1.5f)
            }

            targetLine?.let { t ->
                val ty = yFor(t)
                drawLine(
                    color = targetColor,
                    start = Offset(padX, ty),
                    end = Offset(size.width - padX, ty),
                    strokeWidth = 3f
                )
            }

            val stepX = if (points.size > 1) w / (points.size - 1) else 0f
            val path = Path()
            val coords = points.mapIndexed { idx, p ->
                val x = if (points.size > 1) padX + idx * stepX else size.width / 2f
                Offset(x, yFor(p.value))
            }
            coords.forEachIndexed { idx, pt ->
                if (idx == 0) path.moveTo(pt.x, pt.y) else path.lineTo(pt.x, pt.y)
            }

            if (coords.size > 1) {
                drawPath(
                    path = path,
                    color = lineColor,
                    style = Stroke(width = 6f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }
            coords.forEach { pt ->
                drawCircle(color = surfaceColor, radius = 9f, center = pt)
                drawCircle(color = lineColor, radius = 6f, center = pt)
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Min ${String.format(Locale.ITALY, "%.1f", minY)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("Ultimo: ${String.format(Locale.ITALY, "%.2f", points.last().value)}", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = lineColor)
        }
    }
}

@Composable
fun DistributionBarChart(
    distribution: Map<Int, Int>,
    barColor: Color = MaterialTheme.colorScheme.primary,
    modifier: Modifier = Modifier
) {
    val entries = distribution.entries.sortedBy { it.key }
    val maxCount = (entries.maxOfOrNull { it.value } ?: 1).coerceAtLeast(1)
    val trackColor = MaterialTheme.colorScheme.surfaceVariant

    Column(modifier = modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp)
                .padding(vertical = 8.dp)
        ) {
            if (entries.isEmpty()) return@Canvas
            val totalSlots = entries.size
            val gap = 10f
            val barW = ((size.width - gap * (totalSlots - 1)) / totalSlots).coerceAtLeast(6f)
            entries.forEachIndexed { idx, (_, count) ->
                val x = idx * (barW + gap)
                drawRoundRect(
                    color = trackColor,
                    topLeft = Offset(x, 0f),
                    size = Size(barW, size.height),
                    cornerRadius = CornerRadius(8f, 8f)
                )
                if (count > 0) {
                    val barH = (count.toFloat() / maxCount.toFloat()) * size.height
                    drawRoundRect(
                        color = barColor,
                        topLeft = Offset(x, size.height - barH),
                        size = Size(barW, barH),
                        cornerRadius = CornerRadius(8f, 8f)
                    )
                }
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            entries.forEach { (bucket, count) ->
                Column(horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally) {
                    Text(
                        text = if (count > 0) count.toString() else "",
                        style = MaterialTheme.typography.labelSmall,
                        color = barColor,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = bucket.toString(),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
fun HorizontalBarComparisonChart(
    items: List<Triple<String, Double, Color>>,
    maxVal: Double,
    modifier: Modifier = Modifier
) {
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        items.forEach { (label, value, color) ->
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(label, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                    Text(String.format(Locale.ITALY, "%.2f", value), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                }
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                ) {
                    drawRoundRect(trackColor, Offset.Zero, size, CornerRadius(12f, 12f))
                    val frac = (value / maxVal).coerceIn(0.0, 1.0).toFloat()
                    drawRoundRect(color, Offset.Zero, Size(size.width * frac, size.height), CornerRadius(12f, 12f))
                }
            }
        }
    }
}
