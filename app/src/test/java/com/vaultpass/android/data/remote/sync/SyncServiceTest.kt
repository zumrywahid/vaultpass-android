package com.vaultpass.android.data.remote.sync

import com.vaultpass.android.data.crypto.SessionKeyHolder
import com.vaultpass.android.data.remote.ApiResult
import com.vaultpass.android.data.remote.SyncApiClient
import com.vaultpass.android.data.remote.dto.SyncRequest
import com.vaultpass.android.data.remote.dto.SyncResponse
import com.vaultpass.android.data.remote.dto.VaultEntryResponse
import com.vaultpass.android.data.repository.SyncRepositoryImpl
import com.vaultpass.android.domain.model.EntryCategory
import com.vaultpass.android.domain.model.SyncState
import com.vaultpass.android.domain.model.SyncStatus
import com.vaultpass.android.domain.model.VaultEntry
import com.vaultpass.android.domain.repository.EntryRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey

class SyncServiceTest {

    private lateinit var syncApiClient: SyncApiClient
    private lateinit var syncEncryption: SyncEncryption
    private lateinit var entryRepository: EntryRepository
    private lateinit var syncRepository: SyncRepositoryImpl
    private lateinit var sessionKeyHolder: SessionKeyHolder
    private lateinit var syncService: SyncService
    private lateinit var testKey: SecretKey

