package com.example.navigation

import android.app.Application
import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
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
class AutovexNavHostNavigationTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var database: AutovexDatabase
    private lateinit var preferencesManager: PreferencesManager
    private lateinit var viewModelStore: ViewModelStore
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
    private lateinit var navController: NavHostController

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, AutovexDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        preferencesManager = PreferencesManager(context)
        viewModelStore = ViewModelStore()

        val vehicleRepository = VehicleRepositoryImpl(database, preferencesManager)
        val fuelRepository = FuelRepositoryImpl(database)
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
    }

    @After
    fun tearDown() {
        viewModelStore.clear()
        database.close()
    }

    private fun setAppContent() {
        composeRule.setContent {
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
                    navController = navController
                )
            }
        }
        composeRule.waitUntil(5000) {
            composeRule.onAllNodesWithTag("dashboard_scroll_container")
                .fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.waitForIdle()
    }

    private fun clickCockpitShortcut(tag: String) {
        composeRule.onNodeWithTag("dashboard_scroll_container")
            .performScrollToNode(hasTestTag(tag))
        composeRule.onNodeWithTag(tag).performClick()
        composeRule.waitForIdle()
    }

    private fun clickBottomNav(route: String) {
        composeRule.onNodeWithTag("nav_item_$route").performClick()
        composeRule.waitForIdle()
    }

    private fun currentRoute(): String? = navController.currentDestination?.route

    private fun backStackRoutes(): List<String> =
        navController.currentBackStack.value.mapNotNull { it.destination.route }

    @Test
    fun financeiro_thenGraficos_thenInicio_opensCockpit() {
        setAppContent()
        assertEquals(AutovexDestination.Dashboard.route, currentRoute())

        clickCockpitShortcut("btn_shortcut_financial")
        assertEquals(AutovexDestination.FinancialModule.route, currentRoute())

        clickBottomNav("graficos")
        assertEquals(AutovexDestination.ChartsModule.route, currentRoute())

        clickBottomNav("dashboard")
        assertEquals(
            "Expected Cockpit after Financeiro -> Gráficos -> Início, stack=${backStackRoutes()}",
            AutovexDestination.Dashboard.route,
            currentRoute()
        )
        composeRule.onNodeWithTag("dashboard_scroll_container").assertIsDisplayed()
        assertEquals(
            listOf(AutovexDestination.Dashboard.route),
            backStackRoutes().filter { it != navController.graph.route }
        )
    }

    @Test
    fun diagnostico_thenAbastecimento_thenInicio_opensCockpit() {
        setAppContent()

        clickCockpitShortcut("btn_shortcut_intelligence")
        assertEquals(AutovexDestination.IntelligenceModule.route, currentRoute())

        clickBottomNav("abastecer")
        assertEquals(AutovexDestination.FuelModule.route, currentRoute()?.substringBefore("?"))

        clickBottomNav("dashboard")
        assertEquals(
            "Expected Cockpit after Diagnóstico -> Abastecimento -> Início, stack=${backStackRoutes()}",
            AutovexDestination.Dashboard.route,
            currentRoute()
        )
        composeRule.onNodeWithTag("dashboard_scroll_container").assertIsDisplayed()
    }

    @Test
    fun alerts_thenManutencao_thenInicio_opensCockpit() {
        setAppContent()

        clickCockpitShortcut("btn_shortcut_alerts")
        assertEquals(AutovexDestination.AlertsCenter.route, currentRoute())

        clickBottomNav("manutencao")
        assertEquals(AutovexDestination.MaintenanceModule.route, currentRoute())

        clickBottomNav("dashboard")
        assertEquals(
            "Expected Cockpit after Alertas -> Manutenção -> Início, stack=${backStackRoutes()}",
            AutovexDestination.Dashboard.route,
            currentRoute()
        )
        composeRule.onNodeWithTag("dashboard_scroll_container").assertIsDisplayed()
    }

    @Test
    fun desempenho_thenVeiculo_thenInicio_opensCockpit() {
        setAppContent()

        clickCockpitShortcut("btn_shortcut_performance")
        assertEquals(AutovexDestination.PerformanceModule.route, currentRoute())

        clickBottomNav("vehicle_profile")
        assertEquals(AutovexDestination.VehicleProfile.route, currentRoute())

        clickBottomNav("dashboard")
        assertEquals(
            "Expected Cockpit after Desempenho -> Veículo -> Início, stack=${backStackRoutes()}",
            AutovexDestination.Dashboard.route,
            currentRoute()
        )
        composeRule.onNodeWithTag("dashboard_scroll_container").assertIsDisplayed()
    }

    @Test
    fun cockpitShortcutTolls_opensTollManagement_andBackReturnsToCockpit() {
        setAppContent()

        clickCockpitShortcut("btn_shortcut_tolls")
        assertEquals(AutovexDestination.TollManagement.route, currentRoute())
        composeRule.onNodeWithTag("toll_management_screen").assertIsDisplayed()

        composeRule.onNodeWithTag("btn_back_tolls").performClick()
        composeRule.waitForIdle()
        assertEquals(AutovexDestination.Dashboard.route, currentRoute())
        composeRule.onNodeWithTag("dashboard_scroll_container").assertIsDisplayed()
    }

    @Test
    fun financialTollsTab_opensTollManagement_thenGraficosThenInicio_opensCockpit() {
        setAppContent()

        clickCockpitShortcut("btn_shortcut_financial")
        assertEquals(AutovexDestination.FinancialModule.route, currentRoute())

        composeRule.onNodeWithTag("tab_financial_tolls").performClick()
        composeRule.waitUntil(5000) {
            composeRule.onAllNodesWithTag("btn_open_tolls_from_financial").fetchSemanticsNodes().isNotEmpty()
        }

        composeRule.onNodeWithTag("btn_open_tolls_from_financial").performClick()
        composeRule.waitForIdle()
        assertEquals(AutovexDestination.TollManagement.route, currentRoute())
        composeRule.onNodeWithTag("toll_management_screen").assertIsDisplayed()

        clickBottomNav("graficos")
        assertEquals(AutovexDestination.ChartsModule.route, currentRoute())

        clickBottomNav("dashboard")
        assertEquals(AutovexDestination.Dashboard.route, currentRoute())
        composeRule.onNodeWithTag("dashboard_scroll_container").assertIsDisplayed()
        assertFalse(navController.popBackStack())
    }
}
