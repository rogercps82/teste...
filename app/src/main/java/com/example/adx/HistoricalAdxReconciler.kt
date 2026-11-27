package com.example.adx

import com.example.core.constants.AppConstants
import com.example.database.ExpenseScope
import com.example.database.SyncUuidGenerator
import com.example.database.SyncUuidStrategy
import com.example.database.TollAssociationStatus
import com.example.database.TollDedupKeyGenerator
import com.example.database.entity.AlertRecordEntity
import com.example.database.entity.FinancialEntryEntity
import com.example.database.entity.FuelEntryEntity
import com.example.database.entity.KmRateConfigEntity
import com.example.database.entity.MaintenanceEntryEntity
import com.example.database.entity.MaintenancePlanEntity
import com.example.database.entity.MeasurementEntity
import com.example.database.entity.RevenueEntryEntity
import com.example.database.entity.RevenuePaymentEntity
import com.example.database.entity.TollEntryEntity
import com.example.database.entity.TollImportBatchEntity
import com.example.database.entity.TollReimbursementHistoryEntity
import com.example.database.entity.TripEntryEntity
import com.example.database.entity.VehicleEntity
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

enum class HistoricalImportPhase(val stepNumber: Int, val label: String) {
    AWAITING_FILE(1, "Aguardando arquivo"),
    VALIDATING(2, "Validando backup"),
    CONVERTING(3, "Convertendo estrutura"),
    PREPARING_IDENTITIES(4, "Preparando identidades"),
    VERIFYING_RELATIONSHIPS(5, "Verificando relacionamentos"),
    READY_FOR_CONFIRMATION(6, "Pronto para confirmação"),
    IMPORTING(7, "Importando"),
    COMPLETED(8, "Concluído"),
    FAILED(9, "Falha com diagnóstico")
}

data class HistoricalEntityBreakdown(
    val entityType: String,
    val totalInBackup: Int,
    val newCount: Int,
    val existingCount: Int,
    val updateSeedCount: Int,
    val conflictCount: Int,
    val preservedUuidCount: Int,
    val generatedUuidCount: Int,
    val includedInAdxFull: Boolean
)

data class HistoricalImportDryRunReport(
    val sourceLabel: String,
    val sourceSchemaVersion: Int,
    val sourceBackupType: String,
    val sourceTimestamp: Long,
    val sourceIntegrityVerified: Boolean,
    val sourceRawSha256: String,
    val vehicleSummary: String,
    val totalRecordsRead: Int,
    val eligibleAdxRecordsCount: Int,
    val excludedLocalRecordsCount: Int,
    val excludedMeasurementCount: Int,
    val excludedAlertCount: Int,
    val newRecordsCount: Int,
    val existingMatchedRecordsCount: Int,
    val associatedRelationshipsCount: Int,
    val syncUuidPreservedCount: Int,
    val syncUuidToGenerateCount: Int,
    val workTripsCount: Int,
    val personalTripsCount: Int,
    val pendingRevenuesCount: Int,
    val tollBatchesCount: Int,
    val tollEntriesCount: Int,
    val tollHistoryCount: Int,
    val maintenanceMirrorsCount: Int,
    val expectedFullPackageRecordsCount: Int,
    val entityBreakdowns: List<HistoricalEntityBreakdown>,
    val unknownFields: List<String>,
    val warnings: List<String>,
    val blockingReasons: List<String>
) {
    val canConfirm: Boolean get() = blockingReasons.isEmpty()
}

data class HistoricalImportCommitResult(
    val sourceLabel: String,
    val sourceSchemaVersion: Int,
    val insertedCount: Int,
    val reusedExistingCount: Int,
    val updatedSeedCount: Int,
    val preservedSyncUuidsCount: Int,
    val assignedNewSyncUuidsCount: Int,
    val associatedLinksCount: Int,
    val excludedLocalInsertedCount: Int,
    val totalActiveFinancialCoreInDb: Int,
    val safetyBackupPath: String?,
    val completedAtMillis: Long
)

internal data class ExistingDbSnapshot(
    val vehicle: VehicleEntity?,
    val kmRateConfigs: List<KmRateConfigEntity>,
    val maintenancePlans: List<MaintenancePlanEntity>,
    val tripEntries: List<TripEntryEntity>,
    val maintenanceEntries: List<MaintenanceEntryEntity>,
    val financialEntries: List<FinancialEntryEntity>,
    val fuelEntries: List<FuelEntryEntity>,
    val tollBatches: List<TollImportBatchEntity>,
    val tollEntries: List<TollEntryEntity>,
    val tollHistory: List<TollReimbursementHistoryEntity>,
    val revenueEntries: List<RevenueEntryEntity>,
    val revenuePayments: List<RevenuePaymentEntity>,
    val measurementEntries: List<MeasurementEntity>,
    val alertRecords: List<AlertRecordEntity>,
    val hasActiveAdxSyncHistory: Boolean
) {
    val hasTransactionalRecords: Boolean
        get() = fuelEntries.isNotEmpty() ||
            financialEntries.isNotEmpty() ||
            maintenanceEntries.isNotEmpty() ||
            tripEntries.isNotEmpty() ||
            tollBatches.isNotEmpty() ||
            tollEntries.isNotEmpty() ||
            tollHistory.isNotEmpty() ||
            revenueEntries.isNotEmpty() ||
            revenuePayments.isNotEmpty() ||
            measurementEntries.isNotEmpty() ||
            alertRecords.isNotEmpty()

    fun collectAllUsedFinancialCoreUuids(): MutableSet<String> {
        val set = mutableSetOf<String>()
        vehicle?.syncUuid?.takeIf { it.isNotBlank() }?.let { set.add(it.lowercase(Locale.US)) }
        kmRateConfigs.forEach { it.syncUuid.takeIf(String::isNotBlank)?.let { u -> set.add(u.lowercase(Locale.US)) } }
        maintenancePlans.forEach { it.syncUuid.takeIf(String::isNotBlank)?.let { u -> set.add(u.lowercase(Locale.US)) } }
        tripEntries.forEach { it.syncUuid.takeIf(String::isNotBlank)?.let { u -> set.add(u.lowercase(Locale.US)) } }
        maintenanceEntries.forEach { it.syncUuid.takeIf(String::isNotBlank)?.let { u -> set.add(u.lowercase(Locale.US)) } }
        financialEntries.forEach { it.syncUuid.takeIf(String::isNotBlank)?.let { u -> set.add(u.lowercase(Locale.US)) } }
        fuelEntries.forEach { it.syncUuid.takeIf(String::isNotBlank)?.let { u -> set.add(u.lowercase(Locale.US)) } }
        tollBatches.forEach { it.syncUuid.takeIf(String::isNotBlank)?.let { u -> set.add(u.lowercase(Locale.US)) } }
        tollEntries.forEach { it.syncUuid.takeIf(String::isNotBlank)?.let { u -> set.add(u.lowercase(Locale.US)) } }
        tollHistory.forEach { it.syncUuid.takeIf(String::isNotBlank)?.let { u -> set.add(u.lowercase(Locale.US)) } }
        revenueEntries.forEach { it.syncUuid.takeIf(String::isNotBlank)?.let { u -> set.add(u.lowercase(Locale.US)) } }
        revenuePayments.forEach { it.syncUuid.takeIf(String::isNotBlank)?.let { u -> set.add(u.lowercase(Locale.US)) } }
        return set
    }
}

