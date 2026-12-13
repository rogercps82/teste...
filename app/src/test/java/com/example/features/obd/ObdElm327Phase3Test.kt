package com.example.features.obd

import android.app.Application
import android.content.Context
import android.location.Location
import android.location.LocationManager
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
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
import com.example.data.repository.RevenueRepositoryImpl
import com.example.data.repository.TollRepositoryImpl
import com.example.data.repository.TripRepositoryImpl
import com.example.data.repository.VehicleRepositoryImpl
import com.example.database.AutovexDatabase
import com.example.database.entity.TripEntryEntity
import com.example.features.trips.TripManagementScreen
import com.example.features.trips.TripOperationalCoordinator
import com.example.features.trips.TripPerformanceTelemetryBuilder
import com.example.features.trips.TripSpeedSource
import com.example.features.trips.TripViewModel
import com.example.features.trips.gps.TripGpsLiveSnapshot
import com.example.features.trips.gps.TripGpsMetricsEngine
import com.example.features.trips.gps.TripGpsTrackingCoordinator
import com.example.ui.theme.AutovexTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.io.IOException
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicInteger

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, qualifiers = "w412dp-h915dp")
class ObdElm327Phase3Test {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var application: Application
    private lateinit var database: AutovexDatabase
    private lateinit var preferencesManager: PreferencesManager
    private lateinit var viewModelStore: ViewModelStore
    private lateinit var testScope: CoroutineScope

    private lateinit var vehicleRepository: VehicleRepositoryImpl
    private lateinit var fuelRepository: FuelRepositoryImpl
    private lateinit var tripRepository: TripRepositoryImpl
    private lateinit var tollRepository: TollRepositoryImpl
    private lateinit var revenueRepository: RevenueRepositoryImpl

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        application = context as Application
        database = Room.inMemoryDatabaseBuilder(context, AutovexDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        preferencesManager = PreferencesManager(context)
        viewModelStore = ViewModelStore()
        testScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        vehicleRepository = VehicleRepositoryImpl(database, preferencesManager)
        fuelRepository = FuelRepositoryImpl(database, preferencesManager)
        tripRepository = TripRepositoryImpl(database, preferencesManager)
        tollRepository = TollRepositoryImpl(context, database, preferencesManager)
        revenueRepository = RevenueRepositoryImpl(database)

        shadowOf(application).grantPermissions(
            android.Manifest.permission.ACCESS_FINE_LOCATION,
            android.Manifest.permission.ACCESS_COARSE_LOCATION
        )
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        shadowOf(lm).setProviderEnabled(LocationManager.GPS_PROVIDER, true)

        runBlocking {
            vehicleRepository.ensureDefaultVehicleCreated()
            vehicleRepository.updateOdometer(125_000.0)
        }
    }

    @After
    fun tearDown() {
        testScope.cancel()
        viewModelStore.clear()
        database.close()
    }

    private class FakeObdSession(
        private val responder: (cmd: String, callIndex: Int) -> String
    ) : ObdTransportSession {
        val sentCommands = CopyOnWriteArrayList<String>()
        private val callCount = AtomicInteger(0)

        @Volatile
        override var isConnected: Boolean = true

        override suspend fun sendCommand(command: String, timeoutMs: Long): String {
            val safe = Elm327ProtocolEngine.assertReadOnlyCommand(command)
            sentCommands.add(safe)
            return responder(safe, callCount.incrementAndGet())
        }

        override fun close() {
            isConnected = false
        }
    }

