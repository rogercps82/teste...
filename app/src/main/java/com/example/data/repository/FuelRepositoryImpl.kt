package com.example.data.repository

import androidx.room.withTransaction
import com.example.adx.AdxCanonicalJson
import com.example.adx.AdxMutationEvent
import com.example.adx.AdxOutboxRecorder
import com.example.adx.AdxProtocol
import com.example.core.constants.AppConstants
import com.example.core.datastore.PreferencesManager
import com.example.database.AutovexDatabase
import com.example.database.ExpenseScope
import com.example.database.SyncUuidGenerator
import com.example.database.entity.FuelEntryEntity
import com.example.domain.model.FuelCalculationUtils
import com.example.domain.repository.FuelRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class DuplicateFuelEntryException(message: String = "Registro de abastecimento duplicado bloqueado.") : IllegalStateException(message)

class FuelRepositoryImpl(
    private val database: AutovexDatabase,
    private val preferencesManager: PreferencesManager? = null
) : FuelRepository {

    private val fuelDao = database.fuelDao()
    private val tripDao = database.tripDao()
    private val maintenanceDao = database.maintenanceDao()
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

            val entryToInsert = entry.copy(
                vehicleId = AppConstants.SINGLE_VEHICLE_ID,
                syncUuid = entry.syncUuid.takeIf { it.isNotBlank() } ?: SyncUuidGenerator.newUuid(),
                expenseScope = ExpenseScope.normalize(entry.expenseScope),
                updatedAt = System.currentTimeMillis()
            )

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
            val vehicleUpdatedEvent = recalculateVehicleOdometerInternal()
            val events = mutableListOf(
                AdxMutationEvent(
                    entityType = AdxProtocol.ENTITY_FUEL_ENTRIES,
                    entitySyncUuid = entryToInsert.syncUuid,
                    operation = AdxProtocol.OP_CREATE,
                    payloadJson = fuelPayload(entryToInsert)
                )
            )
            vehicleUpdatedEvent?.let { events.add(it) }
            AdxOutboxRecorder.recordMutationsInCurrentTx(
                database = database,
                txOrigin = "REPOSITORY_FUEL_CREATE",
                events = events,
                timestampMillis = entryToInsert.updatedAt
            )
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

            val existing = fuelDao.getById(entry.id)
            val entryToUpdate = entry.copy(
                vehicleId = AppConstants.SINGLE_VEHICLE_ID,
                syncUuid = existing?.syncUuid?.takeIf { it.isNotBlank() }
                    ?: SyncUuidGenerator.ensureUuid(entry.syncUuid, "fuel_entries", entry.id),
                expenseScope = ExpenseScope.normalize(entry.expenseScope),
                updatedAt = System.currentTimeMillis(),
                deletedAt = existing?.deletedAt ?: entry.deletedAt
            )
            fuelDao.update(entryToUpdate)
            val vehicleUpdatedEvent = recalculateVehicleOdometerInternal()
            val events = mutableListOf(
                AdxMutationEvent(
                    entityType = AdxProtocol.ENTITY_FUEL_ENTRIES,
                    entitySyncUuid = entryToUpdate.syncUuid,
                    operation = AdxProtocol.OP_UPDATE,
                    payloadJson = fuelPayload(entryToUpdate)
                )
            )
            vehicleUpdatedEvent?.let { events.add(it) }
            AdxOutboxRecorder.recordMutationsInCurrentTx(
                database = database,
                txOrigin = "REPOSITORY_FUEL_UPDATE",
                events = events,
                timestampMillis = entryToUpdate.updatedAt
            )
            Unit
        }
    }

    override suspend fun deleteFuelEntry(id: Long) = writeMutex.withLock {
        database.withTransaction {
            val existing = fuelDao.getById(id)
            fuelDao.deleteById(id)
            val vehicleUpdatedEvent = recalculateVehicleOdometerInternal()
            val events = mutableListOf<AdxMutationEvent>()
            if (existing != null && existing.syncUuid.isNotBlank()) {
                events.add(
                    AdxMutationEvent(
                        entityType = AdxProtocol.ENTITY_FUEL_ENTRIES,
                        entitySyncUuid = existing.syncUuid,
                        operation = AdxProtocol.OP_DELETE
                    )
                )
            }
            vehicleUpdatedEvent?.let { events.add(it) }
            AdxOutboxRecorder.recordMutationsInCurrentTx(
                database = database,
                txOrigin = "REPOSITORY_FUEL_DELETE",
                events = events
            )
            Unit
        }
    }

    private suspend fun recalculateVehicleOdometerInternal(): AdxMutationEvent? {
        val vehicle = vehicleDao.getVehicle() ?: return null
        val initialOdo = vehicle.initialOdometer.takeIf { it.isFinite() && it >= 0.0 } ?: 0.0
        val maxActiveFuelOdo = fuelDao.getAllEntriesListSync()
            .filter { it.deletedAt == null && it.odometer.isFinite() && it.odometer >= 0.0 }
            .maxOfOrNull { it.odometer } ?: 0.0
        val maxFinalizedTripEndOdo = tripDao.getAllListSync()
            .filter {
                it.deletedAt == null &&
                    it.endTimestamp != null &&
                    it.endOdometer != null &&
                    it.endOdometer.isFinite() &&
                    it.endOdometer >= it.startOdometer
            }
            .maxOfOrNull { it.endOdometer!! } ?: 0.0
        val maxCompletedMaintOdo = maintenanceDao.getAllListSync()
            .filter { it.deletedAt == null && it.isCompleted && it.odometer.isFinite() && it.odometer >= 0.0 }
            .maxOfOrNull { it.odometer } ?: 0.0
        val latestManualOdo = runCatching { preferencesManager?.manualOdometerHistory?.firstOrNull() }
            .getOrNull()
            ?.lastOrNull { it.newKm.isFinite() && it.newKm >= 0.0 && it.timestamp > 0L }
            ?.newKm ?: 0.0

        val targetOdometer = maxOf(
            initialOdo,
            maxActiveFuelOdo,
            maxFinalizedTripEndOdo,
            maxCompletedMaintOdo,
            latestManualOdo
        )
        val now = System.currentTimeMillis()
        vehicleDao.updateOdometer(targetOdometer, now)
        if (targetOdometer == vehicle.currentOdometer || vehicle.syncUuid.isBlank()) return null
        return AdxMutationEvent(
            entityType = AdxProtocol.ENTITY_VEHICLES,
            entitySyncUuid = vehicle.syncUuid,
            operation = AdxProtocol.OP_UPDATE,
            payloadJson = AdxCanonicalJson.obj {
                put("syncUuid", vehicle.syncUuid)
                putDecimal("currentOdometer", targetOdometer)
                put("updatedAt", now)
            }
        )
    }

    private fun fuelPayload(entry: FuelEntryEntity) = AdxCanonicalJson.obj {
        put("syncUuid", entry.syncUuid)
        put("timestamp", entry.timestamp)
        putDecimal("odometer", entry.odometer)
        putDecimal("liters", entry.liters)
        putCents("pricePerLiterCents", entry.pricePerLiter)
        putCents("totalAmountCents", entry.totalPrice)
        put("fuelType", entry.fuelType)
        put("expenseScope", entry.expenseScope)
        put("updatedAt", entry.updatedAt)
    }
}
