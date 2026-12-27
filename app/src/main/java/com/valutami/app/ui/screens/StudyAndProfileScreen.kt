package com.valutami.app.ui.screens

import com.valutami.app.ui.components.minutesLabel
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import com.valutami.app.ui.components.HelpText
import com.valutami.app.domain.help.HelpTopic
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.valutami.app.data.local.entities.AgendaEventEntity
import com.valutami.app.data.local.entities.AgendaEventType
import com.valutami.app.system.HapticStyle
import com.valutami.app.system.LocalValutaMiHaptics
import com.valutami.app.ui.ValutaMiUiState
import com.valutami.app.ui.ValutaMiViewModel
import com.valutami.app.ui.components.AnimatedRollingText
import com.valutami.app.ui.components.AnimatedStatusText
import com.valutami.app.ui.components.EmptyStateCard
import com.valutami.app.ui.components.MonoDurationPill
import com.valutami.app.ui.components.StudyPlanSheet
import com.valutami.app.ui.components.StudySessionRow
import com.valutami.app.ui.components.SubjectDot
import com.valutami.app.ui.components.formatDayMonth
import com.valutami.app.ui.components.friendlyDate
import com.valutami.app.ui.components.pressScale
import com.valutami.app.ui.theme.JetBrainsMonoFontFamily
import com.valutami.app.ui.theme.LocalValutaMiVisuals
import com.valutami.app.ui.theme.parseHexColor
import java.time.LocalDate
import java.util.Locale

