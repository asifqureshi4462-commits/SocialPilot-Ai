package com.example.security

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.socialPilotDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "socialpilot_preferences"
)

class LocalPreferencesManager(private val context: Context) {
    private val onboardingDoneKey = booleanPreferencesKey("onboarding_completed")
    private val themeModeKey = stringPreferencesKey("theme_mode")
    private val backendUrlKey = stringPreferencesKey("backend_base_url")

    val onboardingCompleted: Flow<Boolean> = context.socialPilotDataStore.data
        .map { prefs -> prefs[onboardingDoneKey] ?: false }

    val themeMode: Flow<String> = context.socialPilotDataStore.data
        .map { prefs -> prefs[themeModeKey] ?: "SYSTEM" }

    val backendUrl: Flow<String> = context.socialPilotDataStore.data
        .map { prefs -> prefs[backendUrlKey] ?: "" }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        context.socialPilotDataStore.edit { prefs ->
            prefs[onboardingDoneKey] = completed
        }
    }

    suspend fun setThemeMode(mode: String) {
        val normalized = when (mode.uppercase()) {
            "DARK", "LIGHT", "SYSTEM" -> mode.uppercase()
            else -> "SYSTEM"
        }
        context.socialPilotDataStore.edit { prefs ->
            prefs[themeModeKey] = normalized
        }
    }

    suspend fun setBackendUrl(url: String) {
        context.socialPilotDataStore.edit { prefs ->
            prefs[backendUrlKey] = url.trim().trimEnd('/')
        }
    }
}
