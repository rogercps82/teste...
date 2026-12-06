package com.example.backup

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.datastore.PreferencesManager
import com.example.database.AutovexDatabase
import com.example.database.ExpenseScope
import com.example.database.SyncUuidGenerator
import com.example.database.TollAssociationStatus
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
import com.example.domain.model.DefaultMaintenanceCatalog
import com.example.domain.model.BarAutonomySimulationRecord
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30], application = Application::class)
class BackupManagerTest {

    private lateinit var context: Context
    private lateinit var database: AutovexDatabase
    private lateinit var preferencesManager: PreferencesManager
    private lateinit var backupManager: BackupManager

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, AutovexDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        preferencesManager = PreferencesManager(context)
        runBlocking { preferencesManager.saveAllLimits(emptyMap()) }
        backupManager = BackupManager(context, database, preferencesManager)
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun restore_rollsBackRoomWhenDataStoreWriteFails() = runBlocking {
        database.vehicleDao().insertOrUpdate(
            VehicleEntity(id = 1L, brand = "Marca", model = "Backup", year = 2011, plate = "ABC1234")
        )
        val backupFile = backupManager.createManualBackup().getOrThrow()

        database.vehicleDao().insertOrUpdate(
            VehicleEntity(id = 1L, brand = "Marca", model = "Estado atual", year = 2011, plate = "ABC1234")
        )

        val failingPreferences = object : PreferencesManager(context) {
            override suspend fun saveBarAutonomySimulations(records: List<BarAutonomySimulationRecord>) {
                throw IllegalStateException("Falha simulada no DataStore")
            }
        }
        val failingBackupManager = BackupManager(context, database, failingPreferences)
        val result = failingBackupManager.restoreBackup(backupFile)

        assertTrue(result.isFailure)
        assertEquals("Estado atual", database.vehicleDao().getVehicle()?.model)
    }

    @Test
    fun oversizedBackupStreamsAndDirectJsonAreRejectedBeforeParsing() = runBlocking {
        val oversized = ByteArray((BackupManager.MAX_BACKUP_JSON_BYTES + 1L).toInt())
        val preview = backupManager.readBackupSummaryFromStream(ByteArrayInputStream(oversized))
        assertTrue(preview.isFailure)
        assertTrue(preview.exceptionOrNull()?.message.orEmpty().contains("32 MB"))

        val import = backupManager.importBackupFromStream(ByteArrayInputStream(oversized))
        assertTrue(import.isFailure)
        assertTrue(import.exceptionOrNull()?.message.orEmpty().contains("32 MB"))

        val directJson = " ".repeat((BackupManager.MAX_BACKUP_JSON_BYTES + 1L).toInt())
        val directRestore = backupManager.restoreFromJsonString(directJson)
        assertTrue(directRestore.isFailure)
        assertTrue(directRestore.exceptionOrNull()?.message.orEmpty().contains("32 MB"))
    }

    @Test
    fun createManualBackup_exportsAllTablesIncludingMaintenancePlansToV3Json() = runBlocking {
        database.vehicleDao().insertOrUpdate(VehicleEntity(id = 1L, brand = "AUTOVEX", model = "Vex-X", year = 2026, plate = "AVX-9999", initialOdometer = 5000.0, currentOdometer = 5500.0))
        database.fuelDao().insert(FuelEntryEntity(id = 10L, vehicleId = 1L, timestamp = 1000L, odometer = 5500.0, liters = 45.0, pricePerLiter = 6.0, totalPrice = 270.0, fuelType = "Gasolina Comum", isFullTank = true))
        database.measurementDao().insert(MeasurementEntity(id = 20L, timestamp = 1000L, odometer = 5500.0, measurementType = "SPEED", value = 95.0, unit = "km/h"))
        val maintId = database.maintenanceDao().insert(
            MaintenanceEntryEntity(
                id = 40L, vehicleId = 1L, timestamp = 1000L, odometer = 5500.0, title = "Troca de Oleo",
                serviceType = "PREVENTIVE", cost = 250.0, planId = 1L, planItemKey = "ENGINE_OIL"
            )
        )
        database.financialDao().insert(
            FinancialEntryEntity(
                id = 30L, vehicleId = 1L, timestamp = 1000L, category = "MAINTENANCE",
                description = "Manutenção: Troca de Oleo", amount = 250.0, linkedMaintenanceId = maintId
            )
        )
        database.maintenancePlanDao().insert(
            MaintenancePlanEntity(
                id = 1L, vehicleId = 1L, itemKey = "ENGINE_OIL", name = "Troca de óleo do motor",
                criterion = "KM", intervalKm = 10000.0, lastMaintenanceKm = 5500.0, nextDueKm = 15500.0
            )
        )
        database.tripDao().insert(TripEntryEntity(id = 50L, vehicleId = 1L, startTimestamp = 1000L, endTimestamp = 2000L, origin = "SP", destination = "RJ", startOdometer = 5000.0, endOdometer = 5500.0))

        val result = backupManager.createManualBackup()
        assertTrue("Backup execution failed: ${result.exceptionOrNull()}", result.isSuccess)

        val backupFile = result.getOrNull()
        assertTrue(backupFile != null && backupFile.exists() && backupFile.length() > 0)

        val jsonText = backupFile!!.readText()
        assertTrue(jsonText.contains("\"schema_version\": 10"))
        assertTrue(jsonText.contains("\"room_db_version\": 12"))
        assertTrue(jsonText.contains("\"maintenance_plans\""))
        assertTrue(jsonText.contains("\"alert_records\""))
        assertTrue(jsonText.contains("\"toll_import_batches\""))
        assertTrue(jsonText.contains("\"toll_entries\""))
        assertTrue(jsonText.contains("\"toll_reimbursement_history\""))
        assertTrue(jsonText.contains("\"km_rate_configs\""))
        assertTrue(jsonText.contains("\"integrity_sha256\""))
        assertTrue(jsonText.contains("\"record_counts\""))
        assertTrue(jsonText.contains("ENGINE_OIL"))
        assertTrue(jsonText.contains("\"linkedMaintenanceId\": 40"))
        assertTrue(jsonText.contains("Troca de Oleo"))
    }

    @Test
    fun restoreBackup_transactionallyRestoresAllV3EntitiesAndMaintenancePlans() = runBlocking {
        database.vehicleDao().insertOrUpdate(VehicleEntity(id = 1L, brand = "AUTOVEX", model = "Vex-X", year = 2026, plate = "AVX-9999", initialOdometer = 5000.0, currentOdometer = 5500.0))
        database.fuelDao().insert(FuelEntryEntity(id = 10L, vehicleId = 1L, timestamp = 1000L, odometer = 5500.0, liters = 45.0, pricePerLiter = 6.0, totalPrice = 270.0, fuelType = "Gasolina Comum", isFullTank = true))
        database.measurementDao().insert(MeasurementEntity(id = 20L, timestamp = 1000L, odometer = 5500.0, measurementType = "TIRE_PRESSURE", componentId = "TIRE_FRONT_LEFT", value = 32.0, unit = "PSI"))
        database.maintenancePlanDao().insert(
            MaintenancePlanEntity(
                id = 1L, vehicleId = 1L, itemKey = "ENGINE_OIL", name = "Troca de óleo do motor",
                criterion = "BOTH", intervalKm = 10000.0, intervalDays = 180, nextDueKm = 15500.0, nextDueDate = 9999999L
            )
        )
        database.maintenanceDao().insert(
            MaintenanceEntryEntity(
                id = 40L, vehicleId = 1L, timestamp = 1000L, odometer = 5500.0, title = "Troca de óleo do motor",
                serviceType = "PREVENTIVE", cost = 220.0, planId = 1L, planItemKey = "ENGINE_OIL"
            )
        )
        database.financialDao().insert(
            FinancialEntryEntity(
                id = 30L, vehicleId = 1L, timestamp = 1000L, category = "MAINTENANCE",
                description = "Manutenção: Troca de óleo do motor", amount = 220.0, linkedMaintenanceId = 40L
            )
        )

        val backupFile = backupManager.createManualBackup().getOrThrow()

        // Clear database manually to simulate lost data
        database.financialDao().clearAll()
        database.maintenanceDao().clearAll()
        database.maintenancePlanDao().clearAll()
        database.measurementDao().clearAll()
        database.fuelDao().clearAll()
        database.vehicleDao().deleteVehicle()

        val restoreResult = backupManager.restoreBackup(backupFile)
        assertTrue("Restoration failed: ${restoreResult.exceptionOrNull()}", restoreResult.isSuccess)

        val vehicle = database.vehicleDao().getVehicle()
        assertEquals("Vex-X", vehicle?.model)
        assertEquals(1, database.fuelDao().getCount().first())
        assertEquals(1, database.measurementDao().getAllListSync().size)
        val restoredPlans = database.maintenancePlanDao().getAllListSync()
        assertEquals(1, restoredPlans.size)
        assertEquals(15500.0, restoredPlans.first().nextDueKm ?: 0.0, 0.001)
        assertEquals(1L, database.maintenanceDao().getAllListSync().first().planId)
        assertEquals(40L, database.financialDao().getAllListSync().first().linkedMaintenanceId)
    }

