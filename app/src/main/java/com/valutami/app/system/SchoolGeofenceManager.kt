package com.valutami.app.system

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.provider.Settings
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import androidx.core.os.CancellationSignal
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.valutami.app.ValutaMiApplication
import com.valutami.app.data.local.ValutaMiDao
import com.valutami.app.domain.geofence.DndFilterValues
import com.valutami.app.domain.geofence.GeofenceStatusKind
import com.valutami.app.domain.geofence.SchoolGeofencePolicy
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import com.valutami.app.domain.timetable.TimetableLogic
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume

data class SchoolGeofenceCheckResult(
    val isAtSchool: Boolean,
    val distanceMeters: Double?,
    val dndApplied: Boolean,
    val dndRestored: Boolean = false,
    val previousDndFilter: Int = DndFilterValues.UNSET,
    val statusKind: GeofenceStatusKind = GeofenceStatusKind.NOT_CONFIGURED,
    val message: String
)

object SchoolGeofenceManager {
    private const val GEOFENCE_NOTIF_ID = 9450
    private const val FRESH_CACHE_MAX_AGE_MS = 15 * 60_000L
    private const val ACTIVE_CACHE_SHORT_CIRCUIT_MS = 60_000L
    private const val ACTIVE_CACHE_MAX_ACCURACY_M = 100f

    private val evaluationMutex = Mutex()

    fun distanceMeters(lat1: Double, lng1: Double, lat2: Double, lng2: Double): Double =
        SchoolGeofencePolicy.distanceMeters(lat1, lng1, lat2, lng2)

