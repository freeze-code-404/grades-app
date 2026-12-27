package com.valutami.app.ui.onboarding

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Backpack
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.valutami.app.data.local.entities.CareerType
import com.valutami.app.data.local.entities.SchoolYearTier
import com.valutami.app.data.local.entities.ValutaMiBackupPayload
import com.valutami.app.ui.components.FieldLabel
import com.valutami.app.ui.components.RestoreBackupDialog
import com.valutami.app.ui.components.rememberBackupPicker
import com.valutami.app.ui.screens.CareerDraft
import com.valutami.app.ui.screens.SchoolYearChips
import com.valutami.app.ui.screens.currentAcademicYear
import com.valutami.app.ui.theme.LocalValutaMiVisuals

private fun subjectChoices(type: CareerType): List<String> = when (type) {
    CareerType.SCUOLA_MEDIA -> listOf(
        "Italiano", "Matematica", "Scienze", "Storia", "Geografia", "Inglese", "Francese", "Spagnolo", "Tedesco",
        "Tecnologia", "Arte e immagine", "Musica", "Educazione fisica", "Educazione civica", "Religione"
    )
    CareerType.SCUOLA -> listOf(
        "Italiano", "Matematica", "Inglese", "Storia", "Geografia", "Scienze", "Fisica", "Informatica", "Latino", "Greco", "Filosofia",
        "Storia dell'arte", "Diritto", "Economia", "Francese", "Spagnolo", "Tedesco", "Educazione fisica", "Educazione civica", "Religione"
    )
    CareerType.UNIVERSITA -> emptyList()
}

private fun usualSubjects(type: CareerType): Set<String> = when (type) {
    CareerType.SCUOLA_MEDIA -> setOf("Italiano", "Matematica", "Scienze", "Storia", "Geografia", "Inglese", "Tecnologia", "Arte e immagine", "Musica", "Educazione fisica")
    CareerType.SCUOLA -> setOf("Italiano", "Matematica", "Inglese", "Storia", "Scienze", "Educazione fisica")
    CareerType.UNIVERSITA -> emptySet()
}

private fun periodChoices(type: CareerType): List<Pair<String, List<String>>> = if (type.isSchool1To10) {
    listOf(
        "Due quadrimestri" to listOf("1° Quadrimestre", "2° Quadrimestre"),
        "Trimestre e pentamestre" to listOf("Trimestre", "Pentamestre"),
        "Non lo so" to listOf("Anno scolastico")
    )
} else {
    listOf("Due semestri" to listOf("1° Semestre", "2° Semestre"), "Tutto insieme" to listOf("Anno accademico"))
}

