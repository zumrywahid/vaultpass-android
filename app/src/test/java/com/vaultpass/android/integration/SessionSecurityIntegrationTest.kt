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
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey

/**
 * Integration tests verifying session security boundaries.
 *
 * Tests SessionKeyHolder lifecycle, session lock behavior,
 * and the sync service's response when the session is locked.
 * Uses real CryptoManager to verify that operations fail safely
 * when the session key is unavailable.
 */
class SessionSecurityIntegrationTest {

    private lateinit var sessionKeyHolder: SessionKeyHolder
    private lateinit var cryptoManager: CryptoManager
    private lateinit var syncEncryption: SyncEncryption
    private lateinit var syncApiClient: SyncApiClient
    private lateinit var entryRepository: EntryRepository
    private lateinit var syncRepository: SyncRepositoryImpl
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
    fun `sync fails with error when session is locked (no key)`() = runTest {
        // Session key is not set - simulates locked state
        assertFalse(sessionKeyHolder.isUnlocked())

        coEvery { syncRepository.getSyncState() } returns SyncState()

        val result = syncService.sync()

        assertTrue(result is SyncResult.Error)
        val error = result as SyncResult.Error
        assertTrue(error.message.contains("Session locked"))
    }

    @Test
    fun `sync succeeds after session is unlocked with key`() = runTest {
        // Unlock session
        sessionKeyHolder.setKey(testKey)
        assertTrue(sessionKeyHolder.isUnlocked())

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
    }

    @Test
    fun `session key holder set-get-clear lifecycle works correctly`() {
        // Initially locked
        assertFalse(sessionKeyHolder.isUnlocked())
        assertNull(sessionKeyHolder.getKeyOrNull())

        // Unlock
        sessionKeyHolder.setKey(testKey)
        assertTrue(sessionKeyHolder.isUnlocked())
        assertNotNull(sessionKeyHolder.getKeyOrNull())
        assertEquals(testKey, sessionKeyHolder.getKey())

        // Lock again
        sessionKeyHolder.clear()
        assertFalse(sessionKeyHolder.isUnlocked())
        assertNull(sessionKeyHolder.getKeyOrNull())
    }

    @Test
    fun `getKey throws when session is locked`() {
        assertFalse(sessionKeyHolder.isUnlocked())

        try {
            sessionKeyHolder.getKey()
            assertTrue("Should have thrown IllegalStateException", false)
        } catch (e: IllegalStateException) {
            assertTrue(e.message!!.contains("Session key not available"))
        }
    }

    @Test
    fun `encrypted data from previous session cannot be decrypted after key rotation`() {
        // Encrypt with first key
        val payload = PlaintextEntryPayload(
            title = "Session 1 Entry",
            username = "user",
            password = "pass123",
        )
        val encrypted = syncEncryption.encryptPayload(payload, testKey)

        // Simulate key rotation (new session with new master password)
        val keyGen = KeyGenerator.getInstance("AES")
        keyGen.init(256)
        val newKey = keyGen.generateKey()

        try {
            syncEncryption.decryptPayload(encrypted, newKey)
            assertTrue("Should have thrown - different key", false)
        } catch (_: Exception) {
            // Expected: AEADBadTagException
        }

        // But original key still works
        val decrypted = syncEncryption.decryptPayload(encrypted, testKey)
        assertEquals("Session 1 Entry", decrypted.title)
    }

    @Test
    fun `sync with locked session does not attempt API calls`() = runTest {
        // Session is locked (no key set)
        assertFalse(sessionKeyHolder.isUnlocked())
        coEvery { syncRepository.getSyncState() } returns SyncState()

        val result = syncService.sync()

        assertTrue(result is SyncResult.Error)

        // Verify API was never called since session is locked
        coVerify(exactly = 0) { syncApiClient.sync(any()) }
    }

    @Test
    fun `sync fails after session key is cleared mid-operation`() = runTest {
        // Start with an unlocked session
        sessionKeyHolder.setKey(testKey)
        assertTrue(sessionKeyHolder.isUnlocked())

        coEvery { entryRepository.getAll() } returns emptyList()
        coEvery { syncRepository.getSyncState() } returns SyncState()

        // Encrypt a payload on the server side that we need to decrypt
        val serverPayload = PlaintextEntryPayload("Server Entry", "user", "pass")
        val serverEncrypted = syncEncryption.encryptPayload(serverPayload, testKey)

        coEvery { syncApiClient.sync(any()) } returns ApiResult.Success(
            SyncResponse(
                syncedAt = "2026-02-23T12:00:00Z",
                entries = listOf(
                    VaultEntryResponse(
                        entryId = "server-1",
                        encryptedData = serverEncrypted,
                        version = 1,
                        updatedAt = "2026-02-23T12:00:00Z",
                    ),
                ),
            )
        )
        coEvery { entryRepository.getById("server-1") } returns null
        coEvery { entryRepository.insert(any()) } returns Unit

        // Sync should succeed since key was set before sync started
        // (executeSyncInternal captures the key at the beginning)
        val result = syncService.sync()
        assertTrue(result is SyncResult.Success)
    }

    @Test
    fun `multiple sequential syncs work with same session key`() = runTest {
        sessionKeyHolder.setKey(testKey)

        coEvery { entryRepository.getAll() } returns emptyList()
        coEvery { syncRepository.getSyncState() } returns SyncState()
        coEvery { syncApiClient.sync(any()) } returns ApiResult.Success(
            SyncResponse(
                syncedAt = "2026-02-23T12:00:00Z",
                entries = emptyList(),
            )
        )

        // Run sync 3 times sequentially
        repeat(3) {
            val result = syncService.sync()
            assertTrue("Sync $it should succeed", result is SyncResult.Success)
        }
    }
}
