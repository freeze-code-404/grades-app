package com.valutami.app.ui.components

import com.valutami.app.domain.help.HelpTopic
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.School
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.valutami.app.data.local.entities.CareerEntity
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

fun formatMinutes(minuteOfDay: Int): String =
    String.format(Locale.ITALY, "%02d:%02d", (minuteOfDay / 60).coerceIn(0, 23), (minuteOfDay % 60).coerceIn(0, 59))

fun formatShortDate(epochDay: Long): String =
    LocalDate.ofEpochDay(epochDay).format(DateTimeFormatter.ofPattern("dd/MM/yyyy", Locale.ITALIAN))

fun formatDayMonth(epochDay: Long): String =
    LocalDate.ofEpochDay(epochDay).format(DateTimeFormatter.ofPattern("d MMM", Locale.ITALIAN))

fun formatAvg(value: Double?): String =
    value?.let { String.format(Locale.ITALY, "%.2f", it) } ?: "—"

fun italianDayName(dayOfWeek: Int, short: Boolean = false): String = when (dayOfWeek) {
    1 -> if (short) "Lun" else "Lunedì"
    2 -> if (short) "Mar" else "Martedì"
    3 -> if (short) "Mer" else "Mercoledì"
    4 -> if (short) "Gio" else "Giovedì"
    5 -> if (short) "Ven" else "Venerdì"
    6 -> if (short) "Sab" else "Sabato"
    else -> if (short) "Dom" else "Domenica"
}

@Composable
fun CareerSwitcherChip(
    careers: List<CareerEntity>,
    activeCareer: CareerEntity?,
    onSelectCareer: (String) -> Unit,
    modifier: Modifier = Modifier,
    onAddCareer: (() -> Unit)? = null
) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier = modifier) {
        Surface(
            color = MaterialTheme.colorScheme.primaryContainer,
            shape = RoundedCornerShape(24.dp),
            enabled = careers.isNotEmpty(),
            onClick = { expanded = true }
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.School,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f, fill = false)) {
                    Text(
                        text = activeCareer?.name ?: "Scegli il percorso",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    activeCareer?.let {
                        Text(
                            text = "${it.type.labelIt} • ${it.academicYearLabel}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.78f),
                            maxLines = 1
                        )
                    }
                }
                Spacer(Modifier.width(4.dp))
                Icon(
                    imageVector = Icons.Default.ArrowDropDown,
                    contentDescription = "Cambia percorso",
                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
        }

        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            careers.forEach { career ->
                DropdownMenuItem(
                    text = {
                        Column {
                            Text(career.name, fontWeight = if (career.id == activeCareer?.id) FontWeight.Bold else FontWeight.Normal)
                            Text("${career.type.labelIt} • ${career.academicYearLabel}", style = MaterialTheme.typography.labelSmall)
                        }
                    },
                    onClick = {
                        expanded = false
                        onSelectCareer(career.id)
                    }
                )
            }
            if (onAddCareer != null) {
                HorizontalDivider()
                DropdownMenuItem(
                    leadingIcon = { Icon(Icons.Default.Add, contentDescription = null) },
                    text = { Text("Nuovo percorso", fontWeight = FontWeight.SemiBold) },
                    onClick = {
                        expanded = false
                        onAddCareer()
                    }
                )
            }
        }
    }
}

@Composable
fun AnimatedCircularGauge(
    progress: Float,
    centerLabel: String,
    subLabel: String = "",
    accentColor: Color = MaterialTheme.colorScheme.primary,
    trackColor: Color = MaterialTheme.colorScheme.surfaceVariant,
    centerTextColor: Color = MaterialTheme.colorScheme.onSurface,
    subTextColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    sizeDp: Int = 88,
    strokeDp: Float = 8f,
    modifier: Modifier = Modifier
) {
    val animatedProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "circularGauge"
    )
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier.size(sizeDp.dp)
    ) {
        Canvas(modifier = Modifier.size(sizeDp.dp)) {
            val strokePx = strokeDp.dp.toPx()
            val inset = strokePx / 2f
            val arcSize = Size(size.width - strokePx, size.height - strokePx)
            drawArc(
                color = trackColor,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
            drawArc(
                color = accentColor,
                startAngle = -90f,
                sweepAngle = 360f * animatedProgress,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            AnimatedRollingText(
                text = centerLabel,
                style = if (sizeDp >= 80) MaterialTheme.typography.titleLarge else MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = centerTextColor
            )
            if (subLabel.isNotBlank()) {
                Text(
                    text = subLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = subTextColor
                )
            }
        }
    }
}

@Composable
fun GradeBadge(
    label: String,
    isPassing: Boolean,
    modifier: Modifier = Modifier,
    isLode: Boolean = false
) {
    val bgColor = when {
        isLode -> Color(0xFF00897B)
        isPassing -> MaterialTheme.colorScheme.primaryContainer
        else -> MaterialTheme.colorScheme.errorContainer
    }
    val fgColor = when {
        isLode -> Color.White
        isPassing -> MaterialTheme.colorScheme.onPrimaryContainer
        else -> MaterialTheme.colorScheme.onErrorContainer
    }
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(bgColor)
            .padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = fgColor
        )
    }
}

@Composable
fun SubjectDot(color: Color, sizeDp: Int = 12) {
    Box(
        modifier = Modifier
            .size(sizeDp.dp)
            .clip(CircleShape)
            .background(color)
    )
}

