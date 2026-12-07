package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "toolboxhub_prefs")

class AppPreferences(private val context: Context) {
    private object Keys {
        val DARK_MODE_ENABLED = booleanPreferencesKey("dark_mode_enabled")
        val DARK_MODE_SET = booleanPreferencesKey("dark_mode_set")
        val RECENT_TOOLS = stringPreferencesKey("recent_tools")
        val AI_BACKEND_ENDPOINT = stringPreferencesKey("ai_backend_endpoint")
    }

    val darkModeOverride: Flow<Boolean?> = context.dataStore.data.map { prefs ->
        if (prefs[Keys.DARK_MODE_SET] == true) {
            prefs[Keys.DARK_MODE_ENABLED] ?: false
        } else {
            null
        }
    }

    val recentToolRouteIds: Flow<List<String>> = context.dataStore.data.map { prefs ->
        val raw = prefs[Keys.RECENT_TOOLS].orEmpty()
        if (raw.isBlank()) emptyList() else raw.split(",").filter { it.isNotBlank() }
    }

    val aiBackendEndpoint: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[Keys.AI_BACKEND_ENDPOINT].orEmpty()
    }

    suspend fun setDarkMode(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.DARK_MODE_SET] = true
            prefs[Keys.DARK_MODE_ENABLED] = enabled
        }
    }

    suspend fun setAiBackendEndpoint(endpointUrl: String) {
        context.dataStore.edit { prefs ->
            prefs[Keys.AI_BACKEND_ENDPOINT] = endpointUrl.trim()
        }
    }

    suspend fun recordToolUsed(routeId: String) {
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.RECENT_TOOLS]
                .orEmpty()
                .split(",")
                .filter { it.isNotBlank() && it != routeId }
            val updated = (listOf(routeId) + current).take(6)
            prefs[Keys.RECENT_TOOLS] = updated.joinToString(",")
        }
    }
}
