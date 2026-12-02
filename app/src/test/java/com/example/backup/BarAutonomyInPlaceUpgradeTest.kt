package com.example.backup

import android.app.Application
import android.content.Context
import android.os.Looper
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.BuildConfig
import com.example.core.constants.AppConstants
import com.example.core.datastore.PreferencesManager
import com.example.data.repository.FuelRepositoryImpl
import com.example.data.repository.VehicleRepositoryImpl
import com.example.database.AutovexDatabase
import com.example.database.SyncUuidGenerator
import com.example.database.entity.FuelEntryEntity
import com.example.database.entity.VehicleEntity
import com.example.domain.model.BarAutonomyCalibrationEngine
import com.example.domain.model.CalibrationConfidenceStatus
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

/**
 * Testes obrigatórios de atualização in-place (instalando a nova versão sobre a versão existente
 * sem desinstalar nem limpar os dados do aplicativo), validando:
 * 1. Identidade do aplicativo e chaves do DataStore inalteradas.
 * 2. Leitura do DataStore no formato JSON da versão antiga (sem campos novos opcionais).
 * 3. Preservação integral do histórico, associações, níveis calibrados e seleção de barras/combustível.
 * 4. Ausência de reinicialização automática da calibração após atualização e reinicializações.
 * 5. Funcionamento do simulador e do botão SALVAR MEDIÇÃO após atualização e reinício.
 * 6. Exportação (MANUAL, AUTO, PORTABLE_SAF) e restauração futura preservando os dados migrados.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30], application = Application::class)
class BarAutonomyInPlaceUpgradeTest {

    private lateinit var context: Context
    private lateinit var database: AutovexDatabase
    private lateinit var preferencesManager: PreferencesManager
    private lateinit var backupManager: BackupManager

    private val baseTimeMs = 1_755_000_000_000L
    private val hourMs = 3_600_000L

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, AutovexDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        preferencesManager = PreferencesManager(context)
        runBlocking {
            preferencesManager.clearBarAutonomySimulationsForTesting()
        }
        backupManager = BackupManager(context, database, preferencesManager)
    }

    @After
    fun tearDown() {
        runBlocking { preferencesManager.clearBarAutonomySimulationsForTesting() }
        database.close()
    }

    private suspend fun awaitFuelState(
        vm: FuelViewModel,
        predicate: (FuelUiState) -> Boolean
    ): FuelUiState {
        return try {
            withTimeout(5_000L) {
                while (true) {
                    Shadows.shadowOf(Looper.getMainLooper()).idle()
                    val current = vm.uiState.value
                    if (predicate(current)) return@withTimeout current
                    delay(15L)
                }
                @Suppress("UNREACHABLE_CODE")
                vm.uiState.value
            }
        } catch (e: kotlinx.coroutines.TimeoutCancellationException) {
            val s = vm.uiState.value
            val bar = s.simulator.barAutonomy
            throw AssertionError(
                "awaitFuelState timeout: vehicle=${s.vehicle?.id}/${s.vehicle?.tankCapacityLiters}, " +
                    "entries=${s.allEntries.size}, selectedBars=${bar.selectedBars}, " +
                    "selectedFuel=${bar.selectedFuelName}, saved=${bar.allSavedSimulations.size}, " +
                    "calibrated=${bar.calibrationSummary.calibratedLevelsCount}",
                e
            )
        }
    }

    @Test
    fun appIdentityAndDataStoreKeys_remainUnchangedForInPlaceUpdate() {
        assertEquals("com.aistudio.autovex.krtxqp", BuildConfig.APPLICATION_ID)
        assertTrue("versionCode deve ser >= 1 para atualização in-place", BuildConfig.VERSION_CODE >= 1)
        assertEquals("autovex_preferences", AppConstants.DATASTORE_NAME)
        assertEquals("key_bar_simulator_history_json", PreferencesManager.KEY_BAR_SIMULATOR_HISTORY_JSON.name)
        assertEquals("key_bar_simulator_last_bars", PreferencesManager.KEY_BAR_SIMULATOR_LAST_BARS.name)
        assertEquals("key_bar_simulator_last_fuel", PreferencesManager.KEY_BAR_SIMULATOR_LAST_FUEL.name)
    }

    @Test
    fun inPlaceUpgrade_readsLegacyDataStoreJson_preservesCalibrationAcrossRestarts_andKeepsSaveButtonFunctional() = runBlocking {
        // 1. Estado existente no dispositivo ANTES da atualização (Room intacto + DataStore no formato antigo)
        database.vehicleDao().insertOrUpdate(
            VehicleEntity(
                id = 1L,
                brand = "Renault",
                model = "Sandero",
                year = 2022,
                plate = "AVX-2026",
                fuelType = "FLEX",
                tankCapacityLiters = 50.0,
                initialOdometer = 230_000.0,
                currentOdometer = 231_600.0
            )
        )

        val refBaseUuid = SyncUuidGenerator.newUuid()
        val refLvl4Uuid = SyncUuidGenerator.newUuid()
        val refLvl2Uuid = SyncUuidGenerator.newUuid()
        val refEth5Uuid = SyncUuidGenerator.newUuid()

        val refBase = FuelEntryEntity(
            id = 10L,
            vehicleId = 1L,
            timestamp = baseTimeMs - 72 * hourMs,
            odometer = 230_800.0,
            liters = 35.0,
            pricePerLiter = 5.99,
            totalPrice = 209.65,
            fuelType = FuelTypeCatalog.GASOLINA_COMUM,
            gasStation = "Posto Antigo",
            isFullTank = true,
            syncUuid = refBaseUuid,
            updatedAt = baseTimeMs - 72 * hourMs
        )
        val refLvl4 = FuelEntryEntity(
            id = 11L,
            vehicleId = 1L,
            timestamp = baseTimeMs + 1 * hourMs,
            odometer = 231_160.0,
            liters = 30.0, // 360 km / 30 L = 12.0 km/L; observado = 50 - 30 = 20.0 L
            pricePerLiter = 6.00,
            totalPrice = 180.0,
            fuelType = FuelTypeCatalog.GASOLINA_COMUM,
            gasStation = "Posto Centro",
            isFullTank = true,
            syncUuid = refLvl4Uuid,
            updatedAt = baseTimeMs + 1 * hourMs
        )
        val refLvl2 = FuelEntryEntity(
            id = 12L,
            vehicleId = 1L,
            timestamp = baseTimeMs + 48 * hourMs,
            odometer = 231_520.0,
            liters = 40.0, // observado = 50 - 40 = 10.0 L
            pricePerLiter = 6.00,
            totalPrice = 240.0,
            fuelType = FuelTypeCatalog.GASOLINA_COMUM,
            gasStation = "Posto Sul",
            isFullTank = true,
            syncUuid = refLvl2Uuid,
            updatedAt = baseTimeMs + 48 * hourMs
        )
        val refEth5 = FuelEntryEntity(
            id = 13L,
            vehicleId = 1L,
            timestamp = baseTimeMs + 72 * hourMs,
            odometer = 231_600.0,
            liters = 22.0, // observado = 50 - 22 = 28.0 L
            pricePerLiter = 4.10,
            totalPrice = 90.20,
            fuelType = FuelTypeCatalog.ETANOL,
            gasStation = "Posto Etanol",
            isFullTank = true,
            syncUuid = refEth5Uuid,
            updatedAt = baseTimeMs + 72 * hourMs
        )
        database.fuelDao().insertAll(listOf(refBase, refLvl4, refLvl2, refEth5))

        // Grava JSON no formato de versões anteriores diretamente na chave KEY_BAR_SIMULATOR_HISTORY_JSON:
        // - Registro 1: formato legado SEM associatedRefuelSyncUuid, SEM odometerKm, SEM idempotencyKey,
        //   SEM fuelKey, SEM blockAutoAssociation e SEM revisionHistory.
        // - Registro 2: formato intermediário COM associatedRefuelSyncUuid e revisão antiga SEM previous/newRefuelSyncUuid.
        // - Registro 3: Etanol calibrado com syncUuid.
        // - Registro 4: Gasolina nível 6/9 pendente (AGUARDANDO).
        val legacyHistoryJson = JSONArray().apply {
            put(
                JSONObject().apply {
                    put("id", "legacy-v1-gas-4")
                    put("timestampMs", baseTimeMs)
                    put("fuelName", FuelTypeCatalog.GASOLINA_COMUM)
                    // fuelKey ausente propositalmente (formato antigo)
                    put("selectedBars", 4)
                    put("tankCapacityLiters", 50.0)
                    put("initialEstimatedLiters", 22.2222)
                    put("avgConsumptionKmPerLiter", 12.0)
                    put("estimatedAutonomyKm", 240.0)
                    put("status", "CALIBRADA")
                    put("associatedRefuelId", 11L)
                    put("associatedRefuelTimestampMs", refLvl4.timestamp)
                    put("associatedRefuelLiters", 30.0)
                    put("observedLiters", 20.0)
                    put("associationMode", "AUTOMATIC")
                    // associatedRefuelSyncUuid, odometerKm, idempotencyKey, revisionHistory ausentes!
                }
            )
            put(
                JSONObject().apply {
                    put("id", "prev-v2-gas-2")
                    put("timestampMs", baseTimeMs + 47 * hourMs)
                    put("fuelName", FuelTypeCatalog.GASOLINA_COMUM)
                    put("fuelKey", ChartsAdvancedAnalytics.fuelKey(FuelTypeCatalog.GASOLINA_COMUM))
                    put("selectedBars", 2)
                    put("tankCapacityLiters", 50.0)
                    put("initialEstimatedLiters", 11.1111)
                    put("status", "CALIBRADA")
                    put("associatedRefuelId", 999L) // ID local divergente, mas syncUuid bate com refLvl2 (id=12)!
                    put("associatedRefuelTimestampMs", refLvl2.timestamp)
                    put("associatedRefuelLiters", 40.0)
                    put("associatedRefuelSyncUuid", refLvl2Uuid)
                    put("observedLiters", 10.0)
                    put("associationMode", "MANUAL")
                    put("associationJustification", "Vinculado manualmente na versão anterior")
                    put(
                        "revisionHistory",
                        JSONArray().apply {
                            put(
                                JSONObject().apply {
                                    put("timestampMs", baseTimeMs + 49 * hourMs)
                                    put("action", "ASSOCIACAO_MANUAL")
                                    put("newRefuelId", 999L)
                                    put("justification", "Revisão da versão anterior sem campos *SyncUuid")
                                }
                            )
                        }
                    )
                }
            )
            put(
                JSONObject().apply {
                    put("id", "prev-v2-eth-5")
                    put("timestampMs", baseTimeMs + 71 * hourMs)
                    put("fuelName", FuelTypeCatalog.ETANOL)
                    put("fuelKey", ChartsAdvancedAnalytics.fuelKey(FuelTypeCatalog.ETANOL))
                    put("selectedBars", 5)
                    put("tankCapacityLiters", 50.0)
                    put("initialEstimatedLiters", 27.7777)
                    put("status", "CALIBRADA")
                    put("associatedRefuelId", 13L)
                    put("associatedRefuelTimestampMs", refEth5.timestamp)
                    put("associatedRefuelLiters", 22.0)
                    put("associatedRefuelSyncUuid", refEth5Uuid)
                    put("observedLiters", 28.0)
                    put("associationMode", "AUTOMATIC")
                }
            )
            put(
                JSONObject().apply {
                    put("id", "prev-v2-gas-6-pending")
                    put("timestampMs", baseTimeMs + 96 * hourMs)
                    put("fuelName", FuelTypeCatalog.GASOLINA_COMUM)
                    put("fuelKey", ChartsAdvancedAnalytics.fuelKey(FuelTypeCatalog.GASOLINA_COMUM))
                    put("selectedBars", 6)
                    put("tankCapacityLiters", 50.0)
                    put("initialEstimatedLiters", 33.3333)
                    put("status", "AGUARDANDO")
                    put("odometerKm", 231_600.0)
                }
            )
        }.toString()

        preferencesManager.writeRawBarAutonomyHistoryForTesting(legacyHistoryJson)
        preferencesManager.saveBarAutonomyLastSelection(bars = 4, fuelName = FuelTypeCatalog.GASOLINA_COMUM)

        // 2. Primeira abertura após atualização in-place (sem limpar DataStore nem Room)
        val fuelRepo = FuelRepositoryImpl(database, preferencesManager)
        val vehicleRepo = VehicleRepositoryImpl(database, preferencesManager)
        val vmStore1 = ViewModelStore()
        val upgradedVm = ViewModelProvider(
            vmStore1,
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
        val job1 = launch(Dispatchers.Unconfined) { upgradedVm.uiState.collect {} }
        try {

        val stateAfterUpgrade = awaitFuelState(upgradedVm) {
            it.vehicle != null &&
                it.simulator.barAutonomy.allSavedSimulations.size == 4 &&
                it.simulator.barAutonomy.calibrationSummary.calibratedLevelsCount == 2 &&
                it.simulator.barAutonomy.selectedBars == 4 &&
                it.simulator.barAutonomy.selectedFuelName == FuelTypeCatalog.GASOLINA_COMUM
        }

        val barAfterUpgrade = stateAfterUpgrade.simulator.barAutonomy
        // Histórico preservado integralmente sem reinicialização automática
        assertEquals(4, barAfterUpgrade.allSavedSimulations.size)
        assertEquals(2, barAfterUpgrade.calibrationSummary.calibratedLevelsCount)
        assertEquals(CalibrationConfidenceStatus.EM_APRENDIZADO, barAfterUpgrade.calibrationSummary.confidenceStatus)
        assertEquals(4, barAfterUpgrade.selectedBars)
        assertEquals(FuelTypeCatalog.GASOLINA_COMUM, barAfterUpgrade.selectedFuelName)

        // Registro legado sem syncUuid foi preservado E recebeu backfill seguro de syncUuid
        val upgradedLegacyGas4 = barAfterUpgrade.allSavedSimulations.first { it.id == "legacy-v1-gas-4" }
        assertEquals(11L, upgradedLegacyGas4.associatedRefuelId)
        assertEquals(refLvl4Uuid, upgradedLegacyGas4.associatedRefuelSyncUuid)
        assertEquals(20.0, upgradedLegacyGas4.observedLiters!!, 0.001)
        assertEquals(SimulationCalibrationStatus.CALIBRADA, upgradedLegacyGas4.status)

        // Registro com ID local divergente (999 -> 12) foi preservado via associatedRefuelSyncUuid
        val upgradedGas2 = barAfterUpgrade.allSavedSimulations.first { it.id == "prev-v2-gas-2" }
        assertEquals(12L, upgradedGas2.associatedRefuelId)
        assertEquals(refLvl2Uuid, upgradedGas2.associatedRefuelSyncUuid)
        assertEquals(10.0, upgradedGas2.observedLiters!!, 0.001)
        assertEquals(1, upgradedGas2.revisionHistory.size)
        assertEquals("Revisão da versão anterior sem campos *SyncUuid", upgradedGas2.revisionHistory.first().justification)

        // Registro pendente preservado como AGUARDANDO
        val upgradedPending6 = barAfterUpgrade.allSavedSimulations.first { it.id == "prev-v2-gas-6-pending" }
        assertNull(upgradedPending6.associatedRefuelId)
        assertEquals(SimulationCalibrationStatus.AGUARDANDO, upgradedPending6.status)

        // Volume calibrado ativo e autonomia calculada corretamente no nível 4/9
        assertTrue(barAfterUpgrade.calculation.isUsingCalibratedVolume)
        assertEquals(20.0, barAfterUpgrade.calculation.activeEstimatedLiters, 0.001)
        assertNotNull(barAfterUpgrade.calculation.estimatedAutonomyKm)
        assertTrue(barAfterUpgrade.calculation.estimatedAutonomyKm!! > 0.0)

        // Botão SALVAR MEDIÇÃO desativado no nível 4/9 (já calibrado)
        assertFalse(barAfterUpgrade.calculation.canSaveMeasurement)
        assertEquals(SaveMeasurementStatus.LEVEL_ALREADY_CALIBRATED, barAfterUpgrade.calculation.saveMeasurementStatus)

        // Seleciona nível 3/9 (não calibrado) -> botão SALVAR MEDIÇÃO habilitado e funcional!
        upgradedVm.onSelectBarLevel(3)
        val stateLvl3 = awaitFuelState(upgradedVm) {
            it.simulator.barAutonomy.selectedBars == 3
        }
        assertTrue(stateLvl3.simulator.barAutonomy.calculation.canSaveMeasurement)
        assertEquals(SaveMeasurementStatus.READY_TO_SAVE, stateLvl3.simulator.barAutonomy.calculation.saveMeasurementStatus)

        upgradedVm.onSaveBarSimulation(
            timestampMs = baseTimeMs + 120 * hourMs,
            odometerKm = 231_700.0
        )
        val stateAfterSave = awaitFuelState(upgradedVm) {
            it.simulator.barAutonomy.allSavedSimulations.size == 5
        }
        assertEquals(5, stateAfterSave.simulator.barAutonomy.allSavedSimulations.size)
        // Aguarda gravação assíncrona no DataStore
        withTimeout(5_000L) {
            while (preferencesManager.barAutonomySimulations.first().size != 5) {
                Shadows.shadowOf(Looper.getMainLooper()).idle()
                delay(15L)
            }
        }
        } finally {
            job1.cancel()
            vmStore1.clear()
            Shadows.shadowOf(Looper.getMainLooper()).idle()
        }

        // 3. Simula REINICIALIZAÇÃO do aplicativo (novo FuelViewModel lendo DataStore + Room persistidos)
        val vmStore2 = ViewModelStore()
        val restartedVm = ViewModelProvider(
            vmStore2,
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
        val job2 = launch(Dispatchers.Unconfined) { restartedVm.uiState.collect {} }
        try {

        val stateAfterRestart = awaitFuelState(restartedVm) {
            it.vehicle != null &&
                it.simulator.barAutonomy.allSavedSimulations.size == 5 &&
                it.simulator.barAutonomy.selectedBars == 3 &&
                it.simulator.barAutonomy.calibrationSummary.calibratedLevelsCount == 2
        }
        assertEquals(5, stateAfterRestart.simulator.barAutonomy.allSavedSimulations.size)
        assertEquals(3, stateAfterRestart.simulator.barAutonomy.selectedBars)
        assertEquals(FuelTypeCatalog.GASOLINA_COMUM, stateAfterRestart.simulator.barAutonomy.selectedFuelName)
        assertEquals(2, stateAfterRestart.simulator.barAutonomy.calibrationSummary.calibratedLevelsCount)
        assertTrue(stateAfterRestart.simulator.barAutonomy.calibrationSummary.levels.first { it.barLevel == 4 }.isCalibrated)
        assertTrue(stateAfterRestart.simulator.barAutonomy.calibrationSummary.levels.first { it.barLevel == 2 }.isCalibrated)

        // Etanol também preservado intacto após atualização e reinício
        restartedVm.onSelectBarFuel(FuelTypeCatalog.ETANOL)
        val ethStateAfterRestart = awaitFuelState(restartedVm) {
            it.simulator.barAutonomy.selectedFuelName == FuelTypeCatalog.ETANOL
        }
        assertEquals(1, ethStateAfterRestart.simulator.barAutonomy.calibrationSummary.calibratedLevelsCount)
        assertTrue(ethStateAfterRestart.simulator.barAutonomy.calibrationSummary.levels.first { it.barLevel == 5 }.isCalibrated)
        withTimeout(5_000L) {
            while (preferencesManager.barAutonomyLastSelection.first().second != FuelTypeCatalog.ETANOL) {
                Shadows.shadowOf(Looper.getMainLooper()).idle()
                delay(15L)
            }
        }
        } finally {
            job2.cancel()
            vmStore2.clear()
            Shadows.shadowOf(Looper.getMainLooper()).idle()
        }

        // 4. Novo backup (PORTABLE_SAF) exporta e restaura em instalação limpa todos os 5 registros preservados
        val safOut = ByteArrayOutputStream()
        assertTrue(backupManager.exportBackupToStream(safOut).isSuccess)
        val safJson = safOut.toString(Charsets.UTF_8.name())

        val cleanDb = Room.inMemoryDatabaseBuilder(context, AutovexDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            preferencesManager.clearBarAutonomySimulationsForTesting()
            val cleanBackupManager = BackupManager(context, cleanDb, preferencesManager)
            val restoreRes = cleanBackupManager.restoreFromJsonString(safJson)
            assertTrue("Restauração do novo backup falhou: ${restoreRes.exceptionOrNull()}", restoreRes.isSuccess)

            val restoredSnapshot = preferencesManager.readBarAutonomySnapshotStrict()
            assertEquals(5, restoredSnapshot.records.size)
            assertEquals(3, restoredSnapshot.lastBars)
            assertEquals(FuelTypeCatalog.ETANOL, restoredSnapshot.lastFuel)
            assertEquals(refLvl4Uuid, restoredSnapshot.records.first { it.id == "legacy-v1-gas-4" }.associatedRefuelSyncUuid)
            assertEquals(refLvl2Uuid, restoredSnapshot.records.first { it.id == "prev-v2-gas-2" }.associatedRefuelSyncUuid)
            assertEquals(refEth5Uuid, restoredSnapshot.records.first { it.id == "prev-v2-eth-5" }.associatedRefuelSyncUuid)
        } finally {
            cleanDb.close()
        }
    }
}
