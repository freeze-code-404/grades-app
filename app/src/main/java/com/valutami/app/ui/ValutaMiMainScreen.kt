package com.valutami.app.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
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
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.valutami.app.data.local.entities.DesignStyle
import com.valutami.app.ui.components.CelebrationOverlay
import com.valutami.app.ui.components.FullScreenFocusOverlay
import com.valutami.app.ui.components.LiveFocusMiniBar
import com.valutami.app.ui.screens.AnalyticsAndSimulatorsScreen
import com.valutami.app.ui.screens.CareerSubjectsScreen
import com.valutami.app.ui.screens.HomeDashboardScreen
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
    uiState: ValutaMiUiState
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
    val snackbarHostState = remember { SnackbarHostState() }
    val toastMessage by vm.toastMessage.collectAsStateWithLifecycle()
    val celebrationEvent by vm.celebrationEvent.collectAsStateWithLifecycle()
    val focusState by vm.focusState.collectAsStateWithLifecycle()
    val visuals = LocalValutaMiVisuals.current
    val haptic = LocalHapticFeedback.current
    val context = LocalContext.current

    val isEditorial = visuals.designStyle == DesignStyle.ELLIE_EDITORIAL
    val focusSubjectName = remember(focusState.subjectId, uiState.subjects) {
        uiState.subjects.firstOrNull { it.id == focusState.subjectId }?.name
    }
    val focusLinkedTodo = remember(focusState.linkedTodoId, uiState.todos) {
        uiState.todos.firstOrNull { it.id == focusState.linkedTodoId }
    }

    LaunchedEffect(toastMessage) {
        toastMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            vm.consumeMessage()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(visuals.screenWashBrush)
    ) {
        Scaffold(
            containerColor = Color.Transparent,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                Column(modifier = Modifier.fillMaxWidth()) {
                    if (focusState.isActive && !focusState.isFullScreen) {
                        LiveFocusMiniBar(
                            focusState = focusState,
                            subjectName = focusSubjectName,
                            onTogglePause = { vm.toggleFocusPause(context) },
                            onExpand = { vm.setFocusFullScreen(true) },
                            onStop = { vm.stopFocusSession(context) }
                        )
                    }
                    if (isEditorial) {
                        HorizontalDivider(color = visuals.cardBorderColor, thickness = 1.dp)
                    }
                    NavigationBar(
                        containerColor = if (isEditorial) MaterialTheme.colorScheme.surface else Color.White.copy(alpha = if (visuals.isDark) 0.0f else 0.98f).let {
                            if (visuals.isDark) MaterialTheme.colorScheme.surface else Color.White
                        },
                        tonalElevation = if (isEditorial) 0.dp else 3.dp
                    ) {
                        tabs.forEachIndexed { index, tab ->
                            val isSelected = selectedTab == index
                            NavigationBarItem(
                                selected = isSelected,
                                onClick = {
                                    if (selectedTab != index) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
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
                                        selectedIconColor = visuals.inkPillColor,
                                        selectedTextColor = visuals.inkPillColor,
                                        indicatorColor = visuals.highlightMarkerColor.copy(alpha = 0.65f),
                                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                } else {
                                    NavigationBarItemDefaults.colors(
                                        selectedIconColor = Color.White,
                                        selectedTextColor = visuals.bentoBlueColor,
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
                        (fadeIn(tween(220)) + slideInVertically(tween(220)) { it / 28 }) togetherWith fadeOut(tween(150))
                    },
                    label = "tabTransition"
                ) { tabIndex ->
                    when (tabIndex) {
                        0 -> HomeDashboardScreen(
                            uiState = uiState,
                            vm = vm,
                            onNavigateTab = { selectedTab = it }
                        )
                        1 -> UnifiedCalendarScreen(
                            uiState = uiState,
                            vm = vm
                        )
                        2 -> CareerSubjectsScreen(
                            uiState = uiState,
                            vm = vm
                        )
                        3 -> AnalyticsAndSimulatorsScreen(
                            uiState = uiState,
                            vm = vm
                        )
                        4 -> StudyAndProfileScreen(
                            activity = activity,
                            uiState = uiState,
                            vm = vm
                        )
                    }
                }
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
            onStop = { vm.stopFocusSession(context) }
        )

        CelebrationOverlay(
            event = celebrationEvent,
            onDismiss = { vm.consumeCelebration() }
        )
    }
}
