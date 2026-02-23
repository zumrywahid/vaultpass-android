package com.vaultpass.android.di

import android.content.Context
import androidx.room.Room
import com.vaultpass.android.data.local.VaultDatabase
import com.vaultpass.android.data.local.dao.SyncMetadataDao
import com.vaultpass.android.data.local.dao.VaultDao
import com.vaultpass.android.data.local.dao.VaultEntryDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideVaultDatabase(@ApplicationContext context: Context): VaultDatabase {
        return Room.databaseBuilder(
            context,
            VaultDatabase::class.java,
            "vaultpass.db"
        ).build()
    }

    @Provides
    fun provideVaultDao(database: VaultDatabase): VaultDao = database.vaultDao()

    @Provides
    fun provideVaultEntryDao(database: VaultDatabase): VaultEntryDao = database.vaultEntryDao()

    @Provides
    fun provideSyncMetadataDao(database: VaultDatabase): SyncMetadataDao = database.syncMetadataDao()
}
