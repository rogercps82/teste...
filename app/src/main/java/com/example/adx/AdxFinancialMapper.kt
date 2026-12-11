package com.example.adx

import com.example.database.AutovexDatabase
import com.example.database.ExpenseScope
import com.example.database.SyncUuidStrategy
import com.example.database.TollAssociationStatus
import com.example.database.entity.FinancialEntryEntity
import com.example.database.entity.FuelEntryEntity
import com.example.database.entity.KmRateConfigEntity
import com.example.database.entity.MaintenanceEntryEntity
import com.example.database.entity.MaintenancePlanEntity
import com.example.database.entity.RevenueEntryEntity
import com.example.database.entity.RevenuePaymentEntity
import com.example.database.entity.TollEntryEntity
import com.example.database.entity.TollImportBatchEntity
import com.example.database.entity.TollReimbursementHistoryEntity
import com.example.database.entity.TripEntryEntity
import com.example.database.entity.VehicleEntity
import java.math.BigDecimal
import java.math.RoundingMode

data class AdxRelationshipLink(
    val fromEntityType: String,
    val fromSyncUuid: String,
    val relation: String,
    val toEntityType: String,
    val toSyncUuid: String
) : Comparable<AdxRelationshipLink> {
    override fun compareTo(other: AdxRelationshipLink): Int {
        return compareValuesBy(
            this,
            other,
            AdxRelationshipLink::fromEntityType,
            AdxRelationshipLink::fromSyncUuid,
            AdxRelationshipLink::relation,
            AdxRelationshipLink::toEntityType,
            AdxRelationshipLink::toSyncUuid
        )
    }

    fun toJson(): AdxJsonValue.Obj = AdxCanonicalJson.obj {
        put("fromEntityType", fromEntityType)
        put("fromSyncUuid", fromSyncUuid)
        put("relation", relation)
        put("toEntityType", toEntityType)
        put("toSyncUuid", toSyncUuid)
    }
}

/**
 * Snapshot relacional em memória usado para resolver chaves estrangeiras locais (`id`)
 * para `syncUuid` permanentes e compor o bloco `kmReimbursement` sem vazar `legacyLocalId`.
 */
data class AdxRelationalSnapshot(
    val vehicles: List<VehicleEntity>,
    val fuelEntries: List<FuelEntryEntity>,
    val financialEntries: List<FinancialEntryEntity>,
    val maintenanceEntries: List<MaintenanceEntryEntity>,
    val maintenancePlans: List<MaintenancePlanEntity>,
    val tripEntries: List<TripEntryEntity>,
    val tollBatches: List<TollImportBatchEntity>,
    val tollEntries: List<TollEntryEntity>,
    val tollReimbursementHistory: List<TollReimbursementHistoryEntity>,
    val revenueEntries: List<RevenueEntryEntity>,
    val revenuePayments: List<RevenuePaymentEntity>,
    val kmRateConfigs: List<KmRateConfigEntity>
) {
    val vehicleUuidById: Map<Long, String> = vehicles.associate { it.id to it.syncUuid }
    val maintenanceUuidById: Map<Long, String> = maintenanceEntries.associate { it.id to it.syncUuid }
    val planUuidById: Map<Long, String> = maintenancePlans.associate { it.id to it.syncUuid }
    val tripUuidById: Map<Long, String> = tripEntries.associate { it.id to it.syncUuid }
    val tollBatchUuidById: Map<Long, String> = tollBatches.associate { it.id to it.syncUuid }
    val tollEntryUuidById: Map<Long, String> = tollEntries.associate { it.id to it.syncUuid }
    val revenueUuidById: Map<Long, String> = revenueEntries.associate { it.id to it.syncUuid }
    val paymentsByRevenueId: Map<Long, List<RevenuePaymentEntity>> =
        revenuePayments.filter { it.deletedAt == null }.groupBy { it.revenueId }
    val kmRevenueByTripId: Map<Long, RevenueEntryEntity> =
        revenueEntries
            .filter { it.deletedAt == null && it.tripId != null && it.category == "KM_REIMBURSEMENT" }
            .associateBy { it.tripId!! }
    val kmRatesByVehicleId: Map<Long, List<KmRateConfigEntity>> =
        kmRateConfigs
            .filter { it.deletedAt == null }
            .groupBy { it.vehicleId }
            .mapValues { (_, list) -> list.sortedByDescending { it.effectiveFrom } }

    fun findEffectiveKmRateUuid(vehicleId: Long, tripStartTimestamp: Long): String? {
        val candidates = kmRatesByVehicleId[vehicleId].orEmpty()
        return candidates.firstOrNull { cfg ->
            cfg.effectiveFrom <= tripStartTimestamp &&
                (cfg.effectiveTo == null || cfg.effectiveTo >= tripStartTimestamp)
        }?.syncUuid
    }
}

