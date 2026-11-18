package com.example.features.financial

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CompareArrows
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.util.Formatters
import com.example.domain.model.CostCategoryGroup
import com.example.domain.model.CostCategorySlice
import com.example.domain.model.MonthlyCostEvolutionPoint
import com.example.domain.model.RealCostAnalysisReport
import com.example.domain.model.RealCostPeriodComparison
import com.example.domain.model.RealCostPeriodFilter
import com.example.ui.animations.AutovexChartMath
import com.example.ui.animations.autovexPressScale
import com.example.ui.animations.rememberAnimatedCounterText
import com.example.ui.charts.AutovexCinematicDonutChart
import com.example.ui.charts.AutovexCinematicHorizontalBar
import com.example.ui.charts.AutovexCinematicStackedAndLineChart
import com.example.ui.charts.CinematicDonutSegment
import com.example.ui.charts.CinematicStackedColumn
import com.example.ui.components.AutovexInsetField
import com.example.ui.components.AutovexMetallicPanel
import com.example.ui.theme.AutovexMotionTokens
import com.example.ui.theme.IndustrialOrange
import com.example.ui.theme.LocalMotionEnabled
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.StatusGreen
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
internal fun RealCostPeriodFilterBar(
    selectedPeriod: RealCostPeriodFilter,
    periodLabel: String,
    customStartMs: Long,
    customEndMs: Long,
    onSelectPeriod: (RealCostPeriodFilter) -> Unit,
    onPickStartDate: () -> Unit,
    onPickEndDate: () -> Unit
) {
    AutovexMetallicPanel(
        cutCornerSize = 10.dp,
        hasOrangeBottomGlow = false,
        hasRivets = false,
        testTag = "real_cost_period_filter_bar"
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "PERÍODO DE APURAÇÃO",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        color = IndustrialOrange
                    ),
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = periodLabel,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 10.sp,
                        color = NeonCyan
                    ),
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(start = 8.dp)
                )
            }

            val motionEnabled = LocalMotionEnabled.current
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(RealCostPeriodFilter.entries) { period ->
                    val selected = selectedPeriod == period
                    val interactionSource = remember(period) { MutableInteractionSource() }
                    val chipBg by animateColorAsState(
                        targetValue = if (selected) IndustrialOrange.copy(alpha = 0.25f) else Color(0xFF151B24),
                        animationSpec = if (motionEnabled) tween(AutovexMotionTokens.CHIP_STATE_MS) else snap(),
                        label = "real_cost_chip_bg"
                    )
                    Box(
                        modifier = Modifier
                            .testTag("real_cost_period_${period.name.lowercase()}")
                            .autovexPressScale(interactionSource)
                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            .clip(CutCornerShape(6.dp))
                            .background(chipBg)
                            .border(
                                width = if (selected) 1.5.dp else 1.dp,
                                color = if (selected) IndustrialOrange else Color(0xFF334154),
                                shape = CutCornerShape(6.dp)
                            )
                            .clickable(
                                interactionSource = interactionSource,
                                indication = ripple(color = IndustrialOrange.copy(alpha = 0.45f))
                            ) { onSelectPeriod(period) }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = period.label,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = FontFamily.Monospace,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                color = if (selected) Color.White else TextSecondary
                            )
                        )
                    }
                }
            }

            if (selectedPeriod == RealCostPeriodFilter.CUSTOM) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CustomDateButton(
                        label = "Data Inicial",
                        dateStr = Formatters.formatShortDate(customStartMs),
                        onClick = onPickStartDate,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("btn_real_cost_custom_start")
                    )
                    CustomDateButton(
                        label = "Data Final",
                        dateStr = Formatters.formatShortDate(customEndMs),
                        onClick = onPickEndDate,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("btn_real_cost_custom_end")
                    )
                }
            }
        }
    }
}

@Composable
private fun CustomDateButton(
    label: String,
    dateStr: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .defaultMinSize(minHeight = 48.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0xFF10151D))
            .border(1.dp, Color(0xFF334154), RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column {
            Text(label, style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp, color = TextMuted))
            Text(
                dateStr,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )
            )
        }
        Icon(Icons.Filled.CalendarToday, contentDescription = label, tint = IndustrialOrange, modifier = Modifier.size(16.dp))
    }
}

