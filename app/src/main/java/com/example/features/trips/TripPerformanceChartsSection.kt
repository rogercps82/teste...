package com.example.features.trips

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.ElectricBolt
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.Route
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.util.Formatters
import com.example.ui.charts.AutovexCinematicDonutChart
import com.example.ui.charts.AutovexCinematicHorizontalBar
import com.example.ui.charts.AutovexCinematicLineChart
import com.example.ui.charts.AutovexCinematicVerticalBarChart
import com.example.ui.charts.CinematicDonutSegment
import com.example.ui.charts.CinematicPoint
import com.example.ui.charts.CrystalGaugeStyle
import com.example.ui.charts.CrystalRadialGauge
import com.example.ui.components.AutovexInsetField
import com.example.ui.components.AutovexMetallicPanel
import com.example.ui.components.opticalLiquidGlassChip
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.LiquidCyan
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

enum class PerformanceChartCategory(val label: String, val testTag: String) {
    ALL("TODOS", "chip_perf_chart_all"),
    GENERAL("GERAL", "chip_perf_chart_general"),
    SPEED("VELOCIDADE", "chip_perf_chart_speed"),
    ENGINE_LOAD("CARGA MOTOR", "chip_perf_chart_load"),
    TIME("TEMPO", "chip_perf_chart_time"),
    ENGINE_EFFICIENCY("RPM & CONSUMO", "chip_perf_chart_efficiency")
}

@Composable
fun TripPerformanceChartsSuite(
    telemetry: TripPerformanceLiveTelemetry,
    sessionAnalytics: TripPerformanceSessionAnalytics,
    generalOverview: GeneralTripPerformanceOverview,
    isDemoMode: Boolean,
    demoState: TripPerformanceDemoState,
    nowMillis: Long,
    modifier: Modifier = Modifier
) {
    var selectedCategory by remember { mutableStateOf(PerformanceChartCategory.ALL) }

    val effectiveSession = remember(isDemoMode, demoState, sessionAnalytics) {
        if (isDemoMode) {
            TripPerformanceAnalyticsEngine.buildDemoSessionAnalytics(demoState)
        } else {
            sessionAnalytics
        }
    }

    val totalElapsedMs = remember(isDemoMode, demoState, telemetry, nowMillis, effectiveSession) {
        if (isDemoMode) {
            (demoState.demoTimeHours * 3_600_000.0).toLong()
        } else {
            telemetry.computeElapsedMs(nowMillis)
                ?: (effectiveSession.obdMovingTimeMs + effectiveSession.obdStoppedTimeMs).takeIf { it > 0L }
        }
    }

    val movingTimeMs = remember(isDemoMode, telemetry, nowMillis, effectiveSession) {
        if (isDemoMode) {
            24L * 60_000L
        } else {
            telemetry.resolveMovingTimeMs(nowMillis)
                ?: effectiveSession.obdMovingTimeMs.takeIf { it > 0L || effectiveSession.obdStoppedTimeMs > 0L }
        }
    }

    val stoppedTimeMs = remember(isDemoMode, telemetry, nowMillis, effectiveSession) {
        if (isDemoMode) {
            6L * 60_000L
        } else {
            telemetry.resolveStoppedTimeMs(nowMillis)
                ?: effectiveSession.obdStoppedTimeMs.takeIf { it > 0L || effectiveSession.obdMovingTimeMs > 0L }
        }
    }

    val currentSpeedKmh = if (isDemoMode) {
        demoState.speedKmh.toDouble()
    } else {
        telemetry.resolveCurrentSpeedKmh(nowMillis)?.toDouble()
    }

    val avgSpeedKmh = if (isDemoMode) {
        demoState.demoAvgSpeedKmh
    } else {
        telemetry.computeAvgSpeedKmh(nowMillis) ?: effectiveSession.avgSpeedKmh
    }

    val maxSpeedKmh = if (isDemoMode) {
        effectiveSession.maxSpeedKmh ?: demoState.speedKmh.toDouble()
    } else {
        listOfNotNull(
            telemetry.resolveMaxSpeedKmh(),
            effectiveSession.maxSpeedKmh,
            currentSpeedKmh
        ).maxOrNull()
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("section_trip_performance_charts"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Cabeçalho + seletor de categorias de gráficos
        AutovexMetallicPanel(
            hasOrangeBottomGlow = false,
            hasRivets = false,
            cutCornerSize = 10.dp,
            testTag = "panel_trip_performance_charts_header"
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
                            imageVector = Icons.Filled.Analytics,
                            contentDescription = "Análise de Trip Performance",
                            tint = ClusterNeonOrange,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "GRÁFICOS DE TRIP PERFORMANCE",
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontFamily = RajdhaniFontFamily,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.sp,
                                color = TextPrimary
                            )
                        )
                    }
                    if (isDemoMode) {
                        Text(
                            text = "DEMO",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = OrbitronFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 9.5.sp,
                                color = ClusterAmber
                            )
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PerformanceChartCategory.entries.forEach { cat ->
                        val selected = selectedCategory == cat
                        Box(
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .opticalLiquidGlassChip(
                                    isSelected = selected,
                                    accentColor = ClusterNeonOrange,
                                    cornerRadius = 10.dp
                                )
                                .clickable { selectedCategory = cat }
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                                .testTag(cat.testTag),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = cat.label,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = RajdhaniFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.5.sp,
                                    color = if (selected) TextPrimary else TextSecondary
                                ),
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }

        // 1. Gráfico de Trip Performance Geral
        if (selectedCategory == PerformanceChartCategory.ALL || selectedCategory == PerformanceChartCategory.GENERAL) {
            TripPerformanceScoreCard(
                scoreBreakdown = effectiveSession.scoreBreakdown,
                generalOverview = generalOverview,
                isDemoMode = isDemoMode
            )
        }

        // 2. Velocidade Média & Velocidade Máxima
        if (selectedCategory == PerformanceChartCategory.ALL || selectedCategory == PerformanceChartCategory.SPEED) {
            SpeedPerformanceChartCard(
                samples = effectiveSession.samples,
                avgSpeedKmh = avgSpeedKmh,
                maxSpeedKmh = maxSpeedKmh,
                currentSpeedKmh = currentSpeedKmh,
                historicalPoints = generalOverview.recentPoints
            )
        }

        // 3. Mudanças de Carga do Motor
        if (selectedCategory == PerformanceChartCategory.ALL || selectedCategory == PerformanceChartCategory.ENGINE_LOAD) {
            EngineLoadChartCard(
                samples = effectiveSession.samples,
                avgLoadPct = effectiveSession.avgEngineLoadPct,
                maxLoadPct = effectiveSession.maxEngineLoadPct,
                loadChangesCount = effectiveSession.engineLoadChangesCount,
                distribution = effectiveSession.engineLoadDistribution
            )
        }

        // 4. Tempo de Viagem vs Tempo Parado
        if (selectedCategory == PerformanceChartCategory.ALL || selectedCategory == PerformanceChartCategory.TIME) {
            TravelVsStoppedChartCard(
                totalDurationMs = totalElapsedMs,
                movingTimeMs = movingTimeMs,
                stoppedTimeMs = stoppedTimeMs,
                historicalPoints = generalOverview.recentPoints
            )
        }

        // 5. Outros Gráficos: RPM, Consumo Instantâneo e Perfil Térmico
        if (selectedCategory == PerformanceChartCategory.ALL || selectedCategory == PerformanceChartCategory.ENGINE_EFFICIENCY) {
            RpmAndEfficiencyChartsCard(
                samples = effectiveSession.samples,
                avgRpm = effectiveSession.avgRpm,
                maxRpm = effectiveSession.maxRpm,
                rpmDistribution = effectiveSession.rpmDistribution,
                avgInstantKmL = effectiveSession.avgInstantConsumptionKmL,
                bestInstantKmL = effectiveSession.bestInstantConsumptionKmL,
                avgCoolantTempC = effectiveSession.avgCoolantTempC,
                maxCoolantTempC = effectiveSession.maxCoolantTempC
            )
        }
    }
}

