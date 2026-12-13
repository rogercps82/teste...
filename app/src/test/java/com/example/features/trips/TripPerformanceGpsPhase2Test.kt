package com.example.features.trips

import android.Manifest
import android.app.Application
import android.content.Context
import android.location.Location
import android.location.LocationManager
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
import com.example.features.trips.gps.TripGpsLiveSnapshot
import com.example.features.trips.gps.TripGpsMetricsEngine
import com.example.features.trips.gps.TripGpsSignalStatus
import com.example.features.trips.gps.TripGpsTrackingCoordinator
import com.example.ui.theme.AutovexTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.util.concurrent.atomic.AtomicInteger

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, qualifiers = "w412dp-h915dp")
class TripPerformanceGpsPhase2Test {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var application: Application
    private lateinit var database: AutovexDatabase
    private lateinit var preferencesManager: PreferencesManager
    private lateinit var viewModelStore: ViewModelStore
    private lateinit var operationalCoordinator: TripOperationalCoordinator
    private lateinit var gpsScope: CoroutineScope
    private lateinit var tripRepository: TripRepositoryImpl
    private lateinit var vehicleRepository: VehicleRepositoryImpl
    private lateinit var fuelRepository: FuelRepositoryImpl
    private lateinit var tollRepository: TollRepositoryImpl
    private lateinit var revenueRepository: RevenueRepositoryImpl

    private var clockNowMs = 1_750_000_000_000L

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        application = context as Application
        database = Room.inMemoryDatabaseBuilder(context, AutovexDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        preferencesManager = PreferencesManager(context)
        viewModelStore = ViewModelStore()
        operationalCoordinator = TripOperationalCoordinator()
        gpsScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        vehicleRepository = VehicleRepositoryImpl(database, preferencesManager)
        fuelRepository = FuelRepositoryImpl(database, preferencesManager)
        tripRepository = TripRepositoryImpl(database, preferencesManager)
        tollRepository = TollRepositoryImpl(context, database, preferencesManager)
        revenueRepository = RevenueRepositoryImpl(database)

        shadowOf(application).grantPermissions(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION
        )
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        shadowOf(lm).setProviderEnabled(LocationManager.GPS_PROVIDER, true)

        runBlocking {
            preferencesManager.saveActiveTripGpsSnapshotJson(null)
            vehicleRepository.ensureDefaultVehicleCreated()
            vehicleRepository.updateOdometer(15_000.0)
        }
    }

    @After
    fun tearDown() {
        gpsScope.cancel()
        viewModelStore.clear()
        database.close()
    }

    private fun buildLocation(
        lat: Double,
        lon: Double,
        speedMps: Float,
        accuracyMeters: Float,
        timeMs: Long
    ): Location {
        return Location(LocationManager.GPS_PROVIDER).apply {
            latitude = lat
            longitude = lon
            speed = speedMps
            accuracy = accuracyMeters
            time = timeMs
        }
    }

    @Test
    fun telemetry_averageSpeedUsesSameGpsDistanceShownAndStartsAtFirstGpsFix() {
        val tripStart = 1_750_000_000_000L
        val firstGpsFix = tripStart + 30 * 60_000L
        val lastGpsFix = tripStart + 60 * 60_000L
        val now = lastGpsFix + 5_000L
        val trip = TripEntryEntity(
            id = 901L,
            startTimestamp = tripStart,
            origin = "Base",
            destination = "Destino",
            startOdometer = 15_000.0,
            purpose = "PESSOAL",
            ratePerKm = 0.0
        )
        val telemetry = TripPerformanceLiveTelemetry(
            activeTrip = trip,
            tripDistanceKm = 25.0,
            gpsSnapshot = TripGpsLiveSnapshot(
                tripId = trip.id,
                distanceKm = 10.0,
                lastFixTimestampMs = lastGpsFix,
                trackingStartedAtMs = tripStart,
                distanceStartedAtMs = firstGpsFix
            )
        )

        assertEquals(10.0, telemetry.resolveDisplayDistanceKm()!!, 0.001)
        assertEquals(20.0, telemetry.computeAvgSpeedKmh(now)!!, 0.1)
    }