/**
 * Reconciliador topológico e idempotente entre [ConvertedHistoricalBackupBundle] e o Room v12.
 *
 * Responsabilidades:
 * - Preservar `syncUuid` existentes (ou gerar UUID v4 RFC 4122 lowercase sem depender só de hash de conteúdo).
 * - Evitar colisão de chaves primárias locais e sobrescrita silenciosa usando matching 1-para-1.
 * - Detectar e bloquear conflitos financeiros, identidades divergentes ou referências quebradas antes de gravar.
 */
internal object HistoricalAdxReconciler {

    fun analyzeDryRun(
        sourceLabel: String,
        bundle: ConvertedHistoricalBackupBundle,
        db: ExistingDbSnapshot
    ): HistoricalImportDryRunReport {
        val usedUuids = db.collectAllUsedFinancialCoreUuids()
        val warnings = bundle.warnings.toMutableList()
        val blocking = bundle.validationErrors.toMutableList()
        val breakdowns = mutableListOf<HistoricalEntityBreakdown>()

        // 1. Veículo (singleton id=1)
        var vehicleNew = 0
        var vehicleExisting = 0
        var vehicleSeed = 0
        var vehicleConflict = 0
        var vehiclePreservedUuid = 0
        var vehicleGeneratedUuid = 0

        val vBackup = bundle.vehicle
        val vDb = db.vehicle
        if (vDb == null) {
            vehicleNew = 1
            if (vBackup.rawSyncUuid != null && vBackup.rawSyncUuid !in usedUuids) {
                usedUuids.add(vBackup.rawSyncUuid)
                vehiclePreservedUuid = 1
            } else {
                SyncUuidGenerator.generateUniqueUuidV4(usedUuids)
                vehicleGeneratedUuid = 1
            }
        } else {
            val samePlate = vDb.plate.isNotBlank() && vBackup.plate.isNotBlank() &&
                normalizePlate(vDb.plate) == normalizePlate(vBackup.plate)
            val sameVin = vDb.vin.isNotBlank() && vBackup.vin.isNotBlank() &&
                vDb.vin.equals(vBackup.vin, ignoreCase = true)
            val sameUuid = vBackup.rawSyncUuid != null &&
                vDb.syncUuid.equals(vBackup.rawSyncUuid, ignoreCase = true)
            val isUntouchedSeed = !db.hasTransactionalRecords &&
                !db.hasActiveAdxSyncHistory &&
                vDb.plate.equals(AppConstants.DEFAULT_VEHICLE_PLATE, ignoreCase = true)

            when {
                isExactSameVehicle(vDb, vBackup) -> {
                    vehicleExisting = 1
                    vehiclePreservedUuid = 1
                }
                isUntouchedSeed -> {
                    vehicleSeed = 1
                    vehiclePreservedUuid = 1
                }
                samePlate || sameVin || sameUuid -> {
                    if (!vDb.brand.equals(vBackup.brand, ignoreCase = true) ||
                        !vDb.model.equals(vBackup.model, ignoreCase = true)
                    ) {
                        vehicleConflict = 1
                        blocking.add(
                            "Conflito de dados no veículo (${vDb.brand} ${vDb.model} vs backup ${vBackup.brand} ${vBackup.model})."
                        )
                    } else {
                        vehicleExisting = 1
                        vehiclePreservedUuid = 1
                    }
                }
                else -> {
                    vehicleConflict = 1
                    blocking.add(
                        "Conflito de veículo: a base atual (${vDb.brand} ${vDb.model} • ${vDb.plate}) possui registros ativos e difere do backup (${vBackup.brand} ${vBackup.model} • ${vBackup.plate})."
                    )
                }
            }
        }
        breakdowns.add(
            HistoricalEntityBreakdown(
                entityType = AdxProtocol.ENTITY_VEHICLES,
                totalInBackup = 1,
                newCount = vehicleNew,
                existingCount = vehicleExisting,
                updateSeedCount = vehicleSeed,
                conflictCount = vehicleConflict,
                preservedUuidCount = vehiclePreservedUuid,
                generatedUuidCount = vehicleGeneratedUuid,
                includedInAdxFull = true
            )
        )

        // Mapas virtuais de IDs para resolução relacional em ordem topológica (sentinelas negativas para itens NEW)
        var virtualIdSeq = -1L
        fun nextVirtualId(): Long = virtualIdSeq--

        // 2. km_rate_configs
        val kmStats = MutableStats()
        if (bundle.kmRateConfigs.isEmpty()) {
            if (db.kmRateConfigs.isEmpty()) {
                SyncUuidGenerator.generateUniqueUuidV4(usedUuids)
                kmStats.newCount++
                kmStats.generatedUuid++
                warnings.add("Backup v9 sem 'km_rate_configs': tarifa histórica padrão R$ 0,99/km será provisionada sem alterar ratePerKm das viagens.")
            }
        } else {
            val consumed = mutableSetOf<Long>()
            val dbByUuid = db.kmRateConfigs.associateBy { it.syncUuid.lowercase(Locale.US) }
            for (item in bundle.kmRateConfigs) {
                val match = matchByUuidOrPool(
                    entityName = AdxProtocol.ENTITY_KM_RATE_CONFIGS,
                    rawUuid = item.rawSyncUuid,
                    dbByUuid = dbByUuid,
                    getUuid = { it.syncUuid },
                    getId = { it.id },
                    usedUuids = usedUuids,
                    blocking = blocking,
                    samePayload = { ex -> sameKmRate(ex, item.entity) },
                    findInPool = {
                        db.kmRateConfigs.firstOrNull { ex -> ex.id !in consumed && sameKmRate(ex, item.entity) }
                    }
                )
                applyMatchToStats(match, consumed, usedUuids, kmStats) { it.id }
            }
        }
        breakdowns.add(kmStats.toBreakdown(AdxProtocol.ENTITY_KM_RATE_CONFIGS, bundle.kmRateConfigs.size, true))

        // 3. maintenance_plans
        val planIdMap = mutableMapOf<Long, Long>()
        val planStats = MutableStats()
        val consumedPlans = mutableSetOf<Long>()
        val plansByUuid = db.maintenancePlans.associateBy { it.syncUuid.lowercase(Locale.US) }
        val plansByItemKey = db.maintenancePlans.associateBy { it.itemKey.trim() }
        val referencedExistingPlanIds = db.maintenanceEntries.mapNotNull { it.planId }.toSet()
        for (item in bundle.maintenancePlans) {
            val uuidMatch = item.rawSyncUuid?.let { plansByUuid[it] }
            val byKey = plansByItemKey[item.entity.itemKey.trim()]
            val candidate = uuidMatch ?: byKey
            if (candidate != null && candidate.id !in consumedPlans) {
                consumedPlans.add(candidate.id)
                planIdMap[item.sourceLocalId] = candidate.id
                if (samePlan(candidate, item.entity)) {
                    planStats.existingCount++
                    planStats.preservedUuid++
                } else if (isUntouchedSeedPlan(candidate, referencedExistingPlanIds)) {
                    planStats.updateSeedCount++
                    planStats.preservedUuid++
                } else {
                    planStats.conflictCount++
                    blocking.add("Conflito em maintenance_plans '${item.entity.itemKey}': plano já configurado no banco diverge do backup.")
                }
            } else {
                if (item.rawSyncUuid != null && item.rawSyncUuid in usedUuids) {
                    planStats.conflictCount++
                    blocking.add("Colisão global de syncUuid em maintenance_plans: '${item.rawSyncUuid}'.")
                } else {
                    if (item.rawSyncUuid != null) {
                        usedUuids.add(item.rawSyncUuid)
                        planStats.preservedUuid++
                    } else {
                        SyncUuidGenerator.generateUniqueUuidV4(usedUuids)
                        planStats.generatedUuid++
                    }
                    planStats.newCount++
                    planIdMap[item.sourceLocalId] = nextVirtualId()
                }
            }
        }
        breakdowns.add(planStats.toBreakdown(AdxProtocol.ENTITY_MAINTENANCE_PLANS, bundle.maintenancePlans.size, true))

        // 4. trip_entries
        val tripIdMap = mutableMapOf<Long, Long>()
        val tripStats = MutableStats()
        val consumedTrips = mutableSetOf<Long>()
        val tripsByUuid = db.tripEntries.associateBy { it.syncUuid.lowercase(Locale.US) }
        for (item in bundle.tripEntries) {
            val match = matchByUuidOrPool(
                entityName = AdxProtocol.ENTITY_TRIP_ENTRIES,
                rawUuid = item.rawSyncUuid,
                dbByUuid = tripsByUuid,
                getUuid = { it.syncUuid },
                getId = { it.id },
                usedUuids = usedUuids,
                blocking = blocking,
                samePayload = { ex -> sameTrip(ex, item.entity) },
                findInPool = {
                    db.tripEntries.firstOrNull { ex -> ex.id !in consumedTrips && sameTrip(ex, item.entity) }
                }
            )
            val resolvedId = applyMatchToStats(match, consumedTrips, usedUuids, tripStats) { it.id } ?: nextVirtualId()
            tripIdMap[item.sourceLocalId] = resolvedId
        }
        breakdowns.add(tripStats.toBreakdown(AdxProtocol.ENTITY_TRIP_ENTRIES, bundle.tripEntries.size, true))

        // 5. maintenance_entries
        val maintIdMap = mutableMapOf<Long, Long>()
        val maintStats = MutableStats()
        val consumedMaint = mutableSetOf<Long>()
        val maintByUuid = db.maintenanceEntries.associateBy { it.syncUuid.lowercase(Locale.US) }
        for (item in bundle.maintenanceEntries) {
            val expectedPlanId = item.refPlanId?.let { planIdMap[it] }
            val match = matchByUuidOrPool(
                entityName = AdxProtocol.ENTITY_MAINTENANCE_ENTRIES,
                rawUuid = item.rawSyncUuid,
                dbByUuid = maintByUuid,
                getUuid = { it.syncUuid },
                getId = { it.id },
                usedUuids = usedUuids,
                blocking = blocking,
                samePayload = { ex -> sameMaintenance(ex, item.entity, expectedPlanId) },
                findInPool = {
                    db.maintenanceEntries.firstOrNull { ex ->
                        ex.id !in consumedMaint && sameMaintenance(ex, item.entity, expectedPlanId)
                    }
                }
            )
            val resolvedId = applyMatchToStats(match, consumedMaint, usedUuids, maintStats) { it.id } ?: nextVirtualId()
            maintIdMap[item.sourceLocalId] = resolvedId
        }
        breakdowns.add(maintStats.toBreakdown(AdxProtocol.ENTITY_MAINTENANCE_ENTRIES, bundle.maintenanceEntries.size, true))

        // 6. financial_entries
        val finStats = MutableStats()
        val consumedFin = mutableSetOf<Long>()
        val finByUuid = db.financialEntries.associateBy { it.syncUuid.lowercase(Locale.US) }
        val finByLinkedMaint = db.financialEntries.filter { it.linkedMaintenanceId != null }.associateBy { it.linkedMaintenanceId!! }
        for (item in bundle.financialEntries) {
            val expectedLinkedMaintId = item.refLinkedMaintenanceId?.let { maintIdMap[it] }
            val mirrorConflict = if (expectedLinkedMaintId != null && expectedLinkedMaintId > 0L) {
                val existingMirror = finByLinkedMaint[expectedLinkedMaintId]
                existingMirror != null && !sameFinancial(existingMirror, item.entity, expectedLinkedMaintId)
            } else false
            if (mirrorConflict) {
                finStats.conflictCount++
                blocking.add("Conflito de espelho de manutenção em financial_entries (linkedMaintenanceId=$expectedLinkedMaintId).")
                continue
            }
            val match = matchByUuidOrPool(
                entityName = AdxProtocol.ENTITY_FINANCIAL_ENTRIES,
                rawUuid = item.rawSyncUuid,
                dbByUuid = finByUuid,
                getUuid = { it.syncUuid },
                getId = { it.id },
                usedUuids = usedUuids,
                blocking = blocking,
                samePayload = { ex -> sameFinancial(ex, item.entity, expectedLinkedMaintId) },
                findInPool = {
                    db.financialEntries.firstOrNull { ex ->
                        ex.id !in consumedFin && sameFinancial(ex, item.entity, expectedLinkedMaintId)
                    }
                }
            )
            applyMatchToStats(match, consumedFin, usedUuids, finStats) { it.id }
        }
        breakdowns.add(finStats.toBreakdown(AdxProtocol.ENTITY_FINANCIAL_ENTRIES, bundle.financialEntries.size, true))

        // 7. fuel_entries
        val fuelStats = MutableStats()
        val consumedFuel = mutableSetOf<Long>()
        val fuelByUuid = db.fuelEntries.associateBy { it.syncUuid.lowercase(Locale.US) }
        for (item in bundle.fuelEntries) {
            val match = matchByUuidOrPool(
                entityName = AdxProtocol.ENTITY_FUEL_ENTRIES,
                rawUuid = item.rawSyncUuid,
                dbByUuid = fuelByUuid,
                getUuid = { it.syncUuid },
                getId = { it.id },
                usedUuids = usedUuids,
                blocking = blocking,
                samePayload = { ex -> sameFuel(ex, item.entity) },
                findInPool = {
                    db.fuelEntries.firstOrNull { ex -> ex.id !in consumedFuel && sameFuel(ex, item.entity) }
                }
            )
            applyMatchToStats(match, consumedFuel, usedUuids, fuelStats) { it.id }
        }
        breakdowns.add(fuelStats.toBreakdown(AdxProtocol.ENTITY_FUEL_ENTRIES, bundle.fuelEntries.size, true))

        // 8. toll_import_batches
        val batchIdMap = mutableMapOf<Long, Long>()
        val batchStats = MutableStats()
        val consumedBatches = mutableSetOf<Long>()
        val batchesByUuid = db.tollBatches.associateBy { it.syncUuid.lowercase(Locale.US) }
        val batchesByCode = db.tollBatches.associateBy { it.batchCode.trim() }
        for (item in bundle.tollBatches) {
            val uuidMatch = item.rawSyncUuid?.let { batchesByUuid[it] }
            val codeMatch = batchesByCode[item.entity.batchCode.trim()]
            val candidate = uuidMatch ?: codeMatch
            if (candidate != null && candidate.id !in consumedBatches) {
                consumedBatches.add(candidate.id)
                batchIdMap[item.sourceLocalId] = candidate.id
                if (sameTollBatch(candidate, item.entity)) {
                    batchStats.existingCount++
                    batchStats.preservedUuid++
                } else {
                    batchStats.conflictCount++
                    blocking.add("Conflito em toll_import_batches '${item.entity.batchCode}': lote já existe com SHA/dados divergentes.")
                }
            } else {
                if (item.rawSyncUuid != null && item.rawSyncUuid in usedUuids) {
                    batchStats.conflictCount++
                    blocking.add("Colisão global de syncUuid em toll_import_batches: '${item.rawSyncUuid}'.")
                } else {
                    if (item.rawSyncUuid != null) {
                        usedUuids.add(item.rawSyncUuid)
                        batchStats.preservedUuid++
                    } else {
                        SyncUuidGenerator.generateUniqueUuidV4(usedUuids)
                        batchStats.generatedUuid++
                    }
                    batchStats.newCount++
                    batchIdMap[item.sourceLocalId] = nextVirtualId()
                }
            }
        }
        breakdowns.add(batchStats.toBreakdown(AdxProtocol.ENTITY_TOLL_IMPORT_BATCHES, bundle.tollBatches.size, true))

        // 9. toll_entries
        val tollIdMap = mutableMapOf<Long, Long>()
        val tollStats = MutableStats()
        val consumedTolls = mutableSetOf<Long>()
        val tollsByUuid = db.tollEntries.associateBy { it.syncUuid.lowercase(Locale.US) }
        for (item in bundle.tollEntries) {
            val expectedBatchId = item.refBatchId?.let { batchIdMap[it] }
            val expectedTripId = item.refTripId?.let { tripIdMap[it] }
            val match = matchByUuidOrPool(
                entityName = AdxProtocol.ENTITY_TOLL_ENTRIES,
                rawUuid = item.rawSyncUuid,
                dbByUuid = tollsByUuid,
                getUuid = { it.syncUuid },
                getId = { it.id },
                usedUuids = usedUuids,
                blocking = blocking,
                samePayload = { ex -> sameTollEntry(ex, item.entity, expectedBatchId, expectedTripId) },
                findInPool = {
                    db.tollEntries.firstOrNull { ex ->
                        ex.id !in consumedTolls && sameTollEntry(ex, item.entity, expectedBatchId, expectedTripId)
                    }
                }
            )
            val resolvedId = applyMatchToStats(match, consumedTolls, usedUuids, tollStats) { it.id } ?: nextVirtualId()
            tollIdMap[item.sourceLocalId] = resolvedId
        }
        breakdowns.add(tollStats.toBreakdown(AdxProtocol.ENTITY_TOLL_ENTRIES, bundle.tollEntries.size, true))

        // 10. toll_reimbursement_history
        val historyStats = MutableStats()
        val consumedHistory = mutableSetOf<Long>()
        val historyByUuid = db.tollHistory.associateBy { it.syncUuid.lowercase(Locale.US) }
        for (item in bundle.tollReimbursementHistory) {
            val expectedBatchId = item.refBatchId?.let { batchIdMap[it] }
            val expectedTollId = item.refTollEntryId?.let { tollIdMap[it] } ?: 0L
            val match = matchByUuidOrPool(
                entityName = AdxProtocol.ENTITY_TOLL_REIMBURSEMENT_HISTORY,
                rawUuid = item.rawSyncUuid,
                dbByUuid = historyByUuid,
                getUuid = { it.syncUuid },
                getId = { it.id },
                usedUuids = usedUuids,
                blocking = blocking,
                samePayload = { ex -> sameTollHistory(ex, item.entity, expectedBatchId, expectedTollId) },
                findInPool = {
                    db.tollHistory.firstOrNull { ex ->
                        ex.id !in consumedHistory && sameTollHistory(ex, item.entity, expectedBatchId, expectedTollId)
                    }
                }
            )
            applyMatchToStats(match, consumedHistory, usedUuids, historyStats) { it.id }
        }
        breakdowns.add(historyStats.toBreakdown(AdxProtocol.ENTITY_TOLL_REIMBURSEMENT_HISTORY, bundle.tollReimbursementHistory.size, true))

        // 11. revenue_entries
        val revIdMap = mutableMapOf<Long, Long>()
        val revStats = MutableStats()
        val consumedRevs = mutableSetOf<Long>()
        val revsByUuid = db.revenueEntries.associateBy { it.syncUuid.lowercase(Locale.US) }
        for (item in bundle.revenueEntries) {
            val expectedTripId = item.refTripId?.let { tripIdMap[it] }
            val match = matchByUuidOrPool(
                entityName = AdxProtocol.ENTITY_REVENUE_ENTRIES,
                rawUuid = item.rawSyncUuid,
                dbByUuid = revsByUuid,
                getUuid = { it.syncUuid },
                getId = { it.id },
                usedUuids = usedUuids,
                blocking = blocking,
                samePayload = { ex -> sameRevenue(ex, item.entity, expectedTripId) },
                findInPool = {
                    db.revenueEntries.firstOrNull { ex ->
                        ex.id !in consumedRevs && sameRevenue(ex, item.entity, expectedTripId)
                    }
                }
            )
            val resolvedId = applyMatchToStats(match, consumedRevs, usedUuids, revStats) { it.id } ?: nextVirtualId()
            revIdMap[item.sourceLocalId] = resolvedId
        }
        breakdowns.add(revStats.toBreakdown(AdxProtocol.ENTITY_REVENUE_ENTRIES, bundle.revenueEntries.size, true))

        // 12. revenue_payments
        val payStats = MutableStats()
        val consumedPays = mutableSetOf<Long>()
        val paysByUuid = db.revenuePayments.associateBy { it.syncUuid.lowercase(Locale.US) }
        for (item in bundle.revenuePayments) {
            val expectedRevId = item.refRevenueId?.let { revIdMap[it] } ?: 0L
            val match = matchByUuidOrPool(
                entityName = AdxProtocol.ENTITY_REVENUE_PAYMENTS,
                rawUuid = item.rawSyncUuid,
                dbByUuid = paysByUuid,
                getUuid = { it.syncUuid },
                getId = { it.id },
                usedUuids = usedUuids,
                blocking = blocking,
                samePayload = { ex -> sameRevenuePayment(ex, item.entity, expectedRevId) },
                findInPool = {
                    db.revenuePayments.firstOrNull { ex ->
                        ex.id !in consumedPays && sameRevenuePayment(ex, item.entity, expectedRevId)
                    }
                }
            )
            applyMatchToStats(match, consumedPays, usedUuids, payStats) { it.id }
        }
        breakdowns.add(payStats.toBreakdown(AdxProtocol.ENTITY_REVENUE_PAYMENTS, bundle.revenuePayments.size, true))

        val totalNewFinancialCore = breakdowns.sumOf { it.newCount }
        val totalExistingFinancialCore = breakdowns.sumOf { it.existingCount + it.updateSeedCount }
        val totalPreservedUuid = breakdowns.sumOf { it.preservedUuidCount }
        val totalGeneratedUuid = breakdowns.sumOf { it.generatedUuidCount }

        val existingActiveInDb = countActiveFinancialCore(db)
        val expectedFullAfterImport = existingActiveInDb +
            kmStats.newCount +
            planStats.newCount +
            tripStats.newCount +
            maintStats.newCount +
            finStats.newCount +
            fuelStats.newCount +
            batchStats.newCount +
            tollStats.newCount +
            historyStats.newCount +
            revStats.newCount +
            payStats.newCount +
            vehicleNew

        val associatedLinksCount = countResolvedBackupRelationships(bundle)
        val workTrips = bundle.tripEntries.count { it.entity.purpose.equals("TRABALHO", ignoreCase = true) }
        val personalTrips = bundle.tripEntries.size - workTrips
        val pendingRevenues = bundle.revenueEntries.count { it.entity.status.equals("PENDENTE", ignoreCase = true) }
        val mirrorsCount = bundle.financialEntries.count { it.refLinkedMaintenanceId != null }

        val label = listOfNotNull(
            "${vBackup.brand} ${vBackup.model}".trim().takeIf { it.isNotEmpty() },
            vBackup.plate.takeIf { it.isNotEmpty() }
        ).joinToString(" • ").ifEmpty { "Veículo Único" }

        return HistoricalImportDryRunReport(
            sourceLabel = sourceLabel,
            sourceSchemaVersion = bundle.sourceSchemaVersion,
            sourceBackupType = bundle.sourceBackupType,
            sourceTimestamp = bundle.sourceTimestamp,
            sourceIntegrityVerified = bundle.integrityVerified,
            sourceRawSha256 = bundle.rawSha256,
            vehicleSummary = label,
            totalRecordsRead = bundle.totalReadRecordCount,
            eligibleAdxRecordsCount = bundle.financialCoreRecordCount,
            excludedLocalRecordsCount = bundle.excludedLocalCount,
            excludedMeasurementCount = bundle.measurementEntries.size,
            excludedAlertCount = bundle.alertRecords.size,
            newRecordsCount = totalNewFinancialCore,
            existingMatchedRecordsCount = totalExistingFinancialCore,
            associatedRelationshipsCount = associatedLinksCount,
            syncUuidPreservedCount = totalPreservedUuid,
            syncUuidToGenerateCount = totalGeneratedUuid,
            workTripsCount = workTrips,
            personalTripsCount = personalTrips,
            pendingRevenuesCount = pendingRevenues,
            tollBatchesCount = bundle.tollBatches.size,
            tollEntriesCount = bundle.tollEntries.size,
            tollHistoryCount = bundle.tollReimbursementHistory.size,
            maintenanceMirrorsCount = mirrorsCount,
            expectedFullPackageRecordsCount = expectedFullAfterImport,
            entityBreakdowns = breakdowns,
            unknownFields = bundle.unknownFields,
            warnings = warnings.distinct(),
            blockingReasons = blocking.distinct()
        )
    }

