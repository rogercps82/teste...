package com.example.domain.repository

import com.example.database.entity.MeasurementEntity
import kotlinx.coroutines.flow.Flow

interface MeasurementRepository {
    fun getAllMeasurements(): Flow<List<MeasurementEntity>>
    suspend fun getMeasurementById(id: Long): MeasurementEntity?
    suspend fun addMeasurement(entry: MeasurementEntity): Long
    suspend fun updateMeasurement(entry: MeasurementEntity)
    suspend fun deleteMeasurement(id: Long)
}
