package com.valutami.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.valutami.app.data.local.entities.AgendaEventEntity
import com.valutami.app.data.local.entities.DesignStyle
import com.valutami.app.data.local.entities.EnergyLevel
import com.valutami.app.data.local.entities.StudentTodoEntity
import com.valutami.app.data.local.entities.SubjectEntity
import com.valutami.app.domain.calculator.StudyAnalyticsCalculator
import com.valutami.app.domain.planner.StudyPlanGenerator
import com.valutami.app.domain.planner.StudyPlanStep
import com.valutami.app.ui.LiveFocusState
import com.valutami.app.ui.theme.JetBrainsMonoFontFamily
import com.valutami.app.ui.theme.LocalValutaMiVisuals
import java.time.LocalDate
import java.util.Locale

fun formatDurationMono(minutes: Int): String {
    val safe = minutes.coerceAtLeast(0)
    val h = safe / 60
    val m = safe % 60
    return String.format(Locale.ITALY, "%d:%02d", h, m)
}

@Composable
fun DesignStyleQuickPill(
    currentStyle: DesignStyle,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
    val visuals = LocalValutaMiVisuals.current
    val isB = currentStyle == DesignStyle.ELLIE_EDITORIAL
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = if (isB) visuals.highlightMarkerColor else visuals.bentoBlueColor.copy(alpha = 0.14f),
        modifier = modifier
            .border(
                1.dp,
                if (isB) Color(0xFFE5C454).copy(alpha = 0.6f) else visuals.bentoBlueColor.copy(alpha = 0.35f),
                RoundedCornerShape(999.dp)
            )
            .clip(RoundedCornerShape(999.dp))
            .clickable(onClick = onToggle)
    ) {
        Text(
            text = if (isB) "B • Ellie" else "C • Bento",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = if (isB) visuals.onHighlightMarkerColor else visuals.bentoBlueColor,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
        )
    }
}

@Composable
fun EnergyBadge(
    level: Int,
    compact: Boolean = true,
    modifier: Modifier = Modifier
) {
    val e = EnergyLevel.fromInt(level)
    val (bg, fg) = when (e) {
        EnergyLevel.ALTA -> Color(0xFFFEE2E2) to Color(0xFF991B1B)
        EnergyLevel.MEDIA -> Color(0xFFFEF3C7) to Color(0xFF92400E)
        EnergyLevel.BASSA -> Color(0xFFD1FAE5) to Color(0xFF065F46)
    }
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = bg,
        modifier = modifier
    ) {
        Text(
            text = if (compact) "${e.emoji} ${e.labelIt}" else "${e.emoji} ${e.labelIt} Energia",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = fg,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
        )
    }
}

@Composable
fun MonoDurationPill(
    minutes: Int,
    modifier: Modifier = Modifier
) {
    val visuals = LocalValutaMiVisuals.current
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = modifier.border(1.dp, visuals.cardBorderColor, RoundedCornerShape(999.dp))
    ) {
        Text(
            text = formatDurationMono(minutes),
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
        )
    }
}

