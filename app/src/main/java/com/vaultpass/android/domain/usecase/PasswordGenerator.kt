package com.vaultpass.android.domain.usecase

import java.security.SecureRandom
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.ln

data class PasswordConfig(
    val length: Int = 16,
    val includeUppercase: Boolean = true,
    val includeLowercase: Boolean = true,
    val includeNumbers: Boolean = true,
    val includeSymbols: Boolean = true,
    val excludeAmbiguous: Boolean = false,
)

enum class PasswordStrength(val label: String) {
    WEAK("Weak"),
    FAIR("Fair"),
    GOOD("Good"),
    STRONG("Strong"),
    VERY_STRONG("Very Strong"),
}

@Singleton
class PasswordGenerator @Inject constructor() {

    private val secureRandom = SecureRandom()

    private companion object {
        const val UPPERCASE = "ABCDEFGHIJKLMNOPQRSTUVWXYZ"
        const val LOWERCASE = "abcdefghijklmnopqrstuvwxyz"
        const val NUMBERS = "0123456789"
        const val SYMBOLS = "!@#\$%^&*()_+-=[]{}|;:',.<>?/~`"
        const val AMBIGUOUS = "0OIl1|"
    }

    fun generate(config: PasswordConfig): String {
        val charPool = buildCharPool(config)
        if (charPool.isEmpty()) return ""

        val requiredChars = mutableListOf<Char>()
        if (config.includeUppercase) requiredChars.add(randomCharFrom(filterAmbiguous(UPPERCASE, config)))
        if (config.includeLowercase) requiredChars.add(randomCharFrom(filterAmbiguous(LOWERCASE, config)))
        if (config.includeNumbers) requiredChars.add(randomCharFrom(filterAmbiguous(NUMBERS, config)))
        if (config.includeSymbols) requiredChars.add(randomCharFrom(filterAmbiguous(SYMBOLS, config)))

        if (config.length <= requiredChars.size) {
            return shuffled(requiredChars.take(config.length))
        }

        val remaining = config.length - requiredChars.size
        val allChars = requiredChars + List(remaining) { randomCharFrom(charPool) }
        return shuffled(allChars)
    }

    fun calculateStrength(password: String): PasswordStrength {
        if (password.isEmpty()) return PasswordStrength.WEAK

        val poolSize = estimatePoolSize(password)
        val entropy = password.length * (ln(poolSize.toDouble()) / ln(2.0))

        return when {
            entropy < 28 -> PasswordStrength.WEAK
            entropy < 36 -> PasswordStrength.FAIR
            entropy < 60 -> PasswordStrength.GOOD
            entropy < 80 -> PasswordStrength.STRONG
            else -> PasswordStrength.VERY_STRONG
        }
    }

    private fun buildCharPool(config: PasswordConfig): String {
        val pool = StringBuilder()
        if (config.includeUppercase) pool.append(filterAmbiguous(UPPERCASE, config))
        if (config.includeLowercase) pool.append(filterAmbiguous(LOWERCASE, config))
        if (config.includeNumbers) pool.append(filterAmbiguous(NUMBERS, config))
        if (config.includeSymbols) pool.append(filterAmbiguous(SYMBOLS, config))
        return pool.toString()
    }

    private fun filterAmbiguous(chars: String, config: PasswordConfig): String {
        return if (config.excludeAmbiguous) {
            chars.filter { it !in AMBIGUOUS }
        } else {
            chars
        }
    }

    private fun randomCharFrom(chars: String): Char {
        return chars[secureRandom.nextInt(chars.length)]
    }

    private fun shuffled(chars: List<Char>): String {
        val array = chars.toCharArray()
        for (i in array.indices.reversed()) {
            val j = secureRandom.nextInt(i + 1)
            val temp = array[i]
            array[i] = array[j]
            array[j] = temp
        }
        return String(array)
    }

    private fun estimatePoolSize(password: String): Int {
        var size = 0
        if (password.any { it.isUpperCase() }) size += 26
        if (password.any { it.isLowerCase() }) size += 26
        if (password.any { it.isDigit() }) size += 10
        if (password.any { !it.isLetterOrDigit() }) size += 30
        return size.coerceAtLeast(1)
    }
}
