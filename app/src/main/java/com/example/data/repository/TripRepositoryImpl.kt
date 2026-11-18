package com.example.data.repository

import com.example.database.AutovexDatabase
import com.example.database.entity.TripEntryEntity
import com.example.domain.repository.TripRepository
import kotlinx.coroutines.flow.Flow
import java.util.Calendar

class TripRepositoryImpl(private val database: AutovexDatabase) : TripRepository {
    private val tripDao = database.tripDao()
    private val tollDao = database.tollDao()
    private val revenueRepository = RevenueRepositoryImpl(database)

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

            val entry = TripEntryEntity(
                vehicleId = 1L,
                startTimestamp = startTimestamp,
                endTimestamp = null,
                origin = origin.ifBlank { "Local Atual" },
                destination = destination.trim(),
                startOdometer = startOdometer,
                endOdometer = null,
                purpose = purpose,
                ratePerKm = if (ratePerKm > 0.0) ratePerKm else 0.99,
                notes = notes.trim()
            )
            val id = tripDao.insert(entry)
            Result.success(id)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun finishTrip(
        tripId: Long,
        endOdometer: Double,
        endTimestamp: Long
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

            val startCal = Calendar.getInstance().apply { timeInMillis = trip.startTimestamp }
            val endCal = Calendar.getInstance().apply { timeInMillis = endTimestamp }
            val sameDay = startCal.get(Calendar.YEAR) == endCal.get(Calendar.YEAR) &&
                    startCal.get(Calendar.DAY_OF_YEAR) == endCal.get(Calendar.DAY_OF_YEAR)
            if (!sameDay) {
                return Result.failure(IllegalArgumentException("Regra obrigatória: todo deslocamento deve começar e terminar no mesmo dia."))
            }

            val updated = trip.copy(
                endOdometer = endOdometer,
                endTimestamp = endTimestamp
            )
            tripDao.insert(updated)

            // Atualiza odômetro do veículo
            val vehicle = database.vehicleDao().getVehicle()
            if (vehicle != null && endOdometer > vehicle.currentOdometer) {
                database.vehicleDao().insertOrUpdate(vehicle.copy(currentOdometer = endOdometer, updatedAt = System.currentTimeMillis()))
            }

            // Associa pedágios nesta janela de tempo e sincroniza receitas
            associateTollsForTrip(updated)
            revenueRepository.syncTripReimbursements(tripId)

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
            if (trip.endOdometer != null && trip.endOdometer < trip.startOdometer) {
                return Result.failure(IllegalArgumentException("O odômetro final não pode ser menor que o inicial."))
            }
            tripDao.update(trip)

            if (trip.endTimestamp != null) {
                associateTollsForTrip(trip)
            }
            revenueRepository.syncTripReimbursements(trip.id)

            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun deleteTrip(id: Long): Result<Unit> {
        return try {
            // Desvincula pedágios e exclui todas as receitas + pagamentos associados à viagem
            val allTolls = tollDao.getAllEntriesListSync()
            allTolls.filter { it.tripId == id }.forEach { toll ->
                tollDao.updateEntry(toll.copy(tripId = null))
            }
            revenueRepository.deleteRevenuesForTrip(id)
            tripDao.deleteById(id)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun reassociateTollsRetroactively(): Result<Int> {
        return try {
            val allTrips = tripDao.getAllListSync()
            val workTrips = allTrips.filter {
                it.purpose == "TRABALHO" && it.endTimestamp != null && it.endOdometer != null
            }
            val workTripsById = workTrips.associateBy { it.id }
            val allTolls = tollDao.getAllEntriesListSync()

            val affectedTripIds = mutableSetOf<Long>()
            var updatedCount = 0

            allTolls.forEach { toll ->
                val matchingTrips = workTrips.filter { trip ->
                    val endTs = trip.endTimestamp ?: return@filter false
                    toll.passageTimestamp in trip.startTimestamp..endTs
                }

                val currentLinkedTripId = toll.tripId
                when {
                    matchingTrips.size == 1 -> {
                        // Respeita lançamentos manuais salvos intencionalmente sem vínculo
                        if (toll.entryOrigin == "MANUAL" && currentLinkedTripId == null) {
                            return@forEach
                        }
                        val targetTripId = matchingTrips.first().id
                        if (currentLinkedTripId != targetTripId) {
                            tollDao.updateEntry(toll.copy(tripId = targetTripId))
                            if (currentLinkedTripId != null) affectedTripIds.add(currentLinkedTripId)
                            affectedTripIds.add(targetTripId)
                            updatedCount++
                        }
                    }
                    matchingTrips.size > 1 -> {
                        // Ambíguo: mais de um deslocamento profissional cobre o mesmo horário.
                        // Se já apontava para um deles por escolha manual prévia, mantém; caso contrário, não chuta.
                        if (currentLinkedTripId != null && currentLinkedTripId !in matchingTrips.map { it.id }) {
                            tollDao.updateEntry(toll.copy(tripId = null))
                            affectedTripIds.add(currentLinkedTripId)
                            updatedCount++
                        }
                    }
                    else -> {
                        // Nenhum deslocamento profissional concluído cobre a passagem -> desvincula se estava ligado automaticamente a uma viagem inválida/pessoal
                        if (currentLinkedTripId != null && currentLinkedTripId !in workTripsById) {
                            tollDao.updateEntry(toll.copy(tripId = null))
                            affectedTripIds.add(currentLinkedTripId)
                            updatedCount++
                        } else if (currentLinkedTripId != null) {
                            val linkedTrip = workTripsById[currentLinkedTripId]
                            val endTs = linkedTrip?.endTimestamp
                            if (linkedTrip == null || endTs == null || toll.passageTimestamp !in linkedTrip.startTimestamp..endTs) {
                                tollDao.updateEntry(toll.copy(tripId = null))
                                affectedTripIds.add(currentLinkedTripId)
                                updatedCount++
                            }
                        }
                    }
                }
            }

            affectedTripIds.forEach { tripId ->
                revenueRepository.syncTripReimbursements(tripId)
            }
            Result.success(updatedCount)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun assignTollToTripManually(tollId: Long, tripId: Long?): Result<Unit> {
        return try {
            val toll = tollDao.getEntryById(tollId)
                ?: return Result.failure(IllegalArgumentException("Passagem de pedágio não encontrada."))
            val previousTripId = toll.tripId
            if (tripId != null) {
                val targetTrip = tripDao.getByIdSync(tripId)
                    ?: return Result.failure(IllegalArgumentException("Deslocamento selecionado não encontrado."))
                if (targetTrip.purpose != "TRABALHO" || targetTrip.endOdometer == null) {
                    return Result.failure(IllegalStateException("Somente deslocamentos profissionais concluídos aceitam vínculo de pedágio."))
                }
            }
            tollDao.updateEntry(toll.copy(tripId = tripId))
            if (previousTripId != null && previousTripId != tripId) {
                revenueRepository.syncTripReimbursements(previousTripId)
            }
            if (tripId != null) {
                revenueRepository.syncTripReimbursements(tripId)
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private suspend fun associateTollsForTrip(trip: TripEntryEntity) {
        // Sempre executa reavaliação completa para lidar com edição de finalidade (Trabalho -> Pessoal),
        // alteração de horários e proteção contra ambiguidade entre deslocamentos sobrepostos.
        val allTolls = tollDao.getAllEntriesListSync()
        val workTrips = tripDao.getAllListSync().filter {
            it.purpose == "TRABALHO" && it.endTimestamp != null && it.endOdometer != null
        }

        if (trip.purpose != "TRABALHO" || trip.endTimestamp == null) {
            allTolls.filter { it.tripId == trip.id }.forEach { toll ->
                tollDao.updateEntry(toll.copy(tripId = null))
            }
            return
        }

        allTolls.forEach { toll ->
            val inWindow = toll.passageTimestamp in trip.startTimestamp..trip.endTimestamp
            if (inWindow) {
                val overlappingWorkTrips = workTrips.filter { wt ->
                    val endTs = wt.endTimestamp ?: return@filter false
                    toll.passageTimestamp in wt.startTimestamp..endTs
                }
                if (overlappingWorkTrips.size == 1 &&
                    ((toll.entryOrigin != "MANUAL" && toll.tripId == null) || toll.tripId == trip.id)
                ) {
                    tollDao.updateEntry(toll.copy(tripId = trip.id))
                } else if (overlappingWorkTrips.size > 1 && toll.tripId == trip.id) {
                    // Se havia vínculo único mas agora há ambiguidade por edição, remove para revisão explícita
                    tollDao.updateEntry(toll.copy(tripId = null))
                }
            } else if (toll.tripId == trip.id) {
                tollDao.updateEntry(toll.copy(tripId = null))
            }
        }
    }
}
