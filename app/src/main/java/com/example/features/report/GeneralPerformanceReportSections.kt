package com.example.features.report

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.automirrored.filled.CompareArrows
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.automirrored.filled.TrendingFlat
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.util.Formatters
import com.example.domain.model.ChartDataPoint
import com.example.domain.model.CostCategoryGroup
import com.example.domain.model.GeneralReportComparisonMode
import com.example.domain.model.GeneralReportFinancialSection
import com.example.domain.model.GeneralReportFuelSection
import com.example.domain.model.GeneralReportFuelSummary
import com.example.domain.model.GeneralReportInsight
import com.example.domain.model.GeneralReportInsightSeverity
import com.example.domain.model.GeneralReportMaintenanceSection
import com.example.domain.model.GeneralReportPeriod
import com.example.domain.model.GeneralReportPeriodComparison
import com.example.domain.model.GeneralReportTollSection
import com.example.domain.model.MonthlyCostEvolutionPoint
import com.example.features.charts.FilterChipButton
import com.example.features.charts.LineChartPanel
import com.example.features.charts.SummaryBadgeCard
import com.example.ui.charts.AutovexCinematicHorizontalBar
import com.example.ui.charts.AutovexCinematicStackedAndLineChart
import com.example.ui.charts.CinematicStackedColumn
import com.example.ui.charts.CrystalGaugeStyle
import com.example.ui.charts.CrystalRadialGauge
import com.example.ui.components.rememberAutovexAnimatedNumericText
import com.example.ui.components.AutovexGlassActionButton
import com.example.ui.components.AutovexInsetField
import com.example.ui.components.AutovexMetallicPanel
import com.example.ui.components.opticalLiquidGlassInset
import com.example.ui.components.opticalLiquidGlassSurface
import com.example.ui.theme.OrbitronFontFamily
import com.example.ui.theme.LocalFuelVisualTheme
import com.example.ui.theme.OxaniumFontFamily
import com.example.ui.theme.RajdhaniFontFamily
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusGreen
import com.example.ui.theme.StatusRed
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
internal fun ReportSectionHeader(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = TextPrimary,
                modifier = Modifier.size(19.dp)
            )
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = RajdhaniFontFamily,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary,
                        fontSize = 13.sp
                    ),
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = TextSecondary,
                        fontSize = 10.sp
                    ),
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (actionLabel != null && onActionClick != null) {
            AutovexGlassActionButton(
                text = actionLabel,
                onClick = onActionClick,
                accentColor = accent,
                minHeight = 44.dp
            )
        }
    }
}

