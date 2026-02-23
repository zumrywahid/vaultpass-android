package com.vaultpass.android.data.remote.sync

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Plaintext representation of a vault entry's fields.
 * This is the JSON structure that gets encrypted before being sent to the server.
 * The server NEVER sees this data in plaintext (zero-knowledge architecture).
 */
@Serializable
data class PlaintextEntryPayload(
    val title: String,
    val username: String,
    val password: String,
    val url: String = "",
    val notes: String = "",
    val category: String = "LOGIN",
    @SerialName("is_favorite") val isFavorite: Boolean = false,
)

/**
 * Represents a local vault entry prepared for sync.
 * Contains the entry ID, encrypted blob, and version metadata
 * needed to construct a [VaultEntryRequest] for the API.
 */
data class SyncableEntry(
    val entryId: String,
    val encryptedData: String,
    val version: Int,
    val deleted: Boolean = false,
)

/**
 * Represents a decrypted entry received from the server during sync.
 * The encrypted blob has been decrypted back into plaintext fields.
 */
data class DecryptedSyncEntry(
    val entryId: String,
    val payload: PlaintextEntryPayload,
    val version: Int,
    val updatedAt: String,
    val deleted: Boolean,
)
