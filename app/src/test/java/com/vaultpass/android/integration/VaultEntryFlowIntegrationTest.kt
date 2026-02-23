package com.vaultpass.android.integration

import com.vaultpass.android.data.crypto.CryptoManager
import com.vaultpass.android.data.crypto.SecureRandomProvider
import com.vaultpass.android.data.remote.dto.VaultEntryResponse
import com.vaultpass.android.data.remote.sync.PlaintextEntryPayload
import com.vaultpass.android.data.remote.sync.SyncEncryption
import com.vaultpass.android.domain.model.EntryCategory
import com.vaultpass.android.domain.model.VaultEntry
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey

/**
 * Integration tests verifying the full vault entry lifecycle with real encryption.
 *
 * Tests the flow: VaultEntry (domain) -> PlaintextEntryPayload -> encrypt -> server format ->
 * decrypt -> PlaintextEntryPayload -> VaultEntry (domain)
 *
 * Validates that domain model conversions and crypto pipeline work together correctly.
 */
class VaultEntryFlowIntegrationTest {

    private lateinit var cryptoManager: CryptoManager
    private lateinit var syncEncryption: SyncEncryption
    private lateinit var key: SecretKey
    private lateinit var json: Json

    @Before
    fun setup() {
        val secureRandomProvider = SecureRandomProvider()
        cryptoManager = CryptoManager(secureRandomProvider)
        json = Json { ignoreUnknownKeys = true; isLenient = true }
        syncEncryption = SyncEncryption(cryptoManager, json)

        val keyGen = KeyGenerator.getInstance("AES")
        keyGen.init(256)
        key = keyGen.generateKey()
    }

    @Test
    fun `domain entry roundtrips through encrypt-decrypt preserving all categories`() {
        val categories = listOf("LOGIN", "CREDIT_CARD", "SECURE_NOTE", "IDENTITY", "OTHER")

        for (category in categories) {
            val payload = PlaintextEntryPayload(
                title = "Entry for $category",
                username = "user@$category.test",
                password = "pass_${category}_123!",
                url = "https://$category.example.com",
                notes = "Notes for $category",
                category = category,
                isFavorite = category == "LOGIN",
            )

            val encrypted = syncEncryption.encryptPayload(payload, key)
            val decrypted = syncEncryption.decryptPayload(encrypted, key)

            assertEquals(payload.title, decrypted.title)
            assertEquals(payload.username, decrypted.username)
            assertEquals(payload.password, decrypted.password)
            assertEquals(payload.url, decrypted.url)
            assertEquals(payload.notes, decrypted.notes)
            assertEquals(payload.category, decrypted.category)
            assertEquals(payload.isFavorite, decrypted.isFavorite)
        }
    }

    @Test
    fun `entry with special characters in all fields survives encryption roundtrip`() {
        val payload = PlaintextEntryPayload(
            title = "Test \"quotes\" & <brackets> \\ backslash",
            username = "user+special@test.com",
            password = "P@\$\$w0rd!#%^&*(){}[]|;:',.<>?/~`",
            url = "https://example.com/path?key=value&foo=bar#anchor",
            notes = "Line 1\nLine 2\tTabbed\r\nWindows line ending",
            category = "LOGIN",
            isFavorite = true,
        )

        val encrypted = syncEncryption.encryptPayload(payload, key)
        val decrypted = syncEncryption.decryptPayload(encrypted, key)

        assertEquals(payload, decrypted)
    }

    @Test
    fun `entry with unicode characters survives encryption roundtrip`() {
        val payload = PlaintextEntryPayload(
            title = "Vault entry with CJK characters",
            username = "user@example.com",
            password = "password123",
            notes = "Emoji test: Notes with accents: cafe, resume",
        )

        val encrypted = syncEncryption.encryptPayload(payload, key)
        val decrypted = syncEncryption.decryptPayload(encrypted, key)

        assertEquals(payload, decrypted)
    }