@Composable
internal fun ReportInsightsPanel(insights: List<GeneralReportInsight>) {
    val fuelTheme = LocalFuelVisualTheme.current
    AutovexMetallicPanel(
        cutCornerSize = 10.dp,
        hasOrangeBottomGlow = false,
        testTag = "report_insights_panel"
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ReportSectionHeader(
                title = "SÍNTESE EXECUTIVA OFFLINE",
                subtitle = "Leitura objetiva baseada exclusivamente nos registros reais",
                icon = Icons.Filled.Info,
                accent = fuelTheme.primary
            )
            insights.forEach { insight ->
                val accent = when (insight.severity) {
                    GeneralReportInsightSeverity.POSITIVE -> StatusGreen
                    GeneralReportInsightSeverity.ATTENTION -> StatusAmber
                    GeneralReportInsightSeverity.INFO -> fuelTheme.primary
                }
                AutovexInsetField(
                    modifier = Modifier.fillMaxWidth(),
                    cutCornerSize = 6.dp,
                    accentColor = accent,
                    hasAccentSeam = true,
                    contentPadding = PaddingValues(10.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            text = insight.title,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary
                            )
                        )
                        Text(
                            text = insight.description,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontSize = 11.sp,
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
internal fun ReportFuelConsumptionSectionCard(
    section: GeneralReportFuelSection,
    onOpenFuelModule: () -> Unit
) {
    val fuelTheme = LocalFuelVisualTheme.current
    AutovexMetallicPanel(
        cutCornerSize = 10.dp,
        hasOrangeBottomGlow = true,
        testTag = "report_fuel_section"
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            ReportSectionHeader(
                title = "2. COMBUSTÍVEL & CONSUMO",
                subtitle = "Separação estrita por tipo de combustível (mínimo 3 ciclos puros)",
                icon = Icons.Filled.LocalGasStation,
                accent = fuelTheme.primary,
                actionLabel = "ABRIR ➔",
                onActionClick = onOpenFuelModule
            )

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SummaryBadgeCard(
                    label = "ABASTECIMENTOS",
                    value = "${section.totalRefuelsCount}",
                    accent = fuelTheme.highlight,
                    modifier = Modifier.weight(1f)
                )
                SummaryBadgeCard(
                    label = "LITROS",
                    value = Formatters.formatLiters(section.totalLiters),
                    accent = fuelTheme.primary,
                    modifier = Modifier.weight(1f)
                )
                SummaryBadgeCard(
                    label = "TOTAL PAGO",
                    value = Formatters.formatCurrency(section.totalFuelPaid),
                    accent = fuelTheme.secondary,
                    modifier = Modifier.weight(1.2f)
                )
            }

            if (section.fuelSummaries.isEmpty()) {
                ReportEmptyBox("Nenhum abastecimento ou ciclo fechado encontrado neste recorte.")
            } else {
                section.fuelSummaries.forEach { summary ->
                    FuelSummaryBlock(summary = summary)
                }
            }

            if (section.excludedMixedCyclesCount > 0 || section.openPartialFillsCount > 0) {
                Text(
                    text = "Transparência: ${section.excludedMixedCyclesCount} ciclo(s) misto(s) excluído(s) das médias por combustível; ${section.openPartialFillsCount} abastecimento(s) parcial(is) em aberto.",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, color = TextMuted)
                )
            }
        }
    }
}

@Composable
private fun FuelSummaryBlock(summary: GeneralReportFuelSummary) {
    val fuelTheme = LocalFuelVisualTheme.current
    val sentimentColor = when (summary.trendSentiment) {
        GeneralReportInsightSeverity.POSITIVE -> StatusGreen
        GeneralReportInsightSeverity.ATTENTION -> StatusAmber
        GeneralReportInsightSeverity.INFO -> fuelTheme.primary
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .opticalLiquidGlassSurface(cornerRadius = 14.dp, accentColor = sentimentColor)
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = summary.fuelName,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = RajdhaniFontFamily,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                ),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Surface(
                color = sentimentColor.copy(alpha = 0.22f),
                shape = RoundedCornerShape(6.dp),
                border = BorderStroke(1.dp, sentimentColor.copy(alpha = 0.65f))
            ) {
                Text(
                    text = summary.trendLabel,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    ),
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SummaryBadgeCard(
                label = "MÉDIA DO PERÍODO",
                value = summary.periodAvgKmPerLiter?.let { "${Formatters.formatNumber(it, 2)} km/L" } ?: "Indisponível",
                accent = if (summary.isSampleReliable) fuelTheme.primary else StatusAmber,
                modifier = Modifier.weight(1f)
            )
            SummaryBadgeCard(
                label = "CUSTO COMB./KM",
                value = summary.avgCycleCostPerKm?.let { "R$ ${Formatters.formatNumber(it, 2)}/km" } ?: "Indisponível",
                accent = fuelTheme.highlight,
                modifier = Modifier.weight(1f)
            )
        }

        AutovexInsetField(
            modifier = Modifier.fillMaxWidth(),
            cutCornerSize = 6.dp,
            accentColor = sentimentColor,
            hasAccentSeam = false,
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(
                        text = rememberAutovexAnimatedNumericText("Ciclos puros: ${summary.validCyclesCount} (${Formatters.formatNumber(summary.totalCycleDistanceKm, 0)} km)"),
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, color = TextSecondary),
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = summary.avgPricePerLiter?.let { "Preço médio R$ ${Formatters.formatNumber(it, 2)}/L" } ?: "",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, color = TextSecondary),
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Text(
                    text = summary.reliabilityNote,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 10.sp,
                        color = TextSecondary
                    )
                )
            }
        }

        if (summary.cyclePoints.size >= 2) {
            LineChartPanel(
                title = "CURVA DE RENDIMENTO • ${summary.fuelName.uppercase()}",
                subtitle = "Ciclos homogêneos no recorte",
                icon = Icons.Filled.Speed,
                accentColor = fuelTheme.primary,
                points = summary.cyclePoints,
                valueFormatter = { "${Formatters.formatNumber(it, 2)} km/L" },
                legendText = "km/L por ciclo",
                emptyMessage = "",
                testTag = "report_fuel_chart_${summary.fuelKey}"
            )
        }
    }
}

