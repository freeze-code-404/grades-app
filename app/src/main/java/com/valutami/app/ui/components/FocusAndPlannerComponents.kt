package com.valutami.app.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.ui.graphics.graphicsLayer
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.valutami.app.data.local.entities.AgendaEventEntity
import com.valutami.app.data.local.entities.DesignStyle
import com.valutami.app.data.local.entities.EnergyLevel
import com.valutami.app.data.local.entities.StudentTodoEntity
import com.valutami.app.data.local.entities.SubjectEntity
import com.valutami.app.domain.calculator.StudyAnalyticsCalculator
import com.valutami.app.domain.planner.StudyPlanGenerator
import com.valutami.app.domain.planner.StudyPlanStep
import com.valutami.app.ui.LiveFocusState
import com.valutami.app.ui.theme.JetBrainsMonoFontFamily
import com.valutami.app.ui.theme.LocalValutaMiVisuals
import java.time.LocalDate
import java.util.Locale

fun formatDurationMono(minutes: Int): String {
    val safe = minutes.coerceAtLeast(0)
    val h = safe / 60
    val m = safe % 60
    return String.format(Locale.ITALY, "%d:%02d", h, m)
}

@Composable
fun EnergyBadge(
    level: Int,
    compact: Boolean = true,
    modifier: Modifier = Modifier
) {
    val e = EnergyLevel.fromInt(level)
    val (bg, fg) = when (e) {
        EnergyLevel.ALTA -> Color(0xFFFEE2E2) to Color(0xFF991B1B)
        EnergyLevel.MEDIA -> Color(0xFFFEF3C7) to Color(0xFF92400E)
        EnergyLevel.BASSA -> Color(0xFFD1FAE5) to Color(0xFF065F46)
    }
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = bg,
        modifier = modifier
    ) {
        Text(
            text = if (compact) "${e.emoji} ${e.labelIt}" else "${e.emoji} ${e.labelIt} Energia",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = fg,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
        )
    }
}

@Composable
fun MonoDurationPill(
    minutes: Int,
    modifier: Modifier = Modifier
) {
    val visuals = LocalValutaMiVisuals.current
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = modifier.border(1.dp, visuals.cardBorderColor, RoundedCornerShape(999.dp))
    ) {
        Text(
            text = formatDurationMono(minutes),
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
        )
    }
}

@Composable
fun LiveFocusMiniBar(
    focusState: LiveFocusState,
    subjectName: String?,
    onTogglePause: () -> Unit,
    onExpand: () -> Unit,
    onStop: () -> Unit,
    modifier: Modifier = Modifier
) {
    val visuals = LocalValutaMiVisuals.current
    val isB = visuals.designStyle == DesignStyle.ELLIE_EDITORIAL
    val bgColor = if (isB) Color(0xFF111111) else visuals.bentoBlueColor
    val accentBar = if (isB) Color(0xFFFDE68A) else Color.White
    val progress = ((focusState.totalSeconds - focusState.remainingSeconds).toFloat() / focusState.totalSeconds.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
    val timeText = String.format(Locale.ITALY, "%02d:%02d", focusState.remainingSeconds / 60, focusState.remainingSeconds % 60)

    Surface(
        color = bgColor,
        shadowElevation = 6.dp,
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onExpand)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            LinearProgressIndicator(
                progress = { progress },
                color = accentBar,
                trackColor = Color.White.copy(alpha = 0.2f),
                modifier = Modifier.fillMaxWidth().height(3.dp)
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(if (focusState.isBreakPhase) Color(0xFF34D399) else accentBar)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = (if (focusState.isBreakPhase) "Pausa" else "Focus") + (subjectName?.let { " • $it" } ?: ""),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.78f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = focusState.title,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = timeText,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = accentBar
                )
                IconButton(
                    onClick = onTogglePause,
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.16f))
                ) {
                    Icon(
                        if (focusState.isRunning) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = if (focusState.isRunning) "Pausa" else "Riprendi",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(onClick = onExpand, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.Default.ExpandLess, contentDescription = "Espandi Focus", tint = Color.White)
                }
                IconButton(onClick = onStop, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.Default.Close, contentDescription = "Chiudi", tint = Color.White.copy(alpha = 0.75f), modifier = Modifier.size(16.dp))
                }
            }
        }
    }
}

