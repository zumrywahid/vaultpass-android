package com.vaultpass.android.ui.vault

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vaultpass.android.domain.model.EntryCategory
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

data class VaultListUiState(
    val entries: List<VaultEntry> = emptyList(),
    val searchQuery: String = "",
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
    val selectedCategory: EntryCategory? = null,
    val showDeleteConfirmation: VaultEntry? = null,
)

@HiltViewModel
class VaultListViewModel @Inject constructor(
    private val entryRepository: EntryRepository,
) : ViewModel() {

    private val searchQuery = MutableStateFlow("")
    private val selectedCategory = MutableStateFlow<EntryCategory?>(null)
    private val isLoading = MutableStateFlow(true)
    private val errorMessage = MutableStateFlow<String?>(null)
    private val showDeleteConfirmation = MutableStateFlow<VaultEntry?>(null)

    val uiState: StateFlow<VaultListUiState> = combine(
        entryRepository.search(""),
        searchQuery,
        selectedCategory,
        isLoading,
        errorMessage,
        showDeleteConfirmation,
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val allEntries = values[0] as List<VaultEntry>
        val query = values[1] as String
        val category = values[2] as EntryCategory?
        val loading = values[3] as Boolean
        val error = values[4] as String?
        val deleteConfirm = values[5] as VaultEntry?

        val filtered = allEntries
            .filter { entry ->
                if (query.isBlank()) true
                else entry.title.contains(query, ignoreCase = true) ||
                    entry.username.contains(query, ignoreCase = true) ||
                    entry.url.contains(query, ignoreCase = true)
            }
            .filter { entry ->
                category == null || entry.category == category
            }

        VaultListUiState(
            entries = filtered,
            searchQuery = query,
            isLoading = loading,
            errorMessage = error,
            selectedCategory = category,
            showDeleteConfirmation = deleteConfirm,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = VaultListUiState(),
    )

    init {
        viewModelScope.launch {
            isLoading.value = false
        }
    }

    fun onSearchQueryChanged(query: String) {
        searchQuery.value = query
    }

    fun onCategorySelected(category: EntryCategory?) {
        selectedCategory.value = category
    }

    fun onDeleteRequested(entry: VaultEntry) {
        showDeleteConfirmation.value = entry
    }

    fun onDeleteDismissed() {
        showDeleteConfirmation.value = null
    }

    fun onDeleteConfirmed() {
        val entry = showDeleteConfirmation.value ?: return
        showDeleteConfirmation.value = null
        viewModelScope.launch {
            try {
                entryRepository.delete(entry.id)
            } catch (e: Exception) {
                errorMessage.value = "Failed to delete entry: ${e.message}"
            }
        }
    }

    fun onErrorDismissed() {
        errorMessage.value = null
    }
}
