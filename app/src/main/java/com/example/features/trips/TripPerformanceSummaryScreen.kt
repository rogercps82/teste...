package com.example.features.trips

import androidx.activity.compose.BackHandler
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
                                label = "CONSUMO DISPONÍVEL",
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

            // 3. Comparação de distância registrada
            item {
                TripDistanceComparisonChartCard(
                    odometerDistanceKm = summary.odometerDistanceKm,
                    gpsDistanceKm = summary.gpsDistanceKm
                )
            }

            if (summary.estimatedFuelLiters != null) {
                item {
                    TripFuelSnapshotChartCard(
                        estimatedFuelLiters = summary.estimatedFuelLiters,
                        tankCapacityLiters = summary.tankCapacityLiters
                    )
                }
            }

            // 4. Índice de Trip Performance da Viagem
            item {
                TripPerformanceScoreCard(
                    scoreBreakdown = summary.scoreBreakdown,
                    generalOverview = null,
                    isDemoMode = false
                )
            }

            // 5. Tempo de Viagem vs Tempo Parado
            item {
                TravelVsStoppedChartCard(
                    totalDurationMs = summary.totalDurationMs,
                    movingTimeMs = summary.movingTimeMs,
                    stoppedTimeMs = summary.stoppedTimeMs
                )
            }

            // 6. Velocidade Média & Velocidade Máxima
            item {
                SpeedPerformanceChartCard(
                    samples = summary.samples,
                    avgSpeedKmh = summary.avgSpeedKmh,
                    maxSpeedKmh = summary.maxSpeedKmh,
                    currentSpeedKmh = null
                )
            }

            // 7. Mudanças de Carga do Motor
            item {
                EngineLoadChartCard(
                    samples = summary.samples,
                    avgLoadPct = summary.avgEngineLoadPct,
                    maxLoadPct = summary.maxEngineLoadPct,
                    loadChangesCount = summary.engineLoadChangesCount,
                    distribution = summary.engineLoadDistribution
                )
            }

            // 8. RPM, Consumo Instantâneo e Perfil Térmico (quando houve amostras OBD)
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

            if (summary.usedObdTelemetry && summary.samples.any { it.batteryVoltageV != null }) {
                item {
                    TripBatteryVoltageChartCard(
                        samples = summary.samples,
                        averageVoltageV = summary.avgBatteryVoltageV,
                        minimumVoltageV = summary.minBatteryVoltageV,
                        maximumVoltageV = summary.maxBatteryVoltageV
                    )
                }
            }

            // 9. Análise interpretativa de cada indicador registrado
            item {
                TripMetricAnalysisCard(summary = summary)
            }

            // 10. Observações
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

            // 11. Botão Concluir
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


private data class TripMetricAnalysisLine(
    val title: String,
    val value: String,
    val interpretation: String
)

