package com.valutami.app.ui.components

import com.valutami.app.domain.help.HelpTopic
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.valutami.app.data.local.entities.AgendaEventEntity
import com.valutami.app.data.local.entities.AgendaEventType
import com.valutami.app.data.local.entities.SubjectEntity
import com.valutami.app.domain.planner.Readiness
import com.valutami.app.domain.planner.StudyCalendar
import com.valutami.app.domain.planner.StudyPhase
import com.valutami.app.domain.planner.StudyPlanGenerator
import com.valutami.app.domain.planner.StudyPlanIds
import com.valutami.app.domain.planner.StudyPlanRequest
import com.valutami.app.domain.planner.StudyPlanStep
import com.valutami.app.ui.theme.LocalValutaMiVisuals
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

/** Topics of a subject still to be studied, from the checklist in its page. */
fun openTopics(subject: SubjectEntity?): List<String> = subject?.syllabusNotes.orEmpty().lines()
    .filter { it.isNotBlank() && !it.startsWith("1|") }
    .map { it.removePrefix("0|").trim() }
    .filter { it.isNotEmpty() }

/** [testId] is null for a test that is not in the agenda yet. */
data class StudyPlanChoice(
    val subjectId: String?,
    val testTitle: String,
    val testId: String?,
    val testEpochDay: Long,
    val isOral: Boolean,
    val steps: List<StudyPlanStep>
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StudyPlanSheet(
    subjects: List<SubjectEntity>,
    events: List<AgendaEventEntity>,
    calendarFor: (replacingPlanKey: String?) -> StudyCalendar,
    onDismiss: () -> Unit,
    onApply: (StudyPlanChoice) -> Unit
) {
    val today = remember { LocalDate.now() }
    val tests = remember(events) {
        events.filter { it.type.isGradable && !it.isCompleted && it.dateEpochDay > today.toEpochDay() }.sortedBy { it.dateEpochDay }.take(8)
    }
    var testId by remember { mutableStateOf(tests.singleOrNull()?.id) }
    var other by remember { mutableStateOf(tests.isEmpty()) }
    var title by remember { mutableStateOf("") }
    var subjectId by remember { mutableStateOf<String?>(null) }
    var oral by remember { mutableStateOf(false) }
    var dateEpochDay by remember { mutableLongStateOf(today.plusDays(7).toEpochDay()) }
    var readiness by remember { mutableStateOf(Readiness.HALFWAY) }
    var minutes by remember { mutableFloatStateOf(60f) }
    var restDays by remember { mutableStateOf(emptySet<DayOfWeek>()) }
    var startMinute by remember { mutableIntStateOf(StudyCalendar.DEFAULT_START) }
    var newTopic by remember { mutableStateOf("") }

    val test = tests.firstOrNull { it.id == testId }?.takeIf { !other }
    val subject = subjects.firstOrNull { it.id == (if (other) subjectId else test?.subjectId) }
    val suggested = remember(subject?.id) { openTopics(subject) }
    var topics by remember(subject?.id, testId, other) { mutableStateOf(emptyList<String>()) }
    val examTitle = if (other) title.trim().ifBlank { subject?.name.orEmpty() } else test?.title.orEmpty()
    val ready = if (other) examTitle.isNotBlank() && dateEpochDay > today.toEpochDay() else test != null
    val hasOldPlan = remember(events, test?.id) { test != null && events.any { StudyPlanIds.keyOf(it.id) == test.id && !it.isCompleted } }

    val plan = remember(test, other, examTitle, dateEpochDay, topics, readiness, minutes, restDays, startMinute, oral, events) {
        if (!ready) return@remember null
        StudyPlanGenerator.generate(
            StudyPlanRequest(
                examTitle = examTitle,
                examDate = LocalDate.ofEpochDay(if (other) dateEpochDay else test!!.dateEpochDay),
                topics = topics,
                isOral = if (other) oral else test!!.type == AgendaEventType.INTERROGAZIONE,
                readiness = readiness,
                maxMinutesPerDay = minutes.toInt(),
                restDays = restDays,
                preferredStartMinute = startMinute
            ),
            calendarFor(test?.id),
            test?.id
        )
    }
    var removed by remember(plan) { mutableStateOf(emptySet<StudyPlanStep>()) }
    val chosen = plan?.steps.orEmpty().filter { it !in removed }

    fun addTopic() {
        val clean = newTopic.trim()
        if (clean.isNotEmpty() && topics.none { it.equals(clean, ignoreCase = true) }) topics = topics + clean
        newTopic = ""
    }

    EditorSheet(
        title = "Piano di studio",
        help = HelpTopic.STUDY_PLAN,
        confirmLabel = when {
            other && examTitle.isBlank() -> "Scegli la materia"
            other && !ready -> "Scegli una data futura"
            !ready -> "Scegli la prova"
            chosen.isEmpty() -> "Nessuna sessione"
            chosen.size == 1 -> "Aggiungi 1 sessione"
            else -> "Aggiungi ${chosen.size} sessioni"
        },
        confirmEnabled = ready && chosen.isNotEmpty(),
        onConfirm = { onApply(StudyPlanChoice(subject?.id, examTitle, test?.id, test?.dateEpochDay ?: dateEpochDay, oral, chosen)) },
        onDismiss = onDismiss
    ) {
        FieldLabel("Per quale prova?")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            tests.forEach { ev ->
                FilterChip(
                    selected = !other && testId == ev.id,
                    onClick = { testId = ev.id; other = false },
                    label = { Text("${ev.title}, ${friendlyDate(LocalDate.ofEpochDay(ev.dateEpochDay), today).lowercase()}") }
                )
            }
            FilterChip(selected = other, onClick = { other = true }, label = { Text("Un'altra prova") })
        }
        if (other) {
            if (subjects.isNotEmpty()) SubjectPicker(subjects, subjectId, { subjectId = it })
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text(if (subject == null) "Che prova è?" else "Che prova è? (facoltativo)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                modifier = Modifier.fillMaxWidth()
            )
            DatePill(dateEpochDay, { dateEpochDay = it }, quickChoices = true)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = !oral, onClick = { oral = false }, label = { Text("Scritta") })
                FilterChip(selected = oral, onClick = { oral = true }, label = { Text("Orale") })
            }
        }

        // One question at a time: the rest makes sense only once the test is known.
        if (!ready) return@EditorSheet

        FieldLabel("Cosa devi studiare?", help = HelpTopic.SYLLABUS)
        val shown = (suggested + topics).distinctBy { it.lowercase() }
        if (shown.isNotEmpty()) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                shown.forEach { topic ->
                    val on = topic in topics
                    FilterChip(selected = on, onClick = { topics = if (on) topics - topic else topics + topic }, label = { Text(topic) })
                }
            }
        }
        OutlinedTextField(
            value = newTopic,
            onValueChange = { newTopic = it },
            placeholder = { Text("Aggiungi un argomento") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { addTopic() }),
            trailingIcon = {
                if (newTopic.isNotBlank()) {
                    IconButton(onClick = { addTopic() }) { Icon(Icons.Default.Add, contentDescription = "Aggiungi argomento", tint = MaterialTheme.colorScheme.primary) }
                }
            },
            modifier = Modifier.fillMaxWidth()
        )

        FieldLabel("A che punto sei?")
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Readiness.entries.forEach { r -> FilterChip(selected = readiness == r, onClick = { readiness = r }, label = { Text(r.labelIt) }) }
        }

        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            FieldLabel("Al massimo ogni giorno", Modifier.weight(1f))
            Text(minutesLabel(minutes.toInt()), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
        Slider(
            value = minutes,
            onValueChange = { minutes = Math.round(it / 10f) * 10f },
            valueRange = 20f..150f,
            modifier = Modifier.semantics { contentDescription = "Minuti di studio al giorno"; stateDescription = minutesLabel(minutes.toInt()) }
        )

        MoreOptions("Orari e giorni liberi") {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                FieldLabel("Non prima delle")
                TimePill(startMinute, { startMinute = it }, description = "Non prima delle")
            }
            FieldLabel("Giorni in cui non studi")
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                DayOfWeek.entries.forEach { d ->
                    FilterChip(
                        selected = d in restDays,
                        onClick = { restDays = if (d in restDays) restDays - d else restDays + d },
                        label = { Text(d.getDisplayName(TextStyle.SHORT, Locale.ITALIAN)) }
                    )
                }
            }
        }

        if (plan != null) {
            Text("Il tuo piano", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(top = 4.dp))
            if (hasOldPlan) PlanNote("Hai già un piano per questa prova: le sessioni da fare verranno sostituite.")
            plan.notes.forEach { PlanNote(it) }
            chosen.groupBy { it.dateEpochDay }.forEach { (day, daySteps) ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        friendlyDate(LocalDate.ofEpochDay(day), today).replaceFirstChar { it.uppercase() },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        minutesLabel(daySteps.sumOf { it.durationMinutes }),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                daySteps.forEach { step -> PlanStepRow(step) { removed = removed + step } }
            }
        }
    }
}

