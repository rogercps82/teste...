package com.example.data.repository

import androidx.room.withTransaction
import com.example.adx.AdxCanonicalJson
import com.example.adx.AdxMutationEvent
import com.example.adx.AdxOutboxRecorder
import com.example.adx.AdxProtocol
import com.example.core.constants.AppConstants
import com.example.core.datastore.PreferencesManager
import com.example.data.mapper.VehicleMapper
import com.example.database.AutovexDatabase
import com.example.database.ExpenseScope
import com.example.database.SyncUuidGenerator
import com.example.database.SyncUuidStrategy
import com.example.domain.model.FuelCalculationUtils
import com.example.domain.model.FuelPeriodFilter
import com.example.domain.model.Vehicle
import com.example.domain.model.VehicleTelemetry
import com.example.domain.repository.VehicleRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map

class VehicleRepositoryImpl(
    private val database: AutovexDatabase,
    private val preferencesManager: PreferencesManager
) : VehicleRepository {

    private val vehicleDao = database.vehicleDao()
    private val fuelDao = database.fuelDao()
    private val measurementDao = database.measurementDao()
    private val maintenanceDao = database.maintenanceDao()
    private val financialDao = database.financialDao()
    private val tripDao = database.tripDao()

    override fun getVehicleFlow(): Flow<Vehicle?> {
        return vehicleDao.getVehicleFlow().map { entity ->
            VehicleMapper.toDomain(entity)
        }
    }

    override suspend fun getVehicle(): Vehicle? {
        return VehicleMapper.toDomain(vehicleDao.getVehicle())
    }

    override suspend fun saveVehicle(vehicle: Vehicle) {
        database.withTransaction {
            val existing = vehicleDao.getVehicle()
            val preservedUuid = existing?.syncUuid?.takeIf { it.isNotBlank() }
                ?: vehicle.syncUuid.takeIf { it.isNotBlank() }
                ?: SyncUuidGenerator.newUuid()
            val preservedStrategy = existing?.syncUuidStrategy?.takeIf { SyncUuidStrategy.isValid(it) }
                ?: vehicle.syncUuidStrategy.takeIf { SyncUuidStrategy.isValid(it) }
                ?: SyncUuidStrategy.PERSISTED_UUID_V4
            val entity = VehicleMapper.toEntity(
                vehicle.copy(
                    id = AppConstants.SINGLE_VEHICLE_ID,
                    createdAt = existing?.createdAt ?: vehicle.createdAt,
                    syncUuid = preservedUuid,
                    syncUuidStrategy = preservedStrategy
                )
            ).copy(deletedAt = existing?.deletedAt)
            vehicleDao.insertOrUpdate(entity)
            AdxOutboxRecorder.recordSingleMutationInCurrentTx(
                database = database,
                txOrigin = "REPOSITORY_VEHICLE_SAVE",
                entityType = AdxProtocol.ENTITY_VEHICLES,
                entitySyncUuid = entity.syncUuid,
                operation = if (existing == null) AdxProtocol.OP_CREATE else AdxProtocol.OP_UPDATE,
                payloadJson = AdxCanonicalJson.obj {
                    put("syncUuid", entity.syncUuid)
                    put("brand", entity.brand)
                    put("model", entity.model)
                    put("year", entity.year)
                    put("plate", entity.plate)
                    putDecimal("currentOdometer", entity.currentOdometer)
                    put("updatedAt", entity.updatedAt)
                },
                timestampMillis = entity.updatedAt
            )
        }
    }

    override suspend fun updateOdometer(newKm: Double) {
        database.withTransaction {
            val now = System.currentTimeMillis()
            vehicleDao.updateOdometer(newKm, now)
            val updated = vehicleDao.getVehicle()
            if (updated != null && updated.syncUuid.isNotBlank()) {
                AdxOutboxRecorder.recordSingleMutationInCurrentTx(
                    database = database,
                    txOrigin = "REPOSITORY_VEHICLE_ODOMETER",
                    entityType = AdxProtocol.ENTITY_VEHICLES,
                    entitySyncUuid = updated.syncUuid,
                    operation = AdxProtocol.OP_UPDATE,
                    payloadJson = AdxCanonicalJson.obj {
                        put("syncUuid", updated.syncUuid)
                        putDecimal("currentOdometer", updated.currentOdometer)
                        put("updatedAt", updated.updatedAt)
                    },
                    timestampMillis = now
                )
            }
        }
    }

    override fun getTelemetryFlow(): Flow<VehicleTelemetry> {
        val vehicleFlow = vehicleDao.getVehicleFlow()
        val fuelEntriesFlow = fuelDao.getAllEntries()
        val fuelCountFlow = fuelDao.getCount()
        val fuelLitersFlow = fuelDao.getTotalLiters()
        val fuelSpentFlow = fuelDao.getTotalSpent()
        val measurementsCountFlow = measurementDao.getCount()
        val maintenanceCountFlow = maintenanceDao.getCount()
        val financialCountFlow = financialDao.getCount()
        val financialSpentFlow = financialDao.getTotalExpenses()
        val tripsCountFlow = tripDao.getCount()
        val lastBackupFlow = preferencesManager.lastBackupTimestamp

        // Combine into reactive VehicleTelemetry
        return combine(
            vehicleFlow,
            fuelEntriesFlow,
            fuelCountFlow,
            fuelLitersFlow,
            fuelSpentFlow
        ) { vehicle, fuelEntries, fCount, fLiters, fSpent ->
            val totalSpent = fSpent ?: 0.0
            val totalDriven = ((vehicle?.currentOdometer ?: 0.0) - (vehicle?.initialOdometer ?: 0.0)).coerceAtLeast(0.0)
            val realKmL = FuelCalculationUtils.calculateOverallRealKmL(fuelEntries)
            val costPerKm = FuelCalculationUtils.calculateCostPerKm(totalSpent, totalDriven)
            val avgPricePerLiter = FuelCalculationUtils.calculateAveragePricePerLiter(fuelEntries)
            val monthEntries = FuelCalculationUtils.filterByPeriod(fuelEntries, FuelPeriodFilter.THIS_MONTH)
            val monthFuelLiters = monthEntries.sumOf { it.liters }
            val monthFuelSpent = monthEntries.sumOf { it.totalPrice }

            VehicleTelemetry(
                currentOdometer = vehicle?.currentOdometer ?: 0.0,
                totalDrivenKm = totalDriven,
                fuelEntriesCount = fCount,
                totalLitersSupplied = fLiters ?: 0.0,
                totalFuelSpent = totalSpent,
                monthFuelLiters = monthFuelLiters,
                monthFuelSpent = monthFuelSpent,
                realKmL = realKmL,
                costPerKm = costPerKm,
                avgPricePerLiter = avgPricePerLiter,
                measurementsCount = 0,
                lastOdometerUpdateTimestamp = vehicle?.updatedAt ?: 0L
            )
        }.combine(
            combine(
                measurementsCountFlow,
                maintenanceCountFlow,
                financialCountFlow,
                financialSpentFlow,
                tripsCountFlow
            ) { mCount, maintCount, finCount, finSpent, tCount ->
                Tuple5(mCount, maintCount, finCount, finSpent ?: 0.0, tCount)
            }.combine(lastBackupFlow) { tuple5, backupTs ->
                Tuple6(tuple5.first, tuple5.second, tuple5.third, tuple5.fourth, tuple5.fifth, backupTs)
            }
        ) { partial, other ->
            partial.copy(
                measurementsCount = other.first,
                totalMaintenanceRecords = other.second,
                financialEntriesCount = other.third,
                totalExpensesSpent = other.fourth,
                tripsCount = other.fifth,
                lastBackupTimestamp = other.sixth
            )
        }
    }

    override fun getLastFuelEntryFlow(): Flow<com.example.database.entity.FuelEntryEntity?> {
        return fuelDao.getRecentEntries(1).map { it.firstOrNull() }
    }

    override suspend fun addFuelEntry(entry: com.example.database.entity.FuelEntryEntity) {
        require(entry.odometer.isFinite() && entry.odometer >= 0.0) { "Odômetro inválido." }
        require(entry.liters.isFinite() && entry.liters > 0.0) { "Litros inválidos." }
        require(entry.pricePerLiter.isFinite() && entry.pricePerLiter > 0.0) { "Preço por litro inválido." }
        require(entry.totalPrice.isFinite() && entry.totalPrice > 0.0) { "Valor total inválido." }

        database.withTransaction {
            val sanitizedEntry = entry.copy(
                vehicleId = AppConstants.SINGLE_VEHICLE_ID,
                syncUuid = entry.syncUuid.takeIf { it.isNotBlank() } ?: SyncUuidGenerator.newUuid(),
                expenseScope = ExpenseScope.normalize(entry.expenseScope),
                updatedAt = System.currentTimeMillis()
            )
            val vehicle = vehicleDao.getVehicle()
                ?: throw IllegalArgumentException(FuelCalculationUtils.TANK_CAPACITY_MISSING_ERROR)
            val capacityCheck = FuelCalculationUtils.validateTankCapacityForSingleFill(
                liters = sanitizedEntry.liters,
                tankCapacityLiters = vehicle.tankCapacityLiters
            )
            if (capacityCheck is FuelCalculationUtils.ValidationResult.Error) {
                throw IllegalArgumentException(capacityCheck.message)
            }
            if (vehicle.currentOdometer > 0.0 && sanitizedEntry.odometer < vehicle.currentOdometer) {
                throw IllegalArgumentException("Odômetro inferior ao atual.")
            }
            val duplicate = fuelDao.findRecentDuplicate(
                odometer = sanitizedEntry.odometer,
                liters = sanitizedEntry.liters,
                pricePerLiter = sanitizedEntry.pricePerLiter,
                totalPrice = sanitizedEntry.totalPrice,
                fuelType = sanitizedEntry.fuelType,
                isFullTank = sanitizedEntry.isFullTank,
                timestamp = sanitizedEntry.timestamp
            )
            if (duplicate != null) return@withTransaction

            fuelDao.insert(sanitizedEntry)
            val latestFuel = fuelDao.getLatestEntry()
            val targetOdometer = if (latestFuel != null) {
                maxOf(vehicle.initialOdometer, latestFuel.odometer)
            } else {
                vehicle.initialOdometer
            }
            val now = System.currentTimeMillis()
            vehicleDao.updateOdometer(targetOdometer, now)
            val txEvents = mutableListOf(
                AdxMutationEvent(
                    entityType = AdxProtocol.ENTITY_FUEL_ENTRIES,
                    entitySyncUuid = sanitizedEntry.syncUuid,
                    operation = AdxProtocol.OP_CREATE,
                    payloadJson = AdxCanonicalJson.obj {
                        put("syncUuid", sanitizedEntry.syncUuid)
                        put("timestamp", sanitizedEntry.timestamp)
                        putDecimal("odometer", sanitizedEntry.odometer)
                        putDecimal("liters", sanitizedEntry.liters)
                        putCents("totalAmountCents", sanitizedEntry.totalPrice)
                        put("updatedAt", sanitizedEntry.updatedAt)
                    }
                )
            )
            if (targetOdometer != vehicle.currentOdometer && vehicle.syncUuid.isNotBlank()) {
                txEvents.add(
                    AdxMutationEvent(
                        entityType = AdxProtocol.ENTITY_VEHICLES,
                        entitySyncUuid = vehicle.syncUuid,
                        operation = AdxProtocol.OP_UPDATE,
                        payloadJson = AdxCanonicalJson.obj {
                            put("syncUuid", vehicle.syncUuid)
                            putDecimal("currentOdometer", targetOdometer)
                            put("updatedAt", now)
                        }
                    )
                )
            }
            AdxOutboxRecorder.recordMutationsInCurrentTx(
                database = database,
                txOrigin = "REPOSITORY_VEHICLE_ADD_FUEL",
                events = txEvents,
                timestampMillis = now
            )
        }
    }

    override suspend fun getMaxHistoricalOdometer(): Double {
        val maxFuel = fuelDao.getAllEntriesListSync().maxOfOrNull { it.odometer } ?: 0.0
        val maxMaint = maintenanceDao.getAllListSync().maxOfOrNull { it.odometer } ?: 0.0
        return maxOf(maxFuel, maxMaint)
    }

    override suspend fun ensureDefaultVehicleCreated() {
        database.seedInitialData()
        // Migração pontual e não destrutiva do Sandero: o cadastro antigo usava 45 L
        // como capacidade total. O modelo operacional confirmado é 45 L antes da
        // reserva + 5 L de reserva. Atualiza somente esse campo e preserva os históricos.
        database.withTransaction {
            val existing = vehicleDao.getVehicle() ?: return@withTransaction
            val isSandero = existing.brand.equals("Renault", ignoreCase = true) &&
                existing.model.contains("Sandero", ignoreCase = true)
            if (isSandero && existing.tankCapacityLiters == AppConstants.SANDERO_USABLE_CAPACITY_BEFORE_RESERVE_LITERS) {
                val now = System.currentTimeMillis()
                vehicleDao.updateTankCapacity(AppConstants.DEFAULT_VEHICLE_TANK_CAPACITY, now)
                val updated = vehicleDao.getVehicle() ?: return@withTransaction
                if (updated.syncUuid.isNotBlank()) {
                    AdxOutboxRecorder.recordSingleMutationInCurrentTx(
                        database = database,
                        txOrigin = "REPOSITORY_SANDERO_RESERVE_CAPACITY_CORRECTION",
                        entityType = AdxProtocol.ENTITY_VEHICLES,
                        entitySyncUuid = updated.syncUuid,
                        operation = AdxProtocol.OP_UPDATE,
                        payloadJson = AdxCanonicalJson.obj {
                            put("syncUuid", updated.syncUuid)
                            putDecimal("tankCapacityLiters", updated.tankCapacityLiters)
                            put("updatedAt", updated.updatedAt)
                        },
                        timestampMillis = now
                    )
                }
            }
        }
    }
}

private data class Tuple5<A, B, C, D, E>(
    val first: A,
    val second: B,
    val third: C,
    val fourth: D,
    val fifth: E
)

private data class Tuple6<A, B, C, D, E, F>(
    val first: A,
    val second: B,
    val third: C,
    val fourth: D,
    val fifth: E,
    val sixth: F
)