    private class FakeObdGateway(
        var devices: List<ObdBluetoothDeviceItem>,
        private val sessionProvider: (String, Int) -> Result<ObdTransportSession>
    ) : ObdBluetoothGateway {
        var openCount = 0
        var btEnabled = true
        var connectPerm = true
        var scanPerm = true

        override fun isBluetoothSupported(): Boolean = true
        override fun isBluetoothEnabled(): Boolean = btEnabled
        override fun hasConnectPermission(): Boolean = connectPerm
        override fun hasScanPermission(): Boolean = scanPerm
        override fun getPairedDevices(): List<ObdBluetoothDeviceItem> = devices.filter { it.isPaired }
        override fun startDiscovery(
            onDeviceFound: (ObdBluetoothDeviceItem) -> Unit,
            onFinished: () -> Unit
        ): Boolean {
            devices.filter { !it.isPaired }.forEach(onDeviceFound)
            onFinished()
            return true
        }

        override fun stopDiscovery() {}

        override suspend fun openSession(deviceAddress: String): Result<ObdTransportSession> {
            openCount++
            return sessionProvider(deviceAddress, openCount)
        }

        override fun release() {}
    }

    @Test
    fun protocolEngine_enforcesReadOnlyPolicy_decodesBitmapsAndAllSanderoPidsAndDtcs() {
        // 1. Política estritamente SOMENTE LEITURA bloqueia qualquer limpeza/escrita
        assertTrue(Elm327ProtocolEngine.isCommandAllowedReadOnly("ATZ"))
        assertTrue(Elm327ProtocolEngine.isCommandAllowedReadOnly("010C"))
        assertTrue(Elm327ProtocolEngine.isCommandAllowedReadOnly("03"))
        assertTrue(Elm327ProtocolEngine.isCommandAllowedReadOnly("07"))
        assertFalse(Elm327ProtocolEngine.isCommandAllowedReadOnly("04"))
        assertEquals("04", Elm327ProtocolEngine.assertClearDtcCommand("04"))
        assertTrue(Elm327ProtocolEngine.isClearDtcResponseSuccessful("44"))
        assertTrue(Elm327ProtocolEngine.isClearDtcResponseSuccessful("44 00"))
        assertFalse(Elm327ProtocolEngine.isClearDtcResponseSuccessful("NO DATA"))
        assertFalse(Elm327ProtocolEngine.isClearDtcResponseSuccessful("CAN ERROR"))
        assertFalse(Elm327ProtocolEngine.isCommandAllowedReadOnly("08"))
        assertFalse(Elm327ProtocolEngine.isCommandAllowedReadOnly("ATPP 01 FF"))
        assertFalse(Elm327ProtocolEngine.isCommandAllowedReadOnly(""))

        // 2. Bitmap 0100: suporta 0101, 0104, 0105, 0106, 0107, 010B, 010C, 010D, 010F, 0111, 0120 (NÃO suporta 0110 MAF)
        // Byte1 (PIDs 01..08): 0101(bit7), 0104(bit4), 0105(bit3), 0106(bit2), 0107(bit1) = 0b1001_1110 = 0x9E
        // Byte2 (PIDs 09..10): 010B(bit5), 010C(bit4), 010D(bit3), 010F(bit1) (0110=0) = 0b0011_1010 = 0x3A
        // Byte3 (PIDs 11..18): 0111(bit7) = 0x80
        // Byte4 (PIDs 19..20): 0120(bit0) = 0x01
        val bitmap0100 = Elm327ProtocolEngine.decodeSupportedPidsBitmap("41 00 9E 3A 80 01", 0x00)
        assertTrue(0x0C in bitmap0100)
        assertTrue(0x0B in bitmap0100)
        assertTrue(0x20 in bitmap0100)
        assertFalse(0x10 in bitmap0100)

        // 3. Decodificação real Mode 01 + ATRV
        assertEquals(3200.0f, Elm327ProtocolEngine.decodeRpm("41 0C 32 00")!!, 0.1f) // (0x32*256+0)/4 = 3200 RPM
        assertEquals(88, Elm327ProtocolEngine.decodeCoolantTempC("410580")) // 128 - 40 = 88 C
        assertEquals(74, Elm327ProtocolEngine.decodeVehicleSpeedKmh("41 0D 4A")) // 74 km/h
        assertEquals(40.0, Elm327ProtocolEngine.decodeEngineLoadPct("41 04 66")!!, 0.2)
        assertEquals(20.0, Elm327ProtocolEngine.decodeThrottlePositionPct("41 11 33")!!, 0.2)
        assertEquals(32, Elm327ProtocolEngine.decodeIntakeAirTempC("41 0F 48")) // 72 - 40 = 32 C
        assertEquals(65, Elm327ProtocolEngine.decodeManifoldPressureKpa("41 0B 41")) // 65 kPa
        assertEquals(2.3, Elm327ProtocolEngine.decodeFuelTrimPct("41 06 83", 0x06)!!, 0.2)
        assertEquals(-1.6, Elm327ProtocolEngine.decodeFuelTrimPct("41 07 7E", 0x07)!!, 0.2)
        assertEquals(13.8, Elm327ProtocolEngine.parseAtRvVoltage("13.8V")!!, 0.01)

        // 4. Consumo instantâneo confiável via Speed-Density Sandero 1.0 e recusa quando parado ou incompleto
        val speedDensity = Elm327ProtocolEngine.computeReliableInstantConsumptionKmL(
            speedKmh = 80.0,
            mafGramsPerSec = null,
            rpm = 2700f,
            manifoldPressureKpa = 52,
            intakeAirTempC = 30,
            fuelType = "GASOLINA",
            shortTermFuelTrimPct = 0.0
        )
        assertNotNull(speedDensity)
        assertTrue(speedDensity!!.first in 6.0..25.0)
        assertTrue(speedDensity.second.contains("Speed-Density"))

        // Parado ou sem MAP não inventa consumo
        assertNull(
            Elm327ProtocolEngine.computeReliableInstantConsumptionKmL(
                speedKmh = 0.0,
                mafGramsPerSec = null,
                rpm = 850f,
                manifoldPressureKpa = 34,
                intakeAirTempC = 30,
                fuelType = "GASOLINA"
            )
        )
        assertNull(
            Elm327ProtocolEngine.computeReliableInstantConsumptionKmL(
                speedKmh = 60.0,
                mafGramsPerSec = null,
                rpm = 2500f,
                manifoldPressureKpa = null,
                intakeAirTempC = 30,
                fuelType = "GASOLINA"
            )
        )

        // 5. DTCs Mode 03 (KWP e ISO-TP multi-frame) e tradução em português simples
        val dtcKwp = Elm327ProtocolEngine.decodeDtcCodes("43 01 15 03 00 00 00", isPending = false)
        assertEquals(listOf("P0115", "P0300"), dtcKwp)

        val dtcIsoTp = Elm327ProtocolEngine.decodeDtcCodes(
            "0: 43 03 01 05 04 20\n1: 01 71 00 00 00 00 00",
            isPending = false
        )
        assertEquals(listOf("P0105", "P0420", "P0171"), dtcIsoTp)

        val explained = ObdDtcPortugueseCatalog.explain("P0115", isPending = false)
        assertTrue(explained.relatedSystem.contains("arrefecimento", ignoreCase = true))
        assertEquals(ObdDtcSeverity.URGENT, explained.severity)
        assertTrue(explained.vehicleCheckAdvice.contains("Verificar", ignoreCase = true))
    }

