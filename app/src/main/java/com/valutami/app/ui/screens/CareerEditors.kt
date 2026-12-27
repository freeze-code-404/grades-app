package com.valutami.app.ui.screens

import com.valutami.app.domain.help.HelpTopic
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.valutami.app.data.local.entities.AcademicPeriodEntity
import com.valutami.app.data.local.entities.AttendanceRecordEntity
import com.valutami.app.data.local.entities.AttendanceType
import com.valutami.app.data.local.entities.CareerEntity
import com.valutami.app.data.local.entities.CareerType
import com.valutami.app.data.local.entities.CategoryAverageMode
import com.valutami.app.data.local.entities.SchoolYearTier
import com.valutami.app.data.local.entities.SubjectEntity
import com.valutami.app.ui.components.DatePill
import com.valutami.app.ui.components.EditorSheet
import com.valutami.app.ui.components.FieldLabel
import com.valutami.app.ui.components.MoreOptions
import com.valutami.app.ui.components.SliderRow
import com.valutami.app.ui.components.StepperRow
import com.valutami.app.ui.components.SubjectPicker
import com.valutami.app.ui.components.SwitchRow
import com.valutami.app.ui.components.plainNumber
import com.valutami.app.ui.theme.SubjectColorPalette
import com.valutami.app.ui.theme.parseHexColor
import java.time.LocalDate
import java.util.UUID
import kotlin.math.roundToInt