@Composable
internal fun ThreePartCostSeparationPanel(
    analysis: RealCostAnalysisReport
) {
    val periodCostPerKmText = rememberAnimatedCounterText(
        targetValue = analysis.periodCostPerKm,
        nullFallback = "Dados insuficientes"
    ) { "R$ ${Formatters.formatNumber(it, 2)}/km" }
    val periodPaidTotalText = rememberAnimatedCounterText(analysis.periodTotalPaid) {
        Formatters.formatCurrency(it)
    }
    val accumulatedPaidTotalText = rememberAnimatedCounterText(analysis.accumulatedPaidTotal) {
        Formatters.formatCurrency(it)
    }
    val periodAssocPaidText = rememberAnimatedCounterText(analysis.periodAssociatedPaidTotal) {
        Formatters.formatCurrency(it)
    }
    val unassocPlusPending = analysis.unassociatedPaidTotal + analysis.periodPendingTotal
    val unassocPlusPendingText = rememberAnimatedCounterText(unassocPlusPending) {
        Formatters.formatCurrency(it)
    }

    AutovexMetallicPanel(
        cutCornerSize = 10.dp,
        hasOrangeBottomGlow = true,
        testTag = "financial_real_cost_panel"
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            // Bloco Principal: Custo por KM no período selecionado vs Acumulado
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Top
            ) {
                val periodKmFontSize = when {
                    analysis.periodCostPerKm == null -> 13.5.sp
                    periodCostPerKmText.length >= 13 -> 15.sp
                    else -> 18.5.sp
                }
                AutovexInsetField(
                    modifier = Modifier.weight(1.15f),
                    cutCornerSize = 6.dp,
                    accentColor = NeonCyan,
                    hasAccentSeam = true,
                    contentPadding = PaddingValues(horizontal = 9.dp, vertical = 8.dp)
                ) {
                    Column {
                        Text(
                            text = "CUSTO REAL / KM (${analysis.periodFilter.label.uppercase()})",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = FontFamily.Monospace,
                                color = NeonCyan,
                                fontSize = 9.sp
                            ),
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = periodCostPerKmText,
                            style = if (analysis.periodCostPerKm != null) {
                                MaterialTheme.typography.headlineSmall.copy(
                                    fontSize = periodKmFontSize,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Black,
                                    color = NeonCyan
                                )
                            } else {
                                MaterialTheme.typography.titleMedium.copy(
                                    fontSize = periodKmFontSize,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFFFFB800)
                                )
                            },
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("txt_real_cost_per_km")
                        )
                        Text(
                            text = if (analysis.periodHasSufficientData) {
                                "Base: ${Formatters.formatCurrency(analysis.periodAssociatedPaidTotal)} em ${Formatters.formatNumber(analysis.periodDrivenKm, 0)} km"
                            } else {
                                "${analysis.periodOdometerPointsCount} leitura(s) de odômetro no recorte"
                            },
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp, color = TextSecondary),
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                val paidFontSize = when {
                    periodPaidTotalText.length >= 13 -> 13.5.sp
                    periodPaidTotalText.length >= 10 -> 15.5.sp
                    else -> 17.5.sp
                }
                AutovexInsetField(
                    modifier = Modifier.weight(0.85f),
                    cutCornerSize = 6.dp,
                    accentColor = IndustrialOrange,
                    hasAccentSeam = true,
                    contentPadding = PaddingValues(horizontal = 9.dp, vertical = 8.dp),
                    contentAlignment = Alignment.TopEnd
                ) {
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "PAGO NO PERÍODO",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = FontFamily.Monospace,
                                color = TextMuted,
                                fontSize = 9.sp
                            ),
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = periodPaidTotalText,
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontSize = paidFontSize,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Black,
                                color = TextPrimary
                            ),
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("txt_period_paid_total")
                        )
                    }
                }
            }

            if (!analysis.periodHasSufficientData && analysis.periodInsufficientReason != null) {
                AutovexInsetField(
                    modifier = Modifier.fillMaxWidth(),
                    cutCornerSize = 6.dp,
                    accentColor = Color(0xFFFFB800),
                    hasAccentSeam = true,
                    contentPadding = PaddingValues(10.dp),
                    testTag = "box_insufficient_cost_per_km"
                ) {
                    Row(
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Warning,
                            contentDescription = "Aviso",
                            tint = Color(0xFFFFB800),
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = analysis.periodInsufficientReason,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontSize = 10.5.sp,
                                color = Color(0xFFFFE0A3)
                            )
                        )
                    }
                }
            }

            // Separação explícita das 3 grandezas exigidas na Etapa 6
            AutovexInsetField(
                modifier = Modifier.fillMaxWidth(),
                cutCornerSize = 6.dp,
                accentColor = IndustrialOrange,
                hasAccentSeam = true,
                contentPadding = PaddingValues(10.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "SEPARAÇÃO DE CONTROLE FINANCEIRO",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            color = IndustrialOrange,
                            fontSize = 9.5.sp
                        ),
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )

                    SeparationRow(
                        title = "1. Acumulado desde início confiável",
                        value = accumulatedPaidTotalText,
                        detail = analysis.accumulatedCostPerKm?.let { cKm ->
                            "R$ ${Formatters.formatNumber(cKm, 2)}/km em ${Formatters.formatNumber(analysis.accumulatedDrivenKm, 0)} km"
                        } ?: (analysis.accumulatedInsufficientReason ?: "Aguardando >= 2 leituras de odômetro"),
                        accent = StatusGreen,
                        valueTestTag = "txt_total_vehicle_cost"
                    )

                    SeparationRow(
                        title = "2. Associado ao odômetro no período",
                        value = periodAssocPaidText,
                        detail = if (analysis.periodHasSufficientData) {
                            "${Formatters.formatNumber(analysis.periodDrivenKm, 0)} km reais • R$ ${Formatters.formatNumber(analysis.periodCostPerKm!!, 2)}/km"
                        } else {
                            "Sem intervalo de odômetro compatível neste recorte"
                        },
                        accent = NeonCyan,
                        valueTestTag = "txt_period_associated_cost"
                    )

                    SeparationRow(
                        title = "3. Fora de intervalo / Pendentes",
                        value = unassocPlusPendingText,
                        detail = buildString {
                            append("Sem km seguro: ${Formatters.formatCurrency(analysis.unassociatedPaidTotal)} (${analysis.unassociatedPaidCount})")
                            if (analysis.periodPendingTotal > 0.0 || analysis.periodPendingCount > 0) {
                                append(" • Pendentes: ${Formatters.formatCurrency(analysis.periodPendingTotal)} (${analysis.periodPendingCount})")
                            }
                        },
                        accent = if (unassocPlusPending > 0.0) Color(0xFFFFB800) else TextMuted,
                        valueTestTag = "txt_unassociated_cost"
                    )
                }
            }
        }
    }
}

