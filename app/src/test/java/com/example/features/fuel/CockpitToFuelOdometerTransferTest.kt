package com.example.features.fuel

import android.app.Application
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextReplacement
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.datastore.PreferencesManager
import com.example.data.repository.FuelRepositoryImpl
import com.example.data.repository.VehicleRepositoryImpl
import com.example.database.AutovexDatabase
import com.example.database.entity.VehicleEntity
import com.example.domain.model.AutomaticMeasurementStatus
import com.example.domain.model.FuelTypeCatalog
import com.example.domain.model.Vehicle
import com.example.features.dashboard.DashboardScreen
import com.example.features.dashboard.DashboardUiState
import com.example.ui.theme.AutovexTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, qualifiers = "w412dp-h915dp")
class CockpitToFuelOdometerTransferTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val testDispatcher = UnconfinedTestDispatcher()
    private lateinit var context: Context
    private lateinit var database: AutovexDatabase
    private lateinit var preferencesManager: PreferencesManager
    private lateinit var fuelRepository: FuelRepositoryImpl
    private lateinit var vehicleRepository: VehicleRepositoryImpl
    private lateinit var fuelViewModel: FuelViewModel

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
            preferencesManager.cancelTrackingSession()
            database.vehicleDao().insertOrUpdate(
                VehicleEntity(
                    id = 1L,
                    brand = "AUTOVEX",
                    model = "GT 2.0",
                    year = 2026,
                    plate = "AVX-2026",
                    fuelType = "Flex",
                    tankCapacityLiters = 55.0,
                    initialOdometer = 20_000.0,
                    currentOdometer = 24_000.0
                )
            )
        }
        fuelRepository = FuelRepositoryImpl(database)
        vehicleRepository = VehicleRepositoryImpl(database, preferencesManager)
        fuelViewModel = FuelViewModel(fuelRepository, vehicleRepository, preferencesManager)
    }

    @After
    fun tearDown() {
        database.close()
        Dispatchers.resetMain()
    }

    private suspend fun awaitFuelState(predicate: (FuelUiState) -> Boolean): FuelUiState =
        withTimeout(5_000L) {
            fuelViewModel.uiState.first { it.vehicle != null && predicate(it) }
        }

    private fun editableFieldInside(tag: String) =
        composeRule.onNode(hasSetTextAction() and hasAnyAncestor(hasTestTag(tag)))

    private fun createDashboardState(currentKm: Double = 24_000.0): DashboardUiState {
        return DashboardUiState(
            isLoading = false,
            vehicle = Vehicle(
                id = 1L,
                brand = "AUTOVEX",
                model = "GT 2.0",
                year = 2026,
                plate = "AVX-2026",
                fuelType = "Flex",
                tankCapacityLiters = 55.0,
                initialOdometer = 20_000.0,
                currentOdometer = currentKm
            ),
            automaticMeasurement = AutomaticMeasurementStatus(
                isActive = true,
                activeFuelType = FuelTypeCatalog.GASOLINA_COMUM
            )
        )
    }

    @Test
    fun test1_cockpitAbastecerOpensQuickFuelFormAndOdometerSyncsToFuelTab(): Unit = runBlocking {
        val initial = awaitFuelState { it.formOdometerStr == "24000" }
        assertEquals("24000", initial.formOdometerStr)

        var currentRoute by mutableStateOf("dashboard")
        var cockpitKm by mutableStateOf(24_000.0)

        composeRule.setContent {
            AutovexTheme(motionEnabledOverride = false) {
                if (currentRoute == "dashboard") {
                    DashboardScreen(
                        uiState = createDashboardState(currentKm = cockpitKm),
                        onUpdateOdometer = { newKm ->
                            cockpitKm = newKm
                            runBlocking { vehicleRepository.updateOdometer(newKm) }
                        },
                        onQuickFuel = { _, _, _, _, _ -> },
                        onConfirmMaintenance = { _, _, _, _, _ -> },
                        onNavigateToVehicle = {},
                        onNavigateToMaintenance = {},
                        onNavigateToBackup = {},
                        onDismissMessage = {}
                    )
                } else {
                    val fuelState by fuelViewModel.uiState.collectAsStateWithLifecycle()
                    FuelScreen(
                        uiState = fuelState,
                        onSelectTab = fuelViewModel::selectTab,
                        onFormDateTimeChanged = fuelViewModel::onFormDateTimeChanged,
                        onFormFuelTypeChanged = fuelViewModel::onFormFuelTypeChanged,
                        onFormCustomFuelTypeChanged = fuelViewModel::onFormCustomFuelTypeChanged,
                        onFormGasStationChanged = fuelViewModel::onFormGasStationChanged,
                        onFormOdometerChanged = fuelViewModel::onFormOdometerChanged,
                        onFormLitersChanged = fuelViewModel::onFormLitersChanged,
                        onFormPricePerLiterChanged = fuelViewModel::onFormPricePerLiterChanged,
                        onFormTotalPriceChanged = fuelViewModel::onFormTotalPriceChanged,
                        onFormIsFullTankChanged = fuelViewModel::onFormIsFullTankChanged,
                        onFormNotesChanged = fuelViewModel::onFormNotesChanged,
                        onSaveEntry = fuelViewModel::saveFuelEntry,
                        onResetForm = { fuelViewModel.resetForm() },
                        onEditEntry = fuelViewModel::editEntry,
                        onConfirmDelete = fuelViewModel::confirmDelete,
                        onCancelDelete = fuelViewModel::cancelDelete,
                        onExecuteDelete = fuelViewModel::executeDelete,
                        onShowDetail = fuelViewModel::showDetail,
                        onDismissDetail = fuelViewModel::dismissDetail,
                        onSetPeriodFilter = fuelViewModel::setPeriodFilter,
                        onSetFuelTypeFilter = fuelViewModel::setFuelTypeFilter,
                        onNavigateBack = {
                            fuelViewModel.clearTransientCockpitTransfer(resetUneditedForm = true)
                            currentRoute = "dashboard"
                        },
                        onDismissUserMessage = fuelViewModel::clearUserMessage,
                        onConsumeCockpitOdometerTransfer = fuelViewModel::consumeCockpitOdometerTransfer
                    )
                }
            }
        }
        composeRule.waitForIdle()

        // 1. Atualiza o odômetro no Cockpit para 25.430 km
        composeRule.onNodeWithTag("dashboard_scroll_container")
            .performScrollToNode(hasTestTag("btn_adjust_odometer_cockpit"))
        composeRule.onNodeWithTag("btn_adjust_odometer_cockpit").performClick()
        composeRule.waitForIdle()
        editableFieldInside("input_new_odometer").performTextReplacement("25.430")
        composeRule.onNodeWithTag("btn_confirm_odometer").performClick()
        composeRule.waitForIdle()

        // 2. Clicar em + ABASTECER no Cockpit mantém e abre o formulário de abastecimento (QuickFuelDialog)
        composeRule.onNodeWithTag("btn_abastecer_cockpit").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("dialog_quick_fuel").assertIsDisplayed()
        editableFieldInside("quick_fuel_odometer_input").assertTextContains("25430")

        // 3. Na aba Abastecer, o campo Odômetro Atual também recebe automaticamente 25430 sem cache antigo
        val synced = awaitFuelState { it.formOdometerStr == "25430" }
        assertEquals("25430", synced.formOdometerStr)
        assertEquals(25430.0, FuelViewModel.parseOdometerInput("25.430")!!, 0.0001)
        assertEquals(25430.5, FuelViewModel.parseOdometerInput("25430,5")!!, 0.0001)
        assertEquals("25430.5", FuelViewModel.formatExactOdometer(25430.5))

        composeRule.runOnIdle { currentRoute = "abastecer" }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("fuel_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("fuel_scroll_container")
            .performScrollToNode(hasTestTag("fuel_odometer_input"))
        editableFieldInside("fuel_odometer_input").assertTextContains("25430")
    }

    @Test
    fun test2_manualEdit_afterCockpitTransferPreserves25435AndSavesAccurately(): Unit = runBlocking {
        awaitFuelState { it.formOdometerStr == "24000" }
        fuelViewModel.prepareRefuelFromCockpit(odometerKm = 25_430.0, rawInput = "25.430")

        composeRule.setContent {
            AutovexTheme(motionEnabledOverride = false) {
                val fuelState by fuelViewModel.uiState.collectAsStateWithLifecycle()
                FuelScreen(
                    uiState = fuelState,
                    onSelectTab = fuelViewModel::selectTab,
                    onFormDateTimeChanged = fuelViewModel::onFormDateTimeChanged,
                    onFormFuelTypeChanged = fuelViewModel::onFormFuelTypeChanged,
                    onFormCustomFuelTypeChanged = fuelViewModel::onFormCustomFuelTypeChanged,
                    onFormGasStationChanged = fuelViewModel::onFormGasStationChanged,
                    onFormOdometerChanged = fuelViewModel::onFormOdometerChanged,
                    onFormLitersChanged = fuelViewModel::onFormLitersChanged,
                    onFormPricePerLiterChanged = fuelViewModel::onFormPricePerLiterChanged,
                    onFormTotalPriceChanged = fuelViewModel::onFormTotalPriceChanged,
                    onFormIsFullTankChanged = fuelViewModel::onFormIsFullTankChanged,
                    onFormNotesChanged = fuelViewModel::onFormNotesChanged,
                    onSaveEntry = fuelViewModel::saveFuelEntry,
                    onResetForm = { fuelViewModel.resetForm() },
                    onEditEntry = fuelViewModel::editEntry,
                    onConfirmDelete = fuelViewModel::confirmDelete,
                    onCancelDelete = fuelViewModel::cancelDelete,
                    onExecuteDelete = fuelViewModel::executeDelete,
                    onShowDetail = fuelViewModel::showDetail,
                    onDismissDetail = fuelViewModel::dismissDetail,
                    onSetPeriodFilter = fuelViewModel::setPeriodFilter,
                    onSetFuelTypeFilter = fuelViewModel::setFuelTypeFilter,
                    onNavigateBack = {},
                    onDismissUserMessage = fuelViewModel::clearUserMessage,
                    onConsumeCockpitOdometerTransfer = fuelViewModel::consumeCockpitOdometerTransfer
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("fuel_scroll_container")
            .performScrollToNode(hasTestTag("fuel_odometer_input"))
        editableFieldInside("fuel_odometer_input").assertTextContains("25.430")

        editableFieldInside("fuel_odometer_input").performTextReplacement("25.435")
        composeRule.waitForIdle()

        vehicleRepository.updateOdometer(24_200.0)
        composeRule.waitForIdle()
        assertEquals("25.435", fuelViewModel.uiState.value.formOdometerStr)
        editableFieldInside("fuel_odometer_input").assertTextContains("25.435")

        fuelViewModel.onFormLitersChanged("40")
        fuelViewModel.onFormPricePerLiterChanged("5.89")
        fuelViewModel.saveFuelEntry()

        val savedState = awaitFuelState { it.allEntries.size == 1 && !it.isSubmitting }
        val savedEntry = savedState.allEntries.single()
        assertEquals(25_435.0, savedEntry.odometer, 0.001)
        assertEquals(40.0, savedEntry.liters, 0.001)
        assertEquals(235.60, savedEntry.totalPrice, 0.001)
        assertNull(savedState.pendingCockpitOdometerTransfer)
    }

    @Test
    fun test3_navigationAndRecomposition_keepsTransferredKmWithoutReapplyingOrReverting(): Unit = runBlocking {
        awaitFuelState { it.formOdometerStr == "24000" }
        fuelViewModel.prepareRefuelFromCockpit(odometerKm = 25_430.0, rawInput = "25.430")

        var hostRecreationKey by mutableIntStateOf(0)

        composeRule.setContent {
            AutovexTheme(motionEnabledOverride = false) {
                key(hostRecreationKey) {
                    val fuelState by fuelViewModel.uiState.collectAsStateWithLifecycle()
                    FuelScreen(
                        uiState = fuelState,
                        onSelectTab = fuelViewModel::selectTab,
                        onFormDateTimeChanged = fuelViewModel::onFormDateTimeChanged,
                        onFormFuelTypeChanged = fuelViewModel::onFormFuelTypeChanged,
                        onFormCustomFuelTypeChanged = fuelViewModel::onFormCustomFuelTypeChanged,
                        onFormGasStationChanged = fuelViewModel::onFormGasStationChanged,
                        onFormOdometerChanged = fuelViewModel::onFormOdometerChanged,
                        onFormLitersChanged = fuelViewModel::onFormLitersChanged,
                        onFormPricePerLiterChanged = fuelViewModel::onFormPricePerLiterChanged,
                        onFormTotalPriceChanged = fuelViewModel::onFormTotalPriceChanged,
                        onFormIsFullTankChanged = fuelViewModel::onFormIsFullTankChanged,
                        onFormNotesChanged = fuelViewModel::onFormNotesChanged,
                        onSaveEntry = fuelViewModel::saveFuelEntry,
                        onResetForm = { fuelViewModel.resetForm() },
                        onEditEntry = fuelViewModel::editEntry,
                        onConfirmDelete = fuelViewModel::confirmDelete,
                        onCancelDelete = fuelViewModel::cancelDelete,
                        onExecuteDelete = fuelViewModel::executeDelete,
                        onShowDetail = fuelViewModel::showDetail,
                        onDismissDetail = fuelViewModel::dismissDetail,
                        onSetPeriodFilter = fuelViewModel::setPeriodFilter,
                        onSetFuelTypeFilter = fuelViewModel::setFuelTypeFilter,
                        onNavigateBack = {},
                        onDismissUserMessage = fuelViewModel::clearUserMessage,
                        onConsumeCockpitOdometerTransfer = fuelViewModel::consumeCockpitOdometerTransfer
                    )
                }
            }
        }
        composeRule.waitForIdle()

        assertNull(fuelViewModel.uiState.value.pendingCockpitOdometerTransfer)
        assertEquals("25.430", fuelViewModel.uiState.value.formOdometerStr)

        vehicleRepository.updateOdometer(24_100.0)
        composeRule.runOnIdle { hostRecreationKey = 1 }
        composeRule.waitForIdle()
        composeRule.runOnIdle { hostRecreationKey = 2 }
        composeRule.waitForIdle()

        assertEquals("25.430", fuelViewModel.uiState.value.formOdometerStr)
        composeRule.onNodeWithTag("fuel_scroll_container")
            .performScrollToNode(hasTestTag("fuel_odometer_input"))
        editableFieldInside("fuel_odometer_input").assertTextContains("25.430")
    }

    @Test
    fun test4_cancellation_discardsTemporaryTransferAndRestoresRealVehicleKm(): Unit = runBlocking {
        awaitFuelState { it.formOdometerStr == "24000" }
        fuelViewModel.prepareRefuelFromCockpit(odometerKm = 25_430.0, rawInput = "25.430")
        assertEquals("25.430", fuelViewModel.uiState.value.formOdometerStr)

        fuelViewModel.clearTransientCockpitTransfer(resetUneditedForm = true)
        assertNull(fuelViewModel.uiState.value.pendingCockpitOdometerTransfer)
        assertEquals("24000", fuelViewModel.uiState.value.formOdometerStr)

        fuelViewModel.prepareRefuelFromCockpit(odometerKm = 26_100.0, rawInput = "26.100")
        assertEquals("26.100", fuelViewModel.uiState.value.formOdometerStr)
    }

    @Test
    fun test5_conventionalFlow_directAccessToFuelTabWorksNormallyAndSyncsVehicleOdometer(): Unit = runBlocking {
        val initial = awaitFuelState { it.formOdometerStr == "24000" }
        assertEquals("24000", initial.formOdometerStr)

        vehicleRepository.updateOdometer(24_800.0)
        val synced = awaitFuelState { it.formOdometerStr == "24800" }
        assertEquals("24800", synced.formOdometerStr)

        composeRule.setContent {
            AutovexTheme(motionEnabledOverride = false) {
                val fuelState by fuelViewModel.uiState.collectAsStateWithLifecycle()
                FuelScreen(
                    uiState = fuelState,
                    onSelectTab = fuelViewModel::selectTab,
                    onFormDateTimeChanged = fuelViewModel::onFormDateTimeChanged,
                    onFormFuelTypeChanged = fuelViewModel::onFormFuelTypeChanged,
                    onFormCustomFuelTypeChanged = fuelViewModel::onFormCustomFuelTypeChanged,
                    onFormGasStationChanged = fuelViewModel::onFormGasStationChanged,
                    onFormOdometerChanged = fuelViewModel::onFormOdometerChanged,
                    onFormLitersChanged = fuelViewModel::onFormLitersChanged,
                    onFormPricePerLiterChanged = fuelViewModel::onFormPricePerLiterChanged,
                    onFormTotalPriceChanged = fuelViewModel::onFormTotalPriceChanged,
                    onFormIsFullTankChanged = fuelViewModel::onFormIsFullTankChanged,
                    onFormNotesChanged = fuelViewModel::onFormNotesChanged,
                    onSaveEntry = fuelViewModel::saveFuelEntry,
                    onResetForm = { fuelViewModel.resetForm() },
                    onEditEntry = fuelViewModel::editEntry,
                    onConfirmDelete = fuelViewModel::confirmDelete,
                    onCancelDelete = fuelViewModel::cancelDelete,
                    onExecuteDelete = fuelViewModel::executeDelete,
                    onShowDetail = fuelViewModel::showDetail,
                    onDismissDetail = fuelViewModel::dismissDetail,
                    onSetPeriodFilter = fuelViewModel::setPeriodFilter,
                    onSetFuelTypeFilter = fuelViewModel::setFuelTypeFilter,
                    onNavigateBack = {},
                    onDismissUserMessage = fuelViewModel::clearUserMessage,
                    onConsumeCockpitOdometerTransfer = fuelViewModel::consumeCockpitOdometerTransfer
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("fuel_scroll_container")
            .performScrollToNode(hasTestTag("fuel_odometer_input"))
        editableFieldInside("fuel_odometer_input").assertTextContains("24800")

        fuelViewModel.onFormLitersChanged("35")
        fuelViewModel.onFormPricePerLiterChanged("6.00")
        fuelViewModel.saveFuelEntry()

        val afterSave = awaitFuelState { it.allEntries.size == 1 && !it.isSubmitting }
        assertEquals(24_800.0, afterSave.allEntries.single().odometer, 0.001)
        assertEquals(210.0, afterSave.allEntries.single().totalPrice, 0.001)
    }
}
