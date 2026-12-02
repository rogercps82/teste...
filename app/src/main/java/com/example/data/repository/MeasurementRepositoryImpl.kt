package com.example.data.repository

import androidx.room.withTransaction
import com.example.core.constants.AppConstants
import com.example.core.datastore.PreferencesManager
import com.example.database.AutovexDatabase
import com.example.database.entity.MeasurementEntity
import com.example.domain.model.BackupSourceCatalog
import com.example.domain.repository.MeasurementRepository
import kotlinx.coroutines.flow.Flow

class MeasurementRepositoryImpl(
    private val database: AutovexDatabase,
    private val preferencesManager: PreferencesManager? = null
) : MeasurementRepository {

    private val measurementDao = database.measurementDao()

    override fun getAllMeasurements(): Flow<List<MeasurementEntity>> {
        return measurementDao.getAll()
    }

    override suspend fun getMeasurementById(id: Long): MeasurementEntity? {
        return measurementDao.getById(id)
    }

    override suspend fun addMeasurement(entry: MeasurementEntity): Long {
        val insertedId = database.withTransaction {
            val entryToInsert = entry.copy(vehicleId = AppConstants.SINGLE_VEHICLE_ID)
            measurementDao.insert(entryToInsert)
        }
        runCatching {
            preferencesManager?.recordLocalBackupChange(
                source = BackupSourceCatalog.SOURCE_MEASUREMENT_ENTRIES,
                operation = BackupSourceCatalog.OP_CREATE
            )
        }
        return insertedId
    }

    override suspend fun updateMeasurement(entry: MeasurementEntity) {
        database.withTransaction {
            val entryToUpdate = entry.copy(vehicleId = AppConstants.SINGLE_VEHICLE_ID)
            measurementDao.update(entryToUpdate)
        }
        runCatching {
            preferencesManager?.recordLocalBackupChange(
                source = BackupSourceCatalog.SOURCE_MEASUREMENT_ENTRIES,
                operation = BackupSourceCatalog.OP_UPDATE
            )
        }
    }

    override suspend fun deleteMeasurement(id: Long) {
        val existed = database.withTransaction {
            val existing = measurementDao.getById(id)
            measurementDao.deleteById(id)
            existing != null
        }
        if (existed) {
            runCatching {
                preferencesManager?.recordLocalBackupChange(
                    source = BackupSourceCatalog.SOURCE_MEASUREMENT_ENTRIES,
                    operation = BackupSourceCatalog.OP_DELETE
                )
            }
        }
    }
}
