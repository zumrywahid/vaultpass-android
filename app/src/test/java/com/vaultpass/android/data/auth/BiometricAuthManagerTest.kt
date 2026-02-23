package com.vaultpass.android.data.auth

import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_STRONG
import com.vaultpass.android.data.crypto.KeystoreManager
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class BiometricAuthManagerTest {

    private lateinit var biometricManager: BiometricManager
    private lateinit var keystoreManager: KeystoreManager
    private lateinit var authManager: BiometricAuthManager

    @Before
    fun setup() {
        biometricManager = mockk()
        keystoreManager = mockk(relaxed = true)
    }

    @Test
    fun `checkBiometricAvailability returns Available when hardware and enrollment exist`() {
        every { biometricManager.canAuthenticate(BIOMETRIC_STRONG) } returns BiometricManager.BIOMETRIC_SUCCESS
        authManager = BiometricAuthManager(biometricManager, keystoreManager)

        val result = authManager.checkBiometricAvailability()

        assertEquals(BiometricAvailability.Available, result)
    }

    @Test
    fun `checkBiometricAvailability returns NoHardware when no biometric hardware`() {
        every { biometricManager.canAuthenticate(BIOMETRIC_STRONG) } returns BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE
        authManager = BiometricAuthManager(biometricManager, keystoreManager)

        val result = authManager.checkBiometricAvailability()

        assertEquals(BiometricAvailability.NoHardware, result)
    }

    @Test
    fun `checkBiometricAvailability returns HardwareUnavailable when hardware unavailable`() {
        every { biometricManager.canAuthenticate(BIOMETRIC_STRONG) } returns BiometricManager.BIOMETRIC_ERROR_HW_UNAVAILABLE
        authManager = BiometricAuthManager(biometricManager, keystoreManager)

        val result = authManager.checkBiometricAvailability()

        assertEquals(BiometricAvailability.HardwareUnavailable, result)
    }

    @Test
    fun `checkBiometricAvailability returns NoneEnrolled when no biometrics enrolled`() {
        every { biometricManager.canAuthenticate(BIOMETRIC_STRONG) } returns BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED
        authManager = BiometricAuthManager(biometricManager, keystoreManager)

        val result = authManager.checkBiometricAvailability()

        assertEquals(BiometricAvailability.NoneEnrolled, result)
    }

    @Test
    fun `checkBiometricAvailability returns SecurityUpdateRequired when update needed`() {
        every { biometricManager.canAuthenticate(BIOMETRIC_STRONG) } returns BiometricManager.BIOMETRIC_ERROR_SECURITY_UPDATE_REQUIRED
        authManager = BiometricAuthManager(biometricManager, keystoreManager)

        val result = authManager.checkBiometricAvailability()

        assertEquals(BiometricAvailability.SecurityUpdateRequired, result)
    }

    @Test
    fun `checkBiometricAvailability returns Unsupported for unknown error codes`() {
        every { biometricManager.canAuthenticate(BIOMETRIC_STRONG) } returns -999
        authManager = BiometricAuthManager(biometricManager, keystoreManager)

        val result = authManager.checkBiometricAvailability()

        assertEquals(BiometricAvailability.Unsupported, result)
    }

    @Test
    fun `isBiometricAvailable returns true when state is Available`() {
        every { biometricManager.canAuthenticate(BIOMETRIC_STRONG) } returns BiometricManager.BIOMETRIC_SUCCESS
        authManager = BiometricAuthManager(biometricManager, keystoreManager)

        assertTrue(authManager.isBiometricAvailable())
    }

    @Test
    fun `isBiometricAvailable returns false when state is not Available`() {
        every { biometricManager.canAuthenticate(BIOMETRIC_STRONG) } returns BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE
        authManager = BiometricAuthManager(biometricManager, keystoreManager)

        assertFalse(authManager.isBiometricAvailable())
    }

    @Test
    fun `isBiometricKeySetUp returns true when biometric key exists`() {
        every { biometricManager.canAuthenticate(BIOMETRIC_STRONG) } returns BiometricManager.BIOMETRIC_SUCCESS
        every { keystoreManager.hasKey(KeystoreManager.BIOMETRIC_KEY_ALIAS) } returns true
        authManager = BiometricAuthManager(biometricManager, keystoreManager)

        assertTrue(authManager.isBiometricKeySetUp())
    }

    @Test
    fun `isBiometricKeySetUp returns false when biometric key does not exist`() {
        every { biometricManager.canAuthenticate(BIOMETRIC_STRONG) } returns BiometricManager.BIOMETRIC_SUCCESS
        every { keystoreManager.hasKey(KeystoreManager.BIOMETRIC_KEY_ALIAS) } returns false
        authManager = BiometricAuthManager(biometricManager, keystoreManager)

        assertFalse(authManager.isBiometricKeySetUp())
    }

    @Test
    fun `disableBiometricUnlock calls deleteBiometricKey`() {
        every { biometricManager.canAuthenticate(BIOMETRIC_STRONG) } returns BiometricManager.BIOMETRIC_SUCCESS
        authManager = BiometricAuthManager(biometricManager, keystoreManager)

        authManager.disableBiometricUnlock()

        verify { keystoreManager.deleteBiometricKey() }
    }

    @Test
    fun `refreshState updates biometric state`() {
        every { biometricManager.canAuthenticate(BIOMETRIC_STRONG) } returns BiometricManager.BIOMETRIC_SUCCESS
        authManager = BiometricAuthManager(biometricManager, keystoreManager)
        assertEquals(BiometricAvailability.Available, authManager.biometricState.value)

        every { biometricManager.canAuthenticate(BIOMETRIC_STRONG) } returns BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED
        authManager.refreshState()

        assertEquals(BiometricAvailability.NoneEnrolled, authManager.biometricState.value)
    }

    @Test
    fun `biometricState flow emits initial availability`() {
        every { biometricManager.canAuthenticate(BIOMETRIC_STRONG) } returns BiometricManager.BIOMETRIC_SUCCESS
        authManager = BiometricAuthManager(biometricManager, keystoreManager)

        assertEquals(BiometricAvailability.Available, authManager.biometricState.value)
    }
}