    @Test
    fun telemetry_averageSpeedUsesOdometerWhenGpsHasNoMeasuredDistance() {
        val tripStart = 1_750_000_000_000L
        val trip = TripEntryEntity(
            id = 902L,
            startTimestamp = tripStart,
            origin = "Base",
            destination = "Destino",
            startOdometer = 15_000.0,
            purpose = "PESSOAL",
            ratePerKm = 0.0
        )
        val telemetry = TripPerformanceLiveTelemetry(
            activeTrip = trip,
            tripDistanceKm = 20.0,
            gpsSnapshot = TripGpsLiveSnapshot(tripId = trip.id)
        )

        assertEquals(20.0, telemetry.resolveDisplayDistanceKm()!!, 0.001)
        assertEquals(10.0, telemetry.computeAvgSpeedKmh(tripStart + 2 * 60 * 60_000L)!!, 0.1)
    }

    @Test
    fun telemetry_averageSpeedIsHiddenWhenGpsCoverageHasAnUnmeasuredGap() {
        val tripStart = 1_750_000_000_000L
        val lastGpsFix = tripStart + 60 * 60_000L
        val trip = TripEntryEntity(
            id = 903L,
            startTimestamp = tripStart,
            origin = "Base",
            destination = "Destino",
            startOdometer = 15_000.0,
            purpose = "PESSOAL",
            ratePerKm = 0.0
        )
        val telemetry = TripPerformanceLiveTelemetry(
            activeTrip = trip,
            tripDistanceKm = 25.0,
            gpsSnapshot = TripGpsLiveSnapshot(
                tripId = trip.id,
                distanceKm = 10.0,
                lastFixTimestampMs = lastGpsFix,
                distanceStartedAtMs = tripStart + 30 * 60_000L,
                hasUnmeasuredGpsGap = true
            )
        )

        assertEquals(10.0, telemetry.resolveDisplayDistanceKm()!!, 0.001)
        assertNull(telemetry.computeAvgSpeedKmh(lastGpsFix + 1_000L))
    }

    @Test
    fun gpsEngine_calculatesRealDistanceSpeedMaxAndMovingStoppedTimes_whileFilteringJitterAndTeleports() {
        val t0 = 1_750_000_000_000L
        var snap = TripGpsLiveSnapshot(tripId = 42L, trackingStartedAtMs = t0)

        // 1. Primeiro ponto válido inicia captura
        snap = TripGpsMetricsEngine.processFix(snap, -23.5505, -46.6333, 8f, 0f, t0)
        assertEquals(TripGpsSignalStatus.ACTIVE, snap.status)
        assertEquals(t0, snap.distanceStartedAtMs)
        assertEquals(0.0, snap.distanceKm, 0.0001)

        // 2. Oscilação parado (< 8m e velocidade 0.5 m/s) não soma distância nem conta como movimento
        snap = TripGpsMetricsEngine.processFix(snap, -23.55051, -46.63331, 10f, 0.5f, t0 + 5_000L)
        assertEquals(0.0, snap.distanceKm, 0.0001)
        assertEquals(0L, snap.movingTimeMs)
        assertEquals(5_000L, snap.stoppedTimeMs)

        // 3. Leitura com baixa precisão (> 45m) é ignorada sem poluir métricas
        val rejectedAccuracy = TripGpsMetricsEngine.processFix(snap, -23.5605, -46.6333, 92f, 25f, t0 + 10_000L)
        assertEquals(snap, rejectedAccuracy)

        // 4. Salto irreal / teleporte (> 260 km/h em 2s) é rejeitado
        val rejectedTeleport = TripGpsMetricsEngine.processFix(snap, -23.7000, -46.6333, 8f, 15f, t0 + 12_000L)
        assertEquals(snap, rejectedTeleport)

        // 5. Movimento real (~1,0 km ao longo de 5 passos de 10s a ~20 m/s = 72 km/h)
        // 0.0018 deg lat ~ 200 m por passo
        var currentLat = -23.5505
        var currentTime = t0 + 5_000L
        repeat(5) {
            currentLat += 0.0018
            currentTime += 10_000L
            snap = TripGpsMetricsEngine.processFix(
                current = snap,
                latitude = currentLat,
                longitude = -46.6333,
                accuracyMeters = 6f,
                reportedSpeedMps = 20.0f, // 72 km/h
                timestampMs = currentTime
            )
        }
        assertTrue("Expected ~1.0 km GPS distance, got ${snap.distanceKm}", snap.distanceKm in 0.90..1.10)
        assertEquals(72.0, snap.currentSpeedKmh!!, 0.5)
        assertEquals(72.0, snap.maxSpeedKmh!!, 0.5)
        assertEquals(50_000L, snap.movingTimeMs)

        // 6. Parada no semáforo (10s com velocidade 0)
        currentTime += 10_000L
        snap = TripGpsMetricsEngine.processFix(snap, currentLat, -46.6333, 5f, 0f, currentTime)
        assertEquals(0.0, snap.currentSpeedKmh!!, 0.1)
        assertEquals(15_000L, snap.stoppedTimeMs)

        // 7. Perda de sinal GPS (intervalo de 60s > 15s) NÃO entra como tempo parado confirmado
        val signalLossStoppedSnapshot = snap.computeEffectiveStatus(currentTime + 25_000L)
        assertEquals(TripGpsSignalStatus.SIGNAL_LOST, signalLossStoppedSnapshot)
        assertNull(snap.computeEffectiveSpeedKmh(currentTime + 25_000L))
        assertEquals(15_000L, snap.computeEffectiveStoppedTimeMs(currentTime + 25_000L))

        val afterGapTime = currentTime + 60_000L
        snap = TripGpsMetricsEngine.processFix(snap, currentLat + 0.0018, -46.6333, 6f, 18.0f, afterGapTime)
        assertEquals(15_000L, snap.stoppedTimeMs)
        assertEquals(TripGpsSignalStatus.ACTIVE, snap.status)
        assertTrue("Long GPS gap must be marked as incomplete coverage", snap.hasUnmeasuredGpsGap)
        val restoredAfterGap = TripGpsMetricsEngine.decodeSnapshotJson(
            TripGpsMetricsEngine.encodeSnapshotJson(snap)
        )
        assertEquals(true, restoredAfterGap?.hasUnmeasuredGpsGap)
        assertEquals(snap.distanceStartedAtMs, restoredAfterGap?.distanceStartedAtMs)
    }

