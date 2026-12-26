package com.valutami.app.domain.calculator

import com.valutami.app.data.local.entities.AgendaEventEntity
import com.valutami.app.data.local.entities.AgendaEventType
import com.valutami.app.data.local.entities.EnergyLevel
import com.valutami.app.data.local.entities.StudentTodoEntity
import com.valutami.app.data.local.entities.StudySessionEntity
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.floor

data class PlannedVsActualDay(
    val label: String,
    val epochDay: Long,
    val plannedMinutes: Int,
    val actualMinutes: Int
)

data class DailyEnergySummary(
    val totalEnergyPoints: Int,
    val highEnergyCount: Int,
    val totalItems: Int,
    val badgeLabel: String,
    val adviceIt: String
)

object StudyAnalyticsCalculator {
    fun autoPagellaGrade(average: Double): Int {
        if (average.isNaN() || average <= 0.0) return 0
        return floor(average + 0.5).toInt().coerceIn(1, 10)
    }

    fun resolvePagellaGrade(average: Double, officialOverride: Int?): Int {
        return officialOverride ?: autoPagellaGrade(average)
    }

    fun computePlannedVsActual(
        todos: List<StudentTodoEntity>,
        events: List<AgendaEventEntity>,
        sessions: List<StudySessionEntity>,
        daysCount: Int = 7,
        today: LocalDate = LocalDate.now()
    ): List<PlannedVsActualDay> {
        val safeDays = daysCount.coerceIn(3, 14)
        return (safeDays - 1 downTo 0).map { offset ->
            val date = today.minusDays(offset.toLong())
            val epoch = date.toEpochDay()
            val dayLabel = date.dayOfWeek
                .getDisplayName(TextStyle.SHORT, Locale.ITALIAN)
                .replaceFirstChar { it.uppercase(Locale.ITALIAN) }
                .take(3)

            val plannedFromTodos = todos
                .filter { !it.isBrainDump && it.dueDateEpochDay == epoch }
                .sumOf { it.estimatedMinutes.coerceAtLeast(0) }
            val plannedFromEvents = events
                .filter { it.type == AgendaEventType.STUDIO && it.dateEpochDay == epoch }
                .sumOf { it.estimatedMinutes.coerceAtLeast(0) }

            val actualFromSessions = sessions
                .filter { it.dateEpochDay == epoch }
                .sumOf { it.durationMinutes.coerceAtLeast(0) }
            val actualFromTodos = todos
                .filter { it.dueDateEpochDay == epoch }
                .sumOf { it.actualMinutes.coerceAtLeast(0) }
            val actualFromEvents = events
                .filter { it.dateEpochDay == epoch }
                .sumOf { it.actualMinutes.coerceAtLeast(0) }

            val actual = maxOf(actualFromSessions, actualFromTodos + actualFromEvents)
            PlannedVsActualDay(
                label = dayLabel,
                epochDay = epoch,
                plannedMinutes = plannedFromTodos + plannedFromEvents,
                actualMinutes = actual
            )
        }
    }

    fun computeDailyEnergy(
        todos: List<StudentTodoEntity>,
        events: List<AgendaEventEntity>,
        epochDay: Long = LocalDate.now().toEpochDay()
    ): DailyEnergySummary {
        val todayTodos = todos.filter { !it.isCompleted && !it.isBrainDump && it.dueDateEpochDay == epochDay }
        val todayEvents = events.filter { !it.isCompleted && it.dateEpochDay == epochDay }

        val levels = todayTodos.map { EnergyLevel.fromInt(it.energyLevel) } +
            todayEvents.map { EnergyLevel.fromInt(it.energyLevel) }
        val points: Int = levels.sumOf { level ->
            when (level) {
                EnergyLevel.BASSA -> 1
                EnergyLevel.MEDIA -> 2
                EnergyLevel.ALTA -> 4
            }.toInt()
        }
        val highCount = levels.count { it == EnergyLevel.ALTA }
        val (badge, advice) = when {
            levels.isEmpty() -> "Leggera" to "Giornata libera: ottima per svuotare il Brain Dump."
            highCount >= 2 || points >= 9 -> "Alta Energia" to "Giornata intensa: fai pause brevi e sposta il superfluo in Brain Dump."
            points >= 4 -> "Media Energia" to "Carico equilibrato: inizia dal blocco ad alta priorità."
            else -> "Bassa Energia" to "Attività leggere: ritmo ideale per consolidare senza stress."
        }
        return DailyEnergySummary(points, highCount, levels.size, badge, advice)
    }

    fun parseSubtasks(raw: String): List<Pair<Boolean, String>> {
        if (raw.isBlank()) return emptyList()
        return raw.lines()
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .map { line ->
                when {
                    line.startsWith("1|") -> true to line.removePrefix("1|").trim()
                    line.startsWith("0|") -> false to line.removePrefix("0|").trim()
                    line.startsWith("[x] ", ignoreCase = true) -> true to line.substring(4).trim()
                    line.startsWith("[ ] ") -> false to line.substring(4).trim()
                    else -> false to line
                }
            }
    }

    fun serializeSubtasks(items: List<Pair<Boolean, String>>): String {
        return items.filter { it.second.isNotBlank() }
            .joinToString("\n") { (done, text) -> "${if (done) "1" else "0"}|${text.trim()}" }
    }
}