    private fun countActiveFinancialCore(db: ExistingDbSnapshot): Int {
        return listOfNotNull(db.vehicle).count { it.deletedAt == null } +
            db.kmRateConfigs.count { it.deletedAt == null } +
            db.maintenancePlans.count { it.deletedAt == null } +
            db.tripEntries.count { it.deletedAt == null } +
            db.maintenanceEntries.count { it.deletedAt == null } +
            db.financialEntries.count { it.deletedAt == null } +
            db.fuelEntries.count { it.deletedAt == null } +
            db.tollBatches.count { it.deletedAt == null } +
            db.tollEntries.count { it.deletedAt == null } +
            db.tollHistory.count { it.deletedAt == null } +
            db.revenueEntries.count { it.deletedAt == null } +
            db.revenuePayments.count { it.deletedAt == null }
    }

    internal fun countResolvedBackupRelationships(bundle: ConvertedHistoricalBackupBundle): Int {
        var count = 0
        count += bundle.maintenanceEntries.count { it.refPlanId != null }
        count += bundle.financialEntries.count { it.refLinkedMaintenanceId != null }
        count += bundle.tollEntries.count { it.refBatchId != null }
        count += bundle.tollEntries.count { it.refTripId != null }
        count += bundle.tollReimbursementHistory.size // tollEntryId (+ optional batchId)
        count += bundle.tollReimbursementHistory.count { it.refBatchId != null }
        count += bundle.revenueEntries.count { it.refTripId != null }
        count += bundle.revenuePayments.size // revenueId
        return count
    }