    @Test
    @Config(sdk = [30])
    fun coordinator_android11_handlesMissingPermissionAndDisabledGpsSafely_withoutFabricatingSpeed() {
        shadowOf(application).denyPermissions(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION
        )
        val startCount = AtomicInteger(0)
        val stopCount = AtomicInteger(0)
        val gpsCoordinator = TripGpsTrackingCoordinator(
            context = context,
            preferencesManager = preferencesManager,
            scope = gpsScope,
            nowProvider = { clockNowMs },
            serviceStarter = { startCount.incrementAndGet() },
            serviceStopper = { stopCount.incrementAndGet() }
        )

        val trip = TripEntryEntity(
            id = 10L,
            startTimestamp = clockNowMs,
            origin = "Base",
            destination = "Cliente 1",
            startOdometer = 15_000.0,
            purpose = "TRABALHO",
            ratePerKm = 1.0
        )

        runBlocking {
            gpsCoordinator.handleActiveTripChanged(trip)
        }
        assertEquals(TripGpsSignalStatus.PERMISSION_REQUIRED, gpsCoordinator.snapshot.value.status)
        assertNull(gpsCoordinator.snapshot.value.computeEffectiveSpeedKmh(clockNowMs))
        assertEquals(0, startCount.get())

        // Concede permissão, porém mantém GPS desligado
        shadowOf(application).grantPermissions(Manifest.permission.ACCESS_FINE_LOCATION)
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        shadowOf(lm).setProviderEnabled(LocationManager.GPS_PROVIDER, false)

        runBlocking {
            gpsCoordinator.refreshStatusSync()
        }
        assertEquals(TripGpsSignalStatus.GPS_DISABLED, gpsCoordinator.snapshot.value.status)
        assertNull(gpsCoordinator.snapshot.value.computeEffectiveSpeedKmh(clockNowMs))
        assertEquals(0, startCount.get())
    }

