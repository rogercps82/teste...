package com.example.data.repository

import androidx.room.withTransaction
import com.example.core.constants.AppConstants
import com.example.database.AutovexDatabase
import com.example.database.entity.FuelEntryEntity
import com.example.domain.model.FuelCalculationUtils
import com.example.domain.repository.FuelRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class DuplicateFuelEntryException(message: String = "Registro de abastecimento duplicado bloqueado.") : IllegalStateException(message)

class FuelRepositoryImpl(
    private val database: AutovexDatabase
) : FuelRepository {

    private val fuelDao = database.fuelDao()
    private val vehicleDao = database.vehicleDao()
    private val writeMutex = Mutex()

    override fun getAllEntries(): Flow<List<FuelEntryEntity>> {
        return fuelDao.getAllEntries()
    }

    override suspend fun getEntryById(id: Long): FuelEntryEntity? {
        return fuelDao.getById(id)
    }

    override suspend fun addFuelEntry(entry: FuelEntryEntity): Long = writeMutex.withLock {
        require(entry.odometer.isFinite() && entry.odometer >= 0.0) { "Odômetro inválido." }
        require(entry.liters.isFinite() && entry.liters > 0.0) { "Litros inválidos." }
        require(entry.pricePerLiter.isFinite() && entry.pricePerLiter > 0.0) { "Preço por litro inválido." }
        require(entry.totalPrice.isFinite() && entry.totalPrice > 0.0) { "Valor total inválido." }

        database.withTransaction {
            val vehicle = vehicleDao.getVehicle()
            val capacityCheck = FuelCalculationUtils.validateTankCapacityForSingleFill(
                liters = entry.liters,
                tankCapacityLiters = vehicle?.tankCapacityLiters
            )
            if (capacityCheck is FuelCalculationUtils.ValidationResult.Error) {
                throw IllegalArgumentException(capacityCheck.message)
            }

            val entryToInsert = entry.copy(vehicleId = AppConstants.SINGLE_VEHICLE_ID)

            // Proteção transacional contra regressão de odômetro na inserção direta
            if (vehicle != null && vehicle.currentOdometer > 0.0 && entryToInsert.odometer < vehicle.currentOdometer) {
                throw IllegalArgumentException(
                    "Quilometragem (${entryToInsert.odometer}) inferior ao odômetro atual (${vehicle.currentOdometer})."
                )
            }

            // Proteção contra duplicidade em janela curta (duplo envio / evento repetido)
            val duplicate = fuelDao.findRecentDuplicate(
                odometer = entryToInsert.odometer,
                liters = entryToInsert.liters,
                pricePerLiter = entryToInsert.pricePerLiter,
                totalPrice = entryToInsert.totalPrice,
                fuelType = entryToInsert.fuelType,
                isFullTank = entryToInsert.isFullTank,
                timestamp = entryToInsert.timestamp
            )
            if (duplicate != null) {
                return@withTransaction duplicate.id
            }

            val insertedId = fuelDao.insert(entryToInsert)
            recalculateVehicleOdometerInternal()
            return@withTransaction insertedId
        }
    }

    override suspend fun updateFuelEntry(entry: FuelEntryEntity) = writeMutex.withLock {
        require(entry.odometer.isFinite() && entry.odometer >= 0.0) { "Odômetro inválido." }
        require(entry.liters.isFinite() && entry.liters > 0.0) { "Litros inválidos." }
        require(entry.pricePerLiter.isFinite() && entry.pricePerLiter > 0.0) { "Preço por litro inválido." }
        require(entry.totalPrice.isFinite() && entry.totalPrice > 0.0) { "Valor total inválido." }

        database.withTransaction {
            val vehicle = vehicleDao.getVehicle()
            val capacityCheck = FuelCalculationUtils.validateTankCapacityForSingleFill(
                liters = entry.liters,
                tankCapacityLiters = vehicle?.tankCapacityLiters
            )
            if (capacityCheck is FuelCalculationUtils.ValidationResult.Error) {
                throw IllegalArgumentException(capacityCheck.message)
            }

            val entryToUpdate = entry.copy(vehicleId = AppConstants.SINGLE_VEHICLE_ID)
            fuelDao.update(entryToUpdate)
            recalculateVehicleOdometerInternal()
        }
    }

    override suspend fun deleteFuelEntry(id: Long) = writeMutex.withLock {
        database.withTransaction {
            fuelDao.deleteById(id)
            recalculateVehicleOdometerInternal()
        }
    }

    private suspend fun recalculateVehicleOdometerInternal() {
        val vehicle = vehicleDao.getVehicle() ?: return
        val latestFuel = fuelDao.getLatestEntry()
        val targetOdometer = if (latestFuel != null) {
            maxOf(vehicle.initialOdometer, latestFuel.odometer)
        } else {
            vehicle.initialOdometer
        }
        vehicleDao.updateOdometer(targetOdometer)
    }
}
