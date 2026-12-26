package com.valutami.app.system

import android.annotation.SuppressLint
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.provider.Settings
import androidx.core.content.ContextCompat
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

data class SchoolGeofenceCheckResult(
    val isAtSchool: Boolean,
    val distanceMeters: Double?,
    val dndApplied: Boolean,
    val message: String
)

object SchoolGeofenceManager {
    private const val EARTH_RADIUS_METERS = 6_371_000.0
    private const val GEOFENCE_NOTIF_ID = 9450

    fun distanceMeters(lat1: Double, lng1: Double, lat2: Double, lng2: Double): Double {
        val dLat = Math.toRadians(lat2 - lat1)
        val dLng = Math.toRadians(lng2 - lng1)
        val rLat1 = Math.toRadians(lat1)
        val rLat2 = Math.toRadians(lat2)
        val a = sin(dLat / 2).pow(2) + cos(rLat1) * cos(rLat2) * sin(dLng / 2).pow(2)
        val c = 2 * asin(sqrt(a.coerceIn(0.0, 1.0)))
        return EARTH_RADIUS_METERS * c
    }

    fun hasLocationPermission(context: Context): Boolean {
        val fine = ContextCompat.checkSelfPermission(context, android.Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(context, android.Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    fun hasDndPermission(context: Context): Boolean {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        return nm.isNotificationPolicyAccessGranted
    }

    fun openDndPermissionSettings(context: Context) {
        val intent = Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    @SuppressLint("MissingPermission")
    fun captureCurrentLocation(context: Context): Pair<Double, Double>? {
        if (!hasLocationPermission(context)) return null
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null
        val providers = listOf(
            LocationManager.GPS_PROVIDER,
            LocationManager.NETWORK_PROVIDER,
            LocationManager.PASSIVE_PROVIDER
        )
        var best: Location? = null
        providers.forEach { provider ->
            val loc = runCatching { lm.getLastKnownLocation(provider) }.getOrNull() ?: return@forEach
            if (best == null || loc.accuracy < best!!.accuracy) {
                best = loc
            }
        }
        return best?.let { it.latitude to it.longitude }
    }

    fun checkAndApplySchoolStatus(
        context: Context,
        schoolName: String,
        schoolLat: Double?,
        schoolLng: Double?,
        radiusMeters: Int,
        autoSilent: Boolean,
        todayScheduleSummary: String,
        forceSimulateArrival: Boolean = false
    ): SchoolGeofenceCheckResult {
        val distance = if (!forceSimulateArrival && schoolLat != null && schoolLng != null) {
            captureCurrentLocation(context)?.let { (curLat, curLng) ->
                distanceMeters(curLat, curLng, schoolLat, schoolLng)
            }
        } else null

        val inside = forceSimulateArrival || (distance != null && distance <= radiusMeters.toDouble())
        var dndApplied = false

        if (inside) {
            if (autoSilent && hasDndPermission(context)) {
                val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                runCatching {
                    nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_PRIORITY)
                    dndApplied = true
                }
            }
            val body = buildString {
                if (todayScheduleSummary.isNotBlank()) append(todayScheduleSummary)
                else append("Nessuna lezione in orario oggi.")
                if (dndApplied) append(" • Suoneria silenziosa attiva")
            }
            SmartNotificationScheduler.showNotification(
                context = context,
                channelId = SmartNotificationScheduler.CHANNEL_EVENTS,
                id = GEOFENCE_NOTIF_ID,
                title = "Sei a $schoolName: orario di oggi",
                body = body
            )
            val msg = if (forceSimulateArrival) {
                if (dndApplied) "Modalità scuola simulata e silenzioso attivato." else "Modalità scuola simulata! Notifica orario inviata."
            } else {
                "Sei vicino a $schoolName (${distance?.toInt() ?: 0}m)!"
            }
            return SchoolGeofenceCheckResult(true, distance, dndApplied, msg)
        } else {
            restoreNormalRinger(context)
            val msg = when {
                schoolLat == null || schoolLng == null -> "Salva prima la posizione GPS della scuola (o usa la simulazione)."
                distance == null -> "Posizione attuale non disponibile. Verifica i permessi GPS."
                else -> "Fuori raggio: ${distance.toInt()}m da $schoolName (soglia ${radiusMeters}m)."
            }
            return SchoolGeofenceCheckResult(false, distance, false, msg)
        }
    }

    fun restoreNormalRinger(context: Context): Boolean {
        if (!hasDndPermission(context)) return false
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        return runCatching {
            nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_ALL)
            true
        }.getOrDefault(false)
    }
}
