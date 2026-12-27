package com.valutami.app.ui.screens

import android.content.ActivityNotFoundException
import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import com.valutami.app.data.local.entities.ActivityHistoryEntity
import com.valutami.app.system.BiometricLockManager
import com.valutami.app.ui.theme.LocalValutaMiVisuals
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val historyDateFormatter = DateTimeFormatter.ofPattern("dd MMM • HH:mm", Locale.ITALY)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ActivityHistorySheet(
    activity: FragmentActivity?,
    entries: List<ActivityHistoryEntity>,
    protectWithOwnerAuth: Boolean,
    onClearHistory: () -> Unit,
    onNotify: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val visuals = LocalValutaMiVisuals.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedCategory by remember { mutableStateOf("TUTTE") }
    var confirmStep by remember { mutableIntStateOf(0) } // 0 = closed, 1 = first confirm, 2 = second confirm
    var showScreenLockDialog by remember { mutableStateOf(false) }

    val categories = remember(entries) {
        val dynamicCats = entries.map { it.category }.distinct().sorted()
        listOf("TUTTE") + dynamicCats
    }
    val effectiveCategory = if (selectedCategory == "TUTTE" || categories.contains(selectedCategory)) {
        selectedCategory
    } else {
        "TUTTE"
    }
    val filteredEntries = remember(entries, effectiveCategory) {
        if (effectiveCategory == "TUTTE") entries else entries.filter { it.category == effectiveCategory }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.History,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Column {
                        Text(
                            text = "Cronologia attività",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (entries.size == 1) "1 azione, solo su questo telefono" else "${entries.size} azioni, solo su questo telefono",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Chiudi")
                }
            }

            if (categories.size > 1) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    categories.forEach { cat ->
                        FilterChip(
                            selected = effectiveCategory == cat,
                            onClick = { selectedCategory = cat },
                            label = { Text(historyCategoryLabel(cat), maxLines = 1) }
                        )
                    }
                }
            }

            if (entries.isNotEmpty()) {
                OutlinedButton(
                    onClick = { confirmStep = 1 },
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Elimina cronologia", fontWeight = FontWeight.SemiBold)
                }
            }

            if (filteredEntries.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = visuals.paperCardColor,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, visuals.cardBorderColor, RoundedCornerShape(16.dp))
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "Nessuna attività nella cronologia",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Qui trovi l'elenco delle cose che fai nell'app: un voto aggiunto, un impegno spostato.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 180.dp, max = 440.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(filteredEntries, key = { it.id }) { item ->
                        ActivityHistoryRow(item)
                    }
                }
            }
        }
    }

    // Conferma 1 di 2
    if (confirmStep == 1) {
        AlertDialog(
            onDismissRequest = { confirmStep = 0 },
            icon = {
                Icon(
                    Icons.Default.DeleteOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error
                )
            },
            title = { Text("Eliminare la cronologia?") },
            text = {
                Text("Si cancella solo l'elenco delle azioni di questo percorso. Voti, impegni e sessioni di studio restano: le sessioni si eliminano dalla scheda Studio.")
            },
            confirmButton = {
                Button(
                    onClick = { confirmStep = 2 },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Continua")
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmStep = 0 }) { Text("Annulla") }
            }
        )
    }

    // Conferma 2 di 2 + verifica identità proprietario
    if (confirmStep == 2) {
        AlertDialog(
            onDismissRequest = { confirmStep = 0 },
            icon = {
                Icon(
                    Icons.Default.Security,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error
                )
            },
            title = { Text("Conferma definitiva") },
            text = {
                Text(
                    if (protectWithOwnerAuth) {
                        "Operazione irreversibile. Confermando ti verrà chiesta la verifica del proprietario (impronta, volto, PIN o password del telefono)."
                    } else {
                        "Operazione irreversibile: la cronologia eliminata non potrà essere recuperata senza un backup."
                    }
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        confirmStep = 0
                        if (protectWithOwnerAuth && activity != null) {
                            BiometricLockManager.authenticateSensitiveAction(
                                activity = activity,
                                title = "Conferma eliminazione cronologia",
                                subtitle = "Verifica di essere il proprietario del dispositivo",
                                onSuccess = {
                                    onClearHistory()
                                    onNotify("Cronologia eliminata definitivamente.")
                                },
                                onError = { msg ->
                                    onNotify("Eliminazione annullata: $msg")
                                },
                                onUnavailable = {
                                    showScreenLockDialog = true
                                }
                            )
                        } else if (protectWithOwnerAuth) {
                            onNotify("Verifica del proprietario non disponibile in questa schermata.")
                        } else {
                            onClearHistory()
                            onNotify("Cronologia eliminata definitivamente.")
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Elimina definitivamente")
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmStep = 0 }) { Text("Annulla") }
            }
        )
    }

    if (showScreenLockDialog) {
        ScreenLockRequiredDialog(
            onDismiss = { showScreenLockDialog = false },
            onOpenSettingsFailed = {
                onNotify("Apri manualmente Impostazioni Android → Sicurezza per impostare PIN, password o impronta.")
            }
        )
    }
}

