package com.valutami.app.ui

import com.valutami.app.ui.onboarding.tourTarget
import com.valutami.app.ui.onboarding.TourTarget
import com.valutami.app.ui.onboarding.TourStep
import com.valutami.app.ui.onboarding.TourState
import com.valutami.app.ui.onboarding.LocalTour
import com.valutami.app.ui.onboarding.AppTourOverlay
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.ui.Alignment
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.valutami.app.PendingDeepLink
import com.valutami.app.data.local.entities.DesignStyle
import com.valutami.app.system.HapticStyle
import com.valutami.app.system.LocalValutaMiHaptics
import com.valutami.app.system.ValutaMiHapticsController
import com.valutami.app.ui.components.CelebrationOverlay
import com.valutami.app.ui.components.FullScreenFocusOverlay
import com.valutami.app.ui.components.LiveFocusMiniBar
import com.valutami.app.ui.screens.AnalyticsAndSimulatorsScreen
import com.valutami.app.ui.screens.CareerSubjectsScreen
import com.valutami.app.ui.screens.HomeDashboardScreen
import com.valutami.app.ui.screens.SettingsScreen
import com.valutami.app.ui.screens.StudyAndProfileScreen
import com.valutami.app.ui.screens.UnifiedCalendarScreen
import com.valutami.app.ui.theme.LocalValutaMiVisuals

private data class NavTab(
    val label: String,
    val icon: ImageVector
)

