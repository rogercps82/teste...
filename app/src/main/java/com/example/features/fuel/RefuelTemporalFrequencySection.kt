package com.example.features.fuel

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Route
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.util.Formatters
import com.example.domain.model.FuelFamily
import com.example.domain.model.FuelFamilyIntervalStats
import com.example.domain.model.IntervalOdometerStatus
import com.example.domain.model.MonthlyRefuelFrequency
import com.example.domain.model.NextRefuelWindowForecast
import com.example.domain.model.RefuelForecastConfidence
import com.example.domain.model.RefuelFrequencyReport
import com.example.domain.model.RefuelIntervalRecord
import com.example.ui.animations.autovexPressScale
import com.example.ui.components.AutovexGlassActionButton
import com.example.ui.components.AutovexInsetField
import com.example.ui.components.AutovexMetallicPanel
import com.example.ui.components.blendDarkCrystalTint
import com.example.ui.theme.AutovexNumericTypography
import com.example.ui.theme.FuelVisualTheme
import com.example.ui.theme.LocalFuelVisualTheme
import com.example.ui.theme.RajdhaniFontFamily
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Seção interativa Dark Liquid-Glass / Neon Crystal de Análise Temporal e Frequência de Abastecimentos
 * (AUTOVEX 2.0 — Etapa 2-F).
 *
 * Consome exclusivamente RefuelFrequencyReport produzido por RefuelFrequencyEngine, respeitando o
 * período filtrado, exibindo métricas temporais, gráfico interativo mensal, comparativo por família,
 * quilometragem entre abastecimentos confiáveis, estimativa probabilística da próxima janela e
 * detalhamento dos dois abastecimentos de origem ao tocar em qualquer intervalo.
 */