    @Test
    fun restoreBackup_legacyV2JsonWithoutMaintenancePlansOrComponentId_restoresCleanlyAndCreatesDefaultPlans() = runBlocking {
        val legacyJson = """
        {
          "app": "AUTOVEX 2.0",
          "schema_version": 2,
          "timestamp": 1000000,
          "vehicle": {
            "id": 1,
            "brand": "AUTOVEX",
            "model": "Legacy GT",
            "year": 2026,
            "plate": "LEG-0000",
            "initialOdometer": 10000.0,
            "currentOdometer": 10500.0
          },
          "measurement_entries": [
            {
              "id": 1,
              "vehicleId": 1,
              "timestamp": 1000,
              "odometer": 10000.0,
              "measurementType": "TIRE_PRESSURE",
              "value": 32.0,
              "unit": "PSI",
              "status": "NORMAL"
            }
          ]
        }
        """.trimIndent()

        val legacyFile = File(context.cacheDir, "legacy_backup_v2.json")
        legacyFile.writeText(legacyJson)

        val restoreResult = backupManager.restoreBackup(legacyFile)
        assertTrue("Legacy backup restoration failed: ${restoreResult.exceptionOrNull()}", restoreResult.isSuccess)

        val measurements = database.measurementDao().getAllListSync()
        assertEquals(1, measurements.size)
        assertEquals("GENERAL", measurements[0].componentId)

        val plans = database.maintenancePlanDao().getAllListSync()
        assertEquals(DefaultMaintenanceCatalog.standardItems.size, plans.size)
        assertTrue(plans.all { it.criterion == "NONE" })
    }

    @Test
    fun restoreBackup_corruptedJson_returnsFailureWithoutCorruptingDatabase() = runBlocking {
        val vehicle = VehicleEntity(id = 1L, brand = "AUTOVEX", model = "Original", year = 2026, plate = "ORI-1111")
        database.vehicleDao().insertOrUpdate(vehicle)

        val corruptFile = File(context.cacheDir, "corrupt_backup.json")
        corruptFile.writeText("{ \"schemaVersion\": 3, \"invalid_json\": ")

        val restoreResult = backupManager.restoreBackup(corruptFile)
        assertTrue(restoreResult.isFailure)

        val dbVehicle = database.vehicleDao().getVehicle()
        assertEquals("Original", dbVehicle?.model)
    }

    @Test
    fun backupAndRestore_preservesNullableJsonFields() = runBlocking {
        val nullFieldsJson = """
        {
          "app": "AUTOVEX 2.0",
          "schema_version": 2,
          "timestamp": 1000000,
          "vehicle": {
            "id": 1,
            "brand": "AUTOVEX",
            "model": "NullSafe",
            "year": 2026,
            "plate": "NUL-0001",
            "initialOdometer": 1000.0,
            "currentOdometer": 1000.0
          },
          "financial_entries": [
            { "id": 1, "vehicleId": 1, "timestamp": 1000, "category": "TAX", "description": "IPVA", "amount": 500.0, "isPaid": true, "dueDate": null }
          ],
          "maintenance_entries": [
            { "id": 1, "vehicleId": 1, "timestamp": 1000, "odometer": 1000.0, "title": "Revisão", "serviceType": "PREVENTIVE", "cost": 300.0, "nextDueKm": null, "nextDueDate": null }
          ],
          "trip_entries": [
            { "id": 1, "vehicleId": 1, "startTimestamp": 1000, "endTimestamp": null, "origin": "A", "destination": "B", "startOdometer": 1000.0, "endOdometer": null }
          ]
        }
        """.trimIndent()
        val nullFile = File(context.cacheDir, "null_fields_backup.json")
        nullFile.writeText(nullFieldsJson)

        val nullRestore = backupManager.restoreBackup(nullFile)
        assertTrue(nullRestore.isSuccess)
        assertNull(database.financialDao().getAllListSync().first().dueDate)
        assertNull(database.maintenanceDao().getAllListSync().first().nextDueKm)
        assertNull(database.tripDao().getAllListSync().first().endOdometer)
    }

    @Test
    fun safStreams_exportReadPreviewAndImportWithSafetyBackupAndPreferencesRoundtrip() = runBlocking {
        database.vehicleDao().insertOrUpdate(
            VehicleEntity(
                id = 1L,
                brand = "AUTOVEX",
                model = "Pro GT",
                year = 2026,
                plate = "AVX-7777",
                tankCapacityLiters = 55.0,
                initialOdometer = 10000.0,
                currentOdometer = 12500.0
            )
        )
        database.fuelDao().insert(
            FuelEntryEntity(
                id = 11L,
                vehicleId = 1L,
                timestamp = 2000L,
                odometer = 12500.0,
                liters = 42.0,
                pricePerLiter = 5.9,
                totalPrice = 247.8,
                fuelType = "Gasolina Comum",
                gasStation = "Posto SAF",
                isFullTank = true
            )
        )
        database.alertDao().insert(
            AlertRecordEntity(
                id = 99L,
                vehicleId = 1L,
                alertKey = "MAINT_OIL_DUE",
                category = "MAINTENANCE",
                severity = "CRITICAL",
                title = "Troca de óleo vencida",
                description = "Vencida há 200 km",
                recommendation = "Confirme na aba Manutenção",
                isResolved = false,
                createdAt = 2000L
            )
        )
        preferencesManager.setMaintenanceAlertsEnabled(false)
        preferencesManager.setConsumptionAlertsEnabled(true)
        preferencesManager.setCostAlertsEnabled(false)

        val baos = ByteArrayOutputStream()
        val exportResult = backupManager.exportBackupToStream(baos)
        assertTrue("SAF stream export failed: ${exportResult.exceptionOrNull()}", exportResult.isSuccess)
        val exportedBytes = baos.toByteArray()

        val previewResult = backupManager.readBackupSummaryFromStream(ByteArrayInputStream(exportedBytes))
        assertTrue(previewResult.isSuccess)
        val preview = previewResult.getOrNull()!!
        assertEquals(10, preview.schemaVersion)
        assertTrue(preview.integrityVerified)
        assertTrue(preview.vehicleLabel.contains("Pro GT"))
        assertEquals(1, preview.fuelCount)
        assertEquals(1, preview.alertsCount)

        // Simula alteração local antes da restauração
        database.vehicleDao().insertOrUpdate(VehicleEntity(id = 1L, brand = "AUTOVEX", model = "Alterado", year = 2026, plate = "ALT-0001"))
        database.fuelDao().clearAll()
        database.alertDao().clearAll()
        preferencesManager.setMaintenanceAlertsEnabled(true)
        preferencesManager.setCostAlertsEnabled(true)

        val initialBackupsBeforeRestore = backupManager.getLocalBackups().size
        val importResult = backupManager.importBackupFromStream(
            inputStream = ByteArrayInputStream(exportedBytes),
            createSafetyBackupFirst = true
        )
        assertTrue("SAF stream import failed: ${importResult.exceptionOrNull()}", importResult.isSuccess)

        // Safety backup criado + dados + alertas + preferências restaurados
        assertTrue(backupManager.getLocalBackups().size > initialBackupsBeforeRestore)
        assertEquals("Pro GT", database.vehicleDao().getVehicle()?.model)
        assertEquals(1, database.fuelDao().getAllEntriesListSync().size)
        assertEquals(1, database.alertDao().getAllListSync().size)
        assertEquals(false, preferencesManager.isMaintenanceAlertsEnabled.first())
        assertEquals(false, preferencesManager.isCostAlertsEnabled.first())

        // Rejeita versão futura incompatível
        val futureJson = """{"app":"AUTOVEX 2.0","schema_version":99,"timestamp":1000,"vehicle":{"id":1,"brand":"A","model":"B","year":2026,"plate":"P"}}"""
        val futurePreview = backupManager.readBackupSummaryFromStream(ByteArrayInputStream(futureJson.toByteArray()))
        assertTrue(futurePreview.isFailure)
    }