    @Test
    @Config(sdk = [34])
    fun coordinator_android14_startsAndStopsServiceAndRestoresPersistedSnapshotAcrossRecreate() {
        val startCount = AtomicInteger(0)
        val stopCount = AtomicInteger(0)
        val coordinatorA = TripGpsTrackingCoordinator(
            context = context,
            preferencesManager = preferencesManager,
            scope = gpsScope,
            nowProvider = { clockNowMs },
            serviceStarter = { startCount.incrementAndGet() },
            serviceStopper = { stopCount.incrementAndGet() }
        )

        val trip = TripEntryEntity(
            id = 77L,
            startTimestamp = clockNowMs,
            origin = "Matriz",
            destination = "Filial",
            startOdometer = 15_000.0,
            purpose = "PESSOAL",
            ratePerKm = 0.0
        )

        val beforeBackupSeq = runBlocking { preferencesManager.localBackupTrackerState.first().currentSeq }

        runBlocking {
            coordinatorA.handleActiveTripChanged(trip)
            coordinatorA.onLocationUpdateSync(buildLocation(-23.5505, -46.6333, 0f, 6f, clockNowMs))
            coordinatorA.onLocationUpdateSync(buildLocation(-23.5545, -46.6333, 15.0f, 6f, clockNowMs + 30_000L))
        }
        assertEquals(1, startCount.get())
        assertTrue(coordinatorA.snapshot.value.distanceKm > 0.35)

        // Simula retorno ao app / recriação de coordenador preservando telemetria acumulada
        val coordinatorB = TripGpsTrackingCoordinator(
            context = context,
            preferencesManager = preferencesManager,
            scope = gpsScope,
            nowProvider = { clockNowMs + 31_000L },
            serviceStarter = { startCount.incrementAndGet() },
            serviceStopper = { stopCount.incrementAndGet() }
        )
        runBlocking {
            coordinatorB.handleActiveTripChanged(trip)
        }
        assertEquals(coordinatorA.snapshot.value.distanceKm, coordinatorB.snapshot.value.distanceKm, 0.001)
        assertEquals(54.0, coordinatorB.snapshot.value.maxSpeedKmh!!, 0.5)

        // Finalização do deslocamento encerra o serviço e limpa o snapshot ativo sem sujar contador de backup
        runBlocking {
            coordinatorB.handleActiveTripChanged(null)
        }
        assertEquals(TripGpsSignalStatus.INACTIVE, coordinatorB.snapshot.value.status)
        assertEquals(1, stopCount.get())
        assertNull(runBlocking { preferencesManager.readActiveTripGpsSnapshotJson() })
        val afterBackupSeq = runBlocking { preferencesManager.localBackupTrackerState.first().currentSeq }
        assertEquals(beforeBackupSeq, afterBackupSeq)
    }