private val sentences = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SubjectEditor(
    careerId: String,
    isUniversity: Boolean,
    periods: List<AcademicPeriodEntity>,
    suggestedColor: String,
    existing: SubjectEntity? = null,
    onDismiss: () -> Unit,
    onSave: (SubjectEntity) -> Unit
) {
    var name by remember { mutableStateOf(existing?.name.orEmpty()) }
    var teacher by remember { mutableStateOf(existing?.teacherName.orEmpty()) }
    var teacherEmail by remember { mutableStateOf(existing?.teacherEmail.orEmpty()) }
    var room by remember { mutableStateOf(existing?.defaultRoom.orEmpty()) }
    var building by remember { mutableStateOf(existing?.building.orEmpty()) }
    var target by remember { mutableFloatStateOf(existing?.targetGrade?.toFloat() ?: if (isUniversity) 27f else 7.5f) }
    var cfu by remember { mutableIntStateOf(existing?.cfu ?: 6) }
    var countsInAverage by remember { mutableStateOf(existing?.countsInAverage ?: true) }
    var maxAbsences by remember { mutableFloatStateOf(existing?.maxAbsencesCount?.toFloat() ?: 20f) }
    var minAttendance by remember { mutableFloatStateOf(existing?.minAttendancePercent?.toFloat() ?: 75f) }
    var color by remember { mutableStateOf(existing?.colorHex ?: suggestedColor) }
    var periodId by remember { mutableStateOf(existing?.periodId ?: periods.firstOrNull()?.id) }

    EditorSheet(
        title = when {
            existing != null -> "Modifica ${existing.name}"
            isUniversity -> "Nuovo esame"
            else -> "Nuova materia"
        },
        confirmLabel = if (name.isBlank()) "Scrivi il nome" else if (existing == null) "Aggiungi" else "Salva",
        confirmEnabled = name.isNotBlank(),
        onConfirm = {
            val clean = name.trim()
            // The short code follows the name, unless it had been chosen otherwise.
            val code = existing?.shortCode?.takeIf { existing.name == clean } ?: clean.take(3).uppercase()
            onSave(
                (existing ?: SubjectEntity(id = UUID.randomUUID().toString(), careerId = careerId, name = clean, shortCode = code, colorHex = color)).copy(
                    periodId = periodId.takeIf { isUniversity },
                    name = clean,
                    shortCode = code,
                    colorHex = color,
                    teacherName = teacher.trim(),
                    teacherEmail = teacherEmail.trim(),
                    defaultRoom = room.trim(),
                    building = building.trim(),
                    targetGrade = target.toDouble(),
                    cfu = cfu,
                    countsInAverage = countsInAverage,
                    maxAbsencesCount = maxAbsences.roundToInt(),
                    minAttendancePercent = minAttendance.roundToInt()
                )
            )
        },
        onDismiss = onDismiss
    ) {
        OutlinedTextField(name, { name = it }, label = { Text("Nome") }, singleLine = true, keyboardOptions = sentences, modifier = Modifier.fillMaxWidth())
        FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            (listOf(color) + SubjectColorPalette).distinct().take(16).forEach { hex ->
                val chosen = hex == color
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .clickable { color = hex }
                        .semantics { contentDescription = "Colore"; selected = chosen }
                ) {
                    Box(Modifier.size(if (chosen) 36.dp else 28.dp).clip(CircleShape).background(parseHexColor(hex)), contentAlignment = Alignment.Center) {
                        if (chosen) Icon(Icons.Default.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
                    }
                }
            }
        }
        if (isUniversity) {
            SliderRow("Voto che vuoi", plainNumber(target.toDouble()), target, 18f..30f, 11) { target = it.roundToInt().toFloat() }
            StepperRow("CFU", "$cfu", { cfu-- }, { cfu++ }, cfu > 1, cfu < 60)
            if (periods.size > 1) {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    periods.forEach { p -> FilterChip(selected = periodId == p.id, onClick = { periodId = p.id }, label = { Text(p.name) }) }
                }
            }
        } else {
            SliderRow("Media che vuoi", plainNumber(target.toDouble()), target, 5f..10f, 9) { target = (it * 2).roundToInt() / 2f }
        }
        OutlinedTextField(teacher, { teacher = it }, label = { Text("Prof (facoltativo)") }, singleLine = true, keyboardOptions = sentences, modifier = Modifier.fillMaxWidth())
        MoreOptions(initiallyOpen = room.isNotEmpty() || teacherEmail.isNotEmpty() || building.isNotEmpty()) {
            OutlinedTextField(
                teacherEmail, { teacherEmail = it }, label = { Text("Email del prof") }, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email), modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(room, { room = it }, label = { Text("Aula") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(building, { building = it }, label = { Text("Edificio o piano") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            if (isUniversity) {
                SwitchRow("Conta nella media", countsInAverage, { countsInAverage = it })
                SliderRow("Presenze obbligatorie", "${minAttendance.roundToInt()}%", minAttendance, 0f..100f, 19) { minAttendance = (it / 5).roundToInt() * 5f }
            } else {
                SliderRow("Limite di assenze", "${maxAbsences.roundToInt()} ore", maxAbsences, 5f..100f, 18) { maxAbsences = (it / 5).roundToInt() * 5f }
            }
        }
    }
}

@Composable
fun AttendanceEditor(
    careerId: String,
    isUniversity: Boolean,
    subjects: List<SubjectEntity>,
    existing: AttendanceRecordEntity? = null,
    onDismiss: () -> Unit,
    onSave: (AttendanceRecordEntity) -> Unit
) {
    var type by remember { mutableStateOf(existing?.type ?: if (isUniversity) AttendanceType.PRESENZA_LEZIONE else AttendanceType.ASSENZA) }
    var subjectId by remember { mutableStateOf(existing?.subjectId) }
    var hours by remember { mutableFloatStateOf(existing?.hoursOrSlots?.toFloat() ?: if (isUniversity) 2f else 5f) }
    var dateEpochDay by remember { mutableLongStateOf(existing?.dateEpochDay ?: LocalDate.now().toEpochDay()) }
    var justified by remember { mutableStateOf(existing?.isJustified ?: false) }
    var notes by remember { mutableStateOf(existing?.notes.orEmpty()) }
    val types = AttendanceType.entries.filter { isUniversity || it != AttendanceType.PRESENZA_LEZIONE || it == type }

    EditorSheet(
        title = if (existing == null) "Cosa è successo?" else "Modifica",
        help = HelpTopic.ABSENCES,
        confirmLabel = "Salva",
        confirmEnabled = true,
        onConfirm = {
            onSave(
                (existing ?: AttendanceRecordEntity(id = UUID.randomUUID().toString(), careerId = careerId, dateEpochDay = dateEpochDay, type = type)).copy(
                    subjectId = subjectId,
                    dateEpochDay = dateEpochDay,
                    type = type,
                    hoursOrSlots = hours.toDouble(),
                    isJustified = justified || type == AttendanceType.PRESENZA_LEZIONE,
                    notes = notes.trim()
                )
            )
        },
        onDismiss = onDismiss
    ) {
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            types.forEach { t -> FilterChip(selected = type == t, onClick = { type = t }, label = { Text(t.labelIt) }) }
        }
        FieldLabel("Quando")
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DatePill(dateEpochDay, { dateEpochDay = it })
            val yesterday = LocalDate.now().minusDays(1).toEpochDay()
            if (dateEpochDay != yesterday) FilterChip(selected = false, onClick = { dateEpochDay = yesterday }, label = { Text("Ieri") })
        }
        StepperRow(
            if (type == AttendanceType.PRESENZA_LEZIONE) "Ore di lezione" else "Ore perse",
            plainNumber(hours.toDouble()),
            onLess = { hours -= 0.5f }, onMore = { hours += 0.5f }, canLess = hours > 0.5f, canMore = hours < 12f
        )
        if (type != AttendanceType.PRESENZA_LEZIONE) SwitchRow("Già giustificata", justified, { justified = it })
        if (subjects.isNotEmpty()) {
            FieldLabel(if (isUniversity) "Corso" else "Solo una materia? (facoltativo)")
            SubjectPicker(subjects, subjectId, { subjectId = it }, allowNone = true)
        }
        OutlinedTextField(notes, { notes = it }, label = { Text("Note (facoltative)") }, keyboardOptions = sentences, modifier = Modifier.fillMaxWidth())
    }
}

