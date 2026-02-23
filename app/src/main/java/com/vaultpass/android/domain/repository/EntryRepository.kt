package com.vaultpass.android.domain.repository

import com.vaultpass.android.domain.model.EntryCategory
import com.vaultpass.android.domain.model.VaultEntry
import kotlinx.coroutines.flow.Flow

interface EntryRepository {

    fun observeByVaultId(vaultId: String): Flow<List<VaultEntry>>

    fun observeById(id: String): Flow<VaultEntry?>

    fun observeFavorites(): Flow<List<VaultEntry>>

    fun search(query: String): Flow<List<VaultEntry>>

    suspend fun getById(id: String): VaultEntry?

    suspend fun getByVaultId(vaultId: String): List<VaultEntry>

    suspend fun insert(entry: VaultEntry)

    suspend fun update(entry: VaultEntry)

    suspend fun delete(id: String)

    suspend fun deleteByVaultId(vaultId: String)

    suspend fun getByCategory(category: EntryCategory): List<VaultEntry>

    suspend fun getAll(): List<VaultEntry>
}
