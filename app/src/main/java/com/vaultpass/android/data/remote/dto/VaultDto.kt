package com.vaultpass.android.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class VaultEntryRequest(
    @SerialName("entry_id") val entryId: String,
    @SerialName("encrypted_data") val encryptedData: String,
    val version: Int,
    val deleted: Boolean = false,
)

@Serializable
data class VaultEntryResponse(
    @SerialName("entry_id") val entryId: String,
    @SerialName("encrypted_data") val encryptedData: String,
    val version: Int,
    @SerialName("updated_at") val updatedAt: String,
    val deleted: Boolean = false,
)

@Serializable
data class SyncRequest(
    @SerialName("last_synced_at") val lastSyncedAt: String? = null,
    val entries: List<VaultEntryRequest>,
)

@Serializable
data class SyncResponse(
    @SerialName("synced_at") val syncedAt: String,
    val entries: List<VaultEntryResponse>,
    val skipped: Int = 0,
)
