package com.example.features.trips

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.BluetoothConnected
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.Notes
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.util.Formatters
import com.example.ui.components.AutovexGlassActionButton
import com.example.ui.components.AutovexInsetField
import com.example.ui.components.AutovexMetallicPanel
import com.example.ui.components.opticalLiquidGlassChip
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.LiquidCyan
import com.example.ui.theme.OrbitronFontFamily
import com.example.ui.theme.RajdhaniFontFamily
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusGreen
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun TripPerformanceSummaryScreen(
    summary: CompletedTripPerformanceSummary?,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onClose)

    val backgroundBrush = Brush.verticalGradient(
        colors = listOf(
            Color(0xFF0A0C10),
            ObsidianBlack,
            Color(0xFF07090C)
        )
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(backgroundBrush)
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("screen_trip_performance_summary")
    ) {
        // Barra superior
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            IconButton(
                onClick = onClose,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("btn_trip_summary_back")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Voltar",
                    tint = TextPrimary
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "RESUMO DO DESLOCAMENTO",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = RajdhaniFontFamily,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.2.sp,
                        color = TextPrimary
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Relatório completo de Trip Performance",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = InterFontFamily,
                        color = TextSecondary
                    ),
                    maxLines = 1
                )
            }
            Icon(
                imageVector = Icons.Filled.CheckCircle,
                contentDescription = "Deslocamento concluído",
                tint = StatusGreen,
                modifier = Modifier
                    .padding(end = 6.dp)
                    .size(24.dp)
            )
        }

        if (summary == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(20.dp),
                contentAlignment = Alignment.Center
            ) {
                AutovexMetallicPanel(hasOrangeBottomGlow = false) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Nenhum resumo de viagem disponível.",
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontFamily = InterFontFamily,
                                color = TextSecondary
                            )
                        )
                        AutovexGlassActionButton(
                            text = "VOLTAR PARA VIAGENS",
                            onClick = onClose,
                            accentColor = ClusterNeonOrange,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
            return
        }

        val isWork = summary.purpose.equals("TRABALHO", ignoreCase = true)
        val purposeLabel = if (isWork) "PROFISSIONAL (WORK)" else "PESSOAL (SEM REEMBOLSO)"
        val purposeColor = if (isWork) ElectricBlue else StatusGreen
        val dateStr = SimpleDateFormat("dd/MM/yyyy", Locale("pt", "BR")).format(Date(summary.startTimestamp))
        val startClock = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(summary.startTimestamp))
        val endClock = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(summary.endTimestamp))

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .testTag("trip_summary_scroll"),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. Cartão Principal da Rota e Dados Gerais
            item {
                AutovexMetallicPanel(
                    hasOrangeBottomGlow = true,
                    hasRivets = true,
                    cutCornerSize = 12.dp,
                    testTag = "card_trip_summary_hero"
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Flag,
                                    contentDescription = "Viagem finalizada",
                                    tint = StatusGreen,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "VIAGEM FINALIZADA • $dateStr",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = RajdhaniFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 0.8.sp,
                                        color = StatusGreen
                                    )
                                )
                            }
                            Text(
                                text = purposeLabel,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = RajdhaniFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp,
                                    color = purposeColor
                                ),
                                modifier = Modifier.testTag("summary_trip_purpose")
                            )
                        }

                        AutovexInsetField(
                            cutCornerSize = 6.dp,
                            cornerRadius = 0.dp,
                            hasAccentSeam = false,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = "${summary.origin} ➔ ${summary.destination}",
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontFamily = InterFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        color = TextPrimary
                                    ),
                                    modifier = Modifier.testTag("summary_trip_route")
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "$startClock → $endClock • ${summary.vehicleDisplayName}",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = InterFontFamily,
                                            color = TextSecondary
                                        ),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }

                        // Badges de telemetria capturada
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SourceBadgeChip(
                                icon = Icons.Filled.DirectionsCar,
                                label = "${Formatters.formatNumber(summary.startOdometerKm, 0)} ➔ ${Formatters.formatNumber(summary.endOdometerKm, 0)} km",
                                tint = ClusterNeonOrange,
                                modifier = Modifier.weight(1f)
                            )
                            if (summary.usedObdTelemetry) {
                                SourceBadgeChip(
                                    icon = Icons.Filled.BluetoothConnected,
                                    label = "OBD ELM327",
                                    tint = StatusGreen
                                )
                            }
                            if (summary.usedGpsTelemetry) {
                                SourceBadgeChip(
                                    icon = Icons.Filled.GpsFixed,
                                    label = "GPS",
                                    tint = LiquidCyan
                                )
                            }
                        }
                    }
                }
            }

            // 2. Grade de Indicadores Consolidados
            item {
                AutovexMetallicPanel(
                    hasOrangeBottomGlow = false,
                    cutCornerSize = 10.dp,
                    testTag = "card_trip_summary_kpis"
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "RESUMO DOS INDICADORES",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = RajdhaniFontFamily,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.8.sp,
                                color = TextPrimary
                            )
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            PerformanceKpiTile(
                                label = "DISTÂNCIA (ODO)",
                                value = "${Formatters.formatNumber(summary.odometerDistanceKm, 1)} km",
                                accent = ClusterNeonOrange,
                                valueTag = "summary_kpi_distance",
                                modifier = Modifier.weight(1f)
                            )
                            PerformanceKpiTile(
                                label = "TEMPO TOTAL",
                                value = TripPerformanceTelemetryBuilder.formatCompactDurationPtBr(summary.totalDurationMs),
                                accent = TextPrimary,
                                valueTag = "summary_kpi_duration",
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            PerformanceKpiTile(
                                label = "VEL. MÉDIA",
                                value = summary.avgSpeedKmh?.let { "${Formatters.formatNumber(it, 1)} km/h" } ?: "--",
                                accent = LiquidCyan,
                                valueTag = "summary_kpi_avg_speed",
                                modifier = Modifier.weight(1f)
                            )
                            PerformanceKpiTile(
                                label = "VEL. MÁXIMA",
                                value = summary.maxSpeedKmh?.let { "${Formatters.formatNumber(it, 0)} km/h" } ?: "--",
                                accent = ElectricBlue,
                                valueTag = "summary_kpi_max_speed",
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            PerformanceKpiTile(
                                label = "CONSUMO MÉDIO",
                                value = (summary.avgInstantConsumptionKmL ?: summary.avgConsumptionKmL)
                                    ?.let { "${Formatters.formatNumber(it, 1)} km/L" } ?: "--",
                                accent = StatusGreen,
                                modifier = Modifier.weight(1f)
                            )
                            PerformanceKpiTile(
                                label = "CARGA MÉD. MOTOR",
                                value = summary.avgEngineLoadPct?.let { "${it.toInt()}%" } ?: "--",
                                accent = StatusAmber,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        if (summary.estimatedTotalFuelLiters != null ||
                            summary.idleTimeMs != null ||
                            summary.autonomyStartKm != null ||
                            summary.autonomyEndKm != null
                        ) {
                            AutovexMetallicPanel(
                                hasOrangeBottomGlow = false,
                                cutCornerSize = 7.dp,
                                testTag = "card_trip_summary_fuel"
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxWidth().padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(7.dp)
                                ) {
                                    Text(
                                        text = "COMBUSTÍVEL DA VIAGEM • ESTIMATIVA",
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontFamily = RajdhaniFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            color = TextPrimary
                                        )
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        TripFuelSummaryMetric(
                                            label = "TOTAL ESTIMADO",
                                            value = summary.estimatedTotalFuelLiters?.let {
                                                "${Formatters.formatNumber(it, 2)} L"
                                            } ?: "--",
                                            modifier = Modifier.weight(1f),
                                            accent = StatusGreen
                                        )
                                        TripFuelSummaryMetric(
                                            label = "MARCHA LENTA",
                                            value = summary.idleTimeMs?.let {
                                                TripPerformanceTelemetryBuilder.formatCompactDurationPtBr(it)
                                            } ?: "--",
                                            modifier = Modifier.weight(1f),
                                            accent = ElectricBlue
                                        )
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        TripFuelSummaryMetric(
                                            label = "GASTO PARADO",
                                            value = summary.estimatedIdleFuelLiters?.let {
                                                "${Formatters.formatNumber(it, 2)} L"
                                            } ?: "--",
                                            modifier = Modifier.weight(1f),
                                            accent = StatusAmber
                                        )
                                        TripFuelSummaryMetric(
                                            label = "EM MOVIMENTO",
                                            value = summary.estimatedDrivingFuelLiters?.let {
                                                "${Formatters.formatNumber(it, 2)} L"
                                            } ?: "--",
                                            modifier = Modifier.weight(1f),
                                            accent = LiquidCyan
                                        )
                                    }
                                    Text(
                                        text = "Autonomia: ${summary.autonomyStartKm?.let { "${Formatters.formatNumber(it, 0)} km" } ?: "--"} → ${summary.autonomyEndKm?.let { "${Formatters.formatNumber(it, 0)} km" } ?: "--"}",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = InterFontFamily,
                                            color = TextSecondary
                                        )
                                    )
                                    Text(
                                        text = when (summary.fuelEstimateMethod) {
                                            "HISTORICAL_CYCLE_PLUS_RPM_IDLE_MODEL" -> "Cálculo pela média histórica dos ciclos completos, com correção de RPM e marcha lenta."
                                            "HISTORICAL_CYCLE" -> "Cálculo estimado pela média histórica dos ciclos completos."
                                            "RPM_IDLE_MODEL_ONLY" -> "Somente a parcela estimada de marcha lenta por RPM."
                                            else -> "Dados insuficientes para estimar o combustível total."
                                        },
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = InterFontFamily,
                                            color = TextSecondary
                                        )
                                    )
                                }
                            }
                        }

                        if (summary.gpsDistanceKm != null) {
                            AutovexInsetField(
                                cutCornerSize = 5.dp,
                                cornerRadius = 0.dp,
                                hasAccentSeam = false,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 7.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Distância registrada via GPS",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = InterFontFamily,
                                            color = TextSecondary
                                        )
                                    )
                                    Text(
                                        text = "${Formatters.formatNumber(summary.gpsDistanceKm, 2)} km",
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontFamily = OrbitronFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            color = LiquidCyan
                                        )
                                    )
                                }
                            }
                        }

                        if (summary.estimatedReimbursement != null) {
                            AutovexInsetField(
                                cutCornerSize = 5.dp,
                                cornerRadius = 0.dp,
                                hasAccentSeam = false,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.MonetizationOn,
                                            contentDescription = "Reembolso estimado",
                                            tint = StatusGreen,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = "Reembolso (${Formatters.formatCurrency(summary.ratePerKm)}/km)",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontFamily = InterFontFamily,
                                                color = TextPrimary
                                            )
                                        )
                                    }
                                    Text(
                                        text = Formatters.formatCurrency(summary.estimatedReimbursement),
                                        style = MaterialTheme.typography.titleSmall.copy(
                                            fontFamily = OrbitronFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            color = StatusGreen
                                        ),
                                        modifier = Modifier.testTag("summary_kpi_reimbursement")
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Custos estimados do deslocamento e comparação com o histórico da mesma rota.
            item {
                TripCostSummaryCard(cost = summary.tripCost)
            }

            // 3. Consumo médio efetivo calculado e comparado com viagens equivalentes.
            item {
                TripFuelEfficiencyHistoryCard(summary = summary)
            }

            // 4. Índice de Trip Performance da Viagem
            item {
                TripPerformanceScoreCard(
                    scoreBreakdown = summary.scoreBreakdown,
                    generalOverview = null,
                    isDemoMode = false
                )
            }

            // 4. Tempo de Viagem vs Tempo Parado
            item {
                TravelVsStoppedChartCard(
                    totalDurationMs = summary.totalDurationMs,
                    movingTimeMs = summary.movingTimeMs,
                    stoppedTimeMs = summary.stoppedTimeMs
                )
            }

            // 5. Velocidade Média & Velocidade Máxima
            item {
                SpeedPerformanceChartCard(
                    samples = summary.samples,
                    avgSpeedKmh = summary.avgSpeedKmh,
                    maxSpeedKmh = summary.maxSpeedKmh,
                    currentSpeedKmh = null
                )
            }

            // 6. Mudanças de Carga do Motor
            item {
                EngineLoadChartCard(
                    samples = summary.samples,
                    avgLoadPct = summary.avgEngineLoadPct,
                    maxLoadPct = summary.maxEngineLoadPct,
                    loadChangesCount = summary.engineLoadChangesCount,
                    distribution = summary.engineLoadDistribution
                )
            }

            // 7. RPM, Consumo Instantâneo e Perfil Térmico (quando houve amostras OBD)
            if (summary.usedObdTelemetry) {
                item {
                    RpmAndEfficiencyChartsCard(
                        samples = summary.samples,
                        avgRpm = summary.avgRpm,
                        maxRpm = summary.maxRpm,
                        rpmDistribution = summary.rpmDistribution,
                        avgInstantKmL = summary.avgInstantConsumptionKmL,
                        bestInstantKmL = summary.samples.mapNotNull { it.instantConsumptionKmL }.maxOrNull(),
                        avgCoolantTempC = summary.avgCoolantTempC,
                        maxCoolantTempC = summary.maxCoolantTempC
                    )
                }
            }

            // 8. Observações
            if (summary.notes.isNotBlank()) {
                item {
                    AutovexMetallicPanel(
                        hasOrangeBottomGlow = false,
                        cutCornerSize = 10.dp
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Notes,
                                    contentDescription = "Observações",
                                    tint = ClusterNeonOrange,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "OBSERVAÇÕES DO DESLOCAMENTO",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontFamily = RajdhaniFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        color = TextPrimary
                                    )
                                )
                            }
                            Text(
                                text = summary.notes,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontFamily = InterFontFamily,
                                    color = TextSecondary
                                )
                            )
                        }
                    }
                }
            }

            // 9. Botão Concluir
            item {
                Spacer(modifier = Modifier.height(4.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .opticalLiquidGlassChip(
                            isSelected = true,
                            accentColor = ClusterNeonOrange,
                            cornerRadius = 12.dp
                        )
                        .clickable(onClick = onClose)
                        .testTag("btn_trip_summary_done"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "CONCLUIR E VOLTAR",
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontFamily = RajdhaniFontFamily,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.2.sp,
                            color = TextPrimary
                        )
                    )
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}


@Composable
private fun TripFuelEfficiencyHistoryCard(summary: CompletedTripPerformanceSummary) {
    val allHistory = summary.fuelEfficiencyHistory
    val periodState = remember { mutableStateOf("10") }
    val fuelFilterState = remember { mutableStateOf(summary.fuelTypeAtStart ?: "TODOS") }
    val purposeFilterState = remember { mutableStateOf(summary.purpose) }
    val selectedIdsState = remember { mutableStateOf(emptySet<Long>()) }
    val periodHistory = when (periodState.value) {
        "5" -> allHistory.takeLast(5)
        "10" -> allHistory.takeLast(10)
        else -> allHistory
    }
    val history = periodHistory.filter { point ->
        (fuelFilterState.value == "TODOS" || point.fuelType.equals(fuelFilterState.value, ignoreCase = true)) &&
            point.purpose.equals(purposeFilterState.value, ignoreCase = true)
    }
    val fuelOptions = listOf("TODOS") + allHistory.map { it.fuelType }.distinct()
    val purposeOptions = listOf("PESSOAL", "TRABALHO")
    val selected = history.filter { it.tripId in selectedIdsState.value }
    val previousAverage = history.filterNot { it.isCurrentTrip }
        .map { it.averageKmL }.takeIf { it.isNotEmpty() }?.average()
    val currentAverage = history.firstOrNull { it.isCurrentTrip }?.averageKmL
    val delta = if (currentAverage != null && previousAverage != null && previousAverage > 0.0) {
        (currentAverage / previousAverage - 1.0) * 100.0
    } else null
    AutovexMetallicPanel(
        hasOrangeBottomGlow = true,
        cutCornerSize = 10.dp,
        testTag = "card_trip_fuel_efficiency_history"
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Text(
                text = "CONSUMO MÉDIO POR DESLOCAMENTO",
                style = MaterialTheme.typography.titleSmall.copy(
                    fontFamily = RajdhaniFontFamily,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp,
                    color = TextPrimary
                )
            )
            Text(
                text = "COMPARAÇÃO • " +
                    (summary.fuelTypeAtStart?.uppercase(Locale("pt", "BR")) ?: "COMBUSTÍVEL") +
                    " • " + if (summary.purpose.equals("TRABALHO", ignoreCase = true)) "WORK" else "PESSOAL",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = InterFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    color = TextSecondary
                )
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "MÉDIA DESTA VIAGEM",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = RajdhaniFontFamily,
                            fontWeight = FontWeight.Bold,
                            color = TextSecondary
                        )
                    )
                    Text(
                        text = summary.tripAverageConsumptionKmL?.let {
                            "${Formatters.formatNumber(it, 2)} km/L"
                        } ?: "SEM DADOS",
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontFamily = OrbitronFontFamily,
                            fontWeight = FontWeight.Bold,
                            color = summary.tripAverageConsumptionKmL?.let { ClusterNeonOrange } ?: TextMuted
                        ),
                        maxLines = 1
                    )
                }
                SourceBadgeChip(
                    icon = Icons.Filled.DirectionsCar,
                    label = if (summary.fuelEstimateMethod.orEmpty().contains("OBD", ignoreCase = true)) {
                        "OBD + ESTIMATIVA"
                    } else {
                        "ESTIMADO"
                    },
                    tint = if (summary.fuelEstimateMethod.orEmpty().contains("OBD", ignoreCase = true)) {
                        LiquidCyan
                    } else {
                        StatusAmber
                    }
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                listOf("5", "10", "TODAS").forEach { option ->
                    Text(
                        text = option,
                        modifier = Modifier
                            .clickable { periodState.value = if (option == "TODAS") "all" else option }
                            .background(
                                if ((periodState.value == "all" && option == "TODAS") || periodState.value == option) Color(0xFF71300F) else Color(0xFF111923),
                                RoundedCornerShape(5.dp)
                            )
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = RajdhaniFontFamily,
                            fontWeight = FontWeight.Bold,
                            color = if ((periodState.value == "all" && option == "TODAS") || periodState.value == option) Color(0xFFFFC078) else TextSecondary
                        )
                    )
                }
            }
            Text(
                text = "COMBUSTÍVEL",
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = RajdhaniFontFamily, fontWeight = FontWeight.Bold, color = TextSecondary)
            )
            Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                fuelOptions.forEach { option ->
                    Text(
                        text = option.uppercase(Locale("pt", "BR")),
                        modifier = Modifier
                            .clickable { fuelFilterState.value = option }
                            .background(if (fuelFilterState.value == option) Color(0xFF71300F) else Color(0xFF111923), RoundedCornerShape(5.dp))
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = RajdhaniFontFamily, fontWeight = FontWeight.Bold, color = if (fuelFilterState.value == option) Color(0xFFFFC078) else TextSecondary)
                    )
                }
            }
            Text(
                text = "MODALIDADE",
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = RajdhaniFontFamily, fontWeight = FontWeight.Bold, color = TextSecondary)
            )
            Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                purposeOptions.forEach { option ->
                    Text(
                        text = option,
                        modifier = Modifier
                            .clickable { purposeFilterState.value = option }
                            .background(if (purposeFilterState.value.equals(option, true)) Color(0xFF71300F) else Color(0xFF111923), RoundedCornerShape(5.dp))
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = RajdhaniFontFamily, fontWeight = FontWeight.Bold, color = if (purposeFilterState.value.equals(option, true)) Color(0xFFFFC078) else TextSecondary)
                    )
                }
            }
            Text(
                text = "TOQUE NAS BARRAS PARA SELECIONAR ATÉ DUAS VIAGENS",
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = RajdhaniFontFamily, fontWeight = FontWeight.Bold, color = TextSecondary)
            )
            if (history.isEmpty()) {
                Text(
                    text = "Ainda não há dados válidos para comparar. O gráfico será preenchido quando houver viagens concluídas com distância e combustível registrados.",
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = InterFontFamily,
                        color = TextSecondary
                    )
                )
            } else {
                val maxKmL = history.maxOf { it.averageKmL }.coerceAtLeast(0.1)
                history.forEachIndexed { index, point ->
                    val targetFraction = (point.averageKmL / maxKmL).toFloat().coerceIn(0f, 1f)
                    val animatedFraction by animateFloatAsState(
                        targetValue = targetFraction,
                        animationSpec = tween(
                            durationMillis = 720,
                            delayMillis = index * 55,
                            easing = FastOutSlowInEasing
                        ),
                        label = "fuel_efficiency_bar_${point.tripId}"
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                selectedIdsState.value = when {
                                    point.tripId in selectedIdsState.value -> selectedIdsState.value - point.tripId
                                    selectedIdsState.value.size < 2 -> selectedIdsState.value + point.tripId
                                    else -> setOf(selectedIdsState.value.last(), point.tripId)
                                }
                            }
                            .background(if (point.tripId in selectedIdsState.value) Color(0x332A9DB5) else Color.Transparent, RoundedCornerShape(5.dp))
                            .padding(if (point.tripId in selectedIdsState.value) 5.dp else 0.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = (if (point.isCurrentTrip) "ATUAL • " else "") + point.label +
                                    "  |  " + point.routeSubtitle,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = InterFontFamily,
                                    fontWeight = if (point.isCurrentTrip) FontWeight.Bold else FontWeight.Medium,
                                    color = if (point.isCurrentTrip) TextPrimary else TextSecondary
                                ),
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = Formatters.formatNumber(point.averageKmL, 2) + " km/L",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontFamily = OrbitronFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    color = if (point.isCurrentTrip) ClusterNeonOrange else LiquidCyan
                                ),
                                maxLines = 1
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(14.dp)
                                .background(
                                    brush = Brush.verticalGradient(
                                        listOf(Color(0xFF05080D), Color(0xFF18212C), Color(0xFF080C12))
                                    ),
                                    shape = RoundedCornerShape(4.dp)
                                )
                                .padding(1.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(animatedFraction)
                                    .height(12.dp)
                                    .background(
                                        brush = Brush.horizontalGradient(
                                            listOf(
                                                Color(0xFF71300F),
                                                if (point.isCurrentTrip) ClusterNeonOrange else Color(0xFF168DAA),
                                                if (point.isCurrentTrip) Color(0xFFFFC078) else Color(0xFF8AE8F4)
                                            )
                                        ),
                                        shape = RoundedCornerShape(3.dp)
                                    )
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(animatedFraction)
                                    .height(2.dp)
                                    .background(
                                        Color.White.copy(alpha = if (point.isCurrentTrip) 0.82f else 0.58f),
                                        shape = RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp)
                                    )
                            )
                        }
                        Text(
                            text = "${Formatters.formatNumber(point.distanceKm, 1)} km • ${Formatters.formatNumber(point.fuelLiters, 2)} L • " +
                                if (point.estimateMethod.contains("OBD", ignoreCase = true)) "OBD + complemento estimado" else "estimativa por histórico",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = InterFontFamily,
                                color = TextMuted
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                AutovexInsetField(
                    cutCornerSize = 5.dp,
                    cornerRadius = 0.dp,
                    hasAccentSeam = true,
                    contentPadding = PaddingValues(10.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text(
                            text = "ANÁLISE AUTOMÁTICA",
                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = RajdhaniFontFamily, fontWeight = FontWeight.Bold, color = ClusterNeonOrange)
                        )
                        val analysisText = when {
                            currentAverage == null -> "Esta viagem não possui litros válidos para calcular o consumo."
                            previousAverage == null -> "Ainda não há viagens anteriores comparáveis para formar uma referência."
                            delta != null && delta >= 5.0 -> "Eficiência " + Formatters.formatNumber(delta, 1) + "% melhor que a média das viagens anteriores."
                            delta != null && delta <= -5.0 -> "Eficiência " + Formatters.formatNumber(kotlin.math.abs(delta), 1) + "% abaixo da média anterior. Vale acompanhar as próximas viagens."
                            else -> "Consumo próximo da média histórica, com variação inferior a 5%."
                        }
                        Text(text = analysisText, style = MaterialTheme.typography.bodySmall.copy(fontFamily = InterFontFamily, color = TextPrimary))
                        if (previousAverage != null) {
                            Text(
                                text = "REFERÊNCIA: " + Formatters.formatNumber(previousAverage, 2) + " km/L",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = OrbitronFontFamily, color = LiquidCyan)
                            )
                        }
                        val best = history.maxByOrNull { it.averageKmL }
                        val worst = history.minByOrNull { it.averageKmL }
                        if (best != null && worst != null) {
                            Text(
                                text = "MELHOR: " + best.label + " • " + Formatters.formatNumber(best.averageKmL, 2) +
                                    " km/L   |   PIOR: " + worst.label + " • " + Formatters.formatNumber(worst.averageKmL, 2) + " km/L",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = InterFontFamily, color = TextSecondary)
                            )
                        }
                    }
                }
                if (selected.isNotEmpty()) {
                    AutovexInsetField(cutCornerSize = 5.dp, cornerRadius = 0.dp, hasAccentSeam = true, contentPadding = PaddingValues(10.dp)) {
                        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Text(
                                text = if (selected.size == 2) "COMPARAÇÃO LADO A LADO" else "VIAGEM SELECIONADA",
                                style = MaterialTheme.typography.labelMedium.copy(fontFamily = RajdhaniFontFamily, fontWeight = FontWeight.Bold, color = ClusterNeonOrange)
                            )
                            selected.forEach { point ->
                                Text(text = point.label + " • " + point.routeSubtitle, style = MaterialTheme.typography.labelSmall.copy(fontFamily = InterFontFamily, color = TextSecondary))
                                Text(
                                    text = Formatters.formatNumber(point.averageKmL, 2) + " km/L • " +
                                        Formatters.formatNumber(point.distanceKm, 1) + " km • " + Formatters.formatNumber(point.fuelLiters, 2) + " L",
                                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = OrbitronFontFamily, color = TextPrimary)
                                )
                            }
                            if (selected.size == 2) {
                                val difference = selected[0].averageKmL - selected[1].averageKmL
                                Text(
                                    text = "DIFERENÇA: " + (if (difference >= 0) "+" else "") + Formatters.formatNumber(difference, 2) + " km/L",
                                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = OrbitronFontFamily, fontWeight = FontWeight.Bold, color = if (difference >= 0) StatusGreen else StatusAmber)
                                )
                            }
                            Text(
                                text = "LIMPAR SELEÇÃO",
                                modifier = Modifier.clickable { selectedIdsState.value = emptySet() }.padding(vertical = 4.dp),
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = RajdhaniFontFamily, fontWeight = FontWeight.Bold, color = LiquidCyan)
                            )
                        }
                    }
                }
                Text(
                    text = "Barras metálicas animadas • quanto maior o km/L, melhor a eficiência. Viagens sem dados válidos não entram no comparativo.",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = InterFontFamily,
                        color = TextSecondary
                    )
                )
            }
        }
    }
}


