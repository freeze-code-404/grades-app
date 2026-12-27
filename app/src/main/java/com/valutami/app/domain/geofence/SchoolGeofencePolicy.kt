package com.valutami.app.domain.geofence

import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Mirrors Android NotificationManager interruption filter constants so geofence transition logic
 * remains pure Kotlin and fully unit-testable on the JVM without Robolectric.
 */
object DndFilterValues {
    const val UNSET = -1
    const val UNKNOWN = 0
    const val ALL = 1       // NotificationManager.INTERRUPTION_FILTER_ALL
    const val PRIORITY = 2  // NotificationManager.INTERRUPTION_FILTER_PRIORITY
    const val NONE = 3      // NotificationManager.INTERRUPTION_FILTER_NONE
    const val ALARMS = 4    // NotificationManager.INTERRUPTION_FILTER_ALARMS
    val VALID_FILTERS = ALL..ALARMS
}

enum class GeofenceStatusKind {
    ENTERED,
    STILL_INSIDE,
    EXITED,
    STILL_OUTSIDE,
    LOCATION_UNAVAILABLE,
    NOT_CONFIGURED
}

data class GeofenceTransitionDecision(
    val nextIsAtSchool: Boolean,
    val shouldNotifyArrival: Boolean,
    val newDndFilterToApply: Int?,
    val nextSavedPreviousDndFilter: Int,
    val dndActivatedNow: Boolean,
    val dndRestoredNow: Boolean,
    val statusKind: GeofenceStatusKind
)

object SchoolGeofencePolicy {
    const val MIN_RADIUS_METERS = 50
    const val MAX_RADIUS_METERS = 500
    const val EARTH_RADIUS_METERS = 6_371_000.0

    fun isValidCoordinate(lat: Double?, lng: Double?): Boolean =
        lat != null &&
            lng != null &&
            lat.isFinite() &&
            lng.isFinite() &&
            lat in -90.0..90.0 &&
            lng in -180.0..180.0

    fun distanceMeters(lat1: Double, lng1: Double, lat2: Double, lng2: Double): Double {
        if (!isValidCoordinate(lat1, lng1) || !isValidCoordinate(lat2, lng2)) {
            return Double.NaN
        }
        val dLat = Math.toRadians(lat2 - lat1)
        val dLng = Math.toRadians(lng2 - lng1)
        val rLat1 = Math.toRadians(lat1)
        val rLat2 = Math.toRadians(lat2)
        val a = sin(dLat / 2).pow(2) + cos(rLat1) * cos(rLat2) * sin(dLng / 2).pow(2)
        val c = 2 * asin(sqrt(a.coerceIn(0.0, 1.0)))
        return EARTH_RADIUS_METERS * c
    }

    /**
     * Hysteresis margin added to the exit threshold once already inside school so GPS jitter
     * around the perimeter does not cause repeated enter/exit oscillation or notification spam.
     */
    fun computeExitHysteresisMeters(radiusMeters: Int): Double =
        (radiusMeters.coerceIn(MIN_RADIUS_METERS, MAX_RADIUS_METERS) * 0.2).coerceIn(25.0, 75.0)

    fun normalizeFilterForRestore(savedFilter: Int): Int =
        if (savedFilter in DndFilterValues.VALID_FILTERS) savedFilter else DndFilterValues.ALL

    fun filterLabelIt(filter: Int): String = when (filter) {
        DndFilterValues.ALL -> "Normale (tutti)"
        DndFilterValues.PRIORITY -> "Solo priorità"
        DndFilterValues.NONE -> "Silenzio totale"
        DndFilterValues.ALARMS -> "Solo sveglie"
        else -> "Normale"
    }

