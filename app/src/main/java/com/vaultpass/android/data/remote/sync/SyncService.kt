package com.vaultpass.android.data.remote.sync

import com.vaultpass.android.data.crypto.SessionKeyHolder
import com.vaultpass.android.data.remote.ApiResult
import com.vaultpass.android.data.remote.SyncApiClient
import com.vaultpass.android.data.remote.dto.SyncRequest
import com.vaultpass.android.data.remote.dto.VaultEntryRequest
import com.vaultpass.android.data.repository.SyncRepositoryImpl
import com.vaultpass.android.domain.model.SyncState
import com.vaultpass.android.domain.model.SyncStatus
import com.vaultpass.android.domain.model.VaultEntry
import com.vaultpass.android.domain.repository.EntryRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Orchestrates vault synchronization between the local Room database
 * and the remote VaultPass Go backend.
 *
 * Sync flow:
 *   1. Read all local entries that need syncing
 *   2. Encrypt each entry's plaintext fields using [SyncEncryption]
 *   3. Upload encrypted entries via [SyncApiClient.sync]
 *   4. Decrypt server-returned entries
 *   5. Merge into local database (client-wins conflict resolution)
 *   6. Update sync metadata (last synced timestamp, pending changes)
 *
 * Thread safety: A [Mutex] prevents concurrent sync operations.
 */
@Singleton
class SyncService @Inject constructor(
    private val syncApiClient: SyncApiClient,
    private val syncEncryption: SyncEncryption,
    private val entryRepository: EntryRepository,
    private val syncRepository: SyncRepositoryImpl,
    private val sessionKeyHolder: SessionKeyHolder,
) {

    private val syncMutex = Mutex()

    /**
     * Observes the current sync state as a Flow.
     * UI can collect this to display sync progress.
     */
    fun observeSyncState(): Flow<SyncState> = syncRepository.observeSyncState()

    /**
     * Returns the current sync state snapshot.
     */
    suspend fun getSyncState(): SyncState = syncRepository.getSyncState()

    /**
     * Executes a full sync cycle.
     *
     * @return [SyncResult] indicating what happened during sync.
     */
    suspend fun sync(): SyncResult {
        // Prevent concurrent syncs
        if (!syncMutex.tryLock()) {
            return SyncResult.AlreadySyncing
        }

        return try {
            executeSyncInternal()
        } finally {
            syncMutex.unlock()
        }
    }

    /**
     * Notifies the sync system that a local change occurred.
     * Increments the pending changes counter.
     */
    suspend fun onLocalChange() {
        syncRepository.incrementPendingChanges()
    }

    private suspend fun executeSyncInternal(): SyncResult {
        val key = sessionKeyHolder.getKeyOrNull()
            ?: return SyncResult.Error("Session locked. Authenticate first.")

        syncRepository.updateStatus(SyncStatus.SYNCING)

        // 1. Get current sync state for last_synced_at
        val currentState = syncRepository.getSyncState()
        val lastSyncedAt = currentState.lastSyncedAt?.let { formatTimestamp(it) }

        // 2. Gather all local entries to upload
        val localEntries = entryRepository.getAll()
        val uploadRequests = localEntries.map { entry ->
            syncEncryption.encryptForUpload(
                entryId = entry.id,
                payload = entry.toPlaintextPayload(),
                version = 1, // Version tracking will be enhanced in future iterations
                key = key,
            )
        }

        // 3. Execute sync request
        val syncRequest = SyncRequest(
            lastSyncedAt = lastSyncedAt,
            entries = uploadRequests,
        )

        val result = syncApiClient.sync(syncRequest)

        return when (result) {
            is ApiResult.Success -> {
                val response = result.data

                // 4. Decrypt server entries
                val decryptionErrors = mutableListOf<String>()
                val serverEntries = syncEncryption.decryptBatchFromDownload(
                    responses = response.entries,
                    key = key,
                    onError = { entryId, _ -> decryptionErrors.add(entryId) },
                )

                // 5. Merge server entries into local database (client-wins)
                var mergedCount = 0
                for (serverEntry in serverEntries) {
                    val localEntry = entryRepository.getById(serverEntry.entryId)

                    if (serverEntry.deleted) {
                        // Server says deleted — remove locally
                        if (localEntry != null) {
                            entryRepository.delete(serverEntry.entryId)
                            mergedCount++
                        }
                    } else if (localEntry == null) {
                        // New entry from server — insert locally
                        val domainEntry = serverEntry.toDomainEntry()
                        entryRepository.insert(domainEntry)
                        mergedCount++
                    } else {
                        // Entry exists locally — client-wins, skip server version
                        // (In future: compare versions for smarter conflict resolution)
                    }
                }

                // 6. Update sync metadata
                val syncedAtMillis = parseTimestamp(response.syncedAt)
                syncRepository.updateLastSyncedAt(syncedAtMillis)
                syncRepository.clearPendingChanges()
                syncRepository.updateStatus(SyncStatus.SUCCESS)

                SyncResult.Success(
                    uploaded = uploadRequests.size,
                    downloaded = serverEntries.size,
                    merged = mergedCount,
                    skipped = response.skipped,
                    decryptionErrors = decryptionErrors.size,
                )
            }

            is ApiResult.HttpError -> {
                val message = "Sync failed: ${result.message} (${result.code})"
                syncRepository.updateStatus(SyncStatus.ERROR, message)
                SyncResult.Error(message)
            }

            is ApiResult.NetworkError -> {
                syncRepository.updateStatus(SyncStatus.OFFLINE)
                SyncResult.Error("Network unavailable: ${result.exception.message}")
            }
        }
    }

    private fun formatTimestamp(millis: Long): String {
        return Instant.ofEpochMilli(millis)
            .atOffset(ZoneOffset.UTC)
            .format(DateTimeFormatter.ISO_INSTANT)
    }

    private fun parseTimestamp(iso: String): Long {
        return try {
            Instant.parse(iso).toEpochMilli()
        } catch (_: Exception) {
            System.currentTimeMillis()
        }
    }
}

/**
 * Extension to convert a domain [VaultEntry] to a [PlaintextEntryPayload]
 * for encryption before sync upload.
 */
private fun VaultEntry.toPlaintextPayload(): PlaintextEntryPayload {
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

/**
 * Extension to convert a [DecryptedSyncEntry] from the server
 * into a domain [VaultEntry] for local storage.
 */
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
            com.vaultpass.android.domain.model.EntryCategory.valueOf(payload.category)
        } catch (_: Exception) {
            com.vaultpass.android.domain.model.EntryCategory.OTHER
        },
        isFavorite = payload.isFavorite,
        syncedAt = System.currentTimeMillis(),
    )
}

/**
 * Sealed class representing the outcome of a sync operation.
 */
sealed class SyncResult {
    data class Success(
        val uploaded: Int,
        val downloaded: Int,
        val merged: Int,
        val skipped: Int,
        val decryptionErrors: Int,
    ) : SyncResult()

    data class Error(val message: String) : SyncResult()
    data object AlreadySyncing : SyncResult()
}