@Composable
internal fun TripPerformanceScoreCard(
    scoreBreakdown: TripPerformanceScoreBreakdown,
    generalOverview: GeneralTripPerformanceOverview?,
    isDemoMode: Boolean = false,
    modifier: Modifier = Modifier
) {
    val score = scoreBreakdown.overallScore
    val scoreColor = when {
        score == null -> TextMuted
        score >= 85 -> StatusGreen
        score >= 70 -> LiquidCyan
        score >= 55 -> StatusAmber
        else -> StatusRed
    }

    AutovexMetallicPanel(
        modifier = modifier.fillMaxWidth(),
        hasOrangeBottomGlow = false,
        cutCornerSize = 10.dp,
        testTag = "card_perf_chart_general"
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            ChartSectionHeader(
                icon = Icons.Filled.Analytics,
                title = "TRIP PERFORMANCE GERAL",
                subtitle = if (isDemoMode) {
                    "Índice consolidado de condução e eficiência (simulação)"
                } else {
                    "Índice consolidado da sessão atual e histórico geral de viagens"
                },
                accentColor = scoreColor
            )

            AutovexInsetField(
                cutCornerSize = 6.dp,
                cornerRadius = 0.dp,
                hasAccentSeam = false,
                contentPadding = PaddingValues(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CrystalRadialGauge(
                        fraction = (score ?: 0) / 100f,
                        displayValue = score?.toString() ?: "--",
                        label = "ÍNDICE",
                        unit = "/100",
                        subtitle = scoreBreakdown.ratingLabel,
                        style = CrystalGaugeStyle.CIRCULAR,
                        accentColor = scoreColor,
                        size = 112.dp,
                        strokeWidth = 9.dp,
                        testTag = "gauge_trip_performance_score"
                    )

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (scoreBreakdown.dimensions.isEmpty()) {
                            Text(
                                text = "Conecte o OBD ELM327 ou percorra um deslocamento com GPS para compor o índice geral de performance em tempo real.",
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontFamily = InterFontFamily,
                                    color = TextSecondary,
                                    fontSize = 11.sp
                                )
                            )
                        } else {
                            scoreBreakdown.dimensions.forEachIndexed { idx, dim ->
                                val barColor = when {
                                    dim.score >= 80 -> StatusGreen
                                    dim.score >= 60 -> StatusAmber
                                    else -> StatusRed
                                }
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = dim.label,
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontFamily = InterFontFamily,
                                                fontSize = 10.sp,
                                                color = TextPrimary
                                            ),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Text(
                                            text = "${dim.score}%",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontFamily = OrbitronFontFamily,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 10.sp,
                                                color = barColor
                                            )
                                        )
                                    }
                                    AutovexCinematicHorizontalBar(
                                        fraction = dim.score / 100f,
                                        color = barColor,
                                        index = idx,
                                        totalCount = scoreBreakdown.dimensions.size,
                                        height = 8.dp
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Histórico geral das viagens concluídas
            if (generalOverview != null && generalOverview.completedTripsCount > 0) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PerformanceKpiTile(
                        label = "VIAGENS",
                        value = "${generalOverview.completedTripsCount}",
                        accent = ElectricBlue,
                        modifier = Modifier.weight(1f)
                    )
                    PerformanceKpiTile(
                        label = "VEL. MÉD. GERAL",
                        value = generalOverview.overallAvgSpeedKmh?.let { "${Formatters.formatNumber(it, 1)} km/h" } ?: "--",
                        accent = LiquidCyan,
                        modifier = Modifier.weight(1f)
                    )
                    PerformanceKpiTile(
                        label = "TEMPO MÉDIO",
                        value = TripPerformanceTelemetryBuilder.formatCompactDurationPtBr(generalOverview.avgTripDurationMs),
                        accent = ClusterNeonOrange,
                        modifier = Modifier.weight(1f)
                    )
                }

                if (generalOverview.recentPoints.size >= 2) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "EVOLUÇÃO DA VELOCIDADE MÉDIA (ÚLTIMAS VIAGENS)",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = RajdhaniFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp,
                                color = TextSecondary
                            )
                        )
                        AutovexCinematicLineChart(
                            points = generalOverview.recentPoints.map { pt ->
                                CinematicPoint(
                                    label = pt.label,
                                    value = pt.avgSpeedKmh,
                                    subtitle = "${pt.routeSubtitle} • ${Formatters.formatNumber(pt.distanceKm, 1)} km"
                                )
                            },
                            accentColor = LiquidCyan,
                            valueFormatter = { "${Formatters.formatNumber(it, 1)} km/h" },
                            referenceValue = generalOverview.overallAvgSpeedKmh,
                            referenceLabel = "Média Geral",
                            height = 136.dp,
                            canvasTestTag = "chart_general_avg_speed_trend",
                            revealOnDataChange = false
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun SpeedPerformanceChartCard(
    samples: List<TripTelemetrySample>,
    avgSpeedKmh: Double?,
    maxSpeedKmh: Double?,
    currentSpeedKmh: Double?,
    historicalPoints: List<HistoricalTripPerformancePoint> = emptyList(),
    modifier: Modifier = Modifier
) {
    val speedPoints = remember(samples) {
        samples.mapNotNull { s ->
            val spd = s.speedKmh?.takeIf { it.isFinite() && it >= 0.0 } ?: return@mapNotNull null
            CinematicPoint(
                label = formatElapsedAxisLabel(s.elapsedSec),
                value = spd,
                subtitle = s.rpm?.let { "${it.roundToInt()} RPM" } ?: "Telemetria"
            )
        }
    }

    AutovexMetallicPanel(
        modifier = modifier.fillMaxWidth(),
        hasOrangeBottomGlow = false,
        cutCornerSize = 10.dp,
        testTag = "card_perf_chart_speed"
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            ChartSectionHeader(
                icon = Icons.Filled.Speed,
                title = "MÉDIA DE VELOCIDADE & VELOCIDADE MÁXIMA",
                subtitle = "Curva de velocidade com referência da média e pico atingido",
                accentColor = ElectricBlue
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PerformanceKpiTile(
                    label = "VEL. MÉDIA",
                    value = avgSpeedKmh?.let { "${Formatters.formatNumber(it, 1)} km/h" } ?: "--",
                    accent = LiquidCyan,
                    valueTag = "perf_kpi_avg_speed",
                    modifier = Modifier.weight(1f)
                )
                PerformanceKpiTile(
                    label = "VEL. MÁXIMA",
                    value = maxSpeedKmh?.let { "${Formatters.formatNumber(it, 0)} km/h" } ?: "--",
                    accent = ClusterNeonOrange,
                    valueTag = "perf_kpi_max_speed",
                    modifier = Modifier.weight(1f)
                )
                if (currentSpeedKmh != null) {
                    PerformanceKpiTile(
                        label = "ATUAL",
                        value = "${currentSpeedKmh.roundToInt()} km/h",
                        accent = StatusGreen,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            if (speedPoints.size >= 2) {
                AutovexCinematicLineChart(
                    points = speedPoints,
                    accentColor = ElectricBlue,
                    valueFormatter = { "${Formatters.formatNumber(it, 0)} km/h" },
                    referenceValue = avgSpeedKmh,
                    referenceLabel = "Média",
                    height = 148.dp,
                    canvasTestTag = "chart_speed_timeline",
                    revealOnDataChange = false
                )
            } else if (historicalPoints.size >= 2) {
                Text(
                    text = "COMPARATIVO DE VELOCIDADE MÉDIA POR VIAGEM CONCLUÍDA",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = RajdhaniFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        color = TextSecondary
                    )
                )
                AutovexCinematicVerticalBarChart(
                    points = historicalPoints.takeLast(8).map { pt ->
                        CinematicPoint(
                            label = pt.label,
                            value = pt.avgSpeedKmh,
                            subtitle = pt.routeSubtitle
                        )
                    },
                    accentColor = ElectricBlue,
                    valueFormatter = { "${Formatters.formatNumber(it, 1)} km/h" },
                    height = 144.dp,
                    canvasTestTag = "chart_speed_history_bars",
                    revealOnDataChange = false
                )
            } else {
                EmptyPerformanceChartHint(
                    text = "Aguardando amostras de velocidade via OBD ELM327 ou GPS para desenhar a curva de velocidade."
                )
            }
        }
    }
}

@Composable
internal fun EngineLoadChartCard(
    samples: List<TripTelemetrySample>,
    avgLoadPct: Double?,
    maxLoadPct: Double?,
    loadChangesCount: Int,
    distribution: EngineLoadDistribution,
    modifier: Modifier = Modifier
) {
    val loadPoints = remember(samples) {
        samples.mapNotNull { s ->
            val load = s.engineLoadPct?.takeIf { it.isFinite() && it in 0.0..100.0 } ?: return@mapNotNull null
            CinematicPoint(
                label = formatElapsedAxisLabel(s.elapsedSec),
                value = load,
                subtitle = s.rpm?.let { "${it.roundToInt()} RPM" } ?: "OBD"

            )
        }
    }

    AutovexMetallicPanel(
        modifier = modifier.fillMaxWidth(),
        hasOrangeBottomGlow = false,
        cutCornerSize = 10.dp,
        testTag = "card_perf_chart_engine_load"
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            ChartSectionHeader(
                icon = Icons.Filled.ElectricBolt,
                title = "MUDANÇAS DE CARGA DO MOTOR",
                subtitle = "Variações reais de esforço da ECU (OBD PID 0104) e faixas de carga",
                accentColor = ClusterNeonOrange
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PerformanceKpiTile(
                    label = "CARGA MÉDIA",
                    value = avgLoadPct?.let { "${it.roundToInt()}%" } ?: "--",
                    accent = ClusterAmber,
                    valueTag = "perf_kpi_avg_load",
                    modifier = Modifier.weight(1f)
                )
                PerformanceKpiTile(
                    label = "PICO CARGA",
                    value = maxLoadPct?.let { "${it.roundToInt()}%" } ?: "--",
                    accent = StatusRed,
                    valueTag = "perf_kpi_max_load",
                    modifier = Modifier.weight(1f)
                )
                PerformanceKpiTile(
                    label = "VARIAÇÕES ≥10%",
                    value = if (avgLoadPct != null) "$loadChangesCount" else "--",
                    accent = ClusterNeonOrange,
                    valueTag = "perf_kpi_load_changes",
                    modifier = Modifier.weight(1f)
                )
            }

            if (loadPoints.size >= 2) {
                AutovexCinematicLineChart(
                    points = loadPoints,
                    accentColor = ClusterNeonOrange,
                    valueFormatter = { "${it.roundToInt()}%" },
                    referenceValue = avgLoadPct,
                    referenceLabel = "Média",
                    height = 148.dp,
                    canvasTestTag = "chart_engine_load_timeline",
                    revealOnDataChange = false
                )

                AutovexInsetField(
                    cutCornerSize = 5.dp,
                    cornerRadius = 0.dp,
                    hasAccentSeam = false,
                    contentPadding = PaddingValues(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "DISTRIBUIÇÃO POR FAIXA DE CARGA",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = RajdhaniFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp,
                                color = TextSecondary
                            )
                        )
                        DistributionBarRow("Leve (0% – 35%)", distribution.lightPct, StatusGreen, 0, 3)
                        DistributionBarRow("Moderada (36% – 70%)", distribution.moderatePct, StatusAmber, 1, 3)
                        DistributionBarRow("Alta (> 70%)", distribution.highPct, StatusRed, 2, 3)
                    }
                }
            } else {
                EmptyPerformanceChartHint(
                    text = "Conecte o adaptador OBD ELM327 para acompanhar em tempo real as mudanças de carga do motor (PID 0104)."
                )
            }
        }
    }
}

