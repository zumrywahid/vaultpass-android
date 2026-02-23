package com.vaultpass.android.ui.generator

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import com.vaultpass.android.data.clipboard.SecureClipboardManager
import com.vaultpass.android.domain.usecase.PasswordConfig
import com.vaultpass.android.domain.usecase.PasswordGenerator
import com.vaultpass.android.domain.usecase.PasswordStrength
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import javax.inject.Inject

data class GeneratorUiState(
    val password: String = "",
    val length: Int = 16,
    val includeUppercase: Boolean = true,
    val includeLowercase: Boolean = true,
    val includeNumbers: Boolean = true,
    val includeSymbols: Boolean = true,
    val excludeAmbiguous: Boolean = false,
    val strength: PasswordStrength = PasswordStrength.WEAK,
    val copied: Boolean = false,
)

@HiltViewModel
class GeneratorViewModel @Inject constructor(
    private val passwordGenerator: PasswordGenerator,
    private val clipboardManager: SecureClipboardManager,
    savedStateHandle: SavedStateHandle,
) : ViewModel() {

    private val _uiState = MutableStateFlow(GeneratorUiState())
    val uiState: StateFlow<GeneratorUiState> = _uiState.asStateFlow()

    init {
        generatePassword()
    }

    fun generatePassword() {
        val state = _uiState.value
        val config = PasswordConfig(
            length = state.length,
            includeUppercase = state.includeUppercase,
            includeLowercase = state.includeLowercase,
            includeNumbers = state.includeNumbers,
            includeSymbols = state.includeSymbols,
            excludeAmbiguous = state.excludeAmbiguous,
        )
        val password = passwordGenerator.generate(config)
        val strength = passwordGenerator.calculateStrength(password)
        _uiState.update { it.copy(password = password, strength = strength, copied = false) }
    }

    fun setLength(length: Int) {
        _uiState.update { it.copy(length = length) }
        generatePassword()
    }

    fun toggleUppercase() {
        if (!canDisable { it.copy(includeUppercase = false) }) return
        _uiState.update { it.copy(includeUppercase = !it.includeUppercase) }
        generatePassword()
    }

    fun toggleLowercase() {
        if (!canDisable { it.copy(includeLowercase = false) }) return
        _uiState.update { it.copy(includeLowercase = !it.includeLowercase) }
        generatePassword()
    }

    fun toggleNumbers() {
        if (!canDisable { it.copy(includeNumbers = false) }) return
        _uiState.update { it.copy(includeNumbers = !it.includeNumbers) }
        generatePassword()
    }

    fun toggleSymbols() {
        if (!canDisable { it.copy(includeSymbols = false) }) return
        _uiState.update { it.copy(includeSymbols = !it.includeSymbols) }
        generatePassword()
    }

    fun toggleExcludeAmbiguous() {
        _uiState.update { it.copy(excludeAmbiguous = !it.excludeAmbiguous) }
        generatePassword()
    }

    fun copyToClipboard() {
        val password = _uiState.value.password
        if (password.isNotEmpty()) {
            clipboardManager.copyToClipboard("Generated Password", password)
            _uiState.update { it.copy(copied = true) }
        }
    }

    private fun canDisable(transform: (GeneratorUiState) -> GeneratorUiState): Boolean {
        val current = _uiState.value
        if (isTargetAlreadyDisabled(current, transform)) return true
        val proposed = transform(current)
        return proposed.includeUppercase || proposed.includeLowercase ||
            proposed.includeNumbers || proposed.includeSymbols
    }

    private fun isTargetAlreadyDisabled(
        state: GeneratorUiState,
        transform: (GeneratorUiState) -> GeneratorUiState,
    ): Boolean {
        val before = state
        val after = transform(state)
        return (before.includeUppercase && !after.includeUppercase && !before.includeUppercase) ||
            (before.includeLowercase && !after.includeLowercase && !before.includeLowercase) ||
            (before.includeNumbers && !after.includeNumbers && !before.includeNumbers) ||
            (before.includeSymbols && !after.includeSymbols && !before.includeSymbols)
    }
}
