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

        // 2 observações válidas em 1 nível (1/8) => EM_APRENDIZADO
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
        assertEquals(1, learningSummary.calibratedLevelsCount)
        assertFalse(learningSummary.isCalibrationComplete)

        // 7 níveis calibrados (1..7) => ainda EM_APRENDIZADO (falta o 8º nível)
        val sevenLevels = (1..7).map { lvl ->
            linkedRecord(lvl, lvl * 5.0, baseTimeMs + lvl * hourMs, 200L + lvl)
        }
        val sevenSummary = BarAutonomyCalibrationEngine.buildFuelCalibrationSummary(
            fuelName = FuelTypeCatalog.GASOLINA_COMUM,
            fuelKey = gasKey,
            tankCapacityLiters = 45.0,
            savedRecords = sevenLevels
        )
        assertEquals(CalibrationConfidenceStatus.EM_APRENDIZADO, sevenSummary.confidenceStatus)
        assertEquals(7, sevenSummary.calibratedLevelsCount)
        assertFalse(sevenSummary.isCalibrationComplete)

        // 8 níveis calibrados (1..8) => CALIBRAÇÃO COMPLETA automaticamente
        val eightLevels = sevenLevels + linkedRecord(8, 40.0, baseTimeMs + 8 * hourMs, 208L)
        val completeSummary = BarAutonomyCalibrationEngine.buildFuelCalibrationSummary(
            fuelName = FuelTypeCatalog.GASOLINA_COMUM,
            fuelKey = gasKey,
            tankCapacityLiters = 45.0,
            savedRecords = eightLevels
        )
        assertEquals(CalibrationConfidenceStatus.CALIBRACAO_CONSOLIDADA, completeSummary.confidenceStatus)
        assertEquals("CALIBRAÇÃO COMPLETA", completeSummary.confidenceStatus.label)
        assertEquals(8, completeSummary.totalValidObservations)
        assertEquals(8, completeSummary.calibratedLevelsCount)
        assertTrue(completeSummary.isCalibrationComplete)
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
        assertEquals(SimulationCalibrationStatus.CALIBRADA, calibratedGasItem.effectiveStatus)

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
        assertEquals(SimulationCalibrationStatus.CALIBRADA, calibrated.effectiveStatus)
        assertEquals(1, state.simulator.barAutonomy.calibrationSummary.totalValidObservations)

        job.cancel()
    }

    @Test
    fun guidedCalibration_computesExactRemainingLevelsOfEightAndGuidedRefuelShortcut() = runBlocking {
        val job = launch(testDispatcher) { viewModel.uiState.collect {} }

        // 0 níveis calibrados -> faltam 8 níveis (1/9..8/9), passo ativo = STEP_1_SELECT_AND_SAVE
        var state = awaitState { it.vehicle != null }
        val guidance = state.simulator.barAutonomy.guidance
        assertEquals(8, guidance.minimumRemainingFullTankEntries)
        assertEquals(8, guidance.requiredDistinctLevels)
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

        // 5 observações apenas no nível 4 -> apenas 1/8 nível calibrado (faltam 7 níveis distintos)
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
        assertEquals(1, guidance5Same.calibratedLevelsCount)
        assertEquals(7, guidance5Same.remainingDistinctLevelsForConsolidation)
        assertEquals(7, guidance5Same.minimumRemainingFullTankEntries)
        assertFalse(guidance5Same.isFullyCalibrated)

        // 8 níveis (1/9..8/9) calibrados -> 0 pendentes e CALIBRAÇÃO COMPLETA
        val allEightLevels = (1..8).map { lvl ->
            linkedRecord(lvl, lvl * 5.0, baseTimeMs + lvl * hourMs, 600L + lvl)
        }
        val summaryDone = BarAutonomyCalibrationEngine.buildFuelCalibrationSummary(
            fuelName = FuelTypeCatalog.GASOLINA_COMUM,
            fuelKey = gasKey,
            tankCapacityLiters = 45.0,
            savedRecords = allEightLevels
        )
        val guidanceDone = BarAutonomyCalibrationEngine.buildCalibrationGuidance(summaryDone, emptyList(), 4)
        assertEquals(0, guidanceDone.minimumRemainingFullTankEntries)
        assertTrue(guidanceDone.isFullyCalibrated)
        assertEquals(com.example.domain.model.CalibrationWizardStep.STEP_4_FULLY_CALIBRATED, guidanceDone.activeStep)

        job.cancel()
    }

    // -------------------------------------------------------------------------
    // REFINEMENT TESTS (MANDATORY SCENARIOS 1..17)
    // -------------------------------------------------------------------------

    @Test
    fun saveControl_pendingCalibratedInvalidLevelsAndBarNineReference() = runBlocking {
        val job = launch(testDispatcher) { viewModel.uiState.collect {} }
        awaitState { it.vehicle != null }

        // Cenário 1: Nível pendente (4/9) permite salvar observação válida
        viewModel.onSelectBarFuel(FuelTypeCatalog.GASOLINA_COMUM)
        viewModel.onSelectBarLevel(4)
        var state = awaitState { it.simulator.barAutonomy.selectedBars == 4 }
        assertTrue(state.simulator.barAutonomy.calculation.canSaveMeasurement)
        assertEquals(com.example.domain.model.SaveMeasurementStatus.READY_TO_SAVE, state.simulator.barAutonomy.calculation.saveMeasurementStatus)

        val t0 = baseTimeMs + 10 * hourMs
        viewModel.onSaveBarSimulation(timestampMs = t0, odometerKm = 50_000.0)
        awaitState { it.simulator.barAutonomy.allSavedSimulations.size == 1 }

        // Registra tanque cheio real para calibrar nível 4/9 (45 - 24 = 21 L)
        fuelRepository.addFuelEntry(refuel(0L, t0 + hourMs, 50_005.0, 24.0, FuelTypeCatalog.GASOLINA_COMUM, true))
        state = awaitState { it.simulator.barAutonomy.calibrationSummary.calibratedLevelsCount == 1 }

        // Cenário 2: Nível 4/9 já calibrado desabilita botão e bloqueia salvamento
        assertFalse(state.simulator.barAutonomy.calculation.canSaveMeasurement)
        assertEquals(com.example.domain.model.SaveMeasurementStatus.LEVEL_ALREADY_CALIBRATED, state.simulator.barAutonomy.calculation.saveMeasurementStatus)
        val countBeforeBlocked = state.simulator.barAutonomy.allSavedSimulations.size
        viewModel.onSaveBarSimulation(timestampMs = t0 + 2 * hourMs, odometerKm = 50_100.0)
        assertEquals(countBeforeBlocked, viewModel.uiState.value.simulator.barAutonomy.allSavedSimulations.size)

        // Cenário 5: Calibrar 4/9 NÃO bloqueia outro nível pendente (ex.: 5/9)
        viewModel.onSelectBarLevel(5)
        state = awaitState { it.simulator.barAutonomy.selectedBars == 5 }
        assertTrue(state.simulator.barAutonomy.calculation.canSaveMeasurement)
        assertEquals(com.example.domain.model.SaveMeasurementStatus.READY_TO_SAVE, state.simulator.barAutonomy.calculation.saveMeasurementStatus)

        // Cenário 3: Nível 0/9 é inválido -> desabilita e bloqueia
        viewModel.onSelectBarLevel(0)
        state = awaitState { it.simulator.barAutonomy.selectedBars == 0 }
        assertFalse(state.simulator.barAutonomy.calculation.canSaveMeasurement)
        assertEquals(com.example.domain.model.SaveMeasurementStatus.INVALID_LEVEL, state.simulator.barAutonomy.calculation.saveMeasurementStatus)
        viewModel.onSaveBarSimulation(timestampMs = t0 + 3 * hourMs)
        assertEquals(countBeforeBlocked, viewModel.uiState.value.simulator.barAutonomy.allSavedSimulations.size)

        // Cenário 3 & Seção 6: Barra 9/9 é referência de tanque cheio (45 L) -> não exige medição, não conta no 8/8 e desabilita salvar
        viewModel.onSelectBarLevel(9)
        state = awaitState { it.simulator.barAutonomy.selectedBars == 9 }
        assertTrue(state.simulator.barAutonomy.calculation.isFullTankReferenceLevel)
        assertEquals(45.0, state.simulator.barAutonomy.calculation.activeEstimatedLiters, 0.001)
        assertFalse(state.simulator.barAutonomy.calculation.canSaveMeasurement)
        assertEquals(com.example.domain.model.SaveMeasurementStatus.FULL_TANK_REFERENCE, state.simulator.barAutonomy.calculation.saveMeasurementStatus)
        viewModel.onSaveBarSimulation(timestampMs = t0 + 4 * hourMs)
        assertEquals(countBeforeBlocked, viewModel.uiState.value.simulator.barAutonomy.allSavedSimulations.size)

        job.cancel()
    }

    @Test
    fun idempotency_rapidDoubleTapDoesNotDuplicateWhileDistinctConditionAllowsSaving() = runBlocking {
        val job = launch(testDispatcher) { viewModel.uiState.collect {} }
        awaitState { it.vehicle != null }

        viewModel.onSelectBarFuel(FuelTypeCatalog.GASOLINA_COMUM)
        viewModel.onSelectBarLevel(6)
        awaitState { it.simulator.barAutonomy.selectedBars == 6 }

        // Cenário 4: Dois toques rápidos (2s de diferença) NÃO duplicam registro
        val t0 = baseTimeMs + 20 * hourMs
        viewModel.onSaveBarSimulation(timestampMs = t0, odometerKm = 50_100.0)
        viewModel.onSaveBarSimulation(timestampMs = t0 + 2_000L, odometerKm = 50_100.0)
        val afterDoubleTap = awaitState { it.simulator.barAutonomy.allSavedSimulations.size == 1 }
        assertEquals(1, afterDoubleTap.simulator.barAutonomy.allSavedSimulations.size)

        // Mesmo nível pendente no mesmo hodômetro sem abastecimento intermediário continua protegido
        viewModel.onSaveBarSimulation(timestampMs = t0 + 120_000L, odometerKm = 50_100.0)
        assertEquals(1, viewModel.uiState.value.simulator.barAutonomy.allSavedSimulations.size)

        // Nova condição real de uso (outro hodômetro após dirigir + fora da janela de toque duplo) permite salvar
        viewModel.onSaveBarSimulation(timestampMs = t0 + hourMs, odometerKm = 50_180.0)
        val afterNewCondition = awaitState { it.simulator.barAutonomy.allSavedSimulations.size == 2 }
        assertEquals(2, afterNewCondition.simulator.barAutonomy.allSavedSimulations.size)

        job.cancel()
    }

    @Test
    fun flexibleCalibration_outOfOrderSixThenFiveCalibratesOnlyFiveAndLeavesSixPending() {
        val t0 = baseTimeMs
        val (calc6, _) = BarAutonomyCalibrationEngine.evaluateCurrentSimulation(6, FuelTypeCatalog.GASOLINA_COMUM, sandero45, emptyList(), emptyList())
        val (calc5, _) = BarAutonomyCalibrationEngine.evaluateCurrentSimulation(5, FuelTypeCatalog.GASOLINA_COMUM, sandero45, emptyList(), emptyList())

        // Cenários 6 e 7: usuário registra 6/9 (50.000 km), dirige e registra 5/9 (50.020 km), depois completa o tanque (50.023 km)
        val sim6 = BarAutonomyCalibrationEngine.createSimulationRecord(calc6, t0, id = "sim-6", odometerKm = 50_000.0)
        val sim5 = BarAutonomyCalibrationEngine.createSimulationRecord(calc5, t0 + 45 * 60_000L, id = "sim-5", odometerKm = 50_020.0)
        val fullRefuel = refuel(77L, t0 + hourMs, 50_023.0, 20.0, FuelTypeCatalog.GASOLINA_COMUM, isFullTank = true)

        val res = BarAutonomyCalibrationEngine.reconcileAutoAssociations(
            savedRecords = listOf(sim6, sim5),
            fuelEntries = listOf(fullRefuel),
            currentTankCapacityLiters = 45.0
        )

        val updated6 = res.updatedRecords.first { it.id == "sim-6" }
        val updated5 = res.updatedRecords.first { it.id == "sim-5" }

        // Apenas 5/9 é associado; 6/9 permanece pendente; 1 abastecimento nunca calibra múltiplos níveis
        assertEquals(77L, updated5.associatedRefuelId)
        assertEquals(25.0, updated5.observedLiters!!, 0.001)
        assertEquals(SimulationCalibrationStatus.CALIBRADA, updated5.status)

        assertNull(updated6.associatedRefuelId)
        assertNull(updated6.observedLiters)
        assertEquals(SimulationCalibrationStatus.AGUARDANDO, updated6.status)
        assertEquals(1, res.updatedRecords.count { it.associatedRefuelId != null })
    }

    @Test
    fun odometerAndSequenceAssociation_worksBeyondSixHoursWithLowDriftAndRejectsLargeDriftOrInvertedOdometer() {
        val t0 = baseTimeMs
        val (calc5, _) = BarAutonomyCalibrationEngine.evaluateCurrentSimulation(5, FuelTypeCatalog.GASOLINA_COMUM, sandero45, emptyList(), emptyList())

        // Cenário 8a: Leitura às 22h (50.100 km), carro dormiu na garagem, abasteceu tanque cheio 10h depois (50.103 km, delta 3 km)
        // NÃO depende apenas de janela fixa de 6h!
        val overnightSim = BarAutonomyCalibrationEngine.createSimulationRecord(calc5, t0, id = "sim-overnight", odometerKm = 50_100.0)
        val morningFull = refuel(81L, t0 + 10 * hourMs, 50_103.0, 20.5, FuelTypeCatalog.GASOLINA_COMUM, isFullTank = true)
        val overnightRes = BarAutonomyCalibrationEngine.reconcileAutoAssociations(
            savedRecords = listOf(overnightSim),
            fuelEntries = listOf(morningFull),
            currentTankCapacityLiters = 45.0
        )
        assertEquals(81L, overnightRes.updatedRecords.first().associatedRefuelId)
        assertEquals(24.5, overnightRes.updatedRecords.first().observedLiters!!, 0.001)

        // Cenário 8b: Usuário rodou 90 km após registrar 5/9 antes de abastecer -> rejeitado por deslocamento incompatível
        val staleDriftRefuel = refuel(82L, t0 + 2 * hourMs, 50_190.0, 32.0, FuelTypeCatalog.GASOLINA_COMUM, isFullTank = true)
        val staleDriftRes = BarAutonomyCalibrationEngine.reconcileAutoAssociations(
            savedRecords = listOf(overnightSim),
            fuelEntries = listOf(staleDriftRefuel),
            currentTankCapacityLiters = 45.0
        )
        assertNull(staleDriftRes.updatedRecords.first().associatedRefuelId)

        // Cenário 8c: Hodômetro invertido (abastecimento com km menor que a observação) -> rejeitado
        val invertedOdoRefuel = refuel(83L, t0 + hourMs, 50_050.0, 20.0, FuelTypeCatalog.GASOLINA_COMUM, isFullTank = true)
        val invertedRes = BarAutonomyCalibrationEngine.reconcileAutoAssociations(
            savedRecords = listOf(overnightSim),
            fuelEntries = listOf(invertedOdoRefuel),
            currentTankCapacityLiters = 45.0
        )
        assertNull(invertedRes.updatedRecords.first().associatedRefuelId)

        // Cenário 8d: Rajada ambígua (5/9 e 4/9 com 2 min de diferença no mesmo hodômetro) -> rejeitada como ambígua (Cenário 9)
        val (calc4, _) = BarAutonomyCalibrationEngine.evaluateCurrentSimulation(4, FuelTypeCatalog.GASOLINA_COMUM, sandero45, emptyList(), emptyList())
        val burst5 = BarAutonomyCalibrationEngine.createSimulationRecord(calc5, t0, id = "burst-5", odometerKm = 50_200.0)
        val burst4 = BarAutonomyCalibrationEngine.createSimulationRecord(calc4, t0 + 2 * 60_000L, id = "burst-4", odometerKm = 50_200.0)
        val burstRefuel = refuel(84L, t0 + 15 * 60_000L, 50_202.0, 22.0, FuelTypeCatalog.GASOLINA_COMUM, isFullTank = true)
        val burstRes = BarAutonomyCalibrationEngine.reconcileAutoAssociations(
            savedRecords = listOf(burst5, burst4),
            fuelEntries = listOf(burstRefuel),
            currentTankCapacityLiters = 45.0
        )
        assertTrue(burstRes.updatedRecords.all { it.associatedRefuelId == null })
        assertEquals(setOf("burst-5", "burst-4"), burstRes.ambiguousPendingIds)

        // Edição de abastecimento já associado (mudou para parcial) -> invalida associação automaticamente
        val linked = overnightRes.updatedRecords
        val editedToPartial = morningFull.copy(isFullTank = false)
        val revalidated = BarAutonomyCalibrationEngine.reconcileAutoAssociations(
            savedRecords = linked,
            fuelEntries = listOf(editedToPartial),
            currentTankCapacityLiters = 45.0
        )
        assertNull(revalidated.updatedRecords.first().associatedRefuelId)
        assertEquals(SimulationCalibrationStatus.AGUARDANDO, revalidated.updatedRecords.first().status)
    }

    @Test
    fun fuelIndependence_eightLevelCompletionRestartPersistenceAndPostCompletionAutonomy() = runBlocking {
        val job = launch(testDispatcher) { viewModel.uiState.collect {} }

        // Seed 2 tanques cheios de Gasolina para média real (360 km / 30 L = 12 km/L)
        fuelRepository.addFuelEntry(refuel(0L, baseTimeMs, 50_000.0, 35.0, FuelTypeCatalog.GASOLINA_COMUM, true))
        fuelRepository.addFuelEntry(refuel(0L, baseTimeMs + 24 * hourMs, 50_360.0, 30.0, FuelTypeCatalog.GASOLINA_COMUM, true))
        val entries = database.fuelDao().getAllEntriesListSync()
        val refIdBase = entries.first().id

        // Prepara 7 níveis calibrados de Gasolina (1..7) + 5 níveis calibrados de Etanol (1..5)
        // Usa IDs de abastecimentos reais existentes no banco para garantir persistência e reconciliação pós-reinício
        val gasRefIds = (1..8).map { idx ->
            fuelRepository.addFuelEntry(
                refuel(0L, baseTimeMs + (48 + idx * 12) * hourMs, 50_400.0 + idx * 100.0, 45.0 - idx * 5.0, FuelTypeCatalog.GASOLINA_COMUM, true)
            )
            database.fuelDao().getAllEntriesListSync().maxByOrNull { it.id }!!.id
        }
        val ethRefIds = (1..5).map { idx ->
            fuelRepository.addFuelEntry(
                refuel(0L, baseTimeMs + (200 + idx * 12) * hourMs, 51_500.0 + idx * 80.0, 45.0 - idx * 5.0, FuelTypeCatalog.ETANOL, true)
            )
            database.fuelDao().getAllEntriesListSync().maxByOrNull { it.id }!!.id
        }

        val sevenGasRecords = (1..7).map { lvl ->
            linkedRecord(lvl, lvl * 5.0, baseTimeMs + (48 + lvl * 12) * hourMs - 30 * 60_000L, gasRefIds[lvl - 1], FuelTypeCatalog.GASOLINA_COMUM)
        }
        val fiveEthRecords = (1..5).map { lvl ->
            linkedRecord(lvl, lvl * 5.0, baseTimeMs + (200 + lvl * 12) * hourMs - 30 * 60_000L, ethRefIds[lvl - 1], FuelTypeCatalog.ETANOL)
        }
        preferencesManager.saveBarAutonomySimulations(sevenGasRecords + fiveEthRecords)

        // Cenário 11: 7/8 em Gasolina continua pendente; nível 8/9 ainda habilitado
        viewModel.onSelectBarFuel(FuelTypeCatalog.GASOLINA_COMUM)
        viewModel.onSelectBarLevel(8)
        var state = awaitState {
            it.simulator.barAutonomy.calibrationSummary.calibratedLevelsCount == 7 &&
                it.simulator.barAutonomy.selectedBars == 8
        }
        assertFalse(state.simulator.barAutonomy.calibrationSummary.isCalibrationComplete)
        assertTrue(state.simulator.barAutonomy.calculation.canSaveMeasurement)

        // Cenário 12 e 13: Validar o 8º nível conclui automaticamente e desabilita SALVAR MEDIÇÃO
        val eighthGasRecord = linkedRecord(8, 39.5, baseTimeMs + (48 + 8 * 12) * hourMs - 30 * 60_000L, gasRefIds[7], FuelTypeCatalog.GASOLINA_COMUM)
        preferencesManager.saveBarAutonomySimulations(sevenGasRecords + eighthGasRecord + fiveEthRecords)

        state = awaitState { it.simulator.barAutonomy.calibrationSummary.isCalibrationComplete }
        assertEquals(8, state.simulator.barAutonomy.calibrationSummary.calibratedLevelsCount)
        assertEquals(CalibrationConfidenceStatus.CALIBRACAO_CONSOLIDADA, state.simulator.barAutonomy.calibrationSummary.confidenceStatus)
        assertEquals("CALIBRAÇÃO COMPLETA", state.simulator.barAutonomy.calibrationSummary.confidenceStatus.label)
        assertFalse(state.simulator.barAutonomy.calculation.canSaveMeasurement)
        assertEquals(com.example.domain.model.SaveMeasurementStatus.CALIBRATION_COMPLETE, state.simulator.barAutonomy.calculation.saveMeasurementStatus)

        // Cenário 15 e 16: Após conclusão, histórico, gráfico e cálculo de autonomia continuam funcionando normalmente
        assertEquals(8, state.simulator.barAutonomy.historyForSelectedFuel.size)
        assertEquals(8, state.simulator.barAutonomy.chartCalibrationSummary.levels.count { it.isCalibrated })
        assertNotNull(state.simulator.barAutonomy.calculation.estimatedAutonomyKm)
        assertTrue(state.simulator.barAutonomy.calculation.estimatedAutonomyKm!! > 0.0)

        // Cenário 10: Independência por combustível — Etanol com 5/8 continua habilitado no nível 6/9 pendente!
        viewModel.onSelectBarFuel(FuelTypeCatalog.ETANOL)
        viewModel.onSelectBarLevel(6)
        state = awaitState {
            it.simulator.barAutonomy.selectedFuelName == FuelTypeCatalog.ETANOL &&
                it.simulator.barAutonomy.selectedBars == 6
        }
        assertEquals(5, state.simulator.barAutonomy.calibrationSummary.calibratedLevelsCount)
        assertFalse(state.simulator.barAutonomy.calibrationSummary.isCalibrationComplete)
        assertTrue(state.simulator.barAutonomy.calculation.canSaveMeasurement)

        // Cenário 14: Reiniciar o app (novo ViewModel) reconstrói CALIBRAÇÃO COMPLETA para Gasolina sem reabrir calibração
        val restartedVm = FuelViewModel(fuelRepository, vehicleRepository, preferencesManager)
        val restartJob = launch(testDispatcher) { restartedVm.uiState.collect {} }
        restartedVm.onSelectBarFuel(FuelTypeCatalog.GASOLINA_COMUM)
        restartedVm.onSelectBarLevel(3)
        val restartedState = awaitState(restartedVm) {
            it.simulator.barAutonomy.selectedFuelName == FuelTypeCatalog.GASOLINA_COMUM &&
                it.simulator.barAutonomy.calibrationSummary.isCalibrationComplete
        }
        assertTrue(restartedState.simulator.barAutonomy.calibrationSummary.isCalibrationComplete)
        assertFalse(restartedState.simulator.barAutonomy.calculation.canSaveMeasurement)
        assertEquals(com.example.domain.model.SaveMeasurementStatus.CALIBRATION_COMPLETE, restartedState.simulator.barAutonomy.calculation.saveMeasurementStatus)
        assertTrue(refIdBase > 0L)

        restartJob.cancel()
        job.cancel()
    }

    @Test
    fun legacyJsonCompatibility_loadsOldRecordsWithoutFabricatingRetroactiveOdometer() {
        // Cenário 17: JSON antigo sem odometerKm, associatedRefuelSyncUuid e idempotencyKey
        val legacyJson = """
            [
              {
                "id": "legacy-1",
                "timestampMs": ${baseTimeMs},
                "fuelName": "Gasolina Comum",
                "fuelKey": "$gasKey",
                "selectedBars": 4,
                "tankCapacityLiters": 45.0,
                "initialEstimatedLiters": 20.0,
                "status": "AGUARDANDO",
                "associationMode": "NONE",
                "blockAutoAssociation": false,
                "revisionHistory": []
              }
            ]
        """.trimIndent()

        val decoded = BarAutonomyCalibrationEngine.decodeRecordsFromJson(legacyJson)
        assertEquals(1, decoded.size)
        val legacyRec = decoded.first()
        assertEquals("legacy-1", legacyRec.id)
        assertEquals(4, legacyRec.selectedBars)
        assertNull("Nunca deve fabricar hodômetro retroativo para registro legado", legacyRec.odometerKm)
        assertNull(legacyRec.idempotencyKey)
        assertNull(legacyRec.associatedRefuelSyncUuid)

        // Registro legado continua compatível com reconciliação automática dentro da janela conservadora de 6h
        val fullRefuel = refuel(99L, baseTimeMs + 2 * hourMs, 50_200.0, 23.0, FuelTypeCatalog.GASOLINA_COMUM, isFullTank = true)
        val reconciled = BarAutonomyCalibrationEngine.reconcileAutoAssociations(
            savedRecords = decoded,
            fuelEntries = listOf(fullRefuel),
            currentTankCapacityLiters = 45.0
        )
        assertEquals(99L, reconciled.updatedRecords.first().associatedRefuelId)
        assertEquals(22.0, reconciled.updatedRecords.first().observedLiters!!, 0.001)
    }

    private fun linkedRecord(
        bars: Int,
        observedLiters: Double,
        timestampMs: Long,
        refuelId: Long,
        fuelName: String = FuelTypeCatalog.GASOLINA_COMUM
    ): com.example.domain.model.BarAutonomySimulationRecord {
        val (calc, _) = BarAutonomyCalibrationEngine.evaluateCurrentSimulation(
            selectedBars = bars,
            selectedFuelName = fuelName,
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
