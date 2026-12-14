package com.example.features.obd

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertDoesNotExist
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollTo
import com.example.ui.theme.AutovexTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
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
import org.robolectric.annotation.Config
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, qualifiers = "w412dp-h915dp")
class ObdReliabilityPhase8Test {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var testScope: CoroutineScope

    @Before
    fun setUp() {
        testScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    }

    @After
    fun tearDown() {
        testScope.cancel()
    }

    private class ControllableSession(
        private val responder: (cmd: String) -> String
    ) : ObdTransportSession {
        @Volatile
        override var isConnected: Boolean = true

        override suspend fun sendCommand(command: String, timeoutMs: Long): String {
            Elm327ProtocolEngine.assertReadOnlyCommand(command)
            return responder(command)
        }

        override fun close() {
            isConnected = false
        }
    }

    private class SingleDeviceGateway(
        private val device: ObdBluetoothDeviceItem,
        private val sessionProvider: () -> ObdTransportSession
    ) : ObdBluetoothGateway {
        override fun isBluetoothSupported(): Boolean = true
        override fun isBluetoothEnabled(): Boolean = true
        override fun hasConnectPermission(): Boolean = true
        override fun hasScanPermission(): Boolean = true
        override fun getPairedDevices(): List<ObdBluetoothDeviceItem> = listOf(device)
        override fun startDiscovery(
            onDeviceFound: (ObdBluetoothDeviceItem) -> Unit,
            onFinished: () -> Unit
        ): Boolean {
            onFinished()
            return true
        }

        override fun stopDiscovery() {}

        override suspend fun openSession(deviceAddress: String): Result<ObdTransportSession> {
            return Result.success(sessionProvider())
        }

        override fun release() {}
    }

    @Test
    fun obdLiveSnapshot_twelveSecondBoundary_expiresIndividualPidsAndConsumption() {
        val baseTime = 1_000_000L
        val snapshot = ObdLiveSnapshot(
            connectionState = ObdConnectionState.CONNECTED,
            rpm = 2800f,
            vehicleSpeedKmh = 72,
            manifoldPressureKpa = 54,
            intakeAirTempC = 32,
            coolantTempC = 86,
            batteryVoltageV = 14.0,
            instantConsumptionKmL = 14.2,
            instantConsumptionSource = "ECU Speed-Density (MAP+IAT+RPM)",
            pidLastUpdatedMs = mapOf(
                Elm327ProtocolEngine.PID_ENGINE_RPM to baseTime + 5_000L,
                Elm327ProtocolEngine.PID_VEHICLE_SPEED to baseTime + 5_000L,
                Elm327ProtocolEngine.PID_INTAKE_MAP to baseTime + 5_000L,
                Elm327ProtocolEngine.PID_INTAKE_AIR_TEMP to baseTime, // Vai expirar primeiro
                Elm327ProtocolEngine.PID_COOLANT_TEMP to baseTime,
                OBD_ATRV_VOLTAGE_TIMESTAMP_KEY to baseTime + 4_000L
            )
        )

        // Com 11.999s desde a leitura de IAT/Coolant, todos ainda são válidos
        val atAlmostLimit = baseTime + 11_999L
        assertTrue(snapshot.isPidFresh(Elm327ProtocolEngine.PID_INTAKE_AIR_TEMP, atAlmostLimit))
        assertTrue(snapshot.areInstantConsumptionSensorsFresh(atAlmostLimit))
        assertEquals(ObdSensorFreshnessState.UPDATED, snapshot.getPidFreshnessState(Elm327ProtocolEngine.PID_INTAKE_AIR_TEMP, atAlmostLimit))

        // Exatamente no limite de 12.000ms ainda está dentro da janela
        val atExactLimit = baseTime + OBD_SENSOR_VALIDITY_TIMEOUT_MS
        assertTrue(snapshot.isPidFresh(Elm327ProtocolEngine.PID_INTAKE_AIR_TEMP, atExactLimit))
        assertNotNull(snapshot.expireStaleSensors(atExactLimit).instantConsumptionKmL)

        // Após 12 segundos (12.001ms), IAT e Coolant expiram; RPM/Speed/MAP/Tensão continuam válidos
        val afterLimit = baseTime + OBD_SENSOR_VALIDITY_TIMEOUT_MS + 1L
        assertFalse(snapshot.isPidFresh(Elm327ProtocolEngine.PID_INTAKE_AIR_TEMP, afterLimit))
        assertFalse(snapshot.isPidFresh(Elm327ProtocolEngine.PID_COOLANT_TEMP, afterLimit))
        assertTrue(snapshot.isPidFresh(Elm327ProtocolEngine.PID_ENGINE_RPM, afterLimit))
        assertTrue(snapshot.isVoltageFresh(afterLimit))
        assertFalse(snapshot.areInstantConsumptionSensorsFresh(afterLimit))
        assertEquals(ObdSensorFreshnessState.STALE_SIGNAL, snapshot.getPidFreshnessState(Elm327ProtocolEngine.PID_INTAKE_AIR_TEMP, afterLimit))
        assertEquals(ObdSensorFreshnessState.STALE_SIGNAL, snapshot.getInstantConsumptionFreshnessState(afterLimit))

        val expired = snapshot.expireStaleSensors(afterLimit)
        assertNull(expired.intakeAirTempC)
        assertNull(expired.coolantTempC)
        assertNull(expired.instantConsumptionKmL)
        assertNull(expired.instantConsumptionSource)
        assertEquals(2800f, expired.rpm!!, 0.1f)
        assertEquals(72, expired.vehicleSpeedKmh)
        assertEquals(14.0, expired.batteryVoltageV!!, 0.01)
    }

