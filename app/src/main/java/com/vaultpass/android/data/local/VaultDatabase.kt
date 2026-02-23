package com.vaultpass.android.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import com.vaultpass.android.data.local.dao.SyncMetadataDao
import com.vaultpass.android.data.local.dao.VaultDao
import com.vaultpass.android.data.local.dao.VaultEntryDao
import com.vaultpass.android.data.local.entity.SyncMetadataEntity
import com.vaultpass.android.data.local.entity.VaultEntity
import com.vaultpass.android.data.local.entity.VaultEntryEntity

@Database(
    entities = [
        VaultEntity::class,
        VaultEntryEntity::class,
        SyncMetadataEntity::class,
    ],
    version = 1,
    exportSchema = true,
)
abstract class VaultDatabase : RoomDatabase() {
    abstract fun vaultDao(): VaultDao
    abstract fun vaultEntryDao(): VaultEntryDao
    abstract fun syncMetadataDao(): SyncMetadataDao
}
