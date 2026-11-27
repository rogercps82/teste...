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
import com.example.database.entity.TripEntryEntity
import com.example.features.opening.SmartOpeningScreen
import com.example.features.opening.SmartOpeningViewModel
import com.example.ui.theme.AutovexTheme
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, qualifiers = "w412dp-h915dp")
class TripModuleAndOpeningUiTest {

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
            vehicleRepository.updateOdometer(15_000.0)
        }
    }

    @After
    fun tearDown() {
        viewModelStore.clear()
        database.close()
    }

    @Test
    fun smartOpeningScreen_displaysActiveTelemetryCardWithoutFabricatedElevation_andFinishesWithEndTimestamp() {
        val startTs = System.currentTimeMillis() - 3_600_000L

        runBlocking {
            tripRepository.startTrip("Garagem Base", "Cliente Alpha", 14_960.0, "TRABALHO", 1.15, "", startTs)
        }

        val openingVm = ViewModelProvider(
            viewModelStore,
            SmartOpeningViewModel.Factory(
                vehicleRepository = vehicleRepository,
                fuelRepository = fuelRepository,
                tripRepository = tripRepository,
                preferencesManager = preferencesManager,
                operationalCoordinator = coordinator
            )
        )[SmartOpeningViewModel::class.java]

        composeRule.setContent {
            AutovexTheme(motionEnabledOverride = false) {
                val uiState = openingVm.uiState.collectAsStateWithLifecycle().value
                SmartOpeningScreen(
                    uiState = uiState,
                    onEnterCockpit = {},
                    onRequestFinishTrip = { openingVm.requestFinishTrip(it) },
                    onConfirmFinishTrip = { id, odo, close -> openingVm.confirmFinishTrip(id, odo, close) },
                    onDismissFinishTrip = { openingVm.dismissFinishTripDialog() }
                )
            }
        }

        composeRule.waitUntil(5000) {
            composeRule.onAllNodesWithTag("card_active_trip_telemetry").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("card_active_trip_telemetry").assertIsDisplayed()
        composeRule.onNodeWithTag("metric_telemetry_distance").assertTextContains("40,0 km")
        composeRule.onNodeWithTag("metric_telemetry_elevation").assertTextContains("—")

        // Click finish -> open FinishTripDialog -> fill endOdometer -> confirm -> verifies endTimestamp recorded
        composeRule.onNodeWithTag("btn_finish_active_trip_telemetry").performClick()
        composeRule.waitUntil(5000) {
            composeRule.onAllNodesWithTag("input_finish_end_odometer").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNode(
            hasSetTextAction() and hasAnyAncestor(hasTestTag("input_finish_end_odometer"))
        ).performTextReplacement("15045")
        composeRule.onNodeWithTag("btn_confirm_finish_trip").performClick()
        composeRule.waitForIdle()

        composeRule.waitUntil(5000) {
            runBlocking { tripRepository.getActiveTripSync() == null }
        }
        val persisted = runBlocking { database.tripDao().getAllListSync().first() }
        assertNotNull("endTimestamp must be recorded automatically on finish", persisted.endTimestamp)
        assertEquals(15045.0, persisted.endOdometer!!, 0.001)
        composeRule.waitForIdle()
        assertTrue(composeRule.onAllNodesWithTag("card_active_trip_telemetry").fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun tripOperationalCoordinator_enforcesMutuallyExclusiveStatesOnSmartOpeningScreen() {
        val sampleTrip = TripEntryEntity(
            id = 7L,
            startTimestamp = 1_700_000_000_000L,
            endTimestamp = null,
            origin = "Base",
            destination = "Destino",
            startOdometer = 1000.0,
            endOdometer = null,
            purpose = "TRABALHO"
        )
        val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

        val editing = TripOperationalCoordinator.resolveSnapshot(
            trips = listOf(sampleTrip),
            activeTrip = sampleTrip,
            closedDays = setOf(today),
            editingTripId = 7L,
            pendingFinalizationTripId = 7L
        )
        assertEquals(TripOperationalStatus.EDITING, editing.status)

        val pendingFin = TripOperationalCoordinator.resolveSnapshot(
            trips = listOf(sampleTrip),
            activeTrip = sampleTrip,
            closedDays = setOf(today),
            editingTripId = null,
            pendingFinalizationTripId = 7L
        )
        assertEquals(TripOperationalStatus.PENDING_FINALIZATION, pendingFin.status)

        val inProgress = TripOperationalCoordinator.resolveSnapshot(
            trips = listOf(sampleTrip),
            activeTrip = sampleTrip,
            closedDays = setOf(today),
            editingTripId = null,
            pendingFinalizationTripId = null,
            nowMillis = 1_700_000_000_000L + 86400_000L * 2 // Force different calendar day than sampleTrip startTimestamp
        )
        assertEquals(TripOperationalStatus.PENDING_FINALIZATION, inProgress.status)

        val dayClosed = TripOperationalCoordinator.resolveSnapshot(
            trips = listOf(sampleTrip.copy(endTimestamp = 1_700_001_000_000L, endOdometer = 1050.0)),
            activeTrip = null,
            closedDays = setOf(today),
            editingTripId = null,
            pendingFinalizationTripId = null
        )
        assertEquals(TripOperationalStatus.DAY_CLOSED, dayClosed.status)
    }

    @Test
    fun tripManagementScreen_rendersAllFiveTabsAndSwitchesBetweenReportsReimbursementsAndCharts() {
        val start = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 9)
            set(Calendar.MINUTE, 0)
        }.timeInMillis
        runBlocking {
            val id = tripRepository.startTrip("Campinas", "São Paulo", 14_900.0, "TRABALHO", 1.25, "", start).getOrThrow()
            tripRepository.finishTrip(id, 15_000.0, start + 3_600_000L).getOrThrow()
        }

        val tripVm = ViewModelProvider(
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

        composeRule.setContent {
            AutovexTheme {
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
                    onSearchQueryChange = { tripVm.setSearchQuery(it) },
                    onSelectPeriodFilter = { tripVm.setPeriodFilter(it) },
                    onSelectPurposeFilter = { tripVm.setPurposeFilter(it) },
                    onSelectFinancialStatusFilter = { tripVm.setFinancialStatusFilter(it) },
                    onSelectTollFilter = { tripVm.setTollFilter(it) },
                    onClearFilters = { tripVm.clearAllFilters() },
                    onRecordReimbursementPayment = { revId, amt, notes -> tripVm.recordReimbursementPayment(revId, amt, notes) },
                    onDeleteReimbursementPayment = { tripVm.deleteReimbursementPayment(it) },
                    onAssignTollToTrip = { tId, trId -> tripVm.assignTollToTrip(tId, trId) },
                    onReassociateTolls = { tripVm.reassociateTollsRetroactively() },
                    onSelectChartBar = { tripVm.selectChartBarForDetail(it) },
                    onGeneratePdf = { tripVm.generatePdf(context, it) },
                    onSavePdfToUri = { pdf, uri -> tripVm.savePdfToUri(context, pdf.file, uri) },
                    onDismissGeneratedPdf = { tripVm.dismissGeneratedPdfPreview() },
                    onClearMessages = { tripVm.clearMessages() },
                    onNavigateBack = {}
                )
            }
        }

        composeRule.waitUntil(5000) {
            composeRule.onAllNodesWithTag("trip_module_tabs_bar").fetchSemanticsNodes().isNotEmpty()
        }

        // Verify all 5 tabs exist
        listOf(
            "tab_trips_painel",
            "tab_trips_deslocamentos",
            "tab_trips_relatorios",
            "tab_trips_reembolsos",
            "tab_trips_graficos"
        ).forEach { tag ->
            assertTrue("Missing tab $tag", composeRule.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty())
        }

        // Navigate to RELATÓRIOS -> shows report panel & 6 PDF export options
        composeRule.onNodeWithTag("tab_trips_relatorios").performClick()
        composeRule.waitUntil(5000) {
            composeRule.onAllNodesWithTag("section_trip_reports").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("panel_report_general").assertIsDisplayed()

        // Navigate to REEMBOLSOS -> shows reimbursements KPIs
        composeRule.onNodeWithTag("tab_trips_reembolsos").performClick()
        composeRule.waitUntil(5000) {
            composeRule.onAllNodesWithTag("section_trip_reimbursements").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("panel_reimbursement_kpis").assertIsDisplayed()

        // Navigate to GRÁFICOS -> shows 6 analytical group chips
        composeRule.onNodeWithTag("tab_trips_graficos").performClick()
        composeRule.waitUntil(5000) {
            composeRule.onAllNodesWithTag("section_trip_charts").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("chart_group_km_trips").assertIsDisplayed()
        composeRule.onNodeWithTag("chip_chart_group_4").performClick()
        composeRule.waitUntil(5000) {
            composeRule.onAllNodesWithTag("chart_group_financial").fetchSemanticsNodes().isNotEmpty()
        }

        // Navigate to DESLOCAMENTOS -> shows filter bar
        composeRule.onNodeWithTag("tab_trips_deslocamentos").performClick()
        composeRule.waitUntil(5000) {
            composeRule.onAllNodesWithTag("input_trip_search").fetchSemanticsNodes().isNotEmpty()
        }
    }
}
