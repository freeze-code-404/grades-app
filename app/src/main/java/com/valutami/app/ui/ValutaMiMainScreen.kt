package com.valutami.app.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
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
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.valutami.app.ui.components.CelebrationOverlay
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
    val visuals = LocalValutaMiVisuals.current
    val haptic = LocalHapticFeedback.current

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
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                    tonalElevation = 3.dp
                ) {
                    tabs.forEachIndexed { index, tab ->
                        NavigationBarItem(
                            selected = selectedTab == index,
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
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            alwaysShowLabel = true
                        )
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

        CelebrationOverlay(
            event = celebrationEvent,
            onDismiss = { vm.consumeCelebration() }
        )
    }
}
