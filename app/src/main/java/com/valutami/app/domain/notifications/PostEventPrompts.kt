package com.valutami.app.domain.notifications

import com.valutami.app.data.local.entities.AgendaEventType
import com.valutami.app.data.local.entities.CareerType

data class PostEventPrompt(
    val title: String,
    val body: String,
    val registerActionLabel: String,
    val snoozeActionLabel: String,
    val openActionLabel: String
)

private data class PromptTemplate(
    val title: String,
    val bodyWithSubject: String,
    val bodyWithoutSubject: String
)

/**
 * Pure Kotlin generator for rich, encouraging, track-aware Italian post-event notifications
 * ("Com'è andata?", "Quanto credi di aver preso?", follow-ups).
 */
object PostEventPrompts {

    private const val SNOOZE_LABEL = "Rimanda (2h)"
    private const val OPEN_LABEL = "Apri"

    private val verificaTemplates = listOf(
        PromptTemplate(
            title = "Com'è andata la verifica?",
            bodyWithSubject = "Ti sei tolto la prova di {materia}! Segna a caldo come pensi sia andata su {titolo}.",
            bodyWithoutSubject = "Ti sei tolto {titolo}! Segna a caldo come pensi sia andata."
        ),
        PromptTemplate(
            title = "Quanto credi di aver preso?",
            bodyWithSubject = "Stima veloce per {materia}: salva un voto provvisorio o aspetta la consegna.",
            bodyWithoutSubject = "Stima veloce per {titolo}: salva un voto provvisorio o aspetta la consegna."
        ),
        PromptTemplate(
            title = "Penna posata! Com'è andata?",
            bodyWithSubject = "La verifica di {materia} è fatta. Annota subito le tue sensazioni per {titolo}.",
            bodyWithoutSubject = "La verifica è fatta! Annota subito le tue sensazioni per {titolo}."
        ),
        PromptTemplate(
            title = "A caldo: che voto ti daresti?",
            bodyWithSubject = "Tra poco dimenticherai i dettagli di {materia}. Fissa una stima mentre è fresca!",
            bodyWithoutSubject = "Tra poco dimenticherai i dettagli di {titolo}. Fissa una stima mentre è fresca!"
        ),
        PromptTemplate(
            title = "Test di {materia} archiviato",
            bodyWithSubject = "Ottimo averla affrontata! Come ti sei sentito durante {titolo}?",
            bodyWithoutSubject = "Ottimo averla affrontata! Come ti sei sentito durante {titolo}?"
        ),
        PromptTemplate(
            title = "Tutto liscio o qualche trabocchetto?",
            bodyWithSubject = "Racconta com'è andata la prova di {materia} e aggiorna la tua media.",
            bodyWithoutSubject = "Racconta com'è andata {titolo} e aggiorna la tua media."
        ),
        PromptTemplate(
            title = "Stima veloce mentre è fresca",
            bodyWithSubject = "Anche un voto stimato di {materia} ti aiuta a capire come procedere.",
            bodyWithoutSubject = "Anche un voto stimato di {titolo} ti aiuta a capire come procedere."
        ),
        PromptTemplate(
            title = "Obiettivo superato oggi?",
            bodyWithSubject = "Dopo {titolo} in {materia}, fai il punto in 5 secondi su ValutaMi.",
            bodyWithoutSubject = "Dopo {titolo}, fai il punto in 5 secondi su ValutaMi."
        ),
        PromptTemplate(
            title = "Verifica completata!",
            bodyWithSubject = "Che te ne pare di {titolo}? Quando sai il voto di {materia}, convertila con un tocco.",
            bodyWithoutSubject = "Che te ne pare di {titolo}? Quando sai il voto, convertila con un tocco."
        ),
        PromptTemplate(
            title = "Che sensazioni hai su {titolo}?",
            bodyWithSubject = "Hai dato il massimo in {materia}? Tieni traccia dell'esito o rimanda a più tardi.",
            bodyWithoutSubject = "Hai dato il massimo? Tieni traccia dell'esito o rimanda a più tardi."
        ),
        PromptTemplate(
            title = "Un pensiero in meno in {materia}!",
            bodyWithSubject = "Foglio consegnato! Salva come pensi sia andata la verifica ({titolo}).",
            bodyWithoutSubject = "Foglio consegnato! Salva come pensi sia andata la verifica ({titolo})."
        )
    )

