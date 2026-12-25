package com.valutami.app.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import com.valutami.app.data.export.CsvImportExportManager
import com.valutami.app.data.export.CsvImportRowPreview
import com.valutami.app.data.export.PdfReportGenerator
import com.valutami.app.data.local.entities.CareerEntity
import com.valutami.app.data.local.entities.CareerType
import com.valutami.app.data.local.entities.CategoryAverageMode
import com.valutami.app.data.local.entities.SchoolYearTier
import com.valutami.app.data.local.entities.StudySessionEntity
import com.valutami.app.data.local.entities.ThemeMode
import com.valutami.app.system.FileShareHelper
import com.valutami.app.system.SmartNotificationScheduler
import com.valutami.app.ui.ValutaMiUiState
import com.valutami.app.ui.ValutaMiViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.util.Locale
import java.util.UUID

@Composable
fun StudyAndProfileScreen(
    activity: FragmentActivity,
    uiState: ValutaMiUiState,
    vm: ValutaMiViewModel
) {
    val career = uiState.activeCareer ?: return
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    // Pomodoro timer state
    val focusSecondsTotal = uiState.preferences.pomodoroFocusMinutes * 60
    val breakSecondsTotal = uiState.preferences.pomodoroBreakMinutes * 60
    var isBreakPhase by remember { mutableStateOf(false) }
    var isRunning by remember { mutableStateOf(false) }
    var remainingSeconds by remember(focusSecondsTotal, breakSecondsTotal, isBreakPhase) {
        mutableIntStateOf(if (isBreakPhase) breakSecondsTotal else focusSecondsTotal)
    }
    var selectedSubjectId by remember(uiState.subjects) { mutableStateOf(uiState.subjects.firstOrNull()?.id) }

    LaunchedEffect(isRunning, isBreakPhase) {
        while (isRunning && remainingSeconds > 0) {
            delay(1000L)
            remainingSeconds--
        }
        if (isRunning && remainingSeconds == 0) {
            isRunning = false
            if (!isBreakPhase) {
                vm.saveStudySession(
                    StudySessionEntity(
                        id = UUID.randomUUID().toString(),
                        careerId = career.id,
                        subjectId = selectedSubjectId,
                        dateEpochDay = LocalDate.now().toEpochDay(),
                        durationMinutes = uiState.preferences.pomodoroFocusMinutes,
                        pomodoroCyclesCompleted = 1,
                        notes = "Sessione Pomodoro completata"
                    )
                )
            }
            isBreakPhase = !isBreakPhase
        }
    }

    var showNewCareerDialog by remember { mutableStateOf(false) }
    var showFormulasDialog by remember { mutableStateOf(false) }
    var csvPreviewRows by remember { mutableStateOf<List<CsvImportRowPreview>?>(null) }

    val csvImportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            val raw = runCatching { context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } }.getOrNull()
            if (!raw.isNullOrBlank()) {
                csvPreviewRows = CsvImportExportManager.previewImport(raw, career)
            } else {
                vm.showMessage("Impossibile leggere il file CSV selezionato.")
            }
        }
    }

    val jsonRestoreLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            val raw = runCatching { context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } }.getOrNull()
            if (!raw.isNullOrBlank()) {
                vm.restoreBackupJson(raw)
            } else {
                vm.showMessage("File JSON non leggibile.")
            }
        }
    }

    val totalStudiedMinutes = remember(uiState.studySessions) { uiState.studySessions.sumOf { it.durationMinutes } }
    val subjectMap = remember(uiState.subjects) { uiState.subjects.associateBy { it.id } }
    val minutesBySubject = remember(uiState.studySessions) {
        uiState.studySessions.groupBy { it.subjectId }.mapValues { (_, list) -> list.sumOf { it.durationMinutes } }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text("Studio, Sync e Profilo", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        }

        // Pomodoro card
        item {
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = if (isBreakPhase) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.primaryContainer
                ),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(18.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(if (isBreakPhase) "Pausa rigenerante" else "Timer Pomodoro Studio", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        String.format(Locale.ITALY, "%02d:%02d", remainingSeconds / 60, remainingSeconds % 60),
                        style = MaterialTheme.typography.displayMedium,
                        fontWeight = FontWeight.Bold
                    )
                    val total = (if (isBreakPhase) breakSecondsTotal else focusSecondsTotal).coerceAtLeast(1)
                    LinearProgressIndicator(
                        progress = { ((total - remainingSeconds).toFloat() / total.toFloat()).coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth().height(8.dp)
                    )
                    if (uiState.subjects.isNotEmpty()) {
                        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            uiState.subjects.forEach { s ->
                                FilterChip(selected = selectedSubjectId == s.id, onClick = { selectedSubjectId = s.id }, label = { Text(s.name) })
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(onClick = { isRunning = !isRunning }) {
                            Icon(if (isRunning) Icons.Default.Pause else Icons.Default.PlayArrow, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text(if (isRunning) "Pausa" else "Avvia")
                        }
                        OutlinedButton(onClick = {
                            isRunning = false
                            remainingSeconds = if (isBreakPhase) breakSecondsTotal else focusSecondsTotal
                        }) {
                            Icon(Icons.Default.Refresh, contentDescription = null)
                            Spacer(Modifier.width(4.dp))
                            Text("Reset")
                        }
                    }
                    Text("Totale studiato: ${totalStudiedMinutes / 60}h ${totalStudiedMinutes % 60}m", style = MaterialTheme.typography.bodySmall)
                    if (minutesBySubject.isNotEmpty()) {
                        Text(
                            minutesBySubject.entries.take(3).joinToString(" • ") { (sid, mins) ->
                                "${subjectMap[sid]?.shortCode ?: "Gen"}: ${mins}m"
                            },
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }
            }
        }

        // Cloud Sync card
        item {
            Card(shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Cloud, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("Cloud Sync (Firebase)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    Text(uiState.syncState.statusMessage, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (uiState.syncState.isFirebaseConfigured) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (!uiState.syncState.isSignedIn) {
                                Button(onClick = { vm.signInGoogle(activity) }) { Text("Accedi con Google") }
                            } else {
                                Button(onClick = { vm.triggerSyncNow() }, enabled = !uiState.syncState.isSyncing) {
                                    Text(if (uiState.syncState.isSyncing) "Sincronizzo…" else "Sincronizza ora")
                                }
                                OutlinedButton(onClick = { vm.signOutGoogle() }) { Text("Esci") }
                            }
                        }
                    }
                }
            }
        }

        // Careers & Formulas card
        item {
            Card(shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Carriere e Formule di calcolo", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("Carriera attiva: ${career.name} (${career.type.labelIt})", style = MaterialTheme.typography.bodySmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { showNewCareerDialog = true }) { Text("+ Nuova carriera") }
                        OutlinedButton(onClick = { showFormulasDialog = true }) { Text("Formule") }
                    }
                }
            }
        }

        // Export / Import / Backup card
        item {
            Card(shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Esportazione, Importazione e Backup", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = {
                                val file = PdfReportGenerator.generateCareerReportPdf(
                                    context, career, uiState.periods, uiState.subjects,
                                    uiState.schoolGrades, uiState.universityExams, uiState.attendanceRecords
                                )
                                FileShareHelper.shareFile(context, file, "application/pdf", "Esporta report PDF")
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Download, contentDescription = null)
                            Spacer(Modifier.width(4.dp))
                            Text("PDF")
                        }
                        OutlinedButton(
                            onClick = {
                                val csv = if (career.type == CareerType.SCUOLA) {
                                    CsvImportExportManager.exportSchoolGradesToCsv(uiState.subjects, uiState.periods, uiState.schoolGrades)
                                } else {
                                    CsvImportExportManager.exportUniversityExamsToCsv(uiState.subjects, uiState.universityExams)
                                }
                                val file = FileShareHelper.writeExportFile(context, "ValutaMi_${career.type.name.lowercase()}.csv", csv)
                                FileShareHelper.shareFile(context, file, "text/csv", "Esporta CSV")
                            },
                            modifier = Modifier.weight(1f)
                        ) { Text("Esporta CSV") }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = { csvImportLauncher.launch("*/*") },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Upload, contentDescription = null)
                            Spacer(Modifier.width(4.dp))
                            Text("Importa CSV")
                        }
                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    val json = vm.buildBackupJson()
                                    val file = FileShareHelper.writeExportFile(context, "ValutaMi_Backup_${LocalDate.now()}.json", json)
                                    FileShareHelper.shareFile(context, file, "application/json", "Salva backup JSON")
                                }
                            },
                            modifier = Modifier.weight(1f)
                        ) { Text("Backup JSON") }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        TextButton(onClick = { jsonRestoreLauncher.launch("*/*") }) { Text("Ripristina backup JSON") }
                        TextButton(onClick = { vm.loadDemoData() }) { Text("Carica dati demo") }
                    }
                }
            }
        }

        // Settings card (Theme, Notifications, Biometric Lock)
        item {
            Card(shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Preferenze App", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ThemeMode.entries.forEach { mode ->
                            FilterChip(
                                selected = uiState.preferences.themeMode == mode,
                                onClick = { vm.setThemeMode(mode) },
                                label = { Text(mode.labelIt) }
                            )
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Colori dinamici Material You")
                        Switch(checked = uiState.preferences.dynamicColorEnabled, onCheckedChange = { vm.setDynamicColor(it) })
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Notifiche intelligenti e riepilogo serale")
                        Switch(
                            checked = uiState.preferences.notificationsEnabled,
                            onCheckedChange = { enabled ->
                                vm.updateNotificationSettings(
                                    enabled, uiState.preferences.advanceWarningDaysCsv,
                                    uiState.preferences.eveningDigestMinutes, uiState.preferences.postEventPromptEnabled
                                )
                                SmartNotificationScheduler.scheduleDailyDigest(context, enabled, uiState.preferences.eveningDigestMinutes)
                            }
                        )
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Blocco privacy biometrico (impronta/volto)")
                        Switch(checked = uiState.preferences.biometricLockEnabled, onCheckedChange = { vm.setBiometricLock(it) })
                    }
                }
            }
        }
    }

    if (showNewCareerDialog) {
        var name by remember { mutableStateOf("") }
        var type by remember { mutableStateOf(CareerType.UNIVERSITA) }
        var year by remember { mutableStateOf("${LocalDate.now().year}/${LocalDate.now().year + 1}") }
        AlertDialog(
            onDismissRequest = { showNewCareerDialog = false },
            title = { Text("Nuova Carriera") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CareerType.entries.forEach { t ->
                            FilterChip(selected = type == t, onClick = { type = t }, label = { Text(t.labelIt) })
                        }
                    }
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Nome percorso") }, singleLine = true)
                    OutlinedTextField(value = year, onValueChange = { year = it }, label = { Text("Anno scolastico/accademico") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(enabled = name.isNotBlank(), onClick = {
                    vm.createCareerFromOnboarding(
                        name, type, year,
                        if (type == CareerType.SCUOLA) listOf("Trimestre", "Pentamestre") else listOf("1° Semestre", "2° Semestre"),
                        emptyList()
                    )
                    showNewCareerDialog = false
                }) { Text("Crea") }
            },
            dismissButton = { TextButton(onClick = { showNewCareerDialog = false }) { Text("Annulla") } }
        )
    }

    if (showFormulasDialog) {
        FormulasConfigDialog(
            career = career,
            onDismiss = { showFormulasDialog = false },
            onSave = { plus, minus, half, passing, catMode, tier, lode, cfu, mult, off, thesis, bonus ->
                vm.updateCareerFormulas(career, plus, minus, half, passing, catMode, tier, lode, cfu, mult, off, thesis, bonus)
                showFormulasDialog = false
            }
        )
    }

    csvPreviewRows?.let { rows ->
        val validCount = rows.count { it.isValid }
        val errorCount = rows.count { !it.isValid }
        AlertDialog(
            onDismissRequest = { csvPreviewRows = null },
            title = { Text("Anteprima Import CSV") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Trovate ${rows.size} righe: $validCount valide, $errorCount con errori.", fontWeight = FontWeight.SemiBold)
                    rows.take(10).forEach { r ->
                        Text(
                            text = if (r.isValid) "✓ ${r.subjectName}: ${r.gradeRaw}" else "✕ Riga ${r.lineNumber}: ${r.error}",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (r.isValid) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.error
                        )
                    }
                }
            },
            confirmButton = {
                Button(enabled = validCount > 0, onClick = {
                    vm.importCsvRows(rows, career, uiState.periods.firstOrNull()?.id ?: "default")
                    csvPreviewRows = null
                }) { Text("Importa ($validCount)") }
            },
            dismissButton = { TextButton(onClick = { csvPreviewRows = null }) { Text("Annulla") } }
        )
    }
}