@Composable
internal fun ScreenLockRequiredDialog(
    onDismiss: () -> Unit,
    onOpenSettingsFailed: () -> Unit = {}
) {
    val context = LocalContext.current
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Default.Security,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = { Text("Blocco schermo richiesto") },
        text = {
            Text(
                "Per autorizzare azioni sensibili e proteggere i tuoi dati, attiva un PIN, una password, una sequenza o un'impronta digitale nelle impostazioni di sicurezza di Android."
            )
        },
        confirmButton = {
            Button(
                onClick = {
                    onDismiss()
                    val opened = try {
                        context.startActivity(Intent(Settings.ACTION_SECURITY_SETTINGS))
                        true
                    } catch (_: ActivityNotFoundException) {
                        try {
                            context.startActivity(Intent(Settings.ACTION_SETTINGS))
                            true
                        } catch (_: ActivityNotFoundException) {
                            false
                        }
                    }
                    if (!opened) onOpenSettingsFailed()
                }
            ) {
                Text("Apri impostazioni")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Chiudi") }
        }
    )
}

@Composable
private fun ActivityHistoryRow(item: ActivityHistoryEntity) {
    val visuals = LocalValutaMiVisuals.current
    val formattedTime = remember(item.timestampMillis) {
        Instant.ofEpochMilli(item.timestampMillis)
            .atZone(ZoneId.systemDefault())
            .format(historyDateFormatter)
    }
    val (badgeBg, badgeFg) = historyCategoryColors(item.category)

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = visuals.paperCardColor,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, visuals.cardBorderColor, RoundedCornerShape(14.dp))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(shape = RoundedCornerShape(6.dp), color = badgeBg) {
                    Text(
                        text = historyCategoryLabel(item.category),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = badgeFg,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                    )
                }
                Text(
                    text = formattedTime,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = item.actionTitle,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (item.details.isNotBlank()) {
                Text(
                    text = item.details,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

private fun historyCategoryLabel(code: String): String = when (code) {
    "TUTTE" -> "Tutte"
    "VOTO" -> "Voto"
    "ESAME" -> "Esame"
    "AGENDA" -> "Agenda"
    "ORARIO" -> "Orario"
    "MATERIA" -> "Materia"
    "STUDIO" -> "Studio"
    "BACKUP" -> "Backup"
    "CARRIERA" -> "Carriera"
    "PRESENZA" -> "Presenza"
    "SICUREZZA" -> "Sicurezza"
    else -> code
}

@Composable
private fun historyCategoryColors(code: String): Pair<androidx.compose.ui.graphics.Color, androidx.compose.ui.graphics.Color> {
    val scheme = MaterialTheme.colorScheme
    return when (code) {
        "VOTO", "ESAME" -> scheme.primaryContainer to scheme.onPrimaryContainer
        "SICUREZZA" -> scheme.errorContainer to scheme.onErrorContainer
        "BACKUP" -> scheme.tertiaryContainer to scheme.onTertiaryContainer
        else -> scheme.secondaryContainer to scheme.onSecondaryContainer
    }
}