    private val verificaMediaExtras = listOf(
        PromptTemplate(
            title = "Bravissimo ad averla fatta!",
            bodyWithSubject = "La verifica di {materia} è andata. Quanto pensi di prendere da 1 a 10?",
            bodyWithoutSubject = "La verifica {titolo} è andata. Quanto pensi di prendere da 1 a 10?"
        ),
        PromptTemplate(
            title = "Ce l'hai fatta anche oggi!",
            bodyWithSubject = "Ora puoi tirare un sospiro di sollievo in {materia}. Che voto ti aspetti?",
            bodyWithoutSubject = "Ora puoi tirare un sospiro di sollievo! Che voto ti aspetti su {titolo}?"
        )
    )

    private val interrogazioneTemplates = listOf(
        PromptTemplate(
            title = "Com'è andata l'interrogazione?",
            bodyWithSubject = "Missione compiuta in {materia}! Quanto pensi di aver portato a casa?",
            bodyWithoutSubject = "Missione compiuta! Quanto pensi di aver portato a casa con {titolo}?"
        ),
        PromptTemplate(
            title = "Uscito vivo dalla cattedra?",
            bodyWithSubject = "L'orale di {materia} è archiviato. Segna il voto o una stima veloce!",
            bodyWithoutSubject = "L'orale ({titolo}) è archiviato. Segna il voto o una stima veloce!"
        ),
        PromptTemplate(
            title = "Quanto pensi di aver portato a casa?",
            bodyWithSubject = "Ti sei tolto l'interrogazione di {materia}. Registra subito il risultato!",
            bodyWithoutSubject = "Ti sei tolto l'interrogazione ({titolo}). Registra subito il risultato!"
        ),
        PromptTemplate(
            title = "Bella figura in {materia}?",
            bodyWithSubject = "Ripassa le domande fatte su {titolo} e aggiorna il tuo andamento orale.",
            bodyWithoutSubject = "Ripassa le domande fatte su {titolo} e aggiorna il tuo andamento orale."
        ),
        PromptTemplate(
            title = "Domande fattibili o toste?",
            bodyWithSubject = "L'interrogazione di {materia} è passata: salva l'esito per tenere aggiornata la media.",
            bodyWithoutSubject = "L'interrogazione è passata: salva l'esito per tenere aggiornata la media."
        ),
        PromptTemplate(
            title = "Hai rotto il ghiaccio in {materia}!",
            bodyWithSubject = "Fatto anche l'orale ({titolo}). Ti hanno già detto il voto?",
            bodyWithoutSubject = "Fatto anche l'orale ({titolo}). Ti hanno già detto il voto?"
        ),
        PromptTemplate(
            title = "Interrogazione fatta: che ne pensi?",
            bodyWithSubject = "Hai risposto con calma in {materia}? Inserisci il voto appena lo sai.",
            bodyWithoutSubject = "Hai risposto con calma? Inserisci il voto di {titolo} appena lo sai."
        ),
        PromptTemplate(
            title = "Segna subito come ti è sembrata",
            bodyWithSubject = "Un orale in meno in {materia}! Apri ValutaMi quando sei pronto a registrare.",
            bodyWithoutSubject = "Un orale in meno! Apri ValutaMi quando sei pronto a registrare {titolo}."
        )
    )

    private val interrogazioneMediaExtras = listOf(
        PromptTemplate(
            title = "Superato anche l'orale!",
            bodyWithSubject = "Raccontare ad alta voce {materia} non è facile: com'è andata? (Scala 1–10)",
            bodyWithoutSubject = "Raccontare ad alta voce non è facile: com'è andata {titolo}? (Scala 1–10)"
        )
    )

    private val praticoTemplates = listOf(
        PromptTemplate(
            title = "Com'è andata la prova pratica?",
            bodyWithSubject = "Hai finito in {materia}! Che voto pensi di aver meritato su {titolo}?",
            bodyWithoutSubject = "Hai finito {titolo}! Che voto pensi di aver meritato?"
        ),
        PromptTemplate(
            title = "Esercitazione riuscita?",
            bodyWithSubject = "Segna l'esito della prova pratica di {materia} per tenere tutto ordinato.",
            bodyWithoutSubject = "Segna l'esito di {titolo} per tenere tutto ordinato."
        ),
        PromptTemplate(
            title = "Finito in laboratorio!",
            bodyWithSubject = "Tutto bene con {titolo} in {materia}? Registra il voto o una nota.",
            bodyWithoutSubject = "Tutto bene con {titolo}? Registra il voto o una nota."
        ),
        PromptTemplate(
            title = "Quanto ti daresti in {materia}?",
            bodyWithSubject = "La parte pratica ({titolo}) è completata. Aggiungi il risultato quando esce.",
            bodyWithoutSubject = "La parte pratica ({titolo}) è completata. Aggiungi il risultato quando esce."
        ),
        PromptTemplate(
            title = "Risultato della prova",
            bodyWithSubject = "Aggiorna la categoria Pratico di {materia} con un solo tocco.",
            bodyWithoutSubject = "Aggiorna il voto di {titolo} con un solo tocco."
        ),
        PromptTemplate(
            title = "Annota l'esito di {titolo}",
            bodyWithSubject = "Lavoro pratico di {materia} chiuso! Vuoi inserire già una valutazione?",
            bodyWithoutSubject = "Lavoro pratico chiuso! Vuoi inserire già una valutazione?"
        )
    )

