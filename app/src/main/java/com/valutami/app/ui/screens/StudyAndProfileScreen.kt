package com.valutami.app.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import android.Manifest
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.valutami.app.R
import com.valutami.app.data.export.CsvImportExportManager
import com.valutami.app.data.export.CsvImportRowPreview
import com.valutami.app.data.export.PdfReportGenerator
import com.valutami.app.data.local.entities.AppIconVariant
import com.valutami.app.data.local.entities.CareerEntity
import com.valutami.app.data.local.entities.CareerType
import com.valutami.app.data.local.entities.CategoryAverageMode
import com.valutami.app.data.local.entities.DesignStyle
import com.valutami.app.data.local.entities.FontPreset
import com.valutami.app.data.local.entities.GradientPreset
import com.valutami.app.data.local.entities.SchoolYearTier
import com.valutami.app.data.local.entities.ThemeMode
import com.valutami.app.system.FileShareHelper
import com.valutami.app.system.SchoolGeofenceManager
import com.valutami.app.system.SmartNotificationScheduler
import com.valutami.app.ui.ValutaMiUiState
import com.valutami.app.ui.ValutaMiViewModel
import com.valutami.app.ui.components.StudyPlanGeneratorDialog
import com.valutami.app.ui.components.pressScale
import com.valutami.app.ui.theme.LocalValutaMiVisuals
import com.valutami.app.ui.theme.gradientPreviewColors
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StudyAndProfileScreen(
    activity: FragmentActivity,
    uiState: ValutaMiUiState,
    vm: ValutaMiViewModel
) {
    val career = uiState.activeCareer ?: return
    val visuals = LocalValutaMiVisuals.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    // Global Live Focus Timer state
    val focusState by vm.focusState.collectAsStateWithLifecycle()
    val focusSecondsTotal = uiState.preferences.pomodoroFocusMinutes * 60
    val displayTotal = if (focusState.isActive) focusState.totalSeconds.coerceAtLeast(1) else focusSecondsTotal.coerceAtLeast(1)
    val displayRemaining = if (focusState.isActive) focusState.remainingSeconds else focusSecondsTotal
    val isBreakPhase = focusState.isActive && focusState.isBreakPhase
    val isRunning = focusState.isActive && focusState.isRunning
    var selectedSubjectId by remember(uiState.subjects) { mutableStateOf(uiState.subjects.firstOrNull()?.id) }

    var showNewCareerDialog by remember { mutableStateOf(false) }
    var showEditCareerDialog by remember { mutableStateOf(false) }
    var showFormulasDialog by remember { mutableStateOf(false) }
    var showProUnlockDialog by remember { mutableStateOf(false) }
    var showStudyPlanDialog by remember { mutableStateOf(false) }
    var csvPreviewRows by remember { mutableStateOf<List<CsvImportRowPreview>?>(null) }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { perms ->
        val granted = perms[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            perms[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            val coords = SchoolGeofenceManager.captureCurrentLocation(context)
            if (coords != null) {
                vm.updateSchoolGeofence(
                    enabled = true,
                    schoolName = uiState.preferences.schoolName,
                    lat = coords.first,
                    lng = coords.second,
                    radiusMeters = uiState.preferences.schoolRadiusMeters,
                    autoSilent = uiState.preferences.autoSilentAtSchool
                )
                vm.showMessage("Posizione GPS della scuola salvata!")
            } else {
                vm.showMessage("Permesso concesso, ma segnale GPS non ancora pronto. Usa pure la simulazione!")
            }
        } else {
            vm.showMessage("Permesso posizione negato. Puoi comunque usare 'Simula arrivo a scuola'.")
        }
    }

    val csvImportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            val raw = runCatching { context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } }.getOrNull()
            if (!raw.isNullOrBlank()) {
                csvPreviewRows = CsvImportExportManager.previewImport(raw, career)
            } else {
                vm.showMessage("Impossibile leggere il file CSV selezionato.")
            }
        }
    }

    val jsonRestoreLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            val raw = runCatching { context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } }.getOrNull()
            if (!raw.isNullOrBlank()) {
                vm.restoreBackupJson(raw)
            } else {
                vm.showMessage("File JSON non leggibile.")
            }
        }
    }

    val totalStudiedMinutes = remember(uiState.studySessions) { uiState.studySessions.sumOf { it.durationMinutes } }
    val subjectMap = remember(uiState.subjects) { uiState.subjects.associateBy { it.id } }
    val minutesBySubject = remember(uiState.studySessions) {
        uiState.studySessions.groupBy { it.subjectId }.mapValues { (_, list) -> list.sumOf { it.durationMinutes } }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, top = 12.dp, end = 16.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text("Studio, Estetica e Profilo", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        }

        // Global Live Pomodoro card with hero gradient
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(visuals.heroBrush)
                    .padding(18.dp)
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    Text(
                        if (isBreakPhase) "PAUSA RIGENERANTE (LIVE)" else "TIMER FOCUS LIVE",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = visuals.heroMutedColor
                    )
                    Text(
                        String.format(Locale.ITALY, "%02d:%02d", displayRemaining / 60, displayRemaining % 60),
                        style = MaterialTheme.typography.displayMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    LinearProgressIndicator(
                        progress = { ((displayTotal - displayRemaining).toFloat() / displayTotal.toFloat()).coerceIn(0f, 1f) },
                        color = Color.White,
                        trackColor = Color.White.copy(alpha = 0.25f),
                        modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(999.dp))
                    )
                    if (uiState.subjects.isNotEmpty()) {
                        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            uiState.subjects.forEach { s ->
                                FilterChip(selected = selectedSubjectId == s.id, onClick = { selectedSubjectId = s.id }, label = { Text(s.shortCode, maxLines = 1) })
                            }
                        }
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                if (!focusState.isActive) {
                                    val subName = subjectMap[selectedSubjectId]?.name ?: "Studio personale"
                                    vm.startFocusSession(
                                        context = context,
                                        title = subName,
                                        subjectId = selectedSubjectId,
                                        minutes = uiState.preferences.pomodoroFocusMinutes,
                                        openFullScreen = false
                                    )
                                } else {
                                    vm.toggleFocusPause(context)
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = MaterialTheme.colorScheme.primary)
                        ) {
                            Icon(if (isRunning) Icons.Default.Pause else Icons.Default.PlayArrow, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text(if (isRunning) "Pausa" else if (focusState.isActive) "Riprendi" else "Avvia")
                        }
                        if (focusState.isActive) {
                            OutlinedButton(
                                onClick = { vm.setFocusFullScreen(true) },
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                                border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.55f))
                            ) {
                                Icon(Icons.Default.OpenInFull, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Schermo intero")
                            }
                            OutlinedButton(
                                onClick = { vm.stopFocusSession(context) },
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                                border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.55f))
                            ) {
                                Icon(Icons.Default.Refresh, contentDescription = null)
                                Spacer(Modifier.width(4.dp))
                                Text("Reset")
                            }
                        } else {
                            OutlinedButton(
                                onClick = { showStudyPlanDialog = true },
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                                border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.55f))
                            ) {
                                Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Piano Studio")
                            }
                        }
                    }
                    Text("Totale studiato: ${totalStudiedMinutes / 60}h ${totalStudiedMinutes % 60}m • Notifica live attiva durante il timer", style = MaterialTheme.typography.bodySmall, color = visuals.heroMutedColor)
                    if (minutesBySubject.isNotEmpty()) {
                        Text(
                            minutesBySubject.entries.take(3).joinToString(" • ") { (sid, mins) ->
                                "${subjectMap[sid]?.shortCode ?: "Gen"}: ${mins}m"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = visuals.heroMutedColor
                        )
                    }
                }
            }
        }

        // Dual Design Style Switcher: Design B (Ellie Editorial, Default) vs Design C (Appscuola Bento)
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth().border(1.dp, visuals.cardBorderColor, RoundedCornerShape(20.dp))
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Stile Interfaccia (Design B ↔ Design C)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("Cambia subito tra l'estetica editoriale predefinita e la variante Bento scolastica senza toccare i tuoi dati.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        DesignStyle.entries.forEach { style ->
                            val selected = uiState.preferences.designStyle == style
                            val isB = style == DesignStyle.ELLIE_EDITORIAL
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = if (isB) Color(0xFFF8F6F1) else Color(0xFFEFF6FF),
                                modifier = Modifier
                                    .weight(1f)
                                    .border(if (selected) 2.dp else 1.dp, if (selected) (if (isB) Color(0xFF111111) else Color(0xFF2563EB)) else visuals.cardBorderColor, RoundedCornerShape(16.dp))
                                    .clip(RoundedCornerShape(16.dp))
                                    .pressScale(0.97f)
                                    .clickable { vm.setDesignStyle(style) }
                            ) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = if (isB) Color(0xFFFDE68A) else Color(0xFF2563EB)
                                        ) {
                                            Text(
                                                style.shortIt,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = if (isB) Color(0xFF111111) else Color.White,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                        if (selected) Icon(Icons.Default.Check, contentDescription = null, tint = if (isB) Color(0xFF111111) else Color(0xFF2563EB), modifier = Modifier.size(16.dp))
                                    }
                                    Text(style.labelIt, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = Color(0xFF141414), maxLines = 1)
                                    Text(style.subtitleIt, style = MaterialTheme.typography.labelSmall, color = Color(0xFF525866), maxLines = 2, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }
            }
        }

        // ValutaMi Pro • In-App Icon Switcher (Premium Feature)
        item {
            val isPro = uiState.preferences.isPremiumUnlocked
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth().border(1.dp, visuals.cardBorderColor, RoundedCornerShape(20.dp))
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Default.WorkspacePremium, contentDescription = null, tint = Color(0xFFD97706))
                            Text("Icona App (ValutaMi Pro)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = if (isPro) visuals.successContainer else Color(0xFFFEF3C7),
                            modifier = Modifier.clip(RoundedCornerShape(999.dp)).clickable { showProUnlockDialog = true }
                        ) {
                            Text(
                                if (isPro) "PRO ATTIVO" else "Sblocca Beta",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (isPro) visuals.successColor else Color(0xFF92400E),
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                    Text("L'icona predefinita v1.5 rimane attiva finché non ne scegli un'altra.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    AppIconVariant.entries.chunked(2).forEach { pair ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            pair.forEach { variant ->
                                val selected = uiState.preferences.selectedAppIcon == variant
                                val locked = variant.isPro && !isPro
                                val iconBgRes = when (variant) {
                                    AppIconVariant.CLASSICA -> R.drawable.ic_launcher_background
                                    AppIconVariant.EDITORIAL -> R.drawable.ic_launcher_editorial_bg
                                    AppIconVariant.BENTO -> R.drawable.ic_launcher_bento_bg
                                    AppIconVariant.MIDNIGHT -> R.drawable.ic_launcher_midnight_bg
                                }
                                val iconFgRes = when (variant) {
                                    AppIconVariant.CLASSICA -> R.drawable.ic_launcher_foreground
                                    AppIconVariant.EDITORIAL -> R.drawable.ic_launcher_editorial_fg
                                    AppIconVariant.BENTO -> R.drawable.ic_launcher_bento_fg
                                    AppIconVariant.MIDNIGHT -> R.drawable.ic_launcher_midnight_fg
                                }
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (selected) 0.72f else 0.35f),
                                    modifier = Modifier
                                        .weight(1f)
                                        .border(if (selected) 2.dp else 1.dp, if (selected) MaterialTheme.colorScheme.primary else visuals.cardBorderColor, RoundedCornerShape(14.dp))
                                        .clip(RoundedCornerShape(14.dp))
                                        .pressScale(0.97f)
                                        .clickable {
                                            if (locked) showProUnlockDialog = true else vm.selectAppIcon(context, variant)
                                        }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(42.dp)
                                                .clip(RoundedCornerShape(11.dp))
                                                .border(0.5.dp, Color.Black.copy(alpha = 0.08f), RoundedCornerShape(11.dp)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Image(
                                                painter = painterResource(iconBgRes),
                                                contentDescription = null,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                            Image(
                                                painter = painterResource(iconFgRes),
                                                contentDescription = variant.labelIt,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                                Text(variant.labelIt.substringBefore(" "), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, maxLines = 1)
                                                if (locked) Icon(Icons.Default.Lock, contentDescription = "Pro", modifier = Modifier.size(12.dp), tint = Color(0xFFD97706))
                                                if (selected) Icon(Icons.Default.Check, contentDescription = "Attiva", modifier = Modifier.size(13.dp), tint = MaterialTheme.colorScheme.primary)
                                            }
                                            Text(if (variant.isPro) "PRO" else "Default", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Geofence: "Arrivi a scuola?" (Appscuola Android-native feature)
        item {
            var schoolNameEdit by remember(uiState.preferences.schoolName) { mutableStateOf(uiState.preferences.schoolName) }
            val hasUnsavedSchoolName = schoolNameEdit.trim() != uiState.preferences.schoolName.trim()
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth().border(1.dp, visuals.cardBorderColor, RoundedCornerShape(20.dp))
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.LocationOn, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("Arrivi a scuola? (Geofence)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    Text(
                        "Silenzia la suoneria (Non Disturbare) e mostra l'orario di oggi quando arrivi a scuola. La posizione resta solo sul telefono.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = schoolNameEdit,
                        onValueChange = { schoolNameEdit = it },
                        label = { Text("Nome scuola / campus") },
                        singleLine = true,
                        trailingIcon = {
                            if (hasUnsavedSchoolName && schoolNameEdit.isNotBlank()) {
                                IconButton(onClick = {
                                    vm.updateSchoolGeofence(
                                        uiState.preferences.schoolGeofenceEnabled,
                                        schoolNameEdit.trim(),
                                        uiState.preferences.schoolLat,
                                        uiState.preferences.schoolLng,
                                        uiState.preferences.schoolRadiusMeters,
                                        uiState.preferences.autoSilentAtSchool
                                    )
                                }) {
                                    Icon(Icons.Default.Check, contentDescription = "Salva nome scuola", tint = MaterialTheme.colorScheme.primary)
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Auto-silenzioso all'arrivo", modifier = Modifier.weight(1f))
                        Switch(
                            checked = uiState.preferences.autoSilentAtSchool,
                            onCheckedChange = {
                                vm.updateSchoolGeofence(
                                    uiState.preferences.schoolGeofenceEnabled,
                                    schoolNameEdit.trim(),
                                    uiState.preferences.schoolLat,
                                    uiState.preferences.schoolLng,
                                    uiState.preferences.schoolRadiusMeters,
                                    it
                                )
                            }
                        )
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(150, 200, 300, 500).forEach { r ->
                            FilterChip(
                                selected = uiState.preferences.schoolRadiusMeters == r,
                                onClick = {
                                    vm.updateSchoolGeofence(
                                        uiState.preferences.schoolGeofenceEnabled,
                                        schoolNameEdit.trim(),
                                        uiState.preferences.schoolLat,
                                        uiState.preferences.schoolLng,
                                        r,
                                        uiState.preferences.autoSilentAtSchool
                                    )
                                },
                                label = { Text("${r}m") }
                            )
                        }
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = {
                            vm.updateSchoolGeofence(
                                true, schoolNameEdit.trim(), uiState.preferences.schoolLat, uiState.preferences.schoolLng,
                                uiState.preferences.schoolRadiusMeters, uiState.preferences.autoSilentAtSchool
                            )
                            locationPermissionLauncher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
                        }) {
                            Text("Salva GPS", maxLines = 1)
                        }
                        if (uiState.preferences.schoolLat != null && uiState.preferences.schoolLng != null) {
                            OutlinedButton(onClick = {
                                vm.evaluateOrSimulateSchoolArrival(context, simulateArrival = false)
                            }) {
                                Text("Verifica GPS ora", maxLines = 1)
                            }
                        }
                        if (!SchoolGeofenceManager.hasDndPermission(context)) {
                            OutlinedButton(onClick = { SchoolGeofenceManager.openDndPermissionSettings(context) }) {
                                Text("Permesso Silenzioso", maxLines = 1)
                            }
                        }
                        Button(onClick = {
                            if (uiState.preferences.isAtSchoolActive) vm.leaveSchoolMode(context)
                            else vm.evaluateOrSimulateSchoolArrival(context, simulateArrival = true)
                        }) {
                            Text(if (uiState.preferences.isAtSchoolActive) "Esci da scuola" else "Simula arrivo", maxLines = 1)
                        }
                    }
                    if (uiState.preferences.schoolLat != null && uiState.preferences.schoolLng != null) {
                        Text(
                            "Coordinate salvate: ${String.format(Locale.ITALY, "%.4f, %.4f", uiState.preferences.schoolLat, uiState.preferences.schoolLng)} • Raggio ${uiState.preferences.schoolRadiusMeters}m",
                            style = MaterialTheme.typography.labelSmall,
                            color = visuals.successColor
                        )
                    }
                }
            }
        }

        // Gradient Themes & Typography Card (NEW in v1.5 + OpenDyslexic in v2.0)
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth().border(1.dp, visuals.cardBorderColor, RoundedCornerShape(20.dp))
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Estetica, Gradienti e Font", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("Tema luminosità", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        ThemeMode.entries.forEach { mode ->
                            FilterChip(
                                selected = uiState.preferences.themeMode == mode,
                                onClick = { vm.setThemeMode(mode) },
                                label = { Text(mode.labelIt) }
                            )
                        }
                    }

                    Text("Gradienti di colore predefinite", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        GradientPreset.entries.chunked(2).forEach { pair ->
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                pair.forEach { preset ->
                                    val selected = !uiState.preferences.dynamicColorEnabled && uiState.preferences.gradientPreset == preset
                                    val borderCol by animateColorAsState(
                                        targetValue = if (selected) MaterialTheme.colorScheme.primary else visuals.cardBorderColor,
                                        label = "gradBorder"
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (selected) 0.7f else 0.35f),
                                        modifier = Modifier
                                            .weight(1f)
                                            .border(if (selected) 2.dp else 1.dp, borderCol, RoundedCornerShape(14.dp))
                                            .clip(RoundedCornerShape(14.dp))
                                            .pressScale(0.97f)
                                            .clickable { vm.setGradientPreset(preset) }
                                    ) {
                                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(34.dp)
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .background(Brush.linearGradient(gradientPreviewColors(preset, visuals.isDark)))
                                            ) {
                                                if (selected) {
                                                    Box(
                                                        modifier = Modifier
                                                            .align(Alignment.TopEnd)
                                                            .padding(4.dp)
                                                            .size(18.dp)
                                                            .clip(CircleShape)
                                                            .background(Color.White),
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        Icon(Icons.Default.Check, contentDescription = null, tint = Color(0xFF0F172A), modifier = Modifier.size(12.dp))
                                                    }
                                                }
                                            }
                                            Text(preset.labelIt, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text(preset.subtitleIt, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Text("Stile tipografico (numeri tabulari)", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        FontPreset.entries.forEach { fp ->
                            val selected = uiState.preferences.fontPreset == fp
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { vm.setFontPreset(fp) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(fp.labelIt, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                        Text(fp.subtitleIt, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    if (selected) Icon(Icons.Default.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Effetti animati obiettivi e bei voti", modifier = Modifier.weight(1f))
                        Switch(checked = uiState.preferences.celebrationsEnabled, onCheckedChange = { vm.setCelebrationsEnabled(it) })
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Colori dinamici Material You (sovrascrive gradiente)", modifier = Modifier.weight(1f))
                        Switch(checked = uiState.preferences.dynamicColorEnabled, onCheckedChange = { vm.setDynamicColor(it) })
                    }
                }
            }
        }

        // Careers & Formulas card
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth().border(1.dp, visuals.cardBorderColor, RoundedCornerShape(20.dp))
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Carriere e Formule di calcolo", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        "Attiva: ${career.name} (${career.type.labelIt}) • Obiettivo media ${String.format(Locale.ITALY, "%.1f", career.targetAverage)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { showNewCareerDialog = true }) { Text("+ Nuova carriera") }
                        OutlinedButton(onClick = { showEditCareerDialog = true }) {
                            Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Modifica")
                        }
                        OutlinedButton(onClick = { showFormulasDialog = true }) { Text("Formule") }
                    }
                }
            }
        }

        // Export / Import / Backup card
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth().border(1.dp, visuals.cardBorderColor, RoundedCornerShape(20.dp))
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Report PDF, Importazione e Backup", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("Il nuovo PDF v1.5 include grafici vettoriali, confronto obiettivi e previsioni.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                val file = PdfReportGenerator.generateCareerReportPdf(
                                    context, career, uiState.periods, uiState.subjects,
                                    uiState.schoolGrades, uiState.universityExams, uiState.attendanceRecords
                                )
                                FileShareHelper.shareFile(context, file, "application/pdf", "Esporta report PDF v1.5")
                            }
                        ) {
                            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Report PDF con grafici")
                        }
                        OutlinedButton(
                            onClick = {
                                val csv = if (career.type == CareerType.SCUOLA) {
                                    CsvImportExportManager.exportSchoolGradesToCsv(uiState.subjects, uiState.periods, uiState.schoolGrades)
                                } else {
                                    CsvImportExportManager.exportUniversityExamsToCsv(uiState.subjects, uiState.universityExams)
                                }
                                val file = FileShareHelper.writeExportFile(context, "ValutaMi_${career.type.name.lowercase()}.csv", csv)
                                FileShareHelper.shareFile(context, file, "text/csv", "Esporta CSV")
                            }
                        ) { Text("Esporta CSV") }
                        OutlinedButton(onClick = { csvImportLauncher.launch("*/*") }) {
                            Icon(Icons.Default.Upload, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Importa CSV")
                        }
                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    val json = vm.buildBackupJson()
                                    val file = FileShareHelper.writeExportFile(context, "ValutaMi_Backup_v1.5_${LocalDate.now()}.json", json)
                                    FileShareHelper.shareFile(context, file, "application/json", "Salva backup JSON")
                                }
                            }
                        ) { Text("Backup JSON") }
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = { jsonRestoreLauncher.launch("*/*") }) { Text("Ripristina backup JSON") }
                        TextButton(onClick = { vm.loadDemoData() }) { Text("Carica dati demo") }
                    }
                }
            }
        }

        // Cloud Sync card
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth().border(1.dp, visuals.cardBorderColor, RoundedCornerShape(20.dp))
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Cloud, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("Cloud Sync (Firebase)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    Text(uiState.syncState.statusMessage, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (uiState.syncState.isFirebaseConfigured) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (!uiState.syncState.isSignedIn) {
                                Button(onClick = { vm.signInGoogle(activity) }) { Text("Accedi con Google") }
                            } else {
                                Button(onClick = { vm.triggerSyncNow() }, enabled = !uiState.syncState.isSyncing) {
                                    Text(if (uiState.syncState.isSyncing) "Sincronizzo…" else "Sincronizza ora")
                                }
                                OutlinedButton(onClick = { vm.signOutGoogle() }) { Text("Esci") }
                            }
                        }
                    }
                }
            }
        }

        // Notifications & Security card
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth().border(1.dp, visuals.cardBorderColor, RoundedCornerShape(20.dp))
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Notifiche e Privacy", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Notifiche intelligenti e riepilogo serale", modifier = Modifier.weight(1f))
                        Switch(
                            checked = uiState.preferences.notificationsEnabled,
                            onCheckedChange = { enabled ->
                                vm.updateNotificationSettings(
                                    enabled, uiState.preferences.advanceWarningDaysCsv,
                                    uiState.preferences.eveningDigestMinutes, uiState.preferences.postEventPromptEnabled
                                )
                                SmartNotificationScheduler.scheduleDailyDigest(context, enabled, uiState.preferences.eveningDigestMinutes)
                            }
                        )
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Blocco privacy biometrico (impronta/volto)", modifier = Modifier.weight(1f))
                        Switch(checked = uiState.preferences.biometricLockEnabled, onCheckedChange = { vm.setBiometricLock(it) })
                    }
                    Text("ValutaMi v2.0.0 • Tutti i dati salvati in locale in sicurezza", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }

    if (showProUnlockDialog) {
        val isPro = uiState.preferences.isPremiumUnlocked
        AlertDialog(
            onDismissRequest = { showProUnlockDialog = false },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.WorkspacePremium, contentDescription = null, tint = Color(0xFFD97706))
                    Text("ValutaMi Pro", fontWeight = FontWeight.Bold)
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        if (isPro) "Hai già sbloccato ValutaMi Pro (Accesso Beta)! Puoi cambiare icona dell'app liberamente."
                        else "Sblocca le icone esclusive dell'app (Editorial Paper, Vivid Bento, Midnight Neon) e le future personalizzazioni premium.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text("• Icona Editorial Paper (Stile B)\n• Icona Vivid Bento (Stile C)\n• Icona Midnight Neon (OLED)\n• Supporto continuo allo sviluppo", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (!isPro) vm.setPremiumUnlocked(true)
                    showProUnlockDialog = false
                }) {
                    Text(if (isPro) "Perfetto" else "Attiva Gratis (Beta)")
                }
            },
            dismissButton = {
                if (isPro) {
                    TextButton(onClick = { vm.setPremiumUnlocked(false); showProUnlockDialog = false }) { Text("Torna a Free") }
                } else {
                    TextButton(onClick = { showProUnlockDialog = false }) { Text("Chiudi") }
                }
            }
        )
    }

    if (showStudyPlanDialog) {
        StudyPlanGeneratorDialog(
            careerId = career.id,
            subjects = uiState.subjects,
            upcomingEvents = uiState.agendaEvents.filter { !it.isCompleted },
            onDismiss = { showStudyPlanDialog = false },
            onApplyPlan = { subId, examTitle, steps ->
                vm.applyGeneratedStudyPlan(career.id, subId, examTitle, steps)
                showStudyPlanDialog = false
            }
        )
    }

    if (showNewCareerDialog) {
        var name by remember { mutableStateOf("") }
        var type by remember { mutableStateOf(CareerType.UNIVERSITA) }
        var year by remember { mutableStateOf("${LocalDate.now().year}/${LocalDate.now().year + 1}") }
        AlertDialog(
            onDismissRequest = { showNewCareerDialog = false },
            title = { Text("Nuova Carriera") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CareerType.entries.forEach { t ->
                            FilterChip(selected = type == t, onClick = { type = t }, label = { Text(t.labelIt) })
                        }
                    }
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Nome percorso") }, singleLine = true)
                    OutlinedTextField(value = year, onValueChange = { year = it }, label = { Text("Anno scolastico/accademico") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(enabled = name.isNotBlank(), onClick = {
                    vm.createCareerFromOnboarding(
                        name, type, year,
                        if (type == CareerType.SCUOLA) listOf("Trimestre", "Pentamestre") else listOf("1° Semestre", "2° Semestre"),
                        emptyList()
                    )
                    showNewCareerDialog = false
                }) { Text("Crea") }
            },
            dismissButton = { TextButton(onClick = { showNewCareerDialog = false }) { Text("Annulla") } }
        )
    }

    if (showEditCareerDialog) {
        var name by remember(career.id) { mutableStateOf(career.name) }
        var year by remember(career.id) { mutableStateOf(career.academicYearLabel) }
        var targetAvg by remember(career.id) { mutableStateOf(String.format(Locale.US, "%.1f", career.targetAverage)) }
        AlertDialog(
            onDismissRequest = { showEditCareerDialog = false },
            title = { Text("Modifica Carriera") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Nome percorso") }, singleLine = true)
                    OutlinedTextField(value = year, onValueChange = { year = it }, label = { Text("Anno scolastico/accademico") }, singleLine = true)
                    OutlinedTextField(value = targetAvg, onValueChange = { targetAvg = it }, label = { Text("Obiettivo media generale") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(enabled = name.isNotBlank(), onClick = {
                    val parsedTarget = targetAvg.replace(",", ".").toDoubleOrNull()?.let {
                        if (career.type == CareerType.SCUOLA) it.coerceIn(1.0, 10.0) else it.coerceIn(18.0, 30.0)
                    } ?: career.targetAverage
                    vm.saveCareer(career.copy(name = name.trim(), academicYearLabel = year.trim(), targetAverage = parsedTarget))
                    showEditCareerDialog = false
                }) { Text("Salva") }
            },
            dismissButton = { TextButton(onClick = { showEditCareerDialog = false }) { Text("Annulla") } }
        )
    }

    if (showFormulasDialog) {
        FormulasConfigDialog(
            career = career,
            onDismiss = { showFormulasDialog = false },
            onSave = { plus, minus, half, passing, catMode, tier, lode, cfu, mult, off, thesis, bonus ->
                vm.updateCareerFormulas(career, plus, minus, half, passing, catMode, tier, lode, cfu, mult, off, thesis, bonus)
                showFormulasDialog = false
            }
        )
    }

    csvPreviewRows?.let { rows ->
        val validCount = rows.count { it.isValid }
        val errorCount = rows.count { !it.isValid }
        AlertDialog(
            onDismissRequest = { csvPreviewRows = null },
            title = { Text("Anteprima Import CSV") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Trovate ${rows.size} righe: $validCount valide, $errorCount con errori.", fontWeight = FontWeight.SemiBold)
                    rows.take(10).forEach { r ->
                        Text(
                            text = if (r.isValid) "✓ ${r.subjectName}: ${r.gradeRaw}" else "✕ Riga ${r.lineNumber}: ${r.error}",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (r.isValid) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.error
                        )
                    }
                }
            },
            confirmButton = {
                Button(enabled = validCount > 0, onClick = {
                    vm.importCsvRows(rows, career, uiState.periods.firstOrNull()?.id ?: "default")
                    csvPreviewRows = null
                }) { Text("Importa ($validCount)") }
            },
            dismissButton = { TextButton(onClick = { csvPreviewRows = null }) { Text("Annulla") } }
        )
    }
}

@Composable
private fun FormulasConfigDialog(
    career: CareerEntity,
    onDismiss: () -> Unit,
    onSave: (Double, Double, Double, Double, CategoryAverageMode, SchoolYearTier, Double, Int, Double, Double, Double, Double) -> Unit
) {
    var plus by remember { mutableStateOf(career.plusModifier.toString()) }
    var minus by remember { mutableStateOf(career.minusModifier.toString()) }
    var half by remember { mutableStateOf(career.halfModifier.toString()) }
    var passing by remember { mutableStateOf(career.passingGrade.toString()) }
    var catMode by remember { mutableStateOf(career.categoryAverageMode) }
    var tier by remember { mutableStateOf(career.schoolYearTier) }
    var lode by remember { mutableStateOf(career.lodeValue.toString()) }
    var cfu by remember { mutableStateOf(career.totalTargetCfu.toString()) }
    var mult by remember { mutableStateOf(String.format(Locale.US, "%.4f", career.degreeBaseMultiplier)) }
    var offset by remember { mutableStateOf(career.degreeBaseOffset.toString()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Formule Personalizzate") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (career.type == CareerType.SCUOLA) {
                    OutlinedTextField(value = plus, onValueChange = { plus = it }, label = { Text("Valore simbolo + (default 0.25)") }, singleLine = true)
                    OutlinedTextField(value = minus, onValueChange = { minus = it }, label = { Text("Valore simbolo - (default -0.25)") }, singleLine = true)
                    OutlinedTextField(value = half, onValueChange = { half = it }, label = { Text("Valore simbolo ½ (default 0.50)") }, singleLine = true)
                    OutlinedTextField(value = passing, onValueChange = { passing = it }, label = { Text("Soglia sufficienza") }, singleLine = true)
                    Text("Modalità media materia", style = MaterialTheme.typography.labelMedium)
                    CategoryAverageMode.entries.forEach { m ->
                        FilterChip(selected = catMode == m, onClick = { catMode = m }, label = { Text(m.labelIt) })
                    }
                    Text("Anno scolastico (Crediti MIM)", style = MaterialTheme.typography.labelMedium)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        SchoolYearTier.entries.forEach { t ->
                            FilterChip(selected = tier == t, onClick = { tier = t }, label = { Text(t.labelIt) })
                        }
                    }
                } else {
                    OutlinedTextField(value = lode, onValueChange = { lode = it }, label = { Text("Valore 30 e Lode (30–33)") }, singleLine = true)
                    OutlinedTextField(value = cfu, onValueChange = { cfu = it }, label = { Text("CFU totali laurea (es. 180 / 120)") }, singleLine = true)
                    OutlinedTextField(value = mult, onValueChange = { mult = it }, label = { Text("Moltiplicatore base (110/30 ≈ 3.6667)") }, singleLine = true)
                    OutlinedTextField(value = offset, onValueChange = { offset = it }, label = { Text("Offset base laurea") }, singleLine = true)
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                onSave(
                    plus.replace(",", ".").toDoubleOrNull() ?: career.plusModifier,
                    minus.replace(",", ".").toDoubleOrNull() ?: career.minusModifier,
                    half.replace(",", ".").toDoubleOrNull() ?: career.halfModifier,
                    passing.replace(",", ".").toDoubleOrNull() ?: career.passingGrade,
                    catMode,
                    tier,
                    lode.replace(",", ".").toDoubleOrNull()?.coerceIn(30.0, 33.0) ?: career.lodeValue,
                    cfu.toIntOrNull()?.coerceIn(30, 420) ?: career.totalTargetCfu,
                    mult.replace(",", ".").toDoubleOrNull() ?: career.degreeBaseMultiplier,
                    offset.replace(",", ".").toDoubleOrNull() ?: career.degreeBaseOffset,
                    career.estimatedThesisPoints,
                    career.estimatedBonusPoints
                )
            }) { Text("Salva") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annulla") } }
    )
}