/**
 * Mapeador financeiro ADX 1.0 (perfil `FINANCIAL_CORE`, 12 entidades).
 *
 * Garantias:
 * - Zero `legacyLocalId` ou IDs locais de Room no transporte.
 * - Zero `Double` para valores monetários (sempre centavos inteiros `Long` via `BigDecimal`).
 * - Sem dupla contagem:
 *   - `financial_entries` distingue explicitamente despesas independentes de espelhos de manutenção (`isMaintenanceMirror`).
 *   - `trip_entries.tollCost` legado não é exportado como despesa separada (pedágios residem em `toll_entries`).
 *   - `revenue_entries` exportados com papel `COMMITMENT` e `revenue_payments` com `REALIZED_PAYMENT`.
 *   - `trip_entries` embute o bloco obrigatório `kmReimbursement` com vínculo `linkedFinancialEntryUuid`
 *     para `revenue_entries` (evitando duplicidade) e totalmente separado de `toll_reimbursement_history`.
 */
object AdxFinancialMapper {

    suspend fun loadSnapshot(database: AutovexDatabase): AdxRelationalSnapshot {
        val vehicle = database.vehicleDao().getVehicle()
        return AdxRelationalSnapshot(
            vehicles = listOfNotNull(vehicle).filter { it.deletedAt == null },
            fuelEntries = database.fuelDao().getAllEntriesListSync().filter { it.deletedAt == null },
            financialEntries = database.financialDao().getAllListSync().filter { it.deletedAt == null },
            maintenanceEntries = database.maintenanceDao().getAllListSync().filter { it.deletedAt == null },
            maintenancePlans = database.maintenancePlanDao().getAllListSync().filter { it.deletedAt == null },
            tripEntries = database.tripDao().getAllListSync().filter { it.deletedAt == null },
            tollBatches = database.tollDao().getAllBatchesListSync().filter { it.deletedAt == null },
            tollEntries = database.tollDao().getAllEntriesListSync().filter { it.deletedAt == null },
            tollReimbursementHistory = database.tollDao().getAllReimbursementHistoryListSync().filter { it.deletedAt == null },
            revenueEntries = database.revenueDao().getAllRevenuesListSync().filter { it.deletedAt == null },
            revenuePayments = database.revenueDao().getAllPaymentsSync().filter { it.deletedAt == null },
            kmRateConfigs = database.kmRateConfigDao().getAllListSync().filter { it.deletedAt == null }
        )
    }

    fun mapVehicle(entity: VehicleEntity): AdxJsonValue.Obj = AdxCanonicalJson.obj {
        put("syncUuid", entity.syncUuid)
        put("syncUuidStrategy", SyncUuidStrategy.normalize(entity.syncUuidStrategy))
        put("brand", entity.brand)
        put("model", entity.model)
        put("year", entity.year)
        put("plate", entity.plate)
        put("vin", entity.vin)
        put("fuelType", entity.fuelType)
        putDecimal("tankCapacityLiters", entity.tankCapacityLiters)
        putDecimal("initialOdometer", entity.initialOdometer)
        putDecimal("currentOdometer", entity.currentOdometer)
        put("notes", entity.notes)
        put("createdAt", entity.createdAt)
        put("updatedAt", entity.updatedAt)
        put("deletedAt", entity.deletedAt)
    }

    fun mapFuelEntry(entity: FuelEntryEntity, snapshot: AdxRelationalSnapshot): AdxJsonValue.Obj =
        AdxCanonicalJson.obj {
            put("syncUuid", entity.syncUuid)
            put("syncUuidStrategy", SyncUuidStrategy.normalize(entity.syncUuidStrategy))
            put("vehicleUuid", snapshot.vehicleUuidById[entity.vehicleId])
            put("timestamp", entity.timestamp)
            putDecimal("odometer", entity.odometer)
            putDecimal("liters", entity.liters)
            putCents("pricePerLiterCents", entity.pricePerLiter)
            putCents("totalAmountCents", entity.totalPrice)
            put("fuelType", entity.fuelType)
            put("gasStation", entity.gasStation)
            put("isFullTank", entity.isFullTank)
            put("expenseScope", ExpenseScope.normalize(entity.expenseScope))
            put("notes", entity.notes)
            put("updatedAt", entity.updatedAt)
            put("deletedAt", entity.deletedAt)
        }

    fun mapFinancialEntry(entity: FinancialEntryEntity, snapshot: AdxRelationalSnapshot): AdxJsonValue.Obj {
        val linkedMaintUuid = entity.linkedMaintenanceId?.let { snapshot.maintenanceUuidById[it] }
        val isMirror = entity.linkedMaintenanceId != null
        return AdxCanonicalJson.obj {
            put("syncUuid", entity.syncUuid)
            put("syncUuidStrategy", SyncUuidStrategy.normalize(entity.syncUuidStrategy))
            put("vehicleUuid", snapshot.vehicleUuidById[entity.vehicleId])
            put("timestamp", entity.timestamp)
            put("category", entity.category)
            put("description", entity.description)
            putCents("amountCents", entity.amount)
            put("isPaid", entity.isPaid)
            put("dueDate", entity.dueDate)
            put("notes", entity.notes)
            put("linkedMaintenanceUuid", linkedMaintUuid)
            put("isMaintenanceMirror", isMirror)
            put("expenseScope", ExpenseScope.normalize(entity.expenseScope))
            put("updatedAt", entity.updatedAt)
            put("deletedAt", entity.deletedAt)
        }
    }

