package com.valutami.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.valutami.app.domain.calculator.TrendPoint
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import com.valutami.app.ui.theme.LocalValutaMiVisuals
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

data class SubjectComparisonBar(
    val id: String,
    val label: String,
    val value: Double,
    val target: Double,
    val count: Int,
    val color: Color,
    val isTargetReached: Boolean
)

@Composable
fun TrendLineChart(
    points: List<TrendPoint>,
    minY: Double,
    maxY: Double,
    modifier: Modifier = Modifier,
    lineColor: Color = MaterialTheme.colorScheme.primary,
    targetLine: Double? = null,
    targetLabel: String = "Obiettivo"
) {
    if (points.isEmpty()) {
        EmptyStateCard(
            title = "Andamento non disponibile",
            subtitle = "Aggiungi almeno un voto o esame per visualizzare la curva della media.",
            modifier = modifier
        )
        return
    }

    val visuals = LocalValutaMiVisuals.current
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
    val targetColor = visuals.successColor.copy(alpha = 0.85f)
    val axisStyle = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
    val axisMeasurer = rememberTextMeasurer()
    val reveal = remember(points) { Animatable(0f) }
    var selectedIdx by remember(points) { mutableIntStateOf(-1) }

    LaunchedEffect(points) {
        reveal.snapTo(0f)
        reveal.animateTo(1f, animationSpec = tween(durationMillis = 700, easing = FastOutSlowInEasing))
    }

    val activeIdx = if (selectedIdx in points.indices) selectedIdx else points.lastIndex
    val activePoint = points[activeIdx]
    val prevDelta = if (activeIdx > 0) activePoint.value - points[activeIdx - 1].value else null

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // Interactive tooltip banner
        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = buildString {
                            append(formatDayMonth(activePoint.epochDay))
                            if (activePoint.subjectLabel.isNotBlank()) append(" • ${activePoint.subjectLabel}")
                            if (activePoint.label != activePoint.subjectLabel) append(" (${activePoint.label})")
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (selectedIdx >= 0) "La tua media dopo questo voto" else "Scorri il dito sul grafico",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                        maxLines = 1
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (prevDelta != null) {
                        val sign = if (prevDelta >= 0) "+" else ""
                        Text(
                            text = "$sign${String.format(Locale.ITALY, "%.2f", prevDelta)}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (prevDelta >= 0) visuals.successColor else MaterialTheme.colorScheme.error
                        )
                    }
                    Surface(color = lineColor, shape = RoundedCornerShape(8.dp)) {
                        Text(
                            text = String.format(Locale.ITALY, "%.2f", activePoint.value),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(176.dp)
                .pointerInput(points) {
                    fun updateIndex(x: Float) {
                        val padL = 28.dp.toPx()
                        val padR = 14.dp.toPx()
                        val chartW = (size.width - padL - padR).coerceAtLeast(1f)
                        val stepX = if (points.size <= 1) 0f else chartW / (points.size - 1)
                        selectedIdx = if (points.size <= 1) 0 else {
                            ((x - padL) / stepX).roundToInt().coerceIn(0, points.lastIndex)
                        }
                    }
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        updateIndex(down.position.x)
                        do {
                            val event = awaitPointerEvent()
                            val pos = event.changes.firstOrNull()?.position
                            if (pos != null) updateIndex(pos.x)
                        } while (event.changes.any { it.pressed })
                    }
                }
                .pointerInput(points) {
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent()
                            if (event.type == PointerEventType.Move || event.type == PointerEventType.Enter) {
                                val x = event.changes.firstOrNull()?.position?.x ?: continue
                                val padL = 28.dp.toPx()
                                val padR = 14.dp.toPx()
                                val chartW = (size.width - padL - padR).coerceAtLeast(1f)
                                val stepX = if (points.size <= 1) 0f else chartW / (points.size - 1)
                                selectedIdx = if (points.size <= 1) 0 else {
                                    ((x - padL) / stepX).roundToInt().coerceIn(0, points.lastIndex)
                                }
                            }
                        }
                    }
                }
                .padding(horizontal = 4.dp, vertical = 6.dp)
        ) {
            val padLeft = 26.dp.toPx()
            val padRight = 14.dp.toPx()
            val padTop = 10.dp.toPx()
            val padBottom = 14.dp.toPx()
            val chartW = (size.width - padLeft - padRight).coerceAtLeast(1f)
            val chartH = (size.height - padTop - padBottom).coerceAtLeast(1f)
            val range = (maxY - minY).coerceAtLeast(0.5)

            fun yFor(v: Double): Float {
                val frac = ((v - minY) / range).toFloat().coerceIn(0f, 1f)
                return padTop + chartH * (1f - frac)
            }

            // Horizontal guide lines
            for (i in 0..3) {
                val y = padTop + chartH * (i / 3f)
                drawLine(gridColor, Offset(padLeft, y), Offset(padLeft + chartW, y), strokeWidth = 1.dp.toPx())
                val label = axisMeasurer.measure((maxY - range * i / 3).roundToInt().toString(), axisStyle)
                drawText(label, topLeft = Offset(padLeft - label.size.width - 6.dp.toPx(), y - label.size.height / 2f))
            }

            // Optional target dashed line
            if (targetLine != null && targetLine in minY..maxY) {
                val ty = yFor(targetLine)
                drawLine(
                    color = targetColor,
                    start = Offset(padLeft, ty),
                    end = Offset(padLeft + chartW, ty),
                    strokeWidth = 1.5.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f))
                )
            }

            val stepX = if (points.size <= 1) 0f else chartW / (points.size - 1)
            val coords = points.mapIndexed { idx, p ->
                val x = if (points.size == 1) padLeft + chartW / 2f else padLeft + stepX * idx
                Offset(x, yFor(p.value))
            }

            val linePath = Path().apply {
                coords.forEachIndexed { idx, off ->
                    if (idx == 0) moveTo(off.x, off.y) else {
                        val prev = coords[idx - 1]
                        val midX = (prev.x + off.x) / 2f
                        cubicTo(midX, prev.y, midX, off.y, off.x, off.y)
                    }
                }
            }
            val fillPath = Path().apply {
                addPath(linePath)
                lineTo(coords.last().x, padTop + chartH)
                lineTo(coords.first().x, padTop + chartH)
                close()
            }

            clipRect(right = padLeft + chartW * reveal.value + padRight) {
                drawPath(
                    path = fillPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(lineColor.copy(alpha = 0.28f), lineColor.copy(alpha = 0.02f)),
                        startY = padTop,
                        endY = padTop + chartH
                    )
                )
                drawPath(
                    path = linePath,
                    color = lineColor,
                    style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }

            // Active vertical guide
            val activeOff = coords[activeIdx]
            drawLine(
                color = lineColor.copy(alpha = 0.35f),
                start = Offset(activeOff.x, padTop),
                end = Offset(activeOff.x, padTop + chartH),
                strokeWidth = 1.2.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f))
            )

            coords.forEachIndexed { idx, off ->
                if (idx <= (coords.lastIndex * reveal.value).roundToInt()) {
                    val isSel = idx == activeIdx
                    if (isSel) {
                        drawCircle(lineColor.copy(alpha = 0.22f), radius = 10.dp.toPx(), center = off)
                        drawCircle(Color.White, radius = 5.5.dp.toPx(), center = off)
                        drawCircle(lineColor, radius = 3.8.dp.toPx(), center = off)
                    } else {
                        drawCircle(lineColor, radius = 3.5.dp.toPx(), center = off)
                    }
                }
            }
        }

        Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(formatDayMonth(points.first().epochDay), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (targetLine != null) {
                Text("$targetLabel: ${String.format(Locale.ITALY, "%.1f", targetLine)}", style = MaterialTheme.typography.labelSmall, color = visuals.successColor, fontWeight = FontWeight.SemiBold)
            }
            Text(formatDayMonth(points.last().epochDay), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun DistributionBarChart(
    distribution: Map<Int, Int>,
    modifier: Modifier = Modifier,
    barColor: Color = MaterialTheme.colorScheme.secondary
) {
    val entries = distribution.entries.sortedBy { it.key }
    val total = entries.sumOf { it.value }.coerceAtLeast(1)
    val maxCount = (entries.maxOfOrNull { it.value } ?: 1).coerceAtLeast(1)
    var selectedKey by remember(distribution) { mutableStateOf<Int?>(null) }

    val activeEntry = entries.firstOrNull { it.key == selectedKey } ?: entries.maxByOrNull { it.value }
    val isDense = entries.size > 10

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (activeEntry != null && entries.any { it.value > 0 }) {
            val pct = (activeEntry.value * 100.0) / total
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        if (selectedKey != null) "Voto ${activeEntry.key} selezionato" else "Voto più frequente: ${activeEntry.key}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        (if (activeEntry.value == 1) "1 volta" else "${activeEntry.value} volte") + " (${String.format(Locale.ITALY, "%.0f", pct)}%)",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = barColor
                    )
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(132.dp),
            horizontalArrangement = Arrangement.spacedBy(if (isDense) 3.dp else 6.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            entries.forEach { (bucket, count) ->
                val targetFrac = if (count == 0) 0.04f else (count.toFloat() / maxCount.toFloat()).coerceIn(0.10f, 1f)
                val frac by animateFloatAsState(
                    targetValue = targetFrac,
                    animationSpec = spring(stiffness = androidx.compose.animation.core.Spring.StiffnessLow),
                    label = "distBar_$bucket"
                )
                val isSel = selectedKey == bucket
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(6.dp))
                        .clickable { selectedKey = if (selectedKey == bucket) null else bucket },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Bottom
                ) {
                    if (count > 0 && !isDense) {
                        Text(
                            count.toString(),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (isSel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height((88f * frac).dp)
                            .clip(RoundedCornerShape(topStart = 5.dp, topEnd = 5.dp))
                            .background(
                                when {
                                    count == 0 -> MaterialTheme.colorScheme.surfaceVariant
                                    isSel -> MaterialTheme.colorScheme.primary
                                    else -> barColor.copy(alpha = 0.85f)
                                }
                            )
                    )
                    Text(
                        text = bucket.toString(),
                        fontSize = if (isDense) 9.sp else 11.sp,
                        fontWeight = if (isSel || count == maxCount && count > 0) FontWeight.Bold else FontWeight.Medium,
                        color = if (isSel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false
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
    val converted = remember(items) {
        items.mapIndexed { idx, (label, v, c) ->
            SubjectComparisonBar(
                id = "$idx-$label",
                label = label,
                value = v,
                target = maxVal * 0.75,
                count = 0,
                color = c,
                isTargetReached = false
            )
        }
    }
    SubjectTargetComparisonChart(items = converted, maxVal = maxVal, modifier = modifier)
}

@Composable
fun SubjectTargetComparisonChart(
    items: List<SubjectComparisonBar>,
    maxVal: Double,
    modifier: Modifier = Modifier
) {
    val visuals = LocalValutaMiVisuals.current
    var expandedId by remember { mutableStateOf<String?>(null) }

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        items.forEach { bar ->
            val targetFrac = (bar.value / maxVal).toFloat().coerceIn(0f, 1f)
            val animFrac by animateFloatAsState(
                targetValue = targetFrac,
                animationSpec = spring(stiffness = androidx.compose.animation.core.Spring.StiffnessLow),
                label = "subjBar_${bar.id}"
            )
            val markerFrac = (bar.target / maxVal).toFloat().coerceIn(0.02f, 0.98f)
            val isExpanded = expandedId == bar.id
            val delta = bar.value - bar.target

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { expandedId = if (isExpanded) null else bar.id }
                    .padding(vertical = 2.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            bar.label,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (bar.isTargetReached) {
                            Text(
                                "✓",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = visuals.successColor
                            )
                        }
                    }
                    Text(
                        String.format(Locale.ITALY, "%.2f", bar.value),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = if (bar.isTargetReached) visuals.successColor else MaterialTheme.colorScheme.onSurface
                    )
                }

                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(14.dp)
                        .clip(RoundedCornerShape(7.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    val fillW = size.width * animFrac
                    drawRoundRect(
                        color = if (bar.isTargetReached) visuals.successColor else bar.color,
                        topLeft = Offset.Zero,
                        size = Size(fillW, size.height),
                        cornerRadius = CornerRadius(size.height / 2f, size.height / 2f)
                    )
                    // Target marker tick
                    val mx = size.width * markerFrac
                    drawLine(
                        color = Color(0xFF0F172A).copy(alpha = if (visuals.isDark) 0.0f else 0.72f),
                        start = Offset(mx, 0f),
                        end = Offset(mx, size.height),
                        strokeWidth = 2.dp.toPx()
                    )
                    if (visuals.isDark) {
                        drawLine(
                            color = Color.White.copy(alpha = 0.85f),
                            start = Offset(mx, 0f),
                            end = Offset(mx, size.height),
                            strokeWidth = 2.dp.toPx()
                        )
                    }
                }

                AnimatedVisibility(visible = isExpanded, enter = fadeIn(), exit = fadeOut()) {
                    val sign = if (delta >= 0) "+" else ""
                    Text(
                        text = buildString {
                            append("Obiettivo ${String.format(Locale.ITALY, "%.1f", bar.target)}")
                            append(" • Scarto $sign${String.format(Locale.ITALY, "%.2f", delta)}")
                            if (bar.count > 0) append(" • ${bar.count} prove")
                            if (bar.isTargetReached) append(" • Raggiunto!")
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (bar.isTargetReached) visuals.successColor else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
fun PlannedVsActualBarChart(
    days: List<com.valutami.app.domain.calculator.PlannedVsActualDay>,
    modifier: Modifier = Modifier
) {
    val visuals = LocalValutaMiVisuals.current
    val plannedColor = Color(0xFF4F46E5)
    val actualColor = Color(0xFF10B981)
    val maxMin = remember(days) {
        days.maxOfOrNull { maxOf(it.plannedMinutes, it.actualMinutes) }?.coerceAtLeast(30) ?: 60
    }
    var selectedIdx by remember { mutableIntStateOf(-1) }
    val totalPlanned = remember(days) { days.sumOf { it.plannedMinutes } }
    val totalActual = remember(days) { days.sumOf { it.actualMinutes } }

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // Legend & totals
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(modifier = Modifier.size(9.dp).clip(CircleShape).background(plannedColor))
                    Text(
                        "In programma ${hoursLabel(totalPlanned)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(modifier = Modifier.size(9.dp).clip(CircleShape).background(actualColor))
                    Text(
                        "Studiato ${hoursLabel(totalActual)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        AnimatedVisibility(visible = selectedIdx in days.indices, enter = fadeIn(), exit = fadeOut()) {
            val d = days.getOrNull(selectedIdx)
            if (d != null) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Text(
                        "${d.label}: ${hoursLabel(d.actualMinutes)} studiati su ${hoursLabel(d.plannedMinutes)} in programma",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }
        }

        if (totalPlanned == 0 && totalActual == 0) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(84.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
                    .padding(horizontal = 16.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Avvia il timer dalla scheda Studio: qui vedrai quanto hai studiato ogni giorno.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
            }
        } else {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(128.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            days.forEachIndexed { idx, day ->
                val pFrac by animateFloatAsState(
                    targetValue = if (day.plannedMinutes == 0) 0.04f else (day.plannedMinutes.toFloat() / maxMin.toFloat()).coerceIn(0.08f, 1f),
                    animationSpec = spring(stiffness = androidx.compose.animation.core.Spring.StiffnessLow),
                    label = "pBar_$idx"
                )
                val aFrac by animateFloatAsState(
                    targetValue = if (day.actualMinutes == 0) 0.04f else (day.actualMinutes.toFloat() / maxMin.toFloat()).coerceIn(0.08f, 1f),
                    animationSpec = spring(stiffness = androidx.compose.animation.core.Spring.StiffnessLow),
                    label = "aBar_$idx"
                )
                val isSel = selectedIdx == idx
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (isSel) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f) else Color.Transparent)
                        .clickable { selectedIdx = if (selectedIdx == idx) -1 else idx }
                        .padding(top = 6.dp, bottom = 2.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Bottom
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                        verticalAlignment = Alignment.Bottom,
                        modifier = Modifier.height(92.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .width(10.dp)
                                .height((90f * pFrac).dp)
                                .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                                .background(if (day.plannedMinutes > 0) plannedColor else MaterialTheme.colorScheme.surfaceVariant)
                        )
                        Box(
                            modifier = Modifier
                                .width(10.dp)
                                .height((90f * aFrac).dp)
                                .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                                .background(if (day.actualMinutes > 0) actualColor else MaterialTheme.colorScheme.surfaceVariant)
                        )
                    }
                    Text(
                        text = day.label,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium,
                        color = if (isSel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            }
        }
        }
    }
}


private fun hoursLabel(minutes: Int): String = when {
    minutes < 60 -> "$minutes min"
    minutes % 60 == 0 -> "${minutes / 60} h"
    else -> "${minutes / 60} h ${minutes % 60} min"
}