@Composable
fun LiveFocusMiniBar(
    focusState: LiveFocusState,
    subjectName: String?,
    onTogglePause: () -> Unit,
    onExpand: () -> Unit,
    onStop: () -> Unit,
    modifier: Modifier = Modifier
) {
    val visuals = LocalValutaMiVisuals.current
    val isB = visuals.designStyle == DesignStyle.ELLIE_EDITORIAL
    val bgColor = if (isB) Color(0xFF111111) else visuals.bentoBlueColor
    val accentBar = if (isB) Color(0xFFFDE68A) else Color.White
    val progress = ((focusState.totalSeconds - focusState.remainingSeconds).toFloat() / focusState.totalSeconds.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
    val timeText = String.format(Locale.ITALY, "%02d:%02d", focusState.remainingSeconds / 60, focusState.remainingSeconds % 60)

    Surface(
        color = bgColor,
        shadowElevation = 6.dp,
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onExpand)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            LinearProgressIndicator(
                progress = { progress },
                color = accentBar,
                trackColor = Color.White.copy(alpha = 0.2f),
                modifier = Modifier.fillMaxWidth().height(3.dp)
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(if (focusState.isBreakPhase) Color(0xFF34D399) else accentBar)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = (if (focusState.isBreakPhase) "Pausa" else "Focus") + (subjectName?.let { " • $it" } ?: ""),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.78f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = focusState.title,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = timeText,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = accentBar
                )
                IconButton(
                    onClick = onTogglePause,
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.16f))
                ) {
                    Icon(
                        if (focusState.isRunning) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = if (focusState.isRunning) "Pausa" else "Riprendi",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(onClick = onExpand, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.Default.ExpandLess, contentDescription = "Espandi Focus", tint = Color.White)
                }
                IconButton(onClick = onStop, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.Default.Close, contentDescription = "Chiudi", tint = Color.White.copy(alpha = 0.75f), modifier = Modifier.size(16.dp))
                }
            }
        }
    }
}

