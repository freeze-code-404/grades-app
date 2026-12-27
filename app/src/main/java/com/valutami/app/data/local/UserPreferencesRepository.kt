package com.valutami.app.data.local

import android.content.Context
import android.content.SharedPreferences
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.valutami.app.data.local.entities.AppIconVariant
import com.valutami.app.data.local.entities.DesignStyle
import com.valutami.app.data.local.entities.FontPreset
import com.valutami.app.data.local.entities.GradientPreset
import com.valutami.app.data.local.entities.ThemeMode
import com.valutami.app.data.local.entities.TimerRingtonePreset
import com.valutami.app.domain.geofence.SchoolGeofencePolicy
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

private val Context.valutaMiDataStore: DataStore<Preferences> by preferencesDataStore(name = "valutami_prefs")
private const val LOCAL_PRIVATE_PREFS_NAME = "valutami_local_private_prefs"

data class UserPreferences(
    val activeCareerId: String? = null,
    val onboardingCompleted: Boolean = false,
    val tutorialCompleted: Boolean = false,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColorEnabled: Boolean = false,
    val gradientPreset: GradientPreset = GradientPreset.INDACO_ACCADEMICO,
    val fontPreset: FontPreset = FontPreset.MODERNO_GEOMETRICO,
    val designStyle: DesignStyle = DesignStyle.ELLIE_EDITORIAL,
    val isPremiumUnlocked: Boolean = false,
    val selectedAppIcon: AppIconVariant = AppIconVariant.CLASSICA,
    val celebrationsEnabled: Boolean = true,
    val biometricLockEnabled: Boolean = false,
    val protectSensitiveActions: Boolean = true,
    val weekAReferenceMondayEpochDay: Long = LocalDate.now()
        .with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).toEpochDay(),
    val notificationsEnabled: Boolean = true,
    val advanceWarningDaysCsv: String = "1,3",
    val defaultEventRemindersCsv: String = "60,1440",
    val eveningDigestMinutes: Int = 20 * 60,
    val postEventPromptEnabled: Boolean = true,
    val urgentCallAlertsEnabled: Boolean = true,
    val systemCalendarSyncEnabled: Boolean = false,
    val pomodoroFocusMinutes: Int = 25,
    val pomodoroBreakMinutes: Int = 5,
    val timerSoundEnabled: Boolean = true,
    val timerRingtonePreset: TimerRingtonePreset = TimerRingtonePreset.CAMPANA_ZEN,
    val customTimerRingtoneUri: String? = null,
    val customTimerRingtoneName: String = "",
    val focusAppLockEnabled: Boolean = false,
    val schoolGeofenceEnabled: Boolean = false,
    val schoolName: String = "La mia scuola",
    val schoolLat: Double? = null,
    val schoolLng: Double? = null,
    val schoolRadiusMeters: Int = 200,
    val autoSilentAtSchool: Boolean = true,
    val isAtSchoolActive: Boolean = false,
    val schoolPreviousDndFilter: Int = -1,
    val hapticsEnabled: Boolean = true,
    val hapticIntensity: Int = 1,
    val timerVibrationEnabled: Boolean = true,
    val widgetThemeStyle: String = "AUTO", // AUTO, EDITORIAL, BENTO
    val widgetCompactMode: Boolean = false,
    val googleDriveBackupUri: String? = null,
    val googleDriveAccountHint: String = "",
    val autoGoogleDriveBackup: Boolean = false,
    val lastGoogleDriveBackupMillis: Long = 0L,
    val aiEnabled: Boolean = false,
    val aiProvider: String = "GEMINI", // GEMINI or OPENAI_COMPAT
    val aiModel: String = "gemini-2.5-flash",
    val aiBaseUrl: String = "",
    val lastCloudSyncMillis: Long = 0L,
    val lastPulledRemoteUpdatedAt: Long = 0L
)

