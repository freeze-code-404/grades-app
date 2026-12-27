package com.valutami.app.ui.screens

import com.valutami.app.ui.onboarding.tourTarget
import com.valutami.app.ui.onboarding.TourTarget
import com.valutami.app.ui.components.HelpDot
import com.valutami.app.ui.components.HelpText
import com.valutami.app.domain.help.HelpTopic
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.Grade
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.valutami.app.data.local.entities.AgendaEventEntity
import com.valutami.app.data.local.entities.AgendaEventType
import com.valutami.app.data.local.entities.CareerType
import com.valutami.app.data.local.entities.DesignStyle
import com.valutami.app.data.local.entities.GradeCategory
import com.valutami.app.data.local.entities.SchoolGradeEntity
import com.valutami.app.data.local.entities.StudentTodoEntity
import com.valutami.app.domain.timetable.TimetableLogic
import com.valutami.app.domain.calculator.AttendanceCalculator
import com.valutami.app.domain.calculator.SchoolPerformanceCalculator
import com.valutami.app.domain.calculator.StudyAnalyticsCalculator
import com.valutami.app.domain.calculator.UniversityPerformanceCalculator
import com.valutami.app.ui.ReplanMode
import com.valutami.app.ui.ValutaMiUiState
import com.valutami.app.ui.ValutaMiViewModel
import com.valutami.app.ui.components.AnimatedCircularGauge
import com.valutami.app.ui.components.CareerSwitcherChip
import com.valutami.app.ui.components.CountdownBadge
import com.valutami.app.ui.components.EmptyStateCard
import com.valutami.app.ui.components.EnergyBadge
import com.valutami.app.ui.components.MonoDurationPill
import com.valutami.app.ui.components.SectionHeader
import com.valutami.app.ui.components.StudyPlanSheet
import com.valutami.app.ui.components.StudySessionRow
import com.valutami.app.ui.components.SubjectDot
import com.valutami.app.ui.components.formatAvg
import com.valutami.app.ui.components.formatDayMonth
import com.valutami.app.ui.components.formatMinutes
import com.valutami.app.ui.components.pressScale
import com.valutami.app.ui.theme.LocalValutaMiVisuals
import com.valutami.app.ui.theme.parseHexColor
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale
import java.util.UUID

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeDashboardScreen(
    uiState: ValutaMiUiState,
    vm: ValutaMiViewModel,
    onNavigateTab: (Int) -> Unit,
    onOpenSettings: () -> Unit = {}
) {
    val career = uiState.activeCareer ?: return
    val visuals = LocalValutaMiVisuals.current
    val isEditorial = visuals.designStyle == DesignStyle.ELLIE_EDITORIAL
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val today = remember { LocalDate.now() }
    val nowMinutes = remember { LocalTime.now().let { it.hour * 60 + it.minute } }
    val isWeekA = TimetableLogic.isWeekA(today, uiState.preferences.weekAReferenceMondayEpochDay)
    val subjectMap = remember(uiState.subjects) { uiState.subjects.associateBy { it.id } }

    var showAddGradeDialog by remember { mutableStateOf(false) }
    var showAddEventDialog by remember { mutableStateOf(false) }
    var showStudyPlanDialog by remember { mutableStateOf(false) }
    var editingEvent by remember { mutableStateOf<AgendaEventEntity?>(null) }
    var eventToConvert by remember { mutableStateOf<AgendaEventEntity?>(null) }
    var showTodoDialog by remember { mutableStateOf(false) }
    var editingTodo by remember { mutableStateOf<StudentTodoEntity?>(null) }
    var quickTodoText by remember { mutableStateOf("") }
    var todoFilter by remember { mutableIntStateOf(0) } // 0 = Timebox/Da fare, 1 = Brain Dump, 2 = Fatti

    val schoolSummary = remember(career, uiState.subjects, uiState.schoolGrades) {
        if (career.type.isSchool1To10) {
            SchoolPerformanceCalculator.computeSummary(career, uiState.subjects, uiState.schoolGrades)
        } else null
    }
    val uniSummary = remember(career, uiState.subjects, uiState.universityExams, uiState.partialExams) {
        if (career.type == CareerType.UNIVERSITA) {
            UniversityPerformanceCalculator.computeSummary(career, uiState.subjects, uiState.universityExams, uiState.partialExams)
        } else null
    }
    val schoolAttendance = remember(career, uiState.attendanceRecords, uiState.subjects) {
        if (career.type.isSchool1To10) {
            AttendanceCalculator.computeSchoolSummary(
                uiState.attendanceRecords,
                uiState.subjects,
                annualSchoolHours = career.annualSchoolHours,
                maxAbsencePercent = career.maxAbsencePercent,
                today = today
            )
        } else null
    }

    val todayLessons = remember(uiState.timetableSlots, isWeekA, today) {
        TimetableLogic.lessonsOn(today, uiState.timetableSlots, uiState.preferences.weekAReferenceMondayEpochDay)
    }

    val upcomingEvents = remember(uiState.agendaEvents, today) {
        uiState.agendaEvents.filter {
            !it.isCompleted && it.type != AgendaEventType.STUDIO && it.dateEpochDay in today.toEpochDay()..today.plusDays(14).toEpochDay()
        }.sortedWith(compareBy({ it.dateEpochDay }, { it.startMinuteOfDay ?: 0 }))
    }

    val studySessionsToday = remember(uiState.agendaEvents, today) {
        uiState.agendaEvents.filter { it.type == AgendaEventType.STUDIO && it.dateEpochDay == today.toEpochDay() && !it.isCompleted }
            .sortedBy { it.startMinuteOfDay ?: Int.MAX_VALUE }
    }

    val pendingConversions = remember(uiState.agendaEvents, today) {
        uiState.agendaEvents.filter {
            it.type.isGradable && it.dateEpochDay <= today.toEpochDay() && it.convertedGradeOrExamId == null
        }.sortedByDescending { it.dateEpochDay }
    }

    val overdueCount = remember(uiState.todos, uiState.agendaEvents, today) {
        val todayEp = today.toEpochDay()
        uiState.todos.count { !it.isCompleted && !it.isBrainDump && it.dueDateEpochDay != null && it.dueDateEpochDay < todayEp } +
            uiState.agendaEvents.count { !it.isCompleted && !it.type.isGradable && it.dateEpochDay < todayEp }
    }

    val brainDumpTodos = remember(uiState.todos) {
        uiState.todos.filter { !it.isCompleted && (it.isBrainDump || it.dueDateEpochDay == null) }
    }
    val timeboxTodos = remember(uiState.todos) {
        uiState.todos.filter { !it.isCompleted && !it.isBrainDump && it.dueDateEpochDay != null }
            .sortedWith(compareBy({ !it.isPinned }, { it.scheduledStartMinute ?: 9999 }, { it.dueDateEpochDay ?: Long.MAX_VALUE }))
    }
    val doneTodos = remember(uiState.todos) { uiState.todos.filter { it.isCompleted } }
    val visibleTodos = when (todoFilter) {
        1 -> brainDumpTodos
        2 -> doneTodos
        else -> timeboxTodos
    }
    val openTodoCount = brainDumpTodos.size + timeboxTodos.size
    val plannedMinutesToday = remember(timeboxTodos, studySessionsToday, today) {
        timeboxTodos.filter { it.dueDateEpochDay == today.toEpochDay() }.sumOf { it.estimatedMinutes } +
            studySessionsToday.sumOf { it.estimatedMinutes }
    }
    val dailyEnergy = remember(uiState.todos, uiState.agendaEvents, today) {
        StudyAnalyticsCalculator.computeDailyEnergy(uiState.todos, uiState.agendaEvents, today.toEpochDay())
    }
    val formattedDateTitle = remember(today) {
        today.format(DateTimeFormatter.ofPattern("EEEE d MMM", Locale.ITALIAN))
            .replaceFirstChar { it.uppercase(Locale.ITALIAN) }
    }

    val studentTip = remember(schoolSummary, upcomingEvents, today) {
        when {
            schoolSummary?.closestUpgradeHint != null -> schoolSummary.closestUpgradeHint
            upcomingEvents.any { it.type.isGradable } -> {
                val next = upcomingEvents.first { it.type.isGradable }
                val days = ChronoUnit.DAYS.between(today, LocalDate.ofEpochDay(next.dateEpochDay))
                val whenStr = when (days) {
                    0L -> "oggi"
                    1L -> "domani"
                    else -> "tra $days giorni"
                }
                "Prossima prova $whenStr: ${next.title}."
            }
            else -> null
        }
    }

    Scaffold(
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        contentColor = MaterialTheme.colorScheme.onBackground
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(start = 16.dp, top = 12.dp, end = 16.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CareerSwitcherChip(
                        careers = uiState.careers,
                        activeCareer = career,
                        onSelectCareer = { vm.selectCareer(it) },
                        onAddCareer = onOpenSettings,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = onOpenSettings,
                            modifier = Modifier
                                .tourTarget(TourTarget.SETTINGS)
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Settings,
                                contentDescription = "Impostazioni",
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
            }

            // Geofence "Sei a scuola" Smart Banner (Appscuola)
            if (uiState.preferences.isAtSchoolActive) {
                item {
                    val todaySummary = todayLessons.take(3).joinToString(" • ") {
                        "${formatMinutes(it.startMinuteOfDay)} ${subjectMap[it.subjectId]?.shortCode ?: "Lez"}"
                    }.ifBlank { "Nessuna lezione in orario oggi" }
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = if (isEditorial) visuals.paperCardColor else visuals.bentoBlueColor,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, if (isEditorial) visuals.cardBorderColor else Color.Transparent, RoundedCornerShape(18.dp))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                Icons.Default.LocationOn,
                                contentDescription = null,
                                tint = if (isEditorial) MaterialTheme.colorScheme.primary else Color(0xFFFDE68A)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    "Sei a ${uiState.preferences.schoolName}" + if (uiState.preferences.autoSilentAtSchool) " • Silenzioso" else "",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isEditorial) MaterialTheme.colorScheme.onSurface else Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    todaySummary,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (isEditorial) MaterialTheme.colorScheme.onSurfaceVariant else Color.White.copy(alpha = 0.88f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            TextButton(onClick = { vm.leaveSchoolMode(context) }) {
                                Text("Esci", color = if (isEditorial) MaterialTheme.colorScheme.primary else Color(0xFFFDE68A), fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            // Design B (Ellie Editorial) Date Heading + Organic Butter-Yellow Marker Underline
            if (isEditorial) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = formattedDateTitle,
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.CenterVertically)
                                    .drawBehind {
                                        val markerHeight = size.height * 0.38f
                                        drawRoundRect(
                                            color = visuals.highlightMarkerColor,
                                            topLeft = Offset(0f, size.height - markerHeight),
                                            size = Size(size.width, markerHeight),
                                            cornerRadius = CornerRadius(5.dp.toPx(), 5.dp.toPx())
                                        )
                                    }
                                    .padding(horizontal = 4.dp, vertical = 3.dp)
                            ) {
                                Text(
                                    text = plannedLabel(plannedMinutesToday),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = visuals.onHighlightMarkerColor
                                )
                            }
                            Surface(
                                color = visuals.paperCardColor,
                                shape = RoundedCornerShape(999.dp),
                                modifier = Modifier.align(Alignment.CenterVertically).border(1.dp, visuals.cardBorderColor, RoundedCornerShape(999.dp))
                            ) {
                                Text(
                                    text = dailyEnergy.badgeLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                )
                            }
                            HelpDot(HelpTopic.DAY_LOAD, Modifier.align(Alignment.CenterVertically))
                        }
                    }
                }
            }

            // Smart Replan Banner (Structured / Ellie) for overdue tasks
            if (overdueCount > 0) {
                item {
                    Surface(
                        color = if (isEditorial) visuals.paperCardColor else MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.72f),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, visuals.cardBorderColor, RoundedCornerShape(16.dp))
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            HelpText(
                                if (overdueCount == 1) "1 attività è rimasta indietro" else "$overdueCount attività sono rimaste indietro",
                                HelpTopic.REORGANIZE,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Button(
                                    onClick = { vm.replanOverdueItems(ReplanMode.SPREAD) },
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = if (isEditorial) visuals.inkPillColor else visuals.bentoBlueColor)
                                ) {
                                    Text("Riorganizza", style = MaterialTheme.typography.labelMedium)
                                }
                                OutlinedButton(
                                    onClick = { vm.replanOverdueItems(ReplanMode.NO_DATE) },
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    Text("Senza data", style = MaterialTheme.typography.labelMedium)
                                }
                                TextButton(onClick = { vm.replanOverdueItems(ReplanMode.MARK_DONE) }) {
                                    Text("Segna fatti", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }
                }
            }

            // Hero KPI Card — genuinely distinct between Design B (Editorial Paper) and Design C (Vivid Bento + Sparkline)
            item {
                val recentTrendValues = remember(uiState.schoolGrades, uiState.universityExams, career.type) {
                    if (career.type.isSchool1To10) {
                        uiState.schoolGrades.sortedBy { it.dateEpochDay }.takeLast(8).map { it.numericValue.toFloat() }
                    } else {
                        uiState.universityExams.filter { it.grade != null }.sortedBy { it.dateEpochDay ?: 0L }.takeLast(8).mapNotNull { it.grade?.toFloat() }
                    }
                }
                val heroBgModifier = if (isEditorial) {
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .border(1.dp, visuals.cardBorderColor, RoundedCornerShape(22.dp))
                } else {
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp))
                        .background(visuals.heroBrush)
                }
                val heroPrimaryText = if (isEditorial) MaterialTheme.colorScheme.onSurface else Color.White
                val heroMutedText = if (isEditorial) MaterialTheme.colorScheme.onSurfaceVariant else visuals.heroMutedColor
                val heroGaugeAccent = if (isEditorial) MaterialTheme.colorScheme.primary else Color(0xFF34D399)
                val heroGaugeTrack = if (isEditorial) visuals.cardBorderColor else Color.White.copy(alpha = 0.22f)
                val heroPillBg = if (isEditorial) visuals.paperCardColor else Color.White.copy(alpha = 0.16f)
                val heroPillBorder = if (isEditorial) visuals.cardBorderColor else Color.Transparent

                Box(
                    modifier = heroBgModifier
                        .pressScale(0.985f)
                        .clickable { onNavigateTab(3) }
                        .animateContentSize()
                        .padding(18.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        if (career.type.isSchool1To10 && schoolSummary != null) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                AnimatedCircularGauge(
                                    progress = ((schoolSummary.overallAverage ?: 0.0) / 10.0).toFloat(),
                                    centerLabel = formatAvg(schoolSummary.overallAverage),
                                    subLabel = "su 10",
                                    accentColor = heroGaugeAccent,
                                    trackColor = heroGaugeTrack,
                                    centerTextColor = heroPrimaryText,
                                    subTextColor = heroMutedText,
                                    sizeDp = 92,
                                    strokeDp = 8f
                                )
                                Column(verticalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.weight(1f)) {
                                    HelpText(
                                        "LA TUA MEDIA", HelpTopic.AVERAGE, modifier = Modifier.tourTarget(TourTarget.HELP),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = heroMutedText,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = if (schoolSummary.overallAverage == null) "Nessun voto ancora" else if (schoolSummary.insufficientSubjectsCount == 0) "Tutte sufficienti" else "${schoolSummary.insufficientSubjectsCount} da recuperare",
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = heroPrimaryText
                                    )
                                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        if (schoolSummary.gradedSubjectsCount > 0) Surface(
                                            color = heroPillBg,
                                            shape = RoundedCornerShape(999.dp),
                                            modifier = Modifier.border(if (isEditorial) 1.dp else 0.dp, heroPillBorder, RoundedCornerShape(999.dp))
                                        ) {
                                            Text(
                                                "${schoolSummary.targetsReachedCount}/${schoolSummary.gradedSubjectsCount} obiettivi",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = heroPrimaryText,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                            )
                                        }
                                        schoolSummary.creditEstimate?.let {
                                            Surface(
                                                color = heroPillBg,
                                                shape = RoundedCornerShape(999.dp),
                                                modifier = Modifier.border(if (isEditorial) 1.dp else 0.dp, heroPillBorder, RoundedCornerShape(999.dp))
                                            ) {
                                                Text(
                                                    "Crediti ${it.minCredits}–${it.maxCredits}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = heroPrimaryText,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                                )
                                            }
                                        }
                                    }
                                    if (!isEditorial && recentTrendValues.size >= 2) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Canvas(modifier = Modifier.weight(1f).height(26.dp)) {
                                                val minV = (recentTrendValues.minOrNull() ?: 4f) - 0.5f
                                                val maxV = (recentTrendValues.maxOrNull() ?: 10f) + 0.5f
                                                val range = (maxV - minV).coerceAtLeast(1f)
                                                val stepX = size.width / (recentTrendValues.size - 1).coerceAtLeast(1)
                                                val path = Path()
                                                recentTrendValues.forEachIndexed { i, v ->
                                                    val x = i * stepX
                                                    val y = size.height - ((v - minV) / range) * size.height
                                                    if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                                                }
                                                drawPath(
                                                    path = path,
                                                    color = Color(0xFF34D399),
                                                    style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                                                )
                                                val lastX = (recentTrendValues.size - 1) * stepX
                                                val lastY = size.height - ((recentTrendValues.last() - minV) / range) * size.height
                                                drawCircle(color = Color.White, radius = 4.dp.toPx(), center = Offset(lastX, lastY))
                                                drawCircle(color = Color(0xFF10B981), radius = 2.5.dp.toPx(), center = Offset(lastX, lastY))
                                            }
                                            Text(
                                                "ultimi ${recentTrendValues.size}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color.White.copy(alpha = 0.78f)
                                            )
                                        }
                                    }
                                }
                            }
                        } else if (uniSummary != null) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                AnimatedCircularGauge(
                                    progress = ((uniSummary.weightedAverage ?: 0.0) / 30.0).toFloat(),
                                    centerLabel = formatAvg(uniSummary.weightedAverage),
                                    subLabel = "su 30",
                                    accentColor = heroGaugeAccent,
                                    trackColor = heroGaugeTrack,
                                    centerTextColor = heroPrimaryText,
                                    subTextColor = heroMutedText,
                                    sizeDp = 92,
                                    strokeDp = 8f
                                )
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.weight(1f)) {
                                    HelpText(
                                        "LA TUA MEDIA", HelpTopic.UNI_AVERAGE,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = heroMutedText,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = "Laurea ${uniSummary.projectedDegreeGrade?.let { String.format(Locale.ITALY, "%.1f/110", it) } ?: "—"}",
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = heroPrimaryText
                                    )
                                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Surface(
                                            color = heroPillBg,
                                            shape = RoundedCornerShape(999.dp),
                                            modifier = Modifier.border(if (isEditorial) 1.dp else 0.dp, heroPillBorder, RoundedCornerShape(999.dp))
                                        ) {
                                            Text(
                                                "${uniSummary.earnedCfu}/${career.totalTargetCfu} CFU",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = heroPrimaryText,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                            )
                                        }
                                        if (uniSummary.lodeCount > 0) {
                                            Surface(
                                                color = heroPillBg,
                                                shape = RoundedCornerShape(999.dp),
                                                modifier = Modifier.border(if (isEditorial) 1.dp else 0.dp, heroPillBorder, RoundedCornerShape(999.dp))
                                            ) {
                                                Text(
                                                    if (uniSummary.lodeCount == 1) "1 lode" else "${uniSummary.lodeCount} lodi",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = heroPrimaryText,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        if (isEditorial) {
                            HorizontalDivider(color = visuals.cardBorderColor)
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Button(
                                onClick = { showAddGradeDialog = true },
                                enabled = uiState.subjects.isNotEmpty(),
                                modifier = Modifier.tourTarget(TourTarget.ADD_GRADE).weight(1.15f),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                                colors = if (isEditorial) {
                                    ButtonDefaults.buttonColors(
                                        containerColor = visuals.inkPillColor,
                                        contentColor = visuals.onInkPillColor
                                    )
                                } else {
                                    ButtonDefaults.buttonColors(
                                        containerColor = Color.White,
                                        contentColor = visuals.bentoBlueColor
                                    )
                                }
                            ) {
                                Icon(Icons.Default.Grade, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(5.dp))
                                Text(if (career.type.isSchool1To10) "Voto" else "Esame", maxLines = 1, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(
                                onClick = { showAddEventDialog = true },
                                modifier = Modifier.weight(1.15f),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = heroPrimaryText),
                                border = androidx.compose.foundation.BorderStroke(
                                    1.dp,
                                    if (isEditorial) visuals.cardBorderColor else Color.White.copy(alpha = 0.55f)
                                )
                            ) {
                                Icon(Icons.Default.CalendarToday, contentDescription = null, modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(5.dp))
                                Text("Impegno", maxLines = 1, style = MaterialTheme.typography.labelLarge)
                            }
                            OutlinedButton(
                                onClick = { showStudyPlanDialog = true },
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = heroPrimaryText),
                                border = androidx.compose.foundation.BorderStroke(
                                    1.dp,
                                    if (isEditorial) visuals.cardBorderColor else Color.White.copy(alpha = 0.55f)
                                )
                            ) {
                                Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(5.dp))
                                Text("Piano", maxLines = 1, style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }
            }

            // Practical Student Insight Tip
            if (studentTip != null) {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, visuals.cardBorderColor, RoundedCornerShape(14.dp))
                            .clickable { onNavigateTab(3) }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Default.Lightbulb, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                            Text(studentTip, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurface)
                        }
                    }
                }
            }

            if (studySessionsToday.isNotEmpty()) {
                item(key = "study-today") {
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        modifier = Modifier.fillMaxWidth().border(1.dp, visuals.cardBorderColor, RoundedCornerShape(20.dp))
                    ) {
                        Column(Modifier.padding(start = 6.dp, end = 14.dp, top = 14.dp, bottom = 10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            HelpText("Da studiare oggi", HelpTopic.STUDY_PLAN, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 10.dp))
                            studySessionsToday.forEach { ev ->
                                StudySessionRow(
                                    event = ev,
                                    subject = subjectMap[ev.subjectId],
                                    onDone = { vm.toggleEventCompleted(ev) },
                                    onStart = { vm.startFocusSession(
                                        context = context,
                                        title = ev.title,
                                        subjectId = ev.subjectId,
                                        minutes = ev.estimatedMinutes.coerceIn(5, 120),
                                        linkedEventId = ev.id,
                                        openFullScreen = true
                                    ) },
                                    onOpen = { editingEvent = ev }
                                )
                            }
                        }
                    }
                }
            }

            // Student To-Do & Quick Notes Widget
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, visuals.cardBorderColor, RoundedCornerShape(20.dp))
                        .animateContentSize()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                HelpText(
                                    "Da fare", HelpTopic.TODOS,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    if (openTodoCount == 0) (if (doneTodos.isEmpty()) "Ancora niente" else "Tutto fatto!") else if (openTodoCount == 1) "1 cosa in sospeso" else "$openTodoCount cose in sospeso",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            TextButton(onClick = { editingTodo = null; showTodoDialog = true }) {
                                Text("Nuova")
                            }
                        }

                        // Quick inline add (saves directly to Brain Dump when Brain Dump tab active!)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(
                                value = quickTodoText,
                                onValueChange = { quickTodoText = it },
                                placeholder = {
                                    Text(
                                        if (todoFilter == 1) "Scrivi un'idea, senza data…" else "Cosa devi fare?",
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            Button(
                                enabled = quickTodoText.isNotBlank(),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (isEditorial) visuals.inkPillColor else visuals.bentoBlueColor,
                                    contentColor = if (isEditorial) visuals.onInkPillColor else Color.White
                                ),
                                onClick = {
                                    val saveInDump = todoFilter == 1
                                    vm.saveTodo(
                                        StudentTodoEntity(
                                            id = UUID.randomUUID().toString(),
                                            careerId = career.id,
                                            title = quickTodoText.trim(),
                                            dueDateEpochDay = if (saveInDump) null else today.toEpochDay(),
                                            isBrainDump = saveInDump,
                                            priority = 1,
                                            estimatedMinutes = 30
                                        )
                                    )
                                    quickTodoText = ""
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                },
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp)
                            ) {
                                Icon(Icons.Default.Add, contentDescription = "Aggiungi appunto")
                            }
                        }

                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            FilterChip(
                                selected = todoFilter == 0,
                                onClick = { todoFilter = 0 },
                                label = { Text("In programma (${timeboxTodos.size})") }
                            )
                            FilterChip(
                                selected = todoFilter == 1,
                                onClick = { todoFilter = 1 },
                                label = { Text("Idee (${brainDumpTodos.size})") }
                            )
                            FilterChip(
                                selected = todoFilter == 2,
                                onClick = { todoFilter = 2 },
                                label = { Text("Fatti (${doneTodos.size})") }
                            )
                        }

                        if (visibleTodos.isEmpty()) {
                            Text(
                                text = when (todoFilter) {
                                    1 -> "Qui finiscono le idee e le cose senza una data."
                                    2 -> "Nessuna attività completata."
                                    else -> "Niente in programma. Scrivi qui sopra la prima cosa da fare."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            visibleTodos.take(8).forEachIndexed { idx, todo ->
                                if (idx > 0) HorizontalDivider(color = visuals.cardBorderColor)
                                val sub = subjectMap[todo.subjectId]
                                val checkTint by animateColorAsState(
                                    targetValue = if (todo.isCompleted) visuals.successColor else MaterialTheme.colorScheme.onSurfaceVariant,
                                    label = "todoCheckColor"
                                )
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { editingTodo = todo; showTodoDialog = true }
                                        .padding(vertical = 6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        IconButton(
                                            onClick = {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                vm.toggleTodoCompleted(todo)
                                            },
                                            modifier = Modifier.size(30.dp)
                                        ) {
                                            Icon(
                                                imageVector = if (todo.isCompleted) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                                                contentDescription = "Segna completato",
                                                tint = checkTint,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Text(
                                                text = todo.title,
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.Medium,
                                                textDecoration = if (todo.isCompleted) TextDecoration.LineThrough else null,
                                                color = if (todo.isCompleted) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            val metaParts = buildList {
                                                todo.scheduledStartMinute?.let { add(formatMinutes(it)) }
                                                sub?.let { add(it.shortCode) }
                                                todo.dueDateEpochDay?.let { add(formatDayMonth(it)) }
                                                if (todo.priority == 2) add("Alta")
                                            }
                                            if (metaParts.isNotEmpty() || todo.notes.isNotBlank()) {
                                                Text(
                                                    text = (metaParts + listOfNotNull(todo.notes.takeIf { it.isNotBlank() })).joinToString(" • "),
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                        MonoDurationPill(todo.estimatedMinutes)
                                    }
                                val subtasks = remember(todo.subtasksText) {
                                    StudyAnalyticsCalculator.parseSubtasks(todo.subtasksText)
                                }
                                var subtasksExpanded by remember(todo.id) { mutableStateOf(false) }
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(start = 34.dp),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        EnergyBadge(todo.energyLevel)
                                        if (subtasks.isNotEmpty()) {
                                            val doneCount = subtasks.count { it.first }
                                            Surface(
                                                shape = RoundedCornerShape(999.dp),
                                                color = if (doneCount == subtasks.size) visuals.successContainer else visuals.paperCardColor,
                                                modifier = Modifier
                                                    .border(
                                                        1.dp,
                                                        if (doneCount == subtasks.size) visuals.successColor.copy(alpha = 0.45f) else visuals.cardBorderColor,
                                                        RoundedCornerShape(999.dp)
                                                    )
                                                    .clip(RoundedCornerShape(999.dp))
                                                    .clickable { subtasksExpanded = !subtasksExpanded }
                                            ) {
                                                Text(
                                                    text = "✓ $doneCount/${subtasks.size}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = if (doneCount == subtasks.size) visuals.successColor else MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                        Spacer(Modifier.weight(1f))
                                        if (!todo.isCompleted) {
                                            Surface(
                                                shape = RoundedCornerShape(999.dp),
                                                color = if (isEditorial) visuals.inkPillColor else visuals.bentoBlueColor,
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(999.dp))
                                                    .clickable {
                                                        vm.startFocusSession(
                                                            context = context,
                                                            title = todo.title,
                                                            subjectId = todo.subjectId,
                                                            minutes = todo.estimatedMinutes.coerceIn(5, 120),
                                                            linkedTodoId = todo.id,
                                                            openFullScreen = true
                                                        )
                                                    }
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                                ) {
                                                    Icon(Icons.Default.PlayArrow, contentDescription = "Focus", tint = if (isEditorial) visuals.onInkPillColor else Color.White, modifier = Modifier.size(12.dp))
                                                    Text("Focus", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = if (isEditorial) visuals.onInkPillColor else Color.White)
                                                }
                                            }
                                            if (todo.isBrainDump || todo.dueDateEpochDay == null) {
                                                IconButton(
                                                    onClick = { vm.moveTodoToToday(todo) },
                                                    modifier = Modifier.size(26.dp)
                                                ) {
                                                    Icon(Icons.Default.Schedule, contentDescription = "Fai oggi", modifier = Modifier.size(15.dp), tint = MaterialTheme.colorScheme.primary)
                                                }
                                            }
                                        }
                                        IconButton(
                                            onClick = { vm.toggleTodoPinned(todo) },
                                            modifier = Modifier.size(26.dp)
                                        ) {
                                            Icon(
                                                Icons.Default.PushPin,
                                                contentDescription = "Fissa",
                                                tint = if (todo.isPinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                                                modifier = Modifier.size(15.dp)
                                            )
                                        }
                                        IconButton(
                                            onClick = { vm.deleteTodo(todo.id) },
                                            modifier = Modifier.size(26.dp)
                                        ) {
                                            Icon(Icons.Default.Delete, contentDescription = "Elimina", modifier = Modifier.size(15.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                    if (subtasksExpanded && subtasks.isNotEmpty()) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(start = 34.dp, top = 4.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(visuals.paperCardColor)
                                                .border(1.dp, visuals.cardBorderColor, RoundedCornerShape(10.dp))
                                                .padding(horizontal = 8.dp, vertical = 6.dp),
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            subtasks.forEachIndexed { sIdx, (isDone, title) ->
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .clip(RoundedCornerShape(6.dp))
                                                        .clickable { vm.toggleTodoSubtask(todo, sIdx) }
                                                        .padding(vertical = 2.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = if (isDone) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                                                        contentDescription = null,
                                                        tint = if (isDone) visuals.successColor else MaterialTheme.colorScheme.onSurfaceVariant,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                    Text(
                                                        text = title,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        textDecoration = if (isDone) TextDecoration.LineThrough else null,
                                                        color = if (isDone) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Past events waiting to be converted into grades
            if (pendingConversions.isNotEmpty()) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Default.EventAvailable, contentDescription = null, tint = MaterialTheme.colorScheme.onTertiaryContainer)
                                Text("Com'è andata?", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onTertiaryContainer)
                            }
                            pendingConversions.take(2).forEach { ev ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(ev.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text("${formatDayMonth(ev.dateEpochDay)} • ${subjectMap[ev.subjectId]?.name ?: ev.type.labelIt}", style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                    Button(onClick = { eventToConvert = ev }) {
                                        Text("Voto", maxLines = 1)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Attendance warning banner (School)
            if (schoolAttendance != null && (schoolAttendance.unjustifiedCount > 0 || schoolAttendance.subjectsNearLimit.isNotEmpty())) {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.78f),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .pressScale(0.985f)
                            .clickable { onNavigateTab(2) }
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Default.WarningAmber, contentDescription = null, tint = MaterialTheme.colorScheme.onErrorContainer)
                            Text(
                                text = buildString {
                                    if (schoolAttendance.unjustifiedCount > 0) append(if (schoolAttendance.unjustifiedCount == 1) "1 assenza o ritardo da giustificare" else "${schoolAttendance.unjustifiedCount} assenze o ritardi da giustificare")
                                    if (schoolAttendance.subjectsNearLimit.isNotEmpty()) {
                                        if (isNotEmpty()) append(" • ")
                                        append("Soglia vicina in ${schoolAttendance.subjectsNearLimit.joinToString { it.shortCode }}")
                                    }
                                },
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }
                }
            }

            // Today's lessons
            item {
                SectionHeader(
                    title = "Lezioni di oggi",
                    help = HelpTopic.TIMETABLE,
                    actionLabel = "Orario",
                    onActionClick = { onNavigateTab(1) }
                )
            }
            if (todayLessons.isEmpty()) {
                item {
                    EmptyStateCard("Giornata libera!", "Oggi non hai lezioni in orario.")
                }
            } else {
                items(todayLessons, key = { it.id }) { slot ->
                    val sub = subjectMap[slot.subjectId]
                    val isNow = nowMinutes in slot.startMinuteOfDay..slot.endMinuteOfDay
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (isNow) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surface
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .animateItem()
                            .border(1.dp, visuals.cardBorderColor, RoundedCornerShape(16.dp))
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(50.dp)) {
                                Text(formatMinutes(slot.startMinuteOfDay), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                Text(formatMinutes(slot.endMinuteOfDay), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            SubjectDot(parseHexColor(sub?.colorHex ?: "#3344A8"), sizeDp = 10)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(sub?.name ?: "Lezione", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                val details = listOf(slot.room, slot.building, sub?.teacherName.orEmpty()).filter { it.isNotBlank() }.joinToString(" • ")
                                if (details.isNotBlank()) Text(details, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            if (isNow) {
                                Surface(color = MaterialTheme.colorScheme.secondary, shape = RoundedCornerShape(999.dp)) {
                                    Text("ORA", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSecondary, modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp))
                                }
                            }
                        }
                    }
                }
            }

            // Upcoming events with countdown badges (tap to edit!)
            item {
                SectionHeader(
                    title = "Prossimi impegni",
                    help = HelpTopic.AGENDA,
                    actionLabel = "Agenda",
                    onActionClick = { onNavigateTab(1) }
                )
            }
            if (upcomingEvents.isEmpty()) {
                item {
                    EmptyStateCard("Tutto tranquillo", "Nessuna verifica, interrogazione o esame nei prossimi 14 giorni.")
                }
            } else {
                items(upcomingEvents.take(6), key = { it.id }) { ev ->
                    val sub = subjectMap[ev.subjectId]
                    val daysUntil = ChronoUnit.DAYS.between(today, LocalDate.ofEpochDay(ev.dateEpochDay))
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        modifier = Modifier
                            .fillMaxWidth()
                            .animateItem()
                            .border(1.dp, visuals.cardBorderColor, RoundedCornerShape(16.dp))
                            .pressScale(0.985f)
                            .clickable { editingEvent = ev }
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            SubjectDot(parseHexColor(sub?.colorHex ?: "#0E7A70"), sizeDp = 12)
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(ev.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    "${formatDayMonth(ev.dateEpochDay)} • ${ev.type.labelIt}" + (sub?.let { " • ${it.shortCode}" } ?: ""),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            CountdownBadge(daysUntil = daysUntil)
                            if (ev.type.isGradable) {
                                OutlinedButton(
                                    onClick = { eventToConvert = ev },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                                ) {
                                    Text("Voto", maxLines = 1)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddGradeDialog && uiState.subjects.isNotEmpty()) {
        if (career.type.isSchool1To10) {
            AddSchoolGradeDialog(
                career = career,
                subjects = uiState.subjects,
                periods = uiState.periods,
                onDismiss = { showAddGradeDialog = false },
                onSave = { subjectId, periodId, numeric, label, category, weight, countsInAvg, dateEpochDay, topic, notes ->
                    vm.saveSchoolGrade(
                        SchoolGradeEntity(
                            id = UUID.randomUUID().toString(),
                            careerId = career.id,
                            subjectId = subjectId,
                            periodId = periodId,
                            numericValue = numeric,
                            displayLabel = label,
                            category = category,
                            weightPercent = weight,
                            countsInAverage = countsInAvg,
                            dateEpochDay = dateEpochDay,
                            topic = topic,
                            notes = notes
                        ),
                        isEdit = false
                    )
                    showAddGradeDialog = false
                }
            )
        } else {
            AddUniversityExamDialog(
                subjects = uiState.subjects,
                periods = uiState.periods,
                onDismiss = { showAddGradeDialog = false },
                onSave = { exam ->
                    vm.saveUniversityExam(exam, isEdit = false)
                    showAddGradeDialog = false
                }
            )
        }
    }

    if (showAddEventDialog || editingEvent != null) {
        AddAgendaEventDialog(
            careerId = career.id,
            isUniversity = career.type == com.valutami.app.data.local.entities.CareerType.UNIVERSITA,
            subjects = uiState.subjects,
            agendas = uiState.agendas,
            existing = editingEvent,
            defaultReminderOffsetsCsv = uiState.preferences.defaultEventRemindersCsv,
            onDismiss = { showAddEventDialog = false; editingEvent = null },
            onSave = { ev ->
                vm.saveAgendaEvent(ev, isEdit = editingEvent != null)
                showAddEventDialog = false
                editingEvent = null
            }
        )
    }

    if (showTodoDialog) {
        AddEditTodoDialog(
            careerId = career.id,
            subjects = uiState.subjects,
            existing = editingTodo,
            onDismiss = { showTodoDialog = false; editingTodo = null },
            onDelete = editingTodo?.let { target ->
                {
                    vm.deleteTodo(target.id)
                    showTodoDialog = false
                    editingTodo = null
                }
            },
            onSave = { todo ->
                vm.saveTodo(todo, isEdit = editingTodo != null)
                showTodoDialog = false
                editingTodo = null
            }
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
                vm.applyStudyPlan(career, choice)
            }
        )
    }

    eventToConvert?.let { ev ->
        if (career.type.isSchool1To10 && uiState.subjects.isNotEmpty()) {
            AddSchoolGradeDialog(
                career = career,
                subjects = uiState.subjects,
                periods = uiState.periods,
                initialSubjectId = ev.subjectId,
                initialTopic = ev.title,
                initialCategory = when (ev.type) {
                    AgendaEventType.INTERROGAZIONE -> GradeCategory.ORALE
                    AgendaEventType.PRATICO -> GradeCategory.PRATICO
                    else -> GradeCategory.SCRITTO
                },
                initialDateEpochDay = ev.dateEpochDay,
                titleText = "Che voto hai preso?",
                onSaveEstimate = { subjectId, periodId, value, label, category ->
                    vm.saveEstimatedGrade(ev, subjectId, periodId, value, label, category)
                    eventToConvert = null
                },
                onDismiss = { eventToConvert = null },
                onSave = { subjectId, periodId, numeric, label, category, weight, countsInAvg, _, _, notes ->
                    vm.convertEventToSchoolGrade(ev, subjectId, periodId, numeric, label, category, weight, countsInAvg, notes)
                    eventToConvert = null
                }
            )
        } else if (uiState.subjects.isNotEmpty()) {
            AddUniversityExamDialog(
                subjects = uiState.subjects,
                periods = uiState.periods,
                initialSubjectId = ev.subjectId,
                titleText = "Verbalizza esame",
                onDismiss = { eventToConvert = null },
                onSave = { exam ->
                    val sub = uiState.subjects.firstOrNull { it.id == exam.subjectId }
                    if (sub != null) {
                        vm.convertEventToUniversityExam(ev, sub, exam.periodId, exam.grade, exam.isLode, exam.isIdoneita, exam.countsInAverage, exam.notes)
                    }
                    eventToConvert = null
                }
            )
        }
    }
}

private fun plannedLabel(minutes: Int): String = when {
    minutes <= 0 -> "Niente in programma"
    minutes < 60 -> "$minutes minuti in programma"
    minutes % 60 == 0 -> if (minutes == 60) "1 ora in programma" else "${minutes / 60} ore in programma"
    else -> "${minutes / 60} h ${minutes % 60} min in programma"
}