@Composable
private fun SeparationRow(
    title: String,
    value: String,
    detail: String,
    accent: Color,
    valueTestTag: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = TextPrimary
                ),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = detail,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 9.5.sp,
                    color = TextMuted
                )
            )
        }
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium.copy(
                fontSize = if (value.length >= 12) 11.sp else 12.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Black,
                color = accent
            ),
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.testTag(valueTestTag)
        )
    }
}

@Composable
internal fun CategoryShareAndDonutPanel(
    analysis: RealCostAnalysisReport
) {
    AutovexMetallicPanel(
        cutCornerSize = 10.dp,
        hasOrangeBottomGlow = false,
        testTag = "real_cost_breakdown_panel"
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Filled.PieChart,
                    contentDescription = "Distribuição de custos",
                    tint = IndustrialOrange,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                    Text(
                        text = "DISTRIBUIÇÃO POR CATEGORIA",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Black,
                            color = TextPrimary
                        )
                    )
                    Text(
                        text = "Participação real de Combustível, Manutenção e Outras Despesas",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, color = TextMuted)
                    )
                }
            }

            // 3 grandes grupos
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PillarTile(
                    label = "COMBUSTÍVEL",
                    amount = analysis.periodFuelPaid,
                    sharePct = analysis.fuelSharePercent,
                    accent = Color(0xFFFF7A00),
                    modifier = Modifier.weight(1f)
                )
                PillarTile(
                    label = "MANUTENÇÃO",
                    amount = analysis.periodMaintenancePaid,
                    sharePct = analysis.maintenanceSharePercent,
                    accent = NeonCyan,
                    modifier = Modifier.weight(1f)
                )
                PillarTile(
                    label = "OUTRAS DESP.",
                    amount = analysis.periodOtherManualPaid,
                    sharePct = analysis.otherSharePercent,
                    accent = Color(0xFFFFB800),
                    modifier = Modifier.weight(1f)
                )
            }

            // Subdivisão Preventiva vs Corretiva quando houver manutenção
            if (analysis.periodMaintenancePaid > 0.0) {
                AutovexInsetField(
                    modifier = Modifier.fillMaxWidth(),
                    cutCornerSize = 5.dp,
                    accentColor = NeonCyan,
                    hasAccentSeam = true,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Preventiva: ${Formatters.formatCurrency(analysis.periodPreventiveMaintenancePaid)}",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp, color = StatusGreen),
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Corretiva: ${Formatters.formatCurrency(analysis.periodCorrectiveMaintenancePaid)}",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp, color = Color(0xFFFF6E6E)),
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (analysis.periodOtherServicesMaintenancePaid > 0.0) {
                            Text(
                                text = "Outros serv.: ${Formatters.formatCurrency(analysis.periodOtherServicesMaintenancePaid)}",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp, color = NeonCyan),
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // Categoria que mais contribui para o custo
            analysis.topCostCategory?.let { top ->
                AutovexInsetField(
                    modifier = Modifier.fillMaxWidth(),
                    cutCornerSize = 6.dp,
                    accentColor = IndustrialOrange,
                    hasAccentSeam = true,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                    testTag = "badge_top_cost_category"
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "MAIOR IMPACTO NO CUSTO",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 9.sp,
                                    color = IndustrialOrange
                                ),
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${top.label} (${top.entriesCount} lanç.)",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    color = TextPrimary
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = Formatters.formatCurrency(top.amount),
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Black,
                                    color = IndustrialOrange
                                ),
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${Formatters.formatNumber(top.sharePercent, 1)}% do total pago",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp, color = TextSecondary),
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // Gráfico Donut Cinematográfico Interativo + Barras Proporcionais Escalonadas
            if (analysis.periodTotalPaid <= 0.0) {
                Text(
                    text = "Sem pagamentos registrados no período para exibir distribuição.",
                    style = MaterialTheme.typography.bodySmall.copy(color = TextMuted, fontSize = 11.sp)
                )
            } else {
                val exactShares = remember(
                    analysis.periodFuelPaid,
                    analysis.periodMaintenancePaid,
                    analysis.periodOtherManualPaid
                ) {
                    AutovexChartMath.computeExactPercentShares(
                        listOf(
                            analysis.periodFuelPaid,
                            analysis.periodMaintenancePaid,
                            analysis.periodOtherManualPaid
                        )
                    )
                }
                val donutSegments = remember(
                    analysis.periodFuelPaid,
                    analysis.periodMaintenancePaid,
                    analysis.periodOtherManualPaid
                ) {
                    listOf(
                        CinematicDonutSegment("fuel", "Comb.", analysis.periodFuelPaid, Color(0xFFFF7A00)),
                        CinematicDonutSegment("maint", "Manut.", analysis.periodMaintenancePaid, Color(0xFF00E5FF)),
                        CinematicDonutSegment("other", "Outras", analysis.periodOtherManualPaid, Color(0xFFFFB800))
                    )
                }
                var selectedDonutKey by remember { mutableStateOf<String?>(null) }
                val selectedSegmentIndex = donutSegments.indexOfFirst { it.key == selectedDonutKey }
                val centerLabel = if (selectedSegmentIndex in donutSegments.indices) {
                    donutSegments[selectedSegmentIndex].label.uppercase()
                } else {
                    "TOTAL"
                }
                val centerValue = if (selectedSegmentIndex in exactShares.indices) {
                    "${Formatters.formatNumber(exactShares[selectedSegmentIndex], 1)}%"
                } else {
                    "100%"
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    AutovexCinematicDonutChart(
                        segments = donutSegments,
                        size = 110.dp,
                        strokeWidth = 18.dp,
                        selectedKey = selectedDonutKey,
                        onSegmentTap = { seg ->
                            selectedDonutKey = if (selectedDonutKey == seg.key) null else seg.key
                        },
                        centerContent = {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = centerLabel,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 8.sp,
                                        fontFamily = FontFamily.Monospace,
                                        color = TextMuted
                                    ),
                                    textAlign = TextAlign.Center
                                )
                                Text(
                                    text = centerValue,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontSize = 11.sp,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Black,
                                        color = TextPrimary
                                    ),
                                    textAlign = TextAlign.Center
                                )
                            }
                        },
                        modifier = Modifier.testTag("canvas_cost_distribution_donut")
                    )

                    val topSlices = analysis.granularCategories.take(5)
                    val sliceRevealKey = remember(topSlices) { topSlices.map { "${it.label}:${it.sharePercent}" } }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        topSlices.forEachIndexed { idx, slice ->
                            GranularSliceBar(
                                slice = slice,
                                index = idx,
                                totalCount = topSlices.size,
                                revealKey = sliceRevealKey
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PillarTile(
    label: String,
    amount: Double,
    sharePct: Double,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val animatedAmountText = rememberAnimatedCounterText(amount) { Formatters.formatCurrency(it) }
    val animatedShareText = rememberAnimatedCounterText(sharePct) { "${Formatters.formatNumber(it, 1)}%" }

    val amountFontSize = when {
        animatedAmountText.length >= 12 -> 9.sp
        animatedAmountText.length >= 9 -> 10.sp
        else -> 11.sp
    }
    AutovexInsetField(
        modifier = modifier,
        cutCornerSize = 6.dp,
        accentColor = accent,
        hasAccentSeam = true,
        contentPadding = PaddingValues(horizontal = 7.dp, vertical = 7.dp)
    ) {
        Column {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 8.sp,
                    fontFamily = FontFamily.Monospace,
                    color = TextMuted
                ),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = animatedAmountText,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontSize = amountFontSize,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Black,
                    color = accent
                ),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = animatedShareText,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp, color = TextSecondary),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun GranularSliceBar(
    slice: CostCategorySlice,
    index: Int,
    totalCount: Int,
    revealKey: Any?
) {
    val barColor = when (slice.group) {
        CostCategoryGroup.FUEL -> Color(0xFFFF7A00)
        CostCategoryGroup.MAINTENANCE -> NeonCyan
        CostCategoryGroup.OTHER -> Color(0xFFFFB800)
    }
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = slice.label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp, color = TextPrimary),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = "${Formatters.formatNumber(slice.sharePercent, 0)}%",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 9.5.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    color = barColor
                )
            )
        }
        AutovexCinematicHorizontalBar(
            fraction = (slice.sharePercent / 100.0).toFloat().coerceIn(0.03f, 1f),
            color = barColor,
            index = index,
            totalCount = totalCount,
            revealKey = revealKey,
            height = 6.dp
        )
    }
}

