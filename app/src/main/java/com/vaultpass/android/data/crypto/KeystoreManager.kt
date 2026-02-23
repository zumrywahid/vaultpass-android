package com.vaultpass.android.data.crypto

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Manages cryptographic keys in the Android Keystore.
 *
 * All keys are hardware-backed (when available), non-exportable, and can optionally
 * require biometric authentication before use.
 */
@Singleton
class KeystoreManager @Inject constructor() {

    private val keyStore: KeyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }

    /**
     * Generates or retrieves an AES-256-GCM key for vault encryption.
     * This key does NOT require biometric auth — it is unlocked by the master password flow.
     */
    fun getOrCreateVaultKey(): SecretKey {
        return getKey(VAULT_KEY_ALIAS) ?: generateKey(
            alias = VAULT_KEY_ALIAS,
            requireBiometric = false,
        )
    }

    /**
     * Generates or retrieves a biometric-bound AES-256-GCM key.
     * Operations with this key require a valid BiometricPrompt CryptoObject.
     */
    fun getOrCreateBiometricKey(): SecretKey {
        return getKey(BIOMETRIC_KEY_ALIAS) ?: generateKey(
            alias = BIOMETRIC_KEY_ALIAS,
            requireBiometric = true,
        )
    }

    /**
     * Creates a Cipher initialized for encryption using the biometric-bound key.
     * The returned Cipher must be passed to BiometricPrompt as a CryptoObject.
     */
    fun getBiometricEncryptCipher(): Cipher {
        val key = getOrCreateBiometricKey()
        return Cipher.getInstance(TRANSFORMATION).apply {
            init(Cipher.ENCRYPT_MODE, key)
        }
    }

    /**
     * Creates a Cipher initialized for decryption using the biometric-bound key.
     * The returned Cipher must be passed to BiometricPrompt as a CryptoObject.
     *
     * @param iv The initialization vector from the original encryption operation.
     */
    fun getBiometricDecryptCipher(iv: ByteArray): Cipher {
        val key = getOrCreateBiometricKey()
        return Cipher.getInstance(TRANSFORMATION).apply {
            init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv))
        }
    }

    /**
     * Encrypts data using the vault key (non-biometric).
     *
     * @return [EncryptedData] containing the ciphertext and IV.
     */
    fun encryptWithVaultKey(plaintext: ByteArray): EncryptedData {
        val key = getOrCreateVaultKey()
        val cipher = Cipher.getInstance(TRANSFORMATION).apply {
            init(Cipher.ENCRYPT_MODE, key)
        }
        val ciphertext = cipher.doFinal(plaintext)
        return EncryptedData(ciphertext = ciphertext, iv = cipher.iv)
    }

    /**
     * Decrypts data using the vault key (non-biometric).
     */
    fun decryptWithVaultKey(encryptedData: EncryptedData): ByteArray {
        val key = getOrCreateVaultKey()
        val cipher = Cipher.getInstance(TRANSFORMATION).apply {
            init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_LENGTH_BITS, encryptedData.iv))
        }
        return cipher.doFinal(encryptedData.ciphertext)
    }

    /**
     * Checks whether a key with the given alias exists in the Keystore.
     */
    fun hasKey(alias: String): Boolean {
        return keyStore.containsAlias(alias)
    }

    /**
     * Deletes a key from the Keystore. Use with caution — data encrypted with
     * this key will become permanently unrecoverable.
     */
    fun deleteKey(alias: String) {
        if (keyStore.containsAlias(alias)) {
            keyStore.deleteEntry(alias)
        }
    }

    /**
     * Deletes the biometric key. Called when biometric enrollment changes
     * or when the user disables biometric unlock.
     */
    fun deleteBiometricKey() {
        deleteKey(BIOMETRIC_KEY_ALIAS)
    }

    private fun getKey(alias: String): SecretKey? {
        return keyStore.getKey(alias, null) as? SecretKey
    }

    private fun generateKey(alias: String, requireBiometric: Boolean): SecretKey {
        val spec = KeyGenParameterSpec.Builder(
            alias,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
        ).apply {
            setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            setKeySize(AES_KEY_SIZE_BITS)
            setRandomizedEncryptionRequired(true)

            if (requireBiometric) {
                setUserAuthenticationRequired(true)
                setInvalidatedByBiometricEnrollment(true)
                // Require biometric (BIOMETRIC_STRONG) for every use of the key.
                // Timeout of 0 means every single crypto operation needs fresh auth.
                setUserAuthenticationParameters(0, KeyProperties.AUTH_BIOMETRIC_STRONG)
            }
        }.build()

        val keyGenerator = KeyGenerator.getInstance(
            KeyProperties.KEY_ALGORITHM_AES,
            ANDROID_KEYSTORE,
        )
        keyGenerator.init(spec)
        return keyGenerator.generateKey()
    }

    companion object {
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val VAULT_KEY_ALIAS = "vaultpass_vault_key"
        const val BIOMETRIC_KEY_ALIAS = "vaultpass_biometric_key"

        private const val AES_KEY_SIZE_BITS = 256
        private const val GCM_TAG_LENGTH_BITS = 128
        private const val TRANSFORMATION =
            "${KeyProperties.KEY_ALGORITHM_AES}/${KeyProperties.BLOCK_MODE_GCM}/${KeyProperties.ENCRYPTION_PADDING_NONE}"
    }
}

/**
 * Holds encrypted data along with the IV needed for decryption.
 */
data class EncryptedData(
    val ciphertext: ByteArray,
    val iv: ByteArray,
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is EncryptedData) return false
        return ciphertext.contentEquals(other.ciphertext) && iv.contentEquals(other.iv)
    }

    override fun hashCode(): Int {
        var result = ciphertext.contentHashCode()
        result = 31 * result + iv.contentHashCode()
        return result
    }
}
