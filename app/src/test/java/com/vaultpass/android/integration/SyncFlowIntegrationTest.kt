package com.vaultpass.android.integration

import com.vaultpass.android.data.crypto.CryptoManager
import com.vaultpass.android.data.crypto.SecureRandomProvider
import com.vaultpass.android.data.crypto.SessionKeyHolder
import com.vaultpass.android.data.remote.ApiResult
import com.vaultpass.android.data.remote.SyncApiClient
import com.vaultpass.android.data.remote.dto.SyncRequest
import com.vaultpass.android.data.remote.dto.SyncResponse
import com.vaultpass.android.data.remote.dto.VaultEntryResponse
import com.vaultpass.android.data.remote.sync.DecryptedSyncEntry
import com.vaultpass.android.data.remote.sync.PlaintextEntryPayload
import com.vaultpass.android.data.remote.sync.SyncEncryption
import com.vaultpass.android.data.remote.sync.SyncResult
import com.vaultpass.android.data.remote.sync.SyncService
import com.vaultpass.android.data.repository.SyncRepositoryImpl
import com.vaultpass.android.domain.model.EntryCategory
import com.vaultpass.android.domain.model.SyncState
import com.vaultpass.android.domain.model.VaultEntry
import com.vaultpass.android.domain.repository.EntryRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey

/**
 * Integration tests that verify the full sync flow:
 * local entries -> encrypt -> API upload -> receive server changes -> decrypt -> merge
 *
 * Uses real CryptoManager and SyncEncryption (not mocked) to verify
 * the actual encryption/decryption roundtrip through the sync pipeline.
 */
class SyncFlowIntegrationTest {

    private lateinit var syncApiClient: SyncApiClient
    private lateinit var entryRepository: EntryRepository
    private lateinit var syncRepository: SyncRepositoryImpl
    private lateinit var sessionKeyHolder: SessionKeyHolder
    private lateinit var syncService: SyncService

    // Real implementations (not mocked)
    private lateinit var cryptoManager: CryptoManager
    private lateinit var syncEncryption: SyncEncryption
    private lateinit var testKey: SecretKey
    private lateinit var json: Json

    @Before
    fun setup() {
        // Real crypto and encryption - test the actual encryption pipeline
        val secureRandomProvider = SecureRandomProvider()
        cryptoManager = CryptoManager(secureRandomProvider)
        json = Json { ignoreUnknownKeys = true; isLenient = true }
        syncEncryption = SyncEncryption(cryptoManager, json)

        // Generate test key
        val keyGen = KeyGenerator.getInstance("AES")
        keyGen.init(256)
        testKey = keyGen.generateKey()

        // Mock external dependencies
        syncApiClient = mockk()
        entryRepository = mockk()
        syncRepository = mockk(relaxed = true)
        sessionKeyHolder = mockk()
        every { sessionKeyHolder.getKeyOrNull() } returns testKey

        syncService = SyncService(
            syncApiClient = syncApiClient,
            syncEncryption = syncEncryption,
            entryRepository = entryRepository,
            syncRepository = syncRepository,
            sessionKeyHolder = sessionKeyHolder,
        )
    }

    @Test
    fun `full sync roundtrip - local entries are encrypted, uploaded, and server entries are decrypted`() = runTest {
        // Setup: local entry to upload
        val localEntry = VaultEntry(
            id = "entry-1",
            vaultId = "default",
            title = "GitHub",
            username = "dev@github.com",
            password = "GitHubP@ss123!",
            url = "https://github.com",
            notes = "Work account",
            category = EntryCategory.LOGIN,
            isFavorite = true,
        )
        coEvery { entryRepository.getAll() } returns listOf(localEntry)
        coEvery { syncRepository.getSyncState() } returns SyncState()

        // Capture the sync request to verify encryption
        val requestSlot = slot<SyncRequest>()

        // Simulate server returning a different encrypted entry
        val serverPayload = PlaintextEntryPayload(
            title = "AWS Console",
            username = "admin@aws.com",
            password = "AWSsecret456!",
            url = "https://console.aws.amazon.com",
            category = "LOGIN",
        )
        val serverEncrypted = syncEncryption.encryptPayload(serverPayload, testKey)

        coEvery { syncApiClient.sync(capture(requestSlot)) } returns ApiResult.Success(
            SyncResponse(
                syncedAt = "2026-02-01T12:00:00Z",
                entries = listOf(
                    VaultEntryResponse(
                        entryId = "server-entry-1",
                        encryptedData = serverEncrypted,
                        version = 1,
                        updatedAt = "2026-02-01T12:00:00Z",
                    )
                ),
            )
        )

        // Server entry doesn't exist locally
        coEvery { entryRepository.getById("server-entry-1") } returns null
        coEvery { entryRepository.insert(any()) } returns Unit

        // Execute sync
        val result = syncService.sync()

        // Verify result
        assertTrue(result is SyncResult.Success)
        val success = result as SyncResult.Success
        assertEquals(1, success.uploaded)
        assertEquals(1, success.downloaded)
        assertEquals(1, success.merged)

        // Verify the uploaded entry was encrypted (not plaintext)
        val uploadedEntries = requestSlot.captured.entries
        assertEquals(1, uploadedEntries.size)
        assertEquals("entry-1", uploadedEntries[0].entryId)
        assertFalse(uploadedEntries[0].encryptedData.contains("GitHubP@ss123!"))

        // Verify we can decrypt what was uploaded
        val decryptedUpload = syncEncryption.decryptPayload(uploadedEntries[0].encryptedData, testKey)
        assertEquals("GitHub", decryptedUpload.title)
        assertEquals("dev@github.com", decryptedUpload.username)
        assertEquals("GitHubP@ss123!", decryptedUpload.password)

        // Verify the server entry was correctly decrypted and inserted
        coVerify {
            entryRepository.insert(match {
                it.id == "server-entry-1" &&
                    it.title == "AWS Console" &&
                    it.username == "admin@aws.com" &&
                    it.password == "AWSsecret456!"
            })
        }
    }

