package com.vaultpass.android.data.repository

import com.vaultpass.android.data.local.entity.VaultEntity
import com.vaultpass.android.data.local.entity.VaultEntryEntity
import com.vaultpass.android.domain.model.EntryCategory
import com.vaultpass.android.domain.model.Vault
import com.vaultpass.android.domain.model.VaultEntry

fun VaultEntity.toDomain(): Vault {
    return Vault(
        id = id,
        name = name,
        description = description,
        createdAt = createdAt,
        updatedAt = updatedAt,
        syncedAt = syncedAt,
    )
}

fun Vault.toEntity(): VaultEntity {
    return VaultEntity(
        id = id,
        name = name,
        description = description,
        createdAt = createdAt,
        updatedAt = updatedAt,
        syncedAt = syncedAt,
    )
}

/**
 * Maps a Room entity to a domain model.
 * Password and notes are decrypted using the provided decrypt function.
 * If decryption fails, empty strings are used as fallback.
 */
fun VaultEntryEntity.toDomain(
    decryptPassword: (String) -> String,
    decryptNotes: (String) -> String,
): VaultEntry {
    return VaultEntry(
        id = id,
        vaultId = vaultId,
        title = title,
        username = username,
        password = decryptPassword(encryptedPassword),
        url = url,
        notes = if (encryptedNotes.isNotEmpty()) decryptNotes(encryptedNotes) else "",
        category = try { EntryCategory.valueOf(category) } catch (_: Exception) { EntryCategory.OTHER },
        isFavorite = isFavorite,
        createdAt = createdAt,
        updatedAt = updatedAt,
        syncedAt = syncedAt,
    )
}

/**
 * Maps a domain model to a Room entity.
 * Password and notes are encrypted using the provided encrypt function.
 */
fun VaultEntry.toEntity(
    encryptPassword: (String) -> Pair<String, String>,
    encryptNotes: (String) -> Pair<String, String>,
): VaultEntryEntity {
    val (encPwd, pwdIv) = encryptPassword(password)
    val (encNotes, notesIv) = if (notes.isNotEmpty()) encryptNotes(notes) else "" to ""
    return VaultEntryEntity(
        id = id,
        vaultId = vaultId,
        title = title,
        username = username,
        encryptedPassword = encPwd,
        passwordIv = pwdIv,
        url = url,
        encryptedNotes = encNotes,
        notesIv = notesIv,
        category = category.name,
        isFavorite = isFavorite,
        createdAt = createdAt,
        updatedAt = updatedAt,
        syncedAt = syncedAt,
    )
}