@Composable
internal fun ReportFinancialSectionCard(
    section: GeneralReportFinancialSection,
    onOpenFinancialModule: () -> Unit
) {
    val fuelTheme = LocalFuelVisualTheme.current
    AutovexMetallicPanel(
        cutCornerSize = 10.dp,
        hasOrangeBottomGlow = false,
        testTag = "report_financial_section"
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            ReportSectionHeader(
                title = "3. FINANCEIRO & CUSTO REAL",
                subtitle = "Apenas valores pagos • Zero dupla contagem de manutenção ou pedágio",
                icon = Icons.Filled.MonetizationOn,
                accent = fuelTheme.primary,
                actionLabel = "ABRIR ➔",
                onActionClick = onOpenFinancialModule
            )

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SummaryBadgeCard(
                    label = "TOTAL PAGO PERÍODO",
                    value = Formatters.formatCurrency(section.periodTotalPaid),
                    accent = fuelTheme.primary,
                    modifier = Modifier.weight(1f)
                )
                SummaryBadgeCard(
                    label = "CUSTO REAL / KM",
                    value = section.periodCostPerKm?.let { "R$ ${Formatters.formatNumber(it, 2)}/km" } ?: "Indisponível",
                    accent = fuelTheme.highlight,
                    modifier = Modifier.weight(1f)
                )
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SummaryBadgeCard(
                    label = "ACUMULADO HIST.",
                    value = Formatters.formatCurrency(section.accumulatedTotalPaid),
                    accent = fuelTheme.secondary,
                    modifier = Modifier.weight(1f)
                )
                SummaryBadgeCard(
                    label = "R$/KM ACUMULADO",
                    value = section.accumulatedCostPerKm?.let { "R$ ${Formatters.formatNumber(it, 2)}/km" } ?: "Indisponível",
                    accent = StatusGreen,
                    modifier = Modifier.weight(1f)
                )
            }

            if (section.periodInsufficientReason != null && section.periodCostPerKm == null) {
                Text(
                    text = section.periodInsufficientReason,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, color = TextSecondary)
                )
            }

            if (section.categorySlices.isEmpty()) {
                ReportEmptyBox("Nenhum lançamento financeiro operacional pago neste recorte.")
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    section.categorySlices.forEach { slice ->
                        val barColor = when (slice.group) {
                            CostCategoryGroup.FUEL -> fuelTheme.primary
                            CostCategoryGroup.MAINTENANCE -> Color(0xFFDCE8F8)
                            CostCategoryGroup.OTHER -> Color(0xFFB388FF)
                        }
                        CategoryShareRow(
                            label = "${slice.label} (${slice.entriesCount})",
                            amountText = Formatters.formatCurrency(slice.amount),
                            percent = slice.sharePercent,
                            color = barColor
                        )
                    }
                }
            }

            if (section.monthlyEvolution.isNotEmpty()) {
                MonthlyStackedCostChart(points = section.monthlyEvolution)
            }

            if (section.periodPendingCount > 0 || section.unassociatedPaidCount > 0 || section.linkedMirrorsExcludedCount > 0) {
                AutovexInsetField(
                    modifier = Modifier.fillMaxWidth(),
                    cutCornerSize = 6.dp,
                    accentColor = StatusAmber,
                    hasAccentSeam = false,
                    contentPadding = PaddingValues(8.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        if (section.periodPendingCount > 0) {
                            Text(
                                text = rememberAutovexAnimatedNumericText("Pendentes fora do total pago: ${section.periodPendingCount} item(ns) • ${Formatters.formatCurrency(section.periodPendingTotal)}"),
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, color = TextPrimary)
                            )
                        }
                        if (section.unassociatedPaidCount > 0) {
                            Text(
                                text = rememberAutovexAnimatedNumericText("Sem vínculo seguro ao odômetro (não entram no R$/km): ${Formatters.formatCurrency(section.unassociatedPaidTotal)}"),
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, color = TextSecondary)
                            )
                        }
                        if (section.linkedMirrorsExcludedCount > 0) {
                            Text(
                                text = "${section.linkedMirrorsExcludedCount} espelho(s) de manutenção filtrado(s) para evitar dupla contagem.",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, color = TextMuted)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CategoryShareRow(
    label: String,
    amountText: String,
    percent: Double,
    color: Color
) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(color = TextPrimary, fontSize = 10.5.sp),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "$amountText (${Formatters.formatNumber(percent, 1)}%)",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = OrbitronFontFamily,
                    fontFeatureSettings = "tnum",
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary,
                    fontSize = 10.5.sp
                ),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
        AutovexCinematicHorizontalBar(
            fraction = (percent.toFloat() / 100f).coerceIn(0.02f, 1f),
            color = color,
            revealKey = "$label:$percent",
            isHighlighted = percent >= 30.0,
            height = 7.dp
        )
    }
}

