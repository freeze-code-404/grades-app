package com.valutami.app.domain.planner

import java.time.LocalDate

data class StudyPlanStep(
    val dateEpochDay: Long,
    val title: String,
    val durationMinutes: Int,
    val energyLevel: Int, // 0 = Bassa, 1 = Media, 2 = Alta
    val phaseLabel: String
)

object StudyPlanGenerator {
    fun generatePlan(
        examTitle: String,
        examDateEpochDay: Long,
        dailyMinutes: Int,
        startDateEpochDay: Long = LocalDate.now().toEpochDay()
    ): List<StudyPlanStep> {
        val safeMinutes = dailyMinutes.coerceIn(15, 180)
        val rawDays = (examDateEpochDay - startDateEpochDay).toInt()
        val daysAvailable = rawDays.coerceIn(1, 14)
        val cleanTitle = examTitle.trim().ifBlank { "Verifica" }

        return when (daysAvailable) {
            1 -> listOf(
                StudyPlanStep(
                    dateEpochDay = startDateEpochDay,
                    title = "Ripasso mirato e simulazione rapida: $cleanTitle",
                    durationMinutes = safeMinutes,
                    energyLevel = 2,
                    phaseLabel = "Ripasso lampo"
                )
            )
            2 -> listOf(
                StudyPlanStep(
                    dateEpochDay = startDateEpochDay,
                    title = "Sintesi appunti e concetti chiave: $cleanTitle",
                    durationMinutes = safeMinutes,
                    energyLevel = 1,
                    phaseLabel = "Sintesi"
                ),
                StudyPlanStep(
                    dateEpochDay = startDateEpochDay + 1,
                    title = "Esercizi chiave, ripasso attivo e riposo: $cleanTitle",
                    durationMinutes = (safeMinutes * 0.75).toInt().coerceAtLeast(20),
                    energyLevel = 2,
                    phaseLabel = "Consolidamento"
                )
            )
            else -> {
                val templates = listOf(
                    Triple("Leggi e prendi appunti", 1, "Comprensione"),
                    Triple("Crea schemi e flashcard dei concetti chiave", 1, "Sintesi"),
                    Triple("Esercizi guidati e domande di prova", 2, "Pratica"),
                    Triple("Ripasso attivo con flashcard", 2, "Memoria attiva"),
                    Triple("Simulazione cronometrata della prova", 2, "Simulazione")
                )
                val bodyCount = daysAvailable - 1
                val steps = mutableListOf<StudyPlanStep>()
                for (i in 0 until bodyCount) {
                    val templateIdx = ((i.toDouble() / bodyCount.toDouble()) * templates.size)
                        .toInt()
                        .coerceIn(0, templates.lastIndex)
                    val (action, energy, phase) = templates[templateIdx]
                    steps += StudyPlanStep(
                        dateEpochDay = startDateEpochDay + i,
                        title = "$action ($cleanTitle)",
                        durationMinutes = safeMinutes,
                        energyLevel = energy,
                        phaseLabel = phase
                    )
                }
                // Gentle final-day review before the exam
                steps += StudyPlanStep(
                    dateEpochDay = startDateEpochDay + bodyCount,
                    title = "Ripasso leggero e riposo ($cleanTitle)",
                    durationMinutes = (safeMinutes / 2).coerceAtLeast(20),
                    energyLevel = 0,
                    phaseLabel = "Vigilia"
                )
                steps
            }
        }
    }
}