@Composable
fun RefuelTemporalFrequencySection(
    report: RefuelFrequencyReport,
    modifier: Modifier = Modifier,
    sectionTestTag: String = "refuel_temporal_frequency_section"
) {
    val fuelTheme = LocalFuelVisualTheme.current
    val periodKey = "${report.periodLabel}_${report.periodStartMs}_${report.periodEndMs}"

    var selectedFamily by remember(periodKey) { mutableStateOf<FuelFamily?>(null) }
    var selectedMonthKey by remember(periodKey) { mutableStateOf<String?>(null) }
    var selectedInterval by remember(periodKey) { mutableStateOf<RefuelIntervalRecord?>(null) }
    var showAllIntervals by remember(periodKey) { mutableStateOf(false) }

    val activeFamilies = remember(report) { report.activeFamilyStats }
    val selectedMonth = remember(report, selectedMonthKey) {
        report.monthlyFrequencies.firstOrNull { it.monthKey == selectedMonthKey }
    }
    val selectedFamilyStats = remember(report, selectedFamily) {
        selectedFamily?.let { report.familyStatsFor(it) }
    }

    AutovexMetallicPanel(
        cutCornerSize = 10.dp,
        hasOrangeBottomGlow = false,
        accentColor = fuelTheme.primary,
        modifier = modifier.fillMaxWidth(),
        testTag = sectionTestTag
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            // Cabeçalho da seção
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Schedule,
                        contentDescription = "Frequência temporal de abastecimentos",
                        tint = fuelTheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        Text(
                            text = "FREQUÊNCIA & INTERVALOS TEMPORAIS",
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontFamily = RajdhaniFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.5.sp,
                                letterSpacing = 0.4.sp,
                                color = TextPrimary
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Período: ${report.periodLabel} • ${report.validEntriesCount} abast. (${report.partialEntriesCount} parcial) • ${report.validIntervalsCount} intervalo(s)",
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = TextSecondary,
                                fontSize = 9.5.sp
                            ),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("refuel_freq_period_subtitle")
                        )
                    }
                }
            }

            if (!report.hasEnoughIntervals) {
                AutovexInsetField(
                    cutCornerSize = 0.dp,
                    cornerRadius = 10.dp,
                    contentPadding = PaddingValues(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("refuel_freq_insufficient_card")
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "INTERVALOS INSUFICIENTES NO PERÍODO",
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontFamily = RajdhaniFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.5.sp,
                                letterSpacing = 0.4.sp,
                                color = TextPrimary
                            )
                        )
                        Text(
                            text = report.insufficientDataMessage
                                ?: "Registre ao menos 2 abastecimentos válidos neste período para calcular a frequência temporal.",
                            style = MaterialTheme.typography.bodySmall.copy(
                                color = TextSecondary,
                                fontSize = 11.sp
                            )
                        )
                    }
                }
            } else {
                // 1, 2 e 3: Cards de Intervalo Médio, Mediano e Menor/Maior
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TemporalMetricTile(
                        title = "INTERVALO MÉDIO",
                        value = formatDaysValue(report.averageDays),
                        subtitle = "${report.validIntervalsCount} intervalo(s)",
                        accent = fuelTheme.primary,
                        testTag = "refuel_freq_avg_card",
                        modifier = Modifier.weight(1f)
                    )
                    TemporalMetricTile(
                        title = "INTERVALO MEDIANO",
                        value = formatDaysValue(report.medianDays),
                        subtitle = "Base central real",
                        accent = fuelTheme.highlight,
                        testTag = "refuel_freq_median_card",
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TemporalMetricTile(
                        title = "MENOR / MAIOR",
                        value = "${formatDaysCompact(report.minDays)} — ${formatDaysCompact(report.maxDays)}",
                        subtitle = "Amplitude observada",
                        accent = fuelTheme.primary,
                        testTag = "refuel_freq_minmax_card",
                        modifier = Modifier.weight(1f)
                    )
                    TemporalMetricTile(
                        title = "FREQUÊNCIA MENSAL",
                        value = report.averageRefuelsPerMonth?.let { "${Formatters.formatNumber(it, 1)}/mês" } ?: "--",
                        subtitle = "${report.monthsObservedCount} mês(es) ativo(s)",
                        accent = fuelTheme.highlight,
                        testTag = "refuel_freq_monthly_avg_card",
                        modifier = Modifier.weight(1f)
                    )
                }

                // 7 e 8: Card de Próxima Janela Provável + Indicador de Confiança
                NextProbableWindowCard(
                    forecast = report.nextWindowForecast,
                    accent = fuelTheme.primary
                )

                // 6: Quilômetros entre Abastecimentos (somente quando odômetros confiáveis)
                DistanceBetweenRefuelsCard(
                    report = report,
                    accent = fuelTheme.primary
                )

                // 4: Gráfico Interativo de Frequência Mensal
                if (report.monthlyFrequencies.isNotEmpty()) {
                    MonthlyFrequencyInteractivePanel(
                        months = report.monthlyFrequencies,
                        selectedMonthKey = selectedMonthKey,
                        accent = fuelTheme.primary,
                        onSelectMonth = { monthKey ->
                            selectedMonthKey = if (selectedMonthKey == monthKey) null else monthKey
                        }
                    )

                    AnimatedVisibility(visible = selectedMonth != null) {
                        selectedMonth?.let { month ->
                            val monthIntervals = remember(report, month.monthKey) {
                                report.intervalsForMonth(month.monthKey)
                            }
                            SelectedMonthDetailPanel(
                                month = month,
                                intervals = monthIntervals,
                                periodLabel = report.periodLabel,
                                accent = fuelTheme.primary,
                                onSelectInterval = { selectedInterval = it },
                                onClose = { selectedMonthKey = null }
                            )
                        }
                    }
                }

                // 5: Comparativo por Família de Combustível (interativo)
                if (activeFamilies.isNotEmpty()) {
                    Text(
                        text = "COMPARATIVO POR FAMÍLIA DE COMBUSTÍVEL (TOQUE PARA INTERVALOS)",
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontFamily = RajdhaniFontFamily,
                            fontWeight = FontWeight.Bold,
                            color = TextSecondary,
                            fontSize = 10.sp,
                            letterSpacing = 0.4.sp
                        )
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        activeFamilies.forEach { familyStat ->
                            val isSelected = selectedFamily == familyStat.family
                            FamilyIntervalSummaryCard(
                                stats = familyStat,
                                isSelected = isSelected,
                                onClick = {
                                    selectedFamily = if (isSelected) null else familyStat.family
                                }
                            )

                            AnimatedVisibility(visible = isSelected) {
                                FamilyIntervalsExpansionPanel(
                                    stats = familyStat,
                                    periodLabel = report.periodLabel,
                                    onSelectInterval = { selectedInterval = it }
                                )
                            }
                        }
                    }
                }

                if (report.unclassifiedFuelIntervalsCount > 0) {
                    Text(
                        text = "Transparência: ${report.unclassifiedFuelIntervalsCount} intervalo(s) com combustível não classificável não foram atribuídos a nenhuma família.",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = TextMuted,
                            fontSize = 9.5.sp
                        ),
                        modifier = Modifier.testTag("refuel_freq_unclassified_notice")
                    )
                }

                // Lista expansível de todos os intervalos do período (fechada por padrão para leveza no Moto E20)
                val toggleInteraction = remember { MutableInteractionSource() }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = blendDarkCrystalTint(fuelTheme.primary, mix = 0.14f, alpha = 0.68f),
                    border = BorderStroke(0.8.dp, Color(0x33FFFFFF)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(
                            interactionSource = toggleInteraction,
                            indication = ripple(color = fuelTheme.primary.copy(alpha = 0.35f))
                        ) { showAllIntervals = !showAllIntervals }
                        .testTag("btn_toggle_refuel_intervals_list")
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
                                text = if (showAllIntervals) {
                                    "OCULTAR INTERVALOS DO PERÍODO"
                                } else {
                                    "VER TODOS OS INTERVALOS (${report.intervals.size})"
                                },
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontFamily = RajdhaniFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    color = TextPrimary,
                                    fontSize = 11.sp,
                                    letterSpacing = 0.4.sp
                                )
                            )
                            Text(
                                text = "Toque em qualquer intervalo para abrir os dois abastecimentos de origem",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = TextSecondary,
                                    fontSize = 9.5.sp
                                )
                            )
                        }
                        Icon(
                            imageVector = if (showAllIntervals) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                            contentDescription = if (showAllIntervals) "Ocultar intervalos" else "Expandir intervalos",
                            tint = TextPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                AnimatedVisibility(visible = showAllIntervals) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("refuel_freq_all_intervals_list"),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        report.intervals.asReversed().forEach { interval ->
                            IntervalListItemRow(
                                interval = interval,
                                accent = fuelTheme.primary,
                                onClick = { selectedInterval = interval }
                            )
                        }
                    }
                }
            }
        }
    }

    // Modal de detalhamento do intervalo selecionado (mostrando os dois abastecimentos de origem)
    selectedInterval?.let { interval ->
        RefuelIntervalDetailDialog(
            interval = interval,
            periodLabel = report.periodLabel,
            onDismiss = { selectedInterval = null }
        )
    }
}

