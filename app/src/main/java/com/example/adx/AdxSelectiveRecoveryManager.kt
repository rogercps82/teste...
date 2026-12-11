package com.example.adx

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import com.example.backup.BackupManager
import com.example.database.AutovexDatabase
import com.example.database.SyncUuidStrategy
import com.example.database.TollAssociationStatus
import com.example.database.TollDedupKeyGenerator
import com.example.database.entity.KmRateConfigEntity
import com.example.database.entity.RevenueEntryEntity
import com.example.database.entity.TollEntryEntity
import com.example.database.entity.TollImportBatchEntity
import com.example.database.entity.TripEntryEntity
import com.example.database.entity.VehicleEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.Locale
import java.util.TreeMap
import java.util.zip.ZipInputStream
import kotlin.math.abs
import kotlin.math.roundToLong

private data class ParsedAuthorizedTrip(
    val syncUuid: String,
    val syncUuidStrategy: String,
    val vehicleUuid: String,
    val kmRateConfigUuid: String?,
    val startTimestamp: Long,
    val endTimestamp: Long?,
    val origin: String,
    val destination: String,
    val startOdometer: Double,
    val endOdometer: Double?,
    val purpose: String,
    val ratePerKm: Double,
    val isResidence: Boolean,
    val notes: String,
    val createdAt: Long,
    val updatedAt: Long,
    val deletedAt: Long?,
    val gpsDistanceKm: Double?,
    val gpsMaxSpeedKmh: Double?,
    val gpsMovingTimeMs: Long?,
    val gpsStoppedTimeMs: Long?,
    val odometerRecoveredDistanceKm: Double?,
    val gpsLastFixTimestampMs: Long?,
    val gpsLossDetectedAtMs: Long?,
    val hasUnmeasuredGpsGap: Boolean?,
    val distanceSource: String?,
    val fuelReferenceKmL: Double?,
    val autonomyStartKm: Double?,
    val autonomyEndKm: Double?,
    val estimatedDrivingFuelLiters: Double?,
    val idleTimeMs: Long?,
    val estimatedIdleFuelLiters: Double?,
    val estimatedTotalFuelLiters: Double?,
    val fuelTypeAtStart: String?,
    val fuelEstimateMethod: String?
)

private data class ParsedAuthorizedToll(
    val syncUuid: String,
    val syncUuidStrategy: String,
    val vehicleUuid: String,
    val batchUuid: String,
    val tripUuid: String,
    val batchCode: String,
    val sourcePdfName: String,
    val passageTimestamp: Long,
    val dateText: String,
    val timeText: String,
    val concessionaire: String,
    val highway: String,
    val municipality: String,
    val plaza: String,
    val paymentMethod: String,
    val entryOrigin: String,
    val amount: Double,
    val isPaid: Boolean,
    val isReimbursable: Boolean,
    val isReimbursed: Boolean,
    val reimbursedAt: Long?,
    val dedupKey: String,
    val associationStatus: String,
    val createdAt: Long,
    val updatedAt: Long,
    val deletedAt: Long?
)

private data class ParsedAuthorizedRevenue(
    val syncUuid: String,
    val syncUuidStrategy: String,
    val vehicleUuid: String,
    val tripUuid: String,
    val category: String,
    val description: String,
    val totalAmount: Double,
    val receivedAmount: Double,
    val status: String,
    val referenceDate: Long,
    val payer: String,
    val notes: String,
    val requestedAt: Long?,
    val requestedAmount: Double?,
    val requestBatchCode: String?,
    val createdAt: Long,
    val updatedAt: Long,
    val deletedAt: Long?
)

private data class ParsedPackageBatchMeta(
    val syncUuid: String,
    val batchCode: String,
    val sourceFileSha256: String
)

private data class ParsedPackageKmRateMeta(
    val syncUuid: String,
    val ratePerKm: Double,
    val effectiveFrom: Long,
    val effectiveTo: Long?
)

private data class ParsedSelectiveAdxBundle(
    val metadata: SelectivePackageMetadata,
    val packageBatchMeta: ParsedPackageBatchMeta?,
    val packageKmRateMeta: ParsedPackageKmRateMeta?,
    val tripsByUuid: Map<String, ParsedAuthorizedTrip>,
    val tollsByUuid: Map<String, ParsedAuthorizedToll>,
    val revenuesByUuid: Map<String, ParsedAuthorizedRevenue>,
    val ignoredUnlistedRecordsCount: Int,
    val packageValidationErrors: List<String>
)

/**
 * Ferramenta excepcional, isolada, não-destrutiva e idempotente de recuperação pontual
 * exclusivamente dos 8 registros autorizados de 04/12/2026 a partir de um pacote `.adx` FULL.
 *
 * Garantias:
 * - Leitura 100% não-destrutiva do arquivo selecionado via Android SAF (ou File/bytes em testes).
 * - Validação completa de ZIP seguro, `manifest.json` (`sync_type == FULL`), SHA-256 por arquivo,
 *   digest raiz `ADX_ROOT_V1` e assinatura criptográfica `ECDSA_P256_SHA256`.
 * - Allowlist fechada: ignora qualquer registro fora dos 8 UUIDs autorizados.
 * - Verifica e reutiliza veículo, tarifa e lote Veloe existentes sem modificá-los nem criar dummies.
 * - Nunca sobrescreve, atualiza ou apaga registros históricos anteriores ou conflitantes.
 * - Grava em transação Room única (`withTransaction`) com rollback integral em falhas, sem alterar
 *   `adx_outbox_items` ou `adx_cursor_state` do fluxo normal AUTOVEX -> VexFin.
 */
