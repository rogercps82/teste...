package com.example.data.repository

import androidx.room.withTransaction
import com.example.core.constants.AppConstants
import com.example.database.AutovexDatabase
import com.example.database.entity.MeasurementEntity
import com.example.domain.repository.MeasurementRepository
import kotlinx.coroutines.flow.Flow

class MeasurementRepositoryImpl(
    private val database: AutovexDatabase
) : MeasurementRepository {

    private val measurementDao = database.measurementDao()

    override fun getAllMeasurements(): Flow<List<MeasurementEntity>> {
        return measurementDao.getAll()
    }

    override suspend fun getMeasurementById(id: Long): MeasurementEntity? {
        return measurementDao.getById(id)
    }

    override suspend fun addMeasurement(entry: MeasurementEntity): Long = database.withTransaction {
        val entryToInsert = entry.copy(vehicleId = AppConstants.SINGLE_VEHICLE_ID)
        return@withTransaction measurementDao.insert(entryToInsert)
    }

    override suspend fun updateMeasurement(entry: MeasurementEntity) = database.withTransaction {
        val entryToUpdate = entry.copy(vehicleId = AppConstants.SINGLE_VEHICLE_ID)
        measurementDao.update(entryToUpdate)
    }

    override suspend fun deleteMeasurement(id: Long) = database.withTransaction {
        measurementDao.deleteById(id)
    }
}
