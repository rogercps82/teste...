package com.example.backup

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.room.withTransaction
import com.example.core.datastore.PreferencesManager
import com.example.database.AutovexDatabase
import com.example.database.ExpenseScope
import com.example.database.PreMigrationBackupResult
import com.example.database.PreMigrationBackupValidationResult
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
import com.example.domain.model.BarAutonomyCalibrationEngine
import com.example.domain.model.BarAutonomySimulationRecord
import com.example.domain.model.DefaultMaintenanceCatalog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicInteger

data class BackupPreviewSummary(
    val schemaVersion: Int,
    val timestamp: Long,
    val vehicleLabel: String,
    val fuelCount: Int,
    val maintenanceCount: Int,
    val financialCount: Int,
    val plansCount: Int,
    val alertsCount: Int,
    val tollBatchesCount: Int = 0,
    val tollEntriesCount: Int = 0,
    val tollReimbursementHistoryCount: Int = 0,
    val tripsCount: Int = 0,
    val revenuesCount: Int = 0,
    val revenuePaymentsCount: Int = 0,
    val kmRateConfigsCount: Int = 0,
    val barSimulatorRecordsCount: Int = 0,
    val barSimulatorAssociatedCount: Int = 0,
    val barSimulatorPendingCount: Int = 0,
    val barSimulatorLastBars: Int? = null,
    val barSimulatorLastFuel: String? = null,
    val measurementsCount: Int = 0,
    val odometerHistoryCount: Int = 0,
    val integrityVerified: Boolean = false,
    val unknownTopLevelFields: List<String> = emptyList()
)

/**
 * Relatório detalhado da validação segura pré-restauração para backups binários pré-migração.
 *
 * IMPORTANTE: A validação pré-restauração NUNCA substitui, fecha ou modifica o banco ativo.
 * Ela apenas verifica todas as salvaguardas obrigatórias antes que uma restauração explícita
 * possa ser autorizada no futuro.
 */
data class PreRestoreValidationReport(
    val isReadyToRestore: Boolean,
    val backupValidation: PreMigrationBackupValidationResult,
    val manifestValid: Boolean,
    val sha256Valid: Boolean,
    val sqliteIntegrityValid: Boolean,
    val foreignKeyCheckValid: Boolean,
    val roomVersionCompatible: Boolean,
    val userConfirmed: Boolean,
    val safetyBackupGuaranteed: Boolean,
    val safetyBackupFile: File? = null,
    val safetyBackupManifestFile: File? = null,
    val blockingReasons: List<String> = emptyList()
)

