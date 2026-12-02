package com.example.domain.repository

import com.example.database.entity.KmRateConfigEntity
import kotlinx.coroutines.flow.Flow

interface KmRateConfigRepository {
    fun getAllActiveRates(): Flow<List<KmRateConfigEntity>>
    suspend fun getAllRatesSync(): List<KmRateConfigEntity>
    suspend fun getEffectiveRateForTimestamp(timestamp: Long): KmRateConfigEntity?
    suspend fun saveRateConfig(config: KmRateConfigEntity): Long
    suspend fun deleteRateConfig(id: Long): Boolean
}