@Composable
private fun PlanNote(text: String) {
    Surface(color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f), shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
        Text(text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(12.dp))
    }
}

@Composable
private fun PlanStepRow(step: StudyPlanStep, onRemove: () -> Unit) {
    val visuals = LocalValutaMiVisuals.current
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, visuals.cardBorderColor),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(Modifier.padding(start = 14.dp, top = 8.dp, bottom = 8.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.width(4.dp).height(36.dp).clip(RoundedCornerShape(2.dp)).background(phaseColor(step.phase)))
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text(step.title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                Text(
                    "${step.startMinuteOfDay?.let { formatMinutes(it) } ?: "Quando riesci"}, ${minutesLabel(step.durationMinutes)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = onRemove) {
                Icon(Icons.Default.Close, contentDescription = "Togli ${step.title}", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
            }
        }
    }
}

@Composable
private fun phaseColor(phase: StudyPhase): Color = when (phase) {
    StudyPhase.LEARN -> MaterialTheme.colorScheme.primary
    StudyPhase.PRACTICE -> LocalValutaMiVisuals.current.successColor
    StudyPhase.REVIEW -> LocalValutaMiVisuals.current.warningColor
    StudyPhase.REHEARSAL -> MaterialTheme.colorScheme.error
    StudyPhase.EVE -> MaterialTheme.colorScheme.outline
}

