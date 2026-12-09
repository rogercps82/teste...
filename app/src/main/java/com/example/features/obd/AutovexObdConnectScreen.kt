package com.example.features.obd

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.content.Intent
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.BluetoothConnected
import androidx.compose.material.icons.filled.BluetoothDisabled
import androidx.compose.material.icons.filled.BluetoothSearching
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.util.Formatters
import com.example.ui.components.AutovexGlassIconButton
import com.example.ui.components.AutovexHudBackground
import com.example.ui.components.AutovexIndustrialButton
import com.example.ui.components.AutovexInsetField
import com.example.ui.components.AutovexMetallicPanel
import com.example.ui.components.IndustrialButtonType
import com.example.ui.components.opticalLiquidGlassChip
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.LocalFuelVisualTheme
import com.example.ui.theme.OrbitronFontFamily
import com.example.ui.theme.RajdhaniFontFamily
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusGreen
import com.example.ui.theme.StatusRed
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.roundToInt

@SuppressLint("MissingPermission")
@Composable
fun AutovexObdConnectScreen(
    uiState: ObdLiveSnapshot,
    onRefreshDevices: () -> Unit,
    onStartSearch: () -> Unit,
    onStopSearch: () -> Unit,
    onSelectDevice: (ObdBluetoothDeviceItem) -> Unit,
    onConnect: (ObdBluetoothDeviceItem?) -> Unit,
    onDisconnect: () -> Unit,
    onReconnect: () -> Unit,
    onRefreshDiagnostics: () -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    nowProvider: () -> Long = { System.currentTimeMillis() }
) {
    val fuelTheme = LocalFuelVisualTheme.current
    var nowMs by remember { mutableLongStateOf(nowProvider()) }

    val bluetoothEnableLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        onRefreshDevices()
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        onRefreshDevices()
    }

    LaunchedEffect(Unit) {
        onRefreshDevices()
    }

    LaunchedEffect(uiState.isConnected, uiState.lastUpdatedMs, uiState.pidLastUpdatedMs) {
        nowMs = nowProvider()
    }

    val requiredPermissions = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        arrayOf(
            Manifest.permission.BLUETOOTH_CONNECT,
            Manifest.permission.BLUETOOTH_SCAN
        )
    } else {
        arrayOf(
            Manifest.permission.BLUETOOTH,
            Manifest.permission.BLUETOOTH_ADMIN,
            Manifest.permission.ACCESS_FINE_LOCATION
        )
    }

    AutovexHudBackground(modifier = modifier.testTag("autovex_obd_connect_screen")) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag("obd_connect_scroll"),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. Cabeçalho
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        AutovexGlassIconButton(
                            icon = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Voltar",
                            onClick = onNavigateBack,
                            tint = TextPrimary,
                            accentColor = fuelTheme.primary,
                            size = 48.dp,
                            testTag = "btn_back_obd_connect"
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "AUTOVEX OBD CONNECT",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = RajdhaniFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.1.sp,
                                    color = TextPrimary
                                )
                            )
                            Text(
                                text = "ELM327 Bluetooth • Sandero 1.0 2011 • Offline",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 11.sp,
                                    color = TextSecondary
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // 2. Painel de Conexão & Seleção de Dispositivo
            item {
                ObdConnectionControlPanel(
                    uiState = uiState,
                    onRequestPermissions = { permissionLauncher.launch(requiredPermissions) },
                    onEnableBluetooth = {
                        runCatching {
                            bluetoothEnableLauncher.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE))
                        }
                    },
                    onStartSearch = onStartSearch,
                    onStopSearch = onStopSearch,
                    onSelectDevice = onSelectDevice,
                    onConnect = { onConnect(null) },
                    onDisconnect = onDisconnect,
                    onReconnect = onReconnect
                )
            }

            // 3. Leituras Reais Suportadas / Não Suportadas com validade de 12s
            item {
                ObdLiveParametersPanel(
                    uiState = uiState,
                    nowMs = nowMs
                )
            }

            // 4. Diagnóstico de Falhas (DTCs — Somente Leitura)
            item {
                ObdDiagnosticsPanel(
                    uiState = uiState,
                    onRefreshDiagnostics = onRefreshDiagnostics
                )
            }

            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun ObdConnectionControlPanel(
    uiState: ObdLiveSnapshot,
    onRequestPermissions: () -> Unit,
    onEnableBluetooth: () -> Unit,
    onStartSearch: () -> Unit,
    onStopSearch: () -> Unit,
    onSelectDevice: (ObdBluetoothDeviceItem) -> Unit,
    onConnect: () -> Unit,
    onDisconnect: () -> Unit,
    onReconnect: () -> Unit
) {
    val (statusIcon, statusTitle, statusTint) = when (uiState.connectionState) {
        ObdConnectionState.CONNECTED -> Triple(Icons.Filled.BluetoothConnected, "CONECTADO AO ELM327", StatusGreen)
        ObdConnectionState.SEARCHING_DEVICES -> Triple(Icons.Filled.BluetoothSearching, "PROCURANDO ADAPTADORES...", ElectricBlue)
        ObdConnectionState.CONNECTING -> Triple(Icons.Filled.BluetoothSearching, "CONECTANDO...", StatusAmber)
        ObdConnectionState.INITIALIZING_ECU -> Triple(Icons.Filled.BluetoothSearching, "LENDO CENTRAL (ECU)...", StatusAmber)
        ObdConnectionState.RECONNECTING -> Triple(Icons.Filled.Refresh, "RECONECTANDO...", StatusAmber)
        ObdConnectionState.PERMISSION_REQUIRED -> Triple(Icons.Filled.Security, "PERMISSÃO NECESSÁRIA", StatusRed)
        ObdConnectionState.BLUETOOTH_DISABLED -> Triple(Icons.Filled.BluetoothDisabled, "BLUETOOTH DESATIVADO", StatusRed)
        ObdConnectionState.ERROR -> Triple(Icons.Filled.ErrorOutline, "FALHA NA CONEXÃO", StatusRed)
        ObdConnectionState.DISCONNECTED -> Triple(Icons.Filled.Bluetooth, "DESCONECTADO", TextSecondary)
    }

    AutovexMetallicPanel(
        hasOrangeBottomGlow = false,
        hasRivets = true,
        cutCornerSize = 10.dp,
        testTag = "panel_obd_connection"
        animateEntrance = false
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            AutovexInsetField(
                cutCornerSize = 6.dp,
                cornerRadius = 0.dp,
                hasAccentSeam = false,
                contentPadding = PaddingValues(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = statusIcon,
                            contentDescription = statusTitle,
                            tint = statusTint,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = statusTitle,
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontFamily = RajdhaniFontFamily,
                                fontWeight = FontWeight.Bold,
                                color = statusTint
                            ),
                            modifier = Modifier.testTag("obd_connection_status_title")
                        )
                    }

                    Text(
                        text = uiState.statusMessage,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = InterFontFamily,
                            color = TextPrimary
                        ),
                        modifier = Modifier.testTag("obd_connection_status_message")
                    )

                    if (!uiState.lastErrorMessage.isNullOrBlank()) {
                        Text(
                            text = uiState.lastErrorMessage,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = InterFontFamily,
                                color = StatusRed,
                                fontSize = 11.sp
                            ),
                            modifier = Modifier.testTag("obd_connection_error_message")
                        )
                    }

                    if (!uiState.selectedDeviceName.isNullOrBlank()) {
                        Text(
                            text = "Selecionado: ${uiState.selectedDeviceName} (${uiState.selectedDeviceAddress.orEmpty()})" +
                                (uiState.protocolName?.let { " • Protocolo: $it" } ?: ""),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = InterFontFamily,
                                color = TextSecondary
                            )
                        )
                    }
                }
            }

            if (uiState.connectionState == ObdConnectionState.PERMISSION_REQUIRED) {
                AutovexIndustrialButton(
                    text = "CONCEDER PERMISSÕES BLUETOOTH",
                    onClick = onRequestPermissions,
                    type = IndustrialButtonType.ORANGE_PRIMARY,
                    height = 48.dp,
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "btn_obd_grant_permissions"
                )
            } else if (uiState.connectionState == ObdConnectionState.BLUETOOTH_DISABLED) {
                AutovexIndustrialButton(
                    text = "ATIVAR BLUETOOTH DO CELULAR",
                    onClick = onEnableBluetooth,
                    type = IndustrialButtonType.ORANGE_PRIMARY,
                    height = 48.dp,
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "btn_obd_enable_bluetooth"
                )
            }

            // Botões de ação principais
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ObdActionChipButton(
                    label = if (uiState.isScanning) "PARAR BUSCA" else "PROCURAR",
                    icon = Icons.Filled.Search,
                    selected = uiState.isScanning,
                    accent = ElectricBlue,
                    onClick = { if (uiState.isScanning) onStopSearch() else onStartSearch() },
                    testTag = "btn_obd_search",
                    modifier = Modifier.weight(1f)
                )

                if (uiState.isConnected || uiState.isConnectingOrInitializing) {
                    ObdActionChipButton(
                        label = "DESCONECTAR",
                        icon = Icons.Filled.BluetoothDisabled,
                        selected = true,
                        accent = StatusRed,
                        onClick = onDisconnect,
                        testTag = "btn_obd_disconnect",
                        modifier = Modifier.weight(1f)
                    )
                } else {
                    ObdActionChipButton(
                        label = "CONECTAR",
                        icon = Icons.Filled.BluetoothConnected,
                        selected = !uiState.selectedDeviceAddress.isNullOrBlank(),
                        accent = StatusGreen,
                        onClick = onConnect,
                        testTag = "btn_obd_connect",
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            if (!uiState.selectedDeviceAddress.isNullOrBlank() && !uiState.isConnected) {
                ObdActionChipButton(
                    label = "RECONECTAR AO ÚLTIMO ADAPTADOR",
                    icon = Icons.Filled.Refresh,
                    selected = false,
                    accent = StatusAmber,
                    onClick = onReconnect,
                    testTag = "btn_obd_reconnect",
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // Lista de dispositivos Bluetooth encontrados/pareados
            Text(
                text = "ADAPTADORES BLUETOOTH (SPP CLÁSSICO • SEM INTERNET)",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = RajdhaniFontFamily,
                    fontWeight = FontWeight.Bold,
                    color = TextSecondary
                )
            )

            if (uiState.availableDevices.isEmpty()) {
                AutovexInsetField(
                    cutCornerSize = 6.dp,
                    cornerRadius = 0.dp,
                    hasAccentSeam = false,
                    contentPadding = PaddingValues(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Nenhum adaptador listado. Conecte o ELM327 no conector OBD2 do carro, ligue a chave (meia-chave/ignição) e toque em PROCURAR.",
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = InterFontFamily,
                            color = TextSecondary
                        )
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    uiState.availableDevices.forEach { dev ->
                        val isSelected = dev.address == uiState.selectedDeviceAddress
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (isSelected) ElectricBlue.copy(alpha = 0.14f) else Color(0xFF12161E),
                            border = BorderStroke(
                                1.dp,
                                if (isSelected) ElectricBlue else Color(0xFF2B3340)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onSelectDevice(dev) }
                                .testTag("obd_device_item_${dev.address}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = dev.name,
                                        style = MaterialTheme.typography.labelLarge.copy(
                                            fontFamily = RajdhaniFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            color = TextPrimary
                                        ),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = buildString {
                                            append(dev.address)
                                            append(if (dev.isPaired) " • Pareado" else " • Encontrado")
                                            if (dev.isLikelyObdAdapter) append(" • Sugerido ELM327")
                                        },
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = InterFontFamily,
                                            color = if (dev.isLikelyObdAdapter) StatusGreen else TextSecondary
                                        )
                                    )
                                }
                                Text(
                                    text = if (isSelected) "SELECIONADO" else "SELECIONAR",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = RajdhaniFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isSelected) ElectricBlue else TextSecondary
                                    )
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private data class ObdParameterCardModel(
    val tag: String,
    val label: String,
    val numberText: String?,
    val unitText: String?,
    val pidStatus: ObdPidSupportStatus,
    val freshnessState: ObdSensorFreshnessState,
    val fullValueOverride: String? = null
)

@Composable
private fun ObdLiveParametersPanel(
    uiState: ObdLiveSnapshot,
    nowMs: Long
) {
    val effectiveSnapshot = if (uiState.isConnected) {
        uiState.expireStaleSensors(nowMs)
    } else {
        uiState
    }

    val gridParameters = listOf(
        ObdParameterCardModel(
            tag = "obd_param_rpm",
            label = "ROTAÇÃO DO MOTOR",
            numberText = effectiveSnapshot.rpm?.let { "${it.roundToInt()}" },
            unitText = "rpm",
            pidStatus = effectiveSnapshot.getPidStatus(Elm327ProtocolEngine.PID_ENGINE_RPM),
            freshnessState = effectiveSnapshot.getPidFreshnessState(Elm327ProtocolEngine.PID_ENGINE_RPM, nowMs)
        ),
        ObdParameterCardModel(
            tag = "obd_param_speed",
            label = "VELOCIDADE (ECU)",
            numberText = effectiveSnapshot.vehicleSpeedKmh?.let { "$it" },
            unitText = "km/h",
            pidStatus = effectiveSnapshot.getPidStatus(Elm327ProtocolEngine.PID_VEHICLE_SPEED),
            freshnessState = effectiveSnapshot.getPidFreshnessState(Elm327ProtocolEngine.PID_VEHICLE_SPEED, nowMs)
        ),
        ObdParameterCardModel(
            tag = "obd_param_coolant",
            label = "ARREFECIMENTO (ÁGUA)",
            numberText = effectiveSnapshot.coolantTempC?.let { "$it" },
            unitText = "°C",
            pidStatus = effectiveSnapshot.getPidStatus(Elm327ProtocolEngine.PID_COOLANT_TEMP),
            freshnessState = effectiveSnapshot.getPidFreshnessState(Elm327ProtocolEngine.PID_COOLANT_TEMP, nowMs)
        ),
        ObdParameterCardModel(
            tag = "obd_param_load",
            label = "CARGA DO MOTOR",
            numberText = effectiveSnapshot.engineLoadPct?.let { Formatters.formatNumber(it, 1) },
            unitText = "%",
            pidStatus = effectiveSnapshot.getPidStatus(Elm327ProtocolEngine.PID_ENGINE_LOAD),
            freshnessState = effectiveSnapshot.getPidFreshnessState(Elm327ProtocolEngine.PID_ENGINE_LOAD, nowMs)
        ),
        ObdParameterCardModel(
            tag = "obd_param_throttle",
            label = "POSIÇÃO ACELERADOR",
            numberText = effectiveSnapshot.throttlePositionPct?.let { Formatters.formatNumber(it, 1) },
            unitText = "%",
            pidStatus = effectiveSnapshot.getPidStatus(Elm327ProtocolEngine.PID_THROTTLE_POS),
            freshnessState = effectiveSnapshot.getPidFreshnessState(Elm327ProtocolEngine.PID_THROTTLE_POS, nowMs)
        ),
        ObdParameterCardModel(
            tag = "obd_param_iat",
            label = "TEMP. AR ADMISSÃO",
            numberText = effectiveSnapshot.intakeAirTempC?.let { "$it" },
            unitText = "°C",
            pidStatus = effectiveSnapshot.getPidStatus(Elm327ProtocolEngine.PID_INTAKE_AIR_TEMP),
            freshnessState = effectiveSnapshot.getPidFreshnessState(Elm327ProtocolEngine.PID_INTAKE_AIR_TEMP, nowMs)
        ),
        ObdParameterCardModel(
            tag = "obd_param_map",
            label = "PRESSÃO COLETOR (MAP)",
            numberText = effectiveSnapshot.manifoldPressureKpa?.let { "$it" },
            unitText = "kPa",
            pidStatus = effectiveSnapshot.getPidStatus(Elm327ProtocolEngine.PID_INTAKE_MAP),
            freshnessState = effectiveSnapshot.getPidFreshnessState(Elm327ProtocolEngine.PID_INTAKE_MAP, nowMs)
        ),
        ObdParameterCardModel(
            tag = "obd_param_voltage",
            label = "TENSÃO ELÉTRICA",
            numberText = effectiveSnapshot.batteryVoltageV?.let {
                String.format(Locale("pt", "BR"), "%.2f", it)
            },
            unitText = "V",
            pidStatus = if (effectiveSnapshot.batteryVoltageV != null) {
                ObdPidSupportStatus.SUPPORTED
            } else {
                effectiveSnapshot.getPidStatus(Elm327ProtocolEngine.PID_CONTROL_MODULE_VOLTAGE)
            },
            freshnessState = effectiveSnapshot.getVoltageFreshnessState(nowMs)
        )
    )

    val stft = effectiveSnapshot.shortTermFuelTrimPct
    val ltft = effectiveSnapshot.longTermFuelTrimPct
    val trimFormatted = when {
        stft != null && ltft != null ->
            "CP ${Formatters.formatNumber(stft, 1)}%  |  LP ${Formatters.formatNumber(ltft, 1)}%"
        stft != null -> "CP ${Formatters.formatNumber(stft, 1)}%"
        ltft != null -> "LP ${Formatters.formatNumber(ltft, 1)}%"
        else -> null
    }
    val trimStatus = when {
        effectiveSnapshot.getPidStatus(Elm327ProtocolEngine.PID_STFT_B1) == ObdPidSupportStatus.UNSUPPORTED &&
            effectiveSnapshot.getPidStatus(Elm327ProtocolEngine.PID_LTFT_B1) == ObdPidSupportStatus.UNSUPPORTED ->
            ObdPidSupportStatus.UNSUPPORTED
        trimFormatted != null -> ObdPidSupportStatus.SUPPORTED
        else -> effectiveSnapshot.getPidStatus(Elm327ProtocolEngine.PID_STFT_B1)
    }
    val fuelTrimCard = ObdParameterCardModel(
        tag = "obd_param_fuel_trim",
        label = "CORREÇÃO DE COMBUSTÍVEL (STFT / LTFT)",
        numberText = trimFormatted,
        unitText = null,
        pidStatus = trimStatus,
        freshnessState = effectiveSnapshot.getFuelTrimFreshnessState(nowMs),
        fullValueOverride = trimFormatted
    )

    val consumptionFreshness = effectiveSnapshot.getInstantConsumptionFreshnessState(nowMs)
    val consumptionModel = ObdParameterCardModel(
        tag = "obd_param_instant_consumption",
        label = "CONSUMO INSTANTÂNEO (TEMPO REAL)",
        numberText = effectiveSnapshot.instantConsumptionKmL?.let { Formatters.formatNumber(it, 1) },
        unitText = "km/L",
        pidStatus = if (effectiveSnapshot.instantConsumptionKmL != null) {
            ObdPidSupportStatus.SUPPORTED
        } else {
            ObdPidSupportStatus.UNKNOWN
        },
        freshnessState = consumptionFreshness
    )

    val anyUpdated = gridParameters.any { it.freshnessState == ObdSensorFreshnessState.UPDATED } ||
        fuelTrimCard.freshnessState == ObdSensorFreshnessState.UPDATED ||
        consumptionFreshness == ObdSensorFreshnessState.UPDATED
    val anyStale = gridParameters.any { it.freshnessState == ObdSensorFreshnessState.STALE_SIGNAL } ||
        fuelTrimCard.freshnessState == ObdSensorFreshnessState.STALE_SIGNAL ||
        consumptionFreshness == ObdSensorFreshnessState.STALE_SIGNAL

    // O resumo representa a conexão global: um PID lento não deve fazer
    // todo o painel alternar para estado de falha enquanto outros seguem ao vivo.
    // O estado do cabeçalho representa a conexão Bluetooth, não a frequência de cada PID.
    // Assim, sensores com ciclos diferentes não fazem o indicador global alternar.
    val summaryFreshness = if (effectiveSnapshot.isConnected) {
        ObdSensorFreshnessState.UPDATED
    } else {
        ObdSensorFreshnessState.NO_UPDATE
    }

    AutovexMetallicPanel(
        hasOrangeBottomGlow = false,
        hasRivets = true,
        cutCornerSize = 10.dp,
        testTag = "panel_obd_live_parameters"
        animateEntrance = false
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Speed,
                        contentDescription = "Leituras da ECU",
                        tint = Color(0xFFFF781F),
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "LEITURAS REAIS DA CENTRAL (ECU)",
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontFamily = RajdhaniFontFamily,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.7.sp,
                            color = TextPrimary
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                ObdFreshnessBadge(
                    state = summaryFreshness,
                    compact = true,
                    testTag = "obd_live_summary_freshness_badge"
                )
            }

            // Card em destaque para Consumo Instantâneo
            ObdFeaturedConsumptionCard(
                isConnected = effectiveSnapshot.isConnected,
                model = consumptionModel,
                sourceLabel = effectiveSnapshot.instantConsumptionSource,
                vehicleSpeedKmh = effectiveSnapshot.vehicleSpeedKmh
            )

            // Grade de sensores principais (2 colunas com espaçamento amplo e números em destaque)
            gridParameters.chunked(2).forEach { pair ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    pair.forEach { card ->
                        ObdSensorParameterCard(
                            isConnected = effectiveSnapshot.isConnected,
                            model = card,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Card amplo para Correções de Combustível (CP / LP)
            ObdSensorParameterCard(
                isConnected = effectiveSnapshot.isConnected,
                model = fuelTrimCard,
                valueFontSize = 19.sp,
                minHeight = 96.dp,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun ObdSensorParameterCard(
    isConnected: Boolean,
    model: ObdParameterCardModel,
    modifier: Modifier = Modifier,
    valueFontSize: TextUnit = 23.sp,
    minHeight: androidx.compose.ui.unit.Dp = 112.dp
) {
    val isFreshWithValue = isConnected &&
        model.freshnessState == ObdSensorFreshnessState.UPDATED &&
        model.numberText != null

    val valueAnnotated: AnnotatedString = when {
        isFreshWithValue -> buildAnnotatedString {
            withStyle(
                SpanStyle(
                    fontFamily = OrbitronFontFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = valueFontSize,
                    color = Color.White
                )
            ) {
                append(model.fullValueOverride ?: model.numberText.orEmpty())
            }
            if (!model.unitText.isNullOrBlank() && model.fullValueOverride == null) {
                withStyle(
                    SpanStyle(
                        fontFamily = RajdhaniFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = Color(0xFFB8C4D4)
                    )
                ) {
                    append(" ${model.unitText}")
                }
            }
        }
        !isConnected -> AnnotatedString("--")
        model.freshnessState == ObdSensorFreshnessState.STALE_SIGNAL -> AnnotatedString("--")
        model.pidStatus == ObdPidSupportStatus.UNSUPPORTED -> AnnotatedString("Não suportado")
        else -> AnnotatedString("Aguardando")
    }

    val fallbackColor = when {
        isFreshWithValue -> Color.White
        model.freshnessState == ObdSensorFreshnessState.STALE_SIGNAL -> StatusAmber
        model.pidStatus == ObdPidSupportStatus.UNSUPPORTED && isConnected -> StatusAmber
        else -> TextMuted
    }

    AutovexInsetField(
        cutCornerSize = 6.dp,
        cornerRadius = 0.dp,
        hasAccentSeam = false,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
        modifier = modifier
            .heightIn(min = minHeight)
            .semantics(mergeDescendants = true) {}
            .testTag(model.tag)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = model.label,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = RajdhaniFontFamily,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.6.sp,
                    color = Color(0xFFD2DCE8),
                    fontSize = 12.sp
                ),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Text(
                text = valueAnnotated,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = if (isFreshWithValue) OrbitronFontFamily else RajdhaniFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = if (isFreshWithValue) valueFontSize else 15.sp,
                    color = fallbackColor
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            ObdFreshnessBadge(
                state = model.freshnessState,
                compact = false,
                testTag = "${model.tag}_status"
            )
        }
    }
}

@Composable
private fun ObdFeaturedConsumptionCard(
    isConnected: Boolean,
    model: ObdParameterCardModel,
    sourceLabel: String?,
    vehicleSpeedKmh: Int?
) {
    val isUpdatedWithConsumption = isConnected &&
        model.freshnessState == ObdSensorFreshnessState.UPDATED &&
        model.numberText != null

    val isVehicleStoppedWithFreshSensors = isConnected &&
        model.freshnessState == ObdSensorFreshnessState.UPDATED &&
        model.numberText == null &&
        vehicleSpeedKmh != null &&
        vehicleSpeedKmh < 3

    val mainDisplay: AnnotatedString = when {
        isUpdatedWithConsumption -> buildAnnotatedString {
            withStyle(
                SpanStyle(
                    fontFamily = OrbitronFontFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 28.sp,
                    color = Color.White
                )
            ) {
                append(model.numberText.orEmpty())
            }
            withStyle(
                SpanStyle(
                    fontFamily = RajdhaniFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = StatusGreen
                )
            ) {
                append(" km/L")
            }
        }
        isVehicleStoppedWithFreshSensors -> AnnotatedString("Veículo parado (< 3 km/h)")
        !isConnected -> AnnotatedString("--")
        model.freshnessState == ObdSensorFreshnessState.STALE_SIGNAL -> AnnotatedString("--")
        else -> AnnotatedString("Aguardando sensores")
    }

    val footnoteText: String
    val footnoteColor: Color
    when {
        isUpdatedWithConsumption -> {
            footnoteText = "Origem real: ${sourceLabel ?: "ECU ELM327"} • Todos os sensores atualizados"
            footnoteColor = StatusGreen
        }
        isVehicleStoppedWithFreshSensors -> {
            footnoteText = "Sensores atualizados. O cálculo em km/L inicia a partir de 3 km/h."
            footnoteColor = TextSecondary
        }
        isConnected && model.freshnessState == ObdSensorFreshnessState.STALE_SIGNAL -> {
            footnoteText = "Exibição suspensa: um ou mais sensores necessários excederam 12s sem atualização. Será retomada automaticamente quando o sinal voltar."
            footnoteColor = StatusAmber
        }
        isConnected -> {
            footnoteText = "Calculado somente quando velocidade (>= 3 km/h) e MAF ou MAP + IAT + RPM estiverem atualizados."
            footnoteColor = TextSecondary
        }
        else -> {
            footnoteText = "Conecte-se ao ELM327 para acompanhar o consumo instantâneo real."
            footnoteColor = TextSecondary
        }
    }

    AutovexInsetField(
        cutCornerSize = 6.dp,
        cornerRadius = 0.dp,
        hasAccentSeam = false,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {}
            .testTag(model.tag)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = model.label,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontFamily = RajdhaniFontFamily,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.7.sp,
                        color = Color(0xFFD2DCE8),
                        fontSize = 12.5.sp
                    ),
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.width(8.dp))
                ObdFreshnessBadge(
                    state = model.freshnessState,
                    compact = true,
                    testTag = "${model.tag}_status"
                )
            }

            Text(
                text = mainDisplay,
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontFamily = if (isUpdatedWithConsumption) OrbitronFontFamily else RajdhaniFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = if (isUpdatedWithConsumption) 28.sp else 17.sp,
                    color = when {
                        isUpdatedWithConsumption -> Color.White
                        model.freshnessState == ObdSensorFreshnessState.STALE_SIGNAL -> StatusAmber
                        else -> TextMuted
                    }
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Text(
                text = footnoteText,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontFamily = InterFontFamily,
                    color = footnoteColor,
                    fontSize = 11.sp
                )
            )
        }
    }
}

@Composable
private fun ObdFreshnessBadge(
    state: ObdSensorFreshnessState,
    compact: Boolean,
    testTag: String
) {
    val (label, accentColor) = when (state) {
        ObdSensorFreshnessState.UPDATED -> "AO VIVO" to StatusGreen
        ObdSensorFreshnessState.STALE_SIGNAL -> {
            if (compact) "SEM LEITURA" to TextSecondary
            else "SEM LEITURA RECENTE" to TextSecondary
        }
        ObdSensorFreshnessState.NO_UPDATE -> {
            if (compact) "AGUARDANDO" to TextSecondary
            else "AGUARDANDO LEITURA" to TextSecondary
        }
    }

    Surface(
        shape = RoundedCornerShape(6.dp),
        color = accentColor.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.7f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(accentColor)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = RajdhaniFontFamily,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.4.sp,
                    fontSize = 10.sp,
                    lineHeight = 12.sp,
                    color = accentColor
                ),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.testTag(testTag)
            )
        }
    }
}

