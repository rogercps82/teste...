package com.example.features.dashboard

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.datastore.PreferencesManager
import com.example.data.repository.FuelRepositoryImpl
import com.example.data.repository.MaintenanceRepositoryImpl
import com.example.data.repository.VehicleRepositoryImpl
import com.example.database.AutovexDatabase
import com.example.database.entity.MaintenancePlanEntity
import com.example.database.entity.VehicleEntity
import com.example.domain.model.AutomaticMeasurementStatus
import com.example.domain.model.FuelCalculationUtils
import com.example.domain.model.MaintenanceCriterion
import com.example.domain.model.MaintenanceDueStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.StateFlow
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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class DashboardViewModelTest {

    private val testDispatcher = UnconfinedTestDispatcher()
    private lateinit var context: Context
    private lateinit var database: AutovexDatabase
    private lateinit var preferencesManager: PreferencesManager
    private lateinit var vehicleRepo: VehicleRepositoryImpl
    private lateinit var fuelRepo: FuelRepositoryImpl
    private lateinit var maintenanceRepo: MaintenanceRepositoryImpl
    private lateinit var viewModel: DashboardViewModel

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
            database.vehicleDao().insertOrUpdate(
                VehicleEntity(
                    id = 1L,
                    brand = "AUTOVEX",
                    model = "GT",
                    year = 2026,
                    plate = "AVX-3000",
                    fuelType = "Flex",
                    tankCapacityLiters = 50.0,
                    initialOdometer = 10000.0,
                    currentOdometer = 12000.0
                )
            )
        }
        vehicleRepo = VehicleRepositoryImpl(database, preferencesManager)
        fuelRepo = FuelRepositoryImpl(database)
        maintenanceRepo = MaintenanceRepositoryImpl(database)
        viewModel = DashboardViewModel(vehicleRepo, fuelRepo, maintenanceRepo, preferencesManager)
    }

    @After
    fun tearDown() {
        database.close()
        Dispatchers.resetMain()
    }

    private suspend fun awaitUiState(
        flow: StateFlow<DashboardUiState>,
        predicate: (DashboardUiState) -> Boolean = { true }
    ): DashboardUiState = withTimeout(5_000L) {
        flow.first { !it.isLoading && predicate(it) }
    }

    @Test
    fun initialCockpitState_waitsFirstFullTankAutomaticallyAndHasNoFakeMiniCharts() = runBlocking {
        val job = launch(testDispatcher) { viewModel.uiState.collect {} }

        val state = awaitUiState(viewModel.uiState)
        assertFalse(state.isMeasuringActive)
        assertEquals(AutomaticMeasurementStatus.STATUS_WAITING, state.automaticMeasurement.statusBadgeText)
        assertEquals(0, state.maintenanceSummary.configuredCount)
        assertEquals(0.0, state.totalAccumulatedSpent, 0.001)
        assertTrue(state.miniCharts.consumptionKmLSeries.isEmpty())
        assertTrue(state.miniCharts.accumulatedSpentSeries.isEmpty())
        assertEquals(12000.0, state.vehicle?.currentOdometer ?: 0.0, 0.001)

        job.cancel()
    }

    @Test
    fun automaticMeasurement_fullTankStartsPartialAccumulatesSecondFullTankClosesAndPersistsAcrossRestart() = runBlocking {
        val job = launch(testDispatcher) { viewModel.uiState.collect {} }
        awaitUiState(viewModel.uiState)

        // Situação A: primeiro tanque cheio -> inicia medição automática automaticamente
        viewModel.quickFuel(odometer = 12000.0, liters = 40.0, pricePerLiter = 5.50, fuelType = "Gasolina Comum", isFullTank = true)
        var state = awaitUiState(viewModel.uiState) { it.telemetry.fuelEntriesCount == 1 && !it.isSubmitting }
        assertTrue(state.isMeasuringActive)
        assertEquals(AutomaticMeasurementStatus.STATUS_ACTIVE, state.automaticMeasurement.statusBadgeText)
        assertEquals(12000.0, state.automaticMeasurement.referenceStartOdometer!!, 0.001)
        assertEquals(0, state.automaticMeasurement.partialFillsCount)

        // Situação B: abastecimento parcial -> acumula sem fechar ciclo
        viewModel.quickFuel(odometer = 12200.0, liters = 15.0, pricePerLiter = 5.50, fuelType = "Gasolina Comum", isFullTank = false)
        state = awaitUiState(viewModel.uiState) { it.telemetry.fuelEntriesCount == 2 && !it.isSubmitting }
        assertTrue(state.isMeasuringActive)
        assertEquals(1, state.automaticMeasurement.partialFillsCount)
        assertEquals(15.0, state.automaticMeasurement.accumulatedPartialLiters, 0.001)
        assertEquals(200.0, state.automaticMeasurement.currentCalculableDistanceKm, 0.001)

        // Simula reinício do app: novo DashboardViewModel lendo o mesmo banco Room
        val restartedViewModel = DashboardViewModel(vehicleRepo, fuelRepo, maintenanceRepo, preferencesManager)
        val restartJob = launch(testDispatcher) { restartedViewModel.uiState.collect {} }
        val restartedState = awaitUiState(restartedViewModel.uiState) { it.telemetry.fuelEntriesCount == 2 }
        assertTrue(restartedState.isMeasuringActive)
        assertEquals(1, restartedState.automaticMeasurement.partialFillsCount)
        assertEquals(15.0, restartedState.automaticMeasurement.accumulatedPartialLiters, 0.001)

        // Situação C: segundo tanque cheio (45L em 12600 km) -> fecha Ciclo #1 (600 km / 60 L = 10.0 km/L) e inicia Ciclo #2
        restartedViewModel.quickFuel(odometer = 12600.0, liters = 45.0, pricePerLiter = 5.50, fuelType = "Gasolina Comum", isFullTank = true)
        val closedState = awaitUiState(restartedViewModel.uiState) { it.telemetry.fuelEntriesCount == 3 && !it.isSubmitting }
        assertTrue(closedState.isMeasuringActive)
        assertNotNull(closedState.latestCompletedCycle)
        assertEquals(10.0, closedState.latestCompletedCycle!!.kmPerLiter, 0.001)
        assertEquals(600.0, closedState.latestCompletedCycle!!.distanceKm, 0.001)
        assertEquals(60.0, closedState.latestCompletedCycle!!.totalLiters, 0.001)
        assertEquals(12600.0, closedState.automaticMeasurement.referenceStartOdometer!!, 0.001)
        assertEquals(0, closedState.automaticMeasurement.partialFillsCount)

        restartJob.cancel()
        job.cancel()
    }

    @Test
    fun quickFuel_blocksLitersAboveTankCapacityAndUpdatesCombinedAccumulatedSpendWithoutDuplication() = runBlocking {
        val job = launch(testDispatcher) { viewModel.uiState.collect {} }
        awaitUiState(viewModel.uiState)

        // Bloqueia abastecimento acima da capacidade configurada (50.0 L)
        viewModel.quickFuel(odometer = 12300.0, liters = 55.0, pricePerLiter = 5.0, fuelType = "Etanol", isFullTank = true)
        var state = awaitUiState(viewModel.uiState) { it.errorMessage != null }
        assertEquals(FuelCalculationUtils.TANK_CAPACITY_EXCEEDED_ERROR, state.errorMessage)
        assertEquals(0, state.telemetry.fuelEntriesCount)
        viewModel.clearMessages()

        // Rejeita odômetro regressivo
        viewModel.quickFuel(odometer = 11500.0, liters = 30.0, pricePerLiter = 5.0, fuelType = "Etanol", isFullTank = true)
        state = awaitUiState(viewModel.uiState) { it.errorMessage != null }
        assertFalse(state.isSubmitting)
        viewModel.clearMessages()

        // Abastecimento válido no limite exato da capacidade (50.0 L) -> permitido (<= capacidade)
        viewModel.quickFuel(odometer = 12300.0, liters = 50.0, pricePerLiter = 4.0, fuelType = "Etanol", isFullTank = true)
        state = awaitUiState(viewModel.uiState) { it.telemetry.totalFuelSpent == 200.0 }

        // Manutenção preventiva + confirmação pelo Cockpit com R$ 350
        val planId = maintenanceRepo.savePlan(
            MaintenancePlanEntity(
                vehicleId = 1L,
                itemKey = "ENGINE_OIL",
                name = "Troca de óleo do motor",
                criterion = MaintenanceCriterion.KM.id,
                intervalKm = 10000.0,
                warningKmBefore = 500.0,
                lastMaintenanceKm = 2500.0,
                nextDueKm = 12500.0
            )
        )
        state = awaitUiState(viewModel.uiState) { it.maintenanceSummary.configuredCount == 1 }
        assertEquals(MaintenanceDueStatus.UPCOMING, state.maintenanceSummary.nextMaintenance?.status)

        viewModel.confirmMaintenanceFromCockpit(
            planId = planId,
            completedKm = 12500.0,
            paidValue = 350.0,
            workshop = "Oficina A",
            notes = "Troca feita"
        )
        state = awaitUiState(viewModel.uiState) { it.totalAccumulatedSpent == 550.0 }
        assertEquals(200.0, state.telemetry.totalFuelSpent, 0.001)
        assertEquals(350.0, state.telemetry.totalExpensesSpent, 0.001)
        assertEquals(550.0, state.totalAccumulatedSpent, 0.001)
        assertEquals(MaintenanceDueStatus.UP_TO_DATE, state.maintenanceSummary.nextMaintenance?.status)
        assertEquals(22500.0, state.maintenanceSummary.nextMaintenance!!.plan.nextDueKm!!, 0.001)

        // Atualizar odômetro recoloca manutenção em UPCOMING reativamente
        viewModel.updateOdometer(22100.0)
        state = awaitUiState(viewModel.uiState) {
            it.vehicle?.currentOdometer == 22100.0 &&
                it.maintenanceSummary.nextMaintenance?.status == MaintenanceDueStatus.UPCOMING
        }
        assertEquals(1, state.maintenanceSummary.upcomingCount)

        job.cancel()
    }
}

