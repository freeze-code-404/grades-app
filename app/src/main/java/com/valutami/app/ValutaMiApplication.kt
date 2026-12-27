package com.valutami.app

import android.app.Application
import com.valutami.app.data.ValutaMiRepository
import com.valutami.app.data.local.UserPreferencesRepository
import com.valutami.app.data.local.ValutaMiDatabase
import com.valutami.app.data.sync.FirebaseSyncManager
import com.valutami.app.domain.geofence.SchoolGeofencePolicy
import com.valutami.app.system.ExactAlarmScheduler
import com.valutami.app.system.FileShareHelper
import com.valutami.app.system.PhoneCalendarSync
import com.valutami.app.system.SchoolGeofenceScheduler
import com.valutami.app.system.SmartNotificationScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class ValutaMiApplication : Application() {
    val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val database by lazy { ValutaMiDatabase.getInstance(this) }
    val preferencesRepository by lazy { UserPreferencesRepository(this) }
    val repository by lazy { ValutaMiRepository(this, database.dao(), preferencesRepository, database) }
    val syncManager by lazy { FirebaseSyncManager(this, database.dao(), preferencesRepository) { repository.onRemoteChanges() } }

    override fun onCreate() {
        super.onCreate()
        SmartNotificationScheduler.ensureChannels(this)
        applicationScope.launch {
            FileShareHelper.deleteExports(this@ValutaMiApplication, olderThanMillis = 24 * 60 * 60 * 1000L)
            val prefs = preferencesRepository.preferences.first()
            SmartNotificationScheduler.scheduleDailyDigest(
                this@ValutaMiApplication,
                prefs.notificationsEnabled,
                prefs.eveningDigestMinutes
            )
            runCatching {
                ExactAlarmScheduler.rescheduleAll(this@ValutaMiApplication, database.dao(), prefs)
            }
            runCatching {
                SchoolGeofenceScheduler.sync(
                    this@ValutaMiApplication,
                    prefs.schoolGeofenceEnabled,
                    SchoolGeofencePolicy.isValidCoordinate(prefs.schoolLat, prefs.schoolLng)
                )
            }
            PhoneCalendarSync.enqueue(this@ValutaMiApplication, preferencesRepository)
            syncManager.refreshAuthState(prefs.lastCloudSyncMillis)
        }
    }
}