@Composable
private fun ObdDiagnosticsPanel(
    uiState: ObdLiveSnapshot,
    onRefreshDiagnostics: () -> Unit
) {
    AutovexMetallicPanel(
        hasOrangeBottomGlow = false,
        hasRivets = true,
        cutCornerSize = 10.dp,
        testTag = "panel_obd_diagnostics"
        animateEntrance = false
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Filled.WarningAmber,
                        contentDescription = "Diagnóstico de falhas",
                        tint = StatusAmber,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "DIAGNÓSTICO DE FALHAS (SOMENTE LEITURA)",
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontFamily = RajdhaniFontFamily,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary
                        )
                    )
                }
            }

            AutovexInsetField(
                cutCornerSize = 5.dp,
                cornerRadius = 0.dp,
                hasAccentSeam = false,
                contentPadding = PaddingValues(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Info,
                        contentDescription = null,
                        tint = ElectricBlue,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Modo seguro somente leitura: consulta falhas confirmadas (03) e pendentes (07) sem limpar códigos nem alterar a central eletrônica.",
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = InterFontFamily,
                            color = TextSecondary,
                            fontSize = 11.sp
                        )
                    )
                }
            }

            if (uiState.isConnected) {
                ObdActionChipButton(
                    label = "ATUALIZAR CÓDIGOS DE FALHA",
                    icon = Icons.Filled.Refresh,
                    selected = true,
                    accent = ElectricBlue,
                    onClick = onRefreshDiagnostics,
                    testTag = "btn_obd_refresh_dtcs",
                    modifier = Modifier.fillMaxWidth()
                )

                val milLabel = when (uiState.milActive) {
                    true -> "Luz da injeção (MIL): ACESA"
                    false -> "Luz da injeção (MIL): APAGADA"
                    null -> "Luz da injeção (MIL): Não informada"
                }
                Text(
                    text = "$milLabel • Códigos encontrados: ${uiState.dtcs.size}",
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = RajdhaniFontFamily,
                        fontWeight = FontWeight.Bold,
                        color = if (uiState.dtcs.isNotEmpty() || uiState.milActive == true) StatusAmber else StatusGreen
                    ),
                    modifier = Modifier.testTag("obd_dtc_summary")
                )
            }

            if (!uiState.isConnected && uiState.dtcs.isEmpty()) {
                Text(
                    text = "Conecte-se ao ELM327 para consultar códigos de falha reais da ECU.",
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = InterFontFamily,
                        color = TextSecondary
                    )
                )
            } else if (uiState.isConnected && uiState.dtcs.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = StatusGreen.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, StatusGreen.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("obd_dtc_empty_ok")
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CheckCircle,
                            contentDescription = "Sem falhas",
                            tint = StatusGreen,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Nenhum código de falha registrado na central eletrônica.",
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = InterFontFamily,
                                color = TextPrimary
                            )
                        )
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    uiState.dtcs.forEach { dtc ->
                        ObdDtcExplanationCard(dtc = dtc)
                    }
                }
            }
        }
    }
}