    private sealed class MatchOutcome<out E> {
        data class Existing<E>(val row: E) : MatchOutcome<E>()
        data class NewRecord(val preservedUuid: String?) : MatchOutcome<Nothing>()
        data object Conflict : MatchOutcome<Nothing>()
    }

    private class MutableStats {
        var newCount = 0
        var existingCount = 0
        var updateSeedCount = 0
        var conflictCount = 0
        var preservedUuid = 0
        var generatedUuid = 0

        fun toBreakdown(entityType: String, totalInBackup: Int, includedInAdxFull: Boolean) =
            HistoricalEntityBreakdown(
                entityType = entityType,
                totalInBackup = totalInBackup,
                newCount = newCount,
                existingCount = existingCount,
                updateSeedCount = updateSeedCount,
                conflictCount = conflictCount,
                preservedUuidCount = preservedUuid,
                generatedUuidCount = generatedUuid,
                includedInAdxFull = includedInAdxFull
            )
    }

    private fun <E> matchByUuidOrPool(
        entityName: String,
        rawUuid: String?,
        dbByUuid: Map<String, E>,
        getUuid: (E) -> String,
        getId: (E) -> Long,
        usedUuids: MutableSet<String>,
        blocking: MutableList<String>,
        samePayload: (E) -> Boolean,
        findInPool: () -> E?
    ): MatchOutcome<E> {
        if (rawUuid != null) {
            val clean = rawUuid.lowercase(Locale.US)
            val byUuid = dbByUuid[clean]
            if (byUuid != null) {
                return if (samePayload(byUuid)) {
                    MatchOutcome.Existing(byUuid)
                } else {
                    blocking.add("Conflito em $entityName (syncUuid=$clean): registro já existe com conteúdo divergente.")
                    MatchOutcome.Conflict
                }
            }
            if (clean in usedUuids) {
                blocking.add("Colisão global de syncUuid '$clean' ao importar $entityName.")
                return MatchOutcome.Conflict
            }
            return MatchOutcome.NewRecord(clean)
        }
        val poolMatch = findInPool()
        return if (poolMatch != null) {
            MatchOutcome.Existing(poolMatch)
        } else {
            MatchOutcome.NewRecord(null)
        }
    }

