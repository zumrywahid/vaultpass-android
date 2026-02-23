package com.vaultpass.android.data.repository

import com.vaultpass.android.data.crypto.CryptoManager
import com.vaultpass.android.data.crypto.SessionKeyHolder
import com.vaultpass.android.data.local.dao.VaultEntryDao
import com.vaultpass.android.domain.model.EntryCategory
import com.vaultpass.android.domain.model.VaultEntry
import com.vaultpass.android.domain.repository.EntryRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class EntryRepositoryImpl @Inject constructor(
    private val vaultEntryDao: VaultEntryDao,
    private val cryptoManager: CryptoManager,
    private val sessionKeyHolder: SessionKeyHolder,
) : EntryRepository {

    override fun observeByVaultId(vaultId: String): Flow<List<VaultEntry>> {
        return vaultEntryDao.observeByVaultId(vaultId).map { entities ->
            entities.map { it.toDomain(::decryptField, ::decryptField) }
        }
    }

    override fun observeById(id: String): Flow<VaultEntry?> {
        return vaultEntryDao.observeById(id).map { entity ->
            entity?.toDomain(::decryptField, ::decryptField)
        }
    }

    override fun observeFavorites(): Flow<List<VaultEntry>> {
        return vaultEntryDao.observeFavorites().map { entities ->
            entities.map { it.toDomain(::decryptField, ::decryptField) }
        }
    }

    override fun search(query: String): Flow<List<VaultEntry>> {
        return vaultEntryDao.search(query).map { entities ->
            entities.map { it.toDomain(::decryptField, ::decryptField) }
        }
    }

    override suspend fun getById(id: String): VaultEntry? {
        return vaultEntryDao.getById(id)?.toDomain(::decryptField, ::decryptField)
    }

    override suspend fun getByVaultId(vaultId: String): List<VaultEntry> {
        return vaultEntryDao.getByVaultId(vaultId).map {
            it.toDomain(::decryptField, ::decryptField)
        }
    }

    override suspend fun insert(entry: VaultEntry) {
        val entity = entry.toEntity(::encryptField, ::encryptField)
        vaultEntryDao.insert(entity)
    }

    override suspend fun update(entry: VaultEntry) {
        val entity = entry.toEntity(::encryptField, ::encryptField)
        vaultEntryDao.update(entity)
    }

    override suspend fun delete(id: String) {
        vaultEntryDao.deleteById(id)
    }

    override suspend fun deleteByVaultId(vaultId: String) {
        vaultEntryDao.deleteByVaultId(vaultId)
    }

    override suspend fun getByCategory(category: EntryCategory): List<VaultEntry> {
        return vaultEntryDao.getByCategory(category.name).map {
            it.toDomain(::decryptField, ::decryptField)
        }
    }

    override suspend fun getAll(): List<VaultEntry> {
        return vaultEntryDao.getAll().map {
            it.toDomain(::decryptField, ::decryptField)
        }
    }

    private fun encryptField(plaintext: String): Pair<String, String> {
        val key = sessionKeyHolder.getKey()
        val encrypted = cryptoManager.encryptString(plaintext, key)
        // The IV is embedded in the encrypted output (first 12 bytes before Base64),
        // so we store an empty IV string since CryptoManager handles it internally.
        return encrypted to ""
    }

    private fun decryptField(encryptedBase64: String): String {
        if (encryptedBase64.isEmpty()) return ""
        val key = sessionKeyHolder.getKey()
        return cryptoManager.decryptString(encryptedBase64, key)
    }
}
