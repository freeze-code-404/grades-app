package com.valutami.app.data.local

import android.content.Context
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
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

private val Context.valutaMiDataStore: DataStore<Preferences> by preferencesDataStore(name = "valutami_prefs")

data class UserPreferences(
    val activeCareerId: String? = null,
    val onboardingCompleted: Boolean = false,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColorEnabled: Boolean = false,
    val gradientPreset: GradientPreset = GradientPreset.INDACO_ACCADEMICO,
    val fontPreset: FontPreset = FontPreset.MODERNO_GEOMETRICO,
    val designStyle: DesignStyle = DesignStyle.ELLIE_EDITORIAL,
    val isPremiumUnlocked: Boolean = false,
    val selectedAppIcon: AppIconVariant = AppIconVariant.CLASSICA,
    val celebrationsEnabled: Boolean = true,
    val biometricLockEnabled: Boolean = false,
    val weekAReferenceMondayEpochDay: Long = LocalDate.now()
        .with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).toEpochDay(),
    val notificationsEnabled: Boolean = true,
    val advanceWarningDaysCsv: String = "1,3",
    val eveningDigestMinutes: Int = 20 * 60,
    val postEventPromptEnabled: Boolean = true,
    val systemCalendarSyncEnabled: Boolean = false,
    val pomodoroFocusMinutes: Int = 25,
    val pomodoroBreakMinutes: Int = 5,
    val schoolGeofenceEnabled: Boolean = false,
    val schoolName: String = "La mia scuola",
    val schoolLat: Double? = null,
    val schoolLng: Double? = null,
    val schoolRadiusMeters: Int = 200,
    val autoSilentAtSchool: Boolean = true,
    val isAtSchoolActive: Boolean = false,
    val hapticsEnabled: Boolean = true,
    val hapticIntensity: Int = 1,
    val timerVibrationEnabled: Boolean = true,
    val lastCloudSyncMillis: Long = 0L,
    val lastPulledRemoteUpdatedAt: Long = 0L
)

class UserPreferencesRepository(private val context: Context) {
    private object Keys {
        val ACTIVE_CAREER_ID = stringPreferencesKey("active_career_id")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
        val GRADIENT_PRESET = stringPreferencesKey("gradient_preset")
        val FONT_PRESET = stringPreferencesKey("font_preset")
        val DESIGN_STYLE = stringPreferencesKey("design_style")
        val PREMIUM_UNLOCKED = booleanPreferencesKey("premium_unlocked")
        val SELECTED_APP_ICON = stringPreferencesKey("selected_app_icon")
        val CELEBRATIONS_ENABLED = booleanPreferencesKey("celebrations_enabled")
        val BIOMETRIC_LOCK = booleanPreferencesKey("biometric_lock")
        val WEEK_A_MONDAY = longPreferencesKey("week_a_monday")
        val NOTIFICATIONS_ENABLED = booleanPreferencesKey("notifications_enabled")
        val ADVANCE_WARNING_DAYS = stringPreferencesKey("advance_warning_days")
        val EVENING_DIGEST_MIN = intPreferencesKey("evening_digest_minutes")
        val POST_EVENT_PROMPT = booleanPreferencesKey("post_event_prompt")
        val SYSTEM_CALENDAR_SYNC = booleanPreferencesKey("system_calendar_sync")
        val POMODORO_FOCUS = intPreferencesKey("pomodoro_focus_minutes")
        val POMODORO_BREAK = intPreferencesKey("pomodoro_break_minutes")
        val SCHOOL_GEOFENCE_ENABLED = booleanPreferencesKey("school_geofence_enabled")
        val SCHOOL_NAME = stringPreferencesKey("school_name")
        val SCHOOL_LAT = doublePreferencesKey("school_lat")
        val SCHOOL_LNG = doublePreferencesKey("school_lng")
        val SCHOOL_RADIUS_METERS = intPreferencesKey("school_radius_meters")
        val AUTO_SILENT_AT_SCHOOL = booleanPreferencesKey("auto_silent_at_school")
        val IS_AT_SCHOOL_ACTIVE = booleanPreferencesKey("is_at_school_active")
        val HAPTICS_ENABLED = booleanPreferencesKey("haptics_enabled")
        val HAPTIC_INTENSITY = intPreferencesKey("haptic_intensity")
        val TIMER_VIBRATION_ENABLED = booleanPreferencesKey("timer_vibration_enabled")
        val LAST_CLOUD_SYNC = longPreferencesKey("last_cloud_sync")
        val LAST_PULLED_AT = longPreferencesKey("last_pulled_at")
    }

    val preferences: Flow<UserPreferences> = context.valutaMiDataStore.data.map { prefs ->
        val defaultMonday = LocalDate.now()
            .with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).toEpochDay()
        UserPreferences(
            activeCareerId = prefs[Keys.ACTIVE_CAREER_ID],
            onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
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
            weekAReferenceMondayEpochDay = prefs[Keys.WEEK_A_MONDAY] ?: defaultMonday,
            notificationsEnabled = prefs[Keys.NOTIFICATIONS_ENABLED] ?: true,
            advanceWarningDaysCsv = prefs[Keys.ADVANCE_WARNING_DAYS] ?: "1,3",
            eveningDigestMinutes = prefs[Keys.EVENING_DIGEST_MIN] ?: (20 * 60),
            postEventPromptEnabled = prefs[Keys.POST_EVENT_PROMPT] ?: true,
            systemCalendarSyncEnabled = prefs[Keys.SYSTEM_CALENDAR_SYNC] ?: false,
            pomodoroFocusMinutes = prefs[Keys.POMODORO_FOCUS] ?: 25,
            pomodoroBreakMinutes = prefs[Keys.POMODORO_BREAK] ?: 5,
            schoolGeofenceEnabled = prefs[Keys.SCHOOL_GEOFENCE_ENABLED] ?: false,
            schoolName = prefs[Keys.SCHOOL_NAME] ?: "La mia scuola",
            schoolLat = prefs[Keys.SCHOOL_LAT],
            schoolLng = prefs[Keys.SCHOOL_LNG],
            schoolRadiusMeters = prefs[Keys.SCHOOL_RADIUS_METERS] ?: 200,
            autoSilentAtSchool = prefs[Keys.AUTO_SILENT_AT_SCHOOL] ?: true,
            isAtSchoolActive = prefs[Keys.IS_AT_SCHOOL_ACTIVE] ?: false,
            hapticsEnabled = prefs[Keys.HAPTICS_ENABLED] ?: true,
            hapticIntensity = (prefs[Keys.HAPTIC_INTENSITY] ?: 1).coerceIn(0, 2),
            timerVibrationEnabled = prefs[Keys.TIMER_VIBRATION_ENABLED] ?: true,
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
        context.valutaMiDataStore.edit {
            it[Keys.SCHOOL_GEOFENCE_ENABLED] = enabled
            it[Keys.SCHOOL_NAME] = schoolName.ifBlank { "La mia scuola" }
            if (lat != null) it[Keys.SCHOOL_LAT] = lat else it.remove(Keys.SCHOOL_LAT)
            if (lng != null) it[Keys.SCHOOL_LNG] = lng else it.remove(Keys.SCHOOL_LNG)
            it[Keys.SCHOOL_RADIUS_METERS] = radiusMeters.coerceIn(100, 1000)
            it[Keys.AUTO_SILENT_AT_SCHOOL] = autoSilent
        }
    }

    suspend fun setAtSchoolActive(active: Boolean) {
        context.valutaMiDataStore.edit { it[Keys.IS_AT_SCHOOL_ACTIVE] = active }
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
}