    @Test
    fun `sync handles mixed encrypted entries from multiple clients`() = runTest {
        coEvery { entryRepository.getAll() } returns emptyList()
        coEvery { syncRepository.getSyncState() } returns SyncState()

        // Simulate multiple entries from server, encrypted with same key
        val entries = listOf(
            PlaintextEntryPayload("Netflix", "viewer@mail.com", "NetflixP@ss", category = "LOGIN"),
            PlaintextEntryPayload("Bank", "john@bank.com", "BankSecure789", category = "LOGIN"),
        )
        val encryptedEntries = entries.mapIndexed { i, payload ->
            VaultEntryResponse(
                entryId = "server-$i",
                encryptedData = syncEncryption.encryptPayload(payload, testKey),
                version = 1,
                updatedAt = "2026-02-01T12:00:00Z",
            )
        }

        coEvery { syncApiClient.sync(any()) } returns ApiResult.Success(
            SyncResponse(
                syncedAt = "2026-02-01T12:00:00Z",
                entries = encryptedEntries,
            )
        )
        coEvery { entryRepository.getById(any()) } returns null
        coEvery { entryRepository.insert(any()) } returns Unit

        val result = syncService.sync()

        assertTrue(result is SyncResult.Success)
        assertEquals(2, (result as SyncResult.Success).merged)

        coVerify(exactly = 2) { entryRepository.insert(any()) }
    }

    @Test
    fun `sync with tampered server data skips corrupted entries`() = runTest {
        coEvery { entryRepository.getAll() } returns emptyList()
        coEvery { syncRepository.getSyncState() } returns SyncState()

        // One valid entry, one with corrupted encrypted data
        val validPayload = PlaintextEntryPayload("Valid", "user", "pass")
        val validEncrypted = syncEncryption.encryptPayload(validPayload, testKey)

        coEvery { syncApiClient.sync(any()) } returns ApiResult.Success(
            SyncResponse(
                syncedAt = "2026-02-01T12:00:00Z",
                entries = listOf(
                    VaultEntryResponse(
                        entryId = "valid-1",
                        encryptedData = validEncrypted,
                        version = 1,
                        updatedAt = "2026-02-01T12:00:00Z",
                    ),
                    VaultEntryResponse(
                        entryId = "corrupted-1",
                        encryptedData = "dGFtcGVyZWQgZGF0YQ==", // tampered
                        version = 1,
                        updatedAt = "2026-02-01T12:00:00Z",
                    ),
                ),
            )
        )

        coEvery { entryRepository.getById("valid-1") } returns null
        coEvery { entryRepository.insert(any()) } returns Unit

        val result = syncService.sync()

        assertTrue(result is SyncResult.Success)
        val success = result as SyncResult.Success
        assertEquals(1, success.merged) // only valid entry
        assertEquals(1, success.decryptionErrors) // corrupted entry reported
    }

    @Test
    fun `sync with wrong key fails to decrypt all entries`() = runTest {
        coEvery { entryRepository.getAll() } returns emptyList()
        coEvery { syncRepository.getSyncState() } returns SyncState()

        // Encrypt with a different key
        val otherKeyGen = KeyGenerator.getInstance("AES")
        otherKeyGen.init(256)
        val otherKey = otherKeyGen.generateKey()

        val payload = PlaintextEntryPayload("Secret", "user", "pass")
        val encryptedWithOtherKey = syncEncryption.encryptPayload(payload, otherKey)

        coEvery { syncApiClient.sync(any()) } returns ApiResult.Success(
            SyncResponse(
                syncedAt = "2026-02-01T12:00:00Z",
                entries = listOf(
                    VaultEntryResponse(
                        entryId = "wrong-key-1",
                        encryptedData = encryptedWithOtherKey,
                        version = 1,
                        updatedAt = "2026-02-01T12:00:00Z",
                    ),
                ),
            )
        )

        val result = syncService.sync()

        assertTrue(result is SyncResult.Success)
        val success = result as SyncResult.Success
        assertEquals(0, success.merged)
        assertEquals(1, success.decryptionErrors)
    }
}
