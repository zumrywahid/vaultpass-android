package com.vaultpass.android.ui.vault

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vaultpass.android.data.clipboard.SecureClipboardManager
import com.vaultpass.android.domain.model.VaultEntry
import com.vaultpass.android.domain.repository.EntryRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class VaultDetailUiState(
    val entry: VaultEntry? = null,
    val isLoading: Boolean = true,
    val isPasswordVisible: Boolean = false,
    val showDeleteConfirmation: Boolean = false,
    val errorMessage: String? = null,
    val isDeleted: Boolean = false,
    val clipboardMessage: String? = null,
)

@HiltViewModel
class VaultDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val entryRepository: EntryRepository,
    private val secureClipboardManager: SecureClipboardManager,
) : ViewModel() {

    private val entryId: String = checkNotNull(savedStateHandle["entryId"])

    private val isPasswordVisible = MutableStateFlow(false)
    private val showDeleteConfirmation = MutableStateFlow(false)
    private val errorMessage = MutableStateFlow<String?>(null)
    private val isDeleted = MutableStateFlow(false)
    private val clipboardMessage = MutableStateFlow<String?>(null)
    private val isLoading = MutableStateFlow(true)

    val uiState: StateFlow<VaultDetailUiState> = combine(
        entryRepository.observeById(entryId),
        isPasswordVisible,
        showDeleteConfirmation,
        errorMessage,
        isDeleted,
        clipboardMessage,
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        VaultDetailUiState(
            entry = values[0] as VaultEntry?,
            isPasswordVisible = values[1] as Boolean,
            showDeleteConfirmation = values[2] as Boolean,
            errorMessage = values[3] as String?,
            isDeleted = values[4] as Boolean,
            clipboardMessage = values[5] as String?,
            isLoading = false,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = VaultDetailUiState(),
    )

    fun togglePasswordVisibility() {
        isPasswordVisible.value = !isPasswordVisible.value
    }

    fun onDeleteRequested() {
        showDeleteConfirmation.value = true
    }

    fun onDeleteDismissed() {
        showDeleteConfirmation.value = false
    }

    fun onDeleteConfirmed() {
        showDeleteConfirmation.value = false
        viewModelScope.launch {
            try {
                entryRepository.delete(entryId)
                isDeleted.value = true
            } catch (e: Exception) {
                errorMessage.value = "Failed to delete entry: ${e.message}"
            }
        }
    }

    fun copyField(fieldName: String, value: String) {
        secureClipboardManager.copyToClipboard(fieldName, value)
        clipboardMessage.value = "$fieldName copied to clipboard"
    }

    fun onClipboardMessageDismissed() {
        clipboardMessage.value = null
    }

    fun onErrorDismissed() {
        errorMessage.value = null
    }
}
