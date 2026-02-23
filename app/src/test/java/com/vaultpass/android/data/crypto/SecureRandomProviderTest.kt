package com.vaultpass.android.data.crypto

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class SecureRandomProviderTest {

    private val provider = SecureRandomProvider()

    @Test
    fun `generateSalt returns correct length`() {
        val salt = provider.generateSalt()
        assertEquals(SecureRandomProvider.SALT_LENGTH_BYTES, salt.size)
    }

    @Test
    fun `generateIv returns correct length`() {
        val iv = provider.generateIv()
        assertEquals(SecureRandomProvider.IV_LENGTH_BYTES, iv.size)
    }

    @Test
    fun `generateBytes returns requested length`() {
        val bytes = provider.generateBytes(64)
        assertEquals(64, bytes.size)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `generateBytes rejects zero length`() {
        provider.generateBytes(0)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `generateBytes rejects negative length`() {
        provider.generateBytes(-1)
    }

    @Test
    fun `consecutive salts are different`() {
        val salt1 = provider.generateSalt()
        val salt2 = provider.generateSalt()
        assertFalse(
            "Two consecutive salts should not be identical",
            salt1.contentEquals(salt2),
        )
    }

    @Test
    fun `consecutive IVs are different`() {
        val iv1 = provider.generateIv()
        val iv2 = provider.generateIv()
        assertFalse(
            "Two consecutive IVs should not be identical",
            iv1.contentEquals(iv2),
        )
    }

    @Test
    fun `salt length constant is 16 bytes`() {
        assertEquals(16, SecureRandomProvider.SALT_LENGTH_BYTES)
    }

    @Test
    fun `IV length constant is 12 bytes`() {
        assertEquals(12, SecureRandomProvider.IV_LENGTH_BYTES)
    }
}