@Composable
private fun MonthlyStackedCostChart(points: List<MonthlyCostEvolutionPoint>) {
    val fuelTheme = LocalFuelVisualTheme.current
    val fuelColor = fuelTheme.primary
    val maintColor = Color(0xFFDCE8F8)
    val otherColor = Color(0xFFB388FF)
    val stackedColumns = remember(points, fuelColor) {
        points.map { pt ->
            CinematicStackedColumn(
                label = pt.label,
                segments = listOf(
                    pt.fuelPaid to fuelColor,
                    pt.totalMaintenancePaid to maintColor,
                    pt.otherManualPaid to otherColor
                )
            )
        }
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .opticalLiquidGlassInset(cornerRadius = 12.dp)
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = "EVOLUÇÃO MENSAL DE GASTOS OPERACIONAIS",
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = RajdhaniFontFamily,
                fontWeight = FontWeight.Bold,
                color = TextPrimary,
                fontSize = 11.5.sp
            )
        )
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            LegendDot("Comb.", fuelColor)
            LegendDot("Manut.", maintColor)
            LegendDot("Outras", otherColor)
        }
        AutovexCinematicStackedAndLineChart(
            columns = stackedColumns,
            lineColor = fuelTheme.highlight,
            height = 132.dp,
            segmentLabels = listOf("Comb.", "Manut.", "Outras"),
            valueFormatter = { Formatters.formatCurrency(it) },
            canvasTestTag = "report_monthly_stacked_canvas"
        )
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            val step = ((points.size - 1) / 4).coerceAtLeast(1)
            points.forEachIndexed { idx, pt ->
                if (idx == 0 || idx == points.lastIndex || idx % step == 0) {
                    Text(pt.label, style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, color = TextMuted))
                }
            }
        }
    }
}