@Composable
fun FullScreenFocusOverlay(
    focusState: LiveFocusState,
    subjectName: String?,
    linkedTodo: StudentTodoEntity?,
    onToggleSubtask: (StudentTodoEntity, Int) -> Unit,
    onTogglePause: () -> Unit,
    onEarlyBreak: () -> Unit,
    onComplete: () -> Unit,
    onMinimize: () -> Unit,
    onStop: () -> Unit,
    activity: FragmentActivity? = null,
    focusShieldEnabled: Boolean = false,
    timerSoundEnabled: Boolean = true,
    onToggleTimerSound: (() -> Unit)? = null,
    ringtoneLabel: String = "Campana Zen"
) {
    val visuals = LocalValutaMiVisuals.current
    val isB = visuals.designStyle == DesignStyle.ELLIE_EDITORIAL
    val isDark = visuals.isDark
    val haptics = com.valutami.app.system.LocalValutaMiHaptics.current
    val context = LocalContext.current
    var viewMode by remember { mutableIntStateOf(0) } // 0 = Anello, 1 = Zen, 2 = Checklist
    var showShieldExitConfirm by remember { mutableStateOf(false) }
    var showShieldLimitsDialog by remember { mutableStateOf(false) }
    var isPinningActive by remember { mutableStateOf(false) }

    val overlayVisible = focusState.isActive && focusState.isFullScreen

    fun readLockTaskActive(): Boolean {
        val act = activity ?: return false
        val am = act.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return false
        return am.lockTaskModeState != ActivityManager.LOCK_TASK_MODE_NONE
    }

    fun safeExitLockTask() {
        val act = activity ?: return
        if (readLockTaskActive()) {
            runCatching { act.stopLockTask() }
        }
        isPinningActive = readLockTaskActive()
    }

    fun toggleScreenPinning() {
        val act = activity ?: run {
            showShieldLimitsDialog = true
            return
        }
        if (readLockTaskActive()) {
            runCatching { act.stopLockTask() }
            isPinningActive = readLockTaskActive()
        } else {
            val started = runCatching { act.startLockTask() }.isSuccess
            isPinningActive = readLockTaskActive()
            if (!started) showShieldLimitsDialog = true
        }
    }

    // Shield on: pin as soon as the immersive session starts (Android asks the student to confirm)
    // and always unpin when it ends, even if it was stopped from the notification.
    val shouldPin = overlayVisible && focusShieldEnabled && !focusState.isBreakPhase
    LaunchedEffect(shouldPin, overlayVisible) {
        if (shouldPin) {
            if (!readLockTaskActive()) toggleScreenPinning()
        } else {
            safeExitLockTask()
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, activity, overlayVisible) {
        isPinningActive = readLockTaskActive()
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                isPinningActive = readLockTaskActive()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    DisposableEffect(overlayVisible, activity) {
        val window = activity?.window
        if (overlayVisible && window != null) {
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    BackHandler(enabled = overlayVisible) {
        if (focusShieldEnabled || isPinningActive) {
            showShieldExitConfirm = true
        } else {
            onMinimize()
        }
    }

    val progress by animateFloatAsState(
        targetValue = ((focusState.totalSeconds - focusState.remainingSeconds).toFloat() / focusState.totalSeconds.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f),
        animationSpec = tween(420, easing = FastOutSlowInEasing),
        label = "focusProgressRing"
    )
    val infiniteTransition = rememberInfiniteTransition(label = "focusAura")
    val auraScale1 by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.09f,
        animationSpec = infiniteRepeatable(tween(2200, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "aura1"
    )
    val auraScale2 by infiniteTransition.animateFloat(
        initialValue = 1.02f,
        targetValue = 1.18f,
        animationSpec = infiniteRepeatable(tween(2800, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "aura2"
    )
    val timeText = String.format(Locale.ITALY, "%02d:%02d", focusState.remainingSeconds / 60, focusState.remainingSeconds % 60)

    val bgBrush = when {
        isB && !isDark -> Brush.verticalGradient(listOf(Color(0xFFFAF6EE), Color(0xFFF3ECE0), Color(0xFFFFFFFF)))
        isB && isDark -> Brush.verticalGradient(listOf(Color(0xFF0D1017), Color(0xFF151926), Color(0xFF0A0D14)))
        else -> Brush.verticalGradient(listOf(Color(0xFF0F172A), Color(0xFF1E3A8A), Color(0xFF2563EB)))
    }
    val fgMain = if (isB && !isDark) Color(0xFF141414) else Color.White
    val fgMuted = if (isB && !isDark) Color(0xFF5A5D66) else Color.White.copy(alpha = 0.78f)
    val trackColor = if (isB && !isDark) Color(0xFFE5E0D5) else Color.White.copy(alpha = 0.16f)
    val ringColor = when {
        focusState.isBreakPhase -> Color(0xFF10B981)
        isB && !isDark -> Color(0xFF4F46E5)
        isB && isDark -> Color(0xFFFDE68A)
        else -> Color(0xFF6EE7B7)
    }
    val isBreakReadyToStart = focusState.isBreakPhase && !focusState.isRunning && focusState.remainingSeconds == focusState.totalSeconds
    val subtasks = linkedTodo?.let { StudyAnalyticsCalculator.parseSubtasks(it.subtasksText) }.orEmpty()

    AnimatedVisibility(
        visible = overlayVisible,
        enter = fadeIn(tween(240)) + slideInVertically(tween(260)) { it / 6 },
        exit = fadeOut(tween(180)) + slideOutVertically(tween(200)) { it / 6 }
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(bgBrush)
                .padding(horizontal = 22.dp, vertical = 30.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // Top controls + Focus Shield + 3 view mode pills
                Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = if (isB && !isDark) Color(0xFF111111) else Color.White.copy(alpha = 0.16f)
                        ) {
                            AnimatedStatusText(
                                text = when {
                                    isBreakReadyToStart -> "COMPLETATA"
                                    focusState.isBreakPhase -> "PAUSA"
                                    else -> "FOCUS LIVE"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (focusState.isBreakPhase) Color(0xFF6EE7B7) else Color.White,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            if (onToggleTimerSound != null) {
                                IconButton(onClick = {
                                    haptics?.trigger(com.valutami.app.system.HapticStyle.TICK)
                                    onToggleTimerSound()
                                }) {
                                    Icon(
                                        imageVector = if (timerSoundEnabled) Icons.Default.VolumeUp else Icons.Default.VolumeOff,
                                        contentDescription = if (timerSoundEnabled) "Silenzia suoneria ($ringtoneLabel)" else "Attiva suoneria",
                                        tint = fgMain
                                    )
                                }
                            }
                            IconButton(onClick = { showShieldLimitsDialog = true }) {
                                Icon(Icons.Default.Info, contentDescription = "Limiti Android e Blocco app", tint = fgMuted, modifier = Modifier.size(22.dp))
                            }
                            IconButton(onClick = {
                                haptics?.trigger(com.valutami.app.system.HapticStyle.CLICK)
                                if (focusShieldEnabled || isPinningActive) {
                                    showShieldExitConfirm = true
                                } else {
                                    onMinimize()
                                }
                            }) {
                                Icon(Icons.Default.ExpandMore, contentDescription = "Riduci", tint = fgMain, modifier = Modifier.size(28.dp))
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = if (isPinningActive) Color(0xFF059669) else if (isB && !isDark) Color(0xFFEAE5D9) else Color.White.copy(alpha = 0.14f),
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .clickable {
                                    haptics?.trigger(com.valutami.app.system.HapticStyle.CLICK)
                                    toggleScreenPinning()
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    Icons.Default.Shield,
                                    contentDescription = null,
                                    tint = if (isPinningActive) Color.White else fgMain,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = if (isPinningActive) "Shield attivo (sblocca)" else "Blocca schermo app",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isPinningActive) Color.White else fgMain
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = if (isB && !isDark) Color(0xFFEAE5D9) else Color.White.copy(alpha = 0.12f)
                        ) {
                            Row(modifier = Modifier.padding(3.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                listOf("Anello", "Zen", "Checklist").forEachIndexed { idx, label ->
                                    val selected = viewMode == idx
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = if (selected) {
                                            if (isB && !isDark) Color(0xFF111111) else Color.White
                                        } else Color.Transparent,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(999.dp))
                                            .clickable {
                                                haptics?.trigger(com.valutami.app.system.HapticStyle.TICK)
                                                viewMode = idx
                                            }
                                    ) {
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                            color = if (selected) {
                                                if (isB && !isDark) Color.White else Color(0xFF0F172A)
                                            } else fgMuted,
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Center View switched smoothly
                AnimatedContent(
                    targetState = if (isBreakReadyToStart) 99 else viewMode,
                    transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(150)) },
                    label = "focusCenterMode"
                ) { mode ->
                    when (mode) {
                        99 -> {
                            Surface(
                                shape = RoundedCornerShape(26.dp),
                                color = if (isB && !isDark) Color.White else Color.White.copy(alpha = 0.12f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, if (isB && !isDark) Color(0xFFE5E7EB) else Color.White.copy(alpha = 0.22f), RoundedCornerShape(26.dp))
                            ) {
                                Column(
                                    modifier = Modifier.padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text("Sessione completata!", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = fgMain)
                                    Text(
                                        "Ottimo lavoro su ${focusState.title}. Prenditi ${focusState.totalSeconds / 60} minuti di pausa o chiudi la sessione.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = fgMuted,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }

                        1 -> {
                            // Zen Mode: ultra-minimal breathing aura
                            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(18.dp)) {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.size(270.dp)) {
                                    Box(
                                        modifier = Modifier
                                            .size(250.dp)
                                            .graphicsLayer {
                                                val s = if (focusState.isRunning) auraScale2 else 1f
                                                scaleX = s; scaleY = s
                                                alpha = if (focusState.isRunning) 0.16f else 0.08f
                                            }
                                            .clip(CircleShape)
                                            .background(ringColor)
                                    )
                                    Box(
                                        modifier = Modifier
                                            .size(198.dp)
                                            .graphicsLayer {
                                                val s = if (focusState.isRunning) auraScale1 else 1f
                                                scaleX = s; scaleY = s
                                                alpha = if (focusState.isRunning) 0.26f else 0.14f
                                            }
                                            .clip(CircleShape)
                                            .background(ringColor)
                                    )
                                    AnimatedRollingText(
                                        text = timeText,
                                        style = MaterialTheme.typography.displayLarge.copy(fontSize = 58.sp),
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        color = fgMain
                                    )
                                }
                                Text(
                                    text = if (focusState.isBreakPhase) "Respira profondamente • Riposa gli occhi" else "Respira • Resta nel flusso",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = fgMuted
                                )
                            }
                        }

                        2 -> {
                            // Checklist Mode: compact ring + full subtask checklist
                            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp), modifier = Modifier.fillMaxWidth()) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(72.dp)) {
                                        Canvas(modifier = Modifier.fillMaxSize()) {
                                            val stroke = 6.dp.toPx()
                                            val pad = stroke / 2f
                                            drawArc(trackColor, 0f, 360f, false, Offset(pad, pad), Size(size.width - stroke, size.height - stroke), style = Stroke(stroke, cap = StrokeCap.Round))
                                            drawArc(ringColor, -90f, 360f * progress, false, Offset(pad, pad), Size(size.width - stroke, size.height - stroke), style = Stroke(stroke, cap = StrokeCap.Round))
                                        }
                                        AnimatedRollingText(
                                            text = timeText,
                                            style = MaterialTheme.typography.labelLarge,
                                            fontFamily = JetBrainsMonoFontFamily,
                                            color = fgMain
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(focusState.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = fgMain, maxLines = 2)
                                        Text(subjectName ?: "Sessione di studio", style = MaterialTheme.typography.bodySmall, color = fgMuted)
                                    }
                                }
                                Surface(
                                    shape = RoundedCornerShape(20.dp),
                                    color = if (isB && !isDark) Color.White else Color.White.copy(alpha = 0.12f),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(max = 280.dp)
                                        .border(1.dp, if (isB && !isDark) Color(0xFFE5E7EB) else Color.White.copy(alpha = 0.2f), RoundedCornerShape(20.dp))
                                ) {
                                    if (subtasks.isEmpty() || linkedTodo == null) {
                                        Text(
                                            "Nessuna sotto-attività collegata a questa sessione.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = fgMuted,
                                            modifier = Modifier.padding(18.dp)
                                        )
                                    } else {
                                        Column(modifier = Modifier.verticalScroll(rememberScrollState()).padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            subtasks.forEachIndexed { idx, (done, label) ->
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .clip(RoundedCornerShape(10.dp))
                                                        .clickable {
                                                            haptics?.trigger(com.valutami.app.system.HapticStyle.CLICK)
                                                            onToggleSubtask(linkedTodo, idx)
                                                        }
                                                        .padding(vertical = 4.dp)
                                                ) {
                                                    Checkbox(checked = done, onCheckedChange = {
                                                        haptics?.trigger(com.valutami.app.system.HapticStyle.CLICK)
                                                        onToggleSubtask(linkedTodo, idx)
                                                    })
                                                    Text(
                                                        text = label,
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        color = fgMain,
                                                        textDecoration = if (done) TextDecoration.LineThrough else null
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        else -> {
                            // Classic Ring Mode + Aura + Task summary
                            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(18.dp)) {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.size(264.dp)) {
                                    Box(
                                        modifier = Modifier
                                            .size(258.dp)
                                            .graphicsLayer {
                                                val s = if (focusState.isRunning) auraScale2 else 1f
                                                scaleX = s; scaleY = s
                                                alpha = if (focusState.isRunning) 0.14f else 0.05f
                                            }
                                            .clip(CircleShape)
                                            .border(2.dp, ringColor, CircleShape)
                                    )
                                    Box(
                                        modifier = Modifier
                                            .size(240.dp)
                                            .graphicsLayer {
                                                val s = if (focusState.isRunning) auraScale1 else 1f
                                                scaleX = s; scaleY = s
                                                alpha = if (focusState.isRunning) 0.22f else 0.08f
                                            }
                                            .clip(CircleShape)
                                            .border(1.5.dp, ringColor, CircleShape)
                                    )
                                    Canvas(modifier = Modifier.size(226.dp)) {
                                        val strokeWidth = 14.dp.toPx()
                                        val pad = strokeWidth / 2
                                        drawArc(trackColor, 0f, 360f, false, Offset(pad, pad), Size(size.width - strokeWidth, size.height - strokeWidth), style = Stroke(strokeWidth, cap = StrokeCap.Round))
                                        drawArc(ringColor, -90f, 360f * progress, false, Offset(pad, pad), Size(size.width - strokeWidth, size.height - strokeWidth), style = Stroke(strokeWidth, cap = StrokeCap.Round))
                                    }
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        AnimatedRollingText(
                                            text = timeText,
                                            style = MaterialTheme.typography.displayLarge.copy(fontSize = 52.sp),
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            color = fgMain
                                        )
                                        Text(
                                            text = if (focusState.isBreakPhase) "RIGENERA LA MENTE" else (subjectName?.uppercase(Locale.ITALY) ?: "STUDIO"),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = fgMuted,
                                            letterSpacing = 1.sp
                                        )
                                    }
                                }

                                Surface(
                                    shape = RoundedCornerShape(20.dp),
                                    color = if (isB && !isDark) Color.White else Color.White.copy(alpha = 0.12f),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .border(1.dp, if (isB && !isDark) Color(0xFFE5E7EB) else Color.White.copy(alpha = 0.2f), RoundedCornerShape(20.dp))
                                ) {
                                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text(
                                            text = focusState.title,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = fgMain,
                                            textAlign = TextAlign.Center,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                        if (subtasks.isNotEmpty()) {
                                            val doneCnt = subtasks.count { it.first }
                                            Text(
                                                "Sotto-attività: $doneCnt/${subtasks.size} completate (apri Checklist per spuntarle)",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = fgMuted,
                                                textAlign = TextAlign.Center,
                                                modifier = Modifier.fillMaxWidth()
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Bottom action pills
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    if (!focusState.isBreakPhase) {
                        TextButton(onClick = {
                            haptics?.trigger(com.valutami.app.system.HapticStyle.CLICK)
                            onEarlyBreak()
                        }) {
                            Text("Pausa anticipata", color = fgMuted, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = {
                                haptics?.trigger(com.valutami.app.system.HapticStyle.HEAVY)
                                onTogglePause()
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isB && !isDark) Color(0xFF111111) else Color.White,
                                contentColor = if (isB && !isDark) Color.White else Color(0xFF0F172A)
                            ),
                            shape = RoundedCornerShape(999.dp),
                            modifier = Modifier.weight(1f).height(50.dp)
                        ) {
                            Icon(if (focusState.isRunning) Icons.Default.Pause else Icons.Default.PlayArrow, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text(
                                if (focusState.isRunning) "Pausa" else if (isBreakReadyToStart) "Avvia Pausa" else "Riprendi",
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Button(
                            onClick = {
                                haptics?.trigger(com.valutami.app.system.HapticStyle.SUCCESS)
                                safeExitLockTask()
                                onComplete()
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFF059669),
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(999.dp),
                            modifier = Modifier.weight(1f).height(50.dp)
                        ) {
                            Icon(Icons.Default.Check, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Completa", fontWeight = FontWeight.Bold)
                        }
                    }
                    OutlinedButton(
                        onClick = {
                            haptics?.trigger(com.valutami.app.system.HapticStyle.WARNING)
                            safeExitLockTask()
                            onStop()
                        },
                        border = androidx.compose.foundation.BorderStroke(1.dp, if (isB && !isDark) Color(0xFFDC2626).copy(alpha = 0.4f) else Color.White.copy(alpha = 0.4f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = if (isB && !isDark) Color(0xFFDC2626) else Color.White),
                        shape = RoundedCornerShape(999.dp),
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp)
                    ) {
                        Icon(Icons.Default.Stop, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Annulla sessione")
                    }
                }
            }
        }
    }

    if (showShieldExitConfirm) {
        AlertDialog(
            onDismissRequest = { showShieldExitConfirm = false },
            title = { Text("Uscire dalla modalità Focus?") },
            text = { Text("Il blocco delle app è attivo per aiutarti a restare concentrato. Vuoi davvero ridurre la schermata immersiva? Il timer continuerà in background.") },
            confirmButton = {
                Button(onClick = {
                    showShieldExitConfirm = false
                    safeExitLockTask()
                    onMinimize()
                }) { Text("Riduci comunque") }
            },
            dismissButton = {
                TextButton(onClick = { showShieldExitConfirm = false }) { Text("Resta concentrato") }
            }
        )
    }

    if (showShieldLimitsDialog) {
        AlertDialog(
            onDismissRequest = { showShieldLimitsDialog = false },
            title = { Text("Limiti Android & Blocco app") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Per motivi di sicurezza Android non permette alle normali app di chiudere o bloccare automaticamente altre app.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        "Il blocco delle app comprende:\n• Schermo sempre acceso durante la sessione\n• Conferma di uscita anti-distrazione\n• Schermo fissato su ValutaMi\n• Scorciatoie a Non Disturbare e Benessere Digitale",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    showShieldLimitsDialog = false
                    val wellbeing = Intent("com.google.android.apps.wellbeing.SETTINGS").apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    if (runCatching { context.startActivity(wellbeing) }.isFailure) {
                        runCatching {
                            context.startActivity(
                                Intent(Settings.ACTION_SETTINGS).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
                            )
                        }
                    }
                }) { Text("Benessere Digitale") }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = {
                        showShieldLimitsDialog = false
                        runCatching {
                            context.startActivity(
                                Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS).apply {
                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                }
                            )
                        }
                    }) { Text("Non Disturbare") }
                    TextButton(onClick = { showShieldLimitsDialog = false }) { Text("Chiudi") }
                }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StudyPlanGeneratorDialog(
    careerId: String,
    subjects: List<SubjectEntity>,
    upcomingEvents: List<AgendaEventEntity>,
    onDismiss: () -> Unit,
    onApplyPlan: (subjectId: String?, examTitle: String, steps: List<StudyPlanStep>) -> Unit
) {
    val gradableEvents = remember(upcomingEvents) {
        upcomingEvents.filter { it.type.isGradable && it.dateEpochDay > LocalDate.now().toEpochDay() }
    }
    var selectedEventId by remember { mutableStateOf(gradableEvents.firstOrNull()?.id) }
    var customTitle by remember { mutableStateOf(gradableEvents.firstOrNull()?.title ?: "Verifica") }
    var selectedSubjectId by remember { mutableStateOf(gradableEvents.firstOrNull()?.subjectId ?: subjects.firstOrNull()?.id) }
    var daysUntil by remember {
        val ev = gradableEvents.firstOrNull()
        val d = ev?.let { (it.dateEpochDay - LocalDate.now().toEpochDay()).toInt().coerceIn(1, 14) } ?: 6
        mutableIntStateOf(d)
    }
    var dailyMinutes by remember { mutableIntStateOf(45) }

    val targetEpoch = remember(daysUntil) { LocalDate.now().plusDays(daysUntil.toLong()).toEpochDay() }
    val steps = remember(customTitle, targetEpoch, dailyMinutes) {
        StudyPlanGenerator.generatePlan(customTitle, targetEpoch, dailyMinutes)
    }
    val selectedFlags = remember(steps) { mutableStateListOf<Boolean>().apply { repeat(steps.size) { add(true) } } }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text("Piano di Studio Automatico")
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    "Spezza automaticamente la preparazione in tappe giornaliere realistiche e aggiungile ad Agenda e Oggi.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (gradableEvents.isNotEmpty()) {
                    Text("Scegli una prova in arrivo", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        gradableEvents.take(4).forEach { ev ->
                            FilterChip(
                                selected = selectedEventId == ev.id,
                                onClick = {
                                    selectedEventId = ev.id
                                    customTitle = ev.title
                                    selectedSubjectId = ev.subjectId
                                    daysUntil = (ev.dateEpochDay - LocalDate.now().toEpochDay()).toInt().coerceIn(1, 14)
                                },
                                label = { Text(ev.title.take(20), maxLines = 1) }
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = customTitle,
                    onValueChange = { customTitle = it; selectedEventId = null },
                    label = { Text("Prova / Esame") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (subjects.isNotEmpty()) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        subjects.take(6).forEach { sub ->
                            FilterChip(
                                selected = selectedSubjectId == sub.id,
                                onClick = { selectedSubjectId = sub.id },
                                label = { Text(sub.shortCode, maxLines = 1) }
                            )
                        }
                    }
                }
                Text("Giorni alla prova: $daysUntil", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(2, 4, 6, 8, 10).forEach { d ->
                        FilterChip(selected = daysUntil == d, onClick = { daysUntil = d }, label = { Text("${d}g") })
                    }
                }
                Text("Minuti al giorno: $dailyMinutes min", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(25, 45, 60, 90).forEach { m ->
                        FilterChip(selected = dailyMinutes == m, onClick = { dailyMinutes = m }, label = { Text("${m}m") })
                    }
                }

                HorizontalDivider()
                Text("Anteprima (${selectedFlags.count { it }}/${steps.size} tappe)", style = MaterialTheme.typography.labelLarge)
                steps.forEachIndexed { idx, step ->
                    val checked = selectedFlags.getOrElse(idx) { true }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
                        ) {
                            Checkbox(checked = checked, onCheckedChange = { if (idx in selectedFlags.indices) selectedFlags[idx] = it })
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    "${formatDayMonth(step.dateEpochDay)} • ${step.phaseLabel}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(step.title, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                MonoDurationPill(step.durationMinutes)
                                EnergyBadge(step.energyLevel)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val chosen = steps.filterIndexed { idx, _ -> selectedFlags.getOrElse(idx) { true } }
                    if (chosen.isNotEmpty()) {
                        onApplyPlan(selectedSubjectId, customTitle.trim().ifBlank { "Verifica" }, chosen)
                    }
                },
                enabled = selectedFlags.any { it }
            ) {
                Text("Aggiungi all'Agenda")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Annulla") }
        }
    )
}
