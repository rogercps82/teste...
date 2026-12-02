package com.example.features.opening

import android.app.Application
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.datastore.PreferencesManager
import com.example.data.repository.FinancialRepositoryImpl
import com.example.data.repository.FuelRepositoryImpl
import com.example.data.repository.MaintenanceRepositoryImpl
import com.example.data.repository.TollRepositoryImpl
import com.example.data.repository.VehicleRepositoryImpl
import com.example.database.AutovexDatabase
import com.example.database.entity.FuelEntryEntity
import com.example.domain.model.SmartOpeningTelemetry
import com.example.features.alerts.AlertsViewModel
import com.example.features.backup.BackupViewModel
import com.example.features.charts.ChartsViewModel
import com.example.features.dashboard.DashboardViewModel
import com.example.features.financial.FinancialViewModel
import com.example.features.fuel.FuelViewModel
import com.example.features.intelligence.VehicleIntelligenceViewModel
import com.example.features.maintenance.MaintenanceViewModel
import com.example.features.performance.VehiclePerformanceViewModel
import com.example.features.tolls.TollManagementViewModel
import com.example.features.vehicle.VehicleProfileViewModel
import com.example.navigation.AutovexDestination
import com.example.navigation.AutovexNavHost
import com.example.ui.theme.AutovexTheme
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, qualifiers = "w412dp-h915dp")
class SmartOpeningScreenAndNavigationTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var database: AutovexDatabase
    private lateinit var preferencesManager: PreferencesManager
    private lateinit var viewModelStore: ViewModelStore
    private lateinit var vehicleRepository: VehicleRepositoryImpl
    private lateinit var fuelRepository: FuelRepositoryImpl

    private lateinit var dashboardViewModel: DashboardViewModel
    private lateinit var fuelViewModel: FuelViewModel
    private lateinit var maintenanceViewModel: MaintenanceViewModel
    private lateinit var chartsViewModel: ChartsViewModel
    private lateinit var vehicleProfileViewModel: VehicleProfileViewModel
    private lateinit var backupViewModel: BackupViewModel
    private lateinit var financialViewModel: FinancialViewModel
    private lateinit var vehiclePerformanceViewModel: VehiclePerformanceViewModel
    private lateinit var vehicleIntelligenceViewModel: VehicleIntelligenceViewModel
    private lateinit var alertsViewModel: AlertsViewModel
    private lateinit var tollManagementViewModel: TollManagementViewModel
    private lateinit var smartOpeningViewModel: SmartOpeningViewModel
    private lateinit var navController: NavHostController

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, AutovexDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        preferencesManager = PreferencesManager(context)
        viewModelStore = ViewModelStore()

        vehicleRepository = VehicleRepositoryImpl(database, preferencesManager)
        fuelRepository = FuelRepositoryImpl(database)
        val maintenanceRepository = MaintenanceRepositoryImpl(database)
        val financialRepository = FinancialRepositoryImpl(database)
        val tollRepository = TollRepositoryImpl(context, database)

        runBlocking {
            vehicleRepository.ensureDefaultVehicleCreated()
            maintenanceRepository.ensureDefaultPlansExist()
        }

        dashboardViewModel = ViewModelProvider(
            viewModelStore,
            DashboardViewModel.Factory(
                repository = vehicleRepository,
                fuelRepository = fuelRepository,
                maintenanceRepository = maintenanceRepository,
                preferencesManager = preferencesManager,
                onMaintenanceUpdated = {},
                financialRepository = financialRepository,
                alertDao = database.alertDao()
            )
        )[DashboardViewModel::class.java]

        fuelViewModel = ViewModelProvider(
            viewModelStore,
            FuelViewModel.Factory(
                fuelRepository = fuelRepository,
                vehicleRepository = vehicleRepository,
                preferencesManager = preferencesManager,
                onFuelUpdated = {}
            )
        )[FuelViewModel::class.java]

        maintenanceViewModel = ViewModelProvider(
            viewModelStore,
            MaintenanceViewModel.Factory(
                maintenanceRepository = maintenanceRepository,
                vehicleRepository = vehicleRepository,
                onMaintenanceUpdated = {}
            )
        )[MaintenanceViewModel::class.java]

        chartsViewModel = ViewModelProvider(
            viewModelStore,
            ChartsViewModel.Factory(
                fuelRepository = fuelRepository,
                maintenanceRepository = maintenanceRepository,
                vehicleRepository = vehicleRepository
            )
        )[ChartsViewModel::class.java]

        vehicleProfileViewModel = ViewModelProvider(
            viewModelStore,
            VehicleProfileViewModel.Factory(
                repository = vehicleRepository,
                preferencesManager = preferencesManager
            )
        )[VehicleProfileViewModel::class.java]

        backupViewModel = ViewModelProvider(
            viewModelStore,
            BackupViewModel.Factory(
                context = context,
                database = database,
                preferencesManager = preferencesManager
            )
        )[BackupViewModel::class.java]

        financialViewModel = ViewModelProvider(
            viewModelStore,
            FinancialViewModel.Factory(
                vehicleRepository = vehicleRepository,
                fuelRepository = fuelRepository,
                maintenanceRepository = maintenanceRepository,
                financialRepository = financialRepository,
                onFinancialUpdated = {},
                tollRepository = tollRepository
            )
        )[FinancialViewModel::class.java]

        vehiclePerformanceViewModel = ViewModelProvider(
            viewModelStore,
            VehiclePerformanceViewModel.Factory(
                vehicleRepository = vehicleRepository,
                fuelRepository = fuelRepository
            )
        )[VehiclePerformanceViewModel::class.java]

        vehicleIntelligenceViewModel = ViewModelProvider(
            viewModelStore,
            VehicleIntelligenceViewModel.Factory(
                vehicleRepository = vehicleRepository,
                fuelRepository = fuelRepository,
                maintenanceRepository = maintenanceRepository,
                financialRepository = financialRepository,
                alertDao = database.alertDao()
            )
        )[VehicleIntelligenceViewModel::class.java]

        alertsViewModel = ViewModelProvider(
            viewModelStore,
            AlertsViewModel.Factory(
                database = database,
                preferencesManager = preferencesManager
            )
        )[AlertsViewModel::class.java]

        tollManagementViewModel = ViewModelProvider(
            viewModelStore,
            TollManagementViewModel.Factory(
                tollRepository = tollRepository
            )
        )[TollManagementViewModel::class.java]

        smartOpeningViewModel = ViewModelProvider(
            viewModelStore,
            SmartOpeningViewModel.Factory(
                vehicleRepository = vehicleRepository,
                fuelRepository = fuelRepository
            )
        )[SmartOpeningViewModel::class.java]
    }

    @After
    fun tearDown() {
        viewModelStore.clear()
        database.close()
    }

    private fun seedEthanolHistoryAndActiveCycle() = runBlocking {
        vehicleRepository.updateOdometer(85_000.0)
        val entries = listOf(
            FuelEntryEntity(odometer = 80_000.0, liters = 40.0, pricePerLiter = 3.8, totalPrice = 152.0, fuelType = "Etanol", isFullTank = true, timestamp = 1_700_000_000_000L),
            FuelEntryEntity(odometer = 80_320.0, liters = 40.0, pricePerLiter = 3.8, totalPrice = 152.0, fuelType = "Etanol", isFullTank = true, timestamp = 1_700_100_000_000L),
            FuelEntryEntity(odometer = 80_640.0, liters = 40.0, pricePerLiter = 3.8, totalPrice = 152.0, fuelType = "Etanol", isFullTank = true, timestamp = 1_700_200_000_000L),
            FuelEntryEntity(odometer = 80_960.0, liters = 40.0, pricePerLiter = 3.8, totalPrice = 152.0, fuelType = "Etanol", isFullTank = true, timestamp = 1_700_300_000_000L),
            FuelEntryEntity(odometer = 84_800.0, liters = 20.0, pricePerLiter = 3.9, totalPrice = 78.0, fuelType = "Etanol", isFullTank = false, timestamp = 1_700_400_000_000L)
        )
        database.fuelDao().insertAll(entries)
    }

    private var activeOpeningViewModelState by mutableStateOf<SmartOpeningViewModel?>(null)
    private var recomposeKeyState by mutableStateOf(0)

    private fun setAppContent(openingVm: SmartOpeningViewModel = smartOpeningViewModel) {
        activeOpeningViewModelState = openingVm
        composeRule.setContent {
            val currentOpeningVm = activeOpeningViewModelState ?: openingVm
            androidx.compose.runtime.key(recomposeKeyState) {
                navController = rememberNavController()
                AutovexTheme {
                    AutovexNavHost(
                        dashboardViewModel = dashboardViewModel,
                        fuelViewModel = fuelViewModel,
                        maintenanceViewModel = maintenanceViewModel,
                        chartsViewModel = chartsViewModel,
                        vehicleProfileViewModel = vehicleProfileViewModel,
                        backupViewModel = backupViewModel,
                        financialViewModel = financialViewModel,
                        vehiclePerformanceViewModel = vehiclePerformanceViewModel,
                        vehicleIntelligenceViewModel = vehicleIntelligenceViewModel,
                        alertsViewModel = alertsViewModel,
                        tollManagementViewModel = tollManagementViewModel,
                        smartOpeningViewModel = currentOpeningVm,
                        navController = navController
                    )
                }
            }
        }
        composeRule.waitUntil(5000) {
            composeRule.onAllNodesWithTag("smart_opening_screen")
                .fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.waitForIdle()
    }

    private fun enterCockpitFromOpening() {
        composeRule.onNodeWithTag("btn_enter_cockpit").performClick()
        composeRule.waitUntil(5000) {
            composeRule.onAllNodesWithTag("dashboard_scroll_container")
                .fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.waitForIdle()
    }

    @Test
    fun startupDisplaysSmartOpeningScreenWithAllRequiredTelemetryAndOfflineEthanolImage() {
        seedEthanolHistoryAndActiveCycle()
        setAppContent()

        composeRule.onNodeWithTag("smart_opening_screen").assertIsDisplayed()
        assertTrue(
            composeRule.onAllNodesWithTag("dashboard_scroll_container")
                .fetchSemanticsNodes().isEmpty()
        )

        composeRule.onNodeWithTag("smart_opening_logo").assertIsDisplayed()
        composeRule.onNodeWithTag("smart_opening_hero_image").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Ilustração temática do combustível Etanol")
            .assertIsDisplayed()
        composeRule.onNodeWithTag("smart_opening_status_badge")
            .assertTextContains(SmartOpeningTelemetry.STATUS_MEASURING)
        composeRule.onNodeWithTag("smart_opening_fuel_value")
            .assertTextContains("Etanol")
        composeRule.onNodeWithTag("smart_opening_liters_value")
            .assertTextContains("20,00 L")
        composeRule.onNodeWithTag("smart_opening_odometer_value")
            .assertTextContains("85.000 km")

        composeRule.onNodeWithTag("smart_opening_estimate_card").performScrollTo()
        composeRule.onNodeWithTag("smart_opening_estimate_value")
            .assertTextContains("85.160 km")
        composeRule.onNodeWithTag("smart_opening_estimate_disclaimer")
            .assertTextContains(SmartOpeningTelemetry.DISCLAIMER_TEXT)
        composeRule.onNodeWithTag("btn_enter_cockpit").assertIsDisplayed()
    }

    @Test
    fun openingScreenDisplaysCorrectOfflineHeroImageForGasolinaDieselGnvAndNeutral() {
        runBlocking {
            // Gasolina Aditivada
            vehicleRepository.updateOdometer(20_000.0)
            database.fuelDao().insert(
                FuelEntryEntity(odometer = 19_800.0, liters = 40.0, pricePerLiter = 6.0, totalPrice = 240.0, fuelType = "Gasolina Aditivada", isFullTank = true)
            )
        }
        setAppContent()
        composeRule.waitUntil(5000) {
            composeRule.onAllNodesWithText("Gasolina Aditivada", substring = true)
                .fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithContentDescription("Ilustração temática do combustível Gasolina")
            .assertIsDisplayed()

        // Troca para Diesel S10 em nova medição
        runBlocking {
            database.fuelDao().clearAll()
            database.fuelDao().insert(
                FuelEntryEntity(odometer = 20_000.0, liters = 50.0, pricePerLiter = 6.2, totalPrice = 310.0, fuelType = "Diesel S10", isFullTank = true)
            )
        }
        composeRule.waitUntil(5000) {
            composeRule.onAllNodesWithText("Diesel S10", substring = true)
                .fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithContentDescription("Ilustração temática do combustível Diesel")
            .assertIsDisplayed()

        // Troca para GNV
        runBlocking {
            database.fuelDao().clearAll()
            database.fuelDao().insert(
                FuelEntryEntity(odometer = 20_000.0, liters = 15.0, pricePerLiter = 4.5, totalPrice = 67.5, fuelType = "GNV", isFullTank = true)
            )
        }
        composeRule.waitUntil(5000) {
            composeRule.onAllNodesWithText("GNV", substring = true)
                .fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithContentDescription("Ilustração temática do combustível GNV")
            .assertIsDisplayed()

        // Sem medição ativa (apenas parcial) -> Imagem neutra
        runBlocking {
            database.fuelDao().clearAll()
            database.fuelDao().insert(
                FuelEntryEntity(odometer = 20_000.0, liters = 15.0, pricePerLiter = 4.5, totalPrice = 67.5, fuelType = "Etanol", isFullTank = false)
            )
        }
        composeRule.waitUntil(5000) {
            composeRule.onAllNodesWithText(SmartOpeningTelemetry.STATUS_NO_ACTIVE_MEASUREMENT, substring = true)
                .fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithContentDescription("Ilustração institucional AUTOVEX 2.0")
            .assertIsDisplayed()
    }

    @Test
    fun reactiveTelemetryUpdate_recalculatesEstimateWhenLitersOrOdometerChange() {
        seedEthanolHistoryAndActiveCycle()
        setAppContent()

        composeRule.onNodeWithTag("smart_opening_estimate_card").performScrollTo()
        composeRule.waitUntil(5000) {
            composeRule.onAllNodesWithText("85.160 km", substring = true)
                .fetchSemanticsNodes().isNotEmpty()
        }

        // Inserir mais 10 L parciais (total acumulado -> 30 L => 30 * 8 = 240 km => 85.240 km)
        runBlocking {
            database.fuelDao().insert(
                FuelEntryEntity(
                    odometer = 84_950.0,
                    liters = 10.0,
                    pricePerLiter = 3.9,
                    totalPrice = 39.0,
                    fuelType = "Etanol",
                    isFullTank = false,
                    timestamp = 1_700_450_000_000L
                )
            )
        }

        composeRule.waitUntil(5000) {
            composeRule.onAllNodesWithText("85.240 km", substring = true)
                .fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("smart_opening_liters_value")
            .assertTextContains("30,00 L")
    }

    @Test
    fun enterCockpitButton_opensCockpit_andOpeningScreenNeverReappearsInSession() {
        seedEthanolHistoryAndActiveCycle()
        setAppContent()

        enterCockpitFromOpening()
        assertEquals(AutovexDestination.Dashboard.route, navController.currentDestination?.route)

        // Navega entre abas principais -> não reabre tela de abertura
        listOf("abastecer", "manutencao", "graficos", "vehicle_profile").forEach { route ->
            composeRule.onNodeWithTag("nav_item_$route").performClick()
            composeRule.waitForIdle()
            assertTrue(composeRule.onAllNodesWithTag("smart_opening_screen").fetchSemanticsNodes().isEmpty())
        }

        // Botão Início -> abre Cockpit diretamente sem reabrir tela de abertura
        composeRule.onNodeWithTag("nav_item_dashboard").performClick()
        composeRule.waitForIdle()
        assertEquals(AutovexDestination.Dashboard.route, navController.currentDestination?.route)
        composeRule.onNodeWithTag("dashboard_scroll_container").assertIsDisplayed()
        assertTrue(composeRule.onAllNodesWithTag("smart_opening_screen").fetchSemanticsNodes().isEmpty())

        // Fluxo secundário Financeiro -> Gráficos -> Início preserva correção e não reabre tela de abertura
        composeRule.onNodeWithTag("dashboard_scroll_container")
            .performScrollToNode(hasTestTag("btn_shortcut_financial"))
        composeRule.onNodeWithTag("btn_shortcut_financial").performClick()
        composeRule.waitForIdle()
        assertEquals(AutovexDestination.FinancialModule.route, navController.currentDestination?.route)

        composeRule.onNodeWithTag("nav_item_graficos").performClick()
        composeRule.waitForIdle()
        assertEquals(AutovexDestination.ChartsModule.route, navController.currentDestination?.route)

        composeRule.onNodeWithTag("nav_item_dashboard").performClick()
        composeRule.waitForIdle()
        assertEquals(AutovexDestination.Dashboard.route, navController.currentDestination?.route)
        composeRule.onNodeWithTag("dashboard_scroll_container").assertIsDisplayed()
        assertTrue(composeRule.onAllNodesWithTag("smart_opening_screen").fetchSemanticsNodes().isEmpty())
        assertFalse(navController.popBackStack())
    }

    @Test
    fun returningFromSecondaryScreen_andWarmSession_doNotReopenOpeningScreen_whileFreshProcessDoes() {
        seedEthanolHistoryAndActiveCycle()
        setAppContent()
        enterCockpitFromOpening()
        assertTrue(smartOpeningViewModel.hasEnteredCockpit.value)

        // Abre tela secundária Pedágios e volta via botão Voltar -> não reabre tela de abertura
        composeRule.onNodeWithTag("dashboard_scroll_container")
            .performScrollToNode(hasTestTag("btn_shortcut_tolls"))
        composeRule.onNodeWithTag("btn_shortcut_tolls").performClick()
        composeRule.waitForIdle()
        assertEquals(AutovexDestination.TollManagement.route, navController.currentDestination?.route)

        composeRule.onNodeWithTag("btn_back_tolls").performClick()
        composeRule.waitForIdle()
        assertEquals(AutovexDestination.Dashboard.route, navController.currentDestination?.route)
        assertTrue(composeRule.onAllNodesWithTag("smart_opening_screen").fetchSemanticsNodes().isEmpty())

        // Simula recriação quente de UI/configuração mantendo o mesmo ViewModelStore (retorno de segundo plano / rotação)
        recomposeKeyState += 1
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("dashboard_scroll_container").assertIsDisplayed()
        assertTrue(composeRule.onAllNodesWithTag("smart_opening_screen").fetchSemanticsNodes().isEmpty())

        // Simula recriação de processo com novo ViewModelStore / SmartOpeningViewModel
        val freshStore = ViewModelStore()
        val freshOpeningVm = ViewModelProvider(
            freshStore,
            SmartOpeningViewModel.Factory(
                vehicleRepository = vehicleRepository,
                fuelRepository = fuelRepository
            )
        )[SmartOpeningViewModel::class.java]

        assertFalse(freshOpeningVm.hasEnteredCockpit.value)
        activeOpeningViewModelState = freshOpeningVm
        composeRule.waitUntil(5000) {
            composeRule.onAllNodesWithTag("smart_opening_screen")
                .fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("smart_opening_screen").assertIsDisplayed()
        freshStore.clear()
    }

    @Test
    fun estimateCard_displaysProjectionBadgeAvgAndAccumulatedLiters_andUpdatesOnCycleFinalizationAndReturnToOpening() {
        // Semeia 4 ciclos completos de Etanol a 8.0 km/L + ciclo 5 em andamento com 20 L parciais
        runBlocking {
            vehicleRepository.updateOdometer(85_000.0)
            database.fuelDao().insertAll(
                listOf(
                    FuelEntryEntity(odometer = 80_000.0, liters = 40.0, pricePerLiter = 3.8, totalPrice = 152.0, fuelType = "Etanol", isFullTank = true, timestamp = 1_700_000_000_000L),
                    FuelEntryEntity(odometer = 80_320.0, liters = 40.0, pricePerLiter = 3.8, totalPrice = 152.0, fuelType = "Etanol", isFullTank = true, timestamp = 1_700_100_000_000L),
                    FuelEntryEntity(odometer = 80_640.0, liters = 40.0, pricePerLiter = 3.8, totalPrice = 152.0, fuelType = "Etanol", isFullTank = true, timestamp = 1_700_200_000_000L),
                    FuelEntryEntity(odometer = 80_960.0, liters = 40.0, pricePerLiter = 3.8, totalPrice = 152.0, fuelType = "Etanol", isFullTank = true, timestamp = 1_700_300_000_000L),
                    FuelEntryEntity(odometer = 81_280.0, liters = 40.0, pricePerLiter = 3.8, totalPrice = 152.0, fuelType = "Etanol", isFullTank = true, timestamp = 1_700_400_000_000L),
                    FuelEntryEntity(odometer = 81_480.0, liters = 20.0, pricePerLiter = 3.9, totalPrice = 78.0, fuelType = "Etanol", isFullTank = false, timestamp = 1_700_500_000_000L)
                )
            )
        }
        setAppContent()

        composeRule.onNodeWithTag("smart_opening_estimate_card").performScrollTo()
        composeRule.waitUntil(5000) {
            composeRule.onAllNodesWithText("85.160 km", substring = true)
                .fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("smart_opening_estimate_projection_badge")
            .assertTextContains("PROJEÇÃO")
        composeRule.onNodeWithTag("smart_opening_estimate_cycles_badge")
            .assertTextContains("4 CICLOS")
        composeRule.onNodeWithTag("smart_opening_estimate_avg")
            .assertTextContains("8,00 km/L", substring = true)
        composeRule.onNodeWithTag("smart_opening_estimate_liters")
            .assertTextContains("20,00 L", substring = true)

        // Entra no Cockpit, finaliza o ciclo 5 com 10 km/L (400 km / 40 L), abre ciclo 6 com 20 L parciais
        // Nova média: 1680 / 200 = 8.40 km/L; odômetro 86.000 -> projeção 86.000 + 20 * 8.4 = 86.168 km
        enterCockpitFromOpening()
        runBlocking {
            database.fuelDao().insertAll(
                listOf(
                    FuelEntryEntity(odometer = 81_680.0, liters = 20.0, pricePerLiter = 3.9, totalPrice = 78.0, fuelType = "Etanol", isFullTank = true, timestamp = 1_700_600_000_000L),
                    FuelEntryEntity(odometer = 85_500.0, liters = 20.0, pricePerLiter = 3.9, totalPrice = 78.0, fuelType = "Etanol", isFullTank = false, timestamp = 1_700_700_000_000L)
                )
            )
            vehicleRepository.updateOdometer(86_000.0)
        }

        // Retorna para a Tela de Abertura (nova instância de abertura) -> deve exibir projeção atualizada
        val returnedStore = ViewModelStore()
        val returnedOpeningVm = ViewModelProvider(
            returnedStore,
            SmartOpeningViewModel.Factory(
                vehicleRepository = vehicleRepository,
                fuelRepository = fuelRepository
            )
        )[SmartOpeningViewModel::class.java]
        activeOpeningViewModelState = returnedOpeningVm

        composeRule.waitUntil(5000) {
            composeRule.onAllNodesWithTag("smart_opening_estimate_card")
                .fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("smart_opening_estimate_card").performScrollTo()
        composeRule.waitUntil(5000) {
            composeRule.onAllNodesWithText("86.168 km", substring = true)
                .fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("smart_opening_estimate_cycles_badge")
            .assertTextContains("5 CICLOS")
        composeRule.onNodeWithTag("smart_opening_estimate_avg")
            .assertTextContains("8,40 km/L", substring = true)
        returnedStore.clear()
    }

    @Test
    fun scenario10_readError_showsErrorStateWithRetryAndNeverClaimsUnfinishedCycle_thenRecoversOnRetry() {
        var shouldFail = true
        val flakyFuelRepo = object : com.example.domain.repository.FuelRepository by fuelRepository {
            override fun getAllEntries(): kotlinx.coroutines.flow.Flow<List<FuelEntryEntity>> =
                kotlinx.coroutines.flow.flow {
                    if (shouldFail) {
                        throw IllegalStateException("Falha simulada na leitura do Room")
                    }
                    fuelRepository.getAllEntries().collect { emit(it) }
                }
        }

        seedEthanolHistoryAndActiveCycle()
        val errorStore = ViewModelStore()
        val errorOpeningVm = ViewModelProvider(
            errorStore,
            SmartOpeningViewModel.Factory(
                vehicleRepository = vehicleRepository,
                fuelRepository = flakyFuelRepo
            )
        )[SmartOpeningViewModel::class.java]

        setAppContent(openingVm = errorOpeningVm)

        composeRule.onNodeWithTag("smart_opening_estimate_card").performScrollTo()
        composeRule.waitUntil(5000) {
            composeRule.onAllNodesWithTag("smart_opening_estimate_error")
                .fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("smart_opening_estimate_value")
            .assertTextContains(SmartOpeningTelemetry.MSG_ESTIMATE_ERROR)
        assertTrue(
            composeRule.onAllNodesWithText("finalizar", substring = true)
                .fetchSemanticsNodes().isEmpty()
        )

        // Recupera ao clicar em "Tentar novamente"
        shouldFail = false
        composeRule.onNodeWithTag("btn_retry_opening_estimate").performClick()

        composeRule.waitUntil(5000) {
            composeRule.onAllNodesWithText("85.160 km", substring = true)
                .fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("smart_opening_estimate_value")
            .assertTextContains("85.160 km")
        errorStore.clear()
    }

    @Test
    fun efficiencySpeedometer_rendersAwaitingStateWithoutHistory_andUpdatesReactivelyOnCycleCompletion() {
        // Estado inicial sem ciclos completos -> exibe --,- km/L e AGUARDANDO MEDIÇÃO VÁLIDA
        setAppContent()

        composeRule.onNodeWithTag("smart_opening_efficiency_speedometer").performScrollTo()
        composeRule.onNodeWithTag("smart_opening_efficiency_speedometer").assertIsDisplayed()
        composeRule.onNodeWithTag("speedometer_dial_canvas").assertIsDisplayed()
        composeRule.onNodeWithTag("speedometer_efficiency_value").assertTextContains("--,-")
        composeRule.onNodeWithTag("speedometer_efficiency_unit").assertTextContains("km/L")
        composeRule.onNodeWithTag("speedometer_efficiency_status").assertTextContains("STANDBY")
        composeRule.onNodeWithTag("speedometer_efficiency_origin")
            .assertTextContains("AGUARDANDO MEDIÇÃO VÁLIDA", substring = true)

        // Semeia ciclos de Etanol a 8,0 km/L (fechamento em 80.960 km) com parcial em 81.160 km e odômetro 81.200 km -> REFERÊNCIA ATIVA
        runBlocking {
            vehicleRepository.updateOdometer(81_200.0)
            database.fuelDao().insertAll(
                listOf(
                    FuelEntryEntity(odometer = 80_000.0, liters = 40.0, pricePerLiter = 3.8, totalPrice = 152.0, fuelType = "Etanol", isFullTank = true, timestamp = 1_700_000_000_000L),
                    FuelEntryEntity(odometer = 80_320.0, liters = 40.0, pricePerLiter = 3.8, totalPrice = 152.0, fuelType = "Etanol", isFullTank = true, timestamp = 1_700_100_000_000L),
                    FuelEntryEntity(odometer = 80_640.0, liters = 40.0, pricePerLiter = 3.8, totalPrice = 152.0, fuelType = "Etanol", isFullTank = true, timestamp = 1_700_200_000_000L),
                    FuelEntryEntity(odometer = 80_960.0, liters = 40.0, pricePerLiter = 3.8, totalPrice = 152.0, fuelType = "Etanol", isFullTank = true, timestamp = 1_700_300_000_000L),
                    FuelEntryEntity(odometer = 81_160.0, liters = 20.0, pricePerLiter = 3.9, totalPrice = 78.0, fuelType = "Etanol", isFullTank = false, timestamp = 1_700_400_000_000L)
                )
            )
        }
        composeRule.waitUntil(5000) {
            composeRule.onAllNodesWithText("8,0", substring = false)
                .fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("speedometer_efficiency_value").assertTextContains("8,0")
        composeRule.onNodeWithTag("speedometer_efficiency_unit").assertTextContains("km/L")
        composeRule.onNodeWithTag("speedometer_efficiency_status").assertTextContains("REFERÊNCIA ATIVA")
        composeRule.onNodeWithTag("speedometer_efficiency_origin")
            .assertTextContains("Ciclo atual em andamento", substring = true)

        // Fecha ciclo #4 em 81.360 km (400 km / (20 L parcial + 20 L full = 40 L) = 10,0 km/L!) -> MEDIÇÃO VÁLIDA
        runBlocking {
            vehicleRepository.updateOdometer(81_360.0)
            database.fuelDao().insert(
                FuelEntryEntity(
                    odometer = 81_360.0,
                    liters = 20.0,
                    pricePerLiter = 3.9,
                    totalPrice = 78.0,
                    fuelType = "Etanol",
                    isFullTank = true,
                    timestamp = 1_700_500_000_000L
                )
            )
        }
        composeRule.waitUntil(5000) {
            composeRule.onAllNodesWithText("10,0", substring = false)
                .fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("speedometer_efficiency_value").assertTextContains("10,0")
        composeRule.onNodeWithTag("speedometer_efficiency_status").assertTextContains("MEDIÇÃO VÁLIDA")
        composeRule.onNodeWithTag("speedometer_efficiency_origin")
            .assertTextContains("Ciclo #4 concluído", substring = true)
    }
}
