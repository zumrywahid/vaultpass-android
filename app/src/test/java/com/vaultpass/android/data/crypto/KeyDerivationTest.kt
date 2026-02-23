package com.vaultpass.android.data.crypto

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Before
import org.junit.Test

class KeyDerivationTest {

    private lateinit var keyDerivation: KeyDerivation
    private lateinit var secureRandomProvider: SecureRandomProvider

    @Before
    fun setUp() {
        secureRandomProvider = SecureRandomProvider()
        keyDerivation = KeyDerivation(secureRandomProvider)
    }

    @Test
    fun `deriveKey produces 256-bit key`() = runTest {
        val password = "test-password".toCharArray()
        val salt = secureRandomProvider.generateSalt()
        val key = keyDerivation.deriveKey(password, salt)
        assertEquals("AES", key.algorithm)
        assertEquals(32, key.encoded.size)
    }

    @Test
    fun `deriveRawBytes produces correct length`() = runTest {
        val password = "test-password".toCharArray()
        val salt = secureRandomProvider.generateSalt()
        val bytes = keyDerivation.deriveRawBytes(password, salt, 32)
        assertEquals(32, bytes.size)
    }

    @Test
    fun `same password and salt produce same key`() = runTest {
        val password = "deterministic-test".toCharArray()
        val salt = ByteArray(16) { it.toByte() } // Fixed salt for deterministic test

        val key1 = keyDerivation.deriveKey(password.clone(), salt)
        val key2 = keyDerivation.deriveKey(password.clone(), salt)

        assertArrayEquals(key1.encoded, key2.encoded)
    }

    @Test
    fun `different passwords produce different keys`() = runTest {
        val salt = ByteArray(16) { it.toByte() }

        val key1 = keyDerivation.deriveKey("password-one".toCharArray(), salt)
        val key2 = keyDerivation.deriveKey("password-two".toCharArray(), salt)

        assertFalse(
            "Different passwords must produce different keys",
            key1.encoded.contentEquals(key2.encoded),
        )
    }

    @Test
    fun `different salts produce different keys`() = runTest {
        val password = "same-password".toCharArray()
        val salt1 = ByteArray(16) { 0 }
        val salt2 = ByteArray(16) { 1 }

        val key1 = keyDerivation.deriveKey(password.clone(), salt1)
        val key2 = keyDerivation.deriveKey(password.clone(), salt2)

        assertFalse(
            "Different salts must produce different keys",
            key1.encoded.contentEquals(key2.encoded),
        )
    }

    @Test
    fun `generateSalt produces correct length`() {
        val salt = keyDerivation.generateSalt()
        assertEquals(SecureRandomProvider.SALT_LENGTH_BYTES, salt.size)
    }

    @Test
    fun `argon2id parameters match OWASP recommendations`() {
        assertEquals(65_536, KeyDerivation.MEMORY_COST_KB)
        assertEquals(3, KeyDerivation.ITERATIONS)
        assertEquals(1, KeyDerivation.PARALLELISM)
        assertEquals(32, KeyDerivation.DERIVED_KEY_LENGTH_BYTES)
    }

    @Test
    fun `deriveKey with unicode password`() = runTest {
        val password = "p@\$\$w0rd日本語\uD83D\uDD12".toCharArray()
        val salt = secureRandomProvider.generateSalt()
        val key = keyDerivation.deriveKey(password, salt)
        assertEquals(32, key.encoded.size)
    }

    @Test
    fun `deriveKey with empty password`() = runTest {
        val password = CharArray(0)
        val salt = secureRandomProvider.generateSalt()
        val key = keyDerivation.deriveKey(password, salt)
        assertEquals(32, key.encoded.size)
    }
}