    @Test
    fun backupAndRestore_v6IncludesTollAuditFieldsReimbursedAtAndReimbursementHistory() = runBlocking {
        database.vehicleDao().insertOrUpdate(VehicleEntity(id = 1L, brand = "AUTOVEX", model = "Veloe GT", year = 2026, plate = "AVX-2026"))
        val batchId = database.tollDao().insertBatch(
            TollImportBatchEntity(
                id = 12L,
                vehicleId = 1L,
                batchCode = "VEL-20260501-001",
                sourceFileName = "veloe_semana1.pdf",
                sourceFileSha256 = "abc123",
                storedPdfPath = "",
                weekStartMs = 1000L,
                weekEndMs = 2000L,
                weekLabel = "Sem. 01/05 – 07/05/2026",
                pageCount = 2,
                reportedTotalAmount = 14.50,
                reportedTotalLabel = "Total Geral",
                unparsedLinesCount = 0,
                duplicateWarningsCount = 0,
                importIssueNotes = ""
            )
        )
        val entryId = database.tollDao().insertEntry(
            TollEntryEntity(
                id = 77L,
                vehicleId = 1L,
                batchId = batchId,
                batchCode = "VEL-20260501-001",
                sourcePdfName = "veloe_semana1.pdf",
                passageTimestamp = 1500L,
                dateText = "03/05/2026",
                timeText = "09:15",
                concessionaire = "CCR AutoBAn",
                highway = "SP-330",
                municipality = "Campinas",
                amount = 14.50,
                isPaid = true,
                isReimbursable = true,
                isReimbursed = true,
                reimbursedAt = 9999L
            )
        )
        database.tollDao().insertReimbursementHistory(
            TollReimbursementHistoryEntity(
                vehicleId = 1L,
                batchId = batchId,
                tollEntryId = entryId,
                batchCode = "VEL-20260501-001",
                sourcePdfName = "veloe_semana1.pdf",
                passageDateText = "03/05/2026",
                passageTimeText = "09:15",
                concessionaire = "CCR AutoBAn",
                amount = 14.50,
                previousReimbursed = false,
                newReimbursed = true,
                operationType = "INDIVIDUAL",
                changedAt = 9999L
            )
        )

        val backupFile = backupManager.createManualBackup().getOrThrow()
        val summary = backupManager.readBackupSummaryFromFile(backupFile).getOrThrow()
        assertEquals(10, summary.schemaVersion)
        assertEquals(1, summary.tollBatchesCount)
        assertEquals(1, summary.tollEntriesCount)
        assertEquals(1, summary.tollReimbursementHistoryCount)

        database.tollDao().clearAllReimbursementHistory()
        database.tollDao().clearAllEntries()
        database.tollDao().clearAllBatches()
        assertEquals(0, database.tollDao().getAllEntriesListSync().size)

        val restoreRes = backupManager.restoreBackup(backupFile)
        assertTrue(restoreRes.isSuccess)

        val restoredBatches = database.tollDao().getAllBatchesListSync()
        val restoredEntries = database.tollDao().getAllEntriesListSync()
        val restoredHistory = database.tollDao().getAllReimbursementHistoryListSync()
        assertEquals(1, restoredBatches.size)
        assertEquals("VEL-20260501-001", restoredBatches.first().batchCode)
        assertEquals(14.50, restoredBatches.first().reportedTotalAmount!!, 0.001)
        assertEquals("Total Geral", restoredBatches.first().reportedTotalLabel)
        assertEquals(1, restoredEntries.size)
        assertEquals("CCR AutoBAn", restoredEntries.first().concessionaire)
        assertEquals(9999L, restoredEntries.first().reimbursedAt)
        assertEquals(1, restoredHistory.size)
        assertEquals("INDIVIDUAL", restoredHistory.first().operationType)
        assertEquals(true, restoredHistory.first().newReimbursed)
    }

    @Test
    fun restoreBackup_v5JsonWithoutReimbursedAtOrHistory_restoresCompatibleWithoutSyntheticDates() = runBlocking {
        val v5Json = """
        {
          "app": "AUTOVEX 2.0",
          "schema_version": 5,
          "timestamp": 2000000,
          "vehicle": {
            "id": 1,
            "brand": "AUTOVEX",
            "model": "Compat V5",
            "year": 2026,
            "plate": "V5C-0001",
            "initialOdometer": 1000.0,
            "currentOdometer": 1500.0
          },
          "toll_import_batches": [
            {
              "id": 10,
              "vehicleId": 1,
              "batchCode": "VEL-202604-001",
              "sourceFileName": "v5.pdf",
              "sourceFileSha256": "sha_v5",
              "storedPdfPath": "",
              "weekStartMs": 1000,
              "weekEndMs": 2000,
              "weekLabel": "Sem V5",
              "pageCount": 1,
              "importedAt": 1500
            }
          ],
          "toll_entries": [
            {
              "id": 20,
              "vehicleId": 1,
              "batchId": 10,
              "batchCode": "VEL-202604-001",
              "sourcePdfName": "v5.pdf",
              "passageTimestamp": 1200,
              "dateText": "01/04/2026",
              "timeText": "08:00",
              "concessionaire": "CCR",
              "highway": "SP-348",
              "municipality": "Jundiai",
              "amount": 13.40,
              "isPaid": true,
              "isReimbursable": true,
              "isReimbursed": true
            }
          ]
        }
        """.trimIndent()
        val v5File = File(context.cacheDir, "compat_v5.json")
        v5File.writeText(v5Json)

        val res = backupManager.restoreBackup(v5File)
        assertTrue("Restore v5 failed: ${res.exceptionOrNull()}", res.isSuccess)

        val entries = database.tollDao().getAllEntriesListSync()
        assertEquals(1, entries.size)
        assertTrue(entries.first().isReimbursed)
        assertNull(entries.first().reimbursedAt)
        assertTrue(database.tollDao().getAllReimbursementHistoryListSync().isEmpty())
    }

