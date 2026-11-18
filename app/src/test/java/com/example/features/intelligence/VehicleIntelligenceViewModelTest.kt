package com.example.features.intelligence

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.datastore.PreferencesManager
import com.example.data.repository.FinancialRepositoryImpl
import com.example.data.repository.FuelRepositoryImpl
import com.example.data.repository.MaintenanceRepositoryImpl
import com.example.data.repository.VehicleRepositoryImpl
import com.example.database.AutovexDatabase
import com.example.database.entity.FinancialEntryEntity
import com.example.database.entity.FuelEntryEntity
import com.example.database.entity.MaintenanceEntryEntity
import com.example.database.entity.VehicleEntity
import com.example.domain.model.AlertCategory
import com.example.domain.model.AutonomyConfidenceLevel
import com.example.domain.model.DiagnosticPeriodFilter
import com.example.domain.model.DiagnosticSeverity
import com.example.domain.model.DiagnosticTrendType
import com.example.domain.model.EvolutionHistoryFilter
import com.example.domain.model.RealCostPeriodFilter
import com.example.features.alerts.AlertsViewModel
import com.example.maintenance.MaintenanceNotificationHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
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
class VehicleIntelligenceViewModelTest {

    private val testDispatcher = UnconfinedTestDispatcher()
    private lateinit var context: Context
    private lateinit var database: AutovexDatabase
    private lateinit var fuelRepository: FuelRepositoryImpl
    private lateinit var maintenanceRepository: MaintenanceRepositoryImpl
    private lateinit var financialRepository: FinancialRepositoryImpl
    private lateinit var viewModel: VehicleIntelligenceViewModel
    private lateinit var alertsViewModel: AlertsViewModel

