package com.example.features.trips

import android.Manifest
import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.BluetoothConnected
import androidx.compose.material.icons.filled.BluetoothDisabled
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.GpsNotFixed
import androidx.compose.material.icons.filled.GpsOff
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.util.Formatters
import com.example.database.entity.TripEntryEntity
import com.example.features.trips.gps.TripGpsSignalStatus
import com.example.ui.animations.rememberLifecycleActive
import com.example.ui.components.AutovexInsetField
import com.example.ui.components.AutovexMetallicPanel
import com.example.ui.components.opticalLiquidGlassChip
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.LiquidCyan
import com.example.ui.theme.LocalMotionEnabled
import com.example.ui.theme.OrbitronFontFamily
import com.example.ui.theme.RajdhaniFontFamily
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusGreen
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Seção da subaba TRIP PERFORMANCE no Módulo Viagens:
 * - NÃO possui botões próprios para iniciar ou finalizar deslocamento (o controle permanece no fluxo original do AUTOVEX).
 * - Quando há deslocamento ativo (`activeTrip != null`), acompanha automaticamente a viagem e exibe a telemetria real + GPS + OBD.
 * - Quando não há deslocamento ativo (`activeTrip == null`), permite conectar e exibir a telemetria real do OBD ELM327
 *   diretamente no cluster sem exigir o início de um deslocamento.
 * - Preserva integralmente a classificação automática (`TRABALHO` / `WORK` ou `PESSOAL`).
 */
