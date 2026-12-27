package com.valutami.app.ui.screens

import com.valutami.app.ui.components.HelpText
import com.valutami.app.domain.help.HelpTopic
import com.valutami.app.ui.components.SliderRow
import com.valutami.app.ui.components.plainNumber
import com.valutami.app.ui.components.SubjectPicker
import com.valutami.app.ui.components.EmptyStateCard
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.TextButton
import androidx.compose.material3.SliderDefaults
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import com.valutami.app.data.local.entities.CareerType
import com.valutami.app.data.local.entities.GradeCategory
import com.valutami.app.domain.calculator.SchoolPerformanceCalculator
import com.valutami.app.domain.calculator.StudyAnalyticsCalculator
import com.valutami.app.domain.calculator.UniversityPerformanceCalculator
import com.valutami.app.domain.calculator.parseFiniteDouble
import com.valutami.app.domain.calculator.parsePositiveFiniteDouble
import com.valutami.app.system.BiometricLockManager
import com.valutami.app.ui.ValutaMiUiState
import com.valutami.app.ui.ValutaMiViewModel
import com.valutami.app.ui.components.AnimatedMetricValue
import com.valutami.app.ui.components.DistributionBarChart
import com.valutami.app.ui.components.PlannedVsActualBarChart
import com.valutami.app.ui.components.SubjectComparisonBar
import com.valutami.app.ui.components.SubjectTargetComparisonChart
import com.valutami.app.ui.components.TargetReachedPill
import com.valutami.app.ui.components.TrendLineChart
import com.valutami.app.ui.components.formatAvg
import com.valutami.app.ui.theme.LocalValutaMiVisuals
import com.valutami.app.ui.theme.parseHexColor
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AnalyticsAndSimulatorsScreen(
    uiState: ValutaMiUiState,
    vm: ValutaMiViewModel,
    activity: FragmentActivity? = null
) {
    val career = uiState.activeCareer ?: return
    val visuals = LocalValutaMiVisuals.current
    var selectedPeriodId by remember { mutableStateOf<String?>(null) }

    val schoolSummary = remember(career, uiState.subjects, uiState.schoolGrades, selectedPeriodId) {
        if (career.type.isSchool1To10) {
            SchoolPerformanceCalculator.computeSummary(career, uiState.subjects, uiState.schoolGrades, selectedPeriodId)
        } else null
    }
    val uniSummary = remember(career, uiState.subjects, uiState.universityExams, uiState.partialExams) {
        if (career.type == CareerType.UNIVERSITA) {
            UniversityPerformanceCalculator.computeSummary(career, uiState.subjects, uiState.universityExams, uiState.partialExams)
        } else null
    }

    val plannedVsActual = remember(uiState.todos, uiState.agendaEvents, uiState.studySessions) {
        StudyAnalyticsCalculator.computePlannedVsActual(uiState.todos, uiState.agendaEvents, uiState.studySessions, daysCount = 7)
    }
    val todayEnergy = remember(uiState.todos, uiState.agendaEvents) {
        StudyAnalyticsCalculator.computeDailyEnergy(uiState.todos, uiState.agendaEvents)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, top = 12.dp, end = 16.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Come stai andando",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                if (career.type.isSchool1To10 && uiState.periods.isNotEmpty()) {
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(selected = selectedPeriodId == null, onClick = { selectedPeriodId = null }, label = { Text("Tutto l'anno") })
                        uiState.periods.forEach { p ->
                            FilterChip(selected = selectedPeriodId == p.id, onClick = { selectedPeriodId = p.id }, label = { Text(p.name) })
                        }
                    }
                }
            }
        }

        // Studio: Previsto vs Effettivo + Carico Energia giornaliero (Ellie / Structured)
        // Before the first grade, charts full of zeros would say nothing.
        if (schoolSummary != null && schoolSummary.gradedSubjectsCount == 0) {
            item {
                EmptyStateCard(
                    if (selectedPeriodId == null) "Qui vedrai come stai andando" else "Nessun voto in questo periodo",
                    "Dopo il primo voto trovi media, andamento e quanto ti serve per arrivare al tuo obiettivo."
                )
            }
        } else if (career.type.isSchool1To10 && schoolSummary != null) {
            // Summary KPI Bento Grid
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        StatMiniCard(
                            label = "Media generale",
                            help = HelpTopic.AVERAGE,
                            content = { AnimatedMetricValue(schoolSummary.overallAverage, decimals = 2, color = MaterialTheme.colorScheme.primary) },
                            subtitle = "Media semplice: ${formatAvg(schoolSummary.arithmeticOverallAverage)}",
                            modifier = Modifier.weight(1f)
                        )
                        StatMiniCard(
                            label = "Obiettivi raggiunti",
                            help = HelpTopic.TARGETS,
                            content = {
                                com.valutami.app.ui.components.AnimatedRollingText(
                                    text = "${schoolSummary.targetsReachedCount}/${schoolSummary.gradedSubjectsCount}",
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (schoolSummary.targetsReachedCount > 0) visuals.successColor else MaterialTheme.colorScheme.onSurface
                                )
                            },
                            subtitle = if (schoolSummary.insufficientSubjectsCount == 0) "Nessuna insufficienza" else if (schoolSummary.insufficientSubjectsCount == 1) "1 insufficienza" else "${schoolSummary.insufficientSubjectsCount} insufficienze",
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        StatMiniCard(
                            label = "Min e max",
                            help = HelpTopic.MIDDLE,
                            content = {
                                Text(
                                    "${schoolSummary.minGrade?.let { String.format(Locale.ITALY, "%.1f", it) } ?: "—"} / ${schoolSummary.maxGrade?.let { String.format(Locale.ITALY, "%.1f", it) } ?: "—"}",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold
                                )
                            },
                            subtitle = "A metà c'è ${formatAvg(schoolSummary.medianGrade)}",
                            modifier = Modifier.weight(1f)
                        )
                        StatMiniCard(
                            label = "Costanza",
                            help = HelpTopic.CONSISTENCY,
                            content = {
                                Text(
                                    when {
                                        schoolSummary.stdDeviation == null -> "—"
                                        schoolSummary.stdDeviation <= 1.0 -> "Alta"
                                        else -> "Variabile"
                                    },
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold
                                )
                            },
                            subtitle = if (schoolSummary.stdDeviation == null) "Servono più voti" else if (schoolSummary.stdDeviation <= 1.0) "Voti simili tra loro" else "Voti molto diversi",
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (schoolSummary.categoryAverages.isNotEmpty()) {
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth().border(1.dp, visuals.cardBorderColor, RoundedCornerShape(16.dp))
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp).fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceAround
                            ) {
                                GradeCategory.entries.forEach { cat ->
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(formatAvg(schoolSummary.categoryAverages[cat]), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                        Text(cat.labelIt, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Interactive Trend chart
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.fillMaxWidth().border(1.dp, visuals.cardBorderColor, RoundedCornerShape(20.dp))
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        HelpText("Andamento della media", HelpTopic.TREND, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        TrendLineChart(
                            points = schoolSummary.trendPoints,
                            minY = 4.0,
                            maxY = 10.0,
                            targetLine = career.targetAverage,
                            targetLabel = "Obiettivo"
                        )
                    }
                }
            }

            // Distribution chart
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.fillMaxWidth().border(1.dp, visuals.cardBorderColor, RoundedCornerShape(20.dp))
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        HelpText("Quante volte hai preso ogni voto", HelpTopic.DISTRIBUTION, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        DistributionBarChart(distribution = schoolSummary.gradeDistribution)
                    }
                }
            }

            // Subject vs Target comparison
            val barItems = schoolSummary.subjectStats.filter { it.overallAverage != null }.map {
                SubjectComparisonBar(
                    id = it.subject.id,
                    label = it.subject.name,
                    value = it.overallAverage!!,
                    target = it.subject.targetGrade,
                    count = it.gradeCount,
                    color = parseHexColor(it.subject.colorHex),
                    isTargetReached = it.isTargetReached
                )
            }
            if (barItems.isNotEmpty()) {
                item {
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        modifier = Modifier.fillMaxWidth().border(1.dp, visuals.cardBorderColor, RoundedCornerShape(20.dp))
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            HelpText("Materie e obiettivi", HelpTopic.TARGETS, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text("La tacca indica il tuo obiettivo. Tocca una barra per i dettagli.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            SubjectTargetComparisonChart(items = barItems, maxVal = 10.0)
                        }
                    }
                }
            }

            // Fixed "Che voto mi serve?" & What-if
            item {
                SchoolSimulatorCard(uiState = uiState, selectedPeriodId = selectedPeriodId)
            }

            // Scrutinio & Crediti Scolastici
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(visuals.heroBrush)
                        .padding(18.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        HelpText(
                            if (career.type == CareerType.SCUOLA_MEDIA) "Voti in pagella" else "Voti in pagella e crediti",
                            if (career.type == CareerType.SCUOLA_MEDIA) HelpTopic.REPORT_CARD else HelpTopic.CREDITS,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Text(
                            if (career.type == CareerType.SCUOLA_MEDIA) "Come sarebbe oggi" else "Come sarebbe oggi, ${career.schoolYearTier.labelIt}",
                            style = MaterialTheme.typography.bodySmall,
                            color = visuals.heroMutedColor
                        )
                        schoolSummary.subjectStats.filter { it.overallAverage != null }.forEach { st ->
                            val rounded = StudyAnalyticsCalculator.autoPagellaGrade(st.overallAverage!!)
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(st.subject.name, style = MaterialTheme.typography.bodyMedium, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                Text(
                                    "${formatAvg(st.overallAverage)} → $rounded" + if (st.isTargetReached) " ✓" else "",
                                    fontWeight = FontWeight.Bold,
                                    color = if (rounded < career.passingGrade) Color(0xFFFCA5A5) else Color.White
                                )
                            }
                        }
                        schoolSummary.creditEstimate?.let { cred ->
                            Surface(color = Color.White.copy(alpha = 0.2f), shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    "Crediti: ${cred.minCredits}–${cred.maxCredits} (${cred.bandLabel})",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }
                    }
                }
            }
        } else if (uniSummary != null) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        StatMiniCard(
                            label = "Media ponderata",
                            help = HelpTopic.UNI_AVERAGE,
                            content = { AnimatedMetricValue(uniSummary.weightedAverage, decimals = 2, color = MaterialTheme.colorScheme.primary) },
                            subtitle = "Media semplice: ${formatAvg(uniSummary.arithmeticAverage)}",
                            modifier = Modifier.weight(1f)
                        )
                        StatMiniCard(
                            label = "CFU completati",
                            help = HelpTopic.CFU,
                            content = { Text("${uniSummary.earnedCfu}/${career.totalTargetCfu}", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold) },
                            subtitle = "${uniSummary.passedExamsCount} esami superati",
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        StatMiniCard(
                            label = "Min e max",
                            help = HelpTopic.MIDDLE,
                            content = {
                                Text(
                                    "${uniSummary.minGrade ?: "—"} / ${uniSummary.maxGrade ?: "—"}",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold
                                )
                            },
                            subtitle = "A metà c'è ${formatAvg(uniSummary.medianGrade)}",
                            modifier = Modifier.weight(1f)
                        )
                        StatMiniCard(
                            label = "Eccellenze",
                            content = { Text("${uniSummary.highGradesCount}", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = visuals.successColor) },
                            subtitle = if (uniSummary.lodeCount == 1) "Da 28 in su, 1 lode" else "Da 28 in su, ${uniSummary.lodeCount} lodi",
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.fillMaxWidth().border(1.dp, visuals.cardBorderColor, RoundedCornerShape(20.dp))
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        HelpText("Andamento della media", HelpTopic.TREND, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        TrendLineChart(
                            points = uniSummary.trendPoints,
                            minY = 18.0,
                            maxY = career.lodeValue.coerceAtLeast(30.0),
                            targetLine = career.targetAverage.coerceIn(18.0, 30.0),
                            targetLabel = "Obiettivo"
                        )
                    }
                }
            }

            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.fillMaxWidth().border(1.dp, visuals.cardBorderColor, RoundedCornerShape(20.dp))
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        HelpText("Quante volte hai preso ogni voto", HelpTopic.DISTRIBUTION, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        DistributionBarChart(distribution = uniSummary.gradeDistribution)
                    }
                }
            }

            item {
                UniversityDegreeSimulatorCard(
                    activity = activity,
                    uiState = uiState,
                    vm = vm,
                    currentWeighted = uniSummary.weightedAverage,
                    currentCfu = uniSummary.countedCfu
                )
            }
        }

        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = visuals.paperCardColor),
                modifier = Modifier.fillMaxWidth().border(1.dp, visuals.cardBorderColor, RoundedCornerShape(20.dp))
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            HelpText("Quanto hai studiato", HelpTopic.STUDY_CHART, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text("Ultimi 7 giorni. Tocca un giorno per i dettagli.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = visuals.highlightMarkerColor
                        ) {
                            Text(
                                todayEnergy.badgeLabel,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = visuals.onHighlightMarkerColor,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                            )
                        }
                    }
                    PlannedVsActualBarChart(days = plannedVsActual)
                    Text(todayEnergy.adviceIt, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun StatMiniCard(
    label: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    help: HelpTopic? = null,
    content: @Composable () -> Unit
) {
    val visuals = LocalValutaMiVisuals.current
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(18.dp),
        modifier = modifier.border(1.dp, visuals.cardBorderColor, RoundedCornerShape(18.dp))
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            if (help == null) Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            else HelpText(label, help, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            content()
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** Two questions a student really asks: "che voto mi serve?" and "e se prendo…?". No typing. */
@Composable
private fun SchoolSimulatorCard(uiState: ValutaMiUiState, selectedPeriodId: String?) {
    val career = uiState.activeCareer ?: return
    if (uiState.subjects.isEmpty()) return
    val visuals = LocalValutaMiVisuals.current
    var selectedSubId by remember(uiState.subjects) {
        mutableStateOf(uiState.subjects.firstOrNull { s -> uiState.schoolGrades.any { it.subjectId == s.id } }?.id ?: uiState.subjects.first().id)
    }
    val subject = uiState.subjects.firstOrNull { it.id == selectedSubId } ?: return
    val grades = remember(uiState.schoolGrades, selectedSubId, selectedPeriodId) {
        uiState.schoolGrades.filter { it.subjectId == selectedSubId && (selectedPeriodId == null || it.periodId == selectedPeriodId) }
    }
    var target by remember(subject.id, subject.targetGrade) { mutableFloatStateOf(subject.targetGrade.toFloat().coerceIn(5f, 10f)) }
    var category by remember { mutableStateOf(GradeCategory.SCRITTO) }
    var guesses by remember(selectedSubId) { mutableStateOf(emptyList<Pair<Double, GradeCategory>>()) }
    var guess by remember(selectedSubId) { mutableFloatStateOf(7f) }
    val needed = SchoolPerformanceCalculator.requiredNextGrade(career, grades, target.toDouble(), category = category)

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth().border(1.dp, visuals.cardBorderColor, RoundedCornerShape(20.dp))
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            HelpText("Che voto mi serve?", HelpTopic.NEEDED_GRADE, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            SubjectPicker(uiState.subjects, selectedSubId, { id -> id?.let { selectedSubId = it } })
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GradeCategory.entries.forEach { c -> FilterChip(selected = category == c, onClick = { category = c }, label = { Text(c.labelIt) }) }
            }
            SliderRow("Voglio arrivare a", plainNumber(target.toDouble()), target, 5f..10f, 9) { target = it }
            Surface(
                color = if (needed.isTargetReached) visuals.successContainer else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        needed.message,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = if (needed.isTargetReached) visuals.successColor else MaterialTheme.colorScheme.primary
                    )
                    if (needed.secondaryHint.isNotBlank()) {
                        Text(needed.secondaryHint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            HorizontalDivider(color = visuals.cardBorderColor)
            HelpText("E se prendo…", HelpTopic.WHAT_IF, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            SliderRow("Il prossimo voto", plainNumber(guess.toDouble()), guess, 1f..10f, 17) { guess = it }
            val before = SchoolPerformanceCalculator.averageOf(career, grades)
            val after = SchoolPerformanceCalculator.simulateWhatIf(career, grades, guesses + (guess.toDouble() to category))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("La media passa da ${formatAvg(before)} a", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                Text(
                    formatAvg(after),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = if ((after ?: 0.0) >= career.passingGrade) visuals.successColor else MaterialTheme.colorScheme.error
                )
            }
            if (guesses.isNotEmpty()) {
                Text(
                    "Contando anche: " + guesses.joinToString { plainNumber(it.first) },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { guesses = guesses + (guess.toDouble() to category) }, enabled = guesses.size < 6) { Text("Aggiungi un altro voto") }
                if (guesses.isNotEmpty()) TextButton(onClick = { guesses = emptyList() }) { Text("Ricomincia") }
            }
            Text("È solo una prova: i tuoi voti non cambiano.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun UniversityDegreeSimulatorCard(
    activity: FragmentActivity?,
    uiState: ValutaMiUiState,
    vm: ValutaMiViewModel,
    currentWeighted: Double?,
    currentCfu: Int
) {
    val career = uiState.activeCareer ?: return
    val visuals = LocalValutaMiVisuals.current
    var thesisPts by remember(career.id, career.estimatedThesisPoints) {
        mutableDoubleStateOf(career.estimatedThesisPoints.takeIf { it.isFinite() }?.coerceIn(0.0, 12.0) ?: 0.0)
    }
    var bonusPts by remember(career.id, career.estimatedBonusPoints) {
        mutableDoubleStateOf(career.estimatedBonusPoints.takeIf { it.isFinite() }?.coerceIn(0.0, 5.0) ?: 0.0)
    }
    var targetGpa by remember(career.id, career.targetAverage) {
        mutableDoubleStateOf(career.targetAverage.takeIf { it.isFinite() }?.coerceIn(18.0, 30.0) ?: 28.0)
    }
    var showScreenLockDialog by remember { mutableStateOf(false) }
    var whatIfGrade by remember { mutableFloatStateOf(28f) }
    var whatIfCfu by remember { mutableFloatStateOf(9f) }
    val simulatedExams = remember { mutableStateListOf<Pair<Double, Int>>() }

    val (simWeighted, simDegreeBase) = UniversityPerformanceCalculator.simulateWhatIf(
        career.copy(estimatedThesisPoints = thesisPts, estimatedBonusPoints = bonusPts),
        uiState.universityExams,
        simulatedExams
    )
    val base110 = (currentWeighted ?: 0.0) * career.degreeBaseMultiplier + career.degreeBaseOffset
    val forecast110 = if (currentWeighted != null) (base110 + thesisPts + bonusPts).coerceIn(0.0, 113.0) else null
    val remaining = (career.totalTargetCfu - currentCfu).coerceAtLeast(0)
    val gpaEval = UniversityPerformanceCalculator.evaluateGpaTarget(currentWeighted, currentCfu, remaining, targetGpa)
    val safeLode = career.lodeValue.takeIf { it.isFinite() && it >= 30.0 } ?: 30.0
    val protectOwnerActions = uiState.preferences.protectSensitiveActions || uiState.preferences.biometricLockEnabled

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier.fillMaxWidth().border(1.dp, visuals.cardBorderColor, RoundedCornerShape(20.dp))
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(visuals.heroBrush)
                    .padding(14.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    HelpText("PREVISIONE VOTO DI LAUREA", HelpTopic.DEGREE, style = MaterialTheme.typography.labelSmall, color = visuals.heroMutedColor)
                    Text(
                        text = forecast110?.let { "${String.format(Locale.ITALY, "%.1f", it)} / 110" } ?: "—",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    Text(
                        text = if (currentWeighted != null) "Base ${String.format(Locale.ITALY, "%.1f", base110)} + Tesi ${String.format(Locale.ITALY, "%.1f", thesisPts)} + Bonus ${String.format(Locale.ITALY, "%.1f", bonusPts)}"
                        else "Registra almeno un esame superato.",
                        style = MaterialTheme.typography.bodySmall,
                        color = visuals.heroMutedColor
                    )
                }
            }

            SliderRow("Media che voglio", plainNumber(targetGpa), targetGpa.toFloat(), 18f..30f, 23) { targetGpa = Math.round(it * 2) / 2.0 }
            Surface(
                color = if (gpaEval.isTargetReached) visuals.successContainer else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    if (gpaEval.isTargetReached) TargetReachedPill()
                    Text(gpaEval.message, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, color = if (gpaEval.isTargetReached) visuals.successColor else MaterialTheme.colorScheme.primary)
                    if (gpaEval.secondaryHint.isNotBlank()) Text(gpaEval.secondaryHint, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            SliderRow("Punti della tesi", "+" + plainNumber(thesisPts), thesisPts.toFloat(), 0f..12f, 23) { thesisPts = Math.round(it * 2) / 2.0 }
            SliderRow("Punti extra (in corso, Erasmus…)", "+" + plainNumber(bonusPts), bonusPts.toFloat(), 0f..5f, 9) { bonusPts = Math.round(it * 2) / 2.0 }
            OutlinedButton(onClick = {
                val safeThesis = thesisPts.takeIf { it.isFinite() }?.coerceIn(0.0, 12.0) ?: 0.0
                val safeBonus = bonusPts.takeIf { it.isFinite() }?.coerceIn(0.0, 5.0) ?: 0.0
                val saveBlock: () -> Unit = {
                    vm.updateCareerFormulas(
                        career.copy(targetAverage = targetGpa),
                        career.plusModifier, career.minusModifier, career.halfModifier, career.passingGrade,
                        career.categoryAverageMode, career.schoolYearTier, safeLode, career.totalTargetCfu,
                        career.degreeBaseMultiplier, career.degreeBaseOffset, safeThesis, safeBonus
                    )
                }
                if (protectOwnerActions) {
                    if (activity == null) {
                        vm.showMessage("Verifica del proprietario non disponibile in questa schermata.")
                        return@OutlinedButton
                    }
                    BiometricLockManager.authenticateSensitiveAction(
                        activity = activity,
                        title = "Salva parametri laurea",
                        subtitle = "Verifica di essere il proprietario per aggiornare tesi, bonus e obiettivo",
                        onSuccess = saveBlock,
                        onError = { msg -> vm.showMessage("Operazione annullata: $msg") },
                        onUnavailable = { showScreenLockDialog = true }
                    )
                } else {
                    saveBlock()
                }
            }) { Text("Salva") }

            HorizontalDivider(color = visuals.cardBorderColor)
            Text("E se passo un esame con…", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            SliderRow("Voto", whatIfGrade.roundToInt().toString(), whatIfGrade, 18f..30f, 11) { whatIfGrade = it }
            SliderRow("CFU", whatIfCfu.roundToInt().toString(), whatIfCfu, 1f..18f, 16) { whatIfCfu = it }
            OutlinedButton(onClick = { simulatedExams.add(whatIfGrade.roundToInt().toDouble() to whatIfCfu.roundToInt()) }) { Text("Aggiungi alla prova") }
            if (simulatedExams.isNotEmpty()) {
                Text(
                    "Con ${simulatedExams.joinToString { "${it.first.toInt()} da ${it.second} CFU" }}: media ${formatAvg(simWeighted)}, laurea ${simDegreeBase?.let { String.format(Locale.ITALY, "%.1f", it) } ?: "—"}",
                    fontWeight = FontWeight.Bold
                )
                OutlinedButton(onClick = { simulatedExams.clear() }) { Text("Ricomincia") }
            }
        }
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
