package com.vaultpass.android.data.repository

import com.vaultpass.android.data.local.dao.VaultDao
import com.vaultpass.android.domain.model.Vault
import com.vaultpass.android.domain.repository.VaultRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class VaultRepositoryImpl @Inject constructor(
    private val vaultDao: VaultDao,
) : VaultRepository {

    override fun observeAll(): Flow<List<Vault>> {
        return vaultDao.observeAll().map { entities ->
            entities.map { it.toDomain() }
        }
    }

    override fun observeById(id: String): Flow<Vault?> {
        return vaultDao.observeById(id).map { it?.toDomain() }
    }

    override suspend fun getById(id: String): Vault? {
        return vaultDao.getById(id)?.toDomain()
    }

    override suspend fun insert(vault: Vault) {
        vaultDao.insert(vault.toEntity())
    }

    override suspend fun update(vault: Vault) {
        vaultDao.update(vault.toEntity())
    }

    override suspend fun delete(id: String) {
        vaultDao.deleteById(id)
    }

    override suspend fun deleteAll() {
        vaultDao.deleteAll()
    }
}