@Composable
internal fun PeriodComparisonPanel(
    comparison: RealCostPeriodComparison
) {
    val deltaUp = comparison.deltaAmount > 0.0
    val deltaColor = when {
        !comparison.previousHasData -> TextMuted
        deltaUp -> Color(0xFFFF7A00)
        comparison.deltaAmount < 0.0 -> StatusGreen
        else -> NeonCyan
    }

    AutovexMetallicPanel(
        cutCornerSize = 10.dp,
        hasOrangeBottomGlow = false,
        testTag = "real_cost_comparison_panel"
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.CompareArrows,
                    contentDescription = "Comparativo de períodos",
                    tint = NeonCyan,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = comparison.comparisonTitle.uppercase(),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Black,
                        color = NeonCyan
                    )
                )
            }

            val currentPaidText = rememberAnimatedCounterText(comparison.currentTotalPaid) {
                Formatters.formatCurrency(it)
            }
            val previousPaidText = rememberAnimatedCounterText(comparison.previousTotalPaid) {
                Formatters.formatCurrency(it)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val cmpFontSize = if (currentPaidText.length >= 11 || previousPaidText.length >= 11) 12.sp else 13.5.sp
                AutovexInsetField(
                    modifier = Modifier.weight(1f),
                    cutCornerSize = 5.dp,
                    accentColor = NeonCyan,
                    hasAccentSeam = true,
                    contentPadding = PaddingValues(horizontal = 7.dp, vertical = 6.dp)
                ) {
                    Column {
                        Text(
                            "Período atual",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, color = TextMuted),
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = currentPaidText,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontSize = cmpFontSize,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Black,
                                color = TextPrimary
                            ),
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                        comparison.currentCostPerKm?.let {
                            Text(
                                text = "R$ ${Formatters.formatNumber(it, 2)}/km",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp, color = NeonCyan),
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                AutovexInsetField(
                    modifier = Modifier.weight(0.85f),
                    cutCornerSize = 5.dp,
                    accentColor = deltaColor,
                    hasAccentSeam = true,
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        if (comparison.previousHasData && comparison.deltaPercent != null) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = if (deltaUp) Icons.AutoMirrored.Filled.TrendingUp else Icons.AutoMirrored.Filled.TrendingDown,
                                    contentDescription = null,
                                    tint = deltaColor,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(3.dp))
                                Text(
                                    text = Formatters.formatSignedPercent(comparison.deltaPercent),
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontSize = 11.5.sp,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Black,
                                        color = deltaColor
                                    ),
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                text = (if (comparison.deltaAmount >= 0) "+" else "") + Formatters.formatCurrency(comparison.deltaAmount),
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, color = deltaColor),
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        } else {
                            Text(
                                text = "Sem base",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp, color = TextMuted),
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                AutovexInsetField(
                    modifier = Modifier.weight(1f),
                    cutCornerSize = 5.dp,
                    accentColor = Color(0xFF7D91AA),
                    hasAccentSeam = true,
                    contentPadding = PaddingValues(horizontal = 7.dp, vertical = 6.dp),
                    contentAlignment = Alignment.TopEnd
                ) {
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            "Período anterior",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, color = TextMuted),
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = previousPaidText,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontSize = cmpFontSize,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                color = TextSecondary
                            ),
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                        comparison.previousCostPerKm?.let {
                            Text(
                                text = "R$ ${Formatters.formatNumber(it, 2)}/km",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp, color = TextMuted),
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            comparison.costPerKmDeltaPercent?.let { cKmPct ->
                Text(
                    text = "Variação no custo/km equivalente: ${Formatters.formatSignedPercent(cKmPct)}",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, color = TextSecondary)
                )
            }
        }
    }
}