    fun mapMaintenanceEntry(entity: MaintenanceEntryEntity, snapshot: AdxRelationalSnapshot): AdxJsonValue.Obj =
        AdxCanonicalJson.obj {
            put("syncUuid", entity.syncUuid)
            put("syncUuidStrategy", SyncUuidStrategy.normalize(entity.syncUuidStrategy))
            put("vehicleUuid", snapshot.vehicleUuidById[entity.vehicleId])
            put("timestamp", entity.timestamp)
            putDecimal("odometer", entity.odometer)
            put("title", entity.title)
            put("serviceType", entity.serviceType)
            put("workshop", entity.workshop)
            putCents("costCents", entity.cost)
            putDecimal("nextDueKm", entity.nextDueKm)
            put("nextDueDate", entity.nextDueDate)
            put("isCompleted", entity.isCompleted)
            put("notes", entity.notes)
            put("planUuid", entity.planId?.let { snapshot.planUuidById[it] })
            put("planItemKey", entity.planItemKey)
            put("isCorrective", entity.isCorrective)
            put("expenseScope", ExpenseScope.normalize(entity.expenseScope))
            put("updatedAt", entity.updatedAt)
            put("deletedAt", entity.deletedAt)
        }

    fun mapMaintenancePlan(entity: MaintenancePlanEntity, snapshot: AdxRelationalSnapshot): AdxJsonValue.Obj =
        AdxCanonicalJson.obj {
            put("syncUuid", entity.syncUuid)
            put("syncUuidStrategy", SyncUuidStrategy.normalize(entity.syncUuidStrategy))
            put("vehicleUuid", snapshot.vehicleUuidById[entity.vehicleId])
            put("itemKey", entity.itemKey)
            put("name", entity.name)
            put("isCustom", entity.isCustom)
            put("criterion", entity.criterion)
            putDecimal("intervalKm", entity.intervalKm)
            put("intervalDays", entity.intervalDays)
            putDecimal("warningKmBefore", entity.warningKmBefore)
            put("warningDaysBefore", entity.warningDaysBefore)
            put("lastMaintenanceDate", entity.lastMaintenanceDate)
            putDecimal("lastMaintenanceKm", entity.lastMaintenanceKm)
            put("nextDueDate", entity.nextDueDate)
            putDecimal("nextDueKm", entity.nextDueKm)
            putCents("lastPaidValueCents", entity.lastPaidValue)
            put("notes", entity.notes)
            put("createdAt", entity.createdAt)
            put("updatedAt", entity.updatedAt)
            put("deletedAt", entity.deletedAt)
        }

