package com.vaultpass.android.data.crypto

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Test

class KeystoreManagerTest {

    @Test
    fun `vault key alias is correct`() {
        assertEquals("vaultpass_vault_key", KeystoreManager.VAULT_KEY_ALIAS)
    }

    @Test
    fun `biometric key alias is correct`() {
        assertEquals("vaultpass_biometric_key", KeystoreManager.BIOMETRIC_KEY_ALIAS)
    }

    @Test
    fun `key aliases are distinct`() {
        assertNotEquals(KeystoreManager.VAULT_KEY_ALIAS, KeystoreManager.BIOMETRIC_KEY_ALIAS)
    }

    @Test
    fun `EncryptedData equals works for identical content`() {
        val data1 = EncryptedData(
            ciphertext = byteArrayOf(1, 2, 3),
            iv = byteArrayOf(4, 5, 6),
        )
        val data2 = EncryptedData(
            ciphertext = byteArrayOf(1, 2, 3),
            iv = byteArrayOf(4, 5, 6),
        )
        assertEquals(data1, data2)
    }

    @Test
    fun `EncryptedData equals returns false for different ciphertext`() {
        val data1 = EncryptedData(
            ciphertext = byteArrayOf(1, 2, 3),
            iv = byteArrayOf(4, 5, 6),
        )
        val data2 = EncryptedData(
            ciphertext = byteArrayOf(7, 8, 9),
            iv = byteArrayOf(4, 5, 6),
        )
        assertFalse(data1 == data2)
    }

    @Test
    fun `EncryptedData equals returns false for different iv`() {
        val data1 = EncryptedData(
            ciphertext = byteArrayOf(1, 2, 3),
            iv = byteArrayOf(4, 5, 6),
        )
        val data2 = EncryptedData(
            ciphertext = byteArrayOf(1, 2, 3),
            iv = byteArrayOf(7, 8, 9),
        )
        assertFalse(data1 == data2)
    }

    @Test
    fun `EncryptedData hashCode is consistent for equal objects`() {
        val data1 = EncryptedData(
            ciphertext = byteArrayOf(1, 2, 3),
            iv = byteArrayOf(4, 5, 6),
        )
        val data2 = EncryptedData(
            ciphertext = byteArrayOf(1, 2, 3),
            iv = byteArrayOf(4, 5, 6),
        )
        assertEquals(data1.hashCode(), data2.hashCode())
    }

    @Test
    fun `EncryptedData hashCode differs for different objects`() {
        val data1 = EncryptedData(
            ciphertext = byteArrayOf(1, 2, 3),
            iv = byteArrayOf(4, 5, 6),
        )
        val data2 = EncryptedData(
            ciphertext = byteArrayOf(7, 8, 9),
            iv = byteArrayOf(10, 11, 12),
        )
        assertNotEquals(data1.hashCode(), data2.hashCode())
    }

    // NOTE: KeystoreManager's key generation and encryption/decryption methods require
    // the Android Keystore, which is only available on real devices or emulators.
    // Those operations should be tested via androidTest instrumented tests.
    // The unit tests here cover the data model and constants.
}