@Composable
internal fun TravelVsStoppedChartCard(
    totalDurationMs: Long?,
    movingTimeMs: Long?,
    stoppedTimeMs: Long?,
    historicalPoints: List<HistoricalTripPerformancePoint> = emptyList(),
    modifier: Modifier = Modifier
) {
    val safeMoving = (movingTimeMs ?: 0L).coerceAtLeast(0L)
    val safeStopped = (stoppedTimeMs ?: 0L).coerceAtLeast(0L)
    val trackedTotal = safeMoving + safeStopped
    val movingPct = if (trackedTotal > 0L) (safeMoving * 100.0 / trackedTotal) else null
    val stoppedPct = if (trackedTotal > 0L) (safeStopped * 100.0 / trackedTotal) else null

    AutovexMetallicPanel(
        modifier = modifier.fillMaxWidth(),
        hasOrangeBottomGlow = false,
        cutCornerSize = 10.dp,
        testTag = "card_perf_chart_time"
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            ChartSectionHeader(
                icon = Icons.Filled.Schedule,
                title = "TEMPO DE VIAGEM VS TEMPO PARADO",
                subtitle = "Proporção de rodagem ativa em relação às paradas no trânsito",
                accentColor = StatusGreen
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PerformanceKpiTile(
                    label = "TEMPO TOTAL",
                    value = TripPerformanceTelemetryBuilder.formatCompactDurationPtBr(totalDurationMs),
                    accent = TextPrimary,
                    valueTag = "perf_kpi_total_time",
                    modifier = Modifier.weight(1f)
                )
                PerformanceKpiTile(
                    label = "EM MOVIMENTO",
                    value = TripPerformanceTelemetryBuilder.formatCompactDurationPtBr(movingTimeMs),
                    accent = StatusGreen,
                    valueTag = "perf_kpi_moving_time",
                    modifier = Modifier.weight(1f)
                )
                PerformanceKpiTile(
                    label = "PARADO",
                    value = TripPerformanceTelemetryBuilder.formatCompactDurationPtBr(stoppedTimeMs),
                    accent = StatusAmber,
                    valueTag = "perf_kpi_stopped_time",
                    modifier = Modifier.weight(1f)
                )
            }

            if (trackedTotal > 0L) {
                AutovexInsetField(
                    cutCornerSize = 6.dp,
                    cornerRadius = 0.dp,
                    hasAccentSeam = false,
                    contentPadding = PaddingValues(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AutovexCinematicDonutChart(
                            segments = listOf(
                                CinematicDonutSegment(
                                    key = "moving",
                                    label = "Movimento",
                                    value = safeMoving.toDouble().coerceAtLeast(0.01),
                                    color = StatusGreen
                                ),
                                CinematicDonutSegment(
                                    key = "stopped",
                                    label = "Parado",
                                    value = safeStopped.toDouble(),
                                    color = StatusAmber
                                )
                            ),
                            size = 112.dp,
                            strokeWidth = 16.dp,
                            centerContent = {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = "${movingPct?.roundToInt() ?: 0}%",
                                        style = MaterialTheme.typography.titleSmall.copy(
                                            fontFamily = OrbitronFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            color = StatusGreen
                                        )
                                    )
                                    Text(
                                        text = "FLUIDEZ",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = RajdhaniFontFamily,
                                            fontSize = 8.5.sp,
                                            color = TextMuted
                                        )
                                    )
                                }
                            }
                        )

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            DistributionBarRow(
                                label = "Em Movimento (${TripPerformanceTelemetryBuilder.formatCompactDurationPtBr(safeMoving)})",
                                pct = movingPct ?: 0.0,
                                color = StatusGreen,
                                index = 0,
                                total = 2
                            )
                            DistributionBarRow(
                                label = "Parado (${TripPerformanceTelemetryBuilder.formatCompactDurationPtBr(safeStopped)})",
                                pct = stoppedPct ?: 0.0,
                                color = StatusAmber,
                                index = 1,
                                total = 2
                            )
                        }
                    }
                }
            } else if (historicalPoints.size >= 2) {
                Text(
                    text = "DURAÇÃO DAS ÚLTIMAS VIAGENS CONCLUÍDAS (MIN)",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = RajdhaniFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        color = TextSecondary
                    )
                )
                AutovexCinematicVerticalBarChart(
                    points = historicalPoints.takeLast(8).map { pt ->
                        CinematicPoint(
                            label = pt.label,
                            value = pt.durationMinutes,
                            subtitle = pt.routeSubtitle
                        )
                    },
                    accentColor = StatusGreen,
                    valueFormatter = { "${it.roundToInt()} min" },
                    height = 136.dp,
                    canvasTestTag = "chart_trip_duration_history",
                    revealOnDataChange = false
                )
            } else {
                EmptyPerformanceChartHint(
                    text = "O comparativo entre tempo em movimento e tempo parado é calculado em tempo real via GPS da viagem ou velocidade OBD."
                )
            }
        }
    }
}