    /**
     * Mapeia `trip_entries` incluindo o objeto aninhado obrigatório `kmReimbursement`.
     * Não exporta `tollCost` legado como despesa para evitar dupla contagem com `toll_entries`.
     */
    fun mapTripEntry(entity: TripEntryEntity, snapshot: AdxRelationalSnapshot): AdxJsonValue.Obj {
        val isWork = entity.purpose.equals("TRABALHO", ignoreCase = true)
        val modality = if (isWork) "WORK" else "PERSONAL"
        val rawDistance = entity.endOdometer?.let { (it - entity.startOdometer).coerceAtLeast(0.0) }
        val reimbursableDistanceKm = if (isWork && rawDistance != null) rawDistance else 0.0
        val appliedRateCents = AdxCanonicalJson.doubleToCents(entity.ratePerKm)
        val kmRateConfigUuid = snapshot.findEffectiveKmRateUuid(entity.vehicleId, entity.startTimestamp)

        // Cálculo determinístico em centavos sem arredondamento em Double
        val estimatedAmountCents: Long = if (isWork && rawDistance != null && rawDistance > 0.0) {
            BigDecimal.valueOf(rawDistance)
                .multiply(BigDecimal.valueOf(entity.ratePerKm))
                .movePointRight(2)
                .setScale(0, RoundingMode.HALF_UP)
                .longValueExact()
        } else {
            0L
        }

        val linkedKmRev = snapshot.kmRevenueByTripId[entity.id]
        val kmPayments = linkedKmRev?.let { snapshot.paymentsByRevenueId[it.id].orEmpty() }.orEmpty()

        val amountReceivedCents: Long = when {
            kmPayments.isNotEmpty() -> kmPayments.sumOf { AdxCanonicalJson.doubleToCents(it.amount) }
            linkedKmRev != null && linkedKmRev.receivedAmount > 0.0 -> AdxCanonicalJson.doubleToCents(linkedKmRev.receivedAmount)
            else -> 0L
        }
        val receivedAtMillis: Long? = when {
            amountReceivedCents <= 0L -> null
            kmPayments.isNotEmpty() -> kmPayments.maxOfOrNull { it.paymentDate }
            else -> linkedKmRev?.updatedAt
        }

        val amountDueCents: Long = when {
            !isWork -> 0L // Regra absoluta: viagens PERSONAL nunca geram reembolso devido
            linkedKmRev != null && linkedKmRev.status == "CANCELADA" -> 0L
            linkedKmRev != null -> AdxCanonicalJson.doubleToCents(linkedKmRev.totalAmount)
            else -> estimatedAmountCents
        }

        val rawStatus: String = when {
            !isWork -> {
                if (linkedKmRev != null && (amountReceivedCents > 0L || linkedKmRev.status == "CANCELADA")) {
                    linkedKmRev.status
                } else {
                    "NOT_APPLICABLE"
                }
            }
            linkedKmRev != null -> linkedKmRev.status
            entity.endOdometer == null -> "IN_PROGRESS"
            else -> "PENDENTE"
        }

        val amountRequestedCents: Long? = linkedKmRev?.requestedAmount?.let { AdxCanonicalJson.doubleToCents(it) }
        val requestedAtMillis: Long? = linkedKmRev?.requestedAt

        return AdxCanonicalJson.obj {
            put("syncUuid", entity.syncUuid)
            put("syncUuidStrategy", SyncUuidStrategy.normalize(entity.syncUuidStrategy))
            put("vehicleUuid", snapshot.vehicleUuidById[entity.vehicleId])
            put("startTimestamp", entity.startTimestamp)
            put("endTimestamp", entity.endTimestamp)
            put("origin", entity.origin)
            put("destination", entity.destination)
            putDecimal("startOdometer", entity.startOdometer)
            putDecimal("endOdometer", entity.endOdometer)
            putDecimal("distanceKm", rawDistance)
            putDecimal("gpsDistanceKm", entity.gpsDistanceKm)
            putDecimal("gpsMaxSpeedKmh", entity.gpsMaxSpeedKmh)
            put("gpsMovingTimeMs", entity.gpsMovingTimeMs)
            put("gpsStoppedTimeMs", entity.gpsStoppedTimeMs)
            putDecimal("odometerRecoveredDistanceKm", entity.odometerRecoveredDistanceKm)
            put("gpsLastFixTimestampMs", entity.gpsLastFixTimestampMs)
            put("gpsLossDetectedAtMs", entity.gpsLossDetectedAtMs)
            put("hasUnmeasuredGpsGap", entity.hasUnmeasuredGpsGap)
            put("distanceSource", entity.distanceSource)
            putDecimal("fuelReferenceKmL", entity.fuelReferenceKmL)
            putDecimal("autonomyStartKm", entity.autonomyStartKm)
            putDecimal("autonomyEndKm", entity.autonomyEndKm)
            putDecimal("estimatedDrivingFuelLiters", entity.estimatedDrivingFuelLiters)
            put("idleTimeMs", entity.idleTimeMs)
            putDecimal("estimatedIdleFuelLiters", entity.estimatedIdleFuelLiters)
            putDecimal("estimatedTotalFuelLiters", entity.estimatedTotalFuelLiters)
            put("fuelTypeAtStart", entity.fuelTypeAtStart)
            put("fuelEstimateMethod", entity.fuelEstimateMethod)
            put("purpose", entity.purpose)
            put("modality", modality)
            put("ratePerKmCents", appliedRateCents)
            put("isResidence", entity.isResidence)
            put("notes", entity.notes)
            put("createdAt", entity.createdAt)
            put("updatedAt", entity.updatedAt)
            put("deletedAt", entity.deletedAt)
            putObject("kmReimbursement") {
                put("modality", modality)
                putDecimal("reimbursableDistanceKm", reimbursableDistanceKm)
                put("appliedRatePerKmCents", appliedRateCents)
                put("kmRateConfigUuid", kmRateConfigUuid)
                put("estimatedAmountCents", estimatedAmountCents)
                put("amountDueCents", amountDueCents)
                put("rawStatus", rawStatus)
                put("amountRequestedCents", amountRequestedCents)
                put("requestedAtMillis", requestedAtMillis)
                put("amountReceivedCents", amountReceivedCents)
                put("receivedAtMillis", receivedAtMillis)
                put("linkedFinancialEntryUuid", linkedKmRev?.syncUuid)
            }
        }
    }