    @Test
    fun coordinator_connectsPollsRealSensorsMarksUnsupportedAndReconnectsOnDrop() {
        val adapter = ObdBluetoothDeviceItem(
            name = "OBDII ELM327 v1.5",
            address = "AA:BB:CC:DD:EE:FF",
            isPaired = true,
            isLikelyObdAdapter = true
        )
        var dropFirstSessionAfterReads = true
        val sessions = mutableListOf<FakeObdSession>()

        val gateway = FakeObdGateway(listOf(adapter)) { _, attempt ->
            val session = FakeObdSession { cmd, idx ->
                if (attempt == 1 && dropFirstSessionAfterReads && idx > 16) {
                    dropFirstSessionAfterReads = false
                    throw IOException("Bluetooth socket disconnected")
                }
                when (cmd) {
                    "ATZ" -> "ELM327 v1.5"
                    "ATE0", "ATL0", "ATS0", "ATH0", "ATAT1", "ATSP0" -> "OK"
                    "ATDP" -> "AUTO, ISO 14230-4 (KWP FAST)"
                    "ATRV" -> "14.1V"
                    "0100" -> "41 00 9E 3A 80 00" // Suporta RPM/Temp/Speed/MAP/IAT/Load/Throttle/STFT/LTFT, NÃO MAF(0110)
                    "0101" -> "41 01 81 07 65 00" // MIL acesa + 1 DTC
                    "03" -> "43 01 15 00 00 00 00" // P0115
                    "07" -> "47 00 00 00 00 00 00"
                    "010C" -> "41 0C 2E E0" // (0x2E*256+0xE0)/4 = 3000 RPM
                    "010D" -> "41 0D 44" // 68 km/h
                    "010B" -> "41 0B 38" // 56 kPa
                    "0111" -> "41 11 33" // 20%
                    "0105" -> "41 05 82" // 130 - 40 = 90 C
                    "010F" -> "41 0F 44" // 68 - 40 = 28 C
                    "0104" -> "41 04 50"
                    "0106" -> "41 06 82"
                    "0107" -> "41 07 7F"
                    else -> "NO DATA"
                }
            }
            sessions.add(session)
            Result.success(session)
        }

        val coordinator = ObdConnectionCoordinator(
            gateway = gateway,
            preferencesManager = preferencesManager,
            scope = testScope,
            pollIntervalMs = 20L,
            reconnectDelayMs = 40L
        )
        coordinator.updateActiveFuelType("GASOLINA")

        coordinator.startDeviceSearch()
        assertTrue(coordinator.snapshot.value.availableDevices.any { it.address == adapter.address })

        coordinator.selectDevice(adapter)
        coordinator.connect(adapter)

        val deadline = System.currentTimeMillis() + 5_000L
        while (System.currentTimeMillis() < deadline) {
            val s = coordinator.snapshot.value
            if (gateway.openCount >= 2 && s.isConnected && s.rpm != null && s.coolantTempC != null && s.instantConsumptionKmL != null) {
                break
            }
            Thread.sleep(25L)
        }

        val finalSnap = coordinator.snapshot.value
        assertTrue("Expected reconnected live session", finalSnap.isConnected && gateway.openCount >= 2)
        assertEquals("ISO 14230-4 (KWP FAST)", finalSnap.protocolName)
        assertEquals(3000.0f, finalSnap.rpm!!, 1f)
        assertEquals(90, finalSnap.coolantTempC)
        assertEquals(68, finalSnap.vehicleSpeedKmh)
        assertNotNull(finalSnap.instantConsumptionKmL)
        assertEquals(ObdPidSupportStatus.UNSUPPORTED, finalSnap.getPidStatus(Elm327ProtocolEngine.PID_MAF_FLOW))
        assertNull(finalSnap.mafGramsPerSec)
        assertEquals(listOf("P0115"), finalSnap.dtcs.map { it.code })
        // Jamais envia comando de escrita/limpeza
        assertTrue(sessions.all { sess -> sess.sentCommands.none { it == "04" || it == "08" || it.startsWith("ATPP") } })

        coordinator.disconnect(userInitiated = true)
        assertEquals(ObdConnectionState.DISCONNECTED, coordinator.snapshot.value.connectionState)
        assertNull(coordinator.snapshot.value.rpm)
        coordinator.release()
    }