class AdxSelectiveRecoveryManager(
    private val context: Context,
    private val database: AutovexDatabase
) {

    suspend fun analyzeFromUri(
        uri: Uri,
        displayName: String,
        onPhase: (AdxSelectiveRecoveryPhase) -> Unit = {}
    ): Result<AdxSelectiveRecoveryPreview> = withContext(Dispatchers.IO) {
        runCatching {
            onPhase(AdxSelectiveRecoveryPhase.VALIDATING)
            val bytes = readBoundedBytesFromUri(uri)
            val bundle = parseAndValidateAdxFullPackage(
                zipBytes = bytes,
                sourceLabel = displayName.ifBlank { "pacote_adx_full.adx" }
            )
            onPhase(AdxSelectiveRecoveryPhase.ANALYZING)
            val preview = analyzeAgainstCurrentDb(bundle)
            onPhase(AdxSelectiveRecoveryPhase.READY_FOR_CONFIRMATION)
            preview
        }.onFailure {
            onPhase(AdxSelectiveRecoveryPhase.FAILED)
        }
    }

    suspend fun analyzeFromFile(
        file: File,
        onPhase: (AdxSelectiveRecoveryPhase) -> Unit = {}
    ): Result<AdxSelectiveRecoveryPreview> = withContext(Dispatchers.IO) {
        runCatching {
            onPhase(AdxSelectiveRecoveryPhase.VALIDATING)
            val bytes = readBoundedBytesFromFile(file)
            val bundle = parseAndValidateAdxFullPackage(
                zipBytes = bytes,
                sourceLabel = file.name
            )
            onPhase(AdxSelectiveRecoveryPhase.ANALYZING)
            val preview = analyzeAgainstCurrentDb(bundle)
            onPhase(AdxSelectiveRecoveryPhase.READY_FOR_CONFIRMATION)
            preview
        }.onFailure {
            onPhase(AdxSelectiveRecoveryPhase.FAILED)
        }
    }

    suspend fun analyzeFromZipBytes(
        zipBytes: ByteArray,
        sourceLabel: String = "pacote_adx_full.adx",
        onPhase: (AdxSelectiveRecoveryPhase) -> Unit = {}
    ): Result<AdxSelectiveRecoveryPreview> = withContext(Dispatchers.IO) {
        runCatching {
            onPhase(AdxSelectiveRecoveryPhase.VALIDATING)
            val bundle = parseAndValidateAdxFullPackage(zipBytes, sourceLabel)
            onPhase(AdxSelectiveRecoveryPhase.ANALYZING)
            val preview = analyzeAgainstCurrentDb(bundle)
            onPhase(AdxSelectiveRecoveryPhase.READY_FOR_CONFIRMATION)
            preview
        }.onFailure {
            onPhase(AdxSelectiveRecoveryPhase.FAILED)
        }
    }

    suspend fun executeFromUri(
        uri: Uri,
        displayName: String,
        onPhase: (AdxSelectiveRecoveryPhase) -> Unit = {}
    ): Result<AdxSelectiveRecoveryResult> = withContext(Dispatchers.IO) {
        runCatching {
            onPhase(AdxSelectiveRecoveryPhase.VALIDATING)
            val bytes = readBoundedBytesFromUri(uri)
            executeZipBytesInternal(
                zipBytes = bytes,
                sourceLabel = displayName.ifBlank { "pacote_adx_full.adx" },
                onPhase = onPhase,
                beforeTransactionCommitTestHook = null
            )
        }.onFailure {
            onPhase(AdxSelectiveRecoveryPhase.FAILED)
        }
    }

    suspend fun executeFromFile(
        file: File,
        onPhase: (AdxSelectiveRecoveryPhase) -> Unit = {}
    ): Result<AdxSelectiveRecoveryResult> = withContext(Dispatchers.IO) {
        runCatching {
            onPhase(AdxSelectiveRecoveryPhase.VALIDATING)
            val bytes = readBoundedBytesFromFile(file)
            executeZipBytesInternal(
                zipBytes = bytes,
                sourceLabel = file.name,
                onPhase = onPhase,
                beforeTransactionCommitTestHook = null
            )
        }.onFailure {
            onPhase(AdxSelectiveRecoveryPhase.FAILED)
        }
    }

    suspend fun executeFromZipBytes(
        zipBytes: ByteArray,
        sourceLabel: String = "pacote_adx_full.adx",
        onPhase: (AdxSelectiveRecoveryPhase) -> Unit = {}
    ): Result<AdxSelectiveRecoveryResult> = withContext(Dispatchers.IO) {
        runCatching {
            onPhase(AdxSelectiveRecoveryPhase.VALIDATING)
            executeZipBytesInternal(
                zipBytes = zipBytes,
                sourceLabel = sourceLabel,
                onPhase = onPhase,
                beforeTransactionCommitTestHook = null
            )
        }.onFailure {
            onPhase(AdxSelectiveRecoveryPhase.FAILED)
        }
    }

    internal suspend fun executeFromZipBytesForTesting(
        zipBytes: ByteArray,
        sourceLabel: String = "pacote_adx_full.adx",
        beforeTransactionCommitTestHook: (() -> Unit)? = null,
        onPhase: (AdxSelectiveRecoveryPhase) -> Unit = {}
    ): Result<AdxSelectiveRecoveryResult> = withContext(Dispatchers.IO) {
        runCatching {
            onPhase(AdxSelectiveRecoveryPhase.VALIDATING)
            executeZipBytesInternal(
                zipBytes = zipBytes,
                sourceLabel = sourceLabel,
                onPhase = onPhase,
                beforeTransactionCommitTestHook = beforeTransactionCommitTestHook
            )
        }.onFailure {
            onPhase(AdxSelectiveRecoveryPhase.FAILED)
        }
    }

    private suspend fun executeZipBytesInternal(
        zipBytes: ByteArray,
        sourceLabel: String,
        onPhase: (AdxSelectiveRecoveryPhase) -> Unit,
        beforeTransactionCommitTestHook: (() -> Unit)?
    ): AdxSelectiveRecoveryResult {
        val bundle = parseAndValidateAdxFullPackage(zipBytes, sourceLabel)
        onPhase(AdxSelectiveRecoveryPhase.ANALYZING)
        val prePreview = analyzeAgainstCurrentDb(bundle)
        if (!prePreview.canExecute) {
            throw IllegalStateException(
                prePreview.blockingErrors.firstOrNull()
                    ?: prePreview.dependencyCheck.missingDependencies.firstOrNull()
                    ?: "Recuperação pontual bloqueada por validação ou conflito."
            )
        }

        onPhase(AdxSelectiveRecoveryPhase.COMMITTING)
        BackupManager.beginRestoreOperation()
        return try {
            val result = database.withTransaction {
                val txPreview = analyzeAgainstCurrentDb(bundle)
                if (!txPreview.canExecute) {
                    throw IllegalStateException(
                        txPreview.blockingErrors.firstOrNull()
                            ?: txPreview.dependencyCheck.missingDependencies.firstOrNull()
                            ?: "Conflito detectado durante transação da recuperação pontual."
                    )
                }

                val existingVehicle = database.vehicleDao().getVehicle()
                    ?.takeIf {
                        it.deletedAt == null &&
                            AdxSelectiveRecoverySpec.normalizeUuid(it.syncUuid) == AdxSelectiveRecoverySpec.VEHICLE_UUID
                    }
                    ?: throw IllegalStateException(
                        "Dependência obrigatória ausente na transação: Veículo (${AdxSelectiveRecoverySpec.VEHICLE_UUID})."
                    )

                database.kmRateConfigDao().getAllListSync()
                    .firstOrNull {
                        it.deletedAt == null &&
                            it.vehicleId == existingVehicle.id &&
                            AdxSelectiveRecoverySpec.normalizeUuid(it.syncUuid) == AdxSelectiveRecoverySpec.KM_RATE_CONFIG_UUID
                    }
                    ?: throw IllegalStateException(
                        "Dependência obrigatória ausente na transação: Tarifa KM (${AdxSelectiveRecoverySpec.KM_RATE_CONFIG_UUID})."
                    )

                val existingBatch = database.tollDao().getAllBatchesListSync()
                    .firstOrNull {
                        it.deletedAt == null &&
                            it.vehicleId == existingVehicle.id &&
                            AdxSelectiveRecoverySpec.normalizeUuid(it.syncUuid) == AdxSelectiveRecoverySpec.VELOE_BATCH_UUID
                    }
                    ?: throw IllegalStateException(
                        "Dependência obrigatória ausente na transação: Lote Veloe (${AdxSelectiveRecoverySpec.VELOE_BATCH_UUID})."
                    )

                val dbTripsByUuid = database.tripDao().getAllListSync()
                    .associateBy { AdxSelectiveRecoverySpec.normalizeUuid(it.syncUuid) }
                val dbTollsByUuid = database.tollDao().getAllEntriesListSync()
                    .associateBy { AdxSelectiveRecoverySpec.normalizeUuid(it.syncUuid) }
                val dbRevsByUuid = database.revenueDao().getAllRevenuesListSync()
                    .associateBy { AdxSelectiveRecoverySpec.normalizeUuid(it.syncUuid) }

                if (txPreview.totalToInsertCount == 0) {
                    beforeTransactionCommitTestHook?.invoke()
                    return@withTransaction AdxSelectiveRecoveryResult(
                        sourceLabel = bundle.metadata.sourceLabel,
                        packageId = bundle.metadata.packageId,
                        rootDigestSha256 = bundle.metadata.rootDigestSha256,
                        insertedTripsCount = 0,
                        insertedTollsCount = 0,
                        insertedRevenuesCount = 0,
                        ignoredExistingCount = txPreview.ignoredExistingCount,
                        reusedDependenciesCount = 3,
                        recoveredTripDistanceKm = txPreview.expectedTripDistanceKm,
                        recoveredKmReimbursementTotal = txPreview.expectedKmReimbursementTotal,
                        recoveredTollTotal = txPreview.expectedTollTotal,
                        recoveredRevenuesTotal = txPreview.expectedKmReimbursementTotal + txPreview.expectedTollReimbursementTotal,
                        recoveredUuids = emptyList(),
                        idempotentNoOp = true,
                        completedAtMillis = System.currentTimeMillis()
                    )
                }

                var insertedTrips = 0
                var insertedTolls = 0
                var insertedRevenues = 0
                val insertedUuids = mutableListOf<String>()
                val tripUuidToLocalId = mutableMapOf<String, Long>()

                // 1. Viagens autorizadas (inseridas ou reaproveitadas pelo syncUuid original)
                for (tripUuid in AdxSelectiveRecoverySpec.AUTHORIZED_TRIP_UUIDS) {
                    val parsed = bundle.tripsByUuid[tripUuid]
                        ?: throw IllegalStateException("Viagem autorizada ausente no pacote: $tripUuid")
                    val existing = dbTripsByUuid[tripUuid]
                    if (existing != null) {
                        if (parsed.gpsDistanceKm != null || parsed.gpsMaxSpeedKmh != null ||
                            parsed.gpsMovingTimeMs != null || parsed.gpsStoppedTimeMs != null ||
                            parsed.odometerRecoveredDistanceKm != null || parsed.gpsLastFixTimestampMs != null ||
                            parsed.gpsLossDetectedAtMs != null || parsed.distanceSource != null ||
                            parsed.fuelReferenceKmL != null || parsed.autonomyStartKm != null ||
                            parsed.autonomyEndKm != null || parsed.estimatedDrivingFuelLiters != null ||
                            parsed.idleTimeMs != null || parsed.estimatedIdleFuelLiters != null ||
                            parsed.estimatedTotalFuelLiters != null || parsed.fuelTypeAtStart != null ||
                            parsed.fuelEstimateMethod != null
                        ) {
                            database.tripDao().update(
                                existing.copy(
                                    gpsDistanceKm = existing.gpsDistanceKm ?: parsed.gpsDistanceKm,
                                    gpsMaxSpeedKmh = existing.gpsMaxSpeedKmh ?: parsed.gpsMaxSpeedKmh,
                                    gpsMovingTimeMs = existing.gpsMovingTimeMs ?: parsed.gpsMovingTimeMs,
                                    gpsStoppedTimeMs = existing.gpsStoppedTimeMs ?: parsed.gpsStoppedTimeMs,
                                    odometerRecoveredDistanceKm = existing.odometerRecoveredDistanceKm ?: parsed.odometerRecoveredDistanceKm,
                                    gpsLastFixTimestampMs = existing.gpsLastFixTimestampMs ?: parsed.gpsLastFixTimestampMs,
                                    gpsLossDetectedAtMs = existing.gpsLossDetectedAtMs ?: parsed.gpsLossDetectedAtMs,
                                    hasUnmeasuredGpsGap = existing.hasUnmeasuredGpsGap ?: parsed.hasUnmeasuredGpsGap,
                                    distanceSource = existing.distanceSource ?: parsed.distanceSource,
                                    fuelReferenceKmL = existing.fuelReferenceKmL ?: parsed.fuelReferenceKmL,
                                    autonomyStartKm = existing.autonomyStartKm ?: parsed.autonomyStartKm,
                                    autonomyEndKm = existing.autonomyEndKm ?: parsed.autonomyEndKm,
                                    estimatedDrivingFuelLiters = existing.estimatedDrivingFuelLiters ?: parsed.estimatedDrivingFuelLiters,
                                    idleTimeMs = existing.idleTimeMs ?: parsed.idleTimeMs,
                                    estimatedIdleFuelLiters = existing.estimatedIdleFuelLiters ?: parsed.estimatedIdleFuelLiters,
                                    estimatedTotalFuelLiters = existing.estimatedTotalFuelLiters ?: parsed.estimatedTotalFuelLiters,
                                    fuelTypeAtStart = existing.fuelTypeAtStart ?: parsed.fuelTypeAtStart,
                                    fuelEstimateMethod = existing.fuelEstimateMethod ?: parsed.fuelEstimateMethod,
                                    updatedAt = maxOf(existing.updatedAt, parsed.updatedAt)
                                )
                            )
                        }
                        tripUuidToLocalId[tripUuid] = existing.id
                    } else {
                        val newTripId = database.tripDao().insert(
                            TripEntryEntity(
                                id = 0L,
                                vehicleId = existingVehicle.id,
                                startTimestamp = parsed.startTimestamp,
                                endTimestamp = parsed.endTimestamp,
                                origin = parsed.origin,
                                destination = parsed.destination,
                                startOdometer = parsed.startOdometer,
                                endOdometer = parsed.endOdometer,
                                purpose = parsed.purpose,
                                ratePerKm = parsed.ratePerKm,
                                tollCost = 0.0,
                                isResidence = parsed.isResidence,
                                notes = parsed.notes,
                                syncUuid = parsed.syncUuid,
                                syncUuidStrategy = parsed.syncUuidStrategy,
                                createdAt = parsed.createdAt,
                                updatedAt = parsed.updatedAt,
                                deletedAt = null,
                                gpsDistanceKm = parsed.gpsDistanceKm,
                                gpsMaxSpeedKmh = parsed.gpsMaxSpeedKmh,
                                gpsMovingTimeMs = parsed.gpsMovingTimeMs,
                                gpsStoppedTimeMs = parsed.gpsStoppedTimeMs,
                                odometerRecoveredDistanceKm = parsed.odometerRecoveredDistanceKm,
                                gpsLastFixTimestampMs = parsed.gpsLastFixTimestampMs,
                                gpsLossDetectedAtMs = parsed.gpsLossDetectedAtMs,
                                hasUnmeasuredGpsGap = parsed.hasUnmeasuredGpsGap,
                                distanceSource = parsed.distanceSource,
                                fuelReferenceKmL = parsed.fuelReferenceKmL,
                                autonomyStartKm = parsed.autonomyStartKm,
                                autonomyEndKm = parsed.autonomyEndKm,
                                estimatedDrivingFuelLiters = parsed.estimatedDrivingFuelLiters,
                                idleTimeMs = parsed.idleTimeMs,
                                estimatedIdleFuelLiters = parsed.estimatedIdleFuelLiters,
                                estimatedTotalFuelLiters = parsed.estimatedTotalFuelLiters,
                                fuelTypeAtStart = parsed.fuelTypeAtStart,
                                fuelEstimateMethod = parsed.fuelEstimateMethod
                            )
                        )
                        tripUuidToLocalId[tripUuid] = newTripId
                        insertedTrips++
                        insertedUuids.add(parsed.syncUuid)
                    }
                }

                // 2. Pedágios autorizados vinculados ao lote Veloe existente e às viagens resolvidas
                for (tollUuid in AdxSelectiveRecoverySpec.AUTHORIZED_TOLL_UUIDS) {
                    val parsed = bundle.tollsByUuid[tollUuid]
                        ?: throw IllegalStateException("Pedágio autorizado ausente no pacote: $tollUuid")
                    val resolvedTripId = tripUuidToLocalId[parsed.tripUuid]
                        ?: throw IllegalStateException("Viagem vinculada '${parsed.tripUuid}' não resolvida para pedágio $tollUuid.")
                    val existing = dbTollsByUuid[tollUuid]
                    if (existing == null) {
                        val dedupKey = parsed.dedupKey.ifBlank {
                            TollDedupKeyGenerator.buildDedupKey(
                                vehicleId = existingVehicle.id,
                                entryOrigin = parsed.entryOrigin,
                                dateText = parsed.dateText,
                                timeText = parsed.timeText,
                                concessionaire = parsed.concessionaire,
                                highway = parsed.highway,
                                amount = parsed.amount
                            )
                        }
                        database.tollDao().insertEntry(
                            TollEntryEntity(
                                id = 0L,
                                vehicleId = existingVehicle.id,
                                batchId = existingBatch.id,
                                batchCode = parsed.batchCode.ifBlank { existingBatch.batchCode },
                                sourcePdfName = parsed.sourcePdfName.ifBlank { existingBatch.sourceFileName },
                                passageTimestamp = parsed.passageTimestamp,
                                dateText = parsed.dateText,
                                timeText = parsed.timeText,
                                concessionaire = parsed.concessionaire,
                                highway = parsed.highway,
                                municipality = parsed.municipality,
                                amount = parsed.amount,
                                isPaid = parsed.isPaid,
                                isReimbursable = parsed.isReimbursable,
                                isReimbursed = parsed.isReimbursed,
                                reimbursedAt = parsed.reimbursedAt,
                                tripId = resolvedTripId,
                                createdAt = parsed.createdAt,
                                updatedAt = parsed.updatedAt,
                                plaza = parsed.plaza,
                                paymentMethod = parsed.paymentMethod,
                                entryOrigin = parsed.entryOrigin,
                                syncUuid = parsed.syncUuid,
                                syncUuidStrategy = parsed.syncUuidStrategy,
                                dedupKey = dedupKey,
                                associationStatus = TollAssociationStatus.ASSOCIATED,
                                deletedAt = null
                            )
                        )
                        insertedTolls++
                        insertedUuids.add(parsed.syncUuid)
                    }
                }

                // 3. Lançamentos financeiros autorizados (KM_REIMBURSEMENT e TOLL_REIMBURSEMENT)
                for (revUuid in AdxSelectiveRecoverySpec.AUTHORIZED_REVENUE_UUIDS) {
                    val parsed = bundle.revenuesByUuid[revUuid]
                        ?: throw IllegalStateException("Receita autorizada ausente no pacote: $revUuid")
                    val resolvedTripId = tripUuidToLocalId[parsed.tripUuid]
                        ?: throw IllegalStateException("Viagem vinculada '${parsed.tripUuid}' não resolvida para receita $revUuid.")
                    val existing = dbRevsByUuid[revUuid]
                    if (existing == null) {
                        database.revenueDao().insertRevenue(
                            RevenueEntryEntity(
                                id = 0L,
                                vehicleId = existingVehicle.id,
                                category = parsed.category,
                                description = parsed.description,
                                totalAmount = parsed.totalAmount,
                                receivedAmount = parsed.receivedAmount,
                                status = parsed.status,
                                referenceDate = parsed.referenceDate,
                                payer = parsed.payer,
                                notes = parsed.notes,
                                tripId = resolvedTripId,
                                createdAt = parsed.createdAt,
                                updatedAt = parsed.updatedAt,
                                syncUuid = parsed.syncUuid,
                                syncUuidStrategy = parsed.syncUuidStrategy,
                                requestedAt = parsed.requestedAt,
                                requestedAmount = parsed.requestedAmount,
                                requestBatchCode = parsed.requestBatchCode,
                                deletedAt = null
                            )
                        )
                        insertedRevenues++
                        insertedUuids.add(parsed.syncUuid)
                    }
                }

                beforeTransactionCommitTestHook?.invoke()

                AdxSelectiveRecoveryResult(
                    sourceLabel = bundle.metadata.sourceLabel,
                    packageId = bundle.metadata.packageId,
                    rootDigestSha256 = bundle.metadata.rootDigestSha256,
                    insertedTripsCount = insertedTrips,
                    insertedTollsCount = insertedTolls,
                    insertedRevenuesCount = insertedRevenues,
                    ignoredExistingCount = txPreview.ignoredExistingCount,
                    reusedDependenciesCount = 3,
                    recoveredTripDistanceKm = txPreview.expectedTripDistanceKm,
                    recoveredKmReimbursementTotal = txPreview.expectedKmReimbursementTotal,
                    recoveredTollTotal = txPreview.expectedTollTotal,
                    recoveredRevenuesTotal = txPreview.expectedKmReimbursementTotal + txPreview.expectedTollReimbursementTotal,
                    recoveredUuids = insertedUuids,
                    idempotentNoOp = insertedTrips == 0 && insertedTolls == 0 && insertedRevenues == 0,
                    completedAtMillis = System.currentTimeMillis()
                )
            }
            onPhase(AdxSelectiveRecoveryPhase.COMPLETED)
            result
        } finally {
            BackupManager.endRestoreOperation()
        }
    }

    private fun parseAndValidateAdxFullPackage(
        zipBytes: ByteArray,
        sourceLabel: String
    ): ParsedSelectiveAdxBundle {
        require(zipBytes.isNotEmpty()) { "O arquivo .adx selecionado está vazio." }
        require(zipBytes.size.toLong() <= AdxSelectiveRecoverySpec.MAX_ADX_ZIP_BYTES) {
            "O arquivo .adx excede o limite de segurança de ${AdxSelectiveRecoverySpec.MAX_ADX_ZIP_BYTES / (1024 * 1024)} MB."
        }

        val entries = readZipEntriesSafely(zipBytes)
        val manifestBytes = entries["manifest.json"]
            ?: throw IllegalArgumentException("Pacote .adx inválido: 'manifest.json' ausente.")
        val integrityBytes = entries["integrity.json"]
            ?: throw IllegalArgumentException("Pacote .adx inválido: 'integrity.json' ausente.")

        val manifestJson = parseJsonObject(manifestBytes, "manifest.json")
        val integrityJson = parseJsonObject(integrityBytes, "integrity.json")

        val protocolVersion = readStr(manifestJson, "protocol_version", "protocolVersion")
        require(protocolVersion == AdxProtocol.PROTOCOL_VERSION) {
            "Versão de protocolo ADX incompatível: '$protocolVersion' (esperado '${AdxProtocol.PROTOCOL_VERSION}')."
        }
        val profile = readStr(manifestJson, "profile")
        require(profile == AdxProtocol.PROFILE_FINANCIAL_CORE) {
            "Perfil ADX incompatível: '$profile' (esperado '${AdxProtocol.PROFILE_FINANCIAL_CORE}')."
        }
        val sourceApp = readStr(manifestJson, "source_app", "sourceApp")
        require(sourceApp == AdxProtocol.SOURCE_APP_AUTOVEX) {
            "Origem do pacote ADX inválida: '$sourceApp' (esperado '${AdxProtocol.SOURCE_APP_AUTOVEX}')."
        }
        val destinationApp = readStr(manifestJson, "destination_app", "destinationApp")
        require(destinationApp == AdxProtocol.DESTINATION_APP_VEXFIN) {
            "Destino do pacote ADX inválido: '$destinationApp' (esperado '${AdxProtocol.DESTINATION_APP_VEXFIN}')."
        }
        val syncType = readStr(manifestJson, "sync_type", "syncType").uppercase(Locale.US)
        require(syncType == AdxProtocol.SYNC_TYPE_FULL) {
            "Somente pacotes ADX FULL são aceitos na recuperação pontual (recebido sync_type='$syncType')."
        }
        val packageId = readStr(manifestJson, "package_id", "packageId")
        val traceId = readStr(manifestJson, "trace_id", "traceId")
        require(packageId.isNotBlank() && traceId.isNotBlank()) {
            "Manifesto ADX inválido: packageId ou traceId ausente."
        }
        val createdAtMillis = manifestJson.optLong(
            "created_at_millis",
            manifestJson.optLong("createdAtMillis", 0L)
        )

        // Valida presença dos arquivos estruturais obrigatórios do pacote ADX FULL
        val requiredEntityPaths = listOf(
            AdxProtocol.ENTITY_VEHICLES,
            AdxProtocol.ENTITY_KM_RATE_CONFIGS,
            AdxProtocol.ENTITY_TOLL_IMPORT_BATCHES,
            AdxProtocol.ENTITY_TRIP_ENTRIES,
            AdxProtocol.ENTITY_TOLL_ENTRIES,
            AdxProtocol.ENTITY_REVENUE_ENTRIES
        ).map { "entities/$it.json" }
        val requiredStructuralPaths = listOf(
            "relationships/links.json",
            "deletions/tombstones.json"
        ) + requiredEntityPaths
        for (reqPath in requiredStructuralPaths) {
            require(entries.containsKey(reqPath)) {
                "Pacote ADX FULL incompleto: entrada obrigatória '$reqPath' ausente."
            }
        }

        // Validação de hashes SHA-256 por arquivo e ADX_ROOT_V1
        val digestAlgo = readStr(integrityJson, "digest_algorithm", "digestAlgorithm")
        require(digestAlgo.equals(AdxProtocol.HASH_ALGORITHM, ignoreCase = true)) {
            "Algoritmo de digest inválido em integrity.json: '$digestAlgo'."
        }
        val rootAlgo = readStr(integrityJson, "root_algorithm", "rootAlgorithm")
        require(rootAlgo == AdxProtocol.ROOT_DIGEST_ALGORITHM) {
            "Algoritmo de raiz inválido em integrity.json: '$rootAlgo'."
        }
        val declaredFilesObj = integrityJson.optJSONObject("files")
            ?: throw IllegalArgumentException("integrity.json sem mapa 'files'.")

        val declaredFileDigests = TreeMap<String, String>()
        val fileKeys = declaredFilesObj.keys()
        while (fileKeys.hasNext()) {
            val path = fileKeys.next()
            val hash = AdxCryptoManager.normalizeFingerprint(declaredFilesObj.optString(path, ""))
            require(AdxCryptoManager.isValidSha256Hex(hash)) {
                "Digest SHA-256 inválido em integrity.json para '$path'."
            }
            declaredFileDigests[path] = hash
        }

        val actualFileDigests = TreeMap<String, String>()
        for ((path, contentBytes) in entries) {
            if (path == "integrity.json") continue
            actualFileDigests[path] = AdxCryptoManager.sha256Hex(contentBytes)
        }

        require(declaredFileDigests.keys == actualFileDigests.keys) {
            "Divergência estrutural entre entradas do ZIP e 'integrity.json -> files'."
        }
        for ((path, actualHash) in actualFileDigests) {
            val expectedHash = declaredFileDigests[path]
            if (expectedHash != actualHash) {
                throw SecurityException(
                    "Integridade violada: SHA-256 divergente para '$path' (arquivo adulterado)."
                )
            }
        }

        val declaredRootDigest = AdxCryptoManager.normalizeFingerprint(
            readStr(integrityJson, "root_digest", "rootDigest")
        )
        val computedRootDigest = AdxCryptoManager.computeAdxRootV1Digest(actualFileDigests)
        if (declaredRootDigest != computedRootDigest) {
            throw SecurityException(
                "Integridade violada: root_digest diverge do digest calculado ADX_ROOT_V1."
            )
        }

        // Validação da assinatura ECDSA P-256 do pacote
        val sigObj = integrityJson.optJSONObject("signature")
            ?: throw SecurityException("integrity.json sem bloco 'signature'.")
        val sigAlgo = readStr(sigObj, "algorithm").uppercase(Locale.US)
        if (sigAlgo != AdxProtocol.SIGNATURE_ALGORITHM) {
            throw SecurityException("Algoritmo de assinatura incompatível no pacote: '$sigAlgo'.")
        }
        val spkiBase64 = readStr(sigObj, "signer_public_key_spki_base64", "signerPublicKeySpkiBase64")
        val declaredFp = AdxCryptoManager.normalizeFingerprint(
            readStr(sigObj, "signer_fingerprint_sha256", "signerFingerprintSha256")
        )
        val signatureBase64 = readStr(sigObj, "signature_base64", "signatureBase64")
        val declaredSigningPayload = readStr(sigObj, "signing_payload", "signingPayload")

        require(spkiBase64.isNotBlank() && signatureBase64.isNotBlank()) {
            "Bloco de assinatura incompleto em integrity.json."
        }

        val computedFp = runCatching { AdxCryptoManager.computeSpkiFingerprintSha256(spkiBase64) }
            .getOrElse { err ->
                throw SecurityException("Chave pública ECDSA inválida em integrity.json: ${err.message}", err)
            }
        if (computedFp != declaredFp) {
            throw SecurityException("Fingerprint SHA-256 do assinante não corresponde à chave pública SPKI.")
        }

        val expectedSigningPayload = AdxCryptoManager.buildPackageSigningPayload(
            protocolVersion = protocolVersion,
            packageId = packageId,
            sourceApp = sourceApp,
            destinationApp = destinationApp,
            syncType = syncType,
            rootDigest = computedRootDigest
        )
        if (declaredSigningPayload.isNotBlank() && declaredSigningPayload != expectedSigningPayload) {
            throw SecurityException("signing_payload em integrity.json diverge do cabeçalho/digest do pacote.")
        }

        val sigOk = AdxCryptoManager.verifyEcdsaSignature(
            publicKeySpkiBase64 = spkiBase64,
            payloadBytes = expectedSigningPayload.toByteArray(Charsets.UTF_8),
            signatureBase64 = signatureBase64
        )
        if (!sigOk) {
            throw SecurityException("Assinatura ECDSA P-256 do pacote .adx inválida ou conteúdo adulterado.")
        }

        // Leitura estrita dos arquivos de entidades (somente allowlist é retida)
        val validationErrors = mutableListOf<String>()
        var ignoredUnlistedCount = 0

        val tombstonesJson = parseJsonObject(entries.getValue("deletions/tombstones.json"), "deletions/tombstones.json")
        val tombstonesArr = tombstonesJson.optJSONArray("tombstones") ?: JSONArray()
        for (i in 0 until tombstonesArr.length()) {
            val tObj = tombstonesArr.optJSONObject(i) ?: continue
            val tUuid = AdxSelectiveRecoverySpec.normalizeUuid(tObj.optString("entitySyncUuid", ""))
            if (tUuid in AdxSelectiveRecoverySpec.ALL_AUTHORIZED_RECORD_UUIDS ||
                tUuid == AdxSelectiveRecoverySpec.VEHICLE_UUID ||
                tUuid == AdxSelectiveRecoverySpec.KM_RATE_CONFIG_UUID ||
                tUuid == AdxSelectiveRecoverySpec.VELOE_BATCH_UUID
            ) {
                validationErrors.add("Registro autorizado '$tUuid' consta como excluído em tombstones.json.")
            }
        }

        // Contabiliza demais entidades ignoradas do pacote FULL apenas para transparência
        for (entityType in AdxProtocol.FINANCIAL_CORE_ENTITIES) {
            if (entityType == AdxProtocol.ENTITY_TRIP_ENTRIES ||
                entityType == AdxProtocol.ENTITY_TOLL_ENTRIES ||
                entityType == AdxProtocol.ENTITY_REVENUE_ENTRIES
            ) {
                continue
            }
            entries["entities/$entityType.json"]?.let { bytes ->
                val obj = parseJsonObject(bytes, "entities/$entityType.json")
                ignoredUnlistedCount += (obj.optJSONArray("records")?.length() ?: 0)
            }
        }

        // Metadados das 3 dependências no pacote (opcional para cross-check, nunca importadas)
        val pkgBatchMeta = extractBatchMeta(entries.getValue("entities/${AdxProtocol.ENTITY_TOLL_IMPORT_BATCHES}.json"))
        val pkgKmRateMeta = extractKmRateMeta(entries.getValue("entities/${AdxProtocol.ENTITY_KM_RATE_CONFIGS}.json"))

        // 1. Viagens (somente os 2 UUIDs autorizados)
        val tripsObj = parseJsonObject(
            entries.getValue("entities/${AdxProtocol.ENTITY_TRIP_ENTRIES}.json"),
            "entities/${AdxProtocol.ENTITY_TRIP_ENTRIES}.json"
        )
        val tripsArr = tripsObj.optJSONArray("records") ?: JSONArray()
        val parsedTrips = linkedMapOf<String, ParsedAuthorizedTrip>()
        for (i in 0 until tripsArr.length()) {
            val rec = tripsArr.optJSONObject(i) ?: continue
            val uuid = AdxSelectiveRecoverySpec.normalizeUuid(rec.optString("syncUuid", ""))
            if (uuid !in AdxSelectiveRecoverySpec.AUTHORIZED_TRIP_UUIDS) {
                ignoredUnlistedCount++
                continue
            }
            if (parsedTrips.containsKey(uuid)) {
                validationErrors.add("UUID duplicado no pacote para viagem autorizada: $uuid")
                continue
            }
            val parsed = parseTripRecord(rec, validationErrors)
            if (parsed != null) {
                parsedTrips[uuid] = parsed
            }
        }

        // 2. Pedágios (somente os 2 UUIDs autorizados)
        val tollsObj = parseJsonObject(
            entries.getValue("entities/${AdxProtocol.ENTITY_TOLL_ENTRIES}.json"),
            "entities/${AdxProtocol.ENTITY_TOLL_ENTRIES}.json"
        )
        val tollsArr = tollsObj.optJSONArray("records") ?: JSONArray()
        val parsedTolls = linkedMapOf<String, ParsedAuthorizedToll>()
        for (i in 0 until tollsArr.length()) {
            val rec = tollsArr.optJSONObject(i) ?: continue
            val uuid = AdxSelectiveRecoverySpec.normalizeUuid(rec.optString("syncUuid", ""))
            if (uuid !in AdxSelectiveRecoverySpec.AUTHORIZED_TOLL_UUIDS) {
                ignoredUnlistedCount++
                continue
            }
            if (parsedTolls.containsKey(uuid)) {
                validationErrors.add("UUID duplicado no pacote para pedágio autorizado: $uuid")
                continue
            }
            val parsed = parseTollRecord(rec, validationErrors)
            if (parsed != null) {
                parsedTolls[uuid] = parsed
            }
        }

        // 3. Receitas (somente os 4 UUIDs autorizados)
        val revenuesObj = parseJsonObject(
            entries.getValue("entities/${AdxProtocol.ENTITY_REVENUE_ENTRIES}.json"),
            "entities/${AdxProtocol.ENTITY_REVENUE_ENTRIES}.json"
        )
        val revenuesArr = revenuesObj.optJSONArray("records") ?: JSONArray()
        val parsedRevenues = linkedMapOf<String, ParsedAuthorizedRevenue>()
        for (i in 0 until revenuesArr.length()) {
            val rec = revenuesArr.optJSONObject(i) ?: continue
            val uuid = AdxSelectiveRecoverySpec.normalizeUuid(rec.optString("syncUuid", ""))
            if (uuid !in AdxSelectiveRecoverySpec.AUTHORIZED_REVENUE_UUIDS) {
                ignoredUnlistedCount++
                continue
            }
            if (parsedRevenues.containsKey(uuid)) {
                validationErrors.add("UUID duplicado no pacote para receita autorizada: $uuid")
                continue
            }
            val parsed = parseRevenueRecord(rec, validationErrors)
            if (parsed != null) {
                parsedRevenues[uuid] = parsed
            }
        }

        // Garante presença dos 8 registros autorizados no pacote FULL selecionado
        for (expectedTripUuid in AdxSelectiveRecoverySpec.AUTHORIZED_TRIP_UUIDS) {
            if (!parsedTrips.containsKey(expectedTripUuid)) {
                validationErrors.add("Viagem autorizada de 04/12/2026 não encontrada no pacote: $expectedTripUuid")
            }
        }
        for (expectedTollUuid in AdxSelectiveRecoverySpec.AUTHORIZED_TOLL_UUIDS) {
            if (!parsedTolls.containsKey(expectedTollUuid)) {
                validationErrors.add("Pedágio autorizado de 04/12/2026 não encontrado no pacote: $expectedTollUuid")
            }
        }
        for (expectedRevUuid in AdxSelectiveRecoverySpec.AUTHORIZED_REVENUE_UUIDS) {
            if (!parsedRevenues.containsKey(expectedRevUuid)) {
                validationErrors.add("Receita autorizada de 04/12/2026 não encontrada no pacote: $expectedRevUuid")
            }
        }

        // Cross-check de relationships/links.json para os 8 UUIDs autorizados
        val linksJson = parseJsonObject(entries.getValue("relationships/links.json"), "relationships/links.json")
        validateAuthorizedLinks(linksJson, validationErrors)

        return ParsedSelectiveAdxBundle(
            metadata = SelectivePackageMetadata(
                sourceLabel = sourceLabel,
                packageId = packageId,
                traceId = traceId,
                syncType = syncType,
                protocolVersion = protocolVersion,
                profile = profile,
                createdAtMillis = createdAtMillis,
                rootDigestSha256 = computedRootDigest,
                signerFingerprintSha256 = declaredFp,
                zipEntryCount = entries.size
            ),
            packageBatchMeta = pkgBatchMeta,
            packageKmRateMeta = pkgKmRateMeta,
            tripsByUuid = parsedTrips,
            tollsByUuid = parsedTolls,
            revenuesByUuid = parsedRevenues,
            ignoredUnlistedRecordsCount = ignoredUnlistedCount,
            packageValidationErrors = validationErrors.distinct()
        )
    }

    private suspend fun analyzeAgainstCurrentDb(bundle: ParsedSelectiveAdxBundle): AdxSelectiveRecoveryPreview {
        val blockingErrors = bundle.packageValidationErrors.toMutableList()
        val warnings = mutableListOf<String>()
        val missingDependencies = mutableListOf<String>()

        // 1. Verificar dependências-pai no banco restaurado SEM modificá-las
        val dbVehicle = database.vehicleDao().getVehicle()?.takeIf { it.deletedAt == null }
        val vehicleMatchesUuid = dbVehicle != null &&
            AdxSelectiveRecoverySpec.normalizeUuid(dbVehicle.syncUuid) == AdxSelectiveRecoverySpec.VEHICLE_UUID
        val vehicleSummary = when {
            dbVehicle == null -> "Ausente no banco restaurado"
            vehicleMatchesUuid -> "${dbVehicle.brand} ${dbVehicle.model} • ${dbVehicle.plate}"
            else -> "UUID divergente no banco (${dbVehicle.syncUuid} != ${AdxSelectiveRecoverySpec.VEHICLE_UUID})"
        }
        if (!vehicleMatchesUuid) {
            val msg = if (dbVehicle == null) {
                "Dependência ausente: Veículo (${AdxSelectiveRecoverySpec.VEHICLE_UUID}) não existe no banco."
            } else {
                "Dependência incompatível: Veículo no banco possui UUID '${dbVehicle.syncUuid}' em vez de '${AdxSelectiveRecoverySpec.VEHICLE_UUID}'."
            }
            missingDependencies.add(msg)
            blockingErrors.add(msg)
        }

        val dbKmRates = database.kmRateConfigDao().getAllListSync().filter { it.deletedAt == null }
        val matchedKmRate = dbKmRates.firstOrNull {
            AdxSelectiveRecoverySpec.normalizeUuid(it.syncUuid) == AdxSelectiveRecoverySpec.KM_RATE_CONFIG_UUID &&
                (dbVehicle == null || it.vehicleId == dbVehicle.id)
        }
        val kmRateSummary = if (matchedKmRate != null) {
            "R$ ${String.format(Locale.US, "%.2f", matchedKmRate.ratePerKm)}/km (reutilizada sem alteração)"
        } else {
            "Ausente no banco restaurado (${AdxSelectiveRecoverySpec.KM_RATE_CONFIG_UUID})"
        }
        if (matchedKmRate == null) {
            val msg = "Dependência ausente: Tarifa KM (${AdxSelectiveRecoverySpec.KM_RATE_CONFIG_UUID}) não encontrada no banco."
            missingDependencies.add(msg)
            blockingErrors.add(msg)
        } else {
            bundle.packageKmRateMeta?.let { pkgRate ->
                if (cents(matchedKmRate.ratePerKm) != cents(pkgRate.ratePerKm)) {
                    blockingErrors.add(
                        "Tarifa KM divergente no banco (${matchedKmRate.ratePerKm}) vs pacote (${pkgRate.ratePerKm})."
                    )
                }
            }
        }

        val dbBatches = database.tollDao().getAllBatchesListSync().filter { it.deletedAt == null }
        val matchedBatch = dbBatches.firstOrNull {
            AdxSelectiveRecoverySpec.normalizeUuid(it.syncUuid) == AdxSelectiveRecoverySpec.VELOE_BATCH_UUID &&
                (dbVehicle == null || it.vehicleId == dbVehicle.id)
        }
        val batchSummary = if (matchedBatch != null) {
            "${matchedBatch.batchCode} • ${matchedBatch.sourceFileName} (reutilizado sem alteração)"
        } else {
            "Ausente no banco restaurado (${AdxSelectiveRecoverySpec.VELOE_BATCH_UUID})"
        }
        if (matchedBatch == null) {
            val msg = "Dependência ausente: Lote Veloe (${AdxSelectiveRecoverySpec.VELOE_BATCH_UUID}) não encontrado no banco."
            missingDependencies.add(msg)
            blockingErrors.add(msg)
        } else {
            bundle.packageBatchMeta?.let { pkgBatch ->
                if (pkgBatch.batchCode.isNotBlank() &&
                    !matchedBatch.batchCode.trim().equals(pkgBatch.batchCode.trim(), ignoreCase = true)
                ) {
                    blockingErrors.add(
                        "Lote Veloe divergente no banco ('${matchedBatch.batchCode}') vs pacote ('${pkgBatch.batchCode}')."
                    )
                }
            }
        }

        val dependencyCheck = SelectiveDependencyCheck(
            vehiclePresent = vehicleMatchesUuid,
            vehicleSummary = vehicleSummary,
            kmRateConfigPresent = matchedKmRate != null,
            kmRateConfigSummary = kmRateSummary,
            veloeBatchPresent = matchedBatch != null,
            veloeBatchSummary = batchSummary,
            missingDependencies = missingDependencies.distinct()
        )

        // 2. Carregar registros atuais para verificar duplicidade e conflitos sem alterar o banco
        val dbTrips = database.tripDao().getAllListSync()
        val dbTripsByUuid = dbTrips.associateBy { AdxSelectiveRecoverySpec.normalizeUuid(it.syncUuid) }
        val dbTolls = database.tollDao().getAllEntriesListSync()
        val dbTollsByUuid = dbTolls.associateBy { AdxSelectiveRecoverySpec.normalizeUuid(it.syncUuid) }
        val dbRevs = database.revenueDao().getAllRevenuesListSync()
        val dbRevsByUuid = dbRevs.associateBy { AdxSelectiveRecoverySpec.normalizeUuid(it.syncUuid) }

        val diagnostics = mutableListOf<SelectiveRecoveryItemDiagnostic>()
        val existingTripIdByUuid = mutableMapOf<String, Long>()
        var tripsToInsert = 0
        var tollsToInsert = 0
        var revenuesToInsert = 0
        var ignoredExisting = 0
        var conflicts = 0

        // 2.1 Viagens autorizadas
        for (tripUuid in AdxSelectiveRecoverySpec.AUTHORIZED_TRIP_UUIDS) {
            val parsed = bundle.tripsByUuid[tripUuid] ?: continue
            val existingByUuid = dbTripsByUuid[tripUuid]
            val title = "${parsed.origin} → ${parsed.destination}"
            val dist = ((parsed.endOdometer ?: parsed.startOdometer) - parsed.startOdometer).coerceAtLeast(0.0)
            val summary = "${String.format(Locale.US, "%.0f", dist)} km • ${parsed.purpose} • R$ ${String.format(Locale.US, "%.2f", parsed.ratePerKm)}/km"

            if (existingByUuid != null) {
                if (existingByUuid.deletedAt == null &&
                    dbVehicle != null &&
                    sameTrip(existingByUuid, parsed, dbVehicle.id)
                ) {
                    existingTripIdByUuid[tripUuid] = existingByUuid.id
                    ignoredExisting++
                    diagnostics.add(
                        SelectiveRecoveryItemDiagnostic(
                            entityType = AdxProtocol.ENTITY_TRIP_ENTRIES,
                            syncUuid = tripUuid,
                            title = title,
                            summary = summary,
                            disposition = SelectiveItemDisposition.ALREADY_EXISTS_IDENTICAL,
                            reason = "Já existe no banco com conteúdo idêntico"
                        )
                    )
                } else {
                    conflicts++
                    val reason = "Conflito: viagem já existe com syncUuid=$tripUuid e conteúdo/status divergente."
                    blockingErrors.add(reason)
                    diagnostics.add(
                        SelectiveRecoveryItemDiagnostic(
                            entityType = AdxProtocol.ENTITY_TRIP_ENTRIES,
                            syncUuid = tripUuid,
                            title = title,
                            summary = summary,
                            disposition = SelectiveItemDisposition.CONFLICT,
                            reason = reason
                        )
                    )
                }
            } else {
                val semanticDup = dbTrips.firstOrNull {
                    it.deletedAt == null && isSemanticallyEquivalentTrip(it, parsed)
                }
                if (semanticDup != null) {
                    conflicts++
                    val reason = "Conflito de duplicidade: já existe viagem equivalente (${semanticDup.origin} → ${semanticDup.destination}) com outro syncUuid (${semanticDup.syncUuid})."
                    blockingErrors.add(reason)
                    diagnostics.add(
                        SelectiveRecoveryItemDiagnostic(
                            entityType = AdxProtocol.ENTITY_TRIP_ENTRIES,
                            syncUuid = tripUuid,
                            title = title,
                            summary = summary,
                            disposition = SelectiveItemDisposition.CONFLICT,
                            reason = reason
                        )
                    )
                } else if (!dependencyCheck.vehiclePresent || !dependencyCheck.kmRateConfigPresent) {
                    diagnostics.add(
                        SelectiveRecoveryItemDiagnostic(
                            entityType = AdxProtocol.ENTITY_TRIP_ENTRIES,
                            syncUuid = tripUuid,
                            title = title,
                            summary = summary,
                            disposition = SelectiveItemDisposition.MISSING_DEPENDENCY,
                            reason = "Aguardando dependência de veículo/tarifa"
                        )
                    )
                } else {
                    tripsToInsert++
                    diagnostics.add(
                        SelectiveRecoveryItemDiagnostic(
                            entityType = AdxProtocol.ENTITY_TRIP_ENTRIES,
                            syncUuid = tripUuid,
                            title = title,
                            summary = summary,
                            disposition = SelectiveItemDisposition.TO_INSERT
                        )
                    )
                }
            }
        }

        // 2.2 Pedágios autorizados
        for (tollUuid in AdxSelectiveRecoverySpec.AUTHORIZED_TOLL_UUIDS) {
            val parsed = bundle.tollsByUuid[tollUuid] ?: continue
            val existingByUuid = dbTollsByUuid[tollUuid]
            val title = "${parsed.concessionaire} • ${parsed.highway} (${parsed.municipality})"
            val summary = "${parsed.dateText} ${parsed.timeText} • R$ ${String.format(Locale.US, "%.2f", parsed.amount)}"
            val expectedTripId = existingTripIdByUuid[parsed.tripUuid]

            if (existingByUuid != null) {
                if (existingByUuid.deletedAt == null &&
                    dbVehicle != null &&
                    matchedBatch != null &&
                    expectedTripId != null &&
                    sameToll(existingByUuid, parsed, dbVehicle.id, matchedBatch.id, expectedTripId)
                ) {
                    ignoredExisting++
                    diagnostics.add(
                        SelectiveRecoveryItemDiagnostic(
                            entityType = AdxProtocol.ENTITY_TOLL_ENTRIES,
                            syncUuid = tollUuid,
                            title = title,
                            summary = summary,
                            disposition = SelectiveItemDisposition.ALREADY_EXISTS_IDENTICAL,
                            reason = "Já existe no banco com conteúdo e vínculos idênticos"
                        )
                    )
                } else {
                    conflicts++
                    val reason = "Conflito: pedágio já existe com syncUuid=$tollUuid e conteúdo/vínculo divergente."
                    blockingErrors.add(reason)
                    diagnostics.add(
                        SelectiveRecoveryItemDiagnostic(
                            entityType = AdxProtocol.ENTITY_TOLL_ENTRIES,
                            syncUuid = tollUuid,
                            title = title,
                            summary = summary,
                            disposition = SelectiveItemDisposition.CONFLICT,
                            reason = reason
                        )
                    )
                }
            } else {
                val semanticDup = dbTolls.firstOrNull {
                    it.deletedAt == null && isSemanticallyEquivalentToll(it, parsed)
                }
                if (semanticDup != null) {
                    conflicts++
                    val reason = "Conflito de duplicidade: já existe passagem equivalente (${semanticDup.dateText} ${semanticDup.timeText} R$ ${semanticDup.amount}) com outro syncUuid (${semanticDup.syncUuid})."
                    blockingErrors.add(reason)
                    diagnostics.add(
                        SelectiveRecoveryItemDiagnostic(
                            entityType = AdxProtocol.ENTITY_TOLL_ENTRIES,
                            syncUuid = tollUuid,
                            title = title,
                            summary = summary,
                            disposition = SelectiveItemDisposition.CONFLICT,
                            reason = reason
                        )
                    )
                } else if (!dependencyCheck.vehiclePresent || !dependencyCheck.veloeBatchPresent) {
                    diagnostics.add(
                        SelectiveRecoveryItemDiagnostic(
                            entityType = AdxProtocol.ENTITY_TOLL_ENTRIES,
                            syncUuid = tollUuid,
                            title = title,
                            summary = summary,
                            disposition = SelectiveItemDisposition.MISSING_DEPENDENCY,
                            reason = "Aguardando dependência de veículo/lote Veloe"
                        )
                    )
                } else {
                    tollsToInsert++
                    diagnostics.add(
                        SelectiveRecoveryItemDiagnostic(
                            entityType = AdxProtocol.ENTITY_TOLL_ENTRIES,
                            syncUuid = tollUuid,
                            title = title,
                            summary = summary,
                            disposition = SelectiveItemDisposition.TO_INSERT
                        )
                    )
                }
            }
        }

        // 2.3 Lançamentos financeiros autorizados
        for (revUuid in AdxSelectiveRecoverySpec.AUTHORIZED_REVENUE_UUIDS) {
            val parsed = bundle.revenuesByUuid[revUuid] ?: continue
            val existingByUuid = dbRevsByUuid[revUuid]
            val title = "${parsed.category}: ${parsed.description}"
            val summary = "${parsed.status} • R$ ${String.format(Locale.US, "%.2f", parsed.totalAmount)}"
            val expectedTripId = existingTripIdByUuid[parsed.tripUuid]

            if (existingByUuid != null) {
                if (existingByUuid.deletedAt == null &&
                    dbVehicle != null &&
                    expectedTripId != null &&
                    sameRevenue(existingByUuid, parsed, dbVehicle.id, expectedTripId)
                ) {
                    ignoredExisting++
                    diagnostics.add(
                        SelectiveRecoveryItemDiagnostic(
                            entityType = AdxProtocol.ENTITY_REVENUE_ENTRIES,
                            syncUuid = revUuid,
                            title = title,
                            summary = summary,
                            disposition = SelectiveItemDisposition.ALREADY_EXISTS_IDENTICAL,
                            reason = "Já existe no banco com conteúdo e vínculo idênticos"
                        )
                    )
                } else {
                    conflicts++
                    val reason = "Conflito: receita já existe com syncUuid=$revUuid e conteúdo/vínculo divergente."
                    blockingErrors.add(reason)
                    diagnostics.add(
                        SelectiveRecoveryItemDiagnostic(
                            entityType = AdxProtocol.ENTITY_REVENUE_ENTRIES,
                            syncUuid = revUuid,
                            title = title,
                            summary = summary,
                            disposition = SelectiveItemDisposition.CONFLICT,
                            reason = reason
                        )
                    )
                }
            } else {
                val semanticDup = dbRevs.firstOrNull {
                    it.deletedAt == null && isSemanticallyEquivalentRevenue(it, parsed, expectedTripId)
                }
                if (semanticDup != null) {
                    conflicts++
                    val reason = "Conflito de duplicidade: já existe receita equivalente (${semanticDup.category} R$ ${semanticDup.totalAmount}) com outro syncUuid (${semanticDup.syncUuid})."
                    blockingErrors.add(reason)
                    diagnostics.add(
                        SelectiveRecoveryItemDiagnostic(
                            entityType = AdxProtocol.ENTITY_REVENUE_ENTRIES,
                            syncUuid = revUuid,
                            title = title,
                            summary = summary,
                            disposition = SelectiveItemDisposition.CONFLICT,
                            reason = reason
                        )
                    )
                } else if (!dependencyCheck.vehiclePresent) {
                    diagnostics.add(
                        SelectiveRecoveryItemDiagnostic(
                            entityType = AdxProtocol.ENTITY_REVENUE_ENTRIES,
                            syncUuid = revUuid,
                            title = title,
                            summary = summary,
                            disposition = SelectiveItemDisposition.MISSING_DEPENDENCY,
                            reason = "Aguardando dependência de veículo"
                        )
                    )
                } else {
                    revenuesToInsert++
                    diagnostics.add(
                        SelectiveRecoveryItemDiagnostic(
                            entityType = AdxProtocol.ENTITY_REVENUE_ENTRIES,
                            syncUuid = revUuid,
                            title = title,
                            summary = summary,
                            disposition = SelectiveItemDisposition.TO_INSERT
                        )
                    )
                }
            }
        }

        if (bundle.ignoredUnlistedRecordsCount > 0) {
            warnings.add(
                "${bundle.ignoredUnlistedRecordsCount} registro(s) fora da allowlist de 04/12/2026 serão estritamente ignorados."
            )
        }
        if (ignoredExisting == AdxSelectiveRecoverySpec.ALL_AUTHORIZED_RECORD_UUIDS.size && blockingErrors.isEmpty()) {
            warnings.add("Todos os 8 registros autorizados de 04/12/2026 já estão presentes e idênticos no banco.")
        }

        val totalDist = bundle.tripsByUuid.values.sumOf {
            ((it.endOdometer ?: it.startOdometer) - it.startOdometer).coerceAtLeast(0.0)
        }
        val kmRevTotal = bundle.revenuesByUuid.values
            .filter { it.category == "KM_REIMBURSEMENT" }
            .sumOf { it.totalAmount }
        val tollTotal = bundle.tollsByUuid.values.sumOf { it.amount }
        val tollRevTotal = bundle.revenuesByUuid.values
            .filter { it.category == "TOLL_REIMBURSEMENT" }
            .sumOf { it.totalAmount }

        return AdxSelectiveRecoveryPreview(
            packageMetadata = bundle.metadata,
            dependencyCheck = dependencyCheck,
            itemDiagnostics = diagnostics,
            tripsToInsertCount = tripsToInsert,
            tollsToInsertCount = tollsToInsert,
            revenuesToInsertCount = revenuesToInsert,
            ignoredExistingCount = ignoredExisting,
            conflictCount = conflicts,
            totalAuthorizedTripsInPackage = bundle.tripsByUuid.size,
            totalAuthorizedTollsInPackage = bundle.tollsByUuid.size,
            totalAuthorizedRevenuesInPackage = bundle.revenuesByUuid.size,
            ignoredUnlistedRecordsCount = bundle.ignoredUnlistedRecordsCount,
            expectedTripDistanceKm = totalDist,
            expectedKmReimbursementTotal = kmRevTotal,
            expectedTollTotal = tollTotal,
            expectedTollReimbursementTotal = tollRevTotal,
            blockingErrors = blockingErrors.distinct(),
            warnings = warnings.distinct()
        )
    }

    private fun parseTripRecord(
        obj: JSONObject,
        errors: MutableList<String>
    ): ParsedAuthorizedTrip? {
        val syncUuid = AdxSelectiveRecoverySpec.normalizeUuid(obj.optString("syncUuid", ""))
        val vehicleUuid = AdxSelectiveRecoverySpec.normalizeUuid(obj.optString("vehicleUuid", ""))
        val deletedAt = if (obj.isNull("deletedAt") || !obj.has("deletedAt")) null else obj.optLong("deletedAt")
        if (deletedAt != null) {
            errors.add("Viagem autorizada '$syncUuid' está marcada como excluída (deletedAt != null) no pacote.")
            return null
        }
        if (vehicleUuid != AdxSelectiveRecoverySpec.VEHICLE_UUID) {
            errors.add("Viagem autorizada '$syncUuid' referencia vehicleUuid inesperado: '$vehicleUuid'.")
            return null
        }
        val kmObj = obj.optJSONObject("kmReimbursement")
        val kmRateUuid = kmObj?.optString("kmRateConfigUuid", "")
            ?.takeIf { it.isNotBlank() && !kmObj.isNull("kmRateConfigUuid") }
            ?.let { AdxSelectiveRecoverySpec.normalizeUuid(it) }
        if (kmRateUuid != null && kmRateUuid != AdxSelectiveRecoverySpec.KM_RATE_CONFIG_UUID) {
            errors.add("Viagem autorizada '$syncUuid' referencia kmRateConfigUuid inesperado: '$kmRateUuid'.")
            return null
        }

        val startTs = obj.optLong("startTimestamp", 0L)
        val endTs = if (obj.has("endTimestamp") && !obj.isNull("endTimestamp")) obj.optLong("endTimestamp") else null
        val origin = obj.optString("origin", "").trim()
        val destination = obj.optString("destination", "").trim()
        val startOdo = obj.optDouble("startOdometer", Double.NaN)
        val endOdo = if (obj.has("endOdometer") && !obj.isNull("endOdometer")) obj.optDouble("endOdometer", Double.NaN) else null
        val rawPurpose = obj.optString("purpose", "TRABALHO").trim().uppercase(Locale.US)
        val purpose = if (rawPurpose == "WORK") "TRABALHO" else rawPurpose
        val rateCents = obj.optLong("ratePerKmCents", -1L)

        if (startTs <= 0L || endTs == null || endTs < startTs) {
            errors.add("Viagem autorizada '$syncUuid' possui timestamps inválidos.")
            return null
        }
        if (origin.isBlank() || destination.isBlank()) {
            errors.add("Viagem autorizada '$syncUuid' sem origem/destino.")
            return null
        }
        if (!startOdo.isFinite() || endOdo == null || !endOdo.isFinite() || endOdo <= startOdo) {
            errors.add("Viagem autorizada '$syncUuid' com odômetro inválido.")
            return null
        }
        if (purpose != "TRABALHO") {
            errors.add("Viagem autorizada '$syncUuid' possui finalidade inesperada: '$purpose'.")
            return null
        }
        if (rateCents <= 0L) {
            errors.add("Viagem autorizada '$syncUuid' sem ratePerKmCents válido.")
            return null
        }

        return ParsedAuthorizedTrip(
            syncUuid = syncUuid,
            syncUuidStrategy = SyncUuidStrategy.normalize(
                obj.optString("syncUuidStrategy", ""),
                SyncUuidStrategy.PERSISTED_UUID_V4
            ),
            vehicleUuid = vehicleUuid,
            kmRateConfigUuid = kmRateUuid,
            startTimestamp = startTs,
            endTimestamp = endTs,
            origin = origin,
            destination = destination,
            startOdometer = startOdo,
            endOdometer = endOdo,
            purpose = purpose,
            ratePerKm = AdxSelectiveRecoverySpec.centsToDouble(rateCents),
            isResidence = obj.optBoolean("isResidence", false),
            notes = obj.optString("notes", ""),
            createdAt = obj.optLong("createdAt", startTs),
            updatedAt = obj.optLong("updatedAt", endTs),
            deletedAt = null,
            gpsDistanceKm = obj.optDouble("gpsDistanceKm", Double.NaN).takeIf { it.isFinite() && it >= 0.0 },
            gpsMaxSpeedKmh = obj.optDouble("gpsMaxSpeedKmh", Double.NaN).takeIf { it.isFinite() && it in 0.0..260.0 },
            gpsMovingTimeMs = if (obj.has("gpsMovingTimeMs") && !obj.isNull("gpsMovingTimeMs")) obj.optLong("gpsMovingTimeMs").coerceAtLeast(0L) else null,
            gpsStoppedTimeMs = if (obj.has("gpsStoppedTimeMs") && !obj.isNull("gpsStoppedTimeMs")) obj.optLong("gpsStoppedTimeMs").coerceAtLeast(0L) else null,
            odometerRecoveredDistanceKm = obj.optDouble("odometerRecoveredDistanceKm", Double.NaN).takeIf { it.isFinite() && it >= 0.0 },
            gpsLastFixTimestampMs = if (obj.has("gpsLastFixTimestampMs") && !obj.isNull("gpsLastFixTimestampMs")) obj.optLong("gpsLastFixTimestampMs") else null,
            gpsLossDetectedAtMs = if (obj.has("gpsLossDetectedAtMs") && !obj.isNull("gpsLossDetectedAtMs")) obj.optLong("gpsLossDetectedAtMs") else null,
            hasUnmeasuredGpsGap = if (obj.has("hasUnmeasuredGpsGap") && !obj.isNull("hasUnmeasuredGpsGap")) obj.optBoolean("hasUnmeasuredGpsGap") else null,
            distanceSource = obj.optString("distanceSource").takeIf { it.isNotBlank() },
            fuelReferenceKmL = obj.optDouble("fuelReferenceKmL", Double.NaN).takeIf { it.isFinite() && it > 0.0 },
            autonomyStartKm = obj.optDouble("autonomyStartKm", Double.NaN).takeIf { it.isFinite() && it >= 0.0 },
            autonomyEndKm = obj.optDouble("autonomyEndKm", Double.NaN).takeIf { it.isFinite() && it >= 0.0 },
            estimatedDrivingFuelLiters = obj.optDouble("estimatedDrivingFuelLiters", Double.NaN).takeIf { it.isFinite() && it >= 0.0 },
            idleTimeMs = if (obj.has("idleTimeMs") && !obj.isNull("idleTimeMs")) obj.optLong("idleTimeMs").coerceAtLeast(0L) else null,
            estimatedIdleFuelLiters = obj.optDouble("estimatedIdleFuelLiters", Double.NaN).takeIf { it.isFinite() && it >= 0.0 },
            estimatedTotalFuelLiters = obj.optDouble("estimatedTotalFuelLiters", Double.NaN).takeIf { it.isFinite() && it >= 0.0 },
            fuelTypeAtStart = obj.optString("fuelTypeAtStart").takeIf { it.isNotBlank() },
            fuelEstimateMethod = obj.optString("fuelEstimateMethod").takeIf { it.isNotBlank() }
        )
    }

    private fun parseTollRecord(
        obj: JSONObject,
        errors: MutableList<String>
    ): ParsedAuthorizedToll? {
        val syncUuid = AdxSelectiveRecoverySpec.normalizeUuid(obj.optString("syncUuid", ""))
        val vehicleUuid = AdxSelectiveRecoverySpec.normalizeUuid(obj.optString("vehicleUuid", ""))
        val batchUuid = AdxSelectiveRecoverySpec.normalizeUuid(obj.optString("batchUuid", ""))
        val tripUuid = AdxSelectiveRecoverySpec.normalizeUuid(obj.optString("tripUuid", ""))
        val deletedAt = if (obj.isNull("deletedAt") || !obj.has("deletedAt")) null else obj.optLong("deletedAt")
        if (deletedAt != null) {
            errors.add("Pedágio autorizado '$syncUuid' está marcado como excluído no pacote.")
            return null
        }
        if (vehicleUuid != AdxSelectiveRecoverySpec.VEHICLE_UUID) {
            errors.add("Pedágio autorizado '$syncUuid' referencia vehicleUuid inesperado: '$vehicleUuid'.")
            return null
        }
        if (batchUuid != AdxSelectiveRecoverySpec.VELOE_BATCH_UUID) {
            errors.add("Pedágio autorizado '$syncUuid' referencia batchUuid inesperado: '$batchUuid'.")
            return null
        }
        val expectedTripUuid = AdxSelectiveRecoverySpec.EXPECTED_TOLL_TO_TRIP_UUID[syncUuid]
        if (expectedTripUuid == null || tripUuid != expectedTripUuid) {
            errors.add("Pedágio autorizado '$syncUuid' referencia tripUuid '$tripUuid' diferente do esperado '$expectedTripUuid'.")
            return null
        }
        val amountCents = obj.optLong("amountCents", -1L)
        if (amountCents <= 0L) {
            errors.add("Pedágio autorizado '$syncUuid' sem amountCents positivo.")
            return null
        }
        val passageTs = obj.optLong("passageTimestamp", 0L)
        if (passageTs <= 0L) {
            errors.add("Pedágio autorizado '$syncUuid' com passageTimestamp inválido.")
            return null
        }

        return ParsedAuthorizedToll(
            syncUuid = syncUuid,
            syncUuidStrategy = SyncUuidStrategy.normalize(
                obj.optString("syncUuidStrategy", ""),
                SyncUuidStrategy.PERSISTED_UUID_V4
            ),
            vehicleUuid = vehicleUuid,
            batchUuid = batchUuid,
            tripUuid = tripUuid,
            batchCode = obj.optString("batchCode", ""),
            sourcePdfName = obj.optString("sourcePdfName", ""),
            passageTimestamp = passageTs,
            dateText = obj.optString("dateText", ""),
            timeText = obj.optString("timeText", ""),
            concessionaire = obj.optString("concessionaire", ""),
            highway = obj.optString("highway", ""),
            municipality = obj.optString("municipality", ""),
            plaza = obj.optString("plaza", ""),
            paymentMethod = obj.optString("paymentMethod", ""),
            entryOrigin = obj.optString("entryOrigin", "VELOE_IMPORT"),
            amount = AdxSelectiveRecoverySpec.centsToDouble(amountCents),
            isPaid = obj.optBoolean("isPaid", true),
            isReimbursable = obj.optBoolean("isReimbursable", true),
            isReimbursed = obj.optBoolean("isReimbursed", false),
            reimbursedAt = if (obj.has("reimbursedAt") && !obj.isNull("reimbursedAt")) obj.optLong("reimbursedAt") else null,
            dedupKey = obj.optString("dedupKey", ""),
            associationStatus = TollAssociationStatus.normalize(obj.optString("associationStatus", TollAssociationStatus.ASSOCIATED)),
            createdAt = obj.optLong("createdAt", passageTs),
            updatedAt = obj.optLong("updatedAt", passageTs),
            deletedAt = null
        )
    }

    private fun parseRevenueRecord(
        obj: JSONObject,
        errors: MutableList<String>
    ): ParsedAuthorizedRevenue? {
        val syncUuid = AdxSelectiveRecoverySpec.normalizeUuid(obj.optString("syncUuid", ""))
        val vehicleUuid = AdxSelectiveRecoverySpec.normalizeUuid(obj.optString("vehicleUuid", ""))
        val tripUuid = AdxSelectiveRecoverySpec.normalizeUuid(obj.optString("tripUuid", ""))
        val deletedAt = if (obj.isNull("deletedAt") || !obj.has("deletedAt")) null else obj.optLong("deletedAt")
        if (deletedAt != null) {
            errors.add("Receita autorizada '$syncUuid' está marcada como excluída no pacote.")
            return null
        }
        if (vehicleUuid != AdxSelectiveRecoverySpec.VEHICLE_UUID) {
            errors.add("Receita autorizada '$syncUuid' referencia vehicleUuid inesperado: '$vehicleUuid'.")
            return null
        }
        val expectedSpec = AdxSelectiveRecoverySpec.EXPECTED_REVENUE_SPECS[syncUuid]
        if (expectedSpec == null) {
            errors.add("Receita '$syncUuid' não faz parte da allowlist.")
            return null
        }
        val (expectedTripUuid, expectedCategory) = expectedSpec
        val category = obj.optString("category", "").trim()
        if (tripUuid != expectedTripUuid || category != expectedCategory) {
            errors.add(
                "Receita autorizada '$syncUuid' com vínculo/categoria divergente (trip='$tripUuid' esp='$expectedTripUuid', cat='$category' esp='$expectedCategory')."
            )
            return null
        }
        val totalCents = obj.optLong("totalAmountCents", -1L)
        val receivedCents = obj.optLong("receivedAmountCents", 0L)
        if (totalCents <= 0L || receivedCents < 0L) {
            errors.add("Receita autorizada '$syncUuid' com valores financeiros inválidos.")
            return null
        }
        val requestedAmount = if (obj.has("requestedAmountCents") && !obj.isNull("requestedAmountCents")) {
            AdxSelectiveRecoverySpec.centsToDouble(obj.optLong("requestedAmountCents"))
        } else {
            null
        }
        val requestedAt = if (obj.has("requestedAt") && !obj.isNull("requestedAt")) {
            obj.optLong("requestedAt")
        } else {
            null
        }
        val requestBatchCode = if (obj.has("requestBatchCode") && !obj.isNull("requestBatchCode")) {
            obj.optString("requestBatchCode", "").ifBlank { null }
        } else {
            null
        }
        val refDate = obj.optLong("referenceDate", 0L)

        return ParsedAuthorizedRevenue(
            syncUuid = syncUuid,
            syncUuidStrategy = SyncUuidStrategy.normalize(
                obj.optString("syncUuidStrategy", ""),
                SyncUuidStrategy.PERSISTED_UUID_V4
            ),
            vehicleUuid = vehicleUuid,
            tripUuid = tripUuid,
            category = category,
            description = obj.optString("description", ""),
            totalAmount = AdxSelectiveRecoverySpec.centsToDouble(totalCents),
            receivedAmount = AdxSelectiveRecoverySpec.centsToDouble(receivedCents),
            status = obj.optString("status", "PENDENTE"),
            referenceDate = refDate,
            payer = obj.optString("payer", ""),
            notes = obj.optString("notes", ""),
            requestedAt = requestedAt,
            requestedAmount = requestedAmount,
            requestBatchCode = requestBatchCode,
            createdAt = obj.optLong("createdAt", refDate),
            updatedAt = obj.optLong("updatedAt", refDate),
            deletedAt = null
        )
    }

    private fun extractBatchMeta(bytes: ByteArray): ParsedPackageBatchMeta? {
        val obj = parseJsonObject(bytes, "entities/${AdxProtocol.ENTITY_TOLL_IMPORT_BATCHES}.json")
        val arr = obj.optJSONArray("records") ?: return null
        for (i in 0 until arr.length()) {
            val rec = arr.optJSONObject(i) ?: continue
            val uuid = AdxSelectiveRecoverySpec.normalizeUuid(rec.optString("syncUuid", ""))
            if (uuid == AdxSelectiveRecoverySpec.VELOE_BATCH_UUID) {
                return ParsedPackageBatchMeta(
                    syncUuid = uuid,
                    batchCode = rec.optString("batchCode", ""),
                    sourceFileSha256 = rec.optString("sourceFileSha256", "")
                )
            }
        }
        return null
    }

    private fun extractKmRateMeta(bytes: ByteArray): ParsedPackageKmRateMeta? {
        val obj = parseJsonObject(bytes, "entities/${AdxProtocol.ENTITY_KM_RATE_CONFIGS}.json")
        val arr = obj.optJSONArray("records") ?: return null
        for (i in 0 until arr.length()) {
            val rec = arr.optJSONObject(i) ?: continue
            val uuid = AdxSelectiveRecoverySpec.normalizeUuid(rec.optString("syncUuid", ""))
            if (uuid == AdxSelectiveRecoverySpec.KM_RATE_CONFIG_UUID) {
                val cents = rec.optLong("ratePerKmCents", 0L)
                return ParsedPackageKmRateMeta(
                    syncUuid = uuid,
                    ratePerKm = AdxSelectiveRecoverySpec.centsToDouble(cents),
                    effectiveFrom = rec.optLong("effectiveFrom", 0L),
                    effectiveTo = if (rec.has("effectiveTo") && !rec.isNull("effectiveTo")) rec.optLong("effectiveTo") else null
                )
            }
        }
        return null
    }

    private fun validateAuthorizedLinks(
        linksJson: JSONObject,
        errors: MutableList<String>
    ) {
        val arr = linksJson.optJSONArray("links") ?: return
        for (i in 0 until arr.length()) {
            val link = arr.optJSONObject(i) ?: continue
            val fromUuid = AdxSelectiveRecoverySpec.normalizeUuid(link.optString("fromSyncUuid", ""))
            if (fromUuid !in AdxSelectiveRecoverySpec.ALL_AUTHORIZED_RECORD_UUIDS) continue

            val relation = link.optString("relation", "")
            val toUuid = AdxSelectiveRecoverySpec.normalizeUuid(link.optString("toSyncUuid", ""))
            when (relation) {
                "belongs_to_vehicle" -> if (toUuid != AdxSelectiveRecoverySpec.VEHICLE_UUID) {
                    errors.add("Vínculo 'belongs_to_vehicle' divergente para '$fromUuid': '$toUuid'.")
                }
                "uses_km_rate_config" -> if (toUuid != AdxSelectiveRecoverySpec.KM_RATE_CONFIG_UUID) {
                    errors.add("Vínculo 'uses_km_rate_config' divergente para '$fromUuid': '$toUuid'.")
                }
                "imported_in_batch" -> if (toUuid != AdxSelectiveRecoverySpec.VELOE_BATCH_UUID) {
                    errors.add("Vínculo 'imported_in_batch' divergente para '$fromUuid': '$toUuid'.")
                }
                "associated_with_trip" -> {
                    val expected = AdxSelectiveRecoverySpec.EXPECTED_TOLL_TO_TRIP_UUID[fromUuid]
                    if (expected != null && toUuid != expected) {
                        errors.add("Vínculo 'associated_with_trip' divergente para '$fromUuid': '$toUuid'.")
                    }
                }
                "derived_from_trip" -> {
                    val expected = AdxSelectiveRecoverySpec.EXPECTED_REVENUE_SPECS[fromUuid]?.first
                    if (expected != null && toUuid != expected) {
                        errors.add("Vínculo 'derived_from_trip' divergente para '$fromUuid': '$toUuid'.")
                    }
                }
            }
        }
    }

    private fun sameTrip(db: TripEntryEntity, parsed: ParsedAuthorizedTrip, expectedVehicleId: Long): Boolean =
        db.vehicleId == expectedVehicleId &&
            db.startTimestamp == parsed.startTimestamp &&
            db.endTimestamp == parsed.endTimestamp &&
            db.origin.trim() == parsed.origin.trim() &&
            db.destination.trim() == parsed.destination.trim() &&
            sameDouble(db.startOdometer, parsed.startOdometer) &&
            sameDouble(db.endOdometer, parsed.endOdometer) &&
            db.purpose.trim().equals(parsed.purpose.trim(), ignoreCase = true) &&
            cents(db.ratePerKm) == cents(parsed.ratePerKm) &&
            db.isResidence == parsed.isResidence &&
            db.notes.trim() == parsed.notes.trim()

    private fun isSemanticallyEquivalentTrip(db: TripEntryEntity, parsed: ParsedAuthorizedTrip): Boolean {
        val sameTimestamps = db.startTimestamp == parsed.startTimestamp && db.endTimestamp == parsed.endTimestamp
        val sameOdometers = sameDouble(db.startOdometer, parsed.startOdometer) &&
            sameDouble(db.endOdometer, parsed.endOdometer)
        val sameRoute = db.origin.trim().equals(parsed.origin.trim(), ignoreCase = true) &&
            db.destination.trim().equals(parsed.destination.trim(), ignoreCase = true)
        return (sameTimestamps && sameRoute) || (sameOdometers && sameRoute)
    }

    private fun sameToll(
        db: TollEntryEntity,
        parsed: ParsedAuthorizedToll,
        expectedVehicleId: Long,
        expectedBatchId: Long,
        expectedTripId: Long
    ): Boolean =
        db.vehicleId == expectedVehicleId &&
            db.batchId == expectedBatchId &&
            db.tripId == expectedTripId &&
            db.passageTimestamp == parsed.passageTimestamp &&
            db.dateText.trim() == parsed.dateText.trim() &&
            db.timeText.trim() == parsed.timeText.trim() &&
            db.concessionaire.trim() == parsed.concessionaire.trim() &&
            db.highway.trim() == parsed.highway.trim() &&
            db.municipality.trim() == parsed.municipality.trim() &&
            cents(db.amount) == cents(parsed.amount) &&
            db.isPaid == parsed.isPaid &&
            db.isReimbursable == parsed.isReimbursable &&
            db.isReimbursed == parsed.isReimbursed &&
            db.reimbursedAt == parsed.reimbursedAt &&
            db.entryOrigin.trim() == parsed.entryOrigin.trim() &&
            db.associationStatus == TollAssociationStatus.ASSOCIATED

    private fun isSemanticallyEquivalentToll(db: TollEntryEntity, parsed: ParsedAuthorizedToll): Boolean =
        db.passageTimestamp == parsed.passageTimestamp &&
            cents(db.amount) == cents(parsed.amount) &&
            db.concessionaire.trim().equals(parsed.concessionaire.trim(), ignoreCase = true) &&
            db.highway.trim().equals(parsed.highway.trim(), ignoreCase = true)

    private fun sameRevenue(
        db: RevenueEntryEntity,
        parsed: ParsedAuthorizedRevenue,
        expectedVehicleId: Long,
        expectedTripId: Long
    ): Boolean =
        db.vehicleId == expectedVehicleId &&
            db.tripId == expectedTripId &&
            db.category.trim() == parsed.category.trim() &&
            db.description.trim() == parsed.description.trim() &&
            cents(db.totalAmount) == cents(parsed.totalAmount) &&
            cents(db.receivedAmount) == cents(parsed.receivedAmount) &&
            db.status.trim() == parsed.status.trim() &&
            db.referenceDate == parsed.referenceDate &&
            db.payer.trim() == parsed.payer.trim() &&
            db.notes.trim() == parsed.notes.trim()

    private fun isSemanticallyEquivalentRevenue(
        db: RevenueEntryEntity,
        parsed: ParsedAuthorizedRevenue,
        expectedTripId: Long?
    ): Boolean {
        if (expectedTripId != null &&
            db.tripId == expectedTripId &&
            db.category.trim() == parsed.category.trim()
        ) {
            return true
        }
        return db.referenceDate == parsed.referenceDate &&
            db.category.trim() == parsed.category.trim() &&
            cents(db.totalAmount) == cents(parsed.totalAmount) &&
            db.description.trim().equals(parsed.description.trim(), ignoreCase = true)
    }

    private fun readZipEntriesSafely(zipBytes: ByteArray): TreeMap<String, ByteArray> {
        val entries = TreeMap<String, ByteArray>()
        var totalDecompressed = 0L
        var entryCount = 0

        ZipInputStream(ByteArrayInputStream(zipBytes)).use { zis ->
            val buffer = ByteArray(8192)
            while (true) {
                val entry = zis.nextEntry ?: break
                val name = entry.name
                require(name.isNotBlank()) { "Entrada ZIP com nome vazio rejeitada." }
                require(!name.contains("..") && !name.startsWith("/") && !name.contains("\\")) {
                    "Caminho inseguro detectado no arquivo .adx: '$name'."
                }
                if (entry.isDirectory) {
                    zis.closeEntry()
                    continue
                }
                entryCount++
                require(entryCount <= AdxSelectiveRecoverySpec.MAX_ADX_ZIP_ENTRIES) {
                    "Pacote .adx excede o limite de entradas permitidas."
                }
                require(!entries.containsKey(name)) {
                    "Entrada duplicada no ZIP .adx: '$name'."
                }

                val baos = ByteArrayOutputStream()
                while (true) {
                    val read = zis.read(buffer)
                    if (read <= 0) break
                    totalDecompressed += read
                    require(totalDecompressed <= AdxSelectiveRecoverySpec.MAX_ADX_DECOMPRESSED_BYTES) {
                        "Conteúdo descompactado do .adx excede o limite seguro."
                    }
                    baos.write(buffer, 0, read)
                }
                entries[name] = baos.toByteArray()
                zis.closeEntry()
            }
        }

        require(entries.isNotEmpty()) { "Arquivo não é um pacote ZIP .adx válido ou está vazio." }
        return entries
    }

    private fun parseJsonObject(bytes: ByteArray, path: String): JSONObject =
        runCatching { JSONObject(bytes.toString(Charsets.UTF_8)) }.getOrElse { err ->
            throw IllegalArgumentException("JSON inválido em '$path': ${err.message}", err)
        }

    private fun readStr(obj: JSONObject, vararg keys: String): String {
        for (key in keys) {
            if (obj.has(key) && !obj.isNull(key)) {
                val v = obj.optString(key, "").trim()
                if (v.isNotEmpty()) return v
            }
        }
        return ""
    }

    private fun readBoundedBytesFromUri(uri: Uri): ByteArray {
        val stream = context.contentResolver.openInputStream(uri)
            ?: throw IllegalArgumentException("Não foi possível abrir o arquivo .adx selecionado via Android SAF.")
        return stream.use { input ->
            val max = AdxSelectiveRecoverySpec.MAX_ADX_ZIP_BYTES
            val buffer = ByteArray(16 * 1024)
            val baos = ByteArrayOutputStream(32 * 1024)
            var total = 0L
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                if (read == 0) continue
                total += read
                require(total <= max) {
                    "Arquivo .adx excede o limite de segurança de ${max / (1024 * 1024)} MB."
                }
                baos.write(buffer, 0, read)
            }
            baos.toByteArray()
        }
    }

    private fun readBoundedBytesFromFile(file: File): ByteArray {
        require(file.exists() && file.isFile) { "Arquivo .adx não encontrado: ${file.name}" }
        require(file.length() <= AdxSelectiveRecoverySpec.MAX_ADX_ZIP_BYTES) {
            "Arquivo .adx excede o limite de segurança."
        }
        return file.readBytes()
    }

    private fun cents(value: Double): Long = (value * 100.0).roundToLong()

    private fun sameDouble(a: Double?, b: Double?): Boolean {
        if (a == null && b == null) return true
        if (a == null || b == null) return false
        return abs(a - b) < 0.005
    }
}
