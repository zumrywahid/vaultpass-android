package com.vaultpass.android.ui.generator

import androidx.lifecycle.SavedStateHandle
import com.vaultpass.android.data.clipboard.SecureClipboardManager
import com.vaultpass.android.domain.usecase.PasswordGenerator
import com.vaultpass.android.domain.usecase.PasswordStrength
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.runs
import io.mockk.verify
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class GeneratorViewModelTest {

    private lateinit var viewModel: GeneratorViewModel
    private lateinit var passwordGenerator: PasswordGenerator
    private lateinit var clipboardManager: SecureClipboardManager

    @Before
    fun setup() {
        passwordGenerator = PasswordGenerator()
        clipboardManager = mockk(relaxed = true)
        viewModel = GeneratorViewModel(
            passwordGenerator = passwordGenerator,
            clipboardManager = clipboardManager,
            savedStateHandle = SavedStateHandle(),
        )
    }

    @Test
    fun `initial state generates a password`() {
        val state = viewModel.uiState.value
        assertTrue(state.password.isNotEmpty())
        assertEquals(16, state.length)
        assertTrue(state.includeUppercase)
        assertTrue(state.includeLowercase)
        assertTrue(state.includeNumbers)
        assertTrue(state.includeSymbols)
    }

    @Test
    fun `generatePassword creates non-empty password`() {
        viewModel.generatePassword()
        assertTrue(viewModel.uiState.value.password.isNotEmpty())
    }

    @Test
    fun `setLength updates length and regenerates`() {
        viewModel.setLength(32)
        val state = viewModel.uiState.value
        assertEquals(32, state.length)
        assertEquals(32, state.password.length)
    }

    @Test
    fun `toggleUppercase updates state`() {
        viewModel.toggleUppercase()
        val state = viewModel.uiState.value
        assertEquals(false, state.includeUppercase)
    }

    @Test
    fun `cannot disable all character types`() {
        viewModel.toggleUppercase()
        viewModel.toggleLowercase()
        viewModel.toggleNumbers()
        viewModel.toggleSymbols()
        assertTrue(viewModel.uiState.value.includeSymbols)
    }

    @Test
    fun `copyToClipboard calls clipboard manager and sets copied flag`() {
        viewModel.copyToClipboard()
        val state = viewModel.uiState.value
        assertTrue(state.copied)
        verify { clipboardManager.copyToClipboard("Generated Password", state.password) }
    }

    @Test
    fun `regenerating resets copied flag`() {
        viewModel.copyToClipboard()
        assertTrue(viewModel.uiState.value.copied)
        viewModel.generatePassword()
        assertEquals(false, viewModel.uiState.value.copied)
    }

    @Test
    fun `strength is calculated for generated password`() {
        viewModel.setLength(32)
        val state = viewModel.uiState.value
        assertNotEquals(PasswordStrength.WEAK, state.strength)
    }

    @Test
    fun `toggleExcludeAmbiguous updates state`() {
        viewModel.toggleExcludeAmbiguous()
        assertTrue(viewModel.uiState.value.excludeAmbiguous)
    }

    @Test
    fun `setLength to minimum produces valid password`() {
        viewModel.setLength(8)
        assertEquals(8, viewModel.uiState.value.password.length)
    }

    @Test
    fun `setLength to maximum produces valid password`() {
        viewModel.setLength(64)
        assertEquals(64, viewModel.uiState.value.password.length)
    }
}
