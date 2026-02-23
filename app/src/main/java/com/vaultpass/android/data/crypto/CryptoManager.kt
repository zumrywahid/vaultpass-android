package com.vaultpass.android.data.crypto

import java.nio.ByteBuffer
import javax.crypto.Cipher
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.inject.Inject
import javax.inject.Singleton

/**
 * High-level encryption/decryption using AES-256-GCM.
 *
 * This manager handles vault entry encryption with derived keys (from the master password)
 * and provides utility methods for encrypting/decrypting arbitrary data.
 *
 * Wire format for encrypted output: [12-byte IV][ciphertext+tag]
 * The IV is prepended to the ciphertext so decryption only needs a single byte array.
 */
@Singleton
class CryptoManager @Inject constructor(
    private val secureRandomProvider: SecureRandomProvider,
) {

    /**
     * Encrypts plaintext bytes using AES-256-GCM with the provided key.
     *
     * @param plaintext The data to encrypt.
     * @param key The AES-256 secret key (typically derived from the master password).
     * @return A byte array containing [IV || ciphertext+GCM-tag].
     */
    fun encrypt(plaintext: ByteArray, key: SecretKey): ByteArray {
        val iv = secureRandomProvider.generateIv()
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv))
        val ciphertext = cipher.doFinal(plaintext)

        // Prepend IV to ciphertext: [IV (12 bytes)][ciphertext + tag]
        val output = ByteBuffer.allocate(iv.size + ciphertext.size)
        output.put(iv)
        output.put(ciphertext)
        return output.array()
    }

    /**
     * Decrypts data that was encrypted with [encrypt].
     *
     * @param encryptedData The byte array containing [IV || ciphertext+GCM-tag].
     * @param key The same AES-256 key used for encryption.
     * @return The decrypted plaintext bytes.
     * @throws javax.crypto.AEADBadTagException if the key is wrong or data was tampered with.
     */
    fun decrypt(encryptedData: ByteArray, key: SecretKey): ByteArray {
        require(encryptedData.size > IV_LENGTH_BYTES) { "Encrypted data too short" }

        val buffer = ByteBuffer.wrap(encryptedData)
        val iv = ByteArray(IV_LENGTH_BYTES)
        buffer.get(iv)
        val ciphertext = ByteArray(buffer.remaining())
        buffer.get(ciphertext)

        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv))
        return cipher.doFinal(ciphertext)
    }

    /**
     * Encrypts a string and returns the result as a Base64-encoded string.
     * Convenient for storing encrypted vault entry fields in Room.
     */
    fun encryptString(plaintext: String, key: SecretKey): String {
        val encrypted = encrypt(plaintext.toByteArray(Charsets.UTF_8), key)
        return android.util.Base64.encodeToString(encrypted, android.util.Base64.NO_WRAP)
    }

    /**
     * Decrypts a Base64-encoded string that was encrypted with [encryptString].
     */
    fun decryptString(encryptedBase64: String, key: SecretKey): String {
        val encrypted = android.util.Base64.decode(encryptedBase64, android.util.Base64.NO_WRAP)
        val decrypted = decrypt(encrypted, key)
        return String(decrypted, Charsets.UTF_8)
    }

    companion object {
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val GCM_TAG_LENGTH_BITS = 128
        private const val IV_LENGTH_BYTES = 12
    }
}
