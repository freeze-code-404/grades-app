package com.valutami.app.data.export

import com.valutami.app.data.local.entities.ValutaMiBackupPayload
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

object JsonBackupManager {
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun serialize(payload: ValutaMiBackupPayload): String = json.encodeToString(payload)

    fun deserialize(rawJson: String): Result<ValutaMiBackupPayload> = runCatching {
        json.decodeFromString<ValutaMiBackupPayload>(rawJson)
    }
}
