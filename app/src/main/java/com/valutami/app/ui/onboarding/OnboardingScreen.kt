package com.valutami.app.ui.onboarding

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.School
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.valutami.app.data.local.entities.CareerType
import com.valutami.app.data.local.entities.ValutaMiBackupPayload
import com.valutami.app.ui.components.RestoreBackupDialog
import com.valutami.app.ui.components.rememberBackupPicker
import java.time.LocalDate

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OnboardingScreen(
    onCompleteSetup: (
        name: String,
        type: CareerType,
        yearLabel: String,
        periodNames: List<String>,
        subjectTemplates: List<String>
    ) -> Unit,
    onLoadDemoData: () -> Unit,
    onRestoreBackup: (ValutaMiBackupPayload) -> Unit = {}
) {
    var restoreError by remember { mutableStateOf<String?>(null) }
    var toRestore by remember { mutableStateOf<ValutaMiBackupPayload?>(null) }
    val pickBackup = rememberBackupPicker(onPicked = { restoreError = null; toRestore = it }, onError = { restoreError = it })
    toRestore?.let { payload ->
        RestoreBackupDialog(payload, mergesWithCurrentData = false, onConfirm = { toRestore = null; onRestoreBackup(payload) }, onDismiss = { toRestore = null })
    }
    val today = remember { LocalDate.now() }
    val defaultYear = remember {
        "${today.year - if (today.monthValue < 9) 1 else 0}/${today.year + if (today.monthValue >= 9) 1 else 0}"
    }
    var careerType by remember { mutableStateOf(CareerType.SCUOLA) }
    var careerName by remember { mutableStateOf("") }
    var academicYear by remember { mutableStateOf(defaultYear) }
    var periodPreset by remember { mutableIntStateOf(0) }

    val middleSchoolSubjectsPreset = remember {
        listOf(
            "Italiano", "Matematica", "Scienze", "Storia", "Geografia",
            "Inglese", "Seconda lingua straniera", "Tecnologia",
            "Arte e Immagine", "Musica", "Educazione Fisica", "Educazione Civica"
        )
    }
    val schoolSubjectsPreset = remember {
        listOf("Italiano", "Matematica", "Inglese", "Storia", "Fisica", "Informatica", "Scienze", "Filosofia", "Latino", "Arte")
    }
    val uniSubjectsPreset = remember {
        listOf("Analisi Matematica I", "Algoritmi", "Fisica Generale", "Basi di Dati", "Sistemi Operativi", "Reti", "Diritto", "Economia", "Inglese B2")
    }
    val selectedSubjects = remember(careerType) {
        mutableStateListOf<String>().apply {
            addAll(
                when (careerType) {
                    CareerType.SCUOLA_MEDIA -> listOf("Italiano", "Matematica", "Scienze", "Storia", "Geografia", "Inglese", "Tecnologia", "Educazione Civica")
                    CareerType.SCUOLA -> listOf("Italiano", "Matematica", "Inglese", "Storia", "Fisica")
                    CareerType.UNIVERSITA -> listOf("Analisi Matematica I", "Algoritmi", "Basi di Dati")
                }
            )
        }
    }

    val periodOptions = if (careerType.isSchool1To10) {
        if (careerType == CareerType.SCUOLA_MEDIA) {
            listOf(
                "1° e 2° Quadrimestre" to listOf("1° Quadrimestre", "2° Quadrimestre"),
                "Trimestre + Pentamestre" to listOf("Trimestre", "Pentamestre"),
                "Anno unico" to listOf("Anno Scolastico")
            )
        } else {
            listOf(
                "Trimestre + Pentamestre" to listOf("Trimestre", "Pentamestre"),
                "1° e 2° Quadrimestre" to listOf("1° Quadrimestre", "2° Quadrimestre"),
                "Anno unico" to listOf("Anno Scolastico")
            )
        }
    } else {
        listOf(
            "1° e 2° Semestre" to listOf("1° Semestre", "2° Semestre"),
            "3 Sessioni d'esame" to listOf("Sessione Invernale", "Sessione Estiva", "Sessione Autunnale")
        )
    }

    Scaffold { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Icon(
                    imageVector = Icons.Default.School,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(40.dp)
                )
                Column {
                    Text("Ciao da ValutaMi", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Text(
                        "Voti, esami, orario, agenda e medie in un'unica app.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer)
                        Text("Vuoi esplorare subito tutte le funzioni?", fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSecondaryContainer)
                    }
                    Text(
                        "Carica due carriere di esempio (Liceo Scientifico + Laurea in Informatica) modificabili o eliminabili in qualsiasi momento.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f)
                    )
                    OutlinedButton(onClick = onLoadDemoData, modifier = Modifier.fillMaxWidth()) {
                        Text("Prova subito con dati demo")
                    }
                }
            }

            Column {
                OutlinedButton(onClick = pickBackup, modifier = Modifier.fillMaxWidth().height(52.dp)) {
                    Icon(Icons.Default.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Ho già una copia dei miei dati")
                }
                restoreError?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium) }
            }

            Text("1. Scegli il tuo percorso principale", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(CareerType.SCUOLA_MEDIA, CareerType.SCUOLA, CareerType.UNIVERSITA).forEach { type ->
                    val label = when (type) {
                        CareerType.SCUOLA_MEDIA -> "Scuola Media (1ª–3ª)"
                        CareerType.SCUOLA -> "Scuola Superiore (1–10)"
                        CareerType.UNIVERSITA -> "Università (30L/CFU)"
                    }
                    FilterChip(
                        selected = careerType == type,
                        onClick = {
                            careerType = type
                            periodPreset = 0
                        },
                        label = { Text(label) },
                        leadingIcon = if (careerType == type) {
                            { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                        } else {
                            {
                                Icon(
                                    if (type.isSchool1To10) Icons.AutoMirrored.Filled.MenuBook else Icons.Default.School,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    )
                }
            }

            val exampleHint = when (careerType) {
                CareerType.SCUOLA_MEDIA -> "2ª Media • Sez. A"
                CareerType.SCUOLA -> "4ª Liceo Scientifico"
                CareerType.UNIVERSITA -> "Ingegneria Informatica"
            }
            OutlinedTextField(
                value = careerName,
                onValueChange = { careerName = it },
                label = { Text("Nome percorso (es. $exampleHint)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = academicYear,
                onValueChange = { academicYear = it },
                label = { Text("Anno scolastico / accademico") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Text("2. Struttura dei periodi", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                periodOptions.forEachIndexed { idx, (label, _) ->
                    FilterChip(
                        selected = periodPreset == idx,
                        onClick = { periodPreset = idx },
                        label = { Text(label) }
                    )
                }
            }

            Text("3. Materie / esami iniziali (opzionale)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            val options = when (careerType) {
                CareerType.SCUOLA_MEDIA -> middleSchoolSubjectsPreset
                CareerType.SCUOLA -> schoolSubjectsPreset
                CareerType.UNIVERSITA -> uniSubjectsPreset
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                options.forEach { subj ->
                    val selected = subj in selectedSubjects
                    FilterChip(
                        selected = selected,
                        onClick = {
                            if (selected) selectedSubjects.remove(subj) else selectedSubjects.add(subj)
                        },
                        label = { Text(subj) }
                    )
                }
            }

            Spacer(Modifier.height(8.dp))
            Button(
                onClick = {
                    val chosenPeriods = periodOptions.getOrNull(periodPreset)?.second ?: listOf("Periodo 1")
                    val defaultName = when (careerType) {
                        CareerType.SCUOLA_MEDIA -> "Scuola Media"
                        CareerType.SCUOLA -> "Scuola Superiore"
                        CareerType.UNIVERSITA -> "Corso di Laurea"
                    }
                    onCompleteSetup(
                        careerName.ifBlank { defaultName },
                        careerType,
                        academicYear.ifBlank { defaultYear },
                        chosenPeriods,
                        selectedSubjects.toList()
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
            ) {
                Text("Inizia con ValutaMi", fontWeight = FontWeight.SemiBold)
            }
        }
    }
}