class UserPreferencesRepository(private val context: Context) {
    private object Keys {
        val ACTIVE_CAREER_ID = stringPreferencesKey("active_career_id")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val TUTORIAL_COMPLETED = booleanPreferencesKey("tutorial_completed")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
        val GRADIENT_PRESET = stringPreferencesKey("gradient_preset")
        val FONT_PRESET = stringPreferencesKey("font_preset")
        val DESIGN_STYLE = stringPreferencesKey("design_style")
        val PREMIUM_UNLOCKED = booleanPreferencesKey("premium_unlocked")
        val SELECTED_APP_ICON = stringPreferencesKey("selected_app_icon")
        val CELEBRATIONS_ENABLED = booleanPreferencesKey("celebrations_enabled")
        val BIOMETRIC_LOCK = booleanPreferencesKey("biometric_lock")
        val PROTECT_SENSITIVE = booleanPreferencesKey("protect_sensitive_actions")
        val WEEK_A_MONDAY = longPreferencesKey("week_a_monday")
        val NOTIFICATIONS_ENABLED = booleanPreferencesKey("notifications_enabled")
        val ADVANCE_WARNING_DAYS = stringPreferencesKey("advance_warning_days")
        val DEFAULT_EVENT_REMINDERS = stringPreferencesKey("default_event_reminders_csv")
        val EVENING_DIGEST_MIN = intPreferencesKey("evening_digest_minutes")
        val POST_EVENT_PROMPT = booleanPreferencesKey("post_event_prompt")
        val URGENT_CALL_ALERTS = booleanPreferencesKey("urgent_call_alerts_enabled")
        val SYSTEM_CALENDAR_SYNC = booleanPreferencesKey("system_calendar_sync")
        val POMODORO_FOCUS = intPreferencesKey("pomodoro_focus_minutes")
        val POMODORO_BREAK = intPreferencesKey("pomodoro_break_minutes")
        val TIMER_SOUND_ENABLED = booleanPreferencesKey("timer_sound_enabled")
        val TIMER_RINGTONE_PRESET = stringPreferencesKey("timer_ringtone_preset")
        val CUSTOM_TIMER_RINGTONE_URI = stringPreferencesKey("custom_timer_ringtone_uri")
        val CUSTOM_TIMER_RINGTONE_NAME = stringPreferencesKey("custom_timer_ringtone_name")
        val FOCUS_APP_LOCK = booleanPreferencesKey("focus_app_lock_enabled")
        val SCHOOL_GEOFENCE_ENABLED = booleanPreferencesKey("school_geofence_enabled")
        val SCHOOL_NAME = stringPreferencesKey("school_name")
        val SCHOOL_LAT = doublePreferencesKey("school_lat")
        val SCHOOL_LNG = doublePreferencesKey("school_lng")
        val SCHOOL_RADIUS_METERS = intPreferencesKey("school_radius_meters")
        val AUTO_SILENT_AT_SCHOOL = booleanPreferencesKey("auto_silent_at_school")
        val IS_AT_SCHOOL_ACTIVE = booleanPreferencesKey("is_at_school_active")
        val SCHOOL_PREV_DND = intPreferencesKey("school_previous_dnd_filter")
        val HAPTICS_ENABLED = booleanPreferencesKey("haptics_enabled")
        val HAPTIC_INTENSITY = intPreferencesKey("haptic_intensity")
        val TIMER_VIBRATION_ENABLED = booleanPreferencesKey("timer_vibration_enabled")
        val WIDGET_THEME_STYLE = stringPreferencesKey("widget_theme_style")
        val WIDGET_COMPACT_MODE = booleanPreferencesKey("widget_compact_mode")
        val GDRIVE_BACKUP_URI = stringPreferencesKey("google_drive_backup_uri")
        val GDRIVE_ACCOUNT_HINT = stringPreferencesKey("google_drive_account_hint")
        val AUTO_GDRIVE_BACKUP = booleanPreferencesKey("auto_google_drive_backup")
        val LAST_GDRIVE_BACKUP = longPreferencesKey("last_google_drive_backup_millis")
        val AI_ENABLED = booleanPreferencesKey("ai_enabled")
        val AI_PROVIDER = stringPreferencesKey("ai_provider")
        val AI_MODEL = stringPreferencesKey("ai_model")
        val AI_BASE_URL = stringPreferencesKey("ai_base_url")
        val LAST_CLOUD_SYNC = longPreferencesKey("last_cloud_sync")
        val LAST_PULLED_AT = longPreferencesKey("last_pulled_at")
    }