    @Test
    fun backupAndRestore_v8PreservesTripsRatePerKmTollTripIdRevenuesPaymentsAndPreferencesWithoutDuplicates() = runBlocking {
        database.vehicleDao().insertOrUpdate(
            VehicleEntity(
                id = 1L,
                brand = "AUTOVEX",
                model = "V8 Touring",
                year = 2026,
                plate = "AVX-8888",
                initialOdometer = 10000.0,
                currentOdometer = 10150.0
            )
        )
        val tripId = database.tripDao().insert(
            TripEntryEntity(
                id = 201L,
                vehicleId = 1L,
                startTimestamp = 1_700_000_000_000L,
                endTimestamp = 1_700_003_600_000L,
                origin = "Rua A, 10 - Campinas/SP",
                destination = "Av. Paulista - São Paulo/SP",
                startOdometer = 10000.0,
                endOdometer = 10100.0,
                purpose = "TRABALHO",
                ratePerKm = 1.45,
                isResidence = false,
                notes = "Visita técnica"
            )
        )
        val batchId = database.tollDao().insertBatch(
            TollImportBatchEntity(
                id = 301L,
                vehicleId = 1L,
                batchCode = "VEL-2026-V8",
                sourceFileName = "v8_tolls.pdf",
                sourceFileSha256 = "sha_v8",
                storedPdfPath = "",
                weekStartMs = 1_699_900_000_000L,
                weekEndMs = 1_700_100_000_000L,
                weekLabel = "Sem V8",
                pageCount = 1
            )
        )
        database.tollDao().insertEntry(
            TollEntryEntity(
                id = 401L,
                vehicleId = 1L,
                batchId = batchId,
                batchCode = "VEL-2026-V8",
                sourcePdfName = "v8_tolls.pdf",
                passageTimestamp = 1_700_001_800_000L,
                dateText = "14/11/2023",
                timeText = "10:15",
                concessionaire = "CCR AutoBAn",
                highway = "SP-348",
                municipality = "Jundiaí",
                amount = 14.20,
                isPaid = true,
                isReimbursable = true,
                isReimbursed = false,
                tripId = tripId
            )
        )
        val kmRevId = database.revenueDao().insertRevenue(
            com.example.database.entity.RevenueEntryEntity(
                id = 501L,
                vehicleId = 1L,
                category = "KM_REIMBURSEMENT",
                description = "Reembolso KM: Campinas -> São Paulo (100.0 km)",
                totalAmount = 145.0,
                receivedAmount = 50.0,
                status = "PARCIALMENTE_RECEBIDA",
                referenceDate = 1_700_000_000_000L,
                payer = "Empresa",
                tripId = tripId
            )
        )
        database.revenueDao().insertPayment(
            com.example.database.entity.RevenuePaymentEntity(
                id = 601L,
                revenueId = kmRevId,
                amount = 50.0,
                paymentDate = 1_700_010_000_000L,
                notes = "Adiantamento"
            )
        )
        preferencesManager.setHomeAddress("Rua Residência, 99 - Campinas/SP")
        preferencesManager.markDayClosed("2026-05-01")

        val backupFile = backupManager.createManualBackup().getOrThrow()
        val preview = backupManager.readBackupSummaryFromFile(backupFile).getOrThrow()
        assertEquals(10, preview.schemaVersion)
        assertEquals(1, preview.tripsCount)
        assertEquals(1, preview.revenuesCount)
        assertEquals(1, preview.revenuePaymentsCount)

        // Wipe DB + preferences before restore
        database.revenueDao().clearAllPayments()
        database.revenueDao().clearAllRevenues()
        database.tollDao().clearAllEntries()
        database.tollDao().clearAllBatches()
        database.tripDao().clearAll()
        preferencesManager.restoreTripPreferences("", emptySet())

        val restore1 = backupManager.restoreBackup(backupFile)
        assertTrue("Restore 1 failed: ${restore1.exceptionOrNull()}", restore1.isSuccess)
        // Re-restore same backup to verify no duplication
        val restore2 = backupManager.restoreBackup(backupFile)
        assertTrue("Restore 2 failed: ${restore2.exceptionOrNull()}", restore2.isSuccess)

        val trips = database.tripDao().getAllListSync()
        assertEquals(1, trips.size)
        assertEquals(1.45, trips.first().ratePerKm, 0.0001)
        assertEquals("Visita técnica", trips.first().notes)

        val tolls = database.tollDao().getAllEntriesListSync()
        assertEquals(1, tolls.size)
        assertEquals(201L, tolls.first().tripId)

        val revs = database.revenueDao().getAllRevenuesListSync()
        assertEquals(1, revs.size)
        assertEquals(50.0, revs.first().receivedAmount, 0.001)
        assertEquals("PARCIALMENTE_RECEBIDA", revs.first().status)

        val pays = database.revenueDao().getAllPaymentsSync()
        assertEquals(1, pays.size)
        assertEquals(50.0, pays.first().amount, 0.001)

        assertEquals("Rua Residência, 99 - Campinas/SP", preferencesManager.homeAddress.first())
        assertTrue(preferencesManager.closedDays.first().contains("2026-05-01"))
    }

    @Test
    fun backupAndRestore_v9PreservesCorrectiveMaintenanceAndManualTollWithZeroImageData() = runBlocking {
        database.vehicleDao().insertOrUpdate(
            VehicleEntity(
                id = 1L,
                brand = "AUTOVEX",
                model = "V9 Touring",
                year = 2026,
                plate = "AVX-9999",
                initialOdometer = 10000.0,
                currentOdometer = 10500.0
            )
        )
        val tripId = database.tripDao().insert(
            TripEntryEntity(
                id = 701L,
                vehicleId = 1L,
                startTimestamp = 1_750_000_000_000L,
                endTimestamp = 1_750_003_600_000L,
                origin = "Campinas",
                destination = "Jundiaí",
                startOdometer = 10100.0,
                endOdometer = 10160.0,
                purpose = "TRABALHO",
                ratePerKm = 1.10
            )
        )
        database.maintenanceDao().insert(
            com.example.database.entity.MaintenanceEntryEntity(
                id = 801L,
                vehicleId = 1L,
                timestamp = 1_750_000_000_000L,
                odometer = 10400.0,
                title = "Troca de Bobina",
                serviceType = "CORRECTIVE",
                workshop = "Oficina Sul",
                cost = 480.0,
                isCompleted = true,
                isCorrective = true,
                notes = "Falha repentina"
            )
        )
        database.maintenanceDao().insert(
            com.example.database.entity.MaintenanceEntryEntity(
                id = 802L,
                vehicleId = 1L,
                timestamp = 1_750_010_000_000L,
                odometer = 10450.0,
                title = "Higienização AC",
                serviceType = "PREVENTIVE",
                workshop = "Oficina Norte",
                cost = 120.0,
                isCompleted = true,
                isCorrective = false,
                notes = ""
            )
        )
        database.tollDao().insertEntry(
            TollEntryEntity(
                id = 901L,
                vehicleId = 1L,
                batchId = null,
                batchCode = "",
                sourcePdfName = "",
                passageTimestamp = 1_750_001_200_000L,
                dateText = "15/06/2025",
                timeText = "10:20",
                concessionaire = "CCR AutoBAn",
                highway = "SP-348",
                municipality = "",
                plaza = "Itupeva",
                paymentMethod = "PIX",
                entryOrigin = "MANUAL",
                amount = 13.40,
                isPaid = true,
                isReimbursable = true,
                isReimbursed = false,
                tripId = tripId
            )
        )

        val backupFile = backupManager.createManualBackup().getOrThrow()
        val rawJson = backupFile.readText()
        assertFalse(rawJson.contains("ocr_temp", ignoreCase = true))
        assertFalse(rawJson.contains("ticketImage", ignoreCase = true))
        assertFalse(rawJson.contains("photoUri", ignoreCase = true))

        val summary = backupManager.readBackupSummaryFromFile(backupFile).getOrThrow()
        assertEquals(10, summary.schemaVersion)
        assertEquals(2, summary.maintenanceCount)
        assertEquals(1, summary.tollEntriesCount)

        database.tollDao().clearAllEntries()
        database.maintenanceDao().clearAll()
        database.tripDao().clearAll()

        val restoreRes = backupManager.restoreBackup(backupFile)
        assertTrue("Restore v9 failed: ${restoreRes.exceptionOrNull()}", restoreRes.isSuccess)

        val restoredMaint = database.maintenanceDao().getAllListSync().sortedBy { it.id }
        assertEquals(2, restoredMaint.size)
        assertTrue(restoredMaint[0].isCorrective)
        assertEquals("Troca de Bobina", restoredMaint[0].title)
        assertFalse(restoredMaint[1].isCorrective)

        val restoredTolls = database.tollDao().getAllEntriesListSync()
        assertEquals(1, restoredTolls.size)
        val restoredManualToll = restoredTolls.single()
        assertNull(restoredManualToll.batchId)
        assertEquals("MANUAL", restoredManualToll.entryOrigin)
        assertEquals("Itupeva", restoredManualToll.plaza)
        assertEquals("PIX", restoredManualToll.paymentMethod)
        assertEquals(tripId, restoredManualToll.tripId)
    }

