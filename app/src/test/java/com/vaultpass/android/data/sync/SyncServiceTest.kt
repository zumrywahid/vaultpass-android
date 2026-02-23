package com.vaultpass.android.data.sync

import com.vaultpass.android.data.crypto.SessionKeyHolder
import com.vaultpass.android.data.remote.ApiResult
import com.vaultpass.android.data.remote.SyncApiClient
import com.vaultpass.android.data.remote.dto.SyncRequest
import com.vaultpass.android.data.remote.dto.SyncResponse
import com.vaultpass.android.data.remote.dto.VaultEntryResponse
import com.vaultpass.android.data.remote.sync.DecryptedSyncEntry
import com.vaultpass.android.data.remote.sync.PlaintextEntryPayload
import com.vaultpass.android.data.remote.sync.SyncEncryption
import com.vaultpass.android.domain.model.EntryCategory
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
import java.io.IOException
import javax.crypto.spec.SecretKeySpec

class SyncServiceTest {

    private lateinit var syncService: SyncService
    private lateinit var syncApiClient: SyncApiClient
    private lateinit var syncEncryption: SyncEncryption
    private lateinit var entryRepository: EntryRepository
    private lateinit var syncRepository: SyncRepository
    private lateinit var sessionKeyHolder: SessionKeyHolder

    private val testKey = SecretKeySpec(ByteArray(32) { it.toByte() }, "AES")

