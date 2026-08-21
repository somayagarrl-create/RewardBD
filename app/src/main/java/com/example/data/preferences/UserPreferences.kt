package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "rewardbd_user_prefs")

class UserPreferences(private val context: Context) {
    companion object {
        val KEY_ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val KEY_CURRENT_USER_ID = stringPreferencesKey("current_user_id")
        val KEY_EXPLICIT_LOGOUT = booleanPreferencesKey("explicit_logout")
        val KEY_NOTIFICATIONS_ENABLED = booleanPreferencesKey("notifications_enabled")
        val KEY_SOUND_ENABLED = booleanPreferencesKey("sound_enabled")
    }

    val isOnboardingCompleted: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[KEY_ONBOARDING_COMPLETED] ?: false
    }

    val currentUserId: Flow<String?> = context.dataStore.data.map { prefs ->
        prefs[KEY_CURRENT_USER_ID]
    }

    val isExplicitLogout: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[KEY_EXPLICIT_LOGOUT] ?: false
    }

    val isNotificationsEnabled: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[KEY_NOTIFICATIONS_ENABLED] ?: true
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[KEY_ONBOARDING_COMPLETED] = completed
        }
    }

    suspend fun setCurrentUserId(userId: String?) {
        context.dataStore.edit { prefs ->
            if (userId != null) {
                prefs[KEY_CURRENT_USER_ID] = userId
                prefs[KEY_EXPLICIT_LOGOUT] = false
            } else {
                prefs.remove(KEY_CURRENT_USER_ID)
            }
        }
    }

    suspend fun setExplicitLogout(loggedOut: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[KEY_EXPLICIT_LOGOUT] = loggedOut
            if (loggedOut) {
                prefs.remove(KEY_CURRENT_USER_ID)
            }
        }
    }

    suspend fun setNotificationsEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[KEY_NOTIFICATIONS_ENABLED] = enabled
        }
    }

    suspend fun clearSession() {
        context.dataStore.edit { prefs ->
            prefs.remove(KEY_CURRENT_USER_ID)
            prefs[KEY_EXPLICIT_LOGOUT] = true
        }
    }
}
