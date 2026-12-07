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
import androidx.compose.foundation.border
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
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
    modifier: Modifier = Modifier
) {
    val fuelTheme = LocalFuelVisualTheme.current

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
            verticalArrangement = Arrangement.spacedBy(12.dp)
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
                                    fontSize = 10.sp,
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

            // 3. Leituras Reais Suportadas / Não Suportadas
            item {
                ObdLiveParametersPanel(uiState = uiState)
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

@Composable
private fun ObdLiveParametersPanel(uiState: ObdLiveSnapshot) {
    AutovexMetallicPanel(
        hasOrangeBottomGlow = false,
        hasRivets = true,
        cutCornerSize = 10.dp,
        testTag = "panel_obd_live_parameters"
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Speed,
                    contentDescription = "Leituras da ECU",
                    tint = Color(0xFFFF781F),
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "LEITURAS REAIS DA CENTRAL (ECU)",
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontFamily = RajdhaniFontFamily,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                )
            }

            val stft = uiState.shortTermFuelTrimPct
            val ltft = uiState.longTermFuelTrimPct
            val trimValue = when {
                stft != null && ltft != null ->
                    "CP ${Formatters.formatNumber(stft, 1)}% | LP ${Formatters.formatNumber(ltft, 1)}%"
                stft != null -> "CP ${Formatters.formatNumber(stft, 1)}%"
                ltft != null -> "LP ${Formatters.formatNumber(ltft, 1)}%"
                else -> null
            }
            val trimStatus = when {
                uiState.getPidStatus(Elm327ProtocolEngine.PID_STFT_B1) == ObdPidSupportStatus.UNSUPPORTED &&
                    uiState.getPidStatus(Elm327ProtocolEngine.PID_LTFT_B1) == ObdPidSupportStatus.UNSUPPORTED ->
                    ObdPidSupportStatus.UNSUPPORTED
                trimValue != null -> ObdPidSupportStatus.SUPPORTED
                else -> uiState.getPidStatus(Elm327ProtocolEngine.PID_STFT_B1)
            }

            val items = listOf(
                Triple(Triple("Rotação do motor", uiState.rpm?.let { "${it.roundToInt()} rpm" }, uiState.getPidStatus(Elm327ProtocolEngine.PID_ENGINE_RPM)), "obd_param_rpm", listOf(Elm327ProtocolEngine.PID_ENGINE_RPM)),
                Triple(Triple("Arrefecimento (Água)", uiState.coolantTempC?.let { "$it °C" }, uiState.getPidStatus(Elm327ProtocolEngine.PID_COOLANT_TEMP)), "obd_param_coolant", listOf(Elm327ProtocolEngine.PID_COOLANT_TEMP)),
                Triple(Triple("Velocidade (ECU)", uiState.vehicleSpeedKmh?.let { "$it km/h" }, uiState.getPidStatus(Elm327ProtocolEngine.PID_VEHICLE_SPEED)), "obd_param_speed", listOf(Elm327ProtocolEngine.PID_VEHICLE_SPEED)),
                Triple(Triple("Carga do motor", uiState.engineLoadPct?.let { "${Formatters.formatNumber(it, 1)} %" }, uiState.getPidStatus(Elm327ProtocolEngine.PID_ENGINE_LOAD)), "obd_param_load", listOf(Elm327ProtocolEngine.PID_ENGINE_LOAD)),
                Triple(Triple("Posição acelerador", uiState.throttlePositionPct?.let { "${Formatters.formatNumber(it, 1)} %" }, uiState.getPidStatus(Elm327ProtocolEngine.PID_THROTTLE_POS)), "obd_param_throttle", listOf(Elm327ProtocolEngine.PID_THROTTLE_POS)),
                Triple(Triple("Temp. ar admissão", uiState.intakeAirTempC?.let { "$it °C" }, uiState.getPidStatus(Elm327ProtocolEngine.PID_INTAKE_AIR_TEMP)), "obd_param_iat", listOf(Elm327ProtocolEngine.PID_INTAKE_AIR_TEMP)),
                Triple(Triple("Pressão coletor (MAP)", uiState.manifoldPressureKpa?.let { "$it kPa" }, uiState.getPidStatus(Elm327ProtocolEngine.PID_INTAKE_MAP)), "obd_param_map", listOf(Elm327ProtocolEngine.PID_INTAKE_MAP)),
                Triple(Triple("Tensão elétrica", uiState.batteryVoltageV?.let { "${String.format(Locale("pt", "BR"), "%.2f", it)} V" }, if (uiState.batteryVoltageV != null) ObdPidSupportStatus.SUPPORTED else ObdPidSupportStatus.UNKNOWN), "obd_param_voltage", listOf(Elm327ProtocolEngine.PID_CONTROL_MODULE_VOLTAGE)),
                Triple(Triple("Correção combustível", trimValue, trimStatus), "obd_param_fuel_trim", buildList {
                    if (stft != null) add(Elm327ProtocolEngine.PID_STFT_B1)
                    if (ltft != null) add(Elm327ProtocolEngine.PID_LTFT_B1)
                }),
                Triple(
                    Triple("Consumo instantâneo", uiState.instantConsumptionKmL?.let { "${Formatters.formatNumber(it, 1)} km/L" }, if (uiState.instantConsumptionKmL != null) ObdPidSupportStatus.SUPPORTED else ObdPidSupportStatus.UNKNOWN),
                    "obd_param_instant_consumption",
                    emptyList()
                )
            )

            val nowMs = System.currentTimeMillis()
            items.chunked(2).forEach { pair ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    pair.forEach { (triple, tag, freshnessPids) ->
                        val (label, formattedVal, pidStatus) = triple
                        val stalePids = freshnessPids.filter { pid ->
                            uiState.pidLastValidUpdateMs[pid] != null &&
                                uiState.isPidReadingStale(pid, nowMs)
                        }
                        val isStale = formattedVal != null && stalePids.isNotEmpty()
                        val hasFreshnessData = freshnessPids.isNotEmpty() &&
                            freshnessPids.all { uiState.pidLastValidUpdateMs[it] != null }
                        val displayVal = when {
                            !uiState.isConnected -> "--"
                            isStale -> "SEM ATUALIZAÇÃO"
                            formattedVal != null -> formattedVal
                            pidStatus == ObdPidSupportStatus.UNSUPPORTED -> "Não suportado"
                            else -> "Aguardando"
                        }
                        val valueColor = when {
                            isStale -> StatusAmber
                            formattedVal != null -> Color.White
                            pidStatus == ObdPidSupportStatus.UNSUPPORTED && uiState.isConnected -> StatusAmber
                            else -> TextMuted
                        }
                        AutovexInsetField(
                            cutCornerSize = 5.dp,
                            cornerRadius = 0.dp,
                            hasAccentSeam = false,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .semantics(mergeDescendants = true) {}
                                .testTag(tag)
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = InterFontFamily,
                                        color = TextSecondary,
                                        fontSize = 11.sp
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = displayVal,
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontFamily = OrbitronFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = if (formattedVal != null && !isStale) 15.sp else 11.sp,
                                        color = valueColor
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (formattedVal != null && !isStale && hasFreshnessData) {
                                    Text(
                                        text = "ATUALIZADO",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = RajdhaniFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            color = StatusGreen,
                                            fontSize = 9.sp
                                        )
                                    )
                                } else if (isStale) {
                                    Text(
                                        text = "SINAL DO SENSOR DESATUALIZADO",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = RajdhaniFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            color = StatusAmber,
                                            fontSize = 9.sp
                                        )
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (!uiState.instantConsumptionSource.isNullOrBlank()) {
                Text(
                    text = "Origem do consumo instantâneo: ${uiState.instantConsumptionSource}",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = InterFontFamily,
                        color = StatusGreen,
                        fontSize = 10.5.sp
                    )
                )
            } else if (uiState.isConnected) {
                Text(
                    text = "Consumo instantâneo só é calculado com velocidade >= 3 km/h e sensores de massa de ar (MAF) ou pressão (MAP + IAT + RPM) reais da ECU.",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = InterFontFamily,
                        color = TextSecondary,
                        fontSize = 10.sp
                    )
                )
            }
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
