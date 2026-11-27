package com.example.adx

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.datastore.PreferencesManager
import com.example.data.repository.FuelRepositoryImpl
import com.example.data.repository.MaintenanceRepositoryImpl
import com.example.data.repository.MeasurementRepositoryImpl
import com.example.data.repository.RevenueRepositoryImpl
import com.example.data.repository.TollRepositoryImpl
import com.example.data.repository.VehicleRepositoryImpl
import com.example.database.AutovexDatabase
import com.example.database.entity.FuelEntryEntity
import com.example.database.entity.MeasurementEntity
import com.example.database.entity.TollEntryEntity
import com.example.database.entity.TollImportBatchEntity
import com.example.domain.model.Vehicle
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class AdxOutboxCaptureTest {

    private lateinit var context: Context
    private lateinit var database: AutovexDatabase
    private lateinit var prefs: PreferencesManager

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, AutovexDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        prefs = PreferencesManager(context)
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun repositoryMutations_recordMonotonicOutbox_incrementRecordVersion_andCaptureCascadeTombstones() = runBlocking {
        val vehicleRepo = VehicleRepositoryImpl(database, prefs)
        val fuelRepo = FuelRepositoryImpl(database)
        val maintenanceRepo = MaintenanceRepositoryImpl(database)
        val tollRepo = TollRepositoryImpl(context, database, prefs)
        val revenueRepo = RevenueRepositoryImpl(database)
        val measurementRepo = MeasurementRepositoryImpl(database)

        // 1. Create & Update Vehicle -> recordVersion 1 then 2
        vehicleRepo.saveVehicle(
            Vehicle(id = 1L, brand = "Jeep", model = "Compass", year = 2025, plate = "OUT-1000", initialOdometer = 1000.0, currentOdometer = 1000.0)
        )
        val v1 = vehicleRepo.getVehicle()!!
        vehicleRepo.saveVehicle(v1.copy(currentOdometer = 1500.0))

        val vehicleItems = database.adxDao().getAllOutboxItemsSync().filter { it.entityType == AdxProtocol.ENTITY_VEHICLES }
        assertEquals(2, vehicleItems.size)
        assertEquals(AdxProtocol.OP_CREATE, vehicleItems[0].operation)
        assertEquals(1, vehicleItems[0].recordVersion)
        assertEquals(AdxProtocol.OP_UPDATE, vehicleItems[1].operation)
        assertEquals(2, vehicleItems[1].recordVersion)
        assertTrue(vehicleItems[1].changeSeq > vehicleItems[0].changeSeq)

        // 2. Entidade excluída (measurement_entries) NÃO grava outbox
        val countBeforeMeasurement = database.adxDao().getAllOutboxItemsSync().size
        measurementRepo.addMeasurement(
            MeasurementEntity(
                timestamp = 1_700_000_000_000L,
                odometer = 1500.0,
                measurementType = "TIRE_PRESSURE",
                componentId = "TIRE_FL",
                value = 34.0,
                unit = "PSI"
            )
        )
        assertEquals(countBeforeMeasurement, database.adxDao().getAllOutboxItemsSync().size)

        // 3. Maintenance CREATE espelha financial_entries; DELETE gera tombstones para manutenção e espelho financeiro
        val maintId = maintenanceRepo.addAdditionalMaintenanceEntry(
            title = "Pastilhas",
            completedDate = 1_700_001_000_000L,
            completedKm = 1500.0,
            paidValue = 480.0,
            workshop = "Oficina A",
            notes = "",
            isCorrective = false
        )
        maintenanceRepo.deleteMaintenanceEntry(maintId)

        val maintTombstones = database.adxDao().getAllTombstonesSync().filter {
            it.entityType == AdxProtocol.ENTITY_MAINTENANCE_ENTRIES || it.entityType == AdxProtocol.ENTITY_FINANCIAL_ENTRIES
        }
        assertEquals(2, maintTombstones.size)

        // 4. Cascata em lote de pedágio: batch -> entries -> reimbursement_history
        val batchId = database.tollDao().insertBatch(
            TollImportBatchEntity(
                vehicleId = 1L,
                batchCode = "LOTE-TEST-01",
                sourceFileName = "extrato.pdf",
                sourceFileSha256 = "f".repeat(64),
                weekStartMs = 1_700_000_000_000L,
                weekEndMs = 1_700_600_000_000L,
                weekLabel = "S1",
                pageCount = 1,
                importedAt = 1_700_000_000_000L
            )
        )
        val tollEntryId = database.tollDao().insertEntry(
            TollEntryEntity(
                vehicleId = 1L,
                batchId = batchId,
                batchCode = "LOTE-TEST-01",
                sourcePdfName = "extrato.pdf",
                passageTimestamp = 1_700_002_000_000L,
                dateText = "01/02/2026",
                timeText = "09:15",
                concessionaire = "CCR",
                highway = "SP-280",
                municipality = "Osasco",
                plaza = "Osasco",
                amount = 19.50,
                isPaid = true,
                isReimbursable = true,
                isReimbursed = false,
                dedupKey = "DEDUP-TEST-1"
            )
        )
        tollRepo.markBatchPendingReimbursed(batchId).getOrThrow()
        assertTrue(database.tollDao().getAllReimbursementHistoryListSync().any { it.tollEntryId == tollEntryId })

        tollRepo.deleteTollBatch(batchId).getOrThrow()

        val tollTombstoneTypes = database.adxDao().getAllTombstonesSync().map { it.entityType }.toSet()
        assertTrue(AdxProtocol.ENTITY_TOLL_IMPORT_BATCHES in tollTombstoneTypes)
        assertTrue(AdxProtocol.ENTITY_TOLL_ENTRIES in tollTombstoneTypes)
        assertTrue(AdxProtocol.ENTITY_TOLL_REIMBURSEMENT_HISTORY in tollTombstoneTypes)

        // 5. Receita e pagamento: estorno de pagamento gera tombstone em revenue_payments;
        // exclusão de receita sem pagamentos gera tombstone em revenue_entries
        val revId = revenueRepo.saveManualRevenue(
            id = null,
            category = "CONTRATO",
            description = "Contrato Mensal",
            totalAmount = 500.0,
            referenceDate = 1_700_010_000_000L,
            payer = "Empresa X",
            notes = ""
        ).getOrThrow()
        revenueRepo.recordPayment(revId, 250.0, 1_700_011_000_000L, "Parc 1").getOrThrow()
        val paymentId = revenueRepo.getAllPaymentsSync().first { it.revenueId == revId }.id
        revenueRepo.deletePayment(paymentId).getOrThrow()
        revenueRepo.deleteRevenue(revId).getOrThrow()

        val revTombstoneTypes = database.adxDao().getAllTombstonesSync().map { it.entityType }.toSet()
        assertTrue(AdxProtocol.ENTITY_REVENUE_ENTRIES in revTombstoneTypes)
        assertTrue(AdxProtocol.ENTITY_REVENUE_PAYMENTS in revTombstoneTypes)

        // 6. Valida unicidade de changeId e monotonicidade global de changeSeq
        val allOutbox = database.adxDao().getAllOutboxItemsSync()
        val changeIds = allOutbox.map { it.changeId }
        assertEquals(changeIds.size, changeIds.toSet().size)
        var prev = 0L
        allOutbox.forEach { item ->
            assertTrue("changeSeq fora de ordem: ${item.changeSeq} < $prev", item.changeSeq >= prev)
            assertEquals(64, item.itemDigestSha256.length)
            prev = item.changeSeq
        }
        val allTxLogs = database.adxDao().getAllTxLogsSync()
        var prevTx = 0L
        allTxLogs.forEach { tx ->
            assertTrue("tx_log changeSeq não estritamente crescente: ${tx.changeSeq} <= $prevTx", tx.changeSeq > prevTx)
            prevTx = tx.changeSeq
        }

        // Fuel delete também grava tombstone
        val fId = fuelRepo.addFuelEntry(
            FuelEntryEntity(
                vehicleId = 1L,
                timestamp = 1_700_020_000_000L,
                odometer = 1600.0,
                liters = 20.0,
                pricePerLiter = 6.0,
                totalPrice = 120.0,
                fuelType = "Gasolina Comum",
                isFullTank = false
            )
        )
        fuelRepo.deleteFuelEntry(fId)
        assertTrue(database.adxDao().getAllTombstonesSync().any { it.entityType == AdxProtocol.ENTITY_FUEL_ENTRIES })
    }
}
