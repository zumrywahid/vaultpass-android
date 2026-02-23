package com.vaultpass.android.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.vaultpass.android.data.local.entity.VaultEntryEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface VaultEntryDao {

    @Query("SELECT * FROM vault_entries WHERE vault_id = :vaultId ORDER BY updated_at DESC")
    fun observeByVaultId(vaultId: String): Flow<List<VaultEntryEntity>>

    @Query("SELECT * FROM vault_entries WHERE id = :id")
    fun observeById(id: String): Flow<VaultEntryEntity?>

    @Query("SELECT * FROM vault_entries WHERE is_favorite = 1 ORDER BY updated_at DESC")
    fun observeFavorites(): Flow<List<VaultEntryEntity>>

    @Query(
        """
        SELECT * FROM vault_entries
        WHERE title LIKE '%' || :query || '%'
        OR username LIKE '%' || :query || '%'
        OR url LIKE '%' || :query || '%'
        ORDER BY updated_at DESC
        """
    )
    fun search(query: String): Flow<List<VaultEntryEntity>>

    @Query("SELECT * FROM vault_entries WHERE id = :id")
    suspend fun getById(id: String): VaultEntryEntity?

    @Query("SELECT * FROM vault_entries WHERE vault_id = :vaultId ORDER BY updated_at DESC")
    suspend fun getByVaultId(vaultId: String): List<VaultEntryEntity>

    @Query("SELECT * FROM vault_entries WHERE category = :category ORDER BY updated_at DESC")
    suspend fun getByCategory(category: String): List<VaultEntryEntity>

    @Query("SELECT * FROM vault_entries ORDER BY updated_at DESC")
    suspend fun getAll(): List<VaultEntryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: VaultEntryEntity)

    @Update
    suspend fun update(entry: VaultEntryEntity)

    @Query("DELETE FROM vault_entries WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM vault_entries WHERE vault_id = :vaultId")
    suspend fun deleteByVaultId(vaultId: String)

    @Query("SELECT COUNT(*) FROM vault_entries WHERE vault_id = :vaultId")
    suspend fun countByVaultId(vaultId: String): Int
}
