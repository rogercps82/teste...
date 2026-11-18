package com.example.backup

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import com.example.core.datastore.PreferencesManager
import com.example.database.AutovexDatabase
import com.example.database.entity.AlertRecordEntity
import com.example.database.entity.FinancialEntryEntity
import com.example.database.entity.FuelEntryEntity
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
import com.example.domain.model.DefaultMaintenanceCatalog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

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
    val revenuePaymentsCount: Int = 0
)

class BackupManager(
    private val context: Context,
    private val database: AutovexDatabase,
    private val preferencesManager: PreferencesManager
) {
    companion object {
        const val CURRENT_SCHEMA_VERSION = 9
        const val APP_NAME = "AUTOVEX 2.0"
        const val RESTORE_WARNING_MESSAGE =
            "A restauração substituirá os dados atuais do aplicativo pelos dados contidos no backup selecionado. Faça uma cópia dos dados atuais antes de continuar."
    }

    private val backupDir: File = File(context.filesDir, "autovex_backups").apply {
        if (!exists()) mkdirs()
    }

    suspend fun createManualBackup(): Result<File> = withContext(Dispatchers.IO) {
        try {
            val timestamp = System.currentTimeMillis()
            val json = buildBackupJsonObject(backupType = "MANUAL", timestamp = timestamp)
                .getOrElse { return@withContext Result.failure(it) }

            val timeString = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date(timestamp))
            val tempFile = File(backupDir, "autovex_backup_${timeString}.tmp")
            val targetFile = File(backupDir, "autovex_backup_${timeString}.json")

            // Escrita atômica: grava em arquivo temporário e renomeia para evitar JSON incompleto se houver falha
            tempFile.writeText(json.toString(2))
            if (tempFile.renameTo(targetFile)) {
                preferencesManager.setLastBackupTimestamp(timestamp)
                Result.success(targetFile)
            } else {
                tempFile.copyTo(targetFile, overwrite = true)
                tempFile.delete()
                preferencesManager.setLastBackupTimestamp(timestamp)
                Result.success(targetFile)
            }
        } catch (e: Exception) {
            Result.failure(e)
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
            val json = buildBackupJsonObject(backupType = "PORTABLE_SAF", timestamp = timestamp)
                .getOrElse { return@withContext Result.failure(it) }
            outputStream.write(json.toString(2).toByteArray(Charsets.UTF_8))
            outputStream.flush()
            preferencesManager.setLastBackupTimestamp(timestamp)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun readBackupSummaryFromFile(file: File): Result<BackupPreviewSummary> = withContext(Dispatchers.IO) {
        try {
            if (!file.exists() || file.length() == 0L) {
                return@withContext Result.failure(IllegalArgumentException("Arquivo de backup inválido ou vazio."))
            }
            parseSummaryFromJsonString(file.readText())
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
            val content = inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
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
            restoreFromJsonString(
                rawJson = backupFile.readText(),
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
            val content = inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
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

        val telemetryLimits = preferencesManager.telemetryLimits.first()
        val autoBackupEnabled = preferencesManager.isAutoBackupEnabled.first()
        val maintenanceAlertsEnabled = preferencesManager.isMaintenanceAlertsEnabled.first()
        val consumptionAlertsEnabled = preferencesManager.isConsumptionAlertsEnabled.first()
        val costAlertsEnabled = preferencesManager.isCostAlertsEnabled.first()
        val homeAddress = preferencesManager.homeAddress.first()
        val closedDays = preferencesManager.closedDays.first()

        val json = JSONObject().apply {
            put("app", APP_NAME)
            put("schema_version", CURRENT_SCHEMA_VERSION)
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
                    })
                }
            })

            // 3. Medições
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
                    })
                }
            })

            // 5b. Planos Preventivos de Manutenção (V3+)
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
                    })
                }
            })

            // 6. Trip records (com ratePerKm preservado)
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
                        put("purpose", t.purpose)
                        put("ratePerKm", t.ratePerKm)
                        put("tollCost", t.tollCost)
                        put("isResidence", t.isResidence)
                        put("notes", t.notes)
                    })
                }
            })

            // 7. Alertas Inteligentes (V4+)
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

            // 7b. Gestão de Pedágios (V5+)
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
                    })
                }
            })

            // 7c. Receitas e Reembolsos (V8+)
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
                    })
                }
            })

            // 8. Preferências e Limites Personalizados (V4+ e V8+)
            put("preferences", JSONObject().apply {
                put("auto_backup_enabled", autoBackupEnabled)
                put("maintenance_alerts_enabled", maintenanceAlertsEnabled)
                put("consumption_alerts_enabled", consumptionAlertsEnabled)
                put("cost_alerts_enabled", costAlertsEnabled)
                put("home_address", homeAddress)
                put("closed_days", JSONArray(closedDays.toList()))
            })

            if (telemetryLimits.isNotEmpty()) {
                put("telemetry_limits", preferencesManager.exportLimitsToJsonObject(telemetryLimits))
            }
        }
        return Result.success(json)
    }

    private fun validateAndParseHeader(rawJson: String): Result<JSONObject> {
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

        return Result.success(json)
    }

    private fun parseSummaryFromJsonString(rawJson: String): Result<BackupPreviewSummary> {
        val json = validateAndParseHeader(rawJson).getOrElse { return Result.failure(it) }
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
                revenuePaymentsCount = json.optJSONArray("revenue_payments")?.length() ?: 0
            )
        )
    }

    suspend fun restoreFromJsonString(
        rawJson: String,
        createSafetyBackupFirst: Boolean = false
    ): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val json = validateAndParseHeader(rawJson).getOrElse { return@withContext Result.failure(it) }

            val vehicleObj = json.getJSONObject("vehicle")
            val vehicleEntity = VehicleEntity(
                id = vehicleObj.optLong("id", 1L),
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
                createdAt = vehicleObj.optLong("createdAt", System.currentTimeMillis()),
                updatedAt = vehicleObj.optLong("updatedAt", System.currentTimeMillis())
            )

            val fuelList = mutableListOf<FuelEntryEntity>()
            json.optJSONArray("fuel_entries")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val item = arr.getJSONObject(i)
                    fuelList.add(
                        FuelEntryEntity(
                            id = item.optLong("id", 0L),
                            vehicleId = item.optLong("vehicleId", 1L),
                            timestamp = item.optLong("timestamp", System.currentTimeMillis()),
                            odometer = item.optDouble("odometer", 0.0),
                            liters = item.optDouble("liters", 0.0),
                            pricePerLiter = item.optDouble("pricePerLiter", 0.0),
                            totalPrice = item.optDouble("totalPrice", 0.0),
                            fuelType = item.optString("fuelType", "Etanol"),
                            gasStation = item.optString("gasStation", ""),
                            isFullTank = item.optBoolean("isFullTank", true),
                            notes = item.optString("notes", "")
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
                            vehicleId = item.optLong("vehicleId", 1L),
                            timestamp = item.optLong("timestamp", System.currentTimeMillis()),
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
                    financialList.add(
                        FinancialEntryEntity(
                            id = item.optLong("id", 0L),
                            vehicleId = item.optLong("vehicleId", 1L),
                            timestamp = item.optLong("timestamp", System.currentTimeMillis()),
                            category = item.optString("category", "OUTROS"),
                            description = item.optString("description", ""),
                            amount = item.optDouble("amount", 0.0),
                            isPaid = item.optBoolean("isPaid", true),
                            dueDate = if (!item.isNull("dueDate")) item.optLong("dueDate") else null,
                            notes = item.optString("notes", ""),
                            linkedMaintenanceId = if (!item.isNull("linkedMaintenanceId")) item.optLong("linkedMaintenanceId") else null
                        )
                    )
                }
            }

            val maintenanceList = mutableListOf<MaintenanceEntryEntity>()
            json.optJSONArray("maintenance_entries")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val item = arr.getJSONObject(i)
                    maintenanceList.add(
                        MaintenanceEntryEntity(
                            id = item.optLong("id", 0L),
                            vehicleId = item.optLong("vehicleId", 1L),
                            timestamp = item.optLong("timestamp", System.currentTimeMillis()),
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
                            isCorrective = item.optBoolean("isCorrective", false)
                        )
                    )
                }
            }

            val maintenancePlansArr = json.optJSONArray("maintenance_plans")
            val maintenancePlanList = if (maintenancePlansArr != null) {
                val list = mutableListOf<MaintenancePlanEntity>()
                for (i in 0 until maintenancePlansArr.length()) {
                    val item = maintenancePlansArr.getJSONObject(i)
                    list.add(
                        MaintenancePlanEntity(
                            id = item.optLong("id", 0L),
                            vehicleId = item.optLong("vehicleId", 1L),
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
                            createdAt = item.optLong("createdAt", System.currentTimeMillis()),
                            updatedAt = item.optLong("updatedAt", System.currentTimeMillis())
                        )
                    )
                }
                list
            } else {
                // Retrocompatibilidade V1/V2: garante criação dos 5 itens padrão sem configuração
                DefaultMaintenanceCatalog.createUnconfiguredDefaultPlans()
            }

            val tripList = mutableListOf<TripEntryEntity>()
            json.optJSONArray("trip_entries")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val item = arr.getJSONObject(i)
                    val rate = if (item.has("ratePerKm") && !item.isNull("ratePerKm")) {
                        item.optDouble("ratePerKm", 0.99).takeIf { it.isFinite() && it >= 0.0 } ?: 0.99
                    } else 0.99
                    tripList.add(
                        TripEntryEntity(
                            id = item.optLong("id", 0L),
                            vehicleId = item.optLong("vehicleId", 1L),
                            startTimestamp = item.optLong("startTimestamp", System.currentTimeMillis()),
                            endTimestamp = if (!item.isNull("endTimestamp")) item.optLong("endTimestamp") else null,
                            origin = item.optString("origin", ""),
                            destination = item.optString("destination", ""),
                            startOdometer = item.optDouble("startOdometer", 0.0),
                            endOdometer = if (!item.isNull("endOdometer")) item.optDouble("endOdometer") else null,
                            purpose = item.optString("purpose", "TRABALHO"),
                            ratePerKm = rate,
                            tollCost = item.optDouble("tollCost", 0.0),
                            isResidence = item.optBoolean("isResidence", false),
                            notes = item.optString("notes", "")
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
                            vehicleId = item.optLong("vehicleId", 1L),
                            alertKey = item.optString("alertKey", "RESTORED_${i + 1}"),
                            category = item.optString("category", "MAINTENANCE"),
                            severity = item.optString("severity", "ATTENTION"),
                            title = item.optString("title", "Alerta"),
                            description = item.optString("description", ""),
                            recommendation = item.optString("recommendation", ""),
                            isResolved = item.optBoolean("isResolved", false),
                            createdAt = item.optLong("createdAt", System.currentTimeMillis()),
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
                    tollBatchList.add(
                        TollImportBatchEntity(
                            id = item.optLong("id", 0L),
                            vehicleId = item.optLong("vehicleId", 1L),
                            batchCode = item.optString("batchCode", "RESTORED-LOT-${i + 1}"),
                            sourceFileName = item.optString("sourceFileName", "extrato_veloe.pdf"),
                            sourceFileSha256 = item.optString("sourceFileSha256", ""),
                            storedPdfPath = item.optString("storedPdfPath", ""),
                            weekStartMs = item.optLong("weekStartMs", System.currentTimeMillis()),
                            weekEndMs = item.optLong("weekEndMs", System.currentTimeMillis()),
                            weekLabel = item.optString("weekLabel", "Lote restaurado"),
                            pageCount = item.optInt("pageCount", 1),
                            importedAt = item.optLong("importedAt", System.currentTimeMillis()),
                            notes = item.optString("notes", ""),
                            reportedTotalAmount = if (item.has("reportedTotalAmount") && !item.isNull("reportedTotalAmount")) {
                                item.optDouble("reportedTotalAmount").takeIf { it.isFinite() }
                            } else null,
                            reportedTotalLabel = if (item.has("reportedTotalLabel") && !item.isNull("reportedTotalLabel")) {
                                item.optString("reportedTotalLabel").ifBlank { null }
                            } else null,
                            unparsedLinesCount = item.optInt("unparsedLinesCount", 0),
                            duplicateWarningsCount = item.optInt("duplicateWarningsCount", 0),
                            importIssueNotes = item.optString("importIssueNotes", "")
                        )
                    )
                }
            }

            val tollEntryList = mutableListOf<TollEntryEntity>()
            json.optJSONArray("toll_entries")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val item = arr.getJSONObject(i)
                    val restoredOrigin = item.optString("entryOrigin", "VELOE_IMPORT").ifBlank { "VELOE_IMPORT" }
                    val restoredBatchId = if (item.has("batchId") && !item.isNull("batchId")) {
                        item.optLong("batchId").takeIf { it > 0L }
                    } else null
                    val defaultSourceName = if (restoredOrigin == "MANUAL") "" else "extrato_veloe.pdf"
                    tollEntryList.add(
                        TollEntryEntity(
                            id = item.optLong("id", 0L),
                            vehicleId = item.optLong("vehicleId", 1L),
                            batchId = restoredBatchId,
                            batchCode = item.optString("batchCode", ""),
                            sourcePdfName = item.optString("sourcePdfName", defaultSourceName),
                            passageTimestamp = item.optLong("passageTimestamp", System.currentTimeMillis()),
                            dateText = item.optString("dateText", ""),
                            timeText = item.optString("timeText", ""),
                            concessionaire = item.optString("concessionaire", ""),
                            highway = item.optString("highway", ""),
                            municipality = item.optString("municipality", ""),
                            amount = item.optDouble("amount", 0.0),
                            isPaid = item.optBoolean("isPaid", true),
                            isReimbursable = item.optBoolean("isReimbursable", true),
                            isReimbursed = item.optBoolean("isReimbursed", false),
                            reimbursedAt = if (item.has("reimbursedAt") && !item.isNull("reimbursedAt")) {
                                item.optLong("reimbursedAt")
                            } else null,
                            tripId = if (item.has("tripId") && !item.isNull("tripId")) {
                                item.optLong("tripId")
                            } else null,
                            createdAt = item.optLong("createdAt", System.currentTimeMillis()),
                            updatedAt = item.optLong("updatedAt", System.currentTimeMillis()),
                            plaza = item.optString("plaza", ""),
                            paymentMethod = item.optString("paymentMethod", ""),
                            entryOrigin = restoredOrigin
                        )
                    )
                }
            }

            val tollHistoryList = mutableListOf<TollReimbursementHistoryEntity>()
            json.optJSONArray("toll_reimbursement_history")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val item = arr.getJSONObject(i)
                    val restoredHistoryBatchId = if (item.has("batchId") && !item.isNull("batchId")) {
                        item.optLong("batchId").takeIf { it > 0L }
                    } else null
                    tollHistoryList.add(
                        TollReimbursementHistoryEntity(
                            id = item.optLong("id", 0L),
                            vehicleId = item.optLong("vehicleId", 1L),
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
                            changedAt = item.optLong("changedAt", System.currentTimeMillis())
                        )
                    )
                }
            }

            val revenueList = mutableListOf<RevenueEntryEntity>()
            json.optJSONArray("revenue_entries")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val item = arr.getJSONObject(i)
                    revenueList.add(
                        RevenueEntryEntity(
                            id = item.optLong("id", 0L),
                            vehicleId = item.optLong("vehicleId", 1L),
                            category = item.optString("category", "KM_REIMBURSEMENT"),
                            description = item.optString("description", ""),
                            totalAmount = item.optDouble("totalAmount", 0.0),
                            receivedAmount = item.optDouble("receivedAmount", 0.0),
                            status = item.optString("status", "PENDENTE"),
                            referenceDate = item.optLong("referenceDate", System.currentTimeMillis()),
                            payer = item.optString("payer", ""),
                            notes = item.optString("notes", ""),
                            tripId = if (item.has("tripId") && !item.isNull("tripId")) item.optLong("tripId") else null,
                            createdAt = item.optLong("createdAt", System.currentTimeMillis()),
                            updatedAt = item.optLong("updatedAt", System.currentTimeMillis())
                        )
                    )
                }
            }

            val revenuePaymentList = mutableListOf<RevenuePaymentEntity>()
            json.optJSONArray("revenue_payments")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val item = arr.getJSONObject(i)
                    revenuePaymentList.add(
                        RevenuePaymentEntity(
                            id = item.optLong("id", 0L),
                            revenueId = item.optLong("revenueId", 0L),
                            amount = item.optDouble("amount", 0.0),
                            paymentDate = item.optLong("paymentDate", System.currentTimeMillis()),
                            notes = item.optString("notes", "")
                        )
                    )
                }
            }

            // Só gera backup de segurança após validar 100% o arquivo de entrada
            if (createSafetyBackupFirst && database.vehicleDao().getVehicle() != null) {
                createManualBackup()
            }

            // Transação Atômica no Room Database
            database.withTransaction {
                database.vehicleDao().insertOrUpdate(vehicleEntity)

                database.fuelDao().clearAll()
                if (fuelList.isNotEmpty()) database.fuelDao().insertAll(fuelList)

                database.measurementDao().clearAll()
                if (measurementList.isNotEmpty()) database.measurementDao().insertAll(measurementList)

                database.financialDao().clearAll()
                if (financialList.isNotEmpty()) database.financialDao().insertAll(financialList)

                database.maintenanceDao().clearAll()
                if (maintenanceList.isNotEmpty()) database.maintenanceDao().insertAll(maintenanceList)

                database.maintenancePlanDao().clearAll()
                if (maintenancePlanList.isNotEmpty()) database.maintenancePlanDao().insertAll(maintenancePlanList)

                database.tripDao().clearAll()
                if (tripList.isNotEmpty()) database.tripDao().insertAll(tripList)

                database.alertDao().clearAll()
                if (alertList.isNotEmpty()) database.alertDao().insertAll(alertList)

                val validTripIds = database.tripDao().getAllListSync().map { it.id }.toSet()

                database.tollDao().clearAllReimbursementHistory()
                database.tollDao().clearAllEntries()
                database.tollDao().clearAllBatches()
                if (tollBatchList.isNotEmpty()) {
                    database.tollDao().insertBatches(tollBatchList)
                }
                if (tollEntryList.isNotEmpty()) {
                    val validBatchIds = database.tollDao().getAllBatchesListSync().map { it.id }.toSet()
                    val safeEntries = tollEntryList
                        .filter { it.batchId == null || it.batchId in validBatchIds }
                        .map { entry ->
                            if (entry.tripId != null && entry.tripId !in validTripIds) {
                                entry.copy(tripId = null)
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

                database.revenueDao().clearAllPayments()
                database.revenueDao().clearAllRevenues()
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
            }

            val restoredLimitsObj = json.optJSONObject("telemetry_limits")
            if (restoredLimitsObj != null) {
                val restoredLimits = preferencesManager.parseLimitsFromJsonObject(restoredLimitsObj)
                preferencesManager.saveAllLimits(restoredLimits)
            }

            val prefsObj = json.optJSONObject("preferences")
            if (prefsObj != null) {
                if (prefsObj.has("auto_backup_enabled")) {
                    preferencesManager.setAutoBackupEnabled(prefsObj.optBoolean("auto_backup_enabled", true))
                }
                if (prefsObj.has("maintenance_alerts_enabled")) {
                    preferencesManager.setMaintenanceAlertsEnabled(prefsObj.optBoolean("maintenance_alerts_enabled", true))
                }
                if (prefsObj.has("consumption_alerts_enabled")) {
                    preferencesManager.setConsumptionAlertsEnabled(prefsObj.optBoolean("consumption_alerts_enabled", true))
                }
                if (prefsObj.has("cost_alerts_enabled")) {
                    preferencesManager.setCostAlertsEnabled(prefsObj.optBoolean("cost_alerts_enabled", true))
                }
                val restoredHome = prefsObj.optString("home_address", "")
                val closedSet = mutableSetOf<String>()
                prefsObj.optJSONArray("closed_days")?.let { arr ->
                    for (i in 0 until arr.length()) {
                        arr.optString(i).takeIf { it.isNotBlank() }?.let { closedSet.add(it) }
                    }
                }
                preferencesManager.restoreTripPreferences(restoredHome, closedSet)
            }

            preferencesManager.setLastBackupTimestamp(System.currentTimeMillis())
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun getLocalBackups(): List<File> = withContext(Dispatchers.IO) {
        backupDir.listFiles { file -> file.extension == "json" }
            ?.sortedByDescending { it.lastModified() }
            ?: emptyList()
    }
}
