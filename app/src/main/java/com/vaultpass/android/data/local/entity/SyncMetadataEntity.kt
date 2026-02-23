package com.vaultpass.android.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "sync_metadata")
data class SyncMetadataEntity(
    @PrimaryKey
    val id: String = "default",
    @ColumnInfo(name = "last_synced_at")
    val lastSyncedAt: Long? = null,
    @ColumnInfo(name = "pending_changes")
    val pendingChanges: Int = 0,
    @ColumnInfo(name = "sync_status")
    val syncStatus: String = "IDLE",
    @ColumnInfo(name = "error_message")
    val errorMessage: String? = null,
)
