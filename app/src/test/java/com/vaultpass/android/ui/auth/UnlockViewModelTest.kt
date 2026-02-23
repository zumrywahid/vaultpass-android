package com.vaultpass.android.ui.auth

import com.vaultpass.android.data.auth.BiometricAuthManager
import com.vaultpass.android.data.auth.MasterPasswordManager
import io.mockk.every
import io.mockk.coEvery
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import javax.crypto.spec.SecretKeySpec

@OptIn(ExperimentalCoroutinesApi::class)
class UnlockViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var masterPasswordManager: MasterPasswordManager
    private lateinit var biometricAuthManager: BiometricAuthManager
    private lateinit var viewModel: UnlockViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        masterPasswordManager = mockk()
        biometricAuthManager = mockk()
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun createViewModel(
        isSetUp: Boolean = true,
        biometricAvailable: Boolean = false,
        biometricKeySetUp: Boolean = false,
    ): UnlockViewModel {
        every { masterPasswordManager.isSetUp } returns flowOf(isSetUp)
        every { biometricAuthManager.isBiometricAvailable() } returns biometricAvailable
        every { biometricAuthManager.isBiometricKeySetUp() } returns biometricKeySetUp
        return UnlockViewModel(masterPasswordManager, biometricAuthManager)
    }

    @Test
    fun `initial state detects master password is set up`() = runTest {
        viewModel = createViewModel(isSetUp = true)
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.isCheckingSetup)
        assertTrue(viewModel.uiState.value.isMasterPasswordSetUp)
    }

    @Test
    fun `initial state detects first launch when not set up`() = runTest {
        viewModel = createViewModel(isSetUp = false)
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.isCheckingSetup)
        assertFalse(viewModel.uiState.value.isMasterPasswordSetUp)
    }

    @Test
    fun `initial state reports biometric availability`() = runTest {
        viewModel = createViewModel(biometricAvailable = true, biometricKeySetUp = true)
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.biometricAvailable)
        assertTrue(viewModel.uiState.value.biometricKeySetUp)
    }

    @Test
    fun `onPasswordChanged updates password and clears error`() = runTest {
        viewModel = createViewModel()
        advanceUntilIdle()

        viewModel.onPasswordChanged("test123")

        assertEquals("test123", viewModel.uiState.value.password)
        assertNull(viewModel.uiState.value.error)
    }

    @Test
    fun `togglePasswordVisibility toggles state`() = runTest {
        viewModel = createViewModel()
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.passwordVisible)
        viewModel.togglePasswordVisibility()
        assertTrue(viewModel.uiState.value.passwordVisible)
    }

    @Test
    fun `unlockWithPassword succeeds with correct password`() = runTest {
        viewModel = createViewModel()
        advanceUntilIdle()

        val fakeKey = SecretKeySpec(ByteArray(32), "AES")
        coEvery { masterPasswordManager.verifyAndDeriveKey(any()) } returns fakeKey

        viewModel.onPasswordChanged("CorrectPass1!")
        viewModel.unlockWithPassword()
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.isUnlocked)
        assertFalse(viewModel.uiState.value.isLoading)
    }

    @Test
    fun `unlockWithPassword fails with incorrect password`() = runTest {
        viewModel = createViewModel()
        advanceUntilIdle()

        coEvery { masterPasswordManager.verifyAndDeriveKey(any()) } returns null

        viewModel.onPasswordChanged("WrongPass1!")
        viewModel.unlockWithPassword()
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.isUnlocked)
        assertEquals("Incorrect master password", viewModel.uiState.value.error)
    }

    @Test
    fun `unlockWithPassword does nothing with empty password`() = runTest {
        viewModel = createViewModel()
        advanceUntilIdle()

        viewModel.unlockWithPassword()

        assertFalse(viewModel.uiState.value.isLoading)
        assertFalse(viewModel.uiState.value.isUnlocked)
    }

    @Test
    fun `refreshBiometricState updates biometric state`() = runTest {
        viewModel = createViewModel(biometricAvailable = false)
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.biometricAvailable)

        every { biometricAuthManager.refreshState() } returns Unit
        every { biometricAuthManager.isBiometricAvailable() } returns true
        every { biometricAuthManager.isBiometricKeySetUp() } returns true

        viewModel.refreshBiometricState()

        assertTrue(viewModel.uiState.value.biometricAvailable)
        assertTrue(viewModel.uiState.value.biometricKeySetUp)
        verify { biometricAuthManager.refreshState() }
    }
}
