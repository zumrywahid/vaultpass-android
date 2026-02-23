package com.vaultpass.android.data.auth

import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.log2

/**
 * Calculates password strength based on entropy estimation.
 *
 * Entropy is calculated using the character pool size and password length:
 * entropy = length * log2(poolSize)
 *
 * Strength tiers:
 * - Weak: < 40 bits
 * - Fair: 40-59 bits
 * - Good: 60-79 bits
 * - Strong: 80-99 bits
 * - Very Strong: >= 100 bits
 */
@Singleton
class PasswordStrengthCalculator @Inject constructor() {

    fun calculate(password: CharArray): PasswordStrength {
        if (password.isEmpty()) return PasswordStrength(0.0, StrengthLevel.Weak)

        val poolSize = calculatePoolSize(password)
        val entropy = password.size * log2(poolSize.toDouble())

        val level = when {
            entropy < 40 -> StrengthLevel.Weak
            entropy < 60 -> StrengthLevel.Fair
            entropy < 80 -> StrengthLevel.Good
            entropy < 100 -> StrengthLevel.Strong
            else -> StrengthLevel.VeryStrong
        }

        return PasswordStrength(entropy, level)
    }

    private fun calculatePoolSize(password: CharArray): Int {
        var pool = 0
        var hasLower = false
        var hasUpper = false
        var hasDigit = false
        var hasSymbol = false

        for (c in password) {
            when {
                c.isLowerCase() -> hasLower = true
                c.isUpperCase() -> hasUpper = true
                c.isDigit() -> hasDigit = true
                else -> hasSymbol = true
            }
        }

        if (hasLower) pool += 26
        if (hasUpper) pool += 26
        if (hasDigit) pool += 10
        if (hasSymbol) pool += 32

        return pool.coerceAtLeast(1)
    }
}

data class PasswordStrength(
    val entropy: Double,
    val level: StrengthLevel,
) {
    /** Returns a normalized score from 0.0 to 1.0 for UI progress indicators. */
    val normalizedScore: Float
        get() = (entropy / 120.0).coerceIn(0.0, 1.0).toFloat()
}

enum class StrengthLevel {
    Weak,
    Fair,
    Good,
    Strong,
    VeryStrong,
}