    private inline fun <E> applyMatchToStats(
        outcome: MatchOutcome<E>,
        consumed: MutableSet<Long>,
        usedUuids: MutableSet<String>,
        stats: MutableStats,
        getId: (E) -> Long
    ): Long? {
        return when (outcome) {
            is MatchOutcome.Existing -> {
                val id = getId(outcome.row)
                consumed.add(id)
                stats.existingCount++
                stats.preservedUuid++
                id
            }
            is MatchOutcome.NewRecord -> {
                if (outcome.preservedUuid != null) {
                    usedUuids.add(outcome.preservedUuid)
                    stats.preservedUuid++
                } else {
                    SyncUuidGenerator.generateUniqueUuidV4(usedUuids)
                    stats.generatedUuid++
                }
                stats.newCount++
                null
            }
            MatchOutcome.Conflict -> {
                stats.conflictCount++
                null
            }
        }
    }

    internal fun normalizePlate(raw: String): String =
        raw.trim().uppercase(Locale.US).replace("-", "").replace(" ", "")

    private fun cents(v: Double): Long = (v * 100.0).roundToLong()
    private fun milli(v: Double): Long = (v * 1000.0).roundToLong()
    private fun sameDouble(a: Double?, b: Double?, scale: Double = 1000.0): Boolean {
        if (a == null && b == null) return true
        if (a == null || b == null) return false
        return abs(a - b) < (0.5 / scale)
    }