    @Test
    fun coordinator_stopsInstantConsumptionWhenRequiredSensorExceeds12s_resumesWhenFresh_andClearsTimestampsOnDisconnect() {
        val fakeClock = AtomicLong(2_000_000L)
        val failIntakeAirTemp = AtomicBoolean(false)

        val adapter = ObdBluetoothDeviceItem(
            name = "ELM327 Sandero PR8",
            address = "AA:11:22:33:44:55",
            isPaired = true,
            isLikelyObdAdapter = true
        )

        val gateway = SingleDeviceGateway(adapter) {
            ControllableSession { cmd ->
                when (cmd) {
                    "ATZ" -> "ELM327 v1.5"
                    "ATE0", "ATL0", "ATS0", "ATH0", "ATAT1", "ATSP0" -> "OK"
                    "ATDP" -> "ISO 14230-4 (KWP FAST)"
                    "ATRV" -> "14.1V"
                    "0100" -> "41 00 9E 3A 80 00"
                    "0101" -> "41 01 00 00 00 00"
                    "03" -> "43 00 00 00"
                    "07" -> "47 00 00 00"
                    "010C" -> "41 0C 2E E0" // 3000 RPM
                    "010D" -> "41 0D 46"    // 70 km/h
                    "010B" -> "41 0B 3A"    // 58 kPa
                    "0111" -> "41 11 38"    // ~22%
                    "0105" -> "41 05 80"    // 88 °C
                    "010F" -> if (failIntakeAirTemp.get()) "NO DATA" else "41 0F 44" // 28 °C
                    "0104" -> "41 04 52"
                    "0106" -> "41 06 80"
                    "0107" -> "41 07 80"
                    else -> "NO DATA"
                }
            }
        }

        val coordinator = ObdConnectionCoordinator(
            gateway = gateway,
            preferencesManager = null,
            scope = testScope,
            nowProvider = { fakeClock.get() },
            pollIntervalMs = 20L,
            reconnectDelayMs = 40L
        )
        coordinator.updateActiveFuelType("GASOLINA")
        coordinator.connect(adapter)

        val deadline1 = System.currentTimeMillis() + 5_000L
        while (System.currentTimeMillis() < deadline1) {
            val s = coordinator.snapshot.value
            if (s.isConnected && s.instantConsumptionKmL != null &&
                s.intakeAirTempC != null && s.manifoldPressureKpa != null &&
                s.engineLoadPct != null) {
                break
            }
            Thread.sleep(20L)
        }

        val healthy = coordinator.snapshot.value
        assertTrue(healthy.isConnected)
        assertNotNull(healthy.instantConsumptionKmL)
        assertNotNull(healthy.getPidLastUpdatedMs(Elm327ProtocolEngine.PID_INTAKE_AIR_TEMP))
        assertNotNull("MAP deve ser consultado e decodificado para o cálculo alternativo", healthy.manifoldPressureKpa)
        assertNotNull(healthy.getPidLastUpdatedMs(Elm327ProtocolEngine.PID_INTAKE_MAP))
        assertNotNull(healthy.getPidLastUpdatedMs(Elm327ProtocolEngine.PID_ENGINE_RPM))
        assertEquals(22.0, healthy.engineLoadPct!!, 0.1)
        assertNotNull("Carga do motor deve ser consultada e atualizada", healthy.getPidLastUpdatedMs(Elm327ProtocolEngine.PID_ENGINE_LOAD))

        // Sensor IAT (010F) passa a falhar enquanto os demais continuam respondendo
        failIntakeAirTemp.set(true)
        Thread.sleep(150L)

        // Avança 11s: ainda dentro do limite de 12s -> consumo permanece ativo
        fakeClock.addAndGet(11_000L)
        Thread.sleep(120L)
        val within12s = coordinator.snapshot.value
        assertNotNull("Consumo ainda deve ser exibido antes de 12s", within12s.instantConsumptionKmL)
        assertNotNull(within12s.intakeAirTempC)

        // Avança mais 2s (total 13s desde última leitura válida de IAT, mas outros PIDs acabaram de ser lidos após os +11s)
        fakeClock.addAndGet(2_000L)
        val deadlineStale = System.currentTimeMillis() + 4_000L
        while (System.currentTimeMillis() < deadlineStale) {
            val s = coordinator.snapshot.value
            if (s.getPidFreshnessState(Elm327ProtocolEngine.PID_INTAKE_AIR_TEMP, fakeClock.get()) ==
                ObdSensorFreshnessState.STALE_SIGNAL) break
            Thread.sleep(20L)
        }

        val staleState = coordinator.snapshot.value
        assertEquals("Último valor de IAT fica estável na tela", 28, staleState.intakeAirTempC)
        assertNotNull("Último cálculo fica disponível como referência, sem ser marcado como atual", staleState.instantConsumptionKmL)
        assertEquals(
            ObdSensorFreshnessState.STALE_SIGNAL,
            staleState.getPidFreshnessState(Elm327ProtocolEngine.PID_INTAKE_AIR_TEMP, fakeClock.get())
        )
        assertNotNull("RPM recente continua sendo exibido", staleState.rpm)

        // Restabelece leitura válida de IAT -> consumo instantâneo deve retornar automaticamente
        failIntakeAirTemp.set(false)
        val deadlineResume = System.currentTimeMillis() + 4_000L
        while (System.currentTimeMillis() < deadlineResume) {
            val s = coordinator.snapshot.value
            if (s.getPidFreshnessState(Elm327ProtocolEngine.PID_INTAKE_AIR_TEMP, fakeClock.get()) ==
                ObdSensorFreshnessState.UPDATED && s.instantConsumptionKmL != null) break
            Thread.sleep(20L)
        }
        val resumed = coordinator.snapshot.value
        assertEquals(28, resumed.intakeAirTempC)
        assertNotNull("Consumo instantâneo deve retomar automaticamente com sensores válidos", resumed.instantConsumptionKmL)

        // Desconexão limpa TODOS os horários de atualização por PID
        coordinator.disconnect(userInitiated = true)
        val disconnected = coordinator.snapshot.value
        assertEquals(ObdConnectionState.DISCONNECTED, disconnected.connectionState)
        assertTrue("Horários por PID devem ser limpos ao desconectar", disconnected.pidLastUpdatedMs.isEmpty())
        assertNull(disconnected.lastUpdatedMs)
        assertNull(disconnected.instantConsumptionKmL)
        coordinator.release()
    }