    private object LocalKeys {
        const val SCHOOL_NAME = "school_name"
        const val SCHOOL_LAT = "school_lat"
        const val SCHOOL_LNG = "school_lng"
        const val IS_AT_SCHOOL_ACTIVE = "is_at_school_active"
        const val SCHOOL_PREV_DND = "school_previous_dnd_filter"
    }

    private data class LocalPrivatePrefs(
        val schoolName: String = "La mia scuola",
        val schoolLat: Double? = null,
        val schoolLng: Double? = null,
        val isAtSchoolActive: Boolean = false,
        val schoolPreviousDndFilter: Int = -1
    )

    private val localPrefs: SharedPreferences =
        context.getSharedPreferences(LOCAL_PRIVATE_PREFS_NAME, Context.MODE_PRIVATE)
    private val localPrivatePrefsState = MutableStateFlow(readLocalPrivatePrefs())
    private val migrationMutex = Mutex()
    @Volatile
    private var legacySchoolMigrated = false

    private fun SharedPreferences.getFiniteDoubleOrNull(key: String): Double? {
        if (!contains(key)) return null
        return runCatching { java.lang.Double.longBitsToDouble(getLong(key, 0L)) }
            .getOrNull()
            ?.takeIf { it.isFinite() }
    }

    private fun readLocalPrivatePrefs(): LocalPrivatePrefs = LocalPrivatePrefs(
        schoolName = localPrefs.getString(LocalKeys.SCHOOL_NAME, "La mia scuola")
            ?.ifBlank { "La mia scuola" } ?: "La mia scuola",
        schoolLat = localPrefs.getFiniteDoubleOrNull(LocalKeys.SCHOOL_LAT),
        schoolLng = localPrefs.getFiniteDoubleOrNull(LocalKeys.SCHOOL_LNG),
        isAtSchoolActive = localPrefs.getBoolean(LocalKeys.IS_AT_SCHOOL_ACTIVE, false),
        schoolPreviousDndFilter = localPrefs.getInt(LocalKeys.SCHOOL_PREV_DND, -1)
    )

    private suspend fun migrateLegacySchoolPrefsIfNeeded() {
        if (legacySchoolMigrated) return
        migrationMutex.withLock {
            if (legacySchoolMigrated) return
            val snapshot = context.valutaMiDataStore.data.first()
            val hasLegacyKeys = snapshot.contains(Keys.SCHOOL_NAME) ||
                snapshot.contains(Keys.SCHOOL_LAT) ||
                snapshot.contains(Keys.SCHOOL_LNG) ||
                snapshot.contains(Keys.IS_AT_SCHOOL_ACTIVE) ||
                snapshot.contains(Keys.SCHOOL_PREV_DND)

            if (hasLegacyKeys) {
                val editor = localPrefs.edit()
                snapshot[Keys.SCHOOL_NAME]?.let { legacyName ->
                    if (!localPrefs.contains(LocalKeys.SCHOOL_NAME)) {
                        editor.putString(LocalKeys.SCHOOL_NAME, legacyName.ifBlank { "La mia scuola" })
                    }
                }
                snapshot[Keys.SCHOOL_LAT]?.takeIf { it.isFinite() }?.let { legacyLat ->
                    if (!localPrefs.contains(LocalKeys.SCHOOL_LAT)) {
                        editor.putLong(LocalKeys.SCHOOL_LAT, java.lang.Double.doubleToRawLongBits(legacyLat))
                    }
                }
                snapshot[Keys.SCHOOL_LNG]?.takeIf { it.isFinite() }?.let { legacyLng ->
                    if (!localPrefs.contains(LocalKeys.SCHOOL_LNG)) {
                        editor.putLong(LocalKeys.SCHOOL_LNG, java.lang.Double.doubleToRawLongBits(legacyLng))
                    }
                }
                snapshot[Keys.IS_AT_SCHOOL_ACTIVE]?.let { legacyAtSchool ->
                    if (!localPrefs.contains(LocalKeys.IS_AT_SCHOOL_ACTIVE)) {
                        editor.putBoolean(LocalKeys.IS_AT_SCHOOL_ACTIVE, legacyAtSchool)
                    }
                }
                snapshot[Keys.SCHOOL_PREV_DND]?.let { legacyPrevDnd ->
                    if (!localPrefs.contains(LocalKeys.SCHOOL_PREV_DND)) {
                        editor.putInt(LocalKeys.SCHOOL_PREV_DND, legacyPrevDnd)
                    }
                }
                // Persist locally first (Zero Data Loss) before removing legacy keys from cloud-backed DataStore.
                if (editor.commit()) {
                    localPrivatePrefsState.value = readLocalPrivatePrefs()
                    context.valutaMiDataStore.edit {
                        it.remove(Keys.SCHOOL_NAME)
                        it.remove(Keys.SCHOOL_LAT)
                        it.remove(Keys.SCHOOL_LNG)
                        it.remove(Keys.IS_AT_SCHOOL_ACTIVE)
                        it.remove(Keys.SCHOOL_PREV_DND)
                    }
                }
            } else {
                localPrivatePrefsState.value = readLocalPrivatePrefs()
            }
            legacySchoolMigrated = true
        }
    }

