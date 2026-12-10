package com.example.adx

import com.example.backup.BackupManager
import com.example.database.ExpenseScope
import com.example.database.SyncUuidGenerator
import com.example.database.SyncUuidStrategy
import com.example.database.TollAssociationStatus
import com.example.database.TollDedupKeyGenerator
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

/**
 * Representação intermediária validada e convertida (em memória) de um backup `PORTABLE_SAF` v9/v10,
 * preservando IDs locais de origem para resolução de chaves estrangeiras antes da gravação no Room v12.
 *
 * O arquivo JSON original nunca é modificado nem sobrescrito.
 */
data class ParsedHistoricalItem<T>(
    val sourceLocalId: Long,
    val sourceVehicleId: Long,
    val sourceIndex: Int,
    val rawSyncUuid: String?,
    val rawSyncUuidStrategy: String?,
    val entity: T,
    val refBatchId: Long? = null,
    val refTripId: Long? = null,
    val refTollEntryId: Long? = null,
    val refLinkedMaintenanceId: Long? = null,
    val refPlanId: Long? = null,
    val refRevenueId: Long? = null
)

data class HistoricalVehicleData(
    val sourceLocalId: Long,
    val brand: String,
    val model: String,
    val year: Int,
    val plate: String,
    val vin: String,
    val fuelType: String,
    val tankCapacityLiters: Double,
    val initialOdometer: Double,
    val currentOdometer: Double,
    val notes: String,
    val createdAt: Long,
    val updatedAt: Long,
    val rawSyncUuid: String?,
    val rawSyncUuidStrategy: String?,
    val deletedAt: Long?
)

data class HistoricalFuelData(
    val timestamp: Long,
    val odometer: Double,
    val liters: Double,
    val pricePerLiter: Double,
    val totalPrice: Double,
    val fuelType: String,
    val gasStation: String,
    val isFullTank: Boolean,
    val notes: String,
    val expenseScope: String,
    val updatedAt: Long,
    val deletedAt: Long?
)

data class HistoricalFinancialData(
    val timestamp: Long,
    val category: String,
    val description: String,
    val amount: Double,
    val isPaid: Boolean,
    val dueDate: Long?,
    val notes: String,
    val linkedMaintenanceId: Long?,
    val expenseScope: String,
    val updatedAt: Long,
    val deletedAt: Long?
)

data class HistoricalMaintenanceData(
    val timestamp: Long,
    val odometer: Double,
    val title: String,
    val serviceType: String,
    val workshop: String,
    val cost: Double,
    val nextDueKm: Double?,
    val nextDueDate: Long?,
    val isCompleted: Boolean,
    val notes: String,
    val planId: Long?,
    val planItemKey: String?,
    val isCorrective: Boolean,
    val expenseScope: String,
    val updatedAt: Long,
    val deletedAt: Long?
)

data class HistoricalMaintenancePlanData(
    val itemKey: String,
    val name: String,
    val isCustom: Boolean,
    val criterion: String,
    val intervalKm: Double?,
    val intervalDays: Int?,
    val warningKmBefore: Double?,
    val warningDaysBefore: Int?,
    val lastMaintenanceDate: Long?,
    val lastMaintenanceKm: Double?,
    val nextDueDate: Long?,
    val nextDueKm: Double?,
    val lastPaidValue: Double?,
    val notes: String,
    val lastNotifiedAlertKey: String?,
    val createdAt: Long,
    val updatedAt: Long,
    val deletedAt: Long?
)

data class HistoricalTripData(
    val startTimestamp: Long,
    val endTimestamp: Long?,
    val origin: String,
    val destination: String,
    val startOdometer: Double,
    val endOdometer: Double?,
    val purpose: String,
    val ratePerKm: Double,
    val tollCostLegacy: Double,
    val isResidence: Boolean,
    val notes: String,
    val createdAt: Long,
    val updatedAt: Long,
    val deletedAt: Long?,
    val gpsDistanceKm: Double? = null,
    val gpsMaxSpeedKmh: Double? = null,
    val gpsMovingTimeMs: Long? = null,
    val gpsStoppedTimeMs: Long? = null,
    val odometerRecoveredDistanceKm: Double? = null,
    val gpsLastFixTimestampMs: Long? = null,
    val gpsLossDetectedAtMs: Long? = null,
    val hasUnmeasuredGpsGap: Boolean? = null,
    val distanceSource: String? = null,
    val fuelReferenceKmL: Double? = null,
    val autonomyStartKm: Double? = null,
    val autonomyEndKm: Double? = null,
    val estimatedDrivingFuelLiters: Double? = null,
    val idleTimeMs: Long? = null,
    val estimatedIdleFuelLiters: Double? = null,
    val estimatedTotalFuelLiters: Double? = null,
    val fuelTypeAtStart: String? = null,
    val fuelEstimateMethod: String? = null
)

data class HistoricalTollBatchData(
    val batchCode: String,
    val sourceFileName: String,
    val sourceFileSha256: String,
    val storedPdfPath: String,
    val weekStartMs: Long,
    val weekEndMs: Long,
    val weekLabel: String,
    val pageCount: Int,
    val importedAt: Long,
    val notes: String,
    val reportedTotalAmount: Double?,
    val reportedTotalLabel: String?,
    val unparsedLinesCount: Int,
    val duplicateWarningsCount: Int,
    val importIssueNotes: String,
    val updatedAt: Long,
    val deletedAt: Long?
)

data class HistoricalTollEntryData(
    val batchId: Long?,
    val batchCode: String,
    val sourcePdfName: String,
    val passageTimestamp: Long,
    val dateText: String,
    val timeText: String,
    val concessionaire: String,
    val highway: String,
    val municipality: String,
    val amount: Double,
    val isPaid: Boolean,
    val isReimbursable: Boolean,
    val isReimbursed: Boolean,
    val reimbursedAt: Long?,
    val tripId: Long?,
    val createdAt: Long,
    val updatedAt: Long,
    val plaza: String,
    val paymentMethod: String,
    val entryOrigin: String,
    val rawDedupKey: String,
    val rawAssociationStatus: String?,
    val deletedAt: Long?
)

data class HistoricalTollHistoryData(
    val batchId: Long?,
    val tollEntryId: Long,
    val batchCode: String,
    val sourcePdfName: String,
    val passageDateText: String,
    val passageTimeText: String,
    val concessionaire: String,
    val amount: Double,
    val previousReimbursed: Boolean,
    val newReimbursed: Boolean,
    val operationType: String,
    val changedAt: Long,
    val updatedAt: Long,
    val deletedAt: Long?
)

data class HistoricalRevenueData(
    val category: String,
    val description: String,
    val totalAmount: Double,
    val receivedAmount: Double,
    val status: String,
    val referenceDate: Long,
    val payer: String,
    val notes: String,
    val tripId: Long?,
    val createdAt: Long,
    val updatedAt: Long,
    val requestedAt: Long?,
    val requestedAmount: Double?,
    val requestBatchCode: String?,
    val deletedAt: Long?
)

data class HistoricalRevenuePaymentData(
    val revenueId: Long,
    val amount: Double,
    val paymentDate: Long,
    val notes: String,
    val createdAt: Long,
    val updatedAt: Long,
    val deletedAt: Long?
)

data class HistoricalKmRateConfigData(
    val ratePerKm: Double,
    val effectiveFrom: Long,
    val effectiveTo: Long?,
    val notes: String,
    val createdAt: Long,
    val updatedAt: Long,
    val deletedAt: Long?
)

data class HistoricalMeasurementData(
    val timestamp: Long,
    val odometer: Double,
    val measurementType: String,
    val componentId: String,
    val value: Double,
    val unit: String,
    val status: String,
    val notes: String
)

data class HistoricalAlertData(
    val alertKey: String,
    val category: String,
    val severity: String,
    val title: String,
    val description: String,
    val recommendation: String,
    val isResolved: Boolean,
    val createdAt: Long,
    val resolvedAt: Long?,
    val lastNotifiedAt: Long?
)

data class HistoricalPreferencesData(
    val homeAddress: String,
    val closedDays: Set<String>,
    val manualTollIds: Set<Long>,
    val telemetryLimitsJson: JSONObject?
)

