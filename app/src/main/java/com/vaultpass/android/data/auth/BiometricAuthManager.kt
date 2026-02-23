package com.vaultpass.android.data.auth

import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_STRONG
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.vaultpass.android.data.crypto.KeystoreManager
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.crypto.Cipher
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Manages biometric authentication flows using AndroidX BiometricPrompt.
 *
 * Supports crypto-bound biometric auth: the biometric prompt unlocks a Keystore key
 * that can then be used for encryption/decryption operations. This ties the biometric
 * authentication to an actual cryptographic operation, which is stronger than
 * simple "authenticate and return boolean" flows.
 */
@Singleton
class BiometricAuthManager @Inject constructor(
    private val biometricManager: BiometricManager,
    private val keystoreManager: KeystoreManager,
) {

    private val _biometricState: MutableStateFlow<BiometricAvailability>
    val biometricState: StateFlow<BiometricAvailability>

    init {
        _biometricState = MutableStateFlow(queryBiometricAvailability())
        biometricState = _biometricState.asStateFlow()
    }

    /**
     * Checks current device biometric capabilities and enrollment status.
     */
    fun checkBiometricAvailability(): BiometricAvailability {
        return queryBiometricAvailability().also { _biometricState.value = it }
    }

    private fun queryBiometricAvailability(): BiometricAvailability {
        return when (biometricManager.canAuthenticate(BIOMETRIC_STRONG)) {
            BiometricManager.BIOMETRIC_SUCCESS -> BiometricAvailability.Available
            BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE -> BiometricAvailability.NoHardware
            BiometricManager.BIOMETRIC_ERROR_HW_UNAVAILABLE -> BiometricAvailability.HardwareUnavailable
            BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED -> BiometricAvailability.NoneEnrolled
            BiometricManager.BIOMETRIC_ERROR_SECURITY_UPDATE_REQUIRED -> BiometricAvailability.SecurityUpdateRequired
            else -> BiometricAvailability.Unsupported
        }
    }

    /**
     * Refreshes biometric state. Call after returning from settings where the user
     * may have enrolled new biometrics.
     */
    fun refreshState() {
        checkBiometricAvailability()
    }

    /**
     * Returns true if biometric authentication is available and ready for use.
     */
    fun isBiometricAvailable(): Boolean {
        return _biometricState.value == BiometricAvailability.Available
    }

    /**
     * Returns true if the biometric key has been set up (user previously enabled biometric unlock).
     */
    fun isBiometricKeySetUp(): Boolean {
        return keystoreManager.hasKey(KeystoreManager.BIOMETRIC_KEY_ALIAS)
    }

    /**
     * Performs crypto-bound biometric authentication for encrypting data.
     *
     * Use this when setting up biometric unlock: the authenticated cipher encrypts the
     * master-password-derived key, storing the encrypted blob for future biometric unlocks.
     *
     * @param activity The FragmentActivity to host the BiometricPrompt dialog.
     * @param title The title shown in the biometric prompt.
     * @param subtitle Optional subtitle text.
     * @return [BiometricResult] with the authenticated cipher on success.
     */
    suspend fun authenticateForEncryption(
        activity: FragmentActivity,
        title: String = "Verify identity",
        subtitle: String? = "Use biometrics to enable quick unlock",
    ): BiometricResult {
        val cipher = try {
            keystoreManager.getBiometricEncryptCipher()
        } catch (e: Exception) {
            // Key may have been invalidated by biometric enrollment change
            keystoreManager.deleteBiometricKey()
            return BiometricResult.KeyInvalidated
        }
        return authenticate(activity, cipher, title, subtitle)
    }

    /**
     * Performs crypto-bound biometric authentication for decrypting data.
     *
     * Use this during unlock: the authenticated cipher decrypts the stored
     * master-password-derived key blob.
     *
     * @param activity The FragmentActivity to host the BiometricPrompt dialog.
     * @param iv The initialization vector from the original encryption.
     * @param title The title shown in the biometric prompt.
     * @param subtitle Optional subtitle text.
     * @return [BiometricResult] with the authenticated cipher on success.
     */
    suspend fun authenticateForDecryption(
        activity: FragmentActivity,
        iv: ByteArray,
        title: String = "Unlock VaultPass",
        subtitle: String? = "Use biometrics to unlock your vault",
    ): BiometricResult {
        val cipher = try {
            keystoreManager.getBiometricDecryptCipher(iv)
        } catch (e: Exception) {
            keystoreManager.deleteBiometricKey()
            return BiometricResult.KeyInvalidated
        }
        return authenticate(activity, cipher, title, subtitle)
    }

    /**
     * Disables biometric unlock by deleting the biometric-bound Keystore key.
     */
    fun disableBiometricUnlock() {
        keystoreManager.deleteBiometricKey()
    }

    private suspend fun authenticate(
        activity: FragmentActivity,
        cipher: Cipher,
        title: String,
        subtitle: String?,
    ): BiometricResult {
        val resultChannel = Channel<BiometricResult>(Channel.CONFLATED)
        val executor = ContextCompat.getMainExecutor(activity)

        val callback = object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                val authenticatedCipher = result.cryptoObject?.cipher
                if (authenticatedCipher != null) {
                    resultChannel.trySend(BiometricResult.Success(authenticatedCipher))
                } else {
                    resultChannel.trySend(BiometricResult.Error("Authenticated cipher unavailable"))
                }
            }

            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                val result = when (errorCode) {
                    BiometricPrompt.ERROR_USER_CANCELED,
                    BiometricPrompt.ERROR_NEGATIVE_BUTTON,
                    BiometricPrompt.ERROR_CANCELED -> BiometricResult.Cancelled

                    BiometricPrompt.ERROR_LOCKOUT,
                    BiometricPrompt.ERROR_LOCKOUT_PERMANENT -> BiometricResult.Lockout(errString.toString())

                    else -> BiometricResult.Error(errString.toString())
                }
                resultChannel.trySend(result)
            }

            override fun onAuthenticationFailed() {
                // Called on each failed attempt (wrong finger, etc).
                // BiometricPrompt handles retry internally — no action needed here.
            }
        }

        val prompt = BiometricPrompt(activity, executor, callback)

        val promptInfo = BiometricPrompt.PromptInfo.Builder()
            .setTitle(title)
            .apply { if (subtitle != null) setSubtitle(subtitle) }
            .setNegativeButtonText("Use password")
            .setAllowedAuthenticators(BIOMETRIC_STRONG)
            .setConfirmationRequired(false)
            .build()

        prompt.authenticate(promptInfo, BiometricPrompt.CryptoObject(cipher))

        return resultChannel.receive()
    }
}

