package com.valutami.app.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import com.valutami.app.data.local.entities.AttendanceRecordEntity
import com.valutami.app.data.local.entities.AttendanceType
import com.valutami.app.data.local.entities.CareerType
import com.valutami.app.data.local.entities.DesignStyle
import com.valutami.app.data.local.entities.ExamStatus
import com.valutami.app.data.local.entities.PartialExamEntity
import com.valutami.app.data.local.entities.SchoolGradeEntity
import com.valutami.app.data.local.entities.SubjectEntity
import com.valutami.app.domain.calculator.AttendanceCalculator
import com.valutami.app.domain.calculator.SchoolPerformanceCalculator
import com.valutami.app.domain.calculator.StudyAnalyticsCalculator
import com.valutami.app.domain.calculator.UniversityPerformanceCalculator
import com.valutami.app.system.BiometricLockManager
import com.valutami.app.ui.ValutaMiUiState
import com.valutami.app.ui.ValutaMiViewModel
import com.valutami.app.ui.components.AnimatedCircularGauge
import com.valutami.app.ui.components.EmptyStateCard
import com.valutami.app.ui.components.GradeBadge
import com.valutami.app.ui.components.SubjectDot
import com.valutami.app.ui.components.TargetReachedPill
import com.valutami.app.ui.components.formatAvg
import com.valutami.app.ui.components.formatShortDate
import com.valutami.app.ui.components.friendlyDate
import com.valutami.app.ui.components.pressScale
import com.valutami.app.ui.theme.JetBrainsMonoFontFamily
import com.valutami.app.ui.theme.LocalValutaMiVisuals
import com.valutami.app.ui.theme.SubjectColorPalette
import com.valutami.app.ui.theme.parseHexColor
import java.time.LocalDate
import java.util.Locale
import java.util.UUID

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CareerSubjectsScreen(
    uiState: ValutaMiUiState,
    vm: ValutaMiViewModel,
    activity: FragmentActivity? = null
) {
    val career = uiState.activeCareer ?: return
    val visuals = LocalValutaMiVisuals.current
    val isEditorial = visuals.designStyle == DesignStyle.ELLIE_EDITORIAL
    var selectedSubjectId by remember { mutableStateOf<String?>(null) }
    var sectionMode by remember { mutableIntStateOf(0) } // 0 = Materie, 1 = Assenze/Frequenza
    var selectedPeriodId by remember { mutableStateOf<String?>(null) }
    var showAddSubject by remember { mutableStateOf(false) }
    var showAddAttendance by remember { mutableStateOf(false) }
    var pagellaTargetSubject by remember { mutableStateOf<SubjectEntity?>(null) }
    var showAbsenceBudgetDialog by remember { mutableStateOf(false) }
    val activeTermIndex = remember(selectedPeriodId, uiState.periods) {
        if (uiState.periods.indexOfFirst { it.id == selectedPeriodId } == 1) 2 else 1
    }

    val selectedSubject = uiState.subjects.firstOrNull { it.id == selectedSubjectId }
    AnimatedContent(
        targetState = selectedSubject,
        transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(150)) },
        label = "subjectMasterDetail"
    ) { activeSub ->
        if (activeSub != null) {
            SubjectDetailView(
                activity = activity,
                subject = activeSub,
                uiState = uiState,
                vm = vm,
                onBack = { selectedSubjectId = null }
            )
        } else {
            Scaffold(
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                containerColor = Color.Transparent,
                contentColor = MaterialTheme.colorScheme.onBackground,
                floatingActionButton = {
                    FloatingActionButton(
                        onClick = { if (sectionMode == 0) showAddSubject = true else showAddAttendance = true },
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "Aggiungi")
                    }
                }
            ) { padding ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding)
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (career.type.isSchool1To10) "Materie e Voti" else "Corsi ed Esami",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(Modifier.width(8.dp))
                        OutlinedButton(onClick = { showAddSubject = true }) {
                            Text(if (career.type.isSchool1To10) "+ Materia" else "+ Corso", maxLines = 1)
                        }
                    }

                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        val labels = listOf(if (career.type.isSchool1To10) "Materie" else "Corsi", "Assenze")
                        labels.forEachIndexed { idx, label ->
                            SegmentedButton(
                                selected = sectionMode == idx,
                                onClick = { sectionMode = idx },
                                shape = SegmentedButtonDefaults.itemShape(idx, labels.size)
                            ) { Text(label, maxLines = 1, softWrap = false) }
                        }
                    }

            androidx.compose.animation.AnimatedContent(
                targetState = sectionMode,
                transitionSpec = {
                    val fwd = targetState > initialState
                    (androidx.compose.animation.fadeIn(tween(200)) + androidx.compose.animation.slideInHorizontally(tween(220)) { if (fwd) it / 12 else -it / 12 }) togetherWith
                        androidx.compose.animation.fadeOut(tween(140))
                },
                label = "subjectsTabSwitch",
                modifier = Modifier.weight(1f)
            ) { activeSection ->
                Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (activeSection == 0) {
                if (uiState.periods.isNotEmpty()) {
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(selected = selectedPeriodId == null, onClick = { selectedPeriodId = null }, label = { Text("Tutti", maxLines = 1) })
                        uiState.periods.forEach { p ->
                            FilterChip(selected = selectedPeriodId == p.id, onClick = { selectedPeriodId = p.id }, label = { Text(p.name, maxLines = 1) })
                        }
                    }
                }

                val filteredSubjects = if (career.type == CareerType.UNIVERSITA && selectedPeriodId != null) {
                    uiState.subjects.filter { it.periodId == selectedPeriodId }
                } else uiState.subjects

                if (filteredSubjects.isEmpty()) {
                    EmptyStateCard("Nessuna materia", "Tocca + per aggiungere la tua prima materia o insegnamento.")
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(bottom = 112.dp)
                    ) {
                        items(filteredSubjects, key = { it.id }) { sub ->
                            if (career.type.isSchool1To10) {
                                val stats = SchoolPerformanceCalculator.computeSubjectStats(career, sub, uiState.schoolGrades, selectedPeriodId)
                                val avg = stats.overallAverage
                                Card(
                                    shape = RoundedCornerShape(18.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .animateItem()
                                        .border(1.dp, visuals.cardBorderColor, RoundedCornerShape(18.dp))
                                        .pressScale(0.985f)
                                        .clickable { selectedSubjectId = sub.id }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        SubjectDot(parseHexColor(sub.colorHex), 14)
                                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                Text(
                                                    sub.name,
                                                    style = MaterialTheme.typography.titleMedium,
                                                    fontWeight = FontWeight.SemiBold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f, fill = false)
                                                )
                                                if (stats.isTargetReached) {
                                                    TargetReachedPill(text = "Obiettivo")
                                                }
                                            }
                                            val subBreakdown = buildList {
                                                stats.writtenAverage?.let { add("Scritto ${formatAvg(it)}") }
                                                stats.oralAverage?.let { add("Orale ${formatAvg(it)}") }
                                                if (isEmpty()) add(if (stats.gradeCount == 0) "Ancora nessun voto" else if (stats.gradeCount == 1) "1 voto" else "${stats.gradeCount} voti")
                                            }.joinToString(" • ")
                                            Text(
                                                subBreakdown,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            LinearProgressIndicator(
                                                progress = { ((avg ?: 0.0) / 10.0).toFloat().coerceIn(0f, 1f) },
                                                color = if (stats.isTargetReached) visuals.successColor else parseHexColor(sub.colorHex),
                                                modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(999.dp))
                                            )
                                        }
                                        val officialOverride = if (activeTermIndex == 2) sub.officialReportCardTerm2 else sub.officialReportCardTerm1
                                        val pagellaGrade = avg?.let { StudyAnalyticsCalculator.resolvePagellaGrade(it, officialOverride) } ?: officialOverride
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                            // Media Esatta badge (harmonized for Light & Dark mode)
                                            val mediaBg = when {
                                                isEditorial -> MaterialTheme.colorScheme.surfaceVariant
                                                avg == null -> MaterialTheme.colorScheme.surfaceVariant
                                                visuals.isDark && avg >= 7.0 -> Color(0xFF064E3B)
                                                visuals.isDark && avg >= career.passingGrade -> Color(0xFF451A03)
                                                visuals.isDark -> Color(0xFF450A0A)
                                                avg >= 7.0 -> Color(0xFFD1FAE5)
                                                avg >= career.passingGrade -> Color(0xFFFEF3C7)
                                                else -> Color(0xFFFEE2E2)
                                            }
                                            val mediaLabelFg = when {
                                                isEditorial || avg == null -> MaterialTheme.colorScheme.onSurfaceVariant
                                                visuals.isDark -> Color.White.copy(alpha = 0.74f)
                                                else -> Color(0xFF334155)
                                            }
                                            val mediaValueFg = when {
                                                isEditorial -> MaterialTheme.colorScheme.onSurface
                                                avg == null -> MaterialTheme.colorScheme.onSurfaceVariant
                                                visuals.isDark && avg >= 7.0 -> Color(0xFF6EE7B7)
                                                visuals.isDark && avg >= career.passingGrade -> Color(0xFFFCD34D)
                                                visuals.isDark -> Color(0xFFFCA5A5)
                                                avg >= 7.0 -> Color(0xFF065F46)
                                                avg >= career.passingGrade -> Color(0xFF92400E)
                                                else -> Color(0xFF991B1B)
                                            }
                                            Surface(
                                                shape = RoundedCornerShape(10.dp),
                                                color = mediaBg
                                            ) {
                                                Column(
                                                    horizontalAlignment = Alignment.CenterHorizontally,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                                                ) {
                                                    Text("Media", style = MaterialTheme.typography.labelSmall, color = mediaLabelFg)
                                                    Text(
                                                        formatAvg(avg),
                                                        fontFamily = if (isEditorial) JetBrainsMonoFontFamily else null,
                                                        style = MaterialTheme.typography.titleSmall,
                                                        fontWeight = FontWeight.Bold,
                                                        color = mediaValueFg
                                                    )
                                                }
                                            }
                                            // Tappable Pagella Ufficiale badge
                                            Surface(
                                                shape = RoundedCornerShape(10.dp),
                                                color = when {
                                                    isEditorial -> visuals.inkPillColor
                                                    pagellaGrade == null -> MaterialTheme.colorScheme.surfaceVariant
                                                    pagellaGrade >= 7 -> Color(0xFF059669)
                                                    pagellaGrade >= career.passingGrade -> Color(0xFFD97706)
                                                    else -> Color(0xFFDC2626)
                                                },
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .clickable { pagellaTargetSubject = sub }
                                            ) {
                                                Column(
                                                    horizontalAlignment = Alignment.CenterHorizontally,
                                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                                                ) {
                                                    Text(
                                                        if (officialOverride != null) "Pagella*" else "Pagella",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = if (isEditorial) visuals.onInkPillColor.copy(alpha = 0.8f) else if (pagellaGrade != null) Color.White.copy(alpha = 0.88f) else MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                    Text(
                                                        pagellaGrade?.toString() ?: "—",
                                                        fontFamily = if (isEditorial) JetBrainsMonoFontFamily else null,
                                                        style = MaterialTheme.typography.titleSmall,
                                                        fontWeight = FontWeight.Bold,
                                                        color = if (isEditorial) visuals.onInkPillColor else if (pagellaGrade != null) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            } else {
                                val exam = uiState.universityExams.firstOrNull { it.subjectId == sub.id }
                                val partials = if (exam != null) uiState.partialExams.filter { it.examId == exam.id } else emptyList()
                                val proposal = UniversityPerformanceCalculator.computePartialProposal(partials)
                                val badgeLabel = when {
                                    exam == null -> "Da fare"
                                    exam.status == ExamStatus.PIANIFICATO -> "Pian."
                                    exam.status == ExamStatus.IN_CORSO_PARZIALI -> proposal.roundedGrade?.let { "~$it" } ?: "Parz."
                                    exam.isIdoneita -> "Idoneo"
                                    exam.grade != null && exam.isLode -> "${exam.grade}L"
                                    exam.grade != null -> exam.grade.toString()
                                    else -> "—"
                                }
                                val targetHit = exam?.status == ExamStatus.SUPERATO && !exam.isIdoneita && exam.grade != null && (if (exam.isLode) career.lodeValue else exam.grade.toDouble()) >= sub.targetGrade
                                Card(
                                    shape = RoundedCornerShape(18.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .animateItem()
                                        .border(1.dp, visuals.cardBorderColor, RoundedCornerShape(18.dp))
                                        .pressScale(0.985f)
                                        .clickable { selectedSubjectId = sub.id }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        SubjectDot(parseHexColor(sub.colorHex), 14)
                                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                Text(
                                                    sub.name,
                                                    style = MaterialTheme.typography.titleMedium,
                                                    fontWeight = FontWeight.SemiBold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f, fill = false)
                                                )
                                                if (targetHit) TargetReachedPill(text = "Obiettivo")
                                            }
                                            Text(
                                                "${sub.cfu} CFU • ${exam?.status?.labelIt ?: "Da pianificare"}" +
                                                    if (!sub.countsInAverage) " • Fuori media" else "",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        GradeBadge(
                                            label = badgeLabel,
                                            isPassing = true,
                                            isLode = exam?.isLode == true
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                // Attendance & Frequency tab
                val schoolSummary = if (career.type.isSchool1To10) {
                    AttendanceCalculator.computeSchoolSummary(
                        uiState.attendanceRecords,
                        uiState.subjects,
                        annualSchoolHours = career.annualSchoolHours,
                        maxAbsencePercent = career.maxAbsencePercent
                    )
                } else null
                val subjectMap = remember(uiState.subjects) { uiState.subjects.associateBy { it.id } }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 96.dp)
                ) {
                    if (schoolSummary != null) {
                        item {
                            val pctFormatted = String.format(Locale.ITALY, "%.1f", schoolSummary.absenceHoursPercent)
                            val maxPctFormatted = String.format(Locale.ITALY, "%.0f", schoolSummary.maxAbsencePercent)
                            val progress = (schoolSummary.absenceHoursPercent / schoolSummary.maxAbsencePercent.coerceAtLeast(1.0)).toFloat().coerceIn(0f, 1f)
                            val cardBg = if (isEditorial) visuals.paperCardColor else visuals.bentoBlueColor
                            val fgMain = if (isEditorial) MaterialTheme.colorScheme.onSurface else Color.White
                            val fgSub = if (isEditorial) MaterialTheme.colorScheme.onSurfaceVariant else Color.White.copy(alpha = 0.84f)

                            Surface(
                                shape = RoundedCornerShape(22.dp),
                                color = cardBg,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, if (isEditorial) visuals.cardBorderColor else Color.Transparent, RoundedCornerShape(22.dp))
                            ) {
                                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column {
                                            Text("Assenze totali", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = fgMain)
                                            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                com.valutami.app.ui.components.AnimatedRollingText(
                                                    text = schoolSummary.totalAbsenceDays.toString(),
                                                    style = MaterialTheme.typography.displayMedium,
                                                    fontWeight = FontWeight.Bold,
                                                    color = fgMain
                                                )
                                                Text("giorni", style = MaterialTheme.typography.bodyMedium, color = fgSub, modifier = Modifier.padding(bottom = 8.dp))
                                            }
                                        }
                                        TextButton(onClick = { showAbsenceBudgetDialog = true }) {
                                            Text("Monte ore", color = if (isEditorial) MaterialTheme.colorScheme.primary else Color(0xFFFDE68A), fontWeight = FontWeight.Bold)
                                        }
                                    }

                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        val tileBg = if (isEditorial) MaterialTheme.colorScheme.surface else Color.White.copy(alpha = 0.16f)
                                        Surface(shape = RoundedCornerShape(12.dp), color = tileBg, modifier = Modifier.weight(1f)) {
                                            Column(modifier = Modifier.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                                Text(schoolSummary.thisMonthAbsenceDays.toString(), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = fgMain)
                                                Text("questo mese", style = MaterialTheme.typography.labelSmall, color = fgSub, maxLines = 1)
                                            }
                                        }
                                        Surface(shape = RoundedCornerShape(12.dp), color = tileBg, modifier = Modifier.weight(1f)) {
                                            Column(modifier = Modifier.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                                Text("${String.format(Locale.ITALY, "%.1f", schoolSummary.absenceDaysPercent)}%", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = fgMain)
                                                Text("giorni anno", style = MaterialTheme.typography.labelSmall, color = fgSub, maxLines = 1)
                                            }
                                        }
                                        Surface(shape = RoundedCornerShape(12.dp), color = tileBg, modifier = Modifier.weight(1f)) {
                                            Column(modifier = Modifier.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                                Text("${String.format(Locale.ITALY, "%.0f", schoolSummary.totalAbsenceHours)}h", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = fgMain)
                                                Text("ore perse", style = MaterialTheme.typography.labelSmall, color = fgSub, maxLines = 1)
                                            }
                                        }
                                    }

                                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                        LinearProgressIndicator(
                                            progress = { progress },
                                            color = when {
                                                schoolSummary.isOverLegalLimit -> Color(0xFFEF4444)
                                                schoolSummary.isNearLegalLimit -> Color(0xFFF59E0B)
                                                isEditorial -> visuals.inkPillColor
                                                else -> Color.White
                                            },
                                            trackColor = if (isEditorial) MaterialTheme.colorScheme.surfaceVariant else Color.White.copy(alpha = 0.25f),
                                            modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(999.dp))
                                        )
                                        Text(
                                            "${String.format(Locale.ITALY, "%.0f", schoolSummary.totalAbsenceHours)} su ${schoolSummary.annualSchoolHours.toInt()} ore ($pctFormatted%) • Limite legale $maxPctFormatted% • Margine ${String.format(Locale.ITALY, "%.0f", schoolSummary.remainingSafeHours)}h",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = fgSub
                                        )
                                    }

                                    FlowRow(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            "${schoolSummary.totalDelays} ritardi • ${schoolSummary.unjustifiedCount} da giustificare",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = fgSub,
                                            modifier = Modifier.align(Alignment.CenterVertically)
                                        )
                                        Button(
                                            onClick = { showAddAttendance = true },
                                            colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                                                containerColor = if (isEditorial) visuals.inkPillColor else Color(0xFFFACC15),
                                                contentColor = if (isEditorial) visuals.onInkPillColor else Color(0xFF111827)
                                            ),
                                            shape = RoundedCornerShape(999.dp),
                                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                                        ) {
                                            Text("+ Aggiungi assenza", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        items(uiState.subjects, key = { "freq_${it.id}" }) { sub ->
                            val st = AttendanceCalculator.computeSubjectStats(sub, uiState.attendanceRecords, isUniversity = true)
                            Card(shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text(sub.name, fontWeight = FontWeight.SemiBold)
                                        Text(
                                            st.attendancePercent?.let { "${String.format(Locale.ITALY, "%.0f", it)}%" } ?: "N/D",
                                            fontWeight = FontWeight.Bold,
                                            color = if (st.isBelowThreshold) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary
                                        )
                                    }
                                    Text("Soglia minima: ${sub.minAttendancePercent}% • Presenze: ${st.presentHours}h • Assenze: ${st.absenceHours}h", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    st.attendancePercent?.let { pct ->
                                        LinearProgressIndicator(progress = { (pct / 100.0).toFloat().coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth().height(6.dp))
                                    }
                                }
                            }
                        }
                    }

                    item {
                        Text(
                            "Storico presenze e assenze",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                    if (uiState.attendanceRecords.isEmpty()) {
                        item { EmptyStateCard("Nessuna registrazione", "Tocca + per annotare un'assenza, un ritardo o una presenza.") }
                    } else {
                        items(uiState.attendanceRecords, key = { it.id }) { rec ->
                            Card(shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                                Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                    if (rec.type != AttendanceType.PRESENZA_LEZIONE) {
                                        Checkbox(checked = rec.isJustified, onCheckedChange = { vm.toggleAttendanceJustified(rec) })
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            "${rec.type.labelIt} (${String.format(Locale.ITALY, "%.1f", rec.hoursOrSlots)}h)" +
                                                (subjectMap[rec.subjectId]?.let { " • ${it.name}" } ?: ""),
                                            fontWeight = FontWeight.Medium,
                                            style = MaterialTheme.typography.bodyMedium
                                        )
                                        Text(
                                            "${formatShortDate(rec.dateEpochDay)}" +
                                                (if (rec.type != AttendanceType.PRESENZA_LEZIONE) if (rec.isJustified) " • Giustificata" else " • Da giustificare" else "") +
                                                if (rec.notes.isNotBlank()) " • ${rec.notes}" else "",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    IconButton(onClick = { vm.deleteAttendance(rec.id) }) {
                                        Icon(Icons.Default.Delete, contentDescription = "Elimina")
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
            }
        }
    }

    if (showAddSubject) {
        AddSubjectDialog(
            careerId = career.id,
            isUniversity = career.type == CareerType.UNIVERSITA,
            periods = uiState.periods,
            onDismiss = { showAddSubject = false },
            onSave = { sub ->
                vm.saveSubject(sub)
                showAddSubject = false
            }
        )
    }

    if (showAddAttendance) {
        AddAttendanceDialog(
            careerId = career.id,
            isUniversity = career.type == CareerType.UNIVERSITA,
            subjects = uiState.subjects,
            onDismiss = { showAddAttendance = false },
            onSave = { rec ->
                vm.saveAttendance(rec)
                showAddAttendance = false
            }
        )
    }

    pagellaTargetSubject?.let { sub ->
        val currentOfficial = if (activeTermIndex == 2) sub.officialReportCardTerm2 else sub.officialReportCardTerm1
        AlertDialog(
            onDismissRequest = { pagellaTargetSubject = null },
            title = { Text("Pagella ${activeTermIndex}° Quadrimestre • ${sub.shortCode}", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Imposta il voto ufficiale della pagella (oppure lascia Auto per usare la media arrotondata).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = currentOfficial == null,
                            onClick = {
                                vm.updateOfficialReportCardGrade(sub, activeTermIndex, null)
                                pagellaTargetSubject = null
                            },
                            label = { Text("Auto") }
                        )
                        (4..10).forEach { g ->
                            FilterChip(
                                selected = currentOfficial == g,
                                onClick = {
                                    vm.updateOfficialReportCardGrade(sub, activeTermIndex, g)
                                    pagellaTargetSubject = null
                                },
                                label = { Text(g.toString()) }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { pagellaTargetSubject = null }) { Text("Chiudi") }
            }
        )
    }

    if (showAbsenceBudgetDialog) {
        var hoursText by remember { mutableStateOf(career.annualSchoolHours.toInt().toString()) }
        var pctText by remember { mutableStateOf(career.maxAbsencePercent.toInt().toString()) }
        AlertDialog(
            onDismissRequest = { showAbsenceBudgetDialog = false },
            title = { Text("Monte Ore & Limite Assenze", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = hoursText,
                        onValueChange = { hoursText = it.filter { c -> c.isDigit() } },
                        label = { Text("Ore scolastiche annue (es. 1050)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = pctText,
                        onValueChange = { pctText = it.filter { c -> c.isDigit() } },
                        label = { Text("Limite massimo assenze % (es. 25)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    val h = hoursText.toDoubleOrNull() ?: career.annualSchoolHours
                    val p = pctText.toDoubleOrNull() ?: career.maxAbsencePercent
                    vm.updateCareerAbsenceBudget(career, h, p)
                    showAbsenceBudgetDialog = false
                }) { Text("Salva") }
            },
            dismissButton = {
                TextButton(onClick = { showAbsenceBudgetDialog = false }) { Text("Annulla") }
            }
        )
    }
}

@Composable
private fun SubjectDetailView(
    activity: FragmentActivity?,
    subject: SubjectEntity,
    uiState: ValutaMiUiState,
    vm: ValutaMiViewModel,
    onBack: () -> Unit
) {
    val career = uiState.activeCareer ?: return
    BackHandler(onBack = onBack)
    val visuals = LocalValutaMiVisuals.current
    val protectOwnerActions = uiState.preferences.protectSensitiveActions || uiState.preferences.biometricLockEnabled
    var showAddGrade by remember { mutableStateOf(false) }
    var editingGrade by remember { mutableStateOf<SchoolGradeEntity?>(null) }
    var showAddPartial by remember { mutableStateOf(false) }
    var editingPartial by remember { mutableStateOf<PartialExamEntity?>(null) }
    var showAddExam by remember { mutableStateOf(false) }
    var showEditSubject by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showScreenLockDialog by remember { mutableStateOf(false) }
    var newTopicText by remember { mutableStateOf("") }

    val subjectGrades = uiState.schoolGrades.filter { it.subjectId == subject.id }.sortedByDescending { it.dateEpochDay }
    val exam = uiState.universityExams.firstOrNull { it.subjectId == subject.id }
    val partials = if (exam != null) uiState.partialExams.filter { it.examId == exam.id } else emptyList()
    val syllabusItems = remember(subject.syllabusNotes) {
        subject.syllabusNotes.lines().filter { it.isNotBlank() }.map { line ->
            val parts = line.split("|", limit = 2)
            if (parts.size == 2) (parts[0] == "1") to parts[1] else false to line
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        containerColor = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onBackground,
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    if (career.type.isSchool1To10) {
                        editingGrade = null
                        showAddGrade = true
                    } else showAddExam = true
                },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ) {
                Icon(Icons.Default.Add, contentDescription = "Aggiungi")
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(start = 16.dp, top = 12.dp, end = 16.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Indietro")
                    }
                    SubjectDot(parseHexColor(subject.colorHex), 14)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        subject.name,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = { showEditSubject = true }) {
                        Icon(Icons.Default.Edit, contentDescription = "Modifica dettagli")
                    }
                    IconButton(onClick = { showDeleteConfirm = true }) {
                        Icon(Icons.Default.Delete, contentDescription = "Elimina materia")
                    }
                }
            }

            // Interactive Syllabus / Topics Checklist
            if (career.type.isSchool1To10) {
                val stats = SchoolPerformanceCalculator.computeSubjectStats(career, subject, uiState.schoolGrades)
                val req = SchoolPerformanceCalculator.calculateRequiredGrade(stats.weightedSum, stats.totalWeight, subject.targetGrade)
                item {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        modifier = Modifier.fillMaxWidth().border(1.dp, visuals.cardBorderColor, RoundedCornerShape(18.dp))
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                AnimatedCircularGauge(
                                    progress = ((stats.overallAverage ?: 0.0) / 10.0).toFloat(),
                                    centerLabel = formatAvg(stats.overallAverage),
                                    subLabel = "media",
                                    accentColor = if (stats.isTargetReached) visuals.successColor else parseHexColor(subject.colorHex),
                                    sizeDp = 82,
                                    strokeDp = 7f
                                )
                                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.weight(1f).padding(start = 12.dp)) {
                                    if (stats.isTargetReached) {
                                        TargetReachedPill()
                                    }
                                    if (subject.teacherName.isNotBlank()) Text(subject.teacherName, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                                    val loc = listOf(subject.defaultRoom, subject.building).filter { it.isNotBlank() }.joinToString(" • ")
                                    if (loc.isNotBlank()) Text(loc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    if (subject.teacherEmail.isNotBlank()) Text(subject.teacherEmail, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                listOf("Scritto" to stats.writtenAverage, "Orale" to stats.oralAverage, "Pratico" to stats.practicalAverage).forEach { (label, value) ->
                                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                                        Text(formatAvg(value), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                            if (stats.minGrade != null && stats.maxGrade != null) {
                                Text(
                                    "Dal ${formatAvg(stats.minGrade)} al ${formatAvg(stats.maxGrade)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Surface(
                                color = if (req.isTargetReached) visuals.successContainer else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        req.message,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (req.isTargetReached) visuals.successColor else MaterialTheme.colorScheme.primary
                                    )
                                    if (req.secondaryHint.isNotBlank()) {
                                        Text(
                                            req.secondaryHint,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (req.isTargetReached) visuals.successColor.copy(alpha = 0.9f) else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                item { Text(if (subjectGrades.isEmpty()) "I tuoi voti" else "I tuoi voti (${subjectGrades.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold) }
                if (subjectGrades.isEmpty()) {
                    item { EmptyStateCard("Nessun voto", "Tocca + per inserire il primo voto di ${subject.name}.") }
                } else {
                    items(subjectGrades, key = { it.id }) { g ->
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            modifier = Modifier
                                .fillMaxWidth()
                                .animateItem()
                                .border(1.dp, visuals.cardBorderColor, RoundedCornerShape(16.dp))
                                .pressScale(0.985f)
                                .clickable { editingGrade = g; showAddGrade = true }
                        ) {
                            Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                GradeBadge(g.displayLabel, isPassing = g.numericValue >= career.passingGrade)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(g.topic.ifBlank { g.category.labelIt }, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        "${friendlyDate(LocalDate.ofEpochDay(g.dateEpochDay))} • ${g.category.labelIt}" + (if (g.weightPercent == 100.0) "" else ", pesa ${g.weightPercent.toInt()}%") +
                                            if (!g.countsInAverage) " • Extra" else "",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                IconButton(onClick = { editingGrade = g; showAddGrade = true }, modifier = Modifier.size(34.dp)) {
                                    Icon(Icons.Default.Edit, contentDescription = "Modifica voto", modifier = Modifier.size(18.dp))
                                }
                                IconButton(onClick = { vm.deleteSchoolGrade(g.id) }, modifier = Modifier.size(34.dp)) {
                                    Icon(Icons.Default.Delete, contentDescription = "Elimina voto", modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            } else {
                // University Course Detail + Partial Exams
                val proposal = UniversityPerformanceCalculator.computePartialProposal(partials)
                val targetEval = UniversityPerformanceCalculator.evaluatePartialTarget(partials, subject.targetGrade)
                item {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        modifier = Modifier.fillMaxWidth().border(1.dp, visuals.cardBorderColor, RoundedCornerShape(18.dp))
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("${subject.cfu} CFU • Obiettivo ${subject.targetGrade.toInt()}/30", style = MaterialTheme.typography.bodyMedium)
                                val examHit = exam?.status == ExamStatus.SUPERATO && !exam.isIdoneita && exam.grade != null && (if (exam.isLode) career.lodeValue else exam.grade.toDouble()) >= subject.targetGrade
                                if (examHit) TargetReachedPill()
                            }
                            Text("Stato: ${exam?.status?.labelIt ?: "Da pianificare"}", fontWeight = FontWeight.SemiBold)
                            if (exam?.status == ExamStatus.SUPERATO) {
                                Text(
                                    "Esito: " + when {
                                        exam.isIdoneita -> "Idoneo"
                                        exam.isLode -> "30 e Lode"
                                        else -> "${exam.grade}/30"
                                    },
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = { showAddExam = true }) { Text(if (exam == null) "Registra esame" else "Modifica esame", maxLines = 1) }
                                if (exam != null) {
                                    OutlinedButton(onClick = { editingPartial = null; showAddPartial = true }) { Text("+ Parziale", maxLines = 1) }
                                }
                            }
                        }
                    }
                }

                if (partials.isNotEmpty() || exam?.status == ExamStatus.IN_CORSO_PARZIALI) {
                    item {
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            modifier = Modifier.fillMaxWidth().border(1.dp, visuals.cardBorderColor, RoundedCornerShape(16.dp))
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text("Prove parziali / Esoneri", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    if (targetEval.isTargetReached) TargetReachedPill(text = "Obiettivo")
                                }
                                Text(
                                    "Media parziali: ${formatAvg(proposal.average)} • Proposto: ${proposal.roundedGrade ?: "—"} (${proposal.totalWeightPercent.toInt()}%)",
                                    style = MaterialTheme.typography.bodySmall
                                )
                                Text(
                                    targetEval.message,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (targetEval.isTargetReached) visuals.successColor else MaterialTheme.colorScheme.primary
                                )
                                if (targetEval.secondaryHint.isNotBlank()) {
                                    Text(targetEval.secondaryHint, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                    items(partials, key = { it.id }) { pe ->
                        Card(
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            modifier = Modifier
                                .fillMaxWidth()
                                .animateItem()
                                .border(1.dp, visuals.cardBorderColor, RoundedCornerShape(14.dp))
                                .pressScale(0.985f)
                                .clickable { editingPartial = pe; showAddPartial = true }
                        ) {
                            Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(pe.title, fontWeight = FontWeight.Medium)
                                    Text(
                                        "Voto: ${String.format(Locale.ITALY, "%.1f", pe.score)} • ${pe.weightPercent.toInt()}% • ${formatShortDate(pe.dateEpochDay)}" +
                                            if (pe.notes.isNotBlank()) " • ${pe.notes}" else "",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(onClick = { editingPartial = pe; showAddPartial = true }, modifier = Modifier.size(34.dp)) {
                                    Icon(Icons.Default.Edit, contentDescription = "Modifica parziale", modifier = Modifier.size(18.dp))
                                }
                                IconButton(onClick = { vm.deletePartialExam(pe.id) }, modifier = Modifier.size(34.dp)) {
                                    Icon(Icons.Default.Delete, contentDescription = "Elimina parziale", modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }

            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.fillMaxWidth().border(1.dp, visuals.cardBorderColor, RoundedCornerShape(18.dp))
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        val doneCnt = syllabusItems.count { it.first }
                        Text(if (syllabusItems.isEmpty()) "Argomenti da studiare" else "Argomenti studiati: $doneCnt su ${syllabusItems.size}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        syllabusItems.forEachIndexed { idx, (done, text) ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth().clickable {
                                    val updated = syllabusItems.toMutableList()
                                    updated[idx] = !done to text
                                    vm.saveSubject(subject.copy(syllabusNotes = updated.joinToString("\n") { (d, t) -> "${if (d) "1" else "0"}|$t" }))
                                }
                            ) {
                                Checkbox(checked = done, onCheckedChange = {
                                    val updated = syllabusItems.toMutableList()
                                    updated[idx] = it to text
                                    vm.saveSubject(subject.copy(syllabusNotes = updated.joinToString("\n") { (d, t) -> "${if (d) "1" else "0"}|$t" }))
                                })
                                Text(text, textDecoration = if (done) TextDecoration.LineThrough else null, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(
                                value = newTopicText,
                                onValueChange = { newTopicText = it },
                                label = { Text("Nuovo argomento") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            Button(enabled = newTopicText.isNotBlank(), onClick = {
                                val updated = syllabusItems + (false to newTopicText.trim())
                                vm.saveSubject(subject.copy(syllabusNotes = updated.joinToString("\n") { (d, t) -> "${if (d) "1" else "0"}|$t" }))
                                newTopicText = ""
                            }) { Text("+") }
                        }
                    }
                }
            }
        }
    }

    if (showAddGrade) {
        val currentEdit = editingGrade
        AddSchoolGradeDialog(
            career = career,
            subjects = listOf(subject),
            periods = uiState.periods,
            initialSubjectId = subject.id,
            existingGrade = currentEdit,
            onDismiss = { showAddGrade = false; editingGrade = null },
            onSave = { subjectId, periodId, numeric, label, category, weight, countsInAvg, dateEpochDay, topic, notes ->
                vm.saveSchoolGrade(
                    (currentEdit ?: SchoolGradeEntity(
                        id = UUID.randomUUID().toString(),
                        careerId = career.id,
                        subjectId = subjectId,
                        periodId = periodId,
                        numericValue = numeric,
                        displayLabel = label,
                        dateEpochDay = dateEpochDay
                    )).copy(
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
                    isEdit = currentEdit != null
                )
                showAddGrade = false
                editingGrade = null
            }
        )
    }

    if (showAddExam) {
        AddUniversityExamDialog(
            subjects = listOf(subject),
            periods = uiState.periods,
            initialSubjectId = subject.id,
            existingExam = exam,
            titleText = if (exam == null) "Registra Esame" else "Modifica Esame",
            onDismiss = { showAddExam = false },
            onSave = { updated ->
                vm.saveUniversityExam(updated, isEdit = exam != null)
                showAddExam = false
            }
        )
    }

    if (showAddPartial && exam != null) {
        AddEditPartialExamDialog(
            careerId = career.id,
            examId = exam.id,
            defaultIndex = partials.size + 1,
            existing = editingPartial,
            onDismiss = { showAddPartial = false; editingPartial = null },
            onSave = { pe ->
                vm.savePartialExam(pe, isEdit = editingPartial != null)
                showAddPartial = false
                editingPartial = null
            }
        )
    }

    if (showEditSubject) {
        AddSubjectDialog(
            careerId = career.id,
            isUniversity = career.type == CareerType.UNIVERSITA,
            periods = uiState.periods,
            existing = subject,
            onDismiss = { showEditSubject = false },
            onSave = { updated ->
                vm.saveSubject(updated)
                showEditSubject = false
            }
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Eliminare ${subject.name}?") },
            text = {
                Text(
                    if (protectOwnerActions) {
                        "Verranno rimossi anche i voti, esami e lezioni collegati a questa materia. Verrà richiesta la verifica del proprietario."
                    } else {
                        "Verranno rimossi anche i voti, esami e lezioni collegati a questa materia."
                    }
                )
            },
            confirmButton = {
                Button(onClick = {
                    showDeleteConfirm = false
                    if (protectOwnerActions) {
                        if (activity == null) {
                            vm.showMessage("Verifica del proprietario non disponibile in questa schermata.")
                            return@Button
                        }
                        BiometricLockManager.authenticateSensitiveAction(
                            activity = activity,
                            title = "Elimina materia",
                            subtitle = "Verifica di essere il proprietario per eliminare ${subject.name}",
                            onSuccess = {
                                vm.deleteSubject(subject.id)
                                onBack()
                            },
                            onError = { msg -> vm.showMessage("Eliminazione annullata: $msg") },
                            onUnavailable = { showScreenLockDialog = true }
                        )
                    } else {
                        vm.deleteSubject(subject.id)
                        onBack()
                    }
                }) { Text("Elimina") }
            },
            dismissButton = { TextButton(onClick = { showDeleteConfirm = false }) { Text("Annulla") } }
        )
    }

    if (showScreenLockDialog) {
        ScreenLockRequiredDialog(
            onDismiss = { showScreenLockDialog = false },
            onOpenSettingsFailed = {
                vm.showMessage("Apri manualmente Impostazioni Android → Sicurezza per impostare PIN, password o impronta.")
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddSubjectDialog(
    careerId: String,
    isUniversity: Boolean,
    periods: List<com.valutami.app.data.local.entities.AcademicPeriodEntity>,
    existing: SubjectEntity? = null,
    onDismiss: () -> Unit,
    onSave: (SubjectEntity) -> Unit
) {
    var name by remember { mutableStateOf(existing?.name.orEmpty()) }
    var teacher by remember { mutableStateOf(existing?.teacherName.orEmpty()) }
    var teacherEmail by remember { mutableStateOf(existing?.teacherEmail.orEmpty()) }
    var room by remember { mutableStateOf(existing?.defaultRoom.orEmpty()) }
    var building by remember { mutableStateOf(existing?.building.orEmpty()) }
    var target by remember { mutableStateOf(existing?.targetGrade?.toString() ?: if (isUniversity) "27" else "7.5") }
    var cfu by remember { mutableStateOf((existing?.cfu ?: 6).toString()) }
    var countsInAvg by remember { mutableStateOf(existing?.countsInAverage ?: true) }
    var maxAbsences by remember { mutableStateOf((existing?.maxAbsencesCount ?: 20).toString()) }
    var minAttendance by remember { mutableStateOf((existing?.minAttendancePercent ?: 75).toString()) }
    var selectedColor by remember { mutableStateOf(existing?.colorHex ?: SubjectColorPalette.first()) }
    var selectedPeriodId by remember { mutableStateOf(existing?.periodId ?: periods.firstOrNull()?.id) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                when {
                    existing != null -> if (isUniversity) "Modifica Corso" else "Modifica Materia"
                    isUniversity -> "Nuovo Corso / Insegnamento"
                    else -> "Nuova Materia"
                },
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Nome") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = teacher, onValueChange = { teacher = it }, label = { Text("Docente") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = teacherEmail, onValueChange = { teacherEmail = it }, label = { Text("Email docente (opzionale)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = room, onValueChange = { room = it }, label = { Text("Aula") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = building, onValueChange = { building = it }, label = { Text("Edificio / Ala") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = target, onValueChange = { target = it }, label = { Text("Voto obiettivo") }, singleLine = true, modifier = Modifier.weight(1f))
                    if (isUniversity) {
                        OutlinedTextField(value = minAttendance, onValueChange = { minAttendance = it }, label = { Text("Freq. min %") }, singleLine = true, modifier = Modifier.weight(1f))
                    } else {
                        OutlinedTextField(value = maxAbsences, onValueChange = { maxAbsences = it }, label = { Text("Max ore assenza") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                }
                if (isUniversity) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(value = cfu, onValueChange = { cfu = it }, label = { Text("CFU") }, singleLine = true, modifier = Modifier.weight(1f))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Fa media", style = MaterialTheme.typography.bodySmall)
                            Switch(checked = countsInAvg, onCheckedChange = { countsInAvg = it })
                        }
                    }
                    if (periods.isNotEmpty()) {
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            periods.forEach { p ->
                                FilterChip(selected = selectedPeriodId == p.id, onClick = { selectedPeriodId = p.id }, label = { Text(p.name) })
                            }
                        }
                    }
                }
                Text("Colore materia", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SubjectColorPalette.take(8).forEach { hex ->
                        Box(
                            modifier = Modifier
                                .size(if (selectedColor == hex) 30.dp else 24.dp)
                                .clip(CircleShape)
                                .background(parseHexColor(hex))
                                .clickable { selectedColor = hex }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(enabled = name.isNotBlank(), onClick = {
                onSave(
                    (existing ?: SubjectEntity(
                        id = UUID.randomUUID().toString(),
                        careerId = careerId,
                        name = name.trim(),
                        shortCode = name.trim().take(3).uppercase(),
                        colorHex = selectedColor
                    )).copy(
                        periodId = selectedPeriodId.takeIf { isUniversity },
                        name = name.trim(),
                        shortCode = name.trim().take(3).uppercase(),
                        colorHex = selectedColor,
                        teacherName = teacher.trim(),
                        teacherEmail = teacherEmail.trim(),
                        defaultRoom = room.trim(),
                        building = building.trim(),
                        targetGrade = com.valutami.app.domain.calculator.parseFiniteDouble(target)
                            ?.coerceIn(if (isUniversity) 18.0 else 1.0, if (isUniversity) 30.0 else 10.0)
                            ?: if (isUniversity) 27.0 else 7.0,
                        cfu = cfu.toIntOrNull()?.coerceIn(1, 60) ?: 6,
                        countsInAverage = countsInAvg,
                        maxAbsencesCount = maxAbsences.toIntOrNull()?.coerceIn(1, 200) ?: 20,
                        minAttendancePercent = minAttendance.toIntOrNull()?.coerceIn(1, 100) ?: 75
                    )
                )
            }) { Text("Salva") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annulla") } }
    )
}

@Composable
private fun AddAttendanceDialog(
    careerId: String,
    isUniversity: Boolean,
    subjects: List<SubjectEntity>,
    onDismiss: () -> Unit,
    onSave: (AttendanceRecordEntity) -> Unit
) {
    var type by remember { mutableStateOf(if (isUniversity) AttendanceType.PRESENZA_LEZIONE else AttendanceType.ASSENZA) }
    var subjectId by remember { mutableStateOf(subjects.firstOrNull()?.id) }
    var hoursText by remember { mutableStateOf(if (isUniversity) "2" else "1") }
    var justified by remember { mutableStateOf(false) }
    var notes by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Nuova Registrazione") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    AttendanceType.entries.forEach { t ->
                        FilterChip(selected = type == t, onClick = { type = t }, label = { Text(t.labelIt) })
                    }
                }
                if (subjects.isNotEmpty()) {
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(selected = subjectId == null, onClick = { subjectId = null }, label = { Text("Generale") })
                        subjects.forEach { s ->
                            FilterChip(selected = subjectId == s.id, onClick = { subjectId = s.id }, label = { Text(s.name) })
                        }
                    }
                }
                OutlinedTextField(value = hoursText, onValueChange = { hoursText = it }, label = { Text("Ore / moduli") }, singleLine = true)
                if (type != AttendanceType.PRESENZA_LEZIONE) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("Giustificata")
                        Switch(checked = justified, onCheckedChange = { justified = it })
                    }
                }
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Note") })
            }
        },
        confirmButton = {
            Button(onClick = {
                onSave(
                    AttendanceRecordEntity(
                        id = UUID.randomUUID().toString(),
                        careerId = careerId,
                        subjectId = subjectId,
                        dateEpochDay = LocalDate.now().toEpochDay(),
                        type = type,
                        hoursOrSlots = com.valutami.app.domain.calculator.parsePositiveFiniteDouble(hoursText)
                            ?.coerceIn(0.25, 24.0)
                            ?: 1.0,
                        isJustified = justified || type == AttendanceType.PRESENZA_LEZIONE,
                        notes = notes.trim()
                    )
                )
            }) { Text("Salva") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annulla") } }
    )
}