@Composable
fun ValutaMiMainScreen(
    activity: FragmentActivity,
    vm: ValutaMiViewModel,
    uiState: ValutaMiUiState,
    pendingDeepLink: PendingDeepLink? = null,
    onDeepLinkConsumed: () -> Unit = {}
) {
    val tabs = remember {
        listOf(
            NavTab("Oggi", Icons.Default.Home),
            NavTab("Agenda", Icons.Default.CalendarMonth),
            NavTab("Materie", Icons.AutoMirrored.Filled.MenuBook),
            NavTab("Analisi", Icons.Default.Analytics),
            NavTab("Studio", Icons.Default.Timer)
        )
    }
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var showSettings by rememberSaveable { mutableStateOf(false) }
    var deepLinkOpenEventId by rememberSaveable { mutableStateOf<String?>(null) }
    var deepLinkGradeConvEventId by rememberSaveable { mutableStateOf<String?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }
    val toastMessage by vm.toastMessage.collectAsStateWithLifecycle()
    val celebrationEvent by vm.celebrationEvent.collectAsStateWithLifecycle()
    val focusState by vm.focusState.collectAsStateWithLifecycle()
    val visuals = LocalValutaMiVisuals.current
    val context = LocalContext.current

    val hapticsController = remember(
        context,
        uiState.preferences.hapticsEnabled,
        uiState.preferences.hapticIntensity
    ) {
        ValutaMiHapticsController(
            context = context,
            enabled = uiState.preferences.hapticsEnabled,
            intensity = uiState.preferences.hapticIntensity
        )
    }

    val isEditorial = visuals.designStyle == DesignStyle.ELLIE_EDITORIAL
    val focusSubjectName = remember(focusState.subjectId, uiState.subjects) {
        uiState.subjects.firstOrNull { it.id == focusState.subjectId }?.name
    }
    val focusLinkedTodo = remember(focusState.linkedTodoId, uiState.todos) {
        uiState.todos.firstOrNull { it.id == focusState.linkedTodoId }
    }

    LaunchedEffect(pendingDeepLink) {
        val link = pendingDeepLink ?: return@LaunchedEffect
        if (!link.careerId.isNullOrBlank()) {
            vm.selectCareer(link.careerId)
        }
        showSettings = false
        when {
            link.openFocus -> {
                selectedTab = 4
                if (focusState.isActive) {
                    vm.setFocusFullScreen(true)
                }
            }
            !link.openGradeConvEventId.isNullOrBlank() -> {
                selectedTab = 1
                deepLinkGradeConvEventId = link.openGradeConvEventId
            }
            !link.openEventId.isNullOrBlank() -> {
                selectedTab = 1
                deepLinkOpenEventId = link.openEventId
            }
            link.navTab != null -> {
                selectedTab = link.navTab.coerceIn(0, 4)
            }
        }
        onDeepLinkConsumed()
    }

    // Back returns to Oggi before leaving the app. Declared first, so inner screens take precedence.
    BackHandler(enabled = selectedTab != 0) { selectedTab = 0 }

    BackHandler(enabled = showSettings) {
        hapticsController.trigger(HapticStyle.CLICK)
        showSettings = false
    }

    LaunchedEffect(toastMessage) {
        toastMessage?.let { msg ->
            val undo = vm.pendingUndo
            val result = snackbarHostState.showSnackbar(
                message = msg,
                actionLabel = if (undo != null) "Annulla" else null,
                duration = if (undo != null) SnackbarDuration.Long else SnackbarDuration.Short
            )
            if (result == SnackbarResult.ActionPerformed) undo?.invoke()
            vm.consumeMessage()
        }
    }

    val tour = remember { TourState() }
    LaunchedEffect(uiState.preferences.tutorialCompleted, uiState.activeCareer != null) {
        // Never over something the student opened on purpose, such as a notification.
        if (!uiState.preferences.tutorialCompleted && uiState.activeCareer != null && pendingDeepLink == null && !focusState.isActive && tour.step == null) {
            showSettings = false
            selectedTab = 0
            tour.step = TourStep.WELCOME
        }
    }

    CompositionLocalProvider(LocalValutaMiHaptics provides hapticsController, LocalTour provides tour) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(visuals.screenWashBrush)
        ) {
            Scaffold(
                // During the tour a screen reader must find only the tour.
                modifier = if (tour.step != null) Modifier.clearAndSetSemantics {} else Modifier,
                containerColor = Color.Transparent,
                contentColor = MaterialTheme.colorScheme.onBackground,
                snackbarHost = { if (!showSettings) SnackbarHost(snackbarHostState) },
                bottomBar = {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        if (focusState.isActive && !focusState.isFullScreen) {
                            LiveFocusMiniBar(
                                focusState = focusState,
                                subjectName = focusSubjectName,
                                onTogglePause = {
                                    hapticsController.trigger(HapticStyle.CLICK)
                                    vm.toggleFocusPause(context)
                                },
                                onExpand = {
                                    hapticsController.trigger(HapticStyle.CLICK)
                                    vm.setFocusFullScreen(true)
                                },
                                onStop = {
                                    hapticsController.trigger(HapticStyle.WARNING)
                                    vm.stopFocusSession(context)
                                }
                            )
                        }
                        HorizontalDivider(color = visuals.cardBorderColor, thickness = 1.dp)
                        NavigationBar(
                            modifier = Modifier.fillMaxWidth(),
                            containerColor = if (visuals.isDark) MaterialTheme.colorScheme.surface else Color.White,
                            tonalElevation = 0.dp
                        ) {
                            tabs.forEachIndexed { index, tab ->
                                val isSelected = selectedTab == index
                                val tourTab = listOf(null, TourTarget.TAB_AGENDA, TourTarget.TAB_SUBJECTS, TourTarget.TAB_ANALYSIS, TourTarget.TAB_STUDY)[index]
                                NavigationBarItem(
                                    modifier = if (tourTab == null) Modifier else Modifier.tourTarget(tourTab),
                                    selected = isSelected,
                                    onClick = {
                                        if (selectedTab != index) {
                                            hapticsController.trigger(HapticStyle.TICK)
                                            selectedTab = index
                                        }
                                    },
                                    icon = { Icon(tab.icon, contentDescription = tab.label) },
                                    label = {
                                        Text(
                                            text = tab.label,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    colors = if (isEditorial) {
                                        NavigationBarItemDefaults.colors(
                                            selectedIconColor = if (visuals.isDark) Color(0xFFFDE68A) else visuals.inkPillColor,
                                            selectedTextColor = if (visuals.isDark) Color(0xFFFDE68A) else visuals.inkPillColor,
                                            indicatorColor = if (visuals.isDark) Color(0xFF282E42) else visuals.highlightMarkerColor.copy(alpha = 0.72f),
                                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    } else {
                                        NavigationBarItemDefaults.colors(
                                            selectedIconColor = Color.White,
                                            selectedTextColor = if (visuals.isDark) Color(0xFF93C5FD) else visuals.bentoBlueColor,
                                            indicatorColor = visuals.bentoBlueColor,
                                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    },
                                    alwaysShowLabel = true
                                )
                            }
                        }
                    }
                }
            ) { padding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding)
                ) {
                    AnimatedContent(
                        targetState = selectedTab,
                        transitionSpec = {
                            val forward = targetState > initialState
                            val enterOffset: (Int) -> Int = { w -> if (forward) w / 8 else -w / 8 }
                            val exitOffset: (Int) -> Int = { w -> if (forward) -w / 10 else w / 10 }
                            (fadeIn(tween(240, easing = FastOutSlowInEasing)) +
                                slideInHorizontally(tween(260, easing = FastOutSlowInEasing), enterOffset)) togetherWith
                                (fadeOut(tween(160)) +
                                    slideOutHorizontally(tween(200, easing = FastOutSlowInEasing), exitOffset))
                        },
                        label = "tabTransition"
                    ) { tabIndex ->
                        when (tabIndex) {
                            0 -> HomeDashboardScreen(
                                uiState = uiState,
                                vm = vm,
                                onNavigateTab = {
                                    hapticsController.trigger(HapticStyle.TICK)
                                    selectedTab = it
                                },
                                onOpenSettings = {
                                    hapticsController.trigger(HapticStyle.CLICK)
                                    showSettings = true
                                }
                            )
                            1 -> UnifiedCalendarScreen(
                                uiState = uiState,
                                vm = vm,
                                deepLinkOpenEventId = deepLinkOpenEventId,
                                deepLinkGradeConvEventId = deepLinkGradeConvEventId,
                                onConsumeDeepLink = {
                                    deepLinkOpenEventId = null
                                    deepLinkGradeConvEventId = null
                                }
                            )
                            2 -> CareerSubjectsScreen(
                                activity = activity,
                                uiState = uiState,
                                vm = vm
                            )
                            3 -> AnalyticsAndSimulatorsScreen(
                                activity = activity,
                                uiState = uiState,
                                vm = vm
                            )
                            4 -> StudyAndProfileScreen(
                                activity = activity,
                                uiState = uiState,
                                vm = vm,
                                onOpenSettings = {
                                    hapticsController.trigger(HapticStyle.CLICK)
                                    showSettings = true
                                }
                            )
                        }
                    }
                }
            }

            // Dedicated full-screen Settings overlay with smooth directional slide transition
            AnimatedVisibility(
                visible = showSettings,
                enter = slideInHorizontally(tween(280, easing = FastOutSlowInEasing)) { it / 2 } + fadeIn(tween(220)),
                exit = slideOutHorizontally(tween(220, easing = FastOutSlowInEasing)) { it / 2 } + fadeOut(tween(160))
            ) {
                SettingsScreen(
                    activity = activity,
                    uiState = uiState,
                    vm = vm,
                    onBack = { showSettings = false },
                    onStartTour = {
                        showSettings = false
                        selectedTab = 0
                        tour.step = TourStep.WELCOME
                    }
                )
            }

            // Settings cover the scaffold: without their own host, every message would be hidden behind them.
            if (showSettings) {
                SnackbarHost(snackbarHostState, Modifier.align(Alignment.BottomCenter).navigationBarsPadding())
            }

            val activeRingtoneLabel = remember(
                uiState.preferences.timerRingtonePreset,
                uiState.preferences.customTimerRingtoneName
            ) {
                if (uiState.preferences.timerRingtonePreset == com.valutami.app.data.local.entities.TimerRingtonePreset.FILE_PERSONALE_PRO &&
                    uiState.preferences.customTimerRingtoneName.isNotBlank()
                ) {
                    uiState.preferences.customTimerRingtoneName
                } else {
                    uiState.preferences.timerRingtonePreset.labelIt
                }
            }

            FullScreenFocusOverlay(
                focusState = focusState,
                subjectName = focusSubjectName,
                linkedTodo = focusLinkedTodo,
                onToggleSubtask = { todo, idx -> vm.toggleTodoSubtask(todo, idx) },
                onTogglePause = { vm.toggleFocusPause(context) },
                onEarlyBreak = { vm.startEarlyBreak(context) },
                onComplete = { vm.completeFocusNow(context) },
                onMinimize = { vm.setFocusFullScreen(false) },
                onStop = { vm.stopFocusSession(context) },
                activity = activity,
                focusShieldEnabled = uiState.preferences.focusAppLockEnabled,
                timerSoundEnabled = uiState.preferences.timerSoundEnabled,
                onToggleTimerSound = { vm.setTimerSoundEnabled(!uiState.preferences.timerSoundEnabled) },
                ringtoneLabel = activeRingtoneLabel
            )

            if (!showSettings) AppTourOverlay(tour, onTab = { selectedTab = it }, onFinish = { vm.setTutorialCompleted() })

            CelebrationOverlay(
                event = celebrationEvent,
                onDismiss = { vm.consumeCelebration() }
            )
        }
    }
}