fun minutesLabel(minutes: Int): String = when {
    minutes < 60 -> "$minutes min"
    minutes % 60 == 0 -> if (minutes == 60) "1 ora" else "${minutes / 60} ore"
    else -> "${minutes / 60} h ${minutes % 60} min"
}

/** A planned study session, ready to be started or ticked off. */
@Composable
fun StudySessionRow(event: AgendaEventEntity, subject: SubjectEntity?, onDone: () -> Unit, onStart: () -> Unit, onOpen: () -> Unit) {
    val visuals = LocalValutaMiVisuals.current
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable(onClick = onOpen).padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onDone) {
            Icon(Icons.Default.RadioButtonUnchecked, contentDescription = "Segna come fatto: ${event.title}", tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Column(Modifier.weight(1f).padding(end = 10.dp)) {
            Text(event.title, style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(
                listOfNotNull(event.startMinuteOfDay?.let { formatMinutes(it) }, minutesLabel(event.estimatedMinutes), subject?.name).joinToString(" • "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        FilledIconButton(
            onClick = onStart,
            colors = IconButtonDefaults.filledIconButtonColors(containerColor = visuals.inkPillColor, contentColor = visuals.onInkPillColor)
        ) {
            Icon(Icons.Default.PlayArrow, contentDescription = "Avvia il timer: ${event.title}")
        }
    }
}
