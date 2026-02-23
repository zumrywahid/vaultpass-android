package com.vaultpass.android.domain.usecase

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class PasswordGeneratorTest {

    private lateinit var generator: PasswordGenerator

    @Before
    fun setup() {
        generator = PasswordGenerator()
    }

    @Test
    fun `generate returns password of requested length`() {
        val config = PasswordConfig(length = 20)
        val password = generator.generate(config)
        assertEquals(20, password.length)
    }

    @Test
    fun `generate with minimum length returns valid password`() {
        val config = PasswordConfig(length = 8)
        val password = generator.generate(config)
        assertEquals(8, password.length)
    }

    @Test
    fun `generate with maximum length returns valid password`() {
        val config = PasswordConfig(length = 64)
        val password = generator.generate(config)
        assertEquals(64, password.length)
    }

    @Test
    fun `generate includes uppercase when enabled`() {
        val config = PasswordConfig(
            length = 32,
            includeUppercase = true,
            includeLowercase = false,
            includeNumbers = false,
            includeSymbols = false,
        )
        val password = generator.generate(config)
        assertTrue(password.all { it.isUpperCase() })
    }

    @Test
    fun `generate includes lowercase when enabled`() {
        val config = PasswordConfig(
            length = 32,
            includeUppercase = false,
            includeLowercase = true,
            includeNumbers = false,
            includeSymbols = false,
        )
        val password = generator.generate(config)
        assertTrue(password.all { it.isLowerCase() })
    }

    @Test
    fun `generate includes numbers when enabled`() {
        val config = PasswordConfig(
            length = 32,
            includeUppercase = false,
            includeLowercase = false,
            includeNumbers = true,
            includeSymbols = false,
        )
        val password = generator.generate(config)
        assertTrue(password.all { it.isDigit() })
    }

    @Test
    fun `generate includes symbols when enabled`() {
        val config = PasswordConfig(
            length = 32,
            includeUppercase = false,
            includeLowercase = false,
            includeNumbers = false,
            includeSymbols = true,
        )
        val password = generator.generate(config)
        assertTrue(password.all { !it.isLetterOrDigit() })
    }

    @Test
    fun `generate with all types contains at least one of each`() {
        val config = PasswordConfig(
            length = 16,
            includeUppercase = true,
            includeLowercase = true,
            includeNumbers = true,
            includeSymbols = true,
        )
        // Run multiple times to increase confidence
        repeat(10) {
            val password = generator.generate(config)
            assertTrue("Missing uppercase in: $password", password.any { it.isUpperCase() })
            assertTrue("Missing lowercase in: $password", password.any { it.isLowerCase() })
            assertTrue("Missing digit in: $password", password.any { it.isDigit() })
            assertTrue("Missing symbol in: $password", password.any { !it.isLetterOrDigit() })
        }
    }

    @Test
    fun `generate with empty config returns empty string`() {
        val config = PasswordConfig(
            includeUppercase = false,
            includeLowercase = false,
            includeNumbers = false,
            includeSymbols = false,
        )
        val password = generator.generate(config)
        assertEquals("", password)
    }

    @Test
    fun `generate with excludeAmbiguous does not include ambiguous characters`() {
        val ambiguous = setOf('0', 'O', 'I', 'l', '1', '|')
        val config = PasswordConfig(
            length = 64,
            excludeAmbiguous = true,
            includeUppercase = true,
            includeLowercase = true,
            includeNumbers = true,
            includeSymbols = true,
        )
        repeat(5) {
            val password = generator.generate(config)
            val foundAmbiguous = password.filter { it in ambiguous }
            assertTrue(
                "Found ambiguous chars '$foundAmbiguous' in: $password",
                password.none { it in ambiguous },
            )
        }
    }

    @Test
    fun `generate produces different passwords each time`() {
        val config = PasswordConfig(length = 16)
        val passwords = (1..10).map { generator.generate(config) }.toSet()
        assertTrue("Expected unique passwords, got ${passwords.size}", passwords.size > 1)
    }

    @Test
    fun `calculateStrength returns WEAK for empty password`() {
        assertEquals(PasswordStrength.WEAK, generator.calculateStrength(""))
    }

    @Test
    fun `calculateStrength returns WEAK for short simple password`() {
        assertEquals(PasswordStrength.WEAK, generator.calculateStrength("abc"))
    }

    @Test
    fun `calculateStrength returns higher for longer mixed passwords`() {
        val strength = generator.calculateStrength("aB3\$xY9!mK2@pQ5&")
        assertTrue(
            "Expected STRONG or better, got $strength",
            strength == PasswordStrength.STRONG || strength == PasswordStrength.VERY_STRONG,
        )
    }

    @Test
    fun `calculateStrength considers character variety`() {
        val lowercase = generator.calculateStrength("abcdefghijklmnop")
        val mixed = generator.calculateStrength("aB3\$eF7!hJ2@kL5&")
        assertTrue("Mixed should be stronger than lowercase-only", mixed.ordinal > lowercase.ordinal)
    }

    @Test
    fun `generate with length less than required chars still works`() {
        val config = PasswordConfig(
            length = 2,
            includeUppercase = true,
            includeLowercase = true,
            includeNumbers = true,
            includeSymbols = true,
        )
        val password = generator.generate(config)
        assertEquals(2, password.length)
    }
}
