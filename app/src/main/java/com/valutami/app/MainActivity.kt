package com.valutami.app

import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.view.WindowManager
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
import com.valutami.app.domain.geofence.SchoolGeofencePolicy
import com.valutami.app.system.BiometricLockManager
import com.valutami.app.system.SchoolGeofenceManager
import com.valutami.app.system.SmartNotificationScheduler
import com.valutami.app.system.ValutaMiDeepLinks
import com.valutami.app.ui.BiometricLockScreen
import com.valutami.app.ui.ValutaMiMainScreen
import com.valutami.app.ui.ValutaMiViewModel
import com.valutami.app.ui.onboarding.OnboardingScreen
import com.valutami.app.ui.theme.ValutaMiTheme
import kotlinx.coroutines.flow.MutableStateFlow

private const val BACKGROUND_RELOCK_TIMEOUT_MS = 30_000L
private const val RESUME_GEOFENCE_THROTTLE_MS = 10_000L

data class PendingDeepLink(
    val navTab: Int? = null,
    val openEventId: String? = null,
    val openGradeConvEventId: String? = null,
    val openFocus: Boolean = false,
    val careerId: String? = null
)

internal fun extractDeepLink(intent: Intent?): PendingDeepLink? {
    if (intent == null) return null
    val navTab = if (intent.hasExtra(ValutaMiDeepLinks.EXTRA_NAV_TAB)) {
        intent.getIntExtra(ValutaMiDeepLinks.EXTRA_NAV_TAB, 0).coerceIn(0, 4)
    } else {
        null
    }
    val openEventId = intent.getStringExtra(ValutaMiDeepLinks.EXTRA_OPEN_EVENT_ID)?.takeIf { it.isNotBlank() }
    val openGradeConvEventId = intent.getStringExtra(ValutaMiDeepLinks.EXTRA_OPEN_GRADE_CONV_EVENT_ID)?.takeIf { it.isNotBlank() }
    val openFocus = intent.getBooleanExtra(ValutaMiDeepLinks.EXTRA_OPEN_FOCUS, false)
    val careerId = intent.getStringExtra(ValutaMiDeepLinks.EXTRA_CAREER_ID)?.takeIf { it.isNotBlank() }

    if (navTab == null && openEventId == null && openGradeConvEventId == null && !openFocus && careerId == null) {
        return null
    }
    return PendingDeepLink(
        navTab = navTab,
        openEventId = openEventId,
        openGradeConvEventId = openGradeConvEventId,
        openFocus = openFocus,
        careerId = careerId
    )
}

class MainActivity : FragmentActivity() {
    private val pendingDeepLinkFlow = MutableStateFlow<PendingDeepLink?>(null)

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        extractDeepLink(intent)?.let { pendingDeepLinkFlow.value = it }
        SmartNotificationScheduler.clearForActionUri(this, intent.data)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) {
            pendingDeepLinkFlow.value = extractDeepLink(intent)
            SmartNotificationScheduler.clearForActionUri(this, intent?.data)
        }
        enableEdgeToEdge()
        setContent {
            val app = application as ValutaMiApplication
            val vm: ValutaMiViewModel = viewModel(
                factory = ValutaMiViewModel.Factory(app.repository, app.syncManager)
            )
            val uiState by vm.uiState.collectAsStateWithLifecycle()
            val pendingDeepLink by pendingDeepLinkFlow.collectAsStateWithLifecycle()
            var isUnlocked by remember { mutableStateOf(false) }
            var authError by remember { mutableStateOf<String?>(null) }
            var backgroundedAtElapsedMillis by remember { mutableStateOf<Long?>(null) }
            var lastResumeGeofenceCheckElapsed by remember { mutableStateOf<Long?>(null) }

            val needsLock = uiState.preferences.biometricLockEnabled &&
                !isUnlocked &&
                BiometricLockManager.canAuthenticate(this)

            LaunchedEffect(uiState.preferences.biometricLockEnabled) {
                // A locked app must not show grades in the recent-apps preview.
                val locked = uiState.preferences.biometricLockEnabled
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    setRecentsScreenshotEnabled(!locked)
                } else if (locked) {
                    // Older phones offer only this, which blocks screenshots too.
                    window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                }
            }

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
            val latestPrefs by rememberUpdatedState(uiState.preferences)
            val latestIsUnlocked by rememberUpdatedState(isUnlocked)
            androidx.compose.runtime.DisposableEffect(lifecycleOwner) {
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
                                if (latestPrefs.biometricLockEnabled && elapsed > BACKGROUND_RELOCK_TIMEOUT_MS) {
                                    isUnlocked = false
                                    authError = null
                                }
                            }
                        }
                        androidx.lifecycle.Lifecycle.Event.ON_RESUME -> {
                            val prefs = latestPrefs
                            if (prefs.schoolGeofenceEnabled &&
                                SchoolGeofencePolicy.isValidCoordinate(prefs.schoolLat, prefs.schoolLng) &&
                                SchoolGeofenceManager.hasLocationPermission(this@MainActivity)
                            ) {
                                val now = SystemClock.elapsedRealtime()
                                val last = lastResumeGeofenceCheckElapsed
                                if (last == null || now - last >= RESUME_GEOFENCE_THROTTLE_MS) {
                                    lastResumeGeofenceCheckElapsed = now
                                    vm.evaluateOrSimulateSchoolArrival(
                                        context = this@MainActivity,
                                        simulateArrival = false,
                                        notifyOnlyOnTransition = true
                                    )
                                }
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
                            onCompleteSetup = { draft, periods, subjects ->
                                vm.createCareerFromOnboarding(draft.name, draft.type, draft.year, periods, subjects, draft.tier, draft.target)
                            },
                            onLoadDemoData = { vm.loadDemoData() },
                            onRestoreBackup = { vm.restoreBackup(it) }
                        )
                    }
                    else -> {
                        ValutaMiMainScreen(
                            activity = this@MainActivity,
                            vm = vm,
                            uiState = uiState,
                            pendingDeepLink = pendingDeepLink,
                            onDeepLinkConsumed = { pendingDeepLinkFlow.value = null }
                        )
                    }
                }
            }
        }
    }
}