@Composable
private fun LegendDot(label: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(modifier = Modifier.size(8.dp).background(color, RoundedCornerShape(2.dp)))
        Text(label, style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, color = TextSecondary))
    }
}

@Composable
internal fun ReportMaintenanceSectionCard(
    section: GeneralReportMaintenanceSection,
    onOpenMaintenanceModule: () -> Unit
) {
    val fuelTheme = LocalFuelVisualTheme.current
    AutovexMetallicPanel(
        cutCornerSize = 10.dp,
        hasOrangeBottomGlow = section.overduePlansCount > 0,
        testTag = "report_maintenance_section"
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            ReportSectionHeader(
                title = "4. MANUTENÇÃO & PLANO PREVENTIVO",
                subtitle = "Serviços realizados no recorte e situação atual dos alertas preventivos",
                icon = Icons.Filled.Build,
                accent = fuelTheme.primary,
                actionLabel = "ABRIR ➔",
                onActionClick = onOpenMaintenanceModule
            )

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SummaryBadgeCard("CONCLUÍDAS", "${section.completedCount}", fuelTheme.primary, Modifier.weight(1f))
                SummaryBadgeCard("PENDENTES", "${section.pendingCount}", StatusAmber, Modifier.weight(1f))
                SummaryBadgeCard("TOTAL PAGO", Formatters.formatCurrency(section.totalPaid), fuelTheme.highlight, Modifier.weight(1.3f))
            }

            if (section.totalPaid > 0.0) {
                AutovexInsetField(
                    modifier = Modifier.fillMaxWidth(),
                    cutCornerSize = 5.dp,
                    accentColor = fuelTheme.primary,
                    hasAccentSeam = false,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = rememberAutovexAnimatedNumericText("Prev.: ${Formatters.formatCurrency(section.preventivePaid)}"),
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, color = TextPrimary),
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        com.example.ui.components.AutovexCorrectiveBadge(
                            label = "Corr.: ${Formatters.formatCurrency(section.correctivePaid)}"
                        )
                        Text(
                            text = rememberAutovexAnimatedNumericText("Out.: ${Formatters.formatCurrency(section.otherServicesPaid)}"),
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, color = TextSecondary),
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            if (section.alertPlanSummaries.isNotEmpty()) {
                AutovexInsetField(
                    modifier = Modifier.fillMaxWidth(),
                    cutCornerSize = 6.dp,
                    accentColor = StatusAmber,
                    hasAccentSeam = true,
                    contentPadding = PaddingValues(10.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Filled.Warning, contentDescription = null, tint = TextPrimary, modifier = Modifier.size(15.dp))
                            Text(
                                text = "PLANOS PREVENTIVOS EM ALERTA (${section.overduePlansCount} venc. / ${section.upcomingPlansCount} próx.)",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, color = TextPrimary, fontSize = 10.sp)
                            )
                        }
                        section.alertPlanSummaries.forEach { summary ->
                            Text(
                                text = "• $summary",
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.5.sp, color = TextSecondary)
                            )
                        }
                    }
                }
            }

            if (section.itemsInPeriod.isEmpty()) {
                ReportEmptyBox("Nenhum serviço de manutenção registrado neste recorte.")
            } else {
                section.itemsInPeriod.take(5).forEach { item ->
                    AutovexInsetField(
                        modifier = Modifier.fillMaxWidth(),
                        cutCornerSize = 6.dp,
                        accentColor = if (item.isCompleted) fuelTheme.primary else StatusAmber,
                        hasAccentSeam = false,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${item.categoryLabel}: ${item.title}",
                                    style = MaterialTheme.typography.labelSmall.copy(color = TextPrimary, fontWeight = FontWeight.Bold),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${Formatters.formatShortDate(item.timestamp)} • ${item.workshop}" +
                                        if (item.odometer > 0.0) " • ${Formatters.formatNumber(item.odometer, 0)} km" else "",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, color = TextMuted),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (item.isCompleted) rememberAutovexAnimatedNumericText(Formatters.formatCurrency(item.cost)) else "Pendente",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = OrbitronFontFamily,
                                    fontFeatureSettings = "tnum",
                                    fontWeight = FontWeight.Bold,
                                    color = TextPrimary
                                ),
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
                if (section.itemsInPeriod.size > 5) {
                    Text(
                        text = "+ ${section.itemsInPeriod.size - 5} outro(s) serviço(s) no módulo Manutenção.",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, color = TextMuted)
                    )
                }
            }
        }
    }
}