@Composable
fun EmptyStateCard(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        shape = RoundedCornerShape(16.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun CountdownBadge(
    daysUntil: Long,
    modifier: Modifier = Modifier
) {
    val (label, bg, fg) = when {
        daysUntil < 0 -> Triple("${-daysUntil}g fa", MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant)
        daysUntil == 0L -> Triple("Oggi", MaterialTheme.colorScheme.errorContainer, MaterialTheme.colorScheme.onErrorContainer)
        daysUntil == 1L -> Triple("Domani", MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.colorScheme.onTertiaryContainer)
        daysUntil <= 3L -> Triple("Tra ${daysUntil}g", MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.8f), MaterialTheme.colorScheme.onTertiaryContainer)
        else -> Triple("Tra ${daysUntil}g", MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.75f), MaterialTheme.colorScheme.onPrimaryContainer)
    }
    Surface(
        color = bg,
        shape = RoundedCornerShape(999.dp),
        modifier = modifier
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = fg,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

@Composable
fun SectionHeader(
    title: String,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null,
    subtitle: String? = null,
    modifier: Modifier = Modifier,
    help: HelpTopic? = null
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            if (help == null) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground)
            } else {
                HelpText(title, help, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground)
            }
            if (!subtitle.isNullOrBlank()) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (actionLabel != null && onActionClick != null) {
            Text(
                text = actionLabel,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onActionClick)
                    .padding(horizontal = 6.dp, vertical = 4.dp)
            )
        }
    }
}

fun Modifier.pressScale(scaleDown: Float = 0.975f): Modifier = composed {
    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()
    var isPressed by remember { mutableStateOf(false) }

    val targetScale = when {
        isPressed -> scaleDown
        isHovered -> 1.015f
        else -> 1f
    }
    val scale by animateFloatAsState(
        targetValue = targetScale,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "pressScale"
    )
    this
        .hoverable(interactionSource)
        .pointerInput(Unit) {
            awaitPointerEventScope {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    isPressed = event.changes.any { it.pressed }
                }
            }
        }
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
}

fun Modifier.interactiveSurfaceHover(
    hoverBorderColor: Color,
    baseBorderColor: Color,
    shape: Shape = RoundedCornerShape(18.dp),
    scaleDown: Float = 0.98f
): Modifier = composed {
    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()
    var isPressed by remember { mutableStateOf(false) }

    val targetScale = when {
        isPressed -> scaleDown
        isHovered -> 1.015f
        else -> 1f
    }
    val scale by animateFloatAsState(
        targetValue = targetScale,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "hoverScale"
    )
    val borderCol by animateColorAsState(
        targetValue = if (isHovered || isPressed) hoverBorderColor else baseBorderColor,
        animationSpec = tween(160),
        label = "hoverBorder"
    )
    this
        .hoverable(interactionSource)
        .pointerInput(Unit) {
            awaitPointerEventScope {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    isPressed = event.changes.any { it.pressed }
                }
            }
        }
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .border(if (isHovered) 1.5.dp else 1.dp, borderCol, shape)
}

@Composable
fun AnimatedRollingText(
    text: String,
    style: TextStyle,
    color: Color,
    fontWeight: FontWeight = FontWeight.Bold,
    fontFamily: FontFamily? = null,
    modifier: Modifier = Modifier
) {
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        text.forEachIndexed { index, char ->
            AnimatedContent(
                targetState = char,
                transitionSpec = {
                    (slideInVertically(tween(180)) { it / 2 } + fadeIn(tween(180))) togetherWith
                        (slideOutVertically(tween(140)) { -it / 2 } + fadeOut(tween(140)))
                },
                label = "rollChar_$index"
            ) { ch ->
                Text(
                    text = ch.toString(),
                    style = style,
                    color = color,
                    fontWeight = fontWeight,
                    fontFamily = fontFamily ?: style.fontFamily,
                    softWrap = false,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
fun AnimatedStatusText(
    text: String,
    style: TextStyle,
    color: Color,
    fontWeight: FontWeight = FontWeight.Bold,
    maxLines: Int = 1,
    modifier: Modifier = Modifier
) {
    AnimatedContent(
        targetState = text,
        transitionSpec = {
            (slideInVertically(tween(220)) { it / 3 } + fadeIn(tween(200))) togetherWith
                (slideOutVertically(tween(160)) { -it / 3 } + fadeOut(tween(160)))
        },
        modifier = modifier,
        label = "statusText"
    ) { value ->
        Text(
            text = value,
            style = style,
            color = color,
            fontWeight = fontWeight,
            maxLines = maxLines,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun AnimatedMetricValue(
    value: Double?,
    decimals: Int = 2,
    suffix: String = "",
    style: TextStyle = MaterialTheme.typography.headlineSmall,
    color: Color = MaterialTheme.colorScheme.onSurface
) {
    val target = value?.toFloat() ?: 0f
    val anim by animateFloatAsState(
        targetValue = target,
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessLow),
        label = "animatedMetric"
    )
    Text(
        text = if (value == null) "—" else String.format(Locale.ITALY, "%.${decimals}f%s", anim, suffix),
        style = style,
        color = color,
        fontWeight = FontWeight.Bold,
        maxLines = 1
    )
}
