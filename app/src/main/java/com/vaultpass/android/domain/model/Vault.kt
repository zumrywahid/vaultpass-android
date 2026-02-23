package com.vaultpass.android.domain.model

import java.util.UUID

data class Vault(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val description: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val syncedAt: Long? = null,
    val entryCount: Int = 0,
)
