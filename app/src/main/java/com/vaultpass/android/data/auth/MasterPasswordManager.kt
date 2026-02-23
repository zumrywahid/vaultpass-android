package com.vaultpass.android.data.auth

import android.util.Base64
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.vaultpass.android.data.crypto.KeyDerivation
import com.vaultpass.android.data.crypto.SecureRandomProvider
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.crypto.SecretKey
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Manages master password creation, storage, and verification.
 *
 * The master password itself is never stored. Instead, we store:
 * - The Argon2id salt (for re-deriving the key)
 * - A verification hash (derived separately from the encryption key)
 *
 * Flow:
 * 1. Setup: user creates master password -> derive salt, verification hash, store both
 * 2. Unlock: user enters password -> re-derive hash with stored salt -> compare with stored hash
 * 3. After verification, derive the encryption key using the same password + salt
 */
@Singleton
class MasterPasswordManager @Inject constructor(
    private val keyDerivation: KeyDerivation,
    private val secureRandomProvider: SecureRandomProvider,
    private val dataStore: DataStore<Preferences>,
) {

    /**
     * Observes whether a master password has been set up.
     */
    val isSetUp: Flow<Boolean> = dataStore.data.map { prefs ->
        prefs[KEY_SALT] != null && prefs[KEY_VERIFICATION_HASH] != null
    }

    /**
     * Checks if the master password has been set up (one-shot).
     */
    suspend fun isMasterPasswordSetUp(): Boolean {
        val prefs = dataStore.data.first()
        return prefs[KEY_SALT] != null && prefs[KEY_VERIFICATION_HASH] != null
    }

    /**
     * Creates and stores a new master password.
     *
     * This generates a random salt, derives a verification hash, and stores both
     * in DataStore. The master password itself is never stored.
     *
     * @param masterPassword The user's chosen master password.
     * @return The derived encryption key (to immediately use for vault creation).
     */
    suspend fun setupMasterPassword(masterPassword: CharArray): SecretKey {
        val salt = secureRandomProvider.generateSalt()

        // Derive the verification hash (32 bytes, separate from the encryption key)
        val verificationHash = keyDerivation.deriveRawBytes(
            masterPassword = masterPassword,
            salt = salt,
            outputLength = VERIFICATION_HASH_LENGTH,
        )

        // Store salt and verification hash
        dataStore.edit { prefs ->
            prefs[KEY_SALT] = Base64.encodeToString(salt, Base64.NO_WRAP)
            prefs[KEY_VERIFICATION_HASH] = Base64.encodeToString(verificationHash, Base64.NO_WRAP)
        }

        // Derive and return the encryption key using a secondary derivation
        // Use a different salt derivation to ensure the verification hash and encryption key are independent
        return keyDerivation.deriveKey(masterPassword, deriveEncryptionSalt(salt))
    }

    /**
     * Verifies the master password against the stored hash.
     *
     * @param masterPassword The password to verify.
     * @return The derived encryption key on success, null if verification fails.
     */
    suspend fun verifyAndDeriveKey(masterPassword: CharArray): SecretKey? {
        val prefs = dataStore.data.first()
        val saltBase64 = prefs[KEY_SALT] ?: return null
        val storedHashBase64 = prefs[KEY_VERIFICATION_HASH] ?: return null

        val salt = Base64.decode(saltBase64, Base64.NO_WRAP)
        val storedHash = Base64.decode(storedHashBase64, Base64.NO_WRAP)

        val derivedHash = keyDerivation.deriveRawBytes(
            masterPassword = masterPassword,
            salt = salt,
            outputLength = VERIFICATION_HASH_LENGTH,
        )

        // Constant-time comparison to prevent timing attacks
        if (!constantTimeEquals(derivedHash, storedHash)) {
            return null
        }

        // Password verified — derive the encryption key
        return keyDerivation.deriveKey(masterPassword, deriveEncryptionSalt(salt))
    }

    /**
     * Changes the master password. Requires the current password for verification.
     *
     * @param currentPassword The current master password.
     * @param newPassword The new master password.
     * @return A pair of (old encryption key, new encryption key) for re-encrypting the vault,
     *         or null if the current password is incorrect.
     */
    suspend fun changeMasterPassword(
        currentPassword: CharArray,
        newPassword: CharArray,
    ): Pair<SecretKey, SecretKey>? {
        val oldKey = verifyAndDeriveKey(currentPassword) ?: return null
        val newKey = setupMasterPassword(newPassword)
        return Pair(oldKey, newKey)
    }

    /**
     * Clears all master password data. Used during vault reset.
     */
    suspend fun clearMasterPassword() {
        dataStore.edit { prefs ->
            prefs.remove(KEY_SALT)
            prefs.remove(KEY_VERIFICATION_HASH)
        }
    }

    /**
     * Derives a secondary salt for encryption key derivation.
     * This ensures the verification hash and encryption key are derived from different inputs,
     * so compromising one does not reveal the other.
     */
    private fun deriveEncryptionSalt(baseSalt: ByteArray): ByteArray {
        val encSalt = baseSalt.copyOf()
        // XOR with a constant to create a different but deterministic salt
        for (i in encSalt.indices) {
            encSalt[i] = (encSalt[i].toInt() xor ENCRYPTION_SALT_MASK).toByte()
        }
        return encSalt
    }

    /**
     * Constant-time byte array comparison to prevent timing attacks.
     */
    private fun constantTimeEquals(a: ByteArray, b: ByteArray): Boolean {
        if (a.size != b.size) return false
        var result = 0
        for (i in a.indices) {
            result = result or (a[i].toInt() xor b[i].toInt())
        }
        return result == 0
    }

    companion object {
        private val KEY_SALT = stringPreferencesKey("master_password_salt")
        private val KEY_VERIFICATION_HASH = stringPreferencesKey("master_password_hash")
        private const val VERIFICATION_HASH_LENGTH = 32
        private const val ENCRYPTION_SALT_MASK = 0xA5
    }
}