    @Test
    fun obdConnectScreen_keepsLastValuesVisibleAndUsesOnlyDriverFacingCards() {
        val baseTime = 5_000_000L
        var uiNowMs by mutableStateOf(baseTime + 4_000L)
        val liveSnapshot = ObdLiveSnapshot(
            connectionState = ObdConnectionState.CONNECTED,
            selectedDeviceName = "ELM327 Sandero",
            selectedDeviceAddress = "00:11:22:33:44:55",
            protocolName = "ISO 14230-4",
            statusMessage = "Conectado ao ELM327",
            rpm = 3500f,
            vehicleSpeedKmh = 88,
            engineLoadPct = 22.0,
            coolantTempC = 85,
            intakeAirTempC = 30,
            manifoldPressureKpa = 60,
            batteryVoltageV = 13.9,
            instantConsumptionKmL = 13.4,
            instantConsumptionSource = "ECU Speed-Density (MAP+IAT+RPM)",
            supportedPids = mapOf(
                Elm327ProtocolEngine.PID_ENGINE_RPM to ObdPidSupportStatus.SUPPORTED,
                Elm327ProtocolEngine.PID_VEHICLE_SPEED to ObdPidSupportStatus.SUPPORTED,
                Elm327ProtocolEngine.PID_ENGINE_LOAD to ObdPidSupportStatus.SUPPORTED,
                Elm327ProtocolEngine.PID_COOLANT_TEMP to ObdPidSupportStatus.SUPPORTED,
                Elm327ProtocolEngine.PID_INTAKE_AIR_TEMP to ObdPidSupportStatus.SUPPORTED,
                Elm327ProtocolEngine.PID_INTAKE_MAP to ObdPidSupportStatus.SUPPORTED
            ),
            pidLastUpdatedMs = mapOf(
                Elm327ProtocolEngine.PID_ENGINE_RPM to baseTime + 3_000L,
                Elm327ProtocolEngine.PID_VEHICLE_SPEED to baseTime + 3_000L,
                Elm327ProtocolEngine.PID_ENGINE_LOAD to baseTime + 3_000L,
                Elm327ProtocolEngine.PID_INTAKE_MAP to baseTime + 3_000L,
                Elm327ProtocolEngine.PID_INTAKE_AIR_TEMP to baseTime, // Vai expirar primeiro
                Elm327ProtocolEngine.PID_COOLANT_TEMP to baseTime,
                OBD_ATRV_VOLTAGE_TIMESTAMP_KEY to baseTime + 3_000L
            ),
            lastSuccessfulEcuResponseMs = baseTime + 3_000L,
            lastUpdatedMs = baseTime + 3_000L
        )
        var snapshotState by mutableStateOf(liveSnapshot)

        composeRule.setContent {
            AutovexTheme(motionEnabledOverride = false) {
                AutovexObdConnectScreen(
                    uiState = snapshotState,
                    onRefreshDevices = {},
                    onStartSearch = {},
                    onStopSearch = {},
                    onSelectDevice = {},
                    onConnect = {},
                    onDisconnect = {},
                    onReconnect = {},
                    onRefreshDiagnostics = {},
                    onNavigateBack = {},
                    nowProvider = { uiNowMs }
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("obd_param_instant_consumption").performScrollTo()
            .assertTextContains("13,4 km/L", substring = true)
        composeRule.onNodeWithTag("obd_param_instant_consumption_status", useUnmergedTree = true)
            .assertTextContains("AO VIVO", substring = true)
        composeRule.onNodeWithTag("obd_param_coolant").performScrollTo()
            .assertTextContains("85 °C", substring = true)
        composeRule.onNodeWithTag("obd_param_load").performScrollTo()
            .assertTextContains("CARGA DO MOTOR", substring = true)
            .assertTextContains("22 %", substring = true)
        // Acelerador, IAT e MAP permanecem ocultos; só a carga útil ao motorista foi restaurada.
        composeRule.onNodeWithTag("obd_param_throttle").assertDoesNotExist()
        composeRule.onNodeWithTag("obd_param_iat").assertDoesNotExist()
        composeRule.onNodeWithTag("obd_param_map").assertDoesNotExist()

        // Avança o relógio para 12.500ms após baseTime -> Coolant e IAT passam do limite de 12s
        composeRule.runOnUiThread {
            uiNowMs = baseTime + 12_500L
            snapshotState = liveSnapshot.copy(lastUpdatedMs = uiNowMs)
        }
        composeRule.waitForIdle()

        // Mesmo após a janela de validade, o último número permanece estável na tela.
        composeRule.onNodeWithTag("obd_param_coolant").performScrollTo()
            .assertTextContains("85 °C", substring = true)
        composeRule.onNodeWithTag("obd_param_instant_consumption").performScrollTo()
            .assertTextContains("13,4 km/L", substring = true)
        // RPM ainda está dentro dos 12s e também permanece estável.
        composeRule.onNodeWithTag("obd_param_rpm").performScrollTo()
            .assertTextContains("3500 rpm", substring = true)
        composeRule.onNodeWithTag("obd_live_summary_freshness_badge", useUnmergedTree = true)
            .assertTextContains("AO VIVO", substring = true)
    }

    @Test
    fun stationaryVehicle_keepsEcuLiveAndDoesNotMarkConsumptionAsStale() {
        val now = 9_000_000L
        val snapshot = ObdLiveSnapshot(
            connectionState = ObdConnectionState.CONNECTED,
            rpm = 850f,
            vehicleSpeedKmh = 0,
            coolantTempC = 88,
            batteryVoltageV = 14.1,
            pidLastUpdatedMs = mapOf(
                Elm327ProtocolEngine.PID_ENGINE_RPM to now,
                Elm327ProtocolEngine.PID_VEHICLE_SPEED to now,
                Elm327ProtocolEngine.PID_COOLANT_TEMP to now,
                OBD_ATRV_VOLTAGE_TIMESTAMP_KEY to now,
                Elm327ProtocolEngine.PID_MAF_FLOW to now - OBD_SENSOR_VALIDITY_TIMEOUT_MS - 1L
            ),
            lastSuccessfulEcuResponseMs = now,
            lastUpdatedMs = now
        )

        assertEquals(
            ObdSensorFreshnessState.UPDATED,
            snapshot.getEcuCommunicationFreshnessState(now)
        )
        assertEquals(
            ObdSensorFreshnessState.UPDATED,
            snapshot.getInstantConsumptionFreshnessState(now)
        )
        assertNull(snapshot.expireStaleSensors(now).instantConsumptionKmL)

        val afterCommunicationTimeout = now + OBD_SENSOR_VALIDITY_TIMEOUT_MS + 1L
        assertEquals(
            ObdSensorFreshnessState.STALE_SIGNAL,
            snapshot.getEcuCommunicationFreshnessState(afterCommunicationTimeout)
        )
    }

    @Test
    fun obdConnectScreen_stationaryVehicle_showsStableLiveEcuAndStoppedConsumption() {
        val now = 10_000_000L
        val snapshot = ObdLiveSnapshot(
            connectionState = ObdConnectionState.CONNECTED,
            selectedDeviceName = "ELM327 Sandero",
            rpm = 850f,
            vehicleSpeedKmh = 0,
            coolantTempC = 88,
            batteryVoltageV = 14.1,
            pidLastUpdatedMs = mapOf(
                Elm327ProtocolEngine.PID_ENGINE_RPM to now,
                Elm327ProtocolEngine.PID_VEHICLE_SPEED to now,
                Elm327ProtocolEngine.PID_COOLANT_TEMP to now,
                OBD_ATRV_VOLTAGE_TIMESTAMP_KEY to now,
                Elm327ProtocolEngine.PID_MAF_FLOW to now - OBD_SENSOR_VALIDITY_TIMEOUT_MS - 1L
            ),
            lastSuccessfulEcuResponseMs = now,
            lastUpdatedMs = now
        )

        composeRule.setContent {
            AutovexTheme(motionEnabledOverride = false) {
                AutovexObdConnectScreen(
                    uiState = snapshot,
                    onRefreshDevices = {},
                    onStartSearch = {},
                    onStopSearch = {},
                    onSelectDevice = {},
                    onConnect = {},
                    onDisconnect = {},
                    onReconnect = {},
                    onRefreshDiagnostics = {},
                    onNavigateBack = {},
                    nowProvider = { now }
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("obd_param_instant_consumption").performScrollTo()
            .assertTextContains("Veículo parado", substring = true)
        composeRule.onNodeWithTag("obd_live_summary_freshness_badge", useUnmergedTree = true)
            .assertTextContains("AO VIVO", substring = true)
    }

    @Test
    fun obdTimestampFreshness_rejectsSubtractionOverflow() {
        val snapshot = ObdLiveSnapshot(
            connectionState = ObdConnectionState.CONNECTED,
            rpm = 2_000f,
            pidLastUpdatedMs = mapOf(Elm327ProtocolEngine.PID_ENGINE_RPM to Long.MAX_VALUE)
        )

        assertFalse(snapshot.isPidFresh(Elm327ProtocolEngine.PID_ENGINE_RPM, Long.MIN_VALUE))
    }

}