@Composable
internal fun ReportTollSectionCard(
    section: GeneralReportTollSection,
    onOpenTollsModule: () -> Unit
) {
    val fuelTheme = LocalFuelVisualTheme.current
    AutovexMetallicPanel(
        cutCornerSize = 10.dp,
        hasOrangeBottomGlow = section.pendingReimbursementAmount > 0.0,
        testTag = "report_toll_section"
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            ReportSectionHeader(
                title = "6. PEDÁGIOS & REEMBOLSOS",
                subtitle = "Apuração pela data real da passagem • Separado do custo operacional",
                icon = Icons.Filled.ReceiptLong,
                accent = fuelTheme.primary,
                actionLabel = "ABRIR ➔",
                onActionClick = onOpenTollsModule
            )

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SummaryBadgeCard("PASSAGENS", "${section.passagesCount}", fuelTheme.primary, Modifier.weight(0.9f))
                SummaryBadgeCard("TOTAL GASTO", Formatters.formatCurrency(section.totalAmount), TextPrimary, Modifier.weight(1.1f))
                SummaryBadgeCard("REEMBOLSÁVEL", Formatters.formatCurrency(section.reimbursableAmount), StatusAmber, Modifier.weight(1.1f))
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SummaryBadgeCard(
                    label = "REEMBOLSADO (${Formatters.formatNumber(section.reimbursedPercentByValue, 0)}%)",
                    value = Formatters.formatCurrency(section.reimbursedAmount),
                    accent = StatusGreen,
                    modifier = Modifier.weight(1f)
                )
                SummaryBadgeCard(
                    label = "PENDENTE REEMB.",
                    value = Formatters.formatCurrency(section.pendingReimbursementAmount),
                    accent = if (section.pendingReimbursementAmount > 0.0) StatusAmber else TextMuted,
                    modifier = Modifier.weight(1f)
                )
                SummaryBadgeCard(
                    label = "NÃO REEMB.",
                    value = Formatters.formatCurrency(section.nonReimbursableAmount),
                    accent = TextSecondary,
                    modifier = Modifier.weight(1f)
                )
            }

            if (section.reimbursableAmount > 0.0) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .opticalLiquidGlassInset(cornerRadius = 12.dp)
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CrystalRadialGauge(
                        fraction = (section.reimbursedPercentByValue / 100.0).toFloat().coerceIn(0f, 1f),
                        displayValue = "${Formatters.formatNumber(section.reimbursedPercentByValue, 0)}%",
                        label = "REEMBOLSADO",
                        style = CrystalGaugeStyle.SEMICIRCULAR,
                        accentColor = StatusGreen,
                        size = 106.dp,
                        strokeWidth = 8.dp,
                        testTag = "report_toll_reimbursed_gauge"
                    )
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            text = "ÍNDICE DE RECUPERAÇÃO",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = RajdhaniFontFamily,
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary,
                                fontSize = 11.sp
                            )
                        )
                        Text(
                            text = rememberAutovexAnimatedNumericText("Recebido ${Formatters.formatCurrency(section.reimbursedAmount)} de ${Formatters.formatCurrency(section.reimbursableAmount)} reembolsável."),
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp, color = TextSecondary)
                        )
                    }
                }
            }

            if (section.monthlyRows.isNotEmpty()) {
                AutovexInsetField(
                    modifier = Modifier.fillMaxWidth(),
                    cutCornerSize = 6.dp,
                    accentColor = StatusGreen,
                    hasAccentSeam = false,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        section.monthlyRows.takeLast(4).forEach { row ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "${row.monthLabel} (${row.passageCount} pass.)",
                                    style = MaterialTheme.typography.labelSmall.copy(color = TextSecondary, fontSize = 10.sp),
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = rememberAutovexAnimatedNumericText("${Formatters.formatCurrency(row.spentAmount)} • Reemb. ${Formatters.formatNumber(row.reimbursedPercentByValue, 0)}%"),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = OrbitronFontFamily,
                                        fontFeatureSettings = "tnum",
                                        color = TextPrimary,
                                        fontSize = 10.sp
                                    ),
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            } else {
                ReportEmptyBox("Nenhuma passagem de pedágio encontrada neste recorte.")
            }

            Text(
                text = section.separationNote,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, color = TextMuted)
            )
        }
    }
}