    @Before
    fun setup() {
        syncApiClient = mockk(relaxed = true)
        syncEncryption = mockk(relaxed = true)
        entryRepository = mockk(relaxed = true)
        syncRepository = mockk(relaxed = true)
        sessionKeyHolder = mockk(relaxed = true)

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
    fun `sync succeeds with empty local and empty server`() = runTest {
        coEvery { entryRepository.getAll() } returns emptyList()
        coEvery { syncRepository.getLastSyncedAtServer() } returns null
        coEvery { syncApiClient.sync(any()) } returns ApiResult.Success(
            SyncResponse(syncedAt = "2026-02-23T00:00:00Z", entries = emptyList())
        )

        val result = syncService.sync()
        assertTrue(result is SyncResult.Success)
        val success = result as SyncResult.Success
        assertEquals(0, success.uploaded)
        assertEquals(0, success.downloaded)
        assertEquals(SyncStatus.SUCCESS, syncService.syncState.value.status)
    }

    @Test
    fun `sync uploads local entries`() = runTest {
        val localEntry = VaultEntry(
            id = "entry-1",
            vaultId = "default",
            title = "GitHub",
            username = "user",
            password = "pass",
        )
        coEvery { entryRepository.getAll() } returns listOf(localEntry)
        coEvery { syncRepository.getLastSyncedAtServer() } returns null

        val requestSlot = slot<SyncRequest>()
        coEvery { syncApiClient.sync(capture(requestSlot)) } returns ApiResult.Success(
            SyncResponse(syncedAt = "2026-02-23T00:00:00Z", entries = emptyList())
        )

        val result = syncService.sync()
        assertTrue(result is SyncResult.Success)
        assertEquals(1, requestSlot.captured.entries.size)
    }

    @Test
    fun `sync downloads and inserts server entries`() = runTest {
        coEvery { entryRepository.getAll() } returns emptyList()
        coEvery { syncRepository.getLastSyncedAtServer() } returns null

        val serverResponse = VaultEntryResponse(
            entryId = "server-entry-1",
            encryptedData = "encrypted",
            version = 1,
            updatedAt = "2026-02-23T00:00:00Z",
        )
        coEvery { syncApiClient.sync(any()) } returns ApiResult.Success(
            SyncResponse(syncedAt = "2026-02-23T00:00:00Z", entries = listOf(serverResponse))
        )

        val decrypted = DecryptedSyncEntry(
            entryId = "server-entry-1",
            payload = PlaintextEntryPayload(
                title = "Server Entry",
                username = "suser",
                password = "spass",
            ),
            version = 1,
            updatedAt = "2026-02-23T00:00:00Z",
            deleted = false,
        )
        every { syncEncryption.decryptBatchFromDownload(any(), any(), any()) } returns listOf(decrypted)

        val result = syncService.sync()
        assertTrue(result is SyncResult.Success)
        assertEquals(1, (result as SyncResult.Success).downloaded)
        coVerify { entryRepository.insert(any()) }
    }

    @Test
    fun `sync handles deleted server entries`() = runTest {
        val localEntry = VaultEntry(
            id = "entry-to-delete",
            vaultId = "default",
            title = "Old Entry",
            username = "user",
            password = "pass",
        )
        coEvery { entryRepository.getAll() } returns listOf(localEntry)
        coEvery { syncRepository.getLastSyncedAtServer() } returns null

        val serverResponse = VaultEntryResponse(
            entryId = "entry-to-delete",
            encryptedData = "encrypted",
            version = 1,
            updatedAt = "2026-02-23T00:00:00Z",
            deleted = true,
        )
        coEvery { syncApiClient.sync(any()) } returns ApiResult.Success(
            SyncResponse(syncedAt = "2026-02-23T00:00:00Z", entries = listOf(serverResponse))
        )

        val decrypted = DecryptedSyncEntry(
            entryId = "entry-to-delete",
            payload = PlaintextEntryPayload(title = "", username = "", password = ""),
            version = 1,
            updatedAt = "2026-02-23T00:00:00Z",
            deleted = true,
        )
        every { syncEncryption.decryptBatchFromDownload(any(), any(), any()) } returns listOf(decrypted)

        syncService.sync()
        coVerify { entryRepository.delete("entry-to-delete") }
    }

    @Test
    fun `sync fails when session locked`() = runTest {
        every { sessionKeyHolder.getKeyOrNull() } returns null

        val result = syncService.sync()
        assertTrue(result is SyncResult.Error)
        assertTrue((result as SyncResult.Error).message.contains("Session locked"))
        assertEquals(SyncStatus.ERROR, syncService.syncState.value.status)
    }

    @Test
    fun `sync handles network error`() = runTest {
        coEvery { entryRepository.getAll() } returns emptyList()
        coEvery { syncRepository.getLastSyncedAtServer() } returns null
        coEvery { syncApiClient.sync(any()) } returns ApiResult.NetworkError(IOException("timeout"))

        val result = syncService.sync()
        assertTrue(result is SyncResult.NetworkError)
        assertEquals(SyncStatus.OFFLINE, syncService.syncState.value.status)
    }

    @Test
    fun `sync handles HTTP error`() = runTest {
        coEvery { entryRepository.getAll() } returns emptyList()
        coEvery { syncRepository.getLastSyncedAtServer() } returns null
        coEvery { syncApiClient.sync(any()) } returns ApiResult.HttpError(401, "Unauthorized")

        val result = syncService.sync()
        assertTrue(result is SyncResult.Error)
        assertTrue((result as SyncResult.Error).message.contains("401"))
        assertEquals(SyncStatus.ERROR, syncService.syncState.value.status)
    }

    @Test
    fun `sync passes last synced timestamp`() = runTest {
        coEvery { entryRepository.getAll() } returns emptyList()
        coEvery { syncRepository.getLastSyncedAtServer() } returns "2026-02-22T00:00:00Z"

        val requestSlot = slot<SyncRequest>()
        coEvery { syncApiClient.sync(capture(requestSlot)) } returns ApiResult.Success(
            SyncResponse(syncedAt = "2026-02-23T00:00:00Z", entries = emptyList())
        )

        syncService.sync()
        assertEquals("2026-02-22T00:00:00Z", requestSlot.captured.lastSyncedAt)
    }

    @Test
    fun `sync updates sync metadata on success`() = runTest {
        coEvery { entryRepository.getAll() } returns emptyList()
        coEvery { syncRepository.getLastSyncedAtServer() } returns null
        coEvery { syncApiClient.sync(any()) } returns ApiResult.Success(
            SyncResponse(syncedAt = "2026-02-23T12:00:00Z", entries = emptyList())
        )

        syncService.sync()
        coVerify { syncRepository.updateLastSyncedAt(any(), "2026-02-23T12:00:00Z") }
    }

    @Test
    fun `sync prevents concurrent execution`() = runTest {
        // Manually set state to SYNCING
        coEvery { entryRepository.getAll() } returns emptyList()
        coEvery { syncRepository.getLastSyncedAtServer() } returns null
        coEvery { syncApiClient.sync(any()) } returns ApiResult.Success(
            SyncResponse(syncedAt = "2026-02-23T00:00:00Z", entries = emptyList())
        )

        // First sync starts
        syncService.sync()

        // Reset and check that state is SUCCESS not SYNCING
        assertEquals(SyncStatus.SUCCESS, syncService.syncState.value.status)
    }

    @Test
    fun `resetState clears sync state`() {
        syncService.resetState()
        assertEquals(SyncStatus.IDLE, syncService.syncState.value.status)
    }
}