data class ConvertedHistoricalBackupBundle(
    val sourceSchemaVersion: Int,
    val sourceRoomVersion: Int?,
    val sourceBackupType: String,
    val sourceTimestamp: Long,
    val integrityVerified: Boolean,
    val rawSha256: String,
    val vehicle: HistoricalVehicleData,
    val fuelEntries: List<ParsedHistoricalItem<HistoricalFuelData>>,
    val financialEntries: List<ParsedHistoricalItem<HistoricalFinancialData>>,
    val maintenanceEntries: List<ParsedHistoricalItem<HistoricalMaintenanceData>>,
    val maintenancePlans: List<ParsedHistoricalItem<HistoricalMaintenancePlanData>>,
    val tripEntries: List<ParsedHistoricalItem<HistoricalTripData>>,
    val tollBatches: List<ParsedHistoricalItem<HistoricalTollBatchData>>,
    val tollEntries: List<ParsedHistoricalItem<HistoricalTollEntryData>>,
    val tollReimbursementHistory: List<ParsedHistoricalItem<HistoricalTollHistoryData>>,
    val revenueEntries: List<ParsedHistoricalItem<HistoricalRevenueData>>,
    val revenuePayments: List<ParsedHistoricalItem<HistoricalRevenuePaymentData>>,
    val kmRateConfigs: List<ParsedHistoricalItem<HistoricalKmRateConfigData>>,
    val measurementEntries: List<ParsedHistoricalItem<HistoricalMeasurementData>>,
    val alertRecords: List<ParsedHistoricalItem<HistoricalAlertData>>,
    val preferences: HistoricalPreferencesData?,
    val unknownFields: List<String>,
    val warnings: List<String>,
    val validationErrors: List<String>
) {
    val financialCoreRecordCount: Int
        get() = 1 +
            fuelEntries.size +
            financialEntries.size +
            maintenanceEntries.size +
            maintenancePlans.size +
            tripEntries.size +
            tollBatches.size +
            tollEntries.size +
            tollReimbursementHistory.size +
            revenueEntries.size +
            revenuePayments.size +
            kmRateConfigs.size

    val totalReadRecordCount: Int
        get() = financialCoreRecordCount + measurementEntries.size + alertRecords.size

    val excludedLocalCount: Int
        get() = measurementEntries.size + alertRecords.size
}

/**
 * Adaptador estrutural e validador de backups históricos `PORTABLE_SAF` schema_version 9 (e 10)
 * para a representação canônica compatível com Room v12 e Transmissor ADX 1.0.
 */
object PortableSafV9ToV10Adapter {

    const val MAX_BACKUP_BYTES = 25 * 1024 * 1024 // 25 MB
    const val MIN_SUPPORTED_SCHEMA_VERSION = 9
    const val MAX_SUPPORTED_SCHEMA_VERSION = BackupManager.CURRENT_SCHEMA_VERSION

    private val KNOWN_BACKUP_TYPES = setOf("PORTABLE_SAF", "MANUAL")

    fun parseAndConvert(rawJson: String): Result<ConvertedHistoricalBackupBundle> {
        if (rawJson.isBlank()) {
            return Result.failure(IllegalArgumentException("Arquivo de backup vazio."))
        }
        val rawBytes = rawJson.toByteArray(Charsets.UTF_8)
        if (rawBytes.size > MAX_BACKUP_BYTES) {
            return Result.failure(
                IllegalArgumentException("Arquivo excede o limite seguro de ${MAX_BACKUP_BYTES / (1024 * 1024)} MB.")
            )
        }
        val rawSha256 = AdxCryptoManager.sha256Hex(rawBytes)

        val root = try {
            JSONObject(rawJson)
        } catch (e: Exception) {
            return Result.failure(IllegalArgumentException("JSON inválido ou corrompido: ${e.message}"))
        }

        val appName = root.optString("app", "").trim()
        if (!appName.equals(BackupManager.APP_NAME, ignoreCase = true)) {
            return Result.failure(
                IllegalArgumentException("Arquivo não pertence ao AUTOVEX 2.0 (app='$appName').")
            )
        }

        val version = root.optInt("schema_version", -1)
        if (version !in MIN_SUPPORTED_SCHEMA_VERSION..MAX_SUPPORTED_SCHEMA_VERSION) {
            return Result.failure(
                IllegalArgumentException(
                    "Versão de backup '$version' não suportada para importação histórica ADX (suportadas: v9–v10)."
                )
            )
        }

        val backupType = root.optString("backup_type", "PORTABLE_SAF").trim().uppercase(Locale.US)
        if (backupType !in KNOWN_BACKUP_TYPES) {
            return Result.failure(
                IllegalArgumentException("Tipo de backup não reconhecido para conversão histórica: '$backupType'.")
            )
        }

        val unknownFields = collectUnknownTopLevelFields(root).toMutableList()
        val warnings = mutableListOf<String>()
        val validationErrors = mutableListOf<String>()

        if (backupType != "PORTABLE_SAF") {
            warnings.add("backup_type='$backupType' tratado com o contrato estrutural PORTABLE_SAF v$version.")
        }

        // Valida record_counts se presente (obrigatório em v10; verificado sempre que presente em v9)
        val recordCountsObj = root.optJSONObject("record_counts")
        if (version >= 10 && recordCountsObj == null) {
            return Result.failure(IllegalArgumentException("Backup v$version inválido: bloco 'record_counts' ausente."))
        }
        if (recordCountsObj != null) {
            val sectionSizes = mapOf(
                "vehicles" to 1,
                "fuel_entries" to (root.optJSONArray("fuel_entries")?.length() ?: 0),
                "measurement_entries" to (root.optJSONArray("measurement_entries")?.length() ?: 0),
                "financial_entries" to (root.optJSONArray("financial_entries")?.length() ?: 0),
                "maintenance_entries" to (root.optJSONArray("maintenance_entries")?.length() ?: 0),
                "maintenance_plans" to (root.optJSONArray("maintenance_plans")?.length() ?: 0),
                "trip_entries" to (root.optJSONArray("trip_entries")?.length() ?: 0),
                "alert_records" to (root.optJSONArray("alert_records")?.length() ?: 0),
                "toll_import_batches" to (root.optJSONArray("toll_import_batches")?.length() ?: 0),
                "toll_entries" to (root.optJSONArray("toll_entries")?.length() ?: 0),
                "toll_reimbursement_history" to (root.optJSONArray("toll_reimbursement_history")?.length() ?: 0),
                "revenue_entries" to (root.optJSONArray("revenue_entries")?.length() ?: 0),
                "revenue_payments" to (root.optJSONArray("revenue_payments")?.length() ?: 0),
                "km_rate_configs" to (root.optJSONArray("km_rate_configs")?.length() ?: 0)
            )
            sectionSizes.forEach { (section, actual) ->
                if (recordCountsObj.has(section) && !recordCountsObj.isNull(section)) {
                    val declared = recordCountsObj.optInt(section, -1)
                    if (declared != actual) {
                        return Result.failure(
                            IllegalArgumentException(
                                "Contagem divergente em '$section': declarado=$declared, encontrado=$actual."
                            )
                        )
                    }
                }
            }
        }

        // Valida SHA-256 canônico quando presente (obrigatório v10+, opcional v9)
        var integrityVerified = false
        val hasSha = root.has("integrity_sha256") && !root.isNull("integrity_sha256")
        if (version >= 10 || hasSha) {
            val declaredSha = root.optString("integrity_sha256", "").trim().lowercase(Locale.US)
            if (declaredSha.length != 64 || !declaredSha.all { it in '0'..'9' || it in 'a'..'f' }) {
                return Result.failure(
                    IllegalArgumentException("Backup v$version inválido: 'integrity_sha256' ausente ou malformado.")
                )
            }
            val computed = BackupManager.computePayloadIntegritySha256(root)
            if (!declaredSha.equals(computed, ignoreCase = true)) {
                return Result.failure(
                    IllegalArgumentException(
                        "Falha de integridade SHA-256 no backup: declarado=$declaredSha, calculado=$computed."
                    )
                )
            }
            integrityVerified = true
        } else {
            warnings.add("Backup schema_version=9 sem campo 'integrity_sha256'; validação estrutural e relacional aplicada.")
        }

        val vehicleObj = root.optJSONObject("vehicle")
            ?: return Result.failure(IllegalArgumentException("Objeto obrigatório 'vehicle' ausente no backup."))
        val fallbackNow = root.optLong("timestamp", System.currentTimeMillis()).takeIf { it > 0L }
            ?: System.currentTimeMillis()
        val roomVersion = if (root.has("room_db_version") && !root.isNull("room_db_version")) {
            root.optInt("room_db_version")
        } else null

        val vehicleData = parseVehicle(vehicleObj, fallbackNow, validationErrors, unknownFields)
            ?: return Result.failure(IllegalArgumentException(validationErrors.firstOrNull() ?: "Veículo inválido no backup."))

        val fuelList = parseFuelEntries(root.optJSONArray("fuel_entries"), vehicleData.sourceLocalId, fallbackNow, validationErrors, unknownFields)
        val financialList = parseFinancialEntries(root.optJSONArray("financial_entries"), vehicleData.sourceLocalId, fallbackNow, validationErrors, unknownFields)
        val maintenanceList = parseMaintenanceEntries(root.optJSONArray("maintenance_entries"), vehicleData.sourceLocalId, fallbackNow, validationErrors, unknownFields)
        val planList = parseMaintenancePlans(root.optJSONArray("maintenance_plans"), vehicleData.sourceLocalId, fallbackNow, validationErrors, unknownFields)
        val tripList = parseTripEntries(root.optJSONArray("trip_entries"), vehicleData.sourceLocalId, fallbackNow, validationErrors, unknownFields)
        val tollBatchList = parseTollBatches(root.optJSONArray("toll_import_batches"), vehicleData.sourceLocalId, fallbackNow, validationErrors, unknownFields)
        val tollEntryList = parseTollEntries(root.optJSONArray("toll_entries"), vehicleData.sourceLocalId, fallbackNow, validationErrors, unknownFields)
        val tollHistoryList = parseTollHistory(root.optJSONArray("toll_reimbursement_history"), vehicleData.sourceLocalId, fallbackNow, validationErrors, unknownFields)
        val revenueList = parseRevenueEntries(root.optJSONArray("revenue_entries"), vehicleData.sourceLocalId, fallbackNow, validationErrors, unknownFields)
        val revenuePaymentList = parseRevenuePayments(root.optJSONArray("revenue_payments"), vehicleData.sourceLocalId, fallbackNow, validationErrors, unknownFields)
        val kmRateList = parseKmRateConfigs(root.optJSONArray("km_rate_configs"), vehicleData.sourceLocalId, fallbackNow, validationErrors, unknownFields)
        val measurementList = parseMeasurements(root.optJSONArray("measurement_entries"), vehicleData.sourceLocalId, fallbackNow, validationErrors)
        val alertList = parseAlerts(root.optJSONArray("alert_records"), vehicleData.sourceLocalId, fallbackNow, validationErrors)
        val prefs = parsePreferences(root)

        val bundle = ConvertedHistoricalBackupBundle(
            sourceSchemaVersion = version,
            sourceRoomVersion = roomVersion,
            sourceBackupType = backupType,
            sourceTimestamp = fallbackNow,
            integrityVerified = integrityVerified,
            rawSha256 = rawSha256,
            vehicle = vehicleData,
            fuelEntries = fuelList,
            financialEntries = financialList,
            maintenanceEntries = maintenanceList,
            maintenancePlans = planList,
            tripEntries = tripList,
            tollBatches = tollBatchList,
            tollEntries = tollEntryList,
            tollReimbursementHistory = tollHistoryList,
            revenueEntries = revenueList,
            revenuePayments = revenuePaymentList,
            kmRateConfigs = kmRateList,
            measurementEntries = measurementList,
            alertRecords = alertList,
            preferences = prefs,
            unknownFields = unknownFields.distinct().sorted(),
            warnings = warnings,
            validationErrors = validationErrors
        )

        validateInternalIntegrity(bundle, warnings, validationErrors)

        return Result.success(
            bundle.copy(
                warnings = warnings.distinct(),
                validationErrors = validationErrors.distinct()
            )
        )
    }

