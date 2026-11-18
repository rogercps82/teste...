package com.example.data.repository

import androidx.room.withTransaction
import com.example.core.constants.AppConstants
import com.example.database.AutovexDatabase
import com.example.database.entity.FinancialEntryEntity
import com.example.database.entity.MaintenanceEntryEntity
import com.example.database.entity.MaintenancePlanEntity
import com.example.domain.model.DefaultMaintenanceCatalog
import com.example.domain.model.MaintenanceCriterion
import com.example.domain.model.MaintenanceDomainUtils
import com.example.domain.repository.MaintenanceRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class MaintenanceRepositoryImpl(
    private val database: AutovexDatabase
) : MaintenanceRepository {

    private val planDao = database.maintenancePlanDao()
    private val maintenanceDao = database.maintenanceDao()
    private val financialDao = database.financialDao()
    private val vehicleDao = database.vehicleDao()
    private val writeMutex = Mutex()

    override fun getAllPlans(): Flow<List<MaintenancePlanEntity>> = planDao.getAll()

    override fun getAllHistory(): Flow<List<MaintenanceEntryEntity>> = maintenanceDao.getAll()

    override suspend fun ensureDefaultPlansExist() {
        writeMutex.withLock {
            database.seedInitialData()
        }
    }

    override suspend fun getPlanById(id: Long): MaintenancePlanEntity? = planDao.getById(id)

    override suspend fun savePlan(plan: MaintenancePlanEntity): Long = writeMutex.withLock {
        val now = System.currentTimeMillis()
        database.withTransaction {
            val sanitized = plan.copy(
                vehicleId = AppConstants.SINGLE_VEHICLE_ID,
                name = plan.name.trim(),
                notes = plan.notes.trim(),
                updatedAt = now,
                lastNotifiedAlertKey = null
            )
            planDao.insert(sanitized)
        }
    }

    override suspend fun deleteCustomPlan(planId: Long) = writeMutex.withLock {
        database.withTransaction {
            val plan = planDao.getById(planId) ?: return@withTransaction
            if (plan.isCustom) {
                planDao.deleteById(planId)
            }
        }
    }

    override suspend fun confirmMaintenanceCompletion(
        planId: Long,
        completedDate: Long,
        completedKm: Double,
        paidValue: Double?,
        workshop: String,
        notes: String,
        isCorrective: Boolean
    ): Long = writeMutex.withLock {
        require(completedKm.isFinite() && completedKm >= 0.0) { "Quilometragem inválida." }
        if (paidValue != null) {
            require(paidValue.isFinite() && paidValue >= 0.0) { "Valor pago inválido." }
        }

        database.withTransaction {
            val plan = planDao.getById(planId)
                ?: throw IllegalArgumentException("Plano de manutenção não encontrado.")

            val sanitizedCost = paidValue ?: 0.0
            val duplicate = maintenanceDao.findRecentDuplicate(
                title = plan.name,
                odometer = completedKm,
                cost = sanitizedCost,
                timestamp = completedDate
            )
            if (duplicate != null) {
                return@withTransaction duplicate.id
            }

            val criterion = MaintenanceCriterion.fromId(plan.criterion)
            val nextDueKm = MaintenanceDomainUtils.calculateNextDueKm(
                baseKm = completedKm,
                criterion = criterion,
                intervalKm = plan.intervalKm
            )
            val nextDueDate = MaintenanceDomainUtils.calculateNextDueDate(
                baseDateMillis = completedDate,
                criterion = criterion,
                intervalDays = plan.intervalDays
            )

            val historyEntry = MaintenanceEntryEntity(
                vehicleId = AppConstants.SINGLE_VEHICLE_ID,
                timestamp = completedDate,
                odometer = completedKm,
                title = plan.name,
                serviceType = if (isCorrective) "CORRECTIVE" else "PREVENTIVE",
                workshop = workshop.trim(),
                cost = sanitizedCost,
                nextDueKm = nextDueKm,
                nextDueDate = nextDueDate,
                isCompleted = true,
                notes = notes.trim(),
                planId = plan.id,
                planItemKey = plan.itemKey,
                isCorrective = isCorrective
            )
            val insertedMaintenanceId = maintenanceDao.insert(historyEntry)

            val updatedPlan = plan.copy(
                lastMaintenanceDate = completedDate,
                lastMaintenanceKm = completedKm,
                nextDueKm = nextDueKm,
                nextDueDate = nextDueDate,
                lastPaidValue = paidValue,
                notes = if (notes.isNotBlank()) notes.trim() else plan.notes,
                lastNotifiedAlertKey = null,
                updatedAt = System.currentTimeMillis()
            )
            planDao.update(updatedPlan)

            // Alimenta o módulo financeiro sem contabilizar em duplicidade (índice único em linkedMaintenanceId)
            syncFinancialForMaintenanceInternal(
                maintenanceId = insertedMaintenanceId,
                title = plan.name,
                timestamp = completedDate,
                cost = sanitizedCost,
                notes = notes.trim()
            )

            // Atualiza odômetro do veículo apenas se a leitura informada for maior que a atual
            val vehicle = vehicleDao.getVehicle()
            if (vehicle != null && completedKm > vehicle.currentOdometer) {
                vehicleDao.updateOdometer(completedKm)
            }

            insertedMaintenanceId
        }
    }

    override suspend fun addAdditionalMaintenanceEntry(
        title: String,
        completedDate: Long,
        completedKm: Double,
        paidValue: Double?,
        workshop: String,
        notes: String,
        isCorrective: Boolean
    ): Long = writeMutex.withLock {
        val cleanTitle = title.trim()
        require(cleanTitle.isNotEmpty()) { "Informe o nome do serviço." }
        require(completedKm.isFinite() && completedKm >= 0.0) { "Quilometragem inválida." }
        if (paidValue != null) {
            require(paidValue.isFinite() && paidValue >= 0.0) { "Valor pago inválido." }
        }

        database.withTransaction {
            val sanitizedCost = paidValue ?: 0.0
            val duplicate = maintenanceDao.findRecentDuplicate(
                title = cleanTitle,
                odometer = completedKm,
                cost = sanitizedCost,
                timestamp = completedDate
            )
            if (duplicate != null) {
                return@withTransaction duplicate.id
            }

            val historyEntry = MaintenanceEntryEntity(
                vehicleId = AppConstants.SINGLE_VEHICLE_ID,
                timestamp = completedDate,
                odometer = completedKm,
                title = cleanTitle,
                serviceType = if (isCorrective) "CORRECTIVE" else "PREVENTIVE",
                workshop = workshop.trim(),
                cost = sanitizedCost,
                nextDueKm = null,
                nextDueDate = null,
                isCompleted = true,
                notes = notes.trim(),
                planId = null,
                planItemKey = null,
                isCorrective = isCorrective
            )
            val insertedMaintenanceId = maintenanceDao.insert(historyEntry)

            syncFinancialForMaintenanceInternal(
                maintenanceId = insertedMaintenanceId,
                title = cleanTitle,
                timestamp = completedDate,
                cost = sanitizedCost,
                notes = notes.trim()
            )

            val vehicle = vehicleDao.getVehicle()
            if (vehicle != null && completedKm > vehicle.currentOdometer) {
                vehicleDao.updateOdometer(completedKm)
            }

            insertedMaintenanceId
        }
    }

    override suspend fun updateMaintenanceEntry(entry: MaintenanceEntryEntity) {
        writeMutex.withLock {
            require(entry.title.trim().isNotEmpty()) { "Informe o nome do serviço." }
            require(entry.odometer.isFinite() && entry.odometer >= 0.0) { "Quilometragem inválida." }
            require(entry.cost.isFinite() && entry.cost >= 0.0) { "Valor inválido." }

            database.withTransaction {
                val resolvedServiceType = when {
                    entry.isCorrective -> "CORRECTIVE"
                    entry.serviceType.equals("CORRECTIVE", ignoreCase = true) -> "PREVENTIVE"
                    else -> entry.serviceType
                }
                val sanitized = entry.copy(
                    vehicleId = AppConstants.SINGLE_VEHICLE_ID,
                    title = entry.title.trim(),
                    serviceType = resolvedServiceType,
                    workshop = entry.workshop.trim(),
                    notes = entry.notes.trim()
                )
                maintenanceDao.update(sanitized)
                syncFinancialForMaintenanceInternal(
                    maintenanceId = sanitized.id,
                    title = sanitized.title,
                    timestamp = sanitized.timestamp,
                    cost = sanitized.cost,
                    notes = sanitized.notes
                )
                val vehicle = vehicleDao.getVehicle()
                if (vehicle != null && sanitized.odometer > vehicle.currentOdometer) {
                    vehicleDao.updateOdometer(sanitized.odometer)
                }
                sanitized.planId?.let { planId ->
                    recalculatePlanFromLatestHistoryInternal(planId)
                }
            }
        }
    }

    override suspend fun deleteMaintenanceEntry(id: Long) {
        writeMutex.withLock {
            database.withTransaction {
                val existing = maintenanceDao.getById(id)
                financialDao.deleteByLinkedMaintenanceId(id)
                maintenanceDao.deleteById(id)
                existing?.planId?.let { planId ->
                    recalculatePlanFromLatestHistoryInternal(planId)
                }
            }
        }
    }

    override suspend fun copyPlanConfiguration(
        sourcePlanId: Long,
        targetPlanIds: List<Long>,
        criterion: MaintenanceCriterion,
        intervalKm: Double?,
        intervalDays: Int?,
        warningKmBefore: Double?,
        warningDaysBefore: Int?
    ): Int = writeMutex.withLock {
        require(criterion != MaintenanceCriterion.NONE) { "Selecione um critério válido para copiar a configuração." }
        val tracksKm = criterion == MaintenanceCriterion.KM || criterion == MaintenanceCriterion.BOTH
        val tracksDate = criterion == MaintenanceCriterion.DATE || criterion == MaintenanceCriterion.BOTH

        if (tracksKm) {
            require(intervalKm != null && intervalKm.isFinite() && intervalKm > 0.0) {
                "O intervalo por quilometragem deve ser maior que zero."
            }
        }
        if (tracksDate) {
            require(intervalDays != null && intervalDays > 0) {
                "O intervalo em dias deve ser maior que zero."
            }
        }
        if (warningKmBefore != null) {
            require(warningKmBefore.isFinite() && warningKmBefore > 0.0) {
                "A antecedência de aviso por km deve ser maior que zero."
            }
        }
        if (warningDaysBefore != null) {
            require(warningDaysBefore > 0) {
                "A antecedência de aviso por dias deve ser maior que zero."
            }
        }

        val uniqueTargets = targetPlanIds.distinct().filter { it != sourcePlanId }
        require(uniqueTargets.isNotEmpty()) { "Selecione ao menos um item de destino." }

        val now = System.currentTimeMillis()
        database.withTransaction {
            val vehicleKm = vehicleDao.getVehicle()?.currentOdometer ?: 0.0
            var updatedCount = 0
            for (targetId in uniqueTargets) {
                val targetPlan = planDao.getById(targetId) ?: continue
                val baseKm = targetPlan.lastMaintenanceKm ?: vehicleKm
                val baseDate = targetPlan.lastMaintenanceDate ?: now

                val nextKm = MaintenanceDomainUtils.calculateNextDueKm(
                    baseKm = baseKm,
                    criterion = criterion,
                    intervalKm = if (tracksKm) intervalKm else null
                )
                val nextDate = MaintenanceDomainUtils.calculateNextDueDate(
                    baseDateMillis = baseDate,
                    criterion = criterion,
                    intervalDays = if (tracksDate) intervalDays else null
                )

                planDao.update(
                    targetPlan.copy(
                        criterion = criterion.id,
                        intervalKm = if (tracksKm) intervalKm else null,
                        intervalDays = if (tracksDate) intervalDays else null,
                        warningKmBefore = if (tracksKm) warningKmBefore else null,
                        warningDaysBefore = if (tracksDate) warningDaysBefore else null,
                        nextDueKm = nextKm,
                        nextDueDate = nextDate,
                        lastNotifiedAlertKey = null,
                        updatedAt = now
                    )
                )
                updatedCount++
            }
            updatedCount
        }
    }

    override suspend fun markPlanNotified(planId: Long, alertKey: String) {
        planDao.updateLastNotifiedAlertKey(planId, alertKey)
    }

    private suspend fun recalculatePlanFromLatestHistoryInternal(planId: Long) {
        val plan = planDao.getById(planId) ?: return
        val criterion = MaintenanceCriterion.fromId(plan.criterion)
        val entries = maintenanceDao.getCompletedByPlanId(planId)
        val latest = entries.firstOrNull()
        val now = System.currentTimeMillis()

        if (latest != null) {
            val nextKm = MaintenanceDomainUtils.calculateNextDueKm(
                baseKm = latest.odometer,
                criterion = criterion,
                intervalKm = plan.intervalKm
            )
            val nextDate = MaintenanceDomainUtils.calculateNextDueDate(
                baseDateMillis = latest.timestamp,
                criterion = criterion,
                intervalDays = plan.intervalDays
            )
            planDao.update(
                plan.copy(
                    lastMaintenanceDate = latest.timestamp,
                    lastMaintenanceKm = latest.odometer,
                    lastPaidValue = if (latest.cost > 0.0) latest.cost else null,
                    nextDueKm = nextKm ?: plan.nextDueKm,
                    nextDueDate = nextDate ?: plan.nextDueDate,
                    lastNotifiedAlertKey = null,
                    updatedAt = now
                )
            )
        } else {
            val vehicleKm = vehicleDao.getVehicle()?.currentOdometer ?: 0.0
            val nextKm = MaintenanceDomainUtils.calculateNextDueKm(
                baseKm = vehicleKm,
                criterion = criterion,
                intervalKm = plan.intervalKm
            )
            val nextDate = MaintenanceDomainUtils.calculateNextDueDate(
                baseDateMillis = now,
                criterion = criterion,
                intervalDays = plan.intervalDays
            )
            planDao.update(
                plan.copy(
                    lastMaintenanceDate = null,
                    lastMaintenanceKm = null,
                    lastPaidValue = null,
                    nextDueKm = nextKm,
                    nextDueDate = nextDate,
                    lastNotifiedAlertKey = null,
                    updatedAt = now
                )
            )
        }
    }

    private suspend fun syncFinancialForMaintenanceInternal(
        maintenanceId: Long,
        title: String,
        timestamp: Long,
        cost: Double,
        notes: String
    ) {
        val existingFin = financialDao.getByLinkedMaintenanceId(maintenanceId)
        if (cost > 0.0) {
            if (existingFin != null) {
                financialDao.update(
                    existingFin.copy(
                        timestamp = timestamp,
                        category = "MAINTENANCE",
                        description = "Manutenção: $title",
                        amount = cost,
                        isPaid = true,
                        notes = notes
                    )
                )
            } else {
                financialDao.insert(
                    FinancialEntryEntity(
                        vehicleId = AppConstants.SINGLE_VEHICLE_ID,
                        timestamp = timestamp,
                        category = "MAINTENANCE",
                        description = "Manutenção: $title",
                        amount = cost,
                        isPaid = true,
                        notes = notes,
                        linkedMaintenanceId = maintenanceId
                    )
                )
            }
        } else if (existingFin != null) {
            financialDao.deleteById(existingFin.id)
        }
    }
}