@Composable
private fun TemporalMetricTile(
    title: String,
    value: String,
    subtitle: String,
    accent: Color,
    testTag: String,
    modifier: Modifier = Modifier
) {
    AutovexInsetField(
        cutCornerSize = 6.dp,
        accentColor = accent,
        hasAccentSeam = true,
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 9.dp),
        modifier = modifier
            .semantics(mergeDescendants = true) {}
            .testTag(testTag)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = RajdhaniFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 9.5.sp,
                    letterSpacing = 0.4.sp,
                    color = TextMuted
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                style = AutovexNumericTypography.kpiValue.copy(
                    fontSize = 14.sp,
                    color = TextPrimary
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall.copy(
                    color = TextSecondary,
                    fontSize = 9.5.sp
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun NextProbableWindowCard(
    forecast: NextRefuelWindowForecast,
    accent: Color
) {
    val confidenceColor = when (forecast.confidence) {
        RefuelForecastConfidence.HIGH -> Color(0xFF2EE59D)
        RefuelForecastConfidence.MODERATE -> Color(0xFF4FC3F7)
        RefuelForecastConfidence.LOW -> Color(0xFFFFB300)
        RefuelForecastConfidence.INSUFFICIENT -> Color(0xFF90A4AE)
    }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = blendDarkCrystalTint(accent, mix = 0.19f, alpha = 0.80f),
        border = BorderStroke(1.dp, confidenceColor.copy(alpha = 0.58f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("refuel_freq_forecast_card")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Event,
                        contentDescription = "Próxima janela provável de abastecimento",
                        tint = confidenceColor,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "PRÓXIMA JANELA PROVÁVEL",
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontFamily = RajdhaniFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.5.sp,
                            letterSpacing = 0.4.sp,
                            color = TextPrimary
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = confidenceColor.copy(alpha = 0.20f),
                    border = BorderStroke(0.8.dp, confidenceColor.copy(alpha = 0.72f)),
                    modifier = Modifier.testTag("refuel_freq_confidence_badge")
                ) {
                    Text(
                        text = "CONFIANÇA: ${forecast.confidence.label.uppercase()} (${forecast.intervalsUsedCount} obs.)",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = RajdhaniFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 9.sp,
                            letterSpacing = 0.3.sp,
                            color = confidenceColor
                        ),
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                    )
                }
            }

            if (forecast.isAvailable &&
                forecast.estimatedStartDateMs != null &&
                forecast.estimatedCenterDateMs != null &&
                forecast.estimatedEndDateMs != null
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ForecastDatePill(
                        label = "INÍCIO PROVÁVEL",
                        dateText = Formatters.formatShortDate(forecast.estimatedStartDateMs),
                        highlight = false,
                        accent = confidenceColor,
                        modifier = Modifier.weight(1f)
                    )
                    ForecastDatePill(
                        label = "DATA CENTRAL",
                        dateText = Formatters.formatShortDate(forecast.estimatedCenterDateMs),
                        highlight = true,
                        accent = confidenceColor,
                        modifier = Modifier.weight(1f)
                    )
                    ForecastDatePill(
                        label = "FIM PROVÁVEL",
                        dateText = Formatters.formatShortDate(forecast.estimatedEndDateMs),
                        highlight = false,
                        accent = confidenceColor,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Text(
                text = forecast.summaryMessage,
                style = MaterialTheme.typography.bodySmall.copy(
                    color = TextPrimary,
                    fontSize = 11.sp
                )
            )

            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Info,
                    contentDescription = "Aviso estatístico",
                    tint = TextMuted,
                    modifier = Modifier
                        .padding(top = 1.dp)
                        .size(13.dp)
                )
                Text(
                    text = forecast.statisticalDisclaimer,
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = TextMuted,
                        fontSize = 9.5.sp
                    )
                )
            }
        }
    }
}

