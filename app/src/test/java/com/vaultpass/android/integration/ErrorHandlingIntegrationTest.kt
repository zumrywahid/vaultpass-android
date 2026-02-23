package com.vaultpass.android.integration

import com.vaultpass.android.data.crypto.CryptoManager
import com.vaultpass.android.data.crypto.SecureRandomProvider
import com.vaultpass.android.data.crypto.SessionKeyHolder
import com.vaultpass.android.data.remote.ApiResult
import com.vaultpass.android.data.remote.SyncApiClient
import com.vaultpass.android.data.remote.dto.SyncResponse
import com.vaultpass.android.data.remote.dto.VaultEntryResponse
import com.vaultpass.android.data.remote.sync.PlaintextEntryPayload
import com.vaultpass.android.data.remote.sync.SyncEncryption
import com.vaultpass.android.data.remote.sync.SyncResult
import com.vaultpass.android.data.remote.sync.SyncService
import com.vaultpass.android.data.repository.SyncRepositoryImpl
import com.vaultpass.android.domain.model.SyncState
import com.vaultpass.android.domain.repository.EntryRepository
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.IOException
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey

/**
 * Integration tests for error handling across the sync pipeline.
 *
 * Verifies graceful behavior under network failures, invalid server data,
 * malformed encrypted blobs, and edge cases. Uses real CryptoManager
 * and SyncEncryption to test actual error propagation paths.
 */
class ErrorHandlingIntegrationTest {

    private lateinit var cryptoManager: CryptoManager
    private lateinit var syncEncryption: SyncEncryption
    private lateinit var syncApiClient: SyncApiClient
    private lateinit var entryRepository: EntryRepository
    private lateinit var syncRepository: SyncRepositoryImpl
    private lateinit var sessionKeyHolder: SessionKeyHolder
    private lateinit var syncService: SyncService
    private lateinit var testKey: SecretKey
    private lateinit var json: Json

    @Before
    fun setup() {
        val secureRandomProvider = SecureRandomProvider()
        cryptoManager = CryptoManager(secureRandomProvider)
        json = Json { ignoreUnknownKeys = true; isLenient = true }
        syncEncryption = SyncEncryption(cryptoManager, json)

        val keyGen = KeyGenerator.getInstance("AES")
        keyGen.init(256)
        testKey = keyGen.generateKey()

        sessionKeyHolder = SessionKeyHolder()
        sessionKeyHolder.setKey(testKey)

        syncApiClient = mockk()
        entryRepository = mockk()
        syncRepository = mockk(relaxed = true)

        syncService = SyncService(
            syncApiClient = syncApiClient,
            syncEncryption = syncEncryption,
            entryRepository = entryRepository,
            syncRepository = syncRepository,
            sessionKeyHolder = sessionKeyHolder,
        )
    }

    @Test
    fun `network error returns SyncResult Error with descriptive message`() = runTest {
        coEvery { entryRepository.getAll() } returns emptyList()
        coEvery { syncRepository.getSyncState() } returns SyncState()
        coEvery { syncApiClient.sync(any()) } returns ApiResult.NetworkError(
            IOException("Unable to resolve host api.vaultpass.io")
        )

        val result = syncService.sync()

        assertTrue(result is SyncResult.Error)
        val error = result as SyncResult.Error
        assertTrue(error.message.contains("Network unavailable"))
    }

    @Test
    fun `HTTP 401 unauthorized returns error`() = runTest {
        coEvery { entryRepository.getAll() } returns emptyList()
        coEvery { syncRepository.getSyncState() } returns SyncState()
        coEvery { syncApiClient.sync(any()) } returns ApiResult.HttpError(
            code = 401,
            message = "Unauthorized: token expired",
        )

        val result = syncService.sync()

        assertTrue(result is SyncResult.Error)
        val error = result as SyncResult.Error
        assertTrue(error.message.contains("401"))
    }

    @Test
    fun `HTTP 500 server error returns error`() = runTest {
        coEvery { entryRepository.getAll() } returns emptyList()
        coEvery { syncRepository.getSyncState() } returns SyncState()
        coEvery { syncApiClient.sync(any()) } returns ApiResult.HttpError(
            code = 500,
            message = "Internal Server Error",
        )

        val result = syncService.sync()

        assertTrue(result is SyncResult.Error)
        val error = result as SyncResult.Error
        assertTrue(error.message.contains("500"))
    }

    @Test
    fun `invalid base64 in encrypted data is handled gracefully`() {
        try {
            syncEncryption.decryptPayload("not-valid-base64!!!", testKey)
            assertTrue("Should have thrown on invalid base64", false)
        } catch (_: Exception) {
            // Expected: IllegalArgumentException from Base64 decoder
        }
    }

    @Test
    fun `empty encrypted data string throws on decrypt`() {
        try {
            syncEncryption.decryptPayload("", testKey)
            assertTrue("Should have thrown on empty data", false)
        } catch (_: Exception) {
            // Expected: error from Base64 or CryptoManager
        }
    }

    @Test
    fun `truncated ciphertext (too short for IV plus tag) throws on decrypt`() {
        // AES-256-GCM requires at least 12 bytes IV + 16 bytes tag = 28 bytes
        val tooShort = java.util.Base64.getEncoder().encodeToString(ByteArray(10))

        try {
            syncEncryption.decryptPayload(tooShort, testKey)
            assertTrue("Should have thrown on truncated ciphertext", false)
        } catch (_: Exception) {
            // Expected: CryptoManager should reject short ciphertext
        }
    }

