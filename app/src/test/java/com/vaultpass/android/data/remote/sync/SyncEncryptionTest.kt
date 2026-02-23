package com.vaultpass.android.data.remote.sync

import com.vaultpass.android.data.crypto.CryptoManager
import com.vaultpass.android.data.crypto.SecureRandomProvider
import com.vaultpass.android.data.remote.dto.VaultEntryResponse
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey

class SyncEncryptionTest {

    private lateinit var syncEncryption: SyncEncryption
    private lateinit var cryptoManager: CryptoManager
    private lateinit var key: SecretKey
    private lateinit var json: Json

    @Before
    fun setup() {
        val secureRandomProvider = SecureRandomProvider()
        cryptoManager = CryptoManager(secureRandomProvider)
        json = Json { ignoreUnknownKeys = true; isLenient = true }
        syncEncryption = SyncEncryption(cryptoManager, json)

        // Generate a test AES-256 key
        val keyGen = KeyGenerator.getInstance("AES")
        keyGen.init(256)
        key = keyGen.generateKey()
    }

    // -- Encrypt/Decrypt roundtrip tests --

    @Test
    fun `encrypt and decrypt payload roundtrip preserves all fields`() {
        val original = PlaintextEntryPayload(
            title = "GitHub",
            username = "user@example.com",
            password = "s3cret!P@ssw0rd",
            url = "https://github.com",
            notes = "Personal account",
            category = "LOGIN",
            isFavorite = true,
        )

        val encrypted = syncEncryption.encryptPayload(original, key)
        val decrypted = syncEncryption.decryptPayload(encrypted, key)

        assertEquals(original.title, decrypted.title)
        assertEquals(original.username, decrypted.username)
        assertEquals(original.password, decrypted.password)
        assertEquals(original.url, decrypted.url)
        assertEquals(original.notes, decrypted.notes)
        assertEquals(original.category, decrypted.category)
        assertEquals(original.isFavorite, decrypted.isFavorite)
    }

    @Test
    fun `encrypt payload produces non-empty base64 string`() {
        val payload = PlaintextEntryPayload(
            title = "Test",
            username = "user",
            password = "pass",
        )

        val encrypted = syncEncryption.encryptPayload(payload, key)

        assertTrue(encrypted.isNotEmpty())
        // Verify it is valid base64 (no exception)
        java.util.Base64.getDecoder().decode(encrypted)
    }

    @Test
    fun `encrypted output differs for same plaintext due to random IV`() {
        val payload = PlaintextEntryPayload(
            title = "Test",
            username = "user",
            password = "pass",
        )

        val encrypted1 = syncEncryption.encryptPayload(payload, key)
        val encrypted2 = syncEncryption.encryptPayload(payload, key)

        // Different IVs produce different ciphertext
        assertNotEquals(encrypted1, encrypted2)
    }

    @Test
    fun `decrypt with wrong key throws exception`() {
        val payload = PlaintextEntryPayload(
            title = "Test",
            username = "user",
            password = "pass",
        )

        val encrypted = syncEncryption.encryptPayload(payload, key)

        // Generate a different key
        val wrongKeyGen = KeyGenerator.getInstance("AES")
        wrongKeyGen.init(256)
        val wrongKey = wrongKeyGen.generateKey()

        try {
            syncEncryption.decryptPayload(encrypted, wrongKey)
            assertTrue("Should have thrown an exception", false)
        } catch (_: Exception) {
            // Expected: AEADBadTagException
        }
    }

    // -- encryptForUpload tests --

    @Test
    fun `encryptForUpload produces correct VaultEntryRequest`() {
        val payload = PlaintextEntryPayload(
            title = "AWS",
            username = "admin",
            password = "cloudP@ss123",
            url = "https://aws.amazon.com",
        )

        val request = syncEncryption.encryptForUpload(
            entryId = "entry-uuid-1",
            payload = payload,
            version = 3,
            key = key,
        )

        assertEquals("entry-uuid-1", request.entryId)
        assertEquals(3, request.version)
        assertFalse(request.deleted)
        assertTrue(request.encryptedData.isNotEmpty())

        // Verify the encrypted data can be decrypted back
        val decrypted = syncEncryption.decryptPayload(request.encryptedData, key)
        assertEquals("AWS", decrypted.title)
        assertEquals("admin", decrypted.username)
        assertEquals("cloudP@ss123", decrypted.password)
    }

    @Test
    fun `encryptForUpload with deleted flag`() {
        val payload = PlaintextEntryPayload(
            title = "Deleted Entry",
            username = "",
            password = "",
        )

        val request = syncEncryption.encryptForUpload(
            entryId = "deleted-uuid",
            payload = payload,
            version = 5,
            key = key,
            deleted = true,
        )

        assertTrue(request.deleted)
        assertEquals(5, request.version)
    }

    // -- decryptFromDownload tests --