    @Test
    fun restoreBackup_legacyV8Json_preservesFinancialsAndAssignsDeterministicUuidV5AndPersonalScope() = runBlocking {
        val v8Json = """
        {
          "app": "AUTOVEX 2.0",
          "schema_version": 8,
          "timestamp": 1760000000000,
          "vehicle": {
            "id": 1,
            "brand": "Hyundai",
            "model": "Creta",
            "year": 2024,
            "plate": "V8T-0001",
            "initialOdometer": 10000.0,
            "currentOdometer": 12000.0
          },
          "fuel_entries": [
            {
              "id": 10,
              "vehicleId": 1,
              "timestamp": 1760001000000,
              "odometer": 11500.0,
              "liters": 40.0,
              "pricePerLiter": 5.80,
              "totalPrice": 232.0,
              "fuelType": "Gasolina Comum",
              "isFullTank": true
            }
          ],
          "trip_entries": [
            {
              "id": 20,
              "vehicleId": 1,
              "startTimestamp": 1760000000000,
              "endTimestamp": 1760003600000,
              "origin": "Campinas",
              "destination": "SP",
              "startOdometer": 11400.0,
              "endOdometer": 11500.0,
              "purpose": "TRABALHO",
              "ratePerKm": 1.35,
              "tollCost": 14.20
            }
          ],
          "revenue_entries": [
            {
              "id": 30,
              "vehicleId": 1,
              "category": "KM_REIMBURSEMENT",
              "description": "Reembolso KM V8",
              "totalAmount": 135.0,
              "receivedAmount": 60.0,
              "status": "PARCIALMENTE_RECEBIDA",
              "referenceDate": 1760000000000,
              "payer": "Empresa",
              "tripId": 20
            }
          ],
          "revenue_payments": [
            {
              "id": 40,
              "revenueId": 30,
              "amount": 60.0,
              "paymentDate": 1760005000000,
              "notes": "Parcial V8"
            }
          ]
        }
        """.trimIndent()

        val v8File = File(context.cacheDir, "compat_v8.json")
        v8File.writeText(v8Json)

        val res = backupManager.restoreBackup(v8File)
        assertTrue("Restore v8 failed: ${res.exceptionOrNull()}", res.isSuccess)

        val vehicle = database.vehicleDao().getVehicle()!!
        assertEquals(SyncUuidGenerator.deterministicUuidV5("vehicles", 1L), vehicle.syncUuid)

        val fuel = database.fuelDao().getAllEntriesListSync().single()
        assertEquals(ExpenseScope.PERSONAL, fuel.expenseScope)
        assertEquals(SyncUuidGenerator.deterministicUuidV5("fuel_entries", 10L), fuel.syncUuid)

        val trip = database.tripDao().getAllListSync().single()
        assertEquals(1.35, trip.ratePerKm, 0.0001)
        assertEquals(SyncUuidGenerator.deterministicUuidV5("trip_entries", 20L), trip.syncUuid)

        val rev = database.revenueDao().getAllRevenuesListSync().single()
        assertEquals(135.0, rev.totalAmount, 0.001)
        assertEquals(60.0, rev.receivedAmount, 0.001)
        assertEquals("PARCIALMENTE_RECEBIDA", rev.status)
        assertNull(rev.requestedAt)
        assertEquals(SyncUuidGenerator.deterministicUuidV5("revenue_entries", 30L), rev.syncUuid)

        val pay = database.revenueDao().getAllPaymentsSync().single()
        assertEquals(SyncUuidGenerator.deterministicUuidV5("revenue_payments", 40L), pay.syncUuid)

        // Seed automático de km_rate_configs (0.99) quando ausente no backup legado
        val kmRates = database.kmRateConfigDao().getAllListSync()
        assertEquals(1, kmRates.size)
        assertEquals(0.99, kmRates.single().ratePerKm, 0.0001)
        assertNull(kmRates.single().effectiveTo)
    }

    @Test
    fun restoreBackup_legacyV9PortableSafJson_preservesRatePerKmTollsRevenuesAndGeneratesDeterministicUuidV5() = runBlocking {
        val v9Json = """
        {
          "app": "AUTOVEX 2.0",
          "schema_version": 9,
          "timestamp": 1765000000000,
          "backup_type": "PORTABLE_SAF",
          "vehicle": {
            "id": 1,
            "brand": "Hyundai",
            "model": "Creta MotoE20",
            "year": 2024,
            "plate": "SAF-0009",
            "initialOdometer": 20000.0,
            "currentOdometer": 25000.0
          },
          "trip_entries": [
            {
              "id": 100,
              "vehicleId": 1,
              "startTimestamp": 1765000000000,
              "endTimestamp": 1765003600000,
              "origin": "Campinas",
              "destination": "Jundiaí",
              "startOdometer": 24900.0,
              "endOdometer": 24950.0,
              "purpose": "TRABALHO",
              "ratePerKm": 1.10,
              "tollCost": 14.20,
              "isResidence": false,
              "notes": ""
            }
          ],
          "toll_entries": [
            {
              "id": 200,
              "vehicleId": 1,
              "batchId": null,
              "batchCode": "",
              "sourcePdfName": "",
              "passageTimestamp": 1765001000000,
              "dateText": "10/11/2025",
              "timeText": "08:30",
              "concessionaire": "CCR AutoBAn",
              "highway": "SP-348",
              "municipality": "Jundiaí",
              "plaza": "Campo Limpo",
              "paymentMethod": "PIX",
              "entryOrigin": "MANUAL",
              "amount": 14.20,
              "isPaid": true,
              "isReimbursable": true,
              "isReimbursed": false,
              "reimbursedAt": null,
              "tripId": 100,
              "createdAt": 1765001000000,
              "updatedAt": 1765001000000
            },
            {
              "id": 201,
              "vehicleId": 1,
              "batchId": null,
              "batchCode": "",
              "sourcePdfName": "",
              "passageTimestamp": 1765001500000,
              "dateText": "10/11/2025",
              "timeText": "08:40",
              "concessionaire": "CCR AutoBAn",
              "highway": "SP-348",
              "municipality": "Jundiaí",
              "plaza": "Itupeva",
              "paymentMethod": "PIX",
              "entryOrigin": "MANUAL",
              "amount": 14.20,
              "isPaid": true,
              "isReimbursable": true,
              "isReimbursed": false,
              "reimbursedAt": null,
              "tripId": null,
              "createdAt": 1765001500000,
              "updatedAt": 1765001500000
            }
          ]
        }
        """.trimIndent()

        val res = backupManager.importBackupFromStream(
            inputStream = ByteArrayInputStream(v9Json.toByteArray(Charsets.UTF_8)),
            createSafetyBackupFirst = false
        )
        assertTrue("Restore v9 PORTABLE_SAF failed: ${res.exceptionOrNull()}", res.isSuccess)

        val tolls = database.tollDao().getAllEntriesListSync().sortedBy { it.id }
        assertEquals(2, tolls.size)
        assertEquals(TollAssociationStatus.ASSOCIATED, tolls[0].associationStatus)
        assertEquals(100L, tolls[0].tripId)
        assertEquals(TollAssociationStatus.UNASSOCIATED, tolls[1].associationStatus)
        assertNull(tolls[1].tripId)
        assertEquals(64, tolls[0].dedupKey.length)
        assertEquals(SyncUuidGenerator.deterministicUuidV5("toll_entries", 200L), tolls[0].syncUuid)
        assertEquals(SyncUuidGenerator.deterministicUuidV5("toll_entries", 201L), tolls[1].syncUuid)
        assertEquals(1.10, database.tripDao().getAllListSync().single().ratePerKm, 0.0001)
    }