    val preferences: Flow<UserPreferences> = combine(
        context.valutaMiDataStore.data.onStart { migrateLegacySchoolPrefsIfNeeded() },
        localPrivatePrefsState
    ) { prefs, local ->
        val defaultMonday = LocalDate.now()
            .with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).toEpochDay()
        UserPreferences(
            activeCareerId = prefs[Keys.ACTIVE_CAREER_ID],
            onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
            tutorialCompleted = prefs[Keys.TUTORIAL_COMPLETED] ?: false,
            themeMode = prefs[Keys.THEME_MODE]?.let {
                runCatching { ThemeMode.valueOf(it) }.getOrNull()
            } ?: ThemeMode.SYSTEM,
            dynamicColorEnabled = prefs[Keys.DYNAMIC_COLOR] ?: false,
            gradientPreset = prefs[Keys.GRADIENT_PRESET]?.let {
                runCatching { GradientPreset.valueOf(it) }.getOrNull()
            } ?: GradientPreset.INDACO_ACCADEMICO,
            fontPreset = prefs[Keys.FONT_PRESET]?.let {
                runCatching { FontPreset.valueOf(it) }.getOrNull()
            } ?: FontPreset.MODERNO_GEOMETRICO,
            designStyle = prefs[Keys.DESIGN_STYLE]?.let {
                runCatching { DesignStyle.valueOf(it) }.getOrNull()
            } ?: DesignStyle.ELLIE_EDITORIAL,
            isPremiumUnlocked = prefs[Keys.PREMIUM_UNLOCKED] ?: false,
            selectedAppIcon = prefs[Keys.SELECTED_APP_ICON]?.let {
                runCatching { AppIconVariant.valueOf(it) }.getOrNull()
            } ?: AppIconVariant.CLASSICA,
            celebrationsEnabled = prefs[Keys.CELEBRATIONS_ENABLED] ?: true,
            biometricLockEnabled = prefs[Keys.BIOMETRIC_LOCK] ?: false,
            protectSensitiveActions = prefs[Keys.PROTECT_SENSITIVE] ?: true,
            weekAReferenceMondayEpochDay = prefs[Keys.WEEK_A_MONDAY] ?: defaultMonday,
            notificationsEnabled = prefs[Keys.NOTIFICATIONS_ENABLED] ?: true,
            advanceWarningDaysCsv = prefs[Keys.ADVANCE_WARNING_DAYS] ?: "1,3",
            defaultEventRemindersCsv = prefs[Keys.DEFAULT_EVENT_REMINDERS] ?: "60,1440",
            eveningDigestMinutes = prefs[Keys.EVENING_DIGEST_MIN] ?: (20 * 60),
            postEventPromptEnabled = prefs[Keys.POST_EVENT_PROMPT] ?: true,
            urgentCallAlertsEnabled = prefs[Keys.URGENT_CALL_ALERTS] ?: true,
            systemCalendarSyncEnabled = prefs[Keys.SYSTEM_CALENDAR_SYNC] ?: false,
            pomodoroFocusMinutes = prefs[Keys.POMODORO_FOCUS] ?: 25,
            pomodoroBreakMinutes = prefs[Keys.POMODORO_BREAK] ?: 5,
            timerSoundEnabled = prefs[Keys.TIMER_SOUND_ENABLED] ?: true,
            timerRingtonePreset = prefs[Keys.TIMER_RINGTONE_PRESET]?.let {
                runCatching { TimerRingtonePreset.valueOf(it) }.getOrNull()
            } ?: TimerRingtonePreset.CAMPANA_ZEN,
            customTimerRingtoneUri = prefs[Keys.CUSTOM_TIMER_RINGTONE_URI],
            customTimerRingtoneName = prefs[Keys.CUSTOM_TIMER_RINGTONE_NAME] ?: "",
            focusAppLockEnabled = prefs[Keys.FOCUS_APP_LOCK] ?: false,
            schoolGeofenceEnabled = prefs[Keys.SCHOOL_GEOFENCE_ENABLED] ?: false,
            schoolName = local.schoolName,
            schoolLat = local.schoolLat,
            schoolLng = local.schoolLng,
            schoolRadiusMeters = (prefs[Keys.SCHOOL_RADIUS_METERS] ?: 200).coerceIn(
                SchoolGeofencePolicy.MIN_RADIUS_METERS,
                SchoolGeofencePolicy.MAX_RADIUS_METERS
            ),
            autoSilentAtSchool = prefs[Keys.AUTO_SILENT_AT_SCHOOL] ?: true,
            isAtSchoolActive = local.isAtSchoolActive,
            schoolPreviousDndFilter = local.schoolPreviousDndFilter,
            hapticsEnabled = prefs[Keys.HAPTICS_ENABLED] ?: true,
            hapticIntensity = (prefs[Keys.HAPTIC_INTENSITY] ?: 1).coerceIn(0, 2),
            timerVibrationEnabled = prefs[Keys.TIMER_VIBRATION_ENABLED] ?: true,
            widgetThemeStyle = prefs[Keys.WIDGET_THEME_STYLE] ?: "AUTO",
            widgetCompactMode = prefs[Keys.WIDGET_COMPACT_MODE] ?: false,
            googleDriveBackupUri = prefs[Keys.GDRIVE_BACKUP_URI],
            googleDriveAccountHint = prefs[Keys.GDRIVE_ACCOUNT_HINT] ?: "",
            autoGoogleDriveBackup = prefs[Keys.AUTO_GDRIVE_BACKUP] ?: false,
            lastGoogleDriveBackupMillis = prefs[Keys.LAST_GDRIVE_BACKUP] ?: 0L,
            aiEnabled = prefs[Keys.AI_ENABLED] ?: false,
            aiProvider = prefs[Keys.AI_PROVIDER] ?: "GEMINI",
            aiModel = prefs[Keys.AI_MODEL] ?: "gemini-2.5-flash",
            aiBaseUrl = prefs[Keys.AI_BASE_URL] ?: "",
            lastCloudSyncMillis = prefs[Keys.LAST_CLOUD_SYNC] ?: 0L,
            lastPulledRemoteUpdatedAt = prefs[Keys.LAST_PULLED_AT] ?: 0L
        )
    }

    suspend fun setActiveCareerId(id: String) {
        context.valutaMiDataStore.edit { it[Keys.ACTIVE_CAREER_ID] = id }
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        context.valutaMiDataStore.edit { it[Keys.ONBOARDING_COMPLETED] = completed }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.valutaMiDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setDynamicColorEnabled(enabled: Boolean) {
        context.valutaMiDataStore.edit { it[Keys.DYNAMIC_COLOR] = enabled }
    }

    suspend fun setGradientPreset(preset: GradientPreset) {
        context.valutaMiDataStore.edit {
            it[Keys.GRADIENT_PRESET] = preset.name
            it[Keys.DYNAMIC_COLOR] = false
        }
    }

    suspend fun setFontPreset(preset: FontPreset) {
        context.valutaMiDataStore.edit { it[Keys.FONT_PRESET] = preset.name }
    }

    suspend fun setDesignStyle(style: DesignStyle) {
        context.valutaMiDataStore.edit { it[Keys.DESIGN_STYLE] = style.name }
    }

    suspend fun setPremiumUnlocked(unlocked: Boolean) {
        context.valutaMiDataStore.edit { it[Keys.PREMIUM_UNLOCKED] = unlocked }
    }

    suspend fun setSelectedAppIcon(variant: AppIconVariant) {
        context.valutaMiDataStore.edit { it[Keys.SELECTED_APP_ICON] = variant.name }
    }

    suspend fun setCelebrationsEnabled(enabled: Boolean) {
        context.valutaMiDataStore.edit { it[Keys.CELEBRATIONS_ENABLED] = enabled }
    }

    suspend fun setBiometricLockEnabled(enabled: Boolean) {
        context.valutaMiDataStore.edit { it[Keys.BIOMETRIC_LOCK] = enabled }
    }

    suspend fun setWeekAReferenceMonday(epochDay: Long) {
        context.valutaMiDataStore.edit { it[Keys.WEEK_A_MONDAY] = epochDay }
    }

    suspend fun updateNotificationSettings(
        enabled: Boolean,
        advanceDaysCsv: String,
        eveningMinutes: Int,
        postEventPrompt: Boolean
    ) {
        context.valutaMiDataStore.edit {
            it[Keys.NOTIFICATIONS_ENABLED] = enabled
            it[Keys.ADVANCE_WARNING_DAYS] = advanceDaysCsv
            it[Keys.EVENING_DIGEST_MIN] = eveningMinutes
            it[Keys.POST_EVENT_PROMPT] = postEventPrompt
        }
    }

    suspend fun setSystemCalendarSyncEnabled(enabled: Boolean) {
        context.valutaMiDataStore.edit { it[Keys.SYSTEM_CALENDAR_SYNC] = enabled }
    }

    suspend fun setPomodoroDurations(focusMinutes: Int, breakMinutes: Int) {
        context.valutaMiDataStore.edit {
            it[Keys.POMODORO_FOCUS] = focusMinutes.coerceIn(5, 120)
            it[Keys.POMODORO_BREAK] = breakMinutes.coerceIn(1, 30)
        }
    }

    suspend fun updateSchoolGeofenceConfig(
        enabled: Boolean,
        schoolName: String,
        lat: Double?,
        lng: Double?,
        radiusMeters: Int,
        autoSilent: Boolean
    ) {
        migrateLegacySchoolPrefsIfNeeded()
        val sanitizedName = schoolName.ifBlank { "La mia scuola" }
        val validPair = SchoolGeofencePolicy.isValidCoordinate(lat, lng)
        val safeLat = if (validPair) lat else null
        val safeLng = if (validPair) lng else null
        localPrefs.edit().apply {
            putString(LocalKeys.SCHOOL_NAME, sanitizedName)
            if (safeLat != null && safeLng != null) {
                putLong(LocalKeys.SCHOOL_LAT, java.lang.Double.doubleToRawLongBits(safeLat))
                putLong(LocalKeys.SCHOOL_LNG, java.lang.Double.doubleToRawLongBits(safeLng))
            } else {
                remove(LocalKeys.SCHOOL_LAT)
                remove(LocalKeys.SCHOOL_LNG)
            }
        }.apply()
        localPrivatePrefsState.value = readLocalPrivatePrefs()
        context.valutaMiDataStore.edit {
            it[Keys.SCHOOL_GEOFENCE_ENABLED] = enabled
            it[Keys.SCHOOL_RADIUS_METERS] = radiusMeters.coerceIn(
                SchoolGeofencePolicy.MIN_RADIUS_METERS,
                SchoolGeofencePolicy.MAX_RADIUS_METERS
            )
            it[Keys.AUTO_SILENT_AT_SCHOOL] = autoSilent
            it.remove(Keys.SCHOOL_NAME)
            it.remove(Keys.SCHOOL_LAT)
            it.remove(Keys.SCHOOL_LNG)
        }
    }

    suspend fun setAtSchoolActive(active: Boolean) {
        migrateLegacySchoolPrefsIfNeeded()
        localPrefs.edit().putBoolean(LocalKeys.IS_AT_SCHOOL_ACTIVE, active).apply()
        localPrivatePrefsState.value = readLocalPrivatePrefs()
        context.valutaMiDataStore.edit { it.remove(Keys.IS_AT_SCHOOL_ACTIVE) }
    }

    suspend fun updateSchoolGeofenceState(isAtSchool: Boolean, previousDndFilter: Int) {
        migrateLegacySchoolPrefsIfNeeded()
        localPrefs.edit()
            .putBoolean(LocalKeys.IS_AT_SCHOOL_ACTIVE, isAtSchool)
            .putInt(LocalKeys.SCHOOL_PREV_DND, previousDndFilter)
            .apply()
        localPrivatePrefsState.value = readLocalPrivatePrefs()
        context.valutaMiDataStore.edit {
            it.remove(Keys.IS_AT_SCHOOL_ACTIVE)
            it.remove(Keys.SCHOOL_PREV_DND)
        }
    }

    suspend fun setHapticsEnabled(enabled: Boolean) {
        context.valutaMiDataStore.edit { it[Keys.HAPTICS_ENABLED] = enabled }
    }

    suspend fun setHapticIntensity(intensity: Int) {
        context.valutaMiDataStore.edit { it[Keys.HAPTIC_INTENSITY] = intensity.coerceIn(0, 2) }
    }

    suspend fun setTimerVibrationEnabled(enabled: Boolean) {
        context.valutaMiDataStore.edit { it[Keys.TIMER_VIBRATION_ENABLED] = enabled }
    }

    suspend fun updateSyncTimestamps(lastSyncMillis: Long, lastPulledRemote: Long) {
        context.valutaMiDataStore.edit {
            it[Keys.LAST_CLOUD_SYNC] = lastSyncMillis
            it[Keys.LAST_PULLED_AT] = lastPulledRemote
        }
    }

    suspend fun setTutorialCompleted(completed: Boolean) {
        context.valutaMiDataStore.edit { it[Keys.TUTORIAL_COMPLETED] = completed }
    }

    suspend fun setProtectSensitiveActions(enabled: Boolean) {
        context.valutaMiDataStore.edit { it[Keys.PROTECT_SENSITIVE] = enabled }
    }

    suspend fun setDefaultEventRemindersCsv(csv: String) {
        context.valutaMiDataStore.edit { it[Keys.DEFAULT_EVENT_REMINDERS] = csv }
    }

    suspend fun setUrgentCallAlertsEnabled(enabled: Boolean) {
        context.valutaMiDataStore.edit { it[Keys.URGENT_CALL_ALERTS] = enabled }
    }

    suspend fun setTimerSoundEnabled(enabled: Boolean) {
        context.valutaMiDataStore.edit { it[Keys.TIMER_SOUND_ENABLED] = enabled }
    }

    suspend fun setTimerRingtonePreset(preset: TimerRingtonePreset) {
        context.valutaMiDataStore.edit { it[Keys.TIMER_RINGTONE_PRESET] = preset.name }
    }

    suspend fun setCustomTimerRingtoneUri(uri: String?) {
        context.valutaMiDataStore.edit {
            if (uri.isNullOrBlank()) it.remove(Keys.CUSTOM_TIMER_RINGTONE_URI)
            else it[Keys.CUSTOM_TIMER_RINGTONE_URI] = uri
        }
    }

    suspend fun setCustomTimerRingtoneName(name: String) {
        context.valutaMiDataStore.edit { it[Keys.CUSTOM_TIMER_RINGTONE_NAME] = name }
    }

    suspend fun setFocusAppLockEnabled(enabled: Boolean) {
        context.valutaMiDataStore.edit { it[Keys.FOCUS_APP_LOCK] = enabled }
    }

    suspend fun setSchoolPreviousDndFilter(filter: Int) {
        migrateLegacySchoolPrefsIfNeeded()
        localPrefs.edit().putInt(LocalKeys.SCHOOL_PREV_DND, filter).apply()
        localPrivatePrefsState.value = readLocalPrivatePrefs()
        context.valutaMiDataStore.edit { it.remove(Keys.SCHOOL_PREV_DND) }
    }

    suspend fun setWidgetThemeStyle(style: String) {
        context.valutaMiDataStore.edit { it[Keys.WIDGET_THEME_STYLE] = style }
    }

    suspend fun setWidgetCompactMode(compact: Boolean) {
        context.valutaMiDataStore.edit { it[Keys.WIDGET_COMPACT_MODE] = compact }
    }

    suspend fun setGoogleDriveBackupUri(uri: String?) {
        context.valutaMiDataStore.edit {
            if (uri.isNullOrBlank()) it.remove(Keys.GDRIVE_BACKUP_URI)
            else it[Keys.GDRIVE_BACKUP_URI] = uri
        }
    }

    suspend fun setGoogleDriveAccountHint(hint: String) {
        context.valutaMiDataStore.edit { it[Keys.GDRIVE_ACCOUNT_HINT] = hint }
    }

    suspend fun setAutoGoogleDriveBackup(enabled: Boolean) {
        context.valutaMiDataStore.edit { it[Keys.AUTO_GDRIVE_BACKUP] = enabled }
    }

    suspend fun setLastGoogleDriveBackupMillis(millis: Long) {
        context.valutaMiDataStore.edit { it[Keys.LAST_GDRIVE_BACKUP] = millis }
    }

    suspend fun setAiEnabled(enabled: Boolean) {
        context.valutaMiDataStore.edit { it[Keys.AI_ENABLED] = enabled }
    }

    suspend fun setAiProvider(provider: String) {
        context.valutaMiDataStore.edit { it[Keys.AI_PROVIDER] = provider }
    }

    suspend fun setAiModel(model: String) {
        context.valutaMiDataStore.edit { it[Keys.AI_MODEL] = model }
    }

    suspend fun setAiBaseUrl(baseUrl: String) {
        context.valutaMiDataStore.edit { it[Keys.AI_BASE_URL] = baseUrl }
    }

    /**
     * Cancella preferenze personali, coordinate GPS locali, URI, configurazione AI e stato sync
     * preservando le preferenze visive del tema.
     */
    suspend fun clearPersonalAndAccountData() {
        localPrefs.edit().clear().commit()
        localPrivatePrefsState.value = readLocalPrivatePrefs()
        legacySchoolMigrated = true
        context.valutaMiDataStore.edit {
            it.remove(Keys.ACTIVE_CAREER_ID)
            it[Keys.ONBOARDING_COMPLETED] = false
            it[Keys.TUTORIAL_COMPLETED] = false
            it.remove(Keys.SCHOOL_GEOFENCE_ENABLED)
            it.remove(Keys.SCHOOL_NAME)
            it.remove(Keys.SCHOOL_LAT)
            it.remove(Keys.SCHOOL_LNG)
            it.remove(Keys.SCHOOL_RADIUS_METERS)
            it.remove(Keys.AUTO_SILENT_AT_SCHOOL)
            it.remove(Keys.IS_AT_SCHOOL_ACTIVE)
            it.remove(Keys.SCHOOL_PREV_DND)
            it.remove(Keys.GDRIVE_BACKUP_URI)
            it.remove(Keys.GDRIVE_ACCOUNT_HINT)
            it.remove(Keys.AUTO_GDRIVE_BACKUP)
            it.remove(Keys.LAST_GDRIVE_BACKUP)
            it.remove(Keys.CUSTOM_TIMER_RINGTONE_URI)
            it.remove(Keys.CUSTOM_TIMER_RINGTONE_NAME)
            it.remove(Keys.AI_ENABLED)
            it.remove(Keys.AI_MODEL)
            it.remove(Keys.AI_BASE_URL)
            it.remove(Keys.LAST_CLOUD_SYNC)
            it.remove(Keys.LAST_PULLED_AT)
        }
    }
}
