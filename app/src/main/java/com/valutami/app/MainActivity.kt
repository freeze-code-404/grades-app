package com.valutami.app

import android.os.Bundle
import android.os.SystemClock
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.valutami.app.system.BiometricLockManager
import com.valutami.app.ui.BiometricLockScreen
import com.valutami.app.ui.ValutaMiMainScreen
import com.valutami.app.ui.ValutaMiViewModel
import com.valutami.app.ui.onboarding.OnboardingScreen
import com.valutami.app.ui.theme.ValutaMiTheme

private const val BACKGROUND_RELOCK_TIMEOUT_MS = 30_000L

class MainActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val app = application as ValutaMiApplication
            val vm: ValutaMiViewModel = viewModel(
                factory = ValutaMiViewModel.Factory(app.repository, app.syncManager)
            )
            val uiState by vm.uiState.collectAsStateWithLifecycle()
            var isUnlocked by remember { mutableStateOf(false) }
            var authError by remember { mutableStateOf<String?>(null) }
            var backgroundedAtElapsedMillis by remember { mutableStateOf<Long?>(null) }

            val needsLock = uiState.preferences.biometricLockEnabled &&
                !isUnlocked &&
                BiometricLockManager.canAuthenticate(this)

            LaunchedEffect(needsLock) {
                if (needsLock) {
                    BiometricLockManager.authenticate(
                        activity = this@MainActivity,
                        onSuccess = {
                            authError = null
                            isUnlocked = true
                        },
                        onError = { msg -> authError = msg }
                    )
                }
            }

            val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
            val latestBiometricLockEnabled by rememberUpdatedState(uiState.preferences.biometricLockEnabled)
            val latestIsUnlocked by rememberUpdatedState(isUnlocked)
            androidx.compose.runtime.DisposableEffect(
                lifecycleOwner,
                uiState.preferences.schoolGeofenceEnabled,
                uiState.preferences.schoolLat,
                uiState.preferences.schoolLng
            ) {
                val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
                    when (event) {
                        androidx.lifecycle.Lifecycle.Event.ON_STOP -> {
                            if (latestIsUnlocked && backgroundedAtElapsedMillis == null) {
                                backgroundedAtElapsedMillis = SystemClock.elapsedRealtime()
                            }
                        }
                        androidx.lifecycle.Lifecycle.Event.ON_START -> {
                            val bgAt = backgroundedAtElapsedMillis
                            if (bgAt != null) {
                                val elapsed = SystemClock.elapsedRealtime() - bgAt
                                backgroundedAtElapsedMillis = null
                                if (latestBiometricLockEnabled && elapsed > BACKGROUND_RELOCK_TIMEOUT_MS) {
                                    isUnlocked = false
                                    authError = null
                                }
                            }
                        }
                        androidx.lifecycle.Lifecycle.Event.ON_RESUME -> {
                            if (uiState.preferences.schoolGeofenceEnabled &&
                                uiState.preferences.schoolLat != null &&
                                uiState.preferences.schoolLng != null &&
                                com.valutami.app.system.SchoolGeofenceManager.hasLocationPermission(this@MainActivity)
                            ) {
                                vm.evaluateOrSimulateSchoolArrival(this@MainActivity, simulateArrival = false)
                            }
                        }
                        else -> Unit
                    }
                }
                lifecycleOwner.lifecycle.addObserver(observer)
                onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
            }

            ValutaMiTheme(
                themeMode = uiState.preferences.themeMode,
                dynamicColor = uiState.preferences.dynamicColorEnabled,
                gradientPreset = uiState.preferences.gradientPreset,
                fontPreset = uiState.preferences.fontPreset,
                designStyle = uiState.preferences.designStyle
            ) {
                when {
                    !uiState.isPrefsLoaded -> Unit
                    needsLock -> BiometricLockScreen(
                        errorMessage = authError,
                        onRetry = {
                            authError = null
                            BiometricLockManager.authenticate(
                                activity = this@MainActivity,
                                onSuccess = { isUnlocked = true },
                                onError = { msg -> authError = msg }
                            )
                        }
                    )
                    !uiState.preferences.onboardingCompleted && uiState.careers.isEmpty() -> {
                        OnboardingScreen(
                            onCompleteSetup = { name, type, yearLabel, periodNames, subjectTemplates ->
                                vm.createCareerFromOnboarding(name, type, yearLabel, periodNames, subjectTemplates)
                            },
                            onLoadDemoData = { vm.loadDemoData() }
                        )
                    }
                    else -> {
                        ValutaMiMainScreen(
                            activity = this@MainActivity,
                            vm = vm,
                            uiState = uiState
                        )
                    }
                }
            }
        }
    }
}
