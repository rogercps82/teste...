package com.example.backup

import android.app.Application
import android.content.Context
import android.os.Looper
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.adx.HistoricalAdxImportManager
import com.example.adx.PortableSafV9ToV10Adapter
import com.example.core.datastore.PreferencesManager
import com.example.data.repository.FuelRepositoryImpl
import com.example.data.repository.VehicleRepositoryImpl
import com.example.database.AutovexDatabase
import com.example.database.SyncUuidGenerator
import com.example.database.entity.FuelEntryEntity
import com.example.database.entity.VehicleEntity
import com.example.domain.model.BarAutonomyCalibrationEngine
import com.example.domain.model.BarAutonomySimulationRecord
import com.example.domain.model.CalibrationAssociationMode
import com.example.domain.model.CalibrationConfidenceStatus
import com.example.domain.model.CalibrationRevisionRecord
import com.example.domain.model.ChartsAdvancedAnalytics
import com.example.domain.model.FuelTypeCatalog
import com.example.domain.model.SaveMeasurementStatus
import com.example.domain.model.SimulationCalibrationStatus
import com.example.features.fuel.FuelUiState
import com.example.features.fuel.FuelViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30], application = Application::class)
class BarAutonomyBackupRestoreIntegrationTest {

    private lateinit var context: Context
    private lateinit var database: AutovexDatabase
    private lateinit var preferencesManager: PreferencesManager
    private lateinit var backupManager: BackupManager

