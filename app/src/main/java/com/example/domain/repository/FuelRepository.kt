package com.example.domain.repository

import com.example.database.entity.FuelEntryEntity
import kotlinx.coroutines.flow.Flow

interface FuelRepository {
    fun getAllEntries(): Flow<List<FuelEntryEntity>>
    suspend fun getEntryById(id: Long): FuelEntryEntity?
    suspend fun addFuelEntry(entry: FuelEntryEntity): Long
    suspend fun updateFuelEntry(entry: FuelEntryEntity)
    suspend fun deleteFuelEntry(id: Long)
}
