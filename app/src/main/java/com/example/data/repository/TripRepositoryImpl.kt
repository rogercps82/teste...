package com.example.data.repository

import androidx.room.withTransaction
import com.example.adx.AdxCanonicalJson
import com.example.adx.AdxMutationEvent
import com.example.adx.AdxOutboxRecorder
import com.example.adx.AdxProtocol
import com.example.core.datastore.PreferencesManager
import com.example.database.AutovexDatabase
import com.example.database.SyncUuidGenerator
import com.example.database.TollAssociationStatus
import com.example.database.entity.TripEntryEntity
import com.example.database.entity.TripHistoryTelemetry
import com.example.domain.repository.TripRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.Calendar
import java.util.Collections

class TripRepositoryImpl(
    private val database: AutovexDatabase,
    private val preferencesManager: PreferencesManager? = null
) : TripRepository {
    private val tripDao = database.tripDao()
    private val tollDao = database.tollDao()
    private val revenueRepository = RevenueRepositoryImpl(database)

    companion object {
        private val manuallyAssignedTollIds = Collections.synchronizedSet(mutableSetOf<Long>())
        private val associationMutex = Mutex()

        fun isManuallyAssigned(tollId: Long): Boolean = manuallyAssignedTollIds.contains(tollId)
        fun markManuallyAssigned(tollId: Long) { manuallyAssignedTollIds.add(tollId) }
        fun unmarkManuallyAssigned(tollId: Long) { manuallyAssignedTollIds.remove(tollId) }
        fun clearManualAssignments() { manuallyAssignedTollIds.clear() }
    }

    private suspend fun loadEffectiveManualTollIds(): Set<Long> {
        val persisted = preferencesManager?.getManuallyAssignedTollIdsSync() ?: emptySet()
        if (persisted.isNotEmpty()) {
            manuallyAssignedTollIds.addAll(persisted)
        }
        return HashSet(manuallyAssignedTollIds)
    }

    private suspend fun clearManualMarks(tollIds: Collection<Long>) {
        if (tollIds.isEmpty()) return
        manuallyAssignedTollIds.removeAll(tollIds.toSet())
        preferencesManager?.removeManuallyAssignedTolls(tollIds)
    }

    override fun getAllTrips(): Flow<List<TripEntryEntity>> = tripDao.getAll()

    override fun getActiveTrip(): Flow<TripEntryEntity?> = tripDao.getActiveTrip()

    override suspend fun getActiveTripSync(): TripEntryEntity? = tripDao.getActiveTripSync()

    override suspend fun getLastTrip(): TripEntryEntity? {
        val list = tripDao.getAllListSync()
        return list.maxByOrNull { it.startTimestamp }
    }

    override suspend fun getById(id: Long): TripEntryEntity? = tripDao.getByIdSync(id)

    override suspend fun startTrip(
        origin: String,
        destination: String,
        startOdometer: Double,
        purpose: String,
        ratePerKm: Double,
        notes: String,
        startTimestamp: Long
    ): Result<Long> {
        return try {
            if (destination.isBlank()) {
                return Result.failure(IllegalArgumentException("O destino da viagem é obrigatório."))
            }
            if (!startOdometer.isFinite() || startOdometer < 0.0) {
                return Result.failure(IllegalArgumentException("Odômetro inicial inválido."))
            }
            val active = tripDao.getActiveTripSync()
            if (active != null) {
                return Result.failure(IllegalStateException("Já existe um deslocamento ativo em andamento. Finalize-o antes de iniciar outro."))
            }

            val effectiveRate = if (ratePerKm > 0.0) ratePerKm else {
                database.kmRateConfigDao().getEffectiveRateForTimestamp(1L, startTimestamp)?.ratePerKm ?: 0.99
            }
            val now = System.currentTimeMillis()
            val entry = TripEntryEntity(
                vehicleId = 1L,
                startTimestamp = startTimestamp,
                endTimestamp = null,
                origin = origin.ifBlank { "Local Atual" },
                destination = destination.trim(),
                startOdometer = startOdometer,
                endOdometer = null,
                purpose = purpose,
                ratePerKm = effectiveRate,
                notes = notes.trim(),
                syncUuid = SyncUuidGenerator.newUuid(),
                createdAt = now,
                updatedAt = now
            )
            val id = database.withTransaction {
                val insertedId = tripDao.insert(entry)
                AdxOutboxRecorder.recordSingleMutationInCurrentTx(
                    database = database,
                    txOrigin = "REPOSITORY_TRIP_START",
                    entityType = AdxProtocol.ENTITY_TRIP_ENTRIES,
                    entitySyncUuid = entry.syncUuid,
                    operation = AdxProtocol.OP_CREATE,
                    payloadJson = tripPayload(entry),
                    timestampMillis = now
                )
                insertedId
            }
            Result.success(id)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun finishTrip(
        tripId: Long,
        endOdometer: Double,
        endTimestamp: Long
    ): Result<Unit> = finishTripWithTelemetry(tripId, endOdometer, endTimestamp, null)

    override suspend fun finishTripWithTelemetry(
        tripId: Long,
        endOdometer: Double,
        endTimestamp: Long,
        telemetry: TripHistoryTelemetry?
    ): Result<Unit> {
        return try {
            val trip = tripDao.getByIdSync(tripId)
                ?: return Result.failure(IllegalArgumentException("Deslocamento não encontrado."))
            if (trip.endTimestamp != null) {
                return Result.failure(IllegalStateException("Este deslocamento já foi finalizado."))
            }
            if (!endOdometer.isFinite() || endOdometer < trip.startOdometer) {
                return Result.failure(IllegalArgumentException("O odômetro final não pode ser menor que o odômetro inicial (${trip.startOdometer} km)."))
            }
            if (endTimestamp < trip.startTimestamp) {
                return Result.failure(IllegalArgumentException("O horário final deve ser posterior ao horário inicial."))
            }

            val now = System.currentTimeMillis()
            val updated = trip.copy(
                endOdometer = endOdometer,
                endTimestamp = endTimestamp,
                updatedAt = now,
                gpsDistanceKm = telemetry?.gpsDistanceKm,
                gpsMaxSpeedKmh = telemetry?.gpsMaxSpeedKmh,
                gpsMovingTimeMs = telemetry?.gpsMovingTimeMs,
                gpsStoppedTimeMs = telemetry?.gpsStoppedTimeMs,
                odometerRecoveredDistanceKm = telemetry?.odometerRecoveredDistanceKm,
                gpsLastFixTimestampMs = telemetry?.gpsLastFixTimestampMs,
                gpsLossDetectedAtMs = telemetry?.gpsLossDetectedAtMs,
                hasUnmeasuredGpsGap = telemetry?.hasUnmeasuredGpsGap,
                distanceSource = telemetry?.distanceSource ?: "ODOMETER_ONLY",
                fuelReferenceKmL = telemetry?.fuelReferenceKmL ?: trip.fuelReferenceKmL,
                autonomyStartKm = telemetry?.autonomyStartKm ?: trip.autonomyStartKm,
                autonomyEndKm = telemetry?.autonomyEndKm,
                estimatedDrivingFuelLiters = telemetry?.estimatedDrivingFuelLiters,
                idleTimeMs = telemetry?.idleTimeMs,
                estimatedIdleFuelLiters = telemetry?.estimatedIdleFuelLiters,
                estimatedTotalFuelLiters = telemetry?.estimatedTotalFuelLiters,
                fuelTypeAtStart = telemetry?.fuelTypeAtStart ?: trip.fuelTypeAtStart,
                fuelEstimateMethod = telemetry?.fuelEstimateMethod
            )
            database.withTransaction {
                val txEvents = mutableListOf<AdxMutationEvent>()
                tripDao.insert(updated)
                txEvents.add(
                    AdxMutationEvent(
                        entityType = AdxProtocol.ENTITY_TRIP_ENTRIES,
                        entitySyncUuid = updated.syncUuid,
                        operation = AdxProtocol.OP_UPDATE,
                        payloadJson = tripPayload(updated)
                    )
                )

                // Atualiza odômetro do veículo
                val vehicle = database.vehicleDao().getVehicle()
                if (vehicle != null && endOdometer > vehicle.currentOdometer) {
                    val updatedVehicle = vehicle.copy(currentOdometer = endOdometer, updatedAt = now)
                    database.vehicleDao().insertOrUpdate(updatedVehicle)
                    if (updatedVehicle.syncUuid.isNotBlank()) {
                        txEvents.add(
                            AdxMutationEvent(
                                entityType = AdxProtocol.ENTITY_VEHICLES,
                                entitySyncUuid = updatedVehicle.syncUuid,
                                operation = AdxProtocol.OP_UPDATE,
                                payloadJson = AdxCanonicalJson.obj {
                                    put("syncUuid", updatedVehicle.syncUuid)
                                    putDecimal("currentOdometer", endOdometer)
                                    put("updatedAt", now)
                                }
                            )
                        )
                    }
                }
                AdxOutboxRecorder.recordMutationsInCurrentTx(
                    database = database,
                    txOrigin = "REPOSITORY_TRIP_FINISH",
                    events = txEvents,
                    timestampMillis = now
                )
            }

            // Associa pedágios nesta janela de tempo e sincroniza receitas
            val otherAffectedTripIds = associateTollsForTrip(updated)
            revenueRepository.syncTripReimbursements(tripId)
            otherAffectedTripIds.filter { it != tripId }.forEach { otherId ->
                revenueRepository.syncTripReimbursements(otherId)
            }

            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun updateTrip(trip: TripEntryEntity): Result<Unit> {
        return try {
            if (trip.destination.isBlank()) {
                return Result.failure(IllegalArgumentException("O destino é obrigatório."))
            }
            if (!trip.startOdometer.isFinite() || trip.startOdometer < 0.0) {
                return Result.failure(IllegalArgumentException("Odômetro inicial inválido."))
            }
            if (trip.startTimestamp <= 0L) {
                return Result.failure(IllegalArgumentException("O horário inicial é inválido."))
            }
            if ((trip.endTimestamp == null) != (trip.endOdometer == null)) {
                return Result.failure(IllegalArgumentException("Informe data/hora e odômetro final juntos para concluir o deslocamento."))
            }
            val endOdo = trip.endOdometer
            val endTs = trip.endTimestamp
            if (endOdo != null && (!endOdo.isFinite() || endOdo < trip.startOdometer)) {
                return Result.failure(IllegalArgumentException("O odômetro final não pode ser menor que o inicial."))
            }
            if (endTs != null && endTs < trip.startTimestamp) {
                return Result.failure(IllegalArgumentException("O horário final deve ser posterior ao horário inicial."))
            }
            val now = System.currentTimeMillis()
            val sanitizedTrip = database.withTransaction {
                val existing = tripDao.getByIdSync(trip.id)
                val sanitized = trip.copy(
                    syncUuid = existing?.syncUuid?.takeIf { it.isNotBlank() }
                        ?: SyncUuidGenerator.ensureUuid(trip.syncUuid, "trip_entries", trip.id),
                    createdAt = existing?.createdAt?.takeIf { it > 0L } ?: trip.createdAt,
                    updatedAt = now,
                    deletedAt = existing?.deletedAt ?: trip.deletedAt
                )
                val txEvents = mutableListOf<AdxMutationEvent>()
                tripDao.update(sanitized)
                txEvents.add(
                    AdxMutationEvent(
                        entityType = AdxProtocol.ENTITY_TRIP_ENTRIES,
                        entitySyncUuid = sanitized.syncUuid,
                        operation = AdxProtocol.OP_UPDATE,
                        payloadJson = tripPayload(sanitized)
                    )
                )
                if (endOdo != null && endTs != null && sanitized.deletedAt == null) {
                    val vehicle = database.vehicleDao().getVehicle()
                    if (vehicle != null && endOdo > vehicle.currentOdometer) {
                        val updatedVehicle = vehicle.copy(currentOdometer = endOdo, updatedAt = now)
                        database.vehicleDao().insertOrUpdate(updatedVehicle)
                        if (updatedVehicle.syncUuid.isNotBlank()) {
                            txEvents.add(
                                AdxMutationEvent(
                                    entityType = AdxProtocol.ENTITY_VEHICLES,
                                    entitySyncUuid = updatedVehicle.syncUuid,
                                    operation = AdxProtocol.OP_UPDATE,
                                    payloadJson = AdxCanonicalJson.obj {
                                        put("syncUuid", updatedVehicle.syncUuid)
                                        putDecimal("currentOdometer", endOdo)
                                        put("updatedAt", now)
                                    }
                                )
                            )
                        }
                    }
                }
                AdxOutboxRecorder.recordMutationsInCurrentTx(
                    database = database,
                    txOrigin = "REPOSITORY_TRIP_UPDATE",
                    events = txEvents,
                    timestampMillis = now
                )
                sanitized
            }

            // Alterar a data/hora pode mover uma passagem Veloe para outra viagem.
            // Recalcula todas as associações, preservando vínculos manuais explícitos.
            val reassociation = reassociateTollsRetroactively()
            reassociation.getOrElse { error -> return Result.failure(error) }
            revenueRepository.syncTripReimbursements(sanitizedTrip.id)

            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun deleteTrip(id: Long): Result<Unit> {
        return try {
            val unlinkedTollIds = mutableListOf<Long>()
            // Desvincula pedágios e exclui todas as receitas + pagamentos associados à viagem
            associationMutex.withLock {
                val now = System.currentTimeMillis()
                database.withTransaction {
                    val allTolls = tollDao.getAllEntriesListSync()
                    val tollEvents = mutableListOf<AdxMutationEvent>()
                    allTolls.filter { it.tripId == id }.forEach { toll ->
                        val updatedToll = toll.copy(
                            tripId = null,
                            associationStatus = TollAssociationStatus.UNASSOCIATED,
                            updatedAt = now
                        )
                        tollDao.updateEntry(updatedToll)
                        unlinkedTollIds.add(toll.id)
                        if (updatedToll.syncUuid.isNotBlank()) {
                            tollEvents.add(
                                AdxMutationEvent(
                                    entityType = AdxProtocol.ENTITY_TOLL_ENTRIES,
                                    entitySyncUuid = updatedToll.syncUuid,
                                    operation = AdxProtocol.OP_UPDATE,
                                    payloadJson = tollLinkPayload(updatedToll)
                                )
                            )
                        }
                    }
                    if (tollEvents.isNotEmpty()) {
                        AdxOutboxRecorder.recordMutationsInCurrentTx(
                            database = database,
                            txOrigin = "REPOSITORY_TRIP_DELETE_UNLINK_TOLLS",
                            events = tollEvents,
                            timestampMillis = now
                        )
                    }
                }
                clearManualMarks(unlinkedTollIds)
            }
            revenueRepository.deleteRevenuesForTrip(id)
            database.withTransaction {
                val existingTrip = tripDao.getByIdSync(id)
                tripDao.deleteById(id)
                if (existingTrip != null && existingTrip.syncUuid.isNotBlank()) {
                    AdxOutboxRecorder.recordSingleMutationInCurrentTx(
                        database = database,
                        txOrigin = "REPOSITORY_TRIP_DELETE",
                        entityType = AdxProtocol.ENTITY_TRIP_ENTRIES,
                        entitySyncUuid = existingTrip.syncUuid,
                        operation = AdxProtocol.OP_DELETE
                    )
                }
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun reassociateTollsRetroactively(): Result<Int> =
        associationMutex.withLock {
            try {
                val effectiveManualIds = loadEffectiveManualTollIds()
                val allTrips = tripDao.getAllListSync().filter { it.deletedAt == null }
                val allTripsById = allTrips.associateBy { it.id }
                val workTrips = allTrips.filter {
                    it.purpose == "TRABALHO" && it.endTimestamp != null && it.endOdometer != null
                }
                val workTripsById = workTrips.associateBy { it.id }
                val allTolls = tollDao.getAllEntriesListSync()

                val affectedTripIds = mutableSetOf<Long>()
                val staleManualTollIds = mutableListOf<Long>()
                var updatedCount = 0

                val now = System.currentTimeMillis()
                val tollEvents = mutableListOf<AdxMutationEvent>()
                database.withTransaction {
                    allTolls.forEach { toll ->
                        val currentLinkedTripId = toll.tripId
                        val isExplicitManual = toll.id in effectiveManualIds ||
                            (toll.entryOrigin == "MANUAL" && currentLinkedTripId != null)

                        // Preserva qualquer vínculo manual explícito enquanto a viagem associada existir,
                        // mesmo que o pedágio tenha ocorrido fora do intervalo [início, término] ou haja sobreposição.
                        if (isExplicitManual && currentLinkedTripId != null) {
                            val manualLinkedTrip = allTripsById[currentLinkedTripId]
                            if (manualLinkedTrip != null) {
                                if (toll.associationStatus != TollAssociationStatus.ASSOCIATED) {
                                    val repaired = toll.copy(
                                        associationStatus = TollAssociationStatus.ASSOCIATED,
                                        updatedAt = now
                                    )
                                    tollDao.updateEntry(repaired)
                                    tollEvents.add(tollUpdateEvent(repaired))
                                    updatedCount++
                                }
                                return@forEach
                            } else {
                                val unlinked = toll.copy(
                                    tripId = null,
                                    associationStatus = TollAssociationStatus.UNASSOCIATED,
                                    updatedAt = now
                                )
                                tollDao.updateEntry(unlinked)
                                tollEvents.add(tollUpdateEvent(unlinked))
                                if (toll.id in effectiveManualIds) staleManualTollIds.add(toll.id)
                                updatedCount++
                                return@forEach
                            }
                        }

                        val matchingTrips = workTrips.filter { trip ->
                            val endTs = trip.endTimestamp ?: return@filter false
                            toll.passageTimestamp in trip.startTimestamp..endTs
                        }

                        when {
                            matchingTrips.size == 1 -> {
                                if (toll.entryOrigin == "MANUAL" && currentLinkedTripId == null) {
                                    return@forEach
                                }
                                val targetTripId = matchingTrips.first().id
                                if (currentLinkedTripId != targetTripId || toll.associationStatus != TollAssociationStatus.ASSOCIATED) {
                                    val updatedToll = toll.copy(
                                        tripId = targetTripId,
                                        associationStatus = TollAssociationStatus.ASSOCIATED,
                                        updatedAt = now
                                    )
                                    tollDao.updateEntry(updatedToll)
                                    tollEvents.add(tollUpdateEvent(updatedToll))
                                    if (currentLinkedTripId != null) affectedTripIds.add(currentLinkedTripId)
                                    affectedTripIds.add(targetTripId)
                                    updatedCount++
                                }
                            }
                            matchingTrips.size > 1 -> {
                                if (currentLinkedTripId != null || toll.associationStatus != TollAssociationStatus.AMBIGUOUS) {
                                    val updatedToll = toll.copy(
                                        tripId = null,
                                        associationStatus = TollAssociationStatus.AMBIGUOUS,
                                        updatedAt = now
                                    )
                                    tollDao.updateEntry(updatedToll)
                                    tollEvents.add(tollUpdateEvent(updatedToll))
                                    if (currentLinkedTripId != null) affectedTripIds.add(currentLinkedTripId)
                                    updatedCount++
                                }
                            }
                            else -> {
                                if (currentLinkedTripId != null && currentLinkedTripId !in workTripsById) {
                                    val updatedToll = toll.copy(
                                        tripId = null,
                                        associationStatus = TollAssociationStatus.UNASSOCIATED,
                                        updatedAt = now
                                    )
                                    tollDao.updateEntry(updatedToll)
                                    tollEvents.add(tollUpdateEvent(updatedToll))
                                    affectedTripIds.add(currentLinkedTripId)
                                    updatedCount++
                                } else if (currentLinkedTripId != null) {
                                    val linkedTrip = workTripsById[currentLinkedTripId]
                                    val endTs = linkedTrip?.endTimestamp
                                    if (linkedTrip == null || endTs == null || toll.passageTimestamp !in linkedTrip.startTimestamp..endTs) {
                                        val updatedToll = toll.copy(
                                            tripId = null,
                                            associationStatus = TollAssociationStatus.UNASSOCIATED,
                                            updatedAt = now
                                        )
                                        tollDao.updateEntry(updatedToll)
                                        tollEvents.add(tollUpdateEvent(updatedToll))
                                        affectedTripIds.add(currentLinkedTripId)
                                        updatedCount++
                                    }
                                } else if (toll.associationStatus != TollAssociationStatus.UNASSOCIATED) {
                                    val updatedToll = toll.copy(
                                        associationStatus = TollAssociationStatus.UNASSOCIATED,
                                        updatedAt = now
                                    )
                                    tollDao.updateEntry(updatedToll)
                                    tollEvents.add(tollUpdateEvent(updatedToll))
                                }
                            }
                        }
                    }
                    if (tollEvents.isNotEmpty()) {
                        AdxOutboxRecorder.recordMutationsInCurrentTx(
                            database = database,
                            txOrigin = "REPOSITORY_TRIP_REASSOCIATE_TOLLS",
                            events = tollEvents,
                            timestampMillis = now
                        )
                    }
                }

                clearManualMarks(staleManualTollIds)

                affectedTripIds.forEach { tripId ->
                    revenueRepository.syncTripReimbursements(tripId)
                }
                Result.success(updatedCount)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    override suspend fun assignTollToTripManually(tollId: Long, tripId: Long?): Result<Unit> =
        associationMutex.withLock {
            try {
                var previousTripId: Long? = null
                val now = System.currentTimeMillis()
                database.withTransaction {
                    val toll = tollDao.getEntryById(tollId)
                        ?: throw IllegalArgumentException("Passagem de pedágio não encontrada.")
                    if (toll.deletedAt != null) {
                        throw IllegalArgumentException("Passagem de pedágio não encontrada.")
                    }
                    previousTripId = toll.tripId

                    if (tripId != null) {
                        if (toll.tripId != null || toll.associationStatus == TollAssociationStatus.ASSOCIATED) {
                            throw IllegalStateException("Este pedágio já está associado a uma viagem.")
                        }
                        val targetTrip = tripDao.getByIdSync(tripId)
                        if (targetTrip == null || targetTrip.deletedAt != null) {
                            throw IllegalArgumentException("Viagem selecionada não encontrada.")
                        }
                    }

                    val newStatus = if (tripId != null) {
                        TollAssociationStatus.ASSOCIATED
                    } else {
                        TollAssociationStatus.UNASSOCIATED
                    }
                    val updatedToll = toll.copy(
                        tripId = tripId,
                        associationStatus = newStatus,
                        updatedAt = now
                    )
                    tollDao.updateEntry(updatedToll)
                    if (updatedToll.syncUuid.isNotBlank()) {
                        AdxOutboxRecorder.recordSingleMutationInCurrentTx(
                            database = database,
                            txOrigin = "REPOSITORY_TRIP_ASSIGN_TOLL_MANUAL",
                            entityType = AdxProtocol.ENTITY_TOLL_ENTRIES,
                            entitySyncUuid = updatedToll.syncUuid,
                            operation = AdxProtocol.OP_UPDATE,
                            payloadJson = tollLinkPayload(updatedToll),
                            timestampMillis = now
                        )
                    }
                }

                if (tripId != null) {
                    markManuallyAssigned(tollId)
                    preferencesManager?.setTollManuallyAssigned(tollId, true)
                } else {
                    unmarkManuallyAssigned(tollId)
                    preferencesManager?.setTollManuallyAssigned(tollId, false)
                }
                if (previousTripId != null && previousTripId != tripId) {
                    revenueRepository.syncTripReimbursements(previousTripId!!)
                }
                if (tripId != null) {
                    revenueRepository.syncTripReimbursements(tripId)
                }
                Result.success(Unit)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    private suspend fun associateTollsForTrip(trip: TripEntryEntity): Set<Long> {
        return associationMutex.withLock {
            val effectiveManualIds = loadEffectiveManualTollIds()
            val now = System.currentTimeMillis()
            val allTolls = tollDao.getAllEntriesListSync()
            val workTrips = tripDao.getAllListSync().filter {
                it.deletedAt == null && it.purpose == "TRABALHO" && it.endTimestamp != null && it.endOdometer != null
            }

            if (trip.purpose != "TRABALHO" || trip.endTimestamp == null) {
                database.withTransaction {
                    val tollEvents = mutableListOf<AdxMutationEvent>()
                    allTolls.filter { it.tripId == trip.id }.forEach { toll ->
                        val isExplicitManual = toll.id in effectiveManualIds ||
                            (toll.entryOrigin == "MANUAL" && toll.tripId != null)
                        if (!isExplicitManual) {
                            val updatedToll = toll.copy(
                                tripId = null,
                                associationStatus = TollAssociationStatus.UNASSOCIATED,
                                updatedAt = now
                            )
                            tollDao.updateEntry(updatedToll)
                            tollEvents.add(tollUpdateEvent(updatedToll))
                        }
                    }
                    if (tollEvents.isNotEmpty()) {
                        AdxOutboxRecorder.recordMutationsInCurrentTx(
                            database = database,
                            txOrigin = "REPOSITORY_TRIP_UNLINK_TOLLS",
                            events = tollEvents,
                            timestampMillis = now
                        )
                    }
                }
                return@withLock emptySet()
            }

            val affectedOtherTripIds = mutableSetOf<Long>()
            database.withTransaction {
                val tollEvents = mutableListOf<AdxMutationEvent>()
                allTolls.forEach { toll ->
                    val inWindow = toll.passageTimestamp in trip.startTimestamp..trip.endTimestamp
                    val isExplicitManual = toll.id in effectiveManualIds ||
                        (toll.entryOrigin == "MANUAL" && toll.tripId != null)
                    if (isExplicitManual && toll.tripId != null) {
                        return@forEach
                    }
                    if (inWindow) {
                        val overlappingWorkTrips = workTrips.filter { wt ->
                            val endTs = wt.endTimestamp ?: return@filter false
                            toll.passageTimestamp in wt.startTimestamp..endTs
                        }
                        if (overlappingWorkTrips.size == 1 &&
                            ((toll.entryOrigin != "MANUAL" && toll.tripId == null) || toll.tripId == trip.id)
                        ) {
                            if (toll.tripId != trip.id || toll.associationStatus != TollAssociationStatus.ASSOCIATED) {
                                val updatedToll = toll.copy(
                                    tripId = trip.id,
                                    associationStatus = TollAssociationStatus.ASSOCIATED,
                                    updatedAt = now
                                )
                                tollDao.updateEntry(updatedToll)
                                tollEvents.add(tollUpdateEvent(updatedToll))
                            }
                        } else if (overlappingWorkTrips.size > 1) {
                            if (toll.tripId != null || toll.associationStatus != TollAssociationStatus.AMBIGUOUS) {
                                val previousTripId = toll.tripId
                                if (previousTripId != null && previousTripId != trip.id) {
                                    affectedOtherTripIds.add(previousTripId)
                                }
                                val updatedToll = toll.copy(
                                    tripId = null,
                                    associationStatus = TollAssociationStatus.AMBIGUOUS,
                                    updatedAt = now
                                )
                                tollDao.updateEntry(updatedToll)
                                tollEvents.add(tollUpdateEvent(updatedToll))
                            }
                        }
                    } else if (toll.tripId == trip.id) {
                        val updatedToll = toll.copy(
                            tripId = null,
                            associationStatus = TollAssociationStatus.UNASSOCIATED,
                            updatedAt = now
                        )
                        tollDao.updateEntry(updatedToll)
                        tollEvents.add(tollUpdateEvent(updatedToll))
                    }
                }
                if (tollEvents.isNotEmpty()) {
                    AdxOutboxRecorder.recordMutationsInCurrentTx(
                        database = database,
                        txOrigin = "REPOSITORY_TRIP_ASSOCIATE_TOLLS",
                        events = tollEvents,
                        timestampMillis = now
                    )
                }
            }
            affectedOtherTripIds
        }
    }

    override suspend fun getCurrentRatePerKm(vehicleId: Long, timestamp: Long): Double {
        return database.kmRateConfigDao().getEffectiveRateForTimestamp(vehicleId, timestamp)?.ratePerKm ?: 0.99
    }

    private fun tripPayload(trip: TripEntryEntity) = AdxCanonicalJson.obj {
        put("syncUuid", trip.syncUuid)
        put("startTimestamp", trip.startTimestamp)
        put("endTimestamp", trip.endTimestamp)
        put("origin", trip.origin)
        put("destination", trip.destination)
        putDecimal("startOdometer", trip.startOdometer)
        putDecimal("endOdometer", trip.endOdometer)
        putDecimal("fuelReferenceKmL", trip.fuelReferenceKmL)
        putDecimal("autonomyStartKm", trip.autonomyStartKm)
        putDecimal("autonomyEndKm", trip.autonomyEndKm)
        putDecimal("estimatedDrivingFuelLiters", trip.estimatedDrivingFuelLiters)
        put("idleTimeMs", trip.idleTimeMs)
        putDecimal("estimatedIdleFuelLiters", trip.estimatedIdleFuelLiters)
        putDecimal("estimatedTotalFuelLiters", trip.estimatedTotalFuelLiters)
        put("fuelTypeAtStart", trip.fuelTypeAtStart)
        put("fuelEstimateMethod", trip.fuelEstimateMethod)
        put("purpose", trip.purpose)
        putCents("ratePerKmCents", trip.ratePerKm)
        put("updatedAt", trip.updatedAt)
    }

    private fun tollLinkPayload(toll: com.example.database.entity.TollEntryEntity) = AdxCanonicalJson.obj {
        put("syncUuid", toll.syncUuid)
        put("associationStatus", toll.associationStatus)
        put("hasTripLink", toll.tripId != null)
        put("updatedAt", toll.updatedAt)
    }

    private fun tollUpdateEvent(toll: com.example.database.entity.TollEntryEntity) = AdxMutationEvent(
        entityType = AdxProtocol.ENTITY_TOLL_ENTRIES,
        entitySyncUuid = toll.syncUuid,
        operation = AdxProtocol.OP_UPDATE,
        payloadJson = tollLinkPayload(toll)
    )
}