private data class FocusModePreset(val id: Int, val label: String, val minutes: Int)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StudyAndProfileScreen(
    activity: FragmentActivity,
    uiState: ValutaMiUiState,
    vm: ValutaMiViewModel,
    onOpenSettings: () -> Unit = {}
) {
    val career = uiState.activeCareer ?: return
    val visuals = LocalValutaMiVisuals.current
    val haptics = LocalValutaMiHaptics.current
    val context = LocalContext.current

    val focusState by vm.focusState.collectAsStateWithLifecycle()
    val presets = remember {
        listOf(
            FocusModePreset(0, "Veloce", 15),
            FocusModePreset(1, "Classico", 25),
            FocusModePreset(2, "Lungo", 50),
            FocusModePreset(3, "Libero", 35)
        )
    }
    var selectedPresetIdx by remember {
        mutableIntStateOf(
            when (uiState.preferences.pomodoroFocusMinutes) {
                15 -> 0
                25 -> 1
                50 -> 2
                else -> 3
            }
        )
    }
    var customMinutes by remember(uiState.preferences.pomodoroFocusMinutes) {
        mutableIntStateOf(uiState.preferences.pomodoroFocusMinutes.coerceIn(5, 120))
    }
    val chosenMinutes = when (selectedPresetIdx) {
        0 -> 15
        1 -> 25
        2 -> 50
        else -> customMinutes
    }

    val displayTotal = if (focusState.isActive) focusState.totalSeconds.coerceAtLeast(1) else (chosenMinutes * 60).coerceAtLeast(1)
    val displayRemaining = if (focusState.isActive) focusState.remainingSeconds else chosenMinutes * 60
    val isBreakPhase = focusState.isActive && focusState.isBreakPhase
    val isRunning = focusState.isActive && focusState.isRunning
    var selectedSubjectId by remember(uiState.subjects) { mutableStateOf(uiState.subjects.firstOrNull()?.id) }
    var showStudyPlanDialog by remember { mutableStateOf(false) }
    var confirmDeleteSessions by remember { mutableStateOf(false) }
    var shownSessions by remember { mutableIntStateOf(8) }

    val progress by animateFloatAsState(
        targetValue = ((displayTotal - displayRemaining).toFloat() / displayTotal.toFloat()).coerceIn(0f, 1f),
        animationSpec = tween(420, easing = FastOutSlowInEasing),
        label = "studioTimerProgress"
    )
    val infiniteTransition = rememberInfiniteTransition(label = "studioPulse")
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.07f,
        animationSpec = infiniteRepeatable(
            animation = tween(1800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "studioPulseScale"
    )
    val activeHaloScale = if (isRunning) pulseScale else 1f

    val todayEpoch = remember { LocalDate.now().toEpochDay() }
    val todayStudiedMinutes = remember(uiState.studySessions, todayEpoch) {
        uiState.studySessions.filter { it.dateEpochDay == todayEpoch }.sumOf { it.durationMinutes }
    }
    val totalStudiedMinutes = remember(uiState.studySessions) { uiState.studySessions.sumOf { it.durationMinutes } }
    val totalSessions = uiState.studySessions.size
    val subjectMap = remember(uiState.subjects) { uiState.subjects.associateBy { it.id } }
    val quickTodos = remember(uiState.todos) { uiState.todos.filter { !it.isCompleted }.take(4) }
    val nextSessions = remember(uiState.agendaEvents, todayEpoch) {
        uiState.agendaEvents.filter { it.type == AgendaEventType.STUDIO && !it.isCompleted && it.dateEpochDay >= todayEpoch }
            .sortedWith(compareBy({ it.dateEpochDay }, { it.startMinuteOfDay ?: Int.MAX_VALUE }))
    }
    val startSession = { ev: AgendaEventEntity ->
        haptics?.trigger(HapticStyle.HEAVY)
        vm.startFocusSession(
            context = context,
            title = ev.title,
            subjectId = ev.subjectId,
            minutes = ev.estimatedMinutes.coerceIn(5, 120),
            linkedEventId = ev.id,
            openFullScreen = true
        )
    }
    val timeText = String.format(Locale.ITALY, "%02d:%02d", displayRemaining / 60, displayRemaining % 60)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, top = 12.dp, end = 16.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header with dedicated Impostazioni button
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    HelpText(
                        "Studio", HelpTopic.TIMER,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        "Timer, sessioni e piano",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .border(1.dp, visuals.cardBorderColor, RoundedCornerShape(999.dp))
                        .clip(RoundedCornerShape(999.dp))
                        .pressScale(0.95f)
                        .clickable {
                            haptics?.trigger(HapticStyle.CLICK)
                            onOpenSettings()
                        }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            Icons.Default.Settings,
                            contentDescription = "Impostazioni",
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            "Impostazioni",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        // Animated Focus Timer Hero Card
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(26.dp))
                    .background(visuals.heroBrush)
                    .padding(18.dp)
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    // Mode presets
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        presets.forEach { preset ->
                            val selected = selectedPresetIdx == preset.id
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = if (selected) Color.White else Color.White.copy(alpha = 0.14f),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .pressScale(0.95f)
                                    .clickable(enabled = !focusState.isActive) {
                                        haptics?.trigger(HapticStyle.TICK)
                                        selectedPresetIdx = preset.id
                                    }
                            ) {
                                Text(
                                    text = if (preset.id == 3) "Libero" else "${preset.label} ${preset.minutes}m",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = if (selected) Color(0xFF0F172A) else Color.White,
                                    maxLines = 1,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                )
                            }
                        }
                    }

                    // Custom stepper when Libero is selected and timer is idle
                    if (selectedPresetIdx == 3 && !focusState.isActive) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            IconButton(
                                onClick = {
                                    haptics?.trigger(HapticStyle.TICK)
                                    customMinutes = (customMinutes - 5).coerceAtLeast(5)
                                },
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.16f))
                            ) {
                                Icon(Icons.Default.Remove, contentDescription = "-5 min", tint = Color.White, modifier = Modifier.size(18.dp))
                            }
                            Text(
                                "${customMinutes} min",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                            IconButton(
                                onClick = {
                                    haptics?.trigger(HapticStyle.TICK)
                                    customMinutes = (customMinutes + 5).coerceAtMost(120)
                                },
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.16f))
                            ) {
                                Icon(Icons.Default.Add, contentDescription = "+5 min", tint = Color.White, modifier = Modifier.size(18.dp))
                            }
                        }
                    }

                    // Animated Circular Ring with concentric breathing halo
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(216.dp)) {
                        Box(
                            modifier = Modifier
                                .size(204.dp)
                                .graphicsLayer {
                                    scaleX = activeHaloScale
                                    scaleY = activeHaloScale
                                    alpha = if (isRunning) 0.22f else 0.08f
                                }
                                .clip(CircleShape)
                                .border(2.dp, Color.White, CircleShape)
                        )
                        Canvas(modifier = Modifier.size(192.dp)) {
                            val strokePx = 11.dp.toPx()
                            val inset = strokePx / 2f
                            val arcSize = Size(size.width - strokePx, size.height - strokePx)
                            drawArc(
                                color = Color.White.copy(alpha = 0.22f),
                                startAngle = 0f,
                                sweepAngle = 360f,
                                useCenter = false,
                                topLeft = Offset(inset, inset),
                                size = arcSize,
                                style = Stroke(strokePx, cap = StrokeCap.Round)
                            )
                            drawArc(
                                color = if (isBreakPhase) Color(0xFF34D399) else Color.White,
                                startAngle = -90f,
                                sweepAngle = 360f * progress,
                                useCenter = false,
                                topLeft = Offset(inset, inset),
                                size = arcSize,
                                style = Stroke(strokePx, cap = StrokeCap.Round)
                            )
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            AnimatedStatusText(
                                text = when {
                                    isBreakPhase -> "PAUSA"
                                    isRunning -> "FOCUS LIVE"
                                    focusState.isActive -> "IN PAUSA"
                                    else -> "PRONTO"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isBreakPhase) Color(0xFF6EE7B7) else Color.White.copy(alpha = 0.85f),
                                fontWeight = FontWeight.Bold
                            )
                            AnimatedRollingText(
                                text = timeText,
                                style = MaterialTheme.typography.displaySmall.copy(fontSize = 42.sp),
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontFamily = JetBrainsMonoFontFamily
                            )
                            Text(
                                text = subjectMap[selectedSubjectId]?.shortCode ?: "Studio",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.78f)
                            )
                        }
                    }

                    // High-contrast subject pills
                    if (uiState.subjects.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            uiState.subjects.forEach { s ->
                                val selected = selectedSubjectId == s.id
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = if (selected) Color.White else Color.White.copy(alpha = 0.14f),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(999.dp))
                                        .pressScale(0.95f)
                                        .clickable {
                                            haptics?.trigger(HapticStyle.TICK)
                                            selectedSubjectId = s.id
                                        }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        SubjectDot(parseHexColor(s.colorHex), 8)
                                        Text(
                                            s.shortCode,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = if (selected) Color(0xFF0F172A) else Color.White,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Primary high-contrast controls
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                haptics?.trigger(HapticStyle.HEAVY)
                                if (!focusState.isActive) {
                                    val subName = subjectMap[selectedSubjectId]?.name ?: "Studio personale"
                                    vm.startFocusSession(
                                        context = context,
                                        title = subName,
                                        subjectId = selectedSubjectId,
                                        minutes = chosenMinutes,
                                        openFullScreen = false
                                    )
                                } else {
                                    vm.toggleFocusPause(context)
                                }
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color.White,
                                contentColor = Color(0xFF0F172A)
                            )
                        ) {
                            Icon(if (isRunning) Icons.Default.Pause else Icons.Default.PlayArrow, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text(if (isRunning) "Pausa" else if (focusState.isActive) "Riprendi" else "Avvia", fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = {
                                haptics?.trigger(HapticStyle.CLICK)
                                if (!focusState.isActive) {
                                    val subName = subjectMap[selectedSubjectId]?.name ?: "Studio personale"
                                    vm.startFocusSession(
                                        context = context,
                                        title = subName,
                                        subjectId = selectedSubjectId,
                                        minutes = chosenMinutes,
                                        openFullScreen = true
                                    )
                                } else {
                                    vm.setFocusFullScreen(true)
                                }
                            },
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                            border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.55f))
                        ) {
                            Icon(Icons.Default.OpenInFull, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("Schermo intero")
                        }
                        if (focusState.isActive) {
                            OutlinedButton(
                                onClick = {
                                    haptics?.trigger(HapticStyle.WARNING)
                                    vm.stopFocusSession(context)
                                },
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                                border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.45f))
                            ) {
                                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Reset")
                            }
                        }
                    }
                }
            }
        }

        // Timer Sound / Ringtone / Focus Shield quick status bar
        item {
            val prefs = uiState.preferences
            val ringtoneLabel = if (
                prefs.timerRingtonePreset == com.valutami.app.data.local.entities.TimerRingtonePreset.FILE_PERSONALE_PRO &&
                prefs.customTimerRingtoneName.isNotBlank()
            ) {
                prefs.customTimerRingtoneName
            } else {
                prefs.timerRingtonePreset.labelIt
            }
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, visuals.cardBorderColor, RoundedCornerShape(16.dp))
                    .clip(RoundedCornerShape(16.dp))
                    .clickable {
                        haptics?.trigger(HapticStyle.CLICK)
                        onOpenSettings()
                    }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = if (prefs.timerSoundEnabled) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Text(
                            text = if (prefs.timerSoundEnabled) "🔊 $ringtoneLabel" else "🔇 Senza suono",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = if (prefs.timerSoundEnabled) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = if (prefs.focusAppLockEnabled) visuals.successContainer else MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Text(
                            text = if (prefs.focusAppLockEnabled) "🛡 Blocco attivo" else "Blocco spento",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = if (prefs.focusAppLockEnabled) visuals.successColor else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                        )
                    }
                    Spacer(Modifier.weight(1f))
                    Text(
                        text = "Configura",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1
                    )
                }
            }
        }

        // Today's Study KPI Row
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StudyKpiTile(
                    label = "Oggi",
                    value = "${todayStudiedMinutes / 60}h ${todayStudiedMinutes % 60}m",
                    modifier = Modifier.weight(1f)
                )
                StudyKpiTile(
                    label = "Sessioni",
                    value = totalSessions.toString(),
                    modifier = Modifier.weight(1f)
                )
                StudyKpiTile(
                    label = "Totale",
                    value = "${totalStudiedMinutes / 60}h ${totalStudiedMinutes % 60}m",
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Quick Focus from Tasks & Study Plan Generator
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, visuals.cardBorderColor, RoundedCornerShape(20.dp))
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            HelpText("Piano di studio", HelpTopic.STUDY_PLAN, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                            Text("Prepara la prossima prova, un pezzo alla volta", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        OutlinedButton(onClick = {
                            haptics?.trigger(HapticStyle.CLICK)
                            showStudyPlanDialog = true
                        }) {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Nuovo")
                        }
                    }

                    nextSessions.take(3).groupBy { it.dateEpochDay }.forEach { (day, list) ->
                        Text(
                            friendlyDate(LocalDate.ofEpochDay(day)).replaceFirstChar { it.uppercase() },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        list.forEach { ev ->
                            StudySessionRow(ev, subjectMap[ev.subjectId], { vm.toggleEventCompleted(ev) }, { startSession(ev) }, { startSession(ev) })
                        }
                    }
                    if (nextSessions.size > 3) {
                        val more = nextSessions.size - 3
                        Text(
                            if (more == 1) "Un'altra sessione in agenda" else "Altre $more sessioni in agenda",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (quickTodos.isNotEmpty() && nextSessions.isNotEmpty()) {
                        Text("Cose da fare", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    }
                    if (quickTodos.isEmpty() && nextSessions.isEmpty()) {
                        Text(
                            "Nessuna sessione in programma. Tocca Nuovo e scegli la prova: al resto pensa ValutaMi.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        quickTodos.forEachIndexed { idx, todo ->
                            if (idx > 0) HorizontalDivider(color = visuals.cardBorderColor)
                            val sub = subjectMap[todo.subjectId]
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                SubjectDot(parseHexColor(sub?.colorHex ?: "#4F46E5"), 10)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(todo.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(sub?.name ?: "Studio personale", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                MonoDurationPill(todo.estimatedMinutes)
                                IconButton(
                                    onClick = {
                                        haptics?.trigger(HapticStyle.HEAVY)
                                        vm.startFocusSession(
                                            context = context,
                                            title = todo.title,
                                            subjectId = todo.subjectId,
                                            minutes = todo.estimatedMinutes.coerceIn(5, 120),
                                            linkedTodoId = todo.id,
                                            openFullScreen = true
                                        )
                                    },
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primaryContainer)
                                ) {
                                    Icon(Icons.Default.PlayArrow, contentDescription = "Avvia Focus", tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }
        }

        // Recent Study Sessions History
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, visuals.cardBorderColor, RoundedCornerShape(20.dp))
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "Le tue sessioni",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        if (uiState.studySessions.size > 1) {
                            TextButton(onClick = { confirmDeleteSessions = true }) { Text("Elimina tutte") }
                        }
                    }
                    if (uiState.studySessions.isEmpty()) {
                        EmptyStateCard("Nessuna sessione ancora", "Completa il tuo primo blocco Focus per vedere i progressi qui.")
                    } else {
                        uiState.studySessions.sortedByDescending { it.dateEpochDay }.take(shownSessions).forEachIndexed { idx, session ->
                            if (idx > 0) HorizontalDivider(color = visuals.cardBorderColor)
                            val sub = subjectMap[session.subjectId]
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                SubjectDot(parseHexColor(sub?.colorHex ?: "#4F46E5"), 10)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(session.notes.ifBlank { sub?.name ?: "Studio" }, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text("${sub?.shortCode ?: "GEN"} • ${formatDayMonth(session.dateEpochDay)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                MonoDurationPill(session.durationMinutes)
                                IconButton(onClick = { vm.deleteStudySessions(listOf(session)) }) {
                                    Icon(
                                        Icons.Default.DeleteOutline,
                                        contentDescription = "Elimina la sessione di ${session.durationMinutes} minuti",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                        if (uiState.studySessions.size > shownSessions) {
                            TextButton(onClick = { shownSessions += 20 }, modifier = Modifier.fillMaxWidth()) { Text("Mostra altre") }
                        }
                    }
                }
            }
        }
    }

    if (confirmDeleteSessions) {
        AlertDialog(
            onDismissRequest = { confirmDeleteSessions = false },
            title = { Text("Eliminare tutte le sessioni?") },
            text = { Text("Sono ${uiState.studySessions.size}, per ${minutesLabel(totalStudiedMinutes)} di studio. I minuti spariranno anche dai grafici.") },
            confirmButton = {
                Button(
                    onClick = {
                        confirmDeleteSessions = false
                        vm.deleteStudySessions(uiState.studySessions)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Elimina tutte") }
            },
            dismissButton = { TextButton(onClick = { confirmDeleteSessions = false }) { Text("Annulla") } }
        )
    }

    if (showStudyPlanDialog) {
        StudyPlanSheet(
            subjects = uiState.subjects,
            events = uiState.agendaEvents,
            calendarFor = { vm.studyCalendar(it) },
            onDismiss = { showStudyPlanDialog = false },
            onApply = { choice ->
                showStudyPlanDialog = false
                haptics?.trigger(HapticStyle.SUCCESS)
                vm.applyStudyPlan(career, choice)
            }
        )
    }
}

@Composable
private fun StudyKpiTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    val visuals = LocalValutaMiVisuals.current
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = modifier
            .border(1.dp, visuals.cardBorderColor, RoundedCornerShape(16.dp))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            AnimatedRollingText(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Bold
            )
        }
    }
}