    @Before
    fun setup() {
        syncApiClient = mockk()
        syncEncryption = mockk()
        entryRepository = mockk()
        syncRepository = mockk(relaxed = true)
        sessionKeyHolder = mockk()

        val keyGen = KeyGenerator.getInstance("AES")
        keyGen.init(256)
        testKey = keyGen.generateKey()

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
    fun `sync returns error when session is locked`() = runTest {
        every { sessionKeyHolder.getKeyOrNull() } returns null

        val result = syncService.sync()

        assertTrue(result is SyncResult.Error)
        assertEquals("Session locked. Authenticate first.", (result as SyncResult.Error).message)
    }

    @Test
    fun `sync uploads local entries and processes server response`() = runTest {
        // Setup: one local entry
        val localEntry = VaultEntry(
            id = "local-1",
            vaultId = "default",
            title = "GitHub",
            username = "user@test.com",
            password = "pass123",
        )
        coEvery { entryRepository.getAll() } returns listOf(localEntry)
        coEvery { syncRepository.getSyncState() } returns SyncState()

        // Mock encryption
        val mockRequest = com.vaultpass.android.data.remote.dto.VaultEntryRequest(
            entryId = "local-1",
            encryptedData = "encrypted-blob",
            version = 1,
        )
        every { syncEncryption.encryptForUpload(any(), any(), any(), any(), any()) } returns mockRequest

        // Mock API response - no server entries
        coEvery { syncApiClient.sync(any()) } returns ApiResult.Success(
            SyncResponse(
                syncedAt = "2026-01-15T12:00:00Z",
                entries = emptyList(),
                skipped = 0,
            )
        )

        // Mock batch decrypt returns empty
        every { syncEncryption.decryptBatchFromDownload(any(), any(), any()) } returns emptyList()

        val result = syncService.sync()

        assertTrue(result is SyncResult.Success)
        val success = result as SyncResult.Success
        assertEquals(1, success.uploaded)
        assertEquals(0, success.downloaded)
        assertEquals(0, success.merged)

        // Verify sync status was updated
        coVerify { syncRepository.updateStatus(SyncStatus.SYNCING) }
        coVerify { syncRepository.updateStatus(SyncStatus.SUCCESS) }
        coVerify { syncRepository.clearPendingChanges() }
    }

    @Test
    fun `sync merges new server entries into local database`() = runTest {
        coEvery { entryRepository.getAll() } returns emptyList()
        coEvery { syncRepository.getSyncState() } returns SyncState(lastSyncedAt = 1000L)

        coEvery { syncApiClient.sync(any()) } returns ApiResult.Success(
            SyncResponse(
                syncedAt = "2026-01-15T12:00:00Z",
                entries = listOf(
                    VaultEntryResponse(
                        entryId = "server-1",
                        encryptedData = "blob",
                        version = 1,
                        updatedAt = "2026-01-15T12:00:00Z",
                    )
                ),
                skipped = 0,
            )
        )

        val decrypted = DecryptedSyncEntry(
            entryId = "server-1",
            payload = PlaintextEntryPayload(
                title = "Server Entry",
                username = "serveruser",
                password = "serverpass",
            ),
            version = 1,
            updatedAt = "2026-01-15T12:00:00Z",
            deleted = false,
        )
        every { syncEncryption.decryptBatchFromDownload(any(), any(), any()) } returns listOf(decrypted)

        // Entry doesn't exist locally
        coEvery { entryRepository.getById("server-1") } returns null
        coEvery { entryRepository.insert(any()) } returns Unit

        val result = syncService.sync()

        assertTrue(result is SyncResult.Success)
        assertEquals(1, (result as SyncResult.Success).merged)
        coVerify { entryRepository.insert(match { it.id == "server-1" && it.title == "Server Entry" }) }
    }

    @Test
    fun `sync deletes local entry when server marks it deleted`() = runTest {
        coEvery { entryRepository.getAll() } returns emptyList()
        coEvery { syncRepository.getSyncState() } returns SyncState()

        coEvery { syncApiClient.sync(any()) } returns ApiResult.Success(
            SyncResponse(
                syncedAt = "2026-01-15T12:00:00Z",
                entries = listOf(
                    VaultEntryResponse(
                        entryId = "deleted-1",
                        encryptedData = "blob",
                        version = 2,
                        updatedAt = "2026-01-15T12:00:00Z",
                        deleted = true,
                    )
                ),
            )
        )

        val decrypted = DecryptedSyncEntry(
            entryId = "deleted-1",
            payload = PlaintextEntryPayload(title = "", username = "", password = ""),
            version = 2,
            updatedAt = "2026-01-15T12:00:00Z",
            deleted = true,
        )
        every { syncEncryption.decryptBatchFromDownload(any(), any(), any()) } returns listOf(decrypted)

        // Entry exists locally
        val localEntry = VaultEntry(
            id = "deleted-1", vaultId = "default",
            title = "Old", username = "u", password = "p",
        )
        coEvery { entryRepository.getById("deleted-1") } returns localEntry
        coEvery { entryRepository.delete("deleted-1") } returns Unit

        val result = syncService.sync()

        assertTrue(result is SyncResult.Success)
        assertEquals(1, (result as SyncResult.Success).merged)
        coVerify { entryRepository.delete("deleted-1") }
    }

    @Test
    fun `sync reports network error with OFFLINE status`() = runTest {
        coEvery { entryRepository.getAll() } returns emptyList()
        coEvery { syncRepository.getSyncState() } returns SyncState()
        every { syncEncryption.encryptForUpload(any(), any(), any(), any(), any()) } returns mockk()

        coEvery { syncApiClient.sync(any()) } returns ApiResult.NetworkError(
            java.io.IOException("No internet")
        )

        val result = syncService.sync()

        assertTrue(result is SyncResult.Error)
        coVerify { syncRepository.updateStatus(SyncStatus.OFFLINE) }
    }

    @Test
    fun `sync reports HTTP error with ERROR status`() = runTest {
        coEvery { entryRepository.getAll() } returns emptyList()
        coEvery { syncRepository.getSyncState() } returns SyncState()

        coEvery { syncApiClient.sync(any()) } returns ApiResult.HttpError(401, "unauthorized")

        val result = syncService.sync()

        assertTrue(result is SyncResult.Error)
        assertTrue((result as SyncResult.Error).message.contains("unauthorized"))
        coVerify { syncRepository.updateStatus(SyncStatus.ERROR, any()) }
    }

    @Test
    fun `onLocalChange increments pending changes`() = runTest {
        syncService.onLocalChange()
        coVerify { syncRepository.incrementPendingChanges() }
    }

    @Test
    fun `sync sends last_synced_at from state`() = runTest {
        val lastSyncMs = 1706000000000L // some timestamp
        coEvery { entryRepository.getAll() } returns emptyList()
        coEvery { syncRepository.getSyncState() } returns SyncState(lastSyncedAt = lastSyncMs)

        val requestSlot = slot<SyncRequest>()
        coEvery { syncApiClient.sync(capture(requestSlot)) } returns ApiResult.Success(
            SyncResponse(syncedAt = "2026-01-15T12:00:00Z", entries = emptyList())
        )
        every { syncEncryption.decryptBatchFromDownload(any(), any(), any()) } returns emptyList()

        syncService.sync()

        // Verify lastSyncedAt was sent in the request
        assertTrue(requestSlot.captured.lastSyncedAt != null)
    }

    @Test
    fun `sync with client-wins skips server version when local exists`() = runTest {
        coEvery { entryRepository.getAll() } returns emptyList()
        coEvery { syncRepository.getSyncState() } returns SyncState()

        coEvery { syncApiClient.sync(any()) } returns ApiResult.Success(
            SyncResponse(
                syncedAt = "2026-01-15T12:00:00Z",
                entries = listOf(
                    VaultEntryResponse(
                        entryId = "existing-1",
                        encryptedData = "blob",
                        version = 3,
                        updatedAt = "2026-01-15T12:00:00Z",
                    )
                ),
            )
        )

        val decrypted = DecryptedSyncEntry(
            entryId = "existing-1",
            payload = PlaintextEntryPayload(
                title = "Server Version",
                username = "server",
                password = "serverpass",
            ),
            version = 3,
            updatedAt = "2026-01-15T12:00:00Z",
            deleted = false,
        )
        every { syncEncryption.decryptBatchFromDownload(any(), any(), any()) } returns listOf(decrypted)

        // Entry already exists locally — client-wins, don't overwrite
        val localEntry = VaultEntry(
            id = "existing-1", vaultId = "default",
            title = "Local Version", username = "local", password = "localpass",
        )
        coEvery { entryRepository.getById("existing-1") } returns localEntry

        val result = syncService.sync()

        assertTrue(result is SyncResult.Success)
        assertEquals(0, (result as SyncResult.Success).merged)
        // Should NOT insert or update
        coVerify(exactly = 0) { entryRepository.insert(any()) }
        coVerify(exactly = 0) { entryRepository.update(any()) }
    }
}
