package com.vaultpass.android.domain.model

import java.util.UUID

data class VaultEntry(
    val id: String = UUID.randomUUID().toString(),
    val vaultId: String,
    val title: String,
    val username: String,
    val password: String,
    val url: String = "",
    val notes: String = "",
    val category: EntryCategory = EntryCategory.LOGIN,
    val isFavorite: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val syncedAt: Long? = null,
)

enum class EntryCategory {
    LOGIN,
    CREDIT_CARD,
    SECURE_NOTE,
    IDENTITY,
    OTHER,
}
