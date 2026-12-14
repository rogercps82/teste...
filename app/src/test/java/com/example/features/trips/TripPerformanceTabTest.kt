package com.example.features.trips

import android.app.Application
import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.datastore.PreferencesManager
import com.example.data.repository.FuelRepositoryImpl
import com.example.data.repository.RevenueRepositoryImpl
import com.example.data.repository.TollRepositoryImpl
import com.example.data.repository.TripRepositoryImpl
import com.example.data.repository.VehicleRepositoryImpl
import com.example.database.AutovexDatabase
import com.example.database.entity.FuelEntryEntity
import com.example.ui.theme.AutovexTheme
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, qualifiers = "w412dp-h915dp")
class TripPerformanceTabTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var database: AutovexDatabase
    private lateinit var preferencesManager: PreferencesManager
    private lateinit var viewModelStore: ViewModelStore
    private lateinit var coordinator: TripOperationalCoordinator
    private lateinit var tripRepository: TripRepositoryImpl
    private lateinit var vehicleRepository: VehicleRepositoryImpl
    private lateinit var fuelRepository: FuelRepositoryImpl
    private lateinit var tollRepository: TollRepositoryImpl
    private lateinit var revenueRepository: RevenueRepositoryImpl

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, AutovexDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        preferencesManager = PreferencesManager(context)
        viewModelStore = ViewModelStore()
        coordinator = TripOperationalCoordinator()

        vehicleRepository = VehicleRepositoryImpl(database, preferencesManager)
        fuelRepository = FuelRepositoryImpl(database)
        tripRepository = TripRepositoryImpl(database)
        tollRepository = TollRepositoryImpl(context, database)
        revenueRepository = RevenueRepositoryImpl(database)

        runBlocking {
            vehicleRepository.ensureDefaultVehicleCreated()
            vehicleRepository.updateOdometer(15_040.0)
        }
    }

    @After
    fun tearDown() {
        viewModelStore.clear()
        database.close()
    }

    private fun createTripVm(): TripViewModel {
        return ViewModelProvider(
            viewModelStore,
            TripViewModel.Factory(
                tripRepository = tripRepository,
                vehicleRepository = vehicleRepository,
                preferencesManager = preferencesManager,
                tollRepository = tollRepository,
                revenueRepository = revenueRepository,
                fuelRepository = fuelRepository,
                operationalCoordinator = coordinator
            )
        )[TripViewModel::class.java]
    }

    private fun setTripScreenContent(tripVm: TripViewModel) {
        composeRule.setContent {
            AutovexTheme(motionEnabledOverride = false) {
                val uiState = tripVm.uiState.collectAsStateWithLifecycle().value
                TripManagementScreen(
                    uiState = uiState,
                    onSelectTab = { tripVm.selectTab(it) },
                    onSelectReportCategory = { tripVm.selectReportCategory(it) },
                    onStartTrip = { o, d, odo, p, r, ir, n -> tripVm.startTrip(o, d, odo, p, r, ir, n) },
                    onRequestFinishTrip = { tripVm.requestFinishTrip(it) },
                    onDismissFinishTrip = { tripVm.dismissConfirmLastTrip() },
                    onFinishTripWithDayCheck = { id, odo, c -> tripVm.finishActiveTrip(id, odo, c) },
                    onBeginEditingTrip = { tripVm.beginEditingTrip(it) },
                    onCancelEditingTrip = { tripVm.cancelEditingTrip() },
                    onUpdateTrip = { tripVm.updateTrip(it) },
                    onSetHomeAddress = { tripVm.setHomeAddress(it) },
                    onMarkDayClosed = { tripVm.markTodayClosed() },
                    onUnmarkDayClosed = { tripVm.unmarkTodayClosed() },
                    onSetShowDayClosedSummary = { tripVm.setShowDayClosedSummary(it) },
                    onDeleteTrip = { tripVm.deleteTrip(it) },
                    onNavigateBack = {}
                )
            }
        }
    }

    @Test
    fun tripPerformanceTab_appearsWithExistingTabsAndGuidesWhenNoTripActive() {
        val tripVm = createTripVm()
        setTripScreenContent(tripVm)

        composeRule.waitUntil(5000) {
            composeRule.onAllNodesWithTag("trip_module_tabs_bar").fetchSemanticsNodes().isNotEmpty()
        }

        // Mantém PAINEL como padrão e preserva todas as abas existentes + nova TRIP PERFORMANCE
        assertEquals(TripModuleTab.PAINEL, tripVm.uiState.value.selectedTab)
        listOf(
            "tab_trips_painel",
            "tab_trips_performance",
            "tab_trips_deslocamentos",
            "tab_trips_relatorios",
            "tab_trips_reembolsos",
            "tab_trips_graficos"
        ).forEach { tag ->
            assertTrue("Missing tab $tag", composeRule.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty())
        }

        // Ao selecionar TRIP PERFORMANCE sem viagem ativa, exibe orientação clara e NÃO possui botões próprios de iniciar/finalizar
        composeRule.onNodeWithTag("tab_trips_performance").performClick()
        composeRule.waitUntil(5000) {
            composeRule.onAllNodesWithTag("panel_trip_performance_no_active_trip").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("panel_trip_performance_no_active_trip").assertIsDisplayed()
        assertTrue(composeRule.onAllNodesWithTag("btn_trip_performance_start_trip").fetchSemanticsNodes().isEmpty())
        assertTrue(composeRule.onAllNodesWithTag("btn_trip_performance_go_painel").fetchSemanticsNodes().isEmpty())
        assertTrue(composeRule.onAllNodesWithTag("btn_trip_performance_finish").fetchSemanticsNodes().isEmpty())

        // Pré-visualização opcional do cluster sem criar viagem fictícia
        composeRule.onNodeWithTag("btn_trip_performance_preview_cluster").performClick()
        composeRule.waitUntil(5000) {
            composeRule.onAllNodesWithTag("trip_performance_digital_cluster").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("trip_performance_digital_cluster").assertIsDisplayed()
        composeRule.onNodeWithTag("cluster_digital_speed_value").assertTextContains("96")
        assertTrue(runBlocking { database.tripDao().getAllListSync().isEmpty() })
    }

    @Test
    fun tripPerformanceTab_tracksRealActiveTripWithoutInventedSensors_andSupportsDemoModeToggle() {
        val startTs = System.currentTimeMillis() - 3_600_000L // 1h atrás
        runBlocking {
            fuelRepository.addFuelEntry(
                FuelEntryEntity(
                    timestamp = startTs - 7_200_000L,
                    odometer = 231_500.0,
                    liters = 40.0,
                    pricePerLiter = 5.89,
                    totalPrice = 235.60,
                    fuelType = "GASOLINA",
                    isFullTank = true,
                    gasStation = "Posto 1"
                )
            )
            fuelRepository.addFuelEntry(
                FuelEntryEntity(
                    timestamp = startTs - 1_800_000L,
                    odometer = 231_980.0,
                    liters = 40.0,
                    pricePerLiter = 5.89,
                    totalPrice = 235.60,
                    fuelType = "GASOLINA",
                    isFullTank = true,
                    gasStation = "Posto 2"
                )
            )
            vehicleRepository.updateOdometer(232_020.0)
            preferencesManager.saveBarAutonomyLastSelection(5, "GASOLINA")
            tripRepository.startTrip("Garagem Base", "Cliente Beta", 231_980.0, "TRABALHO", 1.15, "", startTs)
        }

        val tripVm = createTripVm()
        setTripScreenContent(tripVm)

        composeRule.waitUntil(5000) {
            composeRule.onAllNodesWithTag("tab_trips_performance").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("tab_trips_performance").performClick()

        composeRule.waitUntil(5000) {
            composeRule.onAllNodesWithTag("trip_performance_digital_cluster").fetchSemanticsNodes().isNotEmpty()
        }

        // Confirma uso dos dados reais do AUTOVEX e ausência de valores fictícios de OBD/GPS
        composeRule.onNodeWithTag("trip_performance_active_route").assertTextContains("Garagem Base ➔ Cliente Beta")
        composeRule.onNodeWithTag("cluster_metric_distance").assertTextContains("40,0 km")
        composeRule.onNodeWithTag("cluster_metric_odometer").assertTextContains("232.020,0 km")
        composeRule.onNodeWithTag("cluster_metric_tripmeter").assertTextContains("40,0 km")
        composeRule.onNodeWithTag("cluster_metric_consumption").assertTextContains("12,0")
        composeRule.onNodeWithTag("cluster_digital_speed_value").assertTextContains("--")
        composeRule.onNodeWithTag("cluster_gear_value").assertDoesNotExist()
        composeRule.onNodeWithTag("cluster_battery_voltage").assertTextContains("-- V")

        // Alterna para Modo Demonstração (base Sandero 1.0) para validar controles visuais do cluster
        composeRule.onNodeWithTag("chip_performance_demo_mode").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("cluster_digital_speed_value").assertTextContains("96")
        composeRule.onNodeWithTag("cluster_gear_value").assertDoesNotExist()
        composeRule.onNodeWithTag("cluster_coolant_temp_value").assertTextContains("86")
        composeRule.onNodeWithTag("cluster_instant_consumption_value").assertTextContains("16,9")
        composeRule.onNodeWithTag("cluster_fuel_liters_caption").assertTextContains("31,3 L", substring = true)
        composeRule.onNodeWithTag("cluster_battery_voltage").assertTextContains("14,2 V")
        composeRule.onNodeWithTag("slider_demo_rpm").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("slider_demo_instant_consumption").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("slider_demo_fuel").performScrollTo().assertIsDisplayed()

        // Retorna ao Modo Real e valida que continua refletindo exatamente o deslocamento real
        composeRule.onNodeWithTag("chip_performance_real_mode").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("cluster_digital_speed_value").assertTextContains("--")
        composeRule.onNodeWithTag("cluster_instant_consumption_value").assertTextContains("--")
        composeRule.onNodeWithTag("cluster_metric_distance").assertTextContains("40,0 km")
    }

    @Test
    fun startingTripFromExistingFlow_syncsDirectlyIntoTripPerformanceWithoutCreatingSecondTrip() {
        val tripVm = createTripVm()
        setTripScreenContent(tripVm)

        composeRule.waitUntil(5000) {
            composeRule.onAllNodesWithTag("btn_start_new_trip").fetchSemanticsNodes().isNotEmpty()
        }

        // Inicia deslocamento pelo botão padrão existente (+ NOVO)
        composeRule.onNodeWithTag("btn_start_new_trip").performClick()
        composeRule.waitUntil(5000) {
            composeRule.onAllNodesWithTag("input_start_destination").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNode(
            hasSetTextAction() and hasAnyAncestor(hasTestTag("input_start_destination"))
        ).performTextReplacement("Cliente Gama")
        composeRule.onNodeWithTag("btn_confirm_start_trip").performClick()
        composeRule.waitForIdle()

        composeRule.waitUntil(5000) {
            runBlocking { tripRepository.getActiveTripSync() != null }
        }

        // Abre a subaba TRIP PERFORMANCE e verifica sincronia direta com a mesma viagem única
        composeRule.onNodeWithTag("tab_trips_performance").performClick()
        composeRule.waitUntil(5000) {
            composeRule.onAllNodesWithTag("trip_performance_active_route").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("trip_performance_active_route").assertTextContains("Cliente Gama", substring = true)
        val allTrips = runBlocking { database.tripDao().getAllListSync() }
        assertEquals(1, allTrips.size)
        assertEquals("Cliente Gama", allTrips.first().destination)
    }

    @Test
    fun sandero10Physics_dynamicGradientBandsAndFuelMath_followExactThresholds() {
        // Temperatura: até 50 azul | 51 a 90 verde | acima de 90 vermelho
        assertEquals(CoolantTempBand.COLD_BLUE, Sandero10TelemetryPhysics.classifyCoolantTemp(25))
        assertEquals(CoolantTempBand.COLD_BLUE, Sandero10TelemetryPhysics.classifyCoolantTemp(50))
        assertEquals(CoolantTempBand.NORMAL_GREEN, Sandero10TelemetryPhysics.classifyCoolantTemp(51))
        assertEquals(CoolantTempBand.NORMAL_GREEN, Sandero10TelemetryPhysics.classifyCoolantTemp(90))
        assertEquals(CoolantTempBand.HOT_RED, Sandero10TelemetryPhysics.classifyCoolantTemp(91))
        assertEquals(CoolantTempBand.HOT_RED, Sandero10TelemetryPhysics.classifyCoolantTemp(110))

        assertTrue(Sandero10TelemetryPhysics.resolveCoolantTempGradient(45).colors.size >= 2)
        assertTrue(Sandero10TelemetryPhysics.resolveCoolantTempGradient(86).colors.size >= 2)
        assertTrue(Sandero10TelemetryPhysics.resolveCoolantTempGradient(98).colors.size >= 2)

        // Combustível Sandero 1.0 (tanque 50 L) e faixas em degradê
        assertEquals(25.0, Sandero10TelemetryPhysics.calculateFuelLitersFrom8Blocks(4, 50.0), 0.01)
        assertEquals(325.0, Sandero10TelemetryPhysics.calculateSanderoAutonomyKm(25.0, 13.0), 0.01)
        assertEquals(FuelLevelBand.RESERVE_RED, Sandero10TelemetryPhysics.classifyFuelLevel(2))
        assertEquals(FuelLevelBand.MEDIUM_AMBER, Sandero10TelemetryPhysics.classifyFuelLevel(4))
        assertEquals(FuelLevelBand.FULL_GREEN, Sandero10TelemetryPhysics.classifyFuelLevel(5))

        // Consumo instantâneo Sandero 1.0
        val ecoCruise = Sandero10TelemetryPhysics.estimateInstantConsumptionKmL(rpm = 2600f, speedKmh = 85, gear = 5)
        assertTrue("Eco cruise expected > 14.5 km/L but was $ecoCruise", ecoCruise > 14.5)
        assertEquals(InstantConsumptionBand.ECO_CYAN, Sandero10TelemetryPhysics.classifyInstantConsumption(ecoCruise))

        val heavyLoad = Sandero10TelemetryPhysics.estimateInstantConsumptionKmL(rpm = 6500f, speedKmh = 45, gear = 1)
        assertTrue("Heavy load expected <= 7.0 km/L but was $heavyLoad", heavyLoad <= 7.0)
        assertEquals(InstantConsumptionBand.HIGH_RED, Sandero10TelemetryPhysics.classifyInstantConsumption(heavyLoad))
    }

    @Test
    fun tripPerformance_finishButtonOpensSummaryScreenWithChartsAndTelemetry() {
        val startTs = System.currentTimeMillis() - 1_800_000L // 30 min atrás
        runBlocking {
            vehicleRepository.updateOdometer(15_040.0)
            tripRepository.startTrip("Garagem Central", "Cliente Delta", 15_040.0, "TRABALHO", 1.20, "Visita técnica", startTs)
        }

        val recorder = TripPerformanceTelemetryRecorder(minSampleIntervalMs = 0L)
        val activeTrip = runBlocking { tripRepository.getActiveTripSync()!! }
        val baseSnap = com.example.features.obd.ObdLiveSnapshot(
            connectionState = com.example.features.obd.ObdConnectionState.CONNECTED,
            rpm = 2400f,
            vehicleSpeedKmh = 60,
            engineLoadPct = 32.0,
            coolantTempC = 86,
            instantConsumptionKmL = 14.2
        )
        recorder.recordObservation(activeTrip, com.example.features.trips.gps.TripGpsLiveSnapshot(), baseSnap, startTs + 10_000L)
        recorder.recordObservation(
            activeTrip,
            com.example.features.trips.gps.TripGpsLiveSnapshot(),
            baseSnap.copy(rpm = 3600f, vehicleSpeedKmh = 94, engineLoadPct = 78.0, coolantTempC = 90, instantConsumptionKmL = 11.4),
            startTs + 20_000L
        )
        recorder.recordObservation(
            activeTrip,
            com.example.features.trips.gps.TripGpsLiveSnapshot(),
            baseSnap.copy(rpm = 850f, vehicleSpeedKmh = 0, engineLoadPct = 18.0, coolantTempC = 89, instantConsumptionKmL = null),
            startTs + 30_000L
        )

        val tripVm = ViewModelProvider(
            viewModelStore,
            TripViewModel.Factory(
                tripRepository = tripRepository,
                vehicleRepository = vehicleRepository,
                preferencesManager = preferencesManager,
                tollRepository = tollRepository,
                revenueRepository = revenueRepository,
                fuelRepository = fuelRepository,
                operationalCoordinator = coordinator,
                telemetryRecorder = recorder
            )
        )[TripViewModel::class.java]

        val showSummaryScreenState = androidx.compose.runtime.mutableStateOf(false)
        composeRule.setContent {
            AutovexTheme(motionEnabledOverride = false) {
                val uiState = tripVm.uiState.collectAsStateWithLifecycle().value
                if (showSummaryScreenState.value) {
                    TripPerformanceSummaryScreen(
                        summary = uiState.completedTripSummary,
                        onClose = { showSummaryScreenState.value = false }
                    )
                } else {
                    TripManagementScreen(
                        uiState = uiState,
                        onSelectTab = { tripVm.selectTab(it) },
                        onSelectReportCategory = { tripVm.selectReportCategory(it) },
                        onStartTrip = { o, d, odo, p, r, ir, n -> tripVm.startTrip(o, d, odo, p, r, ir, n) },
                        onRequestFinishTrip = { tripVm.requestFinishTrip(it) },
                        onRequestFinishTripFromPerformance = { tripVm.requestFinishTripFromPerformance(it) },
                        onDismissFinishTrip = { tripVm.dismissConfirmLastTrip() },
                        onFinishTripWithDayCheck = { id, odo, c -> tripVm.finishActiveTrip(id, odo, c) },
                        onBeginEditingTrip = { tripVm.beginEditingTrip(it) },
                        onCancelEditingTrip = { tripVm.cancelEditingTrip() },
                        onUpdateTrip = { tripVm.updateTrip(it) },
                        onSetHomeAddress = { tripVm.setHomeAddress(it) },
                        onMarkDayClosed = { tripVm.markTodayClosed() },
                        onUnmarkDayClosed = { tripVm.unmarkTodayClosed() },
                        onSetShowDayClosedSummary = { tripVm.setShowDayClosedSummary(it) },
                        onDeleteTrip = { tripVm.deleteTrip(it) },
                        onConsumePendingTripSummary = { tripVm.consumePendingTripSummaryNavigation() },
                        onOpenTripSummary = { showSummaryScreenState.value = true },
                        onNavigateBack = {}
                    )
                }
            }
        }

        // Abre aba TRIP PERFORMANCE e verifica gráficos + botão de finalizar deslocamento
        composeRule.waitUntil(5000) {
            composeRule.onAllNodesWithTag("tab_trips_performance").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("tab_trips_performance").performClick()
        composeRule.waitUntil(5000) {
            composeRule.onAllNodesWithTag("btn_trip_performance_finish_trip").fetchSemanticsNodes().isNotEmpty()
        }

        assertTrue(composeRule.onAllNodesWithTag("section_trip_performance_charts").fetchSemanticsNodes().isNotEmpty())
        assertTrue(composeRule.onAllNodesWithTag("card_perf_chart_general").fetchSemanticsNodes().isNotEmpty())
        assertTrue(composeRule.onAllNodesWithTag("card_perf_chart_speed").fetchSemanticsNodes().isNotEmpty())
        assertTrue(composeRule.onAllNodesWithTag("card_perf_chart_engine_load").fetchSemanticsNodes().isNotEmpty())
        assertTrue(composeRule.onAllNodesWithTag("card_perf_chart_time").fetchSemanticsNodes().isNotEmpty())

        // Finaliza o deslocamento dentro do Trip Performance
        composeRule.onNodeWithTag("btn_trip_performance_finish_trip").performClick()
        composeRule.waitUntil(5000) {
            composeRule.onAllNodesWithTag("input_finish_end_odometer").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNode(
            hasSetTextAction() and hasAnyAncestor(hasTestTag("input_finish_end_odometer"))
        ).performTextReplacement("15065")
        composeRule.onNodeWithTag("btn_confirm_finish_trip").performClick()

        // Deve abrir automaticamente a tela de Resumo da Viagem com todos os indicadores
        composeRule.waitUntil(5000) {
            composeRule.onAllNodesWithTag("screen_trip_performance_summary").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("summary_trip_route").assertTextContains("Garagem Central ➔ Cliente Delta")
        composeRule.onNodeWithTag("summary_kpi_distance").assertTextContains("25,0 km")
        composeRule.onNodeWithTag("summary_kpi_max_speed").assertTextContains("94 km/h")
        composeRule.onNodeWithTag("summary_kpi_reimbursement").assertTextContains("30,00", substring = true)

        val summary = tripVm.uiState.value.completedTripSummary!!
        assertEquals(2, summary.engineLoadChangesCount)
        assertTrue(summary.scoreBreakdown.overallScore != null)
        assertTrue(runBlocking { tripRepository.getActiveTripSync() == null })
    }
    @Test
    fun calculateFuelLitersFrom8Blocks_defaultsToSandero45LiterTank() {
        assertEquals(22.5, Sandero10TelemetryPhysics.calculateFuelLitersFrom8Blocks(4), 0.001)
        assertEquals(45.0, Sandero10TelemetryPhysics.calculateFuelLitersFrom8Blocks(8), 0.001)
    }

}