    private val dayMs = 24L * 60L * 60L * 1000L

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, AutovexDatabase::class.java)
            .allowMainThreadQueries()
            .setQueryExecutor(Runnable::run)
            .setTransactionExecutor(Runnable::run)
            .build()
        val prefs = PreferencesManager(context)
        runBlocking {
            database.vehicleDao().insertOrUpdate(
                VehicleEntity(
                    id = 1L,
                    brand = "AUTOVEX",
                    model = "GT",
                    year = 2026,
                    plate = "AVX-2026",
                    tankCapacityLiters = 50.0,
                    initialOdometer = 10000.0,
                    currentOdometer = 10000.0
                )
            )
        }
        val vehicleRepo = VehicleRepositoryImpl(database, prefs)
        fuelRepository = FuelRepositoryImpl(database)
        maintenanceRepository = MaintenanceRepositoryImpl(database)
        financialRepository = FinancialRepositoryImpl(database)

        alertsViewModel = AlertsViewModel(database, prefs)
        viewModel = VehicleIntelligenceViewModel(
            vehicleRepository = vehicleRepo,
            fuelRepository = fuelRepository,
            maintenanceRepository = maintenanceRepository,
            financialRepository = financialRepository,
            alertDao = database.alertDao()
        )
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
        database.close()
    }

    private suspend fun awaitIntelState(
        predicate: (VehicleIntelligenceUiState) -> Boolean
    ): VehicleIntelligenceUiState = withTimeout(5000L) {
        while (true) {
            val current = viewModel.uiState.value
            if (predicate(current)) return@withTimeout current
            kotlinx.coroutines.delay(10L)
        }
        @Suppress("UNREACHABLE_CODE")
        viewModel.uiState.value
    }

    @Test
    fun diagnosticReactsToAddEditDeleteFuelAndSyncsAlertsAndFilters() = runBlocking {
        val collectJob = launch { viewModel.uiState.collect { } }
        val alertsCollectJob = launch { alertsViewModel.uiState.collect { } }

        try {
            val now = System.currentTimeMillis()
            // 1. Apenas 2 ciclos inicialmente -> DADOS INSUFICIENTES
            fuelRepository.addFuelEntry(FuelEntryEntity(timestamp = now - 60 * dayMs, odometer = 10000.0, liters = 40.0, pricePerLiter = 5.5, totalPrice = 220.0, fuelType = "Gasolina Comum", isFullTank = true))
            fuelRepository.addFuelEntry(FuelEntryEntity(timestamp = now - 50 * dayMs, odometer = 10560.0, liters = 40.0, pricePerLiter = 5.5, totalPrice = 220.0, fuelType = "Gasolina Comum", isFullTank = true))
            fuelRepository.addFuelEntry(FuelEntryEntity(timestamp = now - 40 * dayMs, odometer = 11120.0, liters = 40.0, pricePerLiter = 5.5, totalPrice = 220.0, fuelType = "Gasolina Comum", isFullTank = true))

            var state = awaitIntelState { !it.isLoading && it.diagnostic.analyzedCyclesCount == 2 }
            assertEquals(DiagnosticSeverity.INSUFFICIENT_DATA, state.diagnostic.severity)

            // 2. Fecha ciclos com queda progressiva -> reage para ALERT + alerta ativo na Central
            fuelRepository.addFuelEntry(FuelEntryEntity(timestamp = now - 15 * dayMs, odometer = 11520.0, liters = 40.0, pricePerLiter = 5.5, totalPrice = 220.0, fuelType = "Gasolina Comum", isFullTank = true))
            val latestBadId = fuelRepository.addFuelEntry(FuelEntryEntity(timestamp = now - 2 * dayMs, odometer = 11900.0, liters = 40.0, pricePerLiter = 5.5, totalPrice = 220.0, fuelType = "Gasolina Comum", isFullTank = true))

            state = awaitIntelState { it.diagnostic.analyzedCyclesCount == 4 && it.diagnostic.severity == DiagnosticSeverity.ALERT }
            assertEquals(DiagnosticTrendType.PROGRESSIVE_DROP, state.diagnostic.trendType)

            MaintenanceNotificationHelper.syncAlertRecords(database, now)
            state = awaitIntelState { it.activeConsumptionAlerts.isNotEmpty() }
            assertTrue(state.activeConsumptionAlerts.any { it.category == AlertCategory.CONSUMPTION.id })

            // 3. Filtro de período (LAST_30_DAYS) restringe ciclos analisados
            viewModel.selectDiagnosticPeriod(DiagnosticPeriodFilter.LAST_30_DAYS)
            state = awaitIntelState { it.diagnosticPeriodFilter == DiagnosticPeriodFilter.LAST_30_DAYS && it.diagnostic.analyzedCyclesCount == 2 }
            assertEquals(DiagnosticSeverity.INSUFFICIENT_DATA, state.diagnostic.severity)

            viewModel.selectDiagnosticPeriod(DiagnosticPeriodFilter.ALL)
            state = awaitIntelState { it.diagnosticPeriodFilter == DiagnosticPeriodFilter.ALL && it.diagnostic.analyzedCyclesCount == 4 }

            // 4. Editar abastecimento para rendimento normal -> alerta normaliza reativamente
            val allEntries = database.fuelDao().getAllEntriesListSync()
            val entry4 = allEntries.first { it.odometer == 11520.0 }
            val entry5 = allEntries.first { it.id == latestBadId }
            fuelRepository.updateFuelEntry(entry4.copy(odometer = 11680.0))
            fuelRepository.updateFuelEntry(entry5.copy(odometer = 12240.0))

            state = awaitIntelState { it.diagnostic.severity == DiagnosticSeverity.NORMAL }
            MaintenanceNotificationHelper.syncAlertRecords(database, now)
            state = awaitIntelState { it.activeConsumptionAlerts.isEmpty() && it.normalizedConsumptionAlerts.isNotEmpty() }
            assertEquals(1, state.normalizedConsumptionAlerts.size)

            // 5. Excluir último abastecimento reduz para 3 ciclos
            fuelRepository.deleteFuelEntry(latestBadId)
            state = awaitIntelState { it.diagnostic.analyzedCyclesCount == 3 }
        } finally {
            collectJob.cancel()
            alertsCollectJob.cancel()
        }
    }

    @Test
    fun autonomySimulation_reactsToFuelCrudAndFiltersWithoutPersistingData() = runBlocking {
        val collectJob = launch { viewModel.uiState.collect { } }
        try {
            val now = System.currentTimeMillis()
            // Inicia sem presunção de tanque cheio: litros vazio
            viewModel.selectTab(IntelligenceTab.AUTONOMIA)
            viewModel.setSimulationLitersInput("20")
            viewModel.setTripDistanceInput("240")

            // Adiciona 1 ciclo completo de Gasolina (12 km/L a R$ 6,00/L)
            fuelRepository.addFuelEntry(FuelEntryEntity(timestamp = now - 45 * dayMs, odometer = 10000.0, liters = 40.0, pricePerLiter = 6.0, totalPrice = 240.0, fuelType = "Gasolina Comum", isFullTank = true))
            val secondId = fuelRepository.addFuelEntry(FuelEntryEntity(timestamp = now - 10 * dayMs, odometer = 10480.0, liters = 40.0, pricePerLiter = 6.0, totalPrice = 240.0, fuelType = "Gasolina Comum", isFullTank = true))

            var state = awaitIntelState {
                !it.isLoading &&
                    it.autonomySimulation.fuelSimulations.firstOrNull()?.validCyclesCount == 1
            }
            var gas = state.autonomySimulation.fuelSimulations.first()
            assertEquals(AutonomyConfidenceLevel.LOW, gas.confidence)
            assertEquals(240.0, gas.estimatedAutonomyKm!!, 0.01) // 20 L * 12 km/L
            assertEquals(20.0, gas.estimatedLitersNeeded!!, 0.01) // 240 km / 12 km/L
            assertEquals(120.0, gas.estimatedCostForDistance!!, 0.01)

            // Editar abastecimento para 560 km rodados (14 km/L) -> previsão atualiza reativamente
            val entry2 = database.fuelDao().getAllEntriesListSync().first { it.id == secondId }
            fuelRepository.updateFuelEntry(entry2.copy(odometer = 10560.0))
            state = awaitIntelState {
                (it.autonomySimulation.fuelSimulations.firstOrNull()?.historicalAvgKmPerLiter ?: 0.0) > 13.5
            }
            gas = state.autonomySimulation.fuelSimulations.first()
            assertEquals(14.0, gas.historicalAvgKmPerLiter!!, 0.001)
            assertEquals(280.0, gas.estimatedAutonomyKm!!, 0.01)

            // Adicionar parcial aberto não distorce média dos ciclos fechados
            val partialId = fuelRepository.addFuelEntry(FuelEntryEntity(timestamp = now - 2 * dayMs, odometer = 10700.0, liters = 15.0, pricePerLiter = 6.2, totalPrice = 93.0, fuelType = "Gasolina Comum", isFullTank = false))
            state = awaitIntelState { it.autonomySimulation.openPartialEntriesCount == 1 }
            assertEquals(14.0, state.autonomySimulation.fuelSimulations.first().historicalAvgKmPerLiter!!, 0.001)

            // Remover parcial aberto e excluir segundo abastecimento -> retorna para DADOS INSUFICIENTES
            fuelRepository.deleteFuelEntry(partialId)
            fuelRepository.deleteFuelEntry(secondId)
            state = awaitIntelState {
                it.autonomySimulation.fuelSimulations.firstOrNull()?.confidence == AutonomyConfidenceLevel.INSUFFICIENT_DATA
            }
            assertNull(state.autonomySimulation.fuelSimulations.first().estimatedAutonomyKm)

            // Simulações nunca gravam registros financeiros nem extras de combustível
            assertEquals(0, database.financialDao().getAllListSync().size)
            assertEquals(1, database.fuelDao().getAllEntriesListSync().size)
        } finally {
            collectJob.cancel()
        }
    }

    @Test
    fun evolutionHistory_reactsToFuelMaintenanceFinancialCrudAndFilters() = runBlocking {
        val collectJob = launch { viewModel.uiState.collect { } }
        try {
            val now = System.currentTimeMillis()
            viewModel.selectTab(IntelligenceTab.EVOLUCAO)

            // 1. Incluir abastecimentos (1 ciclo completo de Gasolina) + manutenção + despesa financeira paga e pendente
            fuelRepository.addFuelEntry(FuelEntryEntity(timestamp = now - 20 * dayMs, odometer = 10000.0, liters = 40.0, pricePerLiter = 6.0, totalPrice = 240.0, fuelType = "Gasolina Comum", isFullTank = true))
            val fuel2Id = fuelRepository.addFuelEntry(FuelEntryEntity(timestamp = now - 5 * dayMs, odometer = 10480.0, liters = 40.0, pricePerLiter = 6.0, totalPrice = 240.0, fuelType = "Gasolina Comum", isFullTank = true))
            val maintId = database.maintenanceDao().insert(MaintenanceEntryEntity(timestamp = now - 4 * dayMs, odometer = 10490.0, title = "Troca de filtros", serviceType = "PREVENTIVE", cost = 200.0, isCompleted = true))
            // Espelho vinculado não pode gerar dupla contagem!
            database.financialDao().insert(FinancialEntryEntity(timestamp = now - 4 * dayMs, category = "SERVICO_GERAL", description = "Espelho", amount = 200.0, isPaid = true, linkedMaintenanceId = maintId))
            val finId = financialRepository.addManualExpense(category = "SEGURO", description = "Seguro", amount = 320.0, timestamp = now - 2 * dayMs, isPaid = true, dueDate = null, notes = "")
            financialRepository.addManualExpense(category = "IPVA", description = "IPVA Pendente", amount = 500.0, timestamp = now - 1 * dayMs, isPaid = false, dueDate = null, notes = "")

            var state = awaitIntelState {
                !it.isLoading &&
                    it.evolutionHistory.spendingSummary.periodTotalPaid == 1000.0 &&
                    it.evolutionHistory.spendingSummary.periodPendingTotal == 500.0
            }
            assertEquals(1, state.evolutionHistory.spendingSummary.linkedMirrorsExcludedCount)
            assertEquals(490.0, state.evolutionHistory.totalTrackedOdometerGainKm, 0.01)

            // 2. Filtro da linha do tempo por MANUTENÇÃO
            viewModel.selectEvolutionHistoryFilter(EvolutionHistoryFilter.MAINTENANCE)
            state = awaitIntelState {
                it.evolutionHistoryFilter == EvolutionHistoryFilter.MAINTENANCE &&
                    it.filteredEvolutionHistoryItems.size == 1
            }
            viewModel.selectEvolutionHistoryFilter(EvolutionHistoryFilter.ALL)

            // 3. Editar manutenção para R$ 350 -> gasto pago sobe para R$ 1150
            val savedMaint = database.maintenanceDao().getById(maintId)!!
            maintenanceRepository.updateMaintenanceEntry(savedMaint.copy(cost = 350.0))
            state = awaitIntelState { it.evolutionHistory.spendingSummary.periodTotalPaid == 1150.0 }

            // 4. Excluir despesa manual de R$ 320 -> gasto pago cai para R$ 830 e linha do tempo permanece consistente
            financialRepository.deleteManualExpense(finId)
            state = awaitIntelState { it.evolutionHistory.spendingSummary.periodTotalPaid == 830.0 }

            // 5. Excluir último abastecimento -> ciclo desaparece e filtro de período reflete atualização
            fuelRepository.deleteFuelEntry(fuel2Id)
            viewModel.selectEvolutionPeriod(RealCostPeriodFilter.LAST_30_DAYS)
            state = awaitIntelState {
                it.evolutionPeriodFilter == RealCostPeriodFilter.LAST_30_DAYS &&
                    it.evolutionHistory.consumptionEvolutionByFuel.all { s -> s.validCyclesCount == 0 }
            }
            assertTrue(state.evolutionHistory.timelineItems.none { it.id.startsWith("tl_cycle_") })
        } finally {
            collectJob.cancel()
        }
    }
}