/** First launch: three short questions, one screen each. Everything can be changed later. */
@Composable
fun OnboardingScreen(
    onCompleteSetup: (draft: CareerDraft, periods: List<String>, subjects: List<String>) -> Unit,
    onLoadDemoData: () -> Unit,
    onRestoreBackup: (ValutaMiBackupPayload) -> Unit = {}
) {
    var step by rememberSaveable { mutableIntStateOf(0) }
    var type by rememberSaveable { mutableStateOf<CareerType?>(null) }
    var tier by rememberSaveable { mutableStateOf<SchoolYearTier?>(null) }
    var middleYear by rememberSaveable { mutableStateOf<Int?>(null) }
    var name by rememberSaveable { mutableStateOf("") }
    var period by rememberSaveable { mutableIntStateOf(0) }
    var chosen by rememberSaveable { mutableStateOf(emptyList<String>()) }
    var added by rememberSaveable { mutableStateOf(emptyList<String>()) }
    BackHandler(enabled = step > 0) { step-- }

    val school = type
    var finished by remember { mutableStateOf(false) }
    fun finish() {
        val t = school ?: return
        // A second tap while saving must not create the same path twice.
        if (finished) return
        finished = true
        val fallback = when (t) {
            CareerType.SCUOLA_MEDIA -> middleYear?.let { "${it}ª media" } ?: "Scuola media"
            CareerType.SCUOLA -> when (tier) {
                SchoolYearTier.TERZO_ANNO -> "Terzo anno"
                SchoolYearTier.QUARTO_ANNO -> "Quarto anno"
                SchoolYearTier.QUINTO_ANNO -> "Quinto anno"
                else -> "Primi due anni"
            }
            CareerType.UNIVERSITA -> "Il mio corso"
        }
        val finalTier = if (t == CareerType.SCUOLA_MEDIA) SchoolYearTier.SCUOLA_MEDIA else tier ?: SchoolYearTier.BIENNIO
        onCompleteSetup(
            CareerDraft(name.trim().ifBlank { fallback }, t, currentAcademicYear(), finalTier, if (t.isSchool1To10) 7.5 else 27.0),
            periodChoices(t)[period.coerceIn(periodChoices(t).indices)].second,
            chosen
        )
    }

    val visuals = LocalValutaMiVisuals.current
    Scaffold(containerColor = Color.Transparent, modifier = Modifier.background(visuals.screenWashBrush)) { padding ->
        AnimatedContent(
            targetState = step,
            transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(120)) },
            label = "onboarding",
            modifier = Modifier.fillMaxSize().padding(padding).imePadding()
        ) { current ->
            when (current) {
                0 -> WelcomeStep(
                    onChoose = {
                        if (type != it) {
                            type = it
                            period = 0
                            tier = null
                            added = emptyList()
                            chosen = usualSubjects(it).toList()
                        }
                        step = 1
                    },
                    onLoadDemoData = onLoadDemoData,
                    onRestoreBackup = onRestoreBackup
                )
                1 -> StepFrame(
                    number = 1,
                    title = if (school == CareerType.UNIVERSITA) "Cosa studi?" else "Che anno fai?",
                    confirmLabel = when {
                        school == CareerType.SCUOLA && tier == null -> "Scegli l'anno"
                        school == CareerType.SCUOLA_MEDIA && middleYear == null -> "Scegli l'anno"
                        else -> "Avanti"
                    },
                    confirmEnabled = !(school == CareerType.SCUOLA && tier == null) && !(school == CareerType.SCUOLA_MEDIA && middleYear == null),
                    onBack = { step = 0 },
                    onConfirm = { step = 2 }
                ) {
                    when (school) {
                        CareerType.SCUOLA -> SchoolYearChips(tier) { tier = it }
                        CareerType.SCUOLA_MEDIA -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            (1..3).forEach { y -> FilterChip(selected = middleYear == y, onClick = { middleYear = y }, label = { Text("$y°") }) }
                        }
                        else -> Unit
                    }
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text(if (school == CareerType.UNIVERSITA) "Corso di laurea" else "La tua classe (facoltativo)") },
                        placeholder = { Text(if (school == CareerType.UNIVERSITA) "Es. Ingegneria informatica" else if (school == CareerType.SCUOLA) "Es. 4ª B scientifico" else "Es. 2ª A") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                        modifier = Modifier.fillMaxWidth()
                    )
                    FieldLabel("Com'è diviso l'anno?")
                    val choices = periodChoices(school ?: CareerType.SCUOLA)
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        choices.forEachIndexed { index, (label, _) -> FilterChip(selected = period == index, onClick = { period = index }, label = { Text(label) }) }
                    }
                }
                else -> StepFrame(
                    number = 2,
                    title = if (school == CareerType.UNIVERSITA) "Quali esami hai?" else "Quali materie hai?",
                    confirmLabel = if (chosen.isEmpty()) "Le aggiungo dopo" else "Inizia",
                    confirmEnabled = true,
                    onBack = { step = 1 },
                    onConfirm = { finish() }
                ) {
                    SubjectsStep(school ?: CareerType.SCUOLA, chosen, added, onChosen = { chosen = it }, onAdded = { added = it })
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SubjectsStep(type: CareerType, chosen: List<String>, added: List<String>, onChosen: (List<String>) -> Unit, onAdded: (List<String>) -> Unit) {
    var text by rememberSaveable { mutableStateOf("") }
    fun add() {
        val clean = text.trim().replaceFirstChar { it.uppercase() }
        val known = (subjectChoices(type) + added).firstOrNull { it.equals(clean, ignoreCase = true) }
        if (clean.isNotEmpty()) {
            if (known == null) onAdded(added + clean)
            val target = known ?: clean
            if (target !in chosen) onChosen(chosen + target)
        }
        text = ""
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        (subjectChoices(type) + added).forEach { subject ->
            val on = subject in chosen
            FilterChip(selected = on, onClick = { onChosen(if (on) chosen - subject else chosen + subject) }, label = { Text(subject) })
        }
    }
    OutlinedTextField(
        value = text,
        onValueChange = { text = it },
        placeholder = { Text(if (type == CareerType.UNIVERSITA) "Scrivi un esame" else "Manca qualcosa? Scrivila qui") },
        singleLine = true,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { add() }),
        trailingIcon = { if (text.isNotBlank()) IconButton(onClick = { add() }) { Icon(Icons.Default.Add, contentDescription = "Aggiungi", tint = MaterialTheme.colorScheme.primary) } },
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun WelcomeStep(onChoose: (CareerType) -> Unit, onLoadDemoData: () -> Unit, onRestoreBackup: (ValutaMiBackupPayload) -> Unit) {
    var restoreError by remember { mutableStateOf<String?>(null) }
    var toRestore by remember { mutableStateOf<ValutaMiBackupPayload?>(null) }
    val pickBackup = rememberBackupPicker(onPicked = { restoreError = null; toRestore = it }, onError = { restoreError = it })
    toRestore?.let { payload ->
        RestoreBackupDialog(payload, mergesWithCurrentData = false, onConfirm = { toRestore = null; onRestoreBackup(payload) }, onDismiss = { toRestore = null })
    }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 32.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("Ciao da ValutaMi", style = MaterialTheme.typography.displaySmall)
        Text(
            "Voti, orario, verifiche e studio in un posto solo. Funziona anche senza internet.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 12.dp)
        )
        Text("Dove studi?", style = MaterialTheme.typography.titleLarge)
        SchoolCard(Icons.Default.Backpack, "Scuola media", "Dalla prima alla terza") { onChoose(CareerType.SCUOLA_MEDIA) }
        SchoolCard(Icons.AutoMirrored.Filled.MenuBook, "Scuola superiore", "Liceo, tecnico o professionale") { onChoose(CareerType.SCUOLA) }
        SchoolCard(Icons.Default.AccountBalance, "Università", "Esami, CFU e voto di laurea") { onChoose(CareerType.UNIVERSITA) }
        Column(Modifier.padding(top = 8.dp)) {
            TextButton(onClick = pickBackup) { Text("Ho già una copia dei miei dati") }
            restoreError?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(start = 12.dp)) }
            TextButton(onClick = onLoadDemoData) { Text("Dai un'occhiata con dati finti") }
        }
    }
}

@Composable
private fun SchoolCard(icon: ImageVector, title: String, subtitle: String, onClick: () -> Unit) {
    val visuals = LocalValutaMiVisuals.current
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, visuals.cardBorderColor),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(Modifier.heightIn(min = 88.dp).padding(18.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Box(Modifier.size(48.dp).background(visuals.highlightMarkerColor, RoundedCornerShape(16.dp)), contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = null, tint = visuals.onHighlightMarkerColor)
            }
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun StepFrame(
    number: Int,
    title: String,
    confirmLabel: String,
    confirmEnabled: Boolean,
    onBack: () -> Unit,
    onConfirm: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(start = 8.dp, end = 24.dp, top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Indietro") }
            Text("$number di 2", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(title, style = MaterialTheme.typography.headlineMedium)
            content()
            Text("Potrai cambiare tutto quando vuoi.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Button(onClick = onConfirm, enabled = confirmEnabled, modifier = Modifier.fillMaxWidth().padding(24.dp).heightIn(min = 54.dp)) {
            Text(confirmLabel, style = MaterialTheme.typography.titleMedium)
        }
    }
}