    private val baseTimeMs = 1_750_000_000_000L
    private val hourMs = 3_600_000L
    private val gasKey = ChartsAdvancedAnalytics.fuelKey(FuelTypeCatalog.GASOLINA_COMUM)
    private val ethKey = ChartsAdvancedAnalytics.fuelKey(FuelTypeCatalog.ETANOL)

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, AutovexDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        preferencesManager = PreferencesManager(context)
        runBlocking {
            preferencesManager.saveAllLimits(emptyMap())
            preferencesManager.clearBarAutonomySimulationsForTesting()
        }
        backupManager = BackupManager(context, database, preferencesManager)
    }

    @After
    fun tearDown() {
        runBlocking { preferencesManager.clearBarAutonomySimulationsForTesting() }
        database.close()
    }

    private suspend fun seedVehicle(tankLiters: Double = 45.0) {
        database.vehicleDao().insertOrUpdate(
            VehicleEntity(
                id = 1L,
                brand = "Renault",
                model = "Sandero",
                year = 2022,
                plate = "AVX-2026",
                fuelType = "FLEX",
                tankCapacityLiters = tankLiters,
                initialOdometer = 40_000.0,
                currentOdometer = 50_000.0
            )
        )
    }

    private fun makeRefuel(
        id: Long,
        ts: Long,
        odometer: Double,
        liters: Double,
        fuelType: String = FuelTypeCatalog.GASOLINA_COMUM,
        isFullTank: Boolean = true,
        syncUuid: String = SyncUuidGenerator.newUuid()
    ): FuelEntryEntity = FuelEntryEntity(
        id = id,
        vehicleId = 1L,
        timestamp = ts,
        odometer = odometer,
        liters = liters,
        pricePerLiter = 6.0,
        totalPrice = liters * 6.0,
        fuelType = fuelType,
        gasStation = "Posto Teste",
        isFullTank = isFullTank,
        syncUuid = syncUuid,
        updatedAt = ts
    )

    private fun makeSimulation(
        id: String,
        bars: Int,
        fuelName: String = FuelTypeCatalog.GASOLINA_COMUM,
        timestampMs: Long,
        odometerKm: Double? = 50_000.0,
        associatedRefuel: FuelEntryEntity? = null,
        associationMode: CalibrationAssociationMode = if (associatedRefuel != null) CalibrationAssociationMode.AUTOMATIC else CalibrationAssociationMode.NONE,
        revisions: List<CalibrationRevisionRecord> = emptyList()
    ): BarAutonomySimulationRecord {
        val fuelKey = ChartsAdvancedAnalytics.fuelKey(fuelName)
        val initialLiters = BarAutonomyCalibrationEngine.calculateInitialVolumeLiters(bars, 45.0)
        val observed = associatedRefuel?.let { (45.0 - it.liters).coerceIn(0.0, 45.0) }
        return BarAutonomySimulationRecord(
            id = id,
            timestampMs = timestampMs,
            fuelName = fuelName,
            fuelKey = fuelKey,
            selectedBars = bars,
            tankCapacityLiters = 45.0,
            initialEstimatedLiters = initialLiters,
            avgConsumptionKmPerLiter = 12.0,
            estimatedAutonomyKm = (observed ?: initialLiters) * 12.0,
            status = if (observed != null) SimulationCalibrationStatus.CALIBRADA else SimulationCalibrationStatus.AGUARDANDO,
            associatedRefuelId = associatedRefuel?.id,
            associatedRefuelTimestampMs = associatedRefuel?.timestamp,
            associatedRefuelLiters = associatedRefuel?.liters,
            associatedRefuelSyncUuid = associatedRefuel?.syncUuid,
            observedLiters = observed,
            associationMode = associationMode,
            associationJustification = if (associatedRefuel != null) "Associação confiável" else null,
            blockAutoAssociation = false,
            revisionHistory = revisions,
            odometerKm = odometerKm,
            idempotencyKey = BarAutonomyCalibrationEngine.buildIdempotencyKey(fuelKey, bars, odometerKm, timestampMs)
        )
    }

    private suspend fun awaitFuelState(
        vm: FuelViewModel,
        predicate: (FuelUiState) -> Boolean
    ): FuelUiState = withTimeout(5_000L) {
        while (true) {
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            val current = vm.uiState.value
            if (predicate(current)) return@withTimeout current
            delay(15L)
        }
        @Suppress("UNREACHABLE_CODE")
        vm.uiState.value
    }

    // =========================================================================
    // CENÁRIO A — Exportação (MANUAL, AUTO e PORTABLE_SAF)
    // =========================================================================
    @Test
    fun cenarioA_exportManualAutoAndPortableSaf_includesAllThreeDataStoreKeysAndFullHistory() = runBlocking {
        seedVehicle(45.0)

        val ref1Uuid = SyncUuidGenerator.newUuid()
        val ref2Uuid = SyncUuidGenerator.newUuid()
        val ref1 = makeRefuel(10L, baseTimeMs + 1 * hourMs, 50_010.0, 25.0, FuelTypeCatalog.GASOLINA_COMUM, true, ref1Uuid)
        val ref2 = makeRefuel(11L, baseTimeMs + 25 * hourMs, 50_250.0, 35.0, FuelTypeCatalog.ETANOL, true, ref2Uuid)
        database.fuelDao().insertAll(listOf(ref1, ref2))

        val revision = CalibrationRevisionRecord(
            timestampMs = baseTimeMs + 2 * hourMs,
            action = "ASSOCIACAO_MANUAL",
            previousRefuelId = null,
            newRefuelId = ref1.id,
            justification = "Confirmado cupom fiscal do tanque cheio",
            previousRefuelSyncUuid = null,
            newRefuelSyncUuid = ref1Uuid
        )
        val recAssociatedGas = makeSimulation(
            id = "sim-gas-4",
            bars = 4,
            fuelName = FuelTypeCatalog.GASOLINA_COMUM,
            timestampMs = baseTimeMs,
            odometerKm = 50_005.0,
            associatedRefuel = ref1,
            associationMode = CalibrationAssociationMode.MANUAL,
            revisions = listOf(revision)
        )
        val recAssociatedEth = makeSimulation(
            id = "sim-eth-2",
            bars = 2,
            fuelName = FuelTypeCatalog.ETANOL,
            timestampMs = baseTimeMs + 24 * hourMs,
            odometerKm = 50_245.0,
            associatedRefuel = ref2
        )
        val recPendingGas = makeSimulation(
            id = "sim-gas-6-pending",
            bars = 6,
            fuelName = FuelTypeCatalog.GASOLINA_COMUM,
            timestampMs = baseTimeMs + 48 * hourMs,
            odometerKm = 50_400.0,
            associatedRefuel = null
        )

        preferencesManager.saveBarAutonomySimulations(listOf(recAssociatedGas, recAssociatedEth, recPendingGas))
        preferencesManager.saveBarAutonomyLastSelection(bars = 6, fuelName = FuelTypeCatalog.ETANOL)

        // 1. Exportar backup MANUAL
        val manualFile = backupManager.createManualBackup().getOrThrow()
        val manualJson = JSONObject(manualFile.readText(Charsets.UTF_8))

        // 2. Exportar backup AUTO
        val autoFile = backupManager.createAutoBackup().getOrThrow()
        val autoJson = JSONObject(autoFile.readText(Charsets.UTF_8))

        // 3. Exportar backup PORTABLE_SAF
        val safOut = ByteArrayOutputStream()
        val safExportResult = backupManager.exportBackupToStream(safOut)
        assertTrue("Exportação PORTABLE_SAF falhou: ${safExportResult.exceptionOrNull()}", safExportResult.isSuccess)
        val safRaw = safOut.toString(Charsets.UTF_8.name())
        val safJson = JSONObject(safRaw)

        listOf("MANUAL" to manualJson, "AUTO" to autoJson, "PORTABLE_SAF" to safJson).forEach { (label, root) ->
            assertEquals("backup_type divergente em $label", label, root.getString("backup_type"))
            val prefs = root.getJSONObject("preferences")
            assertTrue("$label deve conter bar_simulator_history_json", prefs.has("bar_simulator_history_json"))
            assertEquals("$label deve conter bar_simulator_last_bars", 6, prefs.getInt("bar_simulator_last_bars"))
            assertEquals("$label deve conter bar_simulator_last_fuel", FuelTypeCatalog.ETANOL, prefs.getString("bar_simulator_last_fuel"))

            val historyArr = prefs.getJSONArray("bar_simulator_history_json")
            assertEquals("$label deve exportar todos os 3 registros", 3, historyArr.length())

            val decoded = BarAutonomyCalibrationEngine.decodeRecordsFromJsonStrict(historyArr.toString()).getOrThrow()
            val gasRec = decoded.first { it.id == "sim-gas-4" }
            assertEquals(ref1.id, gasRec.associatedRefuelId)
            assertEquals(ref1Uuid, gasRec.associatedRefuelSyncUuid)
            assertEquals(20.0, gasRec.observedLiters!!, 0.001)
            assertEquals(50_005.0, gasRec.odometerKm!!, 0.001)
            assertEquals(1, gasRec.revisionHistory.size)
            assertEquals(ref1Uuid, gasRec.revisionHistory.first().newRefuelSyncUuid)
            assertEquals("Confirmado cupom fiscal do tanque cheio", gasRec.revisionHistory.first().justification)

            val counts = root.getJSONObject("record_counts")
            assertEquals(3, counts.getInt("bar_simulator_records"))
            assertEquals(2, counts.getInt("bar_simulator_associated"))
            assertEquals(1, counts.getInt("bar_simulator_pending"))
        }

        // Preview summary também reflete contagens e última seleção
        val summary = backupManager.readBackupSummaryFromFile(manualFile).getOrThrow()
        assertEquals(3, summary.barSimulatorRecordsCount)
        assertEquals(2, summary.barSimulatorAssociatedCount)
        assertEquals(1, summary.barSimulatorPendingCount)
        assertEquals(6, summary.barSimulatorLastBars)
        assertEquals(FuelTypeCatalog.ETANOL, summary.barSimulatorLastFuel)
        assertTrue(summary.integrityVerified)
        assertTrue(summary.unknownTopLevelFields.isEmpty())
    }

    // =========================================================================
    // CENÁRIO B — Restauração limpa + reinício do app + abertura do simulador
    // =========================================================================
    @Test
    fun cenarioB_cleanInstallRestoreAndAppRestart_recoversFullCalibrationHistoryLevelsAndAutonomy() = runBlocking {
        seedVehicle(45.0)
        // Dois tanques cheios para média real: 360 km / 30 L = 12 km/L
        val baseRef = makeRefuel(100L, baseTimeMs - 48 * hourMs, 49_640.0, 32.0, FuelTypeCatalog.GASOLINA_COMUM, true)
        val calRef4 = makeRefuel(101L, baseTimeMs + 1 * hourMs, 50_000.0, 30.0, FuelTypeCatalog.GASOLINA_COMUM, true)
        val calRef2 = makeRefuel(102L, baseTimeMs + 30 * hourMs, 50_360.0, 36.0, FuelTypeCatalog.GASOLINA_COMUM, true)
        database.fuelDao().insertAll(listOf(baseRef, calRef4, calRef2))

        val sim4 = makeSimulation("sim-4", 4, FuelTypeCatalog.GASOLINA_COMUM, baseTimeMs, 49_995.0, calRef4)
        val sim2 = makeSimulation("sim-2", 2, FuelTypeCatalog.GASOLINA_COMUM, baseTimeMs + 29 * hourMs, 50_355.0, calRef2)
        val simPending = makeSimulation("sim-6-pend", 6, FuelTypeCatalog.GASOLINA_COMUM, baseTimeMs + 60 * hourMs, 50_500.0, null)

        preferencesManager.saveBarAutonomySimulations(listOf(sim4, sim2, simPending))
        preferencesManager.saveBarAutonomyLastSelection(bars = 4, fuelName = FuelTypeCatalog.GASOLINA_COMUM)

        // Exporta PORTABLE_SAF
        val safOut = ByteArrayOutputStream()
        backupManager.exportBackupToStream(safOut).getOrThrow()
        val exportedJson = safOut.toString(Charsets.UTF_8.name())

        // Simula instalação limpa (novo banco Room em memória + DataStore completamente limpo)
        val cleanDb = Room.inMemoryDatabaseBuilder(context, AutovexDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            preferencesManager.clearBarAutonomySimulationsForTesting()
            assertTrue(preferencesManager.barAutonomySimulations.first().isEmpty())
            assertEquals(null to null, preferencesManager.barAutonomyLastSelection.first())

            val cleanBackupManager = BackupManager(context, cleanDb, preferencesManager)
            val restoreRes = cleanBackupManager.restoreFromJsonString(exportedJson)
            assertTrue("Restauração limpa falhou: ${restoreRes.exceptionOrNull()}", restoreRes.isSuccess)

            // Simula reinício do aplicativo abrindo FuelViewModel novo
            val fuelRepo = FuelRepositoryImpl(cleanDb, preferencesManager)
            val vehicleRepo = VehicleRepositoryImpl(cleanDb, preferencesManager)
            val vmStore = ViewModelStore()
            val restartedVm = ViewModelProvider(
                vmStore,
                object : ViewModelProvider.Factory {
                    @Suppress("UNCHECKED_CAST")
                    override fun <T : ViewModel> create(modelClass: Class<T>): T = FuelViewModel(
                        fuelRepository = fuelRepo,
                        vehicleRepository = vehicleRepo,
                        preferencesManager = preferencesManager,
                        computationDispatcher = Dispatchers.Unconfined
                    ) as T
                }
            )[FuelViewModel::class.java]
            val collectJob = launch(Dispatchers.Unconfined) { restartedVm.uiState.collect {} }
            try {
                val uiState = awaitFuelState(restartedVm) {
                    it.vehicle != null &&
                        it.simulator.barAutonomy.allSavedSimulations.size == 3 &&
                        it.simulator.barAutonomy.calibrationSummary.calibratedLevelsCount == 2 &&
                        it.simulator.barAutonomy.selectedBars == 4
                }

                val barState = uiState.simulator.barAutonomy
                assertEquals(FuelTypeCatalog.GASOLINA_COMUM, barState.selectedFuelName)
                assertEquals(4, barState.selectedBars)
                assertEquals(2, barState.calibrationSummary.calibratedLevelsCount)
                assertTrue(barState.calibrationSummary.levels.first { it.barLevel == 4 }.isCalibrated)
                assertTrue(barState.calibrationSummary.levels.first { it.barLevel == 2 }.isCalibrated)
                assertFalse(barState.calibrationSummary.levels.first { it.barLevel == 6 }.isCalibrated)

                // Valores observados preservados (45 - 30 = 15L em 4/9; 45 - 36 = 9L em 2/9)
                val restoredSim4 = barState.allSavedSimulations.first { it.id == "sim-4" }
                val restoredSim2 = barState.allSavedSimulations.first { it.id == "sim-2" }
                val restoredPending = barState.allSavedSimulations.first { it.id == "sim-6-pend" }
                assertEquals(15.0, restoredSim4.observedLiters!!, 0.001)
                assertEquals(9.0, restoredSim2.observedLiters!!, 0.001)
                assertEquals(SimulationCalibrationStatus.AGUARDANDO, restoredPending.status)
                assertNull(restoredPending.associatedRefuelId)

                // Autonomia continua funcionando com média histórica real e volume calibrado
                assertTrue(barState.calculation.isUsingCalibratedVolume)
                assertEquals(15.0, barState.calculation.activeEstimatedLiters, 0.001)
                assertNotNull(barState.calculation.historicalAvgKmPerLiter)
                assertNotNull(barState.calculation.estimatedAutonomyKm)
                assertTrue(barState.calculation.estimatedAutonomyKm!! > 0.0)

                // Nível 4 já calibrado -> botão SALVAR MEDIÇÃO desabilitado; nível 6 pendente -> habilitado
                assertFalse(barState.calculation.canSaveMeasurement)
                restartedVm.onSelectBarLevel(6)
                val stateLvl6 = awaitFuelState(restartedVm) { it.simulator.barAutonomy.selectedBars == 6 }
                assertTrue(stateLvl6.simulator.barAutonomy.calculation.canSaveMeasurement)
            } finally {
                collectJob.cancel()
                vmStore.clear()
                Shadows.shadowOf(Looper.getMainLooper()).idle()
            }
        } finally {
            cleanDb.close()
        }
    }

    // =========================================================================
    // CENÁRIO C — IDs locais diferentes com mesmo syncUuid
    // =========================================================================
    @Test
    fun cenarioC_differentLocalRefuelIds_preservesAssociationBySyncUuidAndUpdatesLocalId() = runBlocking {
        seedVehicle(45.0)
        val stableUuid = SyncUuidGenerator.newUuid()
        val originalRefuel = makeRefuel(
            id = 15L,
            ts = baseTimeMs + 1 * hourMs,
            odometer = 50_100.0,
            liters = 27.0,
            fuelType = FuelTypeCatalog.GASOLINA_COMUM,
            isFullTank = true,
            syncUuid = stableUuid
        )
        database.fuelDao().insert(originalRefuel)

        val sim = makeSimulation(
            id = "sim-sync-1",
            bars = 4,
            fuelName = FuelTypeCatalog.GASOLINA_COMUM,
            timestampMs = baseTimeMs,
            odometerKm = 50_095.0,
            associatedRefuel = originalRefuel
        )
        preferencesManager.saveBarAutonomySimulations(listOf(sim))
        preferencesManager.saveBarAutonomyLastSelection(4, FuelTypeCatalog.GASOLINA_COMUM)

        // Exporta backup e altera o ID local de fuel_entries no JSON (simulando remapeamento de ID: 15 -> 777)
        val safOut = ByteArrayOutputStream()
        backupManager.exportBackupToStream(safOut).getOrThrow()
        val json = JSONObject(safOut.toString(Charsets.UTF_8.name()))
        json.getJSONArray("fuel_entries").getJSONObject(0).put("id", 777L)
        json.put("integrity_sha256", BackupManager.computePayloadIntegritySha256(json))

        // Restaura em ambiente limpo onde o abastecimento entra com ID 777 e o mesmo syncUuid
        val cleanDb = Room.inMemoryDatabaseBuilder(context, AutovexDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            preferencesManager.clearBarAutonomySimulationsForTesting()
            val cleanBackupManager = BackupManager(context, cleanDb, preferencesManager)
            val restoreRes = cleanBackupManager.restoreFromJsonString(json.toString())
            assertTrue("Restauração com ID remapeado falhou: ${restoreRes.exceptionOrNull()}", restoreRes.isSuccess)

            val restoredRecords = preferencesManager.readBarAutonomySnapshotStrict().records
            assertEquals(1, restoredRecords.size)
            val restoredSim = restoredRecords.single()
            assertEquals("Novo ID local do Room deve ter sido atualizado", 777L, restoredSim.associatedRefuelId)
            assertEquals("syncUuid original deve ser preservado", stableUuid, restoredSim.associatedRefuelSyncUuid)
            assertEquals(18.0, restoredSim.observedLiters!!, 0.001)
            assertEquals(SimulationCalibrationStatus.CALIBRADA, restoredSim.status)
        } finally {
            cleanDb.close()
        }
    }

    // =========================================================================
    // CENÁRIO D — Colisão de IDs numéricos com syncUuid diferente
    // =========================================================================
    @Test
    fun cenarioD_numericIdCollisionWithDifferentSyncUuid_neverAssociatesWrongRefuel() {
        val originalUuid = SyncUuidGenerator.newUuid()
        val collidingOtherUuid = SyncUuidGenerator.newUuid()

        val originalRefuelStub = makeRefuel(
            id = 42L,
            ts = baseTimeMs + 1 * hourMs,
            odometer = 50_020.0,
            liters = 25.0,
            fuelType = FuelTypeCatalog.GASOLINA_COMUM,
            isFullTank = true,
            syncUuid = originalUuid
        )
        val sim = makeSimulation(
            id = "sim-collision-check",
            bars = 4,
            fuelName = FuelTypeCatalog.GASOLINA_COMUM,
            timestampMs = baseTimeMs,
            odometerKm = 50_015.0,
            associatedRefuel = originalRefuelStub
        )

        // No Room restaurado, o ID 42 agora pertence a OUTRO abastecimento (syncUuid diferente!)
        val collidingRefuel = makeRefuel(
            id = 42L,
            ts = baseTimeMs + 1 * hourMs,
            odometer = 50_020.0,
            liters = 12.0,
            fuelType = FuelTypeCatalog.GASOLINA_COMUM,
            isFullTank = true,
            syncUuid = collidingOtherUuid
        )

        val result = BarAutonomyCalibrationEngine.reconcileAutoAssociations(
            savedRecords = listOf(sim),
            fuelEntries = listOf(collidingRefuel),
            currentTankCapacityLiters = 45.0
        )

        val reconciled = result.updatedRecords.single()
        assertNull("Nunca deve associar abastecimento com syncUuid diferente mesmo com mesmo ID local", reconciled.associatedRefuelId)
        assertNull(reconciled.associatedRefuelSyncUuid)
        assertNull(reconciled.observedLiters)
        assertEquals(SimulationCalibrationStatus.AGUARDANDO, reconciled.status)
    }

    // =========================================================================
    // CENÁRIO E — Registro legado sem associatedRefuelSyncUuid
    // =========================================================================
    @Test
    fun cenarioE_legacyRecordWithoutSyncUuid_onlyPreservesReliableMatchAndRejectsAmbiguousCollision() {
        val reliableUuid = SyncUuidGenerator.newUuid()
        val reliableRefuel = makeRefuel(
            id = 55L,
            ts = baseTimeMs + 1 * hourMs,
            odometer = 50_010.0,
            liters = 26.0,
            fuelType = FuelTypeCatalog.GASOLINA_COMUM,
            isFullTank = true,
            syncUuid = reliableUuid
        )
        // Registro legado confiável (sem syncUuid, mas combustível, tanque cheio, data, litros e hodômetro batem)
        val legacyReliable = BarAutonomySimulationRecord(
            id = "legacy-ok",
            timestampMs = baseTimeMs,
            fuelName = FuelTypeCatalog.GASOLINA_COMUM,
            fuelKey = gasKey,
            selectedBars = 4,
            tankCapacityLiters = 45.0,
            initialEstimatedLiters = 20.0,
            avgConsumptionKmPerLiter = 12.0,
            estimatedAutonomyKm = 228.0,
            status = SimulationCalibrationStatus.CALIBRADA,
            associatedRefuelId = 55L,
            associatedRefuelTimestampMs = baseTimeMs + 1 * hourMs,
            associatedRefuelLiters = 26.0,
            associatedRefuelSyncUuid = null,
            observedLiters = 19.0,
            associationMode = CalibrationAssociationMode.AUTOMATIC,
            odometerKm = 50_005.0
        )

        val okRes = BarAutonomyCalibrationEngine.reconcileAutoAssociations(
            savedRecords = listOf(legacyReliable),
            fuelEntries = listOf(reliableRefuel),
            currentTankCapacityLiters = 45.0
        )
        val kept = okRes.updatedRecords.single()
        assertEquals(55L, kept.associatedRefuelId)
        assertEquals("Registro legado confiável deve receber backfill de syncUuid", reliableUuid, kept.associatedRefuelSyncUuid)
        assertEquals(19.0, kept.observedLiters!!, 0.001)

        // Registro legado com colisão de ID (ID 55 agora aponta para abastecimento em outro dia / litros divergentes)
        val collidingLegacyRefuel = makeRefuel(
            id = 55L,
            ts = baseTimeMs + 72 * hourMs,
            odometer = 50_500.0,
            liters = 39.0,
            fuelType = FuelTypeCatalog.GASOLINA_COMUM,
            isFullTank = true
        )
        val collisionRes = BarAutonomyCalibrationEngine.reconcileAutoAssociations(
            savedRecords = listOf(legacyReliable),
            fuelEntries = listOf(collidingLegacyRefuel),
            currentTankCapacityLiters = 45.0
        )
        val rejected = collisionRes.updatedRecords.single()
        assertNull("Registro legado com colisão de ID deve ficar pendente", rejected.associatedRefuelId)
        assertNull(rejected.observedLiters)
        assertEquals(SimulationCalibrationStatus.AGUARDANDO, rejected.status)
    }

    // =========================================================================
    // CENÁRIO F — Backups antigos (sem campos do simulador)
    // =========================================================================
    @Test
    fun cenarioF_legacyBackupWithoutBarSimulatorFields_restoresNormallyAndPreservesVehicleAndRefuels() = runBlocking {
        // Pre-popula calibração local anterior para confirmar que backup legado não contamina estado
        preferencesManager.saveBarAutonomyLastSelection(7, FuelTypeCatalog.ETANOL)

        val legacyV9Json = JSONObject().apply {
            put("app", BackupManager.APP_NAME)
            put("schema_version", 9)
            put("room_db_version", 10)
            put("timestamp", baseTimeMs)
            put("backup_type", "PORTABLE_SAF")
            put("vehicle", JSONObject().apply {
                put("id", 1L)
                put("brand", "Renault")
                put("model", "Sandero")
                put("year", 2022)
                put("plate", "OLD-0009")
                put("fuelType", "FLEX")
                put("tankCapacityLiters", 45.0)
                put("initialOdometer", 30_000.0)
                put("currentOdometer", 30_400.0)
            })
            put("fuel_entries", JSONArray().apply {
                put(JSONObject().apply {
                    put("id", 1L)
                    put("vehicleId", 1L)
                    put("timestamp", baseTimeMs - 24 * hourMs)
                    put("odometer", 30_000.0)
                    put("liters", 35.0)
                    put("pricePerLiter", 5.8)
                    put("totalPrice", 203.0)
                    put("fuelType", FuelTypeCatalog.GASOLINA_COMUM)
                    put("isFullTank", true)
                })
                put(JSONObject().apply {
                    put("id", 2L)
                    put("vehicleId", 1L)
                    put("timestamp", baseTimeMs)
                    put("odometer", 30_400.0)
                    put("liters", 32.0)
                    put("pricePerLiter", 5.8)
                    put("totalPrice", 185.6)
                    put("fuelType", FuelTypeCatalog.GASOLINA_COMUM)
                    put("isFullTank", true)
                })
            })
            put("preferences", JSONObject().apply {
                put("auto_backup_enabled", true)
                put("home_address", "Av. Paulista, 100")
            })
        }.toString()

        val res = backupManager.restoreFromJsonString(legacyV9Json)
        assertTrue("Restauração de backup legado falhou: ${res.exceptionOrNull()}", res.isSuccess)

        val restoredEntries = database.fuelDao().getAllEntriesListSync()
        assertEquals(2, restoredEntries.size)
        assertEquals("OLD-0009", database.vehicleDao().getVehicle()?.plate)

        // Simulador inicia sem calibração anterior, mas média histórica real (400 km / 32 L = 12.5 km/L) funciona
        val barSnapshot = preferencesManager.readBarAutonomySnapshotStrict()
        assertTrue(barSnapshot.records.isEmpty())
        assertNull(barSnapshot.lastBars)
        assertNull(barSnapshot.lastFuel)

        val (calc, summary) = BarAutonomyCalibrationEngine.evaluateCurrentSimulation(
            selectedBars = 4,
            selectedFuelName = FuelTypeCatalog.GASOLINA_COMUM,
            vehicle = VehicleRepositoryImpl(database, preferencesManager).getVehicleFlow().first(),
            fuelEntries = restoredEntries,
            savedRecords = barSnapshot.records
        )
        assertEquals(0, summary.calibratedLevelsCount)
        assertEquals(CalibrationConfidenceStatus.INICIAL, summary.confidenceStatus)
        assertEquals(12.5, calc.historicalAvgKmPerLiter!!, 0.01)
        assertEquals(20.0 * 12.5, calc.estimatedAutonomyKm!!, 0.1)
    }

    // =========================================================================
    // CENÁRIO G — Calibração completa (8/8 Gasolina + Etanol independente)
    // =========================================================================
    @Test
    fun cenarioG_fullEightLevelCalibrationRestore_keepsGasolineCompleteDisabledAndEthanolIndependent() = runBlocking {
        seedVehicle(45.0)
        // Base de consumo para Gasolina e Etanol
        val refuels = mutableListOf<FuelEntryEntity>()
        val baseGas = makeRefuel(1L, baseTimeMs - 100 * hourMs, 48_000.0, 35.0, FuelTypeCatalog.GASOLINA_COMUM, true)
        val baseEth = makeRefuel(2L, baseTimeMs - 90 * hourMs, 48_250.0, 35.0, FuelTypeCatalog.ETANOL, true)
        refuels.add(baseGas)
        refuels.add(baseEth)

        val gasSims = (1..8).map { lvl ->
            val ts = baseTimeMs + lvl * 12 * hourMs
            val ref = makeRefuel(
                id = 100L + lvl,
                ts = ts + 30 * 60_000L,
                odometer = 48_500.0 + lvl * 100.0,
                liters = 45.0 - lvl * 5.0,
                fuelType = FuelTypeCatalog.GASOLINA_COMUM,
                isFullTank = true
            )
            refuels.add(ref)
            makeSimulation("gas-$lvl", lvl, FuelTypeCatalog.GASOLINA_COMUM, ts, 48_495.0 + lvl * 100.0, ref)
        }
        val ethSims = (1..3).map { lvl ->
            val ts = baseTimeMs + (200 + lvl * 12) * hourMs
            val ref = makeRefuel(
                id = 200L + lvl,
                ts = ts + 30 * 60_000L,
                odometer = 50_000.0 + lvl * 90.0,
                liters = 45.0 - lvl * 5.0,
                fuelType = FuelTypeCatalog.ETANOL,
                isFullTank = true
            )
            refuels.add(ref)
            makeSimulation("eth-$lvl", lvl, FuelTypeCatalog.ETANOL, ts, 49_995.0 + lvl * 90.0, ref)
        }
        database.fuelDao().insertAll(refuels)
        preferencesManager.saveBarAutonomySimulations(gasSims + ethSims)
        preferencesManager.saveBarAutonomyLastSelection(bars = 5, fuelName = FuelTypeCatalog.GASOLINA_COMUM)

        // Exporta e restaura em ambiente limpo
        val backupFile = backupManager.createManualBackup().getOrThrow()
        val cleanDb = Room.inMemoryDatabaseBuilder(context, AutovexDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            preferencesManager.clearBarAutonomySimulationsForTesting()
            val cleanBackupManager = BackupManager(context, cleanDb, preferencesManager)
            assertTrue(cleanBackupManager.restoreBackup(backupFile).isSuccess)

            val vmStore = ViewModelStore()
            val vm = ViewModelProvider(
                vmStore,
                object : ViewModelProvider.Factory {
                    @Suppress("UNCHECKED_CAST")
                    override fun <T : ViewModel> create(modelClass: Class<T>): T = FuelViewModel(
                        fuelRepository = FuelRepositoryImpl(cleanDb, preferencesManager),
                        vehicleRepository = VehicleRepositoryImpl(cleanDb, preferencesManager),
                        preferencesManager = preferencesManager,
                        computationDispatcher = Dispatchers.Unconfined
                    ) as T
                }
            )[FuelViewModel::class.java]
            val job = launch(Dispatchers.Unconfined) { vm.uiState.collect {} }
            try {
                // Gasolina deve estar 8/8 completa com SALVAR MEDIÇÃO desativado
                val gasState = awaitFuelState(vm) {
                    it.vehicle != null &&
                        it.simulator.barAutonomy.selectedFuelName == FuelTypeCatalog.GASOLINA_COMUM &&
                        it.simulator.barAutonomy.calibrationSummary.isCalibrationComplete
                }
                assertEquals(8, gasState.simulator.barAutonomy.calibrationSummary.calibratedLevelsCount)
                assertEquals(CalibrationConfidenceStatus.CALIBRACAO_CONSOLIDADA, gasState.simulator.barAutonomy.calibrationSummary.confidenceStatus)
                assertFalse(gasState.simulator.barAutonomy.calculation.canSaveMeasurement)
                assertEquals(SaveMeasurementStatus.CALIBRATION_COMPLETE, gasState.simulator.barAutonomy.calculation.saveMeasurementStatus)
                assertEquals(8, gasState.simulator.barAutonomy.historyForSelectedFuel.size)
                assertEquals(8, gasState.simulator.barAutonomy.chartCalibrationSummary.levels.count { it.isCalibrated })
                assertNotNull(gasState.simulator.barAutonomy.calculation.estimatedAutonomyKm)

                // Etanol mantém estado independente (3/8) e botão habilitado no nível 4/9 pendente
                vm.onSelectBarFuel(FuelTypeCatalog.ETANOL)
                vm.onSelectBarLevel(4)
                val ethState = awaitFuelState(vm) {
                    it.simulator.barAutonomy.selectedFuelName == FuelTypeCatalog.ETANOL &&
                        it.simulator.barAutonomy.selectedBars == 4
                }
                assertEquals(3, ethState.simulator.barAutonomy.calibrationSummary.calibratedLevelsCount)
                assertFalse(ethState.simulator.barAutonomy.calibrationSummary.isCalibrationComplete)
                assertTrue(ethState.simulator.barAutonomy.calculation.canSaveMeasurement)
                assertEquals(3, ethState.simulator.barAutonomy.historyForSelectedFuel.size)
            } finally {
                job.cancel()
                vmStore.clear()
                Shadows.shadowOf(Looper.getMainLooper()).idle()
            }
        } finally {
            cleanDb.close()
        }
    }

    // =========================================================================
    // Integridade, erro de DataStore e compatibilidade com ADX 1.0
    // =========================================================================
    @Test
    fun dataStoreWriteFailure_failsRestoreAndPreservesPreviousHistory() = runBlocking {
        seedVehicle(45.0)
        val ref = makeRefuel(10L, baseTimeMs + hourMs, 50_010.0, 25.0)
        database.fuelDao().insert(ref)
        val sim = makeSimulation("sim-1", 4, FuelTypeCatalog.GASOLINA_COMUM, baseTimeMs, 50_005.0, ref)
        preferencesManager.saveBarAutonomySimulations(listOf(sim))
        val backupFile = backupManager.createManualBackup().getOrThrow()

        val failingPrefs = object : PreferencesManager(context) {
            override suspend fun saveBarAutonomySimulations(records: List<BarAutonomySimulationRecord>) {
                throw IOException("Disco cheio simulado no DataStore")
            }
        }
        val failingBackupManager = BackupManager(context, database, failingPrefs)
        val result = failingBackupManager.restoreBackup(backupFile)
        assertTrue("Falha no DataStore nunca deve retornar sucesso na restauração", result.isFailure)
        assertTrue(result.exceptionOrNull()?.message?.contains("9 barras") == true)
        assertFalse("Flag de restauração deve ser liberada mesmo em erro", BackupManager.isRestoreInProgress.value)
    }

    @Test
    fun portableSafWithBarCalibration_remains100PercentCompatibleWithAdxHistoricalImportAndNeverOverwritesLocalCalibration() = runBlocking {
        seedVehicle(45.0)
        val refUuid = SyncUuidGenerator.newUuid()
        val ref = makeRefuel(10L, baseTimeMs + hourMs, 50_010.0, 25.0, FuelTypeCatalog.GASOLINA_COMUM, true, refUuid)
        database.fuelDao().insert(ref)
        val exportedSim = makeSimulation("sim-in-backup", 4, FuelTypeCatalog.GASOLINA_COMUM, baseTimeMs, 50_005.0, ref)
        preferencesManager.saveBarAutonomySimulations(listOf(exportedSim))
        preferencesManager.saveBarAutonomyLastSelection(4, FuelTypeCatalog.GASOLINA_COMUM)

        val safOut = ByteArrayOutputStream()
        backupManager.exportBackupToStream(safOut).getOrThrow()
        val safJson = safOut.toString(Charsets.UTF_8.name())

        // 1. PortableSafV9ToV10Adapter valida sem erros nem campos desconhecidos (ADX 1.0 intacto)
        val converted = PortableSafV9ToV10Adapter.parseAndConvert(safJson).getOrThrow()
        assertTrue("Nenhum campo de nível superior desconhecido esperado: ${converted.unknownFields}", converted.unknownFields.isEmpty())
        assertTrue(converted.integrityVerified)

        // 2. HistoricalAdxImportManager importa em banco limpo sem sobrescrever calibração local já existente
        val targetDb = Room.inMemoryDatabaseBuilder(context, AutovexDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val localSim = makeSimulation(
                id = "local-existing-cal",
                bars = 5,
                fuelName = FuelTypeCatalog.GASOLINA_COMUM,
                timestampMs = baseTimeMs,
                odometerKm = 50_005.0,
                associatedRefuel = ref.copy(id = 999L) // ID antigo local 999, mesmo syncUuid!
            )
            preferencesManager.saveBarAutonomySimulations(listOf(localSim))

            val adxImportManager = HistoricalAdxImportManager(context, targetDb, preferencesManager)
            val preview = adxImportManager.analyzeFromRawJson(safJson, "saf_with_bar_cal.json").getOrThrow()
            assertTrue("Preview ADX deve ser válido: ${preview.blockingReasons}", preview.canConfirm)
            val commit = adxImportManager.importFromRawJson(
                rawJson = safJson,
                sourceLabel = "saf_with_bar_cal.json",
                createSafetyBackup = false
            ).getOrThrow()
            assertTrue(commit.insertedCount >= 1)

            // Calibração local NÃO foi sobrescrita por "sim-in-backup", e seu associatedRefuelId foi atualizado via syncUuid!
            val afterImport = preferencesManager.readBarAutonomySnapshotStrict().records
            assertEquals(1, afterImport.size)
            assertEquals("local-existing-cal", afterImport.single().id)
            val importedFuelId = targetDb.fuelDao().getAllEntriesListSync().single().id
            assertEquals(importedFuelId, afterImport.single().associatedRefuelId)
            assertEquals(refUuid, afterImport.single().associatedRefuelSyncUuid)
        } finally {
            targetDb.close()
        }
    }
}
