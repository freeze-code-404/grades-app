package com.valutami.app.ui.screens.calendar

import android.content.ActivityNotFoundException
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Notes
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Print
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.valutami.app.data.export.TimetableExporter
import com.valutami.app.data.local.entities.CareerEntity
import com.valutami.app.data.local.entities.SubjectEntity
import com.valutami.app.data.local.entities.TimetableSlotEntity
import com.valutami.app.data.local.entities.WeekPattern
import com.valutami.app.domain.timetable.ImportedLesson
import com.valutami.app.domain.timetable.SubjectColors
import com.valutami.app.domain.timetable.SubjectMatcher
import com.valutami.app.domain.timetable.TimetableTextParser
import com.valutami.app.system.FileShareHelper
import com.valutami.app.system.TimetablePhotoReader
import com.valutami.app.ui.components.EditorSheet
import com.valutami.app.ui.components.FieldLabel
import com.valutami.app.ui.components.SubjectDot
import com.valutami.app.ui.components.SubjectPicker
import com.valutami.app.ui.components.SwitchRow
import com.valutami.app.ui.components.TimePill
import com.valutami.app.ui.components.formatMinutes
import com.valutami.app.ui.components.italianDayName
import com.valutami.app.ui.theme.LocalValutaMiVisuals
import com.valutami.app.ui.theme.parseHexColor
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

private data class DraftLesson(val key: String, val lesson: ImportedLesson, val subjectId: String?)

private enum class ImportStep { CHOOSE, TEXT, READING, REVIEW }