@Composable
private fun ForecastDatePill(
    label: String,
    dateText: String,
    highlight: Boolean,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = if (highlight) accent.copy(alpha = 0.22f) else Color(0x18FFFFFF),
        border = BorderStroke(
            width = if (highlight) 1.dp else 0.7.dp,
            color = if (highlight) accent.copy(alpha = 0.80f) else Color(0x2EFFFFFF)
        ),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 7.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = RajdhaniFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 8.5.sp,
                    letterSpacing = 0.3.sp,
                    color = TextSecondary
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = dateText,
                style = AutovexNumericTypography.tabularAmount.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.5.sp,
                    color = TextPrimary
                ),
                maxLines = 1
            )
        }
    }
}

@Composable
private fun DistanceBetweenRefuelsCard(
    report: RefuelFrequencyReport,
    accent: Color
) {
    val dist = report.distanceSummary
    AutovexInsetField(
        cutCornerSize = 6.dp,
        accentColor = accent,
        hasAccentSeam = false,
        contentPadding = PaddingValues(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("refuel_freq_distance_card")
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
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
                        imageVector = Icons.Filled.Route,
                        contentDescription = "Quilometragem entre abastecimentos",
                        tint = accent,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = "KM PERCORRIDOS ENTRE ABASTECIMENTOS",
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontFamily = RajdhaniFontFamily,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary,
                            fontSize = 10.5.sp,
                            letterSpacing = 0.4.sp
                        )
                    )
                }
            }

            if (dist.reliableIntervalsCount == 0) {
                Text(
                    text = "Sem intervalos com dois odômetros válidos e crescentes neste período (não substituído por quilometragem reconciliada).",
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = TextSecondary,
                        fontSize = 10.5.sp
                    )
                )
            } else {
                Text(
                    text = "Média: ${Formatters.formatNumber(dist.averageDistanceKm ?: 0.0, 0)} km • Mediana: ${Formatters.formatNumber(dist.medianDistanceKm ?: 0.0, 0)} km • Faixa: ${Formatters.formatNumber(dist.minDistanceKm ?: 0.0, 0)}–${Formatters.formatNumber(dist.maxDistanceKm ?: 0.0, 0)} km",
                    style = AutovexNumericTypography.tabularAmount.copy(
                        fontWeight = FontWeight.SemiBold,
                        color = TextPrimary,
                        fontSize = 10.sp
                    )
                )
                Text(
                    text = "${dist.reliableIntervalsCount} intervalo(s) com odômetros crescentes confiáveis" +
                        if (dist.unreliableIntervalsCount > 0) {
                            " • ${dist.unreliableIntervalsCount} sem odômetro confiável (separado)"
                        } else {
                            ""
                        },
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = TextSecondary,
                        fontSize = 9.5.sp
                    )
                )
            }
        }
    }
}

