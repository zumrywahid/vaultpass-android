package com.vaultpass.android.data.auth

import javax.inject.Inject
import javax.inject.Singleton

/**
 * Validates master password against security requirements.
 *
 * Requirements:
 * - Minimum 12 characters, maximum 128 characters
 * - At least one uppercase letter
 * - At least one lowercase letter
 * - At least one digit
 * - At least one special character
 * - Minimum entropy of 60 bits (Good strength)
 * - Must not match common password patterns
 */
@Singleton
class MasterPasswordValidator @Inject constructor(
    private val strengthCalculator: PasswordStrengthCalculator,
) {

    fun validate(password: CharArray): ValidationResult {
        val violations = mutableListOf<PasswordViolation>()

        if (password.size < MIN_LENGTH) {
            violations.add(PasswordViolation.TooShort)
        }
        if (password.size > MAX_LENGTH) {
            violations.add(PasswordViolation.TooLong)
        }
        if (password.none { it.isUpperCase() }) {
            violations.add(PasswordViolation.MissingUppercase)
        }
        if (password.none { it.isLowerCase() }) {
            violations.add(PasswordViolation.MissingLowercase)
        }
        if (password.none { it.isDigit() }) {
            violations.add(PasswordViolation.MissingDigit)
        }
        if (password.none { !it.isLetterOrDigit() }) {
            violations.add(PasswordViolation.MissingSpecial)
        }
        if (isCommonPattern(password)) {
            violations.add(PasswordViolation.CommonPattern)
        }

        val strength = strengthCalculator.calculate(password)
        if (strength.entropy < MIN_ENTROPY_BITS) {
            violations.add(PasswordViolation.InsufficientEntropy)
        }

        return if (violations.isEmpty()) {
            ValidationResult.Valid(strength)
        } else {
            ValidationResult.Invalid(violations, strength)
        }
    }

    /**
     * Checks if the password contains or matches a common weak pattern.
     * Comparison is case-insensitive to catch variations like "Password123!".
     */
    private fun isCommonPattern(password: CharArray): Boolean {
        val lower = CharArray(password.size) { password[it].lowercaseChar() }
        try {
            val lowerStr = String(lower)
            return COMMON_PATTERNS.any { pattern -> lowerStr.contains(pattern) }
        } finally {
            lower.fill('\u0000')
        }
    }

    companion object {
        const val MIN_LENGTH = 12
        const val MAX_LENGTH = 128
        const val MIN_ENTROPY_BITS = 60.0

        private val COMMON_PATTERNS = listOf(
            "password",
            "123456",
            "qwerty",
            "abc123",
            "letmein",
            "welcome",
            "monkey",
            "master",
            "dragon",
            "login",
            "admin",
            "passw0rd",
            "iloveyou",
            "trustno1",
            "sunshine",
        )
    }
}

sealed interface ValidationResult {
    val strength: PasswordStrength

    data class Valid(override val strength: PasswordStrength) : ValidationResult
    data class Invalid(
        val violations: List<PasswordViolation>,
        override val strength: PasswordStrength,
    ) : ValidationResult

    val isValid: Boolean
        get() = this is Valid
}

enum class PasswordViolation {
    TooShort,
    TooLong,
    MissingUppercase,
    MissingLowercase,
    MissingDigit,
    MissingSpecial,
    CommonPattern,
    InsufficientEntropy,
}