@Composable
private fun ObdDtcExplanationCard(dtc: ObdDtcInfo) {
    val sevColor = when (dtc.severity) {
        ObdDtcSeverity.URGENT -> StatusRed
        ObdDtcSeverity.ATTENTION -> StatusAmber
        ObdDtcSeverity.LOW -> ElectricBlue
    }
    val sevText = when (dtc.severity) {
        ObdDtcSeverity.URGENT -> "URGENTE"
        ObdDtcSeverity.ATTENTION -> "ATENÇÃO"
        ObdDtcSeverity.LOW -> "INFORMATIVO"
    }

    Surface(
        shape = RoundedCornerShape(8.dp),
        color = sevColor.copy(alpha = 0.10f),
        border = BorderStroke(1.dp, sevColor.copy(alpha = 0.7f)),
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {}
            .testTag("obd_dtc_card_${dtc.code}")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${dtc.code} — ${dtc.title}",
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontFamily = RajdhaniFontFamily,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    ),
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = if (dtc.isPending) "$sevText • PENDENTE" else sevText,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = RajdhaniFontFamily,
                        fontWeight = FontWeight.Bold,
                        color = sevColor
                    )
                )
            }
            Text(
                text = "O que significa: ${dtc.meaning}",
                style = MaterialTheme.typography.bodySmall.copy(
                    fontFamily = InterFontFamily,
                    color = TextPrimary,
                    fontSize = 11.5.sp
                )
            )
            Text(
                text = "Sistema relacionado: ${dtc.relatedSystem}",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = InterFontFamily,
                    color = ElectricBlue,
                    fontSize = 11.sp
                )
            )
            Text(
                text = "Verificação recomendada: ${dtc.vehicleCheckAdvice}",
                style = MaterialTheme.typography.bodySmall.copy(
                    fontFamily = InterFontFamily,
                    color = sevColor,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 11.sp
                )
            )
        }
    }
}

@Composable
private fun ObdActionChipButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .opticalLiquidGlassChip(
                isSelected = selected,
                accentColor = accent,
                cornerRadius = 10.dp
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 10.dp)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = accent,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = RajdhaniFontFamily,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary,
                    fontSize = 11.sp
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