@Composable
fun FullScreenFocusOverlay(
    focusState: LiveFocusState,
    subjectName: String?,
    linkedTodo: StudentTodoEntity?,
    onToggleSubtask: (StudentTodoEntity, Int) -> Unit,
    onTogglePause: () -> Unit,
    onEarlyBreak: () -> Unit,
    onComplete: () -> Unit,
    onMinimize: () -> Unit,
    onStop: () -> Unit
) {
    val visuals = LocalValutaMiVisuals.current
    val isB = visuals.designStyle == DesignStyle.ELLIE_EDITORIAL
    val progress by animateFloatAsState(
        targetValue = ((focusState.totalSeconds - focusState.remainingSeconds).toFloat() / focusState.totalSeconds.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f),
        animationSpec = tween(450),
        label = "focusProgressRing"
    )
    val timeText = String.format(Locale.ITALY, "%02d:%02d", focusState.remainingSeconds / 60, focusState.remainingSeconds % 60)

    val bgBrush = if (isB) {
        Brush.verticalGradient(listOf(Color(0xFFFAF6EE), Color(0xFFF3ECE0), Color(0xFFFFFFFF)))
    } else {
        Brush.verticalGradient(listOf(Color(0xFF1E3A8A), Color(0xFF2563EB), Color(0xFF4F46E5)))
    }
    val fgMain = if (isB) Color(0xFF141414) else Color.White
    val fgMuted = if (isB) Color(0xFF5A5D66) else Color.White.copy(alpha = 0.8f)
    val ringColor = if (focusState.isBreakPhase) Color(0xFF10B981) else if (isB) Color(0xFF4F46E5) else Color(0xFFFDE68A)

    AnimatedVisibility(
        visible = focusState.isActive && focusState.isFullScreen,
        enter = fadeIn(tween(240)) + slideInVertically(tween(260)) { it / 6 },
        exit = fadeOut(tween(180)) + slideOutVertically(tween(200)) { it / 6 }
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(bgBrush)
                .padding(horizontal = 24.dp, vertical = 32.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // Top controls
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = if (isB) Color(0xFF111111) else Color.White.copy(alpha = 0.18f)
                    ) {
                        Text(
                            text = if (focusState.isBreakPhase) "PAUSA" else "FOCUS LIVE",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                    IconButton(onClick = onMinimize) {
                        Icon(Icons.Default.ExpandMore, contentDescription = "Riduci", tint = fgMain, modifier = Modifier.size(28.dp))
                    }
                }

                // Giant Timer Ring
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(18.dp)) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(250.dp)) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val strokeWidth = 14.dp.toPx()
                            val pad = strokeWidth / 2
                            drawArc(
                                color = if (isB) Color(0xFFE5E0D5) else Color.White.copy(alpha = 0.2f),
                                startAngle = 0f,
                                sweepAngle = 360f,
                                useCenter = false,
                                topLeft = Offset(pad, pad),
                                size = Size(size.width - strokeWidth, size.height - strokeWidth),
                                style = Stroke(strokeWidth, cap = StrokeCap.Round)
                            )
                            drawArc(
                                color = ringColor,
                                startAngle = -90f,
                                sweepAngle = 360f * progress,
                                useCenter = false,
                                topLeft = Offset(pad, pad),
                                size = Size(size.width - strokeWidth, size.height - strokeWidth),
                                style = Stroke(strokeWidth, cap = StrokeCap.Round)
                            )
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = timeText,
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 54.sp,
                                fontWeight = FontWeight.Bold,
                                color = fgMain
                            )
                            Text(
                                text = if (focusState.isBreakPhase) "RIGENERA LA MENTE" else (subjectName?.uppercase(Locale.ITALY) ?: "STUDIO"),
                                style = MaterialTheme.typography.labelSmall,
                                color = fgMuted,
                                letterSpacing = 1.sp
                            )
                        }
                    }

                    // Active task card + inline subtasks
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = if (isB) Color.White else Color.White.copy(alpha = 0.14f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, if (isB) Color(0xFFE5E7EB) else Color.White.copy(alpha = 0.24f), RoundedCornerShape(20.dp))
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = focusState.title,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = fgMain,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth()
                            )
                            val subtasks = linkedTodo?.let { StudyAnalyticsCalculator.parseSubtasks(it.subtasksText) }.orEmpty()
                            if (subtasks.isNotEmpty() && linkedTodo != null) {
                                HorizontalDivider(color = if (isB) Color(0xFFECEAE4) else Color.White.copy(alpha = 0.15f))
                                subtasks.take(4).forEachIndexed { idx, (done, label) ->
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable { onToggleSubtask(linkedTodo, idx) }
                                    ) {
                                        Checkbox(checked = done, onCheckedChange = { onToggleSubtask(linkedTodo, idx) })
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = fgMain,
                                            textDecoration = if (done) TextDecoration.LineThrough else null,
                                            maxLines = 2
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Bottom action pills
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    if (!focusState.isBreakPhase) {
                        TextButton(onClick = onEarlyBreak) {
                            Text("Pausa anticipata", color = fgMuted, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = onTogglePause,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isB) Color(0xFF111111) else Color.White,
                                contentColor = if (isB) Color.White else Color(0xFF1E3A8A)
                            ),
                            shape = RoundedCornerShape(999.dp),
                            modifier = Modifier.weight(1f).height(50.dp)
                        ) {
                            Icon(if (focusState.isRunning) Icons.Default.Pause else Icons.Default.PlayArrow, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text(if (focusState.isRunning) "Pausa" else "Riprendi", fontWeight = FontWeight.Bold)
                        }
                        Button(
                            onClick = onComplete,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFF059669),
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(999.dp),
                            modifier = Modifier.weight(1f).height(50.dp)
                        ) {
                            Icon(Icons.Default.Check, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Completa", fontWeight = FontWeight.Bold)
                        }
                    }
                    OutlinedButton(
                        onClick = onStop,
                        border = androidx.compose.foundation.BorderStroke(1.dp, if (isB) Color(0xFFDC2626).copy(alpha = 0.4f) else Color.White.copy(alpha = 0.4f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = if (isB) Color(0xFFDC2626) else Color.White),
                        shape = RoundedCornerShape(999.dp),
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp)
                    ) {
                        Icon(Icons.Default.Stop, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Annulla sessione")
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StudyPlanGeneratorDialog(
    careerId: String,
    subjects: List<SubjectEntity>,
    upcomingEvents: List<AgendaEventEntity>,
    onDismiss: () -> Unit,
    onApplyPlan: (subjectId: String?, examTitle: String, steps: List<StudyPlanStep>) -> Unit
) {
    val gradableEvents = remember(upcomingEvents) {
        upcomingEvents.filter { it.type.isGradable && it.dateEpochDay > LocalDate.now().toEpochDay() }
    }
    var selectedEventId by remember { mutableStateOf(gradableEvents.firstOrNull()?.id) }
    var customTitle by remember { mutableStateOf(gradableEvents.firstOrNull()?.title ?: "Verifica") }
    var selectedSubjectId by remember { mutableStateOf(gradableEvents.firstOrNull()?.subjectId ?: subjects.firstOrNull()?.id) }
    var daysUntil by remember {
        val ev = gradableEvents.firstOrNull()
        val d = ev?.let { (it.dateEpochDay - LocalDate.now().toEpochDay()).toInt().coerceIn(1, 14) } ?: 6
        mutableIntStateOf(d)
    }
    var dailyMinutes by remember { mutableIntStateOf(45) }

    val targetEpoch = remember(daysUntil) { LocalDate.now().plusDays(daysUntil.toLong()).toEpochDay() }
    val steps = remember(customTitle, targetEpoch, dailyMinutes) {
        StudyPlanGenerator.generatePlan(customTitle, targetEpoch, dailyMinutes)
    }
    val selectedFlags = remember(steps) { mutableStateListOf<Boolean>().apply { repeat(steps.size) { add(true) } } }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text("Piano di Studio Automatico")
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    "Spezza automaticamente la preparazione in tappe giornaliere realistiche e aggiungile in Agenda e Timebox.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (gradableEvents.isNotEmpty()) {
                    Text("Scegli una prova in arrivo", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        gradableEvents.take(4).forEach { ev ->
                            FilterChip(
                                selected = selectedEventId == ev.id,
                                onClick = {
                                    selectedEventId = ev.id
                                    customTitle = ev.title
                                    selectedSubjectId = ev.subjectId
                                    daysUntil = (ev.dateEpochDay - LocalDate.now().toEpochDay()).toInt().coerceIn(1, 14)
                                },
                                label = { Text(ev.title.take(20), maxLines = 1) }
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = customTitle,
                    onValueChange = { customTitle = it; selectedEventId = null },
                    label = { Text("Prova / Esame") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (subjects.isNotEmpty()) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        subjects.take(6).forEach { sub ->
                            FilterChip(
                                selected = selectedSubjectId == sub.id,
                                onClick = { selectedSubjectId = sub.id },
                                label = { Text(sub.shortCode, maxLines = 1) }
                            )
                        }
                    }
                }
                Text("Giorni alla prova: $daysUntil", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(2, 4, 6, 8, 10).forEach { d ->
                        FilterChip(selected = daysUntil == d, onClick = { daysUntil = d }, label = { Text("${d}g") })
                    }
                }
                Text("Minuti al giorno: $dailyMinutes min", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(25, 45, 60, 90).forEach { m ->
                        FilterChip(selected = dailyMinutes == m, onClick = { dailyMinutes = m }, label = { Text("${m}m") })
                    }
                }

                HorizontalDivider()
                Text("Anteprima (${selectedFlags.count { it }}/${steps.size} tappe)", style = MaterialTheme.typography.labelLarge)
                steps.forEachIndexed { idx, step ->
                    val checked = selectedFlags.getOrElse(idx) { true }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
                        ) {
                            Checkbox(checked = checked, onCheckedChange = { if (idx in selectedFlags.indices) selectedFlags[idx] = it })
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    "${formatDayMonth(step.dateEpochDay)} • ${step.phaseLabel}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(step.title, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                MonoDurationPill(step.durationMinutes)
                                EnergyBadge(step.energyLevel)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val chosen = steps.filterIndexed { idx, _ -> selectedFlags.getOrElse(idx) { true } }
                    if (chosen.isNotEmpty()) {
                        onApplyPlan(selectedSubjectId, customTitle.trim().ifBlank { "Verifica" }, chosen)
                    }
                },
                enabled = selectedFlags.any { it }
            ) {
                Text("Aggiungi all'Agenda")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Annulla") }
        }
    )
}
