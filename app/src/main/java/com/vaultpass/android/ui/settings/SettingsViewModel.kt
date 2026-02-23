package com.vaultpass.android.ui.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SettingsUiState(
    val biometricEnabled: Boolean = false,
    val clipboardClearSeconds: Int = 30,
    val syncEnabled: Boolean = false,
    val syncServerUrl: String = "",
    val autoLockSeconds: Int = 300,
    val appVersion: String = "1.0.0",
    val showExportDialog: Boolean = false,
    val showImportDialog: Boolean = false,
    val showChangeMasterPasswordDialog: Boolean = false,
    val isLoading: Boolean = false,
    val message: String? = null,
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val dataStore: DataStore<Preferences>,
) : ViewModel() {

    private val _uiState = MutableStateFlow(SettingsUiState())
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    companion object {
        val KEY_BIOMETRIC_ENABLED = booleanPreferencesKey("biometric_enabled")
        val KEY_CLIPBOARD_CLEAR_SECONDS = intPreferencesKey("clipboard_clear_seconds")
        val KEY_SYNC_ENABLED = booleanPreferencesKey("sync_enabled")
        val KEY_SYNC_SERVER_URL = stringPreferencesKey("sync_server_url")
        val KEY_AUTO_LOCK_SECONDS = intPreferencesKey("auto_lock_seconds")
    }

    init {
        loadPreferences()
    }

    private fun loadPreferences() {
        viewModelScope.launch {
            dataStore.data.map { prefs ->
                SettingsUiState(
                    biometricEnabled = prefs[KEY_BIOMETRIC_ENABLED] ?: false,
                    clipboardClearSeconds = prefs[KEY_CLIPBOARD_CLEAR_SECONDS] ?: 30,
                    syncEnabled = prefs[KEY_SYNC_ENABLED] ?: false,
                    syncServerUrl = prefs[KEY_SYNC_SERVER_URL] ?: "",
                    autoLockSeconds = prefs[KEY_AUTO_LOCK_SECONDS] ?: 300,
                )
            }.collect { loaded ->
                _uiState.update { current ->
                    current.copy(
                        biometricEnabled = loaded.biometricEnabled,
                        clipboardClearSeconds = loaded.clipboardClearSeconds,
                        syncEnabled = loaded.syncEnabled,
                        syncServerUrl = loaded.syncServerUrl,
                        autoLockSeconds = loaded.autoLockSeconds,
                    )
                }
            }
        }
    }

    fun toggleBiometric() {
        val newValue = !_uiState.value.biometricEnabled
        _uiState.update { it.copy(biometricEnabled = newValue) }
        viewModelScope.launch {
            dataStore.edit { it[KEY_BIOMETRIC_ENABLED] = newValue }
        }
    }

    fun setClipboardClearSeconds(seconds: Int) {
        _uiState.update { it.copy(clipboardClearSeconds = seconds) }
        viewModelScope.launch {
            dataStore.edit { it[KEY_CLIPBOARD_CLEAR_SECONDS] = seconds }
        }
    }

    fun toggleSync() {
        val newValue = !_uiState.value.syncEnabled
        _uiState.update { it.copy(syncEnabled = newValue) }
        viewModelScope.launch {
            dataStore.edit { it[KEY_SYNC_ENABLED] = newValue }
        }
    }

    fun setSyncServerUrl(url: String) {
        _uiState.update { it.copy(syncServerUrl = url) }
        viewModelScope.launch {
            dataStore.edit { it[KEY_SYNC_SERVER_URL] = url }
        }
    }

    fun setAutoLockSeconds(seconds: Int) {
        _uiState.update { it.copy(autoLockSeconds = seconds) }
        viewModelScope.launch {
            dataStore.edit { it[KEY_AUTO_LOCK_SECONDS] = seconds }
        }
    }

    fun showExportDialog() {
        _uiState.update { it.copy(showExportDialog = true) }
    }

    fun hideExportDialog() {
        _uiState.update { it.copy(showExportDialog = false) }
    }

    fun showImportDialog() {
        _uiState.update { it.copy(showImportDialog = true) }
    }

    fun hideImportDialog() {
        _uiState.update { it.copy(showImportDialog = false) }
    }

    fun showChangeMasterPasswordDialog() {
        _uiState.update { it.copy(showChangeMasterPasswordDialog = true) }
    }

    fun hideChangeMasterPasswordDialog() {
        _uiState.update { it.copy(showChangeMasterPasswordDialog = false) }
    }

    fun clearMessage() {
        _uiState.update { it.copy(message = null) }
    }
}
