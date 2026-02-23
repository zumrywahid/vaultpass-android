package com.vaultpass.android.data.auth

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class PasswordStrengthCalculatorTest {

    private lateinit var calculator: PasswordStrengthCalculator

    @Before
    fun setUp() {
        calculator = PasswordStrengthCalculator()
    }

    @Test
    fun `empty password is Weak`() {
        val result = calculator.calculate(CharArray(0))
        assertEquals(StrengthLevel.Weak, result.level)
        assertEquals(0.0, result.entropy, 0.001)
    }

    @Test
    fun `short numeric password is Weak`() {
        val result = calculator.calculate("1234".toCharArray())
        assertEquals(StrengthLevel.Weak, result.level)
    }

    @Test
    fun `lowercase only password of 8 chars is less than 40 bits`() {
        // 8 * log2(26) = 8 * 4.7 = 37.6 bits
        val result = calculator.calculate("abcdefgh".toCharArray())
        assertEquals(StrengthLevel.Weak, result.level)
    }

    @Test
    fun `mixed case with digits and symbols reaches Good`() {
        // 14 chars with all types: pool = 94, 14 * log2(94) = 14 * 6.55 = 91.7 bits
        val result = calculator.calculate("Abc123!@defGHI".toCharArray())
        assertTrue(result.entropy >= 80)
        assertTrue(result.level == StrengthLevel.Strong || result.level == StrengthLevel.VeryStrong)
    }

    @Test
    fun `long password with all character types is VeryStrong`() {
        // 20 chars mixed: pool = 94, 20 * 6.55 = 131 bits
        val result = calculator.calculate("MyP@ssw0rd!XyZ#2024ab".toCharArray())
        assertEquals(StrengthLevel.VeryStrong, result.level)
    }

    @Test
    fun `normalizedScore is between 0 and 1`() {
        val passwords = listOf("", "a", "abc123", "Abc123!@defGHIjklMNO")
        for (pw in passwords) {
            val result = calculator.calculate(pw.toCharArray())
            assertTrue(result.normalizedScore in 0.0f..1.0f)
        }
    }

    @Test
    fun `only digits pool size is 10`() {
        // 10 chars of digits: 10 * log2(10) = 10 * 3.32 = 33.2 bits (Weak)
        val result = calculator.calculate("0123456789".toCharArray())
        assertEquals(StrengthLevel.Weak, result.level)
    }

    @Test
    fun `only lowercase pool size is 26`() {
        // 12 chars lowercase: 12 * log2(26) = 12 * 4.7 = 56.4 bits (Fair)
        val result = calculator.calculate("abcdefghijkl".toCharArray())
        assertEquals(StrengthLevel.Fair, result.level)
    }

    @Test
    fun `mixed upper and lower pool size is 52`() {
        // 12 chars mixed case: 12 * log2(52) = 12 * 5.7 = 68.4 bits (Good)
        val result = calculator.calculate("AbCdEfGhIjKl".toCharArray())
        assertEquals(StrengthLevel.Good, result.level)
    }

    @Test
    fun `strength levels are ordered correctly`() {
        val weak = calculator.calculate("abc".toCharArray())
        val fair = calculator.calculate("abcdefghijkl".toCharArray())
        val good = calculator.calculate("AbCdEfGhIjKl".toCharArray())

        assertTrue(weak.entropy < fair.entropy)
        assertTrue(fair.entropy < good.entropy)
    }
}
