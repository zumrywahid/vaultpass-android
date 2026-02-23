package com.vaultpass.android.domain.model

data class GeneratorConfig(
    val length: Int = DEFAULT_LENGTH,
    val includeUppercase: Boolean = true,
    val includeLowercase: Boolean = true,
    val includeDigits: Boolean = true,
    val includeSymbols: Boolean = true,
    val excludeAmbiguous: Boolean = false,
    val customSymbols: String = DEFAULT_SYMBOLS,
) {
    companion object {
        const val MIN_LENGTH = 8
        const val MAX_LENGTH = 128
        const val DEFAULT_LENGTH = 20
        const val DEFAULT_SYMBOLS = "!@#\$%^&*()-_=+[]{}|;:,.<>?"
        const val AMBIGUOUS_CHARS = "0Ol1I"
    }

    val hasAtLeastOneCharacterSet: Boolean
        get() = includeUppercase || includeLowercase || includeDigits || includeSymbols
}
