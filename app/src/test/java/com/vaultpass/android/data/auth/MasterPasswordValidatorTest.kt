package com.vaultpass.android.data.auth

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class MasterPasswordValidatorTest {

    private lateinit var validator: MasterPasswordValidator

    @Before
    fun setUp() {
        val calculator = PasswordStrengthCalculator()
        validator = MasterPasswordValidator(calculator)
    }

    @Test
    fun `valid password passes all checks`() {
        val result = validator.validate("MyStr0ng!Pass".toCharArray())
        assertTrue(result.isValid)
    }

    @Test
    fun `too short password fails`() {
        val result = validator.validate("Ab1!short".toCharArray())
        assertFalse(result.isValid)
        assertTrue(result is ValidationResult.Invalid)
        assertTrue((result as ValidationResult.Invalid).violations.contains(PasswordViolation.TooShort))
    }

    @Test
    fun `missing uppercase fails`() {
        val result = validator.validate("mystr0ng!passw".toCharArray())
        assertFalse(result.isValid)
        assertTrue((result as ValidationResult.Invalid).violations.contains(PasswordViolation.MissingUppercase))
    }

    @Test
    fun `missing lowercase fails`() {
        val result = validator.validate("MYSTR0NG!PASSW".toCharArray())
        assertFalse(result.isValid)
        assertTrue((result as ValidationResult.Invalid).violations.contains(PasswordViolation.MissingLowercase))
    }

    @Test
    fun `missing digit fails`() {
        val result = validator.validate("MyStrong!Passw".toCharArray())
        assertFalse(result.isValid)
        assertTrue((result as ValidationResult.Invalid).violations.contains(PasswordViolation.MissingDigit))
    }

    @Test
    fun `missing special character fails`() {
        val result = validator.validate("MyStr0ngPasswd".toCharArray())
        assertFalse(result.isValid)
        assertTrue((result as ValidationResult.Invalid).violations.contains(PasswordViolation.MissingSpecial))
    }

    @Test
    fun `empty password has multiple violations`() {
        val result = validator.validate(CharArray(0))
        assertFalse(result.isValid)
        val violations = (result as ValidationResult.Invalid).violations
        assertTrue(violations.contains(PasswordViolation.TooShort))
        assertTrue(violations.contains(PasswordViolation.MissingUppercase))
        assertTrue(violations.contains(PasswordViolation.MissingLowercase))
        assertTrue(violations.contains(PasswordViolation.MissingDigit))
        assertTrue(violations.contains(PasswordViolation.MissingSpecial))
    }

    @Test
    fun `too long password fails`() {
        val longPassword = "A1!" + "a".repeat(126) // 129 chars
        val result = validator.validate(longPassword.toCharArray())
        assertFalse(result.isValid)
        assertTrue((result as ValidationResult.Invalid).violations.contains(PasswordViolation.TooLong))
    }

    @Test
    fun `exactly max length password does not fail TooLong`() {
        // 128 chars with all character types
        val maxPassword = "Aa1!" + "b".repeat(124)
        val result = validator.validate(maxPassword.toCharArray())
        if (result is ValidationResult.Invalid) {
            assertFalse(result.violations.contains(PasswordViolation.TooLong))
        }
    }

    @Test
    fun `password containing common pattern fails`() {
        val result = validator.validate("MyPassword1!x".toCharArray())
        assertFalse(result.isValid)
        assertTrue((result as ValidationResult.Invalid).violations.contains(PasswordViolation.CommonPattern))
    }

    @Test
    fun `password containing qwerty pattern fails`() {
        val result = validator.validate("Qwerty12345!!".toCharArray())
        assertFalse(result.isValid)
        assertTrue((result as ValidationResult.Invalid).violations.contains(PasswordViolation.CommonPattern))
    }

    @Test
    fun `common pattern check is case insensitive`() {
        val result = validator.validate("xPASSWORDx1!a".toCharArray())
        assertFalse(result.isValid)
        assertTrue((result as ValidationResult.Invalid).violations.contains(PasswordViolation.CommonPattern))
    }

    @Test
    fun `non-common password does not trigger CommonPattern`() {
        val result = validator.validate("MyStr0ng!Pass".toCharArray())
        if (result is ValidationResult.Invalid) {
            assertFalse(result.violations.contains(PasswordViolation.CommonPattern))
        }
    }

    @Test
    fun `minimum length is 12`() {
        assertEquals(12, MasterPasswordValidator.MIN_LENGTH)
    }

    @Test
    fun `maximum length is 128`() {
        assertEquals(128, MasterPasswordValidator.MAX_LENGTH)
    }

    @Test
    fun `minimum entropy is 60 bits`() {
        assertEquals(60.0, MasterPasswordValidator.MIN_ENTROPY_BITS, 0.001)
    }

    @Test
    fun `exactly 12 chars with all types is valid`() {
        val result = validator.validate("Abc1!efghijk".toCharArray())
        assertTrue(result.isValid)
    }

    @Test
    fun `result always includes strength`() {
        val valid = validator.validate("MyStr0ng!Pass".toCharArray())
        assertTrue(valid.strength.entropy > 0)

        val invalid = validator.validate("weak".toCharArray())
        assertTrue(invalid.strength.entropy > 0)
    }
}
