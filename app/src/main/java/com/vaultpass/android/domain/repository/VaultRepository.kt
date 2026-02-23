package com.vaultpass.android.domain.repository

import com.vaultpass.android.domain.model.Vault
import kotlinx.coroutines.flow.Flow

interface VaultRepository {

    fun observeAll(): Flow<List<Vault>>

    fun observeById(id: String): Flow<Vault?>

    suspend fun getById(id: String): Vault?

    suspend fun insert(vault: Vault)

    suspend fun update(vault: Vault)

    suspend fun delete(id: String)

    suspend fun deleteAll()
}
