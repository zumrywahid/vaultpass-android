package com.vaultpass.android.data.crypto

import java.security.SecureRandom
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Provides cryptographically secure random bytes for IVs, salts, and password generation.
 * Uses [java.security.SecureRandom] which on Android uses /dev/urandom.
 */
@Singleton
class SecureRandomProvider @Inject constructor() {

    private val secureRandom = SecureRandom()

    /**
     * Generates a random salt for Argon2id key derivation.
     * OWASP recommends at least 16 bytes (128 bits) for salts.
     */
    fun generateSalt(): ByteArray = generateBytes(SALT_LENGTH_BYTES)

    /**
     * Generates a random IV for AES-256-GCM encryption.
     * GCM standard recommends 12 bytes (96 bits) for the IV/nonce.
     */
    fun generateIv(): ByteArray = generateBytes(IV_LENGTH_BYTES)

    /**
     * Generates the specified number of cryptographically random bytes.
     */
    fun generateBytes(length: Int): ByteArray {
        require(length > 0) { "Length must be positive" }
        val bytes = ByteArray(length)
        secureRandom.nextBytes(bytes)
        return bytes
    }

    companion object {
        const val SALT_LENGTH_BYTES = 16
        const val IV_LENGTH_BYTES = 12
    }
}
