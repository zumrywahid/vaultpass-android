package com.vaultpass.android.data.crypto

import javax.crypto.SecretKey
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Holds the derived encryption key for the current unlocked session.
 *
 * The key is set after the user authenticates with their master password
 * and cleared when the session locks. All vault encryption/decryption
 * operations use this key.
 */
@Singleton
class SessionKeyHolder @Inject constructor() {

    @Volatile
    private var sessionKey: SecretKey? = null

    fun setKey(key: SecretKey) {
        sessionKey = key
    }

    fun getKey(): SecretKey {
        return sessionKey ?: throw IllegalStateException(
            "Session key not available. User must authenticate first."
        )
    }

    fun getKeyOrNull(): SecretKey? = sessionKey

    fun isUnlocked(): Boolean = sessionKey != null

    /**
     * Clears the session key. Attempts to destroy the underlying key material
     * to minimize the window where the key is accessible in memory.
     */
    fun clear() {
        try {
            sessionKey?.destroy()
        } catch (_: Exception) {
            // SecretKeySpec.destroy() may throw DestroyFailedException
            // on some implementations. We still null the reference.
        }
        sessionKey = null
    }
}
