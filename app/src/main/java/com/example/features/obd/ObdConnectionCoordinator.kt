package com.example.features.obd

import com.example.core.datastore.PreferencesManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.IOException

/**
 * Coordenador central de conexão e telemetria real ELM327 (AUTOVEX OBD CONNECT).
 *
 * Responsabilidades:
 * - Gerenciar busca, seleção, conexão, desconexão e reconexão controlada via Bluetooth Classic (SPP).
 * - Auditar suporte real de PIDs da ECU via bitmaps (`0100`, `0120`, `0140`) sem presumir disponibilidade.
 * - Consultar leituras em tempo real e códigos de falha em modo estritamente SOMENTE LEITURA.
 * - Expor `snapshot: StateFlow<ObdLiveSnapshot>` para a tela AUTOVEX OBD CONNECT e o painel TRIP PERFORMANCE.
 */
class ObdConnectionCoordinator(
    private val gateway: ObdBluetoothGateway,
    private val preferencesManager: PreferencesManager? = null,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
    private val nowProvider: () -> Long = { System.currentTimeMillis() },
    private val pollIntervalMs: Long = 350L,
    private val reconnectDelayMs: Long = 1_500L
) {
    // Estado interno recebe cada resposta do ELM327; a UI recebe apenas snapshots consolidados.
    private val _snapshot = MutableStateFlow(ObdLiveSnapshot())
    private val _publishedSnapshot = MutableStateFlow(_snapshot.value)
    val snapshot: StateFlow<ObdLiveSnapshot> = _publishedSnapshot.asStateFlow()

    /** Atualiza o estado interno e, por padrão, publica imediatamente mudanças não telemétricas. */
    private fun updateSnapshot(
        publishImmediately: Boolean = true,
        transform: (ObdLiveSnapshot) -> ObdLiveSnapshot
    ) {
        _snapshot.update(transform)
        if (publishImmediately) _publishedSnapshot.value = _snapshot.value
    }

    @Volatile
    private var activeSession: ObdTransportSession? = null

    @Volatile
    private var connectionJob: Job? = null

    @Volatile
    private var userRequestedDisconnect = false

    @Volatile
    private var activeFuelType: String? = null

    @Volatile
    private var appInForeground: Boolean = true

    @Volatile
    private var activeTripInProgress: Boolean = false

    @Volatile
    private var clearingDtcCodes: Boolean = false

    private val backgroundIdlePollIntervalMs: Long = 1_000L

    private var lastDeviceAddress: String? = null
    private var lastDeviceName: String? = null

    init {
        preferencesManager?.let { prefs ->
            scope.launch {
                val saved = prefs.readObdLastDevice()
                if (saved != null) {
                    lastDeviceName = saved.first
                    lastDeviceAddress = saved.second
                    updateSnapshot { cur ->
                        if (cur.selectedDeviceAddress == null) {
                            cur.copy(
                                selectedDeviceName = saved.first,
                                selectedDeviceAddress = saved.second
                            )
                        } else {
                            cur
                        }
                    }
                }
                refreshAvailabilityAndPairedDevices()
            }
        } ?: refreshAvailabilityAndPairedDevices()
    }

    fun setAppInForeground(inForeground: Boolean) {
        appInForeground = inForeground
    }

    fun setActiveTripInProgress(active: Boolean) {
        activeTripInProgress = active
    }

    fun updateActiveFuelType(fuelType: String?) {
        activeFuelType = fuelType?.trim()?.takeIf { it.isNotEmpty() }
    }

    fun refreshAvailabilityAndPairedDevices() {
        val supported = gateway.isBluetoothSupported()
        val enabled = gateway.isBluetoothEnabled()
        val hasConnect = gateway.hasConnectPermission()
        val paired = if (supported && hasConnect) gateway.getPairedDevices() else emptyList()

        updateSnapshot { cur ->
            val mergedDevices = mergeDeviceLists(paired, cur.availableDevices.filter { !it.isPaired })
            val nextState = when {
                cur.isConnected || cur.isConnectingOrInitializing -> cur.connectionState
                !supported -> ObdConnectionState.ERROR
                !hasConnect -> ObdConnectionState.PERMISSION_REQUIRED
                !enabled -> ObdConnectionState.BLUETOOTH_DISABLED
                cur.isScanning -> ObdConnectionState.SEARCHING_DEVICES
                else -> ObdConnectionState.DISCONNECTED
            }
            val nextMessage = when {
                cur.isConnected || cur.isConnectingOrInitializing -> cur.statusMessage
                !supported -> "Este aparelho não possui hardware Bluetooth."
                !hasConnect -> "Permissão Bluetooth necessária para localizar e conectar o adaptador ELM327."
                !enabled -> "Bluetooth desativado. Ative o Bluetooth do celular para conectar ao ELM327."
                paired.isEmpty() && !cur.isScanning -> "Nenhum adaptador pareado encontrado. Toque em Procurar para buscar."
                !cur.isScanning -> cur.statusMessage.ifBlank { "Adaptador ELM327 desconectado." }
                else -> cur.statusMessage
            }
            cur.copy(
                connectionState = nextState,
                statusMessage = nextMessage,
                availableDevices = mergedDevices
            )
        }
    }

    fun startDeviceSearch() {
        refreshAvailabilityAndPairedDevices()
        if (!gateway.isBluetoothSupported()) return
        if (!gateway.hasConnectPermission() || !gateway.hasScanPermission()) {
            updateSnapshot {
                it.copy(
                    connectionState = ObdConnectionState.PERMISSION_REQUIRED,
                    isScanning = false,
                    statusMessage = "Conceda as permissões de Bluetooth/Localização para procurar o ELM327."
                )
            }
            return
        }
        if (!gateway.isBluetoothEnabled()) {
            updateSnapshot {
                it.copy(
                    connectionState = ObdConnectionState.BLUETOOTH_DISABLED,
                    isScanning = false,
                    statusMessage = "Ative o Bluetooth do celular antes de procurar o adaptador."
                )
            }
            return
        }

        val paired = gateway.getPairedDevices()
        updateSnapshot {
            it.copy(
                connectionState = if (it.isConnected) ObdConnectionState.CONNECTED else ObdConnectionState.SEARCHING_DEVICES,
                isScanning = true,
                availableDevices = paired,
                lastErrorMessage = null,
                statusMessage = "Procurando adaptadores Bluetooth ELM327 próximos..."
            )
        }

        val started = gateway.startDiscovery(
            onDeviceFound = { found ->
                updateSnapshot { cur ->
                    cur.copy(availableDevices = mergeDeviceLists(cur.availableDevices, listOf(found)))
                }
            },
            onFinished = {
                updateSnapshot { cur ->
                    val finishedState = if (cur.isConnected) {
                        ObdConnectionState.CONNECTED
                    } else {
                        ObdConnectionState.DISCONNECTED
                    }
                    cur.copy(
                        connectionState = finishedState,
                        isScanning = false,
                        statusMessage = if (cur.isConnected) {
                            cur.statusMessage
                        } else if (cur.availableDevices.isEmpty()) {
                            "Busca concluída sem encontrar dispositivos. Pareie o ELM327 nas configurações do Android se necessário."
                        } else {
                            "Busca concluída. Selecione o adaptador ELM327 para conectar."
                        }
                    )
                }
            }
        )

        if (!started) {
            updateSnapshot { cur ->
                cur.copy(
                    connectionState = if (cur.isConnected) ObdConnectionState.CONNECTED else ObdConnectionState.DISCONNECTED,
                    isScanning = false,
                    statusMessage = if (paired.isNotEmpty()) {
                        "Exibindo ${paired.size} dispositivo(s) pareado(s). Selecione seu ELM327."
                    } else {
                        "Não foi possível iniciar a busca Bluetooth no momento."
                    }
                )
            }
        }
    }

    fun stopDeviceSearch() {
        gateway.stopDiscovery()
        updateSnapshot { cur ->
            cur.copy(
                isScanning = false,
                connectionState = if (cur.connectionState == ObdConnectionState.SEARCHING_DEVICES) {
                    ObdConnectionState.DISCONNECTED
                } else {
                    cur.connectionState
                }
            )
        }
    }

    fun selectDevice(device: ObdBluetoothDeviceItem) {
        lastDeviceAddress = device.address
        lastDeviceName = device.name
        updateSnapshot {
            it.copy(
                selectedDeviceName = device.name,
                selectedDeviceAddress = device.address,
                lastErrorMessage = null,
                statusMessage = "Adaptador selecionado: ${device.name}."
            )
        }
        preferencesManager?.let { prefs ->
            scope.launch { prefs.saveObdLastDevice(device.name, device.address) }
        }
    }

    fun connect(device: ObdBluetoothDeviceItem? = null) {
        val targetAddress = device?.address
            ?: _snapshot.value.selectedDeviceAddress
            ?: lastDeviceAddress
        val targetName = device?.name
            ?: _snapshot.value.selectedDeviceName
            ?: lastDeviceName
            ?: targetAddress

        if (targetAddress.isNullOrBlank()) {
            updateSnapshot {
                it.copy(
                    lastErrorMessage = "Selecione primeiro um adaptador ELM327 na lista de dispositivos.",
                    statusMessage = "Nenhum adaptador selecionado."
                )
            }
            return
        }

        if (!gateway.isBluetoothSupported()) {
            updateSnapshot {
                it.copy(
                    connectionState = ObdConnectionState.ERROR,
                    statusMessage = "Bluetooth indisponível neste dispositivo."
                )
            }
            return
        }
        if (!gateway.hasConnectPermission()) {
            updateSnapshot {
                it.copy(
                    connectionState = ObdConnectionState.PERMISSION_REQUIRED,
                    statusMessage = "Permissão de Bluetooth necessária para conectar ao ELM327."
                )
            }
            return
        }
        if (!gateway.isBluetoothEnabled()) {
            updateSnapshot {
                it.copy(
                    connectionState = ObdConnectionState.BLUETOOTH_DISABLED,
                    statusMessage = "Bluetooth desativado. Ative para conectar ao adaptador."
                )
            }
            return
        }

        stopDeviceSearch()
        userRequestedDisconnect = false
        lastDeviceAddress = targetAddress
        lastDeviceName = targetName
        connectionJob?.cancel()
        closeActiveSessionOnly()

        updateSnapshot {
            it.copy(
                connectionState = ObdConnectionState.CONNECTING,
                selectedDeviceName = targetName,
                selectedDeviceAddress = targetAddress,
                lastErrorMessage = null,
                statusMessage = "Conectando ao adaptador $targetName..."
            )
        }

        preferencesManager?.let { prefs ->
            scope.launch { prefs.saveObdLastDevice(targetName ?: targetAddress, targetAddress) }
        }

        connectionJob = scope.launch {
            connectAndPollLoop(
                deviceName = targetName ?: targetAddress,
                deviceAddress = targetAddress
            )
        }
    }

    fun reconnectLastOrSelected() {
        val addr = _snapshot.value.selectedDeviceAddress ?: lastDeviceAddress
        val name = _snapshot.value.selectedDeviceName ?: lastDeviceName
        if (addr.isNullOrBlank()) {
            updateSnapshot {
                it.copy(statusMessage = "Selecione um adaptador ELM327 antes de reconectar.")
            }
            return
        }
        connect(
            ObdBluetoothDeviceItem(
                name = name ?: addr,
                address = addr,
                isPaired = true,
                isLikelyObdAdapter = AndroidBluetoothObdManager.isLikelyObdName(name)
            )
        )
    }

    fun disconnect(userInitiated: Boolean = true) {
        userRequestedDisconnect = userInitiated
        connectionJob?.cancel()
        connectionJob = null
        closeActiveSessionOnly()
        updateSnapshot { cur ->
            cur.copy(
                connectionState = ObdConnectionState.DISCONNECTED,
                protocolName = null,
                statusMessage = if (userInitiated) {
                    "Desconectado do adaptador ELM327."
                } else {
                    cur.statusMessage
                },
                rpm = null,
                coolantTempC = null,
                vehicleSpeedKmh = null,
                engineLoadPct = null,
                throttlePositionPct = null,
                intakeAirTempC = null,
                manifoldPressureKpa = null,
                mafGramsPerSec = null,
                batteryVoltageV = null,
                shortTermFuelTrimPct = null,
                longTermFuelTrimPct = null,
                instantConsumptionKmL = null,
                instantConsumptionSource = null,
                milActive = null,
                ecuDtcCount = null,
                supportedPids = emptyMap(),
                pidLastUpdatedMs = emptyMap(),
                lastDtcReadTimestampMs = null,
                lastUpdatedMs = null
            )
        }
    }

    /**
     * Reavalia imediatamente a janela de validade de 12 segundos dos sensores e suspende
     * qualquer leitura ou cálculo de consumo instantâneo com sinal desatualizado.
     */
    fun evaluateSensorFreshness(nowMs: Long = nowProvider()) {
        updateSnapshot { cur ->
            if (!cur.isConnected) return@updateSnapshot cur
            recomputeWithFreshness(cur, nowMs)
        }
    }

    fun refreshDiagnosticsReadOnly() {
        val session = activeSession
        if (session == null || !session.isConnected) {
            updateSnapshot {
                it.copy(statusMessage = "Conecte-se ao ELM327 antes de consultar códigos de falha.")
            }
            return
        }
        scope.launch {
            runCatching {
                readDiagnosticsInternal(session)
            }.onFailure { err ->
                updateSnapshot {
                    it.copy(lastErrorMessage = "Falha ao ler códigos de falha: ${err.message ?: "erro de comunicação"}")
                }
            }
        }
    }

    /**
     * Limpa DTCs somente após confirmação explícita na interface. A operação usa um canal
     * dedicado do transporte (Mode 04), nunca o sendCommand genérico, e relê a ECU em seguida.
     */
    @Synchronized
    fun clearDtcCodes() {
        val session = activeSession
        if (session == null || !session.isConnected) {
            updateSnapshot {
                it.copy(lastErrorMessage = "Conecte-se ao ELM327 antes de apagar códigos de falha.")
            }
            return
        }
        if (clearingDtcCodes) return
        clearingDtcCodes = true
        scope.launch {
            var ecuAcceptedClear = false
            updateSnapshot {
                it.copy(
                    lastErrorMessage = null,
                    statusMessage = "Solicitando limpeza dos códigos à central eletrônica..."
                )
            }
            try {
                val response = session.sendClearDtcCommand(timeoutMs = 5_000L)
                if (!Elm327ProtocolEngine.isClearDtcResponseSuccessful(response)) {
                    throw IOException(
                        "A ECU não confirmou a limpeza. Resposta: ${response.trim().ifBlank { "sem resposta" }}"
                    )
                }
                ecuAcceptedClear = true
                updateSnapshot {
                    it.copy(
                        dtcsBeforeLastClear = it.dtcs,
                        lastDtcClearTimestampMs = nowProvider()
                    )
                }
                readDiagnosticsInternal(session)
                updateSnapshot {
                    it.copy(
                        statusMessage = if (it.dtcs.isEmpty()) {
                            "Comando aceito pela ECU. Nova leitura concluída; nenhum DTC confirmado ou pendente foi retornado."
                        } else {
                            "Comando aceito, mas ainda há códigos registrados. Verifique falhas permanentes ou causas ainda presentes."
                        },
                        lastErrorMessage = null
                    )
                }
            } catch (err: Exception) {
                updateSnapshot {
                    it.copy(
                        statusMessage = if (ecuAcceptedClear) {
                            "A ECU aceitou a limpeza, mas não foi possível concluir a releitura dos códigos."
                        } else {
                            "A operação de limpeza não foi confirmada pela central."
                        },
                        lastErrorMessage = if (ecuAcceptedClear) {
                            "A limpeza foi aceita; falha ao confirmar o resultado: ${err.message ?: "erro de comunicação"}"
                        } else {
                            "Não foi possível apagar os códigos: ${err.message ?: "falha de comunicação"}"
                        }
                    )
                }
            } finally {
                clearingDtcCodes = false
            }
        }
    }

    fun release() {
        disconnect(userInitiated = true)
        gateway.release()
        scope.cancel()
    }

    private suspend fun connectAndPollLoop(
        deviceName: String,
        deviceAddress: String
    ) {
        var attempt = 0
        val maxReconnectAttempts = 3

        while (scope.isActive && !userRequestedDisconnect) {
            if (attempt > 0) {
                updateSnapshot {
                    it.clearLiveTelemetry().copy(
                        connectionState = ObdConnectionState.RECONNECTING,
                        statusMessage = "Conexão perdida. Reconectando ao ELM327 ($attempt/$maxReconnectAttempts)..."
                    )
                }
                delay(reconnectDelayMs)
                if (userRequestedDisconnect) return
            }

            val openResult = gateway.openSession(deviceAddress)
            val session = openResult.getOrNull()
            if (session == null) {
                val errMsg = openResult.exceptionOrNull()?.message
                    ?: "Não foi possível abrir canal Bluetooth com $deviceName."
                if (attempt == 0 || attempt >= maxReconnectAttempts) {
                    updateSnapshot {
                        it.clearLiveTelemetry().copy(
                            connectionState = ObdConnectionState.ERROR,
                            lastErrorMessage = errMsg,
                            statusMessage = "Falha ao conectar em $deviceName."
                        )
                    }
                    return
                }
                attempt++
                continue
            }

            activeSession = session
            try {
                updateSnapshot {
                    it.clearLiveTelemetry().copy(
                        connectionState = ObdConnectionState.INITIALIZING_ECU,
                        statusMessage = "Inicializando ELM327 e identificando parâmetros da ECU..."
                    )
                }

                // 1. Handshake inicial seguro
                for (cmd in Elm327ProtocolEngine.INIT_COMMANDS) {
                    session.sendCommand(cmd, timeoutMs = if (cmd == "ATZ") 2_500L else 1_500L)
                }

                val protocolResp = session.sendCommand("ATDP", timeoutMs = 1_500L)
                val protocolName = Elm327ProtocolEngine.parseProtocolDescription(protocolResp)

                // 2. Descoberta real de PIDs suportados via bitmaps OBD-II (jamais presumir suporte)
                val discoveredSupported = linkedSetOf<Int>()
                val map0100 = Elm327ProtocolEngine.decodeSupportedPidsBitmap(
                    session.sendCommand("0100", timeoutMs = 3_000L),
                    basePid = 0x00
                )
                discoveredSupported.addAll(map0100)

                if (0x20 in map0100) {
                    val map0120 = Elm327ProtocolEngine.decodeSupportedPidsBitmap(
                        session.sendCommand("0120", timeoutMs = 2_500L),
                        basePid = 0x20
                    )
                    discoveredSupported.addAll(map0120)
                    if (0x40 in map0120) {
                        val map0140 = Elm327ProtocolEngine.decodeSupportedPidsBitmap(
                            session.sendCommand("0140", timeoutMs = 2_500L),
                            basePid = 0x40
                        )
                        discoveredSupported.addAll(map0140)
                    }
                }

                val supportMap = Elm327ProtocolEngine.MONITORED_MODE_01_PIDS.associateWith { pid ->
                    if (discoveredSupported.isEmpty()) {
                        ObdPidSupportStatus.UNKNOWN
                    } else if (pid in discoveredSupported) {
                        ObdPidSupportStatus.SUPPORTED
                    } else {
                        ObdPidSupportStatus.UNSUPPORTED
                    }
                }

                val initialVoltage = Elm327ProtocolEngine.parseAtRvVoltage(
                    session.sendCommand("ATRV", timeoutMs = 1_500L)
                )
                val connectedAtMs = nowProvider()

                updateSnapshot { cur ->
                    val nextTimes = if (initialVoltage != null) {
                        mapOf(OBD_ATRV_VOLTAGE_TIMESTAMP_KEY to connectedAtMs)
                    } else {
                        emptyMap()
                    }
                    cur.copy(
                        connectionState = ObdConnectionState.CONNECTED,
                        protocolName = protocolName,
                        supportedPids = supportMap,
                        batteryVoltageV = initialVoltage,
                        pidLastUpdatedMs = nextTimes,
                        lastErrorMessage = null,
                        statusMessage = if (discoveredSupported.isNotEmpty()) {
                            "Conectado ao ELM327 (${protocolName ?: "OBD-II"}) • ${supportMap.count { e -> e.value == ObdPidSupportStatus.SUPPORTED }} parâmetros suportados."
                        } else {
                            "Conectado ao ELM327 (${protocolName ?: "OBD-II"}). Aguardando resposta da central."
                        },
                        lastUpdatedMs = connectedAtMs
                    )
                }

                // 3. Leitura inicial de códigos de falha (SOMENTE LEITURA)
                readDiagnosticsInternal(session)

                // Reconexão bem-sucedida reinicia contador de tentativas
                attempt = 0

                // 4. Loop leve de polling respeitando os PIDs efetivamente suportados
                runPollingLoop(session, discoveredSupported)

                // Se saiu do loop sem cancelamento manual, tenta reconexão controlada
                if (userRequestedDisconnect || !scope.isActive) return
                closeActiveSessionOnly()
                attempt++
                if (attempt > maxReconnectAttempts) {
                    updateSnapshot {
                        it.clearLiveTelemetry().copy(
                            connectionState = ObdConnectionState.DISCONNECTED,
                            lastErrorMessage = "Não foi possível reconectar ao adaptador ELM327.",
                            statusMessage = "Conexão com ELM327 encerrada após tentativas de reconexão."
                        )
                    }
                    return
                }
            } catch (ce: CancellationException) {
                closeActiveSessionOnly()
                throw ce
            } catch (io: IOException) {
                closeActiveSessionOnly()
                if (userRequestedDisconnect) return
                attempt++
                if (attempt > maxReconnectAttempts) {
                    updateSnapshot {
                        it.clearLiveTelemetry().copy(
                            connectionState = ObdConnectionState.ERROR,
                            lastErrorMessage = io.message ?: "Conexão Bluetooth perdida com o ELM327.",
                            statusMessage = "Não foi possível reconectar ao adaptador ELM327."
                        )
                    }
                    return
                }
            } catch (ex: Exception) {
                closeActiveSessionOnly()
                updateSnapshot {
                    it.clearLiveTelemetry().copy(
                        connectionState = ObdConnectionState.ERROR,
                        lastErrorMessage = ex.message ?: "Erro de comunicação com a central eletrônica.",
                        statusMessage = "Erro na leitura OBD-II."
                    )
                }
                return
            }
        }
    }

    private suspend fun runPollingLoop(
        session: ObdTransportSession,
        discoveredSupported: Set<Int>
    ) {
        val canQueryPid: (Int) -> Boolean = { pid ->
            discoveredSupported.isEmpty() || pid in discoveredSupported
        }
        // Os três PIDs abaixo alimentam o consumo instantâneo. Consultá-los em
        // rodízio junto com temperatura/tensão fazia cada um ultrapassar a janela
        // de validade de 12s, impedindo que MAF ou MAP+IAT+RPM ficassem válidos juntos.
        // Mantemos esse pequeno grupo atualizado em todo ciclo, sem alterar o estado visual.
        val consumptionPidsOrder = listOf(
            Elm327ProtocolEngine.PID_MAF_FLOW,
            Elm327ProtocolEngine.PID_INTAKE_MAP,
            Elm327ProtocolEngine.PID_INTAKE_AIR_TEMP
        ).filter(canQueryPid)

        // Indicadores úteis ao motorista permanecem em rodízio, sem atrasar
        // o grupo de sensores do consumo instantâneo.
        val slowPidsOrder = listOf(
            Elm327ProtocolEngine.PID_COOLANT_TEMP,
            Elm327ProtocolEngine.PID_CONTROL_MODULE_VOLTAGE,
            Elm327ProtocolEngine.PID_ENGINE_LOAD
        ).filter(canQueryPid)

        var cycle = 0
        var slowCursor = 0

        while (scope.isActive && !userRequestedDisconnect && session.isConnected) {
            if (canQueryPid(Elm327ProtocolEngine.PID_ENGINE_RPM)) {
                val raw = session.sendCommand("010C")
                val rpm = Elm327ProtocolEngine.decodeRpm(raw)
                updatePidValueOrUnsupported(Elm327ProtocolEngine.PID_ENGINE_RPM, raw, rpm != null) { cur ->
                    cur.copy(rpm = rpm)
                }
            }

            if (canQueryPid(Elm327ProtocolEngine.PID_VEHICLE_SPEED)) {
                val raw = session.sendCommand("010D")
                val spd = Elm327ProtocolEngine.decodeVehicleSpeedKmh(raw)
                updatePidValueOrUnsupported(Elm327ProtocolEngine.PID_VEHICLE_SPEED, raw, spd != null) { cur ->
                    cur.copy(vehicleSpeedKmh = spd)
                }
            }

            // Atualiza todas as entradas do cálculo em cada ciclo. Assim, a janela
            // de 12s não é consumida pelo rodízio de sensores não relacionados.
            consumptionPidsOrder.forEach { pid ->
                querySlowPid(session, pid)
            }

            if (slowPidsOrder.isNotEmpty()) {
                val slowPid = slowPidsOrder[slowCursor % slowPidsOrder.size]
                slowCursor++
                querySlowPid(session, slowPid)
            }
            if (cycle == 0 || cycle % 4 == 0) {
                if (!canQueryPid(Elm327ProtocolEngine.PID_CONTROL_MODULE_VOLTAGE)) {
                    val v = Elm327ProtocolEngine.parseAtRvVoltage(session.sendCommand("ATRV"))
                    val now = nowProvider()
                    updateSnapshot(publishImmediately = false) { cur ->
                        val updated = if (v != null) {
                            val nextTimes = cur.pidLastUpdatedMs.toMutableMap()
                            nextTimes[OBD_ATRV_VOLTAGE_TIMESTAMP_KEY] = now
                            cur.copy(batteryVoltageV = v, pidLastUpdatedMs = nextTimes, lastUpdatedMs = now)
                        } else {
                            cur
                        }
                        recomputeWithFreshness(updated, now)
                    }
                }
            }

            // Expira leituras antigas (> 12s) e calcula consumo instantâneo apenas se todos os
            // sensores necessários estiverem atualizados.
            val now = nowProvider()
            updateSnapshot(publishImmediately = false) { cur ->
                recomputeWithFreshness(cur, now).copy(lastUpdatedMs = now)
            }
            // Publica uma vez por ciclo, após reunir as respostas dos PIDs consultados.
            _publishedSnapshot.value = _snapshot.value

            cycle++
            val effectivePollInterval = if (!appInForeground && !activeTripInProgress) {
                maxOf(pollIntervalMs, backgroundIdlePollIntervalMs)
            } else {
                pollIntervalMs
            }
            delay(effectivePollInterval)
        }
    }

    private suspend fun querySlowPid(session: ObdTransportSession, pid: Int) {
        val cmd = String.format("01%02X", pid)
        val raw = session.sendCommand(cmd)
        when (pid) {
            Elm327ProtocolEngine.PID_COOLANT_TEMP -> {
                val v = Elm327ProtocolEngine.decodeCoolantTempC(raw)
                updatePidValueOrUnsupported(pid, raw, v != null) { it.copy(coolantTempC = v) }
            }
            Elm327ProtocolEngine.PID_INTAKE_AIR_TEMP -> {
                val v = Elm327ProtocolEngine.decodeIntakeAirTempC(raw)
                updatePidValueOrUnsupported(pid, raw, v != null) { it.copy(intakeAirTempC = v) }
            }
            Elm327ProtocolEngine.PID_INTAKE_MAP -> {
                val v = Elm327ProtocolEngine.decodeManifoldPressureKpa(raw)
                updatePidValueOrUnsupported(pid, raw, v != null) { it.copy(manifoldPressureKpa = v) }
            }
            Elm327ProtocolEngine.PID_ENGINE_LOAD -> {
                val v = Elm327ProtocolEngine.decodeEngineLoadPct(raw)
                updatePidValueOrUnsupported(pid, raw, v != null) { it.copy(engineLoadPct = v) }
            }
            Elm327ProtocolEngine.PID_STFT_B1 -> {
                val v = Elm327ProtocolEngine.decodeFuelTrimPct(raw, pid)
                updatePidValueOrUnsupported(pid, raw, v != null) { it.copy(shortTermFuelTrimPct = v) }
            }
            Elm327ProtocolEngine.PID_LTFT_B1 -> {
                val v = Elm327ProtocolEngine.decodeFuelTrimPct(raw, pid)
                updatePidValueOrUnsupported(pid, raw, v != null) { it.copy(longTermFuelTrimPct = v) }
            }
            Elm327ProtocolEngine.PID_MAF_FLOW -> {
                val v = Elm327ProtocolEngine.decodeMafGramsPerSec(raw)
                updatePidValueOrUnsupported(pid, raw, v != null) { it.copy(mafGramsPerSec = v) }
            }
            Elm327ProtocolEngine.PID_CONTROL_MODULE_VOLTAGE -> {
                val v = Elm327ProtocolEngine.decodeControlModuleVoltage(raw)
                    ?: Elm327ProtocolEngine.parseAtRvVoltage(session.sendCommand("ATRV"))
                updatePidValueOrUnsupported(pid, raw, v != null) { it.copy(batteryVoltageV = v) }
            }
        }
    }

    private suspend fun readDiagnosticsInternal(session: ObdTransportSession) {
        val monitorRaw = session.sendCommand("0101", timeoutMs = 2_000L)
        val monitorStatus = Elm327ProtocolEngine.decodeMonitorStatus0101(monitorRaw)

        val confirmedRaw = session.sendCommand("03", timeoutMs = 3_000L)
        val confirmedCodes = Elm327ProtocolEngine.decodeDtcCodes(confirmedRaw, isPending = false)

        val pendingRaw = session.sendCommand("07", timeoutMs = 3_000L)
        val pendingCodes = Elm327ProtocolEngine.decodeDtcCodes(pendingRaw, isPending = true)
            .filter { it !in confirmedCodes }

        val dtcList = buildList {
            confirmedCodes.forEach { add(ObdDtcPortugueseCatalog.explain(it, isPending = false)) }
            pendingCodes.forEach { add(ObdDtcPortugueseCatalog.explain(it, isPending = true)) }
        }

        updateSnapshot { cur ->
            cur.copy(
                milActive = monitorStatus?.first ?: (confirmedCodes.isNotEmpty()),
                ecuDtcCount = monitorStatus?.second ?: dtcList.size,
                dtcs = dtcList,
                lastDtcReadTimestampMs = nowProvider()
            )
        }
    }

    private fun updatePidValueOrUnsupported(
        pid: Int,
        rawResponse: String,
        decodedValid: Boolean,
        updater: (ObdLiveSnapshot) -> ObdLiveSnapshot
    ) {
        val now = nowProvider()
        updateSnapshot(publishImmediately = false) { cur ->
            val nextTimes = cur.pidLastUpdatedMs.toMutableMap()
            val updated = if (decodedValid) {
                nextTimes[pid] = now
                updater(cur).copy(
                    pidLastUpdatedMs = nextTimes,
                    lastSuccessfulEcuResponseMs = now
                )
            } else {
                cur
            }
            val nextSupport = updated.supportedPids.toMutableMap()
            if (decodedValid) {
                nextSupport[pid] = ObdPidSupportStatus.SUPPORTED
            } else if (rawResponse.uppercase().contains("NO DATA") || rawResponse.trim() == "?") {
                if (nextSupport[pid] != ObdPidSupportStatus.SUPPORTED) {
                    nextSupport[pid] = ObdPidSupportStatus.UNSUPPORTED
                }
            }
            recomputeWithFreshness(
                snapshot = updated.copy(
                    supportedPids = nextSupport,
                    lastUpdatedMs = now
                ),
                nowMs = now
            )
        }
    }

    private fun recomputeWithFreshness(
        snapshot: ObdLiveSnapshot,
        nowMs: Long
    ): ObdLiveSnapshot {
        // Keep the last valid PID values visible. Expiring them from the snapshot
        // caused the ECU cards to alternate between numbers and placeholders.
        // Consumption is still recalculated only while its required sensors are fresh.
        val calc = if (snapshot.areInstantConsumptionSensorsFresh(nowMs)) {
            Elm327ProtocolEngine.computeReliableInstantConsumptionKmL(
                speedKmh = snapshot.vehicleSpeedKmh?.toDouble(),
                mafGramsPerSec = snapshot.mafGramsPerSec,
                rpm = snapshot.rpm,
                manifoldPressureKpa = snapshot.manifoldPressureKpa,
                intakeAirTempC = snapshot.intakeAirTempC,
                fuelType = activeFuelType,
                shortTermFuelTrimPct = snapshot.shortTermFuelTrimPct
            )
        } else {
            null
        }
        val speedIsFreshAndStopped = snapshot.vehicleSpeedKmh != null &&
            snapshot.vehicleSpeedKmh < 3 &&
            snapshot.isPidFresh(Elm327ProtocolEngine.PID_VEHICLE_SPEED, nowMs)
        return snapshot.copy(
            instantConsumptionKmL = when {
                speedIsFreshAndStopped -> null
                calc != null -> calc.first
                else -> snapshot.instantConsumptionKmL
            },
            instantConsumptionSource = when {
                speedIsFreshAndStopped -> null
                calc != null -> calc.second
                else -> snapshot.instantConsumptionSource
            }
        )
    }

    private fun ObdLiveSnapshot.clearLiveTelemetry(): ObdLiveSnapshot = copy(
        protocolName = null,
        rpm = null,
        coolantTempC = null,
        vehicleSpeedKmh = null,
        engineLoadPct = null,
        throttlePositionPct = null,
        intakeAirTempC = null,
        manifoldPressureKpa = null,
        mafGramsPerSec = null,
        batteryVoltageV = null,
        shortTermFuelTrimPct = null,
        longTermFuelTrimPct = null,
        instantConsumptionKmL = null,
        instantConsumptionSource = null,
        milActive = null,
        ecuDtcCount = null,
        supportedPids = emptyMap(),
        pidLastUpdatedMs = emptyMap(),
        lastDtcReadTimestampMs = null,
        lastSuccessfulEcuResponseMs = null,
        lastUpdatedMs = null
    )

    private fun closeActiveSessionOnly() {
        runCatching { activeSession?.close() }
        activeSession = null
    }

    private fun mergeDeviceLists(
        primary: List<ObdBluetoothDeviceItem>,
        secondary: List<ObdBluetoothDeviceItem>
    ): List<ObdBluetoothDeviceItem> {
        val byAddress = linkedMapOf<String, ObdBluetoothDeviceItem>()
        primary.forEach { byAddress[it.address] = it }
        secondary.forEach { item ->
            val existing = byAddress[item.address]
            if (existing == null) {
                byAddress[item.address] = item
            } else if (!existing.isPaired && item.isPaired) {
                byAddress[item.address] = item
            }
        }
        return byAddress.values.sortedWith(
            compareByDescending<ObdBluetoothDeviceItem> { it.isLikelyObdAdapter }
                .thenByDescending { it.isPaired }
                .thenBy { it.name.lowercase() }
        )
    }
}