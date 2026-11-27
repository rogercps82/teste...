package com.example.features.charts

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.datastore.PreferencesManager
import com.example.data.repository.FuelRepositoryImpl
import com.example.data.repository.MaintenanceRepositoryImpl
import com.example.data.repository.VehicleRepositoryImpl
import com.example.database.AutovexDatabase
import com.example.database.entity.FuelEntryEntity
import com.example.database.entity.MaintenanceEntryEntity
import com.example.database.entity.VehicleEntity
import com.example.domain.model.ChartPeriodFilter
import com.example.domain.model.ChartsAdvancedAnalytics
import com.example.domain.model.ChartsDomainUtils
import com.example.domain.model.ChartsSectionTab
import com.example.domain.model.ConsumptionTrend
import com.example.domain.model.FuelCalculationUtils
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
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class ChartsDomainUtilsAndViewModelTest {

    private val testDispatcher = UnconfinedTestDispatcher()
    private lateinit var context: Context
    private lateinit var database: AutovexDatabase
    private lateinit var fuelRepository: FuelRepositoryImpl
    private lateinit var maintenanceRepository: MaintenanceRepositoryImpl
    private lateinit var vehicleRepository: VehicleRepositoryImpl
    private lateinit var chartsViewModel: ChartsViewModel

    private val dayMs = 24L * 60L * 60L * 1000L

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
                    plate = "AVX-9999",
                    fuelType = "Flex",
                    tankCapacityLiters = 55.0,
                    initialOdometer = 10000.0,
                    currentOdometer = 10000.0
                )
            )
        }
        fuelRepository = FuelRepositoryImpl(database)
        maintenanceRepository = MaintenanceRepositoryImpl(database)
        vehicleRepository = VehicleRepositoryImpl(database, prefs)
        chartsViewModel = ChartsViewModel(fuelRepository, maintenanceRepository, vehicleRepository)
    }

    @After
    fun tearDown() {
        database.close()
        Dispatchers.resetMain()
    }

    private suspend fun awaitState(predicate: (ChartsUiState) -> Boolean = { true }): ChartsUiState =
        withTimeout(5_000L) {
            chartsViewModel.uiState.first { !it.isLoading && predicate(it) }
        }

    @Test
    fun buildCockpitMiniCharts_returnsRealSeriesWithoutFakePoints() {
        val singleEntry = listOf(
            FuelEntryEntity(id = 1L, timestamp = 1_700_000_000_000L, odometer = 10000.0, liters = 40.0, pricePerLiter = 5.5, totalPrice = 220.0, fuelType = "Gasolina Comum", isFullTank = true)
        )
        val miniSingle = ChartsDomainUtils.buildCockpitMiniCharts(singleEntry, emptyList())
        assertEquals(1, miniSingle.accumulatedSpentSeries.size)
        assertEquals(0, miniSingle.consumptionKmLSeries.size)

        val entries = listOf(
            FuelEntryEntity(id = 1L, timestamp = 1_700_000_000_000L, odometer = 10000.0, liters = 40.0, pricePerLiter = 5.0, totalPrice = 200.0, fuelType = "Gasolina Comum", isFullTank = true),
            FuelEntryEntity(id = 2L, timestamp = 1_700_500_000_000L, odometer = 10400.0, liters = 40.0, pricePerLiter = 5.5, totalPrice = 220.0, fuelType = "Gasolina Comum", isFullTank = true),
            FuelEntryEntity(id = 3L, timestamp = 1_701_000_000_000L, odometer = 11000.0, liters = 50.0, pricePerLiter = 6.0, totalPrice = 300.0, fuelType = "Gasolina Comum", isFullTank = true)
        )
        val miniMulti = ChartsDomainUtils.buildCockpitMiniCharts(entries, emptyList())
        assertEquals(listOf(200.0, 420.0, 720.0), miniMulti.accumulatedSpentSeries)
        assertEquals(listOf(10.0, 12.0), miniMulti.consumptionKmLSeries)
        assertEquals(listOf(0.55, 0.50), miniMulti.costPerKmSeries)
        assertEquals(listOf(5.0, 5.5, 6.0), miniMulti.pricePerLiterSeries)
        assertEquals(listOf(10000.0, 10400.0, 11000.0), miniMulti.odometerSeries)
    }

    @Test
    fun buildChartsReport_filtersPeriodsProperlyAndExcludesIncompleteCycles() {
        val now = 1_710_000_000_000L
        val fuelEntries = listOf(
            FuelEntryEntity(id = 1L, timestamp = now - 60L * dayMs, odometer = 10000.0, liters = 40.0, pricePerLiter = 5.0, totalPrice = 200.0, fuelType = "Gasolina Comum", isFullTank = true),
            FuelEntryEntity(id = 2L, timestamp = now - 20L * dayMs, odometer = 10500.0, liters = 50.0, pricePerLiter = 5.5, totalPrice = 275.0, fuelType = "Gasolina Comum", isFullTank = true),
            FuelEntryEntity(id = 3L, timestamp = now - 3L * dayMs, odometer = 11100.0, liters = 50.0, pricePerLiter = 6.0, totalPrice = 300.0, fuelType = "Gasolina Comum", isFullTank = true),
            FuelEntryEntity(id = 4L, timestamp = now - 1L * dayMs, odometer = 11250.0, liters = 15.0, pricePerLiter = 6.1, totalPrice = 91.5, fuelType = "Gasolina Comum", isFullTank = false)
        )
        val maintenanceEntries = listOf(
            MaintenanceEntryEntity(id = 10L, planId = 1L, planItemKey = "OIL", title = "Óleo", serviceType = "PREVENTIVE", timestamp = now - 5L * dayMs, odometer = 11050.0, cost = 350.0)
        )

        val report7d = ChartsDomainUtils.buildChartsReport(
            fuelEntries = fuelEntries,
            maintenanceEntries = maintenanceEntries,
            filter = ChartPeriodFilter.LAST_7_DAYS,
            nowMs = now
        )
        assertEquals(2, report7d.fuelSpendPoints.size)
        assertEquals(391.5, report7d.periodTotalFuelSpent, 0.001)
        assertEquals(1, report7d.consumptionKmLPoints.size)
        assertEquals(12.0, report7d.consumptionKmLPoints.first().value, 0.001)
        assertEquals(1, report7d.maintenanceSpendPoints.size)
        assertEquals(350.0, report7d.periodTotalMaintenanceSpent, 0.001)

        val report30d = ChartsDomainUtils.buildChartsReport(
            fuelEntries = fuelEntries,
            maintenanceEntries = maintenanceEntries,
            filter = ChartPeriodFilter.LAST_30_DAYS,
            nowMs = now
        )
        assertEquals(2, report30d.consumptionKmLPoints.size)
        assertEquals(3, report30d.fuelSpendPoints.size)

        val report90d = ChartsDomainUtils.buildChartsReport(
            fuelEntries = fuelEntries,
            maintenanceEntries = maintenanceEntries,
            filter = ChartPeriodFilter.LAST_90_DAYS,
            nowMs = now
        )
        assertEquals(4, report90d.fuelSpendPoints.size)
        assertEquals(2, report90d.consumptionKmLPoints.size)

        val customReport = ChartsDomainUtils.buildChartsReport(
            fuelEntries = fuelEntries,
            maintenanceEntries = maintenanceEntries,
            filter = ChartPeriodFilter.CUSTOM,
            customStartMs = now - 25L * dayMs,
            customEndMs = now - 2L * dayMs,
            nowMs = now
        )
        assertEquals(2, customReport.fuelSpendPoints.size)
        assertEquals(2, customReport.consumptionKmLPoints.size)
        assertNotNull(customReport.periodAvgPricePerLiter)
    }

    @Test
    fun fuelComparison_neverUses70PercentShortcutAndDistinguishesPricePerLiterFromRealCostPerKm() {
        val now = 1_710_000_000_000L
        val entries = listOf(
            // Gasolina Comum: R$ 6,00/L -> 2 ciclos puros de 13,0 km/L -> R$ 0,4615/km
            FuelEntryEntity(id = 1L, timestamp = now - 25L * dayMs, odometer = 10000.0, liters = 40.0, pricePerLiter = 6.0, totalPrice = 240.0, fuelType = "Gasolina Comum", gasStation = "Posto Alpha", isFullTank = true),
            FuelEntryEntity(id = 2L, timestamp = now - 20L * dayMs, odometer = 10520.0, liters = 40.0, pricePerLiter = 6.0, totalPrice = 240.0, fuelType = "Gasolina Comum", gasStation = "Posto Alpha", isFullTank = true),
            FuelEntryEntity(id = 3L, timestamp = now - 15L * dayMs, odometer = 11040.0, liters = 40.0, pricePerLiter = 6.0, totalPrice = 240.0, fuelType = "Gasolina Comum", gasStation = "Posto Alpha", isFullTank = true),
            // Transição -> ciclo misto (Gasolina -> Etanol) NÃO entra em nenhum dos dois
            // Etanol: R$ 3,90/L (65% da gasolina, abaixo de 70%!), porém faz apenas 6,0 km/L -> R$ 0,65/km (MAIS CARO por km!)
            FuelEntryEntity(id = 4L, timestamp = now - 10L * dayMs, odometer = 11400.0, liters = 40.0, pricePerLiter = 3.9, totalPrice = 156.0, fuelType = "Etanol", gasStation = "Posto Alpha", isFullTank = true),
            FuelEntryEntity(id = 5L, timestamp = now - 6L * dayMs, odometer = 11640.0, liters = 40.0, pricePerLiter = 3.9, totalPrice = 156.0, fuelType = "Etanol", gasStation = "Posto Alpha", isFullTank = true),
            FuelEntryEntity(id = 6L, timestamp = now - 2L * dayMs, odometer = 11880.0, liters = 40.0, pricePerLiter = 3.9, totalPrice = 156.0, fuelType = "Etanol", gasStation = "Posto Alpha", isFullTank = true)
        )

        val cycles = FuelCalculationUtils.analyzeConsumptionCycles(entries).completedCycles
        assertEquals(5, cycles.size) // #1,#2 Gasolina, #3 Misto, #4,#5 Etanol
        val range = ChartsDomainUtils.resolveDateRange(ChartPeriodFilter.LAST_30_DAYS, nowMs = now)

        val comparison = ChartsAdvancedAnalytics.buildFuelComparisonReport(
            allEntries = entries,
            completedCycles = cycles,
            selectedFuels = listOf("Gasolina Comum", "Etanol"),
            range = range
        )

        // Etanol tem menor R$/L, mas Gasolina Comum tem menor R$/km real!
        assertEquals("Etanol", comparison.lowestPriceFuelName)
        assertEquals("Gasolina Comum", comparison.bestEconomicFuelName)
        assertEquals("Gasolina Comum", comparison.bestConsumptionFuelName)
        assertTrue(comparison.hasDefinitiveWinnerSample)

        val gasMetrics = comparison.metrics.first { it.fuelName == "Gasolina Comum" }
        val ethMetrics = comparison.metrics.first { it.fuelName == "Etanol" }
        assertEquals(2, gasMetrics.validCyclesCount)
        assertEquals(1, gasMetrics.mixedCyclesExcludedCount)
        assertEquals(13.0, gasMetrics.avgKmPerLiter!!, 0.001)
        assertEquals(240.0 / 520.0, gasMetrics.costPerKm!!, 0.001)
        assertTrue(gasMetrics.isBestEconomic)

        assertEquals(2, ethMetrics.validCyclesCount)
        assertEquals(1, ethMetrics.mixedCyclesExcludedCount)
        assertEquals(6.0, ethMetrics.avgKmPerLiter!!, 0.001)
        assertEquals(156.0 / 240.0, ethMetrics.costPerKm!!, 0.001)
        assertFalse(ethMetrics.isBestEconomic)
        assertTrue((ethMetrics.costDiffVsBestPercent ?: 0.0) > 30.0)
    }

    @Test
    fun stationPerformance_classifiesMixedStationCyclesAndUnknownStationsProperly() {
        val now = 1_710_000_000_000L
        val entries = listOf(
            // Posto Alpha: 2 ciclos puros (12.0 km/L)
            FuelEntryEntity(id = 1L, timestamp = now - 25L * dayMs, odometer = 10000.0, liters = 40.0, pricePerLiter = 5.5, totalPrice = 220.0, fuelType = "Gasolina Comum", gasStation = "Posto Alpha", isFullTank = true),
            FuelEntryEntity(id = 2L, timestamp = now - 20L * dayMs, odometer = 10480.0, liters = 40.0, pricePerLiter = 5.5, totalPrice = 220.0, fuelType = "Gasolina Comum", gasStation = "Posto Alpha", isFullTank = true),
            FuelEntryEntity(id = 3L, timestamp = now - 15L * dayMs, odometer = 10960.0, liters = 40.0, pricePerLiter = 5.5, totalPrice = 220.0, fuelType = "Gasolina Comum", gasStation = "Posto Alpha", isFullTank = true),
            // Ciclo #3 cruza Posto Alpha -> Posto Beta = CICLO COM POSTOS MISTOS (NÃO atribuído!)
            FuelEntryEntity(id = 4L, timestamp = now - 10L * dayMs, odometer = 11360.0, liters = 40.0, pricePerLiter = 5.2, totalPrice = 208.0, fuelType = "Gasolina Comum", gasStation = "Posto Beta", isFullTank = true),
            // Ciclo #4 e #5 sem posto informado -> POSTO NÃO INFORMADO
            FuelEntryEntity(id = 5L, timestamp = now - 8L * dayMs, odometer = 11700.0, liters = 35.0, pricePerLiter = 5.1, totalPrice = 178.5, fuelType = "Gasolina Comum", gasStation = "", isFullTank = true),
            FuelEntryEntity(id = 6L, timestamp = now - 4L * dayMs, odometer = 12050.0, liters = 35.0, pricePerLiter = 5.1, totalPrice = 178.5, fuelType = "Gasolina Comum", gasStation = "   ", isFullTank = true),
            FuelEntryEntity(id = 7L, timestamp = now - 2L * dayMs, odometer = 12400.0, liters = 35.0, pricePerLiter = 5.1, totalPrice = 178.5, fuelType = "Gasolina Comum", gasStation = "", isFullTank = true)
        )

        val cycles = FuelCalculationUtils.analyzeConsumptionCycles(entries).completedCycles
        val range = ChartsDomainUtils.resolveDateRange(ChartPeriodFilter.LAST_30_DAYS, nowMs = now)

        val stationReport = ChartsAdvancedAnalytics.buildStationComparisonReport(
            allEntries = entries,
            completedCycles = cycles,
            range = range
        )

        // Ciclos #3 (Alpha->Beta) e #4 (Beta->POSTO NÃO INFORMADO) são mistos = 2 ciclos mistos
        assertEquals(2, stationReport.mixedStationCycles.size)

        val alpha = stationReport.stations.first { it.stationName == "Posto Alpha" }
        assertEquals(3, alpha.refuelCount)
        assertEquals(2, alpha.validCyclesCount)
        assertEquals(12.0, alpha.avgKmPerLiter!!, 0.001)

        val beta = stationReport.stations.first { it.stationName == "Posto Beta" }
        assertEquals(1, beta.refuelCount)
        assertEquals(0, beta.validCyclesCount)
        assertNull(beta.avgKmPerLiter)
        assertNull(beta.costPerKm)

        val unknown = stationReport.stations.first { it.stationName == ChartsAdvancedAnalytics.UNKNOWN_STATION_LABEL }
        assertEquals(3, unknown.refuelCount)
        assertEquals(2, unknown.validCyclesCount) // Apenas #5->#6 e #6->#7 puros sem posto
        assertEquals(10.0, unknown.avgKmPerLiter!!, 0.001)
    }

    @Test
    fun combinableFiltersAndPeriodComparison_preserveIntegrityAndComputeDeltas() {
        val now = 1_710_000_000_000L
        val entries = listOf(
            // 60d..40d atrás: Gasolina Podium (combustível customizado) no Posto X -> 10.0 km/L
            FuelEntryEntity(id = 1L, timestamp = now - 60L * dayMs, odometer = 10000.0, liters = 40.0, pricePerLiter = 7.0, totalPrice = 280.0, fuelType = "Gasolina Podium", gasStation = "Posto X", isFullTank = true),
            FuelEntryEntity(id = 2L, timestamp = now - 45L * dayMs, odometer = 10400.0, liters = 40.0, pricePerLiter = 7.0, totalPrice = 280.0, fuelType = "Gasolina Podium", gasStation = "Posto X", isFullTank = true),
            // 20d..5d atrás: Gasolina Podium no Posto X -> 12.0 km/L
            FuelEntryEntity(id = 3L, timestamp = now - 20L * dayMs, odometer = 10880.0, liters = 40.0, pricePerLiter = 7.2, totalPrice = 288.0, fuelType = "Gasolina Podium", gasStation = "Posto X", isFullTank = true),
            FuelEntryEntity(id = 4L, timestamp = now - 5L * dayMs, odometer = 11360.0, liters = 40.0, pricePerLiter = 7.2, totalPrice = 288.0, fuelType = "Gasolina Podium", gasStation = "Posto X", isFullTank = true)
        )

        // Filtro combinado: LAST_30_DAYS + "Gasolina Podium" + "Posto X"
        val combinedReport = ChartsDomainUtils.buildChartsReport(
            fuelEntries = entries,
            maintenanceEntries = emptyList(),
            filter = ChartPeriodFilter.LAST_30_DAYS,
            fuelFilter = "Gasolina Podium",
            stationFilter = "Posto X",
            nowMs = now
        )
        assertEquals(2, combinedReport.fuelSpendPoints.size)
        assertEquals(2, combinedReport.consumptionKmLPoints.size)
        assertEquals(12.0, combinedReport.periodRealKmL!!, 0.001)
        assertEquals(576.0, combinedReport.periodTotalFuelSpent, 0.001)

        // Comparação entre períodos para Gasolina Podium: LAST_30_DAYS (12.0 km/L) vs LAST_90_DAYS ((400+480+480)/120 = 11.333 km/L)
        val cycles = FuelCalculationUtils.analyzeConsumptionCycles(entries).completedCycles
        val periodReport = ChartsAdvancedAnalytics.buildPeriodComparisonReport(
            allEntries = entries,
            completedCycles = cycles,
            fuelFilter = "Gasolina Podium",
            stationFilter = "Posto X",
            periodA = ChartPeriodFilter.LAST_30_DAYS,
            periodB = ChartPeriodFilter.LAST_90_DAYS,
            nowMs = now
        )
        assertEquals(12.0, periodReport.periodARow?.avgKmPerLiter!!, 0.001)
        assertEquals(1360.0 / 120.0, periodReport.periodBRow?.avgKmPerLiter!!, 0.001)
        assertTrue((periodReport.delta?.kmPerLiterDeltaPercent ?: 0.0) > 0.0)
    }

    @Test
    fun bestResultsRankings_requireMinimumSampleSizeAndReturnInsufficientDataMessageWhenIsolated() {
        val now = 1_710_000_000_000L
        val range = ChartsDomainUtils.resolveDateRange(ChartPeriodFilter.LAST_30_DAYS, nowMs = now)

        // Apenas 1 ciclo isolado (2 abastecimentos de tipos diferentes -> 0 ciclos puros, apenas 1 por combustível)
        val singleCycleEntries = listOf(
            FuelEntryEntity(id = 1L, timestamp = now - 10L * dayMs, odometer = 10000.0, liters = 40.0, pricePerLiter = 5.5, totalPrice = 220.0, fuelType = "Gasolina Comum", gasStation = "Posto A", isFullTank = true),
            FuelEntryEntity(id = 2L, timestamp = now - 5L * dayMs, odometer = 10440.0, liters = 40.0, pricePerLiter = 5.5, totalPrice = 220.0, fuelType = "Gasolina Comum", gasStation = "Posto A", isFullTank = true)
        )
        val singleCycles = FuelCalculationUtils.analyzeConsumptionCycles(singleCycleEntries).completedCycles
        assertEquals(1, singleCycles.size)

        val insufficientRankings = ChartsAdvancedAnalytics.buildBestResultsRankings(
            allEntries = singleCycleEntries,
            completedCycles = singleCycles,
            range = range,
            nowMs = now
        )

        // Com apenas 1 ciclo, consumo/custo-km/posto/período NÃO podem proclamar vencedor absoluto
        assertFalse(insufficientRankings.lowestCostPerKmFuel.hasSufficientSample)
        assertEquals(ChartsAdvancedAnalytics.INSUFFICIENT_RANKING_DATA, insufficientRankings.lowestCostPerKmFuel.emptyOrInsufficientMessage)
        assertFalse(insufficientRankings.bestConsumptionFuel.hasSufficientSample)
        assertEquals(ChartsAdvancedAnalytics.INSUFFICIENT_RANKING_DATA, insufficientRankings.bestConsumptionFuel.emptyOrInsufficientMessage)
        assertFalse(insufficientRankings.bestProvenStation.hasSufficientSample)
        assertEquals(ChartsAdvancedAnalytics.INSUFFICIENT_RANKING_DATA, insufficientRankings.bestProvenStation.emptyOrInsufficientMessage)
        assertFalse(insufficientRankings.bestYieldPeriod.hasSufficientSample)
        assertEquals(ChartsAdvancedAnalytics.INSUFFICIENT_RANKING_DATA, insufficientRankings.bestYieldPeriod.emptyOrInsufficientMessage)
        // Mas há 2 abastecimentos para preço médio/L -> >= MIN_ENTRIES_FOR_PRICE_RANKING
        assertTrue(insufficientRankings.lowestAvgPricePerLiter.hasSufficientSample)
        assertEquals(2, insufficientRankings.lowestAvgPricePerLiter.sampleCount)

        // Agora com >= 2 ciclos válidos (3 abastecimentos no mesmo posto e combustível)
        val sufficientEntries = singleCycleEntries + FuelEntryEntity(
            id = 3L, timestamp = now - 2L * dayMs, odometer = 10920.0, liters = 40.0, pricePerLiter = 5.4, totalPrice = 216.0, fuelType = "Gasolina Comum", gasStation = "Posto A", isFullTank = true
        )
        val sufficientCycles = FuelCalculationUtils.analyzeConsumptionCycles(sufficientEntries).completedCycles
        val sufficientRankings = ChartsAdvancedAnalytics.buildBestResultsRankings(
            allEntries = sufficientEntries,
            completedCycles = sufficientCycles,
            range = range,
            nowMs = now
        )
        assertTrue(sufficientRankings.lowestCostPerKmFuel.hasSufficientSample)
        assertEquals("Gasolina Comum", sufficientRankings.lowestCostPerKmFuel.winnerName)
        assertEquals(2, sufficientRankings.lowestCostPerKmFuel.sampleCount)
        assertTrue(sufficientRankings.bestProvenStation.hasSufficientSample)
        assertEquals("Posto A", sufficientRankings.bestProvenStation.winnerName)
        assertEquals(2, sufficientRankings.bestProvenStation.sampleCount)
        assertTrue(sufficientRankings.bestYieldPeriod.hasSufficientSample)
    }

    @Test
    fun chartsViewModel_updatesReactivelyOnAddEditDeleteAndFilterSwitches() = runBlocking {
        val job = launch(testDispatcher) { chartsViewModel.uiState.collect {} }

        val emptyState = awaitState()
        assertTrue(emptyState.report.fuelSpendPoints.isEmpty())
        assertNull(emptyState.report.periodRealKmL)

        val now = System.currentTimeMillis()
        val id1 = fuelRepository.addFuelEntry(
            FuelEntryEntity(timestamp = now - 8L * dayMs, odometer = 10000.0, liters = 40.0, pricePerLiter = 5.0, totalPrice = 200.0, fuelType = "Gasolina Comum", gasStation = "Posto Central", isFullTank = true)
        )
        val id2 = fuelRepository.addFuelEntry(
            FuelEntryEntity(timestamp = now - 4L * dayMs, odometer = 10400.0, liters = 40.0, pricePerLiter = 5.5, totalPrice = 220.0, fuelType = "Gasolina Comum", gasStation = "Posto Central", isFullTank = true)
        )
        val id3 = fuelRepository.addFuelEntry(
            FuelEntryEntity(timestamp = now - 1L * dayMs, odometer = 10880.0, liters = 40.0, pricePerLiter = 5.6, totalPrice = 224.0, fuelType = "Gasolina Comum", gasStation = "Posto Central", isFullTank = true)
        )
        database.maintenanceDao().insert(
            MaintenanceEntryEntity(planId = 1L, planItemKey = "BRAKE", title = "Freios", serviceType = "PREVENTIVE", timestamp = now - 1L * dayMs, odometer = 10890.0, cost = 400.0)
        )

        var state = awaitState { it.report.consumptionKmLPoints.size == 2 && it.report.maintenanceSpendPoints.size == 1 }
        assertEquals(11.0, state.report.periodRealKmL!!, 0.001)
        assertEquals(644.0, state.report.periodTotalFuelSpent, 0.001)
        assertEquals(400.0, state.report.periodTotalMaintenanceSpent, 0.001)
        assertTrue(state.advanced.bestResultsRankings.bestProvenStation.hasSufficientSample)
        assertEquals("Posto Central", state.advanced.bestResultsRankings.bestProvenStation.winnerName)

        // Navega abas e aplica filtro combinado
        chartsViewModel.selectSection(ChartsSectionTab.POSTOS)
        chartsViewModel.setFuelFilter("Etanol")
        state = awaitState { it.selectedSection == ChartsSectionTab.POSTOS && it.selectedFuelFilter == "Etanol" }
        assertEquals(0, state.report.fuelSpendPoints.size)

        chartsViewModel.clearCombinedFilters()
        state = awaitState { it.selectedFuelFilter == ChartsAdvancedAnalytics.FILTER_ALL }
        assertEquals(3, state.report.fuelSpendPoints.size)

        // Edição reativa (altera odômetro do 3º abastecimento e verifica recálculo)
        val existing3 = fuelRepository.getEntryById(id3)!!
        fuelRepository.updateFuelEntry(existing3.copy(odometer = 10960.0))
        state = awaitState { it.report.consumptionKmLPoints.lastOrNull()?.value?.let { v -> v > 13.0 } == true }
        assertEquals(14.0, state.report.consumptionKmLPoints.last().value, 0.001)

        // Exclusão reativa
        fuelRepository.deleteFuelEntry(id3)
        state = awaitState { it.report.fuelSpendPoints.size == 2 }
        assertEquals(1, state.report.consumptionKmLPoints.size)
        assertFalse(state.advanced.bestResultsRankings.bestProvenStation.hasSufficientSample)

        // Custom range e CURRENT_YEAR continuam consistentes
        chartsViewModel.setCustomDateRange(now - 60L * dayMs, now - 40L * dayMs)
        state = awaitState { it.selectedFilter == ChartPeriodFilter.CUSTOM }
        assertTrue(state.report.fuelSpendPoints.isEmpty())

        chartsViewModel.setPeriodFilter(ChartPeriodFilter.CURRENT_YEAR)
        state = awaitState { it.selectedFilter == ChartPeriodFilter.CURRENT_YEAR }
        assertEquals(2, state.report.fuelSpendPoints.size)
        assertTrue(id1 > 0 && id2 > 0)

        job.cancel()
    }

    @Test
    fun individualAndStationReports_computeWorstCycleVariationsTrendAndPeriodEvolution() {
        val now = 1_710_000_000_000L
        val entries = listOf(
            // Ciclo 1 (10.0 km/L), Ciclo 2 (12.0 km/L), Ciclo 3 (14.0 km/L) -> tendência IMPROVING!
            FuelEntryEntity(id = 1L, timestamp = now - 55L * dayMs, odometer = 10000.0, liters = 40.0, pricePerLiter = 5.5, totalPrice = 220.0, fuelType = "Gasolina Comum", gasStation = "Posto Ouro", isFullTank = true),
            FuelEntryEntity(id = 2L, timestamp = now - 40L * dayMs, odometer = 10400.0, liters = 40.0, pricePerLiter = 5.5, totalPrice = 220.0, fuelType = "Gasolina Comum", gasStation = "Posto Ouro", isFullTank = true),
            FuelEntryEntity(id = 3L, timestamp = now - 15L * dayMs, odometer = 10880.0, liters = 40.0, pricePerLiter = 5.5, totalPrice = 220.0, fuelType = "Gasolina Comum", gasStation = "Posto Ouro", isFullTank = true),
            FuelEntryEntity(id = 4L, timestamp = now - 2L * dayMs, odometer = 11440.0, liters = 40.0, pricePerLiter = 5.5, totalPrice = 220.0, fuelType = "Gasolina Comum", gasStation = "Posto Ouro", isFullTank = true)
        )
        val cycles = FuelCalculationUtils.analyzeConsumptionCycles(entries).completedCycles
        val range = ChartsDomainUtils.resolveDateRange(ChartPeriodFilter.LAST_90_DAYS, nowMs = now)

        val individual = ChartsAdvancedAnalytics.buildIndividualFuelAnalysisReport(
            allEntries = entries,
            completedCycles = cycles,
            selectedFuel = "Gasolina Comum",
            activeRange = range,
            nowMs = now
        )
        assertEquals(14.0, individual.bestCycleKmPerLiter!!, 0.001)
        assertEquals(10.0, individual.worstCycleKmPerLiter!!, 0.001)
        assertEquals(3, individual.cycleVariations.size)
        assertNull(individual.cycleVariations.first().deltaKmPerLiter)
        assertEquals(2.0, individual.cycleVariations[1].deltaKmPerLiter!!, 0.001)
        assertEquals(ConsumptionTrend.IMPROVING, individual.trendStatus)
        assertTrue((individual.trendDeltaPercent ?: 0.0) > 10.0)

        val stationReport = ChartsAdvancedAnalytics.buildStationComparisonReport(
            allEntries = entries,
            completedCycles = cycles,
            range = range
        )
        val ouro = stationReport.stations.first { it.stationName == "Posto Ouro" }
        assertEquals(14.0, ouro.bestCycleKmPerLiter!!, 0.001)
        assertEquals(10.0, ouro.worstCycleKmPerLiter!!, 0.001)
        assertTrue(ouro.periodYieldEvolution.isNotEmpty())
        assertNotNull(ouro.periodYieldEvolution.first().costPerKm)
    }

    @Test
    fun individualFuelEvaluation_computesPreviousPeriodAndHistoricalDeltasWithObjectiveTextAndInsufficientDataGuard() {
        val now = 1_710_000_000_000L
        // Período anterior (dias -55..-35): 2 ciclos de Etanol a 8.0 km/L, R$ 4.00/L -> R$ 0.50/km
        // Período atual (dias -25..-5): 2 ciclos de Etanol a 10.0 km/L (+25% vs período ant.), R$ 4.00/L -> R$ 0.40/km (-20% custo/km!)
        // Também inclui Gasolina Comum para garantir que não haja mistura entre combustíveis
        val entries = listOf(
            FuelEntryEntity(id = 1L, timestamp = now - 55L * dayMs, odometer = 10000.0, liters = 40.0, pricePerLiter = 4.0, totalPrice = 160.0, fuelType = "Etanol", gasStation = "Posto 1", isFullTank = true),
            FuelEntryEntity(id = 2L, timestamp = now - 45L * dayMs, odometer = 10320.0, liters = 40.0, pricePerLiter = 4.0, totalPrice = 160.0, fuelType = "Etanol", gasStation = "Posto 1", isFullTank = true),
            FuelEntryEntity(id = 3L, timestamp = now - 35L * dayMs, odometer = 10640.0, liters = 40.0, pricePerLiter = 4.0, totalPrice = 160.0, fuelType = "Etanol", gasStation = "Posto 1", isFullTank = true),
            // Ciclo de transição Etanol -> Gasolina (misto) e ciclo de Gasolina pura (não pode contaminar Etanol!)
            FuelEntryEntity(id = 4L, timestamp = now - 32L * dayMs, odometer = 11040.0, liters = 40.0, pricePerLiter = 6.0, totalPrice = 240.0, fuelType = "Gasolina Comum", gasStation = "Posto 1", isFullTank = true),
            FuelEntryEntity(id = 5L, timestamp = now - 28L * dayMs, odometer = 11640.0, liters = 40.0, pricePerLiter = 6.0, totalPrice = 240.0, fuelType = "Gasolina Comum", gasStation = "Posto 1", isFullTank = true),
            // Volta para Etanol no período atual (últimos 30 dias): ciclo #5 é misto Gasolina->Etanol, depois 2 ciclos puros de 10.0 km/L
            FuelEntryEntity(id = 6L, timestamp = now - 20L * dayMs, odometer = 12000.0, liters = 40.0, pricePerLiter = 4.0, totalPrice = 160.0, fuelType = "Etanol", gasStation = "Posto 1", isFullTank = true),
            FuelEntryEntity(id = 7L, timestamp = now - 12L * dayMs, odometer = 12400.0, liters = 40.0, pricePerLiter = 4.0, totalPrice = 160.0, fuelType = "Etanol", gasStation = "Posto 1", isFullTank = true),
            FuelEntryEntity(id = 8L, timestamp = now - 4L * dayMs, odometer = 12800.0, liters = 40.0, pricePerLiter = 4.0, totalPrice = 160.0, fuelType = "Etanol", gasStation = "Posto 1", isFullTank = true)
        )

        val cycles = FuelCalculationUtils.analyzeConsumptionCycles(entries).completedCycles
        val range30d = ChartsDomainUtils.resolveDateRange(ChartPeriodFilter.LAST_30_DAYS, nowMs = now)

        val ethanolEval = ChartsAdvancedAnalytics.buildIndividualFuelAnalysisReport(
            allEntries = entries,
            completedCycles = cycles,
            selectedFuel = "Etanol",
            activeRange = range30d,
            nowMs = now
        )
        assertTrue(ethanolEval.hasReliableEvaluation)
        assertEquals(2, ethanolEval.validCyclesInPeriod)
        assertEquals(1, ethanolEval.mixedCyclesInPeriod)
        assertEquals(10.0, ethanolEval.periodAvgKmPerLiter!!, 0.001)
        assertEquals(9.0, ethanolEval.historicalAvgKmPerLiter!!, 0.001) // (320+320+400+400)/160 = 9.0 km/L
        assertEquals(8.0, ethanolEval.previousPeriodAvgKmPerLiter!!, 0.001)
        assertEquals(25.0, ethanolEval.vsPreviousPeriodKmLPercent!!, 0.1)
        assertEquals(-20.0, ethanolEval.vsPreviousPeriodCostKmPercent!!, 0.1)
        assertTrue((ethanolEval.vsHistoricalKmLPercent ?: 0.0) > 10.0)
        assertTrue(ethanolEval.evaluationHeadline.contains("acima da média histórica", ignoreCase = true))

        // Outro combustível (Diesel S10) com apenas 1 abastecimento -> dados insuficientes sem conclusões inventadas
        val dieselEval = ChartsAdvancedAnalytics.buildIndividualFuelAnalysisReport(
            allEntries = entries + FuelEntryEntity(id = 9L, timestamp = now - 1L * dayMs, odometer = 12900.0, liters = 20.0, pricePerLiter = 6.2, totalPrice = 124.0, fuelType = "Diesel S10", gasStation = "Posto 1", isFullTank = true),
            completedCycles = cycles,
            selectedFuel = "Diesel S10",
            activeRange = range30d,
            nowMs = now
        )
        assertFalse(dieselEval.hasReliableEvaluation)
        assertTrue(dieselEval.evaluationHeadline.contains("insuficientes", ignoreCase = true))
    }

    @Test
    fun fuelAndStationEvaluation_neverRankInsufficientSamplesAndDistinguishPriceFromRealCostPerKm() {
        val now = 1_710_000_000_000L
        val entries = listOf(
            // Posto Barato: menor preço (R$ 5,00/L), 2 ciclos puros de 8,0 km/L -> R$ 0,625/km
            FuelEntryEntity(id = 1L, timestamp = now - 28L * dayMs, odometer = 10000.0, liters = 40.0, pricePerLiter = 5.0, totalPrice = 200.0, fuelType = "Gasolina Comum", gasStation = "Posto Barato", isFullTank = true),
            FuelEntryEntity(id = 2L, timestamp = now - 24L * dayMs, odometer = 10320.0, liters = 40.0, pricePerLiter = 5.0, totalPrice = 200.0, fuelType = "Gasolina Comum", gasStation = "Posto Barato", isFullTank = true),
            FuelEntryEntity(id = 3L, timestamp = now - 20L * dayMs, odometer = 10640.0, liters = 40.0, pricePerLiter = 5.0, totalPrice = 200.0, fuelType = "Gasolina Comum", gasStation = "Posto Barato", isFullTank = true),
            // Posto Eficiente: preço mais alto (R$ 5,60/L), 2 ciclos puros de 14,0 km/L -> R$ 0,40/km (MELHOR R$/KM!)
            FuelEntryEntity(id = 4L, timestamp = now - 15L * dayMs, odometer = 11040.0, liters = 40.0, pricePerLiter = 5.6, totalPrice = 224.0, fuelType = "Gasolina Comum", gasStation = "Posto Eficiente", isFullTank = true),
            FuelEntryEntity(id = 5L, timestamp = now - 10L * dayMs, odometer = 11600.0, liters = 40.0, pricePerLiter = 5.6, totalPrice = 224.0, fuelType = "Gasolina Comum", gasStation = "Posto Eficiente", isFullTank = true),
            FuelEntryEntity(id = 6L, timestamp = now - 5L * dayMs, odometer = 12160.0, liters = 40.0, pricePerLiter = 5.6, totalPrice = 224.0, fuelType = "Gasolina Comum", gasStation = "Posto Eficiente", isFullTank = true),
            // Posto Novato: apenas 1 ciclo puro (2 abastecimentos), 16,0 km/L -> NÃO pode vencer ranking!
            FuelEntryEntity(id = 7L, timestamp = now - 3L * dayMs, odometer = 12560.0, liters = 25.0, pricePerLiter = 5.9, totalPrice = 147.5, fuelType = "Gasolina Comum", gasStation = "Posto Novato", isFullTank = true),
            FuelEntryEntity(id = 8L, timestamp = now - 1L * dayMs, odometer = 12960.0, liters = 25.0, pricePerLiter = 5.9, totalPrice = 147.5, fuelType = "Gasolina Comum", gasStation = "Posto Novato", isFullTank = true)
        )

        val cycles = FuelCalculationUtils.analyzeConsumptionCycles(entries).completedCycles
        val range30d = ChartsDomainUtils.resolveDateRange(ChartPeriodFilter.LAST_30_DAYS, nowMs = now)

        val stationReport = ChartsAdvancedAnalytics.buildStationComparisonReport(
            allEntries = entries,
            completedCycles = cycles,
            range = range30d,
            fuelFilter = "Gasolina Comum",
            stationFilter = ChartsAdvancedAnalytics.FILTER_ALL
        )
        assertTrue(stationReport.hasSufficientSampleForWinner)
        assertEquals("Posto Eficiente", stationReport.bestEfficiencyStation)
        assertEquals("Posto Eficiente", stationReport.lowestCostPerKmStation)
        assertEquals("Posto Barato", stationReport.lowestAvgPriceStation)
        assertTrue(stationReport.verdictMessage.contains("Posto Eficiente"))
        assertTrue(stationReport.verdictMessage.contains("Posto Barato"))

        val novato = stationReport.stations.first { it.stationName == "Posto Novato" }
        assertEquals(1, novato.validCyclesCount)
        assertFalse(novato.isBestEfficiency)
        assertFalse(novato.isLowestCostPerKm)
        assertTrue(novato.reliabilityNote.contains("preliminar", ignoreCase = true))

        // Filtro específico de posto: apenas Posto Novato -> sem amostra suficiente para classificação
        val filteredNovatoReport = ChartsAdvancedAnalytics.buildStationComparisonReport(
            allEntries = entries,
            completedCycles = cycles,
            range = range30d,
            fuelFilter = "Gasolina Comum",
            stationFilter = "Posto Novato"
        )
        assertEquals(1, filteredNovatoReport.stations.size)
        assertFalse(filteredNovatoReport.hasSufficientSampleForWinner)
        assertNull(filteredNovatoReport.bestEfficiencyStation)
        assertNull(filteredNovatoReport.lowestCostPerKmStation)

        // Comparativo de combustíveis com apenas 1 ciclo em Etanol -> não declara vencedor definitivo
        val mixedFuelShortSample = entries.take(3) + listOf(
            FuelEntryEntity(id = 9L, timestamp = now - 2L * dayMs, odometer = 11000.0, liters = 40.0, pricePerLiter = 3.8, totalPrice = 152.0, fuelType = "Etanol", gasStation = "Posto Barato", isFullTank = true),
            FuelEntryEntity(id = 10L, timestamp = now - 1L * dayMs, odometer = 11360.0, liters = 40.0, pricePerLiter = 3.8, totalPrice = 152.0, fuelType = "Etanol", gasStation = "Posto Barato", isFullTank = true)
        )
        val shortCycles = FuelCalculationUtils.analyzeConsumptionCycles(mixedFuelShortSample).completedCycles
        val comparison = ChartsAdvancedAnalytics.buildFuelComparisonReport(
            allEntries = mixedFuelShortSample,
            completedCycles = shortCycles,
            selectedFuels = listOf("Gasolina Comum", "Etanol"),
            range = range30d
        )
        assertFalse(comparison.hasDefinitiveWinnerSample)
        assertNull(comparison.bestEconomicFuelName)
        assertTrue(comparison.verdictMessage.contains("insuficientes", ignoreCase = true))
        val ethanolMetric = comparison.metrics.first { it.fuelName == "Etanol" }
        assertNotNull(ethanolMetric.kmPerLiterDiffVsBestPercent)
    }

    @Test
    fun chartsViewModel_stationFilterCombinesWithFuelAndPeriodFiltersReactively() = runBlocking {
        val job = launch(testDispatcher) { chartsViewModel.uiState.collect {} }

        val now = System.currentTimeMillis()
        fuelRepository.addFuelEntry(
            FuelEntryEntity(timestamp = now - 12L * dayMs, odometer = 10000.0, liters = 40.0, pricePerLiter = 5.5, totalPrice = 220.0, fuelType = "Gasolina Comum", gasStation = "Posto Sul", isFullTank = true)
        )
        fuelRepository.addFuelEntry(
            FuelEntryEntity(timestamp = now - 9L * dayMs, odometer = 10440.0, liters = 40.0, pricePerLiter = 5.5, totalPrice = 220.0, fuelType = "Gasolina Comum", gasStation = "Posto Sul", isFullTank = true)
        )
        fuelRepository.addFuelEntry(
            FuelEntryEntity(timestamp = now - 6L * dayMs, odometer = 10920.0, liters = 40.0, pricePerLiter = 5.5, totalPrice = 220.0, fuelType = "Gasolina Comum", gasStation = "Posto Sul", isFullTank = true)
        )
        fuelRepository.addFuelEntry(
            FuelEntryEntity(timestamp = now - 4L * dayMs, odometer = 11240.0, liters = 40.0, pricePerLiter = 3.9, totalPrice = 156.0, fuelType = "Etanol", gasStation = "Posto Norte", isFullTank = true)
        )
        fuelRepository.addFuelEntry(
            FuelEntryEntity(timestamp = now - 2L * dayMs, odometer = 11560.0, liters = 40.0, pricePerLiter = 3.9, totalPrice = 156.0, fuelType = "Etanol", gasStation = "Posto Norte", isFullTank = true)
        )
        fuelRepository.addFuelEntry(
            FuelEntryEntity(timestamp = now - 1L * dayMs, odometer = 11880.0, liters = 40.0, pricePerLiter = 3.9, totalPrice = 156.0, fuelType = "Etanol", gasStation = "Posto Norte", isFullTank = true)
        )

        var state = awaitState {
            it.advanced.stationPerformance.stations.size == 2 &&
                it.advanced.stationPerformance.stations.all { s -> s.validCyclesCount >= 2 }
        }
        assertEquals("Posto Sul", state.advanced.stationPerformance.bestEfficiencyStation)
        assertEquals("Posto Norte", state.advanced.stationPerformance.lowestAvgPriceStation)
        assertTrue(state.advanced.bestResultsRankings.lowestCostPerKmStation.hasSufficientSample)

        // Seleciona Posto Sul na barra combinada -> StationPerformance filtra para apenas Posto Sul
        chartsViewModel.setStationFilter("Posto Sul")
        state = awaitState { it.selectedStationFilter == "Posto Sul" }
        assertEquals(1, state.advanced.stationPerformance.stations.size)
        assertEquals("Posto Sul", state.advanced.stationPerformance.stations.first().stationName)

        // Combina Posto Sul + Etanol (Posto Sul só teve Gasolina) -> lista vazia sem crash
        chartsViewModel.setFuelFilter("Etanol")
        state = awaitState { it.selectedFuelFilter == "Etanol" && it.selectedStationFilter == "Posto Sul" }
        assertTrue(state.advanced.stationPerformance.stations.isEmpty())

        // Limpa filtros -> volta a exibir ambos os postos e avaliação confiável
        chartsViewModel.clearCombinedFilters()
        state = awaitState { it.selectedFuelFilter == ChartsAdvancedAnalytics.FILTER_ALL && it.selectedStationFilter == ChartsAdvancedAnalytics.FILTER_ALL }
        assertEquals(2, state.advanced.stationPerformance.stations.size)

        job.cancel()
    }
}