    @Test
    fun tripPerformanceAndObdScreen_integrateRealReadingsWithoutDuplicatingSpeed_andStaySafeOffline() {
        val adapter = ObdBluetoothDeviceItem(
            name = "ELM327 Sandero",
            address = "11:22:33:44:55:66",
            isPaired = true,
            isLikelyObdAdapter = true
        )
        val gateway = FakeObdGateway(listOf(adapter)) { _, _ ->
            Result.success(
                FakeObdSession { cmd, _ ->
                    when (cmd) {
                        "ATZ" -> "ELM327 v1.5"
                        "ATE0", "ATL0", "ATS0", "ATH0", "ATAT1", "ATSP0" -> "OK"
                        "ATDP" -> "ISO 14230-4 KWP"
                        "ATRV" -> "13.9V"
                        "0100" -> "41 00 9E 3A 80 00"
                        "0101" -> "41 01 01 00 00 00"
                        "03" -> "43 03 00 00 00 00 00" // P0300 (6 bytes KWP)
                        "07" -> "47 00 00 00 00 00 00"
                        "010C" -> "41 0C 36 B0" // 3500 RPM
                        "010D" -> "41 0D 58" // 88 km/h (OBD)
                        "010B" -> "41 0B 3C" // 60 kPa
                        "0111" -> "41 11 40" // ~25%
                        "0105" -> "41 05 7D" // 85 C
                        "010F" -> "41 0F 46" // 30 C
                        "0104" -> "41 04 55"
                        "0106" -> "41 06 80"
                        "0107" -> "41 07 80"
                        else -> "NO DATA"
                    }
                }
            )
        }

        val obdCoordinator = ObdConnectionCoordinator(
            gateway = gateway,
            preferencesManager = preferencesManager,
            scope = testScope,
            pollIntervalMs = 25L
        )
        val obdVm = ObdConnectViewModel(obdCoordinator)

        val gpsCoordinator = TripGpsTrackingCoordinator(
            context = context,
            preferencesManager = preferencesManager,
            scope = testScope,
            serviceStarter = {},
            serviceStopper = {}
        )

        val activeTrip = runBlocking {
            val id = tripRepository.startTrip("Garagem", "Rodovia", 125_000.0, "TRABALHO", 1.10, "", System.currentTimeMillis() - 10_000L).getOrThrow()
            tripRepository.getById(id)!!
        }
        val nowTs = System.currentTimeMillis()
        runBlocking {
            gpsCoordinator.handleActiveTripChanged(activeTrip)
            gpsCoordinator.onLocationUpdateSync(Location(LocationManager.GPS_PROVIDER).apply {
                latitude = -23.5505; longitude = -46.6333; speed = 22.0f; accuracy = 6f; time = nowTs - 3_000L
            })
            gpsCoordinator.onLocationUpdateSync(Location(LocationManager.GPS_PROVIDER).apply {
                latitude = -23.5515; longitude = -46.6333; speed = 22.0f; accuracy = 6f; time = nowTs
            })
        }

        // Valida fonte de velocidade sem duplicidade: desconectado usa GPS (79 km/h), conectado usa OBD (88 km/h)
        val offlineTelemetry = TripPerformanceTelemetryBuilder.build(
            activeTrip = activeTrip,
            vehicle = null,
            fuelEntries = emptyList(),
            gpsSnapshot = gpsCoordinator.snapshot.value,
            obdSnapshot = obdCoordinator.snapshot.value
        )
        assertEquals(79 to TripSpeedSource.GPS, offlineTelemetry.resolveUnifiedSpeedWithSource(nowTs))

        val tripVm = ViewModelProvider(
            viewModelStore,
            TripViewModel.Factory(
                tripRepository = tripRepository,
                vehicleRepository = vehicleRepository,
                preferencesManager = preferencesManager,
                tollRepository = tollRepository,
                revenueRepository = revenueRepository,
                fuelRepository = fuelRepository,
                operationalCoordinator = TripOperationalCoordinator(),
                gpsTrackingCoordinator = gpsCoordinator,
                obdConnectionCoordinator = obdCoordinator
            )
        )[TripViewModel::class.java]

        var showObdScreen = true
        composeRule.setContent {
            AutovexTheme(motionEnabledOverride = false) {
                if (showObdScreen) {
                    val obdState = obdVm.uiState.collectAsStateWithLifecycle().value
                    AutovexObdConnectScreen(
                        uiState = obdState,
                        onRefreshDevices = { obdVm.refreshDevicesAndPermissions() },
                        onStartSearch = { obdVm.startSearch() },
                        onStopSearch = { obdVm.stopSearch() },
                        onSelectDevice = { obdVm.selectDevice(it) },
                        onConnect = { obdVm.connect(it) },
                        onDisconnect = { obdVm.disconnect() },
                        onReconnect = { obdVm.reconnect() },
                        onRefreshDiagnostics = { obdVm.refreshDiagnosticsReadOnly() },
                        onNavigateBack = { showObdScreen = false }
                    )
                } else {
                    val tripState = tripVm.uiState.collectAsStateWithLifecycle().value
                    TripManagementScreen(
                        uiState = tripState,
                        onSelectTab = { tripVm.selectTab(it) },
                        onStartTrip = { o, d, odo, p, r, ir, n -> tripVm.startTrip(o, d, odo, p, r, ir, n) },
                        onFinishTripWithDayCheck = { id, odo, c -> tripVm.finishActiveTrip(id, odo, c) },
                        onSetHomeAddress = {},
                        onMarkDayClosed = {},
                        onUnmarkDayClosed = {},
                        onSetShowDayClosedSummary = {},
                        onDeleteTrip = {},
                        onRefreshGpsStatus = { tripVm.refreshGpsStatus() },
                        onNavigateBack = {}
                    )
                }
            }
        }

        // 1. Na tela AUTOVEX OBD CONNECT, seleciona e conecta ao ELM327
        composeRule.waitUntil(5000) {
            composeRule.onAllNodesWithTag("obd_device_item_${adapter.address}").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("obd_device_item_${adapter.address}").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("btn_obd_connect").performClick()

        composeRule.waitUntil(5000) {
            obdCoordinator.snapshot.value.isConnected &&
                obdCoordinator.snapshot.value.rpm != null &&
                obdCoordinator.snapshot.value.coolantTempC != null &&
                obdCoordinator.snapshot.value.instantConsumptionKmL != null
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("obd_connection_status_title").assertTextContains("CONECTADO", substring = true)
        composeRule.onNodeWithTag("obd_param_rpm").performScrollTo().assertTextContains("3500 rpm", substring = true)
        composeRule.onNodeWithTag("obd_param_coolant").performScrollTo().assertTextContains("85 °C", substring = true)
        composeRule.onNodeWithTag("obd_param_speed").performScrollTo().assertTextContains("88 km/h", substring = true)
        composeRule.onNodeWithTag("obd_connect_scroll").performScrollToNode(hasTestTag("panel_obd_diagnostics"))
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("obd_dtc_card_P0300").performScrollTo().assertIsDisplayed()

        // 2. Muda para TripPerformance e valida integração real no cluster
        composeRule.runOnUiThread { showObdScreen = false }
        composeRule.waitForIdle()
        composeRule.waitUntil(5000) {
            composeRule.onAllNodesWithTag("tab_trips_performance").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("tab_trips_performance").performClick()
        composeRule.waitUntil(5000) {
            composeRule.onAllNodesWithTag("cluster_digital_speed_value").fetchSemanticsNodes().isNotEmpty()
        }

        composeRule.onNodeWithTag("cluster_digital_speed_value").assertTextContains("88")
        composeRule.onNodeWithTag("cluster_speed_source_label").assertTextContains("OBD", substring = true)
        composeRule.onNodeWithTag("cluster_coolant_temp_value").assertTextContains("85")
        composeRule.onNodeWithTag("trip_performance_obd_status_banner").assertTextContains("VEL: ECU (OBD)", substring = true)
        assertTrue(composeRule.onAllNodesWithTag("btn_trip_performance_start_trip").fetchSemanticsNodes().isEmpty())

        obdCoordinator.release()
    }

    @Test
    fun tripPerformance_streamsLiveObdDataWithoutActiveTrip() {
        val adapter = ObdBluetoothDeviceItem(
            name = "ELM327 Livre",
            address = "AA:11:22:33:44:55",
            isPaired = true,
            isLikelyObdAdapter = true
        )
        val gateway = FakeObdGateway(listOf(adapter)) { _, _ ->
            Result.success(
                FakeObdSession { cmd, _ ->
                    when (cmd) {
                        "ATZ" -> "ELM327 v1.5"
                        "ATE0", "ATL0", "ATS0", "ATH0", "ATAT1", "ATSP0" -> "OK"
                        "ATDP" -> "ISO 14230-4 KWP"
                        "ATRV" -> "14.0V"
                        "0100" -> "41 00 9E 3A 80 00"
                        "0101" -> "41 01 00 00 00 00"
                        "03" -> "43 00 00 00 00 00 00"
                        "07" -> "47 00 00 00 00 00 00"
                        "010C" -> "41 0C 27 10" // 2500 RPM
                        "010D" -> "41 0D 46" // 70 km/h (OBD)
                        "010B" -> "41 0B 34" // 52 kPa
                        "0111" -> "41 11 33"
                        "0105" -> "41 05 80" // 88 C
                        "010F" -> "41 0F 44" // 28 C
                        "0104" -> "41 04 50"
                        "0106" -> "41 06 80"
                        "0107" -> "41 07 80"
                        else -> "NO DATA"
                    }
                }
            )
        }

        val obdCoordinator = ObdConnectionCoordinator(
            gateway = gateway,
            preferencesManager = preferencesManager,
            scope = testScope,
            pollIntervalMs = 25L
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
                operationalCoordinator = TripOperationalCoordinator(),
                obdConnectionCoordinator = obdCoordinator
            )
        )[TripViewModel::class.java]

        var obdOpenClicks = 0
        composeRule.setContent {
            AutovexTheme(motionEnabledOverride = false) {
                val tripState = tripVm.uiState.collectAsStateWithLifecycle().value
                TripManagementScreen(
                    uiState = tripState,
                    onSelectTab = { tripVm.selectTab(it) },
                    onStartTrip = { o, d, odo, p, r, ir, n -> tripVm.startTrip(o, d, odo, p, r, ir, n) },
                    onFinishTripWithDayCheck = { id, odo, c -> tripVm.finishActiveTrip(id, odo, c) },
                    onSetHomeAddress = {},
                    onMarkDayClosed = {},
                    onUnmarkDayClosed = {},
                    onSetShowDayClosedSummary = {},
                    onDeleteTrip = {},
                    onOpenObdConnect = { obdOpenClicks++ },
                    onNavigateBack = {}
                )
            }
        }

        // Sem deslocamento ativo: abre aba TRIP PERFORMANCE e verifica botão OBD CONNECT disponível
        assertTrue(runBlocking { database.tripDao().getAllListSync().isEmpty() })
        composeRule.waitUntil(5000) {
            composeRule.onAllNodesWithTag("tab_trips_performance").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("tab_trips_performance").performClick()
        composeRule.waitUntil(5000) {
            composeRule.onAllNodesWithTag("btn_trip_performance_open_obd").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("btn_trip_performance_open_obd").performClick()
        assertEquals(1, obdOpenClicks)

        // Conecta ao adaptador OBD sem iniciar nenhum deslocamento
        obdCoordinator.connect(adapter)
        composeRule.waitUntil(5000) {
            obdCoordinator.snapshot.value.isConnected &&
                obdCoordinator.snapshot.value.vehicleSpeedKmh == 70 &&
                obdCoordinator.snapshot.value.coolantTempC == 88 &&
                obdCoordinator.snapshot.value.instantConsumptionKmL != null
        }

        // Cluster deve aparecer automaticamente com os dados reais do OBD e nenhuma viagem criada
        composeRule.waitUntil(5000) {
            composeRule.onAllNodesWithTag("cluster_digital_speed_value").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("cluster_digital_speed_value").assertTextContains("70")
        composeRule.onNodeWithTag("cluster_speed_source_label").assertTextContains("OBD", substring = true)
        composeRule.onNodeWithTag("cluster_coolant_temp_value").assertTextContains("88")
        composeRule.onNodeWithTag("trip_performance_obd_status_banner").assertTextContains("VEL: ECU (OBD)", substring = true)
        assertTrue(runBlocking { database.tripDao().getAllListSync().isEmpty() })

        obdCoordinator.release()
    }
}