@Composable
private fun FormulasConfigDialog(
    career: CareerEntity,
    onDismiss: () -> Unit,
    onSave: (Double, Double, Double, Double, CategoryAverageMode, SchoolYearTier, Double, Int, Double, Double, Double, Double) -> Unit
) {
    var plus by remember { mutableStateOf(career.plusModifier.toString()) }
    var minus by remember { mutableStateOf(career.minusModifier.toString()) }
    var half by remember { mutableStateOf(career.halfModifier.toString()) }
    var passing by remember { mutableStateOf(career.passingGrade.toString()) }
    var catMode by remember { mutableStateOf(career.categoryAverageMode) }
    var tier by remember { mutableStateOf(career.schoolYearTier) }
    var lode by remember { mutableStateOf(career.lodeValue.toString()) }
    var cfu by remember { mutableStateOf(career.totalTargetCfu.toString()) }
    var mult by remember { mutableStateOf(String.format(Locale.US, "%.4f", career.degreeBaseMultiplier)) }
    var offset by remember { mutableStateOf(career.degreeBaseOffset.toString()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Formule Personalizzate") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (career.type == CareerType.SCUOLA) {
                    OutlinedTextField(value = plus, onValueChange = { plus = it }, label = { Text("Valore simbolo + (default 0.25)") }, singleLine = true)
                    OutlinedTextField(value = minus, onValueChange = { minus = it }, label = { Text("Valore simbolo - (default -0.25)") }, singleLine = true)
                    OutlinedTextField(value = half, onValueChange = { half = it }, label = { Text("Valore simbolo ½ (default 0.50)") }, singleLine = true)
                    OutlinedTextField(value = passing, onValueChange = { passing = it }, label = { Text("Soglia sufficienza") }, singleLine = true)
                    Text("Modalità media materia", style = MaterialTheme.typography.labelMedium)
                    CategoryAverageMode.entries.forEach { m ->
                        FilterChip(selected = catMode == m, onClick = { catMode = m }, label = { Text(m.labelIt) })
                    }
                    Text("Anno scolastico (Crediti MIM)", style = MaterialTheme.typography.labelMedium)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        SchoolYearTier.entries.forEach { t ->
                            FilterChip(selected = tier == t, onClick = { tier = t }, label = { Text(t.labelIt) })
                        }
                    }
                } else {
                    OutlinedTextField(value = lode, onValueChange = { lode = it }, label = { Text("Valore 30 e Lode (30–33)") }, singleLine = true)
                    OutlinedTextField(value = cfu, onValueChange = { cfu = it }, label = { Text("CFU totali laurea (es. 180 / 120)") }, singleLine = true)
                    OutlinedTextField(value = mult, onValueChange = { mult = it }, label = { Text("Moltiplicatore base (110/30 ≈ 3.6667)") }, singleLine = true)
                    OutlinedTextField(value = offset, onValueChange = { offset = it }, label = { Text("Offset base laurea") }, singleLine = true)
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                onSave(
                    plus.replace(",", ".").toDoubleOrNull() ?: career.plusModifier,
                    minus.replace(",", ".").toDoubleOrNull() ?: career.minusModifier,
                    half.replace(",", ".").toDoubleOrNull() ?: career.halfModifier,
                    passing.replace(",", ".").toDoubleOrNull() ?: career.passingGrade,
                    catMode,
                    tier,
                    lode.replace(",", ".").toDoubleOrNull()?.coerceIn(30.0, 33.0) ?: career.lodeValue,
                    cfu.toIntOrNull()?.coerceIn(30, 420) ?: career.totalTargetCfu,
                    mult.replace(",", ".").toDoubleOrNull() ?: career.degreeBaseMultiplier,
                    offset.replace(",", ".").toDoubleOrNull() ?: career.degreeBaseOffset,
                    career.estimatedThesisPoints,
                    career.estimatedBonusPoints
                )
            }) { Text("Salva") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annulla") } }
    )
}
