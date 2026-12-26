package com.valutami.app.ui.screens

import android.Manifest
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
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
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
import com.valutami.app.system.BiometricLockManager
import com.valutami.app.system.FileShareHelper
import com.valutami.app.system.HapticStyle
import com.valutami.app.system.LocalValutaMiHaptics
import com.valutami.app.system.SchoolGeofenceManager
import com.valutami.app.system.SmartNotificationScheduler
import com.valutami.app.system.ValutaMiHapticsController
import com.valutami.app.ui.ValutaMiUiState
import com.valutami.app.ui.ValutaMiViewModel
import com.valutami.app.ui.components.pressScale
import com.valutami.app.ui.theme.LocalValutaMiVisuals
import com.valutami.app.ui.theme.gradientPreviewColors
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    activity: FragmentActivity?,
    uiState: ValutaMiUiState,
    vm: ValutaMiViewModel,
    onBack: () -> Unit
) {
    val career = uiState.activeCareer
    val visuals = LocalValutaMiVisuals.current
    val haptics = LocalValutaMiHaptics.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var showNewCareerDialog by remember { mutableStateOf(false) }
    var showEditCareerDialog by remember { mutableStateOf(false) }
    var showFormulasDialog by remember { mutableStateOf(false) }
    var showProUnlockDialog by remember { mutableStateOf(false) }
    var showHistorySheet by remember { mutableStateOf(false) }
    var showScreenLockDialog by remember { mutableStateOf(false) }
    var showDemoLoadConfirm by remember { mutableStateOf(false) }
    var deleteCareerStep by remember { mutableIntStateOf(0) }
    var resetAllStep by remember { mutableIntStateOf(0) }
    var pendingRestoreJson by remember { mutableStateOf<String?>(null) }
    var csvPreviewRows by remember { mutableStateOf<List<CsvImportRowPreview>?>(null) }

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
            vm.showMessage("Permesso posizione negato. Puoi comunque usare 'Simula arrivo'.")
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

    val jsonRestoreLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            val raw = runCatching { context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } }.getOrNull()
            if (!raw.isNullOrBlank()) {
                pendingRestoreJson = raw
            } else {
                vm.showMessage("File JSON non leggibile.")
            }
        }
    }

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
                    onBack()
                }) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Indietro",
                        tint = MaterialTheme.colorScheme.onBackground
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Impostazioni",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Aspetto, vibrazioni, timer, scuola e backup",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, top = 4.dp, end = 16.dp, bottom = 40.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // 1. Aspetto & Stile (Dark-mode aware!)
                item {
                    SettingsSectionCard(
                        icon = Icons.Default.Palette,
                        title = "Aspetto, Stile e Tipografia",
                        subtitle = "Personalizza tema, design, palette e font senza perdere i dati"
                    ) {
                        Text("Tema luminosità", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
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

                        Text("Stile Interfaccia (modificabile solo qui)", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
                                val badgeFg = when {
                                    isB && visuals.isDark -> Color(0xFFFEF3C7)
                                    isB && !visuals.isDark -> Color(0xFF111111)
                                    else -> Color.White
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
                                            Surface(shape = RoundedCornerShape(6.dp), color = badgeBg) {
                                                Text(
                                                    style.shortIt,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = badgeFg,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                            if (selected) {
                                                Icon(Icons.Default.Check, contentDescription = null, tint = accentColor, modifier = Modifier.size(16.dp))
                                            }
                                        }
                                        Text(style.labelIt, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = titleFg, maxLines = 1)
                                        Text(style.subtitleIt, style = MaterialTheme.typography.labelSmall, color = subFg, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                            }
                        }

                        Text("Palette e gradienti predefiniti", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
                            Text("Effetti animati obiettivi e bei voti", color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
                            Switch(checked = uiState.preferences.celebrationsEnabled, onCheckedChange = {
                                haptics?.trigger(HapticStyle.CLICK)
                                vm.setCelebrationsEnabled(it)
                            })
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Colori dinamici Material You (sovrascrive palette)", color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
                            Switch(checked = uiState.preferences.dynamicColorEnabled, onCheckedChange = {
                                haptics?.trigger(HapticStyle.CLICK)
                                vm.setDynamicColor(it)
                            })
                        }
                    }
                }

                // 2. Icona App (ValutaMi Pro)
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
                                    Text("Icona App (ValutaMi Pro)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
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
                item {
                    SettingsSectionCard(
                        icon = Icons.Default.Vibration,
                        title = "Vibrazioni e Feedback Aptico",
                        subtitle = "Controlla le vibrazioni su tocchi, voti, completamenti e fine timer"
                    ) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Vibrazioni e feedback aptico", color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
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
                            Text("Vibra al termine di Focus e Pausa", color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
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
                                vm.showMessage("Feedback aptico di prova inviato!")
                            }
                        ) {
                            Icon(Icons.Default.Vibration, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Prova vibrazione")
                        }
                    }
                }

                // 4. Durate Timer Focus Predefinite
                item {
                    SettingsSectionCard(
                        icon = Icons.Default.Timer,
                        title = "Timer Focus (Predefiniti)",
                        subtitle = "Imposta la durata standard di lavoro e pausa"
                    ) {
                        Text("Blocco studio: ${uiState.preferences.pomodoroFocusMinutes} min", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(15, 25, 45, 50, 60).forEach { mins ->
                                FilterChip(
                                    selected = uiState.preferences.pomodoroFocusMinutes == mins,
                                    onClick = {
                                        haptics?.trigger(HapticStyle.TICK)
                                        vm.setPomodoroDurations(mins, uiState.preferences.pomodoroBreakMinutes)
                                    },
                                    label = { Text("${mins}m") }
                                )
                            }
                        }
                        Text("Pausa rigenerante: ${uiState.preferences.pomodoroBreakMinutes} min", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(5, 10, 15).forEach { mins ->
                                FilterChip(
                                    selected = uiState.preferences.pomodoroBreakMinutes == mins,
                                    onClick = {
                                        haptics?.trigger(HapticStyle.TICK)
                                        vm.setPomodoroDurations(uiState.preferences.pomodoroFocusMinutes, mins)
                                    },
                                    label = { Text("${mins}m") }
                                )
                            }
                        }
                    }
                }

                // 5. Geofence: Arrivi a scuola?
                item {
                    var schoolNameEdit by remember(uiState.preferences.schoolName) { mutableStateOf(uiState.preferences.schoolName) }
                    val hasUnsavedSchoolName = schoolNameEdit.trim() != uiState.preferences.schoolName.trim()
                    SettingsSectionCard(
                        icon = Icons.Default.LocationOn,
                        title = "Arrivi a scuola? (Geofence)",
                        subtitle = "Silenzia la suoneria (Non Disturbare) e mostra l'orario all'arrivo. La posizione resta solo sul telefono."
                    ) {
                        OutlinedTextField(
                            value = schoolNameEdit,
                            onValueChange = { schoolNameEdit = it },
                            label = { Text("Nome scuola / campus") },
                            singleLine = true,
                            trailingIcon = {
                                if (hasUnsavedSchoolName && schoolNameEdit.isNotBlank()) {
                                    IconButton(onClick = {
                                        haptics?.trigger(HapticStyle.SUCCESS)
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
                            Text("Auto-silenzioso all'arrivo", color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
                            Switch(
                                checked = uiState.preferences.autoSilentAtSchool,
                                onCheckedChange = {
                                    haptics?.trigger(HapticStyle.CLICK)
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
                                        haptics?.trigger(HapticStyle.TICK)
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
                                haptics?.trigger(HapticStyle.CLICK)
                                vm.updateSchoolGeofence(
                                    true, schoolNameEdit.trim(), uiState.preferences.schoolLat, uiState.preferences.schoolLng,
                                    uiState.preferences.schoolRadiusMeters, uiState.preferences.autoSilentAtSchool
                                )
                                locationPermissionLauncher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
                            }) { Text("Salva GPS", maxLines = 1) }
                            if (uiState.preferences.schoolLat != null && uiState.preferences.schoolLng != null) {
                                OutlinedButton(onClick = {
                                    haptics?.trigger(HapticStyle.CLICK)
                                    vm.evaluateOrSimulateSchoolArrival(context, simulateArrival = false)
                                }) { Text("Verifica GPS ora", maxLines = 1) }
                            }
                            if (!SchoolGeofenceManager.hasDndPermission(context)) {
                                OutlinedButton(onClick = { SchoolGeofenceManager.openDndPermissionSettings(context) }) {
                                    Text("Permesso Silenzioso", maxLines = 1)
                                }
                            }
                            Button(onClick = {
                                haptics?.trigger(HapticStyle.CLICK)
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

                // 6. Carriere & Formule
                if (career != null) {
                    item {
                        SettingsSectionCard(
                            icon = Icons.Default.School,
                            title = "Carriere e Formule di calcolo",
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

                    // 7. Report PDF, Importazione & Backup
                    item {
                        SettingsSectionCard(
                            icon = Icons.Default.Download,
                            title = "Report PDF, Importazione e Backup",
                            subtitle = "Include grafici vettoriali, confronto obiettivi, previsioni e backup completo JSON (schema v5 con cronologia)."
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
                                }) { Text("Esporta CSV") }
                                OutlinedButton(onClick = { csvImportLauncher.launch("*/*") }) {
                                    Icon(Icons.Default.Upload, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Importa CSV")
                                }
                                OutlinedButton(onClick = {
                                    scope.launch {
                                        haptics?.trigger(HapticStyle.CLICK)
                                        val json = vm.buildBackupJson()
                                        val file = FileShareHelper.writeExportFile(context, "ValutaMi_Backup_${LocalDate.now()}.json", json)
                                        FileShareHelper.shareFile(context, file, "application/json", "Salva backup JSON")
                                    }
                                }) { Text("Backup JSON") }
                            }
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                TextButton(onClick = { jsonRestoreLauncher.launch("*/*") }) { Text("Ripristina backup JSON") }
                                TextButton(onClick = { showDemoLoadConfirm = true }) { Text("Carica dati demo") }
                            }
                        }
                    }
                }

                // 8. Cloud Sync
                item {
                    SettingsSectionCard(
                        icon = Icons.Default.Cloud,
                        title = "Cloud Sync (Firebase)",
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
                                    OutlinedButton(onClick = { vm.signOutGoogle() }) { Text("Esci") }
                                }
                            }
                        }
                    }
                }

                // 9. Notifiche, Privacy, Cronologia & Sicurezza
                item {
                    SettingsSectionCard(
                        icon = Icons.Default.Notifications,
                        title = "Notifiche, Privacy e Sicurezza",
                        subtitle = "Tutti i dati scolastici sono salvati in locale in sicurezza."
                    ) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Notifiche intelligenti e riepilogo serale", color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
                            Switch(
                                checked = uiState.preferences.notificationsEnabled,
                                onCheckedChange = { enabled ->
                                    haptics?.trigger(HapticStyle.CLICK)
                                    vm.updateNotificationSettings(
                                        enabled, uiState.preferences.advanceWarningDaysCsv,
                                        uiState.preferences.eveningDigestMinutes, uiState.preferences.postEventPromptEnabled
                                    )
                                    SmartNotificationScheduler.scheduleDailyDigest(context, enabled, uiState.preferences.eveningDigestMinutes)
                                }
                            )
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Blocco privacy biometrico (impronta/volto)", color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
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
                                Text("Protezione azioni sensibili", color = MaterialTheme.colorScheme.onSurface)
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
                                Text("Reset completo dei dati")
                            }
                        }
                        Text(
                            "ValutaMi v${BuildConfig.VERSION_NAME} • Aggiornamento sicuro senza perdita dati",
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
                    val rawTarget = targetAvg.trim().replace(",", ".").toDoubleOrNull()?.takeIf { it.isFinite() }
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
                    if (protectOwnerActions) "Operazione irreversibile. Ti consigliamo prima un Backup JSON. Conferma con impronta, PIN o password del telefono."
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
                            vm.resetAllLocalData()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Azzera tutto") }
            },
            dismissButton = { TextButton(onClick = { resetAllStep = 0 }) { Text("Annulla") } }
        )
    }

    // Conferma ripristino backup JSON (verifica proprietario)
    pendingRestoreJson?.let { rawJson ->
        AlertDialog(
            onDismissRequest = { pendingRestoreJson = null },
            icon = { Icon(Icons.Default.Security, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
            title = { Text("Ripristinare il backup JSON?") },
            text = {
                Text(
                    if (protectOwnerActions) "Il ripristino può sovrascrivere carriere e voti esistenti con lo stesso ID. Conferma la tua identità per procedere."
                    else "Il ripristino può sovrascrivere carriere e voti esistenti con lo stesso ID. Vuoi continuare?"
                )
            },
            confirmButton = {
                Button(onClick = {
                    val payloadToRestore = rawJson
                    pendingRestoreJson = null
                    runProtectedAction(
                        title = "Ripristino backup JSON",
                        subtitle = "Verifica di essere il proprietario per sovrascrivere i dati"
                    ) {
                        vm.restoreBackupJson(payloadToRestore)
                    }
                }) { Text("Ripristina") }
            },
            dismissButton = { TextButton(onClick = { pendingRestoreJson = null }) { Text("Annulla") } }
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

    fun parseFiniteDouble(raw: String): Double? =
        raw.trim().replace(",", ".").toDoubleOrNull()?.takeIf { it.isFinite() }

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
