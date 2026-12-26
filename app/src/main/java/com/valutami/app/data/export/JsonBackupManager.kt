package com.valutami.app.data.export

import com.valutami.app.data.local.entities.ValutaMiBackupPayload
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

    fun deserialize(rawJson: String): Result<ValutaMiBackupPayload> = runCatching {
        val element = json.parseToJsonElement(rawJson)
        if (element !is JsonObject || !element.containsKey("careers")) {
            throw IllegalArgumentException("File JSON non valido: struttura backup ValutaMi mancante ('careers').")
        }
        val payload = json.decodeFromJsonElement(ValutaMiBackupPayload.serializer(), element)
        if (payload.careers.isEmpty()) {
            throw IllegalArgumentException("Backup JSON vuoto: nessuna carriera trovata nel file.")
        }
        payload
    }
}