@Composable
private fun TripCostSummaryCard(cost: TripCostBreakdown?) {
    AutovexMetallicPanel(
        hasOrangeBottomGlow = true,
        cutCornerSize = 10.dp,
        testTag = "card_trip_cost_summary"
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Text(
                text = "CUSTO REAL ESTIMADO DO DESLOCAMENTO",
                style = MaterialTheme.typography.titleSmall.copy(
                    fontFamily = RajdhaniFontFamily,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp,
                    color = TextPrimary
                )
            )
            if (cost == null) {
                Text(
                    text = "Dados de custo ainda não disponíveis.",
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = InterFontFamily, color = TextSecondary)
                )
            } else {
                CostSummaryRow(
                    label = "Combustível (" + String.format(Locale("pt", "BR"), "%.2f", cost.fuelLiters) + " L)",
                    value = cost.fuelCost?.let { Formatters.formatCurrency(it) } ?: "Preço não disponível",
                    accent = LiquidCyan
                )
                if (cost.idleTimeMs != null || cost.idleFuelLiters != null) {
                    val idleMinutes = (cost.idleTimeMs ?: 0L) / 60_000L
                    val idleLitersLabel = cost.idleFuelLiters?.let {
                        " • " + String.format(Locale("pt", "BR"), "%.2f", it) + " L"
                    } ?: ""
                    CostSummaryRow(
                        label = "Marcha lenta • " + idleMinutes + " min" + idleLitersLabel,
                        value = cost.idleFuelCost?.let { Formatters.formatCurrency(it) } ?: "Sem estimativa",
                        accent = StatusAmber
                    )
                }
                CostSummaryRow(
                    label = "Pedágios vinculados",
                    value = Formatters.formatCurrency(cost.tollCost),
                    accent = TextPrimary
                )
                Spacer(modifier = Modifier.height(2.dp))
                CostSummaryRow(
                    label = "CUSTO TOTAL",
                    value = cost.totalCost?.let { Formatters.formatCurrency(it) } ?: "Estimativa incompleta",
                    accent = ClusterNeonOrange,
                    emphasize = true
                )
                CostSummaryRow(
                    label = "Custo por quilômetro",
                    value = cost.costPerKm?.let { Formatters.formatCurrency(it) + "/km" } ?: "Indisponível",
                    accent = LiquidCyan,
                    emphasize = true
                )
                if (cost.similarTripsCount > 0 && cost.averageSimilarCostPerKm != null) {
                    CostSummaryRow(
                        label = "Média de " + cost.similarTripsCount + " viagem(ns) iguais",
                        value = Formatters.formatCurrency(cost.averageSimilarCostPerKm) + "/km",
                        accent = TextSecondary
                    )
                    cost.savingsVsSimilarRoutes?.let { savings ->
                        CostSummaryRow(
                            label = if (savings >= 0.0) "Economia vs. histórico" else "Custo acima do histórico",
                            value = Formatters.formatCurrency(kotlin.math.abs(savings)),
                            accent = if (savings >= 0.0) StatusGreen else StatusAmber,
                            emphasize = true
                        )
                    }
                } else {
                    Text(
                        text = "A comparação inteligente aparecerá após existir histórico concluído da mesma rota e modalidade.",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = InterFontFamily, color = TextSecondary)
                    )
                }
                if (cost.oppositePurposeTripsCount > 0 && cost.averageOppositePurposeCostPerKm != null) {
                    val otherPurpose = if (cost.oppositePurposeTripsCount == 1) "outra modalidade" else "outras modalidades"
                    CostSummaryRow(
                        label = "Comparação PESSOAL/WORK • " + cost.oppositePurposeTripsCount + " " + otherPurpose,
                        value = Formatters.formatCurrency(cost.averageOppositePurposeCostPerKm) + "/km",
                        accent = ElectricBlue
                    )
                }
                if (!cost.isFuelCostComplete) {
                    Text(
                        text = "O custo total é parcial: não havia preço de combustível compatível registrado antes do encerramento.",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = InterFontFamily, color = StatusAmber)
                    )
                }
            }
        }
    }
}

@Composable
private fun CostSummaryRow(
    label: String,
    value: String,
    accent: Color,
    emphasize: Boolean = false
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = InterFontFamily,
                fontWeight = if (emphasize) FontWeight.Bold else FontWeight.Normal,
                color = if (emphasize) TextPrimary else TextSecondary
            ),
            modifier = Modifier.weight(1f)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium.copy(
                fontFamily = OrbitronFontFamily,
                fontWeight = FontWeight.Bold,
                color = accent
            ),
            maxLines = 1
        )
    }
}

@Composable
private fun SourceBadgeChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: Color,
    modifier: Modifier = Modifier
) {
    AutovexInsetField(
        cutCornerSize = 5.dp,
        cornerRadius = 0.dp,
        hasAccentSeam = false,
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
        modifier = modifier
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = tint,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = RajdhaniFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.sp,
                    color = tint
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}


@Composable
private fun TripFuelSummaryMetric(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    accent: Color
) {
    AutovexInsetField(
        cutCornerSize = 5.dp,
        cornerRadius = 0.dp,
        hasAccentSeam = false,
        contentPadding = PaddingValues(horizontal = 9.dp, vertical = 7.dp),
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
                style = MaterialTheme.typography.titleSmall.copy(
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