    @Test
    fun integrationFlow_personalThenWorkTrip_tracksGpsAcrossTabSwitchesAndPreservesReimbursements() {
        val gpsCoordinator = TripGpsTrackingCoordinator(
            context = context,
            preferencesManager = preferencesManager,
            scope = gpsScope,
            serviceStarter = {},
            serviceStopper = {}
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
                operationalCoordinator = operationalCoordinator,
                gpsTrackingCoordinator = gpsCoordinator
            )
        )[TripViewModel::class.java]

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
                    onRefreshGpsStatus = { tripVm.refreshGpsStatus() },
                    onNavigateBack = {}
                )
            }
        }

        // 1. Iniciar deslocamento pelo recurso existente (+ NOVO) SEM marcar WORK (seleciona PESSOAL)
        composeRule.waitUntil(5000) {
            composeRule.onAllNodesWithTag("btn_start_new_trip").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("btn_start_new_trip").performClick()
        composeRule.waitUntil(5000) {
            composeRule.onAllNodesWithTag("chip_start_purpose_pessoal").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("chip_start_purpose_pessoal").performClick()
        composeRule.waitForIdle()
        composeRule.onNode(
            hasSetTextAction() and hasAnyAncestor(hasTestTag("input_start_destination"))
        ).performTextReplacement("Mercado Pessoal")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("btn_confirm_start_trip").performClick()
        composeRule.waitForIdle()

        // 2. Confirmar classificação PESSOAL
        composeRule.waitUntil(5000) {
            runBlocking { tripRepository.getActiveTripSync() != null }
        }
        val personalTrip = runBlocking { tripRepository.getActiveTripSync()!! }
        assertEquals("PESSOAL", personalTrip.purpose)

        // 3. Abrir TRIP PERFORMANCE e confirmar identificação automática da viagem sem botões próprios
        composeRule.onNodeWithTag("tab_trips_performance").performClick()
        composeRule.waitUntil(5000) {
            composeRule.onAllNodesWithTag("trip_performance_active_route").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("trip_performance_active_route").assertTextContains("Mercado Pessoal", substring = true)
        composeRule.onNodeWithTag("trip_performance_active_purpose").assertTextContains("PESSOAL", substring = true)
        assertTrue(composeRule.onAllNodesWithTag("btn_trip_performance_start_trip").fetchSemanticsNodes().isEmpty())
        assertTrue(composeRule.onAllNodesWithTag("btn_trip_performance_finish").fetchSemanticsNodes().isEmpty())

        // 4. Simular percurso GPS válido (~0,8 km em 40s a 72 km/h) com pontos a cada 10s
        val nowTs = System.currentTimeMillis()
        runBlocking {
            gpsCoordinator.handleActiveTripChanged(personalTrip)
            gpsCoordinator.onLocationUpdateSync(buildLocation(-23.5505, -46.6333, 20.0f, 6f, nowTs - 40_000L))
            gpsCoordinator.onLocationUpdateSync(buildLocation(-23.5523, -46.6333, 20.0f, 6f, nowTs - 30_000L))
            gpsCoordinator.onLocationUpdateSync(buildLocation(-23.5541, -46.6333, 20.0f, 6f, nowTs - 20_000L))
            gpsCoordinator.onLocationUpdateSync(buildLocation(-23.5559, -46.6333, 20.0f, 6f, nowTs - 10_000L))
            gpsCoordinator.onLocationUpdateSync(buildLocation(-23.5577, -46.6333, 20.0f, 6f, nowTs))
        }

        composeRule.waitUntil(5000) {
            composeRule.onAllNodesWithTag("cluster_metric_max_speed").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("cluster_digital_speed_value").assertTextContains("72")
        composeRule.onNodeWithTag("cluster_metric_distance").assertTextContains("0,8 km")
        composeRule.onNodeWithTag("cluster_metric_max_speed").assertTextContains("Máx 72 km/h")
        composeRule.onNodeWithTag("cluster_metric_time_breakdown").assertTextContains("Mov", substring = true)

        // 5. Sair para PAINEL e retornar para TRIP PERFORMANCE mantendo dados e sem duplicar viagem
        composeRule.onNodeWithTag("tab_trips_painel").performClick()
        composeRule.waitUntil(5000) {
            composeRule.onAllNodesWithTag("btn_finish_active_trip").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("tab_trips_performance").performClick()
        composeRule.waitUntil(5000) {
            composeRule.onAllNodesWithTag("cluster_metric_distance").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("cluster_metric_distance").assertTextContains("0,8 km")
        assertEquals(1, runBlocking { database.tripDao().getAllListSync().size })

        // 6. Voltar ao PAINEL e finalizar o deslocamento PESSOAL pelo fluxo original do AUTOVEX
        composeRule.onNodeWithTag("tab_trips_painel").performClick()
        composeRule.waitUntil(5000) {
            composeRule.onAllNodesWithTag("btn_finish_active_trip").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("btn_finish_active_trip").performClick()
        composeRule.waitUntil(5000) {
            composeRule.onAllNodesWithTag("btn_confirm_finish_trip").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNode(
            hasSetTextAction() and hasAnyAncestor(hasTestTag("input_finish_end_odometer"))
        ).performTextReplacement("15005")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("btn_confirm_finish_trip").performClick()
        composeRule.waitForIdle()

        composeRule.waitUntil(5000) {
            runBlocking { tripRepository.getActiveTripSync() == null }
        }
        // Viagem pessoal NÃO gera reembolso
        val revenuesAfterPersonal = runBlocking { database.revenueDao().getAllRevenuesListSync() }
        assertTrue("Personal trip must not generate reimbursement", revenuesAfterPersonal.isEmpty())

        // Em TRIP PERFORMANCE sem deslocamento ativo, volta a exibir orientação simples
        composeRule.onNodeWithTag("tab_trips_performance").performClick()
        composeRule.waitUntil(5000) {
            composeRule.onAllNodesWithTag("panel_trip_performance_no_active_trip").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("panel_trip_performance_no_active_trip").assertIsDisplayed()

        // 7. Iniciar nova viagem marcando WORK (TRABALHO) pelo fluxo existente
        composeRule.onNodeWithTag("tab_trips_painel").performClick()
        composeRule.waitUntil(5000) {
            composeRule.onAllNodesWithTag("btn_start_new_trip").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("btn_start_new_trip").performClick()
        composeRule.waitUntil(5000) {
            composeRule.onAllNodesWithTag("chip_start_purpose_trabalho").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("chip_start_purpose_trabalho").performClick()
        composeRule.waitForIdle()
        composeRule.onNode(
            hasSetTextAction() and hasAnyAncestor(hasTestTag("input_start_destination"))
        ).performTextReplacement("Cliente Work")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("btn_confirm_start_trip").performClick()
        composeRule.waitForIdle()

        composeRule.waitUntil(5000) {
            runBlocking { tripRepository.getActiveTripSync()?.purpose == "TRABALHO" }
        }

        // 8. Abrir TRIP PERFORMANCE e confirmar classificação PROFISSIONAL (WORK)
        composeRule.onNodeWithTag("tab_trips_performance").performClick()
        composeRule.waitUntil(5000) {
            composeRule.onAllNodesWithTag("trip_performance_active_purpose").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("trip_performance_active_route").assertTextContains("Cliente Work", substring = true)
        composeRule.onNodeWithTag("trip_performance_active_purpose").assertTextContains("WORK", substring = true)

        // 9. Finalizar viagem WORK pelo fluxo original e confirmar cálculo de reembolso preservado
        composeRule.onNodeWithTag("tab_trips_painel").performClick()
        composeRule.waitUntil(5000) {
            composeRule.onAllNodesWithTag("btn_finish_active_trip").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("btn_finish_active_trip").performClick()
        composeRule.waitUntil(5000) {
            composeRule.onAllNodesWithTag("input_finish_end_odometer").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNode(
            hasSetTextAction() and hasAnyAncestor(hasTestTag("input_finish_end_odometer"))
        ).performTextReplacement("15025")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("btn_confirm_finish_trip").performClick()
        composeRule.waitForIdle()

        val finishDeadline = System.currentTimeMillis() + 5000L
        while (System.currentTimeMillis() < finishDeadline) {
            val active = runBlocking { tripRepository.getActiveTripSync() }
            val revs = runBlocking { database.revenueDao().getAllRevenuesListSync() }
            if (active == null && revs.any { it.category == "KM_REIMBURSEMENT" }) break
            composeRule.waitForIdle()
            Thread.sleep(50)
        }
        val allTrips = runBlocking { database.tripDao().getAllListSync() }
        val allRevs = runBlocking { database.revenueDao().getAllRevenuesListSync() }
        val errNodes = composeRule.onAllNodesWithTag("finish_trip_error_text").fetchSemanticsNodes()
        assertTrue(
            "Expected finished WORK trip + KM_REIMBURSEMENT. trips=$allTrips, revs=$allRevs, vmError=${tripVm.uiState.value.errorMessage}, dialogErrNodes=${errNodes.size}",
            allRevs.any { it.category == "KM_REIMBURSEMENT" }
        )
        assertEquals(2, allTrips.size)
        assertFalse(allTrips.any { it.endTimestamp == null })
    }

    @Test
    fun gpsEngine_persistsBoundedRoutePointsAndReadsLegacySnapshotsWithoutRoute() {
        val t0 = 1_750_000_000_000L
        var snap = TripGpsLiveSnapshot(tripId = 77L)
        snap = TripGpsMetricsEngine.processFix(snap, -23.5505, -46.6333, 5f, 0f, t0)
        assertEquals(1, snap.routePoints.size)

        var lat = -23.5505
        var timestamp = t0
        repeat(TripGpsMetricsEngine.MAX_ROUTE_POINTS + 25) {
            lat += 0.0001
            timestamp += 5_000L
            snap = TripGpsMetricsEngine.processFix(
                current = snap,
                latitude = lat,
                longitude = -46.6333,
                accuracyMeters = 5f,
                reportedSpeedMps = 5f,
                timestampMs = timestamp
            )
        }
        assertTrue(snap.routePoints.size <= TripGpsMetricsEngine.MAX_ROUTE_POINTS)
        assertEquals(lat, snap.routePoints.last().latitude, 0.000001)

        val restored = TripGpsMetricsEngine.decodeSnapshotJson(
            TripGpsMetricsEngine.encodeSnapshotJson(snap)
        )
        assertEquals(snap.routePoints, restored?.routePoints)

        val legacy = """{"tripId":77,"distanceKm":1.25,"movingTimeMs":1000}"""
        val legacyRestored = TripGpsMetricsEngine.decodeSnapshotJson(legacy)
        assertEquals(1.25, legacyRestored?.distanceKm ?: 0.0, 0.001)
        assertTrue(legacyRestored?.routePoints.isNullOrEmpty())
    }

}