@Composable
fun TripPerformanceSection(
    uiState: TripUiState,
    onRefreshGpsStatus: () -> Unit = {},
    onOpenObdConnect: () -> Unit = {},
    onRequestFinishTrip: (TripEntryEntity) -> Unit = {},
    onSetCurrentFuelBars: (Int) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val activeTrip = uiState.activeTrip
    val obdSnapshot = uiState.performanceTelemetry.obdSnapshot
    val isObdLive = obdSnapshot.isConnected
    val context = LocalContext.current
    val lifecycleActive = rememberLifecycleActive()
    val motionEnabled = LocalMotionEnabled.current && lifecycleActive

    var isDemoMode by remember { mutableStateOf(false) }
    var showPreviewWhenNoTrip by remember { mutableStateOf(false) }
    var demoState by remember { mutableStateOf(TripPerformanceDemoState()) }
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var selectedFuelBars by remember(uiState.fuelLevelReference?.bars) {
        mutableStateOf((uiState.fuelLevelReference?.bars ?: 2).coerceIn(0, 9).toFloat())
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        onRefreshGpsStatus()
    }

    // Ao conectar o OBD, prioriza automaticamente os dados reais no cluster
    LaunchedEffect(isObdLive) {
        if (isObdLive) {
            isDemoMode = false
            showPreviewWhenNoTrip = false
            demoState = demoState.copy(isAutoAnimating = false)
        }
    }

    // Relógio e verificação periódica do status do GPS enquanto a tela estiver em primeiro plano
    LaunchedEffect(lifecycleActive, activeTrip?.id, isObdLive) {
        if (!lifecycleActive) return@LaunchedEffect
        nowMillis = System.currentTimeMillis()
        if (activeTrip != null) {
            onRefreshGpsStatus()
        }
        var ticks = 0
        while (true) {
            val stepMs = if (activeTrip != null || isObdLive) 1_000L else 5_000L
            delay(stepMs)
            nowMillis = System.currentTimeMillis()
            ticks++
            if (activeTrip != null && ticks % 2 == 0) {
                onRefreshGpsStatus()
            }
        }
    }

    // Modo animado opcional exclusivo para Demonstração Visual
    LaunchedEffect(isDemoMode, demoState.isAutoAnimating, motionEnabled) {
        if (!isDemoMode || !demoState.isAutoAnimating || !motionEnabled) return@LaunchedEffect
        var tick = 0
        while (true) {
            val phase = tick * 0.14f
            val wave = ((sin(phase.toDouble()) + 1.0) / 2.0).toFloat()
            val animRpm = (1800f + wave * 4800f).coerceIn(900f, 7000f)
            val animSpeed = (32 + wave * 124f).roundToInt().coerceIn(0, 175)
            val animGear = when {
                animSpeed < 22 -> 1
                animSpeed < 48 -> 2
                animSpeed < 78 -> 3
                animSpeed < 108 -> 4
                else -> 5
            }
            val animInstantKmL = Sandero10TelemetryPhysics.estimateInstantConsumptionKmL(
                rpm = animRpm,
                speedKmh = animSpeed,
                gear = animGear
            )
            demoState = demoState.copy(
                rpm = animRpm,
                speedKmh = animSpeed,
                gear = animGear,
                instantConsumptionKmL = animInstantKmL
            )
            tick++
            delay(80L)
        }
    }

    val (_, speedSource) = uiState.performanceTelemetry.resolveUnifiedSpeedWithSource(nowMillis)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp)
            .testTag("section_trip_performance"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        FuelLevelReferenceCard(
            selectedBars = selectedFuelBars,
            savedBars = uiState.fuelLevelReference?.bars,
            onBarsChange = { selectedFuelBars = it },
            onSave = { onSetCurrentFuelBars(selectedFuelBars.roundToInt()) }
        )

        if (activeTrip == null) {
            AutovexMetallicPanel(
                hasOrangeBottomGlow = false,
                testTag = "panel_trip_performance_no_active_trip"
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    AutovexInsetField(
                        cutCornerSize = 6.dp,
                        cornerRadius = 0.dp,
                        hasAccentSeam = false,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        val headerIcon = when {
                            isObdLive -> Icons.Filled.BluetoothConnected
                            obdSnapshot.isConnectingOrInitializing -> Icons.Filled.Bluetooth
                            else -> Icons.Filled.DirectionsCar
                        }
                        val headerIconTint = when {
                            isObdLive -> StatusGreen
                            obdSnapshot.isConnectingOrInitializing -> StatusAmber
                            else -> ClusterNeonOrange
                        }
                        val headerTitle = when {
                            isObdLive && isDemoMode -> "OBD ATIVO • DEMONSTRAÇÃO VISUAL ATIVADA"
                            isObdLive -> "TELEMETRIA OBD ATIVA • SEM DESLOCAMENTO"
                            obdSnapshot.isConnectingOrInitializing -> "CONECTANDO AO OBD ELM327..."
                            else -> "NENHUM DESLOCAMENTO ATIVO"
                        }
                        val headerBody = when {
                            isObdLive -> "Recebendo dados reais da ECU (ELM327) diretamente no painel sem precisar iniciar um deslocamento. Inicie um deslocamento pelo AUTOVEX apenas se quiser registrar viagem, distância e reembolso."
                            obdSnapshot.isConnectingOrInitializing -> "Inicializando comunicação com a central eletrônica para receber telemetria em tempo real sem deslocamento ativo."
                            else -> "Conecte o adaptador OBD ELM327 para enviar dados em tempo real sem iniciar um deslocamento, ou inicie um deslocamento pelo AUTOVEX (módulo Painel ou + NOVO) para acompanhar viagem e GPS."
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = headerIcon,
                                contentDescription = headerTitle,
                                tint = headerIconTint,
                                modifier = Modifier.size(22.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = headerTitle,
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontFamily = RajdhaniFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 1.sp,
                                        color = if (isObdLive && !isDemoMode) StatusGreen else TextPrimary
                                    )
                                )
                                Text(
                                    text = headerBody,
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontFamily = InterFontFamily,
                                        color = TextSecondary
                                    )
                                )
                            }
                        }
                    }

                    ObdStatusActionRow(
                        obdSnapshot = obdSnapshot,
                        speedSource = speedSource,
                        hasActiveTrip = false,
                        onOpenObdConnect = onOpenObdConnect
                    )

                    if (!isObdLive) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .opticalLiquidGlassChip(
                                    isSelected = showPreviewWhenNoTrip,
                                    accentColor = ClusterNeonOrange,
                                    cornerRadius = 10.dp
                                )
                                .clickable {
                                    showPreviewWhenNoTrip = !showPreviewWhenNoTrip
                                    if (showPreviewWhenNoTrip) {
                                        isDemoMode = true
                                    }
                                }
                                .testTag("btn_trip_performance_preview_cluster"),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Speed,
                                    contentDescription = "Pré-visualizar painel",
                                    tint = ClusterNeonOrange,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = if (showPreviewWhenNoTrip) "OCULTAR PRÉ-VISUALIZAÇÃO DO PAINEL" else "PRÉ-VISUALIZAR CLUSTER (MODO DEMONSTRAÇÃO)",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontFamily = RajdhaniFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        color = TextPrimary
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            if (isObdLive) {
                TripPerformanceCluster(
                    telemetry = uiState.performanceTelemetry,
                    isDemoMode = isDemoMode,
                    demoState = demoState,
                    nowMillis = nowMillis
                )
                DemoControlsCard(
                    isDemoMode = isDemoMode,
                    allowRealSwitch = true,
                    isObdConnected = true,
                    hasActiveTrip = false,
                    demoState = demoState,
                    onToggleDemoMode = { enabled ->
                        isDemoMode = enabled
                        if (!enabled) {
                            demoState = demoState.copy(isAutoAnimating = false)
                        }
                    },
                    onUpdateDemoState = { demoState = it }
                )
            } else if (showPreviewWhenNoTrip) {
                TripPerformanceCluster(
                    telemetry = uiState.performanceTelemetry,
                    isDemoMode = true,
                    demoState = demoState,
                    nowMillis = nowMillis
                )
                DemoControlsCard(
                    isDemoMode = true,
                    allowRealSwitch = false,
                    hasActiveTrip = false,
                    demoState = demoState,
                    onToggleDemoMode = { isDemoMode = it },
                    onUpdateDemoState = { demoState = it }
                )
            }

            TripPerformanceChartsSuite(
                telemetry = uiState.performanceTelemetry,
                sessionAnalytics = uiState.performanceSessionAnalytics,
                generalOverview = uiState.generalPerformanceOverview,
                isDemoMode = (!isObdLive && showPreviewWhenNoTrip) || (isObdLive && isDemoMode),
                demoState = demoState,
                nowMillis = nowMillis
            )
        } else {
            val gpsStatus = uiState.performanceTelemetry.resolveGpsStatus(nowMillis)
            ActiveTripStrip(
                activeTrip = activeTrip,
                isDemoMode = isDemoMode,
                gpsStatus = gpsStatus,
                obdSnapshot = obdSnapshot,
                speedSource = speedSource,
                onOpenObdConnect = onOpenObdConnect,
                onRequestFinishTrip = { onRequestFinishTrip(activeTrip) },
                onRequestLocationPermission = {
                    locationPermissionLauncher.launch(
                        arrayOf(
                            Manifest.permission.ACCESS_FINE_LOCATION,
                            Manifest.permission.ACCESS_COARSE_LOCATION
                        )
                    )
                },
                onOpenLocationSettings = {
                    runCatching {
                        context.startActivity(
                            Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        )
                    }
                }
            )

            TripPerformanceCluster(
                telemetry = uiState.performanceTelemetry,
                isDemoMode = isDemoMode,
                demoState = demoState,
                nowMillis = nowMillis
            )

            TripFuelLiveCard(
                trip = activeTrip,
                telemetry = uiState.performanceTelemetry,
                session = uiState.performanceSessionAnalytics
            )

            DemoControlsCard(
                isDemoMode = isDemoMode,
                allowRealSwitch = true,
                isObdConnected = isObdLive,
                hasActiveTrip = true,
                demoState = demoState,
                onToggleDemoMode = { enabled ->
                    isDemoMode = enabled
                    if (!enabled) {
                        demoState = demoState.copy(isAutoAnimating = false)
                    }
                },
                onUpdateDemoState = { demoState = it }
            )

            TripPerformanceChartsSuite(
                telemetry = uiState.performanceTelemetry,
                sessionAnalytics = uiState.performanceSessionAnalytics,
                generalOverview = uiState.generalPerformanceOverview,
                isDemoMode = isDemoMode,
                demoState = demoState,
                nowMillis = nowMillis
            )
        }

        CompletedTripRouteHistory(routes = uiState.completedTripGpsRoutes)
    }
}


