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
import com.example.database.entity.FinancialEntryEntity
import com.example.database.entity.MaintenanceEntryEntity
import com.example.database.entity.MaintenancePlanEntity
import com.example.domain.model.BackupSourceCatalog
import com.example.domain.model.DefaultMaintenanceCatalog
import com.example.domain.model.MaintenanceCriterion
import com.example.domain.model.MaintenanceDomainUtils
import com.example.domain.repository.MaintenanceRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class MaintenanceRepositoryImpl(
    private val database: AutovexDatabase,
    private val preferencesManager: PreferencesManager? = null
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
            val existing = if (plan.id > 0L) planDao.getById(plan.id) else planDao.getByItemKey(plan.itemKey)
            val resolvedUuid = existing?.syncUuid?.takeIf { it.isNotBlank() }
                ?: plan.syncUuid.takeIf { it.isNotBlank() }
                ?: SyncUuidGenerator.newUuid()
            val sanitized = plan.copy(
                id = existing?.id ?: plan.id,
                vehicleId = AppConstants.SINGLE_VEHICLE_ID,
                name = plan.name.trim(),
                notes = plan.notes.trim(),
                syncUuid = resolvedUuid,
                syncUuidStrategy = existing?.syncUuidStrategy ?: plan.syncUuidStrategy,
                updatedAt = now,
                lastNotifiedAlertKey = null
            )
            val savedId = planDao.insert(sanitized)
            AdxOutboxRecorder.recordSingleMutationInCurrentTx(
                database = database,
                txOrigin = "REPOSITORY_MAINTENANCE_PLAN_SAVE",
                entityType = AdxProtocol.ENTITY_MAINTENANCE_PLANS,
                entitySyncUuid = sanitized.syncUuid,
                operation = if (existing == null) AdxProtocol.OP_CREATE else AdxProtocol.OP_UPDATE,
                payloadJson = planPayload(sanitized),
                timestampMillis = now
            )
            savedId
        }
    }

    override suspend fun deleteCustomPlan(planId: Long) = writeMutex.withLock {
        database.withTransaction {
            val plan = planDao.getById(planId) ?: return@withTransaction
            if (plan.isCustom) {
                planDao.deleteById(planId)
                if (plan.syncUuid.isNotBlank()) {
                    AdxOutboxRecorder.recordSingleMutationInCurrentTx(
                        database = database,
                        txOrigin = "REPOSITORY_MAINTENANCE_PLAN_DELETE",
                        entityType = AdxProtocol.ENTITY_MAINTENANCE_PLANS,
                        entitySyncUuid = plan.syncUuid,
                        operation = AdxProtocol.OP_DELETE
                    )
                }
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
            val now = System.currentTimeMillis()
            val txEvents = mutableListOf<AdxMutationEvent>()
            val insertedMaintenanceId = maintenanceDao.insert(historyEntry)
            txEvents.add(
                AdxMutationEvent(
                    entityType = AdxProtocol.ENTITY_MAINTENANCE_ENTRIES,
                    entitySyncUuid = historyEntry.syncUuid,
                    operation = AdxProtocol.OP_CREATE,
                    payloadJson = maintenancePayload(historyEntry)
                )
            )

            val updatedPlan = plan.copy(
                lastMaintenanceDate = completedDate,
                lastMaintenanceKm = completedKm,
                nextDueKm = nextDueKm,
                nextDueDate = nextDueDate,
                lastPaidValue = paidValue,
                notes = if (notes.isNotBlank()) notes.trim() else plan.notes,
                lastNotifiedAlertKey = null,
                updatedAt = now
            )
            planDao.update(updatedPlan)
            txEvents.add(
                AdxMutationEvent(
                    entityType = AdxProtocol.ENTITY_MAINTENANCE_PLANS,
                    entitySyncUuid = updatedPlan.syncUuid,
                    operation = AdxProtocol.OP_UPDATE,
                    payloadJson = planPayload(updatedPlan)
                )
            )

            // Alimenta o módulo financeiro sem contabilizar em duplicidade (índice único em linkedMaintenanceId)
            syncFinancialForMaintenanceInternal(
                maintenanceId = insertedMaintenanceId,
                title = plan.name,
                timestamp = completedDate,
                cost = sanitizedCost,
                notes = notes.trim()
            )?.let { txEvents.add(it) }

            // Atualiza odômetro do veículo apenas se a leitura informada for maior que a atual
            val vehicle = vehicleDao.getVehicle()
            if (vehicle != null && completedKm > vehicle.currentOdometer) {
                vehicleDao.updateOdometer(completedKm, now)
                if (vehicle.syncUuid.isNotBlank()) {
                    txEvents.add(
                        AdxMutationEvent(
                            entityType = AdxProtocol.ENTITY_VEHICLES,
                            entitySyncUuid = vehicle.syncUuid,
                            operation = AdxProtocol.OP_UPDATE,
                            payloadJson = AdxCanonicalJson.obj {
                                put("syncUuid", vehicle.syncUuid)
                                putDecimal("currentOdometer", completedKm)
                                put("updatedAt", now)
                            }
                        )
                    )
                }
            }

            AdxOutboxRecorder.recordMutationsInCurrentTx(
                database = database,
                txOrigin = "REPOSITORY_MAINTENANCE_COMPLETE",
                events = txEvents,
                timestampMillis = now
            )

            insertedMaintenanceId
        }
    }

    override suspend fun confirmBulkMaintenanceCompletion(
        planIds: List<Long>,
        completedDate: Long,
        completedKm: Double,
        totalPaidValue: Double?,
        workshop: String,
        notes: String,
        isCorrective: Boolean
    ): Int = writeMutex.withLock {
        val uniquePlanIds = planIds.distinct()
        require(uniquePlanIds.isNotEmpty()) { "Selecione ao menos um item de manutenção." }
        require(completedKm.isFinite() && completedKm >= 0.0) { "Quilometragem inválida." }
        if (totalPaidValue != null) {
            require(totalPaidValue.isFinite() && totalPaidValue >= 0.0) { "Valor pago inválido." }
        }

        database.withTransaction {
            val plans = uniquePlanIds.mapNotNull { planDao.getById(it) }
            if (plans.isEmpty()) {
                throw IllegalArgumentException("Nenhum plano de manutenção encontrado.")
            }

            val totalCents = if (totalPaidValue != null && totalPaidValue > 0.0) {
                kotlin.math.round(totalPaidValue * 100.0).toLong()
            } else {
                0L
            }
            val baseCents = if (totalCents > 0L) totalCents / plans.size else 0L
            val remainderCents = if (totalCents > 0L) (totalCents % plans.size).toInt() else 0

            val now = System.currentTimeMillis()
            val trimmedWorkshop = workshop.trim()
            val trimmedNotes = notes.trim()
            var completedCount = 0
            val txEvents = mutableListOf<AdxMutationEvent>()

            plans.forEachIndexed { index, plan ->
                val itemPaidValue: Double? = if (totalPaidValue == null) {
                    null
                } else if (totalCents == 0L) {
                    0.0
                } else {
                    val cents = baseCents + if (index < remainderCents) 1L else 0L
                    cents / 100.0
                }
                val sanitizedCost = itemPaidValue ?: 0.0

                val duplicate = maintenanceDao.findRecentDuplicate(
                    title = plan.name,
                    odometer = completedKm,
                    cost = sanitizedCost,
                    timestamp = completedDate
                )
                if (duplicate != null) {
                    completedCount++
                    return@forEachIndexed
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
                    workshop = trimmedWorkshop,
                    cost = sanitizedCost,
                    nextDueKm = nextDueKm,
                    nextDueDate = nextDueDate,
                    isCompleted = true,
                    notes = trimmedNotes,
                    planId = plan.id,
                    planItemKey = plan.itemKey,
                    isCorrective = isCorrective
                )
                val insertedMaintenanceId = maintenanceDao.insert(historyEntry)
                txEvents.add(
                    AdxMutationEvent(
                        entityType = AdxProtocol.ENTITY_MAINTENANCE_ENTRIES,
                        entitySyncUuid = historyEntry.syncUuid,
                        operation = AdxProtocol.OP_CREATE,
                        payloadJson = maintenancePayload(historyEntry)
                    )
                )

                val updatedPlan = plan.copy(
                    lastMaintenanceDate = completedDate,
                    lastMaintenanceKm = completedKm,
                    nextDueKm = nextDueKm,
                    nextDueDate = nextDueDate,
                    lastPaidValue = itemPaidValue,
                    notes = if (trimmedNotes.isNotBlank()) trimmedNotes else plan.notes,
                    lastNotifiedAlertKey = null,
                    updatedAt = now
                )
                planDao.update(updatedPlan)
                txEvents.add(
                    AdxMutationEvent(
                        entityType = AdxProtocol.ENTITY_MAINTENANCE_PLANS,
                        entitySyncUuid = updatedPlan.syncUuid,
                        operation = AdxProtocol.OP_UPDATE,
                        payloadJson = planPayload(updatedPlan)
                    )
                )

                syncFinancialForMaintenanceInternal(
                    maintenanceId = insertedMaintenanceId,
                    title = plan.name,
                    timestamp = completedDate,
                    cost = sanitizedCost,
                    notes = trimmedNotes
                )?.let { txEvents.add(it) }

                completedCount++
            }

            val vehicle = vehicleDao.getVehicle()
            if (vehicle != null && completedKm > vehicle.currentOdometer) {
                vehicleDao.updateOdometer(completedKm, now)
                if (vehicle.syncUuid.isNotBlank()) {
                    txEvents.add(
                        AdxMutationEvent(
                            entityType = AdxProtocol.ENTITY_VEHICLES,
                            entitySyncUuid = vehicle.syncUuid,
                            operation = AdxProtocol.OP_UPDATE,
                            payloadJson = AdxCanonicalJson.obj {
                                put("syncUuid", vehicle.syncUuid)
                                putDecimal("currentOdometer", completedKm)
                                put("updatedAt", now)
                            }
                        )
                    )
                }
            }

            if (txEvents.isNotEmpty()) {
                AdxOutboxRecorder.recordMutationsInCurrentTx(
                    database = database,
                    txOrigin = "REPOSITORY_MAINTENANCE_BULK_COMPLETE",
                    events = txEvents,
                    timestampMillis = now
                )
            }

            completedCount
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
            val now = System.currentTimeMillis()
            val txEvents = mutableListOf<AdxMutationEvent>()
            val insertedMaintenanceId = maintenanceDao.insert(historyEntry)
            txEvents.add(
                AdxMutationEvent(
                    entityType = AdxProtocol.ENTITY_MAINTENANCE_ENTRIES,
                    entitySyncUuid = historyEntry.syncUuid,
                    operation = AdxProtocol.OP_CREATE,
                    payloadJson = maintenancePayload(historyEntry)
                )
            )

            syncFinancialForMaintenanceInternal(
                maintenanceId = insertedMaintenanceId,
                title = cleanTitle,
                timestamp = completedDate,
                cost = sanitizedCost,
                notes = notes.trim()
            )?.let { txEvents.add(it) }

            val vehicle = vehicleDao.getVehicle()
            if (vehicle != null && completedKm > vehicle.currentOdometer) {
                vehicleDao.updateOdometer(completedKm, now)
                if (vehicle.syncUuid.isNotBlank()) {
                    txEvents.add(
                        AdxMutationEvent(
                            entityType = AdxProtocol.ENTITY_VEHICLES,
                            entitySyncUuid = vehicle.syncUuid,
                            operation = AdxProtocol.OP_UPDATE,
                            payloadJson = AdxCanonicalJson.obj {
                                put("syncUuid", vehicle.syncUuid)
                                putDecimal("currentOdometer", completedKm)
                                put("updatedAt", now)
                            }
                        )
                    )
                }
            }

            AdxOutboxRecorder.recordMutationsInCurrentTx(
                database = database,
                txOrigin = "REPOSITORY_MAINTENANCE_ADDITIONAL",
                events = txEvents,
                timestampMillis = now
            )

            insertedMaintenanceId
        }
    }

    override suspend fun addTireInspectionEntries(
        entries: List<com.example.domain.model.TireInspectionInput>,
        completedDate: Long,
        completedKm: Double
    ): Int = writeMutex.withLock {
        require(entries.isNotEmpty()) { "Selecione ao menos um pneu." }
        require(completedKm.isFinite() && completedKm >= 0.0) { "Quilometragem inválida." }
        require(completedDate > 0L) { "Data da inspeção inválida." }
        val allowedPositions = setOf("FRONT_LEFT", "FRONT_RIGHT", "REAR_LEFT", "REAR_RIGHT")
        require(entries.all { it.positionId in allowedPositions }) { "Posição de pneu inválida." }
        require(entries.map { it.positionId }.distinct().size == entries.size) {
            "Há pneus repetidos na seleção."
        }
        require(entries.all { it.positionLabel.isNotBlank() && it.notesJson.length <= 4000 }) {
            "Dados da inspeção inválidos."
        }

        database.withTransaction {
            val now = System.currentTimeMillis()
            val events = mutableListOf<AdxMutationEvent>()
            entries.forEach { input ->
                val title = "Inspeção do pneu ${input.positionLabel.trim()}"
                val planKey = "AUTOVEX_TIRE_${input.positionId}"
                val duplicate = maintenanceDao.findRecentDuplicate(
                    title = title,
                    odometer = completedKm,
                    cost = 0.0,
                    timestamp = completedDate
                )
                if (duplicate == null) {
                    val entry = MaintenanceEntryEntity(
                        vehicleId = AppConstants.SINGLE_VEHICLE_ID,
                        timestamp = completedDate,
                        odometer = completedKm,
                        title = title,
                        serviceType = "INSPECTION",
                        workshop = "AUTOVEX",
                        cost = 0.0,
                        nextDueKm = null,
                        nextDueDate = null,
                        isCompleted = true,
                        notes = input.notesJson,
                        planId = null,
                        planItemKey = planKey,
                        isCorrective = false,
                        updatedAt = now
                    )
                    maintenanceDao.insert(entry)
                    events += AdxMutationEvent(
                        entityType = AdxProtocol.ENTITY_MAINTENANCE_ENTRIES,
                        entitySyncUuid = entry.syncUuid,
                        operation = AdxProtocol.OP_CREATE,
                        payloadJson = maintenancePayload(entry)
                    )
                }
            }
            if (events.isNotEmpty()) {
                AdxOutboxRecorder.recordMutationsInCurrentTx(
                    database = database,
                    txOrigin = "REPOSITORY_TIRE_INSPECTION",
                    events = events,
                    timestampMillis = now
                )
            }
            events.size
        }
    }

    override suspend fun addTireServiceEntry(
        input: com.example.domain.model.TireServiceInput,
        completedDate: Long,
        completedKm: Double
    ): Long = writeMutex.withLock {
        require(input.serviceTypeId in setOf("ROTATION", "ALIGNMENT", "BALANCING")) { "Tipo de serviço de pneus inválido." }
        require(completedDate > 0L && completedKm.isFinite() && completedKm >= 0.0) { "Data ou quilometragem inválida." }
        require(input.workshop.length <= 120 && input.notes.length <= 1200) { "Texto do serviço excede o limite." }
        val title = when (input.serviceTypeId) {
            "ROTATION" -> "Rodízio de pneus"
            "ALIGNMENT" -> "Alinhamento"
            else -> "Balanceamento"
        }
        database.withTransaction {
            val duplicate = maintenanceDao.findRecentDuplicate(title, completedKm, 0.0, completedDate)
            if (duplicate != null) return@withTransaction duplicate.id
            val now = System.currentTimeMillis()
            val notesJson = org.json.JSONObject()
                .put("schemaVersion", 1)
                .put("serviceType", input.serviceTypeId)
                .put("notes", input.notes.trim())
                .toString()
            val entry = MaintenanceEntryEntity(
                vehicleId = AppConstants.SINGLE_VEHICLE_ID,
                timestamp = completedDate,
                odometer = completedKm,
                title = title,
                serviceType = "INSPECTION",
                workshop = input.workshop.trim(),
                cost = 0.0,
                nextDueKm = null,
                nextDueDate = null,
                isCompleted = true,
                notes = notesJson,
                planId = null,
                planItemKey = "AUTOVEX_TIRE_SERVICE_" + input.serviceTypeId,
                isCorrective = false,
                updatedAt = now
            )
            val id = maintenanceDao.insert(entry)
            AdxOutboxRecorder.recordSingleMutationInCurrentTx(
                database = database,
                txOrigin = "REPOSITORY_TIRE_SERVICE",
                entityType = AdxProtocol.ENTITY_MAINTENANCE_ENTRIES,
                entitySyncUuid = entry.syncUuid,
                operation = AdxProtocol.OP_CREATE,
                payloadJson = maintenancePayload(entry),
                timestampMillis = now
            )
            id
        }
    }

    override suspend fun addBatteryInspection(
        input: com.example.domain.model.BatteryInspectionInput,
        completedDate: Long,
        completedKm: Double
    ): Long = writeMutex.withLock {
        require(input.voltage.isFinite() && input.voltage in 0.0..30.0) { "Tensão da bateria inválida." }
        require(input.conditionId in setOf("GOOD", "ATTENTION", "REPLACE")) { "Condição da bateria inválida." }
        require(completedDate > 0L && completedKm.isFinite() && completedKm >= 0.0) { "Data ou quilometragem inválida." }
        require(input.workshop.length <= 120 && input.notes.length <= 1200) { "Texto da inspeção excede o limite." }
        database.withTransaction {
            val title = "Inspeção da bateria"
            val duplicate = maintenanceDao.findRecentDuplicate(title, completedKm, 0.0, completedDate)
            if (duplicate != null && duplicate.planItemKey == "AUTOVEX_BATTERY_INSPECTION") return@withTransaction duplicate.id
            val now = System.currentTimeMillis()
            val notesJson = org.json.JSONObject()
                .put("schemaVersion", 1)
                .put("voltage", input.voltage)
                .put("condition", input.conditionId)
                .put("notes", input.notes.trim())
                .toString()
            val entry = MaintenanceEntryEntity(
                vehicleId = AppConstants.SINGLE_VEHICLE_ID,
                timestamp = completedDate,
                odometer = completedKm,
                title = title,
                serviceType = "INSPECTION",
                workshop = input.workshop.trim(),
                cost = 0.0,
                nextDueKm = null,
                nextDueDate = null,
                isCompleted = true,
                notes = notesJson,
                planId = null,
                planItemKey = "AUTOVEX_BATTERY_INSPECTION",
                isCorrective = false,
                updatedAt = now
            )
            val id = maintenanceDao.insert(entry)
            AdxOutboxRecorder.recordSingleMutationInCurrentTx(
                database = database,
                txOrigin = "REPOSITORY_BATTERY_INSPECTION",
                entityType = AdxProtocol.ENTITY_MAINTENANCE_ENTRIES,
                entitySyncUuid = entry.syncUuid,
                operation = AdxProtocol.OP_CREATE,
                payloadJson = maintenancePayload(entry),
                timestampMillis = now
            )
            id
        }
    }

    override suspend fun updateMaintenanceEntry(entry: MaintenanceEntryEntity) {
        writeMutex.withLock {
            require(entry.title.trim().isNotEmpty()) { "Informe o nome do serviço." }
            require(entry.odometer.isFinite() && entry.odometer >= 0.0) { "Quilometragem inválida." }
            require(entry.cost.isFinite() && entry.cost >= 0.0) { "Valor inválido." }

            database.withTransaction {
                val existing = maintenanceDao.getById(entry.id)
                val now = System.currentTimeMillis()
                val txEvents = mutableListOf<AdxMutationEvent>()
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
                    notes = entry.notes.trim(),
                    syncUuid = existing?.syncUuid?.takeIf { it.isNotBlank() }
                        ?: SyncUuidGenerator.ensureUuid(entry.syncUuid, "maintenance_entries", entry.id),
                    expenseScope = ExpenseScope.normalize(entry.expenseScope),
                    updatedAt = now,
                    deletedAt = existing?.deletedAt ?: entry.deletedAt
                )
                maintenanceDao.update(sanitized)
                txEvents.add(
                    AdxMutationEvent(
                        entityType = AdxProtocol.ENTITY_MAINTENANCE_ENTRIES,
                        entitySyncUuid = sanitized.syncUuid,
                        operation = AdxProtocol.OP_UPDATE,
                        payloadJson = maintenancePayload(sanitized)
                    )
                )
                syncFinancialForMaintenanceInternal(
                    maintenanceId = sanitized.id,
                    title = sanitized.title,
                    timestamp = sanitized.timestamp,
                    cost = sanitized.cost,
                    notes = sanitized.notes,
                    expenseScope = sanitized.expenseScope
                )?.let { txEvents.add(it) }
                val vehicle = vehicleDao.getVehicle()
                if (vehicle != null && sanitized.odometer > vehicle.currentOdometer) {
                    vehicleDao.updateOdometer(sanitized.odometer, now)
                    if (vehicle.syncUuid.isNotBlank()) {
                        txEvents.add(
                            AdxMutationEvent(
                                entityType = AdxProtocol.ENTITY_VEHICLES,
                                entitySyncUuid = vehicle.syncUuid,
                                operation = AdxProtocol.OP_UPDATE,
                                payloadJson = AdxCanonicalJson.obj {
                                    put("syncUuid", vehicle.syncUuid)
                                    putDecimal("currentOdometer", sanitized.odometer)
                                    put("updatedAt", now)
                                }
                            )
                        )
                    }
                }
                sanitized.planId?.let { planId ->
                    recalculatePlanFromLatestHistoryInternal(planId)?.let { txEvents.add(it) }
                }
                AdxOutboxRecorder.recordMutationsInCurrentTx(
                    database = database,
                    txOrigin = "REPOSITORY_MAINTENANCE_UPDATE",
                    events = txEvents,
                    timestampMillis = now
                )
            }
        }
    }

    override suspend fun deleteMaintenanceEntry(id: Long) {
        writeMutex.withLock {
            database.withTransaction {
                val existing = maintenanceDao.getById(id)
                val existingMirror = financialDao.getByLinkedMaintenanceId(id)
                val txEvents = mutableListOf<AdxMutationEvent>()
                financialDao.deleteByLinkedMaintenanceId(id)
                maintenanceDao.deleteById(id)
                if (existing != null && existing.syncUuid.isNotBlank()) {
                    txEvents.add(
                        AdxMutationEvent(
                            entityType = AdxProtocol.ENTITY_MAINTENANCE_ENTRIES,
                            entitySyncUuid = existing.syncUuid,
                            operation = AdxProtocol.OP_DELETE
                        )
                    )
                }
                if (existingMirror != null && existingMirror.syncUuid.isNotBlank()) {
                    txEvents.add(
                        AdxMutationEvent(
                            entityType = AdxProtocol.ENTITY_FINANCIAL_ENTRIES,
                            entitySyncUuid = existingMirror.syncUuid,
                            operation = AdxProtocol.OP_DELETE,
                            parentEntityType = AdxProtocol.ENTITY_MAINTENANCE_ENTRIES,
                            parentSyncUuid = existing?.syncUuid,
                            cascadeDepth = 1
                        )
                    )
                }
                existing?.planId?.let { planId ->
                    recalculatePlanFromLatestHistoryInternal(planId)?.let { txEvents.add(it) }
                }
                if (txEvents.isNotEmpty()) {
                    AdxOutboxRecorder.recordMutationsInCurrentTx(
                        database = database,
                        txOrigin = "REPOSITORY_MAINTENANCE_DELETE",
                        events = txEvents
                    )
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
            val txEvents = mutableListOf<AdxMutationEvent>()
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

                val updatedPlan = targetPlan.copy(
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
                planDao.update(updatedPlan)
                txEvents.add(
                    AdxMutationEvent(
                        entityType = AdxProtocol.ENTITY_MAINTENANCE_PLANS,
                        entitySyncUuid = updatedPlan.syncUuid,
                        operation = AdxProtocol.OP_UPDATE,
                        payloadJson = planPayload(updatedPlan)
                    )
                )
                updatedCount++
            }
            if (txEvents.isNotEmpty()) {
                AdxOutboxRecorder.recordMutationsInCurrentTx(
                    database = database,
                    txOrigin = "REPOSITORY_MAINTENANCE_PLAN_COPY",
                    events = txEvents,
                    timestampMillis = now
                )
            }
            updatedCount
        }
    }

    override suspend fun markPlanNotified(planId: Long, alertKey: String) {
        val existing = planDao.getById(planId)
        planDao.updateLastNotifiedAlertKey(planId, alertKey)
        if (existing != null && existing.lastNotifiedAlertKey != alertKey) {
            runCatching {
                preferencesManager?.recordLocalBackupChange(
                    source = BackupSourceCatalog.SOURCE_MAINTENANCE_PLAN_NOTIFICATIONS,
                    operation = BackupSourceCatalog.OP_UPDATE
                )
            }
        }
    }

    private suspend fun recalculatePlanFromLatestHistoryInternal(planId: Long): AdxMutationEvent? {
        val plan = planDao.getById(planId) ?: return null
        val criterion = MaintenanceCriterion.fromId(plan.criterion)
        val entries = maintenanceDao.getCompletedByPlanId(planId)
        val latest = entries.firstOrNull()
        val now = System.currentTimeMillis()

        val updatedPlan = if (latest != null) {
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
            plan.copy(
                lastMaintenanceDate = latest.timestamp,
                lastMaintenanceKm = latest.odometer,
                lastPaidValue = if (latest.cost > 0.0) latest.cost else null,
                nextDueKm = nextKm ?: plan.nextDueKm,
                nextDueDate = nextDate ?: plan.nextDueDate,
                lastNotifiedAlertKey = null,
                updatedAt = now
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
            plan.copy(
                lastMaintenanceDate = null,
                lastMaintenanceKm = null,
                lastPaidValue = null,
                nextDueKm = nextKm,
                nextDueDate = nextDate,
                lastNotifiedAlertKey = null,
                updatedAt = now
            )
        }
        planDao.update(updatedPlan)
        return AdxMutationEvent(
            entityType = AdxProtocol.ENTITY_MAINTENANCE_PLANS,
            entitySyncUuid = updatedPlan.syncUuid,
            operation = AdxProtocol.OP_UPDATE,
            payloadJson = planPayload(updatedPlan)
        )
    }

    private suspend fun syncFinancialForMaintenanceInternal(
        maintenanceId: Long,
        title: String,
        timestamp: Long,
        cost: Double,
        notes: String,
        expenseScope: String = ExpenseScope.PERSONAL
    ): AdxMutationEvent? {
        val existingFin = financialDao.getByLinkedMaintenanceId(maintenanceId)
        val now = System.currentTimeMillis()
        return if (cost > 0.0) {
            if (existingFin != null) {
                val updated = existingFin.copy(
                    timestamp = timestamp,
                    category = "MAINTENANCE",
                    description = "Manutenção: $title",
                    amount = cost,
                    isPaid = true,
                    notes = notes,
                    expenseScope = ExpenseScope.normalize(expenseScope),
                    updatedAt = now
                )
                financialDao.update(updated)
                AdxMutationEvent(
                    entityType = AdxProtocol.ENTITY_FINANCIAL_ENTRIES,
                    entitySyncUuid = updated.syncUuid,
                    operation = AdxProtocol.OP_UPDATE,
                    payloadJson = mirrorFinancialPayload(updated)
                )
            } else {
                val created = FinancialEntryEntity(
                    vehicleId = AppConstants.SINGLE_VEHICLE_ID,
                    timestamp = timestamp,
                    category = "MAINTENANCE",
                    description = "Manutenção: $title",
                    amount = cost,
                    isPaid = true,
                    notes = notes,
                    linkedMaintenanceId = maintenanceId,
                    syncUuid = SyncUuidGenerator.newUuid(),
                    expenseScope = ExpenseScope.normalize(expenseScope),
                    updatedAt = now,
                    deletedAt = null
                )
                financialDao.insert(created)
                AdxMutationEvent(
                    entityType = AdxProtocol.ENTITY_FINANCIAL_ENTRIES,
                    entitySyncUuid = created.syncUuid,
                    operation = AdxProtocol.OP_CREATE,
                    payloadJson = mirrorFinancialPayload(created)
                )
            }
        } else if (existingFin != null) {
            financialDao.deleteById(existingFin.id)
            AdxMutationEvent(
                entityType = AdxProtocol.ENTITY_FINANCIAL_ENTRIES,
                entitySyncUuid = existingFin.syncUuid,
                operation = AdxProtocol.OP_DELETE
            )
        } else {
            null
        }
    }

    private fun maintenancePayload(entry: MaintenanceEntryEntity) = AdxCanonicalJson.obj {
        put("syncUuid", entry.syncUuid)
        put("timestamp", entry.timestamp)
        putDecimal("odometer", entry.odometer)
        put("title", entry.title)
        put("serviceType", entry.serviceType)
        putCents("costCents", entry.cost)
        put("isCorrective", entry.isCorrective)
        put("expenseScope", entry.expenseScope)
        put("updatedAt", entry.updatedAt)
    }

    private fun planPayload(plan: MaintenancePlanEntity) = AdxCanonicalJson.obj {
        put("syncUuid", plan.syncUuid)
        put("itemKey", plan.itemKey)
        put("name", plan.name)
        put("criterion", plan.criterion)
        put("updatedAt", plan.updatedAt)
    }

    private fun mirrorFinancialPayload(entry: FinancialEntryEntity) = AdxCanonicalJson.obj {
        put("syncUuid", entry.syncUuid)
        put("category", entry.category)
        put("description", entry.description)
        putCents("amountCents", entry.amount)
        put("isMaintenanceMirror", true)
        put("updatedAt", entry.updatedAt)
    }
}
