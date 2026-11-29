package app.finitude.ledger.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.finitudeDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "finitude_user_settings"
)

data class UserSettings(
    val workStartMinutes: Int = 8 * 60 + 30,
    val workEndMinutes: Int = 17 * 60 + 30,
    val grayscaleMode: Boolean = false,
    val persistentNotificationEnabled: Boolean = false,
    val boundaryReminderEnabled: Boolean = false,
    val hasSeededDefaults: Boolean = false
)

interface SettingsStore {
    val settingsFlow: Flow<UserSettings>
    suspend fun getSettingsOnce(): UserSettings
    suspend fun updateWorkBoundary(startMinutes: Int, endMinutes: Int)
    suspend fun setGrayscaleMode(enabled: Boolean)
    suspend fun setPersistentNotificationEnabled(enabled: Boolean)
    suspend fun setBoundaryReminderEnabled(enabled: Boolean)
    suspend fun markDefaultsSeeded()
}

class UserSettingsRepository(private val context: Context) : SettingsStore {

    private object Keys {
        val WORK_START_MIN = intPreferencesKey("work_start_minutes")
        val WORK_END_MIN = intPreferencesKey("work_end_minutes")
        val GRAYSCALE_MODE = booleanPreferencesKey("grayscale_mode")
        val PERSISTENT_NOTIF = booleanPreferencesKey("persistent_notification_enabled")
        val BOUNDARY_REMINDER = booleanPreferencesKey("boundary_reminder_enabled")
        val HAS_SEEDED = booleanPreferencesKey("has_seeded_defaults")
    }

    override val settingsFlow: Flow<UserSettings> = context.finitudeDataStore.data.map { prefs ->
        UserSettings(
            workStartMinutes = prefs[Keys.WORK_START_MIN] ?: (8 * 60 + 30),
            workEndMinutes = prefs[Keys.WORK_END_MIN] ?: (17 * 60 + 30),
            grayscaleMode = prefs[Keys.GRAYSCALE_MODE] ?: false,
            persistentNotificationEnabled = prefs[Keys.PERSISTENT_NOTIF] ?: false,
            boundaryReminderEnabled = prefs[Keys.BOUNDARY_REMINDER] ?: false,
            hasSeededDefaults = prefs[Keys.HAS_SEEDED] ?: false
        )
    }

    override suspend fun getSettingsOnce(): UserSettings = settingsFlow.first()

    override suspend fun updateWorkBoundary(startMinutes: Int, endMinutes: Int) {
        val safeStart = startMinutes.coerceIn(0, 23 * 60 + 58)
        val safeEnd = endMinutes.coerceIn(safeStart + 1, 23 * 60 + 59)
        context.finitudeDataStore.edit { prefs ->
            prefs[Keys.WORK_START_MIN] = safeStart
            prefs[Keys.WORK_END_MIN] = safeEnd
        }
    }

    override suspend fun setGrayscaleMode(enabled: Boolean) {
        context.finitudeDataStore.edit { prefs ->
            prefs[Keys.GRAYSCALE_MODE] = enabled
        }
    }

    override suspend fun setPersistentNotificationEnabled(enabled: Boolean) {
        context.finitudeDataStore.edit { prefs ->
            prefs[Keys.PERSISTENT_NOTIF] = enabled
        }
    }

    override suspend fun setBoundaryReminderEnabled(enabled: Boolean) {
        context.finitudeDataStore.edit { prefs ->
            prefs[Keys.BOUNDARY_REMINDER] = enabled
        }
    }

    override suspend fun markDefaultsSeeded() {
        context.finitudeDataStore.edit { prefs ->
            prefs[Keys.HAS_SEEDED] = true
        }
    }
}