@Composable
internal fun RpmAndEfficiencyChartsCard(
    samples: List<TripTelemetrySample>,
    avgRpm: Double?,
    maxRpm: Float?,
    rpmDistribution: RpmBandDistribution,
    avgInstantKmL: Double?,
    bestInstantKmL: Double?,
    avgCoolantTempC: Double?,
    maxCoolantTempC: Int?,
    modifier: Modifier = Modifier
) {
    val rpmPoints = remember(samples) {
        samples.mapNotNull { s ->
            val r = s.rpm?.takeIf { it.isFinite() && it >= 0f } ?: return@mapNotNull null
            CinematicPoint(
                label = formatElapsedAxisLabel(s.elapsedSec),
                value = r.toDouble(),
                subtitle = s.speedKmh?.let { "${it.roundToInt()} km/h" } ?: "ECU"
            )
        }
    }
    val consumptionPoints = remember(samples) {
        samples.mapNotNull { s ->
            val c = s.instantConsumptionKmL?.takeIf { it.isFinite() && it > 0.0 } ?: return@mapNotNull null
            CinematicPoint(
                label = formatElapsedAxisLabel(s.elapsedSec),
                value = c,
                subtitle = s.speedKmh?.let { "${it.roundToInt()} km/h" } ?: "OBD"
            )
        }
    }
    val coolantPoints = remember(samples) {
        samples.mapNotNull { s ->
            val t = s.coolantTempC ?: return@mapNotNull null
            CinematicPoint(
                label = formatElapsedAxisLabel(s.elapsedSec),
                value = t.toDouble(),
                subtitle = "Arrefecimento"
            )
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Gráfico de Rotação (RPM) e Faixas de Giro
        AutovexMetallicPanel(
            hasOrangeBottomGlow = false,
            cutCornerSize = 10.dp,
            testTag = "card_perf_chart_rpm"
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ChartSectionHeader(
                    icon = Icons.Filled.Timeline,
                    title = "ROTAÇÃO DO MOTOR (RPM) & FAIXAS DE GIRO",
                    subtitle = "Comportamento do giro do motor e eficiência de trocas de marcha",
                    accentColor = ClusterAmber
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PerformanceKpiTile(
                        label = "RPM MÉDIO",
                        value = avgRpm?.let { "${it.roundToInt()}" } ?: "--",
                        accent = ClusterAmber,
                        modifier = Modifier.weight(1f)
                    )
                    PerformanceKpiTile(
                        label = "RPM MÁXIMO",
                        value = maxRpm?.let { "${it.roundToInt()}" } ?: "--",
                        accent = StatusRed,
                        modifier = Modifier.weight(1f)
                    )
                    PerformanceKpiTile(
                        label = "FAIXA ECO",
                        value = if (avgRpm != null) "${rpmDistribution.ecoPct.roundToInt()}%" else "--",
                        accent = StatusGreen,
                        modifier = Modifier.weight(1f)
                    )
                }

                if (rpmPoints.size >= 2) {
                    AutovexCinematicLineChart(
                        points = rpmPoints,
                        accentColor = ClusterAmber,
                        valueFormatter = { "${it.roundToInt()} rpm" },
                        referenceValue = avgRpm,
                        referenceLabel = "Média",
                        height = 140.dp,
                        canvasTestTag = "chart_rpm_timeline",
                        revealOnDataChange = false
                    )
                    AutovexInsetField(
                        cutCornerSize = 5.dp,
                        cornerRadius = 0.dp,
                        hasAccentSeam = false,
                        contentPadding = PaddingValues(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            DistributionBarRow("Econômico (≤ 2.500 RPM)", rpmDistribution.ecoPct, StatusGreen, 0, 3)
                            DistributionBarRow("Cruzeiro (2.501 – 3.800 RPM)", rpmDistribution.cruisePct, LiquidCyan, 1, 3)
                            DistributionBarRow("Alto Giro (> 3.800 RPM)", rpmDistribution.sportPct, StatusRed, 2, 3)
                        }
                    }
                } else {
                    EmptyPerformanceChartHint(
                        text = "Conecte o OBD ELM327 para acompanhar a curva de rotação (RPM) e a distribuição das faixas de giro."
                    )
                }
            }
        }

        // Gráfico de Consumo Instantâneo (km/L)
        AutovexMetallicPanel(
            hasOrangeBottomGlow = false,
            cutCornerSize = 10.dp,
            testTag = "card_perf_chart_consumption"
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ChartSectionHeader(
                    icon = Icons.Filled.LocalGasStation,
                    title = "EFICIÊNCIA DE CONSUMO INSTANTÂNEO",
                    subtitle = "Variação real de consumo (km/L) calculada via ECU ELM327",
                    accentColor = LiquidCyan
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PerformanceKpiTile(
                        label = "MÉDIA SESSÃO",
                        value = avgInstantKmL?.let { "${Formatters.formatNumber(it, 1)} km/L" } ?: "--",
                        accent = LiquidCyan,
                        modifier = Modifier.weight(1f)
                    )
                    PerformanceKpiTile(
                        label = "MELHOR PICO",
                        value = bestInstantKmL?.let { "${Formatters.formatNumber(it, 1)} km/L" } ?: "--",
                        accent = StatusGreen,
                        modifier = Modifier.weight(1f)
                    )
                }
                if (consumptionPoints.size >= 2) {
                    AutovexCinematicLineChart(
                        points = consumptionPoints,
                        accentColor = LiquidCyan,
                        valueFormatter = { "${Formatters.formatNumber(it, 1)} km/L" },
                        referenceValue = avgInstantKmL,
                        referenceLabel = "Média",
                        height = 140.dp,
                        canvasTestTag = "chart_instant_consumption_timeline",
                        revealOnDataChange = false
                    )
                } else {
                    EmptyPerformanceChartHint(
                        text = "O gráfico de consumo instantâneo é alimentado automaticamente com o veículo em movimento conectado ao ELM327."
                    )
                }
            }
        }

        // Gráfico de Perfil Térmico do Motor (°C)
        AutovexMetallicPanel(
            hasOrangeBottomGlow = false,
            cutCornerSize = 10.dp,
            testTag = "card_perf_chart_thermal"
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ChartSectionHeader(
                    icon = Icons.Filled.Thermostat,
                    title = "PERFIL TÉRMICO DO MOTOR",
                    subtitle = "Temperatura do líquido de arrefecimento ao longo da condução",
                    accentColor = StatusGreen
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PerformanceKpiTile(
                        label = "TEMP. MÉDIA",
                        value = avgCoolantTempC?.let { "${it.roundToInt()} °C" } ?: "--",
                        accent = StatusGreen,
                        modifier = Modifier.weight(1f)
                    )
                    PerformanceKpiTile(
                        label = "TEMP. MÁXIMA",
                        value = maxCoolantTempC?.let { "$it °C" } ?: "--",
                        accent = if ((maxCoolantTempC ?: 0) > 95) StatusRed else ClusterAmber,
                        modifier = Modifier.weight(1f)
                    )
                }
                if (coolantPoints.size >= 2) {
                    AutovexCinematicLineChart(
                        points = coolantPoints,
                        accentColor = if ((maxCoolantTempC ?: 0) > 95) StatusRed else StatusGreen,
                        valueFormatter = { "${it.roundToInt()} °C" },
                        referenceValue = 90.0,
                        referenceLabel = "Ideal 90°C",
                        height = 132.dp,
                        canvasTestTag = "chart_coolant_timeline",
                        revealOnDataChange = false
                    )
                } else {
                    EmptyPerformanceChartHint(
                        text = "Conecte o OBD ELM327 para monitorar o aquecimento e a estabilidade térmica do motor."
                    )
                }
            }
        }
    }
}