    @Test
    fun backupAndRestore_v10PreservesSyncUuidsExpenseScopeWorkKmRateConfigsAndReimbursementRequestFields() = runBlocking {
        val now = 1_770_000_000_000L
        val customVehicleUuid = "aaaaaaaa-1111-4222-8333-444444444444"
        val customFuelUuid = "bbbbbbbb-1111-4222-8333-444444444444"
        val customRevUuid = "cccccccc-1111-4222-8333-444444444444"
        val customRateUuid = "dddddddd-1111-4222-8333-444444444444"

        database.vehicleDao().insertOrUpdate(
            VehicleEntity(
                id = 1L,
                brand = "Hyundai",
                model = "Creta V10",
                year = 2025,
                plate = "V10-2026",
                initialOdometer = 10000.0,
                currentOdometer = 15000.0,
                syncUuid = customVehicleUuid
            )
        )
        database.fuelDao().insert(
            FuelEntryEntity(
                id = 10L,
                vehicleId = 1L,
                timestamp = now,
                odometer = 15000.0,
                liters = 40.0,
                pricePerLiter = 6.0,
                totalPrice = 240.0,
                fuelType = "Gasolina Comum",
                syncUuid = customFuelUuid,
                expenseScope = ExpenseScope.WORK,
                updatedAt = now + 100L
            )
        )
        database.revenueDao().insertRevenue(
            RevenueEntryEntity(
                id = 20L,
                vehicleId = 1L,
                category = "KM_REIMBURSEMENT",
                description = "Reembolso Solicitado",
                totalAmount = 250.0,
                receivedAmount = 0.0,
                status = "PENDENTE",
                referenceDate = now,
                syncUuid = customRevUuid,
                requestedAt = now + 5000L,
                requestedAmount = 250.0,
                requestBatchCode = "REQ-2026-01"
            )
        )
        database.kmRateConfigDao().insert(
            KmRateConfigEntity(
                id = 1L,
                vehicleId = 1L,
                syncUuid = customRateUuid,
                ratePerKm = 1.25,
                effectiveFrom = now,
                effectiveTo = null,
                notes = "Reajuste 2026",
                createdAt = now,
                updatedAt = now
            )
        )

        val backupFile = backupManager.createManualBackup().getOrThrow()
        val summary = backupManager.readBackupSummaryFromFile(backupFile).getOrThrow()
        assertEquals(10, summary.schemaVersion)
        assertTrue(summary.integrityVerified)
        assertEquals(1, summary.kmRateConfigsCount)
        assertTrue(summary.unknownTopLevelFields.isEmpty())

        // Limpa todas as tabelas e restaura
        database.kmRateConfigDao().clearAll()
        database.revenueDao().clearAllRevenues()
        database.fuelDao().clearAll()
        database.vehicleDao().deleteVehicle()

        val restoreRes = backupManager.restoreBackup(backupFile)
        assertTrue("Restore v10 failed: ${restoreRes.exceptionOrNull()}", restoreRes.isSuccess)

        // UUIDs, expenseScope=WORK, km_rate_configs e campos de solicitação 100% preservados
        assertEquals(customVehicleUuid, database.vehicleDao().getVehicle()?.syncUuid)

        val restoredFuel = database.fuelDao().getAllEntriesListSync().single()
        assertEquals(customFuelUuid, restoredFuel.syncUuid)
        assertEquals(ExpenseScope.WORK, restoredFuel.expenseScope)

        val restoredRev = database.revenueDao().getAllRevenuesListSync().single()
        assertEquals(customRevUuid, restoredRev.syncUuid)
        assertEquals(now + 5000L, restoredRev.requestedAt)
        assertEquals(250.0, restoredRev.requestedAmount!!, 0.001)
        assertEquals("REQ-2026-01", restoredRev.requestBatchCode)

        val restoredRate = database.kmRateConfigDao().getAllListSync().single()
        assertEquals(customRateUuid, restoredRate.syncUuid)
        assertEquals(1.25, restoredRate.ratePerKm, 0.0001)
        assertEquals("Reajuste 2026", restoredRate.notes)
        assertNull(restoredRate.effectiveTo)
    }

    @Test
    fun validateBackup_v10RejectsTamperedSha256AndRecordCountsMismatch() = runBlocking {
        database.vehicleDao().insertOrUpdate(
            VehicleEntity(id = 1L, brand = "AUTOVEX", model = "Integrity", year = 2026, plate = "INT-0001")
        )
        database.fuelDao().insert(
            FuelEntryEntity(id = 1L, vehicleId = 1L, timestamp = 1000L, odometer = 1000.0, liters = 30.0, pricePerLiter = 6.0, totalPrice = 180.0, fuelType = "Gasolina Comum")
        )

        val validFile = backupManager.createManualBackup().getOrThrow()
        val validJson = JSONObject(validFile.readText(Charsets.UTF_8))

        // 1. Adultera um valor mantendo o integrity_sha256 antigo -> DEVE falhar
        val tamperedShaObj = JSONObject(validJson.toString())
        tamperedShaObj.getJSONObject("vehicle").put("model", "ADULTERADO")
        val tamperedShaFile = File(context.cacheDir, "tampered_sha_v10.json")
        tamperedShaFile.writeText(tamperedShaObj.toString(2))
        val shaResult = backupManager.restoreBackup(tamperedShaFile)
        assertTrue("SHA-256 adulterado deve falhar na restauração", shaResult.isFailure)
        assertTrue(shaResult.exceptionOrNull()?.message?.contains("SHA-256", ignoreCase = true) == true)

        // 2. Adultera record_counts (sem integrity_sha256) -> DEVE falhar na validação de contagens
        val tamperedCountsObj = JSONObject(validJson.toString())
        tamperedCountsObj.remove("integrity_sha256")
        tamperedCountsObj.getJSONObject("record_counts").put("fuel_entries", 99)
        val tamperedCountsFile = File(context.cacheDir, "tampered_counts_v10.json")
        tamperedCountsFile.writeText(tamperedCountsObj.toString(2))
        val countsResult = backupManager.restoreBackup(tamperedCountsFile)
        assertTrue("Divergência em record_counts deve falhar na restauração", countsResult.isFailure)
        assertTrue(
            "Mensagem esperada deveria indicar contagem divergente, mas foi: ${countsResult.exceptionOrNull()?.message}",
            countsResult.exceptionOrNull()?.message?.contains("contagem divergente", ignoreCase = true) == true
        )

        // Banco original permanece intocado
        assertEquals("Integrity", database.vehicleDao().getVehicle()?.model)
    }