/**
 * Represents the biometric hardware/enrollment state of the device.
 */
sealed interface BiometricAvailability {
    /** Biometric hardware is present and at least one biometric is enrolled. */
    data object Available : BiometricAvailability

    /** Device has no biometric hardware. */
    data object NoHardware : BiometricAvailability

    /** Biometric hardware exists but is currently unavailable. */
    data object HardwareUnavailable : BiometricAvailability

    /** Biometric hardware exists but no biometrics are enrolled. */
    data object NoneEnrolled : BiometricAvailability

    /** A security update is required before biometrics can be used. */
    data object SecurityUpdateRequired : BiometricAvailability

    /** Biometrics are not supported (unknown error). */
    data object Unsupported : BiometricAvailability
}

/**
 * Result of a biometric authentication attempt.
 */
sealed interface BiometricResult {
    /** Authentication succeeded. Contains the authenticated cipher for crypto operations. */
    data class Success(val cipher: Cipher) : BiometricResult

    /** User cancelled the prompt or tapped the negative button. */
    data object Cancelled : BiometricResult

    /** Too many failed attempts — device is locked out. */
    data class Lockout(val message: String) : BiometricResult

    /** Biometric key was invalidated (e.g., new biometric enrolled). User must re-authenticate with password. */
    data object KeyInvalidated : BiometricResult

    /** An error occurred during authentication. */
    data class Error(val message: String) : BiometricResult
}
