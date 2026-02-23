package com.vaultpass.android.data.crypto

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import javax.crypto.AEADBadTagException

/**
 * Integration tests verifying the full crypto pipeline:
 * master password -> Argon2id key derivation -> AES-256-GCM encrypt/decrypt.
 */
class CryptoIntegrationTest {

    private lateinit var secureRandomProvider: SecureRandomProvider
    private lateinit var keyDerivation: KeyDerivation
    private lateinit var cryptoManager: CryptoManager

    @Before
    fun setUp() {
        secureRandomProvider = SecureRandomProvider()
        keyDerivation = KeyDerivation(secureRandomProvider)
        cryptoManager = CryptoManager(secureRandomProvider)
    }

    @Test
    fun `full pipeline - derive key then encrypt and decrypt`() = runTest {
        val masterPassword = "MyS3cure!P@ssword".toCharArray()
        val salt = secureRandomProvider.generateSalt()

        val key = keyDerivation.deriveKey(masterPassword, salt)

        val secret = "bank-account-password-12345"
        val encrypted = cryptoManager.encrypt(secret.toByteArray(), key)
        val decrypted = cryptoManager.decrypt(encrypted, key)

        assertEquals(secret, String(decrypted))
    }

    @Test
    fun `same master password with same salt decrypts data`() = runTest {
        val masterPassword = "consistent-password".toCharArray()
        val salt = ByteArray(16) { (it * 7).toByte() }

        // Encrypt with derived key
        val encryptionKey = keyDerivation.deriveKey(masterPassword.clone(), salt)
        val encrypted = cryptoManager.encrypt("vault-secret".toByteArray(), encryptionKey)

        // Re-derive the same key (simulating app restart)
        val decryptionKey = keyDerivation.deriveKey(masterPassword.clone(), salt)
        val decrypted = cryptoManager.decrypt(encrypted, decryptionKey)

        assertEquals("vault-secret", String(decrypted))
    }

    @Test(expected = AEADBadTagException::class)
    fun `wrong master password cannot decrypt data`() = runTest {
        val salt = ByteArray(16) { it.toByte() }

        val correctKey = keyDerivation.deriveKey("correct-password".toCharArray(), salt)
        val encrypted = cryptoManager.encrypt("secret".toByteArray(), correctKey)

        val wrongKey = keyDerivation.deriveKey("wrong-password".toCharArray(), salt)
        cryptoManager.decrypt(encrypted, wrongKey) // Should throw
    }

    @Test
    fun `multiple vault entries encrypted with same key`() = runTest {
        val masterPassword = "vault-master".toCharArray()
        val salt = secureRandomProvider.generateSalt()
        val key = keyDerivation.deriveKey(masterPassword, salt)

        val entries = listOf(
            "gmail: p@ss1",
            "github: s3cur3!token",
            "bank: 9876-pin",
        )

        val encryptedEntries = entries.map { cryptoManager.encrypt(it.toByteArray(), key) }
        val decryptedEntries = encryptedEntries.map { String(cryptoManager.decrypt(it, key)) }

        assertEquals(entries, decryptedEntries)
    }
}