    fun hasLocationPermission(context: Context): Boolean {
        val fine = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    fun hasBackgroundLocationPermission(context: Context): Boolean {
        if (!hasLocationPermission(context)) return false
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return true
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_BACKGROUND_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun openAppLocationSettings(context: Context) {
        val appIntent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.parse("package:${context.packageName}")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (runCatching { context.startActivity(appIntent) }.isSuccess) return
        runCatching {
            context.startActivity(
                Intent(Settings.ACTION_SETTINGS).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
            )
        }
    }

    fun hasDndPermission(context: Context): Boolean {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return false
        return nm.isNotificationPolicyAccessGranted
    }

    fun getCurrentInterruptionFilter(context: Context): Int {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            ?: return DndFilterValues.UNKNOWN
        return runCatching { nm.currentInterruptionFilter }.getOrDefault(DndFilterValues.UNKNOWN)
    }

    fun openDndPermissionSettings(context: Context) {
        val intent = Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    private fun locationAgeMs(location: Location): Long {
        val elapsedNanos = runCatching { location.elapsedRealtimeNanos }.getOrDefault(0L)
        if (elapsedNanos > 0L) {
            return ((SystemClock.elapsedRealtimeNanos() - elapsedNanos) / 1_000_000L).coerceAtLeast(0L)
        }
        val wallDelta = System.currentTimeMillis() - location.time
        return if (location.time > 0L && wallDelta >= 0L) wallDelta else Long.MAX_VALUE
    }

    @SuppressLint("MissingPermission")
    private fun findBestCachedLocation(context: Context, maxAgeMs: Long): Location? {
        if (!hasLocationPermission(context)) return null
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null
        if (!LocationManagerCompat.isLocationEnabled(lm)) return null
        val providers = listOf(
            LocationManager.GPS_PROVIDER,
            LocationManager.NETWORK_PROVIDER,
            LocationManager.PASSIVE_PROVIDER
        )
        val valid = providers.mapNotNull { provider ->
            val loc = try {
                lm.getLastKnownLocation(provider)
            } catch (_: SecurityException) {
                null
            } catch (_: IllegalArgumentException) {
                null
            }
            loc?.takeIf { SchoolGeofencePolicy.isValidCoordinate(it.latitude, it.longitude) }
        }
        if (valid.isEmpty()) return null
        val fresh = valid.filter { locationAgeMs(it) <= maxAgeMs }
        if (fresh.isEmpty()) return null
        return fresh.minByOrNull { loc ->
            val acc = if (loc.hasAccuracy() && loc.accuracy.isFinite() && loc.accuracy > 0f) loc.accuracy else 999f
            acc
        }
    }

    fun captureCurrentLocation(context: Context): Pair<Double, Double>? {
        val best = findBestCachedLocation(context, FRESH_CACHE_MAX_AGE_MS) ?: return null
        return best.latitude to best.longitude
    }

    @SuppressLint("MissingPermission")
    suspend fun requestFreshLocation(context: Context, timeoutMs: Long = 6_000L): Pair<Double, Double>? {
        if (!hasLocationPermission(context)) return null
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null
        if (!LocationManagerCompat.isLocationEnabled(lm)) return null

        val cached = findBestCachedLocation(context, ACTIVE_CACHE_SHORT_CIRCUIT_MS)
        if (cached != null &&
            locationAgeMs(cached) <= ACTIVE_CACHE_SHORT_CIRCUIT_MS &&
            (!cached.hasAccuracy() || cached.accuracy <= ACTIVE_CACHE_MAX_ACCURACY_M)
        ) {
            return cached.latitude to cached.longitude
        }

        val providers = buildList {
            if (runCatching { lm.isProviderEnabled(LocationManager.GPS_PROVIDER) }.getOrDefault(false)) {
                add(LocationManager.GPS_PROVIDER)
            }
            if (runCatching { lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER) }.getOrDefault(false)) {
                add(LocationManager.NETWORK_PROVIDER)
            }
        }

        for ((idx, provider) in providers.withIndex()) {
            val perProviderTimeout = if (idx == 0 && providers.size > 1) {
                minOf(timeoutMs, 4_000L)
            } else {
                timeoutMs
            }
            val activeFix = withTimeoutOrNull(perProviderTimeout) {
                suspendCancellableCoroutine<Location?> { cont ->
                    val signal = CancellationSignal()
                    cont.invokeOnCancellation { signal.cancel() }
                    try {
                        LocationManagerCompat.getCurrentLocation(
                            lm,
                            provider,
                            signal,
                            ContextCompat.getMainExecutor(context)
                        ) { loc ->
                            if (cont.isActive) {
                                cont.resume(loc)
                            }
                        }
                    } catch (_: SecurityException) {
                        if (cont.isActive) cont.resume(null)
                    } catch (_: IllegalArgumentException) {
                        if (cont.isActive) cont.resume(null)
                    }
                }
            }
            if (activeFix != null && SchoolGeofencePolicy.isValidCoordinate(activeFix.latitude, activeFix.longitude)) {
                return activeFix.latitude to activeFix.longitude
            }
        }

        return captureCurrentLocation(context)
    }

    suspend fun buildTodayScheduleSummary(dao: ValutaMiDao, careerId: String?, weekAReferenceMonday: Long): String {
        if (careerId.isNullOrBlank()) return ""
        val subjectMap = dao.getSubjectsForCareer(careerId).associateBy { it.id }
        return TimetableLogic
            .lessonsOn(LocalDate.now(), dao.getTimetableForCareer(careerId), weekAReferenceMonday)
            .take(4)
            .joinToString(" • ") { slot ->
                val hh = slot.startMinuteOfDay / 60
                val mm = slot.startMinuteOfDay % 60
                val name = subjectMap[slot.subjectId]?.shortCode ?: "Lez"
                String.format(Locale.ITALY, "%02d:%02d %s", hh, mm, name)
            }
    }

    suspend fun evaluateAndApply(
        context: Context,
        schoolName: String,
        schoolLat: Double?,
        schoolLng: Double?,
        radiusMeters: Int,
        autoSilent: Boolean,
        wasAtSchool: Boolean,
        savedPreviousDndFilter: Int,
        todayScheduleSummary: String,
        forceSimulateArrival: Boolean = false,
        forceExit: Boolean = false,
        disableAutoSilentOnly: Boolean = false,
        locationOverride: Pair<Double, Double>? = null,
        isSchoolTime: Boolean = true,
        persistState: suspend (isAtSchool: Boolean, previousDndFilter: Int) -> Unit
    ): SchoolGeofenceCheckResult = evaluationMutex.withLock {
        val appContext = context.applicationContext
        val hasCoords = SchoolGeofencePolicy.isValidCoordinate(schoolLat, schoolLng)

        val distance: Double? = when {
            forceSimulateArrival || forceExit || disableAutoSilentOnly -> null
            !hasCoords -> null
            locationOverride != null -> SchoolGeofencePolicy.distanceMeters(
                locationOverride.first,
                locationOverride.second,
                schoolLat!!,
                schoolLng!!
            )
            else -> requestFreshLocation(appContext)?.let { (curLat, curLng) ->
                SchoolGeofencePolicy.distanceMeters(curLat, curLng, schoolLat!!, schoolLng!!)
            }
        }

        val hasDndPerm = hasDndPermission(appContext)
        val currentFilter = if (hasDndPerm) getCurrentInterruptionFilter(appContext) else DndFilterValues.UNKNOWN

        val decision = SchoolGeofencePolicy.evaluateTransition(
            wasAtSchool = wasAtSchool,
            distanceMeters = distance,
            radiusMeters = radiusMeters,
            autoSilentEnabled = autoSilent,
            hasDndPermission = hasDndPerm,
            currentInterruptionFilter = currentFilter,
            savedPreviousDndFilter = savedPreviousDndFilter,
            forceSimulateArrival = forceSimulateArrival,
            forceExit = forceExit,
            disableAutoSilentOnly = disableAutoSilentOnly,
            isSchoolTime = isSchoolTime
        )

        // Zero-Data-Loss DND invariant: persist next state & previous DND filter BEFORE calling setInterruptionFilter.
        persistState(decision.nextIsAtSchool, decision.nextSavedPreviousDndFilter)

        var dndApplied = false
        var dndRestored = false
        var effectiveSavedFilter = decision.nextSavedPreviousDndFilter

        val filterToApply = decision.newDndFilterToApply
        if (filterToApply != null) {
            val nm = appContext.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            val applied = nm != null && try {
                nm.setInterruptionFilter(filterToApply)
                true
            } catch (_: SecurityException) {
                false
            } catch (_: RuntimeException) {
                false
            }
            if (applied) {
                dndApplied = decision.dndActivatedNow
                dndRestored = decision.dndRestoredNow
            } else if (decision.dndActivatedNow) {
                // Roll back saved filter if Android refused DND activation so UI state stays truthful.
                effectiveSavedFilter = DndFilterValues.UNSET
                persistState(decision.nextIsAtSchool, DndFilterValues.UNSET)
            } else if (decision.dndRestoredNow && savedPreviousDndFilter in DndFilterValues.VALID_FILTERS) {
                // Keep saved filter so a subsequent exit/check can retry restoration.
                effectiveSavedFilter = savedPreviousDndFilter
                persistState(decision.nextIsAtSchool, savedPreviousDndFilter)
            }
        }

        if (decision.shouldNotifyArrival) {
            val body = buildString {
                if (todayScheduleSummary.isNotBlank()) append(todayScheduleSummary)
                else append("Nessuna lezione in orario oggi.")
                if (dndApplied) append(" • Non Disturbare attivo")
            }
            SmartNotificationScheduler.showNotification(
                context = appContext,
                channelId = SmartNotificationScheduler.CHANNEL_EVENTS,
                id = GEOFENCE_NOTIF_ID,
                title = "Sei a $schoolName: orario di oggi",
                body = body,
                navTab = 1
            )
        }

        val restoredLabel = SchoolGeofencePolicy.filterLabelIt(savedPreviousDndFilter)
        val message = when {
            forceExit -> when {
                dndRestored -> "Uscito da $schoolName. Ripristinato: $restoredLabel."
                wasAtSchool -> "Uscito dalla modalità scuola."
                else -> "Modalità scuola disattivata."
            }
            disableAutoSilentOnly -> when {
                dndRestored -> "Auto-silenzioso disattivato. Ripristinato: $restoredLabel."
                else -> "Auto-silenzioso disattivato."
            }
            decision.statusKind == GeofenceStatusKind.LOCATION_UNAVAILABLE -> when {
                !hasCoords -> "Imposta prima le coordinate della scuola (o usa 'Simula arrivo')."
                !hasLocationPermission(appContext) -> "Permesso posizione necessario per verificare la distanza."
                else -> "Posizione GPS temporaneamente non disponibile: stato precedente mantenuto."
            }
            decision.statusKind == GeofenceStatusKind.ENTERED -> when {
                forceSimulateArrival && dndApplied -> "Modalità scuola simulata e Non Disturbare attivo (salvato: ${SchoolGeofencePolicy.filterLabelIt(effectiveSavedFilter)})."
                forceSimulateArrival -> if (autoSilent && !hasDndPerm) "Modalità scuola simulata! Concedi permesso Non Disturbare per il silenzioso automatico." else "Modalità scuola simulata! Notifica orario inviata."
                dndApplied -> "Sei a $schoolName (${distance?.toInt() ?: 0}m): Non Disturbare attivo!"
                else -> "Sei a $schoolName (${distance?.toInt() ?: 0}m)!"
            }
            decision.statusKind == GeofenceStatusKind.STILL_INSIDE -> when {
                dndApplied && distance != null -> "A scuola (${distance.toInt()}m): Non Disturbare attivato."
                dndApplied -> "Modalità scuola attiva: Non Disturbare attivato (salvato: ${SchoolGeofencePolicy.filterLabelIt(effectiveSavedFilter)})."
                distance != null -> "Ancora dentro $schoolName (${distance.toInt()}m)."
                else -> "Modalità scuola attiva."
            }
            decision.statusKind == GeofenceStatusKind.EXITED -> when {
                !isSchoolTime && dndRestored -> "Lezioni finite. Ripristinato: $restoredLabel."
                dndRestored -> "Sei uscito da $schoolName (${distance?.toInt() ?: 0}m). Ripristinato: $restoredLabel."
                else -> "Fuori raggio: ${distance?.toInt() ?: 0}m da $schoolName."
            }
            !isSchoolTime && distance != null && distance <= radiusMeters ->
                "Sei vicino a $schoolName, ma adesso non hai lezione: il telefono resta com'è."
            else -> if (distance != null) {
                "Fuori raggio: ${distance.toInt()}m da $schoolName (soglia ${radiusMeters}m)."
            } else {
                "Fuori dalla scuola."
            }
        }

        SchoolGeofenceCheckResult(
            isAtSchool = decision.nextIsAtSchool,
            distanceMeters = distance,
            dndApplied = dndApplied,
            dndRestored = dndRestored,
            previousDndFilter = effectiveSavedFilter,
            statusKind = decision.statusKind,
            message = message
        )
    }

    fun restorePreviousRingerIfNeeded(
        context: Context,
        wasAtSchool: Boolean,
        savedPreviousDndFilter: Int
    ): Boolean {
        if (savedPreviousDndFilter !in DndFilterValues.VALID_FILTERS) return false
        if (!hasDndPermission(context)) return false
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return false
        val target = savedPreviousDndFilter
        return try {
            nm.setInterruptionFilter(target)
            true
        } catch (_: SecurityException) {
            false
        } catch (_: RuntimeException) {
            false
        }
    }
}

object SchoolGeofenceScheduler {
    private const val WORK_NAME = "valutami_school_geofence"

    fun sync(context: Context, enabled: Boolean, hasValidCoords: Boolean) {
        val wm = WorkManager.getInstance(context.applicationContext)
        if (enabled && hasValidCoords && SchoolGeofenceManager.hasBackgroundLocationPermission(context)) {
            val request = PeriodicWorkRequestBuilder<SchoolGeofenceWorker>(15, TimeUnit.MINUTES)
                .build()
            wm.enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.UPDATE,
                request
            )
        } else {
            wm.cancelUniqueWork(WORK_NAME)
        }
    }
}

class SchoolGeofenceWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? ValutaMiApplication ?: return Result.success()
        val prefs = app.preferencesRepository.preferences.first()
        if (!prefs.schoolGeofenceEnabled) return Result.success()
        if (!SchoolGeofencePolicy.isValidCoordinate(prefs.schoolLat, prefs.schoolLng)) return Result.success()
        if (!SchoolGeofenceManager.hasLocationPermission(applicationContext)) return Result.success()
        if (!SchoolGeofenceManager.hasBackgroundLocationPermission(applicationContext)) return Result.success()

