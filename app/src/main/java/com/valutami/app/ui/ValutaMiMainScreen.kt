package com.valutami.app.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.valutami.app.ui.screens.AnalyticsAndSimulatorsScreen
import com.valutami.app.ui.screens.CareerSubjectsScreen
import com.valutami.app.ui.screens.HomeDashboardScreen
import com.valutami.app.ui.screens.StudyAndProfileScreen
import com.valutami.app.ui.screens.UnifiedCalendarScreen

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
            NavTab("Calendario", Icons.Default.CalendarMonth),
            NavTab("Carriera", Icons.Default.MenuBook),
            NavTab("Rendimento", Icons.Default.Analytics),
            NavTab("Studio", Icons.Default.Timer)
        )
    }
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    val snackbarHostState = remember { SnackbarHostState() }
    val toastMessage by vm.toastMessage.collectAsStateWithLifecycle()

    LaunchedEffect(toastMessage) {
        toastMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            vm.consumeMessage()
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            NavigationBar {
                tabs.forEachIndexed { index, tab ->
                    NavigationBarItem(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        icon = { Icon(tab.icon, contentDescription = tab.label) },
                        label = { Text(tab.label, maxLines = 1) }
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
            when (selectedTab) {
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
