package com.example.features.fuel

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.datastore.PreferencesManager
import com.example.data.repository.FuelRepositoryImpl
import com.example.data.repository.VehicleRepositoryImpl
import com.example.database.AutovexDatabase
import com.example.database.entity.FuelEntryEntity
import com.example.database.entity.VehicleEntity
import com.example.domain.model.BarAutonomyCalibrationEngine
import com.example.domain.model.CalibrationAssociationMode
import com.example.domain.model.CalibrationConfidenceStatus
import com.example.domain.model.ChartsAdvancedAnalytics
import com.example.domain.model.FuelTypeCatalog
import com.example.domain.model.SimulationCalibrationStatus
import com.example.domain.model.Vehicle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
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
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class BarAutonomyCalibrationAndPersistenceTest {

    private val testDispatcher = UnconfinedTestDispatcher()
    private lateinit var context: Context
    private lateinit var database: AutovexDatabase
    private lateinit var preferencesManager: PreferencesManager
    private lateinit var fuelRepository: FuelRepositoryImpl
    private lateinit var vehicleRepository: VehicleRepositoryImpl
    private lateinit var viewModel: FuelViewModel

    private val baseTimeMs = 1_760_000_000_000L
    private val hourMs = 3_600_000L
    private val sandero45 = Vehicle(
        id = 1L,
        brand = "Renault",
        model = "Sandero",
        year = 2020,
        plate = "SND-2020",
        fuelType = "Flex",
        tankCapacityLiters = 45.0,
        initialOdometer = 50_000.0,
        currentOdometer = 50_000.0
    )
    private val gasKey = ChartsAdvancedAnalytics.fuelKey(FuelTypeCatalog.GASOLINA_COMUM)

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, AutovexDatabase::class.java)
            .allowMainThreadQueries()
            .setQueryExecutor(Runnable::run)
            .setTransactionExecutor(Runnable::run)
            .build()
        preferencesManager = PreferencesManager(context)
        runBlocking {
            preferencesManager.clearBarAutonomySimulationsForTesting()
            database.vehicleDao().insertOrUpdate(
                VehicleEntity(
                    id = 1L,
                    brand = "Renault",
                    model = "Sandero",
                    year = 2020,
                    plate = "SND-2020",
                    fuelType = "Flex",
                    tankCapacityLiters = 45.0,
                    initialOdometer = 50_000.0,
                    currentOdometer = 50_000.0
                )
            )
        }
        fuelRepository = FuelRepositoryImpl(database)
        vehicleRepository = VehicleRepositoryImpl(database, preferencesManager)
        viewModel = FuelViewModel(fuelRepository, vehicleRepository, preferencesManager)
    }

    @After
    fun tearDown() {
        runBlocking {
            preferencesManager.clearBarAutonomySimulationsForTesting()
        }
        database.close()
        Dispatchers.resetMain()
    }

    private suspend fun awaitState(
        vm: FuelViewModel = viewModel,
        predicate: (FuelUiState) -> Boolean
    ): FuelUiState = withTimeout(5_000L) {
        vm.uiState.first { it.vehicle != null && predicate(it) }
    }

    private fun refuel(
        id: Long,
        timestamp: Long,
        odometer: Double,
        liters: Double,
        fuelType: String = FuelTypeCatalog.GASOLINA_COMUM,
        isFullTank: Boolean = true,
        station: String = "Posto Teste"
    ) = FuelEntryEntity(
        id = id,
        vehicleId = 1L,
        timestamp = timestamp,
        odometer = odometer,
        liters = liters,
        pricePerLiter = 6.0,
        totalPrice = liters * 6.0,
        fuelType = fuelType,
        gasStation = station,
        isFullTank = isFullTank
    )

    // -------------------------------------------------------------------------
    // BASE SIMULATOR RULES (CASES 1..9 & 12)
    // -------------------------------------------------------------------------

    @Test
    fun levelZeroOneTwoThreeNine_reserveAlertAndProportionalVolumeMath() {
        assertEquals(0.0, BarAutonomyCalibrationEngine.calculateInitialVolumeLiters(0, 45.0), 0.0001)
        assertFalse(BarAutonomyCalibrationEngine.isReserveAlertLevel(0))

        assertEquals(5.0, BarAutonomyCalibrationEngine.calculateInitialVolumeLiters(1, 45.0), 0.0001)
        assertTrue(BarAutonomyCalibrationEngine.isReserveAlertLevel(1))

        assertEquals(10.0, BarAutonomyCalibrationEngine.calculateInitialVolumeLiters(2, 45.0), 0.0001)
        assertTrue(BarAutonomyCalibrationEngine.isReserveAlertLevel(2))

        assertEquals(15.0, BarAutonomyCalibrationEngine.calculateInitialVolumeLiters(3, 45.0), 0.0001)
        assertFalse(BarAutonomyCalibrationEngine.isReserveAlertLevel(3))

        assertEquals(20.0, BarAutonomyCalibrationEngine.calculateInitialVolumeLiters(4, 45.0), 0.0001)
        assertEquals(45.0, BarAutonomyCalibrationEngine.calculateInitialVolumeLiters(9, 45.0), 0.0001)
        assertFalse(BarAutonomyCalibrationEngine.isReserveAlertLevel(9))

        // 0/9 -> 0 km mesmo com média disponível
        assertEquals(0.0, BarAutonomyCalibrationEngine.calculateAutonomyKm(0.0, 12.5)!!, 0.0001)
        // 4/9 (20L) * 12 km/L = 240 km
        assertEquals(240.0, BarAutonomyCalibrationEngine.calculateAutonomyKm(20.0, 12.0)!!, 0.0001)
    }

    @Test
    fun protectionAgainstZeroNaNInfinityAndInvalidTankCapacity() {
        assertEquals(0.0, BarAutonomyCalibrationEngine.calculateInitialVolumeLiters(5, 0.0), 0.0001)
        assertEquals(0.0, BarAutonomyCalibrationEngine.calculateInitialVolumeLiters(5, -45.0), 0.0001)
        assertEquals(0.0, BarAutonomyCalibrationEngine.calculateInitialVolumeLiters(5, Double.NaN), 0.0001)
        assertEquals(0.0, BarAutonomyCalibrationEngine.calculateInitialVolumeLiters(5, Double.POSITIVE_INFINITY), 0.0001)

        assertNull(BarAutonomyCalibrationEngine.calculateAutonomyKm(20.0, null))
        assertNull(BarAutonomyCalibrationEngine.calculateAutonomyKm(20.0, 0.0))
        assertNull(BarAutonomyCalibrationEngine.calculateAutonomyKm(20.0, -8.0))
        assertNull(BarAutonomyCalibrationEngine.calculateAutonomyKm(20.0, Double.NaN))
        assertNull(BarAutonomyCalibrationEngine.calculateAutonomyKm(20.0, Double.POSITIVE_INFINITY))
        assertNull(BarAutonomyCalibrationEngine.calculateAutonomyKm(Double.NaN, 12.0))
    }

    @Test
    fun autonomyCalculation_usesRealVehicleTankCapacityAndStrictFuelSeparationWithoutFabricatingAverage() = runBlocking {
        val job = launch(testDispatcher) { viewModel.uiState.collect {} }

        // Sem abastecimentos: média deve ser indisponível e autonomia nula (nunca inventada)
        var state = awaitState { it.vehicle?.tankCapacityLiters == 45.0 }
        viewModel.onSelectBarLevel(4)
        state = awaitState { it.simulator.barAutonomy.selectedBars == 4 }
        assertEquals(45.0, state.simulator.barAutonomy.calculation.tankCapacityLiters, 0.001)
        assertEquals(20.0, state.simulator.barAutonomy.calculation.activeEstimatedLiters, 0.001)
        assertFalse(state.simulator.barAutonomy.calculation.isAverageAvailable)
        assertNull(state.simulator.barAutonomy.calculation.estimatedAutonomyKm)

        // Insere 2 abastecimentos cheios de Gasolina Comum: 360 km / 30 L = 12,0 km/L
        fuelRepository.addFuelEntry(refuel(0L, baseTimeMs, 50_000.0, 35.0, FuelTypeCatalog.GASOLINA_COMUM, true))
        fuelRepository.addFuelEntry(refuel(0L, baseTimeMs + 24 * hourMs, 50_360.0, 30.0, FuelTypeCatalog.GASOLINA_COMUM, true))

        state = awaitState {
            it.simulator.barAutonomy.calculation.isAverageAvailable &&
                it.simulator.barAutonomy.calculation.fuelName == FuelTypeCatalog.GASOLINA_COMUM
        }
        assertEquals(12.0, state.simulator.barAutonomy.calculation.historicalAvgKmPerLiter!!, 0.05)
        assertEquals(240.0, state.simulator.barAutonomy.calculation.estimatedAutonomyKm!!, 0.5)

        // Troca para Etanol (sem histórico): NÃO deve herdar os 12 km/L da Gasolina!
        viewModel.onSelectBarFuel(FuelTypeCatalog.ETANOL)
        state = awaitState { it.simulator.barAutonomy.selectedFuelName == FuelTypeCatalog.ETANOL }
        assertFalse(state.simulator.barAutonomy.calculation.isAverageAvailable)
        assertNull(state.simulator.barAutonomy.calculation.historicalAvgKmPerLiter)
        assertNull(state.simulator.barAutonomy.calculation.estimatedAutonomyKm)

        // Altera capacidade real do tanque do veículo para 54 L -> 4/9 passa imediatamente para 24 L
        database.vehicleDao().insertOrUpdate(
            VehicleEntity(
                id = 1L,
                brand = "Renault",
                model = "Sandero",
                year = 2020,
                plate = "SND-2020",
                fuelType = "Flex",
                tankCapacityLiters = 54.0,
                initialOdometer = 50_000.0,
                currentOdometer = 50_360.0
            )
        )
        state = awaitState { it.simulator.barAutonomy.calculation.tankCapacityLiters == 54.0 }
        assertEquals(24.0, state.simulator.barAutonomy.calculation.initialEstimatedLiters, 0.001)

        job.cancel()
    }

    // -------------------------------------------------------------------------
    // ASSOCIATION STRICTNESS, AMBIGUITY & INTERMEDIATE REFUEL (CASES 16..18)
    // -------------------------------------------------------------------------

    @Test
    fun autoAssociation_acceptsValidFullTankAndRejectsPartialWrongFuelPastOrExpired() {
        val simTime = baseTimeMs + 10 * hourMs
        val (calc, _) = BarAutonomyCalibrationEngine.evaluateCurrentSimulation(
            selectedBars = 4,
            selectedFuelName = FuelTypeCatalog.GASOLINA_COMUM,
            vehicle = sandero45,
            fuelEntries = emptyList(),
            savedRecords = emptyList()
        )
        val sim = BarAutonomyCalibrationEngine.createSimulationRecord(calc = calc, timestampMs = simTime)

        // 1. Parcial -> REJEITADO
        val partialRes = BarAutonomyCalibrationEngine.reconcileAutoAssociations(
            savedRecords = listOf(sim),
            fuelEntries = listOf(refuel(1L, simTime + hourMs, 50_100.0, 22.0, FuelTypeCatalog.GASOLINA_COMUM, isFullTank = false))
        )
        assertNull(partialRes.updatedRecords.first().associatedRefuelId)

        // 2. Combustível diferente (Etanol) -> REJEITADO
        val wrongFuelRes = BarAutonomyCalibrationEngine.reconcileAutoAssociations(
            savedRecords = listOf(sim),
            fuelEntries = listOf(refuel(2L, simTime + hourMs, 50_100.0, 22.0, FuelTypeCatalog.ETANOL, isFullTank = true))
        )
        assertNull(wrongFuelRes.updatedRecords.first().associatedRefuelId)

        // 3. Timestamp anterior à simulação -> REJEITADO
        val pastRes = BarAutonomyCalibrationEngine.reconcileAutoAssociations(
            savedRecords = listOf(sim),
            fuelEntries = listOf(refuel(3L, simTime - 30 * 60_000L, 50_100.0, 22.0, FuelTypeCatalog.GASOLINA_COMUM, isFullTank = true))
        )
        assertNull(pastRes.updatedRecords.first().associatedRefuelId)

        // 4. Fora da janela automática (> 6h) -> REJEITADO
        val expiredRes = BarAutonomyCalibrationEngine.reconcileAutoAssociations(
            savedRecords = listOf(sim),
            fuelEntries = listOf(refuel(4L, simTime + 8 * hourMs, 50_100.0, 22.0, FuelTypeCatalog.GASOLINA_COMUM, isFullTank = true))
        )
        assertNull(expiredRes.updatedRecords.first().associatedRefuelId)

        // 5. Abastecimento completo válido dentro da janela (22,5 L abastecidos => 45 - 22,5 = 22,5 L restantes) -> ACEITO
        val validRes = BarAutonomyCalibrationEngine.reconcileAutoAssociations(
            savedRecords = listOf(sim),
            fuelEntries = listOf(refuel(5L, simTime + hourMs, 50_100.0, 22.5, FuelTypeCatalog.GASOLINA_COMUM, isFullTank = true))
        )
        val linked = validRes.updatedRecords.first()
        assertEquals(5L, linked.associatedRefuelId)
        assertEquals(22.5, linked.observedLiters!!, 0.001)
        assertEquals(CalibrationAssociationMode.AUTOMATIC, linked.associationMode)
    }

    @Test
    fun autoAssociation_rejectsAmbiguousCompetingSimulationsAndIntermediateRefuel() {
        val t0 = baseTimeMs
        val (calc4, _) = BarAutonomyCalibrationEngine.evaluateCurrentSimulation(4, FuelTypeCatalog.GASOLINA_COMUM, sandero45, emptyList(), emptyList())
        val (calc5, _) = BarAutonomyCalibrationEngine.evaluateCurrentSimulation(5, FuelTypeCatalog.GASOLINA_COMUM, sandero45, emptyList(), emptyList())

        // Ambiguidade: duas simulações na janela de 6h antes do mesmo tanque cheio -> NENHUMA associada automaticamente
        val simA = BarAutonomyCalibrationEngine.createSimulationRecord(calc4, t0)
        val simB = BarAutonomyCalibrationEngine.createSimulationRecord(calc5, t0 + 30 * 60_000L)
        val fullRefuel = refuel(10L, t0 + 2 * hourMs, 50_120.0, 23.0, FuelTypeCatalog.GASOLINA_COMUM, true)
        val ambiguousRes = BarAutonomyCalibrationEngine.reconcileAutoAssociations(
            savedRecords = listOf(simA, simB),
            fuelEntries = listOf(fullRefuel)
        )
        assertTrue(ambiguousRes.updatedRecords.all { it.associatedRefuelId == null })

        // Abastecimento intermediário entre simulação e tanque cheio -> REJEITADO
        val simOnly = BarAutonomyCalibrationEngine.createSimulationRecord(calc4, t0)
        val intermediatePartial = refuel(11L, t0 + hourMs, 50_050.0, 8.0, FuelTypeCatalog.GASOLINA_COMUM, isFullTank = false)
        val laterFull = refuel(12L, t0 + 3 * hourMs, 50_100.0, 18.0, FuelTypeCatalog.GASOLINA_COMUM, isFullTank = true)
        val intermediateRes = BarAutonomyCalibrationEngine.reconcileAutoAssociations(
            savedRecords = listOf(simOnly),
            fuelEntries = listOf(intermediatePartial, laterFull)
        )
        assertNull(intermediateRes.updatedRecords.first().associatedRefuelId)
    }

    // -------------------------------------------------------------------------
    // CALIBRATION CONFIDENCE, OUTLIERS, MONOTONICITY & GRADUAL EVOLUTION (CASES 19..21)
    // -------------------------------------------------------------------------

    @Test
    fun confidenceStatus_dependsStrictlyOnValidRealObservationsNotSavedSimulationCount() {
        val (calc4, _) = BarAutonomyCalibrationEngine.evaluateCurrentSimulation(4, FuelTypeCatalog.GASOLINA_COMUM, sandero45, emptyList(), emptyList())

        // 8 simulações salvas SEM abastecimentos reais vinculados => continua INICIAL
        val uncalibrated = (1..8).map { idx ->
            BarAutonomyCalibrationEngine.createSimulationRecord(calc4, baseTimeMs + idx * hourMs)
        }
        val initialSummary = BarAutonomyCalibrationEngine.buildFuelCalibrationSummary(
            fuelName = FuelTypeCatalog.GASOLINA_COMUM,
            fuelKey = gasKey,
            tankCapacityLiters = 45.0,
            savedRecords = uncalibrated
        )
        assertEquals(CalibrationConfidenceStatus.INICIAL, initialSummary.confidenceStatus)
        assertEquals(0, initialSummary.totalValidObservations)
        assertEquals(0, initialSummary.calibratedLevelsCount)

        // 2 observações válidas => EM_APRENDIZADO
        val learning = listOf(
            linkedRecord(4, 21.0, baseTimeMs + 1 * hourMs, 101L),
            linkedRecord(4, 21.4, baseTimeMs + 2 * hourMs, 102L)
        )
        val learningSummary = BarAutonomyCalibrationEngine.buildFuelCalibrationSummary(
            fuelName = FuelTypeCatalog.GASOLINA_COMUM,
            fuelKey = gasKey,
            tankCapacityLiters = 45.0,
            savedRecords = learning
        )
        assertEquals(CalibrationConfidenceStatus.EM_APRENDIZADO, learningSummary.confidenceStatus)
        assertEquals(2, learningSummary.totalValidObservations)

        // 6 observações válidas distribuídas em 3 níveis => CALIBRACAO_CONSOLIDADA
        val consolidated = listOf(
            linkedRecord(2, 9.5, baseTimeMs + 1 * hourMs, 201L),
            linkedRecord(2, 9.8, baseTimeMs + 2 * hourMs, 202L),
            linkedRecord(4, 21.0, baseTimeMs + 3 * hourMs, 203L),
            linkedRecord(4, 21.4, baseTimeMs + 4 * hourMs, 204L),
            linkedRecord(6, 31.2, baseTimeMs + 5 * hourMs, 205L),
            linkedRecord(6, 31.6, baseTimeMs + 6 * hourMs, 206L)
        )
        val consolidatedSummary = BarAutonomyCalibrationEngine.buildFuelCalibrationSummary(
            fuelName = FuelTypeCatalog.GASOLINA_COMUM,
            fuelKey = gasKey,
            tankCapacityLiters = 45.0,
            savedRecords = consolidated
        )
        assertEquals(CalibrationConfidenceStatus.CALIBRACAO_CONSOLIDADA, consolidatedSummary.confidenceStatus)
        assertEquals(6, consolidatedSummary.totalValidObservations)
        assertEquals(3, consolidatedSummary.calibratedLevelsCount)
    }

    @Test
    fun outlierResistanceMonotonicityAndGradualEvolution_neverInventsUncalibratedLevels() {
        // Nível 4 com 4 observações consistentes (~21,5 L) + 1 outlier severo (39,0 L)
        val records = listOf(
            linkedRecord(2, 10.5, baseTimeMs + 1 * hourMs, 301L),
            linkedRecord(4, 21.2, baseTimeMs + 2 * hourMs, 302L),
            linkedRecord(4, 21.6, baseTimeMs + 3 * hourMs, 303L),
            linkedRecord(4, 21.4, baseTimeMs + 4 * hourMs, 304L),
            linkedRecord(4, 21.8, baseTimeMs + 5 * hourMs, 305L),
            linkedRecord(4, 39.0, baseTimeMs + 6 * hourMs, 306L), // outlier extremo
            linkedRecord(6, 30.0, baseTimeMs + 7 * hourMs, 307L)
        )
        val summary = BarAutonomyCalibrationEngine.buildFuelCalibrationSummary(
            fuelName = FuelTypeCatalog.GASOLINA_COMUM,
            fuelKey = gasKey,
            tankCapacityLiters = 45.0,
            savedRecords = records
        )

        val level4 = summary.levels.first { it.barLevel == 4 }
        // O outlier de 39L não pode puxar o nível 4 para perto de 25-27L; permanece próximo de ~21,5-22,2L
        assertTrue("Expected robust mean near 20.5..23.5 but got ${level4.learnedLiters}", level4.learnedLiters!! in 20.5..23.5)
        assertTrue("Expected outlier detected", level4.outlierCount >= 1)

        // Níveis sem observações reais (1, 3, 5, 7, 8, 9) NÃO possuem learnedLiters fabricado!
        listOf(1, 3, 5, 7, 8, 9).forEach { lvl ->
            val cal = summary.levels.first { it.barLevel == lvl }
            assertEquals(0, cal.validObservationsCount)
            assertNull("Level $lvl must NOT have fabricated learnedLiters", cal.learnedLiters)
        }

        // Evolução gradual: adicionar nova observação de 23,0L ajusta suavemente, não substitui para 23,0L
        val withNewObs = records + linkedRecord(4, 23.0, baseTimeMs + 8 * hourMs, 308L)
        val evolvedSummary = BarAutonomyCalibrationEngine.buildFuelCalibrationSummary(
            fuelName = FuelTypeCatalog.GASOLINA_COMUM,
            fuelKey = gasKey,
            tankCapacityLiters = 45.0,
            savedRecords = withNewObs
        )
        val evolvedLevel4 = evolvedSummary.levels.first { it.barLevel == 4 }.learnedLiters!!
        assertTrue(
            "Gradual evolution must move up gently without jumping to 23.0: $evolvedLevel4 vs ${level4.learnedLiters}",
            evolvedLevel4 > level4.learnedLiters!! && evolvedLevel4 < 22.9
        )

        // Monotonicidade PAVA: se nível 3 observado > nível 4 observado, PAVA garante learned(3) <= learned(4)
        val inverted = listOf(
            linkedRecord(3, 24.0, baseTimeMs + 1 * hourMs, 401L),
            linkedRecord(4, 20.0, baseTimeMs + 2 * hourMs, 402L)
        )
        val pavaSummary = BarAutonomyCalibrationEngine.buildFuelCalibrationSummary(
            fuelName = FuelTypeCatalog.GASOLINA_COMUM,
            fuelKey = gasKey,
            tankCapacityLiters = 45.0,
            savedRecords = inverted
        )
        val l3 = pavaSummary.levels.first { it.barLevel == 3 }.learnedLiters!!
        val l4 = pavaSummary.levels.first { it.barLevel == 4 }.learnedLiters!!
        assertTrue("PAVA must enforce monotonicity l3 ($l3) <= l4 ($l4)", l3 <= l4 + 0.0001)
    }

    // -------------------------------------------------------------------------
    // HISTORY, MANUAL AUDIT, SAFE DELETE & RESTART PERSISTENCE (CASES 13..15, 22, 24)
    // -------------------------------------------------------------------------

    @Test
    fun saveHistoryFuelSeparationManualAuditDeleteIsolationAndRestartPersistence() = runBlocking {
        val job = launch(testDispatcher) { viewModel.uiState.collect {} }

        // Seed 2 real full-tank Gasolina entries (avg = 12 km/L)
        fuelRepository.addFuelEntry(refuel(0L, baseTimeMs, 50_000.0, 35.0, FuelTypeCatalog.GASOLINA_COMUM, true))
        fuelRepository.addFuelEntry(refuel(0L, baseTimeMs + 24 * hourMs, 50_360.0, 30.0, FuelTypeCatalog.GASOLINA_COMUM, true))

        awaitState { it.allEntries.size == 2 }

        // Salva simulação de 4/9 em Gasolina Comum
        viewModel.onSelectBarFuel(FuelTypeCatalog.GASOLINA_COMUM)
        viewModel.onSelectBarLevel(4)
        val simGasTime = baseTimeMs + 48 * hourMs
        viewModel.onSaveBarSimulation(timestampMs = simGasTime)

        var state = awaitState { it.simulator.barAutonomy.allSavedSimulations.size == 1 }
        val gasSimId = state.simulator.barAutonomy.allSavedSimulations.first().id
        assertEquals(1, state.simulator.barAutonomy.historyForSelectedFuel.size)
        assertEquals(SimulationCalibrationStatus.AGUARDANDO, state.simulator.barAutonomy.historyForSelectedFuel.first().effectiveStatus)

        // Salva simulação de 5/9 em Etanol -> histórico estritamente separado por combustível
        viewModel.onSelectBarFuel(FuelTypeCatalog.ETANOL)
        viewModel.onSelectBarLevel(5)
        viewModel.onSaveBarSimulation(timestampMs = simGasTime + 10 * 60_000L)

        state = awaitState {
            it.simulator.barAutonomy.selectedFuelName == FuelTypeCatalog.ETANOL &&
                it.simulator.barAutonomy.allSavedSimulations.size == 2
        }
        assertEquals(1, state.simulator.barAutonomy.historyForSelectedFuel.size)
        assertEquals(FuelTypeCatalog.ETANOL, state.simulator.barAutonomy.historyForSelectedFuel.first().record.fuelName)

        // Volta para Gasolina e registra abastecimento real completo 1h após simulação (23 L abastecidos => 22 L observados)
        viewModel.onSelectBarFuel(FuelTypeCatalog.GASOLINA_COMUM)
        fuelRepository.addFuelEntry(refuel(0L, simGasTime + hourMs, 50_636.0, 23.0, FuelTypeCatalog.GASOLINA_COMUM, true))

        state = awaitState {
            val item = it.simulator.barAutonomy.historyForSelectedFuel.firstOrNull { h -> h.record.id == gasSimId }
            item?.observedLiters != null
        }
        val calibratedGasItem = state.simulator.barAutonomy.historyForSelectedFuel.first { it.record.id == gasSimId }
        assertEquals(20.0, calibratedGasItem.record.initialEstimatedLiters, 0.01)
        assertEquals(22.0, calibratedGasItem.observedLiters!!, 0.01)
        assertEquals(2.0, calibratedGasItem.deltaFromInitialLiters!!, 0.01)
        assertEquals(SimulationCalibrationStatus.PARCIALMENTE_CALIBRADA, calibratedGasItem.effectiveStatus)

        // Desvincular sem justificativa válida falha; com justificativa grava histórico de revisão
        viewModel.onDissociateBarSimulation(gasSimId, "ok")
        state = awaitState { it.userMessage?.contains("motivo", ignoreCase = true) == true }
        assertNotNull(state.simulator.barAutonomy.allSavedSimulations.first { it.id == gasSimId }.associatedRefuelId)

        viewModel.onDissociateBarSimulation(gasSimId, "Abastecimento pertence a outro deslocamento")
        state = awaitState {
            it.simulator.barAutonomy.allSavedSimulations.first { s -> s.id == gasSimId }.associatedRefuelId == null
        }
        val dissociated = state.simulator.barAutonomy.allSavedSimulations.first { it.id == gasSimId }
        assertTrue(dissociated.blockAutoAssociation)
        assertEquals(1, dissociated.revisionHistory.size)

        // Associação manual com justificativa obrigatória
        val targetRefuelId = state.allEntries.maxByOrNull { it.timestamp }!!.id
        viewModel.onManuallyAssociateBarSimulation(gasSimId, targetRefuelId, "Confirmado no cupom fiscal do posto")
        state = awaitState {
            it.simulator.barAutonomy.allSavedSimulations.first { s -> s.id == gasSimId }.associatedRefuelId == targetRefuelId
        }
        val relinked = state.simulator.barAutonomy.allSavedSimulations.first { it.id == gasSimId }
        assertEquals(CalibrationAssociationMode.MANUAL, relinked.associationMode)
        assertEquals(2, relinked.revisionHistory.size)

        // Persistência após reinício: cria nova instância de FuelViewModel com o mesmo DataStore e DB
        val restartedVm = FuelViewModel(fuelRepository, vehicleRepository, preferencesManager)
        val restartJob = launch(testDispatcher) { restartedVm.uiState.collect {} }
        val restartedState = awaitState(restartedVm) {
            it.simulator.barAutonomy.allSavedSimulations.size == 2 &&
                it.simulator.barAutonomy.allSavedSimulations.any { s -> s.id == gasSimId && s.associatedRefuelId == targetRefuelId }
        }
        assertEquals(2, restartedState.simulator.barAutonomy.allSavedSimulations.size)
        assertEquals(22.0, restartedState.simulator.barAutonomy.allSavedSimulations.first { it.id == gasSimId }.observedLiters!!, 0.01)

        // Exclusão de simulação NÃO altera nem exclui nenhum abastecimento real no Room
        val realEntriesBeforeDelete = database.fuelDao().getAllEntriesListSync()
        restartedVm.onDeleteBarSimulation(gasSimId)
        awaitState(restartedVm) { it.simulator.barAutonomy.allSavedSimulations.size == 1 }
        val realEntriesAfterDelete = database.fuelDao().getAllEntriesListSync()
        assertEquals(realEntriesBeforeDelete.size, realEntriesAfterDelete.size)
        assertEquals(realEntriesBeforeDelete.map { it.id }.toSet(), realEntriesAfterDelete.map { it.id }.toSet())

        restartJob.cancel()
        job.cancel()
    }

    @Test
    fun realWorkflow_saveSimulationThenSaveFullTankViaForm_immediatelyAutoCalibrates() = runBlocking {
        val job = launch(testDispatcher) { viewModel.uiState.collect {} }

        // Simula formulário aberto anteriormente com formDateTimeMs antigo (ex.: 2 minutos atrás)
        awaitState { it.vehicle != null }

        // Usuário vai na subaba AUTONOMIA POR BARRAS e salva uma simulação 3/9 em Gasolina Comum
        viewModel.selectTab(2)
        viewModel.onSelectSimulatorSubTab(FuelSimulatorSubTab.BAR_AUTONOMY)
        viewModel.onSelectBarFuel(FuelTypeCatalog.GASOLINA_COMUM)
        viewModel.onSelectBarLevel(3)
        viewModel.onSaveBarSimulation() // usa System.currentTimeMillis()

        var state = awaitState { it.simulator.barAutonomy.allSavedSimulations.size == 1 }
        val simId = state.simulator.barAutonomy.allSavedSimulations.first().id
        assertEquals(SimulationCalibrationStatus.AGUARDANDO, state.simulator.barAutonomy.historyForSelectedFuel.first().effectiveStatus)

        // Usuário volta para aba ABASTECER e registra um tanque cheio real sem mexer no seletor de hora
        viewModel.selectTab(0)
        viewModel.onFormFuelTypeChanged(FuelTypeCatalog.GASOLINA_COMUM)
        viewModel.onFormOdometerChanged("50250")
        viewModel.onFormLitersChanged("29")
        viewModel.onFormPricePerLiterChanged("6.00")
        viewModel.onFormIsFullTankChanged(true)
        viewModel.saveFuelEntry()

        // Deve associar automaticamente e calibrar 45 - 29 = 16 L observados!
        state = awaitState {
            val item = it.simulator.barAutonomy.historyForSelectedFuel.firstOrNull { h -> h.record.id == simId }
            item?.observedLiters != null
        }
        val calibrated = state.simulator.barAutonomy.historyForSelectedFuel.first { it.record.id == simId }
        assertEquals(16.0, calibrated.observedLiters!!, 0.05)
        assertEquals(SimulationCalibrationStatus.PARCIALMENTE_CALIBRADA, calibrated.effectiveStatus)
        assertEquals(1, state.simulator.barAutonomy.calibrationSummary.totalValidObservations)

        job.cancel()
    }

    @Test
    fun guidedCalibration_computesExactRemainingFullTankEntriesAndGuidedRefuelShortcut() = runBlocking {
        val job = launch(testDispatcher) { viewModel.uiState.collect {} }

        // 0 observações -> faltam 6 Tanques Cheios, passo ativo = STEP_1_SELECT_AND_SAVE
        var state = awaitState { it.vehicle != null }
        var guidance = state.simulator.barAutonomy.guidance
        assertEquals(6, guidance.minimumRemainingFullTankEntries)
        assertEquals(com.example.domain.model.CalibrationWizardStep.STEP_1_SELECT_AND_SAVE, guidance.activeStep)
        assertFalse(guidance.isFullyCalibrated)

        // Salva 1 leitura 4/9 -> passo ativo avança automaticamente para STEP_2_REFUEL_FULL_TANK
        viewModel.onSelectBarFuel(FuelTypeCatalog.ETANOL)
        viewModel.onSelectBarLevel(4)
        viewModel.onSaveBarSimulation()
        state = awaitState { it.simulator.barAutonomy.guidance.pendingSimulationsCount == 1 }
        assertEquals(com.example.domain.model.CalibrationWizardStep.STEP_2_REFUEL_FULL_TANK, state.simulator.barAutonomy.guidance.activeStep)

        // Aciona atalho "IR PARA ABASTECER (TANQUE CHEIO)" -> abre aba 0 já com Etanol e Tanque Cheio marcados
        viewModel.onStartGuidedFullTankRefuel()
        state = awaitState { it.selectedTab == 0 && it.formFuelType == FuelTypeCatalog.ETANOL }
        assertTrue(state.formIsFullTank)

        // Verifica cálculo matemático quando há 5 obs em apenas 1 nível -> faltam 2 Tanques Cheios (para 2 novos níveis!)
        val fiveSameLevel = (1..5).map { idx ->
            linkedRecord(4, 21.0 + idx * 0.1, baseTimeMs + idx * hourMs, 500L + idx)
        }
        val summary5Same = BarAutonomyCalibrationEngine.buildFuelCalibrationSummary(
            fuelName = FuelTypeCatalog.GASOLINA_COMUM,
            fuelKey = gasKey,
            tankCapacityLiters = 45.0,
            savedRecords = fiveSameLevel
        )
        val guidance5Same = BarAutonomyCalibrationEngine.buildCalibrationGuidance(summary5Same, emptyList(), 4)
        assertEquals(1, guidance5Same.remainingObservationsForConsolidation)
        assertEquals(2, guidance5Same.remainingDistinctLevelsForConsolidation)
        assertEquals(2, guidance5Same.minimumRemainingFullTankEntries)

        // 6 observações distribuídas em 3 níveis -> 0 pendentes e totalmente calibrado
        val sixAcrossThree = listOf(
            linkedRecord(2, 9.5, baseTimeMs + 1 * hourMs, 601L),
            linkedRecord(2, 9.7, baseTimeMs + 2 * hourMs, 602L),
            linkedRecord(4, 21.0, baseTimeMs + 3 * hourMs, 603L),
            linkedRecord(4, 21.2, baseTimeMs + 4 * hourMs, 604L),
            linkedRecord(6, 31.0, baseTimeMs + 5 * hourMs, 605L),
            linkedRecord(6, 31.3, baseTimeMs + 6 * hourMs, 606L)
        )
        val summaryDone = BarAutonomyCalibrationEngine.buildFuelCalibrationSummary(
            fuelName = FuelTypeCatalog.GASOLINA_COMUM,
            fuelKey = gasKey,
            tankCapacityLiters = 45.0,
            savedRecords = sixAcrossThree
        )
        val guidanceDone = BarAutonomyCalibrationEngine.buildCalibrationGuidance(summaryDone, emptyList(), 4)
        assertEquals(0, guidanceDone.minimumRemainingFullTankEntries)
        assertTrue(guidanceDone.isFullyCalibrated)
        assertEquals(com.example.domain.model.CalibrationWizardStep.STEP_4_FULLY_CALIBRATED, guidanceDone.activeStep)

        job.cancel()
    }

    private fun linkedRecord(
        bars: Int,
        observedLiters: Double,
        timestampMs: Long,
        refuelId: Long
    ): com.example.domain.model.BarAutonomySimulationRecord {
        val (calc, _) = BarAutonomyCalibrationEngine.evaluateCurrentSimulation(
            selectedBars = bars,
            selectedFuelName = FuelTypeCatalog.GASOLINA_COMUM,
            vehicle = sandero45,
            fuelEntries = emptyList(),
            savedRecords = emptyList()
        )
        return BarAutonomyCalibrationEngine.createSimulationRecord(
            calc = calc,
            timestampMs = timestampMs
        ).copy(
            associatedRefuelId = refuelId,
            associatedRefuelTimestampMs = timestampMs + hourMs,
            associatedRefuelLiters = 45.0 - observedLiters,
            observedLiters = observedLiters,
            associationMode = CalibrationAssociationMode.AUTOMATIC
        )
    }
}
