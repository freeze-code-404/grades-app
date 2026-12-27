package com.valutami.app.ui.components

import android.content.ActivityNotFoundException
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.valutami.app.data.backup.AutoBackup
import com.valutami.app.data.export.JsonBackupManager
import com.valutami.app.data.local.AutoBackupState
import com.valutami.app.data.local.entities.ValutaMiBackupPayload
import com.valutami.app.ui.theme.LocalValutaMiVisuals
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** Opens the system file picker (Drive included) and reads a backup from it. */
@Composable
fun rememberBackupPicker(onPicked: (ValutaMiBackupPayload) -> Unit, onError: (String) -> Unit): () -> Unit {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                val raw = runCatching { context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } }.getOrNull()
                raw?.let { JsonBackupManager.deserialize(it) }
            }
            when {
                result == null -> onError("Non riesco ad aprire questo file.")
                else -> result.onSuccess(onPicked).onFailure { onError(it.message ?: "Questo file non è un backup di ValutaMi.") }
            }
        }
    }
    return {
        try {
            // Drive often gives .json files a generic type, so every file can be picked.
            launcher.launch(arrayOf("*/*"))
        } catch (e: ActivityNotFoundException) {
            onError("Su questo telefono manca l'app per scegliere i file.")
        }
    }
}

@Composable
fun RestoreBackupDialog(payload: ValutaMiBackupPayload, mergesWithCurrentData: Boolean, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    val grades = payload.schoolGrades.size + payload.universityExams.size
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Ripristinare questa copia?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Salvata ${momentLabel(payload.exportedAtMillis)}", fontWeight = FontWeight.SemiBold)
                Text(payload.careers.joinToString("\n") { "${it.name}, ${it.academicYearLabel}" })
                Text(
                    "$grades voti, ${payload.agendaEvents.size} impegni, ${payload.timetableSlots.size} lezioni",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (mergesWithCurrentData) {
                    Text("Quello che hai aggiunto dopo resta. Se una cosa è in entrambi, vince la copia. Potrai annullare.")
                }
            }
        },
        confirmButton = { Button(onClick = onConfirm) { Text("Ripristina") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annulla") } }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AutoBackupPanel(
    state: AutoBackupState,
    busy: Boolean,
    onChoose: (Uri) -> Unit,
    onRunNow: () -> Unit,
    onDisable: () -> Unit,
    onError: (String) -> Unit
) {
    val visuals = LocalValutaMiVisuals.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri -> uri?.let(onChoose) }
    fun choose() {
        try {
            launcher.launch(AutoBackup.suggestedFileName())
        } catch (e: ActivityNotFoundException) {
            onError("Su questo telefono manca l'app per scegliere i file.")
        }
    }
    val active = state.uri != null
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        val (icon, tint) = when {
            !active -> Icons.Default.CloudOff to MaterialTheme.colorScheme.onSurfaceVariant
            state.lastError != null -> Icons.Default.ErrorOutline to MaterialTheme.colorScheme.error
            else -> Icons.Default.CheckCircle to visuals.successColor
        }
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(28.dp))
        Column(Modifier.weight(1f)) {
            Text(
                when {
                    !active -> "Copia automatica spenta"
                    busy -> "Salvo la copia…"
                    state.lastSuccessMillis > 0 -> "Copia salvata ${momentLabel(state.lastSuccessMillis)}"
                    else -> "Copia automatica attiva"
                },
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                when {
                    !active -> "Scegli Google Drive: ogni giorno ValutaMi aggiorna lì i tuoi dati. Se cambi telefono li ritrovi."
                    state.lastError != null -> state.lastError
                    else -> "${state.fileName}, si aggiorna ogni giorno"
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (!active) {
            Button(onClick = { choose() }, enabled = !busy) { Text("Scegli dove salvare") }
        } else {
            Button(onClick = onRunNow, enabled = !busy) { Text("Salva adesso") }
            OutlinedButton(onClick = { choose() }, enabled = !busy) { Text("Cambia posto") }
            TextButton(onClick = onDisable, enabled = !busy) { Text("Spegni") }
        }
    }
}

/** "oggi alle 14:03", "ieri alle 9:10", "il ven 18 set alle 20:00". */
fun momentLabel(millis: Long): String {
    val time = Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault())
    val day = friendlyDate(time.toLocalDate())
    val clock = time.format(DateTimeFormatter.ofPattern("H:mm"))
    return if (day == "Oggi" || day == "Ieri") "${day.lowercase()} alle $clock" else "il $day alle $clock"
}