    fun mapTollImportBatch(entity: TollImportBatchEntity, snapshot: AdxRelationalSnapshot): AdxJsonValue.Obj =
        AdxCanonicalJson.obj {
            put("syncUuid", entity.syncUuid)
            put("syncUuidStrategy", SyncUuidStrategy.normalize(entity.syncUuidStrategy))
            put("vehicleUuid", snapshot.vehicleUuidById[entity.vehicleId])
            put("batchCode", entity.batchCode)
            put("sourceFileName", entity.sourceFileName)
            put("sourceFileSha256", entity.sourceFileSha256)
            put("weekStartMs", entity.weekStartMs)
            put("weekEndMs", entity.weekEndMs)
            put("weekLabel", entity.weekLabel)
            put("pageCount", entity.pageCount)
            put("importedAt", entity.importedAt)
            put("notes", entity.notes)
            putCents("reportedTotalAmountCents", entity.reportedTotalAmount)
            put("reportedTotalLabel", entity.reportedTotalLabel)
            put("unparsedLinesCount", entity.unparsedLinesCount)
            put("duplicateWarningsCount", entity.duplicateWarningsCount)
            put("importIssueNotes", entity.importIssueNotes)
            put("updatedAt", entity.updatedAt)
            put("deletedAt", entity.deletedAt)
        }

    fun mapTollEntry(entity: TollEntryEntity, snapshot: AdxRelationalSnapshot): AdxJsonValue.Obj {
        val resolvedTripUuid = entity.tripId?.let { snapshot.tripUuidById[it] }
        val resolvedAssociationStatus = when {
            resolvedTripUuid != null -> TollAssociationStatus.ASSOCIATED
            entity.associationStatus == TollAssociationStatus.AMBIGUOUS -> TollAssociationStatus.AMBIGUOUS
            else -> TollAssociationStatus.UNASSOCIATED
        }
        return AdxCanonicalJson.obj {
            put("syncUuid", entity.syncUuid)
            put("syncUuidStrategy", SyncUuidStrategy.normalize(entity.syncUuidStrategy))
            put("vehicleUuid", snapshot.vehicleUuidById[entity.vehicleId])
            put("batchUuid", entity.batchId?.let { snapshot.tollBatchUuidById[it] })
            put("tripUuid", resolvedTripUuid)
            put("batchCode", entity.batchCode)
            put("sourcePdfName", entity.sourcePdfName)
            put("passageTimestamp", entity.passageTimestamp)
            put("dateText", entity.dateText)
            put("timeText", entity.timeText)
            put("concessionaire", entity.concessionaire)
            put("highway", entity.highway)
            put("municipality", entity.municipality)
            put("plaza", entity.plaza)
            put("paymentMethod", entity.paymentMethod)
            put("entryOrigin", entity.entryOrigin)
            putCents("amountCents", entity.amount)
            put("isPaid", entity.isPaid)
            put("isReimbursable", entity.isReimbursable)
            put("isReimbursed", entity.isReimbursed)
            put("reimbursedAt", entity.reimbursedAt)
            put("dedupKey", entity.dedupKey)
            put("associationStatus", resolvedAssociationStatus)
            put("createdAt", entity.createdAt)
            put("updatedAt", entity.updatedAt)
            put("deletedAt", entity.deletedAt)
        }
    }

    fun mapTollReimbursementHistory(
        entity: TollReimbursementHistoryEntity,
        snapshot: AdxRelationalSnapshot
    ): AdxJsonValue.Obj = AdxCanonicalJson.obj {
        put("syncUuid", entity.syncUuid)
        put("syncUuidStrategy", SyncUuidStrategy.normalize(entity.syncUuidStrategy))
        put("vehicleUuid", snapshot.vehicleUuidById[entity.vehicleId])
        put("batchUuid", entity.batchId?.let { snapshot.tollBatchUuidById[it] })
        put("tollEntryUuid", snapshot.tollEntryUuidById[entity.tollEntryId])
        put("batchCode", entity.batchCode)
        put("sourcePdfName", entity.sourcePdfName)
        put("passageDateText", entity.passageDateText)
        put("passageTimeText", entity.passageTimeText)
        put("concessionaire", entity.concessionaire)
        putCents("amountCents", entity.amount)
        put("previousReimbursed", entity.previousReimbursed)
        put("newReimbursed", entity.newReimbursed)
        put("operationType", entity.operationType)
        put("changedAt", entity.changedAt)
        put("updatedAt", entity.updatedAt)
        put("deletedAt", entity.deletedAt)
    }

