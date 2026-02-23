package com.vaultpass.android.data.remote.sync

import com.vaultpass.android.data.crypto.CryptoManager
import com.vaultpass.android.data.remote.dto.VaultEntryRequest
import com.vaultpass.android.data.remote.dto.VaultEntryResponse
import kotlinx.serialization.json.Json
import java.util.Base64
import javax.crypto.SecretKey
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Handles end-to-end encryption for cloud sync.
 *
 * All vault entry data is encrypted client-side before transmission
 * and decrypted client-side after download. The server only ever sees
 * an opaque base64-encoded encrypted blob (zero-knowledge architecture).
 *
 * Wire format:
 *   1. Serialize entry fields to JSON ([PlaintextEntryPayload])
 *   2. Encrypt JSON bytes using AES-256-GCM via [CryptoManager]
 *   3. Base64-encode the [IV || ciphertext+tag] for transmission
 *
 * The same [SecretKey] (derived from the master password via Argon2id)
 * is used for both local vault encryption and sync encryption.
 */
@Singleton
class SyncEncryption @Inject constructor(
    private val cryptoManager: CryptoManager,
    private val json: Json,
) {

    /**
     * Encrypts a vault entry's plaintext fields into a base64-encoded blob
     * suitable for the server's `encrypted_data` field.
     *
     * @param payload The plaintext entry fields to encrypt.
     * @param key The AES-256 key derived from the master password.
     * @return Base64-encoded string of [IV || ciphertext+GCM-tag].
     */
    fun encryptPayload(payload: PlaintextEntryPayload, key: SecretKey): String {
        val jsonBytes = json.encodeToString(PlaintextEntryPayload.serializer(), payload)
            .toByteArray(Charsets.UTF_8)
        val encrypted = cryptoManager.encrypt(jsonBytes, key)
        return Base64.getEncoder().encodeToString(encrypted)
    }

    /**
     * Decrypts a base64-encoded encrypted blob from the server back into
     * plaintext entry fields.
     *
     * @param encryptedBase64 The base64-encoded encrypted data from the server.
     * @param key The AES-256 key derived from the master password.
     * @return The decrypted [PlaintextEntryPayload].
     * @throws javax.crypto.AEADBadTagException if the key is wrong or data is tampered.
     * @throws kotlinx.serialization.SerializationException if the decrypted data is malformed.
     */
    fun decryptPayload(encryptedBase64: String, key: SecretKey): PlaintextEntryPayload {
        val encrypted = Base64.getDecoder().decode(encryptedBase64)
        val decrypted = cryptoManager.decrypt(encrypted, key)
        val jsonString = String(decrypted, Charsets.UTF_8)
        return json.decodeFromString(PlaintextEntryPayload.serializer(), jsonString)
    }

    /**
     * Prepares a local vault entry for upload by encrypting its fields
     * into a [VaultEntryRequest] that the API client can send.
     *
     * @param entryId The unique entry identifier.
     * @param payload The plaintext fields to encrypt.
     * @param version The version number for conflict detection.
     * @param key The AES-256 key derived from the master password.
     * @param deleted Whether this entry has been soft-deleted.
     * @return A [VaultEntryRequest] ready for the sync API.
     */
    fun encryptForUpload(
        entryId: String,
        payload: PlaintextEntryPayload,
        version: Int,
        key: SecretKey,
        deleted: Boolean = false,
    ): VaultEntryRequest {
        val encryptedData = encryptPayload(payload, key)
        return VaultEntryRequest(
            entryId = entryId,
            encryptedData = encryptedData,
            version = version,
            deleted = deleted,
        )
    }

    /**
     * Decrypts a server response entry into its plaintext fields
     * with associated metadata.
     *
     * @param response The encrypted entry response from the server.
     * @param key The AES-256 key derived from the master password.
     * @return A [DecryptedSyncEntry] containing the decrypted fields and metadata.
     * @throws javax.crypto.AEADBadTagException if the key is wrong or data is tampered.
     */
    fun decryptFromDownload(
        response: VaultEntryResponse,
        key: SecretKey,
    ): DecryptedSyncEntry {
        val payload = decryptPayload(response.encryptedData, key)
        return DecryptedSyncEntry(
            entryId = response.entryId,
            payload = payload,
            version = response.version,
            updatedAt = response.updatedAt,
            deleted = response.deleted,
        )
    }

    /**
     * Batch-encrypts multiple entries for upload.
     *
     * @param entries List of [SyncableEntry]-like tuples to encrypt.
     * @param key The AES-256 key derived from the master password.
     * @return List of [VaultEntryRequest] objects ready for the sync API.
     */
    fun encryptBatchForUpload(
        entries: List<SyncableEntry>,
        key: SecretKey,
        payloadProvider: (String) -> PlaintextEntryPayload?,
    ): List<VaultEntryRequest> {
        return entries.mapNotNull { entry ->
            val payload = payloadProvider(entry.entryId) ?: return@mapNotNull null
            encryptForUpload(
                entryId = entry.entryId,
                payload = payload,
                version = entry.version,
                key = key,
                deleted = entry.deleted,
            )
        }
    }

    /**
     * Batch-decrypts multiple entries from the server.
     * Entries that fail decryption (tampered data, wrong key) are skipped
     * and reported via the [onError] callback.
     *
     * @param responses The encrypted entries from the server.
     * @param key The AES-256 key derived from the master password.
     * @param onError Callback invoked for each entry that fails decryption.
     * @return List of successfully decrypted entries.
     */
    fun decryptBatchFromDownload(
        responses: List<VaultEntryResponse>,
        key: SecretKey,
        onError: (entryId: String, exception: Exception) -> Unit = { _, _ -> },
    ): List<DecryptedSyncEntry> {
        return responses.mapNotNull { response ->
            try {
                decryptFromDownload(response, key)
            } catch (e: Exception) {
                onError(response.entryId, e)
                null
            }
        }
    }
}