@Composable
private fun FuelLevelReferenceCard(
    selectedBars: Float,
    savedBars: Int?,
    onBarsChange: (Float) -> Unit,
    onSave: () -> Unit
) {
    AutovexMetallicPanel(
        hasOrangeBottomGlow = false,
        testTag = "card_trip_fuel_level_reference"
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "SINCRONIZAR NÍVEL REAL DO TANQUE",
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = RajdhaniFontFamily,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )
            )
            Text(
                text = "Ajuste conforme as barras do painel do veículo. Esse ponto fica salvo e a estimativa passa a descontar o consumo a partir dele.",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = InterFontFamily,
                    color = TextSecondary
                )
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "${selectedBars.roundToInt()}/9 BARRAS",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = OrbitronFontFamily,
                        fontWeight = FontWeight.Bold,
                        color = ClusterNeonOrange
                    )
                )
                Text(
                    text = if (savedBars == null) "AINDA NÃO SALVO" else "SALVO: $savedBars/9",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = RajdhaniFontFamily,
                        fontWeight = FontWeight.Bold,
                        color = TextSecondary
                    )
                )
            }
            Slider(
                value = selectedBars.coerceIn(0f, 9f),
                onValueChange = onBarsChange,
                valueRange = 0f..9f,
                steps = 8,
                colors = SliderDefaults.colors(
                    thumbColor = ClusterNeonOrange,
                    activeTrackColor = ClusterNeonOrange,
                    inactiveTrackColor = ClusterMetallicTrack
                ),
                modifier = Modifier.fillMaxWidth().testTag("slider_trip_fuel_reference_bars")
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 46.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xFF20252D))
                    .border(1.dp, ClusterMetallicFrame, RoundedCornerShape(8.dp))
                    .clickable(onClick = onSave)
                    .testTag("btn_save_trip_fuel_reference"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "SALVAR NÍVEL ATUAL",
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = RajdhaniFontFamily,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                )
            }
        }
    }
}

