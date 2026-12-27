package com.valutami.app.ui.components

import com.valutami.app.domain.help.HelpTopic
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Add
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.valutami.app.data.local.entities.SubjectEntity
import com.valutami.app.system.HapticStyle
import com.valutami.app.system.LocalValutaMiHaptics
import com.valutami.app.ui.theme.LocalValutaMiVisuals
import com.valutami.app.ui.theme.parseHexColor
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Small heading above a group of choices inside a sheet or dialog. */
@Composable
fun FieldLabel(text: String, modifier: Modifier = Modifier, help: HelpTopic? = null) {
    val style = MaterialTheme.typography.labelLarge
    val color = MaterialTheme.colorScheme.onSurfaceVariant
    if (help == null) Text(text, style = style, fontWeight = FontWeight.SemiBold, color = color, modifier = modifier)
    else HelpText(text, help, modifier, style, FontWeight.SemiBold, color)
}

/** "Oggi", "Domani", "ven 18 set": how a student would say a date. */
fun friendlyDate(date: LocalDate, today: LocalDate = LocalDate.now()): String = when (date) {
    today -> "Oggi"
    today.plusDays(1) -> "Domani"
    today.minusDays(1) -> "Ieri"
    else -> date.format(
        DateTimeFormatter.ofPattern(if (kotlin.math.abs(date.toEpochDay() - today.toEpochDay()) < 180) "EEE d MMM" else "EEE d MMM yyyy", Locale.ITALIAN)
    )
}

