package com.vaultpass.android.data.crypto

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import javax.crypto.AEADBadTagException
import javax.crypto.spec.SecretKeySpec

class CryptoManagerTest {

    private lateinit var cryptoManager: CryptoManager
    private lateinit var secureRandomProvider: SecureRandomProvider

    private val testKey = SecretKeySpec(
        ByteArray(32) { it.toByte() },
        "AES",
    )

    private val differentKey = SecretKeySpec(
        ByteArray(32) { (it + 100).toByte() },
        "AES",
    )

    @Before
    fun setup() {
        secureRandomProvider = SecureRandomProvider()
        cryptoManager = CryptoManager(secureRandomProvider)
    }

    @Test
    fun `encrypt and decrypt roundtrip produces original plaintext`() {
        val plaintext = "Hello, VaultPass!".toByteArray()
        val encrypted = cryptoManager.encrypt(plaintext, testKey)
        val decrypted = cryptoManager.decrypt(encrypted, testKey)
        assertArrayEquals(plaintext, decrypted)
    }

    @Test
    fun `encrypt produces different ciphertext each time due to random IV`() {
        val plaintext = "Same plaintext".toByteArray()
        val encrypted1 = cryptoManager.encrypt(plaintext, testKey)
        val encrypted2 = cryptoManager.encrypt(plaintext, testKey)
        val ivsEqual = encrypted1.take(12) == encrypted2.take(12)
        assertTrue("Random IVs should produce different ciphertexts", !ivsEqual)
    }

    @Test
    fun `encrypted output is larger than plaintext due to IV and GCM tag`() {
        val plaintext = "Test data".toByteArray()
        val encrypted = cryptoManager.encrypt(plaintext, testKey)
        // 12 bytes IV + plaintext + 16 bytes GCM tag
        assertEquals(12 + plaintext.size + 16, encrypted.size)
    }

    @Test(expected = AEADBadTagException::class)
    fun `decrypt with wrong key throws AEADBadTagException`() {
        val plaintext = "Secret data".toByteArray()
        val encrypted = cryptoManager.encrypt(plaintext, testKey)
        cryptoManager.decrypt(encrypted, differentKey)
    }

    @Test(expected = AEADBadTagException::class)
    fun `decrypt tampered ciphertext throws AEADBadTagException`() {
        val plaintext = "Tamper test".toByteArray()
        val encrypted = cryptoManager.encrypt(plaintext, testKey)
        encrypted[15] = (encrypted[15].toInt() xor 0xFF).toByte()
        cryptoManager.decrypt(encrypted, testKey)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `decrypt data shorter than IV length throws IllegalArgumentException`() {
        cryptoManager.decrypt(ByteArray(5), testKey)
    }

    @Test
    fun `encrypt and decrypt empty plaintext works`() {
        val plaintext = ByteArray(0)
        val encrypted = cryptoManager.encrypt(plaintext, testKey)
        val decrypted = cryptoManager.decrypt(encrypted, testKey)
        assertArrayEquals(plaintext, decrypted)
    }

    @Test
    fun `encrypt and decrypt large plaintext works`() {
        val plaintext = ByteArray(100_000) { (it % 256).toByte() }
        val encrypted = cryptoManager.encrypt(plaintext, testKey)
        val decrypted = cryptoManager.decrypt(encrypted, testKey)
        assertArrayEquals(plaintext, decrypted)
    }

    @Test
    fun `ciphertext does not contain plaintext`() {
        val plaintext = "FINDME_IN_CIPHERTEXT".toByteArray()
        val encrypted = cryptoManager.encrypt(plaintext, testKey)
        val encryptedString = String(encrypted, Charsets.ISO_8859_1)
        assertNotEquals(
            "Plaintext should not appear in ciphertext",
            true,
            encryptedString.contains("FINDME_IN_CIPHERTEXT"),
        )
    }
}