@Composable
private fun ActiveTripStrip(
    activeTrip: TripEntryEntity,
    isDemoMode: Boolean,
    gpsStatus: TripGpsSignalStatus,
    obdSnapshot: com.example.features.obd.ObdLiveSnapshot,
    speedSource: TripSpeedSource,
    onOpenObdConnect: () -> Unit,
    onRequestFinishTrip: () -> Unit,
    onRequestLocationPermission: () -> Unit,
    onOpenLocationSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isWork = activeTrip.purpose.equals("TRABALHO", ignoreCase = true)
    val classificationLabel = if (isWork) "PROFISSIONAL (WORK)" else "PESSOAL (SEM REEMBOLSO)"
    val classificationColor = if (isWork) ElectricBlue else StatusGreen

    val (gpsIcon, gpsLabel, gpsTint) = when (gpsStatus) {
        TripGpsSignalStatus.ACTIVE -> Triple(
            Icons.Filled.GpsFixed,
            "GPS ATIVO • CAPTURANDO TELEMETRIA EM TEMPO REAL",
            StatusGreen
        )
        TripGpsSignalStatus.SEARCHING -> Triple(
            Icons.Filled.GpsNotFixed,
            "AGUARDANDO PRIMEIRO SINAL GPS DO DISPOSITIVO...",
            StatusAmber
        )
        TripGpsSignalStatus.SIGNAL_LOST -> Triple(
            Icons.Filled.GpsNotFixed,
            "SINAL GPS PERDIDO • TEMPO PARADO PAUSADO",
            StatusAmber
        )
        TripGpsSignalStatus.GPS_DISABLED -> Triple(
            Icons.Filled.GpsOff,
            "GPS DESATIVADO NO APARELHO",
            ClusterRedline
        )
        TripGpsSignalStatus.PERMISSION_REQUIRED -> Triple(
            Icons.Filled.GpsOff,
            "PERMISSÃO DE LOCALIZAÇÃO NECESSÁRIA PARA O GPS",
            ClusterRedline
        )
        TripGpsSignalStatus.INACTIVE -> Triple(
            Icons.Filled.GpsNotFixed,
            "AGUARDANDO DESLOCAMENTO ATIVO",
            TextMuted
        )
    }

    AutovexMetallicPanel(
        modifier = modifier.fillMaxWidth(),
        hasOrangeBottomGlow = false,
        hasRivets = true,
        cutCornerSize = 10.dp,
        testTag = "trip_performance_active_strip"
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            AutovexInsetField(
                cutCornerSize = 6.dp,
                cornerRadius = 0.dp,
                hasAccentSeam = false,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (isDemoMode) "VIAGEM ATIVA • DEMONSTRAÇÃO VISUAL ATIVADA" else "DESLOCAMENTO ATIVO EM ACOMPANHAMENTO",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = RajdhaniFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.5.sp,
                                letterSpacing = 0.8.sp,
                                color = if (isDemoMode) ClusterAmber else StatusGreen
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = classificationLabel,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = RajdhaniFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp,
                                color = classificationColor
                            ),
                            maxLines = 1,
                            modifier = Modifier
                                .padding(start = 6.dp)
                                .testTag("trip_performance_active_purpose")
                        )
                    }
                    Text(
                        text = "${activeTrip.origin} ➔ ${activeTrip.destination}",
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            color = TextPrimary
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("trip_performance_active_route")
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("trip_performance_gps_status_banner"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = gpsIcon,
                    contentDescription = gpsLabel,
                    tint = gpsTint,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = gpsLabel,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = RajdhaniFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.5.sp,
                        color = gpsTint
                    ),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (gpsStatus == TripGpsSignalStatus.PERMISSION_REQUIRED) {
                    Box(
                        modifier = Modifier
                            .heightIn(min = 36.dp)
                            .opticalLiquidGlassChip(
                                isSelected = true,
                                accentColor = ClusterNeonOrange,
                                cornerRadius = 8.dp
                            )
                            .clickable(onClick = onRequestLocationPermission)
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                            .testTag("btn_trip_performance_grant_gps"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "PERMITIR GPS",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = RajdhaniFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp,
                                color = TextPrimary
                            )
                        )
                    }
                } else if (gpsStatus == TripGpsSignalStatus.GPS_DISABLED) {
                    Box(
                        modifier = Modifier
                            .heightIn(min = 36.dp)
                            .opticalLiquidGlassChip(
                                isSelected = true,
                                accentColor = ClusterNeonOrange,
                                cornerRadius = 8.dp
                            )
                            .clickable(onClick = onOpenLocationSettings)
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                            .testTag("btn_trip_performance_enable_gps"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "ATIVAR GPS",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = RajdhaniFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp,
                                color = TextPrimary
                            )
                        )
                    }
                }
            }

            ObdStatusActionRow(
                obdSnapshot = obdSnapshot,
                speedSource = speedSource,
                hasActiveTrip = true,
                onOpenObdConnect = onOpenObdConnect
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .opticalLiquidGlassChip(
                        isSelected = true,
                        accentColor = StatusGreen,
                        cornerRadius = 10.dp
                    )
                    .clickable(onClick = onRequestFinishTrip)
                    .testTag("btn_trip_performance_finish_trip"),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Flag,
                        contentDescription = "Finalizar deslocamento e ver resumo",
                        tint = StatusGreen,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "FINALIZAR DESLOCAMENTO E VER RESUMO",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = RajdhaniFontFamily,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp,
                            color = TextPrimary
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun ObdStatusActionRow(
    obdSnapshot: com.example.features.obd.ObdLiveSnapshot,
    speedSource: TripSpeedSource,
    hasActiveTrip: Boolean,
    onOpenObdConnect: () -> Unit,
    modifier: Modifier = Modifier
) {
    val obdOriginText = when {
        obdSnapshot.isConnected -> buildString {
            append("OBD ELM327 CONECTADO")
            append(" • VEL: ")
            append(
                when (speedSource) {
                    TripSpeedSource.OBD_ELM327 -> "ECU (OBD)"
                    TripSpeedSource.GPS -> "GPS (ALTERNATIVA)"
                    TripSpeedSource.NONE -> "AGUARDANDO"
                }
            )
            if (obdSnapshot.dtcs.isNotEmpty() || obdSnapshot.milActive == true) {
                append(" • ${obdSnapshot.dtcs.size} FALHA(S)")
            }
        }
        obdSnapshot.isConnectingOrInitializing -> if (hasActiveTrip) {
            "OBD ELM327 RECONECTANDO/INICIALIZANDO... • VEL: GPS"
        } else {
            "OBD ELM327 RECONECTANDO/INICIALIZANDO... • SEM DESLOCAMENTO"
        }
        else -> if (hasActiveTrip) {
            "ELM327 DESCONECTADO • VELOCIDADE VIA GPS"
        } else {
            "ELM327 DESCONECTADO • CONECTE PARA TELEMETRIA SEM DESLOCAMENTO"
        }
    }
    val obdTint = when {
        obdSnapshot.isConnected && (obdSnapshot.dtcs.isNotEmpty() || obdSnapshot.milActive == true) -> StatusAmber
        obdSnapshot.isConnected -> StatusGreen
        obdSnapshot.isConnectingOrInitializing -> StatusAmber
        else -> TextSecondary
    }
    val obdIcon = when {
        obdSnapshot.isConnected -> Icons.Filled.BluetoothConnected
        obdSnapshot.isConnectingOrInitializing -> Icons.Filled.Bluetooth
        else -> Icons.Filled.BluetoothDisabled
    }

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = obdIcon,
            contentDescription = obdOriginText,
            tint = obdTint,
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = obdOriginText,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = RajdhaniFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 10.sp,
                color = obdTint
            ),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .testTag("trip_performance_obd_status_banner")
        )
        Box(
            modifier = Modifier
                .heightIn(min = 48.dp)
                .opticalLiquidGlassChip(
                    isSelected = obdSnapshot.isConnected,
                    accentColor = ClusterNeonOrange,
                    cornerRadius = 8.dp
                )
                .clickable(onClick = onOpenObdConnect)
                .padding(horizontal = 10.dp, vertical = 6.dp)
                .testTag("btn_trip_performance_open_obd"),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = if (obdSnapshot.isConnected) "OBD / FALHAS" else "OBD CONNECT",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = RajdhaniFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 9.8.sp,
                    color = TextPrimary
                )
            )
        }
    }
}

