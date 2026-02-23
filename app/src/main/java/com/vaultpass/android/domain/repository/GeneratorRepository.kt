package com.vaultpass.android.domain.repository

import com.vaultpass.android.domain.model.GeneratorConfig
import kotlinx.coroutines.flow.Flow

interface GeneratorRepository {

    fun observeConfig(): Flow<GeneratorConfig>

    suspend fun getConfig(): GeneratorConfig

    suspend fun saveConfig(config: GeneratorConfig)
}