    internal fun isExactSameVehicle(db: VehicleEntity, b: HistoricalVehicleData): Boolean =
        db.brand.trim().equals(b.brand.trim(), ignoreCase = true) &&
            db.model.trim().equals(b.model.trim(), ignoreCase = true) &&
            db.year == b.year &&
            normalizePlate(db.plate) == normalizePlate(b.plate) &&
            db.vin.trim().equals(b.vin.trim(), ignoreCase = true) &&
            sameDouble(db.tankCapacityLiters, b.tankCapacityLiters, 100.0) &&
            sameDouble(db.initialOdometer, b.initialOdometer, 100.0)

    internal fun isUntouchedSeedPlan(
        plan: MaintenancePlanEntity,
        referencedPlanIds: Set<Long>
    ): Boolean {
        return plan.id !in referencedPlanIds &&
            plan.criterion == "NONE" &&
            plan.intervalKm == null &&
            plan.intervalDays == null &&
            plan.lastMaintenanceDate == null &&
            plan.lastMaintenanceKm == null &&
            plan.nextDueDate == null &&
            plan.nextDueKm == null &&
            plan.lastPaidValue == null &&
            plan.notes.isBlank()
    }

    internal fun sameKmRate(a: KmRateConfigEntity, b: HistoricalKmRateConfigData): Boolean =
        cents(a.ratePerKm) == cents(b.ratePerKm) &&
            a.effectiveFrom == b.effectiveFrom &&
            a.effectiveTo == b.effectiveTo &&
            a.notes.trim() == b.notes.trim()