@Composable
internal fun MonthlyCostEvolutionPanel(
    points: List<MonthlyCostEvolutionPoint>
) {
    val fuelColor = Color(0xFFFF7A00)
    val maintColor = Color(0xFF00E5FF)
    val otherColor = Color(0xFFFFB800)
    val cumulativeColor = StatusGreen

    AutovexMetallicPanel(
        cutCornerSize = 10.dp,
        hasOrangeBottomGlow = false,
        testTag = "financial_monthly_panel"
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ShowChart,
                    contentDescription = "Evolução mensal do custo",
                    tint = IndustrialOrange,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                    Text(
                        text = "EVOLUÇÃO MENSAL & ACUMULADO",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Black,
                            color = IndustrialOrange
                        )
                    )
                    Text(
                        text = "Gasto mensal empilhado por categoria e curva acumulada no período",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, color = TextMuted)
                    )
                }
            }

            if (points.isEmpty()) {
                Text(
                    text = "Nenhum gasto pago registrado neste recorte para consolidação mensal.",
                    style = MaterialTheme.typography.bodySmall.copy(color = TextMuted, fontSize = 11.sp)
                )
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    LegendDot(fuelColor, "Comb.")
                    LegendDot(maintColor, "Manut.")
                    LegendDot(otherColor, "Outras")
                    LegendDot(cumulativeColor, "Acumulado")
                }

                val stackedColumns = remember(points) {
                    points.map { pt ->
                        CinematicStackedColumn(
                            label = pt.label,
                            segments = listOf(
                                pt.fuelPaid to fuelColor,
                                pt.totalMaintenancePaid to maintColor,
                                pt.otherManualPaid to otherColor
                            ),
                            lineOverlayValue = pt.cumulativePaid
                        )
                    }
                }

                AutovexCinematicStackedAndLineChart(
                    columns = stackedColumns,
                    lineColor = cumulativeColor,
                    height = 148.dp,
                    canvasTestTag = "canvas_monthly_cost_evolution"
                )

                // Tabela enxuta dos meses recentes (apenas linhas textuais em baixo relevo — gráfico acima intacto)
                points.asReversed().take(6).forEach { row ->
                    AutovexInsetField(
                        modifier = Modifier.fillMaxWidth(),
                        cutCornerSize = 5.dp,
                        accentColor = NeonCyan,
                        hasAccentSeam = true,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 7.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = row.label,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                        color = TextPrimary
                                    ),
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "Comb: ${Formatters.formatCurrency(row.fuelPaid)} • Manut: ${Formatters.formatCurrency(row.totalMaintenancePaid)} • Outras: ${Formatters.formatCurrency(row.otherManualPaid)}",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 9.5.sp,
                                        color = TextMuted
                                    )
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = Formatters.formatCurrency(row.totalPaid),
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Black,
                                        color = NeonCyan
                                    ),
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                                row.monthCostPerKm?.let { mKm ->
                                    Text(
                                        text = "R$ ${Formatters.formatNumber(mKm, 2)}/km",
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, color = StatusGreen),
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp, color = TextSecondary)
        )
    }
}