@Composable
fun AbsenceLimitEditor(career: CareerEntity, onDismiss: () -> Unit, onSave: (hours: Double, percent: Double) -> Unit) {
    var hours by remember { mutableFloatStateOf(career.annualSchoolHours.toFloat()) }
    var percent by remember { mutableFloatStateOf(career.maxAbsencePercent.toFloat()) }
    EditorSheet(
        title = "Quante ore puoi perdere",
        help = HelpTopic.ABSENCES,
        confirmLabel = "Salva",
        confirmEnabled = true,
        onConfirm = { onSave(hours.toDouble(), percent.toDouble()) },
        onDismiss = onDismiss
    ) {
        SliderRow("Ore di lezione in un anno", "${hours.roundToInt()}", hours, 800f..1400f, 119) { hours = (it / 5).roundToInt() * 5f }
        SliderRow("Assenze permesse", "${percent.roundToInt()}%", percent, 5f..50f, 44) { percent = it.roundToInt().toFloat() }
        Text(
            "In un anno puoi perdere fino a ${(hours * percent / 100).toInt()} ore. Di solito il limite è un quarto delle ore: se non sai quante sono, chiedi in segreteria.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/** The year of study, asked in words: school credits exist only in the last three years. */
@Composable
fun SchoolYearChips(tier: SchoolYearTier?, onChange: (SchoolYearTier) -> Unit) {
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(
            SchoolYearTier.BIENNIO to "1° o 2°", SchoolYearTier.TERZO_ANNO to "3°",
            SchoolYearTier.QUARTO_ANNO to "4°", SchoolYearTier.QUINTO_ANNO to "5°"
        ).forEach { (value, label) -> FilterChip(selected = tier == value, onClick = { onChange(value) }, label = { Text(label) }) }
    }
}

fun currentAcademicYear(today: LocalDate = LocalDate.now()): String {
    val start = if (today.monthValue < 8) today.year - 1 else today.year
    return "$start/${start + 1}"
}

data class CareerDraft(val name: String, val type: CareerType, val year: String, val tier: SchoolYearTier, val target: Double)

@Composable
fun CareerEditor(existing: CareerEntity?, onDismiss: () -> Unit, onSave: (CareerDraft) -> Unit) {
    var type by remember { mutableStateOf(existing?.type) }
    var name by remember { mutableStateOf(existing?.name.orEmpty()) }
    var year by remember { mutableStateOf(existing?.academicYearLabel ?: currentAcademicYear()) }
    var tier by remember { mutableStateOf(existing?.schoolYearTier?.takeIf { it != SchoolYearTier.SCUOLA_MEDIA }) }
    val university = type == CareerType.UNIVERSITA
    var target by remember(university) { mutableFloatStateOf(existing?.targetAverage?.toFloat() ?: if (university) 27f else 7.5f) }
    val needsTier = type == CareerType.SCUOLA && tier == null

    EditorSheet(
        title = if (existing == null) "Nuovo percorso" else "Modifica percorso",
        help = HelpTopic.CAREER,
        confirmLabel = when {
            type == null -> "Scegli la scuola"
            needsTier -> "Scegli l'anno"
            name.isBlank() -> "Scrivi un nome"
            existing == null -> "Crea"
            else -> "Salva"
        },
        confirmEnabled = type != null && !needsTier && name.isNotBlank(),
        onConfirm = {
            val chosen = type ?: return@EditorSheet
            onSave(CareerDraft(name.trim(), chosen, year.trim(), if (chosen == CareerType.SCUOLA_MEDIA) SchoolYearTier.SCUOLA_MEDIA else tier ?: SchoolYearTier.BIENNIO, target.toDouble()))
        },
        onDismiss = onDismiss
    ) {
        if (existing == null) {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(CareerType.SCUOLA_MEDIA, CareerType.SCUOLA, CareerType.UNIVERSITA).forEach { t ->
                    FilterChip(selected = type == t, onClick = { type = t }, label = { Text(t.labelIt) })
                }
            }
        }
        if (type == CareerType.SCUOLA) {
            FieldLabel("Che anno fai?", help = HelpTopic.CREDITS)
            SchoolYearChips(tier) { tier = it }
        }
        OutlinedTextField(
            name, { name = it }, label = { Text("Nome") }, singleLine = true, keyboardOptions = sentences,
            placeholder = { Text(if (university) "Es. Ingegneria informatica" else if (type == CareerType.SCUOLA_MEDIA) "Es. 2ª A" else "Es. 4ª B") },
            modifier = Modifier.fillMaxWidth()
        )
        if (university) SliderRow("Media che vuoi", plainNumber(target.toDouble()), target, 18f..30f, 23) { target = (it * 2).roundToInt() / 2f }
        else SliderRow("Media che vuoi", plainNumber(target.toDouble()), target, 5f..10f, 9) { target = (it * 2).roundToInt() / 2f }
        MoreOptions("Anno scolastico: $year") {
            OutlinedTextField(year, { year = it }, label = { Text("Anno") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        }
    }
}

/** How marks become an average: for students whose teachers count them differently. */
@Composable
fun FormulasEditor(career: CareerEntity, onDismiss: () -> Unit, onSave: (CareerEntity) -> Unit) {
    var draft by remember { mutableStateOf(career) }
    fun step(value: Double) = (value * 20).roundToInt() / 20.0
    EditorSheet(
        title = "Come si calcola",
        help = HelpTopic.FORMULAS,
        confirmLabel = "Salva",
        confirmEnabled = true,
        onConfirm = { onSave(draft) },
        onDismiss = onDismiss
    ) {
        if (career.type.isSchool1To10) {
            FieldLabel("Quanto vale un 7 con il segno", help = HelpTopic.GRADE_SIGNS)
            SliderRow("7+", plainNumber(7 + draft.plusModifier), draft.plusModifier.toFloat(), 0f..0.5f, 9) { draft = draft.copy(plusModifier = step(it.toDouble())) }
            SliderRow("7½", plainNumber(7 + draft.halfModifier), draft.halfModifier.toFloat(), 0.25f..0.75f, 9) { draft = draft.copy(halfModifier = step(it.toDouble())) }
            SliderRow("7−", plainNumber(7 + draft.minusModifier), draft.minusModifier.toFloat(), -0.5f..0f, 9) { draft = draft.copy(minusModifier = step(it.toDouble())) }
            Text("Vale per i voti che aggiungi da adesso.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            FieldLabel("La media di una materia")
            CategoryAverageMode.entries.forEach { mode ->
                FilterChip(
                    selected = draft.categoryAverageMode == mode,
                    onClick = { draft = draft.copy(categoryAverageMode = mode) },
                    label = { Text(if (mode == CategoryAverageMode.UNIFIED_WEIGHTED) "Tutti i voti insieme" else "Prima scritti, orali e pratici, poi la media dei tre") }
                )
            }
            SliderRow("Sufficienza", plainNumber(draft.passingGrade), draft.passingGrade.toFloat(), 5f..7f, 7) { draft = draft.copy(passingGrade = (it * 4).roundToInt() / 4.0) }
        } else {
            FieldLabel("Quanto vale 30 e lode nella media", help = HelpTopic.UNI_AVERAGE)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(30.0, 31.0, 32.0, 33.0).forEach { v -> FilterChip(selected = draft.lodeValue == v, onClick = { draft = draft.copy(lodeValue = v) }, label = { Text(plainNumber(v)) }) }
            }
            FieldLabel("CFU per laurearsi", help = HelpTopic.CFU)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(180 to "Triennale, 180", 120 to "Magistrale, 120", 300 to "Ciclo unico, 300", 360 to "Medicina, 360").forEach { (cfu, label) ->
                    FilterChip(selected = draft.totalTargetCfu == cfu, onClick = { draft = draft.copy(totalTargetCfu = cfu) }, label = { Text(label) })
                }
            }
            SliderRow("Punti in più sulla base di laurea", plainNumber(draft.degreeBaseOffset), draft.degreeBaseOffset.toFloat(), 0f..5f, 9) {
                draft = draft.copy(degreeBaseOffset = (it * 2).roundToInt() / 2.0)
            }
            Text(
                "La base di laurea è la media trasformata in centodecimi: con 27 di media si parte da ${plainNumber(27 * draft.degreeBaseMultiplier + draft.degreeBaseOffset)}.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        TextButton(onClick = {
            val d = CareerEntity(id = career.id, name = career.name, type = career.type, academicYearLabel = career.academicYearLabel)
            draft = draft.copy(
                plusModifier = d.plusModifier, minusModifier = d.minusModifier, halfModifier = d.halfModifier, passingGrade = d.passingGrade,
                categoryAverageMode = d.categoryAverageMode, lodeValue = d.lodeValue, totalTargetCfu = d.totalTargetCfu,
                degreeBaseMultiplier = d.degreeBaseMultiplier, degreeBaseOffset = d.degreeBaseOffset
            )
        }) { Text("Torna ai valori normali") }
    }
}