    fun evaluateTransition(
        wasAtSchool: Boolean,
        distanceMeters: Double?,
        radiusMeters: Int,
        autoSilentEnabled: Boolean,
        hasDndPermission: Boolean,
        currentInterruptionFilter: Int,
        savedPreviousDndFilter: Int,
        forceSimulateArrival: Boolean = false,
        forceExit: Boolean = false,
        disableAutoSilentOnly: Boolean = false,
        isSchoolTime: Boolean = true
    ): GeofenceTransitionDecision {
        val hasSavedFilter = savedPreviousDndFilter in DndFilterValues.VALID_FILTERS
        // If the student changed Do Not Disturb by hand meanwhile, their choice wins over ours.
        val stillOurs = currentInterruptionFilter == DndFilterValues.PRIORITY ||
            currentInterruptionFilter !in DndFilterValues.VALID_FILTERS

        if (forceExit) {
            val applyRestore = hasSavedFilter && hasDndPermission
            val target = if (applyRestore && stillOurs) savedPreviousDndFilter else null
            val nextSaved = if (hasSavedFilter && !hasDndPermission) {
                savedPreviousDndFilter
            } else {
                DndFilterValues.UNSET
            }
            return GeofenceTransitionDecision(
                nextIsAtSchool = false,
                shouldNotifyArrival = false,
                newDndFilterToApply = target,
                nextSavedPreviousDndFilter = nextSaved,
                dndActivatedNow = false,
                dndRestoredNow = target != null,
                statusKind = if (wasAtSchool) GeofenceStatusKind.EXITED else GeofenceStatusKind.STILL_OUTSIDE
            )
        }

        if (disableAutoSilentOnly) {
            val applyRestore = hasSavedFilter && hasDndPermission
            val target = if (applyRestore && stillOurs) savedPreviousDndFilter else null
            val nextSaved = if (hasSavedFilter && !hasDndPermission) {
                savedPreviousDndFilter
            } else {
                DndFilterValues.UNSET
            }
            return GeofenceTransitionDecision(
                nextIsAtSchool = wasAtSchool,
                shouldNotifyArrival = false,
                newDndFilterToApply = target,
                nextSavedPreviousDndFilter = nextSaved,
                dndActivatedNow = false,
                dndRestoredNow = target != null,
                statusKind = if (wasAtSchool) GeofenceStatusKind.STILL_INSIDE else GeofenceStatusKind.STILL_OUTSIDE
            )
        }

        if ((distanceMeters == null || !distanceMeters.isFinite() || distanceMeters < 0.0) && !forceSimulateArrival) {
            return GeofenceTransitionDecision(
                nextIsAtSchool = wasAtSchool,
                shouldNotifyArrival = false,
                newDndFilterToApply = null,
                nextSavedPreviousDndFilter = savedPreviousDndFilter,
                dndActivatedNow = false,
                dndRestoredNow = false,
                statusKind = GeofenceStatusKind.LOCATION_UNAVAILABLE
            )
        }

        val safeRadius = radiusMeters.coerceIn(MIN_RADIUS_METERS, MAX_RADIUS_METERS)
        val threshold = if (wasAtSchool) {
            safeRadius.toDouble() + computeExitHysteresisMeters(safeRadius)
        } else {
            safeRadius.toDouble()
        }
        // Living next to school must not silence evenings and Sundays.
        val isInside = forceSimulateArrival || (isSchoolTime && distanceMeters != null && distanceMeters <= threshold)

        if (isInside) {
            val enteredNow = !wasAtSchool
            val shouldActivateDnd = autoSilentEnabled && hasDndPermission && !hasSavedFilter
            return if (shouldActivateDnd) {
                val previousToSave = currentInterruptionFilter
                    .takeIf { it in DndFilterValues.VALID_FILTERS }
                    ?: DndFilterValues.ALL
                GeofenceTransitionDecision(
                    nextIsAtSchool = true,
                    shouldNotifyArrival = enteredNow,
                    newDndFilterToApply = DndFilterValues.PRIORITY,
                    nextSavedPreviousDndFilter = previousToSave,
                    dndActivatedNow = true,
                    dndRestoredNow = false,
                    statusKind = if (enteredNow) GeofenceStatusKind.ENTERED else GeofenceStatusKind.STILL_INSIDE
                )
            } else {
                GeofenceTransitionDecision(
                    nextIsAtSchool = true,
                    shouldNotifyArrival = enteredNow,
                    newDndFilterToApply = null,
                    nextSavedPreviousDndFilter = savedPreviousDndFilter,
                    dndActivatedNow = false,
                    dndRestoredNow = false,
                    statusKind = if (enteredNow) GeofenceStatusKind.ENTERED else GeofenceStatusKind.STILL_INSIDE
                )
            }
        }

        // Outside threshold
        return if (wasAtSchool || hasSavedFilter) {
            val applyRestore = hasSavedFilter && hasDndPermission
            val target = if (applyRestore && stillOurs) savedPreviousDndFilter else null
            val nextSaved = if (hasSavedFilter && !hasDndPermission) {
                savedPreviousDndFilter
            } else {
                DndFilterValues.UNSET
            }
            GeofenceTransitionDecision(
                nextIsAtSchool = false,
                shouldNotifyArrival = false,
                newDndFilterToApply = target,
                nextSavedPreviousDndFilter = nextSaved,
                dndActivatedNow = false,
                dndRestoredNow = target != null,
                statusKind = if (wasAtSchool) GeofenceStatusKind.EXITED else GeofenceStatusKind.STILL_OUTSIDE
            )
        } else {
            // Already outside with no saved filter: never clobber the user's manual DND
            GeofenceTransitionDecision(
                nextIsAtSchool = false,
                shouldNotifyArrival = false,
                newDndFilterToApply = null,
                nextSavedPreviousDndFilter = DndFilterValues.UNSET,
                dndActivatedNow = false,
                dndRestoredNow = false,
                statusKind = GeofenceStatusKind.STILL_OUTSIDE
            )
        }
    }
}