        val dao = app.database.dao()
        val summary = SchoolGeofenceManager.buildTodayScheduleSummary(dao, prefs.activeCareerId, prefs.weekAReferenceMondayEpochDay)
        val slots = prefs.activeCareerId?.let { dao.getTimetableForCareer(it) }.orEmpty()
        try {
            SchoolGeofenceManager.evaluateAndApply(
                context = applicationContext,
                schoolName = prefs.schoolName,
                schoolLat = prefs.schoolLat,
                schoolLng = prefs.schoolLng,
                radiusMeters = prefs.schoolRadiusMeters,
                autoSilent = prefs.autoSilentAtSchool,
                wasAtSchool = prefs.isAtSchoolActive,
                savedPreviousDndFilter = prefs.schoolPreviousDndFilter,
                todayScheduleSummary = summary,
                isSchoolTime = TimetableLogic.isSchoolTime(LocalDateTime.now(), slots, prefs.weekAReferenceMondayEpochDay),
                persistState = { isAtSchool, prevDnd ->
                    app.preferencesRepository.updateSchoolGeofenceState(isAtSchool, prevDnd)
                }
            )
        } catch (_: SecurityException) {
            // Permission revoked mid-run; exit cleanly without retrying aggressively.
        }
        return Result.success()
    }
}
