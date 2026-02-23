package com.vaultpass.android.ui.auth

import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vaultpass.android.data.auth.BiometricAuthManager
import com.vaultpass.android.data.auth.BiometricResult
import com.vaultpass.android.data.auth.MasterPasswordManager
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class UnlockUiState(
    val password: String = "",
    val passwordVisible: Boolean = false,
    val isLoading: Boolean = false,
    val isCheckingSetup: Boolean = true,
    val isMasterPasswordSetUp: Boolean = false,
    val biometricAvailable: Boolean = false,
    val biometricKeySetUp: Boolean = false,
    val error: String? = null,
    val isUnlocked: Boolean = false,
)

@HiltViewModel
class UnlockViewModel @Inject constructor(
    private val masterPasswordManager: MasterPasswordManager,
    private val biometricAuthManager: BiometricAuthManager,
) : ViewModel() {

    private val _uiState = MutableStateFlow(UnlockUiState())
    val uiState: StateFlow<UnlockUiState> = _uiState.asStateFlow()

    init {
        checkSetupState()
    }

    private fun checkSetupState() {
        viewModelScope.launch {
            val isSetUp = masterPasswordManager.isSetUp.first()
            val biometricAvailable = biometricAuthManager.isBiometricAvailable()
            val biometricKeySetUp = biometricAuthManager.isBiometricKeySetUp()

            _uiState.update {
                it.copy(
                    isCheckingSetup = false,
                    isMasterPasswordSetUp = isSetUp,
                    biometricAvailable = biometricAvailable,
                    biometricKeySetUp = biometricKeySetUp,
                )
            }
        }
    }

    fun onPasswordChanged(password: String) {
        _uiState.update { it.copy(password = password, error = null) }
    }

    fun togglePasswordVisibility() {
        _uiState.update { it.copy(passwordVisible = !it.passwordVisible) }
    }

    fun unlockWithPassword() {
        val state = _uiState.value
        if (state.isLoading || state.password.isEmpty()) return

        _uiState.update { it.copy(isLoading = true, error = null) }

        viewModelScope.launch {
            val passwordChars = state.password.toCharArray()
            try {
                val key = masterPasswordManager.verifyAndDeriveKey(passwordChars)
                if (key != null) {
                    // Clear password from UI state after successful unlock
                    _uiState.update { it.copy(password = "", isLoading = false, isUnlocked = true) }
                } else {
                    _uiState.update {
                        it.copy(isLoading = false, error = "Incorrect master password")
                    }
                }
            } finally {
                // Zero out the CharArray to minimize password exposure in memory
                passwordChars.fill('\u0000')
            }
        }
    }

    fun unlockWithBiometric(activity: FragmentActivity) {
        if (_uiState.value.isLoading) return

        _uiState.update { it.copy(isLoading = true, error = null) }

        viewModelScope.launch {
            // We need the stored IV for decryption. For now, perform biometric auth
            // to verify identity. The actual key material flow will use the biometric-bound
            // cipher to decrypt the stored master-derived key.
            val result = biometricAuthManager.authenticateForEncryption(
                activity = activity,
                title = "Unlock VaultPass",
                subtitle = "Use biometrics to unlock your vault",
            )

            when (result) {
                is BiometricResult.Success -> {
                    _uiState.update { it.copy(isLoading = false, isUnlocked = true) }
                }
                is BiometricResult.Cancelled -> {
                    _uiState.update { it.copy(isLoading = false) }
                }
                is BiometricResult.Lockout -> {
                    _uiState.update {
                        it.copy(isLoading = false, error = "Too many failed attempts. ${result.message}")
                    }
                }
                is BiometricResult.KeyInvalidated -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            biometricKeySetUp = false,
                            error = "Biometric data changed. Please unlock with your master password.",
                        )
                    }
                }
                is BiometricResult.Error -> {
                    _uiState.update {
                        it.copy(isLoading = false, error = result.message)
                    }
                }
            }
        }
    }

    fun refreshBiometricState() {
        biometricAuthManager.refreshState()
        _uiState.update {
            it.copy(
                biometricAvailable = biometricAuthManager.isBiometricAvailable(),
                biometricKeySetUp = biometricAuthManager.isBiometricKeySetUp(),
            )
        }
    }
}
