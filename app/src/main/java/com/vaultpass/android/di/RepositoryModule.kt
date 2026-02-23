package com.vaultpass.android.di

import com.vaultpass.android.data.repository.EntryRepositoryImpl
import com.vaultpass.android.data.repository.VaultRepositoryImpl
import com.vaultpass.android.domain.repository.EntryRepository
import com.vaultpass.android.domain.repository.VaultRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {

    @Binds
    @Singleton
    abstract fun bindVaultRepository(impl: VaultRepositoryImpl): VaultRepository

    @Binds
    @Singleton
    abstract fun bindEntryRepository(impl: EntryRepositoryImpl): EntryRepository
}