@Composable
private fun DemoControlsCard(
    isDemoMode: Boolean,
    allowRealSwitch: Boolean,
    demoState: TripPerformanceDemoState,
    onToggleDemoMode: (Boolean) -> Unit,
    onUpdateDemoState: (TripPerformanceDemoState) -> Unit,
    modifier: Modifier = Modifier,
    isObdConnected: Boolean = false,
    hasActiveTrip: Boolean = true
) {
    AutovexMetallicPanel(
        hasOrangeBottomGlow = false,
        hasRivets = true,
        cutCornerSize = 10.dp,
        testTag = "panel_trip_performance_demo_controls",
        modifier = modifier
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
                        imageVector = Icons.Filled.Tune,
                        contentDescription = "Controles do painel",
                        tint = ClusterNeonOrange,
                        modifier = Modifier.size(18.dp)
                    )
                    Column {
                        Text(
                            text = "CONTROLES DO PAINEL / DEMONSTRAÇÃO",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = RajdhaniFontFamily,
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = when {
                                isDemoMode -> "Valores simulados apenas para teste visual do cluster"
                                isObdConnected && hasActiveTrip -> "Telemetria real ELM327 + GPS + dados do AUTOVEX"
                                isObdConnected -> "Telemetria real ELM327 sem deslocamento ativo"
                                else -> "Dados reais do AUTOVEX e GPS (ELM327 desconectado)"
                            },
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = InterFontFamily,
                                fontSize = 10.sp,
                                color = TextMuted
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            if (allowRealSwitch) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ModeSwitchChip(
                        label = "DADOS REAIS (AUTOVEX)",
                        selected = !isDemoMode,
                        onClick = { onToggleDemoMode(false) },
                        testTag = "chip_performance_real_mode",
                        modifier = Modifier.weight(1f)
                    )
                    ModeSwitchChip(
                        label = "MODO DEMONSTRAÇÃO",
                        selected = isDemoMode,
                        onClick = { onToggleDemoMode(true) },
                        testTag = "chip_performance_demo_mode",
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            if (isDemoMode) {
                AutovexInsetField(
                    cutCornerSize = 6.dp,
                    cornerRadius = 0.dp,
                    hasAccentSeam = false,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .opticalLiquidGlassChip(
                                        isSelected = demoState.isAutoAnimating,
                                        accentColor = ClusterNeonOrange,
                                        cornerRadius = 10.dp
                                    )
                                    .clickable {
                                        onUpdateDemoState(demoState.copy(isAutoAnimating = !demoState.isAutoAnimating))
                                    }
                                    .testTag("btn_demo_auto_animate"),
                                contentAlignment = Alignment.Center
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.padding(horizontal = 10.dp)
                                ) {
                                    Icon(
                                        imageVector = if (demoState.isAutoAnimating) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                        contentDescription = "Alternar animação demonstrativa",
                                        tint = ClusterNeonOrange,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = if (demoState.isAutoAnimating) "PAUSAR ANIMAÇÃO" else "MODO ANIMADO",
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontFamily = RajdhaniFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            color = TextPrimary
                                        ),
                                        maxLines = 1
                                    )
                                }
                            }

                            Box(
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .border(1.dp, ClusterMetallicFrame, RoundedCornerShape(10.dp))
                                    .background(Color(0xFF141820))
                                    .clickable { onUpdateDemoState(TripPerformanceDemoState()) }
                                    .padding(horizontal = 14.dp)
                                    .testTag("btn_demo_reset_defaults"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "PADRÃO 720RD",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = RajdhaniFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        color = TextSecondary
                                    )
                                )
                            }
                        }

                        DemoSliderRow(
                            label = "Rotação (RPM)",
                            valueLabel = "${demoState.rpm.roundToInt()} rpm",
                            value = demoState.rpm,
                            valueRange = 800f..7500f,
                            onValueChange = { v ->
                                val nextInstant = Sandero10TelemetryPhysics.estimateInstantConsumptionKmL(
                                    rpm = v,
                                    speedKmh = demoState.speedKmh,
                                    gear = demoState.gear
                                )
                                onUpdateDemoState(
                                    demoState.copy(
                                        rpm = v,
                                        instantConsumptionKmL = nextInstant,
                                        isAutoAnimating = false
                                    )
                                )
                            },
                            sliderTag = "slider_demo_rpm"
                        )

                        DemoSliderRow(
                            label = "Velocidade",
                            valueLabel = "${demoState.speedKmh} km/h",
                            value = demoState.speedKmh.toFloat(),
                            valueRange = 0f..180f,
                            onValueChange = { v ->
                                val nextSpeed = v.roundToInt()
                                val nextInstant = Sandero10TelemetryPhysics.estimateInstantConsumptionKmL(
                                    rpm = demoState.rpm,
                                    speedKmh = nextSpeed,
                                    gear = demoState.gear
                                )
                                onUpdateDemoState(
                                    demoState.copy(
                                        speedKmh = nextSpeed,
                                        instantConsumptionKmL = nextInstant,
                                        isAutoAnimating = false
                                    )
                                )
                            },
                            sliderTag = "slider_demo_speed"
                        )

                        DemoSliderRow(
                            label = "Marcha",
                            valueLabel = demoState.gearDisplay,
                            value = demoState.gear.toFloat(),
                            valueRange = 0f..5f,
                            steps = 4,
                            onValueChange = { v ->
                                val nextGear = v.roundToInt().coerceIn(0, 5)
                                val nextInstant = Sandero10TelemetryPhysics.estimateInstantConsumptionKmL(
                                    rpm = demoState.rpm,
                                    speedKmh = demoState.speedKmh,
                                    gear = nextGear
                                )
                                onUpdateDemoState(
                                    demoState.copy(
                                        gear = nextGear,
                                        instantConsumptionKmL = nextInstant,
                                        isAutoAnimating = false
                                    )
                                )
                            },
                            sliderTag = "slider_demo_gear"
                        )

                        DemoSliderRow(
                            label = "Consumo Instantâneo (Sandero 1.0)",
                            valueLabel = "${String.format(Locale("pt", "BR"), "%.1f", demoState.instantConsumptionKmL)} km/L",
                            value = demoState.instantConsumptionKmL.toFloat(),
                            valueRange = 0f..25.0f,
                            onValueChange = { v ->
                                onUpdateDemoState(
                                    demoState.copy(
                                        instantConsumptionKmL = ((v * 10f).roundToInt() / 10.0),
                                        isAutoAnimating = false
                                    )
                                )
                            },
                            sliderTag = "slider_demo_instant_consumption"
                        )

                        DemoSliderRow(
                            label = "Temperatura Motor",
                            valueLabel = "${demoState.coolantTempC} °C",
                            value = demoState.coolantTempC.toFloat(),
                            valueRange = 20f..120f,
                            onValueChange = { v ->
                                onUpdateDemoState(demoState.copy(coolantTempC = v.roundToInt()))
                            },
                            sliderTag = "slider_demo_temp"
                        )

                        DemoSliderRow(
                            label = "Combustível (Tanque 50 L)",
                            valueLabel = "${demoState.fuelBlocks}/8 (~${String.format(Locale("pt", "BR"), "%.1f", demoState.demoFuelLiters)} L)",
                            value = demoState.fuelBlocks.toFloat(),
                            valueRange = 0f..8f,
                            steps = 7,
                            onValueChange = { v ->
                                val blocks = v.roundToInt().coerceIn(0, 8)
                                val liters = Sandero10TelemetryPhysics.calculateFuelLitersFrom8Blocks(blocks)
                                val autoKm = Sandero10TelemetryPhysics.calculateSanderoAutonomyKm(
                                    litersRemaining = liters,
                                    referenceKmL = demoState.demoAvgConsumptionKmL
                                ).roundToInt()
                                onUpdateDemoState(
                                    demoState.copy(
                                        fuelBlocks = blocks,
                                        autonomyKm = autoKm
                                    )
                                )
                            },
                            sliderTag = "slider_demo_fuel"
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ModeSwitchChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .opticalLiquidGlassChip(
                isSelected = selected,
                accentColor = ClusterNeonOrange,
                cornerRadius = 10.dp
            )
            .clickable(onClick = onClick)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = RajdhaniFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                color = if (selected) TextPrimary else TextSecondary
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp)
        )
    }
}