/** From a photo or a text to lessons the student checks before anything is saved. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TimetableImportSheet(
    career: CareerEntity,
    subjects: List<SubjectEntity>,
    existingCount: Int,
    onDismiss: () -> Unit,
    onImport: (newSubjects: List<SubjectEntity>, slots: List<TimetableSlotEntity>, replace: Boolean) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var step by rememberSaveable { mutableStateOf(ImportStep.CHOOSE) }
    var text by rememberSaveable { mutableStateOf("") }
    var problem by rememberSaveable { mutableStateOf<String?>(null) }
    var drafts by remember { mutableStateOf(emptyList<DraftLesson>()) }
    var editing by remember { mutableStateOf<DraftLesson?>(null) }
    var replace by rememberSaveable { mutableStateOf(true) }

    fun review(lessons: List<ImportedLesson>) {
        drafts = lessons.map { DraftLesson(UUID.randomUUID().toString(), it, SubjectMatcher.match(it.subjectText, subjects)?.id) }
        problem = null
        step = ImportStep.REVIEW
    }

    fun readPhoto(uri: Uri, fromCamera: Boolean) {
        step = ImportStep.READING
        scope.launch {
            try {
                val result = TimetablePhotoReader.read(context, uri)
                if (result.lessons.isNotEmpty()) {
                    review(result.lessons)
                } else {
                    text = result.rawText
                    problem = if (result.rawText.isBlank()) "Nella foto non ho trovato testo. Riprova con più luce e il foglio dritto, oppure scrivi l'orario qui."
                    else "Ho letto il testo ma non ho riconosciuto giorni e ore. Sistemalo qui sotto: scrivi il giorno e poi le materie."
                    step = ImportStep.TEXT
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                problem = "Non sono riuscito ad aprire questa immagine. Prova con un'altra."
                step = ImportStep.CHOOSE
            } finally {
                if (fromCamera) TimetablePhotoReader.deleteCapture(context)
            }
        }
    }

    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { it?.let { uri -> readPhoto(uri, false) } }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { taken ->
        if (taken) readPhoto(TimetablePhotoReader.newCaptureUri(context), true)
    }

    when (step) {
        ImportStep.CHOOSE, ImportStep.READING -> ModalBottomSheet(
            onDismissRequest = onDismiss,
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.background
        ) {
            Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 20.dp).padding(bottom = 20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Importa l'orario", style = MaterialTheme.typography.headlineSmall)
                if (step == ImportStep.READING) {
                    Column(Modifier.fillMaxWidth().padding(vertical = 32.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        CircularProgressIndicator()
                        Text("Sto leggendo l'orario…", style = MaterialTheme.typography.titleMedium)
                    }
                } else {
                    problem?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium) }
                    ChoiceRow(Icons.Default.PhotoCamera, "Scatta una foto", "Inquadra tutto il foglio, dritto e con buona luce") {
                        try {
                            camera.launch(TimetablePhotoReader.newCaptureUri(context))
                        } catch (_: ActivityNotFoundException) {
                            problem = "Su questo telefono non c'è un'app fotocamera. Scegli un'immagine dalla galleria."
                        }
                    }
                    ChoiceRow(Icons.Default.Image, "Scegli dalla galleria", "Va bene anche uno screenshot del registro") {
                        gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    }
                    ChoiceRow(Icons.AutoMirrored.Filled.Notes, "Scrivi o incolla", "Anche una tabella copiata da Excel") { step = ImportStep.TEXT }
                    Text("Le foto vengono lette sul telefono e non sono inviate a nessuno.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        ImportStep.TEXT -> {
            val found = remember(text) { TimetableTextParser.parse(text) }
            EditorSheet(
                title = "Scrivi il tuo orario",
                confirmLabel = if (found.isEmpty()) "Scrivi almeno un giorno" else "Controlla ${lessonsLabel(found.size)}",
                confirmEnabled = found.isNotEmpty(),
                onConfirm = { review(found) },
                onDismiss = { step = ImportStep.CHOOSE }
            ) {
                problem?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium) }
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    placeholder = { Text("Lunedì\n8:00-9:00 Italiano aula 12\n9:00-10:00 Matematica\n\nMartedì: storia, inglese, scienze") },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 220.dp, max = 360.dp)
                )
                Text("Se non scrivi le ore, parto dalle 8:00 con lezioni da un'ora: potrai correggerle.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        ImportStep.REVIEW -> EditorSheet(
            title = "È tutto giusto?",
            confirmLabel = if (drafts.isEmpty()) "Nessuna lezione" else "Importa ${lessonsLabel(drafts.size)}",
            confirmEnabled = drafts.isNotEmpty(),
            onConfirm = {
                val (created, slots) = buildEntities(career, subjects, drafts)
                onImport(created, slots, replace && existingCount > 0)
            },
            onDismiss = { step = ImportStep.CHOOSE }
        ) {
            if (drafts.any { it.lesson.timeGuessed }) {
                GuessedTimesCard(drafts) { drafts = it }
            }
            val unknown = drafts.filter { it.subjectId == null }.map { it.lesson.subjectText }.distinctBy(SubjectMatcher::normalize)
            if (unknown.isNotEmpty()) {
                Text(
                    (if (unknown.size == 1) "Creerò la materia " else "Creerò le materie ") + unknown.joinToString(", ") + ". Tocca una lezione per abbinarla a una che hai già.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            drafts.sortedWith(compareBy({ it.lesson.dayOfWeek }, { it.lesson.startMinute })).groupBy { it.lesson.dayOfWeek }.forEach { (day, list) ->
                FieldLabel(italianDayName(day))
                list.forEach { draft ->
                    val subject = subjects.firstOrNull { it.id == draft.subjectId }
                    DraftRow(draft, subject, onClick = { editing = draft }, onRemove = { drafts = drafts - draft })
                }
            }
            if (existingCount > 0) {
                SwitchRow("Sostituisci l'orario attuale", replace, { replace = it }, if (replace) "Le ${lessonsLabel(existingCount)} di adesso verranno tolte" else "Le nuove lezioni si aggiungono a quelle di adesso")
            }
        }
    }

    editing?.let { draft ->
        DraftEditor(draft, subjects, onDismiss = { editing = null }) { changed ->
            // Fixing one misread name fixes it everywhere.
            val same = SubjectMatcher.normalize(draft.lesson.subjectText)
            drafts = drafts.map {
                when {
                    it.key == draft.key -> changed
                    it.subjectId == draft.subjectId && SubjectMatcher.normalize(it.lesson.subjectText) == same ->
                        it.copy(subjectId = changed.subjectId, lesson = it.lesson.copy(subjectText = changed.lesson.subjectText))
                    else -> it
                }
            }
            editing = null
        }
    }
}

private fun lessonsLabel(count: Int) = if (count == 1) "1 lezione" else "$count lezioni"

private fun buildEntities(career: CareerEntity, subjects: List<SubjectEntity>, drafts: List<DraftLesson>): Pair<List<SubjectEntity>, List<TimetableSlotEntity>> {
    val created = linkedMapOf<String, SubjectEntity>()
    val slots = drafts.map { draft ->
        val subjectId = draft.subjectId ?: created.getOrPut(SubjectMatcher.normalize(draft.lesson.subjectText)) {
            val name = draft.lesson.subjectText.lowercase().replaceFirstChar { it.uppercase() }
            SubjectEntity(
                id = UUID.randomUUID().toString(),
                careerId = career.id,
                name = name,
                shortCode = name.filter { it.isLetter() }.take(3).uppercase(),
                colorHex = SubjectColors.next(subjects.map { it.colorHex } + created.values.map { it.colorHex }),
                targetGrade = if (career.type.isSchool1To10) 7.0 else 27.0
            )
        }.id
        TimetableSlotEntity(
            id = UUID.randomUUID().toString(),
            careerId = career.id,
            subjectId = subjectId,
            dayOfWeek = draft.lesson.dayOfWeek,
            startMinuteOfDay = draft.lesson.startMinute,
            endMinuteOfDay = draft.lesson.endMinute,
            room = draft.lesson.room
        )
    }
    return created.values.toList() to slots
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GuessedTimesCard(drafts: List<DraftLesson>, onChange: (List<DraftLesson>) -> Unit) {
    val visuals = LocalValutaMiVisuals.current
    val original = remember { drafts.associate { it.key to it.lesson } }
    var first by remember { mutableIntStateOf(TimetableTextParser.DEFAULT_FIRST_LESSON) }
    var length by remember { mutableIntStateOf(60) }
    fun apply() = onChange(
        drafts.map { draft ->
            val base = original[draft.key]?.takeIf { it.timeGuessed } ?: return@map draft
            fun move(minute: Int) = first + (minute - TimetableTextParser.DEFAULT_FIRST_LESSON) * length / 60
            draft.copy(lesson = draft.lesson.copy(startMinute = move(base.startMinute), endMinute = move(base.endMinute)))
        }
    )
    Surface(shape = RoundedCornerShape(16.dp), color = visuals.highlightMarkerColor.copy(alpha = if (visuals.isDark) 0.25f else 0.45f)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Non ho trovato le ore. A che ora inizi?", style = MaterialTheme.typography.titleMedium)
            TimePill(first, onChange = { first = it; apply() }, description = "Inizio della prima ora")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(50, 55, 60).forEach { m ->
                    FilterChip(selected = length == m, onClick = { length = m; apply() }, label = { Text("Ore da $m min") })
                }
            }
        }
    }
}

@Composable
private fun DraftRow(draft: DraftLesson, subject: SubjectEntity?, onClick: () -> Unit, onRemove: () -> Unit) {
    val visuals = LocalValutaMiVisuals.current
    Surface(onClick = onClick, shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, visuals.cardBorderColor), modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(start = 14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("${formatMinutes(draft.lesson.startMinute)}–${formatMinutes(draft.lesson.endMinute)}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            SubjectDot(subject?.let { parseHexColor(it.colorHex) } ?: MaterialTheme.colorScheme.outline, 10)
            Column(Modifier.weight(1f)) {
                Text(subject?.name ?: draft.lesson.subjectText, style = MaterialTheme.typography.titleSmall)
                val note = listOfNotNull(draft.lesson.room.ifBlank { null }, "nuova materia".takeIf { subject == null })
                if (note.isNotEmpty()) Text(note.joinToString(" • "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            IconButton(onClick = onRemove) { Icon(Icons.Default.Close, contentDescription = "Togli questa lezione", modifier = Modifier.size(20.dp)) }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DraftEditor(draft: DraftLesson, subjects: List<SubjectEntity>, onDismiss: () -> Unit, onSave: (DraftLesson) -> Unit) {
    var subjectId by remember { mutableStateOf(draft.subjectId) }
    var name by remember { mutableStateOf(draft.lesson.subjectText) }
    var day by remember { mutableIntStateOf(draft.lesson.dayOfWeek) }
    var start by remember { mutableIntStateOf(draft.lesson.startMinute) }
    var end by remember { mutableIntStateOf(draft.lesson.endMinute) }
    var room by remember { mutableStateOf(draft.lesson.room) }
    EditorSheet(
        title = "Correggi la lezione",
        confirmLabel = "Fatto",
        confirmEnabled = end > start && (subjectId != null || name.isNotBlank()),
        onDismiss = onDismiss,
        onConfirm = { onSave(draft.copy(subjectId = subjectId, lesson = ImportedLesson(day, start, end, name.trim(), room.trim()))) }
    ) {
        if (subjects.isNotEmpty()) {
            FieldLabel("Materia")
            SubjectPicker(subjects, subjectId, onSelect = { subjectId = it }, allowNone = true)
        }
        if (subjectId == null) OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Nome della nuova materia") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            (1..6).forEach { d -> FilterChip(selected = day == d, onClick = { day = d }, label = { Text(italianDayName(d, short = true)) }) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            TimePill(start, onChange = { start = it }, description = "Inizio")
            Text("–")
            TimePill(end, onChange = { end = it }, description = "Fine")
        }
        OutlinedTextField(value = room, onValueChange = { room = it }, label = { Text("Aula (facoltativa)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
    }
}

@Composable
private fun ChoiceRow(icon: ImageVector, title: String, subtitle: String, trailing: (@Composable () -> Unit)? = null, onClick: () -> Unit) {
    val visuals = LocalValutaMiVisuals.current
    Surface(onClick = onClick, shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, visuals.cardBorderColor), modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.heightIn(min = 72.dp).padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(28.dp))
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            trailing?.invoke()
        }
    }
}

private enum class ExportFormat(val title: String, val subtitle: String, val mime: String, val icon: ImageVector) {
    PDF("PDF", "Un foglio A4 da condividere o conservare", "application/pdf", Icons.Default.PictureAsPdf),
    IMAGE("Immagine", "Perfetta per la chat di classe", "image/png", Icons.Default.Image),
    EXCEL("Excel", "Una tabella che puoi modificare", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", Icons.Default.GridOn)
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TimetableExportSheet(career: CareerEntity, slots: List<TimetableSlotEntity>, subjects: Map<String, SubjectEntity>, onDismiss: () -> Unit, onMessage: (String) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val alternates = remember(slots) { slots.any { it.weekPattern != WeekPattern.EVERY_WEEK } }
    var week by rememberSaveable { mutableStateOf<WeekPattern?>(null) }
    var pendingSave by remember { mutableStateOf<File?>(null) }
    val chosen = slots.filter { week == null || it.weekPattern == WeekPattern.EVERY_WEEK || it.weekPattern == week }
    val title = "Orario ${career.name}" + (week?.let { " • ${it.labelIt}" } ?: "")

    suspend fun build(format: ExportFormat): File = withContext(Dispatchers.IO) {
        when (format) {
            ExportFormat.PDF -> TimetableExporter.exportPdf(context, title, chosen, subjects)
            ExportFormat.IMAGE -> TimetableExporter.exportImage(context, title, chosen, subjects)
            ExportFormat.EXCEL -> TimetableExporter.exportXlsx(context, title, chosen, subjects)
        }
    }

    fun run(action: suspend () -> Unit) = scope.launch {
        try {
            action()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            onMessage("Esportazione non riuscita. Riprova.")
        }
    }

    val save = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val target = result.data?.data
        val file = pendingSave
        pendingSave = null
        if (target != null && file != null) run {
            withContext(Dispatchers.IO) {
                context.contentResolver.openOutputStream(target)!!.use { out -> file.inputStream().use { it.copyTo(out) } }
            }
            onMessage("Orario salvato sul telefono.")
            onDismiss()
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = MaterialTheme.colorScheme.background) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = 20.dp).padding(bottom = 20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Esporta l'orario", style = MaterialTheme.typography.headlineSmall)
            if (alternates) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(null to "A e B insieme", WeekPattern.WEEK_A to "Settimana A", WeekPattern.WEEK_B to "Settimana B").forEach { (value, label) ->
                        FilterChip(selected = week == value, onClick = { week = value }, label = { Text(label) })
                    }
                }
            }
            ExportFormat.entries.forEach { format ->
                ChoiceRow(
                    format.icon, format.title, format.subtitle,
                    trailing = {
                        IconButton(onClick = {
                            run {
                                val file = build(format)
                                pendingSave = file
                                save.launch(ActivityResultContracts.CreateDocument(format.mime).createIntent(context, file.name))
                            }
                        }) { Icon(Icons.Default.Download, contentDescription = "Salva ${format.title} sul telefono") }
                    }
                ) { run { FileShareHelper.shareFile(context, build(format), format.mime, title); onDismiss() } }
            }
            ChoiceRow(Icons.Default.Print, "Stampa", "Con una stampante collegata al telefono") {
                run { TimetableExporter.print(context, build(ExportFormat.PDF)); onDismiss() }
            }
            Spacer(Modifier.height(4.dp))
        }
    }
}
