package com.example.features.trips

import android.app.Application
import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.datastore.PreferencesManager
import com.example.core.pdf.TripPdfExporter
import com.example.core.pdf.TripPdfModality
import com.example.data.repository.FuelRepositoryImpl
import com.example.data.repository.MaintenanceRepositoryImpl
import com.example.data.repository.RevenueRepositoryImpl
import com.example.data.repository.TollRepositoryImpl
import com.example.data.repository.TripRepositoryImpl
import com.example.data.repository.VehicleRepositoryImpl
import com.example.database.AutovexDatabase
import com.example.database.entity.FuelEntryEntity
import com.example.database.entity.TripEntryEntity
import com.example.database.entity.VehicleEntity
import com.example.domain.model.MileageAnomalyType
import com.example.domain.model.MileageReconciliationEngine
import com.example.domain.model.TripAnalyticsEngine
import com.example.domain.model.TripFilterState
import com.example.domain.model.TripPeriodFilter
import com.example.domain.model.Vehicle
import com.example.ui.theme.AutovexTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.util.Calendar

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, qualifiers = "w412dp-h915dp")
class MileageReconciliationStage2CTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var database: AutovexDatabase
    private lateinit var preferencesManager: PreferencesManager
    private lateinit var viewModelStore: ViewModelStore
    private lateinit var vehicleRepository: VehicleRepositoryImpl
    private lateinit var fuelRepository: FuelRepositoryImpl
    private lateinit var tripRepository: TripRepositoryImpl
    private lateinit var maintenanceRepository: MaintenanceRepositoryImpl
    private lateinit var tollRepository: TollRepositoryImpl
    private lateinit var revenueRepository: RevenueRepositoryImpl

    private fun createTripViewModel(): TripViewModel {
        return ViewModelProvider(
            viewModelStore,
            TripViewModel.Factory(
                tripRepository = tripRepository,
                vehicleRepository = vehicleRepository,
                preferencesManager = preferencesManager,
                tollRepository = tollRepository,
                revenueRepository = revenueRepository,
                fuelRepository = fuelRepository,
                maintenanceRepository = maintenanceRepository
            )
        )[TripViewModel::class.java]
    }

    private fun seedVehicle(
        initialOdometer: Double = 200_000.0,
        currentOdometer: Double = 200_000.0,
        createdAt: Long = 1_700_000_000_000L
    ) {
        runBlocking {
            database.vehicleDao().insertOrUpdate(
                VehicleEntity(
                    id = 1L,
                    brand = "AUTOVEX",
                    model = "Telemetry GT",
                    year = 2026,
                    plate = "AVX-2026",
                    tankCapacityLiters = 55.0,
                    initialOdometer = initialOdometer,
                    currentOdometer = currentOdometer,
                    createdAt = createdAt,
                    updatedAt = createdAt
                )
            )
        }
    }

    private fun fuel(
        id: Long = 0L,
        odometer: Double,
        timestamp: Long,
        liters: Double = 30.0,
        isFullTank: Boolean = true
    ) = FuelEntryEntity(
        id = id,
        vehicleId = 1L,
        timestamp = timestamp,
        odometer = odometer,
        liters = liters,
        pricePerLiter = 5.80,
        totalPrice = liters * 5.80,
        fuelType = "Gasolina Comum",
        isFullTank = isFullTank
    )

    private fun todayAt(hour: Int, minute: Int = 0): Long {
        return Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    private fun daysAgoAt(daysAgo: Int, hour: Int, minute: Int = 0): Long {
        return Calendar.getInstance().apply {
            add(Calendar.DAY_OF_YEAR, -daysAgo)
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    private fun clearFileProviderCache() {
        runCatching {
            val field = androidx.core.content.FileProvider::class.java.getDeclaredField("sCache")
            field.isAccessible = true
            @Suppress("UNCHECKED_CAST")
            (field.get(null) as? MutableMap<*, *>)?.clear()
        }
    }

    @Before
    fun setUp() {
        clearFileProviderCache()
        context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, AutovexDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        preferencesManager = PreferencesManager(context)
        viewModelStore = ViewModelStore()
        vehicleRepository = VehicleRepositoryImpl(database, preferencesManager)
        fuelRepository = FuelRepositoryImpl(database)
        tripRepository = TripRepositoryImpl(database, preferencesManager)
        maintenanceRepository = MaintenanceRepositoryImpl(database)
        tollRepository = TollRepositoryImpl(context, database, preferencesManager)
        revenueRepository = RevenueRepositoryImpl(database)
    }

    @After
    fun tearDown() {
        viewModelStore.clear()
        database.close()
        File(context.filesDir, "datastore").deleteRecursively()
        File(context.filesDir, "autovex_trip_reports").deleteRecursively()
        clearFileProviderCache()
    }

    @Test
    fun stage2c_01_painelSummaryCardMatchesReconciledMileagePanel_withoutDoubleCountingPersonalTrips() {
        val baseTs = todayAt(7, 0)
        seedVehicle(initialOdometer = 200_000.0, currentOdometer = 200_000.0, createdAt = baseTs)
        runBlocking {
            fuelRepository.addFuelEntry(fuel(odometer = 200_000.0, timestamp = baseTs + 60_000L))
            val wId = tripRepository.startTrip("Base", "Cliente A", 200_020.0, "TRABALHO", 1.2, "", baseTs + 120_000L).getOrThrow()
            tripRepository.finishTrip(wId, 200_080.0, baseTs + 180_000L).getOrThrow()
            val pId = tripRepository.startTrip("Casa", "Mercado", 200_100.0, "PESSOAL", 0.0, "", baseTs + 240_000L).getOrThrow()
            tripRepository.finishTrip(pId, 200_130.0, baseTs + 300_000L).getOrThrow()
            fuelRepository.addFuelEntry(fuel(odometer = 200_180.0, timestamp = baseTs + 360_000L))
        }

        val vm = createTripViewModel()
        composeRule.setContent {
            AutovexTheme(motionEnabledOverride = false) {
                val uiState = vm.uiState.collectAsStateWithLifecycle().value
                TripManagementScreen(
                    uiState = uiState,
                    onSelectTab = { vm.selectTab(it) },
                    onSelectReportCategory = { vm.selectReportCategory(it) },
                    onStartTrip = { _, _, _, _, _, _, _ -> },
                    onFinishTripWithDayCheck = { _, _, _ -> },
                    onSetHomeAddress = {},
                    onMarkDayClosed = {},
                    onUnmarkDayClosed = {},
                    onSetShowDayClosedSummary = {},
                    onDeleteTrip = {},
                    onNavigateBack = {}
                )
            }
        }

        composeRule.waitUntil(5000) {
            composeRule.onAllNodesWithTag("summary_reconciled_total_km").fetchSemanticsNodes().isNotEmpty()
        }

        // TripSummaryCard == ReconciledMileagePanel (180,0 total | 60,0 trabalho | 120,0 pessoal auto incluindo 30,0 explícito)
        composeRule.onNodeWithTag("summary_reconciled_total_km").performScrollTo().assertTextContains("180,0 km")
        composeRule.onNodeWithTag("summary_reconciled_work_km").performScrollTo().assertTextContains("60,0 km")
        composeRule.onNodeWithTag("summary_reconciled_work_km").assertTextContains("1 deslocamento · Reembolsável", substring = true)
        composeRule.onNodeWithTag("summary_reconciled_personal_km").performScrollTo().assertTextContains("KM Pessoais", substring = true)
        composeRule.onNodeWithTag("summary_reconciled_personal_km").assertTextContains("120,0 km")
        composeRule.onNodeWithTag("summary_reconciled_personal_km").assertTextContains("1 deslocamento · Sem reembolso", substring = true)

        composeRule.onNodeWithTag("panel_reconciled_mileage_painel_total_km").performScrollTo().assertTextContains("180,0 km")
        composeRule.onNodeWithTag("panel_reconciled_mileage_painel_work_km").performScrollTo().assertTextContains("60,0 km")
        composeRule.onNodeWithTag("panel_reconciled_mileage_painel_personal_km").performScrollTo().assertTextContains("120,0 km")
    }

    @Test
    fun stage2c_02_relatoriosGeneralReportAlignsWithReconciledMileagePanel_andUpdatesWithPeriodFilter() {
        val oldTs = daysAgoAt(40, 8, 0)
        val todayTs = todayAt(8, 0)
        seedVehicle(initialOdometer = 200_000.0, currentOdometer = 200_000.0, createdAt = oldTs)
        runBlocking {
            // 40 dias atrás: 200.000 -> 200.100 (100 km, sendo 40 km trabalho + 60 km pessoal)
            fuelRepository.addFuelEntry(fuel(odometer = 200_000.0, timestamp = oldTs + 60_000L))
            val oldWork = tripRepository.startTrip("Base", "Cliente Antigo", 200_010.0, "TRABALHO", 1.0, "", oldTs + 120_000L).getOrThrow()
            tripRepository.finishTrip(oldWork, 200_050.0, oldTs + 180_000L).getOrThrow()
            fuelRepository.addFuelEntry(fuel(odometer = 200_100.0, timestamp = oldTs + 240_000L))

            // Hoje: 200.100 -> 200.280 (180 km usando o marco anterior 200.100 preservado, com 60 km trabalho hoje)
            val todayWork = tripRepository.startTrip("Base", "Cliente Hoje", 200_120.0, "TRABALHO", 1.0, "", todayTs + 60_000L).getOrThrow()
            tripRepository.finishTrip(todayWork, 200_180.0, todayTs + 120_000L).getOrThrow()
            fuelRepository.addFuelEntry(fuel(odometer = 200_280.0, timestamp = todayTs + 180_000L))
        }

        val vm = createTripViewModel()
        composeRule.setContent {
            AutovexTheme(motionEnabledOverride = false) {
                val uiState = vm.uiState.collectAsStateWithLifecycle().value
                TripManagementScreen(
                    uiState = uiState,
                    onSelectTab = { vm.selectTab(it) },
                    onSelectReportCategory = { vm.selectReportCategory(it) },
                    onStartTrip = { _, _, _, _, _, _, _ -> },
                    onFinishTripWithDayCheck = { _, _, _ -> },
                    onSetHomeAddress = {},
                    onMarkDayClosed = {},
                    onUnmarkDayClosed = {},
                    onSetShowDayClosedSummary = {},
                    onDeleteTrip = {},
                    onSelectPeriodFilter = { vm.setPeriodFilter(it) },
                    onClearFilters = { vm.clearAllFilters() },
                    onNavigateBack = {}
                )
            }
        }

        composeRule.waitUntil(5000) {
            composeRule.onAllNodesWithTag("tab_trips_relatorios").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("tab_trips_relatorios").performClick()
        composeRule.waitUntil(5000) {
            composeRule.onAllNodesWithTag("report_general_km").fetchSemanticsNodes().isNotEmpty()
        }

        // Em ALL: total = 280,0 km | trabalho = 100,0 km | pessoal = 180,0 km
        composeRule.onNodeWithTag("report_general_km").performScrollTo().assertTextContains("280,0 km")
        composeRule.onNodeWithTag("report_general_split").performScrollTo().assertTextContains("100,0 / 180,0 km")
        composeRule.onNodeWithTag("panel_reconciled_mileage_relatorios_total_km").performScrollTo().assertTextContains("280,0 km")
        composeRule.onNodeWithTag("panel_reconciled_mileage_relatorios_work_km").performScrollTo().assertTextContains("100,0 km")
        composeRule.onNodeWithTag("panel_reconciled_mileage_relatorios_personal_km").performScrollTo().assertTextContains("180,0 km")

        // Aplica filtro DAY ("Hoje") -> preserva último marco anterior (200.100) e calcula apenas os 180,0 km de hoje
        vm.setPeriodFilter(TripPeriodFilter.DAY)
        composeRule.waitUntil(5000) {
            runCatching {
                composeRule.onNodeWithTag("report_general_km").assertTextContains("180,0 km")
                true
            }.getOrDefault(false)
        }
        composeRule.onNodeWithTag("report_general_trips").performScrollTo().assertTextContains("1")
        composeRule.onNodeWithTag("report_general_split").performScrollTo().assertTextContains("60,0 / 120,0 km")
        composeRule.onNodeWithTag("panel_reconciled_mileage_relatorios_total_km").performScrollTo().assertTextContains("180,0 km")
        composeRule.onNodeWithTag("panel_reconciled_mileage_relatorios_work_km").performScrollTo().assertTextContains("60,0 km")
        composeRule.onNodeWithTag("panel_reconciled_mileage_relatorios_personal_km").performScrollTo().assertTextContains("120,0 km")
    }

    @Test
    fun stage2c_03_reconcileForPeriod_preservesPriorCheckpointAndClipsCrossingWorkTripWithoutDoubleCount() {
        val day1Ts = daysAgoAt(10, 8, 0)
        val boundaryTs = daysAgoAt(5, 0, 0) // Início da janela filtrada
        val insideTs = daysAgoAt(2, 12, 0)

        val vehicle = Vehicle(
            id = 1L,
            brand = "AUTOVEX",
            model = "GT",
            year = 2026,
            plate = "AVX-2026",
            initialOdometer = 100_000.0,
            currentOdometer = 100_300.0,
            createdAt = day1Ts
        )
        val fuels = listOf(
            fuel(id = 1L, odometer = 100_000.0, timestamp = day1Ts),
            fuel(id = 2L, odometer = 100_100.0, timestamp = boundaryTs - 86_400_000L), // Último marco antes do recorte
            fuel(id = 3L, odometer = 100_300.0, timestamp = insideTs)
        )
        // Deslocamento de trabalho cruzando a fronteira temporal do período (metade antes, metade depois)
        val crossingStart = boundaryTs - 3_600_000L
        val crossingEnd = boundaryTs + 3_600_000L
        val trips = listOf(
            TripEntryEntity(
                id = 10L,
                startTimestamp = crossingStart,
                endTimestamp = crossingEnd,
                origin = "Base",
                destination = "Destino",
                startOdometer = 100_060.0,
                endOdometer = 100_140.0, // 80 km totais (~40 km antes, ~40 km dentro da janela após boundaryTs)
                purpose = "TRABALHO",
                ratePerKm = 1.0
            )
        )

        val full = MileageReconciliationEngine.reconcile(vehicle, fuels, trips)
        assertEquals(300.0, full.totalKm, 0.001)
        assertEquals(80.0, full.workKm, 0.001)

        val firstHalf = MileageReconciliationEngine.reconcileForPeriod(
            fullResult = full,
            tripEntries = trips,
            rangeStartMs = day1Ts - 1_000L,
            rangeEndMs = boundaryTs
        )
        val secondHalf = MileageReconciliationEngine.reconcileForPeriod(
            fullResult = full,
            tripEntries = trips,
            rangeStartMs = boundaryTs + 1L,
            rangeEndMs = insideTs + 1_000L
        )

        assertTrue(firstHalf.hasReliableBaseline)
        assertTrue(secondHalf.hasReliableBaseline)
        // Preserva o marco anterior (100.100) na segunda janela
        assertEquals(200.0, secondHalf.totalKm, 0.001)
        assertEquals(100.0, firstHalf.totalKm, 0.001)
        // Soma das partes de trabalho respeita exatamente os 80 km originais sem duplicação
        assertEquals(80.0, firstHalf.workKm + secondHalf.workKm, 0.05)
        assertEquals(40.0, firstHalf.workKm, 0.05)
        assertEquals(40.0, secondHalf.workKm, 0.05)
        assertEquals(160.0, secondHalf.personalKm, 0.05)
    }

    @Test
    fun stage2c_04_graficosGroup1DisplaysReconciledSplitAndRespectsPeriodFilters() {
        val oldTs = daysAgoAt(45, 9, 0)
        val todayTs = todayAt(9, 0)
        seedVehicle(initialOdometer = 200_000.0, currentOdometer = 200_000.0, createdAt = oldTs)
        runBlocking {
            fuelRepository.addFuelEntry(fuel(odometer = 200_000.0, timestamp = oldTs + 60_000L))
            fuelRepository.addFuelEntry(fuel(odometer = 200_100.0, timestamp = oldTs + 120_000L))

            val workId = tripRepository.startTrip("Base", "Cliente", 200_120.0, "TRABALHO", 1.2, "", todayTs + 60_000L).getOrThrow()
            tripRepository.finishTrip(workId, 200_180.0, todayTs + 120_000L).getOrThrow()
            val persId = tripRepository.startTrip("Casa", "Parque", 200_190.0, "PESSOAL", 0.0, "", todayTs + 180_000L).getOrThrow()
            tripRepository.finishTrip(persId, 200_210.0, todayTs + 240_000L).getOrThrow()

            fuelRepository.addFuelEntry(fuel(odometer = 200_280.0, timestamp = todayTs + 300_000L))
        }

        val vm = createTripViewModel()
        composeRule.setContent {
            AutovexTheme(motionEnabledOverride = false) {
                val uiState = vm.uiState.collectAsStateWithLifecycle().value
                TripManagementScreen(
                    uiState = uiState,
                    onSelectTab = { vm.selectTab(it) },
                    onSelectReportCategory = { vm.selectReportCategory(it) },
                    onStartTrip = { _, _, _, _, _, _, _ -> },
                    onFinishTripWithDayCheck = { _, _, _ -> },
                    onSetHomeAddress = {},
                    onMarkDayClosed = {},
                    onUnmarkDayClosed = {},
                    onSetShowDayClosedSummary = {},
                    onDeleteTrip = {},
                    onSelectPeriodFilter = { vm.setPeriodFilter(it) },
                    onNavigateBack = {}
                )
            }
        }

        composeRule.waitUntil(5000) {
            composeRule.onAllNodesWithTag("tab_trips_graficos").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("tab_trips_graficos").performClick()
        composeRule.waitUntil(5000) {
            composeRule.onAllNodesWithTag("chart_group1_total_km").fetchSemanticsNodes().isNotEmpty()
        }

        // ALL: 280,0 km reconciliados (2 viag. reg.) | Trabalho: 60,0 km | Pessoal automático: 220,0 km
        composeRule.onNodeWithTag("chart_group1_total_km").assertTextContains("280,0 km reconc.", substring = true)
        composeRule.onNodeWithTag("chart_group1_total_km").assertTextContains("2 viag. reg.", substring = true)
        composeRule.onNodeWithTag("chart_group1_work_km", useUnmergedTree = true).assertTextContains("Trabalho: 60,0 km (1 desl.)", substring = true)
        composeRule.onNodeWithTag("chart_group1_personal_km", useUnmergedTree = true).assertTextContains("Pessoal automático: 220,0 km", substring = true)
        composeRule.onNodeWithTag("chart_group1_explicit_personal_note").assertTextContains("1 viag. pessoal(is) reg. (20,0 km)", substring = true)

        // Filtra apenas Hoje (DAY): 180,0 km reconc. | Trabalho 60,0 km | Pessoal automático 120,0 km
        vm.setPeriodFilter(TripPeriodFilter.DAY)
        composeRule.waitUntil(5000) {
            runCatching {
                composeRule.onNodeWithTag("chart_group1_total_km").assertTextContains("180,0 km reconc.", substring = true)
                true
            }.getOrDefault(false)
        }
        composeRule.onNodeWithTag("chart_group1_work_km", useUnmergedTree = true).assertTextContains("Trabalho: 60,0 km", substring = true)
        composeRule.onNodeWithTag("chart_group1_personal_km", useUnmergedTree = true).assertTextContains("Pessoal automático: 120,0 km", substring = true)
    }

    @Test
    fun stage2c_05_missingBaselineShowsWarningInPainelRelatoriosAndGraficos_withoutInventingTotals() {
        val baseTs = todayAt(10, 0)
        seedVehicle(initialOdometer = 200_000.0, currentOdometer = 200_000.0, createdAt = baseTs)
        // Apenas 1 marco + 1 viagem de trabalho concluída no passado? Não: apenas 1 marco e viagem em andamento -> sem baseline
        runBlocking {
            tripRepository.startTrip("Base", "Cliente", 200_000.0, "TRABALHO", 1.0, "", baseTs + 60_000L).getOrThrow()
        }

        val vm = createTripViewModel()
        composeRule.setContent {
            AutovexTheme(motionEnabledOverride = false) {
                val uiState = vm.uiState.collectAsStateWithLifecycle().value
                TripManagementScreen(
                    uiState = uiState,
                    onSelectTab = { vm.selectTab(it) },
                    onSelectReportCategory = { vm.selectReportCategory(it) },
                    onStartTrip = { _, _, _, _, _, _, _ -> },
                    onFinishTripWithDayCheck = { _, _, _ -> },
                    onSetHomeAddress = {},
                    onMarkDayClosed = {},
                    onUnmarkDayClosed = {},
                    onSetShowDayClosedSummary = {},
                    onDeleteTrip = {},
                    onNavigateBack = {}
                )
            }
        }

        // PAINEL: alerta sem baseline e sem totais definitivos
        composeRule.waitUntil(5000) {
            composeRule.onAllNodesWithTag("summary_no_baseline_notice").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("summary_reconciled_total_km").performScrollTo().assertTextContains("Sem baseline")
        composeRule.onNodeWithTag("summary_no_baseline_notice").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("panel_reconciled_mileage_painel_no_baseline").performScrollTo().assertIsDisplayed()

        // RELATÓRIOS: alerta sem baseline no GeneralReportPanel e no ReconciledMileagePanel
        composeRule.onNodeWithTag("tab_trips_relatorios").performClick()
        composeRule.waitUntil(5000) {
            composeRule.onAllNodesWithTag("report_general_no_baseline").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("report_general_km").performScrollTo().assertTextContains("Sem baseline")
        composeRule.onNodeWithTag("report_general_no_baseline").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("panel_reconciled_mileage_relatorios_no_baseline").performScrollTo().assertIsDisplayed()

        // GRÁFICOS: alerta sem baseline no Grupo 1
        composeRule.onNodeWithTag("tab_trips_graficos").performClick()
        composeRule.waitUntil(5000) {
            composeRule.onAllNodesWithTag("chart_group1_no_baseline").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("chart_group1_no_baseline").assertIsDisplayed()
    }

    @Test
    fun stage2c_06_pdfExporter_compatibleModalitiesIncludeReconciledWithoutFakeRows_corporatePreserved() = runBlocking {
        val baseTs = todayAt(8, 0)
        val vehicle = Vehicle(
            id = 1L,
            brand = "AUTOVEX",
            model = "Telemetry GT",
            year = 2026,
            plate = "AVX-2026",
            initialOdometer = 200_000.0,
            currentOdometer = 200_180.0,
            createdAt = baseTs
        )
        val fuels = listOf(
            fuel(id = 1L, odometer = 200_000.0, timestamp = baseTs),
            fuel(id = 2L, odometer = 200_180.0, timestamp = baseTs + 300_000L)
        )
        // Somente 1 viagem de trabalho (60 km); 120 km são pessoais automáticos (0 viagens pessoais registradas)
        val workTrip = TripEntryEntity(
            id = 1L,
            startTimestamp = baseTs + 60_000L,
            endTimestamp = baseTs + 120_000L,
            origin = "Base",
            destination = "Cliente",
            startOdometer = 200_020.0,
            endOdometer = 200_080.0,
            purpose = "TRABALHO",
            ratePerKm = 1.25
        )
        val enriched = TripAnalyticsEngine.enrichTrips(listOf(workTrip), emptyList(), emptyList())
        val reconciliation = MileageReconciliationEngine.reconcile(vehicle, fuels, listOf(workTrip))
        assertTrue(reconciliation.hasReliableBaseline)
        assertEquals(180.0, reconciliation.totalKm, 0.001)
        assertEquals(60.0, reconciliation.workKm, 0.001)
        assertEquals(120.0, reconciliation.personalKm, 0.001)

        val exporter = TripPdfExporter(context)
        assertTrue(exporter.isReconciliationCompatibleModality(TripPdfModality.ALL_TRIPS))
        assertTrue(exporter.isReconciliationCompatibleModality(TripPdfModality.DETAILED_HISTORY))
        assertTrue(exporter.isReconciliationCompatibleModality(TripPdfModality.PERSONAL_TRIPS))
        assertFalse(exporter.isReconciliationCompatibleModality(TripPdfModality.WORK_TRIPS))
        assertFalse(exporter.isReconciliationCompatibleModality(TripPdfModality.FINANCIAL_REPORT))
        assertFalse(exporter.isReconciliationCompatibleModality(TripPdfModality.EXPENSE_ACCOUNTABILITY))

        // PERSONAL_TRIPS não cria linhas artificiais mesmo havendo 120 km de pessoal automático
        val personalPdf = exporter.generatePdfFile(
            modality = TripPdfModality.PERSONAL_TRIPS,
            items = enriched,
            filterState = TripFilterState(),
            vehicleLabel = "AUTOVEX • AVX-2026",
            reconciliation = reconciliation
        ).getOrThrow()
        assertEquals(0, personalPdf.recordCount)
        assertEquals(1, personalPdf.pageCount)
        assertTrue(personalPdf.file.exists() && personalPdf.file.length() > 100L)

        // ALL_TRIPS & DETAILED_HISTORY preservam recordCount == 1 (somente viagem real)
        for (mod in listOf(TripPdfModality.ALL_TRIPS, TripPdfModality.DETAILED_HISTORY)) {
            val pdf = exporter.generatePdfFile(
                modality = mod,
                items = enriched,
                filterState = TripFilterState(),
                vehicleLabel = "AUTOVEX • AVX-2026",
                reconciliation = reconciliation
            ).getOrThrow()
            assertEquals(1, pdf.recordCount)
            assertTrue(pdf.file.exists() && pdf.file.length() > 100L)
        }

        // Modalidades corporativas mantêm comportamento exatamente inalterado
        for (mod in listOf(TripPdfModality.WORK_TRIPS, TripPdfModality.FINANCIAL_REPORT, TripPdfModality.EXPENSE_ACCOUNTABILITY)) {
            val pdf = exporter.generatePdfFile(
                modality = mod,
                items = enriched,
                filterState = TripFilterState(),
                vehicleLabel = "AUTOVEX • AVX-2026",
                reconciliation = reconciliation
            ).getOrThrow()
            assertEquals(1, pdf.recordCount)
            assertTrue(pdf.file.exists() && pdf.file.length() > 100L)
        }
    }

    @Test
    fun stage2c_07_viewModelCustomPeriodFilterAndAllFallback_reusesSameSingleReconciliationSource() = runBlocking {
        val d10 = daysAgoAt(10, 8, 0)
        val d3 = daysAgoAt(3, 8, 0)
        val d1 = daysAgoAt(1, 8, 0)
        seedVehicle(initialOdometer = 150_000.0, currentOdometer = 150_000.0, createdAt = d10)

        fuelRepository.addFuelEntry(fuel(odometer = 150_000.0, timestamp = d10))
        fuelRepository.addFuelEntry(fuel(odometer = 150_100.0, timestamp = d3))
        val wId = tripRepository.startTrip("Base", "Obra", 150_120.0, "TRABALHO", 1.5, "", d3 + 60_000L).getOrThrow()
        tripRepository.finishTrip(wId, 150_170.0, d3 + 120_000L).getOrThrow()
        fuelRepository.addFuelEntry(fuel(odometer = 150_250.0, timestamp = d1))

        val vm = createTripViewModel()
        val allState = vm.uiState.first { !it.isLoading && it.mileageReconciliation?.totalKm == 250.0 }
        assertEquals(allState.mileageReconciliation, allState.filteredMileageReconciliation)
        assertEquals(250.0, allState.chartsBundle!!.reconciledTotalKm!!, 0.001)
        assertEquals(50.0, allState.chartsBundle!!.reconciledWorkKm!!, 0.001)
        assertEquals(200.0, allState.chartsBundle!!.reconciledPersonalKm!!, 0.001)

        // Custom filter abrangendo apenas d3..d1 (deve preservar checkpoint 150.100 de d3 e calcular 150 km)
        vm.setCustomDateRange(startMs = d3 + 1_000L, endMs = d1 + 60_000L)
        val customState = vm.uiState.first {
            !it.isLoading &&
                it.filterState.period == TripPeriodFilter.CUSTOM &&
                it.filteredMileageReconciliation?.totalKm == 150.0
        }
        val rec = customState.filteredMileageReconciliation!!
        assertEquals(150.0, rec.totalKm, 0.001)
        assertEquals(50.0, rec.workKm, 0.001)
        assertEquals(100.0, rec.personalKm, 0.001)
        assertEquals(150.0, customState.chartsBundle!!.reconciledTotalKm!!, 0.001)
        assertEquals(50.0, customState.chartsBundle!!.reconciledWorkKm!!, 0.001)
        assertEquals(100.0, customState.chartsBundle!!.reconciledPersonalKm!!, 0.001)
        assertEquals(1, customState.chartsBundle!!.totalTrips)
    }

    @Test
    fun stage2c_08_fuelConsumptionCycles_andNoRevenueLeak_preservedAcrossUiIntegration() = runBlocking {
        val baseTs = todayAt(7, 0)
        seedVehicle(initialOdometer = 200_000.0, currentOdometer = 200_000.0, createdAt = baseTs)
        fuelRepository.addFuelEntry(fuel(odometer = 200_000.0, timestamp = baseTs, liters = 40.0, isFullTank = true))
        val pId = tripRepository.startTrip("Casa", "Centro", 200_050.0, "PESSOAL", 2.0, "", baseTs + 60_000L).getOrThrow()
        tripRepository.finishTrip(pId, 200_090.0, baseTs + 120_000L).getOrThrow()
        fuelRepository.addFuelEntry(fuel(odometer = 200_400.0, timestamp = baseTs + 240_000L, liters = 40.0, isFullTank = true))

        val vm = createTripViewModel()
        val state = vm.uiState.first { !it.isLoading && it.mileageReconciliation?.totalKm == 400.0 }
        assertEquals(0.0, state.filteredMileageReconciliation!!.workKm, 0.001)
        assertEquals(400.0, state.filteredMileageReconciliation!!.personalKm, 0.001)
        assertEquals(40.0, state.filteredMileageReconciliation!!.explicitPersonalTripsKm, 0.001)
        assertTrue(revenueRepository.getAllRevenuesSync().isEmpty())

        // Garante preservação da análise de consumo de combustível
        val cycles = com.example.domain.model.FuelCalculationUtils.analyzeConsumptionCycles(
            database.fuelDao().getAllEntriesListSync()
        )
        assertEquals(1, cycles.completedCycles.size)
        assertEquals(10.0, cycles.completedCycles.first().kmPerLiter, 0.001)
    }

    @Test
    fun stage2c_09_anomalyPropagation_preservedInFilteredPeriod() {
        val baseTs = todayAt(8, 0)
        val vehicle = Vehicle(
            id = 1L,
            brand = "AUTOVEX",
            model = "GT",
            year = 2026,
            plate = "AVX-2026",
            initialOdometer = 200_000.0,
            currentOdometer = 200_200.0,
            createdAt = baseTs
        )
        val fuels = listOf(
            fuel(id = 1L, odometer = 200_000.0, timestamp = baseTs),
            fuel(id = 2L, odometer = 200_200.0, timestamp = baseTs + 300_000L)
        )
        val overlappingTrips = listOf(
            TripEntryEntity(
                id = 1L,
                startTimestamp = baseTs + 60_000L,
                endTimestamp = baseTs + 120_000L,
                origin = "A",
                destination = "B",
                startOdometer = 200_020.0,
                endOdometer = 200_080.0,
                purpose = "TRABALHO",
                ratePerKm = 1.0
            ),
            TripEntryEntity(
                id = 2L,
                startTimestamp = baseTs + 130_000L,
                endTimestamp = baseTs + 180_000L,
                origin = "B",
                destination = "C",
                startOdometer = 200_050.0,
                endOdometer = 200_110.0,
                purpose = "TRABALHO",
                ratePerKm = 1.0
            )
        )

        val full = MileageReconciliationEngine.reconcile(vehicle, fuels, overlappingTrips)
        val filtered = MileageReconciliationEngine.reconcileForPeriod(
            fullResult = full,
            tripEntries = overlappingTrips,
            rangeStartMs = baseTs,
            rangeEndMs = baseTs + 400_000L
        )
        assertEquals(200.0, filtered.totalKm, 0.001)
        assertEquals(90.0, filtered.workKm, 0.001)
        assertEquals(110.0, filtered.personalKm, 0.001)
        assertTrue(filtered.anomalies.any { it.type == MileageAnomalyType.OVERLAPPING_TRIPS })
    }

    @Test
    fun stage2c_10_allTripsEmptyPeriodWithBaseline_doesNotInventRowsInChartsOrPdf() = runBlocking {
        val baseTs = todayAt(8, 0)
        val vehicle = Vehicle(
            id = 1L,
            brand = "AUTOVEX",
            model = "GT",
            year = 2026,
            plate = "AVX-2026",
            initialOdometer = 200_000.0,
            currentOdometer = 200_150.0,
            createdAt = baseTs
        )
        val fuels = listOf(
            fuel(id = 1L, odometer = 200_000.0, timestamp = baseTs),
            fuel(id = 2L, odometer = 200_150.0, timestamp = baseTs + 120_000L)
        )
        val rec = MileageReconciliationEngine.reconcile(vehicle, fuels, emptyList())
        val bundle = TripAnalyticsEngine.buildChartsBundle(
            filteredItems = emptyList(),
            allEnrichedItems = emptyList(),
            fuelEntries = fuels,
            nowMillis = baseTs + 200_000L,
            reconciliation = rec
        )
        assertTrue(bundle.hasReconciledBaseline)
        assertEquals(0, bundle.totalTrips)
        assertEquals(150.0, bundle.reconciledTotalKm!!, 0.001)
        assertEquals(0.0, bundle.reconciledWorkKm!!, 0.001)
        assertEquals(150.0, bundle.reconciledPersonalKm!!, 0.001)
        assertTrue(bundle.kmByDayOrMonthBars.isEmpty())

        val exporter = TripPdfExporter(context)
        val pdf = exporter.generatePdfFile(
            modality = TripPdfModality.ALL_TRIPS,
            items = emptyList(),
            filterState = TripFilterState(),
            vehicleLabel = "AUTOVEX • AVX-2026",
            reconciliation = rec
        ).getOrThrow()
        assertEquals(0, pdf.recordCount)
        assertEquals(1, pdf.pageCount)
    }

    @Test
    fun stage2c_11_kmPessoaisCardDisplaysReconciledPersonalKmAsPrimary_andFiveDeslocamentosAsSecondary() {
        val baseTs = todayAt(6, 0)
        seedVehicle(initialOdometer = 100_000.0, currentOdometer = 100_000.0, createdAt = baseTs)
        runBlocking {
            // Baseline total: 100.000 -> 100.726 (726,0 km reconciliados)
            fuelRepository.addFuelEntry(fuel(odometer = 100_000.0, timestamp = baseTs + 60_000L))
            // Trabalho: 688,0 km (100.000 -> 100.688)
            val wId = tripRepository.startTrip("Base", "Rota Comercial", 100_000.0, "TRABALHO", 1.0, "", baseTs + 120_000L).getOrThrow()
            tripRepository.finishTrip(wId, 100_688.0, baseTs + 180_000L).getOrThrow()
            // 5 deslocamentos pessoais explícitos dentro dos 38,0 km restantes (5 x 6,0 km = 30,0 km + 8,0 km residual = 38,0 km)
            var cursor = 100_688.0
            repeat(5) { idx ->
                val tStart = baseTs + 240_000L + idx * 60_000L
                val pId = tripRepository.startTrip("Casa", "Ponto ${idx + 1}", cursor, "PESSOAL", 0.0, "", tStart).getOrThrow()
                cursor += 6.0
                tripRepository.finishTrip(pId, cursor, tStart + 30_000L).getOrThrow()
            }
            fuelRepository.addFuelEntry(fuel(odometer = 100_726.0, timestamp = baseTs + 900_000L))
        }

        val vm = createTripViewModel()
        composeRule.setContent {
            AutovexTheme(motionEnabledOverride = false) {
                val uiState = vm.uiState.collectAsStateWithLifecycle().value
                TripManagementScreen(
                    uiState = uiState,
                    onSelectTab = { vm.selectTab(it) },
                    onSelectReportCategory = { vm.selectReportCategory(it) },
                    onStartTrip = { _, _, _, _, _, _, _ -> },
                    onFinishTripWithDayCheck = { _, _, _ -> },
                    onSetHomeAddress = {},
                    onMarkDayClosed = {},
                    onUnmarkDayClosed = {},
                    onSetShowDayClosedSummary = {},
                    onDeleteTrip = {},
                    onNavigateBack = {}
                )
            }
        }

        composeRule.waitUntil(5000) {
            composeRule.onAllNodesWithTag("summary_reconciled_personal_km").fetchSemanticsNodes().isNotEmpty()
        }

        composeRule.onNodeWithTag("summary_reconciled_total_km").performScrollTo().assertTextContains("726,0 km")
        composeRule.onNodeWithTag("summary_reconciled_work_km").performScrollTo().assertTextContains("688,0 km")
        composeRule.onNodeWithTag("summary_reconciled_personal_km").performScrollTo().assertTextContains("KM Pessoais", substring = true)
        composeRule.onNodeWithTag("summary_reconciled_personal_km").assertTextContains("38,0 km")
        composeRule.onNodeWithTag("summary_reconciled_personal_km").assertTextContains("5 deslocamentos · Sem reembolso", substring = true)
    }
}