    @Test
    fun readBackupSummary_diagnosesUnknownTopLevelFieldsWithoutSilentlyDiscarding() = runBlocking {
        database.vehicleDao().insertOrUpdate(
            VehicleEntity(id = 1L, brand = "AUTOVEX", model = "Diag", year = 2026, plate = "DIA-0001")
        )
        val validFile = backupManager.createManualBackup().getOrThrow()
        val jsonObj = JSONObject(validFile.readText(Charsets.UTF_8)).apply {
            put("future_extra_block", JSONObject().put("k", "v"))
            put("another_unknown_field", org.json.JSONArray(listOf(1, 2, 3)))
        }
        // Recalcula integrity_sha256 válido sobre o payload contendo campos desconhecidos
        val updatedSha = backupManager.computePayloadIntegritySha256(jsonObj)
        jsonObj.put("integrity_sha256", updatedSha)

        val preview = backupManager.readBackupSummaryFromStream(
            ByteArrayInputStream(jsonObj.toString(2).toByteArray(Charsets.UTF_8))
        ).getOrThrow()

        assertTrue(preview.integrityVerified)
        assertEquals(
            listOf("another_unknown_field", "future_extra_block"),
            preview.unknownTopLevelFields
        )
    }

    @Test
    fun restoreBackup_literalFrozenV10PortableSaf_preservesHistoricalUuidsAndAssignsV4ToPlansAndHistory() = runBlocking {
        val histVehicleUuid = "11111111-1111-5111-8111-111111111111"
        val histFuelUuid = "22222222-2222-5222-8222-222222222222"
        val v10Json = """
        {
          "app": "AUTOVEX 2.0",
          "schema_version": 10,
          "room_db_version": 11,
          "backup_type": "PORTABLE_SAF",
          "timestamp": 1771000000000,
          "vehicle": {
            "id": 1,
            "brand": "Hyundai",
            "model": "Creta V10 Frozen",
            "year": 2025,
            "plate": "V10F-001",
            "initialOdometer": 10000.0,
            "currentOdometer": 12000.0,
            "syncUuid": "$histVehicleUuid"
          },
          "fuel_entries": [
            {
              "id": 10,
              "vehicleId": 1,
              "timestamp": 1771000100000,
              "odometer": 12000.0,
              "liters": 40.0,
              "pricePerLiter": 6.0,
              "totalPrice": 240.0,
              "fuelType": "Gasolina Comum",
              "isFullTank": true,
              "syncUuid": "$histFuelUuid",
              "expenseScope": "WORK",
              "updatedAt": 1771000100000
            }
          ],
          "maintenance_plans": [
            {
              "id": 1,
              "vehicleId": 1,
              "itemKey": "ENGINE_OIL",
              "name": "Troca de óleo do motor",
              "isCustom": false,
              "criterion": "KM",
              "intervalKm": 10000.0,
              "nextDueKm": 20000.0,
              "notes": "",
              "createdAt": 1771000000000,
              "updatedAt": 1771000000000
            }
          ],
          "toll_import_batches": [
            {
              "id": 1,
              "vehicleId": 1,
              "batchCode": "VEL-V10",
              "sourceFileName": "v10.pdf",
              "sourceFileSha256": "sha_v10",
              "storedPdfPath": "",
              "weekStartMs": 1771000000000,
              "weekEndMs": 1771604800000,
              "weekLabel": "Sem V10",
              "pageCount": 1,
              "importedAt": 1771000000000
            }
          ],
          "toll_entries": [
            {
              "id": 1,
              "vehicleId": 1,
              "batchId": 1,
              "batchCode": "VEL-V10",
              "sourcePdfName": "v10.pdf",
              "passageTimestamp": 1771000200000,
              "dateText": "01/02/2026",
              "timeText": "10:00",
              "concessionaire": "CCR",
              "highway": "SP-348",
              "municipality": "Jundiaí",
              "amount": 14.20,
              "isPaid": true,
              "isReimbursable": true,
              "isReimbursed": true,
              "reimbursedAt": 1771000300000,
              "createdAt": 1771000200000,
              "updatedAt": 1771000300000
            }
          ],
            "toll_reimbursement_history": [
            {
              "id": 1,
              "vehicleId": 1,
              "batchId": 1,
              "tollEntryId": 1,
              "batchCode": "VEL-V10",
              "sourcePdfName": "v10.pdf",
              "passageDateText": "01/02/2026",
              "passageTimeText": "10:00",
              "concessionaire": "CCR",
              "amount": 14.20,
              "previousReimbursed": false,
              "newReimbursed": true,
              "operationType": "INDIVIDUAL",
              "changedAt": 1771000300000
            }
          ],
          "record_counts": {
            "vehicles": 1,
            "fuel_entries": 1,
            "maintenance_plans": 1,
            "toll_import_batches": 1,
            "toll_entries": 1,
            "toll_reimbursement_history": 1
          }
        }
        """.trimIndent()

        val v10JsonObj = JSONObject(v10Json).apply {
            put("integrity_sha256", backupManager.computePayloadIntegritySha256(this))
        }

        val result = backupManager.importBackupFromStream(
            inputStream = ByteArrayInputStream(v10JsonObj.toString(2).toByteArray(Charsets.UTF_8)),
            createSafetyBackupFirst = false
        )
        assertTrue("Restore v10 literal failed: ${result.exceptionOrNull()}", result.isSuccess)

        val vehicle = database.vehicleDao().getVehicle()!!
        assertEquals(histVehicleUuid, vehicle.syncUuid)
        assertEquals(com.example.database.SyncUuidStrategy.HISTORICAL_UNVERIFIED_ORIGIN, vehicle.syncUuidStrategy)

        val fuel = database.fuelDao().getAllEntriesListSync().single()
        assertEquals(histFuelUuid, fuel.syncUuid)
        assertEquals(com.example.database.SyncUuidStrategy.HISTORICAL_UNVERIFIED_ORIGIN, fuel.syncUuidStrategy)
        assertEquals(ExpenseScope.WORK, fuel.expenseScope)

        val plan = database.maintenancePlanDao().getAllListSync().single()
        assertTrue(SyncUuidGenerator.isValidUuidV4(plan.syncUuid))
        assertEquals(com.example.database.SyncUuidStrategy.MIGRATION_ASSIGNED_V4, plan.syncUuidStrategy)

        val hist = database.tollDao().getAllReimbursementHistoryListSync().single()
        assertTrue(SyncUuidGenerator.isValidUuidV4(hist.syncUuid))
        assertEquals(com.example.database.SyncUuidStrategy.MIGRATION_ASSIGNED_V4, hist.syncUuidStrategy)
        assertEquals(1771000300000L, hist.updatedAt)
    }

