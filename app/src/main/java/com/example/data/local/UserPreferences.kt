package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "spritechat_prefs")

class UserPreferences(private val context: Context) {
    private object Keys {
        val DARK_THEME = booleanPreferencesKey("dark_theme")
        val ACTIVE_SERVER_ID = longPreferencesKey("active_server_id")
        val ACTIVE_SESSION_ID = longPreferencesKey("active_session_id")
        val AUTO_UPDATE_ENABLED = booleanPreferencesKey("auto_update_enabled")
        val LAST_UPDATE_CHECK_AT = longPreferencesKey("last_update_check_at")
        val SD15_REDMOND_SEEDED = booleanPreferencesKey("sd15_redmond_seeded")
        val NGENSPRITE_SEEDED = booleanPreferencesKey("ngensprite_seeded")
    }

    val darkTheme: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[Keys.DARK_THEME] ?: true
    }

    val activeServerId: Flow<Long?> = context.dataStore.data.map { prefs ->
        prefs[Keys.ACTIVE_SERVER_ID]
    }

    val activeSessionId: Flow<Long?> = context.dataStore.data.map { prefs ->
        prefs[Keys.ACTIVE_SESSION_ID]
    }

    val autoUpdateEnabled: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[Keys.AUTO_UPDATE_ENABLED] ?: true
    }

    val lastUpdateCheckAt: Flow<Long> = context.dataStore.data.map { prefs ->
        prefs[Keys.LAST_UPDATE_CHECK_AT] ?: 0L
    }

    val sd15RedmondSeeded: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[Keys.SD15_REDMOND_SEEDED] ?: false
    }

    val ngenSpriteSeeded: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[Keys.NGENSPRITE_SEEDED] ?: false
    }

    suspend fun setDarkTheme(enabled: Boolean) {
        context.dataStore.edit { it[Keys.DARK_THEME] = enabled }
    }

    suspend fun setActiveServerId(id: Long) {
        context.dataStore.edit { it[Keys.ACTIVE_SERVER_ID] = id }
    }

    suspend fun setActiveSessionId(id: Long) {
        context.dataStore.edit { it[Keys.ACTIVE_SESSION_ID] = id }
    }

    suspend fun setAutoUpdateEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_UPDATE_ENABLED] = enabled }
    }

    suspend fun setLastUpdateCheckAt(timestampMs: Long) {
        context.dataStore.edit { it[Keys.LAST_UPDATE_CHECK_AT] = timestampMs }
    }

    suspend fun setSd15RedmondSeeded(seeded: Boolean) {
        context.dataStore.edit { it[Keys.SD15_REDMOND_SEEDED] = seeded }
    }

    suspend fun setNgenSpriteSeeded(seeded: Boolean) {
        context.dataStore.edit { it[Keys.NGENSPRITE_SEEDED] = seeded }
    }
}
