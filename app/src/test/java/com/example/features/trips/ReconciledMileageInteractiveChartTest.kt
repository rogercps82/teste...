package com.example.features.trips

import android.app.Application
import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.datastore.PreferencesManager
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
import com.example.domain.model.MileageAnomalySeverity
import com.example.domain.model.MileageAnomalyType
import com.example.domain.model.MileageCheckpoint
import com.example.domain.model.MileageCheckpointSource
import com.example.domain.model.MileageReconciliationAnomaly
import com.example.domain.model.MileageReconciliationEngine
import com.example.domain.model.MileageReconciliationResult
import com.example.domain.model.ReconciledMileageInterval
import com.example.domain.model.TripAnalyticsEngine
import com.example.domain.model.TripFilterState
import com.example.domain.model.TripPeriodFilter
import com.example.domain.model.Vehicle
import com.example.domain.model.WorkMileageSegment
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
import java.io.File
import java.util.Calendar

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, qualifiers = "w412dp-h915dp")
class ReconciledMileageInteractiveChartTest {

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

    private fun mountTripManagement(vm: TripViewModel) {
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
    }

    private fun navigateToGraficos() {
        composeRule.waitUntil(5000) {
            composeRule.onAllNodesWithTag("tab_trips_graficos").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("tab_trips_graficos").performClick()
        composeRule.waitUntil(5000) {
            composeRule.onAllNodesWithTag("chart_group1_total_km").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.waitForIdle()
    }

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
    }

    @Test
    fun stage2d_01_tapPersonalSegment_opensPersonalDetailSheetWithOriginAndShare() {
        val baseTs = todayAt(8, 0)
        seedVehicle(initialOdometer = 200_000.0, currentOdometer = 200_000.0, createdAt = baseTs)
        runBlocking {
            fuelRepository.addFuelEntry(fuel(odometer = 200_000.0, timestamp = baseTs + 60_000L))
            val workId = tripRepository.startTrip("Garagem", "Cliente A", 200_020.0, "TRABALHO", 1.2, "", baseTs + 120_000L).getOrThrow()
            tripRepository.finishTrip(workId, 200_080.0, baseTs + 180_000L).getOrThrow()
            fuelRepository.addFuelEntry(fuel(odometer = 200_180.0, timestamp = baseTs + 240_000L))
        }

        val vm = createTripViewModel()
        mountTripManagement(vm)
        navigateToGraficos()

        composeRule.onNodeWithTag("chart_group1_personal_segment_btn").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("sheet_reconciled_personal").assertIsDisplayed()
        composeRule.onNodeWithTag("sheet_personal_total_km").assertTextContains("120,0 km", substring = true)
        composeRule.onNodeWithTag("sheet_personal_share_pct").assertTextContains("66,7%", substring = true)
        composeRule.onNodeWithTag("sheet_personal_auto_residual_km").assertTextContains("120,0 km", substring = true)
        composeRule.onNodeWithTag("sheet_personal_explicit_km").assertTextContains("0,0 km", substring = true)
        composeRule.onNodeWithTag("sheet_personal_interval_1").assertIsDisplayed()
    }

    @Test
    fun stage2d_02_tapWorkSegment_opensWorkDetailSheetWithTripsAndKilometers() {
        val baseTs = todayAt(8, 0)
        seedVehicle(initialOdometer = 200_000.0, currentOdometer = 200_000.0, createdAt = baseTs)
        var workTripId = 0L
        runBlocking {
            fuelRepository.addFuelEntry(fuel(odometer = 200_000.0, timestamp = baseTs + 60_000L))
            workTripId = tripRepository.startTrip("Escritório", "Fábrica Norte", 200_010.0, "TRABALHO", 1.25, "", baseTs + 120_000L).getOrThrow()
            tripRepository.finishTrip(workTripId, 200_070.0, baseTs + 180_000L).getOrThrow()
            fuelRepository.addFuelEntry(fuel(odometer = 200_150.0, timestamp = baseTs + 240_000L))
        }

        val vm = createTripViewModel()
        mountTripManagement(vm)
        navigateToGraficos()

        composeRule.onNodeWithTag("chart_group1_work_segment_btn").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("sheet_reconciled_work").assertIsDisplayed()
        composeRule.onNodeWithTag("sheet_work_total_km").assertTextContains("60,0 km", substring = true)
        composeRule.onNodeWithTag("sheet_work_share_pct").assertTextContains("40,0%", substring = true)
        composeRule.onNodeWithTag("sheet_work_trip_item_$workTripId").assertIsDisplayed()
        composeRule.onNodeWithTag("sheet_work_trip_item_$workTripId").assertTextContains("Escritório", substring = true)
        composeRule.onNodeWithTag("sheet_work_trip_item_$workTripId").assertTextContains("Fábrica Norte", substring = true)
    }

    @Test
    fun stage2d_03_selectIndividualInterval_displaysCheckpointsOriginTripsAndAnomalies() {
        val baseTs = todayAt(7, 0)
        val startCp = MileageCheckpoint(
            odometerKm = 150_000.0,
            timestampMs = baseTs,
            source = MileageCheckpointSource.FUEL_FULL,
            sourceRecordId = 11L
        )
        val endCp = MileageCheckpoint(
            odometerKm = 150_200.0,
            timestampMs = baseTs + 7_200_000L,
            source = MileageCheckpointSource.FUEL_PARTIAL,
            sourceRecordId = 12L
        )
        val tripEntity = TripEntryEntity(
            id = 55L,
            startTimestamp = baseTs + 1_000_000L,
            endTimestamp = baseTs + 3_000_000L,
            origin = "Base Centro",
            destination = "Cliente Sul",
            startOdometer = 150_020.0,
            endOdometer = 150_090.0,
            purpose = "TRABALHO",
            ratePerKm = 1.0
        )
        val enriched = TripAnalyticsEngine.enrichTrips(listOf(tripEntity), emptyList(), emptyList())
        val interval = ReconciledMileageInterval(
            index = 1,
            startCheckpoint = startCp,
            endCheckpoint = endCp,
            startOdometer = 150_000.0,
            endOdometer = 150_200.0,
            startTimestampMs = startCp.timestampMs,
            endTimestampMs = endCp.timestampMs,
            totalKm = 200.0,
            workKm = 70.0,
            personalKm = 130.0,
            explicitPersonalTripsKm = 0.0,
            workSegments = listOf(WorkMileageSegment(listOf(55L), 150_020.0, 150_090.0, 70.0)),
            isOpenCurrentInterval = false
        )
        val anomaly = MileageReconciliationAnomaly(
            type = MileageAnomalyType.OVERLAPPING_TRIPS,
            severity = MileageAnomalySeverity.WARNING,
            title = "Sobreposição de viagens detectada",
            description = "Viagem #55 sobreposta parcialmente; união aplicada sem duplicidade.",
            tripIds = listOf(55L)
        )
        val result = MileageReconciliationResult(
            hasReliableBaseline = true,
            baselineStartOdometer = 150_000.0,
            baselineEndOdometer = 150_200.0,
            checkpoints = listOf(startCp, endCp),
            intervals = listOf(interval),
            totalKm = 200.0,
            workKm = 70.0,
            personalKm = 130.0,
            workPercentage = 35.0,
            personalPercentage = 65.0,
            validWorkTripsCount = 1,
            anomalies = listOf(anomaly)
        )
        val bundle = TripAnalyticsEngine.buildChartsBundle(
            filteredItems = enriched,
            allEnrichedItems = enriched,
            fuelEntries = emptyList(),
            reconciliation = result
        )
        val uiState = TripUiState(
            enrichedTrips = enriched,
            filteredTrips = enriched,
            filterState = TripFilterState(period = TripPeriodFilter.ALL),
            mileageReconciliation = result,
            filteredMileageReconciliation = result,
            chartsBundle = bundle,
            isLoading = false
        )

        composeRule.setContent {
            AutovexTheme(motionEnabledOverride = false) {
                TripChartsSection(
                    uiState = uiState,
                    onSelectChartBar = {},
                    onOpenTripDetail = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("reconciled_interval_item_1").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("sheet_reconciled_interval").assertIsDisplayed()
        composeRule.onNodeWithTag("sheet_interval_total_km").assertTextContains("200,0 km", substring = true)
        composeRule.onNodeWithTag("sheet_interval_work_km").assertTextContains("70,0 km", substring = true)
        composeRule.onNodeWithTag("sheet_interval_personal_km").assertTextContains("130,0 km", substring = true)
        composeRule.onNodeWithTag("sheet_interval_start_odo").assertTextContains("150.000,0 km", substring = true)
        composeRule.onNodeWithTag("sheet_interval_end_odo").assertTextContains("150.200,0 km", substring = true)
        composeRule.onNodeWithTag("sheet_interval_start_source").assertTextContains("Abastecimento #11", substring = true)
        composeRule.onNodeWithTag("sheet_interval_end_source").assertTextContains("Abastecimento #12", substring = true)
        composeRule.onNodeWithTag("sheet_interval_list").performScrollToNode(hasTestTag("sheet_work_trip_item_55"))
        composeRule.onNodeWithTag("sheet_work_trip_item_55").assertIsDisplayed()
        composeRule.onNodeWithTag("sheet_interval_list").performScrollToNode(hasTestTag("sheet_interval_anomalies"))
        composeRule.onNodeWithTag("sheet_interval_anomalies").assertTextContains("Sobreposição de viagens detectada", substring = true)
    }

    @Test
    fun stage2d_04_explicitPersonalTripsAreNotDoubleCountedInPersonalSheet() {
        val baseTs = todayAt(8, 0)
        seedVehicle(initialOdometer = 200_000.0, currentOdometer = 200_000.0, createdAt = baseTs)
        runBlocking {
            fuelRepository.addFuelEntry(fuel(odometer = 200_000.0, timestamp = baseTs + 60_000L))
            val workId = tripRepository.startTrip("Base", "Cliente", 200_020.0, "TRABALHO", 1.2, "", baseTs + 120_000L).getOrThrow()
            tripRepository.finishTrip(workId, 200_080.0, baseTs + 180_000L).getOrThrow()
            val persId = tripRepository.startTrip("Casa", "Mercado", 200_100.0, "PESSOAL", 0.0, "", baseTs + 240_000L).getOrThrow()
            tripRepository.finishTrip(persId, 200_130.0, baseTs + 300_000L).getOrThrow()
            fuelRepository.addFuelEntry(fuel(odometer = 200_180.0, timestamp = baseTs + 360_000L))
        }

        val vm = createTripViewModel()
        mountTripManagement(vm)
        navigateToGraficos()

        composeRule.onNodeWithTag("chart_group1_personal_segment_btn").performScrollTo().performClick()
        composeRule.waitForIdle()

        // Total 180 km = 60 km trabalho + 120 km pessoal (90 km residual automático + 30 km explícito, SEM somar 120 + 30)
        composeRule.onNodeWithTag("sheet_personal_total_km").assertTextContains("120,0 km", substring = true)
        composeRule.onNodeWithTag("sheet_personal_auto_residual_km").assertTextContains("90,0 km", substring = true)
        composeRule.onNodeWithTag("sheet_personal_explicit_km").assertTextContains("30,0 km", substring = true)
        composeRule.onNodeWithTag("sheet_personal_no_double_count_note").assertIsDisplayed()
    }

    @Test
    fun stage2d_05_clippedWorkSegmentsAreIdentifiedDistinctlyFromCompleteAndInProgress() {
        val day1Ts = daysAgoAt(10, 8, 0)
        val boundaryTs = daysAgoAt(5, 0, 0)
        val insideTs = daysAgoAt(2, 12, 0)

        val vehicle = Vehicle(
            id = 1L,
            brand = "AUTOVEX",
            model = "GT",
            year = 2026,
            plate = "AVX-2026",
            initialOdometer = 100_000.0,
            currentOdometer = 100_350.0,
            createdAt = day1Ts
        )
        val fuels = listOf(
            fuel(id = 1L, odometer = 100_000.0, timestamp = day1Ts),
            fuel(id = 2L, odometer = 100_100.0, timestamp = boundaryTs + 60_000L),
            fuel(id = 3L, odometer = 100_300.0, timestamp = insideTs)
        )
        val crossingTrip = TripEntryEntity(
            id = 10L,
            startTimestamp = boundaryTs - 3_600_000L,
            endTimestamp = boundaryTs + 3_600_000L,
            origin = "Base",
            destination = "Filial Recortada",
            startOdometer = 100_060.0,
            endOdometer = 100_140.0, // 80 km originais -> 40 km dentro da janela 100.100..100.300
            purpose = "TRABALHO",
            ratePerKm = 1.0
        )
        val completeTrip = TripEntryEntity(
            id = 12L,
            startTimestamp = insideTs - 3_600_000L,
            endTimestamp = insideTs - 1_800_000L,
            origin = "Centro",
            destination = "Cliente Completo",
            startOdometer = 100_200.0,
            endOdometer = 100_250.0, // 50 km completos dentro de 100.100..100.300
            purpose = "TRABALHO",
            ratePerKm = 1.0
        )
        val openIntervalTrip = TripEntryEntity(
            id = 11L,
            startTimestamp = insideTs + 60_000L,
            endTimestamp = insideTs + 120_000L,
            origin = "Filial",
            destination = "Cliente Aberto",
            startOdometer = 100_310.0,
            endOdometer = 100_340.0, // 30 km dentro do intervalo em andamento (100.300 -> 100.350)
            purpose = "TRABALHO",
            ratePerKm = 1.0
        )
        val trips = listOf(crossingTrip, completeTrip, openIntervalTrip)

        val full = MileageReconciliationEngine.reconcile(vehicle, fuels, trips)
        val customStart = boundaryTs + 1L
        val customEnd = System.currentTimeMillis() + 60_000L
        val periodReconciled = MileageReconciliationEngine.reconcileForPeriod(
            fullResult = full,
            tripEntries = trips,
            rangeStartMs = customStart,
            rangeEndMs = customEnd
        )
        val filterState = TripFilterState(
            period = TripPeriodFilter.CUSTOM,
            customStartMs = customStart,
            customEndMs = customEnd
        )
        val enriched = TripAnalyticsEngine.enrichTrips(trips, emptyList(), emptyList())
        val bundle = TripAnalyticsEngine.buildChartsBundle(
            filteredItems = enriched,
            allEnrichedItems = enriched,
            fuelEntries = fuels,
            reconciliation = periodReconciled
        )
        val uiState = TripUiState(
            enrichedTrips = enriched,
            filteredTrips = enriched,
            filterState = filterState,
            mileageReconciliation = full,
            filteredMileageReconciliation = periodReconciled,
            chartsBundle = bundle,
            isLoading = false
        )

        composeRule.setContent {
            AutovexTheme(motionEnabledOverride = false) {
                TripChartsSection(
                    uiState = uiState,
                    onSelectChartBar = {},
                    onOpenTripDetail = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("chart_group1_work_segment_btn").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("sheet_reconciled_work").assertIsDisplayed()
        // Segmento #10 deve estar marcado como RECORTADO com 40,0 km considerados (de 80,0 km originais)
        composeRule.onNodeWithTag("sheet_work_list").performScrollToNode(hasText("RECORTADO", substring = true))
        composeRule.onNodeWithText("RECORTADO", substring = true).assertIsDisplayed()
        composeRule.onNodeWithTag("sheet_work_list").performScrollToNode(hasText("40,0 km de 80,0 km originais", substring = true))
        composeRule.onNodeWithText("40,0 km de 80,0 km originais", substring = true).assertIsDisplayed()
        // Segmento #12 deve estar marcado como COMPLETO
        composeRule.onNodeWithTag("sheet_work_list").performScrollToNode(hasText("COMPLETO", substring = true))
        composeRule.onNodeWithText("COMPLETO", substring = true).assertIsDisplayed()
        composeRule.onNodeWithTag("sheet_work_list").performScrollToNode(hasTestTag("sheet_work_trip_item_12"))
        composeRule.onNodeWithTag("sheet_work_trip_item_12").assertTextContains("Cliente Completo", substring = true)
        // Segmento #11 está no intervalo em andamento
        composeRule.onNodeWithTag("sheet_work_list").performScrollToNode(hasText("EM ANDAMENTO", substring = true))
        composeRule.onNodeWithText("EM ANDAMENTO", substring = true).assertIsDisplayed()
        composeRule.onNodeWithTag("sheet_work_list").performScrollToNode(hasTestTag("sheet_work_trip_item_11"))
        composeRule.onNodeWithTag("sheet_work_trip_item_11").assertTextContains("Cliente Aberto", substring = true)
    }

    @Test
    fun stage2d_06_filteredPeriodIsRespectedAndPreservedAfterClosingSheet() {
        val oldTs = daysAgoAt(45, 9, 0)
        val todayTs = todayAt(9, 0)
        seedVehicle(initialOdometer = 200_000.0, currentOdometer = 200_000.0, createdAt = oldTs)
        runBlocking {
            fuelRepository.addFuelEntry(fuel(odometer = 200_000.0, timestamp = oldTs + 60_000L))
            fuelRepository.addFuelEntry(fuel(odometer = 200_100.0, timestamp = oldTs + 120_000L))
            val workId = tripRepository.startTrip("Base", "Cliente Hoje", 200_120.0, "TRABALHO", 1.2, "", todayTs + 60_000L).getOrThrow()
            tripRepository.finishTrip(workId, 200_180.0, todayTs + 120_000L).getOrThrow()
            fuelRepository.addFuelEntry(fuel(odometer = 200_280.0, timestamp = todayTs + 240_000L))
        }

        val vm = createTripViewModel()
        mountTripManagement(vm)
        navigateToGraficos()

        // Aplica filtro DAY ("Hoje") -> 180 km total (60 trabalho / 120 pessoal), excluindo os 100 km de 45 dias atrás
        vm.setPeriodFilter(TripPeriodFilter.DAY)
        composeRule.waitUntil(5000) {
            runCatching {
                composeRule.onNodeWithTag("chart_group1_total_km").assertTextContains("180,0 km", substring = true)
                true
            }.getOrDefault(false)
        }

        composeRule.onNodeWithTag("chart_group1_personal_segment_btn").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("sheet_reconciled_personal").assertIsDisplayed()
        composeRule.onNodeWithTag("sheet_personal_header").assertTextContains("Hoje", substring = true)
        composeRule.onNodeWithTag("sheet_personal_total_km").assertTextContains("120,0 km", substring = true)
        composeRule.onNodeWithTag("sheet_personal_share_pct").assertTextContains("180,0 km", substring = true)

        // Fecha sheet e confirma que o filtro DAY foi preservado
        composeRule.onNodeWithTag("btn_close_reconciled_sheet").performClick()
        composeRule.waitForIdle()

        assertEquals(TripPeriodFilter.DAY, vm.uiState.value.filterState.period)
        composeRule.onNodeWithTag("chart_group1_total_km").assertTextContains("180,0 km", substring = true)
    }

    @Test
    fun stage2d_07_noReliableBaseline_showsWarningWithoutDefinitiveKilometersOrFabricatedIntervals() {
        val noBaseline = MileageReconciliationResult(
            hasReliableBaseline = false,
            anomalies = listOf(
                MileageReconciliationAnomaly(
                    type = MileageAnomalyType.NO_RELIABLE_BASELINE,
                    severity = MileageAnomalySeverity.INFO,
                    title = "Sem baseline confiável de odômetro",
                    description = "Cadastre ao menos dois marcos válidos de odômetro para reconciliar a quilometragem."
                )
            )
        )
        val filterState = TripFilterState(period = TripPeriodFilter.WEEK)
        val bundle = TripAnalyticsEngine.buildChartsBundle(
            filteredItems = emptyList(),
            allEnrichedItems = emptyList(),
            fuelEntries = emptyList(),
            reconciliation = noBaseline
        )
        val uiState = TripUiState(
            filterState = filterState,
            mileageReconciliation = noBaseline,
            filteredMileageReconciliation = noBaseline,
            chartsBundle = bundle,
            isLoading = false
        )

        composeRule.setContent {
            AutovexTheme(motionEnabledOverride = false) {
                TripChartsSection(
                    uiState = uiState,
                    onSelectChartBar = {},
                    onOpenTripDetail = {}
                )
            }
        }
        composeRule.waitForIdle()

        // Aviso visível e nenhum seletor de intervalo fabricado
        composeRule.onNodeWithTag("chart_group1_no_baseline").assertIsDisplayed()
        assertTrue(
            composeRule.onAllNodesWithTag("reconciled_intervals_selector").fetchSemanticsNodes().isEmpty()
        )

        // Tocar em PESSOAL abre o sheet de ausência de baseline (nunca exibe km reconciliado definitivo)
        composeRule.onNodeWithTag("chart_group1_personal_segment_btn").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("sheet_no_reliable_baseline").assertIsDisplayed()
        composeRule.onNodeWithText("Sem baseline confiável de odômetro neste período", substring = true).assertIsDisplayed()
        assertTrue(
            composeRule.onAllNodesWithTag("sheet_reconciled_personal").fetchSemanticsNodes().isEmpty()
        )
    }

    @Test
    fun stage2d_08_missingIntervalMetadata_showsUnavailableIndicatorsWithoutInventingData() {
        val startCp = MileageCheckpoint(
            odometerKm = 50_000.0,
            timestampMs = 0L, // Data ausente
            source = MileageCheckpointSource.FUEL_FULL,
            sourceRecordId = null // ID de origem ausente
        )
        val endCp = MileageCheckpoint(
            odometerKm = 50_100.0,
            timestampMs = 0L, // Data ausente
            source = MileageCheckpointSource.VEHICLE_CURRENT,
            sourceRecordId = null
        )
        val interval = ReconciledMileageInterval(
            index = 1,
            startCheckpoint = startCp,
            endCheckpoint = endCp,
            startOdometer = 50_000.0,
            endOdometer = 50_100.0,
            startTimestampMs = 0L,
            endTimestampMs = 0L,
            totalKm = 100.0,
            workKm = 25.0,
            personalKm = 75.0,
            explicitPersonalTripsKm = 0.0,
            workSegments = listOf(
                WorkMileageSegment(
                    tripIds = listOf(999L), // Viagem ausente da lista enrichedTrips
                    startOdometer = 50_010.0,
                    endOdometer = 50_035.0,
                    clippedKm = 25.0
                )
            ),
            isOpenCurrentInterval = true
        )
        val result = MileageReconciliationResult(
            hasReliableBaseline = true,
            baselineStartOdometer = 50_000.0,
            baselineEndOdometer = 50_100.0,
            checkpoints = listOf(startCp, endCp),
            intervals = listOf(interval),
            totalKm = 100.0,
            workKm = 25.0,
            personalKm = 75.0,
            workPercentage = 25.0,
            personalPercentage = 75.0,
            validWorkTripsCount = 1
        )
        val filterState = TripFilterState(period = TripPeriodFilter.ALL)
        val bundle = TripAnalyticsEngine.buildChartsBundle(
            filteredItems = emptyList(),
            allEnrichedItems = emptyList(),
            fuelEntries = emptyList(),
            reconciliation = result
        )
        val uiState = TripUiState(
            enrichedTrips = emptyList(),
            filteredTrips = emptyList(),
            filterState = filterState,
            mileageReconciliation = result,
            filteredMileageReconciliation = result,
            chartsBundle = bundle,
            isLoading = false
        )

        composeRule.setContent {
            AutovexTheme(motionEnabledOverride = false) {
                TripChartsSection(
                    uiState = uiState,
                    onSelectChartBar = {},
                    onOpenTripDetail = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("reconciled_interval_item_1").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("sheet_reconciled_interval").assertIsDisplayed()
        composeRule.onNodeWithTag("sheet_interval_start_time").assertTextContains("Data e hora indisponíveis", substring = true)
        composeRule.onNodeWithTag("sheet_interval_end_time").assertTextContains("Data e hora indisponíveis", substring = true)
        composeRule.onNodeWithTag("sheet_interval_start_source").assertTextContains("ID do abastecimento indisponível", substring = true)
        composeRule.onNodeWithTag("sheet_interval_list").performScrollToNode(hasTestTag("sheet_work_trip_missing_999"))
        composeRule.onNodeWithTag("sheet_work_trip_missing_999").assertTextContains("Viagem #999", substring = true)
        composeRule.onNodeWithTag("sheet_work_trip_missing_999").assertTextContains("indisponíveis", substring = true)
    }
}
