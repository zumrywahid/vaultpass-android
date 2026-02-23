package com.vaultpass.android.ui.auth

import com.vaultpass.android.data.auth.MasterPasswordManager
import com.vaultpass.android.data.auth.MasterPasswordValidator
import com.vaultpass.android.data.auth.PasswordStrength
import com.vaultpass.android.data.auth.PasswordStrengthCalculator
import com.vaultpass.android.data.auth.PasswordViolation
import com.vaultpass.android.data.auth.StrengthLevel
import com.vaultpass.android.data.auth.ValidationResult
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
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
class SetupViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var masterPasswordManager: MasterPasswordManager
    private lateinit var masterPasswordValidator: MasterPasswordValidator
    private lateinit var strengthCalculator: PasswordStrengthCalculator
    private lateinit var viewModel: SetupViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        masterPasswordManager = mockk()
        masterPasswordValidator = mockk()
        strengthCalculator = mockk()
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun createViewModel(): SetupViewModel {
        return SetupViewModel(masterPasswordManager, masterPasswordValidator, strengthCalculator)
    }

    @Test
    fun `initial state is empty`() {
        every { strengthCalculator.calculate(any()) } returns PasswordStrength(0.0, StrengthLevel.Weak)
        viewModel = createViewModel()

        val state = viewModel.uiState.value
        assertEquals("", state.password)
        assertEquals("", state.confirmPassword)
        assertFalse(state.passwordVisible)
        assertFalse(state.isLoading)
        assertFalse(state.setupComplete)
        assertNull(state.error)
    }

    @Test
    fun `onPasswordChanged updates password and strength`() {
        val strength = PasswordStrength(75.0, StrengthLevel.Good)
        every { strengthCalculator.calculate(any()) } returns strength
        every { masterPasswordValidator.validate(any()) } returns ValidationResult.Valid(strength)
        viewModel = createViewModel()

        viewModel.onPasswordChanged("TestPass1!")

        assertEquals("TestPass1!", viewModel.uiState.value.password)
        assertEquals(strength, viewModel.uiState.value.strength)
    }

    @Test
    fun `onConfirmPasswordChanged detects mismatch`() {
        val strength = PasswordStrength(75.0, StrengthLevel.Good)
        every { strengthCalculator.calculate(any()) } returns strength
        every { masterPasswordValidator.validate(any()) } returns ValidationResult.Valid(strength)
        viewModel = createViewModel()

        viewModel.onPasswordChanged("Password1!")
        viewModel.onConfirmPasswordChanged("DifferentPass")

        assertEquals("Passwords do not match", viewModel.uiState.value.confirmError)
    }

    @Test
    fun `onConfirmPasswordChanged clears error when matching`() {
        val strength = PasswordStrength(75.0, StrengthLevel.Good)
        every { strengthCalculator.calculate(any()) } returns strength
        every { masterPasswordValidator.validate(any()) } returns ValidationResult.Valid(strength)
        viewModel = createViewModel()

        viewModel.onPasswordChanged("Password1!")
        viewModel.onConfirmPasswordChanged("Password1!")

        assertNull(viewModel.uiState.value.confirmError)
    }

    @Test
    fun `togglePasswordVisibility toggles state`() {
        every { strengthCalculator.calculate(any()) } returns PasswordStrength(0.0, StrengthLevel.Weak)
        viewModel = createViewModel()

        assertFalse(viewModel.uiState.value.passwordVisible)
        viewModel.togglePasswordVisibility()
        assertTrue(viewModel.uiState.value.passwordVisible)
        viewModel.togglePasswordVisibility()
        assertFalse(viewModel.uiState.value.passwordVisible)
    }

    @Test
    fun `setupMasterPassword fails with mismatched passwords`() {
        val strength = PasswordStrength(75.0, StrengthLevel.Good)
        every { strengthCalculator.calculate(any()) } returns strength
        every { masterPasswordValidator.validate(any()) } returns ValidationResult.Valid(strength)
        viewModel = createViewModel()

        viewModel.onPasswordChanged("Password1!")
        viewModel.onConfirmPasswordChanged("Mismatch2!")
        viewModel.setupMasterPassword()

        assertEquals("Passwords do not match", viewModel.uiState.value.confirmError)
        assertFalse(viewModel.uiState.value.isLoading)
    }

    @Test
    fun `setupMasterPassword fails with invalid password`() {
        val strength = PasswordStrength(20.0, StrengthLevel.Weak)
        val invalidResult = ValidationResult.Invalid(
            listOf(PasswordViolation.TooShort),
            strength,
        )
        every { strengthCalculator.calculate(any()) } returns strength
        every { masterPasswordValidator.validate(any()) } returns invalidResult
        viewModel = createViewModel()

        viewModel.onPasswordChanged("weak")
        viewModel.onConfirmPasswordChanged("weak")
        viewModel.setupMasterPassword()

        assertEquals("Password does not meet requirements", viewModel.uiState.value.error)
    }

    @Test
    fun `setupMasterPassword succeeds with valid password`() = runTest {
        val strength = PasswordStrength(85.0, StrengthLevel.Strong)
        every { strengthCalculator.calculate(any()) } returns strength
        every { masterPasswordValidator.validate(any()) } returns ValidationResult.Valid(strength)
        val fakeKey = SecretKeySpec(ByteArray(32), "AES")
        coEvery { masterPasswordManager.setupMasterPassword(any()) } returns fakeKey
        viewModel = createViewModel()

        viewModel.onPasswordChanged("MyStr0ng!Pass")
        viewModel.onConfirmPasswordChanged("MyStr0ng!Pass")
        viewModel.setupMasterPassword()
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.setupComplete)
        assertFalse(viewModel.uiState.value.isLoading)
    }
}