    internal fun samePlan(a: MaintenancePlanEntity, b: HistoricalMaintenancePlanData): Boolean =
        a.itemKey.trim() == b.itemKey.trim() &&
            a.name.trim() == b.name.trim() &&
            a.isCustom == b.isCustom &&
            a.criterion == b.criterion &&
            sameDouble(a.intervalKm, b.intervalKm, 100.0) &&
            a.intervalDays == b.intervalDays &&
            sameDouble(a.lastMaintenanceKm, b.lastMaintenanceKm, 100.0) &&
            a.lastMaintenanceDate == b.lastMaintenanceDate &&
            sameDouble(a.lastPaidValue, b.lastPaidValue, 100.0) &&
            a.notes.trim() == b.notes.trim()

    internal fun sameTrip(a: TripEntryEntity, b: HistoricalTripData): Boolean =
        a.startTimestamp == b.startTimestamp &&
            a.endTimestamp == b.endTimestamp &&
            a.origin.trim() == b.origin.trim() &&
            a.destination.trim() == b.destination.trim() &&
            sameDouble(a.startOdometer, b.startOdometer, 100.0) &&
            sameDouble(a.endOdometer, b.endOdometer, 100.0) &&
            a.purpose.trim().equals(b.purpose.trim(), ignoreCase = true) &&
            cents(a.ratePerKm) == cents(b.ratePerKm) &&
            a.isResidence == b.isResidence &&
            a.notes.trim() == b.notes.trim()

