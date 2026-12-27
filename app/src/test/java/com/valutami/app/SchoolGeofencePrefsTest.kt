package com.valutami.app.data.local

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.valutami.app.system.SchoolGeofenceManager
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class SchoolGeofencePrefsTest {

    private lateinit var context: Context
    private lateinit var repo: UserPreferencesRepository

    @Before
    fun setUp() = runTest {
        context = ApplicationProvider.getApplicationContext()
        repo = UserPreferencesRepository(context)
        repo.clearPersonalAndAccountData()
    }

    @Test
    fun radiusRangeAllowsFiftyAndClampsAboveFiveHundred() = runTest {
        repo.updateSchoolGeofenceConfig(
            enabled = true,
            schoolName = "Liceo Volta",
            lat = 45.4642,
            lng = 9.1900,
            radiusMeters = 50,
            autoSilent = true
        )
        assertEquals(50, repo.preferences.first().schoolRadiusMeters)

        repo.updateSchoolGeofenceConfig(
            enabled = true,
            schoolName = "Liceo Volta",
            lat = 45.4642,
            lng = 9.1900,
            radiusMeters = 10,
            autoSilent = true
        )
        assertEquals(50, repo.preferences.first().schoolRadiusMeters)

        repo.updateSchoolGeofenceConfig(
            enabled = true,
            schoolName = "Liceo Volta",
            lat = 45.4642,
            lng = 9.1900,
            radiusMeters = 900,
            autoSilent = true
        )
        assertEquals(500, repo.preferences.first().schoolRadiusMeters)
    }

    @Test
    fun invalidCoordinatePairIsDroppedAtomically() = runTest {
        repo.updateSchoolGeofenceConfig(true, "Scuola", 45.46, 9.19, 150, true)
        assertEquals(45.46, repo.preferences.first().schoolLat!!, 0.0001)
        assertEquals(9.19, repo.preferences.first().schoolLng!!, 0.0001)

        // One valid, one out-of-range -> both removed so half-coords never exist
        repo.updateSchoolGeofenceConfig(true, "Scuola", 45.46, 185.0, 150, true)
        assertNull(repo.preferences.first().schoolLat)
        assertNull(repo.preferences.first().schoolLng)

        // NaN rejected
        repo.updateSchoolGeofenceConfig(true, "Scuola", Double.NaN, 9.19, 150, true)
        assertNull(repo.preferences.first().schoolLat)
        assertNull(repo.preferences.first().schoolLng)
    }

    @Test
    fun updateSchoolGeofenceStatePersistsOnlyInLocalPrivatePrefs() = runTest {
        repo.updateSchoolGeofenceConfig(true, "Scuola Test", 41.9028, 12.4964, 200, true)
        repo.updateSchoolGeofenceState(isAtSchool = true, previousDndFilter = 4)

        val prefs = repo.preferences.first()
        assertTrue(prefs.isAtSchoolActive)
        assertEquals(4, prefs.schoolPreviousDndFilter)

        val localXml = context.getSharedPreferences("valutami_local_private_prefs", Context.MODE_PRIVATE)
        assertTrue(localXml.getBoolean("is_at_school_active", false))
        assertEquals(4, localXml.getInt("school_previous_dnd_filter", -1))

        val dataStoreFile = File(context.filesDir, "datastore/valutami_prefs.preferences_pb")
        if (dataStoreFile.exists()) {
            val rawText = dataStoreFile.readBytes().toString(Charsets.ISO_8859_1)
            assertFalse(rawText.contains("school_lat"))
            assertFalse(rawText.contains("school_lng"))
            assertFalse(rawText.contains("school_previous_dnd_filter"))
            assertFalse(rawText.contains("is_at_school_active"))
        }
    }

    @Test
    fun captureCurrentLocationFailsSafelyWhenPermissionsDenied() {
        assertFalse(SchoolGeofenceManager.hasLocationPermission(context))
        assertFalse(SchoolGeofenceManager.hasBackgroundLocationPermission(context))
        assertNull(SchoolGeofenceManager.captureCurrentLocation(context))
    }

    @Test
    fun restorePreviousRingerDoesNotClobberManualDndWhenSavedFilterUnset() {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
        val shadowNm = org.robolectric.Shadows.shadowOf(nm)
        shadowNm.setNotificationPolicyAccessGranted(true)
        nm.setInterruptionFilter(android.app.NotificationManager.INTERRUPTION_FILTER_NONE)

        val restored = SchoolGeofenceManager.restorePreviousRingerIfNeeded(
            context = context,
            wasAtSchool = true,
            savedPreviousDndFilter = com.valutami.app.domain.geofence.DndFilterValues.UNSET
        )
        assertFalse(restored)
        assertEquals(android.app.NotificationManager.INTERRUPTION_FILTER_NONE, nm.currentInterruptionFilter)
    }

    @Test
    fun captureCurrentLocationRejectsStaleCachedFixOlderThanFifteenMinutes() {
        val app = context as Application
        org.robolectric.Shadows.shadowOf(app).grantPermissions(android.Manifest.permission.ACCESS_FINE_LOCATION)
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as android.location.LocationManager
        val shadowLm = org.robolectric.Shadows.shadowOf(lm)
        shadowLm.setProviderEnabled(android.location.LocationManager.GPS_PROVIDER, true)
        val staleLoc = android.location.Location(android.location.LocationManager.GPS_PROVIDER).apply {
            latitude = 45.4642
            longitude = 9.1900
            accuracy = 10f
            time = System.currentTimeMillis() - (60 * 60_000L) // 1 hour old
            elapsedRealtimeNanos = android.os.SystemClock.elapsedRealtimeNanos() - (60 * 60_000_000_000L)
        }
        shadowLm.setLastKnownLocation(android.location.LocationManager.GPS_PROVIDER, staleLoc)
        assertNull(SchoolGeofenceManager.captureCurrentLocation(context))
    }
}