@Composable
internal fun TripBatteryVoltageChartCard(
    samples: List<TripTelemetrySample>,
    averageVoltageV: Double?,
    minimumVoltageV: Double?,
    maximumVoltageV: Double?,
    modifier: Modifier = Modifier
) {
    val points = remember(samples) {
        samples.mapNotNull { sample ->
            val voltage = sample.batteryVoltageV?.takeIf { it.isFinite() && it in 5.0..20.0 }
                ?: return@mapNotNull null
            CinematicPoint(
                label = formatElapsedAxisLabel(sample.elapsedSec),
                value = voltage,
                subtitle = "Tensão informada pelo ELM327"
            )
        }
    }
    AutovexMetallicPanel(
        modifier = modifier.fillMaxWidth(),
        hasOrangeBottomGlow = false,
        cutCornerSize = 10.dp,
        testTag = "card_perf_chart_battery_voltage"
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            ChartSectionHeader(
                icon = Icons.Filled.ElectricBolt,
                title = "TENSÃO ELÉTRICA REPORTADA PELO OBD",
                subtitle = "Variação da tensão lida pelo ELM327 durante o deslocamento",
                accentColor = ElectricBlue
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PerformanceKpiTile(
                    label = "MÉDIA",
                    value = averageVoltageV?.let { "${Formatters.formatNumber(it, 2)} V" } ?: "--",
                    accent = ElectricBlue,
                    modifier = Modifier.weight(1f)
                )
                PerformanceKpiTile(
                    label = "MÍNIMA",
                    value = minimumVoltageV?.let { "${Formatters.formatNumber(it, 2)} V" } ?: "--",
                    accent = StatusAmber,
                    modifier = Modifier.weight(1f)
                )
                PerformanceKpiTile(
                    label = "MÁXIMA",
                    value = maximumVoltageV?.let { "${Formatters.formatNumber(it, 2)} V" } ?: "--",
                    accent = StatusGreen,
                    modifier = Modifier.weight(1f)
                )
            }
            if (points.size >= 2) {
                AutovexCinematicLineChart(
                    points = points,
                    accentColor = ElectricBlue,
                    valueFormatter = { "${Formatters.formatNumber(it, 2)} V" },
                    referenceValue = averageVoltageV,
                    referenceLabel = "Média",
                    height = 136.dp,
                    canvasTestTag = "chart_trip_battery_voltage",
                    revealOnDataChange = false
                )
            } else {
                EmptyPerformanceChartHint(
                    text = "Não houve amostras suficientes de tensão OBD nesta viagem para formar uma curva."
                )
            }
            Text(
                text = "A leitura do ELM327 é a tensão informada pela ECU/adaptador; não representa diretamente o percentual de carga da bateria.",
                style = MaterialTheme.typography.bodySmall.copy(
                    fontFamily = InterFontFamily,
                    color = TextSecondary
                )
            )
        }
    }
}