    private val esameUniTemplates = listOf(
        PromptTemplate(
            title = "Esame archiviato! Com'è andata?",
            bodyWithSubject = "Hai sostenuto {materia}! Verbalizza il voto (18–30) o salva una stima.",
            bodyWithoutSubject = "Hai sostenuto {titolo}! Verbalizza il voto (18–30) o salva una stima."
        ),
        PromptTemplate(
            title = "Quanto credi di aver preso (18–30)?",
            bodyWithSubject = "A caldo dopo {materia}: che voto stimi per aggiornare la media ponderata?",
            bodyWithoutSubject = "A caldo dopo {titolo}: che voto stimi per aggiornare la media ponderata?"
        ),
        PromptTemplate(
            title = "Ti sei liberato di {materia}!",
            bodyWithSubject = "Appello concluso ({titolo}). Registra l'esito e aggiorna i tuoi CFU.",
            bodyWithoutSubject = "Appello concluso ({titolo}). Registra l'esito e aggiorna i tuoi CFU."
        ),
        PromptTemplate(
            title = "Verbalizzato o in attesa di esito?",
            bodyWithSubject = "Quando esce il voto di {materia}, verbalizzalo qui in 2 secondi.",
            bodyWithoutSubject = "Quando esce il voto di {titolo}, verbalizzalo qui in 2 secondi."
        ),
        PromptTemplate(
            title = "Un passo in più verso la laurea!",
            bodyWithSubject = "Ottimo lavoro su {materia}. Com'è stato l'appello di oggi?",
            bodyWithoutSubject = "Ottimo lavoro su {titolo}. Com'è stato l'appello di oggi?"
        ),
        PromptTemplate(
            title = "Promosso secondo te?",
            bodyWithSubject = "Fai una stima rapida per {materia}: puoi cambiarla quando arriva la mail d'esito.",
            bodyWithoutSubject = "Fai una stima rapida per {titolo}: puoi cambiarla quando arriva la mail d'esito."
        ),
        PromptTemplate(
            title = "Come è andato {titolo}?",
            bodyWithSubject = "Traccia subito i CFU di {materia} se hai già accettato il voto.",
            bodyWithoutSubject = "Traccia subito i CFU di {titolo} se hai già accettato il voto."
        ),
        PromptTemplate(
            title = "Aggiorna la media CFU",
            bodyWithSubject = "L'esame di {materia} è concluso: salva il voto o rimanda a quando usciranno i risultati.",
            bodyWithoutSubject = "L'esame è concluso: salva il voto o rimanda a quando usciranno i risultati."
        )
    )

    private val parzialeTemplates = listOf(
        PromptTemplate(
            title = "Esonero finito: sensazioni?",
            bodyWithSubject = "Hai chiuso il parziale di {materia} ({titolo}). Quanto pensi di aver preso?",
            bodyWithoutSubject = "Hai chiuso l'esonero ({titolo}). Quanto pensi di aver preso?"
        ),
        PromptTemplate(
            title = "Parziale di {materia} fatto!",
            bodyWithSubject = "Segna una stima in trentesimi per tenere sotto controllo l'esame finale.",
            bodyWithoutSubject = "Segna una stima in trentesimi per tenere sotto controllo {titolo}."
        ),
        PromptTemplate(
            title = "Segna una stima o il voto finale",
            bodyWithSubject = "Come ti sei trovato in {materia}? Annota il risultato del parziale appena disponibile.",
            bodyWithoutSubject = "Come ti sei trovato su {titolo}? Annota il risultato appena disponibile."
        ),
        PromptTemplate(
            title = "Metà opera compiuta!",
            bodyWithSubject = "Un altro tassello di {materia} archiviato. Registra l'esito di {titolo}.",
            bodyWithoutSubject = "Un altro tassello archiviato. Registra l'esito di {titolo}."
        )
    )

