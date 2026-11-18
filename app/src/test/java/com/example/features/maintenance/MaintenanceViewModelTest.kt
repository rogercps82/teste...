package com.example.features.maintenance

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.datastore.PreferencesManager
import com.example.data.repository.MaintenanceRepositoryImpl
import com.example.data.repository.VehicleRepositoryImpl
import com.example.database.AutovexDatabase
import com.example.database.entity.VehicleEntity
import com.example.domain.model.MaintenanceCriterion
import com.example.domain.model.MaintenanceDueStatus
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
class MaintenanceViewModelTest {

    private val testDispatcher = UnconfinedTestDispatcher()
    private lateinit var context: Context
    private lateinit var database: AutovexDatabase
    private lateinit var preferencesManager: PreferencesManager
    private lateinit var maintenanceRepository: MaintenanceRepositoryImpl
    private lateinit var vehicleRepository: VehicleRepositoryImpl
    private var notificationTriggerCount = 0
    private lateinit var viewModel: MaintenanceViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        notificationTriggerCount = 0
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
                    plate = "AVX-2026",
                    initialOdometer = 10000.0,
                    currentOdometer = 15000.0
                )
            )
        }
        maintenanceRepository = MaintenanceRepositoryImpl(database)
        vehicleRepository = VehicleRepositoryImpl(database, preferencesManager)
        viewModel = MaintenanceViewModel(
            maintenanceRepository = maintenanceRepository,
            vehicleRepository = vehicleRepository,
            onMaintenanceUpdated = { notificationTriggerCount++ }
        )
    }

    @After
    fun tearDown() {
        database.close()
        Dispatchers.resetMain()
    }

    private suspend fun awaitState(predicate: (MaintenanceUiState) -> Boolean): MaintenanceUiState =
        withTimeout(5_000L) {
            viewModel.uiState.first { !it.isLoading && predicate(it) }
        }

    @Test
    fun loadsFiveUnconfiguredDefaultPlans_andConfiguresCustomAndStandardPlans() = runBlocking {
        val job = launch(testDispatcher) { viewModel.uiState.collect {} }

        val initial = awaitState { it.planSnapshots.size == 5 }
        assertTrue(initial.planSnapshots.all { it.status == MaintenanceDueStatus.NOT_CONFIGURED })
        assertEquals(0, initial.summary.configuredCount)

        // Configure ENGINE_OIL plan by KM with overdue nextDueKm (14500 <= 15000 current)
        val oilPlan = initial.planSnapshots.first { it.plan.itemKey == "ENGINE_OIL" }.plan
        viewModel.openConfigurePlan(oilPlan)
        viewModel.onPlanCriterionChanged(MaintenanceCriterion.KM)
        viewModel.onPlanIntervalKmChanged("10000")
        viewModel.onPlanWarningKmChanged("500")
        viewModel.onPlanLastKmChanged("4500")
        viewModel.savePlan()

        var state = awaitState { !it.showPlanDialog && it.summary.configuredCount == 1 }
        assertEquals(1, state.summary.overdueCount)
        assertTrue(notificationTriggerCount >= 1)

        // Create custom service ("Troca de Velas")
        viewModel.openCreateCustomPlan()
        viewModel.onPlanNameChanged("Troca de Velas")
        viewModel.onPlanCriterionChanged(MaintenanceCriterion.KM)
        viewModel.onPlanIntervalKmChanged("30000")
        viewModel.onPlanLastKmChanged("10000")
        viewModel.savePlan()

        state = awaitState { it.planSnapshots.size == 6 && !it.showPlanDialog }
        val customSnapshot = state.planSnapshots.first { it.plan.name == "Troca de Velas" }
        assertEquals(MaintenanceDueStatus.UP_TO_DATE, customSnapshot.status)
        assertEquals(40000.0, customSnapshot.plan.nextDueKm!!, 0.001)

        job.cancel()
    }

    @Test
    fun confirmCompletionAndHistorySearchEditDelete_workEndToEnd() = runBlocking {
        val job = launch(testDispatcher) { viewModel.uiState.collect {} }
        val initial = awaitState { it.planSnapshots.size == 5 }

        val filterPlan = initial.planSnapshots.first { it.plan.itemKey == "OIL_FILTER" }.plan
        viewModel.openConfigurePlan(filterPlan)
        viewModel.onPlanCriterionChanged(MaintenanceCriterion.KM)
        viewModel.onPlanIntervalKmChanged("10000")
        viewModel.onPlanLastKmChanged("5000")
        viewModel.savePlan()

        var state = awaitState { !it.showPlanDialog && it.summary.configuredCount == 1 }
        val configuredPlan = state.planSnapshots.first { it.plan.itemKey == "OIL_FILTER" }.plan

        // Confirm completion with invalid negative km -> unlocks isSubmitting
        viewModel.openConfirmCompletion(configuredPlan)
        viewModel.onConfirmKmChanged("-5")
        viewModel.confirmCompletion()
        state = awaitState { it.confirmError != null }
        assertFalse(state.isSubmitting)

        // Confirm valid completion at 15200 km with R$95.00
        viewModel.onConfirmKmChanged("15200")
        viewModel.onConfirmPaidValueChanged("95.00")
        viewModel.onConfirmWorkshopChanged("Autocenter Alpha")
        viewModel.confirmCompletion()

        state = awaitState { it.planToConfirm == null && it.historyEntries.size == 1 }
        val historyEntry = state.historyEntries.first()
        assertEquals("Filtro de óleo", historyEntry.title)
        assertEquals(95.0, historyEntry.cost, 0.001)
        assertNotNull(database.financialDao().getByLinkedMaintenanceId(historyEntry.id))

        // Filter history by query
        viewModel.onHistorySearchChanged("Alpha")
        assertEquals(1, viewModel.uiState.value.filteredHistory.size)
        viewModel.onHistorySearchChanged("Inexistente")
        assertEquals(0, viewModel.uiState.value.filteredHistory.size)
        viewModel.onHistorySearchChanged("")

        // Edit history entry
        viewModel.openEditHistory(historyEntry)
        viewModel.onEditHistoryCostChanged("120.00")
        viewModel.saveHistoryEdit()
        state = awaitState { it.historyBeingEdited == null && it.historyEntries.first().cost == 120.0 }
        assertEquals(120.0, database.financialDao().getByLinkedMaintenanceId(historyEntry.id)!!.amount, 0.001)

        // Delete history entry
        viewModel.requestDeleteHistory(state.historyEntries.first())
        viewModel.executeDeleteHistory()
        state = awaitState { it.historyEntries.isEmpty() }
        assertEquals(0, database.financialDao().getAllListSync().size)

        job.cancel()
    }

    @Test
    fun editOrDeleteLatestHistory_recalculatesParentPlanNextDueAndCopyRuleDoesNotAlterHistory() = runBlocking {
        val job = launch(testDispatcher) { viewModel.uiState.collect {} }
        val initial = awaitState { it.planSnapshots.size == 5 }

        // Configura Troca de óleo (intervalKm = 10000, lastMaintenanceKm = 10000 -> nextDueKm = 20000)
        val oilPlan = initial.planSnapshots.first { it.plan.itemKey == "ENGINE_OIL" }.plan
        viewModel.openConfigurePlan(oilPlan)
        viewModel.onPlanCriterionChanged(MaintenanceCriterion.KM)
        viewModel.onPlanIntervalKmChanged("10000")
        viewModel.onPlanWarningKmChanged("500")
        viewModel.onPlanLastKmChanged("10000")
        viewModel.savePlan()

        var state = awaitState { !it.showPlanDialog && it.summary.configuredCount == 1 }
        val configuredOil = state.planSnapshots.first { it.plan.itemKey == "ENGINE_OIL" }.plan
        assertEquals(20000.0, configuredOil.nextDueKm!!, 0.001)

        // Confirma manutenção realizada aos 15000 km -> nextDueKm deve virar 25000 km
        viewModel.openConfirmCompletion(configuredOil)
        viewModel.onConfirmKmChanged("15000")
        viewModel.onConfirmPaidValueChanged("280")
        viewModel.confirmCompletion()
        state = awaitState { it.planToConfirm == null && it.historyEntries.size == 1 }
        assertEquals(25000.0, state.planSnapshots.first { it.plan.itemKey == "ENGINE_OIL" }.plan.nextDueKm!!, 0.001)

        // Edita o odômetro desse histórico para 16000 km -> plano pai deve recalcular nextDueKm para 26000 km!
        val entry = state.historyEntries.first()
        viewModel.openEditHistory(entry)
        viewModel.onEditHistoryKmChanged("16000")
        viewModel.saveHistoryEdit()
        state = awaitState {
            it.historyBeingEdited == null &&
                it.planSnapshots.first { p -> p.plan.itemKey == "ENGINE_OIL" }.plan.nextDueKm == 26000.0
        }
        assertEquals(16000.0, state.planSnapshots.first { it.plan.itemKey == "ENGINE_OIL" }.plan.lastMaintenanceKm!!, 0.001)

        // Exclui o único registro de histórico -> plano limpa última execução vinculada
        viewModel.requestDeleteHistory(state.historyEntries.first())
        viewModel.executeDeleteHistory()
        state = awaitState { it.historyEntries.isEmpty() }

        // Testa COPIAR REGRA de ENGINE_OIL para OIL_FILTER e AIR_FILTER sem apagar histórico algum
        val targetOilFilter = state.planSnapshots.first { it.plan.itemKey == "OIL_FILTER" }.plan
        val targetAirFilter = state.planSnapshots.first { it.plan.itemKey == "AIR_FILTER" }.plan
        val sourceOil = state.planSnapshots.first { it.plan.itemKey == "ENGINE_OIL" }.plan

        viewModel.openCopyConfigDialog(sourceOil)
        viewModel.toggleCopyTargetPlan(targetOilFilter.id)
        viewModel.toggleCopyTargetPlan(targetAirFilter.id)
        viewModel.onCopyIntervalKmChanged("10000")
        viewModel.onCopyWarningKmChanged("800")
        viewModel.executeApplyCopyConfig()

        state = awaitState { !it.showCopyConfigDialog && it.summary.configuredCount >= 3 }
        val updatedOilFilter = state.planSnapshots.first { it.plan.itemKey == "OIL_FILTER" }.plan
        val updatedAirFilter = state.planSnapshots.first { it.plan.itemKey == "AIR_FILTER" }.plan
        assertEquals(10000.0, updatedOilFilter.intervalKm!!, 0.001)
        assertEquals(800.0, updatedOilFilter.warningKmBefore!!, 0.001)
        assertEquals(26000.0, updatedOilFilter.nextDueKm!!, 0.001) // currentOdometer (16000) + 10000
        assertEquals(10000.0, updatedAirFilter.intervalKm!!, 0.001)
        assertEquals(0, state.historyEntries.size)

        job.cancel()
    }
}