@Composable
private fun MonthlyFrequencyInteractivePanel(
    months: List<MonthlyRefuelFrequency>,
    selectedMonthKey: String?,
    accent: Color,
    onSelectMonth: (String) -> Unit
) {
    val maxCount = remember(months) { (months.maxOfOrNull { it.refuelCount } ?: 1).coerceAtLeast(1) }

    Surface(
        shape = RoundedCornerShape(11.dp),
        color = blendDarkCrystalTint(accent, mix = 0.14f, alpha = 0.74f),
        border = BorderStroke(0.85.dp, Color(0x2EFFFFFF)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("refuel_freq_monthly_section")
    ) {
        Column(
            modifier = Modifier.padding(11.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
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
                        imageVector = Icons.Filled.CalendarMonth,
                        contentDescription = "Frequência mensal",
                        tint = accent,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = "FREQUÊNCIA MENSAL (TOQUE NO MÊS)",
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontFamily = RajdhaniFontFamily,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary,
                            fontSize = 10.5.sp,
                            letterSpacing = 0.4.sp
                        )
                    )
                }
                Text(
                    text = "${months.size} mês(es)",
                    style = AutovexNumericTypography.tabularAmount.copy(
                        color = TextSecondary,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Medium
                    )
                )
            }

            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(vertical = 2.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("refuel_freq_monthly_chart_row")
            ) {
                items(months, key = { it.monthKey }) { month ->
                    val isSelected = selectedMonthKey == month.monthKey
                    val ratio = (month.refuelCount.toFloat() / maxCount.toFloat()).coerceIn(0.18f, 1f)
                    val barHeightDp = (74f * ratio).dp
                    val interaction = remember(month.monthKey) { MutableInteractionSource() }

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Bottom,
                        modifier = Modifier
                            .defaultMinSize(minWidth = 54.dp, minHeight = 112.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .background(
                                if (isSelected) accent.copy(alpha = 0.24f) else Color(0x12FFFFFF)
                            )
                            .clickable(
                                interactionSource = interaction,
                                indication = ripple(color = accent.copy(alpha = 0.35f))
                            ) { onSelectMonth(month.monthKey) }
                            .padding(horizontal = 7.dp, vertical = 6.dp)
                            .testTag("refuel_freq_month_bar_${month.monthKey}")
                    ) {
                        Text(
                            text = "${month.refuelCount}",
                            style = AutovexNumericTypography.kpiValue.copy(
                                color = if (isSelected) accent else TextPrimary,
                                fontSize = 11.sp
                            )
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Box(
                            modifier = Modifier
                                .height(74.dp)
                                .width(22.dp),
                            contentAlignment = Alignment.BottomCenter
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(barHeightDp)
                                    .clip(RoundedCornerShape(topStart = 5.dp, topEnd = 5.dp))
                                    .background(
                                        Brush.verticalGradient(
                                            colors = if (isSelected) {
                                                listOf(accent, accent.copy(alpha = 0.55f))
                                            } else {
                                                listOf(accent.copy(alpha = 0.78f), accent.copy(alpha = 0.30f))
                                            }
                                        )
                                    )
                            )
                        }
                        Spacer(modifier = Modifier.height(5.dp))
                        Text(
                            text = month.monthLabel,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 9.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = if (isSelected) TextPrimary else TextSecondary
                            ),
                            maxLines = 1,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SelectedMonthDetailPanel(
    month: MonthlyRefuelFrequency,
    intervals: List<RefuelIntervalRecord>,
    periodLabel: String,
    accent: Color,
    onSelectInterval: (RefuelIntervalRecord) -> Unit,
    onClose: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = blendDarkCrystalTint(accent, mix = 0.22f, alpha = 0.84f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.72f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("refuel_freq_month_detail_${month.monthKey}")
    ) {
        Column(
            modifier = Modifier.padding(11.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "DETALHE DO MÊS • ${month.monthLabel.uppercase()}",
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontFamily = RajdhaniFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.5.sp,
                            letterSpacing = 0.4.sp,
                            color = TextPrimary
                        )
                    )
                    Text(
                        text = "Recorte preservado: $periodLabel",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = TextSecondary,
                            fontSize = 9.sp
                        )
                    )
                }
                IconButton(
                    onClick = onClose,
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Fechar detalhe do mês",
                        tint = TextSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            Text(
                text = "${month.refuelCount} abastecimento(s) (${month.fullTankCount} cheio • ${month.partialCount} parcial) • ${Formatters.formatNumber(month.totalLiters, 2)} L • ${Formatters.formatCurrency(month.totalSpent)}",
                style = AutovexNumericTypography.tabularAmount.copy(
                    color = TextPrimary,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Medium
                )
            )
            month.averageDaysBetweenInMonth?.let { avg ->
                Text(
                    text = "Intervalo médio encerrado neste mês: ${formatDaysValue(avg)} (${month.intervalsEndingInMonthCount} intervalo(s))",
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = TextSecondary,
                        fontSize = 9.5.sp
                    )
                )
            }

            if (intervals.isEmpty()) {
                Text(
                    text = "Nenhum intervalo encerrado neste mês dentro do período selecionado.",
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = TextMuted,
                        fontSize = 9.5.sp
                    )
                )
            } else {
                intervals.asReversed().forEach { interval ->
                    IntervalListItemRow(
                        interval = interval,
                        accent = accent,
                        onClick = { onSelectInterval(interval) }
                    )
                }
            }
        }
    }
}

