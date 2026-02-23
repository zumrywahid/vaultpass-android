package com.vaultpass.android.ui.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vaultpass.android.data.auth.MasterPasswordManager
import com.vaultpass.android.data.auth.MasterPasswordValidator
import com.vaultpass.android.data.auth.PasswordStrength
import com.vaultpass.android.data.auth.PasswordStrengthCalculator
import com.vaultpass.android.data.auth.StrengthLevel
import com.vaultpass.android.data.auth.ValidationResult
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SetupUiState(
    val password: String = "",
    val confirmPassword: String = "",
    val passwordVisible: Boolean = false,
    val confirmPasswordVisible: Boolean = false,
    val strength: PasswordStrength = PasswordStrength(0.0, StrengthLevel.Weak),
    val validationResult: ValidationResult? = null,
    val confirmError: String? = null,
    val isLoading: Boolean = false,
    val setupComplete: Boolean = false,
    val error: String? = null,
)

@HiltViewModel
class SetupViewModel @Inject constructor(
    private val masterPasswordManager: MasterPasswordManager,
    private val masterPasswordValidator: MasterPasswordValidator,
    private val strengthCalculator: PasswordStrengthCalculator,
) : ViewModel() {

    private val _uiState = MutableStateFlow(SetupUiState())
    val uiState: StateFlow<SetupUiState> = _uiState.asStateFlow()

    fun onPasswordChanged(password: String) {
        val strength = strengthCalculator.calculate(password.toCharArray())
        val validation = if (password.isNotEmpty()) {
            masterPasswordValidator.validate(password.toCharArray())
        } else {
            null
        }
        _uiState.update {
            it.copy(
                password = password,
                strength = strength,
                validationResult = validation,
                confirmError = if (it.confirmPassword.isNotEmpty() && it.confirmPassword != password) {
                    "Passwords do not match"
                } else {
                    null
                },
                error = null,
            )
        }
    }

    fun onConfirmPasswordChanged(confirmPassword: String) {
        _uiState.update {
            it.copy(
                confirmPassword = confirmPassword,
                confirmError = if (confirmPassword.isNotEmpty() && confirmPassword != it.password) {
                    "Passwords do not match"
                } else {
                    null
                },
                error = null,
            )
        }
    }

    fun togglePasswordVisibility() {
        _uiState.update { it.copy(passwordVisible = !it.passwordVisible) }
    }

    fun toggleConfirmPasswordVisibility() {
        _uiState.update { it.copy(confirmPasswordVisible = !it.confirmPasswordVisible) }
    }

    fun setupMasterPassword() {
        val state = _uiState.value
        if (state.isLoading) return

        // Validate passwords match
        if (state.password != state.confirmPassword) {
            _uiState.update { it.copy(confirmError = "Passwords do not match") }
            return
        }

        // Validate password strength
        val validationChars = state.password.toCharArray()
        val validation = masterPasswordValidator.validate(validationChars)
        validationChars.fill('\u0000')
        if (!validation.isValid) {
            _uiState.update {
                it.copy(validationResult = validation, error = "Password does not meet requirements")
            }
            return
        }

        _uiState.update { it.copy(isLoading = true, error = null) }

        viewModelScope.launch {
            val passwordChars = state.password.toCharArray()
            try {
                masterPasswordManager.setupMasterPassword(passwordChars)
                // Clear passwords from UI state after successful setup
                _uiState.update {
                    it.copy(password = "", confirmPassword = "", isLoading = false, setupComplete = true)
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(isLoading = false, error = "Failed to set up master password. Please try again.")
                }
            } finally {
                // Zero out the CharArray to minimize password exposure in memory
                passwordChars.fill('\u0000')
            }
        }
    }
}