@Composable
private fun ValuePill(icon: ImageVector, value: String, description: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val visuals = LocalValutaMiVisuals.current
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, visuals.cardBorderColor),
        modifier = modifier.semantics { contentDescription = "$description: $value. Tocca per cambiare" }
    ) {
        Row(
            modifier = Modifier.heightIn(min = 48.dp).padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
            Text(value, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** A date that is chosen, never typed: an impossible date cannot exist. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DatePill(epochDay: Long, onChange: (Long) -> Unit, modifier: Modifier = Modifier, quickChoices: Boolean = false) {
    var open by rememberSaveable { mutableStateOf(false) }
    val today = remember { LocalDate.now() }
    val date = LocalDate.ofEpochDay(epochDay)
    Row(
        modifier = modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ValuePill(Icons.Default.CalendarMonth, friendlyDate(date, today), "Data") { open = true }
        if (quickChoices) {
            listOf("Domani" to today.plusDays(1), "Tra una settimana" to today.plusWeeks(1)).forEach { (label, day) ->
                if (day != date) FilterChip(selected = false, onClick = { onChange(day.toEpochDay()) }, label = { Text(label) })
            }
        }
    }
    if (open) {
        val state = rememberDatePickerState(initialSelectedDateMillis = epochDay * MILLIS_PER_DAY)
        DatePickerDialog(
            onDismissRequest = { open = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { onChange(Math.floorDiv(it, MILLIS_PER_DAY)) }
                    open = false
                }) { Text("Scegli") }
            },
            dismissButton = { TextButton(onClick = { open = false }) { Text("Annulla") } }
        ) { DatePicker(state = state, showModeToggle = false) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimePill(minuteOfDay: Int, onChange: (Int) -> Unit, modifier: Modifier = Modifier, description: String = "Ora") {
    var open by rememberSaveable { mutableStateOf(false) }
    ValuePill(Icons.Default.Schedule, formatMinutes(minuteOfDay), description, modifier) { open = true }
    if (open) {
        val state = rememberTimePickerState(initialHour = minuteOfDay / 60, initialMinute = minuteOfDay % 60, is24Hour = true)
        AlertDialog(
            onDismissRequest = { open = false },
            title = { Text(description) },
            text = { Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { TimePicker(state = state) } },
            confirmButton = {
                TextButton(onClick = {
                    onChange(state.hour * 60 + state.minute)
                    open = false
                }) { Text("Scegli") }
            },
            dismissButton = { TextButton(onClick = { open = false }) { Text("Annulla") } }
        )
    }
}

/** Subject chooser that always brings the current choice into view. */
@Composable
fun SubjectPicker(
    subjects: List<SubjectEntity>,
    selectedId: String?,
    onSelect: (String?) -> Unit,
    modifier: Modifier = Modifier,
    allowNone: Boolean = false
) {
    val choices: List<SubjectEntity?> = if (allowNone) listOf(null) + subjects else subjects
    val listState = rememberLazyListState(choices.indexOfFirst { it?.id == selectedId }.coerceAtLeast(0))
    LaunchedEffect(selectedId) {
        val index = choices.indexOfFirst { it?.id == selectedId }
        if (index >= 0 && listState.layoutInfo.visibleItemsInfo.none { it.index == index }) listState.animateScrollToItem(index)
    }
    LazyRow(state = listState, modifier = modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(choices, key = { it?.id ?: "none" }) { subject ->
            FilterChip(
                selected = subject?.id == selectedId,
                onClick = { onSelect(subject?.id) },
                leadingIcon = subject?.let { { SubjectDot(parseHexColor(it.colorHex), 10) } },
                label = { Text(subject?.name ?: "Nessuna") }
            )
        }
    }
}

/**
 * Picks a school grade by touch: a whole number, then − + ½. Nothing is selected at first, so a
 * grade nobody received can never be saved by mistake.
 */
@Composable
fun GradePicker(input: String, onChange: (String) -> Unit, parsed: Double?, passing: Double, modifier: Modifier = Modifier) {
    val haptics = LocalValutaMiHaptics.current
    val visuals = LocalValutaMiVisuals.current
    val clean = input.trim()
    val base = Regex("^(10|[1-9])(?=$|[+\\-½])").find(clean)?.value?.toIntOrNull()
    val sign = clean.removePrefix(base?.toString().orEmpty())
    val color = when {
        parsed == null -> MaterialTheme.colorScheme.onSurfaceVariant
        parsed >= passing -> visuals.successColor
        parsed >= passing - 1 -> visuals.warningColor
        else -> MaterialTheme.colorScheme.error
    }
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            if (clean.isEmpty()) "–" else clean,
            style = MaterialTheme.typography.displayLarge,
            fontWeight = FontWeight.Bold,
            color = color
        )
        Text(
            when {
                clean.isEmpty() -> "Tocca il tuo voto"
                parsed == null -> "Voto non valido"
                else -> "Nella media vale ${String.format(Locale.ITALY, "%.2f", parsed).trimEnd('0').trimEnd(',')}"
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        listOf(1..5, 6..10).forEach { range ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                range.forEach { n ->
                    GradeKey(n.toString(), selected = base == n, modifier = Modifier.weight(1f)) {
                        haptics?.trigger(HapticStyle.TICK)
                        onChange(n.toString())
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("-" to "meno", "" to "pieno", "+" to "più", "½" to "mezzo").forEach { (symbol, name) ->
                val allowed = base != null && !(base == 10 && (symbol == "+" || symbol == "½"))
                GradeKey(
                    label = symbol.ifEmpty { base?.toString() ?: "·" }.replace("-", "−"),
                    selected = base != null && sign == symbol,
                    enabled = allowed,
                    description = "Voto $name",
                    modifier = Modifier.weight(1f)
                ) {
                    haptics?.trigger(HapticStyle.TICK)
                    onChange("$base$symbol")
                }
            }
        }
    }
}

@Composable
private fun GradeKey(
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    description: String = label,
    onClick: () -> Unit
) {
    val visuals = LocalValutaMiVisuals.current
    val scheme = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (selected) scheme.primary else scheme.surface,
        contentColor = when {
            selected -> scheme.onPrimary
            enabled -> scheme.onSurface
            else -> scheme.onSurface.copy(alpha = 0.35f)
        },
        border = if (selected) null else BorderStroke(1.dp, visuals.cardBorderColor),
        modifier = modifier
            .semantics { contentDescription = description }
            .pressScale(0.95f)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
    ) {
        Box(Modifier.heightIn(min = 52.dp).widthIn(min = 44.dp), contentAlignment = Alignment.Center) {
            Text(label, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        }
    }
}

private const val MILLIS_PER_DAY = 86_400_000L

/** A number chosen by sliding, with its value always in sight. */
@Composable
fun SliderRow(
    label: String,
    valueLabel: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    steps: Int,
    modifier: Modifier = Modifier,
    onChange: (Float) -> Unit
) {
    Column(modifier) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
            Text(valueLabel, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        }
        Slider(
            value = value.coerceIn(range),
            onValueChange = onChange,
            valueRange = range,
            steps = steps,
            colors = SliderDefaults.colors(activeTickColor = Color.Transparent, inactiveTickColor = Color.Transparent),
            modifier = Modifier.semantics { contentDescription = label; stateDescription = valueLabel }
        )
    }
}

/** A small number adjusted with two buttons. */
@Composable
fun StepperRow(label: String, valueLabel: String, onLess: () -> Unit, onMore: () -> Unit, canLess: Boolean = true, canMore: Boolean = true) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        FilledTonalIconButton(onClick = onLess, enabled = canLess) { Icon(Icons.Default.Remove, contentDescription = "$label: meno") }
        Text(
            valueLabel,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(min = 72.dp)
        )
        FilledTonalIconButton(onClick = onMore, enabled = canMore) { Icon(Icons.Default.Add, contentDescription = "$label: più") }
    }
}

/** University marks, from 18 to 30 with honours. Nothing is selected at first. */
@Composable
fun UniversityGradePicker(grade: Int?, lode: Boolean, onChange: (grade: Int, lode: Boolean) -> Unit) {
    val haptics = LocalValutaMiHaptics.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(18..22, 23..27, 28..30).forEach { range ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                range.forEach { n ->
                    GradeKey(n.toString(), selected = grade == n && !lode, modifier = Modifier.weight(1f)) {
                        haptics?.trigger(HapticStyle.TICK)
                        onChange(n, false)
                    }
                }
                if (range.last == 30) {
                    GradeKey("30L", selected = lode, modifier = Modifier.weight(2f), description = "30 e lode") {
                        haptics?.trigger(HapticStyle.TICK)
                        onChange(30, true)
                    }
                }
            }
        }
    }
}

/** "7,5" and not "7,50" or "7.5". */
fun plainNumber(value: Double): String = String.format(Locale.ITALY, "%.2f", value).trimEnd('0').trimEnd(',')
