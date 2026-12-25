package com.valutami.app.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.valutami.app.data.local.entities.CareerType
import com.valutami.app.domain.calculator.SchoolPerformanceCalculator
import com.valutami.app.domain.calculator.UniversityPerformanceCalculator
import com.valutami.app.ui.ValutaMiUiState
import com.valutami.app.ui.ValutaMiViewModel
import com.valutami.app.ui.components.DistributionBarChart
import com.valutami.app.ui.components.HorizontalBarComparisonChart
import com.valutami.app.ui.components.TrendLineChart
import com.valutami.app.ui.components.formatAvg
import com.valutami.app.ui.theme.parseHexColor
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun AnalyticsAndSimulatorsScreen(
    uiState: ValutaMiUiState,
    vm: ValutaMiViewModel
) {
    val career = uiState.activeCareer ?: return
    val schoolSummary = remember(career, uiState.subjects, uiState.schoolGrades) {
        if (career.type == CareerType.SCUOLA) SchoolPerformanceCalculator.computeSummary(career, uiState.subjects, uiState.schoolGrades) else null
    }
    val uniSummary = remember(career, uiState.subjects, uiState.universityExams, uiState.partialExams) {
        if (career.type == CareerType.UNIVERSITA) UniversityPerformanceCalculator.computeSummary(career, uiState.subjects, uiState.universityExams, uiState.partialExams) else null
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text("Rendimento e Simulatori", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        }

        if (career.type == CareerType.SCUOLA && schoolSummary != null) {
            // Trend chart
            item {
                Card(shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Andamento della media", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        TrendLineChart(
                            points = schoolSummary.trendPoints,
                            minY = 4.0,
                            maxY = 10.0,
                            targetLine = career.passingGrade
                        )
                    }
                }
            }

            // Distribution chart
            item {
                Card(shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Distribuzione voti (1–10)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        DistributionBarChart(distribution = schoolSummary.gradeDistribution)
                    }
                }
            }

            // Subject comparison
            val barItems = schoolSummary.subjectStats.filter { it.overallAverage != null }
                .map { Triple(it.subject.name, it.overallAverage!!, parseHexColor(it.subject.colorHex)) }
            if (barItems.isNotEmpty()) {
                item {
                    Card(shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Confronto per materia", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            HorizontalBarComparisonChart(items = barItems, maxVal = 10.0)
                        }
                    }
                }
            }

            // "Che voto mi serve?" & What-if
            item {
                SchoolSimulatorCard(uiState = uiState)
            }

            // Scrutinio & Crediti Scolastici
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Simulatore Scrutinio e Crediti", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSecondaryContainer)
                        Text("Anno configurato: ${career.schoolYearTier.labelIt}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSecondaryContainer)
                        schoolSummary.subjectStats.filter { it.overallAverage != null }.forEach { st ->
                            val rounded = st.overallAverage!!.roundToInt().coerceIn(1, 10)
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(st.subject.name, style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    "Media ${formatAvg(st.overallAverage)} → $rounded",
                                    fontWeight = FontWeight.Bold,
                                    color = if (rounded < career.passingGrade) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                        }
                        schoolSummary.creditEstimate?.let { cred ->
                            Text(
                                "Fascia crediti MIM (${cred.bandLabel}): ${cred.minCredits}–${cred.maxCredits} punti",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        } ?: Text(
                            "Il calcolo crediti si attiva impostando 3°, 4° o 5° anno nelle Formule (tab Studio).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }
            }
        } else if (uniSummary != null) {
            // University analytics
            item {
                Card(shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                    Row(modifier = Modifier.padding(16.dp).fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(formatAvg(uniSummary.weightedAverage), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                            Text("Ponderata", style = MaterialTheme.typography.labelSmall)
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(formatAvg(uniSummary.arithmeticAverage), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                            Text("Aritmetica", style = MaterialTheme.typography.labelSmall)
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("${uniSummary.earnedCfu}/${career.totalTargetCfu}", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                            Text("CFU", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }

            item {
                Card(shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Andamento media ponderata", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        TrendLineChart(
                            points = uniSummary.trendPoints,
                            minY = 18.0,
                            maxY = career.lodeValue.coerceAtLeast(30.0)
                        )
                    }
                }
            }

            item {
                Card(shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Distribuzione voti (18–30)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        DistributionBarChart(distribution = uniSummary.gradeDistribution)
                    }
                }
            }

            // Degree forecast slider + what-if
            item {
                UniversityDegreeSimulatorCard(uiState = uiState, vm = vm, currentWeighted = uniSummary.weightedAverage, currentCfu = uniSummary.countedCfu)
            }
        }
    }
}

@Composable
private fun SchoolSimulatorCard(uiState: ValutaMiUiState) {
    val career = uiState.activeCareer ?: return
    var selectedSubId by remember(uiState.subjects) { mutableStateOf(uiState.subjects.firstOrNull()?.id.orEmpty()) }
    var targetText by remember { mutableStateOf("8.0") }
    var weightText by remember { mutableStateOf("100") }
    val whatIfList = remember { mutableStateListOf<Pair<Double, Double>>() }
    var simScoreText by remember { mutableStateOf("8.5") }

    val subject = uiState.subjects.firstOrNull { it.id == selectedSubId }
    val stats = subject?.let { SchoolPerformanceCalculator.computeSubjectStats(career, it, uiState.schoolGrades) }
    val subGrades = subject?.let { s -> uiState.schoolGrades.filter { it.subjectId == s.id } }.orEmpty()

    Card(shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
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
                    val target = targetText.replace(",", ".").toDoubleOrNull() ?: 7.0
                    val weight = weightText.replace(",", ".").toDoubleOrNull() ?: 100.0
                    val res = SchoolPerformanceCalculator.calculateRequiredGrade(stats.weightedSum, stats.totalWeight, target, weight)
                    Text(res.message, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
                }

                // What-if simulator
                Text("Simulazione What-if (non salva i dati)", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Medium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(value = simScoreText, onValueChange = { simScoreText = it }, label = { Text("Voto ipotetico") }, singleLine = true, modifier = Modifier.weight(1f))
                    Button(onClick = {
                        simScoreText.replace(",", ".").toDoubleOrNull()?.takeIf { it in 1.0..10.0 }?.let {
                            whatIfList.add(it to 100.0)
                        }
                    }) { Text("+ Aggiungi") }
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
    uiState: ValutaMiUiState,
    vm: ValutaMiViewModel,
    currentWeighted: Double?,
    currentCfu: Int
) {
    val career = uiState.activeCareer ?: return
    var thesisPts by remember(career.id, career.estimatedThesisPoints) { mutableDoubleStateOf(career.estimatedThesisPoints) }
    var bonusPts by remember(career.id, career.estimatedBonusPoints) { mutableDoubleStateOf(career.estimatedBonusPoints) }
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

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Previsione Voto di Laurea (110mi)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(
                text = forecast110?.let { "Stima attuale: ${String.format(Locale.ITALY, "%.1f", it)} / 110 (base ${String.format(Locale.ITALY, "%.1f", base110)})" }
                    ?: "Registra almeno un esame superato per stimare la base di laurea.",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            Text("Punti tesi: +${String.format(Locale.ITALY, "%.1f", thesisPts)}")
            Slider(value = thesisPts.toFloat(), onValueChange = { thesisPts = it.toDouble() }, valueRange = 0f..12f)
            Text("Punti bonus (in corso/Erasmus): +${String.format(Locale.ITALY, "%.1f", bonusPts)}")
            Slider(value = bonusPts.toFloat(), onValueChange = { bonusPts = it.toDouble() }, valueRange = 0f..5f)
            OutlinedButton(onClick = {
                vm.updateCareerFormulas(
                    career, career.plusModifier, career.minusModifier, career.halfModifier, career.passingGrade,
                    career.categoryAverageMode, career.schoolYearTier, career.lodeValue, career.totalTargetCfu,
                    career.degreeBaseMultiplier, career.degreeBaseOffset, thesisPts, bonusPts
                )
            }) { Text("Salva punti tesi e bonus") }

            Text("Simulatore esami futuri (What-if)", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(value = whatIfGrade, onValueChange = { whatIfGrade = it }, label = { Text("Voto") }, singleLine = true, modifier = Modifier.weight(1f))
                OutlinedTextField(value = whatIfCfu, onValueChange = { whatIfCfu = it }, label = { Text("CFU") }, singleLine = true, modifier = Modifier.weight(1f))
                Button(onClick = {
                    val g = whatIfGrade.toDoubleOrNull()?.coerceIn(18.0, career.lodeValue) ?: 28.0
                    val c = whatIfCfu.toIntOrNull()?.coerceIn(1, 30) ?: 6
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
            val remaining = (career.totalTargetCfu - currentCfu).coerceAtLeast(0)
            if (currentWeighted != null && remaining > 0) {
                val reqFor28 = UniversityPerformanceCalculator.requiredAverageForTargetGpa(currentWeighted, currentCfu, remaining, 28.0)
                reqFor28?.takeIf { it in 18.0..33.0 }?.let {
                    Text("Per chiudere con media 28.0 sui restanti $remaining CFU serve una media di ${String.format(Locale.ITALY, "%.2f", it)}.", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}