@Composable
internal fun TripDistanceComparisonChartCard(
    odometerDistanceKm: Double,
    gpsDistanceKm: Double?,
    modifier: Modifier = Modifier
) {
    val points = buildList {
        add(CinematicPoint("Odômetro", odometerDistanceKm.coerceAtLeast(0.0), "Distância pelo odômetro"))
        gpsDistanceKm?.takeIf { it.isFinite() && it >= 0.0 }?.let {
            add(CinematicPoint("GPS", it, "Distância calculada pelo GPS"))
        }
    }
    AutovexMetallicPanel(
        modifier = modifier.fillMaxWidth(),
        hasOrangeBottomGlow = false,
        cutCornerSize = 10.dp,
        testTag = "card_trip_distance_comparison"
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ChartSectionHeader(
                icon = Icons.Filled.Route,
                title = "DISTÂNCIA DO DESLOCAMENTO",
                subtitle = "Comparação entre odômetro e GPS, quando disponível",
                accentColor = ClusterNeonOrange
            )
            AutovexCinematicVerticalBarChart(
                points = points,
                accentColor = ClusterNeonOrange,
                valueFormatter = { "${Formatters.formatNumber(it, 1)} km" },
                height = 124.dp,
                canvasTestTag = "chart_trip_distance_sources",
                revealOnDataChange = false
            )
        }
    }
}



