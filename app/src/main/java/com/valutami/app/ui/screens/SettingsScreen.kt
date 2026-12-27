package com.valutami.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.key
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.foundation.layout.heightIn
import com.valutami.app.data.local.AutoBackupState
import com.valutami.app.ui.components.momentLabel
import com.valutami.app.ui.components.formatMinutes
import android.Manifest
import android.content.Intent
import android.os.Build
import android.provider.OpenableColumns
import androidx.compose.material3.HorizontalDivider
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.valutami.app.BuildConfig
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
import com.valutami.app.data.local.entities.TimerRingtonePreset
import com.valutami.app.domain.calculator.parseFiniteDouble
import com.valutami.app.domain.geofence.DndFilterValues
import com.valutami.app.domain.geofence.SchoolGeofencePolicy
import com.valutami.app.system.BiometricLockManager
import com.valutami.app.system.ExactAlarmScheduler
import com.valutami.app.system.FileShareHelper
import com.valutami.app.system.HapticStyle
import com.valutami.app.system.LocalValutaMiHaptics
import com.valutami.app.system.RingtonePlayer
import com.valutami.app.system.SchoolGeofenceManager
import com.valutami.app.system.SchoolGeofenceScheduler
import com.valutami.app.system.SmartNotificationScheduler
import com.valutami.app.system.ValutaMiAlarmReceiver
import com.valutami.app.system.ValutaMiHapticsController
import com.valutami.app.ui.ValutaMiUiState
import com.valutami.app.ui.ValutaMiViewModel
import com.valutami.app.data.local.entities.ValutaMiBackupPayload
import com.valutami.app.ui.components.AutoBackupPanel
import com.valutami.app.ui.components.RestoreBackupDialog
import com.valutami.app.ui.components.rememberBackupPicker
import com.valutami.app.ui.components.pressScale
import com.valutami.app.ui.theme.LocalValutaMiVisuals
import com.valutami.app.ui.theme.gradientPreviewColors
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    activity: FragmentActivity?,
    uiState: ValutaMiUiState,
    vm: ValutaMiViewModel,
    onBack: () -> Unit
) {
    var section by rememberSaveable { mutableStateOf<SettingsSection?>(null) }
    // Declared here, so that it runs before the one that closes the settings.
    BackHandler(enabled = section != null) { section = null }
    val career = uiState.activeCareer
    val visuals = LocalValutaMiVisuals.current
    val haptics = LocalValutaMiHaptics.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val lastGeofenceStatus by vm.lastGeofenceStatus.collectAsStateWithLifecycle()
    val isCapturingLocation by vm.isCapturingLocation.collectAsStateWithLifecycle()
    val isRingtonePlaying by RingtonePlayer.isPlayingFlow.collectAsStateWithLifecycle()

    var showNewCareerDialog by remember { mutableStateOf(false) }
    var showEditCareerDialog by remember { mutableStateOf(false) }
    var showFormulasDialog by remember { mutableStateOf(false) }
    var showProUnlockDialog by remember { mutableStateOf(false) }
    var showHistorySheet by remember { mutableStateOf(false) }
    var showScreenLockDialog by remember { mutableStateOf(false) }
    var showDemoLoadConfirm by remember { mutableStateOf(false) }
    var showManualCoordsDialog by remember { mutableStateOf(false) }
    var showBackgroundLocationDisclosure by remember { mutableStateOf(false) }
    var schoolNameEdit by remember(uiState.preferences.schoolName) { mutableStateOf(uiState.preferences.schoolName) }
    var pendingSchoolNameForLocation by remember { mutableStateOf(uiState.preferences.schoolName) }
    var previewingPreset by remember { mutableStateOf<TimerRingtonePreset?>(null) }
    var notifPermissionGranted by remember { mutableStateOf(SmartNotificationScheduler.canPostNotifications(context)) }
    var bgLocationGranted by remember { mutableStateOf(SchoolGeofenceManager.hasBackgroundLocationPermission(context)) }
    var hasDndPermState by remember { mutableStateOf(SchoolGeofenceManager.hasDndPermission(context)) }
    var exactAllowedState by remember { mutableStateOf(ExactAlarmScheduler.canScheduleExact(context)) }
    var fullScreenAllowedState by remember { mutableStateOf(ExactAlarmScheduler.canUseFullScreenIntent(context)) }
    var deleteCareerStep by remember { mutableIntStateOf(0) }
    var resetAllStep by remember { mutableIntStateOf(0) }
    var pendingRestore by remember { mutableStateOf<ValutaMiBackupPayload?>(null) }
    var showDeleteCloud by remember { mutableStateOf(false) }
    var csvPreviewRows by remember { mutableStateOf<List<CsvImportRowPreview>?>(null) }

    val lifecycleOwner = LocalLifecycleOwner.current
    val latestPrefs by rememberUpdatedState(uiState.preferences)
    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                notifPermissionGranted = SmartNotificationScheduler.canPostNotifications(context)
                bgLocationGranted = SchoolGeofenceManager.hasBackgroundLocationPermission(context)
                hasDndPermState = SchoolGeofenceManager.hasDndPermission(context)
                exactAllowedState = ExactAlarmScheduler.canScheduleExact(context)
                fullScreenAllowedState = ExactAlarmScheduler.canUseFullScreenIntent(context)
                val p = latestPrefs
                runCatching {
                    SchoolGeofenceScheduler.sync(
                        context,
                        p.schoolGeofenceEnabled,
                        SchoolGeofencePolicy.isValidCoordinate(p.schoolLat, p.schoolLng)
                    )
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            RingtonePlayer.stop()
        }
    }

    val protectOwnerActions = uiState.preferences.protectSensitiveActions || uiState.preferences.biometricLockEnabled
    fun runProtectedAction(title: String, subtitle: String, action: () -> Unit) {
        if (protectOwnerActions) {
            if (activity == null) {
                vm.showMessage("Verifica del proprietario non disponibile in questa schermata.")
                return
            }
            BiometricLockManager.authenticateSensitiveAction(
                activity = activity,
                title = title,
                subtitle = subtitle,
                onSuccess = action,
                onError = { msg -> vm.showMessage("Operazione annullata: $msg") },
                onUnavailable = {
                    showScreenLockDialog = true
                }
            )
        } else {
            action()
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        notifPermissionGranted = SmartNotificationScheduler.canPostNotifications(context) ||
            (granted && androidx.core.app.NotificationManagerCompat.from(context).areNotificationsEnabled())
        if (notifPermissionGranted) {
            vm.showMessage("Permesso notifiche concesso!")
        } else {
            vm.showMessage("Permesso notifiche negato: abilitale dalle Impostazioni Android per ricevere promemoria e avvisi.")
        }
    }

    val customAudioPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val mimeType = runCatching { context.contentResolver.getType(uri) }.getOrNull()
            val displayName = runCatching {
                context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                    if (cursor.moveToFirst()) cursor.getString(0) else null
                }
            }.getOrNull().orEmpty().ifBlank { "Audio personalizzato" }

            if (!RingtonePlayer.isAllowedCustomAudio(mimeType, displayName)) {
                vm.showMessage("Seleziona un file audio valido (.mp3 o .m4a).")
                return@rememberLauncherForActivityResult
            }
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            vm.setCustomTimerRingtone(uri.toString(), displayName)
            vm.setTimerRingtonePreset(TimerRingtonePreset.FILE_PERSONALE_PRO)
            vm.showMessage("Suoneria personalizzata impostata: $displayName")
        }
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { perms ->
        val granted = perms[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            perms[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            bgLocationGranted = SchoolGeofenceManager.hasBackgroundLocationPermission(context)
            vm.captureAndSaveSchoolLocation(context, pendingSchoolNameForLocation)
        } else {
            vm.showMessage("Permesso posizione negato. Il rilevamento automatico non è stato attivato.")
        }
    }

    val backgroundLocationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        bgLocationGranted = granted || SchoolGeofenceManager.hasBackgroundLocationPermission(context)
        val prefs = uiState.preferences
        SchoolGeofenceScheduler.sync(
            context,
            prefs.schoolGeofenceEnabled,
            SchoolGeofencePolicy.isValidCoordinate(prefs.schoolLat, prefs.schoolLng)
        )
        if (bgLocationGranted) {
            vm.showMessage("Controllo in background attivato (~15 min).")
        } else {
            vm.showMessage("Puoi attivare 'Consenti sempre' nelle Impostazioni app → Posizione per il controllo in background.")
        }
    }

    val csvImportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null && career != null) {
            val raw = runCatching { context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } }.getOrNull()
            if (!raw.isNullOrBlank()) {
                csvPreviewRows = CsvImportExportManager.previewImport(raw, career)
            } else {
                vm.showMessage("Impossibile leggere il file CSV selezionato.")
            }
        }
    }

    val pickBackup = rememberBackupPicker(onPicked = { pendingRestore = it }, onError = { vm.showMessage(it) })
    val autoBackup by vm.autoBackup.collectAsStateWithLifecycle()
    val backupBusy by vm.backupBusy.collectAsStateWithLifecycle()

    Scaffold(
        containerColor = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onBackground
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(visuals.screenWashBrush)
                .padding(padding)
        ) {
            // Top bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                IconButton(onClick = {
                    haptics?.trigger(HapticStyle.CLICK)
                    if (section == null) onBack() else section = null
                }) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Indietro",
                        tint = MaterialTheme.colorScheme.onBackground
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = section?.title ?: "Impostazioni",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
            }

            // Each section starts from its top.
            val listState = key(section) { rememberLazyListState() }
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, top = 4.dp, end = 16.dp, bottom = 40.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                if (section == null) item(key = "menu") {
                    SettingsMenu(uiState, autoBackup) { chosen ->
                        haptics?.trigger(HapticStyle.CLICK)
                        section = chosen
                    }
                }
                // 1. Aspetto & Stile (Dark-mode aware!)
                if (section == SettingsSection.LOOK) item {
                    SettingsSectionCard(
                        icon = Icons.Default.Palette,
                        title = "Tema e colori"
                    ) {
                        Text("Chiaro o scuro", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            ThemeMode.entries.forEach { mode ->
                                FilterChip(
                                    selected = uiState.preferences.themeMode == mode,
                                    onClick = {
                                        haptics?.trigger(HapticStyle.TICK)
                                        vm.setThemeMode(mode)
                                    },
                                    label = { Text(mode.labelIt) }
                                )
                            }
                        }

                        Text("Stile", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            DesignStyle.entries.forEach { style ->
                                val selected = uiState.preferences.designStyle == style
                                val isB = style == DesignStyle.ELLIE_EDITORIAL
                                val cardBg = when {
                                    isB && visuals.isDark -> Color(0xFF1A1D26)
                                    isB && !visuals.isDark -> Color(0xFFF8F6F1)
                                    !isB && visuals.isDark -> Color(0xFF14213D)
                                    else -> Color(0xFFEFF6FF)
                                }
                                val accentColor = when {
                                    isB && visuals.isDark -> Color(0xFFFDE68A)
                                    isB && !visuals.isDark -> Color(0xFF111111)
                                    else -> Color(0xFF2563EB)
                                }
                                val badgeBg = when {
                                    isB && visuals.isDark -> Color(0xFF5C4514)
                                    isB && !visuals.isDark -> Color(0xFFFDE68A)
                                    else -> Color(0xFF2563EB)
                                }
                                val titleFg = if (visuals.isDark) Color(0xFFF8FAFC) else Color(0xFF141414)
                                val subFg = if (visuals.isDark) Color(0xFFA8B3C7) else Color(0xFF525866)
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = cardBg,
                                    modifier = Modifier
                                        .weight(1f)
                                        .border(
                                            width = if (selected) 2.dp else 1.dp,
                                            color = if (selected) accentColor else visuals.cardBorderColor,
                                            shape = RoundedCornerShape(16.dp)
                                        )
                                        .clip(RoundedCornerShape(16.dp))
                                        .pressScale(0.97f)
                                        .clickable {
                                            haptics?.trigger(HapticStyle.CLICK)
                                            vm.setDesignStyle(style)
                                        }
                                ) {
                                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            // A small sample of the style, instead of its code name.
                                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                                Box(Modifier.size(width = 26.dp, height = 14.dp).clip(RoundedCornerShape(7.dp)).background(accentColor))
                                                Box(Modifier.size(width = 14.dp, height = 14.dp).clip(RoundedCornerShape(7.dp)).background(badgeBg))
                                            }
                                            if (selected) {
                                                Icon(Icons.Default.Check, contentDescription = null, tint = accentColor, modifier = Modifier.size(16.dp))
                                            }
                                        }
                                        Text(style.labelIt, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = titleFg, maxLines = 1)
                                        Text(style.subtitleIt, style = MaterialTheme.typography.labelSmall, color = subFg)
                                    }
                                }
                            }
                        }

                        Text("Colori", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
                                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (selected) 0.72f else 0.35f),
                                            modifier = Modifier
                                                .weight(1f)
                                                .border(if (selected) 2.dp else 1.dp, borderCol, RoundedCornerShape(14.dp))
                                                .clip(RoundedCornerShape(14.dp))
                                                .pressScale(0.97f)
                                                .clickable {
                                                    haptics?.trigger(HapticStyle.CLICK)
                                                    vm.setGradientPreset(preset)
                                                }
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
                                                Text(preset.labelIt, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        Text("Carattere", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            FontPreset.entries.forEach { fp ->
                                val selected = uiState.preferences.fontPreset == fp
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable {
                                            haptics?.trigger(HapticStyle.TICK)
                                            vm.setFontPreset(fp)
                                        }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(fp.labelIt, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface)
                                            Text(fp.subtitleIt, style = MaterialTheme.typography.labelSmall, color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f) else MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        if (selected) Icon(Icons.Default.Check, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
                                    }
                                }
                            }
                        }

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Festeggia i bei voti con un'animazione", color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
                            Switch(checked = uiState.preferences.celebrationsEnabled, onCheckedChange = {
                                haptics?.trigger(HapticStyle.CLICK)
                                vm.setCelebrationsEnabled(it)
                            })
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Usa i colori dello sfondo del telefono", color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
                            Switch(checked = uiState.preferences.dynamicColorEnabled, onCheckedChange = {
                                haptics?.trigger(HapticStyle.CLICK)
                                vm.setDynamicColor(it)
                            })
                        }
                    }
                }

                // 2. Icona App (ValutaMi Pro)
                if (section == SettingsSection.LOOK) item {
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
                                    Text("Icona dell'app", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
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
                            Text("Scegli l'icona sul launcher Android. I tuoi dati non vengono mai modificati.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
                                                    haptics?.trigger(HapticStyle.CLICK)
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
                                                    Image(painterResource(iconBgRes), null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                                                    Image(painterResource(iconFgRes), variant.labelIt, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                                                }
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                                        Text(variant.labelIt.substringBefore(" "), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface, maxLines = 1)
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

                // 3. Vibrazioni & Haptic Feedback (NEW)
                if (section == SettingsSection.LOOK) item {
                    SettingsSectionCard(
                        icon = Icons.Default.Vibration,
                        title = "Vibrazioni",
                        subtitle = "Quando tocchi, salvi un voto o finisce il timer"
                    ) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Vibra quando tocco", color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
                            Switch(
                                checked = uiState.preferences.hapticsEnabled,
                                onCheckedChange = { enabled ->
                                    vm.setHapticsEnabled(enabled)
                                    if (enabled) ValutaMiHapticsController.performVibration(context, HapticStyle.CLICK, uiState.preferences.hapticIntensity)
                                }
                            )
                        }
                        Text("Intensità vibrazione", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(0 to "Leggera", 1 to "Normale", 2 to "Decisa").forEach { (lvl, label) ->
                                FilterChip(
                                    selected = uiState.preferences.hapticIntensity == lvl,
                                    enabled = uiState.preferences.hapticsEnabled,
                                    onClick = {
                                        vm.setHapticIntensity(lvl)
                                        if (uiState.preferences.hapticsEnabled) {
                                            ValutaMiHapticsController.performVibration(context, HapticStyle.CLICK, lvl)
                                        }
                                    },
                                    label = { Text(label) }
                                )
                            }
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Vibra quando finisce il timer", color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
                            Switch(
                                checked = uiState.preferences.timerVibrationEnabled,
                                enabled = uiState.preferences.hapticsEnabled,
                                onCheckedChange = {
                                    haptics?.trigger(HapticStyle.TICK)
                                    vm.setTimerVibrationEnabled(it)
                                }
                            )
                        }
                        OutlinedButton(
                            enabled = uiState.preferences.hapticsEnabled,
                            onClick = {
                                ValutaMiHapticsController.performVibration(context, HapticStyle.SUCCESS, uiState.preferences.hapticIntensity)
                                vm.showMessage("Ecco come vibra.")
                            }
                        ) {
                            Icon(Icons.Default.Vibration, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Prova vibrazione")
                        }
                    }
                }

                // 4. Durate Timer Focus Predefinite
                if (section == SettingsSection.STUDY) item {
                    SettingsSectionCard(
                        icon = Icons.Default.Timer,
                        title = "Durata",
                        subtitle = "Quanto dura una sessione di studio e quanto la pausa"
                    ) {
                        Text("Studio: ${uiState.preferences.pomodoroFocusMinutes} min", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(15, 25, 45, 50, 60).forEach { mins ->
                                FilterChip(
                                    selected = uiState.preferences.pomodoroFocusMinutes == mins,
                                    onClick = {
                                        haptics?.trigger(HapticStyle.TICK)
                                        vm.setPomodoroDurations(mins, uiState.preferences.pomodoroBreakMinutes)
                                    },
                                    label = { Text("$mins min") }
                                )
                            }
                        }
                        Text("Pausa: ${uiState.preferences.pomodoroBreakMinutes} min", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(5, 10, 15).forEach { mins ->
                                FilterChip(
                                    selected = uiState.preferences.pomodoroBreakMinutes == mins,
                                    onClick = {
                                        haptics?.trigger(HapticStyle.TICK)
                                        vm.setPomodoroDurations(uiState.preferences.pomodoroFocusMinutes, mins)
                                    },
                                    label = { Text("$mins min") }
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Suono a fine timer e pausa", color = MaterialTheme.colorScheme.onSurface)
                                Text(
                                    "Facoltativo: disattivalo se studi in biblioteca o in classe.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = uiState.preferences.timerSoundEnabled,
                                onCheckedChange = { enabled ->
                                    haptics?.trigger(HapticStyle.CLICK)
                                    vm.setTimerSoundEnabled(enabled)
                                    if (!enabled) {
                                        RingtonePlayer.stop()
                                        previewingPreset = null
                                    }
                                }
                            )
                        }

                        Text(
                            "Suoneria",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        val isPro = uiState.preferences.isPremiumUnlocked
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            TimerRingtonePreset.entries.forEach { preset ->
                                val selected = uiState.preferences.timerRingtonePreset == preset
                                val locked = preset.isPro && !isPro
                                val isPreviewing = previewingPreset == preset && isRingtonePlaying
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.38f)
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .border(
                                            width = if (selected) 1.5.dp else 0.5.dp,
                                            color = if (selected) MaterialTheme.colorScheme.primary else visuals.cardBorderColor,
                                            shape = RoundedCornerShape(12.dp)
                                        )
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable {
                                            haptics?.trigger(HapticStyle.TICK)
                                            if (locked) {
                                                showProUnlockDialog = true
                                            } else if (preset == TimerRingtonePreset.FILE_PERSONALE_PRO &&
                                                uiState.preferences.customTimerRingtoneUri.isNullOrBlank()
                                            ) {
                                                customAudioPickerLauncher.launch(
                                                    arrayOf("audio/mpeg", "audio/mp4", "audio/x-m4a", "audio/m4a")
                                                )
                                            } else {
                                                vm.setTimerRingtonePreset(preset)
                                            }
                                        }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                                            ) {
                                                Text(
                                                    text = preset.labelIt,
                                                    style = MaterialTheme.typography.labelLarge,
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                                                )
                                                if (locked) {
                                                    Icon(Icons.Default.Lock, contentDescription = "Pro", modifier = Modifier.size(13.dp), tint = Color(0xFFD97706))
                                                }
                                            }
                                            Text(
                                                text = if (preset == TimerRingtonePreset.FILE_PERSONALE_PRO &&
                                                    uiState.preferences.customTimerRingtoneName.isNotBlank()
                                                ) {
                                                    "File: ${uiState.preferences.customTimerRingtoneName}"
                                                } else {
                                                    preset.subtitleIt
                                                },
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f) else MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        if (!locked && (preset != TimerRingtonePreset.FILE_PERSONALE_PRO || !uiState.preferences.customTimerRingtoneUri.isNullOrBlank())) {
                                            IconButton(
                                                onClick = {
                                                    if (isPreviewing) {
                                                        RingtonePlayer.stop()
                                                        previewingPreset = null
                                                    } else {
                                                        previewingPreset = preset
                                                        RingtonePlayer.play(
                                                            context = context,
                                                            preset = preset,
                                                            customUriString = uiState.preferences.customTimerRingtoneUri,
                                                            isPremiumUnlocked = isPro,
                                                            loop = false,
                                                            usageAlarm = true,
                                                            maxDurationMs = 8_000L,
                                                            onFallback = { msg -> vm.showMessage(msg) }
                                                        )
                                                    }
                                                },
                                                modifier = Modifier.size(34.dp)
                                            ) {
                                                Icon(
                                                    imageVector = if (isPreviewing) Icons.Default.Stop else Icons.Default.PlayArrow,
                                                    contentDescription = if (isPreviewing) "Ferma anteprima" else "Anteprima suoneria",
                                                    tint = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.primary
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedButton(onClick = {
                                if (!isPro) {
                                    showProUnlockDialog = true
                                } else {
                                    customAudioPickerLauncher.launch(
                                        arrayOf("audio/mpeg", "audio/mp4", "audio/x-m4a", "audio/m4a")
                                    )
                                }
                            }) {
                                Icon(Icons.Default.AudioFile, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(if (isPro) "Scegli MP3 / M4A" else "MP3 / M4A (PRO)")
                            }
                            if (!uiState.preferences.customTimerRingtoneUri.isNullOrBlank()) {
                                TextButton(onClick = {
                                    RingtonePlayer.stop()
                                    previewingPreset = null
                                    vm.setCustomTimerRingtone(null, "")
                                    if (uiState.preferences.timerRingtonePreset == TimerRingtonePreset.FILE_PERSONALE_PRO) {
                                        vm.setTimerRingtonePreset(TimerRingtonePreset.CAMPANA_ZEN)
                                    }
                                    vm.showMessage("File audio rimosso: ripristinata Campana Zen.")
                                }) {
                                    Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(15.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Rimuovi file")
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Blocca le altre app", color = MaterialTheme.colorScheme.onSurface)
                                Text(
                                    "Durante il timer a schermo intero blocca il telefono su ValutaMi: le altre app non si aprono finché non finisci o non scegli di uscire. Android ti chiederà conferma.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = uiState.preferences.focusAppLockEnabled,
                                onCheckedChange = {
                                    haptics?.trigger(HapticStyle.CLICK)
                                    vm.setFocusAppLockEnabled(it)
                                }
                            )
                        }
                    }
                }

                // 5. Geofence: Arrivi a scuola?
                if (section == SettingsSection.SCHOOL) item {
                    val prefs = uiState.preferences
                    var radiusSlider by remember(prefs.schoolRadiusMeters) {
                        mutableFloatStateOf(
                            prefs.schoolRadiusMeters.toFloat().coerceIn(
                                SchoolGeofencePolicy.MIN_RADIUS_METERS.toFloat(),
                                SchoolGeofencePolicy.MAX_RADIUS_METERS.toFloat()
                            )
                        )
                    }
                    val hasUnsavedSchoolName = schoolNameEdit.trim() != prefs.schoolName.trim()
                    val hasLocationPerm = SchoolGeofenceManager.hasLocationPermission(context)
                    val hasValidCoords = SchoolGeofencePolicy.isValidCoordinate(prefs.schoolLat, prefs.schoolLng)
                    val hasDndPerm = hasDndPermState
                    val currentBgGranted = bgLocationGranted

                    SettingsSectionCard(
                        icon = Icons.Default.LocationOn,
                        title = "Silenzioso a scuola",
                        subtitle = "Quando arrivi a scuola il telefono va in Non disturbare. Finite le lezioni, o quando esci, torna com'era."
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "Riconosci quando sono a scuola",
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                            Switch(
                                checked = prefs.schoolGeofenceEnabled,
                                onCheckedChange = { enabled ->
                                    haptics?.trigger(HapticStyle.CLICK)
                                    vm.updateSchoolGeofence(
                                        context = context,
                                        enabled = enabled,
                                        schoolName = schoolNameEdit.trim(),
                                        lat = prefs.schoolLat,
                                        lng = prefs.schoolLng,
                                        radiusMeters = radiusSlider.roundToInt(),
                                        autoSilent = prefs.autoSilentAtSchool
                                    )
                                }
                            )
                        }

                        // Status badge
                        val (badgeBg, badgeFg, badgeText) = when {
                            !hasLocationPerm -> Triple(
                                MaterialTheme.colorScheme.errorContainer,
                                MaterialTheme.colorScheme.onErrorContainer,
                                "Permesso necessario"
                            )
                            !hasValidCoords -> Triple(
                                MaterialTheme.colorScheme.surfaceVariant,
                                MaterialTheme.colorScheme.onSurfaceVariant,
                                "Posizione non impostata"
                            )
                            prefs.isAtSchoolActive -> {
                                val distPart = lastGeofenceStatus?.distanceMeters?.let { " • ${it.toInt()}m" }.orEmpty()
                                Triple(
                                    visuals.successContainer,
                                    visuals.successColor,
                                    "Dentro la scuola$distPart"
                                )
                            }
                            else -> {
                                val distPart = lastGeofenceStatus?.distanceMeters?.let { " • ${it.toInt()}m" }.orEmpty()
                                Triple(
                                    MaterialTheme.colorScheme.secondaryContainer,
                                    MaterialTheme.colorScheme.onSecondaryContainer,
                                    "Fuori dalla scuola$distPart"
                                )
                            }
                        }
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Surface(shape = RoundedCornerShape(999.dp), color = badgeBg) {
                                Text(
                                    text = badgeText,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = badgeFg,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                            if (prefs.schoolPreviousDndFilter in DndFilterValues.VALID_FILTERS) {
                                Surface(shape = RoundedCornerShape(999.dp), color = MaterialTheme.colorScheme.primaryContainer) {
                                    Text(
                                        text = "Non Disturbare attivo",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }

                        OutlinedTextField(
                            value = schoolNameEdit,
                            onValueChange = { schoolNameEdit = it },
                            label = { Text("Nome della scuola") },
                            singleLine = true,
                            trailingIcon = {
                                if (hasUnsavedSchoolName && schoolNameEdit.isNotBlank()) {
                                    IconButton(onClick = {
                                        haptics?.trigger(HapticStyle.SUCCESS)
                                        vm.updateSchoolGeofence(
                                            context = context,
                                            enabled = prefs.schoolGeofenceEnabled,
                                            schoolName = schoolNameEdit.trim(),
                                            lat = prefs.schoolLat,
                                            lng = prefs.schoolLng,
                                            radiusMeters = radiusSlider.roundToInt(),
                                            autoSilent = prefs.autoSilentAtSchool
                                        )
                                    }) {
                                        Icon(Icons.Default.Check, contentDescription = "Salva nome scuola", tint = MaterialTheme.colorScheme.primary)
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Metti in Non disturbare", color = MaterialTheme.colorScheme.onSurface)
                                Text(
                                    if (hasDndPerm) "Non Disturbare: autorizzato" else "Non Disturbare: permesso necessario",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (hasDndPerm) visuals.successColor else MaterialTheme.colorScheme.error
                                )
                            }
                            Switch(
                                checked = prefs.autoSilentAtSchool,
                                onCheckedChange = { enabled ->
                                    haptics?.trigger(HapticStyle.CLICK)
                                    vm.updateSchoolGeofence(
                                        context = context,
                                        enabled = prefs.schoolGeofenceEnabled,
                                        schoolName = schoolNameEdit.trim(),
                                        lat = prefs.schoolLat,
                                        lng = prefs.schoolLng,
                                        radiusMeters = radiusSlider.roundToInt(),
                                        autoSilent = enabled
                                    )
                                }
                            )
                        }

                        if (!hasDndPerm) {
                            OutlinedButton(onClick = { SchoolGeofenceManager.openDndPermissionSettings(context) }) {
                                Text("Dai il permesso", maxLines = 1)
                            }
                        }

                        if (prefs.schoolPreviousDndFilter in DndFilterValues.VALID_FILTERS) {
                            Text(
                                "Ripristino automatico a: ${SchoolGeofencePolicy.filterLabelIt(prefs.schoolPreviousDndFilter)}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }

                        val currentRadius = radiusSlider.roundToInt().coerceIn(
                            SchoolGeofencePolicy.MIN_RADIUS_METERS,
                            SchoolGeofencePolicy.MAX_RADIUS_METERS
                        )
                        val exitThreshold = currentRadius + SchoolGeofencePolicy.computeExitHysteresisMeters(currentRadius).toInt()
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                "Sei a scuola entro ${currentRadius} metri",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Slider(
                                value = radiusSlider,
                                onValueChange = { radiusSlider = it },
                                onValueChangeFinished = {
                                    val snapped = ((radiusSlider.roundToInt() / 50) * 50).coerceIn(
                                        SchoolGeofencePolicy.MIN_RADIUS_METERS,
                                        SchoolGeofencePolicy.MAX_RADIUS_METERS
                                    )
                                    radiusSlider = snapped.toFloat()
                                    vm.updateSchoolGeofence(
                                        context = context,
                                        enabled = prefs.schoolGeofenceEnabled,
                                        schoolName = schoolNameEdit.trim(),
                                        lat = prefs.schoolLat,
                                        lng = prefs.schoolLng,
                                        radiusMeters = snapped,
                                        autoSilent = prefs.autoSilentAtSchool
                                    )
                                },
                                valueRange = SchoolGeofencePolicy.MIN_RADIUS_METERS.toFloat()..SchoolGeofencePolicy.MAX_RADIUS_METERS.toFloat(),
                                steps = 8
                            )
                            Text(
                                "Il silenzioso si spegne quando sei a più di ${exitThreshold} metri.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                enabled = !isCapturingLocation,
                                onClick = {
                                    haptics?.trigger(HapticStyle.CLICK)
                                    pendingSchoolNameForLocation = schoolNameEdit.trim()
                                    if (SchoolGeofenceManager.hasLocationPermission(context)) {
                                        vm.captureAndSaveSchoolLocation(context, pendingSchoolNameForLocation)
                                    } else {
                                        locationPermissionLauncher.launch(
                                            arrayOf(
                                                Manifest.permission.ACCESS_FINE_LOCATION,
                                                Manifest.permission.ACCESS_COARSE_LOCATION
                                            )
                                        )
                                    }
                                }
                            ) {
                                if (isCapturingLocation) {
                                    CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                                    Spacer(Modifier.width(6.dp))
                                    Text("Cerco la posizione…", maxLines = 1)
                                } else {
                                    Text("Usa posizione attuale", maxLines = 1)
                                }
                            }
                            OutlinedButton(onClick = {
                                haptics?.trigger(HapticStyle.CLICK)
                                showManualCoordsDialog = true
                            }) {
                                Text("Scrivi le coordinate", maxLines = 1)
                            }
                            if (hasValidCoords) {
                                OutlinedButton(onClick = {
                                    haptics?.trigger(HapticStyle.CLICK)
                                    vm.evaluateOrSimulateSchoolArrival(context, simulateArrival = false)
                                }) {
                                    Text("Controlla adesso", maxLines = 1)
                                }
                            }
                            Button(onClick = {
                                haptics?.trigger(HapticStyle.CLICK)
                                if (prefs.isAtSchoolActive) vm.leaveSchoolMode(context)
                                else vm.evaluateOrSimulateSchoolArrival(context, simulateArrival = true)
                            }) {
                                Text(if (prefs.isAtSchoolActive) "Esci da scuola" else "Simula arrivo", maxLines = 1)
                            }
                        }

                        if (hasValidCoords) {
                            Text(
                                "Coordinate salvate: ${String.format(Locale.ITALY, "%.4f, %.4f", prefs.schoolLat, prefs.schoolLng)} • Raggio ${prefs.schoolRadiusMeters}m",
                                style = MaterialTheme.typography.labelSmall,
                                color = visuals.successColor
                            )
                        }

                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    if (currentBgGranted) "Controllo automatico attivo"
                                    else "Controllo solo quando apri l'app",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (currentBgGranted) visuals.successColor else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.weight(1f)
                                )
                                if (!currentBgGranted) {
                                    TextButton(onClick = {
                                        if (!SchoolGeofenceManager.hasLocationPermission(context)) {
                                            pendingSchoolNameForLocation = schoolNameEdit.trim()
                                            locationPermissionLauncher.launch(
                                                arrayOf(
                                                    Manifest.permission.ACCESS_FINE_LOCATION,
                                                    Manifest.permission.ACCESS_COARSE_LOCATION
                                                )
                                            )
                                        } else {
                                            showBackgroundLocationDisclosure = true
                                        }
                                    }) {
                                        Text("Controlla sempre")
                                    }
                                }
                            }
                        }

                        Text(
                            "Il nome e la posizione della scuola restano solo su questo telefono: non finiscono in nessun backup.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            "Il controllo avviene circa ogni 15 minuti e richiede il permesso di posizione “Consenti sempre”. Al chiuso il GPS può metterci un po' di più.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // 6. Carriere & Formule
                if (career != null) {
                    if (section == SettingsSection.CAREER) item {
                        SettingsSectionCard(
                            icon = Icons.Default.School,
                            title = "Il tuo percorso",
                            subtitle = "Attiva: ${career.name} (${career.type.labelIt}) • Obiettivo media ${String.format(Locale.ITALY, "%.1f", career.targetAverage)}"
                        ) {
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = {
                                    haptics?.trigger(HapticStyle.CLICK)
                                    showNewCareerDialog = true
                                }) { Text("+ Nuova carriera") }
                                OutlinedButton(onClick = {
                                    haptics?.trigger(HapticStyle.CLICK)
                                    showEditCareerDialog = true
                                }) {
                                    Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Modifica")
                                }
                                OutlinedButton(onClick = {
                                    haptics?.trigger(HapticStyle.CLICK)
                                    showFormulasDialog = true
                                }) { Text("Formule") }
                                if (uiState.careers.size > 1) {
                                    OutlinedButton(
                                        onClick = {
                                            haptics?.trigger(HapticStyle.WARNING)
                                            deleteCareerStep = 1
                                        },
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)
                                    ) {
                                        Icon(Icons.Default.DeleteForever, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Elimina")
                                    }
                                }
                            }
                        }
                    }

                    // 7. Backup
                    if (section == SettingsSection.DATA) item {
                        SettingsSectionCard(icon = Icons.Default.Save, title = "Backup", subtitle = null) {
                            AutoBackupPanel(
                                state = autoBackup,
                                busy = backupBusy,
                                onChoose = { vm.enableAutoBackup(context, it) },
                                onRunNow = { vm.runAutoBackupNow(context) },
                                onDisable = { vm.disableAutoBackup(context) },
                                onError = { vm.showMessage(it) }
                            )
                            HorizontalDivider(color = visuals.cardBorderColor)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(onClick = pickBackup) { Text("Ripristina una copia") }
                                TextButton(onClick = {
                                    scope.launch {
                                        val json = vm.buildBackupJson()
                                        val file = FileShareHelper.writeExportFile(context, "ValutaMi backup ${LocalDate.now()}.json", json)
                                        FileShareHelper.shareFile(context, file, "application/json", "Condividi una copia")
                                    }
                                }) { Text("Condividi una copia") }
                            }
                            Text(
                                "La copia contiene voti, assenze e impegni in chiaro: tienila in un posto solo tuo. " +
                                    "Se nel telefono è attivo il backup di Google, ValutaMi è già compreso.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    // 7b. Esporta e importa
                    if (section == SettingsSection.DATA) item {
                        SettingsSectionCard(
                            icon = Icons.Default.Download,
                            title = "Esporta e importa",
                            subtitle = "La tua pagella in PDF, i voti per Excel"
                        ) {
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = {
                                    haptics?.trigger(HapticStyle.SUCCESS)
                                    val file = PdfReportGenerator.generateCareerReportPdf(
                                        context, career, uiState.periods, uiState.subjects,
                                        uiState.schoolGrades, uiState.universityExams, uiState.attendanceRecords
                                    )
                                    FileShareHelper.shareFile(context, file, "application/pdf", "Esporta report PDF ValutaMi")
                                }) {
                                    Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Report PDF")
                                }
                                OutlinedButton(onClick = {
                                    haptics?.trigger(HapticStyle.CLICK)
                                    val csv = if (career.type.isSchool1To10) {
                                        CsvImportExportManager.exportSchoolGradesToCsv(uiState.subjects, uiState.periods, uiState.schoolGrades)
                                    } else {
                                        CsvImportExportManager.exportUniversityExamsToCsv(uiState.subjects, uiState.universityExams)
                                    }
                                    val file = FileShareHelper.writeExportFile(context, "ValutaMi_${career.type.name.lowercase()}.csv", csv)
                                    FileShareHelper.shareFile(context, file, "text/csv", "Esporta CSV")
                                }) { Text("Voti per Excel") }
                                OutlinedButton(onClick = { csvImportLauncher.launch("*/*") }) {
                                    Icon(Icons.Default.Upload, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Importa voti")
                                }
                            }
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                TextButton(onClick = { showDemoLoadConfirm = true }) { Text("Carica un esempio") }
                            }
                        }
                    }
                }

                // 8. Cloud Sync
                if (section == SettingsSection.DATA) item {
                    SettingsSectionCard(
                        icon = Icons.Default.Cloud,
                        title = "Più telefoni insieme",
                        subtitle = uiState.syncState.statusMessage
                    ) {
                        if (uiState.syncState.isFirebaseConfigured && activity != null) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (!uiState.syncState.isSignedIn) {
                                    Button(onClick = { vm.signInGoogle(activity) }) { Text("Accedi con Google") }
                                } else {
                                    Button(onClick = { vm.triggerSyncNow() }, enabled = !uiState.syncState.isSyncing) {
                                        Text(if (uiState.syncState.isSyncing) "Sincronizzo…" else "Sincronizza ora")
                                    }
                                    OutlinedButton(onClick = { vm.signOutGoogle() }) { Text("Scollega") }
                                    TextButton(onClick = { showDeleteCloud = true }) { Text("Elimina la copia") }
                                }
                            }
                        }
                    }
                }

                // 9. Notifiche & Promemoria (Locali / Offline)
                if (section == SettingsSection.NOTIFICATIONS) item {
                    val prefs = uiState.preferences
                    val currentNotifGranted = notifPermissionGranted
                    val exactAllowed = exactAllowedState
                    val fullScreenAllowed = fullScreenAllowedState
                    val selectedDefaultOffsets = remember(prefs.defaultEventRemindersCsv) {
                        ExactAlarmScheduler.parseReminderOffsetsMinutes(prefs.defaultEventRemindersCsv).toSet()
                    }
                    SettingsSectionCard(
                        icon = Icons.Default.NotificationsActive,
                        title = "Notifiche",
                        subtitle = "Funzionano anche senza internet"
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Notifiche e riepilogo della sera", color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
                            Switch(
                                checked = prefs.notificationsEnabled,
                                onCheckedChange = { enabled ->
                                    haptics?.trigger(HapticStyle.CLICK)
                                    vm.updateNotificationSettings(
                                        enabled = enabled,
                                        daysCsv = prefs.advanceWarningDaysCsv,
                                        eveningMin = prefs.eveningDigestMinutes,
                                        postPrompt = prefs.postEventPromptEnabled,
                                        context = context
                                    )
                                    if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !currentNotifGranted) {
                                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    }
                                }
                            )
                        }

                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !currentNotifGranted) {
                            OutlinedButton(onClick = {
                                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }) {
                                Icon(Icons.Default.Notifications, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Consenti notifiche Android")
                            }
                        }

                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                OutlinedButton(onClick = { ExactAlarmScheduler.openExactAlarmSettings(context) }) {
                                    Text(if (exactAllowed) "Orari precisi: attivi" else "Attiva orari precisi", maxLines = 1)
                                }
                            }
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                                OutlinedButton(onClick = { ExactAlarmScheduler.openFullScreenIntentSettings(context) }) {
                                    Text(if (fullScreenAllowed) "Chiamate: attive" else "Attiva le chiamate", maxLines = 1)
                                }
                            }
                        }

                        Text(
                            "Quando ricordarti i nuovi impegni",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            ExactAlarmScheduler.EVENT_OFFSET_PRESETS.forEach { offset ->
                                val isSelected = offset in selectedDefaultOffsets
                                FilterChip(
                                    selected = isSelected,
                                    onClick = {
                                        haptics?.trigger(HapticStyle.TICK)
                                        val next = if (isSelected) {
                                            selectedDefaultOffsets - offset
                                        } else if (selectedDefaultOffsets.size < ExactAlarmScheduler.MAX_OFFSETS_PER_EVENT) {
                                            selectedDefaultOffsets + offset
                                        } else {
                                            selectedDefaultOffsets
                                        }
                                        vm.setDefaultEventRemindersCsv(context, ExactAlarmScheduler.formatReminderOffsetsCsv(next))
                                    },
                                    label = { Text(ExactAlarmScheduler.formatOffsetLabelIt(offset)) }
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Chiamami prima delle prove importanti", color = MaterialTheme.colorScheme.onSurface)
                                Text(
                                    "Ti chiama a schermo intero prima delle prove che scegli tu.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = prefs.urgentCallAlertsEnabled,
                                onCheckedChange = {
                                    haptics?.trigger(HapticStyle.CLICK)
                                    vm.setUrgentCallAlertsEnabled(context, it)
                                }
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Chiedimi com'è andata dopo le prove", color = MaterialTheme.colorScheme.onSurface)
                                Text(
                                    "Puoi rispondere e segnare il voto dalla notifica.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = prefs.postEventPromptEnabled,
                                onCheckedChange = { enabled ->
                                    haptics?.trigger(HapticStyle.CLICK)
                                    vm.updateNotificationSettings(
                                        enabled = prefs.notificationsEnabled,
                                        daysCsv = prefs.advanceWarningDaysCsv,
                                        eveningMin = prefs.eveningDigestMinutes,
                                        postPrompt = enabled,
                                        context = context
                                    )
                                }
                            )
                        }

                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = {
                                if (!SmartNotificationScheduler.hasNotificationPermission(context) &&
                                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                                ) {
                                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else if (!SmartNotificationScheduler.canPostNotifications(context)) {
                                    vm.showMessage("Notifiche disabilitate nelle Impostazioni Android.")
                                } else {
                                    val candidate = uiState.agendaEvents.firstOrNull {
                                        it.type.isGradable && it.convertedGradeOrExamId == null
                                    }
                                    val subName = candidate?.subjectId?.let { sid ->
                                        uiState.subjects.firstOrNull { it.id == sid }?.name
                                    } ?: "Matematica"
                                    ValutaMiAlarmReceiver.showSamplePostEventNotification(
                                        context = context,
                                        sampleTitle = candidate?.title ?: "Verifica Matematica",
                                        careerType = career?.type ?: CareerType.SCUOLA,
                                        subjectName = subName,
                                        eventId = candidate?.id
                                    )
                                    vm.showMessage("Notifica 'Com'è andata?' di prova inviata!")
                                }
                            }) {
                                Text("Prova com'è andata", maxLines = 1)
                            }
                            OutlinedButton(onClick = {
                                if (!SmartNotificationScheduler.hasNotificationPermission(context) &&
                                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                                ) {
                                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else if (!SmartNotificationScheduler.canPostNotifications(context)) {
                                    vm.showMessage("Notifiche disabilitate nelle Impostazioni Android.")
                                } else {
                                    ValutaMiAlarmReceiver.showSampleUrgentNotification(
                                        context = context,
                                        sampleTitle = "Verifica di Matematica",
                                        subjectName = "Matematica",
                                        playSound = true,
                                        ringtonePreset = prefs.timerRingtonePreset,
                                        customUriString = prefs.customTimerRingtoneUri,
                                        isPremiumUnlocked = prefs.isPremiumUnlocked
                                    )
                                    vm.showMessage("Avviso urgente di prova inviato! Tocca Silenzia per fermare l'audio.")
                                }
                            }) {
                                Text("Prova la chiamata", maxLines = 1)
                            }
                        }
                    }
                }

                // 10. Privacy, Cronologia & Sicurezza
                if (section == SettingsSection.PRIVACY) item {
                    SettingsSectionCard(
                        icon = Icons.Default.Security,
                        title = "Privacy e sicurezza",
                        subtitle = "I tuoi dati sono salvati su questo telefono"
                    ) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Apri l'app solo con impronta, volto o PIN", color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
                            Switch(
                                checked = uiState.preferences.biometricLockEnabled,
                                onCheckedChange = { enabled ->
                                    haptics?.trigger(HapticStyle.CLICK)
                                    if (!enabled && protectOwnerActions) {
                                        runProtectedAction(
                                            title = "Disattiva blocco biometrico",
                                            subtitle = "Verifica di essere il proprietario del dispositivo"
                                        ) {
                                            vm.setBiometricLock(false)
                                        }
                                    } else {
                                        vm.setBiometricLock(enabled)
                                        if (enabled && !BiometricLockManager.canAuthenticate(context)) {
                                            vm.showMessage("Blocco attivo, ma nessun PIN, password o impronta è configurato su Android: impostalo nelle Impostazioni di sicurezza per renderlo effettivo.")
                                        }
                                    }
                                }
                            )
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Proteggi le azioni importanti", color = MaterialTheme.colorScheme.onSurface)
                                Text(
                                    "Richiede impronta, PIN o password per eliminare cronologia, carriere, ripristinare backup o azzerare i dati.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = uiState.preferences.protectSensitiveActions,
                                onCheckedChange = { enabled ->
                                    haptics?.trigger(HapticStyle.CLICK)
                                    if (!enabled && protectOwnerActions) {
                                        runProtectedAction(
                                            title = "Disattiva protezione azioni sensibili",
                                            subtitle = "Verifica di essere il proprietario del dispositivo"
                                        ) {
                                            vm.setProtectSensitiveActions(false)
                                        }
                                    } else {
                                        vm.setProtectSensitiveActions(enabled)
                                    }
                                }
                            )
                        }
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(onClick = {
                                haptics?.trigger(HapticStyle.CLICK)
                                showHistorySheet = true
                            }) {
                                Icon(Icons.Default.History, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Cronologia attività (${uiState.activityHistory.size})")
                            }
                            OutlinedButton(
                                onClick = {
                                    haptics?.trigger(HapticStyle.WARNING)
                                    resetAllStep = 1
                                },
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)
                            ) {
                                Icon(Icons.Default.DeleteForever, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Cancella tutto")
                            }
                        }
                        Text(
                            "ValutaMi ${BuildConfig.VERSION_NAME}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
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
                        if (isPro) "Hai già sbloccato ValutaMi Pro (Accesso Beta locale gratuito — nessun addebito reale)! Puoi usare icone esclusive e suonerie MP3/M4A personalizzate."
                        else "Accesso Beta locale gratuito — nessun addebito reale. Sblocca icone esclusive e suonerie MP3/M4A personalizzate per il Timer Focus.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        "• Suonerie personalizzate da file .mp3 / .m4a\n• Icona Editorial Paper\n• Icona Vivid Bento\n• Icona Midnight Neon (OLED)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (!isPro) vm.setPremiumUnlocked(true)
                    showProUnlockDialog = false
                }) { Text(if (isPro) "Perfetto" else "Attiva Gratis (Beta)") }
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

    if (showNewCareerDialog) {
        var name by remember { mutableStateOf("") }
        var type by remember { mutableStateOf(CareerType.UNIVERSITA) }
        var year by remember { mutableStateOf("${LocalDate.now().year}/${LocalDate.now().year + 1}") }
        AlertDialog(
            onDismissRequest = { showNewCareerDialog = false },
            title = { Text("Nuova Carriera") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(CareerType.SCUOLA_MEDIA, CareerType.SCUOLA, CareerType.UNIVERSITA).forEach { t ->
                            FilterChip(selected = type == t, onClick = { type = t }, label = { Text(t.labelIt) })
                        }
                    }
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Nome percorso") }, singleLine = true)
                    OutlinedTextField(value = year, onValueChange = { year = it }, label = { Text("Anno scolastico/accademico") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(enabled = name.isNotBlank(), onClick = {
                    val defaultPeriods = when (type) {
                        CareerType.SCUOLA_MEDIA -> listOf("1° Quadrimestre", "2° Quadrimestre")
                        CareerType.SCUOLA -> listOf("Trimestre", "Pentamestre")
                        CareerType.UNIVERSITA -> listOf("1° Semestre", "2° Semestre")
                    }
                    vm.createCareerFromOnboarding(name, type, year, defaultPeriods, emptyList())
                    showNewCareerDialog = false
                }) { Text("Crea") }
            },
            dismissButton = { TextButton(onClick = { showNewCareerDialog = false }) { Text("Annulla") } }
        )
    }

    if (showEditCareerDialog && career != null) {
        var name by remember(career.id) { mutableStateOf(career.name) }
        var year by remember(career.id) { mutableStateOf(career.academicYearLabel) }
        var targetAvg by remember(career.id) { mutableStateOf(String.format(Locale.US, "%.1f", career.targetAverage)) }
        var targetAvgError by remember(career.id) { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { showEditCareerDialog = false },
            title = { Text("Modifica Carriera") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Nome percorso") }, singleLine = true)
                    OutlinedTextField(value = year, onValueChange = { year = it }, label = { Text("Anno scolastico/accademico") }, singleLine = true)
                    OutlinedTextField(
                        value = targetAvg,
                        onValueChange = {
                            targetAvg = it
                            targetAvgError = null
                        },
                        label = { Text("Obiettivo media generale") },
                        singleLine = true,
                        isError = targetAvgError != null,
                        supportingText = targetAvgError?.let { msg -> { Text(msg) } }
                    )
                }
            },
            confirmButton = {
                Button(enabled = name.isNotBlank(), onClick = {
                    val rawTarget = parseFiniteDouble(targetAvg)
                    if (rawTarget == null) {
                        targetAvgError = if (career.type.isSchool1To10) {
                            "Inserisci un numero valido tra 1 e 10."
                        } else {
                            "Inserisci un numero valido tra 18 e 30."
                        }
                        return@Button
                    }
                    val parsedTarget = if (career.type.isSchool1To10) rawTarget.coerceIn(1.0, 10.0) else rawTarget.coerceIn(18.0, 30.0)
                    val updatedCareer = career.copy(name = name.trim(), academicYearLabel = year.trim(), targetAverage = parsedTarget)
                    showEditCareerDialog = false
                    runProtectedAction(
                        title = "Modifica carriera",
                        subtitle = "Verifica di essere il proprietario per salvare le modifiche"
                    ) {
                        vm.saveCareer(updatedCareer)
                    }
                }) { Text("Salva") }
            },
            dismissButton = { TextButton(onClick = { showEditCareerDialog = false }) { Text("Annulla") } }
        )
    }

    if (showFormulasDialog && career != null) {
        SettingsFormulasDialog(
            career = career,
            onDismiss = { showFormulasDialog = false },
            onSave = { plus, minus, half, passing, catMode, tier, lode, cfu, mult, off, thesis, bonus ->
                showFormulasDialog = false
                runProtectedAction(
                    title = "Modifica formule di calcolo",
                    subtitle = "Verifica di essere il proprietario per aggiornare le formule"
                ) {
                    vm.updateCareerFormulas(career, plus, minus, half, passing, catMode, tier, lode, cfu, mult, off, thesis, bonus)
                }
            }
        )
    }

    // Conferma eliminazione carriera (doppia conferma + verifica proprietario)
    if (deleteCareerStep == 1 && career != null) {
        AlertDialog(
            onDismissRequest = { deleteCareerStep = 0 },
            icon = { Icon(Icons.Default.DeleteForever, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
            title = { Text("Eliminare \"${career.name}\"?") },
            text = { Text("Verranno rimossi tutti i voti, esami, materie, orari ed eventi associati a questa carriera.") },
            confirmButton = {
                Button(
                    onClick = { deleteCareerStep = 2 },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Continua") }
            },
            dismissButton = { TextButton(onClick = { deleteCareerStep = 0 }) { Text("Annulla") } }
        )
    }
    if (deleteCareerStep == 2 && career != null) {
        AlertDialog(
            onDismissRequest = { deleteCareerStep = 0 },
            icon = { Icon(Icons.Default.Security, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
            title = { Text("Conferma definitiva") },
            text = {
                Text(
                    if (protectOwnerActions) "Verifica la tua identità (impronta, volto, PIN o password) per eliminare definitivamente \"${career.name}\"."
                    else "Confermi l'eliminazione definitiva di \"${career.name}\"?"
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val targetId = career.id
                        deleteCareerStep = 0
                        runProtectedAction(
                            title = "Elimina carriera",
                            subtitle = "Verifica di essere il proprietario del dispositivo"
                        ) {
                            vm.deleteCareer(targetId)
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Elimina carriera") }
            },
            dismissButton = { TextButton(onClick = { deleteCareerStep = 0 }) { Text("Annulla") } }
        )
    }

    // Conferma Reset completo dei dati (doppia conferma + verifica proprietario)
    if (resetAllStep == 1) {
        AlertDialog(
            onDismissRequest = { resetAllStep = 0 },
            icon = { Icon(Icons.Default.DeleteForever, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
            title = { Text("Reset completo dei dati?") },
            text = { Text("Questa azione eliminerà TUTTE le carriere, i voti, gli esami, l'agenda, le sessioni di studio e la cronologia salvati sul dispositivo.") },
            confirmButton = {
                Button(
                    onClick = { resetAllStep = 2 },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Ho capito, continua") }
            },
            dismissButton = { TextButton(onClick = { resetAllStep = 0 }) { Text("Annulla") } }
        )
    }
    if (resetAllStep == 2) {
        AlertDialog(
            onDismissRequest = { resetAllStep = 0 },
            icon = { Icon(Icons.Default.Security, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
            title = { Text("Ultima conferma") },
            text = {
                Text(
                    if (protectOwnerActions) "Operazione irreversibile. Ti consigliamo di salvare prima una copia. Conferma con impronta, PIN o password del telefono."
                    else "Operazione irreversibile: tutti i dati locali saranno azzerati."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        resetAllStep = 0
                        runProtectedAction(
                            title = "Reset completo ValutaMi",
                            subtitle = "Conferma di essere il proprietario del dispositivo"
                        ) {
                            vm.resetAllLocalData(context)
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Azzera tutto") }
            },
            dismissButton = { TextButton(onClick = { resetAllStep = 0 }) { Text("Annulla") } }
        )
    }

    pendingRestore?.let { payload ->
        RestoreBackupDialog(
            payload = payload,
            mergesWithCurrentData = uiState.careers.isNotEmpty(),
            onConfirm = {
                pendingRestore = null
                runProtectedAction(title = "Ripristina una copia", subtitle = "Conferma che il telefono è tuo") { vm.restoreBackup(payload) }
            },
            onDismiss = { pendingRestore = null }
        )
    }

    if (uiState.syncState.needsAccountConfirmation) {
        AlertDialog(
            onDismissRequest = { vm.signOutGoogle() },
            title = { Text("Unire i dati a questo account?") },
            text = { Text("Su questo telefono ci sono dati sincronizzati con un altro account Google. Se li unisci, finiranno anche in ${uiState.syncState.userEmail ?: "questo account"}.") },
            confirmButton = { Button(onClick = { vm.triggerSyncNow(mergeAccounts = true) }) { Text("Unisci") } },
            dismissButton = { TextButton(onClick = { vm.signOutGoogle() }) { Text("No, scollega") } }
        )
    }

    if (showDeleteCloud) {
        AlertDialog(
            onDismissRequest = { showDeleteCloud = false },
            title = { Text("Eliminare la copia online?") },
            text = { Text("Cancello i tuoi dati da internet e l'account ValutaMi. Quello che hai sul telefono resta.") },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteCloud = false
                        runProtectedAction(title = "Elimina la copia online", subtitle = "Conferma che il telefono è tuo") { vm.deleteCloudAccount() }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Elimina") }
            },
            dismissButton = { TextButton(onClick = { showDeleteCloud = false }) { Text("Annulla") } }
        )
    }

    if (showHistorySheet) {
        ActivityHistorySheet(
            activity = activity,
            entries = uiState.activityHistory,
            protectWithOwnerAuth = protectOwnerActions,
            onClearHistory = { vm.clearActivityHistory(career?.id) },
            onNotify = { vm.showMessage(it) },
            onDismiss = { showHistorySheet = false }
        )
    }

    csvPreviewRows?.let { rows ->
        if (career != null) {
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
                        val targetCareer = career
                        val targetPeriodId = uiState.periods.firstOrNull()?.id ?: "default"
                        csvPreviewRows = null
                        runProtectedAction(
                            title = "Importa voti da CSV",
                            subtitle = "Verifica di essere il proprietario per importare $validCount elementi"
                        ) {
                            vm.importCsvRows(rows, targetCareer, targetPeriodId)
                        }
                    }) { Text("Importa ($validCount)") }
                },
                dismissButton = { TextButton(onClick = { csvPreviewRows = null }) { Text("Annulla") } }
            )
        }
    }

    if (showDemoLoadConfirm) {
        AlertDialog(
            onDismissRequest = { showDemoLoadConfirm = false },
            icon = { Icon(Icons.Default.Security, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
            title = { Text("Caricare i dati demo?") },
            text = {
                Text(
                    if (protectOwnerActions) {
                        "I dati demo possono sovrascrivere eventuali carriere o voti con lo stesso ID e cambieranno la carriera attiva. Verrà richiesta la verifica del proprietario."
                    } else {
                        "I dati demo possono sovrascrivere eventuali carriere o voti con lo stesso ID e cambieranno la carriera attiva. Vuoi continuare?"
                    }
                )
            },
            confirmButton = {
                Button(onClick = {
                    showDemoLoadConfirm = false
                    runProtectedAction(
                        title = "Carica dati demo",
                        subtitle = "Verifica di essere il proprietario per procedere"
                    ) {
                        vm.loadDemoData()
                    }
                }) { Text("Carica demo") }
            },
            dismissButton = { TextButton(onClick = { showDemoLoadConfirm = false }) { Text("Annulla") } }
        )
    }

    if (showScreenLockDialog) {
        ScreenLockRequiredDialog(
            onDismiss = { showScreenLockDialog = false },
            onOpenSettingsFailed = {
                vm.showMessage("Apri manualmente Impostazioni Android → Sicurezza per impostare PIN, password o impronta.")
            }
        )
    }

    if (showManualCoordsDialog) {
        val prefs = uiState.preferences
        var latText by remember(prefs.schoolLat) {
            mutableStateOf(prefs.schoolLat?.let { String.format(Locale.US, "%.6f", it) }.orEmpty())
        }
        var lngText by remember(prefs.schoolLng) {
            mutableStateOf(prefs.schoolLng?.let { String.format(Locale.US, "%.6f", it) }.orEmpty())
        }
        var latError by remember { mutableStateOf<String?>(null) }
        var lngError by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { showManualCoordsDialog = false },
            title = { Text("Coordinate scuola") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Inserisci entrambe le coordinate geografiche (accetta virgola o punto decimali). Restano solo sul telefono.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = latText,
                        onValueChange = {
                            latText = it
                            latError = null
                        },
                        label = { Text("Latitudine (-90..90)") },
                        placeholder = { Text("es. 45,464200") },
                        singleLine = true,
                        isError = latError != null,
                        supportingText = latError?.let { msg -> { Text(msg) } },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = lngText,
                        onValueChange = {
                            lngText = it
                            lngError = null
                        },
                        label = { Text("Longitudine (-180..180)") },
                        placeholder = { Text("es. 9,190000") },
                        singleLine = true,
                        isError = lngError != null,
                        supportingText = lngError?.let { msg -> { Text(msg) } },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    val lat = parseFiniteDouble(latText)?.takeIf { it in -90.0..90.0 }
                    val lng = parseFiniteDouble(lngText)?.takeIf { it in -180.0..180.0 }
                    latError = if (lat == null) "Inserisci una latitudine finita tra -90 e 90." else null
                    lngError = if (lng == null) "Inserisci una longitudine finita tra -180 e 180." else null
                    if (lat != null && lng != null) {
                        vm.updateSchoolGeofence(
                            context = context,
                            enabled = true,
                            schoolName = schoolNameEdit.trim().ifBlank { prefs.schoolName },
                            lat = lat,
                            lng = lng,
                            radiusMeters = prefs.schoolRadiusMeters,
                            autoSilent = prefs.autoSilentAtSchool
                        )
                        showManualCoordsDialog = false
                        vm.showMessage("Coordinate della scuola salvate!")
                    }
                }) { Text("Salva coordinate") }
            },
            dismissButton = {
                TextButton(onClick = { showManualCoordsDialog = false }) { Text("Annulla") }
            }
        )
    }

    if (showBackgroundLocationDisclosure) {
        AlertDialog(
            onDismissRequest = { showBackgroundLocationDisclosure = false },
            icon = { Icon(Icons.Default.LocationOn, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
            title = { Text("Posizione in background") },
            text = {
                Text(
                    "ValutaMi usa la posizione in background circa ogni 15 minuti (tramite WorkManager) esclusivamente per verificare se sei arrivato a scuola e attivare/ripristinare Non Disturbare anche ad app chiusa.\n\nLe coordinate restano solo in locale sul dispositivo e non vengono mai inviate a server esterni o backup cloud.\n\nNella schermata successiva puoi scegliere \"Consenti sempre\" (o attivarlo in seguito da Impostazioni app → Posizione)."
                )
            },
            confirmButton = {
                Button(onClick = {
                    showBackgroundLocationDisclosure = false
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        // Android 11+ opens app permissions screen for "Allow all the time"
                        SchoolGeofenceManager.openAppLocationSettings(context)
                    } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        backgroundLocationLauncher.launch(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
                    }
                }) {
                    Text(if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) "Apri impostazioni" else "Continua")
                }
            },
            dismissButton = {
                TextButton(onClick = { showBackgroundLocationDisclosure = false }) { Text("Non ora") }
            }
        )
    }
}

@Composable
private fun SettingsSectionCard(
    icon: ImageVector,
    title: String,
    subtitle: String? = null,
    content: @Composable () -> Unit
) {
    val visuals = LocalValutaMiVisuals.current
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, visuals.cardBorderColor, RoundedCornerShape(20.dp))
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
            }
            if (!subtitle.isNullOrBlank()) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            content()
        }
    }
}

@Composable
private fun SettingsFormulasDialog(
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
    var validationError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Formule Personalizzate") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (career.type.isSchool1To10) {
                    OutlinedTextField(value = plus, onValueChange = { plus = it; validationError = null }, label = { Text("Valore simbolo + (default 0.25)") }, singleLine = true)
                    OutlinedTextField(value = minus, onValueChange = { minus = it; validationError = null }, label = { Text("Valore simbolo - (default -0.25)") }, singleLine = true)
                    OutlinedTextField(value = half, onValueChange = { half = it; validationError = null }, label = { Text("Valore ½ (default 0.5)") }, singleLine = true)
                    OutlinedTextField(value = passing, onValueChange = { passing = it; validationError = null }, label = { Text("Soglia sufficienza (default 6.0)") }, singleLine = true)
                    Text("Calcolo media materia", style = MaterialTheme.typography.labelMedium)
                    CategoryAverageMode.entries.forEach { m ->
                        FilterChip(selected = catMode == m, onClick = { catMode = m }, label = { Text(m.labelIt) })
                    }
                    if (career.type == CareerType.SCUOLA) {
                        Text("Fascia crediti scolastici", style = MaterialTheme.typography.labelMedium)
                        SchoolYearTier.entries.filter { it != SchoolYearTier.SCUOLA_MEDIA }.forEach { t ->
                            FilterChip(selected = tier == t, onClick = { tier = t }, label = { Text(t.labelIt) })
                        }
                    }
                } else {
                    OutlinedTextField(value = lode, onValueChange = { lode = it; validationError = null }, label = { Text("Valore 30 e Lode (es. 30 o 31)") }, singleLine = true)
                    OutlinedTextField(value = cfu, onValueChange = { cfu = it; validationError = null }, label = { Text("CFU totali obiettivo") }, singleLine = true)
                    OutlinedTextField(value = mult, onValueChange = { mult = it; validationError = null }, label = { Text("Moltiplicatore base laurea (default 3.6667)") }, singleLine = true)
                    OutlinedTextField(value = offset, onValueChange = { offset = it; validationError = null }, label = { Text("Offset base laurea (default 0)") }, singleLine = true)
                }
                validationError?.let { msg ->
                    Text(
                        text = msg,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                if (career.type.isSchool1To10) {
                    val pPlus = parseFiniteDouble(plus)?.takeIf { it in 0.0..2.0 }
                    val pMinus = parseFiniteDouble(minus)?.takeIf { it in -2.0..0.0 }
                    val pHalf = parseFiniteDouble(half)?.takeIf { it in 0.0..2.0 }
                    val pPassing = parseFiniteDouble(passing)?.takeIf { it in 1.0..10.0 }
                    if (pPlus == null || pMinus == null || pHalf == null || pPassing == null) {
                        validationError = "Inserisci valori numerici finiti validi (+/½ in 0..2, - in -2..0, sufficienza in 1..10)."
                        return@Button
                    }
                    onSave(
                        pPlus,
                        pMinus,
                        pHalf,
                        pPassing,
                        catMode,
                        if (career.type == CareerType.SCUOLA_MEDIA) SchoolYearTier.SCUOLA_MEDIA else tier,
                        career.lodeValue,
                        career.totalTargetCfu,
                        career.degreeBaseMultiplier,
                        career.degreeBaseOffset,
                        career.estimatedThesisPoints,
                        career.estimatedBonusPoints
                    )
                } else {
                    val pLode = parseFiniteDouble(lode)?.takeIf { it in 18.0..33.0 }
                    val pCfu = cfu.trim().toIntOrNull()?.takeIf { it in 1..600 }
                    val pMult = parseFiniteDouble(mult)?.takeIf { it > 0.0 && it <= 10.0 }
                    val pOffset = parseFiniteDouble(offset)
                    if (pLode == null || pCfu == null || pMult == null || pOffset == null) {
                        validationError = "Inserisci valori numerici finiti validi (Lode 18..33, CFU 1..600, moltiplicatore 0..10)."
                        return@Button
                    }
                    onSave(
                        career.plusModifier,
                        career.minusModifier,
                        career.halfModifier,
                        career.passingGrade,
                        catMode,
                        tier,
                        pLode,
                        pCfu,
                        pMult,
                        pOffset,
                        career.estimatedThesisPoints,
                        career.estimatedBonusPoints
                    )
                }
            }) { Text("Salva formule") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annulla") } }
    )
}

enum class SettingsSection(val title: String, val icon: ImageVector) {
    CAREER("Il tuo percorso", Icons.Default.School),
    LOOK("Aspetto", Icons.Default.Palette),
    NOTIFICATIONS("Notifiche", Icons.Default.Notifications),
    STUDY("Timer di studio", Icons.Default.Timer),
    SCHOOL("Silenzioso a scuola", Icons.Default.LocationOn),
    DATA("Backup e dati", Icons.Default.Save),
    PRIVACY("Privacy e sicurezza", Icons.Default.Security)
}

/** The first page: every section with its current state, so most answers need no tap at all. */
@Composable
private fun SettingsMenu(uiState: ValutaMiUiState, backup: AutoBackupState, onOpen: (SettingsSection) -> Unit) {
    val visuals = LocalValutaMiVisuals.current
    val prefs = uiState.preferences
    fun status(section: SettingsSection): String = when (section) {
        SettingsSection.CAREER -> uiState.activeCareer?.let { "${it.name}, ${it.academicYearLabel}" } ?: "Nessun percorso"
        SettingsSection.LOOK -> "${prefs.designStyle.labelIt}, ${prefs.themeMode.labelIt.lowercase()}"
        SettingsSection.NOTIFICATIONS -> if (prefs.notificationsEnabled) "Attive, riepilogo alle ${formatMinutes(prefs.eveningDigestMinutes)}" else "Spente"
        SettingsSection.STUDY -> "${prefs.pomodoroFocusMinutes} min di studio, ${prefs.pomodoroBreakMinutes} di pausa"
        SettingsSection.SCHOOL -> if (prefs.schoolGeofenceEnabled) "Attivo" else "Spento"
        SettingsSection.DATA -> when {
            backup.uri == null -> "Copia automatica spenta"
            backup.lastError != null -> "La copia ha un problema"
            backup.lastSuccessMillis > 0 -> "Copia salvata ${momentLabel(backup.lastSuccessMillis)}"
            else -> "Copia automatica attiva"
        }
        SettingsSection.PRIVACY -> if (prefs.biometricLockEnabled) "Blocco all'apertura attivo" else "Blocco all'apertura spento"
    }
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth().border(1.dp, visuals.cardBorderColor, RoundedCornerShape(20.dp))
    ) {
        SettingsSection.entries.forEachIndexed { index, section ->
            if (index > 0) HorizontalDivider(color = visuals.cardBorderColor, modifier = Modifier.padding(start = 60.dp))
            Row(
                Modifier.fillMaxWidth().clickable { onOpen(section) }.heightIn(min = 72.dp).padding(horizontal = 18.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                Icon(section.icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp))
                Column(Modifier.weight(1f)) {
                    Text(section.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(status(section), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
