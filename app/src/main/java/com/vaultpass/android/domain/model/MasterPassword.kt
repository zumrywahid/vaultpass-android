package com.vaultpass.android.domain.model

data class MasterPasswordConfig(
    val salt: ByteArray,
    val iterations: Int = DEFAULT_ARGON2_ITERATIONS,
    val memoryKb: Int = DEFAULT_ARGON2_MEMORY_KB,
    val parallelism: Int = DEFAULT_ARGON2_PARALLELISM,
    val createdAt: Long = System.currentTimeMillis(),
) {
    companion object {
        const val DEFAULT_ARGON2_ITERATIONS = 3
        const val DEFAULT_ARGON2_MEMORY_KB = 65536 // 64 MB
        const val DEFAULT_ARGON2_PARALLELISM = 4
        const val SALT_LENGTH_BYTES = 32
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is MasterPasswordConfig) return false
        return salt.contentEquals(other.salt) &&
            iterations == other.iterations &&
            memoryKb == other.memoryKb &&
            parallelism == other.parallelism
    }

    override fun hashCode(): Int {
        var result = salt.contentHashCode()
        result = 31 * result + iterations
        result = 31 * result + memoryKb
        result = 31 * result + parallelism
        return result
    }
}
