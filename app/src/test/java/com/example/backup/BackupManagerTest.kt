package com.example.backup

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.datastore.PreferencesManager
import com.example.database.AutovexDatabase
import com.example.database.entity.AlertRecordEntity
import com.example.database.entity.FinancialEntryEntity
import com.example.database.entity.FuelEntryEntity
import com.example.database.entity.MaintenanceEntryEntity
import com.example.database.entity.MaintenancePlanEntity
import com.example.database.entity.MeasurementEntity
import com.example.database.entity.TollEntryEntity
import com.example.database.entity.TollImportBatchEntity
import com.example.database.entity.TollReimbursementHistoryEntity
import com.example.database.entity.TripEntryEntity
import com.example.database.entity.VehicleEntity
import com.example.domain.model.DefaultMaintenanceCatalog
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
@Config(sdk = [34], application = Application::class)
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
        assertTrue(jsonText.contains("\"schema_version\": 8"))
        assertTrue(jsonText.contains("\"maintenance_plans\""))
        assertTrue(jsonText.contains("\"alert_records\""))
        assertTrue(jsonText.contains("\"toll_import_batches\""))
        assertTrue(jsonText.contains("\"toll_entries\""))
        assertTrue(jsonText.contains("\"toll_reimbursement_history\""))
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
        assertEquals(8, preview.schemaVersion)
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
        assertEquals(9, summary.schemaVersion)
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
        assertEquals(9, preview.schemaVersion)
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
        assertEquals(9, summary.schemaVersion)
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
}