    @Test
    fun `batch decrypt skips corrupted entries and reports errors`() {
        val validPayload = PlaintextEntryPayload("Valid", "user", "pass")
        val validEncrypted = syncEncryption.encryptPayload(validPayload, testKey)

        val responses = listOf(
            VaultEntryResponse(
                entryId = "valid-1",
                encryptedData = validEncrypted,
                version = 1,
                updatedAt = "2026-02-23T12:00:00Z",
            ),
            VaultEntryResponse(
                entryId = "corrupted-1",
                encryptedData = "YWJj", // "abc" - valid base64 but invalid ciphertext
                version = 1,
                updatedAt = "2026-02-23T12:00:00Z",
            ),
            VaultEntryResponse(
                entryId = "valid-2",
                encryptedData = syncEncryption.encryptPayload(
                    PlaintextEntryPayload("Valid 2", "user2", "pass2"),
                    testKey,
                ),
                version = 2,
                updatedAt = "2026-02-23T13:00:00Z",
            ),
            VaultEntryResponse(
                entryId = "corrupted-2",
                encryptedData = "bm90LWVuY3J5cHRlZA==", // "not-encrypted" - valid base64
                version = 1,
                updatedAt = "2026-02-23T12:00:00Z",
            ),
        )

        val errors = mutableListOf<String>()
        val decrypted = syncEncryption.decryptBatchFromDownload(
            responses = responses,
            key = testKey,
            onError = { entryId, _ -> errors.add(entryId) },
        )

        // Only 2 valid entries should be returned
        assertEquals(2, decrypted.size)
        assertEquals("valid-1", decrypted[0].entryId)
        assertEquals("valid-2", decrypted[1].entryId)

        // 2 corrupted entries should be reported
        assertEquals(2, errors.size)
        assertTrue(errors.contains("corrupted-1"))
        assertTrue(errors.contains("corrupted-2"))
    }

    @Test
    fun `sync with mix of valid and corrupted server entries processes correctly`() = runTest {
        coEvery { entryRepository.getAll() } returns emptyList()
        coEvery { syncRepository.getSyncState() } returns SyncState()

        val validPayload = PlaintextEntryPayload("Valid Entry", "user", "pass")
        val validEncrypted = syncEncryption.encryptPayload(validPayload, testKey)

        coEvery { syncApiClient.sync(any()) } returns ApiResult.Success(
            SyncResponse(
                syncedAt = "2026-02-23T12:00:00Z",
                entries = listOf(
                    VaultEntryResponse(
                        entryId = "valid-1",
                        encryptedData = validEncrypted,
                        version = 1,
                        updatedAt = "2026-02-23T12:00:00Z",
                    ),
                    VaultEntryResponse(
                        entryId = "bad-1",
                        encryptedData = "AAAA",
                        version = 1,
                        updatedAt = "2026-02-23T12:00:00Z",
                    ),
                    VaultEntryResponse(
                        entryId = "bad-2",
                        encryptedData = "invalidbase64!!!",
                        version = 1,
                        updatedAt = "2026-02-23T12:00:00Z",
                    ),
                ),
            )
        )

        coEvery { entryRepository.getById("valid-1") } returns null
        coEvery { entryRepository.insert(any()) } returns Unit

        val result = syncService.sync()

        assertTrue(result is SyncResult.Success)
        val success = result as SyncResult.Success
        assertEquals(1, success.merged)
        assertEquals(2, success.decryptionErrors)
    }

    @Test
    fun `sync handles empty server response correctly`() = runTest {
        coEvery { entryRepository.getAll() } returns emptyList()
        coEvery { syncRepository.getSyncState() } returns SyncState()
        coEvery { syncApiClient.sync(any()) } returns ApiResult.Success(
            SyncResponse(
                syncedAt = "2026-02-23T12:00:00Z",
                entries = emptyList(),
            )
        )

        val result = syncService.sync()

        assertTrue(result is SyncResult.Success)
        val success = result as SyncResult.Success
        assertEquals(0, success.uploaded)
        assertEquals(0, success.downloaded)
        assertEquals(0, success.merged)
        assertEquals(0, success.decryptionErrors)
    }

    @Test
    fun `encrypted data tampered after encryption is detected by GCM`() {
        val payload = PlaintextEntryPayload("Test", "user", "pass")
        val encrypted = syncEncryption.encryptPayload(payload, testKey)

        // Decode, tamper, re-encode
        val rawBytes = java.util.Base64.getDecoder().decode(encrypted)
        // Flip a byte in the ciphertext portion (after the 12-byte IV)
        if (rawBytes.size > 15) {
            rawBytes[14] = (rawBytes[14].toInt() xor 0xFF).toByte()
        }
        val tampered = java.util.Base64.getEncoder().encodeToString(rawBytes)

        try {
            syncEncryption.decryptPayload(tampered, testKey)
            assertTrue("Should have thrown - tampered data", false)
        } catch (_: Exception) {
            // Expected: AEADBadTagException - GCM detects tampering
        }
    }

    @Test
    fun `IV tampered after encryption is detected by GCM`() {
        val payload = PlaintextEntryPayload("Test", "user", "pass")
        val encrypted = syncEncryption.encryptPayload(payload, testKey)

        // Decode, tamper the IV (first 12 bytes), re-encode
        val rawBytes = java.util.Base64.getDecoder().decode(encrypted)
        rawBytes[0] = (rawBytes[0].toInt() xor 0xFF).toByte()
        val tampered = java.util.Base64.getEncoder().encodeToString(rawBytes)

        try {
            syncEncryption.decryptPayload(tampered, testKey)
            assertTrue("Should have thrown - tampered IV", false)
        } catch (_: Exception) {
            // Expected: AEADBadTagException - GCM detects wrong IV
        }
    }
}