    private val compitoTemplates = listOf(
        PromptTemplate(
            title = "Ce l'hai fatta con {titolo}?",
            bodyWithSubject = "Compito di {materia} in agenda: se hai finito, segnalo completato!",
            bodyWithoutSubject = "Compito in agenda: se hai finito, segnalo completato!"
        ),
        PromptTemplate(
            title = "Compito completato?",
            bodyWithSubject = "Controllo rapido su {materia}: tutto pronto per la prossima lezione?",
            bodyWithoutSubject = "Controllo rapido su {titolo}: tutto pronto per la prossima lezione?"
        ),
        PromptTemplate(
            title = "Tutto finito o serve un extra?",
            bodyWithSubject = "Chiudi {titolo} di {materia} se è fatto, oppure rimanda di 2 ore.",
            bodyWithoutSubject = "Chiudi {titolo} se è fatto, oppure rimanda di 2 ore."
        ),
        PromptTemplate(
            title = "Check veloce su {titolo}",
            bodyWithSubject = "Sei riuscito a concludere la consegna di {materia}?",
            bodyWithoutSubject = "Sei riuscito a concludere la consegna?"
        )
    )

    private val studioTemplates = listOf(
        PromptTemplate(
            title = "Chiusa la sessione di {materia}?",
            bodyWithSubject = "Hai completato {titolo}? Spuntalo per tenere aggiornato il tuo piano!",
            bodyWithoutSubject = "Hai completato {titolo}? Spuntalo per tenere aggiornato il tuo piano!"
        ),
        PromptTemplate(
            title = "Tappa completata?",
            bodyWithSubject = "Ottimo impegno su {materia}. Segna fatta {titolo} o concediti altro tempo.",
            bodyWithoutSubject = "Ottimo impegno! Segna fatta {titolo} o concediti altro tempo."
        ),
        PromptTemplate(
            title = "Come sta andando il ripasso?",
            bodyWithSubject = "Aggiorna lo stato di {titolo} ({materia}) per restare al passo.",
            bodyWithoutSubject = "Aggiorna lo stato di {titolo} per restare al passo."
        ),
        PromptTemplate(
            title = "Sessione di studio finita!",
            bodyWithSubject = "Hai coperto gli obiettivi di {materia}? Segna completato con un tocco.",
            bodyWithoutSubject = "Hai coperto gli obiettivi di {titolo}? Segna completato con un tocco."
        )
    )

    private val followUpTemplates = listOf(
        PromptTemplate(
            title = "Hai saputo il voto di {materia}?",
            bodyWithSubject = "Quando hai un attimo, registra il risultato di {titolo} per aggiornare la media.",
            bodyWithoutSubject = "Quando hai un attimo, registra il risultato di {titolo} per aggiornare la media."
        ),
        PromptTemplate(
            title = "Sono già usciti i risultati?",
            bodyWithSubject = "Ancora in attesa di {materia}? Nessuna fretta: salva una stima o ripassa più tardi.",
            bodyWithoutSubject = "Ancora in attesa di {titolo}? Nessuna fretta: salva una stima o ripassa più tardi."
        ),
        PromptTemplate(
            title = "Quando esce il voto di {titolo}, salvalo in 2 secondi!",
            bodyWithSubject = "Tieni pulita l'agenda convertendo {materia} appena ti consegnano il risultato.",
            bodyWithoutSubject = "Tieni pulita l'agenda convertendo {titolo} appena ricevi il risultato."
        ),
        PromptTemplate(
            title = "Promemoria gentile: {titolo}",
            bodyWithSubject = "Hai ancora una prova di {materia} senza voto registrato. Vuoi aggiungerlo ora?",
            bodyWithoutSubject = "Hai ancora una prova senza voto registrato. Vuoi aggiungerlo ora?"
        ),
        PromptTemplate(
            title = "Aggiorna il registro di {materia}",
            bodyWithSubject = "Basta un tocco per trasformare {titolo} nel voto ufficiale o stimato.",
            bodyWithoutSubject = "Basta un tocco per trasformare {titolo} nel voto ufficiale o stimato."
        ),
        PromptTemplate(
            title = "Voto arrivato?",
            bodyWithSubject = "Se il docente di {materia} ha pubblicato l'esito di {titolo}, inseriscilo qui.",
            bodyWithoutSubject = "Se è uscito l'esito di {titolo}, inseriscilo qui."
        )
    )