@Composable
internal fun UnassociatedAndMethodologyPanel(
    analysis: RealCostAnalysisReport
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (analysis.unassociatedItems.isNotEmpty()) {
            AutovexMetallicPanel(
                cutCornerSize = 10.dp,
                hasOrangeBottomGlow = false,
                testTag = "real_cost_unassociated_panel"
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "GASTOS SEM ASSOCIAÇÃO SEGURA À QUILOMETRAGEM / PENDENTES",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Black,
                            color = Color(0xFFFFB800)
                        )
                    )
                    analysis.unassociatedItems.take(8).forEach { item ->
                        AutovexInsetField(
                            modifier = Modifier.fillMaxWidth(),
                            cutCornerSize = 5.dp,
                            accentColor = if (item.isPaid) Color(0xFFFFB800) else Color(0xFFFF6E6E),
                            hasAccentSeam = true,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 7.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                    Text(
                                        text = "${item.title} (${item.categoryLabel})",
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = TextPrimary
                                        ),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${Formatters.formatShortDate(item.timestamp)} • ${item.reason.label}",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontSize = 9.5.sp,
                                            color = TextMuted
                                        )
                                    )
                                }
                                Text(
                                    text = Formatters.formatCurrency(item.amount),
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                        color = if (item.isPaid) Color(0xFFFFB800) else Color(0xFFFF6E6E)
                                    ),
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        AutovexMetallicPanel(
            cutCornerSize = 10.dp,
            hasOrangeBottomGlow = false,
            testTag = "real_cost_methodology_panel"
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.Info,
                        contentDescription = "Metodologia",
                        tint = NeonCyan,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "METODOLOGIA & INTEGRIDADE DO CUSTO REAL",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            color = NeonCyan
                        )
                    )
                }
                AutovexInsetField(
                    modifier = Modifier.fillMaxWidth(),
                    cutCornerSize = 5.dp,
                    accentColor = NeonCyan,
                    hasAccentSeam = true,
                    contentPadding = PaddingValues(horizontal = 9.dp, vertical = 7.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        analysis.methodologyNotes.forEach { note ->
                            Text(
                                text = "• $note",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 10.sp,
                                    color = TextSecondary
                                )
                            )
                        }
                    }
                }
            }
        }
    }
}