class BackupManager(
    private val context: Context,
    private val database: AutovexDatabase,
    private val preferencesManager: PreferencesManager
) {
    companion object {
        private const val TAG = "AutovexBackupManager"
        const val CURRENT_SCHEMA_VERSION = 10
        const val SUPPORTED_ROOM_VERSION = PreMigrationDatabaseBackup.CURRENT_SUPPORTED_ROOM_VERSION
        const val APP_NAME = "AUTOVEX 2.0"
        internal const val MAX_BACKUP_JSON_BYTES = 32L * 1024L * 1024L
        const val RESTORE_WARNING_MESSAGE =
            "A restauração substituirá os dados atuais do aplicativo pelos dados contidos no backup selecionado. Faça uma cópia dos dados atuais antes de continuar."

        private val activeRestoreCounter = AtomicInteger(0)
        private val _isRestoreInProgress = MutableStateFlow(false)
        val isRestoreInProgress: StateFlow<Boolean> = _isRestoreInProgress.asStateFlow()

        internal fun beginRestoreOperation() {
            if (activeRestoreCounter.incrementAndGet() > 0) {
                _isRestoreInProgress.value = true
            }
        }

        internal fun endRestoreOperation() {
            val remaining = activeRestoreCounter.updateAndGet { current -> (current - 1).coerceAtLeast(0) }
            if (remaining == 0) {
                _isRestoreInProgress.value = false
            }
        }

        internal val KNOWN_TOP_LEVEL_KEYS = setOf(
            "app",
            "schema_version",
            "room_db_version",
            "timestamp",
            "backup_type",
            "device_offline_mode",
            "vehicle",
            "fuel_entries",
            "measurement_entries",
            "financial_entries",
            "maintenance_entries",
            "maintenance_plans",
            "trip_entries",
            "alert_records",
            "toll_import_batches",
            "toll_entries",
            "toll_reimbursement_history",
            "revenue_entries",
            "revenue_payments",
            "km_rate_configs",
            "preferences",
            "telemetry_limits",
            "record_counts",
            "integrity_sha256"
        )

        internal fun computePayloadIntegritySha256(json: JSONObject): String {
            val canonicalPayload = canonicalizeJsonObject(json, excludeKeys = setOf("integrity_sha256"))
            val digest = MessageDigest.getInstance("SHA-256")
                .digest(canonicalPayload.toByteArray(Charsets.UTF_8))
            return digest.joinToString("") { "%02x".format(it) }
        }

        private fun canonicalizeJsonValue(value: Any?): String {
            return when (value) {
                null, JSONObject.NULL -> "null"
                is JSONObject -> canonicalizeJsonObject(value)
                is JSONArray -> buildString {
                    append('[')
                    for (i in 0 until value.length()) {
                        if (i > 0) append(',')
                        append(canonicalizeJsonValue(value.opt(i)))
                    }
                    append(']')
                }
                is String -> JSONObject.quote(value)
                is Number -> {
                    val d = value.toDouble()
                    if (value is Double || value is Float) {
                        if (d == d.toLong().toDouble()) d.toLong().toString() else d.toString()
                    } else {
                        value.toString()
                    }
                }
                is Boolean -> value.toString()
                else -> JSONObject.quote(value.toString())
            }
        }

        private fun canonicalizeJsonObject(
            obj: JSONObject,
            excludeKeys: Set<String> = emptySet()
        ): String {
            val sortedKeys = mutableListOf<String>()
            val it = obj.keys()
            while (it.hasNext()) {
                val k = it.next()
                if (k !in excludeKeys) sortedKeys.add(k)
            }
            sortedKeys.sort()
            return buildString {
                append('{')
                sortedKeys.forEachIndexed { idx, key ->
                    if (idx > 0) append(',')
                    append(JSONObject.quote(key))
                    append(':')
                    append(canonicalizeJsonValue(obj.opt(key)))
                }
                append('}')
            }
        }
    }

    private val backupDir: File = File(context.filesDir, "autovex_backups").apply {
        if (!exists()) mkdirs()
    }

    /**
     * Gera um backup binário SQLite consistente (compatível com WAL) + manifesto SHA-256
     * em `filesDir/autovex_premigration_backups/` sem interromper o banco ativo.
     */
    suspend fun createPreMigrationBinaryBackup(
        backupDirOverride: File? = null
    ): Result<PreMigrationBackupResult> = withContext(Dispatchers.IO) {
        PreMigrationDatabaseBackup.createConsistentBackup(
            context = context,
            database = database,
            backupDirOverride = backupDirOverride,
            maxCompatibleRoomVersion = SUPPORTED_ROOM_VERSION
        )
    }

    /**
     * Validação segura pré-restauração de um backup binário pré-migração.
     *
     * Etapas obrigatórias verificadas (sem executar restauração nem alterar o banco ativo):
     * 1. Validar manifesto (.manifest.json);
     * 2. Validar SHA-256 sobre os bytes reais do arquivo `.db`;
     * 3. Validar `PRAGMA integrity_check`;
     * 4. Validar `PRAGMA foreign_key_check`;
     * 5. Confirmar compatibilidade da versão Room (`<= 10`);
     * 6. Exigir confirmação explícita do usuário (`userConfirmed == true`);
     * 7. Garantir backup de segurança íntegro do banco ativo antes de autorizar qualquer substituição futura.
     */
    suspend fun validateBinaryBackupForPreRestore(
        backupFile: File,
        manifestFile: File = PreMigrationDatabaseBackup.resolveManifestFile(backupFile),
        userConfirmed: Boolean,
        ensureSafetyBackupOfActiveDb: Boolean = true,
        safetyBackupDirOverride: File? = null
    ): Result<PreRestoreValidationReport> = withContext(Dispatchers.IO) {
        try {
            val validation = PreMigrationDatabaseBackup.validateBackup(
                backupFile = backupFile,
                manifestFile = manifestFile,
                maxCompatibleRoomVersion = SUPPORTED_ROOM_VERSION
            )

            val manifest = validation.manifest
            val manifestValid = manifest != null &&
                manifest.databaseFileName == backupFile.name &&
                validation.actualSizeBytes == manifest.databaseSizeBytes

            val sha256Valid = manifest != null &&
                validation.computedSha256 != null &&
                validation.computedSha256.equals(manifest.integritySha256, ignoreCase = true)

            val sqliteIntegrityValid = validation.actualIntegrityCheck.equals("ok", ignoreCase = true) &&
                (manifest?.sqliteIntegrityCheckResult?.equals("ok", ignoreCase = true) == true)

            val foreignKeyCheckValid = validation.actualForeignKeyViolations == 0 &&
                (manifest?.foreignKeyCheckResult?.equals("ok", ignoreCase = true) == true)

            val roomVersionCompatible = manifest != null &&
                validation.actualRoomVersion != null &&
                validation.actualRoomVersion == manifest.roomVersion &&
                validation.actualRoomVersion in 1..SUPPORTED_ROOM_VERSION

            val blockingReasons = validation.failureReasons.toMutableList()

            if (!userConfirmed) {
                blockingReasons.add(
                    "Confirmação explícita do usuário obrigatória antes de autorizar a restauração."
                )
            }

            var safetyBackupGuaranteed = false
            var safetyBackupFile: File? = null
            var safetyBackupManifestFile: File? = null

            if (!ensureSafetyBackupOfActiveDb) {
                blockingReasons.add(
                    "Backup de segurança do banco ativo é obrigatório antes de autorizar restauração."
                )
            } else if (validation.isValid && userConfirmed) {
                // Gera e valida um backup binário de segurança do banco ativo SEM alterar o banco ativo
                val safetyResult = PreMigrationDatabaseBackup.createConsistentBackup(
                    context = context,
                    database = database,
                    backupDirOverride = safetyBackupDirOverride,
                    maxCompatibleRoomVersion = SUPPORTED_ROOM_VERSION
                )
                safetyResult.fold(
                    onSuccess = { created ->
                        safetyBackupGuaranteed = created.validation.isValid
                        safetyBackupFile = created.backupFile
                        safetyBackupManifestFile = created.manifestFile
                        if (!safetyBackupGuaranteed) {
                            blockingReasons.add("Falha na validação do backup de segurança do banco ativo.")
                        }
                    },
                    onFailure = { err ->
                        blockingReasons.add(
                            "Não foi possível gerar backup de segurança do banco ativo: ${err.message}"
                        )
                    }
                )
            } else {
                // Candidato já bloqueado por validação ou ausência de confirmação do usuário:
                // não cria backup de segurança desnecessário e informa pendência.
                blockingReasons.add(
                    "Backup de segurança do banco ativo será gerado somente após aprovação das verificações e confirmação explícita do usuário."
                )
            }

            val isReady = validation.isValid &&
                manifestValid &&
                sha256Valid &&
                sqliteIntegrityValid &&
                foreignKeyCheckValid &&
                roomVersionCompatible &&
                userConfirmed &&
                safetyBackupGuaranteed &&
                blockingReasons.isEmpty()

            Result.success(
                PreRestoreValidationReport(
                    isReadyToRestore = isReady,
                    backupValidation = validation,
                    manifestValid = manifestValid,
                    sha256Valid = sha256Valid,
                    sqliteIntegrityValid = sqliteIntegrityValid,
                    foreignKeyCheckValid = foreignKeyCheckValid,
                    roomVersionCompatible = roomVersionCompatible,
                    userConfirmed = userConfirmed,
                    safetyBackupGuaranteed = safetyBackupGuaranteed,
                    safetyBackupFile = safetyBackupFile,
                    safetyBackupManifestFile = safetyBackupManifestFile,
                    blockingReasons = blockingReasons.distinct()
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun createManualBackup(): Result<File> = createLocalBackupInternal(backupType = "MANUAL")

    suspend fun createAutoBackup(): Result<File> = createLocalBackupInternal(backupType = "AUTO")

    private suspend fun createLocalBackupInternal(backupType: String): Result<File> = withContext(Dispatchers.IO) {
        var tempFile: File? = null
        try {
            val timestamp = System.currentTimeMillis()
            val json = buildBackupJsonObject(backupType = backupType, timestamp = timestamp)
                .getOrElse { return@withContext Result.failure(it) }
            val serialized = json.toString(2)
            val serializedBytes = serialized.toByteArray(Charsets.UTF_8)
            if (serializedBytes.size.toLong() > MAX_BACKUP_JSON_BYTES) {
                throw IllegalArgumentException("Backup gerado excede o limite seguro de 32 MB.")
            }

            val timeString = SimpleDateFormat("yyyyMMdd_HHmmss_SSS", Locale.US).format(Date(timestamp))
            var finalFile = File(backupDir, "autovex_backup_${timeString}.json")
            var suffix = 1
            while (finalFile.exists()) {
                finalFile = File(backupDir, "autovex_backup_${timeString}_$suffix.json")
                suffix++
            }

            // Escrita atômica via .tmp + fsync + validação pós-gravação sem jamais sobrescrever backups antigos
            val stagingFile = File(backupDir, ".${finalFile.name}.tmp")
            tempFile = stagingFile
            FileOutputStream(stagingFile).use { out ->
                out.write(serializedBytes)
                out.flush()
                runCatching { out.fd.sync() }
            }

            val postValidation = parseSummaryFromJsonString(stagingFile.readText(Charsets.UTF_8))
            if (postValidation.isFailure) {
                return@withContext Result.failure(
                    IllegalStateException(
                        "Falha na validação pós-gravação do backup JSON: ${postValidation.exceptionOrNull()?.message}"
                    )
                )
            }

            if (!stagingFile.renameTo(finalFile)) {
                stagingFile.copyTo(finalFile, overwrite = false)
                stagingFile.delete()
            }
            tempFile = null

            // Backup automático/local atualiza exclusivamente o timestamp de backup automático/local,
            // nunca marcando uma exportação portátil externa (PORTABLE_SAF).
            preferencesManager.recordAutoBackupSuccess(timestamp)
            Result.success(finalFile)
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            runCatching { tempFile?.takeIf { it.exists() }?.delete() }
        }
    }

    suspend fun exportBackupToUri(uri: Uri): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val stream = context.contentResolver.openOutputStream(uri)
                ?: return@withContext Result.failure(IllegalStateException("Não foi possível abrir o destino de exportação selecionado."))
            stream.use { output ->
                exportBackupToStream(output)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun exportBackupToStream(outputStream: OutputStream): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val timestamp = System.currentTimeMillis()
            val localChangeSeqAtSnapshot = preferencesManager.getCurrentLocalBackupChangeSeqSync()
            // O cursor ADX e as tabelas exportadas pertencem ao mesmo snapshot transacional do Room.
            val roomSnapshot = database.withTransaction {
                val changeSeq = database.adxDao().getMaxChangeSeqSync() ?: 0L
                val snapshotJson = buildBackupJsonObjectFromConsistentSnapshot(
                    backupType = "PORTABLE_SAF",
                    timestamp = timestamp
                ).getOrElse { throw it }
                changeSeq to snapshotJson
            }
            val maxChangeSeqAtSnapshot = roomSnapshot.first
            val json = roomSnapshot.second
            val serializedBytes = json.toString(2).toByteArray(Charsets.UTF_8)
            if (serializedBytes.size.toLong() > MAX_BACKUP_JSON_BYTES) {
                throw IllegalArgumentException("Backup gerado excede o limite seguro de 32 MB.")
            }
            outputStream.write(serializedBytes)
            outputStream.flush()
            // Atualiza exclusivamente o marco de exportação portátil, changeSeq ADX e sequência local somente após escrita e flush bem-sucedidos
            preferencesManager.recordPortableExportSuccess(
                timestamp = timestamp,
                changeSeq = maxChangeSeqAtSnapshot,
                localChangeSeq = localChangeSeqAtSnapshot
            )
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun readBoundedBackupJson(inputStream: InputStream): String {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(8 * 1024)
        var totalBytes = 0L
        while (true) {
            val read = inputStream.read(buffer)
            if (read < 0) break
            if (read == 0) continue
            totalBytes += read.toLong()
            if (totalBytes > MAX_BACKUP_JSON_BYTES) {
                throw IllegalArgumentException("Arquivo de backup excede o limite seguro de 32 MB.")
            }
            output.write(buffer, 0, read)
        }
        return String(output.toByteArray(), Charsets.UTF_8)
    }

    suspend fun readBackupSummaryFromFile(file: File): Result<BackupPreviewSummary> = withContext(Dispatchers.IO) {
        try {
            if (!file.exists() || file.length() == 0L) {
                return@withContext Result.failure(IllegalArgumentException("Arquivo de backup inválido ou vazio."))
            }
            if (file.length() > MAX_BACKUP_JSON_BYTES) {
                return@withContext Result.failure(IllegalArgumentException("Arquivo de backup excede o limite seguro de 32 MB."))
            }
            file.inputStream().use { input -> parseSummaryFromJsonString(readBoundedBackupJson(input)) }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun readBackupSummaryFromUri(uri: Uri): Result<BackupPreviewSummary> = withContext(Dispatchers.IO) {
        try {
            val stream = context.contentResolver.openInputStream(uri)
                ?: return@withContext Result.failure(IllegalArgumentException("Não foi possível ler o arquivo selecionado."))
            stream.use { input ->
                readBackupSummaryFromStream(input)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun readBackupSummaryFromStream(inputStream: InputStream): Result<BackupPreviewSummary> = withContext(Dispatchers.IO) {
        try {
            val content = readBoundedBackupJson(inputStream)
            parseSummaryFromJsonString(content)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun restoreBackup(
        backupFile: File,
        createSafetyBackupFirst: Boolean = false
    ): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            if (!backupFile.exists() || backupFile.length() == 0L) {
                return@withContext Result.failure(IllegalArgumentException("Arquivo de backup inválido ou vazio."))
            }
            if (backupFile.length() > MAX_BACKUP_JSON_BYTES) {
                return@withContext Result.failure(IllegalArgumentException("Arquivo de backup excede o limite seguro de 32 MB."))
            }
            val rawJson = backupFile.inputStream().use { readBoundedBackupJson(it) }
            restoreFromJsonString(
                rawJson = rawJson,
                createSafetyBackupFirst = createSafetyBackupFirst
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun importBackupFromUri(
        uri: Uri,
        createSafetyBackupFirst: Boolean = false
    ): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val stream = context.contentResolver.openInputStream(uri)
                ?: return@withContext Result.failure(IllegalArgumentException("Não foi possível abrir o arquivo selecionado."))
            stream.use { input ->
                importBackupFromStream(input, createSafetyBackupFirst)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun importBackupFromStream(
        inputStream: InputStream,
        createSafetyBackupFirst: Boolean = false
    ): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val content = readBoundedBackupJson(inputStream)
            restoreFromJsonString(
                rawJson = content,
                createSafetyBackupFirst = createSafetyBackupFirst
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private suspend fun buildBackupJsonObject(
        backupType: String,
        timestamp: Long
    ): Result<JSONObject> = database.withTransaction {
        buildBackupJsonObjectFromConsistentSnapshot(backupType, timestamp)
    }

    private suspend fun buildBackupJsonObjectFromConsistentSnapshot(
        backupType: String,
        timestamp: Long
    ): Result<JSONObject> {
        val vehicle = database.vehicleDao().getVehicle()
            ?: return Result.failure(IllegalStateException("Nenhum veículo encontrado para backup."))

        val fuelEntries = database.fuelDao().getAllEntriesListSync()
        val measurementEntries = database.measurementDao().getAllListSync()
        val financialEntries = database.financialDao().getAllListSync()
        val maintenanceEntries = database.maintenanceDao().getAllListSync()
        val maintenancePlans = database.maintenancePlanDao().getAllListSync()
        val tripEntries = database.tripDao().getAllListSync()
        val alertRecords = database.alertDao().getAllListSync()
        val tollBatches = database.tollDao().getAllBatchesListSync()
        val tollEntries = database.tollDao().getAllEntriesListSync()
        val tollHistory = database.tollDao().getAllReimbursementHistoryListSync()
        val revenueEntries = database.revenueDao().getAllRevenuesListSync()
        val revenuePayments = database.revenueDao().getAllPaymentsSync()
        val kmRateConfigs = database.kmRateConfigDao().getAllListSync()
        val telemetryLimits = preferencesManager.telemetryLimits.first()
        val autoBackupEnabled = preferencesManager.isAutoBackupEnabled.first()
        val maintenanceAlertsEnabled = preferencesManager.isMaintenanceAlertsEnabled.first()
        val consumptionAlertsEnabled = preferencesManager.isConsumptionAlertsEnabled.first()
        val costAlertsEnabled = preferencesManager.isCostAlertsEnabled.first()
        val homeAddress = preferencesManager.homeAddress.first()
        val closedDays = preferencesManager.closedDays.first()
        val manualTollAssignments = preferencesManager.getManuallyAssignedTollIdsSync()
        val odometerHistory = preferencesManager.manualOdometerHistory.first()
        val preTripChecklistJson = preferencesManager.exportPreTripChecklistJson()
        val completedTripGpsRoutesJson = preferencesManager.exportCompletedTripGpsRoutesJson()
        val barSimulatorSnapshot = preferencesManager.readBarAutonomySnapshotStrict()
        val barSimulatorHistoryJson = BarAutonomyCalibrationEngine.encodeRecordsToJson(barSimulatorSnapshot.records)
        val barSimulatorAssociatedCount = barSimulatorSnapshot.records.count {
            it.associatedRefuelId != null || !it.associatedRefuelSyncUuid.isNullOrBlank()
        }
        val barSimulatorPendingCount = barSimulatorSnapshot.records.size - barSimulatorAssociatedCount

        val json = JSONObject().apply {
            put("app", APP_NAME)
            put("schema_version", CURRENT_SCHEMA_VERSION)
            put("room_db_version", SUPPORTED_ROOM_VERSION)
            put("timestamp", timestamp)
            put("backup_type", backupType)
            put("device_offline_mode", true)

            // 1. Veículo
            put("vehicle", JSONObject().apply {
                put("id", vehicle.id)
                put("brand", vehicle.brand)
                put("model", vehicle.model)
                put("year", vehicle.year)
                put("plate", vehicle.plate)
                put("vin", vehicle.vin)
                put("fuelType", vehicle.fuelType)
                put("tankCapacityLiters", vehicle.tankCapacityLiters)
                put("initialOdometer", vehicle.initialOdometer)
                put("currentOdometer", vehicle.currentOdometer)
                put("notes", vehicle.notes)
                put("createdAt", vehicle.createdAt)
                put("updatedAt", vehicle.updatedAt)
                put("syncUuid", SyncUuidGenerator.ensureUuid(vehicle.syncUuid, "vehicles", vehicle.id))
                put("syncUuidStrategy", SyncUuidStrategy.normalize(vehicle.syncUuidStrategy))
                if (vehicle.deletedAt != null) put("deletedAt", vehicle.deletedAt)
            })

            // 2. Abastecimentos
            put("fuel_entries", JSONArray().apply {
                fuelEntries.forEach { f ->
                    put(JSONObject().apply {
                        put("id", f.id)
                        put("vehicleId", f.vehicleId)
                        put("timestamp", f.timestamp)
                        put("odometer", f.odometer)
                        put("liters", f.liters)
                        put("pricePerLiter", f.pricePerLiter)
                        put("totalPrice", f.totalPrice)
                        put("fuelType", f.fuelType)
                        put("gasStation", f.gasStation)
                        put("isFullTank", f.isFullTank)
                        put("notes", f.notes)
                        put("syncUuid", SyncUuidGenerator.ensureUuid(f.syncUuid, "fuel_entries", f.id))
                        put("syncUuidStrategy", SyncUuidStrategy.normalize(f.syncUuidStrategy))
                        put("expenseScope", ExpenseScope.normalize(f.expenseScope))
                        put("updatedAt", f.updatedAt)
                        if (f.deletedAt != null) put("deletedAt", f.deletedAt)
                    })
                }
            })

            // 3. Medições (sem sync metadata na v11)
            put("measurement_entries", JSONArray().apply {
                measurementEntries.forEach { m ->
                    put(JSONObject().apply {
                        put("id", m.id)
                        put("vehicleId", m.vehicleId)
                        put("timestamp", m.timestamp)
                        put("odometer", m.odometer)
                        put("measurementType", m.measurementType)
                        put("componentId", m.componentId)
                        put("value", m.value)
                        put("unit", m.unit)
                        put("status", m.status)
                        put("notes", m.notes)
                    })
                }
            })

            // 4. Financeiro
            put("financial_entries", JSONArray().apply {
                financialEntries.forEach { fin ->
                    put(JSONObject().apply {
                        put("id", fin.id)
                        put("vehicleId", fin.vehicleId)
                        put("timestamp", fin.timestamp)
                        put("category", fin.category)
                        put("description", fin.description)
                        put("amount", fin.amount)
                        put("isPaid", fin.isPaid)
                        if (fin.dueDate != null) put("dueDate", fin.dueDate)
                        put("notes", fin.notes)
                        if (fin.linkedMaintenanceId != null) put("linkedMaintenanceId", fin.linkedMaintenanceId)
                        put("syncUuid", SyncUuidGenerator.ensureUuid(fin.syncUuid, "financial_entries", fin.id))
                        put("syncUuidStrategy", SyncUuidStrategy.normalize(fin.syncUuidStrategy))
                        put("expenseScope", ExpenseScope.normalize(fin.expenseScope))
                        put("updatedAt", fin.updatedAt)
                        if (fin.deletedAt != null) put("deletedAt", fin.deletedAt)
                    })
                }
            })

            // 5. Manutenções Realizadas (Histórico)
            put("maintenance_entries", JSONArray().apply {
                maintenanceEntries.forEach { maint ->
                    put(JSONObject().apply {
                        put("id", maint.id)
                        put("vehicleId", maint.vehicleId)
                        put("timestamp", maint.timestamp)
                        put("odometer", maint.odometer)
                        put("title", maint.title)
                        put("serviceType", maint.serviceType)
                        put("workshop", maint.workshop)
                        put("cost", maint.cost)
                        if (maint.nextDueKm != null) put("nextDueKm", maint.nextDueKm)
                        if (maint.nextDueDate != null) put("nextDueDate", maint.nextDueDate)
                        put("isCompleted", maint.isCompleted)
                        put("notes", maint.notes)
                        if (maint.planId != null) put("planId", maint.planId)
                        if (maint.planItemKey != null) put("planItemKey", maint.planItemKey)
                        put("isCorrective", maint.isCorrective)
                        put("syncUuid", SyncUuidGenerator.ensureUuid(maint.syncUuid, "maintenance_entries", maint.id))
                        put("syncUuidStrategy", SyncUuidStrategy.normalize(maint.syncUuidStrategy))
                        put("expenseScope", ExpenseScope.normalize(maint.expenseScope))
                        put("updatedAt", maint.updatedAt)
                        if (maint.deletedAt != null) put("deletedAt", maint.deletedAt)
                    })
                }
            })

            // 5b. Planos Preventivos de Manutenção (V3+; sync metadata a partir da v11 / Room v12)
            put("maintenance_plans", JSONArray().apply {
                maintenancePlans.forEach { plan ->
                    put(JSONObject().apply {
                        put("id", plan.id)
                        put("vehicleId", plan.vehicleId)
                        put("itemKey", plan.itemKey)
                        put("name", plan.name)
                        put("isCustom", plan.isCustom)
                        put("criterion", plan.criterion)
                        if (plan.intervalKm != null) put("intervalKm", plan.intervalKm)
                        if (plan.intervalDays != null) put("intervalDays", plan.intervalDays)
                        if (plan.warningKmBefore != null) put("warningKmBefore", plan.warningKmBefore)
                        if (plan.warningDaysBefore != null) put("warningDaysBefore", plan.warningDaysBefore)
                        if (plan.lastMaintenanceDate != null) put("lastMaintenanceDate", plan.lastMaintenanceDate)
                        if (plan.lastMaintenanceKm != null) put("lastMaintenanceKm", plan.lastMaintenanceKm)
                        if (plan.nextDueDate != null) put("nextDueDate", plan.nextDueDate)
                        if (plan.nextDueKm != null) put("nextDueKm", plan.nextDueKm)
                        if (plan.lastPaidValue != null) put("lastPaidValue", plan.lastPaidValue)
                        put("notes", plan.notes)
                        if (plan.lastNotifiedAlertKey != null) put("lastNotifiedAlertKey", plan.lastNotifiedAlertKey)
                        put("createdAt", plan.createdAt)
                        put("updatedAt", plan.updatedAt)
                        put("syncUuid", plan.syncUuid.takeIf { it.isNotBlank() } ?: SyncUuidGenerator.newUuid())
                        put("syncUuidStrategy", SyncUuidStrategy.normalize(plan.syncUuidStrategy))
                        if (plan.deletedAt != null) put("deletedAt", plan.deletedAt)
                    })
                }
            })

            // 6. Deslocamentos / Viagens (ratePerKm + metadados v11/v12)
            put("trip_entries", JSONArray().apply {
                tripEntries.forEach { t ->
                    put(JSONObject().apply {
                        put("id", t.id)
                        put("vehicleId", t.vehicleId)
                        put("startTimestamp", t.startTimestamp)
                        if (t.endTimestamp != null) put("endTimestamp", t.endTimestamp)
                        put("origin", t.origin)
                        put("destination", t.destination)
                        put("startOdometer", t.startOdometer)
                        if (t.endOdometer != null) put("endOdometer", t.endOdometer)
                        if (t.gpsDistanceKm != null) put("gpsDistanceKm", t.gpsDistanceKm)
                        if (t.gpsMaxSpeedKmh != null) put("gpsMaxSpeedKmh", t.gpsMaxSpeedKmh)
                        if (t.gpsMovingTimeMs != null) put("gpsMovingTimeMs", t.gpsMovingTimeMs)
                        if (t.gpsStoppedTimeMs != null) put("gpsStoppedTimeMs", t.gpsStoppedTimeMs)
                        if (t.odometerRecoveredDistanceKm != null) put("odometerRecoveredDistanceKm", t.odometerRecoveredDistanceKm)
                        if (t.gpsLastFixTimestampMs != null) put("gpsLastFixTimestampMs", t.gpsLastFixTimestampMs)
                        if (t.gpsLossDetectedAtMs != null) put("gpsLossDetectedAtMs", t.gpsLossDetectedAtMs)
                        if (t.hasUnmeasuredGpsGap != null) put("hasUnmeasuredGpsGap", t.hasUnmeasuredGpsGap)
                        if (t.distanceSource != null) put("distanceSource", t.distanceSource)
                        if (t.fuelReferenceKmL != null) put("fuelReferenceKmL", t.fuelReferenceKmL)
                        if (t.autonomyStartKm != null) put("autonomyStartKm", t.autonomyStartKm)
                        if (t.autonomyEndKm != null) put("autonomyEndKm", t.autonomyEndKm)
                        if (t.estimatedDrivingFuelLiters != null) put("estimatedDrivingFuelLiters", t.estimatedDrivingFuelLiters)
                        if (t.idleTimeMs != null) put("idleTimeMs", t.idleTimeMs)
                        if (t.estimatedIdleFuelLiters != null) put("estimatedIdleFuelLiters", t.estimatedIdleFuelLiters)
                        if (t.estimatedTotalFuelLiters != null) put("estimatedTotalFuelLiters", t.estimatedTotalFuelLiters)
                        if (t.fuelTypeAtStart != null) put("fuelTypeAtStart", t.fuelTypeAtStart)
                        if (t.fuelEstimateMethod != null) put("fuelEstimateMethod", t.fuelEstimateMethod)
                        put("purpose", t.purpose)
                        put("ratePerKm", t.ratePerKm)
                        put("tollCost", t.tollCost)
                        put("isResidence", t.isResidence)
                        put("notes", t.notes)
                        put("syncUuid", SyncUuidGenerator.ensureUuid(t.syncUuid, "trip_entries", t.id))
                        put("syncUuidStrategy", SyncUuidStrategy.normalize(t.syncUuidStrategy))
                        put("createdAt", t.createdAt)
                        put("updatedAt", t.updatedAt)
                        if (t.deletedAt != null) put("deletedAt", t.deletedAt)
                    })
                }
            })

            // 7. Alertas Inteligentes (V4+; sem sync metadata na v11)
            put("alert_records", JSONArray().apply {
                alertRecords.forEach { a ->
                    put(JSONObject().apply {
                        put("id", a.id)
                        put("vehicleId", a.vehicleId)
                        put("alertKey", a.alertKey)
                        put("category", a.category)
                        put("severity", a.severity)
                        put("title", a.title)
                        put("description", a.description)
                        put("recommendation", a.recommendation)
                        put("isResolved", a.isResolved)
                        put("createdAt", a.createdAt)
                        if (a.resolvedAt != null) put("resolvedAt", a.resolvedAt)
                        if (a.lastNotifiedAt != null) put("lastNotifiedAt", a.lastNotifiedAt)
                    })
                }
            })

            // 7b. Gestão de Pedágios (V5+, V9 e metadados V10/Room v11)
            put("toll_import_batches", JSONArray().apply {
                tollBatches.forEach { b ->
                    put(JSONObject().apply {
                        put("id", b.id)
                        put("vehicleId", b.vehicleId)
                        put("batchCode", b.batchCode)
                        put("sourceFileName", b.sourceFileName)
                        put("sourceFileSha256", b.sourceFileSha256)
                        put("storedPdfPath", b.storedPdfPath)
                        put("weekStartMs", b.weekStartMs)
                        put("weekEndMs", b.weekEndMs)
                        put("weekLabel", b.weekLabel)
                        put("pageCount", b.pageCount)
                        put("importedAt", b.importedAt)
                        put("notes", b.notes)
                        if (b.reportedTotalAmount != null) put("reportedTotalAmount", b.reportedTotalAmount)
                        if (b.reportedTotalLabel != null) put("reportedTotalLabel", b.reportedTotalLabel)
                        put("unparsedLinesCount", b.unparsedLinesCount)
                        put("duplicateWarningsCount", b.duplicateWarningsCount)
                        put("importIssueNotes", b.importIssueNotes)
                        put("syncUuid", SyncUuidGenerator.ensureUuid(b.syncUuid, "toll_import_batches", b.id))
                        put("syncUuidStrategy", SyncUuidStrategy.normalize(b.syncUuidStrategy))
                        put("updatedAt", b.updatedAt)
                        if (b.deletedAt != null) put("deletedAt", b.deletedAt)
                    })
                }
            })

            put("toll_entries", JSONArray().apply {
                tollEntries.forEach { t ->
                    put(JSONObject().apply {
                        put("id", t.id)
                        put("vehicleId", t.vehicleId)
                        if (t.batchId != null) put("batchId", t.batchId)
                        put("batchCode", t.batchCode)
                        put("sourcePdfName", t.sourcePdfName)
                        put("passageTimestamp", t.passageTimestamp)
                        put("dateText", t.dateText)
                        put("timeText", t.timeText)
                        put("concessionaire", t.concessionaire)
                        put("highway", t.highway)
                        put("municipality", t.municipality)
                        put("amount", t.amount)
                        put("isPaid", t.isPaid)
                        put("isReimbursable", t.isReimbursable)
                        put("isReimbursed", t.isReimbursed)
                        if (t.reimbursedAt != null) put("reimbursedAt", t.reimbursedAt)
                        if (t.tripId != null) put("tripId", t.tripId)
                        put("createdAt", t.createdAt)
                        put("updatedAt", t.updatedAt)
                        put("plaza", t.plaza)
                        put("paymentMethod", t.paymentMethod)
                        put("entryOrigin", t.entryOrigin)
                        put("syncUuid", SyncUuidGenerator.ensureUuid(t.syncUuid, "toll_entries", t.id))
                        put("syncUuidStrategy", SyncUuidStrategy.normalize(t.syncUuidStrategy))
                        put(
                            "dedupKey",
                            t.dedupKey.ifBlank {
                                TollDedupKeyGenerator.buildDedupKey(
                                    vehicleId = t.vehicleId,
                                    entryOrigin = t.entryOrigin,
                                    dateText = t.dateText,
                                    timeText = t.timeText,
                                    concessionaire = t.concessionaire,
                                    highway = t.highway,
                                    amount = t.amount
                                )
                            }
                        )
                        put("associationStatus", TollAssociationStatus.normalize(t.associationStatus))
                        if (t.deletedAt != null) put("deletedAt", t.deletedAt)
                    })
                }
            })

            put("toll_reimbursement_history", JSONArray().apply {
                tollHistory.forEach { h ->
                    put(JSONObject().apply {
                        put("id", h.id)
                        put("vehicleId", h.vehicleId)
                        if (h.batchId != null) put("batchId", h.batchId)
                        put("tollEntryId", h.tollEntryId)
                        put("batchCode", h.batchCode)
                        put("sourcePdfName", h.sourcePdfName)
                        put("passageDateText", h.passageDateText)
                        put("passageTimeText", h.passageTimeText)
                        put("concessionaire", h.concessionaire)
                        put("amount", h.amount)
                        put("previousReimbursed", h.previousReimbursed)
                        put("newReimbursed", h.newReimbursed)
                        put("operationType", h.operationType)
                        put("changedAt", h.changedAt)
                        put("syncUuid", h.syncUuid.takeIf { it.isNotBlank() } ?: SyncUuidGenerator.newUuid())
                        put("syncUuidStrategy", SyncUuidStrategy.normalize(h.syncUuidStrategy))
                        put("updatedAt", h.updatedAt)
                        if (h.deletedAt != null) put("deletedAt", h.deletedAt)
                    })
                }
            })

            // 7c. Receitas e Reembolsos (V8+ e metadados V10/V11 / Room v12)
            put("revenue_entries", JSONArray().apply {
                revenueEntries.forEach { rev ->
                    put(JSONObject().apply {
                        put("id", rev.id)
                        put("vehicleId", rev.vehicleId)
                        put("category", rev.category)
                        put("description", rev.description)
                        put("totalAmount", rev.totalAmount)
                        put("receivedAmount", rev.receivedAmount)
                        put("status", rev.status)
                        put("referenceDate", rev.referenceDate)
                        put("payer", rev.payer)
                        put("notes", rev.notes)
                        if (rev.tripId != null) put("tripId", rev.tripId)
                        put("createdAt", rev.createdAt)
                        put("updatedAt", rev.updatedAt)
                        put("syncUuid", SyncUuidGenerator.ensureUuid(rev.syncUuid, "revenue_entries", rev.id))
                        put("syncUuidStrategy", SyncUuidStrategy.normalize(rev.syncUuidStrategy))
                        if (rev.requestedAt != null) put("requestedAt", rev.requestedAt)
                        if (rev.requestedAmount != null) put("requestedAmount", rev.requestedAmount)
                        if (rev.requestBatchCode != null) put("requestBatchCode", rev.requestBatchCode)
                        if (rev.deletedAt != null) put("deletedAt", rev.deletedAt)
                    })
                }
            })

            put("revenue_payments", JSONArray().apply {
                revenuePayments.forEach { pay ->
                    put(JSONObject().apply {
                        put("id", pay.id)
                        put("revenueId", pay.revenueId)
                        put("amount", pay.amount)
                        put("paymentDate", pay.paymentDate)
                        put("notes", pay.notes)
                        put("syncUuid", SyncUuidGenerator.ensureUuid(pay.syncUuid, "revenue_payments", pay.id))
                        put("syncUuidStrategy", SyncUuidStrategy.normalize(pay.syncUuidStrategy))
                        put("createdAt", pay.createdAt)
                        put("updatedAt", pay.updatedAt)
                        if (pay.deletedAt != null) put("deletedAt", pay.deletedAt)
                    })
                }
            })

            // 7d. Histórico versionado de tarifas por km (V10/V11 / Room v12)
            put("km_rate_configs", JSONArray().apply {
                kmRateConfigs.forEach { cfg ->
                    put(JSONObject().apply {
                        put("id", cfg.id)
                        put("vehicleId", cfg.vehicleId)
                        put("syncUuid", SyncUuidGenerator.ensureUuid(cfg.syncUuid, "km_rate_configs", cfg.id))
                        put("syncUuidStrategy", SyncUuidStrategy.normalize(cfg.syncUuidStrategy))
                        put("ratePerKm", cfg.ratePerKm)
                        put("effectiveFrom", cfg.effectiveFrom)
                        if (cfg.effectiveTo != null) put("effectiveTo", cfg.effectiveTo)
                        put("notes", cfg.notes)
                        put("createdAt", cfg.createdAt)
                        put("updatedAt", cfg.updatedAt)
                        if (cfg.deletedAt != null) put("deletedAt", cfg.deletedAt)
                    })
                }
            })

            // 8. Preferências e Limites Personalizados (V4+, V8+, V11 e Calibração 9 Barras)
            put("preferences", JSONObject().apply {
                put("auto_backup_enabled", autoBackupEnabled)
                put("maintenance_alerts_enabled", maintenanceAlertsEnabled)
                put("consumption_alerts_enabled", consumptionAlertsEnabled)
                put("cost_alerts_enabled", costAlertsEnabled)
                put("home_address", homeAddress)
                put("closed_days", JSONArray(closedDays.sorted()))
                put("manual_toll_assignments", JSONArray(manualTollAssignments.sorted()))
                put("odometer_change_history_json", preferencesManager.exportOdometerHistoryToJsonArray(odometerHistory))
                preTripChecklistJson?.let { put("pretrip_checklist_json", it) }
                completedTripGpsRoutesJson?.let { put("trip_gps_route_history_json", it) }
                put("bar_simulator_history_json", JSONArray(barSimulatorHistoryJson))
                barSimulatorSnapshot.lastBars?.let { put("bar_simulator_last_bars", it) }
                barSimulatorSnapshot.lastFuel?.let { put("bar_simulator_last_fuel", it) }
            })

            // Emite telemetry_limits sempre (inclusive objeto vazio {}) para permitir limpeza explícita na restauração
            put("telemetry_limits", preferencesManager.exportLimitsToJsonObject(telemetryLimits))

            // 9. Contagem declarada de registros e SHA-256 canônico (V10)
            put("record_counts", JSONObject().apply {
                put("vehicles", 1)
                put("fuel_entries", fuelEntries.size)
                put("measurement_entries", measurementEntries.size)
                put("financial_entries", financialEntries.size)
                put("maintenance_entries", maintenanceEntries.size)
                put("maintenance_plans", maintenancePlans.size)
                put("trip_entries", tripEntries.size)
                put("alert_records", alertRecords.size)
                put("toll_import_batches", tollBatches.size)
                put("toll_entries", tollEntries.size)
                put("toll_reimbursement_history", tollHistory.size)
                put("revenue_entries", revenueEntries.size)
                put("revenue_payments", revenuePayments.size)
                put("km_rate_configs", kmRateConfigs.size)
                put("odometer_history_records", odometerHistory.size)
                put("bar_simulator_records", barSimulatorSnapshot.records.size)
                put("bar_simulator_associated", barSimulatorAssociatedCount)
                put("bar_simulator_pending", barSimulatorPendingCount)
            })
        }

        val payloadSha256 = computePayloadIntegritySha256(json)
        json.put("integrity_sha256", payloadSha256)
        return Result.success(json)
    }

    private data class ParsedBarSimulatorBackupData(
        val hasHistorySection: Boolean,
        val records: List<BarAutonomySimulationRecord>,
        val associatedCount: Int,
        val pendingCount: Int,
        val lastBars: Int?,
        val lastFuel: String?
    )

    private data class ValidatedBackupHeader(
        val json: JSONObject,
        val integrityVerified: Boolean,
        val unknownTopLevelFields: List<String>,
        val barSimulatorData: ParsedBarSimulatorBackupData
    )

    private fun parseBarSimulatorBackupSection(json: JSONObject): Result<ParsedBarSimulatorBackupData> {
        val prefsObj = json.optJSONObject("preferences")
            ?: return Result.success(
                ParsedBarSimulatorBackupData(
                    hasHistorySection = false,
                    records = emptyList(),
                    associatedCount = 0,
                    pendingCount = 0,
                    lastBars = null,
                    lastFuel = null
                )
            )

        val hasHistoryField = prefsObj.has("bar_simulator_history_json") && !prefsObj.isNull("bar_simulator_history_json")
        val decodedRecords: List<BarAutonomySimulationRecord> = if (hasHistoryField) {
            val rawValue = prefsObj.opt("bar_simulator_history_json")
            val rawJsonStr = when (rawValue) {
                is JSONArray -> rawValue.toString()
                is String -> rawValue
                else -> return Result.failure(
                    IllegalArgumentException("Backup corrompido: campo 'bar_simulator_history_json' possui formato inválido.")
                )
            }
            BarAutonomyCalibrationEngine.decodeRecordsFromJsonStrict(rawJsonStr)
                .getOrElse { err ->
                    return Result.failure(
                        IllegalArgumentException("Backup corrompido no histórico das 9 barras: ${err.message}", err)
                    )
                }
        } else {
            emptyList()
        }

        val lastBars: Int? = if (prefsObj.has("bar_simulator_last_bars") && !prefsObj.isNull("bar_simulator_last_bars")) {
            val rawBars = prefsObj.opt("bar_simulator_last_bars")
            val parsedBars = when (rawBars) {
                is Number -> rawBars.toInt()
                is String -> rawBars.trim().toIntOrNull()
                else -> null
            } ?: return Result.failure(
                IllegalArgumentException("Backup corrompido: 'bar_simulator_last_bars' inválido.")
            )
            if (parsedBars !in 0..BarAutonomyCalibrationEngine.TOTAL_BARS) {
                return Result.failure(
                    IllegalArgumentException("Backup corrompido: 'bar_simulator_last_bars' fora do intervalo 0..9 ($parsedBars).")
                )
            }
            parsedBars
        } else {
            null
        }

        val lastFuel: String? = if (prefsObj.has("bar_simulator_last_fuel") && !prefsObj.isNull("bar_simulator_last_fuel")) {
            prefsObj.optString("bar_simulator_last_fuel", "").trim().takeIf { it.isNotEmpty() }
        } else {
            null
        }

        val associatedCount = decodedRecords.count {
            it.associatedRefuelId != null || !it.associatedRefuelSyncUuid.isNullOrBlank()
        }
        val pendingCount = decodedRecords.size - associatedCount

        return Result.success(
            ParsedBarSimulatorBackupData(
                hasHistorySection = hasHistoryField,
                records = decodedRecords,
                associatedCount = associatedCount,
                pendingCount = pendingCount,
                lastBars = lastBars,
                lastFuel = lastFuel
            )
        )
    }

    private fun validateAndParseHeader(rawJson: String): Result<ValidatedBackupHeader> {
        if (rawJson.toByteArray(Charsets.UTF_8).size.toLong() > MAX_BACKUP_JSON_BYTES) {
            return Result.failure(IllegalArgumentException("Arquivo de backup excede o limite seguro de 32 MB."))
        }
        if (rawJson.isBlank()) {
            return Result.failure(IllegalArgumentException("Arquivo de backup vazio."))
        }
        val json = try {
            JSONObject(rawJson)
        } catch (_: Exception) {
            return Result.failure(IllegalArgumentException("Arquivo JSON inválido ou corrompido."))
        }

        val app = json.optString("app", "")
        if (!app.equals(APP_NAME, ignoreCase = true)) {
            return Result.failure(IllegalArgumentException("Arquivo de backup não pertence ao aplicativo AUTOVEX 2.0."))
        }

        val version = json.optInt("schema_version", 1)
        if (version <= 0 || version > CURRENT_SCHEMA_VERSION) {
            return Result.failure(
                IllegalArgumentException("Versão do esquema de backup incompatível ($version > $CURRENT_SCHEMA_VERSION). Atualize o aplicativo.")
            )
        }

        val vehicleObj = json.optJSONObject("vehicle")
            ?: return Result.failure(IllegalArgumentException("Arquivo de backup corrompido: dados do veículo ausentes."))

        val tankCap = vehicleObj.optDouble("tankCapacityLiters", 50.0)
        if (!tankCap.isFinite() || tankCap <= 0.0) {
            return Result.failure(IllegalArgumentException("Arquivo de backup corrompido: capacidade do tanque inválida."))
        }

        val barSimulatorData = parseBarSimulatorBackupSection(json).getOrElse { return Result.failure(it) }

        // Diagnóstico explícito de campos de nível superior desconhecidos (nunca descarta silenciosamente)
        val unknownTopLevelFields = mutableListOf<String>()
        val keysIt = json.keys()
        while (keysIt.hasNext()) {
            val key = keysIt.next()
            if (key !in KNOWN_TOP_LEVEL_KEYS) {
                unknownTopLevelFields.add(key)
            }
        }
        unknownTopLevelFields.sort()
        if (unknownTopLevelFields.isNotEmpty()) {
            Log.w(
                TAG,
                "Backup schema v$version contém campo(s) de nível superior não reconhecido(s): ${unknownTopLevelFields.joinToString(", ")}"
            )
        }

        // Validação de record_counts quando presente (obrigatório na v10+)
        val recordCountsObj = json.optJSONObject("record_counts")
        if (version >= 10 && recordCountsObj == null) {
            return Result.failure(
                IllegalArgumentException("Backup v$version inválido: bloco 'record_counts' ausente.")
            )
        }
        if (recordCountsObj != null) {
            val odometerHistoryCount = extractOdometerHistoryCount(json)
            val countChecks = mapOf(
                "vehicles" to 1,
                "fuel_entries" to (json.optJSONArray("fuel_entries")?.length() ?: 0),
                "measurement_entries" to (json.optJSONArray("measurement_entries")?.length() ?: 0),
                "financial_entries" to (json.optJSONArray("financial_entries")?.length() ?: 0),
                "maintenance_entries" to (json.optJSONArray("maintenance_entries")?.length() ?: 0),
                "maintenance_plans" to (json.optJSONArray("maintenance_plans")?.length() ?: 0),
                "trip_entries" to (json.optJSONArray("trip_entries")?.length() ?: 0),
                "alert_records" to (json.optJSONArray("alert_records")?.length() ?: 0),
                "toll_import_batches" to (json.optJSONArray("toll_import_batches")?.length() ?: 0),
                "toll_entries" to (json.optJSONArray("toll_entries")?.length() ?: 0),
                "toll_reimbursement_history" to (json.optJSONArray("toll_reimbursement_history")?.length() ?: 0),
                "revenue_entries" to (json.optJSONArray("revenue_entries")?.length() ?: 0),
                "revenue_payments" to (json.optJSONArray("revenue_payments")?.length() ?: 0),
                "km_rate_configs" to (json.optJSONArray("km_rate_configs")?.length() ?: 0),
                "odometer_history_records" to odometerHistoryCount,
                "bar_simulator_records" to barSimulatorData.records.size,
                "bar_simulator_associated" to barSimulatorData.associatedCount,
                "bar_simulator_pending" to barSimulatorData.pendingCount
            )
            countChecks.forEach { (section, actualCount) ->
                if (recordCountsObj.has(section) && !recordCountsObj.isNull(section)) {
                    val expected = recordCountsObj.optInt(section, -1)
                    if (expected != actualCount) {
                        return Result.failure(
                            IllegalArgumentException(
                                "Backup corrompido: contagem divergente em '$section' (declarado=$expected, encontrado=$actualCount)."
                            )
                        )
                    }
                }
            }
        }

        // Validação criptográfica SHA-256 (obrigatória na v10+, ou sempre que o campo estiver presente)
        var integrityVerified = false
        val hasShaField = json.has("integrity_sha256") && !json.isNull("integrity_sha256")
        if (version >= 10 || hasShaField) {
            val declaredSha = json.optString("integrity_sha256", "").trim().lowercase(Locale.US)
            if (declaredSha.length != 64 || !declaredSha.all { it in '0'..'9' || it in 'a'..'f' }) {
                return Result.failure(
                    IllegalArgumentException("Backup v$version inválido: 'integrity_sha256' ausente ou malformado.")
                )
            }
            val computedSha = computePayloadIntegritySha256(json)
            if (!declaredSha.equals(computedSha, ignoreCase = true)) {
                return Result.failure(
                    IllegalArgumentException("Backup corrompido ou adulterado: SHA-256 divergente (esperado=$declaredSha, calculado=$computedSha).")
                )
            }
            integrityVerified = true
        }

        return Result.success(
            ValidatedBackupHeader(
                json = json,
                integrityVerified = integrityVerified,
                unknownTopLevelFields = unknownTopLevelFields,
                barSimulatorData = barSimulatorData
            )
        )
    }

    internal fun computePayloadIntegritySha256(json: JSONObject): String =
        Companion.computePayloadIntegritySha256(json)

    private fun extractOdometerHistoryCount(json: JSONObject): Int {
        val prefsObj = json.optJSONObject("preferences") ?: return 0
        if (!prefsObj.has("odometer_change_history_json") || prefsObj.isNull("odometer_change_history_json")) {
            return 0
        }
        val raw = prefsObj.opt("odometer_change_history_json")
        val arr = when (raw) {
            is JSONArray -> raw
            is String -> runCatching { JSONArray(raw) }.getOrNull()
            else -> null
        }
        return preferencesManager.parseOdometerHistoryFromJsonArray(arr).size
    }

    private fun parseSummaryFromJsonString(rawJson: String): Result<BackupPreviewSummary> {
        val validated = validateAndParseHeader(rawJson).getOrElse { return Result.failure(it) }
        val json = validated.json
        val barData = validated.barSimulatorData
        val vehicleObj = json.getJSONObject("vehicle")
        val brand = vehicleObj.optString("brand", "AUTOVEX").trim()
        val model = vehicleObj.optString("model", "Veículo").trim()
        val plate = vehicleObj.optString("plate", "").trim()
        val label = listOfNotNull(
            "$brand $model".trim().takeIf { it.isNotEmpty() },
            plate.takeIf { it.isNotEmpty() }
        ).joinToString(" • ")

        return Result.success(
            BackupPreviewSummary(
                schemaVersion = json.optInt("schema_version", 1),
                timestamp = json.optLong("timestamp", 0L),
                vehicleLabel = label.ifEmpty { "Veículo Único" },
                fuelCount = json.optJSONArray("fuel_entries")?.length() ?: 0,
                maintenanceCount = json.optJSONArray("maintenance_entries")?.length() ?: 0,
                financialCount = json.optJSONArray("financial_entries")?.length() ?: 0,
                plansCount = json.optJSONArray("maintenance_plans")?.length() ?: 0,
                alertsCount = json.optJSONArray("alert_records")?.length() ?: 0,
                tollBatchesCount = json.optJSONArray("toll_import_batches")?.length() ?: 0,
                tollEntriesCount = json.optJSONArray("toll_entries")?.length() ?: 0,
                tollReimbursementHistoryCount = json.optJSONArray("toll_reimbursement_history")?.length() ?: 0,
                tripsCount = json.optJSONArray("trip_entries")?.length() ?: 0,
                revenuesCount = json.optJSONArray("revenue_entries")?.length() ?: 0,
                revenuePaymentsCount = json.optJSONArray("revenue_payments")?.length() ?: 0,
                kmRateConfigsCount = json.optJSONArray("km_rate_configs")?.length() ?: 0,
                barSimulatorRecordsCount = barData.records.size,
                barSimulatorAssociatedCount = barData.associatedCount,
                barSimulatorPendingCount = barData.pendingCount,
                barSimulatorLastBars = barData.lastBars,
                barSimulatorLastFuel = barData.lastFuel,
                measurementsCount = json.optJSONArray("measurement_entries")?.length() ?: 0,
                odometerHistoryCount = extractOdometerHistoryCount(json),
                integrityVerified = validated.integrityVerified,
                unknownTopLevelFields = validated.unknownTopLevelFields
            )
        )
    }

    suspend fun restoreFromJsonString(
        rawJson: String,
        createSafetyBackupFirst: Boolean = false
    ): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val validated = validateAndParseHeader(rawJson).getOrElse { return@withContext Result.failure(it) }
            val json = validated.json
            val now = System.currentTimeMillis()
            val usedRestoredUuids = mutableSetOf<String>()

            val vehicleObj = json.getJSONObject("vehicle")
            val vehicleId = vehicleObj.optLong("id", 1L)
            val (vehicleSyncUuid, vehicleSyncStrategy) = resolveRestoredSyncMetadata(
                item = vehicleObj,
                entityType = "vehicles",
                localId = vehicleId,
                index = 0,
                supportsLegacyDeterministicV5 = true,
                usedUuids = usedRestoredUuids
            )
            val vehicleEntity = VehicleEntity(
                id = vehicleId,
                brand = vehicleObj.optString("brand", "AUTOVEX"),
                model = vehicleObj.optString("model", "Veículo Restaurado"),
                year = vehicleObj.optInt("year", 2026),
                plate = vehicleObj.optString("plate", "AVX-2026"),
                vin = vehicleObj.optString("vin", ""),
                fuelType = vehicleObj.optString("fuelType", "FLEX"),
                tankCapacityLiters = vehicleObj.optDouble("tankCapacityLiters", 50.0),
                initialOdometer = vehicleObj.optDouble("initialOdometer", 0.0),
                currentOdometer = vehicleObj.optDouble("currentOdometer", 0.0),
                notes = vehicleObj.optString("notes", ""),
                createdAt = vehicleObj.optLong("createdAt", now),
                updatedAt = vehicleObj.optLong("updatedAt", now),
                syncUuid = vehicleSyncUuid,
                syncUuidStrategy = vehicleSyncStrategy,
                deletedAt = if (vehicleObj.has("deletedAt") && !vehicleObj.isNull("deletedAt")) {
                    vehicleObj.optLong("deletedAt")
                } else null
            )

            val fuelList = mutableListOf<FuelEntryEntity>()
            json.optJSONArray("fuel_entries")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val item = arr.getJSONObject(i)
                    val id = item.optLong("id", 0L)
                    val ts = item.optLong("timestamp", now)
                    val (uuid, strategy) = resolveRestoredSyncMetadata(
                        item = item,
                        entityType = "fuel_entries",
                        localId = id,
                        index = i,
                        supportsLegacyDeterministicV5 = true,
                        usedUuids = usedRestoredUuids
                    )
                    fuelList.add(
                        FuelEntryEntity(
                            id = id,
                            vehicleId = item.optLong("vehicleId", vehicleEntity.id),
                            timestamp = ts,
                            odometer = item.optDouble("odometer", 0.0),
                            liters = item.optDouble("liters", 0.0),
                            pricePerLiter = item.optDouble("pricePerLiter", 0.0),
                            totalPrice = item.optDouble("totalPrice", 0.0),
                            fuelType = item.optString("fuelType", "Etanol"),
                            gasStation = item.optString("gasStation", ""),
                            isFullTank = item.optBoolean("isFullTank", true),
                            notes = item.optString("notes", ""),
                            syncUuid = uuid,
                            syncUuidStrategy = strategy,
                            expenseScope = if (item.has("expenseScope") && !item.isNull("expenseScope")) {
                                ExpenseScope.normalize(item.optString("expenseScope"))
                            } else ExpenseScope.PERSONAL,
                            updatedAt = if (item.has("updatedAt") && !item.isNull("updatedAt")) {
                                item.optLong("updatedAt", ts)
                            } else ts,
                            deletedAt = if (item.has("deletedAt") && !item.isNull("deletedAt")) {
                                item.optLong("deletedAt")
                            } else null
                        )
                    )
                }
            }

            val measurementList = mutableListOf<MeasurementEntity>()
            json.optJSONArray("measurement_entries")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val item = arr.getJSONObject(i)
                    measurementList.add(
                        MeasurementEntity(
                            id = item.optLong("id", 0L),
                            vehicleId = item.optLong("vehicleId", vehicleEntity.id),
                            timestamp = item.optLong("timestamp", now),
                            odometer = item.optDouble("odometer", 0.0),
                            measurementType = item.optString("measurementType", "PRESSÃO PNEUS"),
                            componentId = item.optString("componentId", "GENERAL"),
                            value = item.optDouble("value", 0.0),
                            unit = item.optString("unit", "PSI"),
                            status = item.optString("status", "NORMAL"),
                            notes = item.optString("notes", "")
                        )
                    )
                }
            }

            val financialList = mutableListOf<FinancialEntryEntity>()
            json.optJSONArray("financial_entries")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val item = arr.getJSONObject(i)
                    val id = item.optLong("id", 0L)
                    val ts = item.optLong("timestamp", now)
                    val (uuid, strategy) = resolveRestoredSyncMetadata(
                        item = item,
                        entityType = "financial_entries",
                        localId = id,
                        index = i,
                        supportsLegacyDeterministicV5 = true,
                        usedUuids = usedRestoredUuids
                    )
                    financialList.add(
                        FinancialEntryEntity(
                            id = id,
                            vehicleId = item.optLong("vehicleId", vehicleEntity.id),
                            timestamp = ts,
                            category = item.optString("category", "OUTROS"),
                            description = item.optString("description", ""),
                            amount = item.optDouble("amount", 0.0),
                            isPaid = item.optBoolean("isPaid", true),
                            dueDate = if (!item.isNull("dueDate")) item.optLong("dueDate") else null,
                            notes = item.optString("notes", ""),
                            linkedMaintenanceId = if (!item.isNull("linkedMaintenanceId")) item.optLong("linkedMaintenanceId") else null,
                            syncUuid = uuid,
                            syncUuidStrategy = strategy,
                            expenseScope = if (item.has("expenseScope") && !item.isNull("expenseScope")) {
                                ExpenseScope.normalize(item.optString("expenseScope"))
                            } else ExpenseScope.PERSONAL,
                            updatedAt = if (item.has("updatedAt") && !item.isNull("updatedAt")) {
                                item.optLong("updatedAt", ts)
                            } else ts,
                            deletedAt = if (item.has("deletedAt") && !item.isNull("deletedAt")) {
                                item.optLong("deletedAt")
                            } else null
                        )
                    )
                }
            }

            val maintenanceList = mutableListOf<MaintenanceEntryEntity>()
            json.optJSONArray("maintenance_entries")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val item = arr.getJSONObject(i)
                    val id = item.optLong("id", 0L)
                    val ts = item.optLong("timestamp", now)
                    val (uuid, strategy) = resolveRestoredSyncMetadata(
                        item = item,
                        entityType = "maintenance_entries",
                        localId = id,
                        index = i,
                        supportsLegacyDeterministicV5 = true,
                        usedUuids = usedRestoredUuids
                    )
                    maintenanceList.add(
                        MaintenanceEntryEntity(
                            id = id,
                            vehicleId = item.optLong("vehicleId", vehicleEntity.id),
                            timestamp = ts,
                            odometer = item.optDouble("odometer", 0.0),
                            title = item.optString("title", "Manutenção"),
                            serviceType = item.optString("serviceType", "PREVENTIVA"),
                            workshop = item.optString("workshop", ""),
                            cost = item.optDouble("cost", 0.0),
                            nextDueKm = if (!item.isNull("nextDueKm")) item.optDouble("nextDueKm") else null,
                            nextDueDate = if (!item.isNull("nextDueDate")) item.optLong("nextDueDate") else null,
                            isCompleted = item.optBoolean("isCompleted", true),
                            notes = item.optString("notes", ""),
                            planId = if (!item.isNull("planId")) item.optLong("planId") else null,
                            planItemKey = if (!item.isNull("planItemKey")) {
                                item.optString("planItemKey").ifBlank { null }
                            } else null,
                            isCorrective = item.optBoolean("isCorrective", false),
                            syncUuid = uuid,
                            syncUuidStrategy = strategy,
                            expenseScope = if (item.has("expenseScope") && !item.isNull("expenseScope")) {
                                ExpenseScope.normalize(item.optString("expenseScope"))
                            } else ExpenseScope.PERSONAL,
                            updatedAt = if (item.has("updatedAt") && !item.isNull("updatedAt")) {
                                item.optLong("updatedAt", ts)
                            } else ts,
                            deletedAt = if (item.has("deletedAt") && !item.isNull("deletedAt")) {
                                item.optLong("deletedAt")
                            } else null
                        )
                    )
                }
            }

            val maintenancePlansArr = json.optJSONArray("maintenance_plans")
            val maintenancePlanList = if (maintenancePlansArr != null) {
                val list = mutableListOf<MaintenancePlanEntity>()
                for (i in 0 until maintenancePlansArr.length()) {
                    val item = maintenancePlansArr.getJSONObject(i)
                    val id = item.optLong("id", 0L)
                    val (uuid, strategy) = resolveRestoredSyncMetadata(
                        item = item,
                        entityType = "maintenance_plans",
                        localId = id,
                        index = i,
                        supportsLegacyDeterministicV5 = false,
                        usedUuids = usedRestoredUuids
                    )
                    list.add(
                        MaintenancePlanEntity(
                            id = id,
                            vehicleId = item.optLong("vehicleId", vehicleEntity.id),
                            itemKey = item.optString("itemKey", "CUSTOM_${i + 1}"),
                            name = item.optString("name", "Serviço Preventivo"),
                            isCustom = item.optBoolean("isCustom", false),
                            criterion = item.optString("criterion", "NONE"),
                            intervalKm = if (!item.isNull("intervalKm")) item.optDouble("intervalKm") else null,
                            intervalDays = if (!item.isNull("intervalDays")) item.optInt("intervalDays") else null,
                            warningKmBefore = if (!item.isNull("warningKmBefore")) item.optDouble("warningKmBefore") else null,
                            warningDaysBefore = if (!item.isNull("warningDaysBefore")) item.optInt("warningDaysBefore") else null,
                            lastMaintenanceDate = if (!item.isNull("lastMaintenanceDate")) item.optLong("lastMaintenanceDate") else null,
                            lastMaintenanceKm = if (!item.isNull("lastMaintenanceKm")) item.optDouble("lastMaintenanceKm") else null,
                            nextDueDate = if (!item.isNull("nextDueDate")) item.optLong("nextDueDate") else null,
                            nextDueKm = if (!item.isNull("nextDueKm")) item.optDouble("nextDueKm") else null,
                            lastPaidValue = if (!item.isNull("lastPaidValue")) item.optDouble("lastPaidValue") else null,
                            notes = item.optString("notes", ""),
                            lastNotifiedAlertKey = if (!item.isNull("lastNotifiedAlertKey")) {
                                item.optString("lastNotifiedAlertKey").ifBlank { null }
                            } else null,
                            createdAt = item.optLong("createdAt", now),
                            updatedAt = item.optLong("updatedAt", now),
                            syncUuid = uuid,
                            syncUuidStrategy = strategy,
                            deletedAt = if (item.has("deletedAt") && !item.isNull("deletedAt")) {
                                item.optLong("deletedAt")
                            } else null
                        )
                    )
                }
                list
            } else {
                // Retrocompatibilidade V1/V2: garante criação dos 5 itens padrão com UUID v4 único
                DefaultMaintenanceCatalog.createUnconfiguredDefaultPlans().map { plan ->
                    val uniqueUuid = SyncUuidGenerator.generateUniqueUuidV4(usedRestoredUuids)
                    plan.copy(
                        vehicleId = vehicleEntity.id,
                        syncUuid = uniqueUuid,
                        syncUuidStrategy = SyncUuidStrategy.PERSISTED_UUID_V4,
                        deletedAt = null
                    )
                }
            }

            val tripList = mutableListOf<TripEntryEntity>()
            json.optJSONArray("trip_entries")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val item = arr.getJSONObject(i)
                    val id = item.optLong("id", 0L)
                    val startTs = item.optLong("startTimestamp", now)
                    val endTs = if (!item.isNull("endTimestamp")) item.optLong("endTimestamp") else null
                    val rate = if (item.has("ratePerKm") && !item.isNull("ratePerKm")) {
                        item.optDouble("ratePerKm", 0.99).takeIf { it.isFinite() && it >= 0.0 } ?: 0.99
                    } else 0.99
                    val (uuid, strategy) = resolveRestoredSyncMetadata(
                        item = item,
                        entityType = "trip_entries",
                        localId = id,
                        index = i,
                        supportsLegacyDeterministicV5 = true,
                        usedUuids = usedRestoredUuids
                    )
                    tripList.add(
                        TripEntryEntity(
                            id = id,
                            vehicleId = item.optLong("vehicleId", vehicleEntity.id),
                            startTimestamp = startTs,
                            endTimestamp = endTs,
                            origin = item.optString("origin", ""),
                            destination = item.optString("destination", ""),
                            startOdometer = item.optDouble("startOdometer", 0.0),
                            endOdometer = if (!item.isNull("endOdometer")) item.optDouble("endOdometer") else null,
                            gpsDistanceKm = if (item.has("gpsDistanceKm") && !item.isNull("gpsDistanceKm")) item.optDouble("gpsDistanceKm").takeIf { it.isFinite() && it >= 0.0 } else null,
                            gpsMaxSpeedKmh = if (item.has("gpsMaxSpeedKmh") && !item.isNull("gpsMaxSpeedKmh")) item.optDouble("gpsMaxSpeedKmh").takeIf { it.isFinite() && it in 0.0..260.0 } else null,
                            gpsMovingTimeMs = if (item.has("gpsMovingTimeMs") && !item.isNull("gpsMovingTimeMs")) item.optLong("gpsMovingTimeMs").coerceAtLeast(0L) else null,
                            gpsStoppedTimeMs = if (item.has("gpsStoppedTimeMs") && !item.isNull("gpsStoppedTimeMs")) item.optLong("gpsStoppedTimeMs").coerceAtLeast(0L) else null,
                            odometerRecoveredDistanceKm = if (item.has("odometerRecoveredDistanceKm") && !item.isNull("odometerRecoveredDistanceKm")) item.optDouble("odometerRecoveredDistanceKm").takeIf { it.isFinite() && it >= 0.0 } else null,
                            gpsLastFixTimestampMs = if (item.has("gpsLastFixTimestampMs") && !item.isNull("gpsLastFixTimestampMs")) item.optLong("gpsLastFixTimestampMs") else null,
                            gpsLossDetectedAtMs = if (item.has("gpsLossDetectedAtMs") && !item.isNull("gpsLossDetectedAtMs")) item.optLong("gpsLossDetectedAtMs") else null,
                            hasUnmeasuredGpsGap = if (item.has("hasUnmeasuredGpsGap") && !item.isNull("hasUnmeasuredGpsGap")) item.optBoolean("hasUnmeasuredGpsGap") else null,
                            distanceSource = item.optString("distanceSource").takeIf { it.isNotBlank() },
                            fuelReferenceKmL = item.optDouble("fuelReferenceKmL", Double.NaN).takeIf { it.isFinite() && it > 0.0 },
                            autonomyStartKm = item.optDouble("autonomyStartKm", Double.NaN).takeIf { it.isFinite() && it >= 0.0 },
                            autonomyEndKm = item.optDouble("autonomyEndKm", Double.NaN).takeIf { it.isFinite() && it >= 0.0 },
                            estimatedDrivingFuelLiters = item.optDouble("estimatedDrivingFuelLiters", Double.NaN).takeIf { it.isFinite() && it >= 0.0 },
                            idleTimeMs = if (item.has("idleTimeMs") && !item.isNull("idleTimeMs")) item.optLong("idleTimeMs").coerceAtLeast(0L) else null,
                            estimatedIdleFuelLiters = item.optDouble("estimatedIdleFuelLiters", Double.NaN).takeIf { it.isFinite() && it >= 0.0 },
                            estimatedTotalFuelLiters = item.optDouble("estimatedTotalFuelLiters", Double.NaN).takeIf { it.isFinite() && it >= 0.0 },
                            fuelTypeAtStart = item.optString("fuelTypeAtStart").takeIf { it.isNotBlank() },
                            fuelEstimateMethod = item.optString("fuelEstimateMethod").takeIf { it.isNotBlank() },
                            purpose = item.optString("purpose", "TRABALHO"),
                            ratePerKm = rate,
                            tollCost = item.optDouble("tollCost", 0.0),
                            isResidence = item.optBoolean("isResidence", false),
                            notes = item.optString("notes", ""),
                            syncUuid = uuid,
                            syncUuidStrategy = strategy,
                            createdAt = if (item.has("createdAt") && !item.isNull("createdAt")) {
                                item.optLong("createdAt", startTs)
                            } else startTs,
                            updatedAt = if (item.has("updatedAt") && !item.isNull("updatedAt")) {
                                item.optLong("updatedAt", endTs ?: startTs)
                            } else (endTs ?: startTs),
                            deletedAt = if (item.has("deletedAt") && !item.isNull("deletedAt")) {
                                item.optLong("deletedAt")
                            } else null
                        )
                    )
                }
            }

            val alertList = mutableListOf<AlertRecordEntity>()
            json.optJSONArray("alert_records")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val item = arr.getJSONObject(i)
                    alertList.add(
                        AlertRecordEntity(
                            id = item.optLong("id", 0L),
                            vehicleId = item.optLong("vehicleId", vehicleEntity.id),
                            alertKey = item.optString("alertKey", "RESTORED_${i + 1}"),
                            category = item.optString("category", "MAINTENANCE"),
                            severity = item.optString("severity", "ATTENTION"),
                            title = item.optString("title", "Alerta"),
                            description = item.optString("description", ""),
                            recommendation = item.optString("recommendation", ""),
                            isResolved = item.optBoolean("isResolved", false),
                            createdAt = item.optLong("createdAt", now),
                            resolvedAt = if (!item.isNull("resolvedAt")) item.optLong("resolvedAt") else null,
                            lastNotifiedAt = if (!item.isNull("lastNotifiedAt")) item.optLong("lastNotifiedAt") else null
                        )
                    )
                }
            }

            val tollBatchList = mutableListOf<TollImportBatchEntity>()
            json.optJSONArray("toll_import_batches")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val item = arr.getJSONObject(i)
                    val id = item.optLong("id", 0L)
                    val importedAt = item.optLong("importedAt", now)
                    val (uuid, strategy) = resolveRestoredSyncMetadata(
                        item = item,
                        entityType = "toll_import_batches",
                        localId = id,
                        index = i,
                        supportsLegacyDeterministicV5 = true,
                        usedUuids = usedRestoredUuids
                    )
                    tollBatchList.add(
                        TollImportBatchEntity(
                            id = id,
                            vehicleId = item.optLong("vehicleId", vehicleEntity.id),
                            batchCode = item.optString("batchCode", "RESTORED-LOT-${i + 1}"),
                            sourceFileName = item.optString("sourceFileName", "extrato_veloe.pdf"),
                            sourceFileSha256 = item.optString("sourceFileSha256", ""),
                            storedPdfPath = item.optString("storedPdfPath", ""),
                            weekStartMs = item.optLong("weekStartMs", now),
                            weekEndMs = item.optLong("weekEndMs", now),
                            weekLabel = item.optString("weekLabel", "Lote restaurado"),
                            pageCount = item.optInt("pageCount", 1),
                            importedAt = importedAt,
                            notes = item.optString("notes", ""),
                            reportedTotalAmount = if (item.has("reportedTotalAmount") && !item.isNull("reportedTotalAmount")) {
                                item.optDouble("reportedTotalAmount").takeIf { it.isFinite() }
                            } else null,
                            reportedTotalLabel = if (item.has("reportedTotalLabel") && !item.isNull("reportedTotalLabel")) {
                                item.optString("reportedTotalLabel").ifBlank { null }
                            } else null,
                            unparsedLinesCount = item.optInt("unparsedLinesCount", 0),
                            duplicateWarningsCount = item.optInt("duplicateWarningsCount", 0),
                            importIssueNotes = item.optString("importIssueNotes", ""),
                            syncUuid = uuid,
                            syncUuidStrategy = strategy,
                            updatedAt = if (item.has("updatedAt") && !item.isNull("updatedAt")) {
                                item.optLong("updatedAt", importedAt)
                            } else importedAt,
                            deletedAt = if (item.has("deletedAt") && !item.isNull("deletedAt")) {
                                item.optLong("deletedAt")
                            } else null
                        )
                    )
                }
            }

            val tollEntryList = mutableListOf<TollEntryEntity>()
            json.optJSONArray("toll_entries")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val item = arr.getJSONObject(i)
                    val id = item.optLong("id", 0L)
                    val restoredVehicleId = item.optLong("vehicleId", vehicleEntity.id)
                    val restoredOrigin = item.optString("entryOrigin", "VELOE_IMPORT").ifBlank { "VELOE_IMPORT" }
                    val restoredBatchId = if (item.has("batchId") && !item.isNull("batchId")) {
                        item.optLong("batchId").takeIf { it > 0L }
                    } else null
                    val defaultSourceName = if (restoredOrigin == "MANUAL") "" else "extrato_veloe.pdf"
                    val restoredDateText = item.optString("dateText", "")
                    val restoredTimeText = item.optString("timeText", "")
                    val restoredConcessionaire = item.optString("concessionaire", "")
                    val restoredHighway = item.optString("highway", "")
                    val restoredAmount = item.optDouble("amount", 0.0)
                    val restoredTripId = if (item.has("tripId") && !item.isNull("tripId")) item.optLong("tripId") else null
                    val rawDedupKey = item.optString("dedupKey", "").trim()
                    val resolvedDedupKey = rawDedupKey.ifBlank {
                        TollDedupKeyGenerator.buildDedupKey(
                            vehicleId = restoredVehicleId,
                            entryOrigin = restoredOrigin,
                            dateText = restoredDateText,
                            timeText = restoredTimeText,
                            concessionaire = restoredConcessionaire,
                            highway = restoredHighway,
                            amount = restoredAmount
                        )
                    }
                    val resolvedAssociationStatus = if (item.has("associationStatus") && !item.isNull("associationStatus")) {
                        val rawStatus = item.optString("associationStatus", "").trim()
                        if (rawStatus.isNotEmpty()) {
                            TollAssociationStatus.normalize(rawStatus)
                        } else if (restoredTripId != null) {
                            TollAssociationStatus.ASSOCIATED
                        } else {
                            TollAssociationStatus.UNASSOCIATED
                        }
                    } else if (restoredTripId != null) {
                        TollAssociationStatus.ASSOCIATED
                    } else {
                        TollAssociationStatus.UNASSOCIATED
                    }
                    val (uuid, strategy) = resolveRestoredSyncMetadata(
                        item = item,
                        entityType = "toll_entries",
                        localId = id,
                        index = i,
                        supportsLegacyDeterministicV5 = true,
                        usedUuids = usedRestoredUuids
                    )

                    tollEntryList.add(
                        TollEntryEntity(
                            id = id,
                            vehicleId = restoredVehicleId,
                            batchId = restoredBatchId,
                            batchCode = item.optString("batchCode", ""),
                            sourcePdfName = item.optString("sourcePdfName", defaultSourceName),
                            passageTimestamp = item.optLong("passageTimestamp", now),
                            dateText = restoredDateText,
                            timeText = restoredTimeText,
                            concessionaire = restoredConcessionaire,
                            highway = restoredHighway,
                            municipality = item.optString("municipality", ""),
                            amount = restoredAmount,
                            isPaid = item.optBoolean("isPaid", true),
                            isReimbursable = item.optBoolean("isReimbursable", true),
                            isReimbursed = item.optBoolean("isReimbursed", false),
                            reimbursedAt = if (item.has("reimbursedAt") && !item.isNull("reimbursedAt")) {
                                item.optLong("reimbursedAt")
                            } else null,
                            tripId = restoredTripId,
                            createdAt = item.optLong("createdAt", now),
                            updatedAt = item.optLong("updatedAt", now),
                            plaza = item.optString("plaza", ""),
                            paymentMethod = item.optString("paymentMethod", ""),
                            entryOrigin = restoredOrigin,
                            syncUuid = uuid,
                            syncUuidStrategy = strategy,
                            dedupKey = resolvedDedupKey,
                            associationStatus = resolvedAssociationStatus,
                            deletedAt = if (item.has("deletedAt") && !item.isNull("deletedAt")) {
                                item.optLong("deletedAt")
                            } else null
                        )
                    )
                }
            }

            val tollHistoryList = mutableListOf<TollReimbursementHistoryEntity>()
            json.optJSONArray("toll_reimbursement_history")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val item = arr.getJSONObject(i)
                    val id = item.optLong("id", 0L)
                    val changedAt = item.optLong("changedAt", now)
                    val restoredHistoryBatchId = if (item.has("batchId") && !item.isNull("batchId")) {
                        item.optLong("batchId").takeIf { it > 0L }
                    } else null
                    val (uuid, strategy) = resolveRestoredSyncMetadata(
                        item = item,
                        entityType = "toll_reimbursement_history",
                        localId = id,
                        index = i,
                        supportsLegacyDeterministicV5 = false,
                        usedUuids = usedRestoredUuids
                    )
                    tollHistoryList.add(
                        TollReimbursementHistoryEntity(
                            id = id,
                            vehicleId = item.optLong("vehicleId", vehicleEntity.id),
                            batchId = restoredHistoryBatchId,
                            tollEntryId = item.optLong("tollEntryId", 0L),
                            batchCode = item.optString("batchCode", ""),
                            sourcePdfName = item.optString("sourcePdfName", ""),
                            passageDateText = item.optString("passageDateText", ""),
                            passageTimeText = item.optString("passageTimeText", ""),
                            concessionaire = item.optString("concessionaire", ""),
                            amount = item.optDouble("amount", 0.0),
                            previousReimbursed = item.optBoolean("previousReimbursed", false),
                            newReimbursed = item.optBoolean("newReimbursed", false),
                            operationType = item.optString("operationType", "INDIVIDUAL"),
                            changedAt = changedAt,
                            syncUuid = uuid,
                            syncUuidStrategy = strategy,
                            updatedAt = if (item.has("updatedAt") && !item.isNull("updatedAt")) {
                                item.optLong("updatedAt", changedAt)
                            } else changedAt,
                            deletedAt = if (item.has("deletedAt") && !item.isNull("deletedAt")) {
                                item.optLong("deletedAt")
                            } else null
                        )
                    )
                }
            }

            val revenueList = mutableListOf<RevenueEntryEntity>()
            json.optJSONArray("revenue_entries")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val item = arr.getJSONObject(i)
                    val id = item.optLong("id", 0L)
                    val (uuid, strategy) = resolveRestoredSyncMetadata(
                        item = item,
                        entityType = "revenue_entries",
                        localId = id,
                        index = i,
                        supportsLegacyDeterministicV5 = true,
                        usedUuids = usedRestoredUuids
                    )
                    revenueList.add(
                        RevenueEntryEntity(
                            id = id,
                            vehicleId = item.optLong("vehicleId", vehicleEntity.id),
                            category = item.optString("category", "KM_REIMBURSEMENT"),
                            description = item.optString("description", ""),
                            totalAmount = item.optDouble("totalAmount", 0.0),
                            receivedAmount = item.optDouble("receivedAmount", 0.0),
                            status = item.optString("status", "PENDENTE"),
                            referenceDate = item.optLong("referenceDate", now),
                            payer = item.optString("payer", ""),
                            notes = item.optString("notes", ""),
                            tripId = if (item.has("tripId") && !item.isNull("tripId")) item.optLong("tripId") else null,
                            createdAt = item.optLong("createdAt", now),
                            updatedAt = item.optLong("updatedAt", now),
                            syncUuid = uuid,
                            syncUuidStrategy = strategy,
                            requestedAt = if (item.has("requestedAt") && !item.isNull("requestedAt")) {
                                item.optLong("requestedAt")
                            } else null,
                            requestedAmount = if (item.has("requestedAmount") && !item.isNull("requestedAmount")) {
                                item.optDouble("requestedAmount").takeIf { it.isFinite() }
                            } else null,
                            requestBatchCode = if (item.has("requestBatchCode") && !item.isNull("requestBatchCode")) {
                                item.optString("requestBatchCode").ifBlank { null }
                            } else null,
                            deletedAt = if (item.has("deletedAt") && !item.isNull("deletedAt")) {
                                item.optLong("deletedAt")
                            } else null
                        )
                    )
                }
            }

            val revenuePaymentList = mutableListOf<RevenuePaymentEntity>()
            json.optJSONArray("revenue_payments")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val item = arr.getJSONObject(i)
                    val id = item.optLong("id", 0L)
                    val payDate = item.optLong("paymentDate", now)
                    val (uuid, strategy) = resolveRestoredSyncMetadata(
                        item = item,
                        entityType = "revenue_payments",
                        localId = id,
                        index = i,
                        supportsLegacyDeterministicV5 = true,
                        usedUuids = usedRestoredUuids
                    )
                    revenuePaymentList.add(
                        RevenuePaymentEntity(
                            id = id,
                            revenueId = item.optLong("revenueId", 0L),
                            amount = item.optDouble("amount", 0.0),
                            paymentDate = payDate,
                            notes = item.optString("notes", ""),
                            syncUuid = uuid,
                            syncUuidStrategy = strategy,
                            createdAt = if (item.has("createdAt") && !item.isNull("createdAt")) {
                                item.optLong("createdAt", payDate)
                            } else payDate,
                            updatedAt = if (item.has("updatedAt") && !item.isNull("updatedAt")) {
                                item.optLong("updatedAt", payDate)
                            } else payDate,
                            deletedAt = if (item.has("deletedAt") && !item.isNull("deletedAt")) {
                                item.optLong("deletedAt")
                            } else null
                        )
                    )
                }
            }

            val kmRateConfigList = mutableListOf<KmRateConfigEntity>()
            json.optJSONArray("km_rate_configs")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val item = arr.getJSONObject(i)
                    val id = item.optLong("id", 0L)
                    val rate = item.optDouble("ratePerKm", 0.99).takeIf { it.isFinite() && it >= 0.0 } ?: 0.99
                    val (uuid, strategy) = resolveRestoredSyncMetadata(
                        item = item,
                        entityType = "km_rate_configs",
                        localId = id,
                        index = i,
                        supportsLegacyDeterministicV5 = true,
                        usedUuids = usedRestoredUuids
                    )
                    kmRateConfigList.add(
                        KmRateConfigEntity(
                            id = id,
                            vehicleId = item.optLong("vehicleId", vehicleEntity.id),
                            syncUuid = uuid,
                            syncUuidStrategy = strategy,
                            ratePerKm = rate,
                            effectiveFrom = item.optLong("effectiveFrom", 0L),
                            effectiveTo = if (item.has("effectiveTo") && !item.isNull("effectiveTo")) {
                                item.optLong("effectiveTo")
                            } else null,
                            notes = item.optString("notes", ""),
                            createdAt = item.optLong("createdAt", now),
                            updatedAt = item.optLong("updatedAt", now),
                            deletedAt = if (item.has("deletedAt") && !item.isNull("deletedAt")) {
                                item.optLong("deletedAt")
                            } else null
                        )
                    )
                }
            }
            if (kmRateConfigList.isEmpty()) {
                // Retrocompatibilidade V1–V9: garante seed inicial histórico de R$ 0,99/km sem alterar trip_entries
                val seedUuid = SyncUuidGenerator.deterministicUuidV5(
                    entityType = "km_rate_configs",
                    localId = vehicleEntity.id,
                    extraOrigin = "initial_default_0.99"
                )
                val (resolvedSeedUuid, resolvedSeedStrategy) = if (seedUuid.lowercase(Locale.US) !in usedRestoredUuids) {
                    usedRestoredUuids.add(seedUuid.lowercase(Locale.US))
                    seedUuid to SyncUuidStrategy.LEGACY_DETERMINISTIC_V5
                } else {
                    SyncUuidGenerator.generateUniqueUuidV4(usedRestoredUuids) to SyncUuidStrategy.MIGRATION_ASSIGNED_V4
                }
                kmRateConfigList.add(
                    KmRateConfigEntity(
                        vehicleId = vehicleEntity.id,
                        syncUuid = resolvedSeedUuid,
                        syncUuidStrategy = resolvedSeedStrategy,
                        ratePerKm = 0.99,
                        effectiveFrom = 0L,
                        effectiveTo = null,
                        notes = "Tarifa padrão histórica inicial (R$ 0,99/km)",
                        createdAt = vehicleEntity.createdAt,
                        updatedAt = vehicleEntity.createdAt,
                        deletedAt = null
                    )
                )
            }

            // A restauração solicitada com cópia de segurança só pode prosseguir se ela for criada.
            if (createSafetyBackupFirst && database.vehicleDao().getVehicle() != null) {
                val safetyBackupResult = createManualBackup()
                if (safetyBackupResult.isFailure) {
                    return@withContext Result.failure(
                        IllegalStateException(
                            "Restauração cancelada: não foi possível criar o backup de segurança dos dados atuais. " +
                                (safetyBackupResult.exceptionOrNull()?.message ?: "Verifique o espaço disponível e tente novamente."),
                            safetyBackupResult.exceptionOrNull()
                        )
                    )
                }
            }

            // Snapshot do DataStore para compensar falhas depois que a restauração começar.
            val previousPreferencesSnapshot = preferencesManager.captureRestorePreferencesSnapshot()
            val previousBarSnapshot = runCatching { preferencesManager.readBarAutonomySnapshotStrict() }.getOrNull()

            beginRestoreOperation()
            try {
                // Etapas 2, 3 e 4: Transação Atômica no Room Database (veículo -> fuel_entries -> demais tabelas)
                database.withTransaction {
                    database.kmRateConfigDao().clearAll()
                    database.revenueDao().clearAllPayments()
                    database.revenueDao().clearAllRevenues()
                    database.tollDao().clearAllReimbursementHistory()
                    database.tollDao().clearAllEntries()
                    database.tollDao().clearAllBatches()
                    database.tripDao().clearAll()
                    database.fuelDao().clearAll()
                    database.measurementDao().clearAll()
                    database.financialDao().clearAll()
                    database.maintenanceDao().clearAll()
                    database.maintenancePlanDao().clearAll()
                    database.alertDao().clearAll()

                    // Etapa 2: Restaurar dados do veículo
                    database.vehicleDao().insertOrUpdate(vehicleEntity)

                    // Etapa 3: Restaurar abastecimentos reais em fuel_entries
                    if (fuelList.isNotEmpty()) database.fuelDao().insertAll(fuelList)

                    // Etapa 4: Restaurar demais entidades do Room
                    if (kmRateConfigList.isNotEmpty()) database.kmRateConfigDao().insertAll(kmRateConfigList)
                    if (measurementList.isNotEmpty()) database.measurementDao().insertAll(measurementList)
                    if (financialList.isNotEmpty()) database.financialDao().insertAll(financialList)
                    if (maintenanceList.isNotEmpty()) database.maintenanceDao().insertAll(maintenanceList)
                    if (maintenancePlanList.isNotEmpty()) database.maintenancePlanDao().insertAll(maintenancePlanList)
                    if (tripList.isNotEmpty()) database.tripDao().insertAll(tripList)
                    if (alertList.isNotEmpty()) database.alertDao().insertAll(alertList)

                    val validTripIds = database.tripDao().getAllListSync().map { it.id }.toSet()

                    if (tollBatchList.isNotEmpty()) {
                        database.tollDao().insertBatches(tollBatchList)
                    }
                    if (tollEntryList.isNotEmpty()) {
                        val validBatchIds = database.tollDao().getAllBatchesListSync().map { it.id }.toSet()
                        val safeEntries = tollEntryList
                            .filter { it.batchId == null || it.batchId in validBatchIds }
                            .map { entry ->
                                if (entry.tripId != null && entry.tripId !in validTripIds) {
                                    entry.copy(
                                        tripId = null,
                                        associationStatus = TollAssociationStatus.UNASSOCIATED
                                    )
                                } else {
                                    entry
                                }
                            }
                        if (safeEntries.isNotEmpty()) {
                            database.tollDao().insertEntries(safeEntries)
                        }
                    }
                    if (tollHistoryList.isNotEmpty()) {
                        val validBatchIds = database.tollDao().getAllBatchesListSync().map { it.id }.toSet()
                        val validEntryIds = database.tollDao().getAllEntriesListSync().map { it.id }.toSet()
                        val safeHistory = tollHistoryList.filter {
                            (it.batchId == null || it.batchId in validBatchIds) && it.tollEntryId in validEntryIds
                        }
                        if (safeHistory.isNotEmpty()) {
                            database.tollDao().insertReimbursementHistoryList(safeHistory)
                        }
                    }

                    if (revenueList.isNotEmpty()) {
                        val safeRevenues = revenueList.map { rev ->
                            if (rev.tripId != null && rev.tripId !in validTripIds) {
                                rev.copy(tripId = null)
                            } else {
                                rev
                            }
                        }
                        safeRevenues.forEach { database.revenueDao().insertRevenue(it) }
                        val validRevenueIds = database.revenueDao().getAllRevenuesListSync().map { it.id }.toSet()
                        revenuePaymentList
                            .filter { it.revenueId in validRevenueIds }
                            .forEach { database.revenueDao().insertPayment(it) }
                    }

                    // Recalcula odômetro preservando leituras maiores válidas (combustível, manutenção, viagens ou veículo restaurado)
                    val maxFuelKm = database.fuelDao().getLatestEntry()?.odometer ?: 0.0
                    val maxMaintKm = maintenanceList.maxOfOrNull { it.odometer } ?: 0.0
                    val maxTripKm = tripList.mapNotNull { it.endOdometer ?: it.startOdometer }.maxOrNull() ?: 0.0
                    val targetOdometer = maxOf(
                        vehicleEntity.initialOdometer,
                        vehicleEntity.currentOdometer,
                        maxFuelKm,
                        maxMaintKm,
                        maxTripKm
                    )
                    database.vehicleDao().updateOdometer(targetOdometer)

                    // Protocolo ADX 1.0 (Room v12+): limpa fila/tombstones/recibos transitórios,
                    // preserva chaves de pareamento, rotaciona syncEpochUuid e zera cursores
                    // para exigir exportação FULL antes de incrementais.
                    val deviceFallback = SyncUuidGenerator.newUuid()
                    var rotatedEpoch = SyncUuidGenerator.newUuid()
                    while (rotatedEpoch == deviceFallback) {
                        rotatedEpoch = SyncUuidGenerator.newUuid()
                    }
                    database.adxDao().resetTransientSyncStateForRestore(
                        deviceInstanceUuidFallback = deviceFallback,
                        newSyncEpochUuid = rotatedEpoch
                    )

                val schemaVersion = json.optInt("schema_version", 1)

                // Restaura preferências e calibração com o rastreador local suprimido para não marcar
                // a própria restauração como alteração posterior do usuário.
                val barRestoreFailure: Exception? = preferencesManager.withLocalTrackingSuppressed {
                    val restoredLimitsObj = json.optJSONObject("telemetry_limits")
                    if (restoredLimitsObj != null) {
                        val restoredLimits = preferencesManager.parseLimitsFromJsonObject(restoredLimitsObj)
                        preferencesManager.saveAllLimits(restoredLimits, recordChange = false)
                    } else if (schemaVersion >= 4) {
                        // Backups v4+ sem telemetry_limits representam ausência de limites personalizados;
                        // limpa eventuais limites antigos para evitar contaminação local pós-restauração.
                        preferencesManager.saveAllLimits(emptyMap(), recordChange = false)
                    }

                    val prefsObj = json.optJSONObject("preferences")
                    if (prefsObj != null) {
                        if (prefsObj.has("auto_backup_enabled")) {
                            preferencesManager.setAutoBackupEnabled(
                                enabled = prefsObj.optBoolean("auto_backup_enabled", true),
                                recordChange = false
                            )
                        }
                        if (prefsObj.has("maintenance_alerts_enabled")) {
                            preferencesManager.setMaintenanceAlertsEnabled(
                                enabled = prefsObj.optBoolean("maintenance_alerts_enabled", true),
                                recordChange = false
                            )
                        }
                        if (prefsObj.has("consumption_alerts_enabled")) {
                            preferencesManager.setConsumptionAlertsEnabled(
                                enabled = prefsObj.optBoolean("consumption_alerts_enabled", true),
                                recordChange = false
                            )
                        }
                        if (prefsObj.has("cost_alerts_enabled")) {
                            preferencesManager.setCostAlertsEnabled(
                                enabled = prefsObj.optBoolean("cost_alerts_enabled", true),
                                recordChange = false
                            )
                        }
                        val restoredHome = prefsObj.optString("home_address", "")
                        val closedSet = mutableSetOf<String>()
                        prefsObj.optJSONArray("closed_days")?.let { arr ->
                            for (i in 0 until arr.length()) {
                                arr.optString(i).takeIf { it.isNotBlank() }?.let { closedSet.add(it) }
                            }
                        }
                        preferencesManager.restoreTripPreferences(restoredHome, closedSet)

                        val manualTollIds = mutableSetOf<Long>()
                        prefsObj.optJSONArray("manual_toll_assignments")?.let { arr ->
                            for (i in 0 until arr.length()) {
                                val parsedId = arr.optLong(i, 0L)
                                if (parsedId > 0L) {
                                    manualTollIds.add(parsedId)
                                }
                            }
                        }
                        preferencesManager.restoreManualTollAssignments(manualTollIds)
                        val checklistRaw = if (prefsObj.has("pretrip_checklist_json") && !prefsObj.isNull("pretrip_checklist_json")) {
                            prefsObj.optString("pretrip_checklist_json").takeIf { it.isNotBlank() }
                        } else null
                        preferencesManager.restorePreTripChecklistJson(checklistRaw)
                        val routesRaw = if (prefsObj.has("trip_gps_route_history_json") && !prefsObj.isNull("trip_gps_route_history_json")) {
                            prefsObj.optString("trip_gps_route_history_json").takeIf { it.isNotBlank() }
                        } else null
                        preferencesManager.restoreCompletedTripGpsRoutesJson(routesRaw)

                        if (prefsObj.has("odometer_change_history_json") && !prefsObj.isNull("odometer_change_history_json")) {
                            val rawOdo = prefsObj.opt("odometer_change_history_json")
                            val odoArr = when (rawOdo) {
                                is JSONArray -> rawOdo
                                is String -> runCatching { JSONArray(rawOdo) }.getOrNull()
                                else -> null
                            }
                            val restoredOdoHistory = preferencesManager.parseOdometerHistoryFromJsonArray(odoArr)
                            preferencesManager.restoreManualOdometerHistory(restoredOdoHistory)
                        }
                    } else {
                        preferencesManager.restoreManualTollAssignments(emptySet())
                    }

                    // Etapas 5 a 10: Restauração coordenada do Simulador de 9 Barras no DataStore
                    // com reconciliação via syncUuid pós-Room e validação estrita de leitura/gravação.
                    try {
                        val barData = validated.barSimulatorData
                        val initialRecordsToRestore = if (barData.hasHistorySection) {
                            barData.records
                        } else {
                            // Backup legado sem calibração: inicia limpo sem contaminar com dados anteriores do aparelho
                            emptyList()
                        }

                        // Etapa 5: Restaurar histórico completo no DataStore
                        preferencesManager.saveBarAutonomySimulations(initialRecordsToRestore)

                        // Etapas 6 e 7: Restaurar último nível selecionado e último combustível selecionado
                        val targetLastBars = barData.lastBars
                        val targetLastFuel = barData.lastFuel
                        when {
                            targetLastBars != null && targetLastFuel != null -> {
                                preferencesManager.saveBarAutonomyLastSelection(targetLastBars, targetLastFuel)
                            }
                            targetLastBars != null -> {
                                preferencesManager.clearBarAutonomyLastSelection()
                                preferencesManager.saveBarAutonomyLastSelection(targetLastBars, "")
                            }
                            targetLastFuel != null -> {
                                preferencesManager.saveBarAutonomyLastFuelOnly(targetLastFuel)
                            }
                            else -> {
                                preferencesManager.clearBarAutonomyLastSelection()
                            }
                        }

                        // Etapa 8: Executar reconciliação das associações utilizando syncUuid com fuel_entries já no Room
                        val restoredFuelEntries = database.fuelDao().getAllEntriesListSync()
                        val restoredVehicle = database.vehicleDao().getVehicle()
                        val tankCapacity = restoredVehicle?.tankCapacityLiters ?: vehicleEntity.tankCapacityLiters
                        val reconciled = BarAutonomyCalibrationEngine.reconcileAutoAssociations(
                            savedRecords = initialRecordsToRestore,
                            fuelEntries = restoredFuelEntries,
                            currentTankCapacityLiters = tankCapacity
                        )

                        // Etapa 9: Recalcular estados de calibração por combustível e persistir histórico consolidado
                        val finalizedRecords = BarAutonomyCalibrationEngine.applyCalibrationStatuses(
                            records = reconciled.updatedRecords,
                            currentTankCapacityLiters = tankCapacity
                        )
                        finalizedRecords.map { it.fuelKey }.distinct().forEach { fuelKey ->
                            val sampleFuel = finalizedRecords.first { it.fuelKey == fuelKey }.fuelName
                            BarAutonomyCalibrationEngine.buildFuelCalibrationSummary(
                                fuelName = sampleFuel,
                                fuelKey = fuelKey,
                                tankCapacityLiters = tankCapacity,
                                savedRecords = finalizedRecords,
                                fuelEntries = restoredFuelEntries
                            )
                        }
                        preferencesManager.saveBarAutonomySimulations(finalizedRecords)

                        // Etapa 10: Confirmar integridade final no DataStore (leitura estrita pós-gravação)
                        val verifiedSnapshot = preferencesManager.readBarAutonomySnapshotStrict()
                        val expectedStoredRecords = finalizedRecords
                            .sortedByDescending { it.timestampMs }
                            .take(BarAutonomyCalibrationEngine.MAX_STORED_SIMULATIONS)
                        if (verifiedSnapshot.records.size != expectedStoredRecords.size ||
                            verifiedSnapshot.records.map { it.id } != expectedStoredRecords.map { it.id }
                        ) {
                            throw IllegalStateException(
                                "Divergência na confirmação pós-gravação do histórico das 9 barras " +
                                    "(esperado=${expectedStoredRecords.size}, persistido=${verifiedSnapshot.records.size})."
                            )
                        }
                        if (verifiedSnapshot.lastBars != targetLastBars || verifiedSnapshot.lastFuel != targetLastFuel) {
                            throw IllegalStateException(
                                "Divergência na confirmação da última seleção do simulador de 9 barras " +
                                    "(esperado=${targetLastBars}/${targetLastFuel}, persistido=${verifiedSnapshot.lastBars}/${verifiedSnapshot.lastFuel})."
                            )
                        }
                        null
                    } catch (barError: Exception) {
                        // Em caso de falha de leitura/gravação do DataStore, tenta preservar o estado anterior e reporta erro
                        if (previousBarSnapshot != null) {
                            runCatching {
                                preferencesManager.saveBarAutonomySimulations(previousBarSnapshot.records)
                                val prevBars = previousBarSnapshot.lastBars
                                val prevFuel = previousBarSnapshot.lastFuel
                                when {
                                    prevBars != null && prevFuel != null ->
                                        preferencesManager.saveBarAutonomyLastSelection(prevBars, prevFuel)
                                    prevBars != null -> {
                                        preferencesManager.clearBarAutonomyLastSelection()
                                        preferencesManager.saveBarAutonomyLastSelection(prevBars, "")
                                    }
                                    prevFuel != null ->
                                        preferencesManager.saveBarAutonomyLastFuelOnly(prevFuel)
                                    else ->
                                        preferencesManager.clearBarAutonomyLastSelection()
                                }
                            }
                        }
                        barError
                    }
                }

                if (barRestoreFailure != null) {
                    throw IllegalStateException(
                        "Falha ao restaurar ou validar a calibração das 9 barras no DataStore: ${barRestoreFailure.message}",
                        barRestoreFailure
                    )
                }

                // Importação/restauração NUNCA falsifica KEY_LAST_PORTABLE_EXPORT_TS;
                // apenas alinha a linha de base de monitoramento pós-reset do adx_tx_log e do rastreador local.
                val postRestoreLocalSeq = preferencesManager.getCurrentLocalBackupChangeSeqSync()
                preferencesManager.recordRestoreBaseline(
                    restoreTimestamp = System.currentTimeMillis(),
                    adxChangeSeq = 0L,
                    localChangeSeq = postRestoreLocalSeq
                )
                } // Room só confirma depois que todas as preferências forem gravadas.

                Result.success(Unit)
            } catch (restoreError: Exception) {
                val preferenceRollbackError = runCatching {
                    preferencesManager.restoreRestorePreferencesSnapshot(previousPreferencesSnapshot)
                }.exceptionOrNull()
                if (preferenceRollbackError != null) {
                    throw IllegalStateException(
                        "A restauração falhou e também não foi possível reverter as preferências anteriores. " +
                            "Mantenha o aplicativo instalado e procure suporte antes de tentar novamente.",
                        restoreError
                    ).also { it.addSuppressed(preferenceRollbackError) }
                }
                throw restoreError
            } finally {
                endRestoreOperation()
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun resolveRestoredSyncMetadata(
        item: JSONObject,
        entityType: String,
        localId: Long,
        index: Int,
        supportsLegacyDeterministicV5: Boolean,
        usedUuids: MutableSet<String>
    ): Pair<String, String> {
        val rawUuid = if (item.has("syncUuid") && !item.isNull("syncUuid")) {
            item.optString("syncUuid", "").trim()
        } else ""
        val rawStrategy = if (item.has("syncUuidStrategy") && !item.isNull("syncUuidStrategy")) {
            item.optString("syncUuidStrategy", "").trim()
        } else ""

        if (rawUuid.isNotEmpty() && SyncUuidGenerator.isValidUuid(rawUuid)) {
            val normalizedKey = rawUuid.lowercase(Locale.US)
            if (normalizedKey !in usedUuids) {
                usedUuids.add(normalizedKey)
                val resolvedStrategy = if (rawStrategy.isNotEmpty() && SyncUuidStrategy.isValid(rawStrategy)) {
                    SyncUuidStrategy.normalize(rawStrategy)
                } else {
                    SyncUuidStrategy.HISTORICAL_UNVERIFIED_ORIGIN
                }
                return rawUuid to resolvedStrategy
            }
        }

        if (supportsLegacyDeterministicV5 && rawUuid.isEmpty()) {
            val v5Candidate = if (localId > 0L) {
                SyncUuidGenerator.deterministicUuidV5(entityType = entityType, localId = localId)
            } else {
                SyncUuidGenerator.deterministicUuidV5(
                    entityType = entityType,
                    localId = index.toLong() + 1L,
                    extraOrigin = "legacy_zero_id_idx_$index"
                )
            }
            val key = v5Candidate.lowercase(Locale.US)
            if (key !in usedUuids) {
                usedUuids.add(key)
                return v5Candidate to SyncUuidStrategy.LEGACY_DETERMINISTIC_V5
            }
        }

        val generatedV4 = SyncUuidGenerator.generateUniqueUuidV4(usedUuids)
        return generatedV4 to SyncUuidStrategy.MIGRATION_ASSIGNED_V4
    }

    suspend fun getLocalBackups(): List<File> = withContext(Dispatchers.IO) {
        backupDir.listFiles { file ->
            file.isFile &&
                !file.name.startsWith(".") &&
                file.extension.equals("json", ignoreCase = true) &&
                !file.name.endsWith(".tmp", ignoreCase = true)
        }
            ?.sortedByDescending { it.lastModified() }
            ?: emptyList()
    }
}