@Composable
internal fun TripFuelSnapshotChartCard(
    estimatedFuelLiters: Double,
    tankCapacityLiters: Double,
    modifier: Modifier = Modifier
) {
    val capacity = tankCapacityLiters.takeIf { it.isFinite() && it > 0.0 } ?: return
    val fuel = estimatedFuelLiters.takeIf { it.isFinite() && it >= 0.0 } ?: return
    val points = listOf(
        CinematicPoint("Estimado", fuel.coerceAtMost(capacity), "Combustível estimado no encerramento"),
        CinematicPoint("Tanque", capacity, "Capacidade cadastrada do tanque")
    )
    AutovexMetallicPanel(
        modifier = modifier.fillMaxWidth(),
        hasOrangeBottomGlow = false,
        cutCornerSize = 10.dp,
        testTag = "card_trip_fuel_snapshot"
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ChartSectionHeader(
                icon = Icons.Filled.LocalGasStation,
                title = "COMBUSTÍVEL ESTIMADO NO ENCERRAMENTO",
                subtitle = "Estimativa de litros comparada à capacidade cadastrada do tanque",
                accentColor = StatusGreen
            )
            AutovexCinematicVerticalBarChart(
                points = points,
                accentColor = StatusGreen,
                valueFormatter = { "${Formatters.formatNumber(it, 1)} L" },
                height = 124.dp,
                canvasTestTag = "chart_trip_fuel_snapshot",
                revealOnDataChange = false
            )
        }
    }
}