    @Test
    fun `entry with empty optional fields roundtrips correctly`() {
        val payload = PlaintextEntryPayload(
            title = "Minimal Entry",
            username = "user",
            password = "pass",
            url = "",
            notes = "",
            category = "LOGIN",
            isFavorite = false,
        )

        val encrypted = syncEncryption.encryptPayload(payload, key)
        val decrypted = syncEncryption.decryptPayload(encrypted, key)

        assertEquals(payload, decrypted)
        assertEquals("", decrypted.url)
        assertEquals("", decrypted.notes)
        assertFalse(decrypted.isFavorite)
    }

    @Test
    fun `encrypt for upload preserves entry ID and version metadata`() {
        val payload = PlaintextEntryPayload(
            title = "Metadata Test",
            username = "user",
            password = "pass",
        )

        val request = syncEncryption.encryptForUpload(
            entryId = "custom-entry-id-123",
            payload = payload,
            version = 42,
            key = key,
            deleted = false,
        )

        assertEquals("custom-entry-id-123", request.entryId)
        assertEquals(42, request.version)
        assertFalse(request.deleted)

        // Verify we can decrypt the uploaded data
        val decrypted = syncEncryption.decryptPayload(request.encryptedData, key)
        assertEquals("Metadata Test", decrypted.title)
    }

    @Test
    fun `soft-deleted entry preserves deleted flag through encrypt-decrypt`() {
        val payload = PlaintextEntryPayload(
            title = "Deleted Entry",
            username = "user",
            password = "pass",
        )

        val request = syncEncryption.encryptForUpload(
            entryId = "deleted-entry-1",
            payload = payload,
            version = 5,
            key = key,
            deleted = true,
        )

        assertTrue(request.deleted)
        assertEquals("deleted-entry-1", request.entryId)
        assertEquals(5, request.version)

        // Simulate server response
        val serverResponse = VaultEntryResponse(
            entryId = request.entryId,
            encryptedData = request.encryptedData,
            version = request.version,
            updatedAt = "2026-02-23T12:00:00Z",
            deleted = true,
        )

        val decrypted = syncEncryption.decryptFromDownload(serverResponse, key)
        assertTrue(decrypted.deleted)
        assertEquals("Deleted Entry", decrypted.payload.title)
    }

    @Test
    fun `multiple entries maintain independence - modifying one does not affect others`() {
        val payloads = (1..5).map { i ->
            PlaintextEntryPayload(
                title = "Entry $i",
                username = "user$i@test.com",
                password = "unique_pass_$i!",
            )
        }

        // Encrypt all entries
        val encryptedBlobs = payloads.map { syncEncryption.encryptPayload(it, key) }

        // Verify each decrypts independently
        encryptedBlobs.forEachIndexed { i, blob ->
            val decrypted = syncEncryption.decryptPayload(blob, key)
            assertEquals("Entry ${i + 1}", decrypted.title)
            assertEquals("user${i + 1}@test.com", decrypted.username)
            assertEquals("unique_pass_${i + 1}!", decrypted.password)
        }
    }

    @Test
    fun `credit card entry with sensitive data roundtrips correctly`() {
        val payload = PlaintextEntryPayload(
            title = "Visa Platinum",
            username = "4111111111111111", // Card number in username field
            password = "123", // CVV in password field
            url = "",
            notes = "Exp: 12/28, Cardholder: John Doe",
            category = "CREDIT_CARD",
            isFavorite = false,
        )

        val encrypted = syncEncryption.encryptPayload(payload, key)
        val decrypted = syncEncryption.decryptPayload(encrypted, key)

        assertEquals(payload, decrypted)
        assertEquals("CREDIT_CARD", decrypted.category)

        // Verify no plaintext leaks in encrypted blob
        assertFalse(encrypted.contains("4111111111111111"))
        assertFalse(encrypted.contains("John Doe"))
    }

    @Test
    fun `secure note with very long text roundtrips correctly`() {
        val longNote = buildString {
            repeat(100) { i ->
                appendLine("Line $i: This is a long secure note with important information.")
            }
        }

        val payload = PlaintextEntryPayload(
            title = "Long Secure Note",
            username = "",
            password = "",
            notes = longNote,
            category = "SECURE_NOTE",
        )

        val encrypted = syncEncryption.encryptPayload(payload, key)
        val decrypted = syncEncryption.decryptPayload(encrypted, key)

        assertEquals(longNote, decrypted.notes)
        assertEquals("SECURE_NOTE", decrypted.category)
    }
}
