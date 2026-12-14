package com.example.features.trips

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.util.Formatters
import com.example.ui.components.AutovexInsetField
import com.example.ui.components.AutovexMetallicPanel
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.OrbitronFontFamily
import com.example.ui.theme.RajdhaniFontFamily
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Painel Digital Esportivo (Digital Instrument Cluster) — Estilo Supercarro 720S em modo escuro (#000000).
 *
 * - Modo Real (`isDemoMode = false`): apresenta exclusivamente dados reais do AUTOVEX (distância da viagem,
 *   tempo decorrido, consumo médio km/L, velocidade média calculada quando aplicável, odômetro, hodômetro parcial,
 *   combustível calibrado, autonomia e rota ativa). Campos dependentes de OBD/GPS/clima exibem "--" sem valores fictícios.
 * - Modo Demonstração (`isDemoMode = true`): exibe a leitura completa interativa para testes visuais do cluster.
 */
@Composable
fun TripPerformanceCluster(
    telemetry: TripPerformanceLiveTelemetry,
    isDemoMode: Boolean,
    demoState: TripPerformanceDemoState,
    nowMillis: Long,
    modifier: Modifier = Modifier
) {
    val activeTrip = telemetry.activeTrip
    val clockStr = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(nowMillis))

    val distanceDisplay: String
    val timeDisplay: String
    val timeBreakdownDisplay: String?
    val consumptionDisplay: String
    val consumptionUnit: String
    val avgSpeedDisplay: String
    val maxSpeedDisplay: String?
    val odometerDisplay: String
    val tripmeterDisplay: String
    val rpmValue: Float?
    val speedDisplay: String
    val speedUnitLabel: String
    val gearDisplay: String
    val instantConsumptionValue: Double?
    val coolantTempValue: Int?
    val fuelBlocksValue: Int?
    val fuelProgressBarsValue: Double?
    val fuelLitersValue: Double?
    val autonomyKmValue: Double?
    val outsideTempStr: String
    val navStatusText: String

    if (isDemoMode) {
        distanceDisplay = "${Formatters.formatNumber(demoState.demoDistanceKm, 1)} km"
        timeDisplay = "${Formatters.formatNumber(demoState.demoTimeHours, 1)} h"
        timeBreakdownDisplay = "Mov 24m • Par 06m"
        consumptionDisplay = Formatters.formatNumber(demoState.demoAvgConsumptionKmL, 1)
        consumptionUnit = "km/L"
        avgSpeedDisplay = "${Formatters.formatNumber(demoState.demoAvgSpeedKmh, 1)} km/h"
        maxSpeedDisplay = "Máx ${demoState.speedKmh} km/h"
        odometerDisplay = "${Formatters.formatNumber(demoState.demoOdometerKm, 1)} km"
        tripmeterDisplay = "${Formatters.formatNumber(demoState.demoTripmeterKm, 1)} km"
        rpmValue = demoState.rpm
        speedDisplay = demoState.speedKmh.toString()
        speedUnitLabel = "KM/H"
        gearDisplay = demoState.gearDisplay
        instantConsumptionValue = demoState.instantConsumptionKmL
        coolantTempValue = demoState.coolantTempC
        fuelBlocksValue = demoState.fuelBlocks
        fuelProgressBarsValue = demoState.fuelBlocks.toDouble()
        fuelLitersValue = demoState.demoFuelLiters
        autonomyKmValue = demoState.autonomyKm.toDouble()
        outsideTempStr = "${demoState.outsideTempC} °C"
        navStatusText = "Sandero 1.0 • Modo Demonstração"
    } else {
        val elapsedMs = telemetry.computeElapsedMs(nowMillis)
        val liveDistanceKm = telemetry.resolveDisplayDistanceKm()
        val computedAvgSpeed = telemetry.computeAvgSpeedKmh(nowMillis)
        val (liveSpeedKmh, speedSource) = telemetry.resolveUnifiedSpeedWithSource(nowMillis)
        val maxSpeedKmh = telemetry.resolveMaxSpeedKmh()
        val movingTimeMs = telemetry.resolveMovingTimeMs(nowMillis)
        val stoppedTimeMs = telemetry.resolveStoppedTimeMs(nowMillis)
        val instantPair = telemetry.resolveInstantConsumptionWithSource(nowMillis)

        distanceDisplay = TripPerformanceTelemetryBuilder.formatDecimalPtBr(liveDistanceKm, 1, "km")
        timeDisplay = TripPerformanceTelemetryBuilder.formatClockDurationPtBr(elapsedMs)
        timeBreakdownDisplay = if (movingTimeMs != null && stoppedTimeMs != null) {
            "Mov ${TripPerformanceTelemetryBuilder.formatCompactDurationPtBr(movingTimeMs)} • Par ${TripPerformanceTelemetryBuilder.formatCompactDurationPtBr(stoppedTimeMs)}"
        } else {
            null
        }
        consumptionDisplay = TripPerformanceTelemetryBuilder.formatDecimalPtBr(telemetry.avgConsumptionKmL, 1)
        consumptionUnit = "km/L"
        avgSpeedDisplay = TripPerformanceTelemetryBuilder.formatDecimalPtBr(computedAvgSpeed, 1, "km/h")
        maxSpeedDisplay = maxSpeedKmh?.let {
            "Máx ${Formatters.formatNumber(it, 0)} km/h"
        }
        odometerDisplay = TripPerformanceTelemetryBuilder.formatDecimalPtBr(telemetry.currentOdometerKm, 1, "km")
        tripmeterDisplay = TripPerformanceTelemetryBuilder.formatDecimalPtBr(liveDistanceKm, 1, "km")
        rpmValue = telemetry.resolveRpm()
        speedDisplay = liveSpeedKmh?.toString() ?: "--"
        speedUnitLabel = when (speedSource) {
            TripSpeedSource.OBD_ELM327 -> "KM/H • OBD"
            TripSpeedSource.GPS -> "KM/H • GPS"
            TripSpeedSource.NONE -> "KM/H"
        }
        gearDisplay = "-"
        instantConsumptionValue = instantPair?.first
        coolantTempValue = telemetry.resolveCoolantTempC()
        fuelBlocksValue = telemetry.fuelBlocksLit
        fuelProgressBarsValue = telemetry.fuelProgressBars
        fuelLitersValue = telemetry.estimatedFuelLiters
        autonomyKmValue = telemetry.estimatedAutonomyKm
        outsideTempStr = "-- °C"
        navStatusText = when {
            activeTrip != null -> "${activeTrip.origin} ➔ ${activeTrip.destination}"
            telemetry.obdSnapshot.isConnected -> "OBD ELM327 conectado • Sem deslocamento ativo"
            else -> "Nenhum deslocamento ativo no momento"
        }
    }

    AutovexMetallicPanel(
        modifier = modifier.fillMaxWidth(),
        hasOrangeBottomGlow = false,
        hasRivets = true,
        cutCornerSize = 12.dp,
        testTag = "trip_performance_digital_cluster"
    ) {
        // Cavidade interna em Baixo-Relevo em fibra de carbono 3D escura com detalhes dourados (sem iluminação nas bordas do card)
        AutovexInsetField(
            cutCornerSize = 8.dp,
            cornerRadius = 0.dp,
            hasAccentSeam = false,
            contentPadding = PaddingValues(3.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .drawWithCache {
                        val carbonBrush = buildDarkGoldCarbonShaderBrush((16f * density).toInt().coerceIn(40, 80))
                        val depthOverlay = Brush.verticalGradient(
                            colors = listOf(
                                Color(0x40000000),
                                Color(0x10000000),
                                Color(0x46000000)
                            )
                        )
                        onDrawBehind {
                            drawRect(brush = carbonBrush)
                            drawRect(brush = depthOverlay)
                        }
                    }
                    .padding(horizontal = 8.dp, vertical = 8.dp)
            ) {
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val isWideLayout = maxWidth >= 500.dp

                if (isWideLayout) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Min),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Coluna Esquerda (Status do Veículo & Viagem)
                        LeftVehicleStatusColumn(
                            distanceDisplay = distanceDisplay,
                            timeDisplay = timeDisplay,
                            timeBreakdownDisplay = timeBreakdownDisplay,
                            consumptionDisplay = consumptionDisplay,
                            consumptionUnit = consumptionUnit,
                            avgSpeedDisplay = avgSpeedDisplay,
                            maxSpeedDisplay = maxSpeedDisplay,
                            odometerDisplay = odometerDisplay,
                            tripmeterDisplay = tripmeterDisplay,
                            isDemoMode = isDemoMode,
                            hasActiveTrip = activeTrip != null,
                            modifier = Modifier
                                .weight(0.30f)
                                .padding(end = 8.dp)
                        )

                        NeonVerticalDivider(modifier = Modifier.fillMaxHeight().padding(vertical = 8.dp))

                        // Coluna Central (Conta-giros, Velocímetro Digital e START/STOP)
                        Box(
                            modifier = Modifier
                                .weight(0.42f)
                                .padding(horizontal = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            PrimaryRpmSpeedClusterDial(
                                rpm = rpmValue,
                                speedDisplay = speedDisplay,
                                gearDisplay = gearDisplay,
                                isStartStopReady = isDemoMode || activeTrip != null || telemetry.obdSnapshot.isConnected,
                                speedUnitLabel = speedUnitLabel,
                                showGearIndicator = false,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .widthIn(max = 260.dp)
                            )
                        }

                        NeonVerticalDivider(modifier = Modifier.fillMaxHeight().padding(vertical = 8.dp))

                        // Coluna Direita (720RD + Dual Arc Consumo Inst./Temp + Barra Combustível + Autonomia)
                        RightTelemetryColumn(
                            instantConsumptionKmL = instantConsumptionValue,
                            coolantTempC = coolantTempValue,
                            fuelBlocks = fuelBlocksValue,
                            fuelProgressBars = fuelProgressBarsValue,
                            fuelLiters = fuelLitersValue,
                            autonomyKm = autonomyKmValue,
                            modifier = Modifier
                                .weight(0.28f)
                                .padding(start = 8.dp)
                        )
                    }
                } else {
                    // Layout responsivo para retrato em smartphone sem compressão de leitura
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = when {
                                    isDemoMode -> "MODO DEMONSTRAÇÃO"
                                    activeTrip == null && telemetry.obdSnapshot.isConnected -> "OBD EM TEMPO REAL"
                                    else -> "TELEMETRIA EM TEMPO REAL"
                                },
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = RajdhaniFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp,
                                    letterSpacing = 1.2.sp,
                                    color = ClusterNeonOrange
                                )
                            )
                            ClusterModelBadge()
                        }

                        Box(
                            modifier = Modifier.fillMaxWidth(),
                            contentAlignment = Alignment.Center
                        ) {
                            PrimaryRpmSpeedClusterDial(
                                rpm = rpmValue,
                                speedDisplay = speedDisplay,
                                gearDisplay = gearDisplay,
                                isStartStopReady = isDemoMode || activeTrip != null || telemetry.obdSnapshot.isConnected,
                                speedUnitLabel = speedUnitLabel,
                                showGearIndicator = false,
                                modifier = Modifier.size(234.dp)
                            )
                        }

                        NeonHorizontalDivider()

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(IntrinsicSize.Min),
                            verticalAlignment = Alignment.Top
                        ) {
                            LeftVehicleStatusColumn(
                                distanceDisplay = distanceDisplay,
                                timeDisplay = timeDisplay,
                                timeBreakdownDisplay = timeBreakdownDisplay,
                                consumptionDisplay = consumptionDisplay,
                                consumptionUnit = consumptionUnit,
                                avgSpeedDisplay = avgSpeedDisplay,
                                maxSpeedDisplay = maxSpeedDisplay,
                                odometerDisplay = odometerDisplay,
                                tripmeterDisplay = tripmeterDisplay,
                                isDemoMode = isDemoMode,
                                hasActiveTrip = activeTrip != null,
                                modifier = Modifier
                                    .weight(0.55f)
                                    .padding(end = 8.dp)
                            )

                            NeonVerticalDivider(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .padding(vertical = 4.dp)
                            )

                            Column(
                                modifier = Modifier
                                    .weight(0.45f)
                                    .padding(start = 8.dp)
                                    .testTag("cluster_right_telemetry"),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                SecondaryDualArcTelemetryDial(
                                    instantConsumptionKmL = instantConsumptionValue,
                                    coolantTempC = coolantTempValue,
                                    modifier = Modifier.size(120.dp)
                                )
                                SegmentedFuelBar(
                                    litBlocks = fuelBlocksValue,
                                    progressBars = fuelProgressBarsValue,
                                    autonomyKm = autonomyKmValue,
                                    fuelLiters = fuelLitersValue
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            NeonHorizontalDivider()
            Spacer(modifier = Modifier.height(7.dp))

            // Barra Inferior (Rodapé): Temperatura Externa | Navegação / Rota Ativa | Relógio Digital
            ClusterBottomFooterBar(
                outsideTempStr = outsideTempStr,
                navStatusText = navStatusText,
                clockStr = clockStr
            )
            }
        }
    }
}