@Composable
internal fun ChartSectionHeader(
    icon: ImageVector,
    title: String,
    subtitle: String,
    accentColor: Color
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Icon(
            imageVector = icon,
            contentDescription = title,
            tint = accentColor,
            modifier = Modifier.size(18.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = RajdhaniFontFamily,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp,
                    color = TextPrimary
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = InterFontFamily,
                    fontSize = 10.sp,
                    color = TextMuted
                ),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
internal fun PerformanceKpiTile(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier,
    valueTag: String? = null
) {
    AutovexInsetField(
        cutCornerSize = 5.dp,
        cornerRadius = 0.dp,
        hasAccentSeam = false,
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 7.dp),
        modifier = modifier
    ) {
        Column(
            horizontalAlignment = Alignment.Start,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = RajdhaniFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 9.2.sp,
                    color = TextMuted
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontFamily = OrbitronFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    color = accent
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = if (valueTag != null) Modifier.testTag(valueTag) else Modifier
            )
        }
    }
}

@Composable
private fun DistributionBarRow(
    label: String,
    pct: Double,
    color: Color,
    index: Int,
    total: Int
) {
    val clamped = pct.takeIf { it.isFinite() }?.coerceIn(0.0, 100.0) ?: 0.0
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = InterFontFamily,
                    fontSize = 10.sp,
                    color = TextPrimary
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = String.format(Locale("pt", "BR"), "%.0f%%", clamped),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = OrbitronFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.sp,
                    color = color
                )
            )
        }
        AutovexCinematicHorizontalBar(
            fraction = (clamped / 100.0).toFloat(),
            color = color,
            index = index,
            totalCount = total,
            height = 8.dp
        )
    }
}

@Composable
private fun EmptyPerformanceChartHint(text: String) {
    AutovexInsetField(
        cutCornerSize = 6.dp,
        cornerRadius = 0.dp,
        hasAccentSeam = false,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall.copy(
                fontFamily = InterFontFamily,
                fontSize = 11.sp,
                color = TextSecondary
            ),
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

internal fun formatElapsedAxisLabel(elapsedSec: Int): String {
    val safe = elapsedSec.coerceAtLeast(0)
    val mins = safe / 60
    val secs = safe % 60
    return if (mins >= 60) {
        "${mins / 60}h${String.format(Locale.US, "%02d", mins % 60)}"
    } else if (mins > 0) {
        "${mins}m${String.format(Locale.US, "%02d", secs)}"
    } else {
        "${secs}s"
    }
}