@Composable
private fun TripMetricAnalysisCard(summary: CompletedTripPerformanceSummary) {
    val analyses = buildList {
        val gpsDistance = summary.gpsDistanceKm
        if (gpsDistance != null && summary.odometerDistanceKm > 0.0) {
            val differencePct = (kotlin.math.abs(gpsDistance - summary.odometerDistanceKm) /
                summary.odometerDistanceKm * 100.0)
            add(
                TripMetricAnalysisLine(
                    "DISTÂNCIA",
                    "${Formatters.formatNumber(summary.odometerDistanceKm, 1)} km • GPS ${Formatters.formatNumber(gpsDistance, 1)} km",
                    if (differencePct <= 10.0) {
                        "As duas fontes ficaram próximas, com diferença de ${differencePct.toInt()}%. O odômetro permanece como distância consolidada da viagem."
                    } else {
                        "Foi observada diferença de ${differencePct.toInt()}% entre odômetro e GPS. A diferença fica registrada para conferência, sem substituir uma fonte pela outra."
                    }
                )
            )
        } else {
            add(
                TripMetricAnalysisLine(
                    "DISTÂNCIA",
                    "${Formatters.formatNumber(summary.odometerDistanceKm, 1)} km",
                    "A distância foi calculada pela diferença dos odômetros inicial e final. Não houve distância GPS disponível para comparação."
                )
            )
        }

        if (summary.usedGpsTelemetry) {
            add(
                TripMetricAnalysisLine(
                    "COBERTURA GPS",
                    if (summary.hasUnmeasuredGpsGap == true) "Houve perda de sinal durante o percurso" else "Dados GPS registrados",
                    when (summary.hasUnmeasuredGpsGap) {
                        true -> "O histórico identificou uma lacuna de sinal. O trecho sem coordenadas não é interpretado como tempo parado; a distância consolidada continua identificada pela sua fonte."
                        false -> "Não foi sinalizada lacuna de GPS nas amostras armazenadas para esta viagem."
                        else -> "O histórico não contém metadados suficientes para avaliar lacunas de sinal."
                    }
                )
            )
        } else {
            add(TripMetricAnalysisLine("COBERTURA GPS", "Sem telemetria GPS", "A viagem não possui amostras GPS suficientes para análise de rota, velocidade ou cobertura."))
        }

        val moving = summary.movingTimeMs
        val stopped = summary.stoppedTimeMs
        if (moving != null || stopped != null) {
            val movingMs = moving ?: 0L
            val stoppedMs = stopped ?: 0L
            val measured = movingMs + stoppedMs
            val stoppedPct = if (measured > 0L) stoppedMs * 100.0 / measured else 0.0
            add(
                TripMetricAnalysisLine(
                    "TEMPO EM MOVIMENTO E PARADO",
                    "Movimento ${TripPerformanceTelemetryBuilder.formatCompactDurationPtBr(movingMs)} • Parado ${TripPerformanceTelemetryBuilder.formatCompactDurationPtBr(stoppedMs)}",
                    if (measured > 0L) {
                        "${stoppedPct.toInt()}% do tempo classificado foi parado. O restante foi classificado como movimento; períodos sem sinal GPS não são tratados automaticamente como parada."
                    } else {
                        "A viagem não possui amostras suficientes para separar o tempo em movimento do tempo parado."
                    }
                )
            )
        } else {
            add(TripMetricAnalysisLine("TEMPO", TripPerformanceTelemetryBuilder.formatCompactDurationPtBr(summary.totalDurationMs), "Há duração total registrada, mas não há separação confiável entre movimento e parada."))
        }

        val avgSpeed = summary.avgSpeedKmh
        val maxSpeed = summary.maxSpeedKmh
        if (avgSpeed != null || maxSpeed != null) {
            val speedValue = listOfNotNull(
                avgSpeed?.let { "média ${Formatters.formatNumber(it, 1)} km/h" },
                maxSpeed?.let { "máxima ${Formatters.formatNumber(it, 1)} km/h" }
            ).joinToString(" • ")
            val interpretation = when {
                avgSpeed != null && maxSpeed != null ->
                    "O pico ficou ${Formatters.formatNumber((maxSpeed - avgSpeed).coerceAtLeast(0.0), 1)} km/h acima da média. A curva abaixo mostra como a velocidade variou ao longo das amostras."
                else -> "Apenas parte das métricas de velocidade foi capturada; a informação ausente não foi estimada."
            }
            add(TripMetricAnalysisLine("VELOCIDADE", speedValue, interpretation))
        } else {
            add(TripMetricAnalysisLine("VELOCIDADE", "Indisponível", "Não houve amostras GPS ou OBD suficientes para calcular velocidades média e máxima."))
        }

        summary.avgEngineLoadPct?.let { average ->
            val high = summary.engineLoadDistribution.highPct
            add(
                TripMetricAnalysisLine(
                    "CARGA DO MOTOR",
                    "Mínima ${summary.minEngineLoadPct?.toInt() ?: 0}% • Média ${average.toInt()}% • Pico ${summary.maxEngineLoadPct?.toInt() ?: 0}%",
                    if (high >= 20.0) {
                        "${high.toInt()}% das amostras ficaram acima de 70% de carga, indicando trechos de maior solicitação do motor durante esta viagem."
                    } else {
                        "A maior parte das amostras permaneceu nas faixas leve ou moderada. Foram registradas ${summary.engineLoadChangesCount} mudanças relevantes de carga."
                    }
                )
            )
        } ?: add(TripMetricAnalysisLine("CARGA DO MOTOR", "Indisponível", "Não foram registradas amostras válidas de carga do motor nesta viagem."))

        summary.avgRpm?.let { average ->
            add(
                TripMetricAnalysisLine(
                    "ROTAÇÃO DO MOTOR",
                    "Média ${average.toInt()} RPM • Máxima ${summary.maxRpm?.toInt() ?: 0} RPM",
                    "${summary.rpmDistribution.ecoPct.toInt()}% das amostras ficaram até 2.500 RPM, ${summary.rpmDistribution.cruisePct.toInt()}% entre 2.501 e 3.800 RPM e ${summary.rpmDistribution.sportPct.toInt()}% acima de 3.800 RPM."
                )
            )
        } ?: add(TripMetricAnalysisLine("ROTAÇÃO DO MOTOR", "Indisponível", "Não foram registradas amostras válidas de RPM nesta viagem."))

        summary.avgInstantConsumptionKmL?.let { average ->
            add(
                TripMetricAnalysisLine(
                    "CONSUMO INSTANTÂNEO",
                    "Média amostrada ${Formatters.formatNumber(average, 1)} km/L",
                    "O melhor pico registrado foi ${summary.bestInstantConsumptionKmL?.let { Formatters.formatNumber(it, 1) } ?: "--"} km/L. Esta média vem das leituras instantâneas do OBD e não equivale ao consumo tanque a tanque."
                )
            )
        } ?: summary.avgConsumptionKmL?.let { average ->
            add(TripMetricAnalysisLine("CONSUMO", "${Formatters.formatNumber(average, 1)} km/L", "Este é o consumo médio disponível no histórico de abastecimentos; não foi calculada uma curva instantânea OBD para esta viagem."))
        } ?: add(TripMetricAnalysisLine("CONSUMO", "Indisponível", "Não há amostras de consumo instantâneo OBD nem média de abastecimento disponível para esta viagem."))

        summary.avgCoolantTempC?.let { average ->
            val peak = summary.maxCoolantTempC
            add(
                TripMetricAnalysisLine(
                    "TEMPERATURA DO ARREFECIMENTO",
                    "Média ${average.toInt()} °C • Máxima ${peak ?: "--"} °C",
                    if ((peak ?: 0) >= 100) {
                        "Foi registrada uma leitura de ${peak} °C. Vale acompanhar a evolução em outras viagens; este dado isolado não confirma defeito."
                    } else {
                        "As amostras disponíveis não registraram pico de 100 °C ou mais. O gráfico mostra a evolução da temperatura durante a viagem."
                    }
                )
            )
        } ?: add(TripMetricAnalysisLine("TEMPERATURA DO ARREFECIMENTO", "Indisponível", "O sensor de temperatura do líquido de arrefecimento não forneceu amostras válidas nesta viagem."))

        summary.avgBatteryVoltageV?.let { average ->
            add(
                TripMetricAnalysisLine(
                    "TENSÃO ELÉTRICA OBD",
                    "Média ${Formatters.formatNumber(average, 2)} V • Faixa ${Formatters.formatNumber(summary.minBatteryVoltageV ?: average, 2)}–${Formatters.formatNumber(summary.maxBatteryVoltageV ?: average, 2)} V",
                    "O valor é a tensão reportada pela ECU/adaptador ELM327. Ele não representa percentual de carga da bateria e deve ser interpretado como tendência de leitura, não como diagnóstico isolado."
                )
            )
        } ?: add(TripMetricAnalysisLine("TENSÃO ELÉTRICA OBD", "Indisponível", "O ELM327 não forneceu amostras recentes e válidas de tensão durante esta viagem."))

        if (summary.estimatedFuelLiters != null || summary.estimatedAutonomyKm != null || summary.fuelBlocksLit != null) {
            add(
                TripMetricAnalysisLine(
                    "COMBUSTÍVEL NO ENCERRAMENTO",
                    listOfNotNull(
                        summary.activeFuelLabel,
                        summary.estimatedFuelLiters?.let { "${Formatters.formatNumber(it, 1)} L estimados" },
                        summary.estimatedAutonomyKm?.let { "${Formatters.formatNumber(it, 0)} km de autonomia" },
                        summary.fuelBlocksLit?.let { "$it barras" }
                    ).joinToString(" • ").ifBlank { "Dados do combustível registrados" },
                    "É um retrato das estimativas disponíveis no momento do encerramento, com capacidade de tanque de ${Formatters.formatNumber(summary.tankCapacityLiters, 1)} L. Não representa uma medição direta de combustível consumido exclusivamente nesta viagem."
                )
            )
        } else {
            add(TripMetricAnalysisLine("COMBUSTÍVEL NO ENCERRAMENTO", "Indisponível", "Não havia estimativa válida de litros, barras ou autonomia no momento em que a viagem foi finalizada."))
        }

        summary.scoreBreakdown.overallScore?.let { score ->
            add(
                TripMetricAnalysisLine(
                    "ÍNDICE GERAL TRIP PERFORMANCE",
                    "$score/100 • ${summary.scoreBreakdown.ratingLabel}",
                    "O índice foi calculado somente com as dimensões que possuíam dados válidos. Ele resume os indicadores capturados e não substitui uma avaliação mecânica."
                )
            )
        }

        add(
            TripMetricAnalysisLine(
                "COBERTURA DOS DADOS",
                "${summary.samples.size} amostras de telemetria",
                "Os gráficos usam somente pontos efetivamente registrados. Sensores sem leitura ou sem amostras suficientes são exibidos como indisponíveis, sem completar lacunas com valores fictícios."
            )
        )
    }

    AutovexMetallicPanel(
        hasOrangeBottomGlow = true,
        cutCornerSize = 10.dp,
        testTag = "card_trip_metric_analysis"
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Text(
                text = "ANÁLISE DA VIAGEM • INDICADOR POR INDICADOR",
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = RajdhaniFontFamily,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp,
                    color = TextPrimary
                )
            )
            analyses.forEach { line ->
                AutovexInsetField(
                    cutCornerSize = 5.dp,
                    cornerRadius = 0.dp,
                    hasAccentSeam = false,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 9.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = line.title,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = RajdhaniFontFamily,
                                fontWeight = FontWeight.Bold,
                                color = ClusterNeonOrange
                            )
                        )
                        Text(
                            text = line.value,
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontFamily = InterFontFamily,
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary
                            )
                        )
                        Text(
                            text = line.interpretation,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = InterFontFamily,
                                color = TextSecondary
                            )
                        )
                    }
                }
            }
        }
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