@Composable
private fun LeftVehicleStatusColumn(
    distanceDisplay: String,
    timeDisplay: String,
    timeBreakdownDisplay: String?,
    consumptionDisplay: String,
    consumptionUnit: String,
    avgSpeedDisplay: String,
    maxSpeedDisplay: String?,
    odometerDisplay: String,
    tripmeterDisplay: String,
    isDemoMode: Boolean,
    hasActiveTrip: Boolean = true,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.testTag("cluster_left_vehicle_status"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(
                text = "STATUS DO VEÍCULO",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = RajdhaniFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    letterSpacing = 1.0.sp,
                    color = Color.White
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = when {
                    isDemoMode -> "Viagem (desde a partida • demo)"
                    hasActiveTrip -> "Viagem (desde o início)"
                    else -> "Telemetria OBD livre (sem deslocamento)"
                },
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = InterFontFamily,
                    fontSize = 9.5.sp,
                    color = ClusterMutedLabel
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        // Grade 2x2: Distância, Tempo (Total + Mov/Par), Consumo médio, Velocidade média (+ Máx)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ClusterStatCell(
                label = "Distância",
                value = distanceDisplay,
                valueTag = "cluster_metric_distance",
                modifier = Modifier.weight(1f)
            )
            ClusterStatCell(
                label = "Tempo",
                value = timeDisplay,
                valueTag = "cluster_metric_time",
                secondaryCaption = timeBreakdownDisplay,
                secondaryTag = "cluster_metric_time_breakdown",
                modifier = Modifier.weight(1f)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ClusterStatCell(
                label = "Consumo ($consumptionUnit)",
                value = consumptionDisplay,
                valueTag = "cluster_metric_consumption",
                modifier = Modifier.weight(1f)
            )
            ClusterStatCell(
                label = "Velocidade média",
                value = avgSpeedDisplay,
                valueTag = "cluster_metric_avg_speed",
                secondaryCaption = maxSpeedDisplay,
                secondaryTag = "cluster_metric_max_speed",
                modifier = Modifier.weight(1f)
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(ClusterMetallicFrame.copy(alpha = 0.5f))
        )

        // Linhas horizontais em cavidade Baixo-Relevo: Odômetro e Hodômetro parcial
        AutovexInsetField(
            cutCornerSize = 4.dp,
            cornerRadius = 0.dp,
            hasAccentSeam = false,
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Odômetro",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = InterFontFamily,
                            fontSize = 10.sp,
                            color = ClusterMutedLabel
                        ),
                        maxLines = 1
                    )
                    Text(
                        text = odometerDisplay,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = OrbitronFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            color = Color.White
                        ),
                        maxLines = 1,
                        modifier = Modifier.testTag("cluster_metric_odometer")
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Hodômetro parcial",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = InterFontFamily,
                            fontSize = 10.sp,
                            color = ClusterMutedLabel
                        ),
                        maxLines = 1
                    )
                    Text(
                        text = tripmeterDisplay,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = OrbitronFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            color = ClusterNeonOrange
                        ),
                        maxLines = 1,
                        modifier = Modifier.testTag("cluster_metric_tripmeter")
                    )
                }
            }
        }
    }
}