    @Test
    fun backupAndRestore_v11RoundTripPreservesStrategiesDeletedAtPlansHistoryAndManualTollPreferencesAndResetsTransientAdxState() = runBlocking {
        val now = 1_780_000_000_000L
        val vehicleUuid = SyncUuidGenerator.newUuid()
        val planUuid = SyncUuidGenerator.newUuid()
        val histUuid = SyncUuidGenerator.newUuid()

        database.vehicleDao().insertOrUpdate(
            VehicleEntity(
                id = 1L,
                brand = "Hyundai",
                model = "Creta V11",
                year = 2026,
                plate = "V11-2026",
                initialOdometer = 10000.0,
                currentOdometer = 15000.0,
                syncUuid = vehicleUuid,
                syncUuidStrategy = com.example.database.SyncUuidStrategy.PERSISTED_UUID_V4,
                deletedAt = null
            )
        )
        database.maintenancePlanDao().insert(
            MaintenancePlanEntity(
                id = 1L,
                vehicleId = 1L,
                itemKey = "ENGINE_OIL",
                name = "Óleo",
                criterion = "KM",
                intervalKm = 10000.0,
                syncUuid = planUuid,
                syncUuidStrategy = com.example.database.SyncUuidStrategy.MIGRATION_ASSIGNED_V4,
                deletedAt = now + 500L,
                createdAt = now,
                updatedAt = now + 500L
            )
        )
        database.tollDao().insertEntry(
            TollEntryEntity(
                id = 1L,
                vehicleId = 1L,
                passageTimestamp = now,
                dateText = "10/03/2026",
                timeText = "09:00",
                concessionaire = "CCR",
                highway = "SP-348",
                municipality = "Jundiaí",
                amount = 14.20,
                isPaid = true,
                isReimbursable = true,
                isReimbursed = true,
                reimbursedAt = now + 1000L,
                createdAt = now,
                updatedAt = now + 1000L
            )
        )
        database.tollDao().insertReimbursementHistory(
            TollReimbursementHistoryEntity(
                id = 1L,
                vehicleId = 1L,
                batchId = null,
                tollEntryId = 1L,
                batchCode = "",
                sourcePdfName = "",
                passageDateText = "10/03/2026",
                passageTimeText = "09:00",
                concessionaire = "CCR",
                amount = 14.20,
                previousReimbursed = false,
                newReimbursed = true,
                operationType = "INDIVIDUAL",
                changedAt = now + 1000L,
                syncUuid = histUuid,
                syncUuidStrategy = com.example.database.SyncUuidStrategy.HISTORICAL_UNVERIFIED_ORIGIN,
                updatedAt = now + 2000L,
                deletedAt = now + 3000L
            )
        )
        preferencesManager.setTollManuallyAssigned(1L, true)
        preferencesManager.setTollManuallyAssigned(99L, true)

        // Cria estado ADX pré-existente antes da restauração
        val adxDao = database.adxDao()
        val oldDeviceUuid = SyncUuidGenerator.newUuid()
        val oldEpochUuid = SyncUuidGenerator.newUuid()
        adxDao.upsertCursorState(
            com.example.database.entity.AdxCursorStateEntity(
                id = 1,
                deviceInstanceUuid = oldDeviceUuid,
                syncEpochUuid = oldEpochUuid,
                lastConfirmedChangeSeq = 42L,
                lastExportedChangeSeq = 50L,
                lastFullExportAt = now - 5000L,
                lastIncrementalExportAt = now - 1000L,
                lastReceiptAt = now - 500L
            )
        )
        val seq = adxDao.insertTxLog(
            com.example.database.entity.AdxTxLogEntity(
                txOrigin = "USER",
                createdAt = now,
                txStatus = "COMMITTED"
            )
        )
        adxDao.insertOutboxItems(
            listOf(
                com.example.database.entity.AdxOutboxItemEntity(
                    changeId = SyncUuidGenerator.newUuid(),
                    changeSeq = seq,
                    entityType = "vehicles",
                    entitySyncUuid = vehicleUuid,
                    operation = "UPSERT",
                    itemDigestSha256 = "a".repeat(64)
                )
            )
        )
        adxDao.insertTombstones(
            listOf(
                com.example.database.entity.AdxTombstoneEntity(
                    changeId = SyncUuidGenerator.newUuid(),
                    changeSeq = seq,
                    entityType = "fuel_entries",
                    entitySyncUuid = SyncUuidGenerator.newUuid(),
                    deletedAt = now,
                    itemDigestSha256 = "b".repeat(64)
                )
            )
        )
        adxDao.insertConsumedReceipt(
            com.example.database.entity.AdxConsumedReceiptEntity(
                receiptId = SyncUuidGenerator.newUuid(),
                packageId = SyncUuidGenerator.newUuid(),
                peerDeviceUuid = SyncUuidGenerator.newUuid(),
                peerKeyFingerprint = "c".repeat(64),
                receiptRootSha256 = "d".repeat(64),
                consumedAt = now
            )
        )
        val pairingKey = com.example.database.entity.AdxPairingKeyEntity(
            keyId = SyncUuidGenerator.newUuid(),
            role = "PEER_VERIFICATION",
            algorithm = "ECDSA_P256",
            publicKeySpkiBase64 = "MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAEtest",
            fingerprintSha256 = "e".repeat(64),
            keystoreAlias = null,
            pairedAt = now,
            revokedAt = null
        )
        adxDao.upsertPairingKey(pairingKey)

        val backupFile = backupManager.createManualBackup().getOrThrow()
        val json = JSONObject(backupFile.readText(Charsets.UTF_8))
        assertEquals(10, json.getInt("schema_version"))
        assertEquals(12, json.getInt("room_db_version"))
        assertEquals(
            setOf("1", "99"),
            json.getJSONObject("preferences").getJSONArray("manual_toll_assignments").let { arr ->
                buildSet { for (i in 0 until arr.length()) add(arr.getString(i)) }
            }
        )

        // Modifica preferências locais antes de restaurar
        preferencesManager.restoreManualTollAssignments(setOf(555L))

        val restoreResult = backupManager.restoreBackup(backupFile)
        assertTrue("Restore v11 failed: ${restoreResult.exceptionOrNull()}", restoreResult.isSuccess)

        val restoredPlan = database.maintenancePlanDao().getAllListSync().single()
        assertEquals(planUuid, restoredPlan.syncUuid)
        assertEquals(com.example.database.SyncUuidStrategy.MIGRATION_ASSIGNED_V4, restoredPlan.syncUuidStrategy)
        assertEquals(now + 500L, restoredPlan.deletedAt)

        val restoredHistory = database.tollDao().getAllReimbursementHistoryListSync().single()
        assertEquals(histUuid, restoredHistory.syncUuid)
        assertEquals(com.example.database.SyncUuidStrategy.HISTORICAL_UNVERIFIED_ORIGIN, restoredHistory.syncUuidStrategy)
        assertEquals(now + 2000L, restoredHistory.updatedAt)
        assertEquals(now + 3000L, restoredHistory.deletedAt)

        assertEquals(setOf(1L, 99L), preferencesManager.manuallyAssignedTollIds.first())

        // Estado ADX transitório deve ter sido zerado, epoch rotacionado, deviceUuid e pairing_keys preservados
        assertTrue(adxDao.getAllTxLogsSync().isEmpty())
        assertTrue(adxDao.getAllOutboxItemsSync().isEmpty())
        assertTrue(adxDao.getAllTombstonesSync().isEmpty())
        assertTrue(adxDao.getAllConsumedReceiptsSync().isEmpty())
        assertEquals(listOf(pairingKey), adxDao.getAllPairingKeysSync())

        val cursorAfterRestore = adxDao.getCursorState()!!
        assertEquals(oldDeviceUuid, cursorAfterRestore.deviceInstanceUuid)
        assertTrue(SyncUuidGenerator.isValidUuidV4(cursorAfterRestore.syncEpochUuid))
        assertTrue(cursorAfterRestore.syncEpochUuid != oldEpochUuid)
        assertEquals(0L, cursorAfterRestore.lastConfirmedChangeSeq)
        assertEquals(0L, cursorAfterRestore.lastExportedChangeSeq)
        assertNull(cursorAfterRestore.lastFullExportAt)
        assertNull(cursorAfterRestore.lastIncrementalExportAt)
        assertNull(cursorAfterRestore.lastReceiptAt)
    }
}

