package com.timeflow.core.datastore

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.timeflow.domain.model.AppLanguage
import com.timeflow.domain.model.AppPreferences
import com.timeflow.domain.model.ThemeMode
import com.timeflow.domain.repository.PreferencesRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.timeflowDataStore: DataStore<Preferences> by preferencesDataStore(name = "timeflow_prefs")

@Singleton
class DataStorePreferencesRepository @Inject constructor(
    @ApplicationContext private val context: Context,
) : PreferencesRepository {

    private object Keys {
        val ONBOARDED = booleanPreferencesKey("onboarded")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val LANGUAGE = stringPreferencesKey("language_tag")
        val USE_24H = booleanPreferencesKey("use_24h")
        val WEEK_START = intPreferencesKey("week_start_day")
        val SNOOZE_MIN = intPreferencesKey("default_snooze_min")
        val VIBRATE = booleanPreferencesKey("default_vibrate")
        val GRADUAL_VOL = booleanPreferencesKey("default_gradual_vol")
        val FOCUS_MIN = intPreferencesKey("default_focus_min")
        val SHORT_BREAK_MIN = intPreferencesKey("default_short_break_min")
        val LONG_BREAK_MIN = intPreferencesKey("default_long_break_min")
        val CONFLICT_WARN = booleanPreferencesKey("smart_conflict_warnings")
        val REALTIME_SYNC = booleanPreferencesKey("realtime_sync_enabled")
        val LAST_SYNCED = longPreferencesKey("last_synced_at")
        val CUSTOM_SUPA_URL = stringPreferencesKey("custom_supabase_url")
        val CUSTOM_SUPA_KEY = stringPreferencesKey("custom_supabase_anon_key")
    }

    override fun observePreferences(): Flow<AppPreferences> = context.timeflowDataStore.data.map { p ->
        AppPreferences(
            hasCompletedOnboarding = p[Keys.ONBOARDED] ?: false,
            themeMode = runCatching { ThemeMode.valueOf(p[Keys.THEME_MODE] ?: "SYSTEM") }.getOrDefault(ThemeMode.SYSTEM),
            language = if (p[Keys.LANGUAGE] == "si") AppLanguage.SI else AppLanguage.EN,
            use24HourClock = p[Keys.USE_24H] ?: false,
            weekStartDay = p[Keys.WEEK_START] ?: 1,
            defaultSnoozeMinutes = p[Keys.SNOOZE_MIN] ?: 10,
            defaultVibrate = p[Keys.VIBRATE] ?: true,
            defaultGradualVolume = p[Keys.GRADUAL_VOL] ?: true,
            defaultFocusMinutes = p[Keys.FOCUS_MIN] ?: 25,
            defaultShortBreakMinutes = p[Keys.SHORT_BREAK_MIN] ?: 5,
            defaultLongBreakMinutes = p[Keys.LONG_BREAK_MIN] ?: 15,
            smartConflictWarnings = p[Keys.CONFLICT_WARN] ?: true,
            realtimeSyncEnabled = p[Keys.REALTIME_SYNC] ?: true,
            lastSyncedAtEpochMs = p[Keys.LAST_SYNCED],
            customSupabaseUrl = p[Keys.CUSTOM_SUPA_URL].orEmpty(),
            customSupabaseAnonKey = p[Keys.CUSTOM_SUPA_KEY].orEmpty(),
        )
    }

    override suspend fun update(transform: (AppPreferences) -> AppPreferences) {
        val updated = transform(observePreferences().first())
        context.timeflowDataStore.edit { p ->
            p[Keys.ONBOARDED] = updated.hasCompletedOnboarding
            p[Keys.THEME_MODE] = updated.themeMode.name
            p[Keys.LANGUAGE] = updated.language.tag
            p[Keys.USE_24H] = updated.use24HourClock
            p[Keys.WEEK_START] = updated.weekStartDay
            p[Keys.SNOOZE_MIN] = updated.defaultSnoozeMinutes
            p[Keys.VIBRATE] = updated.defaultVibrate
            p[Keys.GRADUAL_VOL] = updated.defaultGradualVolume
            p[Keys.FOCUS_MIN] = updated.defaultFocusMinutes
            p[Keys.SHORT_BREAK_MIN] = updated.defaultShortBreakMinutes
            p[Keys.LONG_BREAK_MIN] = updated.defaultLongBreakMinutes
            p[Keys.CONFLICT_WARN] = updated.smartConflictWarnings
            p[Keys.REALTIME_SYNC] = updated.realtimeSyncEnabled
            if (updated.lastSyncedAtEpochMs != null) {
                p[Keys.LAST_SYNCED] = updated.lastSyncedAtEpochMs!!
            } else {
                p.remove(Keys.LAST_SYNCED)
            }
            p[Keys.CUSTOM_SUPA_URL] = updated.customSupabaseUrl
            p[Keys.CUSTOM_SUPA_KEY] = updated.customSupabaseAnonKey
        }
    }
}
