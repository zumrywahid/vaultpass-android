package com.vaultpass.android.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "vault_entries",
    foreignKeys = [
        ForeignKey(
            entity = VaultEntity::class,
            parentColumns = ["id"],
            childColumns = ["vault_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index("vault_id"),
        Index("category"),
        Index("is_favorite"),
    ],
)
data class VaultEntryEntity(
    @PrimaryKey
    val id: String,
    @ColumnInfo(name = "vault_id")
    val vaultId: String,
    val title: String,
    val username: String,
    @ColumnInfo(name = "encrypted_password")
    val encryptedPassword: String,
    @ColumnInfo(name = "password_iv")
    val passwordIv: String,
    val url: String = "",
    @ColumnInfo(name = "encrypted_notes")
    val encryptedNotes: String = "",
    @ColumnInfo(name = "notes_iv")
    val notesIv: String = "",
    val category: String = "LOGIN",
    @ColumnInfo(name = "is_favorite")
    val isFavorite: Boolean = false,
    @ColumnInfo(name = "created_at")
    val createdAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "updated_at")
    val updatedAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "synced_at")
    val syncedAt: Long? = null,
)