@Composable
internal fun ReportComparisonSectionCard(
    compareMode: GeneralReportComparisonMode,
    periodB: GeneralReportPeriod,
    customBStartMs: Long,
    customBEndMs: Long,
    comparison: GeneralReportPeriodComparison?,
    onSelectCompareMode: (GeneralReportComparisonMode) -> Unit,
    onSelectPeriodB: (GeneralReportPeriod) -> Unit,
    onPickBStart: () -> Unit,
    onPickBEnd: () -> Unit
) {
    val fuelTheme = LocalFuelVisualTheme.current
    AutovexMetallicPanel(
        cutCornerSize = 10.dp,
        hasOrangeBottomGlow = false,
        testTag = "report_comparison_section"
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            ReportSectionHeader(
                title = "7. COMPARAÇÃO ENTRE PERÍODOS",
                subtitle = comparison?.title ?: "Comparação automática ou manual de dois períodos",
                icon = Icons.AutoMirrored.Filled.CompareArrows,
                accent = fuelTheme.primary
            )

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(GeneralReportComparisonMode.entries) { mode ->
                    FilterChipButton(
                        label = mode.label,
                        isSelected = compareMode == mode,
                        accentColor = fuelTheme.primary,
                        testTag = "report_cmp_mode_${mode.name.lowercase()}",
                        onClick = { onSelectCompareMode(mode) }
                    )
                }
            }

            if (compareMode == GeneralReportComparisonMode.CUSTOM_PAIR) {
                Text(
                    text = "PERÍODO B DE REFERÊNCIA",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = RajdhaniFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.5.sp,
                        color = TextMuted
                    )
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(GeneralReportPeriod.entries) { p ->
                        FilterChipButton(
                            label = p.label,
                            isSelected = periodB == p,
                            accentColor = fuelTheme.primary,
                            testTag = "report_period_b_${p.name.lowercase()}",
                            onClick = { onSelectPeriodB(p) }
                        )
                    }
                }
                if (periodB == GeneralReportPeriod.CUSTOM) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AutovexGlassActionButton(
                            text = "Início B: ${Formatters.formatShortDate(customBStartMs)}",
                            onClick = onPickBStart,
                            accentColor = fuelTheme.primary,
                            modifier = Modifier.weight(1f)
                        )
                        AutovexGlassActionButton(
                            text = "Fim B: ${Formatters.formatShortDate(customBEndMs)}",
                            onClick = onPickBEnd,
                            accentColor = fuelTheme.primary,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            if (comparison != null) {
                AutovexInsetField(
                    modifier = Modifier.fillMaxWidth(),
                    cutCornerSize = 6.dp,
                    accentColor = fuelTheme.primary,
                    hasAccentSeam = false,
                    contentPadding = PaddingValues(8.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("A: ${comparison.periodALabel}", style = MaterialTheme.typography.labelSmall.copy(color = TextPrimary, fontSize = 10.sp))
                        Text("B: ${comparison.periodBLabel}", style = MaterialTheme.typography.labelSmall.copy(color = TextSecondary, fontSize = 10.sp))
                    }
                }

                comparison.metricDeltas.forEach { metric ->
                    val deltaColor = when (metric.isImprovement) {
                        true -> StatusGreen
                        false -> StatusAmber
                        null -> fuelTheme.highlight
                    }
                    val trendIcon = when {
                        metric.deltaText.trim().startsWith("+") -> Icons.AutoMirrored.Filled.TrendingUp
                        metric.deltaText.trim().startsWith("-") -> Icons.AutoMirrored.Filled.TrendingDown
                        else -> Icons.AutoMirrored.Filled.TrendingFlat
                    }
                    AutovexInsetField(
                        modifier = Modifier.fillMaxWidth(),
                        cutCornerSize = 6.dp,
                        accentColor = deltaColor,
                        hasAccentSeam = true,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(metric.label, style = MaterialTheme.typography.labelSmall.copy(color = TextPrimary, fontWeight = FontWeight.Bold))
                                Text(
                                    text = "A: ${metric.valueAText}  •  B: ${metric.valueBText}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, color = TextSecondary)
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Column(horizontalAlignment = Alignment.End) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Icon(
                                        imageVector = trendIcon,
                                        contentDescription = null,
                                        tint = deltaColor,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = metric.deltaText,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = OrbitronFontFamily,
                                            fontFeatureSettings = "tnum",
                                            fontWeight = FontWeight.Bold,
                                            color = TextPrimary
                                        ),
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                                metric.deltaPercentText?.let { pct ->
                                    Text(
                                        text = pct,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = OxaniumFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 10.sp,
                                            color = deltaColor
                                        ),
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }
                    }
                }

                if (comparison.fuelDeltas.isNotEmpty()) {
                    HorizontalDivider(color = Color(0x45FFFFFF))
                    Text(
                        text = "RENDIMENTO POR MESMO COMBUSTÍVEL (MÍN. 3 CICLOS EM AMBOS)",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = RajdhaniFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.5.sp,
                            color = TextMuted
                        )
                    )
                    comparison.fuelDeltas.forEach { fd ->
                        AutovexInsetField(
                            modifier = Modifier.fillMaxWidth(),
                            cutCornerSize = 6.dp,
                            accentColor = if (fd.isComparable) fuelTheme.primary else StatusAmber,
                            hasAccentSeam = false,
                            contentPadding = PaddingValues(8.dp)
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(fd.fuelName, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, color = TextPrimary))
                                    Text(
                                        text = fd.deltaPercent?.let { Formatters.formatSignedPercent(it) } ?: "Amostra parcial",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = OrbitronFontFamily,
                                            fontFeatureSettings = "tnum",
                                            fontWeight = FontWeight.SemiBold,
                                            color = TextPrimary
                                        ),
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                                Text(
                                    text = "A (${fd.cyclesCountA}c): ${fd.avgKmLA?.let { "${Formatters.formatNumber(it, 2)} km/L" } ?: "--"}  |  B (${fd.cyclesCountB}c): ${fd.avgKmLB?.let { "${Formatters.formatNumber(it, 2)} km/L" } ?: "--"}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, color = TextSecondary)
                                )
                                Text(fd.statusNote, style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, color = TextMuted))
                            }
                        }
                    }
                }

                comparison.compatibilityWarnings.forEach { warn ->
                    Text(
                        text = "• $warn",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, color = TextSecondary)
                    )
                }
            }
        }
    }
}

@Composable
internal fun ReportEmptyBox(message: String) {
    AutovexInsetField(
        modifier = Modifier.fillMaxWidth(),
        cutCornerSize = 6.dp,
        accentColor = Color(0xFF56677B),
        hasAccentSeam = false,
        contentPadding = PaddingValues(10.dp)
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp, color = TextMuted)
        )
    }
}
