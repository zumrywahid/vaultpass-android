package com.vaultpass.android.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.vaultpass.android.data.local.entity.VaultEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface VaultDao {

    @Query("SELECT * FROM vaults ORDER BY updated_at DESC")
    fun observeAll(): Flow<List<VaultEntity>>

    @Query("SELECT * FROM vaults WHERE id = :id")
    fun observeById(id: String): Flow<VaultEntity?>

    @Query("SELECT * FROM vaults WHERE id = :id")
    suspend fun getById(id: String): VaultEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(vault: VaultEntity)

    @Update
    suspend fun update(vault: VaultEntity)

    @Query("DELETE FROM vaults WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM vaults")
    suspend fun deleteAll()

    @Query("SELECT COUNT(*) FROM vaults")
    suspend fun count(): Int
}