    internal fun sameMaintenance(
        a: MaintenanceEntryEntity,
        b: HistoricalMaintenanceData,
        expectedPlanId: Long?
    ): Boolean =
        a.timestamp == b.timestamp &&
            sameDouble(a.odometer, b.odometer, 100.0) &&
            a.title.trim() == b.title.trim() &&
            a.serviceType.trim() == b.serviceType.trim() &&
            a.workshop.trim() == b.workshop.trim() &&
            cents(a.cost) == cents(b.cost) &&
            a.isCompleted == b.isCompleted &&
            a.planId == expectedPlanId &&
            (a.planItemKey?.trim() == b.planItemKey?.trim()) &&
            a.isCorrective == b.isCorrective &&
            a.notes.trim() == b.notes.trim()

    internal fun sameFinancial(
        a: FinancialEntryEntity,
        b: HistoricalFinancialData,
        expectedLinkedMaintId: Long?
    ): Boolean =
        a.timestamp == b.timestamp &&
            a.category.trim() == b.category.trim() &&
            a.description.trim() == b.description.trim() &&
            cents(a.amount) == cents(b.amount) &&
            a.isPaid == b.isPaid &&
            a.dueDate == b.dueDate &&
            a.linkedMaintenanceId == expectedLinkedMaintId &&
            a.notes.trim() == b.notes.trim()

    internal fun sameFuel(a: FuelEntryEntity, b: HistoricalFuelData): Boolean =
        a.timestamp == b.timestamp &&
            sameDouble(a.odometer, b.odometer, 100.0) &&
            milli(a.liters) == milli(b.liters) &&
            cents(a.pricePerLiter) == cents(b.pricePerLiter) &&
            cents(a.totalPrice) == cents(b.totalPrice) &&
            a.fuelType.trim() == b.fuelType.trim() &&
            a.gasStation.trim() == b.gasStation.trim() &&
            a.isFullTank == b.isFullTank &&
            a.notes.trim() == b.notes.trim()

    internal fun sameTollBatch(a: TollImportBatchEntity, b: HistoricalTollBatchData): Boolean {
        val shaMatch = a.sourceFileSha256.isBlank() ||
            b.sourceFileSha256.isBlank() ||
            a.sourceFileSha256.equals(b.sourceFileSha256, ignoreCase = true)
        return a.batchCode.trim() == b.batchCode.trim() &&
            shaMatch &&
            a.weekStartMs == b.weekStartMs &&
            a.weekEndMs == b.weekEndMs &&
            sameDouble(a.reportedTotalAmount, b.reportedTotalAmount, 100.0)
    }

    internal fun sameTollEntry(
        a: TollEntryEntity,
        b: HistoricalTollEntryData,
        expectedBatchId: Long?,
        expectedTripId: Long?
    ): Boolean =
        a.batchId == expectedBatchId &&
            a.tripId == expectedTripId &&
            a.passageTimestamp == b.passageTimestamp &&
            a.dateText.trim() == b.dateText.trim() &&
            a.timeText.trim() == b.timeText.trim() &&
            a.concessionaire.trim() == b.concessionaire.trim() &&
            a.highway.trim() == b.highway.trim() &&
            a.municipality.trim() == b.municipality.trim() &&
            cents(a.amount) == cents(b.amount) &&
            a.isPaid == b.isPaid &&
            a.isReimbursable == b.isReimbursable &&
            a.isReimbursed == b.isReimbursed &&
            a.reimbursedAt == b.reimbursedAt &&
            a.entryOrigin.trim() == b.entryOrigin.trim()

    internal fun sameTollHistory(
        a: TollReimbursementHistoryEntity,
        b: HistoricalTollHistoryData,
        expectedBatchId: Long?,
        expectedTollEntryId: Long
    ): Boolean =
        a.batchId == expectedBatchId &&
            a.tollEntryId == expectedTollEntryId &&
            a.batchCode.trim() == b.batchCode.trim() &&
            a.passageDateText.trim() == b.passageDateText.trim() &&
            a.passageTimeText.trim() == b.passageTimeText.trim() &&
            a.concessionaire.trim() == b.concessionaire.trim() &&
            cents(a.amount) == cents(b.amount) &&
            a.previousReimbursed == b.previousReimbursed &&
            a.newReimbursed == b.newReimbursed &&
            a.operationType.trim() == b.operationType.trim() &&
            a.changedAt == b.changedAt

    internal fun sameRevenue(
        a: RevenueEntryEntity,
        b: HistoricalRevenueData,
        expectedTripId: Long?
    ): Boolean =
        a.tripId == expectedTripId &&
            a.category.trim() == b.category.trim() &&
            a.description.trim() == b.description.trim() &&
            cents(a.totalAmount) == cents(b.totalAmount) &&
            cents(a.receivedAmount) == cents(b.receivedAmount) &&
            a.status.trim() == b.status.trim() &&
            a.referenceDate == b.referenceDate &&
            a.payer.trim() == b.payer.trim() &&
            a.notes.trim() == b.notes.trim()

    internal fun sameRevenuePayment(
        a: RevenuePaymentEntity,
        b: HistoricalRevenuePaymentData,
        expectedRevenueId: Long
    ): Boolean =
        a.revenueId == expectedRevenueId &&
            cents(a.amount) == cents(b.amount) &&
            a.paymentDate == b.paymentDate &&
            a.notes.trim() == b.notes.trim()

    internal fun sameMeasurement(a: MeasurementEntity, b: HistoricalMeasurementData): Boolean =
        a.timestamp == b.timestamp &&
            sameDouble(a.odometer, b.odometer, 100.0) &&
            a.measurementType.trim() == b.measurementType.trim() &&
            a.componentId.trim() == b.componentId.trim() &&
            sameDouble(a.value, b.value, 1000.0) &&
            a.unit.trim() == b.unit.trim() &&
            a.status.trim() == b.status.trim()
}
