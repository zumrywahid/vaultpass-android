package com.vaultpass.android.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.vaultpass.android.data.local.entity.SyncMetadataEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SyncMetadataDao {

    @Query("SELECT * FROM sync_metadata WHERE id = 'default'")
    fun observe(): Flow<SyncMetadataEntity?>

    @Query("SELECT * FROM sync_metadata WHERE id = 'default'")
    suspend fun get(): SyncMetadataEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(metadata: SyncMetadataEntity)

    @Query("UPDATE sync_metadata SET last_synced_at = :timestamp WHERE id = 'default'")
    suspend fun updateLastSyncedAt(timestamp: Long)

    @Query("UPDATE sync_metadata SET pending_changes = pending_changes + 1 WHERE id = 'default'")
    suspend fun incrementPendingChanges()

    @Query("UPDATE sync_metadata SET pending_changes = 0 WHERE id = 'default'")
    suspend fun clearPendingChanges()

    @Query("UPDATE sync_metadata SET sync_status = :status, error_message = :errorMessage WHERE id = 'default'")
    suspend fun updateSyncStatus(status: String, errorMessage: String? = null)
}
