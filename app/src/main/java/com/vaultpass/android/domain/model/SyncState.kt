package com.vaultpass.android.domain.model

data class SyncState(
    val status: SyncStatus = SyncStatus.IDLE,
    val lastSyncedAt: Long? = null,
    val pendingChanges: Int = 0,
    val errorMessage: String? = null,
)

enum class SyncStatus {
    IDLE,
    SYNCING,
    SUCCESS,
    ERROR,
    OFFLINE,
}