@Composable
private fun DemoSliderRow(
    label: String,
    valueLabel: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    sliderTag: String,
    steps: Int = 0
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = InterFontFamily,
                    fontSize = 11.sp,
                    color = TextSecondary
                )
            )
            Text(
                text = valueLabel,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = OrbitronFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    color = Color.White
                )
            )
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            steps = steps,
            colors = SliderDefaults.colors(
                thumbColor = ClusterNeonOrange,
                activeTrackColor = ClusterNeonOrange,
                inactiveTrackColor = ClusterMetallicTrack
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag(sliderTag)
        )
    }
}


@Composable
private fun TripFuelLiveCard(
    trip: TripEntryEntity,
    telemetry: TripPerformanceLiveTelemetry,
    session: TripPerformanceSessionAnalytics
) {
    val fuelType = trip.fuelTypeAtStart ?: telemetry.activeFuelLabel
    val estimate = TripFuelEstimateEngine.calculate(
        distanceKm = telemetry.resolveDisplayDistanceKm() ?: telemetry.tripDistanceKm,
        historicalKmL = trip.fuelReferenceKmL ?: telemetry.avgConsumptionKmL,
        idleTimeMs = session.idleTimeMs,
        estimatedIdleFuelLiters = session.estimatedIdleFuelLiters.takeIf { session.hasIdleTelemetry },
        rpmEcoTimeMs = session.rpmEcoTimeMs,
        rpmCruiseTimeMs = session.rpmCruiseTimeMs,
        rpmHighTimeMs = session.rpmHighTimeMs,
        fuelType = fuelType
    )
    val idleDuration = if (session.hasIdleTelemetry) {
        TripPerformanceTelemetryBuilder.formatCompactDurationPtBr(session.idleTimeMs)
    } else "--"
    val idleFuel = estimate.idleLiters?.let { "${Formatters.formatNumber(it, 2)} L" } ?: "--"
    val totalFuel = estimate.totalLiters?.let { "${Formatters.formatNumber(it, 2)} L" } ?: "--"
    val currentAutonomy = telemetry.estimatedAutonomyKm?.let {
        "${Formatters.formatNumber(it, 0)} km"
    } ?: "--"

    AutovexMetallicPanel(
        hasOrangeBottomGlow = false,
        cutCornerSize = 8.dp,
        testTag = "card_trip_fuel_monitor"
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "FUEL MONITOR • ESTIMATIVAS DA VIAGEM",
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = RajdhaniFontFamily,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.7.sp,
                    color = TextPrimary
                )
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TripFuelMetric(
                    label = "COMBUSTÍVEL TOTAL",
                    value = totalFuel,
                    modifier = Modifier.weight(1f),
                    accent = StatusGreen
                )
                TripFuelMetric(
                    label = "MARCHA LENTA",
                    value = idleDuration,
                    modifier = Modifier.weight(1f),
                    accent = ElectricBlue
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TripFuelMetric(
                    label = "GASTO PARADO",
                    value = idleFuel,
                    modifier = Modifier.weight(1f),
                    accent = StatusAmber
                )
                TripFuelMetric(
                    label = "AUTONOMIA ATUAL",
                    value = currentAutonomy,
                    modifier = Modifier.weight(1f),
                    accent = LiquidCyan
                )
            }
            Text(
                text = when (estimate.source) {
                    "HISTORICAL_CYCLE_PLUS_RPM_IDLE_MODEL" -> "Base: média dos ciclos completos • ajuste por RPM • estimativa"
                    "HISTORICAL_CYCLE" -> "Base: média histórica de abastecimentos • estimativa"
                    "RPM_IDLE_MODEL_ONLY" -> "Somente estimativa de marcha lenta por RPM"
                    else -> "Aguardando média histórica e/ou leituras válidas de RPM e velocidade"
                },
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = InterFontFamily,
                    color = TextSecondary
                )
            )
        }
    }
}

@Composable
private fun TripFuelMetric(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    accent: Color
) {
    AutovexInsetField(
        cutCornerSize = 5.dp,
        cornerRadius = 0.dp,
        hasAccentSeam = false,
        contentPadding = PaddingValues(horizontal = 9.dp, vertical = 8.dp),
        modifier = modifier
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = RajdhaniFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 9.sp,
                    color = TextSecondary
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = OrbitronFontFamily,
                    fontWeight = FontWeight.Bold,
                    color = accent
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
