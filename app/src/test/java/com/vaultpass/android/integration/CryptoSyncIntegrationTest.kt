package com.vaultpass.android.integration

import com.vaultpass.android.data.crypto.CryptoManager
import com.vaultpass.android.data.crypto.SecureRandomProvider
import com.vaultpass.android.data.remote.dto.VaultEntryResponse
import com.vaultpass.android.data.remote.sync.PlaintextEntryPayload
import com.vaultpass.android.data.remote.sync.SyncEncryption
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey

/**
 * Integration tests verifying the full crypto pipeline:
 * CryptoManager (AES-256-GCM) + SyncEncryption (JSON serialization + base64)
 *
 * These tests use REAL cryptographic implementations (no mocks)
 * to verify the actual security properties of the sync encryption layer.
 */
class CryptoSyncIntegrationTest {

    private lateinit var cryptoManager: CryptoManager
    private lateinit var syncEncryption: SyncEncryption
    private lateinit var key: SecretKey

    @Before
    fun setup() {
        val secureRandomProvider = SecureRandomProvider()
        cryptoManager = CryptoManager(secureRandomProvider)
        val json = Json { ignoreUnknownKeys = true; isLenient = true }
        syncEncryption = SyncEncryption(cryptoManager, json)

        val keyGen = KeyGenerator.getInstance("AES")
        keyGen.init(256)
        key = keyGen.generateKey()
    }

    @Test
    fun `full encrypt-upload-download-decrypt roundtrip preserves entry data`() {
        val original = PlaintextEntryPayload(
            title = "Production Database",
            username = "admin",
            password = "Pr0d_Db_P@\$\$w0rd!",
            url = "https://db.prod.internal:5432",
            notes = "Read-only replica: ro-db.prod.internal",
            category = "LOGIN",
            isFavorite = true,
        )

        // Simulate upload: encrypt
        val uploadRequest = syncEncryption.encryptForUpload(
            entryId = "db-entry-uuid",
            payload = original,
            version = 3,
            key = key,
        )

        // Simulate server storing and returning the data
        val serverResponse = VaultEntryResponse(
            entryId = uploadRequest.entryId,
            encryptedData = uploadRequest.encryptedData,
            version = uploadRequest.version,
            updatedAt = "2026-02-23T10:00:00Z",
        )

        // Simulate download: decrypt
        val downloaded = syncEncryption.decryptFromDownload(serverResponse, key)

        // Verify all fields preserved
        assertEquals(original.title, downloaded.payload.title)
        assertEquals(original.username, downloaded.payload.username)
        assertEquals(original.password, downloaded.payload.password)
        assertEquals(original.url, downloaded.payload.url)
        assertEquals(original.notes, downloaded.payload.notes)
        assertEquals(original.category, downloaded.payload.category)
        assertEquals(original.isFavorite, downloaded.payload.isFavorite)
        assertEquals("db-entry-uuid", downloaded.entryId)
        assertEquals(3, downloaded.version)
    }

    @Test
    fun `zero-knowledge verified - encrypted blob contains no plaintext`() {
        val sensitiveData = PlaintextEntryPayload(
            title = "Top Secret Project",
            username = "classified@gov.mil",
            password = "C0nfidenti@l_Clearance_L5",
            url = "https://classified.gov.mil/portal",
            notes = "Contact: Col. Smith, ext 4455",
        )

        val encrypted = syncEncryption.encryptPayload(sensitiveData, key)

        // Decode base64 to inspect raw bytes
        val rawBytes = java.util.Base64.getDecoder().decode(encrypted)
        val rawString = String(rawBytes, Charsets.UTF_8)

        // No plaintext field should appear in the encrypted output
        assertFalse(encrypted.contains("Top Secret"))
        assertFalse(encrypted.contains("classified@gov.mil"))
        assertFalse(encrypted.contains("C0nfidenti@l_Clearance_L5"))
        assertFalse(encrypted.contains("Col. Smith"))
        assertFalse(rawString.contains("Top Secret"))
        assertFalse(rawString.contains("classified"))
        assertFalse(rawString.contains("C0nfidenti@l"))
    }