    @Test
    fun `decryptFromDownload reconstructs DecryptedSyncEntry`() {
        // First encrypt a payload to simulate server data
        val original = PlaintextEntryPayload(
            title = "Netflix",
            username = "viewer@email.com",
            password = "netflixP@ss",
            category = "LOGIN",
        )
        val encryptedData = syncEncryption.encryptPayload(original, key)

        val response = VaultEntryResponse(
            entryId = "netflix-uuid",
            encryptedData = encryptedData,
            version = 2,
            updatedAt = "2026-01-15T12:00:00Z",
            deleted = false,
        )

        val decrypted = syncEncryption.decryptFromDownload(response, key)

        assertEquals("netflix-uuid", decrypted.entryId)
        assertEquals(2, decrypted.version)
        assertEquals("2026-01-15T12:00:00Z", decrypted.updatedAt)
        assertFalse(decrypted.deleted)
        assertEquals("Netflix", decrypted.payload.title)
        assertEquals("viewer@email.com", decrypted.payload.username)
        assertEquals("netflixP@ss", decrypted.payload.password)
    }

    // -- Batch operations tests --

    @Test
    fun `decryptBatchFromDownload handles mix of valid and invalid entries`() {
        // Valid entry
        val validPayload = PlaintextEntryPayload(
            title = "Valid",
            username = "user",
            password = "pass",
        )
        val validEncrypted = syncEncryption.encryptPayload(validPayload, key)

        val responses = listOf(
            VaultEntryResponse(
                entryId = "valid-1",
                encryptedData = validEncrypted,
                version = 1,
                updatedAt = "2026-01-01T00:00:00Z",
            ),
            VaultEntryResponse(
                entryId = "invalid-1",
                encryptedData = "dGhpcyBpcyBub3QgdmFsaWQgZW5jcnlwdGVkIGRhdGE=", // invalid encrypted data
                version = 1,
                updatedAt = "2026-01-01T00:00:00Z",
            ),
        )

        val errors = mutableListOf<String>()
        val results = syncEncryption.decryptBatchFromDownload(
            responses = responses,
            key = key,
            onError = { entryId, _ -> errors.add(entryId) },
        )

        assertEquals(1, results.size)
        assertEquals("valid-1", results[0].entryId)
        assertEquals(1, errors.size)
        assertEquals("invalid-1", errors[0])
    }

    @Test
    fun `encryptBatchForUpload encrypts entries with payload provider`() {
        val entries = listOf(
            SyncableEntry(entryId = "a", encryptedData = "", version = 1),
            SyncableEntry(entryId = "b", encryptedData = "", version = 2),
            SyncableEntry(entryId = "c", encryptedData = "", version = 1), // will be skipped
        )

        val payloads = mapOf(
            "a" to PlaintextEntryPayload("Entry A", "userA", "passA"),
            "b" to PlaintextEntryPayload("Entry B", "userB", "passB"),
            // "c" not in map -> will be skipped
        )

        val requests = syncEncryption.encryptBatchForUpload(
            entries = entries,
            key = key,
            payloadProvider = { payloads[it] },
        )

        assertEquals(2, requests.size)
        assertEquals("a", requests[0].entryId)
        assertEquals(1, requests[0].version)
        assertEquals("b", requests[1].entryId)
        assertEquals(2, requests[1].version)

        // Verify encrypted data is decryptable
        val decryptedA = syncEncryption.decryptPayload(requests[0].encryptedData, key)
        assertEquals("Entry A", decryptedA.title)
    }

    // -- Unicode and special characters --

    @Test
    fun `encrypt and decrypt handles unicode and special characters`() {
        val payload = PlaintextEntryPayload(
            title = "Banque Nationale",
            username = "jean-pierre@banque.fr",
            password = "M0t-d3-p@ss3!#$%^&*()",
            notes = "Notes with emojis and accents: cafe, resume, naivet",
        )

        val encrypted = syncEncryption.encryptPayload(payload, key)
        val decrypted = syncEncryption.decryptPayload(encrypted, key)

        assertEquals(payload.title, decrypted.title)
        assertEquals(payload.username, decrypted.username)
        assertEquals(payload.password, decrypted.password)
        assertEquals(payload.notes, decrypted.notes)
    }

    // -- Empty fields --

    @Test
    fun `encrypt and decrypt handles empty optional fields`() {
        val payload = PlaintextEntryPayload(
            title = "Minimal",
            username = "user",
            password = "pass",
        )

        val encrypted = syncEncryption.encryptPayload(payload, key)
        val decrypted = syncEncryption.decryptPayload(encrypted, key)

        assertEquals("", decrypted.url)
        assertEquals("", decrypted.notes)
        assertEquals("LOGIN", decrypted.category)
        assertFalse(decrypted.isFavorite)
    }

    // -- Plaintext data never in ciphertext --

    @Test
    fun `encrypted data does not contain plaintext password`() {
        val sensitivePassword = "SuperSecretPassword12345"
        val payload = PlaintextEntryPayload(
            title = "Test",
            username = "user",
            password = sensitivePassword,
        )

        val encrypted = syncEncryption.encryptPayload(payload, key)

        // The base64-encoded ciphertext should not contain the plaintext password
        assertFalse(encrypted.contains(sensitivePassword))

        // Decode the base64 and check the raw bytes too
        val rawBytes = java.util.Base64.getDecoder().decode(encrypted)
        val rawString = String(rawBytes, Charsets.UTF_8)
        assertFalse(rawString.contains(sensitivePassword))
    }
}
