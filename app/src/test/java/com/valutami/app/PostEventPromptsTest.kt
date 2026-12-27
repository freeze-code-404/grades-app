package com.valutami.app.domain.notifications

import com.valutami.app.data.local.entities.AgendaEventType
import com.valutami.app.data.local.entities.CareerType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PostEventPromptsTest {

    @Test
    fun hasOverFortyUniqueTemplates() {
        assertTrue(
            "Expected 40+ templates, found ${PostEventPrompts.totalTemplateCount()}",
            PostEventPrompts.totalTemplateCount() >= 40
        )
    }

    @Test
    fun allEventTypesAndCareerTypesProduceCleanItalianMessages() {
        val subjects = listOf("Matematica", null, "   ")
        for (career in CareerType.entries) {
            for (eventType in AgendaEventType.entries) {
                for (subject in subjects) {
                    val poolSize = PostEventPrompts.poolSizeFor(eventType, career)
                    for (seed in 0L until poolSize.toLong()) {
                        val prompt = PostEventPrompts.pickPrompt(
                            eventType = eventType,
                            careerType = career,
                            subjectName = subject,
                            eventTitle = "Prova Capitolo 3",
                            seed = seed
                        )
                        assertCleanPrompt(prompt, "$career/$eventType/$subject/$seed")
                    }
                }
            }
        }
    }

    @Test
    fun promptVarietyMeetsThresholdsAcrossSeeds() {
        val verificaSet = (0L..15L).map {
            PostEventPrompts.pickPrompt(AgendaEventType.VERIFICA, CareerType.SCUOLA, "Matematica", "Derivate", it).title
        }.toSet()
        assertTrue("Expected >= 8 unique VERIFICA prompts, got ${verificaSet.size}", verificaSet.size >= 8)

        val mediaVerificaSet = (0L..15L).map {
            PostEventPrompts.pickPrompt(AgendaEventType.VERIFICA, CareerType.SCUOLA_MEDIA, "Scienze", "Cellula", it).title
        }.toSet()
        assertTrue("Expected >= 10 unique SCUOLA_MEDIA VERIFICA prompts, got ${mediaVerificaSet.size}", mediaVerificaSet.size >= 10)

        val oraleSet = (0L..15L).map {
            PostEventPrompts.pickPrompt(AgendaEventType.INTERROGAZIONE, CareerType.SCUOLA, "Storia", "Rinascimento", it).title
        }.toSet()
        assertTrue("Expected >= 6 unique INTERROGAZIONE prompts, got ${oraleSet.size}", oraleSet.size >= 6)

        val esameSet = (0L..15L).map {
            PostEventPrompts.pickPrompt(AgendaEventType.ESAME, CareerType.UNIVERSITA, "Algoritmi", "Appello Gennaio", it).title
        }.toSet()
        assertTrue("Expected >= 6 unique ESAME prompts, got ${esameSet.size}", esameSet.size >= 6)

        val compitoSet = (0L..15L).map {
            PostEventPrompts.pickPrompt(AgendaEventType.COMPITO, CareerType.SCUOLA, "Inglese", "Essay", it).title
        }.toSet()
        assertTrue("Expected >= 4 unique COMPITO prompts, got ${compitoSet.size}", compitoSet.size >= 4)
    }

    @Test
    fun contextualActionLabelsMatchEventType() {
        assertEquals(
            "Verbalizza",
            PostEventPrompts.pickPrompt(AgendaEventType.ESAME, CareerType.UNIVERSITA, "Analisi", "Esame", 0).registerActionLabel
        )
        assertEquals(
            "Registra voto",
            PostEventPrompts.pickPrompt(AgendaEventType.VERIFICA, CareerType.SCUOLA, "Fisica", "Verifica", 0).registerActionLabel
        )
        assertEquals(
            "Registra voto",
            PostEventPrompts.pickPrompt(AgendaEventType.INTERROGAZIONE, CareerType.SCUOLA_MEDIA, "Storia", "Orale", 0).registerActionLabel
        )
        assertEquals(
            "Registra voto",
            PostEventPrompts.pickPrompt(AgendaEventType.PRATICO, CareerType.SCUOLA, "Lab", "Prova", 0).registerActionLabel
        )
        assertEquals(
            "Registra voto",
            PostEventPrompts.pickPrompt(AgendaEventType.PARZIALE, CareerType.UNIVERSITA, "Chimica", "Esonero", 0).registerActionLabel
        )
        assertEquals(
            "Segna fatto",
            PostEventPrompts.pickPrompt(AgendaEventType.COMPITO, CareerType.SCUOLA, "Italiano", "Tema", 0).registerActionLabel
        )
        assertEquals(
            "Segna fatto",
            PostEventPrompts.pickPrompt(AgendaEventType.STUDIO, CareerType.SCUOLA, "Latino", "Ripasso", 0).registerActionLabel
        )
    }

    @Test
    fun followUpPromptsCycleCleanlyAndRemainValid() {
        val titles = (0..5).map { attempt ->
            val p = PostEventPrompts.pickFollowUpPrompt(
                eventType = AgendaEventType.VERIFICA,
                careerType = CareerType.SCUOLA,
                subjectName = "Matematica",
                eventTitle = "Verifica Limiti",
                attempt = attempt
            )
            assertCleanPrompt(p, "followup-subject-$attempt")
            val pNoSub = PostEventPrompts.pickFollowUpPrompt(
                eventType = AgendaEventType.VERIFICA,
                careerType = CareerType.SCUOLA,
                subjectName = null,
                eventTitle = "Verifica Limiti",
                attempt = attempt
            )
            assertCleanPrompt(pNoSub, "followup-nosubject-$attempt")
            p.title
        }.toSet()
        assertTrue("Follow-up prompts should rotate across attempts, got ${titles.size}", titles.size >= 4)
    }

    private fun assertCleanPrompt(prompt: PostEventPrompt, label: String) {
        assertTrue("$label title blank", prompt.title.isNotBlank())
        assertTrue("$label body blank", prompt.body.isNotBlank())
        assertFalse("$label title contains null: ${prompt.title}", prompt.title.contains("null", ignoreCase = true))
        assertFalse("$label body contains null: ${prompt.body}", prompt.body.contains("null", ignoreCase = true))
        assertFalse("$label title has unresolved placeholder: ${prompt.title}", prompt.title.contains("{") || prompt.title.contains("}"))
        assertFalse("$label body has unresolved placeholder: ${prompt.body}", prompt.body.contains("{") || prompt.body.contains("}"))
        assertFalse("$label title has double spaces: '${prompt.title}'", prompt.title.contains("  "))
        assertFalse("$label body has double spaces: '${prompt.body}'", prompt.body.contains("  "))
        assertEquals("Rimanda (2h)", prompt.snoozeActionLabel)
        assertEquals("Apri", prompt.openActionLabel)
    }
}