@Composable
private fun FamilyIntervalSummaryCard(
    stats: FuelFamilyIntervalStats,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val accent = remember(stats.family) { resolveTemporalFamilyAccent(stats.family) }
    val interaction = remember(stats.family) { MutableInteractionSource() }

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = blendDarkCrystalTint(accent, mix = if (isSelected) 0.28f else 0.16f, alpha = 0.78f),
        border = BorderStroke(
            width = if (isSelected) 1.25.dp else 0.85.dp,
            color = if (isSelected) accent.copy(alpha = 0.88f) else accent.copy(alpha = 0.40f)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
            .autovexPressScale(interaction)
            .clip(RoundedCornerShape(10.dp))
            .clickable(
                interactionSource = interaction,
                indication = ripple(color = accent.copy(alpha = 0.35f)),
                onClick = onClick
            )
            .testTag("refuel_freq_family_${stats.family.name.lowercase()}")
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(accent)
                    )
                    Column {
                        Text(
                            text = stats.displayName.uppercase(),
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontFamily = RajdhaniFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                letterSpacing = 0.4.sp,
                                color = TextPrimary
                            )
                        )
                        Text(
                            text = "${stats.intervalCount} intervalo(s) • Min ${formatDaysCompact(stats.minDays)} / Máx ${formatDaysCompact(stats.maxDays)}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = TextSecondary,
                                fontSize = 9.5.sp
                            )
                        )
                    }
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "Méd ${formatDaysCompact(stats.averageDays)}",
                        style = AutovexNumericTypography.kpiValue.copy(
                            fontSize = 12.5.sp,
                            color = TextPrimary
                        )
                    )
                    Text(
                        text = "Mediana ${formatDaysCompact(stats.medianDays)}",
                        style = AutovexNumericTypography.tabularAmount.copy(
                            fontWeight = FontWeight.Medium,
                            color = accent,
                            fontSize = 9.5.sp
                        )
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val distText = stats.distanceSummary.averageDistanceKm?.let {
                    "Km médio confiável: ${Formatters.formatNumber(it, 0)} km (${stats.distanceSummary.reliableIntervalsCount} int.)"
                } ?: "Km entre abast.: indisponível"
                Text(
                    text = distText,
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = TextSecondary,
                        fontSize = 9.5.sp
                    )
                )
                Text(
                    text = if (isSelected) "FECHAR ▲" else "INTERVALOS ▼",
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontFamily = RajdhaniFontFamily,
                        fontWeight = FontWeight.Bold,
                        color = if (isSelected) accent else TextMuted,
                        fontSize = 9.5.sp,
                        letterSpacing = 0.3.sp
                    )
                )
            }
        }
    }
}

@Composable
private fun FamilyIntervalsExpansionPanel(
    stats: FuelFamilyIntervalStats,
    periodLabel: String,
    onSelectInterval: (RefuelIntervalRecord) -> Unit
) {
    val accent = remember(stats.family) { resolveTemporalFamilyAccent(stats.family) }
    val activeSubtypes = remember(stats.subtypes) { stats.subtypes.filter { it.intervalCount > 0 } }

    Surface(
        shape = RoundedCornerShape(9.dp),
        color = Color(0x20000000),
        border = BorderStroke(0.75.dp, accent.copy(alpha = 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("refuel_freq_family_detail_${stats.family.name.lowercase()}")
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Text(
                text = "INTERVALOS DE ${stats.displayName.uppercase()} • $periodLabel",
                style = MaterialTheme.typography.labelLarge.copy(
                    fontFamily = RajdhaniFontFamily,
                    fontWeight = FontWeight.Bold,
                    color = accent,
                    fontSize = 10.5.sp,
                    letterSpacing = 0.4.sp
                )
            )

            if (activeSubtypes.size > 1) {
                activeSubtypes.forEach { subtype ->
                    Text(
                        text = "• ${subtype.displayName}: ${subtype.intervalCount} int. • média ${formatDaysCompact(subtype.averageDays)} • mediana ${formatDaysCompact(subtype.medianDays)}",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = TextSecondary,
                            fontSize = 9.5.sp
                        )
                    )
                }
                HorizontalDivider(color = Color(0x22FFFFFF))
            }

            stats.intervals.asReversed().forEach { interval ->
                IntervalListItemRow(
                    interval = interval,
                    accent = accent,
                    onClick = { onSelectInterval(interval) }
                )
            }
        }
    }
}

