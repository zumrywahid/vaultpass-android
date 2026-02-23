package com.vaultpass.android.ui.vault

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vaultpass.android.domain.model.EntryCategory
import com.vaultpass.android.domain.model.VaultEntry
import com.vaultpass.android.domain.repository.EntryRepository
import java.util.UUID
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class VaultAddUiState(
    val title: String = "",
    val username: String = "",
    val password: String = "",
    val url: String = "",
    val notes: String = "",
    val category: EntryCategory = EntryCategory.LOGIN,
    val isFavorite: Boolean = false,
    val isPasswordVisible: Boolean = false,
    val isEditMode: Boolean = false,
    val isSaving: Boolean = false,
    val isSaved: Boolean = false,
    val errorMessage: String? = null,
    val titleError: String? = null,
    val passwordError: String? = null,
) {
    val passwordStrength: PasswordStrength
        get() = calculatePasswordStrength(password)

    val isFormValid: Boolean
        get() = title.isNotBlank() && password.isNotBlank()
}

enum class PasswordStrength(val label: String, val score: Float) {
    EMPTY("", 0f),
    WEAK("Weak", 0.25f),
    FAIR("Fair", 0.5f),
    GOOD("Good", 0.75f),
    STRONG("Strong", 1f),
}

fun calculatePasswordStrength(password: String): PasswordStrength {
    if (password.isEmpty()) return PasswordStrength.EMPTY
    var score = 0
    if (password.length >= 8) score++
    if (password.length >= 12) score++
    if (password.any { it.isUpperCase() } && password.any { it.isLowerCase() }) score++
    if (password.any { it.isDigit() }) score++
    if (password.any { !it.isLetterOrDigit() }) score++
    if (password.length >= 16) score++
    return when {
        score <= 1 -> PasswordStrength.WEAK
        score <= 2 -> PasswordStrength.FAIR
        score <= 4 -> PasswordStrength.GOOD
        else -> PasswordStrength.STRONG
    }
}

@HiltViewModel
class VaultAddViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val entryRepository: EntryRepository,
) : ViewModel() {

    private val editEntryId: String? = savedStateHandle["entryId"]

    private val _uiState = MutableStateFlow(VaultAddUiState(isEditMode = editEntryId != null))
    val uiState: StateFlow<VaultAddUiState> = _uiState.asStateFlow()

    init {
        editEntryId?.let { id ->
            viewModelScope.launch {
                val entry = entryRepository.getById(id)
                if (entry != null) {
                    _uiState.update {
                        it.copy(
                            title = entry.title,
                            username = entry.username,
                            password = entry.password,
                            url = entry.url,
                            notes = entry.notes,
                            category = entry.category,
                            isFavorite = entry.isFavorite,
                        )
                    }
                }
            }
        }
    }

    fun onTitleChanged(title: String) {
        _uiState.update { it.copy(title = title, titleError = null) }
    }

    fun onUsernameChanged(username: String) {
        _uiState.update { it.copy(username = username) }
    }

    fun onPasswordChanged(password: String) {
        _uiState.update { it.copy(password = password, passwordError = null) }
    }

    fun onUrlChanged(url: String) {
        _uiState.update { it.copy(url = url) }
    }

    fun onNotesChanged(notes: String) {
        _uiState.update { it.copy(notes = notes) }
    }

    fun onCategoryChanged(category: EntryCategory) {
        _uiState.update { it.copy(category = category) }
    }

    fun onFavoriteToggled() {
        _uiState.update { it.copy(isFavorite = !it.isFavorite) }
    }

    fun togglePasswordVisibility() {
        _uiState.update { it.copy(isPasswordVisible = !it.isPasswordVisible) }
    }

    fun onGeneratedPasswordReceived(password: String) {
        _uiState.update { it.copy(password = password, passwordError = null) }
    }

    fun onErrorDismissed() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    fun save() {
        val state = _uiState.value

        // Validate
        var hasError = false
        if (state.title.isBlank()) {
            _uiState.update { it.copy(titleError = "Title is required") }
            hasError = true
        }
        if (state.password.isBlank()) {
            _uiState.update { it.copy(passwordError = "Password is required") }
            hasError = true
        }
        if (hasError) return

        _uiState.update { it.copy(isSaving = true) }

        viewModelScope.launch {
            try {
                val entry = VaultEntry(
                    id = editEntryId ?: java.util.UUID.randomUUID().toString(),
                    vaultId = "default",
                    title = state.title.trim(),
                    username = state.username.trim(),
                    password = state.password,
                    url = state.url.trim(),
                    notes = state.notes.trim(),
                    category = state.category,
                    isFavorite = state.isFavorite,
                )

                if (editEntryId != null) {
                    entryRepository.update(entry)
                } else {
                    entryRepository.insert(entry)
                }

                // Clear sensitive fields from UI state after successful save
                _uiState.update {
                    it.copy(password = "", notes = "", isSaving = false, isSaved = true)
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isSaving = false,
                        errorMessage = "Failed to save: ${e.message}",
                    )
                }
            }
        }
    }
}