@Composable
private fun ClusterStatCell(
    label: String,
    value: String,
    valueTag: String,
    secondaryCaption: String? = null,
    secondaryTag: String? = null,
    modifier: Modifier = Modifier
) {
    AutovexInsetField(
        modifier = modifier,
        cutCornerSize = 4.dp,
        cornerRadius = 0.dp,
        hasAccentSeam = false,
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = InterFontFamily,
                    fontSize = 9.5.sp,
                    color = ClusterMutedLabel
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontFamily = OrbitronFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.5.sp,
                    color = Color.White
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.testTag(valueTag)
            )
            if (secondaryCaption != null) {
                Text(
                    text = secondaryCaption,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = InterFontFamily,
                        fontSize = 8.8.sp,
                        lineHeight = 10.sp,
                        color = ClusterNeonOrange.copy(alpha = 0.92f)
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = if (secondaryTag != null) Modifier.testTag(secondaryTag) else Modifier
                )
            }
        }
    }
}

@Composable
private fun RightTelemetryColumn(
    instantConsumptionKmL: Double?,
    coolantTempC: Int?,
    fuelBlocks: Int?,
    fuelProgressBars: Double?,
    fuelLiters: Double?,
    autonomyKm: Double?,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.testTag("cluster_right_telemetry"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.CenterEnd
        ) {
            ClusterModelBadge()
        }

        SecondaryDualArcTelemetryDial(
            instantConsumptionKmL = instantConsumptionKmL,
            coolantTempC = coolantTempC,
            modifier = Modifier.size(120.dp)
        )

        SegmentedFuelBar(
            litBlocks = fuelBlocks,
            progressBars = fuelProgressBars,
            autonomyKm = autonomyKm,
            fuelLiters = fuelLiters
        )
    }
}