@Composable
private fun IntervalListItemRow(
    interval: RefuelIntervalRecord,
    accent: Color,
    onClick: () -> Unit
) {
    val interaction = remember(interval.id) { MutableInteractionSource() }
    val prevDate = Formatters.formatShortDate(interval.previousTimestampMs)
    val nextDate = Formatters.formatShortDate(interval.nextTimestampMs)

    Surface(
        shape = RoundedCornerShape(8.dp),
        color = blendDarkCrystalTint(accent, mix = 0.14f, alpha = 0.72f),
        border = BorderStroke(0.75.dp, Color(0x2EFFFFFF)),
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(
                interactionSource = interaction,
                indication = ripple(color = accent.copy(alpha = 0.35f)),
                onClick = onClick
            )
            .testTag("refuel_freq_interval_${interval.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = "$prevDate → $nextDate",
                    style = AutovexNumericTypography.tabularAmount.copy(
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary,
                        fontSize = 10.5.sp
                    )
                )
                val fuelDisplay = interval.nextFuelSubtype?.displayName ?: interval.nextFuelType.ifBlank { "Não classificado" }
                val tankTag = if (interval.nextIsFullTank) "Cheio" else "Parcial"
                Text(
                    text = "$fuelDisplay ($tankTag) • ${Formatters.formatNumber(interval.nextLiters, 2)} L • ${Formatters.formatCurrency(interval.nextTotalPrice)}",
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = TextSecondary,
                        fontSize = 9.5.sp
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = formatDaysCompact(interval.daysBetween),
                    style = AutovexNumericTypography.kpiValue.copy(
                        fontSize = 12.5.sp,
                        color = accent
                    )
                )
                Text(
                    text = interval.distanceKm?.let { "${Formatters.formatNumber(it, 0)} km" } ?: "km n/d",
                    style = AutovexNumericTypography.tabularAmount.copy(
                        fontWeight = FontWeight.Medium,
                        color = TextMuted,
                        fontSize = 9.sp
                    )
                )
            }
        }
    }
}

