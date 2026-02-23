package com.vaultpass.android.data.repository

import com.vaultpass.android.data.local.dao.SyncMetadataDao
import com.vaultpass.android.data.local.entity.SyncMetadataEntity
import com.vaultpass.android.domain.model.SyncState
import com.vaultpass.android.domain.model.SyncStatus
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SyncRepositoryImpl @Inject constructor(
    private val syncMetadataDao: SyncMetadataDao,
) {

    fun observeSyncState(): Flow<SyncState> {
        return syncMetadataDao.observe().map { entity ->
            entity?.toDomain() ?: SyncState()
        }
    }

    suspend fun getSyncState(): SyncState {
        return syncMetadataDao.get()?.toDomain() ?: SyncState()
    }

    suspend fun updateLastSyncedAt(timestamp: Long) {
        ensureMetadataExists()
        syncMetadataDao.updateLastSyncedAt(timestamp)
    }

    suspend fun incrementPendingChanges() {
        ensureMetadataExists()
        syncMetadataDao.incrementPendingChanges()
    }

    suspend fun clearPendingChanges() {
        ensureMetadataExists()
        syncMetadataDao.clearPendingChanges()
    }

    suspend fun updateStatus(status: SyncStatus, errorMessage: String? = null) {
        ensureMetadataExists()
        syncMetadataDao.updateSyncStatus(status.name, errorMessage)
    }

    private suspend fun ensureMetadataExists() {
        if (syncMetadataDao.get() == null) {
            syncMetadataDao.upsert(SyncMetadataEntity())
        }
    }

    private fun SyncMetadataEntity.toDomain(): SyncState {
        return SyncState(
            status = try { SyncStatus.valueOf(syncStatus) } catch (_: Exception) { SyncStatus.IDLE },
            lastSyncedAt = lastSyncedAt,
            pendingChanges = pendingChanges,
            errorMessage = errorMessage,
        )
    }
}
