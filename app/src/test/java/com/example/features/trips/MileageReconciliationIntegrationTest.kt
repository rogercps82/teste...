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
import com.example.data.repository.FuelRepositoryImpl
import com.example.data.repository.MaintenanceRepositoryImpl
import com.example.data.repository.RevenueRepositoryImpl
import com.example.data.repository.TollRepositoryImpl
import com.example.data.repository.TripRepositoryImpl
import com.example.data.repository.VehicleRepositoryImpl
import com.example.database.AutovexDatabase
import com.example.database.entity.FuelEntryEntity
import com.example.database.entity.VehicleEntity
import com.example.domain.model.FuelCalculationUtils
import com.example.domain.model.MileageAnomalyType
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, qualifiers = "w412dp-h915dp")
class MileageReconciliationIntegrationTest {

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
        tankCapacity: Double = 55.0
    ) {
        runBlocking {
            database.vehicleDao().insertOrUpdate(
                VehicleEntity(
                    id = 1L,
                    brand = "AUTOVEX",
                    model = "Telemetry GT",
                    year = 2026,
                    plate = "AVX-2026",
                    tankCapacityLiters = tankCapacity,
                    initialOdometer = initialOdometer,
                    currentOdometer = currentOdometer,
                    createdAt = 1_700_000_000_000L,
                    updatedAt = 1_700_000_000_000L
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
    fun scenario01_refuelWithoutWorkTrips_classifiesTotalMileageAsPersonalAutomatically() = runBlocking {
        seedVehicle(initialOdometer = 200_000.0, currentOdometer = 200_000.0)
        fuelRepository.addFuelEntry(fuel(odometer = 200_000.0, timestamp = 1_700_000_100_000L))
        fuelRepository.addFuelEntry(fuel(odometer = 200_180.0, timestamp = 1_700_000_200_000L))

        val vm = createTripViewModel()
        val state = vm.uiState.first { !it.isLoading && it.mileageReconciliation != null }
        val rec = state.mileageReconciliation!!

        assertTrue(rec.hasReliableBaseline)
        assertEquals(180.0, rec.totalKm, 0.001)
        assertEquals(0.0, rec.workKm, 0.001)
        assertEquals(180.0, rec.personalKm, 0.001)
        assertEquals(0, rec.validWorkTripsCount)
    }

    @Test
    fun scenario02_startedAndFinishedWorkTrip_splitsWorkAndResidualPersonal() = runBlocking {
        seedVehicle(initialOdometer = 200_000.0, currentOdometer = 200_000.0)
        fuelRepository.addFuelEntry(fuel(odometer = 200_000.0, timestamp = 1_700_000_100_000L))

        val tripId = tripRepository.startTrip(
            origin = "Base",
            destination = "Cliente A",
            startOdometer = 200_020.0,
            purpose = "TRABALHO",
            ratePerKm = 1.20,
            notes = "",
            startTimestamp = 1_700_000_120_000L
        ).getOrThrow()
        tripRepository.finishTrip(tripId, 200_080.0, 1_700_000_150_000L).getOrThrow()

        fuelRepository.addFuelEntry(fuel(odometer = 200_180.0, timestamp = 1_700_000_200_000L))

        val vm = createTripViewModel()
        val state = vm.uiState.first { !it.isLoading && it.mileageReconciliation != null }
        val rec = state.mileageReconciliation!!

        assertTrue(rec.hasReliableBaseline)
        assertEquals(180.0, rec.totalKm, 0.001)
        assertEquals(60.0, rec.workKm, 0.001)
        assertEquals(120.0, rec.personalKm, 0.001)
        assertEquals(1, rec.validWorkTripsCount)
    }

    @Test
    fun scenario03_finishingActiveTrip_updatesReconciliationReactively() = runBlocking {
        seedVehicle(initialOdometer = 200_000.0, currentOdometer = 200_000.0)
        fuelRepository.addFuelEntry(fuel(odometer = 200_000.0, timestamp = 1_700_000_100_000L))
        fuelRepository.addFuelEntry(fuel(odometer = 200_180.0, timestamp = 1_700_000_300_000L))

        val tripId = tripRepository.startTrip(
            origin = "Base",
            destination = "Cliente B",
            startOdometer = 200_020.0,
            purpose = "TRABALHO",
            ratePerKm = 1.10,
            notes = "",
            startTimestamp = 1_700_000_150_000L
        ).getOrThrow()

        val vm = createTripViewModel()
        val activeState = vm.uiState.first {
            !it.isLoading && it.mileageReconciliation?.inProgressTripsCount == 1
        }
        assertEquals(0.0, activeState.mileageReconciliation!!.workKm, 0.001)
        assertEquals(180.0, activeState.mileageReconciliation!!.personalKm, 0.001)

        tripRepository.finishTrip(tripId, 200_080.0, 1_700_000_250_000L).getOrThrow()

        val finishedState = vm.uiState.first {
            !it.isLoading &&
                it.mileageReconciliation?.inProgressTripsCount == 0 &&
                it.mileageReconciliation?.validWorkTripsCount == 1
        }
        assertEquals(60.0, finishedState.mileageReconciliation!!.workKm, 0.001)
        assertEquals(120.0, finishedState.mileageReconciliation!!.personalKm, 0.001)
    }

    @Test
    fun scenario04_editingAndDeletingFuelEntry_updatesReconciliationReactively() = runBlocking {
        seedVehicle(initialOdometer = 200_000.0, currentOdometer = 200_000.0)
        fuelRepository.addFuelEntry(fuel(odometer = 200_000.0, timestamp = 1_700_000_100_000L))
        val secondId = fuelRepository.addFuelEntry(fuel(odometer = 200_180.0, timestamp = 1_700_000_200_000L))

        val vm = createTripViewModel()
        val initial = vm.uiState.first { !it.isLoading && it.mileageReconciliation?.totalKm == 180.0 }
        assertEquals(180.0, initial.mileageReconciliation!!.personalKm, 0.001)

        val storedSecond = fuelRepository.getEntryById(secondId)!!
        fuelRepository.updateFuelEntry(storedSecond.copy(odometer = 200_240.0))

        val edited = vm.uiState.first { !it.isLoading && it.mileageReconciliation?.totalKm == 240.0 }
        assertEquals(240.0, edited.mileageReconciliation!!.personalKm, 0.001)

        fuelRepository.deleteFuelEntry(secondId)

        val deleted = vm.uiState.first {
            !it.isLoading && it.mileageReconciliation?.hasReliableBaseline == false
        }
        assertEquals(0.0, deleted.mileageReconciliation!!.totalKm, 0.001)
    }

    @Test
    fun scenario05_partialRefuel_updatesReconciliationCorrectly() = runBlocking {
        seedVehicle(initialOdometer = 200_000.0, currentOdometer = 200_000.0)
        fuelRepository.addFuelEntry(fuel(odometer = 200_000.0, timestamp = 1_700_000_100_000L, isFullTank = true))
        fuelRepository.addFuelEntry(fuel(odometer = 200_100.0, timestamp = 1_700_000_200_000L, liters = 12.0, isFullTank = false))

        val tripId = tripRepository.startTrip(
            origin = "Base",
            destination = "Obra",
            startOdometer = 200_090.0,
            purpose = "TRABALHO",
            ratePerKm = 1.0,
            notes = "",
            startTimestamp = 1_700_000_180_000L
        ).getOrThrow()
        tripRepository.finishTrip(tripId, 200_140.0, 1_700_000_250_000L).getOrThrow()

        fuelRepository.addFuelEntry(fuel(odometer = 200_180.0, timestamp = 1_700_000_300_000L, liters = 10.0, isFullTank = false))

        val vm = createTripViewModel()
        val state = vm.uiState.first {
            !it.isLoading &&
                it.mileageReconciliation?.totalKm == 180.0 &&
                it.mileageReconciliation?.workKm == 50.0
        }
        val rec = state.mileageReconciliation!!
        assertEquals(50.0, rec.workKm, 0.001)
        assertEquals(130.0, rec.personalKm, 0.001)
    }

    @Test
    fun scenario06_completedMaintenanceUpdatingOdometer_updatesReconciliation() = runBlocking {
        seedVehicle(initialOdometer = 200_000.0, currentOdometer = 200_000.0)
        maintenanceRepository.ensureDefaultPlansExist()
        val plan = maintenanceRepository.getAllPlans().first().first()

        val tripId = tripRepository.startTrip(
            origin = "Base",
            destination = "Oficina / Cliente",
            startOdometer = 200_020.0,
            purpose = "TRABALHO",
            ratePerKm = 1.0,
            notes = "",
            startTimestamp = 1_700_000_120_000L
        ).getOrThrow()
        tripRepository.finishTrip(tripId, 200_080.0, 1_700_000_150_000L).getOrThrow()

        val vm = createTripViewModel()
        val beforeMaint = vm.uiState.first { !it.isLoading && it.mileageReconciliation?.totalKm == 80.0 }
        assertEquals(60.0, beforeMaint.mileageReconciliation!!.workKm, 0.001)
        assertEquals(20.0, beforeMaint.mileageReconciliation!!.personalKm, 0.001)

        maintenanceRepository.confirmMaintenanceCompletion(
            planId = plan.id,
            completedDate = 1_700_000_250_000L,
            completedKm = 200_250.0,
            paidValue = 350.0,
            workshop = "Autovex Center",
            notes = "Revisão"
        )

        val afterMaint = vm.uiState.first { !it.isLoading && it.mileageReconciliation?.totalKm == 250.0 }
        val rec = afterMaint.mileageReconciliation!!
        assertEquals(250.0, rec.totalKm, 0.001)
        assertEquals(60.0, rec.workKm, 0.001)
        assertEquals(190.0, rec.personalKm, 0.001)
    }

    @Test
    fun scenario07_reactiveUiInPainelAndRelatorios_updatesOnDataChange() {
        seedVehicle(initialOdometer = 200_000.0, currentOdometer = 200_000.0)
        runBlocking {
            fuelRepository.addFuelEntry(fuel(odometer = 200_000.0, timestamp = 1_700_000_100_000L))
            fuelRepository.addFuelEntry(fuel(odometer = 200_180.0, timestamp = 1_700_000_200_000L))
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
            composeRule.onAllNodesWithTag("panel_reconciled_mileage_painel_total_km")
                .fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("panel_reconciled_mileage_painel_total_km")
            .performScrollTo()
            .assertIsDisplayed()
            .assertTextContains("180,0 km")
        composeRule.onNodeWithTag("panel_reconciled_mileage_painel_work_km")
            .performScrollTo()
            .assertTextContains("0,0 km")
        composeRule.onNodeWithTag("panel_reconciled_mileage_painel_personal_km")
            .performScrollTo()
            .assertTextContains("180,0 km")

        // Finaliza deslocamento de trabalho -> PAINEL atualiza reativamente
        runBlocking {
            val id = tripRepository.startTrip("Base", "Cliente", 200_020.0, "TRABALHO", 1.0, "", 1_700_000_120_000L).getOrThrow()
            tripRepository.finishTrip(id, 200_080.0, 1_700_000_160_000L).getOrThrow()
        }
        composeRule.waitUntil(5000) {
            runCatching {
                composeRule.onNodeWithTag("panel_reconciled_mileage_painel_work_km").assertTextContains("60,0 km")
                true
            }.getOrDefault(false)
        }
        composeRule.onNodeWithTag("panel_reconciled_mileage_painel_personal_km")
            .performScrollTo()
            .assertTextContains("120,0 km")

        // Troca para RELATÓRIOS -> exibe os mesmos valores reconciliados
        composeRule.onNodeWithTag("tab_trips_relatorios").performClick()
        composeRule.waitUntil(5000) {
            composeRule.onAllNodesWithTag("panel_reconciled_mileage_relatorios_total_km")
                .fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("panel_reconciled_mileage_relatorios_total_km")
            .performScrollTo()
            .assertTextContains("180,0 km")
        composeRule.onNodeWithTag("panel_reconciled_mileage_relatorios_work_km")
            .performScrollTo()
            .assertTextContains("60,0 km")
        composeRule.onNodeWithTag("panel_reconciled_mileage_relatorios_personal_km")
            .performScrollTo()
            .assertTextContains("120,0 km")
    }

    @Test
    fun scenario08_personalResidualAndExplicitPersonalTrip_neverGenerateRevenue() = runBlocking {
        seedVehicle(initialOdometer = 200_000.0, currentOdometer = 200_000.0)
        fuelRepository.addFuelEntry(fuel(odometer = 200_000.0, timestamp = 1_700_000_100_000L))
        val personalTripId = tripRepository.startTrip(
            origin = "Casa",
            destination = "Mercado",
            startOdometer = 200_010.0,
            purpose = "PESSOAL",
            ratePerKm = 1.50,
            notes = "",
            startTimestamp = 1_700_000_120_000L
        ).getOrThrow()
        tripRepository.finishTrip(personalTripId, 200_040.0, 1_700_000_140_000L).getOrThrow()
        fuelRepository.addFuelEntry(fuel(odometer = 200_180.0, timestamp = 1_700_000_200_000L))

        val vm = createTripViewModel()
        val state = vm.uiState.first { !it.isLoading && it.mileageReconciliation != null }
        assertEquals(180.0, state.mileageReconciliation!!.personalKm, 0.001)
        assertEquals(0.0, state.mileageReconciliation!!.workKm, 0.001)
        assertTrue(revenueRepository.getAllRevenuesSync().isEmpty())
    }

    @Test
    fun scenario09_fuelCalculationUtilsAnalyzeConsumptionCycles_remainsPreserved() {
        val entries = listOf(
            fuel(id = 1L, odometer = 200_000.0, timestamp = 1_700_000_100_000L, liters = 40.0, isFullTank = true),
            fuel(id = 2L, odometer = 200_120.0, timestamp = 1_700_000_200_000L, liters = 10.0, isFullTank = false),
            fuel(id = 3L, odometer = 200_400.0, timestamp = 1_700_000_300_000L, liters = 30.0, isFullTank = true)
        )
        val analysis = FuelCalculationUtils.analyzeConsumptionCycles(entries)
        assertEquals(1, analysis.completedCycles.size)
        val cycle = analysis.completedCycles.first()
        assertEquals(400.0, cycle.distanceKm, 0.001)
        assertEquals(40.0, cycle.totalLiters, 0.001)
        assertEquals(10.0, cycle.kmPerLiter, 0.001)
    }

    @Test
    fun scenario10_fuelEditOrDelete_doesNotRegressOdometerBelowTripMaintenanceOrManualReading() = runBlocking {
        val fuelRepoWithPrefs = FuelRepositoryImpl(database, preferencesManager)
        // Caso A: Viagem finalizada (200_400) acima do abastecimento deletado (200_350)
        seedVehicle(initialOdometer = 200_000.0, currentOdometer = 200_000.0)
        val f1 = fuelRepoWithPrefs.addFuelEntry(fuel(odometer = 200_100.0, timestamp = 1_700_000_100_000L))
        val f2 = fuelRepoWithPrefs.addFuelEntry(fuel(odometer = 200_350.0, timestamp = 1_700_000_200_000L))
        val tripId = tripRepository.startTrip("A", "B", 200_350.0, "TRABALHO", 1.0, "", 1_700_000_250_000L).getOrThrow()
        tripRepository.finishTrip(tripId, 200_400.0, 1_700_000_300_000L).getOrThrow()

        fuelRepoWithPrefs.deleteFuelEntry(f2)
        assertEquals(200_400.0, database.vehicleDao().getVehicle()!!.currentOdometer, 0.001)

        // Caso B: Manutenção concluída (200_600) acima de edição de abastecimento antigo
        maintenanceRepository.ensureDefaultPlansExist()
        val plan = maintenanceRepository.getAllPlans().first().first()
        maintenanceRepository.confirmMaintenanceCompletion(
            planId = plan.id,
            completedDate = 1_700_000_400_000L,
            completedKm = 200_600.0,
            paidValue = 120.0,
            workshop = "Oficina",
            notes = ""
        )
        val storedF1 = fuelRepoWithPrefs.getEntryById(f1)!!
        fuelRepoWithPrefs.updateFuelEntry(storedF1.copy(odometer = 200_120.0))
        assertEquals(200_600.0, database.vehicleDao().getVehicle()!!.currentOdometer, 0.001)

        // Caso C: Leitura manual válida gravada no cockpit (200_850)
        preferencesManager.recordManualOdometerChange(
            previousKm = 200_600.0,
            newKm = 200_850.0,
            source = "COCKPIT",
            timestamp = 1_700_000_500_000L
        )
        vehicleRepository.updateOdometer(200_850.0)
        fuelRepoWithPrefs.deleteFuelEntry(f1)
        assertEquals(200_850.0, database.vehicleDao().getVehicle()!!.currentOdometer, 0.001)
    }

    @Test
    fun scenario11_missingBaselineShowsWarningWithoutDefinitiveTotals_andAnomaliesAndUpdateTripChronologyValidated() {
        // Sem baseline (apenas 1 marco) + 1 deslocamento em andamento (anomalia TRIP_IN_PROGRESS visível)
        seedVehicle(initialOdometer = 200_000.0, currentOdometer = 200_000.0)
        val tripId = runBlocking {
            tripRepository.startTrip("Base", "Cliente", 200_000.0, "TRABALHO", 1.0, "", 1_700_000_200_000L).getOrThrow()
        }

        // Valida rejeição cronológica de TripRepositoryImpl.updateTrip()
        val savedTrip = runBlocking { tripRepository.getById(tripId)!! }
        val invalidChronology = runBlocking {
            tripRepository.updateTrip(
                savedTrip.copy(
                    endOdometer = 200_050.0,
                    endTimestamp = savedTrip.startTimestamp - 1_000L
                )
            )
        }
        assertTrue("updateTrip deve rejeitar endTimestamp < startTimestamp", invalidChronology.isFailure)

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
            composeRule.onAllNodesWithTag("panel_reconciled_mileage_painel_no_baseline")
                .fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("panel_reconciled_mileage_painel_no_baseline")
            .performScrollTo()
            .assertIsDisplayed()
        assertTrue(
            "Não deve exibir totais definitivos sem baseline confiável",
            composeRule.onAllNodesWithTag("panel_reconciled_mileage_painel_work_km").fetchSemanticsNodes().isEmpty()
        )
        composeRule.onNodeWithTag("panel_reconciled_mileage_painel_anomalies_header")
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithTag("panel_reconciled_mileage_painel_anomaly_0")
            .performScrollTo()
            .assertIsDisplayed()
    }

    @Test
    fun scenario12_overlappingWorkTripsAndExplicitPersonalTrips_neverDoubleCountTotals() = runBlocking {
        seedVehicle(initialOdometer = 200_000.0, currentOdometer = 200_000.0)
        fuelRepository.addFuelEntry(fuel(odometer = 200_000.0, timestamp = 1_700_000_100_000L))

        // Dois deslocamentos de trabalho sobrepostos: [200_020..200_080] (60 km) e [200_050..200_110] (60 km) -> união = 90 km
        val t1 = tripRepository.startTrip("A", "B", 200_020.0, "TRABALHO", 1.0, "", 1_700_000_120_000L).getOrThrow()
        tripRepository.finishTrip(t1, 200_080.0, 1_700_000_140_000L).getOrThrow()

        val t2 = tripRepository.startTrip("B", "C", 200_050.0, "TRABALHO", 1.0, "", 1_700_000_150_000L).getOrThrow()
        tripRepository.finishTrip(t2, 200_110.0, 1_700_000_170_000L).getOrThrow()

        // Deslocamento pessoal explícito [200_130..200_160] (30 km) — NÃO deve ser somado além do total pessoal (90 km)
        val tP = tripRepository.startTrip("Casa", "Parque", 200_130.0, "PESSOAL", 0.0, "", 1_700_000_180_000L).getOrThrow()
        tripRepository.finishTrip(tP, 200_160.0, 1_700_000_190_000L).getOrThrow()

        fuelRepository.addFuelEntry(fuel(odometer = 200_180.0, timestamp = 1_700_000_200_000L))

        val vm = createTripViewModel()
        val state = vm.uiState.first { !it.isLoading && it.mileageReconciliation != null }
        val rec = state.mileageReconciliation!!

        assertEquals(180.0, rec.totalKm, 0.001)
        assertEquals(90.0, rec.workKm, 0.001)
        assertEquals(90.0, rec.personalKm, 0.001)
        assertEquals(30.0, rec.explicitPersonalTripsKm, 0.001)
        assertTrue(rec.anomalies.any { it.type == MileageAnomalyType.OVERLAPPING_TRIPS })
        assertFalse(rec.workKm + rec.personalKm > rec.totalKm + 1e-6)
        assertNotNull(rec)
    }
}
