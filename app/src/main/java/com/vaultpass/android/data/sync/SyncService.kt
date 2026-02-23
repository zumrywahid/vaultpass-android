package com.vaultpass.android.data.sync

import com.vaultpass.android.data.crypto.SessionKeyHolder
import com.vaultpass.android.data.remote.ApiResult
import com.vaultpass.android.data.remote.SyncApiClient
import com.vaultpass.android.data.remote.dto.SyncRequest
import com.vaultpass.android.data.remote.dto.VaultEntryRequest
import com.vaultpass.android.data.remote.sync.DecryptedSyncEntry
import com.vaultpass.android.data.remote.sync.PlaintextEntryPayload
import com.vaultpass.android.data.remote.sync.SyncEncryption
import com.vaultpass.android.domain.model.EntryCategory
import com.vaultpass.android.domain.model.SyncState
import com.vaultpass.android.domain.model.SyncStatus
import com.vaultpass.android.domain.model.VaultEntry
import com.vaultpass.android.domain.repository.EntryRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SyncService @Inject constructor(
    private val syncApiClient: SyncApiClient,
    private val syncEncryption: SyncEncryption,
    private val entryRepository: EntryRepository,
    private val syncRepository: SyncRepository,
    private val sessionKeyHolder: SessionKeyHolder,
) {
    private val _syncState = MutableStateFlow(SyncState())
    val syncState: StateFlow<SyncState> = _syncState.asStateFlow()

    suspend fun sync(): SyncResult {
        if (_syncState.value.status == SyncStatus.SYNCING) {
            return SyncResult.AlreadySyncing
        }

        _syncState.update { it.copy(status = SyncStatus.SYNCING, errorMessage = null) }

        return try {
            val key = sessionKeyHolder.getKeyOrNull()
                ?: return failWith("Session locked. Authenticate first.")

            val localEntries = entryRepository.getAll()
            val lastSyncedAt = syncRepository.getLastSyncedAtServer()

            val encryptedRequests = localEntries.map { entry ->
                val payload = entry.toPayload()
                syncEncryption.encryptForUpload(
                    entryId = entry.id,
                    payload = payload,
                    version = 1,
                    key = key,
                )
            }

            val syncRequest = SyncRequest(
                lastSyncedAt = lastSyncedAt,
                entries = encryptedRequests,
            )

            when (val result = syncApiClient.sync(syncRequest)) {
                is ApiResult.Success -> {
                    val response = result.data
                    val decryptedEntries = syncEncryption.decryptBatchFromDownload(
                        responses = response.entries,
                        key = key,
                        onError = { entryId, _ -> },
                    )

                    mergeServerEntries(localEntries, decryptedEntries)

                    val now = System.currentTimeMillis()
                    syncRepository.updateLastSyncedAt(now, response.syncedAt)

                    _syncState.update {
                        SyncState(
                            status = SyncStatus.SUCCESS,
                            lastSyncedAt = now,
                            pendingChanges = 0,
                        )
                    }

                    SyncResult.Success(
                        uploaded = encryptedRequests.size,
                        downloaded = decryptedEntries.size,
                        skipped = response.skipped,
                    )
                }

                is ApiResult.HttpError -> failWith("Server error: ${result.code} - ${result.message}")
                is ApiResult.NetworkError -> {
                    _syncState.update {
                        it.copy(status = SyncStatus.OFFLINE, errorMessage = "No network connection")
                    }
                    SyncResult.NetworkError(result.exception)
                }
            }
        } catch (e: Exception) {
            failWith("Sync failed: ${e.message}")
        }
    }

    private suspend fun mergeServerEntries(
        localEntries: List<VaultEntry>,
        serverEntries: List<DecryptedSyncEntry>,
    ) {
        val localById = localEntries.associateBy { it.id }

        for (serverEntry in serverEntries) {
            if (serverEntry.deleted) {
                if (localById.containsKey(serverEntry.entryId)) {
                    entryRepository.delete(serverEntry.entryId)
                }
                continue
            }

            val localEntry = localById[serverEntry.entryId]
            if (localEntry == null) {
                entryRepository.insert(serverEntry.toDomainEntry())
            } else {
                // Client-wins conflict resolution: only update from server
                // if server version is newer than local
                if (serverEntry.version > 1) {
                    entryRepository.update(serverEntry.toDomainEntry())
                }
            }
        }
    }

    private fun failWith(message: String): SyncResult.Error {
        _syncState.update {
            it.copy(status = SyncStatus.ERROR, errorMessage = message)
        }
        return SyncResult.Error(message)
    }

    fun resetState() {
        _syncState.value = SyncState()
    }
}

sealed class SyncResult {
    data class Success(
        val uploaded: Int,
        val downloaded: Int,
        val skipped: Int,
    ) : SyncResult()

    data class Error(val message: String) : SyncResult()
    data class NetworkError(val exception: Throwable) : SyncResult()
    data object AlreadySyncing : SyncResult()
}

private fun VaultEntry.toPayload(): PlaintextEntryPayload {
    return PlaintextEntryPayload(
        title = title,
        username = username,
        password = password,
        url = url,
        notes = notes,
        category = category.name,
        isFavorite = isFavorite,
    )
}

private fun DecryptedSyncEntry.toDomainEntry(): VaultEntry {
    return VaultEntry(
        id = entryId,
        vaultId = "default",
        title = payload.title,
        username = payload.username,
        password = payload.password,
        url = payload.url,
        notes = payload.notes,
        category = try {
            EntryCategory.valueOf(payload.category)
        } catch (_: IllegalArgumentException) {
            EntryCategory.LOGIN
        },
        isFavorite = payload.isFavorite,
    )
}