    private fun parseVehicle(
        obj: JSONObject,
        fallbackNow: Long,
        errors: MutableList<String>,
        unknownFields: MutableList<String>
    ): HistoricalVehicleData? {
        recordUnknownEntityFields("vehicle", obj, KNOWN_VEHICLE_KEYS, unknownFields)
        val id = obj.optLong("id", 1L).takeIf { it > 0L } ?: 1L
        val tank = readFiniteDouble(obj, "tankCapacityLiters", 50.0, "vehicle", id, errors)
        if (tank <= 0.0) {
            errors.add("Veículo: 'tankCapacityLiters' deve ser maior que zero (encontrado=$tank).")
            return null
        }
        val initialOdo = readNonNegativeDouble(obj, "initialOdometer", 0.0, "vehicle", id, errors)
        val currentOdo = readNonNegativeDouble(obj, "currentOdometer", initialOdo, "vehicle", id, errors)
        val rawUuid = readOptionalUuid(obj, "vehicle", id, errors)
        val rawStrategy = obj.optOptionalString("syncUuidStrategy")
        return HistoricalVehicleData(
            sourceLocalId = id,
            brand = obj.optString("brand", "AUTOVEX").trim().ifEmpty { "AUTOVEX" },
            model = obj.optString("model", "Veículo").trim().ifEmpty { "Veículo" },
            year = obj.optInt("year", 2026),
            plate = obj.optString("plate", "").trim(),
            vin = obj.optString("vin", "").trim(),
            fuelType = obj.optString("fuelType", "FLEX").trim().ifEmpty { "FLEX" },
            tankCapacityLiters = tank,
            initialOdometer = initialOdo,
            currentOdometer = maxOf(initialOdo, currentOdo),
            notes = obj.optString("notes", ""),
            createdAt = obj.optLong("createdAt", fallbackNow),
            updatedAt = obj.optLong("updatedAt", fallbackNow),
            rawSyncUuid = rawUuid,
            rawSyncUuidStrategy = rawStrategy,
            deletedAt = obj.optNullableLong("deletedAt")
        )
    }

