package com.vaultpass.android.data.sync

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SyncRepository @Inject constructor(
    private val dataStore: DataStore<Preferences>,
) {
    companion object {
        val KEY_LAST_SYNCED_AT = longPreferencesKey("sync_last_synced_at")
        val KEY_LAST_SYNCED_AT_SERVER = stringPreferencesKey("sync_last_synced_at_server")
        val KEY_SYNC_AUTH_TOKEN = stringPreferencesKey("sync_auth_token")
    }

    fun observeLastSyncedAt(): Flow<Long?> {
        return dataStore.data.map { it[KEY_LAST_SYNCED_AT] }
    }

    suspend fun getLastSyncedAtServer(): String? {
        return dataStore.data.first()[KEY_LAST_SYNCED_AT_SERVER]
    }

    suspend fun updateLastSyncedAt(timestamp: Long, serverTimestamp: String) {
        dataStore.edit { prefs ->
            prefs[KEY_LAST_SYNCED_AT] = timestamp
            prefs[KEY_LAST_SYNCED_AT_SERVER] = serverTimestamp
        }
    }

    suspend fun getAuthToken(): String? {
        return dataStore.data.first()[KEY_SYNC_AUTH_TOKEN]
    }

    suspend fun saveAuthToken(token: String) {
        dataStore.edit { prefs ->
            prefs[KEY_SYNC_AUTH_TOKEN] = token
        }
    }

    suspend fun clearAuthToken() {
        dataStore.edit { prefs ->
            prefs.remove(KEY_SYNC_AUTH_TOKEN)
        }
    }

    suspend fun clearSyncData() {
        dataStore.edit { prefs ->
            prefs.remove(KEY_LAST_SYNCED_AT)
            prefs.remove(KEY_LAST_SYNCED_AT_SERVER)
            prefs.remove(KEY_SYNC_AUTH_TOKEN)
        }
    }
}
