package com.example.adx

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.backup.BackupManager
import com.example.core.constants.AppConstants
import com.example.core.datastore.PreferencesManager
import com.example.data.repository.FuelRepositoryImpl
import com.example.database.AutovexDatabase
import com.example.database.PreMigrationDatabaseBackup
import com.example.database.SyncUuidGenerator
import com.example.database.entity.FuelEntryEntity
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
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
import java.io.File
import java.util.TreeMap
import java.util.zip.ZipFile

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class HistoricalAdxImportTest {

    private lateinit var context: Context
    private lateinit var database: AutovexDatabase
    private lateinit var prefs: PreferencesManager
    private lateinit var importManager: HistoricalAdxImportManager
    private lateinit var keyProvider: TestAdxKeyProvider
    private lateinit var pairingManager: AdxPairingManager
    private lateinit var exporter: AdxPackageExporter
    private lateinit var tempDir: File

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, AutovexDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        prefs = PreferencesManager(context)
        importManager = HistoricalAdxImportManager(context, database, prefs)
        keyProvider = TestAdxKeyProvider()
        pairingManager = AdxPairingManager(database, keyProvider)
        tempDir = File(context.cacheDir, "hist_import_test_${System.nanoTime()}").apply { mkdirs() }
        exporter = AdxPackageExporter(context, database, keyProvider, pairingManager, File(tempDir, "adx_pkgs"))
    }

    @After
    fun tearDown() {
        database.close()
        tempDir.deleteRecursively()
    }

    private fun readZipEntries(zipFile: File): TreeMap<String, String> {
        val result = TreeMap<String, String>()
        ZipFile(zipFile).use { zip ->
            val entries = zip.entries()
            while (entries.hasMoreElements()) {
                val entry = entries.nextElement()
                result[entry.name] = zip.getInputStream(entry).readBytes().toString(Charsets.UTF_8)
            }
        }
        return result
    }

    /**
     *Constrói JSON `PORTABLE_SAF` `schema_version = 9` fiel ao perfil histórico de referência:
     * 6 abastecimentos, 5 lançamentos financeiros (1 espelho), 4 manutenções, 6 planos,
     * 13 viagens (8 TRABALHO / 5 PESSOAL), 13 lotes Veloe, 168 pedágios, 155 históricos de reembolso,
     * 14 receitas (PENDENTE + legada sem `revenue_payments`), 0 medições, 2 alertas.
     */
    private fun buildV9ReferenceBackupJson(
        includeSha: Boolean = true,
        includeExtraUnknownField: Boolean = false,
        vehiclePlate: String = "BRA-9V90",
        vehicleSyncUuid: String? = null
    ): JSONObject {
        val baseTs = 1_760_000_000_000L

        val plansArr = JSONArray()
        val defaultKeys = listOf("ENGINE_OIL", "OIL_FILTER", "AIR_FILTER", "FUEL_FILTER", "AC_FILTER")
        for (i in 0 until 6) {
            val isCustom = i == 5
            val key = if (!isCustom) defaultKeys[i] else "CUSTOM_GEARBOX"
            plansArr.put(JSONObject().apply {
                put("id", (i + 1).toLong())
                put("vehicleId", 1L)
                put("itemKey", key)
                put("name", if (!isCustom) "Plano $key" else "Óleo Câmbio")
                put("isCustom", isCustom)
                put("criterion", if (i % 2 == 0) "KM" else "BOTH")
                put("intervalKm", 10000.0 + i * 1000)
                if (i % 2 == 1) put("intervalDays", 180)
                put("warningKmBefore", 1000.0)
                put("lastMaintenanceKm", 20000.0)
                put("lastPaidValue", 250.0 + i * 20)
                put("notes", "Plano v9 #$i")
                put("createdAt", baseTs - 86_400_000L * 30)
                put("updatedAt", baseTs - 86_400_000L * 5)
            })
        }

        // 4 manutenções (id 10..13)
        val maintArr = JSONArray()
        for (i in 0 until 4) {
            maintArr.put(JSONObject().apply {
                put("id", 10L + i)
                put("vehicleId", 1L)
                put("timestamp", baseTs + i * 3_600_000L)
                put("odometer", 25000.0 + i * 500.0)
                put("title", "Revisão #$i")
                put("serviceType", if (i == 3) "CORRETIVA" else "PREVENTIVA")
                put("workshop", "Oficina Central")
                put("cost", 300.0 + i * 50.0)
                put("isCompleted", true)
                put("notes", "Manutenção v9")
                put("planId", (i % 6 + 1).toLong())
                put("planItemKey", defaultKeys[i % 5])
                put("isCorrective", i == 3)
            })
        }

        // 5 financeiros (id 20..24), sendo 1 espelho da manutenção id=10
        val finArr = JSONArray()
        for (i in 0 until 5) {
            finArr.put(JSONObject().apply {
                put("id", 20L + i)
                put("vehicleId", 1L)
                put("timestamp", baseTs + i * 3_600_000L)
                put("category", if (i == 0) "MAINTENANCE" else "INSURANCE")
                put("description", if (i == 0) "Espelho Revisão #0" else "Despesa Direta #$i")
                put("amount", if (i == 0) 300.0 else 120.0 + i * 15.0)
                put("isPaid", true)
                put("notes", "Fin v9 #$i")
                if (i == 0) put("linkedMaintenanceId", 10L)
            })
        }

        // 6 abastecimentos (id 30..35), com 2 entradas legítimas idênticas (índices 4 e 5) para validar não-colisão por hash
        val fuelArr = JSONArray()
        for (i in 0 until 6) {
            val dupIdx = if (i == 5) 4 else i
            fuelArr.put(JSONObject().apply {
                put("id", 30L + i)
                put("vehicleId", 1L)
                put("timestamp", baseTs + dupIdx * 7_200_000L)
                put("odometer", 26000.0 + dupIdx * 350.0)
                put("liters", 40.0 + dupIdx)
                put("pricePerLiter", 5.89)
                put("totalPrice", (40.0 + dupIdx) * 5.89)
                put("fuelType", "Gasolina Comum")
                put("gasStation", "Posto Rodovia")
                put("isFullTank", true)
                put("notes", "Fuel #$dupIdx")
            })
        }

        // 13 viagens (id 100..112): 8 TRABALHO (com taxa histórica 1.25/km e tollCost legado != 0), 5 PESSOAL
        val tripsArr = JSONArray()
        for (i in 0 until 13) {
            val isWork = i < 8
            val startTs = baseTs + i * 86_400_000L
            tripsArr.put(JSONObject().apply {
                put("id", 100L + i)
                put("vehicleId", 1L)
                put("startTimestamp", startTs)
                put("endTimestamp", startTs + 7_200_000L)
                put("origin", "Base A")
                put("destination", if (isWork) "Cliente $i" else "Lazer $i")
                put("startOdometer", 27000.0 + i * 100.0)
                put("endOdometer", 27000.0 + i * 100.0 + 80.0)
                put("purpose", if (isWork) "TRABALHO" else "PESSOAL")
                put("ratePerKm", if (isWork) 1.25 else 0.99)
                put("tollCost", if (i == 0) 45.50 else 0.0) // legado deve ser ignorado no transporte ADX
                put("isResidence", false)
                put("notes", "Viagem v9 #$i")
            })
        }

        // 13 lotes Veloe (id 200..212)
        val batchesArr = JSONArray()
        for (i in 0 until 13) {
            batchesArr.put(JSONObject().apply {
                put("id", 200L + i)
                put("vehicleId", 1L)
                put("batchCode", "VELOE-2026-S${i + 1}")
                put("sourceFileName", "extrato_s${i + 1}.pdf")
                put("sourceFileSha256", "%064x".format(i + 1))
                put("storedPdfPath", "/private/veloe/s${i + 1}.pdf")
                put("weekStartMs", baseTs + i * 604_800_000L)
                put("weekEndMs", baseTs + (i + 1) * 604_800_000L - 1000L)
                put("weekLabel", "Semana ${i + 1}")
                put("pageCount", 2)
                put("importedAt", baseTs + i * 604_800_000L)
                put("notes", "Lote v9 #$i")
                put("reportedTotalAmount", 140.0)
                put("reportedTotalLabel", "R$ 140,00")
                put("unparsedLinesCount", 0)
                put("duplicateWarningsCount", 0)
                put("importIssueNotes", "")
            })
        }

        // 168 pedágios (id 1000..1167), com os 2 últimos idênticos para garantir preservação 1-para-1 sem colapso
        val tollsArr = JSONArray()
        for (i in 0 until 168) {
            val batchIdx = i % 13
            val isReimb = i < 155
            val contentIdx = if (i == 167) 166 else i
            tollsArr.put(JSONObject().apply {
                put("id", 1000L + i)
                put("vehicleId", 1L)
                put("batchId", 200L + batchIdx)
                put("batchCode", "VELOE-2026-S${batchIdx + 1}")
                put("sourcePdfName", "extrato_s${batchIdx + 1}.pdf")
                put("passageTimestamp", baseTs + contentIdx * 60_000L)
                put("dateText", "10/10/2026")
                put("timeText", "10:${"%02d".format(contentIdx % 60)}")
                put("concessionaire", "AutoBan")
                put("highway", "SP-348")
                put("municipality", "Jundiaí")
                put("amount", 12.50)
                put("isPaid", true)
                put("isReimbursable", true)
                put("isReimbursed", isReimb)
                if (isReimb) put("reimbursedAt", baseTs + contentIdx * 60_000L + 100_000L)
                if (i < 130) put("tripId", 100L + (i % 8)) // vinculados a viagens de trabalho
                put("createdAt", baseTs + contentIdx * 60_000L)
                put("updatedAt", baseTs + contentIdx * 60_000L)
                put("plaza", "Praça ${(contentIdx % 5) + 1}")
                put("paymentMethod", "TAG")
                put("entryOrigin", "VELOE_IMPORT")
            })
        }

        // 155 históricos de reembolso (id 2000..2154)
        val histArr = JSONArray()
        for (i in 0 until 155) {
            val batchIdx = i % 13
            histArr.put(JSONObject().apply {
                put("id", 2000L + i)
                put("vehicleId", 1L)
                put("batchId", 200L + batchIdx)
                put("tollEntryId", 1000L + i)
                put("batchCode", "VELOE-2026-S${batchIdx + 1}")
                put("sourcePdfName", "extrato_s${batchIdx + 1}.pdf")
                put("passageDateText", "10/10/2026")
                put("passageTimeText", "10:${"%02d".format(i % 60)}")
                put("concessionaire", "AutoBan")
                put("amount", 12.50)
                put("previousReimbursed", false)
                put("newReimbursed", true)
                put("operationType", "INDIVIDUAL")
                put("changedAt", baseTs + i * 60_000L + 100_000L)
            })
        }

        // 14 receitas (id 3000..3013): 8 KM_REIMBURSEMENT PENDENTE + 5 avulsas PENDENTE + 1 legada RECEBIDA sem revenue_payments
        val revArr = JSONArray()
        for (i in 0 until 14) {
            val isLegacyReceivedWithoutPayments = (i == 13)
            revArr.put(JSONObject().apply {
                put("id", 3000L + i)
                put("vehicleId", 1L)
                put("category", if (i < 8) "KM_REIMBURSEMENT" else "FRETE")
                put("description", "Receita v9 #$i")
                put("totalAmount", 100.0)
                put("receivedAmount", if (isLegacyReceivedWithoutPayments) 100.0 else 0.0)
                put("status", if (isLegacyReceivedWithoutPayments) "RECEBIDA" else "PENDENTE")
                put("referenceDate", baseTs + i * 86_400_000L)
                put("payer", "Empresa Parceira")
                put("notes", "Rev v9 #$i")
                if (i < 8) put("tripId", 100L + i)
                put("createdAt", baseTs + i * 86_400_000L)
                put("updatedAt", baseTs + i * 86_400_000L)
            })
        }

        // 2 alertas locais (fora do ADX)
        val alertsArr = JSONArray()
        for (i in 0 until 2) {
            alertsArr.put(JSONObject().apply {
                put("id", 4000L + i)
                put("vehicleId", 1L)
                put("alertKey", "HIST_ALERT_$i")
                put("category", "MAINTENANCE")
                put("severity", "ATTENTION")
                put("title", "Alerta histórico $i")
                put("description", "Descrição $i")
                put("recommendation", "Verificar")
                put("isResolved", i == 1)
                put("createdAt", baseTs)
            })
        }

        val root = JSONObject().apply {
            put("app", BackupManager.APP_NAME)
            put("backup_type", "PORTABLE_SAF")
            put("schema_version", 9)
            put("room_db_version", 10)
            put("timestamp", baseTs)
            if (includeExtraUnknownField) put("legacy_extra_hint", "preserved_warning")
            put("vehicle", JSONObject().apply {
                put("id", 1L)
                put("brand", "Fiat")
                put("model", "Strada")
                put("year", 2023)
                put("plate", vehiclePlate)
                put("vin", "9BD281000P0000001")
                put("fuelType", "FLEX")
                put("tankCapacityLiters", 55.0)
                put("initialOdometer", 15000.0)
                put("currentOdometer", 28500.0)
                put("notes", "Veículo histórico v9")
                put("createdAt", baseTs - 86_400_000L * 60)
                put("updatedAt", baseTs)
                if (vehicleSyncUuid != null) put("syncUuid", vehicleSyncUuid)
            })
            put("fuel_entries", fuelArr)
            put("measurement_entries", JSONArray())
            put("financial_entries", finArr)
            put("maintenance_entries", maintArr)
            put("maintenance_plans", plansArr)
            put("trip_entries", tripsArr)
            put("alert_records", alertsArr)
            put("toll_import_batches", batchesArr)
            put("toll_entries", tollsArr)
            put("toll_reimbursement_history", histArr)
            put("revenue_entries", revArr)
            put("revenue_payments", JSONArray())
            put("record_counts", JSONObject().apply {
                put("vehicles", 1)
                put("fuel_entries", 6)
                put("measurement_entries", 0)
                put("financial_entries", 5)
                put("maintenance_entries", 4)
                put("maintenance_plans", 6)
                put("trip_entries", 13)
                put("alert_records", 2)
                put("toll_import_batches", 13)
                put("toll_entries", 168)
                put("toll_reimbursement_history", 155)
                put("revenue_entries", 14)
                put("revenue_payments", 0)
            })
            put("preferences", JSONObject().apply {
                put("home_address", "Av. Paulista, 1000")
                put("closed_days", JSONArray().put("2026-10-10"))
                put("manual_toll_assignments", JSONArray().put(1000L))
            })
        }

        if (includeSha) {
            val sha = BackupManager.computePayloadIntegritySha256(root)
            root.put("integrity_sha256", sha)
        }
        return root
    }

    @Test
    fun parseAndValidateSchemaV9_handlesWithOrWithoutSha_detectsTampering_andUnknownFields() = runBlocking {
        // 1. Válido com SHA-256 e campo desconhecido (não-bloqueante, reportado em unknownFields)
        val v9WithExtra = buildV9ReferenceBackupJson(includeSha = true, includeExtraUnknownField = true)
        val parsed = PortableSafV9ToV10Adapter.parseAndConvert(v9WithExtra.toString()).getOrThrow()
        assertEquals(9, parsed.sourceSchemaVersion)
        assertTrue(parsed.integrityVerified)
        assertTrue(parsed.unknownFields.contains("legacy_extra_hint"))
        assertTrue(parsed.validationErrors.isEmpty())
        assertEquals(6, parsed.fuelEntries.size)
        assertEquals(168, parsed.tollEntries.size)
        assertEquals(155, parsed.tollReimbursementHistory.size)
        assertEquals(14, parsed.revenueEntries.size)

        // 2. Válido v9 sem integrity_sha256 (emite aviso, mas passa validação estrutural)
        val v9NoSha = buildV9ReferenceBackupJson(includeSha = false)
        val parsedNoSha = PortableSafV9ToV10Adapter.parseAndConvert(v9NoSha.toString()).getOrThrow()
        assertFalse(parsedNoSha.integrityVerified)
        assertTrue(parsedNoSha.validationErrors.isEmpty())
        assertTrue(parsedNoSha.warnings.any { it.contains("integrity_sha256", ignoreCase = true) })

        // 3. SHA-256 adulterado deve falhar explicitamente
        val tampered = buildV9ReferenceBackupJson(includeSha = true)
        tampered.getJSONArray("fuel_entries").getJSONObject(0).put("totalPrice", 999.99)
        val failResult = PortableSafV9ToV10Adapter.parseAndConvert(tampered.toString())
        assertTrue(failResult.isFailure)
    }

    @Test
    fun fullEndToEndWorkflow_sourceFileUnchanged_dryRun_commit_idempotence_fullExport_andIncrementalMutation() = runBlocking {
        // Simula banco recém-criado com seed inicial padrão (vehicle plate AVX-2026, 5 planos NONE, 1 kmRateConfig)
        database.seedInitialData()

        val sourceFile = File(tempDir, "autovex_backup_20261122_145957.json")
        val rawJson = buildV9ReferenceBackupJson(includeSha = true).toString(2)
        sourceFile.writeText(rawJson, Charsets.UTF_8)
        val originalFileShaBefore = PreMigrationDatabaseBackup.computeFileSha256(sourceFile)

        // Fases explícitas observadas no Dry-Run
        val dryPhases = mutableListOf<HistoricalImportPhase>()
        val dryRun1 = importManager.analyzeFromFile(sourceFile) { dryPhases.add(it) }.getOrThrow()
        assertTrue(dryRun1.canConfirm)
        assertEquals(
            listOf(
                HistoricalImportPhase.VALIDATING,
                HistoricalImportPhase.CONVERTING,
                HistoricalImportPhase.PREPARING_IDENTITIES,
                HistoricalImportPhase.VERIFYING_RELATIONSHIPS,
                HistoricalImportPhase.READY_FOR_CONFIRMATION
            ),
            dryPhases
        )
        // Contagens esperadas: 1 vehicle + 6 plans + 4 maint + 5 fin + 6 fuel + 13 trips + 13 batches + 168 tolls + 155 hist + 14 rev = 385 ADX elegíveis; 2 locais excluídos (alerts)
        assertEquals(385, dryRun1.eligibleAdxRecordsCount)
        assertEquals(2, dryRun1.excludedLocalRecordsCount)
        assertEquals(387, dryRun1.totalRecordsRead)
        assertEquals(8, dryRun1.workTripsCount)
        assertEquals(5, dryRun1.personalTripsCount)
        assertEquals(13, dryRun1.pendingRevenuesCount)
        assertEquals(1, dryRun1.maintenanceMirrorsCount)

        // Verifica que Dry-Run NÃO alterou o banco
        assertEquals(0, database.fuelDao().getAllEntriesListSync().size)
        assertEquals(0, database.tollDao().getAllEntriesListSync().size)

        // Confirma importação #1
        val commitPhases = mutableListOf<HistoricalImportPhase>()
        val commit1 = importManager.importFromFile(sourceFile, createSafetyBackup = false) {
            commitPhases.add(it)
        }.getOrThrow()
        assertEquals(listOf(HistoricalImportPhase.IMPORTING, HistoricalImportPhase.COMPLETED), commitPhases)
        assertTrue(commit1.insertedCount > 0)
        assertEquals(0L, database.adxDao().getCursorState()!!.lastConfirmedChangeSeq)
        assertEquals(0, database.adxDao().getAllOutboxItemsSync().size)

        // Arquivo original SAF NUNCA foi modificado
        assertEquals(originalFileShaBefore, PreMigrationDatabaseBackup.computeFileSha256(sourceFile))

        // Valida UUIDs v4 únicos (inclusive para os 2 abastecimentos e 2 pedágios idênticos!)
        val dbFuels = database.fuelDao().getAllEntriesListSync()
        val dbTolls = database.tollDao().getAllEntriesListSync()
        assertEquals(6, dbFuels.size)
        assertEquals(168, dbTolls.size)
        assertEquals(6, dbFuels.map { it.syncUuid }.toSet().size)
        assertEquals(168, dbTolls.map { it.syncUuid }.toSet().size)
        dbFuels.forEach { assertTrue("UUID v4 inválido em fuel: ${it.syncUuid}", SyncUuidGenerator.isValidUuidV4(it.syncUuid)) }

        // Valida FKs remapeadas
        val dbMirror = database.financialDao().getAllListSync().first { it.linkedMaintenanceId != null }
        assertNotNull(database.maintenanceDao().getById(dbMirror.linkedMaintenanceId!!))
        val dbHist = database.tollDao().getAllReimbursementHistoryListSync()
        assertEquals(155, dbHist.size)
        dbHist.forEach { h ->
            assertNotNull(database.tollDao().getEntryById(h.tollEntryId))
        }
        assertEquals(0, database.revenueDao().getAllPaymentsSync().size)

        // Run #2 (Idempotência total): Dry-Run deve reportar 0 novos e 100% existentes
        val dryRun2 = importManager.analyzeFromFile(sourceFile).getOrThrow()
        assertTrue(dryRun2.canConfirm)
        assertEquals(0, dryRun2.newRecordsCount)
        assertEquals(0, dryRun2.syncUuidToGenerateCount)
        assertEquals(dryRun2.eligibleAdxRecordsCount, dryRun2.existingMatchedRecordsCount)

        val uuidsSnapshotBeforeRerun = dbTolls.map { it.id to it.syncUuid }.toMap()
        val commit2 = importManager.importFromFile(sourceFile, createSafetyBackup = false).getOrThrow()
        assertEquals(0, commit2.insertedCount)
        assertEquals(0, commit2.assignedNewSyncUuidsCount)
        assertEquals(0, commit2.excludedLocalInsertedCount)
        assertEquals(168, database.tollDao().getAllEntriesListSync().size)
        database.tollDao().getAllEntriesListSync().forEach {
            assertEquals(uuidsSnapshotBeforeRerun[it.id], it.syncUuid)
        }

        // Exportação FULL imediata pelo Transmissor ADX 1.0
        val fullPkg = exporter.exportFullPackage().getOrThrow()
        val entries = readZipEntries(fullPkg.packageFile)
        assertEquals(12, entries.keys.count { it.startsWith("entities/") })
        assertFalse(entries.containsKey("entities/measurement_entries.json"))
        assertFalse(entries.containsKey("entities/alert_records.json"))
        entries.forEach { (path, content) ->
            assertFalse("Campo proibido em $path", content.contains("legacyLocalId") || content.contains("legacy_local_id"))
        }

        assertEquals(1, JSONObject(entries["entities/vehicles.json"]!!).getInt("recordCount"))
        assertEquals(6, JSONObject(entries["entities/fuel_entries.json"]!!).getInt("recordCount"))
        assertEquals(5, JSONObject(entries["entities/financial_entries.json"]!!).getInt("recordCount"))
        assertEquals(4, JSONObject(entries["entities/maintenance_entries.json"]!!).getInt("recordCount"))
        assertEquals(6, JSONObject(entries["entities/maintenance_plans.json"]!!).getInt("recordCount"))
        assertEquals(13, JSONObject(entries["entities/trip_entries.json"]!!).getInt("recordCount"))
        assertEquals(13, JSONObject(entries["entities/toll_import_batches.json"]!!).getInt("recordCount"))
        assertEquals(168, JSONObject(entries["entities/toll_entries.json"]!!).getInt("recordCount"))
        assertEquals(155, JSONObject(entries["entities/toll_reimbursement_history.json"]!!).getInt("recordCount"))
        assertEquals(14, JSONObject(entries["entities/revenue_entries.json"]!!).getInt("recordCount"))
        assertEquals(0, JSONObject(entries["entities/revenue_payments.json"]!!).getInt("recordCount"))
        assertEquals(1, JSONObject(entries["entities/km_rate_configs.json"]!!).getInt("recordCount"))

        // Verifica trips WORK (8) vs PERSONAL (5), taxa histórica 1.25 preservada e ausência de tollCost em trip_entries
        val exportedTrips = JSONObject(entries["entities/trip_entries.json"]!!).getJSONArray("records")
        var workExported = 0
        var personalExported = 0
        for (i in 0 until exportedTrips.length()) {
            val tripObj = exportedTrips.getJSONObject(i)
            assertFalse("tripCost legado não pode vazar em trip_entries", tripObj.has("tollCost"))
            val kmBlock = tripObj.getJSONObject("kmReimbursement")
            if (tripObj.getString("modality") == "WORK") {
                workExported++
                assertEquals(125L, kmBlock.getLong("appliedRatePerKmCents"))
                assertTrue(kmBlock.getLong("amountDueCents") > 0L)
            } else {
                personalExported++
                assertEquals(0L, kmBlock.getLong("amountDueCents"))
            }
        }
        assertEquals(8, workExported)
        assertEquals(5, personalExported)

        // Verifica receitas PENDENTE (COMMITMENT) e legada unitemized
        val exportedRevs = JSONObject(entries["entities/revenue_entries.json"]!!).getJSONArray("records")
        var legacyFlaggedCount = 0
        for (i in 0 until exportedRevs.length()) {
            val revObj = exportedRevs.getJSONObject(i)
            assertEquals("COMMITMENT", revObj.getString("accountingRole"))
            if (revObj.getBoolean("hasLegacyUnitemizedReceipt")) {
                legacyFlaggedCount++
                assertEquals(10000L, revObj.getLong("receivedAmountCents"))
            }
        }
        assertEquals(1, legacyFlaggedCount)

        // Valida assinatura ECDSA P-256 do pacote FULL gerado
        val manifest = JSONObject(entries["manifest.json"]!!)
        val integrity = JSONObject(entries["integrity.json"]!!)
        val sigObj = integrity.getJSONObject("signature")
        val signingPayload = AdxCryptoManager.buildPackageSigningPayload(
            protocolVersion = "1.0",
            packageId = manifest.getString("packageId"),
            sourceApp = AdxProtocol.SOURCE_APP_AUTOVEX,
            destinationApp = "VEXFIN",
            syncType = "FULL",
            rootDigest = integrity.getString("rootDigest")
        )
        assertTrue(
            AdxCryptoManager.verifyEcdsaSignature(
                publicKeySpkiBase64 = sigObj.getString("signerPublicKeySpkiBase64"),
                payloadBytes = signingPayload.toByteArray(Charsets.UTF_8),
                signatureBase64 = sigObj.getString("signatureBase64")
            )
        )

        // Cursores continuam intactos antes de qualquer recibo
        assertEquals(0L, database.adxDao().getCursorState()!!.lastConfirmedChangeSeq)

        // Nova alteração real via FuelRepositoryImpl após importação deve gerar pacote INCREMENTAL limpo (somente 1 item novo, sem duplicar os 385 históricos)
        val fuelRepo = FuelRepositoryImpl(database)
        val newFuelId = fuelRepo.addFuelEntry(
            FuelEntryEntity(
                vehicleId = 1L,
                timestamp = 1_765_000_000_000L,
                odometer = 29000.0,
                liters = 35.0,
                pricePerLiter = 6.10,
                totalPrice = 213.50,
                fuelType = "Gasolina Aditivada",
                isFullTank = true
            )
        )
        assertTrue(newFuelId > 0L)

        val incPkg = exporter.exportIncrementalPackage().getOrThrow()
        val incEntries = readZipEntries(incPkg.packageFile)
        val incManifest = JSONObject(incEntries["manifest.json"]!!)
        assertEquals("INCREMENTAL", incManifest.getString("syncType"))
        val changesArr = incManifest.getJSONArray("changes")
        assertEquals(2, changesArr.length())
        val changedEntityTypes = (0 until changesArr.length()).map { changesArr.getJSONObject(it).getString("entityType") }.toSet()
        assertEquals(setOf("fuel_entries", "vehicles"), changedEntityTypes)
        assertEquals(1, JSONObject(incEntries["entities/fuel_entries.json"]!!).getInt("recordCount"))
        assertEquals(1, JSONObject(incEntries["entities/vehicles.json"]!!).getInt("recordCount"))
        assertEquals(0, JSONObject(incEntries["entities/toll_entries.json"]!!).getInt("recordCount"))
        assertEquals(0, JSONObject(incEntries["entities/trip_entries.json"]!!).getInt("recordCount"))
        assertEquals(0L, database.adxDao().getCursorState()!!.lastConfirmedChangeSeq)
    }

    @Test
    fun dryRunBlocksConflictingVehicleAndTransactionFailureRollsBackCompletely() = runBlocking {
        // 1. Popula base ativa com veículo distinto e 1 abastecimento real
        database.seedInitialData()
        val existingVehicle = database.vehicleDao().getVehicle()!!.copy(
            brand = "Toyota",
            model = "Corolla",
            plate = "LIVE-9999",
            initialOdometer = 5000.0,
            currentOdometer = 5000.0
        )
        database.vehicleDao().update(existingVehicle)
        val fuelRepo = FuelRepositoryImpl(database)
        fuelRepo.addFuelEntry(
            FuelEntryEntity(
                vehicleId = 1L,
                timestamp = 1_750_000_000_000L,
                odometer = 10000.0,
                liters = 30.0,
                pricePerLiter = 5.50,
                totalPrice = 165.0,
                fuelType = "Etanol",
                isFullTank = true
            )
        )

        val conflictJson = buildV9ReferenceBackupJson(includeSha = true, vehiclePlate = "OUTRO-0001").toString()
        val blockedDryRun = importManager.analyzeFromRawJson(conflictJson, "conflito.json").getOrThrow()
        assertFalse(blockedDryRun.canConfirm)
        assertTrue(blockedDryRun.blockingReasons.isNotEmpty())

        // Tentativa direta de importação com conflito bloqueante é rejeitada
        val blockedAttempt = importManager.importFromRawJson(conflictJson, "conflito.json", createSafetyBackup = false)
        assertTrue(blockedAttempt.isFailure)
        assertEquals(1, database.fuelDao().getAllEntriesListSync().size)

        // 2. Simula falha de transação no meio do commit (rollback integral obrigatório)
        val rollbackDb = Room.inMemoryDatabaseBuilder(context, AutovexDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            rollbackDb.seedInitialData()
            val rollbackManager = HistoricalAdxImportManager(context, rollbackDb, prefs)
            val validJson = buildV9ReferenceBackupJson(includeSha = true).toString()

            val failedTx = rollbackManager.importFromRawJsonForTesting(
                rawJson = validJson,
                sourceLabel = "rollback.json",
                createSafetyBackup = false,
                beforeTransactionCommitTestHook = {
                    throw RuntimeException("Falha simulada antes do commit")
                }
            )
            assertTrue(failedTx.isFailure)
            // Base permanece exatamente como antes da falha (zero registros parciais gravados!)
            assertEquals(0, rollbackDb.fuelDao().getAllEntriesListSync().size)
            assertEquals(0, rollbackDb.tollDao().getAllEntriesListSync().size)
            assertEquals(0, rollbackDb.tripDao().getAllListSync().size)
            assertEquals(AppConstants.DEFAULT_VEHICLE_PLATE, rollbackDb.vehicleDao().getVehicle()!!.plate)
        } finally {
            rollbackDb.close()
        }
    }

    @Test
    fun fileBackedPopulatedDatabase_createsSafetyBinaryBackupBeforeCommit() = runBlocking {
        val dbName = "hist_safety_test_${System.nanoTime()}.db"
        val backupDir = File(tempDir, "safety_backups").apply { mkdirs() }
        val fileDb = Room.databaseBuilder(context, AutovexDatabase::class.java, dbName)
            .allowMainThreadQueries()
            .build()
        try {
            fileDb.seedInitialData()
            val v = fileDb.vehicleDao().getVehicle()!!.copy(
                brand = "Fiat",
                model = "Strada",
                plate = "BRA-9V90",
                year = 2023,
                vin = "9BD281000P0000001",
                tankCapacityLiters = 55.0,
                initialOdometer = 15000.0,
                currentOdometer = 15000.0
            )
            fileDb.vehicleDao().update(v)
            val fuelRepo = FuelRepositoryImpl(fileDb)
            fuelRepo.addFuelEntry(
                FuelEntryEntity(
                    vehicleId = 1L,
                    timestamp = 1_755_000_000_000L,
                    odometer = 15200.0,
                    liters = 25.0,
                    pricePerLiter = 5.90,
                    totalPrice = 147.50,
                    fuelType = "Gasolina Comum",
                    isFullTank = true
                )
            )

            val fileManager = HistoricalAdxImportManager(context, fileDb, prefs)
            val jsonFile = File(tempDir, "v9_safety.json").apply {
                writeText(buildV9ReferenceBackupJson(includeSha = true).toString(), Charsets.UTF_8)
            }
            val res = fileManager.importFromFile(
                file = jsonFile,
                createSafetyBackup = true,
                backupDirOverride = backupDir
            ).getOrThrow()

            assertNotNull(res.safetyBackupPath)
            val safetyFile = File(res.safetyBackupPath!!)
            assertTrue(safetyFile.exists())
            assertTrue(PreMigrationDatabaseBackup.validateBackup(safetyFile).isValid)
            // 1 pré-existente + 6 importados = 7 abastecimentos sem sobrescrita
            assertEquals(7, fileDb.fuelDao().getAllEntriesListSync().size)
        } finally {
            fileDb.close()
            context.deleteDatabase(dbName)
        }
    }
}
