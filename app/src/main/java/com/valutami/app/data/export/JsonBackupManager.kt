package com.valutami.app.data.export

import com.valutami.app.data.local.entities.ValutaMiBackupPayload
import kotlinx.serialization.SerializationException
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject

object JsonBackupManager {
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun serialize(payload: ValutaMiBackupPayload): String = json.encodeToString(payload)

    /** Failures carry a message ready to be shown to the student. */
    fun deserialize(rawJson: String): Result<ValutaMiBackupPayload> = runCatching {
        val element = try {
            json.parseToJsonElement(rawJson)
        } catch (e: SerializationException) {
            throw IllegalArgumentException("Questo file non è un backup di ValutaMi, oppure è incompleto.", e)
        }
        if (element !is JsonObject || !element.containsKey("careers")) {
            throw IllegalArgumentException("Questo file non è un backup di ValutaMi.")
        }
        val payload = try {
            json.decodeFromJsonElement(ValutaMiBackupPayload.serializer(), element)
        } catch (e: IllegalArgumentException) {
            throw IllegalArgumentException("Questo backup è di una versione più recente, oppure è rovinato. Aggiorna ValutaMi e riprova.", e)
        }
        if (payload.careers.isEmpty()) {
            throw IllegalArgumentException("Questo backup è vuoto.")
        }
        payload
    }
}
