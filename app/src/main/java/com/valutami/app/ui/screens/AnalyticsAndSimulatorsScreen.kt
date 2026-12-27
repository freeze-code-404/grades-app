package com.valutami.app.ui.screens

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
                    "Rendimento e Simulatori",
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
        if (career.type.isSchool1To10 && schoolSummary != null) {
            // Summary KPI Bento Grid
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        StatMiniCard(
                            label = "Media generale",
                            content = { AnimatedMetricValue(schoolSummary.overallAverage, decimals = 2, color = MaterialTheme.colorScheme.primary) },
                            subtitle = "Media semplice: ${formatAvg(schoolSummary.arithmeticOverallAverage)}",
                            modifier = Modifier.weight(1f)
                        )
                        StatMiniCard(
                            label = "Obiettivi raggiunti",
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
                            label = "Min / Max / Mediana",
                            content = {
                                Text(
                                    "${schoolSummary.minGrade?.let { String.format(Locale.ITALY, "%.1f", it) } ?: "—"} / ${schoolSummary.maxGrade?.let { String.format(Locale.ITALY, "%.1f", it) } ?: "—"}",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold
                                )
                            },
                            subtitle = "Mediana ${formatAvg(schoolSummary.medianGrade)}",
                            modifier = Modifier.weight(1f)
                        )
                        StatMiniCard(
                            label = "Costanza",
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
                            subtitle = if ((schoolSummary.stdDeviation ?: 9.0) <= 1.0) "I tuoi voti si somigliano" else "I tuoi voti cambiano molto",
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
                        Text("Andamento della media", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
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
                        Text("Distribuzione voti (1–10)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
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
                            Text("Confronto materie vs obiettivo", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text("Tocca una barra per scarto e numero prove. La tacca verticale indica l'obiettivo.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
                        Text(
                            if (career.type == CareerType.SCUOLA_MEDIA) "Simulatore Scrutinio Finale" else "Simulatore Scrutinio e Crediti",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Text(
                            if (career.type == CareerType.SCUOLA_MEDIA) "Percorso: Scuola Media (1ª–3ª)" else "Anno configurato: ${career.schoolYearTier.labelIt}",
                            style = MaterialTheme.typography.bodySmall,
                            color = visuals.heroMutedColor
                        )
                        schoolSummary.subjectStats.filter { it.overallAverage != null }.forEach { st ->
                            val rounded = st.overallAverage!!.roundToInt().coerceIn(1, 10)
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
                                    "Fascia crediti MIM (${cred.bandLabel}): ${cred.minCredits}–${cred.maxCredits} punti",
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
                            content = { AnimatedMetricValue(uniSummary.weightedAverage, decimals = 2, color = MaterialTheme.colorScheme.primary) },
                            subtitle = "Media semplice: ${formatAvg(uniSummary.arithmeticAverage)}",
                            modifier = Modifier.weight(1f)
                        )
                        StatMiniCard(
                            label = "CFU completati",
                            content = { Text("${uniSummary.earnedCfu}/${career.totalTargetCfu}", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold) },
                            subtitle = "${uniSummary.passedExamsCount} esami superati",
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        StatMiniCard(
                            label = "Min / Max / Mediana",
                            content = {
                                Text(
                                    "${uniSummary.minGrade ?: "—"} / ${uniSummary.maxGrade ?: "—"}",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold
                                )
                            },
                            subtitle = "Mediana ${formatAvg(uniSummary.medianGrade)}",
                            modifier = Modifier.weight(1f)
                        )
                        StatMiniCard(
                            label = "Eccellenze",
                            content = { Text("${uniSummary.highGradesCount}", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = visuals.successColor) },
                            subtitle = "Voti ≥28 • ${uniSummary.lodeCount} lodi",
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
                        Text("Andamento media ponderata", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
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
                        Text("Distribuzione voti (18–30)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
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
                            Text("Quanto hai studiato", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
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
    content: @Composable () -> Unit
) {
    val visuals = LocalValutaMiVisuals.current
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(18.dp),
        modifier = modifier.border(1.dp, visuals.cardBorderColor, RoundedCornerShape(18.dp))
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            content()
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun SchoolSimulatorCard(uiState: ValutaMiUiState, selectedPeriodId: String?) {
    val career = uiState.activeCareer ?: return
    val visuals = LocalValutaMiVisuals.current
    var selectedSubId by remember(uiState.subjects) { mutableStateOf(uiState.subjects.firstOrNull()?.id.orEmpty()) }
    val subject = uiState.subjects.firstOrNull { it.id == selectedSubId }
    var targetText by remember { mutableStateOf(subject?.targetGrade?.toString() ?: "7.5") }
    var weightText by remember { mutableStateOf("100") }
    val whatIfList = remember { mutableStateListOf<Pair<Double, Double>>() }
    var simScoreText by remember { mutableStateOf("8.5") }

    LaunchedEffect(subject?.id, subject?.targetGrade) {
        subject?.let { targetText = String.format(Locale.US, "%.1f", it.targetGrade) }
    }

    val stats = subject?.let { SchoolPerformanceCalculator.computeSubjectStats(career, it, uiState.schoolGrades, selectedPeriodId) }
    val subGrades = subject?.let { s ->
        uiState.schoolGrades.filter { it.subjectId == s.id && (selectedPeriodId == null || it.periodId == selectedPeriodId) }
    }.orEmpty()

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth().border(1.dp, visuals.cardBorderColor, RoundedCornerShape(20.dp))
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Che voto mi serve? & What-if", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            if (uiState.subjects.isNotEmpty()) {
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    uiState.subjects.forEach { s ->
                        FilterChip(selected = s.id == selectedSubId, onClick = { selectedSubId = s.id }, label = { Text(s.shortCode) })
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = targetText, onValueChange = { targetText = it }, label = { Text("Obiettivo media") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = weightText, onValueChange = { weightText = it }, label = { Text("Peso % prova") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                if (stats != null) {
                    val target = parseFiniteDouble(targetText)?.coerceIn(1.0, 10.0)
                        ?: subject.targetGrade.takeIf { it.isFinite() }?.coerceIn(1.0, 10.0)
                        ?: 7.0
                    val weight = parsePositiveFiniteDouble(weightText)?.coerceIn(1.0, 500.0) ?: 100.0
                    val res = SchoolPerformanceCalculator.calculateRequiredGrade(stats.weightedSum, stats.totalWeight, target, weight)
                    Surface(
                        color = if (res.isTargetReached) visuals.successContainer else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            if (res.isTargetReached) {
                                TargetReachedPill()
                            }
                            Text(
                                res.message,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = if (res.isTargetReached) visuals.successColor else MaterialTheme.colorScheme.primary
                            )
                            if (res.secondaryHint.isNotBlank()) {
                                Text(res.secondaryHint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }

                // What-if simulator
                Text("Simulazione What-if (non salva i dati)", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Medium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(value = simScoreText, onValueChange = { simScoreText = it }, label = { Text("Voto ipotetico") }, singleLine = true, modifier = Modifier.weight(1f))
                    Button(onClick = {
                        parseFiniteDouble(simScoreText)?.takeIf { it in 1.0..10.0 }?.let {
                            whatIfList.add(it to 100.0)
                        }
                    }) { Text("+ Simula") }
                    if (whatIfList.isNotEmpty()) {
                        OutlinedButton(onClick = { whatIfList.clear() }) { Text("Reset") }
                    }
                }
                if (whatIfList.isNotEmpty()) {
                    val simAvg = SchoolPerformanceCalculator.simulateWhatIf(subGrades, whatIfList)
                    Text(
                        "Con ${whatIfList.joinToString { String.format(Locale.ITALY, "%.1f", it.first) }} → Media simulata: ${formatAvg(simAvg)}",
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }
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
    var targetGpaText by remember(career.id, career.targetAverage) {
        val safeTarget = career.targetAverage.takeIf { it.isFinite() }?.coerceIn(18.0, 30.0) ?: 28.0
        mutableStateOf(String.format(Locale.US, "%.1f", safeTarget))
    }
    var targetGpaError by remember { mutableStateOf<String?>(null) }
    var showScreenLockDialog by remember { mutableStateOf(false) }
    var whatIfGrade by remember { mutableStateOf("28") }
    var whatIfCfu by remember { mutableStateOf("9") }
    val simulatedExams = remember { mutableStateListOf<Pair<Double, Int>>() }

    val (simWeighted, simDegreeBase) = UniversityPerformanceCalculator.simulateWhatIf(
        career.copy(estimatedThesisPoints = thesisPts, estimatedBonusPoints = bonusPts),
        uiState.universityExams,
        simulatedExams
    )
    val base110 = (currentWeighted ?: 0.0) * career.degreeBaseMultiplier + career.degreeBaseOffset
    val forecast110 = if (currentWeighted != null) (base110 + thesisPts + bonusPts).coerceIn(0.0, 113.0) else null
    val remaining = (career.totalTargetCfu - currentCfu).coerceAtLeast(0)
    val fallbackTargetGpa = career.targetAverage.takeIf { it.isFinite() }?.coerceIn(18.0, 30.0) ?: 28.0
    val parsedTargetGpa = parseFiniteDouble(targetGpaText)?.takeIf { it in 18.0..30.0 }
    val targetGpa = parsedTargetGpa ?: fallbackTargetGpa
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
                    Text("PREVISIONE VOTO DI LAUREA", style = MaterialTheme.typography.labelSmall, color = visuals.heroMutedColor)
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

            OutlinedTextField(
                value = targetGpaText,
                onValueChange = {
                    targetGpaText = it
                    targetGpaError = null
                },
                label = { Text("Obiettivo media ponderata (18–30)") },
                singleLine = true,
                isError = targetGpaError != null,
                supportingText = targetGpaError?.let { msg -> { Text(msg) } },
                modifier = Modifier.fillMaxWidth()
            )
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

            Text("Punti tesi: +${String.format(Locale.ITALY, "%.1f", thesisPts)}")
            Slider(value = thesisPts.toFloat(), onValueChange = { thesisPts = it.toDouble() }, valueRange = 0f..12f)
            Text("Punti bonus (in corso/Erasmus): +${String.format(Locale.ITALY, "%.1f", bonusPts)}")
            Slider(value = bonusPts.toFloat(), onValueChange = { bonusPts = it.toDouble() }, valueRange = 0f..5f)
            OutlinedButton(onClick = {
                if (parsedTargetGpa == null) {
                    targetGpaError = "Inserisci una media obiettivo valida tra 18 e 30."
                    return@OutlinedButton
                }
                val safeThesis = thesisPts.takeIf { it.isFinite() }?.coerceIn(0.0, 12.0) ?: 0.0
                val safeBonus = bonusPts.takeIf { it.isFinite() }?.coerceIn(0.0, 5.0) ?: 0.0
                val saveBlock: () -> Unit = {
                    vm.updateCareerFormulas(
                        career.copy(targetAverage = parsedTargetGpa),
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
            }) { Text("Salva tesi, bonus e obiettivo") }

            Text("Simulatore esami futuri (What-if)", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(value = whatIfGrade, onValueChange = { whatIfGrade = it }, label = { Text("Voto") }, singleLine = true, modifier = Modifier.weight(1f))
                OutlinedTextField(value = whatIfCfu, onValueChange = { whatIfCfu = it }, label = { Text("CFU") }, singleLine = true, modifier = Modifier.weight(1f))
                Button(onClick = {
                    val g = parseFiniteDouble(whatIfGrade)?.coerceIn(18.0, safeLode) ?: 28.0
                    val c = whatIfCfu.trim().toIntOrNull()?.coerceIn(1, 30) ?: 6
                    simulatedExams.add(g to c)
                }) { Text("+") }
            }
            if (simulatedExams.isNotEmpty()) {
                Text(
                    "Simulati: ${simulatedExams.joinToString { "${it.first.toInt()}(${it.second})" }} → Media: ${formatAvg(simWeighted)} • Laurea: ${simDegreeBase?.let { String.format(Locale.ITALY, "%.1f/110", it) } ?: "—"}",
                    fontWeight = FontWeight.Bold
                )
                OutlinedButton(onClick = { simulatedExams.clear() }) { Text("Azzera simulazione") }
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