@Composable
private fun RefuelIntervalDetailDialog(
    interval: RefuelIntervalRecord,
    periodLabel: String,
    onDismiss: () -> Unit
) {
    val fuelTheme = LocalFuelVisualTheme.current
    val dateTimeFormatter = remember { SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.forLanguageTag("pt-BR")) }
    val prevDateTime = dateTimeFormatter.format(Date(interval.previousTimestampMs))
    val nextDateTime = dateTimeFormatter.format(Date(interval.nextTimestampMs))

    val odometerSummary = when (interval.odometerStatus) {
        IntervalOdometerStatus.VALID ->
            "${Formatters.formatNumber(interval.distanceKm ?: 0.0, 1)} km (${Formatters.formatNumber(interval.previousOdometer ?: 0.0, 0)} → ${Formatters.formatNumber(interval.nextOdometer ?: 0.0, 0)} km)"
        IntervalOdometerStatus.MISSING_ODOMETER ->
            "Não calculado (odômetro ausente em um dos registros)"
        IntervalOdometerStatus.EQUAL_ODOMETER ->
            "Não calculado (odômetros iguais nos dois registros)"
        IntervalOdometerStatus.REGRESSIVE_ODOMETER ->
            "Não calculado (odômetro regressivo entre registros)"
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "DETALHE DO INTERVALO",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = RajdhaniFontFamily,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    ),
                    modifier = Modifier.testTag("refuel_interval_detail_title")
                )
                Text(
                    text = "${formatDaysValue(interval.daysBetween)} decorridos • Período: $periodLabel",
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = fuelTheme.highlight,
                        fontSize = 10.sp
                    )
                )
            }
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.testTag("refuel_interval_detail_body")
            ) {
                // Abastecimento 1 (Anterior)
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color(0x18FFFFFF),
                    border = BorderStroke(0.75.dp, Color(0x2EFFFFFF)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = "ABASTECIMENTO ANTERIOR (#${interval.previousEntryId})",
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontFamily = RajdhaniFontFamily,
                                fontWeight = FontWeight.Bold,
                                color = fuelTheme.primary,
                                fontSize = 10.5.sp,
                                letterSpacing = 0.4.sp
                            )
                        )
                        Text(
                            text = "Data: $prevDateTime",
                            style = MaterialTheme.typography.bodySmall.copy(color = TextPrimary, fontSize = 11.sp)
                        )
                        Text(
                            text = "Combustível: ${interval.previousFuelType.ifBlank { "Não informado" }} • ${if (interval.previousIsFullTank) "Tanque Cheio" else "Parcial"}",
                            style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary, fontSize = 10.5.sp)
                        )
                        Text(
                            text = "Odômetro: ${interval.previousOdometer?.let { "${Formatters.formatNumber(it, 0)} km" } ?: "Ausente/Inválido"}",
                            style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary, fontSize = 10.5.sp)
                        )
                        if (interval.previousGasStation.isNotBlank()) {
                            Text(
                                text = "Posto: ${interval.previousGasStation}",
                                style = MaterialTheme.typography.bodySmall.copy(color = TextMuted, fontSize = 10.sp)
                            )
                        }
                    }
                }

                // Abastecimento 2 (Seguinte)
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color(0x18FFFFFF),
                    border = BorderStroke(0.75.dp, fuelTheme.primary.copy(alpha = 0.55f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = "ABASTECIMENTO SEGUINTE (#${interval.nextEntryId})",
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontFamily = RajdhaniFontFamily,
                                fontWeight = FontWeight.Bold,
                                color = fuelTheme.highlight,
                                fontSize = 10.5.sp,
                                letterSpacing = 0.4.sp
                            )
                        )
                        Text(
                            text = "Data: $nextDateTime",
                            style = MaterialTheme.typography.bodySmall.copy(color = TextPrimary, fontSize = 11.sp)
                        )
                        val familyText = interval.nextFuelFamily?.displayName ?: "Não classificada"
                        Text(
                            text = "Combustível: ${interval.nextFuelType.ifBlank { "Não informado" }} (Família: $familyText) • ${if (interval.nextIsFullTank) "Tanque Cheio" else "Parcial"}",
                            style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary, fontSize = 10.5.sp)
                        )
                        Text(
                            text = "Volume e Gasto: ${Formatters.formatNumber(interval.nextLiters, 2)} L • ${Formatters.formatCurrency(interval.nextTotalPrice)}",
                            style = MaterialTheme.typography.bodySmall.copy(color = TextPrimary, fontSize = 10.5.sp)
                        )
                        Text(
                            text = "Odômetro: ${interval.nextOdometer?.let { "${Formatters.formatNumber(it, 0)} km" } ?: "Ausente/Inválido"}",
                            style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary, fontSize = 10.5.sp)
                        )
                        if (interval.nextGasStation.isNotBlank()) {
                            Text(
                                text = "Posto: ${interval.nextGasStation}",
                                style = MaterialTheme.typography.bodySmall.copy(color = TextMuted, fontSize = 10.sp)
                            )
                        }
                    }
                }

                // Quilometragem entre registros
                Text(
                    text = "Distância entre registros: $odometerSummary",
                    style = AutovexNumericTypography.tabularAmount.copy(
                        color = TextPrimary,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium
                    )
                )
            }
        },
        confirmButton = {
            AutovexGlassActionButton(
                text = "FECHAR",
                onClick = onDismiss,
                accentColor = fuelTheme.primary,
                isPrimary = true
            )
        },
        containerColor = blendDarkCrystalTint(fuelTheme.primary, mix = 0.14f, alpha = 0.96f),
        shape = RoundedCornerShape(18.dp)
    )
}

private fun formatDaysValue(days: Double?): String {
    if (days == null || !days.isFinite()) return "--"
    val formatted = Formatters.formatNumber(days, 1)
    return if (days == 1.0) "$formatted dia" else "$formatted dias"
}

private fun formatDaysCompact(days: Double?): String {
    if (days == null || !days.isFinite()) return "--"
    return "${Formatters.formatNumber(days, 1)}d"
}

private fun resolveTemporalFamilyAccent(family: FuelFamily): Color {
    return when (family) {
        FuelFamily.GASOLINA -> FuelVisualTheme.fromFuelName("Gasolina Comum").primary
        FuelFamily.ETANOL -> FuelVisualTheme.fromFuelName("Etanol").primary
        FuelFamily.DIESEL -> FuelVisualTheme.fromFuelName("Diesel S10").primary
        FuelFamily.GNV -> FuelVisualTheme.fromFuelName("GNV").primary
        FuelFamily.OUTROS -> FuelVisualTheme.fromFuelName("Outros").primary
    }
}
