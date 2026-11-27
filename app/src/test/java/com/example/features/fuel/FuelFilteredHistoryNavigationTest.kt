package com.example.features.fuel

import com.example.database.entity.FuelEntryEntity
import com.example.domain.model.FuelFamily
import com.example.domain.model.FuelPeriodFilter
import com.example.domain.model.FuelRefuelStatsEngine
import com.example.domain.model.FuelTypeCatalog
import com.example.domain.model.Vehicle
import com.example.domain.model.VehicleTelemetry
import com.example.domain.repository.FuelRepository
import com.example.domain.repository.VehicleRepository
import com.example.navigation.AutovexDestination
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class FuelFilteredHistoryNavigationTest {

    private val testDispatcher = StandardTestDispatcher()
    private val dayMs = 24L * 60L * 60L * 1000L

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun sampleEntries(nowMs: Long): List<FuelEntryEntity> = listOf(
        FuelEntryEntity(
            id = 1L,
            vehicleId = 1,
            timestamp = nowMs - 2L * dayMs,
            odometer = 21000.0,
            liters = 40.0,
            pricePerLiter = 6.0,
            totalPrice = 240.0,
            fuelType = FuelTypeCatalog.GASOLINA_COMUM,
            gasStation = "Posto Alpha",
            isFullTank = true,
            syncUuid = "u-1"
        ),
        FuelEntryEntity(
            id = 2L,
            vehicleId = 1,
            timestamp = nowMs - 5L * dayMs,
            odometer = 20500.0,
            liters = 20.0,
            pricePerLiter = 6.5,
            totalPrice = 130.0,
            fuelType = FuelTypeCatalog.GASOLINA_ADITIVADA,
            gasStation = "Posto Beta",
            isFullTank = false,
            syncUuid = "u-2"
        ),
        FuelEntryEntity(
            id = 3L,
            vehicleId = 1,
            timestamp = nowMs - 8L * dayMs,
            odometer = 20100.0,
            liters = 35.0,
            pricePerLiter = 4.0,
            totalPrice = 140.0,
            fuelType = FuelTypeCatalog.ETANOL,
            gasStation = "Posto Gama",
            isFullTank = true,
            syncUuid = "u-3"
        ),
        FuelEntryEntity(
            id = 4L,
            vehicleId = 1,
            timestamp = nowMs - 60L * dayMs,
            odometer = 19000.0,
            liters = 45.0,
            pricePerLiter = 5.9,
            totalPrice = 265.5,
            fuelType = FuelTypeCatalog.GASOLINA_COMUM,
            gasStation = "Posto Antigo",
            isFullTank = true,
            syncUuid = "u-4"
        ),
        FuelEntryEntity(
            id = 5L,
            vehicleId = 1,
            timestamp = nowMs - 1L * dayMs,
            odometer = 21200.0,
            liters = 30.0,
            pricePerLiter = 6.0,
            totalPrice = 180.0,
            fuelType = FuelTypeCatalog.GASOLINA_COMUM,
            gasStation = "Posto Excluído",
            isFullTank = true,
            syncUuid = "u-5",
            deletedAt = nowMs - 1000L
        )
    )

    @Test
    fun t01_openFilteredHistoryByFamilyShowsOnlyActiveMatchingEntriesAndPreservesPeriod() = runTest {
        val nowMs = System.currentTimeMillis()
        val vm = FuelViewModel(
            fuelRepository = FakeFuelRepository(sampleEntries(nowMs)),
            vehicleRepository = FakeVehicleRepository(),
            computationDispatcher = testDispatcher
        )
        advanceUntilIdle()

        // Registro excluído logicamente (id 5) nunca aparece na base ativa do ViewModel
        assertEquals(4, vm.uiState.value.allEntries.size)
        assertTrue(vm.uiState.value.allEntries.none { it.id == 5L })

        vm.openFilteredHistory(
            fuelFilter = FuelFamily.GASOLINA.filterToken,
            periodFilter = FuelPeriodFilter.LAST_30_DAYS
        )

        val state = vm.uiState.value
        assertEquals(1, state.selectedTab)
        assertEquals(FuelFamily.GASOLINA.filterToken, state.selectedFuelTypeFilter)
        assertEquals(FuelPeriodFilter.LAST_30_DAYS, state.selectedPeriodFilter)
        // Dentro dos últimos 30 dias na família Gasolina: Comum (1) + Aditivada parcial (2); fora: Etanol (3), 60d (4), deleted (5)
        assertEquals(listOf(1L, 2L), state.filteredEntries.map { it.id })
        assertEquals(2, state.refuelStats.familyStats(FuelFamily.GASOLINA)!!.refuelCount)
    }

    @Test
    fun t02_openFilteredHistoryBySubtypeAndClearHistoryFiltersRestoresFullActiveHistory() = runTest {
        val nowMs = System.currentTimeMillis()
        val vm = FuelViewModel(
            fuelRepository = FakeFuelRepository(sampleEntries(nowMs)),
            vehicleRepository = FakeVehicleRepository(),
            computationDispatcher = testDispatcher
        )
        advanceUntilIdle()

        vm.openFilteredHistory(
            fuelFilter = FuelTypeCatalog.GASOLINA_ADITIVADA,
            periodFilter = FuelPeriodFilter.ALL
        )
        assertEquals(listOf(2L), vm.uiState.value.filteredEntries.map { it.id })

        vm.clearHistoryFilters()
        val restored = vm.uiState.value
        assertEquals(FuelRefuelStatsEngine.FILTER_ALL, restored.selectedFuelTypeFilter)
        assertEquals(FuelPeriodFilter.ALL, restored.selectedPeriodFilter)
        assertNull(restored.customPeriodStartMs)
        assertNull(restored.customPeriodEndMs)
        assertEquals(4, restored.filteredEntries.size)
    }

    @Test
    fun t03_openFilteredHistoryPreservesCustomChartPeriodBoundsAndLabel() = runTest {
        val nowMs = System.currentTimeMillis()
        val vm = FuelViewModel(
            fuelRepository = FakeFuelRepository(sampleEntries(nowMs)),
            vehicleRepository = FakeVehicleRepository(),
            computationDispatcher = testDispatcher
        )
        advanceUntilIdle()

        val startMs = nowMs - 6L * dayMs
        val endMs = nowMs
        vm.openFilteredHistory(
            fuelFilter = FuelFamily.GASOLINA.filterToken,
            periodFilter = FuelPeriodFilter.LAST_30_DAYS,
            customStartMs = startMs,
            customEndMs = endMs,
            customPeriodLabel = "7 dias"
        )

        val state = vm.uiState.value
        assertEquals("7 dias", state.customPeriodLabel)
        assertEquals(startMs, state.customPeriodStartMs)
        assertEquals(endMs, state.customPeriodEndMs)
        assertEquals(listOf(1L, 2L), state.filteredEntries.map { it.id })
        assertEquals("7 dias", state.refuelStats.periodLabel)
    }

    @Test
    fun t04_createFilteredHistoryRouteEncodesAndDecodesFamilySubtypeAndPeriodArguments() {
        val familyRoute = AutovexDestination.FuelModule.createFilteredHistoryRoute(
            fuelFilter = FuelFamily.GASOLINA.filterToken,
            periodFilter = FuelPeriodFilter.LAST_90_DAYS,
            customStartMs = 1000L,
            customEndMs = 2000L,
            periodLabel = "7 dias"
        )
        assertTrue(familyRoute.startsWith("abastecer?tab=1&"))
        assertTrue(familyRoute.contains("periodFilter=LAST_90_DAYS"))
        assertTrue(familyRoute.contains("customStartMs=1000"))
        assertTrue(familyRoute.contains("customEndMs=2000"))

        val encodedFuelParam = familyRoute.substringAfter("fuelFilter=").substringBefore("&")
        val encodedLabelParam = familyRoute.substringAfter("periodLabel=")
        assertEquals(FuelFamily.GASOLINA.filterToken, AutovexDestination.FuelModule.decodeNavArg(encodedFuelParam))
        assertEquals("7 dias", AutovexDestination.FuelModule.decodeNavArg(encodedLabelParam))

        val subtypeRoute = AutovexDestination.FuelModule.createFilteredHistoryRoute(
            fuelFilter = FuelTypeCatalog.GASOLINA_ADITIVADA,
            periodFilter = FuelPeriodFilter.THIS_YEAR
        )
        val encodedSubtypeParam = subtypeRoute.substringAfter("fuelFilter=").substringBefore("&")
        assertEquals(FuelTypeCatalog.GASOLINA_ADITIVADA, AutovexDestination.FuelModule.decodeNavArg(encodedSubtypeParam))
    }

    private class FakeFuelRepository(initial: List<FuelEntryEntity>) : FuelRepository {
        private val flow = MutableStateFlow(initial)
        override fun getAllEntries(): Flow<List<FuelEntryEntity>> = flow
        override suspend fun getEntryById(id: Long): FuelEntryEntity? = flow.value.firstOrNull { it.id == id }
        override suspend fun addFuelEntry(entry: FuelEntryEntity): Long = entry.id
        override suspend fun updateFuelEntry(entry: FuelEntryEntity) = Unit
        override suspend fun deleteFuelEntry(id: Long) = Unit
    }

    private class FakeVehicleRepository : VehicleRepository {
        private val vehicle = Vehicle(
            id = 1,
            brand = "Chevrolet",
            model = "Onix",
            year = 2022,
            plate = "ABC1D23",
            fuelType = "Flex",
            tankCapacityLiters = 44.0,
            initialOdometer = 10000.0,
            currentOdometer = 21200.0
        )
        override fun getVehicleFlow(): Flow<Vehicle?> = MutableStateFlow(vehicle)
        override suspend fun getVehicle(): Vehicle = vehicle
        override suspend fun saveVehicle(vehicle: Vehicle) = Unit
        override suspend fun updateOdometer(newKm: Double) = Unit
        override fun getTelemetryFlow(): Flow<VehicleTelemetry> = MutableStateFlow(VehicleTelemetry())
        override fun getLastFuelEntryFlow(): Flow<FuelEntryEntity?> = MutableStateFlow(null)
        override suspend fun addFuelEntry(entry: FuelEntryEntity) = Unit
        override suspend fun getMaxHistoricalOdometer(): Double = 21200.0
        override suspend fun ensureDefaultVehicleCreated() = Unit
    }
}