    fun mapRevenueEntry(entity: RevenueEntryEntity, snapshot: AdxRelationalSnapshot): AdxJsonValue.Obj {
        val payments = snapshot.paymentsByRevenueId[entity.id].orEmpty()
        val hasLegacyUnitemized = entity.receivedAmount > 0.001 && payments.isEmpty()
        return AdxCanonicalJson.obj {
            put("syncUuid", entity.syncUuid)
            put("syncUuidStrategy", SyncUuidStrategy.normalize(entity.syncUuidStrategy))
            put("vehicleUuid", snapshot.vehicleUuidById[entity.vehicleId])
            put("tripUuid", entity.tripId?.let { snapshot.tripUuidById[it] })
            put("category", entity.category)
            put("description", entity.description)
            putCents("totalAmountCents", entity.totalAmount)
            putCents("receivedAmountCents", entity.receivedAmount)
            put("status", entity.status)
            put("referenceDate", entity.referenceDate)
            put("payer", entity.payer)
            put("notes", entity.notes)
            put("requestedAt", entity.requestedAt)
            putCents("requestedAmountCents", entity.requestedAmount)
            put("requestBatchCode", entity.requestBatchCode)
            put("hasLegacyUnitemizedReceipt", hasLegacyUnitemized)
            put("accountingRole", "COMMITMENT")
            put("createdAt", entity.createdAt)
            put("updatedAt", entity.updatedAt)
            put("deletedAt", entity.deletedAt)
        }
    }

    fun mapRevenuePayment(entity: RevenuePaymentEntity, snapshot: AdxRelationalSnapshot): AdxJsonValue.Obj =
        AdxCanonicalJson.obj {
            put("syncUuid", entity.syncUuid)
            put("syncUuidStrategy", SyncUuidStrategy.normalize(entity.syncUuidStrategy))
            put("revenueUuid", snapshot.revenueUuidById[entity.revenueId])
            putCents("amountCents", entity.amount)
            put("paymentDate", entity.paymentDate)
            put("notes", entity.notes)
            put("accountingRole", "REALIZED_PAYMENT")
            put("createdAt", entity.createdAt)
            put("updatedAt", entity.updatedAt)
            put("deletedAt", entity.deletedAt)
        }

    fun mapKmRateConfig(entity: KmRateConfigEntity, snapshot: AdxRelationalSnapshot): AdxJsonValue.Obj =
        AdxCanonicalJson.obj {
            put("syncUuid", entity.syncUuid)
            put("syncUuidStrategy", SyncUuidStrategy.normalize(entity.syncUuidStrategy))
            put("vehicleUuid", snapshot.vehicleUuidById[entity.vehicleId])
            putCents("ratePerKmCents", entity.ratePerKm)
            put("effectiveFrom", entity.effectiveFrom)
            put("effectiveTo", entity.effectiveTo)
            put("notes", entity.notes)
            put("createdAt", entity.createdAt)
            put("updatedAt", entity.updatedAt)
            put("deletedAt", entity.deletedAt)
        }

    /**
     * Constrói o mapa completo das 12 entidades `FINANCIAL_CORE`, ordenadas deterministicamente
     * por `syncUuid` crescente.
     */
    fun mapAllEntities(snapshot: AdxRelationalSnapshot): Map<String, List<AdxJsonValue.Obj>> {
        return linkedMapOf(
            AdxProtocol.ENTITY_VEHICLES to snapshot.vehicles.sortedBy { it.syncUuid }.map { mapVehicle(it) },
            AdxProtocol.ENTITY_KM_RATE_CONFIGS to snapshot.kmRateConfigs.sortedBy { it.syncUuid }.map { mapKmRateConfig(it, snapshot) },
            AdxProtocol.ENTITY_MAINTENANCE_PLANS to snapshot.maintenancePlans.sortedBy { it.syncUuid }.map { mapMaintenancePlan(it, snapshot) },
            AdxProtocol.ENTITY_TRIP_ENTRIES to snapshot.tripEntries.sortedBy { it.syncUuid }.map { mapTripEntry(it, snapshot) },
            AdxProtocol.ENTITY_TOLL_IMPORT_BATCHES to snapshot.tollBatches.sortedBy { it.syncUuid }.map { mapTollImportBatch(it, snapshot) },
            AdxProtocol.ENTITY_TOLL_ENTRIES to snapshot.tollEntries.sortedBy { it.syncUuid }.map { mapTollEntry(it, snapshot) },
            AdxProtocol.ENTITY_TOLL_REIMBURSEMENT_HISTORY to snapshot.tollReimbursementHistory.sortedBy { it.syncUuid }.map { mapTollReimbursementHistory(it, snapshot) },
            AdxProtocol.ENTITY_FUEL_ENTRIES to snapshot.fuelEntries.sortedBy { it.syncUuid }.map { mapFuelEntry(it, snapshot) },
            AdxProtocol.ENTITY_MAINTENANCE_ENTRIES to snapshot.maintenanceEntries.sortedBy { it.syncUuid }.map { mapMaintenanceEntry(it, snapshot) },
            AdxProtocol.ENTITY_FINANCIAL_ENTRIES to snapshot.financialEntries.sortedBy { it.syncUuid }.map { mapFinancialEntry(it, snapshot) },
            AdxProtocol.ENTITY_REVENUE_ENTRIES to snapshot.revenueEntries.sortedBy { it.syncUuid }.map { mapRevenueEntry(it, snapshot) },
            AdxProtocol.ENTITY_REVENUE_PAYMENTS to snapshot.revenuePayments.sortedBy { it.syncUuid }.map { mapRevenuePayment(it, snapshot) }
        )
    }