@Composable
private fun ClusterModelBadge(modifier: Modifier = Modifier) {
    Text(
        text = buildAnnotatedString {
            withStyle(
                SpanStyle(
                    color = Color.White,
                    fontWeight = FontWeight.ExtraBold,
                    fontStyle = FontStyle.Italic
                )
            ) {
                append("720")
            }
            withStyle(
                SpanStyle(
                    color = ClusterRedline,
                    fontWeight = FontWeight.Black,
                    fontStyle = FontStyle.Italic
                )
            ) {
                append("RD")
            }
        },
        fontFamily = OrbitronFontFamily,
        fontSize = 14.sp,
        letterSpacing = 1.sp,
        modifier = modifier.testTag("cluster_model_badge")
    )
}

@Composable
private fun ClusterBottomFooterBar(
    outsideTempStr: String,
    navStatusText: String,
    clockStr: String,
    modifier: Modifier = Modifier
) {
    AutovexInsetField(
        modifier = modifier.fillMaxWidth(),
        cutCornerSize = 5.dp,
        cornerRadius = 0.dp,
        hasAccentSeam = false,
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
        testTag = "cluster_bottom_footer"
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Thermostat,
                    contentDescription = "Temperatura externa",
                    tint = ClusterNeonOrange,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = outsideTempStr,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = OrbitronFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        lineHeight = 12.sp,
                        color = Color.White
                    ),
                    maxLines = 1,
                    modifier = Modifier.testTag("cluster_outside_temp")
                )
            }

            Row(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 10.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Filled.Navigation,
                    contentDescription = "Rota ativa",
                    tint = ClusterNeonOrange,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                    text = navStatusText,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = InterFontFamily,
                        fontSize = 10.5.sp,
                        lineHeight = 12.sp,
                        color = Color.White
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.testTag("cluster_navigation_status")
                )
            }

            Text(
                text = clockStr,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = OrbitronFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.5.sp,
                    lineHeight = 12.sp,
                    color = ClusterNeonOrange
                ),
                maxLines = 1,
                modifier = Modifier.testTag("cluster_digital_clock")
            )
        }
    }
}

@Composable
private fun NeonVerticalDivider(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .width(1.2.dp)
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color.Transparent,
                        ClusterNeonOrange.copy(alpha = 0.72f),
                        ClusterAmber.copy(alpha = 0.82f),
                        ClusterNeonOrange.copy(alpha = 0.72f),
                        Color.Transparent
                    )
                )
            )
    )
}

@Composable
private fun NeonHorizontalDivider(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(
                Brush.horizontalGradient(
                    colors = listOf(
                        Color.Transparent,
                        ClusterNeonOrange.copy(alpha = 0.72f),
                        ClusterAmber.copy(alpha = 0.85f),
                        ClusterNeonOrange.copy(alpha = 0.72f),
                        Color.Transparent
                    )
                )
            )
    )
}
