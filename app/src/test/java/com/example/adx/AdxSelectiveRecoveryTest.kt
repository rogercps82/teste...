package com.example.adx

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.constants.AppConstants
import com.example.core.datastore.PreferencesManager
import com.example.data.repository.TripRepositoryImpl
import com.example.database.AutovexDatabase
import com.example.database.SyncUuidGenerator
import com.example.database.SyncUuidStrategy
import com.example.database.TollAssociationStatus
import com.example.database.TollDedupKeyGenerator
import com.example.database.entity.FuelEntryEntity
import com.example.database.entity.KmRateConfigEntity
import com.example.database.entity.RevenueEntryEntity
import com.example.database.entity.TollEntryEntity
import com.example.database.entity.TollImportBatchEntity
import com.example.database.entity.TripEntryEntity
import com.example.database.entity.VehicleEntity
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.TreeMap
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class AdxSelectiveRecoveryTest {

    private lateinit var context: Context
    private lateinit var database: AutovexDatabase
    private lateinit var recoveryManager: AdxSelectiveRecoveryManager
    private lateinit var tempDir: File

    // Timestamps fixos representativos de 03/12/2026 e 04/12/2026 (America/Sao_Paulo -03:00)
    private val dec03StartTs = 1_796_295_600_000L // 2026-12-03
    private val dec03EndTs = 1_796_299_200_000L
    private val dec04Trip1StartTs = 1_796_383_920_000L // 2026-12-04 08:32
    private val dec04Toll1Ts = 1_796_385_420_000L // 2026-12-04 08:57
    private val dec04Trip1EndTs = 1_796_394_600_000L // 2026-12-04 11:30
    private val dec04Trip2StartTs = 1_796_394_600_000L // 2026-12-04 11:30
    private val dec04Toll2Ts = 1_796_396_880_000L // 2026-12-04 12:08
    private val dec04Trip2EndTs = 1_796_398_080_000L // 2026-12-04 12:28

    private val dec03TripUuid = "11111111-1111-4111-8111-111111111101"
    private val dec03TollUuid = "22222222-2222-4222-8222-222222222201"
    private val dec03RevUuid = "33333333-3333-4333-8333-333333333301"
    private val unlistedDec04ExtraTripUuid = "aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa"
    private val unlistedBatchOtherTollUuid = "bbbbbbbb-bbbb-4bbb-8bbb-bbbbbbbbbbbb"

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, AutovexDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        recoveryManager = AdxSelectiveRecoveryManager(context, database)
        tempDir = File(context.cacheDir, "adx_sel_rec_test_${System.nanoTime()}").apply { mkdirs() }
    }

    @After
    fun tearDown() {
        database.close()
        tempDir.deleteRecursively()
    }

    private suspend fun seedBaseRestoredDatabase(
        includeVehicle: Boolean = true,
        includeKmRate: Boolean = true,
        includeBatch: Boolean = true,
        includeDec03Historical: Boolean = true
    ) {
        if (includeVehicle) {
            database.vehicleDao().insertOrUpdate(
                VehicleEntity(
                    id = AppConstants.SINGLE_VEHICLE_ID,
                    brand = "Toyota",
                    model = "Corolla Hybrid",
                    year = 2024,
                    plate = "AUT-2026",
                    vin = "9BRBL3HE0P0000001",
                    fuelType = "FLEX",
                    tankCapacityLiters = 43.0,
                    initialOdometer = 200000.0,
                    currentOdometer = 233728.0,
                    notes = "Base restaurada via PORTABLE_SAF",
                    createdAt = dec03StartTs - 86_400_000L,
                    updatedAt = dec03EndTs,
                    syncUuid = AdxSelectiveRecoverySpec.VEHICLE_UUID,
                    syncUuidStrategy = SyncUuidStrategy.PERSISTED_UUID_V4
                )
            )
        }
        if (includeVehicle && includeKmRate) {
            database.kmRateConfigDao().insert(
                KmRateConfigEntity(
                    id = 0L,
                    vehicleId = AppConstants.SINGLE_VEHICLE_ID,
                    syncUuid = AdxSelectiveRecoverySpec.KM_RATE_CONFIG_UUID,
                    syncUuidStrategy = SyncUuidStrategy.PERSISTED_UUID_V4,
                    ratePerKm = 0.99,
                    effectiveFrom = 0L,
                    effectiveTo = null,
                    notes = "Tarifa vigente R$ 0,99/km",
                    createdAt = dec03StartTs - 86_400_000L,
                    updatedAt = dec03StartTs - 86_400_000L
                )
            )
        }
        var batchId = 0L
        if (includeVehicle && includeBatch) {
            batchId = database.tollDao().insertBatch(
                TollImportBatchEntity(
                    id = 0L,
                    vehicleId = AppConstants.SINGLE_VEHICLE_ID,
                    batchCode = "VELOE-2026-12-S1",
                    sourceFileName = "extrato_veloe_dez_s1.pdf",
                    sourceFileSha256 = "a".repeat(64),
                    weekStartMs = dec03StartTs - 86_400_000L * 3,
                    weekEndMs = dec04Trip2EndTs + 86_400_000L,
                    weekLabel = "30/11/2026 - 06/12/2026",
                    pageCount = 2,
                    importedAt = dec04Trip2EndTs + 3_600_000L,
                    reportedTotalAmount = 35.08,
                    reportedTotalLabel = "R$ 35,08",
                    syncUuid = AdxSelectiveRecoverySpec.VELOE_BATCH_UUID,
                    syncUuidStrategy = SyncUuidStrategy.PERSISTED_UUID_V4,
                    updatedAt = dec04Trip2EndTs + 3_600_000L
                )
            )
        }
        if (includeVehicle && includeDec03Historical) {
            val dec03TripId = database.tripDao().insert(
                TripEntryEntity(
                    id = 0L,
                    vehicleId = AppConstants.SINGLE_VEHICLE_ID,
                    startTimestamp = dec03StartTs,
                    endTimestamp = dec03EndTs,
                    origin = "CAMPINAS",
                    destination = "PAULINIA",
                    startOdometer = 233525.0,
                    endOdometer = 233575.0,
                    purpose = "TRABALHO",
                    ratePerKm = 0.99,
                    tollCost = 0.0,
                    notes = "Histórico 03/12",
                    syncUuid = dec03TripUuid,
                    syncUuidStrategy = SyncUuidStrategy.PERSISTED_UUID_V4,
                    createdAt = dec03StartTs,
                    updatedAt = dec03EndTs
                )
            )
            if (batchId > 0L) {
                database.tollDao().insertEntry(
                    TollEntryEntity(
                        id = 0L,
                        vehicleId = AppConstants.SINGLE_VEHICLE_ID,
                        batchId = batchId,
                        batchCode = "VELOE-2026-12-S1",
                        sourcePdfName = "extrato_veloe_dez_s1.pdf",
                        passageTimestamp = dec03StartTs + 1_200_000L,
                        dateText = "03/12/2026",
                        timeText = "09:20",
                        concessionaire = "ROTA DAS BANDEIRAS",
                        highway = "SP332",
                        municipality = "PAULINIA",
                        amount = 9.20,
                        isPaid = true,
                        isReimbursable = true,
                        isReimbursed = false,
                        tripId = dec03TripId,
                        entryOrigin = "VELOE_IMPORT",
                        syncUuid = dec03TollUuid,
                        syncUuidStrategy = SyncUuidStrategy.PERSISTED_UUID_V4,
                        dedupKey = "dec03-dedup-key",
                        associationStatus = TollAssociationStatus.ASSOCIATED,
                        createdAt = dec03EndTs,
                        updatedAt = dec03EndTs
                    )
                )
            }
            database.revenueDao().insertRevenue(
                RevenueEntryEntity(
                    id = 0L,
                    vehicleId = AppConstants.SINGLE_VEHICLE_ID,
                    category = "KM_REIMBURSEMENT",
                    description = "Reembolso KM: CAMPINAS -> PAULINIA (50.0 km)",
                    totalAmount = 49.50,
                    receivedAmount = 0.0,
                    status = "PENDENTE",
                    referenceDate = dec03StartTs,
                    payer = "Empresa",
                    notes = "Histórico 03/12",
                    tripId = dec03TripId,
                    createdAt = dec03EndTs,
                    updatedAt = dec03EndTs,
                    syncUuid = dec03RevUuid,
                    syncUuidStrategy = SyncUuidStrategy.PERSISTED_UUID_V4
                )
            )
            database.fuelDao().insert(
                FuelEntryEntity(
                    id = 0L,
                    vehicleId = AppConstants.SINGLE_VEHICLE_ID,
                    timestamp = dec03StartTs - 3_600_000L,
                    odometer = 233520.0,
                    liters = 35.0,
                    pricePerLiter = 5.89,
                    totalPrice = 206.15,
                    fuelType = "Gasolina Comum",
                    isFullTank = true,
                    syncUuid = SyncUuidGenerator.newUuid()
                )
            )
        }
    }

    /**
     * Constrói um pacote `.adx` FULL autêntico usando o próprio [AdxPackageExporter] sobre
     * uma base completa temporária contendo os registros históricos de 03/12, os 8 registros
     * autorizados de 04/12 e também registros extras fora da allowlist (para comprovar
     * isolamento estrito).
     */
    private suspend fun buildFullAdxPackageFile(includeExtraUnlisted: Boolean = true): File {
        val exportDb = Room.inMemoryDatabaseBuilder(context, AutovexDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            exportDb.vehicleDao().insertOrUpdate(
                VehicleEntity(
                    id = AppConstants.SINGLE_VEHICLE_ID,
                    brand = "Toyota",
                    model = "Corolla Hybrid",
                    year = 2024,
                    plate = "AUT-2026",
                    vin = "9BRBL3HE0P0000001",
                    fuelType = "FLEX",
                    tankCapacityLiters = 43.0,
                    initialOdometer = 200000.0,
                    currentOdometer = 233728.0,
                    notes = "Base exportada originalmente",
                    createdAt = dec03StartTs - 86_400_000L,
                    updatedAt = dec04Trip2EndTs,
                    syncUuid = AdxSelectiveRecoverySpec.VEHICLE_UUID,
                    syncUuidStrategy = SyncUuidStrategy.PERSISTED_UUID_V4
                )
            )
            exportDb.kmRateConfigDao().insert(
                KmRateConfigEntity(
                    id = 0L,
                    vehicleId = AppConstants.SINGLE_VEHICLE_ID,
                    syncUuid = AdxSelectiveRecoverySpec.KM_RATE_CONFIG_UUID,
                    syncUuidStrategy = SyncUuidStrategy.PERSISTED_UUID_V4,
                    ratePerKm = 0.99,
                    effectiveFrom = 0L,
                    effectiveTo = null,
                    notes = "Tarifa vigente R$ 0,99/km",
                    createdAt = dec03StartTs - 86_400_000L,
                    updatedAt = dec03StartTs - 86_400_000L
                )
            )
            val batchId = exportDb.tollDao().insertBatch(
                TollImportBatchEntity(
                    id = 0L,
                    vehicleId = AppConstants.SINGLE_VEHICLE_ID,
                    batchCode = "VELOE-2026-12-S1",
                    sourceFileName = "extrato_veloe_dez_s1.pdf",
                    sourceFileSha256 = "a".repeat(64),
                    weekStartMs = dec03StartTs - 86_400_000L * 3,
                    weekEndMs = dec04Trip2EndTs + 86_400_000L,
                    weekLabel = "30/11/2026 - 06/12/2026",
                    pageCount = 2,
                    importedAt = dec04Trip2EndTs + 3_600_000L,
                    reportedTotalAmount = 35.08,
                    reportedTotalLabel = "R$ 35,08",
                    syncUuid = AdxSelectiveRecoverySpec.VELOE_BATCH_UUID,
                    syncUuidStrategy = SyncUuidStrategy.PERSISTED_UUID_V4,
                    updatedAt = dec04Trip2EndTs + 3_600_000L
                )
            )

            // Histórico 03/12
            val dec03TripId = exportDb.tripDao().insert(
                TripEntryEntity(
                    vehicleId = AppConstants.SINGLE_VEHICLE_ID,
                    startTimestamp = dec03StartTs,
                    endTimestamp = dec03EndTs,
                    origin = "CAMPINAS",
                    destination = "PAULINIA",
                    startOdometer = 233525.0,
                    endOdometer = 233575.0,
                    purpose = "TRABALHO",
                    ratePerKm = 0.99,
                    syncUuid = dec03TripUuid,
                    createdAt = dec03StartTs,
                    updatedAt = dec03EndTs
                )
            )
            exportDb.tollDao().insertEntry(
                TollEntryEntity(
                    vehicleId = AppConstants.SINGLE_VEHICLE_ID,
                    batchId = batchId,
                    batchCode = "VELOE-2026-12-S1",
                    sourcePdfName = "extrato_veloe_dez_s1.pdf",
                    passageTimestamp = dec03StartTs + 1_200_000L,
                    dateText = "03/12/2026",
                    timeText = "09:20",
                    concessionaire = "ROTA DAS BANDEIRAS",
                    highway = "SP332",
                    municipality = "PAULINIA",
                    amount = 9.20,
                    tripId = dec03TripId,
                    entryOrigin = "VELOE_IMPORT",
                    syncUuid = dec03TollUuid,
                    dedupKey = "dec03-dedup-key",
                    associationStatus = TollAssociationStatus.ASSOCIATED,
                    createdAt = dec03EndTs,
                    updatedAt = dec03EndTs
                )
            )
            exportDb.revenueDao().insertRevenue(
                RevenueEntryEntity(
                    vehicleId = AppConstants.SINGLE_VEHICLE_ID,
                    category = "KM_REIMBURSEMENT",
                    description = "Reembolso KM: CAMPINAS -> PAULINIA (50.0 km)",
                    totalAmount = 49.50,
                    receivedAmount = 0.0,
                    status = "PENDENTE",
                    referenceDate = dec03StartTs,
                    payer = "Empresa",
                    notes = "Histórico 03/12",
                    tripId = dec03TripId,
                    syncUuid = dec03RevUuid,
                    createdAt = dec03EndTs,
                    updatedAt = dec03EndTs
                )
            )

            // Os 8 registros autorizados de 04/12/2026
            val trip1Id = exportDb.tripDao().insert(
                TripEntryEntity(
                    vehicleId = AppConstants.SINGLE_VEHICLE_ID,
                    startTimestamp = dec04Trip1StartTs,
                    endTimestamp = dec04Trip1EndTs,
                    origin = "CAMPINAS",
                    destination = "Mogi guacu",
                    startOdometer = 233575.0,
                    endOdometer = 233652.0,
                    purpose = "TRABALHO",
                    ratePerKm = 0.99,
                    tollCost = 0.0,
                    isResidence = false,
                    notes = "Atendimento cliente Mogi Guaçu",
                    syncUuid = AdxSelectiveRecoverySpec.TRIP_1_UUID,
                    syncUuidStrategy = SyncUuidStrategy.PERSISTED_UUID_V4,
                    createdAt = dec04Trip1StartTs,
                    updatedAt = dec04Trip1EndTs
                )
            )
            val trip2Id = exportDb.tripDao().insert(
                TripEntryEntity(
                    vehicleId = AppConstants.SINGLE_VEHICLE_ID,
                    startTimestamp = dec04Trip2StartTs,
                    endTimestamp = dec04Trip2EndTs,
                    origin = "Mogi guacu",
                    destination = "CAMPINAS",
                    startOdometer = 233652.0,
                    endOdometer = 233728.0,
                    purpose = "TRABALHO",
                    ratePerKm = 0.99,
                    tollCost = 0.0,
                    isResidence = false,
                    notes = "Retorno para Campinas",
                    syncUuid = AdxSelectiveRecoverySpec.TRIP_2_UUID,
                    syncUuidStrategy = SyncUuidStrategy.PERSISTED_UUID_V4,
                    createdAt = dec04Trip2StartTs,
                    updatedAt = dec04Trip2EndTs
                )
            )

            exportDb.tollDao().insertEntry(
                TollEntryEntity(
                    vehicleId = AppConstants.SINGLE_VEHICLE_ID,
                    batchId = batchId,
                    batchCode = "VELOE-2026-12-S1",
                    sourcePdfName = "extrato_veloe_dez_s1.pdf",
                    passageTimestamp = dec04Toll1Ts,
                    dateText = "04/12/2026",
                    timeText = "08:57",
                    concessionaire = "ROTA MOGIANA",
                    highway = "SP340",
                    municipality = "JAGUARIUNA",
                    amount = 8.36,
                    isPaid = true,
                    isReimbursable = true,
                    isReimbursed = false,
                    tripId = trip1Id,
                    plaza = "Jaguariúna",
                    paymentMethod = "TAG VELOE",
                    entryOrigin = "VELOE_IMPORT",
                    syncUuid = AdxSelectiveRecoverySpec.TOLL_1_UUID,
                    syncUuidStrategy = SyncUuidStrategy.PERSISTED_UUID_V4,
                    dedupKey = TollDedupKeyGenerator.buildDedupKey(1L, "VELOE_IMPORT", "04/12/2026", "08:57", "ROTA MOGIANA", "SP340", 8.36),
                    associationStatus = TollAssociationStatus.ASSOCIATED,
                    createdAt = dec04Trip1EndTs,
                    updatedAt = dec04Trip1EndTs
                )
            )
            exportDb.tollDao().insertEntry(
                TollEntryEntity(
                    vehicleId = AppConstants.SINGLE_VEHICLE_ID,
                    batchId = batchId,
                    batchCode = "VELOE-2026-12-S1",
                    sourcePdfName = "extrato_veloe_dez_s1.pdf",
                    passageTimestamp = dec04Toll2Ts,
                    dateText = "04/12/2026",
                    timeText = "12:08",
                    concessionaire = "ROTA MOGIANA",
                    highway = "SP340",
                    municipality = "JAGUARIUNA",
                    amount = 8.36,
                    isPaid = true,
                    isReimbursable = true,
                    isReimbursed = false,
                    tripId = trip2Id,
                    plaza = "Jaguariúna",
                    paymentMethod = "TAG VELOE",
                    entryOrigin = "VELOE_IMPORT",
                    syncUuid = AdxSelectiveRecoverySpec.TOLL_2_UUID,
                    syncUuidStrategy = SyncUuidStrategy.PERSISTED_UUID_V4,
                    dedupKey = TollDedupKeyGenerator.buildDedupKey(1L, "VELOE_IMPORT", "04/12/2026", "12:08", "ROTA MOGIANA", "SP340", 8.36),
                    associationStatus = TollAssociationStatus.ASSOCIATED,
                    createdAt = dec04Trip2EndTs,
                    updatedAt = dec04Trip2EndTs
                )
            )

            exportDb.revenueDao().insertRevenue(
                RevenueEntryEntity(
                    vehicleId = AppConstants.SINGLE_VEHICLE_ID,
                    category = "KM_REIMBURSEMENT",
                    description = "Reembolso KM: CAMPINAS -> Mogi guacu (77.0 km)",
                    totalAmount = 76.23,
                    receivedAmount = 0.0,
                    status = "PENDENTE",
                    referenceDate = dec04Trip1StartTs,
                    payer = "Empresa / Contratante",
                    notes = "Gerado automaticamente pelo Módulo Viagens",
                    tripId = trip1Id,
                    createdAt = dec04Trip1EndTs,
                    updatedAt = dec04Trip1EndTs,
                    syncUuid = AdxSelectiveRecoverySpec.REV_KM_1_UUID,
                    syncUuidStrategy = SyncUuidStrategy.PERSISTED_UUID_V4
                )
            )
            exportDb.revenueDao().insertRevenue(
                RevenueEntryEntity(
                    vehicleId = AppConstants.SINGLE_VEHICLE_ID,
                    category = "KM_REIMBURSEMENT",
                    description = "Reembolso KM: Mogi guacu -> CAMPINAS (76.0 km)",
                    totalAmount = 75.24,
                    receivedAmount = 0.0,
                    status = "PENDENTE",
                    referenceDate = dec04Trip2StartTs,
                    payer = "Empresa / Contratante",
                    notes = "Gerado automaticamente pelo Módulo Viagens",
                    tripId = trip2Id,
                    createdAt = dec04Trip2EndTs,
                    updatedAt = dec04Trip2EndTs,
                    syncUuid = AdxSelectiveRecoverySpec.REV_KM_2_UUID,
                    syncUuidStrategy = SyncUuidStrategy.PERSISTED_UUID_V4
                )
            )
            exportDb.revenueDao().insertRevenue(
                RevenueEntryEntity(
                    vehicleId = AppConstants.SINGLE_VEHICLE_ID,
                    category = "TOLL_REIMBURSEMENT",
                    description = "Reembolso Pedágios: CAMPINAS -> Mogi guacu (1 passagem)",
                    totalAmount = 8.36,
                    receivedAmount = 0.0,
                    status = "PENDENTE",
                    referenceDate = dec04Trip1StartTs,
                    payer = "Empresa / Contratante",
                    notes = "Gerado automaticamente por passagens de pedágio vinculadas",
                    tripId = trip1Id,
                    createdAt = dec04Trip1EndTs,
                    updatedAt = dec04Trip1EndTs,
                    syncUuid = AdxSelectiveRecoverySpec.REV_TOLL_1_UUID,
                    syncUuidStrategy = SyncUuidStrategy.PERSISTED_UUID_V4
                )
            )
            exportDb.revenueDao().insertRevenue(
                RevenueEntryEntity(
                    vehicleId = AppConstants.SINGLE_VEHICLE_ID,
                    category = "TOLL_REIMBURSEMENT",
                    description = "Reembolso Pedágios: Mogi guacu -> CAMPINAS (1 passagem)",
                    totalAmount = 8.36,
                    receivedAmount = 0.0,
                    status = "PENDENTE",
                    referenceDate = dec04Trip2StartTs,
                    payer = "Empresa / Contratante",
                    notes = "Gerado automaticamente por passagens de pedágio vinculadas",
                    tripId = trip2Id,
                    createdAt = dec04Trip2EndTs,
                    updatedAt = dec04Trip2EndTs,
                    syncUuid = AdxSelectiveRecoverySpec.REV_TOLL_2_UUID,
                    syncUuidStrategy = SyncUuidStrategy.PERSISTED_UUID_V4
                )
            )

            // Registros extras fora da allowlist para garantir isolamento total
            if (includeExtraUnlisted) {
                exportDb.tripDao().insert(
                    TripEntryEntity(
                        vehicleId = AppConstants.SINGLE_VEHICLE_ID,
                        startTimestamp = dec04Trip2EndTs + 7_200_000L,
                        endTimestamp = dec04Trip2EndTs + 9_000_000L,
                        origin = "CAMPINAS",
                        destination = "VALINHOS",
                        startOdometer = 233728.0,
                        endOdometer = 233742.0,
                        purpose = "PESSOAL",
                        ratePerKm = 0.99,
                        syncUuid = unlistedDec04ExtraTripUuid,
                        createdAt = dec04Trip2EndTs + 7_200_000L,
                        updatedAt = dec04Trip2EndTs + 9_000_000L
                    )
                )
                exportDb.tollDao().insertEntry(
                    TollEntryEntity(
                        vehicleId = AppConstants.SINGLE_VEHICLE_ID,
                        batchId = batchId,
                        batchCode = "VELOE-2026-12-S1",
                        sourcePdfName = "extrato_veloe_dez_s1.pdf",
                        passageTimestamp = dec04Trip2EndTs + 7_500_000L,
                        dateText = "04/12/2026",
                        timeText = "14:40",
                        concessionaire = "AUTOBAN",
                        highway = "SP330",
                        municipality = "VALINHOS",
                        amount = 12.50,
                        isPaid = true,
                        isReimbursable = false,
                        isReimbursed = false,
                        tripId = null,
                        entryOrigin = "VELOE_IMPORT",
                        syncUuid = unlistedBatchOtherTollUuid,
                        dedupKey = "extra-unlisted-dedup",
                        associationStatus = TollAssociationStatus.UNASSOCIATED,
                        createdAt = dec04Trip2EndTs + 9_000_000L,
                        updatedAt = dec04Trip2EndTs + 9_000_000L
                    )
                )
            }

            val keyProvider = TestAdxKeyProvider()
            val pairing = AdxPairingManager(exportDb, keyProvider)
            val exporter = AdxPackageExporter(context, exportDb, keyProvider, pairing, tempDir)
            return exporter.exportFullPackage().getOrThrow().packageFile
        } finally {
            exportDb.close()
        }
    }

    private fun rewriteZipModified(
        sourceFile: File,
        transform: (TreeMap<String, ByteArray>) -> Unit
    ): ByteArray {
        val entries = TreeMap<String, ByteArray>()
        ZipInputStream(ByteArrayInputStream(sourceFile.readBytes())).use { zis ->
            while (true) {
                val e = zis.nextEntry ?: break
                entries[e.name] = zis.readBytes()
                zis.closeEntry()
            }
        }
        transform(entries)
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zos ->
            for ((path, content) in entries) {
                zos.putNextEntry(ZipEntry(path))
                zos.write(content)
                zos.closeEntry()
            }
        }
        return out.toByteArray()
    }

    @Test
    fun scenario1_fullRecoveryWhenAll8Dec04RecordsMissing_insertsExact8WithOriginalUuidsAndTotals() = runBlocking {
        seedBaseRestoredDatabase()
        val adxFile = buildFullAdxPackageFile(includeExtraUnlisted = true)

        val preview = recoveryManager.analyzeFromFile(adxFile).getOrThrow()
        assertTrue(preview.canExecute)
        assertEquals(2, preview.tripsToInsertCount)
        assertEquals(2, preview.tollsToInsertCount)
        assertEquals(4, preview.revenuesToInsertCount)
        assertEquals(0, preview.ignoredExistingCount)
        assertEquals(0, preview.conflictCount)
        assertTrue(preview.dependencyCheck.vehiclePresent)
        assertTrue(preview.dependencyCheck.kmRateConfigPresent)
        assertTrue(preview.dependencyCheck.veloeBatchPresent)
        assertTrue(preview.ignoredUnlistedRecordsCount >= 5)
        assertEquals(153.0, preview.expectedTripDistanceKm, 0.001)
        assertEquals(151.47, preview.expectedKmReimbursementTotal, 0.001)
        assertEquals(16.72, preview.expectedTollTotal, 0.001)
        assertEquals(16.72, preview.expectedTollReimbursementTotal, 0.001)

        val result = recoveryManager.executeFromFile(adxFile).getOrThrow()
        assertFalse(result.idempotentNoOp)
        assertEquals(2, result.insertedTripsCount)
        assertEquals(2, result.insertedTollsCount)
        assertEquals(4, result.insertedRevenuesCount)
        assertEquals(8, result.totalInsertedCount)

        val allTrips = database.tripDao().getAllListSync()
        val allTolls = database.tollDao().getAllEntriesListSync()
        val allRevs = database.revenueDao().getAllRevenuesListSync()

        // Histórico de 03/12 + 2 autorizadas de 04/12 (nunca inclui extraTrip)
        assertEquals(3, allTrips.size)
        assertEquals(3, allTolls.size)
        assertEquals(5, allRevs.size)
        assertFalse(allTrips.any { it.syncUuid == unlistedDec04ExtraTripUuid })
        assertFalse(allTolls.any { it.syncUuid == unlistedBatchOtherTollUuid })

        val trip1 = allTrips.first { it.syncUuid == AdxSelectiveRecoverySpec.TRIP_1_UUID }
        val trip2 = allTrips.first { it.syncUuid == AdxSelectiveRecoverySpec.TRIP_2_UUID }
        assertEquals("CAMPINAS", trip1.origin)
        assertEquals("Mogi guacu", trip1.destination)
        assertEquals(77.0, trip1.endOdometer!! - trip1.startOdometer, 0.001)
        assertEquals(0.0, trip1.tollCost, 0.001)
        assertEquals("Mogi guacu", trip2.origin)
        assertEquals("CAMPINAS", trip2.destination)
        assertEquals(76.0, trip2.endOdometer!! - trip2.startOdometer, 0.001)
        assertEquals(0.0, trip2.tollCost, 0.001)

        val batch = database.tollDao().getAllBatchesListSync().first {
            it.syncUuid == AdxSelectiveRecoverySpec.VELOE_BATCH_UUID
        }
        val toll1 = allTolls.first { it.syncUuid == AdxSelectiveRecoverySpec.TOLL_1_UUID }
        val toll2 = allTolls.first { it.syncUuid == AdxSelectiveRecoverySpec.TOLL_2_UUID }
        assertEquals(trip1.id, toll1.tripId)
        assertEquals(batch.id, toll1.batchId)
        assertEquals(8.36, toll1.amount, 0.001)
        assertEquals(TollAssociationStatus.ASSOCIATED, toll1.associationStatus)
        assertEquals(trip2.id, toll2.tripId)
        assertEquals(batch.id, toll2.batchId)
        assertEquals(8.36, toll2.amount, 0.001)
        assertEquals(TollAssociationStatus.ASSOCIATED, toll2.associationStatus)

        val dec04Revs = allRevs.filter { it.syncUuid in AdxSelectiveRecoverySpec.AUTHORIZED_REVENUE_UUIDS }
        assertEquals(4, dec04Revs.size)
        assertEquals(76.23, dec04Revs.first { it.syncUuid == AdxSelectiveRecoverySpec.REV_KM_1_UUID }.totalAmount, 0.001)
        assertEquals(trip1.id, dec04Revs.first { it.syncUuid == AdxSelectiveRecoverySpec.REV_KM_1_UUID }.tripId)
        assertEquals(75.24, dec04Revs.first { it.syncUuid == AdxSelectiveRecoverySpec.REV_KM_2_UUID }.totalAmount, 0.001)
        assertEquals(trip2.id, dec04Revs.first { it.syncUuid == AdxSelectiveRecoverySpec.REV_KM_2_UUID }.tripId)
        assertEquals(8.36, dec04Revs.first { it.syncUuid == AdxSelectiveRecoverySpec.REV_TOLL_1_UUID }.totalAmount, 0.001)
        assertEquals(trip1.id, dec04Revs.first { it.syncUuid == AdxSelectiveRecoverySpec.REV_TOLL_1_UUID }.tripId)
        assertEquals(8.36, dec04Revs.first { it.syncUuid == AdxSelectiveRecoverySpec.REV_TOLL_2_UUID }.totalAmount, 0.001)
        assertEquals(trip2.id, dec04Revs.first { it.syncUuid == AdxSelectiveRecoverySpec.REV_TOLL_2_UUID }.tripId)
        assertTrue(dec04Revs.all { it.status == "PENDENTE" })
    }

    @Test
    fun scenario2_idempotentReExecution_insertsZeroDuplicatesAndIgnoresAll8Existing() = runBlocking {
        seedBaseRestoredDatabase()
        val adxFile = buildFullAdxPackageFile()

        val first = recoveryManager.executeFromFile(adxFile).getOrThrow()
        assertEquals(8, first.totalInsertedCount)

        val secondPreview = recoveryManager.analyzeFromFile(adxFile).getOrThrow()
        assertTrue(secondPreview.canExecute)
        assertEquals(0, secondPreview.totalToInsertCount)
        assertEquals(8, secondPreview.ignoredExistingCount)
        assertEquals(0, secondPreview.conflictCount)

        val secondResult = recoveryManager.executeFromFile(adxFile).getOrThrow()
        assertTrue(secondResult.idempotentNoOp)
        assertEquals(0, secondResult.totalInsertedCount)
        assertEquals(8, secondResult.ignoredExistingCount)

        assertEquals(3, database.tripDao().getAllListSync().size)
        assertEquals(3, database.tollDao().getAllEntriesListSync().size)
        assertEquals(5, database.revenueDao().getAllRevenuesListSync().size)
    }

    @Test
    fun scenario3_partialExistingIdenticalRecords_insertsOnlyMissingAndPreservesLinks() = runBlocking {
        seedBaseRestoredDatabase()
        val adxFile = buildFullAdxPackageFile()

        // Pré-popula Trip 1 + REV_KM_1 idênticos no banco
        val existingTrip1Id = database.tripDao().insert(
            TripEntryEntity(
                vehicleId = AppConstants.SINGLE_VEHICLE_ID,
                startTimestamp = dec04Trip1StartTs,
                endTimestamp = dec04Trip1EndTs,
                origin = "CAMPINAS",
                destination = "Mogi guacu",
                startOdometer = 233575.0,
                endOdometer = 233652.0,
                purpose = "TRABALHO",
                ratePerKm = 0.99,
                tollCost = 0.0,
                isResidence = false,
                notes = "Atendimento cliente Mogi Guaçu",
                syncUuid = AdxSelectiveRecoverySpec.TRIP_1_UUID,
                syncUuidStrategy = SyncUuidStrategy.PERSISTED_UUID_V4,
                createdAt = dec04Trip1StartTs,
                updatedAt = dec04Trip1EndTs
            )
        )
        database.revenueDao().insertRevenue(
            RevenueEntryEntity(
                vehicleId = AppConstants.SINGLE_VEHICLE_ID,
                category = "KM_REIMBURSEMENT",
                description = "Reembolso KM: CAMPINAS -> Mogi guacu (77.0 km)",
                totalAmount = 76.23,
                receivedAmount = 0.0,
                status = "PENDENTE",
                referenceDate = dec04Trip1StartTs,
                payer = "Empresa / Contratante",
                notes = "Gerado automaticamente pelo Módulo Viagens",
                tripId = existingTrip1Id,
                createdAt = dec04Trip1EndTs,
                updatedAt = dec04Trip1EndTs,
                syncUuid = AdxSelectiveRecoverySpec.REV_KM_1_UUID,
                syncUuidStrategy = SyncUuidStrategy.PERSISTED_UUID_V4
            )
        )

        val preview = recoveryManager.analyzeFromFile(adxFile).getOrThrow()
        assertTrue(preview.canExecute)
        assertEquals(1, preview.tripsToInsertCount)
        assertEquals(2, preview.tollsToInsertCount)
        assertEquals(3, preview.revenuesToInsertCount)
        assertEquals(2, preview.ignoredExistingCount)

        val result = recoveryManager.executeFromFile(adxFile).getOrThrow()
        assertEquals(1, result.insertedTripsCount)
        assertEquals(2, result.insertedTollsCount)
        assertEquals(3, result.insertedRevenuesCount)
        assertEquals(2, result.ignoredExistingCount)

        val toll1 = database.tollDao().getAllEntriesListSync().first {
            it.syncUuid == AdxSelectiveRecoverySpec.TOLL_1_UUID
        }
        val revToll1 = database.revenueDao().getAllRevenuesListSync().first {
            it.syncUuid == AdxSelectiveRecoverySpec.REV_TOLL_1_UUID
        }
        assertEquals(existingTrip1Id, toll1.tripId)
        assertEquals(existingTrip1Id, revToll1.tripId)
    }

    @Test
    fun scenario4_uuidOrSemanticConflictWithDivergentContent_isBlockedWithoutOverwriting() = runBlocking {
        seedBaseRestoredDatabase()
        val adxFile = buildFullAdxPackageFile()

        // 4a. Conflito direto de syncUuid com odômetro divergente
        database.tripDao().insert(
            TripEntryEntity(
                vehicleId = AppConstants.SINGLE_VEHICLE_ID,
                startTimestamp = dec04Trip1StartTs,
                endTimestamp = dec04Trip1EndTs,
                origin = "CAMPINAS",
                destination = "Mogi guacu",
                startOdometer = 233575.0,
                endOdometer = 233999.0, // Divergente
                purpose = "TRABALHO",
                ratePerKm = 0.99,
                syncUuid = AdxSelectiveRecoverySpec.TRIP_1_UUID,
                createdAt = dec04Trip1StartTs,
                updatedAt = dec04Trip1EndTs
            )
        )

        val previewUuidConflict = recoveryManager.analyzeFromFile(adxFile).getOrThrow()
        assertFalse(previewUuidConflict.canExecute)
        assertEquals(1, previewUuidConflict.conflictCount)
        assertTrue(previewUuidConflict.blockingErrors.any { it.contains(AdxSelectiveRecoverySpec.TRIP_1_UUID) })

        val execConflict = recoveryManager.executeFromFile(adxFile)
        assertTrue(execConflict.isFailure)
        val preserved = database.tripDao().getAllListSync().first {
            it.syncUuid == AdxSelectiveRecoverySpec.TRIP_1_UUID
        }
        assertEquals(233999.0, preserved.endOdometer!!, 0.001)

        // 4b. Conflito semântico com UUID diferente (evita dupla contagem)
        database.tripDao().deleteById(preserved.id)
        database.tripDao().insert(
            TripEntryEntity(
                vehicleId = AppConstants.SINGLE_VEHICLE_ID,
                startTimestamp = dec04Trip1StartTs,
                endTimestamp = dec04Trip1EndTs,
                origin = "CAMPINAS",
                destination = "Mogi guacu",
                startOdometer = 233575.0,
                endOdometer = 233652.0,
                purpose = "TRABALHO",
                ratePerKm = 0.99,
                syncUuid = "ffffffff-ffff-4fff-8fff-ffffffffffff",
                createdAt = dec04Trip1StartTs,
                updatedAt = dec04Trip1EndTs
            )
        )
        val previewSemanticConflict = recoveryManager.analyzeFromFile(adxFile).getOrThrow()
        assertFalse(previewSemanticConflict.canExecute)
        assertEquals(1, previewSemanticConflict.conflictCount)
        assertTrue(recoveryManager.executeFromFile(adxFile).isFailure)
    }

    @Test
    fun scenario5_missingParentDependencies_reportsAndBlocksWithoutCreatingDummies() = runBlocking {
        val adxFile = buildFullAdxPackageFile()

        // 5a. Sem veículo
        val previewNoVehicle = recoveryManager.analyzeFromFile(adxFile).getOrThrow()
        assertFalse(previewNoVehicle.canExecute)
        assertFalse(previewNoVehicle.dependencyCheck.vehiclePresent)
        assertTrue(previewNoVehicle.dependencyCheck.missingDependencies.any { it.contains(AdxSelectiveRecoverySpec.VEHICLE_UUID) })
        assertTrue(recoveryManager.executeFromFile(adxFile).isFailure)
        assertEquals(0, database.vehicleDao().getVehicleCount())

        // 5b. Com veículo, mas sem Tarifa KM
        seedBaseRestoredDatabase(includeVehicle = true, includeKmRate = false, includeBatch = true, includeDec03Historical = false)
        val previewNoRate = recoveryManager.analyzeFromFile(adxFile).getOrThrow()
        assertFalse(previewNoRate.canExecute)
        assertTrue(previewNoRate.dependencyCheck.vehiclePresent)
        assertFalse(previewNoRate.dependencyCheck.kmRateConfigPresent)
        assertTrue(recoveryManager.executeFromFile(adxFile).isFailure)
        assertEquals(0, database.kmRateConfigDao().getCountSync())

        // 5c. Com veículo e Tarifa KM, mas sem lote Veloe
        database.kmRateConfigDao().clearAll()
        database.tollDao().clearAllBatches()
        seedBaseRestoredDatabase(includeVehicle = true, includeKmRate = true, includeBatch = false, includeDec03Historical = false)
        val previewNoBatch = recoveryManager.analyzeFromFile(adxFile).getOrThrow()
        assertFalse(previewNoBatch.canExecute)
        assertTrue(previewNoBatch.dependencyCheck.vehiclePresent)
        assertTrue(previewNoBatch.dependencyCheck.kmRateConfigPresent)
        assertFalse(previewNoBatch.dependencyCheck.veloeBatchPresent)
        assertTrue(recoveryManager.executeFromFile(adxFile).isFailure)
        assertEquals(0, database.tollDao().getBatchCountSync())
    }

    @Test
    fun scenario6_invalidTamperedOrIncrementalAdxFiles_areRejectedBeforeDatabaseWrite() = runBlocking {
        seedBaseRestoredDatabase()
        val validAdxFile = buildFullAdxPackageFile()

        // 6a. Não-ZIP
        assertTrue(recoveryManager.analyzeFromZipBytes("not a zip".toByteArray()).isFailure)

        // 6b. Sem integrity.json
        val missingIntegrity = rewriteZipModified(validAdxFile) { entries ->
            entries.remove("integrity.json")
        }
        assertTrue(recoveryManager.analyzeFromZipBytes(missingIntegrity).isFailure)

        // 6c. JSON adulterado (hash SHA-256 inválido)
        val tamperedTripJson = rewriteZipModified(validAdxFile) { entries ->
            val orig = entries.getValue("entities/${AdxProtocol.ENTITY_TRIP_ENTRIES}.json").toString(Charsets.UTF_8)
            entries["entities/${AdxProtocol.ENTITY_TRIP_ENTRIES}.json"] = orig.replace("CAMPINAS", "CAMPINAS_HACKED").toByteArray(Charsets.UTF_8)
        }
        assertTrue(recoveryManager.analyzeFromZipBytes(tamperedTripJson).isFailure)

        // 6d. Assinatura ECDSA adulterada
        val tamperedSignature = rewriteZipModified(validAdxFile) { entries ->
            val integJson = JSONObject(entries.getValue("integrity.json").toString(Charsets.UTF_8))
            val sigObj = integJson.getJSONObject("signature")
            sigObj.put("signature_base64", "AAAA")
            sigObj.put("signatureBase64", "AAAA")
            entries["integrity.json"] = integJson.toString().toByteArray(Charsets.UTF_8)
        }
        assertTrue(recoveryManager.analyzeFromZipBytes(tamperedSignature).isFailure)

        // 6e. Pacote INCREMENTAL em vez de FULL
        val incrementalBytes = rewriteZipModified(validAdxFile) { entries ->
            val manifest = JSONObject(entries.getValue("manifest.json").toString(Charsets.UTF_8))
            manifest.put("sync_type", AdxProtocol.SYNC_TYPE_INCREMENTAL)
            manifest.put("syncType", AdxProtocol.SYNC_TYPE_INCREMENTAL)
            entries["manifest.json"] = manifest.toString().toByteArray(Charsets.UTF_8)
        }
        assertTrue(recoveryManager.analyzeFromZipBytes(incrementalBytes).isFailure)

        // Nenhuma escrita ocorreu
        assertEquals(1, database.tripDao().getAllListSync().size)
        assertEquals(1, database.tollDao().getAllEntriesListSync().size)
        assertEquals(1, database.revenueDao().getAllRevenuesListSync().size)
    }

    @Test
    fun scenario7_transactionalFailureMidCommit_rollsBackCompletelyWithZeroPartialRecords() = runBlocking {
        seedBaseRestoredDatabase()
        val adxFile = buildFullAdxPackageFile()
        val zipBytes = adxFile.readBytes()

        val result = recoveryManager.executeFromZipBytesForTesting(
            zipBytes = zipBytes,
            sourceLabel = adxFile.name,
            beforeTransactionCommitTestHook = {
                throw IllegalStateException("Falha simulada antes do commit")
            }
        )
        assertTrue(result.isFailure)

        // Banco deve permanecer exatamente como estava (somente 03/12)
        val trips = database.tripDao().getAllListSync()
        val tolls = database.tollDao().getAllEntriesListSync()
        val revs = database.revenueDao().getAllRevenuesListSync()
        assertEquals(1, trips.size)
        assertEquals(1, tolls.size)
        assertEquals(1, revs.size)
        assertEquals(dec03TripUuid, trips.first().syncUuid)
    }

    @Test
    fun scenario8_preservesPreDec04History_andKeepsNormalAdxExportAndTripFlowOperational() = runBlocking {
        seedBaseRestoredDatabase()
        val adxFile = buildFullAdxPackageFile()

        recoveryManager.executeFromFile(adxFile).getOrThrow()

        // Histórico pré-04/12 intacto
        val histTrip = database.tripDao().getAllListSync().first { it.syncUuid == dec03TripUuid }
        val histToll = database.tollDao().getAllEntriesListSync().first { it.syncUuid == dec03TollUuid }
        val histRev = database.revenueDao().getAllRevenuesListSync().first { it.syncUuid == dec03RevUuid }
        assertEquals(233525.0, histTrip.startOdometer, 0.001)
        assertEquals(9.20, histToll.amount, 0.001)
        assertEquals(49.50, histRev.totalAmount, 0.001)
        assertEquals(1, database.fuelDao().getAllEntriesListSync().size)

        // Recuperação não criou mutações artificiais no outbox/cursor
        assertEquals(0, database.adxDao().getAllOutboxItemsSync().size)

        // Exportação ADX FULL normal continua funcionando e inclui os 8 registros recuperados com UUIDs originais
        val keyProvider = TestAdxKeyProvider()
        val pairing = AdxPairingManager(database, keyProvider)
        val exporter = AdxPackageExporter(context, database, keyProvider, pairing, File(tempDir, "post_rec_export"))
        val exported = exporter.exportFullPackage().getOrThrow()
        assertTrue(exported.packageFile.exists())

        val postPreview = ZipInputStream(ByteArrayInputStream(exported.packageFile.readBytes())).use { zis ->
            val map = TreeMap<String, String>()
            while (true) {
                val e = zis.nextEntry ?: break
                map[e.name] = zis.readBytes().toString(Charsets.UTF_8)
                zis.closeEntry()
            }
            map
        }
        val exportedTripsJson = JSONObject(postPreview.getValue("entities/${AdxProtocol.ENTITY_TRIP_ENTRIES}.json"))
        assertEquals(3, exportedTripsJson.getInt("recordCount"))
        val exportedRevsJson = JSONObject(postPreview.getValue("entities/${AdxProtocol.ENTITY_REVENUE_ENTRIES}.json"))
        assertEquals(5, exportedRevsJson.getInt("recordCount"))

        // Fluxo normal AUTOVEX -> VexFin (TripRepositoryImpl) continua gravando outbox normalmente
        val tripRepo = TripRepositoryImpl(database, PreferencesManager(context))
        val newTripId = tripRepo.startTrip(
            origin = "CAMPINAS",
            destination = "SUMARE",
            startOdometer = 233728.0,
            purpose = "TRABALHO",
            ratePerKm = 0.99,
            notes = "",
            startTimestamp = 1796472000000L
        ).getOrThrow()
        assertNotNull(database.tripDao().getByIdSync(newTripId))
        assertTrue(database.adxDao().getAllOutboxItemsSync().isNotEmpty())
    }
}