    @Test
    fun `different IVs produce different ciphertext for identical entries`() {
        val payload = PlaintextEntryPayload(
            title = "Same Entry",
            username = "user",
            password = "pass",
        )

        val encrypted1 = syncEncryption.encryptPayload(payload, key)
        val encrypted2 = syncEncryption.encryptPayload(payload, key)
        val encrypted3 = syncEncryption.encryptPayload(payload, key)

        // All three encryptions should produce different ciphertext
        assertNotEquals(encrypted1, encrypted2)
        assertNotEquals(encrypted2, encrypted3)
        assertNotEquals(encrypted1, encrypted3)

        // But all three should decrypt to the same plaintext
        val decrypted1 = syncEncryption.decryptPayload(encrypted1, key)
        val decrypted2 = syncEncryption.decryptPayload(encrypted2, key)
        val decrypted3 = syncEncryption.decryptPayload(encrypted3, key)

        assertEquals(decrypted1, decrypted2)
        assertEquals(decrypted2, decrypted3)
    }

    @Test
    fun `key isolation - entries encrypted with different keys cannot be cross-decrypted`() {
        val keyGen = KeyGenerator.getInstance("AES")
        keyGen.init(256)
        val key1 = keyGen.generateKey()
        val key2 = keyGen.generateKey()

        val payload = PlaintextEntryPayload("Secret", "user", "pass")
        val encryptedWithKey1 = syncEncryption.encryptPayload(payload, key1)

        try {
            syncEncryption.decryptPayload(encryptedWithKey1, key2)
            assertTrue("Should have thrown - wrong key", false)
        } catch (_: Exception) {
            // Expected: AEADBadTagException - GCM detects wrong key
        }
    }

    @Test
    fun `batch encrypt and decrypt maintains entry ordering and data integrity`() {
        val payloads = (1..10).map { i ->
            PlaintextEntryPayload(
                title = "Entry $i",
                username = "user$i@test.com",
                password = "password_$i",
                category = if (i % 2 == 0) "CREDIT_CARD" else "LOGIN",
            )
        }

        // Encrypt all entries
        val encrypted = payloads.mapIndexed { i, payload ->
            VaultEntryResponse(
                entryId = "entry-$i",
                encryptedData = syncEncryption.encryptPayload(payload, key),
                version = i + 1,
                updatedAt = "2026-01-0${i + 1}T00:00:00Z",
            )
        }

        // Decrypt all entries
        val decrypted = syncEncryption.decryptBatchFromDownload(encrypted, key)

        assertEquals(10, decrypted.size)
        decrypted.forEachIndexed { i, entry ->
            assertEquals("entry-$i", entry.entryId)
            assertEquals("Entry ${i + 1}", entry.payload.title)
            assertEquals("user${i + 1}@test.com", entry.payload.username)
            assertEquals("password_${i + 1}", entry.payload.password)
            assertEquals(i + 1, entry.version)
        }
    }

    @Test
    fun `encrypted data is at least as large as plaintext plus overhead`() {
        val payload = PlaintextEntryPayload(
            title = "T",
            username = "U",
            password = "P",
        )

        val encrypted = syncEncryption.encryptPayload(payload, key)
        val rawBytes = java.util.Base64.getDecoder().decode(encrypted)

        // AES-256-GCM overhead: 12 bytes IV + 16 bytes auth tag = 28 bytes minimum
        assertTrue(rawBytes.size >= 28)
    }

    @Test
    fun `large payload encryption and decryption`() {
        val largeNotes = "A".repeat(10_000) // 10KB of notes
        val payload = PlaintextEntryPayload(
            title = "Large Entry",
            username = "user@large.com",
            password = "L@rgeP@ssword123!",
            notes = largeNotes,
        )

        val encrypted = syncEncryption.encryptPayload(payload, key)
        val decrypted = syncEncryption.decryptPayload(encrypted, key)

        assertEquals(largeNotes, decrypted.notes)
        assertEquals("Large Entry", decrypted.title)
    }
}
