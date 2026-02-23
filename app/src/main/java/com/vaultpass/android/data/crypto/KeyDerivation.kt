package com.vaultpass.android.data.crypto

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.bouncycastle.crypto.generators.Argon2BytesGenerator
import org.bouncycastle.crypto.params.Argon2Parameters
import javax.crypto.SecretKey
import javax.crypto.spec.SecretKeySpec
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Derives cryptographic keys from a master password using Argon2id.
 *
 * Argon2id is the recommended algorithm for password hashing (RFC 9106, OWASP).
 * It combines data-dependent (Argon2d) and data-independent (Argon2i) passes
 * to resist both side-channel and GPU/ASIC attacks.
 *
 * Parameters follow OWASP recommendations for mobile devices:
 * - Memory: 64 MB (balances security vs. mobile memory constraints)
 * - Iterations: 3
 * - Parallelism: 1 (single-threaded on mobile for predictable timing)
 */
@Singleton
class KeyDerivation @Inject constructor(
    private val secureRandomProvider: SecureRandomProvider,
) {

    /**
     * Derives a 256-bit AES key from the master password and salt.
     * This key is used to encrypt/decrypt the vault.
     *
     * @param masterPassword The user's master password.
     * @param salt A 16-byte random salt (use [SecureRandomProvider.generateSalt] for new salts).
     * @return A [SecretKey] suitable for AES-256-GCM operations.
     */
    suspend fun deriveKey(masterPassword: CharArray, salt: ByteArray): SecretKey {
        return withContext(Dispatchers.Default) {
            val keyBytes = deriveRawBytes(masterPassword, salt, DERIVED_KEY_LENGTH_BYTES)
            SecretKeySpec(keyBytes, "AES")
        }
    }

    /**
     * Derives raw bytes from the master password. Used for key derivation
     * and for creating a password hash for verification.
     *
     * @param masterPassword The user's master password.
     * @param salt A 16-byte random salt.
     * @param outputLength The desired output length in bytes.
     * @return The derived bytes.
     */
    suspend fun deriveRawBytes(
        masterPassword: CharArray,
        salt: ByteArray,
        outputLength: Int = DERIVED_KEY_LENGTH_BYTES,
    ): ByteArray {
        return withContext(Dispatchers.Default) {
            val passwordBytes = charArrayToBytes(masterPassword)
            try {
                val params = Argon2Parameters.Builder(Argon2Parameters.ARGON2_id)
                    .withSalt(salt)
                    .withMemoryAsKB(MEMORY_COST_KB)
                    .withIterations(ITERATIONS)
                    .withParallelism(PARALLELISM)
                    .build()

                val generator = Argon2BytesGenerator()
                generator.init(params)

                val output = ByteArray(outputLength)
                generator.generateBytes(passwordBytes, output)
                output
            } finally {
                passwordBytes.fill(0)
            }
        }
    }

    /**
     * Generates a fresh salt for key derivation.
     */
    fun generateSalt(): ByteArray = secureRandomProvider.generateSalt()

    /**
     * Converts a CharArray to a ByteArray using UTF-8 encoding.
     * The caller is responsible for clearing the returned byte array.
     */
    private fun charArrayToBytes(chars: CharArray): ByteArray {
        val charBuffer = java.nio.CharBuffer.wrap(chars)
        val byteBuffer = Charsets.UTF_8.encode(charBuffer)
        val bytes = ByteArray(byteBuffer.remaining())
        byteBuffer.get(bytes)
        // Clear the ByteBuffer
        byteBuffer.array().fill(0)
        return bytes
    }

    companion object {
        /** 64 MB memory cost — balances security and mobile device constraints. */
        const val MEMORY_COST_KB = 65_536

        /** Number of Argon2id iterations (passes). */
        const val ITERATIONS = 3

        /** Single-threaded for predictable timing on mobile. */
        const val PARALLELISM = 1

        /** AES-256 key length. */
        const val DERIVED_KEY_LENGTH_BYTES = 32
    }
}
