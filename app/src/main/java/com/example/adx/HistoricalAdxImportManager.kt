package com.example.adx

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import com.example.backup.BackupManager
import com.example.core.constants.AppConstants
import com.example.core.datastore.PreferencesManager
import com.example.domain.model.BarAutonomyCalibrationEngine
import com.example.database.AutovexDatabase
import com.example.database.PreMigrationDatabaseBackup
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.Locale

/**
 * Orquestrador completo do Conversor Histórico `PORTABLE_SAF` v9 (e v10) → Room v12 / ADX 1.0.
 *
 * Garantias:
 * - Leitura 100% não-destrutiva do arquivo de origem (o backup SAF original nunca é alterado).
 * - Simulação obrigatória (Dry-Run) antes da gravação, bloqueando conflitos e inconsistências.
 * - Transação Room atômica com rollback integral em falhas e backup binário prévio quando aplicável.
 * - Preservação/geração de `syncUuid` (UUID v4 RFC 4122 lowercase sem depender só de hash de conteúdo).
 * - Remapeamento topológico seguro de todas as FKs locais usando `id = 0L` para novos registros.
 * - Idempotência total em reexecuções e nenhuma criação de eventos artificiais no Outbox/Cursor.
 */
class HistoricalAdxImportManager(
    private val context: Context,
    private val database: AutovexDatabase,
    private val preferencesManager: PreferencesManager
) {

    suspend fun analyzeFromUri(
        uri: Uri,
        displayName: String,
        onPhase: (HistoricalImportPhase) -> Unit = {}
    ): Result<HistoricalImportDryRunReport> = withContext(Dispatchers.IO) {
        runCatching {
            onPhase(HistoricalImportPhase.VALIDATING)
            val rawJson = readUtf8FromUriSafely(uri)
            analyzeParsedInternal(
                rawJson = rawJson,
                sourceLabel = displayName.ifBlank { "backup_saf.json" },
                onPhase = onPhase,
                skipInitialValidatingPhase = true
            )
        }.onFailure {
            onPhase(HistoricalImportPhase.FAILED)
        }
    }

    suspend fun analyzeFromFile(
        file: File,
        onPhase: (HistoricalImportPhase) -> Unit = {}
    ): Result<HistoricalImportDryRunReport> = withContext(Dispatchers.IO) {
        runCatching {
            onPhase(HistoricalImportPhase.VALIDATING)
            if (!file.exists() || !file.isFile) {
                throw IllegalArgumentException("Arquivo não encontrado: ${file.name}")
            }
            if (file.length() > PortableSafV9ToV10Adapter.MAX_BACKUP_BYTES) {
                throw IllegalArgumentException(
                    "Arquivo excede o limite seguro de ${PortableSafV9ToV10Adapter.MAX_BACKUP_BYTES / (1024 * 1024)} MB."
                )
            }
            val rawJson = file.readText(Charsets.UTF_8)
            analyzeParsedInternal(
                rawJson = rawJson,
                sourceLabel = file.name,
                onPhase = onPhase,
                skipInitialValidatingPhase = true
            )
        }.onFailure {
            onPhase(HistoricalImportPhase.FAILED)
        }
    }

    suspend fun analyzeFromRawJson(
        rawJson: String,
        sourceLabel: String,
        onPhase: (HistoricalImportPhase) -> Unit = {}
    ): Result<HistoricalImportDryRunReport> = withContext(Dispatchers.IO) {
        runCatching {
            analyzeParsedInternal(
                rawJson = rawJson,
                sourceLabel = sourceLabel,
                onPhase = onPhase,
                skipInitialValidatingPhase = false
            )
        }.onFailure {
            onPhase(HistoricalImportPhase.FAILED)
        }
    }

    suspend fun importFromUri(
        uri: Uri,
        displayName: String,
        createSafetyBackup: Boolean = true,
        onPhase: (HistoricalImportPhase) -> Unit = {}
    ): Result<HistoricalImportCommitResult> = withContext(Dispatchers.IO) {
        runCatching {
            onPhase(HistoricalImportPhase.IMPORTING)
            val rawJson = readUtf8FromUriSafely(uri)
            executeImportInternal(
                rawJson = rawJson,
                sourceLabel = displayName.ifBlank { "backup_saf.json" },
                createSafetyBackup = createSafetyBackup,
                backupDirOverride = null,
                onPhase = onPhase,
                beforeTransactionCommitTestHook = null
            )
        }.onFailure {
            onPhase(HistoricalImportPhase.FAILED)
        }
    }

    suspend fun importFromFile(
        file: File,
        createSafetyBackup: Boolean = true,
        backupDirOverride: File? = null,
        onPhase: (HistoricalImportPhase) -> Unit = {}
    ): Result<HistoricalImportCommitResult> = withContext(Dispatchers.IO) {
        runCatching {
            onPhase(HistoricalImportPhase.IMPORTING)
            if (!file.exists() || !file.isFile) {
                throw IllegalArgumentException("Arquivo não encontrado: ${file.name}")
            }
            if (file.length() > PortableSafV9ToV10Adapter.MAX_BACKUP_BYTES) {
                throw IllegalArgumentException(
                    "Arquivo excede o limite seguro de ${PortableSafV9ToV10Adapter.MAX_BACKUP_BYTES / (1024 * 1024)} MB."
                )
            }
            val rawJson = file.readText(Charsets.UTF_8)
            executeImportInternal(
                rawJson = rawJson,
                sourceLabel = file.name,
                createSafetyBackup = createSafetyBackup,
                backupDirOverride = backupDirOverride,
                onPhase = onPhase,
                beforeTransactionCommitTestHook = null
            )
        }.onFailure {
            onPhase(HistoricalImportPhase.FAILED)
        }
    }

    suspend fun importFromRawJson(
        rawJson: String,
        sourceLabel: String,
        createSafetyBackup: Boolean = true,
        onPhase: (HistoricalImportPhase) -> Unit = {}
    ): Result<HistoricalImportCommitResult> = withContext(Dispatchers.IO) {
        runCatching {
            onPhase(HistoricalImportPhase.IMPORTING)
            executeImportInternal(
                rawJson = rawJson,
                sourceLabel = sourceLabel,
                createSafetyBackup = createSafetyBackup,
                backupDirOverride = null,
                onPhase = onPhase,
                beforeTransactionCommitTestHook = null
            )
        }.onFailure {
            onPhase(HistoricalImportPhase.FAILED)
        }
    }

    internal suspend fun importFromRawJsonForTesting(
        rawJson: String,
        sourceLabel: String,
        createSafetyBackup: Boolean = true,
        backupDirOverride: File? = null,
        beforeTransactionCommitTestHook: (() -> Unit)? = null,
        onPhase: (HistoricalImportPhase) -> Unit = {}
    ): Result<HistoricalImportCommitResult> = withContext(Dispatchers.IO) {
        runCatching {
            onPhase(HistoricalImportPhase.IMPORTING)
            executeImportInternal(
                rawJson = rawJson,
                sourceLabel = sourceLabel,
                createSafetyBackup = createSafetyBackup,
                backupDirOverride = backupDirOverride,
                onPhase = onPhase,
                beforeTransactionCommitTestHook = beforeTransactionCommitTestHook
            )
        }.onFailure {
            onPhase(HistoricalImportPhase.FAILED)
        }
    }

    private suspend fun analyzeParsedInternal(
        rawJson: String,
        sourceLabel: String,
        onPhase: (HistoricalImportPhase) -> Unit,
        skipInitialValidatingPhase: Boolean
    ): HistoricalImportDryRunReport {
        if (!skipInitialValidatingPhase) {
            onPhase(HistoricalImportPhase.VALIDATING)
        }
        onPhase(HistoricalImportPhase.CONVERTING)
        val bundle = PortableSafV9ToV10Adapter.parseAndConvert(rawJson).getOrThrow()

        onPhase(HistoricalImportPhase.PREPARING_IDENTITIES)
        val snapshot = loadExistingDbSnapshot()

        onPhase(HistoricalImportPhase.VERIFYING_RELATIONSHIPS)
        val report = HistoricalAdxReconciler.analyzeDryRun(
            sourceLabel = sourceLabel,
            bundle = bundle,
            db = snapshot
        )
        onPhase(HistoricalImportPhase.READY_FOR_CONFIRMATION)
        return report
    }

    private suspend fun executeImportInternal(
        rawJson: String,
        sourceLabel: String,
        createSafetyBackup: Boolean,
        backupDirOverride: File?,
        onPhase: (HistoricalImportPhase) -> Unit,
        beforeTransactionCommitTestHook: (() -> Unit)?
    ): HistoricalImportCommitResult {
        val bundle = PortableSafV9ToV10Adapter.parseAndConvert(rawJson).getOrThrow()
        val preSnapshot = loadExistingDbSnapshot()
        val preReport = HistoricalAdxReconciler.analyzeDryRun(sourceLabel, bundle, preSnapshot)
        if (!preReport.canConfirm) {
            throw IllegalStateException(
                "Importação bloqueada pelo Dry-Run: ${preReport.blockingReasons.first()}"
            )
        }

        // Backup binário de segurança antes de gravar quando já existe base populada em disco
        var safetyBackupPath: String? = null
        if (createSafetyBackup && (preSnapshot.hasTransactionalRecords || preSnapshot.hasActiveAdxSyncHistory)) {
            if (isFileBackedDatabase()) {
                val backupResult = PreMigrationDatabaseBackup.createConsistentBackup(
                    context = context,
                    database = database,
                    backupDirOverride = backupDirOverride
                )
                safetyBackupPath = backupResult.getOrElse { err ->
                    throw IllegalStateException(
                        "Falha ao gerar backup binário de segurança antes da importação histórica: ${err.message}",
                        err
                    )
                }.backupFile.absolutePath
            }
        }

        var insertedCount = 0
        var reusedExistingCount = 0
        var updatedSeedCount = 0
        var preservedSyncUuidsCount = 0
        var assignedNewSyncUuidsCount = 0
        var excludedLocalInsertedCount = 0
        val tollIdMapForPrefs = mutableMapOf<Long, Long>()
        val outOfWindowLinkedTollIds = mutableSetOf<Long>()

        BackupManager.beginRestoreOperation()
        try {
            database.withTransaction {
            val db = loadExistingDbSnapshot()
            val txReport = HistoricalAdxReconciler.analyzeDryRun(sourceLabel, bundle, db)
            if (!txReport.canConfirm) {
                throw IllegalStateException(
                    "Conflito detectado durante a transação de importação: ${txReport.blockingReasons.first()}"
                )
            }

            val usedUuids = db.collectAllUsedFinancialCoreUuids()

            fun resolveNewUuid(rawUuid: String?, rawStrategy: String?): Pair<String, String> {
                if (rawUuid != null) {
                    val clean = rawUuid.lowercase(Locale.US)
                    if (clean !in usedUuids) {
                        usedUuids.add(clean)
                        preservedSyncUuidsCount++
                        val strategy = SyncUuidStrategy.normalize(
                            rawStrategy,
                            SyncUuidStrategy.HISTORICAL_UNVERIFIED_ORIGIN
                        )
                        return clean to strategy
                    }
                    throw IllegalStateException("Colisão de syncUuid durante persistência: $clean")
                }
                val generated = SyncUuidGenerator.generateUniqueUuidV4(usedUuids)
                assignedNewSyncUuidsCount++
                return generated to SyncUuidStrategy.MIGRATION_ASSIGNED_V4
            }

            // 1. Veículo (id fixo = 1L)
            val vBackup = bundle.vehicle
            val vDb = db.vehicle
            val maxOdoFromEntries = maxOf(
                vBackup.currentOdometer,
                bundle.fuelEntries.maxOfOrNull { it.entity.odometer } ?: 0.0,
                bundle.maintenanceEntries.maxOfOrNull { it.entity.odometer } ?: 0.0,
                bundle.tripEntries.maxOfOrNull { it.entity.endOdometer ?: it.entity.startOdometer } ?: 0.0
            )
            if (vDb == null) {
                val (vUuid, vStrat) = resolveNewUuid(vBackup.rawSyncUuid, vBackup.rawSyncUuidStrategy)
                database.vehicleDao().insertOrUpdate(
                    VehicleEntity(
                        id = AppConstants.SINGLE_VEHICLE_ID,
                        brand = vBackup.brand,
                        model = vBackup.model,
                        year = vBackup.year,
                        plate = vBackup.plate,
                        vin = vBackup.vin,
                        fuelType = vBackup.fuelType,
                        tankCapacityLiters = vBackup.tankCapacityLiters,
                        initialOdometer = vBackup.initialOdometer,
                        currentOdometer = maxOdoFromEntries,
                        notes = vBackup.notes,
                        createdAt = vBackup.createdAt,
                        updatedAt = vBackup.updatedAt,
                        syncUuid = vUuid,
                        syncUuidStrategy = vStrat,
                        deletedAt = vBackup.deletedAt
                    )
                )
                insertedCount++
            } else {
                val isUntouchedSeed = !db.hasTransactionalRecords &&
                    !db.hasActiveAdxSyncHistory &&
                    vDb.plate.equals(AppConstants.DEFAULT_VEHICLE_PLATE, ignoreCase = true)
                val targetOdo = maxOf(vDb.currentOdometer, maxOdoFromEntries)
                if (isUntouchedSeed && !HistoricalAdxReconciler.isExactSameVehicle(vDb, vBackup)) {
                    val (chosenUuid, chosenStrat) = if (
                        vBackup.rawSyncUuid != null &&
                        !vDb.syncUuid.equals(vBackup.rawSyncUuid, ignoreCase = true) &&
                        vBackup.rawSyncUuid !in usedUuids
                    ) {
                        usedUuids.add(vBackup.rawSyncUuid)
                        vBackup.rawSyncUuid to SyncUuidStrategy.normalize(
                            vBackup.rawSyncUuidStrategy,
                            SyncUuidStrategy.HISTORICAL_UNVERIFIED_ORIGIN
                        )
                    } else {
                        vDb.syncUuid to vDb.syncUuidStrategy
                    }
                    preservedSyncUuidsCount++
                    database.vehicleDao().update(
                        vDb.copy(
                            brand = vBackup.brand,
                            model = vBackup.model,
                            year = vBackup.year,
                            plate = vBackup.plate,
                            vin = vBackup.vin,
                            fuelType = vBackup.fuelType,
                            tankCapacityLiters = vBackup.tankCapacityLiters,
                            initialOdometer = vBackup.initialOdometer,
                            currentOdometer = maxOdoFromEntries,
                            notes = vBackup.notes,
                            createdAt = minOf(vDb.createdAt, vBackup.createdAt),
                            updatedAt = maxOf(vDb.updatedAt, vBackup.updatedAt),
                            syncUuid = chosenUuid,
                            syncUuidStrategy = chosenStrat,
                            deletedAt = vBackup.deletedAt
                        )
                    )
                    updatedSeedCount++
                } else {
                    preservedSyncUuidsCount++
                    reusedExistingCount++
                    val needsFill = targetOdo > vDb.currentOdometer ||
                        (vDb.vin.isBlank() && vBackup.vin.isNotBlank()) ||
                        (vDb.notes.isBlank() && vBackup.notes.isNotBlank())
                    if (needsFill) {
                        database.vehicleDao().update(
                            vDb.copy(
                                vin = vDb.vin.ifBlank { vBackup.vin },
                                notes = vDb.notes.ifBlank { vBackup.notes },
                                currentOdometer = targetOdo,
                                updatedAt = maxOf(vDb.updatedAt, vBackup.updatedAt)
                            )
                        )
                    }
                }
            }

            // 2. km_rate_configs
            if (bundle.kmRateConfigs.isEmpty()) {
                if (db.kmRateConfigs.isEmpty()) {
                    val (uuid, strat) = resolveNewUuid(null, null)
                    val nowTs = vBackup.createdAt.takeIf { it > 0L } ?: bundle.sourceTimestamp
                    database.kmRateConfigDao().insert(
                        KmRateConfigEntity(
                            id = 0L,
                            vehicleId = AppConstants.SINGLE_VEHICLE_ID,
                            syncUuid = uuid,
                            syncUuidStrategy = strat,
                            ratePerKm = 0.99,
                            effectiveFrom = 0L,
                            effectiveTo = null,
                            notes = "Tarifa padrão histórica inicial (R$ 0,99/km)",
                            createdAt = nowTs,
                            updatedAt = nowTs,
                            deletedAt = null
                        )
                    )
                    insertedCount++
                }
            } else {
                val consumedKm = mutableSetOf<Long>()
                val kmByUuid = db.kmRateConfigs.associateBy { it.syncUuid.lowercase(Locale.US) }
                for (item in bundle.kmRateConfigs) {
                    val existing = item.rawSyncUuid?.let { kmByUuid[it] }
                        ?: db.kmRateConfigs.firstOrNull { ex ->
                            ex.id !in consumedKm && HistoricalAdxReconciler.sameKmRate(ex, item.entity)
                        }
                    if (existing != null) {
                        consumedKm.add(existing.id)
                        reusedExistingCount++
                        preservedSyncUuidsCount++
                    } else {
                        val (uuid, strat) = resolveNewUuid(item.rawSyncUuid, item.rawSyncUuidStrategy)
                        database.kmRateConfigDao().insert(
                            KmRateConfigEntity(
                                id = 0L,
                                vehicleId = AppConstants.SINGLE_VEHICLE_ID,
                                syncUuid = uuid,
                                syncUuidStrategy = strat,
                                ratePerKm = item.entity.ratePerKm,
                                effectiveFrom = item.entity.effectiveFrom,
                                effectiveTo = item.entity.effectiveTo,
                                notes = item.entity.notes,
                                createdAt = item.entity.createdAt,
                                updatedAt = item.entity.updatedAt,
                                deletedAt = item.entity.deletedAt
                            )
                        )
                        insertedCount++
                    }
                }
            }

            // 3. maintenance_plans
            val planIdMap = mutableMapOf<Long, Long>()
            val consumedPlans = mutableSetOf<Long>()
            val plansByUuid = db.maintenancePlans.associateBy { it.syncUuid.lowercase(Locale.US) }
            val plansByKey = db.maintenancePlans.associateBy { it.itemKey.trim() }
            val referencedExistingPlanIds = db.maintenanceEntries.mapNotNull { it.planId }.toSet()

            for (item in bundle.maintenancePlans) {
                val existing = item.rawSyncUuid?.let { plansByUuid[it] }
                    ?: plansByKey[item.entity.itemKey.trim()]
                val realPlanId: Long = if (existing != null && existing.id !in consumedPlans) {
                    consumedPlans.add(existing.id)
                    preservedSyncUuidsCount++
                    if (HistoricalAdxReconciler.samePlan(existing, item.entity)) {
                        reusedExistingCount++
                    } else if (HistoricalAdxReconciler.isUntouchedSeedPlan(existing, referencedExistingPlanIds)) {
                        val p = item.entity
                        database.maintenancePlanDao().update(
                            existing.copy(
                                name = p.name,
                                isCustom = p.isCustom,
                                criterion = p.criterion,
                                intervalKm = p.intervalKm,
                                intervalDays = p.intervalDays,
                                warningKmBefore = p.warningKmBefore,
                                warningDaysBefore = p.warningDaysBefore,
                                lastMaintenanceDate = p.lastMaintenanceDate,
                                lastMaintenanceKm = p.lastMaintenanceKm,
                                nextDueDate = p.nextDueDate,
                                nextDueKm = p.nextDueKm,
                                lastPaidValue = p.lastPaidValue,
                                notes = p.notes,
                                lastNotifiedAlertKey = p.lastNotifiedAlertKey,
                                createdAt = minOf(existing.createdAt, p.createdAt),
                                updatedAt = maxOf(existing.updatedAt, p.updatedAt),
                                deletedAt = p.deletedAt
                            )
                        )
                        updatedSeedCount++
                    } else {
                        throw IllegalStateException("Conflito em maintenance_plans '${item.entity.itemKey}'.")
                    }
                    existing.id
                } else {
                    val (uuid, strat) = resolveNewUuid(item.rawSyncUuid, item.rawSyncUuidStrategy)
                    val p = item.entity
                    val newId = database.maintenancePlanDao().insert(
                        MaintenancePlanEntity(
                            id = 0L,
                            vehicleId = AppConstants.SINGLE_VEHICLE_ID,
                            itemKey = p.itemKey,
                            name = p.name,
                            isCustom = p.isCustom,
                            criterion = p.criterion,
                            intervalKm = p.intervalKm,
                            intervalDays = p.intervalDays,
                            warningKmBefore = p.warningKmBefore,
                            warningDaysBefore = p.warningDaysBefore,
                            lastMaintenanceDate = p.lastMaintenanceDate,
                            lastMaintenanceKm = p.lastMaintenanceKm,
                            nextDueDate = p.nextDueDate,
                            nextDueKm = p.nextDueKm,
                            lastPaidValue = p.lastPaidValue,
                            notes = p.notes,
                            lastNotifiedAlertKey = p.lastNotifiedAlertKey,
                            createdAt = p.createdAt,
                            updatedAt = p.updatedAt,
                            syncUuid = uuid,
                            syncUuidStrategy = strat,
                            deletedAt = p.deletedAt
                        )
                    )
                    insertedCount++
                    newId
                }
                if (item.sourceLocalId > 0L) {
                    planIdMap[item.sourceLocalId] = realPlanId
                }
            }

            // 4. trip_entries (preserva purpose TRABALHO/PESSOAL e ratePerKm histórico)
            val tripIdMap = mutableMapOf<Long, Long>()
            val consumedTrips = mutableSetOf<Long>()
            val tripsByUuid = db.tripEntries.associateBy { it.syncUuid.lowercase(Locale.US) }

            for (item in bundle.tripEntries) {
                val existing = item.rawSyncUuid?.let { tripsByUuid[it] }
                    ?: db.tripEntries.firstOrNull { ex ->
                        ex.id !in consumedTrips && HistoricalAdxReconciler.sameTrip(ex, item.entity)
                    }
                val realTripId: Long = if (existing != null) {
                    consumedTrips.add(existing.id)
                    reusedExistingCount++
                    preservedSyncUuidsCount++
                    val incoming = item.entity
                    if (incoming.gpsDistanceKm != null || incoming.gpsMaxSpeedKmh != null ||
                        incoming.gpsMovingTimeMs != null || incoming.gpsStoppedTimeMs != null ||
                        incoming.odometerRecoveredDistanceKm != null || incoming.gpsLastFixTimestampMs != null ||
                        incoming.gpsLossDetectedAtMs != null || incoming.hasUnmeasuredGpsGap != null ||
                        incoming.distanceSource != null ||
                        incoming.fuelReferenceKmL != null || incoming.autonomyStartKm != null ||
                        incoming.autonomyEndKm != null || incoming.estimatedDrivingFuelLiters != null ||
                        incoming.idleTimeMs != null || incoming.estimatedIdleFuelLiters != null ||
                        incoming.estimatedTotalFuelLiters != null || incoming.fuelTypeAtStart != null ||
                        incoming.fuelEstimateMethod != null
                    ) {
                        database.tripDao().update(
                            existing.copy(
                                gpsDistanceKm = existing.gpsDistanceKm ?: incoming.gpsDistanceKm,
                                gpsMaxSpeedKmh = existing.gpsMaxSpeedKmh ?: incoming.gpsMaxSpeedKmh,
                                gpsMovingTimeMs = existing.gpsMovingTimeMs ?: incoming.gpsMovingTimeMs,
                                gpsStoppedTimeMs = existing.gpsStoppedTimeMs ?: incoming.gpsStoppedTimeMs,
                                odometerRecoveredDistanceKm = existing.odometerRecoveredDistanceKm ?: incoming.odometerRecoveredDistanceKm,
                                gpsLastFixTimestampMs = existing.gpsLastFixTimestampMs ?: incoming.gpsLastFixTimestampMs,
                                gpsLossDetectedAtMs = existing.gpsLossDetectedAtMs ?: incoming.gpsLossDetectedAtMs,
                                hasUnmeasuredGpsGap = existing.hasUnmeasuredGpsGap ?: incoming.hasUnmeasuredGpsGap,
                                distanceSource = existing.distanceSource ?: incoming.distanceSource,
                                fuelReferenceKmL = existing.fuelReferenceKmL ?: incoming.fuelReferenceKmL,
                                autonomyStartKm = existing.autonomyStartKm ?: incoming.autonomyStartKm,
                                autonomyEndKm = existing.autonomyEndKm ?: incoming.autonomyEndKm,
                                estimatedDrivingFuelLiters = existing.estimatedDrivingFuelLiters ?: incoming.estimatedDrivingFuelLiters,
                                idleTimeMs = existing.idleTimeMs ?: incoming.idleTimeMs,
                                estimatedIdleFuelLiters = existing.estimatedIdleFuelLiters ?: incoming.estimatedIdleFuelLiters,
                                estimatedTotalFuelLiters = existing.estimatedTotalFuelLiters ?: incoming.estimatedTotalFuelLiters,
                                fuelTypeAtStart = existing.fuelTypeAtStart ?: incoming.fuelTypeAtStart,
                                fuelEstimateMethod = existing.fuelEstimateMethod ?: incoming.fuelEstimateMethod,
                                updatedAt = maxOf(existing.updatedAt, incoming.updatedAt)
                            )
                        )
                    }
                    existing.id
                } else {
                    val (uuid, strat) = resolveNewUuid(item.rawSyncUuid, item.rawSyncUuidStrategy)
                    val t = item.entity
                    val newId = database.tripDao().insert(
                        TripEntryEntity(
                            id = 0L,
                            vehicleId = AppConstants.SINGLE_VEHICLE_ID,
                            startTimestamp = t.startTimestamp,
                            endTimestamp = t.endTimestamp,
                            origin = t.origin,
                            destination = t.destination,
                            startOdometer = t.startOdometer,
                            endOdometer = t.endOdometer,
                            purpose = t.purpose,
                            ratePerKm = t.ratePerKm,
                            tollCost = t.tollCostLegacy,
                            isResidence = t.isResidence,
                            notes = t.notes,
                            syncUuid = uuid,
                            syncUuidStrategy = strat,
                            createdAt = t.createdAt,
                            updatedAt = t.updatedAt,
                            deletedAt = t.deletedAt,
                            gpsDistanceKm = t.gpsDistanceKm,
                            gpsMaxSpeedKmh = t.gpsMaxSpeedKmh,
                            gpsMovingTimeMs = t.gpsMovingTimeMs,
                            gpsStoppedTimeMs = t.gpsStoppedTimeMs,
                            odometerRecoveredDistanceKm = t.odometerRecoveredDistanceKm,
                            gpsLastFixTimestampMs = t.gpsLastFixTimestampMs,
                            gpsLossDetectedAtMs = t.gpsLossDetectedAtMs,
                            hasUnmeasuredGpsGap = t.hasUnmeasuredGpsGap,
                            distanceSource = t.distanceSource,
                            fuelReferenceKmL = t.fuelReferenceKmL,
                            autonomyStartKm = t.autonomyStartKm,
                            autonomyEndKm = t.autonomyEndKm,
                            estimatedDrivingFuelLiters = t.estimatedDrivingFuelLiters,
                            idleTimeMs = t.idleTimeMs,
                            estimatedIdleFuelLiters = t.estimatedIdleFuelLiters,
                            estimatedTotalFuelLiters = t.estimatedTotalFuelLiters,
                            fuelTypeAtStart = t.fuelTypeAtStart,
                            fuelEstimateMethod = t.fuelEstimateMethod
                        )
                    )
                    insertedCount++
                    newId
                }
                if (item.sourceLocalId > 0L) {
                    tripIdMap[item.sourceLocalId] = realTripId
                }
            }

            // 5. maintenance_entries
            val maintIdMap = mutableMapOf<Long, Long>()
            val consumedMaint = mutableSetOf<Long>()
            val maintByUuid = db.maintenanceEntries.associateBy { it.syncUuid.lowercase(Locale.US) }

            for (item in bundle.maintenanceEntries) {
                val resolvedPlanId = item.refPlanId?.let { planIdMap[it] }
                val existing = item.rawSyncUuid?.let { maintByUuid[it] }
                    ?: db.maintenanceEntries.firstOrNull { ex ->
                        ex.id !in consumedMaint &&
                            HistoricalAdxReconciler.sameMaintenance(ex, item.entity, resolvedPlanId)
                    }
                val realMaintId: Long = if (existing != null) {
                    consumedMaint.add(existing.id)
                    reusedExistingCount++
                    preservedSyncUuidsCount++
                    existing.id
                } else {
                    val (uuid, strat) = resolveNewUuid(item.rawSyncUuid, item.rawSyncUuidStrategy)
                    val m = item.entity
                    val newId = database.maintenanceDao().insert(
                        MaintenanceEntryEntity(
                            id = 0L,
                            vehicleId = AppConstants.SINGLE_VEHICLE_ID,
                            timestamp = m.timestamp,
                            odometer = m.odometer,
                            title = m.title,
                            serviceType = m.serviceType,
                            workshop = m.workshop,
                            cost = m.cost,
                            nextDueKm = m.nextDueKm,
                            nextDueDate = m.nextDueDate,
                            isCompleted = m.isCompleted,
                            notes = m.notes,
                            planId = resolvedPlanId,
                            planItemKey = m.planItemKey,
                            isCorrective = m.isCorrective,
                            syncUuid = uuid,
                            syncUuidStrategy = strat,
                            expenseScope = m.expenseScope,
                            updatedAt = m.updatedAt,
                            deletedAt = m.deletedAt
                        )
                    )
                    insertedCount++
                    newId
                }
                if (item.sourceLocalId > 0L) {
                    maintIdMap[item.sourceLocalId] = realMaintId
                }
            }

            // 6. financial_entries (preserva linkedMaintenanceId espelho sem duplicidade)
            val consumedFin = mutableSetOf<Long>()
            val finByUuid = db.financialEntries.associateBy { it.syncUuid.lowercase(Locale.US) }
            for (item in bundle.financialEntries) {
                val resolvedLinkedMaintId = item.refLinkedMaintenanceId?.let { maintIdMap[it] }
                val existing = item.rawSyncUuid?.let { finByUuid[it] }
                    ?: db.financialEntries.firstOrNull { ex ->
                        ex.id !in consumedFin &&
                            HistoricalAdxReconciler.sameFinancial(ex, item.entity, resolvedLinkedMaintId)
                    }
                if (existing != null) {
                    consumedFin.add(existing.id)
                    reusedExistingCount++
                    preservedSyncUuidsCount++
                } else {
                    val (uuid, strat) = resolveNewUuid(item.rawSyncUuid, item.rawSyncUuidStrategy)
                    val f = item.entity
                    database.financialDao().insert(
                        FinancialEntryEntity(
                            id = 0L,
                            vehicleId = AppConstants.SINGLE_VEHICLE_ID,
                            timestamp = f.timestamp,
                            category = f.category,
                            description = f.description,
                            amount = f.amount,
                            isPaid = f.isPaid,
                            dueDate = f.dueDate,
                            notes = f.notes,
                            linkedMaintenanceId = resolvedLinkedMaintId,
                            syncUuid = uuid,
                            syncUuidStrategy = strat,
                            expenseScope = f.expenseScope,
                            updatedAt = f.updatedAt,
                            deletedAt = f.deletedAt
                        )
                    )
                    insertedCount++
                }
            }

            // 7. fuel_entries
            val consumedFuel = mutableSetOf<Long>()
            val fuelByUuid = db.fuelEntries.associateBy { it.syncUuid.lowercase(Locale.US) }
            for (item in bundle.fuelEntries) {
                val existing = item.rawSyncUuid?.let { fuelByUuid[it] }
                    ?: db.fuelEntries.firstOrNull { ex ->
                        ex.id !in consumedFuel && HistoricalAdxReconciler.sameFuel(ex, item.entity)
                    }
                if (existing != null) {
                    consumedFuel.add(existing.id)
                    reusedExistingCount++
                    preservedSyncUuidsCount++
                } else {
                    val (uuid, strat) = resolveNewUuid(item.rawSyncUuid, item.rawSyncUuidStrategy)
                    val f = item.entity
                    database.fuelDao().insert(
                        FuelEntryEntity(
                            id = 0L,
                            vehicleId = AppConstants.SINGLE_VEHICLE_ID,
                            timestamp = f.timestamp,
                            odometer = f.odometer,
                            liters = f.liters,
                            pricePerLiter = f.pricePerLiter,
                            totalPrice = f.totalPrice,
                            fuelType = f.fuelType,
                            gasStation = f.gasStation,
                            isFullTank = f.isFullTank,
                            notes = f.notes,
                            syncUuid = uuid,
                            syncUuidStrategy = strat,
                            expenseScope = f.expenseScope,
                            updatedAt = f.updatedAt,
                            deletedAt = f.deletedAt
                        )
                    )
                    insertedCount++
                }
            }

            // 8. toll_import_batches
            val batchIdMap = mutableMapOf<Long, Long>()
            val consumedBatches = mutableSetOf<Long>()
            val batchesByUuid = db.tollBatches.associateBy { it.syncUuid.lowercase(Locale.US) }
            val batchesByCode = db.tollBatches.associateBy { it.batchCode.trim() }

            for (item in bundle.tollBatches) {
                val existing = item.rawSyncUuid?.let { batchesByUuid[it] }
                    ?: batchesByCode[item.entity.batchCode.trim()]
                val realBatchId: Long = if (existing != null && existing.id !in consumedBatches) {
                    consumedBatches.add(existing.id)
                    reusedExistingCount++
                    preservedSyncUuidsCount++
                    existing.id
                } else {
                    val (uuid, strat) = resolveNewUuid(item.rawSyncUuid, item.rawSyncUuidStrategy)
                    val b = item.entity
                    val newId = database.tollDao().insertBatch(
                        TollImportBatchEntity(
                            id = 0L,
                            vehicleId = AppConstants.SINGLE_VEHICLE_ID,
                            batchCode = b.batchCode,
                            sourceFileName = b.sourceFileName,
                            sourceFileSha256 = b.sourceFileSha256,
                            storedPdfPath = b.storedPdfPath,
                            weekStartMs = b.weekStartMs,
                            weekEndMs = b.weekEndMs,
                            weekLabel = b.weekLabel,
                            pageCount = b.pageCount,
                            importedAt = b.importedAt,
                            notes = b.notes,
                            reportedTotalAmount = b.reportedTotalAmount,
                            reportedTotalLabel = b.reportedTotalLabel,
                            unparsedLinesCount = b.unparsedLinesCount,
                            duplicateWarningsCount = b.duplicateWarningsCount,
                            importIssueNotes = b.importIssueNotes,
                            syncUuid = uuid,
                            syncUuidStrategy = strat,
                            updatedAt = b.updatedAt,
                            deletedAt = b.deletedAt
                        )
                    )
                    insertedCount++
                    newId
                }
                if (item.sourceLocalId > 0L) {
                    batchIdMap[item.sourceLocalId] = realBatchId
                }
            }

            // 9. toll_entries (dedupKey NÃO único + associationStatus exato)
            val tollIdMap = mutableMapOf<Long, Long>()
            val consumedTolls = mutableSetOf<Long>()
            val tollsByUuid = db.tollEntries.associateBy { it.syncUuid.lowercase(Locale.US) }
            val allTripsByIdAfterCommit = database.tripDao().getAllListSync().associateBy { it.id }

            for (item in bundle.tollEntries) {
                val resolvedBatchId = item.refBatchId?.let { batchIdMap[it] }
                val resolvedTripId = item.refTripId?.let { tripIdMap[it] }
                val existing = item.rawSyncUuid?.let { tollsByUuid[it] }
                    ?: db.tollEntries.firstOrNull { ex ->
                        ex.id !in consumedTolls &&
                            HistoricalAdxReconciler.sameTollEntry(ex, item.entity, resolvedBatchId, resolvedTripId)
                    }
                val realTollId: Long = if (existing != null) {
                    consumedTolls.add(existing.id)
                    reusedExistingCount++
                    preservedSyncUuidsCount++
                    existing.id
                } else {
                    val (uuid, strat) = resolveNewUuid(item.rawSyncUuid, item.rawSyncUuidStrategy)
                    val t = item.entity
                    val dedupKey = t.rawDedupKey.ifBlank {
                        TollDedupKeyGenerator.buildDedupKey(
                            vehicleId = AppConstants.SINGLE_VEHICLE_ID,
                            entryOrigin = t.entryOrigin,
                            dateText = t.dateText,
                            timeText = t.timeText,
                            concessionaire = t.concessionaire,
                            highway = t.highway,
                            amount = t.amount
                        )
                    }
                    val associationStatus = if (resolvedTripId != null) {
                        TollAssociationStatus.ASSOCIATED
                    } else {
                        t.rawAssociationStatus?.let { TollAssociationStatus.normalize(it) }
                            ?: TollAssociationStatus.UNASSOCIATED
                    }
                    val newId = database.tollDao().insertEntry(
                        TollEntryEntity(
                            id = 0L,
                            vehicleId = AppConstants.SINGLE_VEHICLE_ID,
                            batchId = resolvedBatchId,
                            batchCode = t.batchCode,
                            sourcePdfName = t.sourcePdfName,
                            passageTimestamp = t.passageTimestamp,
                            dateText = t.dateText,
                            timeText = t.timeText,
                            concessionaire = t.concessionaire,
                            highway = t.highway,
                            municipality = t.municipality,
                            amount = t.amount,
                            isPaid = t.isPaid,
                            isReimbursable = t.isReimbursable,
                            isReimbursed = t.isReimbursed,
                            reimbursedAt = t.reimbursedAt,
                            tripId = resolvedTripId,
                            createdAt = t.createdAt,
                            updatedAt = t.updatedAt,
                            plaza = t.plaza,
                            paymentMethod = t.paymentMethod,
                            entryOrigin = t.entryOrigin,
                            syncUuid = uuid,
                            syncUuidStrategy = strat,
                            dedupKey = dedupKey,
                            associationStatus = associationStatus,
                            deletedAt = t.deletedAt
                        )
                    )
                    insertedCount++
                    newId
                }
                if (resolvedTripId != null) {
                    val linkedTrip = allTripsByIdAfterCommit[resolvedTripId]
                    val inTripWindow = linkedTrip?.endTimestamp != null &&
                        item.entity.passageTimestamp in linkedTrip.startTimestamp..linkedTrip.endTimestamp
                    if (!inTripWindow) {
                        outOfWindowLinkedTollIds.add(realTollId)
                    }
                }
                if (item.sourceLocalId > 0L) {
                    tollIdMap[item.sourceLocalId] = realTollId
                    tollIdMapForPrefs[item.sourceLocalId] = realTollId
                }
            }

            // 10. toll_reimbursement_history (auditoria histórica, nunca pagamento sintético)
            val consumedHistory = mutableSetOf<Long>()
            val historyByUuid = db.tollHistory.associateBy { it.syncUuid.lowercase(Locale.US) }

            for (item in bundle.tollReimbursementHistory) {
                val resolvedBatchId = item.refBatchId?.let { batchIdMap[it] }
                val resolvedTollId = item.refTollEntryId?.let { tollIdMap[it] }
                    ?: throw IllegalStateException(
                        "toll_reimbursement_history(id=${item.sourceLocalId}) sem tollEntryId resolvido."
                    )
                val existing = item.rawSyncUuid?.let { historyByUuid[it] }
                    ?: db.tollHistory.firstOrNull { ex ->
                        ex.id !in consumedHistory &&
                            HistoricalAdxReconciler.sameTollHistory(ex, item.entity, resolvedBatchId, resolvedTollId)
                    }
                if (existing != null) {
                    consumedHistory.add(existing.id)
                    reusedExistingCount++
                    preservedSyncUuidsCount++
                } else {
                    val (uuid, strat) = resolveNewUuid(item.rawSyncUuid, item.rawSyncUuidStrategy)
                    val h = item.entity
                    database.tollDao().insertReimbursementHistory(
                        TollReimbursementHistoryEntity(
                            id = 0L,
                            vehicleId = AppConstants.SINGLE_VEHICLE_ID,
                            batchId = resolvedBatchId,
                            tollEntryId = resolvedTollId,
                            batchCode = h.batchCode,
                            sourcePdfName = h.sourcePdfName,
                            passageDateText = h.passageDateText,
                            passageTimeText = h.passageTimeText,
                            concessionaire = h.concessionaire,
                            amount = h.amount,
                            previousReimbursed = h.previousReimbursed,
                            newReimbursed = h.newReimbursed,
                            operationType = h.operationType,
                            changedAt = h.changedAt,
                            syncUuid = uuid,
                            syncUuidStrategy = strat,
                            updatedAt = h.updatedAt,
                            deletedAt = h.deletedAt
                        )
                    )
                    insertedCount++
                }
            }

            // 11. revenue_entries (preserva PENDENTE e receivedAmount legado sem fabricar revenue_payments)
            val revIdMap = mutableMapOf<Long, Long>()
            val consumedRevs = mutableSetOf<Long>()
            val revsByUuid = db.revenueEntries.associateBy { it.syncUuid.lowercase(Locale.US) }

            for (item in bundle.revenueEntries) {
                val resolvedTripId = item.refTripId?.let { tripIdMap[it] }
                val existing = item.rawSyncUuid?.let { revsByUuid[it] }
                    ?: db.revenueEntries.firstOrNull { ex ->
                        ex.id !in consumedRevs &&
                            HistoricalAdxReconciler.sameRevenue(ex, item.entity, resolvedTripId)
                    }
                val realRevId: Long = if (existing != null) {
                    consumedRevs.add(existing.id)
                    reusedExistingCount++
                    preservedSyncUuidsCount++
                    existing.id
                } else {
                    val (uuid, strat) = resolveNewUuid(item.rawSyncUuid, item.rawSyncUuidStrategy)
                    val r = item.entity
                    val newId = database.revenueDao().insertRevenue(
                        RevenueEntryEntity(
                            id = 0L,
                            vehicleId = AppConstants.SINGLE_VEHICLE_ID,
                            category = r.category,
                            description = r.description,
                            totalAmount = r.totalAmount,
                            receivedAmount = r.receivedAmount,
                            status = r.status,
                            referenceDate = r.referenceDate,
                            payer = r.payer,
                            notes = r.notes,
                            tripId = resolvedTripId,
                            createdAt = r.createdAt,
                            updatedAt = r.updatedAt,
                            syncUuid = uuid,
                            syncUuidStrategy = strat,
                            requestedAt = r.requestedAt,
                            requestedAmount = r.requestedAmount,
                            requestBatchCode = r.requestBatchCode,
                            deletedAt = r.deletedAt
                        )
                    )
                    insertedCount++
                    newId
                }
                if (item.sourceLocalId > 0L) {
                    revIdMap[item.sourceLocalId] = realRevId
                }
            }

            // 12. revenue_payments (somente linhas reais existentes no backup)
            val consumedPays = mutableSetOf<Long>()
            val paysByUuid = db.revenuePayments.associateBy { it.syncUuid.lowercase(Locale.US) }
            for (item in bundle.revenuePayments) {
                val resolvedRevId = item.refRevenueId?.let { revIdMap[it] }
                    ?: throw IllegalStateException(
                        "revenue_payments(id=${item.sourceLocalId}) sem revenueId resolvido."
                    )
                val existing = item.rawSyncUuid?.let { paysByUuid[it] }
                    ?: db.revenuePayments.firstOrNull { ex ->
                        ex.id !in consumedPays &&
                            HistoricalAdxReconciler.sameRevenuePayment(ex, item.entity, resolvedRevId)
                    }
                if (existing != null) {
                    consumedPays.add(existing.id)
                    reusedExistingCount++
                    preservedSyncUuidsCount++
                } else {
                    val (uuid, strat) = resolveNewUuid(item.rawSyncUuid, item.rawSyncUuidStrategy)
                    val p = item.entity
                    database.revenueDao().insertPayment(
                        RevenuePaymentEntity(
                            id = 0L,
                            revenueId = resolvedRevId,
                            amount = p.amount,
                            paymentDate = p.paymentDate,
                            notes = p.notes,
                            syncUuid = uuid,
                            syncUuidStrategy = strat,
                            createdAt = p.createdAt,
                            updatedAt = p.updatedAt,
                            deletedAt = p.deletedAt
                        )
                    )
                    insertedCount++
                }
            }

            // 13. Tabelas exclusivamente locais (fora do transporte ADX 1.0)
            val consumedMeasurements = mutableSetOf<Long>()
            for (item in bundle.measurementEntries) {
                val existing = db.measurementEntries.firstOrNull { ex ->
                    ex.id !in consumedMeasurements && HistoricalAdxReconciler.sameMeasurement(ex, item.entity)
                }
                if (existing != null) {
                    consumedMeasurements.add(existing.id)
                } else {
                    val m = item.entity
                    database.measurementDao().insert(
                        MeasurementEntity(
                            id = 0L,
                            vehicleId = AppConstants.SINGLE_VEHICLE_ID,
                            timestamp = m.timestamp,
                            odometer = m.odometer,
                            measurementType = m.measurementType,
                            componentId = m.componentId,
                            value = m.value,
                            unit = m.unit,
                            status = m.status,
                            notes = m.notes
                        )
                    )
                    excludedLocalInsertedCount++
                }
            }

            val alertsByKey = db.alertRecords.associateBy { it.alertKey.trim() }
            for (item in bundle.alertRecords) {
                val existing = alertsByKey[item.entity.alertKey.trim()]
                if (existing == null) {
                    val a = item.entity
                    database.alertDao().insert(
                        AlertRecordEntity(
                            id = 0L,
                            vehicleId = AppConstants.SINGLE_VEHICLE_ID,
                            alertKey = a.alertKey,
                            category = a.category,
                            severity = a.severity,
                            title = a.title,
                            description = a.description,
                            recommendation = a.recommendation,
                            isResolved = a.isResolved,
                            createdAt = a.createdAt,
                            resolvedAt = a.resolvedAt,
                            lastNotifiedAt = a.lastNotifiedAt
                        )
                    )
                    excludedLocalInsertedCount++
                }
            }

            // Hook exclusivamente para testes de rollback transacional
            beforeTransactionCommitTestHook?.invoke()
        }

            // Mescla preferências de forma não-destrutiva apenas após commit bem-sucedido no Room
            mergePreferencesSafely(bundle.preferences, tollIdMapForPrefs, outOfWindowLinkedTollIds)

            // Reconcilia calibrações locais das 9 barras via syncUuid sem sobrescrever o histórico local
            reconcileExistingLocalBarCalibrationsSafely()
        } finally {
            BackupManager.endRestoreOperation()
        }

        val finalSnapshot = AdxFinancialMapper.loadSnapshot(database)
        val totalActiveFinancialCore = finalSnapshot.vehicles.size +
            finalSnapshot.kmRateConfigs.size +
            finalSnapshot.maintenancePlans.size +
            finalSnapshot.tripEntries.size +
            finalSnapshot.maintenanceEntries.size +
            finalSnapshot.financialEntries.size +
            finalSnapshot.fuelEntries.size +
            finalSnapshot.tollBatches.size +
            finalSnapshot.tollEntries.size +
            finalSnapshot.tollReimbursementHistory.size +
            finalSnapshot.revenueEntries.size +
            finalSnapshot.revenuePayments.size

        onPhase(HistoricalImportPhase.COMPLETED)

        return HistoricalImportCommitResult(
            sourceLabel = sourceLabel,
            sourceSchemaVersion = bundle.sourceSchemaVersion,
            insertedCount = insertedCount,
            reusedExistingCount = reusedExistingCount,
            updatedSeedCount = updatedSeedCount,
            preservedSyncUuidsCount = preservedSyncUuidsCount,
            assignedNewSyncUuidsCount = assignedNewSyncUuidsCount,
            associatedLinksCount = HistoricalAdxReconciler.countResolvedBackupRelationships(bundle),
            excludedLocalInsertedCount = excludedLocalInsertedCount,
            totalActiveFinancialCoreInDb = totalActiveFinancialCore,
            safetyBackupPath = safetyBackupPath,
            completedAtMillis = System.currentTimeMillis()
        )
    }

    private suspend fun mergePreferencesSafely(
        prefs: HistoricalPreferencesData?,
        tollIdMap: Map<Long, Long>,
        extraManualTollIds: Set<Long> = emptySet()
    ) {
        if (prefs != null) {
            val existingHome = preferencesManager.homeAddress.first()
            val existingClosed = preferencesManager.closedDays.first()
            val targetHome = if (existingHome.isBlank()) prefs.homeAddress else existingHome
            val mergedClosed = (existingClosed + prefs.closedDays)
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .toSet()

            if (targetHome != existingHome || mergedClosed != existingClosed) {
                preferencesManager.restoreTripPreferences(targetHome, mergedClosed)
            }

            if (prefs.manualTollIds.isNotEmpty() || extraManualTollIds.isNotEmpty()) {
                val remappedTolls = prefs.manualTollIds.mapNotNull { tollIdMap[it] }.toSet() + extraManualTollIds
                if (remappedTolls.isNotEmpty()) {
                    val existingManual = preferencesManager.getManuallyAssignedTollIdsSync()
                    val mergedManual = existingManual + remappedTolls
                    if (mergedManual != existingManual) {
                        preferencesManager.restoreManualTollAssignments(mergedManual)
                    }
                }
            }

            if (prefs.telemetryLimitsJson != null) {
                val existingLimits = preferencesManager.telemetryLimits.first()
                if (existingLimits.isEmpty()) {
                    val parsed = preferencesManager.parseLimitsFromJsonObject(prefs.telemetryLimitsJson)
                    if (parsed.isNotEmpty()) {
                        preferencesManager.saveAllLimits(parsed)
                    }
                }
            }
        } else if (extraManualTollIds.isNotEmpty()) {
            val existingManual = preferencesManager.getManuallyAssignedTollIdsSync()
            val mergedManual = existingManual + extraManualTollIds
            if (mergedManual != existingManual) {
                preferencesManager.restoreManualTollAssignments(mergedManual)
            }
        }
    }

    /**
     * Reconcilia exclusivamente vínculos de calibrações locais já existentes contra o Room
     * após a importação histórica (que pode gerar novos IDs locais em `fuel_entries`),
     * utilizando `syncUuid` como identidade estável e sem jamais sobrescrever o histórico local
     * nem incluir calibrações no contrato ADX 1.0.
     */
    private suspend fun reconcileExistingLocalBarCalibrationsSafely() {
        val existingLocal = runCatching {
            preferencesManager.barAutonomySimulations.first()
        }.getOrDefault(emptyList())
        if (existingLocal.isEmpty()) return

        val currentFuelEntries = database.fuelDao().getAllEntriesListSync()
        val currentVehicle = database.vehicleDao().getVehicle()
        val reconciled = BarAutonomyCalibrationEngine.reconcileAutoAssociations(
            savedRecords = existingLocal,
            fuelEntries = currentFuelEntries,
            currentTankCapacityLiters = currentVehicle?.tankCapacityLiters
        )
        if (reconciled.updatedRecords != existingLocal) {
            preferencesManager.saveBarAutonomySimulations(reconciled.updatedRecords)
        }
    }

    private suspend fun loadExistingDbSnapshot(): ExistingDbSnapshot {
        val cursorState = database.adxDao().getCursorState()
        val hasSyncHistory = (cursorState?.lastConfirmedChangeSeq ?: 0L) > 0L ||
            (cursorState?.lastExportedChangeSeq ?: 0L) > 0L ||
            database.adxDao().getAllPackagesSync().isNotEmpty() ||
            database.adxDao().getAllOutboxItemsSync().isNotEmpty()

        return ExistingDbSnapshot(
            vehicle = database.vehicleDao().getVehicle(),
            kmRateConfigs = database.kmRateConfigDao().getAllListSync(),
            maintenancePlans = database.maintenancePlanDao().getAllListSync(),
            tripEntries = database.tripDao().getAllListSync(),
            maintenanceEntries = database.maintenanceDao().getAllListSync(),
            financialEntries = database.financialDao().getAllListSync(),
            fuelEntries = database.fuelDao().getAllEntriesListSync(),
            tollBatches = database.tollDao().getAllBatchesListSync(),
            tollEntries = database.tollDao().getAllEntriesListSync(),
            tollHistory = database.tollDao().getAllReimbursementHistoryListSync(),
            revenueEntries = database.revenueDao().getAllRevenuesListSync(),
            revenuePayments = database.revenueDao().getAllPaymentsSync(),
            measurementEntries = database.measurementDao().getAllListSync(),
            alertRecords = database.alertDao().getAllListSync(),
            hasActiveAdxSyncHistory = hasSyncHistory
        )
    }

    private fun readUtf8FromUriSafely(uri: Uri): String {
        val maxBytes = PortableSafV9ToV10Adapter.MAX_BACKUP_BYTES
        context.contentResolver.openInputStream(uri)?.use { stream ->
            val buffer = ByteArray(64 * 1024)
            val baos = ByteArrayOutputStream(64 * 1024)
            var total = 0
            while (true) {
                val read = stream.read(buffer)
                if (read < 0) break
                if (read == 0) continue
                total += read
                if (total > maxBytes) {
                    throw IllegalArgumentException(
                        "Arquivo excede o limite seguro de ${maxBytes / (1024 * 1024)} MB."
                    )
                }
                baos.write(buffer, 0, read)
            }
            return baos.toByteArray().toString(Charsets.UTF_8)
        } ?: throw IllegalArgumentException("Não foi possível abrir o arquivo selecionado pelo Android SAF.")
    }

    private fun isFileBackedDatabase(): Boolean {
        val dbName = database.openHelper.databaseName ?: return false
        if (dbName.isBlank()) return false
        val path = runCatching { database.openHelper.writableDatabase.path }.getOrNull() ?: return false
        return path != ":memory:" && File(path).exists()
    }
}