    private fun parseFuelEntries(
        arr: JSONArray?,
        defaultVehicleId: Long,
        fallbackNow: Long,
        errors: MutableList<String>,
        unknownFields: MutableList<String>
    ): List<ParsedHistoricalItem<HistoricalFuelData>> {
        if (arr == null) return emptyList()
        val result = ArrayList<ParsedHistoricalItem<HistoricalFuelData>>(arr.length())
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            recordUnknownEntityFields("fuel_entries", obj, KNOWN_FUEL_KEYS, unknownFields)
            val id = obj.optLong("id", 0L)
            val ts = obj.optLong("timestamp", fallbackNow)
            val odo = readNonNegativeDouble(obj, "odometer", 0.0, "fuel_entries", id, errors)
            val liters = readNonNegativeDouble(obj, "liters", 0.0, "fuel_entries", id, errors)
            val ppl = readNonNegativeDouble(obj, "pricePerLiter", 0.0, "fuel_entries", id, errors)
            val total = readNonNegativeDouble(obj, "totalPrice", 0.0, "fuel_entries", id, errors)
            val scope = obj.optOptionalString("expenseScope")?.let { ExpenseScope.normalize(it) } ?: ExpenseScope.PERSONAL
            result.add(
                ParsedHistoricalItem(
                    sourceLocalId = id,
                    sourceVehicleId = obj.optLong("vehicleId", defaultVehicleId),
                    sourceIndex = i,
                    rawSyncUuid = readOptionalUuid(obj, "fuel_entries", id, errors),
                    rawSyncUuidStrategy = obj.optOptionalString("syncUuidStrategy"),
                    entity = HistoricalFuelData(
                        timestamp = ts,
                        odometer = odo,
                        liters = liters,
                        pricePerLiter = ppl,
                        totalPrice = total,
                        fuelType = obj.optString("fuelType", "Etanol"),
                        gasStation = obj.optString("gasStation", ""),
                        isFullTank = obj.optBoolean("isFullTank", true),
                        notes = obj.optString("notes", ""),
                        expenseScope = scope,
                        updatedAt = obj.optNullableLong("updatedAt") ?: ts,
                        deletedAt = obj.optNullableLong("deletedAt")
                    )
                )
            )
        }
        return result
    }

    private fun parseFinancialEntries(
        arr: JSONArray?,
        defaultVehicleId: Long,
        fallbackNow: Long,
        errors: MutableList<String>,
        unknownFields: MutableList<String>
    ): List<ParsedHistoricalItem<HistoricalFinancialData>> {
        if (arr == null) return emptyList()
        val result = ArrayList<ParsedHistoricalItem<HistoricalFinancialData>>(arr.length())
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            recordUnknownEntityFields("financial_entries", obj, KNOWN_FINANCIAL_KEYS, unknownFields)
            val id = obj.optLong("id", 0L)
            val ts = obj.optLong("timestamp", fallbackNow)
            val amount = readNonNegativeDouble(obj, "amount", 0.0, "financial_entries", id, errors)
            val linkedMaintId = obj.optNullableLong("linkedMaintenanceId")?.takeIf { it > 0L }
            val scope = obj.optOptionalString("expenseScope")?.let { ExpenseScope.normalize(it) } ?: ExpenseScope.PERSONAL
            result.add(
                ParsedHistoricalItem(
                    sourceLocalId = id,
                    sourceVehicleId = obj.optLong("vehicleId", defaultVehicleId),
                    sourceIndex = i,
                    rawSyncUuid = readOptionalUuid(obj, "financial_entries", id, errors),
                    rawSyncUuidStrategy = obj.optOptionalString("syncUuidStrategy"),
                    refLinkedMaintenanceId = linkedMaintId,
                    entity = HistoricalFinancialData(
                        timestamp = ts,
                        category = obj.optString("category", "OUTROS"),
                        description = obj.optString("description", ""),
                        amount = amount,
                        isPaid = obj.optBoolean("isPaid", true),
                        dueDate = obj.optNullableLong("dueDate"),
                        notes = obj.optString("notes", ""),
                        linkedMaintenanceId = linkedMaintId,
                        expenseScope = scope,
                        updatedAt = obj.optNullableLong("updatedAt") ?: ts,
                        deletedAt = obj.optNullableLong("deletedAt")
                    )
                )
            )
        }
        return result
    }

    private fun parseMaintenanceEntries(
        arr: JSONArray?,
        defaultVehicleId: Long,
        fallbackNow: Long,
        errors: MutableList<String>,
        unknownFields: MutableList<String>
    ): List<ParsedHistoricalItem<HistoricalMaintenanceData>> {
        if (arr == null) return emptyList()
        val result = ArrayList<ParsedHistoricalItem<HistoricalMaintenanceData>>(arr.length())
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            recordUnknownEntityFields("maintenance_entries", obj, KNOWN_MAINTENANCE_KEYS, unknownFields)
            val id = obj.optLong("id", 0L)
            val ts = obj.optLong("timestamp", fallbackNow)
            val odo = readNonNegativeDouble(obj, "odometer", 0.0, "maintenance_entries", id, errors)
            val cost = readNonNegativeDouble(obj, "cost", 0.0, "maintenance_entries", id, errors)
            val planId = obj.optNullableLong("planId")?.takeIf { it > 0L }
            val scope = obj.optOptionalString("expenseScope")?.let { ExpenseScope.normalize(it) } ?: ExpenseScope.PERSONAL
            result.add(
                ParsedHistoricalItem(
                    sourceLocalId = id,
                    sourceVehicleId = obj.optLong("vehicleId", defaultVehicleId),
                    sourceIndex = i,
                    rawSyncUuid = readOptionalUuid(obj, "maintenance_entries", id, errors),
                    rawSyncUuidStrategy = obj.optOptionalString("syncUuidStrategy"),
                    refPlanId = planId,
                    entity = HistoricalMaintenanceData(
                        timestamp = ts,
                        odometer = odo,
                        title = obj.optString("title", "Manutenção"),
                        serviceType = obj.optString("serviceType", "PREVENTIVA"),
                        workshop = obj.optString("workshop", ""),
                        cost = cost,
                        nextDueKm = obj.optNullableDouble("nextDueKm"),
                        nextDueDate = obj.optNullableLong("nextDueDate"),
                        isCompleted = obj.optBoolean("isCompleted", true),
                        notes = obj.optString("notes", ""),
                        planId = planId,
                        planItemKey = obj.optOptionalString("planItemKey"),
                        isCorrective = obj.optBoolean("isCorrective", false),
                        expenseScope = scope,
                        updatedAt = obj.optNullableLong("updatedAt") ?: ts,
                        deletedAt = obj.optNullableLong("deletedAt")
                    )
                )
            )
        }
        return result
    }

    private fun parseMaintenancePlans(
        arr: JSONArray?,
        defaultVehicleId: Long,
        fallbackNow: Long,
        errors: MutableList<String>,
        unknownFields: MutableList<String>
    ): List<ParsedHistoricalItem<HistoricalMaintenancePlanData>> {
        if (arr == null) return emptyList()
        val result = ArrayList<ParsedHistoricalItem<HistoricalMaintenancePlanData>>(arr.length())
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            recordUnknownEntityFields("maintenance_plans", obj, KNOWN_PLAN_KEYS, unknownFields)
            val id = obj.optLong("id", 0L)
            val itemKey = obj.optString("itemKey", "").trim()
            if (itemKey.isEmpty()) {
                errors.add("maintenance_plans[$i] sem 'itemKey' obrigatório.")
            }
            val created = obj.optLong("createdAt", fallbackNow)
            result.add(
                ParsedHistoricalItem(
                    sourceLocalId = id,
                    sourceVehicleId = obj.optLong("vehicleId", defaultVehicleId),
                    sourceIndex = i,
                    rawSyncUuid = readOptionalUuid(obj, "maintenance_plans", id, errors),
                    rawSyncUuidStrategy = obj.optOptionalString("syncUuidStrategy"),
                    entity = HistoricalMaintenancePlanData(
                        itemKey = itemKey.ifEmpty { "CUSTOM_${i + 1}" },
                        name = obj.optString("name", "Serviço Preventivo"),
                        isCustom = obj.optBoolean("isCustom", false),
                        criterion = obj.optString("criterion", "NONE"),
                        intervalKm = obj.optNullableDouble("intervalKm"),
                        intervalDays = obj.optNullableInt("intervalDays"),
                        warningKmBefore = obj.optNullableDouble("warningKmBefore"),
                        warningDaysBefore = obj.optNullableInt("warningDaysBefore"),
                        lastMaintenanceDate = obj.optNullableLong("lastMaintenanceDate"),
                        lastMaintenanceKm = obj.optNullableDouble("lastMaintenanceKm"),
                        nextDueDate = obj.optNullableLong("nextDueDate"),
                        nextDueKm = obj.optNullableDouble("nextDueKm"),
                        lastPaidValue = obj.optNullableDouble("lastPaidValue"),
                        notes = obj.optString("notes", ""),
                        lastNotifiedAlertKey = obj.optOptionalString("lastNotifiedAlertKey"),
                        createdAt = created,
                        updatedAt = obj.optLong("updatedAt", created),
                        deletedAt = obj.optNullableLong("deletedAt")
                    )
                )
            )
        }
        return result
    }

    private fun parseTripEntries(
        arr: JSONArray?,
        defaultVehicleId: Long,
        fallbackNow: Long,
        errors: MutableList<String>,
        unknownFields: MutableList<String>
    ): List<ParsedHistoricalItem<HistoricalTripData>> {
        if (arr == null) return emptyList()
        val result = ArrayList<ParsedHistoricalItem<HistoricalTripData>>(arr.length())
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            recordUnknownEntityFields("trip_entries", obj, KNOWN_TRIP_KEYS, unknownFields)
            val id = obj.optLong("id", 0L)
            val startTs = obj.optLong("startTimestamp", fallbackNow)
            val endTs = obj.optNullableLong("endTimestamp")
            val startOdo = readNonNegativeDouble(obj, "startOdometer", 0.0, "trip_entries", id, errors)
            val endOdo = obj.optNullableDouble("endOdometer")
            if (endOdo != null && (!endOdo.isFinite() || endOdo < startOdo)) {
                errors.add("trip_entries(id=$id): 'endOdometer' ($endOdo) menor que 'startOdometer' ($startOdo) ou inválido.")
            }
            val rate = readNonNegativeDouble(obj, "ratePerKm", 0.99, "trip_entries", id, errors)
            val tollCost = readNonNegativeDouble(obj, "tollCost", 0.0, "trip_entries", id, errors)
            result.add(
                ParsedHistoricalItem(
                    sourceLocalId = id,
                    sourceVehicleId = obj.optLong("vehicleId", defaultVehicleId),
                    sourceIndex = i,
                    rawSyncUuid = readOptionalUuid(obj, "trip_entries", id, errors),
                    rawSyncUuidStrategy = obj.optOptionalString("syncUuidStrategy"),
                    entity = HistoricalTripData(
                        startTimestamp = startTs,
                        endTimestamp = endTs,
                        origin = obj.optString("origin", ""),
                        destination = obj.optString("destination", ""),
                        startOdometer = startOdo,
                        endOdometer = endOdo,
                        purpose = obj.optString("purpose", "TRABALHO").trim().ifEmpty { "TRABALHO" },
                        ratePerKm = rate,
                        tollCostLegacy = tollCost,
                        isResidence = obj.optBoolean("isResidence", false),
                        notes = obj.optString("notes", ""),
                        createdAt = obj.optNullableLong("createdAt") ?: startTs,
                        updatedAt = obj.optNullableLong("updatedAt") ?: (endTs ?: startTs),
                        deletedAt = obj.optNullableLong("deletedAt"),
                        gpsDistanceKm = obj.optNullableDouble("gpsDistanceKm")?.takeIf { it.isFinite() && it >= 0.0 },
                        gpsMaxSpeedKmh = obj.optNullableDouble("gpsMaxSpeedKmh")?.takeIf { it.isFinite() && it in 0.0..260.0 },
                        gpsMovingTimeMs = obj.optNullableLong("gpsMovingTimeMs")?.coerceAtLeast(0L),
                        gpsStoppedTimeMs = obj.optNullableLong("gpsStoppedTimeMs")?.coerceAtLeast(0L),
                        odometerRecoveredDistanceKm = obj.optNullableDouble("odometerRecoveredDistanceKm")?.takeIf { it.isFinite() && it >= 0.0 },
                        gpsLastFixTimestampMs = obj.optNullableLong("gpsLastFixTimestampMs"),
                        gpsLossDetectedAtMs = obj.optNullableLong("gpsLossDetectedAtMs"),
                        hasUnmeasuredGpsGap = if (obj.has("hasUnmeasuredGpsGap") && !obj.isNull("hasUnmeasuredGpsGap")) obj.optBoolean("hasUnmeasuredGpsGap") else null,
                        distanceSource = obj.optOptionalString("distanceSource"),
                        fuelReferenceKmL = obj.optNullableDouble("fuelReferenceKmL")?.takeIf { it.isFinite() && it > 0.0 },
                        autonomyStartKm = obj.optNullableDouble("autonomyStartKm")?.takeIf { it.isFinite() && it >= 0.0 },
                        autonomyEndKm = obj.optNullableDouble("autonomyEndKm")?.takeIf { it.isFinite() && it >= 0.0 },
                        estimatedDrivingFuelLiters = obj.optNullableDouble("estimatedDrivingFuelLiters")?.takeIf { it.isFinite() && it >= 0.0 },
                        idleTimeMs = obj.optNullableLong("idleTimeMs")?.coerceAtLeast(0L),
                        estimatedIdleFuelLiters = obj.optNullableDouble("estimatedIdleFuelLiters")?.takeIf { it.isFinite() && it >= 0.0 },
                        estimatedTotalFuelLiters = obj.optNullableDouble("estimatedTotalFuelLiters")?.takeIf { it.isFinite() && it >= 0.0 },
                        fuelTypeAtStart = obj.optOptionalString("fuelTypeAtStart"),
                        fuelEstimateMethod = obj.optOptionalString("fuelEstimateMethod")
                    )
                )
            )
        }
        return result
    }

    private fun parseTollBatches(
        arr: JSONArray?,
        defaultVehicleId: Long,
        fallbackNow: Long,
        errors: MutableList<String>,
        unknownFields: MutableList<String>
    ): List<ParsedHistoricalItem<HistoricalTollBatchData>> {
        if (arr == null) return emptyList()
        val result = ArrayList<ParsedHistoricalItem<HistoricalTollBatchData>>(arr.length())
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            recordUnknownEntityFields("toll_import_batches", obj, KNOWN_TOLL_BATCH_KEYS, unknownFields)
            val id = obj.optLong("id", 0L)
            val batchCode = obj.optString("batchCode", "").trim()
            if (batchCode.isEmpty()) {
                errors.add("toll_import_batches[$i] (id=$id) sem 'batchCode' obrigatório.")
            }
            val importedAt = obj.optLong("importedAt", fallbackNow)
            result.add(
                ParsedHistoricalItem(
                    sourceLocalId = id,
                    sourceVehicleId = obj.optLong("vehicleId", defaultVehicleId),
                    sourceIndex = i,
                    rawSyncUuid = readOptionalUuid(obj, "toll_import_batches", id, errors),
                    rawSyncUuidStrategy = obj.optOptionalString("syncUuidStrategy"),
                    entity = HistoricalTollBatchData(
                        batchCode = batchCode.ifEmpty { "HIST-LOT-${i + 1}" },
                        sourceFileName = obj.optString("sourceFileName", "extrato_veloe.pdf"),
                        sourceFileSha256 = obj.optString("sourceFileSha256", ""),
                        storedPdfPath = obj.optString("storedPdfPath", ""),
                        weekStartMs = obj.optLong("weekStartMs", importedAt),
                        weekEndMs = obj.optLong("weekEndMs", importedAt),
                        weekLabel = obj.optString("weekLabel", "Lote histórico"),
                        pageCount = obj.optInt("pageCount", 1),
                        importedAt = importedAt,
                        notes = obj.optString("notes", ""),
                        reportedTotalAmount = obj.optNullableDouble("reportedTotalAmount")?.takeIf { it.isFinite() },
                        reportedTotalLabel = obj.optOptionalString("reportedTotalLabel"),
                        unparsedLinesCount = obj.optInt("unparsedLinesCount", 0),
                        duplicateWarningsCount = obj.optInt("duplicateWarningsCount", 0),
                        importIssueNotes = obj.optString("importIssueNotes", ""),
                        updatedAt = obj.optNullableLong("updatedAt") ?: importedAt,
                        deletedAt = obj.optNullableLong("deletedAt")
                    )
                )
            )
        }
        return result
    }

    private fun parseTollEntries(
        arr: JSONArray?,
        defaultVehicleId: Long,
        fallbackNow: Long,
        errors: MutableList<String>,
        unknownFields: MutableList<String>
    ): List<ParsedHistoricalItem<HistoricalTollEntryData>> {
        if (arr == null) return emptyList()
        val result = ArrayList<ParsedHistoricalItem<HistoricalTollEntryData>>(arr.length())
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            recordUnknownEntityFields("toll_entries", obj, KNOWN_TOLL_ENTRY_KEYS, unknownFields)
            val id = obj.optLong("id", 0L)
            val amount = readNonNegativeDouble(obj, "amount", 0.0, "toll_entries", id, errors)
            val batchId = obj.optNullableLong("batchId")?.takeIf { it > 0L }
            val tripId = obj.optNullableLong("tripId")?.takeIf { it > 0L }
            val origin = obj.optString("entryOrigin", "VELOE_IMPORT").ifBlank { "VELOE_IMPORT" }
            val dateText = obj.optString("dateText", "")
            val timeText = obj.optString("timeText", "")
            val concessionaire = obj.optString("concessionaire", "")
            val highway = obj.optString("highway", "")
            val rawDedup = obj.optString("dedupKey", "").trim().ifBlank {
                TollDedupKeyGenerator.buildDedupKey(
                    vehicleId = 1L,
                    entryOrigin = origin,
                    dateText = dateText,
                    timeText = timeText,
                    concessionaire = concessionaire,
                    highway = highway,
                    amount = amount
                )
            }
            result.add(
                ParsedHistoricalItem(
                    sourceLocalId = id,
                    sourceVehicleId = obj.optLong("vehicleId", defaultVehicleId),
                    sourceIndex = i,
                    rawSyncUuid = readOptionalUuid(obj, "toll_entries", id, errors),
                    rawSyncUuidStrategy = obj.optOptionalString("syncUuidStrategy"),
                    refBatchId = batchId,
                    refTripId = tripId,
                    entity = HistoricalTollEntryData(
                        batchId = batchId,
                        batchCode = obj.optString("batchCode", ""),
                        sourcePdfName = obj.optString("sourcePdfName", if (origin == "MANUAL") "" else "extrato_veloe.pdf"),
                        passageTimestamp = obj.optLong("passageTimestamp", fallbackNow),
                        dateText = dateText,
                        timeText = timeText,
                        concessionaire = concessionaire,
                        highway = highway,
                        municipality = obj.optString("municipality", ""),
                        amount = amount,
                        isPaid = obj.optBoolean("isPaid", true),
                        isReimbursable = obj.optBoolean("isReimbursable", true),
                        isReimbursed = obj.optBoolean("isReimbursed", false),
                        reimbursedAt = obj.optNullableLong("reimbursedAt"),
                        tripId = tripId,
                        createdAt = obj.optLong("createdAt", fallbackNow),
                        updatedAt = obj.optLong("updatedAt", fallbackNow),
                        plaza = obj.optString("plaza", ""),
                        paymentMethod = obj.optString("paymentMethod", ""),
                        entryOrigin = origin,
                        rawDedupKey = rawDedup,
                        rawAssociationStatus = obj.optOptionalString("associationStatus"),
                        deletedAt = obj.optNullableLong("deletedAt")
                    )
                )
            )
        }
        return result
    }

    private fun parseTollHistory(
        arr: JSONArray?,
        defaultVehicleId: Long,
        fallbackNow: Long,
        errors: MutableList<String>,
        unknownFields: MutableList<String>
    ): List<ParsedHistoricalItem<HistoricalTollHistoryData>> {
        if (arr == null) return emptyList()
        val result = ArrayList<ParsedHistoricalItem<HistoricalTollHistoryData>>(arr.length())
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            recordUnknownEntityFields("toll_reimbursement_history", obj, KNOWN_TOLL_HISTORY_KEYS, unknownFields)
            val id = obj.optLong("id", 0L)
            val batchId = obj.optNullableLong("batchId")?.takeIf { it > 0L }
            val tollEntryId = obj.optLong("tollEntryId", 0L)
            if (tollEntryId <= 0L) {
                errors.add("toll_reimbursement_history(id=$id) sem 'tollEntryId' válido.")
            }
            val changedAt = obj.optLong("changedAt", fallbackNow)
            val amount = readNonNegativeDouble(obj, "amount", 0.0, "toll_reimbursement_history", id, errors)
            result.add(
                ParsedHistoricalItem(
                    sourceLocalId = id,
                    sourceVehicleId = obj.optLong("vehicleId", defaultVehicleId),
                    sourceIndex = i,
                    rawSyncUuid = readOptionalUuid(obj, "toll_reimbursement_history", id, errors),
                    rawSyncUuidStrategy = obj.optOptionalString("syncUuidStrategy"),
                    refBatchId = batchId,
                    refTollEntryId = tollEntryId,
                    entity = HistoricalTollHistoryData(
                        batchId = batchId,
                        tollEntryId = tollEntryId,
                        batchCode = obj.optString("batchCode", ""),
                        sourcePdfName = obj.optString("sourcePdfName", ""),
                        passageDateText = obj.optString("passageDateText", ""),
                        passageTimeText = obj.optString("passageTimeText", ""),
                        concessionaire = obj.optString("concessionaire", ""),
                        amount = amount,
                        previousReimbursed = obj.optBoolean("previousReimbursed", false),
                        newReimbursed = obj.optBoolean("newReimbursed", false),
                        operationType = obj.optString("operationType", "INDIVIDUAL"),
                        changedAt = changedAt,
                        updatedAt = obj.optNullableLong("updatedAt") ?: changedAt,
                        deletedAt = obj.optNullableLong("deletedAt")
                    )
                )
            )
        }
        return result
    }

    private fun parseRevenueEntries(
        arr: JSONArray?,
        defaultVehicleId: Long,
        fallbackNow: Long,
        errors: MutableList<String>,
        unknownFields: MutableList<String>
    ): List<ParsedHistoricalItem<HistoricalRevenueData>> {
        if (arr == null) return emptyList()
        val result = ArrayList<ParsedHistoricalItem<HistoricalRevenueData>>(arr.length())
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            recordUnknownEntityFields("revenue_entries", obj, KNOWN_REVENUE_KEYS, unknownFields)
            val id = obj.optLong("id", 0L)
            val totalAmount = readNonNegativeDouble(obj, "totalAmount", 0.0, "revenue_entries", id, errors)
            val receivedAmount = readNonNegativeDouble(obj, "receivedAmount", 0.0, "revenue_entries", id, errors)
            val tripId = obj.optNullableLong("tripId")?.takeIf { it > 0L }
            result.add(
                ParsedHistoricalItem(
                    sourceLocalId = id,
                    sourceVehicleId = obj.optLong("vehicleId", defaultVehicleId),
                    sourceIndex = i,
                    rawSyncUuid = readOptionalUuid(obj, "revenue_entries", id, errors),
                    rawSyncUuidStrategy = obj.optOptionalString("syncUuidStrategy"),
                    refTripId = tripId,
                    entity = HistoricalRevenueData(
                        category = obj.optString("category", "KM_REIMBURSEMENT"),
                        description = obj.optString("description", ""),
                        totalAmount = totalAmount,
                        receivedAmount = receivedAmount,
                        status = obj.optString("status", "PENDENTE"),
                        referenceDate = obj.optLong("referenceDate", fallbackNow),
                        payer = obj.optString("payer", ""),
                        notes = obj.optString("notes", ""),
                        tripId = tripId,
                        createdAt = obj.optLong("createdAt", fallbackNow),
                        updatedAt = obj.optLong("updatedAt", fallbackNow),
                        requestedAt = obj.optNullableLong("requestedAt"),
                        requestedAmount = obj.optNullableDouble("requestedAmount")?.takeIf { it.isFinite() },
                        requestBatchCode = obj.optOptionalString("requestBatchCode"),
                        deletedAt = obj.optNullableLong("deletedAt")
                    )
                )
            )
        }
        return result
    }

    private fun parseRevenuePayments(
        arr: JSONArray?,
        defaultVehicleId: Long,
        fallbackNow: Long,
        errors: MutableList<String>,
        unknownFields: MutableList<String>
    ): List<ParsedHistoricalItem<HistoricalRevenuePaymentData>> {
        if (arr == null) return emptyList()
        val result = ArrayList<ParsedHistoricalItem<HistoricalRevenuePaymentData>>(arr.length())
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            recordUnknownEntityFields("revenue_payments", obj, KNOWN_PAYMENT_KEYS, unknownFields)
            val id = obj.optLong("id", 0L)
            val revenueId = obj.optLong("revenueId", 0L)
            if (revenueId <= 0L) {
                errors.add("revenue_payments(id=$id) sem 'revenueId' válido.")
            }
            val payDate = obj.optLong("paymentDate", fallbackNow)
            val amount = readNonNegativeDouble(obj, "amount", 0.0, "revenue_payments", id, errors)
            result.add(
                ParsedHistoricalItem(
                    sourceLocalId = id,
                    sourceVehicleId = defaultVehicleId,
                    sourceIndex = i,
                    rawSyncUuid = readOptionalUuid(obj, "revenue_payments", id, errors),
                    rawSyncUuidStrategy = obj.optOptionalString("syncUuidStrategy"),
                    refRevenueId = revenueId,
                    entity = HistoricalRevenuePaymentData(
                        revenueId = revenueId,
                        amount = amount,
                        paymentDate = payDate,
                        notes = obj.optString("notes", ""),
                        createdAt = obj.optNullableLong("createdAt") ?: payDate,
                        updatedAt = obj.optNullableLong("updatedAt") ?: payDate,
                        deletedAt = obj.optNullableLong("deletedAt")
                    )
                )
            )
        }
        return result
    }

    private fun parseKmRateConfigs(
        arr: JSONArray?,
        defaultVehicleId: Long,
        fallbackNow: Long,
        errors: MutableList<String>,
        unknownFields: MutableList<String>
    ): List<ParsedHistoricalItem<HistoricalKmRateConfigData>> {
        if (arr == null) return emptyList()
        val result = ArrayList<ParsedHistoricalItem<HistoricalKmRateConfigData>>(arr.length())
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            recordUnknownEntityFields("km_rate_configs", obj, KNOWN_KM_RATE_KEYS, unknownFields)
            val id = obj.optLong("id", 0L)
            val rate = readNonNegativeDouble(obj, "ratePerKm", 0.99, "km_rate_configs", id, errors)
            result.add(
                ParsedHistoricalItem(
                    sourceLocalId = id,
                    sourceVehicleId = obj.optLong("vehicleId", defaultVehicleId),
                    sourceIndex = i,
                    rawSyncUuid = readOptionalUuid(obj, "km_rate_configs", id, errors),
                    rawSyncUuidStrategy = obj.optOptionalString("syncUuidStrategy"),
                    entity = HistoricalKmRateConfigData(
                        ratePerKm = rate,
                        effectiveFrom = obj.optLong("effectiveFrom", 0L),
                        effectiveTo = obj.optNullableLong("effectiveTo"),
                        notes = obj.optString("notes", ""),
                        createdAt = obj.optLong("createdAt", fallbackNow),
                        updatedAt = obj.optLong("updatedAt", fallbackNow),
                        deletedAt = obj.optNullableLong("deletedAt")
                    )
                )
            )
        }
        return result
    }

    private fun parseMeasurements(
        arr: JSONArray?,
        defaultVehicleId: Long,
        fallbackNow: Long,
        errors: MutableList<String>
    ): List<ParsedHistoricalItem<HistoricalMeasurementData>> {
        if (arr == null) return emptyList()
        val result = ArrayList<ParsedHistoricalItem<HistoricalMeasurementData>>(arr.length())
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val id = obj.optLong("id", 0L)
            val odo = readNonNegativeDouble(obj, "odometer", 0.0, "measurement_entries", id, errors)
            val value = readFiniteDouble(obj, "value", 0.0, "measurement_entries", id, errors)
            result.add(
                ParsedHistoricalItem(
                    sourceLocalId = id,
                    sourceVehicleId = obj.optLong("vehicleId", defaultVehicleId),
                    sourceIndex = i,
                    rawSyncUuid = null,
                    rawSyncUuidStrategy = null,
                    entity = HistoricalMeasurementData(
                        timestamp = obj.optLong("timestamp", fallbackNow),
                        odometer = odo,
                        measurementType = obj.optString("measurementType", "PRESSÃO PNEUS"),
                        componentId = obj.optString("componentId", "GENERAL"),
                        value = value,
                        unit = obj.optString("unit", "PSI"),
                        status = obj.optString("status", "NORMAL"),
                        notes = obj.optString("notes", "")
                    )
                )
            )
        }
        return result
    }

    private fun parseAlerts(
        arr: JSONArray?,
        defaultVehicleId: Long,
        fallbackNow: Long,
        errors: MutableList<String>
    ): List<ParsedHistoricalItem<HistoricalAlertData>> {
        if (arr == null) return emptyList()
        val result = ArrayList<ParsedHistoricalItem<HistoricalAlertData>>(arr.length())
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val id = obj.optLong("id", 0L)
            val alertKey = obj.optString("alertKey", "").trim()
            if (alertKey.isEmpty()) {
                errors.add("alert_records[$i] (id=$id) sem 'alertKey'.")
            }
            result.add(
                ParsedHistoricalItem(
                    sourceLocalId = id,
                    sourceVehicleId = obj.optLong("vehicleId", defaultVehicleId),
                    sourceIndex = i,
                    rawSyncUuid = null,
                    rawSyncUuidStrategy = null,
                    entity = HistoricalAlertData(
                        alertKey = alertKey.ifEmpty { "HIST_ALERT_${i + 1}" },
                        category = obj.optString("category", "MAINTENANCE"),
                        severity = obj.optString("severity", "ATTENTION"),
                        title = obj.optString("title", "Alerta"),
                        description = obj.optString("description", ""),
                        recommendation = obj.optString("recommendation", ""),
                        isResolved = obj.optBoolean("isResolved", false),
                        createdAt = obj.optLong("createdAt", fallbackNow),
                        resolvedAt = obj.optNullableLong("resolvedAt"),
                        lastNotifiedAt = obj.optNullableLong("lastNotifiedAt")
                    )
                )
            )
        }
        return result
    }

    private fun parsePreferences(root: JSONObject): HistoricalPreferencesData? {
        val prefsObj = root.optJSONObject("preferences")
        val telemetryObj = root.optJSONObject("telemetry_limits")
        if (prefsObj == null && telemetryObj == null) return null

        val closedSet = mutableSetOf<String>()
        prefsObj?.optJSONArray("closed_days")?.let { arr ->
            for (i in 0 until arr.length()) {
                arr.optString(i).trim().takeIf { it.isNotEmpty() }?.let { closedSet.add(it) }
            }
        }
        val manualTolls = mutableSetOf<Long>()
        prefsObj?.optJSONArray("manual_toll_assignments")?.let { arr ->
            for (i in 0 until arr.length()) {
                val id = arr.optLong(i, 0L)
                if (id > 0L) manualTolls.add(id)
            }
        }
        return HistoricalPreferencesData(
            homeAddress = prefsObj?.optString("home_address", "").orEmpty(),
            closedDays = closedSet,
            manualTollIds = manualTolls,
            telemetryLimitsJson = telemetryObj
        )
    }

    private fun validateInternalIntegrity(
        bundle: ConvertedHistoricalBackupBundle,
        warnings: MutableList<String>,
        errors: MutableList<String>
    ) {
        // 1. Unicidade interna de UUIDs quando presentes no JSON
        val seenUuids = mutableSetOf<String>()
        fun checkUuid(section: String, rawUuid: String?) {
            val clean = rawUuid?.trim()?.lowercase(Locale.US) ?: return
            if (!seenUuids.add(clean)) {
                errors.add("syncUuid duplicado dentro do mesmo backup em $section: '$clean'.")
            }
        }
        checkUuid("vehicle", bundle.vehicle.rawSyncUuid)
        bundle.fuelEntries.forEach { checkUuid("fuel_entries", it.rawSyncUuid) }
        bundle.financialEntries.forEach { checkUuid("financial_entries", it.rawSyncUuid) }
        bundle.maintenanceEntries.forEach { checkUuid("maintenance_entries", it.rawSyncUuid) }
        bundle.maintenancePlans.forEach { checkUuid("maintenance_plans", it.rawSyncUuid) }
        bundle.tripEntries.forEach { checkUuid("trip_entries", it.rawSyncUuid) }
        bundle.tollBatches.forEach { checkUuid("toll_import_batches", it.rawSyncUuid) }
        bundle.tollEntries.forEach { checkUuid("toll_entries", it.rawSyncUuid) }
        bundle.tollReimbursementHistory.forEach { checkUuid("toll_reimbursement_history", it.rawSyncUuid) }
        bundle.revenueEntries.forEach { checkUuid("revenue_entries", it.rawSyncUuid) }
        bundle.revenuePayments.forEach { checkUuid("revenue_payments", it.rawSyncUuid) }
        bundle.kmRateConfigs.forEach { checkUuid("km_rate_configs", it.rawSyncUuid) }

        // 2. Índices de IDs de origem para verificação de FKs internas
        val planIds = bundle.maintenancePlans.map { it.sourceLocalId }.filter { it > 0L }.toSet()
        val maintIds = bundle.maintenanceEntries.map { it.sourceLocalId }.filter { it > 0L }.toSet()
        val tripIds = bundle.tripEntries.map { it.sourceLocalId }.filter { it > 0L }.toSet()
        val batchIds = bundle.tollBatches.map { it.sourceLocalId }.filter { it > 0L }.toSet()
        val tollIds = bundle.tollEntries.map { it.sourceLocalId }.filter { it > 0L }.toSet()
        val revIds = bundle.revenueEntries.map { it.sourceLocalId }.filter { it > 0L }.toSet()

        // Unicidade de itemKey / batchCode no backup
        val seenPlanKeys = mutableSetOf<String>()
        bundle.maintenancePlans.forEach {
            if (!seenPlanKeys.add(it.entity.itemKey)) {
                errors.add("maintenance_plans contém itemKey duplicado no backup: '${it.entity.itemKey}'.")
            }
        }
        val seenBatchCodes = mutableSetOf<String>()
        bundle.tollBatches.forEach {
            if (!seenBatchCodes.add(it.entity.batchCode)) {
                errors.add("toll_import_batches contém batchCode duplicado no backup: '${it.entity.batchCode}'.")
            }
        }

        // Verifica referências obrigatórias e relacionais internas
        val linkedMaintSeen = mutableSetOf<Long>()
        bundle.financialEntries.forEach { item ->
            val mId = item.refLinkedMaintenanceId
            if (mId != null) {
                if (mId !in maintIds) {
                    errors.add("financial_entries(id=${item.sourceLocalId}) referencia linkedMaintenanceId=$mId inexistente no backup.")
                } else if (!linkedMaintSeen.add(mId)) {
                    errors.add("financial_entries possui mais de um espelho para linkedMaintenanceId=$mId.")
                }
            }
        }

        bundle.maintenanceEntries.forEach { item ->
            val pId = item.refPlanId
            if (pId != null && pId !in planIds) {
                errors.add("maintenance_entries(id=${item.sourceLocalId}) referencia planId=$pId inexistente no backup.")
            }
        }

        bundle.tollEntries.forEach { item ->
            val bId = item.refBatchId
            if (bId != null && bId !in batchIds) {
                errors.add("toll_entries(id=${item.sourceLocalId}) referencia batchId=$bId inexistente no backup.")
            }
            val tId = item.refTripId
            if (tId != null && tId !in tripIds) {
                errors.add("toll_entries(id=${item.sourceLocalId}) referencia tripId=$tId inexistente no backup.")
            }
        }

        bundle.tollReimbursementHistory.forEach { item ->
            val tId = item.refTollEntryId
            if (tId == null || tId !in tollIds) {
                errors.add("toll_reimbursement_history(id=${item.sourceLocalId}) referencia tollEntryId=$tId inexistente no backup.")
            }
            val bId = item.refBatchId
            if (bId != null && bId !in batchIds) {
                errors.add("toll_reimbursement_history(id=${item.sourceLocalId}) referencia batchId=$bId inexistente no backup.")
            }
        }

        bundle.revenueEntries.forEach { item ->
            val tId = item.refTripId
            if (tId != null && tId !in tripIds) {
                errors.add("revenue_entries(id=${item.sourceLocalId}) referencia tripId=$tId inexistente no backup.")
            }
        }

        bundle.revenuePayments.forEach { item ->
            val rId = item.refRevenueId
            if (rId == null || rId !in revIds) {
                errors.add("revenue_payments(id=${item.sourceLocalId}) referencia revenueId=$rId inexistente no backup.")
            }
        }

        // Avisos informativos de consistência ADX
        val unitemizedReceived = bundle.revenueEntries.count { rev ->
            rev.entity.receivedAmount > 0.001 &&
                bundle.revenuePayments.none { it.refRevenueId == rev.sourceLocalId }
        }
        if (unitemizedReceived > 0) {
            warnings.add(
                "$unitemizedReceived receita(s) possui(em) valor recebido legado sem linhas em revenue_payments; serão exportadas fielmente sem pagamentos sintéticos."
            )
        }
        if (bundle.excludedLocalCount > 0) {
            warnings.add(
                "${bundle.excludedLocalCount} registro(s) local(is) (medições=${bundle.measurementEntries.size}, alertas=${bundle.alertRecords.size}) permanecerão apenas no Room local (fora do escopo ADX 1.0)."
            )
        }
        if (bundle.unknownFields.isNotEmpty()) {
            warnings.add(
                "Campo(s) não reconhecido(s) no JSON: ${bundle.unknownFields.take(6).joinToString(", ")}"
            )
        }
    }

    private fun collectUnknownTopLevelFields(root: JSONObject): List<String> {
        val unknown = mutableListOf<String>()
        val it = root.keys()
        while (it.hasNext()) {
            val k = it.next()
            if (k !in BackupManager.KNOWN_TOP_LEVEL_KEYS) {
                unknown.add(k)
            }
        }
        return unknown
    }

    private fun recordUnknownEntityFields(
        section: String,
        obj: JSONObject,
        knownKeys: Set<String>,
        unknownOut: MutableList<String>
    ) {
        val it = obj.keys()
        while (it.hasNext()) {
            val k = it.next()
            if (k !in knownKeys) {
                unknownOut.add("$section.$k")
            }
        }
    }

    private fun readFiniteDouble(
        obj: JSONObject,
        key: String,
        defaultValue: Double,
        section: String,
        id: Long,
        errors: MutableList<String>
    ): Double {
        if (!obj.has(key) || obj.isNull(key)) return defaultValue
        val raw = obj.opt(key)
        val parsed = when (raw) {
            is Number -> raw.toDouble()
            is String -> raw.toDoubleOrNull()
            else -> null
        }
        if (parsed == null || !parsed.isFinite()) {
            errors.add("$section(id=$id): valor numérico inválido em '$key' ($raw).")
            return defaultValue
        }
        return parsed
    }

    private fun readNonNegativeDouble(
        obj: JSONObject,
        key: String,
        defaultValue: Double,
        section: String,
        id: Long,
        errors: MutableList<String>
    ): Double {
        val v = readFiniteDouble(obj, key, defaultValue, section, id, errors)
        if (v < 0.0) {
            errors.add("$section(id=$id): valor negativo não permitido em '$key' ($v).")
        }
        return v
    }

    private fun readOptionalUuid(
        obj: JSONObject,
        section: String,
        id: Long,
        errors: MutableList<String>
    ): String? {
        val raw = obj.optOptionalString("syncUuid") ?: return null
        if (!SyncUuidGenerator.isValidUuid(raw)) {
            errors.add("$section(id=$id): 'syncUuid' inválido ('$raw').")
            return null
        }
        return raw.lowercase(Locale.US)
    }

    private fun JSONObject.optOptionalString(key: String): String? {
        if (!has(key) || isNull(key)) return null
        val str = optString(key, "").trim()
        return str.ifEmpty { null }
    }

    private fun JSONObject.optNullableLong(key: String): Long? {
        if (!has(key) || isNull(key)) return null
        return optLong(key)
    }

    private fun JSONObject.optNullableDouble(key: String): Double? {
        if (!has(key) || isNull(key)) return null
        val v = optDouble(key)
        return if (v.isFinite()) v else null
    }

    private fun JSONObject.optNullableInt(key: String): Int? {
        if (!has(key) || isNull(key)) return null
        return optInt(key)
    }

    private val KNOWN_VEHICLE_KEYS = setOf(
        "id", "brand", "model", "year", "plate", "vin", "fuelType",
        "tankCapacityLiters", "initialOdometer", "currentOdometer", "notes",
        "createdAt", "updatedAt", "syncUuid", "syncUuidStrategy", "deletedAt"
    )
    private val KNOWN_FUEL_KEYS = setOf(
        "id", "vehicleId", "timestamp", "odometer", "liters", "pricePerLiter", "totalPrice",
        "fuelType", "gasStation", "isFullTank", "notes", "syncUuid", "syncUuidStrategy",
        "expenseScope", "updatedAt", "deletedAt"
    )
    private val KNOWN_FINANCIAL_KEYS = setOf(
        "id", "vehicleId", "timestamp", "category", "description", "amount", "isPaid",
        "dueDate", "notes", "linkedMaintenanceId", "syncUuid", "syncUuidStrategy",
        "expenseScope", "updatedAt", "deletedAt"
    )
    private val KNOWN_MAINTENANCE_KEYS = setOf(
        "id", "vehicleId", "timestamp", "odometer", "title", "serviceType", "workshop",
        "cost", "nextDueKm", "nextDueDate", "isCompleted", "notes", "planId",
        "planItemKey", "isCorrective", "syncUuid", "syncUuidStrategy",
        "expenseScope", "updatedAt", "deletedAt"
    )
    private val KNOWN_PLAN_KEYS = setOf(
        "id", "vehicleId", "itemKey", "name", "isCustom", "criterion",
        "intervalKm", "intervalDays", "warningKmBefore", "warningDaysBefore",
        "lastMaintenanceDate", "lastMaintenanceKm", "nextDueDate", "nextDueKm",
        "lastPaidValue", "notes", "lastNotifiedAlertKey", "createdAt", "updatedAt",
        "syncUuid", "syncUuidStrategy", "deletedAt"
    )
    private val KNOWN_TRIP_KEYS = setOf(
        "id", "vehicleId", "startTimestamp", "endTimestamp", "origin", "destination",
        "startOdometer", "endOdometer", "purpose", "ratePerKm", "tollCost",
        "isResidence", "notes", "syncUuid", "syncUuidStrategy",
        "createdAt", "updatedAt", "deletedAt", "gpsDistanceKm", "gpsMaxSpeedKmh",
        "gpsMovingTimeMs", "gpsStoppedTimeMs", "odometerRecoveredDistanceKm",
        "gpsLastFixTimestampMs", "gpsLossDetectedAtMs", "hasUnmeasuredGpsGap", "distanceSource",
        "fuelReferenceKmL", "autonomyStartKm", "autonomyEndKm", "estimatedDrivingFuelLiters",
        "idleTimeMs", "estimatedIdleFuelLiters", "estimatedTotalFuelLiters", "fuelTypeAtStart",
        "fuelEstimateMethod"
    )
    private val KNOWN_TOLL_BATCH_KEYS = setOf(
        "id", "vehicleId", "batchCode", "sourceFileName", "sourceFileSha256",
        "storedPdfPath", "weekStartMs", "weekEndMs", "weekLabel", "pageCount",
        "importedAt", "notes", "reportedTotalAmount", "reportedTotalLabel",
        "unparsedLinesCount", "duplicateWarningsCount", "importIssueNotes",
        "syncUuid", "syncUuidStrategy", "updatedAt", "deletedAt"
    )
    private val KNOWN_TOLL_ENTRY_KEYS = setOf(
        "id", "vehicleId", "batchId", "batchCode", "sourcePdfName", "passageTimestamp",
        "dateText", "timeText", "concessionaire", "highway", "municipality", "amount",
        "isPaid", "isReimbursable", "isReimbursed", "reimbursedAt", "tripId",
        "createdAt", "updatedAt", "plaza", "paymentMethod", "entryOrigin",
        "syncUuid", "syncUuidStrategy", "dedupKey", "associationStatus", "deletedAt"
    )
    private val KNOWN_TOLL_HISTORY_KEYS = setOf(
        "id", "vehicleId", "batchId", "tollEntryId", "batchCode", "sourcePdfName",
        "passageDateText", "passageTimeText", "concessionaire", "amount",
        "previousReimbursed", "newReimbursed", "operationType", "changedAt",
        "syncUuid", "syncUuidStrategy", "updatedAt", "deletedAt"
    )
    private val KNOWN_REVENUE_KEYS = setOf(
        "id", "vehicleId", "category", "description", "totalAmount", "receivedAmount",
        "status", "referenceDate", "payer", "notes", "tripId", "createdAt", "updatedAt",
        "syncUuid", "syncUuidStrategy", "requestedAt", "requestedAmount",
        "requestBatchCode", "deletedAt"
    )
    private val KNOWN_PAYMENT_KEYS = setOf(
        "id", "revenueId", "amount", "paymentDate", "notes",
        "syncUuid", "syncUuidStrategy", "createdAt", "updatedAt", "deletedAt"
    )
    private val KNOWN_KM_RATE_KEYS = setOf(
        "id", "vehicleId", "syncUuid", "syncUuidStrategy", "ratePerKm",
        "effectiveFrom", "effectiveTo", "notes", "createdAt", "updatedAt", "deletedAt"
    )
}