    /**
     * Extrai os relacionamentos explícitos por `syncUuid` para `relationships/links.json`.
     * Quando `includedByType` é fornecido (pacotes INCREMENTAL), inclui somente vínculos
     * cujos registros de origem estão no pacote.
     */
    fun extractRelationshipLinks(
        snapshot: AdxRelationalSnapshot,
        includedByType: Map<String, Set<String>>? = null
    ): List<AdxRelationshipLink> {
        fun isIncluded(type: String, uuid: String): Boolean {
            if (includedByType == null) return true
            return includedByType[type]?.contains(uuid) == true
        }

        val links = mutableSetOf<AdxRelationshipLink>()

        snapshot.kmRateConfigs.filter { isIncluded(AdxProtocol.ENTITY_KM_RATE_CONFIGS, it.syncUuid) }.forEach { cfg ->
            snapshot.vehicleUuidById[cfg.vehicleId]?.let { vUuid ->
                links.add(AdxRelationshipLink(AdxProtocol.ENTITY_KM_RATE_CONFIGS, cfg.syncUuid, "belongs_to_vehicle", AdxProtocol.ENTITY_VEHICLES, vUuid))
            }
        }
        snapshot.maintenancePlans.filter { isIncluded(AdxProtocol.ENTITY_MAINTENANCE_PLANS, it.syncUuid) }.forEach { plan ->
            snapshot.vehicleUuidById[plan.vehicleId]?.let { vUuid ->
                links.add(AdxRelationshipLink(AdxProtocol.ENTITY_MAINTENANCE_PLANS, plan.syncUuid, "belongs_to_vehicle", AdxProtocol.ENTITY_VEHICLES, vUuid))
            }
        }
        snapshot.fuelEntries.filter { isIncluded(AdxProtocol.ENTITY_FUEL_ENTRIES, it.syncUuid) }.forEach { f ->
            snapshot.vehicleUuidById[f.vehicleId]?.let { vUuid ->
                links.add(AdxRelationshipLink(AdxProtocol.ENTITY_FUEL_ENTRIES, f.syncUuid, "belongs_to_vehicle", AdxProtocol.ENTITY_VEHICLES, vUuid))
            }
        }
        snapshot.maintenanceEntries.filter { isIncluded(AdxProtocol.ENTITY_MAINTENANCE_ENTRIES, it.syncUuid) }.forEach { m ->
            snapshot.vehicleUuidById[m.vehicleId]?.let { vUuid ->
                links.add(AdxRelationshipLink(AdxProtocol.ENTITY_MAINTENANCE_ENTRIES, m.syncUuid, "belongs_to_vehicle", AdxProtocol.ENTITY_VEHICLES, vUuid))
            }
            m.planId?.let { snapshot.planUuidById[it] }?.let { pUuid ->
                links.add(AdxRelationshipLink(AdxProtocol.ENTITY_MAINTENANCE_ENTRIES, m.syncUuid, "fulfills_plan", AdxProtocol.ENTITY_MAINTENANCE_PLANS, pUuid))
            }
        }
        snapshot.financialEntries.filter { isIncluded(AdxProtocol.ENTITY_FINANCIAL_ENTRIES, it.syncUuid) }.forEach { fin ->
            snapshot.vehicleUuidById[fin.vehicleId]?.let { vUuid ->
                links.add(AdxRelationshipLink(AdxProtocol.ENTITY_FINANCIAL_ENTRIES, fin.syncUuid, "belongs_to_vehicle", AdxProtocol.ENTITY_VEHICLES, vUuid))
            }
            fin.linkedMaintenanceId?.let { snapshot.maintenanceUuidById[it] }?.let { mUuid ->
                links.add(AdxRelationshipLink(AdxProtocol.ENTITY_FINANCIAL_ENTRIES, fin.syncUuid, "mirrors_maintenance", AdxProtocol.ENTITY_MAINTENANCE_ENTRIES, mUuid))
            }
        }
        snapshot.tripEntries.filter { isIncluded(AdxProtocol.ENTITY_TRIP_ENTRIES, it.syncUuid) }.forEach { trip ->
            snapshot.vehicleUuidById[trip.vehicleId]?.let { vUuid ->
                links.add(AdxRelationshipLink(AdxProtocol.ENTITY_TRIP_ENTRIES, trip.syncUuid, "belongs_to_vehicle", AdxProtocol.ENTITY_VEHICLES, vUuid))
            }
            snapshot.findEffectiveKmRateUuid(trip.vehicleId, trip.startTimestamp)?.let { rateUuid ->
                links.add(AdxRelationshipLink(AdxProtocol.ENTITY_TRIP_ENTRIES, trip.syncUuid, "uses_km_rate_config", AdxProtocol.ENTITY_KM_RATE_CONFIGS, rateUuid))
            }
            snapshot.kmRevenueByTripId[trip.id]?.let { kmRev ->
                links.add(AdxRelationshipLink(AdxProtocol.ENTITY_TRIP_ENTRIES, trip.syncUuid, "km_reimbursement_revenue", AdxProtocol.ENTITY_REVENUE_ENTRIES, kmRev.syncUuid))
            }
        }
        snapshot.tollBatches.filter { isIncluded(AdxProtocol.ENTITY_TOLL_IMPORT_BATCHES, it.syncUuid) }.forEach { b ->
            snapshot.vehicleUuidById[b.vehicleId]?.let { vUuid ->
                links.add(AdxRelationshipLink(AdxProtocol.ENTITY_TOLL_IMPORT_BATCHES, b.syncUuid, "belongs_to_vehicle", AdxProtocol.ENTITY_VEHICLES, vUuid))
            }
        }
        snapshot.tollEntries.filter { isIncluded(AdxProtocol.ENTITY_TOLL_ENTRIES, it.syncUuid) }.forEach { t ->
            snapshot.vehicleUuidById[t.vehicleId]?.let { vUuid ->
                links.add(AdxRelationshipLink(AdxProtocol.ENTITY_TOLL_ENTRIES, t.syncUuid, "belongs_to_vehicle", AdxProtocol.ENTITY_VEHICLES, vUuid))
            }
            t.batchId?.let { snapshot.tollBatchUuidById[it] }?.let { bUuid ->
                links.add(AdxRelationshipLink(AdxProtocol.ENTITY_TOLL_ENTRIES, t.syncUuid, "imported_in_batch", AdxProtocol.ENTITY_TOLL_IMPORT_BATCHES, bUuid))
            }
            t.tripId?.let { snapshot.tripUuidById[it] }?.let { tripUuid ->
                links.add(AdxRelationshipLink(AdxProtocol.ENTITY_TOLL_ENTRIES, t.syncUuid, "associated_with_trip", AdxProtocol.ENTITY_TRIP_ENTRIES, tripUuid))
            }
        }
        snapshot.tollReimbursementHistory.filter { isIncluded(AdxProtocol.ENTITY_TOLL_REIMBURSEMENT_HISTORY, it.syncUuid) }.forEach { h ->
            snapshot.vehicleUuidById[h.vehicleId]?.let { vUuid ->
                links.add(AdxRelationshipLink(AdxProtocol.ENTITY_TOLL_REIMBURSEMENT_HISTORY, h.syncUuid, "belongs_to_vehicle", AdxProtocol.ENTITY_VEHICLES, vUuid))
            }
            h.batchId?.let { snapshot.tollBatchUuidById[it] }?.let { bUuid ->
                links.add(AdxRelationshipLink(AdxProtocol.ENTITY_TOLL_REIMBURSEMENT_HISTORY, h.syncUuid, "belongs_to_batch", AdxProtocol.ENTITY_TOLL_IMPORT_BATCHES, bUuid))
            }
            snapshot.tollEntryUuidById[h.tollEntryId]?.let { tUuid ->
                links.add(AdxRelationshipLink(AdxProtocol.ENTITY_TOLL_REIMBURSEMENT_HISTORY, h.syncUuid, "audits_toll_entry", AdxProtocol.ENTITY_TOLL_ENTRIES, tUuid))
            }
        }
        snapshot.revenueEntries.filter { isIncluded(AdxProtocol.ENTITY_REVENUE_ENTRIES, it.syncUuid) }.forEach { r ->
            snapshot.vehicleUuidById[r.vehicleId]?.let { vUuid ->
                links.add(AdxRelationshipLink(AdxProtocol.ENTITY_REVENUE_ENTRIES, r.syncUuid, "belongs_to_vehicle", AdxProtocol.ENTITY_VEHICLES, vUuid))
            }
            r.tripId?.let { snapshot.tripUuidById[it] }?.let { tripUuid ->
                links.add(AdxRelationshipLink(AdxProtocol.ENTITY_REVENUE_ENTRIES, r.syncUuid, "derived_from_trip", AdxProtocol.ENTITY_TRIP_ENTRIES, tripUuid))
            }
        }
        snapshot.revenuePayments.filter { isIncluded(AdxProtocol.ENTITY_REVENUE_PAYMENTS, it.syncUuid) }.forEach { p ->
            snapshot.revenueUuidById[p.revenueId]?.let { rUuid ->
                links.add(AdxRelationshipLink(AdxProtocol.ENTITY_REVENUE_PAYMENTS, p.syncUuid, "settles_revenue", AdxProtocol.ENTITY_REVENUE_ENTRIES, rUuid))
            }
        }

        return links.sorted()
    }
}
