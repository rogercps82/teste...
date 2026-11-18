package com.example.features.financial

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
import com.example.domain.model.FinancialExpenseCategory
import com.example.domain.model.RealCostPeriodFilter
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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class FinancialViewModelTest {

    private val testDispatcher = UnconfinedTestDispatcher()
    private lateinit var context: Context
    private lateinit var database: AutovexDatabase
    private lateinit var financialRepository: FinancialRepositoryImpl
    private lateinit var viewModel: FinancialViewModel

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
                    initialOdometer = 10000.0,
                    currentOdometer = 11000.0
                )
            )
        }
        financialRepository = FinancialRepositoryImpl(database)
        viewModel = FinancialViewModel(
            vehicleRepository = VehicleRepositoryImpl(database, prefs),
            fuelRepository = FuelRepositoryImpl(database),
            maintenanceRepository = MaintenanceRepositoryImpl(database),
            financialRepository = financialRepository
        )
    }

    @After
    fun tearDown() {
        database.close()
        Dispatchers.resetMain()
    }

    private suspend fun awaitState(predicate: (FinancialUiState) -> Boolean): FinancialUiState =
        withTimeout(5_000L) {
            viewModel.uiState.first { !it.isLoading && predicate(it) }
        }

    @Test
    fun manualExpensesCrudAndPaidToggle_workCorrectlyWithoutDoubleCountingLinkedMaintenance() = runBlocking {
        val job = launch(testDispatcher) { viewModel.uiState.collect {} }

        // Insere manutenção de R$400 + seu lançamento financeiro espelho vinculado
        val maintId = database.maintenanceDao().insert(
            MaintenanceEntryEntity(
                vehicleId = 1L,
                timestamp = System.currentTimeMillis(),
                odometer = 11000.0,
                title = "Freios",
                serviceType = "PREVENTIVE",
                cost = 400.0
            )
        )
        database.financialDao().insert(
            FinancialEntryEntity(
                vehicleId = 1L,
                timestamp = System.currentTimeMillis(),
                category = "MAINTENANCE",
                description = "Manutenção: Freios",
                amount = 400.0,
                isPaid = true,
                linkedMaintenanceId = maintId
            )
        )

        var state = awaitState { it.linkedMaintenanceExpensesCount == 1 }
        assertEquals(400.0, state.report.totalVehicleCost, 0.001)
        assertTrue(state.manualExpenses.isEmpty())

        // Cria despesa manual pendente de IPVA de R$1.000
        viewModel.saveManualExpense(
            editingEntry = null,
            category = FinancialExpenseCategory.IPVA,
            description = "IPVA 2026",
            amountRaw = "1000.00",
            timestampMs = System.currentTimeMillis(),
            isPaid = false,
            dueDateMs = System.currentTimeMillis() + 86_400_000L,
            notes = "Parcela única"
        )

        state = awaitState { it.manualExpenses.size == 1 }
        assertEquals(1400.0, state.report.totalVehicleCost, 0.001)
        assertEquals(1000.0, state.report.otherManualPendingTotal, 0.001)
        assertEquals(1.40, state.report.realCostPerKm!!, 0.001)

        // Marca como paga
        val created = state.manualExpenses.first()
        assertFalse(created.isPaid)
        viewModel.togglePaidStatus(created)
        state = awaitState { it.manualExpenses.firstOrNull()?.isPaid == true }
        assertEquals(1000.0, state.report.otherManualPaidTotal, 0.001)
        assertEquals(0.0, state.report.otherManualPendingTotal, 0.001)

        // Tentar excluir despesa vinculada à manutenção deve falhar com segurança
        val linkedFin = database.financialDao().getByLinkedMaintenanceId(maintId)!!
        var blocked = false
        try {
            financialRepository.deleteManualExpense(linkedFin.id)
        } catch (_: IllegalStateException) {
            blocked = true
        }
        assertTrue(blocked)
        assertNotNull(database.financialDao().getByLinkedMaintenanceId(maintId))

        // Tentar registrar pedágio diretamente no repositório deve ser recusado
        var tollBlocked = false
        try {
            financialRepository.addManualExpense("TOLL", "Pedágio", 25.0, System.currentTimeMillis(), true, null, "")
        } catch (_: IllegalArgumentException) {
            tollBlocked = true
        }
        assertTrue(tollBlocked)

        // Exclui despesa manual
        viewModel.deleteManualExpense(created.id)
        state = awaitState { it.manualExpenses.isEmpty() }
        assertEquals(400.0, state.report.totalVehicleCost, 0.001)

        job.cancel()
    }

    @Test
    fun realCostAnalysis_reactsLiveToFuelMaintenanceFinancialCrudAndPeriodFilters() = runBlocking {
        val job = launch(testDispatcher) { viewModel.uiState.collect {} }
        val dayMs = 24L * 60L * 60L * 1000L
        val now = System.currentTimeMillis()

        // 2 abastecimentos espaçados por 500 km nos últimos 15 dias
        database.fuelDao().insert(
            FuelEntryEntity(
                id = 1L,
                timestamp = now - 15 * dayMs,
                odometer = 10000.0,
                liters = 40.0,
                pricePerLiter = 5.0,
                totalPrice = 200.0,
                fuelType = "Gasolina Comum",
                isFullTank = true
            )
        )
        database.fuelDao().insert(
            FuelEntryEntity(
                id = 2L,
                timestamp = now - 5 * dayMs,
                odometer = 10500.0,
                liters = 40.0,
                pricePerLiter = 5.0,
                totalPrice = 200.0,
                fuelType = "Gasolina Comum",
                isFullTank = true
            )
        )

        var state = awaitState { it.realCostAnalysis.periodFuelPaid == 400.0 }
        assertEquals(500.0, state.realCostAnalysis.periodDrivenKm, 0.001)
        assertEquals(0.80, state.realCostAnalysis.periodCostPerKm!!, 0.001)

        // Insere manutenção concluída + espelho financeiro vinculado -> R$ 600 adicionais, zero dupla contagem
        val maintId = database.maintenanceDao().insert(
            MaintenanceEntryEntity(
                vehicleId = 1L,
                timestamp = now - 10 * dayMs,
                odometer = 10250.0,
                title = "Freios",
                serviceType = "CORRECTIVE",
                cost = 600.0,
                isCompleted = true
            )
        )
        database.financialDao().insert(
            FinancialEntryEntity(
                vehicleId = 1L,
                timestamp = now - 10 * dayMs,
                category = "MAINTENANCE",
                description = "Manutenção: Freios",
                amount = 600.0,
                isPaid = true,
                linkedMaintenanceId = maintId
            )
        )

        state = awaitState { it.realCostAnalysis.periodMaintenancePaid == 600.0 }
        assertEquals(1000.0, state.realCostAnalysis.periodTotalPaid, 0.001)
        assertEquals(2.00, state.realCostAnalysis.periodCostPerKm!!, 0.001)
        assertEquals(1, state.realCostAnalysis.linkedMaintenanceMirrorsExcludedCount)

        // Adiciona despesa paga dentro do intervalo -> passa a R$ 1.500 (R$ 3,00/km)
        viewModel.saveManualExpense(
            editingEntry = null,
            category = FinancialExpenseCategory.IPVA,
            description = "IPVA",
            amountRaw = "500.00",
            timestampMs = now - 8 * dayMs,
            isPaid = true,
            dueDateMs = null,
            notes = ""
        )
        state = awaitState { it.realCostAnalysis.periodOtherManualPaid == 500.0 }
        assertEquals(1500.0, state.realCostAnalysis.periodTotalPaid, 0.001)
        assertEquals(3.00, state.realCostAnalysis.periodCostPerKm!!, 0.001)

        // Edita a despesa para pendente -> sai imediatamente do total pago e do R$/km, indo para pendentes
        val manual = state.manualExpenses.first()
        viewModel.togglePaidStatus(manual)
        state = awaitState { it.realCostAnalysis.periodOtherManualPaid == 0.0 && it.realCostAnalysis.periodPendingTotal == 500.0 }
        assertEquals(2.00, state.realCostAnalysis.periodCostPerKm!!, 0.001)

        // Altera filtro personalizado para últimos 7 dias (apenas 1 abastecimento no período -> R$/km do período indisponível, acumulado preservado)
        viewModel.setCustomDateRange(now - 7 * dayMs, now)
        state = awaitState { it.periodFilter == RealCostPeriodFilter.CUSTOM }
        assertEquals(null, state.realCostAnalysis.periodCostPerKm)
        assertEquals(200.0, state.realCostAnalysis.unassociatedPaidTotal, 0.001)
        assertEquals(2.00, state.realCostAnalysis.accumulatedCostPerKm!!, 0.001)

        // Volta para 30 dias -> R$/km retorna imediatamente consistente
        viewModel.setPeriodFilter(RealCostPeriodFilter.LAST_30_DAYS)
        state = awaitState { it.periodFilter == RealCostPeriodFilter.LAST_30_DAYS }
        assertEquals(2.00, state.realCostAnalysis.periodCostPerKm!!, 0.001)

        job.cancel()
    }
}