    fun pickPrompt(
        eventType: AgendaEventType,
        careerType: CareerType,
        subjectName: String?,
        eventTitle: String,
        seed: Long = eventTitle.hashCode().toLong()
    ): PostEventPrompt {
        val pool = when (eventType) {
            AgendaEventType.VERIFICA -> {
                if (careerType == CareerType.SCUOLA_MEDIA) verificaTemplates + verificaMediaExtras
                else verificaTemplates
            }
            AgendaEventType.INTERROGAZIONE -> {
                if (careerType == CareerType.SCUOLA_MEDIA) interrogazioneTemplates + interrogazioneMediaExtras
                else interrogazioneTemplates
            }
            AgendaEventType.PRATICO -> praticoTemplates
            AgendaEventType.ESAME -> esameUniTemplates
            AgendaEventType.PARZIALE -> parzialeTemplates
            AgendaEventType.COMPITO -> compitoTemplates
            AgendaEventType.STUDIO -> studioTemplates
        }
        val index = Math.floorMod(seed, pool.size.toLong()).toInt()
        return materialize(pool[index], eventType, careerType, subjectName, eventTitle)
    }

    fun pickFollowUpPrompt(
        eventType: AgendaEventType,
        careerType: CareerType,
        subjectName: String?,
        eventTitle: String,
        attempt: Int
    ): PostEventPrompt {
        val seed = eventTitle.hashCode().toLong() + attempt.toLong() * 31L
        val index = Math.floorMod(seed, followUpTemplates.size.toLong()).toInt()
        return materialize(followUpTemplates[index], eventType, careerType, subjectName, eventTitle)
    }

    internal fun poolSizeFor(eventType: AgendaEventType, careerType: CareerType): Int = when (eventType) {
        AgendaEventType.VERIFICA -> if (careerType == CareerType.SCUOLA_MEDIA) verificaTemplates.size + verificaMediaExtras.size else verificaTemplates.size
        AgendaEventType.INTERROGAZIONE -> if (careerType == CareerType.SCUOLA_MEDIA) interrogazioneTemplates.size + interrogazioneMediaExtras.size else interrogazioneTemplates.size
        AgendaEventType.PRATICO -> praticoTemplates.size
        AgendaEventType.ESAME -> esameUniTemplates.size
        AgendaEventType.PARZIALE -> parzialeTemplates.size
        AgendaEventType.COMPITO -> compitoTemplates.size
        AgendaEventType.STUDIO -> studioTemplates.size
    }

    internal fun totalTemplateCount(): Int =
        verificaTemplates.size +
            verificaMediaExtras.size +
            interrogazioneTemplates.size +
            interrogazioneMediaExtras.size +
            praticoTemplates.size +
            esameUniTemplates.size +
            parzialeTemplates.size +
            compitoTemplates.size +
            studioTemplates.size +
            followUpTemplates.size

    private fun materialize(
        template: PromptTemplate,
        eventType: AgendaEventType,
        careerType: CareerType,
        subjectName: String?,
        eventTitle: String
    ): PostEventPrompt {
        val cleanSubject = subjectName?.trim()?.ifBlank { null }
        val cleanTitle = eventTitle.trim().ifBlank { eventType.labelIt }

        val rawTitle = if (cleanSubject == null && template.title.contains("{materia}")) {
            when (eventType) {
                AgendaEventType.VERIFICA -> "Verifica archiviata!"
                AgendaEventType.INTERROGAZIONE -> "Interrogazione fatta!"
                AgendaEventType.PRATICO -> "Prova pratica completata!"
                AgendaEventType.ESAME -> "Esame concluso!"
                AgendaEventType.PARZIALE -> "Parziale completato!"
                AgendaEventType.COMPITO -> "Compito completato?"
                AgendaEventType.STUDIO -> "Sessione di studio chiusa?"
            }
        } else {
            template.title
        }

        val rawBody = if (cleanSubject != null) template.bodyWithSubject else template.bodyWithoutSubject

        val title = sanitizeText(rawTitle, cleanSubject, cleanTitle)
        val body = sanitizeText(rawBody, cleanSubject, cleanTitle)

        val registerActionLabel = when {
            eventType == AgendaEventType.ESAME -> "Verbalizza"
            eventType.isGradable -> "Registra voto"
            else -> "Segna fatto"
        }

        return PostEventPrompt(
            title = title,
            body = body,
            registerActionLabel = registerActionLabel,
            snoozeActionLabel = SNOOZE_LABEL,
            openActionLabel = OPEN_LABEL
        )
    }

    private fun sanitizeText(template: String, cleanSubject: String?, cleanTitle: String): String {
        val substituted = template
            .replace("{materia}", cleanSubject ?: "")
            .replace("{titolo}", cleanTitle)
            .replace(Regex("\\s+"), " ")
            .replace(" :", ":")
            .replace(" !", "!")
            .replace(" ?", "?")
            .replace(" ,", ",")
            .replace(" .", ".")
            .trim()
        return substituted
    }
}
